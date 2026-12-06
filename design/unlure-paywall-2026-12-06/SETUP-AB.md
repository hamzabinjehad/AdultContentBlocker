# Running the paywall A/B test (owner's steps)

The apps already hold every arm (design A–D, plan pairs, gifts). What is left needs your accounts, so only you can do it.

## The tool: RevenueCat (recommended)
Why this one: it sits between the app and the stores, counts revenue per test arm for us, and splits people into arms from a dashboard, so a new round needs no app update. Free until about $2,500 a month in tracked revenue, then 1%.

Others that do the same job: **Superwall** (best paywall editor, free to $10k), **Adapty** (free to $5k a month), **Qonversion**, **Apphud**. We built our own screens, so we only need the split and the counting; RevenueCat does that and is the most used.

## Steps, in order
1. **Stores**
   - Play Console: subscription `unrot_plus` with base plans `yearly`, `monthly`, `weekly`. A 7-day free-trial offer on each (weekly: first week free). On yearly and monthly add one more offer, **tagged `gift`**: 1 month free, eligibility "developer determined". One-time product `unrot_plus_lifetime`.
   - App Store Connect: group "Plus" with `app.unrot.plus.yearly`, `.monthly`, `.weekly` (7-day intro offer), `.yearly.gift` and `.monthly.gift` (1-month intro offer), non-consumable `app.unrot.plus.lifetime`. Join the Small Business Program (15%).
2. **RevenueCat account** at revenuecat.com → new project "Unlure" → add the Play app (service account JSON) and the App Store app (in-app purchase key).
3. **Entitlement** `plus`, attached to every product above.
4. **Offerings**, one per arm, each with all packages ($rc_annual, $rc_monthly, $rc_weekly, $rc_lifetime) and this **metadata** (JSON):
   - `{"design":"A","plans":"ym","gift":"none"}` and the same for B, C, D (round 1).
   - Round 2 on the winner: `"plans"` = `ym`, `wy`, `my`, `yw`.
   - The gift can ride along: `"gift"` = `none`, `store` or `nocard`.
5. **Privacy settings**: no integrations, no subscriber attributes. The app sends RevenueCat's anonymous ID only.
6. **Key into the build**: Android `-PunlureRevenueCatKey=goog_…` (or that line in `~/.gradle/gradle.properties`). Without a key the Android app uses Play directly and splits round 1 on the phone (anonymous, nothing sent).
7. **Experiment**: RevenueCat → Experiments → pick up to 4 offerings → equal split → start. Run each round two full weeks at least; about 1,900 finished setups per arm.
8. **Read it**: judge by revenue per install at day 60 (round 2 also day 180), not by how many start.

## Also needed before launch
- A **Terms** page at unlure.app/terms. The paywall links to it; only Privacy exists today.
- iPhone: Plus is not on sale yet. The iPhone app keeps one rule for all apps, so there is no "fourth rule" to sell. It needs rules per app first. RevenueCat is not in the iPhone app yet (its package has to be downloaded and added; say the word).
