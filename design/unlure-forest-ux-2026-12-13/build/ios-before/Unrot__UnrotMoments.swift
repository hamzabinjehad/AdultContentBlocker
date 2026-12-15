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
        let seedScale = 0.30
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
            Image("tree_soil").resizable().scaledToFit()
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

/// The forest, a tree a day (design/unrot-app-v2-2026-11-29, screen 06): the level as the title
/// with a thin bar to the next one, the newest trees on the painted hill, three counts and a month
/// calendar where each day shows the tree it grew. Every day opens the one day page.
struct UnrotForestCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    var onOpenDay: (Date) -> Void = { _ in }
    /// Beside the level title: Forest's "?" and share.
    var titleTrailing: AnyView? = nil
    /// Under the three counts: what the forest has earned.
    var belowCounts: AnyView? = nil
    @Environment(\.uTones) private var t
    /// Months back from the current one.
    @State private var monthsBack = 0
    /// The hill's trees have grown in (they replay each time Forest opens).
    @State private var grown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let forest = store.forest(now: now)
        let byDay = Dictionary(forest.trees.map { ($0.day, $0) }, uniquingKeysWith: { $1 })
        VStack(alignment: .leading, spacing: 0) {
            level(forest)
            hill(forest).padding(.top, 14)
            stats(forest).padding(.top, 12)
            if let belowCounts { belowCounts.padding(.top, 12) }
            calendar(forest, byDay).padding(.top, 14)
        }
    }

    // MARK: The level

    private func level(_ forest: TreeRuns.Forest) -> some View {
        let planted = forest.planted
        let level = TreeRuns.level(planted)
        let floor = TreeRuns.levelFloor(planted)
        let next = TreeRuns.nextLevelAt(planted)
        let part = next.map { Double(planted - floor) / Double(max(1, $0 - floor)) } ?? 1
        let nextName = Text(uKey("u.forest.levelLow.", level + 1))
        return VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .center, spacing: 4) {
                Text(uKey("u.forest.level.", level)).font(.uDisplay(34)).foregroundStyle(t.ink)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Spacer(minLength: 4)
                if let titleTrailing { titleTrailing }
            }
            Group {
                if let next {
                    if planted == 1 { Text("u.forest.levelSubOne \(nextName) \(next)") }
                    else { Text("u.forest.levelSub \(planted) \(nextName) \(next)") }
                } else {
                    Text("u.forest.levelSubLast \(planted)")
                }
            }
            .font(.subheadline).foregroundStyle(t.mut)
            .fixedSize(horizontal: false, vertical: true)
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.white.opacity(0.08))
                    Capsule().fill(t.goldFill).frame(width: max(4, geo.size.width * min(1, max(0, part))))
                }
            }
            .frame(height: 4)
            .padding(.top, 4)
            .accessibilityHidden(true)
        }
        .padding(.top, 6)
        .accessibilityElement(children: titleTrailing == nil ? .combine : .contain)
    }

    // MARK: The hill

    /// The newest trees on the painted hill in two rows with depth (premium pass, section 4): the
    /// older row behind, smaller and higher; the newer row and today's tree in front. A great tree
    /// stands taller in a soft halo, a sealed day wears a thin gold ring at its foot, today's tree
    /// breathes with light. They grow in one by one when Forest opens. Day one: a dashed spot.
    private func hill(_ forest: TreeRuns.Forest) -> some View {
        let recent = Array(forest.trees.suffix(9))
        let frontCount = min(recent.count, 4)
        let back = Array(recent.prefix(recent.count - frontCount))
        let front = Array(recent.suffix(frontCount))
        let dayOne = forest.trees.isEmpty && !forest.todayDry
        let height: CGFloat = 214
        return VStack(spacing: 10) {
            GeometryReader { geo in
                let w = geo.size.width
                ZStack(alignment: .topLeading) {
                    Image("wood_hill").resizable().scaledToFill().frame(width: w, height: height).clipped()
                        .mask(LinearGradient(colors: [.clear, .black, .black], startPoint: .top, endPoint: .bottom))
                        .accessibilityHidden(true)
                    if dayOne {
                        ghost.position(x: w / 2, y: height * 0.56)
                    } else {
                        ForEach(Array(back.enumerated()), id: \.element.id) { i, tree in
                            let x = spread(i, of: back.count, from: 0.2, to: 0.8)
                            hillTree(tree, base: 40, order: i)
                                .position(x: w * x, y: height * 0.47 - treeHeight(tree, base: 40) / 2)
                        }
                        ForEach(Array(front.enumerated()), id: \.element.id) { i, tree in
                            let x = spread(i, of: front.count + 1, from: 0.12, to: 0.88)
                            hillTree(tree, base: 62, order: back.count + i)
                                .position(x: w * x, y: height * 0.86 - treeHeight(tree, base: 62) / 2)
                        }
                        todayTree(forest, base: forest.todayDry ? 50 : 62, order: recent.count)
                            .position(x: w * spread(front.count, of: front.count + 1, from: 0.12, to: 0.88), y: height * 0.86 - (forest.todayDry ? 25 : 31))
                    }
                }
            }
            .frame(height: height)
            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            if dayOne { dayOneCard(forest.todayKind) }
        }
        .onAppear {
            if reduceMotion { grown = true } else { DispatchQueue.main.async { grown = true } }
        }
        .onDisappear { grown = false }
    }

    /// Evenly across a row: one tree sits in the middle.
    private func spread(_ i: Int, of n: Int, from: Double, to: Double) -> Double {
        n <= 1 ? (from + to) / 2 : from + (to - from) * Double(i) / Double(n - 1)
    }

    private func treeHeight(_ tree: TreeRuns.Tree, base: CGFloat) -> CGFloat {
        tree.great ? base * 1.35 : tree.dry ? base * 0.8 : base
    }

    private func hillTree(_ tree: TreeRuns.Tree, base: CGFloat, order: Int) -> some View {
        let h = treeHeight(tree, base: base)
        return Button { onOpenDay(TreeRuns.date(ofDay: tree.day)) } label: {
            Image(TreeRuns.treeArt(kind: tree.kind, stage: TreeRuns.lastStage, dry: tree.dry))
                .resizable().scaledToFit().frame(height: h)
                .saturation(tree.dry ? 0.6 : 1)
                .shadow(color: .black.opacity(0.55), radius: 3, y: 3)
                .background {
                    if tree.great {
                        Circle().fill(RadialGradient(colors: [UPalette.goldLight.opacity(0.5), .clear],
                                                     center: .center, startRadius: 0, endRadius: h * 0.75))
                            .frame(width: h * 1.5, height: h * 1.5)
                    }
                }
                .overlay(alignment: .bottom) {
                    if tree.sealed && !tree.dry {
                        Ellipse().strokeBorder(t.gold, lineWidth: 1.5)
                            .frame(width: h * 0.5, height: h * 0.15)
                            .shadow(color: t.gold.opacity(0.8), radius: 4)
                            .offset(y: h * 0.05)
                    }
                }
        }
        .buttonStyle(UPressStyle())
        .modifier(GrowIn(grown: grown, order: order, still: reduceMotion))
        .accessibilityLabel(Text(verbatim: dateText(tree.day)))
    }

    private func todayTree(_ forest: TreeRuns.Forest, base: CGFloat, order: Int) -> some View {
        Button { onOpenDay(TreeRuns.date(ofDay: forest.today)) } label: {
            Image(TreeRuns.treeArt(kind: forest.todayKind, stage: store.treeStage(now), dry: forest.todayDry))
                .resizable().scaledToFit().frame(height: base)
                .modifier(TodayGlow(gold: t.gold, still: reduceMotion || forest.todayDry))
        }
        .buttonStyle(UPressStyle())
        .modifier(GrowIn(grown: grown, order: order, still: reduceMotion))
        .accessibilityLabel(Text("u.forest.now"))
    }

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

    // MARK: Counts

    private func stats(_ forest: TreeRuns.Forest) -> some View {
        HStack(spacing: 8) {
            stat("\(forest.planted)", forest.planted == 1 ? "u.forest.stat.plantedOne" : "u.forest.stat.planted", gold: true)
            stat("\(forest.inARow)", forest.inARow == 1 ? "u.forest.stat.rowOne" : "u.forest.stat.row")
            stat("\(forest.sealedTrees)", "u.forest.stat.sealed")
        }
    }

    private func stat(_ value: String, _ label: LocalizedStringKey, gold: Bool = false) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: value).font(.uDisplay(30, weight: .light)).foregroundStyle(gold ? t.gold : t.ink)
                .lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.caption).foregroundStyle(t.mut).lineLimit(3).minimumScaleFactor(0.8)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, minHeight: 72, alignment: .topLeading)
        // Three tiles share a row; at accessibility sizes the labels were cut to "trees plan…".
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .padding(.horizontal, 12).padding(.vertical, 10)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    // MARK: The month calendar

    private func calendar(_ forest: TreeRuns.Forest, _ byDay: [Int: TreeRuns.Tree]) -> some View {
        let cal = Calendar.current
        let todayDate = TreeRuns.date(ofDay: forest.today)
        let monthStart = cal.date(byAdding: .month, value: -monthsBack,
                                  to: cal.date(from: cal.dateComponents([.year, .month], from: todayDate)) ?? todayDate) ?? todayDate
        let firstDay = forest.trees.first?.day ?? forest.today
        let startNumber = TreeRuns.dayNumber(monthStart)
        let count = cal.range(of: .day, in: .month, for: monthStart)?.count ?? 30
        let lead = (cal.component(.weekday, from: monthStart) + 5) % 7
        let inMonth = (startNumber..<(startNumber + count)).compactMap { byDay[$0] }
        let clean = inMonth.filter { !$0.dry }.count
        let canGoBack = startNumber > firstDay
        let symbols = cal.veryShortStandaloneWeekdaySymbols
        let mondayFirst = Array(symbols[1...]) + [symbols[0]]
        let monthName = monthStart.formatted(.dateTime.month(.wide))
        return VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(verbatim: monthName).font(.uDisplay(20)).foregroundStyle(t.ink)
                Text("u.forest.monthClean \(clean) \(inMonth.count)").font(.footnote).foregroundStyle(t.mut)
                Spacer()
                Button { monthsBack += 1 } label: { Image(systemName: "chevron.backward").frame(width: 36, height: 32) }
                    .disabled(!canGoBack).opacity(canGoBack ? 1 : 0.3)
                    .accessibilityLabel(Text("u.forest.prevMonth"))
                Button { monthsBack = max(0, monthsBack - 1) } label: { Image(systemName: "chevron.forward").frame(width: 36, height: 32) }
                    .disabled(monthsBack == 0).opacity(monthsBack == 0 ? 0.3 : 1)
                    .accessibilityLabel(Text("u.forest.nextMonth"))
            }
            .foregroundStyle(t.gold)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 2), count: 7), spacing: 4) {
                ForEach(0..<7, id: \.self) { i in
                    Text(verbatim: mondayFirst[i]).font(.caption2.weight(.bold)).foregroundStyle(t.mut)
                }
                ForEach(0..<(lead + count), id: \.self) { slot in
                    if slot < lead {
                        Color.clear.frame(height: 52)
                    } else {
                        let n = startNumber + slot - lead
                        cell(n, forest: forest, tree: byDay[n], firstDay: firstDay)
                    }
                }
            }
            legend
        }
        .padding(14)
        .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    @ViewBuilder private func cell(_ n: Int, forest: TreeRuns.Forest, tree: TreeRuns.Tree?, firstDay: Int) -> some View {
        let number = Text(verbatim: "\(cellDay(n))").font(.system(size: 9, weight: .semibold))
        if n == forest.today {
            Button { onOpenDay(TreeRuns.date(ofDay: n)) } label: {
                VStack(spacing: 1) {
                    Image(TreeRuns.treeArt(kind: forest.todayKind, stage: store.treeStage(now), dry: forest.todayDry))
                        .resizable().scaledToFit().frame(width: 34, height: 34)
                    number.foregroundStyle(t.gold)
                }
                .frame(maxWidth: .infinity, minHeight: 52)
                .overlay { RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(t.gold, lineWidth: 1.5) }
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text("u.forest.now"))
        } else if let tree {
            Button { onOpenDay(TreeRuns.date(ofDay: n)) } label: {
                VStack(spacing: 1) {
                    Image(TreeRuns.treeArt(kind: tree.kind, stage: TreeRuns.lastStage, dry: tree.dry))
                        .resizable().scaledToFit().frame(width: tree.great ? 42 : 34, height: tree.great ? 42 : 34)
                        .saturation(tree.dry ? 0.55 : 1).opacity(tree.dry ? 0.8 : 1)
                        .overlay(alignment: .topTrailing) {
                            if tree.great {
                                Image("obj_star").resizable().scaledToFit().frame(width: 14, height: 14).offset(x: 4, y: -2)
                            } else if tree.sealed && !tree.dry {
                                Circle().strokeBorder(t.gold, lineWidth: 2).frame(width: 11, height: 11).offset(x: 3, y: 0)
                            }
                        }
                        .frame(height: 34)
                    number.foregroundStyle(t.mut)
                }
                .frame(maxWidth: .infinity, minHeight: 52)
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(Text(verbatim: dateText(n)))
        } else if n > forest.today {
            number.foregroundStyle(t.mut.opacity(0.5)).frame(maxWidth: .infinity, minHeight: 52)
        } else {
            // before the first day: nothing grew here
            Color.clear.frame(height: 52)
        }
    }

    private var legend: some View {
        HStack(spacing: 12) {
            HStack(spacing: 4) {
                Circle().strokeBorder(t.gold, lineWidth: 2).frame(width: 10, height: 10)
                Text("u.forest.legend.sealed")
            }
            HStack(spacing: 4) {
                Image("tree_willow").resizable().scaledToFit().frame(width: 14, height: 14)
                Text("u.forest.legend.willow")
            }
            HStack(spacing: 4) {
                Image("tree_dry").resizable().scaledToFit().frame(width: 14, height: 14)
                Text("u.forest.legend.dry")
            }
            HStack(spacing: 4) {
                RoundedRectangle(cornerRadius: 3).strokeBorder(t.gold, lineWidth: 1.2).frame(width: 11, height: 11)
                Text("u.forest.legend.today")
            }
        }
        .font(.system(size: 10.5)).foregroundStyle(t.mut).lineLimit(1).minimumScaleFactor(0.7)
        .accessibilityElement(children: .combine)
    }

    private func cellDay(_ n: Int) -> Int { Calendar.current.component(.day, from: TreeRuns.date(ofDay: n)) }

    private func dateText(_ n: Int) -> String { TreeRuns.date(ofDay: n).formatted(.dateTime.day().month(.wide)) }

}

/// Choose today's seed (screen 02): six kinds, three free and three that open with the time given
/// back and stay open. A closed one shows a small lock and what opens it. One gold button plants
/// the pick: today's tree while it is still a seed, otherwise the seed for the days after.
struct UnrotSeedBoxSheet: View {
    @ObservedObject var store: UnrotStore
    var now = Date()
    @State private var picked: String?
    @Environment(\.dismiss) private var dismiss

    private var sproutHour: String {
        (Calendar.current.date(bySettingHour: TreeRuns.stageHour(1), minute: 0, second: 0, of: Date()) ?? Date())
            .formatted(.dateTime.hour())
    }

    var body: some View {
        let given = store.givenBackMinutes
        let changing = store.canChangeCurrentSeed(now: now)
        let current = changing ? store.forest(now: now).todayKind : (store.mySeed ?? store.tomorrowKind(now: now))
        let choice = picked ?? current
        let choiceName = Text(uKey("u.tree.low.", choice))
        let sprout = sproutHour
        USheet(title: changing ? "u.seed.titleToday" : "u.seed.titleNext",
               subtitle: changing ? "u.seed.subToday \(sprout)" : "u.seed.subNext") {
            // One row per seed: the tree large and whole with no tile behind it, its name and one
            // line (the 28 Nov seed box). What opens the next closed seed sits in its own row.
            VStack(spacing: 10) {
                ForEach(Self.order(given: given, current: current), id: \.self) { kind in
                    seedRow(kind, given: given, chosen: choice == kind, today: kind == current)
                }
            }
            UGoldButton(title: changing ? "u.seed.plant \(choiceName)" : "u.seed.plantNext \(choiceName)", wide: true) {
                store.chooseSeed(choice, now: now)
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                dismiss()
            }
        }
    }

    /// Today's seed first, then the open ones (most recently opened first), then the closed ones.
    private static func order(given: Int, current: String) -> [String] {
        let kinds = TreeRuns.seedKinds
        let open = kinds.filter { TreeRuns.seedOpen($0, givenBack: given) && $0 != current }.reversed()
        return kinds.filter { $0 == current } + open + kinds.filter { !TreeRuns.seedOpen($0, givenBack: given) && $0 != current }
    }

    private func seedRow(_ kind: String, given: Int, chosen: Bool, today: Bool) -> some View {
        let isOpen = TreeRuns.seedOpen(kind, givenBack: given)
        let minutes = TreeRuns.seedMinutes(kind) ?? 0
        // Whole hours as "3 h", never "3 h 00".
        func hours(_ m: Int) -> String { m % 60 == 0 && m > 0 ? lang("\(m / 60) h", de: "\(m / 60) Std.") : UnrotFormat.short(minutes: m) }
        var line: String
        if !isOpen {
            line = BVT.seedOpensAt(hours(minutes), left: hours(max(0, minutes - given)))
        } else if minutes == 0 {
            line = BVT.seedFree
        } else {
            line = BVT.seedOpened(hours(minutes))
        }
        if today && isOpen { line += BVT.seedToday }
        return Button { picked = kind; UISelectionFeedbackGenerator().selectionChanged() } label: {
            HStack(spacing: 16) {
                Image("tree_\(kind)").resizable().scaledToFit().frame(width: 78, height: 78)
                    .brightness(isOpen ? 0 : -0.55).saturation(isOpen ? 1 : 0)
                    .shadow(color: .black.opacity(0.5), radius: 6, y: 4)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text(uKey("u.wood.kind.", kind)).font(.uDisplay(19, weight: .regular))
                        .foregroundStyle(isOpen ? UPalette.ink : UPalette.dim)
                    Text(verbatim: line).font(.subheadline).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.vertical, 10).padding(.horizontal, 14)
            .background(chosen ? UPalette.gold.opacity(0.10) : UPalette.card,
                        in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(chosen ? UPalette.gold : UPalette.cardLine, lineWidth: chosen ? 1.5 : 1)
            }
        }
        .buttonStyle(UPressStyle())
        .disabled(!isOpen)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(chosen ? .isSelected : [])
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
