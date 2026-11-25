import AppKit
import os

/// Firm mode's helper: opens the app again after a force-quit or a crash.
///
/// launchd runs this from inside the app (`Contents/MacOS/HisnRelaunch`), as
/// the login agent `Contents/Library/LaunchAgents/app.hisn.Hisn.relaunch.plist`
/// that the app registers with `SMAppService` while Firm mode is on. It never
/// changes a setting and never blocks anything; every decision is
/// `RelaunchPolicy.decide`, which the app's tests cover.
///
/// It watches two ways, because each can miss: the workspace's
/// did-terminate notice (immediate), and a backstop timer (a notice is not
/// delivered for a process that was already gone when this one started).

private let log = Logger(subsystem: RelaunchFacts.label, category: "relaunch")

/// The app this helper lives in: three levels up from
/// Contents/MacOS/HisnRelaunch.
private let appURL: URL = {
    let executable = URL(fileURLWithPath: CommandLine.arguments[0]).resolvingSymlinksInPath()
    return executable.deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
}()

final class Supervisor: NSObject {
    private let bundleID: String
    private let defaults: UserDefaults?
    private let started = Date()
    private var lastAttempt: Date?
    private var timer: Timer?

    init(bundleID: String) {
        self.bundleID = bundleID
        self.defaults = UserDefaults(suiteName: RelaunchFacts.suiteName)
    }

    func start() {
        NSWorkspace.shared.notificationCenter.addObserver(
            self, selector: #selector(appTerminated(_:)),
            name: NSWorkspace.didTerminateApplicationNotification, object: nil)
        // The backstop. Five seconds: a force-quit is answered within that,
        // and an idle check costs a defaults read and a process-list lookup.
        timer = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in
            self?.evaluate()
        }
        // At login the app is not running yet: open it now, not in 5 s.
        evaluate()
    }

    @objc private func appTerminated(_ note: Notification) {
        guard let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication,
              app.bundleIdentifier == bundleID else { return }
        // A moment for the clean-exit record to land and for a language
        // restart's new copy to appear.
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in self?.evaluate() }
    }

    private func evaluate() {
        defaults?.synchronize()
        let running = NSRunningApplication.runningApplications(withBundleIdentifier: bundleID)
            .contains { !$0.isTerminated }
        let decision = RelaunchPolicy.decide(
            firmOn: defaults?.bool(forKey: RelaunchFacts.firmOnKey) ?? false,
            appRemoved: RelaunchPolicy.isRemoved(appPath: appURL.path,
                                                 exists: FileManager.default.fileExists(atPath: appURL.path)),
            installedAgentCovers: InstalledAgent.coversCurrentUser(),
            appRunning: running,
            lastExit: CleanExit(dictionary: defaults?.dictionary(forKey: RelaunchFacts.lastExitKey)),
            helperStarted: started,
            lastAttempt: lastAttempt,
            now: Date())
        guard decision == .relaunch else { return }
        lastAttempt = Date()
        log.notice("Opening the app again: it is not running and did not end on purpose.")
        let configuration = NSWorkspace.OpenConfiguration()
        // In the background, as the login agent starts it: the menu bar item
        // returns, no window is pushed in front of anyone.
        configuration.activates = false
        configuration.arguments = ["--background"]
        configuration.addsToRecentItems = false
        configuration.createsNewApplicationInstance = false
        NSWorkspace.shared.openApplication(at: appURL, configuration: configuration) { _, error in
            if let error { log.error("Could not open the app: \(error.localizedDescription, privacy: .public)") }
        }
    }
}

guard let bundleID = Bundle(url: appURL)?.bundleIdentifier else {
    // Not inside an app bundle. Exiting would only make launchd start this
    // again every ten seconds (KeepAlive); stay, doing nothing.
    log.error("HisnRelaunch is not inside an app bundle; nothing to watch.")
    dispatchMain()
}

let supervisor = Supervisor(bundleID: bundleID)
supervisor.start()
RunLoop.main.run()
