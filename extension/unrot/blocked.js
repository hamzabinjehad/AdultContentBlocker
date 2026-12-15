/**
 * Unrot's adult block page, and the pieces it shares with the moment page.
 *
 * Packaging puts this page at /blocked.html in the Unrot build, so every rule
 * that closes a page lands here with the same `?reason=` Hisn's page reads.
 * The page carries nothing else about the closed address — deliberately, so
 * nothing about it reaches history — and it never names the site.
 *
 * It is calm and it is firm: one sentence for the check that closed the page,
 * today's tree still growing beside it (unrot/blocked-life.js: a closed page
 * never costs a tree), the way somewhere better (the person's own places),
 * Help now (the breath flower), and for a
 * check that can be wrong, the same local corrections Hisn offers. There are
 * no extra minutes and no way through from here, ever.
 *
 * The exports at the top are shared with moment.js: the person's places and
 * the guided breath. The block page itself only runs on the block page.
 */

import { initLanguage, t } from "../lib/i18n.js";
import { BREATH, recordPause } from "../lib/pause.js";
import { EDITION } from "../edition.js";

/* ── Shared with the moment page ─────────────────────────────────────────── */

/** Unrot's objects a place may use as its icon. Anything else is a globe. */
const OBJECTS = new Set(["bolt", "book", "dial", "eye", "globe", "hourglass", "lock", "medal", "moon", "notebook",
                         "pause", "people", "phone", "rocket", "shield", "sprout", "target", "watch"]);
const NEW_TAB = "chrome://newtab/";
export const DEFAULT_PLACES = Object.freeze([{ label: "New tab", url: "chrome://newtab", icon: "rocket" }]);

/** Where a place may lead: a web page, or the browser's new tab. Nothing else. */
function placeURL(url) {
  const text = String(url ?? "").trim();
  if (/^chrome:\/\/newtab\/?$/i.test(text)) return NEW_TAB;
  return /^https?:\/\/[^\s]+$/i.test(text) ? text : null;
}

/** The person's places, at most three, each checked; the default when the
 *  worker has none or does not answer. */
export async function loadPlaces() {
  let reply = null;
  try { reply = await chrome.runtime.sendMessage({ type: "unrotPlaces" }); } catch { /* no worker answer */ }
  const list = reply?.ok && Array.isArray(reply.places) ? reply.places : [];
  const places = [];
  for (const place of list) {
    const url = placeURL(place?.url);
    const label = String(place?.label ?? "").trim().slice(0, 40);
    if (!url || !label) continue;
    places.push({ label, url, icon: OBJECTS.has(place.icon) ? place.icon : "globe" });
    if (places.length === 3) break;
  }
  return places.length ? places : DEFAULT_PLACES.map((p) => ({ ...p, url: NEW_TAB }));
}

export const isNewTab = (place) => place.url === NEW_TAB;

export function objectImage(name) {
  const img = document.createElement("img");
  img.src = `unrot/icons/${OBJECTS.has(name) ? name : "globe"}.webp`;
  img.alt = "";
  return img;
}

/** The gold button's face for the first place: its object and "Go to …". */
export function dressPlaceButton(button, place) {
  const label = isNewTab(place) ? t("moment.places.newTab") : t("moment.places.go", place.label);
  button.replaceChildren(objectImage(place.icon), document.createTextNode(label));
}

/**
 * The row under the buttons: the other places, then Change… which opens the
 * settings where places are chosen. `go(place)` is the page's own way there.
 */
export function fillPlacesRow(row, labelEl, places, go) {
  const others = places.slice(1);
  // With one place there is nothing else to offer yet, only the way to add some.
  labelEl.textContent = others.length ? t("moment.places.more") : "";
  labelEl.hidden = !others.length;
  row.querySelectorAll("button").forEach((b) => b.remove());
  for (const place of others) {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "mo-chip";
    b.dir = "auto";                                                            // a label may be in any script
    b.append(objectImage(place.icon), document.createTextNode(place.label));   // text, never markup
    b.addEventListener("click", () => go(place));
    row.append(b);
  }
  const change = document.createElement("button");
  change.type = "button";
  change.className = "mo-chip chg";
  change.textContent = t(others.length ? "moment.places.change" : "moment.places.choose");
  change.addEventListener("click", () => chrome.runtime.openOptionsPage());
  row.append(change);
  row.hidden = false;
}

/* The breath flower: the same one the Unrot app draws (BreathRing in the
   Android app, drawBreathPetals): five gold layers with a five-lobed outline,
   opening on the in-breath and closing on the out-breath. Drawn on a canvas so
   every size is sharp. Never a second design: one flower in every Unlure. */
const FLOWER_COLOURS = ["#C98D22", "#E0A832", "#E7C684", "#FFD978", "#FFF1C4"];
const FLOWER_LAYERS = [1, 0.8, 0.6, 0.41, 0.22];

/** One frame of the flower. `open` is 0 (closed) to 1 (open). */
export function drawFlower(canvas, open) {
  const ratio = Math.min(3, globalThis.devicePixelRatio || 1);
  const box = canvas.clientWidth || 200;
  if (canvas.width !== Math.round(box * ratio)) canvas.width = canvas.height = Math.round(box * ratio);
  const ctx = canvas.getContext("2d");
  if (!ctx) return;
  const scale = Math.max(0, Math.min(1, open));
  const c = canvas.width / 2, radius = c * 0.94;
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  const glow = ctx.createRadialGradient(c, c, 0, c, c, radius * 1.05);
  glow.addColorStop(0, `rgba(231, 198, 132, ${0.35 * Math.max(0.4, scale)})`);
  glow.addColorStop(1, "rgba(231, 198, 132, 0)");
  ctx.fillStyle = glow;
  ctx.beginPath(); ctx.arc(c, c, radius * 1.05, 0, Math.PI * 2); ctx.fill();
  FLOWER_LAYERS.forEach((layer, i) => {
    const big = radius * layer * (0.62 + 0.38 * scale);
    ctx.beginPath();
    for (let deg = 0; deg <= 360; deg += 3) {
      const t = deg * Math.PI / 180;
      const r = big * (0.8 + 0.2 * Math.abs(Math.cos(2.5 * t)) ** 0.55);
      const x = c + r * Math.cos(t - Math.PI / 2), y = c + r * Math.sin(t - Math.PI / 2);
      if (deg === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
    }
    ctx.closePath();
    ctx.fillStyle = FLOWER_COLOURS[i];
    ctx.fill();
  });
}

/**
 * A flower that moves: `to(open, ms)` eases it there. With reduced motion it
 * jumps. `stop()` ends the animation.
 */
export function flower(canvas, start = 0.38) {
  let now = start, from = start, target = start, began = 0, length = 0, frame = null, stopped = false;
  const ease = (t) => (t < 0.5 ? 2 * t * t : 1 - (-2 * t + 2) ** 2 / 2);
  const step = (time) => {
    frame = null;
    if (stopped) return;
    const t = length <= 0 ? 1 : Math.min(1, (time - began) / length);
    now = from + (target - from) * ease(t);
    drawFlower(canvas, now);
    if (t < 1) frame = requestAnimationFrame(step);
  };
  requestAnimationFrame(() => drawFlower(canvas, now));
  return {
    to(open, ms) {
      from = now; target = open; began = performance.now();
      length = globalThis.matchMedia?.("(prefers-reduced-motion: reduce)").matches ? 0 : ms;
      if (frame === null) frame = requestAnimationFrame(step);
    },
    stop() { stopped = true; if (frame !== null) cancelAnimationFrame(frame); },
  };
}

const RING = 326.7;
const reducedMotion = () => globalThis.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;

/**
 * A short guided breath in the right column: in for 4 s while the gold ring
 * fills, out for 6 s while it empties, three times. With reduced motion the
 * ring stays full and only the words change. `done` runs at the end, so the
 * page can put back what the column showed before.
 */
export function breathe(side, done) {
  const ring = document.createElement("div");
  ring.className = "mo-ring mo-breath";
  ring.setAttribute("role", "timer");
  ring.innerHTML = '<svg viewBox="0 0 120 120" aria-hidden="true"><circle class="tr" cx="60" cy="60" r="52"/><circle class="fi" cx="60" cy="60" r="52"/></svg>';
  // Unrot breathes with its own flower; the ring stays as the thin line around it.
  let bloom = null;
  if (EDITION === "unrot") {
    ring.classList.add("mo-flower");
    const canvas = document.createElement("canvas");
    canvas.setAttribute("aria-hidden", "true");
    ring.append(canvas);
    bloom = flower(canvas);
  }
  const word = document.createElement("span");
  word.setAttribute("aria-live", "polite");
  if (!bloom) ring.append(word);
  const steps = document.createElement("div");
  steps.className = "mo-breath-steps";
  steps.setAttribute("aria-hidden", "true");
  for (let i = 0; i < BREATH.cycles; i++) steps.append(document.createElement("i"));
  const hint = document.createElement("small");
  hint.textContent = t("moment.breathHint");
  // With the flower the words sit under it, where they can be read over nothing.
  if (bloom) side.replaceChildren(ring, word, steps, hint); else side.replaceChildren(ring, steps, hint);
  if (bloom) word.className = "mo-breath-word";
  const fill = ring.querySelector(".fi");
  if (reducedMotion()) ring.classList.add("full");

  let cycle = 0;
  let stopped = false;
  const phase = (inhale) => {
    if (stopped) return;
    if (!reducedMotion()) {
      fill.style.transitionDuration = `${inhale ? BREATH.inMs : BREATH.outMs}ms`;
      ring.classList.toggle("full", inhale);
    }
    bloom?.to(inhale ? 1 : 0, inhale ? BREATH.inMs : BREATH.outMs);
    word.textContent = t(inhale ? "moment.breatheIn" : "moment.breatheOut");
    setTimeout(() => {
      if (stopped) return;
      if (inhale) return phase(false);
      steps.children[cycle]?.classList.add("done");
      if (++cycle < BREATH.cycles) return phase(true);
      word.textContent = t("moment.breathWell");
      hint.textContent = "";
      setTimeout(() => { if (!stopped) done?.(); }, 3500);
    }, inhale ? BREATH.inMs : BREATH.outMs);
  };
  // One frame at empty first, so the first fill animates from nothing.
  requestAnimationFrame(() => requestAnimationFrame(() => phase(true)));
  if (side.scrollIntoView && side.getBoundingClientRect().top > innerHeight - 80) side.scrollIntoView({ behavior: reducedMotion() ? "auto" : "smooth", block: "center" });
  return () => { stopped = true; bloom?.stop(); };
}

/* ── The block page ──────────────────────────────────────────────────────── */

/**
 * Hisn's reasons, as the rules write them, to Unrot's sentences. Four of them
 * are the four checks the page can name; short videos and the fallback have
 * an honest sentence of their own and do not light any of the four.
 */
const CHECKS = ["domain", "custom", "terms", "strict"];
const REASONS = new Set([...CHECKS, "shortvideo", "pictures"]);

/** How recent the stashed text block must be to trust that it is this page's
 *  (the page carries no identifier of its own). Same as Hisn's page. */
const RECENT_MS = 5 * 60 * 1000;

function formatRemaining(ms) {
  if (ms <= 0) return null;
  const total = Math.floor(ms / 1000);
  const d = Math.floor(total / 86400), h = Math.floor((total % 86400) / 3600);
  const m = Math.floor((total % 3600) / 60), s = total % 60;
  if (d > 0) return t("dur.dhm", d, h, m);
  if (h > 0) return t("dur.hm", h, m);
  if (m > 0) return t("dur.ms", m, s);
  return t("dur.s", s);
}

async function blockPage() {
  await initLanguage();
  const $ = (id) => document.getElementById(id);
  const raw = new URLSearchParams(location.search).get("reason");
  const reason = REASONS.has(raw) ? raw : "default";
  const ask = (msg) => new Promise((resolve) => {
    try { chrome.runtime.sendMessage(msg, (res) => { void chrome.runtime.lastError; resolve(res || {}); }); }
    catch { resolve({}); }
  });

  // A word block from the address rules leaves no page words behind; only
  // the page-text check stashes what matched. Say which one this was.
  let pageWords = false;
  if (reason === "terms") {
    try {
      const { lastTextBlock } = await chrome.storage.session.get("lastTextBlock");
      pageWords = !!lastTextBlock && Date.now() - (lastTextBlock.at || 0) < RECENT_MS;
    } catch { /* treat as an address match */ }
  }
  $("reason").textContent = t(reason === "terms" && !pageWords ? "moment.block.termsAddress" : `moment.block.${reason}`);
  const foot = $("foot");
  const say = (text) => { foot.textContent = text; };

  // The four checks, the real one lit. Not buttons: nothing here can be picked.
  if (CHECKS.includes(reason)) {
    const why = $("why");
    for (const check of CHECKS) {
      const chip = document.createElement("span");
      chip.className = "mo-chip";
      chip.setAttribute("role", "listitem");
      chip.textContent = t(`moment.block.why.${check}`);
      if (check === reason) chip.setAttribute("aria-current", "true");
      why.append(chip);
    }
    why.hidden = false;
  }

  // Taking the way out is a walk-away, counted once per page in the Unrot
  // app's day (`RuleBook.walkAwaysToday`). It names nothing: no site, no
  // rule, no reason. The tally kept here (`pauseTally`) stays as it was.
  let walked = false;
  const walkAway = () => {
    if (walked) return Promise.resolve();
    walked = true;
    return Promise.race([ask({ type: "unrotWalkAway" }), new Promise((resolve) => setTimeout(resolve, 1500))]);
  };

  // Leaving: the current tab goes where the person chose. The tab was made
  // fresh for this page, so there is no closed page one Back away.
  const goTo = async (place) => {
    await walkAway();
    chrome.tabs.getCurrent((tab) => {
      if (chrome.runtime.lastError || !tab?.id) return say(t("blocked.useNewTab"));
      // Safari has no address for its start page: a fresh tab opens there, and this one
      // closes, as the moment page does. Chrome never has this protocol.
      if (isNewTab(place) && location.protocol === "safari-web-extension:") {
        chrome.tabs.create({}, () => {
          if (chrome.runtime.lastError) return say(t("blocked.useNewTab"));
          chrome.tabs.remove(tab.id, () => void chrome.runtime.lastError);
        });
        return;
      }
      chrome.tabs.update(tab.id, { url: place.url }, () => {
        if (chrome.runtime.lastError) say(t("blocked.useNewTab"));
      });
    });
  };
  const placesPromise = loadPlaces().then((places) => {
    dressPlaceButton($("goPlace"), places[0]);
    $("goPlace").onclick = () => goTo(places[0]);
    fillPlacesRow($("places"), $("placesLabel"), places, goTo);
  });

  $("closeTab").addEventListener("click", async () => {
    await walkAway();
    chrome.tabs.getCurrent((tab) => {
      if (chrome.runtime.lastError || !tab?.id || !chrome.tabs.remove) return say(t("blocked.useNewTab"));
      chrome.tabs.remove(tab.id, () => { if (chrome.runtime.lastError) say(t("blocked.useNewTab")); });
    });
  });

  // Help now: today's tree gives way to the breath flower for half a minute,
  // then comes back as it was. A closed page never cracked anything, so
  // there is nothing to seal: the tree was safe all along.
  const side = $("side"), breatheBtn = $("breathe");
  let stopBreath = null;
  breatheBtn.addEventListener("click", () => {
    stopBreath?.();
    breatheBtn.disabled = true;
    const kept = [...side.childNodes];
    stopBreath = breathe(side, () => {
      side.replaceChildren(...kept);
      // Unrot's own page listens for this and gives the tree one soft pulse (unrot/blocked-life.js).
      // This file is shared with the Hisn build, which has no tree.
      document.dispatchEvent(new CustomEvent("unrot-breathed"));
      breatheBtn.disabled = false;
      stopBreath = null;
    });
  });

  // The person's own reason, and how often they already walked away today.
  // Both are kept in this browser; neither names a site.
  ask({ type: "unrotPrefs" }).then((res) => {
    const reason = typeof res?.prefs?.reason === "string" ? res.prefs.reason.trim() : "";
    if (!reason) return;
    $("ownText").textContent = reason;            // the person's words: text, never markup
    $("own").hidden = false;
  });
  ask({ type: "unrotDay" }).then((res) => {
    const walked = Number.isInteger(res?.walked) ? res.walked : 0;
    if (walked < 1) return;
    $("walked").textContent = walked === 1 ? t("moment.block.walked.one") : t("moment.block.walked.many", walked);
    $("walked").hidden = false;
    // Today's walk-aways as gold beads (premium pass 5): leaving reads as a win; the newest one pops in.
    const beads = document.createElement("span");
    beads.className = "mo-beads";
    beads.setAttribute("aria-hidden", "true");
    for (let i = 0; i < Math.min(walked, 10); i++) {
      const b = document.createElement("i");
      if (i === Math.min(walked, 10) - 1) b.className = "new";
      beads.append(b);
    }
    $("walked").before(beads);
  });

  // The pull as a wave that settles over one minute (premium pass 5): an urge rises and passes.
  {
    const box = document.createElement("div");
    box.className = "mo-urge";
    const NS = "http://www.w3.org/2000/svg";
    const svg = document.createElementNS(NS, "svg");
    svg.setAttribute("viewBox", "0 0 300 44");
    svg.setAttribute("preserveAspectRatio", "none");
    svg.setAttribute("aria-hidden", "true");
    const path = document.createElementNS(NS, "path");
    svg.append(path);
    const line = document.createElement("p");
    line.setAttribute("role", "status");
    box.append(svg, line);
    $("own").after(box);
    const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
    const start = performance.now();
    let shown = -1;
    const draw = (now) => {
      const gone = Math.min(60, (now - start) / 1000);
      const left = Math.ceil(60 - gone);
      const calm = (60 - gone) / 60;
      const amp = 18 * (0.08 + 0.92 * calm);
      const phase = still ? 0 : now / 380;
      let d = "";
      for (let i = 0; i <= 60; i++) {
        const x = (i / 60) * 300;
        const y = 22 + amp * Math.sin((i / 60) * 4 * Math.PI + phase);
        d += (i ? "L" : "M") + x.toFixed(1) + " " + y.toFixed(1);
      }
      path.setAttribute("d", d);
      if (left !== shown) {
        shown = left;
        line.textContent = left > 0 ? t("moment.block.urgeLeft", left) : t("moment.block.urgeDone");
        if (left <= 0) box.classList.add("done");
      }
      if (gone < 60) requestAnimationFrame(draw);
    };
    requestAnimationFrame(draw);
  }

  // The day's count of walked-away moments, kept exactly as Hisn's page keeps it.
  try {
    const { pauseTally } = await chrome.storage.local.get("pauseTally");
    await chrome.storage.local.set({ pauseTally: recordPause(pauseTally) });
  } catch { /* storage unavailable: the page works without a count */ }

  const state = await ask({ type: "getState" });
  const locked = () => (state.lockUntil || 0) > Date.now();

  // The lock, quietly at the foot, and a note if the app stopped answering.
  const tick = () => {
    const remaining = formatRemaining((state.lockUntil || 0) - Date.now());
    const parts = [];
    if (state.failClosed) parts.push(t("moment.block.failClosed"));
    if (remaining) parts.push(t("blocked.lockEndsIn", remaining));
    say(parts.join(" · "));
    if (remaining) setTimeout(tick, 1000);
  };
  tick();

  await setupMistake(reason, locked, ask);
  await placesPromise.catch(() => {});
  $("mo").dataset.mode = "blocked";
}

const LOCKED_NOTE = () => t("blocked.lockedNote");

function showStatus(kind, text) {
  const el = document.getElementById("status");
  el.className = "mo-status " + kind;
  el.textContent = text;
  el.hidden = false;
  return el;
}

/**
 * "Was this a mistake?" and the matched words.
 *
 *  - words on the page: Hisn's own flow. Each matched word can be tapped to
 *    stop it counting (reportWrongWord), and the whole site can be said to be
 *    fine for the word check (reportWrongBlock). During a lock both wait for
 *    the lock to end and nothing changes now.
 *  - your own list, Strict mode: the person's own lists, which live in the
 *    settings. The button says so and opens them.
 *  - the site list and short videos: nothing on this page can change them, so
 *    the question is not asked.
 */
async function setupMistake(reason, locked, ask) {
  const $ = (id) => document.getElementById(id);
  const btn = $("mistake"), panel = $("mistakePanel"), text = $("mistakeText");
  const toggle = () => {
    const open = panel.hidden;
    panel.hidden = !open;
    btn.setAttribute("aria-expanded", String(open));
  };

  if (reason === "custom" || reason === "strict") {
    text.textContent = t("moment.block.mistakeOwn");
    $("openSettings").hidden = false;
    $("openSettings").addEventListener("click", () => chrome.runtime.openOptionsPage());
    btn.hidden = false;
    btn.addEventListener("click", toggle);
    return;
  }
  if (reason !== "terms") return;

  let last = null;
  try { ({ lastTextBlock: last } = await chrome.storage.session.get("lastTextBlock")); }
  catch { /* no session storage: the site button without the words */ }
  const fresh = last && Date.now() - (last.at || 0) < RECENT_MS;
  const host = fresh ? (last.host || "") : "";
  const terms = fresh && Array.isArray(last.terms) ? last.terms : [];

  text.textContent = t(terms.length ? "moment.block.mistakeTerms" : "moment.block.mistakeSite")
    + (locked() ? " " + t("moment.block.lockWait") : "");
  btn.hidden = false;
  btn.addEventListener("click", toggle);

  if (terms.length) {
    const row = $("words");
    for (const term of terms) {
      const chip = document.createElement("button");
      chip.type = "button";
      chip.className = "mo-chip";
      chip.textContent = term;                       // never innerHTML
      chip.dir = "auto";
      chip.addEventListener("click", async () => {
        chip.disabled = true;
        const res = await ask({ type: "reportWrongWord", term });
        if (res.ok) {
          chip.classList.add("done");
          showStatus("ok", t("blocked.wordOk", res.term ?? term));
        } else if (res.reason === "locked") {
          chip.classList.add("waits");
          showStatus("locked", LOCKED_NOTE());
        } else {
          chip.disabled = false;
          showStatus("err", t("blocked.fileErr"));
        }
      });
      row.append(chip);
    }
    if (locked()) $("wordsLabel").textContent = t("moment.block.matchedLocked");
    row.hidden = false;
  }

  const site = $("siteFine");
  site.hidden = false;
  site.addEventListener("click", async () => {
    site.disabled = true;
    const res = await ask({ type: "reportWrongBlock", host });
    if (res.ok) {
      const el = showStatus("ok", t("moment.block.siteOk", res.host));
      if (res.host) {
        const a = document.createElement("a");
        a.href = "https://" + res.host + "/";
        a.textContent = t("blocked.open", res.host);
        el.append(document.createElement("br"), a);
      }
    } else if (res.reason === "locked") {
      showStatus("locked", LOCKED_NOTE());
    } else if (res.reason === "no-host") {
      showStatus("err", t("blocked.noHost"));
      site.disabled = false;
    } else {
      showStatus("err", t("blocked.fileErr"));
      site.disabled = false;
    }
  });
}

if (document.body?.id === "unrot-blocked") blockPage();
