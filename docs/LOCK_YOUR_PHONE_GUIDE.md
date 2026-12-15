# Lock your phone with your Mac

Unlure for Mac → Settings → **Lock your phone** walks through all of this on screen.
This page is the same guide, plus what happens behind each step.

**Your Mac keeps the only key.** It gives the key back only after the wait you chose
(1, 3 or 7 days). The wait is counted by internet time, so changing the Mac's clock
does not shorten it.

The one thing no app can stop is **erasing the whole phone**, which also deletes your
photos and chats.

---

## Android: Unlure can't be uninstalled

### Before you start
1. Back up the phone.
2. Install Unlure on the phone and finish its setup.
3. Sign out of every account in **Settings → Accounts**: Google, Samsung and any
   others. Android only lets a phone get a manager while no account is signed in.
   You sign back in at the end.
4. Samsung only: delete **Secure Folder**. Back up what is inside it first, because
   deleting it erases its contents.
5. Remove other users, guest users and work profiles.

### Turn on USB debugging
1. Settings → **About phone** → tap **Build number** 7 times.
2. Settings → **Developer options** → **USB debugging** on.
3. Plug the phone into the Mac with a cable and tap **Allow** on the phone.

If the Mac says it needs Android's USB tool, click **Get it from Google**, unzip
"platform-tools" into your Downloads folder, then click **I installed it**.

### Lock
1. **Check the phone.** The Mac lists anything still in the way, such as an account or
   Secure Folder.
2. **Lock this phone.** The Mac makes Unlure the phone's manager and hands it the
   lock. You should see:
   - ✓ Unlure manages the phone
   - ✓ Android refuses to uninstall Unlure
   - ✓ 9 phone settings locked
3. **Turn off USB debugging and seal.** USB debugging is now off for good, so no
   computer can remove Unlure either.
4. Unplug the phone and sign your accounts back in.

### What is locked now
- Uninstalling Unlure is refused everywhere: Settings, Play Store, the home screen
  and a computer.
- Safe Mode, reset from Settings, new users, work profiles and Secure Folder are off.
- VPN and Private DNS settings, and the date and time, can't be changed.
- Unlure's own off switches (pausing protection, turning off adult blocking and
  pictures, short videos, the DNS filter) refuse. Turning protection **on** still works.
- An Unlure update from the **Play Store** installs normally and keeps the lock.
  After sealing, apps from outside a store can't be installed at all, and that
  includes a downloaded Unlure update. Updating a sideloaded Unlure needs an
  unlock first.

### Unlock
1. On the phone: tap a locked switch, or **Unlock** on the "Protection held" page. The
   phone shows a code like `20VA-K84B`.
2. On the Mac: **Lock your phone → Locked by this Mac**. Type the code and click
   **Unlock**. The wait starts now.
3. After the wait, the Mac shows an answer like `QEWEC-KTE0B`. Type it on the phone.
   An answer only works for about two days after the wait ends. After that the phone
   shows a new code, so an answer can't be fetched early and kept for later.
4. The phone lets go: the manager role, the uninstall block and all locked settings are
   removed, and Unlure can be turned off or uninstalled as usual.

After 5 wrong answers the phone makes you wait, starting at 1 minute and growing to
1 day.

---

## iPhone and iPad: no app can be deleted

1. On the iPhone: **Settings → Screen Time**. Turn it on as your own iPhone.
2. **Content & Privacy Restrictions** → on.
   - **App Store Purchases → Deleting Apps → Don't Allow**
   - **App Store, Media, Web & Games → Web Content → Limit Adult Websites**
3. On the Mac: **Lock your phone → Make a passcode**. Then on the iPhone choose **Lock
   Screen Time Settings** and type the passcode the Mac shows.
4. When the iPhone asks for an Apple Account to recover the passcode, tap **Cancel**.
   This step matters: without it, you could reset the passcode yourself.
5. On the Mac: **I typed it — seal it**. The Mac shows it again only after the wait.

Now no app can be deleted and Screen Time can't be turned off without the passcode.
To undo it: **Get the passcode back** on the Mac, wait, then type the passcode on the iPhone.

The passcode is kept in the Mac's Keychain like the Android key, with the same limit.

Not checked on a real iPhone yet: the exact Settings names and the Cancel step. They
change between iOS versions.

---

## Keep the key safe on the Mac

The key is kept in this Mac account's Keychain. **Anyone who knows this Mac account's
password can read it**, whether the account is an admin or not. For the lock to really hold:
- Let someone you trust set this Mac account's password, or keep the Mac with them.
- Planned, not built: moving the key into the protected store that Unlure's Mac filter
  already uses, where the daily account can't read it.

## Lost the Mac?

**Android:** right after "Lock this phone", the Mac shows a **recovery code** (16 letters,
like `KSC4-JQ26-SPN6-5E6T`). You can see it again later under "Locked by this Mac" →
Show recovery code. Write it down or give it to someone you trust.

If the Mac is lost or broken, open Unlure on the phone → the unlock page → **Lost your Mac?**,
type the code and tap **Start the wait**. The phone counts the same wait you chose when
locking (its date and time are locked and set by the network while the Mac holds it). When
the wait ends, tap **Unlock** within two days; after that the recovery starts over.

The code never skips the wait. It can't make Mac answers, so it's no use on another Mac.
You can stop a running recovery on the phone at any time.

Without the code, the only way out on Android is erasing the phone from recovery mode.

**iPhone:** there's no recovery code. Nothing on an iPhone can count a wait for a Screen
Time passcode, so the only way out is erasing it from Settings (that needs the iPhone's own
passcode) or restoring it with a computer.
