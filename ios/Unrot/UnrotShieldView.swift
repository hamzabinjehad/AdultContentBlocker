import SwiftUI

/// What protection looks like right now, as Today and Protect read it. Built from what iOS
/// reports back (configuration readback, never a claim that every route is filtered).
struct UnrotShieldFacts {
    enum Pane: String, CaseIterable, Identifiable {
        case feeds, safari, everyApp, screenTime, lock
        var id: String { rawValue }
    }

    var on: [Pane: Bool] = [:]
    var setupLeft = 0
    var quietNow = false
    var quietEnds: String?
    var feedWatched = false
    var listCount = 0
    var customSites = 0
    var ruleApps = 0
    var checked = false

    /// The three switches that keep adult content out, in the order to turn them on. Only these
    /// are counted, on Today and Protect alike (Android counts its three the same way): Safari's
    /// blockers, the DNS filter for every app, and Apple's adult filter through Screen Time.
    static let counted: [Pane] = [.safari, .everyApp, .screenTime]

    var closedCount: Int { Self.counted.filter { on[$0] == true }.count }
    var countedClosed: [Bool] { Self.counted.map { on[$0] == true } }
    /// The next counted switch to turn on; nil while unchecked or when all are on.
    var nextOpen: Pane? { checked ? Self.counted.first { on[$0] != true } : nil }
    /// Adult sites are kept out in every browser: the DNS filter or Apple's filter is on.
    /// Safari's blockers alone cover Safari only, so they never make this true.
    var sitesClosed: Bool { on[.everyApp] == true || on[.screenTime] == true }
    /// The signed list is in force somewhere: Safari's blockers or the DNS filter use it.
    var listApplied: Bool { on[.safari] == true || on[.everyApp] == true }
}

extension View {
    /// Shared Hisn list screens shown inside Unrot: the warm room behind them
    /// instead of the system's grey grouped background.
    func unrotRoom() -> some View {
        scrollContentBackground(.hidden)
            .background { UBackdrop().ignoresSafeArea() }
    }
}


/// Where each pane's row leads: the full, existing setup for it.
struct UnrotPaneDestination: View {
    let pane: UnrotShieldFacts.Pane
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice

    var body: some View {
        switch pane {
        case .feeds:
            AppsView(protection: protection, usage: usage, onProtection: {}, onPause: {})
        case .safari, .everyApp, .screenTime:
            UnrotPanePage(pane: pane, protection: protection)
        case .lock:
            UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
        }
    }
}


// MARK: - One switch, its own page

/// A counted switch on its own Unlure page: the brass object, On or Off, the Settings screen
/// drawn, three short steps and one gold button that does the real thing. The old full list
/// ("Every detail") stays one tap away, so no setting is lost.
/// The free Personal Team build (`UNLURE_PERSONAL`) has no Screen Time or DNS entitlement:
/// there the button says so plainly instead of failing in silence.
struct UnrotPanePage: View {
    let pane: UnrotShieldFacts.Pane
    @ObservedObject var protection: ProtectionController
    @Environment(\.uTones) private var t
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var lit = false
    @State private var tried = false
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
    private let green = Color(red: 0.561, green: 0.827, blue: 0.604)

    private static var personal: Bool {
        #if UNLURE_PERSONAL
        return true
        #else
        return false
        #endif
    }

    private var isOn: Bool {
        switch pane {
        case .safari: return protection.safariConfigured
        case .everyApp: return protection.dns == .enabled
        case .screenTime: return protection.screenTimeConfigured
        default: return false
        }
    }
    /// This copy of the app cannot turn it on at all.
    private var blocked: Bool { Self.personal && pane != .safari }

    private var art: String { ["safari": "obj_globe", "everyApp": "obj_mobile", "screenTime": "obj_eye"][pane.rawValue] ?? "obj_shield" }
    private var title: String {
        switch pane {
        case .safari: return "Adult sites in Safari"
        case .everyApp: return "Adult sites in every app"
        default: return "Apple's adult filter"
        }
    }
    private var what: String {
        switch pane {
        case .safari: return "Six blockers close adult sites in Safari, even in private tabs."
        case .everyApp: return "A filter on this iPhone closes adult sites in every app and browser."
        default: return "Apple's own filter, through Screen Time. It covers every browser."
        }
    }
    private var steps: [String] {
        switch pane {
        case .safari: return ["Tap the button. Safari's extensions open.", "Turn on Unlure 1 to 6.", "Come back here."]
        case .everyApp: return ["Tap the button.", "Tap Allow on iPhone's question.", "That's it."]
        default: return ["Tap the button.", "Tap Continue on Apple's question.", "Use Face ID or your code."]
        }
    }
    private var button: String {
        switch pane {
        case .safari: return isOn ? "Open Safari's extensions" : "Turn on in Safari"
        case .everyApp: return "Turn on the filter"
        default: return "Turn on Apple's filter"
        }
    }
    /// What went wrong, in plain words; nil when nothing did.
    private var problem: String? {
        if blocked {
            return pane == .screenTime
                ? "This test copy of Unlure can't use Screen Time. The App Store version can. Until then, turn on Apple's filter yourself: Settings › Screen Time › Content & Privacy Restrictions › App Store, Media, Web & Games › Web Content › Limit Adult Websites."
                : "This test copy of Unlure can't add the filter. The App Store version can. Until then, Unlure's lock profile does the same job for every app."
        }
        guard tried, !isOn, let key = protection.errorKey else { return nil }
        if key.hasSuffix(".simulator") { return "This can't be done in the simulator. Try it on an iPhone." }
        return pane == .screenTime ? "Screen Time didn't turn on. Try again, and tap Continue." : "iPhone didn't allow it. Try again, and tap Allow."
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 14) {
                    Image(art).resizable().scaledToFit().frame(width: 64, height: 64).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 6) {
                        Text(verbatim: title).font(.uDisplay(26)).foregroundStyle(t.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                        pill
                    }
                }
                Text(verbatim: what).font(.body).foregroundStyle(t.ink.opacity(0.8))
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 14)
                picture.padding(.top, 20)
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(Array(steps.enumerated()), id: \.offset) { i, step in
                        HStack(alignment: .firstTextBaseline, spacing: 12) {
                            Text(verbatim: "\(i + 1)").font(.footnote.weight(.bold)).foregroundStyle(t.goldInk)
                                .frame(width: 24, height: 24).background(t.goldFill, in: Circle())
                                .accessibilityHidden(true)
                            Text(verbatim: step).font(.subheadline).foregroundStyle(t.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .accessibilityElement(children: .combine)
                    }
                }
                .padding(.top, 20)
                .opacity(blocked ? 0.45 : 1)
                if let problem {
                    Text(verbatim: problem).font(.subheadline).foregroundStyle(amber)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(amber.opacity(0.10), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .padding(.top, 18)
                        .accessibilityIdentifier("pane.problem")
                }
                if !blocked {
                    Button(action: act) {
                        Text(verbatim: button).font(.body.weight(.semibold)).foregroundStyle(t.goldInk)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .background(t.goldFill, in: Capsule())
                            .shadow(color: t.gold.opacity(0.22), radius: 10, y: 6)
                    }
                    .buttonStyle(UPressStyle())
                    .disabled(protection.busy)
                    .padding(.top, 22)
                    .accessibilityIdentifier("pane.act")
                }
                if pane == .safari {
                    Button { Task { await protection.reloadSafari() } } label: {
                        Text(verbatim: "Reload the blockers").font(.subheadline.weight(.semibold)).foregroundStyle(t.gold)
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(.plain)
                    .padding(.top, 6)
                }
                NavigationLink { BlockingLayersSetupView(protection: protection).unrotRoom() } label: {
                    HStack {
                        Text(verbatim: "Every detail").font(.subheadline).foregroundStyle(t.mut)
                        Spacer()
                        Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(t.mut)
                    }
                    .padding(.horizontal, 16).frame(minHeight: 50)
                    .background(t.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(.plain)
                .padding(.top, 18)
            }
            .padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 120)
        }
        .background { UBackdrop().ignoresSafeArea() }
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await protection.refresh()
            try? await Task.sleep(nanoseconds: 400_000_000)
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.6)) { lit = true }
        }
        .onChange(of: scenePhase) { phase in
            if phase == .active { Task { await protection.refresh() } }
        }
    }

    private var pill: some View {
        let text = isOn ? "On" : (blocked ? "Not in this copy" : "Off")
        let tint = isOn ? green : (blocked ? t.mut : amber)
        return Text(verbatim: text).font(.footnote.weight(.semibold)).foregroundStyle(tint)
            .padding(.horizontal, 12).padding(.vertical, 5)
            .background(tint.opacity(0.13), in: Capsule())
    }

    @ViewBuilder private var picture: some View {
        switch pane {
        case .safari: CSafariPicture(lit: lit && !isOn, on: isOn)
        case .screenTime: CScreenTimePicture(lit: lit && !isOn && !blocked, pressed: isOn)
        default:
            Image(art).resizable().scaledToFit().frame(height: 150).frame(maxWidth: .infinity)
                .opacity(blocked ? 0.5 : 1)
                .accessibilityHidden(true)
        }
    }

    private func act() {
        tried = true
        switch pane {
        case .safari: UnrotSafariExtension.openSafariExtensions(MobileProtectionPolicy.blockerIdentifiers)
        case .everyApp: Task { await protection.installDNS() }
        default: Task { await protection.enablePersonalScreenTime() }
        }
    }
}

// MARK: - Every check

/// All protection details, redrawn (design/unlure-protection-details-2026-12-04): the verdict
/// round the brass dial with the check time and Check again, the three setup steps, what needs
/// you with one Fix each, the three switches as iPhone reports them, the lock, and what these
/// checks can't see. It keeps everything the old Hisn status screen showed. Every row opens that
/// switch's own page. English only for now, like the pane pages.
struct UnrotEveryCheck: View {
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice

    @AppStorage(MobileProtectionPolicy.lockAttestationKey) private var lockAttestationData = Data()
    @Environment(\.uTones) private var t
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var cantSee = false
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
    private let green = Color(red: 0.561, green: 0.827, blue: 0.604)

    private static var personal: Bool {
        #if UNLURE_PERSONAL
        return true
        #else
        return false
        #endif
    }

    private enum Mark { case on, off, none, unknown }

    private struct Need: Identifiable {
        let id: String
        let art: String
        let title: String
        let sub: String
        let action: String
        let pane: UnrotShieldFacts.Pane?
    }

    private var removal: MobileProtectionPolicy.RemovalProtection {
        MobileProtectionPolicy.removalProtection(
            removal: protection.removal,
            attestation: MobileProtectionPolicy.LockAttestation(storage: lockAttestationData),
            vault: vault.facts, now: protection.now, deviceMarker: lockDevice.marker)
    }

    private var closed: [Bool] {
        [protection.safariConfigured, protection.dns == .enabled, protection.screenTimeConfigured]
    }
    private var closedCount: Int { closed.filter { $0 }.count }
    private var lost: Set<String> { protection.unconfirmedContentLayers }
    private var checked: Bool { protection.checkedAt != nil }

    private var doneSteps: Int {
        SetupGuide.Step.allCases.filter {
            SetupGuide.status(of: $0, hasBlockingLayer: protection.hasBlockingConfiguration,
                              commitmentActive: protection.commitmentActive,
                              vaultHoldsPasscode: vault.facts?.holdsPasscode(at: protection.now) == true) == .done
        }.count
    }

    private var verdict: String {
        if !checked { return "Not checked yet" }
        return closedCount == 3 ? "All 3 closed" : "\(closedCount) of 3 closed"
    }

    private var verdictLine: String {
        if !checked { return "Unlure reads iPhone's settings when this page opens." }
        if closedCount == 3 { return "Adult sites are closed in every browser." }
        if !lost.isEmpty { return lost.count == 1 ? "A switch was turned off since the last check." : "Some switches were turned off since the last check." }
        if Self.personal {
            return protection.safariConfigured
                ? "Safari is closed. Other apps need the App Store version."
                : "Start with Safari: it works in this copy."
        }
        if !protection.safariConfigured { return "Start with Safari." }
        if protection.dns != .enabled { return "Next: close adult sites in every app." }
        return "Next: turn on Apple's adult filter."
    }

    private var needs: [Need] {
        var list: [Need] = []
        if checked && !protection.safariConfigured {
            list.append(Need(id: "safari", art: "obj_globe", title: "Safari's blockers are off",
                             sub: lost.contains("safari.title") ? "They were on at the last check." : "Unlure 1 to 6 are not all on.",
                             action: "Fix", pane: .safari))
        }
        if checked && !Self.personal && protection.dns != .enabled {
            switch protection.dns {
            case .differentConfiguration:
                list.append(Need(id: "dns", art: "obj_mobile", title: "Another DNS filter is on",
                                 sub: "It replaced Unlure's filter.", action: "See why", pane: .everyApp))
            case .unavailable, .unknown:
                break
            default:
                list.append(Need(id: "dns", art: "obj_mobile", title: "The filter for every app is off",
                                 sub: lost.contains("dns.title") ? "It was on at the last check." : "Adult sites still open in other apps.",
                                 action: "Fix", pane: .everyApp))
            }
        }
        if checked && !Self.personal && !protection.screenTimeConfigured && protection.screenTimeState != .unavailable {
            let removed = protection.screenTimeState == .accessRemoved
            list.append(Need(id: "screenTime", art: "obj_eye",
                             title: removed ? "Screen Time was turned off" : "Apple's adult filter is off",
                             sub: removed || lost.contains("screentime.layer") ? "Apple's filter stopped." : "It covers every browser.",
                             action: "Fix", pane: .screenTime))
        }
        if usage.health.needsAttention {
            list.append(Need(id: "apps", art: "obj_dial", title: "An app limit stopped",
                             sub: "Open your feeds to set it again.", action: "Fix", pane: .feeds))
        }
        if !protection.historyStorageHealthy {
            list.append(Need(id: "history", art: "obj_shield", title: "Unlure couldn't save its last check",
                             sub: "It can't tell you if a switch was turned off.", action: "", pane: nil))
        }
        if protection.commitmentActive && !protection.commitmentStorageHealthy {
            list.append(Need(id: "lockSave", art: "obj_lock", title: "The lock couldn't be saved",
                             sub: "Open the lock and set it again.", action: "Fix", pane: .lock))
        }
        return list
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: "Every check").font(.uDisplay(30)).foregroundStyle(t.ink)
                        .accessibilityAddTraits(.isHeader)
                    Text(verbatim: "As iPhone reports it").font(.subheadline).foregroundStyle(t.mut)
                }
                hero.padding(.top, 18)
                stepsBar.padding(.top, 14)
                section("Needs you")
                needsCard
                section("The switches")
                card {
                    switchRow(.safari, title: "Adult sites in Safari", sub: safariSub, mark: protection.safariConfigured ? .on : .off)
                    divider
                    switchRow(.everyApp, title: "Adult sites in every app", sub: dnsSub,
                              mark: Self.personal ? .none : dnsMark)
                    divider
                    switchRow(.screenTime, title: "Apple's adult filter", sub: screenTimeSub,
                              mark: Self.personal || protection.screenTimeState == .unavailable ? .none
                                : (protection.screenTimeConfigured ? .on : .off))
                }
                section("Hard to delete")
                card { lockRow }
                cantSeeCard.padding(.top, 22)
                if let key = protection.errorKey {
                    Text(LocalizedStringKey(key)).font(.footnote).foregroundStyle(amber)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 14).padding(.horizontal, 4)
                }
                Text(verbatim: "Pull down to check again").font(.footnote).foregroundStyle(t.mut)
                    .frame(maxWidth: .infinity).padding(.top, 18)
            }
            .padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 120)
        }
        .refreshable { await protection.refresh() }
        .background { UBackdrop().ignoresSafeArea() }
        .navigationBarTitleDisplayMode(.inline)
        .task { await protection.refresh() }
        .onChange(of: scenePhase) { phase in
            if phase == .active { Task { await protection.refresh() } }
        }
        .accessibilityIdentifier("everyCheck")
    }

    // MARK: Pieces

    private var hero: some View {
        let next = checked ? closed.firstIndex(of: false) : nil
        let ring = PaneRing(closed: closed, next: next, checked: checked, size: 98, line: 6) {
            Image("obj_dial").resizable().scaledToFit().frame(width: 56, height: 56).accessibilityHidden(true)
        }
        let words = VStack(alignment: .leading, spacing: 6) {
            Text(verbatim: verdict).font(.uDisplay(26)).foregroundStyle(t.ink)
                .fixedSize(horizontal: false, vertical: true)
            Text(verbatim: verdictLine).font(.subheadline).foregroundStyle(t.ink.opacity(0.8))
                .fixedSize(horizontal: false, vertical: true)
            VStack(alignment: .leading, spacing: 8) {
                checkedText.font(.footnote).foregroundStyle(t.mut)
                Button { Task { await protection.refresh() } } label: {
                    Text(verbatim: "Check again").font(.footnote.weight(.semibold)).foregroundStyle(t.gold).lineLimit(1).fixedSize()
                        .padding(.horizontal, 12).frame(minHeight: 32)
                        .overlay(Capsule().stroke(t.gold.opacity(0.45), lineWidth: 1))
                }
                .buttonStyle(UPressStyle())
                .disabled(protection.busy)
                .accessibilityIdentifier("everyCheck.again")
            }
            .padding(.top, 2)
        }
        return Group {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 14) { ring; words }
            } else {
                HStack(spacing: 14) { ring; words; Spacer(minLength: 0) }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(t.card, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }

    private var checkedText: Text {
        guard let at = protection.checkedAt else { return Text(verbatim: "Not checked yet") }
        return Text(verbatim: "Checked ") + Text(at, style: .time)
    }

    private var stepsBar: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                ForEach(0..<3, id: \.self) { i in
                    Capsule().fill(i < doneSteps ? AnyShapeStyle(t.goldFill) : AnyShapeStyle(Color.white.opacity(0.10)))
                        .frame(height: 6)
                }
            }
            .accessibilityHidden(true)
            Text(verbatim: "Setup: \(doneSteps) of 3 · switches, the lock, the sealed passcode")
                .font(.footnote).foregroundStyle(t.mut)
                .fixedSize(horizontal: false, vertical: true)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var needsCard: some View {
        let list = needs
        if list.isEmpty {
            HStack(spacing: 12) {
                Image(systemName: "checkmark").font(.footnote.weight(.bold)).foregroundStyle(green)
                    .frame(width: 30, height: 30).background(green.opacity(0.14), in: Circle())
                    .accessibilityHidden(true)
                Text(verbatim: checked ? "Nothing needs you right now." : "Nothing found yet.")
                    .font(.subheadline).foregroundStyle(t.ink)
                Spacer(minLength: 0)
            }
            .padding(14)
            .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        } else {
            card {
                ForEach(Array(list.enumerated()), id: \.element.id) { i, need in
                    if i > 0 { divider }
                    needRow(need)
                }
            }
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(amber.opacity(0.25), lineWidth: 1))
        }
    }

    @ViewBuilder private func needRow(_ need: Need) -> some View {
        let row = line(art: need.art, title: need.title, sub: need.sub, subTint: amber.opacity(0.85)) {
            if need.pane != nil {
                Text(verbatim: need.action).font(.footnote.weight(.semibold)).foregroundStyle(t.goldInk)
                    .padding(.horizontal, 14).frame(minHeight: 32)
                    .background(t.goldFill, in: Capsule())
            }
        }
        if let pane = need.pane {
            NavigationLink { UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice) } label: { row }
                .buttonStyle(.plain)
                .accessibilityIdentifier("everyCheck.need.\(need.id)")
        } else {
            row
        }
    }

    private func switchRow(_ pane: UnrotShieldFacts.Pane, title: String, sub: String, mark: Mark) -> some View {
        let art = ["safari": "obj_globe", "everyApp": "obj_mobile", "screenTime": "obj_eye"][pane.rawValue] ?? "obj_shield"
        return NavigationLink {
            UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
        } label: {
            line(art: art, title: title, sub: sub) {
                HStack(spacing: 8) { pill(mark); chevron }
            }
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("everyCheck.\(pane.rawValue)")
    }

    private var lockRow: some View {
        let lock = removal
        let level: String
        switch lock.level {
        case .selfOnly: level = "Self only"
        case .passcodeVault: level = "Sealed passcode"
        case .familyGuardian: level = "A guardian"
        case .supervised: level = "Supervised"
        }
        let evidence: String
        switch lock.evidence {
        case .verified?: evidence = "checked"
        case .attested?: evidence = "your word, not checked"
        case nil: evidence = lock.selfTested ? "tested by you" : "not checked"
        }
        var sub = "\(level) · \(evidence)"
        if protection.commitmentActive, let session = protection.commitment {
            sub += " · until \(session.deadline.formatted(.dateTime.day().month(.abbreviated)))"
        }
        let locked = lock.evidence != nil || protection.commitmentActive
        return NavigationLink { UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice) } label: {
            line(art: "obj_lock", title: "The lock", sub: sub) {
                HStack(spacing: 8) {
                    Text(verbatim: locked ? "Locked" : "No lock").font(.footnote.weight(.semibold))
                        .foregroundStyle(lock.evidence == .verified ? green : t.mut).lineLimit(1).fixedSize()
                        .padding(.horizontal, 12).padding(.vertical, 5)
                        .background((lock.evidence == .verified ? green : t.mut).opacity(0.13), in: Capsule())
                    chevron
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("plan.removalProtection")
    }

    private var cantSeeCard: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button {
                withAnimation(.easeInOut(duration: 0.2)) { cantSee.toggle() }
            } label: {
                HStack {
                    Text(verbatim: "What these checks can't see").font(.subheadline.weight(.semibold)).foregroundStyle(t.ink)
                    Spacer()
                    Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                        .rotationEffect(.degrees(cantSee ? 90 : 0))
                        .accessibilityHidden(true)
                }
                .padding(.horizontal, 16).frame(minHeight: 52)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(Text(verbatim: cantSee ? "Open" : "Closed"))
            if cantSee {
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(["They read iPhone's settings. They don't watch your browsing.",
                             "iPhone doesn't tell Unlure which apps you picked in Screen Time.",
                             "A check is not a test. To test, open a blocked site in Safari."], id: \.self) { s in
                        Text(verbatim: s).font(.footnote).foregroundStyle(t.mut)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .padding(.horizontal, 16).padding(.bottom, 16)
            }
        }
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    // MARK: What iPhone reports

    private var safariSub: String {
        let on = protection.safari.filter { $0 == true }.count
        return "\(on) of \(protection.safari.count) blockers on"
    }

    private var dnsMark: Mark {
        switch protection.dns {
        case .enabled: return .on
        case .unknown, .unavailable: return .unknown
        default: return .off
        }
    }

    private var dnsSub: String {
        if Self.personal { return "Not in this test copy" }
        switch protection.dns {
        case .unknown: return "Not checked yet"
        case .absent: return "Off"
        case .saved: return "Saved, not on"
        case .enabled: return "Running"
        case .differentConfiguration: return "Another filter is on"
        case .unavailable: return "Couldn't check"
        }
    }

    private var screenTimeSub: String {
        if Self.personal { return "Not in this test copy" }
        switch protection.screenTimeState {
        case .unavailable: return "Can't be checked here"
        case .notRequested: return "Not set up"
        case .declined: return "Access was declined"
        case .accessRemoved: return "Screen Time is off"
        case .filterOff: return "Allowed, filter off"
        case .configured: return "On in Screen Time"
        }
    }

    // MARK: Shared look

    private func pill(_ mark: Mark) -> some View {
        let text: String, tint: Color
        switch mark {
        case .on: text = "On"; tint = green
        case .off: text = "Off"; tint = amber
        case .none: text = "Not here"; tint = t.mut
        case .unknown: text = "Unknown"; tint = t.mut
        }
        return Text(verbatim: text).font(.footnote.weight(.semibold)).foregroundStyle(tint).lineLimit(1).fixedSize()
            .padding(.horizontal, 12).padding(.vertical, 5)
            .background(tint.opacity(0.13), in: Capsule())
    }

    private func line<Trailing: View>(art: String, title: String, sub: String, subTint: Color? = nil,
                                      @ViewBuilder trailing: () -> Trailing) -> some View {
        let words = VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: title).font(.body.weight(.semibold)).foregroundStyle(t.ink).fixedSize(horizontal: false, vertical: true)
            Text(verbatim: sub).font(.footnote).foregroundStyle(subTint ?? t.mut).fixedSize(horizontal: false, vertical: true)
        }
        let icon = Image(art).resizable().scaledToFit().frame(width: 36, height: 36)
            .shadow(color: .black.opacity(0.45), radius: 2, y: 3)
            .accessibilityHidden(true)
        return Group {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(alignment: .top, spacing: 12) { icon; words }
                    trailing()
                }
            } else {
                HStack(spacing: 12) { icon; words; Spacer(minLength: 6); trailing() }
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var chevron: some View {
        Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut).accessibilityHidden(true)
    }

    private var divider: some View {
        Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1).padding(.leading, 62)
    }

    private func section(_ title: String) -> some View {
        Text(verbatim: title).font(.uDisplay(21)).foregroundStyle(t.ink)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, 26).padding(.bottom, 10).padding(.leading, 2)
    }

    private func card<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(spacing: 0) { content() }
            .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

// MARK: - Protect: Shield and Rules in one tab

/// Protect (design/unrot-app-v2-2026-11-29, BEST-OF-BOTH): the big shield in its ring of three
/// switches, the verdict and the next step opened with the page's one gold button; then the
/// numbers, what is not counted, your own lists and more ways to keep it out; then your feeds as
/// the old Rules drew them (the day, the first rule, quick tiles, dashed ideas), quiet hours and
/// the lock. Everything Shield and Rules held stays reachable from here.
struct UnrotProtectPage: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    let facts: UnrotShieldFacts
    let triesThisWeek: Int
    let onRule: () -> Void
    let onFocus: () -> Void

    @Environment(\.uTones) private var t
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dynamicTypeSize) private var typeSize

    private let counted = UnrotShieldFacts.counted
    private var closed: Int { facts.closedCount }
    private var next: UnrotShieldFacts.Pane? { facts.nextOpen }
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
    private let green = Color(red: 0.561, green: 0.827, blue: 0.604)
    /// All three adult switches are on.
    private var allOn: Bool { facts.checked && next == nil }
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The fully-protected moment: how far each arc has closed, the light behind the shield, the sentence.
    @State private var arcDraw: [Double]? = nil
    @State private var shieldLight = false
    @State private var sentenceClosed = true
    @State private var visible = false
    /// Unlure's Safari extension: whether iOS says it is on, and its add sheet.
    @ObservedObject private var safariExtension = UnrotSafariExtension.shared
    @State private var safariSheet = false

    var body: some View {
        TimelineView(.periodic(from: .now, by: 30)) { context in
            let now = context.date
            ScrollViewReader { scroller in
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        titleRow.padding(.top, 6)
                        hero.padding(.top, 4)
                        anchors(scroller).padding(.top, 16)
                        section("u.pt.adult").id("adult")
                        adultSwitches
                        cover.padding(.top, 10)
                        notCounted.padding(.top, 10)
                        section("u.sh.ownLists")
                        card {
                            NavigationLink { UnrotBlockListsView(protection: protection, usage: usage) } label: {
                                line(art: "obj_notebook", title: Text("u.sh.always"),
                                     sub: Text("u.sh.alwaysBody \(protection.customSites.count) \(facts.ruleApps)")) { chevron }
                            }
                            .buttonStyle(.plain)
                        }
                        section("u.pt.moreWays")
                        moreWays
                        section("u.pt.feeds").id("feeds")
                        feeds(now)
                        section("u.pt.quiet")
                        quietRow
                        section("u.pt.lock")
                        lockRow
                        Text("u.shield.scope").font(.caption).foregroundStyle(t.mut)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.top, 14)
                    }
                    .padding(.horizontal, 18)
                    .padding(.bottom, 120)
                    .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
                    .frame(maxWidth: .infinity)
                }
                .scrollIndicators(.hidden)
                .refreshable { await protection.refresh() }
                .onAppear {
                    #if DEBUG
                    // Screenshots: `-unrot-protect-feeds` opens Protect scrolled to Your feeds;
                    // `-unrot-protect-scroll adult` scrolls to Adult content.
                    let args = ProcessInfo.processInfo.arguments
                    if args.contains("-unrot-protect-feeds") {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { scroller.scrollTo("feeds", anchor: .top) }
                    }
                    if let i = args.firstIndex(of: "-unrot-protect-scroll"), args.indices.contains(i + 1) {
                        let spot = args[i + 1]
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { scroller.scrollTo(spot, anchor: .top) }
                    }
                    if args.contains("-unrot-safari-sheet") { safariSheet = true }
                    // `-unrot-protected-moment` plays the fully-protected moment each time Protect opens.
                    if args.contains("-unrot-protected-moment") {
                        visible = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { playProtected() }
                        return
                    }
                    #endif
                    visible = true
                    if allOn && store.fullyProtectedMomentDue { playProtected() }
                }
                .onDisappear { visible = false }
                .task { safariExtension.refresh() }
                .sheet(isPresented: $safariSheet) {
                    UnrotSafariExtensionSheet(locked: protection.commitmentActive) {
                        Task { await protection.enablePersonalScreenTime() }
                    }
                }
                .onChange(of: allOn) { on in
                    if visible && on && store.fullyProtectedMomentDue { playProtected() }
                }
                .onChange(of: store.fullyProtectedMomentDue) { due in
                    if visible && due && allOn { playProtected() }
                }
            }
        }
    }

    // MARK: Fully protected, once

    /// When the third adult switch comes on: the three arcs close one after another, warm gold
    /// light rises behind the shield and the sentence turns to "Adult content is closed". One
    /// light tap of the phone. Shown once, until a switch goes off and comes on again.
    private func playProtected() {
        store.markFullyProtectedShown()
        guard arcDraw == nil else { return }
        if reduceMotion {
            sentenceClosed = false
            arcDraw = [0, 0, 0]
            withAnimation(.easeInOut(duration: 0.8)) { arcDraw = [1, 1, 1]; shieldLight = true; sentenceClosed = true }
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            DispatchQueue.main.asyncAfter(deadline: .now() + 1) { arcDraw = nil }
            return
        }
        sentenceClosed = false
        shieldLight = false
        arcDraw = [0, 0, 0]
        for i in 0..<3 {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5 + 0.3 * Double(i)) {
                withAnimation(.easeInOut(duration: 0.65)) { arcDraw?[i] = 1 }
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            withAnimation(.easeInOut(duration: 1.3)) { shieldLight = true; sentenceClosed = true }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.2) { arcDraw = nil }
    }

    // MARK: Title, hero and anchors

    /// The page title, and once a rule exists a "+" for a new one (never gold: the gold is Fix it now's).
    private var titleRow: some View {
        HStack {
            Text("u.tab.protect").font(.uDisplay(34)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
            Spacer()
            if usage.configuration != nil {
                Button(action: onRule) {
                    Image(systemName: "plus").font(.system(size: 17, weight: .bold)).foregroundStyle(t.gold)
                        .frame(width: 40, height: 40)
                        .background(t.raised, in: Circle())
                        .overlay { Circle().strokeBorder(t.gold.opacity(0.35)) }
                }
                .buttonStyle(UPressStyle())
                .accessibilityLabel(Text("u.ru.newRule"))
            }
        }
    }

    /// The large ring of the three switches round the glowing shield, the count, the verdict and
    /// one sentence naming the next step. The fully-protected moment plays on this ring.
    private var hero: some View {
        let ringSize: CGFloat = typeSize.isAccessibilitySize ? 140 : 170
        return VStack(spacing: 0) {
            PaneRing(closed: facts.countedClosed, next: next.flatMap { counted.firstIndex(of: $0) },
                     checked: facts.checked, size: ringSize, line: 7, draw: arcDraw,
                     glow: allOn ? (shieldLight || arcDraw == nil ? 1 : 0) : nil) {
                Image("obj_shield").resizable().scaledToFit().frame(width: ringSize * 0.6, height: ringSize * 0.6)
                    .shadow(color: .black.opacity(0.55), radius: 11, y: 12)
            }
            .accessibilityHidden(true)
            Group {
                if facts.checked { Text("u.pt.ringCount \(closed) \(counted.count)") } else { Text("u.chip.checking") }
            }
            .font(.footnote.weight(.semibold))
            .foregroundStyle(!facts.checked ? t.mut : next == nil ? t.gold : amber)
            .padding(.top, 8)
            Group {
                if !facts.checked { Text("u.shield.checking").foregroundStyle(t.ink) }
                else if next == nil {
                    // The moment crossfades into the gold sentence.
                    ZStack {
                        Text("u.pt.almost").foregroundStyle(t.ink).opacity(sentenceClosed ? 0 : 1)
                        Text("u.pt.closed").foregroundStyle(t.gold).opacity(sentenceClosed ? 1 : 0)
                    }
                }
                else if facts.sitesClosed { Text("u.pt.closed").foregroundStyle(t.ink) }
                else { Text("u.sh.openSites").foregroundStyle(t.ink) }
            }
            .font(.uDisplay(26)).multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 4)
            .accessibilityAddTraits(.isHeader)
            Group {
                if !facts.checked { Text("u.shield.checkingSub") }
                else if let next {
                    let what = Text(uKey("u.pt.what.", next.rawValue))
                    Text("u.pt.nextStep \(what)")
                }
                else { Text("u.pt.closedSub") }
            }
            .font(.subheadline).foregroundStyle(t.mut)
            .multilineTextAlignment(.center).frame(maxWidth: 330)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 4)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    /// "Adult content · Your feeds": two chips that scroll to each part of the page.
    private func anchors(_ scroller: ScrollViewProxy) -> some View {
        HStack(spacing: 8) {
            Spacer(minLength: 0)
            anchorChip("u.pt.adult", art: "obj_shield") { scroller.scrollTo("adult", anchor: .top) }
            Text(verbatim: "·").foregroundStyle(t.mut).accessibilityHidden(true)
            anchorChip("u.pt.feeds", art: "obj_hourglass") { scroller.scrollTo("feeds", anchor: .top) }
            Spacer(minLength: 0)
        }
    }

    private func anchorChip(_ title: LocalizedStringKey, art: String, action: @escaping () -> Void) -> some View {
        Button {
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.35)) { action() }
        } label: {
            HStack(spacing: 6) {
                Image(art).resizable().scaledToFit().frame(width: 18, height: 18).accessibilityHidden(true)
                Text(title).font(.footnote.weight(.semibold)).foregroundStyle(t.ink).lineLimit(1)
            }
            .padding(.horizontal, 12).frame(minHeight: 34)
            .background(Color.white.opacity(0.07), in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: Adult content: the three counted switches

    /// The three counted switches only. The first one that is off is opened: its reason and Fix it now.
    private var adultSwitches: some View {
        VStack(spacing: 0) {
            ForEach(Array(counted.enumerated()), id: \.element) { index, pane in
                if index > 0 && pane != next { divider }
                if pane == next { nextPane(pane, first: index == 0) } else { paneLink(pane) }
            }
        }
        .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private func paneLink(_ pane: UnrotShieldFacts.Pane) -> some View {
        NavigationLink {
            UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
        } label: {
            line(art: art(pane), title: Text(uKey("u.pane.", pane.rawValue)), sub: Text(uKey("u.pane.", pane.rawValue + ".sub"))) {
                state(pane)
            }
        }
        .buttonStyle(.plain)
    }

    /// The next step, opened: soft gold tint and edge, "Next" in amber, the reason, and the page's one gold button.
    private func nextPane(_ pane: UnrotShieldFacts.Pane, first: Bool) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            line(art: art(pane), title: Text(uKey("u.pane.", pane.rawValue)), sub: Text(uKey("u.pane.", pane.rawValue + ".sub"))) {
                Text("u.sh.next").font(.footnote.weight(.semibold)).foregroundStyle(amber)
            }
            (Text(uKey("u.sh.off.", pane.rawValue)).fontWeight(.semibold) + Text(uKey("u.sh.why.", pane.rawValue)))
                .font(.subheadline).foregroundStyle(t.ink.opacity(0.82))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 14).padding(.bottom, 12)
            NavigationLink {
                UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
            } label: {
                Text("u.sh.fix").font(.body.weight(.semibold)).foregroundStyle(t.goldInk)
                    .frame(maxWidth: .infinity, minHeight: 50)
                    .background(t.goldFill, in: Capsule())
                    .shadow(color: t.gold.opacity(0.22), radius: 10, y: 6)
            }
            .buttonStyle(UPressStyle())
            .padding(.horizontal, 14).padding(.bottom, 14)
        }
        .background(LinearGradient(colors: [t.gold.opacity(0.11), t.gold.opacity(0.03)], startPoint: .top, endPoint: .bottom))
        .overlay {
            TopRounded(radius: first ? 22 : 0).stroke(t.gold.opacity(0.38), lineWidth: 1).padding(0.5)
        }
    }

    /// On or Off in words, as a small pill.
    @ViewBuilder private func state(_ pane: UnrotShieldFacts.Pane) -> some View {
        if !facts.checked {
            chevron
        } else if facts.on[pane] == true {
            statePill(Text("u.pane.on"), tint: green)
        } else {
            // The lock is not counted in the ring: its Off is quiet, not a warning.
            statePill(Text("u.pane.off"), tint: pane == .lock ? t.mut : amber)
        }
    }

    /// What is not counted in the ring: the lock that keeps Unlure hard to delete.
    private var notCounted: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("u.sh.support").font(.caption.weight(.semibold)).foregroundStyle(t.mut)
                .padding(.horizontal, 14).padding(.top, 12)
                .accessibilityAddTraits(.isHeader)
            paneLink(.lock)
        }
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    /// Unlure in Safari, SafeSearch, a guardian and every detail.
    private var moreWays: some View {
        card {
            Button { safariSheet = true } label: {
                line(art: "obj_globe", title: Text("u.sx.row"), sub: Text("u.sx.rowBody")) {
                    if safariExtension.closedNow && !safariExtension.isOn { statePill(Text("u.sx.closedPill"), tint: amber) }
                    else if safariExtension.isOn && safariExtension.keepOn { statePill(Text("u.sx.keptPill"), tint: green) }
                    else if safariExtension.isOn { statePill(Text("u.pane.on"), tint: green) }
                    else { statePill(Text("u.sx.add"), tint: t.gold) }
                }
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("protect.safariExtension")
            divider
            line(art: "obj_bulb", title: Text("u.sh.safeSearch"), sub: Text("u.sh.safeSearchBody")) {
                Toggle("u.sh.safeSearch", isOn: Binding(
                    get: { protection.dnsRewrites.safeSearch },
                    set: { on in
                        var next = protection.dnsRewrites
                        next.safeSearch = on; next.youtubeRestricted = on
                        protection.setDNSRewrites(next)
                    }))
                    .labelsHidden().tint(t.gold)
            }
            divider
            NavigationLink { UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice) } label: {
                line(art: "obj_hand", title: Text("u.sh.guardian"), sub: Text("u.sh.guardianBody")) { chevron }
            }
            .buttonStyle(.plain)
            divider
            NavigationLink {
                UnrotEveryCheck(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
            } label: {
                line(art: "obj_dial", title: Text("u.shield.everything"), sub: Text("u.sh.everythingBody")) { chevron }
            }
            .buttonStyle(.plain)
        }
    }

    private var cover: some View {
        HStack(spacing: 8) {
            // "closed" only while the signed list is really in force; before that it is a promise.
            coverTile(facts.listCount > 0 ? facts.listCount.formatted(.number.notation(.compactName)) : "—",
                      facts.listApplied ? "u.sh.num.sites" : "u.sh.num.sitesReady")
            coverTile("\(triesThisWeek)", "u.sh.num.tries")
            coverTile("\(facts.ruleApps)", "u.num.apps")
        }
    }

    private func coverTile(_ value: String, _ label: LocalizedStringKey) -> some View {
        VStack(spacing: 2) {
            Text(verbatim: value).font(.uDisplay(20)).foregroundStyle(t.ink).lineLimit(1).minimumScaleFactor(0.7)
            Text(label).font(.caption).foregroundStyle(t.mut).multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, minHeight: 56)
        .padding(.vertical, 11).padding(.horizontal, 6)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    // MARK: Your feeds, as the old Rules drew them

    @ViewBuilder private func feeds(_ now: Date) -> some View {
        let config = usage.configuration
        let quietWaiting = config.map { $0.mode == .quietHours && !$0.windowActive(deviceNow: now, trustedNow: protection.trustedNow) } ?? false
        VStack(alignment: .leading, spacing: 10) {
            if config != nil || store.focusActive || store.feed[store.feedDay(now)] != nil { subline(now) }
            UDayBar(config: config, focusFrom: store.focusActive ? store.focusUntil - Double(store.focusLength * 60) : nil,
                    focusUntil: store.focusActive ? store.focusUntil : nil, now: now)
            if !usage.authorized { detectionNote }
            if config == nil && !store.focusActive { firstRule }
            if store.focusActive { focusRow(now) }
            if let config { ruleRow(config, waiting: quietWaiting, now: now) }
            HStack(spacing: 9) {
                tile("u.ru.focusNow", systemImage: "play.fill", action: onFocus)
                tile("u.ru.newRule", systemImage: "plus", action: onRule)
            }
            Text("u.ru.ideas").font(.uDisplay(17, weight: .regular)).foregroundStyle(t.ink)
                .accessibilityAddTraits(.isHeader)
                .padding(.top, 8)
            if config == nil {
                suggestion("obj_moon", "u.ru.idea.quiet", "u.ru.idea.quietBody", "u.ru.add", action: onRule)
            }
            NavigationLink { UnrotWebOnlyView() } label: {
                suggestionLabel("obj_globe", "u.ru.idea.web", "u.ru.idea.webBody", "u.ru.seeHow")
            }
            .buttonStyle(UPressStyle())
            if config == nil && store.focusActive {
                suggestion("obj_hourglass", "u.ru.idea.limit", "u.ru.idea.limitBody", "u.ru.add", action: onRule)
            }
            Text("u.ru.oneRule").font(.caption).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// Feed apps can't be seen until Screen Time is allowed: said here, in amber, with the way to fix it.
    /// The free Personal Team build has no Screen Time: say so instead of a tap that does nothing.
    private static var personal: Bool {
        #if UNLURE_PERSONAL
        return true
        #else
        return false
        #endif
    }

    private var detectionNote: some View {
        Button(action: onRule) {
            HStack(alignment: .top, spacing: 10) {
                Image("obj_eye").resizable().scaledToFit().frame(width: 26, height: 26).accessibilityHidden(true)
                Group {
                    if Self.personal { Text(verbatim: "This test copy of Unlure can't use Screen Time, so it can't limit apps. The App Store version can.") }
                    else { Text("u.pt.detectOff") }
                }
                .font(.footnote).foregroundStyle(amber)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(amber.opacity(0.08), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(amber.opacity(0.4), lineWidth: 1) }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .disabled(Self.personal)
    }

    /// No rule yet: one, already written. Gold only when Fix it now is not on the page.
    private var firstRule: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("u.ru.first.kicker").font(.caption.weight(.semibold)).foregroundStyle(t.gold)
                .textCase(.uppercase).tracking(0.8)
            HStack(alignment: .top, spacing: 12) {
                Image("obj_hourglass").resizable().scaledToFit().frame(width: 46, height: 46)
                    .shadow(color: .black.opacity(0.45), radius: 3, y: 4).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text("u.ru.first.title").font(.uDisplay(22)).foregroundStyle(t.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text("u.ru.idea.limitBody").font(.subheadline).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.top, 10)
            Button(action: onRule) {
                Group {
                    if next == nil {
                        Text("u.ru.first.go").font(.body.weight(.semibold)).foregroundStyle(t.goldInk)
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .background(t.goldFill, in: Capsule())
                    } else {
                        Text("u.ru.first.go").font(.body.weight(.semibold)).foregroundStyle(t.gold)
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .background(t.gold.opacity(0.10), in: Capsule())
                            .overlay { Capsule().strokeBorder(t.gold.opacity(0.55), lineWidth: 1) }
                    }
                }
            }
            .buttonStyle(UPressStyle())
            .padding(.top, 14)
        }
        .padding(16)
        .background(LinearGradient(colors: [t.gold.opacity(0.11), t.gold.opacity(0.03)], startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(t.gold.opacity(0.32), lineWidth: 1) }
    }

    private func subline(_ now: Date) -> some View {
        let pauses = store.breathsToday(now) + (PauseStore.todayCount(now: now) ?? 0)
        return Group {
            if let used = store.feed[store.feedDay(now)] {
                let usedText = UnrotFormat.short(minutes: used)
                Text("u.ru.sub \(usedText) \(pauses)")
            } else {
                Text("u.ru.subNoFeed \(pauses)")
            }
        }
        .font(.subheadline).foregroundStyle(t.mut)
        .fixedSize(horizontal: false, vertical: true)
    }

    private func focusRow(_ now: Date) -> some View {
        let left = FocusClock.text(seconds: FocusClock.remaining(until: store.focusUntil, now: now))
        return Button(action: onFocus) {
            card {
                line(art: "obj_target", title: Text("u.ru.focus"), sub: Text("u.ru.focusLeft \(left)")) {
                    statePill(Text("u.ru.focusing"), tint: t.gold)
                }
            }
        }
        .buttonStyle(UPressStyle())
    }

    private func ruleRow(_ config: AppUsageConfiguration, waiting: Bool, now: Date) -> some View {
        Button(action: onRule) {
            card {
                line(art: ruleArt(config), title: Text(RuleSummary.name(config.mode)), sub: Text(RuleSummary.sentence(config))) {
                    statePill(rulePill(config, waiting: waiting, now: now), tint: t.gold)
                }
            }
        }
        .buttonStyle(UPressStyle())
    }

    private func tile(_ title: LocalizedStringKey, systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: systemImage).font(.subheadline.weight(.bold)).foregroundStyle(t.gold).accessibilityHidden(true)
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(t.ink).lineLimit(2).minimumScaleFactor(0.85)
            }
            .padding(.horizontal, 8)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(UPressStyle())
    }

    private func suggestion(_ art: String, _ title: LocalizedStringKey, _ body: LocalizedStringKey, _ action: LocalizedStringKey,
                            action run: @escaping () -> Void) -> some View {
        Button(action: run) { suggestionLabel(art, title, body, action) }.buttonStyle(UPressStyle())
    }

    /// An idea is dashed, never filled: it is not a rule yet.
    private func suggestionLabel(_ art: String, _ title: LocalizedStringKey, _ body: LocalizedStringKey, _ action: LocalizedStringKey) -> some View {
        HStack(spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(t.ink)
                Text(body).font(.footnote).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 6)
            Text(action).font(.subheadline.weight(.semibold)).foregroundStyle(t.gold)
        }
        .padding(14)
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.mut.opacity(0.45), style: StrokeStyle(lineWidth: 1.2, dash: [5, 4])) }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private func ruleArt(_ config: AppUsageConfiguration) -> String {
        ["pause": "obj_pause", "always": "obj_lock", "dailyBudget": "obj_hourglass", "quietHours": "obj_moon"][config.mode.rawValue] ?? "obj_dial"
    }

    private func rulePill(_ config: AppUsageConfiguration, waiting: Bool, now: Date) -> Text {
        if waiting, let minutes = minutesUntilStart(config, now: now) {
            let wait = UnrotFormat.short(minutes: minutes)
            return Text("u.ru.in \(wait)")
        }
        switch config.mode {
        case .pause: return Text("u.ru.pausing")
        case .dailyBudget: return Text("u.ru.limiting")
        case .always, .quietHours: return Text("u.ru.closed")
        }
    }

    private func minutesUntilStart(_ config: AppUsageConfiguration, now: Date) -> Int? {
        var date = now
        for step in 1...(7 * 288) {
            date = now.addingTimeInterval(Double(step * 300))
            if config.windowActive(deviceNow: date, trustedNow: nil) { return step * 5 }
        }
        return nil
    }

    // MARK: Quiet hours and the lock

    private var quietRow: some View {
        let config = usage.configuration
        let quiet = config?.mode == .quietHours ? config : nil
        return card {
            Button(action: onRule) {
                line(art: "obj_moon", title: Text("u.pt.quiet"),
                     sub: quiet.map { (q: AppUsageConfiguration) -> Text in
                         let from = RuleSummary.time(q.windowStart), to = RuleSummary.time(q.windowEnd)
                         return Text("u.pt.quietOn \(from) \(to)")
                     } ?? Text("u.pt.quietOff")) {
                    if quiet != nil { statePill(Text("u.pane.on"), tint: green) } else { chevron }
                }
            }
            .buttonStyle(.plain)
        }
    }

    /// The lock: a commitment that keeps every rule on until a date, for weak nights.
    private var lockRow: some View {
        card {
            NavigationLink { CommitmentSetupView(protection: protection, usage: usage, vault: vault).unrotRoom() } label: {
                line(art: "obj_key", title: Text("u.pt.lock"),
                     sub: protection.commitmentActive ? Text("u.pt.lockOn") : Text("u.pt.lockOff")) {
                    if protection.commitmentActive { statePill(Text("u.pane.on"), tint: green) } else { chevron }
                }
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: Pieces

    private func art(_ pane: UnrotShieldFacts.Pane) -> String {
        ["feeds": "obj_dial", "safari": "obj_globe", "everyApp": "obj_mobile", "screenTime": "obj_eye", "lock": "obj_lock"][pane.rawValue] ?? "obj_shield"
    }

    /// One line: a painted object, a title, a plain sub line, and what is on its right. At the
    /// largest text sizes the right side goes under the words so nothing is squeezed.
    private func line<Trailing: View>(art: String, title: Text, sub: Text, subTint: Color? = nil,
                                      @ViewBuilder trailing: () -> Trailing) -> some View {
        let words = VStack(alignment: .leading, spacing: 2) {
            title.font(.body.weight(.semibold)).foregroundStyle(t.ink).fixedSize(horizontal: false, vertical: true)
            sub.font(.footnote).foregroundStyle(subTint ?? t.mut).fixedSize(horizontal: false, vertical: true)
        }
        let icon = Image(art).resizable().scaledToFit().frame(width: 34, height: 34)
            .shadow(color: .black.opacity(0.45), radius: 2, y: 3)
            .accessibilityHidden(true)
        return Group {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(alignment: .top, spacing: 12) { icon; words }
                    trailing()
                }
            } else {
                HStack(spacing: 12) {
                    icon
                    words
                    Spacer(minLength: 6)
                    trailing()
                }
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private func statePill(_ text: Text, tint: Color) -> some View {
        text.font(.footnote.weight(.semibold)).foregroundStyle(tint).lineLimit(1).fixedSize()
            .padding(.horizontal, 12).padding(.vertical, 5)
            .background(tint.opacity(0.13), in: Capsule())
    }

    private var chevron: some View {
        Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut).accessibilityHidden(true)
    }

    private var divider: some View {
        Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1).padding(.leading, 60)
    }

    /// Section titles in the display serif, as the old Shield and Rules had them.
    private func section(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.uDisplay(21)).foregroundStyle(t.ink)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, 26).padding(.bottom, 10).padding(.leading, 2)
    }

    private func card<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(spacing: 0) { content() }
            .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

/// A rectangle with only its top corners rounded (iOS 16 has no uneven rounded rectangle).
private struct TopRounded: Shape {
    let radius: CGFloat
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + radius))
        p.addArc(center: CGPoint(x: r.minX + radius, y: r.minY + radius), radius: radius, startAngle: .degrees(180), endAngle: .degrees(270), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX - radius, y: r.minY))
        p.addArc(center: CGPoint(x: r.maxX - radius, y: r.minY + radius), radius: radius, startAngle: .degrees(270), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// The counted panes as a ring of arcs round the shield: gold when closed, the next one to
/// close beating in amber, the rest a quiet amber track. Shield draws it large; Today small.
struct PaneRing<Content: View>: View {
    let closed: [Bool]
    let next: Int?
    var checked = true
    var size: CGFloat = 196
    var line: CGFloat = 7
    /// How far each closed arc is drawn (0 to 1) while the fully-protected moment plays; nil drawn whole.
    var draw: [Double]? = nil
    /// Warm light behind the shield, 0 to 1, at any size (the large ring always has its own).
    var glow: Double? = nil
    @ViewBuilder var content: Content

    @Environment(\.uTones) private var t
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var beat = false
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)

    var body: some View {
        let n = max(1, closed.count)
        let each = 1.0 / Double(n)
        let gap = (size > 80 ? 12.0 : 30.0) / 360
        let whole = checked && closed.allSatisfy { $0 }
        ZStack {
            ForEach(0..<n, id: \.self) { i in
                let from = Double(i) * each + gap / 2, to = Double(i + 1) * each - gap / 2
                let arc = Circle().trim(from: from, to: to)
                let isClosed = checked && closed[i]
                arc.stroke(isClosed ? Color(red: 0.24, green: 0.24, blue: 0.26) : (checked ? amber.opacity(0.22) : Color.white.opacity(0.10)),
                           style: StrokeStyle(lineWidth: line, lineCap: .round))
                if isClosed {
                    let part = draw.map { i < $0.count ? max(0, min(1, $0[i])) : 1 } ?? 1
                    let drawn = Circle().trim(from: from, to: from + (to - from) * part)
                    drawn.stroke(t.gold.opacity(0.22 * part), style: StrokeStyle(lineWidth: line * 2.4, lineCap: .round))
                    drawn.stroke(LinearGradient(colors: [Color(red: 0.969, green: 0.902, blue: 0.733), t.goldBot],
                                                startPoint: .top, endPoint: .bottom),
                                 style: StrokeStyle(lineWidth: line, lineCap: .round))
                        .opacity(part > 0.01 ? 1 : 0)
                } else if checked && i == next {
                    arc.stroke(amber.opacity(reduceMotion ? 0.8 : (beat ? 0.9 : 0.35)), style: StrokeStyle(lineWidth: line, lineCap: .round))
                }
            }
            .rotationEffect(.degrees(-90))
            .padding(line / 2 + (size > 80 ? 2 : 1))
            .frame(width: size, height: size)
            content
        }
        .frame(width: size, height: size)
        .background {
            // The light behind the shield spills past the ring without making the ring any larger.
            if size > 80 {
                Circle().fill(RadialGradient(colors: [(whole ? t.gold : amber).opacity(checked ? 0.18 : 0.06), .clear],
                                             center: .center, startRadius: 0, endRadius: size * 0.55))
                    .frame(width: size * 1.3, height: size * 1.3)
            }
            if let glow {
                Circle().fill(RadialGradient(colors: [t.gold.opacity(0.42), t.gold.opacity(0.12), .clear],
                                             center: .center, startRadius: 0, endRadius: size * 0.95))
                    .frame(width: size * 1.9, height: size * 1.9)
                    .scaleEffect(0.6 + 0.4 * glow)
                    .opacity(glow)
                    .allowsHitTesting(false)
            }
        }
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) { beat = true }
        }
    }
}

// MARK: - Block lists

/// Sites and apps that are always closed, on top of the published list. Words are not
/// here on iPhone: iOS gives apps no way to read other apps' text.
struct UnrotBlockListsView: View {
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController

    @Environment(\.uTones) private var t
    @State private var tab = 0
    @State private var input = ""
    @FocusState private var typing: Bool

    private static let oneTap = ["tiktok.com", "x.com", "twitch.tv", "facebook.com", "snapchat.com", "instagram.com", "reddit.com", "9gag.com"]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("u.bl.title").font(.uDisplay(34)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                Text("u.bl.sub \(protection.listCount.formatted())").font(.subheadline).foregroundStyle(t.mut)
                Picker("", selection: $tab) {
                    Text("u.bl.sites").tag(0)
                    Text("u.bl.apps").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.vertical, 12)
                if tab == 0 { sites } else { apps }
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
        }
        .scrollIndicators(.hidden)
        .background(UBackdrop(mood: .day))
        .toolbar(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
    }

    @ViewBuilder private var sites: some View {
        VStack(spacing: 0) {
            if protection.customSites.isEmpty {
                Text("sites.empty").font(.subheadline).foregroundStyle(t.mut)
                    .frame(maxWidth: .infinity, alignment: .leading).padding(14)
            }
            ForEach(Array(protection.customSites.enumerated()), id: \.element) { index, site in
                if index > 0 { Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1).padding(.leading, 56) }
                HStack(spacing: 12) {
                    UObjectWell(art: "obj_star", size: 30, inset: 3, corner: 8)
                    Text(verbatim: site).font(.system(size: 16)).foregroundStyle(t.ink)
                    Spacer()
                    Button { protection.removeCustomSite(site) } label: {
                        Image(systemName: "xmark").font(.footnote.weight(.bold)).foregroundStyle(t.mut)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(Text("u.bl.remove \(site)"))
                }
                .padding(.leading, 14).padding(.trailing, 4).padding(.vertical, 4)
            }
        }
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        HStack {
            TextField("u.bl.addSite", text: $input)
                .textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL)
                .submitLabel(.done).focused($typing)
                .onSubmit(add)
                .foregroundStyle(t.ink)
            if !input.trimmingCharacters(in: .whitespaces).isEmpty {
                Button("sites.add", action: add).font(.subheadline.weight(.bold)).foregroundStyle(t.gold)
            }
        }
        .padding(16)
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .padding(.top, 10)
        if let message = protection.customSiteMessage {
            Text(LocalizedStringKey(message)).font(.footnote).foregroundStyle(t.mut)
                .fixedSize(horizontal: false, vertical: true).padding(.top, 8)
        }
        let left = Self.oneTap.filter { !protection.customSites.contains($0) }.prefix(5)
        if !left.isEmpty {
            Text("u.bl.oneTap").font(.uDisplay(19)).foregroundStyle(t.ink).padding(.top, 22).padding(.bottom, 10)
                .accessibilityAddTraits(.isHeader)
            FlowChips(items: Array(left)) { site in protection.addCustomSite(site) }
        }
        Text("u.bl.note").font(.caption).foregroundStyle(t.mut)
            .fixedSize(horizontal: false, vertical: true).padding(.top, 14)
    }

    @ViewBuilder private var apps: some View {
        NavigationLink {
            AppsView(protection: protection, usage: usage, onProtection: {}, onPause: {})
        } label: {
            HStack(spacing: 12) {
                UObjectWell(art: "obj_dial", size: 30, inset: 3, corner: 8)
                VStack(alignment: .leading, spacing: 1) {
                    Text("u.bl.chooseApps").font(.system(size: 16, weight: .semibold)).foregroundStyle(t.ink)
                    Text("u.bl.appsBody").font(.system(size: 13)).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer()
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
            }
            .padding(14)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(UPressStyle())
    }

    private func add() {
        let text = input.trimmingCharacters(in: .whitespaces)
        guard !text.isEmpty else { return }
        protection.addCustomSite(text)
        if protection.customSiteMessage == "sites.added" { input = "" }
    }
}

/// "+ site" chips that wrap onto as many lines as they need.
private struct FlowChips: View {
    let items: [String]
    let onTap: (String) -> Void
    @Environment(\.uTones) private var t

    var body: some View {
        // Two per row keeps it simple at every text size; most lists are five chips.
        VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(stride(from: 0, to: items.count, by: 3)), id: \.self) { start in
                HStack(spacing: 8) {
                    ForEach(items[start..<min(start + 3, items.count)], id: \.self) { item in
                        Button { onTap(item) } label: {
                            Text(verbatim: "+ " + item).font(.system(size: 14, weight: .medium)).foregroundStyle(t.ink)
                                .lineLimit(1).fixedSize()
                                .padding(.horizontal, 14).padding(.vertical, 8)
                                .background(t.raised, in: Capsule())
                        }
                        .buttonStyle(UPressStyle())
                    }
                }
            }
        }
    }
}

/// For the app you can't use a little of, on iPhone: no app may delete another, so the
/// person removes it; Unrot shows the steps and opens the website instead.
struct UnrotWebOnlyView: View {
    @Environment(\.uTones) private var t
    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss
    @State private var picked = 0
    private static let apps: [(String, String)] = [("Instagram", "instagram.com"), ("TikTok", "tiktok.com"), ("X", "x.com"),
                                                   ("Facebook", "facebook.com"), ("Reddit", "reddit.com")]

    var body: some View {
        let (name, site) = Self.apps[picked]
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                Text("u.wo.title \(name)").font(.uDisplay(30)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                Text("u.wo.sub").font(.subheadline).foregroundStyle(t.mut)
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Self.apps.indices, id: \.self) { i in
                            Button { picked = i } label: {
                                Text(verbatim: Self.apps[i].0).font(.system(size: 14, weight: .medium))
                                    .foregroundStyle(i == picked ? t.gold : t.ink)
                                    .padding(.horizontal, 14).padding(.vertical, 8)
                                    .background(i == picked ? t.gold.opacity(0.18) : t.raised, in: Capsule())
                            }
                            .buttonStyle(UPressStyle())
                        }
                    }
                }
                .padding(.vertical, 8)
                step(1, Text("u.wo.step1"), Text("u.wo.step1Body"))
                step(2, Text("u.wo.step2"), Text("u.wo.step2Body"))
                step(3, Text("u.wo.step3 \(site)"), Text("u.wo.step3Body"))
                Button { if let url = URL(string: "https://\(site)/") { openURL(url) } } label: {
                    Text("u.wo.open \(site)").font(.system(size: 16, weight: .semibold)).foregroundStyle(t.goldInk)
                        .frame(maxWidth: .infinity, minHeight: 52).background(t.goldFill, in: Capsule())
                }
                .buttonStyle(UPressStyle())
                .padding(.top, 8)
                Button { dismiss() } label: {
                    Text("u.wo.keep").font(.subheadline).foregroundStyle(t.mut).frame(maxWidth: .infinity, minHeight: 44)
                }
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
        }
        .scrollIndicators(.hidden)
        .background(t.cv.ignoresSafeArea())
        .toolbar(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
    }

    private func step(_ n: Int, _ title: Text, _ body: Text) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Text(verbatim: "\(n)").font(.uDisplay(15)).foregroundStyle(t.goldInk)
                .frame(width: 30, height: 30).background(t.goldFill, in: Circle())
            VStack(alignment: .leading, spacing: 3) {
                title.font(.system(size: 15, weight: .bold)).foregroundStyle(t.ink)
                body.font(.system(size: 13)).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 14).padding(.vertical, 13)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}


/// The person's day as one bar, like Android's Rules: quiet hours as a cool striped band,
/// a running Focus in gold, and a white line for now. With quiet hours off, their usual
/// night (22:00 to 07:00) is drawn as a dashed outline, an idea rather than a rule.
struct UDayBar: View {
    let config: AppUsageConfiguration?
    let focusFrom: TimeInterval?
    let focusUntil: TimeInterval?
    let now: Date
    @Environment(\.uTones) private var t

    private func minute(_ date: Date) -> Double {
        let c = Calendar.current.dateComponents([.hour, .minute], from: date)
        return Double((c.hour ?? 0) * 60 + (c.minute ?? 0))
    }

    /// Spans of the day, as fractions 0...1, for a window that may cross midnight.
    private func spans(_ start: Int, _ end: Int) -> [(Double, Double)] {
        let a = Double(start) / 1440, b = Double(end) / 1440
        return b >= a ? [(a, b)] : [(0, b), (a, 1)]
    }

    var body: some View {
        let quiet = config?.mode == .quietHours ? config : nil
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text("u.ru.day").font(.uDisplay(18, weight: .regular)).foregroundStyle(t.ink)
                Spacer()
                if let quiet {
                    Text("u.ru.day.quiet \(RuleSummary.time(quiet.windowStart)) \(RuleSummary.time(quiet.windowEnd))")
                        .font(.caption.weight(.semibold)).foregroundStyle(t.mut)
                }
            }
            GeometryReader { geo in
                let w = geo.size.width
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 9, style: .continuous).fill(Color.white.opacity(0.06))
                    if let quiet {
                        ForEach(Array(spans(quiet.windowStart, quiet.windowEnd).enumerated()), id: \.offset) { _, span in
                            Rectangle()
                                .fill(Color(red: 0.55, green: 0.65, blue: 0.9).opacity(0.32))
                                .overlay(Stripes().stroke(Color(red: 0.55, green: 0.65, blue: 0.9).opacity(0.35), lineWidth: 2))
                                .frame(width: max(2, w * (span.1 - span.0)))
                                .offset(x: w * span.0)
                        }
                    } else {
                        ForEach(Array(spans(22 * 60, 7 * 60).enumerated()), id: \.offset) { _, span in
                            Rectangle().strokeBorder(style: StrokeStyle(lineWidth: 1, dash: [4, 3]))
                                .foregroundStyle(Color.white.opacity(0.22))
                                .frame(width: max(2, w * (span.1 - span.0)))
                                .offset(x: w * span.0)
                        }
                    }
                    if let focusFrom, let focusUntil {
                        let a = minute(Date(timeIntervalSince1970: focusFrom)) / 1440
                        let b = minute(Date(timeIntervalSince1970: focusUntil)) / 1440
                        Rectangle().fill(t.gold.opacity(0.8))
                            .frame(width: max(3, w * max(0, b - a)))
                            .offset(x: w * a)
                    }
                    Rectangle().fill(Color.white).frame(width: 2)
                        .shadow(color: .white, radius: 4)
                        .offset(x: w * minute(now) / 1440 - 1)
                }
                .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))
            }
            .frame(height: 34)
            HStack {
                ForEach(["0", "6", "12", "18", "24"], id: \.self) { h in
                    Text(verbatim: h).font(.caption2).foregroundStyle(t.mut)
                    if h != "24" { Spacer() }
                }
            }
        }
        .padding(16)
        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Color.white.opacity(0.08)) }
        .accessibilityElement(children: .combine)
    }
}

private struct Stripes: Shape {
    func path(in rect: CGRect) -> Path {
        var p = Path()
        var x = rect.minX - rect.height
        while x < rect.maxX {
            p.move(to: CGPoint(x: x, y: rect.maxY))
            p.addLine(to: CGPoint(x: x + rect.height, y: rect.minY))
            x += 8
        }
        return p
    }
}
