// The background-picture check at the end of content/visual.js, in a small fake page.
let checks = 0;
const check = (ok, label) => { checks++; if (!ok) throw new Error(label); };
const flush = async () => { for (let i = 0; i < 30; i++) await Promise.resolve(); };
const timers = [];
globalThis.setTimeout = (run, delay) => { timers.push({ run, delay }); return timers.length; };
globalThis.clearTimeout = () => {};
const runTimers = async (max = 50) => { for (let i = 0; i < max && timers.length; i++) { const t = timers.shift(); t.run(); await flush(); } };

function element({ bg = null, width = 300, height = 200, top = 10, tag = 'DIV' } = {}) {
  const inline = new Map();
  return { tagName: tag, isConnected: true, offsetWidth: width, offsetHeight: height, dataset: {}, _bg: bg,
    getBoundingClientRect: () => ({ top, bottom: top + height, left: 0, right: width }),
    style: { getPropertyValue: name => inline.get(name)?.value ?? '', getPropertyPriority: name => inline.get(name)?.priority ?? '',
      setProperty: (name, value, priority = '') => inline.set(name, { value, priority }), removeProperty: name => inline.delete(name) },
    shown() { return inline.get('background-image')?.value !== 'none'; } };
}
const url = name => `url("https://pics.example/${name}.jpg")`;
const page = { adult: element({ bg: url('adult') }), clean: element({ bg: url('clean') }), again: element({ bg: url('adult') }),
  small: element({ bg: url('icon'), width: 40, height: 40 }), far: element({ bg: url('far'), top: 5000 }),
  gradient: element({ bg: 'linear-gradient(red, blue)' }), data: element({ bg: 'url("data:image/png;base64,AAAA")' }),
  broken: element({ bg: url('broken') }), image: element({ bg: url('img'), tag: 'IMG' }) };
const sent = [];
let settings = { inspectVisual: true, personBlur: 'off', available: true };
let storageListener;
globalThis.innerHeight = 800; globalThis.innerWidth = 400;
globalThis.getComputedStyle = el => ({ backgroundImage: el.shown() ? el._bg ?? 'none' : 'none' });
globalThis.MutationObserver = class { observe() {} disconnect() {} };
globalThis.document = { hidden: false, documentElement: {}, querySelectorAll: selector => selector === 'body *' ? Object.values(page) : [], addEventListener() {} };
globalThis.addEventListener = () => {};
globalThis.chrome = { storage: { onChanged: { addListener: fn => { storageListener = fn; } } }, runtime: { sendMessage: async message => {
  sent.push(message);
  if (message.type === 'getVisualSettings') return settings;
  if (message.type !== 'inspectVisualMedia') return {};
  if (message.url.includes('broken')) return { state: 'unknown', reason: 'fetch-failed' };
  return { state: 'ready', adult: { block: message.url.includes('adult'), inspected: true }, persons: { blur: false } };
} } };
load('../content/visual.js');
const scanner = globalThis.__hisnBackgroundScanner;
check(!!scanner, 'the background check starts where a page has styles');
await flush(); await runTimers(3);
const asked = sent.filter(message => message.type === 'inspectVisualMedia');
check(asked.every(message => message.mediaKind === 'image' && /^b_[a-z0-9_]+$/.test(message.id)), 'a background is sent as a picture address with a valid id');
check(asked.filter(message => message.url.includes('adult')).length === 1, 'the same address on two elements is judged once');
check(!page.adult.shown() && !page.again.shown() && page.adult.dataset.hisnBackground === 'covered', 'an adult background is taken away, on every element that shows it');
check(page.clean.shown() && page.clean.dataset.hisnBackground === undefined, 'a clean background comes back untouched');
check(page.small.shown() && !asked.some(message => message.url.includes('icon')), 'icons and sprites are left alone');
check(page.far.shown() && !asked.some(message => message.url.includes('far')), 'a background far below the screen waits');
check(page.gradient.shown() && page.data.shown() && page.image.shown(), 'gradients, inline data and <img> are not this check\'s business');
check(!page.broken.shown() && page.broken.dataset.hisnBackground === 'pending', 'a background with no verdict stays away');
await runTimers(20);
check(sent.filter(message => message.url?.includes('broken')).length === 3 && !page.broken.shown(), 'an address with no verdict is tried three times, then stays away');
// Scrolling brings the far one into view.
page.far.getBoundingClientRect = () => ({ top: 100, bottom: 300, left: 0, right: 300 });
scanner.scan(); await flush();
check(sent.some(message => message.url?.includes('far')) && page.far.shown(), 'a background that scrolls near the screen is judged then');
// People only: a person verdict covers, and settings changes start over.
storageListener({ state: { newValue: { inspectVisual: false, personBlur: 'female' } } }, 'local');
check(page.adult.shown() && page.broken.shown(), 'changing the settings gives every background back before judging again');
globalThis.chrome.runtime.sendMessage = async message => { sent.push(message);
  return message.type === 'inspectVisualMedia' ? { state: 'ready', adult: { block: false, inspected: false }, persons: { blur: message.url.includes('clean') } } : {}; };
await runTimers(3);
check(!page.clean.shown() && page.adult.shown(), 'with the people setting a background with a covered person is taken away');
storageListener({ state: { newValue: { inspectVisual: false, personBlur: 'off' } } }, 'local');
check(Object.values(page).every(el => el.shown()), 'switching the checks off gives every background back');
const before = sent.length; scanner.scan(); await flush();
check(sent.length === before, 'nothing is asked while the checks are off');
scanner.stop();
print(`  ${checks}/${checks} background picture checks passed`);
