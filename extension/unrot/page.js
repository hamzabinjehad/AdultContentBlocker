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
    .note .x:focus-visible, .pill:focus-visible { outline: 2px solid #f0b93c; outline-offset: 2px; }
    .pill { position: fixed; right: 24px; bottom: 24px; padding: 10px 15px 10px 12px; cursor: grab; touch-action: none;
            transition: background-color .25s ease, color .25s ease, box-shadow .2s ease; }
    .pill b { color: #f0b93c; font-weight: 650; font-variant-numeric: tabular-nums; }
    .pill .bar { width: 72px; height: 5px; border-radius: 99px; background: rgba(255,255,255,.14); overflow: hidden;
                 flex: none; margin-left: 2px; }
    .pill .bar i { display: block; height: 100%; border-radius: inherit; background: #f0b93c; transition: width .6s ease; }
    .pill.gold { background: #f0b93c; color: #2a1d00; box-shadow: 0 6px 20px rgba(0,0,0,.35), 0 0 0 1px rgba(42,29,0,.25); }
    .pill.gold b { color: #2a1d00; font-weight: 700; }
    .pill.gold .bar { background: rgba(42,29,0,.18); }
    .pill.gold .bar i { background: #2a1d00; }
    .pill.drag { cursor: grabbing; box-shadow: 0 12px 32px rgba(0,0,0,.45), 0 0 0 1px rgba(255,255,255,.16); transition: none; }
    @media (prefers-reduced-motion: reduce) { .pill, .pill .bar i { transition: none; } }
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
      if (drag.moved) saveOffset(offset);
      drag = null;
      box.classList.remove("drag");
    };
    box.addEventListener("pointerup", end);
    box.addEventListener("pointercancel", end);
    // Arrow keys move it too, for anyone not using a pointer.
    box.addEventListener("keydown", (event) => {
      const step = { ArrowLeft: [NUDGE, 0], ArrowRight: [-NUDGE, 0], ArrowUp: [0, NUDGE], ArrowDown: [0, -NUDGE] }[event.key];
      if (!step) return;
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
  function renderPill() {
    const state = reply?.pill ? C.pillState(reply.pill, counted) : null;
    if (!state) { layer?.pill?.box.remove(); if (layer) layer.pill = null; return; }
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
    if (!pill.placed) { pill.placed = true; place(pill.box, pill.offset()); }
  }

  // ── Pictures hidden on the page ─────────────────────────────────────────
  const HIDDEN = '[data-hisn-visual="adult-hidden"], [data-hisn-visual="person-hidden"]';
  function hiddenCount() {
    // The visual checks mark the page root when they run; without them there is nothing to count.
    if (!document.documentElement.hasAttribute("data-hisn-visual-gate")) return 0;
    return document.querySelectorAll(HIDDEN).length;
  }

  /** The app's Feeds rule draws its own "Feed hidden · Unrot" from html::after. */
  function feedNoteFromRule() {
    try {
      const content = getComputedStyle(document.documentElement, "::after").content;
      return typeof content === "string" && content.includes("Unrot");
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
    if (count > 0 && !dismissed.has("hidden")) notes.push(["hidden", `${C.hiddenText(count)} · Unrot`, "eye"]);
    if (reply?.gray === true && !dismissed.has("gray")) notes.push(["gray", "Gray on this site · Unrot"]);
    if (!ruleNote && feedHiddenHere() && !dismissed.has("feed")) notes.push(["feed", "Feed hidden · Unrot"]);
    const wanted = new Set(notes.map(([kind]) => kind));
    for (const kind of NOTE_ORDER) if (!wanted.has(kind)) dropNote(kind);
    for (const [kind, text, iconName] of notes) note(kind, text, iconName);
    if (layer) {
      layer.gray.hidden = reply?.gray !== true;
      // Sit above the rule's own note rather than on top of it.
      layer.notes.style.bottom = ruleNote ? "62px" : "16px";
    }
    renderPill();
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
        reply = { calm: C.cleanCalm(answer.calm), gray: answer.gray === true || answer.calm?.gray === true,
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
    if (visible && reply?.pill) counted += Math.min(2, Math.max(0, (now - lastTick) / 1000));
    lastTick = now;
    onNavigate();
    if (reply?.pill) {
      renderPill();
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
