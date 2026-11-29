# unlure.app

The Unlure landing page and waitlist. Plain HTML and CSS in `public/`, one Cloudflare Worker in
`src/index.js` that runs the waitlist (place in line, invite links, an optional second step) on a D1 database. It is a port of hisn.me’s waitlist worker. No build step, no trackers, no cookies,
fonts and art self-hosted.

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
npx wrangler d1 execute unlure-waitlist --remote --command "SELECT s.email, (SELECT COUNT(*) FROM signups t WHERE t.id <= s.id) - 10 * (SELECT COUNT(*) FROM signups r WHERE r.referred_by = s.ref_code) AS place FROM signups s WHERE platform = 'android' ORDER BY place LIMIT 100"
```

Before launch, add a Cloudflare rate-limit rule on `/api/*` (Security › WAF › Rate limiting).

## Tracking which video or creator sends people

Share links like `https://unlure.app/?ref=tiktok-dopamine-1` or `?ref=creator-anna`. The tag is
saved with the email (column `source`), so you can count sign-ups per video or creator without any
tracker. Friends' invite links look like `unlure.app/r/abc123` and are counted separately (`referred_by`).
