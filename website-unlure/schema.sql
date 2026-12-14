-- The Unlure waitlist (D1). Create once:
--   npx wrangler d1 create unlure-waitlist
--   npx wrangler d1 execute unlure-waitlist --remote --file=schema.sql
CREATE TABLE IF NOT EXISTS signups (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  created     TEXT NOT NULL,          -- ISO time of joining
  updated     TEXT,                   -- ISO time of the optional second step
  email       TEXT NOT NULL UNIQUE,   -- lowercased
  platform    TEXT NOT NULL,          -- android | ios | mac | browser
  ref_code    TEXT NOT NULL UNIQUE,   -- this person's invite code (unlure.app/r/CODE)
  referred_by TEXT,                   -- the invite code they came through, if any
  edit_key    TEXT NOT NULL,          -- lets the browser that joined add the optional details once
  source      TEXT,                   -- ?ref= tag of the video or creator that sent them
  lang        TEXT,                   -- browser language, to write to them in it later
  consent     TEXT NOT NULL,          -- the consent text version they agreed to
  name        TEXT,                   -- not asked any more; kept so older rows stay valid
  phone_brand TEXT,                   -- optional, Android only
  heard       TEXT,                   -- optional: where they heard about Unlure
  confirm_token TEXT,                 -- the link in the confirmation email (only when mail is on)
  confirmed   TEXT                    -- ISO time the person confirmed their email
);
CREATE INDEX IF NOT EXISTS signups_confirm_token ON signups (confirm_token);
CREATE INDEX IF NOT EXISTS signups_referred_by ON signups (referred_by);

CREATE TABLE IF NOT EXISTS engagement_daily (day TEXT PRIMARY KEY, interactions INTEGER NOT NULL DEFAULT 0);
