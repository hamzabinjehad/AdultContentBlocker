/**
 * Meaning, not words: does this text invite the reader into adult content, or
 * does it only talk about it?
 *
 * The term list (score.js) counts words, so it cannot tell a recovery book that
 * says "porn" forty times from a porn site, and it cannot see an erotic story
 * that uses no listed word at all. This file is the judge that can. It reads a
 * passage as a whole and answers one of three ways:
 *
 *     lure     the text IS adult content or invites to it: a video listing, an
 *              erotic story, a "come chat with me" lure, sexting
 *     about    the text TALKS ABOUT sexual topics: recovery, rulings, health,
 *              education, news, law, research
 *     neutral  everything else
 *
 * Only `lure` can block. A word never blocks by itself.
 *
 * The model is small and runs here in plain JavaScript: no runtime, no network.
 * Each word is looked up in a table (its own row when it is a common word, plus
 * rows for its letter groups, so a misspelt or unseen word still lands near its
 * relatives), neighbouring word pairs get rows too (so "quit porn" and "free
 * porn" are different evidence), the rows are averaged, and a small network
 * turns the average into the three answers. It was trained on labelled passages
 * in English, Arabic and other languages; tools/text-intent/ holds the recipe.
 *
 * Pure by design, like normalize.js: no `chrome.*`, no DOM. The Android port
 * (IntentModel.java) reads the same file and must give the same numbers;
 * intent_cases.json is the fixture both test suites assert.
 */
import { normalize } from "./normalize.js";

const MAGIC = [0x48, 0x49, 0x4e, 0x54, 0x31]; // "HINT1"
const WORD = /[\p{L}\p{N}]+/gu;

/** UTF-8 to text. Written out because the test runner (bare JavaScriptCore) has no
 *  TextDecoder; the file is trusted package content, so malformed bytes are not handled. */
function utf8(bytes) {
  let out = "";
  const parts = [];
  for (let i = 0; i < bytes.length;) {
    const b = bytes[i++];
    let cp;
    if (b < 0x80) cp = b;
    else if (b < 0xe0) cp = ((b & 0x1f) << 6) | (bytes[i++] & 0x3f);
    else if (b < 0xf0) cp = ((b & 0x0f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f);
    else cp = ((b & 0x07) << 18) | ((bytes[i++] & 0x3f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f);
    out += String.fromCodePoint(cp);
    if (out.length > 8192) { parts.push(out); out = ""; }
  }
  parts.push(out);
  return parts.join("");
}

/** Read the model file. Throws on anything that is not exactly the expected layout. */
export function loadIntent(bytes) {
  const u8 = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  for (let i = 0; i < MAGIC.length; i++) if (u8[i] !== MAGIC[i]) throw new Error("Not an intent model");
  const view = new DataView(u8.buffer, u8.byteOffset, u8.byteLength);
  const headerLength = view.getUint32(5, true);
  let at = 9;
  const header = JSON.parse(utf8(u8.subarray(at, at + headerLength)));
  at += headerLength;
  const { dim, vocab: vocabCount, grams, pairs, hidden, classes, vocabBytes } = header;
  if (![dim, vocabCount, grams, pairs, hidden, classes, vocabBytes].every(Number.isInteger) || classes !== 3) {
    throw new Error("Bad intent model header");
  }
  const words = utf8(u8.subarray(at, at + vocabBytes)).split("\n");
  if (words.length !== vocabCount) throw new Error("Bad intent vocabulary");
  at += vocabBytes;
  const vocab = new Map();
  for (let i = 0; i < words.length; i++) vocab.set(words[i], i);
  const take = (length) => {
    if (at + length > u8.byteLength) throw new Error("Truncated intent model");
    const out = u8.subarray(at, at + length);
    at += length;
    return out;
  };
  const int8 = (length) => { const b = take(length); return new Int8Array(b.buffer, b.byteOffset, length); };
  // Float tables are copied: the file gives no 4-byte alignment guarantee.
  const float32 = (count) => new Float32Array(take(count * 4).slice().buffer);
  const model = {
    dim, vocabCount, grams, pairs, hidden, vocab,
    version: header.version ?? "",
    maxWords: header.maxWords ?? 160,
    maxWordLength: header.maxWordLength ?? 24,
    gramMin: header.gramMin ?? 3,
    gramMax: header.gramMax ?? 5,
    unitScale: header.unitScale,
    pairScale: header.pairScale,
    units: int8((vocabCount + grams) * dim),
    pairTable: int8(pairs * dim),
    hiddenWeight: float32(hidden * 2 * dim),
    hiddenBias: float32(hidden),
    outWeight: float32(3 * hidden),
    outBias: float32(3),
    cache: new Map(),
  };
  if (at !== u8.byteLength) throw new Error("Trailing bytes in intent model");
  return model;
}

/** FNV-1a over UTF-16 code units; the same hash in Python, Java and here. */
export function hash(text) {
  let h = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 16777619) >>> 0;
  return h;
}

/** Words as the model reads them: normalised, split on non-letters, long words cut. */
export function intentWords(text, model) {
  const found = normalize(text).match(WORD) ?? [];
  const out = [];
  for (const word of found) {
    if (out.length >= model.maxWords) break;
    out.push(word.length > model.maxWordLength ? Array.from(word).slice(0, model.maxWordLength).join("") : word);
  }
  return out;
}

const CACHE_LIMIT = 20000;

/** Table rows of one word: its own (when listed) and its letter groups in "<word>". */
function wordRows(word, model) {
  let rows = model.cache.get(word);
  if (rows) return rows;
  const list = [];
  const own = model.vocab.get(word);
  if (own !== undefined) list.push(own);
  const letters = Array.from(`<${word}>`);
  for (let n = model.gramMin; n <= model.gramMax; n++) {
    for (let a = 0; a + n <= letters.length; a++) {
      list.push(model.vocabCount + hash(letters.slice(a, a + n).join("")) % model.grams);
    }
  }
  rows = Int32Array.from(list);
  if (model.cache.size >= CACHE_LIMIT) model.cache.clear();
  model.cache.set(word, rows);
  return rows;
}

/**
 * Judge one passage.
 * @returns {{lure:number, about:number, neutral:number, words:number}} probabilities, summing to 1
 */
export function judgePassage(model, text) {
  return judgeWords(model, intentWords(text, model));
}

function judgeWords(model, words) {
  const { dim, hidden } = model;
  const input = new Float64Array(2 * dim);
  let count = 0;
  for (const word of words) {
    const rows = wordRows(word, model);
    for (let r = 0; r < rows.length; r++) {
      const base = rows[r] * dim;
      for (let d = 0; d < dim; d++) input[d] += model.units[base + d];
    }
    count += rows.length;
  }
  // An empty passage reads the padding row, as in training.
  if (count === 0) {
    const base = model.vocabCount * dim;
    for (let d = 0; d < dim; d++) input[d] += model.units[base + d];
    count = 1;
  }
  const unit = model.unitScale / count;
  for (let d = 0; d < dim; d++) input[d] *= unit;
  let pairCount = 0;
  for (let i = 0; i + 1 < words.length; i++) {
    const base = (hash(`${words[i]} ${words[i + 1]}`) % model.pairs) * dim;
    for (let d = 0; d < dim; d++) input[dim + d] += model.pairTable[base + d];
    pairCount++;
  }
  if (pairCount === 0) {
    for (let d = 0; d < dim; d++) input[dim + d] += model.pairTable[d];
    pairCount = 1;
  }
  const pair = model.pairScale / pairCount;
  for (let d = 0; d < dim; d++) input[dim + d] *= pair;

  const width = 2 * dim;
  const logits = [model.outBias[0], model.outBias[1], model.outBias[2]];
  for (let h = 0; h < hidden; h++) {
    let sum = model.hiddenBias[h];
    const base = h * width;
    for (let d = 0; d < width; d++) sum += model.hiddenWeight[base + d] * input[d];
    if (sum <= 0) continue;
    logits[0] += model.outWeight[h] * sum;
    logits[1] += model.outWeight[hidden + h] * sum;
    logits[2] += model.outWeight[2 * hidden + h] * sum;
  }
  const top = Math.max(logits[0], logits[1], logits[2]);
  const e = logits.map((v) => Math.exp(v - top));
  const total = e[0] + e[1] + e[2];
  return { neutral: e[0] / total, about: e[1] / total, lure: e[2] / total, words: words.length };
}

/** Words in one passage of a page body. Listing pages show a dozen short titles
 *  in this space; a story or an article shows a paragraph. */
export const PASSAGE_WORDS = 60;
/** A line this long is prose; shorter lines (titles, labels, chat messages) gather. */
export const PROSE_LINE_WORDS = 25;
/** Passages judged per page. A longer page is sampled evenly, start to end. */
export const MAX_PASSAGES = 240;
/** A passage this sure is a lure. */
export const LURE = 0.8;
/** One passage alone decides a short page only when it is this sure. */
export const SURE_LURE = 0.93;
/** A passage shorter than this is not counted as lure beside other passages. */
export const MIN_LURE_WORDS = 8;
/** A headline (title, description, heading) this sure sets the page's subject. */
export const HEADLINE_LURE = 0.85;

/** Split a page body into passages: lines are gathered until a passage is full,
 *  and a long paragraph is cut into full passages. */
export function passages(model, body) {
  const out = [];
  let current = [];
  const flush = () => { if (current.length) { out.push(current); current = []; } };
  for (const line of String(body ?? "").split("\n")) {
    const found = normalize(line).match(WORD);
    if (!found) continue;
    // A long line is prose. It starts its own passage, so the labels gathered before it
    // (a listing, a menu) are judged as what they are, and it ends its passage too.
    const prose = found.length >= PROSE_LINE_WORDS;
    if (prose && current.length >= MIN_LURE_WORDS) flush();
    for (const raw of found) {
      current.push(raw.length > model.maxWordLength
        ? Array.from(raw).slice(0, model.maxWordLength).join("") : raw);
      if (current.length >= PASSAGE_WORDS) flush();
    }
    if (prose) flush();
  }
  flush();
  if (out.length <= MAX_PASSAGES) return out;
  const sampled = [];
  for (let i = 0; i < MAX_PASSAGES; i++) sampled.push(out[Math.floor(i * out.length / MAX_PASSAGES)]);
  return sampled;
}

/** Sentences shorter than this are not judged alone. */
export const MIN_LINE_WORDS = 4;
/** Sentences judged per page; a longer page is read evenly, start to end. */
export const MAX_LINES = 1500;

/**
 * The share of a page's sentences (by words) that are lure text when each is read alone.
 *
 * A passage is an average, and an average can be steered: a listing that drops "recovery"
 * and "addiction" among its lines reads, as a whole, like a discussion. Sentence by sentence
 * it does not: "Watch free videos in HD" is still an invitation. A real discussion is the
 * other way round, almost none of its sentences invite. Used only beside the word verdict.
 */
export function lureLineShare(model, body) {
  const parts = String(body ?? "").split(/[.!?؟\n]+/);
  const step = Math.max(1, Math.ceil(parts.length / MAX_LINES));
  let total = 0, lure = 0;
  for (let i = 0; i < parts.length; i += step) {
    if (parts[i].length < 8) continue;
    const found = intentWords(parts[i], model);
    if (found.length < MIN_LINE_WORDS) continue;
    total += found.length;
    if (judgeWords(model, found).lure >= LURE) lure += found.length;
  }
  return total ? lure / total : 0;
}

/**
 * Judge a whole page.
 *
 * A page is a lure when a real share of what it says is lure text, not when a
 * line of it is: a recovery book may quote the banner it warns about, and a
 * news page may carry one bad advert. The headline zones say what the page is
 * for, so a lure headline needs less of the body behind it.
 *
 * @param {Object} zones { title, meta, heading, body } as scan.js collects them
 * @returns {{lure:boolean, share:number, lurePassages:number, passages:number, words:number, headline:number}}
 */
export function judgePage(model, zones) {
  const body = passages(model, zones?.body);
  let words = 0, lureWords = 0, aboutWords = 0, lurePassages = 0, surePassages = 0;
  for (const passage of body) {
    const verdict = judgeWords(model, passage);
    words += passage.length;
    // A leftover scrap of a few words is too little to call; it counts only when it is
    // all the page says.
    if (verdict.lure >= LURE && (passage.length >= MIN_LURE_WORDS || body.length === 1)) {
      lureWords += passage.length;
      lurePassages++;
      if (verdict.lure >= SURE_LURE) surePassages++;
    } else if (verdict.about >= 0.5) aboutWords += passage.length;
  }
  let headline = 0;
  for (const zone of ["title", "meta", "heading"]) {
    const text = zones?.[zone];
    if (!text) continue;
    const found = intentWords(text, model);
    if (found.length < 2) continue;
    headline = Math.max(headline, judgeWords(model, found).lure);
  }
  const share = words ? lureWords / words : 0;
  const aboutShare = words ? aboutWords / words : 0;
  const lineShare = lureLineShare(model, zones?.body);
  const lureHeadline = headline >= HEADLINE_LURE;
  let lure;
  if (words < 12) {
    // Next to no body text (a player, a gallery): the headline is all there is.
    lure = lureHeadline;
  } else if (lureHeadline) {
    // The page says what it is, so less of the body is needed behind it: a quarter of it,
    // or, on a page with little text, a headline that leaves no doubt and a body that is
    // not a discussion. A title is short, and short is where the judge is noisiest.
    lure = share >= 0.25 || (words < 60 && headline >= SURE_LURE && aboutShare < 0.25);
  } else {
    // No headline to lean on. Two lure passages agree with each other; one passage alone
    // (a short page) must leave no doubt, because one passage is where the judge is noisiest:
    // a kiss in a novel and a mild lure can score alike.
    lure = (share >= 0.35 && (lurePassages >= 2 || (surePassages >= 1 && words <= PASSAGE_WORDS * 2)))
      || (lurePassages >= 8 && share >= 0.2);
  }
  return { lure, share, aboutShare, lineShare, lurePassages, passages: body.length, words, headline };
}

/**
 * The final answer for a page: the word scorer's verdict and the meaning
 * judge's verdict, combined.
 *
 *   - Lure text blocks, with or without a listed word.
 *   - A page the words would block stays open when the judge reads it as
 *     talk ABOUT the subject: the recovery book, the ruling, the news report.
 *     Two lure passages on such a page keep the block.
 *   - A page the words would block and the judge does not read as a
 *     discussion (a language it has seen little of, a page of two words,
 *     ordinary text padded around the terms) still blocks: the words were
 *     the evidence and nothing spoke against them.
 *   - The reader's own typed words keep their old force. They chose them.
 *   - Without the model (missing or failed to load) the word verdict stands,
 *     exactly as before this file existed.
 *
 * @param {{block:boolean, hits?:Map}} words  scorePage() result
 * @param {?Object} intent                    judgePage() result, or null
 * @param {Iterable<string>} [ownWords]       the user's own block words, normalised
 * @returns {{block:boolean, reason:string}}
 */
export function decideText(words, intent, ownWords = []) {
  if (!intent) return { block: Boolean(words?.block), reason: words?.block ? "words" : "none" };
  if (intent.lure) return { block: true, reason: "lure" };
  if (!words?.block) return { block: false, reason: "none" };
  for (const own of ownWords) if (words.hits?.has(own)) return { block: true, reason: "own-words" };
  // A tight cluster of promotion and explicit terms (score.js localPromotion) has its own
  // nearby-context rule and was built to survive padding. It stands.
  if (words.localEvidence) return { block: true, reason: "words-local" };
  // Lure text beside the words settles it, whatever else is on the page: two passages, or
  // a quarter of what the page says. Recovery wording pasted around a listing does not make
  // it a discussion.
  if ((intent.lurePassages >= 2 && intent.share >= WORDS_LURE_SHARE) || intent.share >= WORDS_LURE_QUARTER) {
    return { block: true, reason: "words-and-lure" };
  }
  // Or most of its sentences are invitations when read one at a time, on a page that does
  // not plainly read as a discussion (sentences alone are short, and short is noisy).
  const lureHeadline = intent.headline >= HEADLINE_LURE;
  if (intent.lineShare >= LURE_LINE_SHARE && (lureHeadline || intent.aboutShare < 0.6)) {
    return { block: true, reason: "words-and-lure-lines" };
  }
  // The one way out: the page reads as a discussion of the subject. Under a headline that
  // reads as an invitation, nearly all of it must.
  const discussed = intent.aboutShare >= (lureHeadline ? CLEAR_ABOUT_SHARE : ABOUT_SHARE);
  if (discussed && intent.words >= PLACEABLE_WORDS) {
    return { block: false, reason: "about" };
  }
  return { block: true, reason: "words" };
}

/** Lure share that, beside the words, keeps a block on a page that also discusses the subject. */
export const WORDS_LURE_SHARE = 0.1;
/** Lure share that keeps a block beside the words even from a single passage. */
export const WORDS_LURE_QUARTER = 0.25;
/** Share of sentences (by words) reading as lure that, beside the words, keeps a block. */
export const LURE_LINE_SHARE = 0.4;
/** Fewer words than this cannot be placed; the word verdict stands. */
export const PLACEABLE_WORDS = 30;
/** Share of a page's words in passages read as discussion that marks the page as one. */
export const ABOUT_SHARE = 0.3;
/** The same, under a headline that reads as an invitation. */
export const CLEAR_ABOUT_SHARE = 0.7;
