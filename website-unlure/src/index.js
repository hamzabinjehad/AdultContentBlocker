// unlure.app: static pages from ./public, plus the waitlist API (ported from hisn.me's worker).
//
// Data lives in the D1 database bound as DB (table `signups`, see schema.sql). No IP address,
// user agent or cookie is stored. Add a Cloudflare rate-limit rule on /api/* before launch.
//
//   POST /api/join     email, platform, consent, website (bot trap), ref, source, lang -> place, code, key
//   POST /api/details  key, platforms[], phone_brand, heard                         -> place
//   GET  /api/me?c=    invite code                                                    -> place, invited
//   GET  /api/stats                                                                   -> count (from 50 up)
//   GET  /r/CODE       a friend's invite link                                         -> /?r=CODE#join
//   GET  /api/confirm?t=  the link in the confirmation email                          -> /?confirmed=1#join
//   GET  /api/admin    owner summary, needs Authorization: Bearer ADMIN_TOKEN          -> counts
//
// Email confirmation (double opt-in) runs only when RESEND_API_KEY and MAIL_FROM are set as secrets;
// without them nobody gets mail and `confirmed` stays empty.
//
// Place in line: the order of joining, moved up 10 places for each person who joined through the
// person's invite link, never above 1. Early testers (the Play closed test) are invited in this order.

const PLATFORMS = new Set(['android', 'ios', 'mac', 'windows', 'browser']);
const BRANDS = new Set(['samsung', 'xiaomi', 'pixel', 'oneplus', 'motorola', 'other']);
const HEARD = new Set(['tiktok', 'instagram', 'youtube', 'reddit', 'x', 'friend', 'search', 'other']);
const EMAIL = /^[^\s@]{1,64}@[^\s@]{1,190}\.[^\s@]{2,24}$/;
const CODE = /^[a-z2-9]{6}$/;
const BUMP = 10;
const SHOW_COUNT_FROM = 50;
const CONSENT = 'v1-2026-11-28: launch email and Unlure January; unsubscribe any time';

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
  return await request.json();
}

function sameOrigin(request) {
  const origin = request.headers.get('Origin');
  return !origin || new URL(origin).host === new URL(request.url).host;
}

async function placeOf(env, row) {
  const base = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups WHERE id <= ?').bind(row.id).first('n');
  const invited = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups WHERE referred_by = ?').bind(row.ref_code).first('n');
  return { place: Math.max(1, base - BUMP * invited), invited };
}

async function sendConfirm(env, email, token, origin) {
  const link = `${origin}/api/confirm?t=${token}`;
  const text = `Hi,\n\nTap this link to confirm your place on the Unlure waitlist:\n${link}\n\nIf you did not join, ignore this email and nothing happens.\n\nUnlure · unlure.app`;
  const html = `<p>Hi,</p><p>Tap the button to confirm your place on the Unlure waitlist.</p><p><a href="${link}" style="display:inline-block;padding:12px 20px;border-radius:12px;background:#e7c684;color:#17120a;text-decoration:none;font-weight:600">Confirm my place</a></p><p style="color:#777">If you did not join, ignore this email and nothing happens.</p><p style="color:#777">Unlure · unlure.app</p>`;
  const res = await fetch('https://api.resend.com/emails', {
    method: 'POST',
    headers: { Authorization: `Bearer ${env.RESEND_API_KEY}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ from: env.MAIL_FROM, to: [email], subject: 'Confirm your place on the Unlure waitlist', text, html }),
  });
  if (!res.ok) throw new Error('mail ' + res.status);
}

async function passesChallenge(token, env, request) {
  if (!env.TURNSTILE_SECRET || typeof token !== 'string' || !token || token.length > 2048) return false;
  try {
    const res = await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify', {
      method: 'POST', body: new URLSearchParams({ secret: env.TURNSTILE_SECRET, response: token }),
      signal: AbortSignal.timeout(8000)
    });
    const check = await res.json();
    return res.ok && check.success === true && check.action === 'waitlist' &&
      check.hostname === new URL(request.url).hostname && ['unlure.app','www.unlure.app'].includes(check.hostname);
  } catch { return false; }
}

// Reject only conclusive negatives. A temporary DNS outage is not a bad address.
async function acceptsMail(domain) {
  try {
    const res = await fetch('https://cloudflare-dns.com/dns-query?type=MX&name=' + encodeURIComponent(domain),
      { headers: { Accept: 'application/dns-json' }, signal: AbortSignal.timeout(3000) });
    if (!res.ok) return true;
    const dns = await res.json();
    if (dns.Status === 3) return false;
    const mx = (dns.Answer || []).filter(r => r.type === 15);
    return !mx.length || mx.some(r => r.data.trim() !== '0 .');
  } catch { return true; }
}

async function join(request, env, ctx) {
  if (request.method !== 'POST') return json({ ok: false, error: 'method' }, 405);
  if (!sameOrigin(request)) return json({ ok: false, error: 'origin' }, 403);
  let data;
  try { data = await readBody(request); } catch { return json({ ok: false, error: 'body' }, 400); }

  // Bots fill the hidden "website" field. Answer as if it worked and store nothing. (No timing check:
  // a browser that autofills the email and a quick tap must never be dropped without a word.)
  if (clip(data.website, 200)) return json({ ok: true, bot: true });

  const email = clip(data.email, 200).toLowerCase();
  if (!EMAIL.test(email)) return json({ ok: false, error: 'email' }, 400);
  const platform = PLATFORMS.has(data.platform) ? data.platform : '';
  if (!platform) return json({ ok: false, error: 'platform' }, 400);
  if (data.consent !== 'yes') return json({ ok: false, error: 'consent' }, 400);

  if (!await passesChallenge(data.token, env, request)) return json({ ok: false, error: 'challenge' }, 403);
  if (!await acceptsMail(email.split('@')[1])) return json({ ok: false, error: 'domain' }, 400);
  const existing = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE email = ?').bind(email).first();
  // The edit key is never handed out again, so whoever types someone else's email cannot change their details.
  if (existing) return json({ ok: true, existed: true, code: existing.ref_code, ...(await placeOf(env, existing)) });

  const ref = clip(data.ref, 12).toLowerCase();
  const referredBy = CODE.test(ref) && (await env.DB.prepare('SELECT 1 AS y FROM signups WHERE ref_code = ?').bind(ref).first('y')) ? ref : null;
  const source = clip(data.source, 40).toLowerCase().replace(/[^a-z0-9_.-]/g, '') || null;
  const lang = clip(data.lang, 12).replace(/[^A-Za-z-]/g, '') || null;
  const key = newKey();
  for (let attempt = 0; attempt < 3; attempt++) {
    const code = newCode();
    try {
      const mail = Boolean(env.RESEND_API_KEY && env.MAIL_FROM);
      const confirmToken = mail ? newKey() : null;
      await env.DB.prepare(
        'INSERT INTO signups (created, email, platform, ref_code, referred_by, edit_key, source, lang, consent, confirm_token) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
      ).bind(new Date().toISOString(), email, platform, code, referredBy, key, source, lang, CONSENT, confirmToken).run();
      const row = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE ref_code = ?').bind(code).first();
      if (mail) ctx.waitUntil(sendConfirm(env, email, confirmToken, 'https://unlure.app').catch(() => {}));
      return json({ ok: true, code, key, confirm: mail, ...(await placeOf(env, row)) });
    } catch {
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
  const platforms = Array.isArray(data.platforms) ? [...new Set(data.platforms.filter((item) => PLATFORMS.has(item)))].slice(0, 5) : [];
  const platform = platforms.length ? platforms.join(',') : row.platform;
  const brand = clip(data.phone_brand, 20);
  const heard = clip(data.heard, 20);
  await env.DB.prepare(
    'UPDATE signups SET platform = COALESCE(?, platform), phone_brand = COALESCE(?, phone_brand), heard = COALESCE(?, heard), updated = ? WHERE id = ?'
  ).bind(platforms.length ? platform : null, BRANDS.has(brand) ? brand : null, HEARD.has(heard) ? heard : null, new Date().toISOString(), row.id).run();
  return json({ ok: true, code: row.ref_code, platform, ...(await placeOf(env, row)) });
}

async function me(request, env) {
  const code = clip(new URL(request.url).searchParams.get('c'), 12).toLowerCase();
  if (!CODE.test(code)) return json({ ok: false, error: 'code' }, 400);
  const row = await env.DB.prepare('SELECT id, ref_code FROM signups WHERE ref_code = ?').bind(code).first();
  if (!row) return json({ ok: false, error: 'code' }, 404);
  return json({ ok: true, code, ...(await placeOf(env, row)) });
}

async function confirm(request, env) {
  const t = clip(new URL(request.url).searchParams.get('t'), 40);
  let ok = false;
  if (request.method === 'GET' && /^[a-z0-9]{32}$/.test(t)) {
    return new Response('<!doctype html><html lang="en"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Confirm Unlure waitlist</title><link rel="stylesheet" href="/connect.css"><main><h1>Confirm your email</h1><p>Only confirm if you joined the Unlure waitlist.</p><form method="post"><button>Confirm my place</button></form></main></html>', {
      headers: { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store', 'Referrer-Policy': 'no-referrer', 'Content-Security-Policy': "default-src 'none'; style-src 'self'; form-action 'self'; frame-ancestors 'none'" }
    });
  }
  if (request.method === 'POST' && sameOrigin(request) && /^[a-z0-9]{32}$/.test(t)) {
    const res = await env.DB.prepare("UPDATE signups SET confirmed = COALESCE(confirmed, ?), confirm_token = NULL WHERE confirm_token = ?").bind(new Date().toISOString(), t).run();
    ok = (res.meta?.changes || 0) > 0;
  }
  return Response.redirect(new URL(ok ? '/?confirmed=1#join' : '/?confirmed=0#join', request.url).toString(), 302);
}

// Owner summary: no emails, only counts, so it is safe on a laptop screen in a café.
async function admin(request, env) {
  const auth = request.headers.get('Authorization') || '';
  const token = auth.startsWith('Bearer ') ? auth.slice(7) : '';
  if (!env.ADMIN_TOKEN || token.length < 24 || token !== env.ADMIN_TOKEN) return json({ ok: false, error: 'auth' }, 401);
  const all = async (sql) => (await env.DB.prepare(sql).all()).results;
  const one = async (sql) => await env.DB.prepare(sql).first('n');
  const platformCounts = {};
  for (const row of await all('SELECT platform AS k FROM signups WHERE platform IS NOT NULL')) {
    for (const item of String(row.k).split(',')) platformCounts[item] = (platformCounts[item] || 0) + 1;
  }
  const platform = Object.entries(platformCounts).map(([k, n]) => ({ k, n })).sort((a, b) => b.n - a.n);
  return json({
    ok: true,
    total: await one('SELECT COUNT(*) AS n FROM signups'),
    engaged: await all("SELECT day AS k, interactions AS n FROM engagement_daily ORDER BY day DESC LIMIT 60"),
    confirmed: await one('SELECT COUNT(*) AS n FROM signups WHERE confirmed IS NOT NULL'),
    invited: await one('SELECT COUNT(*) AS n FROM signups WHERE referred_by IS NOT NULL'),
    today: await one("SELECT COUNT(*) AS n FROM signups WHERE substr(created, 1, 10) = substr(datetime('now'), 1, 10)"),
    platform,
    heard: await all("SELECT COALESCE(heard, 'not answered') AS k, COUNT(*) AS n FROM signups GROUP BY k ORDER BY n DESC"),
    source: await all('SELECT source AS k, COUNT(*) AS n FROM signups WHERE source IS NOT NULL GROUP BY source ORDER BY n DESC LIMIT 40'),
    brand: await all("SELECT phone_brand AS k, COUNT(*) AS n FROM signups WHERE ',' || platform || ',' LIKE '%,android,%' AND phone_brand IS NOT NULL GROUP BY phone_brand ORDER BY n DESC"),
    lang: await all("SELECT substr(COALESCE(lang, '?'), 1, 2) AS k, COUNT(*) AS n FROM signups GROUP BY k ORDER BY n DESC LIMIT 15"),
    days: await all("SELECT substr(created, 1, 10) AS k, COUNT(*) AS n FROM signups WHERE created >= date('now', '-60 days') GROUP BY k ORDER BY k"),
    inviters: await all('SELECT referred_by AS k, COUNT(*) AS n FROM signups WHERE referred_by IS NOT NULL GROUP BY referred_by ORDER BY n DESC LIMIT 10'),
  });
}

async function stats(env) {
  const n = await env.DB.prepare('SELECT COUNT(*) AS n FROM signups').first('n');
  return new Response(JSON.stringify({ ok: true, count: n >= SHOW_COUNT_FROM ? n : null }), {
    headers: { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'public, max-age=60' },
  });
}

export default {
  async fetch(request, env, ctx) {
    const path = new URL(request.url).pathname;
    try {
      if (path === '/api/engaged') {
        if (request.method !== 'POST' || request.headers.get('Origin') !== new URL(request.url).origin)
          return new Response(null, {status:403});
        await env.DB.prepare("INSERT INTO engagement_daily(day, interactions) VALUES(date('now'),1) ON CONFLICT(day) DO UPDATE SET interactions=interactions+1").run();
        return new Response(null, {status:204});
      }
      if (path === '/api/join') return await join(request, env, ctx);
      if (path === '/api/confirm') return await confirm(request, env);
      if (path === '/api/admin') return await admin(request, env);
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
