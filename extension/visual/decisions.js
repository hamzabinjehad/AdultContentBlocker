// Decisions consume actual model outputs. No text, skin-colour, or identity heuristic.
export const PERSON_MODES = Object.freeze(['off', 'all', 'female', 'male']);
export function presentationPreferences(state = {}) {
  return {personRegion:['full','faces'].includes(state.personRegion) ? state.personRegion : 'full',
    personEffect:['solid','blur'].includes(state.personEffect) ? state.personEffect : 'solid',
    personMedia:['both','images','videos'].includes(state.personMedia) ? state.personMedia : 'both'};
}
export const MAX_EDGE = 384;
export const MAX_RGBA_BYTES = MAX_EDGE * MAX_EDGE * 4;
const CLASSES = ['Porn', 'Hentai', 'Sexy', 'Neutral', 'Drawing'];
// 0.80 hid most faces the small 64x64 appearance model was merely fairly sure about,
// which in practice covered many faces outside the chosen preference.
const OPPOSITE_CONFIDENCE = 0.70;
// Below this many capture pixels on its shorter side, a face is upscaled at least
// 2x into the 64x64 appearance model and its estimate is too weak to justify
// hiding it when the estimate leans the other way (avatars, thumbnails, crowds).
export const SMALL_FACE_PIXELS = 32;
// FaceRes estimates: a face is shown only when it leans the other way at least this strongly.
// Asymmetric on purpose. On the 2026-11-19 Commons set (docs/ANDROID_VISUAL_ACCURACY_2026-11-19.md)
// FaceRes never rated a man more likely a woman, while it reads many veiled women as men, so the
// women setting needs a high bar before showing a face and the men setting can show earlier.
// No small-face exception: FaceRes still separates faces under 32 px (AUC 0.85 there).
// 2026-12-02: the women bar went from 0.80 to 0.75. Side by side with HaramBlur
// on 40 Commons portraits, 0.80 covered 6 of 20 men (their estimates sat at
// 0.68 to 0.78) where HaramBlur covered 2; at 0.75 it is 3, and none of the 18
// covered women is lost (the most man-like covered woman reads 0.68). Lower
// than 0.75 leaves no margin. The Android app matches it since 2026-12-12
// (HybridRuntime.WOMEN_SHOW_MALE).
// 2026-12-13: the men bar went from 0.60 to 0.38 (a face is shown in the men setting when its
// man score is under 0.62). On the 7 Dec phone-test photos every man read 0.68 or more as a man,
// while women in niqab read 0.29 to 0.53 and some hijab faces 0.57 to 0.60: at 0.60 the men
// setting covered most of them. At 0.38 no man is shown and women's faces covered by mistake
// fell from 15 of 38 to 5.
export const FACERES_OPPOSITE = Object.freeze({ female: 0.75, male: 0.38 });

// Which model estimates appearance for the women/men settings. 'oarriaga' is the 64x64
// greyscale classifier; 'faceres' is Human's HSE FaceRes description model run on Human's
// own face crop. evaluateAppearance (debug and accuracy runs only) runs both and reports
// each face's raw estimates beside the decision; it never changes the decision.
export const APPEARANCE_MODELS = Object.freeze(['oarriaga', 'faceres']);

export function visualPreferences(state = {}) {
  return { inspectVisual: state.inspectVisual === true,
    personBlur: PERSON_MODES.includes(state.personBlur) ? state.personBlur : 'off',
    appearance: APPEARANCE_MODELS.includes(state.appearance) ? state.appearance : 'oarriaga',
    evaluateAppearance: state.evaluateAppearance === true,
    // A site whose page was just closed for adult pictures is judged more strictly (see broker).
    ...(state.strict === true ? { strict: true } : {}) };
}

/**
 * A whole page closes once its pictures prove it adult: at least MIN_ADULT
 * adult pictures or videos, and at least MIN_SHARE of everything checked on
 * it (one stray hit in a long feed is not enough). The idea comes from
 * BlockNSFW's page evidence rule; content/visual.js applies the same numbers.
 */
export const PAGE_EVIDENCE = Object.freeze({ minAdult: 3, minShare: 0.25 });
export function pageEscalates(adult, checked) {
  return Number.isInteger(adult) && Number.isInteger(checked) && checked > 0 && adult <= checked
    && adult >= PAGE_EVIDENCE.minAdult && adult / checked >= PAGE_EVIDENCE.minShare;
}
/** How long a site stays judged strictly after one of its pages was closed for pictures. */
export const STRICT_SITE_MS = 12 * 60 * 60 * 1000;

/** True when the women/men settings need Human's FaceRes description model loaded. */
export function needsFaceres(prefs) {
  return ['female', 'male'].includes(prefs.personBlur)
    && (prefs.appearance === 'faceres' || prefs.evaluateAppearance === true);
}

/** True when the women/men settings need the 64x64 Oarriaga classifier loaded. */
export function needsOarriaga(prefs) {
  return ['female', 'male'].includes(prefs.personBlur)
    && (prefs.appearance === 'oarriaga' || prefs.evaluateAppearance === true);
}

/** Human's FaceRes output as {gender, genderScore} with genderScore the probability of the
 * named class (0.5..1), the scale personDecision uses. Human reports a confidence
 * 2|p - 0.5| truncated to two decimals and capped at 0.99. Null when there is no estimate. */
export function faceresPrediction(description) {
  if (!description || !['female', 'male'].includes(description.gender)) return null;
  const confidence = description.score;
  if (!Number.isFinite(confidence) || confidence < 0 || confidence > 1) return null;
  return { gender: description.gender, genderScore: 0.5 + confidence / 2, appearanceModel: 'faceres' };
}

export function enabled(state) {
  const prefs = visualPreferences(state);
  return prefs.inspectVisual || prefs.personBlur !== 'off';
}

export function validateCapture(message) {
  if (!message || typeof message !== 'object' || typeof message.id !== 'string'
      || !/^[a-zA-Z0-9_-]{1,80}$/.test(message.id)) return false;
  const { width, height, rgba } = message;
  if (!Number.isInteger(width) || !Number.isInteger(height)
      || width < 1 || height < 1 || width > MAX_EDGE || height > MAX_EDGE) return false;
  const expected = 4 * Math.ceil(width * height * 4 / 3);
  return typeof rgba === 'string' && rgba.length === expected
    && rgba.length <= 4 * Math.ceil(MAX_RGBA_BYTES / 3)
    && /^[A-Za-z0-9+/]*={0,2}$/.test(rgba);
}

/** The capture's bytes. The browser's own decoder turns a 384px frame into
 *  bytes in under a millisecond; a per-character callback took about 40 ms,
 *  which was nearly half of a whole verdict. Both paths give the same bytes,
 *  and anything that is not valid base64 is null, never a partial frame. */
export function decodeCapture(rgba) {
  if (typeof rgba !== 'string') return null;
  try {
    if (typeof Uint8Array.fromBase64 === 'function') return Uint8Array.fromBase64(rgba);
    const binary = atob(rgba), length = binary.length, bytes = new Uint8Array(length);
    for (let index = 0; index < length; index++) bytes[index] = binary.charCodeAt(index);
    return bytes;
  } catch { return null; }
}

export function adultDecision(predictions, strict = false) {
  const scores = Object.fromEntries(CLASSES.map(name => [name, 0]));
  if (!Array.isArray(predictions) || predictions.length !== CLASSES.length) return null;
  const seen = new Set();
  for (const entry of predictions) {
    if (!CLASSES.includes(entry?.className) || seen.has(entry.className)
        || !Number.isFinite(entry.probability) || entry.probability < 0 || entry.probability > 1) return null;
    seen.add(entry.className);
    scores[entry.className] = entry.probability;
  }
  if (Math.abs(Object.values(scores).reduce((a, b) => a + b, 0) - 1) > 0.02) return null;
  // Conservative initial thresholds, not a claimed accuracy guarantee. Sexy
  // alone is deliberately insufficient: ordinary sport/medical photos matter.
  // On a site that already showed adult pictures (strict), the bar is lower and
  // a strongly suggestive picture counts too: the evidence is the site's own.
  if (strict) return { block: scores.Porn + scores.Hentai >= 0.50
      || scores.Porn + scores.Hentai + scores.Sexy >= 0.80, scores, strict: true };
  return { block: scores.Porn >= 0.70 || scores.Hentai >= 0.70
      || scores.Porn + scores.Hentai >= 0.85, scores };
}

/**
 * N017 (Wingman Jr., MobileNetV4) gives one unsafe score from 0 to 1. Its
 * thresholds are points on Wingman's own ROC table (42,372 adult and 42,372
 * safe held-out pictures): the usual one is their "neutral" point (about 1.5%
 * of safe pictures covered, about 85% of adult caught); a site that already
 * showed adult pictures gets the 4.4% point (about 92% caught). In BlockNSFW's
 * hand-checked test (1,217 hard safe photos) the neutral point covered 2.6% of
 * safe photos against NSFWJS's 4.4%, and caught 8 of 9 sexualised photos
 * against NSFWJS's 2. What it covers more of is swimwear.
 */
export const N017_THRESHOLDS = Object.freeze({ normal: 0.834, strict: 0.5341 });
export function n017Decision(score, strict = false) {
  if (!Number.isFinite(score) || score < 0 || score > 1) return null;
  const threshold = strict ? N017_THRESHOLDS.strict : N017_THRESHOLDS.normal;
  return { block: score >= threshold, scores: { unsafe: score }, model: 'n017', ...(strict ? { strict: true } : {}) };
}

/**
 * Second opinion for pictures N017 finds borderline: Marqo's NSFW model
 * (ViT-tiny at 384 px, Apache-2.0, trained on a different 220,000-picture set
 * that includes drawings and AI pictures). It only ever adds covers: a picture
 * N017 already covers is not asked, and Marqo alone never covers anything
 * (on our 143 safe Commons photos it rated a baby 0.66, so it must not judge
 * alone). In that set two photos fell in the band (N017 0.548 and 0.807) and
 * Marqo rated both under 0.14, so the second opinion covered none of them.
 * Costs one extra model run only for the few pictures in the band.
 */
export const MARQO_SECOND_OPINION = Object.freeze({ floor: 0.3, nsfw: 0.5 });
export function needsSecondOpinion(decision) {
  const score = decision?.scores?.unsafe;
  return decision?.model === 'n017' && decision.block === false && Number.isFinite(score)
    && score >= MARQO_SECOND_OPINION.floor;
}
export function withSecondOpinion(decision, nsfw) {
  if (!Number.isFinite(nsfw) || nsfw < 0 || nsfw > 1) return decision;
  const scores = { ...decision.scores, marqo: nsfw };
  return nsfw >= MARQO_SECOND_OPINION.nsfw ? { ...decision, block: true, scores, secondOpinion: 'marqo' } : { ...decision, scores };
}

// Human's faceScore measures its optional mesh, not the BlazeFace detector.
// Mesh is intentionally disabled here, so its faceScore is always zero.
export function faceDetections(result) {
  if (result?.error || !Array.isArray(result?.face)) return null;
  const faces = [];
  for (const face of result.face) {
    const score = face?.boxScore ?? face?.score;
    if (!Number.isFinite(score) || score < 0 || score > 1 || !validBox(face?.box)) return null;
    const entry = { faceScore: score, box: face.box };
    // Present only when Human ran its FaceRes description model on this face.
    if (['female', 'male'].includes(face.gender) && Number.isFinite(face.genderScore)) {
      entry.description = { gender: face.gender, score: face.genderScore,
        age: Number.isFinite(face.age) ? face.age : null };
    }
    faces.push(entry);
  }
  return faces;
}

// Pad, do not stretch, portrait and landscape captures for the square detector.
// Keeping this geometry outside TensorFlow makes its coordinate contract testable.
export function squareFrame(width, height) {
  if (!Number.isInteger(width) || !Number.isInteger(height) || width < 1 || height < 1
      || width > MAX_EDGE || height > MAX_EDGE) return null;
  const edge = Math.max(width, height);
  return { edge, x: Math.floor((edge - width) / 2), y: Math.floor((edge - height) / 2) };
}

export function unpadFaces(faces, frame, width, height) {
  return faces.map(face => ({ ...face, box: [face.box[0] - frame.x, face.box[1] - frame.y,
    face.box[2], face.box[3]] })).filter(face => normalizedRegion(face.box, width, height));
}

export function appearancePrediction(probabilities) {
  if (!probabilities || probabilities.length !== 2) return null;
  const values = Array.from(probabilities);
  if (!values.every(value => Number.isFinite(value) && value >= 0 && value <= 1)
      || Math.abs(values[0] + values[1] - 1) > 0.02) return null;
  // A tied output does not express a selected appearance. Leave this unknown
  // rather than inventing a female estimate from the model's output order.
  if (Math.abs(values[0] - values[1]) < 0.000001) return null;
  const index = values[1] > values[0] ? 1 : 0;
  return { gender: index === 0 ? 'female' : 'male', genderScore: values[index] };
}

export function needsAppearanceConfirmation(prediction, mode) {
  return ['female', 'male'].includes(mode) && ['female', 'male'].includes(prediction?.gender)
    && prediction.gender !== mode && Number.isFinite(prediction.genderScore)
    && prediction.genderScore >= OPPOSITE_CONFIDENCE && prediction.genderScore <= 1;
}

// Appearance estimates are not a person's actual gender. Only exclude a face
// when original and mirrored crops agree confidently. Preserve the original
// estimate and explicitly record uncertainty, rather than invent a new label.
export function confirmAppearance(primary, mirrored) {
  const first = appearancePrediction(primary), second = appearancePrediction(mirrored);
  if (!first || !second) return null;
  return { ...first, appearanceUncertain: first.gender !== second.gender
    || Math.min(first.genderScore, second.genderScore) < OPPOSITE_CONFIDENCE };
}

export function personDecision(faces, bodies, mode, width, height) {
  const regions = [];
  if (!PERSON_MODES.includes(mode) || mode === 'off') return { blur: false, mode: 'off', regions, estimated: true };
  for (const face of Array.isArray(faces) ? faces : []) {
    if (!Number.isFinite(face.faceScore) || face.faceScore < 0.60) continue;
    // A weak estimate in either direction is not evidence that a face falls
    // outside the selected preference. Withhold uncertain faces too, without
    // asserting their gender. Only a confident opposite estimate is excluded.
    // A small face leaning the other way is also shown: the estimate is noise at that
    // size. This policy can still hide unintended faces, as disclosed beside the
    // opt-in controls. It is not a full-body/identity guarantee.
    const faceres = face.appearanceModel === 'faceres';
    const opposite = faceres ? FACERES_OPPOSITE[mode] : OPPOSITE_CONFIDENCE;
    // FaceRes is judged on the other side's probability itself, so a face can be shown even
    // when its top guess is the selected side (the men bar sits under one half).
    const otherSide = face.gender !== mode ? face.genderScore : 1 - face.genderScore;
    if (mode !== 'all' && (!['female', 'male'].includes(face.gender) || !Number.isFinite(face.genderScore)
        || face.genderScore < 0.50 || face.genderScore > 1
        || (faceres && otherSide >= opposite && face.appearanceUncertain !== true)
        || (!faceres && face.gender !== mode && (face.genderScore >= opposite && face.appearanceUncertain !== true
          || Math.min(face.box?.[2], face.box?.[3]) < SMALL_FACE_PIXELS)))) continue;
    const region = normalizedRegion(face.box, width, height);
    if (region) regions.push(region);
  }
  if (mode === 'all') {
    for (const body of Array.isArray(bodies) ? bodies : []) {
      if (!Number.isFinite(body.score) || body.score < 0.50) continue;
      const region = normalizedRegion(body.box, width, height);
      if (region) regions.push(region);
    }
  }
  return { blur: regions.length > 0, mode, regions: regions.slice(0, 10), estimated: true };
}

function normalizedRegion(box, width, height) {
  if (!validBox(box) || !Number.isFinite(width) || !Number.isFinite(height) || width < 1 || height < 1) return null;
  const x = Math.max(0, Math.min(width, box[0])) / width;
  const y = Math.max(0, Math.min(height, box[1])) / height;
  const w = Math.max(0, Math.min(width, box[0] + box[2]) / width - x);
  const h = Math.max(0, Math.min(height, box[1] + box[3]) / height - y);
  return w > 0 && h > 0 ? { x, y, width: w, height: h } : null;
}

function validBox(box) {
  return Array.isArray(box) && box.length === 4 && box.every(Number.isFinite) && box[2] > 0 && box[3] > 0;
}

// A backend that was handed out and then could not run the models (the GPU in
// Safari on iPhone can fail when its programs are built) costs the whole load
// time again on every start, and Safari restarts its background page often.
// So the refusal is remembered, until the extension is updated: a new build
// tries the faster backend once more.
export const BACKEND_MEMO_KEY = 'visualBackendMemo';
const MEMO_BACKENDS = ['webgl', 'wasm'];
/** What to save after the engine reported its state; null when there is nothing new to save. */
export function backendMemo(status, version, saved = null) {
  const refused = Array.isArray(status?.refused) ? MEMO_BACKENDS.filter(name => status.refused.includes(name)) : [];
  if (!refused.length || typeof version !== 'string' || !version) return null;
  if (saved?.version === version && Array.isArray(saved.refused) && refused.every(name => saved.refused.includes(name))) return null;
  return { version, refused };
}
/** The backend to ask for first, given what was saved by this same version. */
/**
 * Safari starts on WebAssembly. Measured in Safari (iPhone simulator, 4 Dec
 * 2026) with N017: the GPU backend took 26.7 s to the first verdict after a
 * Safari start (it compiles every program anew), WebAssembly 2.0 s, and all 14
 * visible pictures of a test page were judged in 3.0 s cold, 1.8 s warm. Chrome
 * keeps the GPU: there N017 is ready in under a second. The engine still falls
 * back from WebAssembly to the GPU and the CPU on its own.
 */
export function safariBackend(starting) {
  return starting === 'auto' ? 'wasm' : starting;
}

export function startingBackend(saved, version) {
  if (!saved || saved.version !== version || !Array.isArray(saved.refused)) return 'auto';
  if (!saved.refused.includes('webgl')) return 'auto';
  return saved.refused.includes('wasm') ? 'cpu' : 'wasm';
}
