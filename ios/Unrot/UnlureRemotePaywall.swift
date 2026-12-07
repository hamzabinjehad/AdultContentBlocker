import Foundation
#if canImport(SuperwallKit)
import SuperwallKit
#endif

/// Remote paywalls (Superwall) in front of the app's own paywall. Dormant by design:
/// nothing here talks to Superwall unless the build carries a key (`UnlureSuperwallKey` in
/// Unrot/Info.plist, from `UNLURE_SUPERWALL_KEY` in Unrot/UnlureSuperwall.xcconfig) AND Plus is
/// on sale (`UnrotPlusStore.selling`). Otherwise every call goes straight to the native paywall,
/// exactly as before.
///
/// Privacy: no identify() (Superwall keeps only its own anonymous id), no user attributes, no
/// push (leave the paywall editor's trial notifications off), no ad attribution, and event
/// tracking limited to Superwall's own events.
/// Superwall buys through StoreKit 2 itself (no purchase controller); after a purchase or restore
/// the app asks StoreKit again through `UnrotPlusStore.refresh()`, so Plus is still decided by
/// what StoreKit says, never by Superwall.
@MainActor
enum UnlureRemotePaywall {
    /// Where a paywall can open. Names match the Superwall dashboard and Android.
    enum Placement: String {
        /// End of setup, the offer after the first seed.
        case setupDone = "setup_done"
        /// You → Plus.
        case plusPage = "plus_page"
        /// A free limit was hit. iPhone has no such limit yet (UnrotPlusStore.selling's note), so
        /// nothing presents this today. The gift screens stay native on both phones.
        case ruleLimit = "rule_limit"
    }

    /// Seconds to wait for Superwall to show or skip before the native paywall opens instead.
    static let timeout: TimeInterval = 5

    /// The key in this build, or "" (also when the build setting was left unexpanded).
    nonisolated static var key: String {
        let raw = (Bundle.main.object(forInfoDictionaryKey: "UnlureSuperwallKey") as? String ?? "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return raw.hasPrefix("$(") ? "" : raw
    }

    /// Whether remote paywalls may be asked at all.
    static var available: Bool {
        #if canImport(SuperwallKit)
        return UnrotPlusStore.selling && !key.isEmpty
        #else
        return false
        #endif
    }

    private static var configured = false

    /// One presentation's state, read and written on the main actor only.
    private final class Attempt {
        enum Outcome { case waiting, native, remote }
        var outcome = Outcome.waiting
    }

    /// Sets Superwall up once. Does nothing without a key or while Plus is not on sale.
    static func configureIfNeeded() {
        #if canImport(SuperwallKit)
        guard available, !configured else { return }
        configured = true
        let options = SuperwallOptions()
        // Only Superwall's own paywall events; no tracked events, trigger fires or user attributes.
        options.eventTrackingBehavior = .superwallOnly
        // No ad-network attribution: conversions are reported to Google Ads and Meta as "denied".
        // (SDK 4.x has no client switch for Apple Search Ads: it runs only if turned on in the
        // Superwall dashboard, so leave Settings > Attribution off there.)
        options.adConsent = AdConsent(adUserData: .denied, adPersonalization: .denied)
        Superwall.configure(apiKey: key, purchaseController: nil, options: options, completion: nil)
        #endif
    }

    /// Asks Superwall for `placement`. If it is skipped (holdout, no audience, placement not
    /// found), fails, or has not shown within `timeout`, `onNative` runs and the app's own
    /// paywall opens. Once a remote paywall closes, `onClosed(purchased)` runs. Without a key or
    /// while Plus is not on sale, `onNative` runs at once, so callers behave exactly as before.
    static func present(placement: Placement, onNative: @escaping () -> Void,
                        onClosed: @escaping (_ purchased: Bool) -> Void) {
        #if canImport(SuperwallKit)
        guard available else { onNative(); return }
        configureIfNeeded()
        // Exactly one of: the native fallback, or a remote paywall that later closes.
        let attempt = Attempt()
        func fallBack() {
            guard attempt.outcome == .waiting else { return }
            attempt.outcome = .native
            onNative()
        }
        let handler = PaywallPresentationHandler()
        handler.onPresent { _ in
            Task { @MainActor in
                if attempt.outcome == .waiting { attempt.outcome = .remote }
                // Too late: the native paywall already opened, so this one goes away.
                else if attempt.outcome == .native { await Superwall.shared.dismiss() }
            }
        }
        handler.onSkip { _ in
            Task { @MainActor in fallBack() }
        }
        handler.onError { _ in
            Task { @MainActor in fallBack() }
        }
        handler.onDismiss { _, result in
            Task { @MainActor in
                let purchased: Bool
                switch result {
                case .purchased, .restored: purchased = true
                case .declined: purchased = false
                }
                // StoreKit, not Superwall, says whether Plus is on.
                if purchased { await UnrotPlusStore.shared.refresh() }
                if attempt.outcome == .remote { onClosed(purchased) }
            }
        }
        Superwall.shared.register(placement: placement.rawValue, handler: handler)
        DispatchQueue.main.asyncAfter(deadline: .now() + timeout) { fallBack() }
        #else
        onNative()
        #endif
    }
}
