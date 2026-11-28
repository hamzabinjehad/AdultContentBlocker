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
            let hole = (rect ?? .zero).insetBy(dx: -10, dy: -10)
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

// MARK: - Stage-up moment

/// When the sprout reaches a new stage: the painting, the stage in laurels,
/// what it took, and a share card that never carries adult numbers.
struct UnrotStageUpView: View {
    let stage: Int
    let givenBack: Int
    /// The tree's day, 1 to 30: the next stage is named from it.
    var treeDay = 1
    let day: Int
    let onClose: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var grown = false

    var body: some View {
        ZStack {
            UBackdrop()
            Sparkles().opacity(grown ? 1 : 0).accessibilityHidden(true)
            VStack(spacing: 14) {
                Spacer()
                Text("u.stageUp.eyebrow").font(.caption.weight(.heavy)).tracking(1.6).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
                Image(TreeRuns.jarArt(stage: stage, look: .clear, night: false))
                    .resizable().scaledToFit().frame(maxWidth: 300)
                    .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 150))
                    .scaleEffect(grown || reduceMotion ? 1 : 0.82)
                    .shadow(color: UPalette.gold.opacity(0.5), radius: 40)
                    .accessibilityHidden(true)
                HStack(spacing: 10) {
                    Text(verbatim: "❦").foregroundStyle(UPalette.gold).scaleEffect(x: -1)
                    Text(LocalizedStringKey(TreeRuns.stageKeys[max(0, min(TreeRuns.lastStage, stage))]))
                        .font(.uDisplay(34)).foregroundStyle(UPalette.ink)
                    Text(verbatim: "❦").foregroundStyle(UPalette.gold)
                }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isHeader)
                let given = UnrotFormat.short(minutes: givenBack)
                Text("u.stageUp.body \(given)")
                    .font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .padding(.horizontal, 30)
                if let next = TreeRuns.nextStageDay(treeDay) {
                    let nextName = Text(LocalizedStringKey(TreeRuns.stageKeys[min(stage + 1, TreeRuns.lastStage)]))
                    Text("u.tree.nextOn \(nextName) \(next)")
                        .font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                } else {
                    Text("u.tree.plantedTomorrow").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                }
                Spacer()
                ShareCardLink(stage: stage, givenBack: givenBack, day: day)
                    .padding(.horizontal, 20)
                UGoldButton(title: "u.stageUp.keep", wide: true, action: onClose)
                    .padding(.horizontal, 20).padding(.bottom, 20)
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            withAnimation(reduceMotion ? nil : .spring(response: 0.7, dampingFraction: 0.6)) { grown = true }
        }
    }
}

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

/// What a share card may say: growth only. Adult numbers, notes, check-ins and
/// the reason never leave the phone (brainrot-positioning: private by default).
enum ShareCardContent {
    struct Lines: Equatable { let stageKey: String; let givenBack: String; let day: Int }
    static func lines(stage: Int, givenBack: Int, day: Int) -> Lines {
        Lines(stageKey: TreeRuns.stageKeys[max(0, min(TreeRuns.lastStage, stage))],
              givenBack: UnrotFormat.short(minutes: givenBack), day: day)
    }
}

/// The card as drawn into the shared image.
struct ShareCard: View {
    let stage: Int
    let givenBack: Int
    let day: Int

    var body: some View {
        let lines = ShareCardContent.lines(stage: stage, givenBack: givenBack, day: day)
        VStack(spacing: 14) {
            Text(verbatim: "Unrot").font(.system(size: 22, weight: .bold, design: .serif)).foregroundStyle(UPalette.goldLight)
            Image(TreeRuns.jarArt(stage: stage, look: .clear, night: false))
                .resizable().scaledToFit().frame(width: 300)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 150))
            Text(LocalizedStringKey(lines.stageKey)).font(.system(size: 30, weight: .semibold, design: .serif))
                .foregroundStyle(UPalette.ink)
            Text("u.share.given \(lines.givenBack)").font(.system(size: 20, weight: .semibold))
                .foregroundStyle(UPalette.ink)
            Text("u.share.day \(lines.day)").font(.system(size: 15)).foregroundStyle(UPalette.dim)
        }
        .padding(36)
        .frame(width: 420, height: 620)
        .background(UBackdrop())
    }
}

/// Renders the card and offers it to the share sheet.
struct ShareCardLink: View {
    let stage: Int
    let givenBack: Int
    let day: Int
    @Environment(\.locale) private var locale
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        if let image = render() {
            ShareLink(item: image, preview: SharePreview(Text("u.share.title"), image: image)) {
                HStack(spacing: 8) {
                    Image(systemName: "square.and.arrow.up")
                    Text("u.share.button").font(.subheadline.weight(.bold))
                }
                .foregroundStyle(UPalette.ink)
                .frame(maxWidth: .infinity, minHeight: 46)
                .background(UPalette.toolFill, in: Capsule())
                .overlay { Capsule().strokeBorder(Color.white.opacity(0.10)) }
            }
            .buttonStyle(UPressStyle())
        }
    }

    @MainActor private func render() -> Image? {
        let renderer = ImageRenderer(content: ShareCard(stage: stage, givenBack: givenBack, day: day)
            .environment(\.locale, locale).environment(\.layoutDirection, direction))
        renderer.scale = 3
        return renderer.uiImage.map { Image(uiImage: $0) }
    }
}

/// A closed page: what someone sees in Unrot when Safari's block page sends them here.
/// The full ring, when they set Unrot up, their own reason, Breathe in gold, Back in stone.
/// Opening it records nothing; the hard-moment sheet is still where a crack is told.
struct UnrotClosedView: View {
    @ObservedObject var store: UnrotStore
    let onBreathe: () -> Void
    let onBack: () -> Void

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
                        if let reason {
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
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 40)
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

/// The three moments of a tree's life, full screen: it dried, a willow started, it was planted
/// alive. Said plainly, without shame: the loss is the tree under the glass and nothing else.
struct UnrotTreeMomentView: View {
    let moment: UnrotStore.TreeMoment
    let onClose: () -> Void
    var onShield: () -> Void = {}
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shown = false

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            RadialGradient(colors: [light.opacity(0.22), .clear], center: UnitPoint(x: 0.5, y: 0.34),
                           startRadius: 0, endRadius: 320).ignoresSafeArea()
            VStack(spacing: 14) {
                Spacer(minLength: 20)
                art
                    .scaleEffect(shown || reduceMotion ? 1 : 0.86)
                    .opacity(shown || reduceMotion ? 1 : 0)
                    .accessibilityHidden(true)
                title.font(.uDisplay(30, weight: .regular)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
                body(for: moment).font(.subheadline).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).padding(.horizontal, 30)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 20)
                VStack(spacing: 10) {
                    switch moment {
                    case .dried:
                        UGoldButton(title: "u.tree.dried.plant", wide: true, action: onClose)
                        UPillButton(title: "u.tree.dried.pane", action: onShield)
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
            Image("glass_broken").resizable().scaledToFit().frame(maxWidth: 250)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 125))
        case .willow:
            Image("tree_willow").resizable().scaledToFit().frame(maxWidth: 170)
                .shadow(color: .black.opacity(0.6), radius: 8, y: 6)
        case .planted(let kind):
            Image("tree_\(kind)").resizable().scaledToFit().frame(maxWidth: 190)
                .shadow(color: UPalette.gold.opacity(0.4), radius: 30)
        }
    }

    private var title: Text {
        switch moment {
        case .dried: return Text("u.tree.dried.title")
        case .willow: return Text("u.tree.willow.title")
        case .planted: return Text("u.tree.planted.title")
        }
    }

    private func body(for moment: UnrotStore.TreeMoment) -> Text {
        switch moment {
        case .dried(let days, let safe):
            let lived = days <= 0 ? Text("u.tree.dried.bodySeed") : days == 1 ? Text("u.tree.dried.bodyOne") : Text("u.tree.dried.body \(days)")
            let kept = safe <= 0 ? Text("u.tree.dried.keptDays") : safe == 1 ? Text("u.tree.dried.safeOne") : Text("u.tree.dried.safe \(safe)")
            return lived + Text(verbatim: " ") + kept
        case .willow: return Text("u.tree.willow.body")
        case .planted: return Text("u.tree.planted.body")
        }
    }
}

/// The forest on the painted hill: every tree that left the glass (planted alive, or dry with
/// the days it lived) and the tree growing now, under the count of clean days.
struct UnrotForestCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @Environment(\.uTones) private var t
    /// The tree whose page is open (its days, rings and notes).
    @State private var open: TreePage?

    var body: some View {
        let forest = store.forest(now: now)
        // The newest trees fit the hill; older ones are counted in the line under it.
        let shown = Array(forest.trees.suffix(7))
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(verbatim: "\(forest.cleanDays)").font(.uDisplay(50, weight: .light)).foregroundStyle(t.gold)
                Text(forest.cleanDays == 1 ? "u.forest.cleanOne" : "u.forest.clean").font(.subheadline).foregroundStyle(t.mut)
            }
            .accessibilityElement(children: .combine)
            ZStack(alignment: .bottom) {
                Image("wood_hill").resizable().scaledToFill().frame(height: 200).clipped()
                    .mask(LinearGradient(colors: [.clear, .black, .black], startPoint: .top, endPoint: .bottom))
                HStack(alignment: .bottom, spacing: 6) {
                    ForEach(shown) { tree in
                        Button { open = TreePage(start: tree.start, days: tree.days, kind: tree.kind, state: tree.safe ? .safe : .dry) } label: {
                            treeView(art: tree.safe ? "tree_\(tree.kind)" : "tree_dry",
                                     height: tree.safe ? 78 : max(22, 70 * CGFloat(tree.days) / 30),
                                     label: Text("u.forest.days \(tree.days)"), dim: !tree.safe)
                        }
                        .buttonStyle(UPressStyle())
                    }
                    Button { open = TreePage(start: forest.currentStart, days: forest.currentDay, kind: forest.currentKind, state: .growing) } label: {
                        treeView(art: currentArt(forest), height: 30 + 48 * CGFloat(TreeRuns.part(forest.currentDay)),
                                 label: Text("u.forest.now"), dim: false, current: true)
                    }
                    .buttonStyle(UPressStyle())
                }
                .padding(.horizontal, 12).padding(.bottom, 26)
            }
            .frame(height: 200)
            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .padding(.top, 10)
            Group {
                if forest.trees.isEmpty { Text("u.forest.first \(forest.daysToSafe)") }
                else if forest.dryTrees == 0 { Text("u.forest.safeOnly \(forest.safeTrees)") }
                else { Text("u.forest.both \(forest.safeTrees) \(forest.dryTrees)") }
            }
            .font(.footnote).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            .padding(.top, 10)
            let rings = store.rings()
            if rings > 0 {
                HStack(spacing: 8) {
                    Circle().strokeBorder(t.gold, lineWidth: 2).frame(width: 14, height: 14).accessibilityHidden(true)
                    Text(rings == 1 ? "u.ring.countOne" : "u.ring.count \(rings)").font(.footnote.weight(.semibold)).foregroundStyle(t.ink)
                }
                .padding(.top, 8)
            }
        }
        .sheet(item: $open) { page in UnrotTreeSheet(store: store, page: page) }
    }

    private func currentArt(_ forest: TreeRuns.Forest) -> String {
        if forest.stage >= TreeRuns.lastStage { return "tree_\(forest.currentKind)" }
        return forest.stage >= 3 ? "tree_\(forest.currentKind)" : "tree_sapling"
    }

    private func treeView(art: String, height: CGFloat, label: Text, dim: Bool, current: Bool = false) -> some View {
        VStack(spacing: 3) {
            Image(art).resizable().scaledToFit().frame(height: height)
                .saturation(dim ? 0.6 : 1)
                .shadow(color: .black.opacity(0.5), radius: 3, y: 3)
            label.font(.system(size: 10, weight: current ? .bold : .medium))
                .foregroundStyle(current ? t.gold : Color.white.opacity(0.75))
                .lineLimit(1).minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }
}

/// One tree, for its page.
struct TreePage: Identifiable, Equatable {
    enum State { case growing, safe, dry }
    let start: Int
    let days: Int
    let kind: String
    let state: State
    var id: Int { start }
}

/// A tree's page: how long it stood, its gold rings, and every note written under it.
/// Notes stay where they are; a dry tree keeps the notes of its days.
struct UnrotTreeSheet: View {
    @ObservedObject var store: UnrotStore
    let page: TreePage

    private func date(_ day: Int) -> String {
        let origin = Calendar.current.date(from: DateComponents(year: 2020, month: 1, day: 1)) ?? Date()
        let d = Calendar.current.date(byAdding: .day, value: day, to: origin) ?? Date()
        return d.formatted(.dateTime.day().month(.abbreviated))
    }

    var body: some View {
        let span = max(1, page.days)
        let notes = store.notes(start: page.start, days: span)
        let rings = store.rings(start: page.start, days: span)
        USheet(title: uKey("u.wood.kind.", page.kind), tall: true) {
            HStack(spacing: 16) {
                Image(page.state == .dry ? "tree_dry" : page.state == .growing && page.days < 14 ? "tree_sapling" : "tree_\(page.kind)")
                    .resizable().scaledToFit().frame(width: 92, height: 92).saturation(page.state == .dry ? 0.6 : 1)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Group {
                        switch page.state {
                        case .growing: Text("u.treePage.growing \(date(page.start))")
                        case .safe: Text("u.treePage.safe \(date(page.start)) \(date(page.start + span - 1))")
                        case .dry: Text("u.treePage.dry \(date(page.start)) \(date(page.start + span - 1))")
                        }
                    }
                    .font(.subheadline).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
                    Text(page.days == 1 ? "u.treePage.dayOne" : "u.treePage.days \(page.days)").font(.footnote).foregroundStyle(UPalette.dim)
                    if rings > 0 {
                        Text(rings == 1 ? "u.ring.countOne" : "u.ring.count \(rings)").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                    }
                }
            }
            ULabel("u.treePage.notes").padding(.top, 6)
            if notes.isEmpty {
                Text("u.treePage.noNotes").font(.subheadline).foregroundStyle(UPalette.dim)
            } else {
                ForEach(notes) { note in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: note.at.formatted(.dateTime.day().month(.abbreviated).hour().minute()))
                            .font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim)
                        Text(verbatim: note.text).font(.uDisplay(17, weight: .regular)).foregroundStyle(UPalette.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
            }
        }
    }
}

/// The seed box: six kinds. Three are free; three open with the time given back, and stay open.
/// An open seed can be picked for the next tree, or for the one under the glass while it is still a seed.
struct UnrotSeedBoxSheet: View {
    @ObservedObject var store: UnrotStore
    var now = Date()

    var body: some View {
        let given = store.givenBackMinutes
        let forest = store.forest(now: now)
        let changing = store.canChangeCurrentSeed(now: now)
        let picked = changing ? forest.currentKind : store.nextSeed
        USheet(title: "u.seed.title", subtitle: changing ? "u.seed.subNow" : "u.seed.subNext", tall: true) {
            if let next = TreeRuns.nextSeed(givenBack: given), let need = TreeRuns.seedMinutes(next) {
                VStack(alignment: .leading, spacing: 8) {
                    let nextName = Text(uKey("u.wood.kind.", next))
                    Text("u.seed.next \(nextName)").font(.uDisplay(17, weight: .regular)).foregroundStyle(UPalette.ink)
                    Text("u.seed.progress \(UnrotFormat.short(minutes: given)) \(UnrotFormat.short(minutes: need))")
                        .font(.footnote).foregroundStyle(UPalette.dim)
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(Color.white.opacity(0.1))
                            Capsule().fill(UPalette.goldFill).frame(width: geo.size.width * min(1, Double(given) / Double(max(1, need))))
                        }
                    }
                    .frame(height: 5)
                }
                .padding(14)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.gold.opacity(0.35)) }
            } else {
                Text("u.seed.allOpen").font(.subheadline).foregroundStyle(UPalette.goldLight)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                ForEach(TreeRuns.seedKinds, id: \.self) { kind in
                    let isOpen = TreeRuns.seedOpen(kind, givenBack: given)
                    let need = TreeRuns.seedMinutes(kind) ?? 0
                    Button { store.chooseSeed(kind, now: now); UISelectionFeedbackGenerator().selectionChanged() } label: {
                        VStack(spacing: 6) {
                            Image("tree_\(kind)").resizable().scaledToFit().frame(height: 60)
                                .brightness(isOpen ? 0 : -0.75).saturation(isOpen ? 1 : 0)
                            Text(uKey("u.wood.kind.", kind)).font(.footnote.weight(.bold)).foregroundStyle(isOpen ? UPalette.ink : UPalette.dim)
                            Group {
                                if isOpen { need == 0 ? Text("u.seed.free") : Text("u.seed.open") }
                                else { Text("u.seed.opensAt \(UnrotFormat.short(minutes: need))") }
                            }
                            .font(.system(size: 10.5)).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                            .lineLimit(2).minimumScaleFactor(0.8)
                        }
                        .padding(.vertical, 12).padding(.horizontal, 4)
                        .frame(maxWidth: .infinity, minHeight: 132)
                        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .overlay {
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .strokeBorder(picked == kind ? UPalette.gold : UPalette.cardLine, lineWidth: picked == kind ? 1.5 : 1)
                        }
                    }
                    .buttonStyle(UPressStyle())
                    .disabled(!isOpen)
                    .accessibilityAddTraits(picked == kind ? .isSelected : [])
                }
            }
            Text("u.seed.note").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }
}
