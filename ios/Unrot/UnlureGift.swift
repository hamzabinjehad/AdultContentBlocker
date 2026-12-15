import SwiftUI
import UserNotifications

// MARK: - The gift after "Continue with Free" (BUILD.md, "The gift")

/// Armed once, when someone picks Free in the paywall, only if their arm has a gift, they never
/// had Plus or a trial, and no gift was offered before. Due three hours later (09:00 instead of
/// the night); then a card at the top of Today until it is opened or dismissed, and one
/// notification if notifications were already allowed. Never asks for permission itself.
@MainActor
final class UnlureGiftState: ObservableObject {
    static let shared = UnlureGiftState()

    private enum Key {
        static let kind = "unlure.gift.kind"
        static let due = "unlure.gift.due"
        static let cardDone = "unlure.gift.cardDone"
        static let endSeen = "unlure.gift.endSeen"
    }

    /// What Today shows on top.
    enum Card: Equatable { case gift(PaywallPlacement.Gift), ends }

    /// The armed gift (`store` or `nocard`), or nil.
    @Published private(set) var kind: PaywallPlacement.Gift?
    @Published private(set) var due: Date?
    @Published private(set) var cardDone: Bool
    @Published private(set) var endSeen: Bool

    private let defaults: UserDefaults

    init(defaults: UserDefaults = UserDefaults(suiteName: Edition.appGroup) ?? .standard) {
        self.defaults = defaults
        kind = defaults.string(forKey: Key.kind).flatMap(PaywallPlacement.Gift.init(rawValue:))
        let at = defaults.double(forKey: Key.due)
        due = at > 0 ? Date(timeIntervalSince1970: at) : nil
        cardDone = defaults.bool(forKey: Key.cardDone)
        endSeen = defaults.bool(forKey: Key.endSeen)
        #if DEBUG
        // Screenshots: `-UnlurePaywallShow card` puts the gift's card on Today now.
        if UnlurePaywallDebug.show == "card", let gift = UnlurePaywallDebug.placement?.gift, gift != .none {
            kind = gift; due = Date(timeIntervalSince1970: 0); cardDone = false
        }
        #endif
    }

    /// Picks Basic: the gift is armed at most once per install, and never for someone who had Plus.
    func arm(_ gift: PaywallPlacement.Gift, now: Date = Date()) async {
        let plus = UnrotPlusStore.shared
        guard gift != .none, kind == nil, defaults.object(forKey: Key.kind) == nil,
              !plus.everHadPlus, plus.giftUntil == nil, await plus.introEligible() else { return }
        let at = PlusGiftClock.due(chosen: now)
        defaults.set(gift.rawValue, forKey: Key.kind)
        defaults.set(at.timeIntervalSince1970, forKey: Key.due)
        kind = gift
        due = at
        await PlusNotes.scheduleGift(gift, at: at)
    }

    /// A lapsed Unlimited (owner, 10 Dec): the same gift, armed once per install for
    /// someone who HAD Plus — the win-back. It surfaces on the lock screen's banner
    /// (UnlureLockScreen), since Today is closed to them.
    func armWinBack(_ gift: PaywallPlacement.Gift, now: Date = Date()) async {
        let plus = UnrotPlusStore.shared
        guard gift != .none, kind == nil, defaults.object(forKey: Key.kind) == nil,
              plus.everHadPlus, !plus.active, plus.giftUntil == nil, await plus.introEligible() else { return }
        let at = PlusGiftClock.due(chosen: now)
        defaults.set(gift.rawValue, forKey: Key.kind)
        defaults.set(at.timeIntervalSince1970, forKey: Key.due)
        kind = gift
        due = at
        await PlusNotes.scheduleWinBack(at: at)
    }

    /// The card Today shows now: the gift once due, until opened or dismissed; on the no-card
    /// month's last day (that day only, as on Android), that it ends today. Nothing once Plus is bought.
    func card(now: Date, plus: UnrotPlusStore) -> Card? {
        guard !plus.paid else { return nil }
        if let until = plus.giftUntil {
            return !endSeen && Calendar.current.isDate(now, inSameDayAs: until) ? .ends : nil
        }
        guard let kind, let due, now >= due, !cardDone else { return nil }
        return .gift(kind)
    }

    /// The gift waiting in You after "Not now": until it is used or Plus is bought.
    func waiting(now: Date, plus: UnrotPlusStore) -> PaywallPlacement.Gift? {
        guard !plus.paid, plus.giftUntil == nil, let kind, let due, now >= due else { return nil }
        return kind
    }

    func markCardDone() {
        cardDone = true
        defaults.set(true, forKey: Key.cardDone)
        PlusNotes.cancelGift()
    }

    func markEndSeen() {
        endSeen = true
        defaults.set(true, forKey: Key.endSeen)
    }
}

/// Plus's two notifications: the gift, and a bought trial's one reminder. Each is sent only if
/// notifications are already allowed, and says nothing about blocking.
enum PlusNotes {
    static let giftID = "unlure.plus.gift"
    static let trialID = "unlure.plus.trial"

    private static func allowed(_ center: UNUserNotificationCenter) async -> Bool {
        let status = await center.notificationSettings().authorizationStatus
        return status == .authorized || status == .provisional || status == .ephemeral
    }

    private static func add(_ id: String, title: String, body: String, at date: Date,
                            center: UNUserNotificationCenter = .current()) async {
        guard date > Date(), await allowed(center) else { return }
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = nil
        let comps = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: date)
        let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
        try? await center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
    }

    static func scheduleGift(_ gift: PaywallPlacement.Gift, at date: Date) async {
        guard gift != .none else { return }
        await add(giftID, title: PWT.giftNoteTitle, body: gift == .store ? PWT.giftNoteStore : PWT.giftNoteNoCard, at: date)
    }

    /// The win-back gift's one note (UnlureGift.armWinBack), with its own words.
    static func scheduleWinBack(at date: Date) async {
        await add(giftID, title: PWT.winBackNoteTitle, body: PWT.winBackNoteBody, at: date)
    }

    static func cancelGift() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [giftID])
    }

    /// Shortly before the trial ends (PlusGiftClock.remindBeforeFor): "Your Unlimited
    /// trial ends on <date>".
    static func scheduleTrialReminder(at date: Date, ends: Date) async {
        await add(trialID, title: PWT.trialNoteTitle(PW.day(ends)), body: PWT.trialNoteBody, at: date)
    }

    static func cancelTrialReminder() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [trialID])
    }
}

// MARK: - Where the gift shows

/// The card at the top of Today: the gift once due, or the no-card month's last day.
struct UnlureGiftCard: View {
    let now: Date
    @ObservedObject private var gift = UnlureGiftState.shared
    @ObservedObject private var plus = UnrotPlusStore.shared
    @Environment(\.uTones) private var t
    @State private var open: UnlurePaywall.Screen?

    var body: some View {
        Group {
            if let card = gift.card(now: now, plus: plus) {
                HStack(spacing: 12) {
                    Button { open = screen(card) } label: {
                        HStack(spacing: 12) {
                            UObjectWell(art: card == .ends ? "tree_oak" : "obj_gift", size: 40, inset: 4, corner: 11)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(card == .ends ? PWT.giftCardEnd : PWT.giftCardTitle).font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
                                if case .gift(let kind) = card {
                                    Text(kind == .store ? PWT.giftCardStore : PWT.giftCardNoCard).font(.caption).foregroundStyle(t.mut)
                                }
                            }
                            Spacer(minLength: 0)
                            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    Button {
                        withAnimation { if card == .ends { gift.markEndSeen() } else { gift.markCardDone() } }
                    } label: {
                        Image(systemName: "xmark").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                            .frame(width: 32, height: 32).background(Color.white.opacity(0.06), in: Circle())
                    }
                    .accessibilityLabel(Text(PWT.giftDismiss))
                }
                .padding(14)
                .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.gold.opacity(0.35)) }
                .padding(.bottom, 8)
                .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .fullScreenCover(item: $open) { screen in
            UnlurePaywall(screen: screen, onFree: { open = nil }, onDone: { open = nil })
        }
    }

    private func screen(_ card: UnlureGiftState.Card) -> UnlurePaywall.Screen {
        switch card {
        case .ends: return .giftEnd
        case .gift(let kind): return kind == .nocard ? .giftNoCard : .giftStore
        }
    }
}

/// The gift waiting in You after "Not now".
struct UnlureGiftRow: View {
    @ObservedObject private var gift = UnlureGiftState.shared
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var open: UnlurePaywall.Screen?

    var body: some View {
        Group {
            if let kind = gift.waiting(now: Date(), plus: plus) {
                Button { open = kind == .nocard ? .giftNoCard : .giftStore } label: {
                    HStack(spacing: 12) {
                        Image("obj_gift").resizable().scaledToFit().frame(width: 44, height: 44).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(PWT.giftCardTitle).font(.uDisplay(18)).foregroundStyle(UPalette.ink)
                            Text(kind == .store ? PWT.giftCardStore : PWT.giftCardNoCard).font(.caption).foregroundStyle(UPalette.dim)
                        }
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.forward").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                    }
                    .padding(.horizontal, 14).padding(.vertical, 12)
                    .frame(maxWidth: .infinity, minHeight: 64)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                    .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(UPalette.gold.opacity(0.35), lineWidth: 1) }
                }
                .buttonStyle(UPressStyle())
                .padding(.bottom, 10)
            }
        }
        .fullScreenCover(item: $open) { screen in
            UnlurePaywall(screen: screen, onFree: { open = nil }, onDone: { open = nil })
        }
    }
}

extension UnlurePaywall.Screen: Identifiable {
    var id: String { "\(self)" }
}

// MARK: - Debug: open a paywall at launch

/// Screenshots (Debug builds): `-UnlurePaywallDesign B` and friends (`UnlurePaywallDebug`) open the
/// paywall, its sheets, "Plus is on", "Free is yours" or a gift screen over whatever is showing.
struct UnlurePaywallDebugCover: ViewModifier {
    @State private var screen: UnlurePaywall.Screen?
    @State private var freeKept = false

    func body(content: Content) -> some View {
        #if DEBUG
        content
            .fullScreenCover(item: $screen) { which in
                // Screenshots show the hard paywall: the product that is coming. The
                // ship flag (UnrotPlusStore.selling) stays off until the plans exist.
                UnlurePaywall(screen: which, minutesADay: 112, hard: true,
                              onFree: { screen = nil }, onDone: { screen = nil })
            }
            .fullScreenCover(isPresented: $freeKept) {
                UnrotPlusOffer(minutesADay: 112, startOnFree: true) { freeKept = false }
            }
            .onAppear {
                switch UnlurePaywallDebug.show {
                case "paywall", "exit", "all", "on": screen = .paywall
                case "gift": screen = UnlurePaywallDebug.placement?.gift == .nocard ? .giftNoCard : .giftStore
                case "giftEnd": screen = .giftEnd
                case "free": freeKept = true
                default: break
                }
            }
        #else
        content
        #endif
    }
}
