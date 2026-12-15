import Combine
import SwiftUI

/// Unlure's Today (design/unrot-app-v2-2026-11-29, screens 01–04): the date and one status word,
/// the jar large in the centre with its title and one line, the day line, today's seed while it
/// is a seed, a tiny first-days checklist, one slim line when protection has a gap, three painted
/// tools, and in the evening the forest strip and the evening question. Help now sits under the
/// thumb (UnrotRootView draws it over the tab bar).
struct UnrotHomeView: View {
    @ObservedObject var store: UnrotStore
    let shield: UnrotShieldFacts
    let now: Date
    let onShield: () -> Void
    let onTool: (UnrotTool) -> Void
    let onInfo: () -> Void
    var onRecap: () -> Void = {}
    var onProgress: () -> Void = {}
    /// The person said today was not clean: the tree dried (the root shows the moment).
    var onBroke: () -> Void = {}
    /// The fourth tool on the shelf: every tool, as a grid of painted objects.
    var onMore: () -> Void = {}
    /// The streak fire's pill at the top: opens the streak page (UnrotStreakFire.swift).
    var onFire: () -> Void = {}
    /// Something full screen or a sheet sits over Today: moments wait until it closes.
    var held = false

    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.uTones) private var t
    @State private var confirmNotClean = false
    @State private var seedSheet = false
    @State private var editingReason = false
    /// A stage just reached: the tree crossfades from the old stage with light and falling leaves.
    @State private var flash: StageFlash?
    @State private var flashGrown = false
    /// The full tree at 6 pm (or a great tree): the full-screen celebration, once.
    @State private var celebrate: FullTreeMoment?
    @State private var visible = false
    /// Plus locks: the recap card's key (PlusGate .weeklyRecap).
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var keyLock: PlusGate.Lock?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let ticker = Timer.publish(every: 20, on: .main, in: .common).autoconnect()

    private var glass: GlassState { store.glass(now: now) }
    private var cracked: Bool { glass.look == .cracked }
    private var night: Bool { shield.quietNow && glass.look != .cracked && glass.look != .broken }
    /// Today's tree and the forest (TreeRuns): a tree a day, growing with the clock.
    private var forest: TreeRuns.Forest { store.forest(now: now) }
    private var stage: Int { store.treeStage(now) }
    /// The morning: today's kind may change until it sprouts.
    private var seedPillShown: Bool { !cracked && store.canChangeCurrentSeed(now: now) }
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
    private let green = Color(red: 0.561, green: 0.827, blue: 0.604)
    /// A protection switch is still off: one slim line says so, with Fix.
    private var gap: UnrotShieldFacts.Pane? { cracked ? nil : shield.nextOpen }
    /// Adult blocking has a gap: the title says so before anything about the tree (fixes, 14 Dec).
    private var notProtected: Bool { gap != nil && glass.look != .broken && !forest.todayDry }
    /// The text is at an accessibility size: the title goes above the jar instead of over it.
    private var stacked: Bool { typeSize.isAccessibilitySize }
    /// The tab bar with its lifebuoy, from the bottom of the safe area.
    static let bottomChrome: CGFloat = 100

    var body: some View {
        GeometryReader { geo in
        ScrollViewReader { scroller in
        ScrollView {
            VStack(spacing: 0) {
                header(compact: stacked || geo.size.width < 390).id("today-top")
                // A gift after "Continue with Free", or a no-card month's last day (UnlureGift.swift).
                UnlureGiftCard(now: now)
                // "Your free week": only while Plus is on sale and off, never while cracked; at the
                // top, away from Help now.
                PlusReminderCard(now: now, cracked: cracked, minutesADay: store.answers.beforeMinutes)
                if stacked { stackedRoom(width: geo.size.width) } else { room(jar: jarSize(geo.size)) }
                // While cracked: nothing is lost. Otherwise the day is the arc round the jar.
                if cracked { growLine.tourSpot(.next) }
                if seedPillShown { seedPill.padding(.top, 4) }
                else if !cracked && !forest.todayDry { tomorrowLine }
                if let goal = unlockGoal { CPUnlockStrip(goal: goal, onOpen: onProgress).padding(.top, 8) }
                if firstDaysShown { firstDays.padding(.top, 10) }
                if gap != nil { closeDoors.padding(.top, 10) }
                tools.padding(.top, 16).tourSpot(.tools)
                todaysThree.padding(.top, 12)
                returnLine
                if eveningStrip { forestStrip.padding(.top, 10) }
                if !cracked && store.eveningDue(now: now) { eveningCard.padding(.top, 10) }
                if store.focusActive { focusLine.padding(.top, 12) }
                if let recap = store.pendingRecap(now: now) { recapCard(recap).padding(.top, 10) }
                // A line from a book, one a day: the book's own words, and who wrote them.
                if !cracked { TodayBookLine(now: now).padding(.top, 10) }
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 110)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .onAppear {
            #if DEBUG
            // Screenshots: `-unrot-seed-sheet` opens the seed sheet.
            if ProcessInfo.processInfo.arguments.contains("-unrot-seed-sheet") { seedSheet = true }
            // `-unrot-scroll-tools` scrolls Today to the shelf (the evening strip and question sit under it).
            if ProcessInfo.processInfo.arguments.contains("-unrot-scroll-tools") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { scroller.scrollTo("tour-3", anchor: .top) }
            }
            #endif
            visible = true
            #if DEBUG
            // Screenshots: `-unrot-stage-moment` plays the stage-reached moment for today's stage.
            // `-unrot-full-tree` shows the full-tree celebration; `-unrot-great-tree` the great tree's.
            if ProcessInfo.processInfo.arguments.contains("-unrot-full-tree") || ProcessInfo.processInfo.arguments.contains("-unrot-great-tree") {
                let great = ProcessInfo.processInfo.arguments.contains("-unrot-great-tree")
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
                    celebrate = FullTreeMoment(kind: forest.todayKind, great: great, inARow: forest.inARow + 1)
                }
                return
            }
            if ProcessInfo.processInfo.arguments.contains("-unrot-stage-moment") && flash == nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) { playStage(max(1, stage)) }
                return
            }
            #endif
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { checkStage() }
        }
        .onDisappear { visible = false }
        .onReceive(ticker) { _ in checkStage() }
        .onChange(of: held) { isHeld in
            if !isHeld { DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { checkStage() } }
        }
        .sheet(isPresented: $seedSheet) { UnrotSeedBoxSheet(store: store, now: now) }
        .plusKey($keyLock, minutesADay: store.answers.beforeMinutes)
        .sheet(isPresented: $editingReason) { ReasonEditor(store: store) }
        .fullScreenCover(item: $celebrate) { moment in
            UnrotFullTreeView(moment: moment) { celebrate = nil }
        }
        // The Today tour (UnrotRootView, UnrotIdeasTour.swift) starts from the top of Today.
        .onChange(of: store.tourSeen) { seen in
            if !seen { scroller.scrollTo("today-top", anchor: .top) }
        }
        }
        }
    }

    // MARK: - Stage reached

    struct StageFlash: Equatable {
        let from: Int
        let to: Int
        let start: Date
    }

    /// Plays the stage-reached moment when the clock passed a stage while Today is in view, or
    /// on the first look at Today after it passed; once per stage per day (the store keeps it).
    private func checkStage() {
        guard visible, !held, flash == nil, store.tourSeen,
              let reached = store.stageMomentToShow(now: Date()) else { return }
        playStage(reached)
    }

    private func playStage(_ reached: Int) {
        // The full tree, and a great tree, get the full-screen celebration; other stages change in place.
        if reached >= TreeRuns.lastStage {
            let f = forest
            celebrate = FullTreeMoment(kind: f.todayKind, great: f.todayGreat, inARow: f.inARow + 1)
            return
        }
        flashGrown = false
        flash = StageFlash(from: max(0, reached - 1), to: reached, start: Date().addingTimeInterval(0.15))
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
            withAnimation(reduceMotion ? .easeInOut(duration: 0.6) : .spring(response: 0.9, dampingFraction: 0.62)) { flashGrown = true }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 4.8) {
            withAnimation(.easeOut(duration: 0.6)) { flash = nil }
        }
    }

    // MARK: - Header

    /// The date, streak and protection state. Narrow phones put the date on its own line;
    /// accessibility sizes stack every chip instead of squeezing or clipping German and Arabic.
    private func header(compact: Bool) -> some View {
        Group {
            if compact {
                VStack(alignment: .leading, spacing: 8) {
                    dateLabel
                    if stacked {
                        VStack(alignment: .leading, spacing: 8) {
                            FirePill(fire: store.streakFire(now: now), action: onFire)
                            shieldButton
                        }
                    } else {
                        HStack(spacing: 8) {
                            FirePill(fire: store.streakFire(now: now), action: onFire)
                            Spacer(minLength: 4)
                            shieldButton
                        }
                    }
                }
            } else {
                HStack(spacing: 8) {
                    dateLabel
                    Spacer(minLength: 6)
                    FirePill(fire: store.streakFire(now: now), action: onFire)
                    shieldButton
                }
            }
        }
        .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
        .padding(.top, 4)
        .zIndex(1)
    }

    private var dateLabel: some View {
        Text(verbatim: now.formatted(.dateTime.weekday(.wide).day().month(.wide)))
            .font(.subheadline.weight(.medium)).foregroundStyle(t.mut)
            .lineLimit(stacked ? 2 : 1).minimumScaleFactor(0.8)
            .accessibilityAddTraits(.isHeader)
    }

    /// The words "Adult sites can open" belong to the Fix line alone; this chip stays a short status.
    private var shieldButton: some View {
        Button(action: onShield) {
            HStack(spacing: 7) {
                PaneRing(closed: shield.countedClosed,
                         next: shield.nextOpen.flatMap { UnrotShieldFacts.counted.firstIndex(of: $0) },
                         checked: shield.checked, size: 18, line: 2.6) { EmptyView() }
                    .accessibilityHidden(true)
                Group {
                    if !shield.checked { Text("u.chip.checking") }
                    else if shield.nextOpen == nil { Text("u.td.status.on") }
                    else if cracked { Text("u.td.status.gap") }
                    else { Text(lang("\(shield.closedCount) of \(UnrotShieldFacts.counted.count) on",
                                     de: "\(shield.closedCount) von \(UnrotShieldFacts.counted.count) an")) }
                }
                .font(.footnote.weight(.semibold))
                .foregroundStyle(shield.checked && (shield.nextOpen == nil || !cracked) ? t.gold : t.ink)
                .lineLimit(stacked ? 2 : 1)
            }
            .padding(.horizontal, 12).frame(minHeight: 34)
            .background(Color.white.opacity(0.07), in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
        .accessibilityValue(shield.checked ? Text("u.td.shieldA11y \(shield.closedCount) \(UnrotShieldFacts.counted.count)") : Text(verbatim: ""))
        .accessibilityHint(Text("u.td.status.hint"))
    }

    // MARK: - The room: title, jar, ledge

    /// How large the jar can be so the first screen ends above Help now.
    private func jarSize(_ size: CGSize) -> CGFloat {
        // header, title, day line, seed pill or tomorrow, the first-days card, the Fix line, tools, help
        let fixed: CGFloat = 56 + (size.width < 390 ? 42 : 0) + 112 + (cracked ? 96 : 8) + (seedPillShown ? 50 : 32)
            + (firstDaysShown ? 84 : 0) + (gap != nil ? 88 : 0) + (unlockGoal != nil ? 62 : 0) + 96 + Self.bottomChrome
        let fit = (size.height - fixed) / Self.ledgeAt
        let wide = min(size.width, sizeClass == .regular ? 560 : size.width) * 1.04
        let floor: CGFloat = size.height < 700 ? 150 : 200
        return max(floor, min(fit, wide, 440))
    }

    /// The glass inside the day arc's box (the mockup's 7% inset), and where its foot stands.
    static let glassInArc: CGFloat = 0.86
    static let ledgeAt: CGFloat = (1 - glassInArc) / 2 + 0.885 * glassInArc

    private func room(jar: CGFloat) -> some View {
        // The arc's box starts under the title and its line; the glass stands inside it.
        let jarTop: CGFloat = cracked ? 84 - jar * 0.11 : 86
        let ledgeY = jarTop + jar * (cracked ? 0.885 : Self.ledgeAt)
        return ZStack(alignment: .top) {
            Ledge(night: night)
                .frame(height: 90)
                .padding(.horizontal, -18)
                .offset(y: ledgeY)
                .allowsHitTesting(false)
            arcJar(jar).offset(y: jarTop)
            // The title sits over the jar's top: past xxLarge it would run into the jar, so it stops
            // growing there (larger sizes use the stacked layout instead).
            count.allowsHitTesting(false).dynamicTypeSize(...DynamicTypeSize.xxLarge).tourSpot(.number)
            if plaque != nil || flash != nil {
                HStack(spacing: 8) {
                    if let plaque { plaqueView(plaque) }
                    else if flash != nil { flashPlaque.transition(.opacity) }
                }
                .offset(y: ledgeY + 12)
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: ledgeY + (plaque == nil && flash == nil ? 26 : 44), alignment: .top)
    }

    /// At accessibility text sizes: the title and its line first, then the jar under them.
    private func stackedRoom(width: CGFloat) -> some View {
        VStack(spacing: 8) {
            count.tourSpot(.number)
            arcJar(min(width * 0.8, 330))
            HStack(spacing: 8) {
                if let plaque { plaqueView(plaque) } else if flash != nil { flashPlaque }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 6)
    }

    /// The jar inside the day arc; while cracked, the jar alone at full size (no clock runs then).
    @ViewBuilder private func arcJar(_ box: CGFloat) -> some View {
        if cracked {
            jarButton(box)
        } else {
            ZStack {
                dayArc(box)
                jarButton(box * Self.glassInArc)
            }
            .frame(width: box, height: box)
        }
    }

    private func jarButton(_ jar: CGFloat) -> some View {
        Button {
            if cracked { onTool(.breathe) } else { onInfo() }
        } label: {
            // Today's own tree, always: a crack, a gold seal or the night are drawn over it.
            LiveGlass(tree: TreeJarPicture.Tree(kind: forest.todayKind, stage: flash?.to ?? stage, dry: forest.todayDry,
                                                part: flash == nil ? store.treeStagePart(now) : 0),
                      marks: marks, still: cracked, night: night,
                      grewFrom: flash?.from, grown: flashGrown, burstStart: flash?.start)
                .frame(width: jar, height: jar)
        }
        .buttonStyle(.plain)
        .tourSpot(.sprout)
        .cpTourSpot(0)
        .accessibilityHint(cracked ? Text("u.td.help.seal") : Text("u.water.open"))
    }

    /// What the glass says over the tree: a white crack while it can still be sealed, gold once sealed.
    private var marks: GlassCracks.Look {
        switch glass.look {
        case .cracked: return .cracked
        case .gold: return .sealed
        case .clear, .broken: return .none
        }
    }

    /// While a stage is reached: the old tree's name turns into the new one.
    private var flashPlaque: some View {
        ZStack {
            plaqueView(treeName(flash?.from ?? stage)).opacity(flashGrown ? 0 : 1)
            plaqueView(treeName(flash?.to ?? stage)).opacity(flashGrown ? 1 : 0)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(treeName(flash?.to ?? stage))
    }

    /// The plaque under the jar, only when the glass itself has news: cracked, resting, sealed, new glass.
    private var plaque: Text? {
        if cracked {
            let at = clock(store.crackedAt)
            return Text("u.td.stage.cracked \(at)")
        }
        if night { return Text("u.td.stage.resting") }
        if glass.look == .gold { return Text("u.td.stage.sealed") }
        if glass.look == .broken && !forest.todayDry { return Text("u.td.stage.broken") }
        return nil
    }

    private func plaqueView(_ text: Text) -> some View {
        text
            .font(.uDisplay(12.5)).tracking(0.6).lineLimit(1).minimumScaleFactor(0.8)
            .foregroundStyle(night ? Color(red: 0.063, green: 0.094, blue: 0.18) : Color(red: 0.165, green: 0.118, blue: 0.031))
            .padding(.horizontal, 14).padding(.vertical, 3)
            .background(LinearGradient(colors: cracked ? [Color(red: 1, green: 0.851, blue: 0.741), Color(red: 0.725, green: 0.435, blue: 0.259)]
                                       : night ? [Color(red: 0.835, green: 0.871, blue: 0.961), Color(red: 0.427, green: 0.502, blue: 0.702)]
                                       : [Color(red: 0.953, green: 0.863, blue: 0.651), Color(red: 0.647, green: 0.498, blue: 0.243)],
                                       startPoint: .top, endPoint: .bottom),
                        in: RoundedRectangle(cornerRadius: 4, style: .continuous))
            .shadow(color: .black.opacity(0.5), radius: 0, y: 2)
    }

    /// The title by stage and one line under it; while cracked, the minutes left to seal it.
    @ViewBuilder private var count: some View {
        if cracked {
            TimelineView(.periodic(from: .now, by: 1)) { context in
                let left = max(0, Int(store.glass(now: context.date).sealLeft))
                VStack(spacing: 2) {
                    Text(verbatim: String(format: "%d:%02d", left / 60, left % 60))
                        .font(.uDisplay(52)).monospacedDigit().foregroundStyle(Color(red: 1, green: 0.851, blue: 0.741))
                    Text("u.td.sealLeft").font(.subheadline).foregroundStyle(t.mut)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text("u.td.sealA11y \(left / 60) \(left % 60)"))
            }
        } else {
            VStack(spacing: 3) {
                titleText
                    .font(.uDisplay(46, weight: .light)).foregroundStyle(notProtected ? amber : t.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(stacked ? 3 : 1).minimumScaleFactor(stacked ? 1 : 0.6)
                subText
                    .font(.subheadline).foregroundStyle(t.mut)
                    .multilineTextAlignment(.center)
                    .lineLimit(stacked ? 4 : 2).minimumScaleFactor(stacked ? 1 : 0.85)
                    .fixedSize(horizontal: false, vertical: stacked)
            }
            .padding(.horizontal, 8)
            .accessibilityElement(children: .combine)
        }
    }

    private var titleText: Text {
        if notProtected { return Text("u.td.np") }
        if forest.todayDry { return Text("u.tree.title.rest") }
        if stage <= 0 { return Text("u.tree.title.seed") }
        if stage >= TreeRuns.lastStage { return Text("u.tree.title.full") }
        return Text("u.tree.title.growing")
    }

    /// One line: "Sprouts at 9 am · planted at midnight", "Young lemon tree · full at 6 pm",
    /// "Lemon tree · planted in 3 h 30", "A new seed at midnight".
    private var subText: Text {
        if notProtected {
            return Text("u.td.np.sub \(shield.closedCount) \(UnrotShieldFacts.counted.count)")
        }
        let end = Text(uKey("u.tree.end.", store.dayEndHour))
        if forest.todayDry { return Text("u.tree.sub.rest \(end)") }
        if stage <= 0 {
            let sprout = hourText(TreeRuns.stageHour(1))
            return Text("u.tree.line.seed \(sprout) \(end)")
        }
        let name = treeName
        if stage < TreeRuns.lastStage {
            let full = hourText(TreeRuns.stageHour(TreeRuns.lastStage))
            return Text("u.tree.sub.grow \(name) \(full)")
        }
        let left = UnrotFormat.short(minutes: store.minutesToDayEnd(now))
        return Text("u.tree.sub.fullIn \(name) \(left)")
    }

    /// "Lemon sprout", "Lemon sapling", "Young lemon tree", "Lemon tree".
    private var treeName: Text { treeName(stage) }

    private func treeName(_ stage: Int) -> Text {
        let f = forest
        let name = Text(uKey("u.wood.kind.", f.todayKind))
        let low = Text(uKey("u.tree.low.", f.todayKind))
        switch stage {
        case ..<1: return Text("u.tree.plaque.seed \(name)")
        case 1: return Text("u.tree.plaque.sprout \(name)")
        case 2: return Text("u.tree.plaque.sapling \(name)")
        case 3: return Text("u.tree.plaque.young \(low)")
        default: return Text("u.tree.plaque.full \(name)")
        }
    }

    /// Where now sits on the day arc, 0 at 6 am to 1 at the day's end (midnight unless the person
    /// moved it). Before 6 am the light waits at the start; after the end it rests at the end.
    private var arcPart: Double {
        let end = store.dayEndHour * 60
        var minute = store.clockMinute(now)
        if minute < end { minute += 24 * 60 }
        let start = Self.arcStartHour * 60, last = 24 * 60 + end
        return max(0, min(1, Double(minute - start) / Double(last - start)))
    }

    /// The hour the day arc starts.
    static let arcStartHour = 6

    /// Where an hour of the clock sits on the arc (hours after midnight count on: 1 am is 25).
    private func arcPart(hour: Int) -> Double {
        let last = 24 + store.dayEndHour
        return Double(hour - Self.arcStartHour) / Double(last - Self.arcStartHour)
    }

    /// Clean time counts from the moment Unrot was set up (never from that day's midnight), or
    /// from the last time something got through. The same rule as Android's HonestStart.
    private func cleanSince(_ date: Date) -> Date {
        let cal = Calendar.current
        let start = store.startedAt
            ?? cal.date(byAdding: .day, value: -(max(1, store.day(date)) - 1), to: cal.startOfDay(for: date)) ?? date
        let broken = store.brokenAt > 0 ? Date(timeIntervalSince1970: store.brokenAt) : .distantPast
        return min(date, max(start, broken))
    }

    private func clock(_ at: TimeInterval) -> String {
        at > 0 ? Date(timeIntervalSince1970: at).formatted(date: .omitted, time: .shortened) : ""
    }

    private var cleanDays: Int {
        max(0, Calendar.current.dateComponents([.day], from: cleanSince(now), to: now).day ?? 0)
    }

    // MARK: - The day line

    /// While cracked: nothing is lost (the day arc rests until the glass is sealed).
    @ViewBuilder private var growLine: some View {
        if cracked {
            Button { onTool(.breathe) } label: {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("u.td.nothingLost").font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
                        Group {
                            if cleanDays > 0 { Text("u.td.sealBody \(cleanDays)") } else { Text("u.td.sealBodyNew") }
                        }
                        .font(.footnote).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                }
                .padding(.horizontal, 16).padding(.vertical, 12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(amber.opacity(0.5), lineWidth: 1.5) }
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .padding(.top, 4).padding(.bottom, 4)
        }
    }

    /// The day as an arc round the jar: 270°, open at the bottom, from 6 am (bottom left) over the
    /// top to the day's end (bottom right). Gold up to now, a soft light at now, a tick each hour,
    /// a bigger one every 6 hours, and small gold dots where the tree sprouts, grows young and is full.
    private func dayArc(_ box: CGFloat) -> some View {
        let stages = [1, 3, TreeRuns.lastStage].map { arcPart(hour: TreeRuns.stageHour($0)) }
        return DayArc(part: forest.todayDry ? 0 : arcPart, showNow: !forest.todayDry,
                      hours: 24 + store.dayEndHour - Self.arcStartHour, firstHour: Self.arcStartHour,
                      stages: stages, tones: t)
            .frame(width: box, height: box)
            .overlay(alignment: .bottomLeading) {
                Text(verbatim: hourText(Self.arcStartHour)).font(.system(size: 11, weight: .semibold)).foregroundStyle(t.mut)
                    .fixedSize().offset(x: box * 0.12, y: -box * 0.075)
            }
            .overlay(alignment: .bottomTrailing) {
                Text(uKey("u.tree.end.", store.dayEndHour)).font(.system(size: 11, weight: .semibold)).foregroundStyle(t.mut)
                    .fixedSize().offset(x: -box * 0.10, y: -box * 0.075)
            }
            .environment(\.layoutDirection, .leftToRight)
            .contentShape(Rectangle())
            .onTapGesture(perform: onProgress)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(subText)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { onProgress() }
            .tourSpot(.next)
    }

    /// "9 am" in the person's own clock style.
    private func hourText(_ hour: Int) -> String {
        let date = Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: Date()) ?? Date()
        return date.formatted(.dateTime.hour())
    }

    // MARK: - Seeds

    /// While today is a seed: one pill, "Today's seed: Lemon · Change", opening the seed sheet.
    private var seedPill: some View {
        let kind = forest.todayKind
        let name = Text(uKey("u.wood.kind.", kind))
        return Button { seedSheet = true } label: {
            HStack(spacing: 10) {
                Image("tree_\(kind)").resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
                Text("u.seed.pill \(name)").font(.subheadline.weight(.semibold)).foregroundStyle(t.ink)
                    .lineLimit(2).minimumScaleFactor(0.85)
                Text(verbatim: "·").foregroundStyle(t.mut).accessibilityHidden(true)
                Text("u.seed.change").font(.subheadline.weight(.bold)).foregroundStyle(t.gold)
            }
            .padding(.horizontal, 16).frame(minHeight: 46)
            .background(t.card, in: Capsule())
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.08), lineWidth: 1) }
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    /// After the seed has sprouted: tomorrow's seed, quietly. Opens the seed sheet.
    private var tomorrowLine: some View {
        let kind = store.tomorrowKind(now: now)
        let name = Text(uKey("u.tree.low.", kind))
        return Button { seedSheet = true } label: {
            HStack(spacing: 8) {
                Image("tree_\(kind)").resizable().scaledToFit().frame(width: 22, height: 22).accessibilityHidden(true)
                Text("u.tree.tomorrow \(name)").font(.footnote.weight(.semibold)).foregroundStyle(t.mut)
                    .lineLimit(2).minimumScaleFactor(0.8)
            }
            .frame(minHeight: 32)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    // MARK: - The next unlock (UnrotIdeasUnlock.swift)

    /// The next seed or great tree, never while the glass is cracked, and not twice when the
    /// evening's forest strip already names the great tree.
    private var unlockGoal: CPUnlockGoal? {
        guard !cracked else { return nil }
        let goal = CPUnlockGoal.next(store: store, now: now, measured: shield.feedWatched)
        return eveningStrip && !goal.isSeed ? nil : goal
    }

    // MARK: - Your first day

    private var protectionDone: Bool { shield.checked && shield.nextOpen == nil }
    private var breathDone: Bool { store.breathsEver > 0 }
    private var whyDone: Bool {
        !store.answers.reason.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || !store.journal.isEmpty
    }

    /// The first three days, until all three small steps are done; each ticks from real state.
    private var firstDaysShown: Bool {
        !cracked && store.day(now) <= 3 && !(protectionDone && breathDone && whyDone)
    }

    /// The first day as one card: a ring for how many of the three steps are done, and the next
    /// step to do. Tapping it does that step.
    private var firstDays: some View {
        let steps: [(done: Bool, title: LocalizedStringKey, action: () -> Void)] = [
            (protectionDone, "u.first.protect", onShield),
            (breathDone, "u.first.breathe", { onTool(.breathe) }),
            (whyDone, "u.first.why", { editingReason = true })]
        let done = steps.filter { $0.done }.count
        let next = steps.first { !$0.done } ?? steps[0]
        return Button(action: next.action) {
            HStack(spacing: 14) {
                ZStack {
                    Circle().stroke(Color.white.opacity(0.12), lineWidth: 4)
                    Circle().trim(from: 0, to: CGFloat(done) / 3)
                        .stroke(t.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .shadow(color: t.gold.opacity(0.4), radius: 3)
                }
                .frame(width: 46, height: 46)
                .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(lang("First day · \(done) of 3", de: "Erster Tag · \(done) von 3"))
                        .font(.caption).foregroundStyle(t.mut)
                    Text(next.title).font(.body.weight(.medium)).foregroundStyle(t.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 6)
                Image(systemName: "chevron.forward").font(.subheadline.weight(.bold)).foregroundStyle(t.gold)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, 16).padding(.vertical, 14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(t.gold.opacity(0.28), lineWidth: 1) }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - One gold button when protection has a gap (fixes, 14 Dec)

    private var closeDoors: some View {
        let open = UnrotShieldFacts.counted.count - shield.closedCount
        return Button(action: onShield) {
            HStack(spacing: 10) {
                Image("obj_lock").resizable().scaledToFit().frame(width: 26, height: 26).accessibilityHidden(true)
                (open == 1 ? Text("u.td.close.one") : Text("u.td.close \(open)")).font(.system(size: 17, weight: .bold))
            }
            .foregroundStyle(Color(red: 0.11, green: 0.08, blue: 0.02))
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(LinearGradient(colors: [Color(red: 0.97, green: 0.91, blue: 0.75), Color(red: 0.89, green: 0.75, blue: 0.47), Color(red: 0.77, green: 0.6, blue: 0.31)],
                                       startPoint: .top, endPoint: .bottom), in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
    }

    private func fixLine(_ pane: UnrotShieldFacts.Pane) -> some View {
        Button(action: onShield) {
            HStack(spacing: 12) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    Text(uKey("u.fix.", pane.rawValue)).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.warnText)
                        .fixedSize(horizontal: false, vertical: true)
                    Text("u.fix.sub").font(.footnote).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 6)
                Text("u.pt.fix").font(.subheadline.weight(.bold)).foregroundStyle(amber)
                    .padding(.horizontal, 14).frame(minHeight: 32)
                    .overlay { Capsule().strokeBorder(amber.opacity(0.6), lineWidth: 1) }
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(amber.opacity(0.45), lineWidth: 1) }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - Four tools on a brass shelf

    private var tools: some View {
        HStack(spacing: 0) {
            shelfTool("obj_tick", "u.tool.checkin") { onTool(.checkIn) }
            shelfTool("obj_target", "u.tool.focus", lit: store.focusActive) { onTool(.focus) }
            shelfTool("obj_notebook", "u.td.notes") { onTool(.notes) }
            shelfTool("obj_dial", "u.tool.more", action: onMore)
        }
        .background(alignment: .top) {
            // the shelf the objects stand on: a brass edge catching the lamp, then its shadow
            ZStack(alignment: .top) {
                RoundedRectangle(cornerRadius: 9).fill(Color.black.opacity(0.45)).frame(height: 9)
                    .padding(.horizontal, 6).offset(y: 8).blur(radius: 3)
                RoundedRectangle(cornerRadius: 3)
                    .fill(LinearGradient(stops: [.init(color: Color(red: 0.851, green: 0.71, blue: 0.435), location: 0),
                                                 .init(color: Color(red: 0.553, green: 0.416, blue: 0.173), location: 0.22),
                                                 .init(color: Color(red: 0.165, green: 0.133, blue: 0.094), location: 0.34),
                                                 .init(color: Color(red: 0.082, green: 0.075, blue: 0.063), location: 1)],
                                         startPoint: .top, endPoint: .bottom))
                    .frame(height: 8)
            }
            .padding(.top, 54)
            .allowsHitTesting(false)
        }
    }

    private func shelfTool(_ art: String, _ title: LocalizedStringKey, lit: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 0) {
                Image(art).resizable().scaledToFit().frame(width: 50, height: 50)
                    .background { if lit { Circle().fill(RadialGradient(colors: [t.gold.opacity(0.45), .clear], center: .center, startRadius: 0, endRadius: 30)) } }
                    .shadow(color: .black.opacity(0.5), radius: 2, y: 3)
                    .frame(height: 54, alignment: .bottom)
                    .accessibilityHidden(true)
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(lit ? t.gold : t.ink)
                    .lineLimit(1).minimumScaleFactor(0.7)
                    .padding(.top, 17).padding(.bottom, 4)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - Today's three, one compact row

    private var usedToday: Int? { store.feed[store.feedDay(now)] }

    /// Three small rings under the tools: check in, one pause before a feed, under your before.
    private var todaysThree: some View {
        let pauses = store.breathsToday(now) + (PauseStore.todayCount(now: now) ?? 0)
        let before = store.answers.beforeMinutes
        let items = TodaysThree.items(checkedIn: store.checkedInToday != nil, pauses: pauses,
                                      usedToday: usedToday, beforeMinutes: before)
        let done = items.filter(\.done).count
        let underLabel: Text = {
            guard before > 0, let used = usedToday else { return Text("u.td.three.under") }
            let usedText = UnrotFormat.short(minutes: used), beforeText = UnrotFormat.short(minutes: before)
            return Text("u.td.three.underSub \(usedText) \(beforeText)")
        }()
        return VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text("u.three.title").font(.uDisplay(17, weight: .regular)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                Spacer()
                Text("u.td.threeCount \(done)").font(.footnote.weight(.semibold)).foregroundStyle(done == 3 ? t.gold : t.mut)
            }
            HStack(alignment: .top, spacing: 0) {
                threeRing("obj_tick", done: items[0].done,
                          label: items[0].done ? Text("u.td.three.checked") : Text("u.three.checkin")) { onTool(.checkIn) }
                // Keep the legacy tour's Breathe spotlight on a real Breathe action.
                threeRing("obj_pause", done: items[1].done, label: Text("u.td.three.pause")) { onTool(.breathe) }
                    .tourSpot(.breathe)
                threeRing("obj_hourglass", done: items[2].done, label: underLabel, action: onProgress)
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func threeRing(_ art: String, done: Bool, label: Text, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 6) {
                ZStack {
                    Circle().stroke(Color.white.opacity(0.10), lineWidth: 3)
                    if done { Circle().stroke(t.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round)) }
                    Image(art).resizable().scaledToFit().frame(width: 24, height: 24)
                        .saturation(done ? 1 : 0.3).opacity(done ? 1 : 0.75)
                }
                .frame(width: 42, height: 42)
                .accessibilityHidden(true)
                label.font(.caption.weight(.semibold))
                    .foregroundStyle(done ? t.ink : t.mut)
                    .multilineTextAlignment(.center).lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 3)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityValue(done ? Text("u.done") : Text(verbatim: ""))
    }

    /// "2 h 15 given back yesterday", when there is a day to say it about.
    @ViewBuilder private var returnLine: some View {
        if !cracked, let gain = store.yesterdayGain(now), gain >= 1 {
            let given = UnrotFormat.short(minutes: gain)
            Button(action: onProgress) {
                HStack(spacing: 12) {
                    Image("obj_hourglass").resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
                    Text("u.td.backYesterday \(given)").font(.subheadline.weight(.semibold)).foregroundStyle(t.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut).accessibilityHidden(true)
                }
                .padding(.horizontal, 14).padding(.vertical, 11)
                .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .contentShape(Rectangle())
            }
            .buttonStyle(UPressStyle())
            .padding(.top, 10)
        }
    }

    // MARK: - Evening: the forest strip and the evening question

    /// From the full tree on: the one place Today names the forest.
    private var eveningStrip: Bool { !cracked && stage >= TreeRuns.lastStage && forest.planted > 0 }

    private var forestStrip: some View {
        let f = forest
        let lastClean = f.trees.last { !$0.dry }
        let toGreat = f.daysToGreat
        return Button(action: onProgress) {
            HStack(spacing: 12) {
                Image(lastClean.map { "tree_\($0.kind)" } ?? "tree_oak").resizable().scaledToFit().frame(width: 38, height: 38)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Group {
                        if f.planted == 1 { Text("u.forest.stripOne") } else { Text("u.forest.strip \(f.planted)") }
                    }
                    .font(.uDisplay(17, weight: .regular)).foregroundStyle(t.ink)
                    Group {
                        if f.inARow == 1 { Text("u.forest.stripSubOne \(toGreat)") } else { Text("u.forest.stripSub \(f.inARow) \(toGreat)") }
                    }
                    .font(.footnote).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
            }
            .padding(.horizontal, 14).padding(.vertical, 11)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    /// The optional evening question, with two equal answers. No answer counts as yes; "Not today" asks once more first.
    private var eveningCard: some View {
        let kind = Text(uKey("u.tree.low.", forest.todayKind))
        let end = Text(uKey("u.tree.end.", store.dayEndHour))
        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Image("obj_moon").resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    Text("u.evening.title").font(.uDisplay(18, weight: .regular)).foregroundStyle(t.ink)
                    Text("u.evening.goes \(kind) \(end)").font(.footnote).foregroundStyle(t.mut)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            HStack(spacing: 8) {
                answer("u.evening.yes") { store.answerEvening(now: now) }
                answer("u.evening.no") { confirmNotClean = true }
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .confirmationDialog("u.tree.confirm.body", isPresented: $confirmNotClean, titleVisibility: .visible) {
            Button("u.tree.confirm.yes", role: .destructive) {
                store.answerEvening(now: now)
                store.breakGlass(now: now)
                onBroke()
            }
            Button("u.tree.confirm.no", role: .cancel) {}
        }
    }

    private func answer(_ title: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(t.ink)
                .lineLimit(1).minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(UPalette.toolFill, in: Capsule())
                .overlay { Capsule().strokeBorder(Color.white.opacity(0.12), lineWidth: 1) }
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - Weekly recap

    /// Early in a new week: last week in one look, until opened or put away.
    private func recapCard(_ recap: WeeklyRecap) -> some View {
        let keyed = !plus.open(.weeklyRecap)
        return HStack(spacing: 12) {
            Button { if keyed { keyLock = .recap } else { onRecap() } } label: {
                HStack(spacing: 12) {
                    UObjectWell(art: "obj_medal", size: 36, inset: 4, corner: 10)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.recap.card").font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
                        let given = UnrotFormat.short(minutes: recap.stats.givenBack)
                        Text("u.recap.cardSub \(given)").font(.caption).foregroundStyle(t.mut)
                    }
                    Spacer(minLength: 0)
                    if keyed { PlusKeyBadge(size: 28) }
                    else { Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut) }
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Button { withAnimation { store.markRecapSeen(recap.weekKey) } } label: {
                Image(systemName: "xmark").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                    .frame(width: 32, height: 32).background(Color.white.opacity(0.06), in: Circle())
            }
            .accessibilityLabel(Text("u.recap.dismiss"))
        }
        .padding(14)
        .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(t.gold.opacity(0.35)) }
        .transition(.opacity.combined(with: .move(edge: .top)))
    }

    // MARK: - Focus running

    /// While Focus runs: a slim line with what is left; tap opens it.
    private var focusLine: some View {
        TimelineView(.periodic(from: .now, by: 30)) { context in
            let left = (FocusClock.remaining(until: store.focusUntil, now: context.date) + 59) / 60
            let leftText = UnrotFormat.short(minutes: left)
            Button { onTool(.focus) } label: {
                HStack(spacing: 10) {
                    Image("obj_target").resizable().scaledToFit().frame(width: 26, height: 26).accessibilityHidden(true)
                    // ∞ and rounds count up (Focus, unlimited): how long so far, not the safety end.
                    if let run = store.focusRun, run.plan.countsUp {
                        Text(verbatim: lang("Focus · \(FocusText.short(seconds: run.focused(context.date.timeIntervalSince1970)))", de: "Fokus · \(FocusText.short(seconds: run.focused(context.date.timeIntervalSince1970)))"))
                            .font(.subheadline.weight(.bold))
                    } else {
                        Text("u.home.focusLeft \(leftText)").font(.subheadline.weight(.bold))
                    }
                    Spacer()
                    Image(systemName: "chevron.forward").font(.caption.weight(.bold))
                }
                .foregroundStyle(t.gold)
                .padding(.horizontal, 16).frame(minHeight: 46)
                .background(t.card, in: Capsule())
                .overlay { Capsule().strokeBorder(t.gold.opacity(0.35)) }
            }
            .buttonStyle(UPressStyle())
        }
    }
}

/// The ledge the jar stands on, running from one screen edge to the other: its top catches
/// the lamp, its front face falls into the dark.
private struct Ledge: View {
    let night: Bool
    @Environment(\.uTones) private var t

    var body: some View {
        let lamp = night ? Color(red: 0.616, green: 0.706, blue: 0.91) : t.gold
        VStack(spacing: 0) {
            LinearGradient(colors: [Color(red: 0.086, green: 0.075, blue: 0.059), Color(red: 0.29, green: 0.251, blue: 0.204),
                                    Color(red: 0.086, green: 0.075, blue: 0.059)], startPoint: .leading, endPoint: .trailing)
                .overlay {
                    Ellipse().fill(RadialGradient(colors: [lamp.opacity(0.34), .clear], center: .center, startRadius: 0, endRadius: 130))
                        .scaleEffect(x: 1, y: 0.4)
                }
                .frame(height: 10)
                .overlay(alignment: .top) {
                    LinearGradient(colors: [.clear, Color(red: 0.973, green: 0.91, blue: 0.753).opacity(0.55), .clear],
                                   startPoint: .leading, endPoint: .trailing).frame(height: 1.5)
                }
            LinearGradient(stops: [.init(color: Color(red: 0.129, green: 0.114, blue: 0.094), location: 0),
                                   .init(color: Color(red: 0.071, green: 0.063, blue: 0.051), location: 0.35),
                                   .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
        }
        .accessibilityHidden(true)
    }
}

/// A well in the colour of the moment, lit gold from above, so the black-and-gold
/// object stands out instead of sinking into the dark.
struct UObjectWell: View {
    let art: String
    var size: CGFloat = 60
    var inset: CGFloat = 10
    /// nil for a circle.
    var corner: CGFloat? = nil
    @Environment(\.uTones) private var t

    var body: some View {
        let fill = RadialGradient(stops: [.init(color: t.gold.opacity(0.46), location: 0),
                                          .init(color: t.gold.opacity(0.16), location: 0.62),
                                          .init(color: .clear, location: 1)],
                                  center: UnitPoint(x: 0.5, y: 0.22), startRadius: 0, endRadius: size * 0.8)
        Group {
            if let corner {
                RoundedRectangle(cornerRadius: corner, style: .continuous).fill(t.raised)
                    .overlay { RoundedRectangle(cornerRadius: corner, style: .continuous).fill(fill) }
                    .overlay { RoundedRectangle(cornerRadius: corner, style: .continuous).strokeBorder(t.gold.opacity(0.34)) }
            } else {
                Circle().fill(t.raised).overlay { Circle().fill(fill) }
                    .overlay { Circle().strokeBorder(t.gold.opacity(0.34)) }
            }
        }
        .frame(width: size, height: size)
        .overlay {
            Image(art).resizable().scaledToFit().padding(inset)
                .shadow(color: .black.opacity(0.45), radius: 2, y: 3)
        }
        .shadow(color: .black.opacity(0.35), radius: 6, y: 5)
        .accessibilityHidden(true)
    }
}

/// Today's jar, melting into the page on every side: it breathes, the lamp glows and gold
/// motes rise. Today's own tree is always inside; a crack, a gold seal or the night are drawn
/// over it. Still while cracked; nothing moves with Reduce Motion.
struct LiveGlass: View {
    let tree: TreeJarPicture.Tree
    var marks: GlassCracks.Look = .none
    var still = false
    var night = false
    /// A stage just reached: the tree crossfades from this stage (`grown` turns it), with light and leaves.
    var grewFrom: Int? = nil
    var grown = true
    var burstStart: Date? = nil
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var breathe = false

    var body: some View {
        TreeJarPicture(tree: tree, marks: marks, glint: !reduceMotion, grewFrom: grewFrom, grown: grown, live: !reduceMotion && !still)
            // Moonlight over the jar while the apps rest at night.
            .colorMultiply(night ? Color(red: 0.70, green: 0.77, blue: 1.0) : .white)
            .aspectRatio(1, contentMode: .fit)
            .scaleEffect(x: breathe ? 1.012 : 1, y: breathe ? 1.018 : 1, anchor: UnitPoint(x: 0.5, y: 0.78))
            .overlay {
                RadialGradient(colors: [(night ? Color(red: 0.66, green: 0.74, blue: 1) : Color(red: 1, green: 0.84, blue: 0.47))
                                            .opacity(breathe ? 0.16 : 0.08), .clear],
                               center: UnitPoint(x: 0.5, y: 0.4), startRadius: 0, endRadius: 170)
                    .blendMode(.screen)
                    .allowsHitTesting(false)
            }
            // An oval fade that reaches nothing at the edge, so the painting never shows a box
            // (the lamp glow too, so its edge never shows when the jar is drawn small).
            .mask(EllipticalGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.5),
                                             .init(color: .black.opacity(0.45), location: 0.78), .init(color: .clear, location: 1)],
                                     center: UnitPoint(x: 0.5, y: 0.51), startRadiusFraction: 0, endRadiusFraction: 0.5))
            .overlay { if !reduceMotion && !still { Motes() } }
            .overlay { if let burstStart { StageBurst(start: burstStart, leaves: !reduceMotion) } }
            .overlay { if night { Crescent().allowsHitTesting(false) } }
            .animation(reduceMotion || still ? nil : .easeInOut(duration: night ? 6 : 3.5).repeatForever(autoreverses: true), value: breathe)
            .onAppear { breathe = true }
            .accessibilityLabel(Text("u.td.glassA11y"))
            .accessibilityAddTraits(.isImage)
    }
}

/// A thin crescent in the sky over the jar at night: moonlight, not an icon.
private struct Crescent: View {
    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let d = max(14, side * 0.07)
            ZStack {
                Circle().fill(Color(red: 0.914, green: 0.89, blue: 0.827))
                Circle().fill(.black).offset(x: d * 0.3, y: -d * 0.12).blendMode(.destinationOut)
            }
            .compositingGroup()
            .frame(width: d, height: d)
            .rotationEffect(.degrees(-20))
            .shadow(color: Color(red: 0.75, green: 0.8, blue: 1).opacity(0.7), radius: d * 0.4)
            .opacity(0.88)
            .position(x: geo.size.width / 2 + side * 0.33, y: geo.size.height / 2 - side * 0.37)
        }
        .accessibilityHidden(true)
    }
}

/// The stage-reached light: a soft radial burst behind the tree and three small gold leaves
/// falling from its crown. About three seconds, once; without leaves under Reduce Motion.
struct StageBurst: View {
    let start: Date
    var leaves = true

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
            let t = context.date.timeIntervalSince(start)
            Canvas { gc, size in
                let side = min(size.width, size.height)
                let center = CGPoint(x: size.width / 2, y: size.height / 2 + side * 0.08)
                // The burst: up over a quarter second, out over the next second.
                let b = t / 1.4
                if b > 0 && b < 1 {
                    let alpha = b < 0.2 ? b / 0.2 : (1 - b) / 0.8
                    let r = side * 0.42 * (0.6 + 0.65 * b)
                    gc.fill(Path(ellipseIn: CGRect(x: center.x - r, y: center.y - r, width: r * 2, height: r * 2)),
                            with: .radialGradient(Gradient(colors: [Color(red: 0.973, green: 0.91, blue: 0.753).opacity(0.75 * alpha), .clear]),
                                                  center: center, startRadius: 0, endRadius: r))
                }
                guard leaves else { return }
                let leaf = gc.resolve(Image("obj_leaf"))
                let spots: [(Double, Double, Double, Double)] = [(0.40, 0.33, -0.12, 0.0), (0.55, 0.31, 0.08, 0.15), (0.48, 0.38, -0.03, 0.3)]
                for (x, y, dx, delay) in spots {
                    let p = (t - 0.35 - delay) / 2.2
                    guard p > 0 && p < 1 else { continue }
                    let alpha = p < 0.15 ? p / 0.15 : max(0, (1 - p) / 0.5)
                    var leafContext = gc
                    leafContext.opacity = min(1, alpha)
                    let px = size.width * x + side * dx * p + sin(p * 9) * side * 0.012
                    let py = size.height * y + side * 0.42 * p
                    leafContext.translateBy(x: px, y: py)
                    leafContext.rotate(by: .degrees(200 * p))
                    let w = side * 0.075
                    leafContext.draw(leaf, in: CGRect(x: -w / 2, y: -w / 2, width: w, height: w))
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// The crack on the dome's right side, over today's tree: thin white lines with a light that runs
/// along them now and then while cracked; the same lines in glowing gold once sealed.
struct GlassCracks: View {
    enum Look: Equatable { case none, cracked, sealed }
    let look: Look
    var glint = true

    static func path(side: CGFloat) -> Path {
        var path = Path()
        for line in TreeRuns.crackLines {
            guard let first = line.first else { continue }
            path.move(to: CGPoint(x: first.0 * side, y: first.1 * side))
            for point in line.dropFirst() { path.addLine(to: CGPoint(x: point.0 * side, y: point.1 * side)) }
        }
        return path
    }

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let path = Self.path(side: side)
            let round = StrokeStyle(lineWidth: max(1, side * 0.0045), lineCap: .round, lineJoin: .round)
            ZStack {
                switch look {
                case .none:
                    EmptyView()
                case .cracked:
                    path.stroke(Color.white.opacity(0.6), style: round)
                        .shadow(color: .black.opacity(0.5), radius: 0.5, y: 0.5)
                    if glint {
                        // Every few seconds a light runs down the crack and fades.
                        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
                            let phase = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 4.5) / 4.5
                            let alpha = phase < 0.7 ? 0 : phase < 0.8 ? (phase - 0.7) / 0.1 : (1 - phase) / 0.2
                            path.trim(from: 0, to: min(1, max(0, (phase - 0.68) / 0.14)))
                                .stroke(Color.white.opacity(0.95 * alpha), style: StrokeStyle(lineWidth: max(1.4, side * 0.007), lineCap: .round, lineJoin: .round))
                                .shadow(color: .white.opacity(0.8 * alpha), radius: side * 0.012)
                        }
                    }
                case .sealed:
                    path.stroke(Color(red: 0.945, green: 0.812, blue: 0.525).opacity(0.45),
                                style: StrokeStyle(lineWidth: max(3, side * 0.016), lineCap: .round, lineJoin: .round))
                        .blur(radius: side * 0.008)
                    path.stroke(Color(red: 0.945, green: 0.812, blue: 0.525),
                                style: StrokeStyle(lineWidth: max(1.4, side * 0.0075), lineCap: .round, lineJoin: .round))
                        .shadow(color: Color(red: 0.945, green: 0.812, blue: 0.525).opacity(0.9), radius: side * 0.01)
                }
            }
            .frame(width: side, height: side)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Seven gold motes rising slowly from the moss.
private struct Motes: View {
    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
            Canvas { gc, size in
                let time = context.date.timeIntervalSinceReferenceDate
                for k in 0..<7 {
                    let phase = (time / 7 + Double(k) / 7).truncatingRemainder(dividingBy: 1)
                    let x = size.width * (0.24 + Double(k) * 0.085) + sin(time * 0.6 + Double(k)) * 4
                    let y = size.height * (0.66 - phase * 0.5)
                    let alpha = sin(phase * .pi) * 0.85
                    gc.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 3, height: 3)),
                            with: .color(Color(red: 1, green: 0.882, blue: 0.604).opacity(alpha)))
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Today's tree in the painted jar: the empty glass, the day's tree on its soil, and the
/// dome's light over it. A seed sits low; the tree grows taller through the day. A crack or a
/// gold seal is drawn on the dome; a stage just reached crossfades from `grewFrom`.
struct TreeJarPicture: View {
    struct Tree: Equatable {
        let kind: String
        let stage: Int
        var dry = false
        /// How far through this stage (0 to 1): the tree grows toward the next stage's size all day.
        var part: Double = 0
    }
    let tree: Tree
    var marks: GlassCracks.Look = .none
    var glint = false
    var grewFrom: Int? = nil
    var grown = true
    /// Today's living jar: the tree sways from its root and its size glides. Off for small, still pictures.
    var live = false
    @State private var sway = false

    // Every stage's painting stands on the grown tree's grass disc, so the size stays put and the plant grows in the picture.
    private static let sizes: [CGFloat] = [0.40, 0.40, 0.40, 0.40, 0.40]

    /// The tree's size as a share of the jar. It grows from this stage's size toward the next
    /// one's through the stage, so nothing jumps when a stage arrives.
    static func scale(_ tree: Tree) -> CGFloat {
        if tree.dry { return 0.36 }
        let stage = max(0, min(TreeRuns.lastStage, tree.stage))
        let from = sizes[stage]
        guard stage > 0 else { return from }
        let to = stage < TreeRuns.lastStage ? sizes[stage + 1] : from + 0.02
        return from + (to - from) * CGFloat(max(0, min(1, tree.part)))
    }

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            ZStack(alignment: .topLeading) {
                Image("glass_empty").resizable().scaledToFill().frame(width: side, height: side)
                if let grewFrom {
                    // A new stage: the old picture sinks back and the new one rises out of the soil.
                    treeImage(Tree(kind: tree.kind, stage: grewFrom, dry: tree.dry, part: 1), side: side, rise: grown ? 0.82 : 1)
                        .opacity(grown ? 0 : 1)
                    treeImage(tree, side: side, rise: grown ? 1 : 0.5).opacity(grown ? 1 : 0)
                } else {
                    treeImage(tree, side: side)
                }
                Image("glass_dome").resizable().scaledToFill().frame(width: side, height: side)
                    .blendMode(.screen).opacity(0.55)
                if marks != .none { GlassCracks(look: marks, glint: glint).frame(width: side, height: side) }
            }
            .frame(width: side, height: side)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .aspectRatio(1, contentMode: .fit)
        .accessibilityHidden(true)
        .onAppear { if live { sway = true } }
    }

    private func treeImage(_ tree: Tree, side: CGFloat, rise: CGFloat = 1) -> some View {
        let scale = Self.scale(tree)
        return Image(TreeRuns.treeArt(kind: tree.kind, stage: tree.stage, dry: tree.dry))
            .resizable().scaledToFit()
            .frame(width: side * scale, height: side * scale)
            .saturation(tree.dry ? 0.7 : 1)
            .shadow(color: .black.opacity(0.35), radius: side * 0.01, y: side * 0.006)
            // a slow sway from the root, as in still air under glass
            .rotationEffect(.degrees(live ? (sway ? 1.1 : -1.1) : 0), anchor: UnitPoint(x: 0.5, y: 0.93))
            .animation(live ? .easeInOut(duration: 4.6).repeatForever(autoreverses: true) : nil, value: sway)
            .scaleEffect(rise, anchor: UnitPoint(x: 0.5, y: 0.93))
            .offset(x: side * (0.5 - scale / 2), y: side * (0.735 - scale))
            // its size glides to where the clock puts it
            .animation(live ? .easeInOut(duration: 1.4) : nil, value: scale)
    }
}

/// The day arc round the jar (Today): a thin track, gold from the start to now, a tick each hour
/// (a bigger one every 6 hours), small gold dots at the tree's stages, and a light at now that
/// breathes softly (still under Reduce Motion). Parts run 0 (bottom left) to 1 (bottom right).
private struct DayArc: View {
    let part: Double
    let showNow: Bool
    /// Hours from the start to the day's end, and the clock hour of the start.
    let hours: Int
    let firstHour: Int
    let stages: [Double]
    let tones: UTones
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// 270° from the bottom left (135°) clockwise over the top.
    static let startAngle = 135.0
    static let sweep = 270.0

    var body: some View {
        GeometryReader { geo in
            let size = min(geo.size.width, geo.size.height)
            let c = CGPoint(x: geo.size.width / 2, y: geo.size.height / 2)
            let r = size * 0.455
            ZStack {
                Canvas { ctx, _ in
                    // hour ticks, outside the track
                    for h in 0...hours {
                        let big = (firstHour + h) % 6 == 0
                        let a = angle(Double(h) / Double(hours))
                        var tick = Path()
                        tick.move(to: point(c, r + 4, a))
                        tick.addLine(to: point(c, r + (big ? 10 : 7), a))
                        ctx.stroke(tick, with: .color(Color.white.opacity(big ? 0.32 : 0.16)), lineWidth: big ? 1.6 : 1)
                    }
                    // the track
                    var track = Path()
                    track.addArc(center: c, radius: r, startAngle: .degrees(Self.startAngle),
                                 endAngle: .degrees(Self.startAngle + Self.sweep), clockwise: false)
                    ctx.stroke(track, with: .color(Color.white.opacity(0.12)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    // gold up to now
                    if part > 0 {
                        var fill = Path()
                        fill.addArc(center: c, radius: r, startAngle: .degrees(Self.startAngle),
                                    endAngle: .degrees(angle(part)), clockwise: false)
                        ctx.addFilter(.shadow(color: tones.gold.opacity(0.5), radius: 4))
                        ctx.stroke(fill, with: .color(tones.gold), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    }
                }
                // the tree's stages: sprout, young, full
                ForEach(stages.indices, id: \.self) { i in
                    let passed = part >= stages[i]
                    Circle().fill(passed ? tones.goldTop : tones.gold.opacity(0.55))
                        .frame(width: 6, height: 6)
                        .overlay { Circle().stroke(Color.black.opacity(0.35), lineWidth: 0.5) }
                        .position(point(c, r, angle(stages[i])))
                }
                if showNow {
                    NowLight(gold: tones.gold, still: reduceMotion)
                        .position(point(c, r, angle(part)))
                }
            }
        }
        .accessibilityHidden(true)
    }

    private func angle(_ part: Double) -> Double { Self.startAngle + Self.sweep * max(0, min(1, part)) }

    private func point(_ c: CGPoint, _ r: CGFloat, _ degrees: Double) -> CGPoint {
        let a = degrees * .pi / 180
        return CGPoint(x: c.x + r * CGFloat(cos(a)), y: c.y + r * CGFloat(sin(a)))
    }
}

/// The light at now: a bright core in a soft gold glow that swells and fades every 2.4 s.
private struct NowLight: View {
    let gold: Color
    let still: Bool

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: still)) { context in
            let beat = still ? 0.5 : (sin(context.date.timeIntervalSinceReferenceDate * 2 * .pi / 2.4) + 1) / 2
            ZStack {
                Circle().fill(RadialGradient(colors: [gold.opacity(0.55), gold.opacity(0)], center: .center, startRadius: 0, endRadius: 14))
                    .frame(width: 28, height: 28)
                    .scaleEffect(0.8 + 0.35 * beat).opacity(0.6 + 0.4 * beat)
                Circle().fill(Color(red: 1, green: 0.96, blue: 0.86)).frame(width: 9, height: 9)
                    .shadow(color: gold, radius: 4)
            }
        }
    }
}
