// Page-level verdicts from the production JavaScript: the word scorer, the meaning judge, and both together.
// Run from tools/text-intent: jsc -m pageeval.js -- <model.bin> <pages.json> [-v]
const R="../../extension/";
const { buildIndex, scorePage } = await import(R+"lib/score.js");
const { loadIntent, judgePage, decideText } = await import(R+"lib/intent.js");
const model = loadIntent(readFile(arguments[0], "binary"));
const index = buildIndex(JSON.parse(readFile(R+"seed/terms.json")));
const pages = JSON.parse(readFile(arguments[1]));
const by = new Map();
const t0 = Date.now(); let n = 0;
for (const [doc, p] of Object.entries(pages)) {
  const zones = p.zones ?? { title: "", body: p.text };
  const words = scorePage(zones, index, 50, {});
  const intent = judgePage(model, zones);
  const final = decideText(words, intent);
  const g = by.get(p.src) ?? { n: 0, label: p.label, old: 0, intent: 0, final: 0 };
  g.n++; g.old += words.block; g.intent += intent.lure; g.final += final.block; by.set(p.src, g); n++;
  if (arguments[2] === "-v") print(`${final.block ? "BLOCK" : "allow"} ${final.reason.padEnd(9)} old=${words.block ? 1 : 0} share=${intent.share.toFixed(2)} about=${intent.aboutShare.toFixed(2)} line=${intent.lineShare.toFixed(2)} head=${intent.headline.toFixed(2)} lp=${intent.lurePassages}/${intent.passages} ${p.label === 2 || p.label === "adult" ? "ADULT " : "benign"} ${doc}`);
}
print(`${n} pages, ${((Date.now() - t0) / n).toFixed(1)} ms/page (words + meaning)`);
print("source".padEnd(22) + "label    n   old-words  meaning   final   (share blocked)");
const tot = {};
for (const [src, g] of [...by].sort((a, b) => String(a[1].label).localeCompare(String(b[1].label)) || a[0].localeCompare(b[0]))) {
  print(src.padEnd(22) + String(g.label).padEnd(6) + String(g.n).padStart(4) + (g.old / g.n).toFixed(3).padStart(11) + (g.intent / g.n).toFixed(3).padStart(9) + (g.final / g.n).toFixed(3).padStart(8));
  const k = g.label === 2 || g.label === "adult" ? "adult" : "benign"; const t = tot[k] ??= { n: 0, old: 0, intent: 0, final: 0 };
  t.n += g.n; t.old += g.old; t.intent += g.intent; t.final += g.final;
}
for (const [k, t] of Object.entries(tot)) print(`${k.toUpperCase().padEnd(22)}      ${String(t.n).padStart(4)}${(t.old / t.n).toFixed(3).padStart(11)}${(t.intent / t.n).toFixed(3).padStart(9)}${(t.final / t.n).toFixed(3).padStart(8)}`);
