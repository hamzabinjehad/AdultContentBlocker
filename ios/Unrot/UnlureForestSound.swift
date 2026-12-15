import AVFoundation
import SwiftUI

/// Unlure's quiet forest under the whole app: one 52 s loop of a quiet spring woodland (Freesound
/// 160893 by ecfike, CC0), softened above 6 kHz, its ends crossfaded so the seam is not heard. Owner
/// chose it 9 Dec 2026 (round 2, "E") at 15 % volume. Same sound and level as Android's UnrotWaves.
///
/// Plays while the app is in front, on by default, with a switch on You. The ambient session means
/// the ringer switch silences it and it mixes under other audio; it waits when other audio plays.
@MainActor
final class UnlureForestSound {
    static let shared = UnlureForestSound()
    static let key = "unlure.forest.on"
    private static let volume: Float = 0.15

    private var player: AVAudioPlayer?
    private var front = false

    static var on: Bool { UserDefaults.standard.object(forKey: key) as? Bool ?? true }

    /// The app came to the front or left it.
    func setFront(_ inFront: Bool) {
        front = inFront
        if inFront && Self.on { start() } else { stop() }
    }

    /// You's switch.
    func setOn(_ on: Bool) {
        UserDefaults.standard.set(on, forKey: Self.key)
        if on && front { start() } else { stop() }
    }

    private func start() {
        // Screenshot and UI test runs stay silent.
        if ProcessInfo.processInfo.arguments.contains(where: { $0.hasPrefix("-unrot-") || $0.hasPrefix("-ui") }) { return }
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        if player?.isPlaying != true && session.secondaryAudioShouldBeSilencedHint { return }
        try? session.setActive(true)
        if player == nil {
            guard let url = Bundle.main.url(forResource: "unlure_forest", withExtension: "caf"),
                  let made = try? AVAudioPlayer(contentsOf: url) else { return }
            made.numberOfLoops = -1
            made.volume = 0
            made.prepareToPlay()
            player = made
        }
        guard let player else { return }
        if !player.isPlaying { player.play() }
        player.setVolume(Self.volume, fadeDuration: 1.0)
    }

    private func stop() {
        guard let player, player.isPlaying else { return }
        player.setVolume(0, fadeDuration: 0.6)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.65) { [weak self] in
            guard let self, !(self.front && Self.on) else { return }
            self.player?.pause()
        }
    }
}
