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
 * The Unlure app on the same phone answers once a minute through the
 * extension's own native handler (ios/UnrotWebExtension/SafariWebExtensionHandler.swift,
 * reading the app group; see ios/Unrot/UnlureSafariLink.swift), `op: "link"`.
 * Back come the app's Focus (mirrored into this browser's book with its own
 * end, so the same sites close), the lock's end, the person's reason and start
 * day; to the app go this browser's version, its site access and today's
 * walk-away count, which water the tree. Pages are never asked about: no host,
 * address, title or page text reaches the app, and nothing leaves the phone.
 * Every other question stays in this browser's own book (UNROT_NO_APP).
 */
import { checkedVisualPatch } from "./scanner.js";
import { disableVisualEngine, getVisualStatus } from "./visual/broker.js";
import { createUnrot, MAX_REASON, openRequest } from "./worker/unrot.js";
import { askBoth, askOwn } from "./worker/own.js";
import { distractionMessage, distractionTick, momentReport, startDistraction } from "./worker/distraction.js";

const api = globalThis.browser ?? globalThis.chrome;
const TICK = "unrotTick";

// Questions from the shared worker stay in this browser's own book; the app is reached by the link alone.
globalThis.UNROT_NO_APP = true;
// Without Unlimited no site is paused or closed here (worker/own.js asks before each decision).
if (api?.storage?.local) globalThis.UNROT_TOOLS_ON = () => unlimitedNow(api.storage.local);

// ── The Unlure app on this phone ─────────────────────────────────────────

/** Safari hands every native message to this extension's own handler; the name is only a label. */
const APP = "app.unrot.mobile";
/** The app's pages a popup button may bring forward (UnrotLink in the app). */
export const APP_LINKS = Object.freeze({ app: "unrot://home", breathe: "unrot://breathe", rules: "unrot://home",
  pass: "unrot://home" });
const LINK_KEY = "unrotLink";

/** One question to the app; null when it is not there or does not answer it. */
export async function askPhone(message, send) {
  try {
    const reply = await send(message);
    return reply && typeof reply === "object" && reply.ok === true ? reply : null;
  } catch { return null; }
}

/**
 * The shared worker's questions, answered by this browser's own book as without
 * the app. While the app's Focus runs here, the popup is told the app is there,
 * so it shows that Focus as the app's (no "End") and offers "Open Unlure".
 */
export async function ownAnswer(message, options) {
  const reply = await askBoth(message, async () => null, options);
  return message?.op === "watch" && reply?.focusApp === true ? { ...reply, app: true } : reply;
}

const number = (value) => (Number.isFinite(value) && value > 0 ? value : 0);

/**
 * Checks in with the app: says this browser's version, site access and today's
 * walk-aways; keeps the lock's end, takes the app's start day for the tree and,
 * when the person wrote no reason here (or it is still the app's last one), the
 * app's reason. Null when the app did not answer.
 */
export async function linkApp({ send, storage, access, version, now = Date.now() }) {
  const today = await askOwn({ op: "day" });
  const reply = await askPhone({ op: "link", v: 1, version, access,
    day: today?.day ?? null, walked: Number.isInteger(today?.walked) ? today.walked : 0 }, send);
  if (reply?.ok !== true) return null;
  if (number(reply.since) > 0) await askOwn({ op: "since", at: reply.since });
  await askOwn({ op: "appFocus", until: number(reply.focusUntil) });
  const stored = await storage.get([LINK_KEY, "unrotPrefs"]).catch(() => ({}));
  const before = stored?.[LINK_KEY] ?? {};
  const prefs = stored?.unrotPrefs && typeof stored.unrotPrefs === "object" ? stored.unrotPrefs : {};
  const reason = typeof reply.reason === "string" ? reply.reason.trim().slice(0, MAX_REASON) : "";
  // Unlimited (the app's answer): without it the time tools stand down here; adult checks never do.
  const link = { at: now, lockUntil: number(reply.lockUntil), focusUntil: number(reply.focusUntil), reason,
    licensed: reply.licensed !== false };
  const writes = { [LINK_KEY]: link };
  if (reason && (!prefs.reason || prefs.reason === before.reason)) writes.unrotPrefs = { ...prefs, reason };
  await storage.set(writes);
  return link;
}

/** The lock's end as the app last said it (0: none). */
export async function lockUntil(storage) {
  try { return number((await storage.get(LINK_KEY))?.[LINK_KEY]?.lockUntil); } catch { return 0; }
}

/**
 * Whether Unlimited runs, as the app last said (owner, 15 Dec 2026). Without it
 * the time tools stand down in Safari: limits, pauses, closed sites, Focus, calm
 * pages, short-video hiding. Adult checks (words, pictures, the blockers) stay on
 * whatever the answer. No answer yet, or no app, counts as Unlimited: a missing
 * record must never switch anything off.
 */
export async function unlimitedNow(storage) {
  try { return (await storage.get(LINK_KEY))?.[LINK_KEY]?.licensed !== false; } catch { return true; }
}

/** What needs Unlimited in Safari: starting Focus, adding a rule, calm switches. Reading stays open. */
export function needsUnlimited(message) {
  const type = message?.type;
  if (type === "unrotQuickRule" || type === "unrotCalmSet" || type === "unrotCalmSetMany") return true;
  return type === "unrotOpenApp" && message.what === "focus";
}

/** The page script's answer while Unlimited is off: nothing calm, no pill, no "still need it?". */
export const PAGE_AT_REST = Object.freeze({ ok: true, calm: {}, gray: false, pill: null, nudge: false, still: null, unlimited: false });

/** The app's Focus is running in this browser: it is ended in the app, not here. */
async function appFocusOn() {
  const watch = await askOwn({ op: "watch" });
  return watch?.focusApp === true;
}

/** What a lock refuses: removing a rule, ending Focus early, turning a check off. Adding stays open. */
export function loosens(message) {
  const type = message?.type;
  if (type === "unrotOwnRuleRemove" || type === "unrotFocusEnd") return true;
  if (type !== "update" || !message.patch || typeof message.patch !== "object") return false;
  const patch = message.patch;
  return patch.inspectVisual === false || patch.personBlur === "off" || patch.blockShortVideo === false;
}

/** Whether Safari lets Unlure read every website ("some" when the person chose Ask or a few sites). */
async function siteAccess(browserApi) {
  try {
    const all = await browserApi.permissions?.contains?.({ origins: ["*://*/*"] });
    return all === true ? "all" : "some";
  } catch { return "some"; }
}
/** What the pause and closed pages ask (the same four the desktop worker answers). */
export const MOMENT_MESSAGES = Object.freeze(["distractionInfo", "distractionOpen", "distractionSnooze", "distractionRecheck"]);

/** The settings page: the one page that may change the choices kept in `state`. */
export const SETTINGS_PAGE = "unrot/settings.html";

async function savedState(storage) {
  try { return (await storage.get("state"))?.state ?? {}; } catch { return {}; }
}

/**
 * Adult pictures and videos are checked from the first start, as in Chrome
 * (worker/state.js). Only a choice never made is filled in: a person who turned
 * the check off keeps it off. The shared scanner reads the same `state`.
 */
export async function pictureCheckByDefault(storage) {
  const saved = await savedState(storage);
  if (typeof saved.inspectVisual === "boolean") return false;
  await storage.set({ state: { ...saved, inspectVisual: true } });
  return true;
}

/** What this extension knows of itself in Safari: its checks, and the person's viewing choices. */
export async function safariState(storage) {
  const [saved, lock, unlimited] = await Promise.all([savedState(storage), lockUntil(storage), unlimitedNow(storage)]);
  // Adult checks run with or without Unlimited (owner, 15 Dec); only the time tools wait for it.
  // The app's lock (lockUntil): the worker then refuses removing a rule, as it does on a Mac.
  return { platform: "safari", inspectText: true, inspectVisual: saved.inspectVisual === true, unlimited,
           ...(lock > Date.now() ? { lockUntil: lock } : {}),
           personBlur: saved.personBlur ?? "off", personRegion: saved.personRegion ?? "full",
           personEffect: saved.personEffect ?? "solid", personMedia: saved.personMedia ?? "both",
           blockShortVideo: unlimited && saved.blockShortVideo === true };
}

/**
 * What the settings page may change in Safari: the picture and people choices
 * (checked by the scanner's own rules) and short-video hiding. Nothing else:
 * block lists, words and strictness belong to the app on iPhone and iPad, and
 * this scanner has none of them. Null for anything else.
 */
export function checkedSafariPatch(patch) {
  if (!patch || typeof patch !== "object" || Array.isArray(patch)) return null;
  const { blockShortVideo, ...visual } = patch;
  if ("blockShortVideo" in patch && typeof blockShortVideo !== "boolean") return null;
  const checked = Object.keys(visual).length ? checkedVisualPatch(visual) : {};
  if (!checked || !Object.keys(patch).length) return null;
  return "blockShortVideo" in patch ? { ...checked, blockShortVideo } : checked;
}

/** Saves the choices beside what is already kept, and says what is true now. */
export async function saveChoices(storage, patch, disable = disableVisualEngine) {
  const choices = checkedSafariPatch(patch);
  if (!choices) return { ok: false, reason: "not-here" };
  const next = { ...(await savedState(storage)), ...choices };
  await storage.set({ state: next });
  if (next.inspectVisual !== true && (next.personBlur ?? "off") === "off") await Promise.resolve(disable()).catch(() => {});
  return { ok: true, state: await safariState(storage) };
}

function fromPage(sender, path, runtime) {
  return String(sender?.url ?? "").split(/[?#]/)[0] === runtime.getURL(path);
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
    native: ownAnswer,
    getState: () => safariState(storage),
    tabUrl: async (tabId) => { try { return (await browserApi.tabs.get(tabId))?.url ?? null; } catch { return null; } },
    incognitoAllowed: async () => undefined,
    siteCount: async () => null,
    // The handler ships inside the app, so there is no "app not answering" to report on a phone
    // (and the popup's note for it names the Mac).
    appSeen: async () => false,
    moment: deps.moment ?? momentReport,
    changed: tick,
    goTab: (tabId, path) => Promise.resolve(browserApi.tabs.update(tabId, { url: browserApi.runtime.getURL(path) })).catch(() => {}),
    openPage: (path) => Promise.resolve(browserApi.tabs.create({ url: browserApi.runtime.getURL(path) })).catch(() => {}),
    storage: { get: (key) => storage.get(key), set: (value) => storage.set(value) },
  });
  const moments = deps.moments ?? distractionMessage;
  const now = deps.now ?? (() => Date.now());
  /** "Open Unlure" and "Breathe" from the popup: the app's own link (Safari asks the person first). */
  async function openInApp(message) {
    const request = openRequest(message);
    if (!request) return { ok: false, reason: "bad-what" };
    const url = APP_LINKS[request.what];
    if (!url) return worker.message(message, null, true);          // Focus: this browser's own
    try { await browserApi.tabs.create({ url }); return { ok: true }; } catch { return { ok: false, reason: "no-app" }; }
  }
  return (message, sender, respond) => {
    const type = message?.type;
    if (typeof type !== "string") return false;
    const kind = senderKind(sender, browserApi.runtime);
    if (kind === "none") return false;
    let answer = null;
    if (loosens(message) && kind === "page") {
      // During the app's lock nothing is loosened here either.
      answer = lockUntil(storage).then(async (until) => (until > now() ? { ok: false, reason: "locked" }
        : message.type === "unrotFocusEnd" && await appFocusOn() ? { ok: false, reason: "app-focus" } : null));
      answer = answer.then((locked) => locked ?? new Promise((resolve) => {
        if (!handle(message, sender, resolve)) resolve({ ok: false, reason: "not-here" });
      }));
      Promise.resolve(answer).then(respond, () => respond({ ok: false, reason: "internal-error" }));
      return true;
    }
    return handle(message, sender, respond);
  };

  function handle(message, sender, respond) {
    const type = message.type;
    const kind = senderKind(sender, browserApi.runtime);
    if (needsUnlimited(message) || type === "unrotPage") {
      // Without Unlimited the time tools rest; the popup says so and offers the app.
      unlimitedNow(storage).then((on) => {
        if (on) { if (!route(message, sender, respond, kind)) respond({ ok: false, reason: "not-here" }); return; }
        respond(type === "unrotPage" ? PAGE_AT_REST : { ok: false, reason: "unlimited" });
      }, () => respond({ ok: false, reason: "internal-error" }));
      return true;
    }
    return route(message, sender, respond, kind);
  }

  function route(message, sender, respond, kind) {
    const type = message.type;
    let answer = null;
    if (type === "unrotOpenApp" && kind === "page") answer = openInApp(message);
    else if (type.startsWith("unrot")) answer = worker.message(message, sender, kind === "page");
    else if (kind !== "page") return false;                       // the rest is for Unlure's own pages
    // The popup asks first thing: check in with the app then, so a purchase or a lapse shows at
    // once rather than at the next minute's alarm. Never waits more than a moment for the app.
    else if (type === "getState") answer = Promise.race([checkIn(browserApi), new Promise((resolve) => setTimeout(resolve, 1500))])
      .then(() => safariState(storage));
    else if (MOMENT_MESSAGES.includes(type)) {
      answer = Number.isInteger(sender.tab?.id) ? moments({ type }, sender.tab.id) : Promise.resolve({ ok: false, reason: "no-tab" });
    }
    // Viewing choices and short videos are changed on the settings page only; the popup hears so at once.
    else if (type === "update") {
      answer = fromPage(sender, SETTINGS_PAGE, browserApi.runtime) ? saveChoices(storage, message.patch, deps.disable)
        : Promise.resolve({ ok: false, reason: "not-here" });
    } else if (type === "getVisualStatus") {
      answer = fromPage(sender, SETTINGS_PAGE, browserApi.runtime)
        ? savedState(storage).then((saved) => (deps.visualStatus ?? getVisualStatus)(saved))
        : Promise.resolve({ ok: false, reason: "not-here" });
    } else return false;
    Promise.resolve(answer).then(respond, () => respond({ ok: false, reason: "internal-error" }));
    return true;
  }
}

/** Checks in with the app now; on any failure Safari carries on alone. */
export function checkIn(browserApi) {
  const send = (message) => browserApi.runtime.sendNativeMessage(APP, message);
  return siteAccess(browserApi).then((access) => linkApp({ send, storage: browserApi.storage.local, access,
    version: browserApi.runtime.getManifest?.()?.version ?? "" }))
    // A Focus begun or ended in the app reaches the open tabs at once.
    .then((link) => { if (link) distractionTick().catch(() => {}); return link; }).catch(() => null);
}

if (api?.runtime?.onMessage) {
  pictureCheckByDefault(api.storage.local).catch(() => {});
  api.runtime.onMessage.addListener(unrotHandler(api));
  // The tabs: a pause or a closed page in place of a site, and time for the tab in front.
  startDistraction();
  // Safari may put this page to sleep; the alarm wakes it to count time and re-check open tabs.
  api.alarms?.onAlarm?.addListener((alarm) => {
    if (alarm.name !== TICK) return;
    distractionTick().catch(() => {});
    checkIn(api);
  });
  checkIn(api);
  Promise.resolve(api.alarms?.get?.(TICK)).then((existing) => {
    if (!existing) api.alarms?.create?.(TICK, { periodInMinutes: 1 });
  }).catch(() => {});
}
