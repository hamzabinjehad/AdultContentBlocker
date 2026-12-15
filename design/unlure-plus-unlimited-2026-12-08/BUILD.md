# Unlure Plus locks: build spec (8 Dec 2026)

Mockup: `index.html` in this folder (https://claude.ai/artifact/LgSBxkGvvCMXh4462gGdSw). Owner said "ok do it" on 8 Dec.

## Never locked
Adult blocking (every switch, lists, pictures), Help now, Breathe, the hard moment, note replay, hard-hours plan, the block page, the lock, guardian, uninstall protection, today's tree, streak fire, seeds, notes, check in, Instead, widgets, sharing, quiet hours, blocking an app outright. No key, sheet or reminder may appear inside Help now, Breathe, a hard moment or a block page.

A build with no shop (Android direct build; iPhone while `UnrotPlusStore.selling` is false) locks nothing and shows no key.

## The free part (v1)
| Thing | Free | Plus |
|---|---|---|
| Timed app rules (waits + daily limits) | 1 | unlimited |
| Focus sessions | 1 start a day | unlimited |
| Focus length | any exact length 5 to 60 min | to 240 min, ∞ Open, rounds |
| Focus closes | Feeds | All apps, My list |
| Focus to leave | Gentle, Firm, Locked (all free: "never sell safety") | same |
| Focus sound | Off | Rain, Wind, Hum |
| Saved focuses | 0 | 6 |
| Forest range | Week | Month, All |
| This is your day (Android) | no | yes |
| From books (Android) | today's line; topics Urges and After a slip | all topics, search |
| Sunday report | no | yes |

Rules and saved focuses made while Plus was on keep working after it ends; the lock only stops adding or starting more. ("Resting" rules from the mockup are NOT in v1.)

## One table
All of the above is decided in the shared gate (`PlusGate.java`, `PlusGate` in `UnrotCore.swift`), with unit tests. Screens only ask it.

## How it shows
- **Key badge:** round brass badge (key object on a dark disc, gold ring), on the chip corner or at the right edge of a row.
- **Key sheet:** bottom sheet with the object, one title ("Focus again with Plus", "Longer focus is in Plus", …), one line, gold button "Try 7 days free" (or "See Plus" when no trial is offered) that opens the paywall, and "Not now".
- **Focus pick:** a ring round the jar with a bead to drag (5-minute steps, 5 to 240); the arc past 60 is dotted. Under it the length and "Ends at HH:MM". Stones 25, 50, 90, ∞ stay as quick picks.
- **Reminder on Today:** card "Your free week / All open, 7 days", button "Open", close mark. At most once every 7 days, first shown 3 days after choosing Free, hidden for a week when closed. Never while the glass is cracked.
- **Paywall list rows:** Every app rule, Unlimited Focus, Your day by the hour, All your history, The whole library, Sunday report. (No "Every seed": seeds stay free.)

## Wording
English only ([[no-arabic-work-for-now]]). Few words.
