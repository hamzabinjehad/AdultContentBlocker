import * as tf from '@tensorflow/tfjs';
import { setWasmPaths } from '@tensorflow/tfjs-backend-wasm';
import { load as loadNSFW } from 'nsfwjs/core';
import { MobileNetV2Model } from 'nsfwjs/models/mobilenet_v2';
import Human from '@vladmandic/human';
import { adultDecision, n017Decision, needsSecondOpinion, withSecondOpinion, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision, squareFrame, unpadFaces,
  visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction } from './decisions.js';
import { LocalInferenceQueue } from './queue.js';

// WebGL is the fastest browser backend when the platform exposes a usable
// context. WebAssembly is the fast fallback where it does not (an unattached
// Android WebView has no GPU surface), and the plain JS CPU backend is last.
// A requested backend is tried first, then the rest of this ladder, so a
// missing graphics or WASM capability degrades instead of disabling the layer.
const BACKENDS = Object.freeze(['webgl', 'wasm', 'cpu']);
// The adult model looks at a 224x224 square: NSFWJS stretches any other input
// to it. Handing it that square ourselves matters for speed, not only for
// size. The GPU backend compiles a program per input shape, and pictures on a
// page nearly all differ in size: measured in Helium, each new size cost 0.5
// to 3.7 seconds, against 20-35 ms for a shape already seen. One fixed shape
// is compiled once, at load.
const ADULT_EDGE = 224;
// Pictures that are waiting together are judged in one model call. The batch
// always has this many rows (empty ones are black), because the GPU backend
// compiles a program per input shape: one more shape, compiled once. Only on
// the GPU backend: measured in Helium, WebAssembly gains nothing from a group
// and pays for the empty rows.
const ADULT_BATCH = 4;
// The model's own output order (nsfwjs NSFW_CLASSES).
const ADULT_CLASSES = Object.freeze(['Drawing', 'Hentai', 'Neutral', 'Porn', 'Sexy']);

// The capture stretched to the model's square on a 2D canvas, the same
// stretch NSFWJS applies itself. Null where no canvas exists (the caller then
// passes the capture as it is, which NSFWJS resizes on its own).
function adultSquare(bytes, width, height) {
  if (width === ADULT_EDGE && height === ADULT_EDGE) return null;
  if (typeof OffscreenCanvas !== 'function' || typeof ImageData !== 'function') return null;
  const source = new OffscreenCanvas(width, height), square = new OffscreenCanvas(ADULT_EDGE, ADULT_EDGE);
  try {
    const from = source.getContext('2d'), to = square.getContext('2d', { willReadFrequently: true });
    if (!from || !to) return null;
    from.putImageData(new ImageData(new Uint8ClampedArray(bytes.buffer, bytes.byteOffset, bytes.length), width, height), 0, 0);
    to.imageSmoothingEnabled = true; to.imageSmoothingQuality = 'medium';
    to.drawImage(source, 0, 0, ADULT_EDGE, ADULT_EDGE);
    const pixels = to.getImageData(0, 0, ADULT_EDGE, ADULT_EDGE).data;
    return new Uint8Array(pixels.buffer, pixels.byteOffset, pixels.byteLength);
  } catch { return null; }
  finally { source.width = source.height = square.width = square.height = 0; }
}

// N017 (the adult model, see decisions.js n017Decision) looks at the picture
// scaled to fit a 224px square on mid grey, with ImageNet's colour scaling, the
// way Wingman Jr. prepares it. One fixed shape, compiled once.
const N017_MEAN = [0.485, 0.456, 0.406], N017_STD = [0.229, 0.224, 0.225];
function n017Square(bytes, width, height) {
  if (typeof OffscreenCanvas !== 'function' || typeof ImageData !== 'function') return null;
  const scale = Math.min(ADULT_EDGE / width, ADULT_EDGE / height);
  const drawnWidth = width * scale, drawnHeight = height * scale;
  const source = new OffscreenCanvas(width, height), square = new OffscreenCanvas(ADULT_EDGE, ADULT_EDGE);
  try {
    const from = source.getContext('2d'), to = square.getContext('2d', { willReadFrequently: true });
    if (!from || !to) return null;
    from.putImageData(new ImageData(new Uint8ClampedArray(bytes.buffer, bytes.byteOffset, bytes.length), width, height), 0, 0);
    to.fillStyle = 'rgb(128,128,128)'; to.fillRect(0, 0, ADULT_EDGE, ADULT_EDGE);
    to.imageSmoothingEnabled = true; to.imageSmoothingQuality = 'medium';
    to.drawImage(source, 0, 0, width, height, (ADULT_EDGE - drawnWidth) / 2, (ADULT_EDGE - drawnHeight) / 2, drawnWidth, drawnHeight);
    const pixels = to.getImageData(0, 0, ADULT_EDGE, ADULT_EDGE).data;
    return new Uint8Array(pixels.buffer, pixels.byteOffset, pixels.byteLength);
  } catch { return null; }
  finally { source.width = source.height = square.width = square.height = 0; }
}

// The face detector has the same cost per input shape, and so does every
// tensor operation in front of it: measured in Helium, even a padding step
// whose input size changed per picture brought back most of the delay. So the
// square is built here, outside the model, and is always FACE_EDGE wide: the
// capture scaled to fit and centered on black. The detector, FaceRes and the
// appearance crop then each compile once.
const FACE_EDGE = 384;

function faceSquare(bytes, width, height) {
  if (typeof OffscreenCanvas !== 'function' || typeof ImageData !== 'function') return null;
  const scale = FACE_EDGE / Math.max(width, height);
  const drawnWidth = Math.max(1, Math.round(width * scale)), drawnHeight = Math.max(1, Math.round(height * scale));
  const x = Math.floor((FACE_EDGE - drawnWidth) / 2), y = Math.floor((FACE_EDGE - drawnHeight) / 2);
  const source = new OffscreenCanvas(width, height), square = new OffscreenCanvas(FACE_EDGE, FACE_EDGE);
  try {
    // Both canvases read back exactly: a GPU-backed source shifted colours by
    // up to 2 levels on the way through.
    const from = source.getContext('2d', { willReadFrequently: true }), to = square.getContext('2d', { willReadFrequently: true });
    if (!from || !to) return null;
    from.putImageData(new ImageData(new Uint8ClampedArray(bytes.buffer, bytes.byteOffset, bytes.length), width, height), 0, 0);
    to.fillStyle = '#000'; to.fillRect(0, 0, FACE_EDGE, FACE_EDGE);
    to.imageSmoothingEnabled = true; to.imageSmoothingQuality = 'high';
    to.drawImage(source, x, y, drawnWidth, drawnHeight);
    const pixels = to.getImageData(0, 0, FACE_EDGE, FACE_EDGE).data;
    return { pixels: new Uint8Array(pixels.buffer, pixels.byteOffset, pixels.byteLength), x, y, scale };
  } catch { return null; }
  finally { source.width = source.height = square.width = square.height = 0; }
}

// Marqo's NSFW model (the second opinion, see decisions.js withSecondOpinion)
// looks at the centre square of the picture scaled to 384px, the way timm
// prepares it (shortest side to 384, centre crop). It scales 0..255 itself.
// Asked on the GPU backends only: there it takes about 0.1 s a picture, on
// WebAssembly about 37 times N017's time (6.3 s against 0.17 s, measured in
// Helium), so Safari asks it only from its GPU worker (visual/hybrid.js),
// never from the WebAssembly copy in the page.
const MARQO_EDGE = 384;
const MARQO_BACKENDS = Object.freeze(['webgl', 'webgpu']);
function marqoSquare(bytes, width, height) {
  if (typeof OffscreenCanvas !== 'function' || typeof ImageData !== 'function') return null;
  const side = Math.min(width, height);
  const source = new OffscreenCanvas(width, height), square = new OffscreenCanvas(MARQO_EDGE, MARQO_EDGE);
  try {
    const from = source.getContext('2d'), to = square.getContext('2d', { willReadFrequently: true });
    if (!from || !to) return null;
    from.putImageData(new ImageData(new Uint8ClampedArray(bytes.buffer, bytes.byteOffset, bytes.length), width, height), 0, 0);
    to.imageSmoothingEnabled = true; to.imageSmoothingQuality = 'high';
    to.drawImage(source, (width - side) / 2, (height - side) / 2, side, side, 0, 0, MARQO_EDGE, MARQO_EDGE);
    const pixels = to.getImageData(0, 0, MARQO_EDGE, MARQO_EDGE).data;
    return new Uint8Array(pixels.buffer, pixels.byteOffset, pixels.byteLength);
  } catch { return null; }
  finally { source.width = source.height = square.width = square.height = 0; }
}

export function createVisualEngine({ baseURL, backend = 'auto', adultBatch = ADULT_BATCH, gatherMs = 3, groupWarmDelayMs = 1500 } = {}) {
  if (typeof baseURL !== 'string' || !baseURL.endsWith('/')) throw new Error('Missing packaged model base');
  if (!['auto', ...BACKENDS].includes(backend)) throw new Error('Unsupported visual backend');
  if (!Number.isInteger(adultBatch) || adultBatch < 1 || adultBatch > 8) throw new Error('Unsupported adult batch');
  let adult = null;
  // Which adult model is loaded: 'n017', or 'nsfwjs' where N017 could not load.
  let adultKind = null;
  // The grouped shape is compiled after the first pictures are served, not
  // before: measured in Safari on iPhone it added 0.8 to 1 second to the wait
  // for the first verdict after a start. Until it is ready, pictures are
  // judged one by one.
  let groupReady = false;
  // The second opinion on borderline pictures. Loaded in a quiet moment after
  // N017, or at the first borderline picture, whichever comes first; if it
  // cannot load, N017's verdict stands alone.
  let marqo = null;
  let marqoLoading = null;
  let marqoFailed = null;
  let human = null;
  let gender = null;
  // Whether the loaded Human instance also runs the FaceRes description model.
  let humanDescription = false;
  let backendReady = null;
  let loading = null;
  let currentState = 'loading';
  let failure = null;
  // Why the last load failed, for the status page and test runs. Never page content.
  let failureDetail = null;
  let selected = visualPreferences();
  let epoch = 0;

  // Backends that were chosen and then could not load or run the models. A
  // graphics context can be handed out and still be unusable (lost, or missing
  // what the models need): seen in Safari on iPhone, where every picture then
  // stayed unchecked. Such a backend is dropped and the next one is tried.
  const refused = new Set();
  const ladder = () => (backend === 'auto' ? BACKENDS : backend === 'cpu' ? ['cpu']
    : [backend, ...BACKENDS.filter(candidate => candidate !== backend)]).filter(candidate => !refused.has(candidate));
  async function selectBackend() {
    for (const candidate of ladder()) {
      try {
        if (candidate === 'wasm') setWasmPaths(`${baseURL}wasm/`);
        if (!(await tf.setBackend(candidate))) continue;
        await tf.ready();
        return candidate;
      } catch { /* The next backend in the ladder may still work. */ }
    }
    await tf.setBackend('cpu');
    await tf.ready();
    return 'cpu';
  }

  async function prepare(preferences, expectedEpoch = epoch) {
    if (expectedEpoch !== epoch) return;
    selected = visualPreferences(preferences);
    if (!selected.inspectVisual && selected.personBlur === 'off') return;
    if (loading) { await loading; return prepare(preferences, expectedEpoch); }
    const needAdult = selected.inspectVisual && !adult;
    const wantDescription = needsFaceres(selected);
    const needHuman = selected.personBlur !== 'off' && (!human || (wantDescription && !humanDescription));
    const needGender = needsOarriaga(selected) && !gender;
    if (!needAdult && !needHuman && !needGender) { currentState = 'ready'; return; }
    currentState = 'loading';
    failure = null;
    loading = (async () => {
      if (!backendReady) backendReady = selectBackend();
      await backendReady;
      if (expectedEpoch !== epoch) return;
      // NSFWJS's loader already runs one zero-tensor prediction as its own
      // warm-up, so the first real capture is not paying kernel startup here.
      if (needAdult) {
        // N017 first. NSFWJS (inside the bundle) only where N017 cannot load or run.
        let n017 = null;
        try {
          const graph = await tf.loadGraphModel(`${baseURL}models/n017/model.json`);
          const zero = tf.zeros([1, ADULT_EDGE, ADULT_EDGE, 3]);
          try { const out = graph.execute(zero, 'Identity_1:0'); const value = await out.data(); out.dispose();
            if (value.length !== 1 || !Number.isFinite(value[0])) throw new Error('n017-output'); }
          finally { zero.dispose(); }
          n017 = graph;
        } catch (error) { failureDetail = `n017: ${String(error?.message ?? error).slice(0, 200)}`; }
        if (expectedEpoch !== epoch) return;
        if (n017) {
          adult = n017; adultKind = 'n017'; groupReady = false;
          if (groupWarmDelayMs > 0 && typeof setTimeout === 'function') {
            let tries = 0;
            const later = () => setTimeout(() => {
              if ((queue.active || queue.pending.length) && ++tries < 30) later();
              else void loadMarqo(expectedEpoch);
            }, groupWarmDelayMs);
            later();
          }
        }
      }
      if (needAdult && !adult) {
        const model = await loadNSFW('MobileNetV2', { modelDefinitions: [MobileNetV2Model] });
        // Compile the one input shape every capture is turned into, so the
        // first picture of a page does not pay for it.
        let warm;
        try {
          warm = tf.tidy(() => tf.zeros([ADULT_EDGE, ADULT_EDGE, 4], 'int32').slice([0, 0, 0], [-1, -1, 3]));
          await model.classify(warm, 5);
        } catch { /* warm-up only */ } finally { warm?.dispose(); }
        // And the shape a group of waiting pictures is judged in.
        const warmGroup = async () => {
          let group, grouped;
          try {
            if (expectedEpoch !== epoch || adultBatch < 2 || tf.getBackend() !== 'webgl' || !model.model?.predict) return;
            group = tf.zeros([adultBatch, ADULT_EDGE, ADULT_EDGE, 3]);
            grouped = model.model.predict(group);
            await grouped.data();
            if (expectedEpoch === epoch && adult === model) groupReady = true;
          } catch { /* Pictures stay one by one. */ } finally { group?.dispose(); grouped?.dispose(); }
        };
        groupReady = false;
        adult = model; adultKind = 'nsfwjs';
        if (groupWarmDelayMs > 0 && typeof setTimeout === 'function') {
          // Wait for a quiet moment: compiling while pictures are waiting would
          // only move the delay from the first picture to a later one.
          let tries = 0;
          const later = () => setTimeout(() => {
            if ((queue.active || queue.pending.length) && ++tries < 30) later();
            else void warmGroup();
          }, groupWarmDelayMs);
          later();
        } else await warmGroup();
      }
      if (expectedEpoch !== epoch) return;
      if (needHuman) {
        const candidate = new Human({ backend: tf.getBackend(), modelBasePath: `${baseURL}models/`,
          debug: false, cacheModels: false, validateModels: true,
          async: false, warmup: 'none', skipAllowed: false, cacheSensitivity: 0,
          filter: { enabled: false, return: false }, gesture: { enabled: false },
          face: { enabled: true,
            // Evaluation runs see faces down to 0.30 so detection thresholds can be compared offline;
            // personDecision still ignores faces under 0.60, so the decision is unchanged.
            detector: { modelPath: 'blazeface.json', maxDetected: 10,
              minConfidence: selected.evaluateAppearance ? 0.30 : 0.60, iouThreshold: 0.30,
              square: false, rotation: false, return: false, skipFrames: 0, skipTime: 0 },
            mesh: { enabled: false }, attention: { enabled: false }, iris: { enabled: false },
            // FaceRes runs on Human's own aligned face crop, which is what it was trained on.
            description: wantDescription
              ? { enabled: true, modelPath: 'faceres.json', minConfidence: 0, skipFrames: 0, skipTime: 0 }
              : { enabled: false },
            emotion: { enabled: false },
            antispoof: { enabled: false }, liveness: { enabled: false }, gear: { enabled: false } },
          body: { enabled: false }, hand: { enabled: false }, object: { enabled: false },
          segmentation: { enabled: false } });
        await candidate.load();
        // Compile the detector for the one square shape now.
        let warm;
        try {
          warm = tf.tidy(() => tf.zeros([FACE_EDGE, FACE_EDGE, 3], 'int32'));
          await candidate.detect(warm);
        } catch { /* warm-up only */ } finally { warm?.dispose(); }
        // Human can resolve load() after a swallowed asset error. Do not
        // advertise a constructed object as a successfully loaded detector.
        const detector = candidate.models.stats().modelStats.find(model => model.name === 'blazeface');
        if (!detector?.loaded || !(detector.sizeLoadedWeights > 0)) throw new Error('face-model-load-failed');
        if (wantDescription) {
          const description = candidate.models.stats().modelStats.find(model => model.name === 'faceres');
          if (!description?.loaded || !(description.sizeLoadedWeights > 0)) throw new Error('face-model-load-failed');
        }
        human = candidate;
        humanDescription = wantDescription;
      }
      if (expectedEpoch !== epoch) return;
      if (needGender) gender = await tf.loadGraphModel(`${baseURL}models/gender.json`);
      currentState = 'ready';
    })().catch(error => {
      const lost = tf.getBackend?.();
      failureDetail = `${lost ?? '?'}: ${String(error?.message ?? error).slice(0, 300)}`;
      if (expectedEpoch === epoch && typeof lost === 'string' && ladder().indexOf(lost) >= 0 && ladder().length > 1) {
        // Start again on the next backend, with nothing kept from this one.
        refused.add(lost);
        marqo?.dispose(); marqo = null; marqoFailed = null;
        adult = null; adultKind = null; human = null; gender = null; humanDescription = false; backendReady = null; groupReady = false;
        return 'next-backend';
      }
      currentState = 'failed'; failure = 'model-load-failed';
      throw new Error(failure);
    }).finally(() => { loading = null; });
    if (await loading === 'next-backend') return prepare(preferences, expectedEpoch);
  }

  // The adult model's answer for several captures from a single call. Null for
  // a capture that cannot join (the caller then judges it on its own); an
  // empty result when fewer than two can. Rows hold only the 224px squares and
  // are cleared as soon as the model has read them.
  async function adultTogether(payloads) {
    const answers = payloads.map(() => null);
    if (adultKind !== 'nsfwjs' || !groupReady || adultBatch < 2 || !adult?.model?.predict || tf.getBackend() !== 'webgl') return answers;
    const rows = [];
    for (const [index, payload] of payloads.entries()) {
      const capture = payload?.capture;
      if (!visualPreferences(payload?.preferences).inspectVisual || !validateCapture(capture)) continue;
      const bytes = decodeCapture(capture.rgba);
      if (!bytes || bytes.length !== capture.width * capture.height * 4) continue;
      const square = capture.width === ADULT_EDGE && capture.height === ADULT_EDGE ? bytes
        : adultSquare(bytes, capture.width, capture.height);
      if (square !== bytes) bytes.fill(0);
      if (square) rows.push({ index, square });
    }
    if (rows.length < 2) { for (const row of rows) row.square.fill(0); return answers; }
    const size = ADULT_EDGE * ADULT_EDGE * 4;
    for (let start = 0; start < rows.length; start += adultBatch) {
      const group = rows.slice(start, start + adultBatch);
      const packed = new Uint8Array(adultBatch * size);
      group.forEach((row, at) => { packed.set(row.square, at * size); row.square.fill(0); });
      let input, output;
      try {
        input = tf.tidy(() => tf.tensor4d(packed, [adultBatch, ADULT_EDGE, ADULT_EDGE, 4], 'int32')
          .slice([0, 0, 0, 0], [-1, -1, -1, 3]).toFloat().div(255));
        output = adult.model.predict(input);
        const values = await output.data();
        if (values.length !== adultBatch * ADULT_CLASSES.length) continue;
        group.forEach((row, at) => {
          answers[row.index] = ADULT_CLASSES.map((className, k) => ({ className, probability: values[at * ADULT_CLASSES.length + k] }));
        });
      } catch { /* These captures are judged one by one instead. */ }
      finally { packed.fill(0); input?.dispose(); output?.dispose(); }
    }
    return answers;
  }

  function loadMarqo(expectedEpoch = epoch) {
    if (marqo || marqoFailed || !MARQO_BACKENDS.includes(tf.getBackend())) return Promise.resolve(marqo);
    marqoLoading ??= (async () => {
      const backendAtStart = tf.getBackend();
      try {
        const graph = await tf.loadGraphModel(`${baseURL}models/marqo/model.json`);
        const zero = tf.zeros([1, MARQO_EDGE, MARQO_EDGE, 3]);
        try { const out = graph.predict(zero); const value = await out.data(); out.dispose();
          if (value.length !== 1 || !Number.isFinite(value[0])) throw new Error('marqo-output'); }
        finally { zero.dispose(); }
        if (expectedEpoch === epoch && tf.getBackend() === backendAtStart) marqo = graph; else graph.dispose();
      } catch (error) { marqoFailed = String(error?.message ?? error).slice(0, 200); }
      return marqo;
    })().finally(() => { marqoLoading = null; });
    return marqoLoading;
  }

  async function secondOpinion(bytes, width, height, decision) {
    if (!needsSecondOpinion(decision) || !MARQO_BACKENDS.includes(tf.getBackend())) return decision;
    const model = await loadMarqo();
    if (!model) return decision;
    const square = marqoSquare(bytes, width, height);
    if (!square) return decision;
    let input, output;
    try {
      input = tf.tidy(() => tf.tensor3d(square, [MARQO_EDGE, MARQO_EDGE, 4], 'int32').slice([0, 0, 0], [-1, -1, 3])
        .toFloat().expandDims(0));
      output = model.predict(input);
      return withSecondOpinion(decision, (await output.data())[0]);
    } catch { return decision; }
    finally { input?.dispose(); output?.dispose(); square.fill(0); }
  }

  async function inferMany(payloads) {
    let together = payloads.map(() => null);
    try {
      const wanting = payloads.find(payload => visualPreferences(payload?.preferences).inspectVisual);
      if (wanting) { await prepare(wanting.preferences); together = await adultTogether(payloads); }
    } catch { /* Each capture still gets its own full check below. */ }
    const results = [];
    for (const [index, payload] of payloads.entries()) {
      try { results.push(await infer(payload, together[index])); }
      catch { results.push({ state: 'failed', reason: 'inference-failed' }); }
    }
    return results;
  }

  async function infer({ capture, preferences }, judged = null) {
    if (!validateCapture(capture)) return { state: 'unknown', reason: 'invalid-capture' };
    const prefs = visualPreferences(preferences);
    if (!prefs.inspectVisual && prefs.personBlur === 'off') return { state: 'disabled' };
    try { await prepare(prefs); } catch (error) {
      // Independent layers: a missing face asset must not throw away an adult
      // classifier that already loaded. A clean partial result is still unknown.
      if (!prefs.inspectVisual || !adult) throw error;
    }
    if (!selected.inspectVisual && selected.personBlur === 'off') return { state: 'disabled' };
    const bytes = decodeCapture(capture.rgba);
    if (!bytes || bytes.length !== capture.width * capture.height * 4) return { state: 'unknown', reason: 'invalid-capture' };
    let tensor, faceTensor;
    try {
      const whole = () => tensor ??= tf.tidy(() => tf.tensor3d(bytes, [capture.height, capture.width, 4], 'int32').slice([0, 0, 0], [-1, -1, 3]));
      let adultResult = { block: false, scores: null, inspected: false };
      let persons = { blur: false, mode: prefs.personBlur, regions: [], estimated: true };
      if (prefs.inspectVisual && adultKind === 'n017') {
        const square = n017Square(bytes, capture.width, capture.height);
        if (!square) return { state: 'unknown', reason: 'invalid-capture' };
        let input, output;
        try {
          input = tf.tidy(() => tf.tensor3d(square, [ADULT_EDGE, ADULT_EDGE, 4], 'int32').slice([0, 0, 0], [-1, -1, 3])
            .toFloat().div(255).sub(N017_MEAN).div(N017_STD).expandDims(0));
          output = adult.execute(input, 'Identity_1:0');
          const decision = n017Decision((await output.data())[0], prefs.strict === true);
          if (!decision) return { state: 'unknown', reason: 'invalid-model-output' };
          adultResult = { ...decision, inspected: true };
        } finally { input?.dispose(); output?.dispose(); square.fill(0); }
        adultResult = { ...(await secondOpinion(bytes, capture.width, capture.height, adultResult)), inspected: true };
        if (adultResult.block) return { state: 'ready', adult: adultResult, persons: { ...persons, state: 'not-inspected' } };
      } else if (prefs.inspectVisual) {
        let predictions = judged;
        if (!predictions) {
          const square = adultSquare(bytes, capture.width, capture.height);
          let input;
          try {
            input = square ? tf.tidy(() => tf.tensor3d(square, [ADULT_EDGE, ADULT_EDGE, 4], 'int32').slice([0, 0, 0], [-1, -1, 3])) : null;
            predictions = await adult.classify(input ?? whole(), 5);
          } finally { input?.dispose(); square?.fill(0); }
        }
        const decision = adultDecision(predictions, prefs.strict === true);
        if (!decision) return { state: 'unknown', reason: 'invalid-model-output' };
        adultResult = { ...decision, inspected: true };
        // A positive adult verdict is sufficient. An optional face model error
        // must never undo this independent blocking layer.
        if (decision.block) return { state: 'ready', adult: adultResult,
          persons: { ...persons, state: 'not-inspected' } };
      }
      if (prefs.personBlur !== 'off') {
        if (!human || (needsOarriaga(prefs) && !gender) || (needsFaceres(prefs) && !humanDescription)) {
          return { state: 'unknown', reason: 'model-load-failed', adult: adultResult };
        }
        const fixed = faceSquare(bytes, capture.width, capture.height);
        const frame = fixed ? { edge: FACE_EDGE, x: fixed.x, y: fixed.y, scale: fixed.scale }
          : { ...squareFrame(capture.width, capture.height), scale: 1 };
        try {
          faceTensor = fixed ? tf.tidy(() => tf.tensor3d(fixed.pixels, [FACE_EDGE, FACE_EDGE, 4], 'int32').slice([0, 0, 0], [-1, -1, 3]))
            : tf.tidy(() => tf.pad(whole(), [[frame.y, frame.edge - capture.height - frame.y],
              [frame.x, frame.edge - capture.width - frame.x], [0, 0]]));
        } finally { fixed?.pixels.fill(0); }
        // Human's default detector resizes to a square. Our own letterbox keeps
        // face proportions without depending on its square-coordinate path.
        const result = await human.detect(faceTensor);
        // The detector is deliberately face-only; no embeddings, age, race or
        // face identity models are loaded. This is not a full-body guarantee.
        const faces = faceDetections(result);
        if (!faces) return { state: 'unknown', reason: 'invalid-face-output' };
        const evaluation = prefs.evaluateAppearance ? [] : null;
        if (['female', 'male'].includes(prefs.personBlur)) {
          for (const face of faces) {
            if (evaluation) {
              // Raw estimates from both models, for accuracy runs; the decision below is unchanged.
              const raw = await rawOarriaga(faceTensor, face.box, frame.edge, frame.edge, gender);
              if (!raw) return { state: 'unknown', reason: 'invalid-appearance-output', adult: adultResult };
              const faceres = faceresPrediction(face.description);
              evaluation.push({ w: face.box[2], h: face.box[3], faceScore: face.faceScore,
                oarriaga: raw.primary, mirrored: raw.mirrored,
                faceresMale: faceres ? (faceres.gender === 'male' ? faceres.genderScore : 1 - faceres.genderScore) : null,
                age: face.description?.age ?? null });
            }
            if (prefs.appearance === 'faceres') {
              // No estimate is not evidence either way; personDecision covers such a face.
              const prediction = faceresPrediction(face.description);
              if (prediction) Object.assign(face, prediction);
            } else {
              const prediction = await predictGender(faceTensor, face.box, frame.edge, frame.edge, gender, prefs.personBlur);
              if (!prediction) return { state: 'unknown', reason: 'invalid-appearance-output', adult: adultResult };
              Object.assign(face, prediction);
            }
          }
        }
        // Back from the square to the capture's own coordinates.
        const placed = frame.scale === 1 ? faces : faces.map(face => ({ ...face,
          box: [frame.x + (face.box[0] - frame.x) / frame.scale, frame.y + (face.box[1] - frame.y) / frame.scale,
            face.box[2] / frame.scale, face.box[3] / frame.scale] }));
        persons = personDecision(unpadFaces(placed, frame, capture.width, capture.height), [],
          prefs.personBlur, capture.width, capture.height);
        if (evaluation) persons.evaluation = evaluation;
      }
      return { state: 'ready', adult: adultResult, persons };
    } finally {
      bytes.fill(0);
      faceTensor?.dispose();
      tensor?.dispose();
    }
  }

  const queue = new LocalInferenceQueue(infer, { inferMany, batch: adultBatch, gatherMs });
  return {
    inspect: (key, capture, preferences) => queue.submit(key, { capture, preferences }),
    cancel: key => queue.cancel(key), cancelPrefix: prefix => queue.cancelPrefix(prefix),
    disable: () => { epoch++; selected = visualPreferences(); queue.cancelAll(); },
    // Frees the adult models (N017 or NSFWJS, Marqo) and the small gender model,
    // for a copy of the engine that hands its work to another (Safari: the GPU
    // worker, visual/hybrid.js). A later prepare loads them again.
    release: () => {
      epoch++; queue.cancelAll();
      try { adultKind === 'nsfwjs' ? adult?.model?.dispose?.() : adult?.dispose?.(); } catch { /* already gone */ }
      try { marqo?.dispose(); } catch { /* already gone */ }
      try { gender?.dispose?.(); } catch { /* already gone */ }
      adult = null; adultKind = null; marqo = null; marqoFailed = null; gender = null; groupReady = false;
      currentState = 'loading';
    },
    prepare,
    status: (expected = selected) => {
      const required = visualPreferences(expected);
      const missing = (required.inspectVisual && !adult) || (required.personBlur !== 'off' && !human)
        || (needsOarriaga(required) && !gender) || (needsFaceres(required) && !humanDescription);
      return { state: !required.inspectVisual && required.personBlur === 'off' ? 'disabled'
        : missing ? failure ? 'failed' : loading ? 'loading' : 'waiting' : 'ready',
      available: true, reason: failure || undefined, detail: failure ? failureDetail || undefined : undefined,
      supportedPersonModes: [...PERSON_MODES], personCoverage: 'visible-faces-only',
      backend: backendReady ? tf.getBackend() : null, refused: [...refused], adultModel: adultKind,
      secondOpinion: marqo ? 'marqo' : marqoFailed ? 'failed' : null, localOnly: true };
    },
  };
}

// Both Oarriaga outputs (original and mirrored crop), unrounded, for accuracy runs only.
async function rawOarriaga(image, box, width, height, model) {
  if (!Array.isArray(box) || box.length !== 4 || !box.every(Number.isFinite)) return null;
  const x1 = Math.max(0, Math.min(1, box[0] / width));
  const y1 = Math.max(0, Math.min(1, box[1] / height));
  const x2 = Math.max(x1, Math.min(1, (box[0] + box[2]) / width));
  const y2 = Math.max(y1, Math.min(1, (box[1] + box[3]) / height));
  let input, output, mirrored, second;
  try {
    input = tf.tidy(() => {
      const crop = tf.image.cropAndResize(image.toFloat().expandDims(0), [[y1, x1, y2, x2]], [0], [64, 64]);
      const gray = crop.mul(tf.tensor1d([0.2989, 0.5870, 0.1140])).sum(3, true);
      return gray.div(127.5).sub(1);
    });
    output = model.execute(input);
    mirrored = tf.reverse(input, [2]);
    second = model.execute(mirrored);
    return { primary: Array.from(await output.data()), mirrored: Array.from(await second.data()) };
  } finally { input?.dispose(); output?.dispose(); mirrored?.dispose(); second?.dispose(); }
}

async function predictGender(image, box, width, height, model, mode) {
  if (!Array.isArray(box) || box.length !== 4 || !box.every(Number.isFinite)) return null;
  const x1 = Math.max(0, Math.min(1, box[0] / width));
  const y1 = Math.max(0, Math.min(1, box[1] / height));
  const x2 = Math.max(x1, Math.min(1, (box[0] + box[2]) / width));
  const y2 = Math.max(y1, Math.min(1, (box[1] + box[3]) / height));
  let input;
  let output;
  let mirrored;
  let confirmation;
  try {
    input = tf.tidy(() => {
      const crop = tf.image.cropAndResize(image.toFloat().expandDims(0), [[y1, x1, y2, x2]], [0], [64, 64]);
      // Same 64x64 greyscale and [-1,1] normalization as the Oarriaga model.
      const gray = crop.mul(tf.tensor1d([0.2989, 0.5870, 0.1140])).sum(3, true);
      return gray.div(127.5).sub(1);
    });
    output = model.execute(input);
    const probabilities = await output.data();
    const prediction = appearancePrediction(probabilities);
    if (!needsAppearanceConfirmation(prediction, mode)) return prediction;
    // At most one extra 64x64 classifier pass, only before excluding a face.
    // No second full-image detector, network request or frame persistence.
    // Mirroring leaves the original mask coordinates unchanged.
    mirrored = tf.reverse(input, [2]);
    confirmation = model.execute(mirrored);
    return confirmAppearance(probabilities, await confirmation.data());
  } finally { input?.dispose(); output?.dispose(); mirrored?.dispose(); confirmation?.dispose(); }
}
