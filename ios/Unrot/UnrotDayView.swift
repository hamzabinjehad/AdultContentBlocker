import SwiftUI

/// A tapped day, as a sheet identity.
struct DayRef: Identifiable, Equatable {
    let date: Date
    var id: String { UnrotFormat.dayKey(date) }
}

/// One day's page, the only one (app v2 merged the tree page and the day page): its tree and
/// what the day was (growing, clean, sealed with gold, a great tree, dry), the time given back
/// and breaths, feed time against the usual day, the check-in, its notes and, privately, what
/// was stopped. Swipe or use the arrows to walk through days; days to come are closed.
struct UnrotDayView: View {
    @ObservedObject var store: UnrotStore
    @State var date: Date
    let onOpenNotes: (Date) -> Void
    @Environment(\.calendar) private var calendar

    private var summary: DaySummary { store.summary(for: date) }
    private var forest: TreeRuns.Forest { store.forest() }
    private var number: Int { TreeRuns.dayNumber(date) }
    private var canGoForward: Bool { number < forest.today }

    /// The day's tree: today's growing one, a finished day's, or none before the first day.
    private enum TreeState { case growing, clean, dry, none }
    private var state: TreeState {
        if number == forest.today { return forest.todayDry ? .dry : .growing }
        guard let tree = forest.trees.first(where: { $0.day == number }) else { return .none }
        return tree.dry ? .dry : .clean
    }
    private var tree: TreeRuns.Tree? { forest.trees.first { $0.day == number } }
    private var kind: String { number == forest.today ? forest.todayKind : tree?.kind ?? forest.todayKind }
    private var sealed: Bool { number == forest.today ? forest.todaySealed : tree?.sealed == true }
    private var great: Bool { tree?.great == true }

    var body: some View {
        USheet(title: number == forest.today ? "u.notes.today" : "u.day.title", tall: true) {
            header
            treeBlock
            numbers
            against
            checkIn
            notes
            if summary.triesStopped > 0 { keptOut }
        }
        .gesture(DragGesture(minimumDistance: 40).onEnded { value in
            if value.translation.width < -60 { move(1) } else if value.translation.width > 60 { move(-1) }
        })
    }

    // MARK: - Header

    private var header: some View {
        HStack {
            Button { move(-1) } label: { Image(systemName: "chevron.backward").frame(width: 44, height: 44) }
                .accessibilityLabel(Text("u.day.previous"))
            Spacer()
            Text(date.formatted(.dateTime.weekday(.wide).day().month(.wide)))
                .font(.headline).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            Button { move(1) } label: { Image(systemName: "chevron.forward").frame(width: 44, height: 44) }
                .disabled(!canGoForward)
                .opacity(canGoForward ? 1 : 0.3)
                .accessibilityLabel(Text("u.day.next"))
        }
        .foregroundStyle(UPalette.goldLight)
    }

    private func move(_ days: Int) {
        guard let next = calendar.date(byAdding: .day, value: days, to: date),
              TreeRuns.dayNumber(next) <= forest.today else { return }
        withAnimation(.easeInOut(duration: 0.2)) { date = next }
        UISelectionFeedbackGenerator().selectionChanged()
    }

    // MARK: - The tree

    private var treeBlock: some View {
        let name = Text(uKey("u.wood.kind.", kind))
        let low = Text(uKey("u.tree.low.", kind))
        let gain = summary.gain ?? 0
        let breaths = summary.pauses
        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 16) {
                Group {
                    if state == .none {
                        Ellipse().strokeBorder(Color.white.opacity(0.16), lineWidth: 1.5).frame(width: 60, height: 18)
                    } else {
                        Image(TreeRuns.treeArt(kind: kind, stage: state == .growing ? store.treeStage() : TreeRuns.lastStage, dry: state == .dry))
                            .resizable().scaledToFit().saturation(state == .dry ? 0.6 : 1)
                            .shadow(color: great ? UPalette.gold.opacity(0.5) : .clear, radius: 14)
                    }
                }
                .frame(width: 96, height: 96)
                .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 6) {
                    Group {
                        switch state {
                        case .growing: Text("u.treePage.growing \(name)")
                        case .clean: sealed ? Text("u.treePage.sealed \(name)") : Text("u.treePage.clean \(name)")
                        case .dry: Text("u.treePage.dry \(low)")
                        case .none: Text("u.day.beforeStart")
                        }
                    }
                    .font(.uDisplay(19, weight: .regular)).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
                    Group {
                        if state == .dry { Text("u.treePage.dryBody") }
                        else if state != .none { Text(plantLine(summary)) }
                    }
                    .font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                }
            }
            if state != .none {
                HStack(spacing: 8) {
                    switch state {
                    case .growing: TreeChip(text: Text("u.treePage.chip.growing"))
                    case .clean: TreeChip(text: Text("u.treePage.chip.clean"))
                    default: TreeChip(text: Text("u.treePage.chip.dry"))
                    }
                    if sealed { TreeChip(text: Text("u.treePage.chip.sealed"), gold: true) }
                    if great { TreeChip(text: Text("u.tree.chip.great"), gold: true) }
                }
                if gain > 0 || breaths > 0 {
                    HStack(spacing: 8) {
                        if gain > 0 {
                            let given = UnrotFormat.short(minutes: gain)
                            TreeChip(text: Text("u.treePage.chip.given \(given)"))
                        }
                        if breaths > 0 { TreeChip(text: breaths == 1 ? Text("u.treePage.chip.breathOne") : Text("u.treePage.chip.breaths \(breaths)")) }
                    }
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func plantLine(_ s: DaySummary) -> LocalizedStringKey {
        if s.beforeStart { return "u.day.beforeStart" }
        if s.isToday { return "u.day.growing" }
        if s.gain == nil { return "u.day.noReading" }
        return (s.gain ?? 0) > 0 ? "u.day.grew" : "u.day.small"
    }

    // MARK: - Numbers

    private var numbers: some View {
        let s = summary
        return HStack(spacing: 10) {
            tile(label: "u.day.feed",
                 value: s.feed.map { $0 == 0 ? "< 10 m" : "≥ " + UnrotFormat.short(minutes: $0) } ?? "—",
                 detail: s.isToday ? s.difference.map { diffText($0) } : nil, tint: s.difference.map { $0 <= 0 ? UPalette.leaf : UPalette.warn })
            tile(label: "u.day.given",
                 value: s.isToday ? "…" : s.gain.map { UnrotFormat.short(minutes: $0) } ?? "—",
                 detail: s.isToday ? Text("u.day.countedTomorrow") : nil, tint: UPalette.goldLight)
            tile(label: "u.day.pauses", value: "\(s.pauses)", detail: nil, tint: UPalette.ink)
        }
    }

    private func diffText(_ minutes: Int) -> Text {
        let amount = UnrotFormat.short(minutes: abs(minutes))
        return minutes <= 0 ? Text("u.day.under \(amount)") : Text("u.day.over \(amount)")
    }

    private func tile(label: LocalizedStringKey, value: String, detail: Text?, tint: Color?) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(.caption2.weight(.bold)).textCase(.uppercase).foregroundStyle(UPalette.dim)
            Text(verbatim: value).font(.uDisplay(22)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.6)
            if let detail { detail.font(.caption2).foregroundStyle(tint ?? UPalette.dim).fixedSize(horizontal: false, vertical: true) }
        }
        .frame(maxWidth: .infinity, minHeight: 92, alignment: .topLeading)
        .padding(12)
        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
        .accessibilityElement(children: .combine)
    }

    // MARK: - Against the usual day

    /// The day's feed time on a bar centred on the person's own "before":
    /// it fills left in green when under, right in amber when over.
    @ViewBuilder private var against: some View {
        if let a = AgainstBefore.make(feed: summary.feed, before: summary.before), !summary.isToday {
            let amount = UnrotFormat.short(minutes: abs(a.difference))
            let tint = a.difference <= 0 ? UPalette.leaf : UPalette.warn
            UCard(padding: 14) {
                HStack(alignment: .firstTextBaseline) {
                    ULabel("u.against.title")
                    Spacer()
                    Group {
                        if a.difference == 0 { Text("u.against.even") }
                        else if a.difference < 0 { Text("u.against.under \(amount)") }
                        else { Text("u.against.over \(amount)") }
                    }
                    .font(.subheadline.weight(.bold)).foregroundStyle(tint)
                }
                GeometryReader { geo in
                    let half = geo.size.width / 2
                    let width = max(a.difference == 0 ? 0 : 6, half * a.part)
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.08)).frame(height: 8)
                        Capsule().fill(tint.gradient)
                            .frame(width: width, height: 8)
                            .offset(x: a.difference <= 0 ? half - width : half)
                        Rectangle().fill(UPalette.ink).frame(width: 2, height: 18).offset(x: half - 1)
                    }
                    .frame(height: 18)
                    .environment(\.layoutDirection, .leftToRight)
                }
                .frame(height: 18)
                Text("u.against.before").font(.caption2.weight(.bold)).textCase(.uppercase)
                    .foregroundStyle(UPalette.dim).frame(maxWidth: .infinity)
            }
            .accessibilityElement(children: .combine)
        }
    }

    // MARK: - Check-in

    private var checkIn: some View {
        UCard(padding: 14) {
            ULabel("u.day.checkin")
            if let mood = summary.mood {
                let entry = UnrotCheckInSheet.moods[max(0, min(4, mood))]
                HStack(spacing: 12) {
                    Image(entry.0).resizable().scaledToFit().padding(6)
                        .frame(width: 44, height: 44).background(UPalette.gold.opacity(0.12), in: Circle())
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(entry.1).font(.headline).foregroundStyle(UPalette.ink)
                        if let pull = summary.pull {
                            let pullName = Text(uKey("u.pull.", pull))
                            Text("u.day.pulledBy \(pullName)").font(.footnote).foregroundStyle(UPalette.dim)
                        }
                    }
                }
            } else {
                Text("u.day.noCheckin").font(.footnote).foregroundStyle(UPalette.dim)
            }
        }
    }

    // MARK: - Notes

    private var notes: some View {
        let dayNotes = store.notes(on: date)
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                ULabel("u.treePage.notes")
                Spacer()
                Button { onOpenNotes(date) } label: {
                    Text("u.day.openNotes").font(.caption.weight(.bold)).foregroundStyle(UPalette.goldLight)
                }
            }
            if dayNotes.isEmpty {
                Text("u.treePage.noNotes").font(.subheadline).foregroundStyle(UPalette.dim)
            } else {
                ForEach(dayNotes) { note in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: note.at.formatted(date: .omitted, time: .shortened))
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
        .padding(.top, 4)
    }

    // MARK: - Kept out (private)

    private var keptOut: some View {
        HStack(spacing: 10) {
            Image("obj_shield").resizable().scaledToFit().frame(width: 26, height: 26).accessibilityHidden(true)
            Text("u.day.stopped \(summary.triesStopped)").font(.footnote).foregroundStyle(UPalette.ink)
            Spacer()
            Image("obj_lock").resizable().scaledToFit().frame(width: 20, height: 20)
                .accessibilityLabel(Text("u.kept.private"))
        }
        .padding(14)
        .background(UPalette.leaf.opacity(0.08), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
