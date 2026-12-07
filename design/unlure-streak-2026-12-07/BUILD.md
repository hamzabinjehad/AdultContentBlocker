# Streak fire: build spec (v1, 7 Dec 2026)

Owner approved the mockup (index.html, artifact https://claude.ai/artifact/BgpLQg3h7GDTCVaLr6WPpt) with "Yes, build it".
Unlure (Unrot) edition only, on Android and iPhone. The Islamic Hisn edition is untouched. English only. Nothing is committed.

## Logic (pure, unit tested)

A `StreakFire` read, computed from the same inputs as the forest (start day, today, broken days, Plus), next to
`TreeRuns` (Android `android/core/.../TreeRuns.java`) and `UnrotCore.Forest` (iPhone `ios/Unrot/UnrotCore.swift`).
It never changes trees: a slip still dries that day's tree.

- Walk the days from the start day up to yesterday:
  - clean day: run += 1, total += 1; every 7th clean day of the run earns a rest day, bank capped at 2 (3 with Plus).
  - dry day with bank > 0: use one, the day is a rest day, the run keeps its count (it does not grow).
  - dry day with an empty bank: the day is "out", the run goes to 0.
- Today: counts at midnight. If today is already dry, the fire shows what will happen: rest day (bank > 0) or out.
- Output: run, longest, total clean days, rest days held, days until the next rest day, sets of rest and out days,
  comeback (run > 0 after an out day, while run < longest), tier, next tier and days to it, rings = run / 365.
- Tiers: 0 grey "Not lit", 1 Spark (orange), 7 Flame (orange), 30 Gold, 100 Blue, 200 Violet, 365 Crown, then a ring each year.
- Celebration days: 1, 3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365, then every 100 and every 365.

## Fire

Drawn in code, no new library: Compose Canvas paths (Android), SwiftUI Shapes (iPhone), copying the mockup's three SVG paths
(viewBox 100 x 120: outer, middle, core, plus the white shine stroke and the detached lick), vertical gradients and palettes
from the mockup's `T` table, crown path for 365+, soft glow and ground shadow at large sizes. Flicker = the mockup's
`fo / fm / fc` keyframes as an infinite transition; still when the system asks for reduced motion.

## Screens (v1)

1. Today: the leaf streak chip becomes a fire pill (small fire + run number), always shown, tap opens the streak page.
2. Streak page: big fire, number, tier name, "next: Gold fire in 7 days"; Month / Year tabs (month = calendar with the run
   as one orange band, blue rest days, grey out days, today ringed; year = 12 rows of day dots); goal bar to the next
   celebration; two boxes: rest days (+1 in N days) and longest; the fires list (locked ones dimmed with "N days to go").
3. Day moment, once per day on first open when the run grew: fire bounces, number rolls old to new, Mon–Sun row with
   today popping, a haptic, Continue. On a celebration day: tier colour, spinning rays, confetti, Share (text: number
   only, never what is blocked).
4. Rest day moment (a rest day was used): blue fire, "Rest day", streak safe, "Breathe, then continue" opens Breathe.
5. Went out moment: grey fire, longest + total clean days kept, "Light a new fire".
6. Comeback: the day moment says "day comeback!" with a bar to beat the longest.

The existing 30-day great-tree moment stays; on the same open the fire moment shows first.

Later, not in v1: quick-look card, story card, friend fire, Live Activity / ongoing notification, widgets, evening nudge.
