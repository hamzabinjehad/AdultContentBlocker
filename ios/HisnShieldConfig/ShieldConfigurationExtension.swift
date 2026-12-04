import Foundation
import ManagedSettings
import ManagedSettingsUI
import UIKit

/// The system-rendered shield. A pause rule gets a calm, dark full-screen
/// question with the app's name, the opens left today, and two actions: close,
/// or open Hisn for the pause. Every other rule keeps a hard shield with one
/// close action.
///
/// The shield cannot unlock anything by itself: a pause session is granted in
/// the app, after the pause, and the app re-arms the shield when that session
/// ends. This extension only draws and reads.
final class ShieldConfigurationExtension: ShieldConfigurationDataSource {
    private enum Ink {
        /// The pause screen's deep navy, the same in light and dark mode: a
        /// shield is a moment, not part of the app's surfaces.
        static let background = UIColor(red: 0.043, green: 0.047, blue: 0.098, alpha: 1)
        static let title = UIColor.white
        static let subtitle = UIColor(white: 0.72, alpha: 1)
        static let action = UIColor(red: 0.74, green: 0.74, blue: 1, alpha: 1)
        static let quietAction = UIColor(white: 1, alpha: 0.12)
    }

    /// The three soft bars from the app's mark, drawn rather than bundled so
    /// the extension carries no asset catalogue.
    private static let mark: UIImage = {
        let size = CGSize(width: 120, height: 120)
        return UIGraphicsImageRenderer(size: size).image { context in
            let color = UIColor(red: 0.42, green: 0.42, blue: 0.99, alpha: 1)
            color.setFill()
            let bars: [(CGRect, CGFloat)] = [
                (CGRect(x: 34, y: 26, width: 52, height: 20), 10),
                (CGRect(x: 42, y: 52, width: 36, height: 20), 10),
                (CGRect(x: 28, y: 78, width: 64, height: 22), 11),
            ]
            for (rect, radius) in bars {
                UIBezierPath(roundedRect: rect, cornerRadius: radius).fill()
            }
        }.withRenderingMode(.alwaysOriginal)
    }()

    private func configuration(appName: String?) -> ShieldConfiguration {
        let defaults = UserDefaults(suiteName: AppUsageConfiguration.group)
        let copy = ShieldTextPolicy.shieldCopy(defaults: defaults, appName: appName)
        let pauseRule = ShieldTextPolicy.configuration(in: defaults)?.mode == .pause
        #if UNROT
        return unrotConfiguration(copy: copy, pauseRule: pauseRule)
        #else
        guard pauseRule else {
            return ShieldConfiguration(
                backgroundBlurStyle: .systemMaterial,
                backgroundColor: .systemBackground,
                icon: UIImage(systemName: "shield.lefthalf.filled"),
                title: ShieldConfiguration.Label(text: copy.title, color: .label),
                subtitle: ShieldConfiguration.Label(text: copy.subtitle, color: .secondaryLabel),
                primaryButtonLabel: ShieldConfiguration.Label(text: copy.primaryButton, color: .white),
                primaryButtonBackgroundColor: .systemBlue,
                secondaryButtonLabel: nil
            )
        }
        return ShieldConfiguration(
            backgroundBlurStyle: nil,
            backgroundColor: Ink.background,
            icon: Self.mark,
            title: ShieldConfiguration.Label(text: copy.title, color: Ink.title),
            subtitle: ShieldConfiguration.Label(text: copy.subtitle, color: Ink.subtitle),
            primaryButtonLabel: ShieldConfiguration.Label(text: copy.primaryButton, color: .white),
            primaryButtonBackgroundColor: Ink.quietAction,
            secondaryButtonLabel: copy.secondaryButton.map {
                ShieldConfiguration.Label(text: $0, color: Ink.action)
            }
        )
        #endif
    }

    #if UNROT
    /// Unrot's shield in its own look (Onyx): near-black ground, a brass-gold mark, the
    /// way out in gold and the way in quiet. Apple allows only an icon, words and two
    /// buttons here, so there is no flower and no countdown; the words are the rule's own.
    private enum Onyx {
        static let ground = UIColor(red: 0.035, green: 0.035, blue: 0.039, alpha: 1)
        static let ink = UIColor(red: 0.965, green: 0.953, blue: 0.929, alpha: 1)
        static let mut = UIColor(red: 0.635, green: 0.620, blue: 0.588, alpha: 1)
        static let gold = UIColor(red: 0.906, green: 0.776, blue: 0.518, alpha: 1)
        static let onGold = UIColor(red: 0.110, green: 0.078, blue: 0.016, alpha: 1)
    }

    /// Safari's websites are closed because Unlure was switched off in Safari ("Keep it on").
    /// The words were written by the app in the person's language. Keys: UnlureSafariGuard (UnrotCore).
    private func safariGuardConfiguration() -> ShieldConfiguration? {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              defaults.bool(forKey: "unlure.safariGuard.closed"),
              let title = defaults.string(forKey: "unlure.safariGuard.title"),
              let body = defaults.string(forKey: "unlure.safariGuard.body") else { return nil }
        let symbol = UIImage.SymbolConfiguration(pointSize: 64, weight: .regular)
        return ShieldConfiguration(
            backgroundBlurStyle: nil,
            backgroundColor: Onyx.ground,
            icon: UIImage(systemName: "safari", withConfiguration: symbol)?
                .withTintColor(Onyx.gold, renderingMode: .alwaysOriginal),
            title: ShieldConfiguration.Label(text: title, color: Onyx.ink),
            subtitle: ShieldConfiguration.Label(text: body, color: Onyx.mut),
            primaryButtonLabel: ShieldConfiguration.Label(
                text: ShieldTextPolicy.shieldCopy(defaults: defaults, appName: nil).primaryButton, color: Onyx.onGold),
            primaryButtonBackgroundColor: Onyx.gold,
            secondaryButtonLabel: nil
        )
    }

    private func unrotConfiguration(copy: ShieldTextPolicy.Copy, pauseRule: Bool) -> ShieldConfiguration {
        let symbol = UIImage.SymbolConfiguration(pointSize: 64, weight: .regular)
        let icon = UIImage(systemName: pauseRule ? "pause.circle.fill" : "hourglass", withConfiguration: symbol)?
            .withTintColor(Onyx.gold, renderingMode: .alwaysOriginal)
        return ShieldConfiguration(
            backgroundBlurStyle: nil,
            backgroundColor: Onyx.ground,
            icon: icon,
            title: ShieldConfiguration.Label(text: copy.title, color: Onyx.ink),
            subtitle: ShieldConfiguration.Label(text: copy.subtitle, color: Onyx.mut),
            primaryButtonLabel: ShieldConfiguration.Label(text: copy.primaryButton, color: Onyx.onGold),
            primaryButtonBackgroundColor: Onyx.gold,
            secondaryButtonLabel: copy.secondaryButton.map {
                ShieldConfiguration.Label(text: $0, color: Onyx.ink)
            }
        )
    }
    #endif

    override func configuration(shielding application: Application) -> ShieldConfiguration {
        configuration(appName: application.localizedDisplayName)
    }

    override func configuration(shielding application: Application,
                                in category: ActivityCategory) -> ShieldConfiguration {
        configuration(appName: application.localizedDisplayName)
    }

    override func configuration(shielding webDomain: WebDomain) -> ShieldConfiguration {
        #if UNROT
        if let guarded = safariGuardConfiguration() { return guarded }
        #endif
        return configuration(appName: webDomain.domain)
    }

    override func configuration(shielding webDomain: WebDomain,
                                in category: ActivityCategory) -> ShieldConfiguration {
        #if UNROT
        if let guarded = safariGuardConfiguration() { return guarded }
        #endif
        return configuration(appName: webDomain.domain)
    }
}
