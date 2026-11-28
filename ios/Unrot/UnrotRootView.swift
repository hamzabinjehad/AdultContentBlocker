import DeviceActivity
import FamilyControls
import ManagedSettings
import SwiftUI
import WidgetKit

/// Unrot's four places — Home, Shield, Progress, You — on a floating pill bar,
/// with Breathe always one tap away. Protection itself is Hisn's proven engine
/// (ProtectionController, AppUsageController); this file is Unrot's face on it.
struct UnrotRootView: View {
    @ObservedObject var protection: ProtectionController
    @Binding var language: String
    @StateObject private var store = UnrotStore.appGroup()
    @StateObject private var usage = AppUsageController()
    @StateObject private var vault = PasscodeVaultController()
    @StateObject private var lockDevice = LockConfirmationDevice()
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage(MobileProtectionPolicy.lockAttestationKey) private var lockAttestationData = Data()

    /// Five tabs, as in the prototype: Shield is the adult protection alone, app rules have their own tab.
    enum Tab: Int, CaseIterable { case home, shield, rules, progress, you }
    enum Sheet: String, Identifiable { case checkIn, hard, instead, notes, focus, more, info, rule, lock, recap, helpNow; var id: String { rawValue } }

    @State private var tab: Tab = .home
    @State private var sheet: Sheet?
    @State private var breathing = false
    #if DEBUG
    /// Screenshots: `-unrot-canfocus` shows the Focus picker without chosen apps.
    static let debugFocus = ProcessInfo.processInfo.arguments.contains("-unrot-canfocus")
    #else
    static let debugFocus = false
    #endif
    /// A sheet to open once Breathe has closed.
    @State private var afterBreathe: Sheet?
    @State private var pausePrompt: UnrotPausePrompt?
    @State private var stageUp: StageUp?
    /// The tree dried, a willow started, or a tree was planted alive.
    @State private var treeMoment: UnrotStore.TreeMoment?
    @State private var notesStart: Date?
    /// The closed-page moment, opened by Safari's block page through unrot://closed.
    @State private var closedPage = false

    var body: some View {
        Group {
            if store.onboarded {
                main
            } else {
                UnrotOnboarding(store: store, protection: protection,
                                ruleSaved: usage.configuration != nil,
                                onChooseApps: { sheet = .rule }, onLock: { sheet = .lock },
                                locked: facts.on[.lock] == true)
            }
        }
        .preferredColorScheme(.dark)
        .sheet(item: $sheet) { which in sheetView(which) }
        .fullScreenCover(isPresented: $breathing, onDismiss: {
            if afterBreathe != nil { sheet = afterBreathe; afterBreathe = nil }
        }) {
            UnrotBreatheView(store: store, onClose: { breathing = false },
                             onInstead: { afterBreathe = .instead; breathing = false })
        }
        .fullScreenCover(isPresented: $closedPage) {
            UnrotClosedView(store: store, onBreathe: {
                closedPage = false
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { breathing = true }
            }, onBack: { closedPage = false })
        }
        .fullScreenCover(item: $stageUp) { up in
            UnrotStageUpView(stage: up.stage, givenBack: store.givenBackMinutes, treeDay: store.forest().currentDay, day: store.day()) { stageUp = nil }
        }
        .fullScreenCover(item: $treeMoment) { moment in
            UnrotTreeMomentView(moment: moment, onClose: { treeMoment = nil },
                                onShield: { treeMoment = nil; tab = .shield })
        }
        .fullScreenCover(item: $pausePrompt) { prompt in
            // The shield's "pause first" lands here, exactly as in Hisn.
            PauseRuleGrantView(usage: usage, appName: prompt.request.appName) {
                // Closed with no session bought while an open was still left: they walked away.
                if !usage.pauseSessionActive, let config = usage.configuration, config.mode == .pause,
                   PauseRuleStore.appGroup.budget(opens: config.opens).canOpen {
                    store.walkedAway()
                }
                pausePrompt = nil
            }
        }
        .onOpenURL { url in
            guard let link = UnrotLink(url: url), store.onboarded else { return }
            sheet = nil
            switch link {
            case .home: tab = .home
            case .breathe: tab = .home; breathing = true
            case .notes: tab = .home; sheet = .notes
            case .checkin: tab = .home; sheet = .checkIn
            case .focus: tab = .home; sheet = .focus
            case .help: tab = .home; sheet = .helpNow
            case .closed: tab = .home; closedPage = true
            }
        }
        .onAppear {
            refresh()
            #if DEBUG
            // Screenshots: `-unrot-open notes` opens one sheet at launch.
            let args = ProcessInfo.processInfo.arguments
            if let i = args.firstIndex(of: "-unrot-open"), args.indices.contains(i + 1) {
                if args[i + 1] == "closed" {
                    closedPage = true
                } else if args[i + 1] == "dried" {
                    treeMoment = .dried(days: 12, safe: 2)
                } else if args[i + 1] == "willow" {
                    treeMoment = .willow
                } else if args[i + 1] == "planted" {
                    treeMoment = .planted(kind: "cherry")
                } else if args[i + 1] == "stageUp" {
                    stageUp = StageUp(stage: store.forest().stage)
                } else {
                    sheet = Sheet(rawValue: args[i + 1])
                }
            }
            #endif
        }
        .onChange(of: scenePhase) { phase in if phase == .active { refresh() } }
        .onChange(of: protection.checkedAt) { _ in
            usage.refresh(trustedNow: protection.trustedNow)
            // A gold ring day: the three counted panes were closed every time Unrot looked.
            let f = facts
            if f.checked { store.noteShield(closed: f.countedClosed.allSatisfy { $0 }, now: protection.now) }
        }
        .onChange(of: usage.configuration?.selection) { _ in UnrotScreenTime.watchFeeds(usage.configuration) }
        .onChange(of: store.crackedAt) { _ in publishWidget() }
        .onChange(of: store.sealedAt) { _ in publishWidget() }
        .onChange(of: store.brokenAt) { _ in publishWidget() }
        .onChange(of: store.water.total) { _ in publishWidget() }
        .onChange(of: scenePhase) { phase in if phase == .background { publishWidget() } }
    }

    // MARK: - Main

    private var main: some View {
        ZStack(alignment: .bottom) {
            tones.cv.ignoresSafeArea().animation(.easeInOut(duration: 0.45), value: tab)
            TabView(selection: $tab) {
                NavigationStack { home.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.home)
                NavigationStack { shield.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.shield)
                NavigationStack { rules.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.rules)
                NavigationStack { progress.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.progress)
                NavigationStack { you.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.you)
            }
            .toolbar(.hidden, for: .tabBar)
            .modifier(ClearTabBackground())
            statusScrim
            if store.tourSeen || tab != .home {
                VStack(spacing: 6) {
                    if tab == .home { helpBar }
                    dock
                }
                .background { if tab == .home { helpFade } }
            }
        }
        .environment(\.uTones, tones)
    }

    /// The prototype's living colour belongs to a screen: Today and Progress grow green, while
    /// Shield, Rules and You sit in the lamp-lit room. Harder moments colour every tab.
    private var tones: UTones {
        UTones.of(mood == .growing && [Tab.shield, .rules, .you].contains(tab) ? .rest : mood)
    }

    /// Help under the thumb on Today: one gold Help now (Breathe to seal it while cracked), and
    /// the hard moment as a plain line under it. The page fades out behind them, so nothing
    /// reads half-covered.
    private var helpBar: some View {
        let sealing = store.glass(now: protection.now).look == .cracked
        return VStack(spacing: 0) {
            // While cracked, the gold button seals by breathing; otherwise it opens Help now.
            Button { if sealing { breathing = true } else { sheet = .helpNow } } label: {
                HStack(spacing: 10) {
                    Image("obj_lifebuoy").resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
                    Text(sealing ? "u.td.help.seal" : "u.home.helpNow").font(.system(size: 17, weight: .bold))
                }
                .foregroundStyle(tones.goldInk)
                .frame(maxWidth: .infinity, minHeight: 56)
                .background(tones.goldFill, in: Capsule())
                .overlay { Capsule().strokeBorder(LinearGradient(colors: [Color.white.opacity(0.6), .clear], startPoint: .top, endPoint: .bottom)) }
                .background {
                    Ellipse().fill(RadialGradient(colors: [tones.gold.opacity(0.2), .clear], center: .center, startRadius: 0, endRadius: 170))
                        .frame(height: 50).offset(y: 30)
                }
            }
            .buttonStyle(UPressStyle())
            Button { sheet = .hard } label: {
                Text("u.td.hard").font(.system(size: 14, weight: .semibold)).foregroundStyle(tones.mut)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .padding(.horizontal, 18).frame(minHeight: 40)
                    .contentShape(Capsule())
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 18)
        .frame(maxWidth: 560)
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
    }

    /// Behind Help now and the tab bar on Today: the room darkens, so scrolled rows fade out.
    private var helpFade: some View {
        LinearGradient(stops: [.init(color: tones.cv.opacity(0), location: 0),
                               .init(color: tones.cv.opacity(0.92), location: 0.16),
                               .init(color: tones.cv, location: 0.3),
                               .init(color: tones.cv, location: 1)],
                       startPoint: .top, endPoint: .bottom)
            .padding(.top, -36)
            .ignoresSafeArea(edges: .bottom)
            .allowsHitTesting(false)
    }

    /// The status bar never sits on top of scrolled text: the room darkens under it.
    private var statusScrim: some View {
        GeometryReader { geo in
            VStack(spacing: 0) {
                // Nearly solid under the clock, then a long soft fade so no edge shows.
                let top = geo.safeAreaInsets.top, height = top + 40
                LinearGradient(stops: [.init(color: tones.cv, location: 0),
                                       .init(color: tones.cv.opacity(0.94), location: top * 0.8 / height),
                                       .init(color: tones.cv.opacity(0.6), location: top / height),
                                       .init(color: tones.cv.opacity(0), location: 1)],
                               startPoint: .top, endPoint: .bottom)
                    .frame(height: height)
                Spacer(minLength: 0)
            }
            .ignoresSafeArea()
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    /// The colour of the moment, shared by every tab so the app reads as one room.
    private var mood: UnrotMood {
        UnrotMood.of(look: store.glass(now: protection.now).look, focusRunning: store.focusActive, quietNow: facts.quietNow)
    }
    private var backdropMood: UBackdrop.Mood { UBackdrop(mood).mood }

    private var home: some View {
        UnrotHomeView(store: store, shield: facts, now: protection.now,
                      onShield: { tab = .shield }, onTool: open, onInfo: { sheet = .info },
                      onRecap: { sheet = .recap }, onProgress: { tab = .progress },
                      onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { treeMoment = store.driedMoment() } })
            .background(UBackdrop(mood: backdropMood))
    }

    private var shield: some View {
        UnrotShieldPage(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice,
                        facts: facts, triesThisWeek: store.triesThisWeek(protection.now))
            .background(tones.cv.ignoresSafeArea())
    }

    private var rules: some View {
        UnrotRulesPage(store: store, protection: protection, usage: usage,
                       onRule: { sheet = .rule }, onFocus: { sheet = .focus })
            .background(tones.cv.ignoresSafeArea())
    }

    private var progress: some View {
        UnrotProgressView(store: store, facts: facts, now: protection.now,
                          onOpenNotes: { day in notesStart = day; sheet = .notes },
                          onCheckIn: { sheet = .checkIn })
            .background(UBackdrop(mood: backdropMood))
    }

    private var you: some View {
        UnrotYouView(store: store, protection: protection, usage: usage, vault: vault,
                     lockDevice: lockDevice, language: $language, onTool: open, onHome: { tab = .home })
            .background(tones.cv.ignoresSafeArea())
    }

    /// The iPhone tab bar, as in the prototype: a floating glass capsule with the five
    /// places, and Breathe as its own circle beside it, one tap away on every tab.
    private var dock: some View {
        HStack(spacing: 10) {
            HStack(spacing: 0) {
                ForEach(Tab.allCases, id: \.self) { item in
                    Button {
                        if tab != item { UISelectionFeedbackGenerator().selectionChanged() }
                        tab = item
                    } label: {
                        VStack(spacing: 1) {
                            Image(systemName: icon(item)).font(.system(size: 17, weight: .semibold))
                            Text(uKey("u.tab.", ["home", "shield", "rules", "progress", "you"][item.rawValue]))
                                .font(.system(size: 10, weight: .semibold))
                                .lineLimit(1).minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(tab == item ? tones.gold : Color(white: 0.87))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(tab == item ? Color.white.opacity(0.12) : .clear, in: Capsule())
                        .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(tab == item ? [.isSelected, .isButton] : .isButton)
                }
            }
            .padding(4)
            .frame(height: 62)
            .background(.ultraThinMaterial, in: Capsule())
            .background(Color(white: 0.19).opacity(0.78), in: Capsule())
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.18), lineWidth: 0.5) }
            .shadow(color: .black.opacity(0.4), radius: 15, y: 10)
            Button { sheet = .helpNow } label: {
                Image("obj_lifebuoy").resizable().scaledToFit().frame(width: 36, height: 36)
                    .frame(width: 62, height: 62)
                    .background(.ultraThinMaterial, in: Circle())
                    .background(Color(white: 0.19).opacity(0.78), in: Circle())
                    .overlay { Circle().strokeBorder(Color.white.opacity(0.18), lineWidth: 0.5) }
                    .shadow(color: .black.opacity(0.4), radius: 15, y: 10)
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text("u.home.helpNow"))
        }
        .frame(maxWidth: 560)
        // Like iOS's own tab bar: labels stop growing past a size, so they never wrap.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 14)
        .padding(.bottom, 2)
    }

    private func icon(_ tab: Tab) -> String { ["sun.max", "shield", "slider.horizontal.3", "chart.bar", "person"][tab.rawValue] }

    // MARK: - Tools and sheets

    private func open(_ tool: UnrotTool) {
        switch tool {
        case .breathe: breathing = true
        case .focus: sheet = .focus
        case .notes: notesStart = nil; sheet = .notes
        case .instead: sheet = .instead
        case .checkIn: sheet = .checkIn
        case .hardMoment: sheet = .hard
        case .rules: sheet = tab == .home ? .more : .rule
        case .lock: sheet = .lock
        }
    }

    @ViewBuilder private func sheetView(_ which: Sheet) -> some View {
        switch which {
        case .checkIn:
            UnrotCheckInSheet(store: store) { next in
                switch next {
                case .breathe, .gentle: open(.breathe)
                case .instead: open(.instead)
                case .rest: open(.focus)
                case .reachOut, .keep: break
                }
            }
        case .hard:
            UnrotHardMomentSheet(store: store, onBreathe: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { breathing = true } },
                                 onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { treeMoment = store.driedMoment() } })
        case .instead:
            UnrotInsteadSheet(store: store, canClose: usage.configuration != nil,
                              onChooseApps: { sheet = .rule }) { startFocus(minutes: 15) }
        case .notes: UnrotNotesSheet(store: store, startDay: notesStart)
        case .focus:
            UnrotFocusSheet(store: store, canClose: usage.configuration != nil || Self.debugFocus,
                            onChooseApps: { sheet = .rule },
                            onStart: { startFocus(minutes: $0) }, onEnd: endFocus)
        case .more:
            UnrotMoreSheet { tool in
                if tool == .rules { tab = .shield; sheet = .rule } else { open(tool) }
            }
        case .info: UnrotGivenBackInfo(store: store)
        case .helpNow:
            UnrotHelpNowSheet(store: store, canClose: usage.configuration != nil,
                              onBreathe: { breathing = true },
                              onCloseFeeds: { startFocus(minutes: 15) },
                              onHard: { sheet = .hard })

        case .recap:
            if let recap = store.recap(now: protection.now) {
                UnrotWeekRecapSheet(recap: recap) { store.markRecapSeen(recap.weekKey) }
            }
        case .lock:
            NavigationStack {
                UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) { Button("u.done") { sheet = nil } }
                    }
            }
            .preferredColorScheme(.dark)
        case .rule:
            NavigationStack {
                RuleEditorView(protection: protection, usage: usage, guardMode: false)
            }
            .preferredColorScheme(.dark)
        }
    }

    private func startFocus(minutes: Int) -> Bool {
        guard let config = usage.configuration,
              let until = UnrotScreenTime.startFocus(config.selection, minutes: minutes) else { return false }
        store.startedFocus(until: until, minutes: max(15, minutes))
        return true
    }

    private func endFocus() {
        UnrotScreenTime.endFocus()
        store.endedFocus()
    }

    // MARK: - State

    private func refresh() {
        store.reload()
        store.settleSeeds(now: protection.now)
        usage.refresh(trustedNow: protection.trustedNow)
        if store.focusUntil > 0 && !store.focusActive { endFocus() }
        UnrotScreenTime.watchFeeds(usage.configuration)
        publishWidget()
        // New lines for the coming week, at the person's current times.
        if UserDefaults.standard.bool(forKey: ReminderScheduler.enabledKey) {
            let when = store.answers.when
            Task { await ReminderScheduler.reschedule(on: true, when: when) }
        }
        if pausePrompt == nil, !breathing, let request = usage.takePauseRequest() {
            pausePrompt = UnrotPausePrompt(request: request)
        }
        if store.onboarded, store.tourSeen, treeMoment == nil, stageUp == nil, pausePrompt == nil, !breathing {
            if let moment = store.treeMomentToShow(now: protection.now) {
                treeMoment = moment
            } else if let stage = store.treeStageToCelebrate(now: protection.now) {
                stageUp = StageUp(stage: stage)
            }
        }
    }

    /// How hard Unrot is to delete, never higher than it can show.
    private var removalLevel: MobileProtectionPolicy.LockLevel {
        MobileProtectionPolicy.removalProtection(
            removal: protection.removal,
            attestation: MobileProtectionPolicy.LockAttestation(storage: lockAttestationData),
            vault: vault.facts, now: protection.now, deviceMarker: lockDevice.marker).level
    }

    /// The Home Screen widget's copy of growth and the glass (nothing private).
    private func publishWidget() {
        let snapshot = WidgetSnapshot(givenBack: store.givenBackMinutes, water: store.water.total, day: store.day(),
                                      crackedAt: store.crackedAt, sealedAt: store.sealedAt, brokenAt: store.brokenAt,
                                      sealedDay: store.sealedDay, night: facts.quietNow, updated: Date())
        guard let data = try? JSONEncoder().encode(snapshot),
              let shared = UserDefaults(suiteName: Edition.appGroup),
              shared.data(forKey: WidgetSnapshot.key) != data else { return }
        shared.set(data, forKey: WidgetSnapshot.key)
        WidgetCenter.shared.reloadAllTimelines()
    }

    private var facts: UnrotShieldFacts {
        var f = UnrotShieldFacts()
        f.checked = protection.checkedAt != nil
        f.on = [.feeds: usage.configuration != nil,
                .safari: protection.safariConfigured,
                .everyApp: protection.dns == .enabled,
                .screenTime: protection.screenTimeConfigured,
                .lock: UnrotLockFlow.isLocked(removalLevel)]
        f.setupLeft = protection.setupAssessment.issues.count
        if let config = usage.configuration, config.mode == .quietHours,
           config.windowActive(deviceNow: protection.now, trustedNow: protection.trustedNow) {
            f.quietNow = true
            f.quietEnds = RuleSummary.time(config.windowEnd)
        }
        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains("-unrot-night") { f.quietNow = true; f.quietEnds = "07:00" }
        #endif
        f.feedWatched = usage.configuration != nil
        f.listCount = protection.listCount
        f.customSites = protection.customSites.count
        f.ruleApps = usage.configuration.map { $0.selection.applicationTokens.count + $0.selection.categoryTokens.count } ?? 0
        return f
    }
}

private struct StageUp: Identifiable {
    let stage: Int
    var id: Int { stage }
}

private struct UnrotPausePrompt: Identifiable {
    let id = UUID()
    let request: PauseRule.Request
}

/// Lets the room's light show through the TabView on every iOS version.
private struct ClearTabBackground: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 16.4, *) {
            content.toolbarBackground(.hidden, for: .tabBar)
        } else {
            content
        }
    }
}

/// The two Screen Time pieces Unrot adds on top of Hisn's rules. Both use the
/// apps the person already chose for their rule; neither reads any usage data.
enum UnrotScreenTime {
    static let focusActivity = "unrot.focus"
    private static var focusStore: ManagedSettingsStore { ManagedSettingsStore(named: .init(focusActivity)) }

    /// Closes the chosen apps now; the monitor lifts it at the end. iOS's
    /// shortest schedule is 15 minutes, so shorter asks become 15.
    static func startFocus(_ selection: FamilyActivitySelection, minutes: Int) -> Date? {
        #if targetEnvironment(simulator)
        return nil
        #else
        let now = Date()
        let length = max(15, minutes)
        let end = now.addingTimeInterval(TimeInterval(length * 60))
        let cal = Calendar.current
        let schedule = DeviceActivitySchedule(
            intervalStart: cal.dateComponents([.hour, .minute, .second], from: now),
            intervalEnd: cal.dateComponents([.hour, .minute, .second], from: end),
            repeats: false)
        do {
            let center = DeviceActivityCenter()
            center.stopMonitoring([.init(focusActivity)])
            try center.startMonitoring(.init(focusActivity), during: schedule)
        } catch {
            return nil
        }
        let store = focusStore
        store.shield.applications = selection.applicationTokens.isEmpty ? nil : selection.applicationTokens
        store.shield.applicationCategories = selection.categoryTokens.isEmpty ? nil : .specific(selection.categoryTokens)
        return end
        #endif
    }

    static func endFocus() {
        #if !targetEnvironment(simulator)
        focusStore.clearAllSettings()
        DeviceActivityCenter().stopMonitoring([.init(focusActivity)])
        #endif
        UserDefaults(suiteName: Edition.appGroup)?.set(0, forKey: UnrotStore.Key.focusUntil)
    }

    /// One daily activity with an event per step for the rule's apps. Restarted
    /// only when the apps change, so a running day's count is never reset.
    static func watchFeeds(_ config: AppUsageConfiguration?) {
        #if !targetEnvironment(simulator)
        let center = DeviceActivityCenter()
        let name = DeviceActivityName(FeedWatch.activity)
        guard let config else {
            center.stopMonitoring([name])
            UserDefaults.standard.removeObject(forKey: "unrot.feed.watched")
            return
        }
        guard let data = try? JSONEncoder().encode(config.selection) else { return }
        let signature = data.base64EncodedString()
        if UserDefaults.standard.string(forKey: "unrot.feed.watched") == signature,
           center.activities.contains(name) { return }
        var events: [DeviceActivityEvent.Name: DeviceActivityEvent] = [:]
        for step in FeedWatch.steps {
            events[.init(FeedWatch.eventName(step))] = DeviceActivityEvent(
                applications: config.selection.applicationTokens,
                categories: config.selection.categoryTokens,
                webDomains: config.selection.webDomainTokens,
                threshold: DateComponents(minute: step))
        }
        let day = DeviceActivitySchedule(intervalStart: DateComponents(hour: 0, minute: 0),
                                         intervalEnd: DateComponents(hour: 23, minute: 59), repeats: true)
        do {
            center.stopMonitoring([name])
            try center.startMonitoring(name, during: day, events: events)
            UserDefaults.standard.set(signature, forKey: "unrot.feed.watched")
        } catch {
            UserDefaults.standard.removeObject(forKey: "unrot.feed.watched")
        }
        #endif
    }
}
