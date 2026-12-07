#!/usr/bin/env bash
# Unlure (the general edition) on a cloud emulator: every screen test in androidTest/.../nativeshell,
# then a screenshot of every screen and the whole setup walk. Everything lands in android/build-ci/
# for the workflow to keep: tests.txt, shots.txt, screens/ and logcat.txt.
# Expects the general debug APK and its test APK, built with -PhisnUiTests=true, and one device.
set -uo pipefail
cd "$(dirname "$0")"
OUT=build-ci
rm -rf "$OUT" && mkdir -p "$OUT"
PKG=app.unlure.android
RUNNER="$PKG.test/androidx.test.runner.AndroidJUnitRunner"
SHOTS=app.hisn.android.nativeshell

adb install -r app/build/outputs/apk/general/debug/app-general-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/general/debug/app-general-debug-androidTest.apk

# 1. The tests, from a fresh state so "no rules yet" and "nothing running" hold.
adb shell pm clear "$PKG" >/dev/null
adb shell am instrument -w -e package "$SHOTS" "$RUNNER" | tee "$OUT/tests.txt"
grep -q "^OK (" "$OUT/tests.txt"
status=$?

# 2. Screenshots. A failed shot never fails the run; the test result above does.
adb shell pm clear "$PKG" >/dev/null
adb shell am instrument -w -e shots 1 -e walk 1 \
    -e class "$SHOTS.UnrotScreenShots,$SHOTS.UnlureMockShots,$SHOTS.UnrotProgressShots,$SHOTS.UnrotOnboardingShots" \
    "$RUNNER" > "$OUT/shots.txt" 2>&1 || true
adb pull "/sdcard/Android/data/$PKG/files" "$OUT/screens" >/dev/null 2>&1 || true
echo "screenshots: $(find "$OUT/screens" -name '*.png' 2>/dev/null | wc -l)"

adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
exit $status
