import SwiftUI
import UIKit

/// The Islamic edition after the first run, as in the prototype: Home, Progress, Help in the middle,
/// Library and Tools. Tools opens the existing protection screens unchanged, so nothing is lost.
struct HisnShell: View {
    @ObservedObject var protection: ProtectionController
    @Binding var language: String
    @Environment(\.hisnLook) private var look
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var usage = AppUsageController()
    @StateObject private var vault = PasscodeVaultController()
    @StateObject private var lockDevice = LockConfirmationDevice()
    @State private var tab = 0
    /// Tapping the tab you are on takes it back to its first page: its navigation is rebuilt under a new id.
    @State private var roots = [0, 0, 0, 0, 0]
    /// The bar steps aside while the keyboard is up, so it never sits between the keyboard and the field.
    @State private var typing = false
    @State private var showingHelp = false
    @State private var showingBreath = false
    @State private var showingSlip = false
    @State private var showingPause = false
    @State private var pausePrompt: HisnPausePrompt?
    @State private var showingSetup = false
    @State private var showingApps = false
    @State private var showingSupport = false
    @State private var showingNotNow = false
    @State private var showingLists = false
    @State private var showingSettings = false
    @State private var showingShield = false
    @State private var calm: HisnCalmItem?
    @State private var milestone: HisnMilestoneItem?
    @State private var dayEnd = false
    @State private var pauseCount: Int?
    @State private var practiceDays: Set<String> = []
    @State private var streak = 0
    private let helpTag = 9

    var body: some View {
        // The prototype's flat bar: four tabs and a red Help button in the middle. Each tab keeps its
        // own navigation, so leaving a tab and coming back returns to where the person was.
        ZStack {
            page(0) { NavigationStack { HisnHomeView(protection: protection, onProgress: { tab = 1 }, onLibrary: { tab = 3 }, onTools: { tab = 4 },
                                                     onSettings: { showingSettings = true }, onShield: { showingShield = true },
                                                     onCalmPreview: { calm = HisnCalmItem(prayer: HisnPrayers.times().nextOfFive(HisnPrayers.nowMinutes()), preview: true) },
                                                     onScreenTimeSetup: { showingSetup = true }) } }
            page(1) { NavigationStack { HisnProgressView() } }
            page(3) { NavigationStack { HisnLibraryView() } }
            page(4) { NavigationStack { tools } }
        }
        // A frosted band under the clock, so cards scrolling up never run into the status bar.
        .safeAreaInset(edge: .top, spacing: 0) {
            Color.clear.frame(height: 0)
                .background(look.sky.ignoresSafeArea(edges: .top))
                .overlay(alignment: .top) {
                    LinearGradient(colors: [look.sky, look.sky.opacity(0)], startPoint: .top, endPoint: .bottom)
                        .frame(height: 18).allowsHitTesting(false)
                }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if !typing { HisnTabBar(tab: $tab, onAgain: { roots[$0] += 1 }, onHelp: { showingHelp = true }) }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in typing = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in typing = false }
        // A tap on a widget lands here: hisn://help opens Help, the others go to their tab.
        .onOpenURL { url in
            guard url.scheme == "hisn" else { return }
            switch url.host {
            case "help": showingHelp = true
            case "progress": tab = 1
            case "library": tab = 3
            default: tab = 0
            }
        }
        .tint(look.pri)
        .fullScreenCover(isPresented: $showingHelp) {
            HisnHelpView(onBreathe: { showingSupport = true }, onSlip: { showingSlip = true }, onClose: { showingHelp = false })
                .hisnEnvironment(look)
                .fullScreenCover(isPresented: $showingSupport) {
                    HisnSupportView(onBreathe: { showingBreath = true }, onClose: { showingSupport = false }, onNotNow: { showingNotNow = true })
                        .hisnEnvironment(look)
                        .fullScreenCover(isPresented: $showingNotNow) {
                            HisnNotNowView(onClose: { showingNotNow = false },
                                           onPassed: { showingNotNow = false; showingSupport = false; showingHelp = false })
                                .hisnEnvironment(look)
                        }
                        .fullScreenCover(isPresented: $showingBreath) {
                            HisnBreatheView(onClose: { showingBreath = false; showingSupport = false; showingHelp = false }).hisnEnvironment(look)
                        }
                }
                .fullScreenCover(isPresented: $showingSlip) {
                    HisnComeBackView(onClose: { showingSlip = false; showingHelp = false },
                                     onBlockPage: { showingSlip = false; showingHelp = false; showingLists = true })
                        .hisnEnvironment(look)
                }
        }
        .fullScreenCover(isPresented: $showingPause) { PauseView(onClose: { showingPause = false; refreshDerivedState() }) }
        .fullScreenCover(item: $pausePrompt) { prompt in
            // The shield's pause action hands the request to the app; this is the only place it becomes a session.
            PauseRuleGrantView(usage: usage, appName: prompt.request.appName, onClose: { pausePrompt = nil; refreshDerivedState() })
        }
        .sheet(isPresented: $showingSettings) {
            NavigationStack { settingsPage.toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Done", "تم")) { showingSettings = false } } } }
                .hisnEnvironment(look)
        }
        .sheet(isPresented: $showingLists) {
            NavigationStack {
                List { CustomSitesSection(protection: protection) }.listStyle(.insetGrouped).hnListRoom()
                    .navigationTitle(ia("Your lists", "قوائمك"))
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Done", "تم")) { showingLists = false } } }
            }
            .hisnEnvironment(look)
        }
        .sheet(isPresented: $showingShield) {
            NavigationStack { shieldPage.toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Done", "تم")) { showingShield = false } } } }
                .hisnEnvironment(look)
        }
        .fullScreenCover(item: $calm) { item in
            HisnPrayerCalmView(prayer: item.prayer,
                               minutesLeft: item.preview ? HisnPrayerCalm.minutes : max(1, Int((HisnPrayerCalm.current()?.end.timeIntervalSinceNow ?? 60) / 60)),
                               onPrayed: {
                                   if !item.preview {
                                       if HisnPrayers.prayed() & (1 << item.prayer) == 0 { HisnPrayers.toggle(item.prayer) }
                                       HisnPrayerCalm.release()
                                   }
                                   calm = nil
                               },
                               onUrgent: { if !item.preview { HisnPrayerCalm.release() }; calm = nil })
                .hisnEnvironment(look)
        }
        .fullScreenCover(item: $milestone) { item in
            HisnMilestoneView(station: item.station, onContinue: { HisnMilestones.markShown(item.station); milestone = nil }).hisnEnvironment(look)
        }
        .fullScreenCover(isPresented: $dayEnd) { HisnDayEndView(onClose: { dayEnd = false }).hisnEnvironment(look) }
        .hisnDebugOpen()
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in checkSeal() }
        .onReceive(NotificationCenter.default.publisher(for: .hisnReckoningSaved)) { _ in showDayEnd() }
        .onAppear { refreshDerivedState(); takePauseRuleRequest(); checkMoments(); HisnHabitSnapshot.write(); Task { await HisnReminders.reschedule() } }
        .onChange(of: scenePhase) { phase in
            if phase == .active { refreshDerivedState(); takePauseRuleRequest(); checkMoments(); Task { await HisnReminders.reschedule() } }
        }
        .onChange(of: protection.checkedAt) { _ in refreshDerivedState() }
    }

    private func page<C: View>(_ index: Int, @ViewBuilder _ content: () -> C) -> some View {
        content()
            .id(roots[index])
            .opacity(tab == index ? 1 : 0)
            .allowsHitTesting(tab == index)
            .accessibilityHidden(tab != index)
    }

    private var tools: some View {
        HisnToolsView(
            protection: protection,
            onBreathe: { showingBreath = true; showingHelp = false },
            shield: AnyView(shieldPage),
            apps: AnyView(AppsView(protection: protection, usage: usage, onProtection: { showingSetup = true }, onPause: { showingPause = true })),
            practice: AnyView(PracticeView(streak: streak, practiceDays: practiceDays, pauseCount: pauseCount, now: protection.now, onPause: { showingPause = true })),
            more: AnyView(MoreView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice, language: $language)),
            setup: AnyView(BlockingLayersSetupView(protection: protection)),
            lock: AnyView(CommitmentSetupView(protection: protection, usage: usage, vault: vault)),
            settings: AnyView(settingsPage))
            .fullScreenCover(isPresented: $showingBreath) { HisnBreatheView(onClose: { showingBreath = false }).hisnEnvironment(look) }
            .sheet(isPresented: $showingSetup) {
                NavigationStack { BlockingLayersSetupView(protection: protection).toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Done", "تم")) { showingSetup = false } } } }
            }
            .sheet(isPresented: $showingApps) {
                NavigationStack { AppsView(protection: protection, usage: usage, onProtection: { showingApps = false; showingSetup = true }, onPause: { showingApps = false; showingPause = true })
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Done", "تم")) { showingApps = false } } } }
            }
    }

    /// Prayer calm running now opens its page; a station reached since the last visit is celebrated once.
    private func checkMoments() {
        HisnPrayerCalm.schedule()
        if calm == nil, let now = HisnPrayerCalm.current() { calm = HisnCalmItem(prayer: now.prayer, preview: false); return }
        if milestone == nil, let station = HisnMilestones.pending(nights: HisnJourney.nights) { milestone = HisnMilestoneItem(station: station); return }
        checkSeal()
    }

    /// The seal page comes once, when the day's third task is done, never over the help flow.
    private func checkSeal() {
        let today = HisnJourney.today
        if HisnHabits.sealed(today) && !HisnHabits.sealShown(today) { showDayEnd() }
    }

    private func showDayEnd() {
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
            guard !showingHelp, calm == nil, milestone == nil, !dayEnd else { return }
            dayEnd = true
        }
    }

    private var settingsPage: some View {
        HisnSettingsView(more: AnyView(MoreView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice, language: $language)))
    }

    private var shieldPage: some View {
        HisnShieldView(protection: protection,
                       setup: AnyView(BlockingLayersSetupView(protection: protection)),
                       apps: AnyView(AppsView(protection: protection, usage: usage, onProtection: { showingSetup = true }, onPause: { showingPause = true })),
                       lock: AnyView(CommitmentSetupView(protection: protection, usage: usage, vault: vault)),
                       lists: AnyView(List { CustomSitesSection(protection: protection) }.listStyle(.insetGrouped).hnListRoom()
                                        .navigationTitle(ia("Your lists", "قوائمك"))),
                       health: AnyView(TodayView(protection: protection, usage: usage, streak: streak, practiceDays: practiceDays, pauseCount: pauseCount,
                                                 onProtection: { showingSetup = true }, onApps: { showingApps = true }, onPause: { showingPause = true },
                                                 onRefresh: { Task { await protection.refresh() } })))
    }

    private func refreshDerivedState() {
        usage.refresh(trustedNow: protection.trustedNow)
        pauseCount = PauseStore.todayCount()
        let store = PauseRuleStore.appGroup
        practiceDays = Set(store.practiceDays())
        streak = store.streak(now: protection.now)
    }

    private func takePauseRuleRequest() {
        guard pausePrompt == nil, !showingPause else { return }
        if let request = usage.takePauseRequest() { pausePrompt = HisnPausePrompt(request: request) }
    }
}

/// The bar rests on the page like a sheet, as on Android: rounded at the top, in the card colour, inside a
/// hairline. The chosen tab has a filled icon that lifts a little and one short line on the top edge that
/// slides from tab to tab. Help is a flat red block in line with the tabs and opens over everything.
struct HisnTabBar: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.accessibilityReduceMotion) private var still
    @Binding var tab: Int
    /// The tab that was tapped while already chosen.
    var onAgain: (Int) -> Void = { _ in }
    let onHelp: () -> Void
    @Namespace private var mark

    private static let help = Color(hex: 0xC8372D)
    private var shape: HisnTopRounded { HisnTopRounded(radius: 24) }

    var body: some View {
        HStack(alignment: .center, spacing: 0) {
            item(0, "house", ia("Home", "الرئيسية"))
            item(1, "chart.bar", ia("Progress", "التقدّم"))
            Button(action: { UIImpactFeedbackGenerator(style: .medium).impactOccurred(); onHelp() }) {
                VStack(spacing: 4) {
                    Image(systemName: "exclamationmark").font(.system(size: 19, weight: .heavy)).foregroundColor(.white)
                        .frame(width: 56, height: 36).background(RoundedRectangle(cornerRadius: 13, style: .continuous).fill(Self.help))
                    Text(ia("Help", "ساعدني")).font(HisnFont.body(11.5, .bold)).foregroundColor(Self.help)
                }
                .frame(maxWidth: .infinity).frame(height: 58)
                .contentShape(Rectangle())
            }
            .buttonStyle(HisnTabPress(still: still))
            .accessibilityLabel(ia("Help now", "ساعدني الآن"))
            item(3, "book", ia("Library", "المكتبة"))
            item(4, "square.grid.2x2", ia("Tools", "الأدوات"))
        }
        .padding(.horizontal, 6).padding(.top, 7).padding(.bottom, 2)
        .background(shape.fill(look.card).ignoresSafeArea(edges: .bottom))
        .overlay(shape.stroke(look.line, lineWidth: 1).ignoresSafeArea(edges: .bottom))
        // A solid surface that takes every touch on it, so a tap between tabs never reaches the page behind.
        .contentShape(Rectangle())
        .animation(still ? nil : .spring(response: 0.34, dampingFraction: 0.72), value: tab)
    }

    private func item(_ index: Int, _ symbol: String, _ label: String) -> some View {
        let on = tab == index
        let color = on ? (look.dark ? look.acc : look.pri) : look.sub
        return Button {
            if tab != index { UISelectionFeedbackGenerator().selectionChanged(); tab = index } else { onAgain(index) }
        } label: {
            VStack(spacing: 4) {
                Image(systemName: on ? symbol + ".fill" : symbol).font(.system(size: 20, weight: on ? .semibold : .regular))
                    .frame(height: 36)
                    .scaleEffect(on && !still ? 1.12 : 1).offset(y: on && !still ? -1 : 0)
                Text(label).font(HisnFont.body(11.5, on ? .bold : .medium)).lineLimit(1).minimumScaleFactor(0.8)
            }
            .foregroundColor(color)
            .frame(maxWidth: .infinity).frame(height: 58)
            .overlay(alignment: .top) {
                if on {
                    Capsule().fill(color).frame(width: 30, height: 6).offset(y: -3).frame(width: 30, height: 3, alignment: .top).clipped().offset(y: -5)
                        .matchedGeometryEffect(id: "mark", in: mark)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(HisnTabPress(still: still))
        .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
    }
}

/// A finger on a tab presses it in a little.
private struct HisnTabPress: ButtonStyle {
    let still: Bool
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !still ? 0.9 : 1)
            .animation(still ? nil : .spring(response: 0.22, dampingFraction: 0.55), value: configuration.isPressed)
    }
}

/// A rectangle rounded only at the top, open at the bottom so the hairline never crosses the home bar.
private struct HisnTopRounded: Shape {
    let radius: CGFloat
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY + 80))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + radius))
        p.addQuadCurve(to: CGPoint(x: r.minX + radius, y: r.minY), control: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - radius, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY + radius), control: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY + 80))
        return p
    }
}

private struct HisnCalmItem: Identifiable { let id = UUID(); let prayer: Int; let preview: Bool }
private struct HisnMilestoneItem: Identifiable { let id = UUID(); let station: HisnStation }

private struct HisnPausePrompt: Identifiable {
    let id = UUID()
    let request: PauseRule.Request
}

extension View {
    /// The look and the reading direction every Hisn sheet needs.
    func hisnEnvironment(_ look: HisnLook) -> some View {
        environment(\.hisnLook, look).environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
    }
}

// MARK: - Shared pieces

/// A plain page in the look: sky colour, a title, scrolling content.
struct HisnPage<Content: View>: View {
    @Environment(\.hisnLook) private var look
    let title: String
    @ViewBuilder let content: Content
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) { content }
                .padding(.horizontal, 18).padding(.bottom, 30).frame(maxWidth: 620).frame(maxWidth: .infinity)
        }
        .background(look.sky.ignoresSafeArea())
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .principal) { Text(title).font(HisnFont.title(18)).foregroundColor(look.ink) } }
        .toolbarBackground(look.sky, for: .navigationBar)
        .preferredColorScheme(look.dark ? .dark : .light)
    }
}

struct HisnKicker: View {
    @Environment(\.hisnLook) private var look
    let text: String
    var body: some View { Text(text).font(HisnFont.body(12.5, .bold)).foregroundColor(look.sub) }
}

/// One saying set like the book, with save and share.
struct HisnSayingCard: View {
    @Environment(\.hisnLook) private var look
    let saying: HisnSaying
    @State private var saved = false
    @State private var expanded = false
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(rtl(saying.text)).font(HisnFont.saying(18)).lineSpacing(8).foregroundColor(look.ink)
                .multilineTextAlignment(.leading).environment(\.layoutDirection, .rightToLeft)
                .frame(maxWidth: .infinity, alignment: .trailing)
                .lineLimit(expanded || saying.text.count <= 320 ? nil : 6)
                .fixedSize(horizontal: false, vertical: true)
            if saying.text.count > 320 && !expanded {
                Button(ia("Read it all", "اقرأ كاملًا")) { expanded = true }.font(HisnFont.body(13, .bold)).foregroundColor(look.pri)
            }
            HStack {
                Text(hisnArabic() ? rtl("— " + saying.source) : "— " + saying.source).font(HisnFont.body(12, .medium)).foregroundColor(look.sub)
                Spacer()
                HisnSayingShareMenu(saying: saying) { Image(systemName: "square.and.arrow.up").frame(width: 30, height: 30) }
                    .foregroundColor(look.sub)
                Button {
                    var s = HisnSayings.shared.saved
                    if s.contains(saying.index) { s.remove(saying.index) } else { s.insert(saying.index) }
                    HisnSayings.shared.saved = s; saved = s.contains(saying.index)
                } label: { Image(systemName: saved ? "heart.fill" : "heart").foregroundColor(saved ? Color(hex: 0xD2526B) : look.sub) }
                .accessibilityLabel(ia("Save", "حفظ"))
            }
        }
        .padding(14).hisnCard(look)
        .onAppear { saved = HisnSayings.shared.saved.contains(saying.index) }
    }
}

// MARK: - Home

struct HisnHomeView: View {
    @ObservedObject var protection: ProtectionController
    let onProgress: () -> Void
    let onLibrary: () -> Void
    let onTools: () -> Void
    var onSettings: () -> Void = {}
    var onShield: () -> Void = {}
    var onCalmPreview: () -> Void = {}
    var onScreenTimeSetup: () -> Void = {}
    @Environment(\.hisnLook) private var look
    @Environment(\.hisnSkyPhase) private var skyPhase
    @AppStorage("hisn.onboard.name") private var name = ""
    @State private var prayedMask = HisnPrayers.prayed()
    @State private var skip = 0
    @State private var refresh = 0

    private var nights: Int { HisnJourney.nights }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                if HisnHabits.isFriday() { HisnFridayCard().padding(.top, 8) }
                hero
                HisnOpenDayCard().padding(.top, -16)
                HisnRoadCard(nights: nights).id(refresh)
                weekStrip.padding(.top, 22)
                prayers
                todayCard
                wisdom
                verse
            }
            .padding(.bottom, 30)
            .frame(maxWidth: 620).frame(maxWidth: .infinity)
        }
        .background(look.sky.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .preferredColorScheme(look.dark ? .dark : .light)
        .onAppear { prayedMask = HisnPrayers.prayed(); refresh += 1 }
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in refresh += 1 }
        .task { await protection.refresh() }
    }

    // The painted hero: greeting and both dates, the nights ring with tonight's watch, the next station, the shield chip.
    private var hero: some View {
        let missing = HisnPermsPage.missing(protection)
        let start = HisnJourney.date(of: HisnJourney.startDay)
        return VStack(spacing: 12) {
                HStack(spacing: 10) {
                    HisnGlassMark(size: 32)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(name.isEmpty ? ia("As-salāmu ʿalaykum", "السلام عليكم") : ia("As-salāmu ʿalaykum, \(name)", "السلام عليكم يا \(name)"))
                            .font(HisnFont.body(16, .bold)).foregroundColor(look.ink)
                        Text(HisnDates.both(Date())).font(HisnFont.body(12)).foregroundColor(look.sub)
                    }
                    Spacer()
                    Button(action: onSettings) {
                        Image(systemName: "person.fill").font(HisnFont.body(15)).foregroundColor(look.ink)
                            .frame(width: 40, height: 40).background(Circle().fill(look.card.opacity(0.85)))
                    }
                    .accessibilityLabel(ia("Settings", "الإعدادات"))
                }
                .padding(.horizontal, 18).padding(.top, 8)
                Button(action: onProgress) {
                    ZStack {
                        // As in the prototype: a white disc inside a thick gold ring, the number in the serif.
                        Circle().fill(look.card).padding(14)
                        // Today's three as three arcs: an open ring asks to be closed.
                        HisnTaskArcs(done: HisnHabits.tasks.map { HisnJourney.done($0) }).padding(5).id(refresh)
                        VStack(spacing: 2) {
                            Text(ia("nights of light", "ليالٍ من النور")).font(HisnFont.body(12, .semibold)).foregroundColor(look.sub)
                            Text("\(nights)").font(HisnFont.number(74)).foregroundColor(look.ink)
                            TimelineView(.periodic(from: .now, by: 1)) { ctx in
                                HStack(spacing: 6) {
                                    Text(Self.watch(ctx.date)).font(.system(size: 13, weight: .semibold).monospacedDigit()).foregroundColor(look.sub)
                                    Circle().fill(look.kept).frame(width: 7, height: 7)
                                }
                                .environment(\.layoutDirection, .leftToRight)
                            }
                        }
                    }
                    .frame(width: 220, height: 220)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(ia("\(nights) nights of light. Your progress", "\(nights) ليالٍ من النور. تقدّمك"))
                HisnTaskLegend(done: HisnHabits.tasks.map { HisnJourney.done($0) }).id(refresh).padding(.top, -4)
                VStack(spacing: 3) {
                    Text(ia("Since \(HisnDates.first(start)) (\(HisnDates.second(start)))", "منذ \(HisnDates.first(start)) (\(HisnDates.second(start)))"))
                        .foregroundColor(look.ink)
                    // The next station is on the road card below, with the gifts between.
                }
                .font(HisnFont.body(13.5)).multilineTextAlignment(.center)
                .padding(.horizontal, 16).padding(.vertical, 9)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(look.card.opacity(0.9)))
                Button(action: onShield) {
                    HStack(spacing: 6) {
                        Image(systemName: "shield.fill").font(HisnFont.body(13))
                        Text(missing == 0 ? ia("Protected · the filters are on", "محميّ · المرشّحات تعمل")
                             : ia("\(missing) protection\(missing > 1 ? "s" : "") off · fix", "\(missing) من الحماية متوقفة · أصلحها"))
                            .font(HisnFont.body(13, .semibold))
                    }
                    .foregroundColor(missing == 0 ? look.kept : Color(hex: 0xB86A12))
                    .padding(.horizontal, 14).padding(.vertical, 8)
                    .background(Capsule().fill(missing == 0 ? look.card.opacity(0.92) : Color(hex: 0xFBEBC8)))
                }
                .buttonStyle(.plain)
                .padding(.bottom, 30)
        }
        .frame(maxWidth: .infinity)
        .background(
            // The living sky (HisnLivingSky.swift): moves slowly, and follows the prayers when the look does.
            HisnLivingSky(look: look, phase: skyPhase, nights: nights, dayDone: HisnHabits.sealed(HisnJourney.today))
                .overlay(LinearGradient(colors: [.clear, .clear, look.sky], startPoint: .top, endPoint: .bottom))
                .ignoresSafeArea(edges: .top)
                .clipped())
    }

    static func watch(_ date: Date) -> String {
        let c = Calendar.current.dateComponents([.hour, .minute, .second], from: date)
        return String(format: "%02d:%02d:%02d", c.hour ?? 0, c.minute ?? 0, c.second ?? 0)
    }

    private var weekStrip: some View {
        HStack(spacing: 4) {
            ForEach((0..<7).reversed(), id: \.self) { back in
                let day = HisnJourney.today - back
                let date = HisnJourney.date(of: day)
                let kept = day < HisnJourney.today && day >= HisnJourney.startDay && !HisnJourney.slipped(day)
                let slip = HisnJourney.slipped(day)
                VStack(spacing: 5) {
                    Text(HisnDates.weekdayLetter(date)).font(HisnFont.body(11, .semibold)).foregroundColor(look.sub)
                    Text("\(Calendar.current.component(.day, from: date))").font(HisnFont.body(12, .semibold))
                        .foregroundColor(kept ? Color(hex: 0x3A2200) : look.sub)
                        .frame(width: 32, height: 32)
                        .background(Circle().fill(kept ? Color(hex: 0xD9A441) : .clear))
                        .overlay(Circle().stroke(slip && HisnHabits.cameBack(after: day) ? HisnSealColors.back : (back == 0 ? look.pri : look.line), lineWidth: kept ? 0 : (back == 0 || slip ? 2 : 1.5)))
                }
                .frame(maxWidth: .infinity)
            }
        }
        // The prototype sets the week on a white card that overlaps the bottom of the landscape.
        .padding(.horizontal, 8).padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(look.card))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(look.line, lineWidth: 1))
        .padding(.horizontal, 16).padding(.top, -22)
        .id(refresh)
    }

    private var prayers: some View {
        let times = HisnPrayers.times()
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                HisnKicker(text: ia("Prayers today", "صلوات اليوم"))
                Spacer()
                Text("\(prayedMask.nonzeroBitCount)/5").font(HisnFont.body(12.5, .bold)).foregroundColor(look.sub)
            }
            TimelineView(.periodic(from: .now, by: 1)) { ctx in
                let now = HisnPrayers.nowMinutes(ctx.date)
                let next = times.nextOfFive(now)
                VStack(spacing: 10) {
                    HStack(spacing: 6) {
                        ForEach(0..<5, id: \.self) { i in
                            let ok = prayedMask & (1 << i) != 0
                            Button {
                                UIImpactFeedbackGenerator(style: .light).impactOccurred()
                                HisnPrayers.toggle(i); prayedMask = HisnPrayers.prayed()
                            } label: {
                                VStack(spacing: 4) {
                                    ZStack {
                                        Circle().fill(ok ? look.kept : look.card).frame(width: 24, height: 24)
                                            .overlay(Circle().stroke(ok ? .clear : look.line, lineWidth: 1.5))
                                        if ok { Image(systemName: "checkmark").font(HisnFont.body(11, .bold)).foregroundColor(.white) }
                                    }
                                    Text(ia(HisnPrayers.names[i].0, HisnPrayers.names[i].1)).font(.system(size: 12, weight: next == i ? .bold : .medium)).foregroundColor(look.ink)
                                    Text(HisnPrayerTimes.hhmm(times.five[i])).font(HisnFont.body(12.5, .semibold)).foregroundColor(look.sub)
                                }
                                .frame(maxWidth: .infinity).padding(.vertical, 8)
                                .background(RoundedRectangle(cornerRadius: 14).fill(next == i ? look.chip : look.soft))
                                .overlay(RoundedRectangle(cornerRadius: 14).stroke(next == i ? look.pri : .clear, lineWidth: 1.5))
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(ok ? .isSelected : [])
                        }
                    }
                    let left = times.minutesUntilNext(now) * 60 - Calendar.current.component(.second, from: ctx.date)
                    Text(ia("\(HisnPrayers.names[next].0) in \(Self.clock(left)) · \(HisnPrayers.place.name)",
                            "\(HisnPrayers.names[next].1) بعد \(Self.clock(left)) · \(HisnPrayers.place.name)"))
                        .font(HisnFont.body(13)).foregroundColor(look.sub)
                }
            }
            HisnPrayerCalmRow(onPreview: onCalmPreview, onSetup: onScreenTimeSetup)
        }
        .padding(14).hisnCard(look, radius: 20).padding(.horizontal, 16)
    }

    static func clock(_ seconds: Int) -> String {
        let s = max(0, seconds)
        return String(format: "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    }

    private var todayCard: some View {
        let tasks: [(String, String, String, String, String, String, AnyView)] = [
            ("adhkar", "misbaha", "Morning adhkār", "أذكار الصباح", "From Ḥiṣn al-Muslim · with a counter", "من حصن المسلم · مع العدّاد", AnyView(HisnAdhkarView())),
            ("read", "quran", "Today's reading", "ورد اليوم", "\(HisnReadingView.todayRef.en) · 2 min", "\(HisnReadingView.todayRef.ar) · دقيقتان", AnyView(HisnReadingView())),
            ("reflect", "lantern", "Evening reckoning", "محاسبة المساء", "A minute, then a note", "دقيقة، ثم ملاحظة", AnyView(HisnReckoningView()))
        ]
        let done = tasks.filter { HisnJourney.done($0.0) }.count
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(ia("Today", "اليوم")).font(HisnFont.body(18, .bold)).foregroundColor(look.ink)
                Spacer()
                Capsule().fill(look.line).frame(width: 80, height: 6)
                    .overlay(alignment: .leading) { Capsule().fill(look.kept).frame(width: 80 * CGFloat(done) / 3, height: 6) }
                    .environment(\.layoutDirection, .leftToRight)
                Text("\(done)/3").font(HisnFont.body(12.5, .bold)).foregroundColor(look.sub)
            }
            ForEach(tasks, id: \.0) { t in
                let ok = HisnJourney.done(t.0)
                NavigationLink(destination: t.6.hisnEnvironment(look)) {
                    HStack(spacing: 10) {
                        Image(systemName: ok ? "checkmark.circle.fill" : "circle").font(HisnFont.body(20)).foregroundColor(ok ? look.kept : look.line)
                        HisnIcon(t.1, 34)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(ia(t.2, t.3)).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                            Text(ia(t.4, t.5)).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                        }
                        Spacer()
                        Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
                    }
                    .padding(.vertical, 6)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(14).hisnCard(look, radius: 20).padding(.horizontal, 16)
        .id(refresh)
    }

    private var wisdom: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                HisnKicker(text: ia("Wisdom for today", "حكمة اليوم"))
                Spacer()
                Button(ia("Another", "غيرها")) { skip += 1 }.font(HisnFont.body(13, .bold)).foregroundColor(look.pri)
                Button(ia("Library", "المكتبة"), action: onLibrary).font(HisnFont.body(13, .bold)).foregroundColor(look.pri).padding(.leading, 8)
            }
            if let s = HisnSayings.shared.daily(skip: skip) {
                HisnQuote(text: s.text, source: s.source)
            }
        }
        .padding(14).hisnCard(look, radius: 20).padding(.horizontal, 16)
    }

    private var verse: some View {
        let v = HisnVerses.today
        return VStack(spacing: 8) {
            HStack {
                Text(ia("Verse of the day", "آية اليوم")).font(HisnFont.body(12.5, .bold)).foregroundColor(look.deepInk.opacity(0.8))
                Spacer()
            }
            HisnVerse(text: v.text, ref: hisnArabic() ? hisnVerseRef(v.ref) : "“\(v.pickthall)” (Pickthall) · \(v.ref)", light: true)
        }
        .padding(16).background(RoundedRectangle(cornerRadius: 20).fill(look.deep)).padding(.horizontal, 16)
    }
}

extension HisnDates {
    /// Both calendars, the one the person's country writes its days in first: Hijri in Saudi Arabia, Gregorian elsewhere.
    static var hijriFirst: Bool { hisnArabic() && (Locale.autoupdatingCurrent.region?.identifier == "SA") }
    static func first(_ d: Date) -> String { hijriFirst ? hijri(d, withYear: false) : gregorian(d) }
    static func second(_ d: Date) -> String { hijriFirst ? gregorian(d) : hijri(d, withYear: false) }
    static func both(_ d: Date) -> String {
        let f = DateFormatter(); f.locale = Locale(identifier: hisnArabic() ? "ar@numbers=latn" : "en"); f.dateFormat = "EEEE"
        return "\(f.string(from: d))\(hisnArabic() ? "،" : ",") \(first(d)) · \(second(d))"
    }
    /// The Hijri months a Gregorian month spans, as "Jumādā al-Ūlā – Jumādā al-Ākhira 1448".
    static func hijriMonths(_ a: Date, _ b: Date) -> String {
        let f = DateFormatter()
        var c = Calendar(identifier: .islamicUmmAlQura)
        let loc = Locale(identifier: hisnArabic() ? "ar@numbers=latn;calendar=islamic-umalqura" : "en@calendar=islamic-umalqura")
        c.locale = loc; f.calendar = c; f.locale = loc
        f.setLocalizedDateFormatFromTemplate("MMMM"); let m1 = f.string(from: a)
        f.setLocalizedDateFormatFromTemplate("MMMMy"); let m2 = f.string(from: b)
        return m1 == f.string(from: b).components(separatedBy: " ").first ? m2 : "\(m1) – \(m2)"
    }
    static func weekdayLetter(_ d: Date) -> String {
        if !hisnArabic() { let f = DateFormatter(); f.locale = Locale(identifier: "en"); f.dateFormat = "EEEEE"; return f.string(from: d) }
        return ["ح", "ن", "ث", "ر", "خ", "ج", "س"][Calendar(identifier: .gregorian).component(.weekday, from: d) - 1]
    }
}

// MARK: - Progress and calendar

struct HisnProgressView: View {
    @Environment(\.hisnLook) private var look
    @State private var fruit = HisnJourney.today

    /// The stations' lines, from the prototype.
    private static let lines: [Int: (String, String)] = [7: ("The first seven nights", "أول سبع ليالٍ"), 14: ("Two weeks of light", "أسبوعان من النور"),
                                                         40: ("A habit is broken", "تنكسر العادة"), 90: ("Three months, walls up", "ثلاثة أشهر، والأسوار قائمة")]
    /// The fruits of lowering the gaze, as the prototype quotes them from al-Jawāb al-Kāfī, pp. 178–180.
    private static let fruits: [(String, String)] = [
        ("It is obeying Allah, the height of a servant's happiness here and hereafter", "امتثالٌ لأمر الله الذي هو غاية سعادة العبد في معاشه ومعاده"),
        ("It gives the heart closeness to Allah", "يورث القلب أنسًا بالله وجمعيّةً عليه"),
        ("It strengthens the heart and gladdens it", "يقوّي القلب ويفرحه"),
        ("It gives the heart light", "يُكسب القلب نورًا"),
        ("It gives true insight", "يورث فراسةً صادقة"),
        ("It gives the heart firmness, courage and strength", "يورث القلب ثباتًا وشجاعةً وقوّة"),
        ("It closes Shayṭān's way into the heart", "يسدّ على الشيطان مدخله من القلب"),
        ("It frees the heart to think about what is good for it", "يفرّغ القلب للفكرة في مصالحه")]

    var body: some View {
        let nights = HisnJourney.nights
        let st = HisnJourney.stations(for: nights)
        let base = st.previous?.nights ?? 0
        let p = nights >= st.next.nights ? 1 : CGFloat(nights - base) / CGFloat(st.next.nights - base)
        HisnPage(title: ia("Your progress", "تقدّمك")) {
            HisnSteadinessCard()
            HisnShelfCard()
            HisnHarvestRow()
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .lastTextBaseline, spacing: 8) {
                    Text("\(nights)").font(HisnFont.number(60)).foregroundColor(look.ink)
                    Text(ia("nights of light", "ليالٍ من النور")).font(HisnFont.body(14)).foregroundColor(look.sub)
                }
                HStack(spacing: 10) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ia("Next station", "المحطة التالية")).font(HisnFont.body(11)).foregroundColor(look.sub)
                        Text(st.next.name).font(HisnFont.title(16)).foregroundColor(look.ink)
                        Text(ia("\(max(0, st.next.nights - nights)) nights to go", "بقي \(max(0, st.next.nights - nights)) ليالٍ")).font(HisnFont.body(12)).foregroundColor(look.acc)
                    }
                    Spacer()
                    HisnIcon(st.next.icon, 40)
                }
                .padding(12).background(RoundedRectangle(cornerRadius: 16).fill(look.chip))
                GeometryReader { g in
                    Capsule().fill(look.line).overlay(alignment: .leading) { Capsule().fill(look.acc).frame(width: g.size.width * p) }
                }
                .frame(height: 8)
            }
            .padding(16).hisnCard(look, radius: 22)

            journey(nights: nights, next: st.next)

            HisnRecoveryCard()
            HisnVictoriesCard()

            let week = (0..<7).map { HisnJourney.today - $0 }
            let prayedWeek = week.reduce(0) { $0 + HisnPrayers.prayed($1).nonzeroBitCount }
            let monthDays = (0..<30).map { HisnJourney.today - $0 }
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                stat(ia("Longest run", "أطول سلسلة"), "\(Self.longestRun())", ia("nights", "ليلة"))
                stat(ia("Turned back in time", "رجعتَ في الوقت"), "\(monthDays.filter { HisnJourney.turnedBack($0) }.count)", ia("times this month", "مرات هذا الشهر"))
                stat(ia("Nights kept", "ليالٍ محفوظة"), "\(monthDays.filter { Self.kept($0) }.count)", ia("last 30 days", "آخر 30 يومًا"))
                stat(ia("Prayers marked", "صلوات علّمتها"), "\(Int((Double(prayedWeek) / 35 * 100).rounded()))%", ia("last 7 days", "آخر 7 أيام"))
            }
            weeks
            NavigationLink(destination: HisnCalendarView().hisnEnvironment(look)) {
                HStack {
                    Image(systemName: "calendar").foregroundColor(look.pri)
                    Text(ia("Open the calendar", "افتح التقويم")).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                    Text(ia("· notes for each night", "· ملاحظة لكل ليلة")).font(HisnFont.body(13)).foregroundColor(look.sub)
                    Spacer()
                    Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
                }
                .padding(14).hisnCard(look, radius: 18)
            }
            .buttonStyle(.plain)
            let f = Self.fruits[((fruit % Self.fruits.count) + Self.fruits.count) % Self.fruits.count]
            Button { fruit += 1 } label: {
                VStack(alignment: .leading, spacing: 8) {
                    HisnKicker(text: ia("Fruit of lowering the gaze · Ibn al-Qayyim", "من ثمار غضّ البصر · ابن القيم"))
                    Text(ia(f.0, rtl(f.1))).font(hisnArabic() ? HisnFont.saying(20) : HisnFont.title(18)).foregroundColor(look.ink)
                        .frame(maxWidth: .infinity, alignment: .leading).fixedSize(horizontal: false, vertical: true)
                    Text(ia("al-Jawāb al-Kāfī, pp. 178–180 · tap for the next", "الجواب الكافي، ص 178–180 · اضغط للتالية")).font(HisnFont.body(12)).foregroundColor(look.sub)
                }
                .padding(16).hisnCard(look, radius: 20)
            }
            .buttonStyle(.plain)
        }
    }

    /// The stations on one line, reached ones in gold, with "you are here" between the last reached and the next.
    private func journey(nights: Int, next: HisnStation) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(HisnJourney.stations.enumerated()), id: \.element.nights) { i, s in
                let reached = nights >= s.nights
                let current = s.nights == next.nights && nights < s.nights
                HStack(spacing: 12) {
                    ZStack {
                        Circle().fill(look.card).frame(width: 48, height: 48)
                            .overlay(Circle().stroke(current ? look.acc : (reached ? look.acc.opacity(0.5) : look.line), lineWidth: current ? 2.5 : 1.5))
                        HisnIcon(s.icon, 32).opacity(reached || current ? 1 : 0.5)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text(s.name).font(HisnFont.title(16)).foregroundColor(look.ink)
                        Text(ia("\(Self.lines[s.nights]?.0 ?? "") · \(s.nights) nights", "\(Self.lines[s.nights]?.1 ?? "") · \(s.nights) ليلة"))
                            .font(HisnFont.body(12.5)).foregroundColor(look.sub)
                    }
                    Spacer()
                    if reached { Text(ia("Reached", "بلغتها")).font(HisnFont.body(12, .bold)).foregroundColor(look.kept) }
                    else if current { Text(ia("\(s.nights - nights) left", "بقي \(s.nights - nights)")).font(HisnFont.body(12, .bold)).foregroundColor(look.acc) }
                }
                .padding(.vertical, 6)
                if i < HisnJourney.stations.count - 1 {
                    let here = reached && HisnJourney.stations[i + 1].nights == next.nights && nights < next.nights
                    HStack(spacing: 10) {
                        Rectangle().fill(reached ? look.acc : look.line).frame(width: 2, height: here ? 30 : 16).padding(.leading, 23)
                        if here {
                            HStack(spacing: 6) {
                                Circle().fill(look.pri).frame(width: 9, height: 9)
                                Text(ia("You are here · night \(nights)", "أنت هنا · الليلة \(nights)")).font(HisnFont.body(12.5, .bold)).foregroundColor(look.ink)
                            }
                        }
                    }
                }
            }
        }
        .padding(14).hisnCard(look, radius: 20)
    }

    private var weeks: some View {
        // Eight weeks of kept nights, newest last. A slip lowers one bar; it never erases the others.
        let counts: [Int] = (0..<8).reversed().map { w in
            (0..<7).filter { Self.kept(HisnJourney.today - 1 - w * 7 - $0) }.count
        }
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                HisnKicker(text: ia("Nights kept, week by week", "الليالي المحفوظة أسبوعًا بأسبوع"))
                Spacer()
                HisnKicker(text: ia("8 weeks", "8 أسابيع"))
            }
            HStack(alignment: .bottom, spacing: 8) {
                ForEach(Array(counts.enumerated()), id: \.offset) { i, c in
                    VStack(spacing: 4) {
                        Text("\(c)").font(HisnFont.body(11, .bold)).foregroundColor(look.sub)
                        RoundedRectangle(cornerRadius: 6).fill(i == counts.count - 1 ? look.acc : look.acc.opacity(0.45))
                            .frame(height: max(4, CGFloat(c) / 7 * 90))
                        Text(i == counts.count - 1 ? ia("now", "الآن") : "\(i + 1)").font(HisnFont.body(11)).foregroundColor(look.sub)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .frame(height: 130, alignment: .bottom)
            Text(ia("Seven is a full week. A slip lowers one bar; it never erases the others.", "سبعة أسبوع كامل. الزلّة تُنقص عمودًا واحدًا، ولا تمحو ما قبله."))
                .font(HisnFont.body(12)).foregroundColor(look.sub)
        }
        .padding(14).hisnCard(look, radius: 20)
    }

    static func kept(_ day: Int) -> Bool { day < HisnJourney.today && day >= HisnJourney.startDay && !HisnJourney.slipped(day) }

    static func longestRun() -> Int {
        var best = 0, run = 0
        var d = HisnJourney.startDay
        while d < HisnJourney.today { if kept(d) { run += 1; best = max(best, run) } else { run = 0 }; d += 1 }
        return best
    }

    private func stat(_ title: String, _ value: String, _ caption: String) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title).font(HisnFont.body(12)).foregroundColor(look.sub)
            Text(value).font(HisnFont.number(30)).foregroundColor(look.ink)
            Text(caption).font(HisnFont.body(12)).foregroundColor(look.sub)
        }
        .frame(maxWidth: .infinity, alignment: .leading).padding(14).hisnCard(look, radius: 18)
    }
}

/// The calendar on its own page, as the prototype opens it from Progress and from My notes.
struct HisnCalendarView: View {
    @Environment(\.hisnLook) private var look
    @State private var month = 0
    /// The day whose note is open under the calendar: today at first, then whichever day is tapped.
    @State private var selected = HisnJourney.today
    @State private var note = ""
    @FocusState private var writing: Bool
    var body: some View {
        HisnPage(title: ia("Your calendar", "تقويمك")) {
            calendar
            noteCard
        }
        .onAppear { note = HisnJourney.note(selected) }
        .toolbar {
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button(ia("Done", "تم")) { writing = false }
            }
        }
    }

    /// Write on the page itself: the note of the chosen day, saved as it is typed.
    private var noteCard: some View {
        let date = HisnJourney.date(of: selected)
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(selected == HisnJourney.today ? ia("Your note for today", "ملاحظتك لهذا اليوم") : ia("Your note for \(HisnDates.first(date))", "ملاحظتك ليوم \(HisnDates.first(date))"))
                    .font(HisnFont.body(12.5, .bold)).foregroundColor(look.acc)
                Spacer()
                if !note.isEmpty { Text(ia("Saved", "محفوظة")).font(HisnFont.body(11.5)).foregroundColor(look.sub) }
            }
            TextField(ia("Write what you want to remember", "اكتب ما تريد أن تتذكّره"), text: $note, axis: .vertical)
                .font(HisnFont.body(15)).foregroundColor(look.ink).lineLimit(4...10).focused($writing)
                .onChange(of: note) { HisnJourney.setNote(selected, $0) }
            NavigationLink(destination: HisnDayView(day: selected).hisnEnvironment(look)) {
                Text(ia("Open this day", "افتح هذا اليوم")).font(HisnFont.body(13, .bold)).foregroundColor(look.pri)
            }
            .buttonStyle(.plain)
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 20)
        .contentShape(Rectangle()).onTapGesture { writing = true }
    }

    private var calendar: some View {
        let cal = Calendar(identifier: .gregorian)
        let monthStart = cal.date(byAdding: .month, value: month, to: cal.date(from: cal.dateComponents([.year, .month], from: Date()))!)!
        let days = cal.range(of: .day, in: .month, for: monthStart)!.count
        let lead = (cal.component(.weekday, from: monthStart) - 1)
        let f = DateFormatter(); f.locale = Locale(identifier: hisnArabic() ? "ar@numbers=latn" : "en"); f.dateFormat = "MMMM yyyy"
        return VStack(spacing: 10) {
            HStack {
                Button { month -= 1 } label: { Image(systemName: hisnArabic() ? "chevron.right" : "chevron.left") }.disabled(month <= -11)
                Spacer()
                VStack(spacing: 2) {
                    Text(f.string(from: monthStart)).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                    Text(HisnDates.hijriMonths(monthStart, cal.date(byAdding: .day, value: days - 1, to: monthStart)!)).font(HisnFont.body(11.5)).foregroundColor(look.sub)
                }
                Spacer()
                Button { month += 1 } label: { Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right") }.disabled(month >= 0)
            }
            .foregroundColor(look.pri)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 6) {
                ForEach(0..<7, id: \.self) { i in
                    Text(hisnArabic() ? ["ح", "ن", "ث", "ر", "خ", "ج", "س"][i] : ["S", "M", "T", "W", "T", "F", "S"][i])
                        .font(HisnFont.body(11, .semibold)).foregroundColor(look.sub)
                }
                ForEach(0..<(lead + days), id: \.self) { i in
                    if i < lead { Color.clear.frame(height: 34) } else {
                        let date = cal.date(byAdding: .day, value: i - lead, to: monthStart)!
                        let day = HisnJourney.dayNumber(date)
                        let kept = day < HisnJourney.today && day >= HisnJourney.startDay && !HisnJourney.slipped(day)
                        let slip = HisnJourney.slipped(day)
                        Button { selected = day; note = HisnJourney.note(day) } label: {
                            Text("\(i - lead + 1)").font(HisnFont.body(12.5, .semibold))
                                .foregroundColor(kept ? Color(hex: 0x3A2200) : (day > HisnJourney.today ? look.sub.opacity(0.4) : look.ink))
                                .frame(width: 34, height: 34)
                                .background(Circle().fill(kept ? (HisnJourney.turnedBack(day) ? Color(hex: 0xF0D9A0) : Color(hex: 0xD9A441)) : .clear))
                                .overlay(Circle().stroke(slip ? (HisnHabits.cameBack(after: day) ? HisnSealColors.back : look.line) : (day == HisnJourney.today ? look.pri : .clear), lineWidth: 2))
                                .overlay(alignment: .bottom) { if !HisnJourney.note(day).isEmpty { Circle().fill(look.acc).frame(width: 4, height: 4).offset(y: 3) } }
                                // The day being written about wears a second, outer ring.
                                .overlay { if day == selected { Circle().stroke(look.pri, lineWidth: 1.5).padding(-3) } }
                                .accessibilityAddTraits(day == selected ? .isSelected : [])
                        }
                        .buttonStyle(.plain)
                        .disabled(day > HisnJourney.today)
                    }
                }
            }
            HStack(spacing: 12) {
                legend(Color(hex: 0xD9A441), ia("Kept", "محفوظة"))
                legend(Color(hex: 0xF0D9A0), ia("Turned back", "رجوع"))
                // The cells ring a slip green once the person came back; it is never shown in red.
                legend(HisnSealColors.back, ia("Slip, then back", "زلّة ثم عودة"), ring: true)
                legend(look.acc, ia("Note", "ملاحظة"))
            }
            .font(HisnFont.body(11.5)).foregroundColor(look.sub)
        }
        .padding(14).hisnCard(look, radius: 20)
    }

    private func legend(_ c: Color, _ t: String, ring: Bool = false) -> some View {
        HStack(spacing: 4) {
            Circle().fill(ring ? .clear : c).overlay(Circle().stroke(c, lineWidth: ring ? 2 : 0)).frame(width: 10, height: 10)
            Text(t)
        }
    }
}

/// One day of the calendar: what was kept, the prayers, and the note for that night.
struct HisnDayView: View {
    @Environment(\.hisnLook) private var look
    let day: Int
    @State private var note = ""
    var body: some View {
        let date = HisnJourney.date(of: day)
        HisnPage(title: HisnDates.first(date)) {
            Text(HisnDates.both(date)).font(HisnFont.body(13)).foregroundColor(look.sub)
            Text(HisnJourney.slipped(day) ? ia("A slip. The door stays open.", "زلّة، والباب ما زال مفتوحًا.")
                 : (day < HisnJourney.startDay ? ia("Before your journey began", "قبل أن تبدأ رحلتك") : ia("A night of light", "ليلة من النور")))
                .font(HisnFont.body(20, .bold)).foregroundColor(look.ink)
            Text(ia("Prayers marked: \(HisnPrayers.prayed(day).nonzeroBitCount) of 5", "صلوات علّمتها: \(HisnPrayers.prayed(day).nonzeroBitCount) من 5"))
                .font(HisnFont.body(14)).foregroundColor(look.sub)
            HisnKicker(text: ia("Your note for this night", "ملاحظتك لهذه الليلة"))
            TextField(ia("What you want to remember", "ما تريد أن تتذكّره"), text: $note, axis: .vertical)
                .lineLimit(3...8).padding(14).hisnCard(look)
            HisnPrimaryButton(label: ia("Save it for this night", "احفظها لليلة")) { HisnJourney.setNote(day, note) }
            HisnQuote(text: "السنة شجرة، والشهور فروعها، والأيام أغصانها، والساعات أوراقها، والأنفاس ثمرها.",
                      source: ia("Ibn al-Qayyim, al-Fawāʾid, p. 240", "ابن القيم، الفوائد، ص 240"))
        }
        .onAppear { note = HisnJourney.note(day) }
    }
}

// MARK: - Library

struct HisnLibraryView: View {
    @Environment(\.hisnLook) private var look
    @State private var tab = 0
    @State private var topic: String?
    @State private var query = ""
    var body: some View {
        let lib = HisnSayings.shared
        HisnPage(title: ia("From the scholars", "من كلام العلماء")) {
            Picker("", selection: $tab) {
                Text(ia("Chosen", "مختارات")).tag(0)
                Text(ia("Library", "المكتبة")).tag(1)
                Text(ia("Saved", "المحفوظة")).tag(2)
            }
            .pickerStyle(.segmented)
            HisnSub(text: ia("\(lib.all.count) sayings on purifying the soul, from Ibn al-Qayyim, Ibn al-Jawzī, Ibn Rajab, Ibn Qudāma and others. Each with its book and page, as written.",
                             "\(lib.all.count) قولًا في تزكية النفس من كلام ابن القيم وابن الجوزي وابن رجب وابن قدامة وغيرهم، مع الكتاب والصفحة، بنصّه كما هو."))
            switch tab {
            case 0:
                chips(lib)
                if let topic {
                    ForEach(lib.filter(topic: topic, query: "").prefix(20), id: \.index) { HisnSayingCard(saying: $0) }
                } else {
                    ForEach((0..<12).compactMap { lib.daily(skip: $0) }, id: \.index) { HisnSayingCard(saying: $0) }
                }
            case 1:
                TextField(ia("Search the sayings", "ابحث في الأقوال"), text: $query).padding(12).hisnCard(look)
                chips(lib)
                ForEach(lib.filter(topic: topic, query: query).prefix(60), id: \.index) { HisnSayingCard(saying: $0) }
            default:
                let saved = lib.all.filter { lib.saved.contains($0.index) }
                if saved.isEmpty { HisnSub(text: ia("Tap the heart on a saying to keep it here.", "اضغط القلب على أي قول لتحفظه هنا."), center: true).padding(.top, 30) }
                ForEach(saved, id: \.index) { HisnSayingCard(saying: $0) }
            }
        }
    }

    /// The topics as wrapping chips, as in the prototype.
    private func chips(_ lib: HisnSayings) -> some View {
        HisnFlow(spacing: 8) {
            chip(nil, ia("All", "الكل"))
            ForEach(lib.topics) { chip($0.key, $0.name) }
        }
    }

    private func chip(_ key: String?, _ label: String) -> some View {
        let on = topic == key
        return Button { topic = key } label: {
            Text(label).font(.system(size: 13, weight: on ? .bold : .regular)).foregroundColor(on ? look.priInk : look.ink)
                .padding(.horizontal, 14).padding(.vertical, 8).background(Capsule().fill(on ? look.pri : look.card))
                .overlay(Capsule().stroke(look.line, lineWidth: on ? 0 : 1))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Tools

struct HisnToolsView: View {
    @Environment(\.hisnLook) private var look
    @ObservedObject var protection: ProtectionController
    let onBreathe: () -> Void
    let shield, apps, practice, more, setup: AnyView
    var lock: AnyView? = nil
    var settings: AnyView? = nil
    @AppStorage("hisn.look") private var lookKey = "fajr"
    @AppStorage("hisn.onboard.instead") private var instead = "wudu,quran,rakah"

    var body: some View {
        // The prototype's list, in its order. Gray screen, guardian and the widget are Android-only and
        // are left out here; every row below opens a working iPhone screen.
        HisnPage(title: ia("Your toolbox", "أدواتك")) {
            HisnKicker(text: ia("For right now", "للحظة الحاضرة"))
            group {
                Button(action: onBreathe) { row("wind", ia("Breathe with dhikr", "تنفّس مع الذكر"), ia("Three rounds of istighfār", "ثلاث جولات من الاستغفار")) }.buttonStyle(.plain)
                NavigationLink(destination: HisnCalendarView().hisnEnvironment(look)) { row("pencil", ia("My notes", "ملاحظاتي"), ia("On your calendar, one per day", "على تقويمك، ملاحظة لكل يوم")) }.buttonStyle(.plain)
                NavigationLink(destination: insteadPage) { row("heart", ia("Instead", "البدائل"), ia("Wuḍūʾ, a page of Qurʾān, a walk", "وضوء، صفحة من القرآن، مشي")) }.buttonStyle(.plain)
                NavigationLink(destination: HisnAdhkarView().hisnEnvironment(look)) { row("sparkles", ia("Adhkār", "الأذكار"), ia("Morning and evening, from Ḥiṣn al-Muslim", "الصباح والمساء من حصن المسلم")) }.buttonStyle(.plain)
            }
            group {
                NavigationLink(destination: HisnLibraryView().hisnEnvironment(look)) { row("book", ia("From the scholars", "من كلام العلماء"), ia("Ibn al-Qayyim, Tazkiyat al-Nufūs", "ابن القيم، تزكية النفوس")) }.buttonStyle(.plain)
            }
            HisnKicker(text: ia("Your rules", "قواعدك"))
            group {
                NavigationLink(destination: apps) { row("hourglass", ia("Open Wait", "انتظار الفتح"), ia("A pause with dhikr before chosen apps", "وقفة مع الذكر قبل التطبيقات المختارة")) }.buttonStyle(.plain)
                NavigationLink(destination: apps) { row("moon", ia("Quiet nights", "الليالي الهادئة"), ia("Apps closed in the hours you choose", "التطبيقات مغلقة في الساعات التي تختارها")) }.buttonStyle(.plain)
                NavigationLink(destination: apps) { row("timer", ia("Daily limits", "الحدود اليومية"), ia("Opens per day, per app", "عدد الفتحات يوميًا لكل تطبيق")) }.buttonStyle(.plain)
                NavigationLink(destination: practice) { row("wind", ia("The pause", "التوقف"), ia("Your pauses and their days", "وقفاتك وأيامها")) }.buttonStyle(.plain)
                NavigationLink(destination: lock ?? more) { row("lock", ia("Lock", "القفل"), ia("Rules can't be loosened", "قواعد لا تُخفَّف")) }.buttonStyle(.plain)
                NavigationLink(destination: setup.navigationTitle(ia("Phone", "الهاتف"))) { row("iphone", ia("Phone", "الهاتف"), ia("Safari, the website filter and Screen Time", "سفاري ومرشّح المواقع ومدة استخدام الجهاز")) }.buttonStyle(.plain)
                NavigationLink(destination: shield) { row("checkmark.shield", ia("Health check", "فحص السلامة"), ia("Is every layer running?", "هل كل طبقة تعمل؟")) }.buttonStyle(.plain)
            }
            HisnKicker(text: ia("You", "أنت"))
            group {
                NavigationLink(destination: lookPage) { row("paintpalette", ia("Look", "المظهر"), HisnSky.follows ? ia("Follows the day", "يتبع يومك") : HisnLook.named(lookKey).name) }.buttonStyle(.plain)
                NavigationLink(destination: HisnCityView().hisnEnvironment(look)) { row("mappin.and.ellipse", ia("City for prayer times", "المدينة لمواقيت الصلاة"), HisnPrayers.place.name) }.buttonStyle(.plain)
                NavigationLink(destination: HisnShareView().hisnEnvironment(look)) { row("square.and.arrow.up", ia("Share the good", "شارك الخير"), ia("The app, your nights, today's saying", "التطبيق، لياليك، قول اليوم")) }.buttonStyle(.plain)
                NavigationLink(destination: settings ?? more) { row("gearshape", ia("Settings", "الإعدادات"), ia("You, prayer times, notifications, language", "أنت، مواقيت الصلاة، الإشعارات، اللغة")) }.buttonStyle(.plain)
            }
        }
    }

    private func group<C: View>(@ViewBuilder _ c: () -> C) -> some View {
        VStack(spacing: 0) { c() }.hisnCard(look, radius: 18)
    }

    private func row(_ symbol: String, _ title: String, _ sub: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol).font(HisnFont.body(15, .medium)).foregroundColor(look.dark ? look.acc : look.pri)
                .frame(width: 36, height: 36).background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(look.chip))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                Text(sub).font(HisnFont.body(12.5)).foregroundColor(look.sub)
            }
            Spacer()
            Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
        }
        .padding(.horizontal, 14).padding(.vertical, 11).contentShape(Rectangle())
    }

    private var insteadPage: some View {
        let keys = Set(instead.split(separator: ",").map(String.init))
        return HisnPage(title: ia("Instead", "البدائل")) {
            HisnSub(text: ia("What you chose to do instead. Tap to change.", "ما اخترت أن تفعله بدلًا من ذلك. اضغط لتغيّره."))
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                ForEach(HisnContent.instead) { o in
                    let on = keys.contains(o.key)
                    Button {
                        var k = instead.split(separator: ",").map(String.init)
                        if let i = k.firstIndex(of: o.key) { k.remove(at: i) } else { k.append(o.key) }
                        instead = k.joined(separator: ",")
                    } label: {
                        HStack(spacing: 8) { HisnIcon(o.icon, 34); Text(o.label).font(.system(size: 13.5, weight: on ? .semibold : .regular)).foregroundColor(look.ink); Spacer(minLength: 0) }
                            .padding(10).frame(maxWidth: .infinity, minHeight: 58).hisnCard(look, fill: on ? look.chip : nil, stroke: on ? look.pri : nil)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .hisnEnvironment(look)
    }

    private var lookPage: some View {
        HisnPage(title: ia("Look", "المظهر")) {
            HisnFollowDayRow()
            ForEach(HisnLook.all, id: \.key) { option in
                let on = option.key == lookKey && !HisnSky.follows
                Button { lookKey = option.key; UserDefaults.standard.set(false, forKey: "hisn.look.auto") } label: {
                    HStack(spacing: 12) {
                        Image(option.background).resizable().scaledToFill().frame(width: 64, height: 64).clipShape(RoundedRectangle(cornerRadius: 12))
                        Text(option.name).font(HisnFont.body(17, .semibold)).foregroundColor(look.ink)
                        Spacer()
                        Image(systemName: on ? "checkmark.circle.fill" : "circle").font(HisnFont.body(22)).foregroundColor(on ? look.pri : look.line)
                    }
                    .padding(12).hisnCard(look, radius: 18, stroke: on ? look.pri : nil)
                }
                .buttonStyle(.plain)
            }
        }
        .hisnEnvironment(look)
    }
}

struct HisnCityView: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""
    var body: some View {
        HisnPage(title: ia("City for prayer times", "المدينة لمواقيت الصلاة")) {
            HisnLocateRow(onDone: { dismiss() })
            TextField(ia("Search", "ابحث"), text: $query).padding(12).hisnCard(look)
            VStack(spacing: 0) {
                ForEach(HisnPlace.all.filter { query.isEmpty || $0.en.lowercased().contains(query.lowercased()) || $0.ar.contains(query) }) { p in
                    Button { HisnPrayers.setPlace(p.key); dismiss() } label: {
                        HStack {
                            Text(p.name).font(HisnFont.body(15)).foregroundColor(look.ink)
                            Spacer()
                            if p.key == HisnPrayers.place.key { Image(systemName: "checkmark").foregroundColor(look.pri) }
                        }
                        .padding(.horizontal, 14).padding(.vertical, 12).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    Divider().overlay(look.line)
                }
            }
            .hisnCard(look)
        }
    }
}

// MARK: - Adhkār with the counter

struct HisnAdhkarView: View {
    @Environment(\.hisnLook) private var look
    @State private var evening = Calendar.current.component(.hour, from: Date()) >= 15
    @State private var index = 0
    @State private var counts: [Int: Int] = [:]

    private var list: [HisnDhikr] { evening ? HisnAdhkar.evening : HisnAdhkar.morning }
    private var allDone: Bool { list.allSatisfy { (counts[$0.number] ?? 0) >= $0.count } }

    var body: some View {
        HisnPage(title: ia("Adhkār", "الأذكار")) {
            Picker("", selection: $evening) {
                Text(ia("Morning", "الصباح")).tag(false)
                Text(ia("Evening", "المساء")).tag(true)
            }
            .pickerStyle(.segmented)
            .onChange(of: evening) { _ in index = 0; counts = [:] }
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(Array(list.enumerated()), id: \.element.number) { i, d in
                            let c = counts[d.number] ?? 0
                            Button { index = i } label: {
                                HStack(spacing: 6) {
                                    Text(d.name).font(HisnFont.body(13, .bold))
                                    Text("\(min(c, d.count))/\(d.count)\(c >= d.count ? " ✓" : "")").font(HisnFont.body(12)).foregroundColor(c >= d.count ? look.kept : look.sub)
                                }
                                .foregroundColor(look.ink).padding(.horizontal, 12).padding(.vertical, 9)
                                .hisnCard(look, radius: 14, stroke: i == index ? look.pri : nil)
                            }
                            .buttonStyle(.plain).id(i)
                        }
                    }
                }
                .onChange(of: index) { i in withAnimation { proxy.scrollTo(i, anchor: .center) } }
            }
            let d = list[min(index, list.count - 1)]
            Text("\(index + 1) / \(list.count)").font(HisnFont.body(12.5, .bold)).foregroundColor(look.sub).frame(maxWidth: .infinity)
            Text(rtl(d.text)).font(.custom("GeezaPro", size: d.text.count > 320 ? 17 : d.text.count > 120 ? 19 : 23)).lineSpacing(10)
                .foregroundColor(look.ink).multilineTextAlignment(.center).environment(\.layoutDirection, .rightToLeft)
                .frame(maxWidth: .infinity).fixedSize(horizontal: false, vertical: true)
            if !d.note.isEmpty {
                Text(rtl(d.note)).font(HisnFont.body(13)).foregroundColor(look.sub).multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity).padding(.top, 4).overlay(alignment: .top) { Rectangle().fill(look.line).frame(height: 1) }
            }
            Text(ia("Ḥiṣn al-Muslim, no. \(d.number)", "حصن المسلم، رقم \(d.number)")).font(HisnFont.body(12.5, .semibold)).foregroundColor(look.sub).frame(maxWidth: .infinity)
            if allDone {
                Text(ia("All done. Alḥamdulillāh.", "تمّت الأذكار. الحمد لله.")).font(HisnFont.body(20, .bold)).foregroundColor(look.ink).frame(maxWidth: .infinity).padding(.top, 10)
            } else {
                let c = counts[d.number] ?? 0
                Button { count(d) } label: {
                    VStack(spacing: 2) {
                        HisnIcon("misbaha", 70)
                        Text("\(c)").font(.system(size: 30, weight: .bold, design: .rounded)).foregroundColor(look.ink)
                        Text(ia("of \(d.count)", "من \(d.count)")).font(HisnFont.body(12)).foregroundColor(look.sub)
                    }
                    .frame(width: 170, height: 170).background(Circle().fill(look.card)).overlay(Circle().stroke(look.line, lineWidth: 1.5))
                }
                .buttonStyle(.plain).frame(maxWidth: .infinity).padding(.top, 8)
                .accessibilityLabel(ia("Count, \(c) of \(d.count)", "سبّح، \(c) من \(d.count)"))
                Text(ia("Tap the beads to count", "اضغط على المسبحة لتعدّ")).font(HisnFont.body(13)).foregroundColor(look.sub).frame(maxWidth: .infinity)
            }
        }
    }

    private func count(_ d: HisnDhikr) {
        let next = min(d.count, (counts[d.number] ?? 0) + 1)
        counts[d.number] = next
        UIImpactFeedbackGenerator(style: next >= d.count ? .medium : .light).impactOccurred()
        if next >= d.count, let following = list.firstIndex(where: { (counts[$0.number] ?? 0) < $0.count }) { index = following }
        if allDone { HisnJourney.markDone("adhkar"); UINotificationFeedbackGenerator().notificationOccurred(.success) }
    }
}

// MARK: - Today's reading: the verse, Pickthall's English, and a scholar's word (never our own explanation)

struct HisnReadingView: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.dismiss) private var dismiss
    private struct Reading { let text, ref, pickthall: String }
    /// Today's verse as the Home row names it, "an-Nūr 30" and "النور 30", like the prototype's "النور 30–31".
    static var todayRef: (en: String, ar: String) {
        let ref = readings[((HisnJourney.today % readings.count) + readings.count) % readings.count].ref
        let parts = ref.split(separator: ":").map(String.init)
        let en = ["24": "an-Nūr", "65": "aṭ-Ṭalāq", "13": "ar-Raʿd", "2": "al-Baqara"][parts[0]] ?? parts[0]
        return ("\(en) \(parts[1])", "\(HisnContent.surahNames[parts[0]] ?? parts[0]) \(parts[1])")
    }
    private static let readings = [
        Reading(text: "قُل لِّلْمُؤْمِنِينَ يَغُضُّوا۟ مِنْ أَبْصَٰرِهِمْ وَيَحْفَظُوا۟ فُرُوجَهُمْ ۚ ذَٰلِكَ أَزْكَىٰ لَهُمْ", ref: "24:30",
                pickthall: "Tell the believing men to lower their gaze and be modest. That is purer for them."),
        Reading(text: "وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا", ref: "65:2", pickthall: "And whosoever keepeth his duty to Allah, Allah will appoint a way out for him."),
        Reading(text: "أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ", ref: "13:28", pickthall: "Verily in the remembrance of Allah do hearts find rest!"),
        Reading(text: "إِنَّ ٱللَّهَ يُحِبُّ ٱلتَّوَّٰبِينَ وَيُحِبُّ ٱلْمُتَطَهِّرِينَ", ref: "2:222",
                pickthall: "Truly Allah loveth those who turn unto Him, and loveth those who have a care for cleanness.")
    ]
    var body: some View {
        let r = Self.readings[((HisnJourney.today % Self.readings.count) + Self.readings.count) % Self.readings.count]
        HisnPage(title: ia("Today's reading", "ورد اليوم")) {
            HisnVerse(text: r.text, ref: hisnArabic() ? hisnVerseRef(r.ref) : "“\(r.pickthall)” (Pickthall) · \(r.ref)", light: true, size: 25)
                .padding(20).background(RoundedRectangle(cornerRadius: 20).fill(look.deep))
            HisnKicker(text: ia("From the scholars", "من كلام العلماء"))
            if let s = HisnSayings.shared.daily(skip: 3) { HisnSayingCard(saying: s) }
            HisnPrimaryButton(label: ia("Mark as read", "تمّت القراءة")) { HisnJourney.markDone("read"); dismiss() }
        }
    }
}

// MARK: - The evening reckoning

struct HisnReckoningView: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.dismiss) private var dismiss
    @State private var prayed = HisnPrayers.prayed()
    @State private var gaze = -1
    @State private var wird = -1
    @State private var thanks = ""
    @State private var forgiven = false
    @State private var intention = ""

    var body: some View {
        HisnPage(title: ia("Evening reckoning", "محاسبة المساء")) {
            HisnQuote(text: "والمقصود أن صلاح القلب بمحاسبة النفس، وفساده بإهمالها والاسترسال معها.",
                      source: ia("Ibn al-Qayyim, Ighāthat al-Lahfān, 1/ 143", "ابن القيم، إغاثة اللهفان، 1/ 143"))
            HisnSub(text: ia("One minute. What was for you today, and what was against you.", "دقيقة واحدة: ما لك اليوم وما عليك."))
            HisnEarlyWarningCard()
            card(ia("Which prayers did you pray on time?", "أيّ الصلوات صلّيتها في وقتها؟")) {
                HStack(spacing: 6) {
                    ForEach(0..<5, id: \.self) { i in
                        let ok = prayed & (1 << i) != 0
                        Button { HisnPrayers.toggle(i); prayed = HisnPrayers.prayed() } label: {
                            Text(ia(HisnPrayers.names[i].0, HisnPrayers.names[i].1)).font(HisnFont.body(12.5, .semibold))
                                .foregroundColor(ok ? .white : look.ink).frame(maxWidth: .infinity).padding(.vertical, 9)
                                .background(Capsule().fill(ok ? look.kept : look.soft))
                        }
                        .buttonStyle(.plain)
                    }
                }
                let n = prayed.nonzeroBitCount
                Text(ia("\(n) of 5", "\(n) من 5") + (n < 5 ? ia(" · make up what you missed before you sleep", " · اقضِ ما فاتك قبل أن تنام") : ia(" · alḥamdulillāh", " · الحمد لله")))
                    .font(HisnFont.body(12.5)).foregroundColor(look.sub)
            }
            card(ia("Your gaze today", "بصرك اليوم")) {
                three($gaze, [ia("I guarded it", "حفظتُه"), ia("I struggled", "جاهدتُ"), ia("I slipped", "زللتُ")])
                if gaze == 2 { Text(ia("The door is open. Say istighfār below, and close tomorrow the door it came from.", "الباب مفتوح. استغفر في الأسفل، وأغلق غدًا الباب الذي جاءت منه.")).font(HisnFont.body(12.5)).foregroundColor(look.sub) }
            }
            card(ia("Your Qurʾān and dhikr", "وردك من القرآن والذكر")) { three($wird, [ia("I read", "قرأتُ"), ia("A little", "قليلًا"), ia("Not today", "لم أقرأ")]) }
            card(ia("One blessing you thank Allah for today", "نعمة تشكر الله عليها اليوم")) {
                TextField(ia("For example: I prayed Fajr with my father", "مثلًا: صلّيت الفجر مع أبي"), text: $thanks).padding(10).background(RoundedRectangle(cornerRadius: 12).fill(look.soft))
            }
            card(ia("Ask forgiveness for what went wrong", "استغفر مما قصّرت فيه")) {
                Text(ia("No need to write it. Allah knows it.", "لا حاجة أن تكتبه، فالله يعلمه.")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                Button { forgiven = true; UIImpactFeedbackGenerator(style: .soft).impactOccurred() } label: {
                    Text((forgiven ? "✓ " : "") + ia("Say: astaghfirullāh wa atūbu ilayh", "قل: أستغفر الله وأتوب إليه")).font(HisnFont.body(15, .semibold))
                        .foregroundColor(forgiven ? .white : look.ink).frame(maxWidth: .infinity).padding(.vertical, 11)
                        .background(Capsule().fill(forgiven ? look.kept : look.soft))
                }
                .buttonStyle(.plain)
            }
            // The last step: tomorrow's intention, shown back at Fajr. It can be left empty.
            HisnIntentionStep(text: $intention, suggestions: HisnHabits.intentionSuggestions())
            HisnPrimaryButton(label: ia("Save my reckoning", "احفظ محاسبتي")) {
                HisnHabits.setIntent(HisnJourney.today, intention)
                if !intention.trimmingCharacters(in: .whitespaces).isEmpty && HisnJourney.note(HisnJourney.today).isEmpty {
                    HisnJourney.setNote(HisnJourney.today, intention)
                }
                if gaze == 2 { HisnJourney.setSlipped(HisnJourney.today, true) }
                HisnJourney.markDone("reflect")
                NotificationCenter.default.post(name: .hisnReckoningSaved, object: nil)
                dismiss()
            }
        }
        .onAppear { intention = HisnHabits.intent(HisnJourney.today) ?? "" }
    }

    private func card<C: View>(_ title: String, @ViewBuilder _ c: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
            c()
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look)
    }

    private func three(_ value: Binding<Int>, _ labels: [String]) -> some View {
        HStack(spacing: 6) {
            ForEach(0..<3, id: \.self) { i in
                Button { value.wrappedValue = i } label: {
                    Text(labels[i]).font(HisnFont.body(13.5, .semibold)).foregroundColor(value.wrappedValue == i ? look.priInk : look.ink)
                        .frame(maxWidth: .infinity).padding(.vertical, 10).background(Capsule().fill(value.wrappedValue == i ? look.pri : look.soft))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

// MARK: - I slipped: come back

struct HisnComeBackView: View {
    @Environment(\.hisnLook) private var look
    let onClose: () -> Void
    var onBlockPage: () -> Void = {}
    /// A single slip keeps the nights (only the day restarts); the habit back gets a fuller plan and restarts them.
    @State private var habit = false
    var body: some View {
        ZStack {
            LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 14) {
                    HStack {
                        Text(ia("Come back", "عُد")).font(HisnFont.body(17, .bold)).foregroundColor(look.helpInk)
                        Spacer()
                        Button(action: onClose) { Image(systemName: "xmark").font(HisnFont.body(17, .semibold)).foregroundColor(look.helpInk).frame(width: 44, height: 44) }
                            .accessibilityLabel(ia("Close", "إغلاق"))
                    }
                    Text(ia("The door is still open", "الباب ما زال مفتوحًا")).font(HisnFont.body(28, .semibold)).foregroundColor(look.helpInk).multilineTextAlignment(.center)
                    HisnVerse(text: "لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ ۚ إِنَّ ٱللَّهَ يَغْفِرُ ٱلذُّنُوبَ جَمِيعًا",
                              ref: hisnArabic() ? hisnVerseRef("39:53") : "“Despair not of the mercy of Allah, Who forgiveth all sins.” (Pickthall) · 39:53", size: 22, ink: look.helpInk)
                    Text(ia("What happened?", "ما الذي حدث؟")).font(HisnFont.body(15, .bold)).foregroundColor(look.helpInk)
                    HStack(spacing: 10) {
                        kindButton(ia("One slip", "زلّة واحدة"), ia("Once, then I stopped", "مرة، ثم توقفت"), on: !habit) { habit = false }
                        kindButton(ia("Back in the habit", "رجعتُ إلى العادة"), ia("Several days in a row", "أيامًا متتالية"), on: habit) { habit = true }
                    }
                    VStack(spacing: 6) {
                        // A lone slip (zalla) restarts only today; the habit back, or a second slip within 30 days, restarts the nights.
                        let zalla = HisnJourney.wouldBeZalla(habit: habit)
                        Text(zalla ? ia("You are not back at zero", "لم ترجع إلى الصفر") : ia("Your nights start again", "لياليك تبدأ من جديد"))
                            .font(HisnFont.body(12.5, .bold)).foregroundColor(look.helpInk.opacity(0.7))
                        if zalla && HisnJourney.nights > 0 {
                            Text("\(HisnJourney.nights)").font(.system(size: 46, weight: .bold, design: .rounded)).foregroundColor(look.helpInk)
                        } else {
                            Text(ia("Your first night starts tonight", "أولى لياليك تبدأ الليلة")).font(HisnFont.body(22, .semibold)).foregroundColor(look.helpInk)
                                .multilineTextAlignment(.center).padding(.vertical, 8)
                        }
                        Text(zalla ? ia("One slip does not wipe out the road. Only today starts again; get up now.",
                                        "زلّة واحدة لا تمحو الطريق. اليوم وحده يبدأ من جديد، فقُم الآن.")
                             : habit ? ia("This is the habit, not one slip, so the count starts again. Don't ask for ninety days now; ask for today only.",
                                          "هذه عادة لا زلّة، فالعدّ يبدأ من جديد. لا تطلب تسعين يومًا الآن، اطلب اليوم فقط.")
                             : ia("A second slip within 30 days is the habit, not one slip, so the count starts again. Ask for today only.",
                                  "زلّة ثانية خلال ثلاثين يومًا عادةٌ لا زلّة، فالعدّ يبدأ من جديد. اطلب اليوم فقط."))
                            .font(HisnFont.body(13)).foregroundColor(look.helpInk).multilineTextAlignment(.center)
                    }
                    .padding(16).frame(maxWidth: .infinity).background(panel)
                    VStack(alignment: .leading, spacing: 6) {
                        Text(ia("Three steps back", "ثلاث خطوات للعودة")).font(HisnFont.body(16, .bold)).foregroundColor(look.helpInk)
                        Text(ia("1 · Regret it in your heart", "1 · الندم بالقلب"))
                        Text(ia("2 · Stop now", "2 · الإقلاع الآن"))
                        Text(ia("3 · Resolve not to return, then wuḍūʾ and two rakʿahs (Abū Dāwūd 1521)", "3 · العزم على ألّا تعود، ثم وضوء وركعتان (أبو داود 1521)"))
                        if habit {
                            Text(ia("Before you sleep", "قبل أن تنام")).font(HisnFont.body(16, .bold)).foregroundColor(look.helpInk).padding(.top, 8)
                            Text(ia("· Go back to your daily plan: what did you drop before you fell?", "· ارجع إلى جدولك: ما الذي تركته قبل أن تقع؟"))
                            Text(ia("· Tighten the protection for a week, and block what pulled you in.", "· شدّد الحماية أسبوعًا، واحجب ما جرّك."))
                            Text(ia("· Tell someone who knows your struggle. Being alone makes the road longer.", "· أخبر من يعرف حالك. العزلة تُطيل الطريق."))
                        }
                    }
                    .font(HisnFont.body(14.5)).foregroundColor(look.helpInk).frame(maxWidth: .infinity, alignment: .leading).padding(16).background(panel)
                    HisnQuote(text: "والصحيح أن من التائبين من لا يعود إلى درجته، ومنهم من يعود إلى أعلى منها فيصير خيرًا مما كان قبل الذنب.",
                              source: ia("Ibn Taymiyya, in Tazkiyat al-Nufūs, p. 119", "ابن تيمية، في تزكية النفوس، ص 119"), ink: look.helpInk)
                    Button(ia("Block the page where I slipped", "احجب الصفحة التي زللت فيها")) {
                        HisnJourney.markSlip(habit: habit)
                        onBlockPage()
                    }
                    .font(HisnFont.body(15, .semibold)).foregroundColor(look.helpInk)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .overlay(Capsule().stroke(look.helpInk, lineWidth: 1.5))
                    .buttonStyle(.plain)
                    HisnPrimaryButton(label: ia("I'm coming back", "سأعود"), color: look.help) {
                        HisnJourney.markSlip(habit: habit)
                        onClose()
                    }
                }
                .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
            }
        }
        .preferredColorScheme(look.dark ? .dark : .light)
    }
    private var panel: some View { RoundedRectangle(cornerRadius: 16).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)) }

    private func kindButton(_ title: String, _ sub: String, on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Text(title).font(HisnFont.body(15.5, .bold))
                Text(sub).font(HisnFont.body(12.5)).opacity(0.8)
            }
            .foregroundColor(look.helpInk).frame(maxWidth: .infinity, minHeight: 76).padding(.horizontal, 8)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? (on ? 0.16 : 0.06) : (on ? 0.92 : 0.55))))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(on ? look.help : .clear, lineWidth: 2))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// Lays chips out in rows that wrap, right to left in Arabic.
struct HisnFlow: Layout {
    var spacing: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 360
        var x: CGFloat = 0, y: CGFloat = 0, row: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > 0 && x + s.width > width { x = 0; y += row + spacing; row = 0 }
            x += s.width + spacing; row = max(row, s.height)
        }
        return CGSize(width: width, height: y + row)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x: CGFloat = 0, y: CGFloat = 0, row: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > 0 && x + s.width > bounds.width { x = 0; y += row + spacing; row = 0 }
            v.place(at: CGPoint(x: bounds.minX + x, y: bounds.minY + y), proposal: ProposedViewSize(s))
            x += s.width + spacing; row = max(row, s.height)
        }
    }
}
