# Unlure Plus paywall: build spec (6 Dec 2026)

The owner asked to build the paywalls from `index.html` into the apps, with A/B testing. Android and iPhone follow this one spec so a test means the same on both. Unlure (general edition) only; the Islamic edition gets nothing. English only.

## What is tested, and how a person is placed

A person gets three choices, fixed for good the first time the app needs them:

| Key | Values | What it changes |
|---|---|---|
| `design` | `A` table · `B` list · `C` journey (2 pages) · `D` try it first · `E` hybrid (added 10 Dec: A's own number + D's trial timeline + B's short list) | the paywall's look |
| `plans` | `ym` yearly + monthly (yearly picked) · `wy` week first · `my` month first · `yw` yearly + weekly | which two plans, which is picked; also the exit sheet |
| `gift` | `none` · `store` (H: a month free through the store, then paid) · `nocard` (I: a month of Plus, no card, ends by itself) | what happens hours after "Continue with Free" |

**Where they come from, in order:**
1. **RevenueCat offering metadata** when RevenueCat is set up (an API key in the build). The current offering's metadata holds `{"design":"B","plans":"ym","gift":"store"}`. RevenueCat Experiments gives different people different offerings, so the test runs from the RevenueCat dashboard with no app update. Missing keys fall back to step 2 for that key only.
2. **A local split** when RevenueCat is not set up or not reachable: an anonymous random number made once per install (never sent anywhere) picks evenly among round 1: `design` A/B/C/D, `plans` = `ym`, `gift` none/store/nocard.

RevenueCat keeps each person in one arm while an experiment runs; the local split's random number is stored once, so without RevenueCat a person also never sees two designs. Nothing about blocking is ever attached to it. RevenueCat gets anonymous IDs only: no attributes, no email, no integrations.

## Plans and products

| Plan | Play (product `unrot_plus`) | App Store (group "Plus") | Trial |
|---|---|---|---|
| Yearly | base plan `yearly` | `app.unrot.plus.yearly` | 7 days (offer) |
| Monthly | base plan `monthly` | `app.unrot.plus.monthly` | 7 days (offer) |
| Weekly | base plan `weekly` | `app.unrot.plus.weekly` | first week free (offer) |
| Once | in-app `unrot_plus_lifetime` | `app.unrot.plus.lifetime` | none |
| Gift month (H) | an offer tagged `gift` on `yearly` and `monthly`: 1 month free, "developer determined" eligibility | separate products `app.unrot.plus.yearly.gift` / `app.unrot.plus.monthly.gift` in the same group with a 1-month free introductory offer | 1 month |

Proposed prices: €29.99 a year, €4.99 a month, €1.25 a week (owner chose: a month ÷ 4), €59.99 once. Prices on screen always come from the store; the app never hardcodes them.

A plan the store does not return is left out; with one plan the paywall shows one card. With none, the page says the store is not reachable and still offers "Continue with Free".

## The screens (copy is the mockup's; English only)

Shown in three places: end of setup, the Plus row in You, and adding a fourth wait or limit. Never on an urge, block, Breathe or Help screen.

- **Plus features shown in the app: only what is built.** Today that is "Every app rule" (Free keeps 3). Then a small line: `COMING · AI coach · Community · All devices`, with no date. The mockup's gold-dot items (Schedules, Rare seeds, Your week, Sounds) are NOT shown in the apps until they are built.
- **A · Table:** title "Free keeps you safe. Plus wins back **N days** a year." (N = the person's daily feed minutes × 365 ÷ 1440, rounded; if unknown: "Free keeps you safe. Plus adds every rule."). Rows: Adult content blocked ✓ ✓ · Breathe, the lock, guardian ✓ ✓ · App waits and limits 3 / All · Coach, community, all devices – / Coming. Plans, button "Try 7 days free" (or the store's trial length), terms, "Continue with Free", Restore · Terms · Privacy.
- **B · Simple list:** close ✕ (opens the exit sheet), brass key, "Every rule you need.", features + COMING line, "Adult blocking stays free, for good.", plans, "✓ No commitment. Cancel anytime.", button "Continue ›", terms, "Continue with Free", All plans · Restore · Terms · Privacy.
- **C · Your 30 days:** page 1: eyebrow "30 days with Plus", "Win back **N days** this year.", four stops with tree art and real dates: Today "Your first seed is planted." (gold line "Every app gets its own rule") · Day 7 "Evenings feel longer." · Day 14 "Feeds stop pulling first thing." · Day 30 "A great tree, planted for good.", button "Continue ›". Page 2 is B's page with the title "Keep every feed on your terms." and the button "Start my 30 days ›".
- **D · Try it first:** the existing round-4 offer (bell, the trial day by day: Today / Day 5 "We remind you, once." / Day 7 "€X for the year, unless you cancel."), "No payment due now", button "Try 7 days free ›".
- **Plan pairs** (`plans`) change only the plan cards on the B/C/D page or the table page: `wy` weekly picked first, yearly below with "€X a week · save N%"; `my` monthly picked, yearly with "Save N% · €X a month"; `yw` yearly picked, weekly below. The percentage is computed from the store prices.
- **Exit sheet** (✕ or back): `ym` → "Not ready for a year?" + monthly; `my` → "Not ready for a month?" + weekly; `wy`/`yw` → "Free stays yours." + "Keep Free" / "Back to Plus".
- **Terms line** under the button, always: "7 days free, then €29.99 a year. Renews until cancelled in your Google Play account." (iPhone: "in your Apple account"). Weekly: "First week free, then €1.25 a week. …". Gift: "30 days free, then …".
- **Continue with Free** leads to the existing "Free is yours for good" screen.
- **Plus is on** after buying: brass key, "Plus is on.", "We remind you on <date>. Nothing is charged before <date>." when there is a trial, button "Add a rule ›" / "Go to Today".

## The gift (after "Continue with Free")

- Armed once when someone picks Free, only if `gift` ≠ `none`, they never had Plus or a trial, and a gift was never offered before.
- Due 3 hours later. If that falls 22:00–06:00, it moves to 09:00. If the phone was off, it is shown at the next open.
- When due: one notification if notifications are allowed ("A gift for you" / "Your first month of Plus is free." or for `nocard` "A month of Plus. No card, nothing to cancel."). Always a card at the top of Today until opened or dismissed. The notification says nothing about blocking.
- Tapping opens the gift screen:
  - **store (H):** gift box, "Your first month is on us.", timeline Today / Day 28 "We remind you, once." / Day 30 "Your plan starts, unless you cancel.", yearly (picked) and monthly gift plans, "Open my free month ›", terms, "Not now" (the gift stays in You), Restore · Terms · Privacy. If the store has no gift offer, the screen falls back to the normal trial plans.
  - **nocard (I):** gift box, "A month of Plus, no card.", "Nothing to pay. It ends by itself.", features, "Open my month ›" turns Plus on on this device for 30 days (stored locally; no store), "On <date> Plus ends. Nothing is ever charged.", "Not now".
- Day 30 of a no-card month: a card in Today "Your Plus month ends today." with the normal plans and "Keep Plus". Every rule already made keeps working after Plus ends (the gate only stops adding a fourth); say so: "Every rule you made keeps working. New ones past three need Plus."

## Reminders we promise

- A trial bought in the app: one notification 2 days before it ends (day 5 of 7, day 28 of 30): "Your Plus trial ends on <date>. Nothing to do if you keep it; cancel in your store account if not." Cancelled if Plus is no longer active.

## Never

No countdown, no "limited time", no trial on/off switch, no fake reviews, nothing blurred or taken away, no paywall on an urge/block/Breathe/Help screen, nothing about blocked content in RevenueCat, notifications or logs.
