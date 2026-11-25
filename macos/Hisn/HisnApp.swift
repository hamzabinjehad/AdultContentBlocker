import SwiftUI
import AppKit
import CoreServices

/// Keep ordinary Quit requests from stopping background protection, while
/// allowing the system to end a session and an unlocked language restart.
enum AppLifecyclePolicy {
    /// - Parameters:
    ///   - removing: "Quit and remove" in Settings. Allowed only outside a
    ///     lock and with Firm mode off — the one way the app ends on request.
    ///   - firm: Firm mode is on. It does not stop logout or the language
    ///     restart (the helper waits for the new copy); it stops removal.
    static func permitsTermination(hostingTests: Bool, endingSession: Bool,
                                   restarting: Bool, removing: Bool = false, firm: Bool = false,
                                   locked: @autoclosure () -> Bool) -> Bool {
        // Logout and test shutdown must not wait on lock stores or Keychain.
        if hostingTests || endingSession { return true }
        if removing { return !firm && !locked() }
        return restarting && !locked()
    }

    /// Why a permitted termination happened, for Firm mode's helper.
    static func exitReason(endingSession: Bool, restarting: Bool, removing: Bool) -> CleanExit.Reason {
        if endingSession { return .sessionEnd }
        if removing { return .removal }
        return restarting ? .restart : .sessionEnd
    }

    /// A managed duplicate must leave launchd ready to retry if the existing
    /// Finder-launched copy later stops. Manual duplicates can leave normally.
    static func duplicateExitStatus(managed: Bool) -> Int32 {
        managed ? EXIT_FAILURE : EXIT_SUCCESS
    }
}

@main
struct HisnApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        WindowGroup { ContentView() }
            // Resizable, with a floor set by `ContentView` and the first
            // launch's size set by `MainWindow.adopt` — `.defaultSize` is
            // macOS 13, and the same 980×700 has to arrive on macOS 12.
            .commands {
                CommandGroup(replacing: .newItem) {}
                CommandMenu("Go") {
                    ForEach(ContentView.Page.allCases.filter { MacEdition.isUnrot || ($0 != .today && $0 != .progress) }) { page in
                        Button(page.title) { MainWindow.show(page) }
                            .keyboardShortcut(shortcut(for: page), modifiers: .command)
                    }
                }
                CommandMenu("Protection") {
                    Button("Check again") {
                        Task {
                            await FilterController.shared.refresh()
                            await FilterSync.shared.sync()
                        }
                    }
                    .keyboardShortcut("r", modifiers: .command)
                    Button("Take a pause…") { PauseWindowController.shared.show() }
                        .keyboardShortcut("p", modifiers: [.command, .shift])
                    Button("Check a website…") {
                        AppNavigation.shared.siteCheckRequested = true
                        MainWindow.show(.overview)
                    }
                    .keyboardShortcut("k", modifiers: .command)
                    Button("Start a lock…") { MainWindow.show(.lock) }
                        .keyboardShortcut("l", modifiers: [.command, .shift])
                }
                TerminationCommands(firm: FirmModeController.shared)
            }
    }

    private func shortcut(for page: ContentView.Page) -> KeyEquivalent {
        switch page {
        case .today:    return "0"
        case .progress: return "9"
        case .overview: return "1"
        case .setup:    return "2"
        case .rules:    return "3"
        case .focus:    return "4"
        case .lock:     return "5"
        case .settings: return "6"
        }
    }
}

/// The app menu's ⌘Q. There is no Quit: ordinary Quit hides the window, and
/// with Firm mode on the command says what it does — Close window.
struct TerminationCommands: Commands {
    @ObservedObject var firm: FirmModeController

    var body: some Commands {
        CommandGroup(replacing: .appTermination) {
            Button(AppMenuPolicy.terminationTitle(firm: firm.isOn)) { MainWindow.hide() }
                .keyboardShortcut("q")
        }
    }
}

/// Launch-time work.
///
/// The important line is `reassertIfNeeded`. The single most common way a lock
/// silently stops working is that the filter got disabled — by a macOS update,
/// by a crash, or by someone toggling it in System Settings — and nobody
/// noticed. Re-arming on every launch turns a permanent hole into a gap that
/// closes the next time the app opens.
///
/// `installIfNeeded` belongs in the same list for the same reason: a browser
/// extension that can never reach this app is a permanent hole too, just a
/// quieter one — nothing crashes, nothing errors, blocking simply never turns
/// on. See `NativeMessagingInstaller` for why this cannot be a one-time setup
/// step.
final class AppDelegate: NSObject, NSApplicationDelegate {

    private var protectionActivity: NSObjectProtocol?
    static var restartRequested = false
    /// "Quit and remove" in Settings asked for this quit.
    static var removalRequested = false
    /// Why the permitted termination under way is happening, recorded for
    /// Firm mode's helper as the app ends.
    private static var exitReason: CleanExit.Reason?

    static var isAgentManaged: Bool {
        CommandLine.arguments.contains("--background")
            && CommandLine.arguments.contains("--for-user")
    }

    /// True when this process is the host for the unit tests. None of the
    /// launch work below may run then: it rewrote the browsers' real
    /// native-messaging manifests to point at the throwaway test build, and
    /// started a browser guard that judged this Mac's browsers against the
    /// short locks the tests write.
    static var isHostingTests: Bool {
        ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil
            || NSClassFromString("XCTestCase") != nil
    }

    /// `unrot://` addresses (`AppLink`), from the browser extension through
    /// the bridge. Installed before launch finishes, so an address that
    /// launched the app is not missed, and in place of the default handler,
    /// so SwiftUI does not open a second window for it.
    func applicationWillFinishLaunching(_ notification: Notification) {
        guard !Self.isHostingTests else { return }
        NSAppleEventManager.shared().setEventHandler(self, andSelector: #selector(handleGetURL(_:withReply:)),
                                                     forEventClass: AEEventClass(kInternetEventClass),
                                                     andEventID: AEEventID(kAEGetURL))
    }

    @objc private func handleGetURL(_ event: NSAppleEventDescriptor, withReply reply: NSAppleEventDescriptor) {
        guard let text = event.paramDescriptor(forKeyword: AEKeyword(keyDirectObject))?.stringValue,
              text.count <= 200, let url = URL(string: text), let link = AppLink.parse(url) else { return }
        Task { @MainActor in AppLinkHandler.perform(link) }
    }

    func applicationDidFinishLaunching(_ notification: Notification) {
        guard !Self.isHostingTests else { return }
        // The login agent lives in /Library/LaunchAgents, which loads in every
        // account — the partner's administrator account too. It names the
        // account it protects; anywhere else, leave quietly. A successful
        // exit, so KeepAlive does not bring it back.
        let args = CommandLine.arguments
        if let i = args.firstIndex(of: "--for-user"), i + 1 < args.count,
           args[i + 1] != NSUserName() {
            exit(0)
        }
        // One guard per app bundle. A managed duplicate exits unsuccessfully
        // so launchd retries: a Finder-launched copy must not permanently take
        // away supervision if it is later force-quit. Other accounts exited
        // successfully above and are never retried.
        if let other = NSRunningApplication.runningApplications(
                withBundleIdentifier: Bundle.main.bundleIdentifier ?? "")
            .first(where: { $0.processIdentifier != getpid()
                            && $0.bundleURL?.standardizedFileURL
                               == Bundle.main.bundleURL.standardizedFileURL }) {
            if !Self.isAgentManaged { other.activate() }
            exit(AppLifecyclePolicy.duplicateExitStatus(managed: Self.isAgentManaged))
        }
        // Hidden windows must not let App Nap defer browser checks or daily
        // lock timers. This activity still allows normal system sleep.
        protectionActivity = ProcessInfo.processInfo.beginActivity(
            options: .userInitiatedAllowingIdleSystemSleep,
            reason: "Maintain browser protection and scheduled locks")
        NativeMessagingInstaller.installIfNeeded()
        AppLanguage.publish()
        // The menu bar item is how the app is reached once its window is
        // hidden, and the only place a running lock's time left shows without
        // opening anything. A status item rather than `MenuBarExtra`: that
        // scene is macOS 13, and the item has to exist on macOS 12 too.
        StatusItemController.shared.start()
        // Firm mode: forget the last clean exit, apply a turn-off that came
        // due, and register or unregister the helper to match the switch.
        Task { @MainActor in FirmModeController.shared.start() }
        BrowserGuard.shared.start()
        // Unrot's distraction rules for apps: waits, limits, schedules, Focus.
        Task { @MainActor in DistractionEnforcer.shared.start() }
        FilterSync.shared.start()
        Task { @MainActor in ScreenGrayscale.shared.start() }
        Task { @MainActor in
            await FilterController.shared.reassertIfNeeded()
        }
        // The list check is the app's only launch-time network traffic. The
        // previous list stays enforced, so waiting a few seconds costs no
        // protection and keeps the first frame quiet — the launch no longer
        // looks like an app that is "downloading something" before it has
        // explained itself. The hourly tick still runs afterwards.
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 30 * 1_000_000_000)
            await ListUpdater.shared.updateIfStale()
        }
        // Started at login by the LaunchAgent (`macos/install.sh`): run the
        // guard and the updater without putting a window in front of anyone.
        if CommandLine.arguments.contains("--background") {
            // Not the guard's countdown panel, which may already be up.
            // Hiding, not closing: the window group's window is the one the
            // menu bar reopens, and macOS 12 has no way to remake it.
            DispatchQueue.main.async {
                MainWindow.hide()
            }
        }
    }

    /// Closing the window never quits. It used to, whenever no lock ran — and
    /// started at login with its window closed, the app then exited at once,
    /// so the daily lock had no process to start it and the menu bar icon was
    /// gone. Hisn stays in the background, and the window comes back from the
    /// menu bar or the Dock.
    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        false
    }

    /// Clicking the Dock icon brings the window back after its close button
    /// hid it. The window is hidden, never destroyed, so this is a show — the
    /// same call the menu bar's Open Hisn makes.
    func applicationShouldHandleReopen(_ sender: NSApplication, hasVisibleWindows flag: Bool) -> Bool {
        if !flag, !Self.isHostingTests {
            MainWindow.show(AppNavigation.shared.page ?? .overview)
        }
        return true
    }

    /// Ordinary Quit closes the interface while protection keeps running.
    /// Logout, restart and shutdown remain available; the installed agent,
    /// or Firm mode's helper, restores the app after a crash or force-quit.
    /// "Quit and remove" ends it outside a lock with Firm mode off.
    func applicationShouldTerminate(_ sender: NSApplication) -> NSApplication.TerminateReply {
        let endingSession = Self.systemIsEndingSession
        let removing = Self.removalRequested
        let firm = FirmModeController.shared.isOn
        if AppLifecyclePolicy.permitsTermination(hostingTests: Self.isHostingTests,
                endingSession: endingSession,
                restarting: Self.restartRequested, removing: removing, firm: firm,
                locked: EffectiveLock.isLocked) {
            if endingSession {
                Self.restartRequested = false
                Self.removalRequested = false
            }
            Self.exitReason = AppLifecyclePolicy.exitReason(
                endingSession: endingSession, restarting: Self.restartRequested, removing: Self.removalRequested)
            return .terminateNow
        }
        Self.restartRequested = false
        Self.removalRequested = false
        MainWindow.hide()
        return .terminateCancel
    }

    func applicationWillTerminate(_ notification: Notification) {
        if let protectionActivity {
            ProcessInfo.processInfo.endActivity(protectionActivity)
            self.protectionActivity = nil
        }
        // Tell Firm mode's helper this was on purpose, so it does not open
        // the app again. A force-quit never reaches this line.
        if !Self.isHostingTests, let reason = Self.exitReason {
            let defaults = UserDefaults(suiteName: LockStore.appGroup)
            defaults?.set(CleanExit(reason: reason, at: Date()).dictionary, forKey: RelaunchFacts.lastExitKey)
            defaults?.synchronize()
        }
        // A successful exit would stand the agent down until the next login.
        // A controlled language restart keeps the replacement supervised.
        if !Self.isHostingTests, Self.restartRequested, Self.isAgentManaged {
            exit(EXIT_FAILURE)
        }
    }

    /// Whether this quit comes from the system ending the session.
    static var systemIsEndingSession: Bool {
        guard let event = NSAppleEventManager.shared().currentAppleEvent,
              event.eventID == AEEventID(kAEQuitApplication),
              let reason = event.attributeDescriptor(forKeyword: AEKeyword(kAEQuitReason))?
                  .enumCodeValue
        else { return false }
        return [kAELogOut, kAEReallyLogOut, kAEShowRestartDialog, kAEShowShutdownDialog,
                kAERestart, kAEShutDown].map { OSType($0) }.contains(reason)
    }
}

/// What each `AppLink` does in the app. Every one goes through the same calls
/// the app's own buttons use, so a Focus from the browser is the menu bar's
/// Focus, and the pass is the panel's pass, behind the same confirmation.
@MainActor
enum AppLinkHandler {
    static func perform(_ link: AppLink) {
        let store = DistractionStore.shared
        store.tick()
        switch link {
        case .open:
            MainWindow.show(MacEdition.isUnrot ? .today : .overview)
        case let .focus(minutes):
            // The menu bar's and Shortcuts' Focus: gentle, the rules' targets and the big feeds.
            let targets = Set(store.book.rules.flatMap(\.targets)).union(RuleTemplate.commonSites)
            _ = store.startFocus(minutes: minutes, intent: "", targets: targets, allowOnly: false, strictness: .gentle)
        case .breathe:
            PauseWindowController.shared.show()
            NSApp.activate(ignoringOtherApps: true)
        case .rules:
            MainWindow.show(.focus)
        case .pass:
            MainWindow.show(.focus)
            guard EmergencyPass.available(lastUsed: store.book.emergencyPassUsed, at: store.clock()) else { return }
            let alert = NSAlert()
            alert.messageText = String(localized: "Use this week’s emergency pass?")
            alert.informativeText = String(localized: "Locked rules and Focus stop until their current window ends. Adult protection stays on. The next pass is in 7 days.")
            alert.addButton(withTitle: String(localized: "Not now"))
            alert.addButton(withTitle: String(localized: "Use the pass"))
            alert.window.level = .modalPanel
            guard alert.runModal() == .alertSecondButtonReturn else { return }
            _ = store.useEmergencyPass()
        }
    }
}
