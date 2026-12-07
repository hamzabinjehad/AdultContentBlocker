/**
 * What Unrot's popup shows, decided without `chrome` so the tests can pin it.
 * popup.js only puts these answers on the page.
 *
 * One rule from the design: the Shield (adult content) is always the first
 * thing. Time, rules and Focus come after it, and only on web pages.
 */

/** The layout for the site part of the popup. */
export function chooseView(reply) {
  if (!reply || reply.ok !== true || !reply.tab?.host || !reply.site) return "nonweb";
  if (reply.focus && Number.isFinite(reply.focus.until)) return "focus";
  if (reply.site.rule) return "limited";
  if (reply.site.distracting) return "suggest";
  return "plain";
}

/**
 * The one status line under "Unrot". Adult protection problems come first,
 * then the app, then private windows. `tone` is ok (green), warn (amber) or
 * wait (quiet, while the worker re-reads its rules after a restart).
 */
export function statusLine(reply, state) {
  const shield = reply?.shield;
  if (!shield) {
    return state && state.ok !== false
      ? { tone: "wait", text: "Checking protection" }
      : { tone: "warn", text: "Status unavailable" };
  }
  if (shield.status === "limited") return { tone: "warn", text: "Unlure can’t see every site" };
  if (shield.status === "failed") return { tone: "warn", text: "Adult protection needs repair" };
  const needs = (reply.needs ?? []).map((n) => n.kind);
  if (needs.includes("app")) return { tone: "warn", text: "Page checks need the app" };
  if (needs.includes("private")) return { tone: "warn", text: "Private windows need you" };
  if (!shield.on) return { tone: "wait", text: "Checking protection" };
  return { tone: "ok", text: "Adult content blocked" };
}

/** "40 s", "12 m", "1 h", "1 h 5 m". */
export function duration(seconds) {
  const total = Math.max(0, Math.round(Number(seconds) || 0));
  if (total < 60) return `${total} s`;
  const minutes = Math.floor(total / 60);
  const h = Math.floor(minutes / 60), m = minutes % 60;
  if (!h) return `${m} m`;
  return m ? `${h} h ${m} m` : `${h} h`;
}

/** Ring text: minutes up to 99, then whole hours, so it always fits the ring. */
export function ringText(seconds) {
  const minutes = Math.floor(Math.max(0, Number(seconds) || 0) / 60);
  return minutes < 100 ? `${minutes} m` : `${Math.floor(minutes / 60)} h`;
}

/** "15:32" or "1:05:32" until `until`. */
export function countdown(until, now) {
  const total = Math.max(0, Math.ceil((until - now) / 1000));
  const h = Math.floor(total / 3600), m = Math.floor((total % 3600) / 60), s = total % 60;
  const ss = String(s).padStart(2, "0");
  return h ? `${h}:${String(m).padStart(2, "0")}:${ss}` : `${m}:${ss}`;
}

/** "3:25 PM" in the browser's own clock style. */
export function clockTime(ms, locale) {
  try {
    return new Intl.DateTimeFormat(locale, { hour: "numeric", minute: "2-digit" }).format(new Date(ms));
  } catch {
    const d = new Date(ms);
    return `${d.getHours()}:${String(d.getMinutes()).padStart(2, "0")}`;
  }
}

/** The ring and the two lines for a site with a rule. */
export function ruleSummary(site) {
  const rule = site?.rule;
  if (!rule) return null;
  const today = Number.isFinite(site.todaySeconds) ? site.todaySeconds : null;
  const name = rule.name ? `${rule.name} rule` : site.local ? "Your rule in this browser" : "A rule";
  const KIND = { wait: "pause before it opens", feeds: "feeds hidden", closed: site.local ? "closed until tomorrow" : "closed all day",
                 schedule: "closed at set hours" };
  if (rule.kind === "limit" && Number.isFinite(rule.limitSeconds) && rule.limitSeconds > 0) {
    const used = today ?? 0;
    const left = rule.limitSeconds - used;
    return {
      fraction: Math.min(1, used / rule.limitSeconds),
      ring: ringText(used),
      title: today == null ? `${duration(rule.limitSeconds)} a day` : left > 0 ? `${duration(left)} left today` : "Limit reached today",
      detail: `${name} · ${duration(rule.limitSeconds)} a day`,
    };
  }
  return {
    fraction: 0,
    ring: ringText(today ?? 0),
    title: today == null ? "Time not known yet" : `${duration(today)} today`,
    detail: KIND[rule.kind] ? `${name} · ${KIND[rule.kind]}` : name,
  };
}

export const CALM_LABELS = Object.freeze({
  feed: "Home feed", shorts: "Short videos", suggestions: "Suggestions beside a video",
  autoplay: "Autoplay next", comments: "Comments", gray: "Gray for this site",
});
const CALM_SHORT = { feed: "Home feed", shorts: "Shorts", suggestions: "suggestions", autoplay: "autoplay",
                     comments: "comments", gray: "gray" };

/** "3 / 6" and "Home feed, Shorts, suggestions". */
export function calmSummary(calm) {
  const parts = Object.keys(CALM_LABELS);
  const on = parts.filter((part) => calm?.[part] === true);
  const words = on.map((part, i) => (i === 0 ? CALM_SHORT[part][0].toUpperCase() + CALM_SHORT[part].slice(1) : CALM_SHORT[part]));
  return { count: `${on.length} / ${parts.length}`, text: on.length ? words.join(", ") : "Hide the feed, Shorts and more" };
}

export const PEOPLE_CHOICES = Object.freeze({
  personBlur: { label: "Who", options: [["off", "Off"], ["female", "Women"], ["male", "Men"], ["all", "Everyone"]] },
  personRegion: { label: "Area", options: [["faces", "Faces only"], ["full", "Whole picture"]] },
  personEffect: { label: "Effect", options: [["blur", "Strong blur"], ["solid", "Solid cover"]] },
});

/** "Off" or "women, faces, blur" for the Hide people row. */
export function peopleSummary(people) {
  const who = { female: "women", male: "men", all: "everyone" }[people?.personBlur];
  if (!who) return "A viewing choice · off";
  const area = people.personRegion === "faces" ? "faces" : "whole picture";
  const effect = people.personEffect === "blur" ? "blur" : "solid cover";
  return `A viewing choice · ${who}, ${area}, ${effect}`;
}

/** "458,000 adult sites", rounded down so it never claims more. */
export function sitesText(sites) {
  if (!Number.isFinite(sites) || sites <= 0) return "Unlure’s adult site list";
  const rounded = sites >= 10000 ? Math.floor(sites / 1000) * 1000 : sites;
  return `${rounded.toLocaleString("en-US")} adult sites`;
}

/** What the pictures row says on the right. */
export function hiddenText(count, picturesOn) {
  if (!picturesOn) return { kind: "off", text: "Off" };
  if (!Number.isInteger(count)) return { kind: "ok", text: "On" };
  if (count === 0) return { kind: "ok", text: "Clear" };
  return { kind: "count", text: `${count} hidden` };
}

/** The message under the quick rules after the app answered. */
export function quickRuleError(reason) {
  if (reason === "no-feed") return "This site has no feed Unlure can hide.";
  if (reason === "too-many") return "This browser keeps 40 rules at most. Remove one first.";
  if (reason === "bad-minutes") return "A limit needs 5 minutes or more.";
  if (reason === "no-app" || reason === "unavailable") return "Unlure did not answer. Nothing was added.";
  return "Unlure could not add that rule.";
}

/** The popup's `?tab=<id>` override, for testing a page from a tab of its own. */
export function tabOverride(search) {
  const match = /[?&]tab=(\d{1,10})(?:&|$)/.exec(String(search ?? ""));
  return match ? Number(match[1]) : null;
}

/** Focus lengths and day limits offered as chips, in minutes. */
export const FOCUS_CHOICES = Object.freeze([15, 25, 45, 60]);
export const LIMIT_CHOICES = Object.freeze([15, 30, 60]);

/** The short names on the calm chips. */
export const CALM_CHIPS = Object.freeze({ feed: "Home feed", shorts: "Shorts", suggestions: "Suggestions", autoplay: "Autoplay",
                                          comments: "Comments", gray: "Gray" });

/**
 * The top of the popup: one sentence about adult content, and one line under
 * it. Green only when every adult layer is really applied.
 */
export function heroLine(reply, state, web) {
  const line = statusLine(reply, state);
  // Safari on iPhone and iPad: say only what this extension itself does there.
  if (reply?.shield?.scope === "safari") {
    return { tone: "ok", title: "This page is checked.", sub: web ? "Words and pictures, on this device" : "Words and pictures on every page" };
  }
  if (line.tone === "ok") return { tone: "ok", title: "Adult content is closed.", sub: web ? "This page is clear" : "On every page in this browser" };
  if (line.tone === "wait") return { tone: "wait", title: "Checking protection…", sub: "One moment" };
  // The app or private windows need the person, but the adult layers themselves hold.
  if (reply?.shield?.on) return { tone: "warn", title: "Adult content is closed.", sub: line.text };
  return { tone: "warn", title: `${line.text}.`, sub: "Open settings to see what is wrong" };
}

/**
 * Who keeps a rule added from the popup: the app when it is answering and
 * already counts this site, otherwise this browser itself.
 */
export function ruleKeeper(reply) {
  return reply?.app?.connected === true && reply?.site?.distracting === true && reply.site.local !== true ? "app" : "own";
}

/** The sentence and the detail for a site with no rule. */
export function plainSummary(reply) {
  const site = reply?.site;
  const today = site?.todaySeconds;
  if (!site?.distracting) return { title: null, detail: "Not counted. Add a rule and Unlure starts counting." };
  const where = reply?.app?.connected && !site.local ? "Counted by Unlure" : "Counted in this browser";
  if (!Number.isFinite(today) || today < 60) return { title: "Under a minute here today", detail: where };
  return { title: `${duration(today)} here today`, detail: where };
}

/** Whether a rule shown in the popup is this browser's own, and so can be removed here. */
export const isOwnRule = (rule) => typeof rule?.id === "string" && rule.id.startsWith("own:");

/**
 * The painting for the plant's age in this browser: a seed on the first day,
 * a sapling within the week, a tree after seven whole days. Real days only.
 */
export function lifeStage(days) {
  const n = Number.isFinite(days) ? days : 0;
  return n >= 7 ? "tree" : n >= 1 ? "sapling" : "seed";
}

/** Which jar picture to show: a layer that needs repair cracks it, whatever its age. */
export function jarFile(reply) {
  if (reply?.shield && ["failed", "limited"].includes(reply.shield.status)) return "glass-cracked.webp";
  return `glass-${lifeStage(reply?.life?.days)}.webp`;
}

/** "0 m" under a minute (a "0 s" in big figures reads as letters), then "12 m", "1 h 5 m". */
export function minutesText(seconds) {
  const total = Math.max(0, Math.round(Number(seconds) || 0));
  return total < 60 ? "0 m" : duration(total);
}

/**
 * The one row for the site in front, on the popup's first view: its name, a
 * line of numbers, and a chip on the right (time left when it has a limit).
 * The rest of the site (rules, calm, the block list) opens from it.
 */
export function siteRow(reply) {
  const site = reply?.site;
  if (!site || !reply.tab?.host) return null;
  const today = Number.isFinite(site.todaySeconds) ? site.todaySeconds : null;
  const rule = site.rule;
  if (rule?.kind === "limit" && Number.isFinite(rule.limitSeconds) && rule.limitSeconds > 0) {
    const left = rule.limitSeconds - (today ?? 0);
    return { host: reply.tab.host, sub: `${minutesText(today ?? 0)} today · limit ${duration(rule.limitSeconds)}`,
             chip: left > 0 ? `${minutesText(left)} left` : "Limit reached", lit: left > 0 };
  }
  if (rule) {
    const KIND = { wait: "a pause before it opens", feeds: "feeds hidden", closed: site.local ? "closed until tomorrow" : "closed all day",
                   schedule: "closed at set hours" };
    const what = KIND[rule.kind] ?? "a rule";
    return { host: reply.tab.host, sub: today == null ? what.charAt(0).toUpperCase() + what.slice(1) : `${minutesText(today)} today · ${what}`,
             chip: "Rule on", lit: true };
  }
  if (reply.focus && site.distracting) return { host: reply.tab.host, sub: "Closed while Focus is on", chip: "Focus", lit: true };
  if (site.distracting) {
    return { host: reply.tab.host, sub: today == null || today < 60 ? "Under a minute here today" : `${duration(today)} here today`,
             chip: "Add a rule", lit: false };
  }
  return { host: reply.tab.host, sub: "Not counted here", chip: "Add a rule", lit: false };
}

// ── Calm presets, open pages and pause styles (v5, 6 Dec 2026) ───────────

/** One tap for a whole site: the parts each preset hides. Gray only in Bare. */
export const CALM_PRESETS = Object.freeze({
  off: Object.freeze([]),
  light: Object.freeze(["shorts", "autoplay"]),
  calm: Object.freeze(["feed", "shorts", "suggestions"]),
  bare: Object.freeze(["feed", "shorts", "suggestions", "autoplay", "comments", "gray"]),
});
export const PRESET_NAMES = Object.freeze({ off: "Off", light: "Light", calm: "Calm", bare: "Bare" });

/** The tile names: short, one word. */
export const PART_TILES = Object.freeze({ feed: "Feed", shorts: "Shorts", suggestions: "Sidebar", autoplay: "Autoplay",
                                          comments: "Comments", gray: "Gray" });

/** Every part a site offers, on or off, as one preset sets them. */
export function presetParts(name, parts) {
  const hide = CALM_PRESETS[name];
  if (!hide || !Array.isArray(parts)) return null;
  return Object.fromEntries(parts.map((part) => [part, hide.includes(part)]));
}

/** The preset the site's switches match, or null for a mix of the person's own. */
export function presetOf(calm, parts) {
  if (!Array.isArray(parts) || !parts.length) return null;
  for (const name of Object.keys(CALM_PRESETS)) {
    if (parts.every((part) => (calm?.[part] === true) === CALM_PRESETS[name].includes(part))) return name;
  }
  return null;
}

/** "Feed hidden on youtube.com", "Feed back on youtube.com", "Calm on youtube.com". */
export function calmToast(host, change) {
  if (change.preset) return `${PRESET_NAMES[change.preset]} on ${host}`;
  return `${PART_TILES[change.part] ?? change.part} ${change.on ? "hidden" : "back"} on ${host}`;
}

/** Pages people still need inside a site they closed: messages, search, their own settings. */
export const OPEN_PAGES = Object.freeze({
  "x.com": ["/messages", "/search", "/settings"],
  "twitter.com": ["/messages", "/search", "/settings"],
  "instagram.com": ["/direct", "/accounts"],
  "facebook.com": ["/messages", "/groups", "/settings"],
  "reddit.com": ["/message", "/search", "/settings"],
  "youtube.com": ["/results", "/feed/subscriptions", "/account"],
  "linkedin.com": ["/messaging", "/jobs"],
  "tiktok.com": ["/messages"],
});

/** The open-page choices for a closed site: the well-known ones, plus any the person already left open. */
export function openPageChoices(host, allow) {
  const key = Object.keys(OPEN_PAGES).find((h) => host === h || host?.endsWith(`.${h}`));
  return [...new Set([...(key ? OPEN_PAGES[key] : []), ...(Array.isArray(allow) ? allow : [])])].slice(0, 8);
}

/** How a pause asks. */
export const PAUSE_STYLES = Object.freeze([["breath", "Breath"], ["type", "Type a line"], ["wait", "Wait 30 s"]]);

/** The Focus minutes after these ones, round and round. */
export function nextFocusMinutes(now) {
  const i = FOCUS_CHOICES.indexOf(now);
  return FOCUS_CHOICES[(i + 1) % FOCUS_CHOICES.length];
}
