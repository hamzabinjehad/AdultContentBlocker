# Design system

Agents read this before building any paywall and keep it and `design/tokens.css` in sync: a
change to the brand changes both. Every paywall's `theme.css` imports `design/tokens.css` and
`design/base.css`, and shared components live in `components/`, imported as `@/components/<Name>`.

## Brand

Unlure's Onyx room, the same values as the Android app (UnrotSetup3.kt, UnrotPaywall.kt,
UnrotSetupPremium.kt): a near-black page, warm cream ink, one pale gold. Always dark, in both
schemes. Calm and plain; never loud, never a countdown.

## Colour

- `--color-page` (#09090a) behind everything, with a soft gold lamp at the top.
- Text ladder: `--color-fg` (#f5f1e9), `--color-fg-secondary` (74%), `--color-fg-tertiary` (56%),
  `--color-fg-muted` (40%).
- Gold: `--color-gold` (#e7c684) for marks and the picked edge, `--color-gold-pale` (#f3dfa8) for
  words that matter, `--color-gold-ink` on gold. The primary button runs `--color-cta-top` to
  `--color-cta-bottom`.
- The lit stone card: `--color-stone-*` gradient, `--color-edge` hairline, `--color-lamp` on the
  top fifth; picked cards use the `--color-stone-picked-*` pair and a gold edge.

## Type

- Fraunces (`--font-serif`), weight 400, for page titles only; DM Sans (`--font-sans`) for the rest.
- Sizes from `--text-2xs` (badges) to `--text-2xl` (titles, 25px).

## Spacing and corners

- Spacing steps `--space-1` to `--space-8` (4px base).
- Corners: `--radius-md` (15px) plan cards, `--radius-lg` (18px) panels, `--radius-cta` (29px) the
  primary button, `--radius-sm` badges.
- Touch targets are at least 44px; the primary button is 58px tall and full width.

## Components

- `Button` (`components/Button.tsx`, `.button` in `design/base.css`): `variant="primary"` is the
  gold fill, used once per page; the default is the bordered secondary.
- `.link`: a quiet text action under the primary button (restore, terms).
- `.close`: the iOS close at the top right.
- `.notice`: one line of outcome copy above the actions.

## Voice

- Short, plain and specific. Say what the user gets, not how great it is.
- Sentence case everywhere, no exclamation marks, no emoji.
- Prices come from the product (`{price}`), never typed into copy.
- Failure copy says what happened and what to do next, in one line.

## Rules

- Never hard-code a colour, font, size, space or corner a token covers. Add a token instead.
- Change values in `design/tokens.css`; change how an element looks in `design/base.css`; add a
  shared component to `components/`. A paywall's `theme.css` holds only its own layout.
- A token change reaches every paywall on its next build, so check each one after changing it.
- Dark mode overrides colours only, under `:root.dark`.
- Do: one accent per page, flat surfaces, generous spacing. Don't: shadows, gradients for
  decoration, a second accent colour, more than one primary button on a page.
