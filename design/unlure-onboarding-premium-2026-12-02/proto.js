/* Unlure setup, premium pass: a working prototype of all 37 steps + 4 chapter moments. */
(() => {
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
/* Jar art, colour-graded (deeper shadows, warmer gold, cleaner greens). */
const GRADED = new Set(['base', 'seed', 'sapling', 'tree', 'gold', 'cracked']);
const J = (n, w, cls = '') => `<img class="jar ${cls}" src="art/jar/${n}${GRADED.has(n) ? '-g' : ''}.webp" width="${w}" height="${w}" alt="">`;
// Small objects sit on a lit stone plate so they share one size, one light and one ground; large ones stand bare.
/* Icons. "normal": clean filled glyphs in gold on a soft gold tile (the owner's ask, 29 Nov). "brass": the painted objects. */
let ICONS = 'normal';
const D = '#1c1404';
const GLYPH = {
  shield: `<path d="M12 2l8 3v6.2c0 5-3.4 9.4-8 10.8-4.6-1.4-8-5.8-8-10.8V5z"/><path d="M8.3 11.8l2.6 2.6 4.8-5" fill="none" stroke="${D}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>`,
  hourglass: `<path d="M6 2h12v2.5c0 3.2-2.6 5.6-4.6 7.5 2 1.9 4.6 4.3 4.6 7.5V22H6v-2.5c0-3.2 2.6-5.6 4.6-7.5C8.6 10.1 6 7.7 6 4.5z"/><path d="M9 19.5c.6-1.8 2-2.8 3-2.8s2.4 1 3 2.8z" fill="${D}"/>`,
  sprout: `<path d="M11 22v-7.2C6.6 14.8 3.5 11.7 3.5 7.3c4.4 0 7.5 3.1 7.5 7.5h.2c0-5.2 3.4-8.8 9.3-8.8 0 5.6-3.5 9-8 9.3V22z"/>`,
  eye: `<circle cx="12" cy="12" r="10"/><text x="12" y="15.4" text-anchor="middle" font-family="DM Sans,system-ui,sans-serif" font-weight="800" font-size="9.6" letter-spacing="-.4" fill="${D}">18+</text>`,
  phone: `<rect x="6" y="2" width="12" height="20" rx="3"/><rect x="10" y="18.2" width="4" height="1.4" rx=".7" fill="${D}"/>`,
  moon: `<path d="M20.5 15A9 9 0 0 1 9 3.5 9 9 0 1 0 20.5 15z"/>`,
  bed: `<path d="M2.5 7v13h2v-3h15v3h2v-6.5A3.5 3.5 0 0 0 18 10h-7v5H4.5V7z"/><circle cx="7.5" cy="12" r="2.2"/>`,
  heart: `<path d="M12 21s-8.5-5.3-8.5-11.2A4.8 4.8 0 0 1 12 6.6a4.8 4.8 0 0 1 8.5 3.2C20.5 15.7 12 21 12 21z"/>`,
  briefcase: `<path d="M9 4h6a2 2 0 0 1 2 2v1h3a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h3V6a2 2 0 0 1 2-2zm0 3h6V6H9z" fill-rule="evenodd"/><rect x="2" y="12" width="20" height="1.6" fill="${D}"/>`,
  pause: `<circle cx="12" cy="12" r="10"/><rect x="8.6" y="7.5" width="2.4" height="9" rx="1" fill="${D}"/><rect x="13" y="7.5" width="2.4" height="9" rx="1" fill="${D}"/>`,
  lock: `<path d="M7 10V7.5a5 5 0 0 1 10 0V10" fill="none" stroke="#e7c684" stroke-width="2.2"/><rect x="4.5" y="10" width="15" height="11" rx="2.6"/><circle cx="12" cy="15.2" r="1.6" fill="${D}"/>`,
  bolt: `<path d="M13.5 2L4.5 13.8H11L10 22l9.5-12H13z"/>`,
  globe: `<circle cx="12" cy="12" r="10"/><path d="M2 12h20M12 2c3 3 3 17 0 20M12 2c-3 3-3 17 0 20" fill="none" stroke="${D}" stroke-width="1.5"/>`,
  notebook: `<path d="M4 4a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2h-5l-4.5 3.5V19H6a2 2 0 0 1-2-2z"/><text x="12" y="13.6" text-anchor="middle" font-family="DM Sans,system-ui,sans-serif" font-weight="700" font-size="7" fill="${D}">18+</text>`,
  appplay: `<rect x="2.5" y="4.5" width="19" height="15" rx="4"/><path d="M10 9l5 3-5 3z" fill="${D}"/>`,
  appcam: `<path d="M8.5 5l1.5-2h4l1.5 2H19a2.5 2.5 0 0 1 2.5 2.5v10A2.5 2.5 0 0 1 19 20H5a2.5 2.5 0 0 1-2.5-2.5v-10A2.5 2.5 0 0 1 5 5z"/><circle cx="12" cy="12.5" r="3.8" fill="${D}"/><circle cx="12" cy="12.5" r="2.2"/>`,
  chat: `<path d="M4 4h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9l-5 4v-4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"/><circle cx="8" cy="11" r="1.3" fill="${D}"/><circle cx="12" cy="11" r="1.3" fill="${D}"/><circle cx="16" cy="11" r="1.3" fill="${D}"/>`,
  map: `<path d="M12 2a7 7 0 0 0-7 7c0 5.2 7 13 7 13s7-7.8 7-13a7 7 0 0 0-7-7z"/><circle cx="12" cy="9" r="2.6" fill="${D}"/>`,
  music: `<path d="M9 17.5V5l11-2.5v12"/><circle cx="6.5" cy="17.5" r="3"/><circle cx="17.5" cy="14.5" r="3"/><path d="M9 5l11-2.5v3L9 8z"/>`,
  book: `<path d="M2 5c3-1.5 6.5-1.5 9.2.5V21c-2.7-2-6.2-2-9.2-.5zM22 5c-3-1.5-6.5-1.5-9.2.5V21c2.7-2 6.2-2 9.2-.5z"/>`,
  lifebuoy: `<path fill-rule="evenodd" d="M12 2a10 10 0 1 1 0 20 10 10 0 0 1 0-20zm0 5.5a4.5 4.5 0 1 0 0 9 4.5 4.5 0 0 0 0-9z"/><path d="M5 5l3.8 3.8M19 5l-3.8 3.8M5 19l3.8-3.8M19 19l-3.8-3.8" stroke="${D}" stroke-width="2.2"/>`,
  bell: `<path d="M12 2.5a1.5 1.5 0 0 1 1.5 1.5v.6A6.5 6.5 0 0 1 18.5 11v4l1.8 2.4a.8.8 0 0 1-.6 1.3H4.3a.8.8 0 0 1-.6-1.3L5.5 15v-4a6.5 6.5 0 0 1 5-6.4V4A1.5 1.5 0 0 1 12 2.5z"/><path d="M9.5 20a2.5 2.5 0 0 0 5 0z"/>`,
  pencil: `<path d="M4 20l1-5L16 4l4 4L9 19z"/><path d="M14 6l4 4" stroke="${D}" stroke-width="1.6"/>`,
  sun: `<circle cx="12" cy="12" r="5"/><path d="M12 1.5v3M12 19.5v3M1.5 12h3M19.5 12h3M4.6 4.6l2.1 2.1M17.3 17.3l2.1 2.1M4.6 19.4l2.1-2.1M17.3 6.7l2.1-2.1" stroke="#e7c684" stroke-width="2" stroke-linecap="round"/>`
};
/* Standard phone icons (Material Symbols Rounded, filled), not hand-drawn. */
const MSR = { shield: 'verified_user', hourglass: 'hourglass_top', sprout: 'psychiatry', eye: 'no_adult_content', phone: 'smartphone', moon: 'bedtime', bed: 'bed', heart: 'favorite', briefcase: 'work', pause: 'pause_circle', lock: 'lock', bolt: 'bolt', globe: 'public', notebook: 'sticky_note_2', appplay: 'smart_display', appcam: 'photo_camera', chat: 'chat', map: 'location_on', music: 'music_note', book: 'menu_book', lifebuoy: 'support', bell: 'notifications', pencil: 'edit', sun: 'light_mode' };
/* Brass objects, shown whole and free-standing (no tile, no crop), with a soft gold floor glow. */
/* "adult": the brass eye, crossed out by a gold strike (the problem, closed). */
const glyph = (n, size) => n === 'adult'
  ? `<span class="bobj" style="width:${size}px;height:${size}px;position:relative"><img src="art/obj/eye.webp" alt="" style="filter:saturate(.8) brightness(.9) drop-shadow(0 5px 7px rgba(0,0,0,.55))"><i style="position:absolute;left:4%;right:4%;top:50%;height:${Math.max(2.5, size * .085)}px;margin-top:-${Math.max(1.25, size * .042)}px;border-radius:9px;background:linear-gradient(90deg,#e7c684,#f6dfa6);box-shadow:0 0 ${size * .12}px rgba(231,198,132,.75),0 1px 2px rgba(0,0,0,.5);transform:rotate(-38deg)"></i></span>`
  : `<span class="bobj" style="width:${size}px;height:${size}px"><img src="art/obj/${n}.webp" alt=""></span>`;
const O = (n, size) => glyph(n, size || 64);
/* Lit stage around a hero jar: beam, rays, glow, orbiting sparks, motes. */
/* Lights that wander. Each one drifts on its own slow, never-repeating path (three sine waves with random speeds
   and phases, new on every load), and swells and dims on its own time, so the background never loops. */
const ORBS = (n = 8) => Array.from({ length: n }, (_, i) => { const big = i === 0, a = (i / n) * Math.PI * 2, d = big ? 0 : 28 + (i * 37) % 16, sz = big ? 300 : 70 + (i * 53) % 90; return `<i class="orb" data-big="${big ? 1 : ''}" style="left:${50 + Math.cos(a) * d}%;top:${50 + Math.sin(a) * d}%;width:${sz}px;height:${sz}px;margin:${-sz / 2}px 0 0 ${-sz / 2}px"></i>`; }).join('');
(function wander() {
  const rnd = (a, b) => a + Math.random() * (b - a);
  const tick = now => { const t = now / 1000;
    if (!reduce) document.querySelectorAll('.orb').forEach(o => {
      let k = o._k; if (!k) { const big = !!o.dataset.big; k = o._k = { f: [rnd(.025, .07), rnd(.05, .13), rnd(.14, .24), rnd(.02, .06), rnd(.06, .12), rnd(.13, .21)], p: Array.from({ length: 8 }, () => rnd(0, 6.283)), amp: big ? 16 : rnd(22, 44), of: rnd(.04, .1), sf: rnd(.03, .08), o0: big ? .75 : rnd(.35, .75) }; }
      const x = (Math.sin(t * k.f[0] + k.p[0]) + .6 * Math.sin(t * k.f[1] + k.p[1]) + .3 * Math.sin(t * k.f[2] + k.p[2])) * k.amp;
      const y = (Math.sin(t * k.f[3] + k.p[3]) + .6 * Math.sin(t * k.f[4] + k.p[4]) + .3 * Math.sin(t * k.f[5] + k.p[5])) * k.amp;
      const sc = 1 + .22 * Math.sin(t * k.sf + k.p[6]) + .08 * Math.sin(t * k.sf * 2.7 + k.p[2]);
      const op = k.o0 * (.62 + .38 * Math.sin(t * k.of + k.p[7]) * Math.sin(t * k.of * .37 + k.p[1]));
      o.style.transform = `translate(${x.toFixed(1)}px,${y.toFixed(1)}px) scale(${sc.toFixed(3)})`; o.style.opacity = op.toFixed(3);
    });
    requestAnimationFrame(tick); };
  requestAnimationFrame(tick);
})();
const STAGE = (inner, r = 150, motes = 10) => `<div class="hstage"><i class="st-beam"></i><i class="st-rays">${ORBS()}</i><i class="st-glow"></i><i class="st-floor"></i><div class="st-orbit">${[[0, 9], [-3, 9], [-6, 9], [-1.5, 13], [-8, 13]].map(([dl, d], k) => `<b style="--r:${r + (k % 2) * 18}px;--d:${d}s;--dl:${dl}s"></b>`).join('')}</div>${inner}${Array.from({ length: motes }, (_, i) => `<b class="mote" style="left:${14 + (i * 37) % 72}%;animation-delay:${(i * 0.9) % 7}s;animation-duration:${5 + (i % 4)}s;width:${2 + (i % 3)}px;height:${2 + (i % 3)}px"></b>`).join('')}</div>`;
const T = (n, w) => `<img src="art/trees/${n}.webp" width="${w}" height="${w}" alt="" style="display:block;object-fit:contain">`;
const LOCK = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>';
const priv = t => `<p class="priv">${LOCK}<span>${t}</span></p>`;
const fmt = m => `${String(Math.floor(m / 60) % 24).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;

const S0 = () => ({
  name: 'Sam', age: '25–34', goals: new Set(['adult', 'time']), when: new Set(['night', 'bored']), feel: new Set(['Tired', 'Behind on things']),
  hours: 3, sw: { sites: false, apps: false, words: false }, apps: new Set(['YouTube', 'TikTok']),
  firm: { YouTube: new Set(['wait', 'close']), TikTok: new Set(['close']), Instagram: new Set(['wait']), Snapchat: new Set(['wait']), X: new Set(['limit']) }, waitSec: { YouTube: 10, TikTok: 10, Instagram: 10, Snapchat: 10, X: 10 }, limitMin: { YouTube: 45, TikTok: 30, Instagram: 30, Snapchat: 30, X: 20 }, scrollMin: { YouTube: 15, TikTok: 10, Instagram: 10, Snapchat: 10, X: 10 }, tryApp: 'YouTube', bed: 23 * 60, wake: 7 * 60, sleepSet: false,
  quiet: [23 * 60, 7 * 60], note: 'You’ll be tired tomorrow.', instead: new Set(['Read', 'See friends']), tree: 'oak', planted: false
});
let S = S0();
const PLANTED = new Date();
const dShort = d => d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
const dLong = d => d.toLocaleDateString('en-GB', { day: 'numeric', month: 'long' });
const greatDay = () => { const d = new Date(PLANTED); d.setDate(d.getDate() + 30); return d; };
/* The brass plaque under the jar: the day the seed was planted, and the name once it is known. */
const PLAQUE = (bare) => `<div class="plq" style="display:inline-block;padding:7px 18px 8px;border-radius:9px;background:linear-gradient(180deg,#f3dfa8,#c99a45 55%,#8e6526);box-shadow:inset 0 1px 0 rgba(255,250,230,.8),inset 0 -2px 3px rgba(80,50,10,.5),0 8px 18px rgba(0,0,0,.6);text-align:center;color:#4a3410;text-shadow:0 1px 0 rgba(255,240,200,.6)">${S.name && !bare ? `<b style="display:block;font:500 16px var(--serif);letter-spacing:.04em">${S.name.replace(/</g, '&lt;')}</b>` : ''}<span style="font:600 11px var(--sans);letter-spacing:.16em;text-transform:uppercase">Planted ${dShort(PLANTED)}</span></div>`;
const days = () => Math.floor(S.hours * 365 / 24);
const life = () => (((75 - ({ 'Under 18': 16, '18–24': 21, '25–34': 30, '35–44': 40, '45–54': 50, '55 or older': 60 }[S.age] || 30)) * S.hours / 24).toFixed(1));
const hoursTxt = () => (S.hours % 1 ? `${Math.floor(S.hours)} h ${Math.round(S.hours % 1 * 60)} m` : `${S.hours} h`);

/* ---------- footer ---------- */
function F(o) {
  return `<div class="foot">${o.fine ? `<div style="margin-bottom:12px">${o.fine}</div>` : ''}
    <button class="cta" id="cta" ${o.act ? `data-act="${o.act}"` : 'data-next'} ${o.disabled ? 'disabled' : ''}>${o.label}</button>
    ${o.quiet ? `<button class="quiet" ${o.qact ? `data-act="${o.qact}"` : 'data-next'}>${o.quiet}</button>` : ''}</div>`;
}

const CH = ['', 'Your problem', 'What it does', 'We can stop it', 'How it works', 'Your plan'];
const WHY = {
  demo: 'So you know exactly what will happen before you switch anything on. Nothing here blocks anything yet.',
  name: 'To put your name on your plan and your pause screen. Nothing else.',
  goals: 'Each goal pre-fills a real rule: quiet hours, a wait, a limit or the adult filter. You see and can change every one later.',
  when: 'Your answer sets when quiet hours start, so the apps sleep at the time you actually struggle.',
  feel: 'Your words appear on the pause and block screens. Hearing your own reason helps more than ours.',
  start: 'A real starting point makes progress real. The numbers come from Android, stay on this phone and are never scored.',
  why: 'These pages use your own numbers and answers, and only research with a named source. Nothing here is a score.',
  instead: 'On every pause you’ll see one of these as something to do instead. A next step works better than a stop sign.',
  apps: 'Only the apps you pick get a rule. Everything else on your phone stays exactly as it is.',
  quiet: 'During these hours the apps you picked stay closed. Calls, messages, maps and alarms always work.',
  note: 'A line written while calm is the strongest thing to read in a weak moment.',
  switches: 'Android requires these switches for any app that can close other apps or filter websites.',
  notify: 'Without notifications Unlure can’t tell you when Android stops a layer. We send three kinds and nothing else.',
  test: 'Seeing it work once builds trust faster than any explanation.',
  hold: 'Making a small, deliberate promise makes people likelier to keep going. It locks nothing.',
  def: 'You can change any of this later.'
};


/* Real screens. Android: captured from the app on the emulator on 29 Nov. iPhone: Screen Time draws the shield
   itself and the simulator cannot show it, so these are drawn from the app's real shield settings and words. */
let PLAT = 'and';
/* The app icons the real pause screen shows (Android reads the installed app's own icon). Simplified here. */
const APPICON = {
  YouTube: '<svg viewBox="0 0 24 24"><rect x="2" y="5" width="20" height="14" rx="4.5" fill="#ff0033"/><path d="M10 9l5 3-5 3z" fill="#fff"/></svg>',
  Instagram: '<svg viewBox="0 0 24 24"><defs><radialGradient id="igg" cx="30%" cy="107%" r="150%"><stop offset="0" stop-color="#fdf497"/><stop offset=".08" stop-color="#fdf497"/><stop offset=".45" stop-color="#fd5949"/><stop offset=".6" stop-color="#d6249f"/><stop offset=".9" stop-color="#285AEB"/></radialGradient></defs><rect x="2" y="2" width="20" height="20" rx="6" fill="url(#igg)"/><rect x="6.2" y="6.2" width="11.6" height="11.6" rx="3.6" fill="none" stroke="#fff" stroke-width="1.7"/><circle cx="12" cy="12" r="2.8" fill="none" stroke="#fff" stroke-width="1.7"/><circle cx="15.6" cy="8.4" r=".95" fill="#fff"/></svg>',
  Snapchat: '<svg viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#fffc00"/><path d="M12 5.6c2.3 0 3.7 1.7 3.7 3.8v1.6c.5.2 1.1 0 1.4.1.4.2.3.7-.2.9-.5.2-1.2.4-1.2.8.3 1.1 1.4 2.1 2.4 2.4.4.1.3.5-.1.7-.5.2-1.1.2-1.3.5-.1.3 0 .7-.4.8-.5.1-1.1-.2-1.8.1-.8.3-1.3 1.1-2.5 1.1s-1.7-.8-2.5-1.1c-.7-.3-1.3 0-1.8-.1-.4-.1-.3-.5-.4-.8-.2-.3-.8-.3-1.3-.5-.4-.2-.5-.6-.1-.7 1-.3 2.1-1.3 2.4-2.4 0-.4-.7-.6-1.2-.8-.5-.2-.6-.7-.2-.9.3-.1.9.1 1.4-.1V9.4c0-2.1 1.4-3.8 3.7-3.8z" fill="#fff" stroke="#111" stroke-width=".7"/></svg>',
  X: '<svg viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#000" stroke="#333" stroke-width=".6"/><path d="M7 6.5h3l7 11h-3zM16.6 6.5L7.4 17.5" fill="#fff" stroke="#fff" stroke-width="1.1" stroke-linejoin="round"/></svg>',
  TikTok: '<svg viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#111"/><path d="M13.6 5.5h2.1c.2 1.5 1.2 2.6 2.7 2.8v2.1c-1 0-2-.3-2.8-.9v4.6a3.9 3.9 0 1 1-3.4-3.9v2.2a1.8 1.8 0 1 0 1.4 1.7z" fill="#25f4ee" transform="translate(-.5 -.4)"/><path d="M13.6 5.5h2.1c.2 1.5 1.2 2.6 2.7 2.8v2.1c-1 0-2-.3-2.8-.9v4.6a3.9 3.9 0 1 1-3.4-3.9v2.2a1.8 1.8 0 1 0 1.4 1.7z" fill="#fe2c55" transform="translate(.5 .4)"/><path d="M13.6 5.5h2.1c.2 1.5 1.2 2.6 2.7 2.8v2.1c-1 0-2-.3-2.8-.9v4.6a3.9 3.9 0 1 1-3.4-3.9v2.2a1.8 1.8 0 1 0 1.4 1.7z" fill="#fff"/></svg>'
};
/* Patches over the real Android pause screen so it can name the app picked; positions and colours measured from the capture. */
const appIc = (n, px) => `<span style="width:${px}px;height:${px}px;display:block;flex:none;filter:drop-shadow(0 4px 6px rgba(0,0,0,.5))">${APPICON[n]}</span>`;
const homePatch = app => app === 'YouTube' ? '' : `
  <span style="position:absolute;left:77%;top:63.2%;width:14.6%;aspect-ratio:1;border-radius:50%;background:#fff;display:grid;place-items:center"><span style="width:72%;height:72%;display:block">${APPICON[app]}</span></span>
  <span style="position:absolute;left:73.5%;width:22%;top:70.8%;height:2.3%;background:rgb(15,16,24);display:grid;place-items:center;font:500 3.6cqw var(--sans);color:#fff">${app}</span>`;
/* Patch over the real iPhone home screen (simulator capture): the picked app sits in the top-right slot. */
const homePatchIos = app => `
  <span style="position:absolute;left:74.8%;top:20.9%;width:19.6%;height:11.6%;backdrop-filter:blur(10px);-webkit-backdrop-filter:blur(10px);-webkit-mask:radial-gradient(closest-side,#000 70%,transparent);mask:radial-gradient(closest-side,#000 70%,transparent)"></span>
  <span style="position:absolute;left:76.6%;top:21.8%;width:15.8%;aspect-ratio:1;border-radius:23%;overflow:hidden;box-shadow:0 2px 6px rgba(0,0,0,.18)"><span style="display:block;width:100%;height:100%;transform:scale(1.2)">${APPICON[app]}</span></span>
  <span style="position:absolute;left:72%;width:25.2%;top:29.6%;text-align:center;font:500 2.9cqw -apple-system,'SF Pro Text',var(--sans);color:#fff;text-shadow:0 1px 3px rgba(0,0,0,.35)">${app}</span>`;
const waitPatch = app => app === 'YouTube' ? '' : `
  <div style="position:absolute;left:30%;right:30%;top:10.2%;height:3.2%;background:#090909;display:flex;align-items:center;justify-content:center;gap:2.4cqw">
    <span style="width:7cqw;height:7cqw;border-radius:50%;background:#fff;display:grid;place-items:center"><span style="width:5.2cqw;height:5.2cqw;display:block">${APPICON[app]}</span></span>
    <span style="font:600 4.4cqw var(--sans);color:rgb(150,150,150)">${app}</span></div>
  <div style="position:absolute;left:27%;right:27%;top:84.2%;height:2.9%;border-radius:2cqw;background:linear-gradient(180deg,rgb(234,204,146),rgb(223,187,118));display:grid;place-items:center;font:600 4.4cqw var(--sans);color:#1c1404">Close ${app}</div>`;

/* A real-looking browser for the adult film: Chrome on Android (address bar on top),
   Safari on iPhone (iOS 26: floating address bar at the bottom). The address is never shown: dots only. */
const BROWSER = (plat, inner = '') => plat === 'and'
  ? `<div style="height:100%;display:flex;flex-direction:column;background:#202124;font-family:Roboto,var(--sans)">
      <div style="height:9cqw"></div>
      <div style="display:flex;align-items:center;gap:3cqw;padding:2cqw 3cqw">
        <svg viewBox="0 0 24 24" style="width:6cqw;height:6cqw;fill:#c4c7c5"><path d="M12 3l9 8h-3v9h-5v-6h-2v6H6v-9H3z"/></svg>
        <div style="flex:1;height:10cqw;border-radius:6cqw;background:#303134;display:flex;align-items:center;gap:2cqw;padding:0 3cqw;color:#e3e3e3;font:400 4.2cqw Roboto,var(--sans)"><svg viewBox="0 0 24 24" style="width:4cqw;height:4cqw;fill:#c4c7c5"><path d="M7 10V8a5 5 0 0 1 10 0v2h1v11H6V10zm2 0h6V8a3 3 0 0 0-6 0z"/></svg><span class="burl"></span><i class="bcar" style="width:.4cqw;height:4.6cqw;background:#8ab4f8"></i></div>
        <span style="width:5.6cqw;height:5.6cqw;border:.5cqw solid #c4c7c5;border-radius:1.2cqw;display:grid;place-items:center;font:600 3cqw Roboto;color:#c4c7c5">3</span>
        <svg viewBox="0 0 24 24" style="width:5cqw;height:5cqw;fill:#c4c7c5"><circle cx="12" cy="5" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="12" cy="19" r="2"/></svg></div>
      <div style="height:.8cqw;background:#303134"><i class="bprog" style="display:block;height:100%;width:0;background:#8ab4f8"></i></div>
      <div style="flex:1;background:#fff;position:relative;overflow:hidden">${inner}</div></div>`
  : `<div style="height:100%;position:relative;background:#fff;font-family:-apple-system,var(--sans)">
      <div style="position:absolute;inset:0;overflow:hidden">${inner}</div>
      <div style="position:absolute;left:3cqw;right:3cqw;bottom:6cqw;height:12cqw;border-radius:7cqw;background:rgba(245,245,247,.82);backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);box-shadow:0 2cqw 6cqw rgba(0,0,0,.18),inset 0 0 0 .3cqw rgba(255,255,255,.7);display:flex;align-items:center;gap:2.4cqw;padding:0 4cqw;color:#111;font:500 4.2cqw -apple-system,var(--sans)">
        <b style="font:600 4cqw -apple-system;color:#111">aA</b><span style="flex:1;display:flex;align-items:center;justify-content:center;gap:1.5cqw"><svg viewBox="0 0 24 24" style="width:3.4cqw;height:3.4cqw;fill:#555"><path d="M7 10V8a5 5 0 0 1 10 0v2h1v11H6V10zm2 0h6V8a3 3 0 0 0-6 0z"/></svg><span class="burl"></span><i class="bcar" style="width:.4cqw;height:4.6cqw;background:#0a84ff"></i></span>
        <svg viewBox="0 0 24 24" style="width:4.6cqw;height:4.6cqw;fill:none;stroke:#111;stroke-width:2"><path d="M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7"/></svg></div>
      <i class="bprog" style="position:absolute;left:8cqw;bottom:6.2cqw;height:.6cqw;width:0;max-width:84cqw;background:#0a84ff;border-radius:1cqw"></i></div>`;
const PAGE_SKEL = `<div style="padding:5cqw;display:flex;flex-direction:column;gap:3cqw">${[70, 100, 100, 46].map((w, i) => `<i style="display:block;height:${i === 1 ? 34 : 4}cqw;width:${w}%;border-radius:2cqw;background:#e8e8ea"></i>`).join('')}</div>`;
/* A short trip out of Unlure and back, played over the whole phone: each scene is [html, ms].
   At the end Unlure comes back by itself (Android: it watches for the permission / the pause screen and
   brings itself to the front; iPhone: Screen Time asks inside Unlure, so there is nothing to come back from). */
function trip(api, scenes, done) {
  const ph = $('#phone'), o = document.createElement('div');
  o.style.cssText = 'position:absolute;inset:0;z-index:60;background:#000;border-radius:inherit;overflow:hidden;animation:tripIn .35s cubic-bezier(.2,.8,.2,1) both';
  ph.append(o); let t = 0;
  scenes.forEach(([html, ms]) => { api.after(() => { o.innerHTML = html; }, t); t += ms; });
  api.after(() => { o.innerHTML += `<div style="position:absolute;left:50%;top:44%;transform:translate(-50%,-50%);padding:12px 18px;border-radius:99px;background:rgba(20,18,14,.92);box-shadow:inset 0 0 0 1px rgba(231,198,132,.4);color:var(--gold2);font:600 13px var(--sans);white-space:nowrap;animation:rise .3s ease both">Back to Unlure…</div>`; }, t);
  api.after(() => { o.style.animation = 'tripOut .4s ease both'; }, t + 700);
  api.after(() => { o.remove(); done && done(); }, t + 1100);
  api.onLeave(() => o.remove());
}
const SETTINGS_ROW = (title, row, on) => `<div style="height:100%;background:${PLAT === 'and' ? '#1b1b1f' : '#000'};padding:56px 18px 0;font-family:${PLAT === 'and' ? 'Roboto,' : '-apple-system,'}var(--sans)">
  <p style="font:400 22px var(--sans);color:#e6e1e5">${title}</p>
  <div style="margin-top:22px;display:flex;align-items:center;gap:12px;padding:14px 16px;border-radius:${PLAT === 'and' ? '20px' : '12px'};background:${PLAT === 'and' ? '#2b2930' : '#1c1c1e'}">
    <span style="width:30px;height:30px;border-radius:8px;background:radial-gradient(circle at 40% 35%,#f3dfa8,#b8914a);display:grid;place-items:center;color:#1c1404;font:700 13px var(--sans)">U</span>
    <span style="flex:1;color:#e6e1e5;font-size:15px">${row}</span>
    <i class="tg ${on ? 'on' : ''}" style="transition:all .3s"></i></div>
  <p style="margin-top:14px;font-size:12px;color:#938f99;line-height:1.4">${PLAT === 'and' ? 'Allow tracking of which apps you use, and how often.' : ''}</p></div>`;
const iShield = (icon, title, sub, primary, secondary) => `<div style="height:100%;background:#09090a;display:flex;flex-direction:column;align-items:center;padding:0 16px 22px;text-align:center">
  <div style="flex:1"></div>${icon}
  <p style="font:700 17px/1.2 -apple-system,'SF Pro Display',var(--sans);color:#f3ead8;margin-top:12px">${title}</p>
  <p style="font:400 11.5px/1.35 -apple-system,var(--sans);color:rgba(243,234,216,.62);margin-top:6px">${sub}</p>
  <div style="flex:1.2"></div>
  <div class="ibtn" style="width:100%;padding:11px;border-radius:12px;background:#e7c684;color:#1c1404;font:600 13px -apple-system,var(--sans)">${primary}</div>
  ${secondary ? `<div class="ibtn2" style="padding:10px 0 0;font:500 12.5px -apple-system,var(--sans);color:#e7c684">${secondary}</div>` : ''}</div>`;
const SF_PAUSE = '<svg width="46" height="46" viewBox="0 0 46 46"><circle cx="23" cy="23" r="21" fill="#e7c684"/><rect x="16" y="13" width="5" height="20" rx="2" fill="#09090a"/><rect x="25" y="13" width="5" height="20" rx="2" fill="#09090a"/></svg>';
const SF_GLASS = '<svg width="40" height="46" viewBox="0 0 40 46" fill="none" stroke="#e7c684" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h28M6 43h28M9 3c0 12 22 14 22 20S9 31 9 43M31 3c0 12-22 14-22 20s22 8 22 20"/><path d="M14 40c2-4 10-4 12 0z" fill="#e7c684"/></svg>';
const REAL = {
  adult: { and: 'and-adult', tap: null, tapIos: null, iosNote: 'Safari closed page, drawn from the extension', hl: { and: [35, 3, 94, 13], ios: [52, 6, 88, 15] },
    ios: () => BROWSER('ios', `<div style="height:100%;background:#0b0b0c;display:flex;flex-direction:column;padding:30px 14px 0">
      <p style="display:flex;justify-content:space-between;font:600 11px var(--sans);letter-spacing:.12em;text-transform:uppercase;color:var(--ink3)"><span style="color:var(--ink)">Unlure</span><span>Adult protection</span></p>
      ${J('cracked', 120)}
      <p style="font:400 19px/1.2 var(--serif);text-align:center">Closed.</p>
      
      <div style="margin-top:10px;padding:8px 10px;border-radius:10px;background:#18181a"><p style="font:600 8.5px var(--sans);letter-spacing:.1em;text-transform:uppercase;color:var(--gold)">Your reason</p><p style="font:400 12px var(--serif);margin-top:2px">“I want it out of my life”</p></div>
      <div style="margin-top:10px;padding:9px;border-radius:99px;background:var(--gold);color:var(--goldInk);font:600 11.5px var(--sans);text-align:center">Help now</div>
      
      <div style="margin-top:auto;margin-bottom:8px;padding:6px;border-radius:10px;background:#1c1c1e;font-size:11px;color:var(--ink3);text-align:center">◐  ·  Closed</div></div>`).replace('<span class="burl"></span>', '<span>Closed by Unlure</span>').replace('class="bcar"', 'class="bcar" hidden') },
  feed: { and: 'and-feed', tap: [58, 11], iosNote: 'Screen Time shield, drawn', hl: { and: [32.6, 3, 94, 8], ios: [77, 3, 94, 17] },
    ios: () => iShield(SF_PAUSE, 'Is this important?', 'TikTok', 'Close', 'Pause first') },
  breath: { and: 'and-wait', tap: [20, 15], homeAnd: [83, 64], homeIos: [84.6, 25.6], iosNote: 'real home screen, shield drawn from the app', hl: { and: [81.5, 3, 94, 8], ios: [77, 3, 94, 10] },
    ios: () => iShield(SF_PAUSE, 'Is this important?', '<span class="capp">YouTube</span>', 'Close', 'Pause first') },
  night: { and: 'and-quiet', tap: null, iosNote: 'Screen Time shield, drawn', hl: { and: [31, 2, 96, 7], ios: [48, 6, 88, 11] },
    ios: () => iShield(SF_GLASS, 'Quiet hours', 'This app is shielded during your quiet-hours window.', 'Close') }
};


/* A plain short-video feed for the glass page: no real brand, just how a feed looks. */
const FEED = [
  { bg: 'linear-gradient(160deg,#5a3b2a,#1d120c 70%)', user: '@cityrunner', cap: 'Wait for the end…', likes: '84K', com: '1.2K' },
  { bg: 'linear-gradient(160deg,#27405a,#0d1620 70%)', user: '@deepsea.daily', cap: 'Part 3 of 9', likes: '1.1M', com: '8K' },
  { bg: 'linear-gradient(160deg,#4a2d52,#170d1b 70%)', user: '@late.night.cook', cap: 'You won’t believe this', likes: '302K', com: '4K' },
  { bg: 'linear-gradient(160deg,#2f4a33,#0f1a11 70%)', user: '@trailcam', cap: 'Watch till the end', likes: '56K', com: '910' },
  { bg: 'linear-gradient(160deg,#5a4a26,#1c170b 70%)', user: '@fit.in.60', cap: 'Day 47 of trying', likes: '19K', com: '402' },
  { bg: 'linear-gradient(160deg,#3a3a40,#121214 70%)', user: '@quick.facts', cap: 'Follow for part 2', likes: '640K', com: '6K' }
];

/* ---------- mini films for "See it work" ---------- */
function film(kind) {
  const f = {
    adult: [
      BROWSER(PLAT, PAGE_SKEL),
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:20px;text-align:center;background:radial-gradient(70% 50% at 50% 35%,rgba(231,198,132,.18),transparent)">
        ${O('shield', 70)}<p style="font:400 20px var(--serif);margin-top:12px">Not this.</p>
        <p style="font-size:11.5px;color:var(--ink2);margin-top:6px">“I want it out of my life”</p>
        <div style="margin-top:16px;padding:8px 20px;border-radius:99px;background:var(--gold);color:var(--goldInk);font:600 12px var(--sans)">Breathe</div></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:20px;text-align:center">
        ${O('lock', 60)}<p style="font:400 17px/1.3 var(--serif);margin-top:12px">Nothing saved about what it was.</p><p style="font-size:11px;color:var(--ink3);margin-top:6px">No history, no screenshot, no list.</p></div>`],
    feed: [
      `<div style="padding:36px 0 0;height:100%"><div style="display:flex;justify-content:center;gap:16px;font:600 11.5px var(--sans)"><span style="color:var(--ink3)">Following</span><span class="tapme" style="border-bottom:2px solid #fff;padding-bottom:3px">For You</span></div>
        <div class="feedcard" style="top:62px;bottom:12px"></div></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:18px;text-align:center;background:radial-gradient(70% 50% at 50% 35%,rgba(231,198,132,.16),transparent)">
        ${J('seed', 110)}<p style="font:400 19px var(--serif);margin-top:2px">Feed closed</p>
        <p style="font:400 12.5px/1.35 var(--serif);color:var(--gold2);margin-top:8px">“Go to sleep. Tomorrow-you has a big day.”</p></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;justify-content:center;padding:18px;gap:8px">
        <p style="font:400 17px var(--serif);text-align:center;margin-bottom:6px">The rest still works</p>
        ${['Messages', 'Search', 'Your profile'].map(x => `<div style="display:flex;justify-content:space-between;padding:11px 12px;border-radius:12px;background:#1c1c1e;font-size:12px">${x}<span style="color:var(--gold)">✓</span></div>`).join('')}</div>`],
    breath: [
      `<div style="padding:46px 16px 0;display:grid;grid-template-columns:repeat(3,1fr);gap:14px;text-align:center;font-size:11px;color:var(--ink2)">
        ${[['appplay', 'YouTube', 1], ['appcam', 'Camera'], ['chat', 'Messages'], ['map', 'Maps'], ['music', 'Music'], ['book', 'Books']].map(([o, n, t]) => `<div class="${t ? 'tapme' : ''}" style="border-radius:14px;padding:4px 0">${O(o, 40)}<div style="margin-top:3px">${n}</div></div>`).join('')}</div>`,
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:12px">
        <div class="breathe" style="width:110px;height:110px;border-radius:50%;box-shadow:0 0 0 2px rgba(231,198,132,.6),0 0 40px rgba(231,198,132,.35) inset;display:grid;place-items:center;font:300 40px var(--serif);color:var(--gold2)">10</div>
        <p style="font:400 16px var(--serif)">Breathe in…</p><p style="font-size:11px;color:var(--ink3)">YouTube opens in 10 seconds</p></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:flex-end;padding:0 14px 26px;gap:6px">
        <p style="font:400 18px/1.25 var(--serif);text-align:center;margin-bottom:auto;margin-top:80px">Still want it?</p>
        <div style="width:100%;padding:11px;border-radius:99px;background:var(--gold);color:var(--goldInk);font:600 12px var(--sans);text-align:center">I’m done, close it</div>
        <div style="font-size:11px;color:var(--ink2);padding:6px">Open YouTube</div></div>`],
    night: [
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center"><p style="font:300 54px var(--serif);font-variant-numeric:tabular-nums">22:59</p><p style="font-size:11px;color:var(--ink3)">Thursday</p></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:20px;text-align:center;background:radial-gradient(70% 50% at 50% 35%,rgba(150,170,220,.16),transparent)">
        ${O('moon', 76)}<p style="font:400 19px var(--serif);margin-top:10px">Quiet hours</p><p style="font-size:11.5px;color:var(--ink2);margin-top:6px">Instagram is asleep until 07:00.</p></div>`,
      `<div style="height:100%;display:flex;flex-direction:column;justify-content:center;padding:18px;gap:8px">
        <p style="font:400 17px var(--serif);text-align:center;margin-bottom:6px">Still on, all night</p>
        ${['Calls', 'Messages', 'Alarms'].map(x => `<div style="display:flex;justify-content:space-between;padding:11px 12px;border-radius:12px;background:#1c1c1e;font-size:12px">${x}<span style="color:var(--gold)">✓</span></div>`).join('')}</div>`]
  }[kind];
  const R = REAL[kind], plat = PLAT;
  const real = plat === 'and' ? `<img src="real/${R.and}.webp" alt="" style="width:100%;height:100%;object-fit:cover;display:block">` : R.ios();
  const hl = R.hl[plat];
  const homeAt = plat === 'and' ? R.homeAnd : R.homeIos, useHome = !!homeAt;
  const before = useHome ? `<img src="real/${plat}-home.webp" alt="" style="width:100%;height:100%;object-fit:cover;display:block">` : f[0];
  const tap = useHome ? homeAt : (plat === 'ios' && R.tapIos) || R.tap;
  const cyc = kind === 'breath';
  return `<div class="mini film dev-${plat} k-${kind}">${kind === 'adult' ? `<div class="protect" aria-hidden="true"><i class="pring"></i><i class="pring" style="animation-delay:.5s"></i><span class="pbadge">${glyph('shield', 40)}<b>Protected</b></span></div>` : ''}
    <div class="clip" style="position:absolute;inset:0;border-radius:inherit;overflow:hidden;z-index:1;container-type:inline-size"><div class="scene">${before}${cyc && useHome ? `<div class="hpatch" data-plat="${plat}"></div>` : ''}${tap ? `<img class="finger" src="art/obj/point.webp" alt="" style="--fx:${tap[0]}%;--fy:${tap[1]}%">` : ''}</div>
    <div class="scene real off">${real}${cyc && plat === 'and' ? '<div class="wpatch"></div>' : ''}<i class="hl" style="top:${hl[0]}%;left:${hl[1]}%;width:${hl[2]}%;height:${hl[3]}%"></i></div></div>
    <i class="cam"></i><i class="glare"></i>
    <span class="plat">${plat === 'and' ? 'Android · real screens' : 'iPhone · ' + R.iosNote}</span></div>`;
}
function runFilm(el, api) {
  const [before, real] = $$('.scene', el), lg = $$('.legend3 p', el), fg = $('.finger', el), hl = $('.hl', el);
  const apps = ['YouTube', 'Instagram', 'Snapchat', 'TikTok']; let k = -1;
  const play = () => {
    if ($('.capp', el)) { k = (k + 1) % apps.length; const app = apps[k];
      $$('.capp', el).forEach(c => c.textContent = app);
      const hp = $('.hpatch', el), wp = $('.wpatch', el);
      if (hp) hp.innerHTML = hp.dataset.plat === 'ios' ? homePatchIos(app) : homePatch(app); if (wp) wp.innerHTML = waitPatch(app); }
    before.classList.remove('off'); real.classList.add('off'); hl.classList.remove('on'); lg.forEach((p, i) => p.classList.toggle('on', i === 0));
    if (fg) { fg.classList.remove('go'); void fg.offsetWidth; fg.classList.add('go'); }
    const url = $('.scene .burl', el), prog = $('.scene .bprog', el);
    if (url && prog) { url.textContent = ''; prog.style.transition = 'none'; prog.style.width = '0';
      const dom = '••••••••.com'; let n = 0; const typer = setInterval(() => { n++; url.textContent = dom.slice(0, n); if (n >= dom.length) { clearInterval(typer); prog.style.transition = 'width 1.1s ease-in'; prog.style.width = '62%'; } }, 90); api.after(() => clearInterval(typer), 2500); }
    const film = $('.mini.film', el); if (film) film.classList.remove('shielded');
    api.after(() => { real.classList.remove('off'); lg.forEach((p, i) => p.classList.toggle('on', i === 1)); api.haptic('tick'); if (film && film.classList.contains('k-adult')) { film.classList.add('shielded'); api.haptic('firm'); } }, 2600);
    api.after(() => { before.classList.add('off'); }, 3200);
    api.after(() => { hl.classList.add('on'); lg.forEach((p, i) => p.classList.toggle('on', i === 2)); }, 5400);
  };
  play(); api.every(play, 8400);
}
function demo(i, id, now, title, word, kind, lines, cta) {
  return {
    id, ch: 1, now, kind: 'Scene', why: 'demo', name: `See it work ${i} of 3`,
    notes: ['Any app the person picks, not only YouTube: the breath film runs through YouTube, Instagram, Snapchat and TikTok, one per loop, on the real Android home and pause screens. The film shows the real thing: the moment before is drawn, then the real Unlure screen slides up (on Android a capture from the app tonight; on iPhone the Screen Time shield, which the simulator cannot show, drawn from the app’s own words). A brass finger taps, a ring then lights the line that matters, and the matching legend line turns gold. Switch Android / iPhone above the notes.',
      'The eyebrow keeps “See it work · ' + i + ' of 4” because it is real information; the chapter name moves to the top bar.',
      'First-person button stays: it is the person’s answer, not a command.'],
    html: () => `<div class="r" style="display:flex;flex-direction:column;flex:1">
      <p class="fine" style="letter-spacing:.14em;text-transform:uppercase;color:var(--gold);margin-top:18px">See it work · ${i} of 3</p>
      <h3 class="t" style="margin-top:8px">${title.replace(word, `<em>${word}</em>`)}</h3>
      ${film(kind)}
      <div class="legend3">${lines.map((l, j) => `<p><i>${j + 1}</i>${l}</p>`).join('')}</div>
      <div class="sp"></div>${F({ label: cta })}</div>`,
    mount: runFilm
  };
}

/* ---------- chapter moments ---------- */
function chapter(n, id, art, title, line) {
  return {
    id, ch: n, now: null, kind: 'New', bare: true, auto: 2600, name: `Chapter ${n}: ${title}`,
    notes: [`Why it exists: the setup is long (37 steps), so it is cut into four named parts. The title says the goal of the part in plain words, the line says what you will do in it, so the person always knows where they are and how much is left.`, `Shows for about 2.5 s, or tap to go on. A soft haptic as the jar changes.`,
      n === 1 ? 'The seed planted on the first screen is the jar shown here; it grows at each chapter.' : `The jar tells the story: ${['', '', 'cracked (what it does to you)', 'sealed with gold (we can stop it)', 'growing (how it works)', 'a tree (your plan)'][n]}.`,
      'Lamp tint changes with the part: warm, ember, moss, green-gold, gold.', 'From the rival research (2 Dec): one rival hands people a dated membership card on its second screen, before any question, so they hold something of their own early. Ours is the jar they already planted: a small brass plaque under it says the day it was planted, and the name joins it after the name question. It returns at every part opener.'],
    html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding-bottom:30px" data-next>
      ${STAGE(`<div class="float">${J(art, 300)}</div>`, 140, 10)}
      <div style="margin-top:-30px;position:relative;z-index:2">${PLAQUE(n === 1)}</div>
      <h3 class="t" style="margin-top:14px;font-size:34px">${title}</h3>
      <p class="s c" style="max-width:270px">${line}</p>
      <div style="position:relative;width:100%;margin-top:34px">
        <i style="position:absolute;left:10%;right:10%;top:6px;height:1.5px;background:linear-gradient(90deg,var(--gold) ${(n - 1) / 4 * 100}%,rgba(255,255,255,.12) ${(n - 1) / 4 * 100}%)"></i>
        <div style="display:grid;grid-template-columns:repeat(5,1fr);position:relative">${['Problem', 'The cost', 'The fix', 'How', 'Plan'].map((name, k) => {
          const st = k + 1 < n ? 'done' : k + 1 === n ? 'now' : 'next';
          return `<div style="display:flex;flex-direction:column;align-items:center;gap:8px">
            <i style="width:13px;height:13px;border-radius:50%;background:${st === 'next' ? '#1b1b1d' : 'var(--gold)'};box-shadow:${st === 'now' ? '0 0 0 4px rgba(231,198,132,.22),0 0 14px var(--gold)' : st === 'next' ? 'inset 0 0 0 1.5px rgba(255,255,255,.18)' : 'none'}"></i>
            <span style="font-size:11px;line-height:1.2;color:${st === 'now' ? 'var(--gold2)' : st === 'done' ? 'var(--ink2)' : 'var(--ink3)'};font-weight:${st === 'now' ? 600 : 400}">${name}</span></div>`; }).join('')}</div>
      </div>
      <p class="fine" style="margin-top:26px">Tap to continue</p></div>`
  };
}

const WHEN = [['night', 'moon', 'Late at night, in bed'], ['morning', 'bed', 'First thing in the morning'], ['bored', 'hourglass', 'When I’m bored'], ['stressed', 'heart', 'When I’m stressed or lonely'], ['between', 'briefcase', 'Between tasks at work or school']];

/* "Instead" choices: name, icon, the pause-screen line, what the days back become. */
const INSTEAD = [
  ['Sleep', 'moon', 'go to sleep', 'An extra hour of sleep, every night'],
  ['Read', 'book', 'read 10 pages', 'About 30 books in a year'],
  ['Train', 'bolt', 'do ten push-ups', 'A workout most days'],
  ['See friends', 'heart', 'text a friend', 'A dinner with friends every week'],
  ['Study', 'notebook', 'open your notes', 'A new skill by summer'],
  ['Make something', 'pencil', 'make something small', 'A real project, finished'],
  ['Go outside', 'map', 'step outside', 'A walk every day'],
  ['Call family', 'chat', 'call home', 'A call home every day']
];

/* Icons the person can pick for their own “instead” choice: brass objects only, never emoji. */
const OWNICONS = ['pencil', 'music', 'shoe', 'leaf', 'sun', 'star', 'people', 'book', 'bolt', 'heart', 'map', 'appcam', 'bulb', 'key', 'target', 'drop', 'chat', 'flag'];

/* The phone's own usage over the last 7 days (Android usage access; iPhone: Apple's Screen Time report). Name, minutes a day, opens a day, when, last 7 days. */
const APPUSE = [['YouTube', 72, 38, 'late at night', [60, 81, 55, 90, 70, 64, 84]], ['TikTok', 41, 52, 'in the evening', [30, 44, 50, 38, 41, 35, 49]], ['Instagram', 38, 61, 'in the morning', [42, 30, 35, 44, 39, 36, 40]], ['Snapchat', 26, 44, 'all day', [20, 28, 25, 31, 22, 27, 29]], ['X', 14, 19, 'at work', [10, 18, 12, 16, 14, 9, 19]]];
/* A personal line and a suggested mix per app, from its own numbers. */
function firmAdvice(n) {
  const u = APPUSE.find(x => x[0] === n) || [n, 30, 20, 'all day'], [, m, opens, when] = u, feed = FEEDNAME[n] || 'the feed';
  if (when === 'late at night') return { line: `Most of it is ${feed}, ${when}.`, mix: ['close', 'scroll'], why: `Close ${feed} and stop long scrolls.` };
  if (opens >= 50) return { line: `You open it ${opens} times a day, often without thinking.`, mix: ['wait', 'close'], why: 'A breath first stops the automatic opens.' };
  if (m >= 35) return { line: `About ${m} minutes a day, mostly ${when}.`, mix: ['wait', 'limit'], why: 'A breath, and a daily limit.' };
  return { line: `${m} minutes a day, ${when}.`, mix: ['wait'], why: 'A short breath is enough.' };
}
/* The pledge, built from the person's own answers (three lines at most). */
function pledges() {
  const out = [], picked = S.apps.size ? [...S.apps] : [], top = picked.slice().sort((x, y) => ((APPUSE.find(a => a[0] === y) || [0, 0])[1]) - ((APPUSE.find(a => a[0] === x) || [0, 0])[1]))[0];
  if (S.goals.has('adult')) out.push('I’ll keep porn out of my life.');
  if (top) out.push(`I’ll pause before I open ${top}.`); else out.push('I’ll pause before I scroll.');
  const ins = [...S.instead][0], it = ins && INSTEAD.find(x => x[0] === ins);
  if (S.sleepSet || S.when.has('night')) out.push(`I’ll be asleep by ${fmt(S.bed)}.`);
  if (out.length < 3 && ins) out.push(`When I want to scroll, I’ll ${it ? it[2] : ins.toLowerCase()}.`);
  if (out.length < 3) out.push('I’ll be kind to myself on hard days.');
  return out.slice(0, 3);
}
/* Apps for the sorting page: name, brass icon when there is no app icon, default group. */
const SORTAPPS = () => [['YouTube', 'appplay', 'breathe'], ['TikTok', 'appplay', 'breathe'], ['Instagram', 'appcam', 'breathe'], ['Snapchat', 'appcam', 'breathe'], ['X', 'chat', 'breathe'], ['Reddit', 'chat', 'breathe'], ['Netflix', 'appplay', 'breathe'], ['Games', 'slot', 'block'], ['WhatsApp', 'handset', 'free'], ['Messages', 'chat', 'free'], ['Maps', 'map', 'free'], ['Music', 'music', 'free']];
/* Minutes a day a plan gives back, from the phone's own last 7 days (an estimate, shown as one). */
function savedMin(n) {
  const u = (APPUSE.find(a => a[0] === n) || [n, 20])[1], f = S.firm[n] || new Set(), so = (S.sort || {})[n];
  if (so === 'block') return u;
  let m = 0; if (f.has('close')) m = Math.max(m, u * .5); if (f.has('limit')) m = Math.max(m, u - (S.limitMin[n] || u)); if (f.has('scroll')) m = Math.max(m, u * .3); if (f.has('wait')) m = Math.max(m, u * .2);
  return Math.round(Math.min(u, m));
}
/* The answers, as they turn into rules (shown while the plan is put together). */
function planSteps() {
  const out = [], apps = [...S.apps], ins = [...S.instead][0], it = ins && INSTEAD.find(x => x[0] === ins);
  if (S.goals.has('adult')) out.push(['eye', 'You want porn out of your life', 'Adult content closed everywhere']);
  if (apps.length) out.push(['phone', `${apps.slice(0, 2).join(' and ')}${apps.length > 2 ? ` +${apps.length - 2}` : ''} take your time`, `${apps.length} app${apps.length > 1 ? 's' : ''} get a breath or a block`]);
  if (S.sleepSet) out.push(['bed', `In bed by ${fmt(S.bed)}`, `Quiet ${fmt(S.quiet[0])}–${fmt(S.quiet[1])}`]);
  else if (S.when.has('night')) out.push(['moon', 'Nights are the hardest', `Quiet ${fmt(S.quiet[0])}–${fmt(S.quiet[1])}`]);
  if (ins) out.push([it ? it[1] : (S.ownIcon || {})[ins] || 'pencil', `Instead: ${ins.toLowerCase()}`, 'On your pause screen']);
  if (S.feel.size && !S.feel.has('Honestly fine')) out.push(['heart', `It leaves you ${[...S.feel][0].toLowerCase()}`, 'Gentle nudges, never guilt']);
  return out.slice(0, 5);
}
/* One row of “Who gets what”: the app, a labelled three-way choice, and for Block a small panel saying when. */
const BLOCKWHEN = [['always', 'Always'], ['night', 'At night'], ['work', 'Work hours'], ['weekdays', 'Weekdays']];
function sortRow(n, ic) {
  const k = S.sort[n], w = S.blockWhen[n] || 'always';
  const seg = `<span style="display:flex;gap:3px;padding:3px;border-radius:12px;background:#151517;flex:none">${[['breathe', 'pause', 'Breathe'], ['block', 'lock', 'Block'], ['free', 'tick', 'Free']].map(([key, o, t]) => { const on = k === key, red = key === 'block'; return `<button data-so="${key}" aria-label="${t}" style="width:48px;padding:4px 0 3px;border-radius:9px;display:flex;flex-direction:column;align-items:center;gap:1px;transition:all .2s;background:${on ? (red ? 'rgba(229,72,77,.22)' : 'rgba(231,198,132,.2)') : 'transparent'};box-shadow:${on ? `inset 0 0 0 1.5px ${red ? '#ff7a6e' : 'var(--gold)'}` : 'none'};opacity:${on ? 1 : .5}">${glyph(o, 20)}<span style="font:600 11px var(--sans);color:${on ? (red ? '#ff9a90' : 'var(--gold2)') : 'var(--ink3)'}">${t}</span></button>`; }).join('')}</span>`;
  const sub = k === 'block' ? `<span style="color:#ff9a90">Blocked ${w === 'always' ? 'always' : w === 'night' ? `at night (${fmt(S.quiet[0])}–${fmt(S.quiet[1])})` : w === 'work' ? 'during work hours' : 'on weekdays'} · ${S.blockOne[n] ? '1 emergency open a day' : 'no way through'}</span>` : k === 'breathe' ? '' : 'Never touched';
  return `<div style="display:flex;align-items:center;gap:11px">${APPICON[n] ? appIc(n, 30) : glyph(ic, 30)}<span style="flex:1;min-width:0"><b style="display:block;font:500 15px var(--sans)">${n}</b><span class="fine" style="font-size:11.5px">${sub}</span></span>${seg}</div>
    ${k === 'block' ? `<div class="bpanel" style="margin-top:9px;padding-top:9px;border-top:1px solid var(--edge)"><div style="display:flex;gap:5px;flex-wrap:wrap">${BLOCKWHEN.map(([key, t]) => `<button data-bw="${key}" class="chip ${w === key ? 'sel' : ''}" style="padding:5px 10px;font-size:12px">${t}</button>`).join('')}</div>
      <button data-b1="1" style="display:flex;align-items:center;gap:8px;margin-top:8px;font-size:12.5px;color:var(--ink2)"><i class="tg ${S.blockOne[n] ? 'on' : ''}" style="transform:scale(.8)"></i>Allow 1 emergency open a day</button></div>` : ''}`;
}
/* The Unlure hook: what feeds use on you. Red when it holds you, gold when it is cut. */
const HOOK = (w = 22, col = '#ff7a6e') => `<svg viewBox="0 0 60 130" width="${w}" height="${w * 130 / 60}" aria-hidden="true" style="overflow:visible;flex:none"><circle cx="30" cy="14" r="5" fill="none" stroke="${col}" stroke-width="4"/><path d="M30 19 V88 C30 112 4 112 4 90 V80" fill="none" stroke="${col}" stroke-width="6" stroke-linecap="round"/><path d="M4 76 L-5 93 L9 88 Z" fill="${col}"/></svg>`;
/* Brass icons for the feelings (never emoji). */
const FEELICON = { Tired: 'moon', Guilty: 'drop', 'Behind on things': 'hourglass', Anxious: 'wave', Numb: 'dial', Lonely: 'broken', 'Honestly fine': 'sun' };
/* One app's card on "How firm": three toggles that combine, each with its own small control. */
const FEEDNAME = { YouTube: 'Shorts', Instagram: 'Reels', TikTok: 'For You', Snapchat: 'Spotlight', X: 'For you' };
function firmSummary(n) {
  const f = S.firm[n], out = [];
  if (f.has('close')) out.push(`${FEEDNAME[n] || 'Feed'} closed`);
  if (f.has('wait')) out.push(`${S.waitSec[n]} s breath first`);
  if (f.has('limit')) out.push(`${S.limitMin[n]} min a day`);
  if (f.has('scroll')) out.push(`stop after ${S.scrollMin[n]} min of scrolling`);
  return out.join(' · ');
}
function firmCard(n) {
  const f = S.firm[n], pill = (k, label, ico) => `<button data-fk="${k}" class="chip ${f.has(k) ? 'sel' : ''}" style="display:flex;align-items:center;gap:6px;padding:7px 10px 7px 8px;font-size:13px;white-space:nowrap">${glyph(ico, 20)}${label}</button>`;
  return `<div style="display:flex;align-items:center;gap:10px">${appIc(n, 30)}<b style="font:500 15.5px var(--sans);flex:1">${n}</b></div>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;margin-top:10px">${pill('wait', 'Breath first', 'pause')}${pill('limit', 'Daily limit', 'hourglass')}${pill('close', 'Close feed', 'phone')}${pill('scroll', 'Stop doomscroll', 'bolt')}</div>
    ${f.has('wait') ? `<div style="display:flex;align-items:center;gap:6px;margin-top:10px"><span class="fine" style="width:64px">Breath</span>${[5, 10, 20, 30].map(v => `<button data-ws="${v}" class="chip ${S.waitSec[n] === v ? 'sel' : ''}" style="padding:5px 10px;font-size:12.5px">${v} s</button>`).join('')}</div>` : ''}
    ${f.has('limit') ? `<div style="display:flex;align-items:center;gap:8px;margin-top:10px"><span class="fine" style="width:64px">Each day</span><button data-lm="-15" class="chip" style="padding:5px 12px">−</button><b style="font:400 20px var(--serif);min-width:70px;text-align:center;font-variant-numeric:tabular-nums">${S.limitMin[n]} min</b><button data-lm="15" class="chip" style="padding:5px 12px">+</button></div>` : ''}
    ${f.has('close') ? `<div style="display:flex;align-items:center;gap:6px;margin-top:10px;flex-wrap:wrap"><span class="fine" style="width:64px">Feed</span><span style="font-size:12px;padding:4px 9px;border-radius:99px;background:rgba(201,119,90,.16);color:#e5a58c">✕ ${FEEDNAME[n] || 'Feed'}</span><span style="font-size:12px;padding:4px 9px;border-radius:99px;background:rgba(231,198,132,.1);color:var(--gold2)">✓ Rest of the app</span></div>` : ''}
    ${f.has('scroll') ? `<div style="display:flex;align-items:center;gap:6px;margin-top:10px"><span class="fine" style="width:64px">Stop after</span>${[10, 15, 20, 30].map(v => `<button data-sm="${v}" class="chip ${S.scrollMin[n] === v ? 'sel' : ''}" style="padding:5px 10px;font-size:12.5px">${v} m</button>`).join('')}</div>` : ''}
    <p style="font:400 15px var(--serif);color:var(--gold2);margin-top:10px">${firmSummary(n)}</p>`;
}
/* ---------- steps ---------- */
const steps = [
{ id: 'plant', ch: 0, now: '01-plant', kind: 'Scene', bare: true, name: 'Plant your seed',
  notes: ['Owner comment (3 Dec): “delete this and remake it”. The old page is deleted: the loose seed, the floating tilted glass, the fall, the fog, the chevrons and every pasted-together layer are gone. The new page is one painted picture and one button. The bell jar stands whole in the middle, empty, with today’s date under it. “Plant today’s seed” is a real gold button, live from the first moment; tapping the jar does the same. One tap: a warm light opens inside the glass, the sprout is there, a few sparks rise, the date turns into the brass plaque, and the button becomes “Watch it grow”. Nothing to work out, nothing to wait for.', 'Why it kept failing before: four rounds tried to build the scene from separate cut-outs (a seed, a dome, a pedestal) moved by code, and they never sat together as one picture. This version only uses the two matching paintings you chose (the empty jar and the jar with the sprout) and fades between them.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column;min-height:0">
    <p class="c" style="font:500 11.5px var(--sans);letter-spacing:.46em;text-transform:uppercase;color:var(--gold);text-align:center;margin-top:18px;padding-left:.46em">Unlure</p>
    <h3 class="t c" id="plt" style="margin-top:8px">Plant <em>today’s seed</em></h3><p class="s c" id="pls">Every clean day grows one tree.</p>
    <div id="pl" style="position:relative;flex:1;min-height:0;display:grid;place-items:center;isolation:isolate">
      <i id="plglow" style="position:absolute;left:50%;top:50%;width:360px;height:360px;margin:-170px 0 0 -180px;border-radius:50%;background:radial-gradient(closest-side,rgba(255,214,140,.2),rgba(231,198,132,.07) 55%,transparent);animation:plBreath 5s ease-in-out infinite;transition:transform 1.2s cubic-bezier(.2,.8,.2,1),opacity 1.2s;pointer-events:none"></i>
      <button id="pljar" aria-label="Plant today’s seed" style="position:relative;width:390px;height:390px;margin:0 -40px;justify-self:center;flex:none;background:none;border:0;padding:0;cursor:pointer;-webkit-tap-highlight-color:transparent">
        <span id="plA" style="position:absolute;inset:0;mix-blend-mode:screen;transition:opacity 1s">${J('empty', 390)}</span>
        <span id="plB" style="position:absolute;inset:0;mix-blend-mode:screen;opacity:0;transition:opacity 1s">${J('seed', 390)}</span>
        <i id="plflash" style="position:absolute;left:50%;top:64%;width:230px;height:230px;margin:-115px 0 0 -115px;border-radius:50%;background:radial-gradient(closest-side,rgba(255,246,220,.9),rgba(255,220,150,.3) 42%,transparent 70%);opacity:0;mix-blend-mode:screen;pointer-events:none"></i>
        <span id="plsparks" style="position:absolute;left:50%;top:62%;width:0;height:0;pointer-events:none"></span>
      </button>
      <div id="plcap" style="position:absolute;left:0;right:0;bottom:4px;text-align:center;pointer-events:none">
        <span id="pldate" style="display:inline-block;padding:7px 16px;border-radius:99px;background:rgba(255,255,255,.06);box-shadow:inset 0 0 0 1px rgba(231,198,132,.28);font:500 13px var(--sans);color:var(--ink2);transition:opacity .4s">Day 1 · ${dLong(PLANTED)}</span>
        <span id="plq" style="position:absolute;left:0;right:0;bottom:-4px;opacity:0;transform:translateY(14px) scale(.92);transition:opacity .6s,transform .7s cubic-bezier(.3,1.5,.5,1)">${PLAQUE(true)}</span>
      </div>
    </div>
    ${F({ label: 'Plant today’s seed', fine: '<p class="fine" style="text-align:center">The rest takes about 5 minutes.</p>' })}
    <style>
      @keyframes plBreath{50%{transform:scale(1.08);opacity:.75}}
      #pljar:active{transform:scale(.985)}
      #pljar:focus-visible{outline:2px solid var(--gold);outline-offset:-60px;border-radius:40px}
      @media (prefers-reduced-motion:reduce){#plglow{animation:none}}
    </style></div>`,
  mount(el, api) {
    let done = false;
    const plant = () => { if (done) return; done = true; api.haptic('firm');
      $('#plflash', el).animate([{ opacity: 0, transform: 'scale(.3)' }, { opacity: 1, transform: 'scale(1)', offset: .3 }, { opacity: 0, transform: 'scale(1.35)' }], { duration: 1300, easing: 'ease-out' });
      $('#plA', el).style.opacity = 0; $('#plB', el).style.opacity = 1;
      $('#pljar', el).animate([{ transform: 'scale(1)' }, { transform: 'scale(1.035)', offset: .35 }, { transform: 'scale(1)' }], { duration: 900, easing: 'cubic-bezier(.3,1.3,.5,1)' });
      const g = $('#plglow', el); g.style.animation = 'none'; g.style.transform = 'scale(1.3)'; g.style.opacity = 1;
      if (!reduce) { const sp = $('#plsparks', el); for (let i = 0; i < 12; i++) { const d = document.createElement('i'); d.style.cssText = 'position:absolute;width:4px;height:4px;border-radius:50%;background:#fff3cf;box-shadow:0 0 8px 2px rgba(255,214,140,.85)'; d.style.left = (Math.random() - .5) * 46 + 'px'; sp.append(d);
        d.animate([{ transform: 'translate(0,0)', opacity: 0 }, { opacity: 1, offset: .15 }, { transform: `translate(${(Math.random() - .5) * 90}px,${-50 - Math.random() * 110}px)`, opacity: 0 }], { duration: 1200 + Math.random() * 900, delay: 150 + Math.random() * 250, easing: 'cubic-bezier(.2,.8,.4,1)', fill: 'forwards' }); } }
      const t = $('#plt', el), sub = $('#pls', el);
      [t, sub].forEach(x => x.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 250, fill: 'forwards' }));
      api.after(() => { t.innerHTML = 'It’s <em>planted</em>.'; sub.textContent = 'Stay clean today, and tonight it is a tree.'; [t, sub].forEach((x, i) => x.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 500, delay: i * 100, fill: 'forwards', easing: 'cubic-bezier(.2,.8,.2,1)' })); }, 260);
      api.after(() => { $('#pldate', el).style.opacity = 0; const q = $('#plq', el); q.style.opacity = 1; q.style.transform = 'none'; api.haptic('tick'); }, 700);
      api.cta('Watch it grow', true); };
    $('#pljar', el).addEventListener('click', plant);
    el.addEventListener('click', e => { if (!done && e.target.closest('#cta')) { e.stopPropagation(); e.preventDefault(); plant(); } }, true);
  } },

{ id: 'grown', ch: 0, now: '02-grown', kind: 'Scene', bare: true, name: 'Today’s seed',
  notes: ['It plays by itself: the day runs from 9 am to night in about 6 s. The sun is a soft light far behind, crossing the top of the sky (never over the jar) and the light changes with it (warm morning, bright noon, amber evening, deep blue night, then a moon), while the jar grows seed → young tree → full tree and, at night, is planted with a gold glow and sparks.', 'Then the slider is yours: drag through the day and everything follows. Teaches “a tree for every clean day” before any words about it.', 'Jar art blended into the light, so no dark squares.', 'From the rival research (2 Dec): a rival also plants a seed in setup that grows into one tree. Ours is a new seed every day and a forest of days, so the second line now says it: “Tomorrow, a new seed.”'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t c" style="margin-top:28px">Today’s seed</h3><p class="s c">Stay clean today, and tonight it becomes a tree. Tomorrow, a new seed.</p>
    <div id="gsky" style="position:relative;height:350px;margin:6px -24px 0;overflow:hidden;isolation:isolate;-webkit-mask:linear-gradient(180deg,transparent,#000 14%,#000 86%,transparent);mask:linear-gradient(180deg,transparent,#000 14%,#000 86%,transparent)">
      <div id="gtint" style="position:absolute;inset:0;transition:background .4s"></div>
      <svg viewBox="0 0 390 350" style="position:absolute;inset:0;width:100%;height:100%"></svg>
      <div id="gsun" style="position:absolute;width:240px;height:240px;margin:-120px 0 0 -120px;border-radius:50%;filter:blur(14px);opacity:.95;transition:background .6s"></div>
      <div id="gglow" style="position:absolute;left:50%;bottom:20px;width:300px;height:80px;margin-left:-150px;border-radius:50%;transition:background .4s"></div>
      ${['seed', 'sapling', 'tree', 'tree'].map((n, i) => `<div class="stg" style="position:absolute;left:0;right:0;bottom:0;opacity:${i ? 0 : 1};transition:opacity .5s;mix-blend-mode:screen">${J(n, 330).replace('<img ', '<img style="-webkit-mask:radial-gradient(46% 50% at 50% 52%,#000 72%,transparent 100%);mask:radial-gradient(46% 50% at 50% 52%,#000 72%,transparent 100%);margin:0 auto;display:block" ')}</div>`).join('')}
      <div id="plantedGlow" style="position:absolute;left:50%;bottom:60px;width:220px;height:220px;margin-left:-110px;border-radius:50%;background:radial-gradient(closest-side,rgba(255,220,150,.45),transparent);opacity:0;transition:opacity .6s;pointer-events:none;mix-blend-mode:screen"></div>
      <div id="gsp"></div>
    </div>
    <div style="margin-top:4px"><input type="range" id="day" min="0" max="3" step="0.01" value="0" aria-label="Time of day" style="width:100%;accent-color:#e7c684">
      <div style="display:flex;justify-content:space-between;font-size:12px;color:var(--ink3);margin-top:4px"><span>9 am</span><span>1 pm</span><span>6 pm</span><span>tonight</span></div>
      <p class="fine c" id="dayl" style="text-align:center;margin-top:10px;color:var(--ink2)">Morning seed</p></div>
    <div class="sp"></div>${F({ label: 'Next' })}</div>`,
  mount(el, api) {
    const r = $('#day', el), st = $$('.stg', el), l = $('#dayl', el), sun = $('#gsun', el), tint = $('#gtint', el), glow = $('#gglow', el), sky = $('#gsky', el);
    const labels = ['Morning seed', 'Young tree at 1 pm', 'Full tree by 6 pm', 'Tonight, planted in your forest'];
    /* colour stops along the day: morning, noon, evening, night */
    const SKY = [[255, 196, 120, .16], [255, 236, 190, .20], [255, 150, 70, .18], [70, 90, 170, .22]];
    const mix = (v) => { const i = Math.min(2, Math.floor(v)), f = v - i, A = SKY[i], B = SKY[i + 1]; return A.map((x, k) => x + (B[k] - x) * f); };
    let last = -1, sparked = false;
    const draw = v => {
      const k = Math.round(v); if (k !== last) { last = k; st.forEach((s, i) => s.style.opacity = i === k ? 1 : 0); l.textContent = labels[k]; api.haptic('tick'); }
      const W = sky.clientWidth, t = Math.min(1, v / 2.6), x = -0.05 * W + 1.1 * W * t, y = 300 - 4 * 155 * t * (1 - t) * 1.0 - 0; /* quadratic arc */
      const night = v > 2.6;
      sun.style.left = x + 'px'; sun.style.top = (night ? 90 : (170 - 4 * 80 * t * (1 - t))) * sky.clientHeight / 350 + 'px';
      if (night) { sun.style.left = W * .85 + 'px'; }
      sun.style.background = night ? 'radial-gradient(closest-side,rgba(200,210,255,.55),rgba(140,150,200,.18) 60%,transparent)' : 'radial-gradient(closest-side,rgba(255,236,190,.7),rgba(255,190,100,.25) 55%,transparent)';
      sun.style.boxShadow = 'none';
      const c = mix(Math.min(3, v)); tint.style.background = `radial-gradient(120% 90% at ${night ? 78 : x / W * 100}% 10%,rgba(${c[0] | 0},${c[1] | 0},${c[2] | 0},${c[3]}),transparent 70%)`;
      glow.style.background = `radial-gradient(closest-side,rgba(${c[0] | 0},${c[1] | 0},${c[2] | 0},${c[3] * 2}),transparent)`;
      $('#plantedGlow', el).style.opacity = k === 3 ? 1 : 0;
      if (k === 3 && !sparked) { sparked = true; const sp = $('#gsp', el); for (let i = 0; i < 14; i++) { const d = document.createElement('i'); d.style.cssText = `position:absolute;left:calc(50% + ${(Math.random() - .5) * 60}px);bottom:120px;width:4px;height:4px;border-radius:50%;background:#fff3cf;box-shadow:0 0 8px 2px rgba(255,214,140,.9)`; sp.append(d);
        d.animate([{ transform: 'translate(0,0)', opacity: 1 }, { transform: `translate(${(Math.random() - .5) * 160}px,${-60 - Math.random() * 120}px)`, opacity: 0 }], { duration: 1000 + Math.random() * 700, easing: 'cubic-bezier(.2,.8,.4,1)', fill: 'forwards' }); }
        api.haptic('firm'); }
      if (k < 3) sparked = false;
    };
    let auto = true, t0 = performance.now();
    const play = () => { if (!auto) return; const v = Math.min(3, (performance.now() - t0) / 2000); r.value = v; draw(v); if (v < 3) api.raf(play); else auto = false; };
    draw(0); api.after(() => { t0 = performance.now(); api.raf(play); }, 700);
    r.addEventListener('input', () => { auto = false; draw(+r.value); });
  } },

{ id: 'hello', ch: 0, now: '03-hello', kind: 'Scene', bare: true, name: 'Welcome',
  notes: ['Owner comment (2 Dec): “the user doesn’t understand what he is doing” and “show that we are safe and trustworthy”. The first screen used to be a seed to swipe with no explanation. Now the first screen says what Unlure is, in one title and three pictures, with three short promises above the button: no account, private, off any time. The seed comes after the door is closed, when it means something.', 'The jar is the hero: about 370 pt wide, lit from above by a soft beam with slow turning rays, a bright breathing glow and gold sparks circling it, centred in the space above the words. It arrives as the lamp turns on, then floats, a glint crosses the dome every 7 s, light motes rise past it and the glow breathes.', 'In the app: Compose graphicsLayer + infinite transitions on Android, TimelineView on iPhone; all motion stops with Reduce Motion.', 'Gold button with a slow sheen.', 'Critical pass (version 94): the “4 min” promise could not be true for this many screens. The first page now says about 6 minutes, and that figure must be timed with real people before it ships.', 'From Tim Gabe’s videos: every category runs on an unspoken belief, and building the opposite is what leaders cannot copy. Blockers assume shame works. One line under the title says Unlure does not: “No streak to lose. No red numbers.”'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <div class="herojar" style="flex:1;min-height:330px;position:relative;display:grid;place-items:center">
      <div class="hj-in" style="position:relative">${STAGE(`<div class="float" style="position:relative">${J('seed', 372)}<div class="hj-glint"><i></i></div></div>`, 165, 14)}</div>
    </div>
    <style>
      .hj-glow{position:absolute;left:50%;top:50%;width:300px;height:300px;margin:-150px 0 0 -150px;border-radius:50%;background:radial-gradient(closest-side,rgba(231,198,132,.28),rgba(231,198,132,.08) 55%,transparent);animation:hjBreathe 5s ease-in-out infinite,hjLamp 1.6s ease-out both}
      .hj-in{animation:hjArrive 1.4s cubic-bezier(.2,.75,.2,1) both .15s}
      .hj-glint{position:absolute;left:31%;right:31%;top:14%;bottom:36%;border-radius:48% 48% 12% 12%/40% 40% 8% 8%;overflow:hidden;pointer-events:none;mix-blend-mode:screen}
      .hj-glint i{position:absolute;top:-20%;bottom:-20%;width:38%;left:-60%;background:linear-gradient(100deg,transparent,rgba(255,246,220,.38),transparent);transform:skewX(-14deg);animation:hjGlint 7s ease-in-out infinite 2s}
      .mote{position:absolute;bottom:18%;width:3px;height:3px;border-radius:50%;background:#f4dca0;box-shadow:0 0 8px 2px rgba(231,198,132,.7);opacity:0;animation:hjMote 7s linear infinite}
      @keyframes hjBreathe{50%{transform:scale(1.12);opacity:.75}}
      @keyframes hjLamp{0%{opacity:0}20%{opacity:.5}28%{opacity:.15}45%{opacity:1}}
      @keyframes hjArrive{from{opacity:0;transform:translateY(24px) scale(.94);filter:brightness(.4)}}
      @keyframes hjGlint{0%,62%{left:-60%}100%{left:130%}}
      @keyframes hjMote{0%,100%{opacity:0;transform:translate(0,0)}20%{opacity:.8;transform:translate(16px,-30px)}45%{opacity:.35;transform:translate(-14px,-60px)}70%{opacity:.7;transform:translate(12px,-34px)}88%{opacity:.3;transform:translate(-8px,-6px)}}
    </style>
    <p class="c" style="font:500 12px var(--sans);letter-spacing:.42em;text-transform:uppercase;color:var(--gold);margin:-6px 0 10px;text-align:center;padding-left:.42em">Unlure</p>
    <h3 class="t xl c" aria-label="Block porn. Win your life back.">Block <span aria-hidden="true" class="x18">18+</span><br><em>Win your life back.</em></h3>
    <p class="c" style="font-size:13px;color:var(--ink2);text-align:center;margin-top:10px">A blocker that is on your side.</p>
    <div style="display:flex;justify-content:space-between;margin:16px 2px 18px">
      ${[['adult', 'Adult content closed first'], ['hourglass', 'A breath before feeds'], ['sprout', 'A tree for every clean day']].map(([o, t]) => `<div style="width:31%;text-align:center;font-size:12.5px;color:var(--ink2);line-height:1.3">${O(o, 50)}<div style="margin-top:8px">${t}</div></div>`).join('')}
    </div>
    ${F({ label: 'Start', fine: '<div style="display:flex;justify-content:center;gap:16px;font-size:12px;color:var(--ink2)"><span>' + LOCK + ' No account</span><span>' + LOCK + ' Private</span><span>' + LOCK + ' Off any time</span></div>' })}</div>` },

chapter(1, 'ch1', 'seed', 'First, see what Unlure does', 'Four short films, then a few questions about you, so the plan fits your life.'),
demo(1, 'demo0', '04-demo0', 'An adult page opens. It closes before it loads.', 'closes', 'adult', ['The page never shows', 'Your reason and a breath come up', 'Nothing is saved about what it was'], 'That is what I need'),
demo(2, 'demo1', '05-demo1', 'You open Shorts. The feed closes.', 'feed', 'feed', ['You tap Shorts', 'Unlure closes it in a second, with your note', 'Messages and search still work'], 'I will walk away'),
demo(3, 'demo2', '06-demo2', 'You open an app you picked. A breath first.', 'breath', 'breath', ['You tap <span class="capp">YouTube</span>', '10 seconds to breathe, longer each time today', 'Closing is the big button'], 'Show me the trees'),
demo(4, 'demo3', '07-demo3', 'At night, your apps sleep too.', 'sleep', 'night', ['Quiet hours start on your clock', 'The apps you pick close till morning', 'Calls, messages and alarms always work'], 'Set mine up'),

{ id: 'name', ch: 1, now: '08-name', kind: 'Question', why: 'name', name: 'Your name',
  notes: ['Below the field the seed jar stands on a brass name plate; the name is engraved on it live as it is typed (a small press each keystroke). “Your seed, your name.” fills the empty half and makes the name matter.', 'One large serif field with a gold caret; the label sits inside the field.', 'The privacy line sits under the field, where the worry starts.', 'Skip is a quiet link under the button.', 'From the rival research (2 Dec): the plate now also carries the day the seed was planted, so the jar is a dated object that belongs to this person.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">What should we <em>call</em> you?</h3>
    <label class="field lit"><small>First name</small><input id="nm" value="${S.name}" autocomplete="off" spellcheck="false"></label>
    <div style="margin-top:14px">${priv('Only used on this phone.')}</div>
    <div style="flex:1;position:relative;display:flex;flex-direction:column;align-items:center;justify-content:center;min-height:0">
      <div style="mix-blend-mode:screen;margin-top:-10px">${J('seed', 230).replace('<img ', '<img style="display:block;-webkit-mask:radial-gradient(46% 50% at 50% 52%,#000 72%,transparent 100%);mask:radial-gradient(46% 50% at 50% 52%,#000 72%,transparent 100%)" ')}</div>
      <div id="nplate" style="margin-top:-34px;padding:9px 22px;border-radius:10px;background:linear-gradient(180deg,#f3dfa8,#c99a45 55%,#8e6526);box-shadow:inset 0 1px 0 rgba(255,250,230,.8),inset 0 -2px 3px rgba(80,50,10,.5),0 8px 18px rgba(0,0,0,.6);min-width:140px;text-align:center;transition:transform .25s">
        <span id="npt" style="font:500 19px var(--serif);letter-spacing:.04em;color:#4a3410;text-shadow:0 1px 0 rgba(255,240,200,.65),0 -1px 0 rgba(60,35,5,.35)">${S.name || 'Your name'}</span><span style="display:block;font:600 11px var(--sans);letter-spacing:.16em;text-transform:uppercase;color:#4a3410;margin-top:2px">Planted ${dShort(PLANTED)}</span></div>
      <p class="fine" style="margin-top:10px">Your seed, your name.</p>
    </div>
    ${F({ label: 'Next', quiet: 'Skip' })}</div>`,
  mount(el, api) {
    const t = $('#npt', el), pl = $('#nplate', el); t.style.opacity = S.name ? 1 : .55;
    $('#nm', el).addEventListener('input', e => { S.name = e.target.value.trim(); t.textContent = S.name || 'Your name'; t.style.opacity = S.name ? 1 : .55;
      pl.style.transform = 'scale(1.04)'; clearTimeout(pl._t); pl._t = setTimeout(() => pl.style.transform = '', 160); if (S.name.length === 1) api.haptic('tick'); });
  } },

{ id: 'age', ch: 1, now: '09-age', kind: 'Question', why: 'def', name: 'Your age',
  notes: ['First choice: fill it from the phone account, through the system’s own age-range prompt (iPhone: Apple’s Declared Age Range, iOS 26; Android: Google Play Age Signals). Unlure only gets a range like 18–24, never the birthday, and only if the person taps Share.', 'Or pick by hand: six long full-width rows, one under the other.', 'Under them, a live line shows what the answer does: it turns the year page into their own life (“…about 5.6 years by 75”).', 'Single answer: after a tap the line updates, then the page moves on by itself. “Skip” stays quiet.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">How old are you?</h3>
    <button id="agefill" class="lit" style="margin-top:16px;display:flex;align-items:center;gap:12px;padding:11px 14px;width:100%;text-align:left">${PLAT === 'and' ? '<svg viewBox="0 0 24 24" width="26" height="26"><path d="M21.6 12.2c0-.7-.1-1.4-.2-2H12v3.8h5.4a4.6 4.6 0 0 1-2 3v2.5h3.2c1.9-1.7 3-4.3 3-7.3z" fill="#4285f4"/><path d="M12 22c2.7 0 5-.9 6.6-2.4l-3.2-2.5c-.9.6-2 1-3.4 1-2.6 0-4.8-1.8-5.6-4.1H3.1v2.6A10 10 0 0 0 12 22z" fill="#34a853"/><path d="M6.4 14c-.2-.6-.3-1.3-.3-2s.1-1.4.3-2V7.4H3.1a10 10 0 0 0 0 9.2z" fill="#fbbc05"/><path d="M12 6c1.5 0 2.8.5 3.8 1.5l2.9-2.9A10 10 0 0 0 3.1 7.4L6.4 10C7.2 7.8 9.4 6 12 6z" fill="#ea4335"/></svg>' : '<svg viewBox="0 0 24 24" width="24" height="24" fill="#f5f5f7"><path d="M16.4 12.6c0-2.4 2-3.6 2.1-3.7-1.1-1.7-2.9-1.9-3.5-1.9-1.5-.2-2.9.9-3.7.9-.8 0-1.9-.9-3.2-.8-1.6 0-3.1 1-4 2.4-1.7 3-.4 7.4 1.2 9.8.8 1.2 1.8 2.5 3 2.4 1.2 0 1.7-.8 3.2-.8s1.9.8 3.2.8c1.3 0 2.2-1.2 3-2.4.9-1.4 1.3-2.7 1.3-2.8 0 0-2.6-1-2.6-3.9zM14 5.4c.7-.8 1.1-1.9 1-3-1 0-2.1.7-2.8 1.5-.6.7-1.2 1.8-1 2.9 1 .1 2.1-.6 2.8-1.4z"/></svg>'}<span style="flex:1;min-width:0"><b style="font:500 15px var(--sans);display:block">Fill from your ${PLAT === 'and' ? 'Google account' : 'Apple Account'}</b><span class="fine" style="font-size:12px">Shares your age range only, never your birthday</span></span><span style="color:var(--gold2);font-size:20px">›</span></button>
    <p class="fine" style="text-align:center;margin-top:10px">or pick it</p>
    <div style="margin-top:10px;display:flex;flex-direction:column;gap:9px">${['Under 18', '18–24', '25–34', '35–44', '45–54', '55 or older'].map(a => `<button class="row lit ${S.age === a ? 'sel' : ''}" data-age="${a}" style="width:100%;min-height:51px;padding:0 18px;justify-content:space-between"><b style="font:400 21px var(--serif)">${a}</b><i class="seal"></i></button>`).join('')}</div>
    <div class="lit" style="margin-top:14px;padding:14px 16px;display:flex;gap:12px;align-items:center">${O('hourglass', 38)}<p id="agel" style="font:400 16px/1.35 var(--serif)"></p></div>
    
    <div class="sp"></div>
    <div class="foot"><button class="quiet" data-next>Skip</button></div></div>`,
  mount(el, api) {
    const line = () => { $('#agel', el).innerHTML = S.age ? `<span style="color:var(--gold2)">${life()} years</span> of your life, at this pace.` : 'Pick one.'; };
    line();
    el.addEventListener('click', e => {
      if (e.target.closest('#agefill')) {
        const sheet = document.createElement('div'); sheet.style.cssText = 'position:absolute;inset:0;z-index:40;background:rgba(0,0,0,.55);display:grid;place-items:end center;padding:0 12px 28px';
        sheet.innerHTML = PLAT === 'and'
          ? `<div style="width:100%;border-radius:26px;background:#2a2b2f;padding:22px 22px 14px;animation:rise .35s ease both;font-family:Roboto,var(--sans)"><p style="font:500 13px Roboto;color:#c4c7c5">Google Play</p><p style="font:400 19px/1.35 Roboto;color:#eee;margin-top:8px">Share your age range with <b>Unlure</b>?</p><p style="font-size:13px;color:#c4c7c5;margin-top:8px;line-height:1.4">Unlure gets a range (like 18–24), not your birthday.</p><button data-share="1" style="display:block;width:100%;margin-top:16px;padding:12px;border-radius:99px;background:#a8c7fa;color:#062e6f;font:500 15px Roboto">Share</button><button data-share="0" style="display:block;width:100%;margin-top:6px;padding:12px;border-radius:99px;color:#a8c7fa;font:500 15px Roboto">Not now</button></div>`
          : `<div style="width:100%;border-radius:28px;background:rgba(36,36,38,.97);padding:22px 20px 16px;animation:rise .35s ease both;text-align:center;font-family:-apple-system,var(--sans)"><p style="font:600 17px -apple-system;color:#fff">Share Age Range</p><p style="font-size:13.5px;color:rgba(255,255,255,.7);margin-top:8px;line-height:1.4">“Unlure” would like to know your age range. It won’t see your birthday.</p><div style="margin-top:14px;padding:12px;border-radius:14px;background:#2c2c2e;color:#fff;font:500 16px -apple-system">18–24</div><button data-share="1" style="display:block;width:100%;margin-top:14px;padding:13px;border-radius:99px;background:#0a84ff;color:#fff;font:600 16px -apple-system">Share</button><button data-share="0" style="display:block;width:100%;margin-top:6px;padding:12px;color:#0a84ff;font:400 16px -apple-system">Don’t Share</button></div>`;
        $('#phone').append(sheet);
        sheet.addEventListener('click', ev => { const sb = ev.target.closest('[data-share]'); if (!sb) return; sheet.remove();
          if (sb.dataset.share === '1') { S.age = '18–24'; $$('[data-age]', el).forEach(x => x.classList.toggle('sel', x.dataset.age === S.age)); line(); api.haptic('firm'); react('Got it.'); api.after(() => api.next(), 1100); } });
        api.onLeave(() => sheet.remove()); return;
      }
      const b = e.target.closest('[data-age]'); if (!b) return; S.age = b.dataset.age; $$('[data-age]', el).forEach(x => x.classList.toggle('sel', x === b)); line(); api.haptic('tick'); api.after(() => api.next(), 900); });
  } },

{ id: 'goals', ch: 1, now: '10-goals', kind: 'Question', why: 'goals', name: 'What brings you here?',
  notes: ['Deeper pass (version 116): the other questions show at once what an answer changes; this one did not. Each tile picked now adds its line under “What this changes” (adult content closed, feeds close, a daily limit, quiet hours), so the first question already feels listened to.', 'Tall tiles in a 2 × 2 grid right under the question, with large brass objects; the picked tile is lit gold with a filled seal and a light haptic.', 'The button stays stone until something is picked, then counts the picks.', 'The share-card promise is kept, shortened to one line.', 'From the rival research (2 Dec): the one honest thing a rival’s quiz does is number its questions and offer a skip on each. Every question in part 1 now shows “2 of 6” beside the part name and has a quiet Skip, so the length is visible and nothing is forced.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">What brings<br>you <em>here</em>?</h3>
    <div class="tiles" style="margin-top:22px">${[['adult', 'adult', 'Adult content', ''], ['feeds', 'phone', 'Endless feeds', ''], ['time', 'hourglass', 'Phone time', ''], ['nights', 'moon', 'Late nights', '']]
      .map(([k, o, b, s]) => `<button class="tile lit ${S.goals.has(k) ? 'sel' : ''}" data-goal="${k}">${O(o)}<i class="seal"></i><span><b>${b}</b><span>${s}</span></span></button>`).join('')}</div>
    <div class="lit" style="margin-top:12px;padding:11px 15px"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">What this changes</p><div id="gl" style="margin-top:6px;display:flex;flex-direction:column;gap:5px"></div></div>
    <div style="margin-top:12px">${priv('Only this phone knows.')}</div>
    <div class="sp"></div>${F({ label: 'Continue', disabled: true, quiet: 'Skip' })}</div>`,
  mount(el, api) {
    const GL = { adult: 'Adult content closed everywhere', feeds: 'Feeds close, the apps stay', time: 'A daily limit on the apps you pick', nights: 'Quiet hours at night' };
    const upd = () => { api.cta(S.goals.size ? `Continue · ${S.goals.size} picked` : 'Pick at least one', !!S.goals.size); $('#gl', el).innerHTML = S.goals.size ? ['adult', 'feeds', 'time', 'nights'].filter(k => S.goals.has(k)).map(k => `<p style="font:400 14.5px/1.28 var(--serif);display:flex;gap:8px"><span style="color:var(--gold)">✓</span>${GL[k]}</p>`).join('') : '<p class="fine">Pick one or more.</p>'; }; upd();
    el.addEventListener('click', e => { const b = e.target.closest('[data-goal]'); if (!b) return; const k = b.dataset.goal; S.goals.has(k) ? S.goals.delete(k) : S.goals.add(k); b.classList.toggle('sel'); api.haptic('tick'); upd(); });
  } },

{ id: 'tried', ch: 1, now: null, kind: 'Question', why: 'def', name: 'Have you tried before?',
  notes: ['Owner comment (2 Dec): study CleanPath’s test and its questions, and improve ours. What its test does well is form: every question looks the same, one tap answers it, the count is always visible, and it moves on by itself. What it does badly is purpose: the answers feed a frightening score and are never used again.', 'So we take the form and keep our own rule: a question is only asked if its answer changes the plan. This is the one question worth adding from that kind of test. “Have you tried before” sets how firm the plan starts: a first try gets a gentle start (a breath before apps), many tries get a firm one (feeds closed).', 'One tap, the line under the list says what it changes, then the page moves on by itself.', 'All questions now share one strip at the top: “Question 3 of 7” with a dot for each, so the test reads as one thing.', 'Not known: the exact wording of CleanPath’s 13 questions. My notes of the recording kept only their subjects (how often, first exposure, sex, spending, where you heard of the app). Those we do not ask: none of them changes a rule, and some are the most private things a person could be asked.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Have you tried to cut down <em>before</em>?</h3>
    <div style="margin-top:18px;display:flex;flex-direction:column;gap:10px">${[['first', 'This is my first try'], ['few', 'A few times'], ['many', 'Many times']].map(([k, t]) => `<button class="row lit ${S.tried === k ? 'sel' : ''}" data-tried="${k}" style="width:100%;min-height:58px;padding:0 18px;justify-content:space-between"><b style="font:400 20px var(--serif)">${t}</b><i class="seal"></i></button>`).join('')}</div>
    <div class="lit" style="margin-top:14px;padding:13px 15px"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">What this changes</p><p id="trl" style="font:400 16px/1.3 var(--serif);margin-top:6px"></p></div>
    <div style="margin-top:12px">${priv('No score. Only this phone knows.')}</div>
    <div class="sp"></div><div class="foot"><button class="quiet" data-next>Skip</button></div></div>`,
  mount(el, api) {
    const L = { first: 'A gentle start: a breath before your apps.', few: 'A steady start: a breath, and a daily limit.', many: 'A firm start: the feeds close. You can soften it any time.' };
    const line = () => { $('#trl', el).textContent = S.tried ? L[S.tried] : 'Pick one.'; }; line();
    el.addEventListener('click', e => { const b = e.target.closest('[data-tried]'); if (!b) return; S.tried = b.dataset.tried; $$('[data-tried]', el).forEach(x => x.classList.toggle('sel', x === b)); line(); api.haptic('tick'); api.after(() => api.next(), 1000); });
  } },

{ id: 'when', ch: 1, now: '11-when', kind: 'Question', why: 'when', name: 'When it gets you',
  notes: ['More than one answer now: most people have a few hard moments, not one.', 'Under the list a live card says what the picks change: quiet hours from nights or mornings, a breath before the apps for boredom, stress or in-between moments.', 'Continue counts the picks; nothing is left empty under the list.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">When does scrolling get you <em>most</em>?</h3>
    <div class="rows" style="margin-top:16px;gap:7px">${WHEN.map(([k, o, t]) => `<button class="row lit ${S.when.has(k) ? 'sel' : ''}" data-when="${k}" style="min-height:50px;padding:8px 14px">${O(o, 32)}<span class="tx"><b>${t}</b></span><i class="seal"></i></button>`).join('')}</div>
    <div class="lit" style="margin-top:10px;padding:11px 15px"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">What this changes</p><div id="wl" style="margin-top:6px;display:flex;flex-direction:column;gap:5px"></div></div>
    <div class="sp"></div>${F({ label: 'Continue', quiet: 'Skip' })}</div>`,
  mount(el, api) {
    const up = () => {
      const w = S.when, out = [];
      if (!S.sleepSet) { if (w.has('night')) S.quiet = [23 * 60, 7 * 60]; else if (w.has('morning')) S.quiet = [22 * 60, 8 * 60]; }
      if (w.has('night') || w.has('morning')) out.push(`Quiet hours ${fmt(S.quiet[0])}–${fmt(S.quiet[1])}`);
      if (w.has('bored') || w.has('stressed') || w.has('between')) out.push('A breath before your apps');
      if (w.has('stressed')) out.push('Help now, for hard moments');
      $('#wl', el).innerHTML = out.length ? out.map(t => `<p style="font:400 14.5px/1.28 var(--serif);display:flex;gap:8px"><span style="color:var(--gold)">✓</span>${t}</p>`).join('') : '<p class="fine">Pick one or more.</p>';
      api.cta(w.size ? `Continue · ${w.size} picked` : 'Pick at least one', !!w.size);
    };
    up();
    el.addEventListener('click', e => { const b = e.target.closest('[data-when]'); if (!b) return; const k = b.dataset.when; S.when.has(k) ? S.when.delete(k) : S.when.add(k); b.classList.toggle('sel'); api.haptic('tick'); up(); });
  } },

{ id: 'sleep', ch: 1, now: null, kind: 'Question', why: 'quiet', name: 'Your night',
  notes: ['Every-page pass (version 113): half of this page was empty. It now shows the night as a band on a noon-to-noon line that moves with the two clocks, the hours of sleep in gold, and the same “What this changes” card the other questions have.', 'New, from your comment: ask when they want to be asleep and up, then shape the app around it so it feels like it cares.', 'Two big times with − / + in 15-minute steps. The card under them shows, live, what Unlure will do with them: feeds go quiet 30 minutes before bed, a soft “bedtime soon” note, the tree planted when their day ends, a good-morning line at wake.', 'Later pages use it: quiet hours, the plan letter, the notification, the day end on the last page.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">${S.name ? S.name + ', when' : 'When'} do you want to be <em>asleep</em>?</h3>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:20px">
      ${[['bed', 'moon', 'Asleep by'], ['wake', 'sun', 'Up at']].map(([k, o, l]) => `<div class="lit" style="padding:14px 12px;text-align:center">
        <div style="display:flex;justify-content:center;align-items:center;gap:8px">${O(o, 28)}<span class="fine" style="letter-spacing:.12em;text-transform:uppercase">${l}</span></div>
        <p id="t-${k}" style="font:300 40px/1.1 var(--serif);margin-top:8px;font-variant-numeric:tabular-nums">${fmt(S[k])}</p>
        <div style="display:flex;justify-content:center;gap:8px;margin-top:8px"><button class="chip" data-t="${k}" data-d="-15" style="padding:6px 14px">−</button><button class="chip" data-t="${k}" data-d="15" style="padding:6px 14px">+</button></div></div>`).join('')}
    </div>
    <div style="margin-top:20px"><div style="display:flex;justify-content:space-between;font-size:11px;color:var(--ink3);margin:0 2px"><span>12</span><span>18</span><span>00</span><span>06</span><span>12</span></div>
      <div style="position:relative;height:12px;border-radius:6px;background:#1f1f24;margin-top:7px"><i id="sband" style="position:absolute;top:0;bottom:0;border-radius:6px;background:linear-gradient(90deg,#2b3a6b,#4b4a80 45%,#6d5a8a 75%,#e7c684);box-shadow:0 0 14px rgba(109,90,138,.45);transition:left .3s,width .3s"></i></div></div>
    <p id="slen" style="text-align:center;margin-top:12px;font:400 19px var(--serif);color:var(--gold2)"></p>
    <div class="lit" style="margin-top:14px;padding:13px 15px"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">What this changes</p><div id="sl" style="margin-top:6px;display:flex;flex-direction:column;gap:5px"></div></div>
    <div class="sp"></div>${F({ label: 'That’s my night', quiet: 'Skip' })}</div>`,
  mount(el, api) {
    const up = () => {
      const q0 = (S.bed - 30 + 1440) % 1440; S.quiet = [q0, S.wake]; S.sleepSet = true;
      $('#t-bed', el).textContent = fmt(S.bed); $('#t-wake', el).textContent = fmt(S.wake);
      const len = (S.wake - S.bed + 1440) % 1440;
      $('#slen', el).textContent = `${Math.floor(len / 60)} h${len % 60 ? ' ' + len % 60 + ' m' : ''} of sleep`; { const X = m => ((m - 720 + 1440) % 1440) / 14.4, sb = $('#sband', el); if (sb) { sb.style.left = X(S.bed) + '%'; sb.style.width = len / 14.4 + '%'; } }
      if ($('#sl', el)) $('#sl', el).innerHTML = [`Feeds go quiet at ${fmt(q0)}`, `A gentle nudge at ${fmt((S.bed - 45 + 1440) % 1440)}`, `“Good morning${S.name ? ', ' + S.name : ''}” at ${fmt(S.wake)}`]
        .map(t => `<p style="font:400 14.5px/1.28 var(--serif);display:flex;gap:8px"><span style="color:var(--gold)">✓</span>${t}</p>`).join('');
    };
    up();
    el.addEventListener('click', e => { const b = e.target.closest('[data-t]'); if (!b) return; const k = b.dataset.t; S[k] = (S[k] + +b.dataset.d + 1440) % 1440; api.haptic('tick'); up(); });
  } },

{ id: 'feel', ch: 1, now: '12-feel', kind: 'Question', why: 'feel', name: 'How it leaves you',
  notes: ['Each feeling chip has its brass object (moon for tired, a drop for guilty, a wave for anxious, a broken heart for lonely…). Below, the real pause-screen card shows the words live: “Remember: it leaves you tired and behind on things.”', 'Feelings are words, not rows: large chips that wrap, picked ones turn gold.', 'New: “In my own words” opens a field right in place. What the person writes becomes a gold chip of its own, picked, and can be tapped off again.', 'The use is stated plainly: these words come back on the pause and block screens.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">How do you feel after a <em>long scroll</em>?</h3>
    <div class="chips" id="fc" style="gap:10px;margin-top:22px">${[...new Set(['Tired', 'Guilty', 'Behind on things', 'Anxious', 'Numb', 'Lonely', 'Honestly fine', ...S.feel])].map(f => `<button class="chip ${S.feel.has(f) ? 'sel' : ''}" data-feel="${f.replace(/"/g, '&quot;')}" style="display:flex;align-items:center;gap:8px;font-size:16.5px;padding:9px 18px 9px 9px">${glyph(FEELICON[f] || 'pencil', 28)}${f.replace(/</g, '&lt;')}</button>`).join('')}<button class="chip" id="fown" style="font-size:16px;padding:13px 18px;background:none;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.45);color:var(--gold2)">＋ My own words</button></div>
    <form id="fform" hidden style="margin-top:14px"><label class="field lit" style="margin-top:0;display:flex;align-items:center;gap:10px;padding:10px 10px 10px 18px"><input id="fin" maxlength="40" placeholder="Like “empty” or “wired”" autocomplete="off" style="font-size:20px;margin:0;flex:1;min-width:0"><button class="chip sel" style="flex:none;padding:9px 14px;font-size:14px">Add</button></label></form>
    <div class="sp"></div>
    <div style="border-radius:20px;padding:12px 14px;background:linear-gradient(180deg,#1d1a14,#141210);box-shadow:inset 0 0 0 1px rgba(231,198,132,.25);display:flex;gap:12px;align-items:center;margin-bottom:12px">
      ${glyph('pause', 36)}<div style="min-width:0"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">Your pause screen</p><p id="fp" style="font:400 17px var(--serif);margin-top:2px"></p></div></div>
    ${F({ label: 'Next', quiet: 'Skip' })}</div>`,
  mount(el, api) {
    const form = $('#fform', el), input = $('#fin', el);
    const fp = () => { const f = [...S.feel].filter(x => x !== 'Honestly fine'); $('#fp', el).textContent = f.length ? `Remember: it leaves you ${f.slice(0, 2).join(' and ').toLowerCase()}.` : 'Pick how it leaves you'; };
    fp(); el.addEventListener('click', () => setTimeout(fp, 0));
    el.addEventListener('click', e => {
      if (e.target.closest('#fown')) { form.hidden = false; input.focus({ preventScroll: true }); phone.scrollTop = 0; return; }
      const b = e.target.closest('[data-feel]'); if (!b) return; const f = b.dataset.feel; S.feel.has(f) ? S.feel.delete(f) : S.feel.add(f); b.classList.toggle('sel'); api.haptic('tick');
    });
    form.addEventListener('submit', e => {
      e.preventDefault(); const v = input.value.trim(); if (!v) return;
      const word = v.charAt(0).toUpperCase() + v.slice(1);
      S.feel.add(word);
      const chip = document.createElement('button'); chip.className = 'chip sel'; chip.dataset.feel = word; chip.textContent = word; chip.style.cssText = 'font-size:17px;padding:13px 20px;animation:pop .35s';
      $('#fown', el).before(chip); input.value = ''; form.hidden = true; api.haptic('tick'); input.blur(); phone.scrollTop = 0;
    });
  } },

{ id: 'answers', ch: 1, now: '13-answers', kind: 'Scene', why: 'def', name: 'Here is where to start',
  notes: ['Each answer lands as a card with a gold “Added to your plan” mark, one after another, with a tick haptic each.', 'Cards say why (“Because nights are the hardest”) in gold small caps and what changed in serif.', 'This is the first “it listened to me” moment, so it gets time: 0.5 s between cards.'],
  html: () => {
    const c = [];
    if (S.sleepSet) c.push(['moon', `Asleep by ${fmt(S.bed)}`, `Feeds quiet from ${fmt(S.quiet[0])}.`]);
    else if (S.when.has('night') || S.goals.has('nights')) c.push(['moon', 'Nights are the hardest', `Quiet ${fmt(S.quiet[0])}–${fmt(S.quiet[1])}.`]);
    else if (S.when.has('morning') && !S.sleepSet) c.push(['bed', 'You want your mornings', `Quiet ${fmt(S.quiet[0])}–${fmt(S.quiet[1])}.`]);
    if (S.goals.has('adult')) c.push(['adult', 'Adult content', 'Closed everywhere.']);
    c.push(['pause', ({ bored: 'Boredom is when it hooks you', stressed: 'Stress is when it hooks you', between: 'The in-between moments hook you' })[['bored', 'stressed', 'between'].find(k => S.when.has(k))] || 'Every time you reach for it', 'A breath before your apps.']);
    if (S.tried === 'many') c.push(['shield', 'You have tried many times', 'A firm start: the feeds close.']); else if (S.tried === 'few') c.push(['shield', 'You have tried before', 'A steady start: a breath and a limit.']);
    return `<div style="flex:1;display:flex;flex-direction:column">
      <h3 class="t" style="margin-top:24px">Here is where to <em>start</em>.</h3>
      <div class="rows" style="margin-top:22px;gap:10px">${c.map(([o, w, t], i) => `<div class="lit add" style="display:flex;gap:14px;padding:16px;opacity:0;transform:translateY(14px);transition:opacity .6s,transform .6s cubic-bezier(.2,.7,.2,1)">${O(o, 46)}<div style="flex:1"><p style="font:600 11px var(--sans);letter-spacing:.1em;text-transform:uppercase;color:var(--gold)">${w}</p><p style="font:400 18px/1.3 var(--serif);margin-top:5px">${t}</p><p class="addmark" style="font-size:12px;color:var(--gold2);margin-top:8px;opacity:0;transition:opacity .4s .4s">✓ Added to your plan</p></div></div>`).join('')}</div>
      <div class="sp"></div>${F({ label: 'Start me there' })}</div>`;
  },
  mount(el, api) { $$('.add', el).forEach((c, i) => api.after(() => { c.style.opacity = 1; c.style.transform = 'none'; $('.addmark', c).style.opacity = 1; api.haptic('tick'); }, 300 + i * 550)); } },

{ id: 'start', ch: 1, now: '14-start', kind: 'Setup', why: 'start', name: 'Your real starting point',
  notes: ['Every-page pass (version 113): the copy of the settings row is gone from this page; the person sees the real one a moment later if they choose their real numbers. One thing less to read.', 'Shows what the permission unlocks: the person’s own numbers, blurred behind glass, instead of a paragraph about it.', 'A small copy of the Android settings row shows exactly which switch to flip, animated once.', '“Rather guess?” stays, as a real slider whose value feeds the next pages.', 'From Tim Gabe’s videos: when the first real value only appears after the work, people leave, and few hand access to an app they just installed. So the guess leads and shows the year at once; usage access is the quiet second choice, “make it exact”.', 'Allow opens the real settings row; the moment the switch is on, Unlure brings itself back (no “come back” step): the numbers un-blur and “Got it. These are your numbers.” Android: watch the permission with AppOpsManager and relaunch the setup screen.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Your <em>starting point</em></h3><p class="s">A guess is enough to begin.</p>
    <div style="margin-top:14px;text-align:center"><p style="font:300 44px/1 var(--serif);color:var(--gold2)" id="hrsl">About ${hoursTxt()} a day</p><p class="fine" id="hrsd" style="margin-top:6px">${days()} days of this year</p>
      <input type="range" id="hrs" min="0.5" max="6" step="0.5" value="${S.hours}" style="width:100%;accent-color:#e7c684;margin-top:10px" aria-label="Hours a day"></div>
    <p style="font:500 13px var(--sans);color:var(--ink2);margin-top:18px">Or make it exact</p>
    <div class="lit" style="margin-top:8px;padding:18px;overflow:hidden">
      <div style="filter:blur(4.5px);opacity:.8"><p style="font:300 46px var(--serif);color:var(--gold2)">3 h 12 m</p><p class="fine">a day in feed apps · 41 opens · longest 52 min</p>
        <div style="display:flex;gap:4px;align-items:flex-end;height:46px;margin-top:10px">${[30, 44, 26, 60, 80, 52, 90].map(h => `<i style="flex:1;height:${h}%;background:var(--gold);border-radius:3px;opacity:.7"></i>`).join('')}</div></div>
      <div style="position:absolute;inset:0;display:grid;place-items:center"><p style="display:flex;gap:8px;align-items:center;background:rgba(9,9,10,.7);padding:8px 14px;border-radius:99px;font-size:13px">${LOCK} Read on this phone. No score.</p></div>
    </div>
    <div class="sp"></div>${F({ label: 'That’s my day', quiet: 'Use my real numbers' })}</div>`,
  mount(el, api) {
    el.addEventListener('click', e => {
      const c = e.target.closest('.quiet'); if (!c) return; e.stopPropagation(); e.preventDefault();
      trip(api, [[SETTINGS_ROW('Usage access', 'Unlure', false), 900], [SETTINGS_ROW('Usage access', 'Unlure', true), 700]], () => {
        c.dataset.ok = 1; S.usageOk = true; const g = $('.lit [style*="blur"]', el); if (g) { g.style.transition = 'filter .8s,opacity .8s'; g.style.filter = 'none'; g.style.opacity = 1; }
        const lockp = $('.lit [style*="inset:0;display:grid"]', el); if (lockp) lockp.remove();
        c.remove(); S.hours = 3.2; $('#hrs', el).value = 3; $('#hrsl', el).textContent = `${hoursTxt()} a day`; $('#hrsd', el).textContent = `${days()} days of this year`; api.cta('These are my numbers', true); api.haptic('firm'); react('Got it. These are your numbers.');
      });
    }, true);
    $('#hrs', el).addEventListener('input', e => { S.hours = +e.target.value; $('#hrsl', el).textContent = `About ${hoursTxt()} a day`; $('#hrsd', el).textContent = `${days()} days of this year`; });
  } },

chapter(2, 'ch2', 'sapling', 'Why it’s so hard to stop', 'It isn’t you. Four short pages on how feeds are built to keep you.'),

{ id: 'year', ch: 2, mood: 'bad', now: '15-year', kind: 'Scene', why: 'why', name: 'The year',
  notes: ['One number does the work: it counts up from 0 in Fraunces Light at 128 pt with a soft gold glow.', 'Then the year fills dot by dot: ember for the days in feeds, gold for the days halving it gives back.', 'Lifetime and the “halving is a real result” line join as one sentence at the bottom.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column">
    <p class="s" style="margin-top:28px;color:var(--ink);font-size:17px">${S.name ? S.name + ', about' : 'About'} ${hoursTxt()} a day is</p>
    <div class="big-n" id="bn">0<small>days a year</small></div>
    <div class="dots" id="dots">${Array.from({ length: 365 }, () => '<i></i>').join('')}</div>
    <p class="fine" style="font-size:11px;margin-top:6px">Each dot is one day of your year.</p>
    <div class="legend"><span style="color:#ff9a90"><b id="lgr">${days()}</b>days lost to feeds</span><span id="lgg" style="color:var(--gold2);opacity:0;transition:opacity .6s"><b>${Math.floor(days() / 2)}</b>back if you halve it</span></div>
    <div class="sp"></div>
    ${F({ label: 'What does it do to me?' })}</div>`,
  mount(el, api) {
    const n = days(), bn = $('#bn', el), d = $$('#dots i', el), half = Math.floor(n / 2);
    let k = 0; const t0 = performance.now();
    const tick = () => { const p = Math.min(1, (performance.now() - t0) / 1400); bn.firstChild.textContent = Math.round(n * (1 - Math.pow(1 - p, 3))); if (p < 1) api.raf(tick); }; api.raf(tick);
    /* the lost days light up red across the year (spread out, as they really are), then half of them turn gold */
    const pick = Array.from({ length: n }, (_, i) => Math.floor((i + .5) * 365 / n));
    api.every(() => { if (k < n) { d[pick[k]].className = 'r'; k++; } }, Math.max(8, 1400 / n));
    api.after(() => { pick.filter((_, i) => i % 2 === 0).slice(0, half).forEach((x, j) => api.after(() => { d[x].className = 'g'; }, j * 30)); $('#lgg', el).style.opacity = 1; api.haptic('tick'); }, 1900);
  } },

{ id: 'cost', ch: 2, mood: 'bad', now: '16-cost', kind: 'Scene', why: 'why', name: 'What it does to you',
  notes: ['Deeper pass (version 116): the gold button was hidden until the fourth card, with only a faint “Tap to continue”. The button is now always there: it says “Next” through the four cards and “Why is it so hard?” on the last.', 'Red and heavy for the problem: no beam, rays or sparks here (those mean good things). A low dim red glow flickers unevenly, grey ash drifts down, the object is dulled and sinks slightly. Key words and dots are red. Gold and light come back when the fixes start.', 'Told the way Opal and CleanPath tell it: one problem per screen, one large object on a lit stage, tap to go on. Not a list.', 'Each screen names the effect in big words (“It steals your sleep.”) and the cause in one plain line under it (“One more video at night becomes an hour.”). The study sits as small print, so nothing is invented.', 'The person’s own problems come first, from their answers; the others follow, so all four are always told. Dots show where you are.', 'No scary score, no made-up percentages (CleanPath’s 95/100 and Opal’s guilt years are what we refuse).', 'From the rival research (2 Dec): rivals state causes that their sources never showed (“porn is a drug”). Each line under the headline now says only what its named study found: an association, a tested result, or a recognised condition. Nothing claims more than the paper does.'],
  html: () => {
    const all = [
      ['eye', 'Porn', 'It pulls you back, more than you want.', 'For some people it becomes hard to stop.', 'Compulsive sexual behaviour disorder, WHO ICD-11', S.goals.has('adult')],
      ['target', 'Focus', 'It breaks your focus.', 'People who switch feeds the most were worse at ignoring distractions.', 'Ophir, Nass & Wagner, PNAS 2009', S.when.has('between') || S.when.has('bored') || S.goals.has('time')],
      ['bed', 'Sleep', 'It steals your sleep.', 'More screen time went with later, shorter sleep.', 'Hale & Guan, Sleep Medicine Reviews 2015', S.when.has('night') || S.sleepSet || S.goals.has('nights')],
      [({ Tired: 'moon', 'Behind on things': 'hourglass', Guilty: 'drop', Anxious: 'wave', Numb: 'dial', Lonely: 'broken' })[[...S.feel].find(f => f !== 'Honestly fine')] || 'broken', 'Mood', S.feel.size && !S.feel.has('Honestly fine') ? `It leaves you ${[...S.feel].slice(0, 2).join(' and ').toLowerCase()}.` : 'It leaves you feeling worse.', 'Students who cut to 30 minutes a day felt less lonely and low.', 'Hunt et al., J. Social and Clinical Psychology 2018', S.feel.size && !S.feel.has('Honestly fine')]];
    const fr = [...all.filter(x => x[5]), ...all.filter(x => !x[5])];
    return `<div class="r redz" style="flex:1;display:flex;flex-direction:column;cursor:pointer" id="cw">
      <p class="fine" style="letter-spacing:.14em;text-transform:uppercase;color:var(--red2);margin-top:22px;text-align:center">What it does to you</p>
      <div style="position:relative;flex:1;min-height:420px">${fr.map(([o, t, eff, cause, src, mine], i) => `<div class="cfr" style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;text-align:center;opacity:${i ? 0 : 1};transform:translateX(${i ? 40 : 0}px);transition:opacity .5s,transform .6s cubic-bezier(.2,.8,.2,1);pointer-events:none">
          <div style="margin-top:14px">${STAGE(glyph(o, 150), 96, 6)}</div>
          <p style="font:600 11px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--ink3);margin-top:10px">${t}${mine ? ' · <span style="color:var(--red2)">yours</span>' : ''}</p>
          <h3 class="t" style="margin-top:8px;font-size:31px;line-height:1.12;max-width:310px">${eff.replace(/^(It \S+)/, '<em>$1</em>')}</h3>
          <p class="s" style="margin-top:12px;max-width:290px;color:var(--ink2)">${cause}</p>
          <p style="margin-top:auto;font-size:11px;color:var(--ink3)">${src}</p></div>`).join('')}</div>
      <div style="display:flex;justify-content:center;gap:7px;margin:14px 0 10px">${fr.map((_, i) => `<i class="cdot" style="width:${i ? 6 : 18}px;height:6px;border-radius:3px;background:${i ? 'rgba(255,255,255,.18)' : 'var(--red)'};transition:all .35s"></i>`).join('')}</div>
      <p class="fine" id="ctap" style="text-align:center;min-height:18px"></p>
      <div id="cfoot">${F({ label: 'Next', fine: '' })}</div></div>`;
  },
  mount(el, api) {
    const fr = $$('.cfr', el), dots = $$('.cdot', el); let k = 0;
    const show = n => { fr.forEach((f, i) => { f.style.opacity = i === n ? 1 : 0; f.style.transform = `translateX(${i === n ? 0 : i < n ? -40 : 40}px)`; }); dots.forEach((d, i) => { d.style.width = i === n ? '18px' : '6px'; d.style.background = i <= n ? 'var(--red)' : 'rgba(255,255,255,.18)'; }); };
    el.addEventListener('click', e => {
      if (e.target.closest('#cta') && k === fr.length - 1) return;
      if (k < fr.length - 1) { e.stopPropagation(); e.preventDefault(); k++; show(k); api.haptic('tick'); if (k === fr.length - 1) api.cta('Why is it so hard?', true); }
    }, true);
  } },

{ id: 'tricks', ch: 2, mood: 'bad', now: '17-tricks', kind: 'Scene', why: 'why', name: 'Four tricks',
  notes: ['Owner comment (2 Dec): work on this whole page. All four tricks are now at the same level, and each ends in a fact about what the person just did, in gold, with a gold mark on its tab. Scroll: a real-looking feed with a counter, “8 posts, and it made more. It never ends.” Rewards: refresh with a row of dots for misses and prizes, “5 pulls for 1 prize. You kept pulling anyway.” Autoplay: a “Next in 3” ring with a tiny cancel, “3 videos started. You chose none of them.” Alerts: “You cleared it 3 times. It came back every time.” The lesson is the person’s own count, never a claim from us.', 'Owner comment (2 Dec): work on the alerts trick and improve it. It was an icon with a red dot. It is now the real mechanism in small: a banner slides down with bait (“Someone you may know just posted”), the icon shakes, the badge appears. Clear it and a clock starts counting how long it stays quiet: a second or two, then it calls again. Leave it alone and it nags, the number climbing. After three clears the page says it plainly: “You cleared it 3 times. It came back every time.”', 'Move between the tricks four ways: swipe the playground, the ‹ › arrows, the tabs, or the main button, which says “Next trick” until the last one and then “I see the tricks”. Dots show where you are.', 'Each trick is something to feel, not read: a feed with no bottom, a refresh that sometimes pays, a video that starts on its own, a red dot that comes back.', 'One playground, a gold segmented control, one sentence of explanation under it.', 'The “None of this means something is wrong with you” line stays as the footer.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Feeds use <em class="bad">four tricks</em>.</h3>
    <div class="seg" style="margin-top:16px" id="tseg">${['Scroll', 'Rewards', 'Autoplay', 'Alerts'].map((x, i) => `<button data-tr="${i}" class="${i ? '' : 'on'}">${x}</button>`).join('')}</div>
    <div style="position:relative;margin-top:12px">
      <div class="lit" id="play" style="height:250px;overflow:hidden;position:relative;touch-action:pan-y"></div>
      <button id="tprev" aria-label="Previous trick" class="tnav" style="left:-6px">‹</button><button id="tnext" aria-label="Next trick" class="tnav" style="right:-6px">›</button></div>
    <div style="display:flex;justify-content:center;gap:6px;margin-top:10px" id="tdots">${[0, 1, 2, 3].map(i => `<i style="width:${i ? 6 : 18}px;height:6px;border-radius:3px;background:${i ? 'rgba(255,255,255,.18)' : 'var(--gold)'};transition:all .3s"></i>`).join('')}</div>
    <p class="fine" id="tprompt" style="text-align:center;margin-top:8px;color:var(--gold2)"></p>
    <style>.tnav{position:absolute;top:50%;margin-top:-18px;width:36px;height:36px;border-radius:50%;background:rgba(20,20,22,.85);box-shadow:inset 0 0 0 1px rgba(231,198,132,.35);color:var(--gold2);font:400 22px/34px var(--serif);z-index:3}.tnav[disabled]{opacity:.25}</style>
    <p class="s" id="tbody" style="font-size:15px;margin-top:8px;min-height:44px;transition:color .3s"></p>
    <div class="sp"></div>${F({ label: 'Next trick', fine: '<p class="fine" style="text-align:center">It’s design, not you.</p>' })}</div>`,
  mount(el, api) {
    const play = $('#play', el), P = $('#tprompt', el), B = $('#tbody', el); let stop = []; const got = new Set();
    const lesson = (i, text) => { got.add(i); const tab = $$('[data-tr]', el)[i]; if (tab && !tab.querySelector('i')) tab.insertAdjacentHTML('beforeend', '<i style="display:inline-block;width:6px;height:6px;border-radius:50%;background:var(--gold);margin-left:6px;vertical-align:middle;box-shadow:0 0 6px rgba(231,198,132,.8)"></i>'); if (cur === i) { B.textContent = text; B.style.color = 'var(--gold2)'; B.animate([{ opacity: 0, transform: 'translateY(6px)' }, { opacity: 1, transform: 'none' }], { duration: 450 }); api.haptic('firm'); } };
    const clear = () => { stop.forEach(clearInterval); stop = []; play.innerHTML = ''; };
    const T = [
      ['Scroll it. Try to reach the end.', 'There is no end. So nothing tells you to stop.', () => {
        const WHO = ['cityrunner', 'deepsea.daily', 'late.night.cook', 'trailcam', 'fit.in.60', 'quick.facts', 'van.life', 'tiny.kitchen'], CAP = ['Wait for the end…', 'Part 3 of 9', 'You won’t believe this', 'Watch till the end', 'Day 47 of trying', 'Nobody talks about this', 'POV: it finally worked', 'Save this for later'];
        play.innerHTML = `<div id="sc" style="position:absolute;inset:0 0 34px;overflow-y:auto;padding:10px;display:flex;flex-direction:column;gap:9px;scrollbar-width:none"></div>
          <div style="position:absolute;left:0;right:0;bottom:0;height:34px;display:flex;align-items:center;justify-content:center;gap:6px;font-size:12px;color:var(--ink3);background:linear-gradient(180deg,transparent,#161617 40%)"><span><b id="scn" style="color:var(--ink2);font-variant-numeric:tabular-nums">0</b> posts passed</span><span>·</span><span id="sce">the end: not found</span></div>`;
        const sc = $('#sc', play); let n = 0, passed = 0, told = false;
        const add = k => { for (let i = 0; i < k; i++) { const h = (n * 47) % 360, likes = ((n * 7919) % 900 + 12) / 10; n++;
          sc.insertAdjacentHTML('beforeend', `<div class="fp" style="flex:none;border-radius:14px;background:#1b1b1e;padding:9px;animation:rise .35s ease both"><div style="display:flex;align-items:center;gap:8px"><i style="width:22px;height:22px;border-radius:50%;background:hsl(${h} 30% 40%)"></i><b style="font:600 12px var(--sans)">@${WHO[n % WHO.length]}</b></div>
            <div style="height:74px;border-radius:10px;margin-top:8px;background:linear-gradient(150deg,hsl(${h} 26% 26%),hsl(${(h + 60) % 360} 22% 14%));display:flex;align-items:flex-end;padding:8px;font-size:12px;color:rgba(255,255,255,.85)">${CAP[n % CAP.length]}</div>
            <div style="display:flex;gap:14px;margin-top:7px;font-size:11px;color:var(--ink3)"><span>♥ ${likes.toFixed(1)}K</span><span>Reply</span><span>Share</span></div></div>`); } };
        add(5);
        sc.addEventListener('scroll', () => { if (sc.scrollTop + sc.clientHeight > sc.scrollHeight - 260) add(4);
          const now = Math.floor(sc.scrollTop / 152); if (now > passed) { passed = now; $('#scn', play).textContent = passed; if (passed % 3 === 0) api.haptic('tick'); }
          if (passed >= 8 && !told) { told = true; const e = $('#sce', play); e.textContent = 'still no end'; e.style.color = 'var(--gold2)'; lesson(0, `${passed} posts, and it made more. It never ends.`); } });
      }],
      ['Pull to refresh. Do it a few times.', 'Mostly nothing. Sometimes a prize. That gap is what hooks you.', () => {
        play.innerHTML = `<div style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:12px;padding:0 16px">
          <div id="rwc" style="width:100%;min-height:74px;border-radius:16px;background:#1b1b1e;display:grid;place-items:center;text-align:center;padding:12px;transition:background .3s,box-shadow .3s"><p id="rw" style="font:400 20px/1.25 var(--serif);color:var(--ink3)">Nothing yet</p></div>
          <button id="rf" class="chip" style="font-size:15px;padding:11px 20px;display:flex;align-items:center;gap:8px"><span id="rfi" style="display:inline-block">↻</span> Refresh</button>
          <div style="display:flex;gap:5px;height:14px;align-items:center" id="rdots"></div>
          <p style="font-size:11.5px;color:var(--ink3)"><b id="rp" style="color:var(--ink2)">0</b> pulls · <b id="rh" style="color:var(--gold2)">0</b> prizes</p></div>`;
        const WIN = ['12 new likes', 'Someone followed you', 'Your post is taking off'], LOSE = ['Nothing new', 'Nothing new', 'You’re all caught up', 'Nothing new'];
        let c = 0, hits = 0, busy = false, told = false;
        $('#rf', play).onclick = () => { if (busy) return; busy = true; const r = $('#rw', play), card = $('#rwc', play); r.textContent = '…'; r.style.color = 'var(--ink3)'; card.style.background = '#1b1b1e'; card.style.boxShadow = 'none';
          $('#rfi', play).animate([{ transform: 'rotate(0)' }, { transform: 'rotate(360deg)' }], { duration: 650, easing: 'ease-in-out' });
          api.after(() => { if (!r.isConnected) return; c++; const hit = c === 3 || (c > 3 && Math.random() < .2); if (hit) hits++;
            r.textContent = hit ? WIN[(hits - 1) % WIN.length] : LOSE[c % LOSE.length]; r.style.color = hit ? 'var(--gold2)' : 'var(--ink2)';
            if (hit) { card.style.background = 'rgba(231,198,132,.1)'; card.style.boxShadow = 'inset 0 0 0 1.5px rgba(231,198,132,.7),0 0 24px rgba(231,198,132,.25)'; card.animate([{ transform: 'scale(.96)' }, { transform: 'scale(1.04)' }, { transform: 'scale(1)' }], { duration: 380 }); api.haptic('firm'); } else api.haptic('tick');
            $('#rdots', play).insertAdjacentHTML('beforeend', `<i style="width:${hit ? 12 : 7}px;height:${hit ? 12 : 7}px;border-radius:50%;background:${hit ? 'var(--gold)' : 'rgba(255,255,255,.2)'};${hit ? 'box-shadow:0 0 8px rgba(231,198,132,.8)' : ''}"></i>`);
            $('#rp', play).textContent = c; $('#rh', play).textContent = hits; busy = false;
            if (c >= 5 && !told) { told = true; lesson(1, `${c} pulls for ${hits} prize${hits === 1 ? '' : 's'}. You kept pulling anyway.`); } }, 700); };
      }],
      ['Do nothing. Count what you chose.', 'The next one starts before you decide.', () => {
        play.innerHTML = `<div style="position:absolute;inset:12px 12px 40px;border-radius:14px;overflow:hidden;background:linear-gradient(160deg,#3a2e28,#151210)" id="vcard">
            <div id="vbg" style="position:absolute;inset:0;transition:background .5s"></div>
            <div style="position:absolute;left:12px;right:12px;bottom:12px"><p id="vn" style="font:400 19px var(--serif)">Video 1</p><div style="height:3px;background:rgba(255,255,255,.18);border-radius:2px;margin-top:7px;overflow:hidden"><i id="vb" style="display:block;height:100%;width:0;background:#fff"></i></div></div>
            <div id="vnext" style="position:absolute;right:10px;top:10px;display:flex;align-items:center;gap:8px;padding:6px 8px 6px 10px;border-radius:99px;background:rgba(0,0,0,.6);font-size:12px;opacity:0;transition:opacity .3s"><span>Next in <b id="vsec">3</b></span><svg width="22" height="22" viewBox="0 0 22 22" style="transform:rotate(-90deg)"><circle cx="11" cy="11" r="8" fill="none" stroke="rgba(255,255,255,.2)" stroke-width="2.5"/><circle id="vring" cx="11" cy="11" r="8" fill="none" stroke="#fff" stroke-width="2.5" stroke-dasharray="50.3" stroke-dashoffset="50.3"/></svg><button id="vx" style="font-size:11px;color:rgba(255,255,255,.45);padding:2px 4px">cancel</button></div></div>
          <p style="position:absolute;left:0;right:0;bottom:12px;text-align:center;font-size:11.5px;color:var(--ink3)"><b id="vauto" style="color:#ff8f84">0</b> started by themselves · <b style="color:var(--ink2)">0</b> chosen by you</p>`;
        let v = 1, t = 0, autos = 0, told = false; const LEN = 4.2, CD = 3;
        stop.push(setInterval(() => { if (!$('#vb', play)) return; t += .08; const left = LEN - t;
          $('#vb', play).style.width = Math.min(100, t / LEN * 100) + '%';
          const nx = $('#vnext', play); if (left <= CD && left > 0) { nx.style.opacity = 1; $('#vsec', play).textContent = Math.ceil(left); $('#vring', play).style.strokeDashoffset = 50.3 * (left / CD); } else nx.style.opacity = 0;
          if (t >= LEN) { t = 0; v++; autos++; $('#vn', play).textContent = 'Video ' + v; $('#vauto', play).textContent = autos; $('#vbg', play).style.background = `linear-gradient(160deg,hsl(${v * 67 % 360} 24% 24%),#131112)`; $('#vcard', play).animate([{ transform: 'translateY(14px)', opacity: .5 }, { transform: 'none', opacity: 1 }], { duration: 300 }); api.haptic('tick');
            if (autos >= 3 && !told) { told = true; lesson(2, `${autos} videos started. You chose none of them.`); } } }, 80));
        $('#vx', play).onclick = e => { e.stopPropagation(); t = Math.max(0, LEN - CD - .6); react('It only waits. It starts again.'); };
      }],
      ['Clear the red dot. See how long it stays quiet.', 'It is built to call you back.', () => {
        const BAIT = ['Someone you may know just posted', 'You have 1 new like', 'See what you missed today', '3 people viewed your profile', 'A post is getting attention', 'It’s been a while…'];
        play.innerHTML = `<div id="nw" style="position:absolute;inset:0;overflow:hidden">
          <div id="nb" style="position:absolute;left:12px;right:12px;top:10px;display:flex;gap:10px;align-items:center;padding:9px 11px;border-radius:16px;background:rgba(46,44,42,.96);box-shadow:0 10px 24px -8px rgba(0,0,0,.8);transform:translateY(-70px);transition:transform .45s cubic-bezier(.2,.9,.3,1.1);z-index:3">
            <div style="width:30px;height:30px;border-radius:8px;background:#e5484d;flex:none;display:grid;place-items:center;color:#fff;font:700 15px var(--sans)">f</div>
            <div style="min-width:0"><b style="font:600 12.5px var(--sans);display:block">Feed <span style="font-weight:400;color:var(--ink3)">· now</span></b><span id="nbt" style="font-size:12.5px;color:var(--ink2);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;display:block"></span></div></div>
          <div style="position:absolute;inset:0;display:grid;place-items:center">
            <button id="nt" aria-label="Clear the alert" style="position:relative;margin-top:14px">
              <i id="nr" style="position:absolute;inset:-14px;border-radius:50%;box-shadow:0 0 0 2px rgba(229,72,77,.7);opacity:0;pointer-events:none"></i>
              ${O('chat', 96)}
              <i id="dot" style="position:absolute;top:0;right:-2px;min-width:26px;height:26px;padding:0 6px;border-radius:13px;background:#e5484d;box-shadow:0 0 0 3px #161617,0 0 16px rgba(229,72,77,.7);color:#fff;font:700 13px/26px var(--sans);font-style:normal;text-align:center;transform:scale(0);transition:transform .3s cubic-bezier(.3,1.8,.5,1)">1</i></button></div>
          <div style="position:absolute;left:0;right:0;bottom:12px;text-align:center"><p id="nq" style="font:400 15px var(--serif);color:var(--ink2);min-height:21px"></p>
            <p style="font-size:11.5px;color:var(--ink3);margin-top:3px">Quiet for <b id="ns" style="color:var(--ink2);font-variant-numeric:tabular-nums">0.0</b> s · called back <b id="nc" style="color:#ff8f84">0</b> times</p></div></div>`;
        const dot = $('#dot', play), nb = $('#nb', play), nt = $('#nt', play), nq = $('#nq', play);
        let n = 0, calls = 0, quietFrom = null, cleared = 0, timer = null, alive = true;
        const buzz = () => { if (!alive || !nt.isConnected) return; n = n ? n + 1 + Math.floor(Math.random() * 3) : 1; calls++; quietFrom = null;
          dot.textContent = n > 9 ? '9+' : n; dot.style.transform = 'scale(1)'; $('#nc', play).textContent = calls; $('#nbt', play).textContent = BAIT[(calls - 1) % BAIT.length];
          nb.style.transform = 'none'; clearTimeout(nb._t); nb._t = setTimeout(() => { nb.style.transform = 'translateY(-70px)'; }, 2300);
          nt.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(-9deg)' }, { transform: 'rotate(9deg)' }, { transform: 'rotate(-6deg)' }, { transform: 'rotate(6deg)' }, { transform: 'rotate(0)' }], { duration: 420 });
          $('#nr', play).animate([{ opacity: .9, transform: 'scale(.7)' }, { opacity: 0, transform: 'scale(1.5)' }], { duration: 700, easing: 'ease-out' });
          $('#nw', play).animate([{ transform: 'translateX(0)' }, { transform: 'translateX(-3px)' }, { transform: 'translateX(3px)' }, { transform: 'translateX(-2px)' }, { transform: 'translateX(0)' }], { duration: 260 });
          api.haptic('firm'); nq.textContent = cleared ? 'It came back.' : ''; if (cleared >= 3 && !got.has(3)) lesson(3, `You cleared it ${cleared} times. It came back every time.`);
          /* left alone, it nags: the number climbs */
          clearTimeout(timer); timer = setTimeout(buzz, 3200 + Math.random() * 1800); };
        nt.onclick = () => { if (!n) return; n = 0; cleared++; dot.style.transform = 'scale(0)'; nb.style.transform = 'translateY(-70px)'; quietFrom = performance.now(); nq.style.color = ''; nq.textContent = 'Quiet…'; api.haptic('tick');
          clearTimeout(timer); timer = setTimeout(buzz, 1300 + Math.random() * 1500); };
        stop.push(setInterval(() => { if (quietFrom != null && $('#ns', play)) $('#ns', play).textContent = ((performance.now() - quietFrom) / 1000).toFixed(1); }, 100));
        timer = setTimeout(buzz, 800); api.onLeave(() => { alive = false; clearTimeout(timer); clearTimeout(nb._t); });
        /* leaving this trick for another stops it too */
        const mo = new MutationObserver(() => { if (!nt.isConnected) { alive = false; clearTimeout(timer); mo.disconnect(); } }); mo.observe(play, { childList: true });
      }]];
    let cur = 0;
    const pick = (i, dir = 0) => { cur = i; clear(); P.textContent = T[i][0]; B.textContent = T[i][1]; B.style.color = ''; T[i][2](); $$('[data-tr]', el).forEach((b, j) => b.classList.toggle('on', i === j));
      if (dir) play.animate([{ transform: `translateX(${dir * 60}px)`, opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 380, easing: 'cubic-bezier(.2,.8,.2,1)' });
      $$('#tdots i', el).forEach((d, j) => { d.style.width = j === i ? '18px' : '6px'; d.style.background = j <= i ? 'var(--gold)' : 'rgba(255,255,255,.18)'; });
      $('#tprev', el).disabled = i === 0; $('#tnext', el).disabled = i === 3; api.cta(i === 3 ? 'I see the tricks' : 'Next trick', true); };
    const go = d => { const i = Math.max(0, Math.min(3, cur + d)); if (i !== cur) { pick(i, d); api.haptic('tick'); } };
    $('#tseg', el).addEventListener('click', e => { const b = e.target.closest('[data-tr]'); if (b) { const i = +b.dataset.tr; pick(i, i > cur ? 1 : -1); api.haptic('tick'); } });
    $('#tprev', el).onclick = () => go(-1); $('#tnext', el).onclick = () => go(1);
    /* the main button walks through the tricks first, then moves on */
    el.addEventListener('click', e => { if (e.target.closest('#cta') && cur < 3) { e.stopPropagation(); e.preventDefault(); go(1); } }, true);
    /* swipe the playground left or right */
    let sx = null; play.addEventListener('pointerdown', e => { sx = e.clientX; });
    play.addEventListener('pointerup', e => { if (sx == null) return; const dx = e.clientX - sx; sx = null; if (Math.abs(dx) > 50 && cur !== 0) go(dx < 0 ? 1 : -1); else if (Math.abs(dx) > 50) go(dx < 0 ? 1 : 0); });
    pick(0); api.onLeave(() => stop.forEach(clearInterval));
  } },

{ id: 'hard', ch: 2, mood: 'bad', now: '18-hard', kind: 'Scene', why: 'why', name: 'It is not willpower',
  notes: ['Deeper pass (version 116): the four lines took about ten seconds, and the button only rose after the last one. The lines now come every 1.8 s (about five and a half seconds in all) and the button is there from the start, so a fast reader is never held.', 'Behind the words, a faint endless feed scrolls up by itself: the “design” the page is talking about.', 'Told like Opal: each new line rises into the centre of the screen; the lines before it slide up and dim, so you see the new line and the old ones above it (2.6 s apart, slow enough to read each line; a tap speeds it up). “design” gets a gold underline that draws itself.', 'When the last line, “You were never weak. You were outnumbered.”, lands in gold, the feed behind slows, dims and stops, a warm light opens, and the button rises.', 'Copy: “It’s not your willpower.” / “It’s design.” / “Whole teams test every swipe to keep you lured.” (lured: the word the name Unlure answers) / “You were never weak. You were outnumbered.” Short, true, and it ends on the person, not the app.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column;position:relative;overflow:clip" id="hw">
    <div id="hfeed" aria-hidden="true"><div class="hf-col">${Array.from({ length: 16 }, (_, i) => `<div class="hf-card"><i class="hf-av"></i><i class="hf-l" style="width:${50 + (i * 17) % 40}%"></i><i class="hf-img" style="height:${70 + (i * 29) % 60}px"></i><i class="hf-l" style="width:${30 + (i * 23) % 50}%"></i></div>`).join('')}</div></div>
    <div id="hlight" aria-hidden="true"></div>
    <div id="hvp" style="flex:1;position:relative;overflow:hidden;-webkit-mask:linear-gradient(180deg,transparent,#000 22%,#000 82%,transparent);mask:linear-gradient(180deg,transparent,#000 22%,#000 82%,transparent)">
    <div class="words hwords" id="hcol" style="position:absolute;left:0;right:0;top:0;text-align:center;transition:transform 1.5s cubic-bezier(.2,.8,.2,1)"><p class="off">It’s not your willpower.</p><p class="off" style="color:var(--ink2)">It’s <span class="hdes bad">design<i></i></span>.</p><p class="off small">Whole teams test every swipe to keep you <span class="bad">lured</span>.</p><p class="off small gold">You were never weak. You were outnumbered.</p></div></div>
    <div id="hf" style="opacity:1;margin-top:-6px;transition:opacity .6s,transform .6s cubic-bezier(.2,.8,.2,1);position:relative">${F({ label: 'Next' })}</div>
    <style>
      #hfeed{position:absolute;inset:-60px -24px -40px;overflow:hidden;pointer-events:none;-webkit-mask:linear-gradient(180deg,transparent,#000 18%,#000 70%,transparent);mask:linear-gradient(180deg,transparent,#000 18%,#000 70%,transparent);opacity:.4;transition:opacity 1.6s,filter 1.6s}
      .hf-col{display:flex;flex-direction:column;gap:12px;padding:0 40px;animation:hfScroll 14s linear infinite}
      .hf-card{border-radius:16px;background:#1b1b1e;padding:12px;display:grid;grid-template-columns:22px 1fr;gap:8px;align-items:center}
      .hf-av{width:22px;height:22px;border-radius:50%;background:#2c2c30}.hf-l{height:7px;border-radius:4px;background:#2c2c30;grid-column:2}
      .hf-img{grid-column:1/3;border-radius:10px;background:linear-gradient(135deg,#26262a,#1d1d20)}
      @keyframes hfScroll{to{transform:translateY(-50%)}}
      #hw.done #hfeed{opacity:.07;filter:blur(3px)}#hw.done .hf-col{animation-play-state:paused}
      #hlight{position:absolute;left:50%;top:46%;width:420px;height:420px;margin:-210px 0 0 -210px;border-radius:50%;background:radial-gradient(closest-side,rgba(231,198,132,.22),transparent);opacity:0;transform:scale(.6);transition:opacity 1.4s,transform 1.8s cubic-bezier(.2,.8,.2,1);pointer-events:none}
      #hw.done #hlight{opacity:1;transform:scale(1)}
      .hwords{position:relative}
      .hwords p{transition:none}
      .hwords p{margin-top:26px!important;transition:opacity 1.4s,filter 1.4s}
      .hwords p.off{opacity:0;transform:translateY(40px);filter:blur(8px)}
      .hwords p.in{animation:hDrop 1.5s cubic-bezier(.2,.9,.3,1.1) both}
      .hwords p.old{opacity:.3;filter:blur(.4px)}
      @keyframes hDrop{0%{opacity:0;transform:translateY(40px) scale(.96);filter:blur(8px)}100%{opacity:1;transform:none;filter:none}}
      .hdes{position:relative;color:var(--gold2)}.hdes i{position:absolute;left:0;bottom:-2px;height:2px;width:100%;background:var(--gold);border-radius:2px;transform:scaleX(0);transform-origin:left;transition:transform .7s .5s cubic-bezier(.2,.8,.2,1)}
      .hwords p.in .hdes i{transform:scaleX(1)}
      .hwords p.gold.in{animation:hDrop .9s cubic-bezier(.3,1.4,.4,1) both,hGlow 3s ease-in-out 1s infinite}
      @keyframes hGlow{50%{text-shadow:0 0 18px rgba(231,198,132,.55)}}
      @media (prefers-reduced-motion:reduce){.hf-col,.hwords p.in{animation:none!important}}
    </style></div>`,
  mount(el, api) {
    const ps = $$('.words p', el), col = $('#hcol', el), vp = $('#hvp', el); let k = 0;
    const centre = p => { col.style.transform = `translateY(${vp.clientHeight / 2 - (p.offsetTop + p.offsetHeight / 2)}px)`; };
    col.style.transition = 'none'; centre(ps[0]); void col.offsetWidth; col.style.transition = '';
    const step = () => { if (k < ps.length) { ps.slice(0, k).forEach(x => { x.classList.remove('in'); x.classList.add('old'); }); const p = ps[k++]; p.classList.remove('off'); p.classList.add('in'); centre(p); api.haptic(k === ps.length ? 'firm' : 'tick');
      if (k === ps.length) { $('#hw', el).classList.add('done'); api.after(() => { const f = $('#hf', el); f.style.opacity = 1; f.style.transform = 'none'; }, 1200); } } };
    api.after(step, 400); api.every(step, 1800); $('#hw', el).addEventListener('click', e => { if (!e.target.closest('.cta')) step(); });
  } },

{ id: 'unlure', ch: 2, mood: 'bad', now: null, kind: 'Scene', bare: false, why: 'def', name: 'What the name means',
  notes: ['Deeper pass (version 116): the button used to appear only after about five seconds of animation. It is there from the first moment, and the hook falls after a second and a half instead of three.', 'Why it exists: the name should mean something the moment it is learned. Right after “to keep you lured”, the page explains it in two beats, with no extra reading.', 'Beat 1 (red mood): the word “lure” with a gold fishing hook swinging under it: “A lure is bait with a hook. Feeds are built as lures.”', 'Beat 2: “Un” slides in before it in gold, the hook unhooks and drops away, the screen warms from red to gold: “Unlure takes the hook out.” Then a one-line promise of what the app does. Tap to go faster.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column;align-items:center;text-align:center" id="unw">
    <div class="sp"></div>
    <div style="position:relative;height:250px;width:100%">
      <div id="unword" style="position:absolute;left:0;right:0;top:40px;font:300 72px/1 var(--serif);letter-spacing:-.02em;display:flex;justify-content:center;align-items:baseline">
        <span id="unpre" style="color:var(--gold2);display:inline-block;max-width:0;overflow:hidden;opacity:0;transition:max-width .9s cubic-bezier(.2,.8,.2,1),opacity .6s">Un</span><span id="unlure" style="color:#ff7a6e;transition:color .9s">lure</span></div>
      <svg id="unhook" viewBox="0 0 60 130" width="64" height="138" style="position:absolute;left:50%;top:104px;margin-left:4px;transform-origin:30px 0;animation:unSwing 2.6s ease-in-out infinite;overflow:visible">
        <defs><linearGradient id="hkg" x1="0" x2="1"><stop offset="0" stop-color="#b8893a"/><stop offset=".5" stop-color="#f6dfa6"/><stop offset="1" stop-color="#a97c34"/></linearGradient></defs>
        <line x1="30" y1="-30" x2="30" y2="10" stroke="rgba(243,234,216,.5)" stroke-width="1.2"/>
        <circle cx="30" cy="14" r="5" fill="none" stroke="url(#hkg)" stroke-width="3"/>
        <path d="M30 19 V88 C30 112 4 112 4 90 V80" fill="none" stroke="url(#hkg)" stroke-width="5" stroke-linecap="round"/>
        <path d="M4 78 L-4 92 L8 88 Z" fill="#e7c684"/>
      </svg>
    </div>
    <p id="un1" style="font:400 21px/1.35 var(--serif);max-width:300px;min-height:58px;transition:opacity .5s">A lure is bait with a hook.<br><span style="color:var(--ink2)">Feeds are built as lures.</span></p>
    <p id="un2" style="font:400 21px/1.35 var(--serif);max-width:300px;opacity:0;transition:opacity .7s;margin-top:-58px"><span style="color:var(--gold2)">Unlure takes the hook out.</span><br><span style="color:var(--ink2);font-size:16px">Adult content closed. Feeds paused. Your time back.</span></p>
    <div class="sp"></div>
    <div id="unf" style="width:100%;opacity:1;transition:opacity .6s">${F({ label: 'Show me how' })}</div>
    <style>@keyframes unSwing{0%,100%{transform:rotate(-7deg)}50%{transform:rotate(7deg)}}</style></div>`,
  mount(el, api) {
    let k = 0; const ph = $('#phone');
    const beat2 = () => { if (k) return; k = 1;
      const pre = $('#unpre', el); pre.style.maxWidth = '2.2em'; pre.style.opacity = 1; $('#unlure', el).style.color = 'var(--gold2)'; api.haptic('tick');
      const h = $('#unhook', el); h.style.animation = 'none';
      api.after(() => { h.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(-25deg) translateY(-6px)', offset: .25 }, { transform: 'translateY(260px) rotate(40deg)', opacity: 0 }], { duration: 1100, easing: 'cubic-bezier(.5,0,.8,.5)', fill: 'forwards' }); api.haptic('firm'); }, 500);
      api.after(() => { ph.dataset.mood = ''; $('#un1', el).style.opacity = 0; $('#un2', el).style.opacity = 1; }, 900);
      api.after(() => { $('#unf', el).style.opacity = 1; }, 1700);
    };
    api.after(beat2, 1500);
    $('#unw', el).addEventListener('click', e => { if (!e.target.closest('.cta')) beat2(); });
  } },

chapter(3, 'ch3', 'gold', 'What actually helps', 'The tools Unlure gives you, and what a normal day with them looks like.'),

{ id: 'glass', ch: 3, now: '19-glass', kind: 'Scene', why: 'def', name: 'Put the glass over it',
  notes: ['Every-page pass (version 113): this page was still using the old rough glass cut-out. It now uses the clear painted dome from the seed page.', 'Closer to the real thing: a real-looking phone plays a short-video feed that swipes by itself (likes, comments, captions, progress bar).', 'The glass is a big clear bell (the painted dome, blended so it reads as real glass) with a light glint that sweeps across it. Drag it down: it grows as it comes closer and settles over the whole phone with a small squash-and-bounce, a warm pool of light at its rim. It stays there. Under it the feed freezes and frosts, and then the real Unlure screen slides up: “Shorts are closed.” on Android, the Screen Time shield on iPhone.', 'One hint only: “Pull down”. A tap works too.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px;min-height:70px" id="gt">Put the glass <em>over it</em>.</h3>
    <div style="position:relative;flex:1;margin-top:4px" id="ga">
      <div class="mini dev-${PLAT}" id="gphone" style="position:absolute;left:50%;bottom:30px;margin:0 0 0 -56px;width:112px;height:248px">
        <div class="clip" style="position:absolute;inset:0;border-radius:inherit;overflow:hidden;z-index:1;container-type:inline-size;background:#000">
          <div id="gstrip" style="position:absolute;inset:0;transition:transform .55s cubic-bezier(.3,.7,.2,1)">${FEED.map((c, i) => `
            <div style="position:absolute;left:0;right:0;top:${i * 100}%;height:100%;background:${c.bg};overflow:hidden">
              <div style="position:absolute;inset:0;background:linear-gradient(180deg,rgba(0,0,0,.25),transparent 25%,transparent 60%,rgba(0,0,0,.65))"></div>
              <div style="position:absolute;inset:-20%;background:radial-gradient(40% 30% at 50% 45%,rgba(255,255,255,.18),transparent);animation:vidglow 3s ease-in-out infinite alternate"></div>
              <div style="position:absolute;right:4cqw;bottom:22cqw;display:flex;flex-direction:column;gap:5cqw;align-items:center">${[['M12 21s-8-5.3-8-11a4.6 4.6 0 0 1 8-3 4.6 4.6 0 0 1 8 3c0 5.7-8 11-8 11z', c.likes], ['M4 4h16v12H9l-5 4z', c.com], ['M4 12l16-8-6 16-3-6z', 'Share']].map(([d, n]) => `<span style="display:flex;flex-direction:column;align-items:center;gap:1cqw"><svg viewBox="0 0 24 24" style="width:9cqw;height:9cqw;fill:#fff;filter:drop-shadow(0 1px 2px rgba(0,0,0,.5))"><path d="${d}"/></svg><b style="font:600 4cqw var(--sans);color:#fff">${n}</b></span>`).join('')}</div>
              <div style="position:absolute;left:5cqw;right:20cqw;bottom:9cqw;color:#fff"><b style="font:700 5cqw var(--sans)">${c.user}</b><p style="font:400 4.4cqw/1.3 var(--sans);margin-top:1cqw;opacity:.92">${c.cap}</p></div>
              <i style="position:absolute;left:0;bottom:0;height:.8cqw;background:#fff;opacity:.85;animation:vidbar 1.7s linear infinite"></i>
            </div>`).join('')}</div>
          <div style="position:absolute;top:11cqw;left:0;right:0;display:flex;justify-content:center;gap:6cqw;font:600 5cqw var(--sans);color:rgba(255,255,255,.65)"><span>Following</span><span style="color:#fff;border-bottom:.6cqw solid #fff;padding-bottom:1cqw">For You</span></div>
          <div id="gsheen" style="position:absolute;inset:0;opacity:0;pointer-events:none;background:linear-gradient(115deg,transparent 30%,rgba(255,246,220,.35) 45%,transparent 60%),rgba(20,16,8,.25);box-shadow:inset 0 0 0 1.5cqw rgba(231,198,132,.55);transition:opacity .5s"></div>
          <div id="greal" style="position:absolute;inset:0;transform:translateY(102%);transition:transform .7s cubic-bezier(.2,.8,.2,1)">${PLAT === 'and' ? '<img src="real/and-feed.webp" alt="" style="width:100%;height:100%;object-fit:cover;display:block">' : iShield(SF_PAUSE, 'Is this important?', 'TikTok', 'Close', 'Pause first')}</div>
        </div><i class="cam"></i><i class="glare"></i></div>
      <div id="gbase" style="position:absolute;left:50%;width:250px;height:40px;margin-left:-125px;border-radius:50%;background:radial-gradient(closest-side,rgba(255,226,160,.55),rgba(231,198,132,.15) 60%,transparent);opacity:0;transform:scale(.4);transition:opacity .6s,transform .9s cubic-bezier(.2,.8,.2,1);z-index:5;pointer-events:none"></div>
      <div id="domew" style="position:absolute;left:50%;top:-40px;width:512px;height:512px;margin-left:-256px;transform-origin:50% 9.8%;transform:scale(.42);z-index:6;pointer-events:none">
        <img id="dome" src="art/jar/dome2.webp" alt="Glass dome" style="position:absolute;inset:0;width:100%;height:100%;transform-origin:50% 43%;transform:scale(.43,.64);pointer-events:none">
        <div id="dglint" style="position:absolute;left:30%;right:30%;top:10%;bottom:30%;border-radius:48% 48% 6% 6%/38% 38% 4% 4%;overflow:hidden;mix-blend-mode:screen;pointer-events:none"><i style="position:absolute;top:-10%;bottom:-10%;width:30%;left:-50%;background:linear-gradient(100deg,transparent,rgba(255,248,225,.45),transparent);transform:skewX(-14deg);animation:dglint 4.5s ease-in-out infinite 1s"></i></div>
        <div id="dgrab" style="position:absolute;left:34%;right:34%;top:6%;bottom:30%;border-radius:45% 45% 8% 8%;cursor:grab;touch-action:none;pointer-events:auto"></div>
      </div>
      <p id="ghint" style="position:absolute;left:0;right:0;top:176px;text-align:center;font:600 12px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--gold);animation:hint 1.6s ease-in-out infinite;z-index:7">↓ Pull down</p>
    </div>
    <style>@keyframes hint{50%{transform:translateY(8px);opacity:.5}}@keyframes vidglow{to{transform:translate(6%,-4%) scale(1.1)}}@keyframes vidbar{from{width:0}to{width:100%}}@keyframes tripIn{from{transform:scale(.92);opacity:0}}@keyframes tripOut{to{transform:scale(1.04);opacity:0}}@keyframes dglint{0%,55%{left:-50%}100%{left:130%}}@keyframes dland{0%{transform:var(--dt) scale(1,1)}35%{transform:var(--dt) translateY(5px) scale(1.025,.97)}65%{transform:var(--dt) translateY(-3px) scale(.99,1.015)}100%{transform:var(--dt) scale(1,1)}}</style>
    ${F({ label: 'That is what I want' })}</div>`,
  mount(el, api) {
    const w = $('#domew', el), grab = $('#dgrab', el), ph = $('#gphone', el), strip = $('#gstrip', el), base = $('#gbase', el); let y = 0, y0 = null, done = false, k = 0;
    api.every(() => { if (done) return; k = (k + 1) % FEED.length; strip.style.transform = `translateY(${-k * 100}%)`; }, 1700);
    /* the glass rim sits at 71% of the picture's height: land it just below the phone */
    const S0 = .42, S1 = 1, rim = .709 * 512;
    const endY = () => ph.offsetTop + ph.offsetHeight + 12 - (-40 + 512 * .098 + (rim - 512 * .098) * S1);
    base.style.top = (ph.offsetTop + ph.offsetHeight - 14) + 'px';
    const put = pr => { w.style.transform = `translateY(${endY() * pr}px) scale(${S0 + (S1 - S0) * pr})`; };
    put(0);
    const land = () => {
      done = true; $('#ghint', el)?.remove(); api.haptic('firm'); grab.style.pointerEvents = 'none'; grab.style.cursor = 'default';
      w.style.transition = 'transform .7s cubic-bezier(.3,1.25,.5,1)'; put(1);
      api.after(() => { w.style.transition = 'none'; w.style.setProperty('--dt', `translateY(${endY()}px)`); w.style.transform = `translateY(${endY()}px) scale(${S1})`; w.style.animation = 'dland .6s ease-out'; base.style.opacity = 1; base.style.transform = 'scale(1)'; }, 700);
      api.after(() => { $('#gsheen', el).style.opacity = 1; strip.style.filter = 'saturate(.3) brightness(.6) blur(1px)'; $$('#gstrip [style*="vidbar"]', el).forEach(x => x.style.animationPlayState = 'paused'); }, 800);
      api.after(() => { $('#greal', el).style.transform = 'none'; $('#gt', el).innerHTML = 'The feed stops. <em>You are still here.</em>'; api.haptic('tick'); }, 1600);
    };
    grab.addEventListener('pointerdown', e => { if (done) return; y0 = e.clientY - y * api.scale; grab.setPointerCapture(e.pointerId); w.style.transition = 'none'; grab.style.cursor = 'grabbing'; });
    grab.addEventListener('pointermove', e => { if (y0 == null) return; y = Math.max(0, Math.min(endY(), (e.clientY - y0) / api.scale)); put(y / endY()); });
    grab.addEventListener('pointerup', () => { if (y0 == null) return; y0 = null; grab.style.cursor = 'grab'; if (y > endY() * .45 || y < 4) land(); else { w.style.transition = 'transform .45s cubic-bezier(.3,1.3,.5,1)'; put(0); y = 0; } });
  } },

{ id: 'helps', ch: 3, now: '20-helps', kind: 'Scene', why: 'def', name: 'How Unlure helps',
  notes: ['The tools are one lit list, one object each, two lines each.', 'The glass gets its own card at the end: cracked jar, arrow, gold-sealed jar, the painted set side by side.', 'Its job differs from “Solve” (later): this names the tools, Solve pairs each trick with its answer.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">How Unlure <em>helps</em>.</h3>
    <div class="lit" style="margin-top:16px">${[['adult', 'Closes adult content', 'Everywhere, before it loads.'], ['phone', 'Closes the feeds', 'Messages still work.'], ['pause', 'A pause before opening', 'The urge often passes.'], ['moon', 'Quiet hours', 'Your apps sleep too.']]
      .map(([o, b, s], i) => `<div class="hrow" style="display:flex;gap:15px;align-items:center;padding:15px 16px;${i ? 'border-top:1px solid var(--edge)' : ''};opacity:0;transform:translateY(10px);transition:opacity .5s cubic-bezier(.2,.8,.2,1),transform .5s cubic-bezier(.2,.8,.2,1)">${O(o, 48)}<div><b style="font:400 19px var(--serif)">${b}</b><p class="fine" style="font-size:13px;margin-top:2px">${s}</p></div></div>`).join('')}</div>
    <div class="lit" style="margin-top:10px;padding:12px 15px;display:flex;align-items:center;gap:6px">
      ${J('cracked', 74)}<span style="color:var(--gold)">→</span>${J('gold', 74)}
      <p style="font-size:12.5px;color:var(--ink2);line-height:1.4;margin-left:4px"><b style="color:var(--ink);font:500 14.5px var(--sans);display:block">The glass</b>Cracks if tried. A breath seals it.</p></div>
    <div class="sp"></div>${F({ label: 'Show me the tools' })}</div>`,
  mount(el, api) { $$('.hrow', el).forEach((r, i) => api.after(() => { r.style.opacity = 1; r.style.transform = 'none'; api.haptic('tick'); }, 200 + i * 260)); } },

{ id: 'wave', ch: 3, now: '21-wave', kind: 'Scene', why: 'def', name: 'An urge is a wave',
  notes: ['Owner comment (2 Dec, late): this page is not fast, and the person has to work to understand it. It asked for an eight-second hold before anything made sense, started again from zero if the finger lifted, and had three columns of small text plus two changing lines to read.', 'Now it explains itself in about four seconds with nothing to do: the wave plays on arrival, a dot rides up and over, and one large line changes with it: “It rises.” “It peaks.” “It passes.” Three single words under the curve light up in turn. Then one sentence stays: “Wait, and it passes.”', 'The button works from the first moment, so nobody is held on the page. Tapping the picture plays it again, with the phone vibrating along the wave for those who want to feel it.', 'Words on the page went from about 58 to about 20.', 'The idea is urge surfing, from Marlatt’s work on relapse prevention; the source stays as one small line.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">An urge is a <em>wave</em>.</h3>
    <button id="wcard" class="lit" aria-label="Play the wave again" style="display:block;width:100%;margin-top:18px;padding:22px 16px 14px;text-align:left">
      <svg viewBox="0 0 300 150" width="100%" style="display:block;overflow:visible"><defs><linearGradient id="wg" x1="0" x2="1"><stop offset="0" stop-color="#e7c684"/><stop offset="1" stop-color="#efd6a0"/></linearGradient><clipPath id="wc"><rect id="wcr" x="0" y="0" width="0" height="150"/></clipPath></defs>
        <path id="wp" d="M0 135 C 60 135, 100 15, 150 15 S 240 135, 300 135" fill="none" stroke="rgba(255,255,255,.14)" stroke-width="2.5"/>
        <path d="M0 135 C 60 135, 100 15, 150 15 S 240 135, 300 135 L300 150 L0 150Z" fill="rgba(231,198,132,.13)" clip-path="url(#wc)"/>
        <path d="M0 135 C 60 135, 100 15, 150 15 S 240 135, 300 135" fill="none" stroke="url(#wg)" stroke-width="3" clip-path="url(#wc)"/>
        <circle id="wr1" r="10" fill="none" stroke="#e7c684" stroke-width="1.5" opacity="0"/>
        <circle id="wd" r="8" cx="0" cy="135" fill="#fff4d8" style="filter:drop-shadow(0 0 8px #e7c684)"/></svg>
      <div style="display:grid;grid-template-columns:repeat(3,1fr);margin-top:10px">${['Rises', 'Peaks', 'Passes'].map((t, i) => `<b class="wph" style="text-align:${['left', 'center', 'right'][i]};font:600 12px var(--sans);letter-spacing:.1em;text-transform:uppercase;color:var(--ink3);transition:color .3s">${t}</b>`).join('')}</div>
    </button>
    <p id="wl" style="font:400 30px/1.2 var(--serif);text-align:center;margin-top:26px;min-height:38px"></p>
    <p id="ws" class="s c" style="margin-top:8px;min-height:24px;opacity:0;transition:opacity .6s">You don’t have to obey it.</p>
    <div class="sp"></div><p class="fine" style="text-align:center;margin-bottom:10px" id="wfine">Urge surfing (Marlatt). Most urges pass within minutes.</p>${F({ label: 'Next' })}</div>`,
  mount(el, api) {
    const p = $('#wp', el), L = p.getTotalLength(), dot = $('#wd', el), cr = $('#wcr', el), wl = $('#wl', el), ws = $('#ws', el), r1 = $('#wr1', el), ph = $$('.wph', el);
    const SAY = ['It rises.', 'It peaks.', 'It passes.']; let run = 0;
    const play = buzz => { const me = ++run, t0 = performance.now(), DUR = 4200; let phase = -1, lastBuzz = 0; ws.style.opacity = 0;
      const f = now => { if (me !== run || !dot.isConnected) return; const t = Math.min(1, (now - t0) / DUR), pt = p.getPointAtLength(L * t), lv = Math.max(0, (135 - pt.y) / 120);
        dot.setAttribute('cx', pt.x); dot.setAttribute('cy', pt.y); cr.setAttribute('width', 300 * t); dot.setAttribute('r', 8 + 3 * lv);
        const n = t < .36 ? 0 : t < .64 ? 1 : 2; if (n !== phase) { phase = n; ph.forEach((x, i) => { x.style.color = i === n ? 'var(--gold2)' : i < n ? 'var(--ink2)' : 'var(--ink3)'; }); wl.textContent = SAY[n]; wl.style.color = n === 1 ? 'var(--gold2)' : ''; wl.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 350, easing: 'cubic-bezier(.2,.8,.2,1)' }); api.haptic(n === 1 ? 'firm' : 'tick'); }
        /* played again by a tap, the phone hums along the wave */
        if (buzz && now - lastBuzz > 420 - 300 * lv) { lastBuzz = now; try { navigator.vibrate && navigator.vibrate(Math.round(6 + 30 * lv)); } catch (e) {} r1.setAttribute('cx', pt.x); r1.setAttribute('cy', pt.y); r1.animate([{ r: 10, opacity: .8 }, { r: 10 + 22 * lv, opacity: 0 }], { duration: 450 }); }
        if (t < 1) api.raf(f); else { wl.innerHTML = 'Wait, and it <span style="color:var(--gold2)">passes</span>.'; wl.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 400 }); ws.style.opacity = 1; $('#wfine', el).textContent = 'Tap the wave to feel it again · Urge surfing (Marlatt)'; } };
      api.raf(f); };
    api.after(() => play(false), 350);
    $('#wcard', el).addEventListener('click', () => play(true));
  } },

{ id: 'lives', ch: 3, now: '22-lives', kind: 'Scene', why: 'def', name: 'A tree for every clean day',
  notes: ['The day in four painted trees, each one rising in turn, from seed to planted at night.', 'The three rules (a slip, a crack, a great tree) are one lit card, each with its own picture: dry tree, cracked glass, pine.', 'Kind wording kept: “Only that one.”', 'From Tim Gabe’s videos: a little flexibility keeps people going where a rigid rule makes them quit (streak freezes, pause and preserve). A rest day is a new rule: it needs the tree engine changed before it can be built.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">A tree for every <em>clean day</em>.</h3>
    <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:4px;margin-top:18px;text-align:center;align-items:end">
      ${[['sapling', 'Morning seed', 44], ['olive', '1 pm young tree', 58], ['oak', '6 pm full tree', 74], ['oak', 'Tonight planted', 74]].map(([n, l, w], i) => `<div class="grw" style="opacity:0;transform:translateY(10px);transition:opacity .6s ${i * .25}s,transform .6s ${i * .25}s">${T(n, w).replace('display:block', `display:block;margin:0 auto;${i === 3 ? 'filter:drop-shadow(0 0 14px rgba(231,198,132,.7))' : ''}`)}<p style="font-size:11px;color:${i === 3 ? 'var(--gold2)' : 'var(--ink3)'};margin-top:6px;line-height:1.2">${l}</p></div>`).join('')}</div>
    <div style="height:1.5px;background:linear-gradient(90deg,transparent,rgba(231,198,132,.5),transparent);margin:6px 0 0"></div>
    <div class="lit" style="margin-top:18px">${[[T('dry', 40), 'A slip dries that day’s tree', 'Only that one.'], [J('cracked', 40), 'A closed page cracks the glass', 'A breath seals it.'], [T('sapling', 40), 'A rest day keeps your row', 'Two a month.'], [T('pine', 40), 'Your forest only grows', '30 days grow a great tree.']]
      .map(([img, b, s], i) => `<div style="display:flex;gap:13px;align-items:center;padding:13px 15px;${i ? 'border-top:1px solid var(--edge)' : ''}"><div style="width:40px;flex:none">${img}</div><div><b style="font:500 15px var(--sans)">${b}</b><p class="fine" style="font-size:12.5px">${s}</p></div></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'I want that' })}</div>`,
  mount(el, api) { api.after(() => $$('.grw', el).forEach(g => { g.style.opacity = 1; g.style.transform = 'none'; }), 120); } },

{ id: 'expect', ch: 3, now: '23-expect', kind: 'Scene', why: 'def', name: 'The first weeks, honestly',
  notes: ['From the CleanPath recording (re-watched 3 Dec): its plan page puts one real date in a pill (“you will quit by 17 Feb 2027”). Our day 30 now carries its real date here too, as the earliest the great tree can stand.', 'Every-page pass (version 113): the right half of the page was empty. Each step now has its tree beside it (a dry one in week 1, then olive, oak, and the great tree on day 30), and the four steps rise in one after another.', 'A gold timeline, week by week, in serif. Plain, honest, no promises.', '“Yours may differ” stays right under the title.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">The first weeks, <em>honestly</em>.</h3>
    <div class="timeline" style="margin-top:18px">${[['Week 1', 'Your first trees', 'Often a dry one. That’s fine.'], ['Weeks 2–3', 'Evenings feel longer', 'That’s time coming back.'], ['Week 4', 'It starts to feel normal', ''], ['Day 30 · ' + dShort(greatDay()), 'Your first great tree', '']]
      .map(([w, b, p], i) => `<div class="it ${i ? '' : 'on'} xw" style="display:flex;align-items:center;gap:10px;opacity:0;transform:translateY(10px);transition:opacity .6s ${i * .18}s,transform .6s ${i * .18}s"><div style="flex:1;min-width:0"><small>${w}</small><b>${b}</b><p>${p}</p></div><div style="flex:none;width:76px;display:grid;place-items:center">${i === 3 ? '<img src="art/tree-great.webp" width="76" height="72" alt="" style="filter:drop-shadow(0 0 12px rgba(231,198,132,.45))">' : T(['dry', 'olive', 'oak'][i], [44, 54, 62][i])}</div></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'I am ready for that' })}</div>`,
  mount(el, api) { api.after(() => $$('.xw', el).forEach(x => { x.style.opacity = 1; x.style.transform = 'none'; }), 120); } },

{ id: 'solve', ch: 3, now: '24-solve', kind: 'Scene', why: 'def', name: 'Every hook, cut',
  notes: ['Every-page pass (version 115): when each hook fell away it left an empty gap at the start of the row. The brass object of the answer now lands in its place (the phone, the pause, the moon, the hourglass, the closed eye), so the page ends as five answers you can see, not a list of words.', 'Ties the fix to the name: each problem from the last chapter is a red hook. One after another the line is cut, the hook drops away, the problem greys and strikes through, and the answer appears in gold. Two to four words each.', 'Title: “Every hook, cut.”'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Every <em>hook</em>, cut.</h3>
    <div class="lit" style="margin-top:18px">${[['Endless feeds', 'Feed closed. App stays.', 'phone'], ['Opening on autopilot', 'A breath first.', 'pause'], ['Late-night scrolling', 'Quiet hours.', 'moon'], ['Minutes become hours', 'Daily limits.', 'hourglass'], ['Adult content, one tap away', 'Closed everywhere.', 'adult']]
      .map(([q, ans, ob], i) => `<div class="sv" style="display:flex;align-items:center;gap:12px;padding:12px 14px;${i ? 'border-top:1px solid var(--edge)' : ''}"><span style="position:relative;width:44px;height:44px;flex:none;display:grid;place-items:center"><span class="hk" style="display:grid;place-items:center;width:22px;height:40px;position:relative">${HOOK(16)}</span><span class="ob" style="position:absolute;inset:0;display:grid;place-items:center;opacity:0;transform:scale(.6);transition:opacity .45s .3s,transform .5s .3s cubic-bezier(.3,1.6,.5,1)">${O(ob, 44)}</span></span><span style="flex:1;min-width:0"><span class="q" style="display:block;font-size:14px;color:#ff9a90;text-decoration:line-through;text-decoration-color:transparent;transition:all .4s">${q}</span><b class="a" style="display:block;font:400 18px var(--serif);color:var(--gold2);opacity:0;transform:translateX(-6px);transition:opacity .5s .25s,transform .5s .25s">${ans}</b></span></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Let’s cut them' })}</div>`,
  mount(el, api) {
    $$('.sv', el).forEach((s, i) => api.after(() => {
      const hk = $('.hk', s); hk.animate([{ transform: 'none' }, { transform: 'rotate(-20deg)', offset: .2 }, { transform: 'translateY(40px) rotate(30deg)', opacity: 0 }], { duration: 650, easing: 'cubic-bezier(.5,0,.8,.5)', fill: 'forwards' });
      const q = $('.q', s); q.style.color = 'var(--ink3)'; q.style.textDecorationColor = 'var(--ink3)';
      const a = $('.a', s); a.style.opacity = 1; a.style.transform = 'none'; const ob = $('.ob', s); ob.style.opacity = 1; ob.style.transform = 'none'; api.haptic('tick');
    }, 500 + i * 650));
  } },

{ id: 'day', ch: 3, now: '25-day', kind: 'Scene', why: 'def', name: 'Your day with Unlure',
  notes: ['A real day as four moments on a gold line, each with its own time from the person’s answers (wake, their hard hour, evening, quiet hours) and one short line. The moments light up one by one down the line; the current one glows.', 'Brass objects: sprout, pause, lifebuoy, moon.'],
  html: () => {
    const M = [['sprout', fmt(S.wake || 420), 'Today’s seed', 'Stay clean, it becomes a tree.'], ['pause', 'Any time', 'An urge? Take the breath', 'Breathe, then choose.'], ['lifebuoy', 'Hard moment', 'Press Help now', 'One tap, always on Today.'], ['moon', fmt(S.quiet[0]), 'Feeds go quiet', 'Your apps sleep too.']];
    return `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Your day with <em>Unlure</em>.</h3>
    <div style="position:relative;margin-top:20px;padding-left:6px" id="dl">
      <i style="position:absolute;left:30px;top:30px;bottom:30px;width:2px;background:rgba(231,198,132,.15);border-radius:1px"></i>
      <i id="dline" style="position:absolute;left:30px;top:30px;width:2px;height:0;background:linear-gradient(var(--gold),var(--gold2));border-radius:1px;box-shadow:0 0 8px rgba(231,198,132,.6);transition:height 2.4s cubic-bezier(.4,0,.2,1)"></i>
      ${M.map(([o, t, d, h], i) => `<div class="dm" style="position:relative;display:flex;gap:16px;align-items:center;padding:12px 0;opacity:.25;transform:translateX(-6px);transition:opacity .5s,transform .5s">
        <span style="width:52px;height:52px;flex:none;border-radius:50%;display:grid;place-items:center;background:#141416;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.35);position:relative;z-index:1">${glyph(o, 36)}</span>
        <span style="flex:1;min-width:0"><small style="font:600 11px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--gold)">${t}</small><b style="display:block;font:400 20px/1.2 var(--serif);margin-top:2px">${d}</b><span style="display:block;font-size:13px;color:var(--ink2);margin-top:2px">${h}</span></span></div>`).join('')}
    </div>
    <div class="sp"></div>${F({ label: 'I can do that' })}</div>`;
  },
  mount(el, api) {
    api.after(() => { $('#dline', el).style.height = 'calc(100% - 60px)'; }, 200);
    $$('.dm', el).forEach((m, i) => api.after(() => { m.style.opacity = 1; m.style.transform = 'none'; api.haptic('tick'); }, 250 + i * 600));
  } },

{ id: 'instead', ch: 3, now: '26-instead', kind: 'Question', why: 'instead', name: 'What you would do instead',
  notes: ['From the CleanPath recording (re-watched 3 Dec): its last question carries one small line, “Last question, your score is almost ready”. Ours now says “Last question. Your plan is next.”', 'Every-page pass (version 113): the title was three lines long. It is now “What will you do instead?”.', 'Critical pass (version 94): this is a question about the person, but it sat in part 4 between explanations. It is now the last question of part 1, numbered with the others, with a Skip.', 'The question asks the real thing, at the real moment: “When you put the phone down, what will you do instead?” The answer goes on the pause screen; the days-back lines below still show what it adds up to.', 'Each choice has a simple icon and shows what the days back become, in one short line (“about 30 books”).', '“＋ My own” lets the person write their own thing and pick an icon for it from a row of brass objects (never emoji); it becomes a gold chip with that icon and goes on their pause screen word for word.', 'Below, the real pause screen card updates live: “Instead: read 10 pages”.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">What will you do <em>instead</em>?</h3>
    <p class="s" style="margin-top:6px">We’ll show it when you pause.</p>
    <div class="chips" id="ic" style="gap:8px;margin-top:16px">${[...new Set([...INSTEAD.map(x => x[0]), ...S.instead])].map(f => {
      const it = INSTEAD.find(x => x[0] === f);
      return `<button class="chip ${S.instead.has(f) ? 'sel' : ''}" data-in="${f.replace(/"/g, '&quot;')}" style="display:flex;align-items:center;gap:7px;font-size:15px;padding:9px 14px 9px 9px">${it ? glyph(it[1], 24) : glyph((S.ownIcon || {})[f] || 'pencil', 24)}${f.replace(/</g, '&lt;')}</button>`; }).join('')}
      <button class="chip" id="iown" style="font-size:15px;padding:9px 14px;background:none;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.45);color:var(--gold2)">＋ My own</button></div>
    <form id="iform" hidden style="margin-top:12px">
      <p class="fine" style="margin:0 2px 8px">Pick an icon</p>
      <div id="iicons" style="display:flex;gap:8px;overflow-x:auto;scrollbar-width:none;padding:2px 2px 10px;margin:0 -2px">${OWNICONS.map((o, i) => `<button type="button" data-oi="${o}" aria-label="${o}" style="flex:none;width:52px;height:52px;border-radius:16px;display:grid;place-items:center;background:${i ? 'rgba(255,255,255,.04)' : 'rgba(231,198,132,.16)'};box-shadow:inset 0 0 0 1.5px ${i ? 'rgba(255,255,255,.08)' : 'var(--gold)'};transition:all .2s">${glyph(o, 36)}</button>`).join('')}</div>
      <label class="field lit" style="margin-top:0;display:flex;align-items:center;gap:10px;padding:10px 10px 10px 18px"><input id="iin" maxlength="40" placeholder="Like “learn guitar”" autocomplete="off" style="font-size:19px;margin:0;flex:1;min-width:0"><button class="chip sel" style="flex:none;padding:9px 14px;font-size:14px">Add</button></label></form>
    <div id="iwins" style="margin-top:14px;display:flex;flex-direction:column;gap:4px"></div>
    <div class="sp"></div>
    <div style="border-radius:20px;padding:12px 14px;background:linear-gradient(180deg,#1d1a14,#141210);box-shadow:inset 0 0 0 1px rgba(231,198,132,.25);display:flex;gap:12px;align-items:center">
      ${glyph('pause', 36)}<div style="min-width:0"><p class="fine" style="letter-spacing:.12em;text-transform:uppercase;color:var(--gold)">Your pause screen</p><p id="ip" style="font:400 17px var(--serif);margin-top:2px"></p></div></div>
    ${F({ label: 'Next', quiet: 'Skip', fine: '<p class="fine" style="text-align:center;letter-spacing:.1em;text-transform:uppercase;font-size:11px">Last question. Your plan is next.</p>' })}</div>`,
  mount(el, api) {
    const form = $('#iform', el), input = $('#iin', el); let icon = OWNICONS[0];
    $('#iicons', el).addEventListener('click', e => { const b = e.target.closest('[data-oi]'); if (!b) return; icon = b.dataset.oi;
      $$('[data-oi]', el).forEach(x => { const on = x === b; x.style.background = on ? 'rgba(231,198,132,.16)' : 'rgba(255,255,255,.04)'; x.style.boxShadow = `inset 0 0 0 1.5px ${on ? 'var(--gold)' : 'rgba(255,255,255,.08)'}`; });
      b.animate([{ transform: 'scale(.9)' }, { transform: 'scale(1.08)' }, { transform: 'none' }], { duration: 300 }); api.haptic('tick'); });
    const up = () => {
      const picks = [...S.instead];
      $('#ip', el).textContent = picks.length ? 'Instead: ' + picks.slice(0, 2).map(x => (INSTEAD.find(y => y[0] === x) || [0, 0, x.toLowerCase()])[2]).join(' · ') : 'Pick one to see it here';
      api.cta(picks.length ? 'Next' : 'Pick at least one', !!picks.length);
      $('#iwins', el).innerHTML = picks.slice(0, 3).map(x => { const it = INSTEAD.find(y => y[0] === x); return it ? `<p style="font:400 15px/1.3 var(--serif);display:flex;gap:8px"><span style="color:var(--gold)">✦</span>${it[3]}</p>` : ''; }).join('');
    };
    up();
    el.addEventListener('click', e => {
      if (e.target.closest('#iown')) { form.hidden = false; input.focus({ preventScroll: true }); phone.scrollTop = 0; return; }
      const b = e.target.closest('[data-in]'); if (!b) return; const f = b.dataset.in; S.instead.has(f) ? S.instead.delete(f) : S.instead.add(f); b.classList.toggle('sel'); api.haptic('tick'); up();
    });
    form.addEventListener('submit', e => {
      e.preventDefault(); const v = input.value.trim(); if (!v) return;
      const word = v.charAt(0).toUpperCase() + v.slice(1); S.instead.add(word); S.ownIcon = S.ownIcon || {}; S.ownIcon[word] = icon;
      const chip = document.createElement('button'); chip.className = 'chip sel'; chip.dataset.in = word;
      chip.style.cssText = 'display:flex;align-items:center;gap:7px;font-size:15px;padding:9px 14px 9px 9px;animation:pop .35s';
      chip.innerHTML = glyph(icon, 24); chip.append(word);
      $('#iown', el).before(chip); input.value = ''; form.hidden = true; input.blur(); phone.scrollTop = 0; api.haptic('tick'); react('Love that.'); up();
    });
  } },

chapter(4, 'ch4', 'tree', 'Now, build your plan', 'About two minutes.'),

{ id: 'sees', ch: 5, now: null, kind: 'Scene', why: 'def', name: 'You are safe here',
  notes: ['Owner comment (2 Dec): research how other apps make people trust them, and find the best way. This page was a list of promises. It is now a demonstration.', 'What the research says: people trust an app more when it is clear, before anything is asked, what will happen (University of Toronto); how a permission is framed changes how trustworthy the app seems, and that changes whether people say yes (a study of 848 people); people prefer to make privacy choices up front, during setup (Carnegie Mellon); and a permission that looks unnecessary breaks trust (CHI 2023). The apps people trust most in this field, Signal and DuckDuckGo, win it by letting anyone check their claims, not by saying “trust us”.', 'So the page shows instead of tells. A small screen plays what Unlure meets: a website, an app, a chat. Everything on it is covered, and only the one thing Unlure reads lights up in gold: the address, the app’s name, or, for a chat, nothing at all unless the person turns on the optional words check. That exception is said on the page, because the words check does read text on screen and hiding it would be the kind of half-truth this page exists to avoid. The person taps between the three and sees the limit with their own eyes.', 'Under it, three short facts the person can check for themselves later: no sign-in screen ever appears, nothing is on until they switch it on, and deleting the app removes everything.', 'Every line must be checked against the real apps before it ships. If one is not true on a platform, the line goes. It never says “nothing leaves this phone”.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">First: see what Unlure <em>can see</em>.</h3>
    <div class="seg" style="margin-top:16px" id="vseg">${['A website', 'An app', 'Your chats'].map((x, i) => `<button data-v="${i}" class="${i ? '' : 'on'}">${x}</button>`).join('')}</div>
    <div id="vbox" style="position:relative;margin-top:12px;height:262px;border-radius:22px;background:#111113;box-shadow:inset 0 0 0 1px var(--edge);overflow:hidden">
      <div id="vscr" style="position:absolute;inset:0;padding:14px"></div>
      <i id="vscan" style="position:absolute;left:0;right:0;top:0;height:46px;background:linear-gradient(180deg,transparent,rgba(231,198,132,.16),transparent);transform:translateY(-60px);pointer-events:none"></i>
    </div>
    <p id="vcap" style="font:400 18px/1.3 var(--serif);text-align:center;margin-top:12px;min-height:47px"></p>
    <div style="display:flex;justify-content:space-between;gap:8px;margin-top:8px">${[['lock', 'No account, ever'], ['shield', 'Off until you switch it on'], ['door', 'Delete it, all gone']].map(([o, t]) => `<div style="flex:1;text-align:center;font-size:12px;line-height:1.3;color:var(--ink2)">${O(o, 46)}<div style="margin-top:6px">${t}</div></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Good. Let’s begin' })}
    <style>
      .vb{height:9px;border-radius:5px;background:#26262a;margin-top:9px}
      .vhid{filter:blur(5px);opacity:.5}
      .vsee{transition:box-shadow .5s,color .5s,background .5s}
      .vsee.lit{box-shadow:0 0 0 1.5px rgba(231,198,132,.9),0 0 18px rgba(231,198,132,.35);color:var(--gold2)!important;background:rgba(231,198,132,.1)!important}
      .vtag{position:absolute;right:12px;font:600 11px var(--sans);letter-spacing:.1em;text-transform:uppercase;padding:4px 8px;border-radius:6px;opacity:0;transition:opacity .5s}
      .vtag.on{opacity:1}
    </style></div>`,
  mount(el, api) {
    const scr = $('#vscr', el), cap = $('#vcap', el), scan = $('#vscan', el);
    const lines = n => Array.from({ length: n }, (_, i) => `<div class="vb" style="width:${[92, 78, 96, 64, 88, 70, 94, 58][i % 8]}%"></div>`).join('');
    const V = [
      [`<div class="vsee" style="display:flex;align-items:center;gap:8px;padding:9px 12px;border-radius:12px;background:#1d1d21;font-size:13.5px;color:var(--ink2)">${LOCK}<span>some-site.com</span></div>
        <div class="vhid"><div style="height:74px;border-radius:12px;background:linear-gradient(135deg,#34303a,#1e2530);margin-top:12px"></div>${lines(6)}</div>
        <span class="vtag" style="top:22px;color:var(--gold2);background:rgba(231,198,132,.14)">Read</span><span class="vtag" style="top:120px;color:var(--ink2);background:rgba(255,255,255,.08)">Never read</span>`,
        'Only the <span style="color:var(--gold2)">address</span>. Never the page.'],
      [`<div style="display:flex;align-items:center;gap:10px"><div style="width:38px;height:38px;border-radius:10px;background:#1d1d21;display:grid;place-items:center;flex:none">${APPICON.YouTube.replace('<svg ', '<svg width="24" height="24" ')}</div><div class="vsee" style="padding:7px 12px;border-radius:10px;background:#1d1d21;font-size:13.5px;color:var(--ink2)">YouTube</div></div>
        <div class="vhid"><div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:12px">${Array.from({ length: 4 }, (_, i) => `<div style="height:66px;border-radius:10px;background:linear-gradient(135deg,hsl(${i * 70} 12% 22%),#17171a)"></div>`).join('')}</div>${lines(2)}</div>
        <span class="vtag" style="top:22px;color:var(--gold2);background:rgba(231,198,132,.14)">Read</span><span class="vtag" style="top:120px;color:var(--ink2);background:rgba(255,255,255,.08)">Never read</span>`,
        'Only the <span style="color:var(--gold2)">app’s name</span>. Never what you do in it.'],
      [`<div class="vhid">${['64%', '46%', '72%', '38%', '58%'].map((w, i) => `<div style="display:flex;justify-content:${i % 2 ? 'flex-end' : 'flex-start'};margin-top:10px"><div style="width:${w};height:30px;border-radius:15px;background:${i % 2 ? '#2a3442' : '#26262a'}"></div></div>`).join('')}</div>
        <div id="vlock" style="position:absolute;inset:0;display:grid;place-items:center;opacity:0;transform:scale(.8);transition:opacity .5s,transform .5s cubic-bezier(.3,1.5,.5,1)"><div style="text-align:center">${O('lock', 84)}<p style="font:600 11px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--ink2);margin-top:6px">Closed unless you open it</p></div></div>`,
        'Closed. Only if <span style="color:var(--gold2)">you</span> turn on the words check does it look for adult words on screen.']];
    let cur = -1, seen = new Set();
    const show = i => { cur = i; scr.innerHTML = V[i][0]; cap.innerHTML = ''; $$('[data-v]', el).forEach((b, j) => b.classList.toggle('on', i === j));
      scan.animate([{ transform: 'translateY(-60px)' }, { transform: 'translateY(280px)' }], { duration: 1100, easing: 'cubic-bezier(.4,0,.6,1)' });
      api.after(() => { if (cur !== i) return; const s2 = $('.vsee', scr); if (s2) s2.classList.add('lit'); $$('.vtag', scr).forEach(t => t.classList.add('on')); const l = $('#vlock', scr); if (l) { l.style.opacity = 1; l.style.transform = 'none'; }
        cap.innerHTML = V[i][1]; cap.animate([{ opacity: 0, transform: 'translateY(6px)' }, { opacity: 1, transform: 'none' }], { duration: 400 }); api.haptic('tick'); seen.add(i); }, 700); };
    show(0);
    $('#vseg', el).addEventListener('click', e => { const b = e.target.closest('[data-v]'); if (b) show(+b.dataset.v); });
    /* it plays through the three by itself once, then waits for the person */
    api.after(() => { if (cur === 0 && seen.size < 2) show(1); }, 3200); api.after(() => { if (cur === 1 && seen.size < 3) show(2); }, 6200);
  } },

{ id: 'switches', ch: 4, now: '27-switches', kind: 'Setup', why: 'switches', name: 'Close the door to adult content',
  notes: ['From CleanPath’s real screens (seen 3 Dec): its Blocker page makes the state unmistakable (a big shield, “Shield is On. You are protected”) and makes the list tangible with real figures (“395.3k sites, 4.8k keywords”), and its guide shows a picture of the exact settings screen. Three things taken, in our own look: when all three switches are on, the ring blooms and the page says “The door is closed · You are protected”; the line under the card gives the size of our list; and the sheet before each permission is now a picture of the settings screen with the Unlure row lit in gold. To check before it ships: “5.2 million” is the number of addresses in this project’s list file (5,280,202); which list each phone really uses must be confirmed.', 'Owner comment (2 Dec, second): “is it best to ask for access without explaining the problem?” No. In version 94 I moved the switches to the third screen so protection came early, and that asked for the deepest access on the phone before the person knew why. They now come right after “We can stop it”: the person has answered the questions, seen what it does to them and learned the tricks, and closing the door is the first act of the fix. That is screen 21, not 34 as before, and not 3.', 'One lit card, three rows, real switches in gold. Flipping one opens the same system screen as today.', 'A big ring in the middle counts the closed switches, the same ring as Protect. Each switch fills its arc with a glow, the shield pops, and the light grows until all three are closed.', 'Green “On” text and green ticks are gone.', 'From Tim Gabe’s videos: before people hand over something that matters, show exactly what will happen. Each switch now says what it reads and what it never reads, and the line under the card tells the truth about the state: “Checked just now” only when all three are on, otherwise that the rest can wait.', 'Critical pass (version 94): Nothing is switched on ahead of the person any more: all three start off and the ring fills only with what they really turned on.', 'From the rival research (2 Dec): the screen-time app with the shortest setup explains each permission as a benefit before the system screen appears, and vendors report more people saying yes that way. Tapping a switch that is off now opens a small sheet first: one line of what you get, a picture of the exact row that will open, then “Open it”. Unlure brings the person back by itself.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">First, close the door to <em>adult content</em>.</h3>
    <div style="display:flex;flex-direction:column;align-items:center;margin:16px 0 14px;position:relative">
      <div id="swglow" style="position:absolute;top:0;width:170px;height:170px;border-radius:50%;background:radial-gradient(closest-side,rgba(231,198,132,.28),transparent);opacity:.35;transition:opacity .6s,transform .6s"></div>
      <svg width="150" height="150" viewBox="0 0 150 150" style="position:relative;overflow:visible"><circle cx="75" cy="75" r="64" fill="none" stroke="rgba(255,255,255,.07)" stroke-width="7"/>${[0, 1, 2].map(i => { const a0 = -90 + i * 120 + 5, a1 = a0 + 110, r = 64, pt = a => [75 + r * Math.cos(a * Math.PI / 180), 75 + r * Math.sin(a * Math.PI / 180)]; const [x0, y0] = pt(a0), [x1, y1] = pt(a1); return `<path class="arc" d="M${x0} ${y0} A${r} ${r} 0 0 1 ${x1} ${y1}" fill="none" stroke-width="7" stroke-linecap="round" pathLength="100" stroke-dasharray="100" style="transition:stroke-dashoffset .7s cubic-bezier(.3,.8,.3,1),stroke .4s"/>`; }).join('')}
        <foreignObject x="35" y="35" width="80" height="80"><div xmlns="http://www.w3.org/1999/xhtml" id="swicon" style="width:80px;height:80px;display:grid;place-items:center;transition:transform .4s cubic-bezier(.3,1.6,.5,1)">${O('adult', 64)}</div></foreignObject></svg>
      <b id="swc" style="font:400 22px var(--serif);margin-top:8px"></b><p id="swp" style="font:600 12px var(--sans);letter-spacing:.12em;text-transform:uppercase;color:var(--gold2);margin-top:4px;min-height:16px;opacity:0;transition:opacity .5s"></p></div>
    <div class="lit">${[['sites', 'globe', 'Filter websites', 'Adult sites close in every browser.'], ['apps', 'phone', 'See which app is open', 'Adult apps stay shut.'], ['words', 'notebook', 'Adult words in apps', 'Caught inside other apps too.']]
      .map(([k, o, b, s], i) => `<button data-sw="${k}" style="display:flex;align-items:center;gap:13px;padding:14px 15px;width:100%;text-align:left;${i ? 'border-top:1px solid var(--edge)' : ''}">${O(o, 42)}<span style="flex:1"><b style="font:500 15.5px var(--sans);display:block">${b}</b><span class="fine" style="font-size:12.5px">${s}</span></span><i class="tg ${S.sw[k] ? 'on' : ''}"></i></button>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Next', fine: '<p class="fine" id="swfine" style="text-align:center"></p>' })}</div>`,
  mount(el, api) {
    const up = () => { const ks = ['sites', 'apps', 'words'], n = ks.filter(k => S.sw[k]).length;
      $('#swc', el).textContent = n === 3 ? 'The door is closed' : `${n} of 3 closed`; { const sp = $('#swp', el); sp.textContent = n === 3 ? 'You are protected' : n ? 'Protected so far' : ''; sp.style.opacity = n ? 1 : 0; const gw = $('#swglow', el); gw.style.width = n === 3 ? '260px' : '170px'; gw.style.height = n === 3 ? '260px' : '170px'; gw.style.top = n === 3 ? '-45px' : '0'; }
      const sf = $('#swfine', el); if (sf) sf.textContent = n === 3 ? 'Checked just now · 5.2 million adult sites on the list' : n ? 'Finish the rest later in Protect.' : '5.2 million adult sites are on the list. Nothing is closed yet.';
      $$('.arc', el).forEach((a, i) => { const on = S.sw[ks[i]]; a.setAttribute('stroke', on ? '#e7c684' : 'rgba(231,198,132,.25)'); a.style.strokeDashoffset = on ? 0 : 0; a.style.filter = on ? 'drop-shadow(0 0 5px rgba(231,198,132,.8))' : 'none'; });
      const g = $('#swglow', el); g.style.opacity = .3 + n * .22; g.style.transform = `scale(${.9 + n * .06})`;
      const ic = $('#swicon', el); ic.style.transform = 'scale(1.12)'; setTimeout(() => ic.style.transform = '', 220); };
    $$('.arc', el).forEach(a => a.style.strokeDashoffset = 100); $('#swc', el).textContent = ' '; setTimeout(up, 250);
    const GET = { sites: ['Adult sites close in every browser', 'VPN', 'Unlure'], apps: ['Feeds close and adult apps stay shut', 'Accessibility', 'Unlure'], words: ['Adult words are caught inside apps', 'Accessibility', 'Unlure words'] };
    const flip = (b, k) => { S.sw[k] = !S.sw[k]; $('.tg', b).classList.toggle('on', S.sw[k]); api.haptic(S.sw[k] ? 'firm' : 'tick'); up(); };
    el.addEventListener('click', e => { const b = e.target.closest('[data-sw]'); if (!b) return; const k = b.dataset.sw;
      if (S.sw[k]) return flip(b, k);
      const sh = document.createElement('div'); sh.id = 'swsheet'; sh.style.cssText = 'position:absolute;inset:0;z-index:40;background:rgba(0,0,0,.6);display:grid;place-items:end center;padding:0 12px 24px';
      sh.innerHTML = `<div style="width:100%;border-radius:26px;background:#161513;box-shadow:inset 0 0 0 1px rgba(231,198,132,.3);padding:20px 18px 16px;animation:rise .35s ease both">
        <p class="fine" style="letter-spacing:.14em;text-transform:uppercase;color:var(--gold)">The screen that opens next</p>
        <div style="margin-top:10px;border-radius:18px;background:${PLAT === 'and' ? '#1b1b1f' : '#000'};padding:12px 12px 14px;box-shadow:inset 0 0 0 1px rgba(255,255,255,.08);font-family:${PLAT === 'and' ? 'Roboto,' : '-apple-system,'}var(--sans)">
          <p style="font-size:11px;color:#938f99">‹ Settings</p><p style="font:400 19px var(--sans);color:#e6e1e5;margin-top:4px">${GET[k][1]}</p>
          <div style="margin-top:10px;display:flex;flex-direction:column;gap:6px">
            <div style="height:38px;border-radius:12px;background:${PLAT === 'and' ? '#232127' : '#151517'};display:flex;align-items:center;gap:10px;padding:0 12px"><i style="width:22px;height:22px;border-radius:6px;background:#3a3840"></i><i style="height:8px;width:38%;border-radius:4px;background:#3a3840"></i></div>
            <div id="swrow" style="height:46px;border-radius:12px;background:${PLAT === 'and' ? '#2b2930' : '#1c1c1e'};display:flex;align-items:center;gap:10px;padding:0 12px;transition:box-shadow .5s"><span style="width:26px;height:26px;border-radius:7px;background:radial-gradient(circle at 40% 35%,#f3dfa8,#b8914a);display:grid;place-items:center;color:#1c1404;font:700 12px var(--sans)">U</span><span style="flex:1;color:#e6e1e5;font-size:14.5px">${GET[k][2]}</span><i class="tg" id="swdemo"></i></div>
            <div style="height:38px;border-radius:12px;background:${PLAT === 'and' ? '#232127' : '#151517'};display:flex;align-items:center;gap:10px;padding:0 12px"><i style="width:22px;height:22px;border-radius:6px;background:#3a3840"></i><i style="height:8px;width:52%;border-radius:4px;background:#3a3840"></i></div></div></div>
        <p class="fine" style="margin-top:10px">Flip the switch on the gold row. Unlure brings you back.</p>
        <button class="cta" id="swgo" style="margin-top:16px">Open it</button><button class="quiet" id="swno">Not now</button></div>`;
      $('#phone').append(sh); api.onLeave(() => sh.remove()); api.after(() => { const r = $('#swrow', sh); if (r) r.style.boxShadow = '0 0 0 2px rgba(231,198,132,.9),0 0 18px rgba(231,198,132,.35)'; }, 450); api.after(() => { const d = $('#swdemo', sh); d && d.classList.add('on'); }, 1100);
      sh.addEventListener('click', ev => { ev.stopPropagation(); if (ev.target === sh || ev.target.closest('#swno')) return sh.remove();
        if (ev.target.closest('#swgo')) { sh.remove(); trip(api, [[SETTINGS_ROW(GET[k][1], GET[k][2], false), 800], [SETTINGS_ROW(GET[k][1], GET[k][2], true), 600]], () => { flip(b, k); react('On. One less door.'); }); } }); });
  } },

{ id: 'apps', ch: 4, now: '28-apps', kind: 'Question', why: 'apps', name: 'Which apps',
  notes: ['Critical pass (version 94): this page showed “1 h 12 m a day, opened 38 times” for every app even when the person had only guessed their hours and never shared usage. That is an invented number, the thing we refuse in rivals. The figures, bars and “Most used” marks now appear only after “Use my real numbers”; otherwise it is a plain list to pick from. The same rule applies on the “How firm” pages.', 'Personal, from the phone’s own usage over the last 7 days (Android usage access from “Your real starting point”; on iPhone the same numbers are drawn by Apple’s Screen Time report inside the app, which Unlure itself cannot read).', 'Each app: average a day, a small 7-day bar chart, how many times it was opened, and when it is used most. Apps over 30 minutes a day are picked already, marked “Most used”.', 'A total line adds up what is picked. No browser history is read: no app may read Chrome or Safari history, and it would be the most private data on the phone.', 'The adult row is fixed and gold: always on.'],
  html: () => {
    const L = APPUSE;
    if (!S.appsSeeded) { S.appsSeeded = true; if (!S.apps.size) L.filter(x => x[1] >= 30).forEach(x => S.apps.add(x[0])); }
    const hm = m => m >= 60 ? `${Math.floor(m / 60)} h ${m % 60} m` : `${m} m`;
    return `<div class="r" style="flex:1;display:flex;flex-direction:column">
      <h3 class="t" style="margin-top:24px">${S.name ? S.name + ', which' : 'Which'} apps take more than they <em>give</em>?</h3><p class="s">${S.usageOk ? 'From your last 7 days.' : 'Pick the ones you open without meaning to.'}</p>
      <div class="rows" style="margin-top:10px;gap:6px">${L.map(([n, m, opens, when, wk]) => { const mx = Math.max(...wk); return `<button class="row lit ${S.apps.has(n) ? 'sel' : ''}" data-app="${n}" data-m="${m}" style="padding:8px 14px;gap:12px">${appIc(n, 38)}<span class="tx" style="flex:1;min-width:0"><b style="display:flex;align-items:center;gap:7px">${n}${S.usageOk && m >= 30 ? '<span style="font:600 11px var(--sans);letter-spacing:.08em;text-transform:uppercase;color:var(--gold);padding:2px 6px;border-radius:6px;background:rgba(231,198,132,.12)">Most used</span>' : ''}</b>${S.usageOk ? `<span style="font-size:12px">${hm(m)} a day · opened ${opens}× · ${when}</span>` : ''}</span><span style="display:${S.usageOk ? 'flex' : 'none'};align-items:flex-end;gap:2px;height:22px;flex:none" aria-hidden="true">${wk.map((v, i) => `<i style="width:4px;border-radius:2px;height:${Math.max(3, v / mx * 22)}px;background:${i === 6 ? 'var(--gold)' : 'rgba(231,198,132,.38)'}"></i>`).join('')}</span><i class="seal"></i></button>`; }).join('')}</div>
      <p id="atot" style="font:400 16px var(--serif);text-align:center;margin-top:8px"></p>
      <div class="lit" style="display:flex;align-items:center;gap:13px;padding:9px 14px;margin-top:8px">${O('adult', 32)}<span style="flex:1"><b style="font:500 15px var(--sans);display:block">Adult sites and images</b><span class="fine" style="font-size:12px">Always on</span></span><i class="tg on"></i></div>
      <div class="sp"></div>${F({ label: 'Next' })}</div>`;
  },
  mount(el, api) {
    const hm = m => m >= 60 ? `${Math.floor(m / 60)} h ${m % 60} m` : `${m} m`;
    const up = () => {
      api.cta(S.apps.size ? `${S.apps.size} app${S.apps.size > 1 ? 's' : ''} · Next` : 'Skip apps for now', true);
      const tot = $$('[data-app]', el).filter(b => S.apps.has(b.dataset.app)).reduce((t, b) => t + +b.dataset.m, 0);
      $('#atot', el).innerHTML = tot && S.usageOk ? `Together: <span style="color:var(--gold2)">${hm(tot)} a day</span>` : '';
    };
    up();
    el.addEventListener('click', e => { const b = e.target.closest('[data-app]'); if (!b) return; const n = b.dataset.app; S.apps.has(n) ? S.apps.delete(n) : S.apps.add(n); b.classList.toggle('sel'); api.haptic('tick'); up(); });
  } },

{ id: 'sort', ch: 4, now: null, kind: 'Setup', why: 'apps', name: 'Who gets what',
  notes: ['Every-page pass (version 114): this page listed twelve apps, each with three buttons, and gave seven of them a rule the person never asked for (anything not picked still defaulted to “Breathe”). That broke our own line, “only the apps you pick get a rule”. Now only the picked apps are listed, and everything else is one row: “10 other apps stay free. Tap to give one a rule.” Opal’s setup does the same: it asks for up to three apps on one screen and leaves the rest alone.', 'Every-page pass (version 113): “A breath before it opens” was written under every app, twelve times. The lit button already says it, so the line is gone and the rows are shorter.', 'One page to sort every app into three groups, with words under each choice: Breathe (a pause before it opens), Block (the whole app closed) or Free (never touched). The three counters at the top move as you sort.', 'Choosing Block opens a small panel right under that app: when it is blocked (Always, At night = your quiet hours, Work hours 9–17, Weekdays) and whether one emergency open a day is allowed. The row then says it in words, e.g. “Blocked at night · no way through”.', 'The apps picked on the last page start in Breathe; messages, calls and maps start Free so nothing important is ever blocked by accident.'],
  html: () => {
    const A = SORTAPPS(); S.sort = S.sort || {}; S.blockWhen = S.blockWhen || {}; S.blockOne = S.blockOne || {};
    A.forEach(([n]) => { if (!S.sort[n]) S.sort[n] = S.apps.has(n) ? 'breathe' : 'free'; if (!S.blockWhen[n]) S.blockWhen[n] = 'always'; });
    const mine = A.filter(([n]) => S.sort[n] !== 'free'), rest = A.filter(([n]) => S.sort[n] === 'free');
    return `<div class="r" style="flex:1;display:flex;flex-direction:column;min-height:0">
      <h3 class="t" style="margin-top:24px">Who gets <em>what</em>?</h3>
      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:14px">${[['breathe', 'pause', 'Breathe first'], ['block', 'lock', 'Blocked'], ['free', 'tick', 'Free']].map(([k, o, t]) => `<div class="lit" style="padding:10px 6px;text-align:center"><div style="display:flex;justify-content:center">${glyph(o, 28)}</div><b data-cnt="${k}" style="display:block;font:400 24px var(--serif);margin-top:2px;color:${k === 'block' ? '#ff7a6e' : 'var(--gold2)'}">0</b><span class="fine" style="font-size:11.5px">${t}</span></div>`).join('')}</div>
      <div class="rows" id="sorows" style="margin-top:12px;gap:6px;flex:1;min-height:0;overflow:auto;scrollbar-width:none">${mine.map(([n, ic]) => `<div class="lit" data-sa="${n}" style="padding:8px 8px 8px 12px">${sortRow(n, ic)}</div>`).join('')}
        <button class="lit" id="somore" style="flex:none;padding:12px 14px;text-align:left;display:flex;align-items:center;gap:12px;width:100%">${glyph('tick', 30)}<span style="flex:1"><b style="font:500 15px var(--sans);display:block">${rest.length} other apps stay free</b><span class="fine" style="font-size:12.5px">Tap to give one a rule.</span></span><span style="color:var(--gold2);font-size:20px">›</span></button>
        <div id="sorest" style="display:none;flex-direction:column;gap:6px">${rest.map(([n, ic]) => `<div class="lit" data-sa="${n}" style="padding:8px 8px 8px 12px">${sortRow(n, ic)}</div>`).join('')}</div></div>
      ${F({ label: 'Next' })}</div>`;
  },
  mount(el, api) {
    const count = () => ['breathe', 'block', 'free'].forEach(k => { const b = $(`[data-cnt="${k}"]`, el), n = Object.values(S.sort).filter(v => v === k).length; if (b.textContent !== String(n)) { b.textContent = n; b.animate([{ transform: 'scale(1.3)' }, { transform: 'none' }], { duration: 300 }); } });
    count();
    el.addEventListener('click', e => { if (e.target.closest('#somore')) { $('#somore', el).style.display = 'none'; const r = $('#sorest', el); r.style.display = 'flex'; r.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 300 }); api.haptic('tick'); } });
    el.addEventListener('click', e => {
      const row = e.target.closest('[data-sa]'); if (!row) return; const n = row.dataset.sa, ic = (SORTAPPS().find(x => x[0] === n) || [])[1];
      const so = e.target.closest('[data-so]'), bw = e.target.closest('[data-bw]'), b1 = e.target.closest('[data-b1]');
      if (so) { const k = so.dataset.so; S.sort[n] = k; if (k === 'free') S.apps.delete(n); else S.apps.add(n); api.haptic(k === 'block' ? 'firm' : 'tick'); }
      else if (bw) { S.blockWhen[n] = bw.dataset.bw; api.haptic('tick'); }
      else if (b1) { S.blockOne[n] = !S.blockOne[n]; api.haptic('tick'); }
      else return;
      row.innerHTML = sortRow(n, ic); if (so && so.dataset.so === 'block') { const pnl = $('.bpanel', row); pnl && pnl.animate([{ opacity: 0, transform: 'translateY(-6px)' }, { opacity: 1, transform: 'none' }], { duration: 300 }); }
      count();
    });
  } },

{ id: 'firm', ch: 4, now: '29-firm', kind: 'Setup', why: 'def', name: 'How firm',
  notes: ['Deeper pass (version 116): this was the heaviest page: four toggles, two rows of settings and a summary for every app. Most people only need to say yes. It now opens with the app, one suggestion and the rule written out in one gold line (“Shorts closed · 10 s breath first”). All the controls are still there, behind “Change it myself”.', 'One app per page, so each gets its own attention: a big header with that app’s own week (minutes a day, opens, when), one personal line from those numbers (“You open it 52 times a day, often without thinking.”) and a suggested mix with its reason. “Use this” applies it in one tap.', 'Below, the same four controls in any mix: breath first, daily limit, close the feed, stop doomscroll, each with its own small setting.', 'The main button walks app by app (“Next: TikTok”), then “That feels right”. Swipe works too; dots show where you are.'],
  html: () => {
    const apps = S.apps.size ? [...S.apps] : ['YouTube'];
    return `<div class="r" style="flex:1;display:flex;flex-direction:column;min-height:0">
      <p class="fine" style="letter-spacing:.14em;text-transform:uppercase;color:var(--gold);margin-top:20px" id="fcount"></p>
      <div id="fpage" style="flex:1;min-height:0;overflow:auto;scrollbar-width:none;margin-top:6px"></div>
      <div style="display:flex;justify-content:center;gap:6px;margin:8px 0" id="fdots">${apps.map(() => '<i style="height:6px;border-radius:3px;transition:all .3s"></i>').join('')}</div>
      ${F({ label: 'Next' })}</div>`;
  },
  mount(el, api) {
    const apps = S.apps.size ? [...S.apps] : ['YouTube']; let k = 0;
    const hm = m => m >= 60 ? `${Math.floor(m / 60)} h ${m % 60} m` : `${m} m`;
    const page = n => { const u = APPUSE.find(x => x[0] === n) || [n, 30, 20, 'all day', [1, 1, 1, 1, 1, 1, 1]], ad = firmAdvice(n), mx = Math.max(...u[4]);
      const same = ad.mix.length === S.firm[n].size && ad.mix.every(x => S.firm[n].has(x));
      return `<div style="display:flex;align-items:center;gap:14px">${appIc(n, 58)}<div style="flex:1;min-width:0"><h3 class="t" style="font-size:30px;margin:0">${n}</h3><p class="fine" style="font-size:12.5px">${S.usageOk ? `${hm(u[1])} a day · opened ${u[2]}× · ${u[3]}` : 'Pick how firm to be.'}</p></div>
          <span style="display:${S.usageOk ? 'flex' : 'none'};align-items:flex-end;gap:3px;height:34px" aria-hidden="true">${u[4].map((v, i) => `<i style="width:5px;border-radius:2px;height:${Math.max(4, v / mx * 34)}px;background:${i === 6 ? 'var(--gold)' : 'rgba(231,198,132,.38)'}"></i>`).join('')}</span></div>
        ${S.usageOk ? `<p style="font:400 19px/1.3 var(--serif);margin-top:14px">${ad.line}</p>` : '<div style="height:6px"></div>'}
        <div class="lit" style="margin-top:12px;padding:11px 14px;display:flex;align-items:center;gap:10px"><div style="flex:1;min-width:0"><p class="fine" style="letter-spacing:.1em;text-transform:uppercase;color:var(--gold)">Suggested for you</p><p style="font-size:13.5px;margin-top:2px">${ad.why}</p></div><button data-use="1" class="chip ${same ? 'sel' : ''}" style="flex:none;padding:8px 13px;font-size:13px">${same ? '✓ Using' : 'Use this'}</button></div>
        ${(S.firmOpen || {})[n] ? `<div class="lit" style="padding:13px 14px;margin-top:10px" data-fa="${n}">${firmCard(n).replace(/^<div style="display:flex;align-items:center;gap:10px">[\s\S]*?<\/div>\s*/, '')}</div>`
          : `<div class="lit" style="margin-top:10px;padding:16px 14px;text-align:center"><p class="fine" style="letter-spacing:.1em;text-transform:uppercase;color:var(--gold)">Your rule for ${n}</p><p style="font:400 22px/1.25 var(--serif);color:var(--gold2);margin-top:8px">${firmSummary(n)}</p><button class="chip" data-open="1" style="margin-top:14px;font-size:13.5px;padding:9px 16px">Change it myself</button></div>`}`; };
    const show = (dir = 0) => { const n = apps[k], P = $('#fpage', el);
      $('#fcount', el).textContent = apps.length > 1 ? `How firm · ${k + 1} of ${apps.length}` : 'How firm';
      P.innerHTML = page(n); P.scrollTop = 0;
      if (dir) P.animate([{ transform: `translateX(${dir * 50}px)`, opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 360, easing: 'cubic-bezier(.2,.8,.2,1)' });
      $$('#fdots i', el).forEach((d, i) => { d.style.width = i === k ? '18px' : '6px'; d.style.background = i <= k ? 'var(--gold)' : 'rgba(255,255,255,.18)'; });
      api.cta(k < apps.length - 1 ? `Next: ${apps[k + 1]}` : 'That feels right', true); };
    const go = d => { const i = Math.max(0, Math.min(apps.length - 1, k + d)); if (i !== k) { k = i; show(d); api.haptic('tick'); } };
    el.addEventListener('click', e => { if (e.target.closest('#cta') && k < apps.length - 1) { e.stopPropagation(); e.preventDefault(); go(1); } }, true);
    el.addEventListener('click', e => {
      const n = apps[k];
      if (e.target.closest('[data-use]')) { S.firm[n] = new Set(firmAdvice(n).mix); api.haptic('firm'); react('Set.'); show(); return; }
      if (e.target.closest('[data-open]')) { S.firmOpen = S.firmOpen || {}; S.firmOpen[n] = true; api.haptic('tick'); show(); const c2 = $('[data-fa]', el); c2 && c2.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 300 }); return; }
      const c = e.target.closest('[data-fa]'); if (!c) return;
      const m = e.target.closest('[data-fk]'), ws = e.target.closest('[data-ws]'), lm = e.target.closest('[data-lm]'), sm = e.target.closest('[data-sm]');
      if (m) { const key = m.dataset.fk, set = S.firm[n]; set.has(key) ? set.delete(key) : set.add(key); if (!set.size) set.add(key); api.haptic('tick'); }
      else if (ws) { S.waitSec[n] = +ws.dataset.ws; api.haptic('tick'); }
      else if (lm) { S.limitMin[n] = Math.min(180, Math.max(10, S.limitMin[n] + +lm.dataset.lm)); api.haptic('tick'); }
      else if (sm) { S.scrollMin[n] = +sm.dataset.sm; api.haptic('tick'); }
      else return;
      const st = $('#fpage', el).scrollTop; show(); $('#fpage', el).scrollTop = st;
    });
    let sx = null; const P = $('#fpage', el);
    P.addEventListener('pointerdown', e => { sx = e.clientX; });
    P.addEventListener('pointerup', e => { if (sx == null) return; const dx = e.clientX - sx; sx = null; if (Math.abs(dx) > 60) go(dx < 0 ? 1 : -1); });
    show();
  } },

{ id: 'try', ch: 4, now: '30-try', kind: 'Scene', why: 'def', name: 'Try it once, safely',
  notes: ['From Tim Gabe’s videos: the best idea in his alarm example came from the body and the moment, not the screen (an alarm you shake until you are awake). Here the screen is the problem, so the breath can end by turning it away: lay the phone face down and the pause closes the app. In the app this is the real gesture (proximity or face-down sensor), a new behaviour to build; here it is a button.', 'The real pause screen, not a drawing: on Android it is the app’s own capture, brought to life. The gold flower breathes like in the app (in 4 s, out 4 s), the count runs 10 to 0, “Breathe in / out” changes, and “Open in N seconds” unlocks at the end.',
    'Try it with YouTube, Instagram, Snapchat or TikTok: the screen names the app and shows its icon, as the real one reads them from the phone.',
    'On iPhone it is the Screen Time shield (Apple draws it; “Pause first” opens Unlure’s breath). Switch Android / iPhone next to Start over.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">Try it once, <em>safely</em>.</h3><p class="s">Nothing is blocked yet.</p>
    <div class="chips" style="margin:14px -24px 0;padding:0 24px;gap:6px;flex-wrap:nowrap;overflow-x:auto;scrollbar-width:none" id="tapps">${['YouTube', 'Instagram', 'Snapchat', 'TikTok'].map(n => `<button class="chip ${S.tryApp === n ? 'sel' : ''}" data-ta="${n}" style="display:flex;flex:none;align-items:center;gap:6px;padding:6px 11px 6px 7px;font-size:12.5px"><span style="width:18px;height:18px;display:block">${APPICON[n]}</span>${n}</button>`).join('')}</div>
    <div class="mini dev-${PLAT}" style="width:164px;height:364px;margin-top:18px">
      <div class="clip" style="position:absolute;inset:0;border-radius:inherit;overflow:hidden;z-index:1;container-type:inline-size">${PLAT === 'and' ? `
        <img src="real/and-wait.webp" alt="Unlure’s real pause screen on Android" style="width:100%;height:100%;object-fit:cover;display:block">
        ${waitPatch(S.tryApp)}
        <div id="tfl" style="position:absolute;left:32%;top:calc(35.8% - 18cqw);width:36%;aspect-ratio:1;border-radius:50%;background:url(real/and-wait.webp) 50% 33.06%/277.8% auto;transition:transform 4s cubic-bezier(.45,0,.55,1),box-shadow 4s ease-in-out"></div>
        <p id="tn" style="position:absolute;left:50%;top:35.8%;transform:translate(-50%,-50%);width:8.8cqw;height:8.8cqw;border-radius:50%;background:rgb(253,242,190);display:grid;place-items:center;font:500 5.6cqw var(--serif);color:#1e1000">10</p>
        <p id="tt" style="position:absolute;left:30%;right:30%;top:48.7%;height:3%;background:#090909;display:grid;place-items:center;font:500 3.8cqw var(--sans);color:rgb(147,146,142)">Breathe in</p>
        <p id="to" style="position:absolute;left:12%;right:12%;top:91.2%;height:3.4%;background:rgb(19,18,21);display:grid;place-items:center;font:500 3.8cqw var(--sans);color:#55534f">Open in 10 seconds</p>`
      : `${iShield(SF_PAUSE, 'Is this important?', S.tryApp, 'Close', 'Pause first')}`}</div>
      <i class="cam"></i><i class="glare"></i>
      <span class="plat">${PLAT === 'and' ? 'Android · the real pause screen' : 'iPhone · Screen Time shield, drawn'}${PLAT === 'and' ? ' · <button id="again" style="color:var(--gold2);font-size:11px">↻ again</button>' : ''}</span></div>
    <button class="chip" id="fdn" style="display:block;margin:38px auto 0">Lay the phone face down</button>
    <div class="sp"></div>${F({ label: 'That’s fair · Next' })}</div>`,
  mount(el, api) {
    el.addEventListener('click', e => { const b = e.target.closest('[data-ta]'); if (!b) return; S.tryApp = b.dataset.ta; api.haptic('tick'); api.redraw(); });
    $('#fdn', el).onclick = e => { const m = $('.mini', el); m.style.transition = 'opacity .8s,transform .8s'; m.style.opacity = .22; m.style.transform = 'rotateX(55deg) scale(.92)'; e.currentTarget.textContent = 'Face down. The breath is over.'; e.currentTarget.classList.add('sel'); api.cta('I walked away · Next', true); api.haptic('firm'); react(`${S.tryApp} stayed closed.`); };
    if (PLAT !== 'and') return;
    let c = 10;
    const draw = () => {
      $('#tn', el).textContent = c;
      const inh = Math.floor((10 - c) / 4) % 2 === 0;
      $('#tt', el).textContent = c ? (inh ? 'Breathe in' : 'Breathe out') : 'Still want it?';
      const fl = $('#tfl', el); fl.style.transform = `scale(${c ? (inh ? 1.3 : .8) : 1})`; fl.style.boxShadow = c && inh ? '0 0 40px 14px rgba(231,198,132,.55)' : '0 0 10px 2px rgba(231,198,132,.18)'; if (c && (10 - c) % 4 === 0) api.haptic('soft');
      const o = $('#to', el); o.textContent = c ? `Open in ${c} second${c > 1 ? 's' : ''}` : `Open ${S.tryApp}`; o.style.color = c ? '#55534f' : 'rgba(243,234,216,.75)';
    };
    const run = () => { c = 10; draw(); };
    run(); api.every(() => { if (c > 0) { c--; draw(); if (!c) api.haptic('soft'); } }, 1000); $('#again', el).onclick = run;
  } },

{ id: 'quiet', ch: 5, now: '31-quiet', kind: 'Setup', why: 'quiet', name: 'Quiet hours',
  notes: ['A night sky dial: the quiet hours are a band of night (deep blue into gold) on a 24-hour clock, with a moon knob where they start and a sun knob where they end. Drag either in half-hour steps.', 'Inside the band small stars twinkle; a white dot shows the time now. The centre gives the times, the length and whether “now” is inside quiet hours.', 'The hint chip says where the times came from (your bedtime). Presets stay as chips.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">When should it be <em>quiet</em>?</h3>
    <svg id="clk" class="clock" viewBox="0 0 280 280" width="272" height="272" style="display:block;margin:10px auto 0;touch-action:none;overflow:visible">
      <defs>
        <linearGradient id="qg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2b3a6b"/><stop offset=".55" stop-color="#6d5a8a"/><stop offset="1" stop-color="#e7c684"/></linearGradient>
        <radialGradient id="qface" cx="50%" cy="40%" r="60%"><stop offset="0" stop-color="#1b1c22"/><stop offset="1" stop-color="#0e0e11"/></radialGradient>
        <filter id="qglow" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="5"/></filter>
      </defs>
      <circle cx="140" cy="140" r="132" fill="url(#qface)"/>
      <circle cx="140" cy="140" r="104" fill="none" stroke="#1f1f24" stroke-width="30"/>
      <path id="qaglow" fill="none" stroke="url(#qg)" stroke-width="30" stroke-linecap="round" opacity=".45" filter="url(#qglow)"/>
      <path id="qa" fill="none" stroke="url(#qg)" stroke-width="30" stroke-linecap="round"/>
      <g id="qstars"></g>
      ${Array.from({ length: 24 }, (_, h) => { const a = (h / 24) * 2 * Math.PI - Math.PI / 2, r1 = 80, r2 = h % 3 ? 77 : 73; return `<line x1="${140 + r1 * Math.cos(a)}" y1="${140 + r1 * Math.sin(a)}" x2="${140 + r2 * Math.cos(a)}" y2="${140 + r2 * Math.sin(a)}" stroke="rgba(255,255,255,${h % 3 ? .14 : .4})" stroke-width="1.5" stroke-linecap="round"/>`; }).join('')}
      ${[0, 12].map(h => { const a = (h / 24) * 2 * Math.PI - Math.PI / 2; return `<text x="${140 + 66 * Math.cos(a)}" y="${143.5 + 66 * Math.sin(a)}" text-anchor="middle" style="font-size:11px">${h}</text>`; }).join('')}
      <circle id="qnow" r="4" fill="#fff" style="filter:drop-shadow(0 0 4px #fff)"/>
      <g id="h0" style="cursor:grab"><circle r="17" fill="#141a33" stroke="#9fb2ff" stroke-opacity=".6" stroke-width="2"/><path d="M4.5 3.5A6.5 6.5 0 0 1-3.2-5.2 6.5 6.5 0 1 0 4.5 3.5z" fill="#dfe6ff"/></g>
      <g id="h1" style="cursor:grab"><circle r="17" fill="#2a2010" stroke="#f0d498" stroke-width="2"/><circle r="4.5" fill="#f6d77f"/>${[0, 45, 90, 135, 180, 225, 270, 315].map(d => `<line x1="${7 * Math.cos(d * Math.PI / 180)}" y1="${7 * Math.sin(d * Math.PI / 180)}" x2="${10 * Math.cos(d * Math.PI / 180)}" y2="${10 * Math.sin(d * Math.PI / 180)}" stroke="#f6d77f" stroke-width="1.6" stroke-linecap="round"/>`).join('')}</g>
      <text id="qt" x="140" y="136" text-anchor="middle" style="font:300 25px var(--serif);fill:var(--ink)"></text>
      <text id="ql" x="140" y="158" text-anchor="middle" style="font:500 11.5px var(--sans);fill:var(--gold2)"></text>
      <text id="qn" x="140" y="176" text-anchor="middle" style="font:400 11px var(--sans);fill:var(--ink3)"></text></svg>
    <p style="align-self:center;margin-top:6px;padding:7px 14px;border-radius:99px;background:rgba(231,198,132,.1);color:var(--gold2);font-size:12.5px">${S.sleepSet ? `Set from your bedtime, ${fmt(S.bed)}` : !S.when.has('night') && S.when.has('morning') ? 'Set from your mornings' : 'Set from “late at night”'}</p>
    <div class="chips" style="justify-content:center;margin-top:12px">${[['Nights', 22, 7], ['Late nights', 23, 6], ['Work hours', 9, 17]].map(([l, a, b]) => `<button class="chip" data-q="${a},${b}" style="font-size:13.5px;padding:8px 14px">${l}</button>`).join('')}<button class="chip" data-q="none" style="font-size:13.5px;padding:8px 14px">Not now</button></div>
    <div class="sp"></div>${F({ label: 'Next', fine: '<p class="fine" style="text-align:center">Calls and alarms always work.</p>' })}</div>`,
  mount(el, api) {
    const R = 104, C = 140, pt = (m, r = R) => { const a = m / 1440 * 2 * Math.PI - Math.PI / 2; return [C + r * Math.cos(a), C + r * Math.sin(a)]; };
    const nowM = 21 * 60 + 40;
    const draw = () => {
      const [s, e] = S.quiet, [x0, y0] = pt(s), [x1, y1] = pt(e), len = (e - s + 1440) % 1440, d = `M${x0} ${y0} A${R} ${R} 0 ${len > 720 ? 1 : 0} 1 ${x1} ${y1}`;
      $('#qa', el).setAttribute('d', d); $('#qaglow', el).setAttribute('d', d);
      $('#h0', el).setAttribute('transform', `translate(${x0} ${y0})`); $('#h1', el).setAttribute('transform', `translate(${x1} ${y1})`);
      $('#qt', el).textContent = `${fmt(s)} – ${fmt(e)}`;
      $('#ql', el).textContent = `${Math.floor(len / 60)} h${len % 60 ? ' 30 m' : ''} of quiet`;
      const inside = (nowM - s + 1440) % 1440 < len, mm = (s - nowM + 1440) % 1440;
      $('#qn', el).textContent = inside ? 'Quiet now' : `Starts in ${Math.floor(mm / 60) ? Math.floor(mm / 60) + ' h ' : ''}${mm % 60} m`;
      const [nx, ny] = pt(nowM, R + 22); $('#qnow', el).setAttribute('cx', nx); $('#qnow', el).setAttribute('cy', ny);
      const n = Math.max(3, Math.round(len / 60)); $('#qstars', el).innerHTML = Array.from({ length: n }, (_, i) => { const m = s + (len * (i + .5)) / n, [sx, sy] = pt(m, R + ((i % 3) - 1) * 7); return `<circle cx="${sx}" cy="${sy}" r="${1 + (i % 2) * .6}" fill="#fff" opacity=".85"><animate attributeName="opacity" values=".2;1;.2" dur="${2 + (i % 4) * .7}s" begin="${i * .3}s" repeatCount="indefinite"/></circle>`; }).join('');
    };
    draw(); let drag = null; const svg = $('#clk', el);
    const toMin = ev => { const r = svg.getBoundingClientRect(), x = (ev.clientX - r.left) / r.width * 280 - C, y = (ev.clientY - r.top) / r.height * 280 - C; let a = Math.atan2(y, x) + Math.PI / 2; if (a < 0) a += 2 * Math.PI; return Math.round(a / (2 * Math.PI) * 48) % 48 * 30; };
    ['h0', 'h1'].forEach((h, i) => $('#' + h, el).addEventListener('pointerdown', ev => { drag = i; svg.setPointerCapture(ev.pointerId); $('#' + h, el).style.filter = 'drop-shadow(0 0 8px rgba(231,198,132,.9))'; }));
    svg.addEventListener('pointermove', ev => { if (drag == null) return; const m = toMin(ev); if (m !== S.quiet[drag] && m !== S.quiet[1 - drag]) { S.quiet[drag] = m; draw(); api.haptic('tick'); } });
    svg.addEventListener('pointerup', () => { drag = null; $$('#h0,#h1', el).forEach(g => g.style.filter = ''); });
    el.addEventListener('click', e => { const b = e.target.closest('[data-q]'); if (!b) return; if (b.dataset.q === 'none') { api.next(); return; } const [a, c] = b.dataset.q.split(',').map(Number); S.quiet = [a * 60, c * 60]; draw(); });
  } },

{ id: 'note', ch: 4, now: '32-note', kind: 'Question', why: 'note', name: 'Your note',
  notes: ['Short title, “A note to future you.”, and one line that says exactly when it will be read: at their hard hour, when they reach for their most used app.', 'Ideas come from their own answers (name, what they will do instead, how it leaves them), not generic lines.', 'Below, the pause screen as it will look, live: the hour, the app, a breath ring and the note in their words.'],
  html: () => {
    const app = [...S.apps][0] || 'your phone', ins = [...S.instead][0], it = ins && INSTEAD.find(x => x[0] === ins), f = [...S.feel].find(x => x !== 'Honestly fine');
    const ideas = [...new Set([S.name ? `${S.name}, you’ve got this.` : 'You’ve got this.', it ? `${it[2].charAt(0).toUpperCase() + it[2].slice(1)} instead.` : 'Read 10 pages instead.', f ? `It leaves you ${f.toLowerCase()}. Not tonight.` : 'You’ll be tired tomorrow.', 'Do the one thing first.'])];
    return `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">A note to <em>future you</em>.</h3>
    <p class="s" style="margin-top:6px">You’ll read it at ${fmt(S.quiet[0])}, when you reach for ${app}.</p>
    <label class="field lit" style="margin-top:14px"><small>Your words</small><textarea id="nt" maxlength="80" rows="2" style="height:58px;min-height:0">${S.note}</textarea></label>
    <div class="chips" style="margin:10px -24px 0;padding:0 24px;flex-wrap:nowrap;overflow-x:auto;scrollbar-width:none">${ideas.map(x => `<button class="chip" data-nt="${x.replace(/"/g, '&quot;')}" style="flex:none;font-size:13.5px;padding:8px 13px">${x}</button>`).join('')}</div>
    <div class="sp"></div>
    <div style="margin:0 auto 12px;width:220px;border-radius:26px;padding:16px 14px 14px;background:#0b0b0c;box-shadow:0 0 0 1.5px #2a2a2d,0 20px 40px rgba(0,0,0,.6);text-align:center">
      <p style="display:flex;justify-content:center;align-items:center;gap:6px;font:600 11px var(--sans);color:var(--ink3)"><span style="width:14px;height:14px;display:inline-block">${APPICON[app] || ''}</span>${app} · ${fmt(S.quiet[0])}</p>
      <div style="width:50px;height:50px;margin:8px auto 0;border-radius:50%;box-shadow:inset 0 0 0 2px rgba(231,198,132,.6),0 0 24px rgba(231,198,132,.3);display:grid;place-items:center;animation:glowB 4s ease-in-out infinite">${glyph('sprout', 28)}</div>
      <p id="npv" style="font:italic 400 16px/1.3 var(--serif);color:var(--gold2);margin-top:8px;min-height:21px"></p>
      <p style="font-size:11px;color:var(--ink3);margin-top:2px">— you, earlier</p></div>
    ${F({ label: 'Save my note', quiet: 'Skip for now' })}</div>`;
  },
  mount(el, api) {
    const t = $('#nt', el), pv = $('#npv', el); const up = () => { pv.textContent = S.note ? `“${S.note}”` : 'Your note shows here.'; pv.style.opacity = S.note ? 1 : .45; };
    up(); t.addEventListener('input', () => { S.note = t.value; up(); });
    el.addEventListener('click', e => { const b = e.target.closest('[data-nt]'); if (!b) return; t.value = S.note = b.dataset.nt; up(); pv.animate([{ opacity: .2, transform: 'translateY(4px)' }, { opacity: 1, transform: 'none' }], { duration: 350 }); api.haptic('tick'); });
  } },

{ id: 'plan', ch: 5, now: '33-plan', kind: 'Scene', why: 'def', name: 'Your plan',
  notes: ['First the person’s own answers appear one at a time and turn into rules (“In bed by 23:00 → Quiet 22:30–07:00”), about 5 s, tap to skip. Honest: no fake “calculating”, only their answers and what each one sets.', 'Then the plan opens: a big “about N hours a week back” counts up (an estimate from their last 7 days, labelled as one), and the rows rise in one by one: adult content, every app with its mix (blocked apps in red), quiet hours, what they will do instead, their note.', 'The letter is gone. The plan is now one card you can see at a glance: a 24-hour strip with the quiet night in it, then one row per rule (adult content, each app with its mix, the note). Few words, each row taps back to its step.', 'From the rival research (2 Dec): a plan lands harder with one real date in it. The date here is plain arithmetic, 30 clean days from the day the seed was planted, and it is worded as the earliest it can happen, not a promise. Also fixed: “hours a week back” and “minutes a day back” were shown even when the person had only guessed; they now appear only when real usage was shared.', '“Make it live” turns it on in front of the person: rows light up gold one by one with a tick and a haptic, the strip fills, then the page moves on.'],
  html: () => {
    const apps = [...S.apps];
    const [q0, q1] = S.quiet, qlen = (q1 - q0 + 1440) % 1440;
    /* the strip runs noon to noon, so a night that crosses midnight is one band in the middle */
    const X = m => ((m - 720 + 1440) % 1440) / 14.4, qs = X(q0), qw = qlen / 14.4;
    const strip = `<i style="position:absolute;top:0;bottom:0;left:${qs}%;width:${qw}%;background:linear-gradient(90deg,#2b3a6b,#4b4a80 45%,#6d5a8a 75%,#e7c684);border-radius:6px;box-shadow:0 0 14px rgba(109,90,138,.45)"></i>
      <span style="position:absolute;top:50%;left:${qs}%;width:18px;height:18px;margin:-9px 0 0 -9px;border-radius:50%;background:#141a33;box-shadow:inset 0 0 0 1.5px #9fb2ff;display:grid;place-items:center"><svg viewBox="-8 -8 16 16" width="10" height="10"><path d="M4.5 3.5A6.5 6.5 0 0 1-3.2-5.2 6.5 6.5 0 1 0 4.5 3.5z" fill="#dfe6ff"/></svg></span>
      <span style="position:absolute;top:50%;left:${qs + qw}%;width:18px;height:18px;margin:-9px 0 0 -9px;border-radius:50%;background:#2a2010;box-shadow:inset 0 0 0 1.5px #f0d498;display:grid;place-items:center"><i style="width:7px;height:7px;border-radius:50%;background:#f6d77f;box-shadow:0 0 6px #f6d77f"></i></span>`;
    const row = (go, ico, title, sub) => `<button class="prow" data-go="${go}" style="display:flex;align-items:center;gap:12px;padding:11px 14px;width:100%;text-align:left;border-top:1px solid var(--edge);opacity:0;transform:translateY(12px);transition:opacity .5s,transform .6s cubic-bezier(.2,.8,.2,1),background .3s">${ico}<span style="flex:1;min-width:0"><b style="font:500 15px var(--sans);display:block">${title}</b><span class="fine" style="font-size:12.5px">${sub}</span></span><i class="ptick" style="width:22px;height:22px;border-radius:50%;flex:none;box-shadow:inset 0 0 0 1.5px rgba(255,255,255,.14);transition:all .3s"></i></button>`;
    const wk = Math.round(apps.reduce((t, n) => t + savedMin(n), 0) * 7 / 60), ins = [...S.instead][0], it = ins && INSTEAD.find(x => x[0] === ins);
    return `<div class="r" style="flex:1;display:flex;flex-direction:column;min-height:0;position:relative">
      <div id="pbuild" style="position:absolute;inset:0;z-index:4;display:flex;flex-direction:column;justify-content:center;background:var(--page);transition:opacity .6s">
        <p class="fine" style="letter-spacing:.14em;text-transform:uppercase;color:var(--gold);text-align:center">Your answers</p>
        <h3 class="t c" style="margin-top:6px;font-size:28px">Putting it together${S.name ? ', ' + S.name : ''}.</h3>
        <div style="display:flex;flex-direction:column;gap:10px;margin-top:22px">${planSteps().map(([o, from, to]) => `<div class="pb" style="display:flex;align-items:center;gap:12px;opacity:0;transform:translateY(14px);transition:opacity .55s cubic-bezier(.2,.8,.2,1),transform .55s cubic-bezier(.2,.8,.2,1)">${glyph(o, 40)}<div style="flex:1;min-width:0"><p style="font-size:13px;color:var(--ink3)">${from}</p><p class="pto" style="font:400 17px/1.25 var(--serif);color:var(--gold2);opacity:0;transform:translateX(-8px);transition:opacity .45s .35s,transform .45s .35s">→ ${to}</p></div></div>`).join('')}</div>
        <p class="fine" style="text-align:center;margin-top:24px">Tap to skip</p></div>
      <h3 class="t" style="margin-top:22px">${S.name ? S.name + ', here’s' : 'Here’s'} your <em>plan</em>.</h3>
      <div style="display:${S.usageOk ? 'flex' : 'none'};align-items:baseline;gap:8px;margin-top:6px"><b id="pwk" style="font:300 44px var(--serif);color:var(--gold2);font-variant-numeric:tabular-nums">0</b><span style="font-size:14px;color:var(--ink2)">hours a week back, about</span></div>
      ${S.usageOk ? '<p class="fine" style="font-size:11.5px">Estimated from your last 7 days.</p>' : ''}
      <p style="font:400 15px/1.3 var(--serif);margin-top:8px;display:flex;gap:9px;align-items:center">${T('pine', 30)}<span>Your first great tree can stand on <span style="color:var(--gold2)">${dLong(greatDay())}</span>.</span></p>
      <div style="flex:1;min-height:0;overflow:auto;scrollbar-width:none;margin-top:10px"><div class="lit" style="overflow:hidden">
        <div style="padding:14px 14px 12px">
          <div style="display:flex;justify-content:space-between;font-size:11px;color:var(--ink3);margin:0 2px"><span>12</span><span>18</span><span>00</span><span>06</span><span>12</span></div>
          <div style="position:relative;height:12px;border-radius:6px;background:#1f1f24;margin:7px 9px 0"><div id="pstrip" style="position:absolute;inset:0;clip-path:inset(0 100% 0 0);transition:clip-path 1.4s cubic-bezier(.4,0,.2,1)">${strip}</div><i style="position:absolute;top:-3px;bottom:-3px;width:2px;left:${X(21 * 60 + 40)}%;background:#fff;border-radius:1px"></i></div>
          <p style="font:400 15px var(--serif);margin-top:8px;color:var(--gold2)">Quiet ${fmt(q0)}–${fmt(q1)}${S.sleepSet ? ` · asleep by ${fmt(S.bed)}` : ''}</p></div>
        ${row('switches', glyph('adult', 34), 'Adult content', (n => n === 3 ? 'Closed everywhere, always' : n ? n + ' of 3 switches on · tap to finish' : '<span style="color:#ff7a6e">Not closed yet · tap to turn on</span>')([S.sw.sites, S.sw.apps, S.sw.words].filter(Boolean).length))}
        ${apps.map(n => (S.sort || {})[n] === 'block' ? row('sort', APPICON[n] ? appIc(n, 34) : glyph('lock', 34), n, '<span style="color:#ff7a6e">Blocked</span>') : row('firm', APPICON[n] ? appIc(n, 34) : glyph('appplay', 34), n, firmSummary(n) + (S.usageOk && savedMin(n) ? ` · <span style="color:var(--gold2)">${savedMin(n)} m a day back</span>` : ''))).join('')}
        ${row('quiet', glyph('moon', 34), 'Quiet hours', `Feeds sleep ${fmt(q0)}–${fmt(q1)}`)}
        ${ins ? row('instead', glyph(it ? it[1] : (S.ownIcon || {})[ins] || 'pencil', 34), 'Instead', ins) : ''}
        ${S.note ? row('note', glyph('notebook', 34), 'Your note', `“${S.note}”`) : ''}
      </div></div>
      <p class="fine" style="text-align:center;margin-top:8px">Tap a row to change it.</p>
      ${F({ label: 'Make it live', act: 'live' })}</div>`;
  },
  mount(el, api) {
    const pb = $('#pbuild', el), lines = $$('.pb', el), wk = Math.round([...S.apps].reduce((t, n) => t + savedMin(n), 0) * 7 / 60);
    let opened = false;
    const open = () => {
      if (opened) return; opened = true; pb.style.opacity = 0; api.after(() => pb.remove(), 600);
      api.after(() => { $('#pstrip', el).style.clipPath = 'inset(0 0 0 0)'; }, 300);
      $$('.prow', el).forEach((r, i) => api.after(() => { r.style.opacity = 1; r.style.transform = 'none'; api.haptic('tick'); }, 500 + i * 220));
      const t0 = performance.now(), n = $('#pwk', el); const tick = () => { const p = Math.min(1, (performance.now() - t0) / 1400); n.textContent = Math.round(wk * (1 - Math.pow(1 - p, 3))); if (p < 1) api.raf(tick); }; api.after(() => api.raf(tick), 400);
    };
    if (S.planSeen || !lines.length) { pb.remove(); open(); }
    else {
      lines.forEach((l, i) => api.after(() => { l.style.opacity = 1; l.style.transform = 'none'; $('.pto', l).style.opacity = 1; $('.pto', l).style.transform = 'none'; api.haptic('tick'); }, 400 + i * 900));
      S.planSeen = true; api.after(open, 400 + lines.length * 900 + 900);
      pb.addEventListener('click', open);
    }
    el.addEventListener('click', e => {
      if (!e.target.closest('[data-act="live"]')) return;
      const b = $('#cta', el); if (b.dataset.done) return; b.dataset.done = 1; b.disabled = true; b.textContent = 'Turning it on…';
      $$('.prow', el).forEach((r, i) => api.after(() => {
        const t = $('.ptick', r); t.style.background = 'var(--gold) url("data:image/svg+xml,%3Csvg xmlns=%27http://www.w3.org/2000/svg%27 viewBox=%270 0 24 24%27%3E%3Cpath d=%27M6 12.5l4 4 8-9%27 fill=%27none%27 stroke=%27%231c1404%27 stroke-width=%272.6%27 stroke-linecap=%27round%27 stroke-linejoin=%27round%27/%3E%3C/svg%3E") center/14px no-repeat'; t.style.boxShadow = '0 0 12px rgba(231,198,132,.7)';
        r.style.background = 'rgba(231,198,132,.07)'; api.haptic('tick');
      }, 250 + i * 380));
      const n = $$('.prow', el).length;
      api.after(() => { b.textContent = 'It’s live'; b.disabled = false; api.haptic('firm'); react('You’re unlured. Your plan is on.'); }, 350 + n * 380);
      api.after(() => api.next(), 1500 + n * 380);
    });
  } },

{ id: 'notify', ch: 5, now: '34-notify', kind: 'Setup', why: 'notify', name: 'Notifications',
  notes: ['Far fewer words: a big gold bell that rings gently, one question, and the three kinds as icons with two or three words each.', 'Tapping Allow shows the phone’s own permission prompt (Android or iPhone style), so it feels real; the answer gets a short reaction.', '“Never ads or guilt” stays as the one promise.', 'From Tim Gabe’s videos: reminders work while they fire but get in the way of a habit forming on its own; a habit tied to something already automatic lasts. So there is one nudge a day and the person picks the routine it follows. The promise now names the thing other apps do: no “streak in danger”.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column;text-align:center">
    <div class="sp"></div>
    <div style="position:relative;width:150px;height:150px;margin:0 auto;display:grid;place-items:center">
      <div style="position:absolute;inset:0;border-radius:50%;background:radial-gradient(closest-side,rgba(231,198,132,.25),transparent);animation:glowB 3.5s ease-in-out infinite"></div>
      <div style="transform-origin:50% 12%;animation:bellring 3.2s ease-in-out infinite">${glyph('bell', 96)}</div></div>
    <h3 class="t" style="margin-top:18px">Can we <em>nudge</em> you?</h3>
    <div style="display:flex;justify-content:center;gap:12px;margin-top:22px">${[['moon', 'Bedtime'], ['sprout', 'Milestones'], ['shield', 'If it stops']].map(([o, t]) => `<div style="width:92px;display:flex;flex-direction:column;align-items:center;gap:8px">${glyph(o, 48)}<span style="font-size:13px;color:var(--ink2)">${t}</span></div>`).join('')}</div>
    <p class="fine" style="margin-top:18px">One nudge a day, right after</p>
    <div style="display:flex;flex-wrap:wrap;justify-content:center;gap:8px;margin-top:8px">${['brushing my teeth', 'plugging in my phone', 'getting into bed'].map(c => `<button class="chip ${(S.cue || 'brushing my teeth') === c ? 'sel' : ''}" data-cue="${c}">${c}</button>`).join('')}</div>
    <p class="fine" style="margin-top:14px">Never “streak in danger”, ads or guilt.</p>
    <div class="sp"></div>
    <style>@keyframes bellring{0%,60%,100%{transform:rotate(0)}64%{transform:rotate(14deg)}70%{transform:rotate(-12deg)}76%{transform:rotate(8deg)}82%{transform:rotate(-5deg)}88%{transform:rotate(2deg)}}</style>
    ${F({ label: 'Allow', act: 'perm', quiet: 'Not now' })}
    <div id="perm" hidden style="position:absolute;inset:-100px -24px -34px;background:rgba(0,0,0,.55);display:grid;place-items:end center;padding:0 16px 40px;z-index:30;text-align:left">
      ${PLAT === 'and' ? `<div style="width:100%;border-radius:26px;background:#2a2b2f;padding:22px 22px 14px;animation:rise .35s ease both"><div style="display:grid;place-items:center">${glyph('bell', 36)}</div><p style="font:400 18px/1.35 var(--sans);text-align:center;margin-top:12px;color:#eee">Allow <b>Unlure</b> to send you notifications?</p>
        <button data-pa="1" style="display:block;width:100%;margin-top:16px;padding:12px;border-radius:99px;background:#d9c08a;color:#1c1404;font:600 15px var(--sans)">Allow</button><button data-pa="0" style="display:block;width:100%;margin-top:6px;padding:12px;border-radius:99px;color:#d9c08a;font:600 15px var(--sans)">Don’t allow</button></div>`
      : `<div style="width:270px;margin:0 auto 200px;border-radius:14px;background:rgba(40,40,44,.96);overflow:hidden;animation:rise .3s ease both;text-align:center"><p style="font:600 15px/1.3 -apple-system,var(--sans);padding:18px 16px 4px;color:#fff">“Unlure” Would Like to Send You Notifications</p><p style="font-size:12.5px;padding:0 16px 16px;color:rgba(255,255,255,.75)">Bedtime, milestones, and if protection stops.</p>
        <div style="display:flex;border-top:1px solid rgba(255,255,255,.15)"><button data-pa="0" style="flex:1;padding:12px;color:#5aa2ff;font:400 16px -apple-system,var(--sans);border-right:1px solid rgba(255,255,255,.15)">Don’t Allow</button><button data-pa="1" style="flex:1;padding:12px;color:#5aa2ff;font:600 16px -apple-system,var(--sans)">Allow</button></div></div>`}
    </div></div>`,
  mount(el, api) {
    el.addEventListener('click', e => {
      const cu = e.target.closest('[data-cue]'); if (cu) { S.cue = cu.dataset.cue; $$('[data-cue]', el).forEach(x => x.classList.toggle('sel', x === cu)); api.haptic('tick'); return; }
      if (e.target.closest('[data-act="perm"]')) { $('#perm', el).hidden = false; return; }
      const b = e.target.closest('[data-pa]'); if (!b) return;
      $('#perm', el).hidden = true;
      if (b.dataset.pa === '1') { react('We’ll keep it gentle.'); api.haptic('firm'); api.after(() => api.next(), 1000); }
      else { react('No problem. Change it any time.'); api.after(() => api.next(), 1000); }
    });
  } },

{ id: 'test', ch: 4, now: '35-test', kind: 'Scene', why: 'test', name: 'Try it for real',
  notes: ['The app is theirs: the most used of the apps they picked (from the last 7 days), with the reason under it; the other picked apps are chips to switch.', 'Tap Open: the app really opens, Unlure’s pause screen comes up, and when it closes Unlure brings the person straight back here by itself. No “come back” step.', 'Then the page says it worked, with a tick, and moves on.'],
  html: () => {
    const picked = S.apps.size ? [...S.apps] : ['YouTube'];
    const byUse = picked.slice().sort((x, y) => ((APPUSE.find(a => a[0] === y) || [0, 0])[1]) - ((APPUSE.find(a => a[0] === x) || [0, 0])[1]));
    if (!S.testApp || !picked.includes(S.testApp)) S.testApp = byUse[0];
    const u = APPUSE.find(a => a[0] === S.testApp), top = S.testApp === byUse[0];
    return `<div class="r" style="flex:1;display:flex;flex-direction:column;text-align:center">
    <div class="sp"></div>
    <div id="tring" style="width:150px;height:150px;margin:0 auto;border-radius:50%;display:grid;place-items:center;background:radial-gradient(circle,rgba(231,198,132,.16),transparent 70%);box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.35);transition:all .5s">${appIc(S.testApp, 96)}</div>
    <h3 class="t" style="margin-top:22px" id="tt2">Go on. Open <em>${S.testApp}</em>.</h3>
    <p class="s c" id="tb2">${u ? `${top ? 'Your most used' : 'You use it'}: ${u[1] >= 60 ? Math.floor(u[1] / 60) + ' h ' + u[1] % 60 + ' m' : u[1] + ' m'} a day.` : 'See it for real.'}</p>
    ${picked.length > 1 ? `<div class="chips" style="justify-content:center;margin-top:14px" id="tpick">${picked.map(n => `<button class="chip ${n === S.testApp ? 'sel' : ''}" data-tp="${n}" style="display:flex;align-items:center;gap:6px;padding:6px 11px 6px 7px;font-size:12.5px"><span style="width:18px;height:18px;display:block">${APPICON[n]}</span>${n}</button>`).join('')}</div>` : ''}
    <div class="sp"></div>${F({ label: 'Open ' + S.testApp, act: 'open', quiet: 'I believe you · skip' })}</div>`;
  },
  mount(el, api) {
    el.addEventListener('click', e => {
      const tp = e.target.closest('[data-tp]'); if (tp) { S.testApp = tp.dataset.tp; api.haptic('tick'); api.redraw(); return; }
      if (!e.target.closest('[data-act="open"]')) return; const b = $('#cta', el); if (b.dataset.state) { api.next(); return; }
      const n = S.testApp, splash = `<div style="height:100%;display:grid;place-items:center;background:${n === 'TikTok' || n === 'X' ? '#000' : n === 'Snapchat' ? '#fffc00' : '#fff'}"><span style="width:84px;height:84px;display:block;animation:pop .4s">${APPICON[n]}</span></div>`;
      const pause = PLAT === 'and' ? `<div style="height:100%;position:relative;container-type:inline-size"><img src="real/and-wait.webp" alt="" style="width:100%;height:100%;object-fit:cover;display:block">${waitPatch(n)}</div>` : iShield(SF_PAUSE, 'Is this important?', n, 'Close', 'Pause first');
      trip(api, [[splash, 900], [pause, 2600]], () => {
        b.dataset.state = 1; b.textContent = 'Next'; $('#tt2', el).innerHTML = 'That’s it. <em>It works.</em>'; $('#tb2', el).textContent = `${n} paused, and you came straight back.`;
        $('#tring', el).style.boxShadow = 'inset 0 0 0 2px var(--gold),0 0 40px rgba(231,198,132,.35)'; $('#tpick', el)?.remove(); api.haptic('firm'); react('Nice. That’s the pause.');
      });
    });
  } },

{ id: 'hold', ch: 4, now: '36-hold', kind: 'Scene', why: 'hold', name: 'Your pledge',
  notes: ['Deeper pass (version 116): signing took a three-second hold and drained fast if the finger slipped. It is two seconds now and drains half as fast.', 'From Tim Gabe’s videos: the habit or promise at the heart of a product deserves one small moment only it could have; his example is a signature landing on a record the moment it is sealed. The pledge now ends with the person’s own name written as a signature under it.', 'Why this screen: a promise you sign yourself is kept more often than rules you were given (commitment). So it is the last step before the plan goes live, and it is built from the person’s own answers, not generic lines: their most used app, adult content if they picked it, their bedtime, what they will do instead.', 'Signed by holding: the ring fills gold in 3 s and the seed jar becomes a sprout, “Signed, Sam.” Only this phone sees it; it is shown again on hard days.', 'At the end the jar becomes a sprout under glass with a firm haptic and “Your seed is planted.”', 'Skip stays quiet at the bottom; it locks nothing.'],
  html: () => `<div style="flex:1;display:flex;flex-direction:column">
    <h3 class="t" style="margin-top:24px">${S.name ? S.name + ', your' : 'Your'} <em>promise</em> to yourself.</h3>
    <p class="s" style="margin-top:6px">Hold to sign it. Only you see it.</p>
    <div style="margin-top:12px;display:flex;flex-direction:column;gap:4px">${pledges().map(p => `<p style="font:400 19px/1.35 var(--serif);display:flex;gap:12px;padding:5px 0"><i style="width:6px;height:6px;border-radius:50%;background:var(--gold);margin-top:11px;flex:none"></i>${p}</p>`).join('')}</div>
    <button id="hr" style="position:relative;width:236px;height:236px;margin:18px auto 0;touch-action:none;display:block" aria-label="Press and hold to plant">
      <svg viewBox="0 0 236 236" style="position:absolute;inset:0"><circle cx="118" cy="118" r="112" fill="none" stroke="rgba(255,255,255,.07)" stroke-width="4"/><circle id="hc" cx="118" cy="118" r="112" fill="none" stroke="#e7c684" stroke-width="4" stroke-linecap="round" stroke-dasharray="704" stroke-dashoffset="704" transform="rotate(-90 118 118)" style="filter:drop-shadow(0 0 6px #e7c684)"/></svg>
      <div id="hj0" style="position:absolute;inset:16px;transition:opacity .8s">${J('seed', 204)}</div><div id="hj1" style="position:absolute;inset:16px;opacity:0;transition:opacity .8s">${J('sapling', 204)}</div></button>
    <p id="hl" style="text-align:center;font:500 15px var(--sans);margin-top:12px">Press and hold to sign</p>
    <div class="sp"></div><div class="foot"><button class="quiet" data-next style="font-size:13.5px;color:var(--ink3)">Skip, I’ll just start</button></div></div>`,
  mount(el, api) {
    let p = 0, held = false, done = false; const c = $('#hc', el), l = $('#hl', el), b = $('#hr', el);
    api.every(() => { if (done) return; p = held ? Math.min(1, p + 16 / 2000) : Math.max(0, p - .02); c.style.strokeDashoffset = 704 * (1 - p);
      if (p >= 1) { done = true; $('#hj0', el).style.opacity = 0; $('#hj1', el).style.opacity = 1; l.innerHTML = `<span style="display:inline-block;font:italic 400 30px/1 var(--serif);color:var(--gold2);border-bottom:1px solid rgba(231,198,132,.5);padding:0 14px 4px;animation:pop .6s">${S.name || 'Signed'}</span><br><span class="fine" style="display:inline-block;margin-top:8px">Signed today.</span>`; api.haptic('firm'); api.after(() => api.next(), 1600); } }, 16);
    b.addEventListener('pointerdown', e => { e.preventDefault(); held = true; l.textContent = 'Keep holding…'; });
    const up = () => { held = false; if (!done) l.textContent = 'Press and hold to sign'; }; b.addEventListener('pointerup', up); b.addEventListener('pointerleave', up);
  } },

{ id: 'done', ch: 4, now: '37-done', kind: 'Scene', why: 'def', name: 'Plant your first tree',
  notes: ['The chosen tree stands large in the lamp light and changes as you pick Oak, Pine or Olive.', 'Day end and evening question become two quiet lines, not cards.', 'From Tim Gabe’s videos: the setup should end on a designed last moment and hand the person something already begun. The ending now leads to “Your first day”.', 'After “Plant it”: a short ending with the name. A gold hook hangs, falls away, and “Unlure / You’re unlured, Sam. / Your first tree is growing.” Then the Plus offer, unchanged, then Today.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <div style="height:200px;position:relative;margin-top:8px"><div style="position:absolute;left:50%;bottom:0;width:240px;height:40px;margin-left:-120px;border-radius:50%;background:radial-gradient(closest-side,rgba(231,198,132,.25),transparent)"></div><div id="bigtree" style="position:absolute;inset:0;display:grid;place-items:end center;transition:opacity .3s">${T(S.tree, 190)}</div></div>
    <h3 class="t c" style="margin-top:10px">Plant your first tree</h3><p class="s c" style="margin-top:6px">It grows today.</p>
    <div style="display:flex;gap:8px;margin-top:18px">${['oak', 'pine', 'olive'].map(t => `<button class="tile lit ${S.tree === t ? 'sel' : ''}" data-tree="${t}" style="min-height:0;flex:1;align-items:center;padding:12px 6px;gap:4px">${T(t, 60)}<b style="font-size:14px;text-transform:capitalize">${t}</b></button>`).join('')}</div>
    
    <div style="margin-top:10px">${[['My day ends at', S.sleepSet ? fmt(S.bed) : 'midnight'], ['Evening question', 'every day']].map(([a, b]) => `<div style="display:flex;justify-content:space-between;padding:12px 2px;border-bottom:1px solid var(--edge);font-size:14.5px">${a}<span style="color:var(--gold2)">${b}</span></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Plant it', act: 'finish' })}</div>`,
  mount(el, api) {
    el.addEventListener('click', e => {
      const b = e.target.closest('[data-tree]'); if (b) { S.tree = b.dataset.tree; $$('[data-tree]', el).forEach(x => x.classList.toggle('sel', x === b)); const bt = $('#bigtree', el); bt.style.opacity = 0; api.after(() => { bt.innerHTML = T(S.tree, 190); bt.style.opacity = 1; }, 250); api.haptic('tick'); return; }
      if (e.target.closest('[data-act="finish"]')) { api.haptic('firm'); $('#cta', el).disabled = true; $('#cta', el).textContent = 'Planted';
        const f = document.createElement('div'); f.style.cssText = 'position:absolute;inset:0;z-index:50;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;background:radial-gradient(60% 45% at 50% 42%,rgba(231,198,132,.2),transparent 70%),#09090a;opacity:0;transition:opacity .8s;border-radius:inherit';
        f.innerHTML = `<div style="position:relative;width:70px;height:120px">${HOOK(46, '#e7c684')}</div><p style="font:500 12px var(--sans);letter-spacing:.42em;text-transform:uppercase;color:var(--gold);margin-top:18px;padding-left:.42em">Unlure</p><h3 class="t" style="font-size:40px;margin-top:10px">You’re <em>unlured</em>${S.name ? ', ' + S.name : ''}.</h3><p class="s" style="margin-top:10px">Your first tree is growing.</p><p class="fine" style="margin-top:28px">Next: your first day</p>`;
        $('#phone').append(f); api.onLeave(() => f.remove()); requestAnimationFrame(() => f.style.opacity = 1);
        const hk = f.querySelector('svg'); api.after(() => { hk.animate([{ transform: 'none' }, { transform: 'rotate(-18deg)', offset: .25 }, { transform: 'translateY(160px) rotate(40deg)', opacity: 0 }], { duration: 1100, easing: 'cubic-bezier(.5,0,.8,.5)', fill: 'forwards' }); api.haptic('firm'); }, 900); api.after(() => api.next(), 3600); }
    });
  } },
{ id: 'firstday', ch: 5, now: null, kind: 'Scene', bare: true, why: 'def', name: 'Your first day',
  notes: ['New page after the first tree. Four small things for day one, and the ones already done in setup arrive ticked.', 'From Tim Gabe’s videos: when progress has visibly begun, people want to finish it, and a nearly closed shape pulls harder than points. The ticks are true: they come from what was switched on in setup, never invented.', 'The Plus offer comes after this page, then Today.'],
  html: () => { const items = [['sprout', 'Plant your seed', 'Done.', true], ['adult', 'Close adult content', S.sw.sites && S.sw.apps && S.sw.words ? 'All three switches are on.' : (n => n === 1 ? 'One switch is still off.' : n + ' switches are still off.')(3 - [S.sw.sites, S.sw.apps, S.sw.words].filter(Boolean).length), S.sw.sites && S.sw.apps && S.sw.words], ['hourglass', 'Pause one app', S.apps.size ? [...S.apps][0] + ' waits for a breath.' : 'Pick one in Protect.', S.apps.size > 0], ['moon', 'Seal tonight', 'Right after ' + (S.cue || 'brushing my teeth') + '.', false]]; const n = items.filter(x => x[3]).length;
    return `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <p class="c" style="font:500 12px var(--sans);letter-spacing:.32em;text-transform:uppercase;color:var(--ink3);margin-top:34px;text-align:center">Day 1</p>
    <h3 class="t c" style="margin-top:10px">Four small things <em>today</em>.</h3>
    <div style="height:3px;border-radius:2px;background:rgba(255,255,255,.1);margin-top:22px;overflow:hidden"><i id="fdb" style="display:block;height:100%;width:0;background:var(--gold);transition:width 1s .3s"></i></div><p class="fine" style="margin-top:8px;text-align:center">${n} of 4 already done</p>
    <div class="lit" style="margin-top:14px">${items.map(([o, b, s2, on], i) => `<div style="display:flex;gap:13px;align-items:center;padding:13px 15px;${i ? 'border-top:1px solid var(--edge)' : ''}"><div style="width:42px;flex:none">${O(o, 42)}</div><div style="flex:1"><b style="font:500 15.5px var(--sans);${on ? 'color:var(--gold2)' : ''}">${b}</b><p class="fine" style="font-size:12.5px">${s2}</p></div><i style="width:22px;height:22px;border-radius:50%;flex:none;display:grid;place-items:center;font:600 12px var(--sans);color:#1c1404;${on ? 'background:#e7c684' : 'box-shadow:inset 0 0 0 1.5px rgba(255,255,255,.2)'}">${on ? '✓' : ''}</i></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Continue' })}</div>`.replace('id="fdb" style="', `id="fdb" data-w="${n * 25}" style="`); },
  mount(el, api) { api.after(() => { const b = $('#fdb', el); b.style.width = b.dataset.w + '%'; }, 80); } },
{ id: 'plus', ch: 5, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The Plus offer',
  notes: ['Every-page pass (version 113): this was the only big page with no object on it. A brass key now stands at the top in the same light as the other pages.', 'A proposal for the layout of the Plus offer at the end of setup. What is sold and the prices are not decided here; the price line is a placeholder.', 'From Tim Gabe’s videos: structure moves more than price. One plan leads and the other is one tap away; the trial is laid out day by day; nothing is blurred or held hostage. He reports gains from exactly these moves with the price unchanged (his numbers, not checked).', 'From Tim Gabe’s videos: a paywall is a trust screen: say “no payment due now”, when the charge comes, and how to cancel.', 'Unlure’s own rule stays on the page: blocking adult content is free, for good.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">
    <p class="c" style="font:500 12px var(--sans);letter-spacing:.32em;text-transform:uppercase;color:var(--gold);margin-top:30px;text-align:center">Unlure Plus</p>
    <div style="display:grid;place-items:center;margin-top:6px">${STAGE(O('key', 96), 70, 4)}</div>
    <h3 class="t c" style="margin-top:10px">More rules, <em>when you want them</em>.</h3>
    <p class="s c" style="margin-top:6px">Blocking adult content is free, for good.</p>
    <div class="lit" style="margin-top:18px;padding:14px 15px;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.7)"><div style="display:flex;align-items:center;gap:10px"><div style="flex:1"><b style="font:500 16px var(--sans)" id="pln">Yearly</b><p class="fine" style="font-size:12.5px">7 days free · price set at launch</p></div><button class="chip" id="plsw">Monthly instead</button></div></div>
    <div class="lit" style="margin-top:10px;padding:14px 15px">${[['Today', 'Every Plus rule opens. No payment due now.'], ['Day 5', 'We remind you, once.'], ['Day 7', 'The first charge, unless you cancelled.']].map(([a, b], i) => `<div style="display:flex;gap:12px;${i ? 'margin-top:12px' : ''}"><i style="width:11px;height:11px;border-radius:50%;background:var(--gold);margin-top:5px;flex:none;box-shadow:0 0 8px rgba(231,198,132,.6)"></i><div><b style="font:500 14.5px var(--sans)">${a}</b><p class="fine" style="font-size:12.5px">${b}</p></div></div>`).join('')}</div>
    <div class="sp"></div>${F({ label: 'Try Plus free for 7 days', quiet: 'Not now', fine: '<p class="fine" style="text-align:center">Cancel in two taps in your store account.</p>' })}</div>`,
  mount(el, api) { $('#plsw', el).onclick = e => { const y = $('#pln', el).textContent === 'Yearly'; $('#pln', el).textContent = y ? 'Monthly' : 'Yearly'; e.currentTarget.textContent = y ? 'Yearly instead' : 'Monthly instead'; api.haptic('tick'); };
  } }
];


/* ---------- Part 6 · After setup: the first days, from the same videos ---------- */
const HOLD = (id, label) => `<button id="${id}" aria-label="Press and hold" style="position:relative;width:96px;height:96px;border-radius:50%;margin:0 auto;display:block;background:radial-gradient(circle,#2a2316,#141210);box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.6),0 0 30px rgba(231,198,132,.15);font:500 13px var(--sans);color:var(--gold2);touch-action:none"><svg viewBox="0 0 110 110" style="position:absolute;inset:-7px;width:110px;height:110px;transform:rotate(-90deg)"><circle class="hp" cx="55" cy="55" r="52" fill="none" stroke="#e7c684" stroke-width="3" stroke-linecap="round" stroke-dasharray="327" stroke-dashoffset="327"/></svg>${label}</button>`;
function holdRun(el, api, id, ms, done) { const b = $('#' + id, el), c = $('.hp', b); let p = 0, held = false, fin = false;
  api.every(() => { if (fin) return; p = held ? Math.min(1, p + 16 / ms) : Math.max(0, p - .05); c.style.strokeDashoffset = 327 * (1 - p); if (p >= 1) { fin = true; api.haptic('firm'); done(b); } }, 16);
  b.addEventListener('pointerdown', e => { e.preventDefault(); held = true; }); const up = () => { held = false; }; b.addEventListener('pointerup', up); b.addEventListener('pointerleave', up); }
const EYE = t => `<p class="c" style="font:500 12px var(--sans);letter-spacing:.32em;text-transform:uppercase;color:var(--ink3);margin-top:34px;text-align:center">${t}</p>`;
const ROW = (img, b, s2, i, right = '') => `<div style="display:flex;gap:13px;align-items:center;padding:13px 15px;${i ? 'border-top:1px solid var(--edge)' : ''}"><div style="width:42px;flex:none">${img}</div><div style="flex:1"><b style="font:500 15px var(--sans)">${b}</b><p class="fine" style="font-size:12.5px">${s2}</p></div>${right}</div>`;
const PILL = (t, on) => `<span style="font:600 12px var(--sans);padding:5px 10px;border-radius:99px;white-space:nowrap;${on ? 'color:var(--gold2);background:rgba(231,198,132,.12)' : 'color:#e08a5c;background:rgba(224,138,92,.12)'}">${t}</span>`;
steps.push(
{ id: 'today', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'Today',
  notes: ['From the CleanPath recording (all 6 minutes watched, 3 Dec): its breathing is not a small ring: the whole screen becomes one soft flower that grows on “Inhale” and settles on “Exhale”, with one word in the corner and a stop button. “One breath” on Today now does the same in our own look: tap it and the screen dims, a gold light opens for four seconds and settles for six, then the ring fills. Tap anywhere to stop. Refused from the same recording: the made-up “6.9K people also checked in today”, the “Tap to give 5 stars” sheet that interrupts a calm exercise, the sign-in wall after the price page, and affirmations about wealth that have nothing to do with the problem.', 'From the CleanPath recording (re-watched 3 Dec): after its setup, CleanPath walks the new person round its home screen: one thing lit, the rest blurred, one sentence, tap to go on. It is the clearest thing in its first minute. Today now does the same the first time it opens, in four stops (today’s tree, the three small things, what comes next, Help now), then gets out of the way and never comes back.', 'From CleanPath’s real screens (seen 3 Dec): its home screen always shows what comes next and how far away it is (“Dragon Ruby, 2 days away”, with a bar) and a clock that is alive (“00d 00h 01m”). Two things taken: under today’s four trees a thin bar says “Great tree in 18 days”, and the line at the top counts how long protection has been on, to the second. Unlike theirs, our clock counts protection, not a streak, so a hard day does not reset it.', 'Every-page pass (version 114): the lower half of Today was empty. It now shows what is still ahead today, from the person’s own setup: when the feeds go quiet, when to seal the day, and their own note for tonight.', 'The first tab after setup, as these ideas would shape it. It keeps the jar and tree of today’s app; this page shows only what changes.', 'From Tim Gabe’s videos: give the product a clock that moves whether or not the person is looking. The seed is a young tree at 1 pm and a full tree at 6 pm; tonight it is planted, or it dries.', 'From Tim Gabe’s videos: points, badges and leaderboards fail; a nearly closed ring works. Three rings, no score.', 'From Tim Gabe’s videos: feeling first, data second: the headline is a sentence, and Help now is the only gold on the screen.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column"><p class="c" id="tdeye" style="font:500 12px var(--sans);letter-spacing:.22em;text-transform:uppercase;color:var(--ink3);margin-top:34px;text-align:center;font-variant-numeric:tabular-nums">Day 12</p>
    <h3 class="t c" style="margin-top:10px">You have your <em>evening back</em>.</h3><p class="s c" style="margin-top:6px">1 h 10 m less in feeds than a usual Wednesday.</p>
    <div class="lit" style="margin-top:18px;padding:14px 8px 12px"><div style="display:grid;grid-template-columns:repeat(4,1fr);gap:4px;text-align:center;align-items:end">${[['sapling', '9 am seed', 44, 1], ['olive', '1 pm young', 56, 1], ['oak', '6 pm full', 70, 2], ['oak', 'Tonight', 70, 0]].map(([n, l, w, st]) => `<div style="opacity:${st ? 1 : .35}">${T(n, w).replace('display:block', 'display:block;margin:0 auto')}<p style="font-size:11px;margin-top:6px;color:${st === 2 ? 'var(--gold2)' : 'var(--ink3)'};font-weight:${st === 2 ? 600 : 400}">${l}</p></div>`).join('')}</div><div style="display:flex;align-items:center;gap:10px;margin:12px 8px 2px"><img src="art/tree-great.webp" width="30" height="28" alt=""><div style="flex:1"><div style="height:4px;border-radius:2px;background:rgba(255,255,255,.1);overflow:hidden"><i id="tdbar" style="display:block;height:100%;width:0;background:var(--gold);box-shadow:0 0 8px rgba(231,198,132,.7);transition:width 1.2s .3s cubic-bezier(.2,.8,.2,1)"></i></div></div><span style="font-size:12px;color:var(--ink2);white-space:nowrap">Great tree in <b style="color:var(--gold2)">18 days</b></span></div></div>
    <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:16px">${[['Morning look', 1], ['One breath', 0], ['Evening seal', 0]].map(([n, d]) => `<button data-ring="${n}" style="display:flex;flex-direction:column;align-items:center;gap:6px;font-size:12px;color:${d ? 'var(--gold2)' : 'var(--ink2)'}"><svg viewBox="0 0 54 54" width="54" height="54" style="transform:rotate(-90deg)"><circle cx="27" cy="27" r="22" fill="none" stroke="rgba(255,255,255,.1)" stroke-width="5"/><circle class="rg" cx="27" cy="27" r="22" fill="none" stroke="#e7c684" stroke-width="5" stroke-linecap="round" stroke-dasharray="138" stroke-dashoffset="${d ? 0 : 138}" style="transition:stroke-dashoffset .6s"/></svg>${n}</button>`).join('')}</div>
    <div class="lit" style="margin-top:16px">${ROW(O('moon', 42), 'Feeds go quiet at ' + fmt(S.quiet[0]), 'Seal today right after ' + (S.cue || 'brushing my teeth') + '.', 0)}${S.note ? ROW(O('notebook', 42), '“' + S.note.replace(/</g, '&lt;') + '”', 'Your note, for tonight.', 1) : ''}</div>
    <div class="sp"></div>${F({ label: 'Help now', fine: '<p class="fine" style="text-align:center">Help now opens the wave from setup.</p>' })}</div>`,
  mount(el, api) { api.after(() => { $('#tdbar', el).style.width = '40%'; }, 100);
    /* First visit: a short tour. One thing is lit, the rest dims, one line says what it is. Tap to go on. */
    if (!S.tourSeen) api.after(() => { if (!el.isConnected) return; S.tourSeen = true;
      const ph = $('#phone'), sc = +ph.dataset.scale || 1, pr = ph.getBoundingClientRect();
      const stops = [[$('.lit', el), 'Today’s tree', 'It grows through the day. Tonight it is planted.'], [$('[data-ring]', el).parentElement, 'Three small things', 'A morning look, one breath, the evening seal.'], [$('#tdbar', el).closest('div[style*="align-items:center"]'), 'What comes next', 'Thirty clean days grow a great tree.'], [$('#cta', el), 'Help now', 'One tap when an urge hits. It is always here.']];
      const ov = document.createElement('div'); ov.style.cssText = 'position:absolute;inset:0;z-index:45;cursor:pointer';
      ov.innerHTML = '<i id="tsp" style="position:absolute;border-radius:20px;box-shadow:0 0 0 2000px rgba(4,4,5,.88),0 0 0 1.5px rgba(231,198,132,.85),0 0 26px rgba(231,198,132,.35);transition:all .45s cubic-bezier(.2,.8,.2,1)"></i><div id="tcap" style="position:absolute;left:24px;right:24px;text-align:center;transition:top .45s cubic-bezier(.2,.8,.2,1),opacity .3s"><b style="display:block;font:400 22px var(--serif);color:var(--gold2)"></b><span style="display:block;font-size:14px;color:var(--ink);margin-top:4px"></span><span style="display:block;font-size:11.5px;color:var(--ink3);margin-top:10px;letter-spacing:.1em;text-transform:uppercase"></span></div>';
      ph.append(ov); api.onLeave(() => ov.remove()); let k = -1;
      const show = () => { k++; if (k >= stops.length) { ov.style.transition = 'opacity .35s'; ov.style.opacity = 0; setTimeout(() => ov.remove(), 360); react('That is all of Today.'); return; }
        const [node, t1, t2] = stops[k], r = node.getBoundingClientRect(), x = (r.left - pr.left) / sc - 8, y = (r.top - pr.top) / sc - 8, w = r.width / sc + 16, h = r.height / sc + 16, sp = $('#tsp', ov), cap = $('#tcap', ov);
        sp.style.left = x + 'px'; sp.style.top = y + 'px'; sp.style.width = w + 'px'; sp.style.height = h + 'px';
        cap.children[0].textContent = t1; cap.children[1].textContent = t2; cap.children[2].textContent = (k + 1) + ' of ' + stops.length + ' · tap to go on';
        cap.style.top = (y + h + 18 > 640 ? y - 96 : y + h + 18) + 'px'; api.haptic('tick'); };
      ov.addEventListener('click', e => { e.stopPropagation(); show(); }); show(); }, 900); const t0 = Date.now() - (11 * 86400 + 6 * 3600 + 14 * 60) * 1000, tick = () => { const sec = Math.floor((Date.now() - t0) / 1000), d = Math.floor(sec / 86400), h = Math.floor(sec % 86400 / 3600), m = Math.floor(sec % 3600 / 60), x = sec % 60, e2 = $('#tdeye', el); if (e2) e2.textContent = `Day 12 · protected ${d}d ${String(h).padStart(2, '0')}h ${String(m).padStart(2, '0')}m ${String(x).padStart(2, '0')}s`; }; tick(); api.every(tick, 1000);
    el.addEventListener('click', e => { const r = e.target.closest('[data-ring]'); if (!r) return; const c = $('.rg', r), on = c.style.strokeDashoffset === '0' || c.getAttribute('stroke-dashoffset') === '0' && !c.style.strokeDashoffset; if (!on && r.dataset.ring === 'One breath') { const ph = $('#phone'), ov = document.createElement('div'); ov.style.cssText = 'position:absolute;inset:0;z-index:46;background:rgba(4,4,5,.95);opacity:0;transition:opacity .4s;cursor:pointer;overflow:hidden';
        ov.innerHTML = '<div id="brb" style="position:absolute;left:50%;top:44%;width:0;height:0">' + [330, 250, 180, 118, 64].map((d, i) => `<i style="position:absolute;left:${-d / 2}px;top:${-d / 2}px;width:${d}px;height:${d}px;border-radius:50%;background:radial-gradient(circle,rgba(243,223,168,${.1 + i * .05}),rgba(231,198,132,${.05 + i * .03}) 62%,rgba(231,198,132,0) 72%)"></i>`).join('') + '</div><i id="brp" style="position:absolute;left:36%;right:36%;top:58px;height:4px;border-radius:2px;background:rgba(255,255,255,.12);overflow:hidden"><i style="display:block;height:100%;width:0;background:var(--gold)"></i></i><b id="brl" style="position:absolute;left:26px;bottom:44px;font:400 30px var(--serif);color:var(--gold2)">Breathe in</b><span style="position:absolute;right:26px;bottom:52px;font-size:12px;color:var(--ink3);letter-spacing:.1em;text-transform:uppercase">Tap to stop</span>';
        ph.append(ov); requestAnimationFrame(() => ov.style.opacity = 1); let done = false;
        const bl = $('#brb', ov), an = bl.animate([{ transform: 'scale(.3)', easing: 'cubic-bezier(.4,0,.3,1)' }, { transform: 'scale(1.25)', offset: .4, easing: 'cubic-bezier(.4,0,.3,1)' }, { transform: 'scale(.3)' }], { duration: 10000, fill: 'both' });
        $('#brp i', ov).animate([{ width: '0' }, { width: '100%' }], { duration: 10000, fill: 'both' });
        const t1 = setTimeout(() => { $('#brl', ov).textContent = 'Breathe out'; api.haptic('tick'); }, 4000);
        const close = ok => { if (done) return; done = true; clearTimeout(t1); an.cancel(); ov.style.opacity = 0; setTimeout(() => ov.remove(), 400); if (ok) { c.style.strokeDashoffset = 0; r.style.color = 'var(--gold2)'; api.haptic('firm'); react('One breath. Done.'); } };
        an.onfinish = () => close(true); ov.addEventListener('click', e2 => { e2.stopPropagation(); close(false); }); api.onLeave(() => ov.remove()); api.haptic('tick'); return; } c.style.strokeDashoffset = on ? 138 : 0; r.style.color = on ? 'var(--ink2)' : 'var(--gold2)'; api.haptic('tick'); }); } },
{ id: 'morning', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The morning tree',
  notes: ['The first look of the morning, the moment people come back for on their own.', 'From Tim Gabe’s videos: the same reward lands harder in three beats: a moment of looking forward, a reveal with weight, then something to keep. Hold to lift the glass, the tree appears, then one line.', 'From Tim Gabe’s videos: find the moment people already return for and make it the best screen in the product.', 'Which tree grew is a small surprise each morning; that part needs a rule for choosing the kind.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Good morning')}
    <h3 class="t c" style="margin-top:10px" id="mT">Last night’s tree <em>is waiting</em>.</h3>
    <div style="flex:1;display:grid;place-items:center;position:relative"><div id="mJ0" style="transition:opacity .8s,transform .8s">${STAGE(`<div class="float">${J('seed', 300)}</div>`, 130, 8)}</div><div id="mJ1" style="position:absolute;opacity:0;transition:opacity .9s,transform .9s;transform:scale(.8)">${T('cherry', 220)}</div></div>
    <div id="mH">${HOLD('mHold', 'Lift')}</div>
    <div class="lit" id="mA" hidden style="margin-top:8px">${ROW(T('cherry', 40), 'A cherry tree. Your first.', '11 trees stand in your forest.', 0)}</div>
    <div class="sp" style="flex:0 0 12px"></div>${F({ label: 'Start today’s seed', disabled: true })}</div>`,
  mount(el, api) { holdRun(el, api, 'mHold', 1800, () => { $('#mH', el).style.display = 'none'; $('#mJ0', el).style.opacity = 0; $('#mJ0', el).style.transform = 'translateY(-40px)'; const t = $('#mJ1', el); t.style.opacity = 1; t.style.transform = 'none'; $('#mT', el).innerHTML = 'Tree 11 <em>grew</em>.'; api.after(() => { $('#mA', el).hidden = false; api.cta('Start today’s seed', true); react('Your first cherry.'); }, 900); }); } },
{ id: 'seal', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The evening seal',
  notes: ['Each evening the day is sealed by holding the jar. It follows the routine chosen on the notifications page.', 'From Tim Gabe’s videos: the habit you want people back for deserves a small ritual built for your product’s own job. The gold seal is the same gold that mends a cracked glass.', 'From Tim Gabe’s videos: a habit tied to something already automatic lasts; reminders alone do not.', 'From Tim Gabe’s videos: people remember the end: the day closes on one calm line.', 'The seal as its own action is new: today the evening question does this job.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Tonight')}
    <h3 class="t c" style="margin-top:10px">Seal <em>today</em>.</h3><p class="s c" style="margin-top:6px">Right after ${S.cue || 'brushing my teeth'}.</p>
    <div style="flex:1;display:grid;place-items:center;position:relative"><div id="sJ0" style="transition:opacity .8s">${J('sapling', 250)}</div><div id="sJ1" style="position:absolute;opacity:0;transition:opacity .8s">${STAGE(`<div class="float">${J('gold', 280)}</div>`, 130, 10)}</div></div>
    <div id="sH">${HOLD('sHold', 'Hold')}</div>
    <p id="sL" style="text-align:center;font:400 19px/1.3 var(--serif);min-height:50px;margin-top:10px"></p>
    <div class="sp" style="flex:0 0 8px"></div>${F({ label: 'Good night', disabled: true })}</div>`,
  mount(el, api) { holdRun(el, api, 'sHold', 1800, () => { $('#sH', el).style.display = 'none'; $('#sJ0', el).style.opacity = 0; $('#sJ1', el).style.opacity = 1; $('#sL', el).innerHTML = '<span style="color:var(--gold2)">Sealed.</span> Tree 12 is planted.<br><span class="fine">The phone rests until ' + fmt(S.quiet[1]) + '.</span>'; api.cta('Good night', true); }); } },
{ id: 'slip', ch: 6, now: null, kind: 'Scene', bare: true, mood: 'bad', why: 'def', name: 'A hard day',
  notes: ['What the app shows after a slip. Calm, with a way forward.', 'From Tim Gabe’s videos: premium is proven in the worst moments: design them as carefully as the success screens.', 'From Tim Gabe’s videos: build for the person as they are; remove the red numbers and the broken-streak shame. Nothing here is red; the day’s tree dries and the forest stays.', 'The rest day needs the tree rule changed before it can be built.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Today was hard')}
    <h3 class="t c" style="margin-top:10px">One tree dried.<br><em>The forest stays.</em></h3>
    <div style="flex:1;display:grid;place-items:center">${T('dry', 170)}</div>
    <p class="s c">11 trees still stand. Nothing you grew is taken away.</p>
    <div class="lit" style="margin-top:14px">${ROW(T('sapling', 40), 'Use a rest day', '<span id="rdL">2 left this month. Your row of days continues.</span>', 0, '<button class="chip" id="rdB">Use</button>')}</div>
    <div class="sp" style="flex:0 0 12px"></div>${F({ label: 'Breathe with me' })}</div>`,
  mount(el, api) { $('#rdB', el).onclick = e => { e.stopPropagation(); e.currentTarget.textContent = 'Used'; e.currentTarget.classList.add('sel'); $('#rdL', el).textContent = '1 left this month. Your row of days continues.'; api.haptic('tick'); react('Your row continues.'); }; } },
{ id: 'left', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'One thing left',
  notes: ['Today when setup was left unfinished: the state is named and there is exactly one thing to do.', 'From Tim Gabe’s videos: people stay calm when the screen says what state they are in and what happens next, with progress shown, never a silent spinner.', 'From Tim Gabe’s videos: one main action per screen; the rest steps back.', 'The fix counts its own steps and says “Checked just now” only after a real check.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Today · day 1')}
    <h3 class="t c" style="margin-top:10px" id="lfT">One thing <em>left</em>.</h3>
    <div class="lit" style="margin-top:20px;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.6)" id="lfC">${ROW(O('globe', 42), 'Filter websites', '<span id="lfS">Off. Adult sites can still open in browsers.</span>', 0, `<span id="lfP">${PILL('Off', false)}</span>`)}</div>
    <div class="lit" style="margin-top:10px">${ROW(O('notebook', 42), 'Adult words in apps', 'On.', 0, PILL('On', true))}${ROW(O('phone', 42), 'See which app is open', 'On.', 1, PILL('On', true))}</div>
    <div class="sp"></div>${F({ label: 'Turn on the website filter', act: 'fix', quiet: 'Not now' })}</div>`,
  mount(el, api) { el.addEventListener('click', e => { const b = e.target.closest('[data-act="fix"]'); if (!b) return; if (b.dataset.ok) return api.next(); b.disabled = true;
      ['Starting · 1 of 3', 'Loading the list · 2 of 3', 'Testing a page · 3 of 3'].forEach((t, i) => api.after(() => { $('#lfS', el).textContent = t; }, i * 800));
      api.after(() => { $('#lfS', el).textContent = 'On. Checked just now.'; $('#lfP', el).innerHTML = PILL('On', true); $('#lfC', el).style.boxShadow = ''; $('#lfT', el).innerHTML = 'All three <em>are on</em>.'; b.disabled = false; b.dataset.ok = 1; b.textContent = 'Go to today'; api.haptic('firm'); react('Closed. One less door.'); }, 2500); }); } },
{ id: 'widget', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The widget',
  notes: ['The home-screen widget in two sizes. Nothing about adult content ever shows on it.', 'From Tim Gabe’s videos: a thing that changes on its own clock makes people check on it, without a notification.', 'From Tim Gabe’s videos: he credits one home-screen widget redesign with lifting a client’s day-7 retention by several points (his number, not checked), so the widget is designed as a first-class screen.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Home screen')}
    <h3 class="t c" style="margin-top:10px">Today, <em>at a glance</em>.</h3>
    <div style="flex:1;margin-top:18px;border-radius:26px;padding:16px;display:flex;flex-direction:column;gap:12px;justify-content:center;background:radial-gradient(120% 80% at 30% 0%,#2b3a33,#11161a 70%)">
      <div class="wg" style="width:128px;height:128px;border-radius:24px;background:rgba(9,9,10,.84);display:flex;flex-direction:column;align-items:center;justify-content:center;transition:box-shadow .4s"><div id="wI">${T('olive', 62)}</div><b id="wT" style="font:400 20px var(--serif);color:var(--gold2)">1 pm</b><span id="wS" style="font-size:12px;color:var(--ink2)">young tree</span></div>
      <div class="wg" style="border-radius:24px;background:rgba(9,9,10,.84);padding:12px;display:flex;gap:10px;align-items:center;transition:box-shadow .4s"><div id="wI2" style="flex:none">${T('olive', 62)}</div><div style="flex:1"><b id="wM" style="font:600 14.5px var(--sans)">Growing well</b><p id="wM2" style="font-size:12px;color:var(--ink2)">Seal tonight after ${S.cue || 'brushing my teeth'}.</p><div style="height:3px;border-radius:2px;background:rgba(255,255,255,.12);margin-top:8px;overflow:hidden"><i id="wB" style="display:block;height:100%;background:var(--gold)"></i></div></div></div></div>
    <p class="fine" style="margin-top:14px">Drag through the day</p>
    <input type="range" id="wR" min="7" max="23" step="1" value="13" style="width:100%;accent-color:#e7c684" aria-label="Time of day">
    <div class="sp" style="flex:0 0 10px"></div>${F({ label: 'Next' })}</div>`,
  mount(el, api) { const r = $('#wR', el); const f = () => { const h = +r.value, st = h < 11 ? ['sapling', 'seed', 'Planted this morning'] : h < 17 ? ['olive', 'young tree', 'Growing well'] : h < 22 ? ['oak', 'full tree', 'Nearly there'] : ['oak', 'sealed', 'Sealed. Tree 12 is planted.'];
      $('#wI', el).innerHTML = T(st[0], 62); $('#wI2', el).innerHTML = T(st[0], 62); $('#wT', el).textContent = h > 12 ? h - 12 + ' pm' : h + (h === 12 ? ' pm' : ' am'); $('#wS', el).textContent = st[1]; $('#wM', el).textContent = st[2];
      $('#wM2', el).textContent = h < 22 ? 'Seal tonight after ' + (S.cue || 'brushing my teeth') + '.' : 'Good night.'; $('#wB', el).style.width = (h - 7) / 16 * 100 + '%'; $$('.wg', el).forEach(w => w.style.boxShadow = h >= 22 ? 'inset 0 0 0 1.5px rgba(231,198,132,.8)' : ''); }; r.addEventListener('input', f); f(); } },
{ id: 'remind', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The one reminder',
  notes: ['The lock screen with the single nudge, at the routine the person chose in setup.', 'From Tim Gabe’s videos: reminders work while they fire but get in the way of a habit forming on its own, and streak pressure turns from motivation into obligation. After missed days the words get calmer, not louder.', 'From Tim Gabe’s videos: how you treat someone on a bad day is what they remember.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column"><div style="display:flex;gap:8px;justify-content:center;margin-top:30px"><button class="chip sel" data-rm="0">A normal night</button><button class="chip" data-rm="1">After two missed days</button></div>
    <div style="display:flex;flex-direction:column;align-items:center;margin-top:26px"><p style="font:300 68px/1 var(--serif)">22:40</p><p class="fine" style="margin-top:6px">Wednesday 2 December</p>
      <div id="rmN" style="width:100%;display:flex;gap:10px;align-items:center;background:rgba(40,38,34,.9);border-radius:20px;padding:11px 12px;margin-top:22px"><div style="width:42px;height:42px;border-radius:12px;overflow:hidden;flex:none;background:#09090a">${J('sapling', 42)}</div><div><b id="rmH" style="font:600 14.5px var(--sans);display:block">Time to seal today</b><span id="rmB" style="font-size:13px;color:var(--ink2)">Right after ${S.cue || 'brushing my teeth'}.</span></div></div></div>
    <div class="lit" style="display:grid;grid-template-columns:1fr 1fr;gap:10px;padding:14px 15px;font-size:12.5px;color:var(--ink2);margin-top:22px"><div><p style="font:600 11px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--ink3);margin-bottom:6px">We send</p>One nudge a day<br>A milestone tree<br>If a layer stops</div><div><p style="font:600 11px var(--sans);letter-spacing:.14em;text-transform:uppercase;color:var(--ink3);margin-bottom:6px">Never</p>“Streak in danger”<br>A second push<br>Offers or news</div></div>
    <div class="sp"></div>${F({ label: 'Next' })}</div>`,
  mount(el, api) { el.addEventListener('click', e => { const c = e.target.closest('[data-rm]'); if (!c) return; $$('[data-rm]', el).forEach(x => x.classList.toggle('sel', x === c)); const m = c.dataset.rm === '1'; $('#rmH', el).textContent = m ? 'Your seed is waiting' : 'Time to seal today'; $('#rmB', el).textContent = m ? 'No rush. Your 11 trees are still here.' : 'Right after ' + (S.cue || 'brushing my teeth') + '.'; $('#rmN', el).animate([{ transform: 'scale(.96)' }, { transform: 'none' }], { duration: 300 }); }); } },
{ id: 'great', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'Day 30',
  notes: ['Owner comment (2 Dec): make this the best it can be, with animation, after looking at how other apps do it. Rebuilt from nothing.', 'The idea: the great tree is made of the person’s own month. Their 30 small trees stand in a ring, dim. While they hold, the trees light up one by one and the number climbs to 30, with a tick in the hand for each. Let go early and they dim again, gently. At 30 the trees fly to the centre, the light bursts, and one great tree rises from them.', 'After it lands the tree can be turned with a finger, and a light moves across it. Then the new rank arrives and the button wakes.', 'From other apps: Duolingo gives ordinary days only a small tick and saves a one-of-a-kind animation for landmark days, so the big moments do not become wallpaper; its motion team builds each one on a beat. Apple’s Fitness awards open full screen and can be turned in the hand. Finch makes the person hatch the egg themselves. We take all three: rare, on a beat, touchable, and done by the person, not shown to them.', 'What is ours alone: the reward is built out of the days themselves, so it cannot be mistaken for a badge.', 'New painted art: a great tree with gold in its leaves (Figma image tool, 2 Dec). In the app: Compose graphicsLayer and Animatable on Android, TimelineView and matchedGeometryEffect on iPhone; with Reduce Motion the trees fade to the great tree with no flight.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Day 30')}
    <h3 class="t c" style="margin-top:10px" id="gT">Something <em>bigger</em> is ready.</h3>
    <div id="gS" style="flex:1;position:relative;min-height:330px;margin:4px -8px 0;touch-action:none;perspective:700px">
      <i id="gRays">${ORBS(9)}</i><i id="gGlow"></i><i id="gFlash"></i>
      <div id="gRing">${Array.from({ length: 30 }, (_, i) => `<div class="gt" data-i="${i}">${T(['oak', 'pine', 'olive', 'oak', 'cherry', 'willow'][i % 6], 38)}</div>`).join('')}</div>
      <div id="gN"><b>0</b><span>of 30 days</span></div>
      <div id="gI"><img src="art/tree-great.webp" alt="" width="290" height="274" draggable="false"><i id="gGlint"></i></div>
      <div id="gSp"></div>
    </div>
    <div id="gH">${HOLD('gHold', 'Hold')}</div>
    <p class="fine" id="gHint" style="text-align:center;margin-top:8px">Hold to gather your month</p>
    <div class="lit" id="gA" hidden style="margin-top:8px">${ROW(O('star', 42), 'Gardener → Forester', '30 clean days. One great tree.', 0)}</div>
    <div class="sp" style="flex:0 0 12px"></div>${F({ label: 'Show my forest', disabled: true })}
    <style>
      #gRing{position:absolute;inset:0}
      .gt{position:absolute;width:38px;height:38px;margin:-19px 0 0 -19px;opacity:.22;filter:grayscale(.9) brightness(.7);transition:opacity .35s,filter .35s,transform .35s cubic-bezier(.3,1.6,.5,1)}
      .gt.on{opacity:1;filter:none;transform:scale(1.18)}
      #gN{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);text-align:center;transition:opacity .4s}
      #gN b{display:block;font:300 76px/1 var(--serif);color:var(--gold2);font-variant-numeric:tabular-nums;text-shadow:0 0 24px rgba(231,198,132,.35)}
      #gN span{font-size:12.5px;color:var(--ink3);letter-spacing:.08em}
      #gI{position:absolute;left:50%;top:50%;width:290px;height:274px;margin:-150px 0 0 -145px;opacity:0;transform:scale(.2);pointer-events:none;transform-style:preserve-3d;will-change:transform}
      #gI img{display:block;filter:drop-shadow(0 18px 26px rgba(0,0,0,.6)) drop-shadow(0 0 30px rgba(231,198,132,.25))}
      #gI.live{animation:gSway 6s ease-in-out infinite}
      @keyframes gSway{50%{transform:translateY(-5px) rotate(.6deg)}}
      #gGlint{position:absolute;inset:0;background:linear-gradient(105deg,transparent 35%,rgba(255,244,210,.5) 50%,transparent 65%);background-size:260% 100%;background-position:var(--gx,120%) 0;mix-blend-mode:overlay;-webkit-mask:url(art/tree-great.webp) center/contain no-repeat;mask:url(art/tree-great.webp) center/contain no-repeat;pointer-events:none}
      #gRays{position:absolute;left:50%;top:50%;width:560px;height:560px;margin:-290px 0 0 -280px;opacity:0;transition:opacity 1.2s;pointer-events:none}
      #gGlow{position:absolute;left:50%;top:50%;width:360px;height:360px;margin:-190px 0 0 -180px;border-radius:50%;background:radial-gradient(closest-side,rgba(255,224,150,.4),rgba(231,198,132,.12) 55%,transparent);opacity:.15;transform:scale(.5);transition:opacity .5s,transform .5s;pointer-events:none}
      #gFlash{position:absolute;left:50%;top:50%;width:300px;height:300px;margin:-160px 0 0 -150px;border-radius:50%;background:radial-gradient(closest-side,#fffbe8,rgba(255,224,150,.5) 40%,transparent 70%);opacity:0;pointer-events:none;mix-blend-mode:screen}
      .gsp{position:absolute;left:50%;top:48%;width:5px;height:5px;border-radius:50%;background:#fff3cf;box-shadow:0 0 10px 2px rgba(255,214,140,.9);pointer-events:none}
      .gfly{position:absolute;width:4px;height:4px;border-radius:50%;background:#ffe9a8;box-shadow:0 0 8px 2px rgba(255,220,140,.8);opacity:0;animation:gFly 4s ease-in-out infinite;pointer-events:none}
      @keyframes gFly{0%,100%{opacity:0;transform:translate(0,0)}40%{opacity:.9}60%{opacity:.5;transform:translate(8px,-14px)}}
    </style></div>`,
  mount(el, api) {
    const S2 = $('#gS', el), trees = $$('.gt', el), num = $('#gN b', el), big = $('#gI', el), glow = $('#gGlow', el), btn = $('#gHold', el), ring = $('.hp', btn);
    const W = () => S2.clientWidth, H = () => S2.clientHeight;
    /* the month stands in two rings round the centre */
    const pos = i => { const outer = i < 18, n = outer ? 18 : 12, k = outer ? i : i - 18, a = (k / n) * Math.PI * 2 - Math.PI / 2 + (outer ? 0 : .26), rx = outer ? W() * .43 : W() * .29, ry = outer ? H() * .42 : H() * .28; return [W() / 2 + Math.cos(a) * rx, H() / 2 - 8 + Math.sin(a) * ry]; };
    trees.forEach((t, i) => { const [x, y] = pos(i); t.style.left = x + 'px'; t.style.top = y + 'px'; });
    let p = 0, held = false, fin = false, lit = 0;
    const paint = () => { const n = Math.min(30, Math.floor(p * 30 + .001)); if (n !== lit) { if (n > lit) api.haptic('tick'); lit = n; trees.forEach((t, i) => t.classList.toggle('on', i < n)); num.textContent = n; glow.style.opacity = .15 + p * .6; glow.style.transform = `scale(${.5 + p * .5})`; } ring.style.strokeDashoffset = 327 * (1 - p); };
    api.every(() => { if (fin) return; p = held ? Math.min(1, p + 16 / 2800) : Math.max(0, p - .02); paint(); if (p >= 1) { fin = true; reveal(); } }, 16);
    btn.addEventListener('pointerdown', e => { e.preventDefault(); held = true; $('#gHint', el).textContent = 'Keep holding…'; });
    const up = () => { held = false; if (!fin) $('#gHint', el).textContent = 'Hold to gather your month'; }; btn.addEventListener('pointerup', up); btn.addEventListener('pointerleave', up);
    const reveal = () => {
      api.haptic('firm'); $('#gH', el).style.visibility = 'hidden'; $('#gHint', el).style.opacity = 0;
      const cx = W() / 2, cy = H() / 2 - 8;
      /* beat 1: the month flies to the centre */
      trees.forEach((t, i) => { const [x, y] = pos(i); t.animate([{ transform: 'scale(1.18)', opacity: 1 }, { transform: `translate(${(cx - x) * .5}px,${(cy - y) * .5 - 18}px) scale(.9)`, opacity: 1, offset: .55 }, { transform: `translate(${cx - x}px,${cy - y}px) scale(.15)`, opacity: 0 }], { duration: 620, delay: i * 14, easing: 'cubic-bezier(.5,0,.7,.4)', fill: 'forwards' }); });
      $('#gN', el).style.opacity = 0;
      /* beat 2: light */
      api.after(() => { $('#gFlash', el).animate([{ opacity: 0, transform: 'scale(.3)' }, { opacity: 1, transform: 'scale(1.1)', offset: .35 }, { opacity: 0, transform: 'scale(2.2)' }], { duration: 1000, easing: 'ease-out' }); api.haptic('firm');
        const sp = $('#gSp', el); for (let i = 0; i < 26; i++) { const d = document.createElement('i'); d.className = 'gsp'; sp.append(d); const a = Math.random() * Math.PI * 2, r = 90 + Math.random() * 120; d.animate([{ transform: 'translate(0,0) scale(1)', opacity: 1 }, { transform: `translate(${Math.cos(a) * r}px,${Math.sin(a) * r - 30}px) scale(.3)`, opacity: 0 }], { duration: 900 + Math.random() * 800, easing: 'cubic-bezier(.15,.8,.3,1)', fill: 'forwards' }); }
      }, 900);
      /* beat 3: the great tree rises out of it */
      api.after(() => { big.animate([{ opacity: 0, transform: 'scale(.2) translateY(40px)', filter: 'brightness(3)' }, { opacity: 1, transform: 'scale(1.08) translateY(-6px)', filter: 'brightness(1.5)', offset: .6 }, { opacity: 1, transform: 'scale(.98)', filter: 'brightness(1)', offset: .82 }, { opacity: 1, transform: 'scale(1)', filter: 'brightness(1)' }], { duration: 1200, easing: 'cubic-bezier(.2,.8,.2,1)', fill: 'forwards' });
        $('#gRays', el).style.opacity = 1; glow.style.opacity = .9; glow.style.transform = 'scale(1.05)';
        const t = $('#gT', el); t.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 250, fill: 'forwards' }); api.after(() => { t.innerHTML = 'Your first <em>great tree</em>.'; t.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 600, fill: 'forwards', easing: 'cubic-bezier(.2,.8,.2,1)' }); }, 260);
      }, 1050);
      /* beat 4: it settles, lights wake in the leaves, the rank arrives */
      api.after(() => { big.getAnimations().forEach(a => a.cancel()); big.style.opacity = 1; big.style.transform = 'none'; big.classList.add('live'); big.style.pointerEvents = 'auto';
        for (let i = 0; i < 9; i++) { const f = document.createElement('i'); f.className = 'gfly'; f.style.left = 22 + Math.random() * 56 + '%'; f.style.top = 12 + Math.random() * 42 + '%'; f.style.animationDelay = -Math.random() * 4 + 's'; big.append(f); }
        big.style.setProperty('--gx', '120%'); big.animate([{ '--gx': '120%' }, { '--gx': '-20%' }], { duration: 1400 }); sweep();
        $('#gA', el).hidden = false; $('#gA', el).animate([{ opacity: 0, transform: 'translateY(12px)' }, { opacity: 1, transform: 'none' }], { duration: 500, easing: 'cubic-bezier(.2,.8,.2,1)' });
        const h = $('#gHint', el); h.textContent = 'Turn it with your finger'; h.style.opacity = 1; $('#gH', el).style.display = 'none';
        api.cta('Show my forest', true); react('Forester.'); api.haptic('firm'); }, 2400);
    };
    /* a light crosses the leaves once, and again whenever the tree is turned */
    const gl = $('#gGlint', el); const sweep = () => { let t0 = performance.now(); const f = () => { const k = Math.min(1, (performance.now() - t0) / 1300); gl.style.setProperty('--gx', 120 - k * 150 + '%'); if (k < 1) api.raf(f); }; api.raf(f); };
    S2.addEventListener('pointermove', e => { if (!big.classList.contains('live')) return; const r = S2.getBoundingClientRect(), x = (e.clientX - r.left) / r.width - .5, y = (e.clientY - r.top) / r.height - .5;
      big.classList.remove('live'); big.style.animation = 'none'; big.style.transition = 'transform .12s'; big.style.transform = `rotateY(${x * 26}deg) rotateX(${-y * 16}deg)`; gl.style.setProperty('--gx', 50 - x * 120 + '%'); big.dataset.t = 1; });
    const rest = () => { if (!big.dataset.t) return; big.style.transition = 'transform .8s cubic-bezier(.3,1.5,.5,1)'; big.style.transform = 'none'; api.after(() => { big.style.animation = ''; big.classList.add('live'); }, 820); };
    S2.addEventListener('pointerup', rest); S2.addEventListener('pointerleave', rest);
  } },
{ id: 'share', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'The forest card',
  notes: ['The forest as a picture to share. It shows trees and days and never names what was blocked.', 'From Tim Gabe’s videos: the strongest move he found was turning a solitary screen into a shared one, without building a feed. And after a reveal, people should get something to keep or show.', 'It appears after a milestone tree, never on a hard day.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Day 30')}
    <h3 class="t c" style="margin-top:10px">Your forest, <em>to show</em>.</h3>
    <div style="margin-top:20px;border-radius:24px;padding:18px;background:radial-gradient(120% 90% at 50% 0%,#2a2010,#0d0c0b 70%);box-shadow:inset 0 0 0 1px rgba(231,198,132,.35);text-align:center">
      <div style="display:grid;grid-template-columns:repeat(6,1fr);gap:2px">${Array.from({ length: 30 }, (_, i) => `<div class="ft" style="opacity:0;transform:scale(.6);transition:opacity .5s ${i * 40}ms,transform .5s ${i * 40}ms">${T(['oak', 'pine', 'olive', 'oak', 'cherry'][i % 5], 44).replace('display:block', 'display:block;margin:0 auto;width:100%;height:auto')}</div>`).join('')}</div>
      <p style="font:400 26px var(--serif);color:var(--gold2);margin-top:10px">30 trees</p><p style="font-size:13.5px;color:var(--ink2)">30 evenings given back</p><p style="font:400 13px var(--serif);color:var(--ink3);letter-spacing:.08em;margin-top:8px">Unlure</p></div>
    <p class="fine" style="margin-top:12px;text-align:center">Adult content is never named on a card.</p>
    <div class="sp"></div>${F({ label: 'Share the picture', act: 'sh', quiet: 'Next' })}</div>`,
  mount(el, api) { api.after(() => $$('.ft', el).forEach(f => { f.style.opacity = 1; f.style.transform = 'none'; }), 100); el.addEventListener('click', e => { if (e.target.closest('[data-act="sh"]')) react('The share sheet opens here.'); }); } },
{ id: 'you', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'You: what has built up',
  notes: ['Every-page pass (version 114): a page about what has built up did not show it. The twelve days now stand as twelve small trees, one of them dry, and the numbers were made to agree with that picture: 11 trees standing, oak on 6 of the 12 days.', 'The top of the You tab.', 'From Tim Gabe’s videos: every session should leave something behind that adds up, and people should see it growing: nights guarded, the hardest time, the tree that grows most.', 'From Tim Gabe’s videos: compare people with someone they can beat. The only comparison is with your own last week.', 'All of it is read on the phone; the line at the bottom says so.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE((S.name || 'You') + ' · Gardener since day 7')}
    <h3 class="t c" style="margin-top:10px">What has <em>built up</em>.</h3>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:20px">${[['11', 'trees standing'], [fmt(S.quiet[0] + 10), 'your hardest time']].map(([a, b]) => `<div class="lit" style="padding:16px"><p style="font:300 42px/1 var(--serif);color:var(--gold2)">${a}</p><p class="fine" style="margin-top:6px">${b}</p></div>`).join('')}</div>
    <div class="lit" style="margin-top:10px">${ROW(T('oak', 40), 'Oak is your tree', '6 of your 12 days.', 0)}${ROW(O('hourglass', 42), '42 minutes a day less than your first week', 'Compared only with you.', 1)}</div>
    <div class="lit" style="margin-top:10px;padding:12px 10px 10px"><div style="display:grid;grid-template-columns:repeat(6,1fr);gap:2px">${Array.from({ length: 12 }, (_, i) => `<div class="yt" style="opacity:0;transform:scale(.6);transition:opacity .5s ${i * 50}ms,transform .5s ${i * 50}ms">${T(i === 4 ? 'dry' : ['oak', 'pine', 'oak', 'olive', 'oak', 'cherry'][i % 6], 46).replace('display:block', 'display:block;margin:0 auto;width:100%;height:auto')}</div>`).join('')}</div><p class="fine" style="text-align:center;margin-top:6px">Your 12 days. One was hard.</p></div>
    <div class="sp"></div>${F({ label: 'Next', fine: '<p class="fine" style="text-align:center">Kept on this phone. Deleting Unlure deletes it.</p>' })}</div>`,
  mount(el, api) { api.after(() => $$('.yt', el).forEach(x => { x.style.opacity = 1; x.style.transform = 'none'; }), 150); } },
{ id: 'moved', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'What moved',
  notes: ['One card after an update that moves things, so nobody has to relearn the app.', 'From Tim Gabe’s videos: long-time users pay for every moved button; he tells of a company whose finance chief tied a nine-figure loss to a redesign that shipped without the daily features. The things used every day stay put, and the card says what moved.', 'It can be read later and never blocks the screen.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('Updated')}
    <h3 class="t c" style="margin-top:10px">Two things <em>moved</em>.</h3>
    <div class="lit" style="margin-top:20px">${ROW(O('shield', 42), 'Shield and Rules are now Protect', 'Same switches, one tab.', 0)}${ROW(O('sprout', 42), 'Progress is now Forest', 'Your trees are all there.', 1)}</div>
    <div class="lit" style="margin-top:10px;box-shadow:inset 0 0 0 1.5px rgba(231,198,132,.6)">${ROW(O('lifebuoy', 42), 'Help now did not move', 'Still the gold button on Today.', 0)}</div>
    <div class="sp"></div>${F({ label: 'Got it' })}</div>` },
{ id: 'rules', ch: 6, now: null, kind: 'Scene', bare: true, why: 'def', name: 'Rules of the look',
  notes: ['Not a screen of the app: six rules from his design-craft videos, written down so every Unlure screen follows them.', 'From Tim Gabe’s videos: 60 / 30 / 10 for colour; one action that stands out; two typefaces; care in the unglamorous places; feeling in a few chosen moments only.', 'Your prototype already follows most of these. The one to watch is brass objects shown small and loose.'],
  html: () => `<div class="r" style="flex:1;display:flex;flex-direction:column">${EYE('For every screen')}
    <h3 class="t c" style="margin-top:10px">Rules of <em>the look</em>.</h3>
    <div class="lit" style="margin-top:18px">${[['60 · 30 · 10', 'Black, stone, and gold for a tenth of the screen at most.'], ['One gold action', 'The action that matters stands out; the rest is stone.'], ['Objects on their plate', 'Brass objects at 56 pt or more, never small and loose.'], ['Two faces only', 'One serif for titles, one sans for everything else.'], ['Nothing red', 'A hard day is ember and calm. No red numbers.'], ['Feeling in four places', 'Plan built, morning tree, evening seal, the great tree.']].map(([a, b], i) => `<div style="padding:11px 15px;${i ? 'border-top:1px solid var(--edge)' : ''}"><b style="font:400 17px var(--serif);color:var(--gold2)">${a}</b><p class="fine" style="font-size:12.5px;margin-top:2px">${b}</p></div>`).join('')}</div>
    <div style="display:flex;height:22px;border-radius:8px;overflow:hidden;margin-top:14px;box-shadow:inset 0 0 0 1px var(--edge)"><i style="flex:60;background:#09090a"></i><i style="flex:30;background:#1b1b1d"></i><i style="flex:10;background:#e7c684"></i></div>
    <div class="sp"></div>${F({ label: 'Back to the start', act: 'home' })}</div>`,
  mount(el, api) { el.addEventListener('click', e => { if (e.target.closest('[data-act="home"]')) go(0, -1); }); } }
);

/* The story order (owner, 29 Nov): explain the person's problem, what it causes, that we stop it, how, then the plan. */
{
  const ORDER = 'hello sees plant grown ch1 name goals tried when sleep feel instead answers start ch2 year cost tricks hard unlure ch3 switches solve glass wave ch4 demo0 demo1 demo2 lives expect ch5 apps sort firm try quiet note notify plan hold done firstday plus today morning seal slip left widget remind great share you moved rules'.split(' ');
  const PART = { instead: 1, tried: 1, name: 1, age: 1, goals: 1, when: 1, sleep: 1, feel: 1, answers: 1, start: 1, year: 2, cost: 2, tricks: 2, hard: 2, solve: 3, helps: 3, glass: 3, wave: 3,
    demo0: 4, demo1: 4, demo2: 4, demo3: 4, lives: 4, expect: 4, day: 4 };
  const cards = [
    chapter(1, 'ch1', 'seed', 'First, your problem', 'Seven quick questions, all together. About a minute.'),
    chapter(2, 'ch2', 'cracked', 'What it does to you', 'See what it costs you, so the fix makes sense.'),
    chapter(3, 'ch3', 'gold', 'We can stop it', 'Every trick gets an answer.'),
    chapter(4, 'ch4', 'sapling', 'How it works', 'See it on a real phone.'),
    chapter(5, 'ch5', 'tree', 'Now, build your plan', 'About two minutes.')];
  const keep = steps.filter(x => x.kind !== 'New');
  keep.forEach(x => { if (PART[x.id]) x.ch = PART[x.id]; else if (x.ch === 4) x.ch = 5; });
  /* Adult content is closed first, before the story, as the welcome page promises. */
  keep.forEach(x => { if (x.id === 'sees') x.ch = 0; if (x.id === 'switches') x.ch = 3; });
  const all = [...keep, ...cards];
  steps.length = 0;
  ORDER.forEach(id => { const x = all.find(y => y.id === id); if (x) steps.push(x); });
}



/* Reactions: a short warm line rises when the person picks something. One at a time, gone in 1.6 s. */
const REACT = {
  adult: 'You’re not alone here.', feeds: 'They’re built to hook you.', time: 'Let’s win it back.', nights: 'Better nights ahead.',
  night: 'The most common one.', morning: 'Mornings deserve better.', bored: 'Boredom is fine. Feeds aren’t.', stressed: 'We’ll be gentle then.', between: 'Small gaps add up.',
  Tired: 'That’s the feed, not you.', Guilty: 'No guilt here.', 'Behind on things': 'We’ll fix that.', Anxious: 'Let’s calm it down.', Numb: 'Feeling comes back.', Lonely: 'People over feeds.', 'Honestly fine': 'Good. Let’s keep it.',
  Sleep: 'Great choice.', Read: 'Ten pages a night adds up.', Train: 'Strong pick.', 'See friends': 'The best one.', Study: 'Future you says thanks.', 'Make something': 'Love that.', 'Go outside': 'Sun beats screens.', 'Call family': 'They’ll love it.'
};
/* ---------- engine ---------- */
let cur = 0, timers = [], leave = [], autoT, editFrom = null; /* editFrom: the plan page, while a row of it is being changed */
const phone = $('#phone'), screen = $('#screen'), top = $('#top');
const api = {
  get scale() { return +phone.dataset.scale || 1; },
  next: () => { if (editFrom != null) { const to = editFrom; editFrom = null; react('Plan updated.'); return go(to, 1); } go(cur + 1, 1); },
  after: (f, ms) => timers.push(setTimeout(f, reduce ? Math.min(ms, 60) : ms)),
  every: (f, ms) => timers.push(setInterval(f, ms)),
  raf: f => { const id = requestAnimationFrame(f); timers.push(-id); },
  onLeave: f => leave.push(f),
  redraw: () => go(cur, 0),
  cta: (label, on) => { const b = $('#cta', screen); if (!b) return; b.textContent = label; b.disabled = !on; },
  haptic: kind => { try { navigator.vibrate && navigator.vibrate(kind === 'firm' ? 20 : 8); } catch (e) {} }
};
/* Numbered questions: "2 of 6" beside the part name, so the length is visible. */
function qCount(s) { return ''; if (s.kind !== 'Question' || s.ch !== 1) return ''; const qs = steps.filter(x => x.ch === 1 && x.kind === 'Question'); return ` · ${qs.indexOf(s) + 1} of ${qs.length}`; }
function chapterFill(i) {
  const s = steps[i]; if (!s.ch) return [0, 0, 0, 0, 0];
  return [1, 2, 3, 4, 5].map(c => { if (c < s.ch) return 1; if (c > s.ch) return 0; const same = steps.filter(x => x.ch === c && x.kind !== 'New'); const at = same.indexOf(s); return at < 0 ? 0.04 : (at + 1) / same.length; });
}
function go(i, dir = 1) {
  if (i < 0 || i >= steps.length) return;
  timers.forEach(t => t < 0 ? cancelAnimationFrame(-t) : (clearTimeout(t), clearInterval(t))); timers = []; leave.forEach(f => f()); leave = []; clearTimeout(autoT);
  closeWhy();
  if (i !== cur && window.bgGust) bgGust(dir);
  cur = i; const s = steps[i];
  phone.dataset.ch = s.ch; phone.dataset.mood = s.mood || '';
  top.innerHTML = s.bare ? '' : `<div class="top"><button class="ic" data-back aria-label="Back"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M15 5l-7 7 7 7"/></svg></button>
    <div class="prog"><div class="segs">${chapterFill(i).map(f => `<i><b style="width:${f * 100}%"></b></i>`).join('')}</div><small>${CH[s.ch]}${qCount(s)}</small></div>
    <button class="ic q" data-why aria-label="Why we ask">?</button></div>`;
  if (editFrom != null && editFrom !== i) top.innerHTML = `<div class="top" style="justify-content:center"><button data-toplan style="display:flex;align-items:center;gap:8px;padding:9px 16px;border-radius:99px;background:rgba(231,198,132,.14);box-shadow:inset 0 0 0 1px rgba(231,198,132,.45);color:var(--gold2);font:600 13px var(--sans)"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M15 5l-7 7 7 7"/></svg>Back to your plan</button></div>`;
  if (editFrom === i) editFrom = null;
  const el = document.createElement('div');
  el.className = `scr ${s.bare ? 'bare' : ''} ${s.kind === 'New' ? 'fade' : 'enter'} ${dir < 0 ? 'back' : ''}`;
  el.innerHTML = s.html();
  screen.replaceChildren(el);
  if (s.kind === 'Question' && s.ch === 1) { const qs = steps.filter(x => x.ch === 1 && x.kind === 'Question'), at = qs.indexOf(s); const st = document.createElement('div'); st.className = 'qz'; st.innerHTML = `<span>Question ${at + 1} of ${qs.length}</span><i>${qs.map((_, k) => `<b class="${k < at ? 'd' : k === at ? 'n' : ''}"></b>`).join('')}</i>`; const root = el.firstElementChild; root && root.prepend(st); const h = root && root.querySelector('h3.t'); if (h) h.style.marginTop = '12px'; }
  s.mount && s.mount(el, api);
  if (s.auto && dir > 0) autoT = setTimeout(() => cur === i && api.next(), s.auto);
  side(s); if (typeof paintRanges === 'function') paintRanges();
  try { history.replaceState(null, '', '#' + s.id); } catch (e) {}
}
function side(s) {
  $('#count').textContent = `${steps.indexOf(s) + 1} of ${steps.length}`;
  $('#nowImg').innerHTML = s.now ? `<img src="now/${s.now}.webp" alt="Today’s Android screen for ${s.name}" loading="lazy">` : `<div class="nocap">${s.kind === 'New' ? 'New screen. Today the chapter only changes a small label in the top bar.' : 'New screen. Today’s app does not ask this.'}</div>`;
  $('#nTitle').textContent = s.name;
  const k = $('#nKind'); k.textContent = s.kind === 'New' ? 'New · chapter moment' : s.kind + ' page'; k.className = 'kind' + (s.kind === 'New' ? ' new' : '');
  $('#nList').innerHTML = s.notes.map(n => `<li>${n}</li>`).join('');
  $$('#rail button').forEach(b => b.setAttribute('aria-current', b.dataset.i == steps.indexOf(s)));
}
function openWhy() { $('#whyText').textContent = WHY[steps[cur].why || 'def'] || WHY.def; $('#sheet').classList.add('open'); $('#scrim').classList.add('open'); }
function closeWhy() { $('#sheet').classList.remove('open'); $('#scrim').classList.remove('open'); }
phone.addEventListener('click', e => {
  if (e.target.closest('[data-toplan]')) { const to = editFrom; editFrom = null; return go(to, 1); }
  if (e.target.closest('[data-back]')) { if (editFrom != null) { const to = editFrom; editFrom = null; return go(to, 1); } return go(cur - 1, -1); }
  if (e.target.closest('[data-why]')) return openWhy();
  if (e.target.closest('#whyClose') || e.target.closest('#scrim')) return closeWhy();
  const g = e.target.closest('[data-go]'); if (g) { editFrom = cur; return go(steps.findIndex(s => s.id === g.dataset.go), -1); }
  const n = e.target.closest('[data-next]'); if (n && !n.disabled) { if (n.classList.contains('cta')) api.haptic('tick'); api.next(); }
});

/* Alive layer: a gold burst where you tap, a reaction line, ambient motes. All off with Reduce Motion. */
let toastT;
function react(text) {
  const t = $('#toast'); if (!t || !text) return;
  t.textContent = text; t.classList.remove('on'); void t.offsetWidth; t.classList.add('on');
  clearTimeout(toastT); toastT = setTimeout(() => t.classList.remove('on'), 1600);
}
function burst(x, y) {
  if (reduce) return;
  const r = phone.getBoundingClientRect(), sc = +phone.dataset.scale || 1;
  for (let i = 0; i < 8; i++) {
    const d = document.createElement('i'); d.className = 'spark';
    const a = (i / 8) * Math.PI * 2, dist = 18 + Math.random() * 16;
    d.style.left = (x - r.left) / sc + 'px'; d.style.top = (y - r.top) / sc + 'px';
    d.style.setProperty('--dx', Math.cos(a) * dist + 'px'); d.style.setProperty('--dy', Math.sin(a) * dist + 'px');
    phone.appendChild(d); setTimeout(() => d.remove(), 700);
  }
}
phone.addEventListener('click', e => {
  const b = e.target.closest('.chip,.tile,.row,.cta,[data-sw],[data-t]'); if (!b || b.disabled) return;
  burst(e.clientX, e.clientY);
  const key = b.dataset.goal || b.dataset.when || b.dataset.feel || b.dataset.in;
  if (key) setTimeout(() => { if (b.classList.contains('sel')) react(REACT[key]); }, 0);
  if (b.dataset.sw) setTimeout(() => react(S.sw[b.dataset.sw] ? 'Closed. One less door.' : ''), 0);
}, true);
{
  const amb = document.createElement('div'); amb.className = 'ambient';
  /* One living background for the whole app. It is made once, sits behind every screen and never restarts
     when the screen changes. Nothing in it loops: three soft fields of light wander on their own paths, specks
     of dust ride a slow current that keeps changing, now and then a firefly crosses or the light takes a breath,
     and it answers the person: a tap leaves a glow and pushes the dust, a new screen sends a gust through it.
     In the app: one Canvas behind the navigation host (Compose) / one TimelineView Canvas behind the root view (SwiftUI). */
  amb.innerHTML = '<canvas id="bgc" width="375" height="812" style="position:absolute;inset:0;width:100%;height:100%"></canvas>';
  phone.insertBefore(amb, phone.firstChild.nextSibling);
  {
    const cv = $('#bgc', amb), dpr = Math.min(2, devicePixelRatio || 1), W = 375, H = 812; cv.width = W * dpr; cv.height = H * dpr;
    const g = cv.getContext('2d'); g.scale(dpr, dpr);
    const rnd = (x, y) => x + Math.random() * (y - x), TAU = Math.PI * 2;
    const wave = k => t => Math.sin(t * k[0] + k[3]) + .6 * Math.sin(t * k[1] + k[4]) + .3 * Math.sin(t * k[2] + k[5]);
    const seed = () => wave([rnd(.03, .09), rnd(.08, .19), rnd(.2, .37), rnd(0, TAU), rnd(0, TAU), rnd(0, TAU)]);
    const fields = [[.5, .3, 250], [.22, .68, 190], [.8, .78, 170]].map(([x, y, r]) => ({ x, y, r, wx: seed(), wy: seed(), wr: seed(), wa: seed() }));
    const flow = [seed(), seed(), seed()];
    const beams = [[.22, 150, 2.9], [.62, 190, 2.5], [.9, 130, 3.2]].map(([x, w, k]) => ({ x, w, k, wx: seed(), ww: seed(), wa: seed() }));
    const dust = Array.from({ length: 24 }, () => ({ x: rnd(0, W), y: rnd(0, H), z: Math.random(), vx: 0, vy: 0, tw: seed(), ph: rnd(0, TAU) }));
    const taps = []; let fly = null, nextFly = rnd(14, 28), breath = 0, nextBreath = rnd(16, 30), gust = 0, gustDir = 1;
    let col = [231, 198, 132]; const TINT = { 2: [214, 110, 86], 3: [140, 196, 138], 4: [196, 208, 132], 5: [244, 208, 138] };
    window.bgGust = d => { gust = 1; gustDir = d < 0 ? -1 : 1; };
    phone.addEventListener('pointerdown', e => { const r = phone.getBoundingClientRect(), sc = +phone.dataset.scale || 1; taps.push({ x: (e.clientX - r.left) / sc, y: (e.clientY - r.top) / sc, t: 0 });
      dust.forEach(d => { const dx = d.x - taps[taps.length - 1].x, dy = d.y - taps[taps.length - 1].y, q = Math.hypot(dx, dy); if (q < 150 && q > 1) { const f = (1 - q / 150) * 1.1; d.vx += dx / q * f; d.vy += dy / q * f; } }); });
    let last = performance.now();
    const frame = now => {
      const dt = Math.min(.05, (now - last) / 1000), t = now / 1000; last = now;
      const bad = phone.dataset.mood === 'bad', want = bad ? [206, 92, 78] : TINT[phone.dataset.ch] || [231, 198, 132]; col = col.map((c, i) => c + (want[i] - c) * .02);
      const C = a => `rgba(${col[0] | 0},${col[1] | 0},${col[2] | 0},${a})`;
      g.clearRect(0, 0, W, H);
      /* the light takes a breath now and then */
      nextBreath -= dt; if (nextBreath < 0) { breath = 1; nextBreath = rnd(20, 40); } breath = Math.max(0, breath - dt * .14); const br = Math.sin((1 - breath) * Math.PI) * (breath > 0 ? 1 : 0);
      g.globalCompositeOperation = 'lighter';
      /* tall soft beams rising from the bottom edge, slow, never still */
      beams.forEach(b => { const x = (b.x + b.wx(t * .3) * .16) * W, w = b.w * (1 + b.ww(t * .3) * .2), al = Math.max(0, (bad ? .1 : .17) + b.wa(t * .3) * .05 + br * .04);
        g.save(); g.translate(x, H + 30); g.scale(1, b.k); const gr = g.createRadialGradient(0, 0, 0, 0, 0, w); gr.addColorStop(0, C(al)); gr.addColorStop(.45, C(al * .42)); gr.addColorStop(1, C(0)); g.fillStyle = gr; g.fillRect(-w, -w, w * 2, w * 2); g.restore(); });
      fields.forEach(f => { const x = (f.x + f.wx(t * .45) * .09) * W, y = (f.y + f.wy(t * .45) * .06) * H, r = f.r * (1 + f.wr(t * .45) * .12 + br * .08), al = (.075 + f.wa(t * .45) * .025 + br * .035) * (bad ? .8 : 1);
        const gr = g.createRadialGradient(x, y, 0, x, y, r); gr.addColorStop(0, C(Math.max(0, al))); gr.addColorStop(.55, C(Math.max(0, al * .35))); gr.addColorStop(1, C(0)); g.fillStyle = gr; g.fillRect(x - r, y - r, r * 2, r * 2); });
      /* a tap leaves a glow that fades */
      for (let i = taps.length - 1; i >= 0; i--) { const tp = taps[i]; tp.t += dt; const k = tp.t / 1.3; if (k >= 1) { taps.splice(i, 1); continue; } const r = 40 + k * 110, gr = g.createRadialGradient(tp.x, tp.y, 0, tp.x, tp.y, r); gr.addColorStop(0, C(.16 * (1 - k))); gr.addColorStop(1, C(0)); g.fillStyle = gr; g.fillRect(tp.x - r, tp.y - r, r * 2, r * 2); }
      /* dust on a current that keeps turning */
      gust = Math.max(0, gust - dt * 1.1);
      dust.forEach(d => { const ang = (flow[0](t * .22 + d.y * .004) + flow[1](t * .17 + d.x * .005)) * 1.3 + flow[2](t * .08) * .8, sp = (1.6 + d.z * 4.4) * (bad ? .7 : 1);
        d.vx += (Math.cos(ang) * sp - d.vx) * dt * .7 - gustDir * gust * dt * (14 + d.z * 30); d.vy += ((bad ? Math.abs(Math.sin(ang)) : Math.sin(ang)) * sp * (bad ? .9 : 1) - (bad ? 0 : 2) - d.vy) * dt * .7;
        d.x += d.vx * dt; d.y += d.vy * dt; if (d.x < -12) d.x = W + 10; if (d.x > W + 12) d.x = -10; if (d.y < -12) d.y = H + 10; if (d.y > H + 12) d.y = -10;
        const al = Math.max(0, .1 + d.z * .32 + d.tw(t * .8) * .14), r = .7 + d.z * 1.5;
        g.fillStyle = bad ? `rgba(196,176,170,${al * .7})` : C(al); g.beginPath(); g.arc(d.x, d.y, r, 0, TAU); g.fill();
        if (d.z > .72 && !bad) { const R = r * 5, gr = g.createRadialGradient(d.x, d.y, 0, d.x, d.y, R); gr.addColorStop(0, C(al * .3)); gr.addColorStop(1, C(0)); g.fillStyle = gr; g.fillRect(d.x - R, d.y - R, R * 2, R * 2); } });
      /* now and then a firefly crosses, on a path of its own */
      nextFly -= dt; if (!fly && nextFly < 0 && !bad) { const left = Math.random() < .5; fly = { t: 0, life: rnd(10, 15), x0: left ? -20 : W + 20, x1: left ? W + 20 : -20, y: rnd(.15, .8) * H, w: seed(), amp: rnd(30, 90) }; }
      if (fly) { fly.t += dt; const k = fly.t / fly.life; if (k >= 1) { fly = null; nextFly = rnd(22, 48); } else { const x = fly.x0 + (fly.x1 - fly.x0) * k, y = fly.y + fly.w(t * 1.2) * fly.amp * .5, al = Math.sin(k * Math.PI) * (.6 + .4 * Math.sin(t * 3.5));
          const gr = g.createRadialGradient(x, y, 0, x, y, 16); gr.addColorStop(0, `rgba(255,240,196,${.75 * al})`); gr.addColorStop(.25, C(.3 * al)); gr.addColorStop(1, C(0)); g.fillStyle = gr; g.fillRect(x - 16, y - 16, 32, 32); } }
      g.globalCompositeOperation = 'source-over';
      if (!reduce) requestAnimationFrame(frame);
    };
    requestAnimationFrame(frame);
  }
  const t = document.createElement('p'); t.id = 'toast'; phone.appendChild(t);
}

$('#prevB').onclick = () => go(cur - 1, -1);
$('#nextB').onclick = () => go(cur + 1, 1);
$('#resetB').onclick = () => { S = S0(); go(0, 1); };
$$('[data-icons]').forEach(b => b.onclick = () => { ICONS = b.dataset.icons; $$('[data-icons]').forEach(x => x.setAttribute('aria-pressed', x === b)); go(cur, 0); });
$$('[data-plat]').forEach(b => b.onclick = () => { PLAT = b.dataset.plat; $$('[data-plat]').forEach(x => x.setAttribute('aria-pressed', x === b)); go(cur, 0); });
addEventListener('keydown', e => { if (e.target.closest?.('input,textarea')) return; if (e.key === 'ArrowRight') go(cur + 1, 1); if (e.key === 'ArrowLeft') go(cur - 1, -1); });

/* rail */
const TGSET = new Set(['hello', 'start', 'lives', 'switches', 'notify', 'done', 'firstday', 'wave', 'try', 'hold', 'plus', 'today', 'morning', 'seal', 'slip', 'left', 'widget', 'remind', 'great', 'share', 'you', 'moved', 'rules']);
const RSSET = new Set(['grown', 'ch1', 'name', 'goals', 'cost', 'sees', 'switches', 'plan']);
const rail = $('#rail');
[['Opening', 0], ['1 · Your problem', 1], ['2 · What it does', 2], ['3 · We can stop it', 3], ['4 · How it works', 4], ['5 · Your plan', 5], ['6 · After setup (new)', 6]].forEach(([label, c]) => {
  const row = document.createElement('div'); row.className = 'chap';
  row.innerHTML = `<span>${label}</span>` + steps.map((s, i) => s.ch === c ? `<button data-i="${i}" class="${s.kind === 'New' ? 'new' : ''} ${TGSET.has(s.id) ? 'tg' : ''} ${RSSET.has(s.id) ? 'rs' : ''}">${s.kind === 'New' ? '✦ Moment' : s.name}</button>` : '').join('');
  rail.appendChild(row);
});
rail.addEventListener('click', e => { const b = e.target.closest('[data-i]'); if (b) go(+b.dataset.i, +b.dataset.i >= cur ? 1 : -1); });

document.addEventListener('input', e => { if (e.target.type === 'range') e.target.style.setProperty('--p', (e.target.value - e.target.min) / (e.target.max - e.target.min) * 100 + '%'); });
const paintRanges = () => $$('#screen input[type=range]').forEach(r => r.style.setProperty('--p', (r.value - r.min) / (r.max - r.min) * 100 + '%'));
/* fit the phone to narrow screens */
function fit() {
  const wrap = $('#phoneWrap'), avail = Math.min(375, wrap.parentElement.clientWidth - 20), sc = document.body.classList.contains("solo") ? 1 : Math.min(1, avail / 375);
  phone.style.transform = sc < 1 ? `scale(${sc})` : ''; phone.dataset.scale = sc; wrap.style.width = 375 * sc + 'px'; wrap.style.height = 812 * sc + 'px';
}
if (/solo/.test(location.search)) document.body.classList.add('solo');
addEventListener('resize', fit); fit();
window.unlureGo = id => go(steps.findIndex(s => s.id === id), 1);
const start = steps.findIndex(s => '#' + s.id === location.hash);
go(start > 0 ? start : 0, 1);
})();
