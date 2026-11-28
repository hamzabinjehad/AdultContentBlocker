import Charts
import SwiftUI

/// Progress, laid out as on Android (UnrotProgress.kt): the wood edge to edge with
/// the one gold number, Week / Month / All, the next kind of tree, the gauge
/// (feed time against the person's before), four habits and what was earned.
/// Below them, what the iPhone keeps on top: the path, the feed chart, the hard
/// hours, how the week felt and the private "kept out" card. A heavy day is a
/// small plant, never a dead one; nothing here is ever wiped.
struct UnrotProgressView: View {
    @AppStorage(ReminderScheduler.enabledKey) private var remindersOn = false
    @Environment(\.dynamicTypeSize) private var typeSize
    /// Rows that sit side by side stack once text is at an accessibility size.
    private var rowLayout: AnyLayout {
        typeSize.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading, spacing: 6))
                                     : AnyLayout(HStackLayout(alignment: .firstTextBaseline))
    }
    @ObservedObject var store: UnrotStore
    let facts: UnrotShieldFacts
    let now: Date
    @State private var explain = false
    @State private var range: ChartRange = .week
    /// The wood's own switch: 0 week, 1 month, 2 all.
    @State private var woodRange = 0
    @State private var seedBox = false
    @State private var quietNights = 0
    @State private var pathOpen = false
    private static let trendIcons = ["arrow.down.right", "arrow.up.right"]
    @State private var scrubDay: Date?
    @State private var openDay: DayRef?
    /// The habit rings fill once, when Progress first appears.
    @State private var grown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var onOpenNotes: (Date) -> Void = { _ in }
    var onCheckIn: () -> Void = {}
    @Environment(\.horizontalSizeClass) private var sizeClass

    private var week: [Date] { UnrotFormat.lastDays(7, now: now) }
    private var measuredWeek: [Int] {
        week.dropLast().compactMap { store.feed[UnrotFormat.dayKey($0)] }
    }
    private var nowAverage: Int? {
        measuredWeek.isEmpty ? nil : measuredWeek.reduce(0, +) / measuredWeek.count
    }

    /// Growth only: stage, time given back and the day. Never adult numbers.
    @MainActor private var shareImage: Image? {
        let renderer = ImageRenderer(content: ShareCard(stage: store.forest().stage,
                                                        givenBack: store.givenBackMinutes, day: store.day(now)))
        renderer.scale = 3
        return renderer.uiImage.map { Image(uiImage: $0) }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                UTitleBar(title: "u.tab.progress") {
                    ShareLink(item: shareImage ?? Image(systemName: "leaf"),
                              preview: SharePreview(Text("u.share.title"), image: shareImage ?? Image(systemName: "leaf"))) {
                        Image(systemName: "square.and.arrow.up").font(.title3).foregroundStyle(UPalette.ink)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(Text("u.share.button"))
                    Button { explain = true } label: {
                        Image(systemName: "questionmark.circle").font(.title3).foregroundStyle(UPalette.ink)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(Text("u.progress.explain"))
                }
                // The wood opens the page, edge to edge, and carries the one gold number (UnrotWood.swift).
                // The forest opens the page: clean days in all, and every tree that left the glass.
                UnrotForestCard(store: store, now: now)
                // The seed box: kinds open with the time given back.
                Button { seedBox = true } label: {
                    HStack(spacing: 12) {
                        Image("obj_sprout").resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("u.seed.title").font(.uDisplay(17, weight: .regular)).foregroundStyle(UPalette.ink)
                            Group {
                                if let next = TreeRuns.nextSeed(givenBack: store.givenBackMinutes), let need = TreeRuns.seedMinutes(next) {
                                    Text("u.seed.progress \(UnrotFormat.short(minutes: store.givenBackMinutes)) \(UnrotFormat.short(minutes: need))")
                                } else {
                                    Text("u.seed.allOpen")
                                }
                            }
                            .font(.footnote).foregroundStyle(UPalette.dim)
                        }
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
                    }
                    .padding(.horizontal, 14).padding(.vertical, 12)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                // Week, month or all time; then the next kind of tree as one row.
                ProgressRangeSwitch(range: $woodRange)
                switch woodRange {
                case 0: UnrotWeekCard(store: store, now: now)
                case 1: UnrotRangeCard(store: store, now: now, days: 30, feedWatched: facts.feedWatched)
                default: UnrotRangeCard(store: store, now: now, days: 0, feedWatched: facts.feedWatched)
                }
                gauge
                habits
                earned
                // What the iPhone keeps on top of Android's page, all real records, further down.
                bars
                pullHours
                moodWeek
                keptOut
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .sheet(isPresented: $explain) { explainer }
        .sheet(isPresented: $seedBox) {
            UnrotSeedBoxSheet(store: store, now: now)
        }
        .sheet(item: $openDay) { ref in
            UnrotDayView(store: store, date: ref.date) {
                let day = ref.date
                openDay = nil
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { onOpenNotes(day) }
            }
        }
        .onAppear { quietNights = Self.readQuietNights() }
    }

    // MARK: - Gauge

    /// "Am I better than before?" as one arc and two lines: before and now. With no
    /// measured day yet the same card says so in words instead of an empty gauge.
    private var gauge: some View {
        let before = store.answers.beforeMinutes
        let day = max(1, store.day(now))
        return Button { explain = true } label: {
            VStack(spacing: 12) {
                if before > 0, let nowMinutes = nowAverage {
                    let percent = GivenBack.percent(before: before, now: nowMinutes)
                    let part = percent < 0 ? min(1, Double(-percent) / 100) : 0
                    VStack(spacing: 4) {
                        ZStack(alignment: .bottom) {
                            ZStack {
                                Circle().trim(from: 0.5, to: 1)
                                    .stroke(Color.white.opacity(0.09), style: StrokeStyle(lineWidth: 13, lineCap: .round))
                                if part > 0 {
                                    Circle().trim(from: 0.5, to: 0.5 + 0.5 * part)
                                        .stroke(LinearGradient(colors: [Color(red: 0.624, green: 0.816, blue: 0.478), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                               startPoint: .leading, endPoint: .trailing),
                                                style: StrokeStyle(lineWidth: 13, lineCap: .round))
                                }
                            }
                            .frame(width: 219, height: 219)
                            .padding(6.5)
                            .frame(width: 232, height: 124, alignment: .top)
                            .clipped()
                            Text(verbatim: "\(abs(percent))%")
                                .font(.uDisplay(50, weight: .regular))
                                .foregroundStyle(LinearGradient(colors: [Color(red: 1, green: 0.965, blue: 0.863),
                                                                         Color(red: 0.973, green: 0.91, blue: 0.753), UPalette.gold],
                                                                startPoint: .top, endPoint: .bottom))
                                .accessibilityAddTraits(.isHeader)
                        }
                        Text(LocalizedStringKey(percent <= 0 ? "u.pr.lessThanBefore" : "u.pr.moreThanBefore"))
                            .font(.system(size: 14)).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    // now and before on one line; the bar is what is left of the old time
                    let nowValue = Text(verbatim: UnrotFormat.short(minutes: nowMinutes)).foregroundColor(UPalette.ink).fontWeight(.semibold)
                    let beforeValue = Text(verbatim: UnrotFormat.short(minutes: before)).foregroundColor(UPalette.ink).fontWeight(.semibold)
                    HStack(spacing: 10) {
                        Text("u.pr.now \(nowValue)")
                            .lineLimit(1)
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color.white.opacity(0.10))
                                Capsule().fill(LinearGradient(colors: [Color(red: 0.624, green: 0.816, blue: 0.478), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                              startPoint: .leading, endPoint: .trailing))
                                    .frame(width: geo.size.width * min(1, max(0.03, Double(nowMinutes) / Double(before))))
                            }
                        }
                        .frame(height: 6)
                        Text("u.pr.before \(beforeValue)")
                            .lineLimit(1)
                    }
                    .font(.system(size: 13)).foregroundStyle(UPalette.dim)
                } else {
                    HStack(spacing: 14) {
                        Image("obj_hourglass").resizable().scaledToFit().frame(width: 44, height: 44).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 3) {
                            Group {
                                if before > 0 { Text("u.pr.firstTitle") }
                                else if day <= 7 { Text("u.pr.learnTitle \(day)") }
                                else { Text("u.pr.learnWaitTitle") }
                            }
                            .font(.uDisplay(21, weight: .regular)).foregroundStyle(UPalette.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                            Group {
                                if !facts.feedWatched { Text("u.feed.notWatched") }
                                else if before > 0 { Text("u.pr.firstBody \(UnrotFormat.short(minutes: before))") }
                                else { Text(LocalizedStringKey(day <= 7 ? "u.pr.learnBody" : "u.pr.learnWaitBody")) }
                            }
                            .font(.system(size: 14)).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                    // The wait has an end: one bar for each day of the first week, filled as they pass.
                    if before == 0 && day <= 7 {
                        HStack(spacing: 6) {
                            ForEach(1...7, id: \.self) { i in
                                Capsule()
                                    .fill(i <= day ? AnyShapeStyle(LinearGradient(colors: [Color(red: 0.773, green: 0.604, blue: 0.31), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                                                    startPoint: .leading, endPoint: .trailing))
                                          : AnyShapeStyle(Color(red: 0.173, green: 0.173, blue: 0.188)))
                                    .frame(height: 6)
                            }
                        }
                        .accessibilityHidden(true)
                    }
                }
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .progressLit(corner: 24)
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - Habits

    private struct Habit: Identifiable {
        let id: String
        let art: String
        let tint: Color
        let title: LocalizedStringKey
        let value: Text
        let unit: LocalizedStringKey
        let part: Double
    }

    /// Quiet nights a week from the saved rule (iPhone keeps no history of past rules).
    private static func readQuietNights() -> Int {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              let config = try? AppUsageConfiguration.load(defaults), config.mode == .quietHours else { return 0 }
        return (config.days & AppUsageConfiguration.allDays).nonzeroBitCount
    }

    /// Four habits, two by two: a ring round a brass object, one value, a two-word unit.
    /// With nothing yet, the value is an invitation instead of a zero.
    private var habits: some View {
        let breaths = week.reduce(0) { $0 + (store.breaths[UnrotFormat.dayKey($1)] ?? 0) }
        let tries = store.triesThisWeek(now)
        let focusLeft = store.focusActive ? max(1, Int((store.focusUntil - now.timeIntervalSince1970) / 60)) : 0
        let list = [
            quietNights > 0
                ? Habit(id: "sleep", art: "obj_moon", tint: Color(red: 0.624, green: 0.69, blue: 1), title: "u.pr.sleep",
                        value: Text(verbatim: "\(quietNights)/7"), unit: "u.pr.sleepUnit", part: Double(quietNights) / 7)
                : Habit(id: "sleep", art: "obj_moon", tint: Color(red: 0.624, green: 0.69, blue: 1), title: "u.pr.sleep",
                        value: Text("u.pr.sleepAdd"), unit: "u.pr.sleepAddUnit", part: 0.04),
            focusLeft > 0
                ? Habit(id: "focus", art: "obj_target", tint: UPalette.gold, title: "u.meter.focus",
                        value: Text(verbatim: UnrotFormat.short(minutes: focusLeft)), unit: "u.pr.focusUnit",
                        part: min(1, max(0.1, Double(focusLeft) / Double(max(1, store.focusLength)))))
                : Habit(id: "focus", art: "obj_target", tint: UPalette.gold, title: "u.meter.focus",
                        value: Text("u.pr.focusStart"), unit: "u.pr.focusStartUnit", part: 0.04),
            breaths > 0
                ? Habit(id: "calm", art: "obj_wave", tint: Color(red: 0.561, green: 0.878, blue: 0.416), title: "u.meters.title",
                        value: Text(verbatim: "\(breaths)"), unit: "u.pr.calmUnit", part: min(1, max(0.04, Double(breaths) / 21)))
                : Habit(id: "calm", art: "obj_wave", tint: Color(red: 0.561, green: 0.878, blue: 0.416), title: "u.meters.title",
                        value: Text("u.pr.calmTry"), unit: "u.pr.calmTryUnit", part: 0.04),
            Habit(id: "kept", art: "obj_shield", tint: Color(red: 0.898, green: 0.561, blue: 0.478), title: "u.pr.kept",
                  value: Text(verbatim: "\(tries)"), unit: "u.pr.keptUnit", part: tries > 0 ? 1 : 0.04)
        ]
        return VStack(spacing: 9) {
            ForEach(0..<2, id: \.self) { row in
                HStack(spacing: 9) {
                    habitTile(list[row * 2]).frame(maxHeight: .infinity)
                    habitTile(list[row * 2 + 1]).frame(maxHeight: .infinity)
                }
                .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func habitTile(_ h: Habit) -> some View {
        HStack(spacing: 11) {
            ZStack {
                Circle().stroke(Color.white.opacity(0.10), lineWidth: 4.5)
                Circle().trim(from: 0, to: grown || reduceMotion ? h.part : 0)
                    .stroke(h.tint, style: StrokeStyle(lineWidth: 4.5, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.9).delay(0.25), value: grown)
                Image(h.art).resizable().scaledToFit().frame(width: 32, height: 32)
            }
            .frame(width: 56, height: 56)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(h.title).font(.system(size: 12.5)).foregroundStyle(UPalette.dim).lineLimit(1)
                h.value.font(.uDisplay(24, weight: .regular)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.7)
                Text(h.unit).font(.system(size: 11.5)).foregroundStyle(UPalette.dim).lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12).padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .progressLit(corner: 22)
        .accessibilityElement(children: .combine)
        .onAppear { grown = true }
    }

    // MARK: - Earned

    /// What the days so far have earned: reached in colour, the next ones waiting. Nothing here can be lost.
    private var earned: some View {
        let day = max(1, store.day(now))
        let medals: [(at: Int, art: String, label: Text)] = [
            (2, "obj_leaf", Text("u.pr.firstTree")), (7, "obj_medal", Text("u.pr.days \(7)")),
            (14, "obj_trophy", Text("u.pr.days \(14)")), (30, "obj_star", Text("u.pr.days \(30)"))
        ]
        return VStack(alignment: .leading, spacing: 9) {
            Text("u.pr.earned").font(.uDisplay(22, weight: .regular)).foregroundStyle(UPalette.ink)
                .padding(.leading, 2).padding(.top, 6)
                .accessibilityAddTraits(.isHeader)
            HStack(spacing: 9) {
                ForEach(0..<medals.count, id: \.self) { index in
                    let medal = medals[index]
                    let won = day >= medal.at
                    VStack(spacing: 5) {
                        Image(medal.art).resizable().scaledToFit().frame(width: 40, height: 40)
                            .saturation(won ? 1 : 0).opacity(won ? 1 : 0.4)
                        medal.label.font(.caption2.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.7)
                            .foregroundStyle(won ? UPalette.ink : UPalette.dim.opacity(0.6))
                    }
                    .padding(.horizontal, 4).padding(.vertical, 11)
                    .frame(maxWidth: .infinity)
                    .background {
                        if won {
                            RadialGradient(colors: [UPalette.gold.opacity(0.20), .clear], center: .center, startRadius: 0, endRadius: 50)
                        }
                    }
                    .progressLit(corner: 20)
                    .overlay {
                        if won {
                            RoundedRectangle(cornerRadius: 20, style: .continuous)
                                .strokeBorder(LinearGradient(colors: [UPalette.gold.opacity(0.55), UPalette.gold.opacity(0.2)],
                                                             startPoint: .top, endPoint: .bottom), lineWidth: 1)
                        }
                    }
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(won ? .isSelected : [])
                }
            }
        }
    }

    // MARK: - Your path

    /// The seven stages, the day each was reached (tap opens it) and how far the next is.
    private var path: some View {
        let steps = StagePath.steps(dailyWater: store.dailyWater(now: now), startDay: store.startedAt.map { UnrotFormat.dayKey($0) },
                                    jarTrees: store.water.jarTrees)
        let current = store.water.stage
        return ProgressCardBox {
            HStack {
                ULabel("u.path.title")
                Spacer()
                Button {
                    withAnimation(.easeInOut(duration: 0.25)) { pathOpen.toggle() }
                } label: {
                    Text(pathOpen ? "u.path.less" : "u.path.all").font(.caption.weight(.bold)).foregroundStyle(UPalette.goldLight)
                }
            }
            if !pathOpen { compactPath(steps: steps, current: current) }
            if pathOpen {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(steps, id: \.stage) { step in
                    let reachedDate = step.reached.flatMap { UnrotFormat.date(fromKey: $0) }
                    Button { if let reachedDate { openDay = DayRef(date: reachedDate) } } label: {
                        HStack(alignment: .center, spacing: 12) {
                            ZStack {
                                Circle().fill(step.stage <= current ? AnyShapeStyle(UPalette.goldFill) : AnyShapeStyle(Color.white.opacity(0.08)))
                                Image(systemName: step.stage <= current ? "checkmark" : step.stage == current + 1 ? "leaf" : "lock.fill")
                                    .font(.caption.weight(.bold))
                                    .foregroundStyle(step.stage <= current ? UPalette.onGold : UPalette.dim)
                            }
                            .frame(width: 30, height: 30)
                            VStack(alignment: .leading, spacing: 1) {
                                Text(LocalizedStringKey(GlassStage.nameKeys[step.stage])).font(.subheadline.weight(.bold))
                                    .foregroundStyle(step.stage <= current + 1 ? UPalette.ink : UPalette.dim)
                                if let reachedDate {
                                    Text(reachedDate.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)))
                                        .font(.caption).foregroundStyle(UPalette.dim)
                                } else if step.stage == current + 1, let left = store.water.toNextStage {
                                    Text("u.glass.next \(UnrotFormat.short(minutes: left))").font(.caption).foregroundStyle(UPalette.goldLight)
                                } else {
                                    Text(verbatim: UnrotFormat.short(minutes: GlassStage.thresholds[step.stage]))
                                        .font(.caption).foregroundStyle(UPalette.dim.opacity(0.7))
                                }
                            }
                            Spacer()
                            if reachedDate != nil {
                                Image(systemName: "chevron.forward").font(.caption2.weight(.bold)).foregroundStyle(UPalette.dim)
                            }
                        }
                        .padding(.vertical, 6)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .disabled(reachedDate == nil)
                    .accessibilityElement(children: .combine)
                    if step.stage < GlassStage.last {
                        Rectangle().fill(step.stage < current ? UPalette.gold : Color.white.opacity(0.1))
                            .frame(width: 2, height: 10).padding(.leading, 14)
                            .accessibilityHidden(true)
                    }
                }
            }
            }
        }
    }

    /// Seven dots on one line, the current stage named, and the next one's distance.
    private func compactPath(steps: [StagePath.Step], current: Int) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 0) {
                ForEach(steps, id: \.stage) { step in
                    Circle()
                        .fill(step.stage <= current ? AnyShapeStyle(UPalette.goldFill) : AnyShapeStyle(Color.white.opacity(0.12)))
                        .frame(width: step.stage == current ? 18 : 10, height: step.stage == current ? 18 : 10)
                        .overlay { if step.stage == current { Circle().stroke(UPalette.gold.opacity(0.35), lineWidth: 5) } }
                    if step.stage < GlassStage.last {
                        Rectangle().fill(step.stage < current ? UPalette.gold : Color.white.opacity(0.12)).frame(height: 2)
                    }
                }
            }
            .padding(.horizontal, 4)
            .accessibilityHidden(true)
            rowLayout {
                HStack(alignment: .firstTextBaseline) {
                    Text(LocalizedStringKey(GlassStage.nameKeys[current])).font(.headline).foregroundStyle(UPalette.ink)
                        .fixedSize()
                    if let key = steps[current].reached, let date = UnrotFormat.date(fromKey: key) {
                        Text(date.formatted(.dateTime.day().month(.abbreviated))).font(.caption).foregroundStyle(UPalette.dim)
                    }
                }
                if !typeSize.isAccessibilitySize { Spacer() }
                if current < GlassStage.last, let left = store.water.toNextStage {
                    let nextName = Text(LocalizedStringKey(GlassStage.nameKeys[current + 1]))
                    let leftText = UnrotFormat.short(minutes: left)
                    Text("u.stageUp.next \(nextName) \(leftText)").font(.caption.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                }
            }
            .accessibilityElement(children: .combine)
        }
    }

    // MARK: - Feed chart (Swift Charts)

    /// Feed time per day for the chosen range, with the before line. Tap or drag
    /// across the bars to read a day; tap opens it.
    private var bars: some View {
        let days = UnrotFormat.lastDays(range.rawValue, now: now)
        let points = days.map { (date: $0, minutes: store.feed[UnrotFormat.dayKey($0)]) }
        let before = store.answers.beforeMinutes
        let shown = scrubDay.flatMap { d in points.first { Calendar.current.isDate($0.date, inSameDayAs: d) } }
        return ProgressCardBox {
            rowLayout {
                ULabel(range == .week ? "u.week.title" : "u.range.monthTitle")
                if !typeSize.isAccessibilitySize { Spacer() }
                HStack(spacing: 2) {
                    ForEach(ChartRange.allCases, id: \.self) { value in
                        Button {
                            withAnimation(.easeInOut(duration: 0.25)) { range = value }
                        } label: {
                            Text(LocalizedStringKey(value.titleKey))
                                .font(.caption.weight(range == value ? .bold : .regular))
                                .lineLimit(1).fixedSize()
                                .foregroundStyle(range == value ? Color(red: 0.14, green: 0.09, blue: 0.03) : UPalette.dim)
                                .padding(.horizontal, 12).frame(minHeight: 32)
                                .background(range == value ? Color(red: 1, green: 0.97, blue: 0.90) : .clear, in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(range == value ? .isSelected : [])
                    }
                }
                .padding(3)
                .background(Color.white.opacity(0.08), in: Capsule())
            }
            if let trend = WeekTrend.make(days14: UnrotFormat.lastDays(14, now: now).map { UnrotFormat.dayKey($0) },
                                          today: store.today(now), feed: store.feed) {
                // Only the change: the card's own "a day" figure is in the numbers below.
                let change = "\(abs(trend.percent))%"
                HStack(spacing: 6) {
                    Image(systemName: Self.trendIcons[trend.percent <= 0 ? 0 : 1])
                    Text(trend.percent <= 0 ? "u.trend.downOnly \(change)" : "u.trend.upOnly \(change)")
                }
                .font(.footnote.weight(.semibold))
                .foregroundStyle(trend.percent <= 0 ? UPalette.leaf : UPalette.warn)
            }
            // The day under the finger, or the hint.
            Group {
                if let shown {
                    HStack(spacing: 6) {
                        Text(shown.date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)))
                            .foregroundStyle(UPalette.ink)
                        Text(verbatim: shown.minutes.map { UnrotFormat.short(minutes: $0) } ?? "—")
                            .foregroundStyle(UPalette.goldLight)
                    }
                    .font(.footnote.weight(.semibold))
                } else if points.contains(where: { $0.minutes != nil }) {
                    Text("u.chart.tapHint").font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
            .frame(minHeight: 18, alignment: .leading)
            Chart {
                ForEach(points, id: \.date) { point in
                    if let minutes = point.minutes {
                        BarMark(x: .value("Day", point.date, unit: .day), y: .value("Minutes", minutes))
                            .foregroundStyle(LinearGradient(colors: [UPalette.goldLight, Color(red: 0.788, green: 0.553, blue: 0.133)],
                                                            startPoint: .top, endPoint: .bottom))
                            .cornerRadius(range == .week ? 7 : 3)
                            .opacity(scrubDay == nil || Calendar.current.isDate(point.date, inSameDayAs: scrubDay!) ? 1 : 0.45)
                    }
                }
                if before > 0 {
                    RuleMark(y: .value("Before", before))
                        .foregroundStyle(Color.white.opacity(0.7))
                        .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
                        .annotation(position: .bottom, alignment: .trailing, spacing: 3) {
                            Text("u.feed.aim \(UnrotFormat.short(minutes: before))")
                                .font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim)
                        }
                }
            }
            .chartYScale(domain: 0...max(before, points.compactMap(\.minutes).max() ?? 0, 60))
            // Every day of the range has its place, measured or not.
            .chartXScale(domain: (days.first ?? now)...(Calendar.current.date(byAdding: .day, value: 1, to: days.last ?? now) ?? now))
            .chartYAxis(.hidden)
            .chartXAxis {
                AxisMarks(values: .stride(by: .day, count: range == .week ? 1 : 7)) { _ in
                    AxisValueLabel(format: range == .week ? .dateTime.weekday(.narrow) : .dateTime.day().month(.defaultDigits),
                                   centered: true)
                        .foregroundStyle(UPalette.dim)
                }
            }
            .chartOverlay { proxy in
                GeometryReader { geo in
                    Rectangle().fill(.clear).contentShape(Rectangle())
                        .gesture(DragGesture(minimumDistance: 0)
                            .onChanged { value in scrubDay = day(at: value.location, proxy: proxy, geo: geo) }
                            .onEnded { value in
                                if let d = day(at: value.location, proxy: proxy, geo: geo),
                                   abs(value.translation.width) < 8 { openDay = DayRef(date: d) }
                                scrubDay = nil
                            })
                }
            }
            .frame(height: 150)
            .overlay {
                if points.allSatisfy({ $0.minutes == nil }) {
                    VStack(spacing: 6) {
                        Image(systemName: "chart.bar").font(.title2).foregroundStyle(UPalette.dim)
                        Text("u.chart.empty").font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 24)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text("u.week.title"))
            .accessibilityChartDescriptor(FeedChartDescriptor(points: points))
            if points.contains(where: { $0.minutes != nil }) { rangeNumbers(days) }
            Text(facts.feedWatched ? "u.week.legend" : "u.feed.notWatched")
                .font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// Average, days under before, the lightest day (tap opens it) and time given back in the range.
    private func rangeNumbers(_ days: [Date]) -> some View {
        let stats = RangeStats.make(days: days.map { UnrotFormat.dayKey($0) }, today: store.today(now),
                                    feed: store.feed, gains: store.gains, before: store.answers.beforeMinutes)
        let lightestDate = stats.lightest.flatMap { l in days.first { UnrotFormat.dayKey($0) == l.key } }
        return HStack(spacing: 0) {
            stat(stats.average.map { UnrotFormat.short(minutes: $0) } ?? "—", "u.stat.average")
            stat("\(stats.underBefore)/\(stats.measuredDays)", "u.stat.under")
            Button { if let lightestDate { openDay = DayRef(date: lightestDate) } } label: {
                stat(lightestDate.map { $0.formatted(.dateTime.weekday(.abbreviated)) } ?? "—", "u.stat.lightest", tappable: lightestDate != nil)
            }
            .buttonStyle(.plain)
            .disabled(lightestDate == nil)
            stat(UnrotFormat.short(minutes: stats.givenBack), "u.stat.given")
        }
        .padding(.vertical, 6)
        .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private func stat(_ value: String, _ label: LocalizedStringKey, tappable: Bool = false) -> some View {
        VStack(spacing: 2) {
            Text(verbatim: value).font(.subheadline.weight(.bold))
                .foregroundStyle(tappable ? UPalette.goldLight : UPalette.ink).lineLimit(1).minimumScaleFactor(0.7)
            Text(label).font(.caption2).foregroundStyle(UPalette.dim).multilineTextAlignment(.center).lineLimit(2)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private func day(at location: CGPoint, proxy: ChartProxy, geo: GeometryProxy) -> Date? {
        let origin = geo[proxy.plotAreaFrame].origin
        guard let date: Date = proxy.value(atX: location.x - origin.x) else { return nil }
        let day = Calendar.current.startOfDay(for: date)
        return day <= Calendar.current.startOfDay(for: now) ? day : nil
    }

    // MARK: - How the week felt

    private var moodWeek: some View {
        let entries = week.map { store.checkIns[UnrotFormat.dayKey($0)] }
        let pull = MoodWeek.topPull(entries.compactMap { $0?.pull })
        return ProgressCardBox {
            ULabel("u.mood.weekTitle")
            HStack(spacing: 6) {
                ForEach(Array(zip(week, entries)), id: \.0) { date, entry in
                    Button { openDay = DayRef(date: date) } label: {
                    VStack(spacing: 6) {
                        Image(systemName: entry.map { UnrotCheckInSheet.moods[max(0, min(4, $0.mood))].0 } ?? "circle.dotted")
                            .font(.body)
                            .foregroundStyle(entry == nil ? UPalette.dim.opacity(0.5) : UPalette.goldLight)
                            .frame(width: 36, height: 36)
                            .background(entry == nil ? Color.clear : UPalette.gold.opacity(0.12), in: Circle())
                        Text(date.formatted(.dateTime.weekday(.narrow))).font(.caption2).foregroundStyle(UPalette.dim)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityElement()
                    .accessibilityLabel(Text(date.formatted(.dateTime.weekday(.wide))))
                    .accessibilityAddTraits(.isButton)
                    .accessibilityValue(entry.map { Text(UnrotCheckInSheet.moods[max(0, min(4, $0.mood))].1) } ?? Text("u.garden.none"))
                }
            }
            if store.checkedInToday == nil {
                UPillButton(title: "u.tool.checkin", action: onCheckIn)
            }
            if let pull {
                let pullName = Text(uKey("u.pull.", pull))
                Text("u.mood.topPull \(pullName)").font(.footnote).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
            } else {
                Text("u.mood.empty").font(.footnote).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: - Kept out (private)

    // MARK: - When the pull comes

    /// Pauses by hour, the busiest two hours in gold, and a reminder that
    /// lands just before them. Hidden until there are enough pauses.
    @ViewBuilder private var pullHours: some View {
        let buckets = PullHours.buckets(store.pauseTimes)
        if let peak = PullHours.peak(buckets) {
            let top = max(1, buckets.max() ?? 1)
            let slotKey = PullHours.slot(beforeHour: peak)
            let covered = remindersOn && store.answers.when.contains(slotKey)
            ProgressCardBox {
                ULabel("u.pullHours.title")
                HStack(alignment: .bottom, spacing: 3) {
                    ForEach(0..<24, id: \.self) { hour in
                        let inPeak = hour == peak || hour == (peak + 1) % 24
                        Capsule()
                            .fill(inPeak ? AnyShapeStyle(UPalette.goldFill) : AnyShapeStyle(Color.white.opacity(buckets[hour] > 0 ? 0.28 : 0.08)))
                            .frame(height: max(4, 56 * Double(buckets[hour]) / Double(top)))
                            .frame(maxWidth: .infinity)
                    }
                }
                .frame(height: 56, alignment: .bottom)
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityHidden(true)
                // Each label starts at its own hour's bar.
                GeometryReader { geo in
                    ForEach([0, 6, 12, 18], id: \.self) { hour in
                        Text(verbatim: hourLabel(hour)).font(.caption2).foregroundStyle(UPalette.dim)
                            .fixedSize()
                            .offset(x: geo.size.width * Double(hour) / 24)
                    }
                }
                .frame(height: 14)
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityHidden(true)
                let from = hourLabel(peak), to = hourLabel((peak + 2) % 24)
                Text("u.pullHours.peak \(from) \(to)").font(.subheadline).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                if let slot = ReminderPlan.slots[slotKey] {
                    let at = slotTime(slot)
                    if covered {
                        Label { Text("u.pullHours.covered \(at)") } icon: { Image(systemName: "bell.badge") }
                            .font(.footnote).foregroundStyle(UPalette.leaf)
                    } else {
                        UPillButton(title: "u.pullHours.remind \(at)", systemImage: "bell") { remind(before: slotKey) }
                    }
                }
            }
        }
    }

    private func hourLabel(_ hour: Int) -> String {
        let date = Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: now) ?? now
        return date.formatted(.dateTime.hour())
    }

    private func slotTime(_ slot: ReminderPlan.Slot) -> String {
        let date = Calendar.current.date(bySettingHour: slot.hour, minute: slot.minute, second: 0, of: now) ?? now
        return date.formatted(date: .omitted, time: .shortened)
    }

    /// Adds the slot to the person's times, turns reminders on (asking iOS
    /// once, from this tap) and plans the coming week.
    private func remind(before slotKey: String) {
        store.update { if !$0.when.contains(slotKey) { $0.when.append(slotKey) } }
        let when = store.answers.when
        Task {
            guard await ReminderScheduler.requestPermission() else { return }
            await MainActor.run { remindersOn = true }
            await ReminderScheduler.reschedule(on: true, when: when)
        }
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    private var keptOut: some View {
        ProgressCardBox {
            HStack(spacing: 8) {
                Image(systemName: "shield.lefthalf.filled").foregroundStyle(UPalette.leaf)
                ULabel("u.kept.title")
            }
            HStack(spacing: 10) {
                keptTile("\([UnrotShieldFacts.Pane.safari, .everyApp, .screenTime].filter { facts.on[$0] == true }.count)/3",
                         "u.kept.layers")
                keptTile("\(store.triesThisWeek(now))", "u.kept.tries")
                keptTile("\(store.seams)", "u.kept.seams")
            }
            Label("u.kept.private", systemImage: "lock.fill").font(.caption).foregroundStyle(UPalette.dim)
        }
    }

    private func keptTile(_ value: String, _ label: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: value).font(.uDisplay(22)).foregroundStyle(UPalette.ink)
            Text(label).font(.caption2).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    private var explainer: some View {
        USheet(title: "u.explain.title") {
            Text("u.explain.gauge").foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            ULabel("u.explain.slipTitle")
            Text("u.explain.slip").foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            Text("u.info.iphone").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// A pot with a plant whose size is the day's gain. Never dead.
struct Pot: View, Animatable {
    var size: Double
    /// Lets a plant grow smoothly when its size changes.
    var animatableData: Double {
        get { size }
        set { size = newValue }
    }

    var body: some View {
        Canvas { context, canvas in
            let w = canvas.width, h = canvas.height
            let potTop = h * 0.68
            var pot = Path()
            pot.move(to: CGPoint(x: w * 0.22, y: potTop))
            pot.addLine(to: CGPoint(x: w * 0.78, y: potTop))
            pot.addLine(to: CGPoint(x: w * 0.68, y: h))
            pot.addLine(to: CGPoint(x: w * 0.32, y: h))
            pot.closeSubpath()
            context.fill(pot, with: .color(Color(red: 0.70, green: 0.42, blue: 0.24)))
            guard size > 0 else { return }
            let stem = potTop * size * 0.9
            var line = Path()
            line.move(to: CGPoint(x: w / 2, y: potTop))
            line.addLine(to: CGPoint(x: w / 2, y: potTop - stem))
            context.stroke(line, with: .color(Color(red: 0.36, green: 0.62, blue: 0.33)), lineWidth: 2.5)
            let leaf = max(5, 16 * size)
            for (dx, dy) in [(-1.0, 0.55), (1.0, 0.8)] {
                let y = potTop - stem * dy
                let rect = CGRect(x: w / 2 + (dx < 0 ? -leaf : 0), y: y - leaf * 0.35, width: leaf, height: leaf * 0.7)
                context.fill(Path(ellipseIn: rect), with: .color(UPalette.leaf))
            }
            if size >= 0.85 {
                context.fill(Path(ellipseIn: CGRect(x: w / 2 - 5, y: potTop - stem - 5, width: 10, height: 10)),
                             with: .color(UPalette.gold))
            }
        }
    }
}

/// VoiceOver's audio graph for the feed chart.
struct FeedChartDescriptor: AXChartDescriptorRepresentable {
    let points: [(date: Date, minutes: Int?)]

    func makeChartDescriptor() -> AXChartDescriptor {
        let measured = points.compactMap { p in p.minutes.map { (p.date, $0) } }
        let x = AXCategoricalDataAxisDescriptor(title: "Day",
            categoryOrder: measured.map { $0.0.formatted(.dateTime.weekday(.abbreviated).day()) })
        let y = AXNumericDataAxisDescriptor(title: "Minutes", range: 0...Double(max(60, measured.map(\.1).max() ?? 0)),
                                            gridlinePositions: []) { "\(Int($0)) min" }
        let series = AXDataSeriesDescriptor(name: "Feed time", isContinuous: false,
            dataPoints: measured.map { .init(x: $0.0.formatted(.dateTime.weekday(.abbreviated).day()), y: Double($0.1)) })
        return AXChartDescriptor(title: "Feed time", summary: nil, xAxis: x, yAxis: y, additionalAxes: [], series: [series])
    }
}

