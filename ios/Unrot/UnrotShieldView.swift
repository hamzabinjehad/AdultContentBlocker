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
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var glow = false

    private let panes = UnrotShieldFacts.Pane.allCases
    private var closed: Int { panes.filter { facts.on[$0] == true }.count }
    /// What to fix first: adult layers before feeds, then the lock.
    private var firstOpen: UnrotShieldFacts.Pane? {
        guard facts.checked else { return nil }
        return [UnrotShieldFacts.Pane.safari, .everyApp, .screenTime, .feeds, .lock].first { facts.on[$0] != true }
    }
    private var sitesClosed: Bool { facts.on[.safari] == true || facts.on[.everyApp] == true || facts.on[.screenTime] == true }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Text("u.tab.shield").font(.uDisplay(36)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                    Spacer()
                    chip
                }
                .padding(.top, 6)
                hero.padding(.top, 4)
                cover.padding(.top, 12)
                section("u.sh.ownLists")
                card {
                    NavigationLink { UnrotBlockListsView(protection: protection, usage: usage) } label: {
                        row("obj_notebook", Text("u.sh.always"),
                            Text("u.sh.alwaysBody \(protection.customSites.count) \(facts.ruleApps)"), trailing: chevron)
                    }
                    .buttonStyle(.plain)
                }
                section("u.sh.five")
                card {
                    ForEach(Array(panes.enumerated()), id: \.element) { index, pane in
                        if index > 0 { divider }
                        NavigationLink {
                            UnrotPaneDestination(pane: pane, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
                        } label: {
                            row(art(pane), Text(uKey("u.pane.", pane.rawValue)), Text(uKey("u.pane.", pane.rawValue + ".sub")),
                                trailing: AnyView(state(pane)))
                        }
                        .buttonStyle(.plain)
                    }
                }
                section("u.sh.more")
                card {
                    NavigationLink {
                        UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice)
                    } label: {
                        row("obj_lock", Text("u.sh.hardToDelete"), Text("u.sh.hardToDeleteBody"), trailing: chevron)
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
                            .labelsHidden().tint(Color(red: 0.204, green: 0.78, blue: 0.349))))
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
        .onAppear { glow = true }
    }

    // MARK: Header chip and hero

    private var chip: some View {
        let closedPanes = panes.map { facts.on[$0] == true }
        let open = closedPanes.filter { !$0 }.count
        return HStack(spacing: 9) {
            PaneDome(closed: closedPanes)
            Group {
                if !facts.checked { Text("u.chip.checking") }
                else if open == 0 { Text("u.td.chip.closed") }
                else { Text("u.chip.open \(open)") }
            }
            .font(.system(size: 12.5, weight: .semibold)).lineLimit(1).fixedSize()
            .foregroundStyle(facts.checked && open == 0 ? Color(red: 0.953, green: 0.918, blue: 0.839) : Color(red: 1, green: 0.773, blue: 0.541))
        }
        .padding(.leading, 10).padding(.trailing, 12)
        .frame(height: 34)
        .background(LinearGradient(colors: [Color(white: 0.21), Color(white: 0.14)], startPoint: .top, endPoint: .bottom), in: Capsule())
        .overlay { Capsule().strokeBorder(Color.white.opacity(0.08)) }
        .accessibilityElement(children: .combine)
    }

    private var hero: some View {
        let warn = firstOpen != nil
        let glowColor = warn ? Color(red: 0.949, green: 0.651, blue: 0.353) : t.gold
        return VStack(spacing: 4) {
            ZStack {
                Circle()
                    .fill(RadialGradient(colors: [glowColor.opacity(glow && !reduceMotion ? 0.32 : 0.22), .clear],
                                         center: .center, startRadius: 0, endRadius: 80))
                    .frame(width: 168, height: 168)
                    .animation(reduceMotion ? nil : .easeInOut(duration: 2.25).repeatForever(autoreverses: true), value: glow)
                Image("obj_shield").resizable().scaledToFit().frame(width: 138, height: 138)
                    .shadow(color: .black.opacity(0.55), radius: 11, y: 12)
                    .accessibilityHidden(true)
            }
            Text(sitesClosed || !facts.checked ? "u.td.adult.closed" : "u.sh.openSites")
                .font(.uDisplay(25)).foregroundStyle(t.ink).multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            sentence
                .font(.system(size: 14.5)).foregroundStyle(t.mut)
                .multilineTextAlignment(.center).frame(maxWidth: 300)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, 10)
            if let first = firstOpen {
                NavigationLink {
                    UnrotPaneDestination(pane: first, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice)
                } label: {
                    Text("u.sh.fix").font(.system(size: 16, weight: .semibold)).foregroundStyle(t.goldInk)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .background(t.goldFill, in: Capsule())
                        .shadow(color: t.gold.opacity(0.25), radius: 10, y: 6)
                }
                .buttonStyle(UPressStyle())
            }
        }
        .frame(maxWidth: .infinity)
    }

    private var sentence: Text {
        guard facts.checked else { return Text("u.shield.checkingSub") }
        guard let first = firstOpen else { return Text("u.sh.allWorking \(panes.count)") }
        let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
        return Text("u.sh.someWorking \(closed) \(panes.count)") + Text(verbatim: " ")
            + Text(uKey("u.sh.off.", first.rawValue)).foregroundColor(amber).fontWeight(.semibold)
            + Text(uKey("u.sh.why.", first.rawValue))
    }

    private var cover: some View {
        HStack(spacing: 8) {
            coverTile(facts.listCount > 0 ? facts.listCount.formatted(.number.notation(.compactName)) : "—", "u.sh.num.sites")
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
        ["feeds": "obj_dial", "safari": "obj_star", "everyApp": "obj_shield", "screenTime": "obj_hourglass", "lock": "obj_lock"][pane.rawValue] ?? "obj_shield"
    }

    private func state(_ pane: UnrotShieldFacts.Pane) -> some View {
        let on = facts.on[pane] == true
        return HStack(spacing: 8) {
            Text(on ? "u.pane.on" : (pane == .lock ? "u.pane.optional" : "u.pane.off"))
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(on ? t.gold : (pane == .lock ? t.mut : Color(red: 1, green: 0.773, blue: 0.541)))
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(on ? t.gold.opacity(0.14) : Color(red: 0.949, green: 0.651, blue: 0.353).opacity(pane == .lock ? 0 : 0.16), in: Capsule())
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
        }
    }

    private var chevron: AnyView {
        AnyView(Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut))
    }

    private var divider: some View {
        Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1).padding(.leading, 56)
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
                        Button(action: onRule) {
                            Image(systemName: "plus").font(.system(size: 17, weight: .bold)).foregroundStyle(t.goldInk)
                                .frame(width: 38, height: 38).background(t.goldFill, in: Circle())
                        }
                        .buttonStyle(UPressStyle())
                        .accessibilityLabel(Text("u.ru.newRule"))
                    }
                    .padding(.top, 6)
                    subline(now)
                    section("u.ru.now")
                    if store.focusActive { focusRow(now) }
                    if let config, !quietWaiting { ruleRow(config, waiting: false, now: now) }
                    if !store.focusActive && (config == nil || quietWaiting) {
                        Text("u.ru.nothingNow").font(.subheadline).foregroundStyle(t.mut).padding(.bottom, 6)
                    }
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
                        suggestion("obj_hourglass", "u.ru.idea.limit", "u.ru.idea.limitBody", "u.ru.add", action: onRule)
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
