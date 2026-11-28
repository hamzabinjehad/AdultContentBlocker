import Foundation
import SwiftUI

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
        static let treeSeenSafe = "unrot.tree.seenSafe"
        static let treeSeenWillow = "unrot.tree.seenWillow"
        static let treeCelebrated = "unrot.tree.celebrated"
        static let treeRings = "unrot.tree.rings"
        static let treeKinds = "unrot.tree.kinds"
        static let treeNextSeed = "unrot.tree.nextSeed"
        static let eveningMode = "unrot.evening.mode"
        static let eveningAnswered = "unrot.evening.answered"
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
        tourSeen = defaults.bool(forKey: Key.tour)
        recapSeen = defaults.string(forKey: Key.recapSeen)
        walkAways = defaults.dictionary(forKey: Key.walkAways) as? [String: Int] ?? [:]
        brokenDays = Set(defaults.stringArray(forKey: Key.brokenDays) ?? [])
        applyLaunchArguments()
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

    // MARK: - The tree (TreeRuns)

    /// The forest and the tree under the glass, from the first day and the days the glass broke.
    func forest(now: Date = Date()) -> TreeRuns.Forest {
        let today = TreeRuns.dayNumber(now)
        let start = startedAt.map { TreeRuns.dayNumber($0) } ?? today
        let broken = Set(allBrokenDays.compactMap { UnrotFormat.date(fromKey: $0).map { TreeRuns.dayNumber($0) } })
        var forest = TreeRuns.read(startDay: start, today: today, brokenDays: broken)
        // A seed the person chose for a run replaces the kind the rule would give it.
        let chosen = chosenKinds
        if !chosen.isEmpty {
            forest.trees = forest.trees.map { tree in
                chosen[String(tree.start)].map { TreeRuns.Tree(start: tree.start, days: tree.days, safe: tree.safe, kind: $0) } ?? tree
            }
            if let kind = chosen[String(forest.currentStart)] { forest.currentKind = kind }
        }
        return forest
    }

    // MARK: Seeds

    /// Run start (day number) -> the kind the person chose for that tree.
    private var chosenKinds: [String: String] { defaults.dictionary(forKey: Key.treeKinds) as? [String: String] ?? [:] }
    /// The seed waiting for the next tree, if one was picked.
    var nextSeed: String? { defaults.string(forKey: Key.treeNextSeed) }

    /// Whether the tree under the glass is still a seed, so its kind may still be changed.
    func canChangeCurrentSeed(now: Date = Date()) -> Bool { forest(now: now).currentDay <= 2 }

    /// Picks an open seed: for the tree under the glass while it is still a seed, else for the next tree.
    func chooseSeed(_ kind: String, now: Date = Date()) {
        guard TreeRuns.seedOpen(kind, givenBack: givenBackMinutes) else { return }
        let f = forest(now: now)
        if f.currentDay <= 2 {
            var kinds = chosenKinds
            kinds[String(f.currentStart)] = kind
            defaults.set(kinds, forKey: Key.treeKinds)
            defaults.removeObject(forKey: Key.treeNextSeed)
        } else {
            defaults.set(kind, forKey: Key.treeNextSeed)
        }
        objectWillChange.send()
    }

    /// Gives a waiting seed to a run that has just started. Called on refresh, never while drawing.
    func settleSeeds(now: Date = Date()) {
        guard let waiting = nextSeed else { return }
        let f = forest(now: now)
        var kinds = chosenKinds
        guard kinds[String(f.currentStart)] == nil, f.currentDay <= 2 else { return }
        kinds[String(f.currentStart)] = waiting
        defaults.set(kinds, forKey: Key.treeKinds)
        defaults.removeObject(forKey: Key.treeNextSeed)
        objectWillChange.send()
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

    /// Whether today is so far a gold-ring day.
    func ringToday(now: Date = Date()) -> Bool { ringRecord[today(now)] == true }

    /// Gold rings among the days from `start` (a TreeRuns day number) for `days` days; all of them when `days` is nil.
    func rings(start: Int? = nil, days: Int? = nil) -> Int {
        let record = ringRecord
        guard let start, let days else { return record.values.filter { $0 }.count }
        return record.filter { entry in
            guard entry.value, let date = UnrotFormat.date(fromKey: entry.key) else { return false }
            let n = TreeRuns.dayNumber(date)
            return n >= start && n < start + days
        }.count
    }

    // MARK: The evening question

    /// 0 off (the default), 1 every day, 2 once a week (Sunday).
    var eveningMode: Int { defaults.integer(forKey: Key.eveningMode) }
    func setEveningMode(_ mode: Int) {
        defaults.set(max(0, min(2, mode)), forKey: Key.eveningMode)
        objectWillChange.send()
    }

    /// Whether to ask "Was today clean?" now: only if switched on, in the evening, not yet
    /// answered today, and not on a day the tree already dried. No answer counts as yes.
    func eveningDue(now: Date = Date(), calendar: Calendar = .current) -> Bool {
        let mode = eveningMode
        guard mode > 0, calendar.component(.hour, from: now) >= 20 else { return false }
        if mode == 2, calendar.component(.weekday, from: now) != 1 { return false }
        let key = today(now)
        return defaults.string(forKey: Key.eveningAnswered) != key && !allBrokenDays.contains(key)
    }

    func answerEvening(now: Date = Date()) {
        defaults.set(today(now), forKey: Key.eveningAnswered)
        objectWillChange.send()
    }

    /// Notes written during a tree's days, newest first.
    func notes(start: Int, days: Int) -> [Note] {
        journal.filter { note in
            guard let date = UnrotFormat.date(fromKey: note.day) else { return false }
            let n = TreeRuns.dayNumber(date)
            return n >= start && n < start + max(1, days)
        }
    }

    /// How full today is, 0 to 1: time taken back against the person's own usual day, and acts.
    func fullnessToday(now: Date = Date()) -> Double {
        let key = today(now)
        return TreeRuns.fullness(givenBack: gains[key] ?? 0, before: answers.beforeMinutes, acts: acts(on: key))
    }

    enum TreeMoment: Equatable, Identifiable {
        /// The tree under the glass dried today after `days` clean days; `safe` trees are untouched.
        case dried(days: Int, safe: Int)
        /// The morning after: a willow has started.
        case willow
        /// A tree stood 30 days and was planted alive.
        case planted(kind: String)
        var id: String {
            switch self {
            case .dried: return "dried"
            case .willow: return "willow"
            case .planted: return "planted"
            }
        }
    }

    /// What just happened to the tree, for the screen shown right after the glass broke.
    func driedMoment(now: Date = Date()) -> TreeMoment {
        let f = forest(now: now)
        let today = TreeRuns.dayNumber(now)
        let lived = f.trees.last.flatMap { !$0.safe && $0.start + $0.days == today ? $0.days : nil } ?? 0
        return .dried(days: lived, safe: f.safeTrees)
    }

    /// A tree moment for Today, shown once: a tree planted alive since the last look, or the
    /// willow's first morning. The first look ever stores quietly and shows nothing.
    func treeMomentToShow(now: Date = Date()) -> TreeMoment? {
        let f = forest(now: now)
        let seenSafe = defaults.object(forKey: Key.treeSeenSafe) as? Int
        defaults.set(f.safeTrees, forKey: Key.treeSeenSafe)
        if let seenSafe, f.safeTrees > seenSafe, let last = f.trees.last(where: \.safe) { return .planted(kind: last.kind) }
        if f.currentDay == 1, f.currentKind == TreeRuns.willow,
           (defaults.object(forKey: Key.treeSeenWillow) as? Int) != f.currentStart {
            defaults.set(f.currentStart, forKey: Key.treeSeenWillow)
            return .willow
        }
        return nil
    }

    /// The tree stage to celebrate now, if it grew since the last look (sprout, sapling, young
    /// tree, full tree). Counted in steps across trees, so every tree's stages celebrate once.
    func treeStageToCelebrate(now: Date = Date()) -> Int? {
        let f = forest(now: now)
        let step = f.trees.count * (TreeRuns.lastStage + 1) + f.stage
        let seen = defaults.object(forKey: Key.treeCelebrated) as? Int
        defaults.set(max(step, seen ?? step), forKey: Key.treeCelebrated)
        guard let seen else { return nil }
        return step > seen && f.stage > 0 ? f.stage : nil
    }

    // MARK: - Derived

    func today(_ now: Date = Date()) -> String { UnrotFormat.dayKey(now) }

    func day(_ now: Date = Date()) -> Int {
        startedAt.map { UnrotFormat.dayNumber(start: $0, now: now) } ?? 1
    }

    var gains: [String: Int] {
        guard let startedAt else { return [:] }
        return GivenBack.gains(beforeMinutes: answers.beforeMinutes, measured: feed,
                               startDay: UnrotFormat.dayKey(startedAt), today: today())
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
    var focusActive: Bool { focusUntil > Date().timeIntervalSince1970 }

    // MARK: - Changes

    func finishOnboarding(_ next: Answers, now: Date = Date()) {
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
        brokenDays.insert(today(now))
        defaults.set(Array(brokenDays).sorted(), forKey: Key.brokenDays)
        refreshWater(now: now)
    }

    /// A finished Breathe: counts the pause and seals a fresh crack with gold.
    /// Returns true when it sealed one.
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
        guard GlassState.breathSeals(now: t, crackedAt: crackedAt, sealedAt: sealedAt) else { return false }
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
                          reason: "I want my evenings back for reading and sleep.",
                          instead: ["read", "sleep", "outside"])
        onboarded = true
        tourSeen = true
        startedAt = cal.date(byAdding: .day, value: -14, to: now)
        var demoFeed: [String: Int] = [:]
        let demoDays = [230, 210, 220, 200, 180, 190, 190, 170, 150, 140, 120, 130, 100, 90]
        for (offset, used) in demoDays.enumerated() {
            if let d = cal.date(byAdding: .day, value: -(demoDays.count - offset), to: now) { demoFeed[UnrotFormat.dayKey(d)] = used }
        }
        demoFeed[today(now)] = 40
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
        for key in [Key.waterLedger, Key.lastAct, Key.seenActs, Key.seenTrees, Key.walkAways, Key.brokenDays, Key.celebrated] {
            defaults.removeObject(forKey: key)
        }
        blockedTries = [today(now): 1]
        checkIns = [:]
        let cal2 = Calendar.current
        journal = [(0, "You'll be tired tomorrow."), (2, "Ten pages instead. It worked."),
                   (5, "Evenings are the hard part.")].map { offset, text in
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
        case "focus": focusUntil = now.timeIntervalSince1970 + 18 * 60 + 42; focusLength = 25
        case "onboarding": onboarded = false
        case "tour": tourSeen = false
        default: break
        }
        #endif
    }
}
