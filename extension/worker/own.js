/**
 * Unrot with or without the Mac app.
 *
 * Every question the worker used to put to the app alone (`watch`, `decide`,
 * `site`, `usage`, ...) now goes through `askBoth`: the app is asked as
 * before, this browser's own rule book (lib/own-book.js, kept in
 * chrome.storage.local) is asked too, and `merge` picks the answer. With the
 * app silent the browser's book carries on alone; with the app answering, its
 * rules win and the browser's own rules still hold where the app has none.
 *
 * Only the Unrot build does this. In the Hisn build `askBoth` is the app and
 * nothing else, exactly as before.
 *
 * Privacy is unchanged: a host goes to the app only when the app listed it
 * itself. Time on a site only this browser counts stays in this browser.
 */
import { EDITION } from "../edition.js";
import { cleanBook, handle, isOwnRule, merge } from "../lib/own-book.js";
import { hostOf } from "../lib/distraction.js";

const BOOK_KEY = "unrotOwn";
const SEEN_KEY = "unrotAppSeenAt";
/** After the app stays silent, it is left alone this long: a missing app must not slow every page. */
export const APP_QUIET_MS = 20 * 1000;
const SEEN_EVERY_MS = 10 * 60 * 1000;

const unrot = () => EDITION === "unrot";

let queue = Promise.resolve();
let appOffUntil = 0;
let appUsageHosts = null;     // what the app itself listed for time, from its last watch
let appHosts = null;          // every host the app listed, and whether it asked for all of them
let seenWritten = 0;

/** One question to this browser's own book. Read, answer, write back, one at a time. */
export function askOwn(message, now = Date.now()) {
  const run = queue.then(async () => {
    const stored = await chrome.storage.local.get(BOOK_KEY).catch(() => ({}));
    const before = cleanBook(stored?.[BOOK_KEY]);
    const { book, reply } = handle(before, message, now);
    if (book !== before || !stored?.[BOOK_KEY]) await chrome.storage.local.set({ [BOOK_KEY]: book }).catch(() => {});
    return reply;
  });
  queue = run.catch(() => {});
  return run.catch(() => ({ ok: false, reason: "internal-error" }));
}

async function askApp(message, appAsk, force) {
  // Safari on iPhone and iPad has no Mac app to ask; its background sets this once.
  if (globalThis.UNROT_NO_APP === true) return null;
  if (!force && Date.now() < appOffUntil) return null;
  const reply = await appAsk(message);
  if (reply == null) { appOffUntil = Date.now() + APP_QUIET_MS; return null; }
  appOffUntil = 0;
  if (Date.now() - seenWritten > SEEN_EVERY_MS) {
    seenWritten = Date.now();
    chrome.storage.local.set({ [SEEN_KEY]: seenWritten }).catch(() => {});
  }
  return reply;
}

/** Whether the Mac app has ever answered this browser: decides "not answering" versus "not installed". */
export async function appEverSeen() {
  const stored = await chrome.storage.local.get(SEEN_KEY).catch(() => ({}));
  return Number.isFinite(stored?.[SEEN_KEY]) && stored[SEEN_KEY] > 0;
}

const listed = (host, list) => Array.isArray(list) && list.some((entry) => host === entry || String(host).endsWith(`.${entry}`));

/**
 * `appAsk(message)` is the caller's own way to the app (it resolves to null
 * when the app is silent). `force` asks the app even right after a silence:
 * the popup's Retry.
 */
export async function askBoth(message, appAsk, { force = false } = {}) {
  if (!unrot()) return appAsk(message);
  const op = message?.op;
  switch (op) {
    case "watch": {
      const [app, own] = await Promise.all([askApp(message, appAsk, force), askOwn(message)]);
      const merged = merge("watch", app, own);
      appUsageHosts = merged.app ? merged.appUsageHosts : [];
      appHosts = merged.app ? { all: app.all === true, hosts: [...(app.hosts ?? []), ...(app.usageHosts ?? [])] } : { all: false, hosts: [] };
      return merged;
    }
    case "decide":
    case "site": {
      // Safari on iPhone without Unlimited: the page is left alone (ios/UnrotWebExtension/background.js).
      if (typeof globalThis.UNROT_TOOLS_ON === "function" && await Promise.resolve(globalThis.UNROT_TOOLS_ON()).catch(() => true) === false) {
        return { ok: false, reason: "unlimited" };
      }
      // The app is asked about a host only when it listed that host itself.
      if (appHosts === null) await askBoth({ op: "watch" }, appAsk, { force });
      const host = op === "site" ? message.host : hostOf(message.url);
      const forApp = appHosts.all || listed(host, appHosts.hosts);
      const [app, own] = await Promise.all([forApp ? askApp(message, appAsk, force) : null, askOwn(message)]);
      return merge(op, app, own);
    }
    case "usage": {
      const own = await askOwn(message);
      // The app hears only about hosts it listed itself.
      if (appUsageHosts === null) await askBoth({ op: "watch" }, appAsk);
      if (listed(message.host, appUsageHosts)) await askApp(message, appAsk, false);
      return own;
    }
    case "opened":
    case "snoozed":
    case "answer":
      return isOwnRule(message.rule) ? askOwn(message) : askApp(message, appAsk, force);
    case "walkedAway": {
      // Counted here for "Your day" either way; the app hears of its own rules' walk-aways.
      const own = await askOwn(message);
      if (isOwnRule(message.rule)) return own;
      const app = await askApp(message, appAsk, force);
      return app?.ok === true ? app : own;
    }
    case "addRule": {
      if (message.target === "own") return askOwn(message);
      const app = await askApp(message, appAsk, force);
      return app ?? askOwn(message);
    }
    case "open": {
      const app = await askApp(message, appAsk, force);
      return app ?? askOwn(message);
    }
    case "removeRule":
    case "allowPath":
    case "pauseStyle":
    case "endFocus":
    case "day":
      return askOwn(message);
    default:
      return askApp(message, appAsk, force);
  }
}
