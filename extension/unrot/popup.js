/**
 * Unrot's toolbar popup: Today.
 *
 * Today's tree leads, in its jar at the stage for the hour, with the same day
 * line as the phones; beside the date, the adult switches as a small ring.
 * Then the site in front with its time left, the next fix as one opened block,
 * Focus, Help now (the breath flower), and the ways to Today and the app.
 * The site's rules and calm parts, the adult checks and Hide people open as
 * views inside the popup.
 *
 * It works with the Mac app and without it. With the app, rules, time and
 * Focus are the app's. Without it (another computer, an iPhone or iPad, the
 * app closed) this browser keeps its own rule book and the popup offers the
 * same things from there; the worker decides which (worker/own.js).
 *
 * What to show is decided in popup-state.js, protect.js and tree.js, where
 * the tests can see it; this file reads the browser and puts the answers on
 * the page. Every action here goes through the worker, which checks it again.
 *
 * Testing: `unrot/popup.html?tab=<id>` reads that tab instead of the active
 * one, and `?at=HH:MM` draws the tree at that time of day.
 */
import { send } from "../lib/messages.js";
import { quickBlockTarget, restrictionsActive } from "../lib/settings.js";
import { visualPolicyWeakens } from "../lib/policy.js";
import {
  CALM_CHIPS, FOCUS_CHOICES, LIMIT_CHOICES, PEOPLE_CHOICES, chooseView, clockTime, countdown, hiddenText,
  isOwnRule, peopleSummary, plainSummary, quickRuleError, ruleKeeper, ruleSummary, ringText, siteRow, sitesText, tabOverride,
} from "./popup-state.js";
import { adultSwitches, ringSummary } from "./protect.js";
import { clockOverride, forestFor, todayTree } from "./tree.js";
import { drawDayLine, longDate, ringSvg, showTree } from "./tree-view.js";
import { alive, joy, mood, moodFor } from "./alive.js";

const main = document.getElementById("main");
const Calm = globalThis.UnrotCalm;

// Safari on iPhone and iPad shows the popup as a sheet of its own width.
if (/iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.maxTouchPoints > 1 && /Macintosh/.test(navigator.userAgent))) {
  document.body.style.width = "auto";
  document.body.style.minWidth = "320px";
}

let tab = null;            // { id, url }
let state = null;          // getState
let reply = null;          // unrotPopup
let dayReply = null;       // unrotDay: this browser's kept days, and the app's forest when it sends one
let visual = null;         // getVisualStatus
let hidden = null;         // pictures hidden on the page, counted here
let view = "main";         // main | site | checks | people
let blockNote = { text: "", tone: "" };
let ruleNote = { text: "", tone: "" };
let calmNote = { text: "", tone: "" };
let ruleAdded = null;      // the kind the app was just asked for, shown in place of the rows
let peopleNote = "";
let appNote = { text: "", tone: "" };
let fixNote = { text: "", tone: "" };
let focusMinutes = 25;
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

const obj = (name) => h("img", { class: "u-ic", src: `icons/${name}.webp`, alt: "", "aria-hidden": "true" });
const chev = () => h("span", { class: "u-chev", "aria-hidden": "true" }, "›");
const txt = (title, sub) => h("div", { class: "u-txt" }, h("b", {}, title), sub ? h("small", {}, sub) : null);

/** A row: a div, or a button when it opens or does something. */
function row({ id, lead, title, sub, trail, onclick, disabled, label }) {
  const tag = onclick ? "button" : "div";
  return h(tag, { id, class: "u-row", type: onclick ? "button" : null, onclick, disabled, "aria-label": label },
    lead, txt(title, sub), trail ? h("span", { class: "trail" }, trail) : null);
}

function group(name, scope, back, scopeOn) {
  return h("div", { class: "u-eb" },
    back ? h("button", { type: "button", id: "back", class: "back", onclick: back, "aria-label": `Back from ${name}` },
      h("span", { "aria-hidden": "true" }, "‹"), name) : h("span", {}, name),
    scope ? h("em", { class: scopeOn ? "on" : null }, scope) : null);
}

const card = (...rows) => h("div", { class: "u-lit" }, ...rows);
const note = (n) => h("p", { class: `note ${n.tone || ""}`, role: "status" }, n.text || "");
const chip = (attrs, ...children) => h("button", { type: "button", class: "u-chip", ...attrs }, ...children);

function ring(fraction, text) {
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 120 120");
  for (const [cls, offset] of [["tr", null], ["fi", 326.7 * (1 - Math.max(0, Math.min(1, fraction)))]]) {
    const c = document.createElementNS(ns, "circle");
    c.setAttribute("class", cls);
    for (const [k, v] of [["cx", 60], ["cy", 60], ["r", 52]]) c.setAttribute(k, v);
    if (offset != null) c.style.strokeDashoffset = offset;
    svg.append(c);
  }
  return h("div", { class: "u-ring", "aria-hidden": "true" }, svg, h("span", {}, text));
}

const alone = () => reply?.app?.alone === true;
const connected = () => reply?.app?.connected === true;

// ── Sections ─────────────────────────────────────────────────────────────

/** The adult switches as the worker reports them, and the ring's words. */
function switchesNow() {
  const safari = state?.platform === "safari" || reply?.shield?.scope === "safari";
  const switches = adultSwitches({ shield: reply?.shield ?? null, privateWindows: reply?.privateWindows ?? null, safari,
                                   appManaged: state?.appPresent === true, loading: !settled });
  return { switches, sum: ringSummary(switches, { safari }) };
}

/**
 * The next fix, opened: the first adult switch that is open, with one gold
 * button; when every switch is closed, the Mac app that stopped answering.
 */
function nextSection() {
  const { sum } = switchesNow();
  const next = sum.next;
  if (next) {
    const icon = { sites: "shield", page: "eye", private: "incognito", words: "book", pictures: "eye" }[next.id] ?? "shield";
    const label = next.fix?.kind === "app" ? "Open Unlure" : next.fix?.kind === "retry" ? "Check again" : "Fix it";
    const action = next.fix ? h("button", { type: "button", id: `fix-${next.id}`, class: "u-btn gold shine fix", disabled: busy,
                                            onclick: () => fix(next.fix) }, label) : null;
    return [h("div", { class: "u-lit next", id: "next" }, obj(icon),
      h("div", { class: "u-txt" }, h("b", {}, next.short), h("small", {}, next.next)), action), note(fixNote)];
  }
  const needs = reply?.needs ?? [];
  if (needs.some((n) => n.kind === "app")) {
    return [h("div", { class: "u-lit next quiet", id: "next" }, obj("laptop"),
      h("div", { class: "u-txt" }, h("b", {}, "The Mac app is not answering"),
        h("small", {}, alone() ? "Its rules are paused. This browser carries on alone." : "Rules, limits and Focus are paused")),
      h("button", { type: "button", id: "need-app", class: "u-btn stone small", onclick: () => load(true) }, "Retry")), note(fixNote)];
  }
  return fixNote.text ? [note(fixNote)] : [];
}

/** One tap on the gold button of the next fix. */
async function fix(what) {
  if (busy || !what) return;
  if (what.kind === "extensions") {
    // Safari has no extensions page to open: the switch is in its page menu.
    if (inSafari()) {
      fixNote = { text: what.topic === "private" ? "Settings, Safari, Extensions, Unlure, Allow in Private Browsing."
        : "Page menu, Unlure, Always Allow on Every Website.", tone: "" };
      render();
    }
    else openExtensionPage();
    return;
  }
  if (what.kind === "retry") { await load(true); return; }
  if (what.kind === "app") { await openApp("app"); return; }
  if (what.kind !== "turnOn") return;
  busy = true;
  fixNote = { text: "Turning it on…", tone: "" };
  render();
  const result = await send({ type: "update", patch: what.patch });
  busy = false;
  if (result?.ok) { state = result.state ?? state; fixNote = { text: "", tone: "" }; await refresh(); joy(); }
  else fixNote = { text: result?.reason === "app-managed" ? "The Unlure app manages this. Change it there."
    : "Could not turn it on. Try again from the settings.", tone: "warn" };
  render();
}

/** The site in front: one row, opening the rest of the site. */
function siteSection() {
  const row = siteRow(reply);
  if (!row) return [];
  return [h("button", { type: "button", id: "go-site", class: "u-lit site-row", onclick: () => go("site"),
                        "aria-label": `${row.host}: ${row.sub}. ${row.chip}` },
    obj("globe"),
    h("div", { class: "u-txt" }, h("b", { dir: "ltr" }, row.host), h("small", {}, row.sub)),
    h("span", { class: `u-chip small${row.lit ? " lit" : ""}`, "aria-hidden": "true" }, row.chip))];
}

function checksView(web) {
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
  if (shield?.scope === "safari") {
    // In Safari on iPhone and iPad the site list is the app's content blockers, not this extension.
    return [
      group("Adult checks", web ? "This page" : "Safari", () => go("main")),
      card(
        row({ lead: obj("shield"), title: "Adult sites", sub: "Closed by the Unlure app’s Safari blockers. Check them in the app." }),
        row({ lead: obj("book"), title: "Words on the page", sub: "Unlure’s list, checked on this device", trail: layer(true) }),
        row({ lead: obj("eye"), title: "Pictures and video", sub: "Checked on this device, nothing uploaded", trail: layer(pics) }),
      ),
      note({ text: "Picture checks and hiding people are set in the extension’s settings." }),
      card(row({ id: "open-settings-all", lead: obj("dial"), title: "All settings", trail: chev(), onclick: openSettings })),
    ];
  }
  return [
    group("Adult checks", web ? "This page" : "This browser", () => go("main")),
    card(
      row({ lead: obj("shield"), title: "Site list", sub: sitesText(shield?.sites), trail: layer(true) }),
      row({ lead: obj("book"), title: "Words on the page", sub: "Unlure’s list and your own words",
            trail: layer(shield?.words ?? state?.inspectText !== false) }),
      row({ lead: obj("eye"), title: "Pictures and video", sub: "Checked on this device, nothing uploaded", trail: picturesTrail }),
      row({ id: "go-people", lead: obj("people"), title: "Hide people", sub: peopleSummary(people), trail: chev(),
            onclick: () => go("people") }),
    ),
    note({ text: "These run on every page. They are changed in the settings, never switched off from here." }),
    card(row({ id: "open-settings-all", lead: obj("dial"), title: "All settings", trail: chev(), onclick: openSettings })),
  ];
}

/** This site: the ring or an object, the host, one sentence, and what can be done about it. */
function siteCard(kind) {
  const site = reply.site;
  // A rule shows its own numbers whatever else is going on (a Focus, say).
  const sum = site.rule ? ruleSummary(site) : null;
  const plain = sum ? null : plainSummary(reply);
  const today = site.todaySeconds;
  const lead = sum ? ring(sum.fraction, sum.ring)
    : site.distracting ? ring(0, today == null ? "–" : ringText(today)) : obj("globe");
  const lines = [];
  if (site.walkedAway > 0) {
    lines.push(h("div", { class: "site-line" }, obj("medal"),
      h("span", {}, "Walked away ", h("b", {}, `${site.walkedAway} ${site.walkedAway === 1 ? "time" : "times"}`), " today")));
  }
  if (isOwnRule(site.rule)) {
    lines.push(h("div", { class: "site-line" }, h("span", {}, "This rule is kept in this browser"),
      h("button", { type: "button", id: "rule-remove", class: "u-btn quiet small", disabled: busy, onclick: () => removeRule(site.rule.id) }, "Remove")));
  }
  // Safari on iPhone and iPad keeps no block list in this extension; the app has it.
  const target = state?.platform === "safari" ? { ok: false } : quickBlockTarget(tab?.url, state);
  if (target.ok) {
    lines.push(h("div", { class: "site-line" }, h("span", {}, "Never want it again?"),
      h("button", { type: "button", id: "block", class: "u-btn stone small", disabled: busy, onclick: blockSite,
                    "aria-label": `Block ${target.host} for good` }, "Block for good")));
  } else if (target.reason === "blocked") {
    lines.push(h("div", { class: "site-line" }, h("span", {}, "On your block list")));
  }
  return h("div", { class: "u-lit site" },
    h("div", { class: "site-top" }, lead,
      h("div", { class: "txt" },
        h("div", { class: "host" }, reply.tab.host),
        h("div", { class: "say" }, sum ? sum.title : plain.title ?? "No rule here yet"),
        h("div", { class: "det" }, sum ? sum.detail : plain.detail))),
    ...lines);
}

const APP_RULES = [
  { kind: "limit", icon: "hourglass", title: "Limit to 30 m a day", done: "Limit of 30 m a day" },
  { kind: "wait", icon: "pause", title: "Pause before it opens", done: "A pause before it opens" },
  { kind: "feeds", icon: "eye", title: "Hide its feed", done: "Its feed hidden" },
];

function rulesSection() {
  const keeper = ruleKeeper(reply);
  if (keeper === "app") {
    if (ruleAdded) {
      const q = APP_RULES.find((x) => x.kind === ruleAdded);
      return [group("Add a rule", "Stricter only"),
        card(h("div", { class: "u-row done" }, obj("medal"), txt(`${q.done}: added`, "Unlure puts it in place in a moment. Change it in the app.")))];
    }
    return [group("Add a rule", "Stricter only"),
      card(...APP_RULES.map((q) => row({ id: `q-${q.kind}`, lead: obj(q.icon), title: q.title, trail: chev(), disabled: busy,
                                         onclick: () => addRule(q.kind) }))),
      note(ruleNote)];
  }
  return [group("Add a rule", "Kept in this browser"),
    card(
      row({ lead: obj("hourglass"), title: "Limit for a day",
            trail: LIMIT_CHOICES.map((m) => chip({ id: `q-limit-${m}`, class: "u-chip small", disabled: busy,
                                                   "aria-label": `Limit to ${m} minutes a day`, onclick: () => addRule("limit", m) },
                                                 m < 60 ? `${m} m` : `${m / 60} h`)) }),
      row({ id: "q-wait", lead: obj("pause"), title: "Pause before it opens", sub: "Ten seconds and one question", trail: chev(),
            disabled: busy, onclick: () => addRule("wait") }),
      row({ id: "q-closed", lead: obj("moon"), title: "Close it until tomorrow", trail: chev(), disabled: busy,
            onclick: () => addRule("closed") }),
    ),
    note(ruleNote)];
}

/** Calm chips: one tap hides a part on every page of this site. */
function calmSection() {
  const host = reply?.tab?.host;
  if (!host || !reply.calm || !Calm) return [];
  const parts = Calm.partsFor(host);
  const on = parts.filter((part) => reply.calm[part] === true).length;
  return [
    group("Calm this site", `${on} of ${parts.length} hidden`, null, on > 0),
    h("div", { class: "chips", role: "group", "aria-label": "Hide on this site" }, parts.map((part) =>
      chip({ id: `calm-${part}`, "aria-pressed": String(reply.calm[part] === true), title: Calm.labelFor(host, part),
             onclick: () => setCalm(part, reply.calm[part] !== true) }, CALM_CHIPS[part] ?? part))),
    note(calmNote),
  ];
}

/** Focus and Breathe work from any page, with the app or alone. */
function focusSection() {
  if (!connected() && !alone()) return [];
  // Help now: the breath flower, the app's own when it is there (Breathe, before 29 Nov).
  const breathe = h("button", { type: "button", id: "act-breathe", class: "u-btn stone tall", disabled: busy, onclick: breatheNow },
    obj("lifebuoy"), "Help now");
  if (reply.focus) {
    const f = reply.focus;
    return [h("div", { class: "u-lit gold focus-on" },
      h("div", { class: "top" }, obj("target"),
        h("div", {}, h("b", {}, f.title || "Focus is on"), h("small", {}, `The sites that pull you are closed until ${clockTime(f.until)}`)),
        h("span", { class: "u-num", id: "focusLeft" }, countdown(f.until, Date.now()))),
      h("div", { class: f.own ? "btns" : "btns one" }, breathe,
        f.own ? h("button", { type: "button", id: "focus-end", class: "u-btn quiet", disabled: busy, onclick: endFocus }, "End early") : null)),
      note(appNote)];
  }
  return [
    h("div", { class: "minutes", role: "group", "aria-label": "Focus length" }, h("span", { class: "u-eb" }, "Focus"),
      FOCUS_CHOICES.map((m) => chip({ id: `focus-${m}`, class: "u-chip small", "aria-pressed": String(focusMinutes === m),
                                      onclick: () => { focusMinutes = m; render(); } }, `${m} m`))),
    h("div", { class: "btns" },
      h("button", { type: "button", id: "act-focus", class: "u-btn gold shine tall", disabled: busy,
                    onclick: () => startFocus() }, obj("target"), `Start Focus · ${focusMinutes} m`),
      breathe),
    note(appNote),
  ];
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
  return [group("Hide people", "A viewing choice", () => go("checks")), card(...segs),
          note({ text: why, tone: unavailable ? "warn" : "" })];
}

/** Today in this browser, and the app when it is there or the settings when it is not. */
function foot() {
  return [h("div", { class: "foot" },
    h("button", { type: "button", id: "open-day", class: "link", onclick: () => openPage("unrot/day.html") }, "Today in this browser ›"),
    connected()
      ? h("button", { type: "button", id: "open-app", class: "link", disabled: busy, onclick: () => openApp("app") }, "Open Unlure ›")
      : h("button", { type: "button", id: "open-settings", class: "link", onclick: openSettings }, "Settings ›"))];
}

// ── Render ───────────────────────────────────────────────────────────────

/** The clock the tree follows: now, or the `?at=HH:MM` a test asked for. */
const clock = () => clockOverride(location.search, Date.now()) ?? Date.now();

/** Today's tree, the day line, the date, and the ring of adult switches. */
function renderToday() {
  const now = clock();
  document.getElementById("date").textContent = longDate(now);
  const { switches, sum } = switchesNow();
  const known = settled || !!reply;
  const tone = known ? sum.tone : "wait";
  const pill = document.getElementById("go-checks");
  pill.className = `ringpill ${tone}`;
  document.getElementById("ring").replaceChildren(ringSvg(switches, tone, { size: 20, stroke: 3 }));
  document.getElementById("ringText").textContent = view === "checks" ? "Back" : known && sum.tone !== "wait" ? sum.count : "Checking…";
  pill.setAttribute("aria-label", view === "checks" ? "Back to today" : `Adult switches: ${known ? sum.switchesCount : "checking"}. ${sum.verdict}`);
  pill.setAttribute("aria-expanded", String(view === "checks"));

  const tree = todayTree(forestFor(dayReply ?? { since: reply?.life?.since }, now), now);
  document.getElementById("treeTitle").textContent = tree.title;
  document.getElementById("treeLine").textContent = tree.line;
  showTree(tree, "tree/");
  drawDayLine(document.getElementById("dayLine"), tree.part, tree.dayEndHour);
  // The tree follows what is true: steadier gold while a Focus runs, still while an adult layer needs repair, rest at night.
  if (reply) mood(moodFor({ hurt: ["failed", "limited"].includes(reply.shield?.status), focus: !!reply.focus }));
  document.body.dataset.view = view;
}

function render() {
  const kind = chooseView(reply);
  const web = kind !== "nonweb";
  renderToday();
  if (!reply && !state) { main.replaceChildren(); return; }
  const focusId = document.activeElement?.id;
  let parts;
  if (view === "people") parts = peopleView();
  else if (view === "checks") parts = checksView(web);
  else if (view === "site" && reply && web) {
    parts = [group("This site", null, () => go("main")), siteCard(kind), note(blockNote)];
    if (!reply.site.rule && kind !== "focus") parts.push(...rulesSection());
    parts.push(...calmSection());
  } else {
    parts = [];
    if (reply && web) parts.push(...siteSection());
    if (blockNote.text) parts.push(note(blockNote));   // after a block the tab is the block page
    parts.push(...nextSection());
    if (reply) parts.push(...focusSection());
    parts.push(...foot());
  }
  main.replaceChildren(...parts);
  if (focusId) document.getElementById(focusId)?.focus();
}

function go(next) {
  const from = view;
  view = next === "site" && chooseView(reply) === "nonweb" ? "main" : next;
  peopleNote = "";
  render();
  const first = view === "main" ? document.getElementById(from === "site" ? "go-site" : "go-checks")
    : document.getElementById(from === "people" ? "go-people" : "back");
  first?.focus();
}

// ── Actions ──────────────────────────────────────────────────────────────

async function refresh() {
  const next = await send({ type: "unrotPopup", tabId: tab?.id ?? null }, 8000);
  if (next?.ok) reply = next;
}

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
    blockNote = { text: result?.reason === "app-managed" ? "Your block list is kept in the Unlure app."
      : result?.reason === "locked" ? "Your block list can’t change during a lock."
      : "Could not block this site. Try again.", tone: "warn" };
  }
  render();
}

async function addRule(kind, minutes) {
  if (busy || !reply?.tab?.host) return;
  const own = ruleKeeper(reply) === "own";
  busy = true;
  ruleNote = { text: own ? "Adding…" : "Asking Unlure…", tone: "" };
  render();
  const result = await send({ type: "unrotQuickRule", host: reply.tab.host, kind, ...(minutes ? { minutes } : {}), ...(own ? { own: true } : {}) });
  if (result?.ok) {
    ruleNote = { text: "", tone: "" };
    // A rule kept here holds at once, so show it; the app adds its own on its next turn.
    if (own) await refresh(); else ruleAdded = kind;
    joy();
  } else ruleNote = { text: quickRuleError(result?.reason), tone: "warn" };
  busy = false;
  render();
  main.querySelector(".done")?.setAttribute("tabindex", "-1");
  main.querySelector(".done")?.focus();
}

async function removeRule(id) {
  if (busy) return;
  busy = true;
  render();
  const result = await send({ type: "unrotOwnRuleRemove", rule: id });
  if (result?.ok) { await refresh(); blockNote = { text: "", tone: "" }; }
  else blockNote = { text: result?.reason === "locked" ? "Rules can’t be removed during a lock." : "Could not remove the rule. Try again.", tone: "warn" };
  busy = false;
  render();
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
  // Shown at once; a refusal puts it back.
  const before = reply.calm;
  reply = { ...reply, calm: { ...reply.calm, [part]: on } };
  calmNote = { text: "", tone: "" };
  render();
  const result = await send({ type: "unrotCalmSet", host: reply.tab.host, part, on });
  if (result?.ok) { reply = { ...reply, calm: result.calm }; if (on) joy(); }
  else { reply = { ...reply, calm: before }; calmNote = { text: "Could not save. Try again.", tone: "warn" }; }
  render();
}

function openPage(path) {
  try { chrome.tabs.create({ url: chrome.runtime.getURL(path) }, () => { void chrome.runtime.lastError; window.close(); }); }
  catch { /* the page is also in the settings */ }
}

function openSettings() {
  try { chrome.runtime.openOptionsPage(); } catch { openPage("unrot/settings.html"); }
}

/** Breathe: the app's own breath when it is there, this extension's page when it is not. */
async function breatheNow() {
  if (busy) return;
  if (!connected()) { openPage("unrot/breathe.html"); return; }
  busy = true;
  appNote = { text: "Opening Unlure…", tone: "" };
  render();
  const result = await send({ type: "unrotOpenApp", what: "breathe" });
  busy = false;
  if (result?.ok) { window.close(); return; }
  openPage("unrot/breathe.html");
}

async function startFocus() {
  if (busy) return;
  busy = true;
  appNote = { text: "Starting Focus…", tone: "" };
  render();
  const result = await send({ type: "unrotOpenApp", what: "focus", minutes: focusMinutes });
  if (!result?.ok) {
    busy = false;
    appNote = { text: result?.reason === "no-app" ? "Unlure did not answer. Nothing was started." : "Focus could not be started from here.", tone: "warn" };
    render();
    return;
  }
  // This browser's own Focus is on at once; the app starts its own as soon as it has the request.
  for (let i = 0; i < (result.local ? 1 : 10); i++) {
    if (!result.local) await new Promise((resolve) => setTimeout(resolve, 400));
    await refresh();
    if (reply?.focus) break;
  }
  busy = false;
  appNote = reply?.focus ? { text: "", tone: "" } : { text: "Unlure has the request. Focus shows here once it starts.", tone: "" };
  if (reply?.focus) joy();
  render();
}

async function endFocus() {
  if (busy) return;
  busy = true;
  render();
  await send({ type: "unrotFocusEnd" });
  await refresh();
  busy = false;
  render();
}

async function openApp(what) {
  if (busy) return;
  busy = true;
  appNote = { text: "Opening Unlure…", tone: "" };
  render();
  const result = await send({ type: "unrotOpenApp", what });
  busy = false;
  if (result?.ok) { window.close(); return; }
  appNote = { text: result?.reason === "no-app" ? "Unlure did not answer." : "Unlure could not be opened from here.", tone: "warn" };
  render();
}

const inSafari = () => { try { return chrome.runtime.getURL("").startsWith("safari-web-extension://"); } catch { return false; } };
function openExtensionPage() {
  try { chrome.tabs.create({ url: `chrome://extensions/?id=${chrome.runtime.id}` }, () => void chrome.runtime.lastError); }
  catch { /* The browser's own menu still has it. */ }
}

document.getElementById("go-checks").addEventListener("click", () => go(view === "checks" ? "main" : "checks"));
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && view !== "main") { event.preventDefault(); go(view === "people" ? "checks" : "main"); }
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

let settled = false;       // both the state and the Unlure reply have come back (or failed for good)
async function load(force = false) {
  if (force) { reply = null; render(); }
  const [gotState, gotReply, gotVisual, gotDay] = await Promise.all([
    ask({ type: "getState" }).then((s) => { if (s?.ok !== false) { state = s; render(); } return s; }),
    ask({ type: "unrotPopup", tabId: tab?.id ?? null }, 8000),
    ask({ type: "getVisualStatus" }),
    ask({ type: "unrotDay" }, 8000),
  ]);
  dayReply = gotDay?.ok ? gotDay : null;
  state = gotState?.ok === false ? null : gotState;
  reply = gotReply?.ok ? gotReply : null;
  visual = gotVisual?.ok === false ? null : gotVisual;
  settled = true;
  render();
  document.body.dataset.settled = "true";
}

alive();
renderToday();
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
  settle = setTimeout(() => { refresh().then(render); }, 700);
});
// The tree grows with the clock while the popup stays open.
setInterval(renderToday, 60 * 1000);
setInterval(() => {
  const left = document.getElementById("focusLeft");
  if (left && reply?.focus) {
    if (reply.focus.until <= Date.now()) load();
    else left.textContent = countdown(reply.focus.until, Date.now());
  }
}, 1000);
