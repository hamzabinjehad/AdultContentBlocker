import XCTest
@testable import Hisn

/// The browser guard's decisions, pinned case by case.
///
/// Two ways to get this wrong, both expensive: close a browser whose extension
/// is working (the person loses their tabs, and learns to distrust the tool),
/// or leave open one whose extension was switched off (the one-click escape
/// this exists to remove).
final class BrowserGuardPolicyTests: XCTestCase {

    private let now = Date(timeIntervalSince1970: 1_800_000_000)
    private typealias P = BrowserGuardPolicy

    private func verdict(_ coverage: P.Coverage, lastSeen: TimeInterval? = nil,
                         firstViolationAgo: TimeInterval? = nil,
                         profileLoss: Bool = false) -> P.Verdict {
        P.verdict(coverage: coverage,
                  lastSeen: lastSeen.map { now.addingTimeInterval(-$0) },
                  now: now,
                  firstViolation: firstViolationAgo.map { now.addingTimeInterval(-$0) },
                  profileLoss: profileLoss)
    }

    // MARK: Coverage

    func testLiveStatusDistinguishesHealthySilentAndUnsupportedBrowsers() {
        XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: now,
                                        now: now, profileLoss: false), .connected)
        XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: nil,
                                        now: now, profileLoss: false), .awaitingExtension)
        XCTAssertEqual(P.connectionState(coverage: .uncovered, lastSeen: now,
                                        now: now, profileLoss: false), .unsupported)
        XCTAssertEqual(P.connectionState(coverage: .allowedByUser, lastSeen: nil,
                                        now: now, profileLoss: false), .exempt)
    }

    func testLiveStatusNeverHidesConfirmedProfileLossBehindHealthyReply() {
        XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: now,
                                        now: now, profileLoss: true), .profileUnprotected)
    }

    func testIndependentBrowserRepliesDoNotLendProofAndSilenceCloses() throws {
        let healthyID = "com.google.Chrome", missingID = "net.imput.helium"
        let key = try XCTUnwrap(BrowserCheckInIdentity.key(browser: healthyID, processID: 101))
        for seconds in [0.0, 30, 59, 60, 120, 600] {
            let time = now.addingTimeInterval(seconds)
            let authority = [key: time]
            let healthy = P.checkIn(browser: healthyID, processID: 101, authority: authority, local: nil)
            let missing = P.checkIn(browser: missingID, processID: 202, authority: authority, local: time)
            XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: healthy,
                                            now: time, profileLoss: false), .connected)
            XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: healthy, now: time,
                                    firstViolation: now), .ok)
            XCTAssertNil(missing)
            // Another browser's reply is not this browser's proof. Silence
            // runs its own countdown and closes when that expires.
            let expected: P.Verdict = seconds >= P.warnSilent
                ? .close(.extensionSilent)
                : .warn(.extensionSilent, closeAt: now.addingTimeInterval(P.warnSilent))
            XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: missing, now: time,
                                    firstViolation: now), expected)
            XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: missing,
                                            now: time, profileLoss: false), .awaitingExtension)
        }
    }

    func testReplyRestoredBeforeAnyDeadlineCancelsCountdownAndUpdatesStatus() {
        let restored = now.addingTimeInterval(59)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: restored, now: restored,
                                firstViolation: now), .ok)
        XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: restored,
                                        now: restored, profileLoss: false), .connected)
        let stale = restored.addingTimeInterval(-P.staleAfter)
        XCTAssertEqual(P.connectionState(coverage: .needsExtension, lastSeen: stale,
                                        now: restored, profileLoss: false), .awaitingExtension)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: stale, now: restored,
                                firstViolation: now),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testGuardIsContinuousWhileHisnRuns() {
        // The former "require outside a lock" opt-in is gone: there is no
        // inactive state, so a lock cannot be what decides whether a browser
        // is guarded.
        XCTAssertTrue(P.isActive())
    }

    func testAvailableAuthorityDoesNotFallBackToAnEditableLocalHeartbeat() {
        let id = "net.imput.helium"
        XCTAssertEqual(P.checkIn(browser: id, authority: nil, local: now), now)
        XCTAssertNil(P.checkIn(browser: id, authority: [:], local: now))
        XCTAssertNil(P.checkIn(browser: id, authority: ["com.google.Chrome": now], local: now))
        let stale = now.addingTimeInterval(-600)
        XCTAssertEqual(P.checkIn(browser: id, authority: [id: stale], local: now), stale)
    }

    func testHealthySiblingProcessCannotVerifyAnUnprotectedInstance() throws {
        let id = "net.imput.helium"
        let key = try XCTUnwrap(BrowserCheckInIdentity.key(browser: id, processID: 101))
        let authority = [id: now, key: now]
        XCTAssertEqual(P.checkIn(browser: id, processID: 101, authority: authority, local: nil), now)
        XCTAssertNil(P.checkIn(browser: id, processID: 202, authority: authority, local: now))
        XCTAssertNil(P.checkIn(browser: id, processID: 202, authority: [id: now], local: now))
        XCTAssertNil(P.checkIn(browser: id, processID: 0, authority: nil, local: now))
        XCTAssertEqual(P.checkIn(browser: id, processID: 202, authority: nil, local: now), now)
    }

    func testHealthySiblingCannotClearStoppedOffenderButVerifiedRepairCan() {
        let id = "net.imput.helium"
        var session = P.Session()
        session.setRunningInstances([id: ["healthy", "missing"]])
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "healthy")
        session.observe(.ok, browser: id, at: now, verifiedConnection: true, instance: "healthy")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: now, instance: "missing")
        session.setRunningInstances([id: ["healthy"]])
        session.observe(.ok, browser: id, at: now.addingTimeInterval(55),
            verifiedConnection: true, instance: "healthy")
        XCTAssertEqual(session.firstViolation(browser: id), now)
        session.setRunningInstances([id: ["healthy", "relaunched"]])
        _ = session.graceStart(browser: id, now: now.addingTimeInterval(P.warnProfileLoss),
            notBefore: now, instance: "relaunched")
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil,
            now: now.addingTimeInterval(P.warnProfileLoss),
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
        session.setRunningInstances([id: ["repaired"]])
        session.observe(.ok, browser: id, at: now.addingTimeInterval(P.warnProfileLoss + 10),
            verifiedConnection: true, instance: "repaired")
        XCTAssertFalse(session.hasUnresolvedWarning(browser: id))
    }

    func testRepairingStaggeredOffenderCannotExtendSiblingsVisibleDeadline() {
        let id = "net.imput.helium"
        var session = P.Session()
        session.setRunningInstances([id: ["first", "second"]])
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "first")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: now, instance: "first")
        let later = now.addingTimeInterval(30)
        _ = session.graceStart(browser: id, now: later, notBefore: now, instance: "second")
        let inherited = P.verdict(coverage: .needsExtension, lastSeen: nil, now: later,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true)
        XCTAssertEqual(inherited,
                       .warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)))
        session.observe(inherited, browser: id, at: later, instance: "second")
        session.observe(.ok, browser: id, at: now.addingTimeInterval(40),
            verifiedConnection: true, instance: "first")
        XCTAssertEqual(session.firstViolation(browser: id), now)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil,
            now: now.addingTimeInterval(P.warnProfileLoss),
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
    }

    func testForceCloseRequiresConfirmedLossOrASilentHeartbeat() throws {
        let id = "net.imput.helium"
        // A missing heartbeat is enough once its visible countdown expired,
        // but an unreadable check-in source is not evidence of absence.
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: now, now: now))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now, checkInsTrustworthy: false))
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now, profileLoss: true))
        // A fresh reply from the same PID cannot cancel a confirmed profile loss.
        let authority = [try XCTUnwrap(BrowserCheckInIdentity.key(browser: id, processID: 101)): now]
        let own = P.checkIn(browser: id, processID: 101, authority: authority, local: nil)
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: own, now: now, profileLoss: true))
        XCTAssertNil(P.instanceCheckIn(lastSeen: own, launchedAt: now.addingTimeInterval(1)))
    }

    func testConcurrentRelaunchAfterClosureGetsFreshFiveMinuteWarning() {
        let id = "net.imput.helium"
        var session = P.Session()
        session.setRunningInstances([id: ["healthy", "missing"]])
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "healthy")
        session.observe(.ok, browser: id, at: now, verifiedConnection: true, instance: "healthy")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: now, instance: "missing")
        session.observe(.close(.profileUnprotected), browser: id,
            at: now.addingTimeInterval(P.warnProfileLoss), instance: "missing")
        session.setRunningInstances([id: ["healthy"]])
        session.observe(.ok, browser: id, at: now.addingTimeInterval(P.warnProfileLoss + 1),
            verifiedConnection: true, instance: "healthy")
        XCTAssertTrue(session.hasUnresolvedWarning(browser: id))
        session.setRunningInstances([id: ["healthy", "restarted"]])
        let returned = now.addingTimeInterval(P.warnProfileLoss + 5)
        _ = session.graceStart(browser: id, now: returned, notBefore: now, instance: "restarted")
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: returned,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true),
            .warn(.profileUnprotected, closeAt: returned.addingTimeInterval(P.warnProfileLoss)))
        session.observe(.warn(.profileUnprotected,
            closeAt: returned.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: returned, instance: "restarted")
        session.observe(.ok, browser: id, at: returned, verifiedConnection: true, instance: "healthy")
        XCTAssertEqual(session.firstViolation(browser: id), returned)
    }

    func testHistoricalClosureCannotEraseNewWarningAfterRepairAndRestart() {
        let id = "net.imput.helium"
        var session = P.Session()
        session.setRunningInstances([id: ["healthy", "offender"]])
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "healthy")
        session.observe(.ok, browser: id, at: now, verifiedConnection: true, instance: "healthy")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: now, instance: "offender")
        session.observe(.close(.profileUnprotected), browser: id,
            at: now.addingTimeInterval(P.warnProfileLoss), instance: "offender")
        session.observe(.ok, browser: id, at: now.addingTimeInterval(P.warnProfileLoss + 5),
            verifiedConnection: true, instance: "offender")
        XCTAssertFalse(session.hasUnresolvedWarning(browser: id))
        let lostAgain = now.addingTimeInterval(P.warnProfileLoss + 100)
        session.observe(.warn(.profileUnprotected,
            closeAt: lostAgain.addingTimeInterval(P.warnProfileLoss)),
            browser: id, at: lostAgain, instance: "offender")
        session.setRunningInstances([id: ["healthy", "restarted"]])
        let restarted = lostAgain.addingTimeInterval(40)
        _ = session.graceStart(browser: id, now: restarted, notBefore: now, instance: "restarted")
        XCTAssertEqual(session.firstViolation(browser: id), lostAgain)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: restarted,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true),
            .warn(.profileUnprotected, closeAt: lostAgain.addingTimeInterval(P.warnProfileLoss)))
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil,
            now: lostAgain.addingTimeInterval(P.warnProfileLoss),
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
    }

    func testWarningSurvivesTheBrowserBeingAbsentAndRestarting() {
        var session = P.Session()
        let id = "net.imput.helium"
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "first")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
                        browser: id, at: now)
        // No observations while the process is stopped: its ledger is retained.
        let restarted = now.addingTimeInterval(P.warnProfileLoss - 30)
        _ = session.graceStart(browser: id, now: restarted, notBefore: now, instance: "second")
        XCTAssertEqual(session.firstViolation(browser: id), now)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: restarted,
                                firstViolation: session.firstViolation(browser: id),
                                profileLoss: true),
                       .warn(.profileUnprotected,
                             closeAt: now.addingTimeInterval(P.warnProfileLoss)))
    }

    /// The user-visible regression: closing a browser that lost its extension
    /// and reopening it used to give five seconds, too short for the extension
    /// to reconnect. A relaunch now gets the full one-minute recovery window.
    func testRelaunchAfterASilenceClosureGetsAFullMinuteAgain() {
        var session = P.Session()
        let id = "net.imput.helium"
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "first")
        let warned = P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
                                graceStart: now, firstViolation: session.firstViolation(browser: id))
        XCTAssertEqual(warned, .warn(.extensionSilent,
                                     closeAt: now.addingTimeInterval(P.warnSilent)))
        session.observe(warned, browser: id, at: now, instance: "first")
        let closed = now.addingTimeInterval(P.warnSilent)
        session.observe(.close(.extensionSilent), browser: id, at: closed, instance: "first")

        let relaunched = closed.addingTimeInterval(10)
        session.setRunningInstances([id: ["second"]])
        let grace = session.graceStart(browser: id, now: relaunched, notBefore: now, instance: "second")
        XCTAssertNil(session.firstViolation(browser: id))
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: relaunched,
                                graceStart: grace, firstViolation: session.firstViolation(browser: id)),
                       .warn(.extensionSilent,
                             closeAt: relaunched.addingTimeInterval(P.warnSilent)))
    }

    func testDelayedForceCloseRechecksEnforcementRecoveryAndExceptions() {
        XCTAssertFalse(P.shouldForceClose(active: false, coverage: .needsExtension,
            lastSeen: nil, now: now, profileLoss: true))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: now, now: now))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .exempt,
            lastSeen: nil, now: now, profileLoss: true))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .allowedByUser,
            lastSeen: nil, now: now, profileLoss: true))
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now, profileLoss: true))
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .uncovered, lastSeen: now, now: now))
    }

    func testUncoveredBrowserRestartKeepsItsWarningDeadline() {
        var session = P.Session()
        let id = "org.mozilla.firefox"
        session.observe(.warn(.uncovered, closeAt: now.addingTimeInterval(P.warnUncovered)),
                        browser: id, at: now)
        let restarted = now.addingTimeInterval(P.warnUncovered)
        XCTAssertEqual(P.verdict(coverage: .uncovered, lastSeen: nil, now: restarted,
                                firstViolation: session.firstViolation(browser: id)), .close(.uncovered))
    }

    func testHealthyReconnectClearsWarning() {
        var session = P.Session()
        let id = "net.imput.helium"
        _ = session.graceStart(browser: id, now: now, notBefore: now)
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
                        browser: id, at: now)
        session.observe(.ok, browser: id, at: now.addingTimeInterval(10))
        XCTAssertNil(session.firstViolation(browser: id))
    }

    func testUnconfirmedProfileKeepsTheSilentCountdown() {
        let id = "net.imput.helium"
        var session = P.Session()
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "first")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
                        browser: id, at: now, instance: "first")
        XCTAssertNotNil(session.firstViolation(browser: id))
        // The next read cannot reproduce the loss, but the extension is still
        // silent. The original warning stands; only a fresh heartbeat cancels
        // it, and the reason changes from profile loss to silence.
        let silent = P.verdict(coverage: .needsExtension, lastSeen: nil,
            now: now.addingTimeInterval(30), firstViolation: session.firstViolation(browser: id),
            profileLoss: false)
        XCTAssertEqual(silent, .warn(.extensionSilent,
            closeAt: now.addingTimeInterval(P.warnSilent)))
        session.observe(silent, browser: id, at: now.addingTimeInterval(30), instance: "first")
        XCTAssertEqual(session.firstViolation(browser: id), now)
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now.addingTimeInterval(P.warnProfileLoss)))
    }

    func testSeparateBrowsersKeepSeparateWarningsAndResetClearsThem() {
        var session = P.Session()
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
                        browser: "net.imput.helium", at: now)
        XCTAssertNil(session.firstViolation(browser: "com.google.Chrome"))
        session.reset()
        XCTAssertNil(session.firstViolation(browser: "net.imput.helium"))
    }

    func testSafariAndPreviewHaveNoAutomaticExemption() {
        for id in ["com.apple.Safari", "com.apple.SafariTechnologyPreview"] {
            XCTAssertEqual(P.coverage(bundleID: id, linked: [], userAllowed: []), .uncovered)
            XCTAssertEqual(P.coverage(bundleID: id, linked: [], userAllowed: [id]), .uncovered)
            XCTAssertFalse(P.canAllowException(bundleID: id, linked: []))
        }
    }

    func testLinkedChromiumBrowserNeedsItsExtension() {
        XCTAssertEqual(P.coverage(bundleID: "net.imput.helium",
                                  linked: ["net.imput.helium"], userAllowed: []),
                       .needsExtension)
    }

    func testUnknownBrowserIsUncovered() {
        XCTAssertEqual(P.coverage(bundleID: "org.mozilla.firefox",
                                  linked: ["net.imput.helium"], userAllowed: []),
                       .uncovered)
    }

    func testUserAllowanceCannotExemptALinkedBrowser() {
        // Allowing Helium must not let it run with its extension off: the
        // allowance is for apps Hisn cannot cover, not a switch for the guard.
        XCTAssertEqual(P.coverage(bundleID: "net.imput.helium",
                                  linked: ["net.imput.helium"],
                                  userAllowed: ["net.imput.helium"]),
                       .needsExtension)
    }

    func testUserAllowanceCoversAnUncoveredApp() {
        XCTAssertEqual(P.coverage(bundleID: "com.openai.codex", linked: [],
                                  userAllowed: ["com.openai.codex"]),
                       .allowedByUser)
    }

    // MARK: A browser Hisn links

    func testCheckingInKeepsItOpen() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 30), .ok)
    }

    func testSilenceClosesAfterItsOneMinuteWarning() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil, firstViolationAgo: 4 * 3600),
                       .close(.extensionSilent))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 4 * 3600),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: now))
    }

    func testConfirmedProfileLossGetsTheFullFiveMinutes() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil,
                               firstViolationAgo: 0, profileLoss: true),
                       .warn(.profileUnprotected,
                             closeAt: now.addingTimeInterval(P.warnProfileLoss)))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil,
                               firstViolationAgo: P.warnProfileLoss - 1, profileLoss: true),
                       .warn(.profileUnprotected, closeAt: now.addingTimeInterval(1)))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil,
                               firstViolationAgo: P.warnProfileLoss, profileLoss: true),
                       .close(.profileUnprotected))
        // A heartbeat from another profile does not shorten it either.
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 1, profileLoss: true),
                       .warn(.profileUnprotected,
                             closeAt: now.addingTimeInterval(P.warnProfileLoss)))
    }

    func testUncoveredBrowserKeepsItsOneMinuteWarning() {
        XCTAssertEqual(verdict(.uncovered, firstViolationAgo: 59),
                       .warn(.uncovered, closeAt: now.addingTimeInterval(1)))
        XCTAssertEqual(verdict(.uncovered, firstViolationAgo: 60), .close(.uncovered))
    }

    func testOldInstanceHeartbeatCannotClearARestartWarning() {
        XCTAssertNil(P.instanceCheckIn(lastSeen: now, launchedAt: now.addingTimeInterval(1)))
        XCTAssertNil(P.instanceCheckIn(lastSeen: nil, launchedAt: now))
        XCTAssertEqual(P.instanceCheckIn(lastSeen: now, launchedAt: now), now)
        XCTAssertEqual(P.instanceCheckIn(lastSeen: now, launchedAt: nil), now)
        XCTAssertEqual(P.instanceCheckIn(lastSeen: now.addingTimeInterval(1),
                                         launchedAt: now), now.addingTimeInterval(1))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 1, firstViolationAgo: 59), .ok)
        let staleInstance = P.instanceCheckIn(lastSeen: now, launchedAt: now.addingTimeInterval(1))
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: staleInstance,
            now: now.addingTimeInterval(55), firstViolation: now),
            .warn(.extensionSilent, closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testForceTerminationRespectsCurrentWarningAndWakeRecovery() {
        let earlier = now.addingTimeInterval(-1)
        XCTAssertNil(P.forceRecoveryDeadline(requestedAt: now, awakeSince: earlier,
                                              warningDeadline: nil))
        let wakeDeadline = now.addingTimeInterval(60)
        XCTAssertEqual(P.forceRecoveryDeadline(requestedAt: earlier, awakeSince: now,
                                                warningDeadline: nil), wakeDeadline)
        XCTAssertEqual(P.forceRecoveryDeadline(requestedAt: earlier, awakeSince: now,
            warningDeadline: now.addingTimeInterval(80)), now.addingTimeInterval(80))
        XCTAssertEqual(P.forceRecoveryDeadline(requestedAt: earlier, awakeSince: now,
            warningDeadline: now.addingTimeInterval(10)), wakeDeadline)
        for coverage in [P.Coverage.needsExtension, .uncovered] {
            let loss = coverage == .needsExtension
            XCTAssertFalse(P.shouldForceClose(active: true, coverage: coverage,
                lastSeen: nil, now: wakeDeadline.addingTimeInterval(-0.001),
                profileLoss: loss, notBefore: wakeDeadline))
            XCTAssertTrue(P.shouldForceClose(active: true, coverage: coverage,
                lastSeen: nil, now: wakeDeadline, profileLoss: loss, notBefore: wakeDeadline))
        }
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: now, now: now, profileLoss: true, notBefore: wakeDeadline))
        XCTAssertFalse(P.shouldForceClose(active: false, coverage: .uncovered,
            lastSeen: nil, now: wakeDeadline, notBefore: wakeDeadline))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: wakeDeadline, now: wakeDeadline, notBefore: wakeDeadline))
    }

    func testKnownBrowsersIgnoreSavedAppAllowances() {
        for id in P.knownBrowsers {
            XCTAssertEqual(P.coverage(bundleID: id, linked: [], userAllowed: [id]), .uncovered, id)
            XCTAssertFalse(P.canAllowException(bundleID: id, linked: []), id)
        }
        for id in P.linkRouters {
            XCTAssertEqual(P.coverage(bundleID: id, linked: [], userAllowed: []), .exempt, id)
            XCTAssertFalse(P.canAllowException(bundleID: id, linked: []), id)
        }
        XCTAssertFalse(P.canAllowException(bundleID: "", linked: []))
        XCTAssertFalse(P.canAllowException(bundleID: "net.imput.helium", linked: ["net.imput.helium"]))
        XCTAssertTrue(P.canAllowException(bundleID: "com.example.nonbrowser", linked: []))
    }

    func testRefusingSameInstanceCannotManufactureFutureForceDeadlines() {
        var session = P.Session()
        let id = "net.imput.helium"
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "first")
        session.observe(.warn(.profileUnprotected, closeAt: now.addingTimeInterval(P.warnProfileLoss)),
                        browser: id, at: now)
        let requested = now.addingTimeInterval(P.warnProfileLoss)
        for elapsed in [300.0, 305.2, 310.0, 315.2, 320.0] {
            let time = now.addingTimeInterval(elapsed)
            _ = session.graceStart(browser: id, now: time, notBefore: now, instance: "first")
            let decision = P.verdict(coverage: .needsExtension, lastSeen: nil, now: time,
                firstViolation: session.firstViolation(browser: id),
                profileLoss: true)
            XCTAssertEqual(decision, .close(.profileUnprotected))
            session.observe(decision, browser: id, at: time)
            XCTAssertEqual(session.firstViolation(browser: id), now)
        }
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: nil, now: requested.addingTimeInterval(10), profileLoss: true,
            notBefore: P.forceRecoveryDeadline(requestedAt: requested,
                awakeSince: now, warningDeadline: nil)))
        let relaunched = now.addingTimeInterval(P.warnProfileLoss + 21)
        _ = session.graceStart(browser: id, now: relaunched,
                               notBefore: now, instance: "second")
        XCTAssertNil(session.firstViolation(browser: id))
        // A new process gets the full five-minute warning again, not a shortened
        // repeat.
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: relaunched,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true),
            .warn(.profileUnprotected,
                  closeAt: relaunched.addingTimeInterval(P.warnProfileLoss)))
    }

    func testHeartbeatTimingBudgetIsIndependentOfExpectedConstants() {
        XCTAssertEqual(P.staleAfter, 90)
        XCTAssertEqual(P.launchGrace, 60)
        XCTAssertEqual(P.warnSilent, 60)
        XCTAssertEqual(P.warnProfileLoss, 300)
        XCTAssertEqual(P.warnUncovered, 60)
    }

    func testSilentExtensionGetsItsOneMinuteWarning() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 600),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testNeverSeenExtensionGetsACountdown() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: nil),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testSilentCountdownIsFlooredByLaunchOrWakeGrace() {
        // A violation inherited from before a sleep or a just-launched process
        // does not close on the next tick: the full recovery warning is
        // floored at the grace start.
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
            graceStart: now, firstViolation: now.addingTimeInterval(-3600)),
            .warn(.extensionSilent,
                  closeAt: now.addingTimeInterval(P.launchGrace)))
        // A browser relaunched after an earlier closure gets a full minute
        // again, so the person has time to find and restore the extension.
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
            graceStart: now, firstViolation: nil),
            .warn(.extensionSilent,
                  closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testUnreadableCheckInsAreUnknownNotMissing() {
        // A remembered locked-authority outage supplies an empty check-in set.
        // An absent stamp then says nothing about the extension, so no
        // deadline is manufactured; confirmed profile loss still counts.
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
            firstViolation: now.addingTimeInterval(-3600),
            checkInsTrustworthy: false), .attention(.extensionSilent))
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
            firstViolation: nil, profileLoss: true,
            checkInsTrustworthy: false),
            .warn(.profileUnprotected,
                  closeAt: now.addingTimeInterval(P.warnProfileLoss)))
    }

    func testConfirmedLossWarningRunsOutThenCloses() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 600,
                               firstViolationAgo: P.warnProfileLoss, profileLoss: true),
                       .close(.profileUnprotected))
    }

    func testConfirmedLossWarningInProgressKeepsItsOriginalDeadline() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 600,
                               firstViolationAgo: 20, profileLoss: true),
                       .warn(.profileUnprotected,
                             closeAt: now.addingTimeInterval(P.warnProfileLoss - 20)))
    }

    func testExtensionComingBackCancelsTheWarning() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 2, firstViolationAgo: 30), .ok)
    }

    func testRelaunchWithoutFixingStillGetsTheFullFiveMinutes() {
        XCTAssertEqual(verdict(.needsExtension, lastSeen: 600,
                               profileLoss: true),
                       .warn(.profileUnprotected,
                             closeAt: now.addingTimeInterval(P.warnProfileLoss)))
    }

    func testWoundBackClockDoesNotMakeAnOldCheckInLookFresh() {
        // Last seen an hour "from now": the clock was wound back after the
        // extension was switched off. Not evidence of a live extension.
        XCTAssertFalse(P.extensionAlive(lastSeen: now.addingTimeInterval(3600), now: now))
        XCTAssertEqual(verdict(.needsExtension, lastSeen: -3600),
                       .warn(.extensionSilent,
                             closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testSmallClockDriftIsTolerated() {
        XCTAssertTrue(P.extensionAlive(lastSeen: now.addingTimeInterval(20), now: now))
    }

    func testStaleBoundary() {
        XCTAssertTrue(P.extensionAlive(lastSeen: now.addingTimeInterval(-(P.staleAfter - 1)), now: now))
        XCTAssertFalse(P.extensionAlive(lastSeen: now.addingTimeInterval(-P.staleAfter), now: now))
    }

    // MARK: Uncovered browsers

    func testUncoveredBrowserIsWarnedAtOnce() {
        XCTAssertEqual(verdict(.uncovered),
                       .warn(.uncovered, closeAt: now.addingTimeInterval(P.warnUncovered)))
    }

    func testUncoveredBrowserClosesAfterItsWarning() {
        XCTAssertEqual(verdict(.uncovered, firstViolationAgo: P.warnUncovered),
                       .close(.uncovered))
    }

    func testAllowedAndExemptAppsAreLeftAlone() {
        XCTAssertEqual(verdict(.allowedByUser), .ok)
        XCTAssertEqual(verdict(.exempt), .ok)
    }

    // MARK: What counts as a browser

    func testBrowserIsAnAppThatDeclaresWebSchemes() {
        let browser: [String: Any] = ["CFBundleURLTypes": [
            ["CFBundleURLName": "Web site URL", "CFBundleURLSchemes": ["http", "https"]],
        ]]
        let other: [String: Any] = ["CFBundleURLTypes": [
            ["CFBundleURLSchemes": ["slack"]],
        ]]
        XCTAssertTrue(P.declaresWebSchemes(infoPlist: browser))
        XCTAssertFalse(P.declaresWebSchemes(infoPlist: other))
        XCTAssertFalse(P.declaresWebSchemes(infoPlist: [:]))
        XCTAssertTrue(P.declaresWebSchemes(infoPlist: ["CFBundleURLTypes": [
            ["CFBundleURLSchemes": ["HTTPS"]]]]))
    }

    func testEveryLinkedBrowserHasABundleIdentifier() {
        for browser in NativeMessagingInstaller.browsers {
            XCTAssertFalse(browser.bundleID.isEmpty, browser.name)
            XCTAssertEqual(P.coverage(bundleID: browser.bundleID,
                                      linked: Set(NativeMessagingInstaller.browsers.map(\.bundleID)),
                                      userAllowed: []),
                           .needsExtension, browser.name)
        }
    }
}

/// The per-browser heartbeat the bridge writes and the guard reads.
final class ExtensionPresenceTests: XCTestCase {

    func testRecordsOfEndedBrowserProcessesArePrunedAndLiveOnesKept() {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let d = UserDefaults(suiteName: name)
        let t = Date(timeIntervalSince1970: 1_800_000_000)
        let id = "net.imput.helium"
        ExtensionPresence.record(browser: id, processID: 101, at: t, incognitoAllowed: false, in: d)
        ExtensionPresence.record(browser: id, processID: 202, at: t, incognitoAllowed: true, in: d)
        let removed = ExtensionPresence.pruneEndedProcesses(in: d, isRunning: { $0 == 202 })
        XCTAssertEqual(removed, 3, "seen, incognito and incognito-seen of the ended process")
        XCTAssertNil(ExtensionPresence.lastSeen(browser: id, processID: 101, in: d))
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: id, processID: 202, in: d), t)
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: id, in: d), t, "browser-wide stamps are not per process")
        XCTAssertEqual(ExtensionPresence.pruneEndedProcesses(in: d, isRunning: { $0 == 202 }), 0)
        XCTAssertTrue(ExtensionPresence.processIsRunning(getpid()))
    }

    func testProcessStampsAreSeparateAndLegacyStampCannotFillTheGap() {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let d = UserDefaults(suiteName: name)
        let t = Date(timeIntervalSince1970: 1_800_000_000)
        let id = "net.imput.helium"
        ExtensionPresence.record(browser: id, processID: 101, at: t, in: d)
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: id, processID: 101, in: d), t)
        XCTAssertNil(ExtensionPresence.lastSeen(browser: id, processID: 202, in: d))
        XCTAssertNil(ExtensionPresence.lastSeen(browser: id, processID: 0, in: d))
        ExtensionPresence.record(browser: id, at: t.addingTimeInterval(1), in: d)
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: id, in: d), t.addingTimeInterval(1))
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: id, processID: 101, in: d), t)
        XCTAssertNil(ExtensionPresence.lastSeen(browser: id, processID: 202, in: d))
    }

    func testProcessIdentityRejectsMalformedBrowserNamesAndInvalidPids() {
        for id in ["", ".net", "net..browser", "process:1:browser", "browser/name", String(repeating: "a", count: 256)] {
            XCTAssertNil(BrowserCheckInIdentity.key(browser: id, processID: 101))
        }
        XCTAssertNil(BrowserCheckInIdentity.key(browser: "net.imput.helium", processID: -1))
        XCTAssertEqual(BrowserCheckInIdentity.key(browser: "net.imput.helium", processID: 101),
            "process:101:net.imput.helium")
    }

    func testRecordsOverallAndPerBrowser() {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let d = UserDefaults(suiteName: name)
        let t = Date(timeIntervalSince1970: 1_800_000_000)
        ExtensionPresence.record(browser: "net.imput.helium", at: t, in: d)
        XCTAssertEqual(d?.object(forKey: ExtensionPresence.anyBrowserKey) as? Date, t)
        XCTAssertEqual(ExtensionPresence.lastSeen(browser: "net.imput.helium", in: d), t)
        XCTAssertNil(ExtensionPresence.lastSeen(browser: "com.google.Chrome", in: d))
    }

    func testUnknownLauncherStillRecordsTheOverallStamp() {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let d = UserDefaults(suiteName: name)
        ExtensionPresence.record(browser: nil, in: d)
        XCTAssertNotNil(d?.object(forKey: ExtensionPresence.anyBrowserKey))
    }

    func testOutermostAppBundleNamesTheBrowser() {
        // A helper nested inside the browser must resolve to the browser.
        let safari = "/Applications/Safari.app/Contents/MacOS/Safari"
        XCTAssertEqual(ExtensionPresence.bundleIdentifier(containing: safari), "com.apple.Safari")
        XCTAssertNil(ExtensionPresence.bundleIdentifier(containing: "/usr/bin/true"))
    }
}

/// Preference evidence is configuration evidence, not proof of page scanning.
/// All fixtures are isolated; these tests never inspect the person's profiles.
final class BrowserProfileEvidenceTests: XCTestCase {
    private typealias E = BrowserProfileEvidence
    private let now = Date(timeIntervalSince1970: 1_800_000_000)
    private let id = "hisn-accepted-id"

    private func json(_ value: [String: Any]) throws -> Data {
        try JSONSerialization.data(withJSONObject: value)
    }
    private func snapshot(_ profiles: [String: [String: Data]], ids: Set<String>? = nil,
                          maximumBytes: Int = 20 * 1024 * 1024) throws -> E.Snapshot {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("hisn-guard-profiles-\(UUID())")
        defer { try? FileManager.default.removeItem(at: root) }
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        for (folder, files) in profiles {
            let directory = root.appendingPathComponent(folder)
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            for (name, data) in files { try data.write(to: directory.appendingPathComponent(name)) }
        }
        return E.inspect(root: root, ids: ids ?? [id], maximumBytes: maximumBytes)
    }
    private func catalogue(_ entries: [String: Any]) throws -> Data {
        try json(["extensions": ["settings": entries]])
    }

    func testLegacyAndModernExplicitDisablement() {
        XCTAssertEqual(E.entryState(["state": 0]), .explicitLoss)
        XCTAssertEqual(E.entryState(["state": 1]), .noExplicitLoss)
        XCTAssertEqual(E.entryState(["disable_reasons": [1]]), .explicitLoss)
        XCTAssertEqual(E.entryState(["disable_reasons": 4]), .explicitLoss)
        XCTAssertEqual(E.entryState(["disable_reasons": [Int]()]), .noExplicitLoss)
        XCTAssertEqual(E.entryState(["disable_reasons": 0]), .noExplicitLoss)
    }
    func testMissingStateAloneAndMalformedFieldsAreNotRemovalEvidence() {
        let malformed: [Any] = ["invalid", [String: Any](), ["location": 4],
            ["state": false], ["state": 2], ["state": -1], ["state": 0.5], ["state": 0.0],
            ["state": 1, "disable_reasons": "bad"], ["disable_reasons": false],
            ["disable_reasons": [1, "bad"]], ["disable_reasons": [-1]],
            ["disable_reasons": [0]], ["disable_reasons": 1.0], ["disable_reasons": [1.0]],
            ["disable_reasons": Double.nan]]
        for entry in malformed { XCTAssertEqual(E.entryState(entry), .unconfirmed, "\(entry)") }
    }
    func testHealthyDefaultDoesNotHideDisabledSecondProfile() throws {
        let result = try snapshot([
            "Default": ["Preferences": catalogue([id: ["state": 1]])],
            "Profile 1": ["Secure Preferences": catalogue([id: ["disable_reasons": [1]]])]])
        XCTAssertTrue(result.enumerationVerified)
        XCTAssertEqual(result.profiles, [.init(folder: "Default", state: .noExplicitLoss),
                                         .init(folder: "Profile 1", state: .explicitLoss)])
    }
    func testReadableCatalogueWithoutAnAcceptedIDIsExplicitLoss() throws {
        let result = try snapshot(["Default": ["Preferences": catalogue(["another": ["state": 1]])]])
        XCTAssertEqual(result.profiles.first?.state, .explicitLoss)
    }
    func testMetadataOnlyAndEmptyNewProfileStayUnconfirmed() throws {
        let result = try snapshot(["Default": ["Preferences": json(["profile": ["name": "Fixture"]])],
                                   "Profile 1": [:]])
        XCTAssertEqual(result.profiles.map(\.state), [.unconfirmed, .unconfirmed])
    }
    func testCorruptSecurePreferencesCannotBeDeclaredRemoved() throws {
        let result = try snapshot(["Default": ["Preferences": catalogue([:]),
            "Secure Preferences": Data("not-json".utf8)]])
        XCTAssertEqual(result.profiles.first?.state, .unconfirmed)
    }
    func testModernRegisteredCopyWithoutLegacyStateIsNotOff() throws {
        let result = try snapshot(["Default": ["Preferences": json(["profile": [:]]),
            "Secure Preferences": catalogue([id: ["location": 4, "disable_reasons": [Int]()]])]])
        XCTAssertEqual(result.profiles.first?.state, .noExplicitLoss)
    }
    func testConflictingSourcesStayUnconfirmed() throws {
        let result = try snapshot(["Default": ["Preferences": catalogue([id: ["state": 1]]),
            "Secure Preferences": catalogue([id: ["state": 0]])]])
        XCTAssertEqual(result.profiles.first?.state, .unconfirmed)
    }
    func testAlternativeAcceptedCopyPreventsAnExplicitOffVerdict() throws {
        let result = try snapshot(["Default": ["Preferences": catalogue([
            id: ["state": 0], "published-copy": ["disable_reasons": [Int]()]
        ])]], ids: [id, "published-copy"])
        XCTAssertEqual(result.profiles.first?.state, .noExplicitLoss)
    }
    func testMissingRootNoIDsAndGuestProfilesAreNotClaimedVerified() throws {
        let absent = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        XCTAssertEqual(E.inspect(root: absent, ids: [id]), .unavailable)
        XCTAssertEqual(try snapshot(["Default": ["Preferences": catalogue([:])]], ids: []), .unavailable)
        XCTAssertEqual(try snapshot(["Guest Profile": ["Preferences": catalogue([:])]]), .unavailable)
        let regular = try snapshot(["Default": ["Preferences": catalogue([id: ["state": 1]])],
            "Guest Profile": ["Preferences": catalogue([:])]])
        XCTAssertEqual(regular.profiles.count, 1)
    }
    func testWrongCatalogueShapeAndUnknownAcceptedCopyStayUnconfirmed() throws {
        XCTAssertEqual(try snapshot(["Default": ["Preferences": json(["extensions": "bad"])]])
            .profiles.first?.state, .unconfirmed)
        XCTAssertEqual(try snapshot(["Default": ["Preferences": catalogue([id: [String: Any]()])]])
            .profiles.first?.state, .unconfirmed)
    }
    func testReadBudgetExhaustionCannotBeDeclaredRemoval() throws {
        let preferences = try catalogue([:])
        let result = try snapshot(["Default": ["Preferences": preferences],
                                   "Profile 1": ["Preferences": preferences]],
                                  maximumBytes: preferences.count)
        XCTAssertEqual(result.profiles.map(\.state), [.explicitLoss, .unconfirmed])
        XCTAssertEqual(try snapshot(["Default": ["Preferences": preferences]], maximumBytes: 0), .unavailable)
    }
    private func evidence(_ state: E.State) -> E.Snapshot {
        .init(enumerationVerified: true, profiles: [.init(folder: "Profile 1", state: state)])
    }
    func testTwoSeparatedReadsRequiredAndRepeatedFastReadsDoNotConfirm() {
        var check = E.Confirmation()
        check.observe(evidence(.explicitLoss), at: now)
        XCTAssertEqual(check.confirmed(at: now), [])
        check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(1))
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(1)), [])
        check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(15))
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(15)), ["Profile 1"])
    }
    func testReenabledOrUnknownEvidenceClearsProfileClosureEvidence() {
        for recovered: E.State in [.noExplicitLoss, .unconfirmed] {
            var check = E.Confirmation()
            check.observe(evidence(.explicitLoss), at: now)
            check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(15))
            check.observe(evidence(recovered), at: now.addingTimeInterval(30))
            XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(30)), [])
        }
    }
    func testOldFutureAndUnavailableEvidenceDoNotConfirmClosure() {
        var check = E.Confirmation()
        check.observe(evidence(.explicitLoss), at: now)
        check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(15))
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(14)), [])
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(61)), [])
        check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(100))
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(100)), [])
        check.observe(.unavailable, at: now.addingTimeInterval(115))
        check.observe(evidence(.explicitLoss), at: now.addingTimeInterval(130))
        XCTAssertEqual(check.confirmed(at: now.addingTimeInterval(130)), [])
    }
    func testConfirmedProfileLossOverridesFreshBundleHeartbeatButRecoveryCancelsIt() {
        typealias P = BrowserGuardPolicy
        var session = P.Session()
        let warned = P.verdict(coverage: .needsExtension, lastSeen: now, now: now,
            firstViolation: nil, profileLoss: true)
        XCTAssertEqual(warned, .warn(.profileUnprotected,
                                     closeAt: now.addingTimeInterval(P.warnProfileLoss)))
        session.observe(warned, browser: id, at: now, verifiedConnection: true)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: now,
            now: now.addingTimeInterval(P.warnProfileLoss),
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
        let recovered = P.verdict(coverage: .needsExtension, lastSeen: now, now: now,
            firstViolation: now, profileLoss: false)
        XCTAssertEqual(recovered, .ok)
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension,
            lastSeen: now, now: now, profileLoss: true))
        XCTAssertFalse(P.shouldForceClose(active: false, coverage: .needsExtension,
            lastSeen: now, now: now, profileLoss: true))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .exempt,
            lastSeen: now, now: now, profileLoss: true))
    }
    func testConfirmedOffProfileCannotRenewWithAnotherProfilesHeartbeat() {
        typealias P = BrowserGuardPolicy
        var session = P.Session()
        _ = session.graceStart(browser: id, now: now, notBefore: now, instance: "healthy")
        session.observe(.ok, browser: id, at: now, verifiedConnection: true)
        let warned = now.addingTimeInterval(15)
        for attempt in 0..<5 {
            let time = warned.addingTimeInterval(Double(attempt) * 5)
            _ = session.graceStart(browser: id, now: time, notBefore: now,
                                   instance: "restart-\(attempt)")
            let verdict = P.verdict(coverage: .needsExtension, lastSeen: time, now: time,
                firstViolation: session.firstViolation(browser: id),
                profileLoss: true)
            XCTAssertEqual(verdict, .warn(.profileUnprotected,
                closeAt: warned.addingTimeInterval(P.warnProfileLoss)))
            session.observe(verdict, browser: id, at: time, verifiedConnection: false)
            XCTAssertEqual(session.firstViolation(browser: id), warned)
        }
        let closed = warned.addingTimeInterval(P.warnProfileLoss)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: closed, now: closed,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
    }
    func testRelaunchRefreshHoldsCachedProfileClosureWithoutResettingWarning() {
        typealias P = BrowserGuardPolicy
        let first = now.addingTimeInterval(-P.warnProfileLoss)
        var session = P.Session()
        session.observe(.warn(.profileUnprotected, closeAt: first.addingTimeInterval(P.warnProfileLoss)),
                        browser: id, at: first)
        let pending = P.verdict(coverage: .needsExtension, lastSeen: now, now: now,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true, profileRefreshPending: true)
        XCTAssertEqual(pending, .warn(.profileUnprotected, closeAt: now.addingTimeInterval(1)))
        session.observe(pending, browser: id, at: now)
        XCTAssertEqual(session.firstViolation(browser: id), first)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: now, now: now,
            firstViolation: session.firstViolation(browser: id),
            profileLoss: true), .close(.profileUnprotected))
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: now, now: now,
            firstViolation: first, profileLoss: false), .ok)
        // Refreshing profile settings does not suspend a missing heartbeat.
        // Once the profile evidence is gone, silence still closes on the
        // inherited deadline; only a heartbeat cancels it.
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
            firstViolation: first,
            profileRefreshPending: true), .close(.extensionSilent))
    }
    func testRunningProfileRequiresAReadingAtOriginalWarningDeadline() {
        typealias P = BrowserGuardPolicy
        let deadline = now.addingTimeInterval(P.warnProfileLoss)
        XCTAssertFalse(P.profileRefreshRequired(profileLoss: true, checkedAt: now,
            now: deadline.addingTimeInterval(-1), firstViolation: now))
        XCTAssertTrue(P.profileRefreshRequired(profileLoss: true,
            checkedAt: deadline.addingTimeInterval(-15), now: deadline,
            firstViolation: now))
        XCTAssertTrue(P.profileRefreshRequired(profileLoss: true, checkedAt: nil, now: deadline,
            firstViolation: now))
        XCTAssertFalse(P.profileRefreshRequired(profileLoss: true, checkedAt: deadline, now: deadline,
            firstViolation: now))
        XCTAssertTrue(P.profileRefreshRequired(profileLoss: true,
            checkedAt: deadline.addingTimeInterval(1), now: deadline,
            firstViolation: now))
        XCTAssertFalse(P.profileRefreshRequired(profileLoss: false, checkedAt: nil, now: deadline,
            firstViolation: now))
    }
    func testProfileRefreshDeadlineIsTheClosureDeadline() {
        typealias P = BrowserGuardPolicy
        let deadline = now.addingTimeInterval(P.warnProfileLoss)
        XCTAssertTrue(P.profileRefreshRequired(profileLoss: true, checkedAt: now, now: deadline,
            firstViolation: now))
        XCTAssertFalse(P.profileRefreshRequired(profileLoss: true, checkedAt: deadline,
            now: deadline.addingTimeInterval(1), firstViolation: now))
    }
    func testForceRereadNeedsSameStillConfirmedExplicitLoss() {
        let off = E.Snapshot(enumerationVerified: true,
            profiles: [.init(folder: "Profile 1", state: .explicitLoss)])
        XCTAssertTrue(E.lossPersists(in: off, confirmedFolders: ["Profile 1"]))
        XCTAssertFalse(E.lossPersists(in: off, confirmedFolders: []))
        XCTAssertFalse(E.lossPersists(in: off, confirmedFolders: ["Default"]))
        XCTAssertFalse(E.lossPersists(in: .unavailable, confirmedFolders: ["Profile 1"]))
        for state in [E.State.noExplicitLoss, .unconfirmed] {
            XCTAssertFalse(E.lossPersists(in: .init(enumerationVerified: true,
                profiles: [.init(folder: "Profile 1", state: state)]), confirmedFolders: ["Profile 1"]))
        }
    }
}

/// Private (Incognito) windows in a linked browser whose extension is healthy.
///
/// The extension cannot run inside a private window it is not allowed in, and
/// nothing can see whether one is open, so the guard judges the open door: the
/// extension's own per-process "Allow in Incognito" answer, unless a managed
/// policy turns private windows off.
final class BrowserGuardPrivateWindowTests: XCTestCase {

    private let now = Date(timeIntervalSince1970: 1_800_000_000)
    private typealias P = BrowserGuardPolicy

    /// A connected extension (checked in five seconds ago) with the given
    /// private-window evidence.
    private func verdict(_ privateWindows: P.PrivateWindows, locked: Bool,
                         firstViolationAgo: TimeInterval? = nil,
                         graceStartAgo: TimeInterval? = nil,
                         shownDeadlineIn: TimeInterval? = nil,
                         lastSeenAgo: TimeInterval? = 5) -> P.Verdict {
        P.verdict(coverage: .needsExtension,
                  lastSeen: lastSeenAgo.map { now.addingTimeInterval(-$0) },
                  now: now,
                  graceStart: graceStartAgo.map { now.addingTimeInterval(-$0) },
                  firstViolation: firstViolationAgo.map { now.addingTimeInterval(-$0) },
                  privateWindows: privateWindows, locked: locked,
                  shownDeadline: shownDeadlineIn.map { now.addingTimeInterval($0) })
    }

    // MARK: Evidence

    func testAllowedFromThisProcessIsCoverage() {
        XCTAssertEqual(P.privateWindows(answer: true, answeredAt: now.addingTimeInterval(-10),
                                        launchedAt: now.addingTimeInterval(-600), now: now,
                                        policyDisables: false), .allowed)
        XCTAssertEqual(P.privateWindows(answer: false, answeredAt: now.addingTimeInterval(-10),
                                        launchedAt: now.addingTimeInterval(-600), now: now,
                                        policyDisables: false), .notAllowed)
    }

    func testAPolicyThatDisablesPrivateWindowsLeavesNothingToEnforce() {
        for answer in [false, true, nil] as [Bool?] {
            XCTAssertEqual(P.privateWindows(answer: answer, answeredAt: now, launchedAt: nil,
                                            now: now, policyDisables: true), .disabledByPolicy)
        }
        XCTAssertEqual(verdict(.disabledByPolicy, locked: true), .ok)
        XCTAssertEqual(verdict(.disabledByPolicy, locked: false), .ok)
    }

    func testAMissingAnswerIsUnknownNeverAllowed() {
        // An older extension sends no field: no answer, no time.
        XCTAssertEqual(P.privateWindows(answer: nil, answeredAt: nil, launchedAt: nil,
                                        now: now, policyDisables: false), .unknown)
        // A value with no stamp (a bridge from before the stamp existed).
        XCTAssertEqual(P.privateWindows(answer: true, answeredAt: nil, launchedAt: nil,
                                        now: now, policyDisables: false), .unknown)
        XCTAssertTrue(P.PrivateWindows.unknown.isGap)
        XCTAssertFalse(P.PrivateWindows.allowed.isGap)
        XCTAssertFalse(P.PrivateWindows.disabledByPolicy.isGap)
    }

    func testAStaleOrFutureAnswerIsUnknown() {
        XCTAssertEqual(P.privateWindows(answer: true, answeredAt: now.addingTimeInterval(-(P.staleAfter + 1)),
                                        launchedAt: nil, now: now, policyDisables: false), .unknown,
                       "heartbeats that stopped carrying the answer leave it to expire")
        XCTAssertEqual(P.privateWindows(answer: true, answeredAt: now.addingTimeInterval(P.clockSkewTolerance + 60),
                                        launchedAt: nil, now: now, policyDisables: false), .unknown,
                       "a clock wound back cannot keep an old answer fresh")
    }

    func testARestartedBrowserCannotBorrowThePreviousProcessAnswer() {
        // Same PID reused: the stamp predates this process's launch.
        XCTAssertEqual(P.privateWindows(answer: true, answeredAt: now.addingTimeInterval(-20),
                                        launchedAt: now.addingTimeInterval(-10), now: now,
                                        policyDisables: false), .unknown)
    }

    func testTheAnswerIsRecordedPerProcessWithItsTime() throws {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        ExtensionPresence.record(browser: "com.google.Chrome", processID: 42,
                                 at: now, incognitoAllowed: true, in: defaults)
        let answer = try XCTUnwrap(ExtensionPresence.incognitoAnswer(
            browser: "com.google.Chrome", processID: 42, in: defaults))
        XCTAssertTrue(answer.allowed)
        XCTAssertEqual(answer.at, now)
        XCTAssertNil(ExtensionPresence.incognitoAnswer(browser: "com.google.Chrome", processID: 43,
                                                       in: defaults),
                     "a restarted browser (new process) starts with no answer")
        XCTAssertNil(ExtensionPresence.incognitoAnswer(browser: "com.microsoft.edgemac", processID: 42,
                                                       in: defaults))
    }

    func testAHeartbeatWithoutTheFieldLeavesNoAnswerAndDoesNotRefreshAnOldOne() throws {
        let name = TestNamespace.make()
        defer { TestNamespace.dispose(name) }
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        // Older extension: check-ins arrive, the field never does.
        ExtensionPresence.record(browser: "com.google.Chrome", processID: 7, at: now, in: defaults)
        XCTAssertNil(ExtensionPresence.incognitoAnswer(browser: "com.google.Chrome", processID: 7,
                                                       in: defaults))
        // An answer, then heartbeats without it: the answer keeps its own time
        // and expires instead of riding on the newer heartbeats.
        ExtensionPresence.record(browser: "com.google.Chrome", processID: 8, at: now,
                                 incognitoAllowed: true, in: defaults)
        let later = now.addingTimeInterval(P.staleAfter + 30)
        ExtensionPresence.record(browser: "com.google.Chrome", processID: 8, at: later, in: defaults)
        let answer = try XCTUnwrap(ExtensionPresence.incognitoAnswer(
            browser: "com.google.Chrome", processID: 8, in: defaults))
        XCTAssertEqual(answer.at, now)
        XCTAssertEqual(P.privateWindows(answer: answer.allowed, answeredAt: answer.at, launchedAt: nil,
                                        now: later, policyDisables: false), .unknown)
    }

    // MARK: Verdicts

    func testAllowedIsLeftAlone() {
        XCTAssertEqual(verdict(.allowed, locked: false), .ok)
        XCTAssertEqual(verdict(.allowed, locked: true), .ok)
    }

    func testNotAllowedOutsideALockWarnsForFiveMinutesThenCloses() {
        XCTAssertEqual(verdict(.notAllowed, locked: false),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(P.warnPrivateWindows)))
        XCTAssertEqual(verdict(.notAllowed, locked: false, firstViolationAgo: P.warnPrivateWindows - 1),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(1)))
        XCTAssertEqual(verdict(.notAllowed, locked: false, firstViolationAgo: P.warnPrivateWindows),
                       .close(.privateWindowsNotAllowed))
    }

    func testNotAllowedDuringALockGetsTheShorterCountdown() {
        XCTAssertLessThan(P.warnPrivateWindowsLocked, P.warnPrivateWindows)
        XCTAssertGreaterThanOrEqual(P.warnPrivateWindowsLocked, P.launchGrace + 30,
            "room for the reload and the next thirty-second heartbeat that proves the fix")
        XCTAssertEqual(verdict(.notAllowed, locked: true),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(P.warnPrivateWindowsLocked)))
        XCTAssertEqual(verdict(.notAllowed, locked: true, firstViolationAgo: P.warnPrivateWindowsLocked),
                       .close(.privateWindowsNotAllowed))
    }

    func testUnknownIsShownOutsideALockAndEnforcedDuringOne() {
        XCTAssertEqual(verdict(.unknown, locked: false), .ok,
                       "an older extension outside a lock is a visible gap, not a closure")
        XCTAssertNil(P.privateWindowsReason(.unknown, locked: false))
        XCTAssertEqual(verdict(.unknown, locked: true),
                       .warn(.privateWindowsUnconfirmed, closeAt: now.addingTimeInterval(P.warnPrivateWindows)))
        XCTAssertEqual(verdict(.unknown, locked: true, firstViolationAgo: P.warnPrivateWindows),
                       .close(.privateWindowsUnconfirmed))
    }

    func testASilentExtensionIsJudgedAsSilenceNotAsPrivateWindows() {
        XCTAssertEqual(verdict(.notAllowed, locked: true, lastSeenAgo: nil),
                       .warn(.extensionSilent, closeAt: now.addingTimeInterval(P.warnSilent)))
    }

    func testAFreshlyLaunchedBrowserKeepsTimeToReachTheSwitch() {
        // A relaunch after a closure inherits an old violation but still gets
        // the launch grace to open the extensions page.
        XCTAssertEqual(verdict(.notAllowed, locked: true, firstViolationAgo: 1_000, graceStartAgo: 0),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(P.launchGrace)))
    }

    func testALockStartingMidCountdownDoesNotCloseAtOnce() {
        // 200 s into a five-minute warning a lock begins: the two-minute
        // countdown has already run out, but the person was shown 100 s more.
        XCTAssertEqual(verdict(.notAllowed, locked: true, firstViolationAgo: 200, shownDeadlineIn: 100),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(P.launchGrace)))
        // And never later than what was shown.
        XCTAssertEqual(verdict(.notAllowed, locked: true, firstViolationAgo: 200, shownDeadlineIn: 20),
                       .warn(.privateWindowsNotAllowed, closeAt: now.addingTimeInterval(20)))
    }

    func testAlternatingReasonsBuysNoTime() {
        // Switching the extension off near the end of a private-window
        // warning: silence would close at once, the shown deadline still holds.
        let shown = now.addingTimeInterval(10)
        XCTAssertEqual(P.verdict(coverage: .needsExtension, lastSeen: nil, now: now,
                                 firstViolation: now.addingTimeInterval(-290),
                                 shownDeadline: shown),
                       .warn(.extensionSilent, closeAt: shown))
    }

    func testTheSessionRemembersTheShownDeadlineForTheCurrentViolationOnly() {
        var session = P.Session()
        let closeAt = now.addingTimeInterval(P.warnPrivateWindows)
        session.observe(.warn(.privateWindowsNotAllowed, closeAt: closeAt), browser: "b", at: now)
        XCTAssertEqual(session.shownDeadline(browser: "b"), closeAt)
        session.observe(.ok, browser: "b", at: now.addingTimeInterval(5))
        XCTAssertNil(session.shownDeadline(browser: "b"), "a fixed browser starts clean")
        session.observe(.warn(.privateWindowsNotAllowed, closeAt: closeAt), browser: "b", at: now)
        session.reset()
        XCTAssertNil(session.shownDeadline(browser: "b"))
    }

    func testForceCloseRechecksPrivateWindows() {
        let alive = now.addingTimeInterval(-5)
        XCTAssertTrue(P.shouldForceClose(active: true, coverage: .needsExtension, lastSeen: alive,
                                         now: now, privateWindowsEnforced: true))
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension, lastSeen: alive,
                                          now: now, privateWindowsEnforced: false),
                       "allowing Incognito in the last seconds saves the browser")
        XCTAssertFalse(P.shouldForceClose(active: true, coverage: .needsExtension, lastSeen: alive,
                                          now: now, checkInsTrustworthy: false,
                                          privateWindowsEnforced: true))
    }

    // MARK: What the person sees

    func testTheFixOpensHisnInThatBrowsersExtensionsPage() {
        let id = "hfhaffbmoeepcdolgejeidkgaoapcjig"
        XCTAssertEqual(BrowserGuard.privateWindowFixURL(bundleID: "com.google.Chrome", extensionID: id)
                        .absoluteString, "chrome://extensions/?id=\(id)")
        XCTAssertEqual(BrowserGuard.privateWindowFixURL(bundleID: "com.microsoft.edgemac", extensionID: id)
                        .absoluteString, "edge://extensions/?id=\(id)")
        XCTAssertEqual(BrowserGuard.privateWindowFixURL(bundleID: "com.microsoft.edgemac.Beta", extensionID: id)
                        .absoluteString, "edge://extensions/?id=\(id)")
        XCTAssertEqual(BrowserGuard.privateWindowFixURL(bundleID: "com.brave.Browser", extensionID: nil)
                        .absoluteString, "chrome://extensions/")
        XCTAssertEqual(BrowserGuard.privateWindowFixURL(bundleID: "com.google.Chrome", extensionID: "x&y=1")
                        .absoluteString, "chrome://extensions/", "only a real extension id goes in the link")
    }

    @MainActor
    func testTheMessagesNameTheBrowserAndTheSwitch() {
        for reason in [P.Reason.privateWindowsNotAllowed, .privateWindowsUnconfirmed] {
            XCTAssertTrue(reason.isPrivateWindows)
            let text = BrowserGuard.message(name: "Chrome", reason: reason)
            XCTAssertTrue(text.contains("Chrome"))
            XCTAssertTrue(text.contains("Allow in Incognito"))
        }
        XCTAssertFalse(P.Reason.extensionSilent.isPrivateWindows)
        XCTAssertTrue(BrowserGuard.privateGapMessage(name: "Brave").contains("Brave"))
    }
}
