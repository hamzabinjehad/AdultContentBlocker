import StoreKit
import SwiftUI

/// Unrot Plus on this iPhone: whether it is on, and the App Store behind it.
/// What is free and what is paid is decided in `PlusGate` (UnrotCore), never here.
///
/// The app never decides that someone has paid: it asks StoreKit which
/// purchases this Apple ID holds and writes the answer down, so Plus keeps
/// working offline. The one exception is the no-card gift month (BUILD.md, gift
/// `nocard`): Plus on this device for 30 days, written down here, nothing bought.
///
/// Products to create in App Store Connect (ids are fixed here): an
/// auto-renewing group "Plus" with `yearly`, `monthly` and `weekly`, the gift
/// products `yearly.gift` / `monthly.gift` in the same group with a one-month
/// free introductory offer, and the non-consumable `lifetime`. Free-trial
/// introductory offers are picked up by themselves; a product the store does
/// not return is left out.
///
/// RevenueCat is not in this build (BUILD.md step 1 needs its SDK and an API key):
/// the paywall placement comes from the local split (`UnlurePaywallPlacement`).
@MainActor
final class UnrotPlusStore: ObservableObject {
    static let shared = UnrotPlusStore()

    nonisolated static let yearly = "app.unrot.plus.yearly"
    nonisolated static let monthly = "app.unrot.plus.monthly"
    nonisolated static let weekly = "app.unrot.plus.weekly"
    nonisolated static let lifetime = "app.unrot.plus.lifetime"
    nonisolated static let yearlyGift = "app.unrot.plus.yearly.gift"
    nonisolated static let monthlyGift = "app.unrot.plus.monthly.gift"
    private static let order = [yearly, monthly, weekly, lifetime, yearlyGift, monthlyGift]
    /// The plans of the normal paywall; the gift products show only on the gift screen.
    nonisolated static let gifts: Set<String> = [yearlyGift, monthlyGift]

    /// Purchases stay closed until the app has something paid to give. iPhone has no paid
    /// limit yet: Android's is the fourth app rule, and iPhone keeps one rule for the whole
    /// group of picked apps (setup's "How firm", Protect's rule editor), so there is no fourth
    /// to stop. The paywalls and the gift are built and wait behind this; turn it on with the
    /// first gate.
    nonisolated static let selling = false

    /// A subscription seen by StoreKit is trusted this long without it.
    private static let grace: TimeInterval = 3 * 24 * 3600
    private enum Key {
        static let paidUntil = "unrot.plus.paidUntil"
        static let lifetime = "unrot.plus.lifetime"
        /// End of a no-card gift month, or 0.
        static let giftUntil = "unrot.plus.giftUntil"
        /// Plus or a trial was ever seen on this device: no gift is armed then.
        static let ever = "unrot.plus.ever"
        /// A trial bought in the app: when it started and how many days it gives.
        static let trialStart = "unrot.plus.trialStart"
        static let trialDays = "unrot.plus.trialDays"
    }

    @Published private(set) var products: [Product] = []
    @Published private(set) var active: Bool
    @Published private(set) var reachable = true
    /// Plus came from the store (not only a gift month).
    @Published private(set) var paid: Bool
    /// End of the no-card gift month, or nil.
    @Published private(set) var giftUntil: Date?
    /// Product id -> days of the free-trial introductory offer this Apple ID can still get.
    @Published private(set) var trials: [String: Int] = [:]
    #if DEBUG
    /// Screenshots: `-UnlurePaywallDemo YES` shows sample plans instead of asking the App Store.
    @Published private(set) var demoPlans: [PlusPlan] = []
    #endif

    private let defaults: UserDefaults
    private var updates: Task<Void, Never>?

    init(defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) {
        self.defaults = defaults
        let now = Date().timeIntervalSince1970
        let gift = defaults.double(forKey: Key.giftUntil)
        paid = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil), lifetime: defaults.bool(forKey: Key.lifetime))
        active = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil),
                                 lifetime: defaults.bool(forKey: Key.lifetime), giftUntil: gift)
        giftUntil = gift > 0 ? Date(timeIntervalSince1970: gift) : nil
        guard Self.shopOpen else { return }
        updates = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result { await transaction.finish() }
                await self?.refresh()
            }
        }
    }

    deinit { updates?.cancel() }

    /// The App Store is asked only while selling (or when a debug launch argument shows a paywall).
    static var shopOpen: Bool { selling || UnlurePaywallDebug.forced }

    func open(_ feature: PlusGate.Feature, have: Int = 0) -> Bool {
        PlusGate.open(feature, plus: active, have: have)
    }

    /// The plans the paywall can show, in the store's own prices.
    var plans: [PlusPlan] {
        #if DEBUG
        if !demoPlans.isEmpty { return demoPlans }
        #endif
        return products.map { PlusPlan($0, trialDays: trials[$0.id] ?? 0) }
    }

    /// Prices from the App Store, then what this Apple ID owns.
    func load() async {
        #if DEBUG
        if UnlurePaywallDebug.demo { demoPlans = PlusPlan.demo; return }
        #endif
        guard Self.shopOpen else { return }
        do {
            let found = try await Product.products(for: Self.order)
            var days: [String: Int] = [:]
            for product in found where Self.trialDays(product) > 0 {
                // A trial this Apple ID already used is not offered again: the page says so by not promising one.
                if await product.subscription?.isEligibleForIntroOffer ?? false { days[product.id] = Self.trialDays(product) }
            }
            trials = days
            products = found.sorted { (Self.order.firstIndex(of: $0.id) ?? 9) < (Self.order.firstIndex(of: $1.id) ?? 9) }
            reachable = true
        } catch {
            reachable = false
        }
        await refresh()
    }

    /// Ask StoreKit what is owned and write it down.
    func refresh() async {
        var subscribed = false, forGood = false
        for await result in Transaction.currentEntitlements {
            guard case .verified(let transaction) = result, transaction.revocationDate == nil else { continue }
            if transaction.productID == Self.lifetime { forGood = true }
            else if Self.order.contains(transaction.productID) { subscribed = true }
        }
        let now = Date().timeIntervalSince1970
        defaults.set(subscribed ? now + Self.grace : 0, forKey: Key.paidUntil)
        defaults.set(forGood, forKey: Key.lifetime)
        if subscribed || forGood { defaults.set(true, forKey: Key.ever) }
        recompute()
        // The promised trial reminder goes only while the trial can still turn into a payment.
        if !paid { PlusNotes.cancelTrialReminder() }
    }

    private func recompute() {
        let now = Date().timeIntervalSince1970
        let gift = defaults.double(forKey: Key.giftUntil)
        paid = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil), lifetime: defaults.bool(forKey: Key.lifetime))
        active = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil),
                                 lifetime: defaults.bool(forKey: Key.lifetime), giftUntil: gift)
        giftUntil = gift > 0 ? Date(timeIntervalSince1970: gift) : nil
    }

    /// Buys a plan; true once the store says it is bought. A trial bought here gets its one reminder.
    @discardableResult
    func buy(_ plan: PlusPlan) async -> Bool {
        #if DEBUG
        if plan.product == nil { return false }
        #endif
        guard let product = plan.product, let result = try? await product.purchase() else { return false }
        guard case .success(let verification) = result, case .verified(let transaction) = verification else { return false }
        await transaction.finish()
        if transaction.offerType == .introductory, plan.trialDays > 0 {
            let start = transaction.purchaseDate
            defaults.set(start.timeIntervalSince1970, forKey: Key.trialStart)
            defaults.set(plan.trialDays, forKey: Key.trialDays)
            if let at = PlusGiftClock.trialReminder(start: start, days: plan.trialDays),
               let ends = Calendar.current.date(byAdding: .day, value: plan.trialDays, to: start) {
                await PlusNotes.scheduleTrialReminder(at: at, ends: ends)
            }
        }
        defaults.set(true, forKey: Key.ever)
        await refresh()
        return true
    }

    /// A trial bought in the app that is still running: its reminder day and its end.
    var runningTrial: (remind: Date, ends: Date)? {
        let start = defaults.double(forKey: Key.trialStart), days = defaults.integer(forKey: Key.trialDays)
        guard start > 0, days > 0 else { return nil }
        let begun = Date(timeIntervalSince1970: start)
        guard let ends = Calendar.current.date(byAdding: .day, value: days, to: begun), ends > Date(),
              let remind = PlusGiftClock.trialReminder(start: begun, days: days) else { return nil }
        return (remind, ends)
    }

    /// "Restore purchases": sign-in may be asked for by the system.
    func restore() async {
        try? await AppStore.sync()
        await refresh()
    }

    // MARK: - The gift (BUILD.md: after "Continue with Free")

    /// Plus was ever on here, bought or as a trial (a gift month is not counted).
    var everHadPlus: Bool { defaults.bool(forKey: Key.ever) || paid }

    /// Opens the no-card gift month: Plus on this device for 30 days. Nothing is bought and nothing renews.
    func startGiftMonth(now: Date = Date()) {
        guard defaults.double(forKey: Key.giftUntil) == 0,
              let until = Calendar.current.date(byAdding: .day, value: PlusGiftClock.monthDays, to: now) else { return }
        defaults.set(until.timeIntervalSince1970, forKey: Key.giftUntil)
        recompute()
    }

    /// Whether the store would still give this Apple ID a free introductory offer in the Plus group;
    /// true when the store was not asked (nothing says otherwise).
    func introEligible() async -> Bool {
        guard let sub = products.first(where: { $0.subscription != nil })?.subscription else { return true }
        return await sub.isEligibleForIntroOffer
    }

    /// Days in a free-trial introductory offer, or 0.
    static func trialDays(_ product: Product) -> Int {
        guard let offer = product.subscription?.introductoryOffer, offer.paymentMode == .freeTrial else { return 0 }
        let unit: Int
        switch offer.period.unit {
        case .day: unit = 1
        case .week: unit = 7
        case .month: unit = 30
        case .year: unit = 365
        @unknown default: unit = 0
        }
        return offer.period.value * unit
    }
}

/// The Plus page. It says what stays free before it asks for anything, because
/// a person fighting adult content must never feel the help is behind a wall.
struct UnrotPlusSheet: View {
    @ObservedObject private var plus = UnrotPlusStore.shared

    var body: some View {
        USheet(title: "u.plus.title", subtitle: plus.active ? "u.plus.owned" : "u.plus.lede", tall: true) {
            HStack(alignment: .bottom, spacing: -14) {
                Image("tree_cherry").resizable().scaledToFit().frame(width: 92)
                Image("tree_maple").resizable().scaledToFit().frame(width: 128).zIndex(1)
                Image("tree_pine").resizable().scaledToFit().frame(width: 92)
            }
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)

            UCard {
                ULabel("u.plus.with")
                row("obj_dial", "u.plus.rules", UnrotPlusStore.selling ? "u.plus.rulesSub" : nil)
                row("obj_heart", "u.plus.support", "u.plus.supportSub")
                row("obj_leaf", "u.plus.soon", "u.plus.soonSub")
            }
            UCard {
                ULabel("u.plus.free")
                row("obj_shield", "u.plus.freeBlock", nil)
                row("obj_pause", "u.plus.freeBreathe", nil)
                row("obj_lock", "u.plus.freeLock", nil)
                // Until iPhone has a paid limit, every app rule is free here.
                row("obj_moon", UnrotPlusStore.selling ? "u.plus.freeRules" : "u.plus.freeRulesAll", nil)
            }
            shop
            legal
        }
        .task { await plus.load() }
    }

    /// While selling, someone without Plus gets the paywall instead of this page (UnrotYouView), so
    /// here it is either "not on sale yet" or Plus already on, with Restore for a new iPhone.
    @ViewBuilder private var shop: some View {
        if !UnrotPlusStore.selling {
            note("u.plus.notYet")
        } else {
            Button("u.plus.restore") { Task { await plus.restore() } }
                .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                .frame(maxWidth: .infinity, minHeight: 44)
            note("u.plus.note")
        }
    }

    private func note(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.footnote).foregroundStyle(UPalette.dim)
            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity)
    }

    /// Terms and Privacy, linked only once their pages exist (`UnlureLinks`); the privacy words
    /// themselves are always in the app, under You › Privacy and help.
    @ViewBuilder private var legal: some View {
        let terms = UnlureLinks.url(UnlureLinks.terms), privacy = UnlureLinks.url(UnlureLinks.privacy)
        if terms != nil || privacy != nil {
            HStack(spacing: 20) {
                if let terms { Link("u.plus.terms", destination: terms) }
                if let privacy { Link("u.privacy.policy", destination: privacy) }
            }
            .font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
            .frame(maxWidth: .infinity, minHeight: 44)
        }
    }

    private func row(_ art: String, _ title: LocalizedStringKey, _ detail: LocalizedStringKey?) -> some View {
        HStack(spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 30, height: 30)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(UPalette.ink)
                if let detail {
                    Text(detail).font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 0)
        }
        .font(.subheadline)
    }
}

/// The row on You that opens the Plus page.
struct UnrotPlusRow: View {
    @ObservedObject private var plus = UnrotPlusStore.shared
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image("tree_maple").resizable().scaledToFit().frame(width: 48, height: 48)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("u.plus.title").font(.uDisplay(18)).foregroundStyle(UPalette.ink)
                    Text(plus.active ? "u.plus.rowOwned" : "u.plus.rowSub").font(.caption).foregroundStyle(UPalette.dim)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 64)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                // quiet like its neighbours: on You the gold belongs to the person's own reason, not the sale
                RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(UPalette.cardLine, lineWidth: 1)
            }
        }
        .buttonStyle(UPressStyle())
    }
}

// MARK: - Plus, offered once at the end of the first run

/// The offer after the seed is planted: the person's paywall arm (UnlurePaywall.swift,
/// design/unlure-paywall-2026-12-06). Protection is already on, so nobody pays to be protected.
/// "Continue with Free" leads to one calm screen: Free is theirs for good (design/unrot-premium-
/// 2026-11-25, screen o_free). Only shown while `UnrotPlusStore.selling` is on.
struct UnrotPlusOffer: View {
    let minutesADay: Int
    var startOnFree = false
    let onDone: () -> Void
    @State private var free = false

    var body: some View {
        Group {
            if free || startOnFree {
                ZStack {
                    UBackdrop(mood: .day)
                    ScrollView {
                        VStack(alignment: .leading, spacing: 12) { freeKept }
                            .padding(.horizontal, 22).padding(.vertical, 18)
                            .frame(maxWidth: 560).frame(maxWidth: .infinity)
                    }
                    .scrollIndicators(.hidden)
                }
                .transition(.opacity)
            } else {
                UnlurePaywall(minutesADay: minutesADay, onFree: { withAnimation(.easeInOut(duration: 0.35)) { free = true } },
                              onDone: onDone)
            }
        }
        .preferredColorScheme(.dark)
    }

    private func eyebrow(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.caption2.weight(.semibold)).tracking(1.4).textCase(.uppercase).foregroundStyle(UPalette.gold)
    }

    @ViewBuilder private var freeKept: some View {
        eyebrow("u.offer.onFree")
        Text("u.offer.freeTitle").font(.uDisplay(26, weight: .medium)).foregroundStyle(UPalette.ink)
            .fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
        UCard {
            kept("obj_shield", "u.plus.freeBlock", kept: true)
            kept("obj_pause", "u.plus.freeBreathe", kept: true)
            kept("obj_lock", "u.plus.freeLock", kept: true)
            kept("obj_moon", "u.plus.freeRules", kept: true)
        }
        Text("u.offer.waiting").font(.uDisplay(20, weight: .medium)).foregroundStyle(UPalette.ink).padding(.top, 6)
            .accessibilityAddTraits(.isHeader)
        UCard {
            kept("obj_hourglass", "u.plus.rules", kept: false)
            kept("obj_leaf", "u.plus.soonSub", kept: false)
        }
        UGoldButton(title: "u.offer.go", wide: true) { onDone() }
        if !startOnFree {
            Button("u.offer.again") { withAnimation(.easeInOut(duration: 0.35)) { free = false } }
                .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight).frame(maxWidth: .infinity, minHeight: 44)
        }
    }

    private func kept(_ art: String, _ text: LocalizedStringKey, kept: Bool) -> some View {
        HStack(spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 38, height: 38)
            Text(text).font(.subheadline).foregroundStyle(UPalette.ink).frame(maxWidth: .infinity, alignment: .leading)
            Image(systemName: kept ? "checkmark" : "lock.fill").font(.footnote.weight(.bold)).foregroundStyle(kept ? UPalette.gold : UPalette.dim)
        }
        .padding(.vertical, 5)
        .opacity(kept ? 1 : 0.62)
        .accessibilityElement(children: .combine)
    }
}
