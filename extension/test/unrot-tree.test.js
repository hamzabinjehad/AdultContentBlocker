// Unrot's tree a day in the browser (unrot/tree.js), held to the apps' TreeRuns
// (android/core/.../TreeRuns.java, ios/Unrot/UnrotCore.swift), the ring of
// adult switches (unrot/protect.js), the popup's site row, and what the worker
// adds for them (`privateWindows`, `life.since`, Today's `since` and `forest`).
globalThis.chrome = {
  storage: { local: { get: async () => ({}), set: async () => {} }, session: { get: async () => ({}), set: async () => {} } },
  runtime: { id: "unrotid", getURL: (p) => `chrome-extension://unrotid/${p}` },
  i18n: { getUILanguage: () => "en" },
};
const T = await import("../unrot/tree.js");
const R = await import("../unrot/protect.js");
const P = await import("../unrot/popup-state.js");
const W = await import("../worker/unrot.js");
const B = await import("../lib/own-book.js");

let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL  ${label}`); } }

// ── Stages by the clock, as the apps ─────────────────────────────────────
check(T.stageAt(0, 0) === 0 && T.stageAt(8 * 60 + 59, 0) === 0, "a seed until 9");
check(T.stageAt(9 * 60, 0) === 1 && T.stageAt(11 * 60, 0) === 2 && T.stageAt(13 * 60, 0) === 3 && T.stageAt(18 * 60, 0) === 4,
      "sprout at 9, sapling at 11, young at 1 pm, full at 6 pm");
check(T.stageAt(23 * 60 + 59, 0) === 4, "full until the day ends");
check(T.stageAt(2 * 60, 3) === 4 && T.stageAt(3 * 60, 3) === 0, "a day that ends at 3 am keeps the full tree until then");
check(T.stageAt(60, 9) === T.stageAt(60, 4), "the day ends at 4 am at the latest");
check(T.stageHour(1) === 9 && T.stageHour(4) === 18 && T.stageHour(99) === 18 && T.stageHour(-3) === 0, "stage hours, clamped");
check(T.dayOf(100, 60, 2) === 99 && T.dayOf(100, 120, 2) === 100 && T.dayOf(100, 0, 0) === 100, "before the day ends it is still yesterday");
check(T.dayPart(9 * 60, 0) === 0.5 && T.dayPart(20 * 60, 0) === 1 && T.dayPart(30, 1) === 1, "day part: seed to full tree");
check(Math.abs(T.dayLinePart(9 * 60, 0) - 0.375) < 1e-9 && T.dayLinePart(18 * 60, 0) === 0.75, "the day line puts 6 pm at three quarters");
check(Math.abs(T.dayLinePart(21 * 60, 0) - 0.875) < 1e-9 && T.dayLinePart(23 * 60 + 59, 0) < 1, "then on to midnight");
check(T.minutesToDayEnd(23 * 60, 0) === 60 && T.minutesToDayEnd(60, 2) === 60 && T.minutesToDayEnd(23 * 60, 2) === 180, "minutes to the day's end");
const marks = T.dayLineMarks(0);
check(marks.map((m) => m.text).join() === "9 am,1 pm,6 pm,midnight", "the day line's dots: 9 am, 1 pm, 6 pm, midnight");
check(Math.abs(marks[1].at - 0.75 * 13 / 18) < 1e-9 && marks[3].at === 1, "at the phones' places");
check(T.dayLineMarks(2)[3].text === "2 am" && T.hourText(0) === "12 am" && T.hourText(12) === "12 pm", "hours in words");

// ── The forest, as TreeRuns.read ─────────────────────────────────────────
{
  const f = T.read(10, 15);
  check(f.trees.length === 5 && f.trees.map((t) => t.kind).join() === "oak,pine,olive,oak,pine", "kinds in turn: oak, pine, olive");
  check(f.todayKind === "olive" && f.planted === 5 && f.inARow === 5, "today is the next kind, every day planted");
  const dry = T.read(10, 15, [12]);
  check(dry.trees[2].dry && dry.trees[3].kind === "willow" && dry.inARow === 2, "a dry day, then a willow; the run starts again");
  check(dry.trees[4].kind === "oak", "after the willow the turn goes on from the planted count (oak, pine, willow: three)");
  check(T.read(10, 15, [], [], { 11: "cherry", 13: "nonsense" }).trees[1].kind === "cherry", "a chosen kind is kept");
  check(T.read(10, 15, [], [], { 13: "nonsense" }).trees[3].kind === "oak", "an unknown kind falls back to the turn");
  check(T.read(10, 10, [], [], {}, "lemon").todayKind === "lemon", "today's choice counts for today");
  check(T.read(20, 15).trees.length === 0 && T.read(20, 15).today === 15, "a start after today counts as today");
  check(T.read(0, 40000).trees.length === 20000, "a clock years back cannot make the loop endless");
  const great = T.read(0, 31);
  check(great.trees[29].great && !great.trees[28].great, "every 30th clean day is a great tree");
}

// ── Paintings and words ──────────────────────────────────────────────────
check(T.treeArt("oak", 0) === "tree_soil" && T.treeArt("oak", 1) === "tree_sapling" && T.treeArt("oak", 3) === "tree_sapling",
      "soil for a seed, the sapling until it is full");
check(T.treeArt("pine", 4) === "tree_pine" && T.treeArt("oak", 4, true) === "tree_dry" && T.treeArt("x", 4) === "tree_oak", "then its kind; dry is dry");
check(T.treeScale(3) === 0.58, "the young tree stands at 58% of the jar, as the approved design draws it");
check([0, 1, 2, 3, 4].every((s) => T.treeScale(s) > 0.3 && T.treeScale(s) < 0.6), "every stage fits the dome");
check(T.treeTitle(0) === "Today's seed" && T.treeTitle(2) === "Growing" && T.treeTitle(4) === "Full tree" && T.treeTitle(4, true) === "Dry today", "titles");
check(T.treeLine("oak", 3) === "Young oak · full tree at 6 pm", "Young oak · full tree at 6 pm");
check(T.treeLine("oak", 0) === "Sprouts at 9 am · planted at midnight", "a seed's line");
check(T.treeLine("pine", 4, false, 2) === "Pine tree · planted at 2 am", "a full tree's line");
check(T.jarCaption("oak", 3) === "Today's oak · full at 6 pm", "the closed page's caption");
for (const kind of T.ALL_KINDS) {
  let present = true;
  try { readFile(`../unrot/tree/tree_${kind}.webp`, "binary"); } catch { present = false; }
  check(present, `the ${kind} painting ships`);
}
for (const file of ["tree_soil", "tree_sapling", "tree_dry", "glass_empty", "glass_dome"]) {
  let present = true;
  try { readFile(`../unrot/tree/${file}.webp`, "binary"); } catch { present = false; }
  check(present, `${file} ships`);
}

// ── The browser's own forest: real days only ─────────────────────────────
{
  const day = 86400000;
  const now = new Date(2026, 10, 29, 14, 10).getTime();
  const since = new Date(2026, 10, 25, 20, 0).getTime();
  const f = T.browserForest(since, now);
  check(f.source === "browser" && f.trees.length === 4 && f.planted === 4, "four whole days kept: four trees");
  check(f.todayKind === "pine" && f.trees.map((t) => t.kind).join() === "oak,pine,olive,oak", "kinds in turn from the first day");
  check(T.browserForest(null, now).trees.length === 0, "no book yet: today is the first day, no trees");
  check(T.browserForest(now + day, now).trees.length === 0, "a first moment in the future invents nothing");
  const strip = T.weekStrip(T.browserForest(now - 20 * day, now));
  check(strip.length === 7 && strip[6].today && strip[6].letter === "today", "the week: six days and today");
  check(T.weekStrip(f).length === 5, "never a tree before the forest began");
  check(T.weekdayLetter(T.calendarDay(new Date(2026, 10, 30, 12).getTime())) === "M", "30 November 2026 is a Monday");
  const tree = T.todayTree(f, now);
  check(tree.stage === 3 && tree.art === "tree_sapling" && tree.title === "Growing", "at 2:10 pm today's tree is young");
  check(T.todayTree(f, new Date(2026, 10, 29, 8, 0).getTime()).art === "tree_soil", "at 8 am a seed");
  check(T.todayTree(f, new Date(2026, 10, 29, 19, 0).getTime()).art === "tree_pine", "at 7 pm the full pine");
}

// ── The Mac app's forest, when it sends one ──────────────────────────────
{
  const good = { ok: true, today: 100, todayKind: "willow", inARow: 0, dayEndHour: 2,
                 trees: [{ day: 98, kind: "oak" }, { day: 99, kind: "pine", dry: true }] };
  const f = T.appForest(good);
  check(f && f.source === "app" && f.trees.length === 2 && f.trees[1].dry && f.dayEndHour === 2, "a well-formed forest is used");
  check(T.appForest({ ...good, trees: [{ day: 100, kind: "oak" }] }) === null, "a tree on today or later is refused");
  check(T.appForest({ ...good, todayKind: "rose" }) === null && T.appForest({ ...good, ok: false }) === null, "unknown kinds and failures are refused");
  check(T.forestFor({ ok: true, forest: good, since: 5 }, Date.now()).source === "app", "the app's forest wins");
  check(T.forestFor({ ok: true, forest: null, since: null }, Date.now()).source === "browser", "otherwise the browser's own days");
}

// ── The test clock ───────────────────────────────────────────────────────
{
  const now = new Date(2026, 10, 29, 10, 0).getTime();
  const at = T.clockOverride("?reason=domain&at=18:30", now);
  check(new Date(at).getHours() === 18 && new Date(at).getMinutes() === 30, "?at=18:30 names half past six today");
  check(T.clockOverride("?at=25:00", now) === null && T.clockOverride("", now) === null, "nothing else moves the clock");
}

// ── The ring of adult switches ───────────────────────────────────────────
{
  const shield = { on: true, status: "applied", sites: 479123, words: true, pictures: true };
  const all = R.adultSwitches({ shield, privateWindows: true });
  const sum = R.ringSummary(all);
  check(all.length === 3 && sum.closed === 3 && sum.tone === "ok" && sum.next === null, "three of three closed");
  check(all[0].sub === "479,000 sites, in every tab", "the site count, rounded down");
  check(sum.verdict === "Adult content is closed", "the verdict when every switch is closed");
  const priv = R.ringSummary(R.adultSwitches({ shield, privateWindows: false }));
  check(priv.count === "2 of 3 closed" && priv.switchesCount === "2 of 3 switches closed", "2 of 3");
  check(priv.next.id === "private" && priv.next.fix.kind === "extensions" && priv.verdict === "Private windows can open", "private windows are the next fix");
  check(priv.next.short === "Private windows are open" && priv.next.next === "Next: let Unlure in. One switch.", "the popup's words for it");
  const limited = R.ringSummary(R.adultSwitches({ shield: { ...shield, on: false, status: "limited" }, privateWindows: false }));
  check(limited.next.id === "sites" && limited.next.fix.kind === "extensions", "adult sites come first, before private windows");
  const failed = R.adultSwitches({ shield: { ...shield, on: false, status: "failed" }, privateWindows: true });
  check(failed[0].fix.kind === "retry", "a list that needs repair offers to check again");
  const pics = R.adultSwitches({ shield: { ...shield, pictures: false }, privateWindows: true });
  check(pics[1].on === false && pics[1].fix.kind === "turnOn" && pics[1].fix.patch.inspectVisual === true && !("inspectText" in pics[1].fix.patch),
        "pictures off: turn on only what is off");
  check(R.adultSwitches({ shield: { ...shield, pictures: false }, appManaged: true })[1].fix.kind === "app", "the app's own settings stay the app's");
  const waiting = R.ringSummary(R.adultSwitches({ shield: null, loading: true }));
  check(waiting.tone === "wait" && waiting.next === null && waiting.verdict === "Checking protection…", "nothing known yet: checking");
  check(R.ringSummary(R.adultSwitches({ shield, privateWindows: null })).tone === "wait", "an unknown private-window answer is not counted as closed");
  const safari = R.adultSwitches({ shield: { on: true, scope: "safari", words: true, pictures: false }, safari: true });
  check(safari.length === 2 && !safari.some((s) => s.id === "private"), "Safari: no private-window switch");
  const ss = R.ringSummary(safari, { safari: true });
  check(ss.count === "1 of 2 closed" && ss.next.id === "pictures", "Safari counts only what applies there");
  check(R.ringSummary(R.adultSwitches({ shield: { on: true, scope: "safari", words: true, pictures: true }, safari: true }), { safari: true }).verdict === "This page is checked",
        "Safari's verdict says only what the extension does");
  const arcs = R.ringArcs(all, 12);
  check(arcs.length === 3 && arcs[0].from === 6 && arcs[0].to === 114 && arcs.every((a) => a.lit), "three arcs with a gap between");
  check(R.arcPath(10, 8, 0, 90).startsWith("M 10.00 2.00 A 8 8 0 0 1 18.00 10.00"), "an arc from the top, clockwise");
}

// ── The popup's site row and minutes ─────────────────────────────────────
{
  check(P.minutesText(40) === "0 m" && P.minutesText(1440) === "24 m" && P.minutesText(3900) === "1 h 5 m", "under a minute says 0 m");
  const limited = P.siteRow({ tab: { host: "youtube.com" }, site: { todaySeconds: 1440, distracting: true, rule: { kind: "limit", limitSeconds: 2700 } } });
  check(limited.sub === "24 m today · limit 45 m" && limited.chip === "21 m left" && limited.lit, "youtube.com · 24 m today · limit 45 m · 21 m left");
  check(P.siteRow({ tab: { host: "a.com" }, site: { todaySeconds: 3000, distracting: true, rule: { kind: "limit", limitSeconds: 2700 } } }).chip === "Limit reached", "a used limit");
  check(P.siteRow({ tab: { host: "a.com" }, site: { todaySeconds: null, distracting: false, rule: null } }).chip === "Add a rule", "a plain site offers a rule");
  check(P.siteRow({ tab: { host: "a.com" }, site: { todaySeconds: 120, distracting: true, rule: { kind: "wait" } } }).sub === "2 m today · a pause before it opens", "a pause");
  check(P.siteRow({ tab: { host: null }, site: null }) === null, "no row off the web");
}

// ── What the worker adds ─────────────────────────────────────────────────
{
  const asked = [];
  const make = (privateOk, app) => W.createUnrot({
    native: async (m) => { asked.push(m.op); return app[m.op] ?? null; },
    getState: async () => ({ inspectText: true, inspectVisual: true, enforcement: { version: 1, status: "applied", desiredRevision: 1, appliedRevision: 1,
      layers: { domains: "applied", search: "applied", text: "applied", visual: "applied" } }, desiredRevision: 1, appliedRevision: 1 }),
    tabUrl: async () => null, incognitoAllowed: async () => privateOk, siteCount: async () => 1000,
    storage: { get: async () => ({}), set: async () => {} }, now: () => 1000,
  });
  const page = { id: "unrotid", url: "chrome-extension://unrotid/unrot/popup.html" };
  const day = { ok: true, totalSeconds: 0, sites: [], hours: new Array(24).fill(0), rules: [], walked: 0, days: 3, since: 12345 };
  const forest = { ok: true, today: 9, todayKind: "oak", trees: [] };
  const a = make(false, { watch: { ok: true, hosts: [] }, day, forest });
  const r = await a.message({ type: "unrotPopup", tabId: null }, page, true);
  check(r.privateWindows === false && r.life.since === 12345, "the popup hears about private windows and the first day");
  check((await make(undefined, { watch: { ok: true, hosts: [] }, day }).message({ type: "unrotPopup", tabId: null }, page, true)).privateWindows === null,
        "a browser that cannot say is null, not false");
  const d = await a.message({ type: "unrotDay" }, page, true);
  check(d.ok && d.since === 12345 && d.forest?.todayKind === "oak", "Today carries the first day and the app's forest");
  asked.length = 0;
  const alone = make(true, { watch: { ok: true, hosts: [], app: false }, day });
  const d2 = await alone.message({ type: "unrotDay" }, page, true);
  check(d2.ok && d2.forest === null && !asked.includes("forest"), "alone, the app is never asked for a forest");
  const { reply } = B.handle({ ...B.emptyBook(), since: 777 }, { op: "day" }, 1000);
  check(reply.since === 777, "the book says when it began");
}

print(`  ${checks - failures}/${checks} tree checks passed`);
if (failures) throw new Error(`${failures} tree checks failed`);
