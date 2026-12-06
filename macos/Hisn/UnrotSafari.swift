import SafariServices
import SwiftUI

// MARK: - Unlure in Safari (design/unlure-mac-safari-2026-11-29)

/// The Safari web extension inside the app (`HisnSafariExtension`, staged by
/// `ios/prepare_web_extension.py --edition unrot` in the Unlure edition): adult words
/// and pictures covered on the page, a breath before feed sites, limits and Focus
/// kept inside Safari. Only the person can switch it on, in Safari's settings; the app
/// can read whether it is on and open that pane with Unlure selected.
@MainActor
final class UnrotSafariExtension: ObservableObject {
    static let shared = UnrotSafariExtension()
    /// Must match `SAFARI_BUNDLE_ID` in generate_xcodeproj.py.
    nonisolated static let identifier = "app.hisn.Hisn.HisnSafari"

    enum State: Equatable {
        /// Not asked yet, or Safari could not say (no Safari, an old build of it).
        case unknown, on, off
    }

    @Published private(set) var state: State = .unknown
    /// The last time Safari could not open its settings; shown once, then cleared.
    @Published var openError: String?

    var isOn: Bool { state == .on }

    /// Asks Safari. Cheap; called when the page or sheet appears and when the app comes back to the front.
    func refresh() {
        SFSafariExtensionManager.getStateOfSafariExtension(withIdentifier: Self.identifier) { found, error in
            let next: State = error != nil || found == nil ? .unknown : (found!.isEnabled ? .on : .off)
            Task { @MainActor in
                if self.state != next { self.state = next }
            }
        }
    }

    /// Safari's Extensions pane with Unlure selected: the one place its switch lives.
    func openSettings() {
        openError = nil
        SFSafariApplication.showPreferencesForExtension(withIdentifier: Self.identifier) { error in
            guard error != nil else { return }
            Task { @MainActor in
                self.openError = String(localized: "Safari did not open. Open Safari, then Settings, then Extensions, and tick Unlure.")
            }
        }
    }
}

/// The Shield page's row: Unlure's state in Safari, and the sheet behind it.
struct UnrotSafariRow: View {
    @ObservedObject var safari: UnrotSafariExtension
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            HoverSurface {
                HStack(spacing: 12) {
                    UnrotObject("\u{1F310}", size: 30).frame(width: 40, height: 40)
                        .opacity(safari.isOn ? 1 : 0.55)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Unlure in Safari").font(.system(size: 16, weight: .medium)).foregroundStyle(HnPalette.ink)
                        Text(safari.isOn ? "Words, pictures and a breath, in the page." : "Adult words and pictures covered, a breath before feed sites.")
                            .font(.system(size: 12.5)).foregroundStyle(HnPalette.muted)
                            .lineLimit(2).multilineTextAlignment(.leading)
                    }
                    Spacer(minLength: 8)
                    UnrotSafariPill(state: safari.state)
                    Image(systemName: "chevron.forward").font(.system(size: 11, weight: .semibold)).foregroundStyle(HnPalette.faint)
                }
                .padding(.horizontal, 16).padding(.vertical, 15)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("overview.safari")
        .accessibilityLabel(Text("Unlure in Safari") + Text(verbatim: ": ") + Text(UnrotSafariPill.label(safari.state)))
    }
}

struct UnrotSafariPill: View {
    let state: UnrotSafariExtension.State

    static func label(_ state: UnrotSafariExtension.State) -> LocalizedStringKey {
        switch state {
        case .on: return "On"
        case .off: return "Off in Safari"
        case .unknown: return "Not on yet"
        }
    }

    var body: some View {
        let on = state == .on
        HStack(spacing: 6) {
            if on { Circle().fill(HnPalette.calm).frame(width: 7, height: 7) }
            Text(Self.label(state)).font(.system(size: 12, weight: .medium))
                .foregroundStyle(on ? HnPalette.calm : HnPalette.ember)
        }
        .padding(.horizontal, 11).frame(height: 30)
        .background(Capsule().fill(on ? HnPalette.calmSoft : HnPalette.emberSoft))
        .fixedSize()
    }
}

/// "Add Unlure to Safari": what it does, three steps, one button straight to its switch.
/// Ticks itself when Safari reports it on.
struct UnrotSafariSheet: View {
    @ObservedObject var safari: UnrotSafariExtension
    let done: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 12) {
                UnrotObject("\u{1F310}", size: 40).frame(width: 44, height: 44).accessibilityHidden(true)
                UnrotSafariPill(state: safari.state)
                Spacer()
            }
            Text(safari.isOn ? "Unlure is in Safari" : "Add Unlure to Safari").font(.hnTitle())
                .foregroundStyle(HnPalette.ink)
            VStack(alignment: .leading, spacing: 10) {
                benefit("\u{1F32B}", "Adult words and pictures covered", "Checked on the page, on this Mac.")
                benefit("\u{1F32C}", "A breath before feed sites", "Limits, a pause and Focus, kept inside Safari.")
                benefit("\u{1F6E1}", "Nothing leaves Safari", "No address or page is sent anywhere.")
            }
            if safari.isOn {
                Text("Click Unlure's icon beside Safari's address for your day and its settings.")
                    .font(.hnBody()).foregroundStyle(HnPalette.ink).fixedSize(horizontal: false, vertical: true)
                    .padding(12).frame(maxWidth: .infinity, alignment: .leading)
                    .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(HnPalette.calmSoft))
            } else {
                VStack(alignment: .leading, spacing: 8) {
                    step(1, "Open Unlure's switch and tick Unlure.")
                    step(2, "Click Edit Websites, and set Other Websites to Allow.")
                    step(3, "Come back here. It ticks itself.")
                }
                .padding(12).frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(HnPalette.raised))
            }
            UnrotSafariSettingsDrawing()
            Text("If Safari asks on a site later, choose Always Allow on Every Website. Otherwise Unlure only sees the sites you allow.")
                .font(.hnCaption()).foregroundStyle(HnPalette.faint).fixedSize(horizontal: false, vertical: true)
            if let error = safari.openError {
                Text(verbatim: error).font(.hnCaption()).foregroundStyle(HnPalette.danger)
                    .fixedSize(horizontal: false, vertical: true)
            }
            HStack(spacing: 8) {
                Spacer()
                if safari.isOn {
                    Button("Open Safari's settings") { safari.openSettings() }
                    Button("Done", action: done).keyboardShortcut(.defaultAction)
                } else {
                    Button("Done", action: done).keyboardShortcut(.cancelAction)
                    Button("Open Unlure's switch") { safari.openSettings() }
                        .keyboardShortcut(.defaultAction)
                        .accessibilityIdentifier("safari.open")
                }
            }
        }
        .padding(22)
        .frame(width: 460)
        .background(HnPalette.canvas)
        .onAppear { safari.refresh() }
        .onReceive(NotificationCenter.default.publisher(for: NSApplication.didBecomeActiveNotification)) { _ in
            safari.refresh()
        }
    }

    private func benefit(_ emoji: String, _ title: LocalizedStringKey, _ body: LocalizedStringKey) -> some View {
        HStack(alignment: .top, spacing: 12) {
            UnrotObject(emoji, size: 28).frame(width: 32, height: 32).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(.hnHeadline()).foregroundStyle(HnPalette.ink)
                Text(body).font(.hnCaption()).foregroundStyle(HnPalette.muted).fixedSize(horizontal: false, vertical: true)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func step(_ n: Int, _ key: LocalizedStringKey) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text(verbatim: "\(n)").font(.system(size: 11, weight: .bold)).foregroundStyle(HnPalette.accentText)
                .frame(width: 20, height: 20)
                .overlay { Circle().strokeBorder(HnPalette.accent, lineWidth: 1.5) }
            Text(key).font(.hnBody()).foregroundStyle(HnPalette.ink).fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// A drawn copy of Safari's Extensions pane: the switch and the website setting that matter, in gold.
struct UnrotSafariSettingsDrawing: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 12) {
                Text("General").foregroundStyle(HnPalette.faint)
                Text("Tabs").foregroundStyle(HnPalette.faint)
                Text("Privacy").foregroundStyle(HnPalette.faint)
                Text("Extensions").foregroundStyle(HnPalette.ink)
            }
            .font(.system(size: 11))
            HnHairline()
            tick("Unlure")
            tick("Allow in Private Browsing")
            HStack(spacing: 6) {
                Text("Other Websites:").foregroundStyle(HnPalette.ink)
                Text("Allow").foregroundStyle(HnPalette.accentText)
                    .padding(.horizontal, 8).padding(.vertical, 1)
                    .overlay { RoundedRectangle(cornerRadius: 6, style: .continuous).strokeBorder(HnPalette.accent) }
            }
            .font(.hnCaption())
            .padding(.top, 2)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(HnPalette.card))
        .overlay { RoundedRectangle(cornerRadius: 9, style: .continuous).strokeBorder(HnPalette.line) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("In Safari's settings, Extensions: tick Unlure and Allow in Private Browsing, then set Other Websites to Allow."))
    }

    private func tick(_ key: LocalizedStringKey) -> some View {
        HStack(spacing: 8) {
            Image(systemName: "checkmark").font(.system(size: 9, weight: .heavy)).foregroundStyle(HnPalette.onAccent)
                .frame(width: 14, height: 14)
                .background(RoundedRectangle(cornerRadius: 4, style: .continuous).fill(HnPalette.accent))
            Text(key).font(.hnCaption()).foregroundStyle(HnPalette.ink)
        }
    }
}
