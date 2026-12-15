import SwiftUI

/// Your time, day by day: the week as bars of time given back, and the month or every day
/// so far. The forest itself is drawn by UnrotForestCard (UnrotMoments.swift).

/// One day of the wood, from the store's own records. Nothing is stored twice.
struct WoodDay: Equatable {
    let date: Date
    let key: String
    /// Day 1 is the day Unrot began.
    let number: Int
    /// Time given back that day; nil while it was not measured (and always for today).
    let gain: Int?
    let kind: String
    let today: Bool
    let dry: Bool

    /// The painting for this day, as Android's `TreeArt.of`.
    var art: String {
        if today { return "tree_sapling" }
        if dry { return "tree_dry" }
        if let gain, gain < 5 { return "tree_sapling" }
        let month = Calendar.current.component(.month, from: date)
        return kind == "pine" && (month == 12 || month <= 2) ? "tree_winter" : "tree_" + kind
    }

    /// Every day with Unrot, oldest first, today last.
    @MainActor static func all(store: UnrotStore, now: Date) -> [WoodDay] {
        let day = max(1, store.day(now)), calendar = Calendar.current
        let brokenDays = store.allBrokenDays
        let gains = store.gains, todayKey = store.feedDay(now)
        return (1...day).compactMap { number in
            guard let date = calendar.date(byAdding: .day, value: number - day, to: calendar.startOfDay(for: now)) else { return nil }
            let key = UnrotFormat.dayKey(date), today = key == todayKey
            return WoodDay(date: date, key: key, number: number, gain: today ? nil : gains[key],
                           kind: WoodLayout.kind(dayNumber: number), today: today, dry: brokenDays.contains(key))
        }
    }

    /// The line under the wood and the week for the day that is picked.
    var detail: Text {
        if today { return Text("u.wood.today") }
        let when = date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))
        let name = Text(uKey("u.wood.kind.", kind))
        if dry { return Text("u.wood.dry \(when)") }
        guard let gain else { return Text("u.wood.plain \(when) \(name)") }
        if gain < 5 { return Text("u.wood.small \(when)") }
        let back = UnrotFormat.short(minutes: gain)
        return Text("u.wood.tree \(when) \(back) \(name)")
    }
}

// MARK: - Week, month, all

/// Week, month or all time. The chosen one is gold.
struct ProgressRangeSwitch: View {
    @Binding var range: Int
    /// Plus locks: whether a range carries the key; tapping it calls `onKey` instead of switching.
    var keyed: (Int) -> Bool = { _ in false }
    var onKey: (Int) -> Void = { _ in }

    var body: some View {
        HStack(spacing: 0) {
            ForEach(0..<3, id: \.self) { index in
                let on = index == range
                let key = keyed(index)
                Button {
                    guard !on else { return }
                    if key { onKey(index); return }
                    UISelectionFeedbackGenerator().selectionChanged()
                    range = index
                } label: {
                    Text(LocalizedStringKey(["u.pr.week", "u.pr.month", "u.pr.all"][index]))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(on ? UPalette.onGold : UPalette.dim)
                        .frame(maxWidth: .infinity, minHeight: 36)
                        .background {
                            if on {
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(LinearGradient(colors: [Color(red: 0.961, green: 0.882, blue: 0.69), UPalette.goldDeep],
                                                         startPoint: .top, endPoint: .bottom))
                            }
                        }
                        .contentShape(Rectangle())
                        .overlay(alignment: .topTrailing) {
                            if key { PlusKeyBadge(size: 22).offset(x: 2, y: -9) }
                        }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? [.isSelected] : [])
            }
        }
        .padding(3)
        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 15, style: .continuous))
    }
}

/// This week as trees standing on one ground line: a taller tree is more time
/// given back that day, today is the sapling still growing, and a line of detail
/// for the day you tap. The numbers are the wood's own, so the two always agree.
struct UnrotWeekCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @State private var picked = 6
    @State private var grown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let all = WoodDay.all(store: store, now: now)
        let dates = UnrotFormat.lastDays(7, now: now)
        // The last seven days, today at the end; a day before Unrot began has no tree.
        let week: [WoodDay?] = dates.map { d in all.first { Calendar.current.isDate($0.date, inSameDayAs: d) } }
        let top = max(20, week.compactMap { $0?.gain }.max() ?? 0)
        let total = week.compactMap { $0?.gain }.reduce(0, +)
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text("u.week.title").font(.uDisplay(21, weight: .regular)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                if total > 0 {
                    Text(verbatim: UnrotFormat.short(minutes: total)).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.gold)
                }
            }
            .padding(.horizontal, 4)
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(0..<7, id: \.self) { index in
                    column(index: index, date: dates[index], day: week[index], top: top)
                }
            }
            if let day = week[picked] {
                day.detail.font(.subheadline).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 4).padding(.top, 4)
            }
        }
        .padding(.horizontal, 2).padding(.top, 10).padding(.bottom, 6)
        .onAppear {
            if reduceMotion { grown = true } else { withAnimation(.spring(response: 0.8, dampingFraction: 0.75).delay(0.12)) { grown = true } }
        }
    }

    @ViewBuilder
    private func column(index: Int, date: Date, day: WoodDay?, top: Int) -> some View {
        let isPicked = index == picked && day != nil
        let barArea: CGFloat = 118
        VStack(spacing: 0) {
            Text(verbatim: day.flatMap { $0.today ? nil : $0.gain }.map { $0 > 0 ? UnrotFormat.short(minutes: $0) : " " } ?? " ")
                .font(.caption2.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.6)
                .foregroundStyle(isPicked ? UPalette.gold : UPalette.dim)
            ZStack(alignment: .bottom) {
                // the ground line every tree stands on
                LinearGradient(colors: [Color(red: 0.2, green: 0.251, blue: 0.165), Color(red: 0.106, green: 0.133, blue: 0.086),
                                        Color(red: 0.063, green: 0.071, blue: 0.055)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 6)
                Color.clear.frame(height: min(barArea, 68) + 14)   // as tall as the tallest tree, no empty band above
                if let day {
                    let share = day.today ? 0.22 : min(1, max(0.04, Double(day.gain ?? top / 2) / Double(top)))
                    // A tree is square, and seven of them share the row: its drawn size is capped so a strong
                    // week never makes the card wider than the screen (it did: the whole page ran off both edges).
                    let side = 30 + (min(barArea, 68) - 30) * (grown ? share : 0)
                    // One tree now grows across the whole clean run (TreeRuns), so a day here is a
                    // plain bar of the time given back, not a tree of its own.
                    Capsule()
                        .fill(day.dry ? AnyShapeStyle(Color.white.opacity(0.18))
                              : AnyShapeStyle(LinearGradient(colors: [UPalette.goldLight, UPalette.goldDeep], startPoint: .top, endPoint: .bottom)))
                        .frame(width: 14, height: max(8, side - 12))
                        .opacity(day.today ? 0.55 : 1)
                        .overlay {
                            if isPicked { Capsule().strokeBorder(Color.white.opacity(0.7), lineWidth: 1.5).padding(-3) }
                        }
                        .padding(.bottom, 6)
                } else {
                    // a day before Unrot: an empty plot
                    Ellipse().strokeBorder(Color.white.opacity(0.16), lineWidth: 1.5)
                        .frame(width: 22, height: 7).padding(.bottom, 9)
                }
            }
            Text(date.formatted(.dateTime.weekday(.narrow)))
                .font(.footnote.weight(.semibold))
                .foregroundStyle(day?.today == true ? UPalette.gold : isPicked ? UPalette.ink : UPalette.dim.opacity(0.7))
                .padding(.top, 6)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 4)
        .contentShape(Rectangle())
        .onTapGesture {
            guard day != nil, picked != index else { return }
            picked = index
            UISelectionFeedbackGenerator().selectionChanged()
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(date.formatted(.dateTime.weekday(.wide))))
        .accessibilityValue(day?.detail ?? Text(verbatim: ""))
        .accessibilityAddTraits(isPicked ? [.isButton, .isSelected] : .isButton)
    }
}

/// A month, or every day so far, as slim bars of time given back, with the total
/// and a dashed line for the average. Only measured days have a bar.
struct UnrotRangeCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    /// 30 for the month, 0 for all time.
    let days: Int
    let feedWatched: Bool

    var body: some View {
        let finished = WoodDay.all(store: store, now: now).filter { !$0.today }
        let shown = Array(days > 0 ? finished.suffix(days) : finished.suffix(120))
        let gains = shown.map { $0.gain }
        let measured = gains.compactMap { $0 }
        let total = measured.reduce(0, +)
        let top = max(20, measured.max() ?? 0)
        let average = measured.isEmpty ? 0 : total / measured.count
        ProgressCardBox {
            HStack {
                Text(LocalizedStringKey(days > 0 ? "u.pr.month" : "u.pr.all")).font(.subheadline.weight(.semibold))
                    .foregroundStyle(UPalette.gold).accessibilityAddTraits(.isHeader)
                Spacer()
                if total > 0 {
                    Text(verbatim: UnrotFormat.short(minutes: total)).font(.caption.weight(.semibold))
                        .foregroundStyle(Color(red: 0.725, green: 0.863, blue: 0.596))
                        .padding(.horizontal, 10).padding(.vertical, 5)
                        .background(Color(red: 0.624, green: 0.816, blue: 0.439).opacity(0.12), in: Capsule())
                }
            }
            if measured.isEmpty {
                Text(LocalizedStringKey(shown.isEmpty ? "u.pr.rangeEmpty" : feedWatched ? "u.chart.empty" : "u.feed.notWatched"))
                    .font(.subheadline).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.vertical, 12)
            } else {
                Canvas { context, size in
                    let n = gains.count
                    let gap: CGFloat = n > 45 ? 1 : 3
                    let bw = max(1, (size.width - gap * CGFloat(n - 1)) / CGFloat(n))
                    for (i, gain) in gains.enumerated() {
                        guard let gain else { continue }
                        let h = size.height * min(1, max(0.03, Double(gain) / Double(top)))
                        let rect = CGRect(x: CGFloat(i) * (bw + gap), y: size.height - h, width: bw, height: h)
                        let last = i == n - 1
                        context.fill(Path(roundedRect: rect, cornerRadius: min(bw / 2, 4)),
                                     with: .linearGradient(Gradient(colors: last ? [UPalette.goldLight, UPalette.gold, UPalette.goldDeep]
                                                                    : [Color(red: 0.353, green: 0.329, blue: 0.247), Color(red: 0.18, green: 0.173, blue: 0.149)]),
                                                           startPoint: CGPoint(x: 0, y: rect.minY), endPoint: CGPoint(x: 0, y: size.height)))
                    }
                    let y = size.height * (1 - min(1, Double(average) / Double(top)))
                    var line = Path(); line.move(to: CGPoint(x: 0, y: y)); line.addLine(to: CGPoint(x: size.width, y: y))
                    context.stroke(line, with: .color(.white.opacity(0.28)), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
                }
                .frame(height: 120)
                .padding(.top, 4)
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: UnrotFormat.short(minutes: total)))
                if average >= 1 {
                    Text("u.pr.aboutDay \(UnrotFormat.short(minutes: average))").font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
        }
    }
}

// MARK: - The card Progress uses

extension View {
    /// A card lit from above, as Android's `unrotFrame`: the onyx card, an edge that
    /// is brighter at the top and fades down, and a faint sheen over its upper part.
    func progressLit(corner: CGFloat = 22) -> some View {
        let shape = RoundedRectangle(cornerRadius: corner, style: .continuous)
        return background(UTones.of(.rest).card, in: shape)
            .overlay {
                shape.fill(LinearGradient(stops: [.init(color: .white.opacity(0.035), location: 0), .init(color: .clear, location: 0.55)],
                                          startPoint: .top, endPoint: .bottom))
                    .allowsHitTesting(false)
            }
            .overlay {
                shape.strokeBorder(LinearGradient(colors: [.white.opacity(0.13), .white.opacity(0.03)], startPoint: .top, endPoint: .bottom),
                                   lineWidth: 1)
                    .allowsHitTesting(false)
            }
    }
}

/// A Progress card: padded content on the lit card.
struct ProgressCardBox<Content: View>: View {
    var padding: CGFloat = 16
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) { content }
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .progressLit(corner: 24)
    }
}
