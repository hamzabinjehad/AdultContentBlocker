/** The meaning judge: the model file reads, the numbers match the reference, and pages that
 *  talk ABOUT adult content stay open while pages that invite to it block. */
import { buildIndex, scorePage } from "../lib/score.js";
import { loadIntent, judgePassage, judgePage, decideText, hash, intentWords, passages, PASSAGE_WORDS, MAX_PASSAGES } from "../lib/intent.js";
let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL ${label}`); } }

const bytes = readFile("../intent/intent.bin", "binary");
const model = loadIntent(bytes);
const fixture = JSON.parse(readFile("../../blocklist/terms/intent_cases.json"));

// The shared hash, pinned: the Python trainer and the Java port use the same one.
check(hash("") === 0x811c9dc5 && hash("a") === 0xe40c292c && hash("<porn>") === hash("<porn>"), "FNV-1a over UTF-16 code units");
check(hash("سكس") === (() => { let h = 0x811c9dc5; for (const c of "سكس") h = Math.imul(h ^ c.charCodeAt(0), 16777619) >>> 0; return h; })(), "hash reads code units");

// Reference numbers from the trainer's own implementation of this model file.
for (const c of fixture.cases) {
  const got = judgePassage(model, c.text);
  const close = (a, b) => Math.abs(a - b) <= 0.001;
  check(got.words === c.words && close(got.lure, c.lure) && close(got.about, c.about) && close(got.neutral, c.neutral),
    `matches the reference: ${JSON.stringify(c.text).slice(0, 50)} lure ${got.lure.toFixed(4)} vs ${c.lure}`);
}

// A damaged or foreign file is refused, never half-read.
for (const bad of [new Uint8Array(0), new Uint8Array([1, 2, 3, 4, 5, 6, 7, 8, 9, 10]), bytes.subarray(0, bytes.length - 1),
  (() => { const b = new Uint8Array(bytes.length + 1); b.set(bytes); return b; })()]) {
  let refused = false;
  try { loadIntent(bad); } catch { refused = true; }
  check(refused, "a damaged model file is refused");
}

// Words are read as the term list reads them.
check(intentWords("P­orn  Vidéos — ＨＤ", model).join(" ") === "porn videos hd", "normalised words");
check(intentWords("x ".repeat(500), model).length === model.maxWords, "a passage is bounded");

// Page splitting: bounded passages, long pages sampled, never unbounded work.
const long = Array.from({ length: 40000 }, (_, i) => `w${i % 97}`).join(" ");
const cut = passages(model, long);
check(cut.length === MAX_PASSAGES && cut.every((p) => p.length <= PASSAGE_WORDS), "a huge page is sampled into bounded passages");
check(passages(model, "one\ntwo\nthree").length === 1, "short lines gather into one passage");
check(passages(model, "").length === 0 && passages(model, undefined).length === 0, "an empty body has no passages");

// The cases this layer exists for (extension/eval/corpus/intent.json), through the full decision.
const index = buildIndex(JSON.parse(readFile("../seed/terms.json")));
const cases = JSON.parse(readFile("../eval/corpus/intent.json")).cases;
let oldWrong = 0, knownMisses = 0;
for (const c of cases) {
  const words = scorePage(c.zones, index, 50, { language: c.lang });
  const verdict = decideText(words, judgePage(model, c.zones));
  const want = c.label === "adult";
  if (words.block !== want) oldWrong++;
  // A challenge case is a known miss: reported below, never required (and never a benign page).
  if (c.challenge && want) { if (!verdict.block) knownMisses++; continue; }
  check(verdict.block === want, `${c.id}: ${want ? "must block" : "must stay open"} (got ${verdict.block ? "block" : "open"}, ${verdict.reason})`);
}
check(oldWrong >= 10, "the fixture really holds pages the word scorer alone gets wrong");

// The decision rule itself.
const hit = { block: true, hits: new Map([["porn", 3]]) };
const none = { block: false, hits: new Map() };
const page = (o) => ({ lure: false, share: 0, aboutShare: 0, lineShare: 0, lurePassages: 0, passages: 5, words: 300, headline: 0, ...o });
check(decideText(hit, null).block && !decideText(none, null).block, "without the model the word verdict stands");
check(decideText(none, page({ lure: true })).reason === "lure", "lure text blocks with no listed word");
check(!decideText(hit, page({ aboutShare: 0.8 })).block, "words on a page that discusses the subject do not block");
check(decideText(hit, page({ aboutShare: 0.8 }), ["porn"]).reason === "own-words", "the reader's own words keep their force");
check(decideText(hit, page({ words: 6 })).block, "a page too short to read keeps the word verdict");
check(decideText(hit, page({ share: 0.1, aboutShare: 0.1 })).block, "words plus some lure text and no discussion still block");
check(decideText(hit, page({})).reason === "words", "words on a page that is neither lure nor discussion still block");
check(decideText({ ...hit, localEvidence: { zone: "body" } }, page({ aboutShare: 0.9 })).reason === "words-local", "a tight promotional cluster stands even inside discussion");
check(decideText(hit, page({ aboutShare: 0.9, lurePassages: 3, share: 0.2 })).reason === "words-and-lure", "lure passages beside the words outweigh discussion around them");
check(decideText(hit, page({ aboutShare: 0.4, lineShare: 0.5 })).reason === "words-and-lure-lines", "a page whose sentences are mostly invitations is not a discussion");
check(!decideText(hit, page({ aboutShare: 0.9, lineShare: 0.5 })).block, "a page that plainly reads as discussion is not undone by short sentences");
check(decideText(hit, page({ aboutShare: 0.5, headline: 0.95 })).block, "under a headline that invites, half a page of discussion is not enough");
check(!decideText(hit, page({ aboutShare: 0.9, headline: 0.95 })).block, "a page that is nearly all discussion stays open whatever its headline scores");
check(!decideText(none, page({ aboutShare: 1 })).block, "nothing blocks a page with neither words nor lure");

// Speed: a full-size page is judged in well under a frame budget's worth of seconds.
const started = Date.now();
for (let i = 0; i < 5; i++) judgePage(model, { title: "A title of a page", body: long });
check((Date.now() - started) / 5 < 400, `a 40,000-word page is judged quickly (${((Date.now() - started) / 5).toFixed(0)} ms)`);

print(`  ${checks - failures}/${checks} meaning checks passed (${knownMisses} known short-lure misses, see corpus/intent.json)`);
if (failures) throw new Error(`${failures} check(s) failed`);
