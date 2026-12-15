import AppKit
import SwiftUI
import XCTest
@testable import Hisn

/// Pictures of Settings → Lock your phone for review. Nothing here talks to a phone or the Keychain.
@MainActor
final class PhoneLockShots: XCTestCase {
    private let directory = URL(fileURLWithPath: "/tmp/hisn-mac-ui", isDirectory: true)

    private func shoot(_ model: PhoneLockModel, _ name: String) async throws {
        let width: CGFloat = 820
        let content = VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 10) {
                UnrotObject("\u{1F4F5}", size: 24)
                Text("Lock your phone").font(.hnDisplay()).foregroundStyle(HnPalette.ink)
            }
            PhoneLockSection(preview: model)
        }
        .padding(32)
        .frame(width: width, alignment: .topLeading)
        .background(HnPalette.canvas)
        .environment(\.locale, Locale(identifier: "en"))

        let sizer = NSHostingView(rootView: content)
        let height = max(600, sizer.fittingSize.height)
        let host = NSHostingView(rootView: content.frame(height: height, alignment: .top))
        let window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: width, height: height),
                              styleMask: [.titled], backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.appearance = NSAppearance(named: .darkAqua)
        window.contentView = host
        defer { window.close() }
        window.orderFront(nil)
        try await Task.sleep(nanoseconds: 500_000_000)
        host.layoutSubtreeIfNeeded()
        let rep = try XCTUnwrap(host.bitmapImageRepForCachingDisplay(in: host.bounds))
        host.cacheDisplay(in: host.bounds, to: rep)
        try XCTUnwrap(rep.representation(using: .png, properties: [:]))
            .write(to: directory.appendingPathComponent("phone-lock-\(name).png"))
    }

    func testLockYourPhonePictures() async throws {
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        MacEdition.override = .unrot
        defer { MacEdition.override = nil }

        // 1. First visit: no phone plugged in, nothing locked.
        let fresh = PhoneLockModel()
        fresh.devices = []
        fresh.phones = []
        try await shoot(fresh, "1-fresh")

        // 2. A Samsung plugged in, with two things still in the way.
        let plugged = PhoneLockModel()
        plugged.devices = []
        plugged.phones = [AndroidPhone(serial: "R5CX1234", state: "device", model: "Galaxy S24")]
        plugged.selected = "R5CX1234"
        var facts = PhoneFacts()
        facts.unlureInstalled = true
        facts.accounts = ["com.google"]
        facts.users = 2
        facts.sdk = 35
        facts.maker = "samsung"
        plugged.facts = facts
        plugged.step = .check
        plugged.log = ["✓ Found Galaxy S24", "✓ Unlure is installed"]
        try await shoot(plugged, "2-plugged")

        // 3. Two phones locked: one waiting, one ready to unlock.
        let locked = PhoneLockModel()
        locked.devices = []
        locked.phones = []
        let now = Date()
        locked.trustedNow = now
        locked.devices = [
            LockedDevice(id: "a", kind: .android, name: "Galaxy S24", secret: String(repeating: "0", count: 64),
                         lockedAt: now.addingTimeInterval(-9 * 86_400), waitHours: 72,
                         pendingRequest: "K7M2Q9XA", requestedAt: now.addingTimeInterval(-30 * 3600)),
            LockedDevice(id: "b", kind: .iphone, name: "iPhone 15", secret: "4826",
                         lockedAt: now.addingTimeInterval(-20 * 86_400), waitHours: 24,
                         pendingRequest: nil, requestedAt: nil),
        ]
        try await shoot(locked, "3-locked")

        // 4. Just locked: the recovery code, then the seal.
        let justLocked = PhoneLockModel()
        justLocked.devices = []
        justLocked.phones = [AndroidPhone(serial: "R5CX1234", state: "device", model: "Galaxy S24")]
        justLocked.selected = "R5CX1234"
        justLocked.step = .debugOff
        justLocked.newRecovery = "KSC4-JQ26-SPN6-5E6T"
        justLocked.log = ["✓ Same key on both: CC6W", "✓ Unlure manages the phone",
                          "✓ Android refuses to uninstall Unlure", "✓ 9 phone settings locked (Safe Mode, reset, users, VPN, date…)"]
        try await shoot(justLocked, "4-just-locked")
    }
}
