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

## With or without the Mac app (2026-11-27)

Unrot works alone in a browser. `lib/own-book.js` is a rule book this browser keeps
itself (limits, a pause before a site, closed until tomorrow, Focus, time per site,
walk-aways); it answers the same `op`s as the app, in the same shapes. `worker/own.js`
(`askBoth`) asks the app and the book and merges: the app's rule wins where it has one,
the browser's own rules hold everywhere else, and a silent app is left alone for 20 s.
Rule ids of the browser's own rules start with `own:`. A host still goes to the app only
when the app listed it.

| Type | From | Reply |
|---|---|---|
| `unrotQuickRule` `{host, kind, minutes?, own?}` | popup | `kind` also `closed`; `minutes` 5–600 for a limit; `own: true` keeps it in this browser |
| `unrotOwnRuleRemove` `{rule}` | popup, Your day | removes one `own:` rule; refused during a lock |
| `unrotFocusEnd` | popup | ends a Focus this browser started |
| `unrotDay` | Your day, block page | the day this browser counted: `totalSeconds`, `sites`, `hours`, `walked`, `rules`, `focus` |

`unrotPopup` adds `app.alone` (the book answered alone), `site.local`, `focus.own`.
Prefs gained `nudge` (a word at 5 minutes left) and `reason` (one line, shown on a closed page).
Storage: `unrotOwn` (the book), `unrotAppSeenAt` (the app has answered at least once).

New pages: `unrot/day.html` (Your day), `unrot/breathe.html` (the app's own breath flower,
drawn by `flower()` in `unrot/blocked.js`), `unrot/welcome.html` (opened once on install).
The prototype with the owner's comments: https://claude.ai/artifact/Tz1kDBuVdFKKKmQAB128Ky

## Safari on iPhone and iPad (2026-11-28)

The Unrot iOS app's Safari extension (target `HisnText` in `ios/UnrotMobile.xcodeproj`) is
staged by `ios/prepare_web_extension.py --edition unrot`: Hisn's scanner unchanged
(`scanner.js`), plus Unrot's popup, the rule book (`lib/own-book.js`, `worker/own.js`,
`worker/unrot.js`, `worker/distraction.js`), the pause and closed pages, Your day, Breathe
and the in-page script (a static content script there). Its own files are
`ios/UnrotWebExtension/{manifest.json,background.js,background.html}`.

`globalThis.UNROT_NO_APP = true` keeps every question inside the browser: no native
message is ever opened. The popup is told `state.platform === "safari"` and says only what
the extension itself does there (words and pictures); adult sites are closed by the app's
content blockers, which the extension cannot see. Tests: `ios/test_web_extension.py`
stages the edition, checks every import resolves, and runs `ios/unrot_web_extension.test.js`.

Not there yet: Unrot's own settings page (the scanner's `options.html` is still the
settings), the Unrot closed page for a text block (`blocked.html` is the scanner's), places
that lead to the new tab page, and a run in Safari itself.

## The plant is alive, and the pill opens (2026-11-28)

`unrot/alive.js` wakes every jar (`.u-live`): the painted leaves sway (an SVG displacement
filter over the plant's patch of the picture, a larger patch for the tree, none for a seed),
dust rises, the jar leans to a mouse. Moods come from real state only: `focus`, `hurt`
(cracked, still), `night` (22:00 to 06:00). `joy()` is one pulse after a rule, a calm switch,
a Focus or a breath. All of it is still with "reduce motion".

The plant grows with real days: the book records `since` once, `unrotPopup.life.days` and
`unrotDay.days` carry whole days since then, and `lifeStage` picks seed (day 0), sapling
(1 to 6) or tree (7 and more).

The time pill opens on a press or Enter into a card: time left, used of the limit, "Close
this site" (`unrotLeave`: one walk-away, the tab goes to Your day) and "Breathe"
(`unrotBreathe`). Both come from the page's own script and act only on the tab that asked.

## A tree a day, like the apps (2026-11-29)

Built from `design/unlure-extension-2026-11-29` (approved). The plant that grew over a week
and the cracked jar are gone from the popup, Today and the closed page; the first-run page
(`welcome.html`) still uses the old `glass-*.webp`.

| Piece | Files |
|---|---|
| Tree rule | `unrot/tree.js`: a port of `TreeRuns` (stages at 0, 9, 11, 13, 18; the day's end up to 4 am; oak, pine, olive in turn; a willow after a dry day), the day line, the words. Pure; `test/unrot-tree.test.js` |
| Adult ring | `unrot/protect.js`: adult sites, words and pictures, private windows (Safari: words and pictures only), the verdict and the next fix |
| Drawing | `unrot/tree-view.js` (day line, ring, `showTree`), `alive.js` `plant()`, `.tree-jar` / `.u-dayline` in `common.css`; paintings in `unrot/tree/` (the apps' `glass_empty`, `glass_dome`, `tree_*`) |
| Popup | Today: tree, day line, ring beside the date, site row (opens the old site card, rules and calm), the next fix, Focus, Help now |
| Closed page | `blocked.page` + `blocked-life.js`: today's tree whole and swaying, "a closed page never costs a tree", Help now; no seal |
| Today | `day.html`: tree left; forest, time with hours and last week, where it went, rules kept, Start Focus |
| Settings | opens on Protect (`#protect`, `#browser` still works); Pictures and people (`#look`) on both platforms |

The forest is this browser's own days (`since` in the book; every kept day a clean tree,
since only the app hears of a slip) unless the Mac app answers `{op: "forest"}` with
`{ok, today, todayKind, inARow, dayEndHour, trees: [{day, kind, dry}]}` (days as
`calendarDay`). The Mac app does not answer that question yet. `unrotPopup` adds
`privateWindows` (true, false, or null where unknown) and `life.since`; `unrotDay` adds
`since` and `forest`. Pages take `?at=HH:MM` to draw the tree at another hour, for tests.

## Calm on the first view, and eight ideas from the study (2026-12-06)

Built from `design/unlure-extension-system-2026-12-05` (v5, approved). The study behind it
is `design/extension-study-2026-12-05`.

| Piece | Where |
|---|---|
| Calm on the popup's first view: presets Off, Light, Calm, Bare, a tile per part, keys 1 to 6, Undo for 5 s | `popup.js` `calmSection`, `popup-state.js` `CALM_PRESETS`, `presetOf`, `presetParts` |
| Focus minutes inside the Focus button; the jar starts a Focus | `popup.js` `focusSection`, `jarReady` |
| "Still need YouTube?" after 10 minutes in one visit (a visit ends after 30 minutes away); "5 more minutes" asks once more | `page.js` `stillTick`; `unrotPage` answers `still: 10` on a site that pulls; pref `still` |
| Pages that stay open in a closed site (`/messages`, `/search`), a few per rule | book `allowPath`, `pathAllowed`; popup site view and Today |
| A pause asks with the breath, a typed line ("I choose to open x.com now", no pasting), or a plain 30 s wait | book `pauseStyle`, rule `style`; `moment.js` `wait` |
| What you came for: today's pause answers with time and site | book `today.came`; Today "What you came for" |
| This week against the week before, day by day; days not counted are null | book `weeks()`; Today "This week" |
| Welcome: "Nothing you browse leaves this computer", and a Pin step read from `chrome.action.getUserSettings` | `welcome.html`, `welcome.js` |

| Type | From | Reply |
|---|---|---|
| `unrotCalmSetMany` `{host, parts}` | popup | sets several parts at once (a preset, Undo). `{ ok, calm }` |
| `unrotAllowPath` `{rule, path, on}` | popup, Today | an `own:` closed rule only; opening a page is refused during a lock. `{ ok, allow }` |
| `unrotPauseStyle` `{rule, style}` | popup, Today | `breath`, `type` or `wait`, for an `own:` pause. `{ ok, style }` |

The pause answer carries the site only for this browser's own rules (for the journal); the
Mac app is still told the answer key and the rule, nothing else.
