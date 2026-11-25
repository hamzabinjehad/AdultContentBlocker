import AppKit
import SwiftUI

/// Settings: Firm mode, and the honest way out.
///
/// One switch. On at any time; off only outside a lock, and then a day later
/// (`FirmModePolicy`). Below it, "Quit and remove": outside a lock with Firm
/// mode off, the app quits and Finder shows it, so it can go to the Trash.
/// Nothing is deleted — lists, settings and history stay on this Mac.
struct FirmModeSection: View {
    let isLocked: Bool
    let managed: ManagedMode
    @ObservedObject private var firm = FirmModeController.shared
    @State private var refusal: String?

    var body: some View {
        HnGroup(title: "Firm mode",
                subtitle: "The app keeps running. There is no Quit in its menu, a force-quit is undone within seconds, it opens at login, and the Dock icon shows only while the window is open. The menu bar item always opens it.") {
            HnGroupRow {
                VStack(alignment: .leading, spacing: 8) {
                    HnToggleRow(title: "Keep the app running",
                                isOn: Binding(get: { firm.isOn }, set: change))
                        .accessibilityIdentifier("firm.toggle")
                    status
                }
            }
            HnHairline(inset: 16)
            HnGroupRow { removal }
        }
        .onAppear { firm.reload() }
    }

    private func change(_ on: Bool) {
        refusal = nil
        if on { firm.turnOn(); return }
        switch firm.requestOff(locked: isLocked || EffectiveLock.isLocked, managed: managed.isManaged) {
        case .refusedLocked:
            refusal = String(localized: "A lock is running. Firm mode stays on until it ends.")
        case .refusedManaged:
            refusal = String(localized: "Managed by \(managed.displayName). Firm mode stays on while the organization manages this Mac.")
        case .on, .off, .waiting:
            break
        }
    }

    @ViewBuilder private var status: some View {
        if let refusal {
            HnNotice(title: nil, verbatim: refusal, systemImage: "lock.fill", level: .caution)
        }
        if firm.isOn {
            if let offAt = firm.offAt {
                HStack(alignment: .firstTextBaseline) {
                    Text("Firm mode turns off \(offAt.formatted(date: .abbreviated, time: .shortened)).")
                        .font(.hnCaption()).foregroundStyle(HnPalette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer()
                    HnButton(title: "Keep it on", kind: .text) { firm.keepOn() }
                }
            } else if isLocked {
                Text("A lock is running. Firm mode stays on until it ends.")
                    .font(.hnCaption()).foregroundStyle(HnPalette.muted)
            } else {
                Text("Turning it off waits a day, the same wait as a weaker daily lock.")
                    .font(.hnCaption()).foregroundStyle(HnPalette.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if firm.installedAgentCovers {
                Text("The login agent installed by the setup script already reopens the app, so the helper stands back.")
                    .font(.hnCaption()).foregroundStyle(HnPalette.muted)
                    .fixedSize(horizontal: false, vertical: true)
            } else if let explanation = firm.helper.explanation {
                if firm.helper == .needsApproval {
                    HnNotice(title: "Allow it in the background", verbatim: explanation,
                             systemImage: "exclamationmark.shield", level: .caution,
                             action: (title: "Open Login Items", action: { firm.openLoginItems() }))
                } else if firm.helper == .on {
                    Text(verbatim: explanation)
                        .font(.hnCaption()).foregroundStyle(HnPalette.muted)
                } else {
                    HnNotice(title: nil, verbatim: explanation, systemImage: "exclamationmark.triangle",
                             level: .caution)
                }
            }
        }
    }

    // MARK: Quit and remove

    private var removalBlocker: LocalizedStringKey? {
        if isLocked { return "Not during a lock." }
        if managed.isManaged { return "Not while the organization manages this Mac." }
        if firm.isOn { return "Turn off Firm mode first." }
        return nil
    }

    @ViewBuilder private var removal: some View {
        VStack(alignment: .leading, spacing: 7) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("Quit and remove")
                        .font(.system(size: 13, weight: .medium)).foregroundStyle(HnPalette.ink)
                    Text(removalBlocker ?? "The app quits and Finder shows it, ready to drag to the Trash. Nothing is deleted.")
                        .font(.hnCaption()).foregroundStyle(HnPalette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 8)
                HnButton(title: "Quit…", kind: .outline, compact: true) {
                    AppRemoval.confirmAndQuit(installedAgent: firm.installedAgentCovers)
                }
                .disabled(removalBlocker != nil)
                .accessibilityIdentifier("firm.remove")
            }
        }
    }
}

/// The one request that ends the app: outside a lock, with Firm mode off.
@MainActor
enum AppRemoval {
    static func confirmAndQuit(installedAgent: Bool) {
        guard !EffectiveLock.isLocked, !FirmModeController.shared.isOn,
              !ManagedMode.current().isManaged else { return }
        let alert = NSAlert()
        alert.messageText = String(localized: "Quit and remove?")
        var detail = String(localized: "Protection stops when the app quits. Finder then shows it; drag it to the Trash to remove it. Your lists, settings and history stay on this Mac — nothing is deleted.")
        if installedAgent {
            detail += "\n\n" + String(localized: "It was installed with the setup script, so it opens again at the next login until an administrator runs macos/install.sh --remove-agent.")
        }
        alert.informativeText = detail
        alert.addButton(withTitle: String(localized: "Quit and show in Finder"))
        alert.addButton(withTitle: String(localized: "Cancel"))
        guard alert.runModal() == .alertFirstButtonReturn else { return }
        // Firm mode is off, so this unregisters the helper if it is still there.
        FirmModeController.shared.syncHelper()
        NSWorkspace.shared.activateFileViewerSelecting([Bundle.main.bundleURL])
        AppDelegate.removalRequested = true
        NSApp.terminate(nil)
    }
}
