/**
 * Today in this browser (design/unlure-extension-2026-11-29, piece 3): today's
 * tree large, with the day line; beside it the forest this week, the time on
 * the sites that pull, hour by hour, against the same day last week, where it
 * went, the walk-aways and the Focus, the rules this browser keeps, and Start
 * Focus.
 *
 * Time and rules were counted by this browser (lib/own-book.js) and stay in
 * it. Only hosts with a rule and a short list of well-known sites are timed;
 * no address, title or page text is ever kept. The forest is the Mac app's
 * when it sends one, otherwise the days this browser itself kept. Numbers that
 * do not exist yet are not shown: no comparison without a week of history, no
 * tree before the first day, no empty tiles. `?at=HH:MM` draws the tree at
 * that time of day, for tests.
 */
import { send } from "../lib/messages.js";
import { PAUSE_STYLES, duration, minutesText, openPageChoices } from "./popup-state.js";
import { alive, joy, mood, moodFor } from "./alive.js";
import { clockOverride, forestFor, todayTree, treeArt, weekStrip } from "./tree.js";
import { drawDayLine, longDate, showTree } from "./tree-view.js";

const $ = (id) => document.getElementById(id);

function h(tag, attrs = {}, ...children) {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value == null || value === false) continue;
    if (key === "class") el.className = value;
    else if (key.startsWith("on")) el.addEventListener(key.slice(2), value);
    else el.setAttribute(key, value === true ? "" : value);
  }
  for (const child of children.flat()) if (child != null && child !== false) el.append(child instanceof Node ? child : document.createTextNode(String(child)));
  return el;
}
const obj = (name, cls = "u-ic") => h("img", { class: cls, src: `icons/${name}.webp`, alt: "" });
const hour = (n) => new Intl.DateTimeFormat(undefined, { hour: "numeric" }).format(new Date(2020, 0, 1, n));
const KIND = { limit: (r) => `Limit of ${duration(r.limitSeconds)} a day`, wait: () => "A pause before it opens", closed: () => "Closed until tomorrow" };
const clock = () => clockOverride(location.search, Date.now()) ?? Date.now();
const ICON = { limit: "hourglass", wait: "pause", closed: "moon" };

let msg = { text: "", tone: "" };

/** The forest this week: only days that happened, today as it stands now. */
function forest(f, tree) {
  const strip = weekStrip(f);
  const right = f.source === "app"
    ? (f.inARow >= 1 ? `${f.inARow} ${f.inARow === 1 ? "day" : "days"} in a row` : null)
    : f.planted >= 1 ? `${f.planted} ${f.planted === 1 ? "tree" : "trees"} here` : "Day one";
  const since = f.source === "browser" && f.trees.length
    ? new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "long" }).format(new Date(Date.UTC(1970, 0, 1 + f.start)))
    : null;
  return h("div", { class: "u-lit op-card" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Your forest"), right ? h("b", { class: "op-gold" }, right) : null),
    h("div", { class: "op-forest", role: "list" }, strip.map((d) => {
      const art = d.today ? tree.art : treeArt(d.kind, 4, d.dry);
      return h("div", { role: "listitem", class: d.today ? "today" : null,
                        "aria-label": d.today ? "Today, growing" : `${d.dry ? "A dry" : "A planted"} ${d.kind}` },
        h("img", { src: `tree/${art}.webp`, alt: "" }), h("span", {}, d.letter));
    })),
    h("p", { class: "op-fine" }, f.source === "app" ? "From the Unlure app on this Mac."
      : since ? `The days this browser kept, since ${since}. A tree for every day.` : "This browser’s first day. A tree is planted for every day it keeps."));
}

/** Time on the sites that pull: the total, hour by hour, last week, and where it went. */
function time(day) {
  const top = Math.max(...day.hours, 1);
  const parts = [
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "On the sites that pull you"), h("b", { class: "op-total", id: "total" }, minutesText(day.totalSeconds))),
    h("div", { class: "op-hours", role: "img", "aria-label": day.peakHour == null ? "No time counted by hour yet"
        : `Time by hour of the day, most between ${hour(day.peakHour)} and ${hour((day.peakHour + 1) % 24)}` },
      day.hours.map((n) => h("i", { class: n <= 0 ? null : n >= top / 2 ? "peak" : "on", style: n > 0 ? `height: ${Math.max(6, Math.round(100 * n / top))}%` : null }))),
    h("div", { class: "op-axis" }, ["0", "6", "12", "18", "24"].map((n) => h("span", {}, n))),
  ];
  // An honest comparison or none: the same weekday a week ago, only when this browser counted it.
  if (Number.isFinite(day.weekAgoSeconds) && Math.abs(day.weekAgoSeconds - day.totalSeconds) >= 60) {
    const less = day.weekAgoSeconds > day.totalSeconds;
    parts.push(h("p", { class: "op-cmp" }, h("b", {}, `${duration(Math.abs(day.weekAgoSeconds - day.totalSeconds))} ${less ? "less" : "more"}`), " than this time last week."));
  } else if (day.peakHour != null) {
    parts.push(h("p", { class: "op-cmp" }, `Most between ${hour(day.peakHour)} and ${hour((day.peakHour + 1) % 24)}.`));
  }
  if (!day.sites.length) {
    parts.push(h("p", { class: "op-empty" }, "Nothing counted yet today. Time on the sites that pull you shows here, counted only while the tab is in front."));
    return h("div", { class: "u-lit op-card" }, parts);
  }
  const most = Math.max(...day.sites.map((x) => x.limitSeconds ?? x.seconds), 1);
  parts.push(h("div", { class: "op-sites" }, h("small", { class: "op-fine" }, "Where it went · counted only while the tab is in front"),
    day.sites.map((x) => h("div", { class: "op-site" },
      h("div", { class: "l" }, h("b", { dir: "ltr" }, x.host),
        h("span", {}, x.limitSeconds ? [h("em", {}, minutesText(x.seconds)), h("i", {}, ` of ${duration(x.limitSeconds)}`)] : minutesText(x.seconds))),
      h("div", { class: "u-bar" }, h("i", { class: x.limitSeconds ? null : "plain",
        style: `width: ${Math.max(2, Math.round(100 * Math.min(1, x.seconds / (x.limitSeconds ?? most))))}%` }))))));
  return h("div", { class: "u-lit op-card" }, parts);
}

function tiles(day) {
  const out = [];
  if (day.walked > 0) out.push(h("div", { class: "u-lit op-tile" }, obj("medal", ""), h("div", {}, h("b", {}, day.walked), h("small", {}, day.walked === 1 ? "time you walked away" : "times you walked away"))));
  if (day.focusSeconds >= 60) out.push(h("div", { class: "u-lit op-tile" }, obj("target", ""), h("div", {}, h("b", {}, duration(day.focusSeconds)), h("small", {}, day.focusCount === 1 ? "in one Focus" : `in ${day.focusCount} Focus sessions`))));
  if (day.shield?.on) out.push(h("div", { class: "u-lit op-tile" }, obj("shield", ""), h("div", {}, h("b", { style: "font-size: 20px; line-height: 1.1" }, "Closed"), h("small", {}, "adult content, right now"))));
  return out.length ? h("div", { class: "op-tiles" }, out) : null;
}

/** This week against last week, day by day, from the days this browser counted. Nothing invented. */
function weekCard(day) {
  const w = day.weeks;
  if (!w || !Array.isArray(w.now)) return null;
  const sum = (days) => days.reduce((n, d) => n + (d.seconds ?? 0), 0);
  const counted = (days) => days.filter((d) => d.seconds != null).length;
  if (counted(w.now) < 2) return null;
  const nowTotal = sum(w.now), beforeTotal = sum(w.before);
  const fair = counted(w.before) >= 3;
  const change = fair && beforeTotal >= 60 ? Math.round(100 * (nowTotal - beforeTotal) / beforeTotal) : null;
  const top = Math.max(...w.now.map((d) => d.seconds ?? 0), ...w.before.map((d) => d.seconds ?? 0), 60);
  const letter = (key) => new Intl.DateTimeFormat("en-GB", { weekday: "narrow" }).format(new Date(`${key}T12:00:00`));
  const bar = (d, cls) => h("i", { class: cls, style: `height: ${d.seconds ? Math.max(4, Math.round(100 * d.seconds / top)) : 0}%`,
                                   title: d.seconds == null ? "Not counted" : minutesText(d.seconds) });
  return h("div", { class: "u-lit op-card op-week" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "This week"),
      change == null ? null : h("b", { class: change <= 0 ? "op-down" : "op-up" }, `${change > 0 ? "+" : "−"}${Math.abs(change)}%`)),
    h("div", { class: "op-wk" }, h("b", { class: "u-serif" }, minutesText(nowTotal)),
      fair ? h("span", {}, `${minutesText(beforeTotal)} the week before`) : h("span", {}, "Last week shows once this browser has counted it")),
    h("div", { class: "op-wbars", role: "img",
               "aria-label": fair ? `${minutesText(nowTotal)} this week against ${minutesText(beforeTotal)} the week before` : `${minutesText(nowTotal)} this week` },
      w.now.map((d, i) => h("div", { class: "d" }, h("div", { class: "pr" }, fair ? bar(w.before[i], "was") : null, bar(d, "now")),
        h("small", {}, letter(d.day))))),
    fair ? h("div", { class: "op-lg" }, h("span", {}, h("i", { class: "now" }), "This week"), h("span", {}, h("i", { class: "was" }), "The week before")) : null);
}

const CAME = { need: "Something I needed", bored: "Bored", break: "A break", habit: "Just habit" };

/** Today's answers to "What did you open it for?": when, where, what for. Only in this browser. */
function cameCard(day) {
  if (!Array.isArray(day.came) || !day.came.length) return null;
  const time = (at) => new Intl.DateTimeFormat(undefined, { hour: "numeric", minute: "2-digit" }).format(new Date(at));
  const need = day.came.filter((c) => c.answer === "need").length;
  return h("div", { class: "u-lit op-card op-came" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "What you came for"), h("small", { class: "op-safe" }, "Only in this browser")),
    day.came.slice().reverse().slice(0, 12).map((c) => h("div", { class: "op-cr" },
      h("span", { class: "t" }, time(c.at)), h("b", {}, CAME[c.answer] ?? c.answer),
      c.host ? h("span", { class: "hst", dir: "ltr" }, c.host) : null)),
    h("p", { class: "op-fine" }, `${need} of ${day.came.length} ${day.came.length === 1 ? "visit was" : "visits were"} for something you needed.`));
}

function rules(day) {
  if (!day.rules.length) return null;
  const used = (host) => day.sites.find((x) => x.host === host)?.seconds ?? 0;
  const detail = (r) => {
    const base = KIND[r.kind]?.(r) ?? "A rule";
    if (r.kind === "limit" && r.limitSeconds) {
      const left = r.limitSeconds - used(r.host);
      return `${base} · ${left > 0 ? `${minutesText(left)} left` : "used today"}`;
    }
    return base;
  };
  return h("div", { class: "u-lit op-card op-rules" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Rules this browser keeps"), h("small", {}, "Add one from the Unlure button on any site")),
    day.rules.map((r) => h("div", { class: "op-rule-w" },
      h("div", { class: "op-rule" }, obj(ICON[r.kind] ?? "lock"),
        h("div", {}, h("b", { dir: "ltr" }, r.host), h("small", {}, detail(r))),
        h("span", { class: "op-kept" }, "Kept"),
        h("button", { type: "button", class: "u-btn quiet small", onclick: () => remove(r.id), "aria-label": `Remove the rule for ${r.host}` }, "Remove")),
      ruleExtra(r))));
}

/** A pause chooses how it asks; a closed site keeps some pages open. */
function ruleExtra(r) {
  if (r.kind === "wait") {
    const style = r.style ?? "breath";
    return h("div", { class: "op-extra" }, h("small", {}, "The pause"),
      h("div", { class: "u-seg", role: "group", "aria-label": `How the pause for ${r.host} asks` }, PAUSE_STYLES.map(([value, name]) =>
        h("button", { type: "button", "aria-pressed": String(style === value), onclick: () => pauseStyle(r.id, value) }, name))));
  }
  if (r.kind === "closed") {
    const allow = r.allow ?? [];
    const choices = openPageChoices(r.host, allow);
    if (!choices.length) return null;
    return h("div", { class: "op-extra" }, h("small", {}, "Still open"),
      h("div", { class: "op-chips", role: "group", "aria-label": `Pages of ${r.host} that stay open` }, choices.map((path) =>
        h("button", { type: "button", class: "u-chip mono", "aria-pressed": String(allow.includes(path)),
                      onclick: () => openPage(r.id, path, !allow.includes(path)) }, path))));
  }
  return null;
}

async function pauseStyle(id, style) {
  const res = await send({ type: "unrotPauseStyle", rule: id, style });
  msg = res?.ok ? { text: "", tone: "" } : { text: "Could not change the pause. Try again.", tone: "warn" };
  load();
}

async function openPage(id, path, on) {
  const res = await send({ type: "unrotAllowPath", rule: id, path, on });
  msg = res?.ok ? { text: on ? `${path} stays open.` : `${path} is closed again.`, tone: "ok" }
    : { text: res?.reason === "locked" ? "During a lock, pages can be closed, not opened." : "Could not change it. Try again.", tone: "warn" };
  load();
}

async function remove(id) {
  const res = await send({ type: "unrotOwnRuleRemove", rule: id });
  msg = res?.ok ? { text: "Rule removed.", tone: "ok" }
    : { text: res?.reason === "locked" ? "Rules can’t be removed during a lock." : "Could not remove the rule. Try again.", tone: "warn" };
  load();
}

async function focus() {
  const res = await send({ type: "unrotOpenApp", what: "focus", minutes: 25 });
  msg = res?.ok ? { text: "Focus is on for 25 minutes.", tone: "ok" } : { text: "Focus could not be started.", tone: "warn" };
  if (res?.ok) joy();
  load();
}

let last = null;          // the last answer, so the tree can grow between answers

/** Today's tree, the day line and the date, from the clock and the forest. */
function drawTree() {
  const now = clock();
  $("date").textContent = longDate(now);
  const f = forestFor(last, now);
  const tree = todayTree(f, now);
  $("treeTitle").textContent = tree.title;
  $("treeLine").textContent = tree.line;
  showTree(tree, "tree/");
  drawDayLine($("dayLine"), tree.part, tree.dayEndHour);
  return { f, tree };
}

async function load() {
  const day = await send({ type: "unrotDay" }, 8000);
  last = day?.ok ? day : null;
  const { f, tree } = drawTree();
  if (!day?.ok) {
    $("cards").replaceChildren(h("div", { class: "u-lit op-card" }, h("p", { class: "op-empty" }, "Unlure did not answer. Reload this page in a moment.")));
    return;
  }
  $("reason").textContent = day.reason ? `“${day.reason}”` : "";
  $("reason").hidden = !day.reason;
  mood(moodFor({ hurt: ["failed", "limited"].includes(day.shield?.status), focus: !!day.focus }));
  const until = day.focus ? new Intl.DateTimeFormat(undefined, { hour: "numeric", minute: "2-digit" }).format(new Date(day.focus.until)) : null;
  $("cards").replaceChildren(...[forest(f, tree), time(day), weekCard(day), tiles(day), cameCard(day), rules(day),
    h("div", { class: "op-foot" },
      until ? h("span", { class: "u-chip", "aria-pressed": "true" }, `Focus is on until ${until}`)
        : h("button", { type: "button", class: "u-btn gold shine tall pill", id: "startFocus", onclick: focus }, obj("target"), "Start Focus · 25 m"),
      h("p", {}, "Kept in this browser. Site names never leave it.")),
    h("p", { class: `op-msg ${msg.tone}`, role: "status" }, msg.text)].filter(Boolean));
}

$("openSettings").addEventListener("click", () => { try { chrome.runtime.openOptionsPage(); } catch { location.href = "settings.html"; } });
alive();
drawTree();
load();
// The numbers move while the page is open: a tab in front adds time every heartbeat.
setInterval(() => { if (document.visibilityState === "visible") load(); }, 30000);
// The tree grows with the clock.
setInterval(() => { if (document.visibilityState === "visible") drawTree(); }, 60000);
