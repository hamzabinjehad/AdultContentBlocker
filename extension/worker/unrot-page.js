/**
 * Registers Unrot's in-page script (unrot/page.js) on every site in the Unrot
 * build. See unrot/README.md.
 *
 * Top frame only, at document_start, so a calm page never flashes its feed
 * and the pill is there with the page. The script itself asks the worker
 * (`unrotPage`) what to do with its own host and does nothing on a site with
 * no calm, no gray, no limit and no hidden pictures.
 *
 * Registered dynamically, like worker/scanners.js, so a registration left by
 * an older version is read back and repaired rather than trusted, and so the
 * Hisn build never carries it.
 */
import { EDITION } from "../edition.js";

export const UNROT_PAGE_SCRIPT = Object.freeze({
  id: "unrot-page",
  js: ["unrot/calm-sites.js", "unrot/page.js"],
  css: ["unrot/page.css"],
  matches: ["http://*/*", "https://*/*"],
});

/** Every field of the registration, read back; the browser sorts `matches`. */
export function unrotPageRegistrationMatches(current) {
  if (!current || current.id !== UNROT_PAGE_SCRIPT.id) return false;
  const same = (a, b) => JSON.stringify(a || []) === JSON.stringify(b || []);
  const sorted = (list) => [...(list || [])].sort();
  if (!same(current.js, UNROT_PAGE_SCRIPT.js) || !same(current.css, UNROT_PAGE_SCRIPT.css)) return false;
  if (!same(sorted(current.matches), sorted(UNROT_PAGE_SCRIPT.matches))) return false;
  return current.runAt === "document_start" && current.allFrames !== true
    && current.persistAcrossSessions === true
    && (current.world === undefined || current.world === "ISOLATED")
    && !(current.excludeMatches || []).length
    && !(current.includeGlobs || []).length && !(current.excludeGlobs || []).length;
}

let starting = null;

/** Called on every worker start. Idempotent: a matching registration is left alone. */
export function startUnrotPage() {
  if (EDITION !== "unrot") return Promise.resolve();
  starting ??= syncUnrotPage().finally(() => { starting = null; });
  return starting;
}

async function syncUnrotPage() {
  const { id, js, css, matches } = UNROT_PAGE_SCRIPT;
  const existing = (await chrome.scripting.getRegisteredContentScripts({ ids: [id] }).catch(() => []))
    .find((script) => script.id === id);
  if (unrotPageRegistrationMatches(existing)) return;
  if (existing) await chrome.scripting.unregisterContentScripts({ ids: [id] });
  await chrome.scripting.registerContentScripts([{
    id, js, css, matches, runAt: "document_start", allFrames: false, persistAcrossSessions: true,
  }]);
  // Pages already open (an install, an update) would otherwise wait for a
  // reload. page.js starts once per page however often it is injected.
  let tabs = [];
  try { tabs = await chrome.tabs.query({ url: matches }); } catch { return; }
  await Promise.all(tabs.map(async (tab) => {
    const target = { tabId: tab.id };
    try {
      await chrome.scripting.insertCSS({ target, files: css });
      await chrome.scripting.executeScript({ target, files: js });
    } catch { /* a closed tab, or a page the browser will not let us script */ }
  }));
}
