import XCTest
@testable import Hisn

/// The rule book: changes under strictness, waiting changes, a new day,
/// Focus, the emergency pass, time given back, and saving.
@MainActor
final class DistractionStoreTests: XCTestCase {
    private var calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(secondsFromGMT: 0)!
        return c
    }()

    private func monday(_ hour: Int, _ minute: Int = 0) -> Date {
        calendar.date(from: DateComponents(year: 2026, month: 11, day: 23, hour: hour, minute: minute))!
    }

    private func feeds(_ strictness: Strictness = .gentle, minutes: Int = 60) -> DistractionRule {
        DistractionRule(name: "Feeds", targets: [.site("youtube.com"), .site("x.com")],
                        action: .dailyLimit(minutesPerDay: minutes), strictness: strictness)
    }

    func testBridgeTellsTheExtensionWhichHostsToAskAbout() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        var book = RuleBook()
        var watch = DistractionBridge.watch(book: book, now: now)
        XCTAssertEqual(watch["hosts"] as? [String], [])
        XCTAssertEqual(watch["all"] as? Bool, false)
        XCTAssertTrue((watch["usageHosts"] as? [String] ?? []).contains("youtube.com"))

        var off = DistractionRule(name: "Off", targets: [.site("example.org")], action: .block)
        off.enabled = false
        book.rules = [DistractionRule(name: "Feeds", targets: [.site("reddit.com"), .surface(.xForYou), .app("com.game")],
                                      action: .block), off]
        watch = DistractionBridge.watch(book: book, now: now)
        XCTAssertEqual(watch["hosts"] as? [String], ["reddit.com", "twitter.com", "x.com"])

        XCTAssertTrue(book.startFocus(FocusSessionState(startedAt: now, until: now.addingTimeInterval(600), intent: "",
                                                        targets: [.site("docs.google.com")], allowOnly: true)))
        book.ownReason = "My evenings"
        watch = DistractionBridge.watch(book: book, now: now)
        XCTAssertEqual(watch["all"] as? Bool, true, "allow-only Focus needs a decision for every page")
        XCTAssertEqual(watch["reason"] as? String, "My evenings")
        XCTAssertNotNil(watch["focusUntil"])
        // Every site the app calls distracting is one the extension may report time for.
        for category in SiteCategory.allCases {
            XCTAssertTrue(Set(category.sites).isSubset(of: DistractionBridge.knownDistracting), "\(category)")
        }
    }

    func testTheMacsOwnFocusStartsAndEndsOnlyItsOwnSession() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        var book = RuleBook()
        book.systemFocus(on: true, targets: [.site("youtube.com")], at: now)
        XCTAssertTrue(book.focus?.isRunning(at: now) ?? false)
        XCTAssertEqual(book.focus?.strictness, .gentle)
        book.systemFocus(on: false, targets: [], at: now.addingTimeInterval(600))
        XCTAssertNil(book.focus, "the session ends with the system Focus")

        // A session the person started by hand is neither replaced nor ended from here.
        let mine = FocusSessionState(startedAt: now, until: now.addingTimeInterval(1500), intent: "Write",
                                     targets: [.site("x.com")], strictness: .locked)
        XCTAssertTrue(book.startFocus(mine))
        book.systemFocus(on: true, targets: [.site("youtube.com")], at: now.addingTimeInterval(60))
        XCTAssertEqual(book.focus, mine)
        book.systemFocus(on: false, targets: [], at: now.addingTimeInterval(120))
        XCTAssertEqual(book.focus, mine)
    }

    func testHostsFileKnowsItsOwnBlockFromAnotherList() {
        let foreign = Data("# StevenBlack\n0.0.0.0 a.example\n0.0.0.0 b.example\n".utf8)
        XCTAssertEqual(HostsFile.count(in: foreign), 2)
        XCTAssertEqual(HostsFile.ownCount(in: foreign), 0)
        let merged = Data("0.0.0.0 a.example\n\(HostsFile.beginMark)\n0.0.0.0 c.example\n0.0.0.0 d.example\n\(HostsFile.endMark)\n0.0.0.0 e.example\n".utf8)
        XCTAssertEqual(HostsFile.count(in: merged), 4)
        XCTAssertEqual(HostsFile.ownCount(in: merged), 2)
        XCTAssertTrue(ProtectionStatus.hostsLayer(152_401, own: 0).detail.contains("another list"))
        XCTAssertFalse(ProtectionStatus.hostsLayer(152_401, own: 90_000).detail.contains("another list"))
        XCTAssertTrue(ProtectionStatus.hostsLayer(152_401, own: 0).ok)
    }

    func testSuggestionsComeFromMeasuredUse() {
        let distracting: (String) -> Bool = { $0 != "app:com.apple.dt.Xcode" }
        let past = [UsageDay(day: "2026-11-22", seconds: ["site:youtube.com": 5400, "app:com.apple.dt.Xcode": 20_000]),
                    UsageDay(day: "2026-11-23", seconds: ["site:youtube.com": 3600, "site:reddit.com": 600])]
        let today: [String: Double] = ["site:youtube.com": 1800, "site:reddit.com": 2400, "app:com.game": 300]
        let found = UsageSuggestion.suggest(today: today, past: past, rules: [], exceptions: [], isDistracting: distracting)
        XCTAssertEqual(found.map(\.subject), ["site:youtube.com", "site:reddit.com"])
        XCTAssertEqual(found[0].days, 3)
        XCTAssertEqual(found[0].perDay, 3600, accuracy: 0.5)
        XCTAssertEqual(found[0].limitMinutes, 30)
        XCTAssertEqual(found[1].limitMinutes, 15, "40 minutes today asks for a limit even when the average is low")
        // A rule that already covers it, or a never-closed site, is not offered again.
        let rule = DistractionRule(name: "Video", targets: [.site("youtube.com")], action: .block)
        let covered = UsageSuggestion.suggest(today: today, past: past, rules: [rule], exceptions: ["reddit.com"],
                                              isDistracting: distracting)
        XCTAssertTrue(covered.isEmpty)
        XCTAssertEqual(UsageSuggestion.limit(forPerDay: 10 * 3600), 120)
        XCTAssertEqual(UsageSuggestion.limit(forPerDay: 60), 15)

        // A finished day is folded into the two-week history, with or without rules.
        var calendar = Calendar(identifier: .gregorian); calendar.timeZone = TimeZone(identifier: "UTC")!
        var book = RuleBook()
        book.roll(to: "2026-11-23")
        let start = calendar.date(from: DateComponents(year: 2026, month: 11, day: 23, hour: 10))!
        book.ledger.record(subject: "site:youtube.com", from: start, to: start.addingTimeInterval(1500), calendar: calendar)
        book.ledger.record(subject: "site:youtube.com", from: start.addingTimeInterval(3600),
                           to: start.addingTimeInterval(5100), calendar: calendar)
        book.roll(to: "2026-11-24")
        XCTAssertEqual(book.usageDays?.first?.seconds["site:youtube.com"] ?? 0, 3000, accuracy: 0.5)
        XCTAssertEqual(book.suggestions(isDistracting: { _ in true }).first?.subject, "site:youtube.com")
    }

    func testAddingIsAlwaysAllowedAndInvalidRulesAreRefused() {
        var book = RuleBook()
        XCTAssertEqual(book.propose(feeds(.locked), replacing: nil, lockUntil: monday(20), at: monday(12),
                                    calendar: calendar), .applied, "a new rule only adds, even when locked")
        let broken = DistractionRule(name: "", targets: [], action: .block)
        XCTAssertEqual(book.propose(broken, replacing: nil, lockUntil: nil, at: monday(12), calendar: calendar),
                       .invalid(["name", "targets"]))
        XCTAssertEqual(book.rules.count, 1)
    }

    func testFirmLooseningWaitsAndTheNewestWishWins() {
        var book = RuleBook()
        let rule = feeds(.firm)
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(12), calendar: calendar)
        var longer = rule; longer.action = .dailyLimit(minutesPerDay: 90)
        XCTAssertEqual(book.propose(longer, replacing: rule.id, lockUntil: nil, at: monday(12), calendar: calendar),
                       .scheduled(monday(12, 10)))
        var muchLonger = rule; muchLonger.action = .dailyLimit(minutesPerDay: 120)
        _ = book.propose(muchLonger, replacing: rule.id, lockUntil: nil, at: monday(12, 5), calendar: calendar)
        XCTAssertEqual(book.pending.count, 1)
        XCTAssertFalse(book.applyDue(at: monday(12, 14)))
        XCTAssertTrue(book.applyDue(at: monday(12, 15)))
        XCTAssertEqual(book.rules.first?.action, .dailyLimit(minutesPerDay: 120))

        // Tightening a firm rule is immediate.
        var shorter = book.rules[0]; shorter.action = .dailyLimit(minutesPerDay: 30)
        XCTAssertEqual(book.propose(shorter, replacing: rule.id, lockUntil: nil, at: monday(13), calendar: calendar),
                       .applied)
    }

    func testCancellingAWaitingChangeKeepsTheRule() {
        var book = RuleBook()
        let rule = feeds(.firm)
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(12), calendar: calendar)
        _ = book.propose(nil, replacing: rule.id, lockUntil: nil, at: monday(12), calendar: calendar)
        book.cancelPending(book.pending[0].id)
        book.applyDue(at: monday(13))
        XCTAssertEqual(book.rules.count, 1)
    }

    func testLockedAndMacLockRefuse() {
        var book = RuleBook()
        let rule = feeds(.gentle)
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(12), calendar: calendar)
        XCTAssertEqual(book.propose(nil, replacing: rule.id, lockUntil: monday(20), at: monday(12), calendar: calendar),
                       .refused(until: monday(20)))
        XCTAssertEqual(book.rules.count, 1)
    }

    func testNewDayMovesTotalsToHistoryAndResetsCounts() {
        var book = RuleBook()
        let rule = feeds()
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        book.roll(to: "2026-11-23")
        book.ledger.record(subject: "site:youtube.com", from: monday(12), to: monday(12, 20), calendar: calendar)
        book.closedToday = 2
        book.refreshUsage()
        XCTAssertEqual(book.day.usedSeconds[rule.id] ?? 0, 20 * 60, accuracy: 0.5)
        book.roll(to: "2026-11-24")
        XCTAssertEqual(book.history.last?.day, "2026-11-23")
        XCTAssertEqual(book.history.last?.feedSeconds ?? 0, 20 * 60, accuracy: 0.5)
        XCTAssertEqual(book.history.last?.closed, 2)
        XCTAssertEqual(book.day, RuleDay())
        XCTAssertEqual(book.ledger.spans.count, 0)
    }

    func testGivenBackGrowsThroughTheDayAndNeverGoesNegative() {
        var book = RuleBook()
        _ = book.propose(feeds(), replacing: nil, lockUntil: nil, at: monday(0), calendar: calendar)
        book.roll(to: "2026-11-23")
        book.beforePerDay = 120 * 60
        XCTAssertEqual(book.givenBackSeconds(at: monday(12), calendar: calendar), 60 * 60, accuracy: 1)
        book.ledger.record(subject: "site:x.com", from: monday(1), to: monday(1, 30), calendar: calendar)
        book.ledger.record(subject: "site:x.com", from: monday(2), to: monday(2, 30), calendar: calendar)
        book.ledger.record(subject: "site:x.com", from: monday(3), to: monday(3, 30), calendar: calendar)
        XCTAssertEqual(book.givenBackSeconds(at: monday(12), calendar: calendar), 0, accuracy: 1,
                       "90 minutes by noon against a 60-minute share")
    }

    func testNoRulesGiveNothingBack() {
        var book = RuleBook()
        book.roll(to: "2026-11-23")
        XCTAssertEqual(book.givenBackSeconds(at: monday(18), calendar: calendar), 0)
        book.roll(to: "2026-11-24")
        XCTAssertTrue(book.history.isEmpty, "a day without rules is not a day Unlure helped")
    }

    func testExceptionsStayOpenAndCannotBeAddedAroundALockedRule() throws {
        var book = RuleBook()
        let locked = DistractionRule(name: "Video", targets: [.site("youtube.com")], action: .block, strictness: .locked)
        let focus = FocusSessionState(startedAt: monday(12), until: monday(13), intent: "", targets: [.site("youtube.com")])
        XCTAssertEqual(book.setException("https://music.youtube.com/watch", on: true, lockUntil: nil, at: monday(12),
                                         calendar: calendar), .applied)
        XCTAssertEqual(book.exceptions, ["music.youtube.com"])
        _ = book.propose(locked, replacing: nil, lockUntil: nil, at: monday(12), calendar: calendar)
        func decide(_ url: String) -> RuleDecision {
            DistractionEngine.decide(.page(URL(string: url)!), at: monday(12, 5), rules: book.rules, day: book.day,
                                     focus: focus, exceptions: book.exceptions, calendar: calendar)
        }
        XCTAssertEqual(decide("https://music.youtube.com/"), .allow, "even in Focus")
        XCTAssertTrue(decide("https://www.youtube.com/").isBlock)
        XCTAssertTrue(decide("https://notmusic.youtube.com/").isBlock)

        // Once the locked rule runs, a new hole in it is refused; removing one is always fine.
        XCTAssertEqual(book.setException("youtube.com", on: true, lockUntil: nil, at: monday(12), calendar: calendar),
                       .refused(until: nil))
        XCTAssertEqual(book.setException("github.com", on: true, lockUntil: nil, at: monday(12), calendar: calendar), .applied)
        XCTAssertEqual(book.setException("github.com", on: true, lockUntil: monday(20), at: monday(12), calendar: calendar),
                       .applied, "already there")
        XCTAssertEqual(book.setException("gitlab.com", on: true, lockUntil: monday(20), at: monday(12), calendar: calendar),
                       .refused(until: monday(20)))
        XCTAssertEqual(book.setException("music.youtube.com", on: false, lockUntil: monday(20), at: monday(12),
                                         calendar: calendar), .applied)
        XCTAssertEqual(book.setException("nonsense", on: true, lockUntil: nil, at: monday(12), calendar: calendar),
                       .invalid(["site"]))
        // A book saved before exceptions existed still loads.
        let old = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(RuleBook())) as? [String: Any])
        XCTAssertNil(old["exceptionHosts"])
        XCTAssertNoThrow(try JSONDecoder().decode(RuleBook.self, from: JSONSerialization.data(withJSONObject: old)))
    }

    func testAWarningComesOnceBeforeItClosesAgain() {
        let wait = DistractionRule(name: "Chat", targets: [.app("com.hnc.Discord")],
                                   action: .wait(seconds: 10, grows: false, opensPerDay: nil, openMinutes: 10))
        var day = DistractionEngine.recordingOpen(RuleDay(), rule: wait, at: monday(12))
        XCTAssertTrue(RelockNotice.due(day: day, rules: [wait], now: monday(12, 5), announced: [:]).isEmpty)
        let due = RelockNotice.due(day: day, rules: [wait], now: monday(12, 9).addingTimeInterval(20), announced: [:])
        XCTAssertEqual(due, [RelockNotice.Item(rule: wait.id, at: monday(12, 10))])
        XCTAssertTrue(RelockNotice.due(day: day, rules: [wait], now: monday(12, 9).addingTimeInterval(40),
                                       announced: [wait.id: monday(12, 10)]).isEmpty, "said once")
        XCTAssertTrue(RelockNotice.due(day: day, rules: [wait], now: monday(12, 11), announced: [:]).isEmpty, "already over")
        // A new open later is a new end, so it is announced again.
        day = DistractionEngine.recordingOpen(day, rule: wait, at: monday(13))
        XCTAssertEqual(RelockNotice.due(day: day, rules: [wait], now: monday(13, 9).addingTimeInterval(30),
                                        announced: [wait.id: monday(12, 10)]).count, 1)
    }

    func testFocusEndsByStrictness() {
        var book = RuleBook()
        let gentle = FocusSessionState(startedAt: monday(12), until: monday(12, 25), intent: "", targets: [.site("x.com")])
        XCTAssertTrue(book.startFocus(gentle))
        XCTAssertEqual(book.howToEndFocus(at: monday(12, 5)), .now)
        var locked = gentle; locked.strictness = .locked; locked.until = monday(13)
        XCTAssertTrue(book.startFocus(locked))
        XCTAssertEqual(book.howToEndFocus(at: monday(12, 5)), .notUntil(monday(13)))
        XCTAssertFalse(book.startFocus(gentle), "a shorter Focus cannot replace a longer running one")
        var tooLong = gentle; tooLong.until = monday(17)
        XCTAssertFalse(book.startFocus(tooLong))
    }

    func testEmergencyPassLiftsRunningRulesOnceAWeek() {
        var book = RuleBook()
        let rule = DistractionRule(name: "Work", targets: [.app("com.hnc.Discord")], action: .block,
                                   window: TimeWindow(startMinute: 9 * 60, endMinute: 17 * 60), strictness: .locked)
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(8), calendar: calendar)
        book.focus = FocusSessionState(startedAt: monday(12), until: monday(13), intent: "", targets: [], strictness: .locked)
        XCTAssertTrue(book.useEmergencyPass(at: monday(12), calendar: calendar))
        XCTAssertNil(book.focus)
        XCTAssertEqual(book.day.snoozedUntil[rule.id], monday(17))
        XCTAssertEqual(DistractionEngine.decide(.app("com.hnc.Discord"), at: monday(16), rules: book.rules,
                                                day: book.day, focus: nil, calendar: calendar), .allow)
        XCTAssertFalse(book.useEmergencyPass(at: monday(14), calendar: calendar))
    }

    // MARK: Browser bridge

    func testBridgeDecidesPagesAndHidesOnlyTheFeed() {
        var book = RuleBook()
        book.rules = [RuleTemplate.feedsOnly.make(),
                      DistractionRule(name: "Chat", targets: [.site("discord.com")],
                                      action: .wait(seconds: 10, grows: true, opensPerDay: 2, openMinutes: 10))]
        func ask(_ url: String, inbox: [DistractionBridge.Report] = [], at now: Date? = nil) -> [String: Any] {
            DistractionBridge.decide(url: url, book: book, inbox: inbox, now: now ?? monday(12), calendar: calendar)
        }
        XCTAssertEqual(ask("https://www.youtube.com/")["action"] as? String, "hideFeed")
        XCTAssertEqual(ask("https://www.youtube.com/")["surface"] as? String, "youtubeHome")
        XCTAssertEqual(ask("https://www.youtube.com/shorts/abc")["action"] as? String, "block")
        XCTAssertEqual(ask("https://www.youtube.com/watch?v=1")["action"] as? String, "allow")
        XCTAssertEqual(ask("chrome://settings")["action"] as? String, "allow")

        let wait = ask("https://discord.com/channels/@me")
        XCTAssertEqual(wait["action"] as? String, "wait")
        XCTAssertEqual(wait["seconds"] as? Int, 10)
        XCTAssertEqual(wait["opensLeft"] as? Int, 2)
        // The open is still in the inbox, not yet in the book: the reload must pass.
        let opened = DistractionBridge.Report(kind: .open, rule: book.rules[1].id, host: nil,
                                              from: monday(12), to: monday(12))
        XCTAssertEqual(ask("https://discord.com/", inbox: [opened], at: monday(12, 1))["action"] as? String, "allow")
        XCTAssertEqual(ask("https://discord.com/", inbox: [opened], at: monday(12, 11))["seconds"] as? Int, 15)
    }

    func testBridgeReportsAreCheckedAndDrained() throws {
        let suite = "unrot.tests.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = DistractionStore(defaults: defaults)
        store.calendar = calendar
        store.clock = { self.monday(12) }
        store.lockUntil = { nil }
        let locked = DistractionRule(name: "Feeds", targets: [.site("x.com")], action: .block, strictness: .locked)
        _ = store.propose(locked, replacing: nil)

        XCTAssertEqual(DistractionBridge.handle(["op": "usage", "host": "https://www.x.com/home", "seconds": 600],
                                                defaults: defaults, now: monday(12))["ok"] as? Bool, true)
        for bad: [String: Any] in [["op": "usage", "host": "x.com", "seconds": 999_999],
                                   ["op": "usage", "host": "not a host", "seconds": 60],
                                   ["op": "opened", "rule": "nope"],
                                   ["op": "snoozed", "rule": locked.id.uuidString]] {
            XCTAssertEqual(DistractionBridge.handle(bad, defaults: defaults, now: monday(12))["ok"] as? Bool, false)
        }
        store.tick()
        XCTAssertEqual(store.book.ledger.seconds(for: locked), 600, accuracy: 0.5)
        XCTAssertTrue(DistractionBridge.loadInbox(defaults).isEmpty, "drained once")
        XCTAssertEqual(DistractionBridge.handle(["op": "decide", "url": "https://x.com/home"], defaults: defaults,
                                                now: monday(12), calendar: calendar)["action"] as? String, "block")
    }

    func testStoreSavesAndReloads() throws {
        let suite = "unrot.tests.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = DistractionStore(defaults: defaults)
        store.calendar = calendar
        store.clock = { self.monday(12) }
        store.lockUntil = { nil }
        XCTAssertEqual(store.propose(feeds(), replacing: nil), .applied)
        let again = DistractionStore(defaults: defaults)
        XCTAssertEqual(again.book.rules.map(\.name), ["Feeds"])
    }

    // MARK: The popup's questions: `site` and `addRule`

    private func bridgeDefaults() throws -> (UserDefaults, String) {
        let suite = "unrot.tests.\(UUID().uuidString)"
        return (try XCTUnwrap(UserDefaults(suiteName: suite)), suite)
    }

    private func saveBook(_ book: RuleBook, to defaults: UserDefaults) throws {
        defaults.set(try JSONEncoder().encode(book), forKey: DistractionStore.key)
    }

    func testSiteReplyGivesTodaysTimeAndTheLimitRule() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        var book = RuleBook()
        book.roll(to: UsageLedger.dayKey(monday(12), calendar: calendar))
        let limit = feeds(minutes: 45)
        _ = book.propose(limit, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        book.ledger.record(subject: "site:youtube.com", from: monday(10), to: monday(10, 20), calendar: calendar)
        book.ledger.record(subject: "site:x.com", from: monday(11), to: monday(11, 5), calendar: calendar)
        try saveBook(book, to: defaults)
        // Five more minutes reported by the extension, not yet drained by the app.
        XCTAssertEqual(DistractionBridge.handle(["op": "usage", "host": "www.youtube.com", "seconds": 300],
                                                defaults: defaults, now: monday(12))["ok"] as? Bool, true)

        let reply = DistractionBridge.handle(["op": "site", "host": "YouTube.com"], defaults: defaults,
                                             now: monday(12), calendar: calendar)
        XCTAssertEqual(reply["ok"] as? Bool, true)
        XCTAssertEqual(reply["host"] as? String, "youtube.com")
        XCTAssertEqual(reply["todaySeconds"] as? Int, 25 * 60, "the ledger plus the inbox, x.com not counted")
        XCTAssertEqual(reply["distracting"] as? Bool, true)
        XCTAssertEqual(reply["walkedAway"] as? Int, 0, "no such counter on the Mac")
        XCTAssertTrue(reply["focus"] is NSNull)
        let rule = try XCTUnwrap(reply["rule"] as? [String: Any])
        XCTAssertEqual(rule["id"] as? String, limit.id.uuidString)
        XCTAssertEqual(rule["name"] as? String, "Feeds")
        XCTAssertEqual(rule["kind"] as? String, "limit")
        XCTAssertEqual(rule["limitSeconds"] as? Int, 45 * 60)
        // A subdomain is covered by the site rule the way the engine covers it.
        let sub = DistractionBridge.handle(["op": "site", "host": "m.youtube.com"], defaults: defaults,
                                           now: monday(12), calendar: calendar)
        XCTAssertEqual((sub["rule"] as? [String: Any])?["kind"] as? String, "limit")
        XCTAssertEqual(sub["todaySeconds"] as? Int, 0, "time is kept per host")
        // Yesterday's ledger is not today's time.
        let tomorrow = DistractionBridge.handle(["op": "site", "host": "youtube.com"], defaults: defaults,
                                                now: monday(12).addingTimeInterval(86_400), calendar: calendar)
        XCTAssertEqual(tomorrow["todaySeconds"] as? Int, 0)
        XCTAssertTrue(try JSONSerialization.data(withJSONObject: reply).count > 0, "the reply is valid JSON")
    }

    func testSiteReplyForAnUnknownHostAndKindsOfOtherRules() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        let reply = DistractionBridge.handle(["op": "site", "host": "example.org"], defaults: defaults,
                                             now: monday(12), calendar: calendar)
        XCTAssertEqual(reply["ok"] as? Bool, true)
        XCTAssertEqual(reply["todaySeconds"] as? Int, 0)
        XCTAssertEqual(reply["distracting"] as? Bool, false)
        XCTAssertTrue(reply["rule"] is NSNull)
        XCTAssertTrue(reply["focus"] is NSNull)
        XCTAssertEqual(DistractionBridge.handle(["op": "site", "host": "news.ycombinator.com"], defaults: defaults,
                                                now: monday(12), calendar: calendar)["distracting"] as? Bool, true)

        var book = RuleBook()
        let feedsOnly = DistractionRule(name: "Feeds only", targets: [.surface(.youtubeHome)], action: .block)
        let night = DistractionRule(name: "Night", targets: [.site("github.com")], action: .block,
                                    window: TimeWindow(startMinute: 22 * 60, endMinute: 7 * 60))
        let off = DistractionRule(name: "Off", enabled: false, targets: [.site("example.org")], action: .block)
        let wait = DistractionRule(name: "Pause", targets: [.site("github.com")],
                                   action: .wait(seconds: 10, grows: true, opensPerDay: 5, openMinutes: 10))
        for rule in [feedsOnly, night, off, wait] {
            _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        }
        try saveBook(book, to: defaults)
        func rule(_ host: String) -> [String: Any]? {
            DistractionBridge.handle(["op": "site", "host": host], defaults: defaults, now: monday(12),
                                     calendar: calendar)["rule"] as? [String: Any]
        }
        XCTAssertEqual(rule("youtube.com")?["kind"] as? String, "feeds")
        XCTAssertNil(rule("youtube.com")?["limitSeconds"], "only limits carry limitSeconds")
        XCTAssertEqual(rule("github.com")?["kind"] as? String, "schedule", "the stronger rule is named first")
        XCTAssertNil(rule("example.org"), "a disabled rule covers nothing")
        let github = DistractionBridge.handle(["op": "site", "host": "github.com"], defaults: defaults,
                                              now: monday(12), calendar: calendar)
        XCTAssertEqual(github["distracting"] as? Bool, true, "a rule makes it distracting")
    }

    func testSiteRefusesABadHost() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        for bad: Any in ["", "you tube.com", "youtube.com/feed", "ex_ample.com", "https://x.com",
                         String(repeating: "a", count: 254), 42] {
            let reply = DistractionBridge.handle(["op": "site", "host": bad], defaults: defaults,
                                                 now: monday(12), calendar: calendar)
            XCTAssertEqual(reply["ok"] as? Bool, false, "\(bad)")
            XCTAssertEqual(reply["reason"] as? String, "bad-host")
        }
        XCTAssertEqual(DistractionBridge.handle(["op": "site"], defaults: defaults, now: monday(12),
                                                calendar: calendar)["reason"] as? String, "bad-host")
    }

    func testSiteReplyNamesARunningFocus() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        var book = RuleBook()
        XCTAssertTrue(book.startFocus(FocusSessionState(startedAt: monday(12), until: monday(12, 45),
                                                        intent: "Write the report", targets: [.site("x.com")])))
        try saveBook(book, to: defaults)
        let reply = DistractionBridge.handle(["op": "site", "host": "x.com"], defaults: defaults,
                                             now: monday(12, 10), calendar: calendar)
        let focus = try XCTUnwrap(reply["focus"] as? [String: Any])
        XCTAssertEqual(focus["title"] as? String, "Write the report")
        XCTAssertEqual(focus["until"] as? Double, monday(12, 45).timeIntervalSince1970 * 1000)
        XCTAssertTrue(DistractionBridge.handle(["op": "site", "host": "x.com"], defaults: defaults,
                                               now: monday(13), calendar: calendar)["focus"] is NSNull,
                      "an ended Focus is not named")
        book.focus?.intent = ""
        try saveBook(book, to: defaults)
        XCTAssertEqual((DistractionBridge.handle(["op": "site", "host": "x.com"], defaults: defaults,
                                                 now: monday(12, 10), calendar: calendar)["focus"]
                        as? [String: Any])?["title"] as? String, "Focus")
    }

    func testAddRuleQueuesAndTheDrainAddsExactlyOneRule() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = DistractionStore(defaults: defaults)
        store.calendar = calendar
        store.clock = { self.monday(12) }
        store.lockUntil = { nil }
        let before = store.book

        let reply = DistractionBridge.handle(["op": "addRule", "host": "www.Reddit.com", "kind": "limit"],
                                             defaults: defaults, now: monday(12))
        XCTAssertEqual(reply["ok"] as? Bool, true)
        XCTAssertEqual(reply["queued"] as? Bool, true)
        XCTAssertEqual(DistractionBridge.loadBook(defaults), before, "the bridge never writes the rule book")
        XCTAssertEqual(DistractionBridge.loadInbox(defaults).count, 1)

        store.tick()
        XCTAssertTrue(DistractionBridge.loadInbox(defaults).isEmpty)
        XCTAssertEqual(store.book.rules.count, 1)
        let rule = try XCTUnwrap(store.book.rules.first)
        XCTAssertEqual(rule.targets, [.site("reddit.com")])
        XCTAssertEqual(rule.action, .dailyLimit(minutesPerDay: 30))
        XCTAssertTrue(rule.enabled)
        XCTAssertEqual(rule.strictness, .gentle)
        XCTAssertEqual(rule.emoji, RuleTemplate.dailyLimit.emoji)
        XCTAssertEqual(rule.problems, [])

        // The same ask again, twice before a drain and once after: still one limit.
        for _ in 0..<2 {
            _ = DistractionBridge.handle(["op": "addRule", "host": "reddit.com", "kind": "limit"],
                                         defaults: defaults, now: monday(12, 1))
        }
        store.tick()
        _ = DistractionBridge.handle(["op": "addRule", "host": "old.reddit.com", "kind": "limit"],
                                     defaults: defaults, now: monday(12, 2))
        store.tick()
        XCTAssertEqual(store.book.rules.count, 1, "an existing limit already covers it")

        // Another kind is another rule, with the Mac's own template settings.
        for kind in ["wait", "feeds"] {
            XCTAssertEqual(DistractionBridge.handle(["op": "addRule", "host": "reddit.com", "kind": kind],
                                                    defaults: defaults, now: monday(12, 3))["ok"] as? Bool, true)
        }
        store.tick()
        XCTAssertEqual(store.book.rules.count, 3)
        let wait = try XCTUnwrap(store.book.rules.first { if case .wait = $0.action { return true }; return false })
        XCTAssertEqual(wait.action, RuleTemplate.wait.make().action)
        XCTAssertEqual(wait.emoji, RuleTemplate.wait.emoji)
        let feedRule = try XCTUnwrap(store.book.rules.last)
        XCTAssertEqual(feedRule.targets, [.surface(.redditHome), .surface(.redditPopular)])
        XCTAssertEqual(feedRule.action, .block)
        XCTAssertEqual(feedRule.emoji, RuleTemplate.feedsOnly.emoji)
        XCTAssertEqual(DistractionBridge.kind(of: feedRule, host: "reddit.com"), "feeds")
        XCTAssertEqual(store.book.rules.first?.id, rule.id, "nothing existing was changed")
        XCTAssertEqual(store.book.rules.first, rule)
    }

    func testAddRuleNeverDuplicatesAFeedsOnlyRuleOrLoosensAnything() throws {
        var book = RuleBook()
        let locked = DistractionRule(name: "Closed", targets: [.site("x.com")], action: .block, strictness: .locked)
        _ = book.propose(RuleTemplate.feedsOnly.make(), replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        _ = book.propose(locked, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        let before = book.rules
        let asks = [DistractionBridge.Report(kind: .addRule, rule: nil, host: "youtube.com", from: monday(12),
                                             to: monday(12), ruleKind: .feeds),
                    DistractionBridge.Report(kind: .addRule, rule: nil, host: "x.com", from: monday(12),
                                             to: monday(12), ruleKind: .limit),
                    DistractionBridge.Report(kind: .addRule, rule: nil, host: nil, from: monday(12),
                                             to: monday(12), ruleKind: .limit),
                    DistractionBridge.Report(kind: .addRule, rule: nil, host: "x.com", from: monday(12),
                                             to: monday(12), ruleKind: nil)]
        book.drain(asks, calendar: calendar)
        XCTAssertEqual(Array(book.rules.prefix(2)), before, "existing rules untouched")
        XCTAssertEqual(book.rules.count, 3, "only the x.com limit is new; the feeds rule already covers YouTube")
        XCTAssertEqual(book.rules.last?.action, .dailyLimit(minutesPerDay: 30))
    }

    func testAddRuleRefusesBadHostsAndKinds() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        func ask(_ message: [String: Any]) -> String? {
            var full = message; full["op"] = "addRule"
            let reply = DistractionBridge.handle(full, defaults: defaults, now: monday(12))
            XCTAssertEqual(reply["ok"] as? Bool, false)
            return reply["reason"] as? String
        }
        XCTAssertEqual(ask(["host": "reddit.com", "kind": "block"]), "bad-kind")
        XCTAssertEqual(ask(["host": "reddit.com", "kind": "closed"]), "bad-kind")
        XCTAssertEqual(ask(["host": "reddit.com"]), "bad-kind")
        XCTAssertEqual(ask(["host": "reddit com", "kind": "limit"]), "bad-host")
        XCTAssertEqual(ask(["host": "localhost", "kind": "limit"]), "bad-host", "a rule needs a real site")
        XCTAssertEqual(ask(["kind": "limit"]), "bad-host")
        XCTAssertEqual(ask(["host": "github.com", "kind": "feeds"]), "no-feed", "no feed is known there")
        XCTAssertEqual(ask(["host": "tiktok.com", "kind": "feeds"]), "no-feed", "TikTok is all feed, as in the template")
        XCTAssertTrue(DistractionBridge.loadInbox(defaults).isEmpty, "nothing refused is queued")
    }

    func testOldInboxesWithoutTheNewFieldsStillLoad() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        let json = """
        [{"kind":"usage","host":"x.com","from":785505600,"to":785506200},
         {"kind":"open","rule":"\(UUID().uuidString)","from":785505600,"to":785505600}]
        """
        defaults.set(Data(json.utf8), forKey: DistractionBridge.inboxKey)
        let inbox = DistractionBridge.loadInbox(defaults)
        XCTAssertEqual(inbox.map(\.kind), [.usage, .open])
        XCTAssertEqual(inbox.first?.host, "x.com")
        XCTAssertNil(inbox.first?.ruleKind)
        // And a new report round-trips with its kind.
        DistractionBridge.append(.init(kind: .addRule, rule: nil, host: "x.com", from: monday(12), to: monday(12),
                                       ruleKind: .wait), to: defaults)
        XCTAssertEqual(DistractionBridge.loadInbox(defaults).last?.ruleKind, .wait)
    }

    // MARK: Walk-aways, answers, the limit's numbers and the app's address

    func testWalkAwaysAndAnswersAreCheckedQueuedAndDrainedIntoToday() throws {
        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = DistractionStore(defaults: defaults)
        store.calendar = calendar
        store.clock = { self.monday(12) }
        store.lockUntil = { nil }
        let wait = DistractionRule(name: "Videos", targets: [.site("youtube.com")],
                                   action: .wait(seconds: 10, grows: false, opensPerDay: nil, openMinutes: 10))
        _ = store.propose(wait, replacing: nil)
        let id = wait.id.uuidString
        func send(_ message: [String: Any]) -> [String: Any] {
            DistractionBridge.handle(message, defaults: defaults, now: monday(12), calendar: calendar)
        }

        XCTAssertEqual(send(["op": "walkedAway", "rule": id, "host": "www.YouTube.com"])["ok"] as? Bool, true)
        XCTAssertEqual(send(["op": "walkedAway", "rule": id, "host": "m.youtube.com"])["ok"] as? Bool, true)
        XCTAssertEqual(send(["op": "walkedAway"])["ok"] as? Bool, true, "the adult block page names nothing")
        XCTAssertEqual(send(["op": "answer", "rule": id, "answer": "bored"])["ok"] as? Bool, true)
        XCTAssertEqual(send(["op": "answer", "rule": id, "answer": "break"])["ok"] as? Bool, true)
        for bad: [String: Any] in [["op": "walkedAway", "rule": "nope"],
                                   ["op": "walkedAway", "host": "not a host"],
                                   ["op": "walkedAway", "host": 7],
                                   ["op": "answer", "rule": id, "answer": "Bored"],
                                   ["op": "answer", "rule": id],
                                   ["op": "answer", "answer": "bored"]] {
            XCTAssertEqual(send(bad)["ok"] as? Bool, false, "\(bad)")
        }
        XCTAssertEqual(DistractionBridge.loadInbox(defaults).count, 5)
        XCTAssertEqual(DistractionBridge.loadBook(defaults).walkAwaysToday, nil, "the bridge never writes the book")

        // Before the app drains, the popup already sees them, subdomains included.
        XCTAssertEqual(send(["op": "site", "host": "youtube.com"])["walkedAway"] as? Int, 2)
        XCTAssertEqual(send(["op": "site", "host": "x.com"])["walkedAway"] as? Int, 0)

        store.tick()
        XCTAssertTrue(DistractionBridge.loadInbox(defaults).isEmpty)
        XCTAssertEqual(store.book.walkAwaysToday, ["site:youtube.com": 1, "site:m.youtube.com": 1, "": 1])
        XCTAssertEqual(store.book.walkedAwayToday, 3)
        XCTAssertEqual(store.book.answersToday, [id: ["bored": 1, "break": 1]])
        XCTAssertEqual(send(["op": "site", "host": "youtube.com"])["walkedAway"] as? Int, 2, "counted once after the drain")

        // The Mac's own panel adds to the same count.
        store.recordWalkAway(subject: "app:com.example.game")
        XCTAssertEqual(store.book.walkedAwayToday, 4)

        // A new day keeps them in history and starts again at zero.
        var book = store.book
        book.roll(to: "2026-11-24")
        XCTAssertEqual(book.history.last?.walkedAway, 4)
        XCTAssertEqual(book.history.last?.answers, ["bored": 1, "break": 1])
        XCTAssertNil(book.walkAwaysToday)
        XCTAssertNil(book.answersToday)
    }

    func testYesterdaysWalkAwayAndAnUnknownRulesAnswerAreDropped() {
        var book = RuleBook()
        let rule = feeds()
        _ = book.propose(rule, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        book.roll(to: "2026-11-23")
        let late = monday(0).addingTimeInterval(-60)
        book.drain([.init(kind: .walkAway, rule: nil, host: "x.com", from: late, to: late),
                    .init(kind: .answer, rule: UUID(), host: nil, from: monday(12), to: monday(12), answer: .habit),
                    .init(kind: .answer, rule: rule.id, host: nil, from: monday(12), to: monday(12), answer: nil)],
                   calendar: calendar)
        XCTAssertNil(book.walkAwaysToday)
        XCTAssertNil(book.answersToday)
    }

    func testBooksAndInboxesFromBeforeWalkAwaysStillLoad() throws {
        var book = RuleBook()
        _ = book.propose(feeds(), replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        book.roll(to: "2026-11-22")
        book.roll(to: "2026-11-23")
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(book)) as? [String: Any])
        XCTAssertNil(json["walkAwaysToday"])
        var history = try XCTUnwrap(json["history"] as? [[String: Any]])
        history[0].removeValue(forKey: "walkedAway")
        history[0].removeValue(forKey: "answers")
        json["history"] = history
        let old = try JSONDecoder().decode(RuleBook.self, from: JSONSerialization.data(withJSONObject: json))
        XCTAssertEqual(old.walkedAwayToday, 0)
        XCTAssertNil(old.history.first?.walkedAway)

        let (defaults, suite) = try bridgeDefaults()
        defer { defaults.removePersistentDomain(forName: suite) }
        DistractionBridge.append(.init(kind: .answer, rule: UUID(), host: nil, from: monday(12), to: monday(12),
                                       answer: .rest), to: defaults)
        XCTAssertEqual(DistractionBridge.loadInbox(defaults).last?.answer, .rest)
        let raw = try XCTUnwrap(String(data: XCTUnwrap(defaults.data(forKey: DistractionBridge.inboxKey)), encoding: .utf8))
        XCTAssertTrue(raw.contains("\"answer\":\"break\""), "the stable key goes on disk")
    }

    func testALimitBlockCarriesItsNumbersAndTheSitesThatUsedIt() throws {
        var book = RuleBook()
        book.roll(to: "2026-11-23")
        let limit = DistractionRule(name: "Feeds", targets: [.site("youtube.com"), .site("x.com"), .site("reddit.com")],
                                    action: .dailyLimit(minutesPerDay: 60), strictness: .locked)
        _ = book.propose(limit, replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        book.ledger.record(subject: "site:youtube.com", from: monday(10), to: monday(10, 30), calendar: calendar)
        book.ledger.record(subject: "site:m.youtube.com", from: monday(10, 40), to: monday(10, 50), calendar: calendar)
        book.ledger.record(subject: "site:x.com", from: monday(11), to: monday(11, 20), calendar: calendar)
        book.ledger.record(subject: "site:github.com", from: monday(11, 20), to: monday(11, 50), calendar: calendar)
        book.refreshUsage()
        let inbox = [DistractionBridge.Report(kind: .usage, rule: nil, host: "reddit.com",
                                              from: monday(11, 50), to: monday(11, 55))]
        let reply = DistractionBridge.decide(url: "https://youtube.com/watch?v=1", book: book, inbox: inbox,
                                             now: monday(12), calendar: calendar)
        XCTAssertEqual(reply["reason"] as? String, "limitReached")
        XCTAssertEqual(reply["limitSeconds"] as? Int, 3600)
        XCTAssertEqual(reply["usedSeconds"] as? Int, 65 * 60, "the five minutes not drained yet count too")
        let hosts = try XCTUnwrap(reply["hosts"] as? [[String: Any]])
        XCTAssertEqual(hosts.map { $0["host"] as? String }, ["youtube.com", "x.com", "m.youtube.com"])
        XCTAssertEqual(hosts.map { $0["seconds"] as? Int }, [1800, 1200, 600], "three at most: reddit's five minutes are left out")
        XCTAssertEqual(reply["pass"] as? Bool, true)
        XCTAssertNil(reply["snoozeDelay"], "locked: no extra minutes in the browser")

        // Any other block carries no numbers.
        var closed = RuleBook()
        _ = closed.propose(DistractionRule(name: "Shut", targets: [.site("x.com")], action: .block),
                           replacing: nil, lockUntil: nil, at: monday(9), calendar: calendar)
        let other = DistractionBridge.decide(url: "https://x.com/", book: closed, inbox: [], now: monday(12), calendar: calendar)
        XCTAssertNil(other["limitSeconds"])
        XCTAssertNil(other["hosts"])
    }

    func testTheAppsAddressAcceptsOnlyItsFixedActions() throws {
        func parse(_ text: String) -> AppLink? { URL(string: text).flatMap(AppLink.parse) }
        XCTAssertEqual(parse("unrot://focus?minutes=25"), .focus(minutes: 25))
        XCTAssertEqual(parse("hisn://focus?minutes=240"), .focus(minutes: 240))
        XCTAssertEqual(parse("UNROT://Focus"), .focus(minutes: 25))
        XCTAssertEqual(parse("unrot://breathe"), .breathe)
        XCTAssertEqual(parse("unrot://rules"), .rules)
        XCTAssertEqual(parse("unrot://pass"), .pass)
        XCTAssertEqual(parse("unrot:breathe"), .breathe)
        for opensOnly in ["unrot://", "unrot://open", "unrot://delete-rules", "unrot://focus?minutes=4",
                          "unrot://focus?minutes=241", "unrot://focus?minutes=-5", "unrot://focus?minutes=25.5",
                          "unrot://focus?minutes=0025", "unrot://focus?minutes=25&minutes=999", "unrot://focus?minutes=%D9%A2%D9%A5"] {
            XCTAssertEqual(parse(opensOnly), .open, opensOnly)
        }
        XCTAssertNil(parse("https://unrot.app/focus"))
        XCTAssertNil(parse("file:///Applications"))

        XCTAssertEqual(AppLink.from(message: ["what": "focus", "minutes": 25]), .focus(minutes: 25))
        XCTAssertEqual(AppLink.from(message: ["what": "app"]), .open)
        XCTAssertEqual(AppLink.from(message: ["what": "pass"]), .pass)
        for bad: [String: Any] in [["what": "focus"], ["what": "focus", "minutes": "25"], ["what": "focus", "minutes": 2.5],
                                   ["what": "focus", "minutes": 1000], ["what": "focus", "minutes": true],
                                   ["what": "https://example.com"], ["what": "open"], [:]] {
            XCTAssertNil(AppLink.from(message: bad), "\(bad)")
        }
        // What the bridge builds, the app reads back as the same action.
        for link: AppLink in [.open, .focus(minutes: 25), .breathe, .rules, .pass] {
            XCTAssertEqual(AppLink.parse(link.url()), link)
            XCTAssertEqual(AppLink.parse(link.url(scheme: "hisn")), link)
        }
        XCTAssertEqual(AppLink.focus(minutes: 25).url().absoluteString, "unrot://focus?minutes=25")
        XCTAssertTrue(AppLink.focus(minutes: 25).inBackground)
        XCTAssertFalse(AppLink.breathe.inBackground)
    }
}
