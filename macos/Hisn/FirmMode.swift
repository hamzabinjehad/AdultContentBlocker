import AppKit
import Security
import ServiceManagement

/// Firm mode: the app keeps running.
///
/// With it on, the app menu has no Quit (Close window in its place), a small
/// helper opens the app again after a force-quit, and the Dock icon shows only
/// while the window is open. It follows the lock the way every other weakening
/// change does: it can be turned on at any time, it cannot be turned off
/// during a lock or under device management, and outside one a turn-off waits
/// the same day a weaker daily-lock schedule waits (`ScheduleStore.loosenDelay`).
///
/// What it is not: tamper-proof. An administrator can still remove the app,
/// and the helper is a Login Items entry the person can switch off in System
/// Settings. It turns a moment's force-quit into something that takes a day.
enum FirmModePolicy {
    /// The wait before a requested turn-off takes effect.
    static let offDelay: TimeInterval = ScheduleStore.loosenDelay

    enum Outcome: Equatable {
        case on
        case off
        case waiting(until: Date)
        case refusedLocked
        case refusedManaged
    }

    /// What asking to turn Firm mode off does.
    static func requestOff(isOn: Bool, pendingAt: Date?, locked: Bool, managed: Bool, now: Date) -> Outcome {
        guard isOn else { return .off }
        if managed { return .refusedManaged }
        if locked { return .refusedLocked }
        // Asking again does not restart the wait, and cannot shorten it.
        if let pendingAt { return .waiting(until: pendingAt) }
        return .waiting(until: now.addingTimeInterval(offDelay))
    }

    /// Whether a waiting turn-off applies now. A lock or device management
    /// that began during the wait holds it until they end.
    static func offIsDue(pendingAt: Date?, locked: Bool, managed: Bool, now: Date) -> Bool {
        guard let pendingAt, !locked, !managed else { return false }
        return now >= pendingAt
    }
}

/// Quit, as the app's lifecycle and menus see it.
enum AppMenuPolicy {
    /// The title of the ⌘Q command. It never quits: ordinary Quit has always
    /// hidden the window (`AppLifecyclePolicy`). With Firm mode on it says so.
    static func terminationTitle(firm: Bool) -> String {
        firm ? String(localized: "Close window") : String(localized: "Hide Hisn")
    }

    /// The Dock icon: shown while the window is open, and always outside Firm
    /// mode. A menu bar item stays either way, and it is how the window opens.
    static func activationPolicy(firm: Bool, windowVisible: Bool) -> NSApplication.ActivationPolicy {
        firm && !windowVisible ? .accessory : .regular
    }
}

/// The helper's registration, in the words the Settings page uses.
enum RelaunchHelperState: Equatable {
    /// Registered and allowed: a force-quit is undone.
    case on
    /// Registered, waiting for the person in System Settings › Login Items.
    case needsApproval
    /// Not registered.
    case off
    /// macOS cannot find the helper in this copy of the app.
    case notFound
    /// Not signed with a developer certificate: macOS will not run it.
    case unsigned
    /// `SMAppService` arrived in macOS 13.
    case unsupported
    /// macOS refused, for the reason given.
    case failed(String)

    @available(macOS 13.0, *)
    static func from(_ status: SMAppService.Status) -> RelaunchHelperState {
        switch status {
        case .enabled: return .on
        case .requiresApproval: return .needsApproval
        case .notRegistered: return .off
        case .notFound: return .notFound
        @unknown default: return .failed(String(localized: "Unknown helper status"))
        }
    }

    /// What the person is told. Nil when there is nothing to say.
    var explanation: String? {
        switch self {
        case .on:
            return String(localized: "If the app is force-quit, it opens again within seconds.")
        case .needsApproval:
            return String(localized: "macOS needs your OK once: in System Settings, General, Login Items, turn on this app under Allow in the Background.")
        case .off:
            return nil
        case .notFound:
            return String(localized: "The helper that reopens the app is missing from this copy. Install the app again.")
        case .unsigned:
            return String(localized: "This copy is not signed with a developer certificate, so macOS will not run the helper that reopens it after a force-quit. Quit is still removed.")
        case .unsupported:
            return String(localized: "Reopening after a force-quit needs macOS 13 or later. Quit is still removed.")
        case let .failed(reason):
            return String(localized: "macOS did not start the helper that reopens the app: \(reason)")
        }
    }
}

/// The `SMAppService` calls, kept to one place.
enum RelaunchHelper {
    /// The app's signing team, or nil for an unsigned or ad-hoc build.
    static func signingTeam(of url: URL = Bundle.main.bundleURL) -> String? {
        var code: SecStaticCode?
        guard SecStaticCodeCreateWithPath(url as CFURL, [], &code) == errSecSuccess, let code else { return nil }
        var info: CFDictionary?
        guard SecCodeCopySigningInformation(code, SecCSFlags(rawValue: kSecCSSigningInformation), &info) == errSecSuccess,
              let values = info as? [String: Any] else { return nil }
        return values[kSecCodeInfoTeamIdentifier as String] as? String
    }

    static func status() -> RelaunchHelperState {
        guard #available(macOS 13.0, *) else { return .unsupported }
        return .from(SMAppService.agent(plistName: RelaunchFacts.plistName).status)
    }

    /// Register (on) or unregister (off), and say where that left things.
    static func set(_ on: Bool) -> RelaunchHelperState {
        guard #available(macOS 13.0, *) else { return .unsupported }
        let service = SMAppService.agent(plistName: RelaunchFacts.plistName)
        if !on {
            if service.status != .notRegistered && service.status != .notFound {
                try? service.unregister()
            }
            return .from(service.status)
        }
        // An unsigned or ad-hoc copy: registering would leave a Login Items
        // entry launchd refuses to run. Say so instead of trying.
        guard signingTeam() != nil else { return .unsigned }
        if service.status == .enabled { return .on }
        do {
            try service.register()
        } catch {
            // Waiting for approval is reported as an error by some macOS
            // versions; the status is the truth.
            let state = RelaunchHelperState.from(service.status)
            return state == .needsApproval ? state : .failed(error.localizedDescription)
        }
        return .from(service.status)
    }

    static func openLoginItems() {
        if #available(macOS 13.0, *) { SMAppService.openSystemSettingsLoginItems() }
    }
}

/// Firm mode's switch, its wait, the helper and the Dock icon, for the views.
@MainActor
final class FirmModeController: ObservableObject {
    static let shared = FirmModeController()

    @Published private(set) var isOn: Bool
    @Published private(set) var offAt: Date?
    @Published private(set) var helper: RelaunchHelperState = .off

    private var timer: Timer?

    private var defaults: UserDefaults? { UserDefaults(suiteName: LockStore.appGroup) }

    init() {
        let defaults = UserDefaults(suiteName: LockStore.appGroup)
        isOn = defaults?.bool(forKey: RelaunchFacts.firmOnKey) ?? false
        offAt = defaults?.object(forKey: RelaunchFacts.firmOffAtKey) as? Date
    }

    /// Whether the installed login agent (`macos/install.sh`) already
    /// reopens the app for this account.
    var installedAgentCovers: Bool { InstalledAgent.coversCurrentUser() }

    /// Launch: forget the last clean exit (this copy is running now), apply
    /// a turn-off that came due while the app was closed, and bring the
    /// helper in line with the switch.
    func start() {
        defaults?.removeObject(forKey: RelaunchFacts.lastExitKey)
        reload()
        applyDue()
        syncHelper()
        updateDock()
        timer = Timer.scheduledTimer(withTimeInterval: 60, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.applyDue() }
        }
    }

    func reload() {
        isOn = defaults?.bool(forKey: RelaunchFacts.firmOnKey) ?? false
        offAt = defaults?.object(forKey: RelaunchFacts.firmOffAtKey) as? Date
        helper = RelaunchHelper.status()
        if isOn, helper == .off || helper == .notFound, RelaunchHelper.signingTeam() == nil { helper = .unsigned }
    }

    /// Turning on is always allowed, and withdraws a waiting turn-off.
    func turnOn() {
        defaults?.set(true, forKey: RelaunchFacts.firmOnKey)
        defaults?.removeObject(forKey: RelaunchFacts.firmOffAtKey)
        isOn = true
        offAt = nil
        syncHelper()
        updateDock()
    }

    @discardableResult
    func requestOff(locked: Bool? = nil, managed: Bool? = nil, now: Date? = nil) -> FirmModePolicy.Outcome {
        let outcome = FirmModePolicy.requestOff(isOn: isOn, pendingAt: offAt,
                                                locked: locked ?? EffectiveLock.isLocked,
                                                managed: managed ?? ManagedMode.current().isManaged,
                                                now: now ?? LockStore.trustedNow())
        if case let .waiting(until) = outcome {
            defaults?.set(until, forKey: RelaunchFacts.firmOffAtKey)
            offAt = until
        }
        return outcome
    }

    /// Withdrawing a waiting turn-off is always allowed.
    func keepOn() {
        defaults?.removeObject(forKey: RelaunchFacts.firmOffAtKey)
        offAt = nil
    }

    func applyDue(locked: Bool? = nil, managed: Bool? = nil, now: Date? = nil) {
        guard offAt != nil else { return }
        guard FirmModePolicy.offIsDue(pendingAt: offAt, locked: locked ?? EffectiveLock.isLocked,
                                      managed: managed ?? ManagedMode.current().isManaged,
                                      now: now ?? LockStore.trustedNow()) else { return }
        defaults?.set(false, forKey: RelaunchFacts.firmOnKey)
        defaults?.removeObject(forKey: RelaunchFacts.firmOffAtKey)
        isOn = false
        offAt = nil
        syncHelper()
        updateDock()
    }

    /// Register the helper while on, unregister it while off. Never in the
    /// test host: tests must not add a Login Items entry to the Mac running them.
    func syncHelper() {
        guard !AppDelegate.isHostingTests else { return }
        helper = RelaunchHelper.set(isOn)
    }

    func openLoginItems() {
        RelaunchHelper.openLoginItems()
    }

    /// The Dock icon for the window's current visibility.
    func updateDock(windowVisible: Bool? = nil) {
        guard !AppDelegate.isHostingTests else { return }
        let visible = windowVisible ?? MainWindow.all.contains { $0.isVisible }
        let policy = AppMenuPolicy.activationPolicy(firm: isOn, windowVisible: visible)
        if NSApp.activationPolicy() != policy { NSApp.setActivationPolicy(policy) }
    }
}
