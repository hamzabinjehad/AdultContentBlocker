/**
 * A tree a day, in the browser: the same rule as the apps (Android
 * `app.hisn.core.TreeRuns`, iPhone `enum TreeRuns` in ios/Unrot/UnrotCore.swift).
 *
 * Every day a new seed goes under the glass and grows with the clock: a seed,
 * a sprout at 9, a sapling at 11, a young tree at 1 pm, a full tree at 6 pm.
 * When the day ends (midnight, or up to 4 in the morning) a clean day's tree is
 * planted in the forest for good. Only a slip the person reports in the app
 * dries a tree; a closed page never does.
 *
 * Pure: no `chrome`, no DOM. The pages put these answers on screen
 * (unrot/tree-view.js), and test/unrot-tree.test.js holds them to the apps.
 */

/** The hour each stage starts: seed, sprout, sapling, young tree, full tree. */
export const STAGE_HOUR = Object.freeze([0, 9, 11, 13, 18]);
export const LAST_STAGE = STAGE_HOUR.length - 1;
/** The latest a person's day may end: 4 in the morning. */
export const MAX_DAY_END_HOUR = 4;
/** Clean days in a row that grow a great tree. */
export const GREAT_RUN = 30;
/** The kinds the rule gives in turn when the person chose none; a willow follows a dry day. */
const KINDS = Object.freeze(["oak", "pine", "olive"]);
/** Every seed kind, in seed-box order, and the time given back that opens each (minutes). */
export const SEED_KINDS = Object.freeze(["oak", "pine", "olive", "cherry", "maple", "lemon"]);
const SEED_MINUTES = Object.freeze([0, 0, 0, 180, 360, 720]);
export const WILLOW = "willow";
/** A clock set years back must not make the loop endless. */
const MAX_DAYS = 20000;
/** Every kind a tree can be, with a painting each. */
export const ALL_KINDS = Object.freeze([...SEED_KINDS, WILLOW]);

const int = (n, fallback = 0) => (Number.isFinite(Number(n)) ? Math.trunc(Number(n)) : fallback);
const clampEnd = (hour) => Math.max(0, Math.min(MAX_DAY_END_HOUR, int(hour)));
const floorMod = (a, n) => ((a % n) + n) % n;

/** The person's day for a calendar day and the minute of that day: before their day ends, it is still yesterday. */
export function dayOf(calendarDay, minuteOfDay, dayEndHour = 0) {
  return int(minuteOfDay) < clampEnd(dayEndHour) * 60 ? int(calendarDay) - 1 : int(calendarDay);
}

/** Today's stage by the clock: 0 seed … 4 full tree. After midnight, before the day ends, it is full. */
export function stageAt(minuteOfDay, dayEndHour = 0) {
  const minute = int(minuteOfDay);
  if (minute < clampEnd(dayEndHour) * 60) return LAST_STAGE;
  let stage = 0;
  for (let i = 0; i < STAGE_HOUR.length; i++) if (minute >= STAGE_HOUR[i] * 60) stage = i;
  return stage;
}

/** The hour a stage starts. */
export function stageHour(stage) {
  return STAGE_HOUR[Math.max(0, Math.min(LAST_STAGE, int(stage)))];
}

/** How far today is from seed (0) to full tree (1). */
export function dayPart(minuteOfDay, dayEndHour = 0) {
  const minute = int(minuteOfDay);
  if (minute < clampEnd(dayEndHour) * 60) return 1;
  return Math.max(0, Math.min(1, minute / (STAGE_HOUR[LAST_STAGE] * 60)));
}

/** Minutes until the person's day ends. */
export function minutesToDayEnd(minuteOfDay, dayEndHour = 0) {
  const minute = Math.max(0, Math.min(24 * 60 - 1, int(minuteOfDay)));
  const end = clampEnd(dayEndHour) * 60;
  return minute < end ? end - minute : 24 * 60 + end - minute;
}

/**
 * Where now sits on the day line, as the phones draw it: seed to full tree on
 * the first three quarters, then on to the day's end.
 */
export function dayLinePart(minuteOfDay, dayEndHour = 0) {
  const part = dayPart(minuteOfDay, dayEndHour);
  if (part < 1) return 0.75 * part;
  const fullAt = STAGE_HOUR[LAST_STAGE] * 60;
  const span = 24 * 60 + clampEnd(dayEndHour) * 60 - fullAt;
  const toEnd = minutesToDayEnd(minuteOfDay, dayEndHour);
  return Math.min(1, 0.75 + 0.25 * Math.max(0, (span - toEnd) / span));
}

/** "9 am", "1 pm", "6 pm". */
export function hourText(hour) {
  const h = floorMod(int(hour), 24);
  return `${h % 12 || 12} ${h < 12 ? "am" : "pm"}`;
}

/** "midnight", or "1 am" to "4 am". */
export function dayEndText(dayEndHour = 0) {
  const end = clampEnd(dayEndHour);
  return end === 0 ? "midnight" : hourText(end);
}

/** The dots on the day line: 9 am, 1 pm, 6 pm and the day's end, as on the phones. */
export function dayLineMarks(dayEndHour = 0) {
  const fullAt = STAGE_HOUR[LAST_STAGE];
  return [
    { at: 0.75 * STAGE_HOUR[1] / fullAt, text: hourText(STAGE_HOUR[1]) },
    { at: 0.75 * STAGE_HOUR[3] / fullAt, text: hourText(STAGE_HOUR[3]) },
    { at: 0.75, text: hourText(fullAt) },
    { at: 1, text: dayEndText(dayEndHour) },
  ];
}

/** Minutes of time given back that open this seed; 0 for a free one, -1 for an unknown kind. */
export function seedMinutes(kind) {
  const i = SEED_KINDS.indexOf(kind);
  return i < 0 ? -1 : SEED_MINUTES[i];
}

/** The kind the rule gives by itself: the free kinds, in turn. */
export function kindFor(plantedBefore) {
  return KINDS[floorMod(int(plantedBefore), KINDS.length)];
}

/**
 * Reads the forest, exactly as the apps do. `brokenDays` are the days adult
 * content got through, `sealedDays` the days a crack was sealed; `chosen` maps
 * a day to the kind chosen for it, and a day without one takes `todayChoice`
 * if it is today, else the rule's kind in turn. A willow follows a dry day.
 */
export function read(startDay, today, brokenDays = [], sealedDays = [], chosen = {}, todayChoice = null) {
  const end = int(today);
  let start = Math.min(int(startDay, end), end);
  if (end - start > MAX_DAYS) start = end - MAX_DAYS;
  const broken = new Set(brokenDays ?? []), sealed = new Set(sealedDays ?? []);
  const trees = [];
  let run = 0, plantedBefore = 0, prevDry = false, todayKind = KINDS[0], todayDry = false;
  for (let day = start; day <= end; day++) {
    const dry = broken.has(day);
    let pick = chosen?.[day] ?? null;
    if (pick == null && day === end) pick = todayChoice;
    const kind = prevDry ? WILLOW : (pick != null && seedMinutes(pick) >= 0 ? pick : kindFor(plantedBefore));
    if (day === end) { todayKind = kind; todayDry = dry; break; }
    run = dry ? 0 : run + 1;
    trees.push({ day, dry, kind, sealed: sealed.has(day), great: !dry && run % GREAT_RUN === 0 });
    if (!dry) plantedBefore++;
    prevDry = dry;
  }
  return forestOf(trees, end, todayKind, todayDry, sealed.has(end), run);
}

function forestOf(trees, today, todayKind, todayDry, todaySealed, inARow) {
  return {
    trees, today, todayKind, todayDry, todaySealed, inARow,
    planted: trees.filter((t) => !t.dry).length,
    dryTrees: trees.filter((t) => t.dry).length,
  };
}

/** The painting for a tree at a stage: soil for a seed, the sapling until it is full, then its kind. */
export function treeArt(kind, stage, dry = false) {
  if (dry) return "tree_dry";
  if (stage <= 0) return "tree_soil";
  if (stage < LAST_STAGE) return "tree_sapling";
  return `tree_${ALL_KINDS.includes(kind) ? kind : "oak"}`;
}

/**
 * How wide the tree stands in its jar, as a share of the jar. The approved
 * extension design draws the young tree at 58% of the jar; the apps' own steps
 * grow it from there to the stage before. A soil mound and a full crown fill
 * their paintings edge to edge, so they stand narrower to stay inside the dome.
 */
const SCALE = Object.freeze([0.42, 0.5, 0.54, 0.58, 0.46]);
export function treeScale(stage, dry = false) {
  return dry ? 0.46 : SCALE[Math.max(0, Math.min(LAST_STAGE, int(stage)))];
}

const cap = (word) => word.charAt(0).toUpperCase() + word.slice(1);
const known = (kind) => (ALL_KINDS.includes(kind) ? kind : "oak");

/** "Oak", "Willow". */
export const kindName = (kind) => cap(known(kind));

/** "Oak seed", "Oak sprout", "Oak sapling", "Young oak", "Oak tree". */
export function treeName(kind, stage) {
  const k = known(kind);
  switch (Math.max(0, Math.min(LAST_STAGE, int(stage)))) {
    case 0: return `${cap(k)} seed`;
    case 1: return `${cap(k)} sprout`;
    case 2: return `${cap(k)} sapling`;
    case 3: return `Young ${k}`;
    default: return `${cap(k)} tree`;
  }
}

/** The title over the jar: "Today's seed", "Growing", "Full tree", "Dry today". */
export function treeTitle(stage, dry = false) {
  if (dry) return "Dry today";
  if (stage <= 0) return "Today's seed";
  if (stage >= LAST_STAGE) return "Full tree";
  return "Growing";
}

/** The line under it: "Young oak · full tree at 6 pm", "Sprouts at 9 am · planted at midnight". */
export function treeLine(kind, stage, dry = false, dayEndHour = 0) {
  const end = dayEndText(dayEndHour);
  if (dry) return `A new seed at ${end}`;
  if (stage <= 0) return `Sprouts at ${hourText(STAGE_HOUR[1])} · planted at ${end}`;
  if (stage < LAST_STAGE) return `${treeName(kind, stage)} · full tree at ${hourText(STAGE_HOUR[LAST_STAGE])}`;
  return `${treeName(kind, stage)} · planted at ${end}`;
}

/** Under the jar on a closed page: "Today's oak · full at 6 pm". */
export function jarCaption(kind, stage, dayEndHour = 0) {
  const k = known(kind);
  if (stage <= 0) return `Today's ${k} seed · sprouts at ${hourText(STAGE_HOUR[1])}`;
  if (stage < LAST_STAGE) return `Today's ${k} · full at ${hourText(STAGE_HOUR[LAST_STAGE])}`;
  return `Today's ${k} tree · planted at ${dayEndText(dayEndHour)}`;
}

/** A calendar day as a whole number, in the person's own time zone. */
export function calendarDay(ms) {
  const d = new Date(ms);
  return Math.round(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86400000);
}

/** The minute of the day, local time. */
export function minuteOf(ms) {
  const d = new Date(ms);
  return d.getHours() * 60 + d.getMinutes();
}

/** "M", "T", "W" … for a day number. */
export function weekdayLetter(day) {
  return "SMTWTFS"[floorMod(int(day) + 4, 7)];       // day 0 (1 Jan 1970) was a Thursday
}

/**
 * The forest this browser itself can vouch for: every day since it began
 * keeping its own book, each a clean tree (a slip is only ever reported in the
 * app), kinds in turn. `since` is that first moment (ms); none means today is
 * the first day.
 */
export function browserForest(since, now, dayEndHour = 0) {
  const today = dayOf(calendarDay(now), minuteOf(now), dayEndHour);
  const start = Number.isFinite(since) && since > 0 && since <= now
    ? dayOf(calendarDay(since), minuteOf(since), dayEndHour) : today;
  return { ...read(start, today), source: "browser", start, dayEndHour: clampEnd(dayEndHour) };
}

/**
 * The forest the Mac app sent, checked; null when it sent none or something
 * malformed. Shape: { ok, today, dayEndHour?, todayKind, todayDry?, inARow?,
 * trees: [{ day, kind, dry? }] } with days in the same numbering as calendarDay.
 */
export function appForest(reply) {
  if (!reply || reply.ok !== true || !Number.isInteger(reply.today) || !Array.isArray(reply.trees)) return null;
  if (!ALL_KINDS.includes(reply.todayKind)) return null;
  const trees = [];
  for (const tree of reply.trees.slice(-400)) {
    if (!tree || !Number.isInteger(tree.day) || tree.day >= reply.today || !ALL_KINDS.includes(tree.kind)) return null;
    trees.push({ day: tree.day, kind: tree.kind, dry: tree.dry === true, sealed: tree.sealed === true, great: tree.great === true });
  }
  trees.sort((a, b) => a.day - b.day);
  const inARow = Number.isInteger(reply.inARow) && reply.inARow >= 0 ? reply.inARow : 0;
  return { ...forestOf(trees, reply.today, reply.todayKind, reply.todayDry === true, false, inARow),
           source: "app", start: trees[0]?.day ?? reply.today, dayEndHour: clampEnd(reply.dayEndHour) };
}

/** The forest to show: the app's when it sent one, otherwise this browser's own days. */
export function forestFor(dayReply, now) {
  return appForest(dayReply?.forest) ?? browserForest(dayReply?.since ?? dayReply?.life?.since, now, 0);
}

/**
 * The week strip: up to six finished days and today, only days that really
 * happened (never a tree before the forest began).
 */
export function weekStrip(forest, count = 7) {
  const from = forest.today - (count - 1);
  const days = forest.trees.filter((t) => t.day >= from && t.day < forest.today)
    .map((t) => ({ day: t.day, kind: t.kind, dry: t.dry, today: false, letter: weekdayLetter(t.day) }));
  days.push({ day: forest.today, kind: forest.todayKind, dry: forest.todayDry, today: true, letter: "today" });
  return days;
}

/** Today's tree right now: kind, stage, and the words for it. */
export function todayTree(forest, now) {
  const end = forest.dayEndHour ?? 0;
  const minute = minuteOf(now);
  const stage = forest.todayDry ? 0 : stageAt(minute, end);
  return {
    kind: forest.todayKind, dry: forest.todayDry, stage, dayEndHour: end,
    art: treeArt(forest.todayKind, stage, forest.todayDry), scale: treeScale(stage, forest.todayDry),
    title: treeTitle(stage, forest.todayDry), line: treeLine(forest.todayKind, stage, forest.todayDry, end),
    part: forest.todayDry ? 0 : dayLinePart(minute, end),
  };
}

/**
 * The pages' `?at=HH:MM` override, for looking at the morning, afternoon and
 * evening trees from a test: the time today it names, or null.
 */
export function clockOverride(search, now) {
  const match = /[?&]at=(\d{1,2}):?(\d{2})(?:&|$)/.exec(String(search ?? ""));
  if (!match) return null;
  const h = Number(match[1]), m = Number(match[2]);
  if (h > 23 || m > 59) return null;
  const d = new Date(now);
  return new Date(d.getFullYear(), d.getMonth(), d.getDate(), h, m).getTime();
}
