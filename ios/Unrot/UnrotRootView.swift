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
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage(MobileProtectionPolicy.lockAttestationKey) private var lockAttestationData = Data()

    /// Four tabs (app v2): Shield and Rules are one tab, Protect.
    enum Tab: Int, CaseIterable { case home, progress, protect, you }
    enum Sheet: String, Identifiable { case checkIn, hard, instead, notes, focus, more, info, rule, lock, recap, helpNow, note; var id: String { rawValue } }

    @State private var tab: Tab = .home
    @State private var sheet: Sheet?
    @State private var breathing = false
    #if DEBUG
    /// Screenshots: `-unrot-canfocus` shows the Focus picker without chosen apps.
    static let debugFocus = ProcessInfo.processInfo.arguments.contains("-unrot-canfocus")
    #else
    static let debugFocus = false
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

    var body: some View {
        Group {
            if store.onboarded {
                main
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
        .fullScreenCover(item: $insteadRun) { pick in
            CPInsteadSession(pick: pick, store: store) { insteadRun = nil }
        }
        .fullScreenCover(item: $treeMoment) { moment in
            switch moment {
            case .planted, .willow:
                // The morning planting: yesterday's tree to the hill, today's seed into the glass.
                UnrotMorningCeremony(moment: moment, todayKind: store.forest(now: protection.now).todayKind,
                                     sprouted: store.treeStage(protection.now) > 0, onClose: { treeMoment = nil })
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
        .onOpenURL { url in
            guard let link = UnrotLink(url: url), store.onboarded else { return }
            sheet = nil
            switch link {
            case .home: tab = .home
            case .breathe: tab = .home; breathing = true
            case .notes: tab = .home; sheet = .notes
            case .checkin: tab = .home; sheet = .checkIn
            case .focus: tab = .home; sheet = .focus
            case .help: tab = .home; openHelpNow()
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
            if let i = args.firstIndex(of: "-unrot-tab"), args.indices.contains(i + 1),
               let next = ["home": Tab.home, "today": .home, "forest": .progress, "progress": .progress,
                           "protect": .protect, "shield": .protect, "rules": .protect, "you": .you][args[i + 1]] {
                tab = next
            }
            #endif
        }
        .onChange(of: scenePhase) { phase in if phase == .active { refresh() } }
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
    }

    // MARK: - Main

    private var main: some View {
        ZStack(alignment: .bottom) {
            tones.cv.ignoresSafeArea().animation(.easeInOut(duration: 0.45), value: tab)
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
                if tab == .home { helpBar }
                dock
            }
            .background { if tab == .home { helpFade } }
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
                      onShield: { tab = .protect }, onTool: open, onInfo: { sheet = .info },
                      onRecap: { sheet = .recap }, onProgress: { tab = .progress },
                      onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { treeMoment = store.driedMoment() } },
                      onMore: { sheet = .more },
                      held: tab != .home || treeMoment != nil || sheet != nil || breathing || closedPage || pausePrompt != nil)
            .background(UBackdrop(mood: backdropMood))
    }

    /// Shield and Rules together: adult content first, then the feeds.
    private var protect: some View {
        UnrotProtectPage(store: store, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice,
                         facts: facts, triesThisWeek: store.triesThisWeek(protection.now),
                         onRule: { sheet = .rule }, onFocus: { sheet = .focus })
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
                     lockDevice: lockDevice, language: $language, onTool: open, onHome: { tab = .home },
                     onProtect: { tab = .protect }, onMore: { sheet = .more })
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
                        tab = item
                    } label: {
                        VStack(spacing: 1) {
                            Image(icon(item)).resizable().scaledToFit().frame(width: 26, height: 26)
                                .saturation(tab == item ? 1 : 0.15).opacity(tab == item ? 1 : 0.7)
                                .accessibilityHidden(true)
                            Text(uKey("u.tab.", ["home", "progress", "protect", "you"][item.rawValue]))
                                .font(.system(size: 10.5, weight: .semibold))
                                .lineLimit(1).minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(tab == item ? tones.gold : Color(white: 0.87))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(tab == item ? Color.white.opacity(0.12) : .clear, in: Capsule())
                        .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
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
            if tab != .home { Button { openHelpNow() } label: {
                Image("obj_lifebuoy").resizable().scaledToFit().frame(width: 36, height: 36)
                    .frame(width: 62, height: 62)
                    .background(.ultraThinMaterial, in: Circle())
                    .background(Color(white: 0.19).opacity(0.78), in: Circle())
                    .overlay { Circle().strokeBorder(Color.white.opacity(0.18), lineWidth: 0.5) }
                    .shadow(color: .black.opacity(0.4), radius: 15, y: 10)
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text("u.home.helpNow")) }
        }
        .frame(maxWidth: 560)
        // Like iOS's own tab bar: labels stop growing past a size, so they never wrap.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 14)
        .padding(.bottom, 2)
    }

    private func icon(_ tab: Tab) -> String { ["obj_sun", "obj_sprout", "obj_shield", "obj_people"][tab.rawValue] }

    // MARK: - Tools and sheets

    private func open(_ tool: UnrotTool) {
        switch tool {
        case .breathe: breathing = true
        case .focus: sheet = .focus
        case .notes: notesStart = nil; sheet = .notes
        case .instead: sheet = .instead
        case .checkIn: sheet = .checkIn
        case .hardMoment: sheet = .hard
        case .rules: sheet = .rule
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
                                 onBroke: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { treeMoment = store.driedMoment() } },
                                 onHelpNow: { DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { openHelpNow() } })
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
                // App rules live on Protect: land there, with the rule editor open.
                if tool == .rules { tab = .protect; sheet = .rule } else { open(tool) }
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
            // The rule kinds as Unlure's painted objects, never line symbols.
            .environment(\.hnArt, ["pause.circle": "obj_pause", "hand.raised": "obj_hand",
                                    "hourglass": "obj_hourglass", "moon.stars": "obj_moon"])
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
        showMorningMoment()
    }

    /// The morning moment, once a day: never over Help now, a hard moment, Breathe or a closed page.
    private func showMorningMoment() {
        if store.onboarded, store.tourSeen, treeMoment == nil, pausePrompt == nil, !breathing, sheet == nil, !closedPage,
           let moment = store.treeMomentToShow(now: protection.now) {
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
        let snapshot = WidgetSnapshot(givenBack: store.givenBackMinutes, water: store.water.total, day: store.day(),
                                      crackedAt: store.crackedAt, sealedAt: store.sealedAt, brokenAt: store.brokenAt,
                                      sealedDay: store.sealedDay, night: facts.quietNow, updated: Date(),
                                      kind: forest.todayKind, planted: forest.planted, dayEnd: store.dayEndHour)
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
