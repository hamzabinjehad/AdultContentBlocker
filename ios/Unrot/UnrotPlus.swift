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

    /// Purchases stay closed until the App Store products exist. Unlure is a hard
    /// paywall (owner, 10 Dec): once this is true, `UnlureGate` closes the whole
    /// app behind Unlimited and Safari rests its time tools; adult blocking keeps running
    /// (UnlureBlockingLicense). The old Basic locks stay built
    /// (design/unlure-plus-unlimited-2026-12-08) but dormant: with the gate there
    /// is no free account left to lock. Before release, the products above must
    /// exist in App Store Connect, with a 3-day free-trial introductory offer on
    /// the yearly plan; without them the paywall has nothing to sell.
    #if UNLURE_PERSONAL
    /// The owner's free-team build can't reach the App Store: nothing is sold, nothing locked.
    nonisolated static let selling = false
    #else
    nonisolated static let selling = true
    #endif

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
    /// Screenshots: `-unrot-plus-member` keeps a local paid member fixture; no StoreKit purchase.
    private static var demoMember: Bool { ProcessInfo.processInfo.arguments.contains("-unrot-plus-member") }
    #endif

    private let defaults: UserDefaults
    private var updates: Task<Void, Never>?

    init(defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) {
        self.defaults = defaults
        // The extensions read the sale and the entitlement from this same group
        // (UnlureBlockingLicense): publish what the build knows.
        defaults.set(Self.selling, forKey: "unrot.plus.selling")
        let now = Date().timeIntervalSince1970
        #if DEBUG
        if Self.demoMember {
            defaults.set(now + 3600, forKey: Key.paidUntil)
            defaults.set(true, forKey: Key.ever)
        }
        #endif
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

    /// Whether Plus locks apply at all: only while selling (or `-unrot-plus-locks` in a debug build).
    /// With no shop nothing is locked and no key, sheet or reminder shows.
    nonisolated static var locksApply: Bool { selling || UnlurePlusLocksDebug.on }

    /// What `PlusGate` calls `plus`: true when nothing is locked (Plus on, or no shop). The debug
    /// argument behaves as if selling were on and Plus off.
    var unlocked: Bool {
        if UnlurePlusLocksDebug.on { return false }
        return !Self.selling || active
    }

    func open(_ feature: PlusGate.Feature, have: Int = 0) -> Bool {
        PlusGate.open(feature, plus: unlocked, have: have)
    }

    // MARK: - The free week reminder (Today)

    private enum ReminderKey {
        static let freeChosen = "unlure.plus.freeChosen"
        static let shownAt = "unlure.plus.reminderShown"
        static let closedAt = "unlure.plus.reminderClosed"
    }

    /// "Continue with Free" was picked: the first time is kept.
    func markFreeChosen(now: Date = Date()) {
        guard defaults.double(forKey: ReminderKey.freeChosen) == 0 else { return }
        defaults.set(now.timeIntervalSince1970, forKey: ReminderKey.freeChosen)
    }

    private var freeChosenAt: TimeInterval {
        let at = defaults.double(forKey: ReminderKey.freeChosen)
        #if DEBUG
        // Screenshots: with `-unrot-plus-locks`, Free counts as picked four days ago.
        if at == 0 && UnlurePlusLocksDebug.on { return Date().timeIntervalSince1970 - 4 * 86_400 }
        #endif
        return at
    }

    /// Whether Today shows "Your free week" now (PlusGate.reminderShows); notes the showing.
    func reminderShows(now: Date, cracked: Bool) -> Bool {
        let t = now.timeIntervalSince1970
        let shown = defaults.double(forKey: ReminderKey.shownAt)
        guard PlusGate.reminderShows(now: t, freeChosen: freeChosenAt, shownAt: shown,
                                     closedAt: defaults.double(forKey: ReminderKey.closedAt),
                                     cracked: cracked, plus: unlocked) else { return false }
        defaults.set(PlusGate.reminderShownAt(now: t, shownAt: shown), forKey: ReminderKey.shownAt)
        return true
    }

    /// The card was closed or opened: away for a week.
    func closeReminder(now: Date = Date()) {
        defaults.set(now.timeIntervalSince1970, forKey: ReminderKey.closedAt)
        objectWillChange.send()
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
        #if DEBUG
        if Self.demoMember { recompute(); return }
        #endif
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
        let was = active
        let now = Date().timeIntervalSince1970
        let gift = defaults.double(forKey: Key.giftUntil)
        paid = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil), lifetime: defaults.bool(forKey: Key.lifetime))
        active = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil),
                                 lifetime: defaults.bool(forKey: Key.lifetime), giftUntil: gift)
        giftUntil = gift > 0 ? Date(timeIntervalSince1970: gift) : nil
        // A lapse arms the win-back gift (UnlureGift.armWinBack): someone who had
        // Unlimited and let it end gets one month on us, once per install.
        if was && !active && everHadPlus && giftUntil == nil {
            let kind = UnlurePaywallPlacement.current(defaults: defaults).gift
            Task { await UnlureGiftState.shared.armWinBack(kind) }
        }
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

/// The Unlimited page. Under the hard paywall (owner, 10 Dec) everyone here already
/// has Unlimited — so it says what is inside, and offers Restore for a new iPhone.
struct UnrotPlusSheet: View {
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var managing = false
    @State private var restoring = false
    @State private var restored = false

    var body: some View {
        USheet(title: "u.plus.title", tall: true) {
            // A member needs status and account tasks, not a second paywall. Keep one
            // quiet mark and one status; the selling headline remains for the rare free view.
            VStack(spacing: 8) {
                Image("obj_key").resizable().scaledToFit().frame(width: 84, height: 84)
                    .shadow(color: .black.opacity(0.55), radius: 8, y: 6)
                    .background {
                        Circle().fill(RadialGradient(colors: [UPalette.gold.opacity(0.30), .clear], center: .center,
                                                     startRadius: 0, endRadius: 80))
                            .frame(width: 170, height: 170)
                    }
                    .accessibilityHidden(true)
                if plus.active {
                    Text("u.plus.owned").font(.uDisplay(24, weight: .regular)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                } else {
                    (Text(verbatim: BVT.plusTitleA) + Text(verbatim: BVT.plusTitleB).foregroundColor(UPalette.goldLight))
                        .font(.uDisplay(28, weight: .regular)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    Text(verbatim: BVT.plusFree).font(.subheadline).foregroundStyle(UPalette.dim)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.bottom, 4)

            shop

            UCard {
                ULabel("u.plus.with")
                row("obj_shield", "u.plus.freeBlock", nil)
                row("obj_dial", "u.plus.rules", "u.plus.rulesSub")
                row("obj_infinity", "u.plus.focus", nil)
                row("obj_chart", "u.plus.history", nil)
                row("obj_leaf", "u.plus.report", "u.plus.reportSub")
            }
            legal
        }
        .manageSubscriptionsSheet(isPresented: $managing)
        .task { await plus.load() }
    }

    /// While selling, someone without Plus gets the paywall instead of this page (UnrotYouView), so
    /// here it is either "not on sale yet" or Plus already on, with Restore for a new iPhone.
    @ViewBuilder private var shop: some View {
        if !UnrotPlusStore.selling {
            note("u.plus.notYet")
        } else {
            if plus.active && plus.paid {
                UGoldButton(title: "u.plus.manage", systemImage: "creditcard", wide: true) { managing = true }
            }
            Button {
                guard !restoring else { return }
                restoring = true
                restored = false
                Task {
                    await plus.restore()
                    restoring = false
                    restored = true
                }
            } label: {
                HStack(spacing: 8) {
                    if restoring { ProgressView().controlSize(.small).tint(UPalette.goldLight) }
                    Text("u.plus.restore")
                }
                .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(restoring)
            .opacity(restoring ? 0.65 : 1)
            if restored { note("u.plus.restored") }
            note(plus.active && !plus.paid ? "u.plus.giftNote" : "u.plus.note")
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
                    .fixedSize(horizontal: false, vertical: true)
                if let detail {
                    Text(detail).font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 0)
        }
        .font(.subheadline)
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .accessibilityElement(children: .combine)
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
/// design/unlure-paywall-2026-12-06). With the hard paywall (`hard`) there is no Basic to
/// continue with: the paywall is the last page of setup, and "open offline for a day"
/// is the only way past it without a plan. Only shown while `UnrotPlusStore.selling` is on.
struct UnrotPlusOffer: View {
    let minutesADay: Int
    var startOnFree = false
    /// The hard paywall (owner, 10 Dec): no "Continue with Basic" behind the offer.
    var hard = false
    let onDone: () -> Void
    @State private var free = false

    var body: some View {
        Group {
            if hard {
                UnlurePaywall(minutesADay: minutesADay, hard: true, onFree: {
                    // Only reachable with no App Store connection: a day of benefit
                    // of the doubt (UnlureGate.grantPass), then setup is done.
                    UnlureGate.grantPass()
                    onDone()
                }, onDone: onDone)
            } else if free || startOnFree {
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
            kept("obj_leaf", "u.plus.reportSub", kept: false)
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

// MARK: - Plus locks: the key, its sheet, the free week reminder

/// Screenshots and checks only (Debug builds): `-unrot-plus-locks` makes the app behave as if Plus
/// were on sale and off, so every key, the key sheet and the reminder can be seen in the simulator.
enum UnlurePlusLocksDebug {
    #if DEBUG
    static let on = ProcessInfo.processInfo.arguments.contains("-unrot-plus-locks")
    #else
    static let on = false
    #endif
}

/// The words of the locks (English only, like `PWT`; Arabic is parked).
enum PKT {
    static func title(_ lock: PlusGate.Lock) -> String {
        switch lock {
        case .focusAgain: return lang("Focus again with Unlimited", de: "Wieder Fokus mit Unlimited")
        case .focusLonger: return lang("Longer focus is in Unlimited", de: "Längerer Fokus mit Unlimited")
        case .focusOpen: return lang("∞ and rounds are in Unlimited", de: "∞ und Runden mit Unlimited")
        case .focusCloses: return lang("Close more with Unlimited", de: "Mehr schließen mit Unlimited")
        case .focusSave: return lang("Saved focus is in Unlimited", de: "Fokus speichern mit Unlimited")
        case .history: return lang("All your history with Unlimited", de: "Dein ganzer Verlauf mit Unlimited")
        case .recap: return lang("Your Sunday report is in Unlimited", de: "Dein Sonntagsbericht mit Unlimited")
        }
    }

    static func line(_ lock: PlusGate.Lock) -> String {
        switch lock {
        case .focusAgain: return lang("Today's focus is done. Tomorrow brings another.", de: "Der Fokus für heute ist vorbei. Morgen gibt’s einen neuen.")
        case .focusLonger, .focusOpen: return lang("Basic focus runs up to 60 minutes.", de: "Fokus in Basis läuft bis zu 60 Minuten.")
        case .focusCloses: return lang("Basic focus closes your feeds.", de: "Fokus in Basis schließt deine Feeds.")
        case .focusSave: return lang("One tap starts it next time.", de: "Beim nächsten Mal startet er mit einem Tipp.")
        case .history: return lang("Basic shows this week.", de: "In Basis siehst du diese Woche.")
        case .recap: return lang("Last week, in one look.", de: "Die letzte Woche auf einen Blick.")
        }
    }

    static func tryFree(_ days: Int) -> String { lang("Try \(days) days", de: days == 1 ? "1 Tag testen" : "\(days) Tage testen") }
    static let seePlus = lang("See Unlimited", de: "Unlimited ansehen")
    static let notNow = lang("Not now", de: "Nicht jetzt")
    static let inPlus = lang("In Unlimited", de: "Mit Unlimited")
    static let reminderTitle = lang("Your trial", de: "Deine Testphase")
    static func reminderSub(_ days: Int) -> String { lang("All open, \(days) days", de: (days == 1 ? "Alles offen, 1 Tag" : "Alles offen, \(days) Tage")) }
    static let reminderSubAny = lang("All of Unlimited, while it lasts", de: "Ganz Unlimited, solange sie läuft")
    static let reminderOpen = lang("Open", de: "Öffnen")
    static let reminderClose = lang("Close", de: "Schließen")
}

/// The key that marks a Plus thing: the brass key object on a dark disc in a gold ring.
struct PlusKeyBadge: View {
    var size: CGFloat = 24

    var body: some View {
        ZStack {
            Circle().fill(Color(red: 0.105, green: 0.088, blue: 0.062))
            Circle().strokeBorder(LinearGradient(colors: [UPalette.goldLight, UPalette.goldDeep], startPoint: .top, endPoint: .bottom),
                                  lineWidth: max(1.2, size * 0.07))
            Image("obj_key").resizable().scaledToFit().padding(size * 0.15)
        }
        .frame(width: size, height: size)
        .shadow(color: .black.opacity(0.5), radius: 3, y: 2)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: PKT.inPlus))
    }
}

/// What a tap on a key opens: the object, one title, one line, the gold button, "Not now".
struct PlusKeySheet: View {
    let lock: PlusGate.Lock
    let onGo: () -> Void
    let onNotNow: () -> Void
    @ObservedObject private var plus = UnrotPlusStore.shared

    /// The longest free trial the store offers, or 0 (then "See Plus").
    private var trial: Int { plus.plans.filter { !$0.gift }.map(\.trialDays).max() ?? 0 }

    var body: some View {
        ZStack {
            Color(red: 0.090, green: 0.075, blue: 0.051).ignoresSafeArea()
            VStack(spacing: 10) {
                PWObject(art: "obj_key", size: 64).padding(.top, 18)
                Text(verbatim: PKT.title(lock)).font(.uDisplay(26)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text(verbatim: PKT.line(lock)).font(.subheadline).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                UGoldButtonV(title: trial > 0 ? PKT.tryFree(trial) : PKT.seePlus, action: onGo).padding(.top, 10)
                Button(action: onNotNow) {
                    Text(verbatim: PKT.notNow).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                        .frame(maxWidth: .infinity, minHeight: 46).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 22).padding(.bottom, 8)
        }
        .presentationDetents([.height(400)])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
        .task { await plus.load() }
    }
}

/// Hosts the key sheet and, after its gold button, the paywall (a remote one first when the build
/// has one, else the app's own). Never attach it to Help now, Breathe, a hard moment or a block page.
struct PlusKeyHost: ViewModifier {
    @Binding var lock: PlusGate.Lock?
    var minutesADay: Int = 0
    @State private var go = false
    @State private var paywall = false

    func body(content: Content) -> some View {
        content
            .sheet(item: $lock, onDismiss: {
                guard go else { return }
                go = false
                UnlureRemotePaywall.present(placement: .ruleLimit, onNative: { paywall = true }, onClosed: { _ in })
            }) { which in
                PlusKeySheet(lock: which, onGo: { go = true; lock = nil }, onNotNow: { lock = nil })
            }
            .fullScreenCover(isPresented: $paywall) {
                UnlurePaywall(minutesADay: minutesADay, onFree: { paywall = false }, onDone: { paywall = false })
            }
    }
}

extension View {
    /// The key sheet for `lock`, then the paywall.
    func plusKey(_ lock: Binding<PlusGate.Lock?>, minutesADay: Int = 0) -> some View {
        modifier(PlusKeyHost(lock: lock, minutesADay: minutesADay))
    }
}

/// Today's calm reminder after "Continue with Free": at most once a week, closable, never while
/// the glass is cracked (PlusGate.reminderShows). Nothing at all while Plus is not on sale.
struct PlusReminderCard: View {
    let now: Date
    let cracked: Bool
    var minutesADay: Int = 0
    @ObservedObject private var plus = UnrotPlusStore.shared
    @Environment(\.uTones) private var t
    @State private var paywall = false

    /// The longest free trial the store offers; 0 when the store was not asked yet.
    private var trial: Int { plus.plans.filter { !$0.gift }.map(\.trialDays).max() ?? 0 }

    var body: some View {
        Group {
            if UnrotPlusStore.locksApply && plus.reminderShows(now: now, cracked: cracked) {
                HStack(spacing: 12) {
                    UObjectWell(art: "obj_key", size: 40, inset: 5, corner: 11)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: PKT.reminderTitle).font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
                        Text(verbatim: trial > 0 ? PKT.reminderSub(trial) : PKT.reminderSubAny).font(.caption).foregroundStyle(t.mut)
                    }
                    Spacer(minLength: 0)
                    Button {
                        // Opened counts as closed for the week, once the paywall is gone.
                        UnlureRemotePaywall.present(placement: .plusPage, onNative: { paywall = true },
                                                    onClosed: { _ in withAnimation { plus.closeReminder() } })
                    } label: {
                        Text(verbatim: PKT.reminderOpen).font(.footnote.weight(.heavy)).foregroundStyle(UPalette.onGold)
                            .padding(.horizontal, 16).frame(minHeight: 34)
                            .background(UPalette.goldFill, in: Capsule())
                    }
                    .buttonStyle(UPressStyle())
                    Button { withAnimation { plus.closeReminder() } } label: {
                        Image(systemName: "xmark").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                            .frame(width: 32, height: 32).background(Color.white.opacity(0.06), in: Circle())
                    }
                    .accessibilityLabel(Text(verbatim: PKT.reminderClose))
                }
                .padding(14)
                .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.gold.opacity(0.35)) }
                .padding(.bottom, 8)
                .transition(.opacity)
            }
        }
        .fullScreenCover(isPresented: $paywall, onDismiss: { withAnimation { plus.closeReminder() } }) {
            UnlurePaywall(minutesADay: minutesADay, onFree: { paywall = false }, onDone: { paywall = false })
        }
    }
}
