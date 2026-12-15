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

    func testNotesSearchMatchesEveryWordWithoutCaseOrAccents() {
        let note = "Café walks helped when I felt TIRED at night"
        XCTAssertTrue(NotesSearch.matches(note, query: "cafe tired"))
        XCTAssertTrue(NotesSearch.matches(note, query: "  NIGHT   walks  "))
        XCTAssertTrue(NotesSearch.matches(note, query: ""))
        XCTAssertFalse(NotesSearch.matches(note, query: "cafe worried"))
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
                                "kind", "planted", "dayEnd", "fireRun", "fireDay", "fireToday"])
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

    // MARK: - Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md)

    func testFocusPlanEnds() {
        XCTAssertEqual(FocusPlan(kind: .minutes, minutes: 50).span, 50 * 60)
        // ∞ is stored as 4 h 10 min; ∞ with Locked runs 12 h.
        XCTAssertEqual(FocusPlan(kind: .open).span, 4 * 3600 + 600)
        XCTAssertEqual(FocusPlan(kind: .open, strength: .locked).span, 12 * 3600)
        // Rounds: 4 × 25 with three 5-minute breaks = 115 minutes.
        XCTAssertEqual(FocusPlan(kind: .rounds).span, 115 * 60)
        XCTAssertEqual(FocusPlan(kind: .minutes, minutes: 90).end(from: 1_000), 1_000 + 5_400)
        // The dial: 5 to 240 in fives.
        XCTAssertEqual(FocusPlan.exact(2), 5)
        XCTAssertEqual(FocusPlan.exact(243), 240)
        XCTAssertEqual(FocusPlan.exact(37), 35)
        XCTAssertEqual(FocusPlan(kind: .minutes, minutes: 500).minutes, 240)
        XCTAssertTrue(FocusPlan(kind: .open).asksStillHere)
        XCTAssertFalse(FocusPlan(kind: .open, strength: .locked).asksStillHere)
        XCTAssertFalse(FocusPlan(kind: .minutes).asksStillHere)
        XCTAssertTrue(FocusPlan(kind: .rounds).countsUp)
        XCTAssertFalse(FocusPlan(kind: .minutes).countsUp)
    }

    func testFocusPlanWords() {
        let study = FocusPlan(kind: .open, strength: .firm, closes: .all, intention: "Study")
        XCTAssertEqual(study.summary, "∞ · All but basics · Firm")
        XCTAssertEqual(study.logKind, "∞ · Firm")
        XCTAssertEqual(FocusPlan(kind: .rounds, closes: .feeds).summary, "4 × 25 · Feeds · Gentle")
        XCTAssertEqual(FocusPlan(kind: .minutes, minutes: 90, strength: .locked).logKind, "90 m · Locked")
        // Old or partial saves decode with defaults.
        let partial = try! JSONDecoder().decode(FocusPlan.self, from: Data(#"{"kind":"open"}"#.utf8))
        XCTAssertEqual(partial, FocusPlan(kind: .open))
        let round = try! JSONDecoder().decode(FocusPlan.self, from: JSONEncoder().encode(study))
        XCTAssertEqual(round, study)
    }

    func testFocusOpenStillHere() {
        var run = FocusRun(plan: FocusPlan(kind: .open), start: 0)
        XCTAssertEqual(run.end, 15_000)
        XCTAssertFalse(run.stillHereDue(4 * 3600 - 1))
        XCTAssertTrue(run.stillHereDue(4 * 3600))
        XCTAssertFalse(run.stillHereDue(15_000))
        // "Yes" pushes the end 4 h further; the next ask comes at 8 h.
        run.stillHere()
        XCTAssertEqual(run.end, 15_000 + 4 * 3600)
        XCTAssertFalse(run.stillHereDue(4 * 3600 + 60))
        XCTAssertTrue(run.stillHereDue(8 * 3600))
        // No answer: it ends at the stored end and the time is kept.
        XCTAssertTrue(run.over(run.end))
        XCTAssertEqual(run.focused(run.end + 999), Int(run.end))
        XCTAssertFalse(FocusRun(plan: FocusPlan(kind: .open, strength: .locked), start: 0).stillHereDue(12 * 3600 - 60))
    }

    func testFocusBreaksAndAddFive() {
        var run = FocusRun(plan: FocusPlan(kind: .open), start: 0)
        run.takeBreak(600)
        XCTAssertTrue(run.onBreak(700))
        XCTAssertEqual(run.breakLeft(700), 200)
        XCTAssertEqual(run.focused(700), 600)
        XCTAssertEqual(run.focused(1_200), 900)   // the 5-minute break is not counted
        run.takeBreak(1_500)
        run.endBreak(1_560)                          // "Back" after a minute
        XCTAssertFalse(run.onBreak(1_600))
        XCTAssertEqual(run.focused(1_600), 1_600 - 300 - 60)
        var timed = FocusRun(plan: FocusPlan(kind: .minutes, minutes: 25), start: 0)
        timed.takeBreak(60)                          // no break on a timed Focus
        XCTAssertFalse(timed.onBreak(61))
        timed.addFive()
        XCTAssertEqual(timed.end, 30 * 60)
        XCTAssertEqual(timed.remaining(29 * 60), 60)
        // iOS needs 15 minutes of schedule at least.
        XCTAssertEqual(timed.scheduleEnd(now: 25 * 60), 40 * 60)
        XCTAssertEqual(timed.scheduleEnd(now: 0), 30 * 60)
    }

    func testFocusRounds() {
        let run = FocusRun(plan: FocusPlan(kind: .rounds), start: 0)
        XCTAssertEqual(run.rounds(60).round, 1)
        XCTAssertFalse(run.rounds(60).onBreak)
        let firstBreak = run.rounds(26 * 60)
        XCTAssertEqual(firstBreak.round, 1)
        XCTAssertTrue(firstBreak.onBreak)
        XCTAssertEqual(firstBreak.breakLeft, 4 * 60)
        XCTAssertEqual(firstBreak.done, 1)
        XCTAssertEqual(run.rounds(31 * 60).round, 2)
        XCTAssertEqual(run.rounds(100 * 60).round, 4)
        XCTAssertEqual(run.rounds(115 * 60).done, 4)
        XCTAssertFalse(run.rounds(115 * 60).onBreak)
        // Breaks are not focused time: 115 minutes hold 100 focused.
        XCTAssertEqual(run.focused(115 * 60), 100 * 60)
        XCTAssertEqual(run.focused(28 * 60), 25 * 60)
        XCTAssertTrue(run.onBreak(28 * 60))
    }

    func testFocusEmergency() {
        var run = FocusRun(plan: FocusPlan(kind: .open, strength: .locked), start: 0)
        XCTAssertNil(run.emergencyLeft(100))
        run.emergencyFrom = 100
        XCTAssertEqual(run.emergencyLeft(100), 900)
        XCTAssertEqual(run.emergencyLeft(1_000), 0)
    }

    func testFocusGrowthAndBeads() {
        XCTAssertEqual(FocusGrowth.jarArt(focused: 24 * 60), "glass_seed")
        XCTAssertEqual(FocusGrowth.jarArt(focused: 25 * 60), "glass_sprout")
        XCTAssertEqual(FocusGrowth.jarArt(focused: 89 * 60), "glass_sprout")
        XCTAssertEqual(FocusGrowth.jarArt(focused: 90 * 60), "glass_tree")
        XCTAssertEqual(FocusGrowth.beads(focused: 49 * 60), 1)
        XCTAssertEqual(FocusGrowth.beads(focused: 50 * 60), 2)
        XCTAssertEqual(FocusText.short(seconds: 30), "<1 m")
        XCTAssertEqual(FocusText.short(seconds: 48 * 60), "48 m")
        XCTAssertEqual(FocusText.short(seconds: 72 * 60), "1 h 12 m")
        XCTAssertEqual(FocusText.hoursMinutes(seconds: 72 * 60), "1:12")
    }

    func testFocusLogAndWeek() {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "UTC")!
        cal.firstWeekday = 2
        // Sunday 6 December 2026, 21:00: the week began on Monday 30 November.
        let now = cal.date(from: DateComponents(year: 2026, month: 12, day: 6, hour: 21))!
        let run = FocusRun(plan: FocusPlan(kind: .minutes, minutes: 50, strength: .firm, intention: "Study"),
                           start: now.timeIntervalSince1970 - 3_000)
        let entry = FocusLogEntry.make(run: run, now: now.timeIntervalSince1970, pulls: 2, ending: .complete, calendar: cal)
        XCTAssertEqual(entry.focused, 3_000)
        XCTAssertEqual(entry.marks, 2)
        XCTAssertEqual(entry.kind, "50 m · Firm")
        XCTAssertEqual(entry.day, "2026-12-06")
        var log: [FocusLogEntry] = []
        for i in 0..<205 {
            var e = entry
            e.at = Double(i)
            log = FocusLog.appending(e, to: log)
        }
        XCTAssertEqual(log.count, FocusLog.keep)
        XCTAssertEqual(log.first?.at, 5)
        log = FocusLog.updating(log, at: 10, note: "Read 40 pages", felt: "Quieter")
        XCTAssertEqual(log.first { $0.at == 10 }?.note, "Read 40 pages")
        XCTAssertEqual(log.first { $0.at == 10 }?.felt, "Quieter")

        var monday = entry
        monday.at = 1; monday.day = "2026-11-30"; monday.focused = 3_600
        var lastWeek = entry
        lastWeek.at = 2; lastWeek.day = "2026-11-29"; lastWeek.focused = 9_999
        let week = FocusWeek.make(log: [lastWeek, monday, entry], now: now, calendar: cal)
        XCTAssertEqual(week.total, 6_600)
        XCTAssertEqual(week.days.count, 7)
        XCTAssertEqual(week.days.first?.letter, "M")
        XCTAssertEqual(week.days.first?.seconds, 3_600)
        XCTAssertEqual(week.days.last?.seconds, 3_000)
        XCTAssertTrue(week.days.last?.today ?? false)
        XCTAssertEqual(week.sessions.map(\.day), ["2026-12-06", "2026-11-30"])
        XCTAssertEqual(week.goalPart, 6_600.0 / 36_000, accuracy: 0.0001)
    }

    func testFocusPresets() {
        let study = FocusPlan(kind: .open, strength: .firm, closes: .all, intention: "Study")
        var (list, added) = FocusPresets.saving(study, into: [])
        XCTAssertTrue(added)
        XCTAssertEqual(list.first?.name, "Study")
        (list, added) = FocusPresets.saving(FocusPlan(kind: .minutes, intention: "study"), into: list)
        XCTAssertFalse(added)
        XCTAssertEqual(list.count, 1)
        XCTAssertEqual(list.first?.plan, study)
        XCTAssertEqual(FocusPresets.saving(FocusPlan(), into: list).list.last?.name, "Focus")
        for name in FocusPlan.intentions { list = FocusPresets.saving(FocusPlan(intention: name), into: list).list }
        XCTAssertEqual(list.count, FocusPlan.intentions.count)
        XCTAssertEqual(list.first?.plan, study)
        for i in 1...100 {
            (list, added) = FocusPresets.saving(study, named: " Morning \(i) ", into: list)
            XCTAssertTrue(added)
        }
        XCTAssertEqual(list.count, FocusPlan.intentions.count + 100)
        XCTAssertEqual(list.first?.plan, study)
        XCTAssertEqual(list.last?.name, "Morning 100")
        XCTAssertEqual(list.last?.plan.intention, "Study")
        XCTAssertFalse(FocusPresets.saving(study, named: "MORNING 1 ", into: list).added)
        XCTAssertFalse(FocusPresets.saving(study, named: "  ", into: list).added)
        XCTAssertEqual(FocusPresets.cleanName(String(repeating: "🌱", count: 81)).count, 80)
        XCTAssertEqual(FocusPresets.removing("morning 1", from: list).count, list.count - 1)
        XCTAssertTrue(FocusPresets.removing("CREATE", from: list).allSatisfy { $0.name != "Create" })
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

    func testPlusGateKeepsOneRuleFree() {
        XCTAssertTrue(PlusGate.open(.moreRules, plus: false, have: 0))
        XCTAssertFalse(PlusGate.open(.moreRules, plus: false, have: 1))
        XCTAssertTrue(PlusGate.open(.moreRules, plus: true, have: 40))
        XCTAssertFalse(PlusGate.open(.longHistory, plus: false))
        XCTAssertFalse(PlusGate.open(.weeklyRecap, plus: false))
        XCTAssertTrue(PlusGate.open(.weeklyRecap, plus: true))
    }

    func testPlusGateFocusFreePart() {
        // One free start a day, any exact length from 5 to 60 minutes, closing the feeds.
        XCTAssertNil(PlusGate.focusLock(FocusPlan(minutes: 25), startsToday: 0, plus: false))
        XCTAssertNil(PlusGate.focusLock(FocusPlan(minutes: 60), startsToday: 0, plus: false))
        XCTAssertNil(PlusGate.focusLock(FocusPlan(minutes: 5), startsToday: 0, plus: false))
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(minutes: 65), startsToday: 0, plus: false), .focusLonger)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(minutes: 90), startsToday: 0, plus: false), .focusLonger)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(minutes: 25), startsToday: 1, plus: false), .focusAgain)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(kind: .open), startsToday: 0, plus: false), .focusOpen)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(kind: .rounds), startsToday: 0, plus: false), .focusOpen)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(minutes: 25, closes: .all), startsToday: 0, plus: false), .focusCloses)
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(minutes: 25, closes: .list), startsToday: 0, plus: false), .focusCloses)
        // Every way to leave is free, Locked included.
        XCTAssertNil(PlusGate.focusLock(FocusPlan(minutes: 45, strength: .locked), startsToday: 0, plus: false))
        XCTAssertNil(PlusGate.focusLock(FocusPlan(minutes: 45, strength: .firm), startsToday: 0, plus: false))
        // A focus saved while Plus was on keeps working; only the day's count still applies.
        XCTAssertNil(PlusGate.focusLock(FocusPlan(kind: .open, closes: .all), startsToday: 0, plus: false, saved: true))
        XCTAssertEqual(PlusGate.focusLock(FocusPlan(kind: .open), startsToday: 1, plus: false, saved: true), .focusAgain)
        // Plus (or a build with no shop) locks nothing.
        XCTAssertNil(PlusGate.focusLock(FocusPlan(kind: .open, minutes: 240, closes: .list), startsToday: 9, plus: true))
        XCTAssertTrue(PlusGate.lengthOpen(minutes: 60, plus: false))
        XCTAssertFalse(PlusGate.lengthOpen(minutes: 65, plus: false))
        XCTAssertTrue(PlusGate.lengthOpen(minutes: 240, plus: true))
    }

    func testPlusGateSavedFocusesAndHistory() {
        XCTAssertFalse(PlusGate.saveOpen(have: 0, plus: false))
        XCTAssertTrue(PlusGate.saveOpen(have: 6, plus: true))
        XCTAssertTrue(PlusGate.rangeOpen(0, plus: false))
        XCTAssertFalse(PlusGate.rangeOpen(1, plus: false))
        XCTAssertFalse(PlusGate.rangeOpen(2, plus: false))
        XCTAssertTrue(PlusGate.rangeOpen(2, plus: true))
    }

    func testPlusGateFreeWeekReminder() {
        let day: TimeInterval = 86_400, free: TimeInterval = 1_000_000
        func shows(_ now: TimeInterval, shown: TimeInterval = 0, closed: TimeInterval = 0, cracked: Bool = false, plus: Bool = false) -> Bool {
            PlusGate.reminderShows(now: now, freeChosen: free, shownAt: shown, closedAt: closed, cracked: cracked, plus: plus)
        }
        XCTAssertFalse(PlusGate.reminderShows(now: free + 9 * day, freeChosen: 0, shownAt: 0, closedAt: 0, cracked: false, plus: false))
        XCTAssertFalse(shows(free + 2 * day))
        XCTAssertTrue(shows(free + 3 * day))
        XCTAssertFalse(shows(free + 3 * day, cracked: true))
        XCTAssertFalse(shows(free + 3 * day, plus: true))
        // Once it appears it stays that day, then waits out the week.
        let first = free + 3 * day
        XCTAssertTrue(shows(first + 0.5 * day, shown: first))
        XCTAssertFalse(shows(first + 2 * day, shown: first))
        XCTAssertTrue(shows(first + 7 * day, shown: first))
        // Closed: hidden for a week from then.
        XCTAssertFalse(shows(first + 0.2 * day, shown: first, closed: first + 0.1 * day))
        XCTAssertTrue(shows(first + 7.2 * day, shown: first, closed: first + 0.1 * day))
        XCTAssertEqual(PlusGate.reminderShownAt(now: first + 100, shownAt: first), first)
        XCTAssertEqual(PlusGate.reminderShownAt(now: first + 7 * day, shownAt: first), first + 7 * day)
        XCTAssertEqual(PlusGate.reminderShownAt(now: first, shownAt: 0), first)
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
        // 11 Dec: everyone sees design F with yearly + weekly; only the gift is split.
        var gifts: [PaywallPlacement.Gift: Int] = [:]
        for roll in UInt32(0)..<1200 {
            let p = PaywallPlacement.local(roll: roll)
            XCTAssertEqual(p.design, .f)
            XCTAssertEqual(p.plans, .yw)
            gifts[p.gift, default: 0] += 1
        }
        XCTAssertEqual(gifts.values.sorted(), [400, 400, 400])
        XCTAssertEqual(PaywallPlacement.local(roll: 5), PaywallPlacement(design: .f, plans: .yw, gift: .nocard))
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
        XCTAssertEqual(PlusGiftClock.trialReminder(start: at(6, 14), days: 7, calendar: calendar), at(10, 14))
        XCTAssertEqual(PlusGiftClock.trialReminder(start: at(6, 23), days: 30, calendar: calendar), calendar.date(from: DateComponents(year: 2027, month: 1, day: 3, hour: 9))!)
        XCTAssertNil(PlusGiftClock.trialReminder(start: at(6, 14), days: 0, calendar: calendar))
        // The hard paywall's 3-day introductory offer: reminded on day 2, one day before the end.
        XCTAssertEqual(PlusGiftClock.remindBeforeFor(3), 1)
        XCTAssertEqual(PlusGiftClock.remindBeforeFor(7), 2)
        XCTAssertEqual(PlusGiftClock.trialReminder(start: at(6, 14), days: 3, calendar: calendar), at(7, 14))
        XCTAssertNil(PlusGiftClock.trialReminder(start: at(6, 14), days: 1, calendar: calendar))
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
        XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 0), "tree_lemon_seed"); XCTAssertEqual(TreeRuns.treeArt(kind: "lemon", stage: 3), "tree_lemon_young")
        XCTAssertEqual(TreeRuns.treeArt(kind: "willow", stage: 1), "tree_willow_sprout"); XCTAssertEqual(TreeRuns.treeArt(kind: "nope", stage: 2), "tree_oak_sapling")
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

    // MARK: - Forest prizes and ranges, as Android's ForestPrizesTest and ForestRangeTest

    private func prize(_ prizes: [ForestPrizes.Prize], _ kind: ForestPrizes.Kind) -> ForestPrizes.Prize {
        prizes.first { $0.kind == kind }!
    }

    func testForestPrizesAreEarnedOnlyByWhatHappened() {
        let d0 = 20_000
        // An empty forest: nothing earned, the 7 comes next, a whole week to go.
        let none = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0, brokenDays: []))
        XCTAssertEqual(ForestPrizes.earnedCount(none), 0)
        XCTAssertEqual(ForestPrizes.next(none)?.kind, .row7); XCTAssertEqual(ForestPrizes.next(none)?.toGo, 7)
        XCTAssertNil(prize(none, .firstTree).earnedDay)
        XCTAssertEqual(prize(none, .goldSeal).toGo, 0, "the gold seal is not a streak")
        // 7 clean, a dry day, 7 clean, a dry day, then 8 clean; one crack sealed with gold on day 3.
        let twice = TreeRuns.read(startDay: d0, today: d0 + 24, brokenDays: [d0 + 7, d0 + 15], sealedDays: [d0 + 3])
        XCTAssertEqual(twice.inARow, 8, "the run ending yesterday is eight")
        let p = ForestPrizes.of(twice)
        XCTAssertTrue(prize(p, .firstTree).earned); XCTAssertEqual(prize(p, .firstTree).earnedDay, d0)
        XCTAssertEqual(prize(p, .row7).earnedDay, d0 + 6, "the 7 on the seventh clean day")
        XCTAssertFalse(prize(p, .row14).earned); XCTAssertEqual(prize(p, .row14).toGo, 6)
        XCTAssertEqual(prize(p, .row14).part, 8.0 / 14, accuracy: 1e-9)
        XCTAssertEqual(prize(p, .goldSeal).earnedDay, d0 + 3)
        XCTAssertEqual(ForestPrizes.next(p)?.kind, .row14)
        XCTAssertEqual(ForestPrizes.earnedCount(p), 3)
        XCTAssertTrue(ForestPrizes.earnedNames(p).contains("ROW_7")); XCTAssertFalse(ForestPrizes.earnedNames(p).contains("ROW_14"))
        // A hundred clean days earn every streak up to 90, and the great tree on the thirtieth.
        let long100 = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 100, brokenDays: []))
        for kind in [ForestPrizes.Kind.row7, .row14, .row30, .row60, .row90, .greatTree] {
            XCTAssertTrue(prize(long100, kind).earned, kind.rawValue)
        }
        XCTAssertEqual(prize(long100, .row90).earnedDay, d0 + 89)
        XCTAssertFalse(prize(long100, .row365).earned); XCTAssertEqual(prize(long100, .row365).toGo, 265)
        XCTAssertEqual(ForestPrizes.next(long100)?.kind, .row365)
        // A dry day never takes a prize back.
        let after = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 12, brokenDays: [d0 + 10]))
        XCTAssertTrue(prize(after, .row7).earned); XCTAssertFalse(prize(after, .row14).earned)
        XCTAssertEqual(prize(after, .row7).part, 1, "an earned prize is full")
        // A dry today has already broken the run: the next streak prize counts from 0 again.
        let dryToday = TreeRuns.read(startDay: d0, today: d0 + 10, brokenDays: [d0 + 10])
        XCTAssertTrue(dryToday.todayDry); XCTAssertEqual(dryToday.inARow, 10)
        let dried = ForestPrizes.of(dryToday)
        XCTAssertTrue(prize(dried, .row7).earned)
        XCTAssertEqual(prize(dried, .row14).toGo, 14); XCTAssertEqual(prize(dried, .row14).part, 0)
        // Every streak earned: nothing comes next.
        XCTAssertNil(ForestPrizes.next(ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 370, brokenDays: []))))
        XCTAssertEqual(ForestPrizes.Kind.allCases.map(\.art).count, Set(ForestPrizes.Kind.allCases.map(\.art)).count)
    }

    func testANewPrizeIsRevealedOnceAndNeverOnTheFirstLook() {
        let d0 = 20_000
        let week = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 8, brokenDays: []))
        let first = ForestPrizes.reveal(week, seen: nil)
        XCTAssertNil(first.prize, "updating never shows a pile of old prizes")
        XCTAssertEqual(Set(first.seen), ["FIRST_TREE", "ROW_7"])
        XCTAssertNil(ForestPrizes.reveal(week, seen: first.seen).prize, "nothing new, nothing shown")
        let twoWeeks = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 14, brokenDays: []))
        let fresh = ForestPrizes.reveal(twoWeeks, seen: first.seen)
        XCTAssertEqual(fresh.prize?.kind, .row14)
        XCTAssertNil(ForestPrizes.reveal(twoWeeks, seen: fresh.seen).prize, "shown once")
        // The 30th clean day brings 30 in a row and the great tree together: one reveal, both remembered.
        let month = ForestPrizes.of(TreeRuns.read(startDay: d0, today: d0 + 30, brokenDays: []))
        let both = ForestPrizes.reveal(month, seen: fresh.seen)
        XCTAssertEqual(both.prize?.kind, .greatTree)
        XCTAssertTrue(both.seen.contains("ROW_30") && both.seen.contains("GREAT_TREE"))
    }

    private var utc: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC")!
        return calendar
    }

    private func dayNumber(_ year: Int, _ month: Int, _ day: Int) -> Int {
        TreeRuns.dayNumber(utc.date(from: DateComponents(year: year, month: month, day: day))!, calendar: utc)
    }

    func testForestRangesCountOnlyFinishedDays() {
        let cal = utc
        // Two finished days and today growing: 2 · 2 in a row · 2 of 2.
        let sun = dayNumber(2026, 12, 13)
        let two = TreeRuns.read(startDay: sun - 2, today: sun, brokenDays: [])
        let week2 = ForestRange.days(two, range: ForestRange.week, monthOf: sun, calendar: cal)
        XCTAssertEqual(week2.count, 2); XCTAssertEqual(ForestRange.clean(week2), 2); XCTAssertEqual(two.inARow, 2)
        XCTAssertTrue(ForestRange.hasToday(two, range: ForestRange.week, monthOf: sun, calendar: cal), "today's tree stands in the week")
        XCTAssertEqual(ForestRange.clean(ForestRange.days(two, range: ForestRange.all, monthOf: sun, calendar: cal)), two.planted)
        // A month and more: started 20 Nov, a dry day on 27 Nov and on 5 Dec, today 13 Dec.
        let f = TreeRuns.read(startDay: dayNumber(2026, 11, 20), today: sun, brokenDays: [dayNumber(2026, 11, 27), dayNumber(2026, 12, 5)])
        // Week: the 7 dates ending today, so the 6 finished ones, 7 Dec to 12 Dec; a perfect week reads 6.
        let week = ForestRange.days(f, range: ForestRange.week, monthOf: sun, calendar: cal)
        XCTAssertEqual(week.count, 6); XCTAssertEqual(week.first?.day, sun - 6); XCTAssertEqual(week.last?.day, sun - 1)
        XCTAssertEqual(ForestRange.clean(week), 6, "a perfect week reads 6")
        XCTAssertEqual(ForestRange.span(f, range: ForestRange.week, monthOf: sun, calendar: cal), (sun - 6)...sun)
        // Month: 1 Dec to 12 Dec finished, one dry.
        let dec = ForestRange.days(f, range: ForestRange.month, monthOf: sun, calendar: cal)
        XCTAssertEqual(dec.count, 12); XCTAssertEqual(ForestRange.clean(dec), 11)
        XCTAssertTrue(ForestRange.hasToday(f, range: ForestRange.month, monthOf: sun, calendar: cal))
        // An earlier month: every day finished, today not in it.
        let nov = dayNumber(2026, 11, 5)
        let novDays = ForestRange.days(f, range: ForestRange.month, monthOf: nov, calendar: cal)
        XCTAssertEqual(novDays.count, 11); XCTAssertEqual(ForestRange.clean(novDays), 10)
        XCTAssertFalse(ForestRange.hasToday(f, range: ForestRange.month, monthOf: nov, calendar: cal))
        XCTAssertEqual(ForestRange.monthFirst(sun, adding: -1, calendar: cal), dayNumber(2026, 11, 1))
        // All: every finished day; the months for the bars.
        let all = ForestRange.days(f, range: ForestRange.all, monthOf: sun, calendar: cal)
        XCTAssertEqual(all.count, 23); XCTAssertEqual(ForestRange.clean(all), 21); XCTAssertEqual(f.planted, 21)
        XCTAssertEqual(ForestRange.months(f, calendar: cal), [ForestRange.Month(first: dayNumber(2026, 11, 1), clean: 10, finished: 11),
                                                             ForestRange.Month(first: dayNumber(2026, 12, 1), clean: 11, finished: 12)])
        // A long forest: the hill shows the newest 30 only.
        let longer = TreeRuns.read(startDay: sun - 120, today: sun, brokenDays: [])
        let hill = ForestRange.hill(ForestRange.days(longer, range: ForestRange.all, monthOf: sun, calendar: cal))
        XCTAssertEqual(hill.count, ForestRange.hillMax); XCTAssertEqual(hill.last?.day, sun - 1)
        // Day one: nothing finished, nothing counted, today stands alone.
        let first = TreeRuns.read(startDay: sun, today: sun, brokenDays: [])
        XCTAssertTrue(ForestRange.days(first, range: ForestRange.week, monthOf: sun, calendar: cal).isEmpty)
        XCTAssertTrue(ForestRange.months(first, calendar: cal).isEmpty)
        // Locked ranges fall back to Week.
        XCTAssertEqual(ForestRange.clamp(ForestRange.month, longHistoryOpen: false), ForestRange.week)
        XCTAssertEqual(ForestRange.clamp(ForestRange.all, longHistoryOpen: true), ForestRange.all)
        XCTAssertEqual(ForestRange.clamp(7, longHistoryOpen: true), ForestRange.week)
        // The 1st of a month: Month has no finished day yet (the tab shows no big 0), Week still has six.
        let jan1 = dayNumber(2027, 1, 1)
        let newYear = TreeRuns.read(startDay: dayNumber(2026, 11, 20), today: jan1, brokenDays: [])
        XCTAssertTrue(ForestRange.days(newYear, range: ForestRange.month, monthOf: jan1, calendar: cal).isEmpty)
        XCTAssertEqual(ForestRange.days(newYear, range: ForestRange.week, monthOf: jan1, calendar: cal).count, 6)
    }

    func testForestHillKeepsThePathClear() {
        for count in [1, 4, 5, 10, 11, 18, 19, 31] {
            let spots = ForestHill.spots(count: count)
            XCTAssertEqual(spots.count, count)
            for spot in spots {
                let x = spot.x * 360
                XCTAssertFalse(x > 152.5 && x < 227.5, "a tree stands on the path at \(x) for \(count) trees")
                XCTAssertTrue(spot.y > 0.35 && spot.y < 0.8)
            }
            XCTAssertEqual(spots.map(\.scale).max(), spots.last?.scale, "the newest row is the nearest and largest")
        }
        XCTAssertTrue(ForestHill.spots(count: 0).isEmpty)
        // As Android's ForestHillTest: no two trees of a row share a place, none stands straight in
        // front of one in the row behind, and today's stands front right.
        for count in 2...31 {
            let spots = ForestHill.spots(count: count)
            let rows = (spots.last?.row ?? 0) + 1
            for r in 0..<rows {
                let row = spots.filter { $0.row == r }.map { $0.x * 360 }
                for i in row.indices { for j in row.indices where j > i { XCTAssertGreaterThanOrEqual(abs(row[i] - row[j]), 24, "\(count): row \(r)") } }
                if r > 0 {
                    let behind = spots.filter { $0.row == r - 1 }.map { $0.x * 360 }
                    for x in row { for b in behind { XCTAssertGreaterThanOrEqual(abs(x - b), 12, "\(count): row \(r) at \(x)") } }
                }
            }
            XCTAssertEqual(spots.last?.row, rows - 1)
            XCTAssertGreaterThan((spots.last?.x ?? 0) * 360, ForestHill.rightFrom - 0.01)
        }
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

    #if UNROT
    /// Safari's time tools follow Unlimited (owner, 15 Dec 2026): the link says whether it runs,
    /// and the lock screen's offline pass counts, since the app itself is open then.
    func testLinkSaysWhetherUnlimitedRuns() {
        let defaults = linkDefaults()
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        defaults.set(true, forKey: "unrot.plus.selling")
        XCTAssertEqual(UnlureSafariLink.answer(["op": "link"], defaults: defaults, now: now)?["licensed"] as? Bool, false)
        UnlureGate.grantPass(now: now, defaults: defaults)
        XCTAssertEqual(UnlureSafariLink.answer(["op": "link"], defaults: defaults, now: now)?["licensed"] as? Bool, true,
                       "the offline pass opens Safari's tools with the app")
        XCTAssertEqual(UnlureSafariLink.answer(["op": "link"], defaults: defaults,
                                               now: now.addingTimeInterval(25 * 3600))?["licensed"] as? Bool, false)
        defaults.set(now.timeIntervalSince1970 + 86400 * 30, forKey: "unrot.plus.paidUntil")
        XCTAssertEqual(UnlureSafariLink.answer(["op": "link"], defaults: defaults, now: now)?["licensed"] as? Bool, true)
    }
    #endif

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

    // MARK: - Streak fire

    func testStreakFireCountsCleanDaysEndingYesterday() {
        let d0 = 20_000
        XCTAssertEqual(StreakFire.read(startDay: d0, today: d0, brokenDays: []).run, 0)
        let r = StreakFire.read(startDay: d0, today: d0 + 23, brokenDays: [])
        XCTAssertEqual(r.run, 23)
        XCTAssertEqual(r.total, 23)
        XCTAssertEqual(r.longest, 23)
        XCTAssertEqual(r.tier, .flame)
        XCTAssertEqual(StreakFire.next(after: 23)?.tier, .gold)
        XCTAssertEqual(StreakFire.next(after: 23)?.days, 7)
        XCTAssertNil(r.daysToRest)
        XCTAssertEqual(r.restHeld, 1)
    }

    func testStreakFireLoneSlipIsAZallaThatRestartsOnlyTheDay() {
        let d0 = 20_000
        // Ten clean days, one slip on day 10, then two clean days: the run goes on.
        let r = StreakFire.read(startDay: d0, today: d0 + 13, brokenDays: [d0 + 10])
        XCTAssertEqual(r.run, 12)
        XCTAssertEqual(r.restDays, [d0 + 10])
        XCTAssertTrue(r.outDays.isEmpty)
        XCTAssertEqual(r.daysToRest, 28)
        XCTAssertEqual(r.restHeld, 0)
        XCTAssertFalse(r.comeback)
        // Slips more than 30 days apart are each a zalla; exactly 30 apart is the habit.
        XCTAssertEqual(StreakFire.read(startDay: d0, today: d0 + 70, brokenDays: [d0 + 10, d0 + 41]).restDays.count, 2)
        XCTAssertEqual(StreakFire.read(startDay: d0, today: d0 + 70, brokenDays: [d0 + 10, d0 + 40]).outDays, [d0 + 40])
    }

    func testStreakFireSecondSlipIsTheHabitAndRestartsTheRun() {
        let d0 = 20_000
        // Five clean, a zalla, four clean, a second slip, three clean: a comeback.
        let r = StreakFire.read(startDay: d0, today: d0 + 14, brokenDays: [d0 + 5, d0 + 10])
        XCTAssertEqual(r.run, 3)
        XCTAssertEqual(r.longest, 9)
        XCTAssertEqual(r.total, 12)
        XCTAssertEqual(r.restDays, [d0 + 5])
        XCTAssertEqual(r.outDays, [d0 + 10])
        XCTAssertTrue(r.comeback)
        // One the person called the habit is never a zalla.
        let h = StreakFire.read(startDay: d0, today: d0 + 12, brokenDays: [], habitDays: [d0 + 10])
        XCTAssertEqual(h.outDays, [d0 + 10])
        XCTAssertEqual(h.run, 1)
    }

    func testStreakFireTodayShowsTheRestartAtOnce() {
        let d0 = 20_000
        XCTAssertEqual(StreakFire.read(startDay: d0, today: d0 + 8, brokenDays: [d0 + 8]).todayWill, .rest)
        let again = StreakFire.read(startDay: d0, today: d0 + 8, brokenDays: [d0 + 3, d0 + 8])
        XCTAssertEqual(again.todayWill, .out)
        XCTAssertEqual(again.shown, 0)
        XCTAssertEqual(StreakFire.read(startDay: d0, today: d0 + 4, brokenDays: []).todayWill, .clean)
    }

    func testStreakFireTiersAndCelebrationsNeverEnd() {
        XCTAssertEqual(StreakFire.tier(0), .unlit)
        XCTAssertEqual(StreakFire.tier(1), .spark)
        XCTAssertEqual(StreakFire.tier(30), .gold)
        XCTAssertEqual(StreakFire.tier(200), .violet)
        XCTAssertEqual(StreakFire.tier(1000), .crown)
        XCTAssertNil(StreakFire.next(after: 400))
        XCTAssertEqual(StreakFire.daysToRing(400), 330)
        XCTAssertTrue(StreakFire.isCelebration(7))
        XCTAssertFalse(StreakFire.isCelebration(8))
        XCTAssertTrue(StreakFire.isCelebration(730))
        XCTAssertTrue(StreakFire.isCelebration(800))
        XCTAssertEqual(StreakFire.nextCelebration(after: 23), 30)
        XCTAssertEqual(StreakFire.nextCelebration(after: 365), 400)
    }

    // MARK: - Streak fire, part two (BUILD-v2.md)

    private func at(_ y: Int, _ mo: Int, _ d: Int, _ h: Int, _ mi: Int = 0, _ cal: Calendar) -> Date {
        cal.date(from: DateComponents(year: y, month: mo, day: d, hour: h, minute: mi))!
    }

    private var berlin: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Europe/Berlin")!
        return cal
    }

    func testStreakFireCountdownTargetsTheNextMidnight() {
        let cal = berlin
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 12, 7, 10, 0, cal), calendar: cal), at(2026, 12, 8, 0, 0, cal))
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 12, 7, 23, 59, cal), calendar: cal), at(2026, 12, 8, 0, 0, cal))
        // Exactly midnight: the new day counts at the next one.
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 12, 8, 0, 0, cal), calendar: cal), at(2026, 12, 9, 0, 0, cal))
        // A day that ends at 03:00: before it, tonight's 03:00; after it, tomorrow's.
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 12, 8, 1, 30, cal), dayEndHour: 3, calendar: cal), at(2026, 12, 8, 3, 0, cal))
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 12, 8, 21, 0, cal), dayEndHour: 3, calendar: cal), at(2026, 12, 9, 3, 0, cal))
        // Over the clock change (29 March 2026, Berlin): still the calendar midnight.
        XCTAssertEqual(StreakFire.dayEnds(after: at(2026, 3, 28, 22, 0, cal), calendar: cal), at(2026, 3, 29, 0, 0, cal))

        let now = at(2026, 12, 7, 10, 0, cal)
        XCTAssertEqual(StreakFire.timeLeft(from: now, to: at(2026, 12, 8, 0, 0, cal)), "14 h")
        XCTAssertEqual(StreakFire.timeLeft(from: now, to: now.addingTimeInterval(9000)), "2 h 30 m")
        XCTAssertEqual(StreakFire.timeLeft(from: now, to: now.addingTimeInterval(7200)), "2 h")
        XCTAssertEqual(StreakFire.timeLeft(from: now, to: now.addingTimeInterval(35 * 60 - 20)), "35 m")
        XCTAssertEqual(StreakFire.timeLeft(from: now, to: now.addingTimeInterval(-5)), "0 m")
        XCTAssertEqual(StreakFire.countsAt(dayEndHour: 0), "Today counts at midnight")
        XCTAssertEqual(StreakFire.countsAt(dayEndHour: 3), "Today counts at 03:00")
    }

    func testStreakFireQuickLookAndStoryWords() {
        XCTAssertEqual(StreakFire.tierLine(run: 0), "Light your fire")
        XCTAssertEqual(StreakFire.tierLine(run: 1), "Spark · Flame in 6 days")
        XCTAssertEqual(StreakFire.tierLine(run: 23), "Flame · Gold in 7 days")
        XCTAssertEqual(StreakFire.tierLine(run: 29), "Flame · Gold in 1 day")
        XCTAssertEqual(StreakFire.tierLine(run: 400), "Crown · next ring in 330 days")
        XCTAssertEqual(StreakFire.daysStrong(1), "1 day strong")
        XCTAssertEqual(StreakFire.daysStrong(23), "23 days strong")
        XCTAssertEqual(StreakFire.storyWords(1), "day strong")
        XCTAssertEqual(StreakFire.storyWords(100), "days strong")
        XCTAssertEqual(StreakFire.shareText(23), "23 days strong. unlure.app")
    }

    func testStreakFireEveningReminderSchedule() {
        let cal = berlin
        // Opened at 10:00 with a run of 23: tonight with the number, then six plain nights.
        let plan = StreakFire.eveningPlan(now: at(2026, 12, 7, 10, 0, cal), run: 23, calendar: cal)
        XCTAssertEqual(plan.count, 7)
        XCTAssertEqual(plan[0].body, "23 days! Keep your fire burning tonight.")
        XCTAssertEqual(plan[0].date.day, 7)
        XCTAssertEqual(plan[0].date.hour, 21)
        XCTAssertEqual(plan[0].date.minute, 30)
        XCTAssertEqual(plan[0].id, "unlure.fire.evening.2026-12-07")
        XCTAssertEqual(Set(plan.dropFirst().map(\.body)), ["Keep your fire burning tonight."])
        XCTAssertEqual(plan.last?.date.day, 13)
        // A run of 0 and of 1.
        XCTAssertEqual(StreakFire.eveningPlan(now: at(2026, 12, 7, 10, 0, cal), run: 0, calendar: cal)[0].body, "Light your fire tonight.")
        XCTAssertEqual(StreakFire.eveningPlan(now: at(2026, 12, 7, 10, 0, cal), run: 1, calendar: cal)[0].body, "1 day! Keep your fire burning tonight.")
        // Opened after 21:00 (even before 21:30): nothing tonight, tomorrow first.
        let late = StreakFire.eveningPlan(now: at(2026, 12, 7, 21, 5, cal), run: 23, calendar: cal)
        XCTAssertEqual(late.count, 6)
        XCTAssertEqual(late[0].date.day, 8)
        XCTAssertEqual(late[0].body, "Keep your fire burning tonight.")
        XCTAssertEqual(StreakFire.eveningPlan(now: at(2026, 12, 7, 20, 59, cal), run: 23, calendar: cal)[0].date.day, 7)
    }

    func testStreakFireAtNightAndWidgetProjection() {
        let cal = berlin
        XCTAssertFalse(StreakFire.isNight(at(2026, 12, 7, 19, 59, cal), calendar: cal))
        XCTAssertTrue(StreakFire.isNight(at(2026, 12, 7, 20, 0, cal), calendar: cal))
        XCTAssertTrue(StreakFire.isNight(at(2026, 12, 7, 23, 59, cal), calendar: cal))
        XCTAssertFalse(StreakFire.isNight(at(2026, 12, 8, 0, 30, cal), calendar: cal))
        XCTAssertTrue(StreakFire.isNight(at(2026, 12, 8, 0, 30, cal), dayEndHour: 2, calendar: cal))
        XCTAssertEqual(StreakFire.countsInLine(run: 23, today: .clean), "Day 24 counts in")

        // The widget carries the run over midnights the app did not see.
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .clean, to: 100).run, 23)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .clean, to: 101).run, 24)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .clean, to: 102).run, 25)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .rest, to: 101).run, 23)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .out, to: 101).run, 0)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .out, to: 102).run, 1)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .rest, to: 100).today, .rest)
        XCTAssertEqual(StreakFire.project(run: 23, day: 100, today: .rest, to: 101).today, .clean)

        var snap = WidgetSnapshot(givenBack: 0, day: 1, crackedAt: 0, sealedAt: 0, brokenAt: 0, sealedDay: nil,
                                  night: false, updated: Date())
        XCTAssertNil(snap.fire(at: Date()))
        let evening = at(2026, 12, 7, 22, 0, cal)
        snap.fireRun = 23
        snap.fireDay = TreeRuns.dayNumber(evening, calendar: cal)
        snap.fireToday = "clean"
        XCTAssertEqual(snap.fire(at: evening, calendar: cal)?.run, 23)
        XCTAssertEqual(snap.fire(at: at(2026, 12, 8, 0, 0, cal), calendar: cal)?.run, 24)
        // Old snapshots without the field still decode.
        let old = try! JSONEncoder().encode(WidgetSnapshot(givenBack: 0, day: 1, crackedAt: 0, sealedAt: 0, brokenAt: 0,
                                                           sealedDay: nil, night: false, updated: Date()))
        XCTAssertNil(try! JSONDecoder().decode(WidgetSnapshot.self, from: old).fireRun)
    }

    // MARK: - Lines from books

    func testBookLinesChooseAndKeepPrivate() throws {
        let tsv = "#unlure-lines\t1\n"
            + "B\tletters\tMoral Letters to Lucilius\tSeneca\tRichard M. Gummere\t1917\twikisource:x\n"
            + "Q\tletters\tLetter 1\ttime\tNothing, Lucilius, is ours, except time.\n"
            + "Q\tletters\tLetter 51\turge\tAbove all, drive pleasures from your sight.\n"
            + "Q\tletters\tLetter 116\tself\tIt is because we are in love with our vices; we uphold them.\n"
            + "Q\tletters\tLetter 2\tfocus\tEverywhere means nowhere.\n"
        let lib = try XCTUnwrap(BookLines.parse(tsv, about: "#about\nletters\tLetters from an old Roman.\n"))
        XCTAssertEqual(lib.all.count, 4)
        XCTAssertEqual(lib.about["letters"], "Letters from an old Roman.")
        // The same id as Android's String.hashCode, so both phones mean the same line.
        XCTAssertEqual(lib.all[1].id, "ca90668a")
        XCTAssertEqual(lib.filter(topic: "", query: "lucilius EVERYWHERE").map(\.index), [3])
        XCTAssertEqual(lib.filter(topic: "urge", query: "", hidden: [lib.all[1].id]).count, 0)
        // Home Screen: never a line about urges, never a private word, never a hidden line.
        XCTAssertTrue(lib.isPublic(lib.all[0]) && lib.isPublic(lib.all[3]))
        XCTAssertFalse(lib.isPublic(lib.all[1]) || lib.isPublic(lib.all[2]))
        for day in 0..<20 {
            let line = try XCTUnwrap(lib.forWidget(epochDay: day, maxLength: 150))
            XCTAssertTrue(lib.isPublic(line))
            XCTAssertNotEqual(lib.forWidget(epochDay: day, maxLength: 150, hidden: [lib.all[0].id])?.id, lib.all[0].id)
            XCTAssertNotEqual(lib.daily(epochDay: day, hidden: [lib.all[1].id])?.id, lib.all[1].id)
        }
        XCTAssertNil(lib.forWidget(epochDay: 1, maxLength: 10))
    }
}
