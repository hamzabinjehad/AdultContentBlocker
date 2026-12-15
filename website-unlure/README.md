# unlure.app

The Unlure landing page and waitlist. Plain HTML and CSS in `public/`, one Cloudflare Worker in
`src/index.js` that runs the waitlist (place in line, invite links, an optional second step) on a D1 database. It is a port of hisn.me’s waitlist worker. No trackers, no cookies, fonts and art self-hosted. The home page is written by one small script
(`python3 build.py`, Python only) from `content.json`; see the next section. Social-card artwork is
rebuilt from the same content by `python3 build_share_card.py` (requires Pillow), so its slogan and
launch date do not drift from the page. `npm run build` runs both generators.

## Keep the site in step with the app

The home page says only what `content.json` says. `public/index.html` is written from it, so never
edit that file by hand.

When something changes in the app:

1. **A feature changed, was added or removed:** edit its entry under `features` in `content.json`
   (one title of at most 6 words, one line of at most 10, points of at most 5). Use `half` or `wide` for the tile size. Adult
   content stays first.
2. **A screen changed:** take the new screenshot, save it 600 px wide as WebP over the old file in
   `public/shots/` (same name), and update its `alt` words in `content.json`.
3. **Unlimited or a price changed:** edit `plans`. Check it against the key sheet in the app
   and the store prices.
4. **A platform or date changed:** edit `launch`, `availability` and `devices` in `content.json`. Check the guides and update the release tests with the confirmed date.
5. Run it:

```bash
python3 build.py
```

   It stops and says why if a screenshot or icon is missing or a line is too long.
6. Look at it at phone and desktop width (`npx wrangler dev`), then deploy.

**Guide pages** (`/porn-blocker-android`, `/porn-blocker-mac`, `/porn-blocker-extension`, `/how-to-block-porn`,
`/block-shorts-and-reels` and the `/guides` list) are written by the same script from `guides.json`.
One page answers one search question. When an app feature changes, fix the guide that mentions it
too. `build.py` also rewrites `sitemap.xml` and the Guides list in `llms.txt`.

Layout lives in `index.template.html`, the look in `public/site.css`. If either of those or
`site.js` changes, raise `VERSION` in `build.py`. The generator updates their stylesheet versions automatically.
**How Unlure is described** lives in one place, `brand` in `content.json`; `build.py` puts those exact words in the
structured data, `/about` and `public/llms.txt` (now fully generated). Keep them the same in store listings and bios.
Search metadata and the connected Organization, WebSite, SoftwareApplication and FAQ JSON-LD are
written by `build.py`. `public/llms.txt` gives AI answer engines the same concise product facts;
The full brief uses `llms-full.template.txt` and the same platform and FAQ data. The `launch` date applies only to Android. Keep Mac marked as coming soon until its own date is confirmed. `robots.txt` allows
public crawling and points to `sitemap.xml`; admin and API routes stay excluded.
Never put adult-content details, counts of slips or anything private in a screenshot.

Screens on the page today and where each came from: `redesign-2026-12-08/README.md`.

## Before it goes live

1. Fill in **Who is responsible** at the bottom of `public/privacy.html` (your name or company and
   a postal address). EU law asks for it; in Germany and Austria an imprint page is also expected.
2. Set up the address `info@unlure.app` in Cloudflare › Email › Email Routing, forwarded to your
   inbox. The site shows it in several places.

## Deploy (once)

```bash
cd website-unlure
npx wrangler login
npx wrangler d1 create unlure-waitlist
```

Paste the `database_id` it prints into `wrangler.toml` in place of `PASTE_THE_ID_…`, then create the table:

```bash
npx wrangler d1 execute unlure-waitlist --remote --file=schema.sql
```

and deploy:

```bash
npx wrangler deploy
```

After every deploy, tell Bing and other IndexNow search engines (Bing feeds ChatGPT search and Copilot):

```bash
./indexnow.sh
```

`wrangler.toml` already attaches the Worker to `unlure.app` and `www.unlure.app`, the domains in
this Cloudflare account. After that, every change is one `npx wrangler deploy`.

## Try it on this Mac

```bash
cd website-unlure
npx wrangler dev
```

Opens on http://localhost:8787. Run `npx wrangler d1 execute unlure-waitlist --local --file=schema.sql` once first, for a local copy of the table.

## Email confirmation (double opt-in)

Off until you set two secrets. In Germany and much of the EU you should only send marketing mail to
addresses that were confirmed, so switch this on before you send the launch email.

1. Make a free account at an email API (the code uses Resend; its free tier sends 3,000 mails a month)
   and verify the domain unlure.app there (it gives you DNS records to add in Cloudflare).
2. Set the secrets:

```bash
npx wrangler secret put RESEND_API_KEY
```

```bash
npx wrangler secret put MAIL_FROM
```

(MAIL_FROM like `Unlure <info@unlure.app>`.) New sign-ups then get a "Confirm my place" mail; the
`confirmed` column fills when they tap it. Name the email service in `public/privacy.html`.

## Owner dashboard

Set a long random key once (at least 24 characters):

```bash
npx wrangler secret put ADMIN_TOKEN
```

Then open https://unlure.app/admin.html and paste it. It shows sign-ups per day, device, where people
heard about Unlure, each `?ref=` video or creator tag, Android phone brands, languages and the top
inviters. It never shows email addresses.

## Read the waitlist

```bash
npx wrangler d1 execute unlure-waitlist --remote --command "SELECT COUNT(*) FROM signups"
```

```bash
npx wrangler d1 execute unlure-waitlist --remote --json --command "SELECT email, platform, created, heard, source FROM signups ORDER BY id" > waitlist.json
```

Android testers for the Play closed test, in line order (each invite moves a person up 10 places):

```bash
npx wrangler d1 execute unlure-waitlist --remote --command "SELECT s.email, (SELECT COUNT(*) FROM signups t WHERE t.id <= s.id) - 10 * (SELECT COUNT(*) FROM signups r WHERE r.referred_by = s.ref_code) AS place FROM signups s WHERE ',' || s.platform || ',' LIKE '%,android,%' ORDER BY place LIMIT 100"
```

Before launch, add a Cloudflare rate-limit rule on `/api/*` (Security › WAF › Rate limiting).

## Tracking which video or creator sends people

Share links like `https://unlure.app/?ref=tiktok-dopamine-1` or `?ref=creator-anna`. The tag is
saved with the email (column `source`), so you can count sign-ups per video or creator without any
tracker. Friends' invite links look like `unlure.app/r/abc123` and are counted separately (`referred_by`).
