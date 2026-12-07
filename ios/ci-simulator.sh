#!/usr/bin/env bash
# Unlure's iPhone app on a cloud simulator: the UnrotMobile tests, then screenshots of the setup
# and the four tabs. Everything lands in ios/build-ci/: tests.log and screens/*.png.
# Screen Time, app picking and shields do not work in any simulator; those need a real iPhone.
set -uo pipefail
cd "$(dirname "$0")/.."
OUT=ios/build-ci
rm -rf "$OUT" && mkdir -p "$OUT/screens"
DERIVED="${RUNNER_TEMP:-/tmp}/unlure-ios"
BUNDLE=app.unrot.mobile

UDID="$(xcrun simctl list devices available -j | python3 -c '
import json, sys
devices = [d for group in json.load(sys.stdin)["devices"].values() for d in group
           if d.get("isAvailable") and d["name"].startswith("iPhone")]
if not devices: raise SystemExit("No available iPhone simulator")
devices.sort(key=lambda d: (d["state"] != "Booted", "Pro" not in d["name"]))
print(devices[0]["udid"])
')" || exit 1
echo "simulator: $UDID"
DEST="platform=iOS Simulator,id=$UDID"
FLAGS=(-project ios/UnrotMobile.xcodeproj -scheme UnrotMobile -configuration Debug -destination "$DEST"
       -derivedDataPath "$DERIVED" CODE_SIGNING_ALLOWED=NO HISN_PYTHON="$(command -v python3)")

# 1. Build, then drop the two shield extensions from the test copy: some simulator runtimes
#    refuse their extension point and will not install the app (same as test.sh's Hisn suite).
xcodebuild build-for-testing "${FLAGS[@]}" > "$OUT/build.log" 2>&1 || { tail -80 "$OUT/build.log"; exit 1; }
APP="$DERIVED/Build/Products/Debug-iphonesimulator/UnrotMobile.app"
rm -rf "$APP/PlugIns/HisnShieldConfig.appex" "$APP/PlugIns/HisnShieldAction.appex"

# A cold simulator can make the test runner hang before it connects, so boot it first and
# give it one more try if the runner never connected (a real test failure is not retried).
xcrun simctl boot "$UDID" 2>/dev/null; xcrun simctl bootstatus "$UDID" -b >/dev/null
for try in 1 2; do
    xcodebuild test-without-building "${FLAGS[@]}" > "$OUT/tests.log" 2>&1
    status=$?
    grep -E "Test Suite .* (passed|failed)|error:|Executed|hung" "$OUT/tests.log" | tail -40
    [ $status -eq 0 ] || ! grep -q "hung before establishing connection" "$OUT/tests.log" && break
    echo "test runner never connected; trying once more"
done

# 2. Screenshots. A failed shot never fails the run; the tests above do.
xcrun simctl install "$UDID" "$APP"
shot() {  # name, then launch arguments
    local name="$1"; shift
    xcrun simctl terminate "$UDID" "$BUNDLE" >/dev/null 2>&1
    xcrun simctl launch "$UDID" "$BUNDLE" "$@" >/dev/null && sleep 5 &&
        xcrun simctl io "$UDID" screenshot "$OUT/screens/$name.png" >/dev/null 2>&1 || echo "shot $name failed"
}
for step in hello cost try firstDay; do shot "setup-$step" -unrot-fresh -unrot-ob-picked -unrot-ob-step "$step"; done
shot setup-plus -unrot-fresh -unrot-ob-picked -unrot-ob-plus
for tab in home progress protect you; do shot "tab-$tab" -unrot-demo day -unrot-tab "$tab"; done
echo "screenshots: $(ls "$OUT/screens" | wc -l)"
exit $status
