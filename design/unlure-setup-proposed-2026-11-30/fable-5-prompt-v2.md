# Unlure · Fix the first run on iPhone, Android and the website (v2)

Version 2 of `fable-5-prompt.md`, rewritten on 2 Dec 2026 after checking the worktree. What changed:
the guesses in "starting evidence" are replaced by what the code really does, the owner's standing
decisions are written in, the work is cut into ordered pieces with a clear "done" for each, and the
test section says what this Mac can and cannot check.

<goal>
Unlure blocks adult websites first, and puts a pause before distracting feeds second. Some people
open it in a hard moment. The first run must get a person who is ready to act to a real protection
control in one tap, offer the full story to those who want it, let anyone carry on with partial
setup, and always show what is on, what is off and how to fix it. The website must promise only what
each platform does, and make joining the waitlist easy.

This is a fix-and-finish pass on work that already exists. It is not a redesign and not the build of
the 45-screen proposal.
</goal>

<owner_decisions>
These are settled. Do not reopen them.
- Adult content is job one, time and feeds are job two. Adult content details stay private.
- Every existing step and feature keeps a home. The guided path keeps all its steps. The quick path
  is the short variant, so the two can later be A/B tested (counts only, never answers).
- Less text: one title per page, one short line per card, no subtitle that repeats the title.
- Never claim "everything stays on this phone" or "nothing is uploaded". Only the specific true
  promise: answers, name and adult content stay on the phone.
- English only for now. Add an Arabic twin for a new string only so the string checks stay green.
- Keep the dark-and-gold glass, the painted jar and trees, and the brass objects. No emoji, no
  Material or flat glyph icons as feature art, no brass object shown smaller than about 56 px.
- Islamic edition and Unlure stay apart: Android changes go only in `UnrotShell.kt` and `Unrot*.kt`.
  minSdk stays 23.
- Emulators and simulators only. Never install on the owner's phone (RZCTA0XN60K).
- Nothing is committed, deployed, signed or published. All existing uncommitted work is kept.
</owner_decisions>

<scope>
Only three surfaces: the Unlure iPhone app (`ios/Unrot/`, copy in
`ios/Hisn/{en,ar}.lproj/Localizable.strings`, system state in `ios/Hisn/ProtectionController.swift`),
the Android `general` flavor (`android/…/nativeshell/Unrot*.kt`, package `app.hisn.android.general`
until the owner changes it), and `website-unlure/`. The Mac app, browser extension, Islamic edition
and the prototype in `design/` are read-only references.
</scope>

<what_the_code_does_today>
Checked on 2 Dec 2026. Re-check a line before changing it.
- iPhone: the promise page already has a gold "Set up website protection" (straight to the setup
  list, then the first tree) and a quiet guided tour. The setup list already groups three layers
  (Safari blockers, DNS filter, Screen Time) with "N of 3 configured" and three optional rows.
  Left over: `u.op.foot` still says "About 4 minutes. Everything stays on this iPhone.",
  `u.ob.promise.go` says "Set it up · 4 min", `u.ob.setup.sub` says "Five steps". A row that is
  configured cannot be opened again. "Configured" is not told apart from "checked and working".
- Android: "Quick start" on the welcome goes to Goals (a question) before Switches, and the adult
  switches only show when the adult goal was picked, so skipping Goals would hide them. The quick
  path then runs Apps, Try, Plan, Test, Done. The guided path asks for usage access at Start and
  shows a Plus offer at the end; the quick path shows no offer.
- Website: the hero says "on your phone, Mac and browser" and "Launches 1 January 2027", while the
  platform row says iPhone comes "Early 2027" and every screenshot is Android. "4 places it works"
  counts iPhone. "Adult content is shut before it loads" reads as a guarantee. The platform choice
  starts on Android for everyone in the markup.
</what_the_code_does_today>

<work>
Do these in order. Each one ends when its "done" line is true.

1. Trace. On each app follow: launch → first protection control → permission granted, denied and
   skipped → first tree → Today → Protect. On the site: first screen, platform claims, waitlist from
   email to confirmation, including the error answers. Note each problem with a file and line or a
   capture. Done: a short list of the highest-impact problems, each with its evidence.

2. One decision for all three surfaces: "Protection first, story optional, honest status always."
   Welcome has two clear choices. Quick goes straight to the protection controls with no question,
   no lesson and no offer. Guided keeps every step. Partial setup is fine and is named as partial.

3. iPhone. Remove the stale time and privacy claims. Make each protection row say what tapping it
   does, show the state the system reports, and stay openable after it is configured. Tell
   "configured" apart from "checked". After the first tree, Today shows one next action when
   protection is incomplete, and Protect shows the same rows so setup can be resumed. Never show
   Android switches, usage rankings or sample numbers. Done: quick path is promise → setup → tree →
   Today in three taps with nothing granted, and Protect lists what is still off.

4. Android. Quick start goes welcome → Switches (adult switches always shown) → Apps → first tree,
   saving the plan without a question step; quiet hours and the note stay in the guided path and in
   the app. A declined or unavailable permission never blocks "Continue". Today and Protect show
   what is off with one fix action. Done: the same three-tap check, and the guided path still walks
   every step.

5. Website. Say plainly which platform does what and when. Soften guarantee wording. Label Android
   screenshots where they appear. Make the waitlist button, the errors and the "you are in" state
   clear to sight, keyboard and screen reader. Keep the waitlist API contract. After any change,
   bump `?v=` on `site.css` and `site.js`, and recompute the CSP hash in `public/_headers` if the
   inline head script changed. Done: no sentence promises a feature on a platform that lacks it, and
   the waitlist works by keyboard on a phone-width and a desktop-width page.

6. Build and check.
   - iPhone: `xcodebuild -project ios/UnrotMobile.xcodeproj -scheme UnrotMobile -configuration Debug
     -destination 'generic/platform=iOS Simulator' -derivedDataPath <own folder>
     CODE_SIGNING_ALLOWED=NO build`, then the onboarding tests and the strings checks.
   - Android: `JAVA_HOME=$HOME/Library/Java/JavaVirtualMachines/jdk-21.0.13.1+2/Contents/Home`
     `ANDROID_HOME=~/Library/Android/sdk`, `./gradlew :app:assembleGeneralDebug :app:lintGeneralDebug`,
     `android/check-strings.py`, and the core tests.
   - Website: serve a copy with a fake waitlist API (the preview server cannot read `~/Desktop`),
     test desktop and phone widths, keyboard order, wrong email, server error, success.
   - Other sessions share this Mac, its one emulator and its simulators. If the load is too high to
     run a device, finish the code, build, and say plainly that the screen checks did not run.
</work>

<acceptance>
- Quick path: no required lesson, question or offer before real protection controls, on both phones.
- Every permission row names its action, shows the system's state, and can be resumed from Protect.
- After the first tree with nothing set up, Today shows one meaningful next action. Real
  measurements only; no sample numbers.
- Large text, a narrow screen, screen reader names and order, and reduced motion are checked where a
  simulator or emulator can show them. Arabic gets a layout sanity check only.
- The website makes no guarantee, separates platforms, and announces waitlist status changes.
</acceptance>

<needs_the_owner>
Do not decide these. List them at the end.
- Are "Launches 1 January 2027", "Android testers start in December" and "iPhone early 2027" still
  true? The repository cannot prove a date.
- The word "porn" on the welcome: the owner asked for "Block" plus a picture in the prototype.
- Android package name, Apple Family Controls entitlement, and the other items in
  `docs/UNLURE_STORE.md`.
</needs_the_owner>

<delivery>
Report in this order: what changed on each surface; what was built and what passed, with the
commands; what was seen on a screen versus only read in code; what needs a real phone (Screen Time
shields, the DNS profile prompt, the Safari blocker switches, the Android VPN and accessibility
prompts); the owner questions above.
</delivery>
