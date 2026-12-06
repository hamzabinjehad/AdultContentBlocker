# Unlure payments: how to take money (research, 6 Dec 2026)

Gathered by a research helper from official pages and news; each fact has its source. Items marked "not verified" were not read on the vendor's own page.

## Recommendation
- Phones: the stores' own billing (Google Play Billing, StoreKit 2), with **RevenueCat** in between for the Plus entitlement, remote paywalls and A/B experiments.
- Web (website, Mac outside the store, extension): **Paddle** (merchant of record, handles EU VAT), connected through RevenueCat Web so one purchase unlocks every device with a redemption link, no account needed.
- No web-checkout links from inside the phone apps at launch: they save about 5 points, and Paddle's ~5% + €0.50 eats that.

## Store fees (2026)
- Apple EU (new terms from 1 Oct 2026): In-App Purchase 26%, or 15% in the Small Business Program; link-out 15% / 10%; subscriptions fall to 15% after year one. Link-outs banned under 13, parental gate under 18. apple.com/uk/newsroom/2026/08/apple-announces-changes-for-apps-in-the-european-union/
- Apple US: link-outs allowed; the fee is in court (Apple proposed 5–15% on 13 Aug 2026, no ruling seen). macrumors.com/2026/08/13/app-store-fees-apple-link-outs/
- Google (from 30 Jun 2026, US/EEA/UK): subscriptions 10% service fee + 5% Play Billing fee = 15%; alternative billing / links skip the 5%. android-developers.googleblog.com/2026/06/play-expanded-billing.html

## Paywall and A/B tools
| Tool | Free up to | Then | Remote paywalls + tests |
|---|---|---|---|
| RevenueCat | $2.5k monthly tracked revenue | 1% | yes, + web checkout |
| Superwall | $10k paywall revenue | 1% (or $49/$199 plans) | yes |
| Adapty | $5k/month | 1% | yes |
| Qonversion | ~$10k (not verified) | 0.6–0.8% | yes |
| Apphud | ~$10k (not verified) | from $49/month | yes |

Privacy rules for Unlure: anonymous RevenueCat IDs only, no subscriber attributes, no email-linked IDs, no analytics integrations; placement/offering names stay neutral (`onboarding_end`, `settings_plus`, never anything about what was blocked). App Store label still declares "Purchases".

## Money, roughly (all yearly at €29.99)
- €29.99 in Germany − 19% VAT = €25.20; − 15% store fee ≈ **€21.40 to us**.
- 500 subscribers: ~€15k/yr gross; RevenueCat free (under its threshold; yearly sales are counted in the month paid, so some busy months may cost a little).
- 5,000 subscribers (the goal): ~€150k/yr gross; RevenueCat ~$1.7k/yr; store fees ~€19k/yr.

## Trials and offers
- Google: one subscription, base plans yearly + monthly, a 7-day free-trial offer ("new customer acquisition"); "developer determined" offers later for win-back.
- Apple: one subscription group "Plus", yearly with a 7-day free introductory offer, monthly; win-back offers need iOS 18 + StoreKit 2 (up to 5 per country). Intro-offer and offer-code limits: from memory, not verified.

## Setup order
1. Apple Small Business Program + accept the EU terms; confirm the Play organization account.
2. Create the products in App Store Connect and Play Console (yearly €29.99 + 7-day trial; monthly, e.g. €4.99).
3. RevenueCat project: App Store server key, Play service account, server notifications; anonymous IDs, no integrations.
4. Android: move `PlayPlusStore` onto the RevenueCat SDK (or run both at first). iOS: build the StoreKit stubs on RevenueCat.
5. Entitlement "plus", one offering, the paywall variants from `index.html`; start with ONE experiment.
6. Sandbox + license testers; privacy labels.
7. After launch: Paddle via RevenueCat Web for web/Mac/extension; win-back offers.

## Not verified
€29.99 in Apple's euro chart; how Play shows VAT in the EEA; Google's full rate card (an image); Qonversion/Apphud/Paddle pricing on their own pages; Apple intro-offer limits; any US link-out ruling after Oct 2026.
