// The waitlist card at the top of the product page (index.html #join), in three panes:
//   1. phone (Android or iPhone) and email, behind Cloudflare Turnstile   -> POST /api/join
//   2. optional name, WhatsApp number, phone brand, how they heard          -> POST /api/details
//   3. place in line, a personal invite link (/r/CODE) and what happens next
// The server is website/worker/_worker.js. The browser keeps only the invite code, the edit key for
// step 2 and the chosen phone, under one localStorage key; nothing else is stored here.
import { ar as AR } from './home-copy.js';

const $ = id => document.getElementById(id);
const card = $('join');
const step1 = $('wl-step1');
const step2 = $('wl-step2');
const done = $('wl-done');
const msg1 = $('wl-msg1');
const msg2 = $('wl-msg2');
const checkBox = $('wl-check');
const STORE = 'hisn-waitlist';

const EN = {
  wlPhA: "Your phone's Google account email", wlPhI: "Your iPhone's Apple ID email",
  wlHintA: 'The Google account on your Android phone, for the Google Play test.',
  wlHintI: 'The Apple ID email on your iPhone, for the TestFlight invite.',
  wlN2A: 'We add your email to the Google Play test', wlN2I: 'We send your TestFlight invite to your Apple ID email',
};
const MSG = {
  en: {
    email: 'Please enter a valid email address.', typo: 'Did you mean', consent: 'Please tick the box to agree.',
    check: 'One moment: Cloudflare is checking you are not a robot. Then press the button again.',
    error: 'Something went wrong. Please try again.', phone: 'Please enter the number in digits only.',
    sending: 'One moment…', saved: 'Saved.', copied: 'Copied', hello: ', ',
    share: 'Hisn: an app that guards your gaze and closes adult content on your phone. Free, no ads. Join the waitlist: ',
  },
  ar: {
    email: 'اكتب بريدًا إلكترونيًا صحيحًا.', typo: 'هل تقصد', consent: 'ضع علامة على الموافقة.',
    check: 'لحظة: يتحقق Cloudflare أنك لست برنامجًا آليًا. ثم اضغط الزر مرة أخرى.',
    error: 'حدث خطأ، حاول مرة أخرى.', phone: 'اكتب الرقم بالأرقام فقط.',
    sending: 'لحظة…', saved: 'حُفظ.', copied: 'نُسخ', hello: '، يا ',
    share: 'حصن: تطبيق يعينك على غضّ البصر ويغلق المحتوى الفاحش على هاتفك. مجاني بلا إعلانات. انضم لقائمة الانتظار: ',
  },
};
const lang = () => (document.documentElement.lang === 'ar' ? 'ar' : 'en');
const t = key => MSG[lang()][key];
const word = key => (lang() === 'ar' ? AR[key] : EN[key]) ?? EN[key];
const say = (el, text, good) => { el.textContent = text; el.dataset.state = good ? 'ok' : 'bad'; };

const read = () => { try { return JSON.parse(localStorage.getItem(STORE) || 'null'); } catch { return null; } };
const write = v => { try { localStorage.setItem(STORE, JSON.stringify(v)); } catch { /* private mode */ } };

// ---------- platform and wording ----------
const guessIos = /iPhone|iPad|iPod/.test(navigator.userAgent) || (/Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1);
if (guessIos) step1.platform.value = 'ios';
const platform = () => step1.platform.value === 'ios' ? 'ios' : 'android';

function paint() {
  const p = platform() === 'ios' ? 'ios' : 'android';
  step1.email.placeholder = word(p === 'ios' ? 'wlPhI' : 'wlPhA');
  card.querySelectorAll('[data-android]').forEach(el => { el.textContent = word(el.dataset[p]); });
  const stored = read();
  const shown = stored?.platform || p;
  card.querySelectorAll('[data-only]').forEach(el => { el.hidden = el.dataset.only !== shown; });
  if (stored?.code) fillDone(stored);
}
step1.addEventListener('change', e => { if (e.target.name === 'platform') paint(); });
new MutationObserver(paint).observe(document.documentElement, { attributes: true, attributeFilter: ['lang'] });

// ---------- Cloudflare Turnstile: loaded for this card only, shown only when Cloudflare doubts ----------
// It must never turn a person away: VPNs, content blockers and private browsers (common among the
// people Hisn is for) can make it fail. Then the card hides it and sends the sign-up without a
// token; the server keeps it, marked unverified, and the rate limit and hidden field still apply.
let widget = null;
let checkFailed = false;
const loadedAt = Date.now();
const giveUp = () => { checkFailed = true; try { if (widget !== null) window.turnstile.remove(widget); } catch { /* already gone */ } checkBox.hidden = true; };
const ts = document.createElement('script');
ts.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit';
ts.async = true;
ts.onload = () => {
  widget = window.turnstile.render(checkBox, { sitekey: checkBox.dataset.sitekey, appearance: 'interaction-only', language: lang(), action: 'waitlist',
    'error-callback': () => { giveUp(); return true; }, 'unsupported-callback': giveUp, 'timeout-callback': giveUp });
};
ts.onerror = () => { checkFailed = true; };
document.head.append(ts);
const tokenNow = () => { try { return widget !== null ? window.turnstile.getResponse(widget) || '' : ''; } catch { return ''; } };
async function waitForToken() {
  // Give a running check up to 6 s from page load (at least 1.5 s after the press), then go on without it.
  const until = Math.max(loadedAt + 6000, Date.now() + 1500);
  while (!checkFailed && !tokenNow() && Date.now() < until) await new Promise(r => setTimeout(r, 250));
  return tokenNow();
}

// ---------- email typos ----------
const DOMAINS = ['gmail.com', 'hotmail.com', 'outlook.com', 'yahoo.com', 'icloud.com', 'live.com', 'me.com', 'googlemail.com'];
function distance(a, b) {
  const d = Array.from({ length: a.length + 1 }, (_, i) => [i]);
  for (let j = 1; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) for (let j = 1; j <= b.length; j++) {
    d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
  }
  return d[a.length][b.length];
}
function suggest(email) {
  const at = email.lastIndexOf('@');
  if (at < 1) return null;
  const domain = email.slice(at + 1).toLowerCase();
  if (DOMAINS.includes(domain)) return null;
  let best = null, score = 3;
  for (const known of DOMAINS) {
    const s = Math.min(distance(domain, known), distance(domain, known.split('.')[0]) + (domain.includes('.') ? 1 : 0));
    if (s < score) { score = s; best = known; }
  }
  return best && score <= 2 ? email.slice(0, at + 1) + best : null;
}

// ---------- invite link and source ----------
const params = new URLSearchParams(location.search);
try {
  if (params.get('r')) sessionStorage.setItem('hisn-ref', params.get('r'));
  if (params.get('utm_source')) sessionStorage.setItem('hisn-src', params.get('utm_source'));
} catch { /* private mode */ }
const fromSession = k => { try { return sessionStorage.getItem(k) || ''; } catch { return ''; } };

// ---------- count of people before you (shown from 50 up) ----------
fetch('/api/stats').then(r => r.json()).then(s => {
  if (s.count) { $('wl-count-n').textContent = s.count.toLocaleString(lang() === 'ar' ? 'ar' : 'en'); $('wl-count').hidden = false; }
}).catch(() => {});

// ---------- step 1 ----------
let typoShown = '';
const button1 = step1.querySelector('.wl-btn');
function busy(button, on) {
  button.disabled = on;
  if (on) { button.dataset.label = button.innerHTML; button.innerHTML = '<i class="wl-spin" aria-hidden="true"></i><span></span>'; button.lastChild.textContent = t('sending'); }
  else if (button.dataset.label) button.innerHTML = button.dataset.label;
}

step1.addEventListener('submit', async event => {
  event.preventDefault();
  const pill = step1.querySelector('.wl-pill');
  const email = step1.email.value.trim();
  pill.classList.remove('bad');
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email) && !suggest(email)) { pill.classList.add('bad'); say(msg1, t('email')); step1.email.focus(); return; }
  const fix = suggest(email);
  if (fix && typoShown !== email) {
    typoShown = email;
    pill.classList.add('bad');
    msg1.textContent = t('typo') + ' ';
    const b = document.createElement('button'); b.type = 'button'; b.textContent = fix;
    b.addEventListener('click', () => { step1.email.value = fix; msg1.textContent = ''; pill.classList.remove('bad'); step1.email.focus(); });
    msg1.append(b, lang() === 'ar' ? '؟' : '?');
    msg1.dataset.state = 'bad';
    return;
  }
  msg1.textContent = '';
  busy(button1, true);
  try {
    const token = await waitForToken();
    const res = await fetch('/api/join', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, platform: platform(), consent: 'yes', token, website: step1.website.value, ref: fromSession('hisn-ref'), source: fromSession('hisn-src') || (fromSession('hisn-ref') ? 'invite' : ''), lang: lang() }),
    });
    const out = await res.json().catch(() => ({}));
    if (!res.ok || !out.ok) { say(msg1, t(['email', 'consent', 'check'].includes(out.error) ? out.error : 'error')); return; }
    const state = { code: out.code, place: out.place, invited: out.invited || 0, platform: platform() };
    if (out.key) state.key = out.key;
    write(state);
    if (out.existed || !out.key) showDone(state);
    else showStep2(state);
  } catch {
    say(msg1, t('error'));
  } finally {
    busy(button1, false);
    if (!checkFailed && widget !== null) { try { window.turnstile.reset(widget); } catch { /* gone */ } }
  }
});

// ---------- step 2 ----------
const COUNTRIES = [
  ['JO', '962', 'Asia/Amman'], ['SA', '966', 'Asia/Riyadh'], ['AE', '971', 'Asia/Dubai'], ['KW', '965', 'Asia/Kuwait'],
  ['QA', '974', 'Asia/Qatar'], ['BH', '973', 'Asia/Bahrain'], ['OM', '968', 'Asia/Muscat'], ['EG', '20', 'Africa/Cairo'],
  ['IQ', '964', 'Asia/Baghdad'], ['SY', '963', 'Asia/Damascus'], ['LB', '961', 'Asia/Beirut'], ['PS', '970', 'Asia/Gaza Asia/Hebron'],
  ['YE', '967', 'Asia/Aden'], ['MA', '212', 'Africa/Casablanca'], ['DZ', '213', 'Africa/Algiers'], ['TN', '216', 'Africa/Tunis'],
  ['LY', '218', 'Africa/Tripoli'], ['SD', '249', 'Africa/Khartoum'], ['SO', '252', 'Africa/Mogadishu'], ['TR', '90', 'Europe/Istanbul'],
  ['PK', '92', 'Asia/Karachi'], ['IN', '91', 'Asia/Kolkata Asia/Calcutta'], ['BD', '880', 'Asia/Dhaka'], ['ID', '62', 'Asia/Jakarta'],
  ['MY', '60', 'Asia/Kuala_Lumpur'], ['NG', '234', 'Africa/Lagos'], ['DE', '49', 'Europe/Berlin'], ['AT', '43', 'Europe/Vienna'],
  ['CH', '41', 'Europe/Zurich'], ['NL', '31', 'Europe/Amsterdam'], ['BE', '32', 'Europe/Brussels'], ['FR', '33', 'Europe/Paris'],
  ['GB', '44', 'Europe/London'], ['SE', '46', 'Europe/Stockholm'], ['IT', '39', 'Europe/Rome'], ['ES', '34', 'Europe/Madrid'],
  ['US', '1', 'America/'], ['AU', '61', 'Australia/'],
];
const flag = cc => String.fromCodePoint(...[...cc].map(c => 0x1f1a5 + c.charCodeAt(0)));
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone || '';
const guessed = COUNTRIES.find(([, , zones]) => zones.split(' ').some(z => z.endsWith('/') ? zone.startsWith(z) : zone === z));
for (const [cc, code] of COUNTRIES) {
  const o = document.createElement('option');
  o.value = '+' + code; o.textContent = flag(cc) + '  +' + code;
  if (guessed && guessed[0] === cc) o.selected = true;
  step2.cc.append(o);
}
step2.phone.addEventListener('input', () => {
  const clean = step2.phone.value.replace(/\D/g, '').replace(/^0+/, '');
  if (clean !== step2.phone.value) step2.phone.value = clean;
});
step2.querySelectorAll('.wl-chips').forEach(group => {
  group.addEventListener('click', e => {
    const b = e.target.closest('button'); if (!b) return;
    const on = b.getAttribute('aria-pressed') !== 'true';
    group.querySelectorAll('button').forEach(x => x.setAttribute('aria-pressed', 'false'));
    b.setAttribute('aria-pressed', String(on));
  });
  group.querySelectorAll('button').forEach(x => x.setAttribute('aria-pressed', 'false'));
});
const chip = name => step2.querySelector(`.wl-chips[data-name="${name}"] button[aria-pressed="true"]`)?.dataset.v || '';

function showStep2(state) {
  step1.hidden = true; done.hidden = true; step2.hidden = false;
  card.querySelectorAll('.wl-place-n').forEach(el => { el.textContent = '#' + state.place; });
  paint();
  step2.name.focus({ preventScroll: true });
}

step2.addEventListener('submit', async event => {
  event.preventDefault();
  const state = read() || {};
  const digits = step2.phone.value;
  if (digits && !/^\d{6,14}$/.test(digits)) { say(msg2, t('phone')); step2.phone.focus(); return; }
  const button = step2.querySelector('.wl-btn');
  busy(button, true);
  try {
    const res = await fetch('/api/details', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ key: state.key, name: step2.name.value.trim(), phone: digits ? step2.cc.value + digits : '', phone_brand: chip('phone_brand'), heard: chip('heard') }),
    });
    const out = await res.json().catch(() => ({}));
    if (!res.ok || !out.ok) { say(msg2, t(out.error === 'phone' ? 'phone' : 'error')); return; }
    Object.assign(state, { place: out.place, invited: out.invited, name: step2.name.value.trim() || state.name });
    delete state.key;
    write(state);
    showDone(state);
  } catch {
    say(msg2, t('error'));
  } finally {
    busy(button, false);
  }
});
$('wl-skip').addEventListener('click', () => { const s = read() || {}; delete s.key; write(s); showDone(s); });

// ---------- done ----------
function fillDone(state) {
  const link = 'hisn.me/r/' + state.code;
  $('wl-link-text').textContent = link;
  $('wl-wa').href = 'https://wa.me/?text=' + encodeURIComponent(t('share') + 'https://' + link);
  $('wl-invited').textContent = String(state.invited || 0);
  card.querySelectorAll('.wl-place-n').forEach(el => { el.textContent = '#' + state.place; });
  done.querySelector('.wl-hello').textContent = state.name ? t('hello') + state.name : '';
  done.querySelectorAll('[data-android]').forEach(el => { el.textContent = word(el.dataset[state.platform === 'ios' ? 'ios' : 'android']); });
}
function showDone(state) {
  step1.hidden = true; step2.hidden = true; done.hidden = false;
  fillDone(state);
}
$('wl-copy').addEventListener('click', async () => {
  const text = 'https://' + $('wl-link-text').textContent;
  try { await navigator.clipboard.writeText(text); } catch { /* the link stays visible to copy by hand */ }
  const label = $('wl-copy').querySelector('span'); const before = label.textContent;
  label.textContent = t('copied'); setTimeout(() => { label.textContent = before; }, 1500);
});

// ---------- returning visitor ----------
const saved = read();
if (saved?.code) {
  showDone(saved);
  fetch('/api/me?c=' + encodeURIComponent(saved.code)).then(r => r.json()).then(out => {
    if (out.ok) { Object.assign(saved, { place: out.place, invited: out.invited }); write(saved); fillDone(saved); }
  }).catch(() => {});
}
paint();
