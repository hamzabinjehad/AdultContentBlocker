/**
 * Short videos in Safari: the gate before content/short-video.js.
 *
 * Chrome registers content/short-video.js only while the person has chosen
 * short-video blocking, and closes TikTok with a network rule. Safari here has
 * neither registered scripts nor rule sets, so the manifest lists this file and
 * content/short-video.js on the same sites for every visit, and this gate holds
 * the second one back until the choice is on: `state.blockShortVideo` in this
 * extension's own storage, set from Unlure's settings page. Off by default, as
 * in Chrome. Switched on while a page is open, it starts on that page at once.
 *
 * TikTok is closed as a whole, as Chrome's rule does. Like content/short-video.js
 * this reads the address and nothing else; it records nothing and sends nothing.
 */
(() => {
  const SHORT_VIDEO_PAGE = "blocked.html?reason=shortvideo";

  /** The choice, read from the stored state; only an explicit true counts. */
  function chosen(state) { return state?.blockShortVideo === true; }

  function isTikTok(hostname) {
    const host = String(hostname || "").toLowerCase().replace(/\.$/, "");
    return host === "tiktok.com" || host.endsWith(".tiktok.com");
  }

  /** A gate that resolves true once the choice is on, and never otherwise. */
  function createGate(api, place) {
    return () => new Promise((resolve) => {
      let open = false;
      const go = () => {
        if (open) return;
        open = true;
        try { api.storage.onChanged.removeListener(changed); } catch { /* nothing to remove */ }
        if (isTikTok(place.hostname)) place.replace(api.runtime.getURL(SHORT_VIDEO_PAGE));
        resolve(true);
      };
      function changed(changes, area) {
        if (area === "local" && chosen(changes?.state?.newValue)) go();
      }
      try { api.storage.onChanged.addListener(changed); } catch { /* no live changes: the next visit reads it */ }
      Promise.resolve(api.storage.local.get("state")).then((got) => { if (chosen(got?.state)) go(); }, () => {});
    });
  }

  globalThis.UnlureShortVideoGate = { chosen, isTikTok, createGate };
  const api = globalThis.browser ?? globalThis.chrome;
  if (typeof location === "undefined" || !api?.storage?.local || !api.runtime?.getURL) return;
  globalThis.HisnShortVideoGate = createGate(api, location);
})();
