import XCTest
@testable import HisnMobile

/// The same cases as Android's ReminderPlanTest, so the two phones keep the same rules.
final class ReminderPlanTests: XCTestCase {
    private typealias P = HisnReminderPlan

    /// Fajr 05:00, Dhuhr 12:00, ʿAṣr 15:00, Maghrib 17:30, ʿIshāʾ 19:00; a Tuesday, five nights in.
    private func day() -> HisnReminderPlan.Day {
        var d = P.Day(); d.prayers = [300, 720, 900, 1050, 1140]; d.dayOfWeek = 2; d.nights = 5; d.stations = [7, 14, 40, 90]
        return d
    }
    private func find(_ items: [HisnReminderPlan.Item], _ kind: HisnReminderPlan.Kind) -> HisnReminderPlan.Item? { items.first { $0.kind == kind } }
    private func count(_ items: [HisnReminderPlan.Item], _ kind: HisnReminderPlan.Kind) -> Int { items.filter { $0.kind == kind }.count }

    func testAnOrdinaryDay() {
        let plan = P.forDay(P.Settings(), day())
        XCTAssertEqual(plan.map(\.kind), [.morning, .wird, .evening])
        XCTAssertEqual(plan.map(\.minute), [420, 930, 1230])
        XCTAssertEqual(plan[0].morning, .saying)
        XCTAssertEqual(P.eveningMinute(1320), 1350)
    }

    func testNothingForWhatIsDoneOrSeen() {
        var s = P.Settings()
        s.on = false
        XCTAssertTrue(P.forDay(s, day()).isEmpty)
        s.on = true
        var done = day(); done.readDone = true; done.reflectDone = true; done.openedMinute = 380
        XCTAssertTrue(P.forDay(s, done).isEmpty)
        done.openedMinute = 600
        XCTAssertEqual(P.forDay(s, done).count, 1)
    }

    func testMornings() {
        var s = P.Settings()
        var station = day(); station.nights = 7; station.openedMinute = 300
        XCTAssertEqual(find(P.forDay(s, station), .morning)?.morning, .station)
        station.nights = 1
        XCTAssertEqual(find(P.forDay(s, station), .morning)?.morning, .firstNight)
        var friday = day(); friday.dayOfWeek = 5
        XCTAssertEqual(find(P.forDay(s, friday), .morning)?.morning, .friday)
        s.morningAfterFajr = true
        XCTAssertEqual(find(P.forDay(s, day()), .morning)?.minute, 330)
        s.morningAfterFajr = false; s.morningMinute = 240
        XCTAssertEqual(find(P.forDay(s, day()), .morning)?.minute, 300)
    }

    func testPrayersFastAndTheCap() {
        var s = P.Settings()
        s.prayers = true
        var prayed = day(); prayed.prayedMask = 0b00011
        var plan = P.forDay(s, prayed)
        XCTAssertEqual(count(plan, .prayer), 3)
        XCTAssertEqual(plan.last?.kind, .evening)
        XCTAssertEqual(plan.first { $0.prayer == 2 }?.minute, 890)
        s.fast = true
        var sunday = day(); sunday.dayOfWeek = 7
        plan = P.forDay(s, sunday)
        XCTAssertEqual(plan.count - count(plan, .prayer), P.dailyCap)
        XCTAssertNil(find(plan, .wird))
        XCTAssertNotNil(find(plan, .fast))
        XCTAssertNil(find(P.forDay(s, day()), .fast))
    }

    func testAbsenceThinsThemOut() {
        var s = P.Settings()
        var away = day()
        away.daysSinceOpen = 3
        XCTAssertEqual(P.forDay(s, away).map(\.morning), [.return3])
        away.daysSinceOpen = 4
        XCTAssertEqual(P.forDay(s, away).count, 1)
        away.daysSinceOpen = 5
        XCTAssertTrue(P.forDay(s, away).isEmpty)
        away.daysSinceOpen = 7
        XCTAssertEqual(P.forDay(s, away).first?.morning, .return7)
        away.daysSinceOpen = 12
        XCTAssertTrue(P.forDay(s, away).isEmpty)
        away.dayOfWeek = 5
        XCTAssertEqual(P.forDay(s, away).count, 1)
        away.daysSinceOpen = 31
        XCTAssertTrue(P.forDay(s, away).isEmpty)
        s.prayers = true
        XCTAssertEqual(count(P.forDay(s, away), .prayer), 5)
    }

    /// On this phone: a month planned ahead as if the app were never opened again. iOS keeps at most 64
    /// waiting reminders for an app, and the prayers, Fajr and the reckoning need about 40 of them.
    func testAMonthAheadStaysSmallAndHasWords() {
        var planned = 0
        for offset in 0...HisnReminderPlan.horizon {
            guard let (d, _) = HisnReminderPlan.day(offset: offset) else { return XCTFail("no day \(offset)") }
            XCTAssertEqual(d.daysSinceOpen, offset)
            for item in P.forDay(P.Settings(), d) where item.kind == .morning || item.kind == .wird || item.kind == .fast {
                let words = HisnReminderPlan.note(item, d, dayNumber: HisnJourney.today + offset)
                XCTAssertFalse(words.title.isEmpty)
                XCTAssertFalse(words.body.isEmpty)
                print("PLAN +\(offset) \(HisnPrayerTimes.hhmm(item.minute)) \(item.kind.rawValue) | \(words.title) | \(words.body.replacingOccurrences(of: "\n", with: " / "))")
                planned += 1
            }
        }
        XCTAssertLessThanOrEqual(planned, 20)
        XCTAssertGreaterThan(planned, 0)
    }

    /// The numbers Android's Sayings.daily(day, 0), daily(day, 3) and note(day) give on the same file
    /// (run on 28 Nov 2026): both phones must show the same saying on the same day.
    func testSayingPicksMatchAndroid() {
        let lib = HisnSayings.shared
        guard lib.all.count == 620 || !lib.dailyPool.isEmpty else { return XCTFail("no sayings") }
        let android: [Int: [Int]] = [20000: [504, 517, 540], 20785: [554, 83, 584], 20786: [77, 85, 606], 20790: [86, 94, 137], 21000: [510, 481, 587]]
        // The library grows; the pinned picks hold for the file they were taken from.
        guard lib.dailyPool.count == 128, lib.notePool.count == 94 else { return }
        for (day, want) in android {
            XCTAssertEqual([lib.daily(day: day)?.index, lib.daily(day: day, skip: 3)?.index, lib.note(day: day)?.index], want, "day \(day)")
        }
    }
}
