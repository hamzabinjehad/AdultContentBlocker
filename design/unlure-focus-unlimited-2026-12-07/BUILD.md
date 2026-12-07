# Focus, unlimited: build v1

The approved mockup is `index.html` here (artifact "Focus, unlimited", v7). This file says what v1 builds on
Android and iPhone, and what waits for v2. Unlure (general edition) only; the Islamic edition keeps its Focus.
English only (no Arabic work for now). Brass 3D objects and the painted bell jar only; no emoji, no Material icons.
Fewer words: one title, one-line cards.

## v1 on both phones

1. **Lengths.** Four stones: 25 · 50 · 90 · ∞ Open. Long-press (or a small "Exact" affordance for
   accessibility) opens a dial, 5–240 min in 5s. A "Rounds" switch: 4 × 25 with 5 min breaks; feeds stay
   closed in breaks.
2. **∞ Open.** Counts up. The session's stored end is start + 4 h 10 min. Every 4 h the screen asks
   "Still here?"; "Yes" pushes the end 4 h further. No answer: it ends by itself at the stored end and the
   time is kept. Nothing can stay closed forever by accident.
3. **What closes.**
   - Feeds: today's feed apps (unchanged default).
   - All but the basics: every app except calls, messages, maps, camera, clock, contacts, calculator.
     Android: launchable apps (ChosenApps.list) minus those found by intent (dialer, SMS, geo, camera,
     alarm, contacts, calculator); launcher/Settings are already never closed by the guard.
     iPhone: shield `.all(except:)` with the apps the person picked once as "basics" (Apple's picker).
   - My list: a chosen set. Android: our own tick list of installed apps. iPhone: Apple's
     FamilyActivityPicker (Screen Time rule), stored separately from the feed rule.
   - Adult content is always closed; Focus does not change that.
4. **To leave early.**
   - Gentle: hold 1 s (today).
   - Firm: a 30 s wait screen with "Why now?" (Done early · I need an app · Just pulled) and a big
     "Stay instead"; stop becomes possible after the wait.
   - Locked: no stop. Needs an end: ∞ + Locked runs 12 h. "Emergency" link: a 15-minute wait, then it can end.
     Calls and messages always work.
   - Key (NFC) and Friend code: **v2**.
5. **For.** Optional intention chip: Study, Work, Read, Family, Sleep, Workout, Create. Shown on the run
   screen, the cover page and in the week list.
6. **Breath first.** Breathe's gold layered flower, 3 s in, 1 s hold, 6 s out, ring filling; Skip. Reduce
   motion: start directly (as today).
7. **Run screen.** Painted jar in a ring; jar art seed → sprout (25 min) → tree (90 min) (`unrot_glass_seed`,
   `_sprout`, `_tree`). Count-up for ∞ and rounds, count-down for timed, "· until 21:40" for timed. A gold bead
   per 25 min. "N pulls held" chip. Tools: Sound (existing) · Hold to stop · Break 5 min (∞) or +5 m (timed).
   The existing first-time "Hold to leave" hint stays (one hint only).
8. **Reaching for a closed app.** The cover page names the intention and time in ("Instagram is resting ·
   48 m into Study"), "Back to focus" (counts one pull held), and "Use it 2 min · 1 pass left" once per session
   (not with Locked). Android: BlockActivity FOCUS reason. iPhone: shield configuration subtitle; pull count and
   pass through the existing shield-action extension where possible, else v2.
9. **End card.** "1 h 12 m given back" (or "You stopped"), stats (focused · pulls held · beads/rounds),
   "What got done?" one-line note (optional), the existing "Quieter / A little / Not yet", "Save as <For>"
   (a preset), "Back to Today". Ended by itself → "Ended by itself".
10. **Saved Focus + week.** Presets show at the top of the Focus pick screen as one-tap starts (▶).
    "This week" row on the pick screen opens a week list: bars per day, sessions with intention, length,
    strength and note, total focused, a 10 h week ring. All on the phone only.
11. **Notice.** Android ongoing notice counts up for ∞/rounds (chronometer from start), down for timed.

Kept from today: sound (rain/wind/hum/silence), keep-screen-on, hold-to-leave, felt question, "Last time:" line,
launcher shortcut, Today's Focus button, Instead's 10-minute feed close, hard-hour cover from Ahead.

## v2 (not now)
Key (NFC), Friend code, starts by itself, widget, Live Activity, Quick Settings tiles, hard moment → Focus from
the adult block page, Sleep focus, Today suggestion, face down, Mac browsers, weekly goal reward seed.

## Where
- Android core: `android/app/src/main/java/app/hisn/android/FocusSession.java` (+ a pure `FocusPlan`/log
  in core with unit tests). UI: `nativeshell/UnrotFocusPlace.kt`, `UnrotFocus.kt`; cover: `BlockActivity.kt`
  FOCUS. Strings: `res/values/strings_unrot_ideas.xml` (fp_*).
- iPhone core: `FocusClock` and new pure types in `ios/Unrot/UnrotCore.swift` + tests in
  `ios/HisnTests/UnrotCoreTests.swift`; store `UnrotStore.swift`; Screen Time `UnrotScreenTime` in
  `UnrotRootView.swift`; UI `UnrotFocusSheet` in `UnrotSheets.swift` (may move to its own file
  `UnrotFocusView.swift`); strings `ios/Hisn/en.lproj/Localizable.strings` (u.focus.*).
