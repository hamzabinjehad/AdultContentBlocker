#!/usr/bin/env python3
"""Generate the universal app, six blockers, web scanner and hosted tests.

Reuses the repository's deterministic pbxproj writer, not macOS targets or
entitlements. Does not delete existing projects or user Xcode settings.
"""
from __future__ import annotations

import importlib.util
import argparse
from pathlib import Path

ROOT = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("hisn_project_writer", ROOT.parent / "macos/generate_xcodeproj.py")
writer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(writer)
Project, oid, q = writer.Project, writer.oid, writer.q

# Must match MobileProtectionPolicy.blockerIdentifiers and prepare_rules.PARTS.
BLOCKERS = 6


# The Unrot (general) edition's own screens, compiled only into UnrotMobile.xcodeproj.
UNLURE_GERMAN = "Unrot/de.lproj/Localizable.strings"
UNROT_APP_SOURCES = ["Unrot/UnrotLines.swift", "Unrot/UnrotLinesCore.swift", "Unrot/UnrotCore.swift", "Unrot/UnrotStore.swift", "Unrot/UnrotTheme.swift",
                     "Unrot/UnrotRootView.swift", "Unrot/UnrotHomeView.swift", "Unrot/UnlureForestSound.swift",
                     "Unrot/UnrotSheets.swift", "Unrot/UnrotBreatheView.swift", "Unrot/UnrotShieldView.swift",
                     "Unrot/UnrotProgressView.swift", "Unrot/UnrotYouView.swift", "Unrot/UnrotOnboarding.swift",
                     "Unrot/UnrotLockView.swift", "Unrot/UnrotMoments.swift", "Unrot/UnrotReminders.swift",
                     "Unrot/UnrotDayView.swift", "Unrot/UnrotPlus.swift", "Unrot/UnrotWood.swift",
                     "Unrot/UnrotSetup3Text.swift", "Unrot/UnrotSetup3Kit.swift", "Unrot/UnrotSetupParts.swift",
                     "Unrot/UnrotSetup3PagesA.swift", "Unrot/UnrotSetup3PagesB.swift", "Unrot/UnrotSetup3PagesC.swift",
                     "Unrot/UnlureSafariLink.swift", "Unrot/UnlureGate.swift",
                     "Unrot/UnrotIdeasText.swift", "Unrot/UnrotIdeasTour.swift", "Unrot/UnrotIdeasUnlock.swift",
                     "Unrot/UnrotIdeasInstead.swift", "Unrot/UnrotIdeasNote.swift",
                     "Unrot/UnlurePaywallText.swift", "Unrot/UnlurePaywall.swift", "Unrot/UnlureGift.swift",
                     "Unrot/UnlureRemotePaywall.swift", "Unrot/UnrotFocusView.swift",
                     "Unrot/UnrotStreakFire.swift", "Unrot/UnrotStreakFireMore.swift",
                     "Unrot/UnrotFireArt.swift", "Unrot/UnlureFireActivity.swift",
                     "Unrot/UnlureCoachTeaser.swift"]
# The streak chime (design/unlure-streak-2026-12-07/sound), an app resource.
UNROT_CHIME = "Unrot/streak_chime.wav"
UNROT_FOREST = "Unrot/unlure_forest.caf"
# Superwall's remote paywalls, linked into the Unlure app target only (never Hisn, never an
# extension). Dormant: nothing calls it unless the key below is set and Plus is on sale.
SUPERWALL_PACKAGE = "https://github.com/superwall/Superwall-iOS"
SUPERWALL_MINIMUM = "4.19.2"
# Holds UNLURE_SUPERWALL_KEY (empty) and optionally includes the git-ignored
# Unrot/UnlureSuperwall.local.xcconfig, where the owner puts the real public key.
SUPERWALL_XCCONFIG = "Unrot/UnlureSuperwall.xcconfig"
# Android's reviewed reminder pack, shared as-is so both phones show the same lines.
# The Islamic edition's own face (first run, looks, Help now) on the shared protection.
HISN_ISLAMIC_SOURCES = ["Hisn/Islamic/HisnLook.swift", "Hisn/Islamic/HisnContent.swift",
                        "Hisn/Islamic/HisnOnboardingView.swift", "Hisn/Islamic/HisnHelpView.swift",
                        "Hisn/Islamic/HisnIslamicRoot.swift", "Hisn/Islamic/HisnData.swift",
                        "Hisn/Islamic/HisnOnboardingPages.swift",
    "Hisn/Islamic/HisnShell.swift",
    "Hisn/Islamic/HisnMoreScreens.swift",
    "Hisn/Islamic/HisnBasira.swift",
    "Hisn/Islamic/HisnAdhkarData.swift",
    "Hisn/Islamic/HisnHabits.swift",
    "Hisn/Islamic/HisnHabitHome.swift",
    "Hisn/Islamic/HisnHabitProgress.swift",
    "Hisn/Islamic/HisnLivingSky.swift",
    "Hisn/Islamic/HisnReminderPlan.swift"]
HISN_SAYINGS = "../android/app/src/hisn/assets/sayings/sayings.tsv"
HISN_ART = "Hisn/HisnArt.xcassets"
# The prototype's faces (SIL OFL 1.1), with their licences. Listed in Hisn/Info.plist under UIAppFonts.
HISN_FONTS = ["Hisn/Islamic/Fonts/NotoNaskhArabic-Bold.ttf", "Hisn/Islamic/Fonts/Amiri-Regular.ttf",
              "Hisn/Islamic/Fonts/AmiriQuran-Regular.ttf", "Hisn/Islamic/Fonts/YoungSerif-Regular.ttf",
              "Hisn/Islamic/Fonts/IBMPlexSansArabic-Regular.ttf",
              "Hisn/Islamic/Fonts/IBMPlexSansArabic-Medium.ttf",
              "Hisn/Islamic/Fonts/IBMPlexSansArabic-SemiBold.ttf",
              "Hisn/Islamic/Fonts/IBMPlexSansArabic-Bold.ttf",
              "Hisn/Islamic/Fonts/Outfit-Regular.ttf",
              "Hisn/Islamic/Fonts/Outfit-Medium.ttf",
              "Hisn/Islamic/Fonts/Outfit-SemiBold.ttf",
              "Hisn/Islamic/Fonts/Outfit-Bold.ttf",
              "Hisn/Islamic/Fonts/FontLicenses.txt"]
UNROT_REMINDERS = "../android/app/src/general/assets/reminders/reminders.json"
# Lines from books and one sentence about each book: Android's own files, word for word.
UNROT_LINES = ["../android/app/src/general/assets/lines/lines.tsv", "../android/app/src/general/assets/lines/about.tsv"]
UNROT_TEST_SOURCES = ["HisnTests/UnrotCoreTests.swift"]


def main(safari_only: bool = False, domain_only: bool = False,
         reuse_text_id: bool = False, general: bool = False, out_dir: Path | None = None,
         unrot_safari: bool = False, reuse_hisn_ids: bool = False, personal: bool = False) -> None:
    p = Project()
    # Full Unlure app for a free Personal Team: no Family Controls, DNS proxy, App Group or
    # widget (Apple refuses them without a paid account); the owner's app.hisn.safari IDs.
    if personal:
        if not general or out_dir is None:
            raise SystemExit("--personal-team needs --general and --out-dir")
    # Unlure Safari: the Unrot web extension in a tiny host app, for a free Personal Team.
    if unrot_safari:
        if general or domain_only or reuse_text_id:
            raise SystemExit("--unrot-safari stands alone")
        safari_only = True
    if reuse_hisn_ids and not unrot_safari:
        raise SystemExit("--reuse-hisn-safari-ids requires --unrot-safari")
    if general and safari_only:
        raise SystemExit("--general builds the full app, not the Safari-only candidate")
    app, tests = ("UnrotSafari" if unrot_safari else "HisnSafari" if safari_only else "UnrotMobile" if general else "HisnMobile"), \
        ("UnrotMobileTests" if general else "HisnMobileTests")
    project_name = ("UnrotSafari.xcodeproj" if unrot_safari else "HisnSafari.xcodeproj" if safari_only else
                    "UnrotMobile.xcodeproj" if general else "HisnMobile.xcodeproj")
    if domain_only and not safari_only:
        raise SystemExit("--domain-only requires --safari-only")
    if reuse_text_id and not domain_only:
        raise SystemExit("--reuse-text-id-for-part-one requires separate --safari-only --domain-only")
    # Apple's free quota is 10 new App IDs a week; this borrows the owner's own
    # Hisn Safari IDs (app, scanner, six domain parts) and replaces that app on the phone.
    app_identifier = "app.hisn.safari" if reuse_hisn_ids or personal else "app.unrot.safari" if unrot_safari else "app.hisn.safari" if safari_only else "app.unrot.mobile" if general else "app.hisn.mobile"
    blockers = [f"Hisn{i}" for i in range(1, BLOCKERS + 1)]
    monitor = "HisnActivityMonitor"
    scanner = "HisnText"
    shield_config = "HisnShieldConfig"
    shield_action = "HisnShieldAction"
    proxy = "HisnDNSProxy"
    widget = "UnrotWidget"
    # Hisn's own Home and Lock Screen widgets (the Islamic edition only).
    hisn_widget = "HisnWidget"
    names = ([app, *blockers, scanner] if reuse_hisn_ids or personal else [app, scanner] if unrot_safari
             else [app, *blockers, *([] if domain_only else [scanner])] if safari_only
             else [app, *blockers, monitor, scanner, shield_config, shield_action, proxy,
                   *([widget] if general else []), *([hisn_widget] if not general else []), tests])
    sources = {
        app: ["Hisn/HisnMobileApp.swift", "Hisn/MobileRootView.swift", "Hisn/ProtectionController.swift",
              "Hisn/MobileCommitmentStore.swift", "Hisn/CommitmentSection.swift",
              "Hisn/AppUsageController.swift", "Hisn/BrowserFirstSection.swift",
              "Hisn/CustomSitesSection.swift", "../shared/apple/CustomSitePolicy.swift",
              "Hisn/PasscodeVault.swift", "Hisn/PasscodeVaultSection.swift", "Hisn/HisnPalette.swift",
              "Hisn/HisnUI.swift", "Hisn/OverviewCards.swift", "Hisn/SetupViews.swift",
              "Hisn/Pause.swift", "Hisn/PauseRuleGrantView.swift", "Hisn/ProtectionHero.swift",
              "Hisn/ListUpdater.swift",
              "Hisn/HisnTheme.swift", "Hisn/TodayView.swift", "Hisn/AppsView.swift",
              "Hisn/PracticeView.swift", "Hisn/MoreView.swift", "Hisn/DNSRouteProbe.swift",
              "Hisn/DNSCustomSitesShare.swift",
              "Shared/AppUsageConfiguration.swift", "Shared/ShieldTextPolicy.swift",
              "Shared/PauseRule.swift", "Shared/DNSMessage.swift", "Shared/DomainIndex.swift",
              "Shared/HostTermPolicy.swift", "Shared/EncryptedDNSProviders.swift", "Shared/DNSReplyGuard.swift",
              "Shared/ListGeneration.swift", "Shared/ListGenerationStore.swift",
              "Shared/SafariGenerationRules.swift",
              "Shared/DNSFilterEngine.swift", "Shared/DNSRewrites.swift", "Shared/DNSUpstream.swift",
              "Shared/UnlureBlockingLicense.swift",
              "../shared/apple/TextNormalizer.swift", "../shared/apple/Punycode.swift",
              "../shared/apple/AdultTldGuard.swift",
              "../shared/apple/RouterAppDomains.swift", "../shared/apple/RouterAppDomainsView.swift",
              "../shared/apple/CommitmentPolicy.swift", "../shared/apple/MobileProtectionPolicy.swift",
              "../shared/apple/MirroredRuleStore.swift", "../shared/apple/ReadinessHistory.swift",
              "../shared/apple/TrustedTime.swift", "../shared/apple/LayerAlertPolicy.swift"],
        tests: ["HisnTests/MobileProtectionTests.swift", "HisnTests/SafariWebScannerPackageTests.swift",
                "HisnTests/CustomSiteTests.swift", "HisnTests/PasscodeVaultTests.swift",
                "HisnTests/AccessibilityTests.swift", "HisnTests/CommitmentHoldsTests.swift",
                "HisnTests/PauseTests.swift", "HisnTests/PauseRuleTests.swift",
                "HisnTests/QuietHoursTests.swift", "HisnTests/DNSFilterTests.swift",
                "HisnTests/ShieldTextPolicyTests.swift", "HisnTests/UIRenderTests.swift",
                "HisnTests/ListGenerationTests.swift",
                "HisnTests/SafariGenerationRulesTests.swift",
                "HisnTests/ReminderPlanTests.swift",
                "HisnTests/HisnNightsTests.swift",
                "../shared/tests/MirroredRuleStoreTests.swift"],
        monitor: ["HisnActivityMonitor/ActivityMonitor.swift", "Shared/AppUsageConfiguration.swift",
                  "Shared/PauseRule.swift",
                  "../shared/apple/MirroredRuleStore.swift", "../shared/apple/TrustedTime.swift",
                  "../shared/apple/LayerAlertPolicy.swift"],
        scanner: ["HisnWebExtension/SafariWebExtensionHandler.swift"],
        shield_config: ["HisnShieldConfig/ShieldConfigurationExtension.swift",
                        "Shared/ShieldTextPolicy.swift", "Shared/AppUsageConfiguration.swift",
                        "Shared/PauseRule.swift",
                        "../shared/apple/MirroredRuleStore.swift", "../shared/apple/TrustedTime.swift"],
        shield_action: ["HisnShieldAction/ShieldActionExtension.swift",
                        "Shared/ShieldTextPolicy.swift", "Shared/AppUsageConfiguration.swift",
                        "Shared/PauseRule.swift",
                        "../shared/apple/MirroredRuleStore.swift", "../shared/apple/TrustedTime.swift"],
        proxy: ["HisnDNSProxy/DNSProxyProvider.swift", "Shared/DNSMessage.swift",
                "Shared/DomainIndex.swift", "Shared/HostTermPolicy.swift",
                "Shared/EncryptedDNSProviders.swift", "Shared/DNSReplyGuard.swift",
                "Shared/ListGeneration.swift", "Shared/ListGenerationStore.swift",
                "Shared/DNSFilterEngine.swift", "Shared/DNSRewrites.swift", "Shared/DNSUpstream.swift",
                "Shared/UnlureBlockingLicense.swift",
                "../shared/apple/TextNormalizer.swift", "../shared/apple/Punycode.swift",
                "../shared/apple/AdultTldGuard.swift",
                "../shared/apple/CustomSitePolicy.swift", "../shared/apple/MirroredRuleStore.swift",
                "../shared/apple/ReadinessHistory.swift"],
        **{name: ["HisnBlocker/ContentBlockerRequestHandler.swift",
                  "Shared/SafariGenerationRules.swift", "Shared/UnlureBlockingLicense.swift",
                  "../shared/apple/AdultTldGuard.swift"]
           for name in blockers},
    }
    # Every target reads its identifiers and App Group from Edition.swift.
    # The tests reach the app's copy through @testable import.
    for name in sources:
        if name != tests:
            sources[name] = ["Shared/Edition.swift", *sources[name]]
    islamic = not general and not safari_only
    if islamic:
        sources[app] += HISN_ISLAMIC_SOURCES
        sources[hisn_widget] = ["Shared/Edition.swift", "HisnWidget/HisnWidget.swift"]
    if general:
        # Hisn's tests import HisnMobile; the Unrot test bundle has its own.
        sources[app] += UNROT_APP_SOURCES
        sources[monitor] += ["Unrot/UnrotCore.swift"]
        sources[widget] = ["Shared/Edition.swift", "Unrot/Widget/UnrotWidget.swift", "Unrot/UnrotCore.swift",
                           "Unrot/Widget/UnlureFireWidget.swift", "Unrot/UnrotFireArt.swift", "Unrot/UnlureFireActivity.swift",
                           "Unrot/Widget/UnlureLinesWidget.swift", "Unrot/UnrotLinesCore.swift"]
        sources[tests] = UNROT_TEST_SOURCES
        # Unlure in Safari answers its extension's native messages from the app group (the link).
        sources[scanner] = ["Shared/Edition.swift", "Shared/UnlureBlockingLicense.swift",
                            "UnrotWebExtension/SafariWebExtensionHandler.swift",
                            "Unrot/UnlureSafariLink.swift"]
    # The Safari-only candidate has no Family Controls entitlement, so it does
    # not build or embed Hisn's shield extensions.
    sources = {name: sources[name] for name in names} if safari_only or personal else sources
    privacy = "Hisn/PrivacyInfo.xcprivacy"
    resources = {app: ["Hisn/en.lproj/Localizable.strings", "Hisn/ar.lproj/Localizable.strings",
                       "Hisn/Assets.xcassets", privacy, "Hisn/Notices.txt"],
                 tests: ["fixtures/safari_cases.json"],
                 monitor: [privacy], scanner: [privacy],
                 shield_config: [privacy], shield_action: [privacy], proxy: [privacy],
                 **{blocker: [privacy] for blocker in blockers}}
    # German is Unlure's second language (2026-12-08); Hisn stays English and Arabic.
    german = general or unrot_safari
    if german:
        resources[app].insert(2, UNLURE_GERMAN)
    if islamic:
        resources[app] += [HISN_ART, HISN_SAYINGS, *HISN_FONTS]
        resources[hisn_widget] = [privacy]
    if general:
        resources[app] += ["Unrot/UnrotArt.xcassets", UNROT_REMINDERS, UNROT_CHIME, UNROT_FOREST, *UNROT_LINES]
        resources[widget] = ["Unrot/UnrotArt.xcassets", privacy, *UNROT_LINES]
    if safari_only:
        sources[app] = ["Shared/Edition.swift", "HisnSafariOnly/SafariOnlyApp.swift",
                        "../shared/apple/MobileProtectionPolicy.swift"]
        if unrot_safari:
            sources[app] = ["Shared/Edition.swift", "UnrotSafariOnly/UnrotSafariApp.swift"]
            resources[app] += ["Unrot/UnrotArt.xcassets"]
        sources = {name: sources[name] for name in names}
        resources = {app: resources[app]}
    paths = sorted(set(sum(sources.values(), []) + sum(resources.values(), [])
                       + ([SUPERWALL_XCCONFIG] if general else [])))
    for path in paths:
        if not (ROOT / path).exists():
            raise SystemExit(f"Missing project input: {path}")
    refs = {}
    for path in paths:
        kind = {".swift": "sourcecode.swift", ".strings": "text.plist.strings", ".json": "text.json",
                ".xcassets": "folder.assetcatalog", ".xcprivacy": "text.xml",
                ".txt": "text", ".tsv": "text", ".ttf": "file", ".xcconfig": "text.xcconfig",
                ".wav": "audio.wav", ".caf": "file"}[Path(path).suffix]
        refs[path] = p.add(oid("ios-file", path), "PBXFileReference", {
            "lastKnownFileType": kind, "path": q(path), "sourceTree": '"<group>"',
        })
    # Language resources need one variant group, otherwise Xcode flattens names.
    loc = p.add(oid("ios-localization"), "PBXVariantGroup", {
        "children": writer.plist_array([refs[path] for path in resources[app] if path.endswith(".strings")]),
        "name": "Localizable.strings", "sourceTree": '"<group>"',
    })
    for language in ["en", "ar", *(["de"] if german else [])]:
        ref = refs[UNLURE_GERMAN if language == "de" else f"Hisn/{language}.lproj/Localizable.strings"]
        # The language name is required for localized variant membership.
        for index, object_text in enumerate(p.objects):
            if object_text.startswith(f"\t\t{ref} "):
                p.objects[index] = object_text.replace("\n\t\t\tisa =", f"\n\t\t\tname = {language};\n\t\t\tisa =")
    products = {}
    for name in names:
        suffix = ".app" if name == app else ".xctest" if name == tests else ".appex"
        products[name] = p.add(oid("ios-product", name), "PBXFileReference", {
            "explicitFileType": "wrapper.application" if name == app else "wrapper.cfbundle",
            "path": q(name + suffix), "sourceTree": "BUILT_PRODUCTS_DIR", "includeInIndex": "0",
        })
    product_group = p.add(oid("ios-products"), "PBXGroup", {
        "children": writer.plist_array(list(products.values())), "name": "Products", "sourceTree": '"<group>"',
    })
    group = p.add(oid("ios-main"), "PBXGroup", {
        "children": writer.plist_array([refs[path] for path in paths if not path.endswith(".strings")] + [loc, product_group]),
        "sourceTree": '"<group>"',
    })
    base = {"SDKROOT": "iphoneos", "IPHONEOS_DEPLOYMENT_TARGET": "16.0", "SWIFT_VERSION": "5.0",
            "TARGETED_DEVICE_FAMILY": q("1,2"), "CODE_SIGN_STYLE": "Automatic",
            "DEVELOPMENT_TEAM": '""', "CURRENT_PROJECT_VERSION": "14", "MARKETING_VERSION": "1.8.0",
            "CLANG_ENABLE_MODULES": "YES", "CLANG_ENABLE_OBJC_ARC": "YES",
            "ENABLE_USER_SCRIPT_SANDBOXING": "NO", "SUPPORTED_PLATFORMS": q("iphoneos iphonesimulator"),
            "SUPPORTS_MACCATALYST": "NO", "PRODUCT_NAME": q("$(TARGET_NAME)"),
            "LD_RUNPATH_SEARCH_PATHS": q("$(inherited) @executable_path/Frameworks @executable_path/../../Frameworks")}

    def configs(name: str, extra: dict, base_config: str | None = None) -> str:
        ids = []
        for mode in ["Debug", "Release"]:
            settings = dict(base, **extra)
            settings.update({"SWIFT_OPTIMIZATION_LEVEL": q("-Onone" if mode == "Debug" else "-O"),
                             "ENABLE_TESTABILITY": "YES" if mode == "Debug" else "NO"})
            if mode == "Debug" and general:
                # Swift packages (SuperwallKit) build only the active architecture in Debug; the app
                # and its test bundle must match or the other simulator architecture fails to link.
                settings["ONLY_ACTIVE_ARCH"] = "YES"
            if mode == "Debug":
                edition = settings.get("SWIFT_ACTIVE_COMPILATION_CONDITIONS")
                settings["SWIFT_ACTIVE_COMPILATION_CONDITIONS"] = q(f"DEBUG {edition}") if edition else "DEBUG"
            ids.append(p.add(oid("ios-config", name, mode), "XCBuildConfiguration", {
                **({"baseConfigurationReference": base_config} if base_config else {}),
                "name": mode, "buildSettings": writer.build_settings(settings),
            }))
        return p.add(oid("ios-config-list", name), "XCConfigurationList", {
            "buildConfigurations": writer.plist_array(ids), "defaultConfigurationIsVisible": "0",
            "defaultConfigurationName": "Release",
        })

    project_id = oid("ios-project")

    def phase(name: str, kind: str, members: list[str], products_used: list[str] = ()) -> str:
        buildfiles = [p.add(oid("ios-build", name, kind, ref), "PBXBuildFile", {"fileRef": ref}) for ref in members]
        buildfiles += [p.add(oid("ios-build", name, kind, ref), "PBXBuildFile", {"productRef": ref}) for ref in products_used]
        return p.add(oid("ios-phase", name, kind), kind, {"buildActionMask": "2147483647",
            "files": writer.plist_array(buildfiles), "runOnlyForDeploymentPostprocessing": "0"})

    def dependency(name: str, on: str) -> str:
        proxy = p.add(oid("ios-proxy", name, on), "PBXContainerItemProxy", {"containerPortal": project_id,
            "proxyType": "1", "remoteGlobalIDString": oid("ios-target", on), "remoteInfo": q(on)})
        return p.add(oid("ios-dependency", name, on), "PBXTargetDependency", {
            "target": oid("ios-target", on), "targetProxy": proxy})

    superwall = None
    if general:
        package = p.add(oid("ios-package", "SuperwallKit"), "XCRemoteSwiftPackageReference", {
            "repositoryURL": q(SUPERWALL_PACKAGE),
            "requirement": "{\n\t\t\t\tkind = upToNextMajorVersion;\n\t\t\t\tminimumVersion = "
                           + SUPERWALL_MINIMUM + ";\n\t\t\t}"})
        superwall = p.add(oid("ios-package-product", "SuperwallKit"), "XCSwiftPackageProductDependency", {
            "package": package, "productName": "SuperwallKit"})
    for name in names:
        linked = [superwall] if superwall and name == app else []
        phases = [phase(name, "PBXSourcesBuildPhase", [refs[path] for path in sources[name]]),
                  phase(name, "PBXFrameworksBuildPhase", [], linked),
                  phase(name, "PBXResourcesBuildPhase", [loc, refs["Hisn/Assets.xcassets"], refs[privacy], refs["Hisn/Notices.txt"]]
                        + ([refs["Unrot/UnrotArt.xcassets"], refs[UNROT_REMINDERS], refs[UNROT_CHIME], refs[UNROT_FOREST], *[refs[f] for f in UNROT_LINES]] if general else [])
                        + ([refs["Unrot/UnrotArt.xcassets"]] if unrot_safari else [])
                        + ([refs[HISN_ART], refs[HISN_SAYINGS], *[refs[f] for f in HISN_FONTS]] if islamic else []) if name == app else
                        [loc, *[refs[path] for path in resources[name]]] if name in (widget, hisn_widget) else
                        [refs[path] for path in resources.get(name, [])])]
        extra = {"PRODUCT_BUNDLE_IDENTIFIER": q(app_identifier if name == app else
                 f"{app_identifier}.tests" if name == tests else f"{app_identifier}.activity" if name == monitor
                 else f"{app_identifier}.dnsproxy" if name == proxy
                 else f"{app_identifier}.widget" if name in (widget, hisn_widget)
                 else f"{app_identifier}.HisnText" if name == scanner
                 else f"{app_identifier}.shieldconfig" if name == shield_config
                 else f"{app_identifier}.shieldaction" if name == shield_action
                 else f"{app_identifier}.blocker{blockers.index(name) + 1}")}
        if reuse_text_id and name == blockers[0]:
            extra["PRODUCT_BUNDLE_IDENTIFIER"] = q(f"{app_identifier}.HisnText")
        deps = []
        if general or unrot_safari:
            extra["SWIFT_ACTIVE_COMPILATION_CONDITIONS"] = q("UNROT UNLURE_PERSONAL") if personal else "UNROT"
        if name in [app, *blockers]:
            part = 0 if name == app else blockers.index(name) + 1
            script = ('set -eu\nPYTHON="${HISN_PYTHON:-python3}"\n'
                      f'"$PYTHON" "$SRCROOT/prepare_rules.py" --part {part} '
                      '--output "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"\n')
            phases.append(p.add(oid("ios-verify", name), "PBXShellScriptBuildPhase", {
                "name": q("Verify signed seed and compile Safari rules"), "buildActionMask": "2147483647",
                "files": "()", "inputPaths": "()", "outputPaths": "()", "alwaysOutOfDate": "1",
                "shellPath": "/bin/sh", "shellScript": q(script).replace("\n", "\\n"),
                "runOnlyForDeploymentPostprocessing": "0"}))
            extra["INFOPLIST_FILE"] = q(("UnrotSafariOnly/Info.plist" if unrot_safari else
                                        "HisnSafariOnly/Info.plist" if safari_only else
                                        "Unrot/Info.plist" if general else "Hisn/Info.plist")
                                       if name == app else "HisnBlocker/Info.plist")
        if name == app and general:
            script = ('set -eu\nPYTHON="${HISN_PYTHON:-python3}"\n'
                      '"$PYTHON" "$SRCROOT/Unrot/rebrand_strings.py" '
                      '--bundle "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"\n')
            rebrand = p.add(oid("ios-unrot-rebrand", name), "PBXShellScriptBuildPhase", {
                "name": q("Name shared screens Unrot"), "buildActionMask": "2147483647",
                "files": "()", "inputPaths": "()", "outputPaths": "()", "alwaysOutOfDate": "1",
                "shellPath": "/bin/sh", "shellScript": q(script).replace("\n", "\\n"),
                "runOnlyForDeploymentPostprocessing": "0"})
        if name == app:
            if safari_only and not unrot_safari:
                extra["HISN_SAFARI_DOMAIN_ONLY"] = "YES" if domain_only else "NO"
                extra["HISN_SAFARI_REUSE_TEXT_ID"] = "YES" if reuse_text_id else "NO"
            if not safari_only:
                extra["CODE_SIGN_ENTITLEMENTS"] = "Hisn/Hisn.entitlements"
            extra["ASSETCATALOG_COMPILER_APPICON_NAME"] = "UnrotIcon" if general or unrot_safari else "AppIcon"
            embedded = []
            for blocker in [name for name in names
                            if name in [*blockers, monitor, scanner, shield_config, shield_action, proxy, widget, hisn_widget]]:
                embedded.append(p.add(oid("ios-embed", blocker), "PBXBuildFile", {
                    "fileRef": products[blocker], "settings": "{ATTRIBUTES = (RemoveHeadersOnCopy, );}"}))
                deps.append(dependency(name, blocker))
            phases.append(p.add(oid("ios-embed-phase"), "PBXCopyFilesBuildPhase", {
                "buildActionMask": "2147483647", "dstPath": '""', "dstSubfolderSpec": "13",
                "files": writer.plist_array(embedded), "name": q("Embed extensions"),
                "runOnlyForDeploymentPostprocessing": "0"}))
            if general:
                phases.append(rebrand)
        elif name == monitor:
            extra.update({"INFOPLIST_FILE": "HisnActivityMonitor/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "HisnActivityMonitor/HisnActivityMonitor.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
        elif name == scanner:
            extra.update({"INFOPLIST_FILE": "UnrotSafariOnly/Extension-Info.plist" if unrot_safari else "HisnWebExtension/Info.plist",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
            if general:
                # The link reads and writes the app group the app shares.
                extra["CODE_SIGN_ENTITLEMENTS"] = "Unrot/Entitlements/UnrotText.entitlements"
            script = ('set -eu\nPYTHON="${HISN_PYTHON:-python3}"\n'
                      '"$PYTHON" "$SRCROOT/prepare_web_extension.py" '
                      + ('--edition unlure ' if unrot_safari else '--edition unrot ' if general else '')
                      + '--output "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"\n')
            phases.append(p.add(oid("ios-verify-web-scanner", name), "PBXShellScriptBuildPhase", {
                "name": q("Verify signed terms and stage shared Safari scanner"), "buildActionMask": "2147483647",
                "files": "()", "inputPaths": "()", "outputPaths": "()", "alwaysOutOfDate": "1",
                "shellPath": "/bin/sh", "shellScript": q(script).replace("\n", "\\n"),
                "runOnlyForDeploymentPostprocessing": "0"}))
        elif name == shield_config:
            extra.update({"INFOPLIST_FILE": "HisnShieldConfig/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "HisnShieldConfig/HisnShieldConfig.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
        elif name == shield_action:
            extra.update({"INFOPLIST_FILE": "HisnShieldAction/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "HisnShieldAction/HisnShieldAction.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
        elif name == proxy:
            extra.update({"INFOPLIST_FILE": "HisnDNSProxy/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "HisnDNSProxy/HisnDNSProxy.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
            script = ('set -eu\nPYTHON="${HISN_PYTHON:-python3}"\n'
                      '"$PYTHON" "$SRCROOT/prepare_rules.py" --dns '
                      '--output "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"\n')
            phases.append(p.add(oid("ios-verify-dns", name), "PBXShellScriptBuildPhase", {
                "name": q("Verify signed seed and compile DNS filter data"), "buildActionMask": "2147483647",
                "files": "()", "inputPaths": "()", "outputPaths": "()", "alwaysOutOfDate": "1",
                "shellPath": "/bin/sh", "shellScript": q(script).replace("\n", "\\n"),
                "runOnlyForDeploymentPostprocessing": "0"}))
        elif name == widget:
            extra.update({"INFOPLIST_FILE": "Unrot/Widget/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "Unrot/Entitlements/UnrotWidget.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
        elif name == hisn_widget:
            extra.update({"INFOPLIST_FILE": "HisnWidget/Info.plist",
                          "CODE_SIGN_ENTITLEMENTS": "HisnWidget/HisnWidget.entitlements",
                          "APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
        elif name == tests:
            extra.update({"GENERATE_INFOPLIST_FILE": "YES", "BUNDLE_LOADER": q("$(TEST_HOST)"),
                          "TEST_HOST": q(f"$(BUILT_PRODUCTS_DIR)/{app}.app/{app}")})
            deps.append(dependency(name, app))
        else:
            extra.update({"APPLICATION_EXTENSION_API_ONLY": "YES", "SKIP_INSTALL": "YES"})
            extra["HISN_PART"] = str(blockers.index(name) + 1)
            # Unlure's blockers carry its own name in Settings › Safari › Extensions (the plist differs only in that name).
            if general and name in blockers:
                extra["INFOPLIST_FILE"] = q("Unrot/Blocker-Info.plist")
            if name in blockers and not safari_only:
                extra["CODE_SIGN_ENTITLEMENTS"] = "HisnBlocker/HisnBlocker.entitlements"
        if personal:
            extra.pop("CODE_SIGN_ENTITLEMENTS", None)
        if general and "CODE_SIGN_ENTITLEMENTS" in extra:
            extra["CODE_SIGN_ENTITLEMENTS"] = "Unrot/Entitlements/" + Path(extra["CODE_SIGN_ENTITLEMENTS"]).name.replace("Hisn", "Unrot", 1)
        p.add(oid("ios-target", name), "PBXNativeTarget", {
            "name": q(name), "productName": q(name), "productReference": products[name],
            "productType": q("com.apple.product-type.application" if name == app else
                             "com.apple.product-type.bundle.unit-test" if name == tests else "com.apple.product-type.app-extension"),
            "buildConfigurationList": configs(name, extra, refs[SUPERWALL_XCCONFIG] if linked else None),
            "buildPhases": writer.plist_array(phases),
            "dependencies": writer.plist_array(deps), "buildRules": "()",
            **({"packageProductDependencies": writer.plist_array(linked)} if linked else {})})
    p.add(project_id, "PBXProject", {"attributes": "{LastUpgradeCheck = 1600; BuildIndependentTargetsInParallel = 1;}",
        "buildConfigurationList": configs("project", {}), "compatibilityVersion": q("Xcode 14.0"),
        "developmentRegion": "en", "knownRegions": "(en, ar, de, Base)" if german else "(en, ar, Base)", "hasScannedForEncodings": "0",
        "mainGroup": group, "productRefGroup": product_group, "projectDirPath": '""', "projectRoot": '""',
        "targets": writer.plist_array([oid("ios-target", name) for name in names]),
        **({"packageReferences": writer.plist_array([package])} if superwall else {})})
    # --out-dir writes the project somewhere else (to compare with the one on disk without touching it).
    project = (out_dir or ROOT) / project_name
    schemes = project / "xcshareddata/xcschemes"
    schemes.mkdir(parents=True, exist_ok=True)
    (project / "project.pbxproj").write_text(p.render(project_id))

    def reference(name: str) -> str:
        ext = "app" if name == app else "xctest"
        return (f'<BuildableReference BuildableIdentifier="primary" BlueprintIdentifier="{oid("ios-target", name)}" '
                f'BuildableName="{name}.{ext}" BlueprintName="{name}" ReferencedContainer="container:{project_name}"/>')
    scheme = f'''<?xml version="1.0" encoding="UTF-8"?>
<Scheme LastUpgradeVersion="1600" version="1.7">
 <BuildAction parallelizeBuildables="YES" buildImplicitDependencies="YES"><BuildActionEntries>
  <BuildActionEntry buildForTesting="YES" buildForRunning="YES" buildForProfiling="YES" buildForArchiving="YES" buildForAnalyzing="YES">{reference(app)}</BuildActionEntry>
 </BuildActionEntries></BuildAction>
 <TestAction buildConfiguration="Debug" selectedDebuggerIdentifier="Xcode.DebuggerFoundation.Debugger.LLDB" selectedLauncherIdentifier="Xcode.IDEFoundation.Launcher.LLDB" shouldUseLaunchSchemeArgsEnv="YES"><Testables><TestableReference skipped="NO">{reference(tests)}</TestableReference></Testables></TestAction>
 <LaunchAction buildConfiguration="Debug" selectedDebuggerIdentifier="Xcode.DebuggerFoundation.Debugger.LLDB" selectedLauncherIdentifier="Xcode.IDEFoundation.Launcher.LLDB" launchStyle="0" useCustomWorkingDirectory="NO" ignoresPersistentStateOnLaunch="NO" debugDocumentVersioning="YES" allowLocationSimulation="YES"><BuildableProductRunnable runnableDebuggingMode="0">{reference(app)}</BuildableProductRunnable></LaunchAction>
 <ProfileAction buildConfiguration="Release"><BuildableProductRunnable runnableDebuggingMode="0">{reference(app)}</BuildableProductRunnable></ProfileAction>
 <AnalyzeAction buildConfiguration="Debug"/><ArchiveAction buildConfiguration="Release" revealArchiveInOrganizer="YES"/>
</Scheme>
'''
    if safari_only or personal:
        scheme = scheme.replace(f'<TestableReference skipped="NO">{reference(tests)}</TestableReference>', '')
    (schemes / f"{app}.xcscheme").write_text(scheme)
    print(f"Generated ios/{project_name}" if out_dir is None else f"Generated {project}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--safari-only", action="store_true", help="Separate Personal Team candidate, no DNS/Family Controls/Device Activity")
    parser.add_argument("--domain-only", action="store_true", help="Six Safari domain parts only, no text/visual scanner")
    parser.add_argument("--reuse-text-id-for-part-one", action="store_true", help="Use an existing limited scanner ID for part one; domain-only edition only")
    parser.add_argument("--general", action="store_true", help="The Unrot (general) edition: UnrotMobile.xcodeproj, app.unrot.mobile, its own App Group")
    parser.add_argument("--unrot-safari", action="store_true", help="Unlure Safari: app.unrot.safari + the Unrot web extension, Personal Team")
    parser.add_argument("--reuse-hisn-safari-ids", action="store_true", help="With --unrot-safari: sign under app.hisn.safari's IDs plus its six domain parts (replaces Hisn Safari)")
    parser.add_argument("--personal-team", action="store_true", help="With --general: the full app signable by a free Personal Team (app.hisn.safari IDs, no paid-only parts)")
    parser.add_argument("--out-dir", type=Path, help="Write the .xcodeproj into this folder instead of ios/")
    args = parser.parse_args()
    main(args.safari_only, args.domain_only, args.reuse_text_id_for_part_one, args.general, args.out_dir, args.unrot_safari, args.reuse_hisn_safari_ids, args.personal_team)
