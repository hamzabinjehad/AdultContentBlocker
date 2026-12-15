import SwiftUI

// MARK: - The hard paywall's gate (owner, 10 Dec 2026)

/// Unlure's app is Unlimited or it is closed (the lock screen). Adult blocking is the one
/// exception: it runs with or without Unlimited (owner, 15 Dec 2026). This is the one place
/// that decides whether the app opens.
///
/// What "open" means is the store's own answer (`UnrotPlusStore.active`): a
/// subscription, its free trial, a one-time lifetime, or a gift month. While the
/// trial runs the app is simply open — the free days are the store's trial, never
/// a local clock. The extensions read the same values through
/// `UnlureBlockingLicense`: Safari rests its time tools with the app. Adult blocking (DNS filter,
/// Safari's blockers and checks) never stands down for the paywall (owner, 15 Dec 2026).
///
/// One deliberate kindness: when the App Store cannot be reached at all, the
/// lock screen offers a 24-hour offline pass (`grantPass`). Nobody is locked out
/// of a phone that cannot pay; the pass is not a purchase and never reopens the
/// paywall for someone who has one.
enum UnlureGate {
    /// The gate only exists once Unlimited is on sale; before that the app is
    /// open for everyone (UnrotPlusStore.selling's note).
    static var applies: Bool { UnrotPlusStore.selling }

    /// The offline pass lasts this long.
    static let passHours = 24

    private enum Key {
        static let passUntil = "unlure.gate.passUntil"
    }

    /// Screenshots and checks only (Debug builds): `-unlure-gate open` holds the
    /// gate open, so every screen can be reached without a purchase.
    static var bypass: Bool {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-unlure-gate"), args.indices.contains(i + 1) else { return false }
        return args[i + 1] == "open"
        #else
        return false
        #endif
    }

    /// A granted pass still runs.
    static func passValid(now: Date = Date(),
                          defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) -> Bool {
        defaults.double(forKey: Key.passUntil) > now.timeIntervalSince1970
    }

    /// The store could not be reached: a day of benefit of the doubt.
    static func grantPass(now: Date = Date(),
                          defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) {
        defaults.set(now.addingTimeInterval(TimeInterval(passHours * 3600)).timeIntervalSince1970, forKey: Key.passUntil)
    }

    /// Whether the app shows the lock screen instead of itself.
    @MainActor static func locked(plus: UnrotPlusStore, now: Date = Date(),
                                  defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) -> Bool {
        guard applies, !bypass else { return false }
        if plus.active { return false }
        return !passValid(now: now, defaults: defaults)
    }
}

// MARK: - The lock screen

/// What a locked Unlure shows: the person's paywall with no way past it but a
/// plan (or Restore), plus the gift's banner when a win-back month is waiting
/// (UnlureGift.swift). "Open offline for a day" appears only while the App Store
/// cannot be reached at all.
struct UnlureLockScreen: View {
    var minutesADay: Int = 0
    @ObservedObject private var plus = UnrotPlusStore.shared
    @ObservedObject private var gift = UnlureGiftState.shared
    @State private var giftScreen: UnlurePaywall.Screen?

    var body: some View {
        ZStack(alignment: .top) {
            UnlurePaywall(minutesADay: minutesADay, hard: true,
                          onFree: { UnlureGate.grantPass() }, onDone: {})
            if let banner {
                Button { giftScreen = bannerScreen } label: {
                    HStack(spacing: 10) {
                        Image("obj_gift").resizable().scaledToFit().frame(width: 34, height: 34)
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(bannerTitle).font(.subheadline.weight(.bold)).foregroundStyle(PW.goldInk)
                            if let sub = bannerSub { Text(sub).font(.caption).foregroundStyle(PW.goldInk.opacity(0.75)) }
                        }
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(PW.goldInk.opacity(0.75))
                    }
                    .padding(.horizontal, 16).padding(.vertical, 12)
                    .background {
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(PW.cta)
                            .overlay { PWShimmerBand() }
                            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                    .shadow(color: PW.gold.opacity(0.4), radius: 12, y: 6)
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .padding(.horizontal, 22).padding(.top, 14)
                .frame(maxWidth: 480)
                .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .preferredColorScheme(.dark)
        .fullScreenCover(item: $giftScreen) { screen in
            UnlurePaywall(screen: screen, onFree: { giftScreen = nil }, onDone: { giftScreen = nil })
        }
    }

    /// The banner's kind: a waiting win-back gift, or the no-card month's last day.
    private var banner: UnlureGiftState.Card? {
        if gift.card(now: Date(), plus: plus) == .ends { return .ends }
        return gift.waiting(now: Date(), plus: plus).map { .gift($0) }
    }

    private var bannerScreen: UnlurePaywall.Screen {
        switch banner {
        case .ends: return .giftEnd
        case .gift(let kind): return kind == .nocard ? .giftNoCard : .giftStore
        case nil: return .giftStore
        }
    }

    private var bannerTitle: String {
        banner == .ends ? PWT.giftCardEnd : PWT.giftCardTitle
    }

    private var bannerSub: String? {
        guard case .gift(let kind) = banner else { return nil }
        return kind == .store ? PWT.giftCardStore : PWT.giftCardNoCard
    }
}
