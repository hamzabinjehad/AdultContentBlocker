// Mock store — the same numbers the real app would read from UnrotStore.
// Deterministic so the mockup looks identical on every load.

function mulberry32(a) {
  return function () {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(20261210);

export const DAYS = 47;
export const BROKEN = new Set([9, 23]);      // dry, bare trees — kept, never wiped
export const BEFORE_MINUTES = 120;

// Kinds are the app's own tree art (ios/Unrot/UnrotArt.xcassets).
const KINDS = ['lemon', 'oak', 'cherry', 'pine', 'willow', 'maple', 'olive'];

export const days = [];
for (let n = 1; n <= DAYS; n++) {
  const dry = BROKEN.has(n);
  const base = 18 + n * 0.9;
  const gain = dry ? 0 : Math.round(base + rand() * 38 + (rand() < 0.12 ? 40 : 0));
  days.push({
    n,
    dry,
    today: n === DAYS,
    gain: n === DAYS ? null : gain,
    kind: KINDS[(n - 1) % KINDS.length],
    sealed: !dry && n % 10 === 0,              // every 10th clean day seals with gold
    great: !dry && gain >= 75,
  });
}

export function fmtMin(m) {
  if (m == null) return '—';
  const h = Math.floor(m / 60), r = m % 60;
  if (h === 0) return `${r} m`;
  return r === 0 ? `${h} h` : `${h} h ${r} m`;
}

export function sumTo(day) {
  return days.filter(d => d.n <= day && !d.today && d.gain != null).reduce((a, d) => a + d.gain, 0);
}
export function treesTo(day) {
  return days.filter(d => d.n <= day && !d.dry).length;
}
export function sealedTo(day) {
  return days.filter(d => d.n <= day && d.sealed).length;
}
export function streakTo(day) {
  let s = 0;
  for (let n = day; n >= 1; n--) {
    if (BROKEN.has(n)) break;
    s++;
  }
  return s;
}

// Levels — the app's own naming style: "A grove · 23 trees — A wood at 30".
export const LEVELS = [
  { at: 1, name: 'A seedling' },
  { at: 5, name: 'A young grove' },
  { at: 15, name: 'A grove' },
  { at: 30, name: 'A wood' },
  { at: 60, name: 'A forest' },
  { at: 100, name: 'An old forest' },
  { at: 200, name: 'An endless forest' },
];
export function levelFor(planted) {
  let cur = LEVELS[0], next = null;
  for (const l of LEVELS) { if (planted >= l.at) cur = l; else { next = l; break; } }
  return { cur, next };
}

// Day n ↔ real date: today (day DAYS) is the actual current date.
export function dateOfDay(n) {
  const dt = new Date();
  dt.setHours(12, 0, 0, 0);
  dt.setDate(dt.getDate() - (DAYS - n));
  return dt;
}
export function dayOfDate(dt) {
  const today = dateOfDay(DAYS);
  const diff = Math.round((today - dt) / 864e5);
  return DAYS - diff;
}
