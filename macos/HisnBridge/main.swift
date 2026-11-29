import Foundation

/// Native messaging host for the browser extension.
///
/// The browser extension cannot be trusted to hold the lock clock: its storage
/// lives in a profile directory the user can edit, and an extension can be
/// disabled. This process is the authority. The extension asks it for the lock
/// state on a heartbeat, and — importantly — treats *silence* as tampering and
/// tightens rather than relaxes. See `handleNativeLoss` in background.js.
///
/// Protocol (Chrome native messaging): each message is a little-endian UInt32
/// length followed by that many bytes of UTF-8 JSON, on stdin/stdout.

// MARK: - Wire format

/// Read exactly `count` bytes, or nil at end of input.
///
/// A pipe is free to hand back fewer bytes than asked for, so a single
/// `readData(ofLength:)` is not the same question as "read this many bytes".
/// Treating a short read as end-of-input exits the host mid-conversation, and
/// the extension — which reads silence as tampering — then fails closed to
/// strict. Loop until the request is satisfied.
func readExactly(_ count: Int) -> Data? {
    var buffer = Data()
    buffer.reserveCapacity(count)
    while buffer.count < count {
        let chunk = FileHandle.standardInput.readData(ofLength: count - buffer.count)
        if chunk.isEmpty { return nil }          // genuine EOF
        buffer.append(chunk)
    }
    return buffer
}

func readMessage() -> [String: Any]? {
    guard let header = readExactly(4) else { return nil }
    let lengthBytes = [UInt8](header)

    let length = UInt32(lengthBytes[0])
        | UInt32(lengthBytes[1]) << 8
        | UInt32(lengthBytes[2]) << 16
        | UInt32(lengthBytes[3]) << 24

    // Chrome caps incoming messages at 4MB; anything larger is malformed or
    // hostile, and allocating on an attacker-supplied length is how you get an
    // easy denial of service.
    guard length > 0, length <= 4 * 1024 * 1024 else { return nil }

    guard let body = readExactly(Int(length)) else { return nil }

    return try? JSONSerialization.jsonObject(with: body) as? [String: Any]
}

func writeMessage(_ object: [String: Any]) {
    guard let data = try? JSONSerialization.data(withJSONObject: object) else { return }
    var length = UInt32(data.count).littleEndian
    let header = Data(bytes: &length, count: 4)
    FileHandle.standardOutput.write(header)
    FileHandle.standardOutput.write(data)
}

// MARK: - Handlers

/// Resolved once: the browser that launched this process does not change.
let launchingBrowser = ExtensionPresence.launchingBrowser()
let launchingBrowserPID = ExtensionPresence.launchingBrowserPID()

/// The extension only ever *reads* state here.
///
/// There is deliberately no message that lets the browser shorten a lock,
/// disable the filter, or widen the allowlist. Anything that weakens protection
/// has to go through the app, where the guards live — an extension is far too
/// easy to talk to from a devtools console to be given that authority.
func handle(_ message: [String: Any]) -> [String: Any] {
    let defaults = UserDefaults(suiteName: LockStore.appGroup)

    switch message["type"] as? String {
    case "getLockState":
        // Record that the browser reached us. Nothing else in the system can
        // observe this: the extension heartbeats *into* this process, so
        // without a timestamp here the app has no way to distinguish "the
        // extension is running and polling" from "the extension was never
        // loaded" — and those look identical from the app's side while meaning
        // opposite things. The Overview reports it, because an extension that
        // never connected is a whole enforcement layer that is quietly absent.
        //
        // Recorded per browser as well, for `BrowserGuard`: during a lock the
        // app closes a browser whose extension has stopped checking in, and
        // "checking in from somewhere" cannot tell it which browser that is.
        // The extension also reports whether the browser lets it run in
        // private windows. Policy is stronger when it is installed, but this
        // is the only evidence available for an unpacked extension whose
        // "Allow in Incognito" toggle the person controls by hand.
        let incognitoAllowed = message["incognitoAllowed"] as? Bool
        // An extension that the browser only lets act on some sites ("On
        // click", "On specific sites") is enabled and still polls, but checks
        // nothing. Its heartbeat is not a check-in: it is recorded as limited
        // and the browser is treated like one with the extension switched off.
        // An older extension does not send the field and is counted as before.
        let siteAccessLimited = (message["siteAccess"] as? Bool) == false
        if siteAccessLimited {
            ExtensionPresence.recordLimited(browser: launchingBrowser, in: defaults)
        } else {
            ExtensionPresence.record(browser: launchingBrowser, processID: launchingBrowserPID,
                                     incognitoAllowed: incognitoAllowed, in: defaults)
        }
        // And to the filter, over the code-signed channel, where the browser
        // guard trusts it: a `defaults write` loop can fake the stamp above,
        // not this one.
        if !siteAccessLimited, FilterLink.shared.isConfigured, let browser = launchingBrowser {
            _ = FilterLink.shared.submit(.checkIn(browser: browser, processID: launchingBrowserPID), timeout: 0.5)
        }

        // The stricter of the app's own mirrors and the filter's root-owned
        // authority, when there is one (`PolicyMerge`). The mirrors are the
        // user's files: alone, a `defaults write` edits what the browser is
        // told. The authority alone would unlock the browser if the filter
        // lost its record. Together, neither can loosen the other.
        //
        // A short timeout: no filter is the normal state without the paid
        // entitlements, and a heartbeat must never hang on it.
        let local = PolicyView.local()
        var reply = BridgePolicy.reply(local: local,
                                      authority: FilterLink.shared.status(timeout: 0.5),
                                      requiresAuthority: FilterLink.shared.isConfigured,
                                      listVersion: defaults?.integer(forKey: "listVersion") ?? 0)
        // The app's language, for the extension's pages on Automatic. Not
        // policy: nothing here can loosen or tighten a thing.
        if let language = defaults?.string(forKey: "appLanguage"), ["ar", "en"].contains(language) {
            reply["appLanguage"] = language
        }
        return reply

    case "distraction":
        // Bringing the app forward: Focus, Breathe, the rules, the pass.
        if message["op"] as? String == "open" { return openApp(message) }
        // Unrot's limits, waits and Focus for pages: a decision for a URL, or a
        // report of what the person did. Read-only on the rules themselves.
        return DistractionBridge.handle(message, defaults: defaults, now: LockStore.trustedNow())

    case "ping":
        return ["ok": true, "at": Date().timeIntervalSince1970 * 1000]

    default:
        return ["ok": false, "reason": "unknown-message"]
    }
}

// MARK: - Opening the app

/// The app this bridge ships inside: `X.app/Contents/MacOS/HisnBridge`.
func enclosingApp() -> URL? {
    guard let executable = Bundle.main.executableURL?.resolvingSymlinksInPath() else { return nil }
    let app = executable.deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
    guard app.pathExtension == "app", Bundle(url: app)?.bundleIdentifier != nil else { return nil }
    return app
}

/// `{"op":"open","what":"app"|"focus"|"breathe"|"rules"|"pass","minutes":25}`.
///
/// A browser can open a custom address only behind its own "Open Unlure?"
/// prompt, and only from a page the person clicked in. The bridge instead asks
/// macOS to open one of `AppLink`'s fixed addresses with exactly this app
/// bundle (`open -a`), so no other app that claims `unrot://` can receive it.
/// Nothing from the message reaches the address but a whitelisted action and
/// a whole number of minutes in range: never a URL, a path or text.
func openApp(_ message: [String: Any]) -> [String: Any] {
    guard let link = AppLink.from(message: message) else { return ["ok": false, "reason": "bad-what"] }
    guard let app = enclosingApp() else { return ["ok": false, "reason": "no-app"] }
    let edition = Bundle(url: app)?.object(forInfoDictionaryKey: "HisnEdition") as? String
    let url = link.url(scheme: edition == "hisn" ? "hisn" : "unrot")
    let process = Process()
    process.executableURL = URL(fileURLWithPath: "/usr/bin/open")
    process.arguments = (link.inBackground ? ["-g"] : []) + ["-a", app.path, url.absoluteString]
    process.standardInput = FileHandle.nullDevice
    process.standardOutput = FileHandle.nullDevice     // stdout is the extension's channel
    process.standardError = FileHandle.nullDevice
    do { try process.run() } catch { return ["ok": false, "reason": "not-opened"] }
    // `open` hands the address to Launch Services and exits; a cold launch of
    // the app can take a moment, which the reply need not wait for.
    let deadline = Date().addingTimeInterval(3)
    while process.isRunning && Date() < deadline { usleep(20_000) }
    if process.isRunning { return ["ok": true, "opened": true] }
    return process.terminationStatus == 0 ? ["ok": true, "opened": true] : ["ok": false, "reason": "not-opened"]
}

// MARK: - Loop

while let message = readMessage() {
    writeMessage(handle(message))
}
