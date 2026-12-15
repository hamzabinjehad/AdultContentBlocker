import { enabled, visualPreferences, validateCapture, presentationPreferences, BACKEND_MEMO_KEY, backendMemo, startingBackend,
  safariBackend, STRICT_SITE_MS } from './decisions.js';
import { VisualVerdictCache } from './verdict-cache.js';
import { captureFromURL, fetchableImageURL } from './fetch-capture.js';
import { captureVideoFromURL, captureVideoFrameAt } from './video-capture.js';
let creation;
let localEngine;
let recovery;
let pendingRecoveryClose;
let recoveryBlocked = false;
let localStalled = false;
let preparation;
export const VISUAL_RESPONSE_TIMEOUT_MS = 45000;
export const VISUAL_HASH_TIMEOUT_MS = 1000;
export const MAX_VISUAL_PENDING_REQUESTS = 12;
export const MAX_VISUAL_FRAME_PENDING_REQUESTS = 6;
const verdictCache = new VisualVerdictCache();

/**
 * Sites judged strictly: host -> until (ms). A page of the site was closed
 * because its pictures proved it adult (content/visual.js counts them), so for
 * STRICT_SITE_MS its pictures meet a lower bar (decisions.js adultDecision).
 * Kept in memory only: a host, never an address, and gone when the browser's
 * extension process ends. The idea is Wingman Jr.'s per-site trust zones.
 */
const strictSites = new Map();
const MAX_STRICT_SITES = 200;
function hostOf(url) {
  const match = /^https?:\/\/(?:[^/?#@]*@)?(\[[^\]]+\]|[^/?#:]+)/i.exec(typeof url === 'string' ? url : '');
  return match ? match[1].toLowerCase().replace(/^www\./, '') : null;
}
export function strictFor(url, now = Date.now()) {
  const host = hostOf(url);
  if (!host) return false;
  const until = strictSites.get(host);
  if (until === undefined) return false;
  if (until > now) return true;
  strictSites.delete(host);
  return false;
}
export function markStrict(url, now = Date.now()) {
  const host = hostOf(url);
  if (!host) return false;
  strictSites.delete(host);
  strictSites.set(host, now + STRICT_SITE_MS);
  while (strictSites.size > MAX_STRICT_SITES) strictSites.delete(strictSites.keys().next().value);
  return true;
}

/**
 * Which model estimates women and men in this build.
 *
 * FaceRes (Human's face description model, the one HaramBlur also relies on)
 * separates women from men far better than the small 64x64 classifier: on the
 * 2026-11-19 picture set its AUC was 0.97 against 0.80, and it covered 87% of
 * women while wrongly covering 25% of men, against 76% and 55%
 * (docs/ANDROID_VISUAL_ACCURACY_2026-11-19.md). It is 7 MB, so a build may
 * leave it out; this asks the build itself once, and falls back to the small
 * classifier when the model is not in the package. Never a setting: a person
 * cannot pick the weaker model by accident.
 */
let appearance = null;
let probing = null;
export function resolveAppearance() {
  probing ??= (async () => {
    try {
      const response = await fetch(api().runtime.getURL('visual/models/faceres.json'));
      appearance = response.ok ? 'faceres' : 'oarriaga';
    } catch { appearance = 'oarriaga'; }
    return appearance;
  })();
  return probing;
}
const withModel = (state) => ({ ...state, appearance: appearance ?? 'oarriaga' });

function cachePolicy(state) {
  return { ...visualPreferences(withModel(state)), ...presentationPreferences(state),
    desiredRevision: Number.isSafeInteger(state?.desiredRevision) ? state.desiredRevision : null };
}
const requests = new Set();
const cancelled = () => ({ state: 'unknown', reason: 'cancelled' });
function cancelRequests(predicate = () => true) {
  for (const request of requests) if (predicate(request)) {
    request.cancelled = true;
    request.resolveCancel?.(cancelled());
  }
}
const disabled = () => ({ state: 'disabled', available: supported(), supportedPersonModes: ['off', 'all', 'female', 'male'] });
function api() { return globalThis.browser ?? globalThis.chrome; }
function supported() { return typeof document !== 'undefined' || !!api()?.offscreen?.createDocument; }
/** Whether this runtime can host the local engine at all. A content script uses
 *  it to keep the pre-display gate OFF instead of blanking media forever on a
 *  browser that will never produce a verdict. Exposed without touching models. */
export function visualSupported() { return supported(); }
const version = () => { try { return api().runtime.getManifest().version; } catch { return ''; } };
let savedBackend = null;
async function engine() {
  if (!localEngine) localEngine = (async () => {
    // Skip a backend this build already found unusable here (decisions.js).
    try { savedBackend = (await api().storage.local.get(BACKEND_MEMO_KEY))?.[BACKEND_MEMO_KEY] ?? null; } catch { savedBackend = null; }
    const module = await import('./engine.bundle.js');
    const base = api().runtime.getURL('visual/'), starting = startingBackend(savedBackend, version());
    if (!base.startsWith('safari-web-extension:')) return module.createVisualEngine({ baseURL: base, backend: starting });
    // Safari: WebAssembly answers first; the GPU takes over from a worker once
    // warm (visual/hybrid.js), unless this version already found it unusable.
    const local = module.createVisualEngine({ baseURL: base, backend: safariBackend(starting) });
    if (typeof Worker !== 'function') return local;
    const { createHybridEngine, workerClient } = await import('./hybrid.js');
    const gpuRefused = savedBackend?.version === version() && Array.isArray(savedBackend.refused) && savedBackend.refused.includes('webgl');
    return createHybridEngine({ local, startWorker: () => workerClient(`${base}gpu-worker.js`), gpuRefused });
  })();
  return localEngine;
}
function rememberBackend(instance) {
  try {
    const memo = backendMemo(instance.status(), version(), savedBackend);
    if (!memo) return;
    savedBackend = memo;
    void api().storage.local.set({ [BACKEND_MEMO_KEY]: memo }).catch(() => {});
  } catch { /* Only a faster start next time. */ }
}
async function offscreen(request) {
  const chrome = api();
  if (recovery) await recovery;
  if (request?.cancelled) return;
  if (recoveryBlocked) {
    // Never create another model context until destruction of the previous
    // one is actually confirmed. A late close may have completed meanwhile.
    if (pendingRecoveryClose || await chrome.offscreen.hasDocument()) throw new Error('engine-recovery-failed');
    recoveryBlocked = false;
  }
  if (!creation) creation = (async () => {
    if (await chrome.offscreen.hasDocument()) return;
    if (request?.cancelled) return;
    verdictCache.clear();
    await chrome.offscreen.createDocument({ url: 'visual/offscreen.html', reasons: ['WORKERS'],
      justification: 'Run opted-in on-device visual models without uploading webpage media' });
  })().finally(() => { creation = undefined; });
  return creation;
}

function bounded(promise, milliseconds, onTimeout) {
  let timer;
  return Promise.race([
    promise,
    new Promise((_, reject) => {
      timer = setTimeout(() => {
        onTimeout?.();
        reject(new Error('inference-timeout'));
      }, milliseconds);
    }),
  ]).finally(() => clearTimeout(timer));
}

function recoverStalledEngine(origin) {
  if (recovery) return recovery;
  verdictCache.clear();
  cancelRequests(request => request !== origin);
  if (typeof document !== 'undefined') {
    // Safari shares its background document with the broker. A timeout does
    // not prove its model stopped, so do not start overlapping local engines.
    localStalled = true;
    return;
  }
  recoveryBlocked = true;
  recovery = (async () => {
    try {
      await bounded((async () => {
        if (await api().offscreen.hasDocument()) {
          pendingRecoveryClose = api().offscreen.closeDocument();
          try { await pendingRecoveryClose; }
          finally { pendingRecoveryClose = undefined; }
        }
        if (await api().offscreen.hasDocument()) throw new Error('engine-recovery-failed');
      })(), 5000);
      recoveryBlocked = false;
    } catch { /* Keep recovery blocked until absence is confirmed. */ }
  })().finally(() => { recovery = undefined; });
  return recovery;
}
async function relay(operation, payload = {}) {
  // Include fingerprinting/context setup in the same bounded request budget;
  // a burst of captures must not allocate unbounded concurrent hash buffers.
  if (operation === 'inspect') {
    const inspections = [...requests].filter(request => request.operation === 'inspect');
    if (inspections.length >= MAX_VISUAL_PENDING_REQUESTS
        || inspections.filter(request => request.scope === payload.scope).length >= MAX_VISUAL_FRAME_PENDING_REQUESTS
        || inspections.some(request => request.key === payload.key)) return { state: 'unknown', reason: 'queue-full' };
  }
  const request = { key: payload.key, scope: payload.scope, operation, cancelled: false };
  let ticket = operation === 'inspect' ? verdictCache.begin(payload.cachePolicy) : null, fingerprint;
  const cancellation = new Promise(resolve => { request.resolveCancel = resolve; });
  requests.add(request);
  function identified(result) {
    if (!result || typeof result !== 'object') return result;
    // Only the broker's bounded SHA-256 of these exact decoded pixels and
    // policy can identify a repeat. Never trust an engine-supplied identity or
    // let a canceled/stale policy ticket attach one to a late reply.
    const { captureKey: _ignored, ...reply } = result;
    if (operation === 'inspect' && result.state === 'ready' && !request.cancelled
        && verdictCache.current(ticket) && /^[a-f0-9]{64}$/.test(fingerprint ?? '')) reply.captureKey = fingerprint;
    return reply;
  }
  try {
    let result, instance;
    if (typeof document !== 'undefined') {
      if (localStalled) return { state: 'failed', reason: 'engine-restart-required' };
      instance = await engine();
    } else await offscreen(request);
    if (request.cancelled) return cancelled();
    if (operation === 'inspect') {
      ticket = verdictCache.refresh(ticket);
      fingerprint = await bounded(Promise.race([
        verdictCache.fingerprint(payload.capture, ticket, payload.preferences, payload.mediaKind),
        cancellation.then(() => null),
      ]), VISUAL_HASH_TIMEOUT_MS).catch(() => null);
      if (request.cancelled) return cancelled();
      const cached = verdictCache.get(ticket, fingerprint);
      if (cached) return identified(cached);
    }
    const work = instance ? operation === 'inspect'
      ? instance.inspect(payload.key, payload.capture, payload.preferences)
      : operation === 'prepare' ? instance.prepare(payload.preferences).then(() => instance.status(payload.preferences))
      : instance.status(payload.preferences)
      : api().runtime.sendMessage({ target: 'hisn-visual-engine', operation, ...payload });
    result = ['inspect', 'prepare'].includes(operation)
      ? await bounded(Promise.race([work, cancellation]), VISUAL_RESPONSE_TIMEOUT_MS,
        () => { if (!request.cancelled) recoverStalledEngine(request); }) : await work;
    // A closed port or a rejected sender resolves undefined, not an error. Never
    // turn that silence into an "unknown" that the page treats as a verdict.
    if (instance) rememberBackend(instance);
    if (result == null) throw new Error('engine-unreachable');
    if (!request.cancelled && operation === 'inspect') verdictCache.put(ticket, fingerprint, result, payload.preferences);
    return request.cancelled ? cancelled() : identified(result);
  } catch (error) {
    if (request.cancelled && error?.message === 'inference-timeout') return cancelled();
    throw error;
  } finally {
    requests.delete(request);
  }
}
// A video needs a document to play in: the offscreen page on Chromium, this
// page itself where the broker already runs in one. Bounded like any request.
// With a playback time, the frame at that time of a copy that follows the
// page's video; without one, a single early frame.
async function videoFrame(url, at) {
  const timed = Number.isFinite(at) && at >= 0;
  try {
    if (typeof document !== 'undefined') return await (timed ? captureVideoFrameAt(url, at) : captureVideoFromURL(url));
    await offscreen({ cancelled: false });
    const reply = await bounded(api().runtime.sendMessage({ target: 'hisn-visual-engine', operation: 'captureVideo', url,
      ...(timed ? { at } : {}) }), 20000);
    return reply && !reply.failed && typeof reply.rgba === 'string' ? { width: reply.width, height: reply.height, rgba: reply.rgba } : null;
  } catch { return null; }
}
// Waiting for an already-started creation is not consent to start a new one.
// Cleanup may arrive while hasDocument is still false, or after another
// cleanup closes it. Never use the context-creating relay for cancellations.
async function existingOffscreen() {
  if (recovery) await recovery;
  if (pendingRecoveryClose) return false;
  if (creation) {
    try { await creation; } catch { /* Still check for a partially created document. */ }
  }
  const exists = !!api()?.offscreen?.hasDocument && await api().offscreen.hasDocument();
  if (!exists) verdictCache.clear();
  return exists;
}
// Disable without waking/creating a model context. Chromium closes the private
// document and its frames; Safari cancels queued work in the existing page.
export async function disableVisualEngine() {
  preparation = undefined;
  verdictCache.clear();
  cancelRequests();
  if (typeof document !== 'undefined') {
    if (localEngine) (await localEngine).disable();
  } else if (await existingOffscreen()) {
    await api().offscreen.closeDocument();
  }
}
// Only the trusted background reconciliation calls this after opt-in. Status
// requests never call prepare: opening a popup does not opt into models.
export function prepareVisualEngine(state = {}) {
  if (!supported() || !enabled(state)) return Promise.resolve(disabled());
  if (appearance === null) return resolveAppearance().then(() => prepareVisualEngine(state));
  const policy = JSON.stringify(cachePolicy(state));
  if (preparation?.policy === policy) return preparation.promise;
  cancelRequests(request => request.operation === 'prepare');
  const current = { policy };
  current.promise = relay('prepare', { preferences: visualPreferences(withModel(state)) })
    .catch(() => ({ state: 'failed', reason: 'engine-unreachable' }))
    .finally(() => { if (preparation === current) preparation = undefined; });
  preparation = current;
  return current.promise;
}
export async function cancelVisualTab(tabId) {
  if (!Number.isInteger(tabId) || tabId < 0) return;
  const prefix = `${tabId}:`;
  cancelRequests(request => request.key?.startsWith(prefix));
  if (typeof document !== 'undefined') {
    if (localEngine) (await localEngine).cancelPrefix(prefix);
  } else if (await existingOffscreen()) {
    await api().runtime.sendMessage({ target: 'hisn-visual-engine', operation: 'cancelPrefix', prefix });
  }
}
export async function getVisualStatus(state = {}) {
  await resolveAppearance();
  verdictCache.begin(cachePolicy(state));
  if (!supported()) return { state: 'unavailable', available: false, reason: 'unsupported-runtime', supportedPersonModes: [] };
  if (!enabled(state)) return disabled();
  try { return await relay('status', { preferences: visualPreferences(withModel(state)) }); }
  catch { return { state: 'failed', available: true, reason: 'engine-unreachable' }; }
}
export async function handleVisualMessage(message, sender, state = {}) {
  if (message?.type === 'getVisualStatus') return getVisualStatus(state);
  const chrome = api();
  if (sender?.id !== chrome.runtime.id || !Number.isInteger(sender?.tab?.id) || sender.tab.id < 0
      || !Number.isInteger(sender.frameId) || sender.frameId < 0) return { state: 'unknown', reason: 'forbidden-sender' };
  // A page of this site proved adult by its pictures: its site is judged strictly for a while.
  if (message?.type === 'visualPageAdult') {
    const frame = markStrict(sender.url), tab = markStrict(sender.tab?.url);
    return { ok: frame || tab };
  }
  if (!/^[a-zA-Z0-9_-]{1,80}$/.test(message?.id ?? '')) return { state: 'unknown', reason: 'invalid-capture' };
  const key = `${sender.tab.id}:${sender.frameId}:${message.id}`;
  try {
    if (message.type === 'cancelVisualMedia') {
      cancelRequests(request => request.key === key);
      if (typeof document !== 'undefined') {
        if (localEngine) (await localEngine).cancel(key);
      } else if (await existingOffscreen()) {
        await api().runtime.sendMessage({ target: 'hisn-visual-engine', operation: 'cancel', key });
      }
      return cancelled();
    }
    if (!enabled(state)) { verdictCache.begin(cachePolicy(state)); return disabled(); }
    if (!supported()) return { state: 'unavailable', available: false, reason: 'unsupported-runtime' };
    // A picture or video the page could not read arrives as its address
    // alone. The extension fetches it here (a video: one early frame); from
    // then on it is an ordinary capture, validated like one.
    if (message.rgba === undefined && message.url !== undefined) {
      if (!['image', 'video'].includes(message.mediaKind) || !fetchableImageURL(message.url)) return { state: 'unknown', reason: 'invalid-capture' };
      const fetched = message.mediaKind === 'video' ? await videoFrame(message.url, message.at) : await captureFromURL(message.url);
      if (!fetched) return { state: 'unknown', reason: 'fetch-failed' };
      message = { id: message.id, mediaKind: message.mediaKind, ...fetched };
    }
    if (!validateCapture(message)) return { state: 'unknown', reason: 'invalid-capture' };
    await resolveAppearance();
    const strict = strictFor(sender.url) || strictFor(sender.tab?.url);
    const preferences = visualPreferences(withModel({ ...state, strict })), presentation = presentationPreferences(state);
    if (message.mediaKind !== undefined && !['image','video'].includes(message.mediaKind)) return {state:'unknown',reason:'invalid-media-kind'};
    if (message.mediaKind === undefined && presentation.personMedia !== 'both') return {state:'unknown',reason:'missing-media-kind'};
    const kind = message.mediaKind === 'video' ? 'videos' : 'images';
    if (presentation.personMedia !== 'both' && presentation.personMedia !== kind) preferences.personBlur = 'off';
    if (!preferences.inspectVisual && preferences.personBlur === 'off') return {state:'disabled',reason:'media-excluded'};
    return await relay('inspect', { key,
      capture: { id: message.id, width: message.width, height: message.height, rgba: message.rgba },
      preferences, mediaKind: message.mediaKind, scope: `${sender.tab.id}:${sender.frameId}`, cachePolicy: cachePolicy(state) });
  } catch (error) { return { state: 'failed', reason: error?.message === 'inference-timeout'
    ? 'inference-timeout' : 'engine-unreachable' }; }
}
