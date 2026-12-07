import FamilyControls
import SwiftUI
import UserNotifications

// Focus, unlimited (design/unlure-focus-unlimited-2026-12-07, BUILD.md v1): pick a length (25 · 50 ·
// 90 · ∞, an exact one on the dial, or rounds), what closes, how hard leaving is and what it is for;
// one breath; then the jar grows in its ring until the end. Firm waits 30 s before stopping, Locked
// has only a 15-minute emergency wait. The End card keeps a note, the felt answer and a preset; the
// week list shows it all. The pure rules are FocusPlan / FocusRun / FocusWeek in UnrotCore.swift.
//
// English only for now: the words are plain constants shown with Text(verbatim:) (Arabic is parked,
// and test_localization.py wants an Arabic twin for every localized literal).

/// The words on the Focus screens.
enum FT {
    static let title = "Focus"
    static let start = "Start focus"
    static let chooseFeeds = "Choose your feed apps"
    static let startFailed = "Focus could not close the apps. Check Screen Time, then try again."
    static let holdExact = "Hold a stone for an exact length"
    static let exactTitle = "Exact length"
    static func use(_ m: Int) -> String { "Use \(m) min" }
    static let min = "min"
    static let open = "Open"
    static let rounds = "Rounds: 4 × 25 with 5 m breaks"
    static let closes = "Closes"
    static let toLeave = "To leave"
    static let forRow = "For"
    static let nothing = "Anything"
    static let thisWeek = "This week"
    static func weekLine(_ total: String) -> String { "\(total) of 10 h" }
    static let runsUntilStop = "Runs until you stop it"
    static let lockedTwelve = "Locked: ends in 12 h"
    static func endsAt(_ time: String) -> String { "Ends at \(time)" }
    static func lastTime(_ length: String, _ felt: String?) -> String {
        "Last time: \(length)" + (felt.map { ", \($0.lowercased())" } ?? "")
    }

    static let closesTitle = "What closes"
    static let closesFeedsSub = "Your feed apps"
    static let closesAllSub = "Calls, messages, maps stay"
    static let closesListSub = "Choose apps and sites"
    static let adultAlways = "Adult content is always closed."
    static let basicsTitle = "Apps that stay open"
    static func basicsCount(_ n: Int) -> String { n == 0 ? "Choose them once" : "\(n) chosen" }
    static func listCount(_ n: Int) -> String { n == 0 ? "Choose apps" : "\(n) chosen" }
    static let leaveTitle = "To leave early"
    static let gentleSub = "Hold for a second"
    static let firmSub = "Wait 30 seconds, say why"
    static let lockedSub = "No way out until the end"
    static let lockedNote = "Locked needs an end. ∞ with Locked becomes 12 h."
    static let whyTitle = "What's it for?"
    static let whyNote = "Shown when you reach for a closed app."

    static let breatheIn = "Breathe in"
    static let hold = "Hold"
    static let breatheOut = "Breathe out"
    static let oneBreath = "One breath, then the ring starts."
    static let skip = "Skip"

    static func closed(_ what: String) -> String { "\(what) closed" }
    static func until(_ time: String) -> String { "until \(time)" }
    static func roundOf(_ r: Int) -> String { "Round \(r) of 4" }
    static let onBreak = "Break · feeds stay closed"
    static let breakWays = [("Breathe", "In 4 · hold 2 · out 6"), ("Stand", "Reach up, then touch your toes"),
                            ("Water", "Away from the screen")]
    static let breakLook = "Look at something far away"
    static func pulls(_ n: Int) -> String { n == 1 ? "1 pull held" : "\(n) pulls held" }
    static let holdToStop = "Hold to stop"
    static let locked = "Locked"
    static let lockedToast = "Locked until the end. You chose this."
    static let breakTool = "Break"
    static let plusFive = "+5 m"
    static let back = "Back"
    static let fiveMore = "5 more minutes"
    static let emergency = "Emergency"
    static let hide = "Hide"
    static let backSymbol = "chevron.backward"
    static let hideSymbol = "chevron.down"
    static let hintTitle = "Hold to stop"
    static let hintBody = "It takes a full second, so it's a choice."

    static let emergencyBody = "Calls and messages always work.\nTo end Locked now, wait 15 minutes."
    static let emergencyStart = "Start the 15-minute wait"
    static let stayLocked = "Stay locked"

    static let stillTitle = "Still here?"
    static func stillBody(_ soFar: String, _ left: Int) -> String {
        "\(soFar) so far. No answer ends it in \(left) m, time kept."
    }
    static let stillYes = "Yes, keep going"
    static let endHere = "End it here"

    static let firm = "Firm"
    static let firmTitle = "Leaving takes 30 seconds"
    static let emergencyTitle = "Locked ends after 15 minutes"
    static let whyNow = "Why now?"
    static let reasons = ["Done early", "I need an app", "Just pulled"]
    static let stayInstead = "Stay instead"
    static func stopIn(_ left: String) -> String { "Stop focus (in \(left))" }
    static let stopNow = "Stop focus now"

    static let complete = "Focus complete"
    static let stopped = "You stopped"
    static let byItself = "Ended by itself"
    static func givenBack(_ t: String) -> String { "\(t) given back" }
    static func weekAfter(_ added: String, _ left: String?) -> String {
        "+\(added) this week" + (left.map { " · \($0) to 10 h" } ?? " · 10 h reached")
    }
    static let focused = "focused"
    static let pullsHeld = "pulls held"
    static let beads = "beads"
    static let roundsWord = "rounds"
    static let notePrompt = "What got done? (optional)"
    static let felt = ["Quieter", "A little", "Not yet"]
    static func saveAs(_ name: String) -> String { "Save as \u{201C}\(name)\u{201D}" }
    static let saved = "Saved. One tap starts it next time."
    static func already(_ name: String) -> String { "\u{201C}\(name)\u{201D} is already saved." }
    static let backToday = "Back to Today"

    static func weekSub(_ total: String, _ sessions: Int) -> String {
        "\(total) focused · \(sessions) session" + (sessions == 1 ? "" : "s")
    }
    static let weekGoal = "Week goal 10 h"
    static func toGo(_ t: String) -> String { "\(t) to go" }
    static let reached = "Reached"
    static let noSessions = "No focus yet this week."
    static let dayNames = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"]

    static let stillNoticeBody = "Open Unlure to keep your focus going."

    /// A painted object per intention (never emoji, never line symbols).
    static func art(_ intention: String?) -> String {
        switch intention {
        case "Study": return "obj_book"
        case "Work": return "obj_target"
        case "Read": return "obj_notebook"
        case "Family": return "obj_leaf"
        case "Sleep": return "obj_moon"
        case "Workout": return "obj_shoe"
        case "Create": return "obj_pencil"
        default: return "obj_target"
        }
    }

    static func closesArt(_ c: FocusPlan.Closes) -> String {
        switch c {
        case .feeds: return "obj_shield"
        case .all: return "obj_mobile"
        case .list: return "obj_book"
        }
    }

    static func strengthArt(_ s: FocusPlan.Strength) -> String {
        switch s {
        case .gentle: return "obj_hand"
        case .firm: return "obj_hourglass"
        case .locked: return "obj_lock"
        }
    }
}

/// The person's own app sets for Focus, kept in the App Group: the "basics" that stay open
/// when everything else closes, and "My list". Apple's picker gives tokens only, never names.
enum UnrotFocusApps {
    static let basicsKey = "unrot.focus.basics"
    static let listKey = "unrot.focus.list"
    private static var defaults: UserDefaults? { UserDefaults(suiteName: Edition.appGroup) }

    static var basics: FamilyActivitySelection { load(basicsKey) }
    static var list: FamilyActivitySelection { load(listKey) }
    static var hasBasics: Bool { defaults?.data(forKey: basicsKey) != nil }

    static func load(_ key: String) -> FamilyActivitySelection {
        guard let data = defaults?.data(forKey: key),
              let selection = try? JSONDecoder().decode(FamilyActivitySelection.self, from: data) else { return FamilyActivitySelection() }
        return selection
    }

    static func save(_ selection: FamilyActivitySelection, _ key: String) {
        if let data = try? JSONEncoder().encode(selection) { defaults?.set(data, forKey: key) }
    }

    static func count(_ s: FamilyActivitySelection) -> Int {
        s.applicationTokens.count + s.categoryTokens.count + s.webDomainTokens.count
    }
}

/// "Still here?" when Unlure is not open: one local notice ten minutes before ∞'s stored end.
/// Only if notices are already allowed; Focus never asks for them.
enum UnrotFocusNotice {
    static let id = "unrot.focus.still"

    static func schedule(_ run: FocusRun) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [id])
        guard run.plan.asksStillHere else { return }
        let at = run.end - FocusPlan.stillHereWindow - Date().timeIntervalSince1970
        guard at > 5 else { return }
        let content = UNMutableNotificationContent()
        content.title = FT.stillTitle
        content.body = FT.stillNoticeBody
        content.sound = .default
        center.add(UNNotificationRequest(identifier: id, content: content,
                                         trigger: UNTimeIntervalNotificationTrigger(timeInterval: at, repeats: false)))
    }

    static func cancel() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [id])
    }
}

/// The whole Focus place, full screen.
struct UnrotFocusView: View {
    enum Screen: Equatable { case pick, breath, run, firm, emergency, end(FocusLogEntry), week }

    @ObservedObject var store: UnrotStore
    /// The feed rule has apps (Feeds can close).
    let canCloseFeeds: Bool
    /// Closes Focus and opens the rule's app picker.
    let onChooseApps: () -> Void
    /// Closes the apps and stores the run; false when Screen Time refused.
    let onStart: (FocusPlan) -> Bool
    /// A break, "+5 m", "Still here?" or the emergency wait changed the run.
    let onChange: (FocusRun) -> Void
    /// Ends the run, lifts the shield, returns the log entry.
    let onFinish: (FocusLogEntry.Ending) -> FocusLogEntry?
    let onClose: () -> Void
    var startScreen: Screen? = nil

    @State private var screen: Screen = .pick
    @State private var plan = FocusPlan()
    @State private var sheet: PickSheet?
    @State private var failed = false
    @State private var toast: String?
    @State private var firmFrom = Date()
    @State private var reason: String?
    @State private var breakPick: String?
    @State private var note = ""
    @State private var felt: String?
    @State private var pickingBasics = false
    @State private var pickingList = false
    @State private var basics = UnrotFocusApps.basics
    @State private var myList = UnrotFocusApps.list
    @State private var weekBack: Screen = .pick
    @AppStorage("unrot.focus.hinted") private var hinted = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    enum PickSheet: String, Identifiable { case closes, leave, why, dial, emergency; var id: String { rawValue } }

    var body: some View {
        ZStack {
            FocusBackdrop(rest: isBreak)
            Group {
                switch screen {
                case .pick: pickScreen
                case .breath: FocusBreathStep(reduceMotion: reduceMotion, onDone: begin)
                case .run: runScreen
                case .firm: waitScreen(emergency: false)
                case .emergency: waitScreen(emergency: true)
                case .end(let entry): endScreen(entry)
                case .week: weekScreen
                }
            }
            .transition(.opacity)
            if let toast {
                VStack {
                    Spacer()
                    Text(verbatim: toast).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 18).padding(.vertical, 12)
                        .background(Color(white: 0.16), in: Capsule())
                        .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.3)) }
                        .padding(.bottom, 110)
                        .accessibilityAddTraits(.updatesFrequently)
                }
                .transition(.opacity)
                .allowsHitTesting(false)
            }
        }
        .preferredColorScheme(.dark)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: screen)
        .sheet(item: $sheet) { which in sheetView(which) }
        .familyActivityPicker(headerText: FT.basicsTitle, isPresented: $pickingBasics, selection: $basics)
        .familyActivityPicker(isPresented: $pickingList, selection: $myList)
        .onChange(of: basics) { value in
            UnrotFocusApps.save(value, UnrotFocusApps.basicsKey)
            plan.closes = .all
        }
        .onChange(of: myList) { value in
            UnrotFocusApps.save(value, UnrotFocusApps.listKey)
            plan.closes = .list
        }
        .onAppear {
            plan = store.focusRun?.plan ?? store.focusLastPlan
            if let startScreen {
                screen = startScreen
            } else if let run = store.focusRun {
                screen = run.emergencyFrom > 0 ? .emergency : .run
            }
            if screen == .firm { firmFrom = Date() }
        }
    }

    private var isBreak: Bool {
        guard screen == .run, let run = store.focusRun else { return false }
        return run.onBreak(Date().timeIntervalSince1970)
    }

    private func say(_ text: String) {
        withAnimation { toast = text }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.4) { withAnimation { if toast == text { toast = nil } } }
    }

    // MARK: - Pick

    private var pickScreen: some View {
        VStack(spacing: 0) {
            topBar(back: true, title: FT.title) { onClose() }
            ScrollView(showsIndicators: false) {
                VStack(spacing: 14) {
                    if !store.focusPresets.isEmpty { presetsRow }
                    weekRow
                    FocusJar(art: FocusGrowth.jarArt(focused: 0), size: 110)
                    stones
                    Button { sheet = .dial } label: {
                        Text(verbatim: customMinutes.map { "\($0) \(FT.min) · " + FT.holdExact } ?? FT.holdExact)
                            .font(.caption).foregroundStyle(UPalette.dim)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text(verbatim: FT.exactTitle))
                    roundsSwitch
                    VStack(spacing: 8) {
                        optionRow(art: FT.closesArt(plan.closes), label: FT.closes, value: closesValue) { sheet = .closes }
                        optionRow(art: FT.strengthArt(plan.strength), label: FT.toLeave, value: plan.strengthText) { sheet = .leave }
                        optionRow(art: FT.art(plan.intention), label: FT.forRow, value: plan.intention ?? FT.nothing) { sheet = .why }
                    }
                    .padding(.top, 2)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 12)
            }
            VStack(spacing: 6) {
                if failed {
                    Text(verbatim: FT.startFailed).font(.footnote).foregroundStyle(UPalette.warn)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                }
                if needsFeedApps {
                    UGoldButtonV(title: FT.chooseFeeds) { onChooseApps() }
                } else {
                    UGoldButtonV(title: FT.start) { tryStart() }
                }
                Text(verbatim: pickFootnote).font(.footnote).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center)
                if let last = store.lastFocus {
                    Text(verbatim: FT.lastTime(FocusText.short(seconds: last.focused), last.felt))
                        .font(.caption).foregroundStyle(UPalette.dim.opacity(0.8))
                }
            }
            .padding(.horizontal, 20)
            .padding(.top, 8)
            .padding(.bottom, 10)
        }
    }

    private var needsFeedApps: Bool { plan.closes == .feeds && !canCloseFeeds }

    private var customMinutes: Int? {
        plan.kind == .minutes && !FocusPlan.stones.contains(plan.minutes) ? plan.minutes : nil
    }

    private var closesValue: String {
        switch plan.closes {
        case .feeds: return plan.closesText
        case .all: return plan.closesText
        case .list: return FT.listCount(UnrotFocusApps.count(myList))
        }
    }

    private var pickFootnote: String {
        switch plan.kind {
        case .open: return plan.strength == .locked ? FT.lockedTwelve : FT.runsUntilStop
        default:
            let end = Date().addingTimeInterval(plan.span).formatted(date: .omitted, time: .shortened)
            return FT.endsAt(end)
        }
    }

    private var presetsRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(store.focusPresets) { preset in
                    Button { plan = preset.plan; tryStart() } label: {
                        HStack(spacing: 10) {
                            Image(FT.art(preset.plan.intention)).resizable().scaledToFit().frame(width: 34, height: 34)
                                .accessibilityHidden(true)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(verbatim: preset.name).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                                Text(verbatim: preset.plan.summary).font(.caption).foregroundStyle(UPalette.dim).lineLimit(1)
                            }
                            Image(systemName: "play.fill").font(.caption.weight(.bold)).foregroundStyle(UPalette.onGold)
                                .frame(width: 28, height: 28).background(UPalette.goldFill, in: Circle())
                                .accessibilityHidden(true)
                        }
                        .padding(.leading, 10).padding(.trailing, 10)
                        .frame(height: 56)
                        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(UPalette.cardLine) }
                    }
                    .buttonStyle(UPressStyle())
                    .contextMenu {
                        Button(role: .destructive) { store.removeFocusPreset(preset.name) } label: {
                            Text(verbatim: "Remove")
                        }
                    }
                    .accessibilityLabel(Text(verbatim: "\(preset.name), \(preset.plan.summary). Start"))
                }
            }
            .padding(.horizontal, 20)
        }
        .padding(.horizontal, -20)
    }

    private var weekRow: some View {
        let week = store.focusWeek()
        return Button { weekBack = screen; screen = .week } label: {
            HStack(spacing: 12) {
                FocusGoalRing(part: week.goalPart, hours: week.total / 3600, size: 40, line: 5)
                VStack(alignment: .leading, spacing: 1) {
                    Text(verbatim: FT.thisWeek).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    Text(verbatim: FT.weekLine(FocusText.short(seconds: week.total))).font(.caption).foregroundStyle(UPalette.goldLight)
                }
                Spacer()
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
            }
            .padding(.horizontal, 12).frame(minHeight: 56)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
    }

    private var stones: some View {
        HStack(spacing: 10) {
            ForEach([25, 50, 90, 0], id: \.self) { value in
                let on = value == 0 ? plan.kind == .open : plan.kind == .minutes && plan.minutes == value
                VStack(spacing: 0) {
                    Text(verbatim: value == 0 ? "∞" : "\(value)").font(.uDisplay(24)).monospacedDigit()
                    Text(verbatim: value == 0 ? FT.open : FT.min).font(.caption2.weight(.semibold))
                        .foregroundStyle(on ? UPalette.onGold.opacity(0.8) : UPalette.dim)
                }
                .foregroundStyle(on ? UPalette.onGold : UPalette.ink)
                .frame(maxWidth: .infinity, minHeight: 64)
                .background {
                    if on { RoundedRectangle(cornerRadius: 18, style: .continuous).fill(UPalette.goldFill) }
                    else { RoundedRectangle(cornerRadius: 18, style: .continuous).fill(UPalette.card) }
                }
                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(on ? .clear : UPalette.cardLine) }
                .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .onTapGesture { pickStone(value) }
                .onLongPressGesture(minimumDuration: 0.5) {
                    if value != 0 { plan.kind = .minutes; plan.minutes = value }
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    sheet = .dial
                }
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: value == 0 ? "Open, no end" : "\(value) minutes"))
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
                .accessibilityAction { pickStone(value) }
            }
        }
    }

    private func pickStone(_ value: Int) {
        UISelectionFeedbackGenerator().selectionChanged()
        withAnimation(.snappy) {
            if value == 0 { plan.kind = .open } else { plan.kind = .minutes; plan.minutes = value }
        }
    }

    private var roundsSwitch: some View {
        Button {
            withAnimation(.snappy) {
                if plan.kind == .rounds { plan.kind = .minutes; plan.minutes = 25 } else { plan.kind = .rounds }
            }
        } label: {
            HStack(spacing: 10) {
                ZStack(alignment: plan.kind == .rounds ? .trailing : .leading) {
                    Capsule().fill(plan.kind == .rounds ? UPalette.gold : Color.white.opacity(0.14)).frame(width: 40, height: 24)
                    Circle().fill(plan.kind == .rounds ? UPalette.onGold : UPalette.ink).frame(width: 18, height: 18).padding(.horizontal, 3)
                }
                Text(verbatim: FT.rounds).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12).frame(minHeight: 46)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(plan.kind == .rounds ? [.isButton, .isSelected] : .isButton)
    }

    private func optionRow(art: String, label: String, value: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(art).resizable().scaledToFit().frame(width: 32, height: 32).accessibilityHidden(true)
                Text(verbatim: label).font(.body.weight(.semibold)).foregroundStyle(UPalette.ink)
                Spacer(minLength: 8)
                Text(verbatim: value).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight).lineLimit(1)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
            }
            .padding(.horizontal, 14).frame(minHeight: 54)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
    }

    private func tryStart() {
        failed = false
        if plan.closes == .feeds && !canCloseFeeds { onChooseApps(); return }
        if plan.closes == .all && !UnrotFocusApps.hasBasics { pickingBasics = true; return }
        if plan.closes == .list && UnrotFocusApps.count(myList) == 0 { pickingList = true; return }
        if reduceMotion { begin() } else { screen = .breath }
    }

    /// After the breath (or Skip): close the apps and run.
    private func begin() {
        if onStart(plan) {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            screen = .run
        } else {
            failed = true
            screen = .pick
        }
    }

    // MARK: - Sheets

    @ViewBuilder private func sheetView(_ which: PickSheet) -> some View {
        switch which {
        case .closes:
            FocusSheet(title: FT.closesTitle) {
                choice(art: FT.closesArt(.feeds), title: plan.closesTextFor(.feeds), sub: FT.closesFeedsSub, on: plan.closes == .feeds) {
                    plan.closes = .feeds; sheet = nil
                }
                choice(art: FT.closesArt(.all), title: "All but the basics", sub: FT.closesAllSub, on: plan.closes == .all) {
                    sheet = nil
                    if UnrotFocusApps.hasBasics { plan.closes = .all } else {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { pickingBasics = true }
                    }
                }
                choice(art: FT.closesArt(.list), title: "My list", sub: UnrotFocusApps.count(myList) == 0 ? FT.closesListSub : FT.listCount(UnrotFocusApps.count(myList)),
                       on: plan.closes == .list) {
                    sheet = nil
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { pickingList = true }
                }
                if plan.closes == .all || UnrotFocusApps.hasBasics {
                    Button {
                        sheet = nil
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { pickingBasics = true }
                    } label: {
                        HStack {
                            Text(verbatim: FT.basicsTitle).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                            Spacer()
                            Text(verbatim: FT.basicsCount(UnrotFocusApps.count(basics))).font(.subheadline).foregroundStyle(UPalette.goldLight)
                            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
                        }
                        .padding(.horizontal, 14).frame(minHeight: 46)
                    }
                    .buttonStyle(.plain)
                }
                Text(verbatim: FT.adultAlways).font(.footnote).foregroundStyle(UPalette.dim)
            }
        case .leave:
            FocusSheet(title: FT.leaveTitle) {
                ForEach(FocusPlan.Strength.allCases, id: \.self) { s in
                    choice(art: FT.strengthArt(s), title: FocusPlan(strength: s).strengthText,
                           sub: s == .gentle ? FT.gentleSub : s == .firm ? FT.firmSub : FT.lockedSub, on: plan.strength == s) {
                        plan.strength = s; sheet = nil
                    }
                }
                Text(verbatim: FT.lockedNote).font(.footnote).foregroundStyle(UPalette.dim)
            }
        case .why:
            FocusSheet(title: FT.whyTitle) {
                FocusPills(items: FocusPlan.intentions, picked: plan.intention) { name in
                    plan.intention = plan.intention == name ? nil : name
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { sheet = nil }
                }
                Text(verbatim: FT.whyNote).font(.footnote).foregroundStyle(UPalette.dim)
                    .frame(maxWidth: .infinity)
            }
        case .dial:
            FocusDialSheet(minutes: plan.kind == .minutes ? plan.minutes : 60) { m in
                plan.kind = .minutes
                plan.minutes = FocusPlan.exact(m)
                sheet = nil
            }
        case .emergency:
            FocusSheet(title: FT.emergency, centered: true) {
                Text(verbatim: FT.emergencyBody).font(.subheadline).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                    .fixedSize(horizontal: false, vertical: true)
                UGoldButtonV(title: FT.emergencyStart) {
                    sheet = nil
                    guard var run = store.focusRun else { return }
                    run.emergencyFrom = Date().timeIntervalSince1970
                    onChange(run)
                    reason = nil
                    screen = .emergency
                }
                ghost(FT.stayLocked) { sheet = nil }
            }
        }
    }

    private func choice(art: String, title: String, sub: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(art).resizable().scaledToFit().frame(width: 38, height: 38).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: title).font(.body.weight(.semibold)).foregroundStyle(UPalette.ink)
                    Text(verbatim: sub).font(.footnote).foregroundStyle(UPalette.dim)
                }
                Spacer()
                Circle().strokeBorder(on ? UPalette.gold : Color.white.opacity(0.25), lineWidth: on ? 6 : 1.5)
                    .frame(width: 22, height: 22)
            }
            .padding(.horizontal, 14).frame(minHeight: 62)
            .background(on ? UPalette.gold.opacity(0.10) : UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(on ? UPalette.gold : UPalette.cardLine, lineWidth: on ? 1.5 : 1)
            }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }

    // MARK: - Run

    private var runScreen: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            if let run = store.focusRun {
                runBody(run, now: context.date.timeIntervalSince1970)
            } else {
                Color.clear
            }
        }
    }

    private func runBody(_ run: FocusRun, now: TimeInterval) -> some View {
        let focused = run.focused(now)
        let rounds = run.rounds(now)
        let onBreak = run.onBreak(now)
        let breakLeft = run.breakLeft(now)
        let part: Double = onBreak ? Double(breakLeft) / FocusPlan.breakLength
            : run.plan.kind == .minutes ? min(1, run.elapsed(now) / max(1, run.end - run.start))
            : Double(focused % FocusPlan.beadLength) / Double(FocusPlan.beadLength)
        let shown = onBreak ? breakLeft : run.plan.countsUp ? focused : run.remaining(now)
        let n = run.plan.kind == .rounds ? rounds.done : FocusGrowth.beads(focused: focused)
        let beadCount = run.plan.kind == .rounds ? FocusPlan.roundCount : min(12, max(4, n + 1))
        let pulls = store.focusPulls
        let locked = run.plan.strength == .locked
        return VStack(spacing: 0) {
            topBar(back: false) { onClose() }
            Text(verbatim: runLine(run, onBreak: onBreak, round: rounds.round))
                .font(.subheadline.weight(.semibold)).foregroundStyle(onBreak ? UPalette.leaf : UPalette.dim)
                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.85)
                .padding(.horizontal, 24)
            Spacer(minLength: 8)
            ZStack {
                Circle().stroke(Color.white.opacity(0.08), lineWidth: 5)
                Circle().trim(from: 0, to: max(0.002, part))
                    .stroke(onBreak ? UPalette.leaf : UPalette.gold, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .animation(reduceMotion ? nil : .linear(duration: 1), value: part)
                FocusJar(art: FocusGrowth.jarArt(focused: focused), size: 200)
                    .saturation(onBreak ? 0.6 : 1).brightness(onBreak ? -0.08 : 0)
                    .accessibilityHidden(true)
            }
            .frame(width: 250, height: 250)
            Text(verbatim: FocusClock.text(seconds: shown))
                .font(.uDisplay(52, weight: .regular)).monospacedDigit()
                .foregroundStyle(onBreak ? UPalette.leaf : UPalette.ink)
                .lineLimit(1).minimumScaleFactor(0.6)
                .padding(.top, 14)
                .accessibilityLabel(Text(verbatim: FocusText.short(seconds: shown)))
            HStack(spacing: 7) {
                ForEach(0..<beadCount, id: \.self) { i in
                    Circle().fill(i < n ? UPalette.gold : Color.white.opacity(0.12))
                        .overlay { Circle().strokeBorder(i < n ? UPalette.goldLight.opacity(0.6) : .clear, lineWidth: 1) }
                        .frame(width: 11, height: 11)
                        .shadow(color: i < n ? UPalette.gold.opacity(0.6) : .clear, radius: 4)
                }
            }
            .padding(.top, 10)
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: run.plan.kind == .rounds ? "\(n) of 4 rounds" : "\(n) beads"))
            if onBreak { breakWays.padding(.top, 12) }
            Group {
                if pulls > 0 {
                    Text(verbatim: FT.pulls(pulls)).font(.footnote.weight(.bold)).foregroundStyle(UPalette.goldLight)
                        .padding(.horizontal, 12).padding(.vertical, 6)
                        .background(UPalette.gold.opacity(0.12), in: Capsule())
                        .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.35)) }
                } else {
                    Color.clear
                }
            }
            .frame(height: 30).padding(.top, 10)
            Spacer(minLength: 8)
            if !hinted && !locked && !onBreak { hint.padding(.bottom, 10) }
            HStack(alignment: .center, spacing: 14) {
                Color.clear.frame(width: 76, height: 1)
                FocusHoldButton(title: locked ? FT.locked : FT.holdToStop, locked: locked,
                                onTapLocked: { say(FT.lockedToast) }) {
                    hinted = true
                    leave(run)
                }
                rightTool(run, now: now, onBreak: onBreak)
            }
            if locked {
                Button { sheet = .emergency } label: {
                    Text(verbatim: FT.emergency).font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                        .underline().frame(minHeight: 40)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.bottom, locked ? 6 : 26)
        .overlay {
            if run.stillHereDue(now) && sheet == nil { stillHere(run, now: now) }
        }
        .onChange(of: run.over(now)) { over in
            guard over else { return }
            finish(run.plan.kind == .open ? .auto : .complete)
        }
        .onAppear { if run.over(now) { finish(run.plan.kind == .open ? .auto : .complete) } }
    }

    private func runLine(_ run: FocusRun, onBreak: Bool, round: Int) -> String {
        if onBreak { return FT.onBreak }
        let why = run.plan.intention
        if run.plan.kind == .rounds { return [FT.roundOf(round), why].compactMap { $0 }.joined(separator: " · ") }
        let closed = run.plan.closes == .list ? FT.closed(FT.listCount(UnrotFocusApps.count(myList)).lowercased())
            : FT.closed(run.plan.closesText)
        var parts = [closed]
        if let why { parts.append(why) }
        if run.plan.kind == .minutes {
            parts.append(FT.until(Date(timeIntervalSince1970: run.end).formatted(date: .omitted, time: .shortened)))
        }
        return parts.joined(separator: " · ")
    }

    private var breakWays: some View {
        VStack(spacing: 6) {
            FocusPills(items: FT.breakWays.map(\.0), picked: breakPick) { breakPick = $0 }
            Text(verbatim: FT.breakWays.first { $0.0 == breakPick }?.1 ?? FT.breakLook)
                .font(.footnote).foregroundStyle(UPalette.dim)
        }
        .padding(.horizontal, 24)
    }

    @ViewBuilder private func rightTool(_ run: FocusRun, now: TimeInterval, onBreak: Bool) -> some View {
        if run.onOwnBreak(now) {
            tool("obj_sun", FT.back) { var r = run; r.endBreak(Date().timeIntervalSince1970); onChange(r) }
        } else if run.plan.takesBreaks && !onBreak {
            tool("obj_moon", FT.breakTool) {
                var r = run
                r.takeBreak(Date().timeIntervalSince1970)
                breakPick = nil
                onChange(r)
            }
        } else if run.plan.addsFive {
            tool("obj_hourglass", FT.plusFive) {
                var r = run
                r.addFive()
                onChange(r)
                say(FT.fiveMore)
            }
        } else {
            Color.clear.frame(width: 76, height: 1)
        }
    }

    private func tool(_ art: String, _ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 3) {
                Image(art).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                Text(verbatim: title).font(.caption.weight(.semibold)).foregroundStyle(UPalette.dim)
            }
            .frame(width: 76, height: 64)
        }
        .buttonStyle(UPressStyle())
    }

    private var hint: some View {
        Button { hinted = true } label: {
            HStack(spacing: 10) {
                Image("obj_hand").resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    Text(verbatim: FT.hintTitle).font(.footnote.weight(.bold)).foregroundStyle(UPalette.ink)
                    Text(verbatim: FT.hintBody).font(.caption).foregroundStyle(UPalette.dim)
                }
            }
            .padding(.horizontal, 14).padding(.vertical, 8)
            .background(Color(white: 0.14), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(UPalette.gold.opacity(0.3)) }
        }
        .buttonStyle(.plain)
    }

    private func stillHere(_ run: FocusRun, now: TimeInterval) -> some View {
        let left = max(1, Int((run.end - now) / 60))
        return ZStack(alignment: .bottom) {
            Color.black.opacity(0.55).ignoresSafeArea()
            VStack(spacing: 12) {
                Capsule().fill(Color.white.opacity(0.25)).frame(width: 36, height: 5)
                Text(verbatim: FT.stillTitle).font(.uDisplay(28)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                Text(verbatim: FT.stillBody(FocusText.short(seconds: run.focused(now)), left))
                    .font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                UGoldButtonV(title: FT.stillYes) {
                    var r = run
                    r.stillHere()
                    onChange(r)
                }
                .padding(.top, 4)
                ghost(FT.endHere) { finish(.early) }
            }
            .padding(.horizontal, 22).padding(.top, 10).padding(.bottom, 26)
            .frame(maxWidth: .infinity)
            .background(Color(red: 0.090, green: 0.075, blue: 0.051), in: FocusTopCorners(radius: 28))
            .ignoresSafeArea(edges: .bottom)
        }
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }

    private func leave(_ run: FocusRun) {
        switch run.plan.strength {
        case .gentle: finish(.early)
        case .firm:
            firmFrom = Date()
            reason = nil
            screen = .firm
        case .locked: say(FT.lockedToast)
        }
    }

    private func finish(_ ending: FocusLogEntry.Ending) {
        guard let entry = onFinish(ending) else { return }
        note = ""
        felt = nil
        UINotificationFeedbackGenerator().notificationOccurred(ending == .early ? .warning : .success)
        screen = .end(entry)
    }

    // MARK: - Firm wait and the emergency wait

    private func waitScreen(emergency: Bool) -> some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let now = context.date.timeIntervalSince1970
            let total = emergency ? FocusPlan.emergencyWait : FocusPlan.firmWait
            let left = emergency ? (store.focusRun?.emergencyLeft(now) ?? 0)
                : max(0, FocusPlan.firmWait - Int(context.date.timeIntervalSince(firmFrom)))
            let leftText = emergency ? FocusClock.text(seconds: left) : "\(left) s"
            VStack(spacing: 0) {
                topBar(back: false) { onClose() }
                Text(verbatim: emergency ? FT.emergency : FT.firm).font(.footnote.weight(.bold)).foregroundStyle(UPalette.gold)
                    .textCase(.uppercase).tracking(1.2)
                Text(verbatim: emergency ? FT.emergencyTitle : FT.firmTitle).font(.uDisplay(26)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).padding(.top, 6).padding(.horizontal, 24)
                    .accessibilityAddTraits(.isHeader)
                ZStack {
                    Circle().stroke(Color.white.opacity(0.08), lineWidth: 8)
                    Circle().trim(from: 0, to: Double(left) / Double(total))
                        .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .animation(reduceMotion ? nil : .linear(duration: 1), value: left)
                    Text(verbatim: emergency ? FocusClock.text(seconds: left) : "\(left)")
                        .font(.uDisplay(emergency ? 36 : 48, weight: .regular)).monospacedDigit().foregroundStyle(UPalette.ink)
                }
                .frame(width: 170, height: 170)
                .padding(.top, 26)
                Text(verbatim: FT.whyNow).font(.subheadline).foregroundStyle(UPalette.dim).padding(.top, 22)
                FocusPills(items: FT.reasons, picked: reason) { reason = $0 }
                    .padding(.top, 8).padding(.horizontal, 20)
                Spacer()
                UGoldButtonV(title: FT.stayInstead) {
                    if emergency, var run = store.focusRun { run.emergencyFrom = 0; onChange(run) }
                    screen = .run
                }
                .padding(.horizontal, 20)
                Button { if left == 0 { finish(.early) } } label: {
                    Text(verbatim: left == 0 ? FT.stopNow : FT.stopIn(leftText))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(left == 0 ? UPalette.ink : UPalette.dim.opacity(0.6))
                        .frame(maxWidth: .infinity, minHeight: 48)
                }
                .buttonStyle(.plain)
                .disabled(left > 0)
                .padding(.bottom, 10)
            }
        }
    }

    // MARK: - End

    private func endScreen(_ entry: FocusLogEntry) -> some View {
        let week = store.focusWeek()
        let eyebrow = entry.ending == .auto ? FT.byItself : entry.ending == .early ? FT.stopped : FT.complete
        let name = entry.intention ?? FocusPresets.name(for: FocusPlan())
        let left = week.total >= FocusWeek.goal ? nil : FocusText.short(seconds: FocusWeek.goal - week.total)
        return VStack(spacing: 0) {
            ScrollView(showsIndicators: false) {
                VStack(spacing: 12) {
                    Text(verbatim: [eyebrow, entry.intention].compactMap { $0 }.joined(separator: " · "))
                        .font(.footnote.weight(.bold)).foregroundStyle(UPalette.gold)
                        .textCase(.uppercase).tracking(1.1).padding(.top, 36)
                    Text(verbatim: FT.givenBack(FocusText.short(seconds: entry.focused)))
                        .font(.uDisplay(32)).foregroundStyle(UPalette.ink).multilineTextAlignment(.center)
                        .accessibilityAddTraits(.isHeader)
                    HStack(spacing: 18) {
                        FocusJar(art: FocusGrowth.jarArt(focused: entry.focused), size: 130)
                        FocusGoalRing(part: week.goalPart, hours: week.total / 3600, size: 80, line: 9)
                    }
                    Text(verbatim: FT.weekAfter(FocusText.short(seconds: entry.focused), left))
                        .font(.footnote).foregroundStyle(UPalette.dim)
                    HStack(spacing: 8) {
                        stat(FocusText.hoursMinutes(seconds: entry.focused), FT.focused)
                        stat("\(entry.pulls)", FT.pullsHeld)
                        stat("\(entry.marks)", entry.rounds ? FT.roundsWord : FT.beads)
                    }
                    .padding(.top, 4)
                    TextField(text: $note, prompt: Text(verbatim: FT.notePrompt).foregroundColor(UPalette.dim)) {
                        Text(verbatim: FT.notePrompt)
                    }
                    .font(.body).foregroundStyle(UPalette.ink)
                    .padding(.horizontal, 14).frame(minHeight: 50)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay { RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(UPalette.cardLine) }
                    .submitLabel(.done)
                    .onChange(of: note) { value in
                        if value.count > 60 { note = String(value.prefix(60)) }
                        store.noteFocus(at: entry.at, note: note)
                    }
                    FocusPills(items: FT.felt, picked: felt) { value in
                        felt = value
                        store.noteFocus(at: entry.at, felt: value)
                    }
                }
                .padding(.horizontal, 20)
            }
            .scrollDismissesKeyboard(.interactively)
            VStack(spacing: 4) {
                UGoldButtonV(title: FT.saveAs(name)) {
                    var plan = store.focusLastPlan
                    if plan.intention == nil { plan.intention = entry.intention }
                    say(store.saveFocusPreset(plan) ? FT.saved : FT.already(name))
                }
                ghost(FT.backToday) { onClose() }
            }
            .padding(.horizontal, 20).padding(.bottom, 8)
        }
    }

    private func stat(_ value: String, _ label: String) -> some View {
        VStack(spacing: 2) {
            Text(verbatim: value).font(.uDisplay(22)).monospacedDigit().foregroundStyle(UPalette.ink)
            Text(verbatim: label).font(.caption).foregroundStyle(UPalette.dim)
        }
        .frame(maxWidth: .infinity, minHeight: 62)
        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    // MARK: - Week

    private var weekScreen: some View {
        let week = store.focusWeek()
        let tallest = max(3600, week.days.map(\.seconds).max() ?? 0)
        return VStack(spacing: 0) {
            topBar(back: true, title: FT.thisWeek) { screen = weekBack == .week ? .pick : weekBack }
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 14) {
                    Text(verbatim: FT.weekSub(FocusText.short(seconds: week.total), week.sessions.count))
                        .font(.subheadline).foregroundStyle(UPalette.dim)
                        .frame(maxWidth: .infinity)
                    HStack(alignment: .bottom, spacing: 10) {
                        ForEach(Array(week.days.enumerated()), id: \.offset) { _, day in
                            VStack(spacing: 6) {
                                RoundedRectangle(cornerRadius: 6, style: .continuous)
                                    .fill(day.today ? AnyShapeStyle(UPalette.goldFill) : AnyShapeStyle(UPalette.gold.opacity(day.seconds > 0 ? 0.55 : 0.12)))
                                    .frame(height: max(6, 110 * CGFloat(day.seconds) / CGFloat(tallest)))
                                Text(verbatim: day.letter).font(.caption.weight(day.today ? .bold : .regular))
                                    .foregroundStyle(day.today ? UPalette.goldLight : UPalette.dim)
                            }
                            .frame(maxWidth: .infinity)
                            .accessibilityElement()
                            .accessibilityLabel(Text(verbatim: "\(day.letter): \(FocusText.short(seconds: day.seconds))"))
                        }
                    }
                    .frame(height: 140, alignment: .bottom)
                    .padding(14)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                    if week.sessions.isEmpty {
                        Text(verbatim: FT.noSessions).font(.subheadline).foregroundStyle(UPalette.dim)
                    }
                    VStack(spacing: 0) {
                        ForEach(week.sessions) { s in
                            sessionRow(s)
                            if s.id != week.sessions.last?.id { Divider().overlay(Color.white.opacity(0.06)) }
                        }
                    }
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                }
                .padding(.horizontal, 20).padding(.bottom, 12)
            }
            HStack(spacing: 14) {
                FocusGoalRing(part: week.goalPart, hours: week.total / 3600, size: 58, line: 7)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: FT.weekGoal).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    Text(verbatim: week.total >= FocusWeek.goal ? FT.reached : FT.toGo(FocusText.short(seconds: FocusWeek.goal - week.total)))
                        .font(.footnote).foregroundStyle(UPalette.goldLight)
                }
                Spacer()
            }
            .padding(14)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
            .padding(.horizontal, 20).padding(.bottom, 10)
        }
    }

    private func sessionRow(_ s: FocusLogEntry) -> some View {
        let day = UnrotFormat.date(fromKey: s.day).map { FT.dayNames[(Calendar.current.component(.weekday, from: $0) - 1) % 7] } ?? s.day
        return HStack(spacing: 12) {
            Image(FT.art(s.intention)).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: s.intention ?? FT.title).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                Text(verbatim: s.note.isEmpty ? day : "\u{201C}\(s.note)\u{201D}").font(.caption).foregroundStyle(UPalette.dim)
                    .lineLimit(1)
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 2) {
                Text(verbatim: FocusText.short(seconds: s.focused)).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                Text(verbatim: s.kind).font(.caption).foregroundStyle(UPalette.dim)
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .accessibilityElement(children: .combine)
    }

    // MARK: - Pieces

    private func topBar(back: Bool, title: String? = nil, action: @escaping () -> Void) -> some View {
        ZStack {
            if let title {
                Text(verbatim: title).font(.uDisplay(26)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
            }
            HStack {
            Button(action: action) {
                Image(systemName: back ? FT.backSymbol : FT.hideSymbol).font(.subheadline.weight(.bold))
                    .foregroundStyle(UPalette.ink)
                    .frame(width: 40, height: 40).background(Color.white.opacity(0.10), in: Circle())
            }
            .accessibilityLabel(Text(verbatim: back ? FT.back : FT.hide))
            Spacer()
            }
        }
        .padding(.horizontal, 16).padding(.top, 6).padding(.bottom, 4)
    }

    private func ghost(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(verbatim: title).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity, minHeight: 46)
        }
        .buttonStyle(.plain)
    }
}

private extension FocusPlan {
    func closesTextFor(_ c: Closes) -> String {
        var p = self
        p.closes = c
        return p.closesText
    }
}

/// The gold button with plain (unlocalized) words.
struct UGoldButtonV: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(verbatim: title).font(.headline.weight(.heavy)).foregroundStyle(UPalette.onGold)
                .lineLimit(1).minimumScaleFactor(0.8)
                .padding(.horizontal, 24).padding(.vertical, 14)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(UPalette.goldFill, in: Capsule())
                .shadow(color: UPalette.gold.opacity(0.4), radius: 12, y: 5)
        }
        .buttonStyle(UPressStyle())
    }
}

/// A row of choice chips that wraps.
struct FocusPills: View {
    let items: [String]
    let picked: String?
    let onPick: (String) -> Void

    var body: some View {
        FocusFlow(spacing: 8) {
            ForEach(items, id: \.self) { item in
                let on = picked == item
                Button { UISelectionFeedbackGenerator().selectionChanged(); onPick(item) } label: {
                    Text(verbatim: item).font(.subheadline.weight(.semibold))
                        .foregroundStyle(on ? UPalette.onGold : UPalette.ink)
                        .padding(.horizontal, 16).frame(minHeight: 40)
                        .background {
                            if on { Capsule().fill(UPalette.goldFill) } else { Capsule().fill(UPalette.card) }
                        }
                        .overlay { Capsule().strokeBorder(on ? .clear : UPalette.cardLine) }
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
        }
    }
}

/// Lines of chips, centred.
struct FocusFlow: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = rows(width: proposal.width ?? .infinity, subviews)
        let height = rows.reduce(0) { $0 + $1.height } + spacing * CGFloat(max(0, rows.count - 1))
        return CGSize(width: proposal.width ?? rows.map(\.width).max() ?? 0, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in rows(width: bounds.width, subviews) {
            var x = bounds.minX + (bounds.width - row.width) / 2
            for i in row.items {
                let size = subviews[i].sizeThatFits(.unspecified)
                subviews[i].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
            y += row.height + spacing
        }
    }

    private struct Row { var items: [Int] = []; var width: CGFloat = 0; var height: CGFloat = 0 }

    private func rows(width: CGFloat, _ subviews: Subviews) -> [Row] {
        var rows: [Row] = [Row()]
        for (i, view) in subviews.enumerated() {
            let size = view.sizeThatFits(.unspecified)
            let extra = rows[rows.count - 1].items.isEmpty ? size.width : size.width + spacing
            if rows[rows.count - 1].width + extra > width && !rows[rows.count - 1].items.isEmpty {
                rows.append(Row())
            }
            let first = rows[rows.count - 1].items.isEmpty
            rows[rows.count - 1].items.append(i)
            rows[rows.count - 1].width += first ? size.width : size.width + spacing
            rows[rows.count - 1].height = max(rows[rows.count - 1].height, size.height)
        }
        return rows
    }
}

/// A Focus sheet: dark surface, one title, the choices.
struct FocusSheet<Content: View>: View {
    let title: String
    var centered = false
    @ViewBuilder var content: Content

    var body: some View {
        ZStack {
            Color(red: 0.090, green: 0.075, blue: 0.051).ignoresSafeArea()
            ScrollView {
                VStack(alignment: centered ? .center : .leading, spacing: 10) {
                    Text(verbatim: title).font(.uDisplay(24)).foregroundStyle(UPalette.ink)
                        .frame(maxWidth: .infinity, alignment: centered ? .center : .leading)
                        .padding(.bottom, 4)
                        .accessibilityAddTraits(.isHeader)
                    content
                }
                .padding(20).padding(.top, 8)
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
    }
}

/// The exact length: a ring and the minutes, −5 / slider / +5.
struct FocusDialSheet: View {
    @State var minutes: Int
    let onUse: (Int) -> Void

    var body: some View {
        FocusSheet(title: FT.exactTitle, centered: true) {
            ZStack {
                Circle().stroke(Color.white.opacity(0.08), lineWidth: 10)
                Circle().trim(from: 0, to: Double(minutes - 5) / 235)
                    .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                VStack(spacing: 0) {
                    Text(verbatim: "\(minutes)").font(.uDisplay(46)).monospacedDigit().foregroundStyle(UPalette.ink)
                        .contentTransition(.numericText())
                    Text(verbatim: FT.min).font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
            .frame(width: 150, height: 150)
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: "\(minutes) minutes"))
            .accessibilityAdjustableAction { d in
                switch d {
                case .increment: step(5)
                case .decrement: step(-5)
                @unknown default: break
                }
            }
            HStack(spacing: 12) {
                stepButton(-5)
                Slider(value: Binding(get: { Double(minutes) }, set: { minutes = FocusPlan.exact(Int($0)) }), in: 5...240, step: 5)
                    .tint(UPalette.gold)
                stepButton(5)
            }
            UGoldButtonV(title: FT.use(minutes)) { onUse(minutes) }.padding(.top, 6)
        }
    }

    private func step(_ d: Int) {
        withAnimation(.snappy) { minutes = FocusPlan.exact(minutes + d) }
        UISelectionFeedbackGenerator().selectionChanged()
    }

    private func stepButton(_ d: Int) -> some View {
        Button { step(d) } label: {
            Text(verbatim: d < 0 ? "−5" : "+5").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                .frame(width: 48, height: 48).background(UPalette.card, in: Circle())
                .overlay { Circle().strokeBorder(UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: d < 0 ? "5 minutes less" : "5 minutes more"))
    }
}

/// One breath before the ring starts: Breathe's gold flower, 3 s in, 1 s hold, 6 s out, the ring filling.
struct FocusBreathStep: View {
    let reduceMotion: Bool
    let onDone: () -> Void
    @State private var start = Date()
    @State private var done = false

    static let inhale: TimeInterval = 3
    static let hold: TimeInterval = 1
    static let exhale: TimeInterval = 6

    var body: some View {
        let total = Self.inhale + Self.hold + Self.exhale
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: false)) { context in
            let t = context.date.timeIntervalSince(start)
            let (word, open) = phase(t)
            VStack(spacing: 0) {
                Spacer().frame(height: 60)
                Text(verbatim: word).font(.uDisplay(34)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.updatesFrequently)
                ZStack {
                    Circle().stroke(Color.white.opacity(0.08), lineWidth: 4)
                    Circle().trim(from: 0, to: min(1, t / total))
                        .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    UBreathFlower(open: reduceMotion ? 0.84 : open).padding(24)
                }
                .frame(width: 260, height: 260)
                .padding(.top, 30)
                .accessibilityHidden(true)
                Text(verbatim: FT.oneBreath).font(.subheadline).foregroundStyle(UPalette.dim).padding(.top, 20)
                Spacer()
                Button { finish() } label: {
                    Text(verbatim: FT.skip).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                        .frame(maxWidth: .infinity, minHeight: 48)
                }
                .buttonStyle(.plain)
                .padding(.bottom, 14)
            }
            .onChange(of: t >= total) { over in if over { finish() } }
        }
        .onAppear { start = Date() }
    }

    private func phase(_ t: TimeInterval) -> (String, Double) {
        if t < Self.inhale { return (FT.breatheIn, 0.85 * ease(t / Self.inhale)) }
        if t < Self.inhale + Self.hold { return (FT.hold, 0.85 + 0.15 * ease((t - Self.inhale) / Self.hold)) }
        return (FT.breatheOut, 1 - ease((t - Self.inhale - Self.hold) / Self.exhale))
    }

    private func ease(_ x: Double) -> Double { 0.5 - 0.5 * cos(Double.pi * min(1, max(0, x))) }

    private func finish() {
        guard !done else { return }
        done = true
        onDone()
    }
}

/// The painted jar, its dark square faded into the room.
struct FocusJar: View {
    let art: String
    let size: CGFloat

    var body: some View {
        Image(art).resizable().scaledToFit()
            .frame(width: size, height: size)
            .mask(RadialGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.5),
                                         .init(color: .clear, location: 1)],
                                 center: .center, startRadius: 0, endRadius: size / 2))
            .accessibilityHidden(true)
    }
}

/// The week ring: hours of 10, gold filling.
struct FocusGoalRing: View {
    let part: Double
    let hours: Int
    var size: CGFloat = 58
    var line: CGFloat = 7

    var body: some View {
        ZStack {
            Circle().stroke(Color.white.opacity(0.09), lineWidth: line)
            Circle().trim(from: 0, to: max(0.001, part))
                .stroke(UPalette.gold, style: StrokeStyle(lineWidth: line, lineCap: .round))
                .rotationEffect(.degrees(-90))
            HStack(alignment: .firstTextBaseline, spacing: 1) {
                Text(verbatim: "\(hours)").font(.uDisplay(size * 0.34)).foregroundStyle(UPalette.ink)
                Text(verbatim: "h").font(.system(size: size * 0.18, weight: .semibold)).foregroundStyle(UPalette.dim)
            }
        }
        .frame(width: size, height: size)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: "\(hours) of 10 hours this week"))
    }
}

/// Stop by holding for a full second; Locked shows "Locked" and only answers with a line.
struct FocusHoldButton: View {
    let title: String
    let locked: Bool
    let onTapLocked: () -> Void
    let action: () -> Void
    @State private var holding = false

    var body: some View {
        Text(verbatim: title).font(.subheadline.weight(.bold))
            .foregroundStyle(locked ? UPalette.dim : UPalette.ink)
            .frame(width: 150, height: 56)
            .background(UPalette.toolFill, in: Capsule())
            .overlay {
                GeometryReader { geo in
                    Capsule().fill(UPalette.gold.opacity(0.28))
                        .frame(width: holding ? geo.size.width : 0)
                        .animation(holding ? .linear(duration: 1) : .easeOut(duration: 0.2), value: holding)
                }
                .clipShape(Capsule())
                .allowsHitTesting(false)
            }
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.12), lineWidth: 1) }
            .overlay(alignment: .leading) {
                if locked {
                    Image("obj_lock").resizable().scaledToFit().frame(width: 24, height: 24).padding(.leading, 14)
                        .accessibilityHidden(true)
                }
            }
            .contentShape(Capsule())
            .onTapGesture { if locked { onTapLocked() } }
            .onLongPressGesture(minimumDuration: 1, perform: {
                holding = false
                if locked { onTapLocked(); return }
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                action()
            }, onPressingChanged: { pressing in holding = pressing && !locked })
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: title))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { if locked { onTapLocked() } else { action() } }
    }
}

/// Dark ground with the lamp's warm glow; green-tinted on a break.
struct FocusBackdrop: View {
    let rest: Bool

    var body: some View {
        ZStack {
            UPalette.base
            RadialGradient(colors: [rest ? Color(red: 0.12, green: 0.2, blue: 0.15) : Color(red: 0.30, green: 0.21, blue: 0.06),
                                    Color(red: 0.08, green: 0.06, blue: 0.03), .clear],
                           center: UnitPoint(x: 0.5, y: 0.36), startRadius: 0, endRadius: 460)
                .opacity(0.9)
        }
        .ignoresSafeArea()
    }
}

/// A bottom sheet's top corners only.
struct FocusTopCorners: Shape {
    var radius: CGFloat

    func path(in rect: CGRect) -> Path {
        Path(UIBezierPath(roundedRect: rect, byRoundingCorners: [.topLeft, .topRight],
                          cornerRadii: CGSize(width: radius, height: radius)).cgPath)
    }
}
