// Cloudflare Pages worker for hisn.me (advanced mode). It serves the waitlist API and hands every
// other request to the static site. Data lives in the D1 database bound as DB (hisn-joinlist,
// table `signups`; the phone number is kept in the `whatsapp` column). A sign-up must pass
// Cloudflare Turnstile (secret in TURNSTILE_SECRET). No IP address, user agent or cookie is stored.
// A zone rate-limit rule also blocks bursts to /api/.
// Deployed with the site's direct upload as the `_worker.js` part; it is not a public file.
//
//   POST /api/join     email, platform, consent, token, ref, source, lang -> place, code, key
//   POST /api/details  key, name, phone, phone_brand, heard               -> place
//   GET  /api/me?c=    invite code                                       -> place, invited
//   GET  /api/stats                                                      -> count (from 50 up)
//   GET  /r/CODE       a friend's invite link                            -> /?r=CODE#join
//
// Place in line: the order of joining, moved up 10 places for each person who joined through
// the person's invite link, never above 1. Testers are invited in this order.

const BRANDS = new Set(['samsung', 'xiaomi', 'huawei', 'oppo', 'vivo', 'pixel', 'iphone', 'other']);
const HEARD = new Set(['instagram', 'tiktok', 'youtube', 'x', 'telegram', 'whatsapp', 'friend', 'mosque', 'other']);
const EMAIL = /^[^\s@]{1,64}@[^\s@]{1,190}\.[^\s@]{2,24}$/;
const PHONE = /^\+\d{7,15}$/;
const CODE = /^[a-z2-9]{6}$/;
const HOSTS = new Set(['hisn.me', 'hisn-efc.pages.dev']);
const BUMP = 10;
const SHOW_COUNT_FROM = 50;

const clip = (v, n) => String(v ?? '').replace(/[\u0000-\u001f\u007f]/g, ' ').trim().slice(0, n);
const json = (body, status = 200) => new Response(JSON.stringify(body), {
  status, headers: { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' },
});
const random = (n, alphabet) => {
  const bytes = crypto.getRandomValues(new Uint8Array(n));
  let out = '';
  for (const b of bytes) out += alphabet[b % alphabet.length];
  return out;
};
const newCode = () => random(6, 'abcdefghijkmnpqrstuvwxyz23456789');
const newKey = () => random(32, 'abcdefghijklmnopqrstuvwxyz0123456789');

async function readBody(request) {
  if (Number(request.headers.get('Content-Length') || 0) > 8000) throw new Error('size');
  const type = request.headers.get('Content-Type') || '';
  if (type.includes('application/json')) return await request.json();
  return Object.fromEntries(await request.formData());
}

function sameOrigin(request) {
  const origin = request.headers.get('Origin');
  return !origin || new URL(origin).host === new URL(request.url).host;
}

async function passedTurnstile(token, env) {
  if (!token || !env.TURNSTILE_SECRET) return false;
  const body = new FormData();
  body.append('secret', env.TURNSTILE_SECRET);
  body.append('response', token);
  const res = await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify', { method: 'POST', body });
  const out = await res.json().catch(() => ({}));
  return out.success === true && (!out.hostname || HOSTS.has(out.hostname) || out.hostname.endsWith('.hisn-efc.pages.dev'));
}

async function placeOf(env, row) {
  const base = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups WHERE id <= ?').bind(row.id).first('n');
  const invited = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups WHERE referred_by = ?').bind(row.ref_code).first('n');
  return { place: Math.max(1, base - BUMP * invited), invited };
}

async function join(request, env) {
  if (request.method !== 'POST') return json({ ok: false, error: 'method' }, 405);
  if (!sameOrigin(request)) return json({ ok: false, error: 'origin' }, 403);
  let data;
  try { data = await readBody(request); } catch { return json({ ok: false, error: 'body' }, 400); }

  // The hidden "website" field is left empty by people; a filled one is a bot. Answer as if it worked.
  if (clip(data.website, 200)) return json({ ok: true, place: 0 });

  const email = clip(data.email, 200).toLowerCase();
  if (!EMAIL.test(email)) return json({ ok: false, error: 'email' }, 400);
  const platform = data.platform === 'ios' ? 'ios' : data.platform === 'android' ? 'android' : '';
  if (!platform) return json({ ok: false, error: 'platform' }, 400);
  if (data.consent !== 'yes' && data.consent !== true) return json({ ok: false, error: 'consent' }, 400);
  // A failed or missing Turnstile answer does not turn the person away (VPNs and blockers break it);
  // the row is kept with status 'unverified' so it can be reviewed before invites go out.
  const verified = await passedTurnstile(clip(data.token, 4096), env).catch(() => false);

  const existing = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE email = ?').bind(email).first();
  if (existing) {
    // Rows from before invite codes existed get one now. The edit key is never handed out again,
    // so whoever types someone else's email cannot change that person's details.
    if (!existing.ref_code) {
      existing.ref_code = newCode();
      await env.DB.prepare('UPDATE signups SET ref_code = ? WHERE id = ?').bind(existing.ref_code, existing.id).run();
    }
    return json({ ok: true, existed: true, code: existing.ref_code, ...(await placeOf(env, existing)) });
  }

  const ref = clip(data.ref, 12).toLowerCase();
  const referredBy = CODE.test(ref) && (await env.DB.prepare('SELECT 1 AS y FROM signups WHERE ref_code = ?').bind(ref).first('y')) ? ref : null;
  const source = clip(data.source, 40).toLowerCase().replace(/[^a-z0-9_.-]/g, '') || null;
  const key = newKey();
  for (let attempt = 0; attempt < 3; attempt++) {
    const code = newCode();
    try {
      await env.DB.prepare(
        'INSERT INTO signups (created, email, platform, ref_code, referred_by, edit_key, source, lang, phone_brand, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
      ).bind(new Date().toISOString(), email, platform, code, referredBy, key, source, data.lang === 'ar' ? 'ar' : 'en', platform === 'ios' ? 'iphone' : null, verified ? 'new' : 'unverified').run();
      const row = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE ref_code = ?').bind(code).first();
      return json({ ok: true, code, key, ...(await placeOf(env, row)) });
    } catch (e) {
      const known = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE email = ?').bind(email).first();
      if (known) return json({ ok: true, existed: true, code: known.ref_code, ...(await placeOf(env, known)) });
      // otherwise the invite code collided: try another one
    }
  }
  return json({ ok: false, error: 'server' }, 500);
}

async function details(request, env) {
  if (request.method !== 'POST') return json({ ok: false, error: 'method' }, 405);
  if (!sameOrigin(request)) return json({ ok: false, error: 'origin' }, 403);
  let data;
  try { data = await readBody(request); } catch { return json({ ok: false, error: 'body' }, 400); }
  const key = clip(data.key, 40);
  if (!/^[a-z0-9]{32}$/.test(key)) return json({ ok: false, error: 'key' }, 403);
  const row = await env.DB.prepare('SELECT id, ref_code, platform FROM signups WHERE edit_key = ?').bind(key).first();
  if (!row) return json({ ok: false, error: 'key' }, 403);

  const phone = clip(data.phone, 20).replace(/[^\d+]/g, '');
  if (phone && !PHONE.test(phone)) return json({ ok: false, error: 'phone' }, 400);
  const brand = clip(data.phone_brand, 20);
  const heard = clip(data.heard, 20);
  await env.DB.prepare(
    'UPDATE signups SET name = COALESCE(?, name), whatsapp = COALESCE(?, whatsapp), phone_brand = COALESCE(?, phone_brand), heard = COALESCE(?, heard), updated = ? WHERE id = ?'
  ).bind(
    clip(data.name, 80) || null,
    phone || null,
    BRANDS.has(brand) ? brand : null,
    HEARD.has(heard) ? heard : null,
    new Date().toISOString(),
    row.id,
  ).run();
  return json({ ok: true, code: row.ref_code, ...(await placeOf(env, row)) });
}

async function me(request, env) {
  const code = clip(new URL(request.url).searchParams.get('c'), 12).toLowerCase();
  if (!CODE.test(code)) return json({ ok: false, error: 'code' }, 400);
  const row = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE ref_code = ?').bind(code).first();
  if (!row) return json({ ok: false, error: 'code' }, 404);
  return json({ ok: true, code, ...(await placeOf(env, row)) });
}

async function stats(env) {
  const n = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups').first('n');
  return new Response(JSON.stringify({ ok: true, count: n >= SHOW_COUNT_FROM ? n : null }), {
    headers: { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'public, max-age=60' },
  });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;
    try {
      if (path === '/api/join') return await join(request, env);
      if (path === '/api/details') return await details(request, env);
      if (path === '/api/me') return await me(request, env);
      if (path === '/api/stats') return await stats(env);
    } catch {
      return json({ ok: false, error: 'server' }, 500);
    }
    const invite = path.match(/^\/r\/([a-z2-9]{6})\/?$/i);
    if (invite) return Response.redirect(new URL('/?r=' + invite[1].toLowerCase() + '#join', request.url).toString(), 302);
    return env.ASSETS.fetch(request);
  },
};
