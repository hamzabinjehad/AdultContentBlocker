# Unlure · Review, improve, and build iOS, Android, and web

<goal>
Unlure helps people block adult websites and take a pause before distracting feeds. Some people open it in a difficult moment, so the first run must earn their trust, get them to an appropriate protection action quickly, and make it easy to recover when a permission is skipped or denied. The website should set the same expectations and make joining the waitlist straightforward. Review the real product and prototype critically, then implement the strongest improvements and build the result.
</goal>

<scope>
Work in the AdultContentBlocker repository. Limit changes to the Unlure iOS app, the Unlure Android general flavor, and `website-unlure/`. Keep other editions, desktop apps, browser-extension surfaces, and the historical prototype outside the implementation scope. Existing integrations may be inspected to establish what the three surfaces can truthfully promise.

- iOS: `ios/UnrotMobile.xcodeproj`, scheme `UnrotMobile`, with the UI in `ios/Unrot/`. Start with `UnrotOnboarding.swift`, `UnrotRootView.swift`, and `UnrotShieldView.swift`. `ios/Hisn/ProtectionController.swift` supplies system state and `ios/Hisn/{en,ar}.lproj/Localizable.strings` supplies copy. Inspect the worktree first. It may already include a direct website-setup route, an optional guided tour, and grouped permission rows. Build on that work and verify the actual tap paths.
- Android: `android/`, the `general` flavor (`app.unlure.android`). Begin with `UnrotOnboarding.kt`, `UnrotTodayScreen.kt`, and `UnrotProtect.kt` in the native shell. Android already has a quick path. Trace it before deciding what to trim or move.
- Website: `website-unlure/public/index.html`, `site.css`, and `site.js`. The site is served by `website-unlure/src/index.js`. Review the landing page and the full waitlist interaction. Preserve the existing waitlist contract and use local test data.
- References: run `design/unlure-onboarding-premium-2026-11-29/index.html`. Compare it with the 45 proposed screenshots in `design/unlure-setup-proposed-2026-11-30/` and the real-app captures in `design/unlure-app-now-2026-11-29/`. Some prototype flows and data are simulated. Check the source when a depicted interaction looks ambiguous.
</scope>

<starting_evidence>
The original iPhone flow advertised “4 min” and placed a long tour before a setup checklist. The prototype puts “Quick start” on the welcome screen, but both welcome buttons use the same next-step handler. Android has a separate quick route that currently visits Goals before Switches. The website combines platform-wide language with Android screenshots. Verify these observations against the current worktree and use them to choose what to fix.
</starting_evidence>

<workflow>
1. Inspect `git status` and applicable repository instructions. Run and capture the native apps and website wherever the local tools allow. On each app, trace launch, the first useful protection action, permission return, first-tree selection, and Today → Protect. On the site, inspect the first viewport, platform claims, and the waitlist flow through confirmation.
2. Identify the few issues with the highest user impact and tie each to a capture, live interaction, or exact code location. Make one coherent product decision across all three surfaces. Move directly into implementation once there is enough evidence.
3. Preserve the existing dark-and-gold glass, tree, and forest identity. Improve the hierarchy, CTA labels, spacing, typography, and the way each screen explains the next action. Use native controls and actual platform permission state. Keep a direct route for someone ready to act, an optional guided route, and a way to continue with partial setup. Make the current state and the recovery action visible in Today and Protect.
4. Give iOS and Android their own truthful details. Distinguish setup status from a verified outcome. Do not copy Android permission switches, mock usage rankings, or sample statistics into iOS. Use a harmless demo when it clarifies a feature. Preserve existing permission, consent, billing, privacy, and blocking behavior. On the website, keep the same visual identity, make the waitlist action and completion state clear, and tie feature claims to platforms that support them. Verify launch or availability claims against repository evidence and flag any date that requires owner confirmation.
5. Build and verify. Use `xcodebuild -project ios/UnrotMobile.xcodeproj -scheme UnrotMobile -configuration Debug -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build`, or target a booted simulator. Run the existing iOS onboarding-relevant tests and localization checks. For Android, run `cd android && ./gradlew :app:assembleGeneralDebug :app:lintGeneralDebug` and the relevant tests supported by the local setup. Preview the website locally and test desktop and mobile layouts, keyboard navigation, validation, and waitlist success and failure with a local Worker or safe fixtures. The static website has no compilation step.
</workflow>

<acceptance>
- The quickest native path reaches real protection controls without mandatory education, a questionnaire, or a paywall. People can choose the guided path and can continue when a platform permission is unavailable or declined.
- The permission UI says what each action does, reflects the state the OS reports, and lets people resume setup from Protect. Report exactly what was configured and what was verified on-device.
- First-tree selection reaches Today and shows a meaningful next action at zero setup. Use actual measurements only when the app has them.
- Check normal and large text, narrow screens, English and Arabic right-to-left layouts where supported, screen reader names and focus order, and reduced motion. Report which checks were performed and which require hardware.
- The website explains the product and platform differences without guarantees, and its waitlist works with keyboard and touch. Verify responsive layouts and live status announcements.
</acceptance>

<delivery>
Preserve existing uncommitted changes. Keep implementation changes local. Produce build artifacts and verification evidence, with commands, outcomes, and the remaining physical-device checks. Lead the final report with what shipped in each surface. Separate observed results from assumptions. Ask only if a decision requires input only the owner can provide. Complete reversible work through verification. Leave deployment, production services, signing changes, and publishing to the owner.
</delivery>
