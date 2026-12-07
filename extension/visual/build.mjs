// Build-time only. Runtime never downloads executable code or model weights.
import { build } from 'esbuild';
import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const root = path.dirname(fileURLToPath(import.meta.url));
const revision = 'bc66dc53bac03c96d35a7e6daaf717e72f3985f5';
const base = `https://raw.githubusercontent.com/vladmandic/human-models/${revision}/`;
const offline = process.argv.includes('--offline');
if (process.argv.slice(2).some(argument => argument !== '--offline')) throw new Error('Unknown build argument');
const recorded = offline ? JSON.parse(await readFile(path.join(root, 'assets.json'), 'utf8')) : null;
if (offline && (recorded?.schema !== 1 || recorded.revision !== revision)) throw new Error('Offline asset revision mismatch');
await mkdir(path.join(root, 'models'), { recursive: true });
await mkdir(path.join(root, 'notices'), { recursive: true });
const artifacts = {};
async function obtain(name, url) {
  let data;
  if (offline) {
    // Algorithm-only updates reuse the exact recorded local assets. Never
    // silently fetch newer weights or notices while rebuilding the engine.
    data = await readFile(path.join(root, name));
    const expected = recorded.artifacts?.[name];
    if (expected?.url !== url || expected.bytes !== data.length
        || expected.sha256 !== createHash('sha256').update(data).digest('hex')) {
      throw new Error(`Offline asset differs from recorded build: ${name}`);
    }
  } else {
    const result = await fetch(url, { signal: AbortSignal.timeout(30000) });
    if (!result.ok) throw new Error(`Required asset ${name}: HTTP ${result.status}`);
    data = Buffer.from(await result.arrayBuffer());
  }
  if (!data.length || data.length > 15000000) throw new Error(`Invalid asset size ${name}`);
  if (!offline) await writeFile(path.join(root, name), data);
  artifacts[name] = { url, bytes: data.length, sha256: createHash('sha256').update(data).digest('hex') };
  return data;
}
for (const model of ['blazeface', 'gender', 'faceres']) {
  const json = await obtain(`models/${model}.json`, `${base}models/${model}.json`);
  for (const shard of JSON.parse(json).weightsManifest.flatMap(group => group.paths)) {
    if (!/^[a-zA-Z0-9_.-]+\.bin$/.test(shard)) throw new Error('Unsafe weight path');
    await obtain(`models/${shard}`, `${base}models/${shard}`);
  }
}
await obtain('notices/human-models-MIT.txt', `${base}LICENSE`);
await obtain('notices/face-classification-MIT.txt', 'https://raw.githubusercontent.com/oarriaga/face_classification/master/LICENSE');
// FaceRes (Human's face description model) is converted from HSE-asavchenko/HSE_FaceRec_tf.
await obtain('notices/hse-facerec-Apache-2.0.txt', 'https://raw.githubusercontent.com/HSE-asavchenko/HSE_FaceRec_tf/master/LICENSE');
await obtain('notices/mediapipe-Apache-2.0.txt', 'https://raw.githubusercontent.com/google-ai-edge/mediapipe/v0.10.21/LICENSE');
await obtain('notices/tensorflowjs-Apache-2.0.txt', 'https://raw.githubusercontent.com/tensorflow/tfjs/tfjs-v4.22.0/LICENSE');
// Wingman Jr.'s N017 adult-picture model (MobileNetV4, weights Apache-2.0), pinned
// to one commit. Fetched as float32 here (never shipped), then written as
// float16: half the size, and on 143 test photos no verdict changed and the
// score moved by 0.001 at the median. Wingman's own held-out set (42,372 adult,
// 42,372 safe): about 83% caught at 1% false covers, 87% at 2%.
const wingman = 'bd88a5f318a11813f60b5a456932ada657288d01';
const n017Base = `https://raw.githubusercontent.com/wingman-jr-addon/wingman_jr/${wingman}/models/n017_graph_model/`;
await obtain('notices/wingman-n017-Apache-2.0.md', `${n017Base}LICENSE.md`);
await mkdir(path.join(root, 'models', 'n017'), { recursive: true });
{
  const record = (name, data, source) => {
    const previous = recorded?.artifacts?.[name], sha256 = createHash('sha256').update(data).digest('hex');
    if (offline && (previous?.bytes !== data.length || previous?.sha256 !== sha256)) throw new Error(`Offline asset differs from recorded build: ${name}`);
    artifacts[name] = { bytes: data.length, sha256, source };
  };
  let definition, shards;
  if (offline) {
    definition = JSON.parse(await readFile(path.join(root, 'models/n017/model.json'), 'utf8'));
    shards = definition.weightsManifest.flatMap(group => group.paths);
    for (const shard of shards) record(`models/n017/${shard}`, await readFile(path.join(root, 'models/n017', shard)), 'N017 float16');
  } else {
    const fetchData = async (file) => {
      const result = await fetch(n017Base + file, { signal: AbortSignal.timeout(60000) });
      if (!result.ok) throw new Error(`N017 ${file}: HTTP ${result.status}`);
      return Buffer.from(await result.arrayBuffer());
    };
    definition = JSON.parse((await fetchData('model.json')).toString('utf8'));
    const paths = definition.weightsManifest.flatMap(group => group.paths);
    if (paths.some(shard => !/^[a-zA-Z0-9_.-]+\.bin$/.test(shard))) throw new Error('Unsafe weight path');
    const weights = Buffer.concat(await Promise.all(paths.map(fetchData)));
    const specs = [], out = [];
    let offset = 0;
    for (const spec of definition.weightsManifest.flatMap(group => group.weights)) {
      const count = spec.shape.reduce((a, b) => a * b, 1);
      if (spec.quantization || !['float32', 'int32'].includes(spec.dtype)) throw new Error(`N017: unexpected weight ${spec.name}`);
      if (spec.dtype === 'int32') {   // layout constants (transpose orders), kept exactly
        out.push(weights.subarray(offset, offset + count * 4)); offset += count * 4; specs.push(spec); continue;
      }
      const values = new Float32Array(weights.buffer.slice(weights.byteOffset + offset, weights.byteOffset + offset + count * 4));
      offset += count * 4;
      out.push(Buffer.from(new Float16Array(values).buffer));
      specs.push({ ...spec, quantization: { dtype: 'float16', original_dtype: 'float32' } });
    }
    if (offset !== weights.length) throw new Error('N017: weight bytes do not match the manifest');
    const packed = Buffer.concat(out), size = 4 * 1024 * 1024, total = Math.ceil(packed.length / size);
    shards = Array.from({ length: total }, (_, i) => `group1-shard${i + 1}of${total}.bin`);
    definition.weightsManifest = [{ paths: shards, weights: specs }];
    for (const [i, shard] of shards.entries()) {
      const data = packed.subarray(i * size, (i + 1) * size);
      await writeFile(path.join(root, 'models/n017', shard), data);
      record(`models/n017/${shard}`, data, `N017 float16 from ${n017Base}`);
    }
    await writeFile(path.join(root, 'models/n017/model.json'), JSON.stringify(definition));
  }
  record('models/n017/model.json', await readFile(path.join(root, 'models/n017/model.json')), `N017 graph from ${n017Base}model.json, float16 weights`);
}
// Marqo's NSFW model (ViT-tiny, Apache-2.0), the second opinion on pictures N017
// finds borderline. Converted from its safetensors weights by
// android/visual-eval/convert-marqo.py (needs Python + TensorFlow, so it is not
// run here): the committed files are recorded as they are, and an offline build
// refuses them if they changed.
{
  const marqoSource = 'Marqo/nsfw-image-detection-384@0c26ec22111b83f106d72a55f611ec35962bcb65 via android/visual-eval/convert-marqo.py, float16';
  const definition = JSON.parse(await readFile(path.join(root, 'models/marqo/model.json'), 'utf8'));
  const shards = definition.weightsManifest.flatMap(group => group.paths);
  if (shards.some(shard => !/^group1-shard[0-9]+of[0-9]+\.bin$/.test(shard))) throw new Error('Marqo: unsafe weight path');
  for (const name of ['models/marqo/model.json', ...shards.map(shard => `models/marqo/${shard}`), 'notices/marqo-nsfw-Apache-2.0.md']) {
    const data = await readFile(path.join(root, name)), sha256 = createHash('sha256').update(data).digest('hex');
    const previous = recorded?.artifacts?.[name];
    if (offline && (previous?.bytes !== data.length || previous?.sha256 !== sha256)) throw new Error(`Offline asset differs from recorded build: ${name}`);
    artifacts[name] = { bytes: data.length, sha256, source: name.startsWith('notices/') ? 'Marqo model card license' : marqoSource };
  }
}
for (const [pkg, file] of [['nsfwjs', 'LICENSE'], ['@vladmandic/human', 'LICENSE'], ['buffer', 'LICENSE']]) {
  const data = await readFile(path.join(root, 'node_modules', pkg, file));
  const name = 'notices/' + pkg.replaceAll('/', '-') + '-LICENSE.txt';
  await writeFile(path.join(root, name), data);
  artifacts[name] = { bytes: data.length, sha256: createHash('sha256').update(data).digest('hex'), source: `${pkg} package license` };
}
// The WASM backend loads its compiled kernels as separate binary assets. They
// are copied from the pinned package and served beside the bundle — never
// fetched at runtime. Threaded variants are included because the backend picks
// one at load time; a missing file would silently fall back to the CPU backend.
const wasmVersion = JSON.parse(await readFile(path.join(root, 'package.json'), 'utf8')).dependencies['@tensorflow/tfjs-backend-wasm'];
const wasmDist = path.join(root, 'node_modules', '@tensorflow', 'tfjs-backend-wasm', 'dist');
await mkdir(path.join(root, 'wasm'), { recursive: true });
for (const file of ['tfjs-backend-wasm.wasm', 'tfjs-backend-wasm-simd.wasm', 'tfjs-backend-wasm-threaded-simd.wasm']) {
  const data = await readFile(path.join(wasmDist, file));
  if (!data.length || data.length > 2000000) throw new Error(`Invalid WASM asset ${file}`);
  const name = `wasm/${file}`, previous = recorded?.artifacts?.[name];
  if (offline && previous && (previous.bytes !== data.length
      || previous.sha256 !== createHash('sha256').update(data).digest('hex'))) {
    throw new Error(`Offline WASM asset differs from recorded build: ${name}`);
  }
  await writeFile(path.join(root, name), data);
  artifacts[name] = { bytes: data.length, sha256: createHash('sha256').update(data).digest('hex'),
    source: `@tensorflow/tfjs-backend-wasm@${wasmVersion} ${file}` };
}
await build({ entryPoints: [path.join(root, 'engine.js')], outfile: path.join(root, 'engine.bundle.js'),
  bundle: true, format: 'esm', platform: 'browser', target: ['chrome137', 'safari18'],
  alias: { '@vladmandic/human': path.join(root, 'node_modules/@vladmandic/human/dist/human.esm-nobundle.js') },
  minify: true, legalComments: 'linked', sourcemap: false });
const bundle = await readFile(path.join(root, 'engine.bundle.js'));
artifacts['engine.bundle.js'] = { bytes: bundle.length, sha256: createHash('sha256').update(bundle).digest('hex'),
  source: 'engine.js; pinned pnpm-lock.yaml; NSFWJS MobileNetV2 weights embedded from nsfwjs@4.4.0 (fallback); TFJS WASM backend kernels' };
const legal = await readFile(path.join(root, 'engine.bundle.js.LEGAL.txt'));
artifacts['engine.bundle.js.LEGAL.txt'] = { bytes: legal.length, sha256: createHash('sha256').update(legal).digest('hex'), source: 'esbuild linked dependency notices' };
await writeFile(path.join(root, 'assets.json'), JSON.stringify({ schema: 1, revision,
  dependencies: JSON.parse(await readFile(path.join(root, 'package.json'), 'utf8')).dependencies,
  artifacts }, null, 2) + '\n');
console.log(`Built local visual engine: ${bundle.length} bytes; ${Object.keys(artifacts).length} pinned assets`);
