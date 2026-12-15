import SwiftUI

// MARK: - First-open tour

/// The five places the first-open tour lights up, in order (concept: "First open: the tour").
enum TourSpot: Int, CaseIterable {
    case sprout, number, next, tools, breathe
    var titleKey: LocalizedStringKey { uKey("u.tour.title.", rawValue) }
    var bodyKey: LocalizedStringKey { uKey("u.tour.body.", rawValue) }
}

struct TourAnchors: PreferenceKey {
    static var defaultValue: [Int: Anchor<CGRect>] = [:]
    static func reduce(value: inout [Int: Anchor<CGRect>], nextValue: () -> [Int: Anchor<CGRect>]) {
        value.merge(nextValue()) { $1 }
    }
}

extension View {
    /// Marks this view as one stop of the first-open tour.
    func tourSpot(_ spot: TourSpot) -> some View {
        anchorPreference(key: TourAnchors.self, value: .bounds) { [spot.rawValue: $0] }
            .id("tour-\(spot.rawValue)")
    }
}

/// Dims the screen except one rounded spotlight, with a card that explains it.
/// Tap anywhere to go on; it never comes back unless asked for in You.
struct TourOverlay: View {
    let spot: TourSpot
    let rect: CGRect?
    let onNext: () -> Void
    let onSkip: () -> Void

    var body: some View {
        GeometryReader { geo in
            // `rect` is global; this overlay ignores the safe area, so its own origin is taken off.
            let origin = geo.frame(in: .global).origin
            let hole = (rect ?? .zero).offsetBy(dx: -origin.x, dy: -origin.y).insetBy(dx: -10, dy: -10)
            ZStack(alignment: .topLeading) {
                Path { p in
                    p.addRect(CGRect(origin: .zero, size: geo.size).insetBy(dx: -400, dy: -400))
                    if rect != nil { p.addRoundedRect(in: hole, cornerSize: CGSize(width: 26, height: 26)) }
                }
                .fill(Color.black.opacity(0.78), style: FillStyle(eoFill: true))
                .contentShape(Rectangle())
                .onTapGesture(perform: onNext)
                .accessibilityHidden(true)
                card
                    .frame(width: min(geo.size.width - 40, 380))
                    .position(x: geo.size.width / 2,
                              y: cardY(hole: hole, height: geo.size.height))
            }
        }
        .ignoresSafeArea()
        .transition(.opacity)
    }

    private func cardY(hole: CGRect, height: CGFloat) -> CGFloat {
        guard rect != nil else { return height / 2 }
        // Under the spotlight when there is room, above it otherwise.
        return hole.maxY + 110 < height - 40 ? hole.maxY + 100 : max(120, hole.minY - 100)
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(spot.titleKey).font(.uDisplay(21)).foregroundStyle(Color(red: 0.14, green: 0.09, blue: 0.03))
                .accessibilityAddTraits(.isHeader)
            Text(spot.bodyKey).font(.subheadline).foregroundStyle(Color(red: 0.14, green: 0.09, blue: 0.03).opacity(0.85))
                .fixedSize(horizontal: false, vertical: true)
            HStack {
                Text("u.tour.step \(spot.rawValue + 1) \(TourSpot.allCases.count)")
                    .font(.caption).foregroundStyle(Color(red: 0.49, green: 0.43, blue: 0.33))
                Spacer()
                if spot != TourSpot.allCases.last {
                    Button("u.tour.skip", action: onSkip).font(.footnote)
                        .foregroundStyle(Color(red: 0.49, green: 0.43, blue: 0.33))
                }
                Button(action: onNext) {
                    Text(spot == TourSpot.allCases.last ? "u.tour.done" : "u.tour.next")
                        .font(.footnote.weight(.bold)).foregroundStyle(Color(red: 1, green: 0.97, blue: 0.9))
                        .padding(.horizontal, 16).frame(minHeight: 36)
                        .background(Color(red: 0.14, green: 0.09, blue: 0.03), in: Capsule())
                }
            }
        }
        .padding(16)
        .background(Color(red: 1, green: 0.973, blue: 0.902), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .shadow(color: .black.opacity(0.5), radius: 20, y: 10)
        .accessibilityElement(children: .contain)
    }
}

// MARK: - Sparkles

private struct Sparkles: View {
    var body: some View {
        Canvas { context, size in
            var generator = SplitMix(seed: 7)
            for _ in 0..<40 {
                let x = Double(generator.next() % 1000) / 1000 * size.width
                let y = Double(generator.next() % 1000) / 1000 * size.height * 0.7
                let r = 1.5 + Double(generator.next() % 30) / 10
                context.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r, height: r)),
                             with: .color(UPalette.goldLight.opacity(0.4 + Double(generator.next() % 60) / 100)))
            }
        }
        .ignoresSafeArea()
    }
}

/// A fixed sequence, so the sparkles do not jump between redraws.
private struct SplitMix {
    var state: UInt64
    init(seed: UInt64) { state = seed }
    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
}

// MARK: - Share card

/// What a share card may say: the forest and today's tree, nothing else. Adult content, slips,
/// notes, check-ins and the reason never leave the phone (brainrot-positioning: private by default).
enum ShareCardContent {
    struct Lines: Equatable { let planted: Int; let stageKey: String; let first: Bool }
    static func lines(planted: Int, stage: Int) -> Lines {
        Lines(planted: max(0, planted), stageKey: TreeRuns.stageKeys[max(0, min(TreeRuns.lastStage, stage))], first: planted <= 0)
    }
}

/// The card as drawn into the shared image: "19 trees in my forest" and today's tree, or on the
/// first day "My first tree is growing". Today's tree is always drawn green: a dry day is private.
struct ShareCard: View {
    let planted: Int
    let stage: Int
    var kind = "oak"

    var body: some View {
        let lines = ShareCardContent.lines(planted: planted, stage: stage)
        let name = treeName
        VStack(spacing: 12) {
            Text(verbatim: "Unlure").font(.system(size: 22, weight: .bold, design: .serif)).foregroundStyle(UPalette.goldLight)
            TreeJarPicture(tree: .init(kind: kind, stage: stage)).frame(width: 300, height: 300)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 150))
            if lines.first {
                Text("u.share.first").font(.system(size: 30, weight: .semibold, design: .serif))
                    .foregroundStyle(UPalette.ink).multilineTextAlignment(.center)
            } else {
                Group {
                    if lines.planted == 1 { Text("u.share.treesOne") } else { Text("u.share.trees \(lines.planted)") }
                }
                .font(.system(size: 40, weight: .semibold, design: .serif)).foregroundStyle(UPalette.ink)
                Text("u.share.forest").font(.system(size: 17, weight: .medium)).foregroundStyle(UPalette.dim)
            }
            Text("u.share.today \(name)").font(.system(size: 17, weight: .semibold)).foregroundStyle(UPalette.goldLight)
        }
        .padding(36)
        .frame(width: 420, height: 620)
        .background(UBackdrop())
    }

    private var treeName: Text {
        let name = Text(uKey("u.wood.kind.", kind))
        let low = Text(uKey("u.tree.low.", kind))
        switch stage {
        case ..<1: return Text("u.tree.plaque.seed \(name)")
        case 1: return Text("u.tree.plaque.sprout \(name)")
        case 2: return Text("u.tree.plaque.sapling \(name)")
        case 3: return Text("u.tree.plaque.young \(low)")
        default: return Text("u.tree.plaque.full \(name)")
        }
    }

    /// The rendered picture, for ShareLink.
    @MainActor static func image(store: UnrotStore, now: Date = Date(), locale: Locale? = nil) -> Image {
        let forest = store.forest(now: now)
        let card = ShareCard(planted: forest.planted, stage: store.treeStage(now), kind: forest.todayKind)
            .environment(\.locale, locale ?? .current)
        let renderer = ImageRenderer(content: card)
        renderer.scale = 3
        return renderer.uiImage.map { Image(uiImage: $0) } ?? Image("glass_empty")
    }
}

/// A closed page: what someone sees in Unrot when Safari's block page sends them here.
/// The full ring, when they set Unrot up, their own reason, Breathe in gold, Back in stone.
/// Opening it records nothing; the hard-moment sheet is still where a crack is told.
struct UnrotClosedView: View {
    @ObservedObject var store: UnrotStore
    let onBreathe: () -> Void
    let onBack: () -> Void
    /// Start one of the person's "instead" picks (UnrotIdeasInstead.swift).
    var onStartInstead: ((CPInsteadPick) -> Void)? = nil

    private var reason: String? {
        let own = store.answers.reason.trimmingCharacters(in: .whitespacesAndNewlines)
        return own.isEmpty ? store.notes.first : own
    }

    private var startedText: String? {
        store.startedAt?.formatted(.dateTime.day().month(.abbreviated))
    }

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            RadialGradient(colors: [UPalette.gold.opacity(0.16), .clear], center: UnitPoint(x: 0.5, y: 0.28),
                           startRadius: 0, endRadius: 300)
                .ignoresSafeArea()
            VStack(spacing: 0) {
                ScrollView {
                    VStack(spacing: 14) {
                        ZStack {
                            Circle().fill(RadialGradient(colors: [UPalette.gold.opacity(0.22), .clear],
                                                         center: .center, startRadius: 0, endRadius: 110))
                                .frame(width: 220, height: 220)
                            Circle().stroke(UPalette.gold, lineWidth: 4).frame(width: 150, height: 150)
                            Image("obj_shield").resizable().scaledToFit().frame(width: 86, height: 86)
                        }
                        .frame(height: 200)
                        .accessibilityHidden(true)
                        Text("u.closed.title").font(.uDisplay(30, weight: .regular)).foregroundStyle(UPalette.ink)
                            .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
                        Group {
                            if let since = startedText {
                                Text("u.closed.since \(since)")
                            } else {
                                Text("u.closed.wave")
                            }
                        }
                        .font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                        .padding(.horizontal, 12)
                        if let note = store.futureNote {
                            // The note to future you as its notebook, open (UnrotIdeasNote.swift).
                            CPNotebook(name: store.answers.name, date: store.noteWrittenAt, text: note, startOpen: true, width: 270)
                                .padding(.top, 6)
                        } else if let reason {
                            VStack(alignment: .leading, spacing: 4) {
                                ULabel("u.closed.reason")
                                Text(verbatim: reason).font(.uDisplay(18, weight: .regular)).foregroundStyle(UPalette.ink)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                            .overlay(alignment: .leading) { Capsule().fill(UPalette.gold).frame(width: 3).padding(.vertical, 12) }
                            .padding(.top, 6)
                        }
                        if let onStartInstead {
                            let picks = CPInsteadPick.mine(store)
                            if !picks.isEmpty {
                                CPInsteadRow(picks: picks, onStart: onStartInstead).padding(.top, 10)
                            }
                        }
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 40)
                    .padding(.bottom, 12)
                }
                VStack(spacing: 10) {
                    UGoldButton(title: "u.closed.breathe", wide: true, action: onBreathe)
                    UPillButton(title: "u.closed.back", action: onBack)
                }
                .padding(.horizontal, 22)
                .padding(.bottom, 16)
            }
        }
        .preferredColorScheme(.dark)
    }
}

/// The tree's moments, full screen: yesterday's tree planted, a willow seed after a dry day, and
/// today's tree drying. Said plainly, without shame: only that day's tree dries, nothing planted is lost.
struct UnrotTreeMomentView: View {
    let moment: UnrotStore.TreeMoment
    let onClose: () -> Void
    var onShield: () -> Void = {}
    var onBreathe: () -> Void = {}
    var onNote: () -> Void = {}
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shown = false

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            RadialGradient(colors: [light.opacity(0.22), .clear], center: UnitPoint(x: 0.5, y: 0.34),
                           startRadius: 0, endRadius: 320).ignoresSafeArea()
            if case .planted = moment { Sparkles().opacity(shown ? 1 : 0).accessibilityHidden(true) }
            VStack(spacing: 14) {
                Spacer(minLength: 20)
                art
                    .scaleEffect(shown || reduceMotion ? 1 : 0.86)
                    .opacity(shown || reduceMotion ? 1 : 0)
                    .accessibilityHidden(true)
                title.font(.uDisplay(30, weight: .regular)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).padding(.horizontal, 24).accessibilityAddTraits(.isHeader)
                words.font(.subheadline).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).padding(.horizontal, 30)
                    .fixedSize(horizontal: false, vertical: true)
                chips.padding(.top, 4)
                Spacer(minLength: 20)
                VStack(spacing: 10) {
                    switch moment {
                    case .dried:
                        UGoldButton(title: "u.tree.dried.breathe", wide: true, action: onBreathe)
                        UPillButton(title: "u.tree.dried.note", action: onNote)
                        HStack(spacing: 18) {
                            Button(action: onShield) { Text("u.tree.dried.pane") }
                            Button(action: onClose) { Text("u.hard.notNow") }
                        }
                        .font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                        .buttonStyle(.plain).frame(minHeight: 40)
                    case .willow:
                        UGoldButton(title: "u.tree.willow.start", wide: true, action: onClose)
                    case .planted:
                        UGoldButton(title: "u.tree.planted.see", wide: true, action: onClose)
                    }
                }
                .padding(.horizontal, 22).padding(.bottom, 16)
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            if case .dried = moment {} else { UINotificationFeedbackGenerator().notificationOccurred(.success) }
            withAnimation(reduceMotion ? nil : .spring(response: 0.7, dampingFraction: 0.7)) { shown = true }
        }
    }

    private var light: Color {
        if case .dried = moment { return Color(white: 0.8) }
        return UPalette.gold
    }

    @ViewBuilder private var art: some View {
        switch moment {
        case .dried:
            TreeJarPicture(tree: .init(kind: "oak", stage: TreeRuns.lastStage, dry: true)).frame(width: 250, height: 250)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 125))
        case .willow:
            VStack(spacing: 10) {
                Image("tree_willow").resizable().scaledToFit().frame(maxWidth: 170)
                    .shadow(color: .black.opacity(0.6), radius: 8, y: 6)
                VStack(spacing: 2) {
                    Text("u.tree.willow.seed").font(.uDisplay(17)).foregroundStyle(UPalette.goldLight)
                    Text("u.tree.willow.kind").font(.caption).foregroundStyle(UPalette.dim)
                }
                .padding(.horizontal, 18).padding(.vertical, 8)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(UPalette.gold.opacity(0.35)) }
            }
        case .planted(let kind, _, _, let great):
            Image("tree_\(kind)").resizable().scaledToFit().frame(maxWidth: great ? 220 : 190)
                .shadow(color: UPalette.gold.opacity(0.4), radius: 30)
        }
    }

    private var title: Text {
        switch moment {
        case .dried: return Text("u.tree.dried.title")
        case .willow: return Text("u.tree.willow.title")
        case .planted(let kind, _, _, _):
            let name = Text(uKey("u.tree.low.", kind))
            return Text("u.tree.planted.title \(name)")
        }
    }

    private var words: Text {
        switch moment {
        case .dried(let planted, _):
            if planted <= 0 { return Text("u.tree.dried.bodyNone") }
            return planted == 1 ? Text("u.tree.dried.bodyOne") : Text("u.tree.dried.body \(planted)")
        case .willow(let planted):
            if planted <= 0 { return Text("u.tree.willow.bodyNone") }
            return planted == 1 ? Text("u.tree.willow.bodyOne") : Text("u.tree.willow.body \(planted)")
        case .planted(_, let planted, _, _):
            return Text("u.tree.planted.body \(planted)")
        }
    }

    @ViewBuilder private var chips: some View {
        switch moment {
        case .dried(let planted, let dry):
            HStack(spacing: 8) {
                TreeChip(text: planted == 1 ? Text("u.tree.chip.treesOne") : Text("u.tree.chip.trees \(planted)"))
                TreeChip(text: dry == 1 ? Text("u.tree.chip.dryOne") : Text("u.tree.chip.dry \(dry)"))
            }
        case .willow:
            EmptyView()
        case .planted(_, let planted, let inARow, let great):
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    TreeChip(text: planted == 1 ? Text("u.tree.chip.treesOne") : Text("u.tree.chip.trees \(planted)"))
                    TreeChip(text: inARow == 1 ? Text("u.tree.chip.rowOne") : Text("u.tree.chip.row \(inARow)"))
                }
                if great { TreeChip(text: Text("u.tree.chip.great"), gold: true) }
            }
        }
    }
}

/// The morning planting (premium pass 2026-11-29, section 2): the first open of a new day after a
/// finished one. The glass lifts, yesterday's tree rises and lands on the hill ("Tree 21 is
/// planted"), or after a dry day the dry tree leaves and a willow comes; then today's seed drops
/// in and the glass closes. About ten seconds; a tap anywhere skips to the end. A light tap of the
/// phone on the landing and on the seed. Reduce Motion: the same words in a plain crossfade.
struct UnrotMorningCeremony: View {
    /// `.planted` or `.willow`.
    let moment: UnrotStore.TreeMoment
    /// Today's kind (a willow after a dry day).
    let todayKind: String
    /// Today's tree has already sprouted (opened after 9 am).
    var sprouted = false
    /// Today's stage (0 seed ... 4 full tree), for the picture that drops into the glass.
    var stage = 0
    let onClose: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var phase = 0
    @State private var runner: Task<Void, Never>?
    /// Before the ceremony: "Last night's tree is waiting." under a soft lamp, until the person
    /// holds the Lift ring (the 2 Dec morning ritual). Tapping elsewhere does nothing yet.
    @State private var waiting = true
    @State private var lifting = false

    /// 0 still, 1 the glass lifts, 2 the tree rises, 3 it lands on the hill, 4 the hill fades,
    /// 5 the seed drops in, 6 the glass closes, 7 today's seed and Start today.
    private static let last = 7

    private var planted: (kind: String, count: Int, inARow: Int, great: Bool)? {
        if case .planted(let kind, let count, let inARow, let great) = moment { return (kind, count, inARow, great) }
        return nil
    }

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width - 70, 300, geo.size.height * 0.4)
            ZStack {
                UPalette.base.ignoresSafeArea()
                RadialGradient(colors: [UPalette.gold.opacity(0.2), .clear], center: UnitPoint(x: 0.5, y: 0.55),
                               startRadius: 0, endRadius: 340).ignoresSafeArea()
                // The lamp over the jar while it waits.
                LinearGradient(colors: [UPalette.goldLight.opacity(0.10), .clear], startPoint: .top, endPoint: .bottom)
                    .mask(Trapezoid().frame(width: geo.size.width * 0.9))
                    .ignoresSafeArea()
                    .opacity(waiting ? 1 : 0)
                    .accessibilityHidden(true)
                VStack(spacing: 0) {
                    ZStack(alignment: .top) {
                        hill.frame(height: min(150, geo.size.height * 0.2)).padding(.horizontal, 18).padding(.top, 10)
                        waitingWords.padding(.top, 24).opacity(waiting ? 1 : 0).accessibilityHidden(!waiting)
                    }
                    Spacer(minLength: 6)
                    headline.frame(minHeight: 92, alignment: .bottom).padding(.horizontal, 24)
                    jar(side).frame(width: side, height: side)
                        .background {
                            Circle().fill(RadialGradient(colors: [UPalette.gold.opacity(waiting ? 0.30 : 0), .clear],
                                                         center: .center, startRadius: 0, endRadius: side * 0.55))
                                .frame(width: side * 1.2, height: side * 1.2)
                        }
                    ZStack {
                        under.frame(minHeight: 64, alignment: .top).padding(.horizontal, 24)
                        liftRing.opacity(waiting ? 1 : 0).allowsHitTesting(waiting).accessibilityHidden(!waiting)
                    }
                    Spacer(minLength: 6)
                    UGoldButton(title: "u.tree.willow.start", wide: true, action: onClose)
                        .opacity(phase >= Self.last ? 1 : 0)
                        .allowsHitTesting(phase >= Self.last)
                        .accessibilityHidden(phase < Self.last)
                        .padding(.horizontal, 22).padding(.bottom, 16)
                }
            }
            .contentShape(Rectangle())
            .onTapGesture { if !waiting { skip() } }
        }
        .preferredColorScheme(.dark)
        .onAppear(perform: arrive)
        .onDisappear { runner?.cancel() }
        .accessibilityAction(named: Text("u.cer.skip")) { skip() }
    }

    // MARK: The hill, where yesterday's tree lands

    private var hill: some View {
        let shown = phase >= 2 && phase <= 3
        let landed = phase == 3
        return ZStack {
            Image("wood_hill").resizable().scaledToFill()
            if let planted {
                GeometryReader { geo in
                    let h = geo.size.height * (planted.great ? 0.5 : 0.4)
                    Image("tree_\(planted.kind)").resizable().scaledToFit().frame(height: h)
                        .background {
                            if planted.great {
                                Circle().fill(RadialGradient(colors: [UPalette.goldLight.opacity(0.55), .clear],
                                                             center: .center, startRadius: 0, endRadius: h * 0.8))
                                    .frame(width: h * 1.6, height: h * 1.6)
                            }
                        }
                        .shadow(color: .black.opacity(0.55), radius: 4, y: 3)
                        .scaleEffect(landed || reduceMotion ? 1 : 0.6, anchor: .bottom)
                        .offset(y: landed || reduceMotion ? 0 : -30)
                        .opacity(landed ? 1 : 0)
                        .position(x: geo.size.width * 0.58, y: geo.size.height * 0.42)
                }
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .opacity(shown ? 1 : 0)
        .offset(y: shown || reduceMotion ? 0 : -10)
        .accessibilityHidden(true)
    }

    // MARK: The words

    @ViewBuilder private var headline: some View {
        ZStack(alignment: .bottom) {
            VStack(spacing: 4) {
                if let planted {
                    Text("u.cer.planted \(planted.count)")
                } else {
                    Text("u.tree.willow.title")
                }
            }
            .font(.uDisplay(30, weight: .regular)).foregroundStyle(UPalette.ink)
            .opacity(phase == 3 ? 1 : 0)
            .accessibilityHidden(phase != 3)
            Text("u.cer.seedTitle").font(.uDisplay(30, weight: .regular)).foregroundStyle(UPalette.ink)
                .opacity(phase >= Self.last ? 1 : 0)
                .accessibilityHidden(phase < Self.last)
        }
        .multilineTextAlignment(.center)
        .padding(.bottom, 6)
        .accessibilityAddTraits(.isHeader)
    }

    @ViewBuilder private var under: some View {
        let name = Text(uKey("u.wood.kind.", todayKind))
        let sprout = (Calendar.current.date(bySettingHour: TreeRuns.stageHour(1), minute: 0, second: 0, of: Date()) ?? Date())
            .formatted(.dateTime.hour())
        ZStack(alignment: .top) {
            Group {
                if let planted {
                    HStack(spacing: 8) {
                        TreeChip(text: planted.inARow == 1 ? Text("u.tree.chip.rowOne") : Text("u.tree.chip.row \(planted.inARow)"))
                        if planted.great { TreeChip(text: Text("u.tree.chip.great"), gold: true) }
                    }
                } else {
                    VStack(spacing: 6) {
                        Text("u.cer.willowSub").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                        willowWords.font(.footnote).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .multilineTextAlignment(.center)
                }
            }
            .opacity(phase == 3 ? 1 : 0)
            .accessibilityHidden(phase != 3)
            Group {
                if sprouted { Text("u.cer.seedLineLate \(name) \(sprout)") } else { Text("u.cer.seedLine \(name) \(sprout)") }
            }
            .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
            .multilineTextAlignment(.center)
            .padding(.top, 10)
            .opacity(phase >= Self.last ? 1 : 0)
            .accessibilityHidden(phase < Self.last)
        }
    }

    private var willowWords: Text {
        guard case .willow(let count) = moment else { return Text(verbatim: "") }
        if count <= 0 { return Text("u.tree.willow.bodyNone") }
        return count == 1 ? Text("u.tree.willow.bodyOne") : Text("u.tree.willow.body \(count)")
    }

    // MARK: The glass

    private func jar(_ side: CGFloat) -> some View {
        let leaving = Tree(kind: planted?.kind ?? "oak", dry: planted == nil)
        let treeScale = leaving.dry ? 0.36 : 0.40
        // today's own tree at its stage (design/unlure-forest-ux-2026-12-13), on the grown trees' disc
        let seedScale = 0.40
        let lidUp = !reduceMotion && phase >= 1 && phase <= 5
        let rise: (y: CGFloat, scale: CGFloat, opacity: Double) = reduceMotion
            ? (0, 1, phase >= 3 ? 0 : 1)
            : phase < 2 ? (0, 1, 1) : phase == 2 ? (-side * 0.62, 0.55, 1) : (-side * 1.1, 0.18, 0)
        let seedIn = phase >= 5
        // Only the glass fades at its edges: the rising tree and the lifted lid may leave the jar.
        let fade = EllipticalGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.5),
                                              .init(color: .black.opacity(0.45), location: 0.78), .init(color: .clear, location: 1)],
                                      center: UnitPoint(x: 0.5, y: 0.51), startRadiusFraction: 0, endRadiusFraction: 0.5)
        return ZStack(alignment: .topLeading) {
            Image("glass_empty").resizable().scaledToFill().frame(width: side, height: side).mask(fade)
            Image(leaving.dry ? "tree_dry" : "tree_\(leaving.kind)").resizable().scaledToFit()
                .frame(width: side * treeScale, height: side * treeScale)
                .saturation(leaving.dry ? 0.7 : 1)
                .shadow(color: .black.opacity(0.4), radius: 6, y: 4)
                .scaleEffect(rise.scale, anchor: .bottom)
                .offset(x: side * (0.5 - treeScale / 2), y: side * (0.735 - treeScale) + rise.y)
                .opacity(rise.opacity)
            Image(TreeRuns.treeArt(kind: todayKind, stage: stage)).resizable().scaledToFit()
                .frame(width: side * seedScale, height: side * seedScale)
                .shadow(color: .black.opacity(0.35), radius: 3, y: 2)
                .offset(x: side * (0.5 - seedScale / 2),
                        y: side * (0.735 - seedScale) + (seedIn || reduceMotion ? 0 : -side * 0.7))
                .opacity(seedIn ? 1 : 0)
            Image("glass_dome").resizable().scaledToFill().frame(width: side, height: side)
                .mask(fade)
                .blendMode(.screen)
                .opacity(lidUp ? 0.25 : 0.55)
                .offset(y: lidUp ? -side * 0.3 : 0)
        }
        .frame(width: side, height: side)
        .accessibilityHidden(true)
    }

    private struct Tree { let kind: String; let dry: Bool }

    // MARK: Waiting for the lift

    private var waitingWords: some View {
        VStack(spacing: 10) {
            Text(verbatim: BVT.morningEyebrow.uppercased()).font(.caption.weight(.medium)).tracking(3.2)
                .foregroundStyle(UPalette.dim)
            (Text(verbatim: BVT.morningTitleA) + Text(verbatim: BVT.morningTitleB).foregroundColor(UPalette.goldLight))
                .font(.uDisplay(32, weight: .regular)).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
        }
        .padding(.horizontal, 28)
        .frame(maxWidth: .infinity)
    }

    /// Hold the ring for a moment: it fills gold, then the glass lifts.
    private var liftRing: some View {
        ZStack {
            Circle().fill(Color.white.opacity(0.04))
            Circle().strokeBorder(UPalette.gold.opacity(0.55), lineWidth: 1.2)
            Circle().trim(from: 0, to: lifting ? 1 : 0)
                .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                .rotationEffect(.degrees(-90)).padding(1.5)
            Text(verbatim: BVT.morningLift).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
        }
        .frame(width: 92, height: 92)
        .scaleEffect(lifting ? 1.06 : 1)
        .contentShape(Circle())
        .onLongPressGesture(minimumDuration: 0.9, maximumDistance: 40) {
            lift()
        } onPressingChanged: { pressing in
            withAnimation(pressing ? .linear(duration: 0.9) : .easeOut(duration: 0.25)) { lifting = pressing }
            if pressing { UIImpactFeedbackGenerator(style: .soft).impactOccurred() }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: BVT.morningLift))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { lift() }
    }

    private func lift() {
        guard waiting else { return }
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        withAnimation(.easeOut(duration: 0.5)) { waiting = false; lifting = false }
        run()
    }

    private func arrive() {
        if UIAccessibility.isVoiceOverRunning { waiting = false; phase = Self.last; return }
        #if DEBUG
        // Screenshots: `-unrot-ceremony-hold N` runs straight to a phase, past the lift.
        if ProcessInfo.processInfo.arguments.contains("-unrot-ceremony-hold") { waiting = false; run() }
        #endif
    }

    // MARK: Running it

    private func run() {
        guard runner == nil, phase == 0 else { return }
        if UIAccessibility.isVoiceOverRunning { phase = Self.last; return }
        var steps: [(Double, Int)] = reduceMotion
            ? [(1.0, 3), (3.4, 5), (1.4, 7)]
            : [(0.9, 1), (1.0, 2), (1.1, 3), (2.6, 4), (0.5, 5), (0.9, 6), (0.7, 7)]
        #if DEBUG
        // Screenshots: `-unrot-ceremony-hold 3` stops the ceremony at one phase.
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: "-unrot-ceremony-hold"), args.indices.contains(i + 1), let hold = Int(args[i + 1]) {
            steps = steps.filter { $0.1 <= hold }
        }
        #endif
        runner = Task { @MainActor in
            for (wait, next) in steps {
                try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000))
                if Task.isCancelled { return }
                advance(to: next)
            }
        }
    }

    private func advance(to next: Int) {
        let animation: Animation = reduceMotion ? .easeInOut(duration: 0.8)
            : next == 2 || next == 3 ? .easeInOut(duration: 1.0)
            : next == 5 ? .spring(response: 0.55, dampingFraction: 0.62)
            : .easeInOut(duration: 0.7)
        withAnimation(animation) { phase = next }
        // On the landing and on the seed.
        if next == 3 && planted != nil { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
        if next == 5 {
            DispatchQueue.main.asyncAfter(deadline: .now() + (reduceMotion ? 0 : 0.35)) {
                UIImpactFeedbackGenerator(style: .light).impactOccurred()
            }
        }
    }

    private func skip() {
        guard phase < Self.last else { return }
        runner?.cancel()
        withAnimation(.easeOut(duration: 0.45)) { phase = Self.last }
    }
}

/// The lamp's beam: narrow at the top, wide at the bottom.
private struct Trapezoid: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.midX - r.width * 0.16, y: r.minY))
            p.addLine(to: CGPoint(x: r.midX + r.width * 0.16, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX, y: r.minY + r.height * 0.62))
            p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.height * 0.62))
            p.closeSubpath()
        }
    }
}

/// A small rounded label: "13 trees", "5 days in a row", "Sealed with gold".
struct TreeChip: View {
    let text: Text
    var gold = false

    var body: some View {
        text.font(.footnote.weight(.semibold)).foregroundStyle(gold ? UPalette.goldLight : UPalette.ink)
            .lineLimit(1).minimumScaleFactor(0.8)
            .padding(.horizontal, 12).padding(.vertical, 6)
            .background(gold ? UPalette.gold.opacity(0.14) : Color.white.opacity(0.07), in: Capsule())
            .overlay { Capsule().strokeBorder(gold ? UPalette.gold.opacity(0.6) : Color.white.opacity(0.1)) }
    }
}

/// The forest, a tree a day (premium Forest, design/unlure-forest-ux-2026-12-13): the level as the
/// title over the night sky with share and "?" beside it; the painted hill, full width, with the
/// range's trees (oldest at the back, newest in front, today's growing tree in front, the path
/// clear), fireflies and a slow light over the crest; and Week / Month / All on glass under it.
/// Which days stand on the hill comes from `ForestRange`, as the number and the calendar under it.
/// A tapped tree shows its day in a bubble, and the bubble opens the day. Day one: a dashed spot.
struct UnrotForestCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    /// Week, Month or All (`ForestRange`); Month and All may carry the Plus key.
    @Binding var range: Int
    /// Month: the month shown, as months back from today's.
    var monthsBack = 0
    var keyed: (Int) -> Bool = { _ in false }
    var onKey: (Int) -> Void = { _ in }
    var onOpenDay: (Date) -> Void = { _ in }
    /// Beside the level title: Forest's share and "?".
    var titleTrailing: AnyView? = nil
    @Environment(\.uTones) private var t
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The day whose tree shows its bubble.
    @State private var picked: Int?
    /// The hill's trees have grown in (they replay each time Forest opens).
    @State private var grown = false
    @State private var glowing = false
    @State private var onScreen = false
    @Namespace private var pill

    /// One tree on the hill.
    private struct Place: Identifiable {
        let id: Int
        let art: String
        let factor: CGFloat
        let today: Bool
        let dry: Bool
        let sealed: Bool
        let great: Bool
        let note: Text
    }

    var body: some View {
        let forest = store.forest(now: now)
        let dayOne = forest.trees.isEmpty && !forest.todayDry
        VStack(spacing: 0) {
            level(forest).padding(.horizontal, 20).padding(.top, 8)
            hill(forest, dayOne: dayOne).padding(.top, 4)
            rangePill.padding(.top, -12)
            if dayOne { dayOneCard(forest.todayKind).padding(.horizontal, 16).padding(.top, 18) }
        }
        .background { sky }
        .onAppear {
            onScreen = true
            if reduceMotion { grown = true } else {
                DispatchQueue.main.async { grown = true }
                withAnimation(.easeInOut(duration: 3).repeatForever(autoreverses: true)) { glowing = true }
            }
        }
        .onDisappear { grown = false; glowing = false; onScreen = false }
        .onChange(of: range) { _ in picked = nil }
        .onChange(of: monthsBack) { _ in picked = nil }
    }

    // MARK: The level

    private func level(_ forest: TreeRuns.Forest) -> some View {
        let planted = forest.planted
        let level = TreeRuns.level(planted)
        let floor = TreeRuns.levelFloor(planted)
        let next = TreeRuns.nextLevelAt(planted)
        let part = next.map { Double(planted - floor) / Double(max(1, $0 - floor)) } ?? 1
        let nextName = Text(uKey("u.forest.levelLow.", level + 1))
        return HStack(alignment: .top, spacing: 6) {
            VStack(alignment: .leading, spacing: 8) {
                Text(uKey("u.forest.level.", level)).font(.uDisplay(32)).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                HStack(spacing: 8) {
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.12))
                        Capsule().fill(t.gold).frame(width: max(3, 96 * min(1, max(0, part))))
                    }
                    .frame(width: 96, height: 3)
                    .accessibilityHidden(true)
                    Group {
                        if let next {
                            if planted == 1 { Text("u.forest.levelSubOne \(nextName) \(next)") }
                            else { Text("u.forest.levelSub \(planted) \(nextName) \(next)") }
                        } else {
                            Text("u.forest.levelSubLast \(planted)")
                        }
                    }
                    .font(.system(size: 12)).foregroundStyle(UPalette.dim)
                    .lineLimit(1).minimumScaleFactor(0.8)
                }
            }
            Spacer(minLength: 4)
            if let titleTrailing { titleTrailing }
        }
        .accessibilityElement(children: titleTrailing == nil ? .combine : .contain)
    }

    /// The night over the hill, fading into the page above and below.
    private var sky: some View {
        let night = Color(red: 0.071, green: 0.047, blue: 0.02)
        return LinearGradient(stops: [.init(color: night.opacity(0), location: 0), .init(color: night, location: 0.18),
                                      .init(color: night, location: 0.72), .init(color: night.opacity(0), location: 1)],
                              startPoint: .top, endPoint: .bottom)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }

    // MARK: The hill

    /// The range's finished trees (the newest `ForestRange.hillMax`), then today's growing tree.
    private func places(_ forest: TreeRuns.Forest, dayOne: Bool) -> [Place] {
        let monthOf = ForestRange.monthFirst(forest.today, adding: -monthsBack)
        var out = ForestRange.hill(ForestRange.days(forest, range: range, monthOf: monthOf)).map { tree in
            Place(id: tree.day, art: TreeRuns.treeArt(kind: tree.kind, stage: TreeRuns.lastStage, dry: tree.dry),
                  factor: tree.dry ? 0.82 : tree.great ? 1.3 : 1, today: false, dry: tree.dry,
                  sealed: tree.sealed && !tree.dry, great: tree.great, note: note(tree))
        }
        if !dayOne && ForestRange.hasToday(forest, range: range, monthOf: monthOf) {
            let stage = store.treeStage(now)
            out.append(Place(id: forest.today, art: TreeRuns.treeArt(kind: forest.todayKind, stage: stage, dry: forest.todayDry),
                             factor: forest.todayDry ? 0.82 : 1, today: true, dry: forest.todayDry,
                             sealed: forest.todaySealed && !forest.todayDry, great: false,
                             note: forest.todayDry ? Text("u.tree.title.rest") : treePlaque(kind: forest.todayKind, stage: stage)))
        }
        return out
    }

    private func note(_ tree: TreeRuns.Tree) -> Text {
        if tree.dry { return Text("u.forest.legend.dry") }
        if tree.sealed { return Text("u.forest.legend.sealed") }
        if tree.kind == TreeRuns.willow { return Text("u.forest.legend.willow") }
        return Text(uKey("u.wood.kind.", tree.kind))
    }

    private func hill(_ forest: TreeRuns.Forest, dayOne: Bool) -> some View {
        let list = places(forest, dayOne: dayOne)
        let token = "\(range)-\(monthsBack)"
        return Color.clear
            .aspectRatio(1.25, contentMode: .fit)
            .overlay {
                GeometryReader { geo in
                    let w = geo.size.width, h = geo.size.height
                    let spots = ForestHill.spots(count: dayOne ? 1 : list.count)
                    ZStack(alignment: .topLeading) {
                        Image("wood_hill").resizable().frame(width: w, height: h)
                            .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.12),
                                                         .init(color: .black, location: 0.8), .init(color: .clear, location: 1)],
                                                 startPoint: .top, endPoint: .bottom))
                            .accessibilityHidden(true)
                        crestGlow(w: w, h: h)
                        if dayOne {
                            ghost.position(x: w * spots[0].x, y: h * spots[0].y - 40)
                        } else {
                            ForEach(Array(list.enumerated()), id: \.element.id) { k, place in
                                let spot = spots[k]
                                let side = w * 0.105 * spot.scale * place.factor * 1.3
                                hillTree(place, side: side, order: k)
                                    .position(x: w * spot.x, y: h * spot.y - side * 0.4)
                                    .zIndex(spot.y)
                                    .id("\(token)-\(place.id)")
                                    .transition(.asymmetric(
                                        insertion: .scale(scale: 0.2, anchor: .bottom).combined(with: .opacity)
                                            .animation(reduceMotion ? nil : .spring(response: 0.55, dampingFraction: 0.6).delay(0.1 + Double(k) * 0.04)),
                                        removal: .opacity.animation(.easeOut(duration: 0.2))))
                            }
                            if let picked, let k = list.firstIndex(where: { $0.id == picked }), spots.indices.contains(k) {
                                let side = w * 0.105 * spots[k].scale * list[k].factor * 1.3
                                bubble(list[k])
                                    .position(x: min(w - 84, max(84, w * spots[k].x)), y: h * spots[k].y - side * 0.92 - 30)
                                    .zIndex(10)
                                    .transition(.scale(scale: 0.85, anchor: .bottom).combined(with: .opacity))
                            }
                        }
                        fireflies(w: w, h: h)
                    }
                }
            }
    }

    private func hillTree(_ place: Place, side: CGFloat, order: Int) -> some View {
        let isPicked = picked == place.id
        return Button {
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.22)) { picked = isPicked ? nil : place.id }
            UISelectionFeedbackGenerator().selectionChanged()
        } label: {
            Image(place.art).resizable().scaledToFit()
                .frame(width: side, height: side)
                .saturation(place.dry ? 0.6 : 1)
                .modifier(ForestSway(duration: 5.5 + Double(order % 4) * 0.7, still: reduceMotion))
                .shadow(color: isPicked ? Color(red: 1, green: 0.843, blue: 0.55).opacity(0.85) : .clear, radius: 10)
                .background(alignment: .bottom) {
                    ZStack {
                        Ellipse().fill(RadialGradient(colors: [.black.opacity(0.6), .clear], center: .center, startRadius: 0, endRadius: side * 0.36))
                            .frame(width: side * 0.7, height: side * 0.18)
                        if place.sealed {
                            Ellipse().strokeBorder(t.gold, lineWidth: 1.5)
                                .frame(width: side * 0.76, height: side * 0.2)
                                .shadow(color: t.gold.opacity(0.7), radius: 4)
                        }
                    }
                    .offset(y: -side * 0.01)
                }
                .background {
                    if place.today || isPicked || place.great {
                        Ellipse().fill(RadialGradient(colors: [Color(red: 1, green: 0.867, blue: 0.588).opacity(place.great && !isPicked ? 0.5 : isPicked ? 0.55 : 0.4), .clear],
                                                      center: .center, startRadius: 0, endRadius: side * 0.85))
                            .frame(width: side * 1.7, height: side * 1.5)
                            .modifier(ForestBreathe(still: reduceMotion || !place.today || isPicked))
                    }
                }
                .overlay(alignment: .top) {
                    if place.today {
                        Text("u.forest.legend.today").font(.system(size: 10, weight: .bold)).foregroundStyle(UPalette.onGold)
                            .padding(.horizontal, 6).padding(.vertical, 3)
                            .background(t.gold, in: RoundedRectangle(cornerRadius: 7, style: .continuous))
                            .fixedSize()
                            .offset(y: side * 0.9)
                    }
                }
                .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .modifier(GrowIn(grown: grown, order: order, still: reduceMotion))
        .accessibilityLabel(Text(verbatim: dateText(place.id) + ", ") + place.note)
        .accessibilityAddTraits(isPicked ? .isSelected : [])
    }

    /// The picked tree's day; a tap opens it.
    private func bubble(_ place: Place) -> some View {
        Button { onOpenDay(TreeRuns.date(ofDay: place.id)) } label: {
            HStack(spacing: 8) {
                VStack(spacing: 1) {
                    Text(verbatim: TreeRuns.date(ofDay: place.id).formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)))
                        .font(.system(size: 13, weight: .bold)).foregroundStyle(UPalette.ink)
                    place.note.font(.system(size: 12)).foregroundStyle(t.gold)
                }
                .lineLimit(1)
                Image(systemName: "chevron.forward").font(.system(size: 10, weight: .bold)).foregroundStyle(UPalette.dim)
            }
            .fixedSize()
            .padding(.horizontal, 12).padding(.vertical, 7)
            .background(Color(red: 0.094, green: 0.086, blue: 0.078).opacity(0.92), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(t.gold.opacity(0.35), lineWidth: 1) }
            .shadow(color: .black.opacity(0.5), radius: 12, y: 10)
        }
        .buttonStyle(UPressStyle())
    }

    /// A slow light over the crest of the hill.
    private func crestGlow(w: CGFloat, h: CGFloat) -> some View {
        Ellipse()
            .fill(RadialGradient(colors: [Color(red: 1, green: 0.808, blue: 0.47).opacity(0.42), Color(red: 1, green: 0.706, blue: 0.314).opacity(0)],
                                 center: UnitPoint(x: 0.5, y: 0.7), startRadius: 0, endRadius: w * 0.24))
            .frame(width: w * 0.51, height: h * 0.385)
            .position(x: w / 2, y: h * 0.21)
            .opacity(reduceMotion ? 0.75 : glowing ? 0.95 : 0.55)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }

    /// Fireflies drifting up from the grass (still under Reduce Motion).
    private func fireflies(w: CGFloat, h: CGFloat) -> some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion || !onScreen)) { context in
            Canvas { ctx, size in
                let time = context.date.timeIntervalSinceReferenceDate
                for fly in Self.flies {
                    let p = (time + fly.delay).truncatingRemainder(dividingBy: fly.period) / fly.period
                    let ease = p < 0.5 ? 2 * p * p : 1 - pow(-2 * p + 2, 2) / 2
                    let alpha = p < 0.2 ? p / 0.2 : max(0, 1 - (p - 0.2) / 0.8)
                    let x = fly.x * size.width + fly.dx * ease, y = fly.y * size.height + fly.dy * ease
                    let r = fly.r
                    ctx.fill(Path(ellipseIn: CGRect(x: x - r * 3, y: y - r * 3, width: r * 6, height: r * 6)),
                             with: .radialGradient(Gradient(colors: [Color(red: 1, green: 0.824, blue: 0.47).opacity(0.7 * alpha), .clear]),
                                                   center: CGPoint(x: x, y: y), startRadius: 0, endRadius: r * 3))
                    ctx.fill(Path(ellipseIn: CGRect(x: x - r / 2, y: y - r / 2, width: r, height: r)),
                             with: .color(Color(red: 1, green: 0.851, blue: 0.541).opacity(alpha)))
                }
            }
        }
        .frame(width: w, height: h)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private static let flies: [(x: Double, y: Double, dx: Double, dy: Double, period: Double, delay: Double, r: Double)] = [
        (0.10, 0.60, 18, -40, 7, 0, 4), (0.31, 0.44, -22, -52, 9, 1.5, 3), (0.54, 0.70, 26, -34, 8, 3, 3),
        (0.77, 0.51, -14, -46, 10, 0.8, 4), (0.90, 0.73, 16, -30, 7.5, 4, 3), (0.45, 0.28, -20, -38, 9.5, 2.2, 3),
    ]

    /// Day one: a dashed spot on the hill where tonight's tree will stand.
    private var ghost: some View {
        Text("u.forest.ghost").font(.caption.weight(.semibold)).foregroundStyle(t.gold)
            .frame(width: 64, height: 80)
            .background {
                RoundedRectangle(cornerRadius: 30, style: .continuous)
                    .strokeBorder(t.gold.opacity(0.65), style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            }
            .modifier(TodayGlow(gold: t.gold, still: reduceMotion))
    }

    private func dayOneCard(_ kind: String) -> some View {
        let name = Text(uKey("u.tree.low.", kind))
        return VStack(alignment: .leading, spacing: 3) {
            Text("u.forest.dayOneTitle").font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
            Text("u.forest.dayOneBody \(name)").font(.footnote).foregroundStyle(t.mut)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.gold.opacity(0.55), lineWidth: 1) }
        .accessibilityElement(children: .combine)
    }

    // MARK: Week, Month, All on glass

    private var rangePill: some View {
        HStack(spacing: 0) {
            ForEach(0..<3, id: \.self) { i in
                let on = i == range
                let key = keyed(i)
                Button {
                    guard !on else { return }
                    if key { onKey(i); return }
                    UISelectionFeedbackGenerator().selectionChanged()
                    withAnimation(reduceMotion ? nil : .spring(response: 0.4, dampingFraction: 0.72)) { range = i }
                } label: {
                    Text(LocalizedStringKey(["u.pr.week", "u.pr.month", "u.pr.all"][i]))
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(on ? UPalette.onGold : UPalette.dim)
                        .lineLimit(1).minimumScaleFactor(0.75)
                        .padding(.horizontal, 4)
                        .frame(width: 78, height: 38)
                        .background {
                            if on {
                                Capsule().fill(LinearGradient(colors: [Color(red: 0.945, green: 0.843, blue: 0.612), Color(red: 0.851, green: 0.71, blue: 0.396)],
                                                              startPoint: .top, endPoint: .bottom))
                                    .shadow(color: t.gold.opacity(0.35), radius: 7, y: 4)
                                    .matchedGeometryEffect(id: "pill", in: pill)
                            }
                        }
                        .overlay(alignment: .topTrailing) {
                            if key { PlusKeyBadge(size: 18).offset(x: -2, y: -7) }
                        }
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .padding(4)
        .background(.ultraThinMaterial, in: Capsule())
        .background(Color(red: 0.11, green: 0.102, blue: 0.094).opacity(0.72), in: Capsule())
        .overlay { Capsule().strokeBorder(Color.white.opacity(0.08), lineWidth: 1) }
        .shadow(color: .black.opacity(0.5), radius: 15, y: 10)
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .id("range-switch")
    }

    private func dateText(_ n: Int) -> String { TreeRuns.date(ofDay: n).formatted(.dateTime.day().month(.wide)) }
}

/// A tree's name at a stage: "Lemon seed", "Lemon sprout", "Lemon sapling", "Young lemon tree", "Lemon tree".
func treePlaque(kind: String, stage: Int) -> Text {
    let name = Text(uKey("u.wood.kind.", kind))
    let low = Text(uKey("u.tree.low.", kind))
    switch stage {
    case ..<1: return Text("u.tree.plaque.seed \(name)")
    case 1: return Text("u.tree.plaque.sprout \(name)")
    case 2: return Text("u.tree.plaque.sapling \(name)")
    case 3: return Text("u.tree.plaque.young \(low)")
    default: return Text("u.tree.plaque.full \(name)")
    }
}

/// The Forest's calendar, driven by the range (premium Forest): the week as one row of the 7 days
/// ending today, each under its own weekday; a month as its rows up to today, with arrows back to
/// earlier months; or every month as one bar (a tap opens that month). Each day shows the tree it
/// grew and opens the day; "N of M" counts finished days only, as the number over it.
struct UnrotForestCalendar: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    let range: Int
    @Binding var monthsBack: Int
    var onOpenDay: (Date) -> Void = { _ in }
    /// All: a month's bar opens that month, as months back from today's.
    var onOpenMonth: (Int) -> Void = { _ in }
    @Environment(\.uTones) private var t

    var body: some View {
        let forest = store.forest(now: now)
        let monthOf = ForestRange.monthFirst(forest.today, adding: -monthsBack)
        let days = ForestRange.days(forest, range: range, monthOf: monthOf)
        let byDay = Dictionary(forest.trees.map { ($0.day, $0) }, uniquingKeysWith: { $1 })
        VStack(alignment: .leading, spacing: 10) {
            header(forest, days: days, monthOf: monthOf)
            switch range {
            case ForestRange.week: weekRow(forest, byDay)
            case ForestRange.month: monthGrid(forest, byDay, monthOf: monthOf)
            default: monthBars(forest)
            }
        }
        .padding(.horizontal, 14).padding(.top, 16).padding(.bottom, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .progressLit(corner: 24)
    }

    private func header(_ forest: TreeRuns.Forest, days: [TreeRuns.Tree], monthOf: Int) -> some View {
        let firstMonth = ForestRange.monthFirst(forest.trees.first?.day ?? forest.today)
        let canBack = monthOf > firstMonth
        return HStack(alignment: .firstTextBaseline, spacing: 8) {
            Group {
                switch range {
                case ForestRange.week: Text("u.week.title")
                case ForestRange.month: Text(verbatim: monthTitle(monthOf, today: forest.today))
                default: Text("u.fr4.everyMonth")
                }
            }
            .font(.uDisplay(20)).foregroundStyle(UPalette.ink)
            .lineLimit(1).minimumScaleFactor(0.8)
            .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 6)
            if !days.isEmpty {
                Text("u.fr4.countOf \(ForestRange.clean(days)) \(days.count)").font(.system(size: 13)).foregroundStyle(t.gold)
                    .lineLimit(1)
            }
            if range == ForestRange.month && (canBack || monthsBack > 0) {
                HStack(spacing: 0) {
                    Button { monthsBack += 1 } label: {
                        Image(systemName: "chevron.backward").font(.footnote.weight(.bold)).frame(width: 34, height: 32)
                    }
                    .disabled(!canBack).opacity(canBack ? 1 : 0.3)
                    .accessibilityLabel(Text("u.forest.prevMonth"))
                    Button { monthsBack = max(0, monthsBack - 1) } label: {
                        Image(systemName: "chevron.forward").font(.footnote.weight(.bold)).frame(width: 34, height: 32)
                    }
                    .disabled(monthsBack == 0).opacity(monthsBack == 0 ? 0.3 : 1)
                    .accessibilityLabel(Text("u.forest.nextMonth"))
                }
                .foregroundStyle(t.gold)
                .alignmentGuide(.firstTextBaseline) { $0[VerticalAlignment.center] + 5 }
            }
        }
        .padding(.horizontal, 4)
    }

    /// The 7 dates ending today, each under its own weekday letter.
    private func weekRow(_ forest: TreeRuns.Forest, _ byDay: [Int: TreeRuns.Tree]) -> some View {
        HStack(spacing: 4) {
            ForEach((forest.today - 6)...forest.today, id: \.self) { n in
                VStack(spacing: 4) {
                    Text(verbatim: weekdayLetter(n)).font(.system(size: 11)).foregroundStyle(UPalette.dim)
                    cell(n, forest: forest, tree: byDay[n])
                }
                .frame(maxWidth: .infinity)
            }
        }
    }

    /// A month, Monday first, in rows up to today (a past month whole).
    private func monthGrid(_ forest: TreeRuns.Forest, _ byDay: [Int: TreeRuns.Tree], monthOf: Int) -> some View {
        let cal = Calendar.current
        let start = TreeRuns.date(ofDay: monthOf)
        let count = cal.range(of: .day, in: .month, for: start)?.count ?? 30
        let lead = (cal.component(.weekday, from: start) + 5) % 7
        let lastShown = min(monthOf + count - 1, forest.today)
        let rows = (lead + max(1, lastShown - monthOf + 1) + 6) / 7
        // weeks that ended before the forest began are left out
        let firstDay = forest.trees.first?.day ?? forest.today
        let skipped = min(rows - 1, max(0, (firstDay - monthOf + lead) / 7))
        let symbols = cal.veryShortStandaloneWeekdaySymbols
        let mondayFirst = Array(symbols[1...]) + [symbols[0]]
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 4) {
            ForEach(0..<7, id: \.self) { i in
                Text(verbatim: mondayFirst[i]).font(.system(size: 11)).foregroundStyle(UPalette.dim)
            }
            ForEach((skipped * 7)..<(rows * 7), id: \.self) { slot in
                let n = monthOf + slot - lead
                if slot < lead || n > monthOf + count - 1 {
                    Color.clear.frame(height: 60)
                } else {
                    cell(n, forest: forest, tree: byDay[n])
                }
            }
        }
    }

    @ViewBuilder private func cell(_ n: Int, forest: TreeRuns.Forest, tree: TreeRuns.Tree?) -> some View {
        let number = Text(verbatim: "\(Calendar.current.component(.day, from: TreeRuns.date(ofDay: n)))")
            .font(.system(size: 10)).foregroundStyle(UPalette.dim)
        if n == forest.today {
            Button { onOpenDay(TreeRuns.date(ofDay: n)) } label: {
                VStack(spacing: 3) {
                    number
                    Image(TreeRuns.treeArt(kind: forest.todayKind, stage: store.treeStage(now), dry: forest.todayDry))
                        .resizable().scaledToFit().frame(width: 36, height: 36)
                }
                .padding(.top, 6).padding(.bottom, 8)
                .frame(maxWidth: .infinity)
                .background(t.gold.opacity(0.06), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(t.gold, lineWidth: 1.5) }
                .shadow(color: t.gold.opacity(0.25), radius: 8)
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text("u.forest.now"))
        } else if let tree, n < forest.today {
            Button { onOpenDay(TreeRuns.date(ofDay: n)) } label: {
                VStack(spacing: 3) {
                    number
                    Image(TreeRuns.treeArt(kind: tree.kind, stage: TreeRuns.lastStage, dry: tree.dry))
                        .resizable().scaledToFit()
                        .frame(width: tree.great ? 46 : 36, height: tree.great ? 46 : 36)
                        .saturation(tree.dry ? 0.55 : 1).opacity(tree.dry ? 0.8 : 1)
                        .overlay(alignment: .topTrailing) {
                            if tree.great {
                                Image("obj_star").resizable().scaledToFit().frame(width: 14, height: 14).offset(x: 4, y: -2)
                            }
                        }
                        .overlay(alignment: .bottom) {
                            if tree.sealed && !tree.dry {
                                Ellipse().strokeBorder(t.gold, lineWidth: 1.2).frame(width: 28, height: 8)
                                    .shadow(color: t.gold.opacity(0.6), radius: 3).offset(y: -1)
                            }
                        }
                        .frame(height: 36)
                }
                .padding(.top, 6).padding(.bottom, 8)
                .frame(maxWidth: .infinity)
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text(verbatim: TreeRuns.date(ofDay: n).formatted(.dateTime.day().month(.wide))))
        } else {
            // before the forest began, or still to come
            VStack(spacing: 3) {
                number.opacity(0.5)
                Color.clear.frame(height: 36)
            }
            .padding(.top, 6).padding(.bottom, 8)
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)
        }
    }

    /// Every month with a finished day: one bar each; a tap opens the month.
    private func monthBars(_ forest: TreeRuns.Forest) -> some View {
        let months = ForestRange.months(forest)
        let todayMonth = TreeRuns.date(ofDay: ForestRange.monthFirst(forest.today))
        return VStack(spacing: 12) {
            if months.isEmpty {
                Text("u.pr.rangeEmpty").font(.subheadline).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
            ForEach(months, id: \.first) { month in
                let part = Double(month.clean) / Double(max(1, month.finished))
                Button {
                    let back = Calendar.current.dateComponents([.month], from: TreeRuns.date(ofDay: month.first), to: todayMonth).month ?? 0
                    onOpenMonth(max(0, back))
                } label: {
                    HStack(spacing: 10) {
                        Text(verbatim: monthTitle(month.first, today: forest.today)).font(.system(size: 13)).foregroundStyle(UPalette.ink)
                            .lineLimit(1).minimumScaleFactor(0.8)
                            .frame(width: 92, alignment: .leading)
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color.white.opacity(0.08))
                                Capsule().fill(LinearGradient(colors: [Color(red: 0.725, green: 0.541, blue: 0.18), Color(red: 0.945, green: 0.843, blue: 0.612)],
                                                              startPoint: .leading, endPoint: .trailing))
                                    .frame(width: max(4, geo.size.width * part))
                            }
                        }
                        .frame(height: 8)
                        Text("u.fr4.countOf \(month.clean) \(month.finished)").font(.system(size: 13)).foregroundStyle(UPalette.dim)
                            .lineLimit(1).fixedSize()
                    }
                    .frame(minHeight: 28)
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
            }
        }
        .padding(.horizontal, 4).padding(.vertical, 2)
    }

    /// "December", or "December 2025" for a month of another year.
    private func monthTitle(_ day: Int, today: Int) -> String {
        let date = TreeRuns.date(ofDay: day), cal = Calendar.current
        let sameYear = cal.component(.year, from: date) == cal.component(.year, from: TreeRuns.date(ofDay: today))
        return sameYear ? date.formatted(.dateTime.month(.wide)) : date.formatted(.dateTime.month(.wide).year())
    }

    private func weekdayLetter(_ n: Int) -> String {
        let cal = Calendar.current
        let symbols = cal.veryShortStandaloneWeekdaySymbols
        return symbols[(cal.component(.weekday, from: TreeRuns.date(ofDay: n)) - 1 + symbols.count) % symbols.count]
    }
}

/// The seed box (premium Forest, design/unlure-forest-ux-2026-12-13): every kind's seed in one row
/// (a closed one dim with a small lock until the time given back opens it; the willow is never
/// chosen, it grows the day after a hard day), the chosen kind large at a stage, its five stages to
/// tap through, "Watch it grow", and the gold button that plants it: today's tree while it is still a
/// seed, otherwise the seed for the days after. "Your seed" marks the person's own.
struct UnrotSeedBoxSheet: View {
    @ObservedObject var store: UnrotStore
    var now = Date()
    /// The kind and stage on show; nil: today's.
    @State private var kind: String?
    @State private var stage: Int?
    @State private var player: Task<Void, Never>?
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private static let kinds = TreeRuns.seedKinds + [TreeRuns.willow]

    var body: some View {
        let forest = store.forest(now: now)
        let given = store.givenBackMinutes
        let shownKind = kind ?? forest.todayKind
        let shownStage = stage ?? store.treeStage(now)
        ZStack {
            RadialGradient(colors: [Color(red: 0.137, green: 0.102, blue: 0.051), Color(red: 0.071, green: 0.051, blue: 0.027),
                                    Color(red: 0.043, green: 0.039, blue: 0.035)],
                           center: UnitPoint(x: 0.5, y: 0.4), startRadius: 0, endRadius: 520)
                .ignoresSafeArea()
            ScrollView {
                VStack(spacing: 0) {
                    header(given)
                    kindsRow(given, shown: shownKind).padding(.top, 14)
                    plant(shownKind, shownStage).padding(.top, 6)
                    VStack(spacing: 4) {
                        treePlaque(kind: shownKind, stage: shownStage)
                            .font(.uDisplay(28)).foregroundStyle(UPalette.ink)
                            .multilineTextAlignment(.center)
                            .accessibilityAddTraits(.isHeader)
                        when(shownKind, shownStage, given: given)
                    }
                    .padding(.horizontal, 12)
                    stageCard(shownKind, shownStage, given: given).padding(.top, 18)
                }
                .padding(.horizontal, 16).padding(.bottom, 28)
            }
            .scrollIndicators(.hidden)
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
        .onDisappear { player?.cancel() }
    }

    private func header(_ given: Int) -> some View {
        HStack(spacing: 8) {
            Text("u.seed.title").font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                .lineLimit(1).minimumScaleFactor(0.8)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 6)
            if given > 0 {
                (Text(verbatim: UnrotFormat.short(minutes: given) + " ") + Text("u.stat.given"))
                    .font(.system(size: 13, weight: .bold)).foregroundStyle(UPalette.gold)
                    .lineLimit(1).minimumScaleFactor(0.8)
            }
            Button { dismiss() } label: {
                Image(systemName: "xmark").font(.footnote.weight(.bold)).foregroundStyle(UPalette.ink)
                    .frame(width: 44, height: 44)
                    .background(Color.white.opacity(0.12), in: Circle())
                    .contentShape(Circle())
            }
            .accessibilityLabel(Text("u.close"))
        }
        .padding(.top, 18)
    }

    /// Every kind's seed; a closed one is dim with a small lock.
    private func kindsRow(_ given: Int, shown: String) -> some View {
        HStack(spacing: 2) {
            ForEach(Self.kinds, id: \.self) { k in
                let closed = k != TreeRuns.willow && !TreeRuns.seedOpen(k, givenBack: given)
                let on = k == shown
                Button { show(kind: k) } label: {
                    Image(TreeRuns.treeArt(kind: k, stage: 0)).resizable().scaledToFit()
                        .frame(width: 40, height: 40)
                        .saturation(closed ? 0 : 1).opacity(closed ? 0.45 : 1)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .background(on ? UPalette.gold.opacity(0.14) : .clear, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay {
                            if on { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(UPalette.gold, lineWidth: 1.5) }
                        }
                        .overlay(alignment: .topTrailing) {
                            if closed { Image("obj_lock").resizable().scaledToFit().frame(width: 14, height: 14).offset(x: -3, y: 3) }
                        }
                        .opacity(on ? 1 : 0.85)
                        .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityLabel(Text(uKey("u.wood.kind.", k)))
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }

    /// The kind large at its stage, swaying a little, in a soft light.
    private func plant(_ k: String, _ s: Int) -> some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(red: 1, green: 0.839, blue: 0.549).opacity(0.22), .clear],
                                         center: .center, startRadius: 0, endRadius: 165))
                .frame(width: 330, height: 330)
                .modifier(ForestBreathe(still: reduceMotion, low: 0.6, high: 1, scale: false))
            Ellipse().fill(RadialGradient(colors: [.black.opacity(0.6), .clear], center: .center, startRadius: 0, endRadius: 115))
                .frame(width: 230, height: 40)
                .offset(y: 128)
            Image(TreeRuns.treeArt(kind: k, stage: s)).resizable().scaledToFit()
                .frame(width: 280, height: 280)
                .modifier(ForestSway(degrees: 1.4, duration: 5, still: reduceMotion))
                .id("\(k)-\(s)")
                .transition(.asymmetric(insertion: .scale(scale: 0.7, anchor: .bottom).combined(with: .opacity),
                                        removal: .opacity))
                .accessibilityLabel(treePlaque(kind: k, stage: s))
        }
        .frame(height: 310)
    }

    @ViewBuilder private func when(_ k: String, _ s: Int, given: Int) -> some View {
        let need = TreeRuns.seedMinutes(k) ?? 0
        if k != TreeRuns.willow && !TreeRuns.seedOpen(k, givenBack: given) {
            Text(verbatim: BVT.seedOpensAt(hours(need), left: hours(max(0, need - given))))
                .font(.system(size: 13)).foregroundStyle(UPalette.dim)
                .multilineTextAlignment(.center)
        } else if k == TreeRuns.willow {
            Text("u.fr4.willowRule").font(.system(size: 13)).foregroundStyle(UPalette.gold)
                .multilineTextAlignment(.center)
        } else {
            let at = s <= 0 ? Text(uKey("u.tree.end.", store.dayEndHour)) : Text(verbatim: hourText(TreeRuns.stageHour(s)))
            Text("u.fr4.fromHour \(at)").font(.system(size: 13)).foregroundStyle(UPalette.gold)
        }
    }

    /// The five stages to tap through, "Watch it grow" and the seed's button.
    private func stageCard(_ k: String, _ s: Int, given: Int) -> some View {
        VStack(spacing: 10) {
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(0...TreeRuns.lastStage, id: \.self) { i in
                    Button { show(stage: i) } label: {
                        VStack(spacing: 6) {
                            Image(TreeRuns.treeArt(kind: k, stage: i)).resizable().scaledToFit()
                                .frame(width: i == s ? 60 : 48, height: i == s ? 60 : 48)
                                .saturation(i > s ? 0 : 1).opacity(i > s ? 0.32 : 1)
                            Circle().fill(i <= s ? UPalette.gold : Color(white: 0.23))
                                .frame(width: 10, height: 10)
                                .shadow(color: i <= s ? UPalette.gold.opacity(0.7) : .clear, radius: 3)
                                .padding(.bottom, 4)
                        }
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(treePlaque(kind: k, stage: i))
                    .accessibilityAddTraits(i == s ? .isSelected : [])
                }
            }
            .background(alignment: .bottom) {
                GeometryReader { geo in
                    let w = geo.size.width, y = geo.size.height - 9
                    Capsule().fill(Color.white.opacity(0.08))
                        .frame(width: w * 0.8, height: 2)
                        .position(x: w * 0.5, y: y)
                    Capsule().fill(LinearGradient(colors: [Color(red: 0.725, green: 0.541, blue: 0.18), Color(red: 0.945, green: 0.843, blue: 0.612)],
                                                  startPoint: .leading, endPoint: .trailing))
                        .frame(width: max(0.5, w * 0.8 * Double(s) / Double(TreeRuns.lastStage)), height: 2)
                        .shadow(color: UPalette.gold.opacity(0.6), radius: 3)
                        .position(x: w * 0.1 + w * 0.4 * Double(s) / Double(TreeRuns.lastStage), y: y)
                }
                .accessibilityHidden(true)
            }
            .environment(\.layoutDirection, .leftToRight)
            HStack(spacing: 8) {
                Button { play() } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "play.fill").font(.system(size: 12))
                        Text("u.fr4.watchGrow")
                    }
                    .font(.system(size: 14, weight: .bold)).foregroundStyle(UPalette.gold)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .padding(.horizontal, 16).frame(minHeight: 44)
                    .background(UPalette.gold.opacity(0.12), in: Capsule())
                    .contentShape(Capsule())
                }
                .buttonStyle(UPressStyle())
                seedButton(k, given: given)
            }
        }
        .padding(.horizontal, 8).padding(.top, 12).padding(.bottom, 10)
        .progressLit(corner: 24)
    }

    /// "Your seed" for the person's own; otherwise "Choose seed", as on Android: it makes this kind the
    /// person's seed, and today's tree too while it is still a seed. Nothing for a closed kind or the willow.
    @ViewBuilder private func seedButton(_ k: String, given: Int) -> some View {
        if k != TreeRuns.willow && TreeRuns.seedOpen(k, givenBack: given) {
            if store.mySeed == k {
                Text("u.fr4.yourSeed").font(.system(size: 14, weight: .bold)).foregroundStyle(UPalette.gold)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .padding(.horizontal, 16).frame(minHeight: 44)
                    .overlay { Capsule().strokeBorder(UPalette.gold, lineWidth: 1.5) }
                    .accessibilityAddTraits(.isSelected)
            } else {
                Button {
                    store.chooseSeed(k, now: now)
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                } label: {
                    Text("u.fr4.chooseSeed")
                        .font(.system(size: 14, weight: .bold)).foregroundStyle(UPalette.onGold)
                        .lineLimit(1).minimumScaleFactor(0.8)
                        .padding(.horizontal, 16).frame(minHeight: 44)
                        .background(LinearGradient(colors: [Color(red: 0.945, green: 0.843, blue: 0.612), Color(red: 0.851, green: 0.71, blue: 0.396)],
                                                   startPoint: .top, endPoint: .bottom), in: Capsule())
                        .contentShape(Capsule())
                }
                .buttonStyle(UPressStyle())
            }
        }
    }

    private func show(kind k: String) {
        player?.cancel()
        UISelectionFeedbackGenerator().selectionChanged()
        withAnimation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.62)) { kind = k }
    }

    private func show(stage i: Int) {
        player?.cancel()
        UISelectionFeedbackGenerator().selectionChanged()
        withAnimation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.62)) { stage = i }
    }

    /// Seed to grown tree, a stage a second.
    private func play() {
        player?.cancel()
        UISelectionFeedbackGenerator().selectionChanged()
        player = Task { @MainActor in
            for i in 0...TreeRuns.lastStage {
                if Task.isCancelled { return }
                withAnimation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.62)) { stage = i }
                if i < TreeRuns.lastStage { try? await Task.sleep(nanoseconds: 1_100_000_000) }
            }
        }
    }

    // Whole hours as "3 h", never "3 h 00".
    private func hours(_ m: Int) -> String { m % 60 == 0 && m > 0 ? lang("\(m / 60) h", de: "\(m / 60) Std.") : UnrotFormat.short(minutes: m) }

    private func hourText(_ hour: Int) -> String {
        (Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: Date()) ?? Date()).formatted(.dateTime.hour())
    }
}

/// A slow sway from the foot, as wind in the trees (still under Reduce Motion).
struct ForestSway: ViewModifier {
    var degrees: Double = 1.5
    var duration: Double = 5.5
    var still = false
    @State private var on = false

    func body(content: Content) -> some View {
        content
            .rotationEffect(.degrees(still ? 0 : on ? degrees : -degrees), anchor: UnitPoint(x: 0.5, y: 0.9))
            .onAppear {
                guard !still else { return }
                withAnimation(.easeInOut(duration: duration).repeatForever(autoreverses: true)) { on = true }
            }
            // a view that comes back (another tab, then Forest) starts its motion again
            .onDisappear { on = false }
    }
}

/// A light that breathes slowly (steady under Reduce Motion).
struct ForestBreathe: ViewModifier {
    var still = false
    var low = 0.35
    var high = 0.85
    var scale = true
    @State private var on = false

    func body(content: Content) -> some View {
        content
            .opacity(still ? 1 : on ? high : low)
            .scaleEffect(still || !scale ? 1 : on ? 1.06 : 0.92)
            .onAppear {
                guard !still else { return }
                withAnimation(.easeInOut(duration: 1.7).repeatForever(autoreverses: true)) { on = true }
            }
            // a view that comes back (another tab, then Forest) starts its motion again
            .onDisappear { on = false }
    }
}

/// A small float up and down, for a prize or today's stage.
struct ForestBob: ViewModifier {
    var lift: CGFloat = 3
    var duration: Double = 1.3
    var still = false
    @State private var on = false

    func body(content: Content) -> some View {
        content
            .offset(y: still ? 0 : on ? -lift : 0)
            .onAppear {
                guard !still else { return }
                withAnimation(.easeInOut(duration: duration).repeatForever(autoreverses: true)) { on = true }
            }
            // a view that comes back (another tab, then Forest) starts its motion again
            .onDisappear { on = false }
    }
}

/// A hill tree growing in when Forest opens: one after another, with a little spring.
private struct GrowIn: ViewModifier {
    let grown: Bool
    let order: Int
    var still = false

    func body(content: Content) -> some View {
        content
            .scaleEffect(grown || still ? 1 : 0.6, anchor: .bottom)
            .offset(y: grown || still ? 0 : 12)
            .opacity(grown || still ? 1 : 0)
            .animation(still ? nil : .spring(response: 0.5, dampingFraction: 0.58).delay(0.06 + Double(order) * 0.07), value: grown)
    }
}

/// Today's tree on the hill breathes with a slow gold light (still under Reduce Motion).
private struct TodayGlow: ViewModifier {
    let gold: Color
    var still = false
    @State private var pulse = false

    func body(content: Content) -> some View {
        content
            .shadow(color: gold.opacity(still ? 0.55 : (pulse ? 0.85 : 0.1)), radius: pulse || still ? 12 : 2)
            .onAppear {
                guard !still else { return }
                withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) { pulse = true }
            }
    }
}

// MARK: - Full tree reached

/// The full tree at 6 pm, or a great tree: once, full screen.
struct FullTreeMoment: Identifiable, Equatable {
    let kind: String
    /// The 30th (60th, ...) clean day in a row.
    let great: Bool
    /// Clean days in a row, today included.
    let inARow: Int
    var id: String { "\(kind)-\(great)" }
}

/// Today's tree fully grown: the jar in slowly turning rays, gold leaves falling, "Full tree
/// reached" and one button back to it. Only the full tree and a great tree get this; the other
/// stages change calmly in place on Today. Under Reduce Motion the rays and leaves stay still.
struct UnrotFullTreeView: View {
    let moment: FullTreeMoment
    let onClose: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shown = false
    private let start = Date()

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            GeometryReader { geo in
                let center = CGPoint(x: geo.size.width / 2, y: geo.size.height * 0.34)
                TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                    let time = context.date.timeIntervalSince(start)
                    Canvas { gc, size in
                        // Rays that turn slowly behind the jar, fading before they reach the edges.
                        let turn = reduceMotion ? 0 : time / 40 * 360
                        let reach = size.height * 0.55
                        for i in 0..<20 {
                            var ray = gc
                            ray.translateBy(x: center.x, y: center.y)
                            ray.rotate(by: .degrees(turn + Double(i) * 18))
                            var p = Path()
                            p.move(to: .zero)
                            p.addLine(to: CGPoint(x: -22, y: -reach))
                            p.addLine(to: CGPoint(x: 22, y: -reach))
                            p.closeSubpath()
                            ray.fill(p, with: .radialGradient(Gradient(colors: [UPalette.goldLight.opacity(0.12), .clear]),
                                                              center: .zero, startRadius: 0, endRadius: reach * 0.9))
                        }
                        let glow = size.width * 0.7
                        gc.fill(Path(ellipseIn: CGRect(x: center.x - glow, y: center.y - glow, width: glow * 2, height: glow * 2)),
                                with: .radialGradient(Gradient(colors: [UPalette.gold.opacity(0.28), .clear]),
                                                      center: center, startRadius: 0, endRadius: glow))
                        // Gold leaves, falling and turning.
                        guard !reduceMotion else { return }
                        let leaf = gc.resolve(Image("obj_leaf"))
                        for i in 0..<14 {
                            let k = (time / 4.6 + Double(i) * 0.23).truncatingRemainder(dividingBy: 1)
                            let x = size.width * (0.06 + Double((i * 37) % 88) / 100) + 40 * k
                            let y = size.height * k
                            var one = gc
                            one.opacity = max(0, min(0.9, k < 0.1 ? k * 9 : 1 - k))
                            one.translateBy(x: x, y: y)
                            one.rotate(by: .degrees(Double(i) * 47 + 420 * k))
                            one.draw(leaf, in: CGRect(x: -9, y: -9, width: 18, height: 18))
                        }
                    }
                }
                .ignoresSafeArea()
                .allowsHitTesting(false)
                .accessibilityHidden(true)
            }
            GeometryReader { page in
            ScrollView {
                VStack(spacing: 6) {
                    TreeJarPicture(tree: TreeJarPicture.Tree(kind: moment.kind, stage: TreeRuns.lastStage))
                        .frame(width: 300, height: 300)
                        .mask(EllipticalGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.62),
                                                         .init(color: .black.opacity(0.4), location: 0.84), .init(color: .clear, location: 1)],
                                                 center: UnitPoint(x: 0.5, y: 0.52), startRadiusFraction: 0, endRadiusFraction: 0.5))
                        .scaleEffect(shown || reduceMotion ? 1 : 0.6)
                        .opacity(shown || reduceMotion ? 1 : 0)
                        .accessibilityHidden(true)
                    Text(moment.great ? "u.full.kickerGreat" : "u.full.kicker")
                        .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.gold)
                    Text(moment.great ? "u.full.greatTitle" : "u.full.title")
                        .font(.uDisplay(32)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityAddTraits(.isHeader)
                    Group {
                        if moment.great { Text("u.full.greatBody \(moment.inARow)") } else { Text("u.full.body") }
                    }
                    .font(.body).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 12).padding(.top, 2).padding(.bottom, 24)
                    UGoldButton(title: "u.full.see", wide: true, action: onClose)
                        .frame(maxWidth: 300)
                }
                .padding(.horizontal, 28)
                .padding(.vertical, 24)
                .frame(maxWidth: .infinity, minHeight: page.size.height)
            }
            .scrollIndicators(.hidden)
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            withAnimation(reduceMotion ? nil : .easeOut(duration: 1.3)) { shown = true }
        }
    }
}
