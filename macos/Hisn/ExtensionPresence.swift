import Foundation
#if canImport(AppKit)
import AppKit
#endif

/// When the browser extension last checked in — overall, per bundle, and per
/// native-host parent process. A check-in is not proof of every browser profile.
///
/// The bridge is the only process that can observe this: the extension polls
/// *into* it every thirty seconds, so a timestamp written here is the whole of the
/// evidence that the extension is alive. The overall stamp has always existed
/// (the Overview's "Browser extension" row reads it). The per-browser stamps
/// remain for legacy status readers. `BrowserGuard` requires exact-process
/// stamps so another connected Helium or Chrome process cannot lend its proof.
///
/// One key per identity rather than one dictionary, because two browsers'
/// bridges run as separate processes and would otherwise race a
/// read-modify-write of the same value.
public enum ExtensionPresence {

    public static let anyBrowserKey = "extensionLastSeen"

    public static func key(forBrowser bundleID: String) -> String {
        "extensionSeen.\(bundleID)"
    }

    public static func key(forBrowser bundleID: String, processID: Int32) -> String? {
        BrowserCheckInIdentity.key(browser: bundleID, processID: processID).map { "extensionSeen.\($0)" }
    }

    /// The extension's own answer to "may I run in private windows?" — the
    /// one piece of evidence the Mac app cannot read from policy alone. It is
    /// recorded alongside the heartbeat so a policy change in the browser is
    /// followed within the same thirty-second check-in.
    public static func incognitoKey(forBrowser bundleID: String) -> String {
        "extensionIncognito.\(bundleID)"
    }

    public static func incognitoKey(forBrowser bundleID: String, processID: Int32) -> String? {
        BrowserCheckInIdentity.key(browser: bundleID, processID: processID)
            .map { "extensionIncognito.\($0)" }
    }

    /// When THIS process's extension last answered the incognito question.
    /// The answer itself carries no time, so without this stamp a value left
    /// by an earlier process with the same PID, or by heartbeats that stopped
    /// carrying the field, would look current. The browser guard requires a
    /// fresh stamp from after the process launched; anything else is "no
    /// answer", never "allowed".
    public static func incognitoSeenKey(forBrowser bundleID: String, processID: Int32) -> String? {
        BrowserCheckInIdentity.key(browser: bundleID, processID: processID)
            .map { "extensionIncognitoSeen.\($0)" }
    }

    public static let incognitoFreshFor: TimeInterval = 90

    /// When an extension last said "I am running, but this browser only lets
    /// me act on some sites". Chrome's site-access setting ("On click", "On
    /// specific sites") leaves the extension enabled and its heartbeat alive
    /// while taking away every page it could check. Such a heartbeat is
    /// recorded here and nowhere else: it must never count as a check-in.
    public static let limitedKey = "extensionLimitedSeen"

    public static func limitedKey(forBrowser bundleID: String) -> String {
        "extensionLimited.\(bundleID)"
    }

    /// A heartbeat from an extension without access to every site. The
    /// check-in stamps are deliberately left alone, so the browser guard and
    /// the Shield see this browser exactly as they see one whose extension
    /// was switched off.
    public static func recordLimited(browser bundleID: String?, at now: Date = Date(),
                                     in defaults: UserDefaults?) {
        defaults?.set(now, forKey: limitedKey)
        if let bundleID, !bundleID.isEmpty {
            defaults?.set(now, forKey: limitedKey(forBrowser: bundleID))
        }
    }

    /// Whether the newest word from any extension is "limited", and still fresh.
    public static func siteAccessLimited(lastSeen: Date?, limitedSeen: Date?, now: Date) -> Bool {
        guard let limitedSeen else { return false }
        let age = now.timeIntervalSince(limitedSeen)
        guard age >= -60, age < incognitoFreshFor else { return false }
        if let lastSeen, lastSeen > limitedSeen { return false }
        return true
    }

    /// Called by the bridge on every heartbeat. `incognitoAllowed` is absent
    /// from older extensions and is left untouched in that case rather than
    /// being silently treated as "not allowed".
    public static func record(browser bundleID: String?, processID: Int32? = nil, at now: Date = Date(),
                              incognitoAllowed: Bool? = nil, in defaults: UserDefaults?) {
        defaults?.set(now, forKey: anyBrowserKey)
        if let bundleID, !bundleID.isEmpty {
            defaults?.set(now, forKey: key(forBrowser: bundleID))
            if let processID, let processKey = key(forBrowser: bundleID, processID: processID) {
                defaults?.set(now, forKey: processKey)
            }
            if let incognitoAllowed {
                defaults?.set(incognitoAllowed, forKey: incognitoKey(forBrowser: bundleID))
                if let processID, let processKey = incognitoKey(forBrowser: bundleID, processID: processID) {
                    defaults?.set(incognitoAllowed, forKey: processKey)
                    if let seenKey = incognitoSeenKey(forBrowser: bundleID, processID: processID) {
                        defaults?.set(now, forKey: seenKey)
                    }
                }
            }
        }
    }

    /// Per-process records of browser processes that have ended. One set of
    /// keys is written per browser launch and nothing else removes them, so
    /// they grew without end (260 on one Mac after a few weeks). A record whose
    /// process is gone is no evidence about anything running, so dropping it
    /// changes no decision; a reused PID is already refused by the guard's
    /// "fresh and after launch" rule. Returns how many keys were removed.
    static let processKeyPrefixes = ["extensionSeen.process:", "extensionIncognito.process:",
                                     "extensionIncognitoSeen.process:"]

    @discardableResult
    public static func pruneEndedProcesses(in defaults: UserDefaults?,
                                           isRunning: (Int32) -> Bool = processIsRunning) -> Int {
        guard let defaults else { return 0 }
        var removed = 0
        for key in defaults.dictionaryRepresentation().keys {
            guard let prefix = processKeyPrefixes.first(where: { key.hasPrefix($0) }) else { continue }
            let rest = key.dropFirst(prefix.count)
            guard let pidText = rest.split(separator: ":", maxSplits: 1).first,
                  let pid = Int32(pidText), pid > 0 else { continue }
            if !isRunning(pid) {
                defaults.removeObject(forKey: key)
                removed += 1
            }
        }
        return removed
    }

    /// Whether a process with this ID exists (EPERM means it does, owned by someone else).
    public static func processIsRunning(_ pid: Int32) -> Bool {
        kill(pid, 0) == 0 || errno == EPERM
    }

    public static func lastSeen(browser bundleID: String,
                                in defaults: UserDefaults?) -> Date? {
        defaults?.object(forKey: key(forBrowser: bundleID)) as? Date
    }

    /// No bundle fallback: another Helium process is not this process's proof.
    public static func lastSeen(browser bundleID: String, processID: Int32,
                                in defaults: UserDefaults?) -> Date? {
        guard let processKey = key(forBrowser: bundleID, processID: processID) else { return nil }
        return defaults?.object(forKey: processKey) as? Date
    }

    /// The browser's most recent incognito answer, only while its heartbeat is
    /// fresh. A stale value is not evidence about the current browser session.
    public static func incognitoAllowed(browser bundleID: String, in defaults: UserDefaults?,
                                        now: Date = Date()) -> Bool? {
        guard let defaults,
              let seen = lastSeen(browser: bundleID, in: defaults) else { return nil }
        let age = now.timeIntervalSince(seen)
        // The bridge target compiles this file but not BrowserGuardPolicy;
        // keep the skew bound local and the same sixty seconds.
        guard age >= -60,
              age < incognitoFreshFor,
              let value = defaults.object(forKey: incognitoKey(forBrowser: bundleID)) as? Bool
        else { return nil }
        return value
    }

    /// This process's own incognito answer and when it was given. Nil when
    /// the process never answered (an older extension, or a bridge from
    /// before the stamp existed) — the caller must not read that as allowed.
    public static func incognitoAnswer(browser bundleID: String, processID: Int32,
                                       in defaults: UserDefaults?) -> (allowed: Bool, at: Date)? {
        guard let defaults,
              let valueKey = incognitoKey(forBrowser: bundleID, processID: processID),
              let seenKey = incognitoSeenKey(forBrowser: bundleID, processID: processID),
              let value = defaults.object(forKey: valueKey) as? Bool,
              let at = defaults.object(forKey: seenKey) as? Date else { return nil }
        return (value, at)
    }

    public static func launchingBrowserPID() -> Int32? {
        let parent = getppid()
        return parent > 1 ? parent : nil
    }

    /// The bundle identifier of the app containing `executablePath` — the
    /// OUTERMOST `.app`, because a browser's helper processes live in `.app`
    /// bundles nested inside the browser's own.
    public static func bundleIdentifier(containing executablePath: String) -> String? {
        guard let range = executablePath.range(of: ".app/") else { return nil }
        let appPath = String(executablePath[..<range.lowerBound]) + ".app"
        return Bundle(path: appPath)?.bundleIdentifier
    }

    /// The browser that launched this process: native-messaging hosts are
    /// started by the browser's main process, so it is our parent.
    public static func launchingBrowser() -> String? {
        let parent = getppid()
        #if canImport(AppKit)
        if let id = NSRunningApplication(processIdentifier: parent)?.bundleIdentifier {
            return id
        }
        #endif
        var buffer = [CChar](repeating: 0, count: 4 * Int(MAXPATHLEN))
        guard proc_pidpath(parent, &buffer, UInt32(buffer.count)) > 0 else { return nil }
        return bundleIdentifier(containing: String(cString: buffer))
    }
}
