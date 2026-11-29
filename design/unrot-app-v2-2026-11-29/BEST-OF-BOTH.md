# Best of both: bring back what the old app did better (29 Nov)

The owner said the old Shield ("protect page") was better. A side-by-side of the last commit
(old) and the working tree (new) on both phones confirmed it, plus a few other places.
Sheets: scratchpad/compare/sheet-*.png (iPhone) and android-sheet-*.png. Old code exported to
scratchpad/old-head (Android) and scratchpad/old-head-ios (iPhone). Keep everything new that is
better: four tabs, the tree a day, the fully protected moment, the first-day checklist, the
morning ceremony, Undo, plain On/Off words.

## Protect
1. **Big hero back:** the old large ring (~160–170) around the glowing shield picture, then
   "N of 3 switches closed" (say "switches", not "panes"), the big centred serif verdict
   ("Adult sites can open" / "Adult content is closed") and one sentence naming the next step.
   Drive the new arc-by-arc "fully protected" animation and gold light with this big ring.
   Old: Android `UnrotShieldScreen.kt` PaneRing/ShieldMark/item("big"); iPhone
   `UnrotShieldPage.hero`.
2. **The next step, opened:** the first switch that is off shows as an expanded block: soft gold
   tint and edge, "Next" in amber, its reason sentence (old off/why strings, e.g. "Safari isn't
   blocked: Safari's blockers are off."), and one full-width gold "Fix it now". The other rows
   keep the new On/Off pills and get back their one-line description of what they are.
   Old: Android item("panes") isNext branch; iPhone `nextPane()`, `paneRow`, `u.pane.*.sub`.
3. **Counting is clear:** only the three counted switches sit under "Adult content". The lock /
   hard to delete goes under a small "Not counted: time rules and the lock" group (or its own
   section), so the ring's /3 matches what is listed.
4. **Order and titles:** the three number tiles right under the adult switches; section titles in
   the display serif again ("Your own lists", "More ways to keep it out", "Your feeds", "Quiet
   hours", "The lock"); a pair of anchor chips under the hero, "Adult content · Your feeds", that
   scroll to each part.
5. **Your feeds as the old Rules:** at the top of the section the day bar ("Your day"), a local
   amber note when app detection is off, the gold "Start with one · I give my feeds a daily limit
   · Write this rule" card while there is no rule, two quick tiles (Focus now, + New rule), then
   the dashed idea cards (Quiet hours + Add, Move an app to the web · See how, Daily limit) under
   "Ideas". A "+" in the page header once a rule exists. Rules stay first-person sentences.

## Today
6. **Today's three** back as one compact row under the tools: three small rings (Check in, One
   pause before a feed, Under your before) and "N of 3". Old: Android item("three") +
   UnrotTodaysThree; iPhone `todaysThree`.
7. **Streak on Today:** a small "8 days in a row" chip on the ledge next to the plaque, and the
   "2 h 15 given back yesterday" line when there is data (old returnLine).
8. **Status with a ring:** keep the status word, add the tiny ring (n/3) before it, both open
   Protect.
9. **More on the shelf:** a fourth tool "More" opens the old grid of eight painted tools
   (Breathe, Focus, Notes, Instead, Check in, Hard moment, Rules, Lock). You keeps its link too.

## Forest
10. Week card and the gauge unfolded under the counts; only the deeper charts stay folded.
    "?" (how this works) and share back in the title bar.
11. **Earned** back as tree milestones under the counts: first tree, 7, 14, 30 in a row, first
    gold seal, first great tree (only real ones, nothing projected).

## You and moments
12. A visible "Keep Unlure running · N to check" row (Android) linking the permissions/setup
    checks; iPhone: make sure "Show the tour again" stays reachable.
13. The full tree at 6 pm and a great tree get the old full-screen celebration once (rays, gold
    leaves, "Full tree reached", "See my tree"); other stages keep the calm in-place change.

## Bugs seen in the comparison
14. Old tab names left in the More sheet ("Shield", "Rules", "Your woods", "Progress") and in
    Forest ("Turn it on in Shield"): use Protect / Forest.
15. Android New rule sheet titles render near-black on dark: make them readable.
