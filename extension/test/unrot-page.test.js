// Unrot's in-page pieces and settings: calm selectors, host matching, the
// time pill and the settings page's checks.
import { FEED_SELECTORS } from "../lib/distraction.js";
import { UNROT_PAGE_SCRIPT, unrotPageRegistrationMatches } from "../worker/unrot-page.js";
import { DEFAULT_PLACES, MAX_LABEL, MAX_PLACES, NEW_TAB, OBJECTS, PLACE_OBJECTS, checkPlaces, checkWords,
         checkedAgo, lines, placeUrl, placesSummary, siteHost, sitesText } from "../unrot/settings-model.js";

load("../unrot/calm-sites.js");
load("../content/short-video.js");
// Parses, and does nothing without a page or an extension around it.
load("../unrot/page.js");
const C = globalThis.UnrotCalm;
const { HIDDEN: SHORT_VIDEO_HIDDEN } = globalThis.HisnShortVideo;

let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL  ${label}`); } }

// ── The selector map ───────────────────────────────────────────────────────
/** No braces, semicolons or comments (a selector must not end its rule early),
 *  brackets, parentheses and quotes balanced. */
function plausibleSelector(selector) {
  if (typeof selector !== "string" || !selector.trim() || /[{};]|\/\*|<|\n/.test(selector)) return false;
  let depth = 0, square = 0, quote = null;
  for (const ch of selector) {
    if (quote) { if (ch === quote) quote = null; continue; }
    if (ch === "'" || ch === '"') quote = ch;
    else if (ch === "(") depth++;
    else if (ch === ")") depth--;
    else if (ch === "[") square++;
    else if (ch === "]") square--;
    if (depth < 0 || square < 0) return false;
  }
  return depth === 0 && square === 0 && quote === null;
}

check(JSON.stringify(C.PARTS) === JSON.stringify(["feed", "shorts", "suggestions", "autoplay", "comments", "gray"]),
      "the parts are the six the README names, in its order");
const workerSource = readFile("../worker/unrot.js");
check(/CALM_PARTS = Object\.freeze\(\["feed", "shorts", "suggestions", "autoplay", "comments", "gray"\]\)/.test(workerSource),
      "the worker stores the same six parts");
const ids = new Set();
for (const site of C.SITES) {
  check(!ids.has(site.id), `${site.id}: one entry per site`);
  ids.add(site.id);
  check(site.domains.length > 0 && site.domains.every((d) => /^[a-z0-9-]+(\.[a-z0-9-]+)+$/.test(d)), `${site.id}: bare domains`);
  check(!("gray" in site.parts), `${site.id}: gray is not a selector part`);
  for (const [part, spec] of Object.entries(site.parts)) {
    check(C.PARTS.includes(part), `${site.id}.${part}: a known part`);
    check(Array.isArray(spec.rules) && spec.rules.length > 0, `${site.id}.${part}: has rules`);
    for (const rule of spec.rules) {
      check(rule.css.length > 0, `${site.id}.${part}: every rule hides something`);
      for (const selector of rule.css) check(plausibleSelector(selector), `${site.id}.${part}: plausible selector ${selector}`);
      if (rule.path) {
        let ok = true;
        try { new RegExp(rule.path); } catch { ok = false; }
        check(ok && rule.path.startsWith("^") || rule.path === "/comments/", `${site.id}.${part}: anchored path ${rule.path}`);
      }
    }
    for (const selector of spec.toggleOn || []) check(plausibleSelector(selector) && /\[aria-(checked|pressed)='true'\]/.test(selector),
                                                      `${site.id}.${part}: a toggle is only pressed while it reads on`);
  }
}

// Calm and the app's Feeds rule hide the same surfaces; Calm and Hisn's switch hide the same Shorts.
const feedOf = (host, path) => C.hiddenSelectors(host, path, { feed: true });
for (const [surface, host, path] of [["youtubeHome", "youtube.com", "/"], ["instagramFeed", "instagram.com", "/"],
  ["xForYou", "x.com", "/home"], ["redditHome", "reddit.com", "/"], ["facebookFeed", "facebook.com", "/"]]) {
  check(FEED_SELECTORS[surface].every((s) => feedOf(host, path).includes(s)), `feed on ${host} covers lib/distraction.js ${surface}`);
}
const ytShorts = SHORT_VIDEO_HIDDEN.filter((s) => /^(ytd|ytm|yt-|grid-shelf)/.test(s));
check(ytShorts.length >= 10 && ytShorts.every((s) => C.YOUTUBE_SHORTS.includes(s)),
      "YouTube Shorts hidden by Calm match content/short-video.js");

// ── Host matching ──────────────────────────────────────────────────────────
check(C.siteFor("youtube.com")?.id === "youtube" && C.siteFor("www.youtube.com")?.id === "youtube"
      && C.siteFor("m.youtube.com")?.id === "youtube" && C.siteFor("WWW.YouTube.com.")?.id === "youtube",
      "YouTube and its subdomains, any case, with a trailing dot");
check(C.siteFor("old.reddit.com")?.id === "reddit" && C.siteFor("twitter.com")?.id === "x" && C.siteFor("mobile.x.com")?.id === "x",
      "old Reddit and both names of X");
check(C.siteFor("notyoutube.com") === null && C.siteFor("youtube.com.evil.example") === null && C.siteFor("") === null
      && C.siteFor(null) === null, "a look-alike or empty host is no site");
check(JSON.stringify(C.partsFor("m.youtube.com")) === JSON.stringify(C.PARTS), "YouTube offers every part");
check(JSON.stringify(C.partsFor("example.org")) === JSON.stringify(["gray"]), "any other site offers gray only");
check(JSON.stringify(C.partsFor("instagram.com")) === JSON.stringify(["feed", "shorts", "gray"]),
      "Instagram offers only what it can honestly hide");
check(C.labelFor("youtube.com", "suggestions") === "Suggestions beside a video" && C.labelFor("instagram.com", "shorts") === "Reels"
      && C.labelFor("example.org", "gray") === "Gray for this site", "labels follow the site");

// ── What a page hides ──────────────────────────────────────────────────────
check(C.calmCSS("youtube.com", "/", {}) === "" && C.calmCSS("example.org", "/", { feed: true }) === "",
      "nothing on means no stylesheet, and an unknown site gets none");
const watchCSS = C.calmCSS("www.youtube.com", "/watch", { suggestions: true, comments: true, feed: false });
check(watchCSS.includes("#related") && watchCSS.includes("ytd-comments#comments") && !watchCSS.includes("rich-grid")
      && watchCSS.trim().endsWith("{ display: none !important; }"), "a watch page hides suggestions and comments only");
check(!C.calmCSS("instagram.com", "/p/abc/", { feed: true }).includes("main article"), "Instagram's feed rule never hides a post page");
check(C.calmCSS("instagram.com", "/", { feed: true }).includes("main article"), "Instagram's home feed is hidden on home");
check(C.calmCSS("reddit.com", "/r/popular/", { feed: true }).includes("shreddit-feed")
      && C.calmCSS("reddit.com", "/r/all", { feed: true }).includes("shreddit-feed")
      && C.calmCSS("reddit.com", "/top/", { feed: true }).includes("shreddit-feed"), "Reddit's front pages lose their feed");
check(C.calmCSS("reddit.com", "/r/learnprogramming/", { feed: true }) === "", "a community's own page keeps its posts");
check(C.calmCSS("reddit.com", "/r/a/comments/1/x/", { comments: true }).includes("shreddit-comment-tree")
      && C.calmCSS("reddit.com", "/", { comments: true }) === "", "Reddit comments are hidden under a post only");
check(C.calmCSS("facebook.com", "/groups/1", { feed: true }) === "" && C.calmCSS("facebook.com", "/", { feed: true }).includes("role='feed'"),
      "Facebook's feed rule stays off groups");
check(C.calmCSS("x.com", "/someone/status/1", { feed: true }) === "", "X's timeline rule leaves a post alone");
check(C.calmCSS("youtube.com", "/", { gray: true }) === "", "gray is a filter, not a hiding rule");
check(C.calmCSS("youtube.com", "/", { feed: "yes", shorts: 1 }) === "", "only real switches count");
check(JSON.stringify(C.cleanCalm({ feed: true, bogus: true, gray: "x" })) === JSON.stringify(
  { feed: true, shorts: false, suggestions: false, autoplay: false, comments: false, gray: false }), "calm is cleaned to six booleans");
check(C.autoplayToggles("youtube.com", { autoplay: true }).length === 2 && C.autoplayToggles("youtube.com", { autoplay: false }).length === 0
      && C.autoplayToggles("reddit.com", { autoplay: true }).length === 0, "autoplay is switched only where chosen and offered");
check(C.feedSelectors("youtube.com", "/watch").every((s) => s.startsWith("ytd-browse")), "on a watch page only home-scoped feed selectors apply");
const count = C.calmCount("youtube.com", { feed: true, shorts: true, suggestions: true });
check(count.on === 3 && count.of === 6, "3 / 6, as the popup shows");
check(C.calmCount("example.org", { gray: true, feed: true }).on === 1, "a part a site does not offer is not counted");

// ── The time pill ──────────────────────────────────────────────────────────
check(C.pillTime(12 * 60) === "12 m" && C.pillTime(11 * 60 + 1) === "12 m", "minutes round up");
check(C.pillTime(65 * 60) === "1 h 5 m" && C.pillTime(120 * 60) === "2 h" && C.pillTime(40) === "40 s" && C.pillTime(-5) === "0 s",
      "hours and minutes, seconds in the last minute, never negative");
let pill = C.pillState({ leftSeconds: 720, limitSeconds: 3600 }, 0);
check(pill.value === "12 m" && pill.text === "left today" && pill.gold === false && Math.abs(pill.fraction - 0.8) < 1e-9,
      "12 m left today of an hour: the bar is four fifths used, as drawn");
pill = C.pillState({ leftSeconds: 720, limitSeconds: 3600 }, 421);
check(pill.left === 299 && pill.value === "5 m" && pill.gold === true, "counting down locally turns it gold in the last five minutes");
check(C.pillState({ leftSeconds: 301, limitSeconds: 3600 }, 0).gold === false && C.pillState({ leftSeconds: 300 }, 0).gold === true,
      "gold starts at five minutes exactly");
pill = C.pillState({ leftSeconds: 30, limitSeconds: 3600 }, 45);
check(pill.left === 0 && pill.value === "" && pill.text === "No time left today" && pill.fraction === 1, "the count stops at nothing left, the bar full");
check(C.pillState({ leftSeconds: 100 }, 0).fraction === null, "no limit, no bar");
check(C.pillState(null) === null && C.pillState({ leftSeconds: "a" }) === null, "no pill without a number");
check(C.pillState({ leftSeconds: 100, limitSeconds: 60 }, -50).fraction === 0 && C.pillState({ leftSeconds: 100 }, -50).left === 100,
      "an empty bar at least, and time never counts backwards");
let off = C.clampOffset({ right: -40, bottom: 5000 }, { width: 1280, height: 800 }, { width: 200, height: 40 });
check(off.right === 8 && off.bottom === 752, "a dragged pill stays on screen");
off = C.clampOffset(null, { width: 1280, height: 800 }, { width: 200, height: 40 });
check(off.right === 24 && off.bottom === 24, "it starts in the bottom-right corner");
check(C.hiddenText(1) === "1 picture hidden" && C.hiddenText(3) === "3 pictures hidden", "the hidden note counts pictures");

// ── Registration ───────────────────────────────────────────────────────────
const good = { id: "unrot-page", js: ["unrot/calm-sites.js", "unrot/page.js"], css: ["unrot/page.css"],
               matches: ["https://*/*", "http://*/*"], runAt: "document_start", allFrames: false, persistAcrossSessions: true };
check(unrotPageRegistrationMatches(good), "the registration read back as the browser sorts it is accepted");
check(UNROT_PAGE_SCRIPT.js[0] === "unrot/calm-sites.js", "the selectors load before the script that uses them");
check(!unrotPageRegistrationMatches({ ...good, allFrames: true }), "every frame is not the top frame");
check(!unrotPageRegistrationMatches({ ...good, runAt: "document_idle" }), "a late start would flash the feed");
check(!unrotPageRegistrationMatches({ ...good, js: ["unrot/page.js"] }), "a script without its selectors is repaired");
check(!unrotPageRegistrationMatches({ ...good, world: "MAIN" }), "never in the page's own world");
check(!unrotPageRegistrationMatches({ ...good, persistAcrossSessions: false }), "it survives a browser restart");
check(!unrotPageRegistrationMatches(null), "nothing registered is not a match");
const overlay = JSON.parse(readFile("../unrot/manifest.overlay.json"));
const base = JSON.parse(readFile("../manifest.json"));
const war = overlay.web_accessible_resources;
check(Array.isArray(war) && base.web_accessible_resources.every((entry) =>
  war.some((mine) => JSON.stringify(mine) === JSON.stringify(entry))), "the overlay keeps the base manifest's web resources");
check(war.some((entry) => entry.resources.includes("unrot/icons/*.webp")), "Unlure's objects can be shown in a page");

// ── Settings ───────────────────────────────────────────────────────────────
const workerObjects = /OBJECTS = Object\.freeze\(\[([^\]]+)\]\)/.exec(workerSource)?.[1].match(/"([a-z]+)"/g).map((s) => s.slice(1, -1));
check(JSON.stringify(workerObjects) === JSON.stringify(OBJECTS), "the page offers the objects the worker accepts");
check(/MAX_PLACES = 3/.test(workerSource) && MAX_PLACES === 3 && /MAX_LABEL = 40/.test(workerSource) && MAX_LABEL === 40,
      "the same limits as the worker");
check(PLACE_OBJECTS.every((o) => OBJECTS.includes(o)), "the picker offers only real objects");
for (const name of OBJECTS) {
  let present = true;
  try { readFile(`../unrot/icons/${name}.webp`, "binary"); } catch { present = false; }
  check(present, `object ${name} ships`);
}
check(placeUrl("example.com") === "https://example.com/" && placeUrl(" https://Docs.Example.org/notes?a=1 ") === "https://docs.example.org/notes?a=1",
      "an address is completed and its host lower-cased");
check(placeUrl("New tab") === NEW_TAB && placeUrl("chrome://newtab/") === NEW_TAB, "New tab is the browser's new tab");
check(placeUrl("javascript:alert(1)") === null && placeUrl("file:///etc/passwd") === null && placeUrl("not a url") === null
      && placeUrl("") === null && placeUrl("chrome://settings") === null, "nothing but web pages and the new tab");
let checked = checkPlaces([{ label: " Notes ", url: "notes.example.com", icon: "notebook" }, { label: "New tab", url: "New tab", icon: "rocket" }]);
check(checked.ok && checked.places[0].label === "Notes" && checked.places[0].url === "https://notes.example.com/"
      && checked.places[1].url === NEW_TAB, "places are cleaned the way the worker stores them");
checked = checkPlaces([{ label: "", url: "x", icon: "nope" }]);
check(!checked.ok && checked.places === null && ["label", "url", "icon"].every((f) => checked.errors.some((e) => e.field === f && e.index === 0)),
      "each wrong field is named");
check(!checkPlaces([{ label: "x".repeat(41), url: "a.com", icon: "book" }]).ok, "a name longer than 40 is refused");
check(!checkPlaces(Array(4).fill({ label: "A", url: "a.com", icon: "book" })).ok, "a fourth place is refused");
check(placesSummary([{ label: "My notes" }, { label: "Reading list" }, { label: "New tab" }]) === "My notes · Reading list · New tab"
      && placesSummary([]) === "New tab" && placesSummary(DEFAULT_PLACES) === "New tab", "the places summary");
const now = 1_764_060_000_000;
check(checkedAgo(now - 5000, now) === "Checked a few seconds ago" && checkedAgo(now - 60_000, now) === "Checked 1 minute ago"
      && checkedAgo(now - 7 * 60_000, now) === "Checked 7 minutes ago" && checkedAgo(now - 2 * 3600_000, now) === "Checked 2 hours ago"
      && checkedAgo(0, now) === "Not checked yet", "how long ago the app answered");
check(sitesText(229_437) === "229,000 sites" && sitesText(null) === "Known adult sites" && sitesText(12) === "12 sites",
      "the site count never overstates");
check(JSON.stringify(lines(" a \n\nB\nb\r\nc ")) === JSON.stringify(["a", "B", "c"]), "one entry per line, repeats dropped");
check(checkWords("gambling\nbetting odds").ok && !checkWords("abc").ok && !checkWords("x".repeat(101)).ok
      && !checkWords(Array.from({ length: 201 }, (_, i) => `word${i}`).join("\n")).ok, "words as Hisn's worker takes them");
check(siteHost("https://www.YouTube.com/watch?v=1") === "youtube.com" && siteHost("reddit.com") === "reddit.com"
      && siteHost("New tab") === null && siteHost("nonsense") === null, "Add a site takes a site name");

print(`  ${checks - failures}/${checks} checks passed`);
if (failures) throw new Error(`${failures} unrot page checks failed`);
