import AppKit
import SwiftUI
import UserNotifications

/// While Hisn runs, watch non-exempt browsers and close one that is not
/// carrying a verified Hisn extension connection.
///
/// THE HOLE THIS CLOSES
/// --------------------
/// Without the paid Apple entitlements there is no socket filter, and the
/// browser extension is the layer that reads page text and carries the domain
/// rules inside the browser. It can be switched off with one click on the
/// extensions page — the development Mac was found with it switched off — and
/// until it is force-installed from a store, nothing stops that click. A lock
/// that one click undoes is not a lock.
///
/// A browser without the extension is not left running on an assumption that
/// the next alarm may arrive. A linked Chromium browser that stops checking in
/// gets the same visible one-minute recovery countdown as an unsupported
/// browser; restoring the extension before it expires cancels the close. Only
/// when two separated profile readings positively confirm that the extension
/// was removed or disabled does the countdown extend to five minutes, because
/// Chrome may disable an extension after an update through no action of the
/// person. Silence that can be judged is a countdown, not an open-ended wait.
///
/// THE TRADE-OFF
/// -------------
/// A delayed Chrome service-worker alarm can cost the person their open tabs.
/// The one-minute warning is the recovery allowance; a heartbeat that arrives
/// inside it cancels the closure. The one case that is not judged is a
/// remembered locked-authority IPC outage: the guard cannot tell whether the
/// extension is alive, so it shows the browser as waiting and does not close
/// it. An outage is not evidence about the browser's extension.
///
/// While guarding is active, apps identified as browsers are judged:
///
///  * **Safari and other unsupported known browsers** have no connected Hisn
///    extension, so receive the same first one-minute warning and close.
///    Screen Time or DNS alone is not proof that page scanning is present.
///  * **A Chromium browser Hisn links** (`NativeMessagingInstaller.browsers`)
///    stays open for as long as its extension keeps checking in through the
///    bridge. When it stops, the person gets a one-minute countdown; a profile
///    that confirms removal or disablement gets five minutes instead. Both
///    close the browser if it is not restored.
///  * **Any other browser** — Firefox, Tor Browser, a Chromium fork downloaded
///    tonight — has nothing of Hisn inside it, so it is closed after a visible
///    one-minute warning. "Browser" is decided from the app's own Info.plist (it declares
///    the `http`/`https` URL schemes, which every browser does so it can be the
///    default), not from a list of names that tomorrow's fork is missing from.
///  * **Unknown apps explicitly allowed** before the lock are left alone to
///    accommodate non-browser apps that register for web links. Known browsers
///    cannot use this exception to bypass their required extension. A custom
///    browser explicitly trusted as an unknown app remains a possible bypass.
///
/// This is not tamper-proof — the process can be quit, and an administrator
/// can do anything. It turns "switch the extension off" from a one-click
/// escape into one that closes the browser, and the installer's LaunchAgent
/// can bring the app back if it is quit when separately installed. A heartbeat
/// identifies the native host's browser process, not every profile or private
/// window in it. Actual browser parent attribution needs deployment verification.
///
/// PRIVATE WINDOWS
/// ---------------
/// A Chromium browser keeps an extension out of Incognito windows until the
/// person turns on "Allow in Incognito", and a checking-in extension says
/// nothing about those windows. Each heartbeat carries the extension's own
/// answer, recorded per process with its time. Neither the extension (it is
/// not inside the window) nor the app can see whether a private window is
/// open, so the rule judges the open door, not a window:
///
///  * allowed in Incognito, or private windows turned off by a managed
///    policy — nothing to do;
///  * explicitly not allowed — a visible countdown, then the browser closes:
///    two minutes during a lock, five outside one;
///  * no answer from this process (an older extension, a pre-stamp bridge,
///    a restart that has not reported yet) — never read as allowed. Shown as
///    a gap outside a lock; during a lock it gets the five-minute countdown.
///
/// See docs/MACOS_BROWSER_GUARD_2026-11-12.md for why these timings.
public enum BrowserGuardPolicy {
    /// Browser protection is continuous while Hisn runs. A lock no longer
    /// changes whether the guard is active, and there is no opt-out: the
    /// former "require outside a lock" setting is gone, so a browser that
    /// loses the extension is warned and then closed at any time of day.
    public static func isActive() -> Bool { true }

    /// An empty authoritative record is not permission to trust an editable
    /// local heartbeat. Local fallback is only for an unavailable authority.
    public static func checkIn(browser: String, authority: [String: Date]?, local: Date?) -> Date? {
        if let authority { return authority[browser] }
        return local
    }

    /// Never borrow a bundle-level or another process's healthy check-in.
    /// Older bridges need updating together with the app before guarding.
    public static func checkIn(browser: String, processID: Int32,
                                authority: [String: Date]?, local: Date?) -> Date? {
        guard let key = BrowserCheckInIdentity.key(browser: browser, processID: processID) else { return nil }
        if let authority { return authority[key] }
        return local
    }

    /// Session-local warning bookkeeping by browser, not process. An
    /// unverified restart cannot buy a new confirmed-loss countdown.
    public struct Session {
        private var starts: [String: Date] = [:]
        private var violations: [String: Date] = [:]
        private var instances: [String: String] = [:]
        private var healthyRestart: Set<String> = []
        private var closedBrowsers: Set<String> = []
        private var activeInstances: [String: Set<String>] = [:]
        private var instanceViolations: [String: [String: Date]] = [:]
        private var verifiedInstances: [String: Set<String>] = [:]
        private var closedInstances: [String: Set<String>] = [:]
        /// The deadline last shown for a browser's current violation. Keyed by
        /// the violation's start so a cleared or restarted violation cannot
        /// inherit an old deadline.
        private var shown: [String: (since: Date, closeAt: Date)] = [:]
        public init() {}
        /// The countdown the person is currently looking at, if it belongs to
        /// the browser's present violation.
        public func shownDeadline(browser: String) -> Date? {
            guard let entry = shown[browser], let since = violations[browser],
                  entry.since == since else { return nil }
            return entry.closeAt
        }
        /// Snapshot the complete pass before observing any process. A healthy
        /// sibling must not erase another running process's recovery deadline.
        public mutating func setRunningInstances(_ instances: [String: Set<String>]) {
            activeInstances = instances
        }
        public func hasUnresolvedWarning(browser: String) -> Bool { violations[browser] != nil }
        /// Record this process's identity transition for the session ledger.
        /// The returned first-observation time is the floor for a missing-
        /// heartbeat countdown: a browser that has only just launched or woken
        /// keeps its full warning even when the violation predates the wake.
        public mutating func graceStart(browser: String, now: Date, notBefore floor: Date,
                                        instance: String? = nil) -> Date {
            if (activeInstances[browser]?.count ?? 0) > 1 {
                if let instance, instanceViolations[browser]?[instance] == nil,
                   !(verifiedInstances[browser]?.contains(instance) ?? false) {
                    // A new offender after a completed closure gets the short
                    // repeat warning. A still-running refusing process does not.
                    let retired = (closedInstances[browser] ?? [])
                        .subtracting(activeInstances[browser] ?? [])
                    for old in retired { instanceViolations[browser]?[old] = nil }
                    closedInstances[browser]?.subtract(retired)
                    if !retired.isEmpty {
                        violations[browser] = instanceViolations[browser]?.values.min()
                    }
                }
                if starts[browser] == nil { starts[browser] = now }
                healthyRestart.remove(browser)
                return max(starts[browser]!, floor)
            }
            if let instance, instances[browser] != instance {
                // A genuinely new process after closure gets its repeat warning.
                // The still-running process refusing quit keeps its old deadline.
                if closedBrowsers.remove(browser) != nil { violations[browser] = nil }
                // One new grace after verified connectivity, not after merely
                // passing through the unverified startup grace again.
                if instances[browser] != nil, healthyRestart.remove(browser) != nil {
                    starts[browser] = now
                }
                instances[browser] = instance
            }
            if starts[browser] == nil { starts[browser] = now }
            return max(starts[browser]!, floor)
        }
        public func firstViolation(browser: String) -> Date? { violations[browser] }
        public mutating func observe(_ verdict: Verdict, browser: String, at now: Date,
                                      verifiedConnection: Bool = false, instance: String? = nil) {
            if let instance {
                switch verdict {
                case .warn:
                    // A new warning supersedes this instance's older closure.
                    // Its next restart must preserve the current deadline.
                    closedInstances[browser]?.remove(instance)
                    verifiedInstances[browser]?.remove(instance)
                    if instanceViolations[browser]?[instance] == nil {
                        // This process already inherited the browser's visible
                        // deadline. Repairing a sibling must not extend it.
                        instanceViolations[browser, default: [:]][instance] = violations[browser] ?? now
                    }
                case .ok:
                    if verifiedConnection { closedInstances[browser]?.remove(instance) }
                    // An already-healthy sibling cannot clear a stopped
                    // offender's deadline and grant its relaunch another minute.
                    let newlyVerified = verifiedConnection &&
                        !(verifiedInstances[browser]?.contains(instance) ?? false)
                    if newlyVerified && (activeInstances[browser]?.count ?? 0) <= 1 {
                        instanceViolations[browser] = nil
                    } else {
                        instanceViolations[browser]?[instance] = nil
                    }
                    if verifiedConnection { verifiedInstances[browser, default: []].insert(instance) }
                case .close:
                    closedInstances[browser, default: []].insert(instance)
                case .attention:
                    // Check-ins cannot be judged (authority outage), so an
                    // absent heartbeat is unknown. Drop this instance's
                    // pending deadline rather than manufacturing a closure.
                    closedInstances[browser]?.remove(instance)
                    verifiedInstances[browser]?.remove(instance)
                    instanceViolations[browser]?[instance] = nil
                }
                if case .ok = verdict, let unresolved = instanceViolations[browser]?.values.min() {
                    violations[browser] = unresolved
                    healthyRestart.remove(browser)
                    return
                }
                if case .attention = verdict,
                   let unresolved = instanceViolations[browser]?.values.min() {
                    // A sibling still has confirmed profile loss; keep that
                    // browser-level deadline instead of clearing it here.
                    violations[browser] = unresolved
                    healthyRestart.remove(browser)
                    return
                }
            }
            switch verdict {
            case .ok:
                violations[browser] = nil
                closedBrowsers.remove(browser)
                if verifiedConnection { healthyRestart.insert(browser) }
            case .close:
                // Keep the unresolved deadline while this same instance resists
                // termination; manufactured repeat warnings can starve force-close.
                closedBrowsers.insert(browser)
                healthyRestart.remove(browser)
            case let .warn(_, closeAt):
                // A wake recovery warning supersedes a pending close decision.
                // Its unverified restarts must retain this same warning deadline.
                closedBrowsers.remove(browser)
                healthyRestart.remove(browser)
                if violations[browser] == nil { violations[browser] = now }
                if let since = violations[browser] { shown[browser] = (since, closeAt) }
            case .attention:
                // Degraded, not closing: the authority outage makes every
                // check-in unknown. Clear a browser-level deadline only when
                // no running process still carries confirmed loss.
                if instanceViolations[browser]?.values.min() == nil {
                    violations[browser] = nil
                }
                closedBrowsers.remove(browser)
                healthyRestart.remove(browser)
            }
        }
        public mutating func reset() {
            starts.removeAll(); violations.removeAll()
            instances.removeAll(); healthyRestart.removeAll(); closedBrowsers.removeAll()
            activeInstances.removeAll(); instanceViolations.removeAll(); verifiedInstances.removeAll()
            closedInstances.removeAll(); shown.removeAll()
        }
    }

    public enum Coverage: Equatable {
        /// Non-rendering link router, not a protected web browser.
        case exempt
        /// A browser Hisn's extension runs in — fine while it checks in.
        case needsExtension
        /// Opens web pages with nothing of Hisn inside.
        case uncovered
        /// The person allowed it before the lock.
        case allowedByUser
    }

    public enum Reason: Equatable {
        case extensionSilent
        case uncovered
        case profileUnprotected
        /// The extension checks in but reports it is not allowed in private
        /// (Incognito) windows, and no policy turns those windows off.
        case privateWindowsNotAllowed
        /// The extension checks in but this process never said whether it may
        /// run in private windows — enforced during a lock only.
        case privateWindowsUnconfirmed

        public var isPrivateWindows: Bool {
            self == .privateWindowsNotAllowed || self == .privateWindowsUnconfirmed
        }
    }

    /// Whether a linked browser's private windows carry the extension, from
    /// this browser process's own evidence.
    public enum PrivateWindows: Equatable {
        /// The extension reported, from this process and recently, that it is
        /// allowed in private windows.
        case allowed
        /// A managed policy turns private windows off: nothing to protect.
        case disabledByPolicy
        /// The extension reported that it is NOT allowed in private windows.
        case notAllowed
        /// No usable answer: an older extension, a stale answer, or one from
        /// before this process launched. Never treated as allowed.
        case unknown

        public var isGap: Bool { self == .notAllowed || self == .unknown }
    }

    /// Judge private-window coverage from this process's own answer. The
    /// answer must be at least as fresh as a live heartbeat and given after
    /// the process launched; a PID reused by a restarted browser cannot lend
    /// the previous process's "allowed".
    public static func privateWindows(answer: Bool?, answeredAt: Date?, launchedAt: Date?,
                                      now: Date, policyDisables: Bool) -> PrivateWindows {
        if policyDisables { return .disabledByPolicy }
        guard let answer, let answeredAt, extensionAlive(lastSeen: answeredAt, now: now) else {
            return .unknown
        }
        if let launchedAt, answeredAt < launchedAt { return .unknown }
        return answer ? .allowed : .notAllowed
    }

    /// The private-window reason that is enforced (countdown, then close),
    /// or nil when the gap is only shown. An explicit "not allowed" is always
    /// enforced: the fix is one switch in the browser. A missing answer is
    /// enforced during a lock only, because outside one the fix may be an
    /// extension update the person cannot make on the spot.
    public static func privateWindowsReason(_ privateWindows: PrivateWindows, locked: Bool) -> Reason? {
        switch privateWindows {
        case .allowed, .disabledByPolicy: return nil
        case .notAllowed: return .privateWindowsNotAllowed
        case .unknown: return locked ? .privateWindowsUnconfirmed : nil
        }
    }

    public enum Verdict: Equatable {
        case ok
        /// Degraded but not closing: the guard cannot judge the connection
        /// because a remembered locked authority is unreachable, so an absent
        /// check-in is unknown rather than evidence that the extension is gone.
        /// A heartbeat we can read and find stale is a warning instead.
        case attention(Reason)
        case warn(Reason, closeAt: Date)
        case close(Reason)

        public var isAttention: Bool {
            if case .attention = self { return true }
            return false
        }
    }

    /// Diagnostics use exactly the enforcement evidence, never a sibling's
    /// bundle-level heartbeat. Connected does not certify every private tab.
    public enum ConnectionState: Equatable {
        case connected, awaitingExtension, profileUnprotected, unsupported, exempt
    }

    public static func connectionState(coverage: Coverage, lastSeen: Date?,
                                       now: Date, profileLoss: Bool) -> ConnectionState {
        switch coverage {
        case .exempt, .allowedByUser: return .exempt
        case .uncovered: return .unsupported
        case .needsExtension:
            if profileLoss { return .profileUnprotected }
            return extensionAlive(lastSeen: lastSeen, now: now) ? .connected : .awaitingExtension
        }
    }

    /// Link routers register for web links only to hand them to a real
    /// browser; they render nothing themselves.
    public static let linkRouters: Set<String> = [
        "com.sindresorhus.Velja", "net.kassett.finicky", "com.choosyosx.Choosy",
    ]

    /// Browsers named outright, in case one does not declare the URL schemes.
    /// Not the primary test — see the type comment — only a backstop.
    public static let knownBrowsers: Set<String> = [
        "com.apple.Safari", "com.apple.SafariTechnologyPreview",
        "org.mozilla.firefox", "org.mozilla.firefoxdeveloperedition",
        "org.mozilla.nightly", "org.torproject.torbrowser",
        "net.mullvad.mullvadbrowser", "com.kagi.kagimacOS",
        "com.duckduckgo.macos.browser", "io.gitlab.librewolf-community",
        "net.waterfox.waterfox", "app.zen-browser.zen", "one.ablaze.floorp",
        "com.operasoftware.OperaGX", "ru.yandex.desktop.yandex-browser",
        "org.chromium.Thorium", "ai.perplexity.comet", "company.thebrowser.dia",
        "com.openai.atlas", "org.ladybird.Ladybird",
        "com.google.Chrome.beta", "com.google.Chrome.dev", "com.google.Chrome.canary",
        "com.microsoft.edgemac.Beta", "com.microsoft.edgemac.Dev", "com.microsoft.edgemac.Canary",
    ]

    /// A pending force-close waits this long after a wake before it may act,
    /// so a decision made before sleep does not terminate the browser the
    /// moment the lid opens. It is a recovery floor, not presumed protection.
    public static let launchGrace: TimeInterval = 60
    /// Three nominal thirty-second check-ins. Leaves room for the ten-second
    /// native timeout and authority refresh; Chrome may still delay alarms.
    /// This is the age at which the app stops calling the connection live.
    public static let staleAfter: TimeInterval = 90
    /// A heartbeat stamped this far in the FUTURE is not evidence of anything:
    /// winding the clock back would otherwise make the last check-in look
    /// fresh for as long as the clock stays wound back.
    public static let clockSkewTolerance: TimeInterval = 60
    /// Visible recovery countdown for a linked browser that stops checking in
    /// and has no standard-profile evidence of removal. One minute, like an
    /// unsupported browser; restoring the extension before it expires cancels
    /// the close. A wake or restart floors the deadline at `launchGrace`.
    public static let warnSilent: TimeInterval = 60
    /// The visible countdown before a browser whose standard profile confirms
    /// the extension is disabled or removed is closed. Five minutes, because
    /// a false closure costs the person their open work and because Chrome
    /// may disable an extension after an update through no action of theirs.
    public static let warnProfileLoss: TimeInterval = 300
    public static let warnUncovered: TimeInterval = 60
    /// The countdown for a linked browser whose extension runs but is kept
    /// out of private windows, outside a lock. As long as confirmed profile
    /// loss: the browser is working for normal windows and closing it costs
    /// the person their tabs, so they get time to flip one switch.
    public static let warnPrivateWindows: TimeInterval = 300
    /// The same gap during a lock. Shorter, but not one minute: turning on
    /// "Allow in Incognito" reloads the extension, and the next heartbeat that
    /// proves the fix can take up to thirty seconds to arrive.
    public static let warnPrivateWindowsLocked: TimeInterval = 120

    public static func privateWindowsWarning(locked: Bool) -> TimeInterval {
        locked ? warnPrivateWindowsLocked : warnPrivateWindows
    }

    /// Only unknown detected apps may be trusted as false positives.
    /// Stored exceptions cannot exempt a known browser, including Safari.
    public static func canAllowException(bundleID: String, linked: Set<String>) -> Bool {
        !bundleID.isEmpty && !linked.contains(bundleID) &&
            !knownBrowsers.contains(bundleID) && !linkRouters.contains(bundleID)
    }

    public static func coverage(bundleID: String, linked: Set<String>,
                                userAllowed: Set<String>) -> Coverage {
        if linkRouters.contains(bundleID) { return .exempt }
        if linked.contains(bundleID) { return .needsExtension }
        if canAllowException(bundleID: bundleID, linked: linked),
           userAllowed.contains(bundleID) { return .allowedByUser }
        return .uncovered
    }

    /// A previous process's heartbeat cannot verify a newly launched instance.
    public static func instanceCheckIn(lastSeen: Date?, launchedAt: Date?) -> Date? {
        guard let lastSeen else { return nil }
        if let launchedAt, lastSeen < launchedAt { return nil }
        return lastSeen
    }

    /// Pending termination must not override a visible countdown or the
    /// recovery window following a wake that happened after it was requested.
    public static func forceRecoveryDeadline(requestedAt: Date, awakeSince: Date,
                                              warningDeadline: Date?) -> Date? {
        let wakeDeadline = awakeSince > requestedAt ? awakeSince.addingTimeInterval(launchGrace) : nil
        if let wakeDeadline, let warningDeadline { return max(wakeDeadline, warningDeadline) }
        return wakeDeadline ?? warningDeadline
    }

    /// Whether this browser's extension is alive, judged at `now`.
    public static func extensionAlive(lastSeen: Date?, now: Date) -> Bool {
        guard let lastSeen else { return false }
        let age = now.timeIntervalSince(lastSeen)
        return age >= -clockSkewTolerance && age < staleAfter
    }

    /// Recheck delayed force-termination against current consent and recovery,
    /// rather than blindly applying a decision made ten seconds ago. A linked
    /// browser is force-closable only while its profile still confirms the
    /// extension is disabled or removed, or while its heartbeat is still
    /// absent. A heartbeat that has returned means the browser recovered.
    /// Check-ins that cannot be read during an authority outage are not
    /// evidence of absence, so they never reach termination.
    public static func shouldForceClose(active: Bool, coverage: Coverage,
                                         lastSeen: Date?, now: Date, profileLoss: Bool = false,
                                         notBefore: Date? = nil,
                                         checkInsTrustworthy: Bool = true,
                                         privateWindowsEnforced: Bool = false) -> Bool {
        guard active, notBefore.map({ now >= $0 }) ?? true else { return false }
        switch coverage {
        case .exempt, .allowedByUser: return false
        case .needsExtension:
            if profileLoss { return true }
            guard checkInsTrustworthy else { return false }
            // A live extension still kept out of private windows (re-read at
            // force time) is the same open door the countdown warned about.
            return !extensionAlive(lastSeen: lastSeen, now: now) || privateWindowsEnforced
        case .uncovered: return true
        }
    }

    /// Cached loss must not close a browser before a read at its original
    /// warning deadline. Repairing a running profile deserves the same fresh
    /// evidence check as repairing one while its browser was stopped.
    public static func profileRefreshRequired(profileLoss: Bool, checkedAt: Date?, now: Date,
                                               firstViolation: Date?) -> Bool {
        guard profileLoss, let firstViolation else { return false }
        let deadline = firstViolation.addingTimeInterval(warnProfileLoss)
        guard now >= deadline else { return false }
        guard let checkedAt, checkedAt >= deadline, checkedAt <= now else { return true }
        return false
    }

    /// The verdict for one running browser.
    ///
    /// - Parameters:
    ///   - graceStart: the later of the browser's first observation in this
    ///     enforcement session, the Mac's last wake and the guard's own start.
    ///     A missing-heartbeat countdown is floored at this time plus
    ///     `launchGrace`; only a restart following verified connectivity can
    ///     renew it.
    ///   - firstViolation: when the guard first found it in breach, if it has.
    ///     The caller records it the first time this returns `.warn`.
    ///   - checkInsTrustworthy: false while a remembered locked authority is
    ///     unreachable. An absent check-in is then unknown, not a closure
    ///     signal; confirmed profile loss still counts.
    ///   - privateWindows: this process's private-window evidence. Judged
    ///     only while the extension is otherwise healthy; a silent or removed
    ///     extension is already the stronger case.
    ///   - locked: whether a lock is running. Private-window gaps get the
    ///     shorter countdown, and a missing answer is enforced, only then.
    ///   - shownDeadline: the countdown already on screen for this violation.
    ///     When a change (a lock starting, the extension going silent after a
    ///     private-window warning) would bring the close forward, the person
    ///     still gets `launchGrace` from that moment — never past the deadline
    ///     they were already shown, so alternating reasons buys no time.
    public static func verdict(coverage: Coverage, lastSeen: Date?, now: Date,
                               graceStart: Date? = nil,
                               firstViolation: Date?,
                               profileLoss: Bool = false,
                               profileRefreshPending: Bool = false,
                               checkInsTrustworthy: Bool = true,
                               privateWindows: PrivateWindows = .allowed,
                               locked: Bool = false,
                               shownDeadline: Date? = nil) -> Verdict {
        let reason: Reason
        let warning: TimeInterval
        switch coverage {
        case .exempt, .allowedByUser:
            return .ok
        case .needsExtension:
            if !profileLoss && extensionAlive(lastSeen: lastSeen, now: now) {
                guard let gap = privateWindowsReason(privateWindows, locked: locked) else { return .ok }
                reason = gap
                warning = gap == .privateWindowsUnconfirmed
                    ? warnPrivateWindows : privateWindowsWarning(locked: locked)
                break
            }
            if !profileLoss && !checkInsTrustworthy {
                // The authority cannot be reached, so an absent stamp says
                // nothing about the extension. Do not manufacture a closure
                // from an outage.
                return .attention(.extensionSilent)
            }
            reason = profileLoss ? .profileUnprotected : .extensionSilent
            warning = profileLoss ? warnProfileLoss : warnSilent
        case .uncovered:
            reason = .uncovered
            warning = warnUncovered
        }
        let since = firstViolation ?? now
        var closeAt = since.addingTimeInterval(warning)
        // A browser only just launched or woken keeps the full recovery
        // warning even when the violation was first seen before the wake,
        // including a relaunch after an earlier closure.
        // Private-window gaps share the floor: the fix is a switch inside the
        // browser, so a relaunched or woken browser must stay open long
        // enough to reach it.
        if reason == .extensionSilent || reason == .privateWindowsNotAllowed
            || reason == .privateWindowsUnconfirmed, let graceStart {
            closeAt = max(closeAt, graceStart.addingTimeInterval(launchGrace))
        }
        if let shownDeadline, closeAt < shownDeadline {
            closeAt = max(closeAt, min(shownDeadline, now.addingTimeInterval(launchGrace)))
        }
        // A repaired, relaunched browser deserves a new reading before an
        // old cached profile failure can close it again. Keep the original
        // violation timestamp; a genuinely off profile cannot reset its timer.
        if reason == .profileUnprotected && profileRefreshPending && now >= closeAt {
            return .warn(reason, closeAt: now.addingTimeInterval(1))
        }
        return now >= closeAt ? .close(reason) : .warn(reason, closeAt: closeAt)
    }

    /// Whether an app bundle carries a browser engine: Gecko (`XUL`), or a
    /// Chromium framework with renderer helpers that is NOT Electron —
    /// Electron apps (Slack, VS Code, Claude) share the layout and are not
    /// browsers. A renamed Chromium fork with its URL schemes stripped is
    /// still caught here.
    public static func bundlesBrowserEngine(at app: URL) -> Bool {
        let fm = FileManager.default
        if fm.fileExists(atPath: app.appendingPathComponent("Contents/MacOS/XUL").path) {
            return true
        }
        let frameworks = app.appendingPathComponent("Contents/Frameworks")
        guard let names = try? fm.contentsOfDirectory(atPath: frameworks.path) else { return false }
        for name in names where name.hasSuffix(" Framework.framework") && !name.hasPrefix("Electron") {
            let helpers = frameworks.appendingPathComponent(name)
                .appendingPathComponent("Versions/Current/Helpers")
            if let inside = try? fm.contentsOfDirectory(atPath: helpers.path),
               inside.contains(where: { $0.hasSuffix("Helper (Renderer).app") }) {
                return true
            }
        }
        return false
    }

    /// Whether an app declares the web URL schemes — the test for "browser".
    public static func declaresWebSchemes(infoPlist: [String: Any]) -> Bool {
        guard let types = infoPlist["CFBundleURLTypes"] as? [[String: Any]] else { return false }
        return types.contains { type in
            let schemes = (type["CFBundleURLSchemes"] as? [String]) ?? []
            return schemes.contains { ["http", "https"].contains($0.lowercased()) }
        }
    }
}

// MARK: - Runtime

@MainActor
public final class BrowserGuard: ObservableObject {

    public static let shared = BrowserGuard()

    /// Apps the person allowed to stay open during a lock. Add-only while
    /// unlocked; see `setAllowed`.
    public static let allowedKey = "guardAllowedApps"

    /// A browser the guard is about to close, for the warning panel and the
    /// Overview banner.
    public struct Alert: Identifiable, Equatable {
        public let id: pid_t
        public let name: String
        public let reason: BrowserGuardPolicy.Reason
        public let closeAt: Date
        /// The browser's bundle identifier, so a private-window card can open
        /// that browser's own extensions page.
        public var bundleID: String? = nil
    }

    /// An app on this Mac that can open web pages, as the Browsers section
    /// lists it.
    public struct Candidate: Identifiable, Equatable {
        public var id: String { bundleID }
        public let bundleID: String
        public let name: String
        public let coverage: BrowserGuardPolicy.Coverage
    }

    public struct ProfileIssue: Identifiable, Equatable {
        public let id: String
        public let browserName: String
        public let unprotected: [String]
        public let unconfirmed: [String]
        public let enumerationVerified: Bool
    }

    public struct Connection: Identifiable, Equatable {
        public let id: pid_t
        public let bundleID: String
        public let name: String
        public let state: BrowserGuardPolicy.ConnectionState
        public let lastSeen: Date?
        public let checkedAt: Date
        public let verdict: BrowserGuardPolicy.Verdict?
        /// Private-window evidence for a linked browser; nil for any other.
        public var privateWindows: BrowserGuardPolicy.PrivateWindows? = nil
    }

    @Published public private(set) var alerts: [Alert] = []
    @Published public private(set) var profileIssues: [ProfileIssue] = []
    @Published public private(set) var connections: [Connection] = []
    @Published public private(set) var lastChecked: Date?

    private var timer: Timer?
    private var started = Date()
    private var awakeSince = Date()
    private var session = BrowserGuardPolicy.Session()
    private var enforcing = false
    private var enforcementBegan = Date()
    /// Last attempt to rebuild a linked browser's native-messaging route.
    private var linkRepairAt: [String: Date] = [:]
    private var notified: Set<pid_t> = []
    private var privateGapNotified: Set<pid_t> = []
    private var closing: [pid_t: Task<Void, Never>] = [:]
    private var closingIDs: [pid_t: UUID] = [:]
    private var profileChecks: [String: BrowserProfileEvidence.Confirmation] = [:]
    private var profileCheckedAt: [String: Date] = [:]
    private var profileInstances: [String: Set<String>] = [:]
    private var needsFreshProfile: Set<String> = []
    private var profileScan: Task<Void, Never>?
    private var lastProfileScan: Date?
    private var profileEpoch: UInt64 = 0
    private var schemeCache: [String: Bool] = [:]
    private var panel: NSPanel?
    private var panelAlertCount = 0

    private var defaults: UserDefaults? { UserDefaults(suiteName: LockStore.appGroup) }

    private init() {}

    public func start() {
        guard timer == nil else { return }
        started = Date()
        awakeSince = started
        let center = NSWorkspace.shared.notificationCenter
        center.addObserver(forName: NSWorkspace.didWakeNotification, object: nil,
                           queue: .main) { [weak self] _ in
            Task { @MainActor in self?.awakeSince = Date() }
        }
        center.addObserver(forName: NSWorkspace.didLaunchApplicationNotification,
                           object: nil, queue: .main) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
        let monitor = Timer(timeInterval: 5, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
        // Menu tracking and drag interactions must not suspend monitoring.
        // This still is not a real-time guarantee during sleep or OS stalls.
        RunLoop.main.add(monitor, forMode: .common)
        timer = monitor
        // Check-in records of browser processes that have ended: once now,
        // then hourly. They decide nothing, but nothing else removes them.
        ExtensionPresence.pruneEndedProcesses(in: defaults)
        let prune = Timer(timeInterval: 3600, repeats: true) { [weak self] _ in
            Task { @MainActor in ExtensionPresence.pruneEndedProcesses(in: self?.defaults) }
        }
        RunLoop.main.add(prune, forMode: .common)
        tick()
    }

    // MARK: Allowed apps

    public var allowed: Set<String> {
        Set(defaults?.stringArray(forKey: Self.allowedKey) ?? [])
    }

    /// What is actually allowed right now: while the filter's authority holds
    /// a lock, only apps BOTH copies allow. Keep its last confirmed constraint
    /// during IPC outages, rather than trusting newly edited local exceptions.
    var effectiveAllowed: Set<String> {
        FilterSync.shared.effectiveGuardAllowed(local: allowed)
    }

    /// FilterSync's write of the merged list. Not a person's edit, so no lock
    /// check: the merge only ever narrows it while locked.
    func replaceAllowed(_ apps: Set<String>) {
        defaults?.set(apps.sorted(), forKey: Self.allowedKey)
        objectWillChange.send()
    }

    public enum AllowError: LocalizedError {
        case locked
        case storageUnavailable
        case extensionRequired
        public var errorDescription: String? {
            switch self {
            case .locked: return String(localized: "A lock is running. Apps can be allowed again once it ends.")
            case .storageUnavailable: return String(localized: "Browser protection settings could not be saved. Try again.")
            case .extensionRequired: return String(localized: "Known browsers need a connected Hisn extension and cannot be allowed as app exceptions.")
            }
        }
    }

    /// Allowing an app is a loosening, so it waits for the lock to end.
    /// Withdrawing an allowance tightens and is always accepted.
    public func setAllowed(_ bundleID: String, _ allow: Bool) throws {
        var set = allowed
        if allow {
            guard !EffectiveLock.isLocked else { throw AllowError.locked }
            guard BrowserGuardPolicy.canAllowException(bundleID: bundleID,
                linked: Set(NativeMessagingInstaller.browsers.map(\.bundleID))) else {
                throw AllowError.extensionRequired
            }
            set.insert(bundleID)
        } else {
            set.remove(bundleID)
        }
        defaults?.set(set.sorted(), forKey: Self.allowedKey)
        objectWillChange.send()
        FilterSync.soon()
    }

    /// Linked browsers whose connection cannot currently be judged because a
    /// remembered locked authority is unreachable. They are shown as waiting
    /// with no countdown. A browser whose silence can be read is a warning
    /// with a deadline instead.
    public var awaitingExtension: [Connection] {
        connections.filter {
            $0.state == .awaitingExtension && $0.verdict?.isAttention == true
        }
    }

    /// Connected browsers whose private windows are not covered and that are
    /// NOT counting down (an older extension outside a lock). A gap with a
    /// countdown is already an alert; this is the one that would otherwise
    /// only be visible on the Browsers page.
    public var privateWindowGaps: [Connection] {
        connections.filter {
            $0.state == .connected && $0.privateWindows?.isGap == true && $0.verdict == .ok
        }
    }

    /// Every app on this Mac that can open web pages, with how the guard
    /// would treat it — installed ones from Launch Services, plus whatever is
    /// running now.
    public func candidates() -> [Candidate] {
        let linked = Set(NativeMessagingInstaller.browsers.map(\.bundleID))
        let allowed = effectiveAllowed
        var urls = NSWorkspace.shared.urlsForApplications(
            toOpen: URL(string: "https://example.com")!)
        urls += NSWorkspace.shared.runningApplications.compactMap(\.bundleURL)
        var seen = Set<String>()
        var out: [Candidate] = []
        for url in urls {
            guard let bundle = Bundle(url: url), let id = bundle.bundleIdentifier,
                  isBrowser(id: id, bundleURL: url, linked: linked),
                  seen.insert(id).inserted else { continue }
            let name = FileManager.default.displayName(atPath: url.path)
                .replacingOccurrences(of: ".app", with: "")
            out.append(Candidate(bundleID: id, name: name,
                                 coverage: BrowserGuardPolicy.coverage(
                                    bundleID: id, linked: linked, userAllowed: allowed)))
        }
        return out.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    // MARK: Judging

    private func isBrowser(id: String, bundleURL: URL?, linked: Set<String>) -> Bool {
        if linked.contains(id) || BrowserGuardPolicy.knownBrowsers.contains(id)
            || BrowserGuardPolicy.linkRouters.contains(id) { return true }
        guard let bundleURL else { return false }
        // Keyed by path AND modification date: a browser copied over a path
        // already judged "not a browser" must be judged again.
        let mtime = (try? bundleURL.resourceValues(forKeys: [.contentModificationDateKey]))?
            .contentModificationDate?.timeIntervalSince1970 ?? 0
        let key = "\(bundleURL.path)@\(mtime)"
        if let hit = schemeCache[key] { return hit }
        let info = Bundle(url: bundleURL)?.infoDictionary ?? [:]
        // Declaring the web schemes is how a browser asks to be the default;
        // a copy with that stripped out still carries its engine.
        let result = BrowserGuardPolicy.declaresWebSchemes(infoPlist: info)
            || BrowserGuardPolicy.bundlesBrowserEngine(at: bundleURL)
        schemeCache[key] = result
        return result
    }

    private var lastTick = Date()

    /// Observe open browsers even when enforcement is not enabled. This is
    /// read-only: opening the status screen must not grant closure consent.
    private func runningBrowsers(linked: Set<String>) -> [NSRunningApplication] {
        let own = Bundle.main.bundleIdentifier
        return NSWorkspace.shared.runningApplications.filter { app in
            guard app.activationPolicy != .prohibited, !app.isTerminated else { return false }
            let id = app.bundleIdentifier ?? app.bundleURL?.path ?? app.executableURL?.path ?? ""
            return !id.isEmpty && id != own && isBrowser(id: id, bundleURL: app.bundleURL, linked: linked)
        }
    }

    private func connection(for app: NSRunningApplication, linked: Set<String>, now: Date,
                            verdict: BrowserGuardPolicy.Verdict? = nil) -> Connection {
        let id = app.bundleIdentifier ?? app.bundleURL?.path ?? app.executableURL?.path ?? ""
        let lastSeen = BrowserGuardPolicy.instanceCheckIn(lastSeen: BrowserGuardPolicy.checkIn(
            browser: id, processID: app.processIdentifier, authority: FilterSync.shared.guardCheckIns,
            local: ExtensionPresence.lastSeen(browser: id, processID: app.processIdentifier, in: defaults)),
            launchedAt: app.launchDate)
        let state = BrowserGuardPolicy.connectionState(
            coverage: BrowserGuardPolicy.coverage(bundleID: id, linked: linked, userAllowed: effectiveAllowed),
            lastSeen: lastSeen, now: now,
            profileLoss: !(profileChecks[id]?.confirmed(at: now).isEmpty ?? true))
        return Connection(id: app.processIdentifier, bundleID: id, name: app.localizedName ?? id,
                          state: state, lastSeen: lastSeen, checkedAt: now, verdict: verdict)
    }

    func tick() {
        // A long gap between ticks is a sleep the wake notification has not
        // been delivered for yet; renew recovery without hiding its warning.
        let wall = Date()
        if wall.timeIntervalSince(lastTick) > 15 { awakeSince = wall }
        lastTick = wall

        let linked = Set(NativeMessagingInstaller.browsers.map(\.bundleID))
        let applications = runningBrowsers(linked: linked)
        lastChecked = wall

        guard BrowserGuardPolicy.isActive() else {
            session.reset()
            enforcing = false
            linkRepairAt.removeAll()
            notified.removeAll()
            privateGapNotified.removeAll()
            for task in closing.values { task.cancel() }
            closing.removeAll()
            closingIDs.removeAll()
            profileScan?.cancel()
            profileScan = nil
            lastProfileScan = nil
            profileEpoch &+= 1
            profileChecks.removeAll()
            profileCheckedAt.removeAll()
            profileInstances.removeAll()
            needsFreshProfile.removeAll()
            if !profileIssues.isEmpty { profileIssues = [] }
            if !alerts.isEmpty {
                alerts = []
                updatePanel()
            }
            connections = applications.map { connection(for: $0, linked: linked, now: wall) }
            return
        }
        let now = Date()
        if !enforcing { enforcementBegan = now; enforcing = true }
        let allowed = effectiveAllowed
        // Check-ins from the filter when it answers (the bridge reports them
        // over the code-signed channel). A remembered locked authority outage
        // supplies an empty set, not permission to forge local freshness.
        // Local defaults remain the fallback without such a confirmed lock.
        let authorityCheckIns = FilterSync.shared.guardCheckIns
        // An outage is unknown evidence, not proof that every extension
        // vanished. Profile loss is still readable and still counts.
        let checkInsTrustworthy = !FilterSync.shared.guardCheckInsUnavailable
        // Read once per pass: every browser is judged against the same lock.
        let locked = EffectiveLock.isLocked
        var next: [Alert] = []
        var running = Set<pid_t>()
        var runningLinked = Set<String>()
        var instances: [String: Set<String>] = [:]
        var nextConnections: [Connection] = []

        // Regular AND accessory apps: a browser relaunched as an agent
        // (LSUIElement) still shows web pages. An app with no bundle id is
        // judged by its path.
        var allInstances: [String: Set<String>] = [:]
        for app in applications {
            let id = app.bundleIdentifier ?? app.bundleURL?.path ?? app.executableURL?.path ?? ""
            allInstances[id, default: []].insert("\(app.processIdentifier):\(app.launchDate?.timeIntervalSinceReferenceDate ?? 0)")
        }
        session.setRunningInstances(allInstances)
        for app in applications {
            let id = app.bundleIdentifier ?? app.bundleURL?.path ?? app.executableURL?.path ?? ""
            let pid = app.processIdentifier
            running.insert(pid)
            let instance = "\(pid):\(app.launchDate?.timeIntervalSinceReferenceDate ?? 0)"
            if linked.contains(id) {
                runningLinked.insert(id)
                instances[id, default: []].insert(instance)
                if profileInstances[id]?.contains(instance) != true { needsFreshProfile.insert(id) }
            }
            let coverage = BrowserGuardPolicy.coverage(bundleID: id, linked: linked,
                                                       userAllowed: allowed)
            let profileLoss = !(profileChecks[id]?.confirmed(at: now).isEmpty ?? true)
            // A linked browser with no usable native-messaging route can never
            // check in, so closing it cannot fix the silence. Rebuild the
            // user-scope route (never /Library) and give the extension a fresh
            // recovery window instead of looping closed -> reopened -> closed.
            if coverage == .needsExtension && !profileLoss {
                let lastAttempt = linkRepairAt[id]
                if !NativeMessagingInstaller.linkIsUsable(bundleID: id),
                   lastAttempt == nil || now.timeIntervalSince(lastAttempt!) >= 30 {
                    linkRepairAt[id] = now
                    if NativeMessagingInstaller.repairLinkIfNeeded(bundleID: id) {
                        session.observe(.ok, browser: id, at: now)
                        linkRepairAt.removeValue(forKey: id)
                        NSLog("[Hisn] repaired the browser link for %@; waiting for its extension", id)
                    }
                }
            } else {
                linkRepairAt.removeValue(forKey: id)
            }
            let lastSeen = BrowserGuardPolicy.instanceCheckIn(
                lastSeen: BrowserGuardPolicy.checkIn(browser: id, processID: pid, authority: authorityCheckIns,
                    local: ExtensionPresence.lastSeen(browser: id, processID: pid, in: defaults)),
                launchedAt: app.launchDate)
            // The grace floor keeps a just-launched or just-woken browser out
            // of an immediate closure when its old violation predates the wake.
            let graceStart = session.graceStart(browser: id, now: now,
                notBefore: max(awakeSince, max(started, enforcementBegan)),
                instance: instance)
            // This process's own private-window answer. Read only for a linked
            // browser: nothing else carries the extension.
            let privateWindows: BrowserGuardPolicy.PrivateWindows? = coverage == .needsExtension
                ? privateWindowEvidence(browser: id, processID: pid, launchedAt: app.launchDate, now: now)
                : nil
            if coverage == .needsExtension && BrowserGuardPolicy.profileRefreshRequired(
                profileLoss: profileLoss, checkedAt: profileCheckedAt[id], now: now,
                firstViolation: session.firstViolation(browser: id)) {
                needsFreshProfile.insert(id)
            }
            let verdict = BrowserGuardPolicy.verdict(
                coverage: coverage,
                lastSeen: lastSeen,
                now: now, graceStart: graceStart,
                firstViolation: session.firstViolation(browser: id),
                profileLoss: profileLoss, profileRefreshPending: needsFreshProfile.contains(id),
                checkInsTrustworthy: checkInsTrustworthy,
                privateWindows: privateWindows ?? .allowed, locked: locked,
                shownDeadline: session.shownDeadline(browser: id))
            let name = app.localizedName ?? id
            let verifiedConnection = !profileLoss && coverage == .needsExtension &&
                BrowserGuardPolicy.extensionAlive(lastSeen: lastSeen, now: now)
            session.observe(verdict, browser: id, at: now, verifiedConnection: verifiedConnection, instance: instance)
            // Publish the same sampled evidence used for this decision, not a
            // second read that could label a warning as connected.
            nextConnections.append(Connection(id: pid, bundleID: id, name: name,
                state: BrowserGuardPolicy.connectionState(coverage: coverage, lastSeen: lastSeen,
                                                         now: now, profileLoss: profileLoss),
                lastSeen: lastSeen, checkedAt: now, verdict: verdict,
                privateWindows: privateWindows))

            // A gap shown without a countdown still deserves one notification
            // per process; the Overview and Browsers page keep showing it.
            if verdict == .ok, privateWindows?.isGap == true, verifiedConnection {
                if privateGapNotified.insert(pid).inserted { notifyPrivateGap(name: name) }
            } else if privateWindows?.isGap != true {
                privateGapNotified.remove(pid)
            }

            switch verdict {
            case .ok:
                notified.remove(pid)
                closing.removeValue(forKey: pid)?.cancel()
                closingIDs.removeValue(forKey: pid)
            case let .warn(reason, closeAt):
                next.append(Alert(id: pid, name: name, reason: reason, closeAt: closeAt, bundleID: id))
                if notified.insert(pid).inserted {
                    notify(name: name, reason: reason, seconds: closeAt.timeIntervalSince(now))
                }
            case .attention:
                // Check-ins cannot be judged during a remembered locked
                // authority outage. Leave the browser open, show the gap in
                // the connection list, and cancel any pending force-close that
                // would rely on evidence we cannot read.
                notified.remove(pid)
                closing.removeValue(forKey: pid)?.cancel()
                closingIDs.removeValue(forKey: pid)
            case .close:
                NSLog("[Hisn] guard closing browser %@ (%@)", name, id)
                notified.remove(pid)
                close(app)
            }
        }
        // Keep browser-level warning evidence while a process is absent. Clearing
        // it here would make terminate/relaunch loops reset the countdown again.
        notified = notified.filter { running.contains($0) }
        privateGapNotified = privateGapNotified.filter { running.contains($0) }
        profileInstances = instances
        connections = nextConnections
        scanProfiles(for: runningLinked, at: now)
        if next != alerts {
            alerts = next
            updatePanel()
        }
    }

    /// Bounded preference IO is off-main-thread. A cancelled/outdated scan
    /// cannot restore evidence after consent is withdrawn or a lock ends.
    private func scanProfiles(for browserIDs: Set<String>, at now: Date) {
        guard profileScan == nil,
              (!needsFreshProfile.intersection(browserIDs).isEmpty ||
               (lastProfileScan.map({ now.timeIntervalSince($0) >= 15 }) ?? true)),
              let support = FileManager.default.urls(for: .applicationSupportDirectory,
                                                     in: .userDomainMask).first else { return }
        let requests = NativeMessagingInstaller.browsers.filter { browserIDs.contains($0.bundleID) }
            .map { (id: $0.bundleID, name: $0.name, root: support.appendingPathComponent($0.userSupportDir)) }
        let ids = Set(NativeMessagingInstaller.extensionIDs)
        let capturedInstances = profileInstances
        let epoch = profileEpoch
        lastProfileScan = now
        profileScan = Task { @MainActor [weak self] in
            let readings = await Task.detached(priority: .utility) {
                requests.map { request in
                    (id: request.id, name: request.name,
                     snapshot: BrowserProfileEvidence.inspect(root: request.root, ids: ids))
                }
            }.value
            guard !Task.isCancelled, let self, self.profileEpoch == epoch else { return }
            self.profileScan = nil
            let readAt = Date()
            var issues: [ProfileIssue] = []
            for reading in readings {
                guard self.profileInstances[reading.id] == capturedInstances[reading.id] else { continue }
                self.needsFreshProfile.remove(reading.id)
                var check = self.profileChecks[reading.id] ?? BrowserProfileEvidence.Confirmation()
                // A slow scan cannot relabel an older file observation as
                // freshly checked at completion time.
                check.observe(reading.snapshot, at: now)
                self.profileChecks[reading.id] = check
                self.profileCheckedAt[reading.id] = now
                let confirmed = check.confirmed(at: readAt)
                let unconfirmed = reading.snapshot.profiles.filter {
                    $0.state == .unconfirmed || ($0.state == .explicitLoss && !confirmed.contains($0.folder))
                }.map(\.folder)
                if !reading.snapshot.enumerationVerified || !confirmed.isEmpty || !unconfirmed.isEmpty {
                    issues.append(ProfileIssue(id: reading.id, browserName: reading.name,
                        unprotected: confirmed, unconfirmed: unconfirmed,
                        enumerationVerified: reading.snapshot.enumerationVerified))
                }
            }
            if self.profileIssues != issues { self.profileIssues = issues }
            self.tick()
        }
    }

    /// This process's private-window evidence: its own recorded answer, and
    /// whether a managed policy turns private windows off in this browser.
    private func privateWindowEvidence(browser id: String, processID: pid_t, launchedAt: Date?,
                                       now: Date) -> BrowserGuardPolicy.PrivateWindows {
        let answer = ExtensionPresence.incognitoAnswer(browser: id, processID: processID, in: defaults)
        return BrowserGuardPolicy.privateWindows(
            answer: answer?.allowed, answeredAt: answer?.at, launchedAt: launchedAt, now: now,
            policyDisables: PrivateBrowsingStatus.policyDisablesPrivateWindows(bundleID: id))
    }

    // MARK: Fixing a private-window gap

    /// The browser page that holds Hisn's "Allow in Incognito" switch. Edge
    /// names its pages `edge://`; the other linked Chromium browsers accept
    /// `chrome://` and map it to their own scheme. Without a known extension
    /// id the extensions list opens instead, where Hisn is one card.
    nonisolated public static func privateWindowFixURL(bundleID: String, extensionID: String?) -> URL {
        let scheme = bundleID.hasPrefix("com.microsoft.edgemac") ? "edge" : "chrome"
        if let extensionID, extensionID.count == 32,
           extensionID.allSatisfy({ ("a"..."p").contains($0) }) {
            return URL(string: "\(scheme)://extensions/?id=\(extensionID)")!
        }
        return URL(string: "\(scheme)://extensions/")!
    }

    /// Which of Hisn's extension ids this browser has installed, read from its
    /// default profile's preference files. Nil when it cannot be told.
    static func installedExtensionID(bundleID: String) -> String? {
        guard let browser = NativeMessagingInstaller.browsers.first(where: { $0.bundleID == bundleID }),
              let support = FileManager.default.urls(for: .applicationSupportDirectory,
                                                     in: .userDomainMask).first else { return nil }
        let profile = support.appendingPathComponent(browser.userSupportDir)
            .appendingPathComponent("Default")
        let ids = NativeMessagingInstaller.extensionIDs
        for file in ["Secure Preferences", "Preferences"] {
            let url = profile.appendingPathComponent(file)
            guard let size = (try? url.resourceValues(forKeys: [.fileSizeKey]))?.fileSize,
                  size <= 20 * 1024 * 1024,
                  let text = try? String(contentsOf: url, encoding: .utf8) else { continue }
            if let id = ids.first(where: { text.contains("\"\($0)\"") }) { return id }
        }
        return nil
    }

    /// The one click: open Hisn's page in this browser's extensions settings,
    /// where "Allow in Incognito" is.
    public func openPrivateWindowSettings(bundleID: String) {
        let url = Self.privateWindowFixURL(bundleID: bundleID,
                                           extensionID: Self.installedExtensionID(bundleID: bundleID))
        guard let app = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleID) else {
            NSWorkspace.shared.open(url)
            return
        }
        NSWorkspace.shared.open([url], withApplicationAt: app,
                                configuration: NSWorkspace.OpenConfiguration()) { _, error in
            if let error { NSLog("[Hisn] could not open the extensions page: %@", error.localizedDescription) }
        }
    }

    private func close(_ app: NSRunningApplication) {
        let pid = app.processIdentifier
        guard closing[pid] == nil else { return }
        let requestedAt = Date()
        app.terminate()
        let launchDate = app.launchDate
        let closeID = UUID()
        closingIDs[pid] = closeID
        closing[pid] = Task { @MainActor [weak self] in
            do { try await Task.sleep(nanoseconds: 10_000_000_000) }
            catch { return }
            guard let self else { return }
            defer {
                if self.closingIDs[pid] == closeID {
                    self.closing[pid] = nil
                    self.closingIDs[pid] = nil
                }
            }
            guard !app.isTerminated else { return }
            let id = app.bundleIdentifier ?? app.bundleURL?.path ?? app.executableURL?.path ?? ""
            var currentProfileLoss = false
            if !self.needsFreshProfile.contains(id),
               !(self.profileChecks[id]?.confirmed(at: Date()).isEmpty ?? true),
               let browser = NativeMessagingInstaller.browsers.first(where: { $0.bundleID == id }),
               let support = FileManager.default.urls(for: .applicationSupportDirectory,
                                                      in: .userDomainMask).first {
                let root = support.appendingPathComponent(browser.userSupportDir)
                let ids = Set(NativeMessagingInstaller.extensionIDs)
                // The warning-deadline read cannot prove loss ten seconds
                // later. Do not force a repaired browser using that old read.
                let snapshot = await Task.detached(priority: .utility) {
                    BrowserProfileEvidence.inspect(root: root, ids: ids)
                }.value
                currentProfileLoss = !self.needsFreshProfile.contains(id) &&
                    BrowserProfileEvidence.lossPersists(in: snapshot,
                        confirmedFolders: self.profileChecks[id]?.confirmed(at: Date()) ?? [])
            }
            guard !Task.isCancelled, !app.isTerminated,
                  app.processIdentifier == pid, app.launchDate == launchDate else { return }
            let coverage = BrowserGuardPolicy.coverage(bundleID: id,
                linked: Set(NativeMessagingInstaller.browsers.map(\.bundleID)),
                userAllowed: self.effectiveAllowed)
            let seen = BrowserGuardPolicy.instanceCheckIn(
                lastSeen: BrowserGuardPolicy.checkIn(browser: id, processID: pid, authority: FilterSync.shared.guardCheckIns,
                    local: ExtensionPresence.lastSeen(browser: id, processID: pid, in: self.defaults)),
                launchedAt: launchDate)
            let notBefore = BrowserGuardPolicy.forceRecoveryDeadline(
                requestedAt: requestedAt, awakeSince: self.awakeSince,
                warningDeadline: self.alerts.first(where: { $0.id == pid })?.closeAt)
            // Re-read the private-window answer now: allowing Incognito in the
            // last ten seconds must save the browser from a forced quit.
            let privateEnforced = coverage == .needsExtension &&
                BrowserGuardPolicy.privateWindowsReason(
                    self.privateWindowEvidence(browser: id, processID: pid,
                                               launchedAt: launchDate, now: Date()),
                    locked: EffectiveLock.isLocked) != nil
            if BrowserGuardPolicy.shouldForceClose(
                active: BrowserGuardPolicy.isActive(),
                coverage: coverage, lastSeen: seen, now: Date(),
                profileLoss: currentProfileLoss, notBefore: notBefore,
                checkInsTrustworthy: !FilterSync.shared.guardCheckInsUnavailable,
                privateWindowsEnforced: privateEnforced) {
                app.forceTerminate()
            }
        }
    }

    // MARK: Telling the person

    /// A linked browser whose connection cannot be judged because a remembered
    /// locked authority is unreachable. It is deliberately not an alert: the
    /// outage is not evidence that the extension is missing.
    public static func attentionMessage(name: String) -> String {
        String(localized: """
            Hisn cannot confirm an extension connection from \(name). The browser \
            stays open; page-content checks may be reduced until the extension \
            reconnects.
            """)
    }

    public static func message(name: String, reason: BrowserGuardPolicy.Reason) -> String {
        switch reason {
        case .extensionSilent:
            return String(localized: """
                Hisn cannot confirm an extension connection from \(name). Reinstall \
                or enable it in \(name)’s extensions page, set its site access to \
                “On all sites” and check its app connection, or \(name) will close.
                """)
        case .uncovered:
            return String(localized: """
                \(name) has no Hisn protection inside it, so it cannot stay \
                open while browser guarding is active. Reconnect a supported \
                browser or review your protection settings.
                """)
        case .profileUnprotected:
            return String(localized: """
                \(name) has a standard browser profile with Hisn removed or disabled. \
                Restore the extension in every listed profile or \(name) will close.
                """)
        case .privateWindowsNotAllowed:
            return String(localized: """
                Hisn is not allowed in \(name)’s private windows, so a private \
                window would open with no protection. Turn on “Allow in Incognito” \
                in Hisn’s details on \(name)’s extensions page, or \(name) will close.
                """)
        case .privateWindowsUnconfirmed:
            return String(localized: """
                Hisn cannot confirm it runs in \(name)’s private windows: this \
                extension version does not report it. Update the Hisn extension and \
                turn on “Allow in Incognito”, or \(name) will close.
                """)
        }
    }

    /// A private-window gap without a countdown (an older extension outside
    /// a lock): shown, not enforced.
    public static func privateGapMessage(name: String) -> String {
        String(localized: """
            Hisn cannot confirm it runs in \(name)’s private windows: this \
            extension version does not report it. Update the Hisn extension and \
            turn on “Allow in Incognito” in its details. During a lock, \(name) \
            will close until this is fixed.
            """)
    }

    private func notifyPrivateGap(name: String) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = String(localized: "Private windows in \(name) are not covered")
            content.body = Self.privateGapMessage(name: name)
            center.add(UNNotificationRequest(identifier: "guard.private.\(name)",
                                             content: content, trigger: nil))
        }
    }

    private func notify(name: String, reason: BrowserGuardPolicy.Reason, seconds: TimeInterval) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = String(localized: "Hisn will close \(name) in \(Int(seconds.rounded())) seconds")
            content.body = Self.message(name: name, reason: reason)
            content.sound = .default
            center.add(UNNotificationRequest(identifier: "guard.\(name)",
                                             content: content, trigger: nil))
        }
    }

    /// A small floating panel with the countdown, above every window — the
    /// notification alone can be missed or switched off.
    private func updatePanel() {
        if alerts.isEmpty {
            panel?.orderOut(nil)
            panelAlertCount = 0
            return
        }
        if panel == nil {
            let p = NSPanel(contentRect: NSRect(x: 0, y: 0, width: 460, height: 320),
                            styleMask: [.titled, .fullSizeContentView, .utilityWindow],
                            backing: .buffered, defer: false)
            p.title = String(localized: "Hisn")
            p.titleVisibility = .hidden
            p.titlebarAppearsTransparent = true
            p.standardWindowButton(.closeButton)?.isHidden = true
            p.standardWindowButton(.miniaturizeButton)?.isHidden = true
            p.standardWindowButton(.zoomButton)?.isHidden = true
            p.isMovableByWindowBackground = true
            p.level = .floating
            p.isFloatingPanel = true
            p.hidesOnDeactivate = false
            p.becomesKeyOnlyIfNeeded = true
            p.contentMinSize = NSSize(width: 460, height: 280)
            p.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary]
            p.contentView = NSHostingView(rootView: GuardAlertView(guardian: self))
            panel = p
        }
        if let panel, panelAlertCount != alerts.count {
            let availableHeight = NSScreen.main?.visibleFrame.height ?? 800
            let height = min(max(320, CGFloat(alerts.count) * 300 + 24), min(640, availableHeight * 0.8))
            panel.setContentSize(NSSize(width: 460, height: height))
            panelAlertCount = alerts.count
        }
        if let panel, !panel.isVisible, let screen = NSScreen.main {
            let frame = screen.visibleFrame
            panel.setFrameTopLeftPoint(NSPoint(x: frame.maxX - panel.frame.width - 20, y: frame.maxY - 20))
        }
        panel?.orderFrontRegardless()
    }
}

/// The countdown panel's content: one calm card per browser that is about to
/// close. It explains why, counts down, and offers one way forward — bring the
/// browser forward so the extension can be restored. There is no dismiss or
/// bypass action; restoring the extension is what cancels the close.
struct GuardAlertView: View {
    @ObservedObject var guardian: BrowserGuard

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 14) {
                    ForEach(guardian.alerts) { alert in
                        GuardAlertCard(alert: alert, now: context.date) {
                            NSRunningApplication(processIdentifier: alert.id)?
                                .activate(options: [.activateAllWindows])
                            if alert.reason.isPrivateWindows, let bundleID = alert.bundleID {
                                guardian.openPrivateWindowSettings(bundleID: bundleID)
                            }
                        }
                    }
                }
                .padding(22)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(HnPalette.canvas.ignoresSafeArea())
            .preferredColorScheme(.dark)
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(Text("Browser protection needs attention"))
    }
}

/// One browser's intervention card. Kept separate from the panel so the render
/// tests can inspect it without an alert being live.
struct GuardAlertCard: View {
    let alert: BrowserGuard.Alert
    let now: Date
    let open: () -> Void

    private var remaining: Int {
        max(0, Int(alert.closeAt.timeIntervalSince(now).rounded()))
    }

    /// The app's fixed system blue: this panel must look the same on every
    /// Mac, including a graphite accent or a test host.
    private var accent: Color { HnPalette.accent }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 13) {
                Image(systemName: "shield.lefthalf.filled")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 52, height: 52)
                    .background(accent, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text("Protection interrupted")
                        .font(.caption.weight(.semibold))
                        .textCase(.uppercase)
                        .foregroundStyle(HnPalette.muted)
                    Text("\(alert.name) is about to close")
                        .font(.title3.weight(.bold))
                        .foregroundStyle(HnPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }

            Text(BrowserGuard.message(name: alert.name, reason: alert.reason))
                .font(.callout)
                .foregroundStyle(HnPalette.muted)
                .fixedSize(horizontal: false, vertical: true)

            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(verbatim: "\(remaining)")
                    .font(.system(size: 40, weight: .bold))
                    .monospacedDigit()
                    .foregroundStyle(HnPalette.ink)
                Text("seconds left")
                    .font(.callout)
                    .foregroundStyle(HnPalette.muted)
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .combine)
            .accessibilityLabel(Text("Closes in \(remaining) seconds"))

            Button(action: open) {
                Label {
                    if alert.reason.isPrivateWindows {
                        Text("Allow Hisn in \(alert.name)’s private windows")
                    } else {
                        Text("Open \(alert.name)")
                    }
                } icon: {
                    Image(systemName: alert.reason.isPrivateWindows ? "eye.slash" : "arrow.up.forward.app")
                }
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .foregroundStyle(.white)
                    .background(accent, in: RoundedRectangle(cornerRadius: 7, style: .continuous))
            }
            .buttonStyle(.plain)

            Group {
                if alert.reason.isPrivateWindows {
                    Text("Allowing Hisn in private windows cancels the close.")
                } else {
                    Text("Restoring the extension cancels the close.")
                }
            }
                .font(.caption)
                .foregroundStyle(HnPalette.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(18)
        .background(HnPalette.card, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .strokeBorder(HnPalette.line, lineWidth: 1)
                .accessibilityHidden(true)
        }
        .accessibilityElement(children: .contain)
    }
}
