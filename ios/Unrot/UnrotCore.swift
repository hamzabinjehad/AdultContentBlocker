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

    /// Kinds that have their own growing paintings (seed, sprout, sapling, young tree).
    static let growKinds: Set<String> = ["oak", "pine", "olive", "cherry", "maple", "lemon", "willow"]

    /// The painting for a tree at a stage (design/unlure-forest-ux-2026-12-13): every kind grows its
    /// own way, from its seed through sprout, sapling and young tree to its own grown tree. All stages
    /// stand on the grown trees' grass disc.
    static func treeArt(kind: String, stage: Int, dry: Bool = false) -> String {
        if dry { return "tree_dry" }
        if stage >= lastStage { return "tree_\(kind)" }
        let k = growKinds.contains(kind) ? kind : "oak"
        let names = ["seed", "sprout", "sapling", "young"]
        return "tree_\(k)_\(names[max(0, min(names.count - 1, stage))])"
    }

    /// A whole-day number for a date, for `read`.
    static func dayNumber(_ date: Date, calendar: Calendar = .current) -> Int {
        let origin = calendar.date(from: DateComponents(year: 2020, month: 1, day: 1)) ?? Date(timeIntervalSince1970: 0)
        return calendar.dateComponents([.day], from: calendar.startOfDay(for: origin), to: calendar.startOfDay(for: date)).day ?? 0
    }
}

/// app.hisn.core.ForestPrizes: the Forest's nine prizes (design/unlure-forest-ux-2026-12-13): the
/// first tree, 7, 14, 30, 60 and 90 clean days in a row, the first gold seal, the first great tree
/// and 365 in a row. Only what really happened is earned, with the day it happened; nothing is
/// projected and nothing can be lost. The streak prizes also say how far today's run is from them.
enum ForestPrizes {
    /// The prizes, in shelf order. The raw values are Android's names, so both phones remember alike.
    enum Kind: String, CaseIterable {
        case firstTree = "FIRST_TREE", row7 = "ROW_7", row14 = "ROW_14", row30 = "ROW_30", row60 = "ROW_60",
             row90 = "ROW_90", goldSeal = "GOLD_SEAL", greatTree = "GREAT_TREE", row365 = "ROW_365"

        /// Clean days in a row a streak prize needs; 0 for the others.
        var need: Int {
            switch self {
            case .row7: return 7
            case .row14: return 14
            case .row30: return 30
            case .row60: return 60
            case .row90: return 90
            case .row365: return 365
            default: return 0
            }
        }

        var isStreak: Bool { need > 0 }

        /// Its brass painting (UnrotArt.xcassets).
        var art: String {
            switch self {
            case .firstTree: return "prize_first"
            case .row7: return "prize_row7"
            case .row14: return "prize_row14"
            case .row30: return "prize_row30"
            case .row60: return "prize_row60"
            case .row90: return "prize_row90"
            case .goldSeal: return "prize_seal"
            case .greatTree: return "prize_great"
            case .row365: return "prize_year"
            }
        }
    }

    /// One prize and where it stands.
    struct Prize: Equatable, Identifiable {
        let kind: Kind
        let earned: Bool
        /// The day it was earned (a TreeRuns day number), or nil while not earned.
        let earnedDay: Int?
        /// A streak prize not yet earned: clean days still to go from today's run; else 0.
        let toGo: Int
        /// A streak prize not yet earned: today's run as a share of what it needs (0 to 1); 1 when earned.
        let part: Double
        var id: Kind { kind }
    }

    /// The nine prizes from the forest's finished days. A run counts clean days on following days;
    /// a dry day or a missing day ends it. Today's run is `Forest.inARow` (clean days in a row ending
    /// yesterday), or 0 once today has dried: the same number the Forest shows.
    static func of(_ forest: TreeRuns.Forest) -> [Prize] {
        var firstTree: Int?, firstSeal: Int?, firstGreat: Int?
        var reached: [Kind: Int] = [:]
        var run = 0
        var last: Int?
        for tree in forest.trees.sorted(by: { $0.day < $1.day }) {
            if tree.dry { run = 0 } else { run = last.map { tree.day == $0 + 1 } == true ? run + 1 : 1 }
            last = tree.day
            if !tree.dry && firstTree == nil { firstTree = tree.day }
            if tree.sealed && !tree.dry && firstSeal == nil { firstSeal = tree.day }
            if tree.great && firstGreat == nil { firstGreat = tree.day }
            for kind in Kind.allCases where kind.isStreak && run >= kind.need && reached[kind] == nil { reached[kind] = tree.day }
        }
        // today's run: clean days in a row up to yesterday, or none once today has dried (as Today counts it)
        let now = forest.todayDry ? 0 : max(0, forest.inARow)
        return Kind.allCases.map { kind in
            let day: Int?
            switch kind {
            case .firstTree: day = firstTree
            case .goldSeal: day = firstSeal
            case .greatTree: day = firstGreat
            default: day = reached[kind]
            }
            let earned = day != nil, need = kind.need
            return Prize(kind: kind, earned: earned, earnedDay: day,
                         toGo: !earned && need > 0 ? max(1, need - now) : 0,
                         part: earned ? 1 : need > 0 ? min(1, Double(now) / Double(need)) : 0)
        }
    }

    /// The first streak prize in shelf order that is not earned yet, or nil when all are.
    static func next(_ prizes: [Prize]) -> Prize? { prizes.first { $0.kind.isStreak && !$0.earned } }

    static func earnedCount(_ prizes: [Prize]) -> Int { prizes.filter(\.earned).count }

    /// Names of earned prizes, for remembering which ones have been shown.
    static func earnedNames(_ prizes: [Prize]) -> [String] { prizes.filter(\.earned).map(\.kind.rawValue) }

    /// The prize to reveal now and the names to remember as seen. The first look ever (`seen` nil)
    /// reveals nothing and remembers every prize already earned, so nobody meets a pile of them on
    /// updating. After that, a newly earned prize is revealed once (the latest one when several came
    /// together) and every earned prize is remembered.
    static func reveal(_ prizes: [Prize], seen: [String]?) -> (prize: Prize?, seen: [String]) {
        let earned = earnedNames(prizes)
        guard let seen else { return (nil, earned) }
        let fresh = prizes.filter { $0.earned && !seen.contains($0.kind.rawValue) }
        let pick = fresh.max { a, b in
            let da = a.earnedDay ?? 0, db = b.earnedDay ?? 0
            return da != db ? da < db : Kind.allCases.firstIndex(of: a.kind)! < Kind.allCases.firstIndex(of: b.kind)!
        }
        return (pick, Array(Set(seen).union(earned)).sorted())
    }
}

/// app.hisn.core.ForestRange: which of the forest's days each Forest range shows
/// (design/unlure-forest-ux-2026-12-13). The hill, the big number and the calendar all read their
/// days from here, so they always agree.
///
/// Today's tree is drawn but never counted: a day counts once it has ended, as the days in a row,
/// the prizes and the calendar's "N of M" do. A perfect week therefore reads 6, with today's tree
/// growing beside them. Week is the 7 dates ending today, so it never empties on a Monday. Month is
/// a calendar month up to today; All is every finished day.
enum ForestRange {
    static let week = 0, month = 1, all = 2
    /// The hill holds at most this many finished trees, the newest of the range; today's stands in front.
    static let hillMax = 30

    /// A range that is not open (Month and All without Unlimited) falls back to Week.
    static func clamp(_ range: Int, longHistoryOpen: Bool) -> Int {
        guard (week...all).contains(range) else { return week }
        return range > week && !longHistoryOpen ? week : range
    }

    /// The first and last day the range covers (day numbers, both included; the last may be today).
    /// `monthOf` is any day in the month to show; it only matters for Month.
    static func span(_ forest: TreeRuns.Forest, range: Int, monthOf: Int, calendar: Calendar = .current) -> ClosedRange<Int> {
        switch range {
        case month:
            let first = monthFirst(monthOf, calendar: calendar)
            let last = min(monthFirst(first, adding: 1, calendar: calendar) - 1, forest.today)
            return first...max(first, last)
        case all:
            return min(forest.trees.first?.day ?? forest.today, forest.today)...forest.today
        default:
            return (forest.today - 6)...forest.today
        }
    }

    /// The range's finished days, oldest first. Today is never among them.
    static func days(_ forest: TreeRuns.Forest, range: Int, monthOf: Int, calendar: Calendar = .current) -> [TreeRuns.Tree] {
        let span = span(forest, range: range, monthOf: monthOf, calendar: calendar)
        return forest.trees.filter { span.contains($0.day) && $0.day < forest.today }
    }

    /// Clean days among them: the big number.
    static func clean(_ days: [TreeRuns.Tree]) -> Int { days.filter { !$0.dry }.count }

    /// Whether today's growing tree belongs to the range (Week and All always; Month only for today's month).
    static func hasToday(_ forest: TreeRuns.Forest, range: Int, monthOf: Int, calendar: Calendar = .current) -> Bool {
        span(forest, range: range, monthOf: monthOf, calendar: calendar).contains(forest.today)
    }

    /// The finished trees the hill shows: the newest `hillMax` of the range.
    static func hill(_ days: [TreeRuns.Tree]) -> [TreeRuns.Tree] { Array(days.suffix(hillMax)) }

    /// One month of the forest, for All's bars: its first day, its clean days and its finished days.
    struct Month: Equatable {
        let first: Int
        let clean: Int
        let finished: Int
    }

    /// Every month that has a finished day, oldest first.
    static func months(_ forest: TreeRuns.Forest, calendar: Calendar = .current) -> [Month] {
        var out: [Month] = []
        var first: Int?, clean = 0, finished = 0
        for tree in forest.trees where tree.day < forest.today {
            let m = monthFirst(tree.day, calendar: calendar)
            if m != first {
                if let first { out.append(Month(first: first, clean: clean, finished: finished)) }
                first = m; clean = 0; finished = 0
            }
            finished += 1
            if !tree.dry { clean += 1 }
        }
        if let first { out.append(Month(first: first, clean: clean, finished: finished)) }
        return out
    }

    /// The first day of the month that holds `day`, moved by `adding` months.
    static func monthFirst(_ day: Int, adding months: Int = 0, calendar: Calendar = .current) -> Int {
        let origin = calendar.startOfDay(for: calendar.date(from: DateComponents(year: 2020, month: 1, day: 1)) ?? Date(timeIntervalSince1970: 0))
        let date = calendar.date(byAdding: .day, value: day, to: origin) ?? origin
        let start = calendar.date(from: calendar.dateComponents([.year, .month], from: date)) ?? date
        return TreeRuns.dayNumber(calendar.date(byAdding: .month, value: months, to: start) ?? start, calendar: calendar)
    }
}

/// Where the Forest's trees stand on the painted hill (premium Forest, design/unlure-forest-ux-2026-12-13),
/// in the painting's own 360 × 300 units: the same rule as Android's `app.hisn.core.ForestHill`.
/// Up to four rows with depth, fewer trees at the back, the oldest at the back and the newest in front
/// (today's last, front right). Trees stand on the two grass banks only, so the path stays clear. Each
/// bank has fixed columns: the front row stands centred in them and the row behind half a column toward
/// the bank's outer edge, so no tree stands straight in front of one in the row behind.
enum ForestHill {
    struct Spot: Equatable { let x: Double; let y: Double; let scale: Double; var row: Int = 0 }

    static let leftFrom = 40.0, leftTo = 152.0, rightFrom = 228.0, rightTo = 326.0

    /// The crest of the painted hill, in the picture's own units.
    static func crest(_ x: Double) -> Double { 104 + 34 * pow((x - 180) / 180, 2) }

    /// Trees of a row on the left bank, by each bank's width (the rest stand on the right).
    private static func leftOf(_ m: Int) -> Int {
        Int((Double(m) * (leftTo - leftFrom) / ((leftTo - leftFrom) + (rightTo - rightFrom)) + 0.5).rounded(.down))
    }

    static func spots(count n: Int) -> [Spot] {
        guard n > 0 else { return [] }
        // one place alone (day one) stands on the open grass right of the path
        if n == 1 { return [Spot(x: 292 / 360, y: (crest(292) + 62) / 300, scale: 1.5, row: 0)] }
        let rows = n <= 4 ? 1 : n <= 10 ? 2 : n <= 18 ? 3 : 4
        let offsets: [Double] = [[62], [22, 78], [16, 48, 86], [10, 34, 60, 88]][rows - 1]
        let front: Double = [1.5, 1.38, 1.1, 0.92][rows - 1]
        var per: [Int] = [], left = n
        for r in 0..<rows {
            let c = Int((Double(left) / Double(rows - r) + 0.5).rounded(.down))
            per.append(c); left -= c
        }
        per.sort()
        let kLeft = max(1, per.map(leftOf).max() ?? 1)
        let kRight = max(1, per.map { $0 - leftOf($0) }.max() ?? 1)
        var spots: [Spot] = []
        for (r, count) in per.enumerated() {
            let stagger = (rows - 1 - r) % 2 == 1
            let onLeft = leftOf(count), onRight = count - onLeft
            let t = rows == 1 ? 1 : Double(r) / Double(rows - 1)
            let scale = front * (0.66 + 0.34 * t)
            for i in 0..<onLeft {
                let slot = Int(((Double(i) + 0.5) * Double(kLeft) / Double(onLeft)).rounded(.down))
                let x = leftFrom + (leftTo - leftFrom) * (Double(slot) + (stagger ? 0 : 0.5)) / Double(kLeft)
                spots.append(Spot(x: x / 360, y: (crest(x) + offsets[r]) / 300, scale: scale, row: r))
            }
            for i in 0..<onRight {
                // mirrored, so a short row on the right sits mid-bank, as on the left
                let slot = kRight - 1 - Int(((Double(onRight - 1 - i) + 0.5) * Double(kRight) / Double(onRight)).rounded(.down))
                let x = rightFrom + (rightTo - rightFrom) * (Double(slot) + (stagger ? 1 : 0.5)) / Double(kRight)
                spots.append(Spot(x: x / 360, y: (crest(x) + offsets[r]) / 300, scale: scale, row: r))
            }
        }
        return spots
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
        return m >= 60 ? String(format: lang("%d h %02d", de: "%d:%02d Std."), m / 60, m % 60) : lang("\(m) m", de: "\(m) Min.")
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

/// Private, on-device journal search. Every word must occur somewhere in the note;
/// matching ignores case and accents so an older thought is easy to find again.
enum NotesSearch {
    static func terms(_ query: String) -> [String] {
        query.split(whereSeparator: { $0.isWhitespace || $0.isNewline }).map(String.init)
    }

    static func matches(_ text: String, query: String) -> Bool {
        terms(query).allSatisfy { term in
            text.range(of: term, options: [.caseInsensitive, .diacriticInsensitive]) != nil
        }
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
    case home, breathe, notes, checkin, focus, help, closed, lines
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
    /// The streak fire (StreakFire): the run, the person's day it was read on, and what that day
    /// will do at its end (clean / rest / out). Only the number; nil from an older app.
    var fireRun: Int? = nil
    var fireDay: Int? = nil
    var fireToday: String? = nil

    /// The fire at `date`: the run carried forward over the days since the app last looked
    /// (a day nobody marked dry is clean, as the forest counts it).
    func fire(at date: Date, calendar: Calendar = .current) -> (run: Int, today: StreakFire.Today)? {
        guard let fireRun, let fireDay else { return nil }
        let parts = calendar.dateComponents([.hour, .minute], from: date)
        let day = TreeRuns.dayOf(calendarDay: TreeRuns.dayNumber(date, calendar: calendar),
                                 minute: (parts.hour ?? 0) * 60 + (parts.minute ?? 0), dayEndHour: dayEnd ?? 0)
        return StreakFire.project(run: fireRun, day: fireDay, today: StreakFire.Today(rawValue: fireToday ?? "") ?? .clean, to: day)
    }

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

// MARK: - Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md)

/// One Focus as the person picked it: how long, what closes, how hard leaving is, what it is for.
/// Stored with the running session, in presets and (as text) in the log; every field decodes
/// with a default so older saves keep working.
struct FocusPlan: Codable, Equatable {
    enum Kind: String, Codable { case minutes, open, rounds }
    enum Strength: String, Codable, CaseIterable { case gentle, firm, locked }
    enum Closes: String, Codable, CaseIterable { case feeds, all, list }

    var kind: Kind = .minutes
    var minutes: Int = 25
    var strength: Strength = .gentle
    var closes: Closes = .feeds
    var intention: String?

    init(kind: Kind = .minutes, minutes: Int = 25, strength: Strength = .gentle, closes: Closes = .feeds,
         intention: String? = nil) {
        self.kind = kind
        self.minutes = FocusPlan.exact(minutes)
        self.strength = strength
        self.closes = closes
        self.intention = intention
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        kind = (try? c.decodeIfPresent(Kind.self, forKey: .kind)) ?? .minutes
        minutes = FocusPlan.exact((try? c.decodeIfPresent(Int.self, forKey: .minutes)) ?? 25)
        strength = (try? c.decodeIfPresent(Strength.self, forKey: .strength)) ?? .gentle
        closes = (try? c.decodeIfPresent(Closes.self, forKey: .closes)) ?? .feeds
        intention = try? c.decodeIfPresent(String.self, forKey: .intention)
    }

    /// The three stones; the fourth is ∞ Open.
    static let stones = [25, 50, 90]
    /// The "For" chips.
    static let intentions = ["Study", "Work", "Read", "Family", "Sleep", "Workout", "Create"]
    /// ∞ is never forever: the stored end is 4 h 10 min after the start, and "Still here?" adds 4 h.
    static let openSpan: TimeInterval = 4 * 3600 + 10 * 60
    static let stillHereStep: TimeInterval = 4 * 3600
    /// "Still here?" shows this long before the stored end; no answer ends it there, time kept.
    static let stillHereWindow: TimeInterval = 10 * 60
    /// ∞ with Locked needs an end: 12 hours.
    static let lockedOpenSpan: TimeInterval = 12 * 3600
    /// Rounds: 4 × 25 with 5-minute breaks between (115 minutes in all).
    static let roundCount = 4
    static let roundLength: TimeInterval = 25 * 60
    static let roundBreak: TimeInterval = 5 * 60
    /// ∞'s own break, and timed Focus's "+5 m".
    static let breakLength: TimeInterval = 5 * 60
    static let addStep: TimeInterval = 5 * 60
    /// One gold bead per 25 focused minutes.
    static let beadLength = 25 * 60
    /// Firm: a 30 s wait before stopping. Locked's emergency: 15 minutes.
    static let firmWait = 30
    static let emergencyWait = 15 * 60
    /// iOS's shortest Screen Time schedule.
    static let shortestSchedule: TimeInterval = 15 * 60

    /// The dial: 5 to 240 minutes in fives.
    static func exact(_ minutes: Int) -> Int {
        let rounded = Int((Double(minutes) / 5).rounded()) * 5
        return min(240, max(5, rounded))
    }

    /// How long from start to the stored end.
    var span: TimeInterval {
        switch kind {
        case .minutes: return TimeInterval(minutes * 60)
        case .rounds: return TimeInterval(Self.roundCount) * Self.roundLength + TimeInterval(Self.roundCount - 1) * Self.roundBreak
        case .open: return strength == .locked ? Self.lockedOpenSpan : Self.openSpan
        }
    }

    func end(from start: TimeInterval) -> TimeInterval { start + span }

    /// ∞ and rounds count up; a timed Focus counts down.
    var countsUp: Bool { kind != .minutes }
    var asksStillHere: Bool { kind == .open && strength != .locked }
    var takesBreaks: Bool { kind == .open }
    var addsFive: Bool { kind == .minutes }

    var lengthText: String {
        switch kind {
        case .minutes: return lang("\(minutes) m", de: "\(minutes) Min.")
        case .open: return "∞"
        case .rounds: return "\(Self.roundCount) × 25"
        }
    }

    var strengthText: String {
        switch strength {
        case .gentle: return lang("Gentle", de: "Sanft")
        case .firm: return lang("Firm", de: "Fest")
        case .locked: return lang("Locked", de: "Gesperrt")
        }
    }

    var closesText: String {
        switch closes {
        case .feeds: return "Feeds"
        case .all: return lang("All but basics", de: "Alles außer Basics")
        case .list: return lang("My list", de: "Meine Liste")
        }
    }

    /// "∞ · All but basics · Firm", under a preset's name.
    var summary: String { "\(lengthText) · \(closesText) · \(strengthText)" }
    /// "∞ · Firm", in the week list.
    var logKind: String { "\(lengthText) · \(strengthText)" }
}

/// A running Focus: its plan, when it began, its stored end, and the breaks and waits inside it.
/// Times are seconds since 1970 so the store, the tests and the shield read the same numbers.
struct FocusRun: Codable, Equatable {
    var plan: FocusPlan
    var start: TimeInterval
    var end: TimeInterval
    /// ∞'s own break: when it began and when it ends (0 when none was taken).
    var breakFrom: TimeInterval = 0
    var breakUntil: TimeInterval = 0
    /// Breaks already over, in seconds.
    var breaksBefore: TimeInterval = 0
    /// Locked's emergency: when the 15-minute wait began (0 when not asked).
    var emergencyFrom: TimeInterval = 0

    init(plan: FocusPlan, start: TimeInterval) {
        self.plan = plan
        self.start = start
        self.end = plan.end(from: start)
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        plan = try c.decode(FocusPlan.self, forKey: .plan)
        start = try c.decode(TimeInterval.self, forKey: .start)
        end = try c.decode(TimeInterval.self, forKey: .end)
        breakFrom = (try? c.decodeIfPresent(TimeInterval.self, forKey: .breakFrom)) ?? 0
        breakUntil = (try? c.decodeIfPresent(TimeInterval.self, forKey: .breakUntil)) ?? 0
        breaksBefore = (try? c.decodeIfPresent(TimeInterval.self, forKey: .breaksBefore)) ?? 0
        emergencyFrom = (try? c.decodeIfPresent(TimeInterval.self, forKey: .emergencyFrom)) ?? 0
    }

    func over(_ now: TimeInterval) -> Bool { now >= end }

    /// Seconds since the start, never past the end.
    func elapsed(_ now: TimeInterval) -> TimeInterval { max(0, min(now, end) - start) }

    /// What is left until the stored end (the countdown of a timed Focus).
    func remaining(_ now: TimeInterval) -> Int { max(0, Int((end - now).rounded(.up))) }

    /// Seconds of ∞'s own break spent so far (the one running included).
    private func breakSpent(_ now: TimeInterval) -> TimeInterval {
        let current = breakUntil > 0 ? max(0, min(now, breakUntil, end) - breakFrom) : 0
        return breaksBefore + current
    }

    /// ∞'s own break is running.
    func onOwnBreak(_ now: TimeInterval) -> Bool { breakUntil > now && breakFrom <= now }

    /// Seconds left of the break running now (own or between rounds), 0 when none.
    func breakLeft(_ now: TimeInterval) -> Int {
        if onOwnBreak(now) { return Int((breakUntil - now).rounded(.up)) }
        let r = rounds(now)
        return r.onBreak ? r.breakLeft : 0
    }

    func onBreak(_ now: TimeInterval) -> Bool { breakLeft(now) > 0 }

    /// Where a rounds Focus is: round 1 to 4, whether it is between rounds, and that break's time left.
    func rounds(_ now: TimeInterval) -> (round: Int, onBreak: Bool, breakLeft: Int, done: Int) {
        guard plan.kind == .rounds else { return (1, false, 0, 0) }
        let cycle = FocusPlan.roundLength + FocusPlan.roundBreak
        let t = elapsed(now)
        let index = min(FocusPlan.roundCount - 1, Int(t / cycle))
        let into = t - Double(index) * cycle
        let finishedRounds = min(FocusPlan.roundCount, Int(t / cycle) + (into >= FocusPlan.roundLength ? 1 : 0))
        if into >= FocusPlan.roundLength && index < FocusPlan.roundCount - 1 {
            return (index + 1, true, Int((cycle - into).rounded(.up)), finishedRounds)
        }
        return (index + 1, false, 0, finishedRounds)
    }

    /// Focused seconds: time since the start, less breaks.
    func focused(_ now: TimeInterval) -> Int {
        let t = elapsed(now)
        if plan.kind == .rounds {
            let cycle = FocusPlan.roundLength + FocusPlan.roundBreak
            let full = floor(t / cycle)
            let into = t - full * cycle
            let worked = full * FocusPlan.roundLength + min(into, FocusPlan.roundLength)
            return Int(min(worked, Double(FocusPlan.roundCount) * FocusPlan.roundLength))
        }
        return max(0, Int(t - breakSpent(now)))
    }

    /// "Still here?" is due: ∞ (not Locked) in its last ten minutes.
    func stillHereDue(_ now: TimeInterval) -> Bool {
        plan.asksStillHere && now >= end - FocusPlan.stillHereWindow && now < end
    }

    /// "Yes, keep going": the end moves 4 h further.
    mutating func stillHere() { end += FocusPlan.stillHereStep }

    /// "+5 m" on a timed Focus.
    mutating func addFive() {
        guard plan.addsFive else { return }
        end += FocusPlan.addStep
    }

    /// ∞'s "Break 5 min": feeds stay closed, the count pauses.
    mutating func takeBreak(_ now: TimeInterval) {
        guard plan.takesBreaks, !onOwnBreak(now) else { return }
        breaksBefore = breakSpent(now)
        breakFrom = now
        breakUntil = min(end, now + FocusPlan.breakLength)
    }

    /// "Back" before the break is over.
    mutating func endBreak(_ now: TimeInterval) {
        guard onOwnBreak(now) else { return }
        breakUntil = now
    }

    /// Locked's emergency wait: seconds left, nil when not asked.
    func emergencyLeft(_ now: TimeInterval) -> Int? {
        guard emergencyFrom > 0 else { return nil }
        return max(0, Int((emergencyFrom + TimeInterval(FocusPlan.emergencyWait) - now).rounded(.up)))
    }

    /// The Screen Time schedule's end: never under iOS's 15 minutes from now.
    func scheduleEnd(now: TimeInterval) -> TimeInterval { max(end, now + FocusPlan.shortestSchedule) }
}

/// How the jar grows inside the ring: seed, sprout at 25 focused minutes, tree at 90.
enum FocusGrowth {
    static func jarArt(focused: Int) -> String {
        focused < 25 * 60 ? "glass_seed" : focused < 90 * 60 ? "glass_sprout" : "glass_tree"
    }

    /// One gold bead per 25 focused minutes.
    static func beads(focused: Int) -> Int { max(0, focused) / FocusPlan.beadLength }
}

/// A finished Focus in the week list. Words the person wrote stay on the phone.
struct FocusLogEntry: Codable, Equatable, Identifiable {
    enum Ending: String, Codable { case complete, early, auto }

    var at: TimeInterval
    var day: String
    var intention: String?
    var focused: Int
    var kind: String
    var strength: String
    var note: String = ""
    var felt: String?
    var pulls: Int = 0
    var ending: Ending = .complete
    /// Beads, or rounds finished for a rounds Focus.
    var marks: Int = 0
    var rounds = false

    var id: TimeInterval { at }

    static func make(run: FocusRun, now: TimeInterval, pulls: Int, ending: Ending,
                     calendar: Calendar = .current) -> FocusLogEntry {
        let focused = run.focused(now)
        let isRounds = run.plan.kind == .rounds
        return FocusLogEntry(at: min(now, run.end), day: UnrotFormat.dayKey(Date(timeIntervalSince1970: min(now, run.end)), calendar: calendar),
                             intention: run.plan.intention, focused: focused, kind: run.plan.logKind,
                             strength: run.plan.strength.rawValue, pulls: max(0, pulls), ending: ending,
                             marks: isRounds ? run.rounds(now).done : FocusGrowth.beads(focused: focused), rounds: isRounds)
    }
}

enum FocusLog {
    static let keep = 200

    /// Newest last, at most `keep`.
    static func appending(_ entry: FocusLogEntry, to log: [FocusLogEntry]) -> [FocusLogEntry] {
        Array((log + [entry]).suffix(keep))
    }

    /// The note and the felt answer, written on the End card after the entry is saved.
    static func updating(_ log: [FocusLogEntry], at: TimeInterval, note: String?, felt: String?) -> [FocusLogEntry] {
        log.map { entry in
            guard entry.at == at else { return entry }
            var e = entry
            if let note { e.note = String(note.prefix(80)) }
            if let felt { e.felt = felt }
            return e
        }
    }
}

/// This week's focus: the total, a bar per day and the sessions, for the week list and its ring.
struct FocusWeek: Equatable {
    struct Day: Equatable {
        let key: String
        let letter: String
        let seconds: Int
        let today: Bool
    }

    static let goal = 10 * 3600

    let total: Int
    let days: [Day]
    /// Newest first.
    let sessions: [FocusLogEntry]

    var goalPart: Double { min(1, Double(total) / Double(Self.goal)) }

    static func make(log: [FocusLogEntry], now: Date, calendar: Calendar = .current) -> FocusWeek {
        let start = calendar.dateInterval(of: .weekOfYear, for: now)?.start ?? calendar.startOfDay(for: now)
        let todayKey = UnrotFormat.dayKey(now, calendar: calendar)
        var days: [Day] = []
        var keys: Set<String> = []
        for offset in 0..<7 {
            guard let date = calendar.date(byAdding: .day, value: offset, to: start) else { continue }
            let key = UnrotFormat.dayKey(date, calendar: calendar)
            keys.insert(key)
            let seconds = log.filter { $0.day == key }.reduce(0) { $0 + $1.focused }
            let symbols = AppLanguage.german ? ["S", "M", "D", "M", "D", "F", "S"] : ["S", "M", "T", "W", "T", "F", "S"]
            let letter = symbols[(calendar.component(.weekday, from: date) - 1) % 7]
            days.append(Day(key: key, letter: letter, seconds: seconds, today: key == todayKey))
        }
        let sessions = log.filter { keys.contains($0.day) }.sorted { $0.at > $1.at }
        return FocusWeek(total: sessions.reduce(0) { $0 + $1.focused }, days: days, sessions: sessions)
    }
}

/// A saved Focus: one tap starts it again. Named after what it was for.
struct FocusPreset: Codable, Equatable, Identifiable {
    var name: String
    var plan: FocusPlan
    var id: String { name.lowercased() }
}

enum FocusPresets {
    static func cleanName(_ raw: String) -> String {
        String(raw.split(whereSeparator: { $0.isNewline }).joined(separator: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines).prefix(80)).trimmingCharacters(in: .whitespaces)
    }

    static func available(_ raw: String, in list: [FocusPreset]) -> Bool {
        let candidate = cleanName(raw)
        return !candidate.isEmpty && !list.contains { $0.name.caseInsensitiveCompare(candidate) == .orderedSame }
    }

    static func name(for plan: FocusPlan) -> String { plan.intention ?? lang("Focus", de: "Fokus") }

    /// Adds one unless a preset of that name is there already (then nothing changes).
    static func saving(_ plan: FocusPlan, named customName: String? = nil, into list: [FocusPreset]) -> (list: [FocusPreset], added: Bool) {
        let label = cleanName(customName ?? name(for: plan))
        guard available(label, in: list) else { return (list, false) }
        return (list + [FocusPreset(name: label, plan: plan)], true)
    }

    static func removing(_ name: String, from list: [FocusPreset]) -> [FocusPreset] {
        list.filter { $0.name.caseInsensitiveCompare(name) != .orderedSame }
    }
}

/// Focus durations in words: "<1 m", "48 m", "1 h 12 m".
enum FocusText {
    static func short(seconds: Int) -> String {
        let s = max(0, seconds)
        if s < 60 { return lang("<1 m", de: "<1 Min.") }
        let h = s / 3600, m = (s % 3600) / 60
        return h > 0 ? lang("\(h) h \(m) m", de: "\(h) Std. \(m) Min.") : lang("\(m) m", de: "\(m) Min.")
    }

    /// "1:12" for the End card's focused stat.
    static func hoursMinutes(seconds: Int) -> String {
        let s = max(0, seconds)
        return String(format: "%d:%02d", s / 3600, (s % 3600) / 60)
    }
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
/// free and paid is decided in one place. Same numbers as Android's `PlusGate`
/// (design/unlure-plus-unlimited-2026-12-08/BUILD.md, "The free part").
///
/// Never sold: blocking adult content (every pane), Help now, Breathe, the hard moment, the
/// glass and today's tree, the streak, seeds, notes, the lock, guardian, quiet hours, and every
/// way of leaving Focus (Gentle, Firm and Locked: safety is never sold).
///
/// `plus` here means "nothing is locked": callers pass true while Plus is on AND whenever the
/// build has no shop (iPhone while `UnrotPlusStore.selling` is false), so such a build locks nothing.
enum PlusGate {
    /// Timed app rules a free account can keep (the adult filter is not counted). Android only:
    /// iPhone keeps one rule for the whole group of picked apps, so it has no count to limit.
    static let freeRules = 1
    /// Focus starts a free account gets each day.
    static let freeFocusStarts = 1
    /// The longest free Focus, in minutes (any exact length from 5 up to this).
    static let freeFocusMinutes = 60
    /// Saved focuses a free account can add.
    static let freeSavedFocuses = 0

    enum Feature { case moreRules, longHistory, weeklyRecap }

    /// Whether `feature` is open. `have` is how many the person already keeps (rules); it is
    /// ignored for features that are simply on or off.
    static func open(_ feature: Feature, plus: Bool, have: Int = 0) -> Bool {
        if plus { return true }
        switch feature {
        case .moreRules: return have < freeRules
        case .longHistory, .weeklyRecap: return false
        }
    }

    /// Why something is behind the key: each one has its own sheet title and line.
    enum Lock: String, Identifiable, CaseIterable {
        /// The day's free Focus was already started.
        case focusAgain
        /// A timed Focus longer than `freeFocusMinutes`.
        case focusLonger
        /// ∞ Open, or rounds.
        case focusOpen
        /// Closing all apps or My list (free closes the feeds).
        case focusCloses
        /// Saving a focus for one tap.
        case focusSave
        /// Forest's Month and All.
        case history
        /// Last week's recap, the Sunday report.
        case recap
        var id: String { rawValue }
    }

    /// A timed length is free up to `freeFocusMinutes`.
    static func lengthOpen(minutes: Int, plus: Bool) -> Bool { plus || minutes <= freeFocusMinutes }

    /// What the plan itself needs (length, ∞ / rounds, what closes), or nil when it is free.
    static func planLock(_ plan: FocusPlan, plus: Bool) -> Lock? {
        if plus { return nil }
        switch plan.kind {
        case .open, .rounds: return .focusOpen
        case .minutes: if !lengthOpen(minutes: plan.minutes, plus: false) { return .focusLonger }
        }
        return plan.closes == .feeds ? nil : .focusCloses
    }

    /// Why Start cannot start now, or nil. A saved focus (made while Plus was on) keeps working
    /// as it was saved: only the day's start count still applies to it.
    static func focusLock(_ plan: FocusPlan, startsToday: Int, plus: Bool, saved: Bool = false) -> Lock? {
        if plus { return nil }
        if startsToday >= freeFocusStarts { return .focusAgain }
        return saved ? nil : planLock(plan, plus: false)
    }

    /// Whether one more focus may be saved; `have` saved already. Plus keeps every explicitly saved preset.
    static func saveOpen(have: Int, plus: Bool) -> Bool { plus || have < freeSavedFocuses }

    /// Forest's range switch: 0 week (free), 1 month, 2 all.
    static func rangeOpen(_ range: Int, plus: Bool) -> Bool { range == 0 || open(.longHistory, plus: plus) }

    // MARK: The free week reminder on Today

    /// First shown this long after "Continue with Free".
    static let reminderFirst: TimeInterval = 3 * 86_400
    /// At most once in this long; closing it (or opening it) also hides it this long.
    static let reminderEvery: TimeInterval = 7 * 86_400
    /// Once it appears it stays for the rest of a day.
    static let reminderStays: TimeInterval = 86_400

    /// Whether Today shows "Your free week". `freeChosen` is when Free was picked (0: never),
    /// `shownAt` when the card last appeared, `closedAt` when it was last closed or opened.
    /// Never while the glass is cracked, never with Plus on (or no shop).
    static func reminderShows(now: TimeInterval, freeChosen: TimeInterval, shownAt: TimeInterval,
                              closedAt: TimeInterval, cracked: Bool, plus: Bool) -> Bool {
        guard !plus, !cracked, freeChosen > 0, now >= freeChosen + reminderFirst else { return false }
        if closedAt > 0 && now < closedAt + reminderEvery { return false }
        if shownAt > 0 && now >= shownAt + reminderStays && now < shownAt + reminderEvery { return false }
        return true
    }

    /// The new "appeared at" once the card shows at `now`: kept while it is the same showing.
    static func reminderShownAt(now: TimeInterval, shownAt: TimeInterval) -> TimeInterval {
        shownAt > 0 && now < shownAt + reminderStays ? shownAt : now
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
    /// The paywall's look: A table, B list, C journey (two pages), D try it first —
    /// E the hybrid (owner, 10 Dec 2026): A's own number, D's trial timeline, B's short list.
    /// F the hero (owner, 11 Dec): the tree as the picture, cards to swipe, two plans side by side.
    enum Design: String, CaseIterable { case a = "A", b = "B", c = "C", d = "D", e = "E", f = "F" }
    /// Which two plans, the first one picked: yearly + monthly, week first, month first, yearly + weekly.
    enum Plans: String, CaseIterable { case ym, wy, my, yw }
    /// What happens hours after "Continue with Free": nothing, a month free through the store, or a month of Plus with no card.
    enum Gift: String, CaseIterable { case none, store, nocard }

    var design: Design
    var plans: Plans
    var gift: Gift

    /// The local default, from an anonymous number made once per install and never sent anywhere:
    /// everyone sees F with yearly + weekly (owner, 11 Dec: the old designs were "real bad"); the
    /// gift is split evenly. Remote metadata can still pick any design for an A/B test.
    static func local(roll: UInt32) -> PaywallPlacement {
        PaywallPlacement(design: .f, plans: .yw, gift: Gift.allCases[Int(roll % UInt32(Gift.allCases.count))])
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

/// When the gift after "Continue with Basic" comes, and when a trial's one reminder is sent.
enum PlusGiftClock {
    /// The gift is due this long after Basic was picked.
    static let delay: TimeInterval = 3 * 3600
    /// A gift month, and the store gift's free month, in days.
    static let monthDays = 30
    /// A long trial's reminder goes out this many days before it ends.
    static let remindBefore = 2

    /// How many days before its end a trial of `days` is reminded: one day for a
    /// short trial (the 3-day introductory offer), `remindBefore` for longer ones.
    static func remindBeforeFor(_ days: Int) -> Int { days <= 3 ? 1 : remindBefore }

    /// `date`, unless it falls in the night (22:00–06:00): then 09:00 that morning.
    static func awake(_ date: Date, calendar: Calendar = .current) -> Date {
        let hour = calendar.component(.hour, from: date)
        guard hour >= 22 || hour < 6 else { return date }
        let morning = hour >= 22 ? calendar.date(byAdding: .day, value: 1, to: date) ?? date : date
        return calendar.date(bySettingHour: 9, minute: 0, second: 0, of: morning) ?? date
    }

    /// When the gift is due after Basic was picked at `chosen`.
    static func due(chosen: Date, calendar: Calendar = .current) -> Date {
        awake(chosen.addingTimeInterval(delay), calendar: calendar)
    }

    /// The reminder before a trial of `days` started at `start` ends (day 2 of 3,
    /// day 5 of 7, day 28 of 30); nil when the trial is too short to remind before it.
    static func trialReminder(start: Date, days: Int, calendar: Calendar = .current) -> Date? {
        let before = remindBeforeFor(days)
        guard days > before + 1, let at = calendar.date(byAdding: .day, value: days - before - 1, to: start) else { return nil }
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

/// The streak fire (design/unlure-streak-2026-12-07, BUILD.md): a fire fed by every clean day in a
/// row, beside the forest. It reads the same days as `TreeRuns` and never changes a tree: a slip
/// still dries that day's tree.
///
/// - Every 7th clean day of a run earns a rest day, held up to 2 (3 with Plus).
/// - A dry day with a rest day held uses it: the run keeps its count (it does not grow).
/// - A dry day with none held puts the fire out: the run starts again. Longest and total stay.
/// - Today counts at midnight; if today is already dry the fire shows what will happen.
/// The streak fire: clean days in a row (StreakFire.java on Android, the same rule). A slip is told
/// apart from the habit coming back: a lone slip, with no other in the `slipWindow` days before it,
/// is a zalla and restarts only that day (the run keeps its count); a second within the window, or
/// one the person called the habit, restarts the run at once. Hisn counts its nights with it too.
enum StreakFire {
    /// Days after a slip in which another slip counts as the habit, not a lone zalla.
    static let slipWindow = 30

    enum Tier: Int, CaseIterable, Comparable {
        case unlit, spark, flame, gold, blue, violet, crown
        static func < (a: Tier, b: Tier) -> Bool { a.rawValue < b.rawValue }
        /// The first day of the run that reaches this tier.
        var startDay: Int { [0, 1, 7, 30, 100, 200, 365][rawValue] }
        var name: String { [lang("Not lit", de: "Nicht entfacht"), lang("Spark", de: "Funke"), lang("Flame", de: "Flamme"), lang("Gold fire", de: "Goldfeuer"), lang("Blue fire", de: "Blaues Feuer"), lang("Violet fire", de: "Violettes Feuer"), lang("Crown", de: "Krone")][rawValue] }
        /// The colour alone, for short lines ("Flame · Gold in 7 days").
        var shortName: String { [lang("Not lit", de: "Nicht entfacht"), lang("Spark", de: "Funke"), lang("Flame", de: "Flamme"), lang("Gold", de: "Gold"), lang("Blue", de: "Blau"), lang("Violet", de: "Violett"), lang("Crown", de: "Krone")][rawValue] }
    }

    static func tier(_ run: Int) -> Tier {
        Tier.allCases.last { run >= $0.startDay } ?? .unlit
    }

    /// The next tier and the clean days to it; nil once crowned (then a ring comes every year).
    static func next(after run: Int) -> (tier: Tier, days: Int)? {
        Tier.allCases.first { $0.startDay > run }.map { ($0, $0.startDay - run) }
    }

    /// Clean days to the next ring once crowned: one every 365 days.
    static func daysToRing(_ run: Int) -> Int { 365 - run % 365 }

    /// Days that get a celebration: many early wins, then every 100 days and every year.
    static let celebrationDays = [1, 3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365]
    static func isCelebration(_ run: Int) -> Bool {
        celebrationDays.contains(run) || (run > 365 && (run % 100 == 0 || run % 365 == 0))
    }
    /// The next celebration after this run.
    static func nextCelebration(after run: Int) -> Int {
        var d = run + 1
        while !isCelebration(d) { d += 1 }
        return d
    }

    /// What a slip today does: nothing yet (clean), restarts the day (rest, a zalla), or the run (out).
    enum Today: String, Equatable { case clean, rest, out }

    struct Read: Equatable {
        /// Clean days in a row, ending yesterday (a zalla day keeps it, it does not add to it).
        var run = 0
        var longest = 0
        /// Clean days in all. Never goes down.
        var total = 0
        /// 1 while a slip today would be a zalla, else 0; and the most, 1.
        var restHeld = 0
        var restCap = 1
        /// Zalla days (drawn as rest days) and days the run restarted.
        var restDays: Set<Int> = []
        var outDays: Set<Int> = []
        var cleanDays: Set<Int> = []
        var today = 0
        var startDay = 0
        var todayWill: Today = .clean
        /// The run restarted before and is burning again, short of the longest.
        var comeback = false
        /// Days until a slip would be a zalla again; nil while it already would.
        var daysToRest: Int? = nil

        var tier: Tier { StreakFire.tier(run) }
        /// A gold ring for every full year in a row.
        var rings: Int { run / 365 }
        /// The count to show now: 0 at once when today restarted the run.
        var shown: Int { todayWill == .out ? 0 : run }
    }

    /// True when the slip on `day` is a lone zalla: no other slip in the `slipWindow` days before it.
    static func isZalla(_ day: Int, brokenDays: Set<Int>) -> Bool {
        !((day - slipWindow)..<day).contains { brokenDays.contains($0) }
    }

    static func read(startDay: Int, today: Int, brokenDays: Set<Int>, habitDays: Set<Int> = []) -> Read {
        var start = min(startDay, today)
        if today - start > 20_000 { start = today - 20_000 }
        let habit = habitDays.filter { $0 <= today }
        let broken = brokenDays.filter { $0 <= today }.union(habit)
        var r = Read(today: today, startDay: start)
        var wentOut = false
        for day in start..<max(start, today) {
            if !broken.contains(day) {
                r.run += 1
                r.total += 1
                r.cleanDays.insert(day)
                r.longest = max(r.longest, r.run)
            } else if !habit.contains(day) && isZalla(day, brokenDays: broken) {
                r.restDays.insert(day)
            } else {
                r.outDays.insert(day)
                if r.run > 0 { wentOut = true }
                r.run = 0
            }
        }
        if broken.contains(today) {
            r.todayWill = !habit.contains(today) && isZalla(today, brokenDays: broken) ? .rest : .out
        }
        let last = broken.contains(today) ? today : broken.filter { $0 < today }.max()
        if let last, today - last <= slipWindow { r.daysToRest = last + slipWindow + 1 - today }
        r.restHeld = r.daysToRest == nil ? 1 : 0
        r.comeback = wentOut && r.run > 0 && r.run < r.longest
        return r
    }
}

/// The streak fire's v2 pieces (BUILD-v2.md): when today counts, the quick look's lines, the
/// story card's words, the evening reminder and the fire at night. Pure, so they are tested.
extension StreakFire {
    /// When today counts: the end of the person's day (midnight, or the early hour they chose).
    static func dayEnds(after now: Date, dayEndHour: Int = 0, calendar: Calendar = .current) -> Date {
        let hour = max(0, min(TreeRuns.maxDayEndHour, dayEndHour))
        let start = calendar.startOfDay(for: now)
        let todayEnd = calendar.date(byAdding: .hour, value: hour, to: start) ?? start
        if now < todayEnd { return todayEnd }
        let next = calendar.date(byAdding: .day, value: 1, to: start) ?? start.addingTimeInterval(86400)
        return calendar.date(byAdding: .hour, value: hour, to: next) ?? next
    }

    /// The time left until `end`: "14 h" while there is a lot of it, then "2 h 30 m", "35 m".
    static func timeLeft(from now: Date, to end: Date) -> String {
        let minutes = max(0, Int((end.timeIntervalSince(now) / 60).rounded(.up)))
        let h = minutes / 60, m = minutes % 60
        if h >= 3 { return lang("\(h) h", de: "\(h) Std.") }
        if h == 0 { return lang("\(m) m", de: "\(m) Min.") }
        return m == 0 ? lang("\(h) h", de: "\(h) Std.") : lang("\(h) h \(m) m", de: "\(h) Std. \(m) Min.")
    }

    /// "Today counts at midnight" (or at the hour the person's day ends).
    static func countsAt(dayEndHour: Int) -> String {
        dayEndHour <= 0 ? lang("Today counts at midnight", de: "Heute zählt um Mitternacht") : lang("Today counts at \(String(format: "%02d:00", min(TreeRuns.maxDayEndHour, dayEndHour)))", de: "Heute zählt um \(String(format: "%02d:00", min(TreeRuns.maxDayEndHour, dayEndHour))) Uhr")
    }

    /// The quick look's line under the number: "Flame · Gold in 7 days"; once crowned, the next ring.
    static func tierLine(run: Int) -> String {
        guard run > 0 else { return lang("Light your fire", de: "Entfache dein Feuer") }
        let t = tier(run)
        if let n = next(after: run) { return lang("\(t.name) · \(n.tier.shortName) in \(n.days) \(n.days == 1 ? "day" : "days")", de: "\(t.name) · \(n.tier.shortName) in \(n.days) \(n.days == 1 ? "Tag" : "Tagen")") }
        let left = daysToRing(run)
        return lang("\(t.name) · next ring in \(left) \(left == 1 ? "day" : "days")", de: "\(t.name) · nächster Ring in \(left) \(left == 1 ? "Tag" : "Tagen")")
    }

    /// "23 days strong" (1: "1 day strong"). Only the number: never what is blocked.
    static func daysStrong(_ run: Int) -> String { run == 1 ? lang("1 day strong", de: "1 Tag durchgehalten") : lang("\(run) days strong", de: "\(run) Tage durchgehalten") }
    /// The words under the story card's number.
    static func storyWords(_ run: Int) -> String { run == 1 ? lang("day strong", de: "Tag durchgehalten") : lang("days strong", de: "Tage durchgehalten") }
    /// The plain text shared with the story card.
    static func shareText(_ run: Int) -> String { "\(daysStrong(run)). unlure.app" }

    /// The run carried from `day` to `target`: `today` decides the first day, the rest are clean.
    static func project(run: Int, day: Int, today: Today, to target: Int) -> (run: Int, today: Today) {
        guard target > day else { return (run, today) }
        let first: Int
        switch today {
        case .clean: first = run + 1
        case .rest: first = run
        case .out: first = 0
        }
        return (first + (target - day - 1), .clean)
    }

    // MARK: Evening reminder

    static let eveningHour = 21, eveningMinute = 30
    static let eveningPrefix = "unlure.fire.evening."

    struct Evening: Equatable {
        let id: String
        let date: DateComponents
        let body: String
    }

    /// Tonight's line with the number; later nights' lines without it (the app rewrites them each open).
    static func eveningBody(run: Int?) -> String {
        guard let run else { return lang("Keep your fire burning tonight.", de: "Halte dein Feuer heute Abend am Brennen.") }
        if run <= 0 { return lang("Light your fire tonight.", de: "Entfache heute Abend dein Feuer.") }
        return lang("\(run) \(run == 1 ? "day" : "days")! Keep your fire burning tonight.", de: "\(run) \(run == 1 ? "Tag" : "Tage")! Halte dein Feuer heute Abend am Brennen.")
    }

    /// One line a night at 21:30 for the next `days` nights. Not tonight once the app was opened
    /// after 21:00 (it is rescheduled on every open, so that open is this one).
    static func eveningPlan(now: Date, run: Int, days: Int = 7, calendar: Calendar = .current) -> [Evening] {
        let today = calendar.startOfDay(for: now)
        let openedLate = calendar.component(.hour, from: now) >= eveningHour
        var out: [Evening] = []
        for offset in 0..<days {
            if offset == 0 && openedLate { continue }
            guard let day = calendar.date(byAdding: .day, value: offset, to: today),
                  let at = calendar.date(bySettingHour: eveningHour, minute: eveningMinute, second: 0, of: day),
                  at > now else { continue }
            out.append(Evening(id: eveningPrefix + UnrotFormat.dayKey(day),
                               date: calendar.dateComponents([.year, .month, .day, .hour, .minute], from: at),
                               body: eveningBody(run: offset == 0 ? run : nil)))
        }
        return out
    }

    // MARK: Fire at night

    static let nightStartHour = 20

    /// The fire at night shows from 20:00 until the person's day ends.
    static func isNight(_ now: Date, dayEndHour: Int = 0, calendar: Calendar = .current) -> Bool {
        let parts = calendar.dateComponents([.hour, .minute], from: now)
        let minute = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
        return minute >= nightStartHour * 60 || minute < max(0, min(TreeRuns.maxDayEndHour, dayEndHour)) * 60
    }

    /// "Day 24 counts in": the day that ends at midnight is the run's next one.
    static func countsInLine(run: Int, today: Today) -> String {
        switch today {
        case .clean: return lang("Day \(run + 1) counts in", de: "Tag \(run + 1) zählt in")
        case .rest: return lang("Rest day in", de: "Ruhetag in")
        case .out: return lang("Goes out in", de: "Erlischt in")
        }
    }
}
