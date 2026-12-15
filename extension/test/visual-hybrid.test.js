// Safari's engine: WebAssembly first, the GPU worker once warm (visual/hybrid.js).
// jsc has setTimeout but no clearTimeout: cancellable timers for this test.
if (typeof globalThis.clearTimeout !== 'function') {
  const raw = globalThis.setTimeout;
  globalThis.setTimeout = (fn, ms) => { const t = { off: false }; raw(() => { if (!t.off) fn(); }, ms); return t; };
  globalThis.clearTimeout = t => { if (t) t.off = true; };
}
const { createHybridEngine } = await import('../visual/hybrid.js');
let checks = 0;
const check = (ok, label) => { checks++; if (!ok) throw new Error(label); };
const wait = ms => new Promise(r => setTimeout(r, ms));
const prefs = { inspectVisual: true, personBlur: 'off' };

function fakeLocal() {
  const calls = [];
  return { calls, released: 0,
    inspect: async (key) => { calls.push(['inspect', key]); return { state: 'ready', adult: { block: false }, by: 'page' }; },
    prepare: async () => { calls.push(['prepare']); return { state: 'ready' }; },
    status: () => ({ state: 'ready', backend: 'wasm', adultModel: 'n017', refused: [] }),
    cancel() {}, cancelPrefix() {}, disable() { calls.push(['disable']); },
    release() { this.released++; } };
}
function fakeWorker({ status = { state: 'ready', backend: 'webgl', adultModel: 'n017' }, fail = false, hang = false } = {}) {
  const w = { started: 0, terminated: 0, inspected: 0,
    prepare: async () => hang ? new Promise(() => {}) : status,
    inspect: async () => { w.inspected++; if (fail) throw new Error('boom'); return { state: 'ready', adult: { block: false }, by: 'gpu' }; },
    status: async () => status, cancel() {}, cancelPrefix() {}, disable() {}, terminate() { w.terminated++; } };
  return w;
}

// 1. Starts on the page engine; after the idle wait the GPU takes over and the page frees its models.
{
  const local = fakeLocal(), w = fakeWorker(); let starts = 0;
  const h = createHybridEngine({ local, startWorker: () => { starts++; return w; }, idleMs: 20 });
  check((await h.inspect('a', {}, prefs)).by === 'page', 'first pictures go to the page engine');
  check(h.mode === 'local' && starts === 0, 'no GPU work while pictures are coming');
  await wait(60);
  check(starts === 1 && h.mode === 'gpu' && local.released === 1, 'idle: the GPU worker is built, takes over, page models freed');
  check((await h.inspect('b', {}, prefs)).by === 'gpu', 'then pictures go to the GPU');
  check(h.status(prefs).engine === 'gpu-worker' && h.status(prefs).backend === 'webgl', 'status reports the GPU worker');
}
// 2. Busy pictures keep pushing the warm-up back.
{
  const local = fakeLocal(); let starts = 0;
  const h = createHybridEngine({ local, startWorker: () => { starts++; return fakeWorker(); }, idleMs: 40 });
  for (let i = 0; i < 5; i++) { await h.inspect('k' + i, {}, prefs); await wait(15); }
  check(starts === 0, 'pictures every 15 ms: no warm-up yet');
  await wait(80);
  check(starts === 1, 'warm-up after the pictures stop');
}
// 3. A worker that is not on the GPU is refused and never tried again.
{
  const local = fakeLocal(), w = fakeWorker({ status: { state: 'ready', backend: 'wasm', adultModel: 'n017' } }); let starts = 0;
  const h = createHybridEngine({ local, startWorker: () => { starts++; return w; }, idleMs: 10 });
  await h.inspect('a', {}, prefs); await wait(40);
  check(h.mode === 'refused' && w.terminated === 1 && local.released === 0, 'worker on WebAssembly: refused, page keeps its models');
  check(h.status(prefs).refused.includes('webgl'), 'the refusal is reported so the broker remembers it');
  await h.inspect('b', {}, prefs); await wait(40);
  check(starts === 1, 'never tried again');
}
// 4. A GPU worker that fails mid-use hands the picture back to the page engine.
{
  const local = fakeLocal(), w = fakeWorker({ fail: true });
  const h = createHybridEngine({ local, startWorker: () => w, idleMs: 10 });
  await h.inspect('a', {}, prefs); await wait(40);
  check(h.mode === 'gpu', 'switched');
  const r = await h.inspect('b', {}, prefs);
  check(r.by === 'page' && h.mode === 'refused' && w.terminated === 1, 'a failed GPU answer is redone by the page engine');
}
// 5. A warm-up that never finishes is given up.
{
  const local = fakeLocal(), w = fakeWorker({ hang: true });
  const h = createHybridEngine({ local, startWorker: () => w, idleMs: 10, warmTimeoutMs: 30 });
  await h.inspect('a', {}, prefs); await wait(80);
  check(h.mode === 'refused' && w.terminated === 1, 'a stuck warm-up is abandoned');
}
// 6. Remembered refusal: no worker at all. Picture checks off: no warm-up.
{
  let starts = 0;
  const h = createHybridEngine({ local: fakeLocal(), startWorker: () => { starts++; return fakeWorker(); }, idleMs: 10, gpuRefused: true });
  await h.inspect('a', {}, prefs); await wait(40);
  check(starts === 0 && h.mode === 'refused', 'a version that found the GPU unusable never starts the worker');
  const h2 = createHybridEngine({ local: fakeLocal(), startWorker: () => { starts++; return fakeWorker(); }, idleMs: 10 });
  await h2.inspect('a', {}, { inspectVisual: false, personBlur: 'all' }); await wait(40);
  check(starts === 0 && h2.mode === 'local', 'with the adult check off there is nothing to warm');
}
// 7. A slow page engine does not wait for an idle moment: the GPU is built while pictures still come,
//    and new pictures wait for it instead of adding to the page engine's load.
{
  const local = fakeLocal(); let starts = 0, clock = 0, pageCalls = 0; let ready;
  local.inspect = async () => { pageCalls++; clock += 2000; return { state: 'ready', adult: { block: false }, by: 'page' }; };
  const w = fakeWorker(); w.prepare = () => new Promise(resolve => { ready = () => resolve({ state: 'ready', backend: 'webgl', adultModel: 'n017' }); });
  const h = createHybridEngine({ local, startWorker: () => { starts++; return w; }, idleMs: 500, slowMs: 1500, slowCount: 2, now: () => clock });
  await h.inspect('a', {}, prefs);
  await h.inspect('b', {}, prefs);
  check(starts === 0, 'the first picture pays for loading and is not counted; one slow picture is not enough');
  await h.inspect('c', {}, prefs); await wait(5);
  check(starts === 1 && h.mode === 'warming', 'two slow pictures in a row: the GPU copy is started at once');
  const held = h.inspect('d', {}, prefs); await wait(20);
  check(pageCalls === 3, 'a picture asked for during the warm-up waits; the page engine is left alone');
  ready();
  check((await held).by === 'gpu' && h.mode === 'gpu', 'the waiting picture is answered by the GPU once it is ready');
  h.disable();
}
// 7b. The wait has an end: a GPU copy that is not ready in time leaves the picture to the page engine.
{
  const local = fakeLocal(); let clock = 0;
  local.inspect = async () => { clock += 2000; return { state: 'ready', adult: { block: false }, by: 'page' }; };
  const h = createHybridEngine({ local, startWorker: () => fakeWorker({ hang: true }), idleMs: 500, slowMs: 1500, slowCount: 2, holdMs: 30, warmTimeoutMs: 200, now: () => clock });
  for (const key of ['a', 'b', 'c']) await h.inspect(key, {}, prefs);
  await wait(5);
  check((await h.inspect('d', {}, prefs)).by === 'page', 'after the longest wait the page engine answers after all');
  await wait(260);
  check(h.mode === 'refused', 'and a warm-up that never finishes is still given up');
  h.disable();
}
// 8. A queue of quick pictures is not mistaken for a slow engine, and a quick picture resets the count.
{
  const local = fakeLocal(); let starts = 0, clock = 0, cost = 300;
  local.inspect = async () => { clock += cost; return { state: 'ready', adult: { block: false }, by: 'page' }; };
  const h = createHybridEngine({ local, startWorker: () => { starts++; return fakeWorker(); }, idleMs: 500, slowMs: 1500, slowCount: 2, now: () => clock });
  await Promise.all(['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h'].map(key => h.inspect(key, {}, prefs)));
  check(starts === 0 && h.mode === 'local', 'eight pictures asked together at 0.3 s each: waiting in line is not slowness');
  cost = 2000; await h.inspect('i', {}, prefs); cost = 300; await h.inspect('j', {}, prefs); cost = 2000; await h.inspect('k', {}, prefs);
  check(starts === 0, 'slow, quick, slow: never two in a row');
  h.disable();
}
print(`  ${checks}/${checks} visual hybrid checks passed`);
