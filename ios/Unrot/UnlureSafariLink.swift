import Foundation

/// The link between the Unlure app and Unlure in Safari on the same iPhone or iPad.
///
/// Safari's extension asks its own native handler (`SafariWebExtensionHandler`, built into the
/// web extension) through `browser.runtime.sendNativeMessage`. The handler and the app share the
/// app group, so the answers come straight from what the app already keeps there; the handler
/// never opens the app and the app never reaches into Safari.
///
/// What crosses, and nothing more:
/// - app to Safari: Focus's end (Safari runs its own Focus until then), the lock's end, the
///   person's own reason, the day they started;
/// - Safari to app: when it last checked in, its version, whether it may read every website,
///   and how many times a day the person walked away from a pause in Safari (a count per day).
/// No host, address, title or page text is ever written here.
enum UnlureSafariLink {
    // Written by Safari's handler.
    static let seenKey = "unlure.safari.seenAt"
    static let versionKey = "unlure.safari.version"
    /// "all" when Safari lets Unlure read every website, "some" otherwise.
    static let accessKey = "unlure.safari.access"
    /// Day key ("2026-12-04", the browser's local day) -> walk-aways in Safari that day.
    static let walkedKey = "unlure.safari.walked"
    // Written by the app.
    /// When the lock ends (seconds since 1970), 0 when no lock runs.
    static let lockKey = "unlure.safari.lockUntil"
    /// Day key -> Safari walk-aways the tree has already been watered for.
    static let walkedTakenKey = "unlure.safari.walkedTaken"
    // The app's own keys the handler reads (UnrotStore.Key; kept literal here so the handler does
    // not compile the whole store. UnrotCoreTests checks they stay equal).
    static let focusKey = "unrot.focus.until"
    static let startedKey = "unrot.startedAt"
    static let answersKey = "unrot.answers"

    /// Checked in within this long: the extension is on and working.
    static let freshSeconds: TimeInterval = 24 * 3600
    /// At most this many days of Safari walk-aways are kept.
    static let keptDays = 14

    // MARK: The handler's side

    /// The reply to one message from Safari's extension (`op: "link"`, once a minute). Safari never
    /// asks about a page: it mirrors the app's Focus into its own rule book, which closes the same
    /// sites that pull as a Focus started in Safari. Anything else gets nil.
    static func answer(_ message: [String: Any], defaults: UserDefaults, now: Date = Date()) -> [String: Any]? {
        let focusUntil = focusEnd(defaults, now: now)
        switch message["op"] as? String {
        case "link":
            record(message, defaults: defaults, now: now)
            var reply: [String: Any] = ["ok": true, "focusUntil": ms(focusUntil), "lockUntil": ms(lockEnd(defaults, now: now))]
            // Whether Unlimited runs (UnlureBlockingLicense): Safari's time tools follow it;
            // its adult checks never do.
            reply["licensed"] = UnlureBlockingLicense.licensed(now: now, defaults: defaults)
            if let reason = reason(defaults) { reply["reason"] = reason }
            if let started = defaults.object(forKey: startedKey) as? Date, started <= now { reply["since"] = ms(started) }
            return reply
        default:
            return nil
        }
    }

    /// Focus's end, when the app's Focus runs now.
    static func focusEnd(_ defaults: UserDefaults, now: Date) -> Date? {
        let until = defaults.double(forKey: focusKey)
        return until > now.timeIntervalSince1970 ? Date(timeIntervalSince1970: until) : nil
    }

    static func lockEnd(_ defaults: UserDefaults, now: Date) -> Date? {
        let until = defaults.double(forKey: lockKey)
        return until > now.timeIntervalSince1970 ? Date(timeIntervalSince1970: until) : nil
    }

    /// The person's own reason from setup, one line, or nil.
    static func reason(_ defaults: UserDefaults) -> String? {
        guard let data = defaults.data(forKey: answersKey),
              let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let text = object["reason"] as? String else { return nil }
        let line = text.split(whereSeparator: \.isNewline).first.map(String.init)?
            .trimmingCharacters(in: .whitespaces) ?? ""
        return line.isEmpty ? nil : String(line.prefix(140))
    }

    /// Keeps what Safari said about itself: when, its version, its site access, its walk-aways.
    static func record(_ message: [String: Any], defaults: UserDefaults, now: Date) {
        defaults.set(now.timeIntervalSince1970, forKey: seenKey)
        if let version = message["version"] as? String, version.count <= 20 { defaults.set(version, forKey: versionKey) }
        if let access = message["access"] as? String, ["all", "some"].contains(access) { defaults.set(access, forKey: accessKey) }
        guard let day = message["day"] as? String, isDayKey(day),
              let walked = (message["walked"] as? NSNumber)?.intValue, (0...500).contains(walked) else { return }
        var days = defaults.dictionary(forKey: walkedKey) as? [String: Int] ?? [:]
        // Only ever up: a count Safari lost (a cleared book) never takes water back.
        days[day] = max(days[day] ?? 0, walked)
        for old in days.keys.sorted().dropLast(keptDays) { days[old] = nil }
        defaults.set(days, forKey: walkedKey)
    }

    // MARK: The app's side

    /// Publishes the lock's end for Safari (nil: no lock runs).
    static func publishLock(until: Date?, defaults: UserDefaults) {
        let value = until?.timeIntervalSince1970 ?? 0
        if defaults.double(forKey: lockKey) != value { defaults.set(value, forKey: lockKey) }
    }

    /// Safari walk-aways not yet counted for the tree, and marks them counted. At most `cap` at once.
    static func takeWalkAways(defaults: UserDefaults, cap: Int = 10) -> Int {
        let days = defaults.dictionary(forKey: walkedKey) as? [String: Int] ?? [:]
        var taken = defaults.dictionary(forKey: walkedTakenKey) as? [String: Int] ?? [:]
        var count = 0
        for (day, walked) in days where walked > (taken[day] ?? 0) {
            count += walked - (taken[day] ?? 0)
            taken[day] = walked
        }
        for old in taken.keys where days[old] == nil { taken[old] = nil }
        defaults.set(taken, forKey: walkedTakenKey)
        return min(count, cap)
    }

    /// When Safari's extension last checked in, if it ever did.
    static func seenAt(_ defaults: UserDefaults) -> Date? {
        let at = defaults.double(forKey: seenKey)
        return at > 0 ? Date(timeIntervalSince1970: at) : nil
    }

    /// Checked in recently enough to call it working.
    static func fresh(_ defaults: UserDefaults, now: Date = Date()) -> Bool {
        guard let seen = seenAt(defaults) else { return false }
        return now.timeIntervalSince(seen) < freshSeconds && seen.timeIntervalSince(now) < 300
    }

    /// Safari lets it read only some websites (it said so last time it checked in).
    static func limitedAccess(_ defaults: UserDefaults) -> Bool { defaults.string(forKey: accessKey) == "some" }

    // MARK: Helpers

    private static func ms(_ date: Date?) -> Double { date.map { ($0.timeIntervalSince1970 * 1000).rounded() } ?? 0 }

    static func isDayKey(_ text: String) -> Bool {
        text.count == 10 && text.range(of: #"^\d{4}-\d{2}-\d{2}$"#, options: .regularExpression) != nil
    }
}
