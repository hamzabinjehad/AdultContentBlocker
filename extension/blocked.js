/**
 * Block page.
 *
 * Deliberately unhelpful about *how* to get around it, and deliberately calm.
 * Shame and alarm language ("ACCESS DENIED", warning triangles) reliably makes
 * people fight the tool. A neutral page that reminds them this was their own
 * decision, and shows how long is left, is what keeps a lock intact.
 */

import { initLanguage, t } from "./lib/i18n.js";
import { renderIcons } from "./lib/icons.js";
import { BREATH, NEEDS, recordPause, reminderFor } from "./lib/pause.js";

await initLanguage();
renderIcons();

const REASONS = new Set(["domain", "strict", "custom", "terms", "shortvideo", "pictures"]);
const NEED_ICONS = { tired: "moon", lonely: "users", stressed: "wind", bored: "sparkles" };

function formatRemaining(ms) {
  if (ms <= 0) return null;
  const total = Math.floor(ms / 1000);
  const d = Math.floor(total / 86400);
  const h = Math.floor((total % 86400) / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  if (d > 0) return t("dur.dhm", d, h, m);
  if (h > 0) return t("dur.hm", h, m);
  if (m > 0) return t("dur.ms", m, s);
  return t("dur.s", s);
}

function render(state) {
  const params = new URLSearchParams(location.search);
  const reason = REASONS.has(params.get("reason")) ? params.get("reason") : "default";

  document.getElementById("title").textContent = t(`blocked.${reason}.title`);
  document.getElementById("subtitle").textContent = t(`blocked.${reason}.subtitle`);

  const timerEl = document.getElementById("timer");
  const noteEl = document.getElementById("note");

  const tick = () => {
    const remaining = formatRemaining((state.lockUntil || 0) - Date.now());
    if (!remaining) {
      timerEl.hidden = true;
      return;
    }
    timerEl.hidden = false;
    // Built from nodes, not innerHTML: the phrase is translated, and a
    // translation is text, never markup.
    const [before, after = ""] = t("blocked.lockEndsIn", "\u0000").split("\u0000");
    const strong = document.createElement("strong");
    strong.textContent = remaining;
    timerEl.replaceChildren(before, strong, after);
  };
  tick();
  setInterval(tick, 1000);

  if (state.failClosed) {
    noteEl.textContent = t("blocked.failClosed");
  }
}

/** How recent a stashed block must be to trust that it is THIS page's. The
 *  block page carries no identifier of its own — deliberately, so nothing about
 *  the blocked address lands in history — so recency is the only link back to
 *  the `chrome.storage.session` entry the worker wrote. */
const RECENT_MS = 5 * 60 * 1000;

function showStatus(el, kind, text) {
  el.className = "report-status " + kind;
  el.textContent = text;
  el.hidden = false;
}

const LOCKED_NOTE = t("blocked.lockedNote");

/**
 * Only for a content-check block: show the words that triggered it and let the
 * person point at the one that is WRONG, or say the whole site is fine.
 *
 * The words come from session storage the worker filled — memory-only, never
 * persisted, and read here in an extension page, a trusted context. Each is put
 * on screen with textContent, never innerHTML, so a term can never act as
 * markup. Reporting is a local correction, not a message to anyone: tapping a
 * word stops it counting as adult text; the site button exempts this host. Both
 * only tighten-nothing while a lock is active.
 */
async function setupContentReport() {
  if (new URLSearchParams(location.search).get("reason") !== "terms") return;

  const rowEl = document.getElementById("reportRow");
  const matchedEl = document.getElementById("matched");
  const hintEl = document.getElementById("reportHint");
  const statusEl = document.getElementById("reportStatus");
  const siteBtn = document.getElementById("reportSite");

  let last = null;
  try {
    ({ lastTextBlock: last } = await chrome.storage.session.get("lastTextBlock"));
  } catch { /* no session storage — offer the site button without the words */ }

  const fresh = last && Date.now() - (last.at || 0) < RECENT_MS;
  const host = fresh ? (last.host || "") : "";
  const terms = fresh && Array.isArray(last.terms) ? last.terms : [];

  if (terms.length) {
    matchedEl.textContent = t("blocked.matched");
    for (const term of terms) {
      const chip = document.createElement("button");
      chip.type = "button";
      chip.className = "w";
      chip.textContent = term;               // never innerHTML
      chip.addEventListener("click", () => {
        chip.disabled = true;
        rowEl.open = true; // show the confirmation next to the report controls
        chrome.runtime.sendMessage({ type: "reportWrongWord", term }, (res) => {
          res = res || {};
          if (res.ok) {
            chip.classList.add("done");
            showStatus(statusEl, "ok", t("blocked.wordOk", res.term));
          } else if (res.reason === "locked") {
            chip.disabled = false;
            showStatus(statusEl, "locked", LOCKED_NOTE);
          } else {
            chip.disabled = false;
            showStatus(statusEl, "err", t("blocked.fileErr"));
          }
        });
      });
      matchedEl.appendChild(chip);
    }
    matchedEl.hidden = false;
  } else {
    hintEl.hidden = true;                     // no words to tap; just the site option
  }

  rowEl.hidden = false;
  siteBtn.addEventListener("click", () => {
    siteBtn.disabled = true;
    chrome.runtime.sendMessage({ type: "reportWrongBlock", host }, (res) => {
      res = res || {};
      if (res.ok) {
        showStatus(statusEl, "ok", t("blocked.siteOk", res.host));
        if (res.host) {
          const a = document.createElement("a");
          a.href = "https://" + res.host + "/";
          a.textContent = t("blocked.open", res.host);
          statusEl.appendChild(document.createElement("br"));
          statusEl.appendChild(a);
        }
      } else if (res.reason === "locked") {
        showStatus(statusEl, "locked", LOCKED_NOTE);
      } else if (res.reason === "no-host") {
        showStatus(statusEl, "err", t("blocked.noHost"));
        siteBtn.disabled = false;
      } else {
        showStatus(statusEl, "err", t("blocked.fileErr"));
        siteBtn.disabled = false;
      }
    });
  });
}

/**
 * Three guided breaths, then a word of encouragement and a button to go again.
 * The circle grows and shrinks with CSS transitions timed to each phase; with
 * reduced motion it stays still and only the words change.
 */
function breathe() {
  const circle = document.getElementById("breathCircle");
  const label = document.getElementById("breathLabel");
  const again = document.getElementById("breatheAgain");
  const steps = [...document.querySelectorAll("#breathSteps span")];
  steps.forEach((step) => step.classList.remove("done"));
  again.hidden = true;
  let cycle = 0;
  const phase = (inhale) => {
    circle.style.transitionDuration = `${inhale ? BREATH.inMs : BREATH.outMs}ms`;
    circle.classList.toggle("full", inhale);
    label.textContent = t(inhale ? "pause.breatheIn" : "pause.breatheOut");
    setTimeout(() => {
      if (inhale) return phase(false);
      steps[cycle]?.classList.add("done");
      if (++cycle < BREATH.cycles) return phase(true);
      label.textContent = t("pause.breathDone");
      again.hidden = false;
    }, inhale ? BREATH.inMs : BREATH.outMs);
  };
  phase(true);
}

/** The reminder and today's tally. Counting is best-effort: without storage
 *  the pause still shows, with the first reminder and no count. */
async function setupPause() {
  let tally = null;
  try {
    const { pauseTally } = await chrome.storage.local.get("pauseTally");
    tally = recordPause(pauseTally);
    await chrome.storage.local.set({ pauseTally: tally });
  } catch { /* storage unavailable — show the pause without a count */ }

  document.getElementById("reminder").textContent = t(`pause.reminder.${reminderFor(tally?.count)}`);
  if (tally) {
    const tallyEl = document.getElementById("tally");
    tallyEl.textContent = tally.count === 1 ? t("pause.tally.first") : t("pause.tally.many", tally.count);
    tallyEl.hidden = false;
  }

  const needsEl = document.getElementById("needs");
  const tipEl = document.getElementById("needTip");
  for (const need of NEEDS) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "secondary need";
    const icon = document.createElement("span");
    icon.dataset.icon = NEED_ICONS[need] || "sparkles";
    icon.setAttribute("aria-hidden", "true");
    const label = document.createElement("span");
    label.textContent = t(`pause.need.${need}`);
    button.replaceChildren(icon, label);
    button.setAttribute("aria-pressed", "false");
    button.addEventListener("click", () => {
      for (const other of needsEl.children) other.setAttribute("aria-pressed", String(other === button));
      tipEl.textContent = t(`pause.need.${need}.tip`);
      tipEl.hidden = false;
    });
    needsEl.appendChild(button);
  }
  renderIcons(needsEl);

  document.getElementById("breatheAgain").addEventListener("click", breathe);
  breathe();
}

setupPause();

chrome.runtime.sendMessage({ type: "getState" }, (state) => {
  render(state || { lockUntil: 0 });
});

setupContentReport();

document.getElementById("openSettings").addEventListener("click", () => chrome.runtime.openOptionsPage());
// A close action is the quietest way out of a blocked page. If this browser
// does not let the page close its own tab, the new-tab action remains.
document.getElementById("closeTab")?.addEventListener("click", () => {
  chrome.tabs.getCurrent((tab) => {
    if (chrome.runtime.lastError || !tab?.id || !chrome.tabs.remove) {
      document.getElementById("note").textContent = t("blocked.useNewTab");
      return;
    }
    chrome.tabs.remove(tab.id, () => {
      if (chrome.runtime.lastError) document.getElementById("note").textContent = t("blocked.useNewTab");
    });
  });
});
document.getElementById("leavePage").addEventListener("click", () => {
  // A new tab avoids navigating back to the same blocked page or guessing a
  // destination that might itself be outside the user's allowed sites.
  chrome.tabs.getCurrent((tab) => {
    if (chrome.runtime.lastError || !tab?.id) {
      document.getElementById("note").textContent = t("blocked.useNewTab");
      return;
    }
    chrome.tabs.update(tab.id, { url: "chrome://newtab/" }, () => {
      if (chrome.runtime.lastError) document.getElementById("note").textContent = t("blocked.useNewTab");
    });
  });
});
