import { ar as AR } from './home-copy.js';

// The product page: language switch, the three looks, the live timer on the phone and the
// breathing circle. Nothing here makes a request.
const EN = {};
document.querySelectorAll('[data-i]').forEach(el => { EN[el.dataset.i] = el.hasAttribute('data-html') ? el.innerHTML : el.textContent; });
const store = { get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch (e) {} } };
const root = document.documentElement;
// One language setting for the whole site (the Vault, privacy and limits pages read the same key);
// a first visit follows the browser's language.
let lang = store.get('hisn-lang') || (String(navigator.language || '').toLowerCase().startsWith('ar') ? 'ar' : 'en');
function setLang(l) {
  lang = l; root.lang = l; root.dir = l === 'ar' ? 'rtl' : 'ltr';
  const d = l === 'ar' ? AR : EN;
  document.querySelectorAll('[data-i]').forEach(el => {
    const v = d[el.dataset.i] ?? EN[el.dataset.i];
    el.hidden = v === '';
    if (el.hasAttribute('data-html')) el.innerHTML = v; else el.textContent = v;
  });
  document.getElementById('lang').textContent = l === 'ar' ? 'English' : 'العربية';
  // the phone screens are real captures of the app in each language
  document.querySelectorAll('img[data-src-ar]').forEach((img) => { img.src = l === 'ar' ? img.dataset.srcAr : img.dataset.srcEn; });
  store.set('hisn-lang', l);
}
document.getElementById('lang').addEventListener('click', () => setLang(lang === 'ar' ? 'en' : 'ar'));

function currentLook() {
  if (root.dataset.look) return root.dataset.look;
  const dark = root.dataset.theme === 'dark' || (root.dataset.theme !== 'light' && matchMedia('(prefers-color-scheme: dark)').matches);
  return dark ? 'layl' : 'fajr';
}
function markLook() { const c = currentLook(); document.querySelectorAll('.look').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.look === c))); }
document.querySelectorAll('.look').forEach(b => b.addEventListener('click', () => { root.dataset.look = b.dataset.look; store.set('hisn-look', b.dataset.look); markLook(); }));
const saved = store.get('hisn-look'); if (saved) root.dataset.look = saved;
matchMedia('(prefers-color-scheme: dark)').addEventListener('change', markLook);
new MutationObserver(markLook).observe(root, { attributes: true, attributeFilter: ['data-theme'] });
markLook();
setLang(lang);

// The live timer and breathing circle belonged to the drawn phones; the page now shows real
// captures of the app, so these only run if such an element is on the page.
const tick = document.getElementById('tick');
if (tick) {
  const start = Date.now() - ((15 * 3600) + 28 * 60 + 4) * 1000;
  setInterval(() => { const s = Math.floor((Date.now() - start) / 1000) % 86400; tick.textContent = [s / 3600 | 0, (s / 60 | 0) % 60, s % 60].map(n => String(n).padStart(2, '0')).join(':'); }, 1000);
}
const circle = document.getElementById('circle'), bword = document.getElementById('bword');
if (circle && bword && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
  let inhale = true;
  const breathe = () => { circle.style.transform = inhale ? 'scale(1)' : 'scale(.7)'; bword.textContent = inhale ? (lang === 'ar' ? 'شهيق' : 'Breathe in') : (lang === 'ar' ? 'زفير' : 'Breathe out'); inhale = !inhale; };
  breathe(); setInterval(breathe, 4000);
}

// The tour: the phone shows the screen for the step in the middle of the window. On a phone the
// sticky phone is hidden and each step gets its own copy of its screen instead.
const tour = document.querySelector('.tour');
if (tour) {
  const steps = [...tour.querySelectorAll('.tour-steps li')];
  const shots = [...tour.querySelectorAll('.tour-phone .scr')];
  steps.forEach((li, i) => {
    const box = document.createElement('div'); box.className = 'shot'; box.setAttribute('aria-hidden', 'true');
    const ph = document.createElement('div'); ph.className = 'phone';
    const copy = shots[i].cloneNode(true); copy.classList.add('on');
    ph.appendChild(copy); box.appendChild(ph); li.appendChild(box);
  });
  const show = (i) => { steps.forEach((s, k) => s.classList.toggle('on', k === i)); shots.forEach((s, k) => s.classList.toggle('on', k === i)); };
  show(0);
  if ('IntersectionObserver' in window) {
    const io = new IntersectionObserver((entries) => { entries.forEach((e) => { if (e.isIntersecting) show(steps.indexOf(e.target)); }); }, { rootMargin: '-45% 0px -45% 0px' });
    steps.forEach((s) => io.observe(s));
  }
}

const topBar = document.getElementById('top');
addEventListener('scroll', () => topBar.classList.toggle('scrolled', scrollY > 8), { passive: true });
