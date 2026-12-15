import StoreKit
import SwiftUI

// MARK: - Which paywall, from where

/// The person's paywall, fixed the first time it is read (BUILD.md, "how a person is placed").
/// Without RevenueCat in the build there is no offering metadata, so it is the local split:
/// an anonymous random number made once per install, never sent anywhere. When RevenueCat is
/// added, its current offering's metadata goes in as `remote`; missing keys keep the split.
enum UnlurePaywallPlacement {
    private enum Key {
        static let roll = "unlure.paywall.roll"
        // ".f": a new key, so test phones that stored an old design see F too (11 Dec).
        static let design = "unlure.paywall.design.f"
        static let plans = "unlure.paywall.plans"
        static let gift = "unlure.paywall.gift"
    }

    static func current(remote: [String: String] = [:],
                        defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) -> PaywallPlacement {
        #if DEBUG
        if let forced = UnlurePaywallDebug.placement { return forced }
        #endif
        if let design = defaults.string(forKey: Key.design).flatMap(PaywallPlacement.Design.init(rawValue:)),
           let plans = defaults.string(forKey: Key.plans).flatMap(PaywallPlacement.Plans.init(rawValue:)),
           let gift = defaults.string(forKey: Key.gift).flatMap(PaywallPlacement.Gift.init(rawValue:)) {
            return PaywallPlacement(design: design, plans: plans, gift: gift)
        }
        if defaults.object(forKey: Key.roll) == nil { defaults.set(Int(UInt32.random(in: .min ... .max)), forKey: Key.roll) }
        let placed = PaywallPlacement.resolve(remote: remote, roll: UInt32(truncatingIfNeeded: defaults.integer(forKey: Key.roll)))
        // Written down at once, so a person never sees two designs.
        defaults.set(placed.design.rawValue, forKey: Key.design)
        defaults.set(placed.plans.rawValue, forKey: Key.plans)
        defaults.set(placed.gift.rawValue, forKey: Key.gift)
        return placed
    }
}

/// Screenshots and checks only (Debug builds): launch arguments that open a paywall at launch and
/// force its arm, e.g. `-UnlurePaywallDesign B -UnlurePaywallPlans wy -UnlurePaywallDemo YES`.
/// `-UnlurePaywallShow` picks the screen: `paywall` (the default once a design is given), `exit`,
/// `all`, `on`, `free`, `gift`, `giftEnd` or `card` (Today's gift card); `-UnlurePaywallGift
/// store|nocard` picks the gift. `-UnlurePaywallDemo YES` shows sample plans instead of asking the
/// App Store (a simulator launched without Xcode has no StoreKit configuration).
enum UnlurePaywallDebug {
    #if DEBUG
    private static var args: UserDefaults { .standard }
    static var show: String? {
        args.string(forKey: "UnlurePaywallShow") ?? (args.string(forKey: "UnlurePaywallDesign") != nil ? "paywall" : nil)
    }
    static var forced: Bool { show != nil }
    static var demo: Bool { args.bool(forKey: "UnlurePaywallDemo") }
    static var placement: PaywallPlacement? {
        guard forced else { return nil }
        let design = args.string(forKey: "UnlurePaywallDesign").flatMap(PaywallPlacement.Design.init(rawValue:)) ?? .a
        let plans = args.string(forKey: "UnlurePaywallPlans").flatMap(PaywallPlacement.Plans.init(rawValue:)) ?? .ym
        let gift = args.string(forKey: "UnlurePaywallGift").flatMap(PaywallPlacement.Gift.init(rawValue:)) ?? .store
        return PaywallPlacement(design: design, plans: plans, gift: gift)
    }
    #else
    static let forced = false
    #endif
}

// MARK: - A plan, in the store's own prices

/// One plan as the paywall shows it. Every amount is the App Store's: `displayPrice` as it is,
/// and shares of `price` ("€2.50 a month", "save 54%") in the product's own currency format.
struct PlusPlan: Identifiable, Equatable {
    enum Kind { case yearly, monthly, weekly, lifetime }

    let id: String
    let kind: Kind
    /// One of the gift products (a month free through the store); never on the normal paywall.
    let gift: Bool
    let displayPrice: String
    let price: Decimal
    let format: Decimal.FormatStyle.Currency
    /// Free days this Apple ID can still get with it, or 0.
    let trialDays: Int
    let product: Product?

    init(_ product: Product, trialDays: Int) {
        self.init(id: product.id, displayPrice: product.displayPrice, price: product.price,
                  format: product.priceFormatStyle, trialDays: trialDays, product: product)
    }

    private init(id: String, displayPrice: String, price: Decimal, format: Decimal.FormatStyle.Currency,
                 trialDays: Int, product: Product?) {
        self.id = id
        self.gift = UnrotPlusStore.gifts.contains(id)
        switch id {
        case UnrotPlusStore.yearly, UnrotPlusStore.yearlyGift: kind = .yearly
        case UnrotPlusStore.monthly, UnrotPlusStore.monthlyGift: kind = .monthly
        case UnrotPlusStore.weekly: kind = .weekly
        default: kind = .lifetime
        }
        // A German reader sees the store's amount and currency written the German way ("29,99 €").
        self.displayPrice = AppLanguage.german ? price.formatted(format.locale(Locale(identifier: "de_DE"))) : displayPrice
        self.price = price
        self.format = format
        self.trialDays = trialDays
        self.product = product
    }

    static func == (a: PlusPlan, b: PlusPlan) -> Bool { a.id == b.id && a.trialDays == b.trialDays && a.displayPrice == b.displayPrice }

    /// The price split `parts` ways (a year in 12 months or 52 weeks), in the store's currency.
    func share(_ parts: Int) -> String { (price / Decimal(parts)).formatted(AppLanguage.german ? format.locale(Locale(identifier: "de_DE")) : format) }

    var name: String {
        switch kind {
        case .yearly: return PWT.yearly
        case .monthly: return PWT.monthly
        case .weekly: return PWT.weekly
        case .lifetime: return PWT.once
        }
    }

    var per: String {
        switch kind {
        case .yearly: return PWT.perYear
        case .monthly: return PWT.perMonth
        case .weekly: return PWT.perWeek
        case .lifetime: return PWT.perOnce
        }
    }

    /// "€29.99 a year".
    var priceWithPeriod: String {
        switch kind {
        case .yearly: return PWT.priceYear(displayPrice)
        case .monthly: return PWT.priceMonth(displayPrice)
        case .weekly: return PWT.priceWeek(displayPrice)
        case .lifetime: return displayPrice
        }
    }

    /// The line under the button, always shown (BUILD.md, "Terms line").
    var terms: String {
        if kind == .lifetime { return PWT.termsOnce(displayPrice) }
        guard trialDays > 0 else { return PWT.termsNow(priceWithPeriod) }
        let free = kind == .weekly && trialDays == 7 && !gift ? PWT.firstWeek : PWT.daysFree(trialDays)
        return PWT.termsTrial(free, priceWithPeriod)
    }

    #if DEBUG
    /// The mockup's proposed prices, for screenshots only (`-UnlurePaywallDemo YES`); never in a release build.
    static let demo: [PlusPlan] = {
        let euro = Decimal.FormatStyle.Currency(code: "EUR", locale: Locale(identifier: "en_IE"))
        func plan(_ id: String, _ price: String, trial: Int) -> PlusPlan {
            let value = Decimal(string: price) ?? 0
            return PlusPlan(id: id, displayPrice: value.formatted(euro), price: value, format: euro, trialDays: trial, product: nil)
        }
        return [plan(UnrotPlusStore.yearly, "29.99", trial: 3), plan(UnrotPlusStore.monthly, "4.99", trial: 3),
                plan(UnrotPlusStore.weekly, "1.25", trial: 7), plan(UnrotPlusStore.lifetime, "59.99", trial: 0),
                plan(UnrotPlusStore.yearlyGift, "29.99", trial: 30), plan(UnrotPlusStore.monthlyGift, "4.99", trial: 30)]
    }()
    #endif
}

/// Which plans a paywall shows, and the small line and badge of each (index.html `plans()`).
struct PlanRow: Identifiable {
    let plan: PlusPlan
    let sub: String
    let badge: String?
    var id: String { plan.id }

    /// The normal plans for a plan pair, first one picked; a plan the store did not return is left out.
    static func pair(_ pair: PaywallPlacement.Plans, from all: [PlusPlan]) -> [PlanRow] {
        let normal = all.filter { !$0.gift }
        func find(_ kind: PlusPlan.Kind) -> PlusPlan? { normal.first { $0.kind == kind } }
        let year = find(.yearly), month = find(.monthly), week = find(.weekly)
        let kinds: [PlusPlan?]
        switch pair {
        case .ym: kinds = [year, month]
        case .wy: kinds = [week, year]
        case .my: kinds = [month, year]
        case .yw: kinds = [year, week]
        }
        return kinds.compactMap { $0 }.map { row($0, in: pair, month: month, week: week) }
    }

    /// Yearly, monthly, weekly and once, for "All plans".
    static func all(from plans: [PlusPlan]) -> [PlanRow] {
        let normal = plans.filter { !$0.gift }
        let month = normal.first { $0.kind == .monthly }, week = normal.first { $0.kind == .weekly }
        return normal.map { row($0, in: .ym, month: month, week: week) }
    }

    /// The gift's two plans (a month free through the store), yearly first.
    static func gift(from plans: [PlusPlan]) -> [PlanRow] {
        plans.filter(\.gift).sorted { $0.kind == .yearly && $1.kind != .yearly }.map { plan in
            plan.kind == .yearly
                ? PlanRow(plan: plan, sub: PWT.thenAMonth(plan.share(12)), badge: plan.trialDays >= 28 ? PWT.monthFreeBadge : nil)
                : PlanRow(plan: plan, sub: plan.trialDays >= 28 ? PWT.monthFree : PWT.daysFree(plan.trialDays), badge: nil)
        }
    }

    private static func row(_ plan: PlusPlan, in pair: PaywallPlacement.Plans, month: PlusPlan?, week: PlusPlan?) -> PlanRow {
        let trial = plan.trialDays
        switch plan.kind {
        case .yearly:
            switch pair {
            case .wy:
                let save = week.map { PlusPrices.savePercent(longer: plan.price, shorter: $0.price, periods: 52) } ?? 0
                return PlanRow(plan: plan, sub: save > 0 ? PWT.aWeekSave(plan.share(52), save) : PWT.aWeek(plan.share(52)), badge: nil)
            case .my:
                let save = month.map { PlusPrices.savePercent(longer: plan.price, shorter: $0.price, periods: 12) } ?? 0
                return PlanRow(plan: plan, sub: save > 0 ? PWT.saveMonth(save, plan.share(12)) : PWT.aMonth(plan.share(12)), badge: nil)
            case .yw:
                return PlanRow(plan: plan, sub: PWT.aWeek(plan.share(52)), badge: trial > 0 ? PWT.daysFreeBadge(trial) : nil)
            case .ym:
                return PlanRow(plan: plan, sub: PWT.aMonth(plan.share(12)), badge: trial > 0 ? PWT.daysFreeBadge(trial) : nil)
            }
        case .monthly:
            return PlanRow(plan: plan, sub: trial > 0 ? PWT.daysFree(trial) : PWT.stopAnyMonth,
                           badge: pair == .my && trial > 0 ? PWT.daysFreeBadge(trial) : nil)
        case .weekly:
            let sub = trial == 7 ? PWT.weekFree : trial > 0 ? PWT.daysFree(trial) : PWT.stopAnyWeek
            let badge = (pair == .wy || pair == .yw) && trial > 0 ? (trial == 7 ? PWT.weekFreeBadge : PWT.daysFreeBadge(trial)) : nil
            return PlanRow(plan: plan, sub: sub, badge: badge)
        case .lifetime:
            return PlanRow(plan: plan, sub: PWT.onceSub, badge: nil)
        }
    }
}

// MARK: - The look (index.html's night page)

/// The mockup's colours: a near-black page, brass gold, warm ink.
enum PW {
    static let ink = Color(red: 0.953, green: 0.918, blue: 0.847)          // #f3ead8
    static let ink2 = ink.opacity(0.74)
    static let ink3 = ink.opacity(0.56)
    static let gold = UPalette.gold                                          // #e7c684
    static let gold2 = Color(red: 0.937, green: 0.839, blue: 0.627)         // #efd6a0
    static let goldInk = UPalette.onGold                                     // #1c1404
    static let edge = Color(red: 1, green: 0.941, blue: 0.824).opacity(0.09)
    static let card = Color(red: 0.078, green: 0.078, blue: 0.082)          // #141415
    static let sheet = Color(red: 0.082, green: 0.082, blue: 0.086)         // #151516
    static let lit = LinearGradient(colors: [Color(red: 0.106, green: 0.106, blue: 0.110), Color(red: 0.071, green: 0.071, blue: 0.075)],
                                    startPoint: .top, endPoint: .bottom)
    static let cta = LinearGradient(colors: [Color(red: 0.949, green: 0.843, blue: 0.612), Color(red: 0.859, green: 0.706, blue: 0.416)],
                                    startPoint: .top, endPoint: .bottom)

    /// A serif title whose `em` part is slanted and gold.
    static func title(_ full: String, em: String?) -> Text {
        guard let em, let range = full.range(of: em) else { return Text(full) }
        return Text(full[..<range.lowerBound]) + Text(full[range]).italic().foregroundColor(gold2) + Text(full[range.upperBound...])
    }

    static func day(_ date: Date) -> String {
        date.formatted(.dateTime.day().month(.abbreviated).locale(AppLanguage.german ? Locale(identifier: "de_DE") : .current))
    }
}

/// The page behind every paywall: near black with a brass light from above that
/// slowly breathes, so the premium page never feels frozen.
struct PWBackdrop: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var breathe = false

    var body: some View {
        ZStack {
            UPalette.base
            RadialGradient(colors: [PW.gold.opacity(breathe ? 0.17 : 0.10), .clear], center: UnitPoint(x: 0.5, y: -0.05), startRadius: 0, endRadius: 420)
            RadialGradient(colors: [PW.gold.opacity(breathe ? 0.05 : 0.015), .clear], center: UnitPoint(x: 0.5, y: 1.1), startRadius: 0, endRadius: 320)
        }
        .ignoresSafeArea()
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 5.5).repeatForever(autoreverses: true)) { breathe = true }
        }
    }
}

struct PWTitle: View {
    let text: String
    var em: String? = nil
    var size: CGFloat = 27
    var leading = false

    var body: some View {
        PW.title(text, em: em)
            .font(.uDisplay(size, weight: .regular))
            .foregroundStyle(PW.ink)
            .multilineTextAlignment(leading ? .leading : .center)
            .frame(maxWidth: .infinity, alignment: leading ? .leading : .center)
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityAddTraits(.isHeader)
    }
}

struct PWEyebrow: View {
    let text: String
    var body: some View {
        Text(text).font(.caption.weight(.medium)).tracking(2.2).textCase(.uppercase).foregroundStyle(PW.gold)
            .frame(maxWidth: .infinity)
    }
}

struct PWLine: View {
    let text: String
    var color: Color = PW.ink2
    var body: some View {
        Text(text).font(.subheadline).foregroundStyle(color).multilineTextAlignment(.center)
            .frame(maxWidth: .infinity).fixedSize(horizontal: false, vertical: true)
    }
}

/// A brass object in its own soft glow. Unless it carries its own motion (`calm`),
/// it floats gently and its glow breathes — the small life a premium page has.
struct PWObject: View {
    let art: String
    var size: CGFloat = 62
    /// The gift's swing and the key's turn animate themselves; they stay calm here.
    var calm = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var drift = false

    var body: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [PW.gold.opacity(calm ? 0.22 : (drift ? 0.30 : 0.20)), .clear], center: .center, startRadius: 0, endRadius: size * 1.4))
                .frame(width: size * 2.8, height: size * 2.8)
            Image(art).resizable().scaledToFit().frame(width: size, height: size)
                .shadow(color: .black.opacity(0.6), radius: 8, y: 8)
                .offset(y: calm ? 0 : (drift ? -4 : 4))
        }
        .frame(height: size * 1.25)
        .accessibilityHidden(true)
        .onAppear {
            guard !calm, !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.8).repeatForever(autoreverses: true)) { drift = true }
        }
    }
}

/// A soft band of light that sweeps across a gold surface every few seconds —
/// the paywall's quiet shimmer. The caller clips it to its own shape.
struct PWShimmerBand: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var sweep = false

    var body: some View {
        GeometryReader { geo in
            Rectangle()
                .fill(LinearGradient(colors: [.clear, Color.white.opacity(0.28), .clear], startPoint: .leading, endPoint: .trailing))
                .frame(width: max(geo.size.width * 0.5, 56))
                .rotationEffect(.degrees(18))
                .offset(x: sweep ? geo.size.width : -geo.size.width)
        }
        .allowsHitTesting(false)
        .task {
            guard !reduceMotion else { return }
            // Out at both ends: resetting to the start is invisible, so the sweep
            // can pause and always run the same way.
            while !Task.isCancelled {
                withAnimation(.easeInOut(duration: 1.2)) { sweep = true }
                try? await Task.sleep(nanoseconds: 1_300_000_000)
                sweep = false
                try? await Task.sleep(nanoseconds: 3_400_000_000)
            }
        }
    }
}

/// Sections rise and fade in one after another when the page opens.
struct PWRise: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let index: Int
    let shown: Bool
    func body(content: Content) -> some View {
        content
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 14)
            .animation(reduceMotion ? nil : .spring(response: 0.6, dampingFraction: 0.92).delay(min(Double(index) * 0.08, 0.56)), value: shown)
    }
}

extension View {
    func pwRise(_ index: Int, _ shown: Bool) -> some View { modifier(PWRise(index: index, shown: shown)) }
}

/// One quiet burst of gold rings, played once behind the key when Plus comes on.
struct PWBloom: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var bloom = false

    var body: some View {
        ZStack {
            ForEach(0 ..< 3, id: \.self) { i in
                Circle()
                    .strokeBorder(PW.gold.opacity(0.45), lineWidth: 2)
                    .frame(width: 90, height: 90)
                    .scaleEffect(bloom ? CGFloat(2.0 + Double(i) * 0.55) : 0.4)
                    .opacity(bloom ? 0 : 0.7)
                    .animation(reduceMotion ? nil : .easeOut(duration: 1.5).delay(Double(i) * 0.18), value: bloom)
            }
        }
        .allowsHitTesting(false)
        .onAppear { bloom = true }
    }
}

/// The one gold action.
struct PWButton: View {
    let title: String
    var chevron = false
    var busy = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if busy { ProgressView().tint(PW.goldInk) } else {
                    Text(title).font(.headline)
                    if chevron { Text(verbatim: "›").font(.headline).accessibilityHidden(true) }
                }
            }
            .foregroundStyle(PW.goldInk)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background {
                Capsule()
                    .fill(PW.cta)
                    .overlay { if !busy { PWShimmerBand() } }
                    .clipShape(Capsule())
            }
            .overlay { Capsule().strokeBorder(LinearGradient(colors: [Color.white.opacity(0.5), .clear], startPoint: .top, endPoint: .center)) }
            .shadow(color: PW.gold.opacity(0.45), radius: 14, y: 8)
        }
        .buttonStyle(UPressStyle())
        .disabled(busy)
    }
}

/// The quiet second action ("Continue with Free", "Not now"): as easy to press as the gold one.
struct PWQuiet: View {
    let title: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title).font(.subheadline.weight(.medium)).foregroundStyle(PW.ink2)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: 46).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct PWFine: View {
    let text: String
    var body: some View {
        Text(text).font(.caption).foregroundStyle(PW.ink3).multilineTextAlignment(.center)
            .frame(maxWidth: .infinity).fixedSize(horizontal: false, vertical: true)
    }
}

/// A plan as a row: the round mark, the name with its badge and line, the price on the right.
struct PWPlanCard: View {
    let row: PlanRow
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Circle().strokeBorder(selected ? PW.gold : PW.ink3, lineWidth: selected ? 6 : 1.5)
                    .frame(width: 22, height: 22)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(row.plan.name).font(.callout.weight(.medium)).foregroundStyle(PW.ink)
                        if let badge = row.badge {
                            Text(badge).font(.caption2.weight(.bold)).tracking(0.4).foregroundStyle(PW.goldInk)
                                .padding(.horizontal, 7).padding(.vertical, 3)
                                .background(PW.gold, in: RoundedRectangle(cornerRadius: 6, style: .continuous))
                        }
                    }
                    Text(row.sub).font(.caption).foregroundStyle(PW.ink3)
                }
                Spacer(minLength: 8)
                VStack(alignment: .trailing, spacing: 2) {
                    Text(row.plan.displayPrice).font(.body.weight(.semibold)).foregroundStyle(PW.ink).lineLimit(1)
                    Text(row.plan.per).font(.caption).foregroundStyle(PW.ink3)
                }
            }
            .padding(.horizontal, 15).padding(.vertical, 13)
            .background {
                RoundedRectangle(cornerRadius: 17, style: .continuous)
                    .fill(selected ? AnyShapeStyle(LinearGradient(colors: [Color(red: 0.114, green: 0.102, blue: 0.078), Color(red: 0.078, green: 0.075, blue: 0.071)],
                                                                  startPoint: .top, endPoint: .bottom))
                                   : AnyShapeStyle(PW.card))
            }
            .overlay {
                RoundedRectangle(cornerRadius: 17, style: .continuous)
                    .strokeBorder(selected ? PW.gold.opacity(0.85) : PW.edge, lineWidth: selected ? 1.5 : 1)
            }
            .shadow(color: PW.gold.opacity(selected ? 0.22 : 0), radius: 10, y: 4)
            .animation(.spring(response: 0.35, dampingFraction: 0.85), value: selected)
            .contentShape(RoundedRectangle(cornerRadius: 17, style: .continuous))
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected ? [.isSelected, .isButton] : .isButton)
    }
}

/// A plan as a tile, for two side by side (design F): the badge on the edge, the price large,
/// what it is a week under it.
struct PWPlanTile: View {
    let plan: PlusPlan
    let sub: String
    let badge: String?
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 4) {
                Text(plan.name).font(.caption.weight(.semibold)).tracking(0.6).textCase(.uppercase).foregroundStyle(selected ? PW.gold2 : PW.ink3)
                Text(plan.displayPrice).font(.title3.weight(.semibold)).foregroundStyle(PW.ink).lineLimit(1).minimumScaleFactor(0.7)
                Text(sub).font(.caption).foregroundStyle(PW.ink3).lineLimit(2)
            }
            .padding(.horizontal, 14).padding(.top, badge == nil ? 16 : 22).padding(.bottom, 16)
            .frame(maxWidth: .infinity, minHeight: 108, alignment: .topLeading)
            .background {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(selected ? AnyShapeStyle(LinearGradient(colors: [Color(red: 0.16, green: 0.135, blue: 0.09), Color(red: 0.09, green: 0.08, blue: 0.07)], startPoint: .top, endPoint: .bottom))
                                   : AnyShapeStyle(PW.card))
            }
            .overlay {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(selected ? PW.gold : PW.edge, lineWidth: selected ? 2 : 1)
            }
            .overlay(alignment: .topLeading) {
                if let badge {
                    Text(badge).font(.caption2.weight(.bold)).tracking(0.5).foregroundStyle(PW.goldInk)
                        .padding(.horizontal, 9).padding(.vertical, 4)
                        .background(PW.gold, in: Capsule())
                        .offset(x: 12, y: -10)
                }
            }
            .shadow(color: PW.gold.opacity(selected ? 0.25 : 0), radius: 12, y: 6)
            .animation(.spring(response: 0.35, dampingFraction: 0.85), value: selected)
            .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected ? [.isSelected, .isButton] : .isButton)
    }
}

/// What Unlimited holds today on iPhone, and only that: unlimited Focus, all your history and
/// the Sunday report. Every benefit on this screen is a working part of the product.
struct PWFeatures: View {
    /// The hard paywall has no free tier, so the "Basic: …" notes stay off it.
    var hard = false

    var body: some View {
        VStack(spacing: 12) {
            VStack(spacing: 0) {
                row("obj_infinity", PWT.featFocus, hard ? nil : PWT.featFocusSub)
                Divider().overlay(PW.edge)
                row("obj_chart", PWT.featHistory, hard ? nil : PWT.featHistorySub)
                Divider().overlay(PW.edge)
                row("obj_bell", PWT.featReport, nil)
            }
            .padding(.horizontal, 14)
            .background(PW.lit, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(PW.edge) }
        }
        .frame(maxWidth: .infinity)
    }

    private func row(_ art: String, _ title: String, _ free: String?) -> some View {
        HStack(spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 32, height: 32)
                .shadow(color: .black.opacity(0.6), radius: 4, y: 3).accessibilityHidden(true)
            Text(title).font(.callout.weight(.medium)).foregroundStyle(PW.ink)
            Spacer(minLength: 8)
            if let free { Text(free).font(.caption).foregroundStyle(PW.ink3) }
        }
        .frame(minHeight: 48)
        .accessibilityElement(children: .combine)
    }
}

/// A day-by-day line: a brass mark per stop, joined by a gold thread. The first
/// stop — today — carries a slow pulse, a quiet "you are here".
struct PWTimeline: View {
    struct Stop: Identifiable { let art: String; let title: String; let sub: String; var id: String { title } }
    let stops: [Stop]
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var pulse = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(stops.enumerated()), id: \.element.id) { index, stop in
                HStack(alignment: .top, spacing: 12) {
                    ZStack {
                        Circle().fill(Color(red: 0.141, green: 0.122, blue: 0.082))
                        Circle().strokeBorder(PW.gold.opacity(0.75), lineWidth: 1.5)
                        if index == 0, !reduceMotion {
                            Circle().strokeBorder(PW.gold.opacity(0.8), lineWidth: 1.5)
                                .scaleEffect(pulse ? 1.9 : 1)
                                .opacity(pulse ? 0 : 0.7)
                                .animation(.easeOut(duration: 1.6).repeatForever(autoreverses: false), value: pulse)
                        }
                        Image(stop.art).resizable().scaledToFit().padding(5)
                    }
                    .frame(width: 28, height: 28)
                    .background(alignment: .top) {
                        if index < stops.count - 1 {
                            LinearGradient(colors: [PW.gold.opacity(0.7), PW.gold.opacity(0.15)], startPoint: .top, endPoint: .bottom)
                                .frame(width: 2, height: 52).offset(y: 26)
                        }
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text(stop.title).font(.subheadline.weight(.medium)).foregroundStyle(PW.ink)
                        Text(stop.sub).font(.caption).foregroundStyle(PW.ink2).fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.bottom, index < stops.count - 1 ? 16 : 0)
                .accessibilityElement(children: .combine)
            }
        }
        .padding(16)
        .background(PW.lit, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(PW.edge) }
        .onAppear { if !reduceMotion { pulse = true } }
    }
}

/// Restore · Terms · Privacy, and "All plans" where the page has it. Terms and Privacy show only
/// once their pages exist (`UnlureLinks`).
struct PWLinks: View {
    var allPlans: (() -> Void)? = nil
    let restore: () -> Void

    var body: some View {
        HStack(spacing: 16) {
            if let allPlans { Button(PWT.allPlans, action: allPlans) }
            Button(PWT.restore, action: restore)
            if let terms = UnlureLinks.url(UnlureLinks.terms) { Link(destination: terms) { Text(PWT.terms) } }
            if let privacy = UnlureLinks.url(UnlureLinks.privacy) { Link(destination: privacy) { Text(PWT.privacy) } }
        }
        .buttonStyle(.plain)
        .font(.caption).foregroundStyle(PW.ink3)
        .frame(maxWidth: .infinity, minHeight: 36)
    }
}

// MARK: - The paywall

/// Unlure Plus's paywall (design/unlure-paywall-2026-12-06), in the person's arm: design A–D,
/// the plan pair, and the exit sheet that goes with it. Shown at the end of setup and from the
/// Plus row in You, never on an urge, block, Breathe or Help screen. Also draws the gift's
/// screens (`Screen`), which share its plans, its button and "Plus is on".
struct UnlurePaywall: View {
    enum Screen: Equatable { case paywall, giftStore, giftNoCard, giftEnd }
    enum Overlay: Equatable { case exit, all, cantPay }

    var screen: Screen = .paywall
    /// The person's own feed minutes a day, for "N days a year"; 0 when unknown.
    var minutesADay: Int = 0
    /// The hard paywall (owner, 10 Dec): no "Continue with Basic" anywhere. The only
    /// quiet way out is the offline pass, and only while the App Store cannot be reached.
    var hard = false
    /// "Continue with Basic" or "Keep Basic" — the offline pass in a hard paywall.
    let onFree: () -> Void
    /// Closed after Plus came on, or "Not now".
    let onDone: () -> Void
    /// "Add a rule" after Plus came on, where the host can open the rule editor.
    var onAddRule: (() -> Void)? = nil

    @ObservedObject private var plus = UnrotPlusStore.shared
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var placement = UnlurePaywallPlacement.current()
    @State private var picked: String?
    @State private var page = 0
    @State private var overlay: Overlay?
    @State private var on = false
    @State private var busy = false
    @State private var note: String?
    @State private var shown = false
    /// The store has not answered for a while (design F says so and offers to ask again).
    @State private var stalled = false

    // MARK: Plans

    private var rows: [PlanRow] {
        switch screen {
        case .giftStore:
            // No gift offer in the store: the normal trial plans instead.
            let gift = PlanRow.gift(from: plus.plans)
            return gift.isEmpty ? PlanRow.pair(.ym, from: plus.plans) : gift
        case .giftEnd: return PlanRow.pair(.ym, from: plus.plans)
        default: return PlanRow.pair(placement.plans, from: plus.plans)
        }
    }
    private var allRows: [PlanRow] { PlanRow.all(from: plus.plans) }
    private var chosen: PlusPlan? {
        (allRows + rows).first { $0.plan.id == picked }?.plan ?? rows.first?.plan
    }
    private var trial: Int { chosen?.trialDays ?? 0 }
    private var days: Int { PlusPrices.daysAYear(minutesADay: minutesADay) }

    var body: some View {
        ZStack {
            PWBackdrop()
            if on { plusOn.transition(.opacity) } else { pages }
            if let overlay { sheet(overlay) }
            if let note {
                Text(note).font(.footnote).foregroundStyle(PW.gold2)
                    .padding(.horizontal, 16).padding(.vertical, 12)
                    .background(Color(red: 0.149, green: 0.137, blue: 0.114), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 24).padding(.horizontal, 20)
                    .transition(.opacity)
            }
        }
        .preferredColorScheme(.dark)
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .task {
            await plus.load()
            #if DEBUG
            switch UnlurePaywallDebug.show {
            case "exit": overlay = .exit
            case "all": overlay = .all
            case "on": on = true
            default: break
            }
            #endif
        }
        .onAppear { withAnimation(reduceMotion ? nil : .easeOut(duration: 0.6)) { shown = true } }
    }

    // MARK: Pages

    @ViewBuilder private var pages: some View {
        GeometryReader { geo in
            ScrollView {
                VStack(spacing: 0) {
                    content
                }
                .padding(.horizontal, 22).padding(.top, 14).padding(.bottom, 10)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity, minHeight: geo.size.height, alignment: .top)
            }
            .scrollIndicators(.hidden)
        }
        .overlay(alignment: .topTrailing) {
            if closeShown {
                Button { close() } label: {
                    Image(systemName: "xmark").font(.body.weight(.medium)).foregroundStyle(PW.ink3)
                        .frame(width: 44, height: 44).contentShape(Rectangle())
                }
                .accessibilityLabel(Text(PWT.close))
                .padding(.trailing, 10)
            }
        }
    }

    /// The table (A) has no ✕ in the mockup: "Continue with Free" is its way out.
    private var closeShown: Bool { !(screen == .paywall && placement.design == .a) && screen != .giftEnd }

    @ViewBuilder private var content: some View {
        switch screen {
        case .paywall:
            switch placement.design {
            case .a: designA
            case .b: designB(title: PWT.bTitle, em: PWT.bTitleEm, go: PWT.next)
            case .c: if page == 0 { designC } else { designB(title: PWT.cTitle2, em: PWT.cTitle2Em, go: PWT.cGo) }
            case .d: designD
            case .e: designE
            case .f: designF
            }
        case .giftStore: giftStore
        case .giftNoCard: giftNoCard
        case .giftEnd: giftEnd
        }
    }

    /// A · Table: what stays locked and what Unlimited opens, from the person's own feed time.
    @ViewBuilder private var designA: some View {
        Group {
            if days > 0 {
                hard ? PWTitle(text: PWT.aHardTitle(days), em: PWT.aHardTitleEm(days))
                     : PWTitle(text: PWT.aTitle(days), em: PWT.aTitleEm(days))
            } else {
                hard ? PWTitle(text: PWT.aHardTitlePlain, em: PWT.aHardTitlePlainEm)
                     : PWTitle(text: PWT.aTitlePlain, em: PWT.aTitlePlainEm)
            }
        }
        .padding(.top, 34)
        .pwRise(0, shown)
        table.padding(.top, 18).pwRise(1, shown)
        planList.padding(.top, 14).pwRise(2, shown)
        Spacer(minLength: 18)
        buyButton(trial > 0 ? PWT.tryFree(trial) : PWT.next, chevron: false).pwRise(3, shown)
        footer(allPlans: false).pwRise(4, shown)
    }

    /// B · Simple list (and C's second page): the key, every rule, the coming line, the plans.
    private func designB(title: String, em: String, go: String) -> some View {
        VStack(spacing: 0) {
            PWObject(art: "obj_key", size: 62).padding(.top, 30).pwRise(0, shown)
            PWTitle(text: title, em: em).padding(.top, 8).pwRise(1, shown)
            PWFeatures().padding(.top, 18).pwRise(2, shown)
            if screen == .paywall && placement.design == .b {
                PWLine(text: hard ? PWT.hardLine : PWT.adultFree).padding(.top, 14).pwRise(3, shown)
            }
            Spacer(minLength: 18)
            planList.pwRise(4, shown)
            if placement.design == .b {
                (Text(Image(systemName: "checkmark")) + Text(verbatim: " ") + Text(PWT.noCommitment)).font(.subheadline).foregroundStyle(PW.gold2)
                    .padding(.top, 12).padding(.bottom, 2).pwRise(5, shown)
            }
            buyButton(go, chevron: true).padding(.top, 10).pwRise(6, shown)
            footer(allPlans: placement.design == .b).pwRise(7, shown)
        }
    }

    /// C · Your 30 days, page 1: today's seed to a great tree, on real dates.
    private var designC: some View {
        VStack(spacing: 0) {
            PWEyebrow(text: PWT.cEyebrow).padding(.top, 22).padding(.horizontal, 40).pwRise(0, shown)
            Group {
                if days > 0 { PWTitle(text: PWT.cTitle(days), em: PWT.cTitleEm(days)) }
                else { PWTitle(text: PWT.cTitlePlain, em: PWT.cTitlePlainEm) }
            }
            .padding(.top, 8)
            .pwRise(1, shown)
            VStack(spacing: 10) {
                stop(0, "tree_sapling", PWT.cToday, PWT.cStop1, plus: PWT.cStop1Plus)
                stop(1, "tree_olive", PWT.cDay(PW.day(dayAfter(6)), 7), PWT.cStop2)
                stop(2, "tree_oak", PWT.cDay(PW.day(dayAfter(13)), 14), PWT.cStop3)
                stop(3, "tree_gold", PWT.cDay(PW.day(dayAfter(29)), 30), PWT.cStop4)
            }
            .padding(.top, 18)
            Spacer(minLength: 18)
            PWButton(title: PWT.next, chevron: true) { withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.35)) { page = 1 } }
                .padding(.bottom, 14)
                .pwRise(5, shown)
        }
    }

    private func stop(_ index: Int, _ art: String, _ title: String, _ sub: String, plus line: String? = nil) -> some View {
        HStack(spacing: 14) {
            Image(art).resizable().scaledToFit().frame(width: 72, height: 72).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.callout.weight(.medium)).foregroundStyle(PW.ink)
                Text(sub).font(.footnote).foregroundStyle(PW.ink3)
                if let line { Text(line).font(.footnote).foregroundStyle(PW.gold2) }
            }
            Spacer(minLength: 0)
        }
        .opacity(shown ? 1 : 0).offset(y: shown ? 0 : 10)
        .animation(reduceMotion ? nil : .spring(response: 0.55, dampingFraction: 0.85).delay(Double(index) * 0.18), value: shown)
        .accessibilityElement(children: .combine)
    }

    /// D · Try it first: the whole trial on one screen, with its one reminder.
    @ViewBuilder private var designD: some View {
        PWObject(art: "obj_bell", size: 84).padding(.top, 40).pwRise(0, shown)
        PWTitle(text: PWT.dTitle(trial), em: PWT.dTitleEm(trial)).padding(.top, 10).pwRise(1, shown)
        PWLine(text: PWT.dSub).padding(.top, 6).pwRise(2, shown)
        if let chosen, trial > 0 {
            trialTimeline(chosen, remindDay: trial - PlusGiftClock.remindBeforeFor(trial), endDay: trial).padding(.top, 18).pwRise(3, shown)
        } else {
            PWFeatures().padding(.top, 18).pwRise(3, shown)
        }
        Spacer(minLength: 18)
        if let chosen {
            if trial > 0 {
                (Text(Image(systemName: "checkmark.circle.fill")).foregroundColor(PW.gold2) + Text(verbatim: " ") + Text(PWT.dNoPayment))
                    .font(.callout).foregroundStyle(PW.ink)
                    .pwRise(4, shown)
                Text(PWT.dAfter(chosen.priceWithPeriod, trial)).font(.subheadline.weight(.semibold)).foregroundStyle(PW.ink)
                    .padding(.top, 4).pwRise(5, shown)
            }
            Button { overlay = .all } label: {
                Text(PWT.otherPlans).font(.subheadline).underline().foregroundStyle(PW.gold2)
                    .frame(minHeight: 34)
            }
            .buttonStyle(.plain)
            .pwRise(6, shown)
            buyButton(trial > 0 ? PWT.tryFree(trial) : PWT.next, chevron: true).padding(.top, 6).pwRise(7, shown)
        } else {
            storeState
        }
        freeExit.pwRise(8, shown)
        PWLinks(restore: restore).pwRise(9, shown)
    }

    /// "Continue with Basic" — or, in the hard paywall, the offline pass. Shown only where it applies.
    @ViewBuilder private var freeExit: some View {
        if !hard {
            PWQuiet(title: PWT.free) { chooseFree() }
        } else if !plus.reachable {
            PWQuiet(title: PWT.offline) { chooseFree() }
        }
    }

    /// E · The hybrid (owner, 10 Dec 2026, design/unlure-paywall-2026-12-06/RESEARCH.md): A's own
    /// number in the headline, D's trial timeline and "no payment due now", B's short list — every
    /// piece one the other arms already show.
    /// F · Hero (owner, 11 Dec, after the competitor's green paywall, in Unlure's dark and gold):
    /// the tree under glass as the picture, one title, what Unlimited really gives as cards to
    /// swipe (no invented ratings or reviews), two plans side by side, one big button, and a
    /// quiet "Can't pay right now?" for anyone money would keep out.
    @ViewBuilder private var designF: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [PW.gold.opacity(0.32), .clear], center: .center, startRadius: 4, endRadius: 170))
                .frame(width: 340, height: 340)
            Image("jar3_tree").resizable().scaledToFit().frame(height: 190)
                // The painting's dark ground melts into the page: no square edge.
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 98))
        }
        .frame(maxWidth: .infinity).frame(height: 196).padding(.top, 8)
        .accessibilityHidden(true)
        .pwRise(0, shown)
        PWTitle(text: PWT.fTitle, em: PWT.fTitleEm, size: 30).padding(.top, 2).pwRise(1, shown)
        if days > 0 { PWLine(text: PWT.fBack(max(1, days / 2))).padding(.top, 6).pwRise(1, shown) }
        // What the person pays for, all of it, each with why it matters (owner, 11 Dec: "show what
        // we give and why the user should pay"). Every row is a working part of the iPhone app.
        VStack(alignment: .leading, spacing: 0) {
            Text(PWT.fIncludedLabel).font(.caption.weight(.semibold)).tracking(1.2).textCase(.uppercase)
                .foregroundStyle(PW.gold2).padding(.bottom, 6)
            ForEach(Array(PWT.fIncluded.enumerated()), id: \.offset) { i, item in
                HStack(alignment: .center, spacing: 12) {
                    Image(item.art).resizable().scaledToFit().frame(width: 34, height: 34)
                        .shadow(color: .black.opacity(0.6), radius: 4, y: 3).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(item.title).font(.callout.weight(.semibold)).foregroundStyle(PW.ink)
                        Text(item.line).font(.caption).foregroundStyle(PW.ink3).fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.vertical, 9)
                .overlay(alignment: .top) { if i > 0 { PW.edge.frame(height: 1) } }
                .accessibilityElement(children: .combine)
            }
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
        .background(PW.lit, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(PW.edge) }
        .padding(.top, 18)
        .pwRise(2, shown)
        planTiles.padding(.top, 18).pwRise(3, shown)
        Spacer(minLength: 16)
        Group {
            if let chosen {
                PWFine(text: chosen.terms).padding(.bottom, 8)
                PWButton(title: PWT.next, busy: busy) { buy(chosen) }
            }
            PWQuiet(title: PWT.cantPay) { withAnimation(.easeOut(duration: 0.25)) { overlay = .cantPay } }
            footer(allPlans: false)
        }
        .pwRise(4, shown)
    }

    /// The two plans side by side, the first picked; greyed shapes while the store answers, and
    /// a way to ask again if it never does (never an empty page).
    @ViewBuilder private var planTiles: some View {
        if rows.isEmpty {
            VStack(spacing: 10) {
                HStack(spacing: 10) {
                    ForEach(0..<2, id: \.self) { _ in
                        RoundedRectangle(cornerRadius: 20, style: .continuous).fill(PW.card).frame(height: 108)
                            .overlay { PWShimmerBand().opacity(0.2).clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous)) }
                    }
                }
                .accessibilityHidden(true)
                if stalled || !plus.reachable {
                    PWLine(text: PWT.fStalled)
                    PWQuiet(title: PWT.fTryAgain) { stalled = false; Task { await plus.load(); await stallWatch() } }
                } else {
                    PWLine(text: PWT.loading, color: PW.ink3)
                }
            }
            .task { await stallWatch() }
        } else {
            let week = rows.first { $0.plan.kind == .weekly }?.plan
            HStack(spacing: 10) {
                ForEach(rows) { row in
                    let save = row.plan.kind == .yearly ? week.map { PlusPrices.savePercent(longer: row.plan.price, shorter: $0.price, periods: 52) } ?? 0 : 0
                    PWPlanTile(plan: row.plan, sub: row.plan.kind == .yearly ? PWT.aWeek(row.plan.share(52)) : PWT.fBilledWeekly,
                               badge: save > 0 ? PWT.fSave(save) : nil, selected: row.plan.id == chosen?.id) { picked = row.plan.id }
                }
            }
        }
    }

    /// Eight seconds without prices: say so and offer to ask again.
    private func stallWatch() async {
        try? await Task.sleep(nanoseconds: 8_000_000_000)
        if rows.isEmpty { stalled = true }
    }

    /// "Can't pay right now?": nobody is kept from protection by money. One honest way in: ask
    /// us, by email, for a pass; we answer with a store offer code. Nothing is sent by the app.
    @ViewBuilder private var cantPaySheet: some View {
        PWObject(art: "obj_heart", size: 52)
        PWTitle(text: PWT.cantPayTitle, em: PWT.cantPayTitleEm).padding(.top, 6)
        PWLine(text: PWT.cantPayBody).padding(.top, 8)
        PWButton(title: PWT.cantPayAsk) {
            if let mail = URL(string: "mailto:info@unlure.app?subject=" + (PWT.cantPaySubject.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")) {
                UIApplication.shared.open(mail)
            }
            withAnimation(.easeOut(duration: 0.25)) { overlay = nil }
        }
        .padding(.top, 16)
        PWFine(text: PWT.cantPayFine).padding(.top, 10)
        PWQuiet(title: PWT.close) { withAnimation(.easeOut(duration: 0.25)) { overlay = nil } }
    }

    @ViewBuilder private var designE: some View {
        PWObject(art: "obj_key", size: 62).padding(.top, 30).pwRise(0, shown)
        Group {
            if days > 0 {
                hard ? PWTitle(text: PWT.aHardTitle(days), em: PWT.aHardTitleEm(days))
                     : PWTitle(text: PWT.aTitle(days), em: PWT.aTitleEm(days))
            } else {
                hard ? PWTitle(text: PWT.aHardTitlePlain, em: PWT.aHardTitlePlainEm)
                     : PWTitle(text: PWT.bTitle, em: PWT.bTitleEm)
            }
        }
        .padding(.top, 8).pwRise(1, shown)
        if let chosen, trial > 0 {
            trialTimeline(chosen, remindDay: trial - PlusGiftClock.remindBeforeFor(trial), endDay: trial).padding(.top, 16).pwRise(2, shown)
        }
        PWFeatures(hard: hard).padding(.top, 16).pwRise(3, shown)
        Spacer(minLength: 18)
        planList.pwRise(4, shown)
        if trial > 0 {
            (Text(Image(systemName: "checkmark")) + Text(verbatim: " ") + Text(PWT.dNoPayment)).font(.subheadline).foregroundStyle(PW.gold2)
                .padding(.top, 12).padding(.bottom, 2).pwRise(5, shown)
        }
        buyButton(trial > 0 ? PWT.tryFree(trial) : PWT.next, chevron: true).padding(.top, 10).pwRise(6, shown)
        footer(allPlans: true).pwRise(7, shown)
    }

    private func trialTimeline(_ plan: PlusPlan, remindDay: Int, endDay: Int) -> some View {
        PWTimeline(stops: [
            .init(art: "obj_key", title: PWT.cToday, sub: PWT.dToday),
            .init(art: "obj_bell", title: PWT.cDay(PW.day(dayAfter(remindDay - 1)), remindDay), sub: PWT.dRemind),
            .init(art: "obj_star", title: PWT.cDay(PW.day(dayAfter(endDay - 1)), endDay), sub: PWT.dCharge(plan.priceWithPeriod)),
        ])
    }

    // MARK: The gift's screens

    /// H · a month free through the store, then the plan they pick.
    @ViewBuilder private var giftStore: some View {
        gift(size: 70).padding(.top, 30).pwRise(0, shown)
        PWTitle(text: PWT.giftHTitle, em: PWT.giftHTitleEm).padding(.top, 8).pwRise(1, shown)
        if let chosen, chosen.trialDays > 0 {
            PWTimeline(stops: [
                .init(art: "obj_key", title: PWT.cToday, sub: PWT.dToday),
                .init(art: "obj_bell", title: PWT.cDay(PW.day(dayAfter(chosen.trialDays - PlusGiftClock.remindBeforeFor(chosen.trialDays) - 1)), chosen.trialDays - PlusGiftClock.remindBeforeFor(chosen.trialDays)),
                      sub: PWT.giftHRemind),
                .init(art: "obj_star", title: PWT.cDay(PW.day(dayAfter(chosen.trialDays - 1)), chosen.trialDays), sub: PWT.giftHStarts),
            ])
            .padding(.top, 16)
            .pwRise(2, shown)
        }
        Spacer(minLength: 18)
        planList.pwRise(3, shown)
        buyButton(chosen?.gift == true ? PWT.giftHGo : trial > 0 ? PWT.tryFree(trial) : PWT.next, chevron: true).padding(.top, 10).pwRise(4, shown)
        PWQuiet(title: PWT.giftNotNow) { notNow() }.pwRise(5, shown)
        PWLinks(restore: restore).pwRise(6, shown)
    }

    /// I · a month of Plus with no card: nothing is bought, it ends by itself.
    @ViewBuilder private var giftNoCard: some View {
        gift(size: 90).padding(.top, 40).pwRise(0, shown)
        PWEyebrow(text: PWT.giftEyebrow).padding(.top, 6).pwRise(1, shown)
        PWTitle(text: PWT.giftITitle, em: PWT.giftITitleEm).padding(.top, 6).pwRise(2, shown)
        PWLine(text: PWT.giftISub).padding(.top, 6).pwRise(3, shown)
        PWFeatures().padding(.top, 20).pwRise(4, shown)
        Spacer(minLength: 18)
        PWButton(title: PWT.giftIGo, chevron: true) {
            plus.startGiftMonth()
            UnlureGiftState.shared.markCardDone()
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.4)) { on = true }
        }
        .pwRise(5, shown)
        if let end = Calendar.current.date(byAdding: .day, value: PlusGiftClock.monthDays, to: Date()) {
            PWFine(text: PWT.giftIEnds(PW.day(end))).padding(.top, 8).pwRise(6, shown)
        }
        PWQuiet(title: PWT.giftNotNow) { notNow() }.pwRise(7, shown)
    }

    /// Day 30 of a no-card month: the normal plans, and what keeps working either way.
    @ViewBuilder private var giftEnd: some View {
        if let until = plus.giftUntil {
            PWEyebrow(text: PWT.cDay(PW.day(until), PlusGiftClock.monthDays)).padding(.top, 30).pwRise(0, shown)
        }
        PWObject(art: "tree_oak", size: 96).padding(.top, 10).pwRise(1, shown)
        PWTitle(text: PWT.giftEndTitle, em: PWT.giftEndTitleEm).padding(.top, 10).pwRise(2, shown)
        PWLine(text: PWT.giftEndSub).padding(.top, 6).pwRise(3, shown)
        Spacer(minLength: 18)
        planList.pwRise(4, shown)
        buyButton(PWT.giftEndKeep, chevron: true).padding(.top, 10).pwRise(5, shown)
        PWQuiet(title: PWT.giftNotNow) { UnlureGiftState.shared.markEndSeen(); onDone() }.pwRise(6, shown)
        PWLinks(restore: restore).pwRise(7, shown)
    }

    private func gift(size: CGFloat) -> some View {
        PWObject(art: "obj_gift", size: size, calm: true)
            .rotationEffect(.degrees(shown && !reduceMotion ? 2 : -2))
            .offset(y: shown && !reduceMotion ? -4 : 0)
            .animation(reduceMotion ? nil : .easeInOut(duration: 2).repeatForever(autoreverses: true), value: shown)
    }

    // MARK: Shared parts

    /// A · the comparison: in the soft paywall protection is ticked in both columns; in the
    /// hard one the first column is "Locked" and every tick belongs to Unlimited.
    private var table: some View {
        VStack(spacing: 0) {
            tableRow(nil, free: hard ? PWT.aHardFree : PWT.aFree, plus: PWT.aPlus, head: true)
            tableRow(PWT.aRowAdult, free: hard ? "–" : "✓", plus: "✓")
            tableRow(PWT.aRowHelp, free: hard ? "–" : "✓", plus: "✓")
            tableRow(PWT.aRowFocus, free: hard ? "–" : "\(PlusGate.freeFocusStarts)", plus: "∞", lit: true)
            tableRow(PWT.aRowHistory, free: hard ? "–" : PWT.aRowWeek, plus: PWT.aRowAll, lit: true)
            tableRow(PWT.aRowReport, free: "–", plus: "✓", lit: true)
        }
        .padding(.horizontal, 14).padding(.vertical, 4)
        .background(PW.lit, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(PW.edge) }
    }

    private func tableRow(_ label: String?, free: String, plus: String, head: Bool = false, lit: Bool = false, small: Bool = false) -> some View {
        HStack(spacing: 6) {
            Text(label ?? "").font(.subheadline).foregroundStyle(lit ? PW.ink : PW.ink2)
                .frame(maxWidth: .infinity, alignment: .leading).fixedSize(horizontal: false, vertical: true)
            Text(free).font(head ? .caption.weight(.medium) : .subheadline)
                .foregroundStyle(head ? PW.ink3 : free == "✓" ? PW.gold2 : PW.ink2).frame(width: 54)
            Text(plus).font(head ? .caption.weight(.medium) : small ? .caption : .subheadline)
                .foregroundStyle(head ? PW.ink3 : PW.gold2).frame(width: 62)
        }
        .padding(.vertical, head ? 6 : 9)
        .overlay(alignment: .top) { if !head { PW.edge.frame(height: 1) } }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var planList: some View {
        if rows.isEmpty {
            storeState
        } else {
            VStack(spacing: 9) {
                ForEach(rows) { row in
                    PWPlanCard(row: row, selected: row.plan.id == chosen?.id) { picked = row.plan.id }
                }
            }
        }
    }

    /// No plans yet: asking, or the store could not be reached. Free is still one tap away.
    private var storeState: some View {
        PWLine(text: plus.reachable ? PWT.loading : PWT.unreachable).padding(.vertical, 12)
    }

    @ViewBuilder private func buyButton(_ title: String, chevron: Bool) -> some View {
        if let chosen {
            PWButton(title: title, chevron: chevron, busy: busy) { buy(chosen) }
            PWFine(text: chosen.terms).padding(.top, 8)
        }
    }

    @ViewBuilder private func footer(allPlans: Bool) -> some View {
        if !hard {
            PWQuiet(title: PWT.free) { chooseFree() }
        } else if !plus.reachable {
            // No App Store at all: nobody pays to leave, and nobody is locked out
            // of a phone that cannot pay (UnlureGate.grantPass).
            PWQuiet(title: PWT.offline) { chooseFree() }
        }
        PWLinks(allPlans: allPlans ? { overlay = .all } : nil, restore: restore)
    }

    // MARK: Sheets

    private func sheet(_ which: Overlay) -> some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.55).ignoresSafeArea()
                .onTapGesture { withAnimation(.easeOut(duration: 0.25)) { overlay = nil } }
                .accessibilityHidden(true)
            VStack(spacing: 0) {
                Capsule().fill(Color.white.opacity(0.2)).frame(width: 38, height: 4).padding(.bottom, 14)
                switch which {
                case .exit: exitSheet
                case .all: allSheet
                case .cantPay: cantPaySheet
                }
            }
            .padding(.horizontal, 22).padding(.top, 10).padding(.bottom, 18)
            .frame(maxWidth: 480)
            .background { UnevenRoundedCorners(radius: 28).fill(PW.sheet).ignoresSafeArea(edges: .bottom) }
            .overlay(alignment: .top) { UnevenRoundedCorners(radius: 28).stroke(Color.white.opacity(0.06)) }
            .transition(.move(edge: .bottom))
        }
        .transition(.opacity)
    }

    /// The exit sheet (✕): a smaller step, never a fake discount. Yearly first → a month;
    /// a month first → a week; week pairs → the quiet fallback (Basic in the soft paywall,
    /// just the way back in the hard one).
    @ViewBuilder private var exitSheet: some View {
        let step: PlusPlan.Kind? = placement.plans == .ym ? .monthly : placement.plans == .my ? .weekly : nil
        if let step, screen == .paywall, let row = allRows.first(where: { $0.plan.kind == step }) {
            PWTitle(text: step == .monthly ? PWT.exitYear : PWT.exitMonth, em: step == .monthly ? PWT.exitYearEm : PWT.exitMonthEm)
            PWLine(text: hard ? (step == .monthly ? PWT.exitYearSubHard : PWT.exitMonthSubHard)
                              : (step == .monthly ? PWT.exitYearSub : PWT.exitMonthSub)).padding(.top, 6)
            PWPlanCard(row: PlanRow(plan: row.plan, sub: row.sub, badge: nil), selected: true) {}.padding(.vertical, 14)
            let go = row.plan.trialDays > 0 ? (step == .monthly ? PWT.exitMonthGo : PWT.exitWeekGo) : PWT.next
            PWButton(title: go, busy: busy) { buy(row.plan) }
            PWFine(text: row.plan.terms).padding(.top, 8)
            PWQuiet(title: hard ? PWT.exitHardStay : PWT.exitStay) {
                if hard { overlay = nil } else { overlay = nil; chooseFree() }
            }
        } else {
            PWObject(art: "obj_shield", size: 70)
            PWTitle(text: hard ? PWT.exitHard : PWT.exitFree, em: hard ? PWT.exitHardEm : PWT.exitFreeEm).padding(.top, 4)
            PWLine(text: hard ? PWT.exitHardSub : PWT.exitFreeSub).padding(.top, 6).padding(.bottom, 18)
            if hard {
                PWButton(title: PWT.backToPlus) { withAnimation(.easeOut(duration: 0.25)) { overlay = nil } }
            } else {
                PWButton(title: PWT.keepFree) { overlay = nil; chooseFree() }
                PWQuiet(title: PWT.backToPlus) { withAnimation(.easeOut(duration: 0.25)) { overlay = nil } }
            }
        }
    }

    @ViewBuilder private var allSheet: some View {
        PWTitle(text: PWT.allPlans)
        VStack(spacing: 9) {
            ForEach(allRows) { row in
                PWPlanCard(row: row, selected: row.plan.id == chosen?.id) { picked = row.plan.id }
            }
        }
        .padding(.vertical, 14)
        if let chosen {
            PWButton(title: PWT.next, chevron: true, busy: busy) { buy(chosen) }
            PWFine(text: chosen.terms).padding(.top, 8)
        } else {
            storeState
        }
    }

    // MARK: Plus is on

    /// Right after paying: the key turns over a burst of gold rings, the reminder
    /// date is set, one next step.
    private var plusOn: some View {
        VStack(spacing: 0) {
            Spacer()
            ZStack {
                PWBloom()
                PWObject(art: "obj_key", size: 120, calm: true)
                    .rotationEffect(.degrees(on || reduceMotion ? 0 : -35))
                    .animation(reduceMotion ? nil : .spring(response: 0.8, dampingFraction: 0.55), value: on)
            }
            PWTitle(text: PWT.onTitle, size: 30).padding(.top, 18)
            PWLine(text: onLine).padding(.top, 8).padding(.horizontal, 10)
            Spacer()
            if let onAddRule {
                PWButton(title: PWT.onRule, chevron: true, action: onAddRule)
                PWQuiet(title: PWT.onToday, action: onDone)
            } else {
                PWButton(title: PWT.onToday, action: onDone)
            }
        }
        .padding(.horizontal, 22).padding(.bottom, 14)
        .frame(maxWidth: 480)
    }

    private var onLine: String {
        if plus.paid, let trial = plus.runningTrial { return PWT.onTrial(PW.day(trial.remind), PW.day(trial.ends)) }
        if !plus.paid, let until = plus.giftUntil { return PWT.giftIOn(PW.day(until)) }
        #if DEBUG
        if UnlurePaywallDebug.demo, let chosen, chosen.trialDays > 0,
           let remind = PlusGiftClock.trialReminder(start: Date(), days: chosen.trialDays) {
            return PWT.onTrial(PW.day(remind), PW.day(dayAfter(chosen.trialDays)))
        }
        #endif
        return PWT.onPaid
    }

    // MARK: Actions

    private func dayAfter(_ days: Int) -> Date { Calendar.current.date(byAdding: .day, value: days, to: Date()) ?? Date() }

    private func buy(_ plan: PlusPlan) {
        guard !busy else { return }
        busy = true
        Task {
            let done = await plus.buy(plan)
            busy = false
            if done {
                if screen != .paywall { UnlureGiftState.shared.markCardDone(); UnlureGiftState.shared.markEndSeen() }
                withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.4)) { overlay = nil; on = true }
            }
        }
    }

    private func restore() {
        Task {
            await plus.restore()
            if plus.paid { withAnimation { on = true } } else { show(PWT.restored) }
        }
    }

    /// ✕: the exit sheet on the paywall, "Not now" on the gift.
    private func close() {
        if screen == .paywall { withAnimation(.easeOut(duration: 0.3)) { overlay = .exit } } else { notNow() }
    }

    private func notNow() {
        // The gift stays in You; Today's card is done.
        UnlureGiftState.shared.markCardDone()
        onDone()
    }

    private func chooseFree() {
        // The hard paywall reaches here only for the offline pass: no Basic exists
        // to mark, no gift to arm; the caller grants the pass (UnlureGate.grantPass).
        if hard { onFree(); return }
        let gift = placement.gift
        // Today's "Your trial" reminder counts from here (PlusGate.reminderShows).
        plus.markFreeChosen()
        Task { await UnlureGiftState.shared.arm(gift) }
        onFree()
    }

    private func show(_ text: String) {
        withAnimation { note = text }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2) { withAnimation { note = nil } }
    }
}

/// A sheet's top: round corners above, square below.
private struct UnevenRoundedCorners: Shape {
    let radius: CGFloat
    func path(in rect: CGRect) -> Path {
        Path(UIBezierPath(roundedRect: rect, byRoundingCorners: [.topLeft, .topRight],
                          cornerRadii: CGSize(width: radius, height: radius)).cgPath)
    }
}
