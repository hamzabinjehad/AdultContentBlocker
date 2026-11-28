import AppKit
import Combine
import SwiftUI
import UserNotifications

/// Enforces Unrot's distraction rules on Mac apps.
///
/// It watches which app is in front (NSWorkspace, no special permission),
/// counts its minutes into the usage ledger, and asks `DistractionEngine` what
/// to do. A wait or a closed app is shown as glass laid over every window of
/// that app: the card over its main window, a plain pane over each other one.
/// The rest of the screen keeps working, and nothing is quit, so a
/// half-written message survives. "Close" hides the app.
///
/// When it decides:
/// - at once when an app comes to the front or is launched,
/// - every `tickInterval` seconds as a backstop (after sleep, a lock, a rule
///   that starts while the app is open),
/// - and a ruled app left visible behind others is hidden, so it cannot be
///   read or scrolled from the background. Coming forward shows the panel.
///
/// While a panel shows, the windows are re-read every `WindowCover.followInterval`
/// seconds so the glass follows moves, resizes, new windows and Spaces. Bounds
/// only: no Accessibility and no Screen Recording permission are needed.
/// With no rule running it does nothing but count the front app's minutes.
///
/// Browsers are handled by the extensions (pages, feeds); here a browser is an
/// ordinary app, so a rule on "Safari" itself still works.
@MainActor
public final class DistractionEnforcer {
    public static let shared = DistractionEnforcer()

    private let store: DistractionStore
    private var front: (bundleID: String, pid: pid_t, since: Date)?
    private var timer: Timer?
    private var observers: [NSObjectProtocol] = []
    private var distributedObservers: [NSObjectProtocol] = []
    private let panel = DistractionPanelController()
    /// Apps the person let through the panel for this activation only (a
    /// closed app they chose to look at for "5 more minutes" is a snooze, not this).
    private var passed: Set<pid_t> = []
    /// The answer picked on the wait panel, recorded with the person's choice.
    private var answer: DistractionBridge.WaitAnswer?
    /// True while the emergency pass question is up: our own alert may take
    /// the front for a moment, and that is not leaving the panel.
    private var askingForPass = false
    private let ownPID = ProcessInfo.processInfo.processIdentifier
    private let ownBundleID = Bundle.main.bundleIdentifier

    public static let tickInterval: TimeInterval = 5
    /// How long after a background launch to look for its windows.
    public static let launchSettle: TimeInterval = 1

    init(store: DistractionStore = .shared) {
        self.store = store
    }

    public func start() {
        guard observers.isEmpty else { return }
        let center = NSWorkspace.shared.notificationCenter
        func on(_ name: Notification.Name, _ act: @escaping @MainActor (DistractionEnforcer, NSRunningApplication?) -> Void) {
            observers.append(center.addObserver(forName: name, object: nil, queue: .main) { [weak self] note in
                let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication
                Task { @MainActor in if let self { act(self, app) } }
            })
        }
        on(NSWorkspace.didActivateApplicationNotification) { $0.activated($1) }
        on(NSWorkspace.didLaunchApplicationNotification) { $0.launched($1) }
        on(NSWorkspace.didUnhideApplicationNotification) { $0.launched($1) }
        on(NSWorkspace.activeSpaceDidChangeNotification) { me, _ in me.panel.follow(); me.sweep() }
        on(NSWorkspace.willSleepNotification) { me, _ in me.flush(endingFront: true) }
        on(NSWorkspace.screensDidSleepNotification) { me, _ in me.flush(endingFront: true) }
        on(NSWorkspace.sessionDidResignActiveNotification) { me, _ in me.flush(endingFront: true) }
        on(NSWorkspace.didWakeNotification) { me, _ in me.resume() }
        on(NSWorkspace.screensDidWakeNotification) { me, _ in me.resume() }
        on(NSWorkspace.sessionDidBecomeActiveNotification) { me, _ in me.resume() }
        // The lock screen has no NSWorkspace notification; these are the system's own.
        let distributed = DistributedNotificationCenter.default()
        distributedObservers.append(distributed.addObserver(forName: .init("com.apple.screenIsLocked"),
                                                            object: nil, queue: .main) { [weak self] _ in
            Task { @MainActor in self?.flush(endingFront: true) }
        })
        distributedObservers.append(distributed.addObserver(forName: .init("com.apple.screenIsUnlocked"),
                                                            object: nil, queue: .main) { [weak self] _ in
            Task { @MainActor in self?.resume() }
        })
        activated(NSWorkspace.shared.frontmostApplication)
        timer = Timer.scheduledTimer(withTimeInterval: Self.tickInterval, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
    }

    private func activated(_ app: NSRunningApplication?) {
        if askingForPass { return }
        let leaving = panel.coveredPID
        flush(endingFront: true)
        // Leaving an unanswered panel for another app keeps the app closed:
        // it is hidden, so it cannot be read or scrolled from behind.
        if DistractionWatch.hideOnLeave(covered: leaving, newFront: app?.processIdentifier),
           let leaving, let old = NSRunningApplication(processIdentifier: leaving) {
            old.hide()
        }
        guard let app, let id = app.bundleIdentifier,
              DistractionWatch.isOthers(bundleID: id, pid: app.processIdentifier,
                                        ownBundleID: ownBundleID, ownPID: ownPID) else { return }
        passed.remove(app.processIdentifier)
        front = (id, app.processIdentifier, LockStore.trustedNow())
        evaluate(app)
    }

    /// A launch or unhide: the front app is decided by its activation; one
    /// that opened behind others is looked at once its windows are up.
    private func launched(_ app: NSRunningApplication?) {
        guard let app, app.processIdentifier != NSWorkspace.shared.frontmostApplication?.processIdentifier else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + Self.launchSettle) { [weak self] in
            Task { @MainActor in self?.sweep() }
        }
    }

    /// After sleep, the lock screen or a user switch: no activation is sent
    /// for the app that is still in front, so decide it again now.
    private func resume() {
        guard let app = NSWorkspace.shared.frontmostApplication else { return }
        if front?.pid == app.processIdentifier { evaluate(app) } else { activated(app) }
        sweep()
    }

    /// Writes the time the front app has been in front so far.
    private func flush(endingFront: Bool) {
        if endingFront { panel.hide(); answer = nil }
        guard let current = front else { return }
        let now = LockStore.trustedNow()
        store.record(subject: "app:" + current.bundleID, from: current.since, to: now)
        front = endingFront ? nil : (current.bundleID, current.pid, now)
    }

    /// The end each rule's "closes again" notice was last sent for.
    private var announced: [UUID: Date] = [:]

    private func announceRelocks() {
        let book = store.book
        for item in RelockNotice.due(day: book.day, rules: book.rules, now: LockStore.trustedNow(), announced: announced) {
            announced[item.rule] = item.at
            guard !AppDelegate.isHostingTests, let rule = book.rules.first(where: { $0.id == item.rule }) else { continue }
            let center = UNUserNotificationCenter.current()
            center.requestAuthorization(options: [.alert]) { granted, _ in
                guard granted else { return }
                let content = UNMutableNotificationContent()
                content.title = String(localized: "\(rule.name) closes again in a minute")
                content.body = String(localized: "Time to wrap up.")
                center.add(UNNotificationRequest(identifier: "unrot.relock.\(rule.id.uuidString)",
                                                 content: content, trigger: nil))
            }
        }
    }

    private func tick() {
        if askingForPass { return }
        flush(endingFront: false)
        store.tick()
        announceRelocks()
        if let app = NSWorkspace.shared.frontmostApplication, front?.pid != app.processIdentifier,
           let id = app.bundleIdentifier,
           DistractionWatch.isOthers(bundleID: id, pid: app.processIdentifier, ownBundleID: ownBundleID, ownPID: ownPID) {
            activated(app)  // missed: after sleep or the lock screen
        } else if let current = front, let app = NSRunningApplication(processIdentifier: current.pid) {
            evaluate(app)
        }
        sweep()
    }

    private func evaluate(_ app: NSRunningApplication) {
        guard let id = app.bundleIdentifier else { return }
        let locked = DistractionWatch.screenLocked()
        guard let decision = DistractionWatch.decision(bundleID: id, pid: app.processIdentifier,
                                                       ownBundleID: ownBundleID, ownPID: ownPID, passed: passed,
                                                       screenLocked: locked, decide: { store.decide(.app($0)) })
        else {
            if locked { panel.hide() }
            return
        }
        switch decision {
        case .allow:
            if panel.coveredPID == app.processIdentifier { panel.hide() }
        case .wait, .block:
            guard !panel.isShowing(for: app.processIdentifier) else { return }
            if case .block = decision { store.recordClosed() } else { store.recordPause() }
            answer = nil
            panel.show(decision, over: app, book: store.book, onChoice: { [weak self] choice in
                self?.handle(choice, decision: decision, app: app)
            }, onAnswer: { [weak self] picked in
                self?.answer = picked
            })
        }
    }

    /// Ruled apps left visible behind the front one are hidden. Nothing is
    /// read unless a rule or Focus is running right now.
    private func sweep() {
        let now = LockStore.trustedNow()
        guard !askingForPass, DistractionWatch.anyRuleRunning(store.book, at: now, calendar: store.calendar),
              !DistractionWatch.screenLocked() else { return }
        let frontPID = NSWorkspace.shared.frontmostApplication?.processIdentifier
        let running = NSWorkspace.shared.runningApplications.map {
            DistractionWatch.Running(bundleID: $0.bundleIdentifier, pid: $0.processIdentifier,
                                     regular: $0.activationPolicy == .regular, hidden: $0.isHidden)
        }
        // Only read the window list when there is an app it could matter for.
        guard running.contains(where: { $0.regular && !$0.hidden && $0.pid != frontPID && $0.pid != ownPID }) else { return }
        let visible = WindowCover.pidsWithWindows(WindowCover.onScreen())
        let hide = DistractionWatch.backgroundToHide(running, visible: visible, frontPID: frontPID,
                                                     ownBundleID: ownBundleID, ownPID: ownPID, passed: passed,
                                                     decide: { store.decide(.app($0)) })
        for pid in hide { NSRunningApplication(processIdentifier: pid)?.hide() }
    }

    private func handle(_ choice: DistractionPanelChoice, decision: RuleDecision, app: NSRunningApplication) {
        let subject = app.bundleIdentifier.map { "app:" + $0 }
        // The question on the wait panel is counted once, with the choice made.
        if case let .wait(rule, _, _, _) = decision, choice != .emergencyPass, let answer {
            store.recordAnswer(answer, rule: rule)
            self.answer = nil
        }
        switch choice {
        case .close:
            if case .wait = decision { store.recordWalkAway(subject: subject) }
            panel.hide()
            app.hide()
        case .open:
            if case let .wait(rule, _, _, _) = decision { store.recordOpen(rule: rule) }
            passed.insert(app.processIdentifier)
            panel.hide()
        case .snooze:
            if case let .block(rule, _, _) = decision { store.snooze(rule: rule) }
            panel.hide()
        case .breathe:
            // Breathing instead of opening is walking away too.
            if case .wait = decision { store.recordWalkAway(subject: subject) }
            panel.hide()
            app.hide()
            PauseWindowController.shared.show()
        case .emergencyPass:
            let alert = NSAlert()
            alert.messageText = String(localized: "Use this week’s emergency pass?")
            alert.informativeText = String(localized: "Locked rules and Focus stop until their current window ends. Adult protection stays on. The next pass is in 7 days.")
            alert.addButton(withTitle: String(localized: "Not now"))
            alert.addButton(withTitle: String(localized: "Use the pass"))
            alert.window.level = .modalPanel  // above the panel's glass
            askingForPass = true
            let used = alert.runModal() == .alertSecondButtonReturn && store.useEmergencyPass()
            askingForPass = false
            if used {
                panel.hide()
            } else if NSWorkspace.shared.frontmostApplication?.processIdentifier != app.processIdentifier {
                // Our alert took the front; give it back so the panel stays the way it was.
                app.activate()
            }
            panel.makeKey()
        }
    }
}

// MARK: - What to decide, and when

/// The watcher's choices, kept pure so they are tested.
public enum DistractionWatch {
    /// An app that is not Unrot itself (its windows and panels are never touched).
    public static func isOthers(bundleID: String?, pid: pid_t, ownBundleID: String?, ownPID: pid_t) -> Bool {
        pid != ownPID && (bundleID == nil || bundleID != ownBundleID)
    }

    /// What an app that came to the front should get, or nil when it is not
    /// looked at: Unrot itself, an app let through for this activation, or
    /// anything while the screen is locked. Settings, Finder, the login window
    /// and the rest of `DistractionEngine.defaultAlwaysAllowed` come back
    /// `.allow` from the engine.
    public static func decision(bundleID: String, pid: pid_t, ownBundleID: String?, ownPID: pid_t,
                                passed: Set<pid_t>, screenLocked: Bool,
                                decide: (String) -> RuleDecision) -> RuleDecision? {
        guard isOthers(bundleID: bundleID, pid: pid, ownBundleID: ownBundleID, ownPID: ownPID),
              !passed.contains(pid), !screenLocked else { return nil }
        return decide(bundleID)
    }

    /// Whether the app under an unanswered panel is hidden when another app
    /// comes to the front (or nothing is in front).
    public static func hideOnLeave(covered: pid_t?, newFront: pid_t?) -> Bool {
        guard let covered else { return false }
        return covered != newFront
    }

    /// Whether any rule or Focus could close something now. With none, the
    /// background is never read.
    public static func anyRuleRunning(_ book: RuleBook, at now: Date, calendar: Calendar) -> Bool {
        if let focus = book.focus, focus.isRunning(at: now) { return true }
        return book.rules.contains { $0.isRunning(at: now, calendar: calendar) }
    }

    public struct Running: Equatable, Sendable {
        public var bundleID: String?
        public var pid: pid_t
        /// A Dock app. Menu bar apps and helpers are never hidden.
        public var regular: Bool
        public var hidden: Bool
        public init(bundleID: String?, pid: pid_t, regular: Bool, hidden: Bool) {
            self.bundleID = bundleID; self.pid = pid; self.regular = regular; self.hidden = hidden
        }
    }

    /// Background apps to hide: Dock apps with a window on this screen, not in
    /// front, not Unrot, not let through, that a rule waits or closes.
    public static func backgroundToHide(_ apps: [Running], visible: Set<pid_t>, frontPID: pid_t?,
                                        ownBundleID: String?, ownPID: pid_t, passed: Set<pid_t>,
                                        decide: (String) -> RuleDecision) -> [pid_t] {
        apps.compactMap { app in
            guard app.regular, !app.hidden, app.pid != frontPID, visible.contains(app.pid),
                  let id = app.bundleID,
                  let decision = decision(bundleID: id, pid: app.pid, ownBundleID: ownBundleID, ownPID: ownPID,
                                          passed: passed, screenLocked: false, decide: decide),
                  decision != .allow else { return nil }
            return app.pid
        }
    }

    /// The lock screen or another user's session is up.
    public static func screenLocked() -> Bool {
        guard let session = CGSessionCopyCurrentDictionary() as? [String: Any] else { return false }
        if (session["CGSSessionScreenIsLocked"] as? Bool) == true { return true }
        return (session[kCGSessionOnConsoleKey as String] as? Bool) == false
    }
}

// MARK: - Where to put the glass

/// One window as the window server lists it. Only bounds are read — no
/// titles, no pixels — so it needs no Screen Recording permission.
public struct WindowInfo: Equatable, Sendable {
    public var id: CGWindowID
    public var pid: pid_t
    public var layer: Int
    public var alpha: Double
    /// Top-left origin, as the window server gives it.
    public var bounds: CGRect

    public init(id: CGWindowID, pid: pid_t, layer: Int = 0, alpha: Double = 1, bounds: CGRect) {
        self.id = id; self.pid = pid; self.layer = layer; self.alpha = alpha; self.bounds = bounds
    }

    /// One entry of `CGWindowListCopyWindowInfo`, or nil when it lacks what is needed.
    public init?(_ info: [String: Any]) {
        guard let id = (info[kCGWindowNumber as String] as? NSNumber)?.uint32Value,
              let pid = (info[kCGWindowOwnerPID as String] as? NSNumber)?.int32Value,
              let layer = (info[kCGWindowLayer as String] as? NSNumber)?.intValue,
              let bounds = info[kCGWindowBounds as String] as? NSDictionary,
              let rect = CGRect(dictionaryRepresentation: bounds as CFDictionary) else { return nil }
        let alpha = (info[kCGWindowAlpha as String] as? NSNumber)?.doubleValue ?? 1
        self.init(id: id, pid: pid, layer: layer, alpha: alpha, bounds: rect)
    }
}

/// Which windows of a ruled app are covered, and where the glass goes.
///
/// One panel per window, not one over the union of the windows: a union
/// would also cover whatever other app shows between them, and per-window
/// panels follow each window on its own. The window list holds only what is
/// on screen in the current Space (a full-screen app's Space included), and
/// the panels join every Space, so on a Space change they are re-placed at once
/// and panels for windows that left are removed.
public enum WindowCover {
    /// The card needs a real window, not a tooltip or a palette.
    public static let cardWindowSize = CGSize(width: 320, height: 240)
    /// Smaller than this is not worth a pane (a drag handle, a hidden helper).
    public static let coveredSize = CGSize(width: 40, height: 40)
    /// The card's own size; a smaller window gets glass this big around it.
    public static let cardSize = CGSize(width: 500, height: 480)
    /// Windows up to the floating level (palettes, picture in picture) are
    /// covered; the panels sit one level above it.
    public static let topLayer = Int(CGWindowLevelForKey(.floatingWindow))
    /// How often the windows are re-read while a panel shows.
    public static let followInterval: TimeInterval = 0.3

    public struct Plan: Equatable, Sendable {
        /// The window the card is laid over; nil when the app shows none.
        public var card: WindowInfo?
        /// Every other window, front to back.
        public var panes: [WindowInfo]
    }

    /// The app's windows worth covering, front to back as listed.
    public static func covered(_ list: [WindowInfo], pid: pid_t) -> [WindowInfo] {
        list.filter {
            $0.pid == pid && (0...topLayer).contains($0.layer) && $0.alpha > 0.01
                && $0.bounds.width >= coveredSize.width && $0.bounds.height >= coveredSize.height
        }
    }

    /// The card goes over the front-most real window, or the largest one when
    /// none is big enough; every other window gets a plain pane.
    public static func plan(_ list: [WindowInfo], pid: pid_t) -> Plan {
        let mine = covered(list, pid: pid)
        let card = mine.first { $0.layer == 0 && isCardSized($0.bounds) }
            ?? mine.max { $0.bounds.width * $0.bounds.height < $1.bounds.width * $1.bounds.height }
        return Plan(card: card, panes: mine.filter { $0.id != card?.id })
    }

    /// Processes with an ordinary window on screen, for the background check.
    public static func pidsWithWindows(_ list: [WindowInfo]) -> Set<pid_t> {
        Set(list.filter {
            $0.layer == 0 && $0.alpha > 0.01
                && $0.bounds.width >= coveredSize.width && $0.bounds.height >= coveredSize.height
        }.map(\.pid))
    }

    /// The first rect big enough to be a real window.
    public static func pick(_ rects: [CGRect]) -> CGRect? {
        rects.first(where: isCardSized)
    }

    static func isCardSized(_ rect: CGRect) -> Bool {
        rect.width >= cardWindowSize.width && rect.height >= cardWindowSize.height
    }

    /// Window-server rects have their origin at the top-left of the main
    /// display; AppKit's at the bottom-left.
    public static func flip(_ rect: CGRect, mainHeight: CGFloat) -> CGRect {
        CGRect(x: rect.minX, y: mainHeight - rect.maxY, width: rect.width, height: rect.height)
    }

    /// The card panel's frame (AppKit coordinates): the window itself, grown
    /// to the card's size when it is smaller and kept on its screen; centred
    /// on `fallback` when the app shows no window.
    public static func cardFrame(around window: CGRect?, screens: [CGRect], fallback: CGRect) -> CGRect {
        guard let window else {
            return CGRect(x: fallback.midX - cardSize.width / 2, y: fallback.midY - cardSize.height / 2,
                          width: cardSize.width, height: cardSize.height).integral
        }
        var frame = window
        if frame.width < cardSize.width { frame = frame.insetBy(dx: -(cardSize.width - frame.width) / 2, dy: 0) }
        if frame.height < cardSize.height { frame = frame.insetBy(dx: 0, dy: -(cardSize.height - frame.height) / 2) }
        guard frame != window, let screen = screen(for: window, among: screens) else { return frame }
        // Grown glass stays on the window's screen where it fits.
        if frame.width <= screen.width { frame.origin.x = min(max(frame.minX, screen.minX), screen.maxX - frame.width) }
        if frame.height <= screen.height { frame.origin.y = min(max(frame.minY, screen.minY), screen.maxY - frame.height) }
        return frame
    }

    /// The screen showing most of `rect`.
    static func screen(for rect: CGRect, among screens: [CGRect]) -> CGRect? {
        screens.max { lhs, rhs in
            let l = lhs.intersection(rect), r = rhs.intersection(rect)
            return (l.isNull ? 0 : l.width * l.height) < (r.isNull ? 0 : r.width * r.height)
        }
    }

    /// What to do to the panes shown (`current`) to match the windows now
    /// (`wanted`), both keyed by window. Moves smaller than half a point are ignored.
    public struct Changes: Equatable, Sendable {
        public var add: [CGWindowID] = []
        public var move: [CGWindowID] = []
        public var remove: [CGWindowID] = []
    }

    public static func changes(current: [CGWindowID: CGRect], wanted: [CGWindowID: CGRect]) -> Changes {
        var result = Changes()
        for (id, rect) in wanted {
            if let shown = current[id] {
                if moved(shown, rect) { result.move.append(id) }
            } else {
                result.add.append(id)
            }
        }
        result.remove = current.keys.filter { wanted[$0] == nil }
        result.add.sort(); result.move.sort(); result.remove.sort()
        return result
    }

    public static func moved(_ a: CGRect, _ b: CGRect) -> Bool {
        abs(a.minX - b.minX) > 0.5 || abs(a.minY - b.minY) > 0.5
            || abs(a.width - b.width) > 0.5 || abs(a.height - b.height) > 0.5
    }

    /// The window server's list of what is on screen now, front to back.
    public static func onScreen() -> [WindowInfo] {
        guard let list = CGWindowListCopyWindowInfo([.optionOnScreenOnly, .excludeDesktopElements],
                                                    kCGNullWindowID) as? [[String: Any]] else { return [] }
        return list.compactMap(WindowInfo.init)
    }
}

// MARK: - The panel

public enum DistractionPanelChoice {
    case close, open, snooze, breathe, emergencyPass
}

/// A borderless panel that can take the keyboard without making Unrot the
/// active app, so typing goes to the card and not to the app beneath it.
private final class CardPanel: NSPanel {
    override var canBecomeKey: Bool { true }
    override var canBecomeMain: Bool { false }
}

@MainActor
final class DistractionPanelController {
    private var card: NSPanel?
    /// Plain panes over the app's other windows, by window.
    private var panes: [CGWindowID: NSPanel] = [:]
    private var paneFrames: [CGWindowID: CGRect] = [:]
    private var followTimer: Timer?
    private var shownFor: pid_t?
    private var model: DistractionPanelModel?

    /// The app under a panel that is showing.
    var coveredPID: pid_t? { card == nil ? nil : shownFor }

    func isShowing(for pid: pid_t) -> Bool { card?.isVisible == true && shownFor == pid }

    /// Just above the floating level, so an app's own palettes are covered too.
    static let level = NSWindow.Level(rawValue: NSWindow.Level.floating.rawValue + 1)

    func show(_ decision: RuleDecision, over app: NSRunningApplication, book: RuleBook,
              onChoice: @escaping (DistractionPanelChoice) -> Void,
              onAnswer: @escaping (DistractionBridge.WaitAnswer?) -> Void) {
        hide()
        let model = DistractionPanelModel(decision: decision, appName: app.localizedName ?? String(localized: "This app"),
                                          appIcon: app.icon, book: book, now: LockStore.trustedNow())
        let panel = CardPanel(contentRect: CGRect(x: 0, y: 0, width: 900, height: 600),
                              styleMask: [.borderless, .nonactivatingPanel], backing: .buffered, defer: false)
        Self.configure(panel)
        panel.becomesKeyOnlyIfNeeded = false
        panel.contentView = Self.glass(NSHostingView(rootView: DistractionPanelView(model: model, onChoice: onChoice,
                                                                                     onAnswer: onAnswer)))
        self.model = model
        card = panel
        shownFor = app.processIdentifier
        follow()
        panel.orderFrontRegardless()
        panel.makeKey()
        let timer = Timer(timeInterval: WindowCover.followInterval, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.follow() }
        }
        RunLoop.main.add(timer, forMode: .common)
        followTimer = timer
    }

    func makeKey() { card?.makeKey() }

    /// Lays the glass over the app's windows as they are now.
    func follow() {
        guard let card, let pid = shownFor else { return }
        guard let app = NSRunningApplication(processIdentifier: pid), !app.isTerminated else { hide(); return }
        let plan = WindowCover.plan(WindowCover.onScreen(), pid: pid)
        let mainHeight = NSScreen.screens.first?.frame.height ?? 0
        let screens = NSScreen.screens.map(\.frame)
        let fallback = NSScreen.main?.visibleFrame ?? CGRect(x: 0, y: 0, width: 1280, height: 800)
        let cardFrame = WindowCover.cardFrame(around: plan.card.map { WindowCover.flip($0.bounds, mainHeight: mainHeight) },
                                              screens: screens, fallback: fallback)
        if WindowCover.moved(card.frame, cardFrame) { card.setFrame(cardFrame, display: true) }

        let wanted = Dictionary(plan.panes.map { ($0.id, WindowCover.flip($0.bounds, mainHeight: mainHeight)) },
                                uniquingKeysWith: { first, _ in first })
        let changes = WindowCover.changes(current: paneFrames, wanted: wanted)
        for id in changes.remove {
            panes[id]?.orderOut(nil)
            panes[id] = nil
            paneFrames[id] = nil
        }
        for id in changes.move {
            guard let frame = wanted[id] else { continue }
            panes[id]?.setFrame(frame, display: true)
            paneFrames[id] = frame
        }
        for id in changes.add {
            guard let frame = wanted[id], let model else { continue }
            let pane = NSPanel(contentRect: frame, styleMask: [.borderless, .nonactivatingPanel],
                               backing: .buffered, defer: false)
            Self.configure(pane)
            pane.contentView = Self.glass(NSHostingView(rootView: DistractionPaneView(model: model)))
            pane.orderFrontRegardless()
            panes[id] = pane
            paneFrames[id] = frame
        }
        // The card stays above the panes where they overlap.
        if !changes.add.isEmpty { card.orderFrontRegardless() }
    }

    func hide() {
        followTimer?.invalidate()
        followTimer = nil
        card?.orderOut(nil)
        card = nil
        for pane in panes.values { pane.orderOut(nil) }
        panes = [:]
        paneFrames = [:]
        shownFor = nil
        model = nil
    }

    private static func configure(_ panel: NSPanel) {
        panel.level = level
        panel.isOpaque = false
        panel.backgroundColor = .clear
        panel.hasShadow = false
        // Every Space and beside full-screen apps; hidden in Mission Control,
        // where the windows under it move; never in the ⌘` cycle.
        panel.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .transient, .ignoresCycle]
        panel.isMovable = false
        panel.hidesOnDeactivate = false
        panel.isReleasedWhenClosed = false
        panel.animationBehavior = .none
    }

    private static func glass(_ host: NSView) -> NSView {
        let blur = NSVisualEffectView(frame: CGRect(x: 0, y: 0, width: 900, height: 600))
        blur.material = .hudWindow
        blur.blendingMode = .behindWindow
        blur.state = .active
        blur.wantsLayer = true
        blur.layer?.cornerRadius = 12
        blur.layer?.masksToBounds = true
        blur.autoresizingMask = [.width, .height]
        host.frame = blur.bounds
        host.autoresizingMask = [.width, .height]
        blur.addSubview(host)
        return blur
    }
}

/// What the panel says, worked out from the decision. Kept apart from the view
/// so the words are tested.
struct DistractionPanelModel {
    enum Kind: Equatable { case wait(seconds: Int), closed }

    var kind: Kind
    var eyebrow: String
    var title: String
    /// The person's own reason as a line for the panel, or nil when they gave none.
    static func own(_ book: RuleBook) -> String? {
        book.ownReason.map { String(localized: "You said: “\($0)”") }
    }

    var detail: String
    var openTitle: String?
    var opensLeft: Int?
    var opensPerDay: Int?
    var snoozeDelay: Int?
    var passAvailable: Bool
    var appName: String
    var appIcon: NSImage?

    init(decision: RuleDecision, appName: String, appIcon: NSImage?, book: RuleBook, now: Date) {
        self.appName = appName
        self.appIcon = appIcon
        let ruleID: UUID?
        switch decision {
        case let .wait(rule, _, _, _), let .block(rule, _, _): ruleID = rule
        case .allow: ruleID = nil
        }
        let rule = book.rules.first { $0.id == ruleID }
        let ruleName = rule?.name ?? String(localized: "Focus")
        passAvailable = EmergencyPass.available(lastUsed: book.emergencyPassUsed, at: now)

        switch decision {
        case let .wait(_, seconds, opensLeft, openMinutes):
            kind = .wait(seconds: seconds)
            eyebrow = ruleName
            title = String(localized: "What did you open \(appName) for?")
            detail = Self.own(book) ?? String(localized: "Breathe out slowly while the ring fills.")
            openTitle = String(localized: "Open for \(openMinutes) minutes")
            self.opensLeft = opensLeft
            if case let .wait(_, _, perDay?, _) = rule?.action { opensPerDay = perDay } else { opensPerDay = nil }
            snoozeDelay = nil
        case let .block(_, reason, until):
            kind = .closed
            let time = until.map { Self.time($0, now: now) }
            switch reason {
            case .focus:
                eyebrow = String(localized: "Focus")
                title = String(localized: "\(appName) is closed during Focus")
                detail = book.focus.map { $0.intent.isEmpty ? "" : String(localized: "You started this to: \($0.intent)") } ?? ""
            case .limitReached:
                eyebrow = ruleName
                title = String(localized: "Today’s time for \(appName) is used")
                detail = String(localized: "It opens again tomorrow.")
            case .noOpensLeft:
                eyebrow = ruleName
                title = String(localized: "No opens left today")
                detail = String(localized: "\(appName) opens again tomorrow.")
            case .scheduled:
                eyebrow = time.map { String(localized: "\(ruleName) · until \($0)") } ?? ruleName
                title = String(localized: "\(appName) is closed for now")
                detail = Self.own(book) ?? String(localized: "You chose this earlier, for a calmer day.")
            case .blocked:
                eyebrow = ruleName
                title = String(localized: "\(appName) is closed")
                detail = String(localized: "You chose to keep it closed.")
            }
            openTitle = nil
            opensLeft = nil
            opensPerDay = nil
            let strictness = reason == .focus ? (book.focus?.strictness ?? .gentle) : (rule?.strictness ?? .gentle)
            let snoozes = ruleID.flatMap { book.day.snoozesToday[$0] } ?? 0
            snoozeDelay = reason == .focus ? nil : SnoozePolicy.delayBeforeSnooze(strictness: strictness, snoozesToday: snoozes)
            if strictness != .locked { passAvailable = false }  // only offered when nothing else is
        case .allow:
            kind = .closed
            eyebrow = ""; title = ""; detail = ""
            openTitle = nil; opensLeft = nil; opensPerDay = nil; snoozeDelay = nil
        }
    }

    static func time(_ date: Date, now: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale.autoupdatingCurrent
        formatter.setLocalizedDateFormatFromTemplate(Calendar.current.isDate(date, inSameDayAs: now) ? "jj:mm" : "EEE jj:mm")
        return formatter.string(from: date)
    }
}

extension DistractionPanelModel {
    /// The wait panel's question, in order, with the keys the browser's pause
    /// page uses, so both land in the same per-day tally (`RuleBook.answersToday`).
    static let answers: [DistractionBridge.WaitAnswer] = [.need, .bored, .rest, .habit]

    static func title(_ answer: DistractionBridge.WaitAnswer) -> String {
        switch answer {
        case .need: return String(localized: "Something I need")
        case .bored: return String(localized: "Bored")
        case .rest: return String(localized: "A break")
        case .habit: return String(localized: "Just habit")
        }
    }

    /// "Breathe instead" is offered when the pull is boredom or habit.
    static func offersBreathe(_ answer: DistractionBridge.WaitAnswer?) -> Bool {
        answer == .bored || answer == .habit
    }
}

struct DistractionPanelView: View {
    let model: DistractionPanelModel
    let onChoice: (DistractionPanelChoice) -> Void
    var onAnswer: (DistractionBridge.WaitAnswer?) -> Void = { _ in }

    @State private var remaining: Int
    @State private var reason: DistractionBridge.WaitAnswer?

    init(model: DistractionPanelModel, onChoice: @escaping (DistractionPanelChoice) -> Void,
         onAnswer: @escaping (DistractionBridge.WaitAnswer?) -> Void = { _ in }) {
        self.model = model
        self.onChoice = onChoice
        self.onAnswer = onAnswer
        switch model.kind {
        case .wait(let seconds): _remaining = State(initialValue: seconds)
        case .closed: _remaining = State(initialValue: model.snoozeDelay ?? 0)
        }
    }
    private let ticker = Timer.publish(every: 1, on: .main, in: .common).autoconnect()
    private let gold = Color(red: 0.906, green: 0.776, blue: 0.518)

    var body: some View {
        ZStack {
            Color.black.opacity(0.28)
            card
                .frame(maxWidth: 440)
                .padding(24)
        }
        .onReceive(ticker) { _ in if remaining > 0 { remaining -= 1 } }
        .environment(\.colorScheme, .dark)
    }

    private var card: some View {
        VStack(spacing: 12) {
            HStack(spacing: 8) {
                Text(model.eyebrow).font(.system(size: 12, weight: .semibold)).foregroundColor(.secondary)
            }
            if case .closed = model.kind, let icon = model.appIcon {
                Image(nsImage: icon).resizable().frame(width: 56, height: 56)
                    .saturation(0.2).opacity(0.85)
                    .accessibilityHidden(true)
            }
            if case .wait(let seconds) = model.kind {
                ring(progress: seconds == 0 ? 1 : 1 - Double(remaining) / Double(seconds))
            }
            Text(model.title)
                .font(.system(size: 22, weight: .bold))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            if !model.detail.isEmpty {
                Text(model.detail).font(.system(size: 13)).foregroundColor(.secondary).multilineTextAlignment(.center)
            }
            if case .wait = model.kind { reasons }
            if let left = model.opensLeft {
                Text(String(localized: "\(left) opens left today")).font(.system(size: 12)).foregroundColor(.secondary)
            }
            buttons.padding(.top, 6)
        }
        .padding(.horizontal, 28)
        .padding(.vertical, 26)
        .background(
            // Unrot's own dark gray, whatever the system appearance.
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(Color(white: 0.13).opacity(0.94))
                .shadow(color: .black.opacity(0.45), radius: 40, y: 20)
        )
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(Color.white.opacity(0.18), lineWidth: 0.5))
    }

    private func ring(progress: Double) -> some View {
        ZStack {
            Circle().stroke(Color.primary.opacity(0.1), lineWidth: 6)
            Circle().trim(from: 0, to: progress).stroke(gold, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .animation(.linear(duration: 1), value: progress)
            Text(verbatim: remaining > 0 ? "\(remaining)" : "✓").font(.system(size: 26, weight: .bold, design: .rounded))
        }
        .frame(width: 84, height: 84)
        .accessibilityLabel(remaining > 0 ? String(localized: "\(remaining) seconds") : String(localized: "Ready"))
    }

    /// The question, answered with a click or the keys 1 to 4, as on the browser's pause page.
    private var reasons: some View {
        HStack(spacing: 6) {
            ForEach(Array(DistractionPanelModel.answers.enumerated()), id: \.element) { index, answer in
                Button(DistractionPanelModel.title(answer)) {
                    reason = answer
                    onAnswer(answer)
                }
                .buttonStyle(.plain)
                .keyboardShortcut(KeyEquivalent(Character(String(index + 1))), modifiers: [])
                .font(.system(size: 12, weight: reason == answer ? .semibold : .regular))
                .padding(.horizontal, 10).padding(.vertical, 6)
                .background(Capsule().fill(reason == answer ? gold.opacity(0.25) : Color.primary.opacity(0.06)))
                .accessibilityAddTraits(reason == answer ? .isSelected : [])
            }
        }
    }

    @ViewBuilder
    private var buttons: some View {
        VStack(spacing: 8) {
            switch model.kind {
            case .wait:
                primary(String(localized: "Close \(model.appName)")) { onChoice(.close) }
                if DistractionPanelModel.offersBreathe(reason) {
                    secondary(String(localized: "Breathe instead")) { onChoice(.breathe) }
                }
                let ready = remaining == 0
                Button(ready ? (model.openTitle ?? "") : String(localized: "\(model.openTitle ?? "") · in \(remaining) s")) {
                    onChoice(.open)
                }
                .buttonStyle(.plain)
                .font(.system(size: 13))
                .foregroundColor(.secondary)
                .disabled(!ready)
            case .closed:
                primary(String(localized: "Breathe instead")) { onChoice(.breathe) }
                secondary(String(localized: "Hide \(model.appName)")) { onChoice(.close) }
                if let delay = model.snoozeDelay {
                    let ready = remaining == 0
                    Button(ready ? String(localized: "5 more minutes")
                                 : String(localized: "5 more minutes · in \(remaining) s")) { onChoice(.snooze) }
                        .buttonStyle(.plain).font(.system(size: 12.5)).foregroundColor(.secondary)
                        .disabled(!ready)
                        .help(delay > 0 ? String(localized: "Firm rule: the wait grows each time today.") : "")
                } else if model.passAvailable {
                    Button(String(localized: "Use this week’s emergency pass…")) { onChoice(.emergencyPass) }
                        .buttonStyle(.plain).font(.system(size: 12)).foregroundColor(.secondary)
                }
            }
        }
    }

    private func primary(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(.system(size: 14, weight: .semibold)).frame(maxWidth: .infinity).frame(height: 38)
                .foregroundColor(Color(red: 0.11, green: 0.078, blue: 0.016))
                .background(Capsule().fill(LinearGradient(colors: [Color(red: 0.961, green: 0.882, blue: 0.69),
                                                                   Color(red: 0.812, green: 0.647, blue: 0.345)],
                                                          startPoint: .top, endPoint: .bottom)))
        }
        .buttonStyle(.plain)
        .keyboardShortcut(.defaultAction)
    }

    private func secondary(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(.system(size: 13.5, weight: .semibold)).frame(maxWidth: .infinity).frame(height: 36)
                .background(Capsule().fill(Color.primary.opacity(0.08)))
        }
        .buttonStyle(.plain)
    }
}

/// The glass over an app's other windows: the same dim and blur as the card's
/// window, the app's faded icon and the card's title, and nothing to press —
/// the choice is made on the card.
struct DistractionPaneView: View {
    let model: DistractionPanelModel

    var body: some View {
        ZStack {
            Color.black.opacity(0.28)
            VStack(spacing: 8) {
                if let icon = model.appIcon {
                    Image(nsImage: icon).resizable().frame(width: 36, height: 36)
                        .saturation(0.2).opacity(0.6)
                        .accessibilityHidden(true)
                }
                Text(model.title)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            .padding(12)
        }
        .environment(\.colorScheme, .dark)
        .accessibilityElement(children: .combine)
    }
}
