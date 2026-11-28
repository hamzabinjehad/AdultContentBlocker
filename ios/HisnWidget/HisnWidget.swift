import SwiftUI
import WidgetKit

/// Hisn outside the app (mockup screen 6): the nights of light with today's three on the Home Screen, and on
/// the Lock Screen the next prayer and "today 2 of 3". It reads only the small snapshot the app writes to the
/// App Group (`HisnHabitSnapshot`): nights, today's three, the prayer times. Never notes, slips or anything blocked.

struct HisnSnapshot {
    let day: Int
    let nights: Int
    let done: [Bool]
    let sealed: Bool
    let times: [Date]
    let arabic: Bool
    let sayings: [(day: Int, text: String, source: String)]

    static let key = "hisn.widget.snapshot"

    static func load() -> HisnSnapshot? {
        guard let d = UserDefaults(suiteName: Edition.appGroup)?.dictionary(forKey: key),
              let day = d["day"] as? Int, let nights = d["nights"] as? Int else { return nil }
        return HisnSnapshot(day: day, nights: nights, done: d["done"] as? [Bool] ?? [false, false, false],
                            sealed: d["sealed"] as? Bool ?? false,
                            times: (d["times"] as? [Double] ?? []).map { Date(timeIntervalSince1970: $0) },
                            arabic: d["ar"] as? Bool ?? false,
                            sayings: (d["sayings"] as? [[String: Any]] ?? []).compactMap {
                                guard let day = $0["day"] as? Int, let text = $0["text"] as? String else { return nil }
                                return (day, text, $0["source"] as? String ?? "")
                            })
    }

    /// Days since 1970 in the phone's calendar, as the app counts them.
    static func dayNumber(_ date: Date) -> Int {
        let start = Calendar.current.startOfDay(for: date)
        return Int((start.timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: start))) / 86_400)
    }

    /// Today's three as of `date`: a new day starts at none, until the app writes again.
    func doneToday(at date: Date) -> [Bool] { Self.dayNumber(date) == day ? done : [false, false, false] }
    /// Nights keep counting at midnight even before the app opens.
    func nights(at date: Date) -> Int { nights + max(0, Self.dayNumber(date) - day) }

    static let names = [("Fajr", "الفجر"), ("Dhuhr", "الظهر"), ("Asr", "العصر"), ("Maghrib", "المغرب"), ("Isha", "العشاء")]
    func nextPrayer(after date: Date) -> (name: String, time: Date)? {
        guard let i = times.firstIndex(where: { $0 > date }) else { return nil }
        let n = Self.names[i % 5]
        return (arabic ? n.1 : n.0, times[i])
    }
    func t(_ en: String, _ ar: String) -> String { arabic ? ar : en }

    /// The saying for `date`'s day; the newest one written when the app has not opened for days.
    func saying(at date: Date) -> (text: String, source: String)? {
        let day = Self.dayNumber(date)
        guard let s = sayings.first(where: { $0.day == day }) ?? sayings.last else { return nil }
        return (s.text, s.source)
    }

    /// Today's five prayer times (the first five written), with which one comes next.
    func fiveToday(at date: Date) -> [(name: String, time: Date, next: Bool)] {
        guard Self.dayNumber(date) == day, times.count >= 5 else { return [] }
        let nextIndex = times.firstIndex { $0 > date }
        return (0..<5).map { (arabic ? Self.names[$0].1 : Self.names[$0].0, times[$0], $0 == nextIndex) }
    }

    static let giftNights = [1, 3, 7, 12, 14, 21, 30, 40, 90]
    /// The next gift night after `nights`, and the gift night before it (0 at the start).
    func road(at date: Date) -> (from: Int, to: Int, left: Int)? {
        let n = nights(at: date)
        guard let to = Self.giftNights.first(where: { $0 > n }) else { return nil }
        let from = Self.giftNights.last { $0 <= n } ?? 0
        return (from, to, to - n)
    }

    /// "ليلة واحدة", "ليلتان", "3 ليالٍ", "11 ليلة".
    func nightsWord(_ n: Int) -> String {
        guard arabic else { return n == 1 ? "1 night" : "\(n) nights" }
        switch n { case 1: return "ليلة واحدة"; case 2: return "ليلتان"; case 3...10: return "\(n) ليالٍ"; default: return "\(n) ليلة" }
    }
    static let taskNames = [("Adhkār", "الأذكار"), ("Reading", "الوِرد"), ("Reckoning", "المحاسبة")]
}

struct HisnEntry: TimelineEntry {
    let date: Date
    let snapshot: HisnSnapshot?
}

struct HisnProvider: TimelineProvider {
    func placeholder(in context: Context) -> HisnEntry { HisnEntry(date: Date(), snapshot: nil) }

    func getSnapshot(in context: Context, completion: @escaping (HisnEntry) -> Void) {
        completion(HisnEntry(date: Date(), snapshot: HisnSnapshot.load()))
    }

    /// A new entry at each prayer (the next one changes) and at midnight (today's three start again).
    func getTimeline(in context: Context, completion: @escaping (Timeline<HisnEntry>) -> Void) {
        let now = Date()
        let snap = HisnSnapshot.load()
        let midnight = Calendar.current.startOfDay(for: now.addingTimeInterval(86_400))
        var dates = [now] + (snap?.times.filter { $0 > now } ?? []) + [midnight]
        dates = Array(Set(dates)).sorted()
        completion(Timeline(entries: dates.map { HisnEntry(date: $0, snapshot: snap) },
                            policy: .after(midnight.addingTimeInterval(60))))
    }
}

private let gold = Color(red: 0xD9 / 255, green: 0xA4 / 255, blue: 0x41 / 255)

private let night = Color(red: 0x14 / 255, green: 0x13 / 255, blue: 0x2C / 255)
private let paper = Color(red: 0xF6 / 255, green: 0xF3 / 255, blue: 0xE8 / 255)
private let ink = Color(red: 0x14 / 255, green: 0x26 / 255, blue: 0x1E / 255)
private let helpRed = Color(red: 0xC8 / 255, green: 0x37 / 255, blue: 0x2D / 255)

enum HisnWidgetKind { case nights, day, prayers, saying, road }

struct HisnWidgetView: View {
    let entry: HisnEntry
    var kind: HisnWidgetKind = .nights
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let s = entry.snapshot
        Group {
            switch (kind, family) {
            case (_, .accessoryCircular): today(s)
            case (.day, .accessoryRectangular): threeLock(s)
            case (_, .accessoryRectangular): prayer(s)
            case (_, .accessoryInline): inline(s)
            case (.day, _): day(s)
            case (.prayers, .systemSmall): nextPrayer(s)
            case (.prayers, _): prayerRow(s)
            case (.saying, _): saying(s)
            case (.road, _): road(s)
            default: home(s)
            }
        }
        .environment(\.layoutDirection, (s?.arabic ?? false) ? .rightToLeft : .leftToRight)
    }

    /// Clock time without AM/PM, so five fit in a row; the prayer's name already says which half of the day.
    private static let short: DateFormatter = {
        let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.dateFormat = "h:mm"; return f
    }()

    private func empty(_ color: Color, dark: Bool) -> some View {
        VStack(alignment: .leading) {
            Text("حصن · Hisn").font(.system(size: 14, weight: .bold))
            Spacer()
            Text("Open Hisn once to fill this widget.").font(.system(size: 12)).opacity(0.75)
        }
        .foregroundColor(dark ? .white : ink)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .modifier(HisnBackground(color: color))
    }

    /// Medium: the nights on one side; today's three by name, the next prayer and Help on the other.
    @ViewBuilder private func day(_ s: HisnSnapshot?) -> some View {
        if let s {
            let done = s.doneToday(at: entry.date)
            HStack(alignment: .top, spacing: 14) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(s.t("nights of light", "ليالٍ من النور")).font(.system(size: 12, weight: .medium)).opacity(0.7)
                    Text("\(s.nights(at: entry.date))").font(.system(size: 50, weight: .semibold, design: .serif)).minimumScaleFactor(0.6)
                    Spacer(minLength: 0)
                    if let next = s.nextPrayer(after: entry.date) {
                        HStack(spacing: 5) {
                            Text(next.name)
                            Text(next.time, style: .time).environment(\.layoutDirection, .leftToRight)
                        }
                        .font(.system(size: 12.5, weight: .semibold)).opacity(0.85).lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                VStack(alignment: .leading, spacing: 7) {
                    ForEach(0..<3, id: \.self) { i in
                        HStack(spacing: 7) {
                            ZStack {
                                Circle().fill(done[i] ? gold : Color.clear).frame(width: 15, height: 15)
                                Circle().stroke(done[i] ? gold : Color.white.opacity(0.4), lineWidth: 1.5).frame(width: 15, height: 15)
                            }
                            Text(s.t(HisnSnapshot.taskNames[i].0, HisnSnapshot.taskNames[i].1))
                                .font(.system(size: 13, weight: done[i] ? .semibold : .regular)).opacity(done[i] ? 1 : 0.75).lineLimit(1)
                        }
                    }
                    Spacer(minLength: 0)
                    Link(destination: URL(string: "hisn://help")!) {
                        Text(s.t("Help", "ساعدني")).font(.system(size: 13, weight: .bold)).foregroundColor(.white)
                            .frame(maxWidth: .infinity, minHeight: 30).background(Capsule().fill(helpRed))
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .modifier(HisnBackground(color: night))
        } else { empty(night, dark: true) }
    }

    /// Small: the next prayer, its clock time, and how long is left.
    @ViewBuilder private func nextPrayer(_ s: HisnSnapshot?) -> some View {
        if let s, let next = s.nextPrayer(after: entry.date) {
            VStack(alignment: .leading, spacing: 3) {
                Text(s.t("Next prayer", "الصلاة القادمة")).font(.system(size: 12, weight: .medium)).opacity(0.7)
                Text(next.name).font(.system(size: 24, weight: .bold))
                Text(next.time, style: .time).font(.system(size: 30, weight: .semibold, design: .serif))
                    .environment(\.layoutDirection, .leftToRight).minimumScaleFactor(0.6)
                Spacer(minLength: 0)
                HStack(spacing: 4) {
                    Text(s.t("in", "بعد"))
                    Text(next.time, style: .relative).environment(\.layoutDirection, .leftToRight)
                }
                .font(.system(size: 12, weight: .medium)).foregroundColor(gold).lineLimit(1)
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .modifier(HisnBackground(color: night))
        } else { empty(night, dark: true) }
    }

    /// Medium: today's five prayers in a row, the next one in gold.
    @ViewBuilder private func prayerRow(_ s: HisnSnapshot?) -> some View {
        if let s, !s.fiveToday(at: entry.date).isEmpty {
            let five = s.fiveToday(at: entry.date)
            VStack(alignment: .leading, spacing: 10) {
                Text(s.t("Today's prayers", "صلوات اليوم")).font(.system(size: 12, weight: .medium)).opacity(0.7)
                HStack(spacing: 6) {
                    ForEach(0..<5, id: \.self) { i in
                        VStack(spacing: 6) {
                            Text(five[i].name).font(.system(size: 12, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.7)
                            Text(Self.short.string(from: five[i].time)).font(.system(size: 14, weight: .bold)).monospacedDigit()
                                .environment(\.layoutDirection, .leftToRight).lineLimit(1).minimumScaleFactor(0.6)
                        }
                        .foregroundColor(five[i].next ? night : .white)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(five[i].next ? gold : Color.white.opacity(0.08)))
                    }
                }
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .modifier(HisnBackground(color: night))
        } else { empty(night, dark: true) }
    }

    /// Medium and large: the library's saying for the day, with its source.
    @ViewBuilder private func saying(_ s: HisnSnapshot?) -> some View {
        if let s, let q = s.saying(at: entry.date) {
            VStack(alignment: .trailing, spacing: 6) {
                Text(q.text).font(.system(size: family == .systemLarge ? 19 : 15.5, weight: .medium, design: .serif))
                    .lineSpacing(family == .systemLarge ? 7 : 4).multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                    .minimumScaleFactor(0.75)
                Text(q.source).font(.system(size: 11, weight: .medium)).opacity(0.6).lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .foregroundColor(ink)
            .environment(\.layoutDirection, .rightToLeft)
            .widgetURL(URL(string: "hisn://library"))
            .modifier(HisnBackground(color: paper))
        } else { empty(paper, dark: false) }
    }

    /// Small: how far the next gift on the road is, as a ring that fills night by night.
    @ViewBuilder private func road(_ s: HisnSnapshot?) -> some View {
        if let s {
            VStack(spacing: 6) {
                if let r = s.road(at: entry.date) {
                    ZStack {
                        Circle().stroke(Color.white.opacity(0.15), lineWidth: 7)
                        Circle().trim(from: 0, to: CGFloat(r.to - r.from - r.left) / CGFloat(max(1, r.to - r.from)))
                            .stroke(gold, style: StrokeStyle(lineWidth: 7, lineCap: .round)).rotationEffect(.degrees(-90))
                        VStack(spacing: -2) {
                            Text("\(r.left)").font(.system(size: 30, weight: .semibold, design: .serif))
                            Text(s.t(r.left == 1 ? "night" : "nights", r.left == 1 ? "ليلة" : (r.left == 2 ? "ليلتان" : (r.left <= 10 ? "ليالٍ" : "ليلة"))))
                                .font(.system(size: 10.5, weight: .medium)).opacity(0.75)
                        }
                    }
                    .padding(4)
                    Text(s.t("to the gift of night \(r.to)", "إلى هدية الليلة \(r.to)")).font(.system(size: 11.5, weight: .semibold))
                        .lineLimit(1).minimumScaleFactor(0.7)
                } else {
                    Spacer()
                    Text("\(s.nights(at: entry.date))").font(.system(size: 44, weight: .semibold, design: .serif))
                    Text(s.t("Every gift is on your shelf", "كل الهدايا في خزانتك")).font(.system(size: 11.5, weight: .semibold)).multilineTextAlignment(.center)
                    Spacer()
                }
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .widgetURL(URL(string: "hisn://progress"))
            .modifier(HisnBackground(color: night))
        } else { empty(night, dark: true) }
    }

    /// Lock Screen rectangle: today's three by name, the done ones filled.
    @ViewBuilder private func threeLock(_ s: HisnSnapshot?) -> some View {
        let done = s?.doneToday(at: entry.date) ?? [false, false, false]
        VStack(alignment: .leading, spacing: 2) {
            ForEach(0..<3, id: \.self) { i in
                HStack(spacing: 5) {
                    Image(systemName: done[i] ? "circle.fill" : "circle").font(.system(size: 9))
                    Text(s?.t(HisnSnapshot.taskNames[i].0, HisnSnapshot.taskNames[i].1) ?? HisnSnapshot.taskNames[i].0)
                        .font(.system(size: 13, weight: done[i] ? .semibold : .regular)).lineLimit(1)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .modifier(HisnBackground(color: .clear))
    }

    /// Home Screen: nights of light and today's three as bars, on the night colour.
    @ViewBuilder private func home(_ s: HisnSnapshot?) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            if let s {
                Text(s.t("nights of light", "ليالٍ من النور")).font(.system(size: 12, weight: .medium)).opacity(0.7)
                Text("\(s.nights(at: entry.date))").font(.system(size: 44, weight: .semibold, design: .serif)).minimumScaleFactor(0.6)
                if let next = s.nextPrayer(after: entry.date) {
                    // The next prayer and its clock time, as on the Android widget.
                    HStack(spacing: 5) {
                        Text(next.name)
                        Text(next.time, style: .time).environment(\.layoutDirection, .leftToRight)
                    }
                    .font(.system(size: 12, weight: .medium)).opacity(0.8).lineLimit(1)
                }
                Spacer(minLength: 0)
                bars(s.doneToday(at: entry.date))
                let left = 3 - s.doneToday(at: entry.date).filter { $0 }.count
                Text(left == 0 ? s.t("Day sealed", "خُتم يومك") : s.t("Today \(3 - left) of 3", "اليوم \(3 - left) من 3"))
                    .font(.system(size: 11.5, weight: .semibold)).opacity(0.85)
            } else {
                Text("حصن · Hisn").font(.system(size: 14, weight: .bold))
                Spacer()
                Text("Open Hisn once to show your nights here.").font(.system(size: 12)).opacity(0.75)
            }
        }
        .foregroundColor(.white)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .modifier(HisnBackground(color: night))
    }

    private func bars(_ done: [Bool]) -> some View {
        HStack(spacing: 4) {
            ForEach(0..<3, id: \.self) { i in
                Capsule().fill(done[i] ? gold : Color.white.opacity(0.25)).frame(width: 22, height: 5)
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    /// Lock Screen rectangle: the next prayer and its time.
    @ViewBuilder private func prayer(_ s: HisnSnapshot?) -> some View {
        VStack(alignment: .leading, spacing: 1) {
            if let s, let next = s.nextPrayer(after: entry.date) {
                Text(next.name).font(.system(size: 13, weight: .semibold)).widgetAccentable()
                Text(next.time, style: .time).font(.system(size: 22, weight: .semibold))
                    .environment(\.layoutDirection, .leftToRight)
            } else {
                Text("Hisn").font(.system(size: 13, weight: .semibold))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .modifier(HisnBackground(color: .clear))
    }

    /// Lock Screen circle: today N of 3.
    @ViewBuilder private func today(_ s: HisnSnapshot?) -> some View {
        let n = s?.doneToday(at: entry.date).filter { $0 }.count ?? 0
        Gauge(value: Double(n), in: 0...3) {
            Text(s?.t("Today", "اليوم") ?? "")
        } currentValueLabel: {
            Text("\(n)/3").environment(\.layoutDirection, .leftToRight)
        }
        .gaugeStyle(.accessoryCircular)
        .modifier(HisnBackground(color: .clear))
    }

    @ViewBuilder private func inline(_ s: HisnSnapshot?) -> some View {
        let n = s?.doneToday(at: entry.date).filter { $0 }.count ?? 0
        if let s {
            Text(s.t("Today \(n) of 3", "اليوم \(n) من 3")).modifier(HisnBackground(color: .clear))
        } else {
            Text("Hisn").modifier(HisnBackground(color: .clear))
        }
    }
}

private struct HisnBackground: ViewModifier {
    let color: Color
    func body(content: Content) -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            content.containerBackground(for: .widget) { color }
        } else {
            content.padding().background(color)
        }
    }
}

struct HisnNightsWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnNights", provider: HisnProvider()) { HisnWidgetView(entry: $0) }
            .configurationDisplayName("Hisn")
            .description("Nights of light, the next prayer and today's three · ليالٍ من النور والصلاة القادمة ومهام اليوم")
            .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryInline])
    }
}

struct HisnPrayerWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnPrayer", provider: HisnProvider()) { HisnWidgetView(entry: $0) }
            .configurationDisplayName("Hisn · Next prayer")
            .description("The next prayer and its time · الصلاة القادمة ووقتها")
            .supportedFamilies([.accessoryRectangular])
    }
}

struct HisnDayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnDay", provider: HisnProvider()) { HisnWidgetView(entry: $0, kind: .day) }
            .configurationDisplayName("Hisn · My day")
            .description("Nights, today's three by name, the next prayer and Help · ليالي النور ومهام اليوم والصلاة القادمة وساعدني")
            .supportedFamilies([.systemMedium, .accessoryRectangular])
    }
}

struct HisnPrayerTimesWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnPrayerTimes", provider: HisnProvider()) { HisnWidgetView(entry: $0, kind: .prayers) }
            .configurationDisplayName("Hisn · Prayers")
            .description("The next prayer, or today's five · الصلاة القادمة أو صلوات اليوم الخمس")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct HisnSayingWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnSaying", provider: HisnProvider()) { HisnWidgetView(entry: $0, kind: .saying) }
            .configurationDisplayName("Hisn · Saying of the day")
            .description("One saying from the library each day · قول من المكتبة كل يوم")
            .supportedFamilies([.systemMedium, .systemLarge])
    }
}

struct HisnRoadWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "HisnRoad", provider: HisnProvider()) { HisnWidgetView(entry: $0, kind: .road) }
            .configurationDisplayName("Hisn · The road")
            .description("Nights left to your next gift · الليالي الباقية إلى هديتك القادمة")
            .supportedFamilies([.systemSmall])
    }
}

@main
struct HisnWidgets: WidgetBundle {
    var body: some Widget {
        HisnNightsWidget()
        HisnDayWidget()
        HisnPrayerTimesWidget()
        HisnSayingWidget()
        HisnRoadWidget()
        HisnPrayerWidget()
    }
}
