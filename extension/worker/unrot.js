/**
 * Unrot's half of the worker: what its popup, pages and in-page script ask.
 * Shared code stays edition-neutral; nothing here runs in the Hisn build.
 * See unrot/README.md for the message contract.
 *
 * The adult layers are never decided here. This file reads them (getState)
 * to say how they are doing, and asks the Mac app about time, rules and
 * Focus. A failure on the app's side only ever means "no time shown"; it
 * never changes what is blocked.
 *
 * Privacy: the app is asked about a host only when it listed that host itself
 * (a rule site, or one it already calls distracting, from `op: "watch"`).
 * Ordinary browsing never crosses the channel.
 */
import { EDITION } from "../edition.js";
import { startUnrotPage } from "./unrot-page.js";
import { getState } from "./state.js";
import { describeEnforcement } from "../lib/status.js";
import { restrictionsActive } from "../lib/settings.js";
import { canonicalHost, RULE_DOWNLOADED_BASE } from "../lib/policy.js";
import { RULE_DOWNLOADED_KEYWORDS_BASE } from "../lib/generation.js";
import { hostOf, usageHost, watched } from "../lib/distraction.js";
import { createLink } from "../lib/native-link.js";
import { distractionTick, momentReport } from "./distraction.js";
import { appEverSeen, askBoth } from "./own.js";

export const isUnrot = () => EDITION === "unrot";

const NATIVE_HOST = "app.hisn.bridge";
/** The popup waits for these; a silent app must not hold it. */
export const NATIVE_TIMEOUT_MS = 2500;
/** Pages ask on every load and tab switch; the app is asked at most this often per host. */
export const SITE_FRESH_MS = 20 * 1000;
export const WATCH_FRESH_MS = 20 * 1000;

export const CALM_PARTS = Object.freeze(["feed", "shorts", "suggestions", "autoplay", "comments", "gray"]);
export const QUICK_KINDS = Object.freeze(["limit", "wait", "feeds", "closed"]);
/** A limit made from the popup: whole minutes a day. */
export const QUICK_LIMIT_MINUTES = Object.freeze({ min: 5, max: 600 });
/** Unrot's objects (unrot/icons/*.webp). A place's icon must be one of them. */
export const OBJECTS = Object.freeze(["bolt", "book", "dial", "eye", "globe", "hourglass", "lock", "medal", "moon",
  "notebook", "pause", "people", "phone", "rocket", "shield", "sprout", "target", "watch"]);
export const MAX_PLACES = 3;
export const MAX_LABEL = 40;
export const DEFAULT_PLACES = Object.freeze([{ label: "New tab", url: "chrome://newtab", icon: "rocket" }]);
export const DEFAULT_PREFS = Object.freeze({ timePill: true, nudge: true, still: true, reason: "" });
/** Minutes on a pulling site, in one visit, before "Still need it?" is asked. */
export const STILL_MINUTES = 10;
/** A whole preset of calm parts, set in one go: the popup's Off, Light, Calm and Bare. */
export const CALM_PRESETS = Object.freeze({
  off: [], light: ["shorts", "autoplay"], calm: ["feed", "shorts", "suggestions"],
  bare: ["feed", "shorts", "suggestions", "autoplay", "comments", "gray"],
});
/** The person's own reason, shown on a closed page: one line. */
export const MAX_REASON = 140;

/** What the extension may ask the app to bring forward (`op: "open"`). */
export const OPEN_WHATS = Object.freeze(["app", "focus", "breathe", "rules", "pass"]);
export const FOCUS_MINUTES = Object.freeze({ min: 5, max: 240 });

/** Only what the in-page script needs: read-only, its own host. */
const UNTRUSTED = new Set(["unrotPage", "unrotLeave", "unrotBreathe"]);

// ── Validation (pure) ────────────────────────────────────────────────────

/** A bare host from either a host or an address; null when it is neither. */
export function validHost(raw) {
  if (typeof raw !== "string" || raw.length > 300) return null;
  const host = canonicalHost(raw);
  return host && host.length <= 253 && /^[a-z0-9.-]+$/.test(host) && host.includes(".") ? host : null;
}

/** One place, cleaned, or null. Only web pages and the new tab page. */
export function cleanPlace(place) {
  if (!place || typeof place !== "object") return null;
  const label = typeof place.label === "string" ? place.label.trim() : "";
  if (!label || label.length > MAX_LABEL) return null;
  const url = typeof place.url === "string" ? place.url.trim() : "";
  const web = /^https?:\/\/[^\s/?#]+[^\s]*$/i.test(url) && hostOf(url) && url.length <= 2048;
  if (!web && url !== "chrome://newtab") return null;
  if (!OBJECTS.includes(place.icon)) return null;
  return { label, url, icon: place.icon };
}

/** The whole list, or null when any entry is wrong: a bad list is refused, not trimmed. */
export function cleanPlaces(places) {
  if (!Array.isArray(places) || places.length > MAX_PLACES) return null;
  const cleaned = places.map(cleanPlace);
  return cleaned.every(Boolean) ? cleaned : null;
}

export function cleanPrefs(prefs) {
  if (!prefs || typeof prefs !== "object" || Array.isArray(prefs)) return null;
  const keys = Object.keys(prefs);
  if (!keys.length || keys.some((key) => !(key in DEFAULT_PREFS))) return null;
  if (keys.some((key) => typeof prefs[key] !== typeof DEFAULT_PREFS[key])) return null;
  if (typeof prefs.reason === "string") {
    const reason = prefs.reason.replace(/\s+/g, " ").trim();
    if (reason.length > MAX_REASON) return null;
    return { ...prefs, reason };
  }
  return prefs;
}

/** One host's calm switches, every part present. */
export function calmFor(all, host) {
  const saved = (all && typeof all === "object" ? all[host] : null) || {};
  return Object.fromEntries(CALM_PARTS.map((part) => [part, saved[part] === true]));
}

/** The `open` request for the app, or null. Focus needs whole minutes in range. */
export function openRequest(msg) {
  if (!OPEN_WHATS.includes(msg?.what)) return null;
  if (msg.what !== "focus") return { op: "open", what: msg.what };
  const minutes = msg.minutes;
  if (!Number.isInteger(minutes) || minutes < FOCUS_MINUTES.min || minutes > FOCUS_MINUTES.max) return null;
  return { op: "open", what: "focus", minutes };
}

// ── Replies from the app (pure) ──────────────────────────────────────────

function finite(value, min = 0) {
  return Number.isFinite(value) && value >= min ? value : null;
}

/** The `site` reply, shaped and bounded. Null when it is not a usable answer. */
export function siteFromReply(reply) {
  if (!reply || reply.ok !== true) return null;
  let rule = null;
  if (reply.rule && typeof reply.rule === "object") {
    const limit = finite(reply.rule.limitSeconds, 1);
    rule = { id: String(reply.rule.id ?? "").slice(0, 80), name: String(reply.rule.name ?? "").slice(0, 80),
             kind: typeof reply.rule.kind === "string" ? reply.rule.kind.slice(0, 20) : "",
             ...(limit != null ? { limitSeconds: Math.round(limit) } : {}),
             ...(finite(reply.rule.until, 1) != null ? { until: reply.rule.until } : {}),
             ...(["breath", "type", "wait"].includes(reply.rule.style) ? { style: reply.rule.style } : {}),
             ...(Array.isArray(reply.rule.allow) ? { allow: reply.rule.allow.filter((p) => typeof p === "string" && /^\/[a-z0-9_\/-]{1,124}$/.test(p)).slice(0, 8) } : {}) };
  }
  const today = finite(reply.todaySeconds);
  // `local` marks an answer from this browser's own rule book (lib/own-book.js), not the app.
  return { todaySeconds: today == null ? null : Math.round(today), distracting: reply.distracting === true || !!rule,
           rule, walkedAway: Math.round(finite(reply.walkedAway) ?? 0), ...(reply.local === true ? { local: true } : {}) };
}

export function focusFrom(siteReply, watch, now) {
  const f = siteReply?.focus;
  if (f && typeof f === "object" && finite(f.until) && f.until > now) {
    return { title: typeof f.title === "string" && f.title.trim() ? f.title.slice(0, 120) : null, until: f.until };
  }
  if (finite(watch?.focusUntil) && watch.focusUntil > now) return { title: null, until: watch.focusUntil };
  return null;
}

/** The running Focus, and whether this browser started it itself (then it can be ended here). */
function focusWithOwner(siteReply, watch, now) {
  const focus = focusFrom(siteReply, watch, now);
  if (!focus) return null;
  return siteReply?.local === true || watch?.app === false ? { ...focus, own: true } : focus;
}

/** The adult layers, as the popup's header and checks describe them. */
export function shieldFrom(state, sites) {
  // In Safari on iPhone and iPad this extension checks the words and pictures of a page; adult
  // sites themselves are closed by the Unrot app's content blockers, which it cannot see from here.
  if (state?.platform === "safari") {
    return { on: true, status: "applied", scope: "safari", sites: null, words: state.inspectText !== false, pictures: state.inspectVisual === true };
  }
  const enforcement = describeEnforcement(state);
  const on = enforcement.status === "applied" && state.siteAccess !== false;
  return {
    on,
    status: state.siteAccess === false ? "limited" : enforcement.status,
    sites: Number.isFinite(sites) && sites > 0 ? sites : null,
    words: state.inspectText !== false || state.failClosed === true || restrictionsActive(state),
    pictures: state.inspectVisual === true,
  };
}

// ── The handler, with every browser and app call handed in ───────────────

/**
 * deps: { native(message) → reply|null, getState(), storage: {get(keys), set(obj)},
 *         tabUrl(tabId) → url|null, incognitoAllowed() → bool|undefined,
 *         siteCount(state) → number|null, now() }
 */
export function createUnrot(deps) {
  const now = deps.now ?? (() => Date.now());
  let watchCache = null;            // { at, ok, reply }
  const siteCache = new Map();      // host → { at, ok, reply }

  async function watchReply(force = false) {
    if (!force && watchCache && now() - watchCache.at < WATCH_FRESH_MS) return watchCache;
    const reply = await deps.native({ op: "watch" }, { force });
    const ok = reply?.ok === true && Array.isArray(reply.hosts);
    watchCache = { at: now(), ok, reply: ok ? reply : null };
    return watchCache;
  }

  /** The app's answer for one listed host; null for a host the app did not list. */
  async function siteReply(host, watch, force = false) {
    const listed = usageHost(host, watch.reply) || (watched(host, watch.reply) ? host : null);
    if (!listed) return { listed: false, ok: true, reply: null };
    const cached = siteCache.get(listed);
    if (!force && cached && now() - cached.at < SITE_FRESH_MS) return { listed: true, ...cached };
    const reply = await deps.native({ op: "site", host: listed });
    const entry = { at: now(), ok: reply?.ok === true, reply: reply?.ok === true ? reply : null };
    siteCache.set(listed, entry);
    if (siteCache.size > 64) siteCache.delete(siteCache.keys().next().value);
    return { listed: true, ...entry };
  }

  async function stored(key, fallback) {
    try {
      const got = await deps.storage.get(key);
      return got?.[key] ?? fallback;
    } catch { return fallback; }
  }

  async function popup(msg) {
    const state = await deps.getState();
    const tabId = Number.isInteger(msg.tabId) ? msg.tabId : null;
    const url = tabId == null ? null : await deps.tabUrl(tabId);
    const host = hostOf(url);
    const [sites, allowedPrivate, calmAll] = await Promise.all([
      deps.siteCount(state).catch(() => null), deps.incognitoAllowed(), stored("unrotCalm", {})]);
    const shield = shieldFrom(state, sites);
    const needs = [];

    const watch = await watchReply(true);
    // `app: false` on the watch means this browser's own rule book answered alone.
    const alone = watch.ok && watch.reply.app === false;
    let connected = watch.ok && !alone;
    let site = null;
    let fromSite = null;
    if (host) {
      site = { todaySeconds: null, distracting: false, rule: null, walkedAway: 0 };
      if (watch.ok) {
        const answer = await siteReply(host, watch, true);
        if (answer.listed && !answer.ok && !alone) connected = false;
        if (answer.listed) {
          site.distracting = true;
          const shaped = siteFromReply(answer.reply);
          if (shaped) { site = shaped; fromSite = answer.reply; }
        }
      }
    }
    // A browser that never had the app is not missing it: only an app that used to answer "needs you".
    if (!connected && (!alone || (await deps.appSeen?.().catch(() => false)) === true)) needs.push({ kind: "app" });
    if (allowedPrivate === false) needs.push({ kind: "private" });
    // How long this browser has kept its own book: the plant in the popup grows with real days.
    const kept = watch.ok ? await Promise.resolve(deps.native({ op: "day" })).catch(() => null) : null;

    return {
      ok: true,
      shield,
      app: { connected, alone, checkedAt: watch.at },
      needs,
      tab: { url: url ?? null, host: host ?? null, hidden: null },
      site,
      focus: connected || alone ? focusWithOwner(fromSite, watch.reply, now()) : null,
      life: { days: Number.isInteger(kept?.days) && kept.days >= 0 ? kept.days : 0,
              since: Number.isFinite(kept?.since) && kept.since > 0 ? kept.since : null },
      // true, false, or null where the browser cannot say (Safari): the ring's third switch.
      privateWindows: typeof allowedPrivate === "boolean" ? allowedPrivate : null,
      calm: host ? calmFor(calmAll, host) : null,
      people: { personBlur: state.personBlur ?? "off", personRegion: state.personRegion ?? "full",
                personEffect: state.personEffect ?? "solid", personMedia: state.personMedia ?? "both" },
    };
  }

  async function quickRule(msg) {
    const host = validHost(msg.host);
    if (!host) return { ok: false, reason: "bad-host" };
    if (!QUICK_KINDS.includes(msg.kind)) return { ok: false, reason: "bad-kind" };
    const request = { op: "addRule", host, kind: msg.kind };
    if (msg.minutes != null) {
      if (msg.kind !== "limit" || !Number.isInteger(msg.minutes) || msg.minutes < QUICK_LIMIT_MINUTES.min
          || msg.minutes > QUICK_LIMIT_MINUTES.max) return { ok: false, reason: "bad-minutes" };
      request.minutes = msg.minutes;
    }
    // `own: true` keeps the rule in this browser even when the app is there.
    if (msg.own === true) request.target = "own";
    const reply = await deps.native(request);
    if (reply?.ok !== true) {
      return { ok: false, reason: reply == null ? "no-app" : typeof reply.reason === "string" ? reply.reason.slice(0, 40) : "refused" };
    }
    siteCache.clear();
    watchCache = null;
    await deps.changed?.();
    return { ok: true, ...(reply.queued === false ? { now: true } : {}) };
  }

  async function calmSet(msg) {
    const host = validHost(msg.host);
    if (!host) return { ok: false, reason: "bad-host" };
    if (!CALM_PARTS.includes(msg.part)) return { ok: false, reason: "bad-part" };
    if (typeof msg.on !== "boolean") return { ok: false, reason: "bad-value" };
    const all = { ...(await stored("unrotCalm", {})) };
    const next = { ...calmFor(all, host), [msg.part]: msg.on };
    if (Object.values(next).some(Boolean)) all[host] = next;
    else delete all[host];
    await deps.storage.set({ unrotCalm: all });
    return { ok: true, calm: calmFor(all, host) };
  }

  /** Several calm parts at once: a preset, or Undo putting the last state back. */
  async function calmSetMany(msg) {
    const host = validHost(msg.host);
    if (!host) return { ok: false, reason: "bad-host" };
    const parts = msg.parts;
    if (!parts || typeof parts !== "object" || Array.isArray(parts)) return { ok: false, reason: "bad-parts" };
    const entries = Object.entries(parts);
    if (!entries.length || entries.some(([part, on]) => !CALM_PARTS.includes(part) || typeof on !== "boolean")) {
      return { ok: false, reason: "bad-parts" };
    }
    const all = { ...(await stored("unrotCalm", {})) };
    const next = { ...calmFor(all, host), ...Object.fromEntries(entries) };
    if (Object.values(next).some(Boolean)) all[host] = next;
    else delete all[host];
    await deps.storage.set({ unrotCalm: all });
    return { ok: true, calm: calmFor(all, host) };
  }

  /** A page of a closed site left open, or closed again. Opening one is loosening: never during a lock. */
  async function allowPath(msg) {
    if (typeof msg.rule !== "string" || !msg.rule.startsWith("own:") || msg.rule.length > 40) return { ok: false, reason: "bad-rule" };
    if (typeof msg.on !== "boolean" || typeof msg.path !== "string" || msg.path.length > 130) return { ok: false, reason: "bad-path" };
    if (msg.on && restrictionsActive(await deps.getState())) return { ok: false, reason: "locked" };
    const reply = await deps.native({ op: "allowPath", rule: msg.rule, path: msg.path, on: msg.on });
    if (reply?.ok !== true) return { ok: false, reason: typeof reply?.reason === "string" ? reply.reason.slice(0, 40) : "refused" };
    siteCache.clear();
    watchCache = null;
    await deps.changed?.();
    return { ok: true, allow: reply.allow };
  }

  /** How a pause of this browser's own asks: the breath, a typed line, or a plain wait. */
  async function pauseStyle(msg) {
    if (typeof msg.rule !== "string" || !msg.rule.startsWith("own:") || msg.rule.length > 40) return { ok: false, reason: "bad-rule" };
    if (!["breath", "type", "wait"].includes(msg.style)) return { ok: false, reason: "bad-style" };
    const reply = await deps.native({ op: "pauseStyle", rule: msg.rule, style: msg.style });
    if (reply?.ok !== true) return { ok: false, reason: typeof reply?.reason === "string" ? reply.reason.slice(0, 40) : "refused" };
    siteCache.clear();
    await deps.changed?.();
    return { ok: true, style: reply.style };
  }

  async function page(msg, sender, trusted) {
    const host = hostOf(msg.url);
    if (!host) return { ok: false, reason: "bad-url" };
    if (!trusted) {
      // A page asks about itself only.
      const own = hostOf(sender?.url) ?? hostOf(sender?.tab?.url);
      if (own !== host) return { ok: false, reason: "not-own-host" };
    }
    const [calmAll, prefs] = await Promise.all([stored("unrotCalm", {}), stored("unrotPrefs", DEFAULT_PREFS)]);
    const calm = calmFor(calmAll, host);
    let pill = null;
    let pulls = false;
    const wantPill = (prefs?.timePill ?? true) === true;
    const wantStill = (prefs?.still ?? true) === true;
    if (wantPill || wantStill) {
      const watch = await watchReply();
      if (watch.ok) {
        const answer = await siteReply(host, watch);
        const site = siteFromReply(answer.reply);
        const limit = site?.rule?.limitSeconds;
        pulls = site?.distracting === true;
        if (wantPill && site && limit && site.todaySeconds != null) {
          pill = { leftSeconds: Math.max(0, limit - site.todaySeconds), limitSeconds: limit };
        }
      }
    }
    // "Still need it?" once a visit, on a site that pulls, after this many minutes.
    return { ok: true, calm, gray: calm.gray, pill, nudge: (prefs?.nudge ?? true) === true,
             still: wantStill && pulls ? STILL_MINUTES : null };
  }

  /** Focus, Breathe, the rules or the pass, in the app. The app does the
   *  thing itself, through its own buttons' path; this only asks. */
  async function openApp(msg) {
    const request = openRequest(msg);
    if (!request) return { ok: false, reason: "bad-what" };
    const reply = await deps.native(request);
    if (reply?.ok !== true) {
      return { ok: false, reason: reply == null ? "no-app" : typeof reply.reason === "string" ? reply.reason.slice(0, 40) : "refused" };
    }
    // A Focus changes what every page is told: ask again next time.
    siteCache.clear();
    watchCache = null;
    await deps.changed?.();
    return { ok: true, ...(reply.local === true ? { local: true } : {}) };
  }

  /** A rule of this browser's own, removed. Never during a commitment: that would be a way around it. */
  async function ownRuleRemove(msg) {
    if (typeof msg.rule !== "string" || msg.rule.length > 40) return { ok: false, reason: "bad-rule" };
    if (restrictionsActive(await deps.getState())) return { ok: false, reason: "locked" };
    const reply = await deps.native({ op: "removeRule", rule: msg.rule });
    if (reply?.ok !== true) return { ok: false, reason: reply?.reason ?? "refused" };
    siteCache.clear();
    watchCache = null;
    await deps.changed?.();
    return { ok: true };
  }

  /** A Focus this browser started itself, ended early. The app's Focus is ended in the app. */
  async function focusEnd() {
    const reply = await deps.native({ op: "endFocus" });
    siteCache.clear();
    watchCache = null;
    await deps.changed?.();
    return reply?.ok === true ? { ok: true } : { ok: false, reason: "refused" };
  }

  /**
   * Today: what this browser counted itself, and the forest. The forest is the
   * Mac app's when it answers `forest` (read only; nothing is sent to it but
   * the question); otherwise the page draws this browser's own kept days.
   */
  async function day() {
    const [reply, state, prefs, watch] = await Promise.all([deps.native({ op: "day" }), deps.getState(),
      stored("unrotPrefs", {}), watchReply()]);
    if (reply?.ok !== true) return { ok: false, reason: "unavailable" };
    const connected = watch.ok && watch.reply.app !== false;
    const forest = connected ? await Promise.resolve(deps.native({ op: "forest" })).catch(() => null) : null;
    return { ...reply, shield: shieldFrom(state, null), reason: cleanPrefs(prefs)?.reason ?? "",
             app: { connected }, forest: forest?.ok === true ? forest : null };
  }

  /**
   * The time pill's two buttons, from a page's own script. Each acts only on
   * the tab that asked: leave this site (a walk-away, naming nothing, and the
   * tab goes to Your day), or open Breathe beside it.
   */
  async function leave(sender) {
    const tabId = sender?.tab?.id;
    if (!Number.isInteger(tabId) || typeof deps.goTab !== "function") return { ok: false, reason: "no-tab" };
    await Promise.resolve(deps.native({ op: "walkedAway" })).catch(() => null);
    await deps.goTab(tabId, "unrot/day.html");
    return { ok: true };
  }

  async function breatheHere(sender) {
    if (!Number.isInteger(sender?.tab?.id) || typeof deps.openPage !== "function") return { ok: false, reason: "no-tab" };
    await deps.openPage("unrot/breathe.html?go");
    return { ok: true };
  }

  /** The block page's way out was taken: one walk-away, naming nothing. */
  async function walkAway() {
    const reply = await deps.native({ op: "walkedAway" });
    return reply?.ok === true ? { ok: true } : { ok: false, reason: reply == null ? "no-app" : "refused" };
  }

  async function moment(msg, sender) {
    const tabId = sender?.tab?.id;
    if (!Number.isInteger(tabId)) return { ok: false, reason: "no-tab" };
    if (typeof deps.moment !== "function") return { ok: false, reason: "unavailable" };
    siteCache.clear();
    return deps.moment({ action: msg.action, answer: msg.answer }, tabId);
  }

  async function message(msg, sender, trusted) {
    const type = msg?.type;
    if (typeof type !== "string") return { ok: false, reason: "unknown-message" };
    if (!trusted && !UNTRUSTED.has(type)) return { ok: false, reason: "forbidden-sender" };
    try {
      switch (type) {
        case "unrotPopup": return await popup(msg);
        case "unrotQuickRule": return await quickRule(msg);
        case "unrotCalmSet": return await calmSet(msg);
        case "unrotCalmSetMany": return await calmSetMany(msg);
        case "unrotAllowPath": return await allowPath(msg);
        case "unrotPauseStyle": return await pauseStyle(msg);
        case "unrotPlaces": {
          const places = cleanPlaces(await stored("unrotPlaces", DEFAULT_PLACES));
          return { ok: true, places: places ?? DEFAULT_PLACES.map((p) => ({ ...p })) };
        }
        case "unrotPlacesSet": {
          const places = cleanPlaces(msg.places);
          if (!places) return { ok: false, reason: "bad-places" };
          await deps.storage.set({ unrotPlaces: places });
          return { ok: true, places };
        }
        case "unrotPrefs": {
          const saved = await stored("unrotPrefs", {});
          return { ok: true, prefs: { ...DEFAULT_PREFS, ...(cleanPrefs(saved) ?? {}) } };
        }
        case "unrotPrefsSet": {
          const patch = cleanPrefs(msg.prefs);
          if (!patch) return { ok: false, reason: "bad-prefs" };
          const prefs = { ...DEFAULT_PREFS, ...(cleanPrefs(await stored("unrotPrefs", {})) ?? {}), ...patch };
          await deps.storage.set({ unrotPrefs: prefs });
          return { ok: true, prefs };
        }
        case "unrotPage": return await page(msg, sender, trusted);
        case "unrotOpenApp": return await openApp(msg);
        case "unrotWalkAway": return await walkAway();
        case "unrotLeave": return await leave(sender);
        case "unrotBreathe": return await breatheHere(sender);
        case "unrotOwnRuleRemove": return await ownRuleRemove(msg);
        case "unrotFocusEnd": return await focusEnd();
        case "unrotDay": return await day();
        case "unrotMoment": return await moment(msg, sender);
        default: return { ok: false, reason: "unknown-message" };
      }
    } catch {
      return { ok: false, reason: "internal-error" };
    }
  }

  return { message };
}

// ── The browser's side ───────────────────────────────────────────────────

let link = null;
function nativeLink() {
  link ??= createLink({
    connect: () => (typeof chrome.runtime.connectNative === "function" ? chrome.runtime.connectNative(NATIVE_HOST) : null),
    send: (message) => chrome.runtime.sendNativeMessage(NATIVE_HOST, message),
  });
  return link;
}

async function nativeApp(message) {
  try {
    return await nativeLink().ask({ type: "distraction", ...message }, NATIVE_TIMEOUT_MS);
  } catch {
    return null;
  }
}

/** The app and this browser's own rule book together (worker/own.js). `force` is the popup's Retry. */
const native = (message, options) => askBoth(message, nativeApp, options);

function incognitoAllowed() {
  return new Promise((resolve) => {
    try {
      if (typeof chrome.extension?.isAllowedIncognitoAccess !== "function") { resolve(undefined); return; }
      const timer = setTimeout(() => resolve(undefined), 1000);
      chrome.extension.isAllowedIncognitoAccess((allowed) => { clearTimeout(timer); resolve(!!allowed); });
    } catch { resolve(undefined); }
  });
}

async function tabUrl(tabId) {
  try {
    const tab = await chrome.tabs.get(tabId);
    return typeof tab?.url === "string" ? tab.url : null;
  } catch { return null; }
}

/**
 * How many adult sites the list holds: the bundled list's domains, or the
 * downloaded generation's when that is larger. Counted once per browser
 * session (the bundled file is large) and kept in session storage.
 */
async function siteCount(state) {
  const version = chrome.runtime.getManifest?.().version ?? "";
  const key = "unrotSiteCount";
  const cached = (await chrome.storage.session?.get(key).catch(() => ({})))?.[key];
  let bundled = cached?.version === version ? cached.bundled : null;
  let downloaded = cached?.listVersion === state.listVersion ? cached.downloaded : null;
  const count = (rules) => rules.reduce((n, rule) => n + (rule?.condition?.requestDomains?.length ?? 0), 0);
  if (bundled == null) {
    const res = await fetch(chrome.runtime.getURL("rules/dnr_block_rules.json"));
    bundled = count(await res.json());
  }
  if (downloaded == null) {
    downloaded = 0;
    if (state.rulesApplied) {
      const rules = await chrome.declarativeNetRequest.getDynamicRules();
      downloaded = count(rules.filter((r) => r.id >= RULE_DOWNLOADED_BASE && r.id < RULE_DOWNLOADED_KEYWORDS_BASE));
    }
  }
  await chrome.storage.session?.set({ [key]: { version, bundled, listVersion: state.listVersion, downloaded } }).catch(() => {});
  return Math.max(bundled, downloaded);
}

let handler = null;
function browserHandler() {
  handler ??= createUnrot({
    native, getState, tabUrl, incognitoAllowed, siteCount, moment: momentReport, appSeen: appEverSeen,
    // A new rule or a Focus must reach the tabs that are already open, not only the next page.
    changed: () => distractionTick().catch(() => {}),
    goTab: (tabId, path) => chrome.tabs.update(tabId, { url: chrome.runtime.getURL(path) }).catch(() => {}),
    openPage: (path) => chrome.tabs.create({ url: chrome.runtime.getURL(path) }).catch(() => {}),
    storage: { get: (key) => chrome.storage.local.get(key), set: (value) => chrome.storage.local.set(value) },
  });
  return handler;
}

/** Wire listeners. Called once per worker start, in both builds. */
export function startUnrot() {
  if (!isUnrot()) return;
  startUnrotPage().catch(() => {});
  // The first run, once: what already works, and the two things only the person can give.
  chrome.runtime.onInstalled?.addListener((details) => {
    if (details?.reason !== "install") return;
    try { chrome.tabs.create({ url: chrome.runtime.getURL("unrot/welcome.html") }, () => void chrome.runtime.lastError); } catch { /* no tabs here */ }
  });
}

/** `trusted` is true for Unrot's own extension pages, false for a tab's script. */
export async function unrotMessage(msg, sender, trusted) {
  if (!isUnrot()) return { ok: false, reason: "not-unrot" };
  return browserHandler().message(msg, sender, trusted === true);
}
