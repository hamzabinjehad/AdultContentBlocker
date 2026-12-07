/**
 * Unrot's in-page script: calm pages, gray for one site, the time pill and
 * the hidden-pictures note. Top frame only, isolated world, document_start;
 * registered by worker/unrot-page.js after unrot/calm-sites.js, whose
 * `globalThis.UnrotCalm` holds the selectors and the pure helpers.
 *
 * It asks the worker one read-only question about its own page,
 * `unrotPage {url}`, on load, on every in-app navigation, when the person
 * changes a calm switch or a preference, and every 30 seconds while a limit
 * is counting down. The worker answers from the person's own switches and,
 * for time, from the Unrot app; this script never sends anything else, and
 * the address never leaves the browser.
 *
 * What it draws sits in a closed shadow root inside <unrot-layer>: the page
 * cannot style it, read it or click it away. Calm itself is a stylesheet of
 * `display: none` rules, so nothing is removed from the page and switching
 * Calm off brings everything back without a reload.
 */
(() => {
  if (typeof document === "undefined" || typeof chrome === "undefined" || !chrome.runtime?.id) return;
  if (globalThis.__unrotPageStarted) return;
  const C = globalThis.UnrotCalm;
  if (!C) return;
  globalThis.__unrotPageStarted = true;

  const HOST = C.cleanHost(location.hostname);
  const REFRESH_MS = 30 * 1000;
  const RECOUNT_MS = 1000;
  const ASK_TIMEOUT_MS = 5000;
  const AUTOPLAY_WINDOW_MS = 20 * 1000;
  const PILL_KEY = `unrot-pill:${HOST}`;
  const NUDGE = 16;
  const icon = (name) => chrome.runtime.getURL(`unrot/icons/${name}.webp`);

  let reply = null;               // the last good unrotPage answer
  let replyAt = 0;                // when it arrived, for the 30 s refresh
  let counted = 0;                // seconds the page was visible since then
  let lastTick = Date.now();
  let lastPath = "";
  let asking = null;
  let stopped = false;
  let autoplay = { path: "", until: 0, clicks: 0, lastClick: 0, done: false };
  const dismissed = new Set();    // note kinds the person closed on this page

  // ── Calm: a stylesheet in the page ──────────────────────────────────────
  const calmStyle = document.createElement("style");
  calmStyle.setAttribute("data-unrot", "calm");
  function applyCalm() {
    const css = reply ? C.calmCSS(HOST, location.pathname, reply.calm) : "";
    if (calmStyle.textContent !== css) calmStyle.textContent = css;
    if (css && !calmStyle.isConnected) document.documentElement.appendChild(calmStyle);
    else if (!css && calmStyle.isConnected) calmStyle.remove();
  }

  // ── The layer: a closed shadow root ─────────────────────────────────────
  const SHADOW_CSS = `
    :host { all: initial; }
    * { box-sizing: border-box; }
    [hidden] { display: none !important; }
    .gray { position: fixed; inset: 0; pointer-events: none; -webkit-backdrop-filter: grayscale(1);
            backdrop-filter: grayscale(1); }
    .chip { font: 500 13px/1.2 -apple-system, BlinkMacSystemFont, "SF Pro Text", "Helvetica Neue", system-ui, sans-serif;
            letter-spacing: -.003em; color: #fff; background: #1f1f1f; border-radius: 99px;
            box-shadow: 0 6px 20px rgba(0,0,0,.35), 0 0 0 1px rgba(255,255,255,.12);
            display: flex; align-items: center; gap: 8px; pointer-events: auto; -webkit-font-smoothing: antialiased;
            user-select: none; -webkit-user-select: none; white-space: nowrap; }
    .chip img { width: 20px; height: 20px; object-fit: contain; flex: none; display: block;
                filter: drop-shadow(0 1px 1px rgba(0,0,0,.35)); }
    .notes { position: fixed; left: 16px; bottom: 16px; display: flex; flex-direction: column-reverse;
             align-items: flex-start; gap: 8px; pointer-events: none; }
    .note { padding: 10px 8px 10px 14px; }
    .note.icon { padding-left: 11px; }
    .note .x { all: unset; box-sizing: border-box; width: 20px; height: 20px; border-radius: 50%; display: grid;
               place-items: center; cursor: pointer; color: rgba(255,255,255,.55); font: 400 16px/1 system-ui, sans-serif;
               margin-left: 2px; }
    .note .x:hover { color: #fff; background: rgba(255,255,255,.1); }
    .note .x:focus-visible, .pill:focus-visible { outline: 2px solid #e7c684; outline-offset: 2px; }
    .pill { position: fixed; right: 24px; bottom: 24px; padding: 10px 15px 10px 12px; cursor: grab; touch-action: none;
            transition: background-color .25s ease, color .25s ease, box-shadow .2s ease; }
    .pill b { color: #e7c684; font-weight: 650; font-variant-numeric: tabular-nums; }
    .pill .bar { width: 72px; height: 5px; border-radius: 99px; background: rgba(255,255,255,.14); overflow: hidden;
                 flex: none; margin-left: 2px; }
    .pill .bar i { display: block; height: 100%; border-radius: inherit; background: #e7c684; transition: width .6s ease; }
    .pill.gold { background: #e7c684; color: #1c1404; box-shadow: 0 6px 20px rgba(0,0,0,.35), 0 0 0 1px rgba(28,20,4,.25); }
    .pill.gold b { color: #1c1404; font-weight: 700; }
    .pill.gold .bar { background: rgba(28,20,4,.18); }
    .pill.gold .bar i { background: #1c1404; }
    .pill.drag { cursor: grabbing; box-shadow: 0 12px 32px rgba(0,0,0,.45), 0 0 0 1px rgba(255,255,255,.16); transition: none; }
    .card { position: fixed; width: 300px; max-width: calc(100vw - 16px); padding: 16px; border-radius: 20px; pointer-events: auto;
            font: 500 13px/1.35 -apple-system, BlinkMacSystemFont, "SF Pro Text", "Helvetica Neue", system-ui, sans-serif; color: #f6f3ed;
            background: linear-gradient(180deg, #212123, #151516); -webkit-font-smoothing: antialiased;
            box-shadow: 0 24px 60px rgba(0,0,0,.5), inset 0 1px 0 rgba(255,255,255,.13); animation: card-in .18s ease-out; }
    .card .top { display: flex; align-items: center; gap: 12px; }
    .card .top img { width: 36px; height: 36px; object-fit: contain; flex: none; }
    .card .big { font: 400 23px/1.1 ui-serif, "New York", Georgia, serif; letter-spacing: -.01em; }
    .card .big b { color: #efd6a0; font-weight: 400; }
    .card small { display: block; color: #a8a49b; font-size: 12px; }
    .card .bar { height: 6px; border-radius: 99px; background: rgba(255,255,255,.1); overflow: hidden; margin: 14px 0; }
    .card .bar i { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, #cfa95c, #f0d49a); }
    .card .acts { display: grid; grid-template-columns: 1.3fr 1fr; gap: 8px; }
    .card button { all: unset; box-sizing: border-box; height: 38px; border-radius: 12px; text-align: center; cursor: pointer; font-weight: 620;
                   background: linear-gradient(180deg, #262628, #1a1a1c); box-shadow: inset 0 1px 0 rgba(255,255,255,.12); }
    .card button.gold { background: linear-gradient(180deg, #f0d49a, #dcb86e); color: #1c1404; font-weight: 680; box-shadow: inset 0 1px 0 rgba(255,255,255,.55); }
    .card button:focus-visible { outline: 2px solid #e7c684; outline-offset: 2px; }
    @keyframes card-in { from { opacity: 0; transform: translateY(6px); } }
    .nudge { position: fixed; top: 18px; left: 50%; transform: translateX(-50%); padding: 10px 18px 10px 12px;
             background: #e7c684; color: #1c1404; box-shadow: 0 6px 20px rgba(0,0,0,.35), 0 0 0 1px rgba(28,20,4,.25);
             animation: nudge-in .35s ease-out; }
    .nudge b { font-weight: 700; }
    @keyframes nudge-in { from { opacity: 0; transform: translate(-50%, -8px); } }
    .card.still { left: 50%; bottom: 28px; width: 360px; transform: translateX(-50%); text-align: center; padding: 20px 18px 18px;
                  animation: still-in .24s ease-out; }
    .card.still img { width: 44px; height: 44px; object-fit: contain; display: block; margin: 0 auto 8px; }
    .card.still .big { font-size: 25px; margin-bottom: 4px; }
    .card.still small { margin-bottom: 16px; }
    @keyframes still-in { from { opacity: 0; transform: translate(-50%, 10px); } }
    @media (prefers-reduced-motion: reduce) { .pill, .pill .bar i { transition: none; } .nudge, .card { animation: none; } }
  `;
  let layer = null;
  function ui() {
    if (layer) {
      if (!layer.el.isConnected) document.documentElement.appendChild(layer.el);
      return layer;
    }
    const el = document.createElement("unrot-layer");
    const root = el.attachShadow({ mode: "closed" });
    const style = document.createElement("style");
    style.textContent = SHADOW_CSS;
    const gray = document.createElement("div");
    gray.className = "gray";
    gray.hidden = true;
    const notes = document.createElement("div");
    notes.className = "notes";
    root.append(style, gray, notes);
    document.documentElement.appendChild(el);
    layer = { el, root, gray, notes, items: new Map(), pill: null };
    return layer;
  }

  /** One quiet corner note, made once per kind and kept in a fixed order. */
  const NOTE_ORDER = ["hidden", "gray", "feed"];
  function note(kind, text, iconName) {
    const l = ui();
    let item = l.items.get(kind);
    if (!item) {
      const box = document.createElement("div");
      box.className = `chip note${iconName ? " icon" : ""}`;
      box.setAttribute("role", "status");
      if (iconName) {
        const img = document.createElement("img");
        img.src = icon(iconName);
        img.alt = "";
        box.append(img);
      }
      const label = document.createElement("span");
      const x = document.createElement("button");
      x.className = "x";
      x.type = "button";
      x.textContent = "×";
      x.setAttribute("aria-label", "Hide this note");
      x.addEventListener("click", () => { dismissed.add(kind); render(); });
      box.append(label, x);
      item = { box, label };
      l.items.set(kind, item);
    }
    if (item.label.textContent !== text) item.label.textContent = text;
    // column-reverse: the first child sits at the bottom.
    const want = NOTE_ORDER.filter((k) => k === kind || l.items.get(k)?.box.isConnected);
    const index = want.indexOf(kind);
    const before = want.slice(index + 1).map((k) => l.items.get(k).box).find((b) => b.isConnected) ?? null;
    if (!item.box.isConnected || item.box.nextSibling !== before) l.notes.insertBefore(item.box, before);
  }
  function dropNote(kind) {
    layer?.items.get(kind)?.box.remove();
  }

  // ── The time pill ───────────────────────────────────────────────────────
  function savedOffset() {
    try { return JSON.parse(sessionStorage.getItem(PILL_KEY) || "null"); } catch { return null; }
  }
  function saveOffset(offset) {
    try { sessionStorage.setItem(PILL_KEY, JSON.stringify(offset)); } catch { /* storage refused */ }
  }
  function place(pill, offset) {
    const rect = pill.getBoundingClientRect();
    const next = C.clampOffset(offset, { width: innerWidth, height: innerHeight },
                               { width: rect.width || 180, height: rect.height || 40 });
    pill.style.right = `${next.right}px`;
    pill.style.bottom = `${next.bottom}px`;
    return next;
  }
  function makePill() {
    const l = ui();
    if (l.pill) return l.pill;
    const box = document.createElement("div");
    box.className = "chip pill";
    box.tabIndex = 0;
    box.setAttribute("role", "timer");
    const img = document.createElement("img");
    img.src = icon("hourglass");
    img.alt = "";
    const text = document.createElement("span");
    const value = document.createElement("b");
    const rest = document.createElement("span");
    text.append(value, rest);
    const bar = document.createElement("span");
    bar.className = "bar";
    const fill = document.createElement("i");
    bar.append(fill);
    box.append(img, text, bar);
    l.root.append(box);
    let offset = savedOffset();
    let drag = null;
    box.addEventListener("pointerdown", (event) => {
      if (event.button !== 0) return;
      const rect = box.getBoundingClientRect();
      drag = { id: event.pointerId, x: event.clientX, y: event.clientY,
               right: innerWidth - rect.right, bottom: innerHeight - rect.bottom, moved: false };
      box.setPointerCapture(event.pointerId);
      event.preventDefault();
    });
    box.addEventListener("pointermove", (event) => {
      if (!drag || event.pointerId !== drag.id) return;
      const dx = event.clientX - drag.x, dy = event.clientY - drag.y;
      if (!drag.moved && Math.hypot(dx, dy) < 3) return;
      drag.moved = true;
      box.classList.add("drag");
      offset = place(box, { right: drag.right - dx, bottom: drag.bottom - dy });
    });
    const end = (event) => {
      if (!drag || event.pointerId !== drag.id) return;
      // A press that did not drag opens the card (or closes it).
      if (drag.moved) saveOffset(offset); else if (event.type === "pointerup") toggleCard();
      drag = null;
      box.classList.remove("drag");
    };
    box.addEventListener("pointerup", end);
    box.addEventListener("pointercancel", end);
    // Arrow keys move it too, for anyone not using a pointer.
    box.addEventListener("keydown", (event) => {
      if (event.key === "Enter" || event.key === " ") { event.preventDefault(); event.stopPropagation(); toggleCard(); return; }
      if (event.key === "Escape" && card) { event.stopPropagation(); closeCard(); return; }
      const step = { ArrowLeft: [NUDGE, 0], ArrowRight: [-NUDGE, 0], ArrowUp: [0, NUDGE], ArrowDown: [0, -NUDGE] }[event.key];
      if (!step) return;
      closeCard();
      event.preventDefault();
      event.stopPropagation();
      const rect = box.getBoundingClientRect();
      offset = place(box, { right: innerWidth - rect.right + step[0], bottom: innerHeight - rect.bottom + step[1] });
      saveOffset(offset);
    });
    addEventListener("resize", () => { if (box.isConnected) offset = place(box, offset); }, { passive: true });
    l.pill = { box, value, rest, bar, fill, placed: false, offset: () => offset };
    return l.pill;
  }
  // ── The pill opened: time left, and two ways to step away ──────────────
  let card = null;
  function closeCard() {
    card?.box.remove();
    card = null;
    layer?.pill?.box.setAttribute("aria-expanded", "false");
  }
  function act(type) {
    closeCard();
    try { chrome.runtime.sendMessage({ type }).catch(() => {}); } catch { /* the extension went away */ }
  }
  function toggleCard() {
    if (card) { closeCard(); return; }
    const pill = layer?.pill;
    if (!pill) return;
    const box = document.createElement("div");
    box.className = "card";
    box.setAttribute("role", "dialog");
    box.setAttribute("aria-label", "Time left on this site");
    const top = document.createElement("div");
    top.className = "top";
    const img = document.createElement("img");
    img.src = icon("hourglass");
    img.alt = "";
    const words = document.createElement("div");
    const big = document.createElement("div");
    big.className = "big";
    const small = document.createElement("small");
    words.append(big, small);
    top.append(img, words);
    const bar = document.createElement("div");
    bar.className = "bar";
    const fill = document.createElement("i");
    bar.append(fill);
    const acts = document.createElement("div");
    acts.className = "acts";
    const leave = document.createElement("button");
    leave.type = "button";
    leave.className = "gold";
    leave.textContent = "Close this site";
    leave.addEventListener("click", () => act("unrotLeave"));
    const breathe = document.createElement("button");
    breathe.type = "button";
    breathe.textContent = "Breathe";
    breathe.addEventListener("click", () => act("unrotBreathe"));
    acts.append(leave, breathe);
    box.append(top, bar, acts);
    box.addEventListener("keydown", (event) => { if (event.key === "Escape") { event.stopPropagation(); closeCard(); pill.box.focus(); } });
    layer.root.append(box);
    card = { box, big, small, fill };
    pill.box.setAttribute("aria-expanded", "true");
    renderCard();
    leave.focus();
  }
  function renderCard() {
    if (!card || !reply?.pill || !layer?.pill) { if (card) closeCard(); return; }
    const state = C.pillState(reply.pill, counted);
    const limit = reply.pill.limitSeconds;
    card.big.replaceChildren();
    if (state.value) { const b = document.createElement("b"); b.textContent = state.value; card.big.append(b, " left today"); }
    else card.big.textContent = "No time left today";
    card.small.textContent = limit ? `${C.pillTime(Math.max(0, limit - Math.ceil(state.left / 60) * 60))} of ${C.pillTime(limit)} used on this site` : "";
    card.fill.style.width = `${Math.round((state.fraction ?? 0) * 100)}%`;
    // The card sits just above the pill, on the same side, and stays on screen.
    const rect = layer.pill.box.getBoundingClientRect();
    card.box.style.right = `${Math.max(8, innerWidth - rect.right)}px`;
    card.box.style.bottom = `${Math.min(innerHeight - 120, innerHeight - rect.top + 10)}px`;
  }
  // A press anywhere else on the page closes the card.
  document.addEventListener("pointerdown", (event) => { if (card && event.target !== layer?.el) closeCard(); }, true);

  function renderPill() {
    const state = reply?.pill ? C.pillState(reply.pill, counted) : null;
    if (!state) { closeCard(); layer?.pill?.box.remove(); if (layer) layer.pill = null; return; }
    const pill = makePill();
    if (!pill.box.isConnected) layer.root.append(pill.box);
    pill.value.textContent = state.value;
    pill.rest.textContent = state.value ? ` ${state.text}` : state.text;
    pill.box.classList.toggle("gold", state.gold);
    pill.bar.hidden = state.fraction === null;
    if (state.fraction !== null) pill.fill.style.width = `${Math.round(state.fraction * 100)}%`;
    pill.box.setAttribute("aria-label", state.value
      ? `${state.value.replace(/ h/, " hours").replace(/ m/, " minutes").replace(/ s$/, " seconds")} left today on this site. Arrow keys move it.`
      : "No time left today on this site.");
    if (!pill.box.hasAttribute("aria-expanded")) pill.box.setAttribute("aria-expanded", "false");
    if (!pill.placed) { pill.placed = true; place(pill.box, pill.offset()); }
    renderCard();
  }

  // ── One word when five minutes are left ────────────────────────────────
  // Once a day per site, for ten seconds, and only when the person left it on.
  const NUDGE_SECONDS = 5 * 60;
  const NUDGE_KEY = `unrot-nudge:${HOST}`;
  let nudgeBox = null;
  function nudge() {
    if (!reply?.nudge || !reply.pill || nudgeBox) return;
    const left = reply.pill.leftSeconds - counted;
    if (left > NUDGE_SECONDS || left < NUDGE_SECONDS - 60) return;
    const today = new Date().toDateString();
    try { if (localStorage.getItem(NUDGE_KEY) === today) return; localStorage.setItem(NUDGE_KEY, today); } catch { return; }
    const box = document.createElement("div");
    box.className = "chip nudge";
    box.setAttribute("role", "status");
    const img = document.createElement("img");
    img.src = icon("hourglass");
    img.alt = "";
    const text = document.createElement("span");
    const strong = document.createElement("b");
    strong.textContent = "5 minutes";
    text.append(strong, " left here today");
    box.append(img, text);
    ui().root.append(box);
    nudgeBox = box;
    setTimeout(() => box.remove(), 10000);
  }

  // ── "Still need YouTube?" once a visit ─────────────────────────────────
  // A visit is this tab on this site; it starts again after half an hour away.
  // Asked after `reply.still` minutes in front; "5 more minutes" asks once more.
  const VISIT_KEY = `unrot-visit:${HOST}`;
  const VISIT_GAP_MS = 30 * 60 * 1000;
  const MORE_SECONDS = 5 * 60;
  const NAMES = { "youtube.com": "YouTube", "x.com": "X", "twitter.com": "X", "reddit.com": "Reddit", "instagram.com": "Instagram",
                  "tiktok.com": "TikTok", "facebook.com": "Facebook", "linkedin.com": "LinkedIn", "twitch.tv": "Twitch",
                  "netflix.com": "Netflix", "pinterest.com": "Pinterest", "snapchat.com": "Snapchat", "threads.net": "Threads" };
  const siteName = () => NAMES[Object.keys(NAMES).find((h) => HOST === h || HOST.endsWith(`.${h}`)) ?? ""] ?? HOST;
  let visit = null;               // { seconds, at, askAt, done }
  let stillBox = null;
  function readVisit() {
    if (visit) return visit;
    try { visit = JSON.parse(sessionStorage.getItem(VISIT_KEY) || "null"); } catch { visit = null; }
    if (!visit || !Number.isFinite(visit.seconds) || Date.now() - (visit.at || 0) > VISIT_GAP_MS) {
      visit = { seconds: 0, at: Date.now(), askAt: null, done: false };
    }
    return visit;
  }
  function saveVisit() {
    try { sessionStorage.setItem(VISIT_KEY, JSON.stringify(visit)); } catch { /* the page forbids storage: the count lives in memory */ }
  }
  function closeStill() { stillBox?.remove(); stillBox = null; }
  function stillTick(seconds) {
    if (!reply?.still || stillBox) return;
    const v = readVisit();
    v.seconds += seconds;
    v.at = Date.now();
    if (v.askAt == null) v.askAt = reply.still * 60;
    saveVisit();
    if (v.done || v.seconds < v.askAt || document.visibilityState !== "visible") return;
    const box = document.createElement("div");
    box.className = "card still";
    box.setAttribute("role", "dialog");
    box.setAttribute("aria-label", `Still need ${siteName()}?`);
    const img = document.createElement("img");
    img.src = icon("pause");
    img.alt = "";
    const big = document.createElement("div");
    big.className = "big";
    big.textContent = `Still need ${siteName()}?`;
    const small = document.createElement("small");
    small.textContent = `${Math.round(v.seconds / 60)} minutes on this visit`;
    const acts = document.createElement("div");
    acts.className = "acts";
    const done = document.createElement("button");
    done.type = "button";
    done.className = "gold";
    done.textContent = "I’m done";
    done.addEventListener("click", () => { v.done = true; saveVisit(); closeStill(); act("unrotLeave"); });
    const more = document.createElement("button");
    more.type = "button";
    // Once more after five minutes; after that this visit is left alone.
    const last = v.askAt > reply.still * 60;
    more.textContent = last ? "Keep going" : "5 more minutes";
    more.addEventListener("click", () => {
      if (last) v.done = true; else v.askAt = v.seconds + MORE_SECONDS;
      saveVisit();
      closeStill();
    });
    acts.append(done, more);
    box.append(img, big, small, acts);
    box.addEventListener("keydown", (event) => { if (event.key === "Escape") { event.stopPropagation(); more.click(); } });
    ui().root.append(box);
    stillBox = box;
    done.focus();
  }

  // ── Pictures hidden on the page ─────────────────────────────────────────
  const HIDDEN = '[data-hisn-visual="adult-hidden"], [data-hisn-visual="person-hidden"]';
  function hiddenCount() {
    // The visual checks mark the page root when they run; without them there is nothing to count.
    if (!document.documentElement.hasAttribute("data-hisn-visual-gate")) return 0;
    return document.querySelectorAll(HIDDEN).length;
  }

  /** The app's Feeds rule draws its own "Feed hidden · Unlure" from html::after. */
  function feedNoteFromRule() {
    try {
      const content = getComputedStyle(document.documentElement, "::after").content;
      return typeof content === "string" && content.includes("Unlure");
    } catch { return false; }
  }

  function feedHiddenHere() {
    if (!reply?.calm?.feed) return false;
    return C.feedSelectors(HOST, location.pathname).some((selector) => {
      try { return !!document.querySelector(selector); } catch { return false; }
    });
  }

  function render() {
    if (stopped) return;
    applyCalm();
    const ruleNote = feedNoteFromRule();
    const notes = [];
    const count = hiddenCount();
    if (count > 0 && !dismissed.has("hidden")) notes.push(["hidden", `${C.hiddenText(count)} · Unlure`, "eye"]);
    if (reply?.gray === true && !dismissed.has("gray")) notes.push(["gray", "Gray on this site · Unlure"]);
    if (!ruleNote && feedHiddenHere() && !dismissed.has("feed")) notes.push(["feed", "Feed hidden · Unlure"]);
    const wanted = new Set(notes.map(([kind]) => kind));
    for (const kind of NOTE_ORDER) if (!wanted.has(kind)) dropNote(kind);
    for (const [kind, text, iconName] of notes) note(kind, text, iconName);
    if (layer) {
      layer.gray.hidden = reply?.gray !== true;
      // Sit above the rule's own note rather than on top of it.
      layer.notes.style.bottom = ruleNote ? "62px" : "16px";
    }
    renderPill();
    nudge();
    switchAutoplayOff();
  }

  // ── Autoplay: the player's own switch, once per video ──────────────────
  function switchAutoplayOff() {
    const selectors = reply ? C.autoplayToggles(HOST, reply.calm) : [];
    if (!selectors.length) return;
    const video = location.pathname + location.search;
    if (autoplay.path !== video) {
      autoplay = { path: video, until: Date.now() + AUTOPLAY_WINDOW_MS, clicks: 0, lastClick: 0, done: false };
    }
    // Wait for the page's own scripts: a switch pressed before they listen does nothing.
    if (autoplay.done || Date.now() > autoplay.until || document.readyState === "loading") return;
    let toggle = null;
    for (const selector of selectors) {
      try { toggle = document.querySelector(selector); } catch { toggle = null; }
      if (toggle) break;
    }
    if (!toggle) {
      // Seen off after our press: done. If the person turns it back on for this
      // video, that is their choice and it is left alone.
      if (autoplay.clicks > 0) autoplay.done = true;
      return;
    }
    // Still on: press it, and once more later only if the first press did not take.
    if (autoplay.clicks >= 3 || Date.now() - autoplay.lastClick < 1500) return;
    autoplay.clicks += 1;
    autoplay.lastClick = Date.now();
    (toggle.closest("button") ?? toggle).click();
  }

  // ── Asking the worker ───────────────────────────────────────────────────
  function stop() {
    stopped = true;
    observer.disconnect();
    clearInterval(ticker);
    calmStyle.remove();
    layer?.el.remove();
  }

  async function ask() {
    if (stopped) return;
    if (asking) return asking;
    asking = (async () => {
      let answer = null;
      try {
        answer = await Promise.race([
          chrome.runtime.sendMessage({ type: "unrotPage", url: location.href }),
          new Promise((resolve) => setTimeout(() => resolve(null), ASK_TIMEOUT_MS)),
        ]);
      } catch {
        // The extension was updated or removed under this page: leave it as it was.
        if (!chrome.runtime?.id) { stop(); return; }
      }
      if (answer?.ok === true) {
        reply = { calm: C.cleanCalm(answer.calm), gray: answer.gray === true || answer.calm?.gray === true, nudge: answer.nudge === true,
                  still: Number.isInteger(answer.still) && answer.still > 0 ? answer.still : null,
                  pill: answer.pill && Number.isFinite(answer.pill.leftSeconds) ? answer.pill : null };
        replyAt = Date.now();
        counted = 0;
      }
      render();
    })().finally(() => { asking = null; });
    return asking;
  }

  function onNavigate() {
    const path = location.pathname;
    if (path === lastPath) return;
    lastPath = path;
    dismissed.delete("feed");
    ask();
  }

  // ── Watching the page ───────────────────────────────────────────────────
  let recount = null;
  const observer = new MutationObserver(() => {
    if (recount !== null) return;
    recount = setTimeout(() => { recount = null; render(); }, RECOUNT_MS);
  });
  observer.observe(document.documentElement, {
    subtree: true, childList: true, attributes: true,
    attributeFilter: ["data-hisn-visual", "data-hisn-visual-gate", "aria-checked", "aria-pressed"],
  });

  // One clock for the countdown, the address and the refresh.
  const ticker = setInterval(() => {
    if (stopped) return;
    const now = Date.now();
    const visible = document.visibilityState === "visible";
    const step = Math.min(2, Math.max(0, (now - lastTick) / 1000));
    if (visible && reply?.pill) counted += step;
    if (visible && reply?.still) stillTick(step);
    lastTick = now;
    onNavigate();
    if (reply?.pill) {
      renderPill();
      nudge();
      if (visible && now - replyAt >= REFRESH_MS) ask();
    }
    if (layer && !layer.el.isConnected) render();
    else if (reply && !autoplay.done) switchAutoplayOff();
  }, 1000);

  document.addEventListener("DOMContentLoaded", render);
  addEventListener("popstate", onNavigate);
  document.addEventListener("yt-navigate-finish", onNavigate, true);
  try { globalThis.navigation?.addEventListener("navigatesuccess", onNavigate); } catch { /* no Navigation API */ }
  document.addEventListener("visibilitychange", () => {
    lastTick = Date.now();
    if (document.visibilityState === "visible" && reply?.pill) ask();
  });
  try {
    chrome.storage.onChanged.addListener((changes, area) => {
      if (area === "local" && ("unrotCalm" in changes || "unrotPrefs" in changes)) ask();
    });
  } catch { /* storage events unavailable */ }

  lastPath = location.pathname;
  ask();
})();
