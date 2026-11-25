import AppKit
import ServiceManagement
import XCTest
@testable import Hisn

/// Firm mode: the lifecycle with it on, the menu's ⌘Q, the lock holding the
/// switch, the helper's relaunch decision, and the helper's status words.
@MainActor
final class FirmModeTests: XCTestCase {
    private var namespace = ""
    private var savedGroup = ""

    override func setUp() {
        super.setUp()
        savedGroup = LockStore.appGroup
        namespace = TestNamespace.make()
        LockStore.appGroup = namespace
    }

    override func tearDown() {
        TestNamespace.dispose(namespace)
        LockStore.appGroup = savedGroup
        super.tearDown()
    }

    private let now = Date(timeIntervalSince1970: 1_800_000_000)

    // MARK: Lifecycle

    func testFirmModeKeepsOrdinaryQuitAHide() {
        for locked in [false, true] {
            XCTAssertFalse(AppLifecyclePolicy.permitsTermination(
                hostingTests: false, endingSession: false, restarting: false, firm: true, locked: locked))
        }
    }

    func testFirmModeNeverStopsLogoutOrShutdown() {
        for locked in [false, true] {
            XCTAssertTrue(AppLifecyclePolicy.permitsTermination(
                hostingTests: false, endingSession: true, restarting: false, removing: true,
                firm: true, locked: locked))
        }
    }

    func testRemovalNeedsFirmModeOffAndNoLock() {
        XCTAssertTrue(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: false, removing: true,
            firm: false, locked: false))
        XCTAssertFalse(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: false, removing: true,
            firm: true, locked: false), "Firm mode refuses removal")
        XCTAssertFalse(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: false, removing: true,
            firm: false, locked: true), "a lock refuses removal")
    }

    func testRemovalUnderFirmModeDoesNotReadTheLock() {
        var reads = 0
        let readLock = { reads += 1; return false }
        XCTAssertFalse(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: false, removing: true,
            firm: true, locked: readLock()))
        XCTAssertEqual(reads, 0)
        XCTAssertTrue(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: false, removing: true,
            firm: false, locked: readLock()))
        XCTAssertEqual(reads, 1)
    }

    func testLanguageRestartStillWorksUnderFirmModeOutsideALock() {
        XCTAssertTrue(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: true, firm: true, locked: false))
        XCTAssertFalse(AppLifecyclePolicy.permitsTermination(
            hostingTests: false, endingSession: false, restarting: true, firm: true, locked: true))
    }

    func testExitReasonsRecordedForTheHelper() {
        XCTAssertEqual(AppLifecyclePolicy.exitReason(endingSession: true, restarting: true, removing: true), .sessionEnd)
        XCTAssertEqual(AppLifecyclePolicy.exitReason(endingSession: false, restarting: false, removing: true), .removal)
        XCTAssertEqual(AppLifecyclePolicy.exitReason(endingSession: false, restarting: true, removing: false), .restart)
    }

    // MARK: Menu

    func testTheQuitCommandIsCloseWindowUnderFirmMode() {
        XCTAssertEqual(AppMenuPolicy.terminationTitle(firm: true), String(localized: "Close window"))
        XCTAssertEqual(AppMenuPolicy.terminationTitle(firm: false), String(localized: "Hide Hisn"))
    }

    func testTheStatusMenuNamesTheHideCommandForFirmMode() {
        func hideTitle(firm: Bool) -> String? {
            let state = StatusMenuState(protectionHeadline: "Protected", managedName: nil, lock: .unlocked,
                                        nextLockStart: nil, pausesToday: nil, blockedToday: nil,
                                        lockLengths: QuickLock.lengths, grayscale: nil, firm: firm)
            for entry in StatusMenuModel.entries(for: state) {
                if case let .action(.hide, title, _) = entry { return title }
            }
            return nil
        }
        XCTAssertEqual(hideTitle(firm: true), String(localized: "Close window"))
        XCTAssertEqual(hideTitle(firm: false), String(localized: "Hide Hisn"))
    }

    /// The real app menu in the test host: ⌘Q exists and none of its items
    /// is AppKit's terminate.
    func testTheAppMenuHasNoQuitItem() throws {
        let appMenu = try XCTUnwrap(NSApp.mainMenu?.items.first?.submenu)
        let terminate = #selector(NSApplication.terminate(_:))
        XCTAssertFalse(appMenu.items.contains { $0.action == terminate }, "no item may quit the app")
        let commandQ = appMenu.items.first { $0.keyEquivalent == "q" && $0.keyEquivalentModifierMask == .command }
        XCTAssertNotNil(commandQ, "⌘Q stays, as hide / Close window")
        XCTAssertEqual(commandQ?.title, AppMenuPolicy.terminationTitle(firm: FirmModeController.shared.isOn))
    }

    func testTheDockIconShowsOnlyWithAWindowUnderFirmMode() {
        XCTAssertEqual(AppMenuPolicy.activationPolicy(firm: true, windowVisible: false), .accessory)
        XCTAssertEqual(AppMenuPolicy.activationPolicy(firm: true, windowVisible: true), .regular)
        XCTAssertEqual(AppMenuPolicy.activationPolicy(firm: false, windowVisible: false), .regular)
    }

    // MARK: The switch and the lock

    func testTurningOffIsRefusedDuringALockAndUnderManagement() {
        XCTAssertEqual(FirmModePolicy.requestOff(isOn: true, pendingAt: nil, locked: true, managed: false, now: now),
                       .refusedLocked)
        XCTAssertEqual(FirmModePolicy.requestOff(isOn: true, pendingAt: nil, locked: false, managed: true, now: now),
                       .refusedManaged)
    }

    func testTurningOffWaitsTheWeakerScheduleDay() {
        XCTAssertEqual(FirmModePolicy.offDelay, ScheduleStore.loosenDelay)
        XCTAssertEqual(FirmModePolicy.requestOff(isOn: true, pendingAt: nil, locked: false, managed: false, now: now),
                       .waiting(until: now.addingTimeInterval(ScheduleStore.loosenDelay)))
    }

    func testAskingAgainDoesNotMoveTheWait() {
        let pending = now.addingTimeInterval(3600)
        XCTAssertEqual(FirmModePolicy.requestOff(isOn: true, pendingAt: pending, locked: false, managed: false,
                                                 now: now.addingTimeInterval(60)),
                       .waiting(until: pending))
    }

    func testAWaitingTurnOffIsHeldByALockThatBeganDuringIt() {
        let due = now.addingTimeInterval(-1)
        XCTAssertTrue(FirmModePolicy.offIsDue(pendingAt: due, locked: false, managed: false, now: now))
        XCTAssertFalse(FirmModePolicy.offIsDue(pendingAt: due, locked: true, managed: false, now: now))
        XCTAssertFalse(FirmModePolicy.offIsDue(pendingAt: due, locked: false, managed: true, now: now))
        XCTAssertFalse(FirmModePolicy.offIsDue(pendingAt: now.addingTimeInterval(60), locked: false,
                                               managed: false, now: now))
        XCTAssertFalse(FirmModePolicy.offIsDue(pendingAt: nil, locked: false, managed: false, now: now))
    }

    func testTheControllerStoresTheSwitchWhereTheHelperReadsIt() {
        let firm = FirmModeController()
        firm.turnOn()
        let defaults = UserDefaults(suiteName: LockStore.appGroup)
        XCTAssertTrue(defaults?.bool(forKey: RelaunchFacts.firmOnKey) ?? false)

        XCTAssertEqual(firm.requestOff(locked: true, managed: false, now: now), .refusedLocked)
        XCTAssertNil(firm.offAt)
        XCTAssertTrue(firm.isOn)

        XCTAssertEqual(firm.requestOff(locked: false, managed: false, now: now),
                       .waiting(until: now.addingTimeInterval(FirmModePolicy.offDelay)))
        firm.applyDue(locked: false, managed: false, now: now.addingTimeInterval(60))
        XCTAssertTrue(firm.isOn, "not before the wait ends")
        firm.applyDue(locked: true, managed: false, now: now.addingTimeInterval(FirmModePolicy.offDelay + 1))
        XCTAssertTrue(firm.isOn, "not during a lock")
        firm.applyDue(locked: false, managed: false, now: now.addingTimeInterval(FirmModePolicy.offDelay + 1))
        XCTAssertFalse(firm.isOn)
        XCTAssertFalse(defaults?.bool(forKey: RelaunchFacts.firmOnKey) ?? true)
        XCTAssertNil(defaults?.object(forKey: RelaunchFacts.firmOffAtKey))
    }

    func testKeepingItOnWithdrawsTheWait() {
        let firm = FirmModeController()
        firm.turnOn()
        _ = firm.requestOff(locked: false, managed: false, now: now)
        XCTAssertNotNil(firm.offAt)
        firm.keepOn()
        XCTAssertNil(firm.offAt)
        firm.applyDue(locked: false, managed: false, now: now.addingTimeInterval(FirmModePolicy.offDelay + 1))
        XCTAssertTrue(firm.isOn)
    }

    // MARK: The helper's decision

    private func decide(firmOn: Bool = true, removed: Bool = false, agent: Bool = false, running: Bool = false,
                        exit: CleanExit? = nil, started: Date? = nil, attempt: Date? = nil,
                        at: Date? = nil) -> RelaunchDecision {
        RelaunchPolicy.decide(firmOn: firmOn, appRemoved: removed, installedAgentCovers: agent,
                              appRunning: running, lastExit: exit,
                              helperStarted: started ?? now.addingTimeInterval(-3600),
                              lastAttempt: attempt, now: at ?? now)
    }

    func testAForceQuitIsUndone() {
        XCTAssertEqual(decide(), .relaunch)
    }

    func testNothingHappensWhileRunningOrWithFirmModeOff() {
        XCTAssertEqual(decide(running: true), .wait(.running))
        XCTAssertEqual(decide(firmOn: false), .wait(.firmOff))
    }

    func testTheInstalledAgentIsNeverRaced() {
        XCTAssertEqual(decide(agent: true), .wait(.installedAgent))
    }

    func testAnAppInTheTrashIsLeftThere() {
        XCTAssertEqual(decide(removed: true), .wait(.appRemoved))
        XCTAssertTrue(RelaunchPolicy.isRemoved(appPath: "/Users/a/.Trash/Hisn.app", exists: true))
        XCTAssertTrue(RelaunchPolicy.isRemoved(appPath: "/Applications/Hisn.app", exists: false))
        XCTAssertFalse(RelaunchPolicy.isRemoved(appPath: "/Applications/Hisn.app", exists: true))
    }

    func testLogoutIsRespectedButACancelledLogoutIsNotForever() {
        let exit = CleanExit(reason: .sessionEnd, at: now.addingTimeInterval(-10))
        XCTAssertEqual(decide(exit: exit), .wait(.cleanExit(.sessionEnd)))
        XCTAssertEqual(decide(exit: exit, at: now.addingTimeInterval(RelaunchPolicy.sessionEndGrace)), .relaunch)
    }

    func testAtLoginTheLastSessionsLogoutDoesNotHoldTheApp() {
        let lastSession = CleanExit(reason: .sessionEnd, at: now.addingTimeInterval(-600))
        XCTAssertEqual(decide(exit: lastSession, started: now.addingTimeInterval(-5)), .relaunch)
    }

    func testARestartIsGivenTimeToOpenItsOwnCopy() {
        let exit = CleanExit(reason: .restart, at: now.addingTimeInterval(-5))
        XCTAssertEqual(decide(exit: exit), .wait(.cleanExit(.restart)))
        XCTAssertEqual(decide(exit: exit, at: now.addingTimeInterval(RelaunchPolicy.restartGrace)), .relaunch)
    }

    func testRemovalIsFinal() {
        let exit = CleanExit(reason: .removal, at: now.addingTimeInterval(-3000))
        XCTAssertEqual(decide(exit: exit), .wait(.cleanExit(.removal)))
    }

    func testOneLaunchAtATime() {
        XCTAssertEqual(decide(attempt: now.addingTimeInterval(-2)), .wait(.launching))
        XCTAssertEqual(decide(attempt: now.addingTimeInterval(-RelaunchPolicy.retryInterval)), .relaunch)
    }

    func testCleanExitRoundTripsThroughDefaults() {
        let exit = CleanExit(reason: .restart, at: now)
        XCTAssertEqual(CleanExit(dictionary: exit.dictionary), exit)
        XCTAssertNil(CleanExit(dictionary: ["reason": "crash", "at": now]))
        XCTAssertNil(CleanExit(dictionary: nil))
    }

    func testTheInstalledAgentCoversOnlyItsOwnAccount() {
        let plist: [String: Any] = ["Label": "app.hisn.agent",
                                    "ProgramArguments": ["/Applications/Hisn.app/Contents/MacOS/Hisn",
                                                         "--background", "--for-user", "amina"]]
        XCTAssertTrue(InstalledAgent.covers(plist, user: "amina"))
        XCTAssertFalse(InstalledAgent.covers(plist, user: "admin"))
        XCTAssertFalse(InstalledAgent.covers(plist.merging(["Disabled": true]) { $1 }, user: "amina"))
        XCTAssertFalse(InstalledAgent.covers(nil, user: "amina"))
        XCTAssertFalse(InstalledAgent.covers(["ProgramArguments": ["/x", "--for-user"]], user: "amina"))
    }

    // MARK: The helper's registration

    func testServiceStatusesMapToWhatThePersonIsTold() throws {
        guard #available(macOS 13.0, *) else { throw XCTSkip("SMAppService is macOS 13") }
        XCTAssertEqual(RelaunchHelperState.from(.enabled), .on)
        XCTAssertEqual(RelaunchHelperState.from(.requiresApproval), .needsApproval)
        XCTAssertEqual(RelaunchHelperState.from(.notRegistered), .off)
        XCTAssertEqual(RelaunchHelperState.from(.notFound), .notFound)
        XCTAssertNil(RelaunchHelperState.off.explanation)
        for state in [RelaunchHelperState.on, .needsApproval, .notFound, .unsigned, .unsupported, .failed("x")] {
            XCTAssertNotNil(state.explanation, "\(state) must say something")
        }
    }

    /// The built app carries the helper where its plist says, under the name
    /// `SMAppService.agent(plistName:)` is given — a mismatch is `.notFound`
    /// at runtime with no other clue.
    func testTheBuiltAppEmbedsTheHelperAndItsAgentPlist() throws {
        let app = Bundle.main.bundleURL
        let plistURL = app.appendingPathComponent("Contents/Library/LaunchAgents/\(RelaunchFacts.plistName)")
        let plist = try XCTUnwrap(NSDictionary(contentsOf: plistURL) as? [String: Any], "agent plist missing")
        XCTAssertEqual(plist["Label"] as? String, RelaunchFacts.label)
        XCTAssertEqual(plist["BundleProgram"] as? String, RelaunchFacts.bundleProgram)
        XCTAssertEqual(plist["AssociatedBundleIdentifiers"] as? [String], [Bundle.main.bundleIdentifier ?? ""])
        XCTAssertEqual(plist["KeepAlive"] as? Bool, true)
        XCTAssertEqual(plist["RunAtLoad"] as? Bool, true)
        let helper = app.appendingPathComponent(RelaunchFacts.bundleProgram).path
        XCTAssertTrue(FileManager.default.isExecutableFile(atPath: helper), "helper missing at \(helper)")
    }
}
