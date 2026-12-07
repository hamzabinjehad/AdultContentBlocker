/**
 * Unrot alone in a browser: the rule book the extension keeps itself.
 *
 * With the Mac app, the app owns limits, pauses and Focus and this browser
 * only asks it (lib/distraction.js). Without the app there is nobody to ask,
 * so this file answers the same questions (`watch`, `decide`, `site`,
 * `addRule`, `usage`, `opened`, `snoozed`, `walkedAway`, `answer`, `open`)
 * in the same shapes, from a small book kept in this browser. The rest of the
 * extension (the pause page, the closed page, the time pill, the popup) does
 * not need to know which of the two answered.
 *
 * Pure: `handle(book, message, now)` takes the book and gives back the next
 * book and the reply. Nothing here touches `chrome`, so jsc can test it.
 *
 * Privacy: the book never leaves the browser. It holds hosts, whole seconds
 * and counts; never an address, a title or a page's text.
 */

export const OWN_PREFIX = "own:";
export const MAX_RULES = 40;
export const KINDS = Object.freeze(["limit", "wait", "closed"]);
export const LIMIT_MINUTES = Object.freeze({ min: 5, max: 600, default: 30 });
export const FOCUS_MINUTES = Object.freeze({ min: 5, max: 240 });
export const OPEN_MINUTES = 5;
export const SNOOZE_MINUTES = 5;
export const HISTORY_DAYS = 14;

/**
 * Sites that pull most people, counted in "Your day" before any rule exists.
 * Only these and the hosts with a rule of their own are ever timed.
 */
export const PULL_HOSTS = Object.freeze(["youtube.com", "reddit.com", "x.com", "twitter.com", "instagram.com",
  "facebook.com", "tiktok.com", "twitch.tv", "netflix.com", "pinterest.com", "threads.net", "snapchat.com",
  "9gag.com", "tumblr.com", "discord.com", "linkedin.com"]);

const HOST_RE = /^[a-z0-9-]+(\.[a-z0-9-]+)+$/;
const ANSWERS = ["need", "bored", "break", "habit"];
/** How a pause asks: the breath flower, a line typed out, or a plain wait. */
export const PAUSE_STYLES = Object.freeze(["breath", "type", "wait"]);
/** Pages of a closed site that stay open, like x.com/messages: at most this many, each a path. */
export const MAX_ALLOWED = 8;
const PATH_RE = /^\/[a-z0-9_\-]{1,40}(\/[a-z0-9_\-]{1,40}){0,2}$/;
/** "What you came for" answers kept for today's journal. */
export const MAX_CAME = 40;

export function emptyBook() {
  return { v: 1, rules: [], nextId: 1, focus: null, day: null, since: null, today: emptyDay(), history: [] };
}

function emptyDay() {
  return { seconds: {}, hours: new Array(24).fill(0), walked: 0, opens: {}, openUntil: {}, snoozes: {}, extra: {},
           answers: {}, came: [], focusSeconds: 0, focusCount: 0 };
}

/** "2026-11-27" in the person's own time zone. */
export function dayKey(now) {
  const d = new Date(now);
  const p = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/** The first moment of tomorrow, local time. */
export function nextMidnight(now) {
  const d = new Date(now);
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + 1).getTime();
}

function cleanHost(raw) {
  const host = String(raw ?? "").trim().toLowerCase().replace(/^https?:\/\//, "").replace(/[\/?#:].*$/, "")
    .replace(/\.$/, "").replace(/^www\./, "");
  return host.length <= 253 && HOST_RE.test(host) ? host : null;
}

const covers = (entry, host) => host === entry || host.endsWith(`.${entry}`);

/** "/messages" from "/Messages/" or "messages"; null for anything else. */
export function cleanPath(raw) {
  if (typeof raw !== "string") return null;
  const path = `/${raw.trim().toLowerCase().replace(/^\/+|\/+$/g, "")}`;
  return PATH_RE.test(path) ? path : null;
}

/** Whether a page's path is one of a closed rule's open pages: the page itself or below it. */
export function pathAllowed(allow, path) {
  if (!Array.isArray(allow) || typeof path !== "string") return false;
  const here = path.toLowerCase().replace(/\/+$/, "") || "/";
  return allow.some((open) => here === open || here.startsWith(`${open}/`));
}
const total = (day) => Object.values(day.seconds).reduce((n, s) => n + s, 0);

/** A book read back from storage, repaired: anything malformed is dropped, never trusted. */
export function cleanBook(raw) {
  const book = emptyBook();
  if (!raw || typeof raw !== "object") return book;
  for (const rule of Array.isArray(raw.rules) ? raw.rules.slice(0, MAX_RULES) : []) {
    const host = cleanHost(rule?.host);
    if (!host || !KINDS.includes(rule.kind) || typeof rule.id !== "string" || !rule.id.startsWith(OWN_PREFIX)) continue;
    const next = { id: rule.id.slice(0, 40), host, kind: rule.kind, createdAt: Number(rule.createdAt) || 0 };
    if (rule.kind === "limit") {
      const limit = Number(rule.limitSeconds);
      if (!Number.isFinite(limit) || limit < 60) continue;
      next.limitSeconds = Math.round(limit);
    }
    if (rule.kind === "closed") {
      if (!Number.isFinite(rule.until)) continue;
      next.until = rule.until;
      const allow = [...new Set((Array.isArray(rule.allow) ? rule.allow : []).map(cleanPath).filter(Boolean))].slice(0, MAX_ALLOWED);
      if (allow.length) next.allow = allow;
    }
    if (rule.kind === "wait" && PAUSE_STYLES.includes(rule.style) && rule.style !== "breath") next.style = rule.style;
    book.rules.push(next);
  }
  book.nextId = Number.isInteger(raw.nextId) && raw.nextId > 0 ? raw.nextId : book.rules.length + 1;
  if (raw.focus && Number.isFinite(raw.focus.until) && Number.isFinite(raw.focus.startedAt)) {
    book.focus = { until: raw.focus.until, startedAt: raw.focus.startedAt, minutes: Number(raw.focus.minutes) || 0,
                   ...(raw.focus.app === true ? { app: true } : {}) };
  }
  if (typeof raw.day === "string") book.day = raw.day.slice(0, 10);
  if (Number.isFinite(raw.since) && raw.since > 0) book.since = raw.since;
  const day = raw.today && typeof raw.today === "object" ? raw.today : {};
  const numbers = (map) => Object.fromEntries(Object.entries(map && typeof map === "object" ? map : {})
    .filter(([key, value]) => typeof key === "string" && key.length <= 253 && Number.isFinite(value) && value >= 0).slice(0, 200));
  book.today = { seconds: numbers(day.seconds),
    hours: Array.isArray(day.hours) && day.hours.length === 24 ? day.hours.map((n) => (Number.isFinite(n) && n > 0 ? n : 0)) : new Array(24).fill(0),
    walked: Number.isFinite(day.walked) && day.walked > 0 ? Math.round(day.walked) : 0,
    opens: numbers(day.opens), openUntil: numbers(day.openUntil), snoozes: numbers(day.snoozes), extra: numbers(day.extra),
    answers: numbers(day.answers),
    came: (Array.isArray(day.came) ? day.came : []).filter((c) => c && Number.isFinite(c.at) && ANSWERS.includes(c.answer))
      .slice(-MAX_CAME).map((c) => ({ at: c.at, answer: c.answer, ...(cleanHost(c.host) ? { host: cleanHost(c.host) } : {}) })),
    focusSeconds: Number.isFinite(day.focusSeconds) && day.focusSeconds > 0 ? day.focusSeconds : 0,
    focusCount: Number.isFinite(day.focusCount) && day.focusCount > 0 ? Math.round(day.focusCount) : 0 };
  book.history = (Array.isArray(raw.history) ? raw.history : [])
    .filter((h) => h && typeof h.day === "string" && Number.isFinite(h.total))
    .slice(-HISTORY_DAYS).map((h) => ({ day: h.day.slice(0, 10), total: Math.round(h.total), walked: Math.round(Number(h.walked) || 0),
                                         answers: numbers(h.answers) }));
  return book;
}

/** Turn the page at midnight, end a Focus that ran out, drop a closed rule that ended. */
export function settle(input, now) {
  let book = input;
  // The first moment this browser kept a book: the plant's age is counted from here.
  if (!book.since) book = { ...book, since: now };
  const key = dayKey(now);
  if (book.day !== key) {
    const history = book.day && (total(book.today) > 0 || book.today.walked > 0)
      ? [...book.history, { day: book.day, total: Math.round(total(book.today)), walked: book.today.walked, answers: { ...book.today.answers } }].slice(-HISTORY_DAYS)
      : book.history;
    book = { ...book, day: key, today: emptyDay(), history };
  }
  if (book.focus && book.focus.until <= now) {
    const ran = Math.max(0, (book.focus.until - book.focus.startedAt) / 1000);
    book = { ...book, focus: null, today: { ...book.today, focusSeconds: book.today.focusSeconds + ran, focusCount: book.today.focusCount + 1 } };
  }
  if (book.rules.some((rule) => rule.kind === "closed" && rule.until <= now)) {
    book = { ...book, rules: book.rules.filter((rule) => rule.kind !== "closed" || rule.until > now) };
  }
  return book;
}

/** The rules for one host, strictest first: closed, then a limit, then a pause. */
function rulesFor(book, host) {
  const order = { closed: 0, limit: 1, wait: 2 };
  return book.rules.filter((rule) => covers(rule.host, host)).sort((a, b) => order[a.kind] - order[b.kind]);
}

/** Seconds today on a rule's host and its subdomains. */
function usedOn(book, ruleHost) {
  return Object.entries(book.today.seconds).reduce((n, [host, seconds]) => n + (covers(ruleHost, host) ? seconds : 0), 0);
}

/** The host a page's time is filed under: its rule's host, or the well-known site it belongs to. */
export function timedHost(book, host) {
  if (!host) return null;
  const rule = book.rules.find((r) => covers(r.host, host));
  if (rule) return rule.host;
  return PULL_HOSTS.find((entry) => covers(entry, host)) ?? null;
}

const pulls = (book, host) => timedHost(book, host) !== null;
const ruleName = (rule) => rule.host;

/** How long the pause lasts: ten seconds, a little longer each time it is opened today. */
export function waitSeconds(opensToday) {
  return Math.min(30, 10 + 5 * Math.max(0, Math.round(Number(opensToday) || 0)));
}

/** The wait before "5 more minutes" can be taken: it doubles each time today. */
export function snoozeDelay(snoozesToday) {
  return Math.min(600, 30 * 2 ** Math.min(6, Math.max(0, Math.round(Number(snoozesToday) || 0))));
}

function decide(book, host, now, path = "/") {
  if (!host) return { ok: true, action: "allow" };
  if (book.focus && book.focus.until > now && pulls(book, host)) {
    return { ok: true, action: "block", reason: "focus", rule: `${OWN_PREFIX}focus`, ruleName: "Focus", until: book.focus.until, local: true };
  }
  for (const rule of rulesFor(book, host)) {
    const base = { ok: true, rule: rule.id, ruleName: ruleName(rule), local: true };
    if (rule.kind === "closed") {
      if (pathAllowed(rule.allow, path)) continue;
      return { ...base, action: "block", reason: "blocked", until: rule.until };
    }
    if (rule.kind === "limit") {
      const used = usedOn(book, rule.host);
      const allowed = rule.limitSeconds + (book.today.extra[rule.id] ?? 0);
      if (used < allowed) continue;
      const hosts = Object.entries(book.today.seconds).filter(([h]) => covers(rule.host, h))
        .sort((a, b) => b[1] - a[1]).slice(0, 3).map(([h, seconds]) => ({ host: h, seconds: Math.round(seconds) }));
      return { ...base, action: "block", reason: "limitReached", until: nextMidnight(now), limitSeconds: rule.limitSeconds,
               usedSeconds: Math.round(used), hosts, snoozeDelay: snoozeDelay(book.today.snoozes[rule.id]) };
    }
    if (rule.kind === "wait") {
      if ((book.today.openUntil[rule.id] ?? 0) > now) continue;
      return { ...base, action: "wait", seconds: waitSeconds(book.today.opens[rule.id]), openMinutes: OPEN_MINUTES,
               style: rule.style ?? "breath" };
    }
  }
  return { ok: true, action: "allow" };
}

/** What the popup and the pill show for one host. */
function site(book, host, now) {
  const filed = timedHost(book, host);
  const rules = rulesFor(book, host);
  const rule = rules[0] ?? null;
  const today = filed ? Math.round(usedOn(book, filed)) : null;
  return {
    ok: true, host, local: true, todaySeconds: today, distracting: filed !== null,
    rule: rule ? { id: rule.id, name: "", kind: rule.kind,
                   ...(rule.kind === "limit" ? { limitSeconds: rule.limitSeconds + (book.today.extra[rule.id] ?? 0) } : {}),
                   ...(rule.kind === "closed" ? { until: rule.until, allow: rule.allow ?? [] } : {}),
                   ...(rule.kind === "wait" ? { style: rule.style ?? "breath" } : {}) } : null,
    rules: rules.map((r) => ({ id: r.id, kind: r.kind, ...(r.limitSeconds ? { limitSeconds: r.limitSeconds } : {}),
                               ...(r.kind === "wait" ? { style: r.style ?? "breath" } : {}),
                               ...(r.kind === "closed" ? { allow: r.allow ?? [] } : {}) })),
    walkedAway: book.today.walked,
    focus: book.focus && book.focus.until > now ? { title: null, until: book.focus.until } : null,
  };
}

function addRule(book, message, now) {
  const host = cleanHost(message.host);
  if (!host) return { book, reply: { ok: false, reason: "bad-host" } };
  if (!KINDS.includes(message.kind)) return { book, reply: { ok: false, reason: message.kind === "feeds" ? "no-feed" : "bad-kind" } };
  let rule = { id: "", host, kind: message.kind, createdAt: now };
  if (message.kind === "limit") {
    const minutes = message.minutes == null ? LIMIT_MINUTES.default : message.minutes;
    if (!Number.isInteger(minutes) || minutes < LIMIT_MINUTES.min || minutes > LIMIT_MINUTES.max) return { book, reply: { ok: false, reason: "bad-minutes" } };
    rule.limitSeconds = minutes * 60;
  }
  if (message.kind === "closed") rule.until = nextMidnight(now);
  if (message.kind === "wait" && message.style != null) {
    if (!PAUSE_STYLES.includes(message.style)) return { book, reply: { ok: false, reason: "bad-style" } };
    if (message.style !== "breath") rule.style = message.style;
  }
  // One rule of each kind per host: a second limit replaces the first.
  const same = book.rules.find((r) => r.host === host && r.kind === rule.kind);
  if (same) {
    // Closing a closed site again keeps the pages already left open.
    rule = { ...rule, id: same.id, createdAt: same.createdAt, ...(same.allow ? { allow: same.allow } : {}) };
    return { book: { ...book, rules: book.rules.map((r) => (r === same ? rule : r)) }, reply: { ok: true, queued: false, rule: rule.id } };
  }
  if (book.rules.length >= MAX_RULES) return { book, reply: { ok: false, reason: "too-many" } };
  rule.id = `${OWN_PREFIX}${book.nextId}`;
  return { book: { ...book, rules: [...book.rules, rule], nextId: book.nextId + 1 }, reply: { ok: true, queued: false, rule: rule.id } };
}

function bump(map, key, by = 1) {
  return { ...map, [key]: (map[key] ?? 0) + by };
}

/** Whole days since this browser began keeping its book. Never negative, whatever the clock does. */
export function daysKept(book, now) {
  return Number.isFinite(book?.since) ? Math.max(0, Math.floor((now - book.since) / 86400000)) : 0;
}

/**
 * Two weeks side by side: the last seven days (today last) and the seven
 * before, in seconds. A day this browser did not count is null, never 0.
 */
export function weeks(book, now) {
  const kept = new Map(book.history.map((h) => [h.day, h.total]));
  if (book.day) kept.set(book.day, Math.round(total(book.today)));
  const at = (back) => {
    const d = new Date(now);
    const key = dayKey(new Date(d.getFullYear(), d.getMonth(), d.getDate() - back, 12).getTime());
    return { day: key, seconds: kept.has(key) ? kept.get(key) : null };
  };
  return { now: [6, 5, 4, 3, 2, 1, 0].map(at), before: [13, 12, 11, 10, 9, 8, 7].map(at) };
}

/** One day for the "Your day" page. */
export function dayView(book, now) {
  const sites = Object.entries(book.today.seconds).map(([host, seconds]) => {
    const limit = book.rules.find((rule) => rule.kind === "limit" && rule.host === host);
    return { host, seconds: Math.round(seconds), limitSeconds: limit ? limit.limitSeconds : null,
             hasRule: book.rules.some((rule) => rule.host === host) };
  }).filter((entry) => entry.seconds >= 1).sort((a, b) => b.seconds - a.seconds).slice(0, 8);
  const hours = book.today.hours.map((n) => Math.round(n));
  const peak = hours.reduce((best, n, hour) => (n > hours[best] ? hour : best), 0);
  // The same weekday a week ago, when this browser has it: an honest comparison or none.
  const weekAgo = dayKey(now - 7 * 86400000);
  const before = book.history.find((h) => h.day === weekAgo) ?? null;
  const answers = { ...book.today.answers };
  for (const h of book.history.slice(-6)) for (const key of ANSWERS) if (h.answers?.[key]) answers[key] = (answers[key] ?? 0) + h.answers[key];
  return {
    ok: true, came: book.today.came.map((c) => ({ ...c })), weeks: weeks(book, now),
    day: book.day, days: daysKept(book, now), since: Number.isFinite(book.since) ? book.since : null, totalSeconds: Math.round(total(book.today)), sites, hours,
    peakHour: hours[peak] > 0 ? peak : null, walked: book.today.walked,
    focusSeconds: Math.round(book.today.focusSeconds), focusCount: book.today.focusCount,
    weekAgoSeconds: before ? before.total : null, answers7: answers,
    history: book.history.slice(-6).map((h) => ({ day: h.day, total: h.total, walked: h.walked })),
    rules: book.rules.map((r) => ({ id: r.id, host: r.host, kind: r.kind, ...(r.limitSeconds ? { limitSeconds: r.limitSeconds } : {}),
                                    ...(r.until ? { until: r.until } : {}), ...(r.allow ? { allow: [...r.allow] } : {}),
                                    ...(r.kind === "wait" ? { style: r.style ?? "breath" } : {}) })),
    focus: book.focus && book.focus.until > now ? { until: book.focus.until } : null,
  };
}

/**
 * One question, answered. Returns { book, reply }; `book` is the same object
 * when nothing changed, so the caller can skip the write.
 */
export function handle(input, message, now) {
  const book = settle(input, now);
  const op = message?.op;
  switch (op) {
    case "watch": {
      const hosts = [...new Set(book.rules.map((rule) => rule.host))];
      const focusOn = book.focus && book.focus.until > now;
      return { book, reply: { ok: true, local: true, all: false,
        hosts: focusOn ? [...new Set([...hosts, ...PULL_HOSTS])] : hosts,
        usageHosts: [...new Set([...hosts, ...PULL_HOSTS])],
        ...(focusOn ? { focusUntil: book.focus.until } : {}), ...(focusOn && book.focus.app ? { focusApp: true } : {}) } };
    }
    case "decide": {
      const match = /^https?:\/\/(?:[^\/?#@]*@)?([^\/?#:]+)(?::\d+)?(\/[^?#]*)?/i.exec(String(message.url ?? ""));
      return { book, reply: decide(book, match ? cleanHost(match[1]) : null, now, match?.[2] || "/") };
    }
    case "site": {
      const host = cleanHost(message.host);
      return { book, reply: host ? site(book, host, now) : { ok: false, reason: "bad-host" } };
    }
    case "addRule": return addRule(book, message, now);
    case "removeRule": {
      if (!book.rules.some((rule) => rule.id === message.rule)) return { book, reply: { ok: false, reason: "no-rule" } };
      return { book: { ...book, rules: book.rules.filter((rule) => rule.id !== message.rule) }, reply: { ok: true } };
    }
    case "usage": {
      const host = cleanHost(message.host);
      const seconds = Number(message.seconds);
      if (!host || !Number.isFinite(seconds) || seconds <= 0) return { book, reply: { ok: false, reason: "bad-usage" } };
      const filed = timedHost(book, host);
      if (!filed) return { book, reply: { ok: true, counted: false } };
      const add = Math.min(30 * 60, seconds);
      const hours = book.today.hours.slice();
      hours[new Date(now).getHours()] += add;
      return { book: { ...book, today: { ...book.today, seconds: bump(book.today.seconds, filed, add), hours } }, reply: { ok: true, counted: true } };
    }
    case "opened": {
      const rule = book.rules.find((r) => r.id === message.rule && r.kind === "wait");
      if (!rule) return { book, reply: { ok: false, reason: "no-rule" } };
      return { book: { ...book, today: { ...book.today, opens: bump(book.today.opens, rule.id),
        openUntil: { ...book.today.openUntil, [rule.id]: now + OPEN_MINUTES * 60000 } } }, reply: { ok: true } };
    }
    case "snoozed": {
      const rule = book.rules.find((r) => r.id === message.rule && r.kind === "limit");
      if (!rule) return { book, reply: { ok: false, reason: "not-offered" } };
      return { book: { ...book, today: { ...book.today, snoozes: bump(book.today.snoozes, rule.id),
        extra: bump(book.today.extra, rule.id, SNOOZE_MINUTES * 60) } }, reply: { ok: true } };
    }
    case "walkedAway":
      return { book: { ...book, today: { ...book.today, walked: book.today.walked + 1 } }, reply: { ok: true } };
    case "answer": {
      if (!ANSWERS.includes(message.answer)) return { book, reply: { ok: false, reason: "bad-answer" } };
      // Today's journal: when, which site, what for. It stays in this browser.
      const host = cleanHost(message.host);
      const came = [...book.today.came, { at: now, answer: message.answer, ...(host ? { host } : {}) }].slice(-MAX_CAME);
      return { book: { ...book, today: { ...book.today, answers: bump(book.today.answers, message.answer), came } }, reply: { ok: true } };
    }
    case "allowPath": {
      // A page of a closed site left open (or closed again). The worker refuses opening one during a lock.
      const rule = book.rules.find((r) => r.id === message.rule && r.kind === "closed");
      if (!rule) return { book, reply: { ok: false, reason: "no-rule" } };
      const path = cleanPath(message.path);
      if (!path || typeof message.on !== "boolean") return { book, reply: { ok: false, reason: "bad-path" } };
      const now0 = rule.allow ?? [];
      const allow = message.on ? [...new Set([...now0, path])] : now0.filter((p) => p !== path);
      if (allow.length > MAX_ALLOWED) return { book, reply: { ok: false, reason: "too-many" } };
      const next = { ...rule };
      if (allow.length) next.allow = allow; else delete next.allow;
      return { book: { ...book, rules: book.rules.map((r) => (r === rule ? next : r)) }, reply: { ok: true, allow } };
    }
    case "pauseStyle": {
      const rule = book.rules.find((r) => r.id === message.rule && r.kind === "wait");
      if (!rule) return { book, reply: { ok: false, reason: "no-rule" } };
      if (!PAUSE_STYLES.includes(message.style)) return { book, reply: { ok: false, reason: "bad-style" } };
      const next = { ...rule };
      if (message.style === "breath") delete next.style; else next.style = message.style;
      return { book: { ...book, rules: book.rules.map((r) => (r === rule ? next : r)) }, reply: { ok: true, style: message.style } };
    }
    case "open": {
      if (message.what === "focus") {
        const minutes = message.minutes;
        if (!Number.isInteger(minutes) || minutes < FOCUS_MINUTES.min || minutes > FOCUS_MINUTES.max) return { book, reply: { ok: false, reason: "bad-minutes" } };
        return { book: { ...book, focus: { startedAt: now, until: now + minutes * 60000, minutes } }, reply: { ok: true, local: true, until: now + minutes * 60000 } };
      }
      // Breathe and the rest are pages of this extension when there is no app; the caller opens them.
      return { book, reply: { ok: false, reason: "local", local: true } };
    }
    case "endFocus": {
      if (!book.focus) return { book, reply: { ok: true } };
      const ran = Math.max(0, (Math.min(now, book.focus.until) - book.focus.startedAt) / 1000);
      return { book: { ...book, focus: null, today: { ...book.today, focusSeconds: book.today.focusSeconds + ran,
        focusCount: book.today.focusCount + 1 } }, reply: { ok: true } };
    }
    case "day": return { book, reply: dayView(book, now) };
    case "appFocus": {
      // The phone app's Focus (iPhone and iPad), mirrored here with its own end: the same sites close.
      const until = Number(message.until);
      const running = book.focus && book.focus.until > now;
      if (Number.isFinite(until) && until > now) {
        if (running && !book.focus.app && book.focus.until >= until) return { book, reply: { ok: true, until: book.focus.until } };
        if (running && book.focus.app && book.focus.until === until) return { book, reply: { ok: true, until } };
        const startedAt = running ? book.focus.startedAt : now;
        return { book: { ...book, focus: { startedAt, until, minutes: Math.round((until - startedAt) / 60000), app: true } },
                 reply: { ok: true, until } };
      }
      // Ended in the app: its copy here ends too; a Focus started in Safari runs on.
      if (!running || !book.focus.app) return { book, reply: { ok: true } };
      return handle(book, { op: "endFocus" }, now);
    }
    case "since": {
      // The phone app's start day (iPhone and iPad): the tree counts from the earlier of the two.
      const at = Number(message.at);
      if (!Number.isFinite(at) || at <= 0 || at > now) return { book, reply: { ok: false, reason: "bad-since" } };
      if (Number.isFinite(book.since) && book.since <= at) return { book, reply: { ok: true, since: book.since } };
      return { book: { ...book, since: at }, reply: { ok: true, since: at } };
    }
    default: return { book, reply: { ok: false, reason: "unknown-op" } };
  }
}

/** Whether a rule id belongs to this browser's own book. */
export const isOwnRule = (id) => typeof id === "string" && id.startsWith(OWN_PREFIX);

/**
 * The app and this browser together. `app` is the app's answer (null when it
 * is silent); `own` is this browser's. The app's rule wins where it has one;
 * the browser's own rules still hold where the app has nothing to say, so a
 * rule made here does not vanish the day the app is installed.
 */
export function merge(op, app, own) {
  const appOk = app && app.ok === true;
  if (op === "watch") {
    if (!appOk || !Array.isArray(app.hosts)) return { ...own, app: false };
    return { ...app, app: true, all: app.all === true,
      hosts: [...new Set([...app.hosts, ...own.hosts])],
      usageHosts: [...new Set([...(app.usageHosts ?? []), ...own.usageHosts])],
      appUsageHosts: app.usageHosts ?? [],
      ...(Math.max(app.focusUntil ?? 0, own.focusUntil ?? 0) > 0 ? { focusUntil: Math.max(app.focusUntil ?? 0, own.focusUntil ?? 0) } : {}) };
  }
  if (op === "decide") {
    const acts = (r) => r && r.ok === true && (r.action === "wait" || r.action === "block" || r.action === "hideFeed");
    return acts(app) ? app : acts(own) ? own : appOk ? app : own;
  }
  if (op === "site") {
    if (!appOk) return own;
    if (app.rule || !own?.rule) return { ...app, focus: app.focus ?? own?.focus ?? null };
    // The app counts this host but has no rule; the browser has one. Show the stricter picture.
    return { ...own, todaySeconds: Math.max(app.todaySeconds ?? 0, own.todaySeconds ?? 0), local: true };
  }
  return appOk ? app : own;
}
