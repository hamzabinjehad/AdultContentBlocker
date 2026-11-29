# Unlure app v2: build list (both phones)

Mockup: `index.html` in this folder (published as "Unlure App v2"). Same order and
words on Android (Unrot*.kt, general flavor) and iPhone (ios/Unrot). Keep every
feature; move, don't remove. One gold button per screen; painted objects only;
the five-layer breath flower stays.

## 1. Tabs: Today · Forest · Protect · You (+ Help now ring)
- Shield and Rules become one tab, **Protect**: section "Adult content" first
  (the three protection lines, each On/Off in words with one "Fix"), then
  "Your feeds" (rules list, new rule), "Quiet hours", "The lock". Everything the
  two tabs held today stays reachable from here.
- Header: a small ring with "2/3" and one plain sentence ("Adult content:
  almost closed · one switch left" / "Adult content is closed").
- No "panes" or "rings" words anywhere a person reads.

## 2. Today
- Top line: date left, a status word right: "Protected" (green dot) or
  "Adult sites can open" (amber dot). Tapping it opens Protect.
- Jar large again (the centre). Title by stage, one subline ("Young lemon tree ·
  full at 6 pm").
- Day line as now.
- Morning (seed stage): one pill "Today's seed: Lemon · Change" opening a seed
  sheet (6 seeds, closed ones show hours left, gold "Plant lemon"). The inline
  seed row goes.
- "Your first day" card for the first 3 days until done: Turn on protection ·
  Take one breath with Unlure · Write one line about why. Each ticks itself from
  real state; the card hides when all three are done or after day 3.
- If protection has a gap: one slim amber line with "Fix" (replaces the big card).
- Quick actions: three painted buttons Breathe · Focus · Note. "More" moves to You.
- Evening: the forest strip "19 trees · 7 days in a row · great tree in 23 ›"
  (opens Forest) and the evening question card with two equal answers.
- Gold Help now; quiet "Had a hard moment".

## 3. Forest
- Title is the level: "A grove" + "19 trees · a wood at 30" + thin progress bar.
- Hill, then three counts (trees, in a row, sealed with gold), then the calendar,
  then the seed box row and share. Day page unchanged.

## 4. You
- Profile card with the reason in the person's words.
- Groups: This week (trees, time given back, notes) · Your day (My day ends at,
  Evening question, My notes) · More (Plus, Privacy and help, everything that
  was under More/settings, one level down).

## Done means
Both phones build; core tests, strings/localization checks pass; screenshots of
every changed screen on the emulator and simulator; no old words ("panes",
"rings", "safe in N days") left on these screens.

## Android fixes from the feature check (29 Nov), do with app v2
Already fixed (code only): accessibility disclosure on every path (`Disclosure.openAccessibility`),
Android 6 crash in `treeHourWords`, R8 keep for `PlayPlusStore`, Billing 8 with auto reconnect,
"Unlure" on share cards.

Still to do:
- Strings: `cg_why_apps` and `unrot_setup_switch_apps_body` must say the service reads the app
  on screen and its visible text, on the phone only, never what you type.
- Widget: `widget_given_label` without "UNROT"; widget art and text from today's tree
  (`treeStageArt` over `unrot_glass_empty`, "N trees in your forest"), plain tree after a slip.
- Plus page: show the billing period and renewal ("7 days free, then €29.99 a year. Renews until
  cancelled in Google Play."), lifetime "once"; offline message "Can't reach Google Play right
  now" instead of "no shop"; remove "more kinds of tree" from Plus copy and the unused
  `PlusGate.Feature` entries; direct builds without a shop must not dead-end at the Plus gate.
- "Yes, I did" gets a 5-second Undo; "I went looking, and it was stopped" cracks without a
  notification.
- One day boundary everywhere: acts, rings, sealed day, pauses and breaths use the person's day
  (`UnrotTrees.today`).
- Remove the old water engine and stale model text from Today, You, Forest: water slab and
  "Just water it", "In 30 clean days this is your first tree", wood_day1/wood_sub/wood_small/
  wood_next, milestone card, Earned row, medal wall, day card; rewrite the Forest help sheet
  around the tree rule; You counts from `forest.planted/sealedTrees/greatTrees`.
- Plain words: no "panes", no "gold rings" (rings become "Shield closed all day"); one seal rule
  text: "Finish one breathing pause within 10 minutes to seal it with gold."; "Rest day" becomes
  "Dry today".
- `explain_progress_not_body` shows "%%"; 12-hour times; allow 2 lines on key Today text.
- Delete about 80 unused strings (and Arabic twins) and the unused composables listed in the check.
- Crack notice channel: low importance, private on the lock screen.
- Release config: general flavor's final `applicationId` (owner decides), versionName, Play-only
  vs direct-only manifest permissions (special-use FGS, overlay, secure settings, battery,
  device admin) or their Play declarations.
