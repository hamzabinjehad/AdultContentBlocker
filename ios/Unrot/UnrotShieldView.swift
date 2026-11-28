import SwiftUI

/// The dome's state as Home and Shield read it. Built from what iOS reports back
/// (configuration readback, never a claim that every route is filtered).
struct UnrotShieldFacts {
    enum Pane: String, CaseIterable, Identifiable {
        case feeds, safari, everyApp, screenTime, lock
        var id: String { rawValue }
        var group: UnrotShieldView.Tab { self == .feeds ? .feeds : self == .lock ? .all : .adult }
    }

    struct Banner { let title: LocalizedStringKey; let detail: LocalizedStringKey }

    var on: [Pane: Bool] = [:]
    var setupLeft = 0
    var quietNow = false
    var quietEnds: String?
    var feedWatched = false
    var listCount = 0
    var customSites = 0
    var ruleApps = 0
    var checked = false

    /// The panes that keep adult content out, in the order to close them. Only these are
    /// counted, on Today and Shield alike (Android counts its three the same way): Safari's
    /// blockers, the DNS filter for every app, and Apple's adult filter through Screen Time.
    static let counted: [Pane] = [.safari, .everyApp, .screenTime]
    /// Listed under the counted panes, never counted: the app rule is about feeds and time,
    /// and the lock keeps the others on but closes nothing by itself.
    static let support: [Pane] = [.feeds, .lock]

    var closedCount: Int { Self.counted.filter { on[$0] == true }.count }
    var countedClosed: [Bool] { Self.counted.map { on[$0] == true } }
    /// The next counted pane to close; nil while unchecked or when all are closed.
    var nextOpen: Pane? { checked ? Self.counted.first { on[$0] != true } : nil }
    /// Adult sites are kept out in every browser: the DNS filter or Apple's filter is on.
    /// Safari's blockers alone cover Safari only, so they never make this true.
    var sitesClosed: Bool { on[.everyApp] == true || on[.screenTime] == true }
    /// The signed list is in force somewhere: Safari's blockers or the DNS filter use it.
    var listApplied: Bool { on[.safari] == true || on[.everyApp] == true }

    var openPanes: [Pane] { Pane.allCases.filter { $0 != .lock && on[$0] != true } }
    /// What to close first: adult layers before feeds, like the Home banner.
    var firstFix: Pane? { [Pane.safari, .screenTime, .everyApp, .feeds].first { on[$0] != true } }

    var chip: ShieldSummary.Chip {
        ShieldSummary.chip(openPanes: checked ? openPanes.count : 0, setupLeft: 0, quietNow: quietNow)
    }

    var chipView: some View {
        guard checked else {
            return UChip(text: Text("u.chip.checking"), tint: UPalette.dim, fill: Color.white.opacity(0.08))
        }
        switch chip {
        case .on:
            return UChip(text: Text("u.chip.on"), tint: UPalette.leafBright, fill: UPalette.leaf.opacity(0.16))
        case .night:
            return UChip(text: Text("u.chip.night"), tint: UPalette.night, fill: UPalette.night.opacity(0.18))
        case .open(let n):
            return UChip(text: Text("u.chip.open \(n)"), tint: Color(red: 1, green: 0.77, blue: 0.54),
                         fill: UPalette.warn.opacity(0.2))
        case .steps(let n):
            return UChip(text: Text("u.chip.steps \(n)"), tint: Color(red: 1, green: 0.77, blue: 0.54),
                         fill: UPalette.warn.opacity(0.2))
        }
    }

    /// The one thing to fix first, adult layers before feeds.
    var banner: Banner? {
        guard checked else { return nil }
        if on[.safari] != true { return Banner(title: "u.banner.safari", detail: "u.banner.safariDetail") }
        if on[.screenTime] != true { return Banner(title: "u.banner.screenTime", detail: "u.banner.screenTimeDetail") }
        if on[.feeds] != true { return Banner(title: "u.banner.feeds", detail: "u.banner.feedsDetail") }
        return nil
    }
}

/// Shield, laid out like CleanPath's blocker: the glass as the status with an
/// amber ring when a pane is open, one big fix button, tabs, the panes, the
/// numbers, and one way to add a rule. Each pane opens the full, existing setup.
struct UnrotShieldView: View {
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    let facts: UnrotShieldFacts
    let onAddRule: () -> Void
    /// Fixed to one part when Shield and Rules are separate tabs: `.adult` on Shield, `.feeds` on Rules.
    var part: Tab? = nil

    enum Tab: String, CaseIterable { case all, feeds, adult }
    @State private var picked: Tab = .all
    private var tab: Tab { part ?? picked }
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                UTitleBar(title: part == .feeds ? "u.tab.rules" : "u.tab.shield") {
                    // Rules are added on the Rules tab; Shield has nothing to add.
                    if part != .adult { Button(action: onAddRule) {
                        Label("u.shield.add", systemImage: "plus")
                            .font(.footnote.weight(.heavy))
                            .foregroundStyle(UPalette.leafBright)
                            .padding(.horizontal, 14).frame(minHeight: 34)
                            .background(UPalette.leaf.opacity(0.18), in: Capsule())
                    }
                    .buttonStyle(UPressStyle()) }
                }
                if part != .feeds { hero }
                if part == nil { tabs }
                VStack(spacing: 10) {
                    ForEach(UnrotShieldFacts.Pane.allCases.filter { pane in
                        // Shield (adult) keeps every pane but feeds; Rules keeps only feeds.
                        part == .adult ? pane != .feeds : (tab == .all || pane.group == tab)
                    }) { pane in
                        NavigationLink { destination(pane) } label: { row(pane) }
                            .buttonStyle(UPressStyle())
                    }
                }
                // The counts are about the adult filter: they stay on Shield.
                if part != .feeds { numbers }
                Text("u.shield.scope").font(.caption).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
                NavigationLink {
                    ProtectionDetailView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
                } label: {
                    Text("u.shield.everything").font(.footnote.weight(.bold)).foregroundStyle(UPalette.goldLight)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .refreshable { await protection.refresh() }
    }

    // MARK: - Hero

    private var open: Int { facts.checked ? facts.openPanes.count : 0 }

    private var paneBars: some View {
        let heights: [CGFloat] = [70, 104, 126, 104, 70]
        return VStack(spacing: 6) {
            HStack(alignment: .bottom, spacing: 8) {
                ForEach(Array(UnrotShieldFacts.Pane.allCases.enumerated()), id: \.element) { index, pane in
                    let shape = Capsule()
                    if facts.on[pane] == true {
                        shape.fill(UPalette.goldFill)
                            .shadow(color: UPalette.gold.opacity(0.35), radius: 6)
                            .frame(width: 24, height: heights[index])
                    } else if pane == .lock {
                        // Optional, so not a warning: a quiet outline until it is set.
                        shape.fill(Color.white.opacity(0.05))
                            .overlay { shape.strokeBorder(Color.white.opacity(0.22), lineWidth: 1.2) }
                            .frame(width: 24, height: heights[index])
                    } else {
                        shape.fill(UPalette.warn.opacity(0.12))
                            .overlay { shape.strokeBorder(UPalette.warn, style: StrokeStyle(lineWidth: 1.6, dash: [5, 5])) }
                            .frame(width: 24, height: heights[index])
                    }
                }
            }
            Capsule().fill(Color.white.opacity(0.14)).frame(width: 190, height: 6)
        }
        .frame(height: 150, alignment: .bottom)
        .accessibilityHidden(true)
    }

    private var hero: some View {
        VStack(spacing: 6) {
            // The glass as its five panes (prototype: Shield): closed panes are gold,
            // an open one is an amber dashed gap you can see before you read.
            paneBars
            // The lock is optional, so it is drawn but not counted: the number agrees with "n panes open".
            Text(verbatim: "\(UnrotShieldFacts.Pane.allCases.filter { $0 != .lock && facts.on[$0] == true }.count) / \(UnrotShieldFacts.Pane.allCases.count - 1)")
                .font(.uDisplay(38)).foregroundStyle(UPalette.gold)
                .accessibilityHidden(true)
            Text(!facts.checked ? "u.shield.checking" : open == 0 ? "u.shield.allClosed" : "u.shield.open \(open)")
                .font(.headline.weight(.heavy)).foregroundStyle(UPalette.ink)
                .accessibilityAddTraits(.isHeader)
            Text(!facts.checked ? "u.shield.checkingSub" : open == 0 ? "u.shield.allClosedSub" : "u.shield.openSub")
                .font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
            if open > 0, let first = facts.firstFix {
                let paneName = Text(uKey("u.pane.", first.rawValue))
                NavigationLink { destination(first) } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "wrench.and.screwdriver.fill")
                        Text("u.shield.fix \(paneName)")
                    }
                    .font(.subheadline.weight(.heavy))
                    .foregroundStyle(Color(red: 0.165, green: 0.071, blue: 0.024))
                    .padding(.horizontal, 26).frame(minHeight: 50)
                    .background(LinearGradient(colors: [UPalette.warn, Color(red: 0.878, green: 0.478, blue: 0.18)],
                                               startPoint: .top, endPoint: .bottom), in: Capsule())
                    .shadow(color: Color(red: 0.878, green: 0.478, blue: 0.18).opacity(0.45), radius: 12, y: 6)
                }
                .buttonStyle(UPressStyle())
                .padding(.top, 6)
            }
        }
    }

    private var tabs: some View {
        HStack(spacing: 4) {
            ForEach(Tab.allCases, id: \.self) { value in
                Button { picked = value } label: {
                    Text(uKey("u.shield.tab.", value.rawValue))
                        .font(.footnote.weight(tab == value ? .bold : .regular))
                        .foregroundStyle(tab == value ? Color(red: 0.14, green: 0.09, blue: 0.03) : UPalette.dim)
                        .frame(maxWidth: .infinity, minHeight: 38)
                        .background(tab == value ? Color(red: 1, green: 0.97, blue: 0.90) : .clear, in: Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(tab == value ? .isSelected : [])
            }
        }
        .padding(4)
        .background(Color.white.opacity(0.08), in: Capsule())
    }

    // MARK: - Panes

    private func icon(_ pane: UnrotShieldFacts.Pane) -> String { Self.icons[pane] ?? "shield" }
    private static let icons: [UnrotShieldFacts.Pane: String] = [.feeds: "apps.iphone", .safari: "safari",
        .everyApp: "network", .screenTime: "hourglass", .lock: "lock"]

    private func row(_ pane: UnrotShieldFacts.Pane) -> some View {
        let isOn = facts.on[pane] == true
        return HStack(spacing: 12) {
            Image(systemName: icon(pane)).font(.body.weight(.semibold)).foregroundStyle(.white)
                .frame(width: 40, height: 40)
                .background(UPalette.toolFill, in: Circle())
            VStack(alignment: .leading, spacing: 2) {
                Text(uKey("u.pane.", pane.rawValue)).font(.subheadline.weight(.bold))
                    .foregroundStyle(UPalette.ink)
                Text(uKey("u.pane.", pane.rawValue + ".sub")).font(.caption).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 8)
            Text(isOn ? "u.pane.on" : (pane == .lock ? "u.pane.optional" : "u.pane.off"))
                .font(.caption.weight(.bold))
                .foregroundStyle(isOn ? UPalette.leaf : pane == .lock ? UPalette.dim : Color(red: 1, green: 0.83, blue: 0.63))
                .padding(.horizontal, 10).frame(minHeight: 26)
                .background((isOn ? UPalette.leaf : pane == .lock ? Color.white : UPalette.warn).opacity(isOn ? 0.16 : 0.12),
                            in: Capsule())
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
        }
        .padding(12)
        .background(LinearGradient(colors: [Color(red: 0.165, green: 0.149, blue: 0.133),
                                            Color(red: 0.102, green: 0.090, blue: 0.078)],
                                   startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private func destination(_ pane: UnrotShieldFacts.Pane) -> some View {
        switch pane {
        case .feeds:
            AppsView(protection: protection, usage: usage, onProtection: {}, onPause: {})
        case .safari, .everyApp:
            BlockingLayersSetupView(protection: protection)
                .unrotRoom()
        case .screenTime:
            List { ScreenTimeSection(protection: protection) }
                .listStyle(.insetGrouped)
                .navigationTitle(Text("u.pane.screenTime"))
                .unrotRoom()
        case .lock:
            UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
        }
    }

    // MARK: - Numbers

    private var numbers: some View {
        HStack(spacing: 8) {
            tile(facts.listCount > 0 ? facts.listCount.formatted(.number.notation(.compactName)) : "—", "u.num.sites")
            tile("\(facts.customSites)", "u.num.yours")
            tile("\(facts.ruleApps)", "u.num.apps")
        }
    }

    private func tile(_ value: String, _ label: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: value).font(.uDisplay(24)).foregroundStyle(UPalette.ink)
            Text(label).font(.caption2).foregroundStyle(UPalette.dim)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(LinearGradient(colors: [Color(red: 0.165, green: 0.149, blue: 0.133),
                                            Color(red: 0.102, green: 0.090, blue: 0.078)],
                                   startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

extension View {
    /// Shared Hisn list screens shown inside Unrot: the warm room behind them
    /// instead of the system's grey grouped background.
    func unrotRoom() -> some View {
        scrollContentBackground(.hidden)
            .background { UBackdrop().ignoresSafeArea() }
    }
}

// MARK: - Shield, as the phone prototype draws it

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
        case .safari, .everyApp:
            BlockingLayersSetupView(protection: protection).unrotRoom()
        case .screenTime:
            List { ScreenTimeSection(protection: protection) }
                .listStyle(.insetGrouped)
                .navigationTitle(Text("u.pane.screenTime"))
                .unrotRoom()
        case .lock:
            UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
        }
    }
}

/// Unrot's Shield (design/unrot-phone-prototype-2026-11-24): one shield, one sentence saying
/// whether adult content is closed, one button when something needs you, numbers that make the
/// list real, your own lists, the five panes, and More.
struct UnrotShieldPage: View {
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    let facts: UnrotShieldFacts
    let triesThisWeek: Int

    @Environment(\.uTones) private var t
    @Environment(\.horizontalSizeClass) private var sizeClass

    private let counted = UnrotShieldFacts.counted
    private let support = UnrotShieldFacts.support
    private var closed: Int { facts.closedCount }
    private var next: UnrotShieldFacts.Pane? { facts.nextOpen }
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("u.tab.shield").font(.uDisplay(36)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                    .padding(.top, 6)
                hero.padding(.top, 6)
                panes.padding(.top, 14)
                cover.padding(.top, 12)
                section("u.sh.ownLists")
                card {
                    NavigationLink { UnrotBlockListsView(protection: protection, usage: usage) } label: {
                        row("obj_notebook", Text("u.sh.always"),
                            Text("u.sh.alwaysBody \(protection.customSites.count) \(facts.ruleApps)"), trailing: chevron)
                    }
                    .buttonStyle(.plain)
                }
                section("u.sh.more")
                card {
                    NavigationLink {
                        UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
                    } label: {
                        row("obj_key", Text("u.sh.hardToDelete"), Text("u.sh.hardToDeleteBody"), trailing: chevron)
                    }
                    .buttonStyle(.plain)
                    divider
                    row("obj_bulb", Text("u.sh.safeSearch"), Text("u.sh.safeSearchBody"),
                        trailing: AnyView(Toggle("", isOn: Binding(
                            get: { protection.dnsRewrites.safeSearch },
                            set: { on in
                                var next = protection.dnsRewrites
                                next.safeSearch = on; next.youtubeRestricted = on
                                protection.setDNSRewrites(next)
                            }))
                            .labelsHidden().tint(t.gold)))
                    divider
                    NavigationLink {
                        UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
                    } label: {
                        row("obj_hand", Text("u.sh.guardian"), Text("u.sh.guardianBody"), trailing: chevron)
                    }
                    .buttonStyle(.plain)
                    divider
                    NavigationLink {
                        ProtectionDetailView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
                    } label: {
                        row("obj_dial", Text("u.shield.everything"), Text("u.sh.everythingBody"), trailing: chevron)
                    }
                    .buttonStyle(.plain)
                }
                Text("u.shield.scope").font(.caption).foregroundStyle(t.mut)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 12)
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .refreshable { await protection.refresh() }
    }

    // MARK: Hero: the shield in its ring of panes, the count, the verdict

    private var hero: some View {
        VStack(spacing: 0) {
            PaneRing(closed: facts.countedClosed, next: next.flatMap { counted.firstIndex(of: $0) },
                     checked: facts.checked, size: 196, line: 7) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 122, height: 122)
                    .shadow(color: .black.opacity(0.55), radius: 11, y: 12)
            }
            .accessibilityHidden(true)
            Group {
                if facts.checked { Text("u.sh.ringCount \(closed) \(counted.count)") } else { Text("u.chip.checking") }
            }
            .font(.system(size: 13.5, weight: .semibold))
            .foregroundStyle(!facts.checked ? t.mut : next == nil ? t.gold : amber)
            .padding(.top, 6)
            Group {
                if !facts.checked { Text("u.shield.checking") }
                else if facts.sitesClosed { Text("u.td.adult.closed") }
                else { Text("u.sh.openSites") }
            }
            .font(.uDisplay(25)).foregroundStyle(t.ink).multilineTextAlignment(.center)
            .padding(.top, 4).padding(.bottom, 4)
            .accessibilityAddTraits(.isHeader)
            Group {
                if !facts.checked { Text("u.shield.checkingSub") }
                else if next == nil { Text("u.sh.allWorking \(counted.count)") }
                else if counted.count - closed == 1 { Text("u.sh.ringOpenOne") }
                else { Text("u.sh.ringOpen \(counted.count - closed)") }
            }
            .font(.system(size: 14)).foregroundStyle(t.mut)
            .multilineTextAlignment(.center).frame(maxWidth: 320)
            .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: The panes, as one list

    /// The counted panes, then a gap, then what keeps them running. The next open pane is
    /// expanded with its reason and the page's one gold button.
    private var panes: some View {
        VStack(spacing: 0) {
            ForEach(Array(counted.enumerated()), id: \.element) { index, pane in
                if index > 0 && pane != next { divider }
                if pane == next { nextPane(pane, first: index == 0) } else { paneLink(pane) }
            }
            Rectangle().fill(t.cv).frame(height: 8)
            Text("u.sh.support").font(.system(size: 12, weight: .semibold)).foregroundStyle(t.mut)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 14).padding(.top, 12).padding(.bottom, 2)
            ForEach(Array(support.enumerated()), id: \.element) { index, pane in
                if index > 0 { divider }
                paneLink(pane)
            }
        }
        .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private func paneLink(_ pane: UnrotShieldFacts.Pane) -> some View {
        NavigationLink {
            UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
        } label: {
            paneRow(pane, trailing: AnyView(state(pane)))
        }
        .buttonStyle(.plain)
    }

    private func nextPane(_ pane: UnrotShieldFacts.Pane, first: Bool) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            paneRow(pane, trailing: AnyView(Text("u.sh.next").font(.system(size: 13, weight: .semibold)).foregroundStyle(amber)))
            (Text(uKey("u.sh.off.", pane.rawValue)).fontWeight(.semibold) + Text(uKey("u.sh.why.", pane.rawValue)))
                .font(.system(size: 13.5)).foregroundStyle(t.ink.opacity(0.82))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 14).padding(.bottom, 12)
            NavigationLink {
                UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
            } label: {
                Text("u.sh.fix").font(.system(size: 16, weight: .semibold)).foregroundStyle(t.goldInk)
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

    private func paneRow(_ pane: UnrotShieldFacts.Pane, trailing: AnyView) -> some View {
        HStack(spacing: 12) {
            Image(art(pane)).resizable().scaledToFit().frame(width: 36, height: 36)
                .shadow(color: .black.opacity(0.45), radius: 2, y: 3)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 1) {
                Text(uKey("u.pane.", pane.rawValue)).font(.system(size: 15.5, weight: .semibold)).foregroundStyle(t.ink).lineLimit(1)
                Text(uKey("u.pane.", pane.rawValue + ".sub")).font(.system(size: 12.5)).foregroundStyle(t.mut)
                    .lineLimit(2).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 6)
            trailing
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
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
            Text(label).font(.system(size: 12)).foregroundStyle(t.mut).multilineTextAlignment(.center).lineLimit(2)
        }
        .frame(maxWidth: .infinity, minHeight: 56)
        .padding(.vertical, 11).padding(.horizontal, 6)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    // MARK: Rows

    private func art(_ pane: UnrotShieldFacts.Pane) -> String {
        ["feeds": "obj_dial", "safari": "obj_globe", "everyApp": "obj_mobile", "screenTime": "obj_eye", "lock": "obj_lock"][pane.rawValue] ?? "obj_shield"
    }

    private func state(_ pane: UnrotShieldFacts.Pane) -> some View {
        let on = facts.on[pane] == true
        return HStack(spacing: 8) {
            Text(on ? "u.pane.on" : (pane == .lock ? "u.pane.optional" : "u.pane.off"))
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(on ? t.gold : t.mut)
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(on ? t.gold.opacity(0.14) : Color.white.opacity(0.06), in: Capsule())
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
        }
    }

    private var chevron: AnyView {
        AnyView(Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut))
    }

    private var divider: some View {
        Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1).padding(.leading, 62)
    }

    private func section(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.uDisplay(19)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
            .padding(.top, 22).padding(.bottom, 10)
    }

    private func card<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(spacing: 0) { content() }
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private func row(_ art: String, _ title: Text, _ sub: Text, trailing: AnyView) -> some View {
        HStack(spacing: 12) {
            UObjectWell(art: art, size: 30, inset: 3, corner: 8)
            VStack(alignment: .leading, spacing: 1) {
                title.font(.system(size: 16, weight: .semibold)).foregroundStyle(t.ink)
                sub.font(.system(size: 13)).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 6)
            trailing
        }
        .padding(.horizontal, 14).padding(.vertical, 13)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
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
                    arc.stroke(t.gold.opacity(0.22), style: StrokeStyle(lineWidth: line * 2.4, lineCap: .round))
                    arc.stroke(LinearGradient(colors: [Color(red: 0.969, green: 0.902, blue: 0.733), t.goldBot],
                                              startPoint: .top, endPoint: .bottom),
                               style: StrokeStyle(lineWidth: line, lineCap: .round))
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
        Text("sites.scope").font(.caption).foregroundStyle(t.mut)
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

// MARK: - Rules, as the phone prototype draws it

/// Unrot's Rules on iPhone (design/unrot-phone-prototype-2026-11-24): what runs now, what
/// starts later, and ideas. iPhone keeps one Screen Time rule plus Focus, so that is what
/// is listed; nothing here pretends to be the Mac's full rule book.
struct UnrotRulesPage: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    let onRule: () -> Void
    let onFocus: () -> Void

    @Environment(\.uTones) private var t
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        TimelineView(.periodic(from: .now, by: 30)) { context in
            let now = context.date
            let config = usage.configuration
            let quietWaiting = config.map { $0.mode == .quietHours && !$0.windowActive(deviceNow: now, trustedNow: protection.trustedNow) } ?? false
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    HStack {
                        Text("u.tab.rules").font(.uDisplay(36)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                        Spacer()
                        // With no rule yet the page's one gold button is "Write this rule" below.
                        if config != nil {
                            Button(action: onRule) {
                                Image(systemName: "plus").font(.system(size: 17, weight: .bold)).foregroundStyle(t.goldInk)
                                    .frame(width: 38, height: 38).background(t.goldFill, in: Circle())
                            }
                            .buttonStyle(UPressStyle())
                            .accessibilityLabel(Text("u.ru.newRule"))
                        }
                    }
                    .padding(.top, 6)
                    if config != nil || store.focusActive || store.feed[store.today(now)] != nil { subline(now) }
                    if config != nil || store.focusActive {
                        UDayBar(config: config, focusFrom: store.focusActive ? store.focusUntil - Double(store.focusLength * 60) : nil,
                                focusUntil: store.focusActive ? store.focusUntil : nil, now: now)
                            .padding(.top, 14)
                    }
                    if config == nil && !store.focusActive { firstRule }
                    if store.focusActive || (config != nil && !quietWaiting) { section("u.ru.now") }
                    if store.focusActive { focusRow(now) }
                    if let config, !quietWaiting { ruleRow(config, waiting: false, now: now) }
                    if let config, quietWaiting {
                        section("u.ru.upcoming")
                        ruleRow(config, waiting: true, now: now)
                    }
                    section("u.ru.ideas")
                    HStack(spacing: 9) {
                        tile("u.ru.focusNow", systemImage: "play.fill", action: onFocus)
                        tile("u.ru.newRule", systemImage: "plus", action: onRule)
                    }
                    .padding(.bottom, 9)
                    if config == nil {
                        if store.focusActive { suggestion("obj_hourglass", "u.ru.idea.limit", "u.ru.idea.limitBody", "u.ru.add", action: onRule) }
                        suggestion("obj_moon", "u.ru.idea.quiet", "u.ru.idea.quietBody", "u.ru.add", action: onRule)
                    }
                    NavigationLink { UnrotWebOnlyView() } label: {
                        suggestionLabel("obj_star", "u.ru.idea.web", "u.ru.idea.webBody", "u.ru.seeHow")
                    }
                    .buttonStyle(UPressStyle())
                    Text("u.ru.oneRule").font(.caption).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true).padding(.top, 10)
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 120)
                .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
    }

    /// Day one: one rule, already written, and the page's one gold button.
    private var firstRule: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("u.ru.first.kicker").font(.system(size: 12, weight: .semibold)).foregroundStyle(t.gold)
                .textCase(.uppercase).tracking(0.8)
            HStack(alignment: .top, spacing: 12) {
                Image("obj_hourglass").resizable().scaledToFit().frame(width: 46, height: 46)
                    .shadow(color: .black.opacity(0.45), radius: 3, y: 4).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text("u.ru.first.title").font(.uDisplay(22)).foregroundStyle(t.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text("u.ru.idea.limitBody").font(.system(size: 13.5)).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.top, 10)
            Button(action: onRule) {
                Text("u.ru.first.go").font(.system(size: 16, weight: .semibold)).foregroundStyle(t.goldInk)
                    .frame(maxWidth: .infinity, minHeight: 50)
                    .background(t.goldFill, in: Capsule())
                    .shadow(color: t.gold.opacity(0.22), radius: 10, y: 6)
            }
            .buttonStyle(UPressStyle())
            .padding(.top, 14)
        }
        .padding(16)
        .background(LinearGradient(colors: [t.gold.opacity(0.11), t.gold.opacity(0.03)], startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(t.gold.opacity(0.32), lineWidth: 1) }
        .padding(.top, 14)
    }

    private func subline(_ now: Date) -> some View {
        let pauses = store.breathsToday(now) + (PauseStore.todayCount(now: now) ?? 0)
        return Group {
            if let used = store.feed[store.today(now)] {
                Text("u.ru.sub \(UnrotFormat.short(minutes: used)) \(pauses)")
            } else {
                Text("u.ru.subNoFeed \(pauses)")
            }
        }
        .font(.subheadline).foregroundStyle(t.mut)
    }

    private func focusRow(_ now: Date) -> some View {
        let left = FocusClock.remaining(until: store.focusUntil, now: now)
        return Button(action: onFocus) {
            card("obj_target", Text("u.ru.focus"), Text("u.ru.focusLeft \(FocusClock.text(seconds: left))"), pill: Text("u.ru.focusing"))
        }
        .buttonStyle(UPressStyle())
    }

    private func ruleRow(_ config: AppUsageConfiguration, waiting: Bool, now: Date) -> some View {
        let art = ["pause": "obj_pause", "always": "obj_lock", "dailyBudget": "obj_hourglass", "quietHours": "obj_moon"][config.mode.rawValue] ?? "obj_dial"
        let pill: Text = {
            if waiting, let minutes = minutesUntilStart(config, now: now) { return Text("u.ru.in \(UnrotFormat.short(minutes: minutes))") }
            switch config.mode {
            case .pause: return Text("u.ru.pausing")
            case .dailyBudget: return Text("u.ru.limiting")
            case .always, .quietHours: return Text("u.ru.closed")
            }
        }()
        return Button(action: onRule) {
            card(art, Text(RuleSummary.name(config.mode)), Text(RuleSummary.sentence(config)), pill: pill)
        }
        .buttonStyle(UPressStyle())
    }

    private func minutesUntilStart(_ config: AppUsageConfiguration, now: Date) -> Int? {
        var date = now
        for step in 1...(7 * 288) {
            date = now.addingTimeInterval(Double(step * 300))
            if config.windowActive(deviceNow: date, trustedNow: nil) { return step * 5 }
        }
        return nil
    }

    private func card(_ art: String, _ title: Text, _ sub: Text, pill: Text) -> some View {
        HStack(spacing: 12) {
            UObjectWell(art: art, size: 36, inset: 4, corner: 10)
            VStack(alignment: .leading, spacing: 1) {
                title.font(.system(size: 16, weight: .semibold)).foregroundStyle(t.ink).lineLimit(1)
                sub.font(.system(size: 13)).foregroundStyle(t.mut).lineLimit(1)
            }
            Spacer(minLength: 6)
            pill.font(.system(size: 12, weight: .medium)).foregroundStyle(t.gold).lineLimit(1).fixedSize()
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(t.gold.opacity(0.12), in: Capsule())
                .overlay { Capsule().strokeBorder(t.gold.opacity(0.26)) }
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
        }
        .padding(.horizontal, 14).padding(.vertical, 13)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .padding(.bottom, 9)
        .accessibilityElement(children: .combine)
    }

    private func tile(_ title: LocalizedStringKey, systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: systemImage).font(.subheadline.weight(.bold)).foregroundStyle(t.gold)
                Text(title).font(.system(size: 15, weight: .semibold)).foregroundStyle(t.ink)
            }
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
                Text(title).font(.system(size: 15, weight: .semibold)).foregroundStyle(t.ink)
                Text(body).font(.system(size: 13)).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 6)
            Text(action).font(.system(size: 14, weight: .semibold)).foregroundStyle(t.gold)
        }
        .padding(14)
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.mut.opacity(0.45), style: StrokeStyle(lineWidth: 1.2, dash: [5, 4])) }
        .padding(.bottom, 9)
        .contentShape(Rectangle())
    }

    private func section(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.uDisplay(19)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
            .padding(.top, 22).padding(.bottom, 10)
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
