# Unrot browser extension

Unrot is its own extension, built from the same code as Hisn:

```
python3 extension/prepare_unpacked.py --edition unrot --out NEW_FOLDER
```

It has its own name, icon, popup and extension id (`inkdolhdgjpddnbhngemilhnffmfmeep`,
from the gitignored `keys/unrot-extension-signing.pem`). A Hisn build leaves this folder
out entirely. The design is `design/extension-unrot-2026-11-24/index.html`; every screen
there is built here.

## How the build is put together

| Piece | File | Notes |
|---|---|---|
| Manifest | `unrot/manifest.overlay.json` | merged over `manifest.json` |
| Edition switch | `unrot/edition.js` → `edition.js` | `EDITION === "unrot"` |
| Look | `unrot/common.css` | colours, type, cards, rows, buttons, switches, rings |
| Objects | `unrot/icons/*.webp` | Unrot's black and gold objects. No emoji, no line icons |
| Popup | `unrot/popup.html`, `popup.css`, `popup.js` | toolbar button |
| Settings | `unrot/settings.html`, `settings.css`, `settings.js` | options page, this browser only |
| Block page | `unrot/blocked.page` → `blocked.html` | swapped in at packaging; scripts in `unrot/blocked.js`, `unrot/pages.css` |
| Moment page | `moment.html`, `moment.css`, `moment.js` (root) | already Unrot-only; restyled in place |
| In-page script | `unrot/page.js`, `unrot/page.css` | pill, gray, calm, hidden note; registered by `worker/unrot-page.js` |
| Worker | `worker/unrot.js` | messages below; `worker/unrot-page.js` registers the in-page script |

Paths inside `unrot/blocked.page` are written as if it sat at the root (`unrot/pages.css`),
because that is where it lives in the build.

## Messages to the worker

Every message type starts with `unrot`. `background.js` hands them to
`unrotMessage(msg, sender, trusted)`; `trusted` is true for Unrot's own pages and false
for the in-page script, which may only use the read-only `unrotPage`.

| Type | From | Reply |
|---|---|---|
| `unrotPopup` `{tabId}` | popup | `{ ok, shield, app, needs, tab, site, focus, calm, people }` (below) |
| `unrotQuickRule` `{host, kind}` | popup | `kind` is `limit` (30 min a day), `wait` or `feeds`; asks the app, stricter only. `{ ok }` or `{ ok:false, reason }` |
| `unrotCalmSet` `{host, part, on}` | popup, settings | `part`: `feed`, `shorts`, `suggestions`, `autoplay`, `comments`, `gray`. `{ ok, calm }` |
| `unrotPlaces` / `unrotPlacesSet` `{places}` | pages, settings | up to three `{label, url, icon}`; `icon` is an object name |
| `unrotPrefs` / `unrotPrefsSet` `{prefs}` | settings, popup | `{ timePill: true }` |
| `unrotOpenApp` `{what, minutes?}` | popup, pages | `what`: `app`, `focus` (`minutes` 5–240), `breathe`, `rules`, `pass`; the bridge opens the app with `open -a`. `{ ok }` |
| `unrotWalkAway` `{rule?, host?}` | moment, block page | counts one walk-away for today. `{ ok }` |
| `unrotMoment` `{answer}` | moment page | records the pause answer (`need`, `bored`, `break`, `habit`) for the tab's rule. `{ ok }` |
| `unrotPage` `{url}` | in-page script | `{ ok, calm, gray, pill: {leftSeconds, limitSeconds} or null }` |

Hide people and the adult switches use the existing `getState` / `update` messages and
fields (`personBlur`, `personRegion`, `personEffect`, `personMedia`, `inspectVisual`).

### `unrotPopup` reply

```js
{
  ok: true,
  shield: { on: true, sites: 229000, words: true, pictures: true },   // adult layers from getState
  app: { connected: true, checkedAt: 1764060000000 },                 // the Mac app answered
  needs: [ { kind: "app" } | { kind: "private" } ],                   // things that need the person
  tab: { url, host, hidden: 3 },                                      // hidden = adult-hidden + person-hidden on the page
  site: {                                                             // null on non-web pages; from the app when connected
    todaySeconds: 1440, distracting: true,
    rule: { id, name: "Feeds", kind: "limit", limitSeconds: 3600 } | null,
    walkedAway: 4
  },
  focus: { title: "Write the report", until: 1764061500000 } | null,
  calm: { feed: true, shorts: true, suggestions: true, autoplay: false, comments: false, gray: false },
  people: { personBlur, personRegion, personEffect, personMedia }
}
```

The popup counts hidden pictures itself with `chrome.scripting.executeScript` on the
active tab (`[data-hisn-visual="adult-hidden"], [data-hisn-visual="person-hidden"]`) when
the worker has no count.

## Storage (chrome.storage.local)

| Key | Shape |
|---|---|
| `unrotCalm` | `{ [host]: { feed, shorts, suggestions, autoplay, comments, gray } }` |
| `unrotPlaces` | `[ { label, url, icon } ]`, at most 3, default `[{label:"New tab", url:"chrome://newtab", icon:"rocket"}]` |
| `unrotPrefs` | `{ timePill: true }` |

## New questions for the Mac app (native host `app.hisn.bridge`, `type: "distraction"`)

| `op` | Asks | Reply |
|---|---|---|
| `site` `{host}` | time today and the rule for one host | `{ ok, host, todaySeconds, distracting, rule: {id, name, kind, limitSeconds?} or null, walkedAway, focus: {title, until} or null }` |
| `addRule` `{host, kind}` | a stricter rule for one host | `{ ok, queued }`; the app adds it on its next drain. Never weakens or removes a rule. `no-feed` for feeds on a host with no known feed |
| `open` `{what, minutes?}` | open the app at an action | `{ ok }`; fixed actions only, never a URL from the message |
| `walkedAway` `{rule?, host?}` | a walk-away | `{ ok }` |
| `answer` `{rule, answer}` | a pause answer | `{ ok }` |

Both are in `macos/Hisn/DistractionBridge.swift`. Only hosts cross this channel.
