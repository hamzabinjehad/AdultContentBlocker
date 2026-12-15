# Unlure: store listing and release record

**Updated 13 December 2026.** Unlure is the general edition of Hisn ("Unrot" in the code).
The 1 January 2027 launch is Android only, starting in Europe on Google Play.
Mac is coming soon. The iPhone notes below are for development and have no published launch date.
Policy and permission details shared with Hisn are in
[ANDROID_STORE.md](ANDROID_STORE.md) and [IOS_STORE.md](IOS_STORE.md); this page
covers what is different for Unlure. Privacy policy draft:
[UNLURE_PRIVACY.md](UNLURE_PRIVACY.md).

## Identity

| | Android | iPhone |
| --- | --- | --- |
| Name on the phone | Unlure | Unlure |
| Package / bundle | `app.hisn.android.general` (flavor `general`) | `app.unrot.mobile` (+ `.blocker1`… extensions, app group `group.app.unrot.mobile`) |
| Version | from `android/app/build.gradle` | `MARKETING_VERSION` in `ios/UnrotMobile.xcodeproj` |
| Signing | release key in `keys/android/` (cert SHA-256 `2fbed657…70c5`) | owner's Apple Developer team |
| Payments | Google Play Billing (`billing:7.1.1`, general flavor only) | StoreKit |

## Listing copy (English)

- **Title (30):** Unlure: Block Porn & Scrolling
- **iPhone subtitle (30):** A tree for every clean day
- **Short description, Play (80):** Block porn. Win back your time. A tree grows for every clean day.
- **Full description:**

> Unlure closes adult content on your phone and puts a pause between you and the endless feed. Every clean day, a tree grows under your glass.
>
> **First, adult content.** Adult sites are closed in every browser. Adult searches are stopped inside your apps. If something slips through, a calm page takes its place, with your own reason and one breath.
>
> **Then, your time.** One breath before the feeds you pick. Daily limits you set. Quiet hours at night. Focus that closes the feeds while you work.
>
> **A tree for every clean day.** Each morning a new seed goes under the glass and grows through the day. Stay clean and it is planted in your forest that night, for good. A hard day dries only that day's tree; the next seed is a willow, the tree of coming back. Your forest only grows.
>
> **For the hard minute.** Help now is one tap away: breathe with the flower, read your reason, read a note from a good day, or message someone.
>
> **Private by design.** No account. No ads, no trackers. Everything is checked on your phone, and your struggle never appears on anything you share.
>
> Unlure Unlimited (3 days free, then €29.99 a year) keeps every layer running: blocking, your forest, Focus and Help now. Cancel any time in your store account.

## Store questionnaires

- **Data safety (Play) / App Privacy (Apple):** no data collected; no data
  shared; on-device processing only (see the privacy draft). Purchases are
  handled by the store.
- **Content rating:** the app's subject is adult content, but it shows none.
  Answer the questionnaire as a self-control / health tool with no sexual
  content shown. *(owner to confirm the age rating aimed for)*
- **Play declarations:** Accessibility (self-control use, in-app disclosure
  before enabling), VPN (DNS-only, local), Usage access, Foreground service
  special use. Same wording as Hisn's record, with the Unlure name.
- **Apple:** Family Controls (Screen Time) needs Apple's **distribution
  entitlement request** before an App Store build can use it; the DNS proxy and
  content blockers need the Network Extension capability on the App ID.

## Review notes (both stores)

1. Install, no account. Setup takes about 4 minutes; "Quick start" (Android)
   goes straight to the protection switches.
2. Unlimited: the offer at the end of setup is the hard paywall (owner, 10 Dec).
   Start the 3-day free trial of the yearly plan to continue; cancel it
   immediately in the review device — protection keeps running for the trial.
   "Restore purchases" brings back a bought plan. With no store connection at
   all, "open for a day" appears instead of any purchase.
3. Protection: turn on the switches on "First, close the door to adult content".
   No adult content is needed to review: open an ordinary page, nothing is closed.
4. Feeds: pick YouTube with a breath first, open it, the breath screen appears.
5. The tree: Today shows today's seed growing with the clock. "Had a hard
   moment" → "Yes, I did" dries today's tree (use a test install).
6. A lapse stands the protection down by itself (the DNS filter and Safari's
   rules read the same store values); buying again turns it straight back on.

## Screenshots to make

From the screens pages (`design/unrot-onboarding-2026-11-29`, the published
"Unlure Screens" page): Today with a growing tree, the forest calendar, the
closed page, Help now, the protection list, the promise screen of setup. Phone
sizes: Play 1080×1920 or larger; App Store 6.9" (1320×2868) and 6.5".

## Status

| Item | State |
| --- | --- |
| Android build, general flavor | Builds; core tests and strings check pass (29 Nov) |
| iPhone build | Builds; core tests pass except the known widget snapshot test |
| Tree a day, setup v2, app v2 (four tabs) | Built on both phones, 29 Nov; screens on the "Unlure Screens" page |
| Privacy policy for the app | **Draft only** (UNLURE_PRIVACY.md); not published |
| Support contact | **Missing** |
| Play listing, Data safety, declarations | Not filled in |
| Apple Family Controls distribution entitlement | **Not requested** (blocks App Store release) |
| Store screenshots | Not made |
| Signed release build of Unlure for Play | Not made from a clean commit yet |
| Android release check (`check-release.py --expect-distribution play`) | Passes on the general release build (29 Nov); Plus store kept by R8 |
| Play Billing | Moved to Billing 8 with auto reconnect (29 Nov); Plus page shows the period and renewal terms |
| iPhone hard paywall | Built (10 Dec): `UnlureGate` closes the app behind Unlimited, and a lapsed subscription arms the win-back gift month. **Adult blocking never stands down (owner, 15 Dec):** the DNS filter, Safari content blockers and the Safari word and picture checks run with or without Unlimited; only Safari's time tools (limits, Focus, calm pages, short-video hiding) rest, told through `UnlureBlockingLicense` and `UnlureSafariLink`. The master switch `UnrotPlusStore.selling` is **off until the App Store products exist** (one flag flips it on). |
| iPhone App Store Connect products | **Not created.** Needed before submission: group "Plus" with `app.unrot.plus.yearly` (3-day free-trial introductory offer), `app.unrot.plus.monthly` (3-day trial), `app.unrot.plus.weekly`, gifts `app.unrot.plus.yearly.gift` / `app.unrot.plus.monthly.gift` (1-month introductory offer), and the non-consumable `app.unrot.plus.lifetime`. A build without them shows the paywall with no plans. |
| Android hard paywall | Applied (10 Dec): `UnlureGate` closes the whole shell behind Unlimited (`ShellActivity`); **adult blocking never stands down (owner, 15 Dec):** the DNS filter blocks with or without Unlimited (`UnlureBlockingLicense` removed). The trial reminder fires for the 3-day trial the day before it ends (`PlusMoments.scheduleTrialReminder`). A lapsed Unlimited arms the win-back gift month (`UnrotPlus.record` → `PlusMoments.armWinBack`), which waits as a gold banner on the lock screen and opens the gift screen, as on the iPhone. Trial lengths come from the Play offers, never from code. |
| Play Console products | **Not created.** Needed before the hard paywall can sell: subscription `unrot_plus` with base plans `yearly` (3-day free-trial offer), `monthly` (3-day trial) and `weekly`, a 1-month offer tagged `gift` on yearly and monthly, and the one-time product `unrot_plus_lifetime`. |
| Android `applicationId` | Still `app.hisn.android.general`; **owner to decide before the first upload** (Play never allows a change) |
| Play-only vs direct-only permissions | **Owner decision.** Special-use foreground service, overlay, secure settings, battery and device admin ship in both builds. Recommendation from the 29 Nov check: in the Play build remove WRITE_SECURE_SETTINGS, device admin and REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (send people to battery settings instead); keep special-use FGS, overlay, VPN, usage access and accessibility with their Play declarations. Hisn's own plan keeps the device-owner uninstall block in its Play-style build, so this is not applied yet. |
| iPhone DNS proxy extension | Apple normally limits `dns-proxy` to supervised or managed devices; **confirm before submitting** |
| iPhone app icon | A single 1024 px image that looks like a placeholder; **owner to confirm final art** |
| iPhone orientation / iPad | Portrait only on iPhone (done in app v2); iPad enabled but not tested |
| Privacy, terms, support links in the apps | iPhone has an in-app Privacy and help page; `UnlureLinks.privacy` points at https://unlure.app/privacy, which today holds only the waitlist policy. Terms and support URLs missing (their rows stay hidden). Android Plus shows renewal terms. |
