import SwiftUI

/// Your wood: every day with Unrot is a tree on the hill, the day the glass broke
/// stays a dry tree, and today is the sapling still growing. The hill is the same
/// painting Android uses (`wood_hill`, from design/unrot-premium-2026-11-25/trees),
/// the trees are the painted family shared with Android, and they stand where
/// Android's `placeTrees` puts them. It opens Progress, edge to edge.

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
        let gains = store.gains, todayKey = store.today(now)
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

/// Where trees stand on the painted hill, as Android's `placeTrees` (UnrotWood.kt):
/// oldest days at the back, newest at the front, one to four rows, both grass banks,
/// the painted path down the middle kept clear. Fractions of the picture.
enum PaintedHill {
    struct Spot { let x: Double; let y: Double; let row: Int; let scale: Double }

    /// The crest of the painted hill, in the picture's own 360 × 300 units.
    static func crest(_ x: Double) -> Double { 104 + 34 * pow((x - 180) / 180, 2) }

    static func spots(_ n: Int) -> [Spot] {
        guard n > 0 else { return [] }
        let rows = n <= 5 ? 1 : n <= 10 ? 2 : n <= 18 ? 3 : 4
        let per = max(1, Int((Double(n) / Double(rows)).rounded(.up)))
        return (0..<n).map { i in
            let r = i / per, c = i % per
            let inRow = min(per, n - r * per)
            let u = (Double(c) + 0.5 + (r % 2 == 1 ? 0.22 : -0.08)) / Double(inRow)
            let x = u < 0.5 ? 38 + u * 2 * 114 : 232 + (u - 0.5) * 2 * 92
            let y = crest(x) + (rows == 1 ? 44 : 16) + Double(r) * (rows >= 4 ? 30 : 36)
            return Spot(x: x / 360, y: y / 300, row: r, scale: (0.78 + Double(r) * 0.17) * (n <= 8 ? 1.6 : 1))
        }
    }

    static func easeBack(_ t: Double) -> Double {
        let c = 1.9, x = t - 1
        return 1 + (c + 1) * x * x * x + c * x * x
    }
}

/// The ground the wood sinks into: the onyx page, a shade lifted.
private let woodGround = Color(red: 0.043, green: 0.043, blue: 0.047)

struct UnrotWoodCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var picked: Int?
    @State private var shownAt = Date()

    private static let maxTrees = 24

    var body: some View {
        let all = WoodDay.all(store: store, now: now)
        let trees = Array(all.suffix(Self.maxTrees))
        let day = max(1, store.day(now))
        let before = max(1, store.answers.beforeMinutes)
        let given = store.givenBackMinutes
        // In the first week the hill shows a plot for each day still to come.
        let slots = PaintedHill.spots(max(trees.count, day <= 7 ? 7 : 0))
        let pickedIndex = min(picked ?? trees.count - 1, trees.count - 1)
        VStack(alignment: .leading, spacing: 6) {
            ZStack(alignment: .bottom) {
                TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { timeline in
                    let t = timeline.date.timeIntervalSinceReferenceDate
                    let phase = reduceMotion ? 0 : t.truncatingRemainder(dividingBy: 7) / 7 * 2 * Double.pi
                    let appear = reduceMotion ? 1 : min(1, max(0, timeline.date.timeIntervalSince(shownAt) / 1.8))
                    Canvas { context, size in
                        draw(&context, size: size, trees: trees, slots: slots, before: before,
                             picked: pickedIndex, phase: phase, appear: appear)
                    }
                }
                .aspectRatio(1080.0 / 864.0, contentMode: .fit)
                .clipped()
                .overlay {
                    GeometryReader { geo in
                        Color.clear.contentShape(Rectangle())
                            .gesture(SpatialTapGesture().onEnded { tap in
                                let best = trees.indices.min { a, b in
                                    distance(slots[a], tap.location, geo.size) < distance(slots[b], tap.location, geo.size)
                                }
                                if let best, best != pickedIndex {
                                    picked = best
                                    UISelectionFeedbackGenerator().selectionChanged()
                                }
                            })
                    }
                }
                .accessibilityElement()
                .accessibilityLabel(Text("u.wood.sub \(trees.count)"))
                // The one number of the page lies over the lower edge of the wood.
                LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .clear, location: 0.42),
                                       .init(color: woodGround.opacity(0.9), location: 0.86), .init(color: woodGround, location: 1)],
                               startPoint: .top, endPoint: .bottom)
                    .allowsHitTesting(false)
                numberRow(day: day, given: given, trees: trees.count)
                    .padding(.leading, 18).padding(.trailing, 14).padding(.bottom, 12)
            }
            if trees.indices.contains(pickedIndex) {
                trees[pickedIndex].detail
                    .font(.subheadline.weight(.medium)).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 18)
                    .animation(nil, value: pickedIndex)
            }
        }
        .padding(.bottom, 10)
        .background(woodGround)
        .onAppear { shownAt = Date() }
    }

    private func distance(_ spot: PaintedHill.Spot, _ p: CGPoint, _ size: CGSize) -> Double {
        abs(spot.x * size.width - p.x) + abs(spot.y * size.height - size.height * 0.05 - p.y) * 0.6
    }

    @ViewBuilder
    private func numberRow(day: Int, given: Int, trees: Int) -> some View {
        HStack(alignment: .bottom, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                if given > 0 {
                    Text(verbatim: UnrotFormat.short(minutes: given))
                        .font(.uDisplay(54, weight: .light))
                        .foregroundStyle(LinearGradient(colors: [Color(red: 1, green: 0.965, blue: 0.863),
                                                                 Color(red: 0.973, green: 0.910, blue: 0.753), UPalette.gold],
                                                        startPoint: .top, endPoint: .bottom))
                        .lineLimit(1).minimumScaleFactor(0.6)
                        .contentTransition(.numericText())
                        .accessibilityAddTraits(.isHeader)
                    if let start = store.startedAt {
                        let since = start.formatted(.dateTime.day().month(.abbreviated))
                        Text("u.wood.since \(since)")
                            .font(.system(size: 15)).foregroundStyle(.white).lineLimit(1)
                    }
                } else if day <= 1 {
                    // Day one: no total yet, so the page says what tonight brings.
                    Text("u.day \(1)").font(.uDisplay(44, weight: .light)).foregroundStyle(.white)
                        .accessibilityAddTraits(.isHeader)
                    Text("u.wood.day1").font(.system(size: 14.5)).foregroundStyle(.white.opacity(0.86))
                        .fixedSize(horizontal: false, vertical: true)
                } else {
                    Text("u.wood.title").font(.uDisplay(26, weight: .regular)).foregroundStyle(.white)
                        .accessibilityAddTraits(.isHeader)
                }
            }
            .accessibilityElement(children: .combine)
            Spacer(minLength: 0)
            VStack(alignment: .trailing, spacing: 6) {
                chip {
                    Image("tree_oak").resizable().scaledToFit().frame(width: 18, height: 18).accessibilityHidden(true)
                    Text(verbatim: "\(trees)").font(.caption.weight(.bold)).foregroundStyle(.white)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text("u.wood.sub \(trees)"))
                let perDay = day > 1 ? given / (day - 1) : 0
                if perDay >= 1 {
                    chip {
                        Text("u.pr.aboutDay \(UnrotFormat.short(minutes: perDay))")
                            .font(.caption.weight(.semibold)).foregroundStyle(.white).lineLimit(1)
                    }
                }
            }
        }
    }

    /// A small glass chip that sits on the wood.
    private func chip<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        HStack(spacing: 6) { content() }
            .padding(.horizontal, 10).padding(.vertical, 6)
            .background(Color(red: 0.078, green: 0.078, blue: 0.086).opacity(0.62), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(LinearGradient(colors: [.white.opacity(0.24), .white.opacity(0.08)], startPoint: .top, endPoint: .bottom), lineWidth: 1)
            }
    }

    private func draw(_ context: inout GraphicsContext, size: CGSize, trees: [WoodDay], slots: [PaintedHill.Spot],
                      before: Int, picked: Int, phase: Double, appear: Double) {
        context.draw(context.resolve(Image("wood_hill")), in: CGRect(origin: .zero, size: size))
        // Plots for the days still to come this first week.
        for spot in slots.dropFirst(trees.count) {
            let w = size.width * 0.062 * spot.scale * appear
            guard w > 1 else { continue }
            context.stroke(Path(ellipseIn: CGRect(x: spot.x * size.width - w / 2, y: spot.y * size.height - w * 0.17, width: w, height: w * 0.34)),
                           with: .color(Color(red: 0.973, green: 0.91, blue: 0.753).opacity(0.30)),
                           style: StrokeStyle(lineWidth: 1.4, dash: [3.5, 3]))
        }
        var art: [String: GraphicsContext.ResolvedImage] = [:]
        let n = trees.count
        // Back rows first, so the front trees stand over them.
        for i in trees.indices.sorted(by: { slots[$0].y < slots[$1].y }) {
            let spot = slots[i], tree = trees[i]
            let root = CGPoint(x: spot.x * size.width, y: spot.y * size.height)
            let grow = PaintedHill.easeBack(min(1, max(0, (appear - Double(i) * (0.7 / Double(n))) / 0.3)))
            guard grow > 0 else { continue }
            let full = size.width * 0.105 * spot.scale
            let factor: Double = tree.today ? 0.8
                : tree.gain.map { min(1, max(0.62, 0.62 + 0.38 * Double($0) / (Double(before) * 0.5))) } ?? 0.85
            let h = full * factor * grow
            if i == picked {
                let c = CGPoint(x: root.x, y: root.y - h * 0.5), r = h * 0.9
                context.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                             with: .radialGradient(Gradient(colors: [UPalette.gold.opacity(0.35), .clear]), center: c, startRadius: 0, endRadius: r))
            }
            context.fill(Path(ellipseIn: CGRect(x: root.x - h * 0.42, y: root.y - h * 0.08, width: h * 0.9, height: h * 0.24)),
                         with: .color(.black.opacity(0.42)))
            if tree.today {
                let c = CGPoint(x: root.x, y: root.y - h * 0.5), r = h
                let glow = 0.30 + 0.25 * (0.5 + 0.5 * sin(phase * 2))
                context.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                             with: .radialGradient(Gradient(colors: [Color(red: 1, green: 0.875, blue: 0.588).opacity(glow), .clear]),
                                                   center: c, startRadius: 0, endRadius: r))
            }
            let image = art[tree.art] ?? context.resolve(Image(tree.art))
            art[tree.art] = image
            let side = h * 1.3
            var layer = context
            layer.translateBy(x: root.x, y: root.y)
            layer.rotate(by: .degrees(sin(phase + Double(i) * 0.8) * 2.2 * 0.6))
            layer.translateBy(x: -root.x, y: -root.y)
            layer.draw(image, in: CGRect(x: root.x - side / 2, y: root.y - side * 0.9, width: side, height: side))
        }
        // A few fireflies over the wood; still with Reduce Motion.
        guard !reduceMotion else { return }
        for k in 0..<7 {
            let kd = Double(k)
            let fx = ((kd * 0.173 + phase / 12).truncatingRemainder(dividingBy: 1)) * size.width
            let fy = size.height * (0.25 + 0.3 * (kd * 0.41).truncatingRemainder(dividingBy: 1)) + sin(phase * 2 + kd) * 8
            let tw = 0.5 + 0.5 * sin(phase * 3 + kd * 2), r = 3 + 3 * tw
            context.fill(Path(ellipseIn: CGRect(x: fx - r * 2, y: fy - r * 2, width: r * 4, height: r * 4)),
                         with: .radialGradient(Gradient(colors: [Color(red: 1, green: 0.89, blue: 0.604).opacity(0.3 + 0.5 * tw), .clear]),
                                               center: CGPoint(x: fx, y: fy), startRadius: 0, endRadius: r * 2))
            context.fill(Path(ellipseIn: CGRect(x: fx - 1.2, y: fy - 1.2, width: 2.4, height: 2.4)),
                         with: .color(Color(red: 1, green: 0.95, blue: 0.8).opacity(0.5 + 0.5 * tw)))
        }
    }
}

// MARK: - Week, month, all

/// Week, month or all time. The chosen one is gold.
struct ProgressRangeSwitch: View {
    @Binding var range: Int

    var body: some View {
        HStack(spacing: 0) {
            ForEach(0..<3, id: \.self) { index in
                let on = index == range
                Button {
                    guard !on else { return }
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

/// The next kind of tree as one row with its ring; a tap opens the whole seed box.
struct UnrotNextKindRow: View {
    let day: Int
    let onOpen: () -> Void

    var body: some View {
        let kinds = WoodLayout.kinds
        let next = kinds.first { $0.day > day }
        Button(action: onOpen) {
            HStack(spacing: 12) {
                if let next {
                    let before = kinds.last { $0.day <= max(1, day) }?.day ?? 1
                    let part = min(1, max(0, Double(day - before) / Double(max(1, next.day - before))))
                    ZStack {
                        Circle().stroke(Color.white.opacity(0.10), lineWidth: 4)
                        Circle().trim(from: 0, to: part).stroke(UPalette.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                        Image("tree_" + next.name).resizable().scaledToFit().saturation(0).opacity(0.7)
                            .frame(width: 34, height: 34)
                    }
                    .frame(width: 52, height: 52)
                    .accessibilityHidden(true)
                    let name = Text(uKey("u.wood.kind.", next.name))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.wood.next \(name) \(next.day)")
                            .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink).lineLimit(1)
                        let left = next.day - day
                        (left == 1 ? Text("u.pr.oneDay") : Text("u.pr.days \(left)")).font(.footnote).foregroundStyle(UPalette.dim)
                    }
                } else {
                    Image("tree_willow").resizable().scaledToFit().frame(width: 44, height: 44).frame(width: 52, height: 52)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.pr.seedBox").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                        Text("u.pr.allKinds").font(.footnote).foregroundStyle(UPalette.dim)
                    }
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .progressLit(corner: 22)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

/// The seed box: every kind of tree on the way, the earned ones in colour and the
/// next one waiting, with how far it is. Something close to look forward to.
struct UnrotSeedBoxCard: View {
    let day: Int
    @State private var beat = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let kinds = WoodLayout.kinds
        let next = kinds.first { $0.day > day }
        VStack(spacing: 12) {
            if let next {
                let before = kinds.last { $0.day <= max(1, day) }?.day ?? 1
                let part = min(1, max(0.02, Double(day - before) / Double(max(1, next.day - before))))
                HStack(spacing: 12) {
                    Image("tree_" + next.name).resizable().scaledToFit().saturation(0).opacity(0.55)
                        .frame(width: 44, height: 44).frame(width: 52, height: 52)
                        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    VStack(alignment: .leading, spacing: 7) {
                        Text(verbatim: "\(day) / \(next.day)").font(.uDisplay(20, weight: .medium)).foregroundStyle(UPalette.ink)
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(UTones.of(.rest).track)
                                Capsule().fill(LinearGradient(colors: [UPalette.goldDeep, UPalette.goldLight], startPoint: .leading, endPoint: .trailing))
                                    .frame(width: geo.size.width * part)
                            }
                        }
                        .frame(height: 5)
                    }
                }
                .padding(.horizontal, 4)
            }
            HStack(spacing: 0) {
                ForEach(kinds, id: \.name) { kind in
                    let won = day >= kind.day, isNext = kind.name == next?.name
                    VStack(spacing: 3) {
                        ZStack {
                            if isNext && !reduceMotion {
                                Circle().strokeBorder(UPalette.gold, lineWidth: 1.5).frame(width: 44, height: 44)
                                    .scaleEffect(beat ? 1.45 : 1).opacity(beat ? 0 : 0.8)
                            }
                            Circle().fill(won ? UPalette.gold.opacity(0.22) : UTones.of(.rest).raised).frame(width: 44, height: 44)
                                .overlay { Circle().strokeBorder(won ? UPalette.gold : isNext ? UPalette.gold.opacity(0.7) : Color.white.opacity(0.08), lineWidth: 1.5) }
                            Image("tree_" + kind.name).resizable().scaledToFit().frame(width: 34, height: 34)
                                .saturation(won ? 1 : 0).opacity(won ? 1 : isNext ? 0.7 : 0.4)
                        }
                        Text(uKey("u.wood.kind.", kind.name)).font(.caption2.weight(.semibold))
                            .foregroundStyle(won ? UPalette.ink : UPalette.dim).lineLimit(1).minimumScaleFactor(0.7)
                        Text(verbatim: "\(kind.day)").font(.uDisplay(15, weight: .medium))
                            .foregroundStyle(won ? UPalette.gold : isNext ? UPalette.ink : UPalette.dim)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(.horizontal, 12).padding(.vertical, 14)
        .progressLit(corner: 24)
        .accessibilityElement(children: .combine)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeOut(duration: 2).repeatForever(autoreverses: false)) { beat = true }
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
