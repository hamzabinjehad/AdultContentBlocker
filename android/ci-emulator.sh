#!/usr/bin/env bash
# Unlure (the general edition) on a cloud emulator: every screen test in androidTest/.../nativeshell,
# one class at a time, then a screenshot of every screen and the whole setup walk. Everything lands
# in android/build-ci/ for the workflow to keep: tests.txt, shots.txt, screens/ and logcat.txt.
# Expects the general debug APK and its test APK, built with -PhisnUiTests=true, and a disposable Android emulator.
# Every adb call has a time limit: a cloud emulator can drop offline, and adb then waits forever.
set -uo pipefail
cd "$(dirname "$0")"
OUT=build-ci
# pm clear destroys app data. Pin every adb command to one emulator, even if a phone connects later.
if [[ -z "${ANDROID_SERIAL:-}" ]]; then
    ANDROID_SERIAL=$(timeout 30 adb devices | awk '$1 ~ /^emulator-[0-9]+$/ && $2 == "device" {print $1}') || exit 1
fi
if [[ ! "$ANDROID_SERIAL" =~ ^emulator-[0-9]+$ ]]; then
    echo "Select one Android emulator with ANDROID_SERIAL=emulator-PORT." >&2
    exit 1
fi
export ANDROID_SERIAL
PKG=app.unlureAddiction.android
RUNNER="$PKG.test/app.hisn.android.UiTestRunner"
NS=app.hisn.android.nativeshell
TESTS=app/src/androidTest/java/app/hisn/android/nativeshell

ready() {  # wait only for the selected emulator
    timeout 120 adb wait-for-device || return 1
    timeout 180 bash -c 'until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 3; done'
}
instrument() {  # limit, then am instrument arguments
    local limit="$1"; shift
    ready && timeout "$limit" adb shell am instrument -w "$@" "$RUNNER"
}

ready || { echo "emulator never came up"; exit 1; }
if [[ "$(timeout 15 adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 &&
      "$(timeout 15 adb shell getprop ro.boot.qemu | tr -d '\r')" != 1 ]]; then
    echo "Cannot verify $ANDROID_SERIAL as an emulator. Stopping before installation." >&2
    exit 1
fi
rm -rf "$OUT" && mkdir -p "$OUT" || exit 1
timeout 300 adb install -r app/build/outputs/apk/general/debug/app-general-debug.apk || exit 1
timeout 300 adb install -r -t app/build/outputs/apk/androidTest/general/debug/app-general-debug-androidTest.apk || exit 1

# 1. The tests, one class at a time from a fresh state, so one crash costs one class, not the run.
status=0
for file in "$TESTS"/*Test.kt; do
    cls="$NS.$(basename "$file" .kt)"
    timeout 60 adb shell pm clear "$PKG" >/dev/null || { echo "Reset failed for $cls"; exit 1; }
    result="$(instrument 900 -e class "$cls" 2>&1)"
    echo "$result" >> "$OUT/tests.txt"
    if echo "$result" | grep -q "^OK ("; then echo "pass  $cls"; else echo "FAIL  $cls"; status=1; fi
done

# 2. Screenshots. A failed shot never fails the run; the tests above do.
timeout 60 adb shell pm clear "$PKG" >/dev/null || exit 1
instrument 1200 -e shots 1 -e walk 1 \
    -e class "$NS.UnrotScreenShots,$NS.UnlureMockShots,$NS.UnrotProgressShots,$NS.UnrotOnboardingShots" \
    > "$OUT/shots.txt" 2>&1 || true
ready && timeout 300 adb pull "/sdcard/Android/data/$PKG/files" "$OUT/screens" >/dev/null 2>&1
echo "screenshots: $(find "$OUT/screens" -name '*.png' 2>/dev/null | wc -l)"

timeout 60 adb logcat -d > "$OUT/logcat.txt" 2>/dev/null
exit $status
