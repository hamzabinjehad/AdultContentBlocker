/**
 * Calm pages: which parts of which sites Unrot can hide, and the small pure
 * helpers the in-page script shares with its tests.
 *
 * A classic script, not a module: it runs as the first file of Unrot's
 * in-page registration (worker/unrot-page.js), the settings page loads it
 * with a plain <script>, and the jsc suite load()s it. Everything is exposed
 * as `globalThis.UnrotCalm`.
 *
 * Each site lists only the parts it can honestly hide. A selector a site has
 * stopped using simply never matches, so drift costs tidiness, never the
 * page: nothing here removes a node, it only hides it with CSS, and every
 * selector is scoped tightly enough not to hide what the person came for.
 *
 * Coverage, per site (desktop web unless it says mobile):
 *
 *   YouTube    feed         home grid (desktop and m.youtube.com)
 *              shorts       Shorts shelves, tiles, the Shorts tab and guide entry
 *              suggestions  the column beside a video, end-screen cards and the
 *                           wall of videos at the end
 *              autoplay     switches the player's Autoplay toggle off once per
 *                           video, only when it is on; hides the up-next overlay
 *              comments     the comment section and the comments panel
 *                           (desktop and m.youtube.com)
 *   Instagram  feed         the home feed only (on "/"), never a post page
 *              shorts       links to Reels
 *   Facebook   feed         the News Feed only (on "/" and /home.php), not groups
 *              shorts       links to Reels
 *   X          feed         the For you / Following timeline on /home
 *              suggestions  the right column's Trends and Who to follow
 *   Reddit     feed         Home, Popular, All and the sorted front pages, never
 *                           a community's own page (new and old Reddit)
 *              comments     the comment tree under a post (new and old Reddit)
 *   TikTok     feed         the For You list on "/" and /foryou
 *
 * Instagram, Facebook and X give no stable names to their suggestions or
 * comments (only localized labels and generated class names), so those parts
 * are not offered there rather than guessed at. Gray works on every site.
 */
(() => {
  /** Every part a person can switch, in the order the popup and settings show them. */
  const PARTS = Object.freeze(["feed", "shorts", "suggestions", "autoplay", "comments", "gray"]);

  const PART_LABELS = Object.freeze({
    feed: "Home feed",
    shorts: "Short videos",
    suggestions: "Suggestions",
    autoplay: "Autoplay next",
    comments: "Comments",
    gray: "Gray for this site",
  });

  // YouTube's Shorts surfaces are kept identical to content/short-video.js's
  // HIDDEN list (test/unrot-page.test.js holds them together), so turning on
  // Short videos here and in Hisn's switch hides the same things.
  const YOUTUBE_SHORTS = [
    "ytd-reel-shelf-renderer", "ytd-rich-shelf-renderer[is-shorts]",
    "ytd-rich-section-renderer:has(ytd-rich-shelf-renderer[is-shorts])",
    "ytd-guide-entry-renderer:has(a[href^='/shorts'])", "ytd-mini-guide-entry-renderer:has(a[href^='/shorts'])",
    "yt-tab-shape[tab-title='Shorts']", "ytm-reel-shelf-renderer", "ytm-shorts-lockup-view-model",
    "ytm-pivot-bar-item-renderer:has(.pivot-shorts)", "grid-shelf-view-model:has(ytm-shorts-lockup-view-model)",
    "ytd-video-renderer:has(a[href^='/shorts/'])", "ytd-rich-item-renderer:has(a[href^='/shorts/'])",
  ];

  /**
   * `rules` are groups of selectors; a group with `path` (a RegExp source,
   * tested against location.pathname) applies only on matching pages.
   * Feed selectors include lib/distraction.js FEED_SELECTORS for the same
   * surface, so a Feeds rule from the app and Calm hide the same thing.
   */
  const SITES = Object.freeze([
    {
      id: "youtube", name: "YouTube", domains: ["youtube.com", "youtube-nocookie.com"],
      parts: {
        feed: { rules: [
          { css: ["ytd-browse[page-subtype='home'] ytd-rich-grid-renderer", "ytd-browse[page-subtype='home'] #contents"] },
          { path: "^/$", css: ["ytm-browse ytm-rich-grid-renderer"] },
        ] },
        shorts: { rules: [{ css: YOUTUBE_SHORTS }] },
        suggestions: { label: "Suggestions beside a video", rules: [
          { css: ["ytd-watch-flexy #related", ".ytp-endscreen-content", ".ytp-ce-element"] },
        ] },
        autoplay: {
          rules: [{ css: [".ytp-autonav-endscreen-countdown-overlay", ".ytp-autonav-endscreen-upnext-container"] }],
          // The player's own switch, only while it reads "on".
          toggleOn: [".ytp-autonav-toggle-button[aria-checked='true']",
                     ".ytm-autonav-toggle-button-container[aria-pressed='true']"],
        },
        comments: { rules: [
          { css: ["ytd-comments#comments", "ytd-watch-flexy #comments",
                  "ytd-engagement-panel-section-list-renderer[target-id='engagement-panel-comments-section']",
                  "ytm-comment-section-renderer", "ytm-comments-entry-point-header-renderer"] },
        ] },
      },
    },
    {
      id: "instagram", name: "Instagram", domains: ["instagram.com"],
      parts: {
        feed: { rules: [{ path: "^/$", css: ["main article", "main [role='feed']"] }] },
        shorts: { label: "Reels", rules: [{ css: ["a[href='/reels/']", "a[href^='/reels/']", "a[href^='/reel/']"] }] },
      },
    },
    {
      id: "facebook", name: "Facebook", domains: ["facebook.com"],
      parts: {
        feed: { rules: [{ path: "^/(home\\.php)?$", css: ["div[role='feed']"] }] },
        shorts: { label: "Reels", rules: [{ css: ["a[href^='/reel/']", "a[href*='facebook.com/reel/']", "a[href^='/reels/']"] }] },
      },
    },
    {
      id: "x", name: "X", domains: ["x.com", "twitter.com"],
      parts: {
        feed: { rules: [{ path: "^/home/?$", css: ["[data-testid='primaryColumn'] section[role='region']",
                                                    "[data-testid='primaryColumn'] [aria-label*='Timeline']"] }] },
        suggestions: { label: "Trends and who to follow", rules: [
          { css: ["[data-testid='sidebarColumn'] section[role='region']"] },
        ] },
      },
    },
    {
      id: "reddit", name: "Reddit", domains: ["reddit.com"],
      parts: {
        feed: { rules: [{ path: "^/((best|hot|new|top|rising)/?|r/(popular|all)(/.*)?)?$",
                          css: ["shreddit-feed", "#siteTable"] }] },
        comments: { rules: [{ path: "/comments/", css: ["shreddit-comment-tree", ".commentarea"] }] },
      },
    },
    {
      id: "tiktok", name: "TikTok", domains: ["tiktok.com"],
      parts: {
        feed: { label: "For You feed", rules: [{ path: "^/(foryou/?)?$",
                                                 css: ["[data-e2e='recommend-list-item-container']"] }] },
      },
    },
  ]);

  /** A page's host, lower-cased, without a trailing dot or "www.". */
  function cleanHost(host) {
    return String(host ?? "").trim().toLowerCase().replace(/\.$/, "").replace(/^www\./, "");
  }

  /** The site entry for a host or any of its subdomains (m.youtube.com), or null. */
  function siteFor(host) {
    const h = cleanHost(host);
    if (!h) return null;
    return SITES.find((site) => site.domains.some((d) => h === d || h.endsWith(`.${d}`))) ?? null;
  }

  /** The parts this host offers, in PARTS order. Gray is offered everywhere. */
  function partsFor(host) {
    const site = siteFor(host);
    return PARTS.filter((part) => part === "gray" || !!site?.parts[part]);
  }

  /** The label for one part on one host ("Reels" on Instagram, "Suggestions beside a video" on YouTube). */
  function labelFor(host, part) {
    return siteFor(host)?.parts[part]?.label ?? PART_LABELS[part] ?? part;
  }

  /** Only real switches survive: { feed: true, ... } with booleans for known parts. */
  function cleanCalm(calm) {
    const out = {};
    for (const part of PARTS) out[part] = calm?.[part] === true;
    return out;
  }

  /** How many of this host's parts are on, and how many it offers. */
  function calmCount(host, calm) {
    const parts = partsFor(host);
    const clean = cleanCalm(calm);
    return { on: parts.filter((p) => clean[p]).length, of: parts.length };
  }

  function pathMatches(rule, path) {
    if (!rule.path) return true;
    try { return new RegExp(rule.path).test(String(path || "/")); } catch { return false; }
  }

  /** The selectors to hide on this page for the switches that are on. */
  function hiddenSelectors(host, path, calm) {
    const site = siteFor(host);
    if (!site) return [];
    const clean = cleanCalm(calm);
    const selectors = [];
    for (const part of PARTS) {
      if (!clean[part] || !site.parts[part]) continue;
      for (const rule of site.parts[part].rules || []) {
        if (pathMatches(rule, path)) selectors.push(...rule.css);
      }
    }
    return [...new Set(selectors)];
  }

  /** The stylesheet for those selectors, or "" when nothing is hidden. */
  function calmCSS(host, path, calm) {
    const selectors = hiddenSelectors(host, path, calm);
    return selectors.length ? `${selectors.join(",\n")} { display: none !important; }\n` : "";
  }

  /** The feed selectors that apply here when feed is on: used to say "Feed hidden". */
  function feedSelectors(host, path) {
    const site = siteFor(host);
    return (site?.parts.feed?.rules || []).filter((r) => pathMatches(r, path)).flatMap((r) => r.css);
  }

  /** The player switch to turn off, when the person chose to stop autoplay here. */
  function autoplayToggles(host, calm) {
    const site = siteFor(host);
    if (!site?.parts.autoplay || cleanCalm(calm).autoplay !== true) return [];
    return site.parts.autoplay.toggleOn || [];
  }

  // ── The time pill ────────────────────────────────────────────────────────

  /** The last five minutes turn the pill gold. */
  const GOLD_SECONDS = 5 * 60;

  /** What the pill says: "12 m", "1 h 5 m", "40 s"; minutes round up so
   *  "1 m" means some time is still left. */
  function pillTime(leftSeconds) {
    const left = Math.max(0, Math.ceil(Number(leftSeconds) || 0));
    if (left < 60) return `${left} s`;
    const minutes = Math.ceil(left / 60);
    if (minutes < 60) return `${minutes} m`;
    const h = Math.floor(minutes / 60), m = minutes % 60;
    return m ? `${h} h ${m} m` : `${h} h`;
  }

  /**
   * The whole pill from the worker's reply and the seconds counted locally
   * since it arrived. null when there is nothing to show.
   */
  function pillState(pill, elapsedSeconds = 0) {
    if (!pill || !Number.isFinite(pill.leftSeconds)) return null;
    const left = Math.max(0, pill.leftSeconds - Math.max(0, Number(elapsedSeconds) || 0));
    const limit = Number.isFinite(pill.limitSeconds) && pill.limitSeconds > 0 ? pill.limitSeconds : null;
    return {
      left,
      value: left > 0 ? pillTime(left) : "",
      text: left > 0 ? "left today" : "No time left today",
      // The bar fills as the day's time is used, as drawn: 12 m left of an hour is 80%.
      fraction: limit ? Math.min(1, Math.max(0, 1 - left / limit)) : null,
      gold: left <= GOLD_SECONDS,
    };
  }

  /** "1 picture hidden", "3 pictures hidden". */
  function hiddenText(count) {
    const n = Math.max(0, Math.floor(Number(count) || 0));
    return `${n} ${n === 1 ? "picture" : "pictures"} hidden`;
  }

  /** Keep a dragged pill on screen: offsets from the bottom-right corner. */
  function clampOffset(offset, viewport, size, margin = 8) {
    const maxRight = Math.max(margin, viewport.width - size.width - margin);
    const maxBottom = Math.max(margin, viewport.height - size.height - margin);
    const r = Number.isFinite(offset?.right) ? offset.right : 24;
    const b = Number.isFinite(offset?.bottom) ? offset.bottom : 24;
    return { right: Math.min(maxRight, Math.max(margin, r)), bottom: Math.min(maxBottom, Math.max(margin, b)) };
  }

  globalThis.UnrotCalm = Object.freeze({
    PARTS, PART_LABELS, SITES, YOUTUBE_SHORTS, GOLD_SECONDS,
    cleanHost, siteFor, partsFor, labelFor, cleanCalm, calmCount,
    hiddenSelectors, calmCSS, feedSelectors, autoplayToggles,
    pillTime, pillState, hiddenText, clampOffset,
  });
})();
