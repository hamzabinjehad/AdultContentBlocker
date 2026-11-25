/**
 * Unrot's toolbar popup.
 *
 * The Shield (adult content) is always first: the status line, then what was
 * checked on this page. Then this site: block it, its time and rule from the
 * Unrot app, the quick rules and calm switches. Two small views open inside
 * the popup: Hide people and Calm this page. Focus 25 m, Breathe and Open
 * Unrot ask the Mac app to act, through the worker and the bridge.
 *
 * What to show is decided in popup-state.js, where the tests can see it; this
 * file reads the browser and puts the answers on the page. Every action here
 * goes through the worker, which checks it again.
 *
 * Testing: `unrot/popup.html?tab=<id>` reads that tab instead of the active one.
 */
import { send } from "../lib/messages.js";
import { quickBlockTarget, restrictionsActive } from "../lib/settings.js";
import { visualPolicyWeakens } from "../lib/policy.js";
import {
  CALM_LABELS, PEOPLE_CHOICES, calmSummary, chooseView, clockTime, countdown, hiddenText, peopleSummary,
  quickRuleError, ruleSummary, sitesText, statusLine, tabOverride,
} from "./popup-state.js";

const main = document.getElementById("main");
const statusEl = document.getElementById("status");

let tab = null;            // { id, url }
let state = null;          // getState
let reply = null;          // unrotPopup
let visual = null;         // getVisualStatus
let hidden = null;         // pictures hidden on the page, counted here
let view = "main";         // main | people | calm
let blockNote = { text: "", tone: "" };
let ruleNote = { text: "", tone: "" };
let ruleAdded = null;      // the kind just added, shown in place of the rows
let peopleNote = "";
let appNote = { text: "", tone: "" };
let busy = false;

// ── Building blocks ──────────────────────────────────────────────────────

function h(tag, attrs = {}, ...children) {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value == null || value === false) continue;
    if (key === "class") el.className = value;
    else if (key.startsWith("on")) el.addEventListener(key.slice(2), value);
    else if (value === true) el.setAttribute(key, "");
    else el.setAttribute(key, value);
  }
  for (const child of children.flat()) {
    if (child == null || child === false) continue;
    el.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return el;
}

const tile = (name) => h("span", { class: "u-tile", "aria-hidden": "true" }, h("img", { class: "u-obj", src: `icons/${name}.webp`, alt: "" }));
const chev = () => h("span", { class: "u-chev", "aria-hidden": "true" }, "›");
const txt = (title, sub) => h("div", { class: "u-txt" }, h("b", {}, title), sub ? h("small", {}, sub) : null);

/** A row: a div, or a button when it opens or does something. */
function row({ id, lead, title, sub, trail, onclick, disabled, label }) {
  const tag = onclick ? "button" : "div";
  return h(tag, { id, class: "u-row", type: onclick ? "button" : null, onclick, disabled, "aria-label": label },
    lead, txt(title, sub), trail ? h("span", { class: "trail" }, trail) : null);
}

function group(name, scope, back) {
  return h("div", { class: "u-eb" },
    back ? h("button", { type: "button", id: "back", class: "back", onclick: back, "aria-label": `Back from ${name}` },
      h("span", { "aria-hidden": "true" }, "‹"), name) : h("span", {}, name),
    scope ? h("em", {}, scope) : null);
}

const card = (...rows) => h("div", { class: "u-card" }, ...rows);
const note = (n) => h("p", { class: `note ${n.tone || ""}`, role: "status" }, n.text || "");

function ring(fraction, text) {
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 120 120");
  for (const [cls, offset] of [["tr", null], ["fi", 326.7 * (1 - Math.max(0, Math.min(1, fraction)))]]) {
    const c = document.createElementNS(ns, "circle");
    c.setAttribute("class", cls);
    for (const [k, v] of [["cx", 60], ["cy", 60], ["r", 50]]) c.setAttribute(k, v);
    if (offset != null) c.style.strokeDashoffset = offset;
    svg.append(c);
  }
  return h("div", { class: "u-ring", "aria-hidden": "true" }, svg, h("span", {}, text));
}

// ── Sections ─────────────────────────────────────────────────────────────

function needsSection() {
  const needs = reply?.needs ?? [];
  if (!needs.length) return [];
  const rows = [];
  if (needs.some((n) => n.kind === "app")) {
    rows.push(row({ lead: tile("bolt"), title: "Unrot is not answering", sub: "Rules, limits and Focus are paused",
      trail: h("button", { type: "button", id: "need-app", class: "u-btn gold small", onclick: () => load(true) }, "Retry") }));
  }
  if (needs.some((n) => n.kind === "private")) {
    rows.push(row({ lead: tile("moon"), title: "Private windows are not covered",
      sub: "Unrot can’t see inside them",
      trail: h("button", { type: "button", id: "need-private", class: "u-btn small", onclick: openExtensionPage }, "Allow") }));
  }
  return [group("Needs you", rows.length === 1 ? "1 thing" : `${rows.length} things`), card(...rows)];
}

function checksSection(web) {
  const shield = reply?.shield;
  const on = shield?.on === true;
  const layer = (enabled) => enabled
    ? h("span", { class: on ? "u-ok" : "off" }, on ? (web ? "Clear" : "On") : "Checking")
    : h("span", { class: "off" }, "Off");
  const pics = shield?.pictures ?? state?.inspectVisual === true;
  const shown = hiddenText(web ? hidden : null, pics);
  const picturesTrail = !web ? layer(pics)
    : shown.kind === "count" ? h("span", { class: "u-count" }, shown.text)
    : shown.kind === "off" ? h("span", { class: "off" }, shown.text)
    : h("span", { class: on ? "u-ok" : "off" }, on ? shown.text : "Checking");
  const people = state ?? reply?.people ?? {};
  return [
    group("Adult checks", web ? "This page" : "This browser"),
    card(
      row({ lead: tile("shield"), title: "Site list", sub: sitesText(shield?.sites), trail: layer(true) }),
      row({ lead: tile("book"), title: "Words on the page", sub: "Unrot’s list and your own words",
            trail: layer(shield?.words ?? state?.inspectText !== false) }),
      row({ lead: tile("eye"), title: "Pictures and video", sub: "On this Mac, nothing uploaded", trail: picturesTrail }),
      row({ id: "go-people", lead: tile("people"), title: "Hide people", sub: peopleSummary(people), trail: chev(),
            onclick: () => go("people") }),
    ),
  ];
}

function siteRow(kind) {
  const target = quickBlockTarget(tab?.url, state);
  let trail = null;
  if (target.ok) {
    trail = h("button", { type: "button", id: "block", class: "u-btn small", disabled: busy, onclick: blockSite,
                          "aria-label": `Block ${target.host}` }, "Block");
  } else if (target.reason === "blocked") {
    trail = h("span", { class: "off" }, "Blocked");
  }
  const sub = kind === "plain" && reply?.app?.connected ? "Not counted · nothing to do here"
    : target.reason === "app-managed" ? "Blocked sites are added in the Unrot app" : "This site";
  return row({ lead: tile("globe"), title: reply.tab.host, sub, trail });
}

function calmRow() {
  const sum = calmSummary(reply.calm);
  return row({ id: "go-calm", lead: tile("eye"), title: "Calm this page", sub: sum.text,
               trail: [h("span", { class: sum.count.startsWith("0 ") ? "off" : "u-count" }, sum.count), chev()], onclick: () => go("calm") });
}

function siteSection(kind) {
  const site = reply.site;
  const out = [];
  if (kind === "focus") {
    const f = reply.focus;
    out.push(group("Focus", `Until ${clockTime(f.until)}`),
      card(row({ lead: tile("target"), title: f.title || "Focus is on", sub: "Ending early follows what you chose",
                 trail: h("span", { class: "u-num", id: "focusLeft" }, countdown(f.until, Date.now())) })));
  }
  const rows = [siteRow(kind)];
  if (kind === "limited") {
    const sum = ruleSummary(site);
    rows.push(row({ lead: ring(sum.fraction, sum.ring), title: sum.title, sub: sum.detail }));
    if (site.walkedAway > 0) {
      rows.push(row({ lead: tile("medal"), title: `Walked away ${site.walkedAway} ${site.walkedAway === 1 ? "time" : "times"} today`,
                      sub: "Each one is counted as a win" }));
    }
  }
  if (kind === "suggest") {
    const today = site.todaySeconds;
    rows.push(row({ lead: ring(0, today == null ? "–" : `${Math.floor(today / 60)} m`),
                    title: today == null ? "Time not known" : `${Math.floor(today / 60)} m today`, sub: "No rule yet" }));
  }
  if (["limited", "suggest"].includes(kind) || (kind === "focus" && site.distracting)) rows.push(calmRow());
  out.push(group("This site"), card(...rows), note(blockNote));
  if (kind === "suggest") out.push(...quickRules());
  return out;
}

const QUICK = [
  { kind: "limit", icon: "hourglass", title: "Limit to 30 m a day", done: "Limit of 30 m a day" },
  { kind: "wait", icon: "pause", title: "Pause before it opens", done: "A pause before it opens" },
  { kind: "feeds", icon: "eye", title: "Hide its feed", done: "Its feed hidden" },
];

function quickRules() {
  const connected = reply.app?.connected === true;
  if (ruleAdded) {
    const q = QUICK.find((x) => x.kind === ruleAdded);
    return [group("Add a rule", "Stricter only"),
      card(h("div", { class: "u-row done" }, tile("medal"), txt(`${q.done}: added`, "Unrot puts it in place in a moment. Change it in the app.")))];
  }
  const rows = QUICK.map((q) => row({ id: `q-${q.kind}`, lead: tile(q.icon), title: q.title, trail: chev(), disabled: !connected || busy,
                                       onclick: () => addRule(q.kind) }));
  const why = connected ? ruleNote : { text: "Rules are added by the Unrot app, which is not answering.", tone: "warn" };
  return [group("Add a rule", "Stricter only"), card(...rows), note(why)];
}

function peopleView() {
  const current = state ?? {};
  const people = { personBlur: current.personBlur ?? "off", personRegion: current.personRegion ?? "full",
                   personEffect: current.personEffect ?? "solid" };
  const supported = visual?.supportedPersonModes;
  const unavailable = !state || visual?.available === false;
  const segs = Object.entries(PEOPLE_CHOICES).map(([field, { label, options }]) => {
    const id = `seg-${field}`;
    return h("div", { class: "u-row col" },
      h("span", { class: "lbl", id }, label),
      h("div", { class: "u-seg", role: "group", "aria-labelledby": id }, options.map(([value, name]) => {
        const weakens = restrictionsActive(current) && visualPolicyWeakens(current, { [field]: value });
        const notHere = field === "personBlur" && Array.isArray(supported) && !supported.includes(value);
        return h("button", { type: "button", id: `p-${field}-${value}`, "aria-pressed": String(people[field] === value),
                             disabled: unavailable || weakens || notHere,
                             onclick: () => setPeople(field, value) }, name);
      })));
  });
  const why = unavailable ? "Pictures can’t be checked in this browser, so people can’t be hidden here."
    : restrictionsActive(current) ? "During a lock, people can be hidden more, not less." : peopleNote;
  return [group("Hide people", "A viewing choice", () => go("main")), card(...segs),
          note({ text: why, tone: unavailable ? "warn" : "" })];
}

function calmView() {
  const calm = reply?.calm ?? {};
  const host = reply?.tab?.host ?? "";
  const rows = Object.entries(CALM_LABELS).map(([part, label]) => {
    const id = `calm-${part}`;
    return h("label", { class: "u-row", for: id }, h("div", { class: "u-txt" }, h("b", {}, label)),
      h("input", { type: "checkbox", role: "switch", class: "u-switch", id, checked: calm[part] === true,
                   onchange: (e) => setCalm(part, e.currentTarget.checked) }));
  });
  return [group("Hide on this site", `Every ${host} page`, () => go("main")), card(...rows), note(ruleNote)];
}

/** Focus 25 m and Breathe, which work from any page; during Focus only Breathe. */
function actions(kind) {
  if (reply?.app?.connected !== true) return [];
  const breathe = h("button", { type: "button", id: "act-breathe", class: "u-btn", disabled: busy,
                                onclick: () => openApp("breathe") }, "Breathe");
  const row = kind === "focus"
    ? h("div", { class: "btns one" }, breathe)
    : h("div", { class: "btns" }, h("button", { type: "button", id: "act-focus", class: "u-btn gold", disabled: busy,
                                               onclick: () => openApp("focus", { minutes: 25 }) }, "Focus 25 m"), breathe);
  return [row, note(appNote)];
}

/** The way into the app itself, at the foot of every view. */
function foot() {
  if (reply?.app?.connected !== true) return [];
  return [h("div", { class: "pin" }, row({ id: "open-app", lead: null, title: "Open Unrot", sub: "Rules, limits and the Shield",
                                         trail: chev(), disabled: busy, onclick: () => openApp("app") }))];
}

// ── Render ───────────────────────────────────────────────────────────────

function render() {
  const line = !settled && !reply && !state ? { tone: "wait", text: "Checking protection" } : statusLine(reply, state);
  statusEl.className = `u-status ${line.tone}`;
  statusEl.textContent = line.text;
  if (!reply && !state) { main.replaceChildren(); return; }

  const kind = chooseView(reply);
  if (view === "calm" && kind === "nonweb") view = "main";
  const focusId = document.activeElement?.id;
  let parts;
  if (view === "people") parts = peopleView();
  else if (view === "calm") parts = calmView();
  else {
    parts = [...needsSection(), ...checksSection(kind !== "nonweb")];
    if (reply && kind !== "nonweb") parts.push(...siteSection(kind));
    // After a block the tab moves to the block page; say what happened anyway.
    else if (blockNote.text) parts.push(note(blockNote));
    if (kind !== "suggest") parts.push(...actions(kind));
  }
  parts.push(...foot());
  main.replaceChildren(...parts);
  if (focusId) document.getElementById(focusId)?.focus();
}

function go(next) {
  const from = view;
  view = next;
  peopleNote = "";
  ruleNote = { text: "", tone: "" };
  render();
  const first = next === "main" ? document.getElementById(`go-${from}`) : document.getElementById("back");
  first?.focus();
}

// ── Actions ──────────────────────────────────────────────────────────────

async function blockSite() {
  const target = quickBlockTarget(tab?.url, state);
  if (!target.ok || busy) return;
  busy = true;
  blockNote = { text: "Blocking…", tone: "" };
  render();
  let result = await send({ type: "update", patch: { customBlocks: target.customBlocks } });
  if (result?.reason === "unavailable") {
    // A slow rule re-read can outlast the wait. Read back before saying it failed.
    for (let i = 0; i < 6 && !result?.ok; i++) {
      await new Promise((resolve) => setTimeout(resolve, 1500));
      const now = await ask({ type: "getState" });
      if (quickBlockTarget(tab?.url, now).reason === "blocked") result = { ok: true, state: now };
    }
  }
  busy = false;
  if (result?.ok) {
    state = result.state ?? state;
    blockNote = { text: `${target.host} is on your block list.`, tone: "ok" };
  } else {
    blockNote = { text: result?.reason === "app-managed" ? "Your block list is kept in the Unrot app."
      : result?.reason === "locked" ? "Your block list can’t change during a lock."
      : "Could not block this site. Try again.", tone: "warn" };
  }
  render();
}

async function addRule(kind) {
  if (busy || !reply?.tab?.host) return;
  busy = true;
  ruleNote = { text: "Asking Unrot…", tone: "" };
  render();
  const result = await send({ type: "unrotQuickRule", host: reply.tab.host, kind });
  busy = false;
  if (result?.ok) { ruleAdded = kind; ruleNote = { text: "", tone: "" }; }
  else ruleNote = { text: quickRuleError(result?.reason), tone: "warn" };
  render();
  main.querySelector(".done")?.setAttribute("tabindex", "-1");
  main.querySelector(".done")?.focus();
}

/** Shown at once, saved in order; a refusal puts the old choice back. */
let peopleSaves = Promise.resolve();
function setPeople(field, value) {
  if (!state || state[field] === value) return;
  const before = state[field];
  state = { ...state, [field]: value };
  peopleNote = "";
  render();
  peopleSaves = peopleSaves.then(async () => {
    const result = await send({ type: "update", patch: { [field]: value } });
    if (result?.ok) return;
    if (state[field] === value) state = { ...state, [field]: before };
    peopleNote = result?.reason === "locked" ? "During a lock, people can be hidden more, not less." : "Could not save. Try again.";
    render();
  });
}

async function setCalm(part, on) {
  if (!reply?.tab?.host) return;
  const result = await send({ type: "unrotCalmSet", host: reply.tab.host, part, on });
  if (result?.ok) { reply = { ...reply, calm: result.calm }; ruleNote = { text: "", tone: "" }; }
  else ruleNote = { text: "Could not save. Try again.", tone: "warn" };
  render();
}

/**
 * Ask the Unrot app to do something in front of the person: start Focus,
 * breathe, or open. The app does it the way its own buttons do; the popup
 * only says whether it was asked. A started Focus shows here once the app
 * has it; the rest happen in the app, so the popup steps aside.
 */
async function openApp(what, extra = {}) {
  if (busy) return;
  busy = true;
  appNote = { text: what === "focus" ? "Starting Focus…" : "Opening Unrot…", tone: "" };
  render();
  const result = await send({ type: "unrotOpenApp", what, ...extra });
  busy = false;
  if (!result?.ok) {
    appNote = { text: result?.reason === "no-app" ? "Unrot did not answer. Nothing was started."
      : "Unrot could not be opened from here.", tone: "warn" };
    render();
    return;
  }
  if (what !== "focus") { window.close(); return; }
  // The app starts Focus as soon as it has the request; look again until it shows.
  for (let i = 0; i < 10; i++) {
    await new Promise((resolve) => setTimeout(resolve, 400));
    const next = await send({ type: "unrotPopup", tabId: tab?.id ?? null }, 8000);
    if (next?.ok) { reply = next; if (next.focus) break; }
  }
  appNote = reply?.focus ? { text: "", tone: "" } : { text: "Unrot has the request. Focus shows here once it starts.", tone: "" };
  render();
}

function openExtensionPage() {
  try { chrome.tabs.create({ url: `chrome://extensions/?id=${chrome.runtime.id}` }, () => void chrome.runtime.lastError); }
  catch { /* The browser's own menu still has it. */ }
}

document.getElementById("gear").addEventListener("click", () => {
  try { chrome.runtime.openOptionsPage(); } catch { /* no options page in this browser */ }
});
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && view !== "main") { event.preventDefault(); go("main"); }
});

// ── Reading the browser ──────────────────────────────────────────────────

async function activeTab() {
  const forced = tabOverride(location.search);
  try {
    if (forced != null) return await chrome.tabs.get(forced);
    const [found] = await chrome.tabs.query({ active: true, currentWindow: true });
    return found ?? null;
  } catch { return null; }
}

/** Hidden pictures on the page, in every frame. Null when the page can't be read. */
async function countHidden(tabId) {
  try {
    const results = await chrome.scripting.executeScript({
      target: { tabId, allFrames: true },
      func: () => document.querySelectorAll('[data-hisn-visual="adult-hidden"],[data-hisn-visual="person-hidden"]').length,
    });
    return results.reduce((n, r) => n + (Number.isInteger(r?.result) ? r.result : 0), 0);
  } catch { return null; }
}

/**
 * Ask the worker, again after a short wait when it did not answer: a worker
 * that is starting up (or restarting) drops the first message.
 */
async function ask(msg, timeout, tries = 3) {
  for (let i = 1; ; i++) {
    const answer = await send(msg, timeout);
    if (answer?.reason !== "unavailable" || i >= tries) return answer;
    await new Promise((resolve) => setTimeout(resolve, 400 * i));
  }
}

let settled = false;       // both the state and the Unrot reply have come back (or failed for good)
async function load(force = false) {
  if (force) { reply = null; render(); }
  const [gotState, gotReply, gotVisual] = await Promise.all([
    ask({ type: "getState" }).then((s) => { if (s?.ok !== false) { state = s; render(); } return s; }),
    ask({ type: "unrotPopup", tabId: tab?.id ?? null }, 8000),
    ask({ type: "getVisualStatus" }),
  ]);
  state = gotState?.ok === false ? null : gotState;
  reply = gotReply?.ok ? gotReply : null;
  visual = gotVisual?.ok === false ? null : gotVisual;
  settled = true;
  render();
  document.body.dataset.settled = "true";
}

tab = await activeTab();
if (tab?.id != null && /^https?:/i.test(tab.url || "")) countHidden(tab.id).then((n) => { hidden = n; render(); });
await load();

// The Shield's own state changes (a rule re-read, a block added) show at once.
// The worker is asked again once a burst of state writes settles (a rule
// re-read writes several times; a heartbeat once every thirty seconds).
let settle = null;
chrome.storage.onChanged.addListener((changes, area) => {
  if (area !== "local" || !changes.state?.newValue) return;
  state = changes.state.newValue;
  render();
  clearTimeout(settle);
  settle = setTimeout(() => {
    send({ type: "unrotPopup", tabId: tab?.id ?? null }, 8000).then((r) => { if (r?.ok) { reply = r; render(); } });
  }, 700);
});
setInterval(() => {
  const left = document.getElementById("focusLeft");
  if (left && reply?.focus) {
    if (reply.focus.until <= Date.now()) load();
    else left.textContent = countdown(reply.focus.until, Date.now());
  }
}, 1000);
