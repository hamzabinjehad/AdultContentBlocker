#!/bin/bash
#
# Install the native-messaging host manifest for the Hisn browser extension.
#
# Without this file the extension's `sendNativeMessage` call fails on every
# heartbeat. That is not a quiet degradation: `handleNativeLoss` in
# background.js reads sustained silence during an active lock as tampering and
# fails closed to strict mode. So a missing manifest does not look like a broken
# link — it looks like the extension blocking everything, for a reason nothing
# in the UI explains.
#
#   sudo ./install_native_host.sh                     # every id in the app's Info.plist
#   sudo ./install_native_host.sh --extension-id <id> [--extension-id <id> ...]
#   ./install_native_host.sh --user --print-targets  # read-only inventory
#
# Every manifest must admit EVERY Hisn extension id (Hisn and Unrot, plus any
# store ids). A browser loads exactly one manifest — the first that exists —
# and refuses an extension that manifest does not list, so one missing id cuts
# that extension off from the app. With no --extension-id, the ids are read
# from HisnExtensionIDs in the app at --app-path.
#
# System scope (the default) writes to /Library, which needs administrator
# rights to install *and to remove*. That is the point: under the setup this
# product is built around — the person on a standard account, a second person
# holding the admin password — the user cannot delete the manifest to cut the
# extension off from the lock clock. Use --user only for development.

set -euo pipefail

APP_PATH="/Applications/Hisn.app"
EXTENSION_IDS=()
SCOPE="system"
PRINT_MANIFEST=0
PRINT_TARGETS=0

while [[ $# -gt 0 ]]; do
    case "$1" in
        --app-path|--extension-id)
            if [[ $# -lt 2 || "$2" == --* || -z "$2" ]]; then
                echo "error: $1 requires a value" >&2
                exit 2
            fi
            if [[ "$1" == --app-path ]]; then APP_PATH="$2";
            else EXTENSION_IDS+=("$2"); fi   # repeatable: unpacked + store
            shift 2 ;;
        --user)         SCOPE="user"; shift ;;
        --print-manifest) PRINT_MANIFEST=1; shift ;;
        --print-targets) PRINT_TARGETS=1; shift ;;
        -h|--help)      sed -n '2,27p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *)              echo "unknown argument: $1" >&2; exit 2 ;;
    esac
done

if [[ "$APP_PATH" != /* ]]; then
    echo "error: --app-path must be an absolute path" >&2
    exit 2
fi

# No ids given: admit exactly what the app admits, so the admin-owned link
# can never lag behind Info.plist (the failure that cut Unrot off).
if [[ ${#EXTENSION_IDS[@]} -eq 0 && "$PRINT_TARGETS" -eq 0 ]]; then
    INFO="$APP_PATH/Contents/Info.plist"
    INDEX=0
    while ID=$(/usr/libexec/PlistBuddy -c "Print :HisnExtensionIDs:$INDEX" "$INFO" 2>/dev/null); do
        EXTENSION_IDS+=("$ID")
        INDEX=$((INDEX + 1))
    done
    if [[ ${#EXTENSION_IDS[@]} -eq 0 ]]; then
        echo "error: no --extension-id given and no HisnExtensionIDs in $INFO" >&2
        exit 2
    fi
fi
# macOS's Bash 3 treats an empty array expansion as unset under nounset.
# Inventory-only mode intentionally has no extension IDs.
if [[ ${#EXTENSION_IDS[@]} -gt 0 ]]; then
    for id in "${EXTENSION_IDS[@]}"; do
        [[ "$id" =~ ^[a-p]{32}$ ]] || { echo "error: not an extension id: $id" >&2; exit 2; }
    done
fi

BRIDGE="$APP_PATH/Contents/MacOS/HisnBridge"
if [[ ! -x "$BRIDGE" && "$PRINT_TARGETS" -eq 0 ]]; then
    echo "error: no bridge executable at $BRIDGE" >&2
    echo "       build the app first, or pass --app-path" >&2
    exit 1
fi

# Configured native-host destinations, not a claim that all Chromium forks
# support Hisn or accept managed force-installation. This list mirrors
# NATIVE_LINKED_BROWSER_IDS in profile/make_profile.py. These must stay
# identical to NativeMessagingInstaller.browsers — a test asserts every
# systemHostDirs/userHostDirs entry appears here and nothing else does
# (testSystemPathsMatchTheShellInstaller, testUserPathsMatchTheShellInstaller).
#
# System scope: Chromium has no per-product system folder. Google-branded
# builds read /Library/Google/Chrome, every other build reads
# /Library/Application Support/Chromium unless the fork patches it
# (chrome/common/chrome_paths.cc). So:
#   Chrome + its channels, Brave (all channels)   -> /Library/Google/Chrome
#   Edge (all channels)                           -> /Library/Microsoft/Edge
#   Chromium; Helium (then /Library/Google/Chrome) -> .../Chromium
#   Vivaldi, Opera, Arc: their product folder — unverified (closed source).
# User scope: the browser's data folder, except Brave, which reads Chrome's.
if [[ "$SCOPE" == "system" ]]; then
    TARGETS=(
        "/Library/Google/Chrome/NativeMessagingHosts"
        "/Library/Microsoft/Edge/NativeMessagingHosts"
        "/Library/Application Support/Vivaldi/NativeMessagingHosts"
        "/Library/Application Support/com.operasoftware.Opera/NativeMessagingHosts"
        "/Library/Application Support/Arc/User Data/NativeMessagingHosts"
        "/Library/Application Support/Chromium/NativeMessagingHosts"
    )
    # Written by earlier versions of this script; no browser reads them
    # (Brave reads /Library/Google/Chrome, Helium the Chromium folder). Only
    # our own host file is removed, never the folder or anything else in it.
    OBSOLETE=(
        "/Library/Application Support/BraveSoftware/Brave-Browser/NativeMessagingHosts"
        "/Library/Application Support/net.imput.helium/NativeMessagingHosts"
    )
else
    TARGETS=(
        "$HOME/Library/Application Support/Google/Chrome/NativeMessagingHosts"
        "$HOME/Library/Application Support/Google/Chrome Beta/NativeMessagingHosts"
        "$HOME/Library/Application Support/Google/Chrome Dev/NativeMessagingHosts"
        "$HOME/Library/Application Support/Google/Chrome Canary/NativeMessagingHosts"
        "$HOME/Library/Application Support/Microsoft Edge/NativeMessagingHosts"
        "$HOME/Library/Application Support/Microsoft Edge Beta/NativeMessagingHosts"
        "$HOME/Library/Application Support/Microsoft Edge Dev/NativeMessagingHosts"
        "$HOME/Library/Application Support/Microsoft Edge Canary/NativeMessagingHosts"
        "$HOME/Library/Application Support/Vivaldi/NativeMessagingHosts"
        "$HOME/Library/Application Support/com.operasoftware.Opera/NativeMessagingHosts"
        "$HOME/Library/Application Support/Arc/User Data/NativeMessagingHosts"
        "$HOME/Library/Application Support/Chromium/NativeMessagingHosts"
        "$HOME/Library/Application Support/net.imput.helium/NativeMessagingHosts"
    )
    OBSOLETE=()
fi

# Read-only destination inventory for setup planning and regression tests.
# Chrome's release channels intentionally share one system target above.
if [[ "$PRINT_TARGETS" -eq 1 ]]; then
    printf '%s\n' "${TARGETS[@]}"
    exit 0
fi

# `allowed_origins` is the whole access-control story for a native messaging
# host: any extension listed here can talk to this process. Specific ids only —
# a wildcard would let any installed extension read the lock state.
if [[ "$SCOPE" == system && "$EUID" -ne 0 && "$PRINT_MANIFEST" -eq 0 ]]; then
    echo "error: system installation needs administrator privileges (run with sudo)" >&2
    exit 1
fi
MANIFEST_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hisn-native-host.XXXXXX")
PENDING=""
trap 'rm -rf "$MANIFEST_DIR"; if [ -n "$PENDING" ]; then rm -f "$PENDING"; fi' EXIT
MANIFEST="$MANIFEST_DIR/host.plist"
# Use the system's structured serializer so quotes and backslashes in an app
# path cannot corrupt JSON. No Python installation is required on the user's Mac.
plutil -create xml1 "$MANIFEST"
plutil -insert name -string app.hisn.bridge "$MANIFEST"
plutil -insert description -string 'Hisn lock-state bridge' "$MANIFEST"
plutil -insert path -string "$BRIDGE" "$MANIFEST"
plutil -insert type -string stdio "$MANIFEST"
plutil -insert allowed_origins -array "$MANIFEST"
INDEX=0
for id in "${EXTENSION_IDS[@]}"; do
    plutil -insert "allowed_origins.$INDEX" -string "chrome-extension://$id/" "$MANIFEST"
    INDEX=$((INDEX + 1))
done
plutil -convert json "$MANIFEST"
if [ "$PRINT_MANIFEST" -eq 1 ]; then
    cat "$MANIFEST"
    exit
fi

for dir in "${TARGETS[@]}"; do
    if [ "$SCOPE" = system ]; then install -d -m 755 "$dir"; else mkdir -p "$dir"; fi
    PENDING=$(mktemp "$dir/.hisn-host.XXXXXX")
    install -m 644 "$MANIFEST" "$PENDING"
    mv -f "$PENDING" "$dir/app.hisn.bridge.json"
    PENDING=""
    echo "installed $dir/app.hisn.bridge.json"
done

if [[ ${#OBSOLETE[@]} -gt 0 ]]; then
    for dir in "${OBSOLETE[@]}"; do
        if [ -f "$dir/app.hisn.bridge.json" ]; then
            rm -f "$dir/app.hisn.bridge.json"
            echo "removed unused $dir/app.hisn.bridge.json"
        fi
    done
fi

echo
echo "Restart the browser, then confirm the link is up: the extension's popup"
echo "should report the app connection. Registration is not proof that every"
echo "profile, private window or browser policy is protected."
