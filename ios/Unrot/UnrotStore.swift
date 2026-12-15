import Foundation
import SwiftUI

extension TreeRuns {
    /// The start of a day number's date (the inverse of `dayNumber`).
    static func date(ofDay day: Int, calendar: Calendar = .current) -> Date {
        let origin = calendar.startOfDay(for: calendar.date(from: DateComponents(year: 2020, month: 1, day: 1)) ?? Date(timeIntervalSince1970: 0))
        return calendar.date(byAdding: .day, value: day, to: origin) ?? origin
    }
}

/// Everything Unrot remembers about the person, on this iPhone only. Kept in
/// the App Group so the DeviceActivity monitor can add the day's feed time.
/// Nothing here leaves the phone; adult numbers never go on a share card.
@MainActor
final class UnrotStore: ObservableObject {
    struct Answers: Codable, Equatable {
        var name = ""
        /// What they want less of: "short", "feeds", "phone", "adult".
        var lessOf: [String] = []
        /// Their own usual feed time a day before Unrot, in minutes.
        var beforeMinutes = 0
        /// When it gets them: "morning", "work", "evening", "bed".
        var when: [String] = []
        /// How it leaves them: "tired", "behind", "low", "empty".
        var feel: [String] = []
        var reason = ""
        /// Instead ideas: "sleep", "read", "train", "friends", "study", "make", "outside", "family".
        var instead: [String] = []

        // Setup v3 (3 Dec), Android's questions. Every field below decodes as its default from data
        // saved before it existed (see the decoder below), so an old install keeps its answers.

        /// Android's goal keys as picked: "adult", "less", "evenings", "sleep". `lessOf` keeps the
        /// older meaning the rest of the app reads (see `lessOf(goals:)`).
        var goals: [String] = []
        /// "first", "few", "many", or "" when skipped.
        var tried = ""
        /// Android's hard moments as picked: "night", "morning", "bored", "stressed", "between".
        /// `when` keeps the reminder-slot keys ReminderPlan reads (see `reminderSlots(for:)`).
        var whenPicks: [String] = []
        /// Bed and wake time in minutes after midnight; `sleepSet` is false when the page was skipped.
        var bedMinutes = 23 * 60
        var wakeMinutes = 7 * 60
        var sleepSet = false
        /// The person's own word for how a long scroll leaves them (`feel` holds the picked keys:
        /// "tired", "guilty", "behind", "anxious", "numb", "lonely", "fine").
        var feelOwn = ""
        /// The person's own "instead" entries, comma separated.
        var insteadOwn = ""
        /// The one rule for the picked apps: "pause", "limit", "quiet", "closed", or "" when no app was picked.
        var firm = ""
        /// Quiet hours in minutes after midnight when `firm` is "quiet"; -1 otherwise.
        var quietStart = -1
        var quietEnd = -1

        /// The older "less of" keys for Android's goals: adult stays adult, endless feeds are
        /// "feeds" and "short", phone time is "phone", late nights are "night".
        static func lessOf(goals: [String]) -> [String] {
            var out: [String] = []
            for goal in goals {
                switch goal {
                case "adult": out.append("adult")
                case "less": out += ["feeds", "short"]
                case "evenings": out.append("phone")
                case "sleep": out.append("night")
                default: break
                }
            }
            return out
        }

        /// The reminder slots (ReminderPlan.slots) for Android's hard moments, in pick order, once each:
        /// late at night is "bed", the morning "morning", boredom and stress "evening", in-between "work".
        static func reminderSlots(for picks: [String]) -> [String] {
            let map = ["night": "bed", "morning": "morning", "bored": "evening", "stressed": "evening", "between": "work"]
            var out: [String] = []
            for pick in picks { if let slot = map[pick], !out.contains(slot) { out.append(slot) } }
            return out
        }
    }

    struct CheckIn: Codable, Equatable { var mood: Int; var pull: String }

    /// One note in the journal, on the day it was written for.
    struct Note: Codable, Equatable, Identifiable {
        var id = UUID()
        var text: String
        /// Local day key ("2026-11-23").
        var day: String
        var at: Date
    }

    @Published private(set) var onboarded: Bool
    @Published private(set) var startedAt: Date?
    @Published private(set) var answers: Answers
    @Published private(set) var crackedAt: TimeInterval
    @Published private(set) var sealedAt: TimeInterval
    @Published private(set) var sealedDay: String?
    @Published private(set) var brokenAt: TimeInterval
    @Published private(set) var seams: Int
    @Published private(set) var feed: [String: Int]
    @Published private(set) var checkIns: [String: CheckIn]
    /// Every note, newest first.
    @Published private(set) var journal: [Note]
    /// The words alone, newest first (Home and Breathe show the first).
    var notes: [String] { journal.map(\.text) }
    @Published private(set) var breaths: [String: Int]
    /// When each finished pause happened (newest last, at most 400), for "when the pull comes".
    @Published private(set) var pauseTimes: [TimeInterval]
    @Published private(set) var blockedTries: [String: Int]
    @Published private(set) var focusUntil: TimeInterval
    @Published private(set) var focusMinutes: Int
    /// The running session's length, for the ring.
    @Published private(set) var focusLength: Int
    /// Focus, unlimited: the running session's plan, start, end and breaks (nil for the quick
    /// 15-minute feed close from Instead and Help now, which keeps the old fields only).
    @Published private(set) var focusRun: FocusRun?
    /// Finished sessions, newest last (at most FocusLog.keep). On the phone only.
    @Published private(set) var focusLog: [FocusLogEntry]
    /// Saved Focus, one tap to start.
    @Published private(set) var focusPresets: [FocusPreset]
    /// The pick screen opens on the last choice.
    @Published private(set) var focusLastPlan: FocusPlan
    @Published private(set) var tourSeen: Bool
    /// The week key of the last recap the person opened or dismissed.
    @Published private(set) var recapSeen: String?
    /// Day key -> times the person walked away from a feed at the pause screen.
    @Published private(set) var walkAways: [String: Int]
    /// Every day the glass broke (from this version on; older breaks only through `brokenAt`).
    @Published private(set) var brokenDays: Set<String>
    /// The plant's water and its three parts (GlassGrowth). Recomputed on every change.
    @Published private(set) var water = GlassWater()

    private let defaults: UserDefaults

    enum Key {
        static let onboarded = "unrot.onboarded"
        static let started = "unrot.startedAt"
        static let answers = "unrot.answers"
        static let cracked = "unrot.glass.cracked"
        static let sealed = "unrot.glass.sealed"
        static let sealedDay = "unrot.glass.sealedDay"
        static let broken = "unrot.glass.broken"
        static let seams = "unrot.glass.seams"
        /// Written by the monitor: day key -> highest feed step reached.
        static let feed = "unrot.feed.days"
        static let checkIns = "unrot.checkins"
        /// Before the calendar: plain strings, carried into the journal once.
        static let notes = "unrot.notes"
        static let journal = "unrot.journal"
        static let breaths = "unrot.breaths"
        static let tries = "unrot.tries"
        static let focusUntil = "unrot.focus.until"
        static let focusMinutes = "unrot.focus.minutes"
        static let focusLength = "unrot.focus.length"
        static let focusRun = "unrot.focus.run"
        static let focusLog = "unrot.focus.log"
        static let focusPresets = "unrot.focus.presets"
        static let focusLastPlan = "unrot.focus.lastPlan"
        /// Day key -> Focus sessions started that day (PlusGate's one free start a day).
        static let focusStarts = "unrot.focus.starts"
        /// Written by the shield action: times "Back to focus" was tapped this session.
        static let focusPulls = "unrot.focus.pulls"
        /// Read by the shield (ShieldTextPolicy.focusCopy): what it is for, when it began, ∞ or not.
        static let focusFor = "unrot.focus.for"
        static let focusStart = "unrot.focus.start"
        static let focusOpen = "unrot.focus.open"
        static let tour = "unrot.tour"
        static let recapSeen = "unrot.recap.seen"
        static let pauseTimes = "unrot.pause.times"
        static let celebrated = "unrot.stage.celebrated"
        static let walkAways = "unrot.walkaways"
        static let brokenDays = "unrot.glass.brokenDays"
        static let waterLedger = "unrot.water.ledger"
        /// "day|kind" of the last act that gave water: kind is "walk" or "breath".
        static let lastAct = "unrot.water.lastAct"
        /// "day|count" of today's watering acts already shown on Today.
        static let seenActs = "unrot.water.seenActs"
        static let seenTrees = "unrot.water.seenTrees"
        /// The last person's day the morning moment looked at (a TreeRuns day number).
        static let treeSeenDay = "unrot.tree.seenDay"
        /// The streak fire's day moment: the day it last showed.
        static let fireSeenDay = "unrot.fire.seenDay"
        static let treeRings = "unrot.tree.rings"
        /// Day number -> kind of that day's tree.
        static let treeDayKinds = "unrot.tree.dayKinds"
        /// The person's own seed, for every new day.
        static let treeNextSeed = "unrot.tree.nextSeed"
        /// Day keys on which a crack (or an urge) was sealed with a breath.
        static let sealedDays = "unrot.tree.sealedDays"
        /// When the person last said "only an urge" (seconds since 1970).
        static let urgeAt = "unrot.tree.urgeAt"
        /// The hour the person's day ends, 0 to 4.
        static let dayEnd = "unrot.tree.dayEnd"
        static let eveningMode = "unrot.evening.mode"
        static let eveningAnswered = "unrot.evening.answered"
        /// "day|stage" of the last tree stage Today has shown (the stage-reached moment).
        static let stageSeen = "unrot.tree.stageSeen"
        /// "open", "due" or "shown": the fully-protected moment on Protect.
        static let fullyProtected = "unrot.protect.full"
        /// How many breaths Breathe runs: 3, 5 or 8, the last choice.
        static let breathRounds = "unrot.breathe.rounds"
        /// When the note to future you (`answers.reason`) was last written.
        static let noteAt = "unrot.note.at"
        /// The person's day the note was last replayed word by word.
        static let noteReplayDay = "unrot.note.replayDay"
        /// Instead key -> times the person finished one with Done.
        static let insteadDone = "unrot.instead.done"
    }

    /// Tests get a throwaway suite; the app the shared App Group.
    static func appGroup() -> UnrotStore {
        if NSClassFromString("XCTestCase") != nil {
            let name = "unrot.tests.\(UUID().uuidString)"
            return UnrotStore(defaults: UserDefaults(suiteName: name) ?? .standard)
        }
        return UnrotStore(defaults: UserDefaults(suiteName: Edition.appGroup) ?? .standard)
    }

    init(defaults: UserDefaults) {
        self.defaults = defaults
        onboarded = defaults.bool(forKey: Key.onboarded)
        let started = defaults.object(forKey: Key.started) as? Date
        startedAt = started
        answers = Self.decode(Answers.self, defaults.data(forKey: Key.answers)) ?? Answers()
        crackedAt = defaults.double(forKey: Key.cracked)
        sealedAt = defaults.double(forKey: Key.sealed)
        sealedDay = defaults.string(forKey: Key.sealedDay)
        brokenAt = defaults.double(forKey: Key.broken)
        seams = defaults.integer(forKey: Key.seams)
        feed = UnrotFormat.since(started, defaults.dictionary(forKey: Key.feed) as? [String: Int] ?? [:])
        checkIns = Self.decode([String: CheckIn].self, defaults.data(forKey: Key.checkIns)) ?? [:]
        var saved = Self.decode([Note].self, defaults.data(forKey: Key.journal)) ?? []
        if let old = defaults.stringArray(forKey: Key.notes), !old.isEmpty {
            let now = Date()
            saved += old.map { Note(text: $0, day: UnrotFormat.dayKey(now), at: now) }
            if let data = try? JSONEncoder().encode(saved) { defaults.set(data, forKey: Key.journal) }
            defaults.removeObject(forKey: Key.notes)
        }
        journal = saved
        breaths = defaults.dictionary(forKey: Key.breaths) as? [String: Int] ?? [:]
        pauseTimes = defaults.array(forKey: Key.pauseTimes) as? [TimeInterval] ?? []
        blockedTries = defaults.dictionary(forKey: Key.tries) as? [String: Int] ?? [:]
        focusUntil = defaults.double(forKey: Key.focusUntil)
        focusMinutes = defaults.integer(forKey: Key.focusMinutes)
        focusLength = defaults.integer(forKey: Key.focusLength)
        let savedRun = Self.decode(FocusRun.self, defaults.data(forKey: Key.focusRun))
        focusRun = savedRun
        focusLog = Self.decode([FocusLogEntry].self, defaults.data(forKey: Key.focusLog)) ?? []
        focusPresets = Self.decode([FocusPreset].self, defaults.data(forKey: Key.focusPresets)) ?? []
        focusLastPlan = Self.decode(FocusPlan.self, defaults.data(forKey: Key.focusLastPlan)) ?? FocusPlan()
        // The monitor zeroes `focusUntil` when the schedule ends; the run keeps its own end.
        tourSeen = defaults.bool(forKey: Key.tour)
        recapSeen = defaults.string(forKey: Key.recapSeen)
        walkAways = defaults.dictionary(forKey: Key.walkAways) as? [String: Int] ?? [:]
        brokenDays = Set(defaults.stringArray(forKey: Key.brokenDays) ?? [])
        // The monitor zeroes `focusUntil` when the schedule ends; the run keeps its own end.
        if let savedRun { focusUntil = savedRun.end }
        applyLaunchArguments()
        applyFocusLaunchArguments()
        refreshWater()
    }

    /// Re-reads what the monitor extension may have written while the app slept.
    func reload() {
        feed = UnrotFormat.since(startedAt, defaults.dictionary(forKey: Key.feed) as? [String: Int] ?? [:])
        refreshWater()
    }

    // MARK: - Water

    /// Acts on a day: finished breaths and walking away at the pause.
    func acts(on key: String) -> Int { (breaths[key] ?? 0) + (walkAways[key] ?? 0) }

    /// Every day the glass broke that the store knows of.
    var allBrokenDays: Set<String> {
        var days = brokenDays
        if brokenAt > 0 { days.insert(UnrotFormat.dayKey(Date(timeIntervalSince1970: brokenAt))) }
        return days
    }

    private var ledger: WaterLedger {
        Self.decode(WaterLedger.self, defaults.data(forKey: Key.waterLedger)) ?? WaterLedger()
    }

    /// Banks the finished days, adds today's acts live and keeps the highest total.
    func refreshWater(now: Date = Date()) {
        let todayKey = today(now)
        var banked = ledger
        if let startedAt {
            banked = GlassGrowth.settle(banked, startDay: UnrotFormat.dayKey(startedAt), today: todayKey,
                                        brokenDays: allBrokenDays, acts: { self.acts(on: $0) })
        }
        let time = GlassGrowth.timeWater(givenBack: givenBackMinutes, before: answers.beforeMinutes)
        let todayCount = startedAt == nil ? 0 : max(0, min(GlassGrowth.actsADay, acts(on: todayKey)))
        let total = GlassGrowth.total(time: time, clean: banked.clean, acts: banked.acts + todayCount * GlassGrowth.act,
                                      reachedBefore: banked.highest)
        banked.highest = total
        if banked != ledger { save(banked, Key.waterLedger) }
        let next = GlassWater(time: time, clean: banked.clean, cleanDays: banked.cleanDays,
                              acts: banked.acts + todayCount * GlassGrowth.act, actCount: banked.actCount + todayCount,
                              actsToday: todayCount, total: total)
        if next != water { water = next }
    }

    /// Each recorded day's water, for the dated path: time back (weighed), a clean finished
    /// day, and that day's acts. Only what the store still holds; the ledger keeps the rest.
    func dailyWater(now: Date = Date()) -> [String: Int] {
        guard let startedAt else { return [:] }
        let start = UnrotFormat.dayKey(startedAt), todayKey = today(now), broken = allBrokenDays
        var out: [String: Int] = [:]
        for (key, gain) in gains { out[key, default: 0] += GlassGrowth.timeWater(givenBack: gain, before: answers.beforeMinutes) }
        for key in Set(breaths.keys).union(walkAways.keys) where key >= start && key <= todayKey {
            out[key, default: 0] += GlassGrowth.actsWater(acts(on: key))
        }
        let cal = Calendar.current
        var day = UnrotFormat.date(fromKey: start, calendar: cal)
        var count = 0
        while let d = day, count < 400 {
            let key = UnrotFormat.dayKey(d, calendar: cal)
            if key >= todayKey { break }
            if !broken.contains(key) { out[key, default: 0] += GlassGrowth.cleanDay }
            day = cal.date(byAdding: .day, value: 1, to: d)
            count += 1
        }
        return out
    }

    /// The person walked away from a feed at the pause screen.
    func walkedAway(now: Date = Date()) {
        let key = today(now)
        let watered = acts(on: key) < GlassGrowth.actsADay
        walkAways[key, default: 0] += 1
        if walkAways.count > 400 { for old in walkAways.keys.sorted().prefix(walkAways.count - 400) { walkAways[old] = nil } }
        defaults.set(walkAways, forKey: Key.walkAways)
        if watered { defaults.set("\(key)|walk", forKey: Key.lastAct) }
        refreshWater(now: now)
    }

    enum WaterMoment: Equatable { case walked, breath, planted }

    /// A moment for Today, shown once: a tree planted out since the last look, or an act
    /// that added water. The first look ever never shows one.
    func waterMomentToShow(now: Date = Date()) -> WaterMoment? {
        let trees = water.jarTrees
        let seenTrees = defaults.object(forKey: Key.seenTrees) as? Int
        defaults.set(max(trees, seenTrees ?? trees), forKey: Key.seenTrees)
        let key = today(now)
        let seen = defaults.string(forKey: Key.seenActs)?.split(separator: "|").map(String.init)
        defaults.set("\(key)|\(water.actsToday)", forKey: Key.seenActs)
        if let seenTrees, trees > seenTrees { return .planted }
        guard let seen, seen.count == 2 else { return nil }
        let before = seen[0] == key ? Int(seen[1]) ?? 0 : 0
        guard water.actsToday > before else { return nil }
        let last = defaults.string(forKey: Key.lastAct)?.split(separator: "|").map(String.init)
        guard let last, last.count == 2, last[0] == key else { return nil }
        return last[1] == "walk" ? .walked : .breath
    }

    // MARK: - The tree (TreeRuns): a tree a day

    /// The hour the person's day ends: 0 midnight, up to 4 in the morning.
    var dayEndHour: Int { max(0, min(TreeRuns.maxDayEndHour, defaults.integer(forKey: Key.dayEnd))) }
    func setDayEndHour(_ hour: Int) {
        defaults.set(max(0, min(TreeRuns.maxDayEndHour, hour)), forKey: Key.dayEnd)
        objectWillChange.send()
    }

    #if DEBUG
    /// Screenshots: `-unrot-hour 13` draws today as if it were a quarter past one.
    static let debugHour: Int? = {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unrot-hour"), args.indices.contains(i + 1), let h = Int(args[i + 1]) else { return nil }
        return max(0, min(23, h))
    }()
    #endif

    /// The minute of the clock day (0 to 1439).
    func clockMinute(_ now: Date = Date()) -> Int {
        #if DEBUG
        if let hour = Self.debugHour { return hour * 60 + 15 }
        #endif
        let parts = Calendar.current.dateComponents([.hour, .minute], from: now)
        return (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
    }

    /// The person's own day (a TreeRuns day number): before their day ends it is still yesterday.
    func treeDay(_ now: Date = Date()) -> Int {
        TreeRuns.dayOf(calendarDay: TreeRuns.dayNumber(now), minute: clockMinute(now), dayEndHour: dayEndHour)
    }

    /// The person's own day as a day key ("2026-11-28").
    func treeDayKey(_ now: Date = Date()) -> String { UnrotFormat.dayKey(TreeRuns.date(ofDay: treeDay(now))) }

    /// Today's stage by the clock: 0 seed, 1 sprout, 2 sapling, 3 young tree, 4 full tree.
    func treeStage(_ now: Date = Date()) -> Int { TreeRuns.stageAt(minute: clockMinute(now), dayEndHour: dayEndHour) }

    /// How far the tree is through its current stage (0 to 1), so it can grow a little every minute.
    func treeStagePart(_ now: Date = Date()) -> Double {
        let minute = clockMinute(now)
        guard minute >= dayEndHour * 60 else { return 0 }
        let stage = TreeRuns.stageAt(minute: minute, dayEndHour: dayEndHour)
        let start = TreeRuns.stageHour(stage) * 60
        let end = stage < TreeRuns.lastStage ? TreeRuns.stageHour(stage + 1) * 60 : 24 * 60
        return max(0, min(1, Double(minute - start) / Double(max(1, end - start))))
    }

    /// Minutes until the person's day ends and today's tree is planted.
    func minutesToDayEnd(_ now: Date = Date()) -> Int {
        let minute = clockMinute(now), end = dayEndHour * 60
        return minute < end ? end - minute : 24 * 60 - minute + end
    }

    /// The forest and today's tree, from the first day, the days the glass broke, the days a
    /// crack was sealed and the kinds the person chose.
    func forest(now: Date = Date()) -> TreeRuns.Forest {
        let today = treeDay(now)
        let start = startedAt.map { TreeRuns.dayNumber($0) } ?? today
        return TreeRuns.read(startDay: start, today: today, brokenDays: Self.dayNumbers(allBrokenDays),
                             sealedDays: Self.dayNumbers(sealedDays), chosen: dayKinds, todayChoice: mySeed)
    }

    /// The streak fire (StreakFire, design/unlure-streak-2026-12-07): the same days as the forest.
    func streakFire(now: Date = Date()) -> StreakFire.Read {
        let today = treeDay(now)
        let start = startedAt.map { TreeRuns.dayNumber($0) } ?? today
        return StreakFire.read(startDay: start, today: today, brokenDays: Self.dayNumbers(allBrokenDays))
    }

    /// The fire's moment for the first look of a day: the run grew, a lone slip restarted only the
    /// day (a zalla), or a second slip restarted the run. Once a day; nothing on the first look ever.
    func fireMomentToShow(now: Date = Date()) -> FireMoment? {
        let f = streakFire(now: now)
        let seen = defaults.object(forKey: Key.fireSeenDay) as? Int
        defaults.set(f.today, forKey: Key.fireSeenDay)
        // The first look ever stores quietly, as the trees do.
        guard let seen, seen < f.today else { return nil }
        return Self.fireMoment(f)
    }

    /// What last night did to the fire, whether or not it was seen.
    static func fireMoment(_ f: StreakFire.Read) -> FireMoment? {
        let yesterday = f.today - 1
        guard yesterday >= f.startDay else { return nil }
        if f.restDays.contains(yesterday) { return .rest(run: f.run, held: f.daysToRest ?? 0) }
        if f.outDays.contains(yesterday) { return .out(longest: f.longest, total: f.total) }
        if f.cleanDays.contains(yesterday) { return .day(run: f.run, comeback: f.comeback, longest: f.longest) }
        return nil
    }

    enum FireMoment: Equatable, Identifiable {
        /// Yesterday was clean: the run grew to `run`.
        case day(run: Int, comeback: Bool, longest: Int)
        /// Yesterday slipped and a rest day kept the run.
        case rest(run: Int, held: Int)
        /// Yesterday slipped with no rest day held: the fire went out.
        case out(longest: Int, total: Int)
        var id: String {
            switch self {
            case .day(let run, _, _): return "day\(run)"
            case .rest: return "rest"
            case .out: return "out"
            }
        }
    }

    private static func dayNumbers(_ keys: Set<String>) -> Set<Int> {
        Set(keys.compactMap { UnrotFormat.date(fromKey: $0).map { TreeRuns.dayNumber($0) } })
    }

    // MARK: Seeds

    /// Day number -> the kind that day's tree took, kept the first time a day is seen.
    private var dayKinds: [Int: String] {
        let saved = defaults.dictionary(forKey: Key.treeDayKinds) as? [String: String] ?? [:]
        return Dictionary(uniqueKeysWithValues: saved.compactMap { k, v in Int(k).map { ($0, v) } })
    }

    private func saveDayKind(_ kind: String, day: Int) {
        var saved = defaults.dictionary(forKey: Key.treeDayKinds) as? [String: String] ?? [:]
        saved[String(day)] = kind
        if saved.count > 800 { for old in saved.keys.compactMap(Int.init).sorted().prefix(saved.count - 800) { saved[String(old)] = nil } }
        defaults.set(saved, forKey: Key.treeDayKinds)
    }

    /// The person's own seed: every new day starts with it (a willow comes first after a dry day).
    var mySeed: String? { defaults.string(forKey: Key.treeNextSeed) }

    /// Whether today's tree is still a seed, so its kind may still be changed.
    func canChangeCurrentSeed(now: Date = Date()) -> Bool {
        let f = forest(now: now)
        return treeStage(now) == 0 && !f.todayDry && f.yesterday?.dry != true
    }

    /// The kind tomorrow's seed will be.
    func tomorrowKind(now: Date = Date()) -> String {
        let f = forest(now: now)
        if f.todayDry { return TreeRuns.willow }
        return mySeed ?? TreeRuns.kind(f.planted + 1)
    }

    /// Picks an open seed as the person's own: for today too while it is still a seed.
    func chooseSeed(_ kind: String, now: Date = Date()) {
        guard TreeRuns.seedOpen(kind, givenBack: givenBackMinutes) else { return }
        if canChangeCurrentSeed(now: now) { saveDayKind(kind, day: treeDay(now)) }
        defaults.set(kind, forKey: Key.treeNextSeed)
        objectWillChange.send()
    }

    /// The first run's pick: no tree has grown yet, so it is today's kind and the person's own seed.
    func chooseFirstSeed(_ kind: String, now: Date = Date()) {
        guard TreeRuns.seedOpen(kind, givenBack: 0) else { return }
        saveDayKind(kind, day: treeDay(now))
        defaults.set(kind, forKey: Key.treeNextSeed)
        objectWillChange.send()
    }

    /// Keeps today's kind for good the first time the day is seen. Called on refresh, never while drawing.
    func settleSeeds(now: Date = Date()) {
        let f = forest(now: now)
        guard dayKinds[f.today] == nil else { return }
        saveDayKind(f.todayKind, day: f.today)
    }

    // MARK: Sealed days

    /// Every day a crack (or an urge) was sealed with a breath.
    private(set) var sealedDays: Set<String> {
        get { Set(defaults.stringArray(forKey: Key.sealedDays) ?? []) }
        set { defaults.set(Array(Array(newValue).sorted().suffix(800)), forKey: Key.sealedDays) }
    }

    /// The person said it was only an urge: a breath soon after seals today with gold.
    func noteUrge(now: Date = Date()) {
        defaults.set(now.timeIntervalSince1970, forKey: Key.urgeAt)
    }

    // MARK: Gold rings

    /// Day key -> true while the shield was closed every time Unrot looked that day; false once
    /// it was seen open. A day never goes back from open to closed.
    private var ringRecord: [String: Bool] { defaults.dictionary(forKey: Key.treeRings) as? [String: Bool] ?? [:] }

    /// Records what the shield looked like just now.
    func noteShield(closed: Bool, now: Date = Date()) {
        var record = ringRecord
        let key = today(now)
        if record[key] == false || record[key] == closed { return }
        record[key] = closed
        if record.count > 400 { for old in record.keys.sorted().prefix(record.count - 400) { record[old] = nil } }
        defaults.set(record, forKey: Key.treeRings)
        objectWillChange.send()
    }

    /// Where the three adult switches stand for the fully-protected moment: "open" while one is
    /// off, "due" when they all came on since, "shown" once Protect has played it. The first
    /// look ever stores quietly, so someone already protected is not shown it out of nowhere.
    func noteAdultProtection(allOn: Bool) {
        let state = defaults.string(forKey: Key.fullyProtected)
        let next: String
        if !allOn { next = "open" } else if state == "open" { next = "due" } else if state == nil { next = "shown" } else { return }
        guard next != state else { return }
        defaults.set(next, forKey: Key.fullyProtected)
        objectWillChange.send()
    }

    /// Protect should play the fully-protected moment now (once, until a switch goes off again).
    var fullyProtectedMomentDue: Bool { defaults.string(forKey: Key.fullyProtected) == "due" }

    func markFullyProtectedShown() {
        guard defaults.string(forKey: Key.fullyProtected) != "shown" else { return }
        defaults.set("shown", forKey: Key.fullyProtected)
    }

    /// The stage today's tree just reached, once per stage per day: the clock passed 9, 11, 1 or 6
    /// since the last look on this day. The first look ever stores quietly; a seed, a dry tree and
    /// the late night before the day ends never celebrate.
    func stageMomentToShow(now: Date = Date()) -> Int? {
        let stage = treeStage(now), key = treeDayKey(now)
        let saved = defaults.string(forKey: Key.stageSeen)?.split(separator: "|")
        guard saved.map({ $0.count == 2 && String($0[0]) == key && (Int($0[1]) ?? 0) >= stage }) != true else { return nil }
        defaults.set("\(key)|\(stage)", forKey: Key.stageSeen)
        guard saved != nil, stage > 0, !forest(now: now).todayDry, clockMinute(now) >= dayEndHour * 60 else { return nil }
        return stage
    }

    /// Whether today is so far a gold-ring day.
    func ringToday(now: Date = Date()) -> Bool { ringRecord[today(now)] == true }

    /// Gold-ring days in all.
    func rings() -> Int { ringRecord.values.filter { $0 }.count }

    // MARK: The evening question

    /// 0 off (the default), 1 every day, 2 once a week (Sunday).
    var eveningMode: Int { defaults.integer(forKey: Key.eveningMode) }
    func setEveningMode(_ mode: Int) {
        defaults.set(max(0, min(2, mode)), forKey: Key.eveningMode)
        objectWillChange.send()
    }

    /// Whether to ask "How was today?" now: only if switched on, in the evening (or the late
    /// night before the person's day ends), not yet answered today, and not on a day the tree
    /// already dried. No answer counts as clean.
    func eveningDue(now: Date = Date(), calendar: Calendar = .current) -> Bool {
        let mode = eveningMode
        let minute = clockMinute(now)
        guard mode > 0, minute >= 20 * 60 || minute < dayEndHour * 60 else { return false }
        if mode == 2, calendar.component(.weekday, from: TreeRuns.date(ofDay: treeDay(now), calendar: calendar)) != 1 { return false }
        let key = treeDayKey(now)
        return defaults.string(forKey: Key.eveningAnswered) != key && !allBrokenDays.contains(key)
    }

    func answerEvening(now: Date = Date()) {
        defaults.set(treeDayKey(now), forKey: Key.eveningAnswered)
        objectWillChange.send()
    }

    /// Notes written for one day's tree, newest first.
    func notes(treeDay day: Int) -> [Note] {
        let key = UnrotFormat.dayKey(TreeRuns.date(ofDay: day))
        return journal.filter { $0.day == key }
    }

    /// The newest note from a finished clean day, for Help now; nil when there is none.
    func goodDayNote(now: Date = Date()) -> Note? {
        let todayKey = treeDayKey(now), broken = allBrokenDays
        return journal.first { $0.day < todayKey && !broken.contains($0.day) }
    }

    /// How full today is, 0 to 1: time taken back against the person's own usual day, and acts.
    func fullnessToday(now: Date = Date()) -> Double {
        let key = today(now)
        return TreeRuns.fullness(givenBack: gains[key] ?? 0, before: answers.beforeMinutes, acts: acts(on: key))
    }

    enum TreeMoment: Equatable, Identifiable {
        /// Today's tree dried. `planted` clean trees are untouched; `dry` dry trees in all, today's too.
        case dried(planted: Int, dry: Int)
        /// The morning after a dry day: a willow seed, the tree of coming back.
        case willow(planted: Int)
        /// Yesterday was clean: its tree is planted in the forest.
        case planted(kind: String, planted: Int, inARow: Int, great: Bool)
        var id: String {
            switch self {
            case .dried: return "dried"
            case .willow: return "willow"
            case .planted: return "planted"
            }
        }
    }

    /// What just happened to the tree, for the screen shown right after the person said so.
    func driedMoment(now: Date = Date()) -> TreeMoment {
        let f = forest(now: now)
        return .dried(planted: f.planted, dry: f.dryTrees + (f.todayDry ? 1 : 0))
    }

    /// The morning moment for Today, once a day: yesterday's tree planted, or after a dry day
    /// the willow seed. The first look ever stores quietly and shows nothing.
    func treeMomentToShow(now: Date = Date()) -> TreeMoment? {
        let f = forest(now: now)
        let seen = defaults.object(forKey: Key.treeSeenDay) as? Int
        defaults.set(f.today, forKey: Key.treeSeenDay)
        guard let seen, seen < f.today else { return nil }
        return morningMoment(f)
    }

    /// The morning moment for a forest, whether or not it was seen.
    func morningMoment(_ f: TreeRuns.Forest) -> TreeMoment? {
        guard let y = f.yesterday else { return nil }
        if y.dry { return .willow(planted: f.planted) }
        return .planted(kind: y.kind, planted: f.planted, inARow: f.inARow, great: y.great)
    }

    // MARK: - Derived

    /// The person's own day ("2026-11-28"): acts, breaths, check-ins, cracks and the sealed day all
    /// count on it, so a breath at 1 am before their day ends belongs to the same day as its tree.
    func today(_ now: Date = Date()) -> String { treeDayKey(now) }

    /// The calendar day Screen Time counts feed time on (its schedule runs midnight to midnight).
    func feedDay(_ now: Date = Date()) -> String { UnrotFormat.dayKey(now) }

    func day(_ now: Date = Date()) -> Int {
        startedAt.map { UnrotFormat.dayNumber(start: $0, now: now) } ?? 1
    }

    var gains: [String: Int] {
        guard let startedAt else { return [:] }
        return GivenBack.gains(beforeMinutes: answers.beforeMinutes, measured: feed,
                               startDay: UnrotFormat.dayKey(startedAt), today: feedDay())
    }

    var givenBackMinutes: Int { GivenBack.total(gains) }

    func yesterdayGain(_ now: Date = Date()) -> Int? {
        guard let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: now) else { return nil }
        return gains[UnrotFormat.dayKey(yesterday)]
    }

    func glass(now: Date = Date()) -> GlassState {
        GlassState.at(now: now.timeIntervalSince1970, crackedAt: crackedAt, sealedAt: sealedAt,
                      brokenAt: brokenAt, sealedDay: sealedDay, today: today(now))
    }

    func breathsToday(_ now: Date = Date()) -> Int { breaths[today(now)] ?? 0 }
    func triesThisWeek(_ now: Date = Date()) -> Int {
        UnrotFormat.lastDays(7, now: now).reduce(0) { $0 + (blockedTries[UnrotFormat.dayKey($1)] ?? 0) }
    }
    var checkedInToday: CheckIn? { checkIns[today()] }
    /// Every finished breath with Unlure, on any day.
    var breathsEver: Int { breaths.values.reduce(0, +) }
    var focusActive: Bool { focusUntil > Date().timeIntervalSince1970 }

    // MARK: - Changes

    func finishOnboarding(_ next: Answers, now: Date = Date()) {
        noteWritten(old: answers.reason, new: next.reason, now: now)
        answers = next
        save(next, Key.answers)
        startedAt = startedAt ?? now
        defaults.set(startedAt, forKey: Key.started)
        onboarded = true
        defaults.set(true, forKey: Key.onboarded)
        refreshWater(now: now)
    }

    func update(_ change: (inout Answers) -> Void) {
        var next = answers
        change(&next)
        noteWritten(old: answers.reason, new: next.reason, now: Date())
        answers = next
        save(next, Key.answers)
        refreshWater()
    }

    /// Adult content tried and stopped: the glass cracks.
    func crack(now: Date = Date()) {
        crackedAt = now.timeIntervalSince1970
        defaults.set(crackedAt, forKey: Key.cracked)
        let key = today(now)
        blockedTries[key, default: 0] += 1
        defaults.set(blockedTries, forKey: Key.tries)
    }

    /// Adult content got through: the glass breaks. Time given back is kept.
    func breakGlass(now: Date = Date()) {
        brokenAt = now.timeIntervalSince1970
        defaults.set(brokenAt, forKey: Key.broken)
        // The person's own day: a slip at 1 am before their day ends belongs to the day before.
        brokenDays.insert(treeDayKey(now))
        defaults.set(Array(brokenDays).sorted(), forKey: Key.brokenDays)
        refreshWater(now: now)
    }

    /// A finished Breathe: counts the pause and seals a fresh crack with gold, or an urge the
    /// person just told of (today's tree gets a gold band). Returns true when it sealed one.
    @discardableResult
    func finishedBreath(now: Date = Date()) -> Bool {
        let key = today(now)
        if acts(on: key) < GlassGrowth.actsADay { defaults.set("\(key)|breath", forKey: Key.lastAct) }
        breaths[key, default: 0] += 1
        defaults.set(breaths, forKey: Key.breaths)
        pauseTimes = Array((pauseTimes + [now.timeIntervalSince1970]).suffix(400))
        defaults.set(pauseTimes, forKey: Key.pauseTimes)
        PauseStore.record(now: now)
        refreshWater(now: now)
        let t = now.timeIntervalSince1970
        let urgeAt = defaults.double(forKey: Key.urgeAt)
        guard GlassState.breathSeals(now: t, crackedAt: crackedAt, sealedAt: sealedAt) else {
            guard urgeAt > 0, t >= urgeAt, t - urgeAt < GlassState.sealWindow else { return false }
            defaults.removeObject(forKey: Key.urgeAt)
            sealedDays.insert(treeDayKey(now))
            objectWillChange.send()
            return true
        }
        defaults.removeObject(forKey: Key.urgeAt)
        sealedDays.insert(treeDayKey(now))
        sealedAt = t
        sealedDay = key
        seams += 1
        defaults.set(sealedAt, forKey: Key.sealed)
        defaults.set(key, forKey: Key.sealedDay)
        defaults.set(seams, forKey: Key.seams)
        return true
    }

    func checkIn(mood: Int, pull: String, now: Date = Date()) {
        checkIns[today(now)] = CheckIn(mood: mood, pull: pull)
        save(checkIns, Key.checkIns)
    }

    /// Adds a note for a day (today by default). Never for a day still to come.
    func addNote(_ text: String, on day: Date = Date(), now: Date = Date()) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = UnrotFormat.dayKey(day)
        guard !trimmed.isEmpty, key <= UnrotFormat.dayKey(now) else { return }
        journal = (journal + [Note(text: trimmed, day: key, at: now)])
            .sorted { NotesCalendar.newestFirst(($0.day, $0.at), ($1.day, $1.at)) }
        save(journal, Key.journal)
    }

    /// Changes a note's words; an emptied note is removed.
    func editNote(id: UUID, text: String) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let i = journal.firstIndex(where: { $0.id == id }) else { return }
        if trimmed.isEmpty { journal.remove(at: i) } else { journal[i].text = trimmed }
        save(journal, Key.journal)
    }

    func removeNote(id: UUID) {
        journal.removeAll { $0.id == id }
        save(journal, Key.journal)
    }

    func notes(on day: Date) -> [Note] {
        let key = UnrotFormat.dayKey(day)
        return journal.filter { $0.day == key }
    }

    var noteDays: Set<String> { Set(journal.map(\.day)) }

    /// One day as the day page shows it.
    func summary(for day: Date, now: Date = Date()) -> DaySummary {
        let key = UnrotFormat.dayKey(day)
        let pauses = (breaths[key] ?? 0)
        return DaySummary.make(key: key, today: today(now), startDay: startedAt.map { UnrotFormat.dayKey($0) },
                               before: answers.beforeMinutes, feed: feed, gains: gains,
                               mood: checkIns[key].map { ($0.mood, $0.pull) }, pauses: pauses,
                               tries: blockedTries[key] ?? 0, notes: notes(on: day).map(\.text))
    }

    func startedFocus(until: Date, minutes: Int) {
        focusUntil = until.timeIntervalSince1970
        focusMinutes += minutes
        focusLength = minutes
        defaults.set(focusLength, forKey: Key.focusLength)
        defaults.set(focusUntil, forKey: Key.focusUntil)
        defaults.set(focusMinutes, forKey: Key.focusMinutes)
    }

    func endedFocus(now: Date = Date()) {
        // Minutes not used are not counted.
        let left = max(0, Int((focusUntil - now.timeIntervalSince1970) / 60))
        focusMinutes = max(0, focusMinutes - left)
        focusUntil = 0
        defaults.set(focusUntil, forKey: Key.focusUntil)
        defaults.set(focusMinutes, forKey: Key.focusMinutes)
    }

    // MARK: - Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md)

    /// A session began (Screen Time already closed the apps). `focusUntil` keeps meaning "closed
    /// until", so Today, Protect, the widget and Safari's link go on working unchanged.
    func startedFocus(run: FocusRun) {
        focusRun = run
        focusLastPlan = run.plan
        save(run, Key.focusRun)
        save(run.plan, Key.focusLastPlan)
        defaults.set(0, forKey: Key.focusPulls)
        defaults.set(run.plan.intention, forKey: Key.focusFor)
        defaults.set(run.start, forKey: Key.focusStart)
        defaults.set(run.plan.kind != .minutes, forKey: Key.focusOpen)
        focusMinutes += Int(run.plan.span / 60)
        mirror(run)
        noteFocusStart(at: Date(timeIntervalSince1970: run.start))
    }

    /// Focus sessions started on `now`'s day (the quick feed close from Help now is not counted).
    func focusStartsToday(now: Date = Date()) -> Int {
        (defaults.dictionary(forKey: Key.focusStarts) as? [String: Int])?[UnrotFormat.dayKey(now)] ?? 0
    }

    private func noteFocusStart(at date: Date) {
        let today = UnrotFormat.dayKey(date)
        var starts = (defaults.dictionary(forKey: Key.focusStarts) as? [String: Int]) ?? [:]
        // Only today matters: older days are dropped.
        starts = starts.filter { $0.key == today }
        starts[today, default: 0] += 1
        defaults.set(starts, forKey: Key.focusStarts)
        objectWillChange.send()
    }

    /// Breaks, "+5 m", "Still here?" and the emergency wait change the run.
    func changedFocus(_ run: FocusRun) {
        let before = focusRun?.end ?? run.end
        focusRun = run
        save(run, Key.focusRun)
        focusMinutes = max(0, focusMinutes + Int((run.end - before) / 60))
        mirror(run)
    }

    /// The "Back to focus" taps the shield counted this session.
    var focusPulls: Int { defaults.integer(forKey: Key.focusPulls) }

    /// Ends the running session and logs it. Nil when no session ran.
    @discardableResult
    func finishFocus(ending: FocusLogEntry.Ending, now: Date = Date()) -> FocusLogEntry? {
        guard let run = focusRun else { return nil }
        let t = now.timeIntervalSince1970
        let entry = FocusLogEntry.make(run: run, now: t, pulls: focusPulls, ending: ending)
        focusLog = FocusLog.appending(entry, to: focusLog)
        save(focusLog, Key.focusLog)
        focusRun = nil
        defaults.removeObject(forKey: Key.focusRun)
        for key in [Key.focusFor, Key.focusStart, Key.focusOpen] { defaults.removeObject(forKey: key) }
        endedFocus(now: now)
        return entry
    }

    /// The End card's note and felt answer.
    func noteFocus(at: TimeInterval, note: String? = nil, felt: String? = nil) {
        focusLog = FocusLog.updating(focusLog, at: at, note: note, felt: felt)
        save(focusLog, Key.focusLog)
    }

    /// "Save as Study": false when one of that name is there already.
    @discardableResult
    func saveFocusPreset(_ plan: FocusPlan, named name: String) -> Bool {
        let result = FocusPresets.saving(plan, named: name, into: focusPresets)
        guard result.added else { return false }
        focusPresets = result.list
        save(focusPresets, Key.focusPresets)
        return true
    }

    func removeFocusPreset(_ name: String) {
        focusPresets = FocusPresets.removing(name, from: focusPresets)
        save(focusPresets, Key.focusPresets)
    }

    func focusWeek(now: Date = Date()) -> FocusWeek { FocusWeek.make(log: focusLog, now: now) }

    /// The last session, for "Last time: 48 m, quieter".
    var lastFocus: FocusLogEntry? { focusLog.last }

    private func mirror(_ run: FocusRun) {
        focusUntil = run.end
        focusLength = max(1, Int((run.end - run.start) / 60))
        defaults.set(focusUntil, forKey: Key.focusUntil)
        defaults.set(focusLength, forKey: Key.focusLength)
        defaults.set(focusMinutes, forKey: Key.focusMinutes)
    }

    /// Screenshots: `-unrot-focus pick|pickLong|breath|run|runOpen|runRounds|runLocked|break|firm|emergency|still|end|week`.
    /// A week of sessions and two presets; the run screens a session 48 minutes in with two pulls held.
    private func applyFocusLaunchArguments() {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unrot-focus"), args.indices.contains(i + 1) else { return }
        let screen = args[i + 1]
        let now = Date()
        let cal = Calendar.current
        let weekStart = cal.dateInterval(of: .weekOfYear, for: now)?.start ?? cal.startOfDay(for: now)
        func day(_ offset: Int, _ hour: Int) -> Date {
            (cal.date(byAdding: .day, value: offset, to: weekStart) ?? now).addingTimeInterval(Double(hour * 3600))
        }
        let samples: [(Int, String, Int, String, String, String)] = [
            (0, lang("Work", de: "Arbeit"), 6_000, lang("4 × 25 · Gentle", de: "4 × 25 · Sanft"), lang("Chapter 3 draft", de: "Entwurf Kapitel 3"), "gentle"),
            (1, lang("Read", de: "Lesen"), 2_700, lang("50 m · Gentle", de: "50 Min. · Sanft"), "", "gentle"),
            (2, lang("Family", de: "Familie"), 5_400, lang("90 m · Locked", de: "90 Min. · Gesperrt"), "", "locked"),
            (3, lang("Study", de: "Lernen"), 4_320, lang("∞ · Firm", de: "∞ · Fest"), lang("Read 40 pages", de: "40 Seiten lesen"), "firm"),
            (4, lang("Workout", de: "Sport"), 1_800, lang("25 m · Gentle", de: "25 Min. · Sanft"), "", "gentle"),
        ]
        focusLog = samples.enumerated().map { index, sample in
            let (offset, intention, focused, kind, note, strength) = sample
            // Days still ahead this week move into today, earlier in the day.
            var at = day(offset, 20)
            if at >= now { at = max(cal.startOfDay(for: now).addingTimeInterval(60), now.addingTimeInterval(-Double((samples.count - index) * 1800))) }
            return FocusLogEntry(at: at.timeIntervalSince1970, day: UnrotFormat.dayKey(at), intention: intention, focused: focused,
                                 kind: kind, strength: strength, note: note, felt: nil, pulls: 1, ending: .complete,
                                 marks: focused / FocusPlan.beadLength, rounds: kind.hasPrefix("4 ×"))
        }
        focusPresets = [FocusPreset(name: lang("Study", de: "Lernen"), plan: FocusPlan(kind: .open, strength: .firm, closes: .all, intention: lang("Study", de: "Lernen"))),
                        FocusPreset(name: lang("Work", de: "Arbeit"), plan: FocusPlan(kind: .rounds, strength: .gentle, closes: .feeds, intention: lang("Work", de: "Arbeit")))]
        focusLastPlan = FocusPlan(kind: .open, strength: .gentle, closes: .feeds, intention: lang("Study", de: "Lernen"))
        // `pickLong`: the pick screen on 90 minutes (with `-unrot-plus-locks`, past the free hour).
        if screen == "pickLong" { focusLastPlan = FocusPlan(kind: .minutes, minutes: 90, intention: lang("Study", de: "Lernen")) }
        focusRun = nil
        let t = now.timeIntervalSince1970
        var plan: FocusPlan?
        switch screen {
        case "run", "firm", "end": plan = FocusPlan(kind: .minutes, minutes: 90, strength: screen == "firm" ? .firm : .gentle, intention: lang("Study", de: "Lernen"))
        case "runOpen", "break", "still": plan = FocusPlan(kind: .open, strength: .gentle, intention: lang("Study", de: "Lernen"))
        case "runRounds": plan = FocusPlan(kind: .rounds, intention: lang("Work", de: "Arbeit"))
        case "runLocked", "emergency": plan = FocusPlan(kind: .open, strength: .locked, closes: .all, intention: "Family")
        default: break
        }
        if let plan {
            var run = FocusRun(plan: plan, start: t - (screen == "runRounds" ? 27 * 60 : 48 * 60))
            if screen == "still" { run.start = t - (4 * 3600 + 2 * 60); run.end = run.start + FocusPlan.openSpan }
            if screen == "break" { run.takeBreak(t - 60) }
            if screen == "emergency" { run.emergencyFrom = t - 3 * 60 - 20 }
            if screen == "end" { run.start = t - 72 * 60 }
            focusRun = run
            focusUntil = run.end
            focusLength = Int((run.end - run.start) / 60)
            defaults.set(2, forKey: Key.focusPulls)
        }
        #endif
    }

    /// Last week's recap, when there is something in it and it is not yet seen.
    func pendingRecap(now: Date = Date()) -> WeeklyRecap? {
        guard let recap = recap(now: now), recap.hasAnything, recap.weekKey != recapSeen else { return nil }
        return recap
    }

    func recap(now: Date = Date()) -> WeeklyRecap? {
        WeeklyRecap.make(now: now, feed: feed, gains: gains, before: answers.beforeMinutes,
                         breaths: breaths, pulls: checkIns.mapValues(\.pull))
    }

    func markRecapSeen(_ weekKey: String) {
        recapSeen = weekKey
        defaults.set(weekKey, forKey: Key.recapSeen)
    }

    func markTourSeen() {
        tourSeen = true
        defaults.set(true, forKey: Key.tour)
    }

    func replayTour() {
        tourSeen = false
        defaults.set(false, forKey: Key.tour)
    }

    /// The highest stage already celebrated; nil until the first look, which
    /// never celebrates (a returning person is not shown every stage at once).
    var celebratedStage: Int? {
        defaults.object(forKey: Key.celebrated) as? Int
    }

    /// The stage to celebrate now, if the sprout grew since the last look. Counted in steps
    /// across jars (jar trees × 7 + stage), so a later jar's stages celebrate too, and the
    /// new seed after planting never does.
    func stageToCelebrate() -> Int? {
        let step = water.step
        defer { defaults.set(max(step, celebratedStage ?? step), forKey: Key.celebrated) }
        guard let seen = celebratedStage else { return nil }
        return step > seen && water.stage > 0 ? water.stage : nil
    }

    /// Starts over from the welcome. Time given back and the garden are kept.
    func replayOnboarding() {
        onboarded = false
        defaults.set(false, forKey: Key.onboarded)
    }

    // MARK: - The six ideas (UnrotIdeas*.swift)

    /// The breath counts Breathe offers.
    static let breathChoices = [3, 5, 8]

    /// How many breaths Breathe runs: the person's last choice, 3 at first.
    var breathRounds: Int {
        let saved = defaults.integer(forKey: Key.breathRounds)
        return Self.breathChoices.contains(saved) ? saved : Self.breathChoices[0]
    }

    func setBreathRounds(_ rounds: Int) {
        guard Self.breathChoices.contains(rounds), rounds != breathRounds else { return }
        defaults.set(rounds, forKey: Key.breathRounds)
        objectWillChange.send()
    }

    /// The note to future you (the setup's note, kept as the reason), or nil when there is none.
    var futureNote: String? {
        let text = answers.reason.trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : text
    }

    /// When the note was written: saved with it from this version on; before that, the day Unlure was set up.
    var noteWrittenAt: Date? {
        guard futureNote != nil else { return nil }
        return defaults.object(forKey: Key.noteAt) as? Date ?? startedAt
    }

    private func noteWritten(old: String, new: String, now: Date) {
        let text = new.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, text != old.trimmingCharacters(in: .whitespacesAndNewlines) else { return }
        defaults.set(now, forKey: Key.noteAt)
    }

    /// The note plays word by word once a day, the first time a hard moment shows it.
    func noteReplayDue(now: Date = Date()) -> Bool {
        futureNote != nil && defaults.string(forKey: Key.noteReplayDay) != treeDayKey(now)
    }

    func markNoteReplayed(now: Date = Date()) {
        defaults.set(treeDayKey(now), forKey: Key.noteReplayDay)
    }

    /// Instead key -> times finished with Done, on this iPhone.
    var insteadDone: [String: Int] { defaults.dictionary(forKey: Key.insteadDone) as? [String: Int] ?? [:] }

    /// One "instead" finished; returns how many times it has been now.
    @discardableResult
    func finishedInstead(_ key: String) -> Int {
        var done = insteadDone
        done[key, default: 0] += 1
        if done.count > 60 { for old in done.keys.sorted().prefix(done.count - 60) { done[old] = nil } }
        defaults.set(done, forKey: Key.insteadDone)
        objectWillChange.send()
        return done[key] ?? 1
    }

    // MARK: - Storage

    private func save<T: Encodable>(_ value: T, _ key: String) {
        if let data = try? JSONEncoder().encode(value) { defaults.set(data, forKey: key) }
    }

    private static func decode<T: Decodable>(_ type: T.Type, _ data: Data?) -> T? {
        data.flatMap { try? JSONDecoder().decode(type, from: $0) }
    }

    /// Screenshot and UI-test states: `-unrot-demo <state>`. Debug builds only.
    private func applyLaunchArguments() {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unrot-demo"), args.indices.contains(i + 1) else {
            if args.contains("-unrot-fresh") { onboarded = false }
            return
        }
        let state = args[i + 1]
        let now = Date()
        let cal = Calendar.current
        answers = Answers(name: "Sam", lessOf: ["short", "feeds", "adult"], beforeMinutes: 225,
                          when: ["evening", "bed"], feel: ["tired", "behind"],
                          reason: lang("I want my evenings back for reading and sleep.", de: "Ich will meine Abende zurück, zum Lesen und Schlafen."),
                          instead: ["read", "sleep", "outside"])
        onboarded = true
        tourSeen = true
        startedAt = cal.date(byAdding: .day, value: -14, to: now)
        var demoFeed: [String: Int] = [:]
        let demoDays = [230, 210, 220, 200, 180, 190, 190, 170, 150, 140, 120, 130, 100, 90]
        for (offset, used) in demoDays.enumerated() {
            if let d = cal.date(byAdding: .day, value: -(demoDays.count - offset), to: now) { demoFeed[UnrotFormat.dayKey(d)] = used }
        }
        demoFeed[feedDay(now)] = 40
        feed = demoFeed
        defaults.set(demoFeed, forKey: Key.feed)
        // Pauses over two weeks, most in the early afternoon; each one a finished breath.
        pauseTimes = (0..<14).flatMap { day -> [TimeInterval] in
            let base = cal.startOfDay(for: cal.date(byAdding: .day, value: -day, to: now) ?? now)
            let hours = day % 3 == 0 ? [14, 15, 21] : (day % 2 == 0 ? [14, 22] : [15])
            return hours.map { base.addingTimeInterval(Double($0 * 3600 + 600)).timeIntervalSince1970 }
        }
        var demoBreaths: [String: Int] = [:]
        for t in pauseTimes { demoBreaths[UnrotFormat.dayKey(Date(timeIntervalSince1970: t)), default: 0] += 1 }
        demoBreaths[today(now)] = 2
        breaths = demoBreaths
        walkAways = [:]
        brokenDays = []
        // Water is worked out again from these records; moments start unseen.
        for key in [Key.waterLedger, Key.lastAct, Key.seenActs, Key.seenTrees, Key.walkAways, Key.brokenDays, Key.celebrated,
                    Key.treeSeenDay, Key.fireSeenDay, Key.treeDayKinds, Key.treeNextSeed, Key.sealedDays, Key.urgeAt, Key.eveningAnswered,
                    Key.stageSeen, Key.fullyProtected] {
            defaults.removeObject(forKey: key)
        }
        blockedTries = [today(now): 1]
        checkIns = [:]
        let cal2 = Calendar.current
        journal = [(0, lang("You'll be tired tomorrow.", de: "Morgen wirst du müde sein.")), (2, lang("Ten pages instead. It worked.", de: "Stattdessen zehn Seiten. Hat geklappt.")),
                   (5, lang("Evenings are the hard part.", de: "Die Abende sind das Schwerste."))].map { offset, text in
            let d = cal2.date(byAdding: .day, value: -offset, to: now) ?? now
            return Note(text: text, day: UnrotFormat.dayKey(d), at: d)
        }
        checkIns = [UnrotFormat.dayKey(cal2.date(byAdding: .day, value: -1, to: now) ?? now): CheckIn(mood: 3, pull: "tired"),
                    UnrotFormat.dayKey(cal2.date(byAdding: .day, value: -3, to: now) ?? now): CheckIn(mood: 1, pull: "bored")]
        crackedAt = 0; sealedAt = 0; brokenAt = 0; sealedDay = nil
        recapSeen = recap(now: now)?.weekKey   // the recap shows only with -unrot-demo recap
        switch state {
        case "cracked": crackedAt = now.timeIntervalSince1970 - 191
        case "gold": crackedAt = now.timeIntervalSince1970 - 400; sealedAt = now.timeIntervalSince1970 - 100; sealedDay = today(now); seams = 1
        case "broken": brokenAt = now.timeIntervalSince1970 - 60; brokenDays = [today(now)]
        case "new": startedAt = now; pauseTimes = []; feed = [:]; defaults.removeObject(forKey: Key.feed); breaths = [:]; blockedTries = [:]; journal = []; checkIns = [:]
        // Today showing "+5 m of water. You walked away." (one act seen, a walk-away since).
        case "watered":
            walkAways = [today(now): 1]
            defaults.set("\(today(now))|walk", forKey: Key.lastAct)
            defaults.set("\(today(now))|2", forKey: Key.seenActs)
            defaults.set(0, forKey: Key.seenTrees)
        // A second jar just begun: one tree planted out since the last look.
        case "planted":
            save(WaterLedger(highest: GlassGrowth.jar + 3), Key.waterLedger)
            defaults.set(0, forKey: Key.seenTrees)
            defaults.set(GlassStage.last, forKey: Key.celebrated)
        case "recap": recapSeen = nil
        // A few weeks of trees for the forest calendar: a dry day with a willow after it,
        // two days sealed with gold, chosen kinds, and lemon as the person's own seed.
        case "day":
            startedAt = cal.date(byAdding: .day, value: -24, to: now)
            let todayNumber = treeDay(now)
            func key(_ back: Int) -> String { UnrotFormat.dayKey(TreeRuns.date(ofDay: todayNumber - back)) }
            brokenDays = [key(9)]
            defaults.set(Array(brokenDays).sorted(), forKey: Key.brokenDays)
            sealedDays = [key(16), key(3)]
            var kinds: [String: String] = [:]
            for (back, kind) in [(20, "cherry"), (19, "cherry"), (13, "maple"), (12, "lemon"), (6, "cherry"), (5, "lemon"), (4, "lemon"), (2, "lemon"), (1, "lemon")] {
                kinds[String(todayNumber - back)] = kind
            }
            defaults.set(kinds, forKey: Key.treeDayKinds)
            defaults.set("lemon", forKey: Key.treeNextSeed)
            journal.append(Note(text: lang("Walked to the bakery instead of opening my phone in bed. The urge was gone before I got back.", de: "Bin zum Bäcker gelaufen, statt im Bett aufs Handy zu schauen. Der Drang war weg, bevor ich zurück war."),
                                day: key(11), at: TreeRuns.date(ofDay: todayNumber - 11).addingTimeInterval(22 * 3600 + 48 * 60)))
            journal.append(Note(text: lang("Tired, alone, phone in bed. Next time: charge it outside.", de: "Müde, allein, Handy im Bett. Nächstes Mal: draußen laden."),
                                day: key(9), at: TreeRuns.date(ofDay: todayNumber - 9).addingTimeInterval(23 * 3600)))
            journal.sort { NotesCalendar.newestFirst(($0.day, $0.at), ($1.day, $1.at)) }
        // The streak fire: a 45-day run that went out (two rest days, then a third slip), a
        // comeback since with one rest day used: 21 days, longest 45.
        case "fire":
            startedAt = cal.date(byAdding: .day, value: -70, to: now)
            let todayNumber = treeDay(now)
            brokenDays = Set([25, 24, 23, 12].map { UnrotFormat.dayKey(TreeRuns.date(ofDay: todayNumber - $0)) })
            defaults.set(Array(brokenDays).sorted(), forKey: Key.brokenDays)
        case "focus": focusUntil = now.timeIntervalSince1970 + 18 * 60 + 42; focusLength = 25
        case "onboarding": onboarded = false
        case "first":
            // The first days: started today, nothing done yet but the reason.
            startedAt = now; pauseTimes = []; breaths = [:]; journal = []; checkIns = [:]; blockedTries = [:]
            feed = [:]; defaults.removeObject(forKey: Key.feed)
        case "tour": tourSeen = false
        default: break
        }
        // `-unrot-evening` switches the evening question on, unanswered.
        if args.contains("-unrot-evening") {
            defaults.set(1, forKey: Key.eveningMode)
            defaults.removeObject(forKey: Key.eveningAnswered)
        }
        // `-unrot-idea <name>` (UnrotIdeasText.swift): the note, read and train, and per idea its state.
        if let j = args.firstIndex(of: "-unrot-idea"), args.indices.contains(j + 1) {
            let idea = args[j + 1]
            answers.reason = lang("Read 10 pages instead. You’ll sleep better.", de: "Lies stattdessen 10 Seiten. Du schläfst besser.")
            answers.instead = ["read", "train"]
            answers.insteadOwn = ""
            defaults.removeObject(forKey: Key.noteAt)
            defaults.removeObject(forKey: Key.insteadDone)
            // Only the replay itself plays the replay; every other idea opens with it seen today.
            if idea == "noteReplay" { defaults.removeObject(forKey: Key.noteReplayDay) } else { markNoteReplayed(now: now) }
            if idea.hasPrefix("tour") { tourSeen = false }
            if idea == "unlock" {
                // 110 minutes taken back: cherry (180) is the next seed.
                let yesterday = UnrotFormat.dayKey(cal.date(byAdding: .day, value: -1, to: now) ?? now)
                feed = [yesterday: max(0, answers.beforeMinutes - 110)]
                defaults.set(feed, forKey: Key.feed)
                defaults.removeObject(forKey: Key.treeNextSeed)
            }
        }
        #endif
    }
}

/// Answers saved by any earlier version decode: every key is optional and falls back to its default.
/// (In an extension, so the memberwise initialiser the app and the tests use stays.)
extension UnrotStore.Answers {
    private enum CodingKeys: String, CodingKey {
        case name, lessOf, beforeMinutes, when, feel, reason, instead
        case goals, tried, whenPicks, bedMinutes, wakeMinutes, sleepSet, feelOwn, insteadOwn, firm, quietStart, quietEnd
    }

    init(from decoder: Decoder) throws {
        self.init()
        let c = try decoder.container(keyedBy: CodingKeys.self)
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? name
        lessOf = try c.decodeIfPresent([String].self, forKey: .lessOf) ?? lessOf
        beforeMinutes = try c.decodeIfPresent(Int.self, forKey: .beforeMinutes) ?? beforeMinutes
        when = try c.decodeIfPresent([String].self, forKey: .when) ?? when
        feel = try c.decodeIfPresent([String].self, forKey: .feel) ?? feel
        reason = try c.decodeIfPresent(String.self, forKey: .reason) ?? reason
        instead = try c.decodeIfPresent([String].self, forKey: .instead) ?? instead
        goals = try c.decodeIfPresent([String].self, forKey: .goals) ?? goals
        tried = try c.decodeIfPresent(String.self, forKey: .tried) ?? tried
        whenPicks = try c.decodeIfPresent([String].self, forKey: .whenPicks) ?? whenPicks
        bedMinutes = try c.decodeIfPresent(Int.self, forKey: .bedMinutes) ?? bedMinutes
        wakeMinutes = try c.decodeIfPresent(Int.self, forKey: .wakeMinutes) ?? wakeMinutes
        sleepSet = try c.decodeIfPresent(Bool.self, forKey: .sleepSet) ?? sleepSet
        feelOwn = try c.decodeIfPresent(String.self, forKey: .feelOwn) ?? feelOwn
        insteadOwn = try c.decodeIfPresent(String.self, forKey: .insteadOwn) ?? insteadOwn
        firm = try c.decodeIfPresent(String.self, forKey: .firm) ?? firm
        quietStart = try c.decodeIfPresent(Int.self, forKey: .quietStart) ?? quietStart
        quietEnd = try c.decodeIfPresent(Int.self, forKey: .quietEnd) ?? quietEnd
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(name, forKey: .name)
        try c.encode(lessOf, forKey: .lessOf)
        try c.encode(beforeMinutes, forKey: .beforeMinutes)
        try c.encode(when, forKey: .when)
        try c.encode(feel, forKey: .feel)
        try c.encode(reason, forKey: .reason)
        try c.encode(instead, forKey: .instead)
        try c.encode(goals, forKey: .goals)
        try c.encode(tried, forKey: .tried)
        try c.encode(whenPicks, forKey: .whenPicks)
        try c.encode(bedMinutes, forKey: .bedMinutes)
        try c.encode(wakeMinutes, forKey: .wakeMinutes)
        try c.encode(sleepSet, forKey: .sleepSet)
        try c.encode(feelOwn, forKey: .feelOwn)
        try c.encode(insteadOwn, forKey: .insteadOwn)
        try c.encode(firm, forKey: .firm)
        try c.encode(quietStart, forKey: .quietStart)
        try c.encode(quietEnd, forKey: .quietEnd)
    }
}
