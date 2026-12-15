#!/usr/bin/env bash
# Exercise the CI runner in isolation. No Android SDK, phone or emulator is required.
set -euo pipefail
cd "$(dirname "$0")"
dir=$(mktemp -d "${TMPDIR:-/tmp}/unlure-adb.XXXXXX")
dir=$(cd "$dir" && pwd)
trap 'rm -rf "$dir"' EXIT
cp ci-emulator.sh "$dir"
cd "$dir"
mkdir -p app/src/androidTest/java/app/hisn/android/nativeshell
touch app/src/androidTest/java/app/hisn/android/nativeshell/ExampleTest.kt
cat > adb <<'FAKE'
#!/bin/bash
echo "${ANDROID_SERIAL:-none} $*" >> calls
case "$*" in
devices) printf '%b\n' "$DEVICES";;
"shell getprop sys.boot_completed") echo 1;;
"shell getprop ro.kernel.qemu") echo "$QEMU";;
"shell getprop ro.boot.qemu") echo "$BOOT";;
"shell pm clear "*) exit "$RESET";;
"shell am instrument "*) echo 'OK (1 test)';;
esac
FAKE
# CI uses GNU timeout. Stub it too so these checks can run on a Mac.
cat > timeout <<'FAKE'
#!/bin/bash
shift
exec "$@"
FAKE
chmod +x adb timeout
export PATH="$dir:$PATH"
check() {
    export ANDROID_SERIAL="$1" DEVICES="$2" QEMU="$3" BOOT="$4" RESET="$5"
    : >calls
    result=0
    bash ci-emulator.sh >output 2>&1 || result=$?
    [[ "$result" == "$6" ]] || { echo "Unexpected status $result for $8"; cat output; exit 1; }
    if [[ -z "$7" ]]; then
        ! grep -Eq 'install|pm clear|instrument' calls || exit 1
    else
        if grep -vE "^(none devices|$7 )" calls; then exit 1; fi
        grep -q 'pm clear' calls
        if [[ "$RESET" != 0 ]]; then
            ! grep -q instrument calls || exit 1
        else
            grep -q instrument calls
        fi
    fi
    echo "passed $8"
}
both='samsung device\nemulator-5554 device'
check '' 'samsung device' 1 1 0 1 '' phone
check samsung "$both" 1 1 0 1 '' explicit-phone
check '' 'emulator-5554 offline' 1 1 0 1 '' offline
check '' 'emulator-5554 device\nemulator-5556 device' 1 1 0 1 '' ambiguous
check '' "$both" 0 0 0 1 '' unverified
check '' "$both" 1 0 0 0 emulator-5554 mixed
check emulator-5556 '' 0 1 0 0 emulator-5556 boot-property
check '' "$both" 1 1 1 1 emulator-5554 failed-reset
