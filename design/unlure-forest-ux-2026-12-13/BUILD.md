# Premium Forest — build spec (13 Dec 2026)

Owner approved the canvas ("ok … start building in android and ios"):
https://claude.ai/artifact/HCLta6LcEUGonoN3KaaGbw, row "Premium Forest" (Premium, Growth, Prizes, Milestone boards).
Baseline copies of the touched files (with other sessions' uncommitted hunks) are in `build/baseline/`.

## Milestones (both apps at each step)
1. **M1 growth stages** — every kind has seed, sprout, sapling, young art; grown = the app's own tree.
   Android `treeStageArt()` (UnrotTrees.kt) + hill today tree (UnrotWood.kt); iPhone `TreeRuns.treeArt` (UnrotCore.swift),
   jar sizes (UnrotHomeView.swift `sizes`), hill today tree (UnrotMoments.swift).
2. **M2 prizes** — nine brass prizes: first tree, 7, 14, 30, 60, 90 in a row, gold seal, great tree, 365 in a row.
   60/90/365 are new milestones (best clean run). No new strings ("%d in a row" exists in en/de/ar).
3. **M3 tab layout** — see the card map below.
4. **M4 Seed box** — kinds row (locked kinds dim with a key, willow only after a hard day), big plant on its stage,
   stage strip, "Watch it grow", "Your seed"/"Choose seed" (UnrotSeeds.setMine / setToday while still a seed).
5. **M5 Prizes page + reveal** — 3×3 grid with hero; hold-to-reveal once when a prize is newly earned (seen state per prize).

## Art (names are the same idea on both platforms)
- Android `res/drawable-nodpi/unrot_tree_<kind>_{seed,sprout,sapling,young}.webp`, `unrot_prize_{first,row7,row14,row30,row60,row90,seal,great,year}.webp`
- iPhone `UnrotArt.xcassets/tree_<kind>_<stage>`, `prize_<name>`
- Kinds: oak, pine, olive, cherry, maple, lemon, willow. Sources: `a/g_*`, `a/prize_*`, sheets `src/`, script `tools/compose_growth.py`.

## Card map: every block on today's Forest tab → its new home
| Today (UnrotProgress.kt order) | New home |
|---|---|
| ForestLevelTitle (level, share, ?) | Hero: title over the sky, share + ? as glass circles, level bar + "N to a wood" |
| UnrotForestCard hill | Hero: full-bleed hill; range drives which trees stand on it |
| Picked tree line | Bubble over the tapped tree |
| 3 counts (planted, in a row, sealed) | Big clean-days number for the range, chips "N in a row · N gold"; trees planted stays in the level line |
| Rings line (days fully closed) | Third chip beside in a row / gold (only when > 0) |
| ForestCalendar (month) + legend | Calendar card driven by the range: week row / month rows up to today / one bar per month; legend dropped (tap a day) |
| UnrotTreeSheet (day sheet) | Unchanged, opened from hill and calendar |
| UnrotTreeEarned (6 tiles) | Next-prize card (ring + days to go) + 9-prize shelf → Prizes page |
| ProgressRangeSwitch (LONG_HISTORY lock) | Glass pill on the hill, same lock on Month/All |
| UnrotWeekCard / UnrotRangeCard | Look deeper → Week |
| UnrotAnalyticsTop (gauge, tiles, meters, week moods) | Meters → helpers row (Sleep, Focus, Calm); check-ins → This week card; gauge + tiles → Look deeper → Helps |
| UnrotSeedBoxRow | "Seed box" button (half width) |
| UnrotYourDayRow (YOUR_DAY lock) | Look deeper → Your day (same key) |
| UnrotWentToCard | Look deeper → Apps |
| UnrotProgressHero / UnrotWinsSection / UnrotHeavyCard / UnrotSpreadCard | Look deeper → Back |
| UnrotKeptOutCard | This week card (kept out, with the lock: only on this phone) |
| Q1 WeekQuestion / UsageInvite | Look deeper → Week |
| Q2 AppsQuestion | Look deeper → Apps |
| Q3 HelpingQuestion | Look deeper → Helps |
| Q4 HardHoursCard / FeedHoursCard | Look deeper → Hours |
| Q5 GoalsQuestion | Look deeper → Back |
| Private line | Lock icon on "kept out"; full line at the foot of Look deeper |

## Rules kept
- Seeds (TreeRuns.java): oak, pine, olive open at once; cherry 3 h given back, maple 6 h, lemon 12 h; willow the day after a dry day.
- Stages by hour: 0 (seed), 9, 11, 13, 18 (grown); the person's day end applies.
- Locks: LONG_HISTORY on Month/All, YOUR_DAY on Your day. Kept out never on a share card.
- Less text: one title per card, short lines, no subtitles that repeat the title.

## Shared wording (new lines; en / de / ar). Reuse existing keys wherever listed.
Reused: pr_week/pr_month/pr_all · anp_week_title "This week" · an_kept "Kept out" · bp_week_given "given back" ·
wins_kept_private · anp_sleep/anp_focus/an_calm · sb_title "Your seed box" · tr_sb_next_tag "Your seed" ·
tr_sb_opens_at "Opens at %s given back" · tr_next_full "Full tree at %s" · tr_tree_now "now" · tr_cal_clean ·
tr_cal_sealed · tr_plaque_* · bo_earned_* · "%d in a row" (bo_earned_row / u.pr.row) · fr2_in_a_row · fr2_closed_days.

| key (Android fr4_…) | en | de | ar |
|---|---|---|---|
| clean_days (plural) | clean day / clean days | sauberer Tag / saubere Tage | يوم نظيف / أيام نظيفة |
| today_kind | Today’s %1$s | Heute: %1$s | %1$s اليوم |
| days (plural, big) | %1$d day / %1$d days | %1$d Tag / %1$d Tage | %1$d يوم / %1$d أيام |
| to_prize | to %1$s | bis %1$s | حتى %1$s |
| look_deeper | Look deeper | Genauer hinsehen | نظرة أعمق |
| prizes | Prizes | Auszeichnungen | الجوائز |
| count_of | %1$d of %2$d | %1$d von %2$d | %1$d من %2$d |
| earned_on | Earned %1$s | Erhalten am %1$s | حصلت عليها في %1$s |
| to_go (plural) | %1$d day to go / %1$d days to go | noch %1$d Tag / noch %1$d Tage | بقي %1$d يوم / بقي %1$d أيام |
| check_ins | check-ins | Check-ins | تسجيلات |
| watch_grow | Watch it grow | Wachsen sehen | شاهدها تنمو |
| choose_seed | Choose seed | Als Samen wählen | اختر هذه البذرة |
| willow_rule | Grows the day after a hard day | Wächst am Tag nach einem schweren Tag | تنمو في اليوم التالي ليوم صعب |
| from_hour | from %1$s | ab %1$s | من %1$s |
| hold | Hold | Halten | اضغط مطولاً |
| keep_growing | Keep growing | Weiter wachsen | واصل النمو |

## Counting rules (both apps; Android core `ForestRange.java` + `ForestRangeTest.java`, `ForestPrizes.java`)
- **Today is drawn, never counted.** Big number = clean (not dry) *finished* days in the range; the calendar's
  "N of M" counts finished days only; days in a row and prize "to go" stop at yesterday. A perfect week reads **6**
  with today's tree growing beside them (the mockup's 7 included today only because its sample had no unfinished day).
- **Week** = the 7 dates ending today (today−6 … today): 6 finished days + today on the hill and in the week row;
  each cell's weekday letter comes from its own date. Never Monday-based (Week is the only range open without Unlimited).
- **Month** = a calendar month up to today (arrows page back to earlier months; today's tree only in today's month).
  **All** = every finished day; one bar per month, and tapping a bar opens that month.
- One function gives a range's days (`ForestRange.days`); hill, number and calendar all read it.
- **Hill cap**: the newest 30 finished trees of the range (`ForestRange.HILL_MAX`), today's in front.
- **This week card**: one window for all three numbers, the 7 dates ending today — kept out (StepIns ADULT+SITES),
  given back (`wins.daily.takeLast(7)` against `base.feedMs`, as the week page), check-ins (days with a mood, of 7).
  No wins (no usage access): the given-back number is left out, never "0m".
- Prizes everywhere (shelf, next-prize card, Prizes page) come from `ForestPrizes.of(forest)`.

## States the canvas doesn't draw
- **Day one** (no finished day): keep the ghost spot on the hill and the "Stay clean today" card; no giant 0.
- **Today dry**: the growth card shows the dry tree, no "now" stage.
- **All streak prizes earned** (`next()` is null): the card shows "9 of 9" with the year prize lit.
- **Saved range while locked**: clamp to Week (`ForestRange.clamp`).
- Great trees keep their star, 1.3× size and halo; gold-sealed days keep the gold ring (hill and cells).
- Look deeper → Week keeps the 7 days / 30 days / All switch for the feed cards, with the same LONG_HISTORY key.

## Build status (13 Dec 2026, evening) — nothing committed
**Android** (emulator `unlure_test`, debug build): M1–M5 built and seen.
- Forest tab `UnrotForestPremium.kt` (old tab kept compiled as `UnrotProgressClassic` in UnrotProgress.kt; old hill/calendar
  `UnrotForestCard`/`ForestCalendar` untouched). Look deeper page `UnrotLookDeeperPage` (UnrotProgress.kt, tabs Week · Apps ·
  Helps · Hours · Got back · Your day). Prizes page + reveal `UnrotForestPrizes.kt` (seen state in prefs `unrot-prizes`).
  Seed box `UnrotForestSeeds.kt` (old body `TreeSeedBoxBody` kept). Routes `deeper`, `prizes` in DetailScreens.kt.
- Core: `ForestRange.java`, `ForestPrizes.java` (+ `toReveal`), tests in test-core.sh — all pass; strings check passes.
- Hill placement: one shared rule, `core/ForestHill.java` + `ForestHillTest` (Swift twin `ForestHill.spots` + test): each bank
  has fixed columns, the front row centred, the row behind half a column toward the outer edge; for every count 1–31 no two
  trees of a row are closer than 24 units and none stands within 12 units in front of one behind (the first nudge failed at 13).
- Dry today: the run is already broken, so the in-a-row chip reads 0 and prizes count from 0 (both apps, tested), as Today's fire
  and great-tree card do (Today's small stats strip still says "7 days in a row" on a dry day: not changed here).
- UI tests: ShellNavigationTest now expects the "Seed box" door and the Prizes card (was "Your seed box", "trees planted").
- Unlure's shell is always dark (NativeShell.kt `dark = … else true`), so the tab needs no light-theme colours.
- Helpers use the app's own moon / target / wave (as the Look deeper tiles and iPhone), not the board's hourglass / star.
- Screens: `build/shots/*-android.png`. Test data: prefs written by run-as (plantedAt 29 Oct, dry 5 Dec, gold 1 + 10 Dec).
**iPhone** (helper session; simulator "Unlure Best"): M3–M5 built, 97 core tests pass, wording check passes. Screens `build/ios/`,
  copies from before in `build/ios-before/`. Since 14 Dec it matches Android: Look deeper tabs and "Choose seed" (see Decided);
  the reveal shows no date line.
**After review (13 Dec, late)**: shared hill rule + dry-day count on both phones; Android re-shot on the emulator (Week, Month,
  All hills `shots/fix-hill-*`, the Month/All lock and its key sheet `shots/lock-*`, day one `shots/day-one-*`), iPhone Week and
  Month re-shot (`ios/fix-hill-*`); iPhone build + all 97 unit tests run here; Android core tests + strings check pass.
**Not done / not seen**: Arabic and German screens, Reduce Motion, small phones, "9 of 9" on screen (unit-tested only),
  the Android UI tests (updated, compiled, not run), the owner's review on a real phone.

## Decided (owner, 13 Dec: "Yes, fix both")
- One reveal a day: of the prizes not yet shown, the latest earned is revealed (a tie goes to the later one on the shelf, so the
  30th day shows the great tree, not the 30), and closing it marks every earned prize as shown. Both apps (Android
  `ForestPrizes.toReveal` + `PrizeReveals.shownAll`; iPhone `ForestPrizes.reveal`), tested; seen on the emulator
  (`shots/one-reveal-*`).
- No big 0: while a range has no finished day yet (Month on the 1st; launch day is 1 Jan) the number and its label are left out
  and only the chips show. Both apps, tested (ForestRangeTest / testForestRangesCountOnlyFinishedDays); seen on the emulator with
  its clock set to 1 Jan 2027 (`shots/first-of-month-*`); on iPhone by unit test only (the simulator follows the Mac's clock).

- Same on both phones (owner, 14 Dec: "Yes, match them"): Look deeper has tabs on iPhone too — Week (range switch, week card,
  feed chart), Helps (gauge, habits, how the week felt), Hours (when the pull comes), Got back (kept out); no Apps or Your day tab
  on iPhone, which has no such data. The seed button reads "Choose seed" on iPhone too (it already made the kind your seed and
  planted today's tree while still a seed, as Android). Seen on the simulator (`ios/deeper-tab-*`, `ios/seedbox-*`).

## Open points (owner's call)
- The reveal has no "Your longest yet" line on either phone.

## To undo (owner reverted the 11 Dec Forest build; this is the way back)
**Android**
1. Two switches restore the old screens at once: in `UnrotProgress.kt` make `UnrotProgress` call `UnrotProgressClassic(state,
   padding, onOpen)` again; in `UnrotNewPages.kt` make `UnrotSeedBoxPage` call `TreeSeedBoxBody(state, onBack)` again.
2. Full removal: `patch -R -p1 < design/unlure-forest-ux-2026-12-13/build/undo-android.diff` (UnrotProgress.kt, UnrotWood.kt,
   UnrotTrees.kt back to before M1), then delete the new files: `UnrotForestPremium.kt`, `UnrotForestPrizes.kt`,
   `UnrotForestSeeds.kt`, `strings_unlure_forest.xml` (values, values-ar, generalDe values-de), core `ForestPrizes.java`,
   `ForestRange.java`, `ForestHill.java` and their three tests, and the 37 drawables `unrot_tree_<kind>_<stage>.webp`,
   `unrot_prize_*.webp`. Small hunks to take out by hand: DetailScreens.kt (routes `deeper`, `prizes`), UnrotNewPages.kt (one
   line), UnrotPremium.kt (morning seed art, two lines), test-core.sh (ForestPrizes ForestRange ForestHill), ShellNavigationTest.kt
   (three expectations: "Seed box", Prizes card).
**iPhone** (no old tab is kept): `patch -R -p1 < design/unlure-forest-ux-2026-12-13/build/undo-ios.diff` (UnrotProgressView,
   UnrotMoments, UnrotCore, UnrotRootView back to before M1; UnrotCoreTests and the three Localizable.strings back to before
   M3), then by hand: UnrotHomeView.swift jar `sizes` (M1 set all to 0.40), UnrotCoreTests `treeArt` expectations (M1), and delete
   the 37 imagesets `tree_<kind>_<stage>`, `prize_*` in UnrotArt.xcassets.
Both patches were dry-run in reverse on 13 Dec and apply cleanly. They restore those files to the copies taken before the
Forest work, so check first that no other session changed them since.
