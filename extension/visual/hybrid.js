/**
 * Safari's picture engine: WebAssembly first, the GPU once it is warm.
 *
 * Measured on an iPhone 11 (Safari, 7 Dec 2026): N017 takes 286 ms a picture
 * on WebAssembly and 70 ms on the GPU, and Marqo (the second opinion on
 * borderline pictures) 200 ms on the GPU but far too long on WebAssembly. The
 * GPU's programs take 21 to 37 s to compile, and while they compile the
 * phone's WebAssembly checks slow from 0.3 s to about 4 s a picture. So the
 * page engine (WebAssembly) answers from the start, and the GPU copy is built
 * in a worker only after IDLE_MS without a picture to check. When the worker
 * reports the GPU ready it takes every request and the page engine frees its
 * models. If the worker fails, stalls or turns out not to be on the GPU, the
 * page engine takes over again and the GPU is not tried again (`refusedGpu`;
 * the broker remembers it per extension version).
 *
 * A slow phone does not wait for the idle moment. Measured on the same iPhone
 * 11 in a slowed state (Safari at 30 frames a second, 7 Dec 2026): WebAssembly
 * took 5.2 s a picture while the GPU stayed at 0.3 s. On a page full of
 * pictures there is then no idle moment for a long time, so after SLOW_COUNT
 * pictures in a row that each took SLOW_MS or longer the GPU copy is built at
 * once, pictures waiting or not. New pictures then wait for it (up to HOLD_MS)
 * instead of going to the page engine: on that phone, with both at work, one
 * WebAssembly picture took 157 s and the GPU copy was still not ready after
 * three minutes.
 *
 * `local` is a visual engine (engine.js); `startWorker()` returns an object with
 * the same calls, each answering a promise (visual/gpu-worker.js behind it).
 */
export const IDLE_MS = 3000;
export const WARM_TIMEOUT_MS = 120000;
export const WORKER_REPLY_TIMEOUT_MS = 30000;
export const SLOW_MS = 1500;
export const SLOW_COUNT = 2;
export const HOLD_MS = 60000;
const GPU_BACKENDS = ['webgl', 'webgpu'];

function within(promise, ms) {
  let timer;
  return Promise.race([promise, new Promise((_, reject) => { timer = setTimeout(() => reject(new Error('worker-timeout')), ms); })])
    .finally(() => clearTimeout(timer));
}

export function createHybridEngine({ local, startWorker, idleMs = IDLE_MS, warmTimeoutMs = WARM_TIMEOUT_MS,
  replyTimeoutMs = WORKER_REPLY_TIMEOUT_MS, gpuRefused = false,
  slowMs = SLOW_MS, slowCount = SLOW_COUNT, holdMs = HOLD_MS, now = () => Date.now() } = {}) {
  let mode = gpuRefused ? 'refused' : 'local';   // local | warming | gpu | refused
  let worker = null;
  let workerStatus = null;
  let lastPreferences = null;
  let inflight = 0;
  let idleTimer = null;
  let disabled = false;
  // When the page engine last finished a picture, and how many in a row were slow.
  let lastDone = null;
  let slowRun = 0;
  // While a slow page engine waits for the GPU copy: what new pictures wait on.
  let hold = null;

  function giveUp() {
    mode = 'refused';
    clearTimeout(idleTimer);
    try { worker?.terminate(); } catch { /* already gone */ }
    worker = null; workerStatus = null;
  }

  function scheduleWarm() {
    if (mode !== 'local' || disabled) return;
    clearTimeout(idleTimer);
    idleTimer = setTimeout(() => { void warm(); }, idleMs);
  }

  async function warm(busy = false) {
    if (mode !== 'local' || disabled || (inflight > 0 && !busy) || !lastPreferences?.inspectVisual) {
      if (mode === 'local' && inflight > 0) scheduleWarm();
      return;
    }
    clearTimeout(idleTimer);
    mode = 'warming';
    let release = null;
    if (busy) {
      const settled = new Promise(resolve => { release = resolve; });
      let timer;
      hold = Promise.race([settled, new Promise(resolve => { timer = setTimeout(resolve, holdMs); })]).finally(() => { clearTimeout(timer); hold = null; });
    }
    try {
      worker = startWorker();
      const status = await within(worker.prepare(lastPreferences), warmTimeoutMs);
      if (mode !== 'warming') return;
      if (status?.state !== 'ready' || !GPU_BACKENDS.includes(status.backend) || status.adultModel !== 'n017') throw new Error('worker-not-on-gpu');
      workerStatus = status;
      mode = 'gpu';
      try { local.release?.(); } catch { /* the page copy only frees memory */ }
    } catch {
      if (mode === 'warming') giveUp();
    } finally { release?.(); }
  }

  // The GPU copy answers; a failure or silence hands the work back for good.
  async function onWorker(call, fallback) {
    try {
      const result = await within(call(), replyTimeoutMs);
      if (result?.state === 'failed') throw new Error(result.reason || 'worker-failed');
      return result;
    } catch {
      giveUp();
      return fallback();
    }
  }

  async function localCall(call) {
    inflight++;
    try { return await call(); } finally { inflight--; scheduleWarm(); }
  }

  // The page engine judges one picture at a time, so a picture's own time runs
  // from when it was asked for or when the one before it finished, whichever
  // is later. The first picture is left out: it also pays for loading the models.
  async function localInspect(key, capture, preferences) {
    if (hold) {
      await hold;
      if (mode === 'gpu') return inspect(key, capture, preferences);
    }
    const asked = now();
    try { return await localCall(() => local.inspect(key, capture, preferences)); }
    finally {
      const done = now();
      if (lastDone !== null && preferences?.inspectVisual) {
        slowRun = done - Math.max(asked, lastDone) >= slowMs ? slowRun + 1 : 0;
        if (slowRun >= slowCount && mode === 'local') void warm(true);
      }
      lastDone = done;
    }
  }

  function inspect(key, capture, preferences) {
      if (preferences?.inspectVisual) lastPreferences = preferences;
      if (mode === 'gpu') {
        return onWorker(() => worker.inspect(key, capture, preferences), () => localInspect(key, capture, preferences))
          .then(result => {
            // Keep the reported status current (Marqo finishes loading after the switch).
            if (mode === 'gpu') worker.status(preferences).then(status => { if (status && mode === 'gpu') workerStatus = status; }).catch(() => {});
            return result;
          });
      }
      return localInspect(key, capture, preferences);
  }

  return {
    inspect,
    async prepare(preferences) {
      disabled = false;
      if (preferences?.inspectVisual) lastPreferences = preferences;
      if (mode === 'gpu') {
        return onWorker(async () => { const status = await worker.prepare(preferences); workerStatus = status; return status; },
          () => localCall(() => local.prepare(preferences)));
      }
      const result = await localCall(() => local.prepare(preferences));
      return result;
    },
    status(preferences) {
      const base = mode === 'gpu' && workerStatus ? { ...workerStatus } : local.status(preferences);
      return { ...base, engine: mode === 'gpu' ? 'gpu-worker' : 'page', gpu: mode,
        ...(mode === 'refused' ? { refused: [...new Set([...(base.refused ?? []), 'webgl'])] } : {}) };
    },
    cancel(key) { local.cancel(key); worker?.cancel(key); },
    cancelPrefix(prefix) { local.cancelPrefix(prefix); worker?.cancelPrefix(prefix); },
    disable() {
      disabled = true; clearTimeout(idleTimer);
      local.disable(); worker?.disable();
    },
    get mode() { return mode; },
  };
}

/** The page side of visual/gpu-worker.js: the engine's calls as messages. */
export function workerClient(url) {
  const worker = new Worker(url, { type: 'module' });
  const waiting = new Map();
  let next = 1;
  const failAll = (reason) => { for (const { reject } of waiting.values()) reject(new Error(reason)); waiting.clear(); };
  worker.onmessage = ({ data }) => {
    const entry = waiting.get(data?.id);
    if (!entry) return;
    waiting.delete(data.id);
    if (data.error) entry.reject(new Error(data.error)); else entry.resolve(data.result);
  };
  worker.onerror = () => failAll('worker-error');
  const call = (op, fields) => new Promise((resolve, reject) => {
    const id = next++;
    waiting.set(id, { resolve, reject });
    worker.postMessage({ id, op, ...fields });
  });
  const tell = (op, fields) => { call(op, fields).catch(() => {}); };
  return {
    prepare: preferences => call('prepare', { preferences }),
    inspect: (key, capture, preferences) => call('inspect', { key, capture, preferences }),
    status: preferences => call('status', { preferences }),
    cancel: key => tell('cancel', { key }),
    cancelPrefix: prefix => tell('cancelPrefix', { prefix }),
    disable: () => tell('disable', {}),
    terminate: () => { failAll('worker-terminated'); worker.terminate(); },
  };
}
