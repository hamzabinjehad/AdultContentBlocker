# Unlure first run · plan v3 (2 Dec 2026)

Merges three things that were pulling apart: the fix plan (`fable-5-prompt-v2.md`, protection
first and honest status), the premium prototype v89 (`design/unlure-onboarding-premium-2026-11-29`),
and the owner's rules since (less text, brass objects never small and loose, A/B testing).

## One sentence
Protection in three taps for the person in a hard moment, the full story for the person who wants
it, and both look like the same premium app.

## What v2 got right, and what it missed
- Right: quick path with no question, lesson or offer; every permission row names its action and
  shows the system's state; partial setup is named as partial; no platform promises it cannot keep.
- Missed 1: it says nothing about the look, so the quick path would stay plain while only the
  guided path got the premium pass. Fix: the look lives in shared parts both paths use.
- Missed 2: it keeps the old four chapters. The owner's story order (29 Nov) is five parts:
  your problem → what it does → we can stop it → how it works → your plan.
- Missed 3: leftover claims. Still in the code on 2 Dec: Android `op_foot` and `cg_private`
  ("Everything stays on this phone"), iPhone `u.you.privacy` and `u.privacy.phone`.
- Missed 4: nothing makes the two paths comparable later. Fix: store which path was taken on the
  device (a word, no answers), so A/B counts can be added without touching the screens again.

## What v89 got right, and what must wait
- Build now (no engine change): quiet top bar (hairline + part name, no jar, no "?" disc),
  five chapter moments with the jar telling the story (seed, cracked, gold, sapling, tree),
  brass objects on a lit stone plate at 56 px or more, gold button with a slow sheen,
  lit stage behind hero art, the five-part order, shorter copy.
- Wait (needs the rules engine or the answers model changed, so a decision first):
  bedtime question, multi-choice "when", per-app mix of breath + limit + close feed,
  "stop after N minutes", free-text "my own" answers. They stay in the prototype.

## Order of work (each piece ends on a build)
1. Shared look, new files only: `UnrotSetupPremium.kt`, `UnrotSetupPremium.swift`.
2. Android guided path: five parts, chapter moments, quiet bar, stone plates, sheen button.
3. Android quick path: same bar, plates and button; still welcome → switches → apps → first tree.
4. iPhone: the same three steps, with iPhone's own truth (Screen Time, Safari blockers, DNS).
5. Honesty sweep: the four leftover claims; "configured" told apart from "checked" on both phones.
6. Less-text sweep on every setup page: one title, one short line per card.
7. Path word stored on device (`guided` or `quick`), nothing sent anywhere.
8. Checks: builds, string checks, core tests; screens on emulator and simulator when the Mac allows.

## Done means
- Quick path: welcome → real switches in one tap, first tree in three, on both phones.
- Guided path: every existing step still reachable, in the five-part order, with five chapter moments.
- No brass object under 56 px or without its plate in setup. No line icon as feature art.
- No sentence claims that everything stays on the phone.
- Nothing committed, deployed or installed on the owner's phone.

## Owner decisions still open
- The word on the welcome ("porn" or "Block" + picture).
- Whether the five waiting engine items are wanted for 1 Jan.
- Launch dates on the website, package name, Family Controls entitlement (see docs/UNLURE_STORE.md).
