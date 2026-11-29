import SwiftUI

/// Unlure Safari: a small home for the Unrot Safari extension, signed with a free
/// Personal Team. No Family Controls, DNS or App Group, so it cannot lock itself
/// against deletion; it shows the Screen Time steps that do.
@main
struct UnrotSafariApp: App {
    var body: some Scene {
        WindowGroup { UnrotSafariHome().preferredColorScheme(.dark) }
    }
}

private enum Onyx {
    static let ground = Color(red: 0.055, green: 0.055, blue: 0.06)
    static let card = Color(red: 0.11, green: 0.11, blue: 0.12)
    static let line = Color.white.opacity(0.08)
    static let gold = Color(red: 0.86, green: 0.70, blue: 0.40)
    static let soft = Color.white.opacity(0.62)
}

struct UnrotSafariHome: View {
    @State private var page = 0
    @State private var breathe = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 22) {
                hero
                Picker("", selection: $page) {
                    Text("Turn on").tag(0)
                    Text("Lock it").tag(1)
                }
                .pickerStyle(.segmented)
                if page == 0 { turnOn } else { lockIt }
                Text("This build is signed on your Mac and stops opening after seven days. Plug the phone in and reinstall to renew it; your settings stay.")
                    .font(.footnote).foregroundStyle(Onyx.soft.opacity(0.8))
            }
            .padding(.horizontal, 20).padding(.vertical, 28)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
        .background(Onyx.ground.ignoresSafeArea())
    }

    private var hero: some View {
        VStack(spacing: 10) {
            Image("glass_sprout").resizable().scaledToFit()
                .frame(height: 190)
                .scaleEffect(breathe ? 1.03 : 0.98)
                .animation(.easeInOut(duration: 4).repeatForever(autoreverses: true), value: breathe)
                .onAppear { breathe = true }
                .accessibilityHidden(true)
            Text("Unlure for Safari").font(.system(.largeTitle, design: .serif).weight(.semibold))
            Text("Covers adult pages and pictures, and puts a calm pause before the sites that pull you in.")
                .font(.callout).foregroundStyle(Onyx.soft).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
    }

    private var turnOn: some View {
        Steps(title: "Turn it on in Safari", steps: [
            "Open Settings, then Apps, then Safari, then Extensions.",
            "Tap Unlure and switch Allow Extension on.",
            "Under Permissions, set All Websites to Allow. Without this it cannot check pages.",
            "Turn on Allow in Private Browsing too, or private tabs get around it.",
            "Open any site in Safari. Tap the page-menu button left of the address and choose Unlure to set limits, Focus and pauses.",
        ])
    }

    private var lockIt: some View {
        VStack(alignment: .leading, spacing: 16) {
            Steps(title: "Stop it being deleted", steps: [
                "Open Settings, then Screen Time. Turn it on if it is off.",
                "Tap Lock Screen Time Settings and make a passcode. Best: let someone you trust type it, so you do not know it.",
                "Tap Content & Privacy Restrictions and switch it on.",
                "Tap App Store Purchases, then Deleting Apps, and choose Don't Allow.",
                "Back in Content & Privacy Restrictions, open Safari Extensions if it is listed and choose Don't Allow Changes.",
            ])
            Steps(title: "Close the side doors", steps: [
                "Content & Privacy Restrictions, then App Store Purchases, then Installing Apps: Don't Allow. New browsers cannot get in.",
                "Content & Privacy Restrictions, then App Store, Media, Web & Games, then Web Content: Limit Adult Websites. Apple's own filter, a second wall.",
            ])
        }
    }
}

private struct Steps: View {
    let title: String
    let steps: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(title).font(.headline).foregroundStyle(Onyx.gold)
            ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text("\(index + 1)").font(.subheadline.monospacedDigit().weight(.semibold))
                        .foregroundStyle(Onyx.ground)
                        .frame(width: 24, height: 24).background(Circle().fill(Onyx.gold))
                    Text(step).font(.body).fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Onyx.card))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Onyx.line))
    }
}
