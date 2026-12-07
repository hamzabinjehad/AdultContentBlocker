/**
 * The first run: opened once when Unrot is installed. It shows what already
 * works (adult content is closed with nothing to switch on), asks for the two
 * things only the person can give (private windows, their own reason), and
 * says that limits and Focus work here with or without the Mac app.
 *
 * Each step shows its real state, read from the worker. Nothing is marked done
 * that is not done, and the jar grows from seed to sprout only as steps really
 * complete.
 */
import { send } from "../lib/messages.js";
import { alive, joy, show as showJar } from "./alive.js";

const $ = (id) => document.getElementById(id);
const safari = /Safari\//.test(navigator.userAgent) && !/Chrom(e|ium)\//.test(navigator.userAgent);
let reasonSaved = false;

function show(popup) {
  const shield = popup?.shield;
  const shieldOn = shield?.on === true;
  $("shieldState").hidden = !shieldOn;
  // Without access to every site nothing on a page can be checked, so that
  // switch comes first and nothing is called closed before it is given.
  const limited = shield?.status === "limited";
  $("stepShield").classList.toggle("gold", limited);
  $("shieldTitle").textContent = limited ? "Let Unlure see every site" : "Adult content is closed";
  $("lead").textContent = limited ? "One switch first. Then adult content is closed."
    : "Adult content is already closed. Three small things make it whole. About a minute.";
  if (limited) $("shieldDetail").textContent = safari ? "Page menu, Unlure, Always Allow on Every Website."
    : "On the browser's extensions page, give Unlure access on all sites.";
  else if (shield && !shieldOn) $("shieldDetail").textContent = "Unlure is still putting its checks in place. This takes a moment after installing.";
  else if (shieldOn) $("shieldDetail").textContent = "Known adult sites, the words on a page, pictures and video. Nothing to switch on.";
  const needsPrivate = (popup?.needs ?? []).some((n) => n.kind === "private");
  // Null when the browser will not say: then nothing is claimed either way.
  const privateKnown = !!popup?.ok;
  $("privateState").hidden = !(privateKnown && !needsPrivate) || safari;
  $("privateActs").hidden = !needsPrivate || safari;
  if (safari) $("privateDetail").textContent = "In Safari, open Settings, Safari, Extensions, Unlure and allow it in Private Browsing. Until then Unlure cannot see inside private tabs.";
  $("stepPrivate").classList.toggle("gold", needsPrivate && !safari);
  const connected = popup?.app?.connected === true;
  $("appState").hidden = !connected;
  if (connected) { $("appTitle").textContent = "Unlure on your Mac"; $("appDetail").textContent = "Connected. Rules, limits and Focus from the app reach this browser by themselves."; }
  const done = [shieldOn, privateKnown && !needsPrivate, reasonSaved].filter(Boolean).length;
  showJar(done >= 2 ? "glass-sapling.webp" : "glass-seed.webp");
}

/** Whether the Unlure button is on the toolbar. Chrome says; where the browser will not, the step is left out. */
async function showPin() {
  if (safari || !chrome.action?.getUserSettings) return;
  let pinned = null;
  try { pinned = (await chrome.action.getUserSettings())?.isOnToolbar === true; } catch { return; }
  $("stepPin").hidden = false;
  $("pinState").hidden = !pinned;
  $("stepPin").classList.toggle("gold", !pinned);
  $("pinDetail").textContent = pinned ? "It sits next to the address bar, one click away."
    : "Press the puzzle piece next to the address bar, then the pin beside Unlure. Then it is one click away.";
}

async function load() {
  const [popup, prefs] = await Promise.all([send({ type: "unrotPopup", tabId: null }, 8000), send({ type: "unrotPrefs" })]);
  if (prefs?.ok && prefs.prefs?.reason) { reasonSaved = true; if (document.activeElement !== $("reason")) $("reason").value = prefs.prefs.reason; }
  show(popup);
  showPin();
}

async function saveReason() {
  const res = await send({ type: "unrotPrefsSet", prefs: { reason: $("reason").value } });
  const msg = $("msgReason");
  if (res?.ok) { reasonSaved = !!res.prefs?.reason; if (reasonSaved) joy(); msg.className = "op-msg ok"; msg.textContent = reasonSaved ? "Saved." : ""; load(); }
  else { msg.className = "op-msg warn"; msg.textContent = "Keep it to one line of 140 characters."; }
}

$("saveReason").addEventListener("click", saveReason);
$("reason").addEventListener("keydown", (event) => { if (event.key === "Enter") { event.preventDefault(); saveReason(); } });
$("privateShow").addEventListener("click", () => {
  try { chrome.tabs.create({ url: `chrome://extensions/?id=${chrome.runtime.id}` }, () => void chrome.runtime.lastError); } catch { /* the browser's own menu has it */ }
});
$("done").addEventListener("click", async () => {
  if ($("reason").value.trim() && !reasonSaved) await saveReason();
  location.href = "day.html";
});
alive();
load();
// Coming back from the browser's own page, the private-windows step is read again.
document.addEventListener("visibilitychange", () => { if (document.visibilityState === "visible") load(); });
