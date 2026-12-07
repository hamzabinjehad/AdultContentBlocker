// Unrot alone in a browser: the rule book the extension keeps itself, and how
// its answers are joined with the Mac app's.
const B = await import("../lib/own-book.js");
const D = await import("../lib/distraction.js");

let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL  ${label}`); } }

// Noon on a fixed local day, so midnight maths is the same wherever this runs.
const NOON = new Date(2026, 10, 27, 12, 0, 0).getTime();
const MIN = 60000;
function run(book, message, now = NOON) { return B.handle(book, message, now); }
function after(book, messages, now = NOON) {
  let reply = null;
  for (const message of messages) ({ book, reply } = run(book, message, now));
  return { book, reply };
}

// ── An empty book does nothing to a page ────────────────────────────────
{
  const { book, reply } = run(B.emptyBook(), { op: "decide", url: "https://www.youtube.com/watch?v=1" });
  check(reply.ok && reply.action === "allow", "no rule, no Focus: the page opens");
  check(D.plan(reply, "https://www.youtube.com/").kind === "allow", "and the shared planner agrees");
  const watch = run(book, { op: "watch" }).reply;
  check(watch.ok && watch.hosts.length === 0 && watch.usageHosts.includes("youtube.com"), "nothing is watched, well-known sites are timed");
  check(watch.all === false, "ordinary browsing is never watched");
}

// ── Adding rules ────────────────────────────────────────────────────────
{
  let { book, reply } = run(B.emptyBook(), { op: "addRule", host: "https://www.Reddit.com/r/all", kind: "limit", minutes: 30 });
  check(reply.ok && reply.rule === "own:1" && book.rules[0].host === "reddit.com" && book.rules[0].limitSeconds === 1800, "a limit is saved under the bare host");
  ({ book, reply } = run(book, { op: "addRule", host: "reddit.com", kind: "limit", minutes: 15 }));
  check(book.rules.length === 1 && book.rules[0].limitSeconds === 900 && reply.rule === "own:1", "a second limit replaces the first");
  check(run(book, { op: "addRule", host: "reddit.com", kind: "limit", minutes: 2 }).reply.reason === "bad-minutes", "a limit under five minutes is refused");
  check(run(book, { op: "addRule", host: "not a host", kind: "wait" }).reply.reason === "bad-host", "a bad host is refused");
  check(run(book, { op: "addRule", host: "reddit.com", kind: "feeds" }).reply.reason === "no-feed", "feeds stay the app's rule");
  check(run(book, { op: "addRule", host: "reddit.com", kind: "delete-everything" }).reply.reason === "bad-kind", "an unknown kind is refused");
  check(B.isOwnRule("own:1") && !B.isOwnRule("R1"), "own rules are told apart by their id");
}

// ── A limit ─────────────────────────────────────────────────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "reddit.com", kind: "limit", minutes: 30 });
  ({ book } = run(book, { op: "usage", host: "old.reddit.com", seconds: 600 }));
  let reply = run(book, { op: "decide", url: "https://old.reddit.com/" }).reply;
  check(reply.action === "allow", "under the limit the page opens");
  let site = run(book, { op: "site", host: "reddit.com" }).reply;
  check(site.todaySeconds === 600 && site.rule.kind === "limit" && site.rule.limitSeconds === 1800 && site.local === true, "the popup sees the time and the limit");
  ({ book } = run(book, { op: "usage", host: "reddit.com", seconds: 1200 }));
  reply = run(book, { op: "decide", url: "https://www.reddit.com/r/all" }).reply;
  check(reply.action === "block" && reply.reason === "limitReached" && reply.usedSeconds === 1800 && reply.limitSeconds === 1800, "at the limit the page closes");
  check(reply.until === new Date(2026, 10, 28).getTime(), "until tomorrow");
  check(reply.snoozeDelay === 30, "the first five more minutes wait thirty seconds");
  const moment = D.plan(reply, "https://www.reddit.com/r/all");
  check(moment.kind === "moment" && moment.info.reason === "limitReached" && moment.info.hosts[0].host === "reddit.com", "the closed page gets its numbers");
  ({ book, reply } = run(book, { op: "snoozed", rule: "own:1" }));
  check(reply.ok && run(book, { op: "decide", url: "https://reddit.com/" }).reply.action === "allow", "five more minutes open it again");
  ({ book } = run(book, { op: "usage", host: "reddit.com", seconds: 300 }));
  reply = run(book, { op: "decide", url: "https://reddit.com/" }).reply;
  check(reply.action === "block" && reply.snoozeDelay === 60, "and the next wait is twice as long");
  check(run(book, { op: "decide", url: "https://example.org/" }).reply.action === "allow", "another site is untouched");
}

// ── A pause before it opens ─────────────────────────────────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "youtube.com", kind: "wait" });
  let reply = run(book, { op: "decide", url: "https://m.youtube.com/" }).reply;
  check(reply.action === "wait" && reply.seconds === 10 && reply.openMinutes === 5 && reply.rule === "own:1", "the first pause is ten seconds");
  check(D.plan(reply, "https://m.youtube.com/").info.mode === "wait", "the pause page is shown");
  ({ book, reply } = run(book, { op: "opened", rule: "own:1" }));
  check(reply.ok && run(book, { op: "decide", url: "https://youtube.com/" }, NOON + MIN).reply.action === "allow", "after opening it stays open for five minutes");
  reply = run(book, { op: "decide", url: "https://youtube.com/" }, NOON + 6 * MIN).reply;
  check(reply.action === "wait" && reply.seconds === 15, "then the pause is back, a little longer");
  check(run(book, { op: "opened", rule: "R-app" }).reply.ok === false, "the app's rule is not this book's to open");
  ({ book, reply } = after(book, [{ op: "answer", rule: "own:1", answer: "bored" }, { op: "answer", rule: "own:1", answer: "bored" },
                                 { op: "answer", rule: "own:1", answer: "nonsense" }, { op: "walkedAway", rule: "own:1" }]));
  check(book.today.answers.bored === 2 && book.today.walked === 1, "answers and walk-aways are counted, nonsense is not");
}

// ── Closed until tomorrow ───────────────────────────────────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "x.com", kind: "closed" });
  const reply = run(book, { op: "decide", url: "https://x.com/home" }).reply;
  check(reply.action === "block" && reply.reason === "blocked" && reply.snoozeDelay === undefined, "closed has no five more minutes");
  const tomorrow = new Date(2026, 10, 28, 0, 1).getTime();
  const next = run(book, { op: "decide", url: "https://x.com/home" }, tomorrow);
  check(next.reply.action === "allow" && next.book.rules.length === 0, "it opens again after midnight and the rule is gone");
}

// ── Focus ───────────────────────────────────────────────────────────────
{
  let { book, reply } = run(B.emptyBook(), { op: "open", what: "focus", minutes: 25 });
  check(reply.ok && reply.local && reply.until === NOON + 25 * MIN, "Focus starts in this browser");
  check(run(book, { op: "open", what: "focus", minutes: 3 }).reply.reason === "bad-minutes", "Focus needs five minutes or more");
  check(run(book, { op: "open", what: "breathe" }).reply.reason === "local", "Breathe is this extension's own page when there is no app");
  reply = run(book, { op: "decide", url: "https://www.youtube.com/" }).reply;
  check(reply.action === "block" && reply.reason === "focus" && reply.until === NOON + 25 * MIN, "a site that pulls is closed during Focus");
  check(run(book, { op: "decide", url: "https://docs.example.com/" }).reply.action === "allow", "work is not");
  check(run(book, { op: "watch" }).reply.hosts.includes("youtube.com") && run(book, { op: "watch" }).reply.focusUntil === NOON + 25 * MIN, "Focus puts the pulling sites on the watch list");
  check(run(book, { op: "site", host: "example.com" }).reply.focus.until === NOON + 25 * MIN, "the popup sees the Focus from any site");
  const done = run(book, { op: "decide", url: "https://www.youtube.com/" }, NOON + 26 * MIN);
  check(done.reply.action === "allow" && done.book.focus === null && done.book.today.focusCount === 1 && done.book.today.focusSeconds === 1500, "it ends by itself and is counted");
  const early = run(book, { op: "endFocus" }, NOON + 10 * MIN);
  check(early.book.focus === null && early.book.today.focusSeconds === 600, "ended early, the minutes that ran are counted");
}

// ── Time, the day and midnight ──────────────────────────────────────────
{
  let { book, reply } = run(B.emptyBook(), { op: "usage", host: "news.example.com", seconds: 500 });
  check(reply.counted === false && Object.keys(book.today.seconds).length === 0, "a site with no rule that is not well known is never timed");
  ({ book } = after(book, [{ op: "usage", host: "www.youtube.com", seconds: 300 }, { op: "usage", host: "m.youtube.com", seconds: 60 },
                           { op: "usage", host: "reddit.com", seconds: 120 }, { op: "walkedAway" }]));
  let day = run(book, { op: "day" }).reply;
  check(day.totalSeconds === 480 && day.sites[0].host === "youtube.com" && day.sites[0].seconds === 360, "time is filed under the site, largest first");
  check(day.hours[12] === 480 && day.peakHour === 12 && day.walked === 1, "the hour and the walk-away are kept");
  check(day.weekAgoSeconds === null, "no comparison is made up without history");
  check(run(book, { op: "usage", host: "youtube.com", seconds: 99999 }).book.today.seconds["youtube.com"] === 360 + 1800, "one report is capped at half an hour");
  const tomorrow = new Date(2026, 10, 28, 9, 0).getTime();
  const turned = run(book, { op: "day" }, tomorrow);
  check(turned.reply.totalSeconds === 0 && turned.book.history.length === 1 && turned.book.history[0].total === 480, "midnight turns the page and keeps yesterday");
  const week = run(turned.book, { op: "day" }, NOON + 7 * 86400000);
  check(week.reply.weekAgoSeconds === 480, "the same weekday a week ago is compared when this browser has it");
}

// ── A book from storage is repaired, not trusted ────────────────────────
{
  const book = B.cleanBook({ rules: [{ id: "own:1", host: "reddit.com", kind: "limit", limitSeconds: 900 }, { id: "R1", host: "a.com", kind: "wait" },
    { id: "own:2", host: "<script>", kind: "wait" }, { id: "own:3", host: "b.com", kind: "limit" }], today: { seconds: { "reddit.com": -5, "x.com": 10 }, hours: [1] },
    focus: { until: "soon" }, history: "no" });
  check(book.rules.length === 1 && book.rules[0].id === "own:1", "only well-formed own rules survive");
  check(book.today.seconds["x.com"] === 10 && !("reddit.com" in book.today.seconds) && book.today.hours.length === 24, "bad numbers are dropped");
  check(book.focus === null && book.history.length === 0, "a broken Focus and history are dropped");
  check(B.cleanBook(null).rules.length === 0 && B.cleanBook("x").day === null, "nothing at all gives an empty book");
}

// ── With the app: its rule wins, the browser's own still holds elsewhere ─
{
  const own = run(B.emptyBook(), { op: "watch" }).reply;
  check(B.merge("watch", null, own).app === false, "a silent app means this browser is alone");
  const both = B.merge("watch", { ok: true, all: false, hosts: ["chess.com"], usageHosts: ["chess.com"] }, { ...own, hosts: ["reddit.com"] });
  check(both.app === true && both.hosts.includes("chess.com") && both.hosts.includes("reddit.com"), "both lists are watched");
  check(both.appUsageHosts.length === 1 && both.appUsageHosts[0] === "chess.com", "and what the app itself listed is remembered apart");
  const ownBlock = { ok: true, action: "block", reason: "blocked", rule: "own:1", local: true };
  check(B.merge("decide", { ok: true, action: "allow" }, ownBlock) === ownBlock, "the app allows, the browser's own rule closes");
  const appWait = { ok: true, action: "wait", rule: "R1", seconds: 15 };
  check(B.merge("decide", appWait, ownBlock) === appWait, "where the app has a rule, the app's rule is the one shown");
  check(B.merge("decide", null, { ok: true, action: "allow" }).action === "allow", "nobody has a rule: the page opens");
  const appSite = { ok: true, host: "chess.com", todaySeconds: 50, rule: null };
  const ownSite = { ok: true, host: "chess.com", todaySeconds: 20, rule: { id: "own:1", kind: "limit", limitSeconds: 600 }, local: true };
  check(B.merge("site", appSite, ownSite).rule.id === "own:1" && B.merge("site", appSite, ownSite).todaySeconds === 50, "the browser's rule with the larger of the two times");
  check(B.merge("site", { ...appSite, rule: { id: "R1" } }, ownSite).rule.id === "R1", "the app's rule first");
  check(B.merge("site", null, ownSite) === ownSite, "alone, the browser's answer");
}

// ── The plant's age: whole days since this browser began its book ───────
{
  const first = run(B.emptyBook(), { op: "day" });
  check(first.book.since === NOON && first.reply.days === 0, "the first question starts the count at day 0");
  check(run(first.book, { op: "day" }, NOON + 23 * 3600000).reply.days === 0, "not a day until a whole day has passed");
  check(run(first.book, { op: "day" }, NOON + 8 * 86400000).reply.days === 8, "eight days later it is eight");
  check(run(first.book, { op: "day" }, NOON - 86400000).reply.days === 0, "a clock set back never gives a negative age");
  check(B.cleanBook({ since: "yesterday" }).since === null && B.cleanBook({ since: 5 }).since === 5, "a broken start is dropped");
}

check(B.waitSeconds(0) === 10 && B.waitSeconds(10) === 30, "the pause grows to thirty seconds at most");
check(B.snoozeDelay(0) === 30 && B.snoozeDelay(20) === 600, "the wait for more time is capped at ten minutes");

// ── The phone app's start day ───────────────────────────────────────────
{
  const started = run(B.emptyBook(), { op: "day" }).book;
  const earlier = NOON - 9 * 86400000;
  const { book, reply } = run(started, { op: "since", at: earlier });
  check(reply.ok && book.since === earlier, "an earlier start day from the app is taken");
  check(run(book, { op: "since", at: NOON - 86400000 }).book === book, "a later one changes nothing");
  check(!run(book, { op: "since", at: NOON + 86400000 }).reply.ok, "a day in the future is refused");
  check(!run(book, { op: "since", at: "x" }).reply.ok, "so is a word");
}

// ── The phone app's Focus, mirrored ─────────────────────────────────────
{
  let book = run(B.emptyBook(), { op: "day" }).book;
  ({ book } = run(book, { op: "appFocus", until: NOON + 30 * MIN }));
  check(book.focus?.app === true && book.focus.until === NOON + 30 * MIN, "the app's Focus runs here with its own end");
  check(run(book, { op: "decide", url: "https://www.youtube.com/" }).reply.reason === "focus", "a site that pulls closes");
  check(run(book, { op: "decide", url: "https://docs.example.org/" }).reply.action === "allow", "other sites stay open");
  check(run(book, { op: "appFocus", until: NOON + 30 * MIN }).book === book, "the same answer again changes nothing");
  ({ book } = run(book, { op: "appFocus", until: NOON + 45 * MIN }));
  check(book.focus.until === NOON + 45 * MIN && book.focus.startedAt === NOON, "lengthened in the app, lengthened here");
  ({ book } = run(book, { op: "appFocus", until: 0 }, NOON + 10 * MIN));
  check(book.focus === null && book.today.focusCount === 1, "ended in the app, ended here and counted");
  let own = run(B.emptyBook(), { op: "open", what: "focus", minutes: 60 }).book;
  check(run(own, { op: "appFocus", until: 0 }).book === own, "a Focus started in Safari is not ended by the app");
  check(run(own, { op: "appFocus", until: NOON + 30 * MIN }).book === own, "nor shortened");
  check(B.cleanBook(JSON.parse(JSON.stringify(book.focus ? book : run(B.emptyBook(), { op: "appFocus", until: NOON + MIN }).book))).focus.app === true, "the mark survives being stored");
}

// ── v5: how a pause asks ─────────────────────────────────────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "youtube.com", kind: "wait" });
  const id = book.rules[0].id;
  let r = run(book, { op: "decide", url: "https://www.youtube.com/" }).reply;
  check(r.action === "wait" && r.style === "breath", "a new pause breathes");
  check(D.plan(r, "https://www.youtube.com/").info.style === "breath", "and the planner says so");
  ({ book } = run(book, { op: "pauseStyle", rule: id, style: "type" }));
  r = run(book, { op: "decide", url: "https://www.youtube.com/" }).reply;
  check(r.style === "type" && D.plan(r, "https://www.youtube.com/").info.style === "type", "a pause can ask for a typed line");
  check(B.cleanBook(JSON.parse(JSON.stringify(book))).rules[0].style === "type", "the style survives being stored");
  check(run(book, { op: "pauseStyle", rule: id, style: "dance" }).reply.reason === "bad-style", "an unknown style is refused");
  check(run(book, { op: "addRule", host: "x.com", kind: "wait", style: "wait" }).book.rules[1].style === "wait", "a pause can be added with its style");
  ({ book } = run(book, { op: "pauseStyle", rule: id, style: "breath" }));
  check(!("style" in book.rules[0]), "back to the breath, nothing stored");
  check(D.plan({ ok: true, action: "wait", rule: "r", seconds: 10, style: "<b>" }, "https://a.com/").info.style === "breath", "the planner keeps only known styles");
}

// ── v5: pages that stay open inside a closed site ───────────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "x.com", kind: "closed" });
  const id = book.rules[0].id;
  const at = (url) => run(book, { op: "decide", url }).reply.action;
  check(at("https://x.com/home") === "block", "a closed site is closed");
  ({ book } = run(book, { op: "allowPath", rule: id, path: "/messages", on: true }));
  check(at("https://x.com/messages") === "allow", "its messages stay open");
  check(at("https://x.com/messages/123-456") === "allow", "and every conversation under them");
  check(at("https://x.com/Messages/") === "allow", "whatever the case or the slash");
  check(at("https://x.com/messagesfeed") === "block", "a path that only starts the same stays closed");
  check(at("https://x.com/home") === "block", "the feed stays closed");
  check(at("https://x.com/?next=/messages") === "block", "a query never opens a page");
  check(at("https://x.com:443/messages") === "allow", "a port is no trick");
  check(B.cleanBook(JSON.parse(JSON.stringify(book))).rules[0].allow.join() === "/messages", "open pages survive being stored");
  check(run(book, { op: "allowPath", rule: id, path: "../etc", on: true }).reply.reason === "bad-path", "a bad path is refused");
  check(run(book, { op: "allowPath", rule: id, path: "/", on: true }).reply.reason === "bad-path", "the whole site cannot be opened this way");
  const again = run(book, { op: "addRule", host: "x.com", kind: "closed" }).book;
  check(again.rules[0].allow?.join() === "/messages", "closing it again keeps the open pages");
  ({ book } = run(book, { op: "allowPath", rule: id, path: "/messages", on: false }));
  check(at("https://x.com/messages") === "block" && !("allow" in book.rules[0]), "closing a page again closes it");
  let full = book;
  for (let i = 0; i < B.MAX_ALLOWED; i++) full = run(full, { op: "allowPath", rule: id, path: `/p${i}`, on: true }).book;
  check(run(full, { op: "allowPath", rule: id, path: "/one-more", on: true }).reply.reason === "too-many", "at most a few pages stay open");
  check(run(book, { op: "allowPath", rule: "own:99", path: "/messages", on: true }).reply.reason === "no-rule", "only a closed rule has open pages");
  const focus = run(full, { op: "open", what: "focus", minutes: 30 }).book;
  check(run(focus, { op: "decide", url: "https://x.com/p0" }).reply.action === "block", "Focus still closes the open pages");
}

// ── v5: what you came for, and two weeks side by side ───────────────────
{
  let { book } = run(B.emptyBook(), { op: "addRule", host: "youtube.com", kind: "wait" });
  const id = book.rules[0].id;
  ({ book } = run(book, { op: "answer", rule: id, answer: "need", host: "www.youtube.com" }));
  ({ book } = run(book, { op: "answer", rule: id, answer: "habit", host: "not a host" }, NOON + MIN));
  const day = run(book, { op: "day" }).reply;
  check(day.came.length === 2 && day.came[0].host === "youtube.com" && day.came[0].answer === "need", "today's journal keeps when, where and what for");
  check(!("host" in day.came[1]), "a bad host is left out, the answer kept");
  check(B.cleanBook(JSON.parse(JSON.stringify(book))).today.came.length === 2, "the journal survives being stored");
  const tomorrow = run(book, { op: "day" }, NOON + 24 * 60 * MIN).reply;
  check(tomorrow.came.length === 0, "a new day starts a new journal");
  check(D.momentReports({ mode: "wait", rule: id, host: "youtube.com" }, "answer", "need")[0].host === "youtube.com", "the pause page says which site");

  let b = B.emptyBook();
  for (let back = 13; back >= 0; back--) {
    const t = NOON - back * 24 * 60 * MIN;
    b = run(b, { op: "usage", host: "youtube.com", seconds: back >= 7 ? 1200 : 600 }, t).book;
  }
  const w = run(b, { op: "day" }).reply.weeks;
  check(w.now.length === 7 && w.before.length === 7, "seven days, and seven before them");
  check(w.now[6].day === B.dayKey(NOON) && w.now[6].seconds === 600, "today is last");
  check(w.before.every((d) => d.seconds === 1200) && w.now.every((d) => d.seconds === 600), "each day's own time");
  const gap = run(B.emptyBook(), { op: "day" }).reply.weeks;
  check(gap.before.every((d) => d.seconds === null), "days never counted are null, not zero");
}

print(`  ${checks - failures}/${checks} checks passed`);
if (failures) quit(1);
