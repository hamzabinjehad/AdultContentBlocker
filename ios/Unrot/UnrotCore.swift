import Foundation

// Unrot's pure rules, ported from Android (app.hisn.core.GlassState and the
// nativeshell Unrot files) so both phones behave the same. Nothing here touches
// storage, the clock or Screen Time; UnrotCoreTests pins every rule.

/// What the glass dome looks like right now (design/glasshouse-2026-11-23).
///
/// - Adult content tried and stopped cracks the glass for `sealWindow`.
/// - A finished Breathe inside that window seals the crack with gold, like
///   kintsugi. The gold shows for the rest of that day; the seams are kept.
/// - The glass only breaks when the person says adult content got through:
///   Unrot cannot see what it did not block. It shows for `brokenShows`.
struct GlassState: Equatable {
    static let sealWindow: TimeInterval = 10 * 60
    static let brokenShows: TimeInterval = 60 * 60

    enum Look: String, Equatable { case clear, cracked, gold, broken }

    let look: Look
    /// While cracked: how long is left to seal it. Zero otherwise.
    let sealLeft: TimeInterval

    /// Times are seconds since 1970, 0 for never. `sealedDay` and `today` are
    /// local day keys ("2026-11-23").
    static func at(now: TimeInterval, crackedAt: TimeInterval, sealedAt: TimeInterval,
                   brokenAt: TimeInterval, sealedDay: String?, today: String) -> GlassState {
        // A clock moved backwards never leaves the glass stuck in a state.
        if brokenAt > 0, brokenAt <= now, now - brokenAt < brokenShows, brokenAt >= crackedAt {
            return GlassState(look: .broken, sealLeft: 0)
        }
        let sealedThisCrack = crackedAt > 0 && sealedAt >= crackedAt
        if crackedAt > 0, crackedAt <= now, !sealedThisCrack, now - crackedAt < sealWindow {
            return GlassState(look: .cracked, sealLeft: sealWindow - (now - crackedAt))
        }
        if sealedAt > 0, sealedAt <= now, sealedDay == today { return GlassState(look: .gold, sealLeft: 0) }
        return GlassState(look: .clear, sealLeft: 0)
    }

    /// A breath at `now` seals the crack only inside the window and only once.
    static func breathSeals(now: TimeInterval, crackedAt: TimeInterval, sealedAt: TimeInterval) -> Bool {
        crackedAt > 0 && sealedAt < crackedAt && now >= crackedAt && now - crackedAt < sealWindow
    }
}

/// What makes the plant under the glass grow: "water", in minutes, a faithful port of
/// Android's app.hisn.core.GlassGrowth (which counts in milliseconds). Three sources the
/// phone really records: time given back from feeds weighed against the person's own
/// usual day, each finished day the glass did not break, and each act (walking away from
/// a feed at the pause, or a breath), a few a day. Water is never taken away. When the
/// tree has stood a quarter longer than it took to grow, it is planted in the wood and a
/// new seed goes under the glass.
enum GlassGrowth {
    /// The usual day the stage amounts were drawn for. Lighter days are weighed up to it.
    static let referenceDay = 3 * 60
    /// A very light day is not weighed up without limit: at most this many times.
    static let maxWeight = 6
    /// Water for one finished day on which the glass did not break.
    static let cleanDay = 15
    /// Water for one act: walking away from a feed, or a breathing pause.
    static let act = 5
    /// Acts that give water in one day. More are welcome; they just do not add water.
    static let actsADay = 3
    /// How long the tree stands under the glass before it is planted out: 30 h.
    static let jar = GlassStage.thresholds[GlassStage.thresholds.count - 1]
        + GlassStage.thresholds[GlassStage.thresholds.count - 1] / 4

    static func stageAt(_ stage: Int) -> Int {
        GlassStage.thresholds[max(0, min(GlassStage.last, stage))]
    }

    /// Time given back, weighed against the person's own usual day: halving one hour counts
    /// as much as halving three. A heavier day is never weighed down; an unknown before counts
    /// minute for minute.
    static func timeWater(givenBack: Int, before: Int) -> Int {
        guard givenBack > 0 else { return 0 }
        guard before > 0, before < referenceDay else { return givenBack }
        let weight = min(Double(maxWeight), Double(referenceDay) / Double(before))
        return Int((Double(givenBack) * weight).rounded())
    }

    /// Water from one day's acts.
    static func actsWater(_ actsThatDay: Int) -> Int {
        max(0, min(actsADay, actsThatDay)) * act
    }

    /// All water so far. It never goes below what was already reached.
    static func total(time: Int, clean: Int, acts: Int, reachedBefore: Int) -> Int {
        max(max(0, time) + max(0, clean) + max(0, acts), max(0, reachedBefore))
    }

    /// Trees that grew under the glass and were planted in the wood.
    static func jarTrees(_ water: Int) -> Int { water <= 0 ? 0 : water / jar }

    /// The water of the plant that is under the glass now.
    static func inJar(_ water: Int) -> Int { water <= 0 ? 0 : water % jar }

    /// The stage, 0 to 6, of the plant under the glass now.
    static func stage(_ water: Int) -> Int {
        let inside = inJar(water)
        return GlassStage.thresholds.lastIndex { inside >= $0 } ?? 0
    }

    /// How far the plant is from its stage to the next, 0 to 1. A tree is on its way to being planted out.
    static func part(_ water: Int) -> Double {
        let inside = inJar(water), current = stage(water)
        let from = GlassStage.thresholds[current]
        let to = current < GlassStage.last ? GlassStage.thresholds[current + 1] : jar
        return max(0, min(1, Double(inside - from) / Double(to - from)))
    }

    /// Water still needed for the next stage, or for planting out when the plant is a tree.
    static func toNext(_ water: Int) -> Int {
        let inside = inJar(water), current = stage(water)
        let to = current < GlassStage.last ? GlassStage.thresholds[current + 1] : jar
        return max(0, to - inside)
    }

    /// The finished days not yet banked, settled into the ledger: 15 m for each one the glass
    /// did not break, and that day's acts. `startDay` and `today` are day keys; today is never
    /// settled (it is not over), and a clock moved backwards settles nothing.
    static func settle(_ ledger: WaterLedger, startDay: String, today: String, brokenDays: Set<String>,
                       acts: (String) -> Int, calendar: Calendar = .current) -> WaterLedger {
        var next = ledger
        let first: Date?
        if let done = ledger.settledThrough, done >= startDay {
            first = UnrotFormat.date(fromKey: done, calendar: calendar).flatMap { calendar.date(byAdding: .day, value: 1, to: $0) }
        } else {
            first = UnrotFormat.date(fromKey: startDay, calendar: calendar)
        }
        guard var day = first else { return ledger }
        var guardDays = 0
        while guardDays < 20_000 {
            let key = UnrotFormat.dayKey(day, calendar: calendar)
            guard key < today else { break }
            if !brokenDays.contains(key) { next.clean += cleanDay; next.cleanDays += 1 }
            let counted = max(0, min(actsADay, acts(key)))
            next.acts += counted * act
            next.actCount += counted
            next.settledThrough = key
            guard let following = calendar.date(byAdding: .day, value: 1, to: day) else { break }
            day = following
            guardDays += 1
        }
        return next
    }
}

/// Unrot's tree rule (design/unrot-concept-2026-11-28), a faithful port of Android's
/// app.hisn.core.TreeRuns, a tree a day (design/unrot-daily-tree-2026-11-28).
///
/// - Every day a new seed goes under the glass. It grows with the clock: seed, sprout at 9,
///   sapling at 11, young tree at 13, full tree at 18. When the person's day ends (midnight, or
///   up to 4 in the morning if they choose) a clean day's tree is planted in the forest for good.
/// - A day on which adult content got through (the person's own answer) dries only that day's
///   tree. The next day's seed is a willow, the tree of coming back. Every planted tree stays.
/// - A crack sealed with a breath gives that day's tree a gold band. Every 30th clean day in a
///   row grows a great tree.
///
/// Everything follows from the first day, today, the days the glass broke, the days a crack was
/// sealed and the kinds the person chose. Days are whole-day numbers of the person's own day.
enum TreeRuns {
    static let greatRun = 30
    private static let stageHour = [0, 9, 11, 13, 18]
    static var lastStage: Int { stageHour.count - 1 }
    static let maxDayEndHour = 4
    static let stageKeys = ["u.tree.seed", "u.tree.sprout", "u.tree.sapling", "u.tree.young", "u.tree.full"]
    private static let kinds = ["oak", "pine", "olive"]
    /// Every seed kind in seed-box order, and the time given back that opens each (minutes).
    static let seedKinds = ["oak", "pine", "olive", "cherry", "maple", "lemon"]
    private static let seedNeeds = [0, 0, 0, 180, 360, 720]
    /// Trees planted for each forest level: a grove, a wood, a forest, an old forest.
    private static let levelAt = [10, 30, 100, 365]

    /// Minutes of time given back that open this seed; 0 for a free one, nil for an unknown kind.
    static func seedMinutes(_ kind: String) -> Int? { seedKinds.firstIndex(of: kind).map { seedNeeds[$0] } }

    /// Whether the person may plant this kind: time opens seeds, and they stay open.
    static func seedOpen(_ kind: String, givenBack: Int) -> Bool {
        seedMinutes(kind).map { max(0, givenBack) >= $0 } ?? false
    }

    /// The next seed still closed; nil when every seed is open.
    static func nextSeed(givenBack: Int) -> String? {
        zip(seedKinds, seedNeeds).first { max(0, givenBack) < $0.1 }?.0
    }
    static let willow = "willow"
    static let actsADay = 3

    /// One finished day's tree.
    struct Tree: Equatable, Identifiable {
        let day: Int
        /// Adult content got through that day.
        let dry: Bool
        let kind: String
        /// A crack was sealed with gold that day.
        var sealed = false
        /// The 30th (60th, ...) clean day in a row.
        var great = false
        var id: Int { day }
    }

    /// The forest and today's tree under the glass.
    struct Forest: Equatable {
        /// Every finished day's tree, oldest first (the first day up to yesterday).
        var trees: [Tree] = []
        var today = 0
        var todayKind = "oak"
        var todayDry = false
        var todaySealed = false
        /// Clean days in a row, ending yesterday.
        var inARow = 0

        /// Clean trees planted. Never goes down.
        var planted: Int { trees.filter { !$0.dry }.count }
        var dryTrees: Int { trees.filter(\.dry).count }
        var sealedTrees: Int { trees.filter { $0.sealed && !$0.dry }.count }
        var greatTrees: Int { trees.filter(\.great).count }
        /// Yesterday's tree, planted (or dried) last night; nil on the first day.
        var yesterday: Tree? { trees.last.flatMap { $0.day == today - 1 ? $0 : nil } }
        /// Today's tree is the 30th clean day in a row, if it stays clean.
        var todayGreat: Bool { !todayDry && (inARow + 1) % TreeRuns.greatRun == 0 }
        /// Clean days still needed for the next great tree, today included.
        var daysToGreat: Int { TreeRuns.greatRun - inARow % TreeRuns.greatRun }
    }

    /// Reads the forest. `chosen` holds the kind chosen for a day; a day without one takes
    /// `todayChoice` if it is today, else the rule's kind in turn. A willow follows a dry day.
    static func read(startDay: Int, today: Int, brokenDays: Set<Int>, sealedDays: Set<Int> = [],
                     chosen: [Int: String] = [:], todayChoice: String? = nil) -> Forest {
        var start = min(startDay, today)
        if today - start > 20_000 { start = today - 20_000 }
        var forest = Forest(today: today)
        var run = 0, plantedBefore = 0, prevDry = false
        for day in start...today {
            let dry = brokenDays.contains(day)
            var pick = chosen[day]
            if pick == nil && day == today { pick = todayChoice }
            let kind = prevDry ? willow : (pick.flatMap { seedMinutes($0) != nil ? $0 : nil } ?? kind(plantedBefore))
            if day == today {
                forest.todayKind = kind
                forest.todayDry = dry
                break
            }
            run = dry ? 0 : run + 1
            forest.trees.append(Tree(day: day, dry: dry, kind: kind, sealed: sealedDays.contains(day), great: !dry && run % greatRun == 0))
            if !dry { plantedBefore += 1 }
            prevDry = dry
        }
        forest.inARow = run
        forest.todaySealed = sealedDays.contains(today)
        return forest
    }

    /// The kind the rule gives by itself: the free kinds, in turn.
    static func kind(_ plantedBefore: Int) -> String {
        kinds[((plantedBefore % kinds.count) + kinds.count) % kinds.count]
    }

    private static func clampEnd(_ hour: Int) -> Int { max(0, min(maxDayEndHour, hour)) }

    /// The person's day for a calendar day and the minute of that day: before their day ends, it is still yesterday.
    static func dayOf(calendarDay: Int, minute: Int, dayEndHour: Int) -> Int {
        minute < clampEnd(dayEndHour) * 60 ? calendarDay - 1 : calendarDay
    }

    /// Today's stage by the clock: 0 seed ... 4 full tree. After midnight, before the day ends, it is full.
    static func stageAt(minute: Int, dayEndHour: Int) -> Int {
        if minute < clampEnd(dayEndHour) * 60 { return lastStage }
        return stageHour.lastIndex { minute >= $0 * 60 } ?? 0
    }

    /// The hour a stage starts.
    static func stageHour(_ stage: Int) -> Int { stageHour[max(0, min(lastStage, stage))] }

    /// How far today is from seed (0) to full tree (1), for the day line.
    static func dayPart(minute: Int, dayEndHour: Int) -> Double {
        if minute < clampEnd(dayEndHour) * 60 { return 1 }
        return max(0, min(1, Double(minute) / Double(stageHour[lastStage] * 60)))
    }

    /// The forest level for this many planted trees: 0 none yet, 1 grove, 2 wood, 3 forest, 4 old forest.
    static func level(_ planted: Int) -> Int { levelAt.filter { planted >= $0 }.count }

    /// Trees needed for the next level; nil at the last one.
    static func nextLevelAt(_ planted: Int) -> Int? { levelAt.first { planted < $0 } }
    /// Where the current level began (0 for the first trees), for the bar towards the next one.
    static func levelFloor(_ planted: Int) -> Int { levelAt.last { planted >= $0 } ?? 0 }

    /// Minutes to take back for a full day: a quarter of the person's own usual feed time.
    static func fullDayMinutes(before: Int) -> Int { before > 0 ? max(10, before / 4) : 30 }

    /// How full today is, 0 to 1: time taken back against the person's own usual day, plus a
    /// tenth for each act (walking away, a breath), three a day.
    static func fullness(givenBack: Int, before: Int, acts: Int) -> Double {
        let time = Double(max(0, givenBack)) / Double(fullDayMinutes(before: before))
        return max(0, min(1, time + 0.1 * Double(max(0, min(actsADay, acts)))))
    }

    /// The painted jar when the glass itself has something to say (a crack, gold, a break, night);
    /// nil when it is clear and today's own tree is drawn in the empty jar.
    static func glassArt(look: GlassState.Look, night: Bool) -> String? {
        switch look {
        case .broken: return "glass_broken"
        case .cracked: return "glass_cracked"
        case .gold: return "glass_gold"
        case .clear: return night ? "glass_night" : nil
        }
    }

    /// The crack drawn over today's tree on the dome's right side, as strokes of points in the
    /// square jar painting (0 to 1): a main line down the glass and two short branches. White
    /// while cracked, gold once sealed; the tree under it never changes.
    static let crackLines: [[(Double, Double)]] = [
        [(0.648, 0.265), (0.626, 0.338), (0.657, 0.398), (0.621, 0.468), (0.646, 0.536), (0.627, 0.606)],
        [(0.626, 0.338), (0.592, 0.318)],
        [(0.621, 0.468), (0.588, 0.488)],
    ]

    /// The painting for a tree at a stage: soil for a seed, the sapling until it is full, then its kind.
    static func treeArt(kind: String, stage: Int, dry: Bool = false) -> String {
        if dry { return "tree_dry" }
        if stage <= 0 { return "tree_soil" }
        if stage < lastStage { return "tree_sapling" }
        return "tree_\(kind)"
    }

    /// A whole-day number for a date, for `read`.
    static func dayNumber(_ date: Date, calendar: Calendar = .current) -> Int {
        let origin = calendar.date(from: DateComponents(year: 2020, month: 1, day: 1)) ?? Date(timeIntervalSince1970: 0)
        return calendar.dateComponents([.day], from: calendar.startOfDay(for: origin), to: calendar.startOfDay(for: date)).day ?? 0
    }
}

/// The banked part of the water, kept in UserDefaults so days older than the store's
/// records are never lost: clean days and acts up to the last settled day, and the
/// highest total ever reached.
struct WaterLedger: Codable, Equatable {
    /// The last finished day already banked (a day key); nil before the first.
    var settledThrough: String?
    var clean = 0
    var cleanDays = 0
    var acts = 0
    var actCount = 0
    var highest = 0
}

/// The plant's water right now, with its three parts (minutes).
struct GlassWater: Equatable {
    /// From time given back, weighed against the person's usual day.
    var time = 0
    /// From finished days on which the glass did not break, and how many.
    var clean = 0
    var cleanDays = 0
    /// From acts, banked and today's, and how many gave water.
    var acts = 0
    var actCount = 0
    /// Today's acts that gave water (0 to 3).
    var actsToday = 0
    /// Never below the highest reached.
    var total = 0

    var jarTrees: Int { GlassGrowth.jarTrees(total) }
    /// 1 for the first jar, 2 after the first tree is planted.
    var jarNumber: Int { jarTrees + 1 }
    var inJar: Int { GlassGrowth.inJar(total) }
    var stage: Int { GlassGrowth.stage(total) }
    var part: Double { GlassGrowth.part(total) }
    /// Water to the next stage; nil when the plant is a tree.
    var toNextStage: Int? { stage < GlassStage.last ? GlassGrowth.toNext(total) : nil }
    /// Water until the tree is planted out (only while it is a tree).
    var toPlanting: Int? { stage == GlassStage.last ? GlassGrowth.toNext(total) : nil }
    /// One step for every stage ever reached, across jars, for celebrations.
    var step: Int { jarTrees * (GlassStage.last + 1) + stage }
}

/// The sprout's seven stages, now counted on water (GlassGrowth), so it never shrinks.
enum GlassStage {
    /// Seed, Sprout, Two leaves, Young plant, Bud, Flower, Tree (minutes).
    static let thresholds = [0, 5, 15, 60, 3 * 60, 8 * 60, 24 * 60]
    static let nameKeys = ["u.stage.seed", "u.stage.sprout", "u.stage.twoLeaves", "u.stage.young",
                           "u.stage.bud", "u.stage.flower", "u.stage.tree"]
    static var last: Int { thresholds.count - 1 }

    static func stage(givenBackMinutes: Int) -> Int {
        thresholds.lastIndex { givenBackMinutes >= $0 } ?? 0
    }

    /// Minutes left to the next stage; nil at the last one.
    static func minutesToNext(givenBackMinutes: Int) -> Int? {
        let current = stage(givenBackMinutes: givenBackMinutes)
        guard current < last else { return nil }
        return thresholds[current + 1] - max(0, givenBackMinutes)
    }

    /// How far into the current step, 0...1 (1 at the last stage).
    static func part(givenBackMinutes: Int) -> Double {
        let current = stage(givenBackMinutes: givenBackMinutes)
        guard current < last else { return 1 }
        let span = Double(thresholds[current + 1] - thresholds[current])
        return min(1, max(0, Double(givenBackMinutes - thresholds[current]) / span))
    }

    /// The painted picture: one seed, one sprout for the growing stages, one tree.
    static func art(stage: Int, look: GlassState.Look, night: Bool) -> String {
        switch look {
        case .broken: return "glass_broken"
        case .cracked: return "glass_cracked"
        case .gold: return "glass_gold"
        case .clear: break
        }
        if night { return "glass_night" }
        if stage <= 0 { return "glass_seed" }
        if stage >= last { return "glass_tree" }
        return "glass_sprout"
    }
}

/// Feed time on iPhone. iOS never hands an app its usage numbers, but the
/// DeviceActivity monitor is told when the chosen apps pass a threshold. Unrot
/// registers one event per step and keeps the highest step reached each day:
/// a lower bound of feed time, to the step, that iOS itself reports.
enum FeedWatch {
    static let activity = "unrot.feed.watch"
    static let eventPrefix = "unrot.feed."
    /// Ten-minute steps to six hours, then wider ones: 40 events in all.
    static let steps: [Int] = Array(stride(from: 10, through: 360, by: 10)) + [420, 480, 600, 720]

    static func eventName(_ minutes: Int) -> String { eventPrefix + String(minutes) }

    static func minutes(event: String) -> Int? {
        guard event.hasPrefix(eventPrefix), let value = Int(event.dropFirst(eventPrefix.count)),
              steps.contains(value) else { return nil }
        return value
    }

    /// The day's record only ever rises; a callback for a lower step changes nothing.
    static func recording(_ minutes: Int, day: String, into record: [String: Int]) -> [String: Int] {
        var next = record
        next[day] = max(record[day] ?? 0, minutes)
        // Keep about two months, enough for the progress views.
        if next.count > 70 { for key in next.keys.sorted().prefix(next.count - 70) { next[key] = nil } }
        return next
    }
}

/// Time given back, the way Android counts it: for each whole day since the
/// start that has a measurement, the person's "before" minus that day's feed
/// time, never below zero. Kept days are never taken away.
enum GivenBack {
    static func gains(beforeMinutes: Int, measured: [String: Int], startDay: String, today: String) -> [String: Int] {
        guard beforeMinutes > 0 else { return [:] }
        var out: [String: Int] = [:]
        for (day, used) in measured where day >= startDay && day < today {
            out[day] = max(0, beforeMinutes - used)
        }
        return out
    }

    static func total(_ gains: [String: Int]) -> Int { gains.values.reduce(0, +) }

    /// Change against before as a whole percent (negative is less feed time).
    static func percent(before: Int, now: Int) -> Int {
        guard before > 0 else { return 0 }
        return Int((Double(now - before) * 100 / Double(before)).rounded())
    }
}

/// Days and durations as Unrot shows them.
enum UnrotFormat {
    /// "0d 0h 59m" parts for the big number.
    static func parts(minutes: Int) -> (d: Int, h: Int, m: Int) {
        let m = max(0, minutes)
        return (m / 1440, (m % 1440) / 60, m % 60)
    }

    /// "1 h 06", "45 m".
    static func short(minutes: Int) -> String {
        let m = max(0, minutes)
        return m >= 60 ? String(format: "%d h %02d", m / 60, m % 60) : "\(m) m"
    }

    /// "6:49" for a countdown.
    static func clock(seconds: TimeInterval) -> String {
        let s = max(0, Int(seconds.rounded(.up)))
        return String(format: "%d:%02d", s / 60, s % 60)
    }

    /// The local day a key names ("2026-11-23" → that midnight).
    static func date(fromKey key: String, calendar: Calendar = .current) -> Date? {
        let parts = key.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return nil }
        return calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
    }

    static func dayKey(_ date: Date, calendar: Calendar = .current) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    /// Feed readings from the start day on. Days before Unrot began (left by an
    /// earlier setup, or a reset start) must not show as progress.
    static func since(_ start: Date?, _ days: [String: Int], calendar: Calendar = .current) -> [String: Int] {
        guard let start else { return days }
        let first = dayKey(start, calendar: calendar)
        return days.filter { $0.key >= first }
    }

    /// Day 1 is the start day.
    static func dayNumber(start: Date, now: Date, calendar: Calendar = .current) -> Int {
        let a = calendar.startOfDay(for: start), b = calendar.startOfDay(for: now)
        return max(1, (calendar.dateComponents([.day], from: a, to: b).day ?? 0) + 1)
    }

    /// The last `count` day keys ending today, oldest first.
    static func lastDays(_ count: Int, now: Date, calendar: Calendar = .current) -> [Date] {
        (0..<count).reversed().compactMap { calendar.date(byAdding: .day, value: -$0, to: calendar.startOfDay(for: now)) }
    }
}

/// Today's three, CleanPath's "Today's mission" with Unrot's own goals.
enum TodaysThree {
    struct Item: Equatable { let key: String; let done: Bool }

    static func items(checkedIn: Bool, pauses: Int, usedToday: Int?, beforeMinutes: Int) -> [Item] {
        [Item(key: "u.three.checkin", done: checkedIn),
         Item(key: "u.three.pause", done: pauses > 0),
         Item(key: "u.three.under", done: usedToday.map { beforeMinutes > 0 && $0 < beforeMinutes } ?? false)]
    }
}

/// The shield's state as one word on the header chip, and the dome's panes.
enum ShieldSummary {
    enum Chip: Equatable { case on, open(Int), steps(Int), night }

    static func chip(openPanes: Int, setupLeft: Int, quietNow: Bool) -> Chip {
        if setupLeft > 0 { return .steps(setupLeft) }
        if openPanes > 0 { return .open(openPanes) }
        return quietNow ? .night : .on
    }
}

/// The notes calendar: a month as weeks of days, and the journal kept newest first.
enum NotesCalendar {
    /// The month's days with leading blanks so the first lands under its weekday,
    /// starting on the calendar's first weekday. Always whole weeks.
    static func monthGrid(for date: Date, calendar: Calendar = .current) -> [Date?] {
        guard let interval = calendar.dateInterval(of: .month, for: date),
              let count = calendar.range(of: .day, in: .month, for: date)?.count else { return [] }
        let weekday = calendar.component(.weekday, from: interval.start)
        let lead = (weekday - calendar.firstWeekday + 7) % 7
        var cells: [Date?] = Array(repeating: nil, count: lead)
        for offset in 0..<count {
            cells.append(calendar.date(byAdding: .day, value: offset, to: interval.start))
        }
        while cells.count % 7 != 0 { cells.append(nil) }
        return cells
    }

    /// Weekday initials in the calendar's order.
    static func weekdaySymbols(calendar: Calendar = .current) -> [String] {
        let symbols = calendar.veryShortStandaloneWeekdaySymbols
        let first = calendar.firstWeekday - 1
        return Array(symbols[first...] + symbols[..<first])
    }

    /// Newest day first, then newest written first within a day.
    static func newestFirst(_ a: (day: String, at: Date), _ b: (day: String, at: Date)) -> Bool {
        a.day != b.day ? a.day > b.day : a.at > b.at
    }
}

/// The week's check-ins in one line: the most common pull, if any day named one.
enum MoodWeek {
    static func topPull(_ pulls: [String]) -> String? {
        let named = pulls.filter { $0 != "none" }
        let counts = Dictionary(named.map { ($0, 1) }, uniquingKeysWith: +)
        return counts.max { a, b in a.value == b.value ? a.key > b.key : a.value < b.value }?.key
    }
}

/// Unrot's own links (widgets, Shortcuts): unrot://breathe, unrot://notes, unrot://home.
enum UnrotLink: String, CaseIterable {
    case home, breathe, notes, checkin, focus, help, closed
    static let scheme = "unrot"
    var url: URL { URL(string: "\(Self.scheme)://\(rawValue)")! }
    init?(url: URL) {
        guard url.scheme == Self.scheme, let host = url.host, let link = UnrotLink(rawValue: host) else { return nil }
        self = link
    }
}

/// What the Home Screen widget may show, written by the app to the App Group.
/// Growth and the glass only: no adult counts, notes or check-ins.
struct WidgetSnapshot: Codable, Equatable {
    static let key = "unrot.widget"
    var givenBack: Int
    /// The plant's water (GlassGrowth); nil from an app that wrote no water yet.
    var water: Int? = nil
    var day: Int
    var crackedAt: TimeInterval
    var sealedAt: TimeInterval
    var brokenAt: TimeInterval
    var sealedDay: String?
    var night: Bool
    var updated: Date
    /// Today's tree (a tree a day): its kind, trees already planted, and the hour the person's day
    /// ends. Nil from an older app; the widget then draws an oak and no count.
    var kind: String? = nil
    var planted: Int? = nil
    var dayEnd: Int? = nil

    /// Today's stage by the clock at `date`, as Today draws it.
    func treeStage(at date: Date, calendar: Calendar = .current) -> Int {
        let parts = calendar.dateComponents([.hour, .minute], from: date)
        return TreeRuns.stageAt(minute: (parts.hour ?? 0) * 60 + (parts.minute ?? 0), dayEndHour: dayEnd ?? 0)
    }

    /// The next moments today's tree changes on its own: each stage hour and the day's end.
    func treeChanges(after date: Date, calendar: Calendar = .current) -> [Date] {
        let start = calendar.startOfDay(for: date)
        let hours = (1...TreeRuns.lastStage).map { TreeRuns.stageHour($0) } + [24 + (dayEnd ?? 0)]
        return hours.compactMap { calendar.date(byAdding: .hour, value: $0, to: start) }.filter { $0 > date }
    }

    func glass(at date: Date) -> GlassState {
        GlassState.at(now: date.timeIntervalSince1970, crackedAt: crackedAt, sealedAt: sealedAt,
                      brokenAt: brokenAt, sealedDay: sealedDay, today: UnrotFormat.dayKey(date))
    }

    /// When the picture next changes on its own: a crack's window closing or a break's hour ending.
    func nextChange(after date: Date) -> Date? {
        let t = date.timeIntervalSince1970
        return [crackedAt + GlassState.sealWindow, brokenAt + GlassState.brokenShows]
            .filter { $0 > t }.min().map { Date(timeIntervalSince1970: $0 + 1) }
    }
}

/// Everything Unrot knows about one day, for the day page. Built from the
/// store's records; nothing is stored twice.
struct DaySummary: Equatable {
    let key: String
    /// Feed time Screen Time reported (lower bound, ten-minute steps); nil when not measured.
    let feed: Int?
    let before: Int
    /// Time given back that day; nil for today (counted tomorrow) or unmeasured days.
    let gain: Int?
    let mood: Int?
    let pull: String?
    let pauses: Int
    let triesStopped: Int
    let notes: [String]
    let isToday: Bool
    let isFuture: Bool
    let beforeStart: Bool

    /// Feed time against before, in minutes (negative is less); nil when unmeasured.
    var difference: Int? { feed.map { $0 - before } }

    static func make(key: String, today: String, startDay: String?, before: Int, feed: [String: Int],
                     gains: [String: Int], mood: (Int, String)?, pauses: Int, tries: Int, notes: [String]) -> DaySummary {
        DaySummary(key: key, feed: feed[key], before: before, gain: gains[key], mood: mood?.0,
                   pull: mood.map { $0.1 }.flatMap { $0 == "none" ? nil : $0 },
                   pauses: pauses, triesStopped: tries, notes: notes,
                   isToday: key == today, isFuture: key > today,
                   beforeStart: startDay.map { key < $0 } ?? false)
    }
}

/// Days for the progress chart: the last week or the last four.
enum ChartRange: Int, CaseIterable {
    case week = 7, month = 28
    var titleKey: String { self == .week ? "u.range.week" : "u.range.month" }
}

/// The four numbers under the progress chart, for a range of days.
struct RangeStats: Equatable {
    /// Average measured feed time a day; nil with no measured day.
    let average: Int?
    let underBefore: Int
    let measuredDays: Int
    /// The day key and minutes of the lightest measured day.
    let lightest: (key: String, minutes: Int)?
    let givenBack: Int

    static func == (a: RangeStats, b: RangeStats) -> Bool {
        a.average == b.average && a.underBefore == b.underBefore && a.measuredDays == b.measuredDays
            && a.lightest?.key == b.lightest?.key && a.lightest?.minutes == b.lightest?.minutes && a.givenBack == b.givenBack
    }

    /// `days` are day keys; today is left out of averages because it is not over.
    static func make(days: [String], today: String, feed: [String: Int], gains: [String: Int], before: Int) -> RangeStats {
        let whole = days.filter { $0 < today }
        let measured = whole.compactMap { key in feed[key].map { (key: key, minutes: $0) } }
        let total = measured.reduce(0) { $0 + $1.minutes }
        return RangeStats(average: measured.isEmpty ? nil : total / measured.count,
                          underBefore: before > 0 ? measured.filter { $0.minutes < before }.count : 0,
                          measuredDays: measured.count,
                          lightest: measured.min { $0.minutes == $1.minutes ? $0.key > $1.key : $0.minutes < $1.minutes },
                          givenBack: whole.reduce(0) { $0 + (gains[$1] ?? 0) })
    }
}

/// The seven stages as a path: the day each was reached, from the days' gains.
enum StagePath {
    struct Step: Equatable {
        let stage: Int
        /// Day key the running total first reached this stage; nil while ahead.
        let reached: String?
    }

    /// Stage 0 (the seed) is reached on the start day.
    static func steps(gains: [String: Int], startDay: String?) -> [Step] {
        var total = 0
        var reached: [Int: String] = [:]
        if let startDay { reached[0] = startDay }
        for day in gains.keys.sorted() {
            total += gains[day] ?? 0
            for (stage, threshold) in GlassStage.thresholds.enumerated() where stage > 0 && reached[stage] == nil && total >= threshold {
                reached[stage] = day
            }
        }
        return GlassStage.thresholds.indices.map { Step(stage: $0, reached: reached[$0]) }
    }

    /// The same path on water, for the plant under the glass now: `dailyWater` is each
    /// recorded day's water, and `jarTrees` the trees already planted, so a later jar's
    /// stages are dated from its own seed. Days whose records are gone simply have no date.
    static func steps(dailyWater: [String: Int], startDay: String?, jarTrees: Int) -> [Step] {
        let offset = max(0, jarTrees) * GlassGrowth.jar
        var total = 0
        var reached: [Int: String] = [:]
        if offset == 0, let startDay { reached[0] = startDay }
        for day in dailyWater.keys.sorted() {
            total += dailyWater[day] ?? 0
            for (stage, threshold) in GlassStage.thresholds.enumerated() where reached[stage] == nil && total >= offset + threshold {
                reached[stage] = day
            }
        }
        return GlassStage.thresholds.indices.map { Step(stage: $0, reached: reached[$0]) }
    }
}

/// This week's average feed time against last week's, both over whole measured days.
struct WeekTrend: Equatable {
    let thisWeek: Int
    let lastWeek: Int
    var percent: Int { GivenBack.percent(before: lastWeek, now: thisWeek) }

    /// `days` oldest first, ending today; today is left out. Needs two measured days in each week.
    static func make(days14: [String], today: String, feed: [String: Int]) -> WeekTrend? {
        let whole = days14.filter { $0 < today }
        guard whole.count >= 8 else { return nil }
        func average(_ keys: ArraySlice<String>) -> Int? {
            let values = keys.compactMap { feed[$0] }
            return values.count >= 2 ? values.reduce(0, +) / values.count : nil
        }
        let split = whole.count - 7
        guard let now = average(whole[split...]), let before = average(whole[..<split]), before > 0 else { return nil }
        return WeekTrend(thisWeek: now, lastWeek: before)
    }
}

/// "Showing up": the day count as milestones, never reset by a heavy day.
/// The line belongs to the last milestone reached; the bar runs to the next.
enum ShowingUp {
    static let milestones = [1, 3, 7, 14, 30, 60, 90, 180, 365]

    struct Line: Equatable {
        let day: Int
        let reached: Int
        let next: Int?
        /// 0...1 from the last milestone to the next (1 past the last).
        let part: Double
        var lineKey: String { "u.showing.\(reached)" }
        var daysToNext: Int? { next.map { $0 - day } }
    }

    static func make(day: Int) -> Line {
        let d = max(1, day)
        let reached = milestones.last { $0 <= d } ?? 1
        let next = milestones.first { $0 > d }
        let part = next.map { Double(d - reached) / Double($0 - reached) } ?? 1
        return Line(day: d, reached: reached, next: next, part: part)
    }
}

/// One day's feed time against the person's own usual day, for a bar centred
/// on "before": negative is under (good), positive is over. `part` is the
/// share of half the bar, capped at 1.
struct AgainstBefore: Equatable {
    let difference: Int
    let part: Double

    static func make(feed: Int?, before: Int) -> AgainstBefore? {
        guard let feed, before > 0 else { return nil }
        let diff = feed - before
        return AgainstBefore(difference: diff, part: min(1, Double(abs(diff)) / Double(before)))
    }
}

/// Focus as a clock: what is left, as "mm:ss" (or "h:mm:ss"), and how much of
/// the session is still ahead for the ring.
enum FocusClock {
    static func remaining(until: TimeInterval, now: Date) -> Int {
        max(0, Int((until - now.timeIntervalSince1970).rounded(.up)))
    }

    static func text(seconds: Int) -> String {
        let h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%02d:%02d", m, s)
    }

    /// 1 at the start, 0 at the end.
    static func part(until: TimeInterval, lengthMinutes: Int, now: Date) -> Double {
        guard lengthMinutes > 0 else { return 0 }
        return min(1, Double(remaining(until: until, now: now)) / Double(lengthMinutes * 60))
    }

    /// The picker's steps: 5 to 180 minutes, by 5.
    static func step(_ minutes: Int, by delta: Int) -> Int { min(180, max(5, minutes + delta)) }
}

/// After a check-in: one small thing that fits what the person said, in the
/// spirit of "what do you need?" (CleanPath's best idea, without its scores).
enum CheckInNext: String, Equatable {
    case breathe, instead, rest, reachOut, gentle, keep

    static func suggest(mood: Int, pull: String) -> CheckInNext {
        switch pull {
        case "stress": return .breathe
        case "bored": return .instead
        case "tired": return .rest
        case "alone": return .reachOut
        default: return mood <= 1 ? .gentle : .keep
        }
    }

    var icon: String { Self.icons[self] ?? "sparkles" }
    private static let icons: [CheckInNext: String] = [.breathe: "wind", .instead: "lightbulb", .rest: "bed.double",
                                                       .reachOut: "message", .gentle: "heart", .keep: "sun.max"]
    var titleKey: String { "u.next.\(rawValue)" }
    var bodyKey: String { "u.next.\(rawValue).body" }
    /// The button, when there is one to press.
    var actionKey: String? { self == .keep ? nil : "u.next.\(rawValue).action" }
}

/// Last week in one look: the calendar week before this one, its numbers,
/// and how its feed time compares with the week before it.
struct WeeklyRecap: Equatable {
    let weekKey: String
    let days: [String]
    let stats: RangeStats
    let pauses: Int
    let checkIns: Int
    let topPull: String?
    /// Change in average feed time against the week before, in percent
    /// (negative is less); nil without measured days in both.
    let change: Int?

    var hasAnything: Bool { stats.measuredDays > 0 || pauses > 0 || checkIns > 0 || stats.givenBack > 0 }

    /// The seven day keys of the week before `now`'s week, and of the one before that.
    static func weeks(now: Date, calendar: Calendar = .current) -> (last: [String], before: [String])? {
        guard let thisWeek = calendar.dateInterval(of: .weekOfYear, for: now)?.start,
              let lastStart = calendar.date(byAdding: .day, value: -7, to: thisWeek),
              let beforeStart = calendar.date(byAdding: .day, value: -14, to: thisWeek) else { return nil }
        func keys(_ start: Date) -> [String] {
            (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: start) }.map { UnrotFormat.dayKey($0, calendar: calendar) }
        }
        return (keys(lastStart), keys(beforeStart))
    }

    static func make(now: Date, feed: [String: Int], gains: [String: Int], before: Int,
                     breaths: [String: Int], pulls: [String: String], calendar: Calendar = .current) -> WeeklyRecap? {
        guard let weeks = weeks(now: now, calendar: calendar) else { return nil }
        let today = UnrotFormat.dayKey(now, calendar: calendar)
        let stats = RangeStats.make(days: weeks.last, today: today, feed: feed, gains: gains, before: before)
        let earlier = RangeStats.make(days: weeks.before, today: today, feed: feed, gains: gains, before: before)
        let change = stats.average.flatMap { now in
            earlier.average.flatMap { $0 > 0 ? Int((Double(now - $0) / Double($0) * 100).rounded()) : nil }
        }
        let weekPulls = weeks.last.compactMap { pulls[$0] }
        return WeeklyRecap(weekKey: weeks.last[0], days: weeks.last, stats: stats,
                           pauses: weeks.last.reduce(0) { $0 + (breaths[$1] ?? 0) },
                           checkIns: weekPulls.count, topPull: MoodWeek.topPull(weekPulls), change: change)
    }
}

/// When the pull comes: finished pauses by hour of day, the busiest two-hour
/// window, and the gentle reminder that lands just before it.
enum PullHours {
    static let minimumPauses = 5

    static func buckets(_ times: [TimeInterval], calendar: Calendar = .current) -> [Int] {
        var counts = Array(repeating: 0, count: 24)
        for t in times { counts[calendar.component(.hour, from: Date(timeIntervalSince1970: t))] += 1 }
        return counts
    }

    /// The first hour of the busiest two-hour window (wrapping past midnight),
    /// once there are enough pauses to say anything.
    static func peak(_ buckets: [Int]) -> Int? {
        guard buckets.count == 24, buckets.reduce(0, +) >= minimumPauses else { return nil }
        let best = (0..<24).max { a, b in
            let sa = buckets[a] + buckets[(a + 1) % 24], sb = buckets[b] + buckets[(b + 1) % 24]
            return sa == sb ? a > b : sa < sb
        }
        guard let best, buckets[best] + buckets[(best + 1) % 24] >= 3 else { return nil }
        return best
    }

}

// MARK: - The colour of the moment

/// Living colour: the app has no single colour, it takes the colour of what the
/// person is doing. One state at a time, the most urgent first, so a cracked
/// glass is never hidden behind a running Focus session. Same table as
/// Android's `GlassMood`.
enum UnrotMood: String, Equatable {
    /// Clean days, the plant is rising. Green ground.
    case growing
    /// Focus is running. Cool and still.
    case working
    /// The glass is cracked: the seal window is open. Ember.
    case hard
    /// Sealed with gold today. The lamp-lit room.
    case rest
    /// Quiet hours are on now. Indigo, low light.
    case night
    /// The glass is broken. Colour drains out until it is whole again.
    case slip

    static func of(look: GlassState.Look, focusRunning: Bool, quietNow: Bool) -> UnrotMood {
        if look == .broken { return .slip }
        if look == .cracked { return .hard }
        if quietNow { return .night }
        if focusRunning { return .working }
        if look == .gold { return .rest }
        return .growing
    }
}

// MARK: - Unrot Plus

/// What Unrot Plus sells, and what it never does. One table, so the line between
/// free and paid is decided in one place. Same numbers as Android's `PlusGate`.
///
/// Never sold: blocking adult content (every pane), Breathe and Help now, the
/// glass, the lock, quiet hours, and the clean wood with its earned trees.
enum PlusGate {
    /// Time rules a free account can keep (the adult filter is not counted).
    static let freeRules = 3
    /// Woods a free account can keep: the clean wood and one more.
    static let freeWoods = 2
    /// Days of history a free account can look back over.
    static let freeHistoryDays = 14

    enum Feature { case moreRules, moreWoods, treeKinds, seasons, woodWidget, longHistory }

    /// Whether `feature` is open. `have` is how many the person already keeps
    /// (rules or woods); it is ignored for features that are simply on or off.
    static func open(_ feature: Feature, plus: Bool, have: Int = 0) -> Bool {
        if plus { return true }
        switch feature {
        case .moreRules: return have < freeRules
        case .moreWoods: return have < freeWoods
        default: return false
        }
    }

    /// Plus is on while a subscription runs, for good after a one-time purchase, or while a
    /// no-card gift month runs (`giftUntil`, set on this device only).
    static func active(now: TimeInterval, paidUntil: TimeInterval, lifetime: Bool, giftUntil: TimeInterval = 0) -> Bool {
        lifetime || paidUntil > now || giftUntil > now
    }
}

/// Which Plus paywall a person sees (design/unlure-paywall-2026-12-06/BUILD.md). Three choices,
/// fixed for good the first time the app needs them, the same keys and values as Android's.
/// Nothing about blocking is ever part of it.
struct PaywallPlacement: Equatable {
    /// The paywall's look: A table, B list, C journey (two pages), D try it first.
    enum Design: String, CaseIterable { case a = "A", b = "B", c = "C", d = "D" }
    /// Which two plans, the first one picked: yearly + monthly, week first, month first, yearly + weekly.
    enum Plans: String, CaseIterable { case ym, wy, my, yw }
    /// What happens hours after "Continue with Free": nothing, a month free through the store, or a month of Plus with no card.
    enum Gift: String, CaseIterable { case none, store, nocard }

    var design: Design
    var plans: Plans
    var gift: Gift

    /// The local split (round 1), from an anonymous number made once per install and never sent
    /// anywhere: the design and the gift evenly and independently, plans always yearly + monthly.
    static func local(roll: UInt32) -> PaywallPlacement {
        PaywallPlacement(design: Design.allCases[Int(roll % 4)], plans: .ym,
                         gift: Gift.allCases[Int((roll / 4) % 3)])
    }

    /// RevenueCat's offering metadata (`design`, `plans`, `gift`) where it has a valid value,
    /// the local split for each key it lacks.
    static func resolve(remote: [String: String], roll: UInt32) -> PaywallPlacement {
        let local = local(roll: roll)
        return PaywallPlacement(design: remote["design"].flatMap(Design.init(rawValue:)) ?? local.design,
                                plans: remote["plans"].flatMap(Plans.init(rawValue:)) ?? local.plans,
                                gift: remote["gift"].flatMap(Gift.init(rawValue:)) ?? local.gift)
    }
}

/// The money sums the paywall shows, all from the store's own prices: never a hardcoded price.
enum PlusPrices {
    /// "Save N%": how much less the longer plan costs than paying the shorter one `periods` times
    /// (a year against 52 weeks or 12 months), rounded; 0 when it saves nothing.
    static func savePercent(longer: Decimal, shorter: Decimal, periods: Int) -> Int {
        guard shorter > 0, periods > 0 else { return 0 }
        let ratio = NSDecimalNumber(decimal: longer / (shorter * Decimal(periods))).doubleValue
        return max(0, Int(((1 - ratio) * 100).rounded()))
    }

    /// The days a year's feed time adds up to (BUILD.md: minutes × 365 ÷ 1440, rounded); 0 when unknown.
    static func daysAYear(minutesADay: Int) -> Int {
        minutesADay > 0 ? Int((Double(minutesADay) * 365 / 1440).rounded()) : 0
    }
}

/// When the gift after "Continue with Free" comes, and when a trial's one reminder is sent.
enum PlusGiftClock {
    /// The gift is due this long after Free was picked.
    static let delay: TimeInterval = 3 * 3600
    /// A gift month, and the store gift's free month, in days.
    static let monthDays = 30
    /// A trial's reminder goes out this many days before it ends.
    static let remindBefore = 2

    /// `date`, unless it falls in the night (22:00–06:00): then 09:00 that morning.
    static func awake(_ date: Date, calendar: Calendar = .current) -> Date {
        let hour = calendar.component(.hour, from: date)
        guard hour >= 22 || hour < 6 else { return date }
        let morning = hour >= 22 ? calendar.date(byAdding: .day, value: 1, to: date) ?? date : date
        return calendar.date(bySettingHour: 9, minute: 0, second: 0, of: morning) ?? date
    }

    /// When the gift is due after Free was picked at `chosen`.
    static func due(chosen: Date, calendar: Calendar = .current) -> Date {
        awake(chosen.addingTimeInterval(delay), calendar: calendar)
    }

    /// The reminder before a trial of `days` started at `start` ends (day 5 of 7, day 28 of 30);
    /// nil when the trial is too short to remind before it.
    static func trialReminder(start: Date, days: Int, calendar: Calendar = .current) -> Date? {
        guard days > remindBefore, let at = calendar.date(byAdding: .day, value: days - remindBefore, to: start) else { return nil }
        return awake(at, calendar: calendar)
    }
}

// MARK: - Your wood

/// Where trees stand on the drawn hill and which kind a day grew. Pure, so
/// Android's wood and this one stay the same picture (same numbers as
/// `placeTrees` and `TreeKind` in UnrotWood.kt).
enum WoodLayout {
    struct Spot: Equatable { let x: Double; let y: Double; let scale: Double }

    /// The crest of the hill, in the picture's own 360 × 300 units.
    static func crest(_ x: Double) -> Double { 124 + 15 * pow((x - 180) / 150, 2) }

    /// Oldest days at the back, newest at the front, in one to four rows. Trees
    /// stand on the two grass banks only: the path down the middle stays clear.
    /// Positions are fractions of the picture.
    static func spots(count n: Int) -> [Spot] {
        guard n > 0 else { return [] }
        let rows = n <= 6 ? 1 : n <= 18 ? 2 : n <= 32 ? 3 : 4
        let per = max(1, Int((Double(n) / Double(rows)).rounded(.up)))
        return (0..<n).map { i in
            let r = i / per, c = i % per
            let inRow = min(per, n - r * per)
            let u = (Double(c) + 0.5 + (r % 2 == 1 ? 0.22 : -0.08)) / Double(inRow)
            let x = u < 0.5 ? 38 + u * 2 * 114 : 232 + (u - 0.5) * 2 * 92
            let y = crest(x) + (rows == 1 ? 44 : 20) + Double(r) * 33
            return Spot(x: x / 360, y: y / 300, scale: (0.74 + Double(r) * 0.13) * (n <= 8 ? 1.7 : 1))
        }
    }

    /// Kinds are earned with days: oak from day 1, pine 7, cherry 14, lemon 21, olive 30, willow 45.
    static let kinds: [(name: String, day: Int)] = [("oak", 1), ("pine", 7), ("cherry", 14), ("lemon", 21), ("olive", 30), ("willow", 45)]

    /// The kind of tree day `dayNumber` grew: one of the kinds unlocked by then, picked steadily.
    static func kind(dayNumber: Int) -> String {
        let open = kinds.filter { $0.day <= max(1, dayNumber) }
        return open[(dayNumber * 7) % open.count].name
    }
}

// MARK: - Keep Unlure on in Safari

/// "Keep it on" for Unlure's Safari extension: while the person wants it, Safari's websites are
/// closed by a Screen Time shield whenever iOS reports the extension switched off, and open again
/// the moment it is back on. The app and the activity monitor share these keys in the app group.
enum UnlureSafariGuard {
    /// The ManagedSettings store that holds only this shield.
    static let store = "unlure.safariGuard"
    /// The person chose "Keep it on".
    static let wantedKey = "unlure.safariGuard.wanted"
    /// The shield is on right now because the extension was found off.
    static let closedKey = "unlure.safariGuard.closed"
    /// The extension's bundle id, written by the app (the monitor has its own bundle id).
    static let extensionIdKey = "unlure.safariGuard.extensionId"
    /// The shield's and the notification's words, written by the app in the person's language.
    static let titleKey = "unlure.safariGuard.title"
    static let bodyKey = "unlure.safariGuard.body"
    /// Background checks: iOS wakes the monitor at the start and end of each of these parts of the day.
    static let activityPrefix = "unlure.safariGuard."
    static let activityHours = [0, 6, 12, 18]

    /// What to do with the shield, given what iOS said about the extension (nil: it could not say).
    enum Action: Equatable { case close, open, keep }
    static func decide(wanted: Bool, screenTimeApproved: Bool, extensionOn: Bool?) -> Action {
        guard wanted, screenTimeApproved else { return .open }
        switch extensionOn {
        case .some(true): return .open
        case .some(false): return .close
        case .none: return .keep
        }
    }
}
