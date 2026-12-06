import XCTest
@testable import UnrotMobile

/// Unrot's pure rules, matching Android's GlassStateTest and the stage table.
final class UnrotCoreTests: XCTestCase {
    private let day = "2026-11-23"

    // MARK: - Glass

    func testClearWithoutEvents() {
        XCTAssertEqual(GlassState.at(now: 1000, crackedAt: 0, sealedAt: 0, brokenAt: 0, sealedDay: nil, today: day).look, .clear)
    }

    func testCrackLastsTenMinutesWithCountdown() {
        let cracked = GlassState.at(now: 1060, crackedAt: 1000, sealedAt: 0, brokenAt: 0, sealedDay: nil, today: day)
        XCTAssertEqual(cracked.look, .cracked)
        XCTAssertEqual(cracked.sealLeft, 540, accuracy: 0.001)
        let later = GlassState.at(now: 1000 + 600, crackedAt: 1000, sealedAt: 0, brokenAt: 0, sealedDay: nil, today: day)
        XCTAssertEqual(later.look, .clear)
    }

    func testBreathSealsOnlyInsideWindowAndOnce() {
        XCTAssertTrue(GlassState.breathSeals(now: 1300, crackedAt: 1000, sealedAt: 0))
        XCTAssertFalse(GlassState.breathSeals(now: 1000 + 601, crackedAt: 1000, sealedAt: 0))
        XCTAssertFalse(GlassState.breathSeals(now: 1300, crackedAt: 1000, sealedAt: 1200))
        XCTAssertFalse(GlassState.breathSeals(now: 900, crackedAt: 1000, sealedAt: 0))
        XCTAssertFalse(GlassState.breathSeals(now: 1300, crackedAt: 0, sealedAt: 0))
    }

    func testGoldShowsForTheRestOfTheDay() {
        let gold = GlassState.at(now: 5000, crackedAt: 1000, sealedAt: 1200, brokenAt: 0, sealedDay: day, today: day)
        XCTAssertEqual(gold.look, .gold)
        let tomorrow = GlassState.at(now: 90000, crackedAt: 1000, sealedAt: 1200, brokenAt: 0, sealedDay: day, today: "2026-11-24")
        XCTAssertEqual(tomorrow.look, .clear)
    }

    func testBrokenWinsThenNewGlass() {
        let broken = GlassState.at(now: 2000, crackedAt: 1000, sealedAt: 0, brokenAt: 1500, sealedDay: nil, today: day)
        XCTAssertEqual(broken.look, .broken)
        let after = GlassState.at(now: 1500 + 3600, crackedAt: 1000, sealedAt: 0, brokenAt: 1500, sealedDay: nil, today: day)
        XCTAssertEqual(after.look, .clear)
        // A newer crack shows over an older break.
        let newer = GlassState.at(now: 1700, crackedAt: 1600, sealedAt: 0, brokenAt: 1500, sealedDay: nil, today: day)
        XCTAssertEqual(newer.look, .cracked)
    }

    func testClockMovedBackNeverSticks() {
        XCTAssertEqual(GlassState.at(now: 500, crackedAt: 1000, sealedAt: 0, brokenAt: 0, sealedDay: nil, today: day).look, .clear)
        XCTAssertEqual(GlassState.at(now: 500, crackedAt: 0, sealedAt: 0, brokenAt: 1000, sealedDay: nil, today: day).look, .clear)
    }

    // MARK: - Stages

    func testStagesFollowAndroidThresholds() {
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 0), 0)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 4), 0)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 5), 1)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 59), 2)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 60), 3)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 8 * 60), 5)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: 100_000), 6)
        XCTAssertEqual(GlassStage.stage(givenBackMinutes: -3), 0)
    }

    func testNextStageAndPart() {
        XCTAssertEqual(GlassStage.minutesToNext(givenBackMinutes: 59), 1)
        XCTAssertNil(GlassStage.minutesToNext(givenBackMinutes: 24 * 60))
        XCTAssertEqual(GlassStage.part(givenBackMinutes: 10), 0.5, accuracy: 0.0001)
        XCTAssertEqual(GlassStage.part(givenBackMinutes: 24 * 60), 1)
    }

    func testArtFollowsLookThenNightThenStage() {
        XCTAssertEqual(GlassStage.art(stage: 3, look: .cracked, night: true), "glass_cracked")
        XCTAssertEqual(GlassStage.art(stage: 3, look: .clear, night: true), "glass_night")
        XCTAssertEqual(GlassStage.art(stage: 0, look: .clear, night: false), "glass_seed")
        XCTAssertEqual(GlassStage.art(stage: 4, look: .clear, night: false), "glass_sprout")
        XCTAssertEqual(GlassStage.art(stage: 6, look: .clear, night: false), "glass_tree")
    }

    // MARK: - Feed time and time given back

    func testFeedEventsRoundTripAndRejectStrangers() {
        XCTAssertEqual(FeedWatch.steps.count, 40)
        XCTAssertEqual(FeedWatch.minutes(event: FeedWatch.eventName(70)), 70)
        XCTAssertNil(FeedWatch.minutes(event: "unrot.feed.75"))
        XCTAssertNil(FeedWatch.minutes(event: "hisn.selected.budget"))
    }

    func testFeedRecordOnlyRises() {
        var record = FeedWatch.recording(40, day: day, into: [:])
        record = FeedWatch.recording(20, day: day, into: record)
        XCTAssertEqual(record[day], 40)
        record = FeedWatch.recording(90, day: day, into: record)
        XCTAssertEqual(record[day], 90)
    }

    func testGainsCountWholeMeasuredDaysOnly() {
        let measured = ["2026-11-20": 200, "2026-11-21": 100, "2026-11-22": 30, "2026-11-23": 10, "2026-11-19": 0]
        let gains = GivenBack.gains(beforeMinutes: 180, measured: measured, startDay: "2026-11-20", today: day)
        XCTAssertEqual(gains, ["2026-11-20": 0, "2026-11-21": 80, "2026-11-22": 150])
        XCTAssertEqual(GivenBack.total(gains), 230)
        XCTAssertTrue(GivenBack.gains(beforeMinutes: 0, measured: measured, startDay: "2026-11-20", today: day).isEmpty)
    }

    func testPercent() {
        XCTAssertEqual(GivenBack.percent(before: 225, now: 165), -27)
        XCTAssertEqual(GivenBack.percent(before: 0, now: 50), 0)
    }

    // MARK: - Format, today's three, shield chip

    func testFormat() {
        XCTAssertTrue(UnrotFormat.parts(minutes: 59) == (0, 0, 59))
        XCTAssertTrue(UnrotFormat.parts(minutes: 1500) == (1, 1, 0))
        XCTAssertEqual(UnrotFormat.short(minutes: 66), "1 h 06")
        XCTAssertEqual(UnrotFormat.short(minutes: 45), "45 m")
        XCTAssertEqual(UnrotFormat.clock(seconds: 409), "6:49")
    }

    func testDayNumberStartsAtOne() {
        let calendar = Calendar(identifier: .gregorian)
        let start = Date(timeIntervalSince1970: 1_700_000_000)
        XCTAssertEqual(UnrotFormat.dayNumber(start: start, now: start, calendar: calendar), 1)
        XCTAssertEqual(UnrotFormat.dayNumber(start: start, now: start.addingTimeInterval(86400 * 2), calendar: calendar), 3)
    }

    func testTodaysThree() {
        let items = TodaysThree.items(checkedIn: true, pauses: 0, usedToday: 30, beforeMinutes: 120)
        XCTAssertEqual(items.map(\.done), [true, false, true])
        XCTAssertFalse(TodaysThree.items(checkedIn: false, pauses: 1, usedToday: nil, beforeMinutes: 120)[2].done)
    }

    func testShieldChipOrder() {
        XCTAssertEqual(ShieldSummary.chip(openPanes: 2, setupLeft: 1, quietNow: true), .steps(1))
        XCTAssertEqual(ShieldSummary.chip(openPanes: 2, setupLeft: 0, quietNow: true), .open(2))
        XCTAssertEqual(ShieldSummary.chip(openPanes: 0, setupLeft: 0, quietNow: true), .night)
        XCTAssertEqual(ShieldSummary.chip(openPanes: 0, setupLeft: 0, quietNow: false), .on)
    }

    func testEditionNamesAndBrand() {
        XCTAssertTrue(Edition.isUnrot)
        XCTAssertEqual(Edition.appGroup, "group.app.unrot.mobile")
        XCTAssertEqual(MobileProtectionPolicy.dnsProviderBundleIdentifier, "app.unrot.mobile.dnsproxy")
        XCTAssertEqual(Edition.brand("Hisn is protecting this app"), "Unlure is protecting this app")
        XCTAssertEqual(ShieldTextPolicy.copy(for: .always, language: .english).title, "Unlure is protecting this app")
    }

    // MARK: - Keys built at run time

    func testEveryBuiltKeyIsTranslatedInBothLanguages() throws {
        var keys = GlassStage.nameKeys
        keys += ["home", "progress", "protect", "you"].map { "u.tab." + $0 }
        keys += UnrotShieldFacts.Pane.allCases.flatMap { ["u.pane." + $0.rawValue, "u.pane." + $0.rawValue + ".sub", "u.pt.what." + $0.rawValue] }
            .filter { $0 != "u.pt.what.feeds" }
        keys += UnrotShieldFacts.counted.map { "u.fix." + $0.rawValue }
        keys += (0...4).map { "u.forest.level.\($0)" } + (1...4).map { "u.forest.levelLow.\($0)" }
        keys += (1...5).map { "u.ob.before.h\($0)" }
        keys += ["morning", "work", "evening", "bed"].flatMap { ["u.ob.when." + $0, "u.peak." + $0] }
        keys += ["tired", "behind", "low", "empty"].map { "u.ob.feel." + $0 }
        keys += (1...4).flatMap { ["u.ob.trick\($0)", "u.ob.trick\($0).body", "u.ob.trick\($0).answer"] }
        keys += (0..<8).map { "u.thought.\($0)" }
        keys += TodaysThree.items(checkedIn: false, pauses: 0, usedToday: nil, beforeMinutes: 0)
            .flatMap { [$0.key, $0.key + ".sub"] }
        for language in ["en", "ar"] {
            let path = try XCTUnwrap(Bundle.main.path(forResource: language, ofType: "lproj"))
            let bundle = try XCTUnwrap(Bundle(path: path))
            for key in keys {
                XCTAssertNotEqual(bundle.localizedString(forKey: key, value: nil, table: nil), key, "\(language): \(key)")
            }
            // The shared screens are renamed in the built app, keys untouched.
            let name = bundle.localizedString(forKey: "app.name", value: nil, table: nil)
            XCTAssertFalse(name.contains("Hisn") || name.contains("حصن"), name)
        }
    }

    // MARK: - Lock Unrot

    func testLockFlowFollowsTheVault() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        let until = now.addingTimeInterval(30 * 86400)
        XCTAssertEqual(UnrotLockFlow.step(phase: nil, confirmed: false), .choose)
        XCTAssertEqual(UnrotLockFlow.step(phase: .revealed(passcode: "2580"), confirmed: true), .choose)
        XCTAssertEqual(UnrotLockFlow.step(phase: .setup(passcode: "2580", hidesAt: now), confirmed: false),
                       .enterCode(passcode: "2580", hidesAt: now))
        XCTAssertEqual(UnrotLockFlow.step(phase: .sealed(until: until), confirmed: false), .confirm(until: until))
        XCTAssertEqual(UnrotLockFlow.step(phase: .sealed(until: until), confirmed: true), .locked(until: until))
        XCTAssertEqual(UnrotLockFlow.step(phase: .due(since: until), confirmed: true), .due)
    }

    func testOnlyAShownLevelCountsAsLocked() {
        XCTAssertFalse(UnrotLockFlow.isLocked(.selfOnly))
        XCTAssertTrue(UnrotLockFlow.isLocked(.passcodeVault))
        XCTAssertTrue(UnrotLockFlow.isLocked(.supervised))
    }

    /// The real vault, start to finish: made, shown, sealed, then locked only once the person confirms.
    @MainActor
    func testVaultWalksTheFlowToLocked() {
        var clock = Date(timeIntervalSince1970: 1_800_000_000)
        let vault = PasscodeVaultController(storage: MemoryPasscodeVaultStorage(), clock: { clock })
        XCTAssertEqual(UnrotLockFlow.step(phase: vault.phase, confirmed: false), .choose)
        vault.create(days: 30)
        guard case .enterCode? = Optional(UnrotLockFlow.step(phase: vault.phase, confirmed: false)) else {
            return XCTFail("expected the code on screen")
        }
        vault.seal()
        clock = clock.addingTimeInterval(60)
        vault.tick()
        guard case .confirm? = Optional(UnrotLockFlow.step(phase: vault.phase, confirmed: false)) else {
            return XCTFail("expected confirmation")
        }
        XCTAssertEqual(vault.facts?.holdsPasscode(at: clock), true)
    }

    // MARK: - Notes calendar

    func testMonthGridLinesUpWeekdaysInWholeWeeks() {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "UTC")!
        cal.firstWeekday = 2 // Monday
        let nov = cal.date(from: DateComponents(year: 2026, month: 11, day: 23))!
        let grid = NotesCalendar.monthGrid(for: nov, calendar: cal)
        XCTAssertEqual(grid.count % 7, 0)
        XCTAssertEqual(grid.compactMap { $0 }.count, 30)
        // 1 November 2026 is a Sunday: six blanks before it in a Monday-first week.
        XCTAssertEqual(grid.prefix(6).allSatisfy { $0 == nil }, true)
        XCTAssertEqual(cal.component(.day, from: grid[6]!), 1)
        XCTAssertEqual(NotesCalendar.weekdaySymbols(calendar: cal).count, 7)
        XCTAssertEqual(NotesCalendar.weekdaySymbols(calendar: cal).first, cal.veryShortStandaloneWeekdaySymbols[1])
    }

    @MainActor
    func testJournalKeepsDaysNewestFirstAndRefusesTheFuture() {
        let store = UnrotStore(defaults: UserDefaults(suiteName: "unrot.journal.\(UUID().uuidString)")!)
        let now = Date()
        let cal = Calendar.current
        let twoDaysAgo = cal.date(byAdding: .day, value: -2, to: now)!
        store.addNote("today", on: now, now: now)
        store.addNote("earlier", on: twoDaysAgo, now: now)
        store.addNote("tomorrow", on: cal.date(byAdding: .day, value: 1, to: now)!, now: now)
        XCTAssertEqual(store.notes, ["today", "earlier"])
        XCTAssertEqual(store.notes(on: twoDaysAgo).map(\.text), ["earlier"])
        XCTAssertEqual(store.noteDays, [UnrotFormat.dayKey(now), UnrotFormat.dayKey(twoDaysAgo)])
        store.removeNote(id: store.journal[0].id)
        XCTAssertEqual(store.notes, ["earlier"])
    }

    @MainActor
    func testOldNotesMoveIntoTheJournalOnce() {
        let defaults = UserDefaults(suiteName: "unrot.migrate.\(UUID().uuidString)")!
        defaults.set(["one", "two"], forKey: UnrotStore.Key.notes)
        let store = UnrotStore(defaults: defaults)
        XCTAssertEqual(store.notes, ["one", "two"])
        XCTAssertNil(defaults.stringArray(forKey: UnrotStore.Key.notes))
        XCTAssertEqual(UnrotStore(defaults: defaults).notes.count, 2)
    }

    // MARK: - Moments

    @MainActor
    func testStageUpNeverOnFirstLookThenOncePerNewStage() {
        let defaults = UserDefaults(suiteName: "unrot.stage.\(UUID().uuidString)")!
        let store = UnrotStore(defaults: defaults)
        XCTAssertNil(store.stageToCelebrate(), "a first look never celebrates")
        XCTAssertEqual(store.celebratedStage, 0)
        // A day with an hour given back: Young plant (stage 3).
        let cal = Calendar.current
        let start = cal.date(byAdding: .day, value: -3, to: Date())!
        store.finishOnboarding(.init(beforeMinutes: 120), now: start)
        defaults.set([UnrotFormat.dayKey(cal.date(byAdding: .day, value: -1, to: Date())!): 60], forKey: UnrotStore.Key.feed)
        store.reload()
        XCTAssertEqual(store.stageToCelebrate(), 3)
        XCTAssertNil(store.stageToCelebrate(), "each stage is celebrated once")
    }

    func testShareCardCarriesTheForestOnly() {
        let lines = ShareCardContent.lines(planted: 19, stage: 9)
        XCTAssertEqual(lines.stageKey, "u.tree.full", "a stage past the last is the full tree")
        XCTAssertEqual(lines.planted, 19)
        XCTAssertFalse(lines.first)
        // Day one says "My first tree is growing", never "Seed · 0 m".
        XCTAssertTrue(ShareCardContent.lines(planted: 0, stage: 0).first)
        // The card's whole content is these three lines: no adult counts, slips, notes or check-ins.
        XCTAssertEqual(Mirror(reflecting: lines).children.count, 3)
    }

    func testTourHasFiveTranslatedStops() throws {
        XCTAssertEqual(TourSpot.allCases.count, 5)
        let path = try XCTUnwrap(Bundle.main.path(forResource: "en", ofType: "lproj"))
        let bundle = try XCTUnwrap(Bundle(path: path))
        for spot in TourSpot.allCases {
            for key in ["u.tour.title.\(spot.rawValue)", "u.tour.body.\(spot.rawValue)"] {
                XCTAssertNotEqual(bundle.localizedString(forKey: key, value: nil, table: nil), key)
            }
        }
    }

    // MARK: - Reminders, widget, help

    func testReminderPackShipsWithTheAppAndParses() {
        XCTAssertGreaterThanOrEqual(UnrotReminders.all.count, 80, "the shared pack is bundled")
        XCTAssertTrue(UnrotReminders.all.allSatisfy { !$0.en.isEmpty && !$0.ar.isEmpty })
        XCTAssertTrue(UnrotReminders.parse(Data("{}".utf8)).isEmpty, "a damaged pack is no lines, not a crash")
        let day = Date(timeIntervalSince1970: 1_800_000_000)
        XCTAssertEqual(UnrotReminders.forDay(day), UnrotReminders.forDay(day.addingTimeInterval(3600)))
    }

    func testReminderPlanUsesTheirTimesAndNeverThePast() {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "UTC")!
        let now = cal.date(from: DateComponents(year: 2026, month: 11, day: 23, hour: 13))!
        let plan = ReminderPlan.requests(now: now, days: 7, when: ["bed", "morning"], count: 86, calendar: cal)
        // Today: the morning slot has passed, bed has not; then two a day for six days.
        XCTAssertEqual(plan.count, 1 + 6 * 2)
        XCTAssertEqual(plan.first?.date.hour, 22)
        XCTAssertEqual(Set(plan.map(\.id)).count, plan.count)
        XCTAssertEqual(Set(plan.map(\.index)).count, plan.count, "no line repeats in a week")
        XCTAssertTrue(plan.allSatisfy { $0.id.hasPrefix(ReminderPlan.prefix) })
        XCTAssertEqual(ReminderPlan.slots(for: []).map(\.key), ["evening"])
        XCTAssertTrue(ReminderPlan.requests(now: now, when: ["work"], count: 0, calendar: cal).isEmpty)
    }

    func testWidgetSnapshotFollowsTheGlassAndCarriesNothingPrivate() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        let snapshot = WidgetSnapshot(givenBack: 90, day: 4, crackedAt: now.timeIntervalSince1970 - 60, sealedAt: 0,
                                      brokenAt: 0, sealedDay: nil, night: false, updated: now)
        XCTAssertEqual(snapshot.glass(at: now).look, .cracked)
        let change = try! XCTUnwrap(snapshot.nextChange(after: now))
        XCTAssertEqual(snapshot.glass(at: change).look, .clear)
        let fields = Set(Mirror(reflecting: snapshot).children.compactMap(\.label))
        XCTAssertEqual(fields, ["givenBack", "water", "day", "crackedAt", "sealedAt", "brokenAt", "sealedDay", "night", "updated",
                                "kind", "planted", "dayEnd"])
        // Today's tree follows the clock: a seed before 9, a full tree from 6 pm; nothing about a dry day.
        var tree = snapshot
        tree.dayEnd = 2
        let cal = Calendar(identifier: .gregorian)
        let morning = cal.date(bySettingHour: 8, minute: 0, second: 0, of: now)!
        XCTAssertEqual(tree.treeStage(at: morning, calendar: cal), 0)
        XCTAssertEqual(tree.treeStage(at: cal.date(bySettingHour: 19, minute: 0, second: 0, of: now)!, calendar: cal), TreeRuns.lastStage)
        XCTAssertEqual(tree.treeStage(at: cal.date(bySettingHour: 1, minute: 0, second: 0, of: now)!, calendar: cal), TreeRuns.lastStage,
                       "before the day ends, late night is still yesterday's full tree")
        XCTAssertEqual(tree.treeChanges(after: morning, calendar: cal).count, TreeRuns.lastStage + 1)
    }

    func testEveryHelpAnswerIsTranslated() throws {
        for language in ["en", "ar"] {
            let bundle = try XCTUnwrap(Bundle(path: try XCTUnwrap(Bundle.main.path(forResource: language, ofType: "lproj"))))
            for i in 0..<UnrotHelpSheet.count {
                for key in ["u.help.q\(i)", "u.help.a\(i)"] {
                    XCTAssertNotEqual(bundle.localizedString(forKey: key, value: nil, table: nil), key, "\(language) \(key)")
                }
            }
        }
    }

    // MARK: - Links and the mood week

    func testLinksRoundTripAndRejectOthers() {
        for link in UnrotLink.allCases { XCTAssertEqual(UnrotLink(url: link.url), link) }
        XCTAssertNil(UnrotLink(url: URL(string: "unrot://somewhere")!))
        XCTAssertNil(UnrotLink(url: URL(string: "https://breathe")!))
    }

    func testTopPullIgnoresNothingAndBreaksTiesStably() {
        XCTAssertEqual(MoodWeek.topPull(["tired", "bored", "tired", "none", "none", "none"]), "tired")
        XCTAssertNil(MoodWeek.topPull(["none", "none"]))
        XCTAssertEqual(MoodWeek.topPull(["stress", "alone"]), MoodWeek.topPull(["alone", "stress"]))
    }

    // MARK: - Day page

    func testDaySummaryReadsEveryRecordForThatDayOnly() {
        let day = DaySummary.make(key: "2026-11-21", today: "2026-11-23", startDay: "2026-11-15", before: 180,
                                  feed: ["2026-11-21": 120, "2026-11-22": 300], gains: ["2026-11-21": 60],
                                  mood: (1, "tired"), pauses: 2, tries: 1, notes: ["hard evening"])
        XCTAssertEqual(day.feed, 120)
        XCTAssertEqual(day.gain, 60)
        XCTAssertEqual(day.difference, -60)
        XCTAssertEqual(day.pull, "tired")
        XCTAssertEqual(day.notes, ["hard evening"])
        XCTAssertFalse(day.isToday || day.isFuture || day.beforeStart)
    }

    func testDaySummaryMarksTodayFutureAndBeforeStart() {
        func make(_ key: String) -> DaySummary {
            DaySummary.make(key: key, today: "2026-11-23", startDay: "2026-11-15", before: 120, feed: [:], gains: [:],
                            mood: (2, "none"), pauses: 0, tries: 0, notes: [])
        }
        XCTAssertTrue(make("2026-11-23").isToday)
        XCTAssertTrue(make("2026-11-24").isFuture)
        XCTAssertTrue(make("2026-11-10").beforeStart)
        XCTAssertNil(make("2026-11-20").difference, "an unmeasured day has no difference")
        XCTAssertNil(make("2026-11-20").pull, "\"nothing today\" is not a pull")
    }

    @MainActor
    func testStoreSummaryCountsThatDaysNotesAndCheckIn() {
        let store = UnrotStore(defaults: UserDefaults(suiteName: "unrot.day.\(UUID().uuidString)")!)
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: Date())!
        store.addNote("yesterday's note", on: yesterday)
        store.addNote("today's note")
        store.checkIn(mood: 4, pull: "bored", now: yesterday)
        let summary = store.summary(for: yesterday)
        XCTAssertEqual(summary.notes, ["yesterday's note"])
        XCTAssertEqual(summary.mood, 4)
        XCTAssertEqual(summary.pull, "bored")
    }

    func testRangeStatsLeaveTodayOutAndFindTheLightestDay() {
        let days = ["2026-11-20", "2026-11-21", "2026-11-22", "2026-11-23"]
        let stats = RangeStats.make(days: days, today: "2026-11-23",
                                    feed: ["2026-11-20": 200, "2026-11-21": 90, "2026-11-23": 5],
                                    gains: ["2026-11-20": 0, "2026-11-21": 90], before: 180)
        XCTAssertEqual(stats.average, 145)
        XCTAssertEqual(stats.measuredDays, 2)
        XCTAssertEqual(stats.underBefore, 1)
        XCTAssertEqual(stats.lightest?.key, "2026-11-21")
        XCTAssertEqual(stats.givenBack, 90)
        XCTAssertNil(RangeStats.make(days: days, today: "2026-11-23", feed: [:], gains: [:], before: 180).average)
    }

    // MARK: - Path and trend

    func testStagePathDatesEachStageByRunningTotal() {
        let gains = ["2026-11-20": 4, "2026-11-21": 20, "2026-11-22": 40, "2026-11-23": 0]
        let steps = StagePath.steps(gains: gains, startDay: "2026-11-19")
        XCTAssertEqual(steps.count, 7)
        XCTAssertEqual(steps[0].reached, "2026-11-19")
        XCTAssertEqual(steps[1].reached, "2026-11-21", "5 m reached on the second day (4 + 20)")
        XCTAssertEqual(steps[2].reached, "2026-11-21", "15 m the same day")
        XCTAssertEqual(steps[3].reached, "2026-11-22", "1 h on the third (64)")
        XCTAssertNil(steps[4].reached)
    }

    func testWeekTrendNeedsTwoWeeksOfReadings() {
        let cal = Calendar(identifier: .gregorian)
        var c = cal; c.timeZone = TimeZone(identifier: "UTC")!
        let today = c.date(from: DateComponents(year: 2026, month: 11, day: 23))!
        let days = UnrotFormat.lastDays(14, now: today, calendar: c).map { UnrotFormat.dayKey($0, calendar: c) }
        var feed: [String: Int] = [:]
        for (i, key) in days.enumerated() { feed[key] = i < 6 ? 200 : 140 }
        let trend = try! XCTUnwrap(WeekTrend.make(days14: days, today: days.last!, feed: feed))
        XCTAssertEqual(trend.lastWeek, 200)
        XCTAssertEqual(trend.thisWeek, 140)
        XCTAssertEqual(trend.percent, -30)
        XCTAssertNil(WeekTrend.make(days14: days, today: days.last!, feed: [days[12]: 50]))
    }

    func testFeedBeforeStartIsIgnored() {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "UTC")!
        let start = cal.date(from: DateComponents(year: 2026, month: 11, day: 23, hour: 9))!
        let days = ["2026-11-21": 200, "2026-11-22": 180, "2026-11-23": 40, "2026-11-24": 30]
        XCTAssertEqual(UnrotFormat.since(start, days, calendar: cal), ["2026-11-23": 40, "2026-11-24": 30])
        XCTAssertEqual(UnrotFormat.since(nil, days, calendar: cal), days)
    }

    func testShowingUpMilestones() {
        XCTAssertEqual(ShowingUp.make(day: 1), .init(day: 1, reached: 1, next: 3, part: 0))
        XCTAssertEqual(ShowingUp.make(day: 15).reached, 14)
        XCTAssertEqual(ShowingUp.make(day: 15).next, 30)
        XCTAssertEqual(ShowingUp.make(day: 15).daysToNext, 15)
        XCTAssertEqual(ShowingUp.make(day: 22).part, 0.5, accuracy: 0.001)
        XCTAssertEqual(ShowingUp.make(day: 400).next, nil)
        XCTAssertEqual(ShowingUp.make(day: 400).part, 1)
        XCTAssertEqual(ShowingUp.make(day: 0).day, 1)
        XCTAssertEqual(ShowingUp.make(day: 15).lineKey, "u.showing.14")
    }

    func testAgainstBefore() {
        XCTAssertNil(AgainstBefore.make(feed: nil, before: 200))
        XCTAssertNil(AgainstBefore.make(feed: 100, before: 0))
        XCTAssertEqual(AgainstBefore.make(feed: 120, before: 240), .init(difference: -120, part: 0.5))
        XCTAssertEqual(AgainstBefore.make(feed: 600, before: 240)?.part, 1)
        XCTAssertEqual(AgainstBefore.make(feed: 240, before: 240)?.difference, 0)
    }

    func testFocusClock() {
        let now = Date(timeIntervalSince1970: 1_000)
        XCTAssertEqual(FocusClock.remaining(until: 1_000 + 1122, now: now), 1122)
        XCTAssertEqual(FocusClock.remaining(until: 900, now: now), 0)
        XCTAssertEqual(FocusClock.text(seconds: 1122), "18:42")
        XCTAssertEqual(FocusClock.text(seconds: 3900), "1:05:00")
        XCTAssertEqual(FocusClock.part(until: 1_000 + 750, lengthMinutes: 25, now: now), 0.5, accuracy: 0.001)
        XCTAssertEqual(FocusClock.part(until: 1_000, lengthMinutes: 0, now: now), 0)
        XCTAssertEqual(FocusClock.step(5, by: -5), 5)
        XCTAssertEqual(FocusClock.step(180, by: 5), 180)
        XCTAssertEqual(FocusClock.step(25, by: 5), 30)
    }

    func testCheckInNext() {
        XCTAssertEqual(CheckInNext.suggest(mood: 3, pull: "stress"), .breathe)
        XCTAssertEqual(CheckInNext.suggest(mood: 2, pull: "bored"), .instead)
        XCTAssertEqual(CheckInNext.suggest(mood: 1, pull: "tired"), .rest)
        XCTAssertEqual(CheckInNext.suggest(mood: 4, pull: "alone"), .reachOut)
        XCTAssertEqual(CheckInNext.suggest(mood: 0, pull: "none"), .gentle)
        XCTAssertEqual(CheckInNext.suggest(mood: 3, pull: "none"), .keep)
        XCTAssertNil(CheckInNext.keep.actionKey)
        XCTAssertEqual(CheckInNext.rest.actionKey, "u.next.rest.action")
    }

    func testWeeklyRecap() {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "UTC")!; cal.firstWeekday = 2
        // Tuesday 24 November 2026: last week is Mon 16 to Sun 22.
        let now = cal.date(from: DateComponents(year: 2026, month: 11, day: 24, hour: 12))!
        let weeks = WeeklyRecap.weeks(now: now, calendar: cal)!
        XCTAssertEqual(weeks.last.first, "2026-11-16")
        XCTAssertEqual(weeks.last.last, "2026-11-22")
        XCTAssertEqual(weeks.before.first, "2026-11-09")
        let feed = ["2026-11-16": 100, "2026-11-17": 100, "2026-11-09": 200, "2026-11-10": 200]
        let recap = WeeklyRecap.make(now: now, feed: feed, gains: ["2026-11-16": 60], before: 180,
                                     breaths: ["2026-11-18": 2, "2026-11-23": 5],
                                     pulls: ["2026-11-17": "tired", "2026-11-19": "tired", "2026-11-20": "none"], calendar: cal)!
        XCTAssertEqual(recap.weekKey, "2026-11-16")
        XCTAssertEqual(recap.stats.average, 100)
        XCTAssertEqual(recap.stats.givenBack, 60)
        XCTAssertEqual(recap.pauses, 2)
        XCTAssertEqual(recap.checkIns, 3)
        XCTAssertEqual(recap.topPull, "tired")
        XCTAssertEqual(recap.change, -50)
        XCTAssertTrue(recap.hasAnything)
        let empty = WeeklyRecap.make(now: now, feed: [:], gains: [:], before: 180, breaths: [:], pulls: [:], calendar: cal)!
        XCTAssertFalse(empty.hasAnything)
        XCTAssertNil(empty.change)
    }

    func testPullHours() {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "UTC")!
        let day = cal.date(from: DateComponents(year: 2026, month: 11, day: 20))!.timeIntervalSince1970
        let times = [21, 21, 22, 22, 9, 23].map { day + Double($0 * 3600 + 60) }
        let b = PullHours.buckets(times, calendar: cal)
        XCTAssertEqual(b[21], 2); XCTAssertEqual(b[22], 2); XCTAssertEqual(b.reduce(0, +), 6)
        XCTAssertEqual(PullHours.peak(b), 21)
        XCTAssertNil(PullHours.peak(PullHours.buckets(Array(times.prefix(4)), calendar: cal)))
        var wrap = Array(repeating: 0, count: 24); wrap[23] = 3; wrap[0] = 3
        XCTAssertEqual(PullHours.peak(wrap), 23)
        XCTAssertEqual(PullHours.slot(beforeHour: 21), "evening")
        XCTAssertEqual(PullHours.slot(beforeHour: 23), "bed")
        XCTAssertEqual(PullHours.slot(beforeHour: 14), "work")
        XCTAssertEqual(PullHours.slot(beforeHour: 2), "bed")
        XCTAssertEqual(PullHours.slot(beforeHour: 8), "morning")
    }

    // MARK: - The colour of the moment (matches Android's GlassMoodTest)

    func testMoodPutsTheMostUrgentStateFirst() {
        XCTAssertEqual(UnrotMood.of(look: .broken, focusRunning: true, quietNow: true), .slip)
        XCTAssertEqual(UnrotMood.of(look: .cracked, focusRunning: true, quietNow: true), .hard)
        XCTAssertEqual(UnrotMood.of(look: .clear, focusRunning: true, quietNow: true), .night)
        XCTAssertEqual(UnrotMood.of(look: .gold, focusRunning: false, quietNow: true), .night)
        XCTAssertEqual(UnrotMood.of(look: .clear, focusRunning: true, quietNow: false), .working)
        XCTAssertEqual(UnrotMood.of(look: .gold, focusRunning: false, quietNow: false), .rest)
        XCTAssertEqual(UnrotMood.of(look: .clear, focusRunning: false, quietNow: false), .growing)
    }

    // MARK: - Unrot Plus (matches Android's PlusGateTest)

    func testPlusGateKeepsThreeRulesAndTwoWoodsFree() {
        XCTAssertTrue(PlusGate.open(.moreRules, plus: false, have: 2))
        XCTAssertFalse(PlusGate.open(.moreRules, plus: false, have: 3))
        XCTAssertTrue(PlusGate.open(.moreRules, plus: true, have: 40))
        XCTAssertTrue(PlusGate.open(.moreWoods, plus: false, have: 1))
        XCTAssertFalse(PlusGate.open(.moreWoods, plus: false, have: 2))
        XCTAssertFalse(PlusGate.open(.treeKinds, plus: false))
        XCTAssertTrue(PlusGate.open(.seasons, plus: true))
    }

    func testPlusIsOnWhileASubscriptionRunsOrForGood() {
        XCTAssertFalse(PlusGate.active(now: 1000, paidUntil: 0, lifetime: false))
        XCTAssertTrue(PlusGate.active(now: 1000, paidUntil: 2000, lifetime: false))
        XCTAssertFalse(PlusGate.active(now: 3000, paidUntil: 2000, lifetime: false))
        XCTAssertTrue(PlusGate.active(now: 3000, paidUntil: 0, lifetime: true))
        XCTAssertTrue(PlusGate.active(now: 3000, paidUntil: 0, lifetime: false, giftUntil: 4000))
        XCTAssertFalse(PlusGate.active(now: 5000, paidUntil: 0, lifetime: false, giftUntil: 4000))
    }

    // MARK: - Plus paywall placement, prices and the gift (BUILD.md, 6 Dec)

    func testLocalSplitCoversEveryDesignAndGiftEvenly() {
        var designs: [PaywallPlacement.Design: Int] = [:], gifts: [PaywallPlacement.Gift: Int] = [:]
        for roll in UInt32(0)..<1200 {
            let p = PaywallPlacement.local(roll: roll)
            XCTAssertEqual(p.plans, .ym)
            designs[p.design, default: 0] += 1
            gifts[p.gift, default: 0] += 1
        }
        XCTAssertEqual(designs.values.sorted(), [300, 300, 300, 300])
        XCTAssertEqual(gifts.values.sorted(), [400, 400, 400])
        XCTAssertEqual(PaywallPlacement.local(roll: 5), PaywallPlacement(design: .b, plans: .ym, gift: .store))
    }

    func testRemoteMetadataWinsKeyByKey() {
        let local = PaywallPlacement.local(roll: 5)
        let all = PaywallPlacement.resolve(remote: ["design": "D", "plans": "wy", "gift": "nocard"], roll: 5)
        XCTAssertEqual(all, PaywallPlacement(design: .d, plans: .wy, gift: .nocard))
        let some = PaywallPlacement.resolve(remote: ["plans": "yw", "design": "Z"], roll: 5)
        XCTAssertEqual(some, PaywallPlacement(design: local.design, plans: .yw, gift: local.gift))
        XCTAssertEqual(PaywallPlacement.resolve(remote: [:], roll: 5), local)
    }

    func testSavePercentComesFromStorePrices() {
        // €29.99 a year against €1.25 a week and €4.99 a month (the mockup's 54% and 50%).
        XCTAssertEqual(PlusPrices.savePercent(longer: Decimal(string: "29.99")!, shorter: Decimal(string: "1.25")!, periods: 52), 54)
        XCTAssertEqual(PlusPrices.savePercent(longer: Decimal(string: "29.99")!, shorter: Decimal(string: "4.99")!, periods: 12), 50)
        XCTAssertEqual(PlusPrices.savePercent(longer: 100, shorter: 1, periods: 52), 0)
        XCTAssertEqual(PlusPrices.savePercent(longer: 10, shorter: 0, periods: 12), 0)
        XCTAssertEqual(PlusPrices.daysAYear(minutesADay: 112), 28)
        XCTAssertEqual(PlusPrices.daysAYear(minutesADay: 0), 0)
    }

    func testGiftAndTrialReminderNeverComeAtNight() {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Berlin")!
        func at(_ day: Int, _ hour: Int, _ minute: Int = 0) -> Date {
            calendar.date(from: DateComponents(year: 2026, month: 12, day: day, hour: hour, minute: minute))!
        }
        XCTAssertEqual(PlusGiftClock.due(chosen: at(6, 13, 40), calendar: calendar), at(6, 16, 40))
        XCTAssertEqual(PlusGiftClock.due(chosen: at(6, 19, 30), calendar: calendar), at(7, 9))
        XCTAssertEqual(PlusGiftClock.due(chosen: at(6, 1, 0), calendar: calendar), at(6, 9))
        XCTAssertEqual(PlusGiftClock.due(chosen: at(6, 3, 30), calendar: calendar), at(6, 6, 30))
        XCTAssertEqual(PlusGiftClock.trialReminder(start: at(6, 14), days: 7, calendar: calendar), at(11, 14))
        XCTAssertEqual(PlusGiftClock.trialReminder(start: at(6, 23), days: 30, calendar: calendar), calendar.date(from: DateComponents(year: 2027, month: 1, day: 4, hour: 9))!)
        XCTAssertNil(PlusGiftClock.trialReminder(start: at(6, 14), days: 0, calendar: calendar))
    }

    // MARK: - Your wood (same layout as Android's placeTrees)

    func testWoodKeepsTreesOffThePath() {
        for count in [1, 4, 7, 18, 24, 45] {
            let spots = WoodLayout.spots(count: count)
            XCTAssertEqual(spots.count, count)
            for spot in spots {
                let x = spot.x * 360
                XCTAssertFalse(x > 160 && x < 222, "a tree stands on the path at \(x) for \(count) trees")
                XCTAssertTrue(spot.y > 0.4 && spot.y < 0.95)
            }
        }
        XCTAssertTrue(WoodLayout.spots(count: 0).isEmpty)
    }

    func testWoodKindsAreEarnedWithDays() {
        XCTAssertEqual(WoodLayout.kind(dayNumber: 1), "oak")
        XCTAssertEqual(WoodLayout.kind(dayNumber: 6), "oak")
        XCTAssertTrue(["oak", "pine"].contains(WoodLayout.kind(dayNumber: 9)))
        XCTAssertFalse((1..<45).map { WoodLayout.kind(dayNumber: $0) }.contains("willow"))
    }

    // MARK: - Glass growth (water), as Android's GlassGrowthTest

    func testLightDayGrowsAsFastAsHeavyOne() {
        let hour = 60
        let heavy = GlassGrowth.timeWater(givenBack: 90, before: 3 * hour)
        let light = GlassGrowth.timeWater(givenBack: 30, before: hour)
        XCTAssertEqual(heavy, 90, "the reference day counts minute for minute")
        XCTAssertEqual(light, heavy, "halving one hour waters as much as halving three")
        XCTAssertEqual(GlassGrowth.timeWater(givenBack: 2 * hour, before: 6 * hour), 2 * hour, "a heavier day is not weighed down")
        XCTAssertEqual(GlassGrowth.timeWater(givenBack: 10, before: 0), 10, "an unknown before counts minute for minute")
        XCTAssertEqual(GlassGrowth.timeWater(givenBack: 5, before: 10), 30, "a very light day is weighed up six times at most")
        XCTAssertEqual(GlassGrowth.timeWater(givenBack: -5, before: hour), 0, "nothing given back is no water")
    }

    func testActsAndTotals() {
        XCTAssertEqual(GlassGrowth.actsWater(0), 0)
        XCTAssertEqual(GlassGrowth.actsWater(1), 5, "the first act reaches the sprout")
        XCTAssertEqual(GlassGrowth.actsWater(9), 15, "three acts a day give water, more do not")
        XCTAssertEqual(GlassGrowth.actsWater(-2), 0)
        XCTAssertEqual(GlassGrowth.total(time: 10, clean: 15, acts: 5, reachedBefore: 0), 30, "the three sources add up")
        XCTAssertEqual(GlassGrowth.total(time: 0, clean: 0, acts: 0, reachedBefore: 40), 40, "water never goes down")
    }

    func testStagesOnWaterAndPlanting() {
        let hour = 60
        XCTAssertEqual(GlassGrowth.stage(0), 0)
        XCTAssertEqual(GlassGrowth.stage(5), 1)
        XCTAssertEqual(GlassGrowth.stage(59), 2)
        XCTAssertEqual(GlassGrowth.stage(24 * hour), 6)
        XCTAssertEqual(GlassGrowth.toNext(0), 5)
        XCTAssertEqual(GlassGrowth.part(10), 0.5, accuracy: 0.0001)
        let quietDay = GlassGrowth.cleanDay + GlassGrowth.actsWater(3)
        XCTAssertEqual(quietDay, 30, "a clean day with three acts is half an hour of water")
        XCTAssertEqual(GlassGrowth.stage(2 * quietDay), 3, "two such days make a young plant")
        let jar = GlassGrowth.jar
        XCTAssertEqual(jar, 30 * hour, "the tree stands a quarter longer, then it is planted")
        XCTAssertEqual(GlassGrowth.stage(jar - 1), 6)
        XCTAssertEqual(GlassGrowth.jarTrees(jar - 1), 0)
        XCTAssertEqual(GlassGrowth.stage(jar), 0)
        XCTAssertEqual(GlassGrowth.jarTrees(jar), 1)
        XCTAssertEqual(GlassGrowth.stage(jar + 5), 1, "the second plant sprouts like the first")
        XCTAssertEqual(GlassGrowth.jarTrees(3 * jar + hour), 3)
        XCTAssertEqual(GlassGrowth.toNext(26 * hour), 4 * hour, "a tree counts down to planting")
        let water = GlassWater(total: jar + 3)
        XCTAssertEqual(water.jarNumber, 2)
        XCTAssertEqual(water.step, GlassStage.last + 1, "the new seed is a step on, but stage 0")
        XCTAssertEqual(GlassWater(total: 26 * hour).toPlanting, 4 * hour)
        XCTAssertNil(GlassWater(total: 26 * hour).toNextStage)
    }

    func testLedgerSettlesFinishedDaysOnce() {
        let breaths = ["2026-11-20": 5, "2026-11-21": 1]
        let first = GlassGrowth.settle(WaterLedger(), startDay: "2026-11-20", today: "2026-11-23",
                                       brokenDays: ["2026-11-21"], acts: { breaths[$0] ?? 0 })
        XCTAssertEqual(first.settledThrough, "2026-11-22")
        XCTAssertEqual(first.cleanDays, 2, "the 21st broke; the 20th and 22nd were clean")
        XCTAssertEqual(first.clean, 30)
        XCTAssertEqual(first.actCount, 4, "three of five on the 20th, one on the 21st")
        XCTAssertEqual(first.acts, 20)
        let again = GlassGrowth.settle(first, startDay: "2026-11-20", today: "2026-11-23", brokenDays: [], acts: { _ in 3 })
        XCTAssertEqual(again, first, "a settled day is never counted twice")
        let back = GlassGrowth.settle(first, startDay: "2026-11-20", today: "2026-11-21", brokenDays: [], acts: { _ in 3 })
        XCTAssertEqual(back, first, "a clock moved backwards settles nothing")
    }

    func testStagePathOnWaterDatesTheCurrentJar() {
        let days = ["2026-11-20": 10, "2026-11-21": 50, "2026-11-22": GlassGrowth.jar - 10]
        let first = StagePath.steps(dailyWater: days, startDay: "2026-11-20", jarTrees: 0)
        XCTAssertEqual(first[1].reached, "2026-11-20")
        XCTAssertEqual(first[3].reached, "2026-11-21")
        let second = StagePath.steps(dailyWater: days, startDay: "2026-11-20", jarTrees: 1)
        XCTAssertEqual(second[0].reached, "2026-11-22")
        XCTAssertEqual(second[2].reached, "2026-11-22")
        XCTAssertNil(second[3].reached)
    }

    // MARK: - Tree runs, as Android's TreeRunsTest

    func testEveryCleanDayPlantsATree() {
        let d0 = 2_000
        let first = TreeRuns.read(startDay: d0, today: d0, brokenDays: [])
        XCTAssertTrue(first.trees.isEmpty); XCTAssertEqual(first.planted, 0); XCTAssertEqual(first.todayKind, "oak"); XCTAssertNil(first.yesterday)
        let fourth = TreeRuns.read(startDay: d0, today: d0 + 3, brokenDays: [])
        XCTAssertEqual(fourth.trees.map(\.kind), ["oak", "pine", "olive"]); XCTAssertEqual(fourth.planted, 3); XCTAssertEqual(fourth.inARow, 3)
        XCTAssertEqual(fourth.todayKind, "oak"); XCTAssertEqual(fourth.yesterday?.day, d0 + 2)
        // Chosen kinds stay with their day; today grows the choice; unknown kinds fall back.
        let kinds = TreeRuns.read(startDay: d0, today: d0 + 3, brokenDays: [], chosen: [d0 + 1: "cherry", d0 + 2: "palm"], todayChoice: "lemon")
        XCTAssertEqual(kinds.trees.map(\.kind), ["oak", "cherry", "olive"]); XCTAssertEqual(kinds.todayKind, "lemon")
    }

    func testASlipDriesOnlyThatDaysTreeAndAWillowFollows() {
        let d0 = 2_000, slip = d0 + 5
        let slipDay = TreeRuns.read(startDay: d0, today: slip, brokenDays: [slip])
        XCTAssertTrue(slipDay.todayDry); XCTAssertEqual(slipDay.planted, 5)
        let after = TreeRuns.read(startDay: d0, today: slip + 1, brokenDays: [slip], todayChoice: "lemon")
        XCTAssertEqual(after.todayKind, TreeRuns.willow, "a willow, whatever was chosen")
        XCTAssertTrue(after.trees[5].dry); XCTAssertEqual(after.dryTrees, 1); XCTAssertEqual(after.planted, 5); XCTAssertEqual(after.inARow, 0)
        let later = TreeRuns.read(startDay: d0, today: slip + 3, brokenDays: [slip])
        XCTAssertEqual(later.trees[6].kind, TreeRuns.willow); XCTAssertFalse(later.trees[6].dry)
        XCTAssertEqual(later.inARow, 2); XCTAssertEqual(later.planted, 7)
        // Sealed days keep a gold band; a dry day's seal does not count.
        let sealed = TreeRuns.read(startDay: d0, today: d0 + 4, brokenDays: [d0 + 2], sealedDays: [d0 + 1, d0 + 2, d0 + 4])
        XCTAssertTrue(sealed.trees[1].sealed); XCTAssertEqual(sealed.sealedTrees, 1); XCTAssertTrue(sealed.todaySealed)
        // Every 30th clean day in a row is a great tree.
        let month = TreeRuns.read(startDay: d0, today: d0 + 30, brokenDays: [])
        XCTAssertTrue(month.trees[29].great); XCTAssertFalse(month.trees[28].great); XCTAssertEqual(month.greatTrees, 1)
        let eve = TreeRuns.read(startDay: d0, today: d0 + 29, brokenDays: [])
        XCTAssertTrue(eve.todayGreat); XCTAssertEqual(eve.daysToGreat, 1); XCTAssertEqual(first(d0).daysToGreat, 30)
        // Bad input never breaks it.
        XCTAssertTrue(TreeRuns.read(startDay: d0 + 5, today: d0, brokenDays: []).trees.isEmpty)
        XCTAssertEqual(TreeRuns.read(startDay: d0, today: d0 + 3, brokenDays: [d0 - 9, d0 + 99]).dryTrees, 0)
    }

    private func first(_ d0: Int) -> TreeRuns.Forest { TreeRuns.read(startDay: d0, today: d0, brokenDays: []) }

    func testTheTreeGrowsWithTheClockAndTheDayEndsWhenThePersonSays() {
        XCTAssertEqual(TreeRuns.dayOf(calendarDay: 100, minute: 60, dayEndHour: 0), 100)
        XCTAssertEqual(TreeRuns.dayOf(calendarDay: 100, minute: 60, dayEndHour: 3), 99)
        XCTAssertEqual(TreeRuns.dayOf(calendarDay: 100, minute: 300, dayEndHour: 9), 100, "never later than 4 am")
        XCTAssertEqual([7 * 60, 9 * 60, 11 * 60, 13 * 60 + 5, 18 * 60, 23 * 60 + 59].map { TreeRuns.stageAt(minute: $0, dayEndHour: 0) }, [0, 1, 2, 3, 4, 4])
        XCTAssertEqual(TreeRuns.stageAt(minute: 60, dayEndHour: 3), 4)
        XCTAssertEqual(TreeRuns.stageHour(3), 13); XCTAssertEqual(TreeRuns.stageHour(99), 18)
        XCTAssertEqual(TreeRuns.dayPart(minute: 9 * 60, dayEndHour: 0), 0.5); XCTAssertEqual(TreeRuns.dayPart(minute: 60, dayEndHour: 2), 1)
        XCTAssertEqual([9, 10, 30, 365].map(TreeRuns.level), [0, 1, 2, 4])
        XCTAssertEqual(TreeRuns.nextLevelAt(18), 30); XCTAssertNil(TreeRuns.nextLevelAt(400))
        XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 0), "tree_soil"); XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 3), "tree_sapling")
        XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 4), "tree_lemon"); XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 4, dry: true), "tree_dry")
    }

    func testSeedsOpenWithTimeGivenBack() {
        XCTAssertTrue(TreeRuns.seedOpen("oak", givenBack: 0) && TreeRuns.seedOpen("pine", givenBack: 0) && TreeRuns.seedOpen("olive", givenBack: 0))
        XCTAssertFalse(TreeRuns.seedOpen("cherry", givenBack: 179)); XCTAssertTrue(TreeRuns.seedOpen("cherry", givenBack: 180))
        XCTAssertTrue(TreeRuns.seedOpen("maple", givenBack: 360)); XCTAssertFalse(TreeRuns.seedOpen("lemon", givenBack: 719))
        XCTAssertFalse(TreeRuns.seedOpen("palm", givenBack: 99_999)); XCTAssertNil(TreeRuns.seedMinutes("palm"))
        XCTAssertEqual(TreeRuns.nextSeed(givenBack: 0), "cherry"); XCTAssertEqual(TreeRuns.nextSeed(givenBack: 400), "lemon")
        XCTAssertNil(TreeRuns.nextSeed(givenBack: 720))
        XCTAssertEqual(TreeRuns.kind(2), "olive"); XCTAssertEqual(TreeRuns.kind(3), "oak")
    }

    func testFullnessIsMeasuredAgainstTheOwnUsualDay() {
        XCTAssertEqual(TreeRuns.fullness(givenBack: 15, before: 60, acts: 0), 1)
        XCTAssertEqual(TreeRuns.fullness(givenBack: 15, before: 240, acts: 0), 0.25)
        XCTAssertEqual(TreeRuns.fullness(givenBack: 60, before: 240, acts: 0), 1)
        XCTAssertEqual(TreeRuns.fullness(givenBack: 0, before: 240, acts: 2), 0.2, accuracy: 1e-9)
        XCTAssertEqual(TreeRuns.fullness(givenBack: 0, before: 240, acts: 9), 0.3, accuracy: 1e-9)
        XCTAssertEqual(TreeRuns.fullness(givenBack: -5, before: 0, acts: -1), 0)
        XCTAssertEqual(TreeRuns.fullDayMinutes(before: 20), 10); XCTAssertEqual(TreeRuns.fullDayMinutes(before: 0), 30)
    }

    /// Keep Unlure on in Safari: close only when wanted, allowed and seen off; never guess.
    func testSafariGuardDecides() {
        XCTAssertEqual(UnlureSafariGuard.decide(wanted: true, screenTimeApproved: true, extensionOn: false), .close)
        XCTAssertEqual(UnlureSafariGuard.decide(wanted: true, screenTimeApproved: true, extensionOn: true), .open)
        XCTAssertEqual(UnlureSafariGuard.decide(wanted: true, screenTimeApproved: true, extensionOn: nil), .keep)
        XCTAssertEqual(UnlureSafariGuard.decide(wanted: false, screenTimeApproved: true, extensionOn: false), .open)
        XCTAssertEqual(UnlureSafariGuard.decide(wanted: true, screenTimeApproved: false, extensionOn: false), .open)
    }

    // MARK: - The link with Unlure in Safari

    private func linkDefaults() -> UserDefaults {
        let name = "unlure.link.tests.\(UUID().uuidString)"
        return UserDefaults(suiteName: name)!
    }

    func testLinkReadsTheAppsOwnKeys() {
        XCTAssertEqual(UnlureSafariLink.focusKey, UnrotStore.Key.focusUntil)
        XCTAssertEqual(UnlureSafariLink.startedKey, UnrotStore.Key.started)
        XCTAssertEqual(UnlureSafariLink.answersKey, UnrotStore.Key.answers)
    }

    func testLinkAnswersFocusLockReasonAndStartDay() throws {
        let defaults = linkDefaults()
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        var answers = UnrotStore.Answers()
        answers.reason = "  Time for my kids \nmore"
        defaults.set(try JSONEncoder().encode(answers), forKey: UnrotStore.Key.answers)
        defaults.set(now.addingTimeInterval(-86400 * 3), forKey: UnrotStore.Key.started)
        defaults.set(now.timeIntervalSince1970 + 600, forKey: UnrotStore.Key.focusUntil)
        UnlureSafariLink.publishLock(until: now.addingTimeInterval(3600), defaults: defaults)

        let link = try XCTUnwrap(UnlureSafariLink.answer(["op": "link", "version": "1.2.0", "access": "some",
                                                          "day": "2027-01-15", "walked": 2], defaults: defaults, now: now))
        XCTAssertEqual(link["ok"] as? Bool, true)
        XCTAssertEqual(link["reason"] as? String, "Time for my kids")
        XCTAssertEqual(link["focusUntil"] as? Double, (now.timeIntervalSince1970 + 600) * 1000)
        XCTAssertEqual(link["lockUntil"] as? Double, (now.timeIntervalSince1970 + 3600) * 1000)
        XCTAssertEqual(link["since"] as? Double, (now.timeIntervalSince1970 - 86400 * 3) * 1000)

        XCTAssertNil(UnlureSafariLink.answer(["op": "decide", "url": "https://example.com/"], defaults: defaults, now: now),
                     "Safari never asks about a page")
        XCTAssertNil(UnlureSafariLink.answer(["op": "removeRule"], defaults: defaults, now: now))

        // After Focus and the lock, Safari is told so.
        let later = UnlureSafariLink.answer(["op": "link"], defaults: defaults, now: now.addingTimeInterval(7200))
        XCTAssertEqual(later?["focusUntil"] as? Double, 0)
        XCTAssertEqual(later?["lockUntil"] as? Double, 0)
    }

    func testLinkRecordsCheckInsAndWatersOncePerWalkAway() {
        let defaults = linkDefaults()
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        XCTAssertFalse(UnlureSafariLink.fresh(defaults, now: now))
        _ = UnlureSafariLink.answer(["op": "link", "version": "1.2.0", "access": "some", "day": "2027-01-15", "walked": 2],
                                    defaults: defaults, now: now)
        XCTAssertTrue(UnlureSafariLink.fresh(defaults, now: now.addingTimeInterval(3600)))
        XCTAssertFalse(UnlureSafariLink.fresh(defaults, now: now.addingTimeInterval(2 * 86400)))
        XCTAssertTrue(UnlureSafariLink.limitedAccess(defaults))
        XCTAssertEqual(UnlureSafariLink.takeWalkAways(defaults: defaults), 2)
        XCTAssertEqual(UnlureSafariLink.takeWalkAways(defaults: defaults), 0, "each walk-away waters once")
        // A count that went down (a cleared book in Safari) never takes water back or waters twice.
        _ = UnlureSafariLink.answer(["op": "link", "day": "2027-01-15", "walked": 1], defaults: defaults, now: now)
        XCTAssertEqual(UnlureSafariLink.takeWalkAways(defaults: defaults), 0)
        _ = UnlureSafariLink.answer(["op": "link", "day": "2027-01-15", "walked": 3, "access": "all"], defaults: defaults, now: now)
        XCTAssertEqual(UnlureSafariLink.takeWalkAways(defaults: defaults), 1)
        XCTAssertFalse(UnlureSafariLink.limitedAccess(defaults))
        // Nonsense is not kept.
        _ = UnlureSafariLink.answer(["op": "link", "day": "../x", "walked": 900, "access": "everything"], defaults: defaults, now: now)
        XCTAssertEqual((defaults.dictionary(forKey: UnlureSafariLink.walkedKey) as? [String: Int])?.keys.sorted(), ["2027-01-15"])
        XCTAssertEqual(defaults.string(forKey: UnlureSafariLink.accessKey), "all")
    }
}
