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
const event = () => ({ addListener() {} });
globalThis.chrome = {
  runtime: { id: "unrot-safari", getURL: (path) => `safari-web-extension://unrot/${path}`, onMessage: event(),
             sendNativeMessage: async () => { nativeCalls++; return null; }, connectNative: () => { nativeCalls++; return null; } },
  storage: { local: area(), session: area() },
  tabs: { get: async (id) => tabs[id], query: async (q) => Object.values(tabs).filter((t) => (q?.active ? t.active : true)),
          update: async (id, change) => { updates.push({ id, ...change }); tabs[id] = { ...tabs[id], ...change }; },
          create: async () => ({}), remove: async () => {}, onUpdated: event(), onActivated: event(), onRemoved: event() },
  alarms: { get: async () => null, create() {}, onAlarm: event() },
  i18n: { getUILanguage: () => "en" },
};

const B = await import("./background.js");
const handler = B.unrotHandler(globalThis.chrome);
const page = (name) => ({ id: "unrot-safari", url: `safari-web-extension://unrot/${name}` });
function ask(message, sender) {
  return new Promise((resolve) => { if (handler(message, sender, resolve) !== true) resolve(undefined); });
}

check(globalThis.UNROT_NO_APP === true, "Safari never looks for a Mac app");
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
check((await ask({ type: "unrotOpenApp", what: "breathe" }, page("unrot/popup.html"))).ok === false, "Breathe is a page of this extension here");
check((await ask({ type: "unrotFocusEnd" }, page("unrot/popup.html"))).ok === true, "Focus is ended here");

// Your day, your reason.
check((await ask({ type: "unrotPrefsSet", prefs: { reason: "  my evenings   back " } }, page("unrot/welcome.html"))).prefs.reason === "my evenings back", "the reason is saved, tidied");
const day = await ask({ type: "unrotDay" }, page("unrot/day.html"));
check(day.ok && day.rules.length === 2 && day.reason === "my evenings back" && day.shield.scope === "safari", "Your day reads this browser's book");

check(nativeCalls === 0, "nothing was ever sent towards an app");
check(Object.keys(chrome.storage.local.data).every((key) => ["unrotOwn", "unrotPrefs", "unrotCalm", "unrotPlaces", "hisnDistraction", "state"].includes(key)), "only Unlure's own keys are stored");
say(`${checks} Unlure Safari extension checks passed`);
