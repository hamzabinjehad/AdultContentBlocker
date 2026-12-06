# Critical pass on the setup, version 94 (2 Dec 2026)

Question asked: is the onboarding the best it can be? Answer: no. Version 93 had six real faults.

## What was wrong
1. **Protection came last.** The welcome page promises "Adult content closed first", but the switches were screen 34 of 50. The person came to block porn and nothing was blocked until the end.
2. **Too long, and it said otherwise.** 50 screens before Today, labelled "4 min".
3. **The same thing told several times.** "Your answers become rules" three times (answers, build, plan). The list of fixes twice (solve, helps). The tree day four times (grown, lives, day, expect). Six demonstrations (four films, try, test). Three plantings (plant, pledge, first tree).
4. **A number we refuse in rivals.** The age page showed "5.6 years of your life, at this pace", which is the lifetime guilt on our own refused list. Age had no other use.
5. **Invented figures.** Apps, "how firm" and the plan showed exact usage ("1 h 12 m a day, opened 38 times", "7 hours a week back") even when the person only guessed. Two switches were shown as already on before the person touched anything.
6. **Reassurance said three times** on the trust page, under each switch and in the sheet.

## What was done
- Order: plant, seed, welcome, **what Unlure can see, the switches**, then the story. One line in `proto.js` (`ORDER`) puts it back.
- Out of the flow (code kept, except `build`): age, helps, day, the night film, build, test. 50 setup screens became 44.
- "What would you do instead" moved into the questions of part 1, numbered, with Skip.
- Notifications moved before the plan, so "Make it live" is followed only by the pledge and the first tree.
- Usage figures, "Most used", "hours a week back" and "minutes a day back" appear only after "Use my real numbers".
- All switches start off; the first-day list and the plan row say how many are really on.
- The pledge no longer says "Your seed is planted" (that happens once, on the first tree).
- "About 4 minutes" became "About 6 minutes" (still to be timed with real people).
- The trust page lost half its words.

## Still weak, left for the owner
- Apps, "Who gets what" and "How firm" are three heavy screens in a row (up to 120 words). They are the product's rules, so they stay, but they are where people will tire.
- "Quiet hours" is asked twice in effect (your night, then quiet hours). The second could become a row on the plan only.
- 44 screens is still long next to rivals' 7 to 12. A person can now stop after screen 5 and be protected, but that exit is not drawn as its own path yet.
- The price on the Plus page is a placeholder.
