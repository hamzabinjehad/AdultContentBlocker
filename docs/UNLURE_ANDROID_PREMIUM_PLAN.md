# Unlure Android improvement plan

14 December 2026 · Proposed roadmap · General edition, Google Play first

**Product promise** — I can tell what is protected, prove it works, and get help in a difficult moment without exposing my private activity.

Use the 1 January European launch target in [the store record](UNLURE_STORE.md) as a planning assumption. If time runs short, defer new features and visual changes. Hold rollout for broken protection, unsafe recovery, privacy discrepancies or incorrect purchase handling.

## First milestone — a complete first five minutes

Walk through this scenario on a clean Play test install and an upgrade. Capture the current experience before changing it.

1. Choose “Block adult content” or “Reduce scrolling” as the starting goal. Keep both available later. For the first goal, lead with website protection. Explain each additional layer when the user chooses it.
2. Before opening Android settings, show what the permission enables, what Unlure can see, what it keeps and what happens if declined. On return, check the actual service and resume the same step. Preserve progress after process death.
3. Offer “Test protection” using a harmless test rule that travels through the real filter. Show which layer passed, when it ran and which layers remain untested. A simulated preview must be labelled separately. Keep advanced setup, including “Close the back doors”, available after this first success.
4. Return to Today. Example when a service disconnects — “Websites protected. Search checks paused.” Primary action — “Reconnect search checks”. Keep Help now visible. After repair, rerun the affected check.
5. Trigger a safe test block. Show the user's optional reason, a clear exit and a short breathing option. Provide a discreet false-block report with a preview before sharing anything. Respect active locks.

**Acceptance** — At least 8 of 10 first-time pilot users complete a real website check within three minutes without coaching. All ten can say which layers are active. Record time spent in Android settings separately. These are proposed targets, with no measured baseline yet.

## P0 · 14–17 December · Establish the release baseline

- Build the general Play release candidate. Record commit, build settings, device, OS and installed version. Keep older Hisn release evidence separate. Reproduce the recently fixed startup and browser address-bar cases on a release build.
- Compare Today, first week, progress, paywall, receipts, reminders, translated strings, website and store screenshots. Resolve tree versus fire and Plus versus Unlimited using the intended live experience. Document each deliberate offer experiment and the exact free entitlement. Avoid changing prices during this work.
- Create a matrix for websites, search/text, pictures, selected apps, limits and Focus. For each, record supported devices, permissions, actual service signal, safe test, fallback and repair action. Mark unknowns explicitly.
- Review [privacy copy](UNLURE_PRIVACY.md) against actual data flows, including purchase SDKs, diagnostics and picture checks. Inspect logs and outgoing test traffic with synthetic inputs. Remove sensitive payloads from diagnostics. Use generic lock-screen notifications.
- Run the existing core, strings, UI and release checks. Record failures and skipped tests separately. Establish startup, memory, battery and block-response baselines on the same devices used for comparison.

**Exit** — One reproducible candidate, an agreed entitlement table, a protection matrix and a ranked defect list. Every public claim has evidence or is removed.

## P0 · 18–23 December · Make protection trustworthy

Use one shared state model for setup, Today and repair. Keep current service health separate from the last successful test.

| State | What the user sees | Required behavior |
| --- | --- | --- |
| Starting or stale | Checking protection | Refresh on resume and offer troubleshooting after a timeout |
| Active | Named layer is running | Show last test separately and allow retest |
| Interrupted | Specific layer paused | Open the relevant setting, then verify on return |
| Intentionally off | Off by choice | Offer setup without repeated warnings |
| Unsupported | Plain explanation | Hide impossible permission requests |
| Test failed | Check failed | Never show an overall all-clear until resolved |

Test reboot, battery saver, Wi-Fi to mobile handoff, competing VPN, permission revocation, offline startup, app update and interrupted setup. Check normal browsing and ordinary health, education and multilingual searches alongside synthetic blocking cases. Verify rules, schedules, progress and locks survive upgrades. Keep managed Mac pairing in a separate test track with consent and lost-Mac recovery. See [the lock guide](LOCK_YOUR_PHONE_GUIDE.md).

**Exit** — Zero false all-clears in the agreed matrix. All critical safe blocking and allowed-use cases pass. Every interruption has a verified recovery path or an explicit limitation.

## P0 · 24–31 December · Validate and decide

1. Test the lowest supported Android version, a mid-range Samsung, a current Pixel and a battery-restrictive device where available. Include devices with and without picture-check support. Record missing coverage. Run an overnight idle test and a full day of mixed use.
2. Verify trial eligibility, localized renewal price and date, declined and pending payment, purchase, restore, cancellation before expiry, expiry, offline use and reinstall. Ensure a failed offer load never leaves a blank screen. Explain any protection change before access ends. Keep recovery and subscription management reachable.
3. Exercise small screens, large text, TalkBack, dark mode, reduced motion, German string expansion and Arabic right-to-left navigation. Check the block screen as carefully as onboarding.
4. Run the pilot above. Fix critical failures, rerun the affected matrix and freeze a candidate. Prepare a tested update path that preserves local data. Record who can halt rollout and which prior behavior can be restored in a forward fix.
5. Review the evidence before expanding distribution. Suggested rollout after approval — 5%, 20%, 50%, then everyone where staged rollout is available. For a first release use a closed test first. Wait at least a day per stage and extend if evidence is sparse. Pause on any confirmed critical regression.

## P1 · Weeks 1–2 after launch · Make everyday use feel premium

- **Today** — One dominant status, one contextual action, one compact progress visual. Move detailed diagnostics one tap deeper. A healthy day should feel quiet. A broken layer should take priority over celebration.
- **Design system** — Consolidate type, spacing, surfaces, icons, loading, error and disabled states in UnrotStyle.kt. Use text plus icons for state. Reserve motion and optional haptics for meaningful transitions. Build screenshot checks before migrating each screen.
- **Help now** — With one tap start a private, skippable reset. Offer “Leave this app”, “Take a breath” and “Start Focus”. Let people resume after a difficult day without losing lifetime progress. Keep personal notes optional.
- **Focus** — Preview the next start, end, affected apps and exceptions before saving. Test overnight schedules, daylight-saving changes, overlapping limits and essential app access.

**Exit** — Pilot users can find Help now in five seconds and repair a disconnected layer without coaching. No clipped primary actions or inaccessible controls in the test matrix.

## P1 · Weeks 3–4 · Improve filtering with evidence

Build repeatable multilingual test sets for website, search and text checks. Track misses and false blocks separately by language and surface. Add a regression case for each confirmed issue. Give users a private way to explain a decision without retaining a history of searches.

The [visual baseline](ANDROID_VISUAL_ACCURACY_2026-11-19.md) measures false blocks and people cover. It cannot establish adult-content recall. Evaluate with an appropriate independently labelled benchmark before claiming detection rates. Compare latency, heat and battery on the same hardware before changing models. Keep a known-good configuration available.

**Exit** — Publish an internal scorecard with sample sizes, known gaps and before/after results. Reject changes that trade away critical allowed-use cases or materially worsen battery life without review.

## P2 · Weeks 5–8 · Retention and paid value

- Test one first-week improvement at a time. Start with a day-two protection check, then an optional evening Focus suggestion. Respect notification choices and quiet hours.
- Show a private weekly summary of verified protection time and completed Focus sessions. Label gaps as unknown. Do not equate blocked requests with personal setbacks or claim time saved without evidence.
- Test offer timing after a verified success, keeping price and entitlement constant. Compare paid retention, refunds, setup completion and support issues. Stop if purchases rise while protection success falls.
- Review the ten most frequent support problems weekly. Fix recurring causes before adding another feature.

## Measurement and implementation order

Use consented pilot observations first. For any production measurement, review privacy disclosures and minimize data before enabling collection. Keep browsing, search terms, screenshots, selected app names, notes and Help now activity out of analytics.

| Measure | Definition | Decision |
| --- | --- | --- |
| Activation | First-time starts passing a real chosen-layer test within 24 hours / eligible first-time starts | Locate setup friction by step |
| Day-seven protection | Activated pilot users verified active on day seven / activated cohort | Report missing observations separately |
| Repair | Successful rechecks / initiated repairs | Prioritize failing device and OS combinations |
| Reliability | Crashes, hangs, false all-clears and critical misses per build | Investigate any critical failure immediately |
| Performance | Median and 95th percentile startup and response times, plus matched battery runs | Investigate regressions over 10% against baseline |

Start in android/app/src/main/java/app/hisn/android/nativeshell/. Trace UnrotShell.kt, UnrotSetupSteps.kt, UnrotSetup3Tricks.kt and UnrotHome.kt to their actual service signals. Review UnrotPlus.kt and UnrotPlusOffer.kt against billing state. Follow with UnrotStyle.kt and UnrotFocusPlan.kt. Keep shared Hisn behavior covered when changing shared code.

**First three pull requests** — (1) baseline fixtures and release regression tests, (2) shared protection status and repair with lifecycle tests, (3) safe end-to-end check and revised setup with localized screenshots. Each should include evidence, remaining limitations and a rollback plan.

## Verification for the 14 December Android changes

### Local checks

Run `bash android/test-ci-emulator.sh` from the repository root to exercise device selection with a simulated device bridge. Run `sh android/test-core.sh` on a host that allows local sockets. The core suite covers saved plans, break calculations and Plus eligibility. A socket permission error leaves the affected networking case unverified.

### Disposable emulator

The emulator runner clears Unlure data between test classes. Use a disposable Android virtual device. From the Android directory, build both APKs with `./gradlew --no-daemon -PhisnUiTests=true -PhisnDistribution=direct assembleGeneralDebug assembleGeneralDebugAndroidTest`. Run `bash ci-emulator.sh` with GNU timeout on the path. Set ANDROID_SERIAL to the intended emulator serial if several are attached. Inspect build-ci/tests.txt and build-ci/screens.

| Check | Expected result |
| --- | --- |
| Upgrade an existing local install with saved plans | Older names still open the correct plans. A plan with no intention clears any previous choice. |
| Save eight differently named presets with the same intention | The first remains available after relaunch. Names differing only in case or surrounding spaces cannot overwrite it. |
| Save a name with an emoji at the length boundary | The field keeps the complete emoji or omits it. No broken character appears after a restart. |
| Delete one preset | Cancel leaves it intact. Confirm removes that preset alone. Neither action starts a session. |
| Start Focus from Protect, rotate and return | The current session survives. Back returns to the originating tab. |
| Leave the app during an open break | The log excludes the break exactly once. Ending and reopening the completion screen never creates another entry. |
| Try a second quick start or two simultaneous passes | The original plan stays active. At most one selected app gets a pass. |
| Decline picture consent or disconnect the guard | Setup reflects the missing protection and offers the appropriate repair. |
| Check German and English at large text size with TalkBack | Start and Delete have distinct labels, readable controls and separate touch targets. |

### Samsung and store checks

Keep the emulator reset script away from physical devices. On a separate test install, verify backgrounding, screen lock, battery restrictions, Secure Folder availability and notification privacy. Check the focus timer after unlocking. Keep private notes and selected app names out of screenshots.

Use a store test account for subscription checks. Compare each displayed price, billing period and trial end with the store confirmation screen. Include no trial, a short trial, a lifetime-only catalogue and temporary loss of connectivity. Retry should recover the price list. Cancel a checkout and verify no reminder is scheduled. Restore an existing purchase and confirm the entitlement without a second purchase.

### Local verification record, 14 December 2026

- The core test run passed 123 main test classes. The host denied sockets for DnsExchange, DnsTunnelProbe, DnsTunnelTcpProbe and the TlsDnsTransport fixture. Rerun those four on a socket-enabled host.
- A JVM harness with in-memory preferences saved and reloaded 1,001 named presets, replaced one and removed it. A separate 1,000-run concurrency test observed only one successful pass per session after the fix.
- After the host disconnected, a new JVM session started with a simulated 16 minutes already elapsed. It ran for 15 minutes of wall time, reloading preferences at intervals. The clock held at 25 focused minutes through the break and reached 26 focused minutes at elapsed minute 31. Stopping released the selected app.
- Four offer tests and six protection status tests passed on the JVM. Eight simulated device-selection cases passed. The English and German resource files compiled with AAPT2.
- The final 24 edited Kotlin files passed a syntax check. The final Gradle build, instrumented UI tests, live billing, emulator and Samsung checks remain open. No build was installed or published.
