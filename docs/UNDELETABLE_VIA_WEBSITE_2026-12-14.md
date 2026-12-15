# Undeletable through the website: study, 14 Dec 2026

> **Replaced the same day** by `UNDELETABLE_PLAN_2026-12-14.md`. The owner chose the Mac app as
> the key holder instead of the website. The "Things to fix" list below is still open.

The request was to make Unlure hard to remove, and hard to switch off, by tying it to unlure.app.
This is a study. No app or website code was changed. Nothing was deployed.

## The real hole today (Android)

- The "Protection held" cover page already replaces the uninstall, App info, clear-data,
  accessibility and VPN screens in every build while blocking is on.
- But the off switch sits inside the app. `HisnState.apps` calls `GuardPause.set(true)` on
  one tap unless a protection lock is running. After that tap, Settings lets the app go.
- Adult switches (`tags`, `images`) are the same: a confirm, then off, unless a lock runs.
- So the cover page is one tap away from being disarmed. Without a lock, "undeletable" is
  mostly friction.

## What a website can and cannot do

- **It cannot make Android refuse an uninstall.** Only device-owner mode does that, and the
  owner rejected that route on 5 Dec.
- **It can hold the key to the off switch.** The app only pauses protection, turns adult
  blocking off, or shortens a lock when it holds a release signed by unlure.app.
- **It can notice a removal.** If the phone stops checking in, the website tells someone.
  This is how Covenant Eyes and Accountable2You work, and it is allowed on Google Play.

## Recommended design: "Release from unlure.app"

1. **Link the phone.** The person signs in on unlure.app (the accounts that are coming
   anyway) and links the phone. The phone keeps a key pair; the website keeps the public half.
2. **Ask to turn off.** Pause protection, adult off, or a shorter lock opens
   "Ask unlure.app". The request goes to the website, never decided on the phone.
3. **The website decides, by one of two rules the person chose at setup:**
   - **Wait:** a cooldown kept on the server (for example 24 hours). The server clock is used,
     so changing the phone's date does nothing. This closes the "clock changes" limit in
     `docs/ANDROID_TAMPER_RESISTANCE.md`.
   - **Partner:** an email goes to the person's partner with Approve / Decline. The existing
     Ed25519 partner page (`partner/index.html`, `website/partner.html`) is the base.
4. **Signed release.** Once allowed, the website signs a short release (device, action,
   expiry, nonce). The phone checks the signature and only then calls `GuardPause.set(true)`.
5. **Check-in.** The app sends "still protected" every few hours: protection on or off,
   VPN up or down, app version. Nothing about browsing. It also sends one message right away when
   the VPN is revoked (`onRevoke`) or the guard service is unbound.
6. **Missed check-in alert.** If no check-in arrives for, say, 24 hours, the website emails
   the partner (or the person): "Unlure stopped on Phone X". After a removal, this is
   the only thing left.

### Decisions for the owner

- **Offline or server down:** should the phone stay locked (safe, but someone can get stuck)
  or allow a long offline wait, like 72 hours? Recommendation: a 72-hour wait done on the phone.
- **Who gets the alert:** partner only, the person too, or both.
- **Plan:** release from the website in every plan, partner alerts in Unlimited?
- **Privacy copy:** the site says "Nothing you browse is sent to us". Check-ins keep that true,
  but the privacy page must name what is sent.

### Play policy (unchanged)

The website link does not fix the accessibility-policy risk recorded on 5 Dec. Using
accessibility to block an uninstall for personal self-control is still outside Play's
exceptions. Check-ins and partner alerts are fine on Play. Blocking the screens is the risky part.

## iPhone and Mac

- Apple's docs say a profile's removal password and `allowAppRemoval` need a **supervised**
  device. On a normal iPhone the profile can be removed in Settings.
- The tie-in that works on a normal iPhone is the **Screen Time passcode held off the phone**:
  unlure.app makes the passcode, shows it once while the person sets it, then gives it back
  only after the wait or the partner's approval. This is the old Hisn Vault idea
  (`docs/WEB_VAULT.md`), moved to unlure.app.
- On a Mac, the owner's own setup uses a profile with a removal password. If that holds
  without supervision (not checked today), the website can hold that password the same way.

## Things to fix, seen today

1. **The live site does not match this checkout.** unlure.app was deployed at
   2026-12-14 11:41 UTC from another copy. The live site has Discord, `/connect` and `/apple`.
   `website-unlure/` here has none of them. A deploy from this folder would remove them.
   Find that copy before the next deploy.
2. **The site's uninstall wording is out of date.** The Lock tile, FAQ and brand text say it
   works "only while a lock runs, in the direct Android version" and that "Android keeps Unlure
   in place". Since 5 Dec the cover page is in every build whenever blocking is on, and
   Android does not refuse the uninstall itself.
3. **/connect says "No cable or account required".** That breaks the rule against "no account"
   claims in marketing. The Android card also says "Direct build · Optional USB setup".
4. **The one-tap pause** described above.
5. **Still open from earlier notes:** Samsung Internet Secret-mode view IDs, and Secure Folder
   apps sitting outside the VPN and the guard.

## Sources

- Apple, ProfileRemovalPassword: https://developer.apple.com/documentation/devicemanagement/profileremovalpassword
- Apple, Restrictions: https://developer.apple.com/documentation/devicemanagement/restrictions
- Apple, restrictions for supervised devices: https://support.apple.com/guide/deployment/restrictions-for-supervised-devices-dep6b5ae23e9/web
