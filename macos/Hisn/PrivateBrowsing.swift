import AppKit
import CryptoKit
import Foundation

/// Private browsing is the one bypass a browser extension cannot close on its
/// own: Chrome keeps an extension out of Incognito until the person turns on
/// "Allow in Incognito", and a private window otherwise has no Hisn inside it.
///
/// This file gathers the honest evidence:
///
///   * an installed browser whose policy forces private windows off is
///     `.disabled` — the strong state;
///   * a Chromium browser whose extension reports that it is allowed in
///     private windows is `.extensionChecked` — covered, but only while the
///     extension is healthy;
///   * anything else that can be controlled is `.open` and shown as a gap;
///   * Safari, WebKit browsers and hardened forks that do not accept the
///     policy are `.unsupported`, never silently counted as protected.
///
/// The app reads policy with `CFPreferencesAppValueIsForced`, so a preference
/// the person set by hand (and can unset) is not evidence of a lock.

public enum PrivateBrowsingFamily: String, Equatable, Sendable {
    case chromium
    case firefox
    case webKit
    case other
}

public struct PrivateBrowsingBrowser: Identifiable, Equatable, Sendable {
    public enum State: Equatable, Sendable {
        /// A configuration profile forces private windows off.
        case disabled
        /// The extension itself is allowed in private windows and checked in.
        case extensionChecked
        /// Private windows are available and nothing in Hisn covers them.
        case open
        /// Hisn cannot read or change this browser's private mode.
        case unsupported
    }

    public let name: String
    public let bundleID: String
    public let family: PrivateBrowsingFamily
    public let state: State
    /// Whether a profile can disable private windows in this browser.
    public let canDisable: Bool

    public var id: String { bundleID }
    public var isCovered: Bool { state == .disabled || state == .extensionChecked }
    public var isOpen: Bool { state == .open }
}

public struct PrivateBrowsingStatus: Equatable, Sendable {
    public let browsers: [PrivateBrowsingBrowser]

    public init(browsers: [PrivateBrowsingBrowser]) {
        self.browsers = browsers
    }

    /// Installed browsers a Hisn profile can control and whose private windows
    /// are currently open. This is the list the consent sheet offers.
    public var open: [PrivateBrowsingBrowser] { browsers.filter(\.isOpen) }
    public var disabled: [PrivateBrowsingBrowser] { browsers.filter { $0.state == .disabled } }
    public var extensionChecked: [PrivateBrowsingBrowser] { browsers.filter { $0.state == .extensionChecked } }
    public var unsupported: [PrivateBrowsingBrowser] { browsers.filter { $0.state == .unsupported } }
    public var controllable: [PrivateBrowsingBrowser] { browsers.filter(\.canDisable) }

    /// True when every installed browser Hisn can control is covered.
    public var isCovered: Bool { open.isEmpty }
    public var hasControllableBrowser: Bool { !controllable.isEmpty }

    public var openNames: String {
        open.map(\.name).formatted(.list(type: .and))
    }

    /// Read this Mac now. Injected readers keep the model testable without
    /// depending on which browsers happen to be installed on the test host.
    public static func read(
        now: Date = Date(),
        installed: (String) -> Bool = { bundleID in
            NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleID) != nil
        },
        forced: (String, String) -> Any? = { key, domain in
            guard CFPreferencesAppValueIsForced(key as CFString, domain as CFString) else {
                return nil
            }
            return CFPreferencesCopyAppValue(key as CFString, domain as CFString)
        },
        extensionAllowed: ((String) -> Bool?)? = nil
    ) -> PrivateBrowsingStatus {
        let readExtension = extensionAllowed ?? { bundleID in
            ExtensionPresence.incognitoAllowed(browser: bundleID,
                in: UserDefaults(suiteName: LockStore.appGroup), now: now)
        }
        let browsers = PrivateBrowsingCatalog.all.compactMap { entry -> PrivateBrowsingBrowser? in
            guard installed(entry.bundleID) else { return nil }
            let state: PrivateBrowsingBrowser.State
            if entry.canDisable {
                if policyDisablesPrivateBrowsing(entry, forced: forced) {
                    state = .disabled
                } else if entry.family == .chromium, readExtension(entry.bundleID) == true {
                    state = .extensionChecked
                } else {
                    state = .open
                }
            } else {
                state = .unsupported
            }
            return PrivateBrowsingBrowser(
                name: entry.name, bundleID: entry.bundleID,
                family: entry.family, state: state, canDisable: entry.canDisable)
        }.sorted { lhs, rhs in
            lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
        }
        return PrivateBrowsingStatus(browsers: browsers)
    }

    /// A short cache: the Overview asks for status repeatedly, and enumerating
    /// installed applications on every SwiftUI render is needless work. Policy
    /// changes made in System Settings are picked up within this window.
    private static let cacheLock = NSLock()
    nonisolated(unsafe) private static var cached: (status: PrivateBrowsingStatus, at: Date)?
    public static let cacheLifetime: TimeInterval = 5

    public static func current(now: Date = Date(), force: Bool = false) -> PrivateBrowsingStatus {
        cacheLock.lock()
        if !force, let cached, now.timeIntervalSince(cached.at) >= 0,
           now.timeIntervalSince(cached.at) < cacheLifetime {
            let status = cached.status
            cacheLock.unlock()
            return status
        }
        cacheLock.unlock()
        let status = read(now: now)
        cacheLock.lock()
        cached = (status, now)
        cacheLock.unlock()
        return status
    }

    public static func invalidateCache() {
        cacheLock.lock()
        cached = nil
        cacheLock.unlock()
    }

    /// Whether a managed policy turns private windows off in this browser.
    /// Only a forced value counts (see the type comment); a browser missing
    /// from the catalogue has no known policy domain and is never "disabled".
    /// The browser guard uses this to skip the private-window rule where
    /// there are no private windows to protect.
    public static func policyDisablesPrivateWindows(
        bundleID: String,
        forced: (String, String) -> Any? = { key, domain in
            guard CFPreferencesAppValueIsForced(key as CFString, domain as CFString) else {
                return nil
            }
            return CFPreferencesCopyAppValue(key as CFString, domain as CFString)
        }
    ) -> Bool {
        guard let entry = PrivateBrowsingCatalog.entry(for: bundleID), entry.canDisable else { return false }
        return policyDisablesPrivateBrowsing(entry, forced: forced)
    }

    private static func policyDisablesPrivateBrowsing(
        _ entry: PrivateBrowsingCatalog.Entry,
        forced: (String, String) -> Any?
    ) -> Bool {
        guard let domain = entry.policyDomain else { return false }
        switch entry.family {
        case .chromium:
            return (forced("IncognitoModeAvailability", domain) as? NSNumber)?.intValue == 1
        case .firefox:
            // Firefox ignores every policy unless enterprise policies are on.
            let enabled = (forced("EnterprisePoliciesEnabled", domain) as? NSNumber)?.boolValue == true
            let disabled = (forced("DisablePrivateBrowsing", domain) as? NSNumber)?.boolValue == true
            return enabled && disabled
        case .webKit, .other:
            return false
        }
    }

}

// MARK: - Catalog

public enum PrivateBrowsingCatalog {
    public struct Entry: Equatable, Sendable {
        public let name: String
        public let bundleID: String
        public let family: PrivateBrowsingFamily
        public let policyDomain: String?
        public let canDisable: Bool

        init(_ name: String, _ bundleID: String, _ family: PrivateBrowsingFamily,
             policyDomain: String? = nil, canDisable: Bool) {
            self.name = name
            self.bundleID = bundleID
            self.family = family
            self.policyDomain = policyDomain
            self.canDisable = canDisable
        }
    }

    /// Installed browsers only. The list is deliberately broader than the
    /// native-messaging catalogue: the question here is "can private windows
    /// in this browser be closed?", not "can the extension run inside it?".
    ///
    /// Firefox-based browsers other than the official channels are marked
    /// unsupported: several hardened forks deliberately ignore enterprise
    /// private-browsing policy, and claiming otherwise would be worse than
    /// naming the limit.
    public static let all: [Entry] = [
        // Chromium — policy is read by the browser, not by Hisn.
        Entry("Google Chrome", "com.google.Chrome", .chromium, policyDomain: "com.google.Chrome", canDisable: true),
        Entry("Google Chrome Beta", "com.google.Chrome.beta", .chromium, policyDomain: "com.google.Chrome.beta", canDisable: true),
        Entry("Google Chrome Dev", "com.google.Chrome.dev", .chromium, policyDomain: "com.google.Chrome.dev", canDisable: true),
        Entry("Google Chrome Canary", "com.google.Chrome.canary", .chromium, policyDomain: "com.google.Chrome.canary", canDisable: true),
        Entry("Microsoft Edge", "com.microsoft.edgemac", .chromium, policyDomain: "com.microsoft.Edge", canDisable: true),
        // Edge's preview channels read the same policy domain as stable
        // (`NativeMessagingInstaller.policyDomain`); listing them lets the
        // browser guard see a policy that turns their private windows off.
        Entry("Microsoft Edge Beta", "com.microsoft.edgemac.Beta", .chromium, policyDomain: "com.microsoft.Edge", canDisable: true),
        Entry("Microsoft Edge Dev", "com.microsoft.edgemac.Dev", .chromium, policyDomain: "com.microsoft.Edge", canDisable: true),
        Entry("Microsoft Edge Canary", "com.microsoft.edgemac.Canary", .chromium, policyDomain: "com.microsoft.Edge", canDisable: true),
        Entry("Brave", "com.brave.Browser", .chromium, policyDomain: "com.brave.Browser", canDisable: true),
        Entry("Vivaldi", "com.vivaldi.Vivaldi", .chromium, policyDomain: "com.vivaldi.Vivaldi", canDisable: true),
        Entry("Opera", "com.operasoftware.Opera", .chromium, policyDomain: "com.operasoftware.Opera", canDisable: true),
        Entry("Opera GX", "com.operasoftware.OperaGX", .chromium, policyDomain: "com.operasoftware.OperaGX", canDisable: true),
        Entry("Arc", "company.thebrowser.Browser", .chromium, policyDomain: "company.thebrowser.Browser", canDisable: true),
        Entry("Chromium", "org.chromium.Chromium", .chromium, policyDomain: "org.chromium.Chromium", canDisable: true),
        Entry("Helium", "net.imput.helium", .chromium, policyDomain: "net.imput.helium", canDisable: true),
        Entry("Thorium", "org.chromium.Thorium", .chromium, policyDomain: "org.chromium.Thorium", canDisable: true),
        Entry("Yandex Browser", "ru.yandex.desktop.yandex-browser", .chromium, policyDomain: "ru.yandex.desktop.yandex-browser", canDisable: true),
        Entry("Perplexity Comet", "ai.perplexity.comet", .chromium, policyDomain: "ai.perplexity.comet", canDisable: true),
        Entry("Dia", "company.thebrowser.dia", .chromium, policyDomain: "company.thebrowser.dia", canDisable: true),
        Entry("ChatGPT Atlas", "com.openai.atlas", .chromium, policyDomain: "com.openai.atlas", canDisable: true),

        // Firefox — DisablePrivateBrowsing only applies when enterprise
        // policies are enabled, which the generated payload also sets.
        Entry("Firefox", "org.mozilla.firefox", .firefox, policyDomain: "org.mozilla.firefox", canDisable: true),
        Entry("Firefox Developer Edition", "org.mozilla.firefoxdeveloperedition", .firefox, policyDomain: "org.mozilla.firefoxdeveloperedition", canDisable: true),
        Entry("Firefox Nightly", "org.mozilla.nightly", .firefox, policyDomain: "org.mozilla.nightly", canDisable: true),
        Entry("Zen Browser", "app.zen-browser.zen", .firefox, policyDomain: "app.zen-browser.zen", canDisable: true),
        Entry("Floorp", "one.ablaze.floorp", .firefox, policyDomain: "one.ablaze.floorp", canDisable: true),
        Entry("LibreWolf", "io.gitlab.librewolf-community", .firefox, policyDomain: nil, canDisable: false),
        Entry("Waterfox", "net.waterfox.waterfox", .firefox, policyDomain: nil, canDisable: false),
        Entry("Mullvad Browser", "net.mullvad.mullvadbrowser", .firefox, policyDomain: nil, canDisable: false),
        Entry("Tor Browser", "org.torproject.torbrowser", .firefox, policyDomain: nil, canDisable: false),

        // WebKit and other engines — no supported private-mode policy.
        Entry("Safari", "com.apple.Safari", .webKit, policyDomain: nil, canDisable: false),
        Entry("Safari Technology Preview", "com.apple.SafariTechnologyPreview", .webKit, policyDomain: nil, canDisable: false),
        Entry("DuckDuckGo", "com.duckduckgo.macos.browser", .webKit, policyDomain: nil, canDisable: false),
        Entry("Ladybird", "org.ladybird.Ladybird", .other, policyDomain: nil, canDisable: false),
    ]

    public static func entry(for bundleID: String) -> Entry? {
        all.first { $0.bundleID == bundleID }
    }
}

// MARK: - The narrow configuration profile

/// The small configuration profile that disables private windows in the
/// browsers Hisn can control.
///
/// The full hardening profile (`profile/make_profile.py`) also changes DNS,
/// Private Relay and guest windows. When private windows are the only open
/// item, this profile is the narrow fix: it sets only the private-browsing
/// keys for each selected browser and nothing else. It is handed to System
/// Settings as a file; macOS 26 no longer installs profiles from the command
/// line, so the person approves it there.
public enum PrivateWindowsProfile {
    public static let identifier = "app.hisn.profile.incognito"

    /// Installed browsers a profile can disable private windows in.
    public static func installedBrowsers() -> [PrivateBrowsingBrowser] {
        PrivateBrowsingStatus.current(force: true).controllable
    }

    /// The profile as a property list. Pure, so tests can read it without
    /// touching the system.
    public static func makeProfile(browsers: [PrivateBrowsingBrowser],
                                   removalDisallowed: Bool = false) -> [String: Any] {
        // One payload per preference domain, with the policy keys at the top
        // level — the same shape `profile/make_profile.py` uses for Chrome,
        // Edge and Firefox. Firefox does not read the generic
        // `com.apple.ManagedClient.preferences` wrapper, so putting its keys
        // there would have produced a profile that looked installed and did
        // nothing. Chromium accepts the direct payload too.
        var payloads: [[String: Any]] = []
        var domains = Set<String>()
        for browser in browsers where browser.canDisable {
            guard let entry = PrivateBrowsingCatalog.entry(for: browser.bundleID),
                  let domain = entry.policyDomain else { continue }
            // Edge channels share one domain; one payload per domain keeps
            // the payload identifiers unique.
            guard domains.insert(domain).inserted else { continue }
            guard let settings = privateWindowSettings(for: entry.family) else { continue }
            var payload: [String: Any] = [
                "PayloadType": domain,
                "PayloadVersion": 1,
                "PayloadIdentifier": identifier + "." + domain,
                "PayloadUUID": UUID().uuidString,
                "PayloadDisplayName": "Hisn private windows disabled — \(browser.name)",
                "PayloadDescription": "Disables private windows in \(browser.name). Nothing else is changed.",
                "PayloadOrganization": "Hisn",
                "PayloadEnabled": true,
            ]
            for (key, value) in settings { payload[key] = value }
            payloads.append(payload)
        }
        return configuration(payloads: payloads, removalDisallowed: removalDisallowed,
            description: "Disables private and incognito windows in the browsers Hisn protects. Nothing else is changed.")
    }

    /// The keys that turn private windows off for one browser family, or nil
    /// when the family has no such policy. Shared with
    /// `BrowserProtectionProfile`, so both profiles set exactly the same thing.
    static func privateWindowSettings(for family: PrivateBrowsingFamily) -> [String: Any]? {
        switch family {
        case .chromium:
            return ["IncognitoModeAvailability": 1]
        case .firefox:
            return ["EnterprisePoliciesEnabled": true,
                    "DisablePrivateBrowsing": true]
        case .webKit, .other:
            return nil
        }
    }

    /// The original Chromium-only entry point, kept because it is the shape
    /// the existing narrow-profile tests pin. New callers should pass browsers
    /// so Firefox is included when it is installed.
    public static func makeProfile(domains: [String]) -> [String: Any] {
        var forced: [String: Any] = [:]
        for domain in domains {
            forced[domain] = ["Forced": [["mcx_preference_settings": ["IncognitoModeAvailability": 1]]]]
        }
        return profile(forced: forced,
                       description: "Disables private and incognito windows in the Chromium browsers Hisn protects. Nothing else is changed.")
    }

    public static func data(browsers: [PrivateBrowsingBrowser],
                            removalDisallowed: Bool = false) throws -> Data {
        try PropertyListSerialization.data(fromPropertyList: makeProfile(browsers: browsers, removalDisallowed: removalDisallowed),
                                            format: .xml, options: 0)
    }

    public static func data(domains: [String]) throws -> Data {
        try PropertyListSerialization.data(fromPropertyList: makeProfile(domains: domains),
                                            format: .xml, options: 0)
    }

    /// Write the profile somewhere stable and open it, so System Settings takes
    /// over the approval. Returns the file it wrote.
    @discardableResult
    public static func openForInstallation() throws -> URL {
        let browsers = installedBrowsers().filter { !$0.isCovered }
        guard !browsers.isEmpty else { throw PrivateWindowsProfileError.noBrowser }
        return try openForInstallation(browsers: browsers)
    }

    @discardableResult
    public static func openForInstallation(browsers: [PrivateBrowsingBrowser]) throws -> URL {
        let selected = browsers.filter { $0.canDisable && !$0.isCovered }
        guard !selected.isEmpty else { throw PrivateWindowsProfileError.noBrowser }
        let directory = FileManager.default.urls(for: .applicationSupportDirectory,
                                                 in: .userDomainMask)[0]
            .appendingPathComponent("Hisn", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let file = directory.appendingPathComponent("Hisn-Private-Windows-Disabled.mobileconfig")
        try data(browsers: selected, removalDisallowed: ManagedMode.current().isManaged).write(to: file, options: .atomic)
        NSWorkspace.shared.open(file)
        return file
    }

    public enum PrivateWindowsProfileError: LocalizedError {
        case noBrowser
        public var errorDescription: String? {
            String(localized: "No supported Chromium or Firefox browser is installed, so there is nothing to disable.")
        }
    }

    private static func profile(forced: [String: Any], description: String) -> [String: Any] {
        let payload: [String: Any] = [
            "PayloadType": "com.apple.ManagedClient.preferences",
            "PayloadVersion": 1,
            "PayloadIdentifier": identifier + ".payload",
            "PayloadUUID": UUID().uuidString,
            "PayloadDisplayName": "Hisn private windows disabled",
            "PayloadDescription": description,
            "PayloadOrganization": "Hisn",
            "PayloadContent": forced,
        ]
        return configuration(payloads: [payload], description: description)
    }

    private static func configuration(payloads: [[String: Any]],
                                      removalDisallowed: Bool = false,
                                      description: String) -> [String: Any] {
        [
            "PayloadType": "Configuration",
            "PayloadVersion": 1,
            "PayloadIdentifier": identifier,
            "PayloadUUID": UUID().uuidString,
            "PayloadDisplayName": "Hisn private windows disabled",
            "PayloadDescription": description
                + " Remove it with: sudo profiles remove -identifier " + identifier,
            "PayloadOrganization": "Hisn",
            "PayloadRemovalDisallowed": removalDisallowed,
            "PayloadContent": payloads,
        ]
    }
}


// MARK: - Protect your browsers

/// Where each edition's extension is published, from Info.plist
/// `HisnExtensionStores` (see the comment there).
///
/// An id is used only when it is a real Chrome extension id (32 letters a–p).
/// Until the extension is published the strings are empty, and nothing that
/// would install an extension is ever written.
///
/// What each store allows on a Mac with no MDM enrollment (verified
/// 2026-11-25; sources in docs/EXTENSION_STORE.md):
///  * Chrome force-installs only from the Chrome Web Store there. Its
///    ExtensionInstallForcelist policy text: off-store extensions "can only be
///    force installed if the instance is managed via MDM, joined to a domain
///    via MCX or enrolled in Chrome Enterprise Core", and
///    `base::IsManagedDevice()` (enterprise_util_mac.mm) is true only for an
///    MDM enrollment — a profile approved by hand does not count.
///  * Edge's policy text says the same for "outside the Microsoft Edge
///    Add-ons website", so Edge gets the Edge Add-ons id with Edge's own
///    update URL, and a Chrome Web Store entry is never written for Edge.
///  * Brave, Helium and the other Chromium forks use the Chrome Web Store id.
///    Helium rewrites the store's update host to its own proxy
///    (proxy-extension-downloads.patch), which works while its extension
///    downloads are on.
struct ExtensionStoreListing: Equatable, Sendable {
    static let chromeUpdateURL = "https://clients2.google.com/service/update2/crx"
    static let edgeUpdateURL = "https://edge.microsoft.com/extensionwebstorebase/v1/crx"
    static let edgePolicyDomain = "com.microsoft.Edge"
    static let infoKey = "HisnExtensionStores"

    let chromeID: String?
    let edgeID: String?

    init(chromeID: String? = nil, edgeID: String? = nil) {
        self.chromeID = chromeID.flatMap { Self.isValidID($0) ? $0 : nil }
        self.edgeID = edgeID.flatMap { Self.isValidID($0) ? $0 : nil }
    }

    static func isValidID(_ value: String) -> Bool {
        value.count == 32 && value.unicodeScalars.allSatisfy { ("a"..."p").contains($0) }
    }

    var ids: [String] { [chromeID, edgeID].compactMap { $0 } }
    var isPublished: Bool { chromeID != nil || edgeID != nil }

    /// The store and update URL a browser reading `domain` installs from, or
    /// nil when that store has no listing yet.
    func install(forPolicyDomain domain: String) -> (id: String, updateURL: String)? {
        if domain == Self.edgePolicyDomain {
            return edgeID.map { ($0, Self.edgeUpdateURL) }
        }
        return chromeID.map { ($0, Self.chromeUpdateURL) }
    }

    /// `HisnExtensionStores.<edition>.chrome` / `.edge`.
    static func read(edition: MacEdition,
                     info: [String: Any]? = Bundle.main.infoDictionary) -> ExtensionStoreListing {
        let stores = info?[infoKey] as? [String: Any]
        let mine = stores?[edition.rawValue] as? [String: Any]
        return ExtensionStoreListing(chromeID: mine?["chrome"] as? String,
                                     edgeID: mine?["edge"] as? String)
    }

    static var current: ExtensionStoreListing { read(edition: MacEdition.current) }
}

/// One configuration profile that protects every installed browser it can:
/// private windows off, and — once the edition's extension is in a store —
/// the extension installed by policy, so it cannot be removed or switched off.
///
/// macOS installs it only after the person approves it in System Settings ›
/// General › Device Management with their password; nothing here installs
/// anything silently. Identifiers are fixed per edition, so approving it
/// again replaces the earlier copy instead of adding a second one.
enum BrowserProtectionProfile {
    static func identifier(for edition: MacEdition) -> String {
        "app.hisn.profile.browsers.\(edition.rawValue)"
    }

    static func displayName(for edition: MacEdition) -> String {
        "\(edition.displayName) browser protection"
    }

    static func fileName(for edition: MacEdition) -> String {
        "\(edition.displayName)-Browser-Protection.mobileconfig"
    }

    /// Policy domains whose browsers have a native link to the app. The
    /// extension is forced only there: during a lock it fails closed when it
    /// cannot reach the app, so forcing it into a browser without a link
    /// would break that browser instead of protecting it.
    static var linkedPolicyDomains: Set<String> {
        Set(NativeMessagingInstaller.browsers.map(\.policyDomain))
    }

    /// What the profile sets for one policy domain.
    struct DomainPlan: Equatable {
        let domain: String
        let names: [String]
        let family: PrivateBrowsingFamily
        let extensionID: String?
        let updateURL: String?
    }

    /// One plan per policy domain, in catalogue order. Edge's channels share
    /// `com.microsoft.Edge`, so they share one plan.
    static func plan(browsers: [PrivateBrowsingBrowser], listing: ExtensionStoreListing,
                     linked: Set<String> = linkedPolicyDomains) -> [DomainPlan] {
        let wanted = Set(browsers.filter(\.canDisable).map(\.bundleID))
        var order: [String] = []
        var byDomain: [String: (names: [String], family: PrivateBrowsingFamily)] = [:]
        for entry in PrivateBrowsingCatalog.all where wanted.contains(entry.bundleID) && entry.canDisable {
            guard let domain = entry.policyDomain,
                  PrivateWindowsProfile.privateWindowSettings(for: entry.family) != nil else { continue }
            if byDomain[domain] == nil {
                order.append(domain)
                byDomain[domain] = ([], entry.family)
            }
            byDomain[domain]?.names.append(entry.name)
        }
        return order.compactMap { domain in
            guard let item = byDomain[domain] else { return nil }
            let install = item.family == .chromium && linked.contains(domain)
                ? listing.install(forPolicyDomain: domain) : nil
            return DomainPlan(domain: domain, names: item.names, family: item.family,
                              extensionID: install?.id, updateURL: install?.updateURL)
        }
    }

    /// The profile as a property list. Pure, so tests can read every key.
    static func makeProfile(edition: MacEdition, browsers: [PrivateBrowsingBrowser],
                            listing: ExtensionStoreListing,
                            linked: Set<String> = linkedPolicyDomains,
                            removalDisallowed: Bool = false) -> [String: Any] {
        let root = identifier(for: edition)
        let organization = edition.displayName
        var payloads: [[String: Any]] = []
        for item in plan(browsers: browsers, listing: listing, linked: linked) {
            guard var settings = PrivateWindowsProfile.privateWindowSettings(for: item.family) else { continue }
            let names = item.names.formatted(.list(type: .and))
            var description = "Turns off private windows in \(names)."
            if let id = item.extensionID, let url = item.updateURL {
                // The same shape `profile/make_profile.py` writes for one id,
                // without its `"*": blocked` entry: that blanket block is an
                // administrator's choice, not part of one person's approval.
                settings["ExtensionInstallForcelist"] = ["\(id);\(url)"]
                settings["ExtensionSettings"] = [
                    id: ["installation_mode": "force_installed",
                         "update_url": url,
                         "toolbar_pin": "force_pinned"],
                ]
                description = "Installs \(edition.displayName) in \(names) and turns off private windows there."
            }
            let payloadIdentifier = root + "." + item.domain
            var payload: [String: Any] = [
                "PayloadType": item.domain,
                "PayloadVersion": 1,
                "PayloadIdentifier": payloadIdentifier,
                "PayloadUUID": stableUUID(payloadIdentifier),
                "PayloadDisplayName": "\(displayName(for: edition)) — \(names)",
                "PayloadDescription": description,
                "PayloadOrganization": organization,
                "PayloadEnabled": true,
            ]
            for (key, value) in settings { payload[key] = value }
            payloads.append(payload)
        }
        let summary = listing.isPublished
            ? "Installs \(edition.displayName) in your browsers and turns off their private windows. Nothing else is changed."
            : "Turns off private windows in your browsers. Nothing else is changed."
        return [
            "PayloadType": "Configuration",
            "PayloadVersion": 1,
            "PayloadIdentifier": root,
            "PayloadUUID": stableUUID(root),
            "PayloadDisplayName": displayName(for: edition),
            "PayloadDescription": summary
                + " Remove it in System Settings › General › Device Management.",
            "PayloadOrganization": organization,
            "PayloadScope": "System",
            "PayloadRemovalDisallowed": removalDisallowed,
            "PayloadContent": payloads,
        ]
    }

    static func data(edition: MacEdition, browsers: [PrivateBrowsingBrowser],
                     listing: ExtensionStoreListing, removalDisallowed: Bool = false) throws -> Data {
        try PropertyListSerialization.data(
            fromPropertyList: makeProfile(edition: edition, browsers: browsers, listing: listing,
                                          removalDisallowed: removalDisallowed),
            format: .xml, options: 0)
    }

    /// A name-based UUID (version 5 layout over SHA-256), so the same edition
    /// and domain always get the same UUID.
    static func stableUUID(_ name: String) -> String {
        var bytes = Array(SHA256.hash(data: Data(("app.hisn.profile|" + name).utf8)).prefix(16))
        bytes[6] = (bytes[6] & 0x0F) | 0x50
        bytes[8] = (bytes[8] & 0x3F) | 0x80
        let uuid = UUID(uuid: (bytes[0], bytes[1], bytes[2], bytes[3], bytes[4], bytes[5],
                               bytes[6], bytes[7], bytes[8], bytes[9], bytes[10], bytes[11],
                               bytes[12], bytes[13], bytes[14], bytes[15]))
        return uuid.uuidString
    }

    /// Write the profile for the browsers on this Mac, hand it to macOS, and
    /// open Device Management, where the person approves it.
    @discardableResult
    static func openForInstallation(edition: MacEdition = .current,
                                    listing: ExtensionStoreListing = .current) throws -> URL {
        PrivateBrowsingStatus.invalidateCache()
        let browsers = PrivateBrowsingStatus.current(force: true).controllable
        guard !plan(browsers: browsers, listing: listing).isEmpty else {
            throw PrivateWindowsProfile.PrivateWindowsProfileError.noBrowser
        }
        let directory = FileManager.default.urls(for: .applicationSupportDirectory,
                                                 in: .userDomainMask)[0]
            .appendingPathComponent("Hisn", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let file = directory.appendingPathComponent(fileName(for: edition))
        try data(edition: edition, browsers: browsers, listing: listing,
                 removalDisallowed: ManagedMode.current().isManaged)
            .write(to: file, options: .atomic)
        // Opening the file registers it with System Settings ("Profile
        // downloaded"); the pane is where the person reviews and approves it.
        NSWorkspace.shared.open(file)
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { openDeviceManagement() }
        return file
    }

    static func openDeviceManagement() {
        if let url = URL(string: "x-apple.systempreferences:com.apple.Profiles-Settings.extension"),
           NSWorkspace.shared.open(url) { return }
        NSWorkspace.shared.open(URL(fileURLWithPath: "/System/Applications/System Settings.app"))
    }
}

/// Whether the browser-protection policy is in effect on this Mac, read from
/// forced (managed) preferences only — the same rule as
/// `PrivateBrowsingStatus.read`: a value the person set and could unset is
/// not protection.
struct BrowserProtectionStatus: Equatable {
    struct Browser: Identifiable, Equatable {
        let name: String
        let bundleID: String
        let policyDomain: String
        let family: PrivateBrowsingFamily
        let privateWindowsOff: Bool
        /// The store id this browser should be forced to install, when its
        /// store has one and it has a native link.
        let extensionID: String?
        /// The effective managed forcelist or ExtensionSettings installs it.
        let extensionForced: Bool

        var id: String { bundleID }
        var isProtected: Bool { privateWindowsOff && (extensionID == nil || extensionForced) }
    }

    let browsers: [Browser]
    let listing: ExtensionStoreListing

    var hasBrowser: Bool { !browsers.isEmpty }
    var isComplete: Bool { hasBrowser && browsers.allSatisfy(\.isProtected) }
    var unprotected: [Browser] { browsers.filter { !$0.isProtected } }
    /// Chromium browsers still waiting for a store listing before the
    /// extension can be installed by policy.
    var waitingForChromeStore: Bool {
        listing.chromeID == nil && browsers.contains {
            $0.family == .chromium && $0.policyDomain != ExtensionStoreListing.edgePolicyDomain
        }
    }
    var waitingForEdgeStore: Bool {
        listing.edgeID == nil && browsers.contains { $0.policyDomain == ExtensionStoreListing.edgePolicyDomain }
    }
    var installsExtension: Bool { browsers.contains { $0.extensionID != nil } }

    static func read(edition: MacEdition = .current,
                     listing: ExtensionStoreListing? = nil,
                     installed: (String) -> Bool = { bundleID in
                         NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleID) != nil
                     },
                     forced: (String, String) -> Any? = { key, domain in
                         guard CFPreferencesAppValueIsForced(key as CFString, domain as CFString) else {
                             return nil
                         }
                         return CFPreferencesCopyAppValue(key as CFString, domain as CFString)
                     },
                     linked: Set<String> = BrowserProtectionProfile.linkedPolicyDomains) -> BrowserProtectionStatus {
        let listing = listing ?? ExtensionStoreListing.read(edition: edition)
        var browsers: [Browser] = []
        for entry in PrivateBrowsingCatalog.all where entry.canDisable && installed(entry.bundleID) {
            guard let domain = entry.policyDomain,
                  PrivateWindowsProfile.privateWindowSettings(for: entry.family) != nil else { continue }
            let install = entry.family == .chromium && linked.contains(domain)
                ? listing.install(forPolicyDomain: domain) : nil
            let forcedInstall = install.map { wanted in
                SetupEvidence.extensionIsManaged(ids: [wanted.id],
                    settings: forced("ExtensionSettings", domain),
                    forceList: forced("ExtensionInstallForcelist", domain))
            } ?? false
            browsers.append(Browser(
                name: entry.name, bundleID: entry.bundleID, policyDomain: domain,
                family: entry.family,
                privateWindowsOff: PrivateBrowsingStatus.policyDisablesPrivateWindows(
                    bundleID: entry.bundleID, forced: forced),
                extensionID: install?.id, extensionForced: forcedInstall))
        }
        browsers.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        return BrowserProtectionStatus(browsers: browsers, listing: listing)
    }
}
