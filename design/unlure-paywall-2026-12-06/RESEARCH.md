# Unlure Plus paywall: research and A/B plan (6 Dec 2026)

Mockups: `index.html` in this folder. Payments stack: `PAYMENTS.md`.
Labels: **[video]** = said in a video I read in full (their claim, not checked); **[read]** = a research helper read the number on the linked page; **[2nd]** = second-hand.

## Videos read (full transcripts)
1. Mobbin, "We Studied 2,995 Paywalls" (9ypqs_2fAl8), with Superwall's paywall designer Jonathan Parra.
2. Superwall podcast, "I made 4,000 app paywalls and learned this" (lkwX_kc0NS8), Jonathan Parra, 57 min.
3. App Masters, "We've Tested 100s of Paywalls" (vZXn_BSi5AE).
4. Tim Gabe, "How Top Apps Scientifically Design Paywalls That Convert" (qJ4qYhTqAz0).
5. Tim Gabe, "I Studied 10,000 Paywall Screens" (sYRhXB_ZcLI).
Videos about quit-porn apps (Clear30, QUITTR) are hidden by YouTube Restricted Mode on this network, so none were read.

## What the evidence says, for us
1. **The decision is made before the paywall.** Opal's "years of your life back" took trial starts from 7% to 17% [video 1]. 82% of trial starts happen on install day [read, RevenueCat 2025]. → Our setup already shows the person's own feed time; the paywall must carry that number forward, not start cold.
2. **A journey paywall fits apps that change a person over days.** Parra's "Clear30-style" paywall (Clear30 is an addiction-recovery app) puts the user as the hero of a day-by-day path and "works across categories" for journey apps [video 2]. → Our 30 clean days and the great tree are exactly that path. Variant C.
3. **The single-page bullet list is the benchmark.** "One of the few paywalls that perform well across the board" [video 2]. Start there, test against it. Variant B.
4. **Tables usually lose to bullets** (a simpler page beat a table page by 111%) [video 2], but they show what Free misses [video 1]. → Our built offer is a table: keep it as the control, Variant A.
5. **Explain the trial day by day.** Blinkist's timeline: +23% conversions, −55% complaints [video 5; helper found no primary source, other write-ups say "no significant impact"]. Cal AI's "No payment due now" + promised reminder [video 5]. App Masters' three-screen version: +56% trial activations [video 3]. Variant D.
6. **Structure beats price.** Mojo +14% revenue by removing one option [video 4]. Built With Science: annual first, monthly one tap away → 60% to 75–80% chose annual, same price [video 4]. Plan count moves more than price [video 5, Adapty 2026]. → One plan leads; others behind "All plans".
7. **Small proven touches:** "No commitment · cancel anytime" under the price; a chevron on the button; large button (56–65 pt) [video 2]. "Continue" often beats a descriptive button on iPhone; "Start free trial" did better on Android [video 3]. → Button wording is a later test per platform.
8. **Exit sheet, not a fake discount.** On close: "Not ready for a year?" with monthly [videos 1, 2]. Spin wheels and fake urgency work short-term but break trust; Apple rejected trial toggles from early 2026 [video 1; read, RevenueCat]. A transaction-abandon paywall brought 17% of revenue in a Superwall study [read]. → Our exit sheet offers monthly or staying Free, never a countdown.
9. **Free trial beat a cheaper intro price by 140% revenue** (Pregnancy+) [video 4]; trial adds 636% LTV on weekly plans [video 5]. Longer trials convert better: 5–9 days 37.4%, 17–32 days 42.5% trial-to-paid [read, RevenueCat 2026]. 3-day trials die on day 0 [read]. → Keep 7 days; test 14 later.
10. **Honesty converts and keeps.** Transparency raised conversion with no rise in churn [video 5]. Undertone's blurred "your recaps behind the wall" felt like something taken away; fixed by blurring nothing [video 4]. → Never lock anything that is already the person's.
11. **Freemium converts less than a hard paywall** (2.1% vs 10.7% at day 35) but year-one retention of yearly subscribers is the same [read, RevenueCat 2026]. Opal earned more after moving to freemium [earlier note]. → Free adult blocking stays; plan on about 2% download-to-paid. For 5,000 paying users that is roughly 250,000 downloads, so the second paywall moment (the fourth rule) matters.
12. **Europe** converts a little worse (download-to-trial 5.0% vs 7.1% US) and pays a higher yearly median ($39–40) [read]. €29.99 is at or below the norm; test €39.99 later.
13. **Show the paywall more than once.** Paywall views drive revenue until about eight views [video 3]. → End of setup, adding a fourth rule, the Plus row in You. Never on an urge or block screen.
14. **Judge by revenue per install, not conversion rate** [read, Superwall/Adapty].

## Test plan: two rounds of four, then fine-tuning (updated 6 Dec, owner asked for more than A/B and a weekly option)
RevenueCat Experiments runs up to four versions at once, split evenly (docs: revenuecat.com/docs/tools/experiments-v1/experiments-overview-v1).
| Round | Versions at once | Main metric | Also watch |
|---|---|---|---|
| 1 Design | A table, B list, C journey, D try it first (all yearly first) | Plus starts per finished setup | revenue per install day 60, refunds |
| 2 How to pay | on round 1's winner: yearly + monthly, E week first, F month first, G yearly + weekly | revenue per install day 60 AND day 180 | refunds, complaints |
| 3 Trial | none, 7 days, 14 days | revenue per install day 60 | trial-to-paid |
| 4 Price | €29.99, €34.99, €39.99 a year | revenue per install day 60 | starts |
| always | button words per platform | starts | |
Four versions need about 7,600 finished setups per round (about 1,900 each to see 4% → 6% starts). Drop a clear loser after two weeks and put the next idea in its place. Do not overlap with an onboarding test on the same people without logging both arms.

**Weekly (E, G):** €1.25 a week (a month ÷ 4, owner chose 6 Dec), first week free. Both stores support weekly subscriptions (Play base plan billing period "Weekly"). Weekly converts 1.7–7.4× better than yearly on the paywall [video 5] and weekly plans earn 55.6% of subscription revenue [video 5], but year-one retention is 1.2% for weekly vs 28% for yearly [read, RevenueCat 2026]; Superwall's designer says many weekly or monthly buyers mean onboarding undersold the product [video 2]. Judge at day 180, not only day 60. Safe for Unlure: when Plus lapses, adult blocking and the free rules keep working.
**Monthly first (F):** €4.99 a month with 7 days free; yearly below as "save 50%". Its exit sheet offers one week.
**Exit sheets now differ per version:** yearly-first → a month; month-first → a week; week-first and yearly + weekly → "Free stays yours" (nothing smaller to offer).
Tool: RevenueCat Experiments + remote paywalls (see `PAYMENTS.md`). Counts only, anonymous IDs, neutral placement names.

## Must be on every variant (Apple, Google, EU)
- Plan name, length, what Plus includes.
- The **billed price is the largest price** (€29.99 a year); per-month or per-week only smaller and below it.
- Trial length and the price after it; "Renews until cancelled"; how to cancel (store account).
- Restore purchases, Terms, Privacy on the screen.
- No trial toggle (Apple rejects since early 2026), no fake countdown or "limited time", no two buttons that both buy.
- The app works without paying, and the screen says so ("Continue with Free").
- Day-5 reminder must really be sent if the screen promises it (EU Digital Fairness Act proposal of 11 Nov 2026 points the same way).

## What Plus really holds today (from the app strings)
Only: more than three app waits or limits, and paying for an app with no ads and nothing sold. Free has adult blocking, Breathe, Help now, the forest, the lock, quiet hours and three rules. **This is the weakest part of the offer**, more than any screen: the research says the paywall cannot sell what the product does not hold. Ideas to decide separately (not in the mockups as Plus features): rules per time of day, more than one quiet window, the yearly forest book, Mac and browser on the same Plus.

## Gift after "Continue with Free" (owner's idea, 6 Dec)
About 3 hours after someone picks Free (never 22:00–06:00), one notification if allowed, otherwise a card in Today: "A gift for you". Once per person, only if they never started a trial, no timer (an unopened gift waits in You), never on an urge, block or Breathe screen, and the notification says nothing about what Unlure blocks.
- **H, a month then paid:** a 30-day free trial through the store, then yearly (selected) or monthly. Reminder on day 28. Needs its own store product or offer: Play "developer determined" offer; Apple a second product in the Plus group with a 1-month intro offer, or an offer code (not verified).
- **I, a month with no card:** Plus simply opens for 30 days with nothing to cancel (a "reverse trial"). On day 30: keep Plus, or pick the three rules that stay on; the others wait, ready. Apple asks for time-limited free access to be a €0 trial item (guideline 3.1.1, not checked).
- **No gift** is the control. Judge by revenue per install at day 60, not starts: a gift can teach people to say no to the 7-day trial to get a month.
Longer trials convert better (17–32 days: 42.5% trial-to-paid vs 37.4% for 5–9 days, RevenueCat 2026).
