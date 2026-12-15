#!/usr/bin/env bash
# Screenshots of the Android hard paywall (debug build, demo store) on the attached device.
# Every design arm, then the win-back banner and the gift screen, into design/build-shots-2026-12-10/.
set -uo pipefail
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
PKG=app.unlureAddiction.android
ACT="$PKG/.ShellActivity"
OUT="/Users/x/Desktop/GitHub/AdultContentBlocker/design/build-shots-2026-12-10"
mkdir -p "$OUT"

shot() { # name paywall-extra settle-seconds
    "$ADB" shell am force-stop "$PKG"
    "$ADB" shell am start -n "$ACT" --es paywall "$2" >/dev/null 2>&1
    sleep "$3"
    "$ADB" exec-out screencap -p > "$OUT/$1.png" 2>/dev/null
    echo "$1: $(stat -f%z "$OUT/$1.png" 2>/dev/null || echo 0) bytes"
}

# The gate is hard: a fresh, unpaid phone shows the arm's paywall with no free exit.
for d in A B C D E; do
    shot "android-hard-$d" "$d,ym,store,demo" 6
done

# The win-back banner on the lock screen, then one tap into the gift screen.
shot "android-winback-banner" "E,ym,nocard,demo,giftpage" 6
"$ADB" shell input tap 540 220 >/dev/null 2>&1
sleep 3
"$ADB" exec-out screencap -p > "$OUT/android-winback-gift.png" 2>/dev/null
echo "android-winback-gift: $(stat -f%z "$OUT/android-winback-gift.png" 2>/dev/null || echo 0) bytes"
"$ADB" shell am force-stop "$PKG"
