# Unlure cross-platform product and design recovery plan

Date: 10 December 2026
Scope: current Unlure Android app, current Unlure iPhone/iPad app, and `website-unlure`.
Working rule: preserve the warm onyx / champagne / living-tree identity. Improve clarity and finish without changing the blocking engine, saved rules, entitlements, signing, purchases, or user data.

## 1. Product direction

Unlure should feel like a calm, precise instrument for a difficult moment, not a collection of promotional cards.

Five decisions govern every screen:

1. **One page, one job.** The page title, current state, next action, and secondary detail must have an obvious order.
2. **Warmth comes from the art, not visual noise.** The glass, tree, shield, forest, and Focus clock are the heroes. Cards and decoration support them.
3. **Motion explains change.** Navigation settles, state changes crossfade, progress fills, and controls acknowledge touch. Nothing loops merely to make the page feel busy.
4. **Accessibility is a release requirement.** Dynamic Type/font scale, VoiceOver/TalkBack, keyboard operation, visible focus, 44–48 dp targets, reduced motion, long German copy, and RTL are part of the design.
5. **Honest states only.** Loading, checking, unavailable, offline, error, empty, and success must say what the device actually knows. No invented progress, protection, or feature promises.

## 2. Audit findings

### Cross-platform

- Motion primitives exist, but several shell transitions, colour animations, tab icons, and button styles bypass their platform's reduced-motion setting.
- Different design passes have left inconsistent press feedback: some controls scale, some only change colour, and some use plain styles.
- Rich painted icons carry too much visual weight when every item is equally prominent. Selection and primary action need a clearer hierarchy.
- Long screens sit behind floating navigation. Bottom clearance and readability at large text sizes must be checked on the real rendered views, not inferred from source.
- The app and site need the same motion semantics: fast acknowledgement, short spatial transitions, restrained ambient motion, and an immediate static alternative.

### Android

- `LocalReduceMotion` and shared motion helpers already exist and are used in many components.
- The main Unlure tab transition, top-bar title transition, theme colour tween, tab lift, and generic press scale do not consistently consult that setting.
- The floating dock is visually strong; its selected indicator should move smoothly without replaying a whole-page slide on every tab.
- Accessibility checks already cover many labels and 48 dp targets. New shared primitives must preserve those contracts.

### iOS/iPadOS

- SwiftUI provides `accessibilityReduceMotion`, and `UPressStyle` reads it, but its animation is still installed when motion is reduced.
- Root tab changes use immediate state assignment plus unrelated implicit animations; the selected object does not have a consistent, restrained transition.
- Secondary plain buttons lack the same touch acknowledgement as primary buttons.
- The current code already moves Today to Check in / Focus / Notes / More and removes the visible Lumen rows; older screenshots are not a reliable description of current source.
- iPad needs readable content width and a dock that does not become excessively wide; both need runtime inspection.

### Website

- The page has a sound no-JavaScript fallback, self-hosted assets, semantic sections, and a reduced-motion CSS branch.
- JavaScript assumes `IntersectionObserver` and a header exist. Unsupported APIs should not leave content hidden or abort unrelated form setup.
- Reveal delays grow with sibling position and can become unnecessarily long; stagger should be bounded and applied only to nearby items.
- The waitlist template includes confirmation, typo, reset, and error-state elements without complete matching CSS treatment.
- Pane changes are abrupt. They need a short, accessible state transition that never delays focus or traps keyboard users.
- Copy-link feedback currently uses only a timer; disabled, success, fallback, and reset states should be visually and programmatically clear.
- Mobile hides section navigation entirely; the primary CTA remains available, so a complex menu is not required for this pass.

## 3. Prioritized implementation plan

### P0 — Correctness, accessibility, and recovery

- [ ] Gate shared Android shell motion and press/tab effects with the existing reduced-motion setting.
- [ ] Gate iOS root/dock/backdrop motion and press effects with `accessibilityReduceMotion`.
- [ ] Make website reveal enhancement fault-tolerant and fully visible when observers or JavaScript fail.
- [ ] Complete website waitlist confirmation, typo, error, success, reset, and copy-feedback styles.
- [ ] Preserve focus movement and screen-reader announcements during waitlist state changes.
- [ ] Verify representative phone, tablet, desktop, mobile, large-text, and reduced-motion states.

### P1 — Visual hierarchy and interaction quality

- [ ] Use one restrained selection response for native tabs: colour, a small lift, and a stable indicator; no excessive bounce.
- [ ] Keep gold reserved for the primary action and current selection.
- [ ] Standardise button feedback: immediate opacity response, subtle scale only when motion is allowed, no layout shift.
- [ ] Use short native transitions with faster exits than entrances.
- [ ] Add subtle website polish through surface, border, focus, and reveal refinement rather than additional decorative effects.
- [ ] Keep text readable over floating navigation and decorative artwork at supported sizes.

### P2 — Performance and maintainability

- [ ] Centralise motion values instead of adding screen-specific durations.
- [ ] Animate transform and opacity where possible; avoid perpetual decorative work under reduced motion.
- [ ] Keep the website dependency-free at runtime and do not add a framework to the existing static site.
- [ ] Add a small local development command for repeatable website previews without changing deployment.
- [ ] Add focused regression tests for pure motion decisions and static website contracts.

### P3 — Verification and remaining product work

- [ ] Compile the current Android general edition and run relevant tests.
- [ ] Compile the current iOS app and run the existing iOS test suite where the environment permits.
- [ ] Render the website at 375, 768, 1024, and 1440 px; inspect console and failed requests.
- [ ] Exercise waitlist validation, typo correction, reset, and copy states without submitting real personal data.
- [ ] Inspect native Today, Protect, Forest, You, and Focus where a safe simulator/device route exists.
- [ ] Record only observed results. Real DNS, Screen Time, Safari extension, purchase, and physical-device enforcement remain separate acceptance work.

## 4. Screen-by-screen design checklist

### Today

- Current day, streak, and protection state are secondary to the daily tree.
- Check in, Focus, Notes, and More have distinct jobs.
- Help now remains immediate; a hard moment stays visible and non-judgmental.
- First-day guidance appears only while useful.
- Bottom actions never cover the final content row.

### Protect

- Adult content and Feeds are distinct areas, not scroll anchors.
- The hero answers what is known and what needs attention.
- Each layer has a readable status and one repair path.
- Counts use device-backed data only.
- The next action is visually dominant; advanced diagnostics stay one level down.

### Forest

- Forest art is the hero, followed by meaningful counts.
- Earned and unearned milestones are visually distinct without making disabled text unreadable.
- Calendar and history controls retain accessible labels and touch targets.
- Growth animation plays once and becomes static under reduced motion.

### You

- Identity and the person's own words lead.
- Weekly numbers open real history rather than duplicating it.
- Settings and privacy/help are easy to find without repeating tools owned by other pages.
- No coming-soon promotion interrupts personal controls.

### Focus

- Picker, breathing transition, running timer, exit strength, break, and completion are separate states.
- The remaining time is readable without animation and uses stable figures.
- Emergency/exit language remains truthful and does not rely on colour alone.
- Returning to Today is always clear.

### Onboarding and purchase

- Setup asks only for information used by the plan.
- Permission requests happen beside their concrete benefit.
- Review pages reflect saved choices.
- Purchase, restore, offline, lapsed, and active states remain distinct.
- Motion never delays the ability to continue, skip, close, or request help.

### Website

- Hero communicates the product and primary waitlist action before decorative movement.
- App screenshots remain the proof; text and controls stay semantic HTML.
- Forms expose labels, hints, errors, busy state, and results to keyboard and assistive-technology users.
- Every link and button has a real action.
- No horizontal overflow at supported widths; all interactive targets remain usable on touch.

## 5. Motion specification

| Event | Standard response | Reduced motion |
|---|---|---|
| Press | immediate opacity + subtle scale, 120–180 ms | immediate opacity only |
| Tab selection | colour + small icon lift, 180–240 ms | immediate state |
| Tab content | short directional fade/slide, under 300 ms | immediate content |
| Screen title | short crossfade | immediate text |
| Colour/mood | 240–320 ms crossfade | immediate colour |
| List entrance | one bounded rise/stagger | fully visible immediately |
| Progress/value | short fill/count when meaningful | final value immediately |
| Loading ornament | optional slow ambient indicator | static indicator plus text |
| Website reveal | short opacity/transform, bounded stagger | fully visible immediately |
| Website phone drift | restrained ambient transform | none |

Motion must never hide content after the animation completes, block a control, or be required to understand state.

## 6. Acceptance matrix

| Area | Required evidence |
|---|---|
| Android source | Current general debug build; focused unit/static checks |
| Android UI | Representative current screens if a compatible device route is available |
| iOS source | Current simulator build without changing signing |
| iOS logic | Relevant existing simulator/Python tests |
| iOS UI | Today, Protect, Forest, You, Focus at representative sizes if runtime route is available |
| Website generator | `build.py` succeeds and generated HTML is current |
| Website runtime | No page errors or missing local assets; desktop and mobile screenshots inspected |
| Website interactions | CTA/anchors, validation, typo correction, reset, and copy feedback exercised |
| Accessibility | Reduced-motion branches, visible focus, target sizes, long text, and readable contrast checked |
| Privacy | No new tracking, browsing history, personal-data transmission, or protected-content capture |

## 7. Explicit non-goals for this pass

- No redesign into a different brand, palette, or platform.
- No rewrite of the native projects into a cross-platform framework.
- No change to blocking thresholds, rules, list signing, or enforcement behaviour.
- No purchase, entitlement, or live waitlist submission during testing.
- No claim that simulator rendering proves real-device DNS/Screen Time/Safari protection.
- No deployment or publication without a separate explicit request.

## 8. Later phases after this polish pass

1. Full English/German/Arabic native accessibility audit with TalkBack and VoiceOver on physical devices.
2. Real-device protection acceptance using safe fixtures and existing test protocols.
3. Performance and energy measurement on physical phones, especially ambient art and visual inspection.
4. End-to-end waitlist staging test with approved test data and a local D1 schema.
5. Screenshot regeneration and store/website asset synchronisation after the UI is accepted.
