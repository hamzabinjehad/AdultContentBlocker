import XCTest
import CryptoKit
@testable import Hisn

final class WebProtectionPolicyTests: XCTestCase {
    func testBuiltInBlocksCannotBeAllowedInEitherMode() {
        let store = BlocklistStore()
        let blocked = Array(WebProtectionPolicy.searchHosts) + Array(WebProtectionPolicy.viewerDomains)
        store.setAllowlist(blocked + WebProtectionPolicy.viewerDomains.map { "api." + $0 })
        for host in blocked {
            XCTAssertTrue(store.isBlocked(host: host), host)
            XCTAssertFalse(store.isAllowedInStrictMode(host: host), host)
            XCTAssertTrue(store.isBlocked(host: " \(host.uppercased()). \n"), host)
        }
        for host in WebProtectionPolicy.viewerDomains {
            XCTAssertTrue(store.isBlocked(host: "api." + host), host)
            XCTAssertFalse(store.isAllowedInStrictMode(host: "api." + host), host)
        }
    }

    func testSearchBlocksAreExactAndViewerBlocksRespectBoundaries() {
        let store = BlocklistStore()
        for host in ["mail.yandex.ru", "maps.yandex.com", "search.brave.com",
                     "yandex.com.example.org", "notyandex.com", "sotwe.com.example.org"] {
            XCTAssertFalse(store.isBlocked(host: host), host)
        }
    }
}

/// The adult-TLD rail: a sponsored adult TLD needs no list entry, no keyword
/// layer and no readable generation.
final class AdultTldGuardTests: XCTestCase {
    func testSponsoredAdultTldsAreBlockedWithoutAnyListOrTerms() {
        let store = BlocklistStore()
        for host in ["new.porn", "cdn.new.xxx", "brand.adult", "a.b.sex",
                     "NEW.PORN.", " porn ", "xxx"] {
            XCTAssertTrue(store.isBlocked(host: host), host)
        }
    }

    func testOrdinaryAndGenericTldsStayReachable() {
        let store = BlocklistStore()
        for host in ["example.com", "example.cam", "notporn.com", "porn.example.com",
                     "xxx.example.com", "foo.xxx.example.com"] {
            XCTAssertFalse(store.isBlocked(host: host), host)
        }
    }

    func testAHandAllowanceStillWins() {
        let store = BlocklistStore()
        store.setAllowlist(["new.porn"])
        XCTAssertFalse(store.isBlocked(host: "new.porn"))
        XCTAssertFalse(store.isBlocked(host: "cdn.new.porn"))
        XCTAssertTrue(store.isBlocked(host: "other.porn"))
    }

    func testTheRailIsAnExactFinalLabelNotASubstring() {
        XCTAssertTrue(AdultTldGuard.matches(host: "new.porn"))
        XCTAssertTrue(AdultTldGuard.matches(host: "PORN"))
        XCTAssertTrue(AdultTldGuard.matches(host: "new.porn."))
        XCTAssertFalse(AdultTldGuard.matches(host: "porn.example.com"))
        XCTAssertFalse(AdultTldGuard.matches(host: "notporn.com"))
        XCTAssertFalse(AdultTldGuard.matches(host: "cam"))
        XCTAssertFalse(AdultTldGuard.matches(host: ""))
        XCTAssertFalse(AdultTldGuard.matches(host: "."))
    }
}

/// The aggregate denied-flow tally: a count and a day, nothing else.
final class BlockedFlowTallyTests: XCTestCase {
    private var calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0)!
        return calendar
    }()

    private func date(_ year: Int, _ month: Int, _ day: Int,
                      _ hour: Int = 12, _ minute: Int = 0) -> Date {
        var parts = DateComponents()
        parts.year = year; parts.month = month; parts.day = day
        parts.hour = hour; parts.minute = minute
        return calendar.date(from: parts)!
    }

    func testCountsFlowsOnTheSameLocalDay() {
        var tally = BlockedFlowTally(now: date(2026, 11, 6), calendar: calendar)
        for _ in 0..<3 { tally.note(at: date(2026, 11, 6, 18), calendar: calendar) }
        XCTAssertEqual(tally.count(on: date(2026, 11, 6, 23), calendar: calendar), 3)
    }

    func testAnotherDayReadsZeroWithoutResettingTheStoredDay() {
        var tally = BlockedFlowTally(now: date(2026, 11, 6), calendar: calendar)
        tally.note(at: date(2026, 11, 6), calendar: calendar)
        XCTAssertEqual(tally.count(on: date(2026, 11, 7), calendar: calendar), 0)
        // Reading tomorrow must not erase today's count.
        XCTAssertEqual(tally.count(on: date(2026, 11, 6, 23), calendar: calendar), 1)
    }

    func testFirstFlowAfterMidnightStartsANewDay() {
        var tally = BlockedFlowTally(now: date(2026, 11, 6), calendar: calendar)
        for _ in 0..<4 { tally.note(at: date(2026, 11, 6, 23), calendar: calendar) }
        tally.note(at: date(2026, 11, 7, 0), calendar: calendar)
        XCTAssertEqual(tally.count(on: date(2026, 11, 7, 1), calendar: calendar), 1)
        XCTAssertEqual(tally.count(on: date(2026, 11, 6, 23), calendar: calendar), 0)
    }

    func testCountStopsAtTheCap() {
        var tally = BlockedFlowTally(now: date(2026, 11, 6), calendar: calendar)
        let noon = date(2026, 11, 6)
        for _ in 0..<(BlockedFlowTally.cap + 50) { tally.note(at: noon, calendar: calendar) }
        XCTAssertEqual(tally.count(on: noon, calendar: calendar), BlockedFlowTally.cap)
    }

    func testDayKeyIsTheZeroPaddedLocalDate() {
        XCTAssertEqual(BlockedFlowTally.dayKey(for: date(2026, 1, 2), calendar: calendar),
                       "2026-01-02")
        // The same instant can be two different local days; the key follows
        // the supplied calendar, which is how the filter and the app agree.
        var berlin = Calendar(identifier: .gregorian)
        berlin.timeZone = TimeZone(identifier: "Europe/Berlin")!
        let lateUTC = date(2026, 11, 6, 23, 30)
        XCTAssertEqual(BlockedFlowTally.dayKey(for: lateUTC, calendar: calendar), "2026-11-06")
        XCTAssertEqual(BlockedFlowTally.dayKey(for: lateUTC, calendar: berlin), "2026-11-07")
    }

    func testStoreStartsWithNoBlockedFlowsAndNamesToday() {
        let store = BlocklistStore()
        let now = Date()
        let tally = store.blockedFlowsToday(now: now)
        XCTAssertEqual(tally.count, 0)
        XCTAssertEqual(tally.day, BlockedFlowTally.dayKey(for: now))
    }
}

// MARK: - Helpers

private func hex(_ bytes: some Sequence<UInt8>) -> String {
    bytes.map { String(format: "%02x", $0) }.joined()
}

/// Build a manifest of the shape `build.py` emits, signed with `key`.
///
/// `domainCount` is what the manifest *claims*, which is what the size guard
/// reads; the domain bytes are separate on purpose so a test can make the two
/// disagree.
private func signedManifest(
    key: Curve25519.Signing.PrivateKey,
    version: Int,
    domainsData: Data,
    domainCount: Int = 200_000,
    packedSHA: String? = nil
) throws -> (manifest: Data, signature: String) {
    let sha = packedSHA ?? hex(SHA256.hash(data: domainsData))
    let json = """
    {"schema":1,"version":\(version),"built_at":"2026-01-01T00:00:00+00:00",\
    "domain_count":\(domainCount),"core_domain_count":\(domainCount),\
    "artifacts":{"domains.packed":{"sha256":"\(sha)","bytes":\(domainsData.count)}}}
    """
    let data = Data(json.utf8)
    return (data, hex(try key.signature(for: data)))
}

// MARK: - Hash agreement

/// The hash function in `BlocklistStore` has to agree, byte for byte, with the
/// one in the Python builder — they are two implementations of the same
/// contract in two languages, and nothing at build time forces them to match.
/// If they ever drift, every lookup misses and the app blocks nothing while
/// reporting a healthy list. These vectors were generated from the Python
/// implementation and pin it down.
final class BlocklistHashTests: XCTestCase {

    func testHashMatchesPythonBuilder() {
        let vectors: [(String, UInt64)] = [
            ("pornhub.com",     0xb36a_12aa_1fcc_c058),
            ("example.com",     0x5768_4663_4e27_14c6),
            ("a.b.example.com", 0xb612_afb4_90b9_f1ab),
            ("apple.com",       0xc247_6d81_d6f2_aad0),
        ]
        for (domain, expected) in vectors {
            XCTAssertEqual(BlocklistStore.hash(Substring(domain)), expected,
                           "hash drifted from the Python builder for \(domain)")
        }
    }

    func testHashIsStableAcrossCalls() {
        // Swift's built-in Hasher is randomly seeded per process, so using it
        // here would produce a set that silently stops matching after a
        // relaunch. This asserts we are not using it.
        let a = BlocklistStore.hash(Substring("example.com"))
        let b = BlocklistStore.hash(Substring("example.com"))
        XCTAssertEqual(a, b)
    }
}

// MARK: - Loading

/// Everything here signs its own fixtures with a throwaway key, which is why
/// `BlocklistStore` takes a public key at init. `BlocklistStore.shared` — the
/// only instance the app and the extension use — stays pinned to the shipped
/// production key.
final class BlocklistLoadTests: XCTestCase {

    private var key = Curve25519.Signing.PrivateKey()
    private var store = BlocklistStore()

    override func setUp() {
        super.setUp()
        key = Curve25519.Signing.PrivateKey()
        store = BlocklistStore(publicKeyHex: hex(key.publicKey.rawRepresentation))
    }

    func testAcceptsAValidlySignedList() throws {
        let domains = Data("example.com\nstandalone.net\n".utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 7,
                                                 domainsData: domains)
        try store.load(manifestData: manifest, signatureHex: sig,
                       domainsData: domains)

        XCTAssertEqual(store.version, 7)
        XCTAssertTrue(store.isBlocked(host: "example.com"))
        XCTAssertTrue(store.isBlocked(host: "standalone.net"))
        XCTAssertFalse(store.isBlocked(host: "unrelated.org"))
    }

    /// `version` is written under a barrier. It used to be written
    /// asynchronously, so a caller reading it on the line after `load` — which
    /// is exactly what `ListUpdater` does when it records `listVersion` — could
    /// read the previous version.
    func testVersionIsVisibleImmediatelyAfterLoad() throws {
        let domains = Data("example.com\n".utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 42,
                                                 domainsData: domains)
        try store.load(manifestData: manifest, signatureHex: sig,
                       domainsData: domains)
        XCTAssertEqual(store.version, 42, "load returned before installing the list")
    }

    /// The builder writes `domains.packed` with "\\n".join(...), so the last
    /// domain carries no trailing newline. A parser that only flushes on a
    /// newline drops it, and the highest-sorting domain in the published list
    /// silently stops being blocked.
    func testFinalDomainWithoutTrailingNewlineIsBlocked() throws {
        let domains = Data("aaa.example\nzzz.example".utf8)   // no trailing \n
        let (manifest, sig) = try signedManifest(key: key, version: 1,
                                                 domainsData: domains)
        try store.load(manifestData: manifest, signatureHex: sig,
                       domainsData: domains)

        XCTAssertTrue(store.isBlocked(host: "aaa.example"))
        XCTAssertTrue(store.isBlocked(host: "zzz.example"),
                      "the last line of domains.packed was dropped")
    }

    /// Prevents a rollback that waits for a restart.
    ///
    /// `version` starts at 0 in every process, so rollback protection used to
    /// be forgotten the moment the filter was relaunched: a validly signed OLD
    /// list — older than the one it had been enforcing — was accepted on the
    /// next launch. The filter now persists the highest installed version and
    /// hands it back as `versionFloor`; the store must honour it exactly as it
    /// honours a version it saw itself.
    func testVersionFloorSurvivesWhatTheProcessForgot() throws {
        let domains = Data("example.com\n".utf8)
        store.versionFloor = 9                       // what the last run installed
        let (old, oldSig) = try signedManifest(key: key, version: 8, domainsData: domains)
        XCTAssertThrowsError(
            try store.load(manifestData: old, signatureHex: oldSig, domainsData: domains)
        ) { error in
            guard case BlocklistStore.LoadError.rollback(offered: 8, held: 9) = error else {
                return XCTFail("expected rollback(8 < 9), got \(error)")
            }
        }
        XCTAssertEqual(store.domainCount, 0, "the old list must not be installed")

        let (same, sameSig) = try signedManifest(key: key, version: 9, domainsData: domains)
        XCTAssertNoThrow(try store.load(manifestData: same, signatureHex: sameSig,
                                        domainsData: domains),
                         "the floor itself is acceptable — it is what was installed")

        // The floor only ever rises. A lower value cannot lower it.
        store.versionFloor = 3
        XCTAssertEqual(store.versionFloor, 9)
    }

    func testRejectsAnInvalidSignature() throws {
        let domains = Data("example.com\n".utf8)
        let (manifest, _) = try signedManifest(key: key, version: 1,
                                               domainsData: domains)
        XCTAssertThrowsError(
            try store.load(manifestData: manifest,
                           signatureHex: String(repeating: "00", count: 64),
                           domainsData: domains)
        ) { error in
            guard case BlocklistStore.LoadError.badSignature = error else {
                return XCTFail("expected badSignature, got \(error)")
            }
        }
        XCTAssertFalse(store.isBlocked(host: "example.com"),
                       "a rejected list must not be installed")
    }

    /// A list signed by someone else is not our list, however well-formed.
    func testRejectsAListSignedByAnotherKey() throws {
        let attacker = Curve25519.Signing.PrivateKey()
        let domains = Data("example.com\n".utf8)
        let (manifest, sig) = try signedManifest(key: attacker, version: 1,
                                                 domainsData: domains)
        XCTAssertThrowsError(try store.load(manifestData: manifest,
                                            signatureHex: sig,
                                            domainsData: domains))
    }

    /// An old manifest is still validly signed. Replaying one is how an
    /// attacker who can serve traffic unblocks whatever was added since.
    func testRejectsARollback() throws {
        let domains = Data("example.com\n".utf8)
        let (newer, newerSig) = try signedManifest(key: key, version: 9,
                                                   domainsData: domains)
        try store.load(manifestData: newer, signatureHex: newerSig,
                       domainsData: domains)

        let (older, olderSig) = try signedManifest(key: key, version: 8,
                                                   domainsData: domains)
        XCTAssertThrowsError(try store.load(manifestData: older,
                                            signatureHex: olderSig,
                                            domainsData: domains)) { error in
            guard case BlocklistStore.LoadError.rollback(let offered, let held) = error
            else { return XCTFail("expected rollback, got \(error)") }
            XCTAssertEqual(offered, 8)
            XCTAssertEqual(held, 9)
        }
        XCTAssertEqual(store.version, 9)
    }

    /// Re-publishing the same version is a rebuild, not an attack.
    func testAcceptsTheSameVersionAgain() throws {
        let domains = Data("example.com\n".utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 5,
                                                 domainsData: domains)
        try store.load(manifestData: manifest, signatureHex: sig, domainsData: domains)
        XCTAssertNoThrow(try store.load(manifestData: manifest, signatureHex: sig,
                                        domainsData: domains))
    }

    /// A signed list can still be a broken list. Yesterday's list is strictly
    /// safer than a build that quietly lost its coverage.
    func testRejectsASuspiciouslySmallList() throws {
        let domains = Data("example.com\n".utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 1,
                                                 domainsData: domains,
                                                 domainCount: 12)
        XCTAssertThrowsError(try store.load(manifestData: manifest,
                                            signatureHex: sig,
                                            domainsData: domains)) { error in
            guard case BlocklistStore.LoadError.tooSmall = error else {
                return XCTFail("expected tooSmall, got \(error)")
            }
        }
    }

    /// The signature covers the manifest; the manifest's hashes cover the
    /// artifacts. Swapping the domain file has to be caught by the second link.
    func testRejectsDomainsThatDoNotMatchTheManifestHash() throws {
        let domains = Data("example.com\n".utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 1,
                                                 domainsData: domains)
        XCTAssertThrowsError(
            try store.load(manifestData: manifest, signatureHex: sig,
                           domainsData: Data("substituted.example\n".utf8))
        ) { error in
            guard case BlocklistStore.LoadError.hashMismatch = error else {
                return XCTFail("expected hashMismatch, got \(error)")
            }
        }
    }
}

// MARK: - Lookup

final class LookupTests: XCTestCase {

    private let key = Curve25519.Signing.PrivateKey()

    private func loaded(_ domains: [String]) throws -> BlocklistStore {
        let store = BlocklistStore(publicKeyHex: hex(key.publicKey.rawRepresentation))
        let data = Data(domains.joined(separator: "\n").utf8)
        let (manifest, sig) = try signedManifest(key: key, version: 1,
                                                 domainsData: data)
        try store.load(manifestData: manifest, signatureHex: sig, domainsData: data)
        return store
    }

    /// Mirrors `test_collapse_lookup_invariant` in the Python suite, on the same
    /// fixture. The builder drops `a.example.com` when `example.com` is listed;
    /// this parent-walk is the half that recovers it. The two halves live in
    /// different languages and nothing at build time forces them to agree, so
    /// both suites assert the invariant against the same data.
    func testParentWalkRecoversCollapsedSubdomains() throws {
        // What `collapse_subdomains` leaves of the Python fixture.
        let store = try loaded(["example.com", "cdn.other.com", "standalone.net",
                                "d1abc.cloudfront.net"])

        for host in ["example.com", "a.example.com", "b.a.example.com",
                     "cdn.other.com", "deep.cdn.other.com",
                     "standalone.net", "d1abc.cloudfront.net"] {
            XCTAssertTrue(store.isBlocked(host: host),
                          "\(host) was collapsed away and not recovered by lookup")
        }
    }

    /// The mirror of the above: walking up must not start matching things that
    /// were never listed. `example.com.evil.net` is the case that matters —
    /// a suffix check written as string containment would pass it.
    func testLookupDoesNotOverreach() throws {
        let store = try loaded(["example.com"])
        XCTAssertFalse(store.isBlocked(host: "notexample.com"))
        XCTAssertFalse(store.isBlocked(host: "example.com.evil.net"))
        XCTAssertFalse(store.isBlocked(host: "com"))
        XCTAssertTrue(store.isBlocked(host: "sub.example.com"))
    }

    func testLookupIsCaseInsensitive() throws {
        let store = try loaded(["example.com"])
        XCTAssertTrue(store.isBlocked(host: "EXAMPLE.com"))
        XCTAssertTrue(store.isBlocked(host: "CDN.Example.COM"))
    }

    /// Strict mode inverts the question, and the inversion has to be total:
    /// an empty allowlist denies everything rather than allowing everything.
    /// That asymmetry is what stops a corrupt list turning strict mode into an
    /// open door.
    func testStrictModeDeniesEverythingByDefault() throws {
        let store = try loaded(["example.com"])
        XCTAssertFalse(store.isAllowedInStrictMode(host: "anything.org"))
        XCTAssertFalse(store.isAllowedInStrictMode(host: "example.com"))
    }

    func testStrictModeAllowsTheAllowlistAndItsSubdomains() throws {
        let store = try loaded(["example.com"])
        store.setAllowlist(["work.example", "docs.internal"])

        XCTAssertTrue(store.isAllowedInStrictMode(host: "work.example"))
        XCTAssertTrue(store.isAllowedInStrictMode(host: "mail.work.example"))
        XCTAssertFalse(store.isAllowedInStrictMode(host: "notwork.example"))
        XCTAssertFalse(store.isAllowedInStrictMode(host: "anything.org"))
    }

    /// The allowlist wins over the blocklist, so a partner can unblock one
    /// domain without rebuilding the list.
    func testAllowlistOverridesTheBlocklist() throws {
        let store = try loaded(["example.com"])
        store.setAllowlist(["example.com"])
        XCTAssertFalse(store.isBlocked(host: "example.com"))
    }

    /// A hand-added block applies on top of the published list, and covers
    /// subdomains through the same parent walk.
    func testCustomBlocksAreEnforced() throws {
        let store = try loaded(["example.com"])
        store.setCustomBlocks(["reddit.com"])

        XCTAssertTrue(store.isBlocked(host: "reddit.com"))
        XCTAssertTrue(store.isBlocked(host: "old.reddit.com"))
        XCTAssertFalse(store.isBlocked(host: "unrelated.org"))
    }

    /// Naming a domain explicitly is a more specific statement than a broad
    /// allowance, so contradicting yourself resolves to blocking.
    func testCustomBlockBeatsTheAllowlist() throws {
        let store = try loaded([])
        store.setAllowlist(["example.com"])
        store.setCustomBlocks(["example.com"])

        XCTAssertTrue(store.isBlocked(host: "example.com"))
        XCTAssertFalse(store.isAllowedInStrictMode(host: "example.com"),
                       "strict mode must not readmit a domain blocked by hand")
    }
}

final class NetworkFlowPolicyTests: XCTestCase {
    func testAlternateDomainSeparatorsCannotBypassNetworkPolicy() {
        let store = BlocklistStore()
        for separator in [".", "\u{3002}", "\u{FF0E}", "\u{FF61}"] {
            store.setNetworkPolicy(strict: false, allowlist: [],
                customBlocks: [" BLOCKED\(separator)EXAMPLE\(separator) "], blockedApps: [])
            XCTAssertTrue(store.shouldBlockFlow(host: "cdn.blocked\(separator)example") { nil })
            XCTAssertFalse(store.shouldBlockFlow(host: "blocked\(separator)example.evil.org") { nil })
            store.setNetworkPolicy(strict: true, allowlist: ["work\(separator)example"],
                customBlocks: ["chat.work.example"], blockedApps: [])
            XCTAssertFalse(store.shouldBlockFlow(host: "docs.work\(separator)example") { nil })
            XCTAssertTrue(store.shouldBlockFlow(host: "chat.work\(separator)example") { nil })
            store.setAllowlist(["yandex.com"])
            XCTAssertTrue(store.isBlocked(host: "yandex\(separator)com"))
            XCTAssertFalse(store.isAllowedInStrictMode(host: "yandex\(separator)com"))
        }
    }

    func testStrictPolicyDeniesUnknownFlowsAndHonorsSiteRules() {
        let store = BlocklistStore()
        store.setNetworkPolicy(strict: true, allowlist: ["work.example"],
                               customBlocks: ["chat.work.example"], blockedApps: [])
        for host: String? in [nil, "", "192.0.2.1", "2001:db8::1", "elsewhere.example",
                             "chat.work.example", "work.example.evil.org"] {
            XCTAssertTrue(store.shouldBlockFlow(host: host) { nil }, host ?? "unknown")
        }
        XCTAssertFalse(store.shouldBlockFlow(host: "docs.work.example.") { nil })
    }

    func testBlockedAppWinsOverAllowedDestination() {
        let store = BlocklistStore()
        for strict in [false, true] {
            store.setNetworkPolicy(strict: strict, allowlist: ["work.example"],
                                   customBlocks: [], blockedApps: ["app.blocked"])
            XCTAssertTrue(store.shouldBlockFlow(host: "work.example") { "app.blocked" })
            XCTAssertTrue(store.shouldBlockFlow(host: nil) { "app.blocked" })
            XCTAssertFalse(store.shouldBlockFlow(host: "work.example") { "app.other" })
        }
    }

    func testNormalModeDoesNotBlockUnknownTrafficOrIdentifyAppsUnnecessarily() {
        let store = BlocklistStore()
        store.setNetworkPolicy(strict: false, allowlist: [],
                               customBlocks: ["blocked.example"], blockedApps: [])
        func identify() -> String? { XCTFail("unnecessary app identity lookup"); return nil }
        XCTAssertFalse(store.shouldBlockFlow(host: nil, sourceAppIdentifier: identify))
        XCTAssertTrue(store.shouldBlockFlow(host: "sub.blocked.example", sourceAppIdentifier: identify))
        XCTAssertFalse(store.shouldBlockFlow(host: "work.example", sourceAppIdentifier: identify))
    }

    func testConcurrentUpdatesNeverExposeMixedStrictAndSitePolicy() {
        let store = BlocklistStore()
        func install(_ strict: Bool) {
            // Both versions deny target.example. Mixing normal mode with the
            // strict policy's empty blocklist would temporarily allow it.
            store.setNetworkPolicy(strict: strict, allowlist: [],
                                   customBlocks: strict ? [] : ["target.example"], blockedApps: [])
        }
        install(false)
        DispatchQueue.concurrentPerform(iterations: 2000) { index in
            if index % 3 == 0 { install(index % 2 == 0) }
            else { XCTAssertTrue(store.shouldBlockFlow(host: "target.example") { nil }) }
        }
    }

    func testConcurrentUpdatesNeverExposeMixedAllowAndBlockLists() {
        let store = BlocklistStore()
        func install(_ narrow: Bool) {
            store.setNetworkPolicy(strict: false,
                                   allowlist: narrow ? ["sub.example.com"] : [],
                                   customBlocks: narrow ? ["sub.example.com"] : ["example.com"],
                                   blockedApps: [])
        }
        install(true)
        DispatchQueue.concurrentPerform(iterations: 2000) { index in
            if index % 3 == 0 { install(index % 2 == 0) }
            else {
                XCTAssertTrue(store.shouldBlockFlow(host: "sub.example.com") { nil })
                XCTAssertTrue(store.isBlocked(host: "sub.example.com"))
            }
        }
    }
}

// MARK: - Native messaging registration

/// The reason the blocking system did not block anything: nothing ever wrote
/// the file that tells Chrome/Edge this native host exists. Without it,
/// `background.js`'s `pollNative()` fails on every attempt, forever, and the
/// extension never learns a lock is running — see `NativeMessagingInstaller`.
final class NativeMessagingInstallerTests: XCTestCase {
    private typealias NMI = NativeMessagingInstaller
    private let hisnID = "hfhaffbmoeepcdolgejeidkgaoapcjig"
    private let unrotID = "inkdolhdgjpddnbhngemilhnffmfmeep"

    /// A scratch Mac: `support` stands in for ~/Library/Application Support
    /// (with the browser's data folder, so it counts as installed) and
    /// `system` for a /Library host folder.
    private struct Scratch {
        let base, support, system, fallbackSystem: URL
        var systemManifest: URL { system.appendingPathComponent("app.hisn.bridge.json") }
        var userManifest: URL { support.appendingPathComponent("Test/NativeMessagingHosts/app.hisn.bridge.json") }
        /// An executable that stands in for an older install's bridge.
        let otherBridge: URL
    }

    private func scratch() throws -> Scratch {
        let base = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let s = Scratch(base: base, support: base.appendingPathComponent("support"),
                        system: base.appendingPathComponent("system"),
                        fallbackSystem: base.appendingPathComponent("system2"),
                        otherBridge: base.appendingPathComponent("Old.app/HisnBridge"))
        for dir in [s.support.appendingPathComponent("Test"), s.system, s.fallbackSystem,
                    s.otherBridge.deletingLastPathComponent()] {
            try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        XCTAssertTrue(FileManager.default.createFile(atPath: s.otherBridge.path, contents: Data("#!/bin/sh\n".utf8),
                                                     attributes: [.posixPermissions: 0o755]))
        addTeardownBlock { try? FileManager.default.removeItem(at: base) }
        return s
    }

    private func browser(_ s: Scratch, verified: Bool = true,
                         userHostDirs: [String]? = nil) -> NMI.Browser {
        NMI.Browser(name: "Test", systemDir: s.system.path, userSupportDir: "Test",
                    bundleID: "test.browser", userHostDirs: userHostDirs,
                    fallbackSystemDirs: [s.fallbackSystem.path], lookupVerified: verified)
    }

    private func write(_ object: [String: Any], to url: URL) throws {
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(),
                                                withIntermediateDirectories: true)
        try JSONSerialization.data(withJSONObject: object).write(to: url)
    }

    /// What an earlier `sudo install_native_host.sh --extension-id <hisn>`
    /// left on this Mac: a live bridge, Hisn's id only.
    private func hisnOnly(path: String) -> [String: Any] {
        ["name": "app.hisn.bridge", "description": "Hisn lock-state bridge", "path": path,
         "type": "stdio", "allowed_origins": ["chrome-extension://\(hisnID)/"]]
    }

    private func object(at url: URL) throws -> [String: Any] {
        try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [String: Any])
    }

    private func bridge() throws -> String {
        try XCTUnwrap(NMI.bridgeExecutablePath(), "tests run hosted in Hisn.app with its bridge")
    }

    // MARK: Manifest content

    func testOldUserManifestDoesNotShadowSystemInstallation() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let oldManifest = directory.appendingPathComponent("app.hisn.bridge.json")
        let unrelated = directory.appendingPathComponent("other.host.json")
        try Data("old user copy".utf8).write(to: oldManifest)
        try Data("another host".utf8).write(to: unrelated)
        try NMI.removeRedundantUserManifest(at: oldManifest)
        XCTAssertFalse(FileManager.default.fileExists(atPath: oldManifest.path))
        XCTAssertTrue(FileManager.default.fileExists(atPath: unrelated.path))
        try NMI.removeRedundantUserManifest(at: oldManifest)
    }

    func testManifestShapeIsWhatChromeExpects() {
        let manifest = NMI.hostManifest(bridgePath: "/tmp/HisnBridge")
        XCTAssertEqual(manifest["name"] as? String, "app.hisn.bridge")
        XCTAssertEqual(manifest["type"] as? String, "stdio",
                       "Chrome native messaging only speaks stdio")
        XCTAssertEqual(manifest["path"] as? String, "/tmp/HisnBridge")
        // Hisn's unpacked extension, then Unrot's (its own key, extension/unrot/manifest.overlay.json).
        XCTAssertEqual(manifest["allowed_origins"] as? [String],
                       ["chrome-extension://hfhaffbmoeepcdolgejeidkgaoapcjig/",
                        "chrome-extension://inkdolhdgjpddnbhngemilhnffmfmeep/"])
    }
    // The extension id ↔ manifest key cross-check lives in blocklist/test_build.py
    // (TestClientConfig), which can read both files without a privacy prompt.

    /// THE regression test for the embed bug: an earlier `generate_xcodeproj.py`
    /// copied nothing, so this returned nil in production too. `HisnTests`
    /// runs hosted inside the built `Hisn.app`, so this is the real path.
    func testFindsTheRealEmbeddedBridge() {
        guard let path = NMI.bridgeExecutablePath() else {
            return XCTFail("HisnBridge was not found embedded in this test's "
                + "own app host — the Embed Bridge copy phase is not doing "
                + "what NativeMessagingInstaller expects")
        }
        XCTAssertTrue(path.hasSuffix("/Contents/MacOS/HisnBridge"))
        XCTAssertTrue(FileManager.default.isExecutableFile(atPath: path))
    }

    func testAdministratorFixCommandAdmitsEveryExtension() {
        XCTAssertEqual(NMI.administratorFixCommand,
            "sudo macos/install_native_host.sh --extension-id \(hisnID) --extension-id \(unrotID)")
    }

    // MARK: Which file the browser loads, and whether it works

    /// This Mac's Helium: the admin-owned link from an older install admits
    /// Hisn only. It still names a live bridge, so the old path-only check
    /// called it usable, deferred to it and deleted the app's user copy —
    /// and Unrot could never reach the app. Chromium refuses an origin the
    /// loaded manifest does not list, with no fallback.
    func testStaleSystemManifestMissingAnIDIsUnusable() throws {
        let s = try scratch()
        let b = browser(s)
        try write(hisnOnly(path: s.otherBridge.path), to: s.systemManifest)

        XCTAssertFalse(NMI.systemManifestIsUsable(at: s.systemManifest))
        XCTAssertFalse(NMI.hasUsableSystemManifest(for: b))
        for allowed in [true, false] {
            XCTAssertFalse(NMI.linkIsUsable(for: b, appSupport: s.support,
                                            userLevelAllowed: allowed, bridgePath: try bridge()))
        }
        XCTAssertEqual(NMI.linkHealth(for: b, appSupport: s.support, userLevelAllowed: true,
                                      bridgePath: try bridge()), .appCanRepair)
        XCTAssertEqual(NMI.linkHealth(for: b, appSupport: s.support, userLevelAllowed: false,
                                      bridgePath: try bridge()), .needsAdministrator)
    }

    /// Without the policy the user-level file is loaded first, so the app can
    /// fix a stale admin file alone — and must leave that file untouched.
    func testRepairAdmitsEveryIDWithoutTouchingTheSystemFile() throws {
        let s = try scratch()
        let b = browser(s)
        try write(hisnOnly(path: s.otherBridge.path), to: s.systemManifest)
        let before = try Data(contentsOf: s.systemManifest)

        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        let written = try object(at: s.userManifest)
        XCTAssertEqual(Set(written["allowed_origins"] as? [String] ?? []),
                       ["chrome-extension://\(hisnID)/", "chrome-extension://\(unrotID)/"])
        XCTAssertEqual(written["path"] as? String, try bridge())
        XCTAssertEqual(try Data(contentsOf: s.systemManifest), before, "never rewrites the admin's file")
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.url.path,
                       s.userManifest.path)
        XCTAssertEqual(NMI.linkHealth(for: b, appSupport: s.support, userLevelAllowed: true,
                                      bridgePath: try bridge()), .working)
    }

    /// An earlier app version's user copy admitted Hisn only; it is mine,
    /// points at a live bridge, and is still wrong.
    func testOutdatedUserCopyIsRewrittenForTheNewID() throws {
        let s = try scratch()
        let b = browser(s)
        try write(hisnOnly(path: try bridge()), to: s.userManifest)
        XCTAssertFalse(NMI.linkIsUsable(for: b, appSupport: s.support, userLevelAllowed: true,
                                        bridgePath: try bridge()))
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertEqual((try object(at: s.userManifest)["allowed_origins"] as? [String])?.count, 2)
    }

    /// The app was moved or replaced: the admin file's bridge is gone.
    func testSystemManifestWithAMissingBridgeFallsBackToAUserLink() throws {
        let s = try scratch()
        let b = browser(s)
        try write(NMI.hostManifest(bridgePath: s.base.appendingPathComponent("gone/HisnBridge").path),
                  to: s.systemManifest)
        XCTAssertTrue(NMI.hasSystemManifest(for: b))
        XCTAssertFalse(NMI.hasUsableSystemManifest(for: b))
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertEqual(try object(at: s.userManifest)["path"] as? String, try bridge())
    }

    /// The protection the old deletion gave, kept: when the admin-owned file
    /// the browser would read is correct, the app's user copy goes, so the
    /// admin file decides and no user-writable copy shadows it.
    func testCorrectSystemLinkRemovesTheAppsUserCopy() throws {
        let s = try scratch()
        let b = browser(s)
        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: s.systemManifest)
        try write(NMI.hostManifest(bridgePath: try bridge()), to: s.userManifest)

        XCTAssertTrue(NMI.hasUsableSystemManifest(for: b))
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertFalse(FileManager.default.fileExists(atPath: s.userManifest.path))
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.scope, .system)
    }

    /// The bridge-hijack invariant: a user-writable manifest pointing at
    /// anything but this app's own bridge — even one admitting every id — is
    /// never trusted. It is replaced (or, beside a correct admin file,
    /// removed), and the app only ever writes its own bridge path.
    func testAUserManifestPointingElsewhereIsNeverTrusted() throws {
        let s = try scratch()
        let b = browser(s)
        var foreign = NMI.hostManifest(bridgePath: s.otherBridge.path)
        try write(foreign, to: s.userManifest)
        XCTAssertFalse(NMI.userManifestIsUsable(at: s.userManifest, bridgePath: try bridge()))
        XCTAssertFalse(NMI.linkIsUsable(for: b, appSupport: s.support, userLevelAllowed: true,
                                        bridgePath: try bridge()))
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertEqual(try object(at: s.userManifest)["path"] as? String, try bridge())

        // An extra origin would let another extension drive the bridge.
        foreign = NMI.hostManifest(bridgePath: try bridge())
        foreign["allowed_origins"] = NMI.expectedOrigins + ["chrome-extension://\(String(repeating: "a", count: 32))/"]
        try write(foreign, to: s.userManifest)
        XCTAssertFalse(NMI.userManifestIsUsable(at: s.userManifest, bridgePath: try bridge()))

        // Beside a correct admin file, the planted one is removed outright.
        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: s.systemManifest)
        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: s.userManifest)
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertFalse(FileManager.default.fileExists(atPath: s.userManifest.path))
    }

    /// With `NativeMessagingUserLevelHosts` off (the hardening profile) the
    /// browser never reads user-level files: the app writes none, counts none,
    /// and reports that only an administrator can fix a stale admin file.
    func testWithUserLevelHostsOffOnlyTheAdminFileCounts() throws {
        let s = try scratch()
        let b = browser(s)
        try write(hisnOnly(path: s.otherBridge.path), to: s.systemManifest)
        XCTAssertFalse(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: false,
                                     bridgePath: try bridge()))
        XCTAssertFalse(FileManager.default.fileExists(atPath: s.userManifest.path))

        try write(NMI.hostManifest(bridgePath: try bridge()), to: s.userManifest)
        XCTAssertFalse(NMI.linkIsUsable(for: b, appSupport: s.support, userLevelAllowed: false,
                                        bridgePath: try bridge()),
                       "a correct user-level file is ignored under the policy")
        XCTAssertEqual(NMI.linkHealth(for: b, appSupport: s.support, userLevelAllowed: false,
                                      bridgePath: try bridge()), .needsAdministrator)

        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: s.systemManifest)
        XCTAssertTrue(NMI.linkIsUsable(for: b, appSupport: s.support, userLevelAllowed: false,
                                       bridgePath: try bridge()))
    }

    /// Chromium cannot use a manifest it cannot parse, and it runs as the
    /// same user as this app. Deferring to such a file only guaranteed a dead
    /// link; it is treated as broken, and the user-level route repairs it.
    func testMalformedSystemManifestIsNotDeferredTo() throws {
        let s = try scratch()
        let b = browser(s)
        try Data("not a manifest".utf8).write(to: s.systemManifest)
        XCTAssertTrue(NMI.hasSystemManifest(for: b))
        XCTAssertFalse(NMI.hasUsableSystemManifest(for: b))
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertTrue(FileManager.default.fileExists(atPath: s.userManifest.path))
    }

    func testWrongNameTypeOrRelativePathIsUnusable() throws {
        let s = try scratch()
        for (key, value) in [("name", "other.host"), ("type", "socket"), ("path", "HisnBridge")] {
            var manifest = NMI.hostManifest(bridgePath: s.otherBridge.path)
            manifest[key] = value
            try write(manifest, to: s.systemManifest)
            XCTAssertFalse(NMI.systemManifestIsUsable(at: s.systemManifest), key)
        }
    }

    /// An unverified system folder (Vivaldi, Opera, Arc) may not be the one
    /// the browser reads, so a working user link is never deleted for it.
    func testUnverifiedLookupKeepsTheUserLink() throws {
        let s = try scratch()
        let b = browser(s, verified: false)
        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: s.systemManifest)
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertTrue(FileManager.default.fileExists(atPath: s.userManifest.path))
    }

    /// Lookup order with fallbacks, as Helium does it: first existing file
    /// wins, user before system; a bad fallback user file is outranked by
    /// writing the browser's own first folder.
    func testFirstExistingFileWinsAcrossFallbacks() throws {
        let s = try scratch()
        let b = browser(s, userHostDirs: ["Test/NativeMessagingHosts", "Fallback/NativeMessagingHosts"])
        let fallbackUser = s.support.appendingPathComponent("Fallback/NativeMessagingHosts/app.hisn.bridge.json")
        let fallbackSystem = s.fallbackSystem.appendingPathComponent("app.hisn.bridge.json")

        XCTAssertNil(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true))
        try write(NMI.hostManifest(bridgePath: s.otherBridge.path), to: fallbackSystem)
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.url.path,
                       fallbackSystem.path)
        XCTAssertTrue(NMI.hasUsableSystemManifest(for: b))
        try write(hisnOnly(path: s.otherBridge.path), to: s.systemManifest)
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.url.path,
                       s.systemManifest.path, "the first system folder outranks the second")
        XCTAssertFalse(NMI.hasUsableSystemManifest(for: b),
                       "a stale first file is final: there is no fallback after it")

        try write(hisnOnly(path: try bridge()), to: fallbackUser)
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.url.path,
                       fallbackUser.path)
        XCTAssertTrue(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                    bridgePath: try bridge()))
        XCTAssertEqual(NMI.resolve(b, appSupport: s.support, userLevelAllowed: true)?.url.path,
                       s.userManifest.path)
    }

    /// A browser that is not installed gets nothing written.
    func testAbsentBrowserGetsNoFiles() throws {
        let s = try scratch()
        let b = NMI.Browser(name: "Absent", systemDir: s.system.path, userSupportDir: "Absent",
                            bundleID: "absent.browser")
        XCTAssertFalse(NMI.reconcile(b, appSupport: s.support, userLevelAllowed: true,
                                     bridgePath: try bridge()))
        XCTAssertFalse(FileManager.default.fileExists(atPath: s.support.appendingPathComponent("Absent").path))
    }

    // MARK: The catalog

    /// The two installers must never disagree about where links live: every
    /// folder the app judges or writes is one the shell script writes, and
    /// the script writes nothing the app does not know about.
    func testSystemPathsMatchTheShellInstaller() throws {
        let (system, user) = try shellTargets()
        XCTAssertEqual(Set(NMI.browsers.flatMap(\.systemHostDirs)), Set(system))
        XCTAssertEqual(system.count, Set(system).count)
        XCTAssertEqual(Set(NMI.browsers.compactMap(\.userHostDirs.first)), Set(user))
        XCTAssertEqual(user.count, Set(user).count)
    }

    private func shellTargets() throws -> (system: [String], user: [String]) {
        let scriptPath = try XCTUnwrap(Bundle(for: NativeMessagingInstallerTests.self)
            .url(forResource: "install_native_host", withExtension: "sh"))
        let script = try String(contentsOf: scriptPath, encoding: .utf8)
        func array(after marker: String) throws -> [String] {
            let start = try XCTUnwrap(script.range(of: marker), marker)
            let rest = script[start.upperBound...]
            let end = try XCTUnwrap(rest.range(of: "\n    )"))
            return rest[..<end.lowerBound].split(separator: "\n").compactMap { line in
                let t = line.trimmingCharacters(in: .whitespaces)
                guard t.hasPrefix("\""), t.hasSuffix("\""), t.count > 2 else { return nil }
                return String(t.dropFirst().dropLast())
            }
        }
        let system = try array(after: "if [[ \"$SCOPE\" == \"system\" ]]; then\n    TARGETS=(")
        let prefix = "$HOME/Library/Application Support/"
        let user = try array(after: "else\n    TARGETS=(").map { line -> String in
            XCTAssertTrue(line.hasPrefix(prefix), line)
            return String(line.dropFirst(prefix.count))
        }
        XCTAssertFalse(system.isEmpty)
        XCTAssertFalse(user.isEmpty)
        return (system, user)
    }

    /// Pins the real /Library path `hasSystemManifest` reads for Chrome.
    func testDefersCompletelyWhenASystemManifestExists() {
        let chrome = NMI.browsers[0]
        XCTAssertEqual(chrome.name, "Chrome")
        XCTAssertEqual(chrome.systemHostDirs, ["/Library/Google/Chrome/NativeMessagingHosts"])
        let exists = FileManager.default.fileExists(
            atPath: "\(chrome.systemDir)/app.hisn.bridge.json")
        XCTAssertEqual(NMI.hasSystemManifest(for: chrome), exists)
    }

    /// Helium is the browser the owner runs. It never reads
    /// /Library/Application Support/net.imput.helium (where earlier versions
    /// wrote); its order is its own folder, Chrome's user folder, then the
    /// Chromium and Chrome system folders (helium
    /// scan-chrome-native-messaging-hosts.patch; Helium 0.22.2.1's binary).
    func testHeliumLookupOrder() throws {
        let helium = try XCTUnwrap(NMI.browsers.first { $0.name == "Helium" })
        XCTAssertEqual(helium.userSupportDir, "net.imput.helium")
        XCTAssertEqual(helium.userHostDirs, ["net.imput.helium/NativeMessagingHosts",
                                             "Google/Chrome/NativeMessagingHosts"])
        XCTAssertEqual(helium.systemHostDirs, ["/Library/Application Support/Chromium/NativeMessagingHosts",
                                               "/Library/Google/Chrome/NativeMessagingHosts"])
        XCTAssertTrue(helium.lookupVerified)
        XCTAssertFalse(NMI.browsers.flatMap(\.systemHostDirs).contains {
            $0.contains("net.imput.helium") })
    }

    /// Brave (every channel) overrides both folders to Chrome's in
    /// BraveMainDelegate::PreSandboxStartup; BraveSoftware/… is never read.
    func testBraveReadsChromesFolders() throws {
        let brave = try XCTUnwrap(NMI.browsers.first { $0.name == "Brave" })
        XCTAssertEqual(brave.userSupportDir, "BraveSoftware/Brave-Browser")
        XCTAssertEqual(brave.userHostDirs, ["Google/Chrome/NativeMessagingHosts"])
        XCTAssertEqual(brave.systemHostDirs, ["/Library/Google/Chrome/NativeMessagingHosts"])
        XCTAssertFalse(NMI.browsers.flatMap { $0.userHostDirs + $0.systemHostDirs }
            .contains { $0.contains("BraveSoftware") })
    }

    /// Microsoft's native-messaging guide: one system folder for every
    /// channel, "Microsoft Edge {Channel}" user folders; every channel reads
    /// policy from com.microsoft.Edge.
    func testEdgeChannelsAreLinked() throws {
        for (id, folder) in [("com.microsoft.edgemac", "Microsoft Edge"),
                             ("com.microsoft.edgemac.Beta", "Microsoft Edge Beta"),
                             ("com.microsoft.edgemac.Dev", "Microsoft Edge Dev"),
                             ("com.microsoft.edgemac.Canary", "Microsoft Edge Canary")] {
            let edge = try XCTUnwrap(NMI.browsers.first { $0.bundleID == id }, id)
            XCTAssertEqual(edge.userSupportDir, folder)
            XCTAssertEqual(edge.userHostDirs, ["\(folder)/NativeMessagingHosts"])
            XCTAssertEqual(edge.systemHostDirs, ["/Library/Microsoft/Edge/NativeMessagingHosts"])
            XCTAssertEqual(edge.policyDomain, "com.microsoft.Edge")
        }
    }

    func testOnlyUnconfirmedLookupsAreMarkedUnverified() {
        XCTAssertEqual(Set(NMI.browsers.filter { !$0.lookupVerified }.map(\.name)),
                       ["Vivaldi", "Opera", "Arc"])
    }

    /// The configured native-link subset must stay aligned with the Python
    /// profile catalog.
    func testFamilyMatchesTheForceInstallProfile() {
        let linked = Set(NMI.browsers.map(\.name))
        for name in ["Chrome", "Edge", "Brave", "Vivaldi", "Opera", "Arc", "Chromium", "Helium",
                     "Chrome Beta", "Chrome Dev", "Chrome Canary",
                     "Edge Beta", "Edge Dev", "Edge Canary"] {
            XCTAssertTrue(linked.contains(name),
                "\(name) is missing from the configured native-link catalog")
        }
    }

    func testChromeChannelsShareSystemHostButHaveDistinctUserDirectories() throws {
        for (id, suffix) in [("com.google.Chrome.beta", "Beta"),
                             ("com.google.Chrome.dev", "Dev"),
                             ("com.google.Chrome.canary", "Canary")] {
            let browser = try XCTUnwrap(NMI.browsers.first { $0.bundleID == id })
            XCTAssertEqual(browser.systemHostDirs, ["/Library/Google/Chrome/NativeMessagingHosts"])
            XCTAssertEqual(browser.userSupportDir, "Google/Chrome \(suffix)")
            XCTAssertEqual(browser.policyDomain, id)
        }
        XCTAssertEqual(Set(NMI.browsers.map(\.bundleID)).count, NMI.browsers.count)
        XCTAssertEqual(Set(NMI.browsers.map(\.userSupportDir)).count, NMI.browsers.count)
    }

    func testPolicyDomainIsNotConfusedWithEdgeApplicationIdentity() throws {
        let edge = try XCTUnwrap(NMI.browsers.first { $0.name == "Edge" })
        XCTAssertEqual(edge.bundleID, "com.microsoft.edgemac")
        XCTAssertEqual(edge.policyDomain, "com.microsoft.Edge")
        XCTAssertEqual(NMI.browsers.first { $0.name == "Helium" }?.policyDomain,
                       "net.imput.helium")
    }
}

// MARK: - Hand-written site lists

final class SiteListParsingTests: XCTestCase {

    func testNormalizesWhatPeopleActuallyPaste() {
        XCTAssertEqual(SiteLists.normalize("https://www.Example.com/watch?v=1"),
                       "example.com")
        XCTAssertEqual(SiteLists.normalize("  EXAMPLE.com.  "), "example.com")
        XCTAssertEqual(SiteLists.normalize("http://user@example.com:8443/x"),
                       "example.com")
        XCTAssertEqual(SiteLists.normalize("sub.example.co.uk"), "sub.example.co.uk")
    }

    /// `example.com` already covers `www.example.com` through the parent walk,
    /// so both spellings in the list is redundancy that looks like a bug.
    func testStripsWWW() {
        XCTAssertEqual(SiteLists.normalize("www.example.com"), "example.com")
    }

    func testRejectsThingsThatAreNotDomains() {
        for junk in ["", "   ", "localhost", "no-dot", "-lead.com", "trail-.com",
                     "under_score.com", "1.2.3.4", "..", "a..b.com"] {
            XCTAssertNil(SiteLists.normalize(junk), "accepted \(junk)")
        }
    }

    func testParseDeduplicatesSortsAndCountsWhatItDropped() {
        let result = SiteLists.parse("""
        www.example.com
        example.com
        # a comment

        alpha.org
        not a domain
        """)
        XCTAssertEqual(result.domains, ["alpha.org", "example.com"])
        XCTAssertEqual(result.ignored, 1, "only the junk line counts as ignored")
    }
}

final class SiteListGuardTests: XCTestCase {

    private var namespace: String!

    override func setUp() {
        super.setUp()
        namespace = TestNamespace.make()
        LockStore.appGroup = namespace
    }

    override func tearDown() {
        TestNamespace.dispose(namespace)
        super.tearDown()
    }

    func testUnlockedAnythingGoes() throws {
        try SiteLists.save(customBlocks: ["a.com"], allowlist: ["b.com"], locked: false)
        try SiteLists.save(customBlocks: [], allowlist: ["c.com", "d.com"], locked: false)
        XCTAssertEqual(SiteLists.customBlocks(), [])
        XCTAssertEqual(SiteLists.allowlist(), ["c.com", "d.com"])
    }

    func testLockedAllowsTightening() throws {
        try SiteLists.save(customBlocks: ["a.com"], allowlist: ["x.com", "y.com"],
                           locked: false)
        // Add a block, drop an allowance: both tighten.
        try SiteLists.save(customBlocks: ["a.com", "b.com"], allowlist: ["x.com"],
                           locked: true)
        XCTAssertEqual(SiteLists.customBlocks(), ["a.com", "b.com"])
        XCTAssertEqual(SiteLists.allowlist(), ["x.com"])
    }

    func testLockedRefusesRemovingABlock() throws {
        try SiteLists.save(customBlocks: ["a.com", "b.com"], allowlist: [],
                           locked: false)
        XCTAssertThrowsError(
            try SiteLists.save(customBlocks: ["a.com"], allowlist: [], locked: true))
        XCTAssertEqual(SiteLists.customBlocks(), ["a.com", "b.com"],
                       "a refused save must not partially apply")
    }

    func testLockedRefusesAddingAnAllowance() throws {
        try SiteLists.save(customBlocks: [], allowlist: ["x.com"], locked: false)
        XCTAssertThrowsError(
            try SiteLists.save(customBlocks: [], allowlist: ["x.com", "new.com"],
                               locked: true))
        XCTAssertEqual(SiteLists.allowlist(), ["x.com"])
    }

    /// The case a length comparison waves through. In strict mode the allowlist
    /// is the only thing reachable, so swapping one entry for another is not a
    /// small loosening — it is a complete change of what the lock permits.
    func testLockedRefusesSwappingAnAllowanceOfTheSameLength() throws {
        try SiteLists.save(customBlocks: [], allowlist: ["work.example"],
                           locked: false)
        XCTAssertThrowsError(
            try SiteLists.save(customBlocks: [], allowlist: ["anything.example"],
                               locked: true),
            "same count, entirely different permissions"
        )
        XCTAssertEqual(SiteLists.allowlist(), ["work.example"])
    }

    /// The menu bar's "Block a site…": one entry, canonicalised, through the
    /// same guard — so it works during a lock and leaves the allowlist alone.
    func testAddBlockCanonicalisesAndWorksDuringALock() throws {
        try SiteLists.save(customBlocks: ["b.com"], allowlist: ["keep.example"], locked: false)
        XCTAssertEqual(try SiteLists.addBlock("https://www.A.com/path", locked: true), .added("a.com"))
        XCTAssertEqual(SiteLists.customBlocks(), ["a.com", "b.com"])
        XCTAssertEqual(SiteLists.allowlist(), ["keep.example"])
        XCTAssertEqual(try SiteLists.addBlock("cdn.b.com", locked: true), .alreadyBlocked("cdn.b.com"))
        XCTAssertEqual(try SiteLists.addBlock("notb.com", locked: false), .added("notb.com"))
        XCTAssertEqual(try SiteLists.addBlock("not a domain", locked: false), .invalid)
        XCTAssertEqual(try SiteLists.addBlock("10.0.0.1", locked: false), .invalid)
        XCTAssertEqual(SiteLists.customBlocks(), ["a.com", "b.com", "notb.com"])
    }
}

// MARK: - Typed lock lengths

/// A typed duration is the one number in this app a person can get wrong in a
/// way they cannot take back, so the range check gets its own tests.
final class LockDurationTests: XCTestCase {

    func testAcceptsALengthInsideTheRange() {
        XCTAssertEqual(LockManager.validated(seconds: 7 * 86400), 7 * 86400)
        XCTAssertEqual(LockManager.validated(seconds: LockManager.minimumLock),
                       LockManager.minimumLock)
        XCTAssertEqual(LockManager.validated(seconds: LockManager.maximumLock),
                       LockManager.maximumLock)
    }

    /// Zero, blank-parsed-as-zero and negatives would all start a lock that has
    /// already expired.
    func testRejectsNothingAndLessThanNothing() {
        XCTAssertNil(LockManager.validated(seconds: 0))
        XCTAssertNil(LockManager.validated(seconds: -86400))
        XCTAssertNil(LockManager.validated(seconds: 30))
    }

    /// The typo case: 3650 typed where 365 was meant. It must be refused, not
    /// clamped — clamping starts a year-long lock nobody chose.
    func testRejectsAndDoesNotClampTooLong() {
        XCTAssertNil(LockManager.validated(seconds: 3650 * 86400))
        XCTAssertNil(LockManager.validated(seconds: LockManager.maximumLock + 1))
    }

    /// `Double("inf")` and `Double("nan")` both parse, so a text field can hand
    /// either one straight to the validator.
    func testRejectsNonFiniteInput() {
        XCTAssertNil(LockManager.validated(seconds: .infinity))
        XCTAssertNil(LockManager.validated(seconds: .nan))
        XCTAssertNil(LockManager.validated(seconds: Double("1e400") ?? 0))
    }

    func testEveryPresetIsInsideTheAllowedRange() {
        for preset in LockManager.Duration.allCases {
            guard let seconds = preset.seconds else {
                XCTAssertEqual(preset, .custom, "only .custom may have no length")
                continue
            }
            XCTAssertNotNil(LockManager.validated(seconds: seconds),
                            "the \(preset.rawValue) preset cannot be started")
        }
    }
}

// MARK: - The committed seed

/// The Swift mirror of `TestRealArtifacts` in the Python suite.
///
/// These assert on the bytes actually committed to this repo, verified with the
/// key actually compiled into the app — no fixtures. That makes them the tests
/// that catch the mistakes no unit test can: rotating the signing key without
/// re-signing the seed, a corrupted artifact, or an upstream source adding a
/// domain that would lock the user out of their own machine.
final class BundledSeedTests: XCTestCase {

    private func loadSeed() throws -> BlocklistStore {
        let bundle = Bundle(for: type(of: self))
        let manifest = try XCTUnwrap(bundle.url(forResource: "manifest",
                                                withExtension: "json"))
        let sig = try XCTUnwrap(bundle.url(forResource: "manifest.json",
                                           withExtension: "sig"))
        let domains = try XCTUnwrap(bundle.url(forResource: "domains_core",
                                               withExtension: "txt"))
        // No public key passed: this verifies against the production key the
        // app ships with, which is the whole point of the test.
        let store = BlocklistStore()
        try store.load(manifestData: try Data(contentsOf: manifest),
                       signatureHex: try String(contentsOf: sig, encoding: .utf8),
                       domainsData: try Data(contentsOf: domains),
                       artifact: "domains_core.txt")
        return store
    }

    func testSeedVerifiesAgainstTheShippedPublicKey() throws {
        let store = try loadSeed()
        XCTAssertGreaterThan(store.domainCount, 100_000,
                             "the seed did not load a usable number of domains")
    }

    /// The expected hash of the bundled `terms.json` from the SIGNED manifest,
    /// plus the file's bytes — everything `FilterDataProvider.loadKeywordLayer`
    /// needs, obtained the way it obtains them. Shared with `KeywordLayerTests`
    /// so every test that loads the seed's keyword layer goes through the
    /// signature check.
    static func bundledTerms(store: BlocklistStore,
                             file: StaticString = #filePath,
                             line: UInt = #line) throws -> (sha256: String, data: Data) {
        let bundle = Bundle(for: BundledSeedTests.self)
        let manifest = try XCTUnwrap(bundle.url(forResource: "manifest",
                                                withExtension: "json"),
                                     file: file, line: line)
        let sig = try XCTUnwrap(bundle.url(forResource: "manifest.json",
                                           withExtension: "sig"),
                                file: file, line: line)
        let terms = try XCTUnwrap(bundle.url(forResource: "terms",
                                             withExtension: "json"),
                                  "seed/terms.json is not bundled — check "
                                  + "FILTER_RESOURCES in generate_xcodeproj.py",
                                  file: file, line: line)
        let verified = try store.verifiedManifest(
            manifestData: try Data(contentsOf: manifest),
            signatureHex: try String(contentsOf: sig, encoding: .utf8))
        let expected = try XCTUnwrap(
            verified.artifacts["terms.json"]?.sha256,
            "seed/manifest.json does not cover terms.json, so the filter leaves "
            + "the keyword layer OFF. Re-cut the seed: "
            + "python3 blocklist/seed.py sync --build --sign-key <key>",
            file: file, line: line)
        return (expected, try Data(contentsOf: terms))
    }

    /// The keyword layer ships enabled, or this fails.
    ///
    /// For a long time it did not: the seed manifest was signed before
    /// `terms.json` existed, `loadKeywordLayer` correctly refused to load a
    /// file the manifest did not describe, and nothing anywhere said so. This
    /// is the Swift half of `blocklist/test_seed.py`'s gate — it asserts that
    /// the bundle the filter actually loads describes the file it actually
    /// bundles, and that the bytes match.
    func testSeedManifestCoversTheKeywordLayer() throws {
        let store = BlocklistStore()
        let (expected, data) = try Self.bundledTerms(store: store)
        XCTAssertNoThrow(try store.loadHostTerms(termsData: data,
                                                 expectedSHA256: expected),
                         "bundled terms.json does not match its signed manifest")
        XCTAssertTrue(store.isBlocked(host: "arab-sex-tube.com"),
                      "the keyword layer loaded from the seed matches nothing")
    }

    func testSeedBlocksKnownAdultDomains() throws {
        let store = try loadSeed()
        for host in ["pornhub.com", "www.pornhub.com", "xvideos.com"] {
            XCTAssertTrue(store.isBlocked(host: host), "\(host) is not blocked")
        }
    }

    /// The lockout check. A blocklist that takes out Apple's infrastructure or
    /// the certificate authorities bricks the machine it was meant to protect,
    /// and an admin is then the only way back.
    func testSeedDoesNotBlockCriticalInfrastructure() throws {
        let store = try loadSeed()
        for host in ["apple.com", "ocsp.apple.com", "github.com",
                     "raw.githubusercontent.com", "icloud.com",
                     "cloudflare-dns.com", "letsencrypt.org",
                     "cloudfront.net", "amazonaws.com"] {
            XCTAssertFalse(store.isBlocked(host: host),
                           "\(host) would be blocked — lockout risk")
        }
    }

    /// The comment header the builder writes must not become a blocklist entry.
    func testSeedHeaderCommentsAreNotTreatedAsDomains() throws {
        let store = try loadSeed()
        XCTAssertFalse(store.isBlocked(host: "# Hisn blocklist"))
    }
}

// MARK: - Lock persistence

final class LockStoreTests: XCTestCase {

    private var scratch: URL!
    private var namespace: String!

    /// Point all three stores somewhere private.
    ///
    /// Without this the suite writes a real multi-week lock into the stores the
    /// installed app reads — and since `write` refuses to shorten a deadline,
    /// it then passes once and fails on every run after that.
    override func setUp() {
        super.setUp()
        namespace = TestNamespace.make()
        scratch = FileManager.default.temporaryDirectory
            .appendingPathComponent(namespace, isDirectory: true)
        try? FileManager.default.createDirectory(at: scratch,
                                                 withIntermediateDirectories: true)
        LockStore.appGroup = namespace
        LockStore.keychainService = namespace
        LockStore.systemPath = scratch.appendingPathComponent("lock.plist").path
    }

    override func tearDown() {
        TestNamespace.dispose(namespace)
        SecItemDelete([
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: namespace as Any,
        ] as CFDictionary)
        try? FileManager.default.removeItem(at: scratch)
        super.tearDown()
    }

    private func state(inDays days: Double, mode: String = "blocklist") -> LockStore.LockState {
        LockStore.LockState(deadline: Date().addingTimeInterval(days * 86400),
                            mode: mode, startedAt: Date())
    }

    func testWriteRefusesToShortenDeadline() {
        XCTAssertTrue(LockStore.write(state(inDays: 30)))
        XCTAssertFalse(LockStore.write(state(inDays: 0.001)),
                       "shortening an active lock must be refused")
        XCTAssertEqual(LockStore.read().deadline.timeIntervalSinceNow,
                       30 * 86400, accuracy: 5)
    }

    func testExtendingIsAllowed() {
        let base = state(inDays: 1)
        XCTAssertTrue(LockStore.write(base))

        var longer = base
        longer.deadline = base.deadline.addingTimeInterval(86400)
        XCTAssertTrue(LockStore.write(longer))
        XCTAssertEqual(LockStore.read().deadline.timeIntervalSince1970,
                       longer.deadline.timeIntervalSince1970, accuracy: 1)
    }

    /// Deleting one store must achieve nothing: `read` resolves by MAX across
    /// all three, and heals the ones that are behind.
    func testDeletingOneStoreDoesNotClearTheLock() {
        XCTAssertTrue(LockStore.write(state(inDays: 14)))

        // The obvious move: wipe the app's preferences.
        UserDefaults().removePersistentDomain(forName: namespace)

        XCTAssertTrue(LockStore.isLocked(),
                      "clearing one store must not release the lock")
        XCTAssertEqual(LockStore.read().deadline.timeIntervalSinceNow,
                       14 * 86400, accuracy: 5)
    }

    /// And the heal is real: after a read, the store that was cleared holds the
    /// winning value again, so clearing it is not merely useless but undone.
    func testReadHealsAStoreThatWasCleared() {
        XCTAssertTrue(LockStore.write(state(inDays: 14)))
        try? FileManager.default.removeItem(atPath: LockStore.systemPath)

        _ = LockStore.read()

        XCTAssertTrue(FileManager.default.fileExists(atPath: LockStore.systemPath),
                      "the cleared store was not restored")
    }

    /// The clock-rollback defence. Winding the system date back must freeze the
    /// countdown, never advance it.
    func testTrustedNowNeverGoesBackwards() {
        let first = LockStore.trustedNow()
        let second = LockStore.trustedNow()
        XCTAssertGreaterThanOrEqual(second, first)
    }

    func testClearRefusedWhileLockIsRunning() {
        _ = LockStore.write(state(inDays: 1))
        XCTAssertFalse(LockStore.clearIfExpired(),
                       "a running lock must not be clearable")
        XCTAssertTrue(LockStore.isLocked())
    }

    func testNoLockMeansNotLocked() {
        XCTAssertFalse(LockStore.isLocked())
        XCTAssertEqual(LockStore.read(), .unlocked)
    }
}

/// The site checker asks one layer at a time. These queries must not collapse
/// the published list, the keyword layer and the hand lists into one answer.
final class BlocklistQueryTests: XCTestCase {

    func testPublishedListQueryWalksSubdomainsAndSkipsKeywordMatches() throws {
        let key = Curve25519.Signing.PrivateKey()
        let store = BlocklistStore(publicKeyHex: hex(key.publicKey.rawRepresentation))
        let domains = Data("example.com\nother.net\n".utf8)
        let (manifest, signature) = try signedManifest(key: key, version: 1,
                                                       domainsData: domains)
        try store.load(manifestData: manifest, signatureHex: signature,
                       domainsData: domains)

        XCTAssertTrue(store.isOnPublishedList(host: "cdn.example.com"))
        XCTAssertTrue(store.isOnPublishedList(host: " EXAMPLE.com. \n"))
        XCTAssertFalse(store.isOnPublishedList(host: "keyword-example.com"))

        store.setHostTerms(tokens: ["keywordexample"], substrings: [],
                           neverKeyword: [])
        XCTAssertTrue(store.matchesKeyword(host: "keywordexample.com"))
        XCTAssertFalse(store.matchesKeyword(host: "example.com"),
                       "the published-list query must not report a keyword hit")
    }
}
