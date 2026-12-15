import XCTest
@testable import Hisn

/// The Mac half of "Locked by your Mac". The vector matches android/core MacLockTest.
final class PhoneLockTests: XCTestCase {
    private let secret = Data((0..<32).map { UInt8($0) })

    func testAnswerMatchesAndroidVector() {
        XCTAssertEqual(PhoneLockMath.answer(secret: secret, request: "K7M2Q9XA"), "TM07FZK0X5")
        XCTAssertEqual(PhoneLockMath.answer(secret: secret, request: "k7m2-q9xa"), "TM07FZK0X5")
        XCTAssertEqual(PhoneLockMath.answer(secret: secret, request: "20VAK84B"), "QEWECKTE0B")
        XCTAssertEqual(PhoneLockMath.fingerprint(secret), "CC6W")
        // Same vector as MacLockTest.java and Python's hmac.
        XCTAssertEqual(PhoneLockMath.recoveryCode(secret: secret), "KSC4JQ26SPN65E6T")
        XCTAssertEqual(PhoneLockMath.groupFours("ksc4jq26spn65e6t"), "KSC4-JQ26-SPN6-5E6T")
    }

    func testNormalizeAndGroup() {
        XCTAssertEqual(PhoneLockMath.normalize("tmo7f-zk0x5"), "TM07FZK0X5")
        XCTAssertEqual(PhoneLockMath.group("QEWECKTE0B"), "QEWEC-KTE0B")
    }

    func testHexRoundTrip() {
        let hex = PhoneLockMath.hex(secret)
        XCTAssertEqual(PhoneLockMath.data(hex: hex), secret)
        XCTAssertNil(PhoneLockMath.data(hex: "zz"))
    }

    func testPasscodeIsNeverEasy() {
        for _ in 0..<200 {
            let code = PhoneLockMath.screenTimePasscode()
            XCTAssertEqual(code.count, 4)
            XCTAssertFalse(["0000", "1234", "4321", "1111", "1212"].contains(code))
            XCTAssertFalse((1900...2029).contains(Int(code)!))
        }
    }

    func testAccountTypesFromDumpsys() {
        let dump = """
        Accounts: 2
          Account {name=a@gmail.com, type=com.google}
          Account {name=x, type=com.osp.app.signin}
        """
        XCTAssertEqual(AndroidLockCommands.accountTypes(dump), ["com.google", "com.osp.app.signin"])
    }

    func testProblemsNameWhatToFix() {
        var facts = PhoneFacts()
        facts.unlureInstalled = true
        XCTAssertTrue(facts.problems.isEmpty)
        facts.users = 2
        facts.maker = "samsung"
        XCTAssertTrue(facts.problems.first?.contains("Secure Folder") == true)
    }

    func testHttpDateParses() {
        XCTAssertNotNil(TrustedTime.parse("Mon, 14 Dec 2026 16:00:00 GMT"))
    }
}
