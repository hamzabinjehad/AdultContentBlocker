/**
 * The adult switches as one ring, for the popup and the settings page.
 *
 * In Chrome and Helium there are three: adult sites (the list, in every tab),
 * words and pictures on the page, and private windows. In Safari on iPhone and
 * iPad adult sites are closed by the app's content blockers, which this
 * extension cannot see, and there is no private-window switch: there the ring
 * holds what the extension itself does, words and pictures, as two.
 *
 * Pure: the pages hand in what the worker said (`unrotPopup`'s `shield`,
 * `privateWindows` and `needs`) and put the answer on screen.
 */

/** "479,000 sites", rounded down so it never claims more. */
function sitesCount(sites) {
  if (!Number.isFinite(sites) || sites <= 0) return "Unlure’s adult site list";
  if (sites < 1000) return `${sites} sites`;
  return `${(Math.floor(sites / 1000) * 1000).toLocaleString("en-US")} sites`;
}

/**
 * The switches, each { id, title, sub, on, fix }. `on` is true, false or null
 * (not known yet). `fix` is what one tap does about an open switch:
 * `extensions` (the browser's page for this extension), `retry`, `turnOn`
 * (the page check, with `patch`), or `app` (the Unlure app decides it).
 */
export function adultSwitches({ shield = null, privateWindows = null, safari = false, appManaged = false, loading = false } = {}) {
  if (safari) {
    const pictures = shield ? shield.pictures === true : null;
    return [
      { id: "words", title: "Words on the page", sub: "Unlure’s list, checked on this device", on: shield ? true : null, fix: null },
      { id: "pictures", title: "Pictures and video", sub: pictures === false ? "Not checked yet. Experimental, on this device." : "Checked on this device, nothing uploaded",
        on: pictures, fix: pictures === false ? { kind: "turnOn", patch: { inspectVisual: true } } : null },
    ];
  }
  const sites = !shield ? null : shield.on === true;
  const sitesSub = !shield ? (loading ? "Checking…" : "Unlure didn’t answer")
    : shield.on ? `${sitesCount(shield.sites)}, in every tab`
    : shield.status === "limited" ? "Unlure can’t see every site yet"
    : shield.status === "failed" ? "The list needs repair. Unlure keeps trying."
    : "Starting…";
  const sitesFix = !shield || shield.on ? null
    : shield.status === "limited" ? { kind: "extensions" }
    : shield.status === "failed" ? { kind: "retry" } : null;

  const words = shield ? shield.words !== false : null;
  const pictures = shield ? shield.pictures === true : null;
  const page = shield ? words && pictures : null;
  const pageSub = !shield ? "Checking…"
    : page ? "Checked in this browser, nothing uploaded"
    : !words && !pictures ? "Neither words nor pictures are checked"
    : !words ? "Words on the page are not checked" : "Pictures and video are not checked";
  const pageFix = page !== false ? null
    : appManaged ? { kind: "app" }
    : { kind: "turnOn", patch: { ...(words ? {} : { inspectText: true }), ...(pictures ? {} : { inspectVisual: true }) } };

  const priv = privateWindows === true ? true : privateWindows === false ? false : null;
  return [
    { id: "sites", title: "Adult sites", sub: sitesSub, on: sites, fix: sitesFix },
    { id: "page", title: "Words and pictures on the page", sub: pageSub, on: page, fix: pageFix },
    { id: "private", title: "Private windows",
      sub: priv ? "Covered in private windows too" : "The browser keeps every extension out until you say so.",
      on: priv, fix: priv === false ? { kind: "extensions", topic: "private" } : null },
  ];
}

/** Popup and settings words for the first open switch: what it is, and the next step. */
const NEXT = {
  sites: (s) => s.fix?.kind === "extensions"
    ? { short: "Unlure can’t see every site", next: "Next: allow it on all sites. One switch.",
        verdict: "Some sites can open", step: "Next: let Unlure see every site. It takes one switch." }
    : { short: "Adult protection needs repair", next: "Unlure keeps trying. Check again.",
        verdict: "The site list needs a look", step: "Unlure keeps trying. Check again in a moment." },
  page: (s) => ({ short: s.sub, next: s.fix?.kind === "app" ? "Next: turn it on in the Unlure app." : "Next: turn the page check on. One switch.",
                  verdict: "Pages can show adult content", step: s.fix?.kind === "app" ? "Next: turn the page check on in the Unlure app." : "Next: turn on words and pictures. It takes one switch." }),
  private: () => ({ short: "Private windows are open", next: "Next: let Unlure in. One switch.",
                    verdict: "Private windows can open", step: "Next: let Unlure into private windows. It takes one switch." }),
  words: () => ({ short: "Words are not checked", next: "Next: check again in a moment.", verdict: "Pages are not read", step: "Check again in a moment." }),
  pictures: () => ({ short: "Pictures aren’t checked", next: "Next: turn the picture check on.",
                     verdict: "Pictures can show", step: "Next: turn on pictures and video. It is experimental on this device." }),
};

/**
 * The ring's count and the verdict. `tone` is ok (every switch closed), warn
 * (one is open) or wait (not known yet). `next` is the first open switch with
 * its words, or null.
 */
export function ringSummary(switches, { safari = false } = {}) {
  const of = switches.length;
  const closed = switches.filter((s) => s.on === true).length;
  const unknown = switches.some((s) => s.on === null);
  const open = switches.find((s) => s.on === false) ?? null;
  const next = open ? { ...open, ...NEXT[open.id](open) } : null;
  const tone = open ? "warn" : unknown ? "wait" : "ok";
  const count = `${closed} of ${of} closed`;
  const verdict = next ? next.verdict : unknown ? "Checking protection…"
    : safari ? "This page is checked" : "Adult content is closed";
  const step = next ? next.step : unknown ? "One moment."
    : safari ? "Words and pictures are checked on this device. The Unlure app closes adult sites in all of Safari."
    : "In every tab and every window of this browser.";
  return { closed, of, tone, count, switchesCount: `${closed} of ${of} switches closed`, verdict, step, next };
}

/** The ring as arcs: one per switch, a small gap between, closed ones lit. Angles in degrees from the top. */
export function ringArcs(switches, gap = 14) {
  const of = Math.max(1, switches.length);
  const span = 360 / of;
  return switches.map((s, i) => ({ id: s.id, from: i * span + gap / 2, to: (i + 1) * span - gap / 2, lit: s.on === true }));
}

/** An SVG arc path on a circle of radius r around (c, c), from and to in degrees clockwise from the top. */
export function arcPath(c, r, from, to) {
  const point = (deg) => {
    const rad = (deg - 90) * Math.PI / 180;
    return `${(c + r * Math.cos(rad)).toFixed(2)} ${(c + r * Math.sin(rad)).toFixed(2)}`;
  };
  return `M ${point(from)} A ${r} ${r} 0 ${to - from > 180 ? 1 : 0} 1 ${point(to)}`;
}
