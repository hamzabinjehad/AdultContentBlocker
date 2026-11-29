import XCTest
@testable import Hisn

/// The private-window gap is the one bypass that can sit under a green
/// extension status. These tests pin the evidence rules and the narrow profile
/// without reading this Mac's real browser policy.
final class PrivateBrowsingTests: XCTestCase {

    private func installed(_ ids: Set<String>) -> (String) -> Bool {
        { ids.contains($0) }
    }

    private func status(installed ids: Set<String>,
                        forced: @escaping (String, String) -> Any? = { _, _ in nil },
                        extensionAllowed: @escaping (String) -> Bool? = { _ in nil })
        -> PrivateBrowsingStatus {
        PrivateBrowsingStatus.read(now: Date(timeIntervalSince1970: 1_800_000_000),
                                   installed: installed(ids),
                                   forced: forced,
                                   extensionAllowed: extensionAllowed)
    }

    func testInstalledBrowsersAreListedAndUncontrolledOnesAreNotCalledProtected() {
        let s = status(installed: ["com.google.Chrome", "net.imput.helium",
                                   "com.apple.Safari", "org.mozilla.firefox"])
        XCTAssertEqual(s.browsers.map(\.name),
                       ["Firefox", "Google Chrome", "Helium", "Safari"])
        XCTAssertEqual(s.open.map(\.name), ["Firefox", "Google Chrome", "Helium"])
        XCTAssertEqual(s.unsupported.map(\.name), ["Safari"])
        XCTAssertFalse(s.isCovered)
        XCTAssertEqual(s.openNames, "Firefox, Google Chrome, and Helium")
    }

    func testAForcedChromiumPolicyIsTheOnlyThingThatClosesChrome() {
        let open = status(installed: ["com.google.Chrome"])
        XCTAssertEqual(open.browsers.first?.state, .open)

        let closed = status(installed: ["com.google.Chrome"]) { key, domain in
            key == "IncognitoModeAvailability" && domain == "com.google.Chrome" ? 1 : nil
        }
        XCTAssertEqual(closed.browsers.first?.state, .disabled)
        XCTAssertTrue(closed.isCovered)
    }

    func testFirefoxNeedsEnterprisePoliciesEnabledAsWellAsThePrivateModeKey() {
        let withoutEnterprise = status(installed: ["org.mozilla.firefox"]) { key, _ in
            key == "DisablePrivateBrowsing" ? true : nil
        }
        XCTAssertEqual(withoutEnterprise.browsers.first?.state, .open)

        let complete = status(installed: ["org.mozilla.firefox"]) { key, _ in
            switch key {
            case "EnterprisePoliciesEnabled": return true
            case "DisablePrivateBrowsing": return true
            default: return nil
            }
        }
        XCTAssertEqual(complete.browsers.first?.state, .disabled)
    }

    func testAnExtensionAllowedInPrivateWindowsCountsAsCoveredButIsDistinctFromPolicy() {
        let s = status(installed: ["com.google.Chrome"]) { _ in true }
        XCTAssertEqual(s.browsers.first?.state, .extensionChecked)
        XCTAssertTrue(s.isCovered)
        XCTAssertEqual(s.extensionChecked.map(\.name), ["Google Chrome"])
    }

    /// Chrome's "On click" or "On specific sites" leaves the extension enabled
    /// and polling while it can check nothing. That heartbeat must not count.
    func testAnExtensionLimitedToSomeSitesIsNotACheckIn() throws {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        ExtensionPresence.recordLimited(browser: "com.google.Chrome", at: now, in: defaults)
        XCTAssertNil(ExtensionPresence.lastSeen(browser: "com.google.Chrome", in: defaults),
                     "a limited heartbeat leaves no check-in for the browser guard to trust")
        XCTAssertNil(defaults.object(forKey: ExtensionPresence.anyBrowserKey))
        let limited = defaults.object(forKey: ExtensionPresence.limitedKey) as? Date
        XCTAssertEqual(limited, now)

        XCTAssertTrue(ExtensionPresence.siteAccessLimited(lastSeen: nil, limitedSeen: now, now: now.addingTimeInterval(20)))
        XCTAssertFalse(ExtensionPresence.siteAccessLimited(lastSeen: now.addingTimeInterval(10), limitedSeen: now,
                                                           now: now.addingTimeInterval(20)),
                       "a later full check-in means access was restored")
        XCTAssertFalse(ExtensionPresence.siteAccessLimited(lastSeen: nil, limitedSeen: now,
                                                           now: now.addingTimeInterval(ExtensionPresence.incognitoFreshFor + 1)),
                       "an old answer says nothing about now")
        XCTAssertFalse(ExtensionPresence.siteAccessLimited(lastSeen: nil, limitedSeen: nil, now: now))

        let layer = ProtectionStatus.extensionLayer(lastSeen: now.addingTimeInterval(-30), limitedSeen: now,
                                                    now: now.addingTimeInterval(5))
        XCTAssertEqual(layer.state, .problem, "the Shield never calls a limited extension connected")
        XCTAssertEqual(ProtectionStatus.extensionLayer(lastSeen: now, limitedSeen: nil, now: now.addingTimeInterval(5)).state, .ok)
        XCTAssertFalse(BrowserGuardPolicy.extensionAlive(
            lastSeen: ExtensionPresence.lastSeen(browser: "com.google.Chrome", in: defaults), now: now),
            "so during a lock the browser is treated like one with the extension switched off")
    }

    func testTheExtensionIncognitoAnswerExpiresWithItsHeartbeat() throws {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        ExtensionPresence.record(browser: "com.google.Chrome", processID: 42,
                                 at: now, incognitoAllowed: false, in: defaults)
        XCTAssertEqual(ExtensionPresence.incognitoAllowed(
            browser: "com.google.Chrome", in: defaults, now: now), false)
        XCTAssertNil(ExtensionPresence.incognitoAllowed(
            browser: "com.google.Chrome", in: defaults,
            now: now.addingTimeInterval(ExtensionPresence.incognitoFreshFor + 1)),
            "a stale answer is not evidence about the current browser")
    }

    func testAnUnreadableOrOlderExtensionAnswerIsNotCoverage() {
        let s = status(installed: ["com.google.Chrome"]) { _ in nil }
        XCTAssertEqual(s.browsers.first?.state, .open)
        XCTAssertFalse(s.isCovered)
    }

    func testTheProfileForcesPrivateWindowsInChromiumAndFirefoxOnly() throws {
        let chrome = PrivateBrowsingBrowser(name: "Google Chrome",
            bundleID: "com.google.Chrome", family: .chromium,
            state: .open, canDisable: true)
        let firefox = PrivateBrowsingBrowser(name: "Firefox",
            bundleID: "org.mozilla.firefox", family: .firefox,
            state: .open, canDisable: true)
        let safari = PrivateBrowsingBrowser(name: "Safari",
            bundleID: "com.apple.Safari", family: .webKit,
            state: .unsupported, canDisable: false)

        let profile = PrivateWindowsProfile.makeProfile(browsers: [chrome, firefox, safari])
        XCTAssertEqual(profile["PayloadType"] as? String, "Configuration")
        XCTAssertEqual(profile["PayloadIdentifier"] as? String, "app.hisn.profile.incognito")
        XCTAssertEqual(profile["PayloadRemovalDisallowed"] as? Bool, false)
        let payloads = try XCTUnwrap(profile["PayloadContent"] as? [[String: Any]])
        XCTAssertEqual(payloads.count, 2)
        let chromePayload = try XCTUnwrap(payloads.first { $0["PayloadType"] as? String == "com.google.Chrome" })
        XCTAssertEqual(chromePayload["IncognitoModeAvailability"] as? Int, 1)
        let firefoxPayload = try XCTUnwrap(payloads.first { $0["PayloadType"] as? String == "org.mozilla.firefox" })
        XCTAssertEqual(firefoxPayload["EnterprisePoliciesEnabled"] as? Bool, true)
        XCTAssertEqual(firefoxPayload["DisablePrivateBrowsing"] as? Bool, true)
        XCTAssertFalse(payloads.contains { $0["PayloadType"] as? String == "com.apple.Safari" },
                       "Safari has no supported private-browsing profile key")

        let managed = PrivateWindowsProfile.makeProfile(browsers: [chrome],
                                                         removalDisallowed: true)
        XCTAssertEqual(managed["PayloadRemovalDisallowed"] as? Bool, true,
                       "a managed deployment adds the removal restriction to the narrow profile too")
    }

    func testAPrivateWindowGapIsPartOfTheProtectionStatus() {
        let open = PrivateBrowsingStatus(browsers: [
            PrivateBrowsingBrowser(name: "Google Chrome", bundleID: "com.google.Chrome",
                family: .chromium, state: .open, canDisable: true),
        ])
        let evidence = ProtectionEvidence(
            filter: .on(domainCount: 150_000), extensionLastSeen: Date(),
            privateBrowsing: open)
        let s = ProtectionStatus(evidence)
        XCTAssertEqual(s.level, .partial)
        XCTAssertEqual(s.headline, "Private windows are open")
        XCTAssertEqual(s.layers.first(where: { $0.id == "privateBrowsing" })?.action,
                       .privateBrowsing)
        XCTAssertTrue(s.summary.contains("Private windows"), s.summary)
    }

    func testAClosedGapDoesNotStopTheStatusBeingActive() {
        let closed = PrivateBrowsingStatus(browsers: [
            PrivateBrowsingBrowser(name: "Google Chrome", bundleID: "com.google.Chrome",
                family: .chromium, state: .disabled, canDisable: true),
        ])
        let s = ProtectionStatus(ProtectionEvidence(
            filter: .on(domainCount: 150_000), extensionLastSeen: Date(),
            privateBrowsing: closed))
        XCTAssertEqual(s.level, .active)
        XCTAssertEqual(s.headline, "Protection active")
        XCTAssertEqual(s.layers.first(where: { $0.id == "privateBrowsing" })?.state, .ok)
    }

    func testAnUnsupportedBrowserAloneDoesNotKeepTheMacPermanentlyPartial() {
        let safari = PrivateBrowsingStatus(browsers: [
            PrivateBrowsingBrowser(name: "Safari", bundleID: "com.apple.Safari",
                family: .webKit, state: .unsupported, canDisable: false),
        ])
        let s = ProtectionStatus(ProtectionEvidence(
            filter: .on(domainCount: 150_000), extensionLastSeen: Date(),
            privateBrowsing: safari))
        XCTAssertNil(s.layers.first(where: { $0.id == "privateBrowsing" }))
        XCTAssertEqual(s.level, .active)
    }
}

/// The guard's own question: does a managed policy turn private windows off
/// in this one browser?
final class PrivateWindowsPolicyForGuardTests: XCTestCase {
    func testOnlyAForcedPolicyCounts() {
        let chromeOff: (String, String) -> Any? = { key, domain in
            key == "IncognitoModeAvailability" && domain == "com.google.Chrome" ? NSNumber(value: 1) : nil
        }
        XCTAssertTrue(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.google.Chrome",
                                                                         forced: chromeOff))
        XCTAssertFalse(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.brave.Browser",
                                                                          forced: chromeOff))
        // 2 forces Incognito ON; only 1 disables it.
        XCTAssertFalse(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.google.Chrome",
            forced: { _, _ in NSNumber(value: 2) }))
        XCTAssertFalse(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.google.Chrome",
            forced: { _, _ in nil }))
    }

    func testEdgeIsReadFromItsOwnPolicyDomain() {
        XCTAssertTrue(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.microsoft.edgemac",
            forced: { key, domain in
                key == "IncognitoModeAvailability" && domain == "com.microsoft.Edge" ? NSNumber(value: 1) : nil
            }))
    }

    func testEdgeChannelsShareOnePolicyPayload() throws {
        let edges = ["com.microsoft.edgemac", "com.microsoft.edgemac.Beta"].map {
            PrivateBrowsingBrowser(name: $0, bundleID: $0, family: .chromium, state: .open, canDisable: true)
        }
        let profile = PrivateWindowsProfile.makeProfile(browsers: edges)
        let payloads = try XCTUnwrap(profile["PayloadContent"] as? [[String: Any]])
        XCTAssertEqual(payloads.count, 1, "duplicate payload identifiers make a profile invalid")
        XCTAssertEqual(payloads.first?["PayloadType"] as? String, "com.microsoft.Edge")
    }

    func testABrowserWithoutAKnownPolicyIsNeverDisabled() {
        XCTAssertFalse(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.example.fork",
            forced: { _, _ in NSNumber(value: 1) }))
        XCTAssertFalse(PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: "com.apple.Safari",
            forced: { _, _ in NSNumber(value: 1) }))
    }

    func testEveryLinkedBrowserHasAPolicyDomainTheGuardCanRead() {
        for browser in NativeMessagingInstaller.browsers {
            let entry = PrivateBrowsingCatalog.entry(for: browser.bundleID)
            XCTAssertNotNil(entry, "\(browser.bundleID) needs a private-window catalogue entry")
            XCTAssertEqual(entry?.policyDomain, browser.policyDomain, browser.bundleID)
        }
    }
}

/// "Protect your browsers": one profile per edition that turns private
/// windows off and, only when a real store id exists, installs the edition's
/// extension by policy. Every test injects the browsers and the policy reader.
final class BrowserProtectionProfileTests: XCTestCase {
    private let chromeID = String(repeating: "a", count: 32)
    private let edgeID = String(repeating: "b", count: 32)

    private func browsers(_ ids: Set<String>) -> [PrivateBrowsingBrowser] {
        PrivateBrowsingStatus.read(now: Date(timeIntervalSince1970: 1_800_000_000),
                                   installed: { ids.contains($0) },
                                   forced: { _, _ in nil },
                                   extensionAllowed: { _ in nil }).controllable
    }

    private let everyKind: Set<String> = [
        "com.google.Chrome", "com.microsoft.edgemac", "com.microsoft.edgemac.Beta",
        "com.brave.Browser", "net.imput.helium", "org.mozilla.firefox",
        "com.operasoftware.OperaGX", "com.apple.Safari",
    ]

    private func payloads(_ edition: MacEdition, _ listing: ExtensionStoreListing,
                          installed: Set<String>? = nil) throws -> [String: [String: Any]] {
        let profile = BrowserProtectionProfile.makeProfile(
            edition: edition, browsers: browsers(installed ?? everyKind), listing: listing)
        let content = try XCTUnwrap(profile["PayloadContent"] as? [[String: Any]])
        var byType: [String: [String: Any]] = [:]
        for payload in content {
            let type = try XCTUnwrap(payload["PayloadType"] as? String)
            XCTAssertNil(byType[type], "one payload per policy domain: \(type)")
            byType[type] = payload
        }
        return byType
    }

    func testWithoutStoreIDsOnlyPrivateWindowsAreTurnedOff() throws {
        for edition in [MacEdition.hisn, .unrot] {
            let byType = try payloads(edition, ExtensionStoreListing())
            XCTAssertEqual(Set(byType.keys), ["com.google.Chrome", "com.microsoft.Edge", "com.brave.Browser",
                                              "net.imput.helium", "org.mozilla.firefox",
                                              "com.operasoftware.OperaGX"])
            for (type, payload) in byType {
                XCTAssertNil(payload["ExtensionInstallForcelist"], type)
                XCTAssertNil(payload["ExtensionSettings"], type)
                if type == "org.mozilla.firefox" {
                    XCTAssertEqual(payload["DisablePrivateBrowsing"] as? Bool, true)
                    XCTAssertEqual(payload["EnterprisePoliciesEnabled"] as? Bool, true)
                } else {
                    XCTAssertEqual(payload["IncognitoModeAvailability"] as? Int, 1, type)
                }
            }
        }
    }

    func testAChromeStoreIDInstallsTheExtensionInLinkedChromiumBrowsersOnly() throws {
        let byType = try payloads(.hisn, ExtensionStoreListing(chromeID: chromeID))
        let entry = "\(chromeID);https://clients2.google.com/service/update2/crx"
        for type in ["com.google.Chrome", "com.brave.Browser", "net.imput.helium"] {
            let payload = try XCTUnwrap(byType[type])
            XCTAssertEqual(payload["ExtensionInstallForcelist"] as? [String], [entry], type)
            let settings = try XCTUnwrap(payload["ExtensionSettings"] as? [String: [String: String]], type)
            // Same per-id shape as profile/make_profile.py, without its blanket
            // "*": blocked, which would remove every other extension.
            XCTAssertEqual(settings, [chromeID: ["installation_mode": "force_installed",
                                                 "update_url": ExtensionStoreListing.chromeUpdateURL,
                                                 "toolbar_pin": "force_pinned"]])
            XCTAssertEqual(payload["IncognitoModeAvailability"] as? Int, 1)
        }
        // Edge never installs from the Chrome Web Store without MDM.
        XCTAssertNil(byType["com.microsoft.Edge"]?["ExtensionInstallForcelist"])
        XCTAssertNil(byType["com.microsoft.Edge"]?["ExtensionSettings"])
        XCTAssertNil(byType["org.mozilla.firefox"]?["ExtensionInstallForcelist"])
        // Opera GX has no native link: the extension would fail closed there.
        XCTAssertNil(byType["com.operasoftware.OperaGX"]?["ExtensionInstallForcelist"])
        XCTAssertEqual(byType["com.operasoftware.OperaGX"]?["IncognitoModeAvailability"] as? Int, 1)
    }

    func testEdgeUsesItsOwnAddOnsIDAndUpdateURL() throws {
        let byType = try payloads(.unrot, ExtensionStoreListing(chromeID: chromeID, edgeID: edgeID))
        let edge = try XCTUnwrap(byType["com.microsoft.Edge"])
        XCTAssertEqual(edge["ExtensionInstallForcelist"] as? [String],
                       ["\(edgeID);https://edge.microsoft.com/extensionwebstorebase/v1/crx"])
        XCTAssertEqual((edge["ExtensionSettings"] as? [String: [String: String]])?[edgeID]?["update_url"],
                       ExtensionStoreListing.edgeUpdateURL)
        XCTAssertEqual(byType["com.google.Chrome"]?["ExtensionInstallForcelist"] as? [String],
                       ["\(chromeID);\(ExtensionStoreListing.chromeUpdateURL)"])
        // An Edge id alone installs in Edge and nowhere else.
        let edgeOnly = try payloads(.unrot, ExtensionStoreListing(edgeID: edgeID))
        XCTAssertNotNil(edgeOnly["com.microsoft.Edge"]?["ExtensionInstallForcelist"])
        XCTAssertNil(edgeOnly["com.google.Chrome"]?["ExtensionInstallForcelist"])
    }

    func testOnlyInstalledBrowsersAreInTheProfile() throws {
        let byType = try payloads(.hisn, ExtensionStoreListing(chromeID: chromeID),
                                  installed: ["net.imput.helium", "com.apple.Safari"])
        XCTAssertEqual(Array(byType.keys), ["net.imput.helium"])
        let none = BrowserProtectionProfile.makeProfile(edition: .hisn, browsers: [],
                                                        listing: ExtensionStoreListing(chromeID: chromeID))
        XCTAssertEqual((none["PayloadContent"] as? [[String: Any]])?.count, 0)
    }

    func testEdgeChannelsShareOnePayloadThatNamesThemAll() throws {
        let byType = try payloads(.hisn, ExtensionStoreListing(edgeID: edgeID),
                                  installed: ["com.microsoft.edgemac", "com.microsoft.edgemac.Beta"])
        XCTAssertEqual(Array(byType.keys), ["com.microsoft.Edge"])
        let name = try XCTUnwrap(byType["com.microsoft.Edge"]?["PayloadDisplayName"] as? String)
        XCTAssertTrue(name.contains("Microsoft Edge") && name.contains("Microsoft Edge Beta"), name)
    }

    func testIdentifiersAreStablePerEditionSoApprovingAgainReplaces() throws {
        let installed = browsers(everyKind)
        func ids(_ edition: MacEdition, _ listing: ExtensionStoreListing) -> [String] {
            let profile = BrowserProtectionProfile.makeProfile(edition: edition, browsers: installed, listing: listing)
            let content = profile["PayloadContent"] as? [[String: Any]] ?? []
            return [profile["PayloadIdentifier"] as? String ?? "", profile["PayloadUUID"] as? String ?? ""]
                + content.flatMap { [$0["PayloadIdentifier"] as? String ?? "", $0["PayloadUUID"] as? String ?? ""] }
        }
        let first = ids(.hisn, ExtensionStoreListing())
        XCTAssertEqual(first, ids(.hisn, ExtensionStoreListing()))
        // Publishing later changes the content, not the identity.
        XCTAssertEqual(first, ids(.hisn, ExtensionStoreListing(chromeID: chromeID)))
        XCTAssertEqual(first[0], "app.hisn.profile.browsers.hisn")
        XCTAssertEqual(ids(.unrot, ExtensionStoreListing())[0], "app.hisn.profile.browsers.unrot")
        XCTAssertTrue(Set(first).isDisjoint(with: ids(.unrot, ExtensionStoreListing())))
        XCTAssertEqual(Set(first).count, first.count, "every identifier and UUID is unique")
        for uuid in stride(from: 1, to: first.count, by: 2) {
            XCTAssertNotNil(UUID(uuidString: first[uuid]), first[uuid])
        }
        XCTAssertNotEqual(BrowserProtectionProfile.identifier(for: .hisn), PrivateWindowsProfile.identifier)
    }

    func testTheProfileSerializesAndNamesTheEdition() throws {
        let data = try BrowserProtectionProfile.data(edition: .unrot, browsers: browsers(everyKind),
                                                     listing: ExtensionStoreListing(chromeID: chromeID))
        let plist = try XCTUnwrap(PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any])
        XCTAssertEqual(plist["PayloadType"] as? String, "Configuration")
        XCTAssertEqual(plist["PayloadDisplayName"] as? String, "Unlure browser protection")
        XCTAssertEqual(plist["PayloadRemovalDisallowed"] as? Bool, false)
    }

    func testNoExtensionEntryWithoutARealID() throws {
        for bad in ["", "abc", String(repeating: "z", count: 32), String(repeating: "A", count: 32),
                    String(repeating: "a", count: 31) + ";"] {
            let listing = ExtensionStoreListing(chromeID: bad, edgeID: bad)
            XCTAssertFalse(listing.isPublished, bad)
            let byType = try payloads(.hisn, listing)
            XCTAssertTrue(byType.values.allSatisfy { $0["ExtensionInstallForcelist"] == nil && $0["ExtensionSettings"] == nil }, bad)
        }
    }

    func testListingsAreReadPerEdition() {
        let info: [String: Any] = ["HisnExtensionStores": [
            "hisn": ["chrome": chromeID, "edge": ""],
            "unrot": ["chrome": "", "edge": edgeID],
        ]]
        XCTAssertEqual(ExtensionStoreListing.read(edition: .hisn, info: info), ExtensionStoreListing(chromeID: chromeID))
        XCTAssertEqual(ExtensionStoreListing.read(edition: .unrot, info: info), ExtensionStoreListing(edgeID: edgeID))
        XCTAssertFalse(ExtensionStoreListing.read(edition: .hisn, info: [:]).isPublished)
        XCTAssertFalse(ExtensionStoreListing.read(edition: .hisn, info: nil).isPublished)
    }

    func testTheShippedPlistHasBothEditionsAndEveryStoreIDCanReachTheApp() throws {
        let stores = try XCTUnwrap(Bundle.main.object(forInfoDictionaryKey: "HisnExtensionStores") as? [String: Any])
        let linked = Set(NativeMessagingInstaller.extensionIDs)
        for edition in [MacEdition.hisn, .unrot] {
            let entry = try XCTUnwrap(stores[edition.rawValue] as? [String: String], edition.rawValue)
            XCTAssertEqual(Set(entry.keys), ["chrome", "edge"])
            let listing = ExtensionStoreListing.read(edition: edition)
            for id in listing.ids {
                XCTAssertTrue(linked.contains(id), "\(id) must also be in HisnExtensionIDs")
            }
            for value in entry.values where !value.isEmpty {
                XCTAssertTrue(ExtensionStoreListing.isValidID(value), "malformed store id \(value)")
            }
        }
    }

    // MARK: Status

    private func forced(_ values: [String: [String: Any]]) -> (String, String) -> Any? {
        { key, domain in values[domain]?[key] }
    }

    func testStatusNeedsBothPartsWhenAStoreIDExists() {
        let listing = ExtensionStoreListing(chromeID: chromeID)
        let installed: (String) -> Bool = { $0 == "com.google.Chrome" }
        let privateOnly = BrowserProtectionStatus.read(edition: .hisn, listing: listing, installed: installed,
            forced: forced(["com.google.Chrome": ["IncognitoModeAvailability": NSNumber(value: 1)]]))
        XCTAssertEqual(privateOnly.browsers.first?.privateWindowsOff, true)
        XCTAssertEqual(privateOnly.browsers.first?.extensionForced, false)
        XCTAssertFalse(privateOnly.isComplete)
        XCTAssertTrue(privateOnly.installsExtension)

        let both = BrowserProtectionStatus.read(edition: .hisn, listing: listing, installed: installed,
            forced: forced(["com.google.Chrome": [
                "IncognitoModeAvailability": NSNumber(value: 1),
                "ExtensionInstallForcelist": ["\(chromeID);\(ExtensionStoreListing.chromeUpdateURL)"],
            ]]))
        XCTAssertTrue(both.isComplete)

        // Another extension's forcelist entry is not this edition's.
        let other = BrowserProtectionStatus.read(edition: .hisn, listing: listing, installed: installed,
            forced: forced(["com.google.Chrome": [
                "IncognitoModeAvailability": NSNumber(value: 1),
                "ExtensionInstallForcelist": ["\(edgeID);\(ExtensionStoreListing.chromeUpdateURL)"],
            ]]))
        XCTAssertFalse(other.isComplete)
    }

    func testWithoutAStoreIDPrivateWindowsAloneCompleteTheStep() {
        let status = BrowserProtectionStatus.read(edition: .unrot, listing: ExtensionStoreListing(),
            installed: { ["com.microsoft.edgemac", "com.microsoft.edgemac.Beta", "com.brave.Browser"].contains($0) },
            forced: forced(["com.microsoft.Edge": ["IncognitoModeAvailability": NSNumber(value: 1)],
                            "com.brave.Browser": ["IncognitoModeAvailability": NSNumber(value: 1)]]))
        XCTAssertEqual(status.browsers.count, 3)
        XCTAssertTrue(status.isComplete)
        XCTAssertTrue(status.waitingForChromeStore)
        XCTAssertFalse(status.installsExtension)
    }

    func testAPolicyThatIsNotForcedIsNotProtection() {
        // The reader returns only forced values; nothing forced means open.
        let status = BrowserProtectionStatus.read(edition: .hisn, listing: ExtensionStoreListing(chromeID: chromeID),
            installed: { $0 == "net.imput.helium" }, forced: { _, _ in nil })
        XCTAssertEqual(status.unprotected.map(\.bundleID), ["net.imput.helium"])
        XCTAssertFalse(status.isComplete)
        XCTAssertFalse(BrowserProtectionStatus.read(installed: { _ in false }, forced: { _, _ in nil }).hasBrowser)
    }

    // MARK: Setup step

    private func evidence(_ protection: BrowserProtectionStatus?) -> SetupEvidence {
        var e = SetupEvidence(isAdmin: false, hostsEntries: 0, partnerKeySet: true,
                              browsers: [BrowserSetup(name: "Chrome")], privateRelayOff: true,
                              screenTimeAdultFilter: true, systemFilterRunning: true)
        e.browserProtection = protection
        return e
    }

    func testTheSetupStepSaysWhatOneApprovalDoesInEachEdition() throws {
        let open = BrowserProtectionStatus.read(edition: .hisn, listing: ExtensionStoreListing(chromeID: chromeID),
            installed: { $0 == "com.google.Chrome" }, forced: { _, _ in nil })
        let hisn = SetupChecklist.protectBrowsersStep(open, edition: .hisn)
        XCTAssertEqual(hisn.id, .protectBrowsers)
        XCTAssertEqual(hisn.state, .todo)
        XCTAssertEqual(hisn.action, .protectBrowsers)
        XCTAssertTrue(hisn.detail.contains("installs Hisn in Google Chrome"), hisn.detail)
        XCTAssertTrue(hisn.detail.contains("Device Management"), hisn.detail)
        let unrot = SetupChecklist.protectBrowsersStep(open, edition: .unrot)
        XCTAssertTrue(unrot.detail.contains("installs Unlure"), unrot.detail)

        let unpublished = BrowserProtectionStatus.read(edition: .hisn, listing: ExtensionStoreListing(),
            installed: { $0 == "com.google.Chrome" }, forced: { _, _ in nil })
        let waiting = SetupChecklist.protectBrowsersStep(unpublished, edition: .hisn)
        XCTAssertTrue(waiting.detail.contains("Installing the extension automatically starts when Hisn is in the Chrome Web Store."),
                      waiting.detail)
        XCTAssertFalse(waiting.detail.contains("installs Hisn"), waiting.detail)
    }

    func testTheStepIsInTheFirstStageAndOnlyWhenABrowserCanTakeIt() throws {
        let done = BrowserProtectionStatus.read(edition: .hisn, listing: ExtensionStoreListing(),
            installed: { $0 == "com.google.Chrome" },
            forced: forced(["com.google.Chrome": ["IncognitoModeAvailability": NSNumber(value: 1)]]))
        let checklist = SetupChecklist(evidence(done))
        let step = try XCTUnwrap(checklist.steps.first { $0.id == .protectBrowsers })
        XCTAssertEqual(step.state, .done)
        XCTAssertNil(step.action)
        let setup = ProtectedSetup(checklist: checklist, administratorConfirmed: false, recoveryConfirmed: false)
        XCTAssertTrue(setup.stages.first { $0.id == .installation }?.steps.contains { $0.id == .protectBrowsers } == true)

        XCTAssertNil(SetupChecklist(evidence(nil)).steps.first { $0.id == .protectBrowsers })
        let none = BrowserProtectionStatus.read(installed: { _ in false }, forced: { _, _ in nil })
        XCTAssertNil(SetupChecklist(evidence(none)).steps.first { $0.id == .protectBrowsers })
    }
}
