import CryptoKit
import Foundation
import Security

/// "Lock your phone": Unlure for Mac makes an Android phone keep Unlure, over USB, and holds
/// the only key that unlocks it. It also keeps an iPhone's Screen Time passcode away from the
/// person until a wait is over.
///
/// The phone half is `android/app/src/main/java/app/hisn/android/MacLockProvider.java` and
/// `MacLockStore.java`; the shared arithmetic is `android/core/.../MacLock.java`. The test
/// vector in `HisnTests/PhoneLockTests.swift` pins both sides.

// MARK: - The shared answer arithmetic

enum PhoneLockMath {
    static let alphabet = Array("0123456789ABCDEFGHJKMNPQRSTVWXYZ")
    static let answerLength = 10
    private static let context = "unlure-release-v1|"
    private static let recoveryContext = "unlure-recovery-v1"

    static func answer(secret: Data, request: String) -> String {
        let key = SymmetricKey(data: secret)
        let tag = HMAC<SHA256>.authenticationCode(for: Data((context + normalize(request)).utf8), using: key)
        return String(base32(Data(tag)).prefix(answerLength))
    }

    /// The lost-Mac recovery code. One way from the key, so it can't make answers: typed on the
    /// phone it only starts the same wait, which the phone counts itself.
    static func recoveryCode(secret: Data) -> String {
        let tag = HMAC<SHA256>.authenticationCode(for: Data(recoveryContext.utf8), using: SymmetricKey(data: secret))
        return String(base32(Data(tag)).prefix(16))
    }

    /// "ABCD-EFGH-JKMN-PQRS".
    static func groupFours(_ code: String) -> String {
        let plain = Array(normalize(code))
        return stride(from: 0, to: plain.count, by: 4)
            .map { String(plain[$0..<min(plain.count, $0 + 4)]) }
            .joined(separator: "-")
    }

    static func fingerprint(_ secret: Data) -> String {
        String(base32(Data(SHA256.hash(data: secret))).prefix(4))
    }

    /// Upper case, dashes and spaces dropped, O read as zero and I or L as one.
    static func normalize(_ code: String) -> String {
        var out = ""
        for raw in code.uppercased() {
            var c = raw
            if c == "O" { c = "0" } else if c == "I" || c == "L" { c = "1" }
            if alphabet.contains(c) { out.append(c) }
        }
        return out
    }

    static func group(_ code: String) -> String {
        let plain = normalize(code)
        guard plain.count > 4 else { return plain }
        let half = (plain.count + 1) / 2
        return String(plain.prefix(half)) + "-" + String(plain.dropFirst(half))
    }

    static func base32(_ data: Data) -> String {
        var out = ""
        var buffer = 0, bits = 0
        for byte in data {
            buffer = (buffer << 8 | Int(byte)) & 0xFFFF
            bits += 8
            while bits >= 5 {
                out.append(alphabet[(buffer >> (bits - 5)) & 31])
                bits -= 5
            }
        }
        if bits > 0 { out.append(alphabet[(buffer << (5 - bits)) & 31]) }
        return out
    }

    static func hex(_ data: Data) -> String { data.map { String(format: "%02x", $0) }.joined() }

    static func data(hex: String) -> Data? {
        guard hex.count % 2 == 0 else { return nil }
        var out = Data()
        var index = hex.startIndex
        while index < hex.endIndex {
            let next = hex.index(index, offsetBy: 2)
            guard let byte = UInt8(hex[index..<next], radix: 16) else { return nil }
            out.append(byte)
            index = next
        }
        return out
    }

    static func randomBytes(_ count: Int) -> Data {
        var bytes = [UInt8](repeating: 0, count: count)
        let status = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        precondition(status == errSecSuccess, "no system randomness")
        return Data(bytes)
    }

    /// Four digits for Screen Time, never an easy pattern.
    static func screenTimePasscode() -> String {
        while true {
            let n = Int(randomBytes(2).withUnsafeBytes { $0.load(as: UInt16.self) }) % 10000
            let code = String(format: "%04d", n)
            let d = code.compactMap { $0.wholeNumberValue }
            let same = Set(d).count == 1
            let up = zip(d, d.dropFirst()).allSatisfy { $1 == $0 + 1 }
            let down = zip(d, d.dropFirst()).allSatisfy { $1 == $0 - 1 }
            let pairs = d[0] == d[2] && d[1] == d[3]
            let years = (1900...2029).contains(n)
            if !(same || up || down || pairs || years) { return code }
        }
    }
}

// MARK: - What the Mac keeps

struct LockedDevice: Codable, Identifiable, Equatable {
    enum Kind: String, Codable { case android, iphone }
    var id: String
    var kind: Kind
    var name: String
    /// Android: the 32-byte secret, hex. iPhone: the Screen Time passcode.
    var secret: String
    var lockedAt: Date
    var waitHours: Int
    /// The request the person typed (Android) or "reveal" (iPhone), and when, by trusted time.
    var pendingRequest: String?
    var requestedAt: Date?
}

/// The list lives in the login Keychain as one item. On a Mac where the daily account is a
/// standard user and someone else holds the admin account, nobody can change the wait.
enum LockedDeviceVault {
    private static let service = "app.unlure.phone-lock"
    private static let account = "devices"

    static func load() -> [LockedDevice] {
        var query = base()
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
              let data = item as? Data,
              let list = try? JSONDecoder().decode([LockedDevice].self, from: data) else { return [] }
        return list
    }

    @discardableResult
    static func save(_ list: [LockedDevice]) -> Bool {
        guard let data = try? JSONEncoder().encode(list) else { return false }
        let update = [kSecValueData as String: data] as CFDictionary
        if SecItemUpdate(base() as CFDictionary, update) == errSecSuccess { return true }
        var add = base()
        add[kSecValueData as String] = data
        add[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        return SecItemAdd(add as CFDictionary, nil) == errSecSuccess
    }

    private static func base() -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: account]
    }
}

// MARK: - Time the person cannot move

/// The wait is counted by the time web servers report, not this Mac's clock, so moving the
/// Mac's date does not end it. Offline, no answer is given.
enum TrustedTime {
    static func now() async -> Date? {
        let hosts = ["https://www.apple.com", "https://www.google.com", "https://www.cloudflare.com"]
        var dates: [Date] = []
        for host in hosts {
            guard let url = URL(string: host) else { continue }
            var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 8)
            request.httpMethod = "HEAD"
            guard let (_, response) = try? await URLSession.shared.data(for: request),
                  let header = (response as? HTTPURLResponse)?.value(forHTTPHeaderField: "Date"),
                  let date = parse(header) else { continue }
            dates.append(date)
            if dates.count == 2 { break }
        }
        return dates.max()
    }

    static func parse(_ header: String) -> Date? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(identifier: "GMT")
        formatter.dateFormat = "EEE, dd MMM yyyy HH:mm:ss zzz"
        return formatter.date(from: header)
    }
}

// MARK: - adb

struct Adb {
    let path: String

    static func find() -> Adb? {
        let home = FileManager.default.homeDirectoryForCurrentUser.path
        let candidates = [
            Bundle.main.path(forResource: "adb", ofType: nil),
            home + "/Library/Android/sdk/platform-tools/adb",
            "/opt/homebrew/bin/adb", "/usr/local/bin/adb",
            home + "/platform-tools/adb", home + "/Downloads/platform-tools/adb",
        ].compactMap { $0 }
        return candidates.first { FileManager.default.isExecutableFile(atPath: $0) }.map(Adb.init)
    }

    /// Runs adb and returns its output; nil when it could not run or timed out.
    func run(_ args: [String], timeout: TimeInterval = 60) -> (status: Int32, output: String)? {
        let process = Process()
        process.executableURL = URL(fileURLWithPath: path)
        process.arguments = args
        let pipe = Pipe()
        process.standardOutput = pipe
        process.standardError = pipe
        do { try process.run() } catch { return nil }
        let deadline = Date().addingTimeInterval(timeout)
        while process.isRunning && Date() < deadline { Thread.sleep(forTimeInterval: 0.05) }
        if process.isRunning { process.terminate(); return nil }
        let data = pipe.fileHandleForReading.readDataToEndOfFile()
        return (process.terminationStatus, String(decoding: data, as: UTF8.self))
    }
}

struct AndroidPhone: Identifiable, Equatable {
    var id: String { serial }
    let serial: String
    let state: String
    let model: String
}

/// What the Mac found on the phone before locking it.
struct PhoneFacts: Equatable {
    var unlureInstalled = false
    var accounts: [String] = []
    var users = 1
    var otherOwner: String?
    var alreadyOwner = false
    var sdk = 0
    var maker = ""

    var problems: [String] {
        var out: [String] = []
        if !unlureInstalled { out.append(String(localized: "Install Unlure on the phone and finish its setup.")) }
        if !accounts.isEmpty {
            out.append(String(localized: "Sign out of every account in Settings → Accounts: \(accounts.joined(separator: ", ")). You sign back in after locking."))
        }
        if users > 1 {
            out.append(maker.lowercased().contains("samsung")
                ? String(localized: "Delete Secure Folder and any other user or work profile. Back up what is inside first.")
                : String(localized: "Remove other users, guest and work profiles in Settings → System → Users."))
        }
        if let otherOwner { out.append(String(localized: "Another app manages this phone (\(otherOwner)). Unlure cannot lock it.")) }
        if sdk > 0 && sdk < 26 { out.append(String(localized: "This Android version is too old.")) }
        return out
    }
}

enum AndroidLockCommands {
    static let package = "app.unlureAddiction.android"
    static let admin = package + "/app.hisn.android.CommitmentAdminReceiver"
    static let uri = "content://\(package).maclock"

    static func devices(_ adb: Adb) -> [AndroidPhone] {
        guard let out = adb.run(["devices", "-l"], timeout: 15)?.output else { return [] }
        return out.split(separator: "\n").dropFirst().compactMap { line in
            let parts = line.split(separator: " ", omittingEmptySubsequences: true)
            guard parts.count >= 2 else { return nil }
            let model = parts.first { $0.hasPrefix("model:") }.map { String($0.dropFirst(6)).replacingOccurrences(of: "_", with: " ") }
            return AndroidPhone(serial: String(parts[0]), state: String(parts[1]), model: model ?? String(parts[0]))
        }
    }

    static func facts(_ adb: Adb, _ serial: String) -> PhoneFacts {
        func shell(_ command: String) -> String {
            adb.run(["-s", serial, "shell", command], timeout: 30)?.output ?? ""
        }
        var facts = PhoneFacts()
        facts.unlureInstalled = shell("pm path \(package)").contains("package:")
        facts.sdk = Int(shell("getprop ro.build.version.sdk").trimmingCharacters(in: .whitespacesAndNewlines)) ?? 0
        facts.maker = shell("getprop ro.product.manufacturer").trimmingCharacters(in: .whitespacesAndNewlines)
        facts.users = max(1, shell("pm list users").components(separatedBy: "UserInfo{").count - 1)
        facts.accounts = accountTypes(shell("dumpsys account"))
        let owners = shell("dpm list-owners")
        if owners.contains(package) { facts.alreadyOwner = true }
        else if owners.contains("Device Owner") || owners.contains("admin=") {
            facts.otherOwner = owners.split(separator: "\n").first { $0.contains("/") }.map(String.init)
        }
        return facts
    }

    /// Account kinds from `dumpsys account`, e.g. "com.google".
    static func accountTypes(_ dump: String) -> [String] {
        var types: [String] = []
        for line in dump.split(separator: "\n") where line.contains("Account {name=") {
            if let range = line.range(of: "type=") {
                let type = line[range.upperBound...].prefix { $0 != "}" && $0 != "," }
                if !types.contains(String(type)) { types.append(String(type)) }
            }
        }
        return types
    }

    static func setOwner(_ adb: Adb, _ serial: String) -> String? {
        guard let result = adb.run(["-s", serial, "shell", "dpm set-device-owner \(admin)"], timeout: 60) else {
            return String(localized: "The phone did not answer.")
        }
        if result.output.contains("Success") || result.output.contains("already") { return nil }
        return result.output.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// `content call` replies `Result: Bundle[{result=locked, json={...}}]`.
    static func call(_ adb: Adb, _ serial: String, method: String, extras: [String] = []) -> (result: String, json: [String: Any]) {
        let command = (["content call --uri", uri, "--method", method] + extras).joined(separator: " ")
        let output = adb.run(["-s", serial, "shell", command], timeout: 60)?.output ?? ""
        var result = "no-answer"
        if let r = output.range(of: "result=") {
            result = String(output[r.upperBound...].prefix { $0 != "," && $0 != "}" })
        }
        var json: [String: Any] = [:]
        if let start = output.range(of: "json={")?.upperBound {
            // The JSON object is balanced braces from "{"; the Bundle's own braces come after it.
            var depth = 1, end = start
            var index = start
            while index < output.endIndex && depth > 0 {
                if output[index] == "{" { depth += 1 } else if output[index] == "}" { depth -= 1 }
                end = index
                index = output.index(after: index)
            }
            if depth == 0, let data = ("{" + output[start..<end] + "}").data(using: .utf8),
               let parsed = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
                json = parsed
            }
        }
        return (result, json)
    }
}

// MARK: - The page's model

@MainActor
final class PhoneLockModel: ObservableObject {
    enum Step: Int, CaseIterable { case prepare, connect, check, lock, debugOff, done }

    @Published var adb: Adb? = Adb.find()
    @Published var phones: [AndroidPhone] = []
    @Published var selected: String?
    @Published var facts: PhoneFacts?
    @Published var step: Step = .prepare
    @Published var busy = false
    @Published var log: [String] = []
    @Published var waitHours = 24
    @Published var devices: [LockedDevice] = LockedDeviceVault.load()
    @Published var trustedNow: Date?
    @Published var iphonePasscode: String?
    /// Shown once right after locking, before the seal.
    @Published var newRecovery: String?

    var selectedPhone: AndroidPhone? { phones.first { $0.serial == selected } }

    func refreshAdb() { adb = Adb.find() }

    func scan() async {
        guard let adb else { return }
        busy = true
        let found = await Task.detached { AndroidLockCommands.devices(adb) }.value
        phones = found
        if selected == nil || !found.contains(where: { $0.serial == selected }) { selected = found.first?.serial }
        busy = false
    }

    func check() async {
        guard let adb, let phone = selectedPhone, phone.state == "device" else { return }
        busy = true
        facts = await Task.detached { AndroidLockCommands.facts(adb, phone.serial) }.value
        busy = false
    }

    /// Device owner, then the Mac's secret, then the readback. USB debugging stays on until
    /// the person checks the result and presses the last button.
    func lock() async {
        guard let adb, let phone = selectedPhone, let facts, facts.problems.isEmpty || facts.alreadyOwner else { return }
        busy = true
        defer { busy = false }
        log = []
        if !facts.alreadyOwner {
            log.append(String(localized: "Making Unlure the phone's manager…"))
            if let error = await Task.detached(operation: { AndroidLockCommands.setOwner(adb, phone.serial) }).value {
                log.append(String(localized: "Android said no: \(error)"))
                return
            }
        }
        let existing = devices.first { $0.id == phone.serial && $0.kind == .android }
        let secret = existing?.secret ?? PhoneLockMath.hex(PhoneLockMath.randomBytes(32))
        let wait = existing?.waitHours ?? waitHours
        // The Mac keeps the key BEFORE the phone gets it, and reads it back: a phone must never
        // hold a lock whose key this Mac failed to save.
        if existing == nil {
            var next = devices
            next.append(LockedDevice(id: phone.serial, kind: .android, name: phone.model, secret: secret,
                                     lockedAt: Date(), waitHours: wait))
            guard LockedDeviceVault.save(next),
                  LockedDeviceVault.load().contains(where: { $0.id == phone.serial && $0.secret == secret }) else {
                log.append(String(localized: "This Mac could not save the key, so the phone was not locked."))
                return
            }
            devices = next
        }
        let name = Host.current().localizedName?.filter { $0.isLetter || $0.isNumber } ?? "Mac"
        log.append(String(localized: "Handing the phone its lock…"))
        let reply = await Task.detached {
            AndroidLockCommands.call(adb, phone.serial, method: "lock",
                                     extras: ["--extra", "secret:s:\(secret)", "--extra", "name:s:\(name.isEmpty ? "Mac" : name)",
                                              "--extra", "wait:i:\(wait)"])
        }.value
        guard reply.result.hasPrefix("locked") else {
            log.append(String(localized: "The phone refused: \(reply.result)"))
            return
        }
        let expected = PhoneLockMath.data(hex: secret).map(PhoneLockMath.fingerprint) ?? ""
        guard reply.json["fingerprint"] as? String == expected else {
            log.append("✗ " + String(localized: "The phone holds a different key than this Mac. Do not seal it."))
            return
        }
        log.append("✓ " + String(localized: "Same key on both: \(expected)"))
        let owner = reply.json["deviceOwner"] as? Bool == true
        let blocked = reply.json["uninstallBlocked"] as? Bool == true
        log.append(owner ? "✓ " + String(localized: "Unlure manages the phone") : "✗ " + String(localized: "Unlure does not manage the phone"))
        log.append(blocked ? "✓ " + String(localized: "Android refuses to uninstall Unlure") : "✗ " + String(localized: "Uninstall is not blocked yet"))
        if let held = reply.json["restrictions"] as? [String] {
            log.append("✓ " + String(localized: "\(held.count) phone settings locked (Safe Mode, reset, users, VPN, date…)"))
        }
        if reply.result != "locked" { log.append(String(localized: "Partly: \(reply.result)")) }
        step = owner && blocked ? .debugOff : .lock
        if owner && blocked, let saved = devices.first(where: { $0.secret == secret }) {
            newRecovery = recoveryCode(for: saved)
        }
    }

    /// The lost-Mac recovery code of a locked Android phone.
    func recoveryCode(for device: LockedDevice) -> String? {
        guard device.kind == .android, let secret = PhoneLockMath.data(hex: device.secret) else { return nil }
        return PhoneLockMath.groupFours(PhoneLockMath.recoveryCode(secret: secret))
    }

    func turnDebuggingOff() async {
        guard let adb, let phone = selectedPhone else { return }
        busy = true
        let reply = await Task.detached { AndroidLockCommands.call(adb, phone.serial, method: "strict") }.value
        busy = false
        // Sealing closes USB debugging, so the reply may be cut off. Only call it sealed when the
        // phone said so, or when it is still plugged in but no longer lets adb in.
        var sealed = reply.result.hasPrefix("strict")
        if reply.result == "no-answer" {
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            let state = await Task.detached { AndroidLockCommands.devices(adb) }.value
                .first { $0.serial == phone.serial }?.state
            sealed = state == "offline" || state == "unauthorized"
            if state == nil {
                log.append(String(localized: "The phone is no longer connected. Plug it in again and check that USB debugging is gone."))
                return
            }
        }
        if sealed {
            log.append("✓ " + String(localized: "USB debugging is off and stays off. Unplug the phone."))
            step = .done
        } else {
            log.append(String(localized: "The phone refused: \(reply.result)"))
        }
    }

    // Unlocking

    func refreshTime() async { trustedNow = await TrustedTime.now() }

    /// Starts (or keeps) the wait for this request.
    func ask(_ device: LockedDevice, request: String) async {
        let code = device.kind == .android ? PhoneLockMath.normalize(request) : "reveal"
        guard device.kind == .iphone || code.count == 8 else { return }
        guard let now = await TrustedTime.now() else { trustedNow = nil; return }
        trustedNow = now
        guard let index = devices.firstIndex(of: device) else { return }
        if devices[index].pendingRequest != code {
            devices[index].pendingRequest = code
            devices[index].requestedAt = now
            LockedDeviceVault.save(devices)
        }
    }

    func remaining(_ device: LockedDevice) -> TimeInterval? {
        guard let start = device.requestedAt, let now = trustedNow else { return nil }
        return max(0, start.addingTimeInterval(TimeInterval(device.waitHours * 3600)).timeIntervalSince(now))
    }

    func answer(_ device: LockedDevice) -> String? {
        guard remaining(device) == 0, let request = device.pendingRequest else { return nil }
        if device.kind == .iphone { return device.secret }
        guard let secret = PhoneLockMath.data(hex: device.secret) else { return nil }
        return PhoneLockMath.group(PhoneLockMath.answer(secret: secret, request: request))
    }

    func forget(_ device: LockedDevice) {
        guard answer(device) != nil else { return }
        devices.removeAll { $0 == device }
        LockedDeviceVault.save(devices)
    }

    // iPhone

    func makeIphonePasscode() { iphonePasscode = PhoneLockMath.screenTimePasscode() }

    func sealIphonePasscode(name: String) {
        guard let code = iphonePasscode else { return }
        devices.append(LockedDevice(id: UUID().uuidString, kind: .iphone, name: name.isEmpty ? "iPhone" : name,
                                    secret: code, lockedAt: Date(), waitHours: waitHours))
        LockedDeviceVault.save(devices)
        iphonePasscode = nil
    }
}
