/**
 * The settings page's pure half: places, times and lists, with no browser in
 * it, so test/unrot-page.test.js can hold it with JavaScriptCore alone.
 *
 * The worker (worker/unrot.js) is the authority on what is saved; these
 * checks only let the page say what is wrong before it asks, in the same
 * terms the worker uses: at most three places, a label of 40 characters or
 * fewer, a web address or the new tab page, and one of Unrot's objects.
 */

export const MAX_PLACES = 3;
export const MAX_LABEL = 40;
export const NEW_TAB = "chrome://newtab";
export const DEFAULT_PLACES = Object.freeze([{ label: "New tab", url: NEW_TAB, icon: "rocket" }]);

/** Every object a place may use (unrot/icons/*.webp, the same list as the worker). */
export const OBJECTS = Object.freeze(["bolt", "book", "dial", "eye", "globe", "hourglass", "lock", "medal", "moon",
  "notebook", "pause", "people", "phone", "rocket", "shield", "sprout", "target", "watch"]);

/** The ones offered in the picker: objects that read as a place to go, not as a check. */
export const PLACE_OBJECTS = Object.freeze(["rocket", "notebook", "book", "globe", "target", "sprout", "medal",
  "moon", "watch", "people"]);

/** What a person types, as the address to save, or null. "example.com" becomes https://example.com/. */
export function placeUrl(raw) {
  const text = String(raw ?? "").trim();
  if (!text) return null;
  if (/^(chrome|edge|brave|vivaldi|opera):\/\/newtab\/?$/i.test(text) || /^new ?tab$/i.test(text)) return NEW_TAB;
  const withScheme = /^[a-z][a-z0-9+.-]*:/i.test(text) ? text : `https://${text}`;
  const match = /^(https?):\/\/([^\s/?#@]+)([^\s]*)$/i.exec(withScheme);
  if (!match || withScheme.length > 2048) return null;
  const host = match[2].toLowerCase().replace(/:\d+$/, "");
  if (!/^[a-z0-9-]+(\.[a-z0-9-]+)+$/.test(host) && host !== "localhost") return null;
  if (host.split(".").some((label) => !label || label.startsWith("-") || label.endsWith("-"))) return null;
  return `${match[1].toLowerCase()}://${match[2].toLowerCase()}${match[3] || "/"}`;
}

/**
 * The list as typed, checked. `places` is [{label, url, icon}] straight from
 * the inputs. Returns { ok, places, errors: [{ index, field, message }] }.
 */
export function checkPlaces(places) {
  const list = Array.isArray(places) ? places : [];
  const errors = [];
  if (list.length > MAX_PLACES) errors.push({ index: MAX_PLACES, field: "list", message: `At most ${MAX_PLACES} places.` });
  const cleaned = list.slice(0, MAX_PLACES).map((place, index) => {
    const label = String(place?.label ?? "").trim();
    const url = placeUrl(place?.url);
    const icon = OBJECTS.includes(place?.icon) ? place.icon : null;
    if (!label) errors.push({ index, field: "label", message: "Give this place a name." });
    else if (label.length > MAX_LABEL) errors.push({ index, field: "label", message: `Keep the name to ${MAX_LABEL} characters.` });
    if (!url) errors.push({ index, field: "url", message: "Use a web address, like example.com, or New tab." });
    if (!icon) errors.push({ index, field: "icon", message: "Choose an object." });
    return { label, url, icon };
  });
  return { ok: errors.length === 0, places: errors.length ? null : cleaned, errors };
}

/** "My notes · Reading list · New tab". */
export function placesSummary(places) {
  const names = (Array.isArray(places) ? places : []).map((p) => String(p?.label ?? "").trim()).filter(Boolean);
  return names.length ? names.join(" · ") : "New tab";
}

/** How long ago the app last answered, in a few words. */
export function checkedAgo(at, now = Date.now()) {
  if (!Number.isFinite(at) || at <= 0) return "Not checked yet";
  const seconds = Math.max(0, Math.round((now - at) / 1000));
  if (seconds < 45) return "Checked a few seconds ago";
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `Checked ${minutes} ${minutes === 1 ? "minute" : "minutes"} ago`;
  const hours = Math.round(minutes / 60);
  if (hours < 24) return `Checked ${hours} ${hours === 1 ? "hour" : "hours"} ago`;
  return "Not checked today";
}

/** "229,000 sites": rounded down to the thousand, so it never overstates. */
export function sitesText(count) {
  if (!Number.isFinite(count) || count <= 0) return "Known adult sites";
  if (count < 1000) return `${count} sites`;
  return `${(Math.floor(count / 1000) * 1000).toLocaleString("en-US")} sites`;
}

/** One entry per line, trimmed, blank lines and repeats dropped, order kept. */
export function lines(text) {
  const seen = new Set();
  const out = [];
  for (const line of String(text ?? "").split(/\r?\n/)) {
    const value = line.trim();
    if (!value || seen.has(value.toLowerCase())) continue;
    seen.add(value.toLowerCase());
    out.push(value);
  }
  return out;
}

/** The person's own words, as Hisn's worker accepts them: 4–100 characters, at most 200. */
export function checkWords(text) {
  const words = lines(text);
  const bad = words.filter((w) => w.length < 4 || w.length > 100);
  if (bad.length) return { ok: false, message: `Each word or phrase needs 4 to 100 characters: ${bad.slice(0, 3).join(", ")}.` };
  if (words.length > 200) return { ok: false, message: "At most 200 words or phrases." };
  return { ok: true, words };
}

/** A host typed into "Add a site", or null. */
export function siteHost(raw) {
  const url = placeUrl(raw);
  if (!url || url === NEW_TAB) return null;
  const host = /^https?:\/\/([^/:?#]+)/.exec(url)[1].replace(/^www\./, "");
  return host.includes(".") ? host : null;
}
