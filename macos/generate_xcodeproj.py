#!/usr/bin/env python3
"""
Generate Hisn.xcodeproj.

The project is generated rather than hand-maintained because three of the four
targets share the same source files — `BlocklistStore`, `LockStore` and
`PartnerService` are compiled into the app, the network extension and the
native-messaging bridge alike. In a hand-edited project that sharing is invisible
and easy to break: add a file to the app, forget to tick it for the extension,
and the extension silently keeps compiling against a stale view of the lock.
Here the membership is one list, in one place, checked at generation time.

    python3 generate_xcodeproj.py

Object ids are derived from a hash of the object's role, so regenerating an
unchanged tree produces a byte-identical file and the diff stays readable.
"""

from __future__ import annotations

import hashlib
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).parent
PROJECT = ROOT / "Hisn.xcodeproj"

DEPLOYMENT_TARGET = "12.0"
SWIFT_VERSION = "5.0"

APP = "Hisn"
FILTER = "HisnFilter"
BRIDGE = "HisnBridge"
SAFARI = "HisnSafariExtension"
RELAUNCH = "HisnRelaunch"
TESTS = "HisnTests"

APP_BUNDLE_ID = "app.hisn.Hisn"
# The system extension's identifier must be prefixed by the app's, and must
# match `FilterController.extensionIdentifier` exactly — a mismatch fails at
# activation time with an error that does not name the cause.
FILTER_BUNDLE_ID = "app.hisn.Hisn.HisnFilter"
SAFARI_BUNDLE_ID = "app.hisn.Hisn.HisnSafari"
# Firm mode's helper. Its LaunchAgent plist is named after this identifier and
# must match `RelaunchFacts.plistName` / `.label`.
RELAUNCH_BUNDLE_ID = "app.hisn.Hisn.relaunch"
RELAUNCH_PLIST = f"{RELAUNCH}/{RELAUNCH_BUNDLE_ID}.plist"
TESTS_BUNDLE_ID = "app.hisn.HisnTests"


def app_edition(root: Path = ROOT) -> str:
    """The product this build is, from `HisnEdition` in Hisn/Info.plist (see
    `MacEdition`). The app reads the same key at run time; the Safari target
    needs it at generation time to stage the matching web extension."""
    import plistlib
    with open(root / "Hisn" / "Info.plist", "rb") as handle:
        edition = plistlib.load(handle).get("HisnEdition", "hisn")
    if edition not in ("hisn", "unrot"):
        raise SystemExit(f"unknown HisnEdition in Hisn/Info.plist: {edition!r}")
    return edition


# Hisn's Safari carries the scanner alone. Unlure's carries the scanner plus
# Unlure's popup, settings page, closed page and short-video gate: the same
# `--edition unrot` copy the Unlure iPhone app ships (ios/UnrotWebExtension).
# Its background sets UNROT_NO_APP, so it keeps its own rule book in Safari and
# never asks the app, which is right while SafariWebExtensionHandler answers nothing.
SAFARI_EDITION_ARGS = {"hisn": "", "unrot": "--edition unrot "}
SAFARI_DISPLAY_NAMES = {"hisn": "Hisn Safari", "unrot": "Unlure"}

# Sources shared between targets. The app owns them; the other two compile the
# same files rather than linking a framework, which keeps the extension a
# single self-contained bundle with no embedded dylib to sign and load.
SHARED = ["../shared/apple/AdultTldGuard.swift", "Hisn/BlocklistStore.swift", "Hisn/LockStore.swift",
          "../shared/apple/CommitmentPolicy.swift",
          "Hisn/WebProtectionPolicy.swift",
          "Hisn/PartnerService.swift", "Hisn/SiteLists.swift",
          # The keyword layer. `BlocklistStore.hostMatchesTerm` calls into both,
          # so they are shared by the same three targets it is — the app, the
          # network extension and the bridge.
          "../shared/apple/TextNormalizer.swift", "../shared/apple/Punycode.swift",
          # Inspection settings: the app authors them, the bridge
          # reports them, so both targets need the file.
          "Hisn/Inspection.swift",
          # Hand-typed words and blocked apps: the app authors them, the
          # filter enforces both, the bridge reports the words.
          "Hisn/UserBlocks.swift",
          # The filter's root-owned authority, and the XPC channel the app
          # and the bridge reach it through.
          "Hisn/PolicyAuthority.swift", "Hisn/FilterXPC.swift",
          # The lock and availability shims all three targets build against.
          "Hisn/Compatibility.swift"]

APP_SOURCES = SHARED + [
    "../shared/apple/MirroredRuleStore.swift",
    "../shared/apple/ReadinessHistory.swift",
    "Hisn/ContentView.swift",
    # The window's shared palette, type and surfaces.
    "Hisn/HisnTheme.swift",
    # Optional distraction-site chips, shared by first run and Blocking Rules.
    "Hisn/ExtraSites.swift",
    "Hisn/ExtraSitesView.swift",
    "Hisn/BrowserFirstGuide.swift",
    "Hisn/FilterController.swift",
    "Hisn/FilterSetupControl.swift",
    "Hisn/NetworkSetupGuide.swift",
    "Hisn/RouterDiscovery.swift",
    "Hisn/RouterSetupAssistant.swift",
    "Hisn/RouterGuideCatalog.swift",
    "Hisn/RouterIdentityView.swift",
    "Hisn/NetworkDNSProbe.swift",
    "Hisn/NetworkDNSProbeView.swift",
    "Hisn/HisnApp.swift",
    # The macOS 12 spellings of macOS 13 SwiftUI controls.
    "Hisn/CompatibilityUI.swift",
    "Hisn/ListUpdater.swift",
    # Read-only "would this be blocked?" explanation for the address checker.
    "Hisn/SiteChecker.swift",
    "Hisn/LockManager.swift",
    "Hisn/NativeMessagingInstaller.swift",
    "Hisn/ProtectionStatus.swift",
    # Private-window evidence, the narrow profile, and its consent sheet.
    "Hisn/PrivateBrowsing.swift",
    "Hisn/ManagedMode.swift",
    "Hisn/MDMEnrollmentView.swift",
    "Hisn/PrivateBrowsingView.swift",
    "Hisn/WelcomeView.swift",
    # During a lock, closes browsers Hisn is not running inside.
    "Hisn/BrowserGuard.swift",
    "Hisn/BrowserProfileEvidence.swift",
    "Hisn/ExtensionPresence.swift",
    # Reconciles the app's mirrors with the filter's root-owned authority.
    "Hisn/FilterSync.swift",
    # The app's own language setting (English / Arabic).
    "Hisn/AppLanguage.swift",
    # The setup steps of docs/SETUP.md, read from this Mac.
    "Hisn/SetupChecklist.swift",
    "Hisn/ProtectedSetup.swift",
    # Who can change protection at the OS level: daily account, visible
    # guardian, root daemon. Read-only evidence, never a self-granted admin.
    "Hisn/MacAuthority.swift",
    # The menu bar icon and menu.
    "Hisn/StatusMenu.swift",
    # The daily lock.
    "Hisn/LockSchedule.swift",
    # The whole screen in gray, on request.
    "Hisn/ScreenGrayscale.swift",
    # A private breathing pause, available from the menu bar and Overview.
    "Hisn/Pause.swift",
    # Unrot's distraction rules: limits, waits, schedules, Focus, feeds only,
    # strictness and the usage ledger. Pure decisions; enforcers ask them.
    "Hisn/DistractionRules.swift",
    # The saved rule book, and the app watcher with its wait / closed panel.
    "Hisn/DistractionStore.swift",
    "Hisn/DistractionBridge.swift",
    "Hisn/DistractionEnforcer.swift",
    # The Limits and Focus page: rule list, inspector, templates, Focus.
    "Hisn/DistractionRulesView.swift",
    # Unrot's first page: the sprout under glass, today, what is running.
    "Hisn/UnrotToday.swift",
    # Unrot's one page (Now / Later / Ideas), the sidebar glass and New rule pill.
    "Hisn/UnrotHome.swift",
    # Lock your phone: Android device owner over USB, iPhone Screen Time passcode kept here.
    "Hisn/PhoneLock.swift",
    "Hisn/PhoneLockView.swift",
    # Unlure in Safari: the Shield page's row and sheet for the Safari web extension.
    "Hisn/UnrotSafari.swift",
    # Progress: the week against your own before, the garden, today's hours.
    "Hisn/UnrotProgress.swift",
    "Hisn/UnrotBreathe.swift",
    "Hisn/UnrotBlockLists.swift",
    "Hisn/UnrotMenuPanel.swift",
    "Hisn/UnrotWelcome.swift",
    "Hisn/UnrotIntents.swift",
    # Firm mode: no Quit, the relaunch helper's registration, the Dock icon,
    # and the honest way out. `RelaunchPolicy` is shared with the helper.
    "Hisn/RelaunchPolicy.swift",
    "Hisn/FirmMode.swift",
    "Hisn/FirmModeView.swift",
]

# Every string the app shows, in English and Arabic. A String Catalog: Xcode
# compiles it into en.lproj / ar.lproj at build time, plural forms included.
# `macos/check_localization.py` fails the tests when a string has no Arabic.
APP_RESOURCES = ["Hisn/Localizable.xcstrings", "Hisn/Assets.xcassets", "Hisn/AppIcon.icon",
                 "Hisn/Notices.txt",
                 # The signed core seed lets the address checker answer on a
                 # fresh install, before the first list download. The same
                 # verification path is used, so a bundled list buys no trust.
                 "../seed/manifest.json", "../seed/manifest.json.sig",
                 "../seed/domains_core.txt", "../seed/terms.json"]
FILTER_SOURCES = SHARED + ["HisnFilter/FilterDataProvider.swift",
                           "HisnFilter/FilterXPCService.swift",
                           "HisnFilter/main.swift"]
# The bridge records which browser's extension checked in, for the guard.
BRIDGE_SOURCES = SHARED + ["HisnBridge/main.swift", "Hisn/ExtensionPresence.swift",
                           # Page decisions for the extensions, and their reports.
                           "Hisn/DistractionRules.swift", "Hisn/DistractionStore.swift",
                           "Hisn/DistractionBridge.swift"]
# Firm mode's helper: a login agent inside the app that opens it again after a
# force-quit. Foundation and AppKit only; the decision is `RelaunchPolicy`.
RELAUNCH_SOURCES = ["Hisn/RelaunchPolicy.swift", "HisnRelaunch/main.swift"]
# Safari Web Extension target: the handler is native; the scanner itself is
# staged from the shared extension by a build phase.
SAFARI_SOURCES = ["HisnSafariExtension/SafariWebExtensionHandler.swift"]
TEST_SOURCES = ["HisnTests/BlocklistStoreTests.swift",
                "HisnTests/PhoneLockTests.swift",
                "HisnTests/PhoneLockShots.swift",
                "HisnTests/KeywordLayerTests.swift",
                "HisnTests/SelfReleaseTests.swift",
                "HisnTests/InspectionTests.swift",
                "HisnTests/PolicyContractTests.swift",
                "HisnTests/ProtectionStatusTests.swift",
                "HisnTests/TestNamespace.swift",
                "HisnTests/BrowserGuardTests.swift",
                "HisnTests/PolicyAuthorityTests.swift",
                "HisnTests/CompatibilityTests.swift",
                # The menu bar menu's rows, now that it is not a SwiftUI view.
                "HisnTests/StatusMenuTests.swift",
                "HisnTests/PartnerTests.swift",
                "HisnTests/AuditRegressionTests.swift",
                "HisnTests/LocalizationTests.swift",
                "HisnTests/SetupChecklistTests.swift",
                "HisnTests/ProtectedSetupTests.swift",
                "HisnTests/MacAuthorityTests.swift",
                "HisnTests/LockScheduleTests.swift",
                "HisnTests/ScreenGrayscaleTests.swift",
                "HisnTests/FilterActivationTests.swift",
                "HisnTests/OnboardingTests.swift",
                "HisnTests/ExtraSitesTests.swift",
                "HisnTests/NetworkDNSProbeTests.swift",
                "HisnTests/PauseTests.swift",
                "HisnTests/DistractionRulesTests.swift",
                "HisnTests/DistractionStoreTests.swift",
                "HisnTests/DistractionPanelTests.swift",
                "HisnTests/PrivateBrowsingTests.swift",
                "HisnTests/ManagedModeTests.swift",
                "HisnTests/SiteCheckerTests.swift",
                "HisnTests/ListUpdaterTests.swift",
                # Layout captures for the Mac UI pass (not pixel assertions).
                "HisnTests/MacUIRefreshTests.swift",
                "HisnTests/FirmModeTests.swift",
                "../shared/tests/MirroredRuleStoreTests.swift"]

# The signed seed list, bundled into the extension so a machine that has never
# completed a list update still enforces something. Verified on the same path as
# a downloaded list — being bundled buys it no trust.
FILTER_RESOURCES = ["../seed/manifest.json", "../seed/manifest.json.sig",
                    "../seed/domains_core.txt", "../seed/terms.json"]

# The shared fixture tables the Swift, Python and JavaScript suites all assert.
# Bundled into the test target so `KeywordLayerTests` reads the same bytes
# `test_terms.py` does — a copy would drift and the drift is exactly what these
# tests exist to catch.
TEST_RESOURCES = ["../blocklist/terms/normalize_cases.json",
                  "../blocklist/terms/host_cases.json",
                  "../blocklist/terms/policy_cases.json",
                  # Read for its BRIDGE_FIELDS: the keys the extension takes
                  # from the bridge. Bundled rather than read from the source
                  # tree, which sits in ~/Documents — a TCC-protected folder
                  # the test host would stop and prompt to read.
                  "../extension/lib/policy.js",
                  # The shell installer's paths must match the app's —
                  # cross-checked from the test bundle for the same reason.
                  "install_native_host.sh"]

ALL_FILES = sorted(set(APP_SOURCES + FILTER_SOURCES + BRIDGE_SOURCES + SAFARI_SOURCES
                      + RELAUNCH_SOURCES + TEST_SOURCES) | {
    "Hisn/Info.plist", "Hisn/Hisn.entitlements",
    "Hisn/Hisn.DeveloperID.entitlements",
    "HisnFilter/Info.plist", "HisnFilter/HisnFilter.entitlements",
    "HisnFilter/HisnFilter.DeveloperID.entitlements",
    "HisnBridge/HisnBridge.entitlements",
    "HisnRelaunch/HisnRelaunch.entitlements", RELAUNCH_PLIST,
    "HisnSafariExtension/Info.plist", "HisnSafariExtension/HisnSafariExtension.entitlements",
} | set(APP_RESOURCES)) + FILTER_RESOURCES + TEST_RESOURCES


def oid(*parts: str) -> str:
    """Stable 24-hex-character object id."""
    return hashlib.sha1("::".join(parts).encode()).hexdigest()[:24].upper()


def q(value: str) -> str:
    """Quote a pbxproj scalar when it is not a bare identifier."""
    if value and all(c.isalnum() or c in "_." for c in value):
        return value
    return '"{}"'.format(value.replace("\\", "\\\\").replace('"', '\\"'))


class Project:
    def __init__(self) -> None:
        self.objects: list[str] = []

    def add(self, ident: str, isa: str, body: dict, comment: str = "") -> str:
        lines = [f"\t\t{ident} {('/* ' + comment + ' */') if comment else ''} = {{"]
        lines.append(f"\t\t\tisa = {isa};")
        for key, value in body.items():
            lines.append(f"\t\t\t{key} = {value};")
        lines.append("\t\t};")
        self.objects.append("\n".join(lines))
        return ident

    def render(self, root: str) -> str:
        return (
            "// !$*UTF8*$!\n{\n"
            "\tarchiveVersion = 1;\n"
            "\tclasses = {\n\t};\n"
            "\tobjectVersion = 56;\n"
            "\tobjects = {\n"
            + "\n".join(self.objects)
            + "\n\t};\n"
            f"\trootObject = {root};\n"
            "}\n"
        )


def plist_array(values: list[str]) -> str:
    return "(\n" + "".join(f"\t\t\t\t{q(v)},\n" for v in values) + "\t\t\t)"


def build_settings(pairs: dict) -> str:
    lines = ["{"]
    for key, value in pairs.items():
        lines.append(f"\t\t\t\t{key} = {value};")
    lines.append("\t\t\t}")
    return "\n".join(lines)


def main() -> int:
    p = Project()
    edition = app_edition()

    # Refuse to emit a project referencing files that are not there.
    #
    # Without this the generator happily writes a valid-looking .xcodeproj for
    # sources that do not exist, and the failure only surfaces later as
    # "Build input files cannot be found" — from xcodebuild, on someone else's
    # machine. That is exactly how five of these files (BlocklistStore,
    # LockStore, PartnerService, FilterDataProvider and their tests) once got
    # dropped from git while every local build kept working off the untracked
    # copies still sitting on disk: `git clone && xcodebuild` was broken for
    # anyone else, and nothing on the machine that made the commit could tell.
    missing = [f for f in ALL_FILES if not (ROOT / f).exists()]
    if missing:
        print("error: these sources are listed in this generator but do not "
              "exist on disk:", file=sys.stderr)
        for f in missing:
            print(f"  {f}", file=sys.stderr)
        print("\nEither restore them (check `git status` for untracked or "
              "deleted files) or remove them from the source lists above.",
              file=sys.stderr)
        return 1

    # ---------------------------------------------------------------- files
    file_refs: dict[str, str] = {}
    for path in ALL_FILES:
        kind = {
            ".swift": "sourcecode.swift",
            ".plist": "text.plist.xml",
            ".entitlements": "text.plist.entitlements",
            ".json": "text.json",
            ".sig": "text",
            ".txt": "text",
            ".js": "sourcecode.javascript",
            ".sh": "text.script.sh",
            ".xcstrings": "text.json.xcstrings",
            ".xcassets": "folder.assetcatalog",
            ".icon": "folder.icon",
        }[Path(path).suffix]
        ref = oid("fileref", path)
        file_refs[path] = ref
        p.add(ref, "PBXFileReference", {
            "lastKnownFileType": kind,
            "path": q(Path(path).name),
            "sourceTree": '"<group>"',
        }, Path(path).name)

    products = {
        APP: (oid("product", APP), f"{APP}.app", "wrapper.application"),
        FILTER: (oid("product", FILTER), f"{FILTER}.systemextension",
                 '"wrapper.system-extension"'),
        BRIDGE: (oid("product", BRIDGE), BRIDGE, '"compiled.mach-o.executable"'),
        SAFARI: (oid("product", SAFARI), f"{SAFARI}.appex", "wrapper.cfbundle"),
        RELAUNCH: (oid("product", RELAUNCH), RELAUNCH, '"compiled.mach-o.executable"'),
        TESTS: (oid("product", TESTS), f"{TESTS}.xctest", "wrapper.cfbundle"),
    }
    for name, (ref, filename, kind) in products.items():
        p.add(ref, "PBXFileReference", {
            "explicitFileType": kind,
            "includeInIndex": "0",
            "path": q(filename),
            "sourceTree": "BUILT_PRODUCTS_DIR",
        }, filename)

    # --------------------------------------------------------------- groups
    def group(ident: str, children: list[str], name: str | None,
              path: str | None = None) -> str:
        body = {"children": "(\n" + "".join(
            f"\t\t\t\t{c},\n" for c in children) + "\t\t\t)"}
        if name:
            body["name"] = q(name)
        if path:
            body["path"] = q(path)
        body["sourceTree"] = '"<group>"'
        return p.add(ident, "PBXGroup", body, name or path or "")

    dir_groups = []
    for folder in (APP, FILTER, BRIDGE, SAFARI, RELAUNCH, TESTS):
        members = [file_refs[f] for f in ALL_FILES if f.startswith(folder + "/")]
        dir_groups.append(group(oid("group", folder), members, None, folder))
    dir_groups.append(group(oid("group", "shared-apple"),
                            [file_refs[f] for f in ALL_FILES if f.startswith("../shared/apple/")],
                            "Shared Apple policy", "../shared/apple"))
    dir_groups.append(group(oid("group", "shared-tests"),
                            [file_refs[f] for f in ALL_FILES if f.startswith("../shared/tests/")],
                            "Shared policy tests", "../shared/tests"))
    dir_groups.append(group(oid("group", "seed"),
                            [file_refs[f] for f in FILTER_RESOURCES],
                            "seed", "../seed"))
    # One group per source folder of the fixtures, since a group has one path.
    for folder in sorted({str(Path(f).parent) for f in TEST_RESOURCES}):
        name = "fixtures" if folder == "../blocklist/terms" else f"fixtures ({Path(folder).name})"
        dir_groups.append(group(oid("group", "fixtures", folder) if folder != "../blocklist/terms"
                                else oid("group", "fixtures"),
                                [file_refs[f] for f in TEST_RESOURCES
                                 if str(Path(f).parent) == folder],
                                name, folder))

    products_group = group(oid("group", "Products"),
                           [ref for ref, _, _ in products.values()], "Products")
    main_group = group(oid("group", "main"), dir_groups + [products_group], None)

    # ------------------------------------------------------------- settings
    common = {
        "CLANG_ENABLE_MODULES": "YES",
        "CLANG_ENABLE_OBJC_ARC": "YES",
        "COPY_PHASE_STRIP": "NO",
        "ENABLE_STRICT_OBJC_MSGSEND": "YES",
        "GCC_NO_COMMON_BLOCKS": "YES",
        "MACOSX_DEPLOYMENT_TARGET": DEPLOYMENT_TARGET,
        "SDKROOT": "macosx",
        "SWIFT_VERSION": SWIFT_VERSION,
        "ALWAYS_SEARCH_USER_PATHS": "NO",
        "CLANG_WARN_DOCUMENTATION_COMMENTS": "YES",
        "GCC_WARN_UNDECLARED_SELECTOR": "YES",
        "SWIFT_EMIT_LOC_STRINGS": "YES",
        # Signing is left to the builder. The two entitlements this product
        # cannot work without — content-filter-provider and
        # system-extension.install — are granted per Apple Developer account, so
        # there is no team id worth committing here.
        "CODE_SIGN_STYLE": "Automatic",
        "DEVELOPMENT_TEAM": '""',
    }
    debug = dict(common, **{
        "DEBUG_INFORMATION_FORMAT": "dwarf",
        "ENABLE_TESTABILITY": "YES",
        "GCC_OPTIMIZATION_LEVEL": "0",
        "ONLY_ACTIVE_ARCH": "YES",
        "SWIFT_ACTIVE_COMPILATION_CONDITIONS": "DEBUG",
        "SWIFT_OPTIMIZATION_LEVEL": '"-Onone"',
    })
    release = dict(common, **{
        "DEBUG_INFORMATION_FORMAT": '"dwarf-with-dsym"',
        "ENABLE_NS_ASSERTIONS": "NO",
        "SWIFT_COMPILATION_MODE": "wholemodule",
        "SWIFT_OPTIMIZATION_LEVEL": '"-O"',
    })

    def config_list(owner: str, settings_debug: dict, settings_release: dict) -> str:
        ids = []
        developer_id = dict(settings_release)
        entitlement = developer_id.get("CODE_SIGN_ENTITLEMENTS")
        if entitlement in ("Hisn/Hisn.entitlements", "HisnFilter/HisnFilter.entitlements"):
            developer_id["CODE_SIGN_ENTITLEMENTS"] = entitlement.replace(".entitlements", ".DeveloperID.entitlements")
        if owner == "PBXProject":
            developer_id["CODE_SIGN_IDENTITY"] = q("Developer ID Application")
            developer_id["ONLY_ACTIVE_ARCH"] = "NO"
        for cname, settings in (("Debug", settings_debug), ("Release", settings_release),
                                ("DeveloperID", developer_id)):
            ident = p.add(oid("config", owner, cname), "XCBuildConfiguration", {
                "buildSettings": build_settings(settings),
                "name": cname,
            }, cname)
            ids.append(ident)
        return p.add(oid("configlist", owner), "XCConfigurationList", {
            "buildConfigurations": "(\n" + "".join(f"\t\t\t\t{i},\n" for i in ids) + "\t\t\t)",
            "defaultConfigurationIsVisible": "0",
            "defaultConfigurationName": "Release",
        }, f"Build configuration list for {owner}")

    project_configs = config_list("PBXProject", debug, release)

    app_settings = {
        # Unlure has its own icon (the gold shield); Hisn keeps the fortress shield.
        "ASSETCATALOG_COMPILER_APPICON_NAME": "UnlureIcon" if edition == "unrot" else "AppIcon",
        "CODE_SIGN_ENTITLEMENTS": "Hisn/Hisn.entitlements",
        "CURRENT_PROJECT_VERSION": "36",
        "MARKETING_VERSION": "1.1.19",
        "ENABLE_HARDENED_RUNTIME": "YES",
        "INFOPLIST_FILE": "Hisn/Info.plist",
        "PRODUCT_BUNDLE_IDENTIFIER": APP_BUNDLE_ID,
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "COMBINE_HIDPI_IMAGES": "YES",
        "LD_RUNPATH_SEARCH_PATHS": '(\n\t\t\t\t"$(inherited)",\n\t\t\t\t"@executable_path/../Frameworks",\n\t\t\t)',
        "SWIFT_EMIT_LOC_STRINGS": "YES",
    }
    filter_settings = {
        "CODE_SIGN_ENTITLEMENTS": "HisnFilter/HisnFilter.entitlements",
        "CURRENT_PROJECT_VERSION": "36",
        "MARKETING_VERSION": "1.1.19",
        "ENABLE_HARDENED_RUNTIME": "YES",
        "INFOPLIST_FILE": "HisnFilter/Info.plist",
        "PRODUCT_BUNDLE_IDENTIFIER": FILTER_BUNDLE_ID,
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "SKIP_INSTALL": "YES",
        "LD_RUNPATH_SEARCH_PATHS": '(\n\t\t\t\t"$(inherited)",\n\t\t\t\t"@executable_path/../Frameworks",\n\t\t\t)',
    }
    bridge_settings = {
        "CODE_SIGN_ENTITLEMENTS": "HisnBridge/HisnBridge.entitlements",
        "CURRENT_PROJECT_VERSION": "36",
        "MARKETING_VERSION": "1.1.19",
        "ENABLE_HARDENED_RUNTIME": "YES",
        "GENERATE_INFOPLIST_FILE": "YES",
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "SKIP_INSTALL": "YES",
    }
    relaunch_settings = {
        "CODE_SIGN_ENTITLEMENTS": "HisnRelaunch/HisnRelaunch.entitlements",
        "CURRENT_PROJECT_VERSION": "36",
        "MARKETING_VERSION": "1.1.19",
        "ENABLE_HARDENED_RUNTIME": "YES",
        # A bare executable has no Info.plist file beside it; its identity is
        # this section inside the binary.
        "GENERATE_INFOPLIST_FILE": "YES",
        "CREATE_INFOPLIST_SECTION_IN_BINARY": "YES",
        "PRODUCT_BUNDLE_IDENTIFIER": RELAUNCH_BUNDLE_ID,
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "SKIP_INSTALL": "YES",
    }
    safari_settings = {
        "APPLICATION_EXTENSION_API_ONLY": "YES",
        "CODE_SIGN_ENTITLEMENTS": "HisnSafariExtension/HisnSafariExtension.entitlements",
        "CURRENT_PROJECT_VERSION": "36",
        "MARKETING_VERSION": "1.1.19",
        "ENABLE_HARDENED_RUNTIME": "YES",
        "INFOPLIST_FILE": "HisnSafariExtension/Info.plist",
        "HISN_SAFARI_DISPLAY_NAME": q(SAFARI_DISPLAY_NAMES[edition]),
        "PRODUCT_BUNDLE_IDENTIFIER": SAFARI_BUNDLE_ID,
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "SKIP_INSTALL": "YES",
        "SWIFT_EMIT_LOC_STRINGS": "NO",
    }
    test_settings = {
        "BUNDLE_LOADER": '"$(TEST_HOST)"',
        "GENERATE_INFOPLIST_FILE": "YES",
        "PRODUCT_BUNDLE_IDENTIFIER": TESTS_BUNDLE_ID,
        "PRODUCT_NAME": '"$(TARGET_NAME)"',
        "TEST_HOST": f'"$(BUILT_PRODUCTS_DIR)/{APP}.app/Contents/MacOS/{APP}"',
        "SWIFT_EMIT_LOC_STRINGS": "NO",
    }

    # -------------------------------------------------------------- targets
    def phase_sources(target: str, sources: list[str]) -> str:
        build_files = []
        for src in sources:
            ident = p.add(oid("buildfile", target, src), "PBXBuildFile", {
                "fileRef": file_refs[src],
            }, f"{Path(src).name} in Sources")
            build_files.append(ident)
        return p.add(oid("phase-sources", target), "PBXSourcesBuildPhase", {
            "buildActionMask": "2147483647",
            "files": "(\n" + "".join(f"\t\t\t\t{b},\n" for b in build_files) + "\t\t\t)",
            "runOnlyForDeploymentPostprocessing": "0",
        }, "Sources")

    def phase_frameworks(target: str) -> str:
        # Swift autolinks every framework these sources import, so this phase
        # stays empty on purpose rather than duplicating that list by hand.
        return p.add(oid("phase-frameworks", target), "PBXFrameworksBuildPhase", {
            "buildActionMask": "2147483647",
            "files": "(\n\t\t\t)",
            "runOnlyForDeploymentPostprocessing": "0",
        }, "Frameworks")

    def phase_resources(target: str, resources: list[str] = []) -> str:
        build_files = []
        for res in resources:
            ident = p.add(oid("resource", target, res), "PBXBuildFile", {
                "fileRef": file_refs[res],
            }, f"{Path(res).name} in Resources")
            build_files.append(ident)
        return p.add(oid("phase-resources", target), "PBXResourcesBuildPhase", {
            "buildActionMask": "2147483647",
            "files": "(\n" + "".join(f"\t\t\t\t{b},\n" for b in build_files) + "\t\t\t)",
            "runOnlyForDeploymentPostprocessing": "0",
        }, "Resources")

    def phase_copy(name: str, dst_path: str, subfolder: int,
                   embedded: list[str]) -> str:
        build_files = []
        for target_name in embedded:
            ident = p.add(oid("embed", name, target_name), "PBXBuildFile", {
                "fileRef": products[target_name][0],
                "settings": "{ATTRIBUTES = (RemoveHeadersOnCopy, ); }",
            }, f"{products[target_name][1]} in {name}")
            build_files.append(ident)
        return p.add(oid("phase-copy", name), "PBXCopyFilesBuildPhase", {
            "buildActionMask": "2147483647",
            "dstPath": q(dst_path),
            "dstSubfolderSpec": str(subfolder),
            "files": "(\n" + "".join(f"\t\t\t\t{b},\n" for b in build_files) + "\t\t\t)",
            "name": q(name),
            "runOnlyForDeploymentPostprocessing": "0",
        }, name)

    project_id = oid("project", "root")

    def dependency(target: str, on: str) -> str:
        proxy = p.add(oid("proxy", target, on), "PBXContainerItemProxy", {
            "containerPortal": project_id,
            "proxyType": "1",
            "remoteGlobalIDString": oid("target", on),
            "remoteInfo": q(on),
        }, "PBXContainerItemProxy")
        return p.add(oid("dependency", target, on), "PBXTargetDependency", {
            "target": oid("target", on),
            "targetProxy": proxy,
        }, "PBXTargetDependency")

    def native_target(name: str, product_type: str, sources: list[str],
                      settings: dict, extra_phases: list[str],
                      dependencies: list[str]) -> str:
        phases = [phase_sources(name, sources), phase_frameworks(name)] + extra_phases
        ref, filename, _ = products[name]
        return p.add(oid("target", name), "PBXNativeTarget", {
            "buildConfigurationList": config_list(
                name, dict(debug, **settings), dict(release, **settings)),
            "buildPhases": "(\n" + "".join(f"\t\t\t\t{ph},\n" for ph in phases) + "\t\t\t)",
            "buildRules": "(\n\t\t\t)",
            "dependencies": "(\n" + "".join(
                f"\t\t\t\t{d},\n" for d in dependencies) + "\t\t\t)",
            "name": q(name),
            "productName": q(name),
            "productReference": ref,
            "productType": q(product_type),
        }, name)

    native_target(FILTER, "com.apple.product-type.system-extension",
                  FILTER_SOURCES, filter_settings,
                  [phase_resources(FILTER, FILTER_RESOURCES)], [])
    native_target(BRIDGE, "com.apple.product-type.tool",
                  BRIDGE_SOURCES, bridge_settings, [], [])
    native_target(RELAUNCH, "com.apple.product-type.tool",
                  RELAUNCH_SOURCES, relaunch_settings, [], [])

    # The Safari target's resources are not Xcode file references: the shared
    # scanner is staged only after the signed seed terms and visual assets have
    # been verified, exactly as the iOS web extension does.
    safari_script = ('set -eu\nPYTHON="${HISN_PYTHON:-python3}"\n'
                     '"$PYTHON" "$SRCROOT/../ios/prepare_web_extension.py" '
                     + SAFARI_EDITION_ARGS[edition] +
                     '--output "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"\n')
    safari_phase = p.add(oid("phase-safari-resources", SAFARI), "PBXShellScriptBuildPhase", {
        "name": q("Verify signed terms and stage shared Safari scanner"),
        "buildActionMask": "2147483647",
        "files": "()", "inputPaths": "()", "outputPaths": "()",
        "alwaysOutOfDate": "1", "shellPath": "/bin/sh",
        "shellScript": q(safari_script).replace("\n", "\\n"),
        "runOnlyForDeploymentPostprocessing": "0",
    }, "Stage Safari scanner")
    native_target(SAFARI, "com.apple.product-type.app-extension",
                  SAFARI_SOURCES, safari_settings, [safari_phase], [])

    # A system extension lives in Contents/Library/SystemExtensions inside the
    # app that installs it; the bridge is an executable the browser launches, so
    # it goes next to the app binary in Contents/MacOS.
    #
    # Both use dstSubfolderSpec 1 ("Wrapper") with an explicit dstPath, not the
    # documented-nowhere numeric spec for "Executables" (commonly cited as 6).
    # That value produced an Embed Bridge phase that built cleanly and copied
    # nothing — no Contents/Executables/ directory, no error, no log line — so
    # NativeMessagingInstaller pointed at a path that could never exist. Both
    # phases now use the one form actually verified against a real build.
    embed_sysext = phase_copy("Embed System Extensions",
                              "Contents/Library/SystemExtensions", 1, [FILTER])
    embed_bridge = phase_copy("Embed Bridge", "Contents/MacOS", 1, [BRIDGE])
    embed_safari = phase_copy("Embed Safari Extension",
                              "Contents/PlugIns", 1, [SAFARI])
    # Firm mode's helper beside the app binary, and the agent plist where
    # `SMAppService.agent(plistName:)` looks: Contents/Library/LaunchAgents.
    embed_relaunch = phase_copy("Embed Relaunch Helper", "Contents/MacOS", 1, [RELAUNCH])
    relaunch_plist = p.add(oid("copyfile", "LaunchAgents", RELAUNCH_PLIST), "PBXBuildFile", {
        "fileRef": file_refs[RELAUNCH_PLIST],
    }, f"{Path(RELAUNCH_PLIST).name} in Copy Launch Agent")
    copy_agent = p.add(oid("phase-copy", "Copy Launch Agent"), "PBXCopyFilesBuildPhase", {
        "buildActionMask": "2147483647",
        "dstPath": q("Contents/Library/LaunchAgents"),
        "dstSubfolderSpec": "1",
        "files": f"(\n\t\t\t\t{relaunch_plist},\n\t\t\t)",
        "name": q("Copy Launch Agent"),
        "runOnlyForDeploymentPostprocessing": "0",
    }, "Copy Launch Agent")

    native_target(APP, "com.apple.product-type.application", APP_SOURCES,
                  app_settings,
                  [phase_resources(APP, [r for r in APP_RESOURCES
                                        # Hisn's Icon Composer document would win over the Unlure set.
                                        if not (edition == "unrot" and r == "Hisn/AppIcon.icon")]), embed_sysext, embed_bridge, embed_safari,
                   embed_relaunch, copy_agent],
                  [dependency(APP, FILTER), dependency(APP, BRIDGE), dependency(APP, SAFARI),
                   dependency(APP, RELAUNCH)])
    # The tests get the seed too, so they can assert that the artifacts actually
    # committed to this repo verify against the key actually shipped in the app.
    native_target(TESTS, "com.apple.product-type.bundle.unit-test", TEST_SOURCES,
                  test_settings,
                  [phase_resources(TESTS, FILTER_RESOURCES + TEST_RESOURCES)],
                  [dependency(TESTS, APP)])

    target_ids = [oid("target", n) for n in (APP, FILTER, BRIDGE, SAFARI, RELAUNCH, TESTS)]
    p.add(project_id, "PBXProject", {
        "attributes": "{\n\t\t\t\tBuildIndependentTargetsInParallel = 1;\n"
                      "\t\t\t\tLastSwiftUpdateCheck = 1600;\n"
                      "\t\t\t\tLastUpgradeCheck = 1600;\n"
                      "\t\t\t\tTargetAttributes = {\n"
                      f"\t\t\t\t\t{oid('target', TESTS)} = {{TestTargetID = {oid('target', APP)};}};\n"
                      "\t\t\t\t};\n\t\t\t}",
        "buildConfigurationList": project_configs,
        "compatibilityVersion": q("Xcode 14.0"),
        "developmentRegion": "en",
        "hasScannedForEncodings": "0",
        "knownRegions": "(\n\t\t\t\ten,\n\t\t\t\tar,\n\t\t\t\tBase,\n\t\t\t)",
        "mainGroup": main_group,
        "productRefGroup": products_group,
        "projectDirPath": '""',
        "projectRoot": '""',
        "targets": "(\n" + "".join(f"\t\t\t\t{t},\n" for t in target_ids) + "\t\t\t)",
    }, "Project object")

    # ---------------------------------------------------------------- write
    if PROJECT.exists():
        shutil.rmtree(PROJECT)
    (PROJECT / "xcshareddata" / "xcschemes").mkdir(parents=True)
    (PROJECT / "project.pbxproj").write_text(p.render(project_id), encoding="utf-8")
    (PROJECT / "xcshareddata" / "xcschemes" / f"{APP}.xcscheme").write_text(
        scheme(), encoding="utf-8")

    print(f"wrote {PROJECT.relative_to(ROOT.parent)}")
    print(f"  targets: {APP} (app), {FILTER} (system extension), "
          f"{BRIDGE} (tool), {SAFARI} (Safari web extension), {RELAUNCH} (Firm mode helper), "
          f"{TESTS} (unit tests)")
    return 0


def scheme() -> str:
    """A shared scheme, so `xcodebuild -scheme Hisn` works on a fresh clone."""
    app_id, filter_id = oid("target", APP), oid("target", FILTER)
    tests_id = oid("target", TESTS)
    return f"""<?xml version="1.0" encoding="UTF-8"?>
<Scheme LastUpgradeVersion = "1600" version = "1.7">
   <BuildAction parallelizeBuildables = "YES" buildImplicitDependencies = "YES">
      <BuildActionEntries>
         <BuildActionEntry buildForTesting = "YES" buildForRunning = "YES"
                           buildForProfiling = "YES" buildForArchiving = "YES"
                           buildForAnalyzing = "YES">
            <BuildableReference BuildableIdentifier = "primary"
               BlueprintIdentifier = "{app_id}" BuildableName = "{APP}.app"
               BlueprintName = "{APP}" ReferencedContainer = "container:{APP}.xcodeproj">
            </BuildableReference>
         </BuildActionEntry>
         <BuildActionEntry buildForTesting = "YES" buildForRunning = "YES"
                           buildForProfiling = "YES" buildForArchiving = "YES"
                           buildForAnalyzing = "YES">
            <BuildableReference BuildableIdentifier = "primary"
               BlueprintIdentifier = "{filter_id}" BuildableName = "{FILTER}.systemextension"
               BlueprintName = "{FILTER}" ReferencedContainer = "container:{APP}.xcodeproj">
            </BuildableReference>
         </BuildActionEntry>
      </BuildActionEntries>
   </BuildAction>
   <TestAction buildConfiguration = "Debug"
      selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB"
      selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB"
      shouldUseLaunchSchemeArgsEnv = "YES">
      <Testables>
         <TestableReference skipped = "NO">
            <BuildableReference BuildableIdentifier = "primary"
               BlueprintIdentifier = "{tests_id}" BuildableName = "{TESTS}.xctest"
               BlueprintName = "{TESTS}" ReferencedContainer = "container:{APP}.xcodeproj">
            </BuildableReference>
         </TestableReference>
      </Testables>
   </TestAction>
   <LaunchAction buildConfiguration = "Debug"
      selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB"
      selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB"
      launchStyle = "0" useCustomWorkingDirectory = "NO"
      ignoresPersistentStateOnLaunch = "NO" debugDocumentVersioning = "YES"
      debugServiceExtension = "internal" allowLocationSimulation = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference BuildableIdentifier = "primary"
            BlueprintIdentifier = "{app_id}" BuildableName = "{APP}.app"
            BlueprintName = "{APP}" ReferencedContainer = "container:{APP}.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </LaunchAction>
   <ProfileAction buildConfiguration = "Release" shouldUseLaunchSchemeArgsEnv = "YES"
      savedToolIdentifier = "" useCustomWorkingDirectory = "NO"
      debugDocumentVersioning = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference BuildableIdentifier = "primary"
            BlueprintIdentifier = "{app_id}" BuildableName = "{APP}.app"
            BlueprintName = "{APP}" ReferencedContainer = "container:{APP}.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </ProfileAction>
   <AnalyzeAction buildConfiguration = "Debug"></AnalyzeAction>
   <ArchiveAction buildConfiguration = "DeveloperID" revealArchiveInOrganizer = "YES"></ArchiveAction>
</Scheme>
"""


if __name__ == "__main__":
    raise SystemExit(main())
