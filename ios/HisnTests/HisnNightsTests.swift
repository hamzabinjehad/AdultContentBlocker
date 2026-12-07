import XCTest
@testable import HisnMobile

/// The nights' rule, the same as Android's StreakFireTest: a lone slip (a zalla) restarts only the
/// day; a second within 30 days, or the habit back, restarts the nights.
final class HisnNightsTests: XCTestCase {
    private let d0 = 20_000

    func testCleanNightsCountEveryDaySinceTheStart() {
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0, slips: []), 0)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: []), 12)
    }

    func testALoneSlipKeepsTheNights() {
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: [d0 + 5]), 11)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: [d0 + 12]), 12)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 70, slips: [d0 + 10, d0 + 41]), 68)
    }

    func testASecondSlipWithinThirtyDaysRestartsThem() {
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 14, slips: [d0 + 5, d0 + 10]), 3)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: [d0 + 5, d0 + 12]), 0)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 70, slips: [d0 + 10, d0 + 40]), 29)
    }

    func testTheHabitBackRestartsThemAtOnce() {
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: [], habit: [d0 + 12]), 0)
        XCTAssertEqual(HisnJourney.cleanNights(start: d0, today: d0 + 12, slips: [], habit: [d0 + 10]), 1)
    }
}
