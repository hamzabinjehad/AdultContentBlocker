/**
 * Your day in this browser: the time on the sites that pull, hour by hour,
 * the walk-aways and the Focus, and the rules this browser keeps itself.
 *
 * Everything here was counted by this browser (lib/own-book.js) and stays in
 * it. Only hosts with a rule and a short list of well-known sites are timed;
 * no address, title or page text is ever kept. Numbers that do not exist yet
 * are not shown: no comparison without a week of history, no empty tiles.
 */
import { send } from "../lib/messages.js";
import { duration, jarFile } from "./popup-state.js";
import { alive, joy, mood, moodFor, show } from "./alive.js";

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
const ICON = { limit: "hourglass", wait: "pause", closed: "moon" };

let msg = { text: "", tone: "" };

function sites(day) {
  if (!day.sites.length) {
    return h("div", { class: "u-lit op-card" }, h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Where it went")),
      h("p", { class: "op-empty" }, "Nothing counted yet today. Time on the sites that pull you shows here, counted only while the tab is in front."));
  }
  const most = Math.max(...day.sites.map((s) => s.limitSeconds ?? s.seconds), 1);
  return h("div", { class: "u-lit op-card" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Where it went"), h("small", {}, "Counted only while the tab is in front")),
    day.sites.map((s) => h("div", { class: "op-site" },
      h("div", { class: "l" }, h("b", { dir: "ltr" }, s.host),
        h("span", {}, s.limitSeconds ? [h("em", {}, duration(s.seconds)), h("i", {}, ` of ${duration(s.limitSeconds)}`)] : duration(s.seconds))),
      h("div", { class: "u-bar" }, h("i", { class: s.limitSeconds ? null : "plain",
        style: `width: ${Math.max(2, Math.round(100 * Math.min(1, s.seconds / (s.limitSeconds ?? most))))}%` })))));
}

function hours(day) {
  const top = Math.max(...day.hours, 1);
  return h("div", { class: "u-lit op-card" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Through the day"),
      day.peakHour == null ? null : h("small", {}, `Most between ${hour(day.peakHour)} and ${hour((day.peakHour + 1) % 24)}`)),
    h("div", { class: "op-hours", role: "img", "aria-label": "Time by hour of the day" },
      day.hours.map((n, i) => h("i", { class: n <= 0 ? null : i === day.peakHour ? "peak" : "on", style: n > 0 ? `height: ${Math.max(6, Math.round(100 * n / top))}%` : null }))),
    h("div", { class: "op-axis" }, ["0", "6", "12", "18", "24"].map((n) => h("span", {}, n))));
}

function tiles(day) {
  const out = [];
  if (day.walked > 0) out.push(h("div", { class: "u-lit op-tile" }, obj("medal", ""), h("div", {}, h("b", {}, day.walked), h("small", {}, day.walked === 1 ? "time you walked away" : "times you walked away"))));
  if (day.focusSeconds >= 60) out.push(h("div", { class: "u-lit op-tile" }, obj("target", ""), h("div", {}, h("b", {}, duration(day.focusSeconds)), h("small", {}, day.focusCount === 1 ? "in one Focus" : `in ${day.focusCount} Focus sessions`))));
  if (day.shield?.on) out.push(h("div", { class: "u-lit op-tile" }, obj("shield", ""), h("div", {}, h("b", { style: "font-size: 20px; line-height: 1.1" }, "Closed"), h("small", {}, "adult content, right now"))));
  return out.length ? h("div", { class: "op-tiles" }, out) : null;
}

function rules(day) {
  if (!day.rules.length) return null;
  return h("div", { class: "u-lit op-card" },
    h("div", { class: "op-head" }, h("span", { class: "op-eb" }, "Rules kept in this browser"), h("small", {}, "Add one from the Unlure button on any site")),
    day.rules.map((r) => h("div", { class: "op-rule" }, obj(ICON[r.kind] ?? "lock"),
      h("div", {}, h("b", { dir: "ltr" }, r.host), h("small", {}, KIND[r.kind]?.(r) ?? "A rule")),
      h("button", { type: "button", class: "u-btn quiet small", onclick: () => remove(r.id) }, "Remove"))));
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

async function load() {
  const day = await send({ type: "unrotDay" }, 8000);
  $("date").textContent = new Intl.DateTimeFormat(undefined, { weekday: "long", day: "numeric", month: "long" }).format(new Date());
  if (!day?.ok) {
    $("total").textContent = "–";
    $("lead").textContent = "Unlure did not answer. Reload this page in a moment.";
    return;
  }
  $("total").textContent = duration(day.totalSeconds);
  const lead = $("lead");
  lead.replaceChildren("on the sites that pull you.");
  // An honest comparison or none: the same weekday a week ago, only when this browser counted it.
  if (Number.isFinite(day.weekAgoSeconds) && Math.abs(day.weekAgoSeconds - day.totalSeconds) >= 60) {
    const less = day.weekAgoSeconds > day.totalSeconds;
    lead.append(" ", h("b", {}, `${duration(Math.abs(day.weekAgoSeconds - day.totalSeconds))} ${less ? "less" : "more"}`), " than this time last week.");
  }
  if (day.reason) lead.append(h("br"), h("span", { class: "u-serif", style: "color: var(--gold-text); font-size: 17px" }, `“${day.reason}”`));
  show(jarFile({ shield: day.shield, life: { days: day.days } }));
  mood(moodFor({ hurt: ["failed", "limited"].includes(day.shield?.status), focus: !!day.focus }));
  const until = day.focus ? new Intl.DateTimeFormat(undefined, { hour: "numeric", minute: "2-digit" }).format(new Date(day.focus.until)) : null;
  $("cards").replaceChildren(...[sites(day), hours(day), tiles(day), rules(day),
    h("div", { class: "op-foot" },
      h("p", {}, "Kept in this browser. Site names never leave it."),
      until ? h("span", { class: "u-chip", "aria-pressed": "true" }, `Focus is on until ${until}`)
        : h("button", { type: "button", class: "u-btn gold shine tall", onclick: focus }, obj("target"), "Start Focus · 25 m")),
    h("p", { class: `op-msg ${msg.tone}`, role: "status" }, msg.text)].filter(Boolean));
}

$("openSettings").addEventListener("click", () => { try { chrome.runtime.openOptionsPage(); } catch { location.href = "settings.html"; } });
alive();
load();
// The numbers move while the page is open: a tab in front adds time every heartbeat.
setInterval(() => { if (document.visibilityState === "visible") load(); }, 30000);
