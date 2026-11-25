import Foundation

/// Firm mode's helper: what it reads, and the one question it answers —
/// should the app be opened again right now?
///
/// Compiled into the app (which writes these facts and is tested against the
/// decision) and into `HisnRelaunch` (which reads them). Foundation only, so
/// the helper stays a small executable with nothing to load.
///
/// The helper is a login-session LaunchAgent the person approves once in
/// System Settings › General › Login Items. It needs no administrator: it is
/// registered by the app itself with `SMAppService`. It does not stop anyone
/// from leaving. Turning Firm mode off (outside a lock, after its wait) or
/// logging out both end it; it only undoes a force-quit.
public enum RelaunchFacts {
    /// The app group's defaults domain, as the app and the bridge resolve it.
    /// The app reads `LockStore.appGroup` instead, which tests repoint.
    public static let suiteName = "group.app.hisn"

    /// Whether Firm mode is on. Written only by the app.
    public static let firmOnKey = "firmMode.on"
    /// When a requested turn-off takes effect. Written only by the app.
    public static let firmOffAtKey = "firmMode.offAt"
    /// How the app last ended, when it ended on purpose (`CleanExit`).
    public static let lastExitKey = "relaunch.lastExit"

    /// The agent's plist inside the app: Contents/Library/LaunchAgents/<this>.
    /// `macos/generate_xcodeproj.py` copies it there under the same name.
    public static let plistName = "app.hisn.Hisn.relaunch.plist"
    public static let label = "app.hisn.Hisn.relaunch"
    /// Where the helper sits inside the app, as the plist's `BundleProgram`.
    public static let bundleProgram = "Contents/MacOS/HisnRelaunch"
}

/// An exit the helper must respect: the app said why it was ending just
/// before it ended. A force-quit or a crash leaves no record — that is the
/// difference the helper acts on.
public struct CleanExit: Equatable {
    public enum Reason: String, CaseIterable {
        /// Logout, restart or shutdown.
        case sessionEnd
        /// The language restart, which opens a new copy itself.
        case restart
        /// "Quit and remove", outside a lock with Firm mode off.
        case removal
    }

    public var reason: Reason
    public var at: Date

    public init(reason: Reason, at: Date) {
        self.reason = reason
        self.at = at
    }

    public var dictionary: [String: Any] { ["reason": reason.rawValue, "at": at] }

    public init?(dictionary: [String: Any]?) {
        guard let raw = dictionary?["reason"] as? String, let reason = Reason(rawValue: raw),
              let at = dictionary?["at"] as? Date else { return nil }
        self.init(reason: reason, at: at)
    }
}

/// The login agent `macos/install.sh` installs (an administrator's install).
/// When it covers this account it already restarts the app after a force-quit
/// (KeepAlive), and a guardian daemon restores it if it is booted out — so
/// Firm mode's helper stands back. Two supervisors would fight: the agent's
/// copy would find the helper's copy running, exit unsuccessfully as a managed
/// duplicate, and launchd would retry it every ten seconds for the session.
public enum InstalledAgent {
    public static let path = "/Library/LaunchAgents/app.hisn.agent.plist"

    /// Whether the installed agent's plist starts the app for `user`.
    public static func covers(_ plist: [String: Any]?, user: String) -> Bool {
        guard let plist, (plist["Disabled"] as? Bool) != true,
              let args = plist["ProgramArguments"] as? [String],
              args.contains("--background"),
              let i = args.firstIndex(of: "--for-user"), i + 1 < args.count
        else { return false }
        return args[i + 1] == user
    }

    public static func coversCurrentUser(path: String = path, user: String = NSUserName()) -> Bool {
        covers(NSDictionary(contentsOfFile: path) as? [String: Any], user: user)
    }
}

public enum RelaunchDecision: Equatable {
    case relaunch
    case wait(Hold)

    public enum Hold: Equatable {
        /// Firm mode is off: nothing to keep.
        case firmOff
        /// The app was moved to the Trash or deleted.
        case appRemoved
        /// The installed login agent supervises the app.
        case installedAgent
        /// The app is running.
        case running
        /// It ended on purpose, a moment ago.
        case cleanExit(CleanExit.Reason)
        /// A launch was just asked for; give it time to arrive.
        case launching
    }
}

public enum RelaunchPolicy {
    /// A logout someone cancels leaves the app quit for the rest of the
    /// session; after this long the record no longer holds it back.
    public static let sessionEndGrace: TimeInterval = 120
    /// The language restart opens the new copy itself; this long after, if
    /// none came up, the helper does it.
    public static let restartGrace: TimeInterval = 30
    /// Between launch attempts.
    public static let retryInterval: TimeInterval = 10

    /// - Parameters:
    ///   - helperStarted: When this helper process began. An exit recorded
    ///     before it belongs to an earlier login session (the logout that
    ///     ended it), so at login the app opens again.
    public static func decide(firmOn: Bool, appRemoved: Bool, installedAgentCovers: Bool,
                              appRunning: Bool, lastExit: CleanExit?, helperStarted: Date,
                              lastAttempt: Date?, now: Date) -> RelaunchDecision {
        guard firmOn else { return .wait(.firmOff) }
        guard !appRemoved else { return .wait(.appRemoved) }
        guard !installedAgentCovers else { return .wait(.installedAgent) }
        guard !appRunning else { return .wait(.running) }
        if let exit = lastExit, exit.at >= helperStarted {
            let age = now.timeIntervalSince(exit.at)
            switch exit.reason {
            case .removal:
                return .wait(.cleanExit(.removal))
            case .sessionEnd where age < sessionEndGrace:
                return .wait(.cleanExit(.sessionEnd))
            case .restart where age < restartGrace:
                return .wait(.cleanExit(.restart))
            case .sessionEnd, .restart:
                break
            }
        }
        if let lastAttempt, now.timeIntervalSince(lastAttempt) < retryInterval {
            return .wait(.launching)
        }
        return .relaunch
    }

    /// Whether the app at `path` is gone or in a Trash.
    public static func isRemoved(appPath: String, exists: Bool) -> Bool {
        !exists || appPath.contains("/.Trash/") || appPath.contains("/.Trashes/")
    }
}
