// Exercise the canonical engine factory with model transports mocked. Numeric
// model quality is tested separately with the real bundled engine in Helium.
import { adultDecision, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision,
  squareFrame, unpadFaces, visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction } from '../visual/decisions.js';
import { LocalInferenceQueue } from '../visual/queue.js';
let checks = 0;
const check = (ok, label) => { checks++; if (!ok) throw new Error(label); };
const canonical = readFile('../visual/engine.js').replace(/^import[\s\S]*?;\n/gm, '')
  .replace('export function createVisualEngine', 'function createVisualEngine');
const sourceFactory = (dependencies) => Function(...Object.keys(dependencies), canonical + '\nreturn createVisualEngine;')(...Object.values(dependencies));
const classes = ['Porn', 'Hentai', 'Sexy', 'Neutral', 'Drawing'];
const capture = (width = 1, height = 1) => ({ id: 'test', width, height, rgba: btoa('\0'.repeat(width * height * 4)) });
function harness({ explicit = false, failedFaceLoad = false, malformedFaces = false, probabilities = [.92, .08], mirroredProbabilities = probabilities, holdFaceLoad = false, backend = 'cpu', unavailable = [] } = {}) {
  let finishFaceLoad;
  const calls = { adult: 0, face: 0, gender: 0, genderLoads: 0, disposed: 0, pads: [], reverses: [], faceShape: null, config: null, wasmPaths: [], backends: [] };
  class Tensor {
    constructor(shape, data = null) { this.shape = shape; this.values = data; }
    slice(_begin, size) { return new Tensor(this.shape.map((edge, index) => size[index] < 0 ? edge : size[index])); }
    toFloat() { return this; }
    expandDims() { return new Tensor([1, ...this.shape]); }
    mul() { return this; }
    sum() { return new Tensor([1, 64, 64, 1]); }
    div() { return this; }
    sub() { return this; }
    data() { return Promise.resolve(this.values); }
    dispose() { calls.disposed++; }
  }
  let activeBackend = null;
  const tf = { setBackend: async name => { if (unavailable.includes(name)) return false; activeBackend = name; calls.backends.push(name); return true; },
    getBackend: () => activeBackend ?? 'cpu', ready: async () => {},
    tidy: fn => fn(), tensor3d: (_bytes, shape) => new Tensor(shape), tensor1d: values => new Tensor([values.length]),
    pad: (image, pads) => { calls.pads.push(pads); return new Tensor(image.shape.map((edge, index) => edge + pads[index][0] + pads[index][1])); },
    reverse: (image, axes) => { calls.reverses.push({ shape: image.shape, axes }); return new Tensor(image.shape); },
    image: { cropAndResize: () => new Tensor([1, 64, 64, 3]) },
    loadGraphModel: async () => { calls.genderLoads++; return { execute: () => { calls.gender++; return new Tensor([1, 2], calls.gender === 1 ? probabilities : mirroredProbabilities); } }; },
  };
  class Human {
    constructor(config) { calls.config = config; }
    models = { stats: () => ({ modelStats: [{ name: 'blazeface', loaded: !failedFaceLoad, sizeLoadedWeights: failedFaceLoad ? 0 : 2000 }] }) };
    async load() { if (holdFaceLoad) await new Promise(resolve => { finishFaceLoad = resolve; }); }
    async detect(image) {
      calls.face++; calls.faceShape = image.shape;
      return { face: malformedFaces ? [null] : [{ boxScore: .95, box: [51, 10, 40, 40] }] };
    }
  }
  const loadNSFW = async () => ({ classify: async () => {
    calls.adult++; const scores = explicit ? [.8, .02, .01, .16, .01] : [.01, .01, .01, .96, .01];
    return classes.map((className, index) => ({ className, probability: scores[index] }));
  } });
  const createVisualEngine = sourceFactory({ tf, Human, loadNSFW, MobileNetV2Model: {}, setWasmPaths: paths => { calls.wasmPaths.push(paths); },
    adultDecision, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision, squareFrame, unpadFaces,
    visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction, LocalInferenceQueue });
  return { engine: createVisualEngine({ baseURL: 'https://local.test/', backend }), calls,
    finishFaceLoad: () => finishFaceLoad() };
}
{
  const h = harness({holdFaceLoad:true});
  const first = h.engine.prepare({personBlur:'female'}), waiting = h.engine.prepare({personBlur:'female'});
  for (let i=0;i<20;i++) await Promise.resolve();
  h.engine.disable(); h.finishFaceLoad(); await Promise.all([first,waiting]);
  check(h.engine.status().state === 'disabled' && h.calls.genderLoads === 0,
    'opt-out fences an in-flight preload and a second waiter instead of reviving old preferences');
  await h.engine.prepare({personBlur:'female'});
  check(h.engine.status().state === 'ready' && h.calls.genderLoads === 1 && h.calls.face === 0,
    'a later explicit opt-in can prepare missing local models without inspecting a dummy frame');
}
{
  // An unattached Android WebView exposes no GPU surface. The ladder must reach
  // WASM with the packaged path, and warm the kernels before the first capture.
  const h = harness({ backend: 'auto', unavailable: ['webgl'] });
  await h.engine.prepare({ inspectVisual: true });
  const status = h.engine.status({ inspectVisual: true });
  check(status.state === 'ready' && status.backend === 'wasm', 'auto falls back to the WASM backend when WebGL is unavailable');
  check(h.calls.wasmPaths.join() === 'https://local.test/wasm/', 'WASM kernels load from the packaged visual directory, never a CDN');
  check(h.calls.adult === 0, 'prepare adds no extra adult pass; the model loader owns the warm-up');
}
{
  const h = harness({ backend: 'auto', unavailable: ['webgl', 'wasm'] });
  await h.engine.prepare({ inspectVisual: true });
  check(h.engine.status({ inspectVisual: true }).backend === 'cpu' && h.calls.adult === 0,
    'the ladder ends on the CPU backend without a redundant warm-up');
}
{
  const h = harness({ backend: 'wasm' });
  await h.engine.prepare({ inspectVisual: true });
  check(h.calls.backends[0] === 'wasm' && h.engine.status({ inspectVisual: true }).backend === 'wasm',
    'an explicitly requested backend is tried first');
}
{
  let error = null;
  try { harness({ backend: 'remote' }); } catch (caught) { error = caught; }
  check(error && /Unsupported visual backend/.test(error.message), 'an unknown backend name is rejected instead of silently downgraded');
}
{
  const h = harness();
  check(h.engine.status().state === 'disabled', 'engine defaults off without model work');
  check((await h.engine.inspect('disabled', capture(), {})).state === 'disabled' && h.calls.face === 0 && h.calls.adult === 0,
    'disabled preferences do not classify media');
}
{
  const h = harness({ explicit: true, malformedFaces: true });
  const result = await h.engine.inspect('adult', capture(), { inspectVisual: true, personBlur: 'all' });
  check(result.state === 'ready' && result.adult.block && h.calls.face === 0,
    'positive adult verdict cannot be replaced by an optional malformed face verdict');
  check(h.calls.disposed === 1, 'adult short-circuit releases captured tensor');
}
{
  const h = harness({ explicit: true, failedFaceLoad: true });
  const result = await h.engine.inspect('adult-face-load', capture(), { inspectVisual: true, personBlur: 'female' });
  check(result.state === 'ready' && result.adult.block && h.calls.face === 0,
    'a successfully loaded adult layer can still block when face asset loading fails');
  check(h.engine.status({ personBlur: 'female' }).state === 'failed', 'face asset failure is still disclosed as failed');
}
{
  const h = harness({ failedFaceLoad: true });
  const result = await h.engine.inspect('partial', capture(), { inspectVisual: true, personBlur: 'all' });
  check(result.state === 'unknown' && result.reason === 'model-load-failed', 'clean adult verdict plus failed person layer is unknown, not certified clean');
}
{
  const h = harness({ malformedFaces: true });
  const result = await h.engine.inspect('invalid-face', capture(), { personBlur: 'all' });
  check(result.state === 'unknown' && result.reason === 'invalid-face-output', 'canonical factory rejects malformed face output without inventing a no-face result');
  check(h.calls.disposed === 2, 'face-error path releases image and letterbox tensors');
}
{
  const h = harness(); const result = await h.engine.inspect('portrait', capture(101, 224), { personBlur: 'female' });
  check(h.calls.faceShape.join(',') === '224,224,3' && h.calls.pads[0][1].join(',') === '61,62',
    'canonical detector receives aspect-preserving letterbox including asymmetric odd padding');
  check(result.persons.blur && result.persons.regions[0].x === 0, 'selected high-confidence estimate maps back into original capture');
  check(h.calls.config.face.detector.iouThreshold === .30 && h.calls.config.face.detector.minConfidence === .60
    && h.calls.config.face.detector.maxDetected === 10, 'detector keeps bounded confidence while avoiding overly aggressive neighboring-face suppression');
}
{
  const h = harness({ probabilities: [.9, .9] });
  const result = await h.engine.inspect('invalid-appearance', capture(101, 224), { personBlur: 'female' });
  check(result.state === 'unknown' && result.reason === 'invalid-appearance-output' && h.calls.gender === 1,
    'invalid appearance probabilities cannot certify an unmasked face as clean');
  check(h.calls.disposed === 4, 'invalid appearance output releases capture, padded frame, crop and model output');
}
for (const [name, probabilities, mode] of [
  ['uncertain-female', [.543,.457], 'female'],
  ['uncertain-male', [.432,.568], 'male'],
  ['uncertain-opposite', [.457,.543], 'female'],
]) {
  const h = harness({probabilities});
  const result = await h.engine.inspect(name, capture(101,224), {personBlur:mode});
  check(result.state === 'ready' && result.persons.blur && h.calls.face === 1 && h.calls.gender === 1,
    'leading selected estimates are protected without extra detector or classifier passes');
}
{
  const h = harness({probabilities:[.05,.95]});
  const result = await h.engine.inspect('confident-opposite', capture(101,224), {personBlur:'female'});
  check(result.state === 'ready' && !result.persons.blur, 'a confident opposite estimate is not silently relabeled as the selected appearance');
  check(h.calls.gender === 2 && h.calls.face === 1 && h.calls.reverses.length === 1,
    'excluding a face requires two classifier views, without a second detector');
  check(h.calls.reverses[0].shape.join(',') === '1,64,64,1' && h.calls.reverses[0].axes.join(',') === '2',
    'confirmation mirrors the normalized crop horizontally, never the full frame or channel axis');
  check(h.calls.disposed === 6, 'both appearance views, outputs and original frame tensors are released');
}
for (const [mode, primary, mirrored] of [
  ['female', [.10141637,.89858365], [.85631639,.14368361]],
  ['male', [.91,.09], [.13,.87]],
  // Just under OPPOSITE_CONFIDENCE (0.70 since 3337070): still too uncertain to exclude.
  ['female', [.1,.9], [.35,.65]],
]) {
  const h = harness({probabilities:primary, mirroredProbabilities:mirrored});
  const result = await h.engine.inspect('conflicting-views-'+mode, capture(101,224), {inspectVisual:true,personBlur:mode});
  check(result.state === 'ready' && result.persons.blur && !result.adult.block && h.calls.gender === 2,
    'a disagreeing or uncertain mirrored estimate cannot exclude a face from the selected preference');
  check(result.persons.regions[0].x === 0 && h.calls.disposed === 6,
    'confirmation preserves original-source face coordinates and releases all tensors');
}
for (const malformed of [[.5,.5], [.9,.9], [NaN,.9], []]) {
  const h = harness({probabilities:[.05,.95], mirroredProbabilities:malformed});
  const result = await h.engine.inspect('bad-confirmation', capture(101,224), {inspectVisual:true,personBlur:'female'});
  check(result.state === 'unknown' && result.reason === 'invalid-appearance-output'
    && result.adult.inspected && !result.adult.block && h.calls.disposed === 6,
    'invalid confirmation stays unknown and cannot certify a clean partial result');
}
{
  const h = harness({probabilities:[.5,.5]});
  const result = await h.engine.inspect('tied', capture(101,224), {inspectVisual:true,personBlur:'female'});
  check(result.state === 'unknown' && result.reason === 'invalid-appearance-output'
    && result.adult.inspected && !result.adult.block, 'indeterminate appearance cannot turn a partial clean adult result into a complete clean verdict');
}
// Pictures that wait together are judged in one model call on the GPU backend.
function groupHarness({ backend = 'webgl', pornRow = 1, groupWarmDelayMs = 0 } = {}) {
  const calls = { classify: 0, predict: 0, shapes: [], disposed: 0 };
  class Tensor {
    constructor(shape, data = null) { this.shape = shape; this.values = data; }
    slice(_begin, size) { return new Tensor(this.shape.map((edge, index) => size[index] < 0 ? edge : size[index])); }
    toFloat() { return this; } div() { return this; }
    data() { return Promise.resolve(this.values); }
    dispose() { calls.disposed++; }
  }
  const tf = { setBackend: async () => true, getBackend: () => backend, ready: async () => {}, tidy: fn => fn(),
    tensor3d: (_bytes, shape) => new Tensor(shape), tensor4d: (_bytes, shape) => new Tensor(shape), zeros: shape => new Tensor(shape) };
  // Model order: Drawing, Hentai, Neutral, Porn, Sexy.
  const clean = [.01, .01, .96, .01, .01], porn = [.01, .02, .05, .9, .02];
  const loadNSFW = async () => ({
    classify: async () => { calls.classify++; return classes.map((className, index) => ({ className, probability: [.01, .01, .01, .96, .01][index] })); },
    model: { predict: input => { calls.predict++; calls.shapes.push(input.shape);
      const rows = []; for (let row = 0; row < input.shape[0]; row++) rows.push(...(row === pornRow ? porn : clean));
      return new Tensor([input.shape[0], 5], rows); } } });
  const createVisualEngine = sourceFactory({ tf, Human: class {}, loadNSFW, MobileNetV2Model: {}, setWasmPaths: () => {},
    adultDecision, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision, squareFrame, unpadFaces,
    visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction, LocalInferenceQueue });
  return { engine: createVisualEngine({ baseURL: 'https://local.test/', backend, gatherMs: 0, groupWarmDelayMs }), calls, sourceCreate: createVisualEngine };
}
{
  const h = groupHarness(), prefs = { inspectVisual: true };
  await h.engine.prepare(prefs);
  check(h.calls.predict === 1 && h.calls.shapes[0].join() === '4,224,224,3', 'the group shape is compiled once at load');
  const results = await Promise.all(['a', 'b', 'c', 'd'].map(key => h.engine.inspect(key, capture(224, 224), prefs)));
  check(results.every(result => result.state === 'ready' && result.adult.inspected), 'every picture of a group gets its own verdict');
  // The first starts alone; the three that arrived meanwhile share one call.
  check(h.calls.classify === 2 && h.calls.predict === 2, 'pictures waiting together use one model call');
  check(h.calls.shapes[1].join() === '4,224,224,3', 'a group of three still uses the one compiled shape');
  check(results.map(result => result.adult.block).join() === 'false,false,true,false',
    'each row of the group answer goes to its own picture, in the model\'s class order');
  check(Math.abs(results[2].adult.scores.Porn - .9) < 1e-9 && Math.abs(results[1].adult.scores.Neutral - .96) < 1e-9,
    'group scores are read by class name');
}
{
  const h = groupHarness({ backend: 'wasm' }), prefs = { inspectVisual: true };
  const results = await Promise.all(['a', 'b', 'c'].map(key => h.engine.inspect(key, capture(224, 224), prefs)));
  check(h.calls.predict === 0 && h.calls.classify === 4 && results.every(result => result.state === 'ready'),
    'without the GPU backend pictures are judged one by one');
}
{
  const h = groupHarness(), prefs = { inspectVisual: true };
  const results = await Promise.all([h.engine.inspect('a', capture(224, 224), prefs), h.engine.inspect('b', capture(224, 224), prefs),
    h.engine.inspect('c', capture(224, 224), {}), h.engine.inspect('d', capture(3, 3), prefs)]);
  check(results[2].state === 'disabled', 'a picture whose check is off never joins a group');
  check(results[3].state === 'ready' && h.calls.predict === 1, 'a lone eligible picture in a group is judged on its own');
}
{
  // The queue itself: grouping, cancellation inside a group, a wrong-sized answer.
  const seen = [];
  const queue = new LocalInferenceQueue(async payload => { seen.push([payload]); return { one: payload }; },
    { batch: 3, inferMany: async payloads => { seen.push(payloads.slice()); return payloads.map(payload => ({ many: payload })); } });
  const first = queue.submit('k1', 1), rest = [queue.submit('k2', 2), queue.submit('k3', 3), queue.submit('k4', 4), queue.submit('k5', 5)];
  queue.cancel('k3');
  const results = await Promise.all([first, ...rest]);
  check(seen.map(group => group.join('+')).join() === '1,2+4+5', 'waiting jobs go together, up to the group size, without a cancelled one');
  check(results[0].one === 1 && results[1].many === 2 && results[2].reason === 'cancelled' && results[4].many === 5, 'each job gets its own answer');
  const broken = new LocalInferenceQueue(async () => ({ ok: true }), { batch: 2, inferMany: async () => [{ ok: true }] });
  const lone = broken.submit('a', 1), pair = [broken.submit('b', 2), broken.submit('c', 3)];
  await lone;
  check((await Promise.all(pair)).every(result => result.state === 'failed'), 'a group answer of the wrong size certifies nothing');
  let clock = 0;
  const aged = new LocalInferenceQueue(async () => ({ ok: true }), { batch: 2, maxAgeMs: 10, now: () => clock,
    inferMany: async payloads => payloads.map(() => ({ ok: true })) });
  const head = aged.submit('a', 1), old = aged.submit('b', 2); clock = 50; const late = aged.submit('c', 3);
  await head;
  check((await old).reason === 'expired' && (await late).ok === true, 'a job that waited too long expires inside a group');
}
{
  // A backend that is handed out and then cannot load the models is dropped for the next one.
  const tried = []; let active = null;
  const tf = { setBackend: async name => { active = name; tried.push(name); return true; }, getBackend: () => active, ready: async () => {},
    tidy: fn => fn(), zeros: shape => ({ shape, slice() { return this; }, dispose() {} }),
    tensor3d: (_bytes, shape) => ({ shape, slice() { return this; }, dispose() {} }) };
  const loadNSFW = async () => { if (active === 'webgl') throw new Error('Failed to link vertex and fragment shaders.');
    return { classify: async () => classes.map((className, index) => ({ className, probability: [.01, .01, .01, .96, .01][index] })) }; };
  const createVisualEngine = sourceFactory({ tf, Human: class {}, loadNSFW, MobileNetV2Model: {}, setWasmPaths: () => {},
    adultDecision, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision, squareFrame, unpadFaces,
    visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction, LocalInferenceQueue });
  const engine = createVisualEngine({ baseURL: 'https://local.test/' }), prefs = { inspectVisual: true };
  await engine.prepare(prefs);
  const status = engine.status(prefs);
  check(tried.join() === 'webgl,wasm' && status.state === 'ready' && status.backend === 'wasm' && status.refused.join() === 'webgl',
    'a backend that cannot load the models gives way to the next one');
  check((await engine.inspect('after', capture(), prefs)).state === 'ready', 'pictures are checked on the backend that works');
}
{
  const tf = { setBackend: async () => true, getBackend: () => 'cpu', ready: async () => {}, tidy: fn => fn() };
  const createVisualEngine = sourceFactory({ tf, Human: class {}, loadNSFW: async () => { throw new Error('missing weights'); }, MobileNetV2Model: {}, setWasmPaths: () => {},
    adultDecision, appearancePrediction, needsAppearanceConfirmation, confirmAppearance, faceDetections, personDecision, squareFrame, unpadFaces,
    visualPreferences, PERSON_MODES, validateCapture, decodeCapture, needsFaceres, needsOarriaga, faceresPrediction, LocalInferenceQueue });
  const engine = createVisualEngine({ baseURL: 'https://local.test/', backend: 'cpu' });
  let failed = false; try { await engine.prepare({ inspectVisual: true }); } catch { failed = true; }
  const status = engine.status({ inspectVisual: true });
  check(failed && status.state === 'failed' && /missing weights/.test(status.detail), 'when no backend is left the load fails and says why');
}
{
  // The group shape is compiled after the first pictures, not before them.
  const pending = []; const realTimeout = globalThis.setTimeout;
  globalThis.setTimeout = (run, delay) => { pending.push({ run, delay }); return pending.length; };
  try {
    const h = groupHarness({ groupWarmDelayMs: 1500 }), prefs = { inspectVisual: true };
    await h.engine.prepare(prefs);
    check(h.engine.status(prefs).state === 'ready' && h.calls.predict === 0, 'the engine is ready before the group shape is compiled');
    const early = await Promise.all(['a', 'b', 'c'].map(key => h.engine.inspect(key, capture(224, 224), prefs)));
    check(early.every(result => result.state === 'ready') && h.calls.predict === 0 && h.calls.classify === 4,
      'until the group shape is ready pictures are judged one by one');
    const warm = pending.find(timer => timer.delay === 1500);
    check(!!warm, 'the group shape is scheduled for after the start');
    warm.run(); for (let i = 0; i < 20; i++) await Promise.resolve();
    check(h.calls.predict === 1, 'the group shape is compiled once');
    await Promise.all(['d', 'e', 'f'].map(key => h.engine.inspect(key, capture(224, 224), prefs)));
    check(h.calls.predict === 2, 'afterwards waiting pictures share a call');
  } finally { globalThis.setTimeout = realTimeout; }
}
print(`  ${checks}/${checks} canonical visual engine checks passed`);
