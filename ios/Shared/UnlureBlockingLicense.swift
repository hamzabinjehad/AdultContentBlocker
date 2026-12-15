import Foundation

/// Whether Unlimited runs right now, as the extensions can see it.
///
/// Unlure is a hard-paywall app (design/unlure-paywall-2026-12-06, owner 10 Dec):
/// while Unlimited is not running — no subscription, no trial, no gift month —
/// the app shows the lock screen. Adult blocking is never part of that (owner,
/// 15 Dec 2026): the DNS filter and Safari's blockers, words and pictures run
/// regardless. What this answer still decides is Safari's time tools (limits,
/// Focus, calm pages), told through `UnlureSafariLink`.
///
/// Hisn never licenses out: protection there is free for good, so this is always
/// true in a Hisn build (`UNROT` is set only on UnrotMobile's targets).
///
/// The extensions read the same App Group values the app writes
/// (`UnrotPlusStore`), so a lapse takes effect without the app opening. The
/// values are the store's own answer, trusted for three days after StoreKit last
/// confirmed them (`UnrotPlusStore.grace`): an iPhone that is merely offline
/// keeps its protection.
enum UnlureBlockingLicense {
    /// The app group's keys, kept literal so the extensions do not compile the
    /// whole store. UnrotCoreTests checks they stay equal to UnrotPlusStore's.
    private enum Key {
        /// Whether Unlimited is on sale at all (`UnrotPlusStore.selling`). A
        /// build before the sale keeps its protection for everyone.
        static let selling = "unrot.plus.selling"
        static let paidUntil = "unrot.plus.paidUntil"
        static let lifetime = "unrot.plus.lifetime"
        static let giftUntil = "unrot.plus.giftUntil"
        /// The lock screen's 24-hour offline pass (`UnlureGate.grantPass`): the app is open, so is this.
        static let passUntil = "unlure.gate.passUntil"
    }

    /// Whether Unlimited is on sale, kept in step with `UnrotPlusStore.selling`
    /// by hand so the extensions do not compile the store. With the hard paywall
    /// (owner, 10 Dec) this is true: protection stands down when Unlimited
    /// lapses. Flip to false and protection runs for everyone, sale or none.
    private static let onSale = true

    /// Protection is licensed. A missing or damaged App Group record fails open
    /// (protection stays on): an unreadable file must never look like a lapse.
    static func licensed(now: Date = Date(),
                         defaults: UserDefaults? = UserDefaults(suiteName: Edition.appGroup)) -> Bool {
        #if UNROT
        guard onSale else { return true }
        guard let defaults else { return true }
        guard defaults.bool(forKey: Key.selling) else { return true }
        let t = now.timeIntervalSince1970
        return defaults.bool(forKey: Key.lifetime)
            || defaults.double(forKey: Key.paidUntil) > t
            || defaults.double(forKey: Key.giftUntil) > t
            || defaults.double(forKey: Key.passUntil) > t
        #else
        return true
        #endif
    }
}
