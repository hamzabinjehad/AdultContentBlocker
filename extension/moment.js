/**
 * The moment page: a pause before a site opens, or a site closed by a rule
 * (its hours, its limit, its opens for the day, a Focus).
 *
 * It shows what the worker stored for this tab and nothing else: the page it
 * replaced is never read, and the rule itself lives in the macOS app. Walking
 * away is always the gold button, and it goes somewhere the person chose.
 */

import { initLanguage, t, locale } from "./lib/i18n.js";
import { clock } from "./lib/distraction.js";
import { breathe, dressPlaceButton, fillPlacesRow, flower, isNewTab, loadPlaces } from "./unrot/blocked.js";
import { EDITION } from "./edition.js";

await initLanguage();

const $ = (id) => document.getElementById(id);
const ask = (type, extra = {}) => chrome.runtime.sendMessage({ type, ...extra }).catch(() => null);
/** An answer from the worker, or null after `ms`: leaving must never hang on the app. */
const askWithin = (ms, type, extra) => Promise.race([ask(type, extra), new Promise((resolve) => setTimeout(() => resolve(null), ms))]);
const CIRCUMFERENCE = 326.7;
const ANSWERS = ["need", "bored", "break", "habit"];
const OBJECT = { focus: "target", limitReached: "hourglass", noOpensLeft: "pause", scheduled: "moon", blocked: "moon" };

function leave() {
  // A blank new tab in place of this one; closing the last tab would close the window.
  chrome.tabs.create({}).then(() => window.close()).catch(() => window.close());
}

/** Somewhere the person chose, in a new tab, and this one closes behind it.
 *  Closing (not navigating) lets the worker forget this tab's moment. */
function goTo(place) {
  chrome.tabs.create(isNewTab(place) ? {} : { url: place.url }).then(() => window.close()).catch(() => window.close());
}

/** "1 h", "1 h 5 m", "12 m": a day's time, in whole minutes. */
function spent(seconds) {
  const minutes = Math.max(0, Math.round(seconds / 60));
  const h = Math.floor(minutes / 60), m = minutes % 60;
  if (!h) return t("moment.dur.m", m);
  return m ? t("moment.dur.hm", h, m) : t("moment.dur.h", h);
}

function timeOfDay(ms) {
  return new Date(ms).toLocaleTimeString(locale() ?? (document.documentElement.lang || undefined), { hour: "numeric", minute: "2-digit" });
}

/** 15:32 for a Focus under an hour, 1:15:32 above. */
function countdown(seconds) {
  const total = Math.max(0, Math.ceil(seconds));
  if (total < 3600) return clock(total);
  const h = Math.floor(total / 3600);
  return `${h}:${clock(total - h * 3600).padStart(5, "0")}`;
}

function setObject(name) {
  $("obj").src = `unrot/icons/${name}.webp`;
}

function ownCard(label, text) {
  $("own").hidden = !text;
  $("ownLabel").textContent = text ? label : "";
  $("ownText").textContent = text || "";          // the person's own words: text, never markup
}

async function show(info) {
  $("rule").textContent = info.ruleName || "";
  if (info.mode === "wait") wait(info); else await closed(info).catch(() => {});
  // Shown once the gold button knows where it goes: no flash of another label.
  $("moment").dataset.mode = info.mode === "wait" ? "wait" : info.reason;
}

/* ── A pause first ───────────────────────────────────────────────────────── */

/** The line a "type it" pause asks for, and whether what was typed matches it. */
const typedLine = (host) => `I choose to open ${host} now`;
const sameLine = (typed, line) => typed.replace(/\s+/g, " ").trim().toLowerCase() === line.toLowerCase();

function wait(info) {
  // Unlure's own pauses come in three kinds: the breath flower, a line typed out, or a plain wait.
  const style = EDITION === "unrot" && ["type", "wait"].includes(info.style) ? info.style : "breath";
  setObject("pause");
  $("title").textContent = t("moment.wait.title", info.host);
  $("detail").textContent = style === "type" ? "Type the line below to open it. Leaving takes one click."
    : style === "wait" ? "It opens when the ring is full. Leaving is always one click."
    : t(EDITION === "unrot" ? "moment.wait.flower" : "moment.wait.detail");
  ownCard(t("moment.ownLabel"), info.own);

  // The question can be answered with a tap or the keys 1 to 4. The answer
  // goes to the app when the person leaves or opens: its key and the rule,
  // counted in the day's tally there, never the page.
  const answers = $("answers");
  let picked = null;
  const pick = (button) => {
    for (const b of answers.children) b.setAttribute("aria-pressed", String(b === button));
    picked = button.dataset.answer;
  };
  ANSWERS.forEach((id, i) => {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "mo-chip";
    b.setAttribute("aria-pressed", "false");
    b.setAttribute("aria-keyshortcuts", String(i + 1));
    b.dataset.answer = id;
    b.textContent = t(`moment.answer.${id}`);
    b.addEventListener("click", () => pick(b));
    answers.append(b);
  });
  answers.hidden = false;
  document.addEventListener("keydown", (e) => {
    if (e.altKey || e.ctrlKey || e.metaKey || !/^[1-4]$/.test(e.key)) return;
    const b = answers.children[Number(e.key) - 1];
    if (b) { pick(b); b.focus(); }
  });

  const primary = $("primary"), open = $("open");
  primary.textContent = t("moment.wait.close", info.host);
  // Closing the pause instead of opening is a walk-away: the app counts it as
  // a win for today ("Walked away 4 times today" in the popup).
  primary.onclick = async () => {
    primary.disabled = true;
    await askWithin(1500, "unrotMoment", { action: "walkAway", answer: picked });
    leave();
  };
  open.hidden = false;
  open.disabled = true;
  $("foot").textContent = info.opensLeft === null ? "" : t("moment.wait.opensLeft", info.opensLeft);

  if (style === "type") {
    // No timer: the site opens once the line is typed, letter by letter (pasting is refused).
    const line = typedLine(info.host);
    const box = document.createElement("label");
    box.className = "mo-type";
    const say = document.createElement("small");
    say.textContent = "Type this";
    const want = document.createElement("q");
    want.textContent = line;
    const input = document.createElement("input");
    input.type = "text";
    input.autocomplete = "off";
    input.spellcheck = false;
    input.setAttribute("aria-label", `Type: ${line}`);
    input.addEventListener("paste", (e) => e.preventDefault());
    input.addEventListener("drop", (e) => e.preventDefault());
    box.append(say, want, input);
    $("side").replaceChildren(box);
    open.textContent = t("moment.wait.open", info.openMinutes);
    input.addEventListener("input", () => {
      const ok = sameLine(input.value, line);
      open.disabled = !ok;
      box.classList.toggle("ok", ok);
    });
    input.addEventListener("keydown", (e) => { if (e.key === "Enter" && !open.disabled) open.click(); });
    open.onclick = async () => {
      open.disabled = true;
      if (picked) await askWithin(1500, "unrotMoment", { action: "answer", answer: picked });
      const reply = await ask("distractionOpen");
      if (!reply?.ok) { $("foot").textContent = t("moment.appMissing"); open.disabled = false; }
    };
    return;
  }
  if (style === "wait") info = { ...info, seconds: Math.max(30, info.seconds) };

  $("ring").hidden = false;
  $("ringUnit").hidden = false;
  const fill = $("ringFill");
  const started = Date.now();
  // Unrot's own flower breathes inside the ring while the seconds count: in
  // for four as it opens, out for six as it closes.
  if (EDITION === "unrot" && style === "breath") {
    $("ring").classList.add("mo-flower");
    const canvas = document.createElement("canvas");
    canvas.setAttribute("aria-hidden", "true");
    $("ring").insertBefore(canvas, $("ringNumber"));
    const bloom = flower(canvas);
    const breath = (inhale) => { bloom.to(inhale ? 1 : 0, inhale ? 4000 : 6000); setTimeout(() => breath(!inhale), inhale ? 4000 : 6000); };
    requestAnimationFrame(() => breath(true));
  }
  const tick = () => {
    const left = info.seconds - (Date.now() - started) / 1000;
    // At zero the number steps aside; the flower goes on breathing.
    $("ringNumber").textContent = left > 0 ? String(Math.ceil(left)) : "";
    if (left <= 0) $("ringUnit").hidden = true;
    fill.style.strokeDashoffset = String(CIRCUMFERENCE * Math.max(0, left / info.seconds));
    if (left <= 0) {
      open.textContent = t("moment.wait.open", info.openMinutes);
      open.disabled = false;
      return;
    }
    open.textContent = t("moment.wait.openIn", info.openMinutes, Math.ceil(left));
    setTimeout(tick, 250);
  };
  tick();
  open.onclick = async () => {
    open.disabled = true;
    if (picked) await askWithin(1500, "unrotMoment", { action: "answer", answer: picked });
    const reply = await ask("distractionOpen");
    if (!reply?.ok) { $("foot").textContent = t("moment.appMissing"); open.disabled = false; }
  };
}

/* ── Closed: its hours, its limit, its opens, a Focus ────────────────────── */

let factTimer = null;

/** The right column: when it opens again, or what is left of a Focus. With
 *  nothing true to say there, the painted glass. */
function fact(info) {
  clearTimeout(factTimer);
  const big = $("factBig"), small = $("factSmall");
  const say = (b, s) => {
    big.textContent = b; small.textContent = s;
    big.hidden = small.hidden = false;
    $("art").hidden = true;
  };
  if (info.reason === "focus" && info.until) {
    const tick = () => {
      const left = (info.until - Date.now()) / 1000;
      say(countdown(left), t("moment.fact.focusLeft"));
      if (left > 0) factTimer = setTimeout(tick, 1000);
    };
    tick();
  } else if (info.reason === "limitReached" && Number.isFinite(info.limitSeconds)) {
    // "1 h · of 1 h used today", and the sites that used it.
    say(spent(info.usedSeconds), t("moment.fact.ofUsed", spent(info.limitSeconds)));
    showHosts(info.hosts);
  } else if (info.reason === "noOpensLeft") {
    say("0", t("moment.fact.noOpens"));
  } else if (info.until) {
    say(timeOfDay(info.until), t("moment.fact.opensAgain"));
  } else {
    big.hidden = small.hidden = true;
    $("art").hidden = false;
  }
}

/** Up to three sites with their time, under the limit's numbers. Hosts are
 *  shown as text, left to right in either language. */
function showHosts(hosts) {
  $("factHosts")?.remove();
  if (!Array.isArray(hosts) || !hosts.length) return;
  const list = document.createElement("div");
  list.id = "factHosts";
  list.style.display = "grid";
  list.style.gap = "2px";
  const label = document.createElement("small");
  label.textContent = t("moment.fact.usedBy");
  list.append(label);
  for (const entry of hosts) {
    const line = document.createElement("small");
    const host = document.createElement("bdi");
    host.dir = "ltr";
    host.textContent = entry.host;
    line.append(host, document.createTextNode(` · ${spent(entry.seconds)}`));
    list.append(line);
  }
  $("factSmall").after(list);
}

function detail(info) {
  switch (info.reason) {
    case "focus": return t("moment.focus.detail");
    case "limitReached":
    case "noOpensLeft": return info.until ? t("moment.closed.until", timeOfDay(info.until)) : t("moment.closed.tomorrow");
    case "scheduled": return info.ruleName ? t("moment.closed.running", info.ruleName) : t("moment.closed.comesBack");
    default: return t("moment.closed.calm");
  }
}

function closed(info) {
  setObject(OBJECT[info.reason] ?? "moon");
  $("title").textContent = t(`moment.closed.${info.reason}`, info.host);
  $("detail").textContent = detail(info);
  if (info.reason === "focus" && info.intent) ownCard(t("moment.intentLabel"), info.intent);
  else ownCard(t("moment.ownLabel"), info.own);
  fact(info);

  // The gold button goes to the person's first place; their others sit below
  // it on every closed page but Focus, which keeps to one way out.
  const primary = $("primary");
  primary.textContent = t("moment.close");
  primary.onclick = leave;
  const placesReady = loadPlaces().then((places) => {
    dressPlaceButton(primary, places[0]);
    primary.onclick = () => goTo(places[0]);
    if (info.reason !== "focus") fillPlacesRow($("places"), $("placesLabel"), places, goTo);
  });

  const side = $("side"), breatheBtn = $("breathe");
  breatheBtn.hidden = false;
  breatheBtn.onclick = () => {
    breatheBtn.disabled = true;
    const kept = [...side.childNodes];
    breathe(side, () => { side.replaceChildren(...kept); breatheBtn.disabled = false; });
  };

  const snooze = $("snooze");
  if (info.snoozeDelay === null) {
    if (info.reason !== "focus") $("foot").textContent = t("moment.locked");
    // A locked rule has one way through: this week's emergency pass, used in
    // the app behind its own confirmation. The button opens the app there.
    if (info.reason !== "focus" && info.pass === true) {
      snooze.hidden = false;
      snooze.classList.add("q");
      snooze.textContent = t("moment.pass");
      snooze.onclick = async () => {
        snooze.disabled = true;
        const reply = await ask("unrotOpenApp", { what: "pass" });
        if (!reply?.ok) { $("foot").textContent = t("moment.appMissing"); snooze.disabled = false; return; }
        $("foot").textContent = t("moment.passOpened");
        // Once the pass is used the worker puts the site back; ask a little sooner than usual.
        let tries = 0;
        const again = async () => {
          const next = await ask("distractionRecheck");
          if (next?.ok && next.info?.mode === "closed" && ++tries < 40) setTimeout(again, 3000);
        };
        setTimeout(again, 3000);
      };
    }
  } else {
    // Only after a wait that grows each time today; the app sets how long.
    snooze.hidden = false;
    snooze.disabled = true;
    const ready = info.at + info.snoozeDelay * 1000;
    const tick = () => {
      const left = (ready - Date.now()) / 1000;
      if (left <= 0) { snooze.disabled = false; snooze.textContent = t("moment.snooze"); return; }
      snooze.textContent = t("moment.snoozeIn", clock(left));
      setTimeout(tick, 500);
    };
    tick();
    snooze.onclick = async () => {
      snooze.disabled = true;
      const reply = await ask("distractionSnooze");
      if (!reply?.ok) $("foot").textContent = t("moment.locked");
    };
  }
  // The rule may end while this page is open: a window closes, a Focus is
  // over. The worker puts the site back by itself; a rule that still holds
  // may have moved its end, so the fact follows it.
  setInterval(async () => {
    const reply = await ask("distractionRecheck");
    if (reply?.ok && reply.info?.mode === "closed" && reply.info.reason === info.reason) fact(reply.info);
  }, 30 * 1000);
  return placesReady;
}

const reply = await ask("distractionInfo");
if (reply?.ok && reply.info) {
  await show(reply.info);
} else {
  // Opened by hand, or the worker forgot this tab: nothing to hold, so step aside.
  $("moment").dataset.mode = "none";
  $("title").textContent = t("moment.docTitle");
  $("detail").textContent = t("moment.appMissing");
  $("primary").textContent = t("moment.close");
  $("primary").onclick = leave;
  $("art").hidden = false;
}
