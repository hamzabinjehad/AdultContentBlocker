// A page full of adult pictures closes as a whole (content/visual.js HisnPageEvidence), and its
// site is then judged more strictly for a while (visual/broker.js, visual/decisions.js).
let checks = 0;
const check = (ok, label) => { checks++; if (!ok) throw new Error(label); };

const { adultDecision, visualPreferences, pageEscalates, PAGE_EVIDENCE, STRICT_SITE_MS, n017Decision, N017_THRESHOLDS } = await import('../visual/decisions.js');

// ── The rule ────────────────────────────────────────────────────────────
check(PAGE_EVIDENCE.minAdult === 3 && PAGE_EVIDENCE.minShare === 0.25, 'three adult, and a quarter of what was checked');
check(!pageEscalates(2, 2), 'two adult pictures are not yet a page');
check(pageEscalates(3, 3) && pageEscalates(3, 12), 'three adult out of twelve is enough');
check(!pageEscalates(3, 13), 'three adult in a long clean feed is not');
check(!pageEscalates(4, 3) && !pageEscalates(3, 0) && !pageEscalates(NaN, 4), 'nonsense never closes a page');

// ── The same numbers in the page script ─────────────────────────────────
const replaced = [], told = [];
let href = 'https://pics.example/gallery/1';
globalThis.location = { get href() { return href; }, replace: (url) => replaced.push(url) };
globalThis.chrome = { runtime: { getURL: (path) => `chrome-extension://unlure/${path}`,
  sendMessage: (message) => { told.push(message); return Promise.resolve({ ok: true }); } } };
load('../content/visual.js');
const E = globalThis.HisnPageEvidence;
check(!!E && E.escalates(3, 12) && !E.escalates(3, 13) && !E.escalates(2, 2), 'the page script uses the same rule');
for (const [a, c] of [[3, 3], [3, 12], [3, 13], [2, 2], [5, 20], [5, 21]]) {
  check(E.escalates(a, c) === pageEscalates(a, c), `page script and decisions agree on ${a} of ${c}`);
}
const node = () => ({});
const clean = Array.from({ length: 8 }, node);
for (const n of clean) E.record(n, false);
E.record('https://cdn.example/a.jpg', true);
E.record('https://cdn.example/a.jpg', true);
const video = node();
E.record(video, false);
check(replaced.length === 0 && E.counts().adult === 1 && E.counts().checked === 10, 'each picture counts once; clean pictures dilute');
E.record(video, true);
check(E.counts().adult === 2 && E.counts().checked === 10, 'a video that turns adult later counts as adult, once');
// A new address starts over: the earlier hits do not carry onto another route.
href = 'https://pics.example/gallery/2';
E.record(node(), true); E.record(node(), true);
check(replaced.length === 0 && E.counts().adult === 2 && E.counts().checked === 2, 'a new address starts the count again');
href = 'https://pics.example/gallery/2#comments';
E.record(node(), true);
check(replaced.length === 1 && replaced[0] === 'chrome-extension://unlure/blocked.html?reason=pictures',
  'the third adult picture closes the page with the picture reason (a #fragment is the same page)');
check(told.length === 1 && told[0].type === 'visualPageAdult' && Object.keys(told[0]).length === 1,
  'the extension is told only that this page proved adult: no address, no picture');
E.record(node(), true);
check(replaced.length === 1 && told.length === 1, 'a page closes once');

// ── A stricter bar on that site ─────────────────────────────────────────
const scores = (porn, hentai, sexy) => {
  const neutral = Math.max(0, 1 - porn - hentai - sexy);
  return [['Porn', porn], ['Hentai', hentai], ['Sexy', sexy], ['Neutral', neutral], ['Drawing', 0]]
    .map(([className, probability]) => ({ className, probability }));
};
const swimwear = scores(0.05, 0, 0.85), half = scores(0.45, 0.10, 0.10), plain = scores(0.02, 0, 0.10);
check(!adultDecision(swimwear).block && !adultDecision(half).block, 'ordinarily, suggestive and half-sure pictures stay');
check(adultDecision(swimwear, true).block && adultDecision(half, true).block, 'on a strict site they are covered');
check(!adultDecision(plain, true).block, 'an ordinary picture stays even there');
check(adultDecision(scores(0.9, 0, 0)).block && adultDecision(scores(0.9, 0, 0), true).block, 'a clear adult picture is covered either way');
check(visualPreferences({ strict: true }).strict === true && !('strict' in visualPreferences({})),
  'strictness is part of the preferences only when on (so cached verdicts never mix)');

// N017's two bars: Wingman's "neutral" point, and the 4.4% point on a strict site.
check(N017_THRESHOLDS.normal === 0.834 && N017_THRESHOLDS.strict === 0.5341, 'N017 uses its published operating points');
check(n017Decision(0.9).block && !n017Decision(0.6).block && n017Decision(0.6, true).block && !n017Decision(0.3, true).block,
  'N017 covers above its bar, and lower on a strict site');
check(n017Decision(0.834).block && n017Decision(0.9).model === 'n017' && n017Decision(0.9).scores.unsafe === 0.9, 'the bar itself covers; the score is kept');
check(n017Decision(NaN) === null && n017Decision(1.2) === null && n017Decision(-0.1) === null, 'a broken score is never a verdict');

// Safari starts on WebAssembly (N017's GPU set-up there took 26.7 s); a remembered fallback still wins.
const { safariBackend } = await import('../visual/decisions.js');
check(safariBackend('auto') === 'wasm' && safariBackend('wasm') === 'wasm' && safariBackend('cpu') === 'cpu', 'Safari starts on WebAssembly');

// The broker remembers the site, not the address, for STRICT_SITE_MS.
const { strictFor, markStrict, handleVisualMessage } = await import('../visual/broker.js');
const t0 = 1_800_000_000_000;
check(!strictFor('https://pics.example/x', t0), 'no site is strict to begin with');
check(markStrict('https://www.pics.example/gallery/2', t0), 'a closed page marks its site');
check(strictFor('https://pics.example/other', t0 + 1000) && strictFor('http://www.pics.example/', t0 + 1000), 'every page of that site is strict');
check(!strictFor('https://news.example/', t0 + 1000), 'other sites are not');
check(!strictFor('https://pics.example/x', t0 + STRICT_SITE_MS + 1), 'and it wears off');
check(!markStrict('chrome-extension://abc/page.html', t0) && !markStrict('not a url', t0), 'only web sites are marked');
chrome.runtime.id = 'unlure';
const reply = await handleVisualMessage({ type: 'visualPageAdult' },
  { id: 'unlure', tab: { id: 4, url: 'https://tube.example/watch' }, frameId: 0, url: 'https://tube.example/watch' });
check(reply.ok === true && strictFor('https://tube.example/next'), 'the page script\'s message marks the site');
const foreign = await handleVisualMessage({ type: 'visualPageAdult' },
  { id: 'other', tab: { id: 4, url: 'https://elsewhere.example/' }, frameId: 0, url: 'https://elsewhere.example/' });
check(foreign.ok !== true && !strictFor('https://elsewhere.example/'), 'another extension cannot mark a site');

print(`  ${checks}/${checks} page evidence checks passed`);
