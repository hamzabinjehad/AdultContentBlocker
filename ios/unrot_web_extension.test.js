// Unrot in Safari on iPhone and iPad: its background, run end to end against a
// stand-in for the browser. The Python package test places this harness beside
// the staged Unrot resources.
const say = globalThis.print ?? ((value) => console.log(value));
let checks = 0;
function check(condition, label) { if (!condition) throw new Error(label); checks++; }

if (!globalThis.URL) globalThis.URL = class {
  constructor(value) {
    const match = /^([a-z]+:)\/\/([^/?#]+)(?:[/?#]|$)/i.exec(value);
    if (!match) throw new Error("Invalid fixture URL");
    this.protocol = match[1].toLowerCase();
    this.hostname = match[2].toLowerCase();
  }
};

function area() {
  const data = {};
  return { data,
    get: async (keys) => { const list = keys == null ? Object.keys(data) : typeof keys === "string" ? [keys] : Array.isArray(keys) ? keys : Object.keys(keys);
      return Object.fromEntries(list.filter((k) => k in data).map((k) => [k, JSON.parse(JSON.stringify(data[k]))])); },
    set: async (value) => { Object.assign(data, JSON.parse(JSON.stringify(value))); } };
}
const tabs = { 7: { id: 7, windowId: 1, active: true, url: "https://www.reddit.com/r/all" }, 8: { id: 8, windowId: 1, active: false, url: "https://docs.example.org/page" } };
const updates = [];
let nativeCalls = 0;
const nativeSent = [];
const created = [];
const event = () => ({ addListener() {} });
const storageListeners = [];
globalThis.chrome = {
  runtime: { id: "unrot-safari", getURL: (path) => `safari-web-extension://unrot/${path}`, onMessage: event(),
             sendNativeMessage: async (app, message) => { nativeCalls++; nativeSent.push(message); return null; },
             connectNative: () => { nativeCalls++; return null; }, getManifest: () => ({ version: "1.2.0" }) },
  storage: { local: area(), session: area(),
             onChanged: { addListener: (fn) => storageListeners.push(fn),
                          removeListener: (fn) => { const i = storageListeners.indexOf(fn); if (i >= 0) storageListeners.splice(i, 1); } } },
  tabs: { get: async (id) => tabs[id], query: async (q) => Object.values(tabs).filter((t) => (q?.active ? t.active : true)),
          update: async (id, change) => { updates.push({ id, ...change }); tabs[id] = { ...tabs[id], ...change }; },
          create: async (tab) => { created.push(tab?.url); return {}; }, remove: async () => {}, onUpdated: event(), onActivated: event(), onRemoved: event() },
  alarms: { get: async () => null, create() {}, onAlarm: event() },
  i18n: { getUILanguage: () => "en" },
};

const B = await import("./background.js");
load("./content/short-video-gate.js");
const G0 = globalThis.UnlureShortVideoGate;
const handler = B.unrotHandler(globalThis.chrome);
const page = (name) => ({ id: "unrot-safari", url: `safari-web-extension://unrot/${name}` });
function ask(message, sender) {
  return new Promise((resolve) => { if (handler(message, sender, resolve) !== true) resolve(undefined); });
}

for (let i = 0; i < 6; i++) await Promise.resolve();
check(chrome.storage.local.data.state?.inspectVisual === true, "a fresh install checks pictures from its first start, as Chrome does");
delete chrome.storage.local.data.state;
check(await B.pictureCheckByDefault(chrome.storage.local) === true && chrome.storage.local.data.state.inspectVisual === true,
  "an unset choice is filled in as on");
check(await B.pictureCheckByDefault(chrome.storage.local) === false, "and fills the choice only once");
chrome.storage.local.data.state = { ...chrome.storage.local.data.state, inspectVisual: false };
check(await B.pictureCheckByDefault(chrome.storage.local) === false && chrome.storage.local.data.state.inspectVisual === false,
  "a person who turned it off keeps it off");
delete chrome.storage.local.data.state;
check(globalThis.UNROT_NO_APP === true, "the shared worker never asks an app about a page");
check(B.senderKind({ id: "other", url: "safari-web-extension://unrot/unrot/popup.html" }, chrome.runtime) === "none", "another extension is nobody");
check(B.senderKind({ id: "unrot-safari", url: "https://www.reddit.com/" }, chrome.runtime) === "tab", "a web page's script is a tab");
check(B.senderKind(page("unrot/popup.html"), chrome.runtime) === "page", "Unlure's own page is trusted");

// The popup, on a site that pulls, with no rule yet.
let popup = await ask({ type: "unrotPopup", tabId: 7 }, page("unrot/popup.html"));
check(popup.ok && popup.app.alone === true && popup.app.connected === false, "this browser is on its own");
check(popup.needs.length === 0, "and nothing is missing: there is no app to wait for");
check(popup.shield.scope === "safari" && popup.shield.sites === null && popup.shield.words === true, "the shield says only what this extension does");
check(popup.site.distracting === true && popup.site.rule === null && popup.tab.host === "reddit.com", "a site that pulls is counted, with no rule yet");

const state = await ask({ type: "getState" }, page("unrot/popup.html"));
check(state.platform === "safari" && state.inspectText === true, "the popup is told it is in Safari");
check((await ask({ type: "update", patch: { personBlur: "all" } }, page("unrot/popup.html"))).reason === "not-here", "viewing choices are the settings page's, and the popup hears so at once");
check(await ask({ type: "getState" }, { id: "unrot-safari", url: "https://www.reddit.com/", tab: { id: 7 } }) === undefined, "a web page cannot read the state");
check(await ask({ type: "unrotDay" }, { id: "other", url: "safari-web-extension://unrot/unrot/day.html" }) === undefined, "another extension gets no answer");
check((await ask({ type: "unrotDay" }, { id: "unrot-safari", url: "https://www.reddit.com/", tab: { id: 7 } })).reason === "forbidden-sender", "a web page cannot read the day");
check((await ask({ type: "unrotPage", url: "https://www.reddit.com/r/all" }, { id: "unrot-safari", url: "https://www.reddit.com/r/all", tab: { id: 7 } })).ok === true, "a page may ask about itself");

// A limit, then the pill has something to show.
check((await ask({ type: "unrotQuickRule", host: "reddit.com", kind: "limit", minutes: 30, own: true }, page("unrot/popup.html"))).ok === true, "a limit is added in this browser");
popup = await ask({ type: "unrotPopup", tabId: 7 }, page("unrot/popup.html"));
check(popup.site.rule?.kind === "limit" && popup.site.rule.limitSeconds === 1800 && popup.site.local === true, "the popup shows the limit");
check(updates.length === 0, "a limit that is not used up closes nothing");

// Closed until tomorrow: the open tab is replaced by the closed page at once.
check((await ask({ type: "unrotQuickRule", host: "reddit.com", kind: "closed", own: true }, page("unrot/popup.html"))).ok === true, "closed until tomorrow is added");
check(updates.some((u) => u.id === 7 && String(u.url).endsWith("moment.html")), "the open tab becomes the closed page");
check(!updates.some((u) => u.id === 8), "a tab on another site is left alone");
const info = await ask({ type: "distractionInfo" }, { ...page("moment.html"), tab: { id: 7 } });
check(info.ok && info.info.mode === "closed" && info.info.reason === "blocked" && info.info.host === "reddit.com", "the closed page knows why");
check((await ask({ type: "distractionInfo" }, page("moment.html"))).reason === "no-tab", "a closed page needs its own tab");

// Focus, started and ended here.
check((await ask({ type: "unrotOpenApp", what: "focus", minutes: 25 }, page("unrot/popup.html"))).local === true, "Focus starts in this browser");
popup = await ask({ type: "unrotPopup", tabId: 8 }, page("unrot/popup.html"));
check(popup.focus?.own === true && popup.focus.until > Date.now(), "the popup shows this browser's Focus, and can end it");
check((await ask({ type: "unrotOpenApp", what: "breathe" }, page("unrot/popup.html"))).ok === true && created.at(-1) === "unrot://breathe", "Breathe opens the app's own breath");
check((await ask({ type: "unrotFocusEnd" }, page("unrot/popup.html"))).ok === true, "Focus is ended here");

// Your day, your reason.
check((await ask({ type: "unrotPrefsSet", prefs: { reason: "  my evenings   back " } }, page("unrot/welcome.html"))).prefs.reason === "my evenings back", "the reason is saved, tidied");
const day = await ask({ type: "unrotDay" }, page("unrot/day.html"));
check(day.ok && day.rules.length === 2 && day.reason === "my evenings back" && day.shield.scope === "safari", "Your day reads this browser's book");

// Unlure's settings page: its own prefs and places, and the viewing choices this device's check keeps.
const settings = page("unrot/settings.html");
let disabled = 0;
const settingsHandler = B.unrotHandler(globalThis.chrome, { visualStatus: async (saved) => ({ state: saved.inspectVisual ? "waiting" : "disabled" }),
                                                             disable: () => { disabled++; } });
const askSettings = (message, sender = settings) =>
  new Promise((resolve) => { if (settingsHandler(message, sender, resolve) !== true) resolve(undefined); });
check(B.checkedSafariPatch({ personBlur: "female" })?.personBlur === "female", "a people choice is a Safari choice");
check(B.checkedSafariPatch({ customBlocks: ["example.com"] }) === null, "a block list is not: the app keeps it on iPhone");
check(B.checkedSafariPatch({ blockShortVideo: "yes" }) === null && B.checkedSafariPatch({}) === null, "nothing vague is saved");
let saved = await askSettings({ type: "update", patch: { personBlur: "all", personEffect: "blur" } });
check(saved.ok && saved.state.platform === "safari" && saved.state.personBlur === "all" && saved.state.personEffect === "blur", "the settings page hides people");
check(chrome.storage.local.data.state.personBlur === "all", "kept where the scanner reads it");
check((await askSettings({ type: "update", patch: { personBlur: "off" } }, page("unrot/popup.html"))).reason === "not-here", "the popup still cannot change it");
check((await askSettings({ type: "update", patch: { mode: "strict" } })).ok === false, "strictness is not this extension's on iPhone");
check((await askSettings({ type: "update", patch: { personBlur: "everyone" } })).ok === false, "an unknown choice is refused");
check((await askSettings({ type: "getVisualStatus" })).state === "disabled", "the settings page reads the picture check's state");
check((await askSettings({ type: "getVisualStatus" }, page("unrot/popup.html"))).reason === "not-here", "other pages do not");
saved = await askSettings({ type: "update", patch: { inspectVisual: true } });
check(saved.state.inspectVisual === true && saved.state.personBlur === "all" && (await askSettings({ type: "getVisualStatus" })).state === "waiting", "pictures on, people kept");
check(disabled === 0, "the picture engine stays while something uses it");
await askSettings({ type: "update", patch: { inspectVisual: false, personBlur: "off" } });
check(disabled === 1, "and is put away when nothing does");
check((await ask({ type: "getState" }, settings)).blockShortVideo === false, "short videos are off until chosen");
saved = await askSettings({ type: "update", patch: { blockShortVideo: true } });
check(saved.ok && saved.state.blockShortVideo === true && chrome.storage.local.data.state.blockShortVideo === true, "short videos are closed by choice");
check((await askSettings({ type: "unrotPrefsSet", prefs: { timePill: false, nudge: false } })).prefs.timePill === false, "the time pill can be put away");
check((await askSettings({ type: "unrotPrefs" })).prefs.reason === "my evenings back", "the reason is still there");
const placesSaved = await askSettings({ type: "unrotPlacesSet", places: [{ label: "Notes", url: "https://notes.example.org/", icon: "notebook" }] });
check(placesSaved.ok && placesSaved.places[0].label === "Notes", "a place is saved from the settings page");
check((await askSettings({ type: "unrotPlaces" }, page("blocked.html"))).places[0].url === "https://notes.example.org/", "and the closed page reads it");
check((await askSettings({ type: "unrotCalmSet", host: "youtube.com", part: "shorts", on: true })).calm.shorts === true, "a calm page is kept");

check(nativeSent.every((m) => m.op === "link"), "the app is only ever sent the link");
check(nativeSent.every((m) => !JSON.stringify(m).includes("reddit") && !JSON.stringify(m).includes("example")), "never with a host or an address");
check(Object.keys(chrome.storage.local.data).every((key) => ["unrotOwn", "unrotPrefs", "unrotCalm", "unrotPlaces", "hisnDistraction", "state"].includes(key)), "only Unlure's own keys are stored");

// ── The Unlure app answers (a stand-in for SafariWebExtensionHandler and UnlureSafariLink) ──
{
  const HOUR = 3600000;
  const app = { focusUntil: 0, lockUntil: 0, reason: "", since: 0, heard: [] };
  const send = async (message) => {
    app.heard.push(message);
    if (message.op !== "link") return { ok: false, reason: "unknown-op" };
    return { ok: true, focusUntil: app.focusUntil > Date.now() ? app.focusUntil : 0, lockUntil: app.lockUntil,
             ...(app.reason ? { reason: app.reason } : {}), ...(app.since ? { since: app.since } : {}),
             ...(app.licensed === false ? { licensed: false } : {}) };
  };
  const linked = B.unrotHandler(globalThis.chrome);
  const askLinked = (message, sender = page("unrot/popup.html")) =>
    new Promise((resolve) => { if (linked(message, sender, resolve) !== true) resolve(undefined); });
  const storage = chrome.storage.local;

  // Checking in: the app hears a version, site access and a count; Safari keeps what comes back.
  app.reason = "Time for my kids";
  app.since = Date.now() - 20 * 86400000;
  let link = await B.linkApp({ send, storage, access: "some", version: "1.2.0" });
  const said = app.heard.at(-1);
  check(said.op === "link" && said.access === "some" && said.version === "1.2.0" && Number.isInteger(said.walked) && /^\d{4}-\d{2}-\d{2}$/.test(said.day), "the app hears the version, site access, the day and its walk-aways");
  check(Object.keys(said).sort().join() === "access,day,op,v,version,walked", "and nothing else");
  check(link.lockUntil === 0 && link.reason === "Time for my kids", "Safari keeps the app's answers");
  check(storage.data.unrotPrefs.reason === "my evenings back", "a reason written in Safari is the person's own and stays");
  const kept = await askLinked({ type: "unrotDay" }, page("unrot/day.html"));
  check(kept.since === app.since, "the tree counts from the day the app was started");
  storage.data.unrotPrefs = { ...storage.data.unrotPrefs, reason: "" };
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  check(storage.data.unrotPrefs.reason === "Time for my kids", "with none written here, the app's reason is shown");
  app.reason = "Sleep before midnight";
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  check(storage.data.unrotPrefs.reason === "Sleep before midnight", "and follows the app when it changes there");

  // The app's Focus runs in Safari too, with its own end.
  app.focusUntil = Date.now() + HOUR;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  popup = await askLinked({ type: "unrotPopup", tabId: 8 });
  check(popup.focus?.until === app.focusUntil && popup.focus.own !== true, "the popup shows the app's Focus, as the app's");
  check(popup.app.connected === true, "and offers to open Unlure");
  check(storage.data.unrotOwn.focus?.app === true, "Safari's own book closes the sites that pull until then");
  check((await askLinked({ type: "unrotFocusEnd" })).reason === "app-focus", "it is ended in the app, not here");
  app.focusUntil = 0;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  popup = await askLinked({ type: "unrotPopup", tabId: 8, force: true });
  check(storage.data.unrotOwn.focus === null && !popup.focus, "ended in the app, ended in Safari");
  check(popup.app.alone === true, "and the popup is Safari's own again");
  check(app.heard.every((m) => m.op === "link"), "the app was only ever sent the link");

  // The lock: nothing is loosened in Safari either.
  app.lockUntil = Date.now() + 2 * HOUR;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  check((await askLinked({ type: "getState" })).lockUntil === app.lockUntil, "Safari knows the lock");
  const rule = (await askLinked({ type: "unrotDay" }, page("unrot/day.html"))).rules[0]?.id;
  check((await askLinked({ type: "unrotOwnRuleRemove", rule })).reason === "locked", "a rule cannot be removed during the lock");
  check((await askLinked({ type: "unrotFocusEnd" })).reason === "locked", "nor Focus ended early");
  check((await askLinked({ type: "update", patch: { personBlur: "off" } }, settings)).reason === "locked", "nor people shown again");
  check((await askLinked({ type: "update", patch: { personBlur: "female" } }, settings)).ok === true, "covering more is still allowed");
  check((await askLinked({ type: "unrotQuickRule", host: "news.example.org", kind: "limit", minutes: 30, own: true })).ok === true, "and so is a new rule");
  app.lockUntil = 0;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  check((await askLinked({ type: "unrotOwnRuleRemove", rule })).ok === true, "after the lock, rules can be removed again");

  // No Unlimited (the app says so): adult checks stay on, the time tools rest.
  app.licensed = false;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  const resting = await askLinked({ type: "getState" });
  check(resting.unlimited === false && resting.inspectText === true, "without Unlimited the words check stays on");
  check(resting.inspectVisual === (storage.data.state?.inspectVisual === true), "and pictures follow the person's own choice");
  storage.data.state = { ...storage.data.state, blockShortVideo: true };
  check((await askLinked({ type: "getState" })).blockShortVideo === false, "short videos are a time tool and rest");
  check(!G0.chosen(storage.data.state, storage.data.unrotLink), "the short-video gate stays shut");
  check((await askLinked({ type: "unrotQuickRule", host: "news.example.org", kind: "limit", minutes: 30, own: true })).reason === "unlimited", "a new rule waits for Unlimited");
  check((await askLinked({ type: "unrotOpenApp", what: "focus", minutes: 25 })).reason === "unlimited", "so does a Focus started here");
  check((await askLinked({ type: "unrotCalmSet", host: "www.reddit.com", part: "feed", on: true })).reason === "unlimited", "and a calm switch");
  const tabSender = { id: "unrot-safari", url: "https://www.reddit.com/r/all", tab: { id: 7, url: "https://www.reddit.com/r/all" } };
  const restingPage = await askLinked({ type: "unrotPage", url: "https://www.reddit.com/r/all" }, tabSender);
  check(restingPage.ok === true && restingPage.unlimited === false && restingPage.pill === null && restingPage.still === null, "pages get no pill, no calm, no nudge");
  const Own = await import("./worker/own.js");
  check((await Own.askBoth({ op: "decide", url: "https://www.reddit.com/r/all" }, async () => null)).reason === "unlimited", "and no site is paused or closed");
  check((await askLinked({ type: "unrotOpenApp", what: "app" })).ok === true && created.at(-1) === "unrot://home", "Open Unlure still opens the app, where Unlimited is");
  app.licensed = true;
  await B.linkApp({ send, storage, access: "all", version: "1.2.0" });
  check((await askLinked({ type: "getState" })).unlimited === true, "Unlimited back: the tools are back");
  check(G0.chosen(storage.data.state, storage.data.unrotLink), "short videos too");
  check((await Own.askBoth({ op: "decide", url: "https://www.reddit.com/r/all" }, async () => null)).reason !== "unlimited", "and decisions are made again");
  storage.data.state = { ...storage.data.state, blockShortVideo: false };

  // The app gone again: Safari carries on alone.
  const quiet = await B.linkApp({ send: async () => { throw new Error("no handler"); }, storage, access: "all", version: "1.2.0" });
  check(quiet === null && storage.data.unrotLink.lockUntil === 0, "an app that does not answer changes nothing");
}
// Short videos: the gate holds content/short-video.js back until the choice is on, and starts it at once when it is.
const replaced = [];
const styles = [];
const listeners = [];
globalThis.location = { href: "https://www.youtube.com/shorts/abc", hostname: "www.youtube.com", replace: (url) => replaced.push(url) };
globalThis.document = { head: { appendChild: (node) => styles.push(node) }, documentElement: {}, createElement: () => ({}) };
globalThis.addEventListener = (type) => listeners.push(type);
const realInterval = globalThis.setInterval;
globalThis.setInterval = () => 0;
const settle = async () => { for (let i = 0; i < 6; i++) await Promise.resolve(); };
chrome.storage.local.data.state = { ...chrome.storage.local.data.state, blockShortVideo: false };
const before = storageListeners.length;
load("./content/short-video-gate.js");
load("./content/short-video.js");
await settle();
check(typeof globalThis.HisnShortVideoGate === "function" && globalThis.HisnShortVideo.isShortVideo(location.href), "the gate and the matcher are both on the page");
check(replaced.length === 0 && styles.length === 0 && listeners.length === 0, "off: a Short plays, nothing is hidden or watched");
const changed = storageListeners.slice(before);
check(changed.length === 1, "the gate listens for the choice");
chrome.storage.local.data.state = { ...chrome.storage.local.data.state, blockShortVideo: true };
changed[0]({ state: { newValue: { blockShortVideo: true } } }, "local");
await settle();
check(replaced.length === 1 && replaced[0] === "safari-web-extension://unrot/blocked.html?reason=shortvideo", "on: the Short gives way to the closed page at once");
check(styles.length === 1 && listeners.includes("click") && storageListeners.length === before, "the shelves are hidden and the gate stops listening");
const G = globalThis.UnlureShortVideoGate;
check(G.isTikTok("www.tiktok.com") && G.isTikTok("tiktok.com") && !G.isTikTok("nottiktok.com") && !G.isTikTok("tiktok.com.example"), "TikTok, and only TikTok, by its name");
chrome.storage.local.data.state = { ...chrome.storage.local.data.state, blockShortVideo: true };
const tiktok = { hostname: "www.tiktok.com", replace: (url) => tiktok.to = url };
const tiktokGate = G.createGate(chrome, tiktok);
check(await tiktokGate() === true && tiktok.to === "safari-web-extension://unrot/blocked.html?reason=shortvideo", "TikTok is closed as a whole, as Chrome's rule does");
chrome.storage.local.data.state = { blockShortVideo: false };
let opened = false;
G.createGate(chrome, { hostname: "www.youtube.com", replace() {} })().then(() => { opened = true; });
await settle();
check(!opened && !G.chosen({ blockShortVideo: "true" }) && !G.chosen(undefined), "only an explicit choice opens the gate");
globalThis.setInterval = realInterval;

say(`${checks} Unlure Safari extension checks passed`);
