import SwiftUI

/// The Islamic edition's face on iPhone: the first run from the approved prototype, then the prototype's
/// five tabs (Home, Progress, Help, Library, Tools). Tools holds the protection screens unchanged.
struct HisnIslamicRoot: View {
    @ObservedObject var protection: ProtectionController
    @Binding var language: String
    @AppStorage("hisn.onboard.done") private var onboarded = false
    @AppStorage("hisn.look") private var lookKey = "fajr"
    /// "Follows the day": on unless the person picked a look (HisnLivingSky.swift).
    @AppStorage("hisn.look.auto") private var auto = true
    @State private var phase: HisnSkyPhase? = nil
    private let clock = Timer.publish(every: 30, on: .main, in: .common).autoconnect()

    var body: some View {
        let look = auto ? (phase ?? HisnSky.phase()).look : HisnLook.named(lookKey)
        Group {
            if onboarded {
                HisnShell(protection: protection, language: $language)
            } else {
                HisnOnboardingView(onDone: { onboarded = true }, protection: protection)
            }
        }
        .hisnEnvironment(look)
        .environment(\.hisnSkyPhase, auto ? (phase ?? HisnSky.phase()) : nil)
        .onAppear(perform: tickSky)
        .onReceive(clock) { _ in tickSky() }
        .onChange(of: auto) { _ in tickSky() }
        .onChange(of: lookKey) { _ in tickSky() }
    }

    /// Looks at the clock again; the look only changes when a prayer time passes.
    private func tickSky() {
        let p: HisnSkyPhase? = auto ? HisnSky.phase() : nil
        if p != phase { phase = p }
        // The shared protection screens (HisnTheme) read the look worn now.
        UserDefaults.standard.set(auto ? (p ?? HisnSky.phase()).look.key : lookKey, forKey: "hisn.look.now")
    }
}
