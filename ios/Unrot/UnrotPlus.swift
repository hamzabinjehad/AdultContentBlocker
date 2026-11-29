import StoreKit
import SwiftUI

/// Unrot Plus on this iPhone: whether it is on, and the App Store behind it.
/// What is free and what is paid is decided in `PlusGate` (UnrotCore), never here.
///
/// The app never decides that someone has paid: it asks StoreKit which
/// purchases this Apple ID holds and writes the answer down, so Plus keeps
/// working offline.
///
/// Products to create in App Store Connect (ids are fixed here): an
/// auto-renewing group with `yearly` and `monthly`, and the non-consumable
/// `lifetime`. A free-trial introductory offer on the yearly plan is picked up
/// by itself and shown as "N days free".
@MainActor
final class UnrotPlusStore: ObservableObject {
    static let shared = UnrotPlusStore()

    static let yearly = "app.unrot.plus.yearly"
    static let monthly = "app.unrot.plus.monthly"
    static let lifetime = "app.unrot.plus.lifetime"
    private static let order = [yearly, monthly, lifetime]

    /// Purchases stay closed until the app has something paid to give. Today
    /// iPhone has no paid limit yet (Android's is the fourth app rule), so the
    /// page explains Plus and sells nothing. Turn this on with the first gate.
    static let selling = false

    /// A subscription seen by StoreKit is trusted this long without it.
    private static let grace: TimeInterval = 3 * 24 * 3600
    private enum Key { static let paidUntil = "unrot.plus.paidUntil"; static let lifetime = "unrot.plus.lifetime" }

    @Published private(set) var products: [Product] = []
    @Published private(set) var active: Bool
    @Published private(set) var reachable = true

    private let defaults: UserDefaults
    private var updates: Task<Void, Never>?

    init(defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) {
        self.defaults = defaults
        active = PlusGate.active(now: Date().timeIntervalSince1970,
                                 paidUntil: defaults.double(forKey: Key.paidUntil),
                                 lifetime: defaults.bool(forKey: Key.lifetime))
        guard Self.selling else { return }
        updates = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result { await transaction.finish() }
                await self?.refresh()
            }
        }
    }

    deinit { updates?.cancel() }

    func open(_ feature: PlusGate.Feature, have: Int = 0) -> Bool {
        PlusGate.open(feature, plus: active, have: have)
    }

    /// Prices from the App Store, then what this Apple ID owns.
    func load() async {
        guard Self.selling else { return }
        do {
            let found = try await Product.products(for: Self.order)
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
        active = PlusGate.active(now: now, paidUntil: defaults.double(forKey: Key.paidUntil), lifetime: forGood)
    }

    func buy(_ product: Product) async {
        guard let result = try? await product.purchase() else { return }
        if case .success(let verification) = result, case .verified(let transaction) = verification {
            await transaction.finish()
            await refresh()
        }
    }

    /// "Restore purchases": sign-in may be asked for by the system.
    func restore() async {
        try? await AppStore.sync()
        await refresh()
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
    @State private var picked = UnrotPlusStore.yearly

    private var offer: Product? { plus.products.first { $0.id == picked } ?? plus.products.first }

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
            if !plus.active { shop }
            legal
        }
        .task { await plus.load() }
    }

    @ViewBuilder private var shop: some View {
        if !UnrotPlusStore.selling {
            note("u.plus.notYet")
        } else if plus.products.isEmpty {
            note(plus.reachable ? "u.plus.loading" : "u.plus.noStore")
        } else {
            HStack(spacing: 10) {
                ForEach(plus.products, id: \.id) { product in plan(product) }
            }
            if let offer {
                let days = UnrotPlusStore.trialDays(offer)
                UGoldButton(title: days > 0 ? "u.plus.startTrial \(days)" : "u.plus.start", wide: true) {
                    Task { await plus.buy(offer) }
                }
            }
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

    private func plan(_ product: Product) -> some View {
        let selected = product.id == offer?.id
        let days = UnrotPlusStore.trialDays(product)
        return Button { picked = product.id } label: {
            VStack(alignment: .leading, spacing: 3) {
                Text(planName(product.id)).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                Text(verbatim: product.displayPrice).font(.footnote).foregroundStyle(UPalette.dim)
                if days > 0 {
                    Text("u.plus.trialDays \(days)").font(.caption2.weight(.bold)).foregroundStyle(UPalette.onGold)
                        .padding(.horizontal, 8).padding(.vertical, 3)
                        .background(UPalette.gold, in: Capsule())
                }
            }
            .padding(.horizontal, 12).padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: 76, alignment: .topLeading)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(selected ? UPalette.gold : UPalette.cardLine, lineWidth: selected ? 2 : 1)
            }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func planName(_ id: String) -> LocalizedStringKey {
        switch id {
        case UnrotPlusStore.yearly: return "u.plus.yearly"
        case UnrotPlusStore.monthly: return "u.plus.monthly"
        default: return "u.plus.lifetime"
        }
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

/// The offer after the seed is planted (design/unrot-premium-2026-11-25, screens
/// o_plus and o_free). Protection is already on, so nobody pays to be protected.
/// It uses the person's own number, puts Free and Plus side by side, says when a
/// trial would be charged, and "Continue with Free" is a real button. Saying no
/// leads to one calm screen: Free is theirs for good. Only shown while
/// `UnrotPlusStore.selling` is on, and it lists only what is really sold.
struct UnrotPlusOffer: View {
    let minutesADay: Int
    let onDone: () -> Void
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var picked = UnrotPlusStore.yearly
    @State private var free = false

    private var offer: Product? { plus.products.first { $0.id == picked } ?? plus.products.first }

    var body: some View {
        ZStack {
            UBackdrop(mood: .day)
            ScrollView {
                VStack(alignment: .leading, spacing: 12) { if free { freeKept } else { offerBody } }
                    .padding(.horizontal, 22).padding(.vertical, 18)
                    .frame(maxWidth: 560).frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .preferredColorScheme(.dark)
        .task { await plus.load() }
        .onReceive(plus.$active) { active in if active { onDone() } }
    }

    private func eyebrow(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.caption2.weight(.semibold)).tracking(1.4).textCase(.uppercase).foregroundStyle(UPalette.gold)
    }

    @ViewBuilder private var offerBody: some View {
        eyebrow("u.offer.eyebrow")
        Text("u.offer.title").font(.uDisplay(26, weight: .medium)).foregroundStyle(UPalette.ink)
            .fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
        let days = max(0, minutesADay) * 365 / 1440
        if days >= 1 {
            HStack(spacing: 14) {
                Text("u.offer.days \(days)").font(.uDisplay(30, weight: .medium)).foregroundStyle(UPalette.goldLight).lineLimit(1)
                Text("u.offer.daysBody \(UnrotFormat.short(minutes: minutesADay))").font(.caption).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, 16).padding(.vertical, 14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(UPalette.gold.opacity(0.12), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(UPalette.gold.opacity(0.38), lineWidth: 1) }
            .accessibilityElement(children: .combine)
        }
        // Free and Plus, side by side. Protection is ticked in both: it is never for sale.
        VStack(spacing: 0) {
            compare(nil, free: Text("u.offer.free"), plus: Text("u.offer.plus"), head: true)
            compare("u.offer.rowAdult", free: Text(Image(systemName: "checkmark")), plus: Text(Image(systemName: "checkmark")))
            compare("u.offer.rowBreathe", free: Text(Image(systemName: "checkmark")), plus: Text(Image(systemName: "checkmark")))
            compare("u.offer.rowLock", free: Text(Image(systemName: "checkmark")), plus: Text(Image(systemName: "checkmark")))
            compare("u.offer.rowRules", free: Text(verbatim: "3"), plus: Text("u.offer.all"))
            compare("u.offer.rowTrees", free: Text(verbatim: "–"), plus: Text("u.offer.soon"))
        }
        .background(UTones.of(.rest).card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.white.opacity(0.06), lineWidth: 1) }

        if plus.products.isEmpty {
            Text(plus.reachable ? "u.plus.loading" : "u.plus.noStore").font(.footnote).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity).multilineTextAlignment(.center)
        } else {
            HStack(spacing: 8) {
                ForEach(plus.products, id: \.id) { product in
                    let on = product.id == offer?.id, days = UnrotPlusStore.trialDays(product)
                    Button { picked = product.id } label: {
                        VStack(spacing: 2) {
                            Text(planName(product.id)).font(.caption.weight(.semibold)).foregroundStyle(on ? UPalette.ink : UPalette.dim)
                            Text(verbatim: product.displayPrice).font(.uDisplay(19, weight: .medium)).foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                                .lineLimit(1).minimumScaleFactor(0.7)
                            if days > 0 { Text("u.plus.trialDays \(days)").font(.caption2).foregroundStyle(UPalette.dim) }
                        }
                        .frame(maxWidth: .infinity).padding(.vertical, 12).padding(.horizontal, 6)
                        .background(on ? UPalette.gold.opacity(0.14) : UTones.of(.rest).card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(on ? UPalette.gold : Color.white.opacity(0.07), lineWidth: on ? 1.5 : 1) }
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            if let offer {
                let days = UnrotPlusStore.trialDays(offer)
                // When a trial would be charged, in the App Store's own price.
                if days > 0 {
                    HStack(alignment: .top) {
                        trialStop("u.offer.today", Text("u.offer.todaySub"), lit: true)
                        trialStop("u.offer.day \(days)", Text("u.offer.paySub \(offer.displayPrice)"), lit: false)
                    }
                }
                UGoldButton(title: days > 0 ? "u.plus.startTrial \(days)" : "u.plus.start", wide: true) { Task { await plus.buy(offer) } }
            }
        }
        // A real button, the same size as the offer's: saying no is as easy as saying yes.
        Button { free = true } label: {
            Text("u.offer.continueFree").font(.headline).foregroundStyle(UPalette.ink)
                .frame(maxWidth: .infinity, minHeight: 54)
                .background(Color.white.opacity(0.08), in: Capsule())
        }
        .buttonStyle(UPressStyle())
        Text("u.plus.note").font(.caption).foregroundStyle(UPalette.dim).multilineTextAlignment(.center).frame(maxWidth: .infinity)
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
        Button("u.offer.again") { free = false }
            .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight).frame(maxWidth: .infinity, minHeight: 44)
    }

    private func compare(_ label: LocalizedStringKey?, free: Text, plus: Text, head: Bool = false) -> some View {
        HStack(spacing: 0) {
            (label.map { Text($0) } ?? Text(verbatim: "")).font(.subheadline).foregroundStyle(UPalette.ink)
                .frame(maxWidth: .infinity, alignment: .leading).padding(.leading, 14).padding(.vertical, 11)
            free.font(head ? .caption2.weight(.semibold) : .subheadline).textCase(head ? .uppercase : nil).foregroundStyle(UPalette.dim)
                .frame(width: 64)
            plus.font(head ? .caption2.weight(.semibold) : .subheadline.weight(.semibold)).textCase(head ? .uppercase : nil).foregroundStyle(UPalette.goldLight)
                .frame(width: 84).frame(maxHeight: .infinity).background(UPalette.gold.opacity(0.09))
        }
        .overlay(alignment: .top) { if !head { Color.white.opacity(0.06).frame(height: 1) } }
        .accessibilityElement(children: .combine)
    }

    private func trialStop(_ title: LocalizedStringKey, _ sub: Text, lit: Bool) -> some View {
        VStack(spacing: 3) {
            Circle().fill(lit ? UPalette.gold : UTones.of(.rest).track).frame(width: 14, height: 14)
            Text(title).font(.footnote.weight(.semibold)).foregroundStyle(UPalette.ink)
            sub.font(.caption2).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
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

    private func planName(_ id: String) -> LocalizedStringKey {
        switch id {
        case UnrotPlusStore.monthly: return "u.plus.monthly"
        case UnrotPlusStore.lifetime: return "u.plus.lifetime"
        default: return "u.plus.yearly"
        }
    }
}

