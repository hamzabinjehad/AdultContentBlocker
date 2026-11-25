import Foundation

/// The browser's side of the distraction rules, spoken over native messaging.
///
/// The extension never holds the rules. For each page it asks the bridge
/// "what should happen here?", and it reports back what the person did: an
/// open after a wait, and how long a site was in front. The bridge process is
/// short-lived and separate from the app, so it writes nothing to the rule
/// book: reports go to an inbox the app drains (`DistractionStore.tick`).
///
/// Only hosts and rule ids cross this channel. Page titles, paths of allowed
/// pages and search text are never stored.
public enum DistractionBridge {
    public static let inboxKey = "unrot.inbox.v1"
    public static let maxInbox = 500

    public struct Report: Codable, Equatable, Sendable {
        public enum Kind: String, Codable, Sendable { case open, usage, snooze, addRule, walkAway, answer }
        public var kind: Kind
        public var rule: UUID?
        public var host: String?
        public var from: Date
        public var to: Date
        /// For `.addRule` only. Optional, so inboxes saved before it existed still load.
        public var ruleKind: QuickRule? = nil
        /// For `.answer` only: what the person said they opened the site for.
        public var answer: WaitAnswer? = nil
    }

    /// The answers on the pause page to "What did you open it for?". Stable
    /// keys: they are stored per day and the extension sends them as they are.
    /// Only the key and the rule id cross the channel, never the page.
    public enum WaitAnswer: String, Codable, CaseIterable, Sendable {
        case need, bored
        case rest = "break"
        case habit
    }

    /// The rules the extension's popup may ask for, one host at a time. Each
    /// only adds: the app never removes or loosens a rule because of it.
    public enum QuickRule: String, Codable, CaseIterable, Sendable {
        /// 30 minutes a day.
        case limit
        /// A pause before opening, with `RuleTemplate.wait`'s settings.
        case wait
        /// The site's feeds and short-video players close; the rest stays.
        case feeds
    }

    /// The reply to `{"type":"distraction","op":"decide","url":…}`.
    public static func decide(url: String, book: RuleBook, inbox: [Report], now: Date,
                              calendar: Calendar) -> [String: Any] {
        guard let page = URL(string: url), let scheme = page.scheme?.lowercased(),
              scheme == "http" || scheme == "https" else { return ["ok": true, "action": "allow"] }
        var day = book.day
        // Reports the app has not drained yet still count: without this, the
        // page reloaded after "Open" would be asked to wait again.
        for report in inbox {
            guard let id = report.rule, let rule = book.rules.first(where: { $0.id == id }) else { continue }
            switch report.kind {
            case .open: day = DistractionEngine.recordingOpen(day, rule: rule, at: report.from)
            case .snooze: day = SnoozePolicy.granting(day, rule: id, at: report.from)
            case .usage, .addRule, .walkAway, .answer: break
            }
        }
        let decision = DistractionEngine.decide(.page(page), at: now, rules: book.rules, day: day,
                                                focus: book.focus, exceptions: book.exceptions, calendar: calendar)
        switch decision {
        case .allow:
            return ["ok": true, "action": "allow"]
        case let .wait(id, seconds, opensLeft, openMinutes):
            var reply: [String: Any] = ["ok": true, "action": "wait", "rule": id.uuidString,
                                        "ruleName": name(of: id, in: book), "seconds": seconds,
                                        "openMinutes": openMinutes]
            if let opensLeft { reply["opensLeft"] = opensLeft }
            if let own = book.ownReason { reply["own"] = own }
            return reply
        case let .block(id, reason, until):
            let rule = book.rules.first { $0.id == id }
            var reply: [String: Any] = ["ok": true, "action": "block", "rule": id.uuidString,
                                        "ruleName": name(of: id, in: book), "reason": reason.rawValue]
            if let own = book.ownReason { reply["own"] = own }
            reply["pass"] = EmergencyPass.available(lastUsed: book.emergencyPassUsed, at: now)
            if let until { reply["until"] = until.timeIntervalSince1970 * 1000 }
            // A feed surface on a page that is otherwise allowed: the extension
            // hides the feed and leaves the page, instead of closing the tab.
            if let rule, let surface = feedOnlySurface(rule: rule, page: page) {
                reply["action"] = "hideFeed"
                reply["surface"] = surface.rawValue
            }
            let strictness = reason == .focus ? (book.focus?.strictness ?? .gentle) : (rule?.strictness ?? .gentle)
            if reason != .focus,
               let delay = SnoozePolicy.delayBeforeSnooze(strictness: strictness,
                                                          snoozesToday: day.snoozesToday[id] ?? 0) {
                reply["snoozeDelay"] = delay
            }
            if reason == .focus, let intent = book.focus?.intent, !intent.isEmpty { reply["intent"] = intent }
            if reason == .limitReached, let rule, case let .dailyLimit(minutes) = rule.action {
                let used = limitUse(rule: rule, book: book, inbox: inbox, now: now, calendar: calendar)
                reply["limitSeconds"] = minutes * 60
                reply["usedSeconds"] = Int(max(used.seconds, day.usedSeconds[id] ?? 0).rounded())
                if !used.hosts.isEmpty {
                    reply["hosts"] = used.hosts.map { ["host": $0.host, "seconds": Int($0.seconds.rounded())] as [String: Any] }
                }
            }
            return reply
        }
    }

    /// Today's time on what a limit rule covers, with the app's own ledger and
    /// the reports it has not drained yet, and the sites that used most of it
    /// (up to three, largest first). Sites only: apps are not named here.
    static func limitUse(rule: DistractionRule, book: RuleBook, inbox: [Report], now: Date,
                         calendar: Calendar) -> (seconds: Double, hosts: [(host: String, seconds: Double)]) {
        let key = UsageLedger.dayKey(now, calendar: calendar)
        var ledger = book.ledger.day == key ? book.ledger : UsageLedger(day: key)
        for report in inbox where report.kind == .usage {
            guard let host = report.host else { continue }
            ledger.record(subject: "site:" + host, from: report.from, to: report.to, calendar: calendar)
        }
        var bySubject: [String: [UsageLedger.Span]] = [:]
        for span in ledger.spans where span.subject.hasPrefix("site:") { bySubject[span.subject, default: []].append(span) }
        var hosts: [(host: String, seconds: Double)] = []
        for (subject, spans) in bySubject {
            // A ledger of one subject asks the rule exactly the way the limit does.
            var one = UsageLedger(day: key)
            for span in spans { one.record(subject: subject, from: span.start, to: span.end, calendar: calendar) }
            let seconds = one.seconds(for: rule)
            if seconds >= 1 { hosts.append((String(subject.dropFirst(5)), seconds)) }
        }
        hosts.sort { $0.seconds != $1.seconds ? $0.seconds > $1.seconds : $0.host < $1.host }
        return (ledger.seconds(for: rule), Array(hosts.prefix(3)))
    }

    /// The home feeds that are part of a page people still need (YouTube's
    /// front page has the search box). Short-video players are whole pages and
    /// are closed like any other.
    static func feedOnlySurface(rule: DistractionRule, page: URL) -> FeedSurface? {
        for case let .surface(surface) in rule.targets where !surface.isShortVideo && surface.matches(page) {
            // A whole-site rule in the same rule closes the page anyway.
            let siteToo = rule.targets.contains { target in
                if case .site = target { return DistractionRule.target(target, covers: .page(page)) }
                return false
            }
            return siteToo ? nil : surface
        }
        return nil
    }

    private static func name(of id: UUID, in book: RuleBook) -> String {
        book.rules.first { $0.id == id }?.name ?? "Focus"
    }

    /// Validates a report from the extension. Usage is cut to a sane length and
    /// to a real host; anything else is dropped.
    public static func report(from message: [String: Any], now: Date) -> Report? {
        switch message["op"] as? String {
        case "opened", "snoozed":
            guard let text = message["rule"] as? String, let id = UUID(uuidString: text) else { return nil }
            return Report(kind: message["op"] as? String == "opened" ? .open : .snooze,
                          rule: id, host: nil, from: now, to: now)
        case "usage":
            guard let raw = message["host"] as? String, let host = RuleTarget.normalizedSite(raw),
                  let seconds = (message["seconds"] as? NSNumber)?.doubleValue,
                  seconds >= 1, seconds <= UsageLedger.maxSpan else { return nil }
            return Report(kind: .usage, rule: nil, host: host, from: now.addingTimeInterval(-seconds), to: now)
        case "walkedAway":
            // The person closed a pause instead of opening, or left the block
            // page for somewhere better. Both fields are optional (the adult
            // block page names neither), but one that is sent must be valid.
            var rule: UUID?
            if let raw = message["rule"] {
                guard let text = raw as? String, let id = UUID(uuidString: text) else { return nil }
                rule = id
            }
            var host: String?
            if let raw = message["host"] {
                guard let valid = validHost(raw), let site = RuleTarget.normalizedSite(valid) else { return nil }
                host = site
            }
            return Report(kind: .walkAway, rule: rule, host: host, from: now, to: now)
        case "answer":
            guard let text = message["rule"] as? String, let id = UUID(uuidString: text),
                  let key = message["answer"] as? String, let answer = WaitAnswer(rawValue: key) else { return nil }
            return Report(kind: .answer, rule: id, host: nil, from: now, to: now, answer: answer)
        default:
            return nil
        }
    }

    public static func loadInbox(_ defaults: UserDefaults?) -> [Report] {
        guard let data = defaults?.data(forKey: inboxKey) else { return [] }
        return (try? JSONDecoder().decode([Report].self, from: data)) ?? []
    }

    public static func append(_ report: Report, to defaults: UserDefaults?) {
        var inbox = loadInbox(defaults)
        inbox.append(report)
        if inbox.count > maxInbox { inbox.removeFirst(inbox.count - maxInbox) }
        if let data = try? JSONEncoder().encode(inbox) { defaults?.set(data, forKey: inboxKey) }
    }

    public static func loadBook(_ defaults: UserDefaults?) -> RuleBook {
        guard let data = defaults?.data(forKey: DistractionStore.key),
              let book = try? JSONDecoder().decode(RuleBook.self, from: data) else { return RuleBook() }
        return book
    }

    /// Sites people lose time in. The extension reports time for these and for
    /// rule sites only, so ordinary browsing never crosses the channel.
    public static let knownDistracting: Set<String> = [
        "x.com", "instagram.com", "facebook.com", "reddit.com", "tiktok.com", "threads.net", "snapchat.com",
        "pinterest.com", "linkedin.com", "tumblr.com", "bsky.app",
        "youtube.com", "twitch.tv", "netflix.com", "primevideo.com", "disneyplus.com", "vimeo.com", "dailymotion.com",
        "news.google.com", "bbc.com", "cnn.com", "nytimes.com", "theguardian.com", "news.ycombinator.com",
        "spiegel.de", "aljazeera.com",
        "amazon.com", "ebay.com", "aliexpress.com", "temu.com", "etsy.com", "shein.com",
        "store.steampowered.com", "epicgames.com", "roblox.com", "chess.com", "poki.com",
        "discord.com", "web.whatsapp.com", "web.telegram.org", "messenger.com", "slack.com",
    ]

    /// The reply to `op: "watch"`: which hosts the extension must ask about.
    /// `all` is true while a Focus session closes everything but its chosen
    /// sites, because then every page needs a decision.
    public static func watch(book: RuleBook, now: Date) -> [String: Any] {
        var hosts = Set<String>()
        func add(_ targets: Set<RuleTarget>) {
            for target in targets {
                switch target {
                case let .site(host): hosts.insert(host)
                case let .surface(surface): hosts.formUnion(surface.aliases)
                case .app: break
                }
            }
        }
        for rule in book.rules where rule.enabled { add(rule.targets) }
        var all = false
        var focusUntil: Double?
        if let focus = book.focus, focus.isRunning(at: now) {
            add(focus.targets)
            all = focus.allowOnly
            focusUntil = focus.until.timeIntervalSince1970 * 1000
        }
        var reply: [String: Any] = ["ok": true, "all": all, "hosts": hosts.sorted(),
                                    "usageHosts": knownDistracting.union(hosts).sorted()]
        if let focusUntil { reply["focusUntil"] = focusUntil }
        if let reason = book.ownReason { reply["reason"] = reason }
        return reply
    }

    // MARK: One host, for the popup

    /// A host as the extension sends it: lower-cased, 1 to 253 characters of
    /// `a-z`, `0-9`, `.` and `-`. Anything else is refused, not repaired.
    static func validHost(_ raw: Any?) -> String? {
        guard let text = raw as? String else { return nil }
        let host = text.lowercased()
        let allowed = Set("abcdefghijklmnopqrstuvwxyz0123456789.-")
        guard !host.isEmpty, host.count <= 253, host.allSatisfy({ allowed.contains($0) }) else { return nil }
        return host
    }

    /// Whether `target` reaches `host` at all. A site target matches the way
    /// the engine matches a page on that host (the site and its subdomains); a
    /// surface target matches when it is a part of that host.
    static func target(_ target: RuleTarget, coversHost host: String) -> Bool {
        switch target {
        case .site:
            guard let url = URL(string: "https://" + host + "/") else { return false }
            return DistractionRule.target(target, covers: .page(url))
        case let .surface(surface):
            return surface.aliases.contains { host == $0 || host.hasSuffix("." + $0) }
        case .app:
            return false
        }
    }

    /// The short kind the extension shows for `rule` on `host`:
    /// `.dailyLimit` is "limit", `.wait` is "wait", and `.block` is "feeds"
    /// when only the host's feed surfaces are covered, "schedule" when it has
    /// a time window and "closed" when it runs all day.
    static func kind(of rule: DistractionRule, host: String) -> String {
        switch rule.action {
        case .dailyLimit: return "limit"
        case .wait: return "wait"
        case .block:
            let wholeSite = rule.targets.contains { target in
                if case .site = target { return Self.target(target, coversHost: host) }
                return false
            }
            if !wholeSite { return "feeds" }
            return rule.window == nil ? "closed" : "schedule"
        }
    }

    /// Enabled rules that reach `host`, the strongest kind first, then in the book's order.
    static func rules(covering host: String, in book: RuleBook) -> [DistractionRule] {
        let order = ["closed": 0, "schedule": 1, "limit": 2, "wait": 3, "feeds": 4]
        return book.rules.enumerated()
            .filter { $0.element.enabled && $0.element.targets.contains { target($0, coversHost: host) } }
            .sorted { lhs, rhs in
                let l = order[kind(of: lhs.element, host: host)] ?? 9, r = order[kind(of: rhs.element, host: host)] ?? 9
                return l != r ? l < r : lhs.offset < rhs.offset
            }
            .map(\.element)
    }

    /// The host or one of its parent domains is in `knownDistracting`.
    static func isKnownDistracting(_ host: String) -> Bool {
        var rest = Substring(host)
        while !rest.isEmpty {
            if knownDistracting.contains(String(rest)) { return true }
            guard let dot = rest.firstIndex(of: ".") else { return false }
            rest = rest[rest.index(after: dot)...]
        }
        return false
    }

    /// The reply to `op: "site"`: today's time, the rule and Focus for one host.
    ///
    /// `walkedAway` is today's count of pauses closed instead of opened on this
    /// host and its subdomains (`RuleBook.walkAwaysToday`), with the reports the
    /// app has not drained yet.
    public static func site(host: String, book: RuleBook, inbox: [Report], now: Date,
                            calendar: Calendar) -> [String: Any] {
        // Usage is recorded under the same normalised host `report(from:)` uses.
        let key = RuleTarget.normalizedSite(host) ?? host
        let dayStart = calendar.startOfDay(for: now)
        let dayEnd = calendar.date(byAdding: .day, value: 1, to: dayStart) ?? now
        var spans: [(Date, Date)] = []
        if book.ledger.day == UsageLedger.dayKey(now, calendar: calendar) {
            spans += book.ledger.spans.filter { $0.subject == "site:" + key }.map { ($0.start, $0.end) }
        }
        // Reports the app has not drained yet still count, as in `decide`.
        for report in inbox where report.kind == .usage && report.host == key {
            let start = max(report.from, dayStart)
            let end = min(report.to, dayEnd, report.from.addingTimeInterval(UsageLedger.maxSpan))
            if end > start { spans.append((start, end)) }
        }
        let todaySeconds = Int(UsageLedger.unionSeconds(spans).rounded())

        let covering = rules(covering: key, in: book)
        var rule: Any = NSNull()
        if let first = covering.first {
            var entry: [String: Any] = ["id": first.id.uuidString, "name": first.name, "kind": kind(of: first, host: key)]
            if case let .dailyLimit(minutes) = first.action { entry["limitSeconds"] = minutes * 60 }
            rule = entry
        }
        var focus: Any = NSNull()
        if let session = book.focus, session.isRunning(at: now) {
            focus = ["title": session.intent.isEmpty ? "Focus" : session.intent,
                     "until": session.until.timeIntervalSince1970 * 1000] as [String: Any]
        }
        let today = UsageLedger.dayKey(now, calendar: calendar)
        func onHost(_ subject: String) -> Bool {
            guard subject.hasPrefix("site:") else { return false }
            let site = subject.dropFirst(5)
            return site == key || site.hasSuffix("." + key)
        }
        var walkedAway = book.dayKey == today
            ? (book.walkAwaysToday ?? [:]).filter { onHost($0.key) }.values.reduce(0, +) : 0
        walkedAway += inbox.filter { report in
            report.kind == .walkAway && UsageLedger.dayKey(report.from, calendar: calendar) == today
                && report.host.map { onHost("site:" + $0) } == true
        }.count
        return ["ok": true, "host": host, "todaySeconds": todaySeconds,
                "distracting": isKnownDistracting(key) || !covering.isEmpty,
                "rule": rule, "walkedAway": walkedAway, "focus": focus]
    }

    /// The feed surfaces a "feeds" rule for `host` closes. TikTok is left out,
    /// as in `RuleTemplate.feedsOnly`: its surface is the whole site.
    static func feedSurfaces(for host: String) -> [FeedSurface] {
        FeedSurface.allCases.filter { $0 != .tiktok && target(.surface($0), coversHost: host) }
    }

    /// The rule the app adds for `addRule`, with the same settings the Mac's
    /// own templates give a new rule of that type (`RuleTemplate` in
    /// `DistractionRulesView.swift`, which this process does not link): a limit
    /// of 30 minutes, `RuleTemplate.wait`'s pause, `RuleTemplate.feedsOnly`'s
    /// block. Gentle, all day, named after the host like a suggested limit.
    static func quickRule(_ kind: QuickRule, host: String) -> DistractionRule? {
        switch kind {
        case .limit:
            return DistractionRule(name: host, targets: [.site(host)], action: .dailyLimit(minutesPerDay: 30),
                                   emoji: "\u{23F3}")
        case .wait:
            return DistractionRule(name: host, targets: [.site(host)],
                                   action: .wait(seconds: 10, grows: true, opensPerDay: 5, openMinutes: 10),
                                   emoji: "\u{1F32C}\u{FE0F}")
        case .feeds:
            let surfaces = feedSurfaces(for: host)
            guard !surfaces.isEmpty else { return nil }
            return DistractionRule(name: host, targets: Set(surfaces.map(RuleTarget.surface)), action: .block,
                                   emoji: "\u{1F4F0}")
        }
    }

    /// The reply to `op: "addRule"`. Only queues: the app adds the rule on its next drain.
    static func queueRule(_ message: [String: Any], defaults: UserDefaults?, now: Date) -> [String: Any] {
        guard let raw = validHost(message["host"]), let host = RuleTarget.normalizedSite(raw)
        else { return ["ok": false, "reason": "bad-host"] }
        guard let text = message["kind"] as? String, let kind = QuickRule(rawValue: text)
        else { return ["ok": false, "reason": "bad-kind"] }
        guard quickRule(kind, host: host) != nil else { return ["ok": false, "reason": "no-feed"] }
        append(Report(kind: .addRule, rule: nil, host: host, from: now, to: now, ruleKind: kind), to: defaults)
        return ["ok": true, "queued": true]
    }

    /// The whole native-messaging case, for `HisnBridge/main.swift`.
    public static func handle(_ message: [String: Any], defaults: UserDefaults?, now: Date,
                              calendar: Calendar = .current) -> [String: Any] {
        if message["op"] as? String == "site" {
            guard let host = validHost(message["host"]) else { return ["ok": false, "reason": "bad-host"] }
            return site(host: host, book: loadBook(defaults), inbox: loadInbox(defaults), now: now, calendar: calendar)
        }
        if message["op"] as? String == "addRule" { return queueRule(message, defaults: defaults, now: now) }
        if message["op"] as? String == "decide" {
            guard let url = message["url"] as? String else { return ["ok": false, "reason": "no-url"] }
            return decide(url: url, book: loadBook(defaults), inbox: loadInbox(defaults), now: now, calendar: calendar)
        }
        if message["op"] as? String == "watch" { return watch(book: loadBook(defaults), now: now) }
        guard let report = report(from: message, now: now) else { return ["ok": false, "reason": "bad-report"] }
        // A snooze the rule's strictness does not offer is refused here, not trusted from the page.
        if report.kind == .snooze, let id = report.rule {
            let book = loadBook(defaults)
            guard let rule = book.rules.first(where: { $0.id == id }),
                  SnoozePolicy.delayBeforeSnooze(strictness: rule.strictness,
                                                 snoozesToday: book.day.snoozesToday[id] ?? 0) != nil
            else { return ["ok": false, "reason": "not-offered"] }
        }
        append(report, to: defaults)
        return ["ok": true]
    }
}

extension RuleBook {
    /// Applies the browser's reports. Called by the app, which owns the book.
    public mutating func drain(_ inbox: [DistractionBridge.Report], calendar: Calendar) {
        for report in inbox {
            switch report.kind {
            case .open:
                guard let id = report.rule, let rule = rules.first(where: { $0.id == id }) else { continue }
                day = DistractionEngine.recordingOpen(day, rule: rule, at: report.from)
                pausesToday += 1
            case .snooze:
                guard let id = report.rule, rules.contains(where: { $0.id == id }) else { continue }
                day = SnoozePolicy.granting(day, rule: id, at: report.from)
            case .usage:
                guard let host = report.host else { continue }
                ledger.record(subject: "site:" + host, from: report.from, to: report.to, calendar: calendar)
            case .walkAway:
                // Counted on the day it happened; a report from before midnight
                // that the app drains after it is yesterday's and is dropped.
                guard UsageLedger.dayKey(report.from, calendar: calendar) == dayKey else { continue }
                recordWalkAway(subject: report.host.map { "site:" + $0 })
            case .answer:
                guard UsageLedger.dayKey(report.from, calendar: calendar) == dayKey,
                      let id = report.rule, rules.contains(where: { $0.id == id }), let answer = report.answer
                else { continue }
                recordAnswer(answer, rule: id)
            case .addRule:
                // Stricter only: a new enabled rule, unless one of the same kind
                // already reaches the host. Nothing existing is touched.
                guard let host = report.host.flatMap(RuleTarget.normalizedSite), let kind = report.ruleKind,
                      let rule = DistractionBridge.quickRule(kind, host: host),
                      !DistractionBridge.rules(covering: host, in: self)
                        .contains(where: { DistractionBridge.kind(of: $0, host: host) == kind.rawValue })
                else { continue }
                _ = propose(rule, replacing: nil, lockUntil: nil, at: report.from, calendar: calendar)
            }
        }
    }
}

/// The app's own address, `unrot://` (and `hisn://` for the Hisn edition):
/// the few things the browser extension may ask the app to do in front of the
/// person. Parsed here, where the app and the bridge both see it, so the
/// bridge only ever builds an address the app accepts.
///
/// Every action is fixed. None takes text, a page or a rule, and none loosens
/// anything: Focus only tightens, and the emergency pass only opens the app's
/// own confirmation.
public enum AppLink: Equatable, Sendable {
    /// Bring the window forward, on its first page.
    case open
    /// Start Focus for this many minutes, the way the menu bar's Focus does.
    case focus(minutes: Int)
    /// The breathing window.
    case breathe
    /// Limits and Focus: the distraction rules.
    case rules
    /// The emergency pass, with the app's own confirmation.
    case pass

    public static let schemes: Set<String> = ["unrot", "hisn"]
    /// The same range as the Start Focus shortcut.
    public static let focusMinutes = 5...240

    /// What an address asks for. Nil for an address that is not the app's;
    /// `.open` for one that is but asks for something unknown or with a bad value.
    public static func parse(_ url: URL) -> AppLink? {
        guard let scheme = url.scheme?.lowercased(), schemes.contains(scheme) else { return nil }
        // `unrot://focus?minutes=25` has the action as its host; `unrot:focus` as its path.
        let action = (url.host ?? url.path).lowercased().trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        switch action {
        case "focus":
            let values = items.filter { $0.name == "minutes" }
            if values.isEmpty { return .focus(minutes: 25) }
            guard values.count == 1, let text = values[0].value, text.count <= 3,
                  text.allSatisfy(\.isASCII), let minutes = Int(text), focusMinutes.contains(minutes)
            else { return .open }
            return .focus(minutes: minutes)
        case "breathe": return .breathe
        case "rules": return .rules
        case "pass": return .pass
        default: return .open
        }
    }

    /// The bridge's `{"op":"open","what":…}`: nil for anything it must not send.
    public static func from(message: [String: Any]) -> AppLink? {
        switch message["what"] as? String {
        case "app": return .open
        case "breathe": return .breathe
        case "rules": return .rules
        case "pass": return .pass
        case "focus":
            guard let number = message["minutes"] as? NSNumber, CFGetTypeID(number) == CFNumberGetTypeID(),
                  let minutes = Int(exactly: number.doubleValue), focusMinutes.contains(minutes) else { return nil }
            return .focus(minutes: minutes)
        default: return nil
        }
    }

    public func url(scheme: String = "unrot") -> URL {
        let base = (Self.schemes.contains(scheme) ? scheme : "unrot") + "://"
        switch self {
        case .open: return URL(string: base + "open")!
        case let .focus(minutes): return URL(string: base + "focus?minutes=\(minutes)")!
        case .breathe: return URL(string: base + "breathe")!
        case .rules: return URL(string: base + "rules")!
        case .pass: return URL(string: base + "pass")!
        }
    }

    /// Focus is started without taking the person away from the page; the
    /// others are things to look at, so the app comes forward.
    public var inBackground: Bool {
        if case .focus = self { return true }
        return false
    }
}
