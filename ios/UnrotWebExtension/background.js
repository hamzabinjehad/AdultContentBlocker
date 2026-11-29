/**
 * Unrot in Safari on iPhone and iPad.
 *
 * Two things run here. The scanner (scanner.js, the same file Hisn's Safari
 * extension uses) checks the words and pictures of a page. Unrot's own half
 * is the browser's rule book: limits, a pause before a site, closed until
 * tomorrow, Focus, time per site, calm pages. It is the same code the desktop
 * extension runs when the Mac app is not there (extension/lib/own-book.js,
 * worker/own.js, worker/unrot.js, worker/distraction.js), copied into the
 * build by ios/prepare_web_extension.py and never forked.
 *
 * There is no Mac app to ask from a phone, so nothing here ever opens a
 * native message: UNROT_NO_APP keeps every question inside this browser.
 * Nothing is sent anywhere. The book holds hosts, whole seconds and counts in
 * this extension's own storage; never an address, a title or a page's text.
 */
import "./scanner.js";
import { createUnrot } from "./worker/unrot.js";
import { askBoth } from "./worker/own.js";
import { distractionMessage, distractionTick, momentReport, startDistraction } from "./worker/distraction.js";

globalThis.UNROT_NO_APP = true;

const api = globalThis.browser ?? globalThis.chrome;
const TICK = "unrotTick";
/** What the pause and closed pages ask (the same four the desktop worker answers). */
export const MOMENT_MESSAGES = Object.freeze(["distractionInfo", "distractionOpen", "distractionSnooze", "distractionRecheck"]);

/** What this extension knows of itself in Safari: its checks, and the person's viewing choices. */
export async function safariState(storage) {
  let saved = {};
  try { saved = (await storage.get("state"))?.state ?? {}; } catch { /* defaults */ }
  return { platform: "safari", inspectText: true, inspectVisual: saved.inspectVisual === true,
           personBlur: saved.personBlur ?? "off", personRegion: saved.personRegion ?? "full",
           personEffect: saved.personEffect ?? "solid", personMedia: saved.personMedia ?? "both" };
}

/** Only this extension's own pages are trusted; a tab's script may ask about its own host only. */
export function senderKind(sender, runtime) {
  if (!runtime?.id || sender?.id !== runtime.id) return "none";
  const url = typeof sender.url === "string" ? sender.url : "";
  return url.startsWith(runtime.getURL("")) ? "page" : /^https?:/i.test(url) ? "tab" : "none";
}

export function unrotHandler(browserApi, deps = {}) {
  const storage = browserApi.storage.local;
  const tick = deps.tick ?? (() => distractionTick().catch(() => {}));
  const worker = createUnrot({
    native: (message, options) => askBoth(message, async () => null, options),
    getState: () => safariState(storage),
    tabUrl: async (tabId) => { try { return (await browserApi.tabs.get(tabId))?.url ?? null; } catch { return null; } },
    incognitoAllowed: async () => undefined,
    siteCount: async () => null,
    appSeen: async () => false,
    moment: deps.moment ?? momentReport,
    changed: tick,
    goTab: (tabId, path) => Promise.resolve(browserApi.tabs.update(tabId, { url: browserApi.runtime.getURL(path) })).catch(() => {}),
    openPage: (path) => Promise.resolve(browserApi.tabs.create({ url: browserApi.runtime.getURL(path) })).catch(() => {}),
    storage: { get: (key) => storage.get(key), set: (value) => storage.set(value) },
  });
  const moments = deps.moments ?? distractionMessage;
  return (message, sender, respond) => {
    const type = message?.type;
    if (typeof type !== "string") return false;
    const kind = senderKind(sender, browserApi.runtime);
    if (kind === "none") return false;
    let answer = null;
    if (type.startsWith("unrot")) answer = worker.message(message, sender, kind === "page");
    else if (kind !== "page") return false;                       // the rest is for Unlure's own pages
    else if (type === "getState") answer = safariState(storage);
    else if (MOMENT_MESSAGES.includes(type)) {
      answer = Number.isInteger(sender.tab?.id) ? moments({ type }, sender.tab.id) : Promise.resolve({ ok: false, reason: "no-tab" });
    }
    // The desktop popup also asks these; here the settings page owns them, so say so at once.
    else if (type === "update" || (type === "getVisualStatus" && !String(sender.url).split(/[?#]/)[0].endsWith("/options.html"))) {
      answer = Promise.resolve({ ok: false, reason: "not-here" });
    } else return false;
    Promise.resolve(answer).then(respond, () => respond({ ok: false, reason: "internal-error" }));
    return true;
  };
}

if (api?.runtime?.onMessage) {
  api.runtime.onMessage.addListener(unrotHandler(api));
  // The tabs: a pause or a closed page in place of a site, and time for the tab in front.
  startDistraction();
  // Safari may put this page to sleep; the alarm wakes it to count time and re-check open tabs.
  api.alarms?.onAlarm?.addListener((alarm) => { if (alarm.name === TICK) distractionTick().catch(() => {}); });
  Promise.resolve(api.alarms?.get?.(TICK)).then((existing) => {
    if (!existing) api.alarms?.create?.(TICK, { periodInMinutes: 1 });
  }).catch(() => {});
}
