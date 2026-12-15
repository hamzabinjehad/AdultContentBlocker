# Plan: Unlure that can't be deleted, on iPhone and Android (14 Dec 2026)

Owner's direction on 14 Dec: the Mac app holds the key, and there is no website.
This replaces the website idea in `UNDELETABLE_VIA_WEBSITE_2026-12-14.md`.
**Status, 14 Dec evening:** the Android Mac lock and the Mac "Lock your phone" page are built
(uncommitted). What was built differs from this plan: the key sits in the Mac's login Keychain,
not a root-owned store, and the wait uses web servers' Date headers, not drand. A lost-Mac recovery code
(phone-timed wait) was added the same evening. See `docs/LOCK_YOUR_PHONE_GUIDE.md`.

## The honest rule

No app can stop a **full erase of the phone** (Android recovery reset, iPhone
"Erase all content"). Everything below makes removal impossible **without erasing
the whole phone**. An erase also wipes the person's photos and chats, so it is a very
high price, and the Mac notices that the phone went quiet. On iPhone, a restore from a
Mac also counts as an erase: it removes supervision too.

## One idea for both phones: the Mac holds the key

- The person pairs the phone with **Unlure for Mac**: a QR code on the Mac, then the same
  six digits on both screens. The protocol and its tests already exist
  (`docs/PAIRING_PROTOCOL.md`, `GuardianPairing.java`, `script/guardian_protocol.py`).
- After pairing, the phone turns protection off, ends a lock or lets itself be removed
  **only with a release signed by that Mac**. The Mac gives a release after a wait the
  person chose (for example 24 hours) or after their partner says yes.
- The phone sends the Mac a small "still protected" note when they meet on the same
  Wi-Fi: protection on or off, and the app version. It never sends what was browsed. If no note arrives
  for a few days, the Mac says so.
- **Where the key lives, and which clock counts.** If the person is an admin on their own
  Mac, a key in their Keychain is worthless: they can read it, and they can move the Mac's
  clock to end the wait. So:
  - The release key lives in the **root-owned store** that the Mac filter already uses
    (`PolicyAuthority.swift`). The daily account must be a **standard user**, with the
    admin account held by someone else (`MacAuthority.swift`, `setup_guardian.sh`). Without
    that, the Mac shows the level as "partial", never as locked.
  - The wait is counted by **drand time**, not the Mac's clock: a release is valid only
    together with a public drand beacon round from after the wait. The Screen Time
    passcode is sealed with the same drand time lock plus the partner's key, as in
    `docs/WEB_VAULT.md`. This needs internet but no Unlure server.
- **No Mac?** The same release can come from a partner's key (the partner page exists)
  or a time lock. The Mac is the main route, not the only one.

## Android: three levels

| Level | Who | How hard to delete | Needs |
|---|---|---|---|
| 1. Cover page | everyone | Settings uninstall is covered while blocking is on | nothing (built 5 Dec) |
| 2. Mac key | everyone | the in-app off switch needs a Mac release | pairing (new) |
| 3. **Locked by Mac** | people who want "impossible" | **Android refuses the uninstall itself** | USB once, phone with no accounts at setup |

### Level 3: "Lock this phone" in Unlure for Mac (the real "impossible")

1. Unlure for Mac → **Phones → Lock an Android phone**.
2. The person turns on USB debugging (the Mac shows the steps for the phone's maker) and plugs in.
3. The Mac checks the phone: no other device owner, one user, **no accounts signed in**,
   **no Samsung Secure Folder**. If something is in the way, it shows the exact thing to
   remove. It never removes anything itself.
4. The Mac installs Unlure and makes it **device owner** (`dpm set-device-owner`). This is
   `script/guardian_provision.py`, changed to Unlure's package and moved into the Mac app.
5. Unlure then sets, as device owner:
   - **uninstall blocked** (`setUninstallBlocked`). Settings, Play Store and launchers all refuse.
   - **no reset from Settings** (`DISALLOW_FACTORY_RESET`)
   - **no Safe Mode** (`DISALLOW_SAFE_BOOT`)
   - **no USB debugging** after setup (`DISALLOW_DEBUGGING_FEATURES`), so `adb uninstall` is closed
   - **no new users or profiles** (`DISALLOW_ADD_USER`, `DISALLOW_ADD_MANAGED_PROFILE`)
   - **VPN always on** and no VPN changes (`DISALLOW_CONFIG_VPN`). Not "lockdown": the
     DNS-only VPN would cut all other traffic. A full tunnel is not built.
   - **no Private DNS change** and **automatic time only**
   Most of this already exists in `UninstallProtectionController` and `ManagedRestrictions`.
6. The person signs their Google and Samsung accounts back in. Everything keeps working.
7. **The only ways out:** a release signed by the paired Mac (Unlure then clears device owner
   itself), or an erase from recovery mode.

Notes:
- Samsung: the owner's phone has Secure Folder. It must be deleted before step 4, and
  `DISALLOW_ADD_MANAGED_PROFILE` should keep it from coming back (not checked on a
  Samsung). **Deleting Secure Folder erases what is inside it**, and the owner's YouTube and
  Samsung Internet live there, so back up first. This would also close the Secure Folder gap
  from 8 Dec.
- Google Play: the cover page (level 1) breaks Play's accessibility rule for personal
  use. Device owner (level 3) does not use accessibility. Still, ship level 3 first in the
  direct build and check Play's device-admin rules before putting it in the Play build.
- On 5 Dec the owner turned this route down. On 14 Dec they asked for "impossible", and
  this is the only Android route that gives it.

## iPhone: three levels

| Level | Who | How hard to delete | Needs |
|---|---|---|---|
| 1. Screen Time in the app | everyone | weak: Apple lets the person take back the app's Screen Time access in Settings | nothing |
| 2. **Screen Time passcode kept by the Mac** | everyone | **deleting any app is refused**; Screen Time can't be turned off | 2 minutes, no reset |
| 3. Supervised by the Mac | people who want the strongest | Unlure and its profile can't be removed at all | erase the iPhone once |

### Level 2 (recommended default): "Deleting Apps: Don't Allow" with a passcode the person never keeps

1. Unlure for Mac → **Phones → Protect an iPhone**.
2. The Mac makes a random 4-digit Screen Time passcode and shows it big, **once**, with a
   2-minute timer.
3. On the iPhone, the person goes to Settings → Screen Time → Content & Privacy
   Restrictions → App Store purchases → **Deleting Apps: Don't Allow**, and turns on
   Limit Adult Websites. Then they set the passcode from the Mac. When iOS asks for an
   Apple Account to recover the passcode, they choose **Cancel**. That is the step that
   stops them from resetting it themselves.
4. The Mac seals the passcode in the Keychain and gives it back only after the wait or the
   partner's yes. This is the Hisn Vault idea from `docs/WEB_VAULT.md`, moved into the Mac app.
5. Result: no app on the iPhone can be deleted, and Screen Time can't be switched off, without
   the passcode. No erase is needed.
6. What the passcode does **not** cover (to check on a device): removing the DNS or filter
   profile in Settings → General → VPN & Device Management, turning off the Safari extension,
   and taking back Unlure's Screen Time access. Level 2 stops deletion; it does not stop
   switching those off. Limit Adult Websites, set under the same passcode, stays on whatever happens.

The Settings path names and the "Cancel" recovery step above are from memory and need
checking on a real iPhone before any guide is written.

Weak spots: anyone who knows the iPhone's Apple Account password can still reset the
passcode if a recovery account was set, so the Cancel in step 3 matters. An erase removes
everything.

### Level 3: supervised iPhone through Apple Configurator on the Mac

- Apple Configurator (free on the Mac, USB) erases the iPhone once and supervises it.
- After that, a profile with `allowAppRemoval = false` and `PayloadRemovalDisallowed`
  works. Apple honours those only on supervised phones. Unlure, its filter and the profile
  can't be removed. Only the Mac, or a full erase or restore, ends supervision.
- The owner's own profiles (`Unlure-Adult-Lock-v2.mobileconfig`) already have these keys.
  What's missing is the guided Configurator steps in the Mac app.
- It costs a full erase at setup, so it is offered, never pushed.

What will not work: Apple's `denyAppRemoval` under the person's own (`.individual`) Screen
Time access. Apple says the person can take that access back at any time. The `.child`
route works, but only for a child account in a Family. The Hisn code already has it
(`ProtectionController.requestGuardianProtection`).

## Lost Mac, or a broken app

Level 3 turns off Safe Mode, USB debugging and Settings reset, and the only release is a
Mac signature. A release build of Unlure crashed at start once (8 Dec). So there must be a
way back:
- **Recovery code (built 14 Dec, differently):** the code is HMAC(secret, "unlure-recovery-v1")
  cut to 16 letters, so it can't make Mac answers. Typed on the phone it starts the same wait,
  counted by the phone's locked, network-set clock; then the phone releases itself. No second
  Mac and no drand. Android only; an iPhone still needs an erase. Original idea: at pairing, the Mac prints a one-time recovery code (the
  `RecoveryEnvelope` in `GUARDIAN_MODE_PLAN.md`), sealed with the drand time lock and,
  optionally, the partner's key. A new Mac with this code can sign a release after the wait.
- **The app must not crash before it can read a release.** The release screen must work
  even when the rest of the app fails to start.
- **Last resort:** erase the phone from recovery mode. Say this plainly at setup.

## Build order

1. **Mac "Phones" page + pairing.** Show a QR code, match the six digits, keep the keys in the Keychain. Android
   first, because the phone side exists (`GuardianPairing`).
2. **Android: the off switch needs a Mac release.** `GuardPause.set(true)`, adult off,
   ending a lock and "Remove managed mode" all ask for a signed release.
3. **Mac: Lock an Android phone (USB, device owner).** Bring `guardian_provision.py` into
   the Mac app for Unlure's package, with the checks and the "remove this first" list.
   **Prove the whole release path on the emulator first** (lock, release from the Mac,
   recovery code, app removed). Only then the owner's phone, as a release-signed build,
   and only when asked.
4. **Mac: Protect an iPhone (Screen Time passcode kept by the Mac).**
5. **Check-ins on the same Wi-Fi** and "phone went quiet" on the Mac.
6. **Mac: supervised iPhone guide** (Apple Configurator).
7. Website text: once these work, the site can honestly say "can't be deleted".

## Decisions for the owner

- Level 3 on Android means signing out of every account (or a reset) and deleting Secure
  Folder once. Is that OK for your own phone?
- What is the default wait before the Mac gives a release: 24 hours, 72 hours, or partner only?
- Should iPhone level 2 be part of setup for everyone, or only in Unlimited?
- People without a Mac: do they get levels 1 and 2 only, or a partner-key route for level 3?
- Mockup first: the Mac "Phones" page and the phone's "Ask your Mac" sheet.

## Sources

- Apple forums, `denyAppRemoval` with individual authorization: https://developer.apple.com/forums/thread/729717 and https://developer.apple.com/forums/thread/729637
- Apple, restrictions for supervised devices: https://support.apple.com/guide/deployment/restrictions-for-supervised-devices-dep6b5ae23e9/web
- Apple, ProfileRemovalPassword: https://developer.apple.com/documentation/devicemanagement/profileremovalpassword
