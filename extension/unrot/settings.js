/**
 * Unrot settings: this browser only. It opens on Protect, like the phones
 * (design/unlure-extension-2026-11-29, piece 4): the shield in its ring of
 * adult switches, the verdict, the first open switch opened with one gold
 * "Fix it now", then the rest grouped (adult content, your feeds, this
 * browser). Pictures and people have a view of their own.
 *
 * Lists and checks say where they are edited, so nothing can be changed in
 * two places. While the Mac app manages the browser (`appPresent`), the
 * adult lists are the app's and this page only shows their state. Before any
 * app has connected, the extension is on its own and this page also offers
 * its block list, words and strictness, through the same `update` message
 * and the same worker guards as Hisn's options page: a commitment can be
 * tightened here, never loosened.
 *
 * Messages (unrot/README.md): unrotPopup (app connection, adult layers),
 * unrotPrefs/unrotPrefsSet, unrotPlaces/unrotPlacesSet, unrotCalmSet; and
 * Hisn's getState/update for the adult switches. Calm switches are read from
 * chrome.storage.local `unrotCalm` and changed only through the worker.
 *
 * In Safari on iPhone and iPad (`getState` says `platform: "safari"`) there is
 * no Mac app and no block list in the extension: the app's own Safari
 * blockers close adult sites. There the lists are left out, and the picture
 * and people choices of this device's check are shown instead, saved through
 * the same `update` (ios/UnrotWebExtension/background.js answers it).
 */
import { send } from "../lib/messages.js";
import { appLanguage, resolveLanguage, savePreference, setLanguage, translatePage, initLanguage } from "../lib/i18n.js";
import { parseDomains, restrictionsActive } from "../lib/settings.js";
import { visualPolicyWeakens } from "../lib/policy.js";
import { describeEnforcement } from "../lib/status.js";
import { MAX_PLACES, NEW_TAB, PLACE_OBJECTS, DEFAULT_PLACES, checkPlaces, checkWords, checkedAgo,
         placeUrl, placesSummary, siteHost } from "./settings-model.js";
import { adultSwitches, arcPath, ringArcs, ringSummary } from "./protect.js";

const C = globalThis.UnrotCalm;
const $ = (id) => document.getElementById(id);
const icon = (name) => `icons/${name}.webp`;
function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (key === "class") node.className = value;
    else if (key === "text") node.textContent = value;
    else if (key.startsWith("aria-") || key.startsWith("data-") || key === "role" || key === "for") node.setAttribute(key, value);
    else node[key] = value;
  }
  node.append(...children.filter((c) => c !== null && c !== undefined && c !== false));
  return node;
}
function say(id, text, kind = "") {
  const node = $(id);
  node.textContent = text;
  node.className = `msg${kind ? ` ${kind}` : ""}`;
}

/** The worker's refusals, in Unrot's words. */
function problem(reply) {
  if (reply?.field === "customTerms") return "Some words could not be used. Each needs 4 to 100 characters.";
  switch (reply?.reason) {
    case "locked": return "A commitment is running, so this can’t be loosened until it ends.";
    case "app-managed": return "The Unlure app manages this now. Change it there.";
    case "app-required": return "This needs the Unlure app on your Mac.";
    case "unavailable": return "Unlure didn’t answer. Try again in a moment.";
    case "bad-places": return "One of the places can’t be used. Check its name and address.";
    case "bad-host": return "That isn’t a site name. Try something like youtube.com.";
    case "enforcement-failed": return "Saved, but the browser hasn’t applied it yet. Unlure will keep trying.";
    default: return "Couldn’t save. Try again.";
  }
}

// ── Views ─────────────────────────────────────────────────────────────────
const VIEWS = ["protect", "places", "calm", "look", "language", "about"];
function showView() {
  // "#browser" was the first view's name before Protect.
  const asked = location.hash.slice(1);
  const view = VIEWS.includes(asked) ? asked : "protect";
  for (const id of VIEWS) $(id).hidden = id !== view;
  for (const link of document.querySelectorAll(".side a")) {
    if (link.dataset.view === view) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  }
  closePicker();
}
addEventListener("hashchange", showView);

// ── State ─────────────────────────────────────────────────────────────────
let state = null;          // getState
let popup = null;          // unrotPopup {tabId: null}: shield and app
let prefs = { timePill: true, nudge: true, still: true, reason: "" };
let places = DEFAULT_PLACES.map((p) => ({ ...p }));
let draft = places.map((p) => ({ ...p }));
let calmAll = {};
const addedHosts = new Set();
let busy = false;
const safari = () => state?.platform === "safari";

// ── This browser ──────────────────────────────────────────────────────────
function status(node, kind, text) {
  node.hidden = !text;
  node.className = `u-status ${kind}`;
  node.textContent = text;
}

function shield() {
  if (popup?.ok && popup.shield) return popup.shield;
  if (!state || state.ok === false) return null;
  const enforcement = describeEnforcement(state);
  return { on: enforcement.status === "applied" && state.siteAccess !== false,
           status: state.siteAccess === false ? "limited" : enforcement.status, sites: null,
           words: state.inspectText !== false, pictures: state.inspectVisual === true };
}

const SWITCH_ICON = { sites: "shield", page: "eye", private: "incognito", words: "book", pictures: "eye" };

/** Protect: the ring, the verdict, the first open switch opened with its gold button, the others as rows. */
function renderProtect() {
  const s = shield();
  const switches = adultSwitches({ shield: s, privateWindows: popup?.ok ? popup.privateWindows ?? null : null, safari: safari(),
                                   appManaged: state?.appPresent === true, loading: !popup || !state });
  const sum = ringSummary(switches, { safari: safari() });

  // The ring: one arc per switch around the shield.
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 130 130");
  svg.setAttribute("aria-hidden", "true");
  svg.classList.add("u-switch-ring", sum.tone);
  const track = document.createElementNS(ns, "circle");
  for (const [k, v] of [["cx", 65], ["cy", 65], ["r", 56], ["class", "track"]]) track.setAttribute(k, v);
  svg.append(track);
  for (const arc of ringArcs(switches, switches.length > 1 ? 12 : 0)) {
    const path = document.createElementNS(ns, "path");
    path.setAttribute("d", arc.to - arc.from >= 359 ? "M 65 9 A 56 56 0 1 1 64.99 9" : arcPath(65, 56, arc.from, arc.to));
    path.setAttribute("class", arc.lit ? "lit" : "unlit");
    svg.append(path);
  }
  $("protectRing").querySelector("svg")?.remove();
  $("protectRing").prepend(svg);
  $("protectRing").setAttribute("aria-label", sum.switchesCount);
  $("protectRing").setAttribute("role", "img");
  $("ringCount").textContent = sum.tone === "wait" && !s ? "Checking…" : sum.switchesCount;
  $("ringCount").className = `pr-count ${sum.tone}`;
  $("verdict").textContent = sum.verdict;
  $("verdictStep").textContent = sum.step;
  status($("sideStatus"), sum.tone === "ok" ? "ok" : "warn", sum.tone === "wait" ? "" : sum.tone === "ok" ? "Adult content blocked" : "Adult protection needs a look");

  // The first open switch, opened.
  const next = sum.next;
  const box = $("nextFix");
  box.replaceChildren();
  if (next) {
    const label = next.fix?.kind === "app" ? "Open the Unlure app" : next.fix?.kind === "retry" ? "Check again" : "Fix it now";
    const button = el("button", { type: "button", class: "u-btn gold shine fix-now", id: "fixNow", text: label, disabled: busy || !next.fix });
    button.addEventListener("click", () => fixSwitch(next.fix));
    box.append(el("div", { class: "next" },
      el("div", { class: "head" }, el("img", { class: "e", src: icon(SWITCH_ICON[next.id] ?? "shield"), alt: "" }),
        el("div", { class: "txt" }, el("b", { text: next.title }), el("small", { text: next.id === "private" ? next.sub : next.short })),
        el("span", { class: "tag", text: "Next" })),
      next.fix ? button : null));
  }

  // The others: what each one is, and whether it is on. In Safari the adult sites row says who closes them.
  const rows = switches.filter((x) => x.id !== next?.id).map((x) => el("div", { class: "row" },
    el("img", { class: "e", src: icon(SWITCH_ICON[x.id] ?? "shield"), alt: "" }),
    el("div", { class: "txt" }, el("b", { text: x.title }), el("small", { text: x.sub })),
    el("span", { class: `state ${x.on === true ? "on" : x.on === false ? "off" : "wait"}`, text: x.on === true ? "On" : x.on === false ? "Off" : "…" })));
  if (safari()) {
    rows.unshift(el("div", { class: "row" }, el("img", { class: "e", src: icon("shield"), alt: "" }),
      el("div", { class: "txt" }, el("b", { text: "Adult sites" }),
        el("small", { text: "Closed in all of Safari by the Unlure app’s blockers. Check them in the app." }))));
  } else if (s) {
    const managed = state?.appPresent === true;
    rows.push(el("div", { class: "row quiet" }, el("img", { class: "e", src: icon("book"), alt: "" }),
      el("div", { class: "txt" }, el("b", { text: "Where the lists are edited" }),
        el("small", { text: managed ? "In the Unlure app, Block lists. This page shows what holds here." : "Below, on this browser, until the Unlure app is connected." }))));
  }
  $("switchRows").replaceChildren(...rows);
}

/** One tap on "Fix it now". */
async function fixSwitch(fix) {
  if (!fix || busy) return;
  if (fix.kind === "extensions") {
    try { chrome.tabs.create({ url: `chrome://extensions/?id=${chrome.runtime.id}` }, () => void chrome.runtime.lastError); }
    catch { say("msgFix", "Open the browser’s Extensions page and allow Unlure there.", "err"); }
    return;
  }
  if (fix.kind === "retry") { await Promise.all([loadState(), loadPopup()]); return; }
  if (fix.kind === "app") {
    const reply = await send({ type: "unrotOpenApp", what: "app" });
    say("msgFix", reply?.ok ? "" : "The Unlure app didn’t answer. Open it on your Mac.", reply?.ok ? "" : "err");
    return;
  }
  if (fix.kind === "turnOn" && await update(fix.patch, "msgFix")) loadPopup();
}

function renderBrowser() {
  const managed = state?.appPresent === true;
  renderProtect();

  const app = popup?.ok ? popup.app : null;
  if (safari()) {
    $("appTitle").textContent = "The Unlure app";
    status($("appState"), "ok", "");
    $("appDetail").textContent = "On iPhone and iPad the app closes adult sites in all of Safari. Limits, pauses and Focus set here stay in Safari.";
  } else if (!app) {
    status($("appState"), "warn", "");
    $("appDetail").textContent = popup ? "Unlure didn’t answer. Reopen this page." : "Checking…";
  } else if (app.connected) {
    status($("appState"), "ok", "Connected");
    $("appDetail").textContent = checkedAgo(app.checkedAt);
  } else {
    status($("appState"), "warn", "Not connected");
    $("appDetail").textContent = managed
      ? "The Unlure app hasn’t answered. Open it on your Mac."
      : "This browser is on its own and keeps its own limits, pauses and Focus. The Unlure app adds them across your whole Mac.";
  }

  $("placesSummary").textContent = placesSummary(places);
  $("timePill").checked = prefs.timePill !== false;
  $("timePill").disabled = busy;
  $("nudge").checked = prefs.nudge !== false;
  $("nudge").disabled = busy;
  $("still").checked = prefs.still !== false;
  $("still").disabled = busy;
  if (document.activeElement !== $("reason")) $("reason").value = prefs.reason ?? "";
  $("reasonShown").textContent = prefs.reason ? `“${prefs.reason}”` : "One line in your own words. A closed page shows it to you. Kept in this browser.";
  $("reasonShown").classList.toggle("own", !!prefs.reason);
  $("editReason").textContent = $("reasonEdit").hidden ? (prefs.reason ? "Edit" : "Add") : "Close";

  const locked = state ? restrictionsActive(state) : false;
  const shorts = $("blockShortVideo");
  shorts.checked = state?.blockShortVideo === true;
  shorts.disabled = !state || state.ok === false || busy || (locked && shorts.checked);
  $("shortDetail").textContent = locked && shorts.checked
    ? "Shorts, Reels and Spotlight closed everywhere. Stays on until your commitment ends."
    : "Shorts, Reels and Spotlight closed everywhere";

  renderAlone();
  renderLook();
}

$("timePill").addEventListener("change", async () => {
  const on = $("timePill").checked;
  busy = true; renderBrowser();
  const reply = await send({ type: "unrotPrefsSet", prefs: { timePill: on } });
  busy = false;
  if (reply.ok) { prefs = reply.prefs ?? { ...prefs, timePill: on }; say("msgBrowser", ""); }
  else say("msgBrowser", problem(reply), "err");
  renderBrowser();
});

$("still").addEventListener("change", async () => {
  const on = $("still").checked;
  busy = true; renderBrowser();
  const reply = await send({ type: "unrotPrefsSet", prefs: { still: on } });
  busy = false;
  if (reply.ok) { prefs = reply.prefs ?? { ...prefs, still: on }; say("msgBrowser", ""); }
  else say("msgBrowser", problem(reply), "err");
  renderBrowser();
});
$("nudge").addEventListener("change", async () => {
  const on = $("nudge").checked;
  busy = true; renderBrowser();
  const reply = await send({ type: "unrotPrefsSet", prefs: { nudge: on } });
  busy = false;
  if (reply.ok) { prefs = reply.prefs ?? { ...prefs, nudge: on }; say("msgBrowser", ""); }
  else say("msgBrowser", problem(reply), "err");
  renderBrowser();
});

async function saveReason() {
  const reply = await send({ type: "unrotPrefsSet", prefs: { reason: $("reason").value } });
  if (reply.ok) { prefs = reply.prefs ?? prefs; $("reason").value = prefs.reason ?? ""; say("msgReason", prefs.reason ? "Saved. A closed page will show it." : "Removed."); }
  else say("msgReason", "Keep it to one line of 140 characters.", "err");
}
$("saveReason").addEventListener("click", saveReason);
$("editReason").addEventListener("click", () => {
  const open = $("reasonEdit").hidden;
  $("reasonEdit").hidden = !open;
  $("editReason").setAttribute("aria-expanded", String(open));
  renderBrowser();
  if (open) $("reason").focus();
});
$("reason").addEventListener("keydown", (event) => { if (event.key === "Enter") { event.preventDefault(); saveReason(); } });

$("blockShortVideo").addEventListener("change", async () => {
  const on = $("blockShortVideo").checked;
  busy = true; renderBrowser();
  const reply = await send({ type: "update", patch: { blockShortVideo: on } });
  busy = false;
  if (reply.ok && reply.state) { state = reply.state; say("msgBrowser", ""); }
  else say("msgBrowser", problem(reply), "err");
  renderBrowser();
});

// ── On this browser alone ─────────────────────────────────────────────────
const LISTS = {
  customBlocks: { message: "msgCustomBlocks", kind: "hosts" },
  customTerms: { message: "msgCustomTerms", kind: "words" },
  allowlist: { message: "msgAllowlist", kind: "hosts" },
};
let aloneFilled = false;

function fillList(key) {
  $(key).value = (state?.[key] || []).join("\n");
}

function renderAlone() {
  const alone = !!state && state.ok !== false && state.appPresent !== true && !safari();
  $("alone").hidden = !alone;
  if (!alone) return;
  if (!aloneFilled) {
    aloneFilled = true;
    for (const key of Object.keys(LISTS)) fillList(key);
  }
  const locked = restrictionsActive(state);
  $("lockNote").hidden = !locked;
  $("aloneScope").textContent = locked ? "Commitment running" : "Saved here";
  const strict = state.mode === "strict";
  for (const button of document.querySelectorAll(".seg-mode button")) {
    button.setAttribute("aria-pressed", String((button.dataset.mode === "strict") === strict));
    button.disabled = busy || (locked && strict && button.dataset.mode !== "strict");
  }
  $("modeDetail").textContent = strict
    ? "Strict opens only the sites you allow below. Everything else stays closed."
    : "Standard closes known adult sites and checks the words on a page.";
  $("inspectText").checked = state.inspectText !== false;
  $("inspectText").disabled = busy || (locked && state.inspectText !== false);
  if (document.activeElement !== $("textSensitivity")) $("textSensitivity").value = String(state.textSensitivity ?? 50);
  $("sensitivityValue").textContent = $("textSensitivity").value;
  $("textSensitivity").disabled = busy;
  for (const button of document.querySelectorAll("[data-save]")) button.disabled = busy;
}

async function update(patch, messageId) {
  busy = true; renderBrowser();
  say(messageId, "Saving…");
  const reply = await send({ type: "update", patch });
  busy = false;
  if (reply.ok && reply.state) {
    state = reply.state;
    say(messageId, "Saved", "ok");
  } else {
    say(messageId, problem(reply), "err");
    if (reply.reason === "app-managed") await loadState();
  }
  renderBrowser();
  return reply.ok === true;
}

// ── Pictures and people (Safari) ──────────────────────────────────────────
const LOOK_DEFAULTS = { personBlur: "off", personRegion: "full", personEffect: "solid", personMedia: "both" };
const LOOK_STATUS = {
  disabled: "Picture checks are off.", loading: "Loading the picture models on this device…",
  waiting: "On. The models load when a page has pictures to check.",
  ready: "Ready. Not every picture or video can be read, and unreadable is not the same as safe.",
  failed: "Picture checks are not available here. The word check still runs.",
};
let lookStatus = "";

function renderLook() {
  if (!state || state.ok === false) return;
  const locked = restrictionsActive(state);
  const managed = state.appPresent === true && !safari();
  if (safari()) {
    $("aloneNote").textContent = "Add limits, pauses and Focus from the Unlure button on any site. They are kept in Safari on this device.";
    $("aboutLead").textContent = "Unlure for Safari on this device. The Unlure app closes adult sites; this extension checks inside the page and keeps Safari’s own limits, pauses and Focus.";
    $("privacyDetail").textContent = "Words and pictures are checked on this device and never uploaded. Nothing goes to the app or anywhere else.";
  }
  $("lookVisualDetail").textContent = safari() ? "Checked on this device, nothing uploaded. Adult media stays covered. Experimental."
    : managed ? "Checked in this browser, nothing uploaded. Switched in the Unlure app on your Mac."
    : locked && state.inspectVisual === true ? "Checked in this browser, nothing uploaded. Stays on until your commitment ends."
    : "Checked in this browser, nothing uploaded. Adult media stays covered.";
  $("lookVisual").checked = state.inspectVisual === true;
  $("lookVisual").disabled = busy || managed || (locked && state.inspectVisual === true);
  for (const group of document.querySelectorAll(".seg-look")) {
    const value = state[group.dataset.field] ?? LOOK_DEFAULTS[group.dataset.field];
    const hiding = (state.personBlur ?? "off") !== "off";
    group.hidden = group.dataset.field !== "personBlur" && !hiding;
    for (const button of group.querySelectorAll("button")) {
      button.setAttribute("aria-pressed", String(button.dataset.value === value));
      // During a lock people can be hidden more, never less (the worker checks it again).
      button.disabled = busy || (locked && visualPolicyWeakens(state, { [group.dataset.field]: button.dataset.value }));
    }
  }
  $("lookStatus").textContent = lookStatus;
}

async function loadLookStatus() {
  const reply = await send({ type: "getVisualStatus" });
  lookStatus = LOOK_STATUS[reply?.state] ?? "";
  renderLook();
}

async function updateLook(patch) {
  if (await update(patch, "msgLook")) loadLookStatus();
}
$("lookVisual").addEventListener("change", () => updateLook({ inspectVisual: $("lookVisual").checked }));
for (const group of document.querySelectorAll(".seg-look")) {
  for (const button of group.querySelectorAll("button")) {
    button.addEventListener("click", () => {
      if (busy || button.getAttribute("aria-pressed") === "true") return;
      updateLook({ [group.dataset.field]: button.dataset.value });
    });
  }
}

for (const button of document.querySelectorAll(".seg-mode button")) {
  button.addEventListener("click", () => {
    if (busy || button.getAttribute("aria-pressed") === "true") return;
    update({ mode: button.dataset.mode }, "msgAlone");
  });
}
$("inspectText").addEventListener("change", () => update({ inspectText: $("inspectText").checked }, "msgAlone"));
$("textSensitivity").addEventListener("input", () => { $("sensitivityValue").textContent = $("textSensitivity").value; });
$("textSensitivity").addEventListener("change", () =>
  update({ textSensitivity: Number($("textSensitivity").value) }, "msgAlone"));

for (const button of document.querySelectorAll("[data-save]")) {
  button.addEventListener("click", async () => {
    const key = button.dataset.save;
    const { message, kind } = LISTS[key];
    let value;
    if (kind === "hosts") {
      const parsed = parseDomains($(key).value);
      if (parsed.invalid.length) {
        say(message, `Line ${parsed.invalid.slice(0, 3).join(", ")} ${parsed.invalid.length === 1 ? "isn’t a site name" : "aren’t site names"}. Use names like example.com.`, "err");
        return;
      }
      value = parsed.domains;
    } else {
      const words = checkWords($(key).value);
      if (!words.ok) { say(message, words.message, "err"); return; }
      value = words.words;
    }
    if (await update({ [key]: value }, message)) fillList(key);
  });
}

// ── Your places ───────────────────────────────────────────────────────────
function shownUrl(url) {
  return url === NEW_TAB ? "New tab" : url;
}

function renderPlaces(errors = []) {
  const list = $("placeList");
  list.textContent = "";
  draft.forEach((place, index) => {
    const mine = errors.filter((e) => e.index === index);
    const bad = (field) => mine.some((e) => e.field === field);
    const obj = el("button", { type: "button", class: "obj-btn", "aria-label": `Object for ${place.label || "this place"}: ${place.icon}`,
                               "aria-haspopup": "dialog" }, el("img", { src: icon(place.icon || "globe"), alt: "" }));
    obj.addEventListener("click", () => openPicker(obj, index));
    const label = el("input", { type: "text", value: place.label, maxLength: 40, placeholder: "Name", "aria-label": `Name of place ${index + 1}`,
                                class: bad("label") ? "bad" : "" });
    label.addEventListener("input", () => { draft[index].label = label.value; dirty(); });
    const url = el("input", { type: "text", value: shownUrl(place.url), dir: "ltr", spellcheck: false, placeholder: "example.com or New tab",
                              "aria-label": `Address of place ${index + 1}`, class: bad("url") ? "bad" : "" });
    url.addEventListener("input", () => { draft[index].url = url.value; dirty(); });
    const up = el("button", { type: "button", class: "icon-btn", text: "↑", disabled: index === 0,
                              "aria-label": `Move ${place.label || "this place"} up`, title: "Move up" });
    up.addEventListener("click", () => {
      [draft[index - 1], draft[index]] = [draft[index], draft[index - 1]];
      renderPlaces(); dirty();
    });
    const remove = el("button", { type: "button", class: "icon-btn", text: "×", disabled: draft.length === 1,
                                  "aria-label": `Remove ${place.label || "this place"}`, title: "Remove" });
    remove.addEventListener("click", () => { draft.splice(index, 1); renderPlaces(); dirty(); });
    list.append(el("li", { class: `place${index === 0 ? " first" : ""}` },
      obj,
      el("label", { class: "field" }, el("span", { text: index === 0 ? "Gold button" : `Place ${index + 1}` }), label),
      el("label", { class: "field url" }, el("span", { text: "Address" }), url),
      el("div", { class: "tools" }, up, remove),
      el("p", { class: "err", text: mine.map((e) => e.message).join(" ") })));
  });
  $("addPlace").disabled = draft.length >= MAX_PLACES;
  $("placeCount").textContent = `${draft.length} of ${MAX_PLACES}`;
  renderPreview();
}

function renderPreview() {
  const box = $("placePreview");
  box.textContent = "";
  const named = draft.filter((p) => p.label.trim());
  if (!named.length) return;
  const [first, ...rest] = named;
  box.append(el("span", { class: "go" }, el("img", { src: icon(first.icon), alt: "" }), first.label.trim()));
  for (const place of rest) box.append(el("span", { class: "alt" }, el("img", { src: icon(place.icon), alt: "" }), place.label.trim()));
}

function isDirty() {
  const same = (a, b) => a.label.trim() === b.label.trim() && (placeUrl(a.url) ?? a.url) === b.url && a.icon === b.icon;
  return draft.length !== places.length || draft.some((p, i) => !same(p, places[i]));
}
function dirty() {
  const changed = isDirty();
  $("savePlaces").disabled = !changed;
  $("resetPlaces").hidden = !changed;
  if (changed) say("msgPlaces", "Not saved yet");
  else say("msgPlaces", "");
  renderPreview();
}

$("addPlace").addEventListener("click", () => {
  if (draft.length >= MAX_PLACES) return;
  const used = new Set(draft.map((p) => p.icon));
  draft.push({ label: "", url: "", icon: PLACE_OBJECTS.find((o) => !used.has(o)) ?? "globe" });
  renderPlaces(); dirty();
  $("placeList").lastElementChild?.querySelector("input")?.focus();
});
$("resetPlaces").addEventListener("click", () => {
  draft = places.map((p) => ({ ...p }));
  renderPlaces(); dirty();
});
$("savePlaces").addEventListener("click", async () => {
  const checked = checkPlaces(draft);
  if (!checked.ok) {
    renderPlaces(checked.errors);
    say("msgPlaces", "Some places need a look.", "err");
    return;
  }
  $("savePlaces").disabled = true;
  say("msgPlaces", "Saving…");
  const reply = await send({ type: "unrotPlacesSet", places: checked.places });
  if (reply.ok) {
    places = (reply.places ?? checked.places).map((p) => ({ ...p }));
    draft = places.map((p) => ({ ...p }));
    renderPlaces(); dirty();
    say("msgPlaces", "Saved", "ok");
    renderBrowser();
  } else {
    $("savePlaces").disabled = false;
    say("msgPlaces", problem(reply), "err");
  }
});

// The object picker: one dialog, placed under the button that opened it.
let pickerFor = null;
function openPicker(button, index) {
  const picker = $("picker");
  if (pickerFor?.button === button) { closePicker(); return; }
  pickerFor = { button, index };
  const grid = $("pickerGrid");
  grid.textContent = "";
  for (const name of PLACE_OBJECTS) {
    const choice = el("button", { type: "button", "aria-label": name, title: name,
                                  "aria-pressed": String(draft[index].icon === name) }, el("img", { src: icon(name), alt: "" }));
    choice.addEventListener("click", () => {
      draft[index].icon = name;
      closePicker();
      renderPlaces(); dirty();
      $("placeList").children[index]?.querySelector(".obj-btn")?.focus();
    });
    grid.append(choice);
  }
  picker.hidden = false;
  const rect = button.getBoundingClientRect();
  const rtl = document.documentElement.dir === "rtl";
  picker.style.top = `${rect.bottom + scrollY + 6}px`;
  picker.style.left = rtl ? `${rect.right + scrollX - picker.offsetWidth}px` : `${rect.left + scrollX}px`;
  grid.querySelector("[aria-pressed='true']")?.focus() ?? grid.firstElementChild?.focus();
}
function closePicker() {
  pickerFor = null;
  $("picker").hidden = true;
}
document.addEventListener("pointerdown", (event) => {
  if (pickerFor && !$("picker").contains(event.target) && !pickerFor.button.contains(event.target)) closePicker();
});
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && pickerFor) {
    const { button } = pickerFor;
    closePicker();
    button.focus();
  }
});

// ── Calm pages ────────────────────────────────────────────────────────────
function renderCalm() {
  const list = $("calmList");
  list.textContent = "";
  const hosts = [...new Set([...Object.keys(calmAll), ...addedHosts])].sort();
  if (!hosts.length) {
    list.append(el("p", { class: "empty", text: "No calm pages yet. On a site, open the Unlure button and choose Calm this page, or add a site below." }));
    return;
  }
  for (const host of hosts) {
    const calm = C.cleanCalm(calmAll[host]);
    const { on, of } = C.calmCount(host, calm);
    const site = C.siteFor(host);
    const card = el("div", { class: "u-card calm-site" },
      el("div", { class: "u-row top" },
        el("span", { class: "u-tile" }, el("img", { class: "u-obj", src: icon("globe"), alt: "" })),
        el("div", { class: "u-txt" }, el("b", { text: host }),
          el("small", { text: `${site ? `${site.name} · ` : ""}${on ? `${on} of ${of} on` : "Nothing hidden"}` })),
        on ? el("span", { class: "u-count", text: `${on} / ${of}` }) : null));
    for (const part of C.partsFor(host)) {
      const input = el("input", { type: "checkbox", class: "u-switch", checked: calm[part] });
      input.addEventListener("change", async () => {
        input.disabled = true;
        const reply = await send({ type: "unrotCalmSet", host, part, on: input.checked });
        input.disabled = false;
        if (reply.ok) {
          addedHosts.add(host);
          const next = C.cleanCalm(reply.calm);
          if (Object.values(next).some(Boolean)) calmAll = { ...calmAll, [host]: next };
          else { const { [host]: _gone, ...rest } = calmAll; calmAll = rest; }
          say("msgCalm", "");
          renderCalm();
        } else {
          input.checked = !input.checked;
          say("msgCalm", problem(reply), "err");
        }
      });
      card.append(el("label", { class: "u-row part" }, el("span", { text: C.labelFor(host, part) }), input));
    }
    list.append(card);
  }
}

$("addSite").addEventListener("submit", (event) => {
  event.preventDefault();
  const host = siteHost($("addSiteHost").value);
  if (!host) { say("msgCalm", problem({ reason: "bad-host" }), "err"); return; }
  addedHosts.add(host);
  $("addSiteHost").value = "";
  say("msgCalm", "");
  renderCalm();
});

async function loadCalm() {
  try {
    const got = await chrome.storage.local.get("unrotCalm");
    calmAll = got.unrotCalm && typeof got.unrotCalm === "object" ? got.unrotCalm : {};
  } catch { calmAll = {}; }
  renderCalm();
}

// ── Language ──────────────────────────────────────────────────────────────
let languagePreference = "auto";
function renderLanguage() {
  for (const button of document.querySelectorAll(".seg-lang button")) {
    button.setAttribute("aria-pressed", String(button.dataset.lang === languagePreference));
  }
  const ar = document.documentElement.lang === "ar";
  $("languageDetail").textContent = languagePreference === "auto"
    ? `Follows the browser and the Unlure app: ${ar ? "العربية" : "English"} now`
    : ar ? "العربية, right to left" : "English";
}
async function applyLanguage(preference) {
  const ui = globalThis.chrome?.i18n?.getUILanguage?.() ?? navigator.language ?? "en";
  setLanguage(resolveLanguage(preference, ui, await appLanguage()));
  translatePage(document);
  document.title = "Unlure settings";
  renderLanguage();
}
for (const button of document.querySelectorAll(".seg-lang button")) {
  button.addEventListener("click", async () => {
    languagePreference = button.dataset.lang;
    try { await savePreference(languagePreference); } catch { /* storage refused: still apply for now */ }
    await applyLanguage(languagePreference);
    closePicker();
  });
}

// ── Loading ───────────────────────────────────────────────────────────────
async function loadState() {
  const reply = await send({ type: "getState" });
  state = reply && reply.ok !== false ? reply : { ok: false };
  renderBrowser();
  loadLookStatus();
}
async function loadPopup() {
  popup = await send({ type: "unrotPopup", tabId: null });
  renderBrowser();
}
async function loadPrefs() {
  const reply = await send({ type: "unrotPrefs" });
  if (reply.ok && reply.prefs) prefs = reply.prefs;
  $("timePill").disabled = false;
  $("nudge").disabled = false;
  $("still").disabled = false;
  renderBrowser();
}
async function loadPlaces() {
  const reply = await send({ type: "unrotPlaces" });
  if (reply.ok && Array.isArray(reply.places) && reply.places.length) places = reply.places.map((p) => ({ ...p }));
  draft = places.map((p) => ({ ...p }));
  renderPlaces(); dirty();
  renderBrowser();
}

try {
  chrome.storage.onChanged.addListener((changes, area) => {
    if (area !== "local") return;
    if ("unrotCalm" in changes) { calmAll = changes.unrotCalm.newValue || {}; renderCalm(); }
    if ("unrotPrefs" in changes && changes.unrotPrefs.newValue) { prefs = changes.unrotPrefs.newValue; renderBrowser(); }
    if ("unrotPlaces" in changes && !isDirty()) loadPlaces();
  });
} catch { /* not an extension page */ }

({ preference: languagePreference } = await initLanguage(document).catch(() => ({ preference: "auto" })));
document.title = "Unlure settings";
renderLanguage();
$("version").textContent = chrome.runtime.getManifest?.().version ?? "—";
showView();
renderPlaces();
renderBrowser();
await Promise.all([loadState(), loadPrefs(), loadPlaces(), loadCalm(), loadPopup()]);
// The connection line is a time; keep it true while the page stays open.
setInterval(renderBrowser, 15 * 1000);
setInterval(loadPopup, 60 * 1000);
