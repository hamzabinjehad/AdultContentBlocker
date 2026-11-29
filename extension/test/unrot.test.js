// Unrot's popup and worker messages: what is accepted, what is asked of the
// app, what comes back, and which layout the popup picks.
globalThis.chrome = {
  storage: { local: { get: async () => ({}), set: async () => {} }, session: { get: async () => ({}), set: async () => {} } },
  runtime: { id: "unrotid", getURL: (p) => `chrome-extension://unrotid/${p}` },
  i18n: { getUILanguage: () => "en" },
};
const W = await import("../worker/unrot.js");
const P = await import("../unrot/popup-state.js");

let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL  ${label}`); } }

// ── A worker with the browser and the app handed in ──────────────────────
const APPLIED = { version: 1, status: "applied", desiredRevision: 1, appliedRevision: 1,
  layers: { domains: "applied", search: "applied", text: "applied", visual: "applied" } };
function makeWorker({ app = {}, state = {}, url = "https://www.youtube.com/watch?v=1", privateOk = true, clock = 1000 } = {}) {
  const asked = [];
  const store = {};
  const t = { now: clock };
  const worker = W.createUnrot({
    native: async (message) => {
      asked.push(message);
      const answer = app[message.op];
      return typeof answer === "function" ? answer(message) : answer ?? null;
    },
    getState: async () => ({ inspectText: true, inspectVisual: true, personBlur: "off", desiredRevision: 1, appliedRevision: 1,
                             enforcement: APPLIED, ...state }),
    tabUrl: async (id) => (id === 7 ? url : null),
    incognitoAllowed: async () => privateOk,
    siteCount: async () => 458078,
    storage: { get: async (key) => ({ [key]: store[key] }), set: async (value) => Object.assign(store, value) },
    now: () => t.now,
  });
  return { worker, asked, store, t };
}
const page = { id: "unrotid", url: "chrome-extension://unrotid/unrot/popup.html" };
const WATCH = { ok: true, all: false, hosts: ["youtube.com"], usageHosts: ["youtube.com", "chess.com"] };
const SITE_LIMIT = { ok: true, host: "youtube.com", todaySeconds: 1440, distracting: true,
                     rule: { id: "R1", name: "Feeds", kind: "limit", limitSeconds: 3600 }, walkedAway: 4, focus: null };

// Untrusted senders
{
  const { worker, asked } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT, addRule: { ok: true } } });
  const tabSender = { id: "unrotid", url: "https://youtube.com/watch", tab: { id: 3, url: "https://youtube.com/watch" } };
  for (const type of ["unrotPopup", "unrotQuickRule", "unrotCalmSet", "unrotPlaces", "unrotPlacesSet", "unrotPrefs", "unrotPrefsSet"]) {
    const r = await worker.message({ type, tabId: 7, host: "youtube.com", kind: "limit", part: "feed", on: true }, tabSender, false);
    check(r.ok === false && r.reason === "forbidden-sender", `a page's script may not send ${type}`);
  }
  check(!asked.some((m) => m.op === "addRule"), "a refused quick rule never reaches the app");
  const own = await worker.message({ type: "unrotPage", url: "https://youtube.com/watch" }, tabSender, false);
  check(own.ok === true, "a page's script may ask about its own host");
  const other = await worker.message({ type: "unrotPage", url: "https://chess.com/" }, tabSender, false);
  check(other.ok === false && other.reason === "not-own-host", "a page's script may not ask about another host");
  check((await worker.message({ type: "nonsense" }, page, true)).reason === "unknown-message", "an unknown message is refused");
  check((await worker.message(null, page, true)).ok === false, "no message is refused without throwing");
}

// unrotPopup with the app answering
{
  const { worker, asked } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT } });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.ok && r.app.connected === true && r.needs.length === 0, "a connected app with private windows covered needs nothing");
  check(r.shield.on === true && r.shield.sites === 458078 && r.shield.words && r.shield.pictures, "the Shield reads the adult layers");
  check(r.tab.host === "youtube.com" && r.tab.hidden === null, "the tab's host, and no count from the worker");
  check(r.site.todaySeconds === 1440 && r.site.rule.limitSeconds === 3600 && r.site.walkedAway === 4, "the site comes from the app");
  check(asked.some((m) => m.op === "site" && m.host === "youtube.com" && Object.keys(m).length === 2), "only the host is sent");
  check(r.calm.feed === false && Object.keys(r.calm).length === 6, "calm starts off for every part");
  check(r.people.personBlur === "off" && r.people.personRegion === "full", "people settings come from the state");
  check(P.chooseView(r) === "limited", "a site with a rule shows the limit");
}
{
  const { worker, asked } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT }, url: "https://docs.example.org/guide" });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(!asked.some((m) => m.op === "site"), "an ordinary site is never asked about");
  check(r.app.connected && r.site.distracting === false && r.site.rule === null, "an unlisted site is plain");
  check(P.chooseView(r) === "plain", "an unlisted site gets the short popup");
}
{
  const { worker } = makeWorker({ app: { watch: WATCH, site: { ...SITE_LIMIT, host: "chess.com", rule: null, todaySeconds: 3360 } },
                                  url: "https://www.chess.com/play" });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(P.chooseView(r) === "suggest" && r.site.todaySeconds === 3360, "a distracting site with no rule offers quick rules");
}
{
  const until = 1000 + 25 * 60 * 1000;
  const { worker } = makeWorker({ app: { watch: { ...WATCH, focusUntil: until }, site: SITE_LIMIT }, url: "https://docs.example.org/" });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.focus?.until === until && r.focus.title === null, "Focus from the watch reply when the site is unlisted");
  check(P.chooseView(r) === "focus", "a running Focus comes before the site's rule");
  const { worker: w2 } = makeWorker({ app: { watch: WATCH, site: { ...SITE_LIMIT, focus: { title: "Write the report", until } } } });
  const r2 = await w2.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r2.focus?.title === "Write the report", "Focus carries its title from the site reply");
  const { worker: w3 } = makeWorker({ app: { watch: { ...WATCH, focusUntil: 500 } }, url: "https://docs.example.org/" });
  check((await w3.message({ type: "unrotPopup", tabId: 7 }, page, true)).focus === null, "an ended Focus is not shown");
}

// unrotPopup without the app
{
  const { worker } = makeWorker({ app: {}, privateOk: false });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.ok && r.app.connected === false, "no answer means not connected");
  check(r.needs.some((n) => n.kind === "app") && r.needs.some((n) => n.kind === "private"), "the app and private windows both need you");
  check(r.site.todaySeconds === null && r.site.rule === null && r.focus === null, "no time, rule or Focus without the app");
  check(r.shield.on === true, "the Shield still works without the app");
  check(P.statusLine(r).tone === "warn" && P.statusLine(r).text === "Page checks need the app", "the status line says the app is needed");
  const { worker: w2 } = makeWorker({ app: { watch: WATCH, site: { ok: false, reason: "bad-report" } } });
  const r2 = await w2.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r2.app.connected === false && r2.needs[0].kind === "app" && r2.site.rule === null, "an app without `site` counts as not answering");
  check(P.chooseView(r2) === "suggest", "a listed site is still shown as distracting");
}
{
  const { worker } = makeWorker({ app: { watch: WATCH }, url: "chrome://extensions" });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.site === null && r.tab.host === null && r.calm === null, "a browser page has no site");
  check(P.chooseView(r) === "nonweb", "a browser page shows the Shield only");
  const r2 = await worker.message({ type: "unrotPopup" }, page, true);
  check(r2.ok && r2.site === null, "no tab id is a non-web popup, not an error");
}
{
  const { worker } = makeWorker({ app: { watch: WATCH }, state: { enforcement: { ...APPLIED, status: "failed" } } });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.shield.on === false && P.statusLine(r).text === "Adult protection needs repair", "a failed receipt is never green");
  const { worker: w2 } = makeWorker({ app: { watch: WATCH }, state: { siteAccess: false } });
  check(P.statusLine(await w2.message({ type: "unrotPopup", tabId: 7 }, page, true)).text === "Unlure can’t see every site",
        "limited site access is said before anything else");
}
{
  const { worker } = makeWorker({ app: { watch: () => { throw new Error("boom"); } } });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.ok === false && r.reason === "internal-error", "a throwing dependency is a reply, not an exception");
}

// unrotQuickRule
{
  const { worker, asked } = makeWorker({ app: { watch: WATCH, addRule: (m) => (m.kind === "feeds" ? { ok: false, reason: "no-feed" } : { ok: true }) } });
  check((await worker.message({ type: "unrotQuickRule", host: "www.Chess.com", kind: "limit" }, page, true)).ok, "a limit is added");
  check(asked.at(-1).op === "addRule" && asked.at(-1).host === "chess.com" && asked.at(-1).kind === "limit", "the host is cleaned before it is sent");
  check((await worker.message({ type: "unrotQuickRule", host: "chess.com", kind: "feeds" }, page, true)).reason === "no-feed",
        "the app's refusal is passed on");
  check((await worker.message({ type: "unrotQuickRule", host: "chess.com", kind: "remove" }, page, true)).reason === "bad-kind",
        "only the three stricter kinds exist");
  for (const host of ["", "chess", "a b.com", "<x>.com", 42, "x".repeat(300) + ".com"]) {
    check((await worker.message({ type: "unrotQuickRule", host, kind: "limit" }, page, true)).reason === "bad-host", `a bad host is refused: ${String(host).slice(0, 12)}`);
  }
  const { worker: silent } = makeWorker({ app: {} });
  check((await silent.message({ type: "unrotQuickRule", host: "chess.com", kind: "wait" }, page, true)).reason === "no-app",
        "no answer means nothing was added");
}

// unrotCalmSet and unrotPage
{
  const { worker, store } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT } });
  const a = await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "shorts", on: true }, page, true);
  check(a.ok && a.calm.shorts === true && a.calm.feed === false, "a calm part is switched on");
  check(store.unrotCalm["youtube.com"].shorts === true, "calm is stored per host");
  await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "gray", on: true }, page, true);
  check((await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "ads", on: true }, page, true)).reason === "bad-part", "an unknown part is refused");
  check((await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "feed", on: "yes" }, page, true)).reason === "bad-value", "on must be a boolean");
  const p = await worker.message({ type: "unrotPage", url: "https://m.youtube.com/watch" }, page, true);
  check(p.ok && p.gray === false && p.calm.shorts === false, "a subdomain has its own calm");
  const q = await worker.message({ type: "unrotPage", url: "https://youtube.com/watch" }, page, true);
  check(q.calm.shorts === true && q.gray === true, "calm and gray for the host");
  check(q.pill?.leftSeconds === 2160 && q.pill.limitSeconds === 3600, "the pill shows what is left of the limit");
  await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "shorts", on: false }, page, true);
  await worker.message({ type: "unrotCalmSet", host: "youtube.com", part: "gray", on: false }, page, true);
  check(!("youtube.com" in store.unrotCalm), "a host with nothing on is forgotten");
  check((await worker.message({ type: "unrotPage", url: "chrome://newtab" }, page, true)).reason === "bad-url", "a browser page has no calm");
}
{
  let siteAsks = 0;
  const { worker, t } = makeWorker({ app: { watch: WATCH, site: () => { siteAsks++; return SITE_LIMIT; } } });
  const pageSender = { id: "unrotid", url: "https://youtube.com/", tab: { id: 2, url: "https://youtube.com/" } };
  for (let i = 0; i < 5; i++) await worker.message({ type: "unrotPage", url: "https://youtube.com/" }, pageSender, false);
  check(siteAsks === 1, "pages do not ask the app again within the cache time");
  t.now += W.SITE_FRESH_MS + 1;
  await worker.message({ type: "unrotPage", url: "https://youtube.com/" }, pageSender, false);
  check(siteAsks === 2, "the cache expires");
  await worker.message({ type: "unrotPrefsSet", prefs: { timePill: false } }, page, true);
  const r = await worker.message({ type: "unrotPage", url: "https://youtube.com/" }, pageSender, false);
  check(r.pill === null, "no pill when the person switched it off");
  const { worker: noRule } = makeWorker({ app: { watch: WATCH, site: { ...SITE_LIMIT, rule: { id: "W", name: "Games", kind: "wait" } } } });
  check((await noRule.message({ type: "unrotPage", url: "https://youtube.com/" }, page, true)).pill === null, "no pill without a limit");
}

// Places and prefs
{
  const { worker, store } = makeWorker();
  const d = await worker.message({ type: "unrotPlaces" }, page, true);
  check(d.ok && d.places.length === 1 && d.places[0].url === "chrome://newtab" && d.places[0].icon === "rocket", "the default place is a new tab");
  const good = [{ label: "My notes", url: "https://notes.example.com/", icon: "notebook" },
                { label: "Reading list", url: "http://read.example.org/list?x=1", icon: "book" },
                { label: "New tab", url: "chrome://newtab", icon: "rocket" }];
  const s = await worker.message({ type: "unrotPlacesSet", places: good }, page, true);
  check(s.ok && store.unrotPlaces.length === 3, "three places are kept");
  const bad = [
    [[...good, good[0]], "four places"],
    [[{ ...good[0], url: "javascript:alert(1)" }], "a script address"],
    [[{ ...good[0], url: "chrome://settings" }], "another browser page"],
    [[{ ...good[0], url: "file:///etc/passwd" }], "a file"],
    [[{ ...good[0], label: "x".repeat(41) }], "a long label"],
    [[{ ...good[0], label: "  " }], "an empty label"],
    [[{ ...good[0], icon: "skull" }], "an icon that is not one of Unlure's objects"],
    ["nope", "not a list"],
  ];
  for (const [places, what] of bad) {
    check((await worker.message({ type: "unrotPlacesSet", places }, page, true)).reason === "bad-places", `refused: ${what}`);
  }
  check(store.unrotPlaces.length === 3, "a refused list changes nothing");
  check((await worker.message({ type: "unrotPrefs" }, page, true)).prefs.timePill === true, "the pill is on by default");
  check((await worker.message({ type: "unrotPrefsSet", prefs: { timePill: "no" } }, page, true)).reason === "bad-prefs", "a pref keeps its type");
  check((await worker.message({ type: "unrotPrefsSet", prefs: { other: true } }, page, true)).reason === "bad-prefs", "an unknown pref is refused");
  check((await worker.message({ type: "unrotPrefsSet", prefs: { timePill: false } }, page, true)).prefs.timePill === false, "a pref is saved");
}
check((await W.unrotMessage({ type: "unrotPrefs" }, page, true)).reason === "not-unrot", "the Hisn build answers nothing");

// ── The popup's pure helpers ─────────────────────────────────────────────
check(P.chooseView(null) === "nonweb" && P.chooseView({ ok: false }) === "nonweb", "no reply shows the Shield only");
check(P.statusLine(null, null).text === "Status unavailable" && P.statusLine(null, {}).tone === "wait", "no reply is never green");
const okReply = { shield: { on: true, status: "applied" }, needs: [] };
check(P.statusLine(okReply).tone === "ok" && P.statusLine(okReply).text === "Adult content blocked", "green only when the Shield is on");
check(P.statusLine({ ...okReply, needs: [{ kind: "private" }] }).text === "Private windows need you", "private windows are named");
check(P.statusLine({ shield: { on: false, status: "pending" }, needs: [] }).tone === "wait", "a re-read in progress is quiet, not green");
check(P.duration(40) === "40 s" && P.duration(720) === "12 m" && P.duration(3600) === "1 h" && P.duration(3900) === "1 h 5 m", "durations");
check(P.ringText(1440) === "24 m" && P.ringText(99 * 60) === "99 m" && P.ringText(150 * 60) === "2 h", "ring text always fits");
check(P.countdown(1000 + 932000, 1000) === "15:32" && P.countdown(1000 + 3932000, 1000) === "1:05:32" && P.countdown(0, 5) === "0:00", "countdown");
const limited = P.ruleSummary({ todaySeconds: 1440, rule: { name: "Feeds", kind: "limit", limitSeconds: 3600 } });
check(limited.title === "36 m left today" && limited.detail === "Feeds rule · 1 h a day" && limited.ring === "24 m"
      && Math.abs(limited.fraction - 0.4) < 1e-9, "the limit ring matches the design");
check(P.ruleSummary({ todaySeconds: 4000, rule: { name: "Feeds", kind: "limit", limitSeconds: 3600 } }).title === "Limit reached today"
      && P.ruleSummary({ todaySeconds: 4000, rule: { kind: "limit", limitSeconds: 3600 } }).fraction === 1, "a spent limit");
check(P.ruleSummary({ todaySeconds: 600, rule: { name: "Games", kind: "wait" } }).detail === "Games rule · pause before it opens", "a wait rule");
check(P.ruleSummary({ rule: null }) === null, "no rule, no summary");
const calm = P.calmSummary({ feed: true, shorts: true, suggestions: true, autoplay: false, comments: false, gray: false });
check(calm.count === "3 / 6" && calm.text === "Home feed, Shorts, suggestions", "calm summary matches the design");
check(P.calmSummary({}).count === "0 / 6", "nothing calm yet");
check(P.peopleSummary({ personBlur: "female", personRegion: "faces", personEffect: "blur" }) === "A viewing choice · women, faces, blur",
      "people summary");
check(P.peopleSummary({ personBlur: "off" }).endsWith("off"), "people off");
check(P.sitesText(458078) === "458,000 adult sites" && P.sitesText(null) === "Unlure’s adult site list", "the site count rounds down");
check(P.hiddenText(3, true).text === "3 hidden" && P.hiddenText(0, true).text === "Clear" && P.hiddenText(null, true).text === "On"
      && P.hiddenText(3, false).text === "Off", "the pictures row");
check(P.tabOverride("?tab=42") === 42 && P.tabOverride("?x=1&tab=7") === 7 && P.tabOverride("?tab=abc") === null && P.tabOverride("") === null,
      "the ?tab= override");
check(P.quickRuleError("no-feed").includes("no feed"), "a host with no feed says so");

// Asking the app to act: only fixed actions, Focus in whole minutes in range.
{
  const { worker, asked } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT, open: { ok: true, opened: true } } });
  check((await worker.message({ type: "unrotOpenApp", what: "focus", minutes: 25 }, page, true)).ok === true, "Focus 25 m is asked");
  check(JSON.stringify(asked.at(-1)) === JSON.stringify({ op: "open", what: "focus", minutes: 25 }), "as op open with its minutes");
  for (const what of ["app", "breathe", "rules", "pass"]) {
    check((await worker.message({ type: "unrotOpenApp", what, minutes: 99, url: "https://evil.example" }, page, true)).ok === true
          && JSON.stringify(asked.at(-1)) === JSON.stringify({ op: "open", what }), `${what} is asked with nothing else`);
  }
  const before = asked.length;
  for (const bad of [{ what: "focus" }, { what: "focus", minutes: 4 }, { what: "focus", minutes: 241 }, { what: "focus", minutes: 2.5 },
                     { what: "focus", minutes: "25" }, { what: "unrot://focus" }, { what: "open" }, {}]) {
    const r = await worker.message({ type: "unrotOpenApp", ...bad }, page, true);
    check(r.ok === false && r.reason === "bad-what", `refused: ${JSON.stringify(bad)}`);
  }
  check(asked.length === before, "nothing refused reaches the app");
  const tabSender = { id: "unrotid", url: "https://youtube.com/watch", tab: { id: 3, url: "https://youtube.com/watch" } };
  for (const type of ["unrotOpenApp", "unrotWalkAway", "unrotMoment"]) {
    check((await worker.message({ type, what: "breathe" }, tabSender, false)).reason === "forbidden-sender", `a page's script may not send ${type}`);
  }
  const { worker: silent } = makeWorker({ app: {} });
  check((await silent.message({ type: "unrotOpenApp", what: "breathe" }, page, true)).reason === "no-app", "a silent app says so");
  const { worker: refusing } = makeWorker({ app: { open: { ok: false, reason: "no-app" } } });
  check((await refusing.message({ type: "unrotOpenApp", what: "pass" }, page, true)).reason === "no-app", "the bridge's reason comes back");
}

// The block page's walk-away names nothing; the pause page's goes through the tab's moment.
{
  const { worker, asked } = makeWorker({ app: { walkedAway: { ok: true } } });
  check((await worker.message({ type: "unrotWalkAway", host: "pornsite.example", rule: "X" }, page, true)).ok === true, "a block page walk-away is sent");
  check(JSON.stringify(asked.at(-1)) === JSON.stringify({ op: "walkedAway" }), "with no site and no rule");
  const r = await worker.message({ type: "unrotMoment", action: "walkAway" }, page, true);
  check(r.ok === false && r.reason === "no-tab", "a moment report needs the page's own tab");
}

// Walked away: the popup shows the app's count.
check(W.siteFromReply({ ...SITE_LIMIT, walkedAway: 2 }).walkedAway === 2 && W.siteFromReply({ ...SITE_LIMIT, walkedAway: -1 }).walkedAway === 0,
      "walkedAway comes from the app, never below zero");

// Every choice the popup offers is one the worker accepts.
const { USER_FIELDS } = await import("../lib/policy.js");
for (const [field, { options }] of Object.entries(P.PEOPLE_CHOICES)) {
  for (const [value] of options) check(USER_FIELDS[field]?.values?.includes(value) ?? true, `${field}=${value} is a valid value`);
}
check(Object.keys(P.CALM_LABELS).join() === W.CALM_PARTS.join(), "the popup's calm parts are the worker's");

// The time pill's card: a page's own script may leave its own tab or open Breathe, nothing more.
{
  const asked = [], went = [], opened = [];
  const worker = W.createUnrot({ native: async (m) => { asked.push(m); return { ok: true }; }, getState: async () => ({}), tabUrl: async () => null,
    incognitoAllowed: async () => true, siteCount: async () => 1, storage: { get: async () => ({}), set: async () => {} },
    goTab: async (id, path) => { went.push([id, path]); }, openPage: async (path) => { opened.push(path); } });
  const tabScript = { id: "unrotid", url: "https://www.youtube.com/watch?v=1", tab: { id: 7 } };
  check((await worker.message({ type: "unrotLeave" }, tabScript, false)).ok === true, "a page may leave its own tab");
  check(went.length === 1 && went[0][0] === 7 && went[0][1] === "unrot/day.html", "that tab goes to Your day");
  check(asked.length === 1 && asked[0].op === "walkedAway" && !("host" in asked[0]), "it is one walk-away, and no site is named");
  check((await worker.message({ type: "unrotBreathe" }, tabScript, false)).ok === true && opened[0] === "unrot/breathe.html?go", "Breathe opens beside it");
  check((await worker.message({ type: "unrotLeave" }, { id: "unrotid", url: "https://x.com/" }, false)).reason === "no-tab", "with no tab there is nothing to leave");
  check((await worker.message({ type: "unrotOwnRuleRemove", rule: "own:1" }, tabScript, false)).reason === "forbidden-sender", "a page still cannot remove a rule");
}

// The plant: its picture follows real days and a real fault, nothing else.
check(P.lifeStage(0) === "seed" && P.lifeStage(1) === "sapling" && P.lifeStage(6) === "sapling" && P.lifeStage(7) === "tree", "seed, then sapling, then a tree after a week");
check(P.lifeStage(undefined) === "seed" && P.lifeStage(NaN) === "seed", "no age is a seed, never a tree");
check(P.jarFile({ shield: { status: "applied" }, life: { days: 9 } }) === "glass-tree.webp", "a healthy week-old plant is the tree");
check(P.jarFile({ shield: { status: "failed" }, life: { days: 9 } }) === "glass-cracked.webp", "a layer that needs repair cracks the glass, whatever its age");
{
  const { worker } = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT, day: { ok: true, days: 3 } } });
  const r = await worker.message({ type: "unrotPopup", tabId: 7 }, page, true);
  check(r.life.days === 3, "the popup is told the plant's age");
  const none = makeWorker({ app: { watch: WATCH, site: SITE_LIMIT } });
  check((await none.worker.message({ type: "unrotPopup", tabId: 7 }, page, true)).life.days === 0, "with no answer the age is 0");
}
print(`  ${checks - failures}/${checks} checks passed`);
if (failures) throw new Error(`${failures} unrot checks failed`);
