import DeviceActivity
import FamilyControls
import ManagedSettings
import SwiftUI
import WidgetKit

/// Unlure's four places — Today, Forest, Protect, You — on a floating pill bar, with
/// Help now under the thumb: the gold button on Today, the lifebuoy beside the bar elsewhere. Protection itself is Hisn's proven engine
/// (ProtectionController, AppUsageController); this file is Unrot's face on it.
struct UnrotRootView: View {
    @ObservedObject var protection: ProtectionController
    @Binding var language: String
    @StateObject private var store = UnrotStore.appGroup()
    @StateObject private var usage = AppUsageController()
    @StateObject private var vault = PasscodeVaultController()
    @StateObject private var lockDevice = LockConfirmationDevice()
    /// The hard paywall's answer (UnlureGate): observed so a purchase, a lapse or
    /// a trial's end flips the whole app between itself and the lock screen.
    @ObservedObject private var plus = UnrotPlusStore.shared
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @AppStorage(MobileProtectionPolicy.lockAttestationKey) private var lockAttestationData = Data()

    /// Four tabs (app v2): Shield and Rules are one tab, Protect.
    enum Tab: Int, CaseIterable { case home, progress, protect, you }
    enum Sheet: String, Identifiable { case checkIn, hard, instead, notes, focus, more, info, rule, lock, recap, helpNow, note, lines; var id: String { rawValue } }

    @State private var tab: Tab = .home
    @State private var sheet: Sheet?
    /// The kind a new rule starts from when it is opened from a tile on Protect.
    @State private var ruleStart: AppUsageConfiguration.Mode?
    #if DEBUG
    @State private var debugPage = false
    #endif
    @State private var breathing = false
    #if DEBUG
    /// Screenshots: `-unrot-canfocus` shows the Focus picker without chosen apps.
    static let debugFocus = ProcessInfo.processInfo.arguments.contains("-unrot-canfocus")
    #else
    static let debugFocus = false
    #endif
    #if DEBUG
    /// Screenshots: `-unrot-fire live` keeps the fire at night on at any hour.
    static let debugFireLive: Bool = {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unrot-fire"), args.indices.contains(i + 1) else { return false }
        return args[i + 1] == "live"
    }()
    #else
    static let debugFireLive = false
    #endif
    #if DEBUG
    /// Screenshots: `-unrot-idea tour2` opens the Today tour on its second stop.
    static let debugTourStart: Int = {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unrot-idea"), args.indices.contains(i + 1), args[i + 1].hasPrefix("tour"),
              let n = Int(args[i + 1].dropFirst(4)) else { return 0 }
        return n - 1
    }()
    #else
    static let debugTourStart = 0
    #endif
    /// A sheet to open once Breathe has closed.
    @State private var afterBreathe: Sheet?
    @State private var pausePrompt: UnrotPausePrompt?
    /// Today's tree dried, a willow seed came, or yesterday's tree was planted.
    @State private var treeMoment: UnrotStore.TreeMoment?
    /// The streak fire's moment on the first look of a day (UnrotStreakFire.swift).
    @State private var fireMoment: UnrotStore.FireMoment?
    /// The streak page, opened from the fire on Today; `fireYear` opens it on the year.
    @State private var firePage = false
    @State private var fireYear = false
    /// The quick look the fire on Today opens first (UnrotStreakFireMore.swift).
    @State private var fireQuick = false
    /// Screenshots: the streak page opens scrolled to its settings rows.
    @State private var fireSettings = false
    @State private var notesStart: Date?
    /// The closed-page moment, opened by Safari's block page through unrot://closed.
    @State private var closedPage = false
    /// The Today tour (UnrotIdeasTour.swift): which stop is lit, and where each real control is.
    @StateObject private var tourFrames = CPTourFrames()
    @State private var tourStop: Int?
    /// The note replayed word by word before Help now, the first hard moment of a day.
    @State private var replayingNote = false
    /// An "instead" the person started (UnrotIdeasInstead.swift).
    @State private var insteadRun: CPInsteadPick?
    /// The notebook sheet opens on the note itself (screenshots: `-unrot-idea notebookOpen`).
    @State private var noteStartsOpen = false
    /// Focus, unlimited (UnrotFocusView.swift), full screen; `focusScreen` is where it opens.
    @State private var focusOpen = false
    @State private var focusScreen: UnrotFocusView.Screen?

    var body: some View {
        Group {
            if store.onboarded {
                // The hard paywall: without Unlimited the app is the lock screen.
                if UnlureGate.locked(plus: plus) {
                    UnlureLockScreen(minutesADay: store.answers.beforeMinutes)
                } else {
                    main
                }
            } else {
                UnrotOnboarding(store: store, protection: protection, usage: usage)
            }
        }
        .preferredColorScheme(.dark)
        .modifier(UnlurePaywallDebugCover())
        .sheet(item: $sheet) { which in sheetView(which) }
        .fullScreenCover(isPresented: $breathing, onDismiss: {
            if afterBreathe != nil { sheet = afterBreathe; afterBreathe = nil }
        }) {
            UnrotBreatheView(store: store, onClose: { breathing = false },
                             onInstead: { afterBreathe = .instead; breathing = false })
        }
        .fullScreenCover(isPresented: $closedPage) {
            CPNoteReplayGate(store: store) {
                UnrotClosedView(store: store, onBreathe: {
                    closedPage = false
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { breathing = true }
                }, onBack: { closedPage = false }, onStartInstead: { pick in
                    closedPage = false
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { insteadRun = pick }
                })
            }
        }
        .fullScreenCover(isPresented: $focusOpen, onDismiss: { focusScreen = nil }) {
            UnrotFocusView(store: store, canCloseFeeds: usage.configuration != nil || Self.debugFocus,
                           onChooseApps: {
                               focusOpen = false
                               DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { sheet = .rule }
                           },
                           onStart: startFocusRun, onChange: changeFocusRun, onFinish: finishFocusRun,
                           onClose: { focusOpen = false }, startScreen: focusScreen)
        }
        .fullScreenCover(item: $insteadRun) { pick in
            CPInsteadSession(pick: pick, store: store) { insteadRun = nil }
        }
        .fullScreenCover(item: $fireMoment, onDismiss: {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { showMorningMoment() }
        }) { moment in
            UnrotFireMomentView(moment: moment, fire: store.streakFire(now: protection.now),
                                onBreathe: {
                                    fireMoment = nil
                                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { breathing = true }
                                },
                                onClose: { fireMoment = nil })
        }
        .fullScreenCover(isPresented: $firePage) {
            UnrotStreakPage(store: store, now: protection.now, startOnYear: fireYear, startAtSettings: fireSettings) {
                firePage = false; fireYear = false; fireSettings = false
            }
        }
        .fullScreenCover(item: $treeMoment) { moment in
            switch moment {
            case .planted, .willow:
                // The morning planting: yesterday's tree to the hill, today's seed into the glass.
                UnrotMorningCeremony(moment: moment, todayKind: store.forest(now: protection.now).todayKind,
                                     sprouted: store.treeStage(protection.now) > 0, stage: store.treeStage(protection.now),
                                     onClose: { treeMoment = nil })
            case .dried:
            UnrotTreeMomentView(moment: moment, onClose: { treeMoment = nil },
                                onShield: { treeMoment = nil; tab = .protect },
                                onBreathe: {
                                    treeMoment = nil
                                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { breathing = true }
                                },
                                onNote: {
                                    treeMoment = nil
                                    notesStart = nil
                                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { sheet = .notes }
                                })
            }
        }
        .fullScreenCover(item: $pausePrompt) { prompt in
            // The shield's "pause first" lands here, exactly as in Hisn; the day's first hard moment plays the note first.
            CPNoteReplayGate(store: store) {
                PauseRuleGrantView(usage: usage, appName: prompt.request.appName) {
                    // Closed with no session bought while an open was still left: they walked away.
                    if !usage.pauseSessionActive, let config = usage.configuration, config.mode == .pause,
                       PauseRuleStore.appGroup.budget(opens: config.opens).canOpen {
                        store.walkedAway()
                    }
                    pausePrompt = nil
                }
            }
        }
        #if DEBUG
        // Screenshots: `-unrot-web-only` and `-unrot-every-check` open those Protect pages full screen.
        .fullScreenCover(isPresented: $debugPage) {
            NavigationStack {
                Group {
                    if ProcessInfo.processInfo.arguments.contains("-unrot-web-only") {
                        UnrotWebOnlyView()
                    } else {
                        UnrotEveryCheck(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
                    }
                }
                .environment(\.uTones, tones)
            }
            .preferredColorScheme(.dark)
        }
        #endif
        .onOpenURL { url in
            guard let link = UnrotLink(url: url), store.onboarded else { return }
            sheet = nil
            switch link {
            case .home: tab = .home
            case .breathe: tab = .home; breathing = true
            case .notes: tab = .home; sheet = .notes
            case .checkin: tab = .home; sheet = .checkIn
            case .focus: tab = .home; openFocus()
            case .help: tab = .home; openHelpNow()
            case .closed: tab = .home; closedPage = true
            case .lines:
                // The "From a book" widget: the list, opened on the line the widget showed.
                UnrotLinesStore.shared.openOnce = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == "id" }?.value
                tab = .home; sheet = .lines
            }
        }
        .onAppear {
            refresh()
            #if DEBUG
            // Screenshots: `-unrot-open notes` opens one sheet at launch.
            let args = ProcessInfo.processInfo.arguments
            // `-unrot-focus pick|breath|run|runOpen|runRounds|runLocked|break|firm|emergency|still|end|week`
            // (UnrotStore.applyFocusLaunchArguments seeds the session, the week and two presets).
            if let i = args.firstIndex(of: "-unrot-focus"), args.indices.contains(i + 1) {
                switch args[i + 1] {
                case "pick", "pickLong": focusScreen = .pick
                case "breath": focusScreen = .breath
                case "firm": focusScreen = .firm
                case "emergency": focusScreen = .emergency
                case "week": focusScreen = .week
                case "end":
                    if var entry = finishFocusRun(.complete) {
                        entry.pulls = 2
                        focusScreen = .end(entry)
                    }
                default: focusScreen = .run
                }
                fireMoment = nil
                treeMoment = nil
                focusOpen = true
            }
            // `-unrot-rule pause|dailyBudget|always|quietHours`: the kind `-unrot-open rule` starts from.
            if let i = args.firstIndex(of: "-unrot-rule"), args.indices.contains(i + 1) {
                ruleStart = AppUsageConfiguration.Mode(rawValue: args[i + 1])
            }
            if let i = args.firstIndex(of: "-unrot-open"), args.indices.contains(i + 1) {
                if args[i + 1] == "closed" {
                    closedPage = true
                } else if args[i + 1] == "dried" {
                    treeMoment = store.driedMoment()
                } else if args[i + 1] == "willow" {
                    treeMoment = .willow(planted: store.forest().planted)
                } else if args[i + 1] == "planted" || args[i + 1] == "ceremony" {
                    let f = store.forest()
                    treeMoment = store.morningMoment(f).flatMap { if case .planted = $0 { return $0 } else { return nil } }
                        ?? .planted(kind: "lemon", planted: f.planted, inARow: f.inARow, great: false)
                } else {
                    sheet = Sheet(rawValue: args[i + 1])
                }
            }
            // `-unrot-fire page|year|day|celebrate|rest|out|comeback`: the streak fire (UnrotStreakFire.swift).
            if let i = args.firstIndex(of: "-unrot-fire"), args.indices.contains(i + 1) {
                let f = store.streakFire(now: protection.now)
                switch args[i + 1] {
                case "page": firePage = true
                case "year": fireYear = true; firePage = true
                case "day": fireMoment = .day(run: max(2, f.run), comeback: false, longest: max(f.longest, f.run))
                case "celebrate": fireMoment = .day(run: 30, comeback: false, longest: 30)
                case "rest": fireMoment = .rest(run: max(1, f.run), held: f.daysToRest ?? 0)
                case "out": fireMoment = .out(longest: max(1, f.longest), total: f.total)
                case "comeback": fireMoment = .day(run: 3, comeback: true, longest: max(23, f.longest))
                case "quicklook": DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { fireQuick = true }
                case "settings": fireSettings = true; firePage = true
                case "live": break   // refresh() starts it (debugFireLive)
                case "story":
                    // Writes story cards to the app's tmp folder (story-<run>.png), then opens the page.
                    for run in [f.run, 1, 7, 30, 100, 200, 400] where run > 0 {
                        try? FireStoryCard.png(run: run)?.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("story-\(run).png"))
                    }
                    firePage = true
                default: break
                }
            }
            // `-unrot-share-png` writes the share card to the app's tmp folder as share.png.
            if args.contains("-unrot-share-png") {
                let forest = store.forest(now: protection.now)
                let renderer = ImageRenderer(content: ShareCard(planted: forest.planted, stage: store.treeStage(protection.now), kind: forest.todayKind))
                renderer.scale = 2
                if let data = renderer.uiImage?.pngData() {
                    try? data.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("share.png"))
                }
            }
            // `-unrot-tab forest` opens a tab at launch (the old names land where their pages went).
            // `-unrot-idea <name>`: each of the six ideas, directly (UnrotIdeasText.swift lists them).
            if let i = args.firstIndex(of: "-unrot-idea"), args.indices.contains(i + 1) {
                let idea = args[i + 1]
                let later = { (work: @escaping () -> Void) in DispatchQueue.main.asyncAfter(deadline: .now() + 0.9, execute: work) }
                switch idea {
                // tour1/2/3 start where `debugTourStart` says (the store has the tour unseen).
                case "breathPick": later { breathing = true }
                case "insteadGrid": later { sheet = .helpNow }
                case "insteadSession": later { insteadRun = CPInsteadPick.mine(store).first ?? .debugRead }
                case "notebookClosed", "notebookOpen":
                    noteStartsOpen = idea == "notebookOpen"
                    later { sheet = .note }
                case "noteReplay": later { openHelpNow() }
                default: break
                }
            }
            if args.contains("-unrot-web-only") || args.contains("-unrot-every-check") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1) { debugPage = true }
            }
            if let i = args.firstIndex(of: "-unrot-tab"), args.indices.contains(i + 1),
               let next = ["home": Tab.home, "today": .home, "forest": .progress, "progress": .progress,
                           "protect": .protect, "shield": .protect, "rules": .protect, "you": .you][args[i + 1]] {
                tab = next
            }
            #endif
        }
        .onChange(of: scenePhase) { phase in if phase == .active { refresh(); Task { await UnrotPlusStore.shared.refresh() } } }
        // What this Apple ID owns, once per launch and on every return: paid Plus never lapses after
        // the three-day grace window just because the Plus page was not opened.
        .task {
            // Remote paywalls fetch their setup early; nothing happens without a key and a shop (UnlureRemotePaywall).
            UnlureRemotePaywall.configureIfNeeded()
            await UnrotPlusStore.shared.refresh()
        }
        // A purchase or a lapse: Safari's blockers re-read their rules at once.
        .onChange(of: plus.active) { _ in Task { await protection.reloadSafari() } }
        .onChange(of: protection.checkedAt) { _ in
            usage.refresh(trustedNow: protection.trustedNow)
            // A gold ring day: the three counted panes were closed every time Unrot looked.
            let f = facts
            if f.checked {
                store.noteShield(closed: f.countedClosed.allSatisfy { $0 }, now: protection.now)
                // From not all on to all on: Protect plays the fully-protected moment once.
                store.noteAdultProtection(allOn: f.nextOpen == nil)
            }
        }
        // A moment that waited for a sheet (Help now, a hard moment) comes once it closes.
        .onChange(of: sheet) { next in if next == nil { DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { showMorningMoment() } } }
        .onChange(of: usage.configuration?.selection) { _ in UnrotScreenTime.watchFeeds(usage.configuration) }
        .onChange(of: store.crackedAt) { _ in publishWidget() }
        .onChange(of: store.sealedAt) { _ in publishWidget() }
        .onChange(of: store.brokenAt) { _ in publishWidget() }
        .onChange(of: store.water.total) { _ in publishWidget() }
        .onChange(of: scenePhase) { phase in if phase == .background { publishWidget() } }
        // The quiet forest plays while Unlure is in front, setup included (UnlureForestSound.swift).
        .onChange(of: scenePhase) { phase in UnlureForestSound.shared.setFront(phase == .active) }
        .onAppear { UnlureForestSound.shared.setFront(scenePhase == .active) }
    }

    // MARK: - Main

    private var main: some View {
        ZStack(alignment: .bottom) {
            tones.cv.ignoresSafeArea().animation(reduceMotion ? nil : .easeInOut(duration: 0.28), value: tab)
            TabView(selection: $tab) {
                NavigationStack { home.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.home)
                NavigationStack { progress.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.progress)
                NavigationStack { protect.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.protect)
                NavigationStack { you.toolbar(.hidden, for: .navigationBar).toolbar(.hidden, for: .tabBar) }.tag(Tab.you)
            }
            .toolbar(.hidden, for: .tabBar)
            .modifier(ClearTabBackground())
            statusScrim
            VStack(spacing: 6) {
                // Help now is the dock's lifebuoy on every tab; "Had a hard moment" is in More (fixes, 14 Dec).
                dock
            }
            if let stop = tourStop {
                CPTourOverlay(stop: stop, rect: tourFrames.frames[stop], onNext: nextTourStop, onSkip: endTour)
                    .zIndex(2)
            }
            if replayingNote, let note = store.futureNote {
                CPNoteReplay(text: note, date: store.noteWrittenAt) {
                    withAnimation(.easeOut(duration: 0.4)) { replayingNote = false }
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { sheet = .helpNow }
                }
                .transition(.opacity)
                .zIndex(3)
            }
        }
        .environment(\.uTones, tones)
        .environment(\.cpTour, tourFrames)
        .onAppear { startTourIfDue() }
        .onChange(of: store.tourSeen) { seen in if !seen { startTourIfDue() } }
    }

    // MARK: - The Today tour and Help now (UnrotIdeasTour.swift, UnrotIdeasNote.swift)

    /// Once per install, right after setup (and again when asked for in You): Today, from the top.
    private func startTourIfDue(at first: Int = Self.debugTourStart) {
        guard store.onboarded, !store.tourSeen, tourStop == nil else { return }
        tab = .home
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            guard !store.tourSeen, tourStop == nil, sheet == nil, !breathing, !closedPage else { return }
            withAnimation(.easeInOut(duration: 0.35)) { tourStop = max(0, min(CPT.tourStops.count - 1, first)) }
        }
    }

    private func nextTourStop() {
        guard let stop = tourStop else { return }
        if stop + 1 < CPT.tourStops.count {
            UISelectionFeedbackGenerator().selectionChanged()
            tourStop = stop + 1
        } else {
            endTour()
        }
    }

    private func endTour() {
        withAnimation(.easeOut(duration: 0.3)) { tourStop = nil }
        store.markTourSeen()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { showMorningMoment() }
    }

    /// Help now; the first hard moment of a day plays the note word by word before it.
    private func openHelpNow() {
        if store.noteReplayDue() {
            store.markNoteReplayed()
            withAnimation(.easeIn(duration: 0.3)) { replayingNote = true }
        } else {
            sheet = .helpNow
        }
    }

    /// The prototype's living colour belongs to a screen: Today and Forest grow green, while
    /// Protect and You sit in the lamp-lit room. Harder moments colour every tab.
    private var tones: UTones {
        UTones.of(mood == .growing && [Tab.protect, .you].contains(tab) ? .rest : mood)
    }

    /// Help under the thumb on Today: one gold Help now (Breathe to seal it while cracked), and
    /// the hard moment as a plain line under it. The page fades out behind them, so nothing
    /// reads half-covered.
    private var helpBar: some View {
        let sealing = store.glass(now: protection.now).look == .cracked
        return VStack(spacing: 0) {
            // While cracked, the gold button seals by breathing; otherwise it opens Help now.
            Button { if sealing { breathing = true } else { openHelpNow() } } label: {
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
            .cpTourSpot(1)
            Button { sheet = .hard } label: {
                Text("u.td.hard").font(.system(size: 14, weight: .semibold)).foregroundStyle(tones.mut)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .padding(.horizontal, 18).frame(minHeight: 44)
                    .contentShape(Capsule())
            }
            .buttonStyle(UPressStyle())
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
                      onShield: { selectTab(.protect) }, onTool: open, onInfo: { sheet = .info },
                      onRecap: { sheet = .recap }, onProgress: { selectTab(.progress) },
                      onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { treeMoment = store.driedMoment() } },
                      onMore: { sheet = .more },
                      onFire: { fireQuick = true },
                      held: tab != .home || treeMoment != nil || fireMoment != nil || firePage || fireQuick || sheet != nil || breathing || closedPage || pausePrompt != nil || focusOpen)
            .background(UBackdrop(mood: backdropMood))
            .sheet(isPresented: $fireQuick) {
                UnrotFireQuickLook(fire: store.streakFire(now: protection.now), now: protection.now, dayEndHour: store.dayEndHour) {
                    fireQuick = false
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { firePage = true }
                }
            }
    }

    /// Shield and Rules together: adult content first, then the feeds.
    private var protect: some View {
        UnrotProtectPage(store: store, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice,
                         facts: facts, triesThisWeek: store.triesThisWeek(protection.now),
                         onRule: { kind in ruleStart = kind; sheet = .rule }, onFocus: { openFocus() })
            .background(tones.cv.ignoresSafeArea())
    }

    private var progress: some View {
        UnrotProgressView(store: store, facts: facts, now: protection.now,
                          onOpenNotes: { day in notesStart = day; sheet = .notes },
                          onCheckIn: { sheet = .checkIn }, onTool: open)
            .background(UBackdrop(mood: backdropMood))
    }

    private var you: some View {
        UnrotYouView(store: store, protection: protection, usage: usage, vault: vault,
                     lockDevice: lockDevice, language: $language, onTool: open, onHome: { selectTab(.home) },
                     onProtect: { selectTab(.protect) }, onForest: { selectTab(.progress) },
                     onPreviewClosed: { closedPage = true })
            .background(tones.cv.ignoresSafeArea())
    }

    /// The iPhone tab bar: a floating glass capsule with the four places, each a painted object,
    /// and Help now as its own circle beside it on every tab but Today (Today has the gold button).
    private var dock: some View {
        HStack(spacing: 10) {
            HStack(spacing: 0) {
                ForEach(Tab.allCases, id: \.self) { item in
                    Button {
                        if tab != item { UISelectionFeedbackGenerator().selectionChanged() }
                        selectTab(item)
                    } label: {
                        VStack(spacing: 1) {
                            Image(icon(item)).resizable().scaledToFit().frame(width: 26, height: 26)
                                .saturation(tab == item ? 1 : 0.15).opacity(tab == item ? 1 : 0.7)
                                .offset(y: tab == item && !reduceMotion ? -1 : 0)
                                .accessibilityHidden(true)
                            Text(uKey("u.tab.", ["home", "progress", "protect", "you"][item.rawValue]))
                                .font(.system(size: 10.5, weight: .semibold))
                                .lineLimit(1).minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(tab == item ? tones.gold : Color(white: 0.87))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(tab == item ? Color.white.opacity(0.12) : .clear, in: Capsule())
                        .contentShape(Capsule())
                        .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: tab)
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityAddTraits(tab == item ? [.isSelected, .isButton] : .isButton)
                    .cpTourSpot(item == .protect ? 2 : nil)
                }
            }
            .padding(4)
            .frame(height: 62)
            .background(.ultraThinMaterial, in: Capsule())
            .background(Color(white: 0.19).opacity(0.78), in: Capsule())
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.18), lineWidth: 0.5) }
            .shadow(color: .black.opacity(0.4), radius: 15, y: 10)
            Button {
                // While Today's glass is cracked, the lifebuoy seals it by breathing.
                if tab == .home && store.glass(now: protection.now).look == .cracked { breathing = true } else { openHelpNow() }
            } label: {
                Image("obj_lifebuoy").resizable().scaledToFit().frame(width: 36, height: 36)
                    .frame(width: 62, height: 62)
                    .background(.ultraThinMaterial, in: Circle())
                    .background(Color(white: 0.19).opacity(0.78), in: Circle())
                    .overlay { Circle().strokeBorder(Color.white.opacity(0.18), lineWidth: 0.5) }
                    .shadow(color: .black.opacity(0.4), radius: 15, y: 10)
            }
            .buttonStyle(UPressStyle())
            .cpTourSpot(tab == .home ? 1 : nil)
            .accessibilityLabel(Text("u.home.helpNow"))
        }
        .frame(maxWidth: 560)
        // Like iOS's own tab bar: labels stop growing past a size, so they never wrap.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 14)
        .padding(.bottom, 2)
    }

    /// One restrained transition for the dock and every in-app link to another place.
    private func selectTab(_ next: Tab) {
        guard tab != next else { return }
        if reduceMotion {
            tab = next
        } else {
            withAnimation(.easeOut(duration: 0.22)) { tab = next }
        }
    }

    private func icon(_ tab: Tab) -> String { ["obj_sun", "obj_sprout", "obj_shield", "obj_people"][tab.rawValue] }

    // MARK: - Tools and sheets

    private func open(_ tool: UnrotTool) {
        switch tool {
        case .breathe: breathing = true
        case .focus: openFocus()
        case .notes: notesStart = nil; sheet = .notes
        case .instead: sheet = .instead
        case .checkIn: sheet = .checkIn
        case .hardMoment: sheet = .hard
        case .rules: sheet = .rule
        case .lock: sheet = .lock
        case .lines: sheet = .lines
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
                                 onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { treeMoment = store.driedMoment() } },
                                 onHelpNow: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { openHelpNow() } })
        case .instead:
            UnrotInsteadSheet(store: store, canClose: usage.configuration != nil,
                              onChooseApps: { sheet = .rule }) { startFocus(minutes: 15) }
        case .notes: UnrotNotesSheet(store: store, startDay: notesStart)
        case .lines: UnrotLinesSheet()
        case .focus:
            // Focus is full screen now (UnrotFocusView.swift): any older route here hands over to it.
            Color.clear.onAppear {
                sheet = nil
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { openFocus() }
            }
        case .more:
            UnrotMoreSheet(onHelpNow: { openHelpNow() }) { tool in
                // App rules live on Protect: land there, with the rule editor open.
                if tool == .rules { selectTab(.protect); sheet = .rule } else { open(tool) }
            }
        case .info: UnrotGivenBackInfo(store: store)
        case .helpNow:
            UnrotHelpNowSheet(store: store, canClose: usage.configuration != nil,
                              onBreathe: { breathing = true },
                              onCloseFeeds: { startFocus(minutes: 15) },
                              onHard: { sheet = .hard },
                              onStartInstead: { pick in DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { insteadRun = pick } })
        case .note: CPNotebookSheet(store: store, startOpen: noteStartsOpen)

        case .recap:
            if let recap = store.recap(now: protection.now) {
                UnrotWeekRecapSheet(recap: recap, forest: store.forest(now: protection.now),
                                    notes: recap.days.compactMap { UnrotFormat.date(fromKey: $0) }.reduce(0) { $0 + store.notes(on: $1).count },
                                    onPlan: { plan in
                                        // The plan opens the real thing: the rule editor (quiet hours) or the lock.
                                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { sheet = plan == .quiet ? .rule : .lock }
                                    }) { store.markRecapSeen(recap.weekKey) }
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
            // Unlure's own editor (UnrotSheets.swift); Hisn keeps the shared one.
            NavigationStack {
                UnrotRuleEditor(protection: protection, usage: usage, initialMode: ruleStart)
            }
            .preferredColorScheme(.dark)
        }
    }

    private func openFocus() {
        focusScreen = nil
        focusOpen = true
    }

    /// Focus, unlimited: close what the plan says, then keep the run. In the simulator (no Screen
    /// Time) debug builds keep the run alone, so every screen can be tried.
    private func startFocusRun(_ plan: FocusPlan) -> Bool {
        let run = FocusRun(plan: plan, start: Date().timeIntervalSince1970)
        var closed = UnrotScreenTime.startFocus(run, feeds: usage.configuration?.selection)
        #if DEBUG && targetEnvironment(simulator)
        closed = true
        #endif
        guard closed else { return false }
        store.startedFocus(run: run)
        UnrotFocusNotice.schedule(run)
        return true
    }

    private func changeFocusRun(_ run: FocusRun) {
        let moved = run.end != store.focusRun?.end
        store.changedFocus(run)
        if moved {
            UnrotScreenTime.rescheduleFocus(run)
            UnrotFocusNotice.schedule(run)
        }
    }

    private func finishFocusRun(_ ending: FocusLogEntry.Ending) -> FocusLogEntry? {
        let entry = store.finishFocus(ending: ending)
        UnrotScreenTime.endFocus()
        UnrotFocusNotice.cancel()
        return entry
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
        UnrotSafariExtension.shared.refresh()
        // The link with Safari: the lock reaches it, and its walk-aways water the tree.
        // A lock still waiting for Apple's time to confirm its end keeps Safari locked meanwhile.
        let lockUntil = protection.commitmentActive
            ? max(protection.commitment?.deadline ?? protection.now, protection.now.addingTimeInterval(3600)) : nil
        UnrotSafariExtension.shared.sync(lockUntil: lockUntil) {
            store.walkedAway()
        }
        store.settleSeeds(now: protection.now)
        usage.refresh(trustedNow: protection.trustedNow)
        if let run = store.focusRun {
            // A Focus that ended while Unlure was closed: log it and show its End card.
            if run.over(Date().timeIntervalSince1970) && !focusOpen,
               let entry = finishFocusRun(run.plan.kind == .open ? .auto : .complete) {
                focusScreen = .end(entry)
                sheet = nil
                focusOpen = true
            }
        } else if store.focusUntil > 0 && !store.focusActive {
            endFocus()
        }
        UnrotScreenTime.watchFeeds(usage.configuration)
        publishWidget()
        // New lines for the coming week, at the person's current times.
        if UserDefaults.standard.bool(forKey: ReminderScheduler.enabledKey) {
            let when = store.answers.when
            Task { await ReminderScheduler.reschedule(on: true, when: when) }
        }
        // The streak fire's evening line and its Live Activity follow today's run (BUILD-v2.md, 5).
        let fire = store.streakFire(now: protection.now)
        if UnlureFireSettings.evening {
            Task { await UnlureFireEvening.reschedule(on: true, run: fire.run) }
        }
        UnlureFireLive.sync(on: UnlureFireSettings.night || Self.debugFireLive, fire: fire, dayEndHour: store.dayEndHour, now: protection.now,
                            force: Self.debugFireLive)
        if pausePrompt == nil, !breathing, let request = usage.takePauseRequest() {
            pausePrompt = UnrotPausePrompt(request: request)
        }
        showMorningMoment()
    }

    /// The morning moment, once a day: never over Help now, a hard moment, Breathe or a closed page.
    private func showMorningMoment() {
        guard store.onboarded, store.tourSeen, treeMoment == nil, fireMoment == nil, !firePage, !fireQuick, pausePrompt == nil,
              !breathing, sheet == nil, !closedPage, !focusOpen else { return }
        // The fire first ("day streak!"), then yesterday's tree.
        if let fire = store.fireMomentToShow(now: protection.now) {
            fireMoment = fire
        } else if let moment = store.treeMomentToShow(now: protection.now) {
            treeMoment = moment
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
        let forest = store.forest()
        var snapshot = WidgetSnapshot(givenBack: store.givenBackMinutes, water: store.water.total, day: store.day(),
                                      crackedAt: store.crackedAt, sealedAt: store.sealedAt, brokenAt: store.brokenAt,
                                      sealedDay: store.sealedDay, night: facts.quietNow, updated: Date(),
                                      kind: forest.todayKind, planted: forest.planted, dayEnd: store.dayEndHour)
        let fire = store.streakFire(now: protection.now)
        snapshot.fireRun = fire.run
        snapshot.fireDay = fire.today
        snapshot.fireToday = fire.todayWill.rawValue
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
        // `-unrot-protected-moment`: the three adult switches read as on (the simulator cannot turn them on).
        if ProcessInfo.processInfo.arguments.contains("-unrot-protected-moment") {
            f.checked = true
            for pane in UnrotShieldFacts.counted { f.on[pane] = true }
        }
        #endif
        f.feedWatched = usage.configuration != nil
        f.listCount = protection.listCount
        f.customSites = protection.customSites.count
        f.ruleApps = usage.configuration.map { $0.selection.applicationTokens.count + $0.selection.categoryTokens.count } ?? 0
        return f
    }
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

    /// Focus, unlimited: closes what the plan says until the run's end (iOS's schedule never
    /// shorter than 15 minutes). Feeds are the rule's apps; "All but the basics" is every app but
    /// the ones the person picked once to stay open; "My list" is its own chosen set.
    /// Adult content stays closed by its own protection either way. False when nothing could close.
    static func startFocus(_ run: FocusRun, feeds: FamilyActivitySelection?) -> Bool {
        #if targetEnvironment(simulator)
        return false
        #else
        let store = focusStore
        switch run.plan.closes {
        case .feeds:
            guard let feeds, !(feeds.applicationTokens.isEmpty && feeds.categoryTokens.isEmpty) else { return false }
            shieldSelection(feeds)
        case .list:
            let list = UnrotFocusApps.list
            guard !(list.applicationTokens.isEmpty && list.categoryTokens.isEmpty && list.webDomainTokens.isEmpty) else { return false }
            shieldSelection(list)
        case .all:
            let basics = UnrotFocusApps.basics
            store.shield.applications = nil
            store.shield.applicationCategories = .all(except: basics.applicationTokens)
            store.shield.webDomainCategories = .all(except: basics.webDomainTokens)
        }
        guard schedule(run) else {
            focusStore.clearAllSettings()
            return false
        }
        return true
        #endif
    }

    /// A changed end ("+5 m", "Still here?"): the monitor lifts the shield at the new one.
    @discardableResult
    static func rescheduleFocus(_ run: FocusRun) -> Bool {
        #if targetEnvironment(simulator)
        return true
        #else
        return schedule(run)
        #endif
    }

    #if !targetEnvironment(simulator)
    private static func shieldSelection(_ selection: FamilyActivitySelection) {
        let store = focusStore
        store.shield.applications = selection.applicationTokens.isEmpty ? nil : selection.applicationTokens
        store.shield.applicationCategories = selection.categoryTokens.isEmpty ? nil : .specific(selection.categoryTokens)
        store.shield.webDomains = selection.webDomainTokens.isEmpty ? nil : selection.webDomainTokens
    }

    private static func schedule(_ run: FocusRun) -> Bool {
        let now = Date()
        let end = Date(timeIntervalSince1970: run.scheduleEnd(now: now.timeIntervalSince1970))
        let cal = Calendar.current
        let schedule = DeviceActivitySchedule(
            intervalStart: cal.dateComponents([.hour, .minute, .second], from: now),
            intervalEnd: cal.dateComponents([.hour, .minute, .second], from: end),
            repeats: false)
        do {
            let center = DeviceActivityCenter()
            center.stopMonitoring([.init(focusActivity)])
            try center.startMonitoring(.init(focusActivity), during: schedule)
            return true
        } catch {
            return false
        }
    }
    #endif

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
