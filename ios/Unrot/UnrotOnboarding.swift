import FamilyControls
import SwiftUI
import UserNotifications

/*
 * The general edition's setup, third pass (setup v3, 3 Dec): Android's UnrotOnboarding.kt, page by
 * page, adapted to what an iPhone really does (see the "iPhone" notes in UnrotSetup3Text.swift).
 *
 *  - The flow owns every answer (`S3SetupModel`) and passes it into the page views, which live in
 *    UnrotSetup3PagesA/B/C.swift and only draw. Words: UnrotSetup3Text.swift. Kit: UnrotSetup3Kit.swift.
 *  - Four parts in a quiet top bar (no chapter cards since 11 Dec), the red room for the cost, and one
 *    living background behind every page (`S3Living`).
 *  - The short way: Hello "Short setup" -> switches -> apps -> test -> done.
 *
 * Debug launch arguments (Debug builds only; combine with `-unrot-fresh` or `-unrot-demo onboarding`):
 *   -unrot-ob-step <name or index>  open straight on a step, by its name (`hello`, `cost`, `try`, `firstDay` ...)
 *                                   or its index in `Step.allCases`
 *   -unrot-ob-sub N                 the inner page of Cost (0 to 3) or Tricks (0 to 3)
 *   -unrot-ob-picked                pre-fill believable answers: Sam; adult content and feeds; a few tries;
 *                                   late at night; asleep by 23:00; tired; read; a breath first
 *   -unrot-ob-quick                 take the short way (with -unrot-ob-step switches/apps/test/done)
 *   -unrot-ob-plus                  open the Plus offer
 */

/// The one rule for every app the person picks (iPhone has one rule for the group).
enum S3Rule: String, CaseIterable {
    case pause, limit, quiet, closed

    var mode: AppUsageConfiguration.Mode {
        switch self {
        case .pause: return .pause
        case .limit: return .dailyBudget
        case .quiet: return .quietHours
        case .closed: return .always
        }
    }
}

/// One answer the plan names, with the rule it set ("Asleep by 23:00" -> "Quiet 22:30–07:00").
struct S3PlanAnswer: Hashable {
    /// A brass object (obj_*), or nil for the 18+ coin.
    var art: String?
    var said: String
    var rule: String
}

/// The plan's rows that lead back to a page.
enum S3PlanEdit { case switches, firm, quiet, instead, note }

/// Everything the setup asks and sets, until it is saved. Page views get these as values and bindings.
@MainActor
final class S3SetupModel: ObservableObject {
    // Opening
    @Published var seedPlanted = false
    // About you
    @Published var name = ""
    @Published var goals: [String] = []
    @Published var tried = ""
    @Published var whens: [String] = []
    @Published var bed = 23 * 60
    @Published var wake = 7 * 60
    @Published var sleepSet = false
    @Published var feel: [String] = []
    @Published var feelOwn = ""
    @Published var instead: [String] = []
    @Published var insteadOwn = ""
    /// One brass object key (`S3T.ownIcons`) per own "instead" entry, in order.
    @Published var insteadIcons: [String] = []
    /// The starting point: a guess only (iPhone cannot read usage), 60 to 480 minutes.
    @Published var guessMinutes = 180
    @Published var guessSet = false
    // Inner pages
    @Published var costAt = 0
    @Published var trickAt = 0
    // The plan
    @Published var selection = FamilyActivitySelection()
    /// The rule the person picked; nil until they pick one (the suggestion is used then).
    @Published var rule: S3Rule?
    @Published var limitMinutes = 60
    @Published var quietStart = 22 * 60
    @Published var quietEnd = 7 * 60
    @Published var quietTouched = false
    @Published var note = ""
    /// "Save my note" was pressed: the page shows the note as its notebook before going on.
    @Published var noteSaved = false
    @Published var notificationsOn = false
    @Published var notifyGoing = false
    /// "Make it live": 0 waiting, 1 turning the rows on one by one, 2 live; and how many rows are lit.
    @Published var liveStage = 0
    @Published var liveLit = 0
    @Published var ruleTried = false
    @Published var ruleSaved = true
    // The end
    @Published var pledged = false
    @Published var seedKind = "oak"
    @Published var dayEnd = 0
    @Published var dayEndTouched = false
    @Published var eveningMode = 1
    @Published var testStarted = false
    // The reply line
    @Published var reactText = ""
    @Published var reactNonce = 0

    func react(_ text: String?) {
        guard let text else { return }
        reactText = text
        reactNonce += 1
    }

    func toggle(_ list: inout [String], _ key: String) {
        if let i = list.firstIndex(of: key) { list.remove(at: i) } else { list.append(key) }
    }

    /// Apps, categories and sites picked in Apple's picker.
    var picked: Int { selection.applicationTokens.count + selection.categoryTokens.count + selection.webDomainTokens.count }
    var appsPicked: Int { selection.applicationTokens.count }

    /// One suggestion from the answers: tried many times -> closed; nights -> quiet hours; otherwise a breath first.
    var suggestedRule: S3Rule {
        if tried == "many" { return .closed }
        if whens.contains("night") || goals.contains("sleep") { return .quiet }
        return .pause
    }
    var chosenRule: S3Rule { rule ?? suggestedRule }

    /// Quiet hours from the answers, until the person sets them (Android's suggestQuiet).
    func suggestQuiet() {
        guard !quietTouched else { return }
        let start = goals.contains("sleep") || whens.contains("night") ? 23 * 60 : (whens.contains("morning") ? 6 * 60 : 22 * 60)
        let end = whens.contains("morning") && !whens.contains("night") ? 9 * 60 : 7 * 60
        quietStart = start; quietEnd = end
    }

    /// The person's own "instead" entries.
    var ownInstead: [String] {
        insteadOwn.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
    }

    /// What is saved: the answers in Android's keys, with the older keys the rest of the app reads.
    func answers() -> UnrotStore.Answers {
        var a = UnrotStore.Answers()
        a.name = name.trimmingCharacters(in: .whitespacesAndNewlines)
        a.goals = goals
        a.lessOf = UnrotStore.Answers.lessOf(goals: goals)
        a.tried = tried
        a.whenPicks = whens
        a.when = UnrotStore.Answers.reminderSlots(for: whens)
        a.bedMinutes = bed; a.wakeMinutes = wake; a.sleepSet = sleepSet
        a.feel = feel
        a.feelOwn = feelOwn.trimmingCharacters(in: .whitespacesAndNewlines)
        a.instead = instead
        a.insteadOwn = insteadOwn.trimmingCharacters(in: .whitespacesAndNewlines)
        a.beforeMinutes = guessMinutes
        a.reason = note.trimmingCharacters(in: .whitespacesAndNewlines)
        if picked > 0 {
            a.firm = chosenRule.rawValue
            if chosenRule == .quiet { a.quietStart = quietStart; a.quietEnd = quietEnd }
        }
        return a
    }

    /// `-unrot-ob-picked`: a believable set of answers for screenshots.
    func fillForScreenshots() {
        seedPlanted = true
        name = "Sam"
        goals = ["adult", "less"]
        tried = "few"
        whens = ["night"]
        bed = 23 * 60; wake = 7 * 60; sleepSet = true
        quietStart = 22 * 60 + 30; quietEnd = 7 * 60; quietTouched = true
        feel = ["tired"]
        instead = ["read"]
        guessMinutes = 225; guessSet = true
        rule = .pause
        note = lang("Read 10 pages instead. You’ll sleep better.", de: "Lies stattdessen 10 Seiten. Du schläfst besser.")
        pledged = false
    }
}

struct UnrotOnboarding: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController

    /// Android's order (prototype v120), adapted: no usage page, no per-app sort, one "How firm" page,
    /// quiet hours only when the rule is quiet hours.
    enum Step: Int, CaseIterable {
        case hello, sees, plant, grown
        case name, goals, tried, when, sleep, feel, instead, answers, start
        case year, cost, tricks, hard, unlure
        case switches, solve, glass, wave
        case demo0, demo1, demo2, lives, expect
        case apps, firm, tryIt, quiet, note, notify, plan, hold, done, unlured, firstDay
        /// Only on the short way: one real test before the first tree.
        case test

        /// The name `-unrot-ob-step` takes.
        var name: String { self == .tryIt ? "try" : "\(self)" }

        /// The part of the story, 0 to 4.
        var part: Int {
            switch self {
            case .hello, .sees, .plant, .grown, .name, .goals, .tried, .when, .sleep, .feel, .instead, .answers, .start: return 0
            case .year, .cost, .tricks, .hard, .unlure: return 1
            case .switches, .solve, .glass, .wave: return 2
            case .demo0, .demo1, .demo2, .lives, .expect: return 3
            default: return 4
            }
        }

        /// The opening pages stand outside the five parts: no bar, no chapter.
        var opening: Bool { [.hello, .sees, .plant, .grown].contains(self) }

        /// Pages kept for debug deep links but omitted from the guided flow on 10 Dec: repeated
        /// teaching, recaps and films now give way to the real switches, rule and first tree.
        static let retired: Set<Step> = [
            .sees, .grown, .tried, .feel, .answers, .cost, .tricks, .hard,
            .solve, .glass, .wave, .demo0, .demo1, .demo2, .lives, .expect,
            // Today shows the same first-day steps for the first three days (11 Dec).
            .firstDay
        ]

        /// The bar part, 0 to 3, on the guided route (11 Dec): about you, the cost, protection, your plan.
        /// Only parts that have pages: an empty segment would never fill. `part` still sets the light.
        var barPart: Int {
            if self == .unlure { return 2 }
            return min(part, 3)
        }
    }

    @StateObject private var model = S3SetupModel()
    @State private var step: Step = Self.debugStep ?? .hello
    @State private var quick = Self.debugQuick
    @State private var forward = true
    @State private var plusOffer = Self.debugPlus
    /// The ending was left once (its button or its own timer): the offer opens only once.
    @State private var leaving = false
    @State private var why = false
    @State private var saveFailed = false
    @State private var requestingScreenTime = false
    @State private var transitionID = UUID()
    @State private var lastMove: TimeInterval = -.infinity
    /// On the Unlure page, once "Un" cuts the hook: the red room gives way to morning light.
    @State private var unlureCut = false
    @State private var started = false
    @ObservedObject private var safariExtension = UnrotSafariExtension.shared
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    // MARK: - Debug launch arguments

    private static func argument(_ name: String) -> String? {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: name), args.indices.contains(i + 1) { return args[i + 1] }
        #endif
        return nil
    }
    private static func flag(_ name: String) -> Bool {
        #if DEBUG
        return ProcessInfo.processInfo.arguments.contains(name)
        #else
        return false
        #endif
    }
    private static var debugStep: Step? {
        guard let value = argument("-unrot-ob-step") else { return nil }
        if let n = Int(value) { return Step.allCases.indices.contains(n) ? Step.allCases[n] : nil }
        return Step.allCases.first { $0.name.lowercased() == value.lowercased() }
    }
    private static var debugSub: Int? { argument("-unrot-ob-sub").flatMap(Int.init).map { max(0, min(3, $0)) } }
    private static var debugPlus: Bool { flag("-unrot-ob-plus") }
    private static var debugQuick: Bool { flag("-unrot-ob-quick") }

    // MARK: - Body

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            // One living background for the whole setup, so it never restarts between pages.
            S3Living(part: freed ? 2 : step.part, step: step.rawValue, forward: forward)
                .ignoresSafeArea()
                .allowsHitTesting(false)
                .accessibilityHidden(true)
            Group {
                wash.ignoresSafeArea().allowsHitTesting(false).accessibilityHidden(true)
                VStack(spacing: 0) {
                    topBar
                    ZStack(alignment: .bottom) {
                        page(step)
                            .id(step)
                            .transition(pageTransition)
                        if !model.reactText.isEmpty {
                            S3ReplyPill(text: model.reactText, nonce: model.reactNonce).padding(.bottom, 12)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    footer
                }
                .transition(.opacity)
            }
        }
        .preferredColorScheme(.dark)
        // Setup pages are composed for the screen: text follows the person's size up to the largest standard size,
        // not the accessibility sizes, where tiles, buttons and the dial outgrew the page (checked 4 Dec).
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .alert(Text(verbatim: S3T.saveFailedTitle), isPresented: $saveFailed) {
            Button { retrySave() } label: { Text(verbatim: S3T.saveRetry) }
            Button { go(.done) } label: { Text(verbatim: S3T.saveLater) }
            Button(role: .cancel) {} label: { Text(verbatim: S3T.saveEdit) }
        } message: { Text(verbatim: S3T.notSaved) }
        .sheet(isPresented: $why) { whySheet }
        .fullScreenCover(isPresented: $plusOffer) {
            // The hard paywall is setup's last page (owner, 10 Dec): no Basic afterwards.
            UnrotPlusOffer(minutesADay: model.guessMinutes, hard: UnrotPlusStore.selling) { plusOffer = false; finish() }
        }
        .task {
            guard !started else { return }
            started = true
            model.dayEnd = store.dayEndHour
            model.eveningMode = store.eveningMode > 0 ? store.eveningMode : 1
            if let saved = usage.configuration { model.selection = saved.selection }
            if Self.flag("-unrot-ob-picked") { model.fillForScreenshots() }
            if let sub = Self.debugSub { model.costAt = sub; model.trickAt = sub }
            let settings = await UNUserNotificationCenter.current().notificationSettings()
            model.notificationsOn = settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional
        }
        .onAppear { safariExtension.refresh() }
        .onChange(of: step) { _ in unlureCut = false }
    }

    /// The Unlure page after the cut: no longer the lure, so no longer red.
    private var freed: Bool { step == .unlure && unlureCut }

    private var pageTransition: AnyTransition {
        if reduceMotion { return .opacity }
        let sign: CGFloat = forward ? 1 : -1
        return .asymmetric(insertion: .offset(x: sign * 60).combined(with: .opacity),
                           removal: .offset(x: -sign * 45).combined(with: .opacity))
    }

    /// A soft wash of the part's light at the top, and in part two the dark red room; once Unlure
    /// cuts the hook, the red gives way to a warm gold-and-moss morning.
    private var wash: some View {
        let glow = step.opening || step == .firstDay || step == .unlured || freed ? S3Color.gold : S3Color.lamps[step.part]
        let red = !quick && step.part == 1 && !freed
        return ZStack {
            LinearGradient(stops: [.init(color: glow.opacity(0.14), location: 0), .init(color: .clear, location: 0.32)],
                           startPoint: .top, endPoint: .bottom)
            LinearGradient(colors: [Color(red: 0.29, green: 0.07, blue: 0.063).opacity(0.62), Color(red: 0.165, green: 0.043, blue: 0.043).opacity(0.3),
                                    Color(red: 0.29, green: 0.07, blue: 0.063).opacity(0.5)], startPoint: .top, endPoint: .bottom)
                .opacity(red ? 1 : 0)
            LinearGradient(stops: [.init(color: S3Color.gold.opacity(0.22), location: 0),
                                   .init(color: S3Color.lamps[2].opacity(0.10), location: 0.55),
                                   .init(color: S3Color.lamps[2].opacity(0.16), location: 1)],
                           startPoint: .top, endPoint: .bottom)
                .opacity(freed ? 1 : 0)
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 1.4), value: freed)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.6), value: step.part)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.6), value: glow)
    }

    // MARK: - Top bar

    @ViewBuilder private var topBar: some View {
        if step == .hello {
            // The whole setup is never skipped (owner, 10 Dec): the plan is the product. "Short setup"
            // under Start is the quick way in.
            Color.clear.frame(height: 44)
        } else if step.opening || step == .firstDay || step == .unlured {
            HStack {
                if step.opening { backButton }
                Spacer()
            }
            .frame(minHeight: 48)
            .padding(.horizontal, 4)
        } else if step != .done {
            quietBar
        }
    }

    private var backButton: some View {
        Button { back() } label: {
            Image(systemName: "chevron.backward").font(.headline).foregroundStyle(S3Color.ink)
                .frame(width: 44, height: 44)
        }
        .accessibilityLabel(Text(verbatim: S3T.back))
    }

    /// Count only the chapters in this route. The optional test is part of choosing apps.
    private var quietBar: some View {
        let parts = quick ? [S3T.parts[2], step == .test ? S3T.quickTest : S3T.quickApps] : S3T.parts
        let index = quick ? (step == .switches ? 0 : 1) : step.barPart
        let fill: CGFloat = quick ? (step == .apps && canTest ? 0.5 : 1) : partFill
        return HStack(spacing: 4) {
            backButton
            VStack(spacing: 8) {
                HStack(spacing: 5) {
                    ForEach(0..<parts.count, id: \.self) { i in
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color.white.opacity(0.17))
                                Capsule().fill(S3Color.gold)
                                    .frame(width: geo.size.width * (i < index ? 1 : (i == index ? fill : 0)))
                            }
                        }
                        .frame(height: 4)
                    }
                }
                .animation(reduceMotion ? nil : .easeOut(duration: 0.42), value: fill)
                Text(verbatim: "\(index + 1) / \(parts.count)   ·   \(parts[index].uppercased())").font(.caption.weight(.semibold)).tracking(0.8)
                    .foregroundStyle(S3Color.ink).multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: S3T.partSpoken(index + 1, parts.count, parts[index])))
            Button { why = true } label: {
                Text(verbatim: "?").font(.system(size: 13, weight: .medium)).foregroundStyle(S3Color.ink2)
                    .frame(width: 30, height: 30)
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.16), lineWidth: 1))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(Text(verbatim: S3T.whyTitle))
        }
        .padding(.horizontal, 6).padding(.top, 4)
    }

    /// How full this part's segment is, 0 to 1.
    private var partFill: CGFloat {
        let steps = Step.allCases.filter { $0.barPart == step.barPart && !$0.opening && !Step.retired.contains($0) && ![.done, .unlured, .firstDay, .test].contains($0) }
        guard let at = steps.firstIndex(of: step) else { return 0 }
        return CGFloat(at + 1) / CGFloat(steps.count)
    }

    // MARK: - Footer

    private var footer: some View {
        VStack(spacing: 6) {
            // Hello (the 2 Dec prototype): one trust line above Start; the short way stays, quiet, under it.
            if step == .hello {
                HStack(spacing: 16) {
                    ForEach(S3T.trust, id: \.self) { S3Private($0) }
                }
                .frame(maxWidth: .infinity)
                .padding(.bottom, 8)
            }
            if let secondary, step != .hello {
                S3TextButton(secondary.0, action: secondary.1)
            }
            if step == .plant && !model.seedPlanted {
                Text(verbatim: S3T.plantFine).font(.footnote).foregroundStyle(S3Color.ink3)
                    .multilineTextAlignment(.center).frame(maxWidth: .infinity)
            }
            if let primary {
                S3Cta(primary, enabled: primaryOn) { next() }
            } else {
                Color.clear.frame(height: 16)
            }
            if step == .hello, let secondary {
                Button(action: secondary.1) {
                    HStack(spacing: 12) {
                        Image(systemName: "shield.lefthalf.filled").font(.title2).foregroundStyle(S3Color.gold)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(verbatim: secondary.0).font(.subheadline.weight(.semibold)).foregroundStyle(S3Color.ink)
                            Text(verbatim: S3T.quickHint).font(.caption).foregroundStyle(S3Color.ink2)
                        }.multilineTextAlignment(.leading)
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.forward").foregroundStyle(S3Color.gold)
                    }
                    .padding(.horizontal, 16).padding(.vertical, 9)
                    .frame(minHeight: 56).s3Lit(radius: 22)
                }.buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 4)
        .padding(.bottom, 16)
        .frame(maxWidth: 560)
    }

    /// The adult content card is shown only when adult content is one of the goals.
    private var costLast: Int { model.goals.contains("adult") ? 3 : 2 }

    private var primary: String? {
        let m = model
        switch step {
        case .hello: return S3T.helloGo
        case .sees: return S3T.seesGo
        case .plant: return m.seedPlanted ? S3T.plantWatch : S3T.plantGo
        case .demo0: return S3T.film0Go
        case .demo1: return S3T.film1Go
        case .demo2: return S3T.film2Go
        // One tap answers it and the page goes on by itself.
        case .tried: return nil
        // The promise has its own hold button; "Next" appears once it is signed.
        case .hold: return m.pledged ? S3T.next : nil
        case .goals: return m.goals.isEmpty ? S3T.pickLeast : S3T.continueN(m.goals.count)
        case .when: return m.whens.isEmpty ? S3T.pickLeast : S3T.continueN(m.whens.count)
        case .instead: return m.instead.isEmpty && m.insteadOwn.trimmingCharacters(in: .whitespaces).isEmpty ? S3T.pickLeast : S3T.next
        case .sleep: return S3T.sleepGo
        case .start: return S3T.startGo
        case .year: return S3T.yearGo
        case .cost: return m.costAt < costLast ? S3T.next : S3T.costGo
        case .unlure: return S3T.unlureGo
        case .glass: return S3T.glGo
        case .answers: return S3T.answersGo
        case .tricks: return m.trickAt < 3 ? S3T.trNext : S3T.trDone
        case .lives: return S3T.livesGo
        case .expect: return S3T.expectGo
        case .firm: return S3T.firmRight
        case .solve: return S3T.solveGo
        // No Screen Time, no way on: the gold button asks for it instead (owner, 12 Dec).
        case .apps: return !usage.authorized ? S3T.appsAllowScreenTime : (m.appsPicked > 0 ? S3T.appsNext(m.appsPicked) : S3T.next)
        case .tryIt: return S3T.tryGo
        case .note: return m.noteSaved ? S3T.next : S3T.noteSave
        case .plan: return m.liveStage == 1 ? S3T.planTurning : (m.liveStage == 2 ? S3T.planLive : S3T.planGo)
        case .notify: return S3T.notifyGo
        case .test: return m.testStarted ? S3T.testBack : S3T.testSkip
        case .done: return S3T.doneGo
        case .firstDay: return S3T.fdGo
        case .unlured: return S3T.unluredGo
        default: return S3T.next
        }
    }

    private var secondary: (String, () -> Void)? {
        if quick { return nil }
        switch step {
        // The short way, for those who want protection first: the switches, the apps, the first tree.
        case .hello:
            return (S3T.shortSetup, {
                quick = true
                // Which way was taken: one word on this iPhone for a later count, never an answer.
                UserDefaults.standard.set("quick", forKey: "unrot.setup.path")
                go(.switches)
            })
        // The questions are answered, never skipped (owner, 10 Dec). A name is personalisation, never
        // a requirement, so only an empty name can be skipped.
        case .name: return model.name.trimmingCharacters(in: .whitespaces).isEmpty ? (S3T.skip, { next(skip: true) }) : nil
        case .notify: return (S3T.notifyNotNow, { if !model.notifyGoing { next(skip: true) } })
        case .hold: return model.pledged ? nil : (S3T.pledgeSkip, { go(.done) })
        case .note: return model.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? (S3T.skipForNow, { next(skip: true) }) : nil
        default: return nil
        }
    }

    private var primaryOn: Bool {
        switch step {
        case .name: return !model.name.trimmingCharacters(in: .whitespaces).isEmpty
        case .goals: return !model.goals.isEmpty
        case .when: return !model.whens.isEmpty
        case .instead: return !model.instead.isEmpty || !model.insteadOwn.trimmingCharacters(in: .whitespaces).isEmpty
        case .apps: return !requestingScreenTime
        case .plan: return model.liveStage != 1
        case .notify: return !model.notifyGoing
        default: return true
        }
    }

    // MARK: - Moving

    private func go(_ target: Step, ahead: Bool = true) {
        transitionID = UUID()
        lastMove = ProcessInfo.processInfo.systemUptime
        model.reactText = ""
        model.notifyGoing = false
        if target == .plan { model.liveStage = 0; model.liveLit = 0 }
        if target == .done, model.sleepSet, !model.dayEndTouched, model.bed <= TreeRuns.maxDayEndHour * 60 {
            // A bedtime after midnight sets when the day ends, rounded up to the hour, as far as the tree rule allows.
            model.dayEnd = min(TreeRuns.maxDayEndHour, (model.bed + 59) / 60)
        }
        forward = ahead
        withAnimation(reduceMotion ? nil : .easeOut(duration: 0.28)) { step = target }
    }

    private func next(skip: Bool = false) {
        guard ProcessInfo.processInfo.systemUptime - lastMove >= 0.30 else { return }
        lastMove = ProcessInfo.processInfo.systemUptime
        // The apps page cannot be passed without Screen Time: the press asks for it and stays (12 Dec).
        if step == .apps && !usage.authorized {
            askScreenTime()
            return
        }
        if quick {
            switch step {
            case .switches: go(.apps); return
            // The rule is written as soon as the apps are picked: there is no summary page to confirm.
            case .apps:
                saveQuickRule()
                return
            case .test: go(.done); return
            case .done: plantFirstTree(); finish(); return
            default: break
            }
        }
        let m = model
        switch step {
        case .hello:
            quick = false
            UserDefaults.standard.set("guided", forKey: "unrot.setup.path")
            go(.plant)
        case .sees: go(.plant)
        // The first press plants the seed; the second goes on.
        case .plant:
            if !m.seedPlanted { m.seedPlanted = true } else { go(.name) }
        case .grown: go(.name)
        case .name: go(.goals)
        case .goals: go(.when)
        case .tried: go(.when)
        case .when: m.suggestQuiet(); go(.sleep)
        case .sleep:
            // Skipping leaves the hours suggested from "when"; an answer sets them half an hour before bed.
            if !skip {
                m.quietStart = ((m.bed - 30) % 1440 + 1440) % 1440
                m.quietEnd = m.wake
                m.quietTouched = true
                m.sleepSet = true
            }
            go(.instead)
        case .feel: go(.instead)
        case .instead: go(.start)
        case .answers: go(.start)
        case .start: m.guessSet = true; go(.year)
        case .year: go(.unlure)
        case .cost: if m.costAt < costLast { m.costAt += 1 } else { go(.tricks) }
        case .tricks: if m.trickAt < 3 { m.trickAt += 1 } else { go(.hard) }
        case .hard: go(.unlure)
        case .unlure: go(.switches)
        case .switches: go(.apps)
        case .solve: go(.glass)
        case .glass: go(.wave)
        case .wave: go(.demo0)
        case .demo0: go(.lives)
        case .demo1: go(.demo2)
        case .demo2: go(.lives)
        case .lives: go(.expect)
        case .expect: go(.apps)
        case .apps: go(m.picked == 0 ? .note : .firm)
        case .firm: go(.tryIt)
        case .tryIt:
            if m.chosenRule == .quiet { m.suggestQuiet(); go(.quiet) } else { go(.note) }
        case .quiet: go(.note)
        case .note:
            // The first press saves: the note turns into its notebook; the second goes on.
            if !m.noteSaved && !m.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                S3Haptic.confirm()
                withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.35)) { m.noteSaved = true }
                return
            }
            go(m.notificationsOn ? .plan : .notify)
        case .notify:
            if m.notifyGoing { return }
            // The real request goes out at once; the page says one short line and goes on.
            if !skip && !m.notificationsOn {
                Task { m.notificationsOn = await ReminderScheduler.requestPermission() }
            }
            m.notifyGoing = true
            if skip { m.react(S3T.notifyLater) } else { m.react(S3T.notifyOk); S3Haptic.confirm() }
            let id = transitionID
            DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                if transitionID == id && step == .notify { go(.plan) }
            }
        case .plan: makeItLive()
        case .hold: go(.done)
        case .done: plantFirstTree(); go(.unlured)
        case .unlured, .firstDay:
            guard !leaving else { return }
            leaving = true
            // Plus is offered once, at the very end (UnrotPlus.swift). Builds with no shop skip it.
            if UnrotPlusStore.selling && !UnrotPlusStore.shared.active {
                // A remote paywall first when the build has one (UnlureRemotePaywall), else the app's own.
                UnlureRemotePaywall.present(placement: .setupDone, onNative: { plusOffer = true },
                                            onClosed: { _ in finish() })
            } else { finish() }
        case .test: go(.done)
        }
    }

    private func back() {
        if quick {
            switch step {
            case .switches: quick = false; go(.hello, ahead: false); return
            case .apps: go(.switches, ahead: false); return
            case .test: go(.apps, ahead: false); return
            case .done: go(model.ruleSaved && canTest ? .test : .apps, ahead: false); return
            default: break
            }
        }
        let m = model
        switch step {
        case .hello: return
        case .tricks: if m.trickAt > 0 { m.trickAt -= 1 } else { go(.cost, ahead: false) }
        case .cost: if m.costAt > 0 { m.costAt -= 1 } else { go(.year, ahead: false) }
        case .note: go(m.picked == 0 ? .apps : (m.chosenRule == .quiet ? .quiet : .tryIt), ahead: false)
        case .plan: go(m.notificationsOn ? .note : .notify, ahead: false)
        case .hold: go(.plan, ahead: false)
        case .done: go(m.ruleTried && !m.ruleSaved ? .plan : .hold, ahead: false)
        // The first tree is planted: there is nothing behind these pages to go back to.
        case .unlured, .firstDay: return
        case .test: go(.apps, ahead: false)
        default:
            var previous = Step(rawValue: step.rawValue - 1)
            while let p = previous, Step.retired.contains(p) { previous = Step(rawValue: p.rawValue - 1) }
            if let previous { go(previous, ahead: false) }
        }
    }

    /// Apple's Screen Time request; the apps page reads the answer from `usage`.
    private func askScreenTime() {
        guard !requestingScreenTime else { return }
        requestingScreenTime = true
        Task { @MainActor in
            defer { requestingScreenTime = false }
            await protection.enablePersonalScreenTime()
            usage.refresh(trustedNow: protection.trustedNow)
        }
    }

    /// The short way's test: only with apps picked and Screen Time allowed (iPhone cannot see the shield appear,
    /// so it stays a manual step).
    private var canTest: Bool { model.picked > 0 && usage.authorized }

    /// The doors closed on adult content: Safari's blockers, Screen Time, Unlure in Safari.
    private var switchesOn: Int {
        [protection.safariConfigured, protection.screenTimeConfigured, safariExtension.isOn].filter { $0 }.count
    }

    // MARK: - Saving

    /// Writes the one rule for the picked apps through the engine, only when apps were picked and
    /// Screen Time is allowed.
    private func applyRule() {
        let m = model
        m.ruleTried = true
        guard m.picked > 0 else { m.ruleSaved = true; return }
        guard usage.authorized else { m.ruleSaved = false; return }
        let rule = m.chosenRule
        let config = AppUsageConfiguration(selection: m.selection, mode: rule.mode,
                                           minutes: rule == .limit ? m.limitMinutes : PauseRule.defaultSessionMinutes,
                                           windowStart: rule == .quiet ? m.quietStart : AppUsageConfiguration.defaultWindowStart,
                                           windowEnd: rule == .quiet ? m.quietEnd : AppUsageConfiguration.defaultWindowEnd)
        usage.apply(config, rulesLocked: protection.rulesLocked, storageHealthy: protection.commitmentStorageHealthy,
                    trustedNow: protection.trustedNow)
        m.ruleSaved = usage.errorKey == nil
    }

    private func saveQuickRule() {
        model.testStarted = false
        applyRule()
        guard model.ruleSaved else { saveFailed = true; return }
        go(canTest ? .test : .done)
    }

    private func retrySave() {
        if quick && step == .apps { saveQuickRule() }
        else if step == .plan { makeItLive() }
    }

    /// "Make it live": the rule is written the moment it is pressed, then each row of the plan turns
    /// gold, one after another, and the page goes on.
    private func makeItLive() {
        let m = model
        if m.liveStage == 2 { go(.hold); return }
        if m.liveStage == 1 { return }
        applyRule()
        guard m.ruleSaved else { saveFailed = true; return }
        let id = transitionID
        let rows = 1 + (m.picked > 0 ? 1 : 0) + (m.instead.isEmpty && m.ownInstead.isEmpty ? 0 : 1)
            + (m.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? 0 : 1)
        m.liveStage = 1; m.liveLit = 0
        Task { @MainActor in
            if reduceMotion { m.liveLit = rows } else {
                try? await Task.sleep(nanoseconds: 250_000_000)
                for i in 0..<rows {
                    if i > 0 { try? await Task.sleep(nanoseconds: 380_000_000) }
                    guard transitionID == id, step == .plan else { return }
                    m.liveLit = i + 1; S3Haptic.tick()
                }
                try? await Task.sleep(nanoseconds: 480_000_000)
            }
            guard transitionID == id, step == .plan, m.liveStage == 1 else { return }
            m.liveStage = 2; S3Haptic.confirm()
            try? await Task.sleep(nanoseconds: 1_150_000_000)
            if transitionID == id && step == .plan && m.liveStage == 2 { go(.hold) }
        }
    }

    /// The first tree with the tree rule's own stores: the kind, the day end, the evening question.
    private func plantFirstTree() {
        store.chooseFirstSeed(model.seedKind)
        store.setDayEndHour(model.dayEnd)
        store.setEveningMode(model.eveningMode)
    }

    /// Saves the answers and opens the app. The short way and "Skip for now" keep no answers.
    private func finish(skipped: Bool = false) {
        store.finishOnboarding(skipped || quick ? UnrotStore.Answers() : model.answers())
    }

    // MARK: - Pages

    @ViewBuilder private func page(_ shown: Step) -> some View {
        let m = model
        switch shown {
        case .hello: S3Hello()
        case .sees: S3Sees()
        case .plant: S3Plant(planted: m.seedPlanted) { m.seedPlanted = true }
        case .grown: S3Grown()
        case .name: S3Name(name: $model.name) { if !model.name.trimmingCharacters(in: .whitespaces).isEmpty { next() } }
        case .goals:
            S3Goals(goals: m.goals) { key in
                if !m.goals.contains(key) { m.react(S3T.goalReact(key)) }
                m.toggle(&m.goals, key)
            }
        case .tried:
            S3Tried(tried: m.tried) { key in
                guard step == .tried else { return }
                m.tried = key
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { if step == .tried { next() } }
            }
        case .when:
            S3When(picked: m.whens, quietStart: m.quietStart, quietEnd: m.quietEnd) { key in
                if !m.whens.contains(key) { m.react(S3T.whenReact(key)) }
                m.toggle(&m.whens, key)
                m.suggestQuiet()
            }
        case .sleep: S3Sleep(name: m.name, bed: $model.bed, wake: $model.wake)
        case .feel:
            S3Feel(feel: m.feel, own: $model.feelOwn) { key in
                if !m.feel.contains(key) { m.react(S3T.feelReact(key)) }
                m.toggle(&m.feel, key)
            }
        case .instead:
            S3Instead(picks: m.instead, own: $model.insteadOwn, ownIcons: $model.insteadIcons, onToggle: { key in
                if !m.instead.contains(key) { m.react(S3T.insteadReact(key)) }
                m.toggle(&m.instead, key)
            }, onAdded: { m.react(S3T.ownAddedReact) })
        case .answers:
            S3Answers(goals: m.goals, whens: m.whens, tried: m.tried, sleepSet: m.sleepSet, bed: m.bed,
                      quietStart: m.quietStart, quietEnd: m.quietEnd)
        case .start: S3Start(minutes: $model.guessMinutes) { m.guessSet = true }
        case .year: S3Year(name: m.name.trimmingCharacters(in: .whitespaces), minutes: m.guessMinutes)
        case .cost:
            S3Cost(index: min(m.costAt, costLast), adult: m.goals.contains("adult"), goals: m.goals, whens: m.whens, feel: m.feel,
                   feelOwn: m.feelOwn, sleepSet: m.sleepSet) {
                if m.costAt < costLast { m.costAt += 1 }
            }
        case .tricks: S3Tricks(index: $model.trickAt)
        case .hard: S3Hard()
        case .unlure: S3UnlureName { unlureCut = true }
        case .switches: S3Switches(protection: protection) { m.react($0) }
        case .solve: S3Solve()
        case .glass: S3Glass()
        case .wave: S3Wave()
        case .demo0: S3Film(index: 0, note: m.note)
        case .demo1: S3Film(index: 1, note: m.note)
        case .demo2: S3Film(index: 2, note: m.note)
        case .lives: S3Lives()
        case .expect: S3Expect()
        case .apps:
            S3Apps(name: m.name.trimmingCharacters(in: .whitespaces), selection: $model.selection, authorized: usage.authorized)
        case .firm:
            S3Firm(rule: m.chosenRule, suggested: m.suggestedRule, limitMinutes: $model.limitMinutes,
                   quietStart: m.quietStart, quietEnd: m.quietEnd, selection: m.selection) { rule in
                m.rule = rule
                m.react(S3T.firmSet)
            }
        case .tryIt: S3Try(rule: m.chosenRule, limitMinutes: m.limitMinutes, selection: m.selection)
        case .quiet:
            S3Quiet(start: Binding(get: { m.quietStart }, set: { m.quietStart = $0; m.quietTouched = true }),
                    end: Binding(get: { m.quietEnd }, set: { m.quietEnd = $0; m.quietTouched = true }),
                    hint: quietHint)
        case .note: S3Note(note: $model.note, quietStart: m.picked > 0 && m.chosenRule == .quiet ? m.quietStart : nil, ideas: noteIdeas,
                           saved: m.noteSaved, name: m.name.trimmingCharacters(in: .whitespacesAndNewlines),
                           onEdit: { withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.3)) { model.noteSaved = false } })
        case .notify: S3Notify(going: m.notifyGoing)
        case .plan:
            S3Plan(name: m.name.trimmingCharacters(in: .whitespaces), rule: m.picked > 0 ? m.chosenRule : nil,
                   quietStart: m.quietStart, quietEnd: m.quietEnd, limitMinutes: m.limitMinutes, switchesOn: switchesOn,
                   instead: insteadWords, insteadArt: insteadArt, note: m.note.trimmingCharacters(in: .whitespacesAndNewlines), steps: planSteps,
                   live: m.liveStage, lit: m.liveLit, asleepBy: m.sleepSet ? S3Date.clock(m.bed) : nil, selection: m.selection) { edit in
                switch edit {
                case .switches: go(.switches, ahead: false)
                case .firm: go(.firm, ahead: false)
                case .quiet: go(.quiet, ahead: false)
                case .instead: go(.instead, ahead: false)
                case .note: go(.note, ahead: false)
                }
            }
        case .hold:
            S3Pledge(name: m.name.trimmingCharacters(in: .whitespaces), lines: pledgeLines,
                     planted: $model.pledged) { if step == .hold { go(.done) } }
        case .done:
            S3Done(seedKind: $model.seedKind,
                   dayEnd: Binding(get: { m.dayEnd }, set: { m.dayEnd = $0; m.dayEndTouched = true }),
                   evening: $model.eveningMode,
                   notSaved: m.ruleTried && m.picked > 0 && !m.ruleSaved)
        case .unlured: S3Unlured(name: m.name.trimmingCharacters(in: .whitespaces)) { if step == .unlured { next() } }
        case .firstDay:
            S3FirstDay(switchesOn: switchesOn, appsPicked: m.picked > 0, rulePauses: m.chosenRule == .pause,
                       eveningOn: m.eveningMode != 0)
        case .test: S3Test(started: m.testStarted) { m.testStarted = true }
        }
    }

    // MARK: - What the pages are told

    private var quietHint: String? {
        let m = model
        if m.sleepSet && m.quietStart == ((m.bed - 30) % 1440 + 1440) % 1440 && m.quietEnd == m.wake { return S3T.quietFromBed(S3Date.clock(m.bed)) }
        if m.whens.contains("night") || m.goals.contains("sleep") { return S3T.quietHintNight }
        if m.whens.contains("morning") { return S3T.quietHintMorning }
        return nil
    }

    /// Up to four ready lines for the note, from the person's own answers.
    private var noteIdeas: [String] {
        let m = model
        var out: [String] = []
        let name = m.name.trimmingCharacters(in: .whitespaces)
        out.append(name.isEmpty ? S3T.noteIdeaPlain : S3T.noteIdeaName(name))
        if let key = S3T.instead.first(where: { m.instead.contains($0.key) }) {
            out.append(S3T.noteIdeaInstead(key.action.prefix(1).uppercased() + key.action.dropFirst()))
        } else if let own = m.ownInstead.first {
            out.append(S3T.noteIdeaInstead(own.prefix(1).uppercased() + own.dropFirst()))
        }
        if let word = S3T.feel.first(where: { m.feel.contains($0.key) && $0.key != "fine" })?.word {
            out.append(S3T.noteIdeaFeel(word))
        } else if !m.feelOwn.trimmingCharacters(in: .whitespaces).isEmpty {
            out.append(S3T.noteIdeaFeel(m.feelOwn.trimmingCharacters(in: .whitespaces)))
        }
        out.append(S3T.noteIdeaOne)
        return out
    }

    /// The brass object of the first "instead" the plan names: a picked one's object, else the object
    /// chosen for the first own entry; nil when there is none (the plan then shows the star).
    private var insteadArt: String? {
        let m = model
        if let first = S3T.instead.first(where: { m.instead.contains($0.key) }) { return first.art }
        guard !m.ownInstead.isEmpty else { return nil }
        let key = m.insteadIcons.first ?? "pencil"
        return S3T.ownIcons.first { $0.key == key }?.art
    }

    private var insteadWords: String {
        let m = model
        return (S3T.instead.filter { m.instead.contains($0.key) }.map(\.title) + m.ownInstead).prefix(2).joined(separator: " · ")
    }

    /// "Putting it together": only what the app really does or readies, in order. The list is bundled and
    /// checked at launch (ProtectionController), Safari's rules ship with it, the apps' rule is written at
    /// "Make it live", the note is kept with the answers, and the first seed is planted at the end.
    private var planSteps: [String] {
        let m = model
        var out: [String] = []
        if protection.listCount > 0 {
            let f = NumberFormatter()
            f.numberStyle = .decimal
            f.locale = Locale(identifier: AppLanguage.german ? "de_DE" : "en_GB")
            out.append(S3T.planStepList(f.string(from: NSNumber(value: protection.listCount)) ?? "\(protection.listCount)"))
        } else {
            out.append(S3T.planStepListPlain)
        }
        out.append(S3T.planStepSafari)
        if !planAnswers.isEmpty { out.append(S3T.planStepAnswers(planAnswers.count)) }
        if m.picked > 0 {
            out.append(m.chosenRule == .quiet
                       ? S3T.planStepQuiet(S3Date.clock(m.quietStart), S3Date.clock(m.quietEnd))
                       : S3T.planStepPauses)
        }
        if !m.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { out.append(S3T.planStepNote) }
        out.append(S3T.planStepSeed)
        return out
    }

    /// Only answers that were really given, each with the rule it set.
    private var planAnswers: [S3PlanAnswer] {
        let m = model
        var out: [S3PlanAnswer] = []
        if m.quietTouched && m.picked > 0 && m.chosenRule == .quiet {
            out.append(S3PlanAnswer(art: "obj_moon", said: S3T.planASleep(S3Date.clock(m.bed)),
                                    rule: S3T.planQuiet(S3Date.clock(m.quietStart), S3Date.clock(m.quietEnd))))
        }
        if m.goals.contains("adult") {
            out.append(S3PlanAnswer(art: nil, said: S3T.planAGoalAdult, rule: S3T.goals[0].change))
        }
        if !m.tried.isEmpty && m.picked > 0, let tried = S3T.tried.first(where: { $0.key == m.tried }) {
            out.append(S3PlanAnswer(art: "obj_pause", said: m.tried == "first" ? S3T.planAFirst : S3T.planATried, rule: tried.change))
        }
        let words = S3T.feel.filter { m.feel.contains($0.key) && $0.key != "fine" }.map(\.word)
            + (m.feelOwn.trimmingCharacters(in: .whitespaces).isEmpty ? [] : [m.feelOwn.trimmingCharacters(in: .whitespaces)])
        if !words.isEmpty {
            out.append(S3PlanAnswer(art: "obj_notebook", said: S3T.planAFeel(words.prefix(2).joined(separator: S3T.and)), rule: S3T.planAFeelTo))
        }
        return out
    }

    /// Up to three promises, built from the person's own answers.
    private var pledgeLines: [String] {
        let m = model
        var out: [String] = []
        if m.goals.contains("adult") { out.append(S3T.pledgeAdult) }
        out.append(m.picked > 0 ? S3T.pledgeApps : S3T.pledgePause)
        if m.sleepSet || m.whens.contains("night") { out.append(S3T.pledgeSleep(S3Date.clock(m.bed))) }
        let doing = S3T.instead.first(where: { m.instead.contains($0.key) })?.action ?? m.ownInstead.first?.lowercased()
        if out.count < 3, let doing { out.append(S3T.pledgeInstead(doing)) }
        if out.count < 3 { out.append(S3T.pledgeKind) }
        return Array(out.prefix(3))
    }

    // MARK: - Why we ask

    private var whyBody: String {
        switch step {
        case .demo0, .demo1, .demo2: return S3T.whyDemo
        case .name: return S3T.whyName
        case .goals: return S3T.whyGoals
        case .when, .sleep: return S3T.whyWhen
        case .feel: return S3T.whyFeel
        case .start, .year: return S3T.whyStart
        case .cost, .tricks, .hard, .glass, .wave, .lives, .expect, .solve, .unlure, .answers, .tried: return S3T.whyWhy
        case .instead: return S3T.whyInstead
        case .apps, .firm, .tryIt: return S3T.whyApps
        case .quiet: return S3T.whyQuiet
        case .note: return S3T.whyNote
        case .switches, .plan: return S3T.whySwitches
        case .notify: return S3T.whyNotify
        case .test: return S3T.whyTest
        default: return S3T.whyHold
        }
    }

    private var whySheet: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(verbatim: S3T.whyTitle).font(.s3Display(24, weight: .regular)).foregroundStyle(S3Color.ink)
                .accessibilityAddTraits(.isHeader)
            Text(verbatim: whyBody).font(.body).foregroundStyle(S3Color.ink).fixedSize(horizontal: false, vertical: true)
            S3Private(S3T.whyPrivate)
            Spacer(minLength: 0)
            S3Cta(S3T.gotIt) { why = false }
        }
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(UPalette.base.ignoresSafeArea())
        .presentationDetents([.medium])
        .preferredColorScheme(.dark)
    }
}
