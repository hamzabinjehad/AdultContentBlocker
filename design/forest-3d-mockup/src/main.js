import { days, DAYS, BEFORE_MINUTES, fmtMin, sumTo, treesTo, sealedTo, streakTo, levelFor, dateOfDay, dayOfDate } from './data.js';

const $ = id => document.getElementById(id);
const fmtDate = dt => dt.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' });

// ————— the painted hill: the generated backdrop + the app's own tree art —————
function mulberry32(a) {
  return function () {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const prand = mulberry32(777);
const jitter = days.map(() => ({ jx: (prand() - 0.5) * 9, jy: (prand() - 0.5) * 2.5, js: 0.9 + prand() * 0.25 }));

const layer = $('trees-layer');
const ROWS = [
  { take: 3, y: 46, size: 42 },   // back row: older, smaller, higher
  { take: 4, y: 59, size: 60 },
  { take: 5, y: 74, size: 82 },   // front row: newest, largest
];

function plantTrees(upTo) {
  const visible = days.filter(d => d.n <= upTo).slice(-12);
  const buckets = ROWS.map(() => []);
  const rem = visible.slice();
  for (let r = ROWS.length - 1; r >= 0; r--) {
    buckets[r] = rem.splice(Math.max(0, rem.length - ROWS[r].take));
  }
  layer.innerHTML = '';
  let order = 0;
  buckets.forEach((bucket, r) => {
    bucket.forEach((d, i) => {
      const j = jitter[d.n - 1];
      const x = ((i + 1) / (bucket.length + 1)) * 100 + j.jx;
      const y = ROWS[r].y + j.jy;
      const gainK = d.gain != null ? Math.min(1.25, Math.max(0.85, 0.8 + d.gain / 160)) : 1;
      const size = ROWS[r].size * gainK * j.js * (d.great ? 1.18 : 1) * (d.today ? 0.85 : 1);
      const img = document.createElement('img');
      img.src = `./trees/tree_${d.dry ? 'dry' : d.today ? 'sapling' : d.kind}.png`;
      img.alt = '';
      img.draggable = false;
      if (d.great) img.classList.add('great');
      if (d.today) img.classList.add('today-tree');
      img.style.left = `${x}%`;
      img.style.top = `${y}%`;
      img.style.width = `${size}px`;
      img.style.zIndex = String(10 + r);
      img.style.transitionDelay = `${order++ * 55}ms`;
      img.addEventListener('click', () => { showTreeTipAt(d, img); renderDayDetail(d.n); });
      layer.appendChild(img);
      requestAnimationFrame(() => requestAnimationFrame(() => img.classList.add('planted')));
      if (d.sealed) {
        const dot = document.createElement('span');
        dot.className = 'seal-dot';
        dot.style.left = `${x}%`;
        dot.style.top = `calc(${y}% + 3px)`;
        dot.style.zIndex = String(10 + r);
        dot.style.transitionDelay = `${order * 55}ms`;
        layer.appendChild(dot);
        requestAnimationFrame(() => requestAnimationFrame(() => dot.classList.add('planted')));
      }
    });
  });
}

// fireflies
{
  const ff = $('fireflies');
  const fr = mulberry32(31);
  for (let i = 0; i < 16; i++) {
    const s = document.createElement('span');
    s.className = 'ff';
    s.style.left = `${8 + fr() * 84}%`;
    s.style.top = `${8 + fr() * 50}%`;
    s.style.animationDuration = `${4 + fr() * 5}s`;
    s.style.animationDelay = `${-fr() * 6}s`;
    ff.appendChild(s);
  }
}

function showTreeTipAt(d, el) {
  const hero = $('hero');
  showTreeTip(d, el.offsetLeft, el.offsetTop, hero);
}

// ————— tree tooltip —————
const tip = $('tree-tip');
let tipTimer = 0;
function showTreeTip(d, x, y, hero) {
  tip.innerHTML = detailHTML(d);
  tip.style.left = `${Math.max(70, Math.min(x, hero.clientWidth - 70))}px`;
  tip.style.top = `${Math.max(44, y)}px`;
  tip.style.display = 'block';
  clearTimeout(tipTimer);
  tipTimer = setTimeout(() => { tip.style.display = 'none'; }, 2600);
}
function detailHTML(d) {
  const date = fmtDate(dateOfDay(d.n));
  if (d.dry) return `<b>Day ${d.n}</b> · ${date} · a dry ${d.kind} — kept, never wiped`;
  if (d.today) return `<b>Day ${d.n}</b> · today · still growing`;
  return `<b>Day ${d.n}</b> · ${date} · ${fmtMin(d.gain)} back · ${d.kind}${d.sealed ? ' · sealed' : ''}`;
}

// ————— day detail line under the hero —————
function renderDayDetail(n) {
  const d = days[n - 1];
  if (!d) { $('day-detail').innerHTML = ''; return; }
  const date = fmtDate(dateOfDay(n));
  if (d.dry) $('day-detail').innerHTML = `Dry ${d.kind} · <b>${date}</b>`;
  else if (d.today) $('day-detail').innerHTML = `Today's tree · <b>still growing</b>`;
  else $('day-detail').innerHTML = `${d.kind[0].toUpperCase() + d.kind.slice(1)} · <b>${date}</b> · ${fmtMin(d.gain)} given back`;
}

// ————— time of day —————
document.querySelectorAll('.tod button').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.tod button').forEach(b => b.setAttribute('aria-pressed', 'false'));
    btn.setAttribute('aria-pressed', 'true');
    $('hero').dataset.mood = btn.dataset.tod;
  });
});

// ————— day slider —————
const slider = $('day-slider');
slider.max = String(DAYS);
slider.value = String(DAYS);
function setDay(n, fromSlider = false) {
  n = Math.max(1, Math.min(DAYS, n));
  if (!fromSlider) slider.value = String(n);
  plantTrees(n);
  $('day-label').textContent = `Day ${n}`;
  $('day-sub').textContent = n === DAYS ? 'today' : fmtDate(dateOfDay(n));
  renderCounts(n);
  renderLevel(n);
  renderBars();
  renderDayDetail(Math.min(n, lastMeasured(n)));
  renderCalendar();
}
function lastMeasured(upTo) {
  for (let n = upTo; n >= 1; n--) if (!days[n - 1].today) return n;
  return 1;
}
slider.addEventListener('input', () => setDay(Number(slider.value), true));
$('day-minus').addEventListener('click', () => setDay(Number(slider.value) - 1));
$('day-plus').addEventListener('click', () => setDay(Number(slider.value) + 1));

// ————— counts & level —————
function renderCounts(upTo) {
  $('c-trees').textContent = String(treesTo(upTo));
  $('c-streak').textContent = String(streakTo(upTo));
  $('c-sealed').textContent = String(sealedTo(upTo));
}
function renderLevel(upTo) {
  const planted = treesTo(upTo);
  const { cur, next } = levelFor(planted);
  $('level-name').textContent = cur.name;
  $('level-rest').textContent = next
    ? `· ${planted} trees — ${next.name} at ${next.at}`
    : `· ${planted} trees — no ceiling`;
  const streak = streakTo(upTo);
  const toGo = 30 - (streak % 30 || 30) + (streak % 30 === 0 ? 0 : 0);
  const left = streak % 30 === 0 ? 30 : 30 - (streak % 30);
  $('level-sub').textContent = `Every 30th clean day in a row grows a great tree: ${left} clean day${left === 1 ? '' : 's'} to go.`;
  const floor = cur.at, span = next ? next.at - floor : 1;
  $('level-fill').style.width = `${next ? Math.round(((planted - floor) / span) * 100) : 100}%`;
}

// ————— month calendar with the real tree art —————
let calOffset = 0;   // months back from the current one
$('cal-prev').addEventListener('click', () => { calOffset++; renderCalendar(); });
$('cal-next').addEventListener('click', () => { if (calOffset > 0) { calOffset--; renderCalendar(); } });

function renderCalendar() {
  const upTo = Number(slider.value);
  const today = dateOfDay(upTo);
  const view = new Date(today.getFullYear(), today.getMonth() - calOffset, 1);
  const year = view.getFullYear(), month = view.getMonth();
  const monthName = view.toLocaleDateString('en-GB', { month: 'long' });
  const dim = new Date(year, month + 1, 0).getDate();
  const firstWd = (new Date(year, month, 1).getDay() + 6) % 7;   // Monday = 0

  let clean = 0, measured = 0;
  for (let dt = 1; dt <= dim; dt++) {
    const n = dayOfDate(new Date(year, month, dt, 12));
    if (n >= 1 && n <= upTo && !days[n - 1].today) { measured++; if (!days[n - 1].dry) clean++; }
  }
  $('cal-month').textContent = monthName;
  $('cal-sub').textContent = measured > 0 ? `${clean} of ${measured} days clean` : 'no days here yet';

  const grid = $('cal-grid');
  grid.innerHTML = '';
  for (const wd of ['M', 'T', 'W', 'T', 'F', 'S', 'S']) {
    const el = document.createElement('div');
    el.className = 'cal-wd'; el.textContent = wd;
    grid.appendChild(el);
  }
  for (let i = 0; i < firstWd; i++) grid.appendChild(document.createElement('div'));
  for (let dt = 1; dt <= dim; dt++) {
    const n = dayOfDate(new Date(year, month, dt, 12));
    const cell = document.createElement('button');
    cell.className = 'cal-cell';
    if (n < 1 || n > upTo) {
      cell.classList.add('future');
      cell.setAttribute('aria-label', `${dt} ${monthName}, no day yet`);
      cell.tabIndex = -1;
      cell.innerHTML = `<span class="dnum">${dt}</span>`;
    } else {
      const d = days[n - 1];
      const art = d.dry ? 'dry' : d.today ? 'sapling' : d.kind;
      if (d.today) cell.classList.add('today');
      cell.setAttribute('aria-label', `${dt} ${monthName}: ${d.dry ? 'dry day' : d.today ? 'today, still growing' : fmtMin(d.gain) + ' given back'}`);
      cell.innerHTML = `<img src="./trees/tree_${art}.png" alt=""><span class="dnum">${dt}</span>${d.sealed ? '<span class="seal"></span>' : ''}`;
      cell.addEventListener('click', () => {
        renderDayDetail(n);
        document.querySelectorAll('.cal-cell.today').forEach(c => c.classList.remove('today'));
        cell.classList.add('today');
      });
    }
    grid.appendChild(cell);
  }
}

// ————— range bars —————
let range = 'week';
document.querySelectorAll('.range-switch button').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.range-switch button').forEach(b => b.setAttribute('aria-pressed', 'false'));
    btn.setAttribute('aria-pressed', 'true');
    range = btn.dataset.range;
    renderBars();
  });
});
function renderBars() {
  const upTo = Number(slider.value);
  const shown = days.filter(d => d.n <= upTo);
  let list, title;
  if (range === 'week') { list = shown.slice(-7); title = 'This week'; }
  else if (range === 'month') { list = shown.slice(-30); title = 'This month'; }
  else { list = shown; title = 'All time'; }
  const measured = list.filter(d => d.gain != null);
  const total = measured.reduce((a, d) => a + d.gain, 0);
  const top = Math.max(20, ...measured.map(d => d.gain));
  $('bars-title').textContent = title;
  $('bars-total').textContent = fmtMin(total);
  const wrap = $('bars');
  wrap.innerHTML = '';
  list.forEach(d => {
    const col = document.createElement('div');
    col.className = 'bar-col';
    const h = d.gain != null ? Math.max(5, Math.round((d.gain / top) * 100)) : (d.today ? 22 : 5);
    const wd = 'MTWTFSS'[(dateOfDay(d.n).getDay() + 6) % 7];
    const label = range === 'week' ? wd : (d.n % 5 === 0 ? String(d.n) : '');
    const showVal = range === 'week' && d.gain != null;
    col.innerHTML = `
      <span class="val">${showVal ? fmtMin(d.gain) : ' '}</span>
      <div class="bar-wrap"><div class="bar ${d.dry ? 'dry' : ''} ${d.today ? 'today' : ''}" style="height:${h}%"></div></div>
      <span class="lab ${d.today ? 'today' : ''}">${d.today ? 'now' : label}</span>`;
    wrap.appendChild(col);
  });
}

// ————— gauge —————
function renderGauge() {
  const measured = days.filter(d => d.gain != null).slice(-7);
  const nowAvg = Math.round(measured.reduce((a, d) => a + d.gain, 0) / Math.max(1, measured.length));
  const pct = Math.round((1 - nowAvg / BEFORE_MINUTES) * 100);
  $('gauge-now').textContent = `${nowAvg} min a day now`;
  $('gauge-num').textContent = `−${pct}%`;
  const len = 148;
  requestAnimationFrame(() => {
    const arc = $('gauge-arc');
    arc.style.transition = 'stroke-dashoffset 1.1s cubic-bezier(.2,.8,.2,1)';
    arc.style.strokeDashoffset = String(len * (1 - Math.min(1, pct / 100)));
  });
}

// ————— modals —————
function wireModal(id, opener) {
  const back = $(id);
  opener.addEventListener('click', () => back.classList.add('open'));
  back.querySelector('[data-close]').addEventListener('click', () => back.classList.remove('open'));
  back.addEventListener('click', e => { if (e.target === back) back.classList.remove('open'); });
  addEventListener('keydown', e => { if (e.key === 'Escape') back.classList.remove('open'); });
}
wireModal('modal-explain', $('btn-explain'));
wireModal('modal-seeds', $('seed-open'));

// ————— share toast —————
let toastTimer = 0;
$('btn-share').addEventListener('click', async () => {
  const text = `My Unrot forest: day ${DAYS}, ${treesTo(DAYS)} trees, ${fmtMin(sumTo(DAYS))} given back.`;
  try { await navigator.clipboard.writeText(text); } catch { /* clipboard may be unavailable */ }
  const toast = $('toast');
  toast.textContent = 'Share card copied — the forest and today’s tree, nothing else.';
  toast.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove('show'), 2400);
});

// ————— first paint —————
setDay(DAYS);
renderGauge();
window.__SCENE_READY__ = true;
