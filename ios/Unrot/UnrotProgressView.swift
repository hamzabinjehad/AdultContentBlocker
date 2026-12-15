import Charts
import SwiftUI

/// Forest (premium Forest, design/unlure-forest-ux-2026-12-13): the level over the night sky and the
/// painted hill with the range's trees, Week / Month / All on glass; the clean days of the range as one
/// big number; today's tree stage by stage (it opens the seed box); the calendar; the next prize with
/// the nine on a shelf (they open Prizes); this week in three numbers; Sleep, Focus and Calm; and the
/// seed box and Look deeper, which keeps the deeper cards (the week, the gauge, the feed chart, when the
/// pull comes, how the week felt, what was kept out and four habits). Today's tree is drawn but never
/// counted (`ForestRange`). A heavy day is a small plant, never a dead one; nothing is ever wiped.
struct UnrotProgressView: View {
    @AppStorage(ReminderScheduler.enabledKey) private var remindersOn = false
    @Environment(\.dynamicTypeSize) private var typeSize
    /// Rows that sit side by side stack once text is at an accessibility size.
    private var rowLayout: AnyLayout {
        typeSize.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading, spacing: 6))
                                     : AnyLayout(HStackLayout(alignment: .firstTextBaseline))
    }
    @ObservedObject var store: UnrotStore
    let facts: UnrotShieldFacts
    let now: Date
    @State private var explain = false
    @State private var range: ChartRange = .week
    /// The Forest's range on the hill: 0 week, 1 month, 2 all (`ForestRange`).
    @State private var woodRange = 0
    /// Month: how many months back from today's.
    @State private var monthsBack = 0
    /// Look deeper's own Week / Month / All for the feed cards.
    @State private var deepRange = 0
    /// Look deeper's tab, as Android: 0 Week, 1 Helps, 2 Hours, 3 Got back (no Apps or Your day on iPhone: no such data).
    @State private var deepTab = 0
    @State private var seedBox = false
    @State private var deeperOpen = false
    @State private var prizesOpen = false
    /// A prize earned since the last look, shown once.
    @State private var reveal: ForestPrizes.Prize?
    /// The big number, counting up to the range's clean days.
    @State private var shownClean: Double = 0
    /// The range (and month) the number last counted for.
    @State private var countedRange = ""
    /// Plus locks: Month and All carry the key (PlusGate.rangeOpen).
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var keyLock: PlusGate.Lock?
    @State private var quietNights = 0
    private static let trendIcons = ["arrow.down.right", "arrow.up.right"]
    /// Which prizes have been shown (`ForestPrizes.reveal`); absent until the first look.
    private static let prizesSeenKey = "unlure.forest.prizesSeen"
    @State private var scrubDay: Date?
    @State private var openDay: DayRef?
    /// The habit rings fill once, when they first appear.
    @State private var grown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var onOpenNotes: (Date) -> Void = { _ in }
    var onCheckIn: () -> Void = {}
    /// Opens a tool from a habit tile (quiet hours, Focus, Breathe).
    var onTool: (UnrotTool) -> Void = { _ in }
    @Environment(\.horizontalSizeClass) private var sizeClass

    private var week: [Date] { UnrotFormat.lastDays(7, now: now) }
    private var measuredWeek: [Int] {
        week.dropLast().compactMap { store.feed[UnrotFormat.dayKey($0)] }
    }
    private var nowAverage: Int? {
        measuredWeek.isEmpty ? nil : measuredWeek.reduce(0, +) / measuredWeek.count
    }
    /// Month and All open with Unlimited; a range that is not open reads as Week.
    private var historyOpen: Bool { PlusGate.rangeOpen(ForestRange.month, plus: plus.unlocked) }
    private var shownRange: Int { ForestRange.clamp(woodRange, longHistoryOpen: historyOpen) }
    /// The hill's switch: a new range starts at today's month.
    private var rangeBinding: Binding<Int> {
        Binding(get: { shownRange }, set: { next in monthsBack = 0; woodRange = next })
    }
    /// While a page is open over Forest, its own sheets present; Forest's wait.
    private func onForest<T>(_ binding: Binding<T?>) -> Binding<T?> { deeperOpen ? .constant(nil) : binding }
    private func onForest(_ binding: Binding<Bool>) -> Binding<Bool> { deeperOpen ? .constant(false) : binding }

    var body: some View {
        let forest = store.forest(now: now)
        let range = shownRange
        let monthOf = ForestRange.monthFirst(forest.today, adding: -monthsBack)
        let rangeDays = ForestRange.days(forest, range: range, monthOf: monthOf)
        let clean = ForestRange.clean(rangeDays)
        let prizes = ForestPrizes.of(forest)
        ScrollViewReader { scroller in
        ScrollView {
            VStack(spacing: 0) {
                UnrotForestCard(store: store, now: now, range: rangeBinding, monthsBack: monthsBack,
                                keyed: { !PlusGate.rangeOpen($0, plus: plus.unlocked) }, onKey: { _ in keyLock = .history },
                                onOpenDay: { day in openDay = DayRef(date: day) },
                                titleTrailing: AnyView(titleButtons))
                VStack(spacing: 14) {
                    // Day one has no finished day: the hill's dashed spot and card say it, with no giant 0.
                    // Month on the 1st has no finished day yet: no big 0 either, only the chips.
                    if !forest.trees.isEmpty { cleanDays(forest, clean: clean, showNumber: !rangeDays.isEmpty).padding(.top, 8).padding(.bottom, 12) }
                    todayCard(forest).id("today-card")
                    UnrotForestCalendar(store: store, now: now, range: range, monthsBack: $monthsBack,
                                        onOpenDay: { day in openDay = DayRef(date: day) },
                                        onOpenMonth: { back in
                                            monthsBack = back
                                            withAnimation(reduceMotion ? nil : .spring(response: 0.4, dampingFraction: 0.72)) { woodRange = ForestRange.month }
                                        })
                        .id("calendar")
                    prizeCard(prizes, forest: forest).id("prize-card")
                    weekCard
                    helpers.padding(.top, 8).id("helpers")
                    pageButtons.padding(.top, 4)
                }
                .padding(.horizontal, 16)
                .padding(.top, forest.trees.isEmpty ? 14 : 0)
            }
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .sheet(isPresented: onForest($explain)) { explainer }
        .plusKey(onForest($keyLock), minutesADay: store.answers.beforeMinutes)
        .sheet(isPresented: $seedBox) {
            UnrotSeedBoxSheet(store: store, now: now)
        }
        .sheet(item: onForest($openDay)) { ref in dayPage(ref) }
        .fullScreenCover(item: $reveal) { prize in
            UnrotPrizeReveal(prize: prize, startDone: Self.debugRevealDone) { reveal = nil }
        }
        .navigationDestination(isPresented: $deeperOpen) { deeperPage }
        .navigationDestination(isPresented: $prizesOpen) { UnrotPrizesPage(store: store, now: now) }
        .onAppear {
            quietNights = Self.readQuietNights()
            showNewPrize(prizes)
            #if DEBUG
            // Screenshots: `-unrot-forest-day 11` opens the page of the day eleven days ago.
            let args = ProcessInfo.processInfo.arguments
            if openDay == nil, let i = args.firstIndex(of: "-unrot-forest-day"), args.indices.contains(i + 1), let back = Int(args[i + 1]) {
                openDay = DayRef(date: TreeRuns.date(ofDay: store.forest(now: now).today - back))
            }
            // `-unrot-seedbox` opens the seed box; `-unrot-range 1` and `-unrot-month-back 1` pick what
            // the hill shows; `-unrot-prizes` and `-unrot-deeper` (or `-unrot-time-open`) open those pages;
            // `-unrot-reveal` (`-unrot-reveal-done`) shows the next prize's reveal; `-unrot-scroll calendar`
            // scrolls to a card (today-card, calendar, prize-card, helpers).
            if args.contains("-unrot-seedbox") { seedBox = true }
            if let i = args.firstIndex(of: "-unrot-range"), args.indices.contains(i + 1), let r = Int(args[i + 1]) { woodRange = r }
            if let i = args.firstIndex(of: "-unrot-month-back"), args.indices.contains(i + 1), let b = Int(args[i + 1]) { monthsBack = b }
            if args.contains("-unrot-prizes") { prizesOpen = true }
            if args.contains("-unrot-deeper") || args.contains("-unrot-time-open") { deeperOpen = true }
            if args.contains("-unrot-reveal") || args.contains("-unrot-reveal-done") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { reveal = ForestPrizes.next(prizes) ?? prizes.last }
            }
            if let i = args.firstIndex(of: "-unrot-scroll"), args.indices.contains(i + 1) {
                let id = args[i + 1]
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { scroller.scrollTo(id, anchor: .top) }
            }
            if args.contains("-unrot-scroll-range") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { scroller.scrollTo("calendar", anchor: .center) }
            }
            #endif
        }
        // Opening Forest or a new range counts up from 0; a new figure in the same range counts on
        // from where it was.
        .task(id: "\(range)|\(monthsBack)|\(clean)") {
            let key = "\(range)|\(monthsBack)"
            count(to: clean, fromZero: key != countedRange)
            countedRange = key
        }
        .onDisappear { countedRange = "" }
        }
    }

    #if DEBUG
    private static let debugRevealDone = ProcessInfo.processInfo.arguments.contains("-unrot-reveal-done")
    #else
    private static let debugRevealDone = false
    #endif

    /// The big number counts up from 0 when the range changes, and on to a new figure otherwise.
    private func count(to target: Int, fromZero: Bool) {
        guard !reduceMotion else { shownClean = Double(target); return }
        if fromZero {
            var still = Transaction()
            still.disablesAnimations = true
            withTransaction(still) { shownClean = 0 }
        }
        DispatchQueue.main.async {
            withAnimation(.easeOut(duration: 1.1)) { shownClean = Double(target) }
        }
    }

    /// A prize earned since the last look comes up once; the first look ever only remembers what
    /// was already earned, so nobody meets a pile of old prizes after updating.
    private func showNewPrize(_ prizes: [ForestPrizes.Prize]) {
        let defaults = UserDefaults.standard
        let next = ForestPrizes.reveal(prizes, seen: defaults.stringArray(forKey: Self.prizesSeenKey))
        defaults.set(next.seen, forKey: Self.prizesSeenKey)
        guard let prize = next.prize else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { if reveal == nil { reveal = prize } }
    }

    private func dayPage(_ ref: DayRef) -> some View {
        UnrotDayView(store: store, date: ref.date) { day in
            openDay = nil
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { onOpenNotes(day) }
        }
    }

    // MARK: - Title bar

    /// Share and "?" on glass, beside the level title. The share card shows the forest and today's
    /// tree, never anything else (nothing kept out).
    private var titleButtons: some View {
        let share = ShareCard.image(store: store, now: now)
        return HStack(spacing: 2) {
            ShareLink(item: share, preview: SharePreview(Text("u.share.title"), image: share)) {
                glassCircle("square.and.arrow.up")
            }
            .accessibilityLabel(Text("u.share.button"))
            Button { explain = true } label: { glassCircle("questionmark") }
                .accessibilityLabel(Text("u.progress.explain"))
        }
    }

    private func glassCircle(_ symbol: String) -> some View {
        Image(systemName: symbol).font(.system(size: 16, weight: .semibold)).foregroundStyle(UPalette.ink)
            .frame(width: 38, height: 38)
            .background(Color.white.opacity(0.07), in: Circle())
            .overlay { Circle().strokeBorder(Color.white.opacity(0.08), lineWidth: 1) }
            .frame(width: 44, height: 44)
            .contentShape(Circle())
    }

    // MARK: - The range's clean days

    private func cleanDays(_ forest: TreeRuns.Forest, clean: Int, showNumber: Bool = true) -> some View {
        let label = Text(clean == 1 ? "u.fr4.cleanDay" : "u.fr4.cleanDays")
        return VStack(spacing: 4) {
            if showNumber {
            VStack(spacing: 4) {
            CountUpNumber(value: shownClean)
                .font(.uDisplay(96))
                .tracking(-2)
                .monospacedDigit()
                .foregroundStyle(LinearGradient(colors: [Color(red: 1, green: 0.953, blue: 0.824), Color(red: 0.922, green: 0.796, blue: 0.525),
                                                         Color(red: 0.725, green: 0.541, blue: 0.18)],
                                                startPoint: .top, endPoint: .bottom))
                .shadow(color: UPalette.gold.opacity(0.28), radius: 22)
                .lineLimit(1).minimumScaleFactor(0.5)
                .dynamicTypeSize(...DynamicTypeSize.xxLarge)
            label.font(.system(size: 16)).foregroundStyle(Color(red: 0.929, green: 0.886, blue: 0.8))
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: "\(clean) ") + label)
            }
            chips(forest).padding(.top, showNumber ? 10 : 0)
        }
        .frame(maxWidth: .infinity)
    }

    /// Days in a row and days sealed with gold; fully protected days on a line of their own when there are any.
    private func chips(_ forest: TreeRuns.Forest) -> some View {
        let rings = store.rings()
        return VStack(spacing: 8) {
            HStack(spacing: 14) {
                HStack(spacing: 4) {
                    let run = forest.todayDry ? 0 : forest.inARow
                    Text(verbatim: "\(run)").fontWeight(.bold).foregroundStyle(UPalette.ink)
                    Text(run == 1 ? "u.forest.stat.rowOne" : "u.forest.stat.row")
                }
                if forest.sealedTrees > 0 {
                    Rectangle().fill(Color.white.opacity(0.14)).frame(width: 1, height: 14).accessibilityHidden(true)
                    HStack(spacing: 6) {
                        Ellipse().strokeBorder(UPalette.gold, lineWidth: 1.5).frame(width: 16, height: 7)
                            .shadow(color: UPalette.gold.opacity(0.6), radius: 3).accessibilityHidden(true)
                        Text(verbatim: "\(forest.sealedTrees)").fontWeight(.bold).foregroundStyle(UPalette.ink)
                        Text("u.forest.stat.sealed")
                    }
                }
            }
            if rings > 0 {
                HStack(spacing: 6) {
                    Circle().strokeBorder(UPalette.gold, lineWidth: 1.5).frame(width: 9, height: 9).accessibilityHidden(true)
                    Text(verbatim: "\(rings)").fontWeight(.bold).foregroundStyle(UPalette.ink)
                    Text(rings == 1 ? "u.fr4.closedDay" : "u.fr4.closedDays")
                }
            }
        }
        .font(.system(size: 14)).foregroundStyle(UPalette.dim)
        .lineLimit(1).minimumScaleFactor(0.75)
        .accessibilityElement(children: .combine)
    }

    // MARK: - Today's tree, stage by stage

    /// Seed, sprout, sapling, young tree and full tree for today's kind: the stage it is at larger
    /// and breathing, the later ones pale, each with its hour. A dry day shows the dry tree, no "now".
    /// A tap opens the seed box.
    private func todayCard(_ forest: TreeRuns.Forest) -> some View {
        let stage = store.treeStage(now)
        let dry = forest.todayDry
        let full = Text(verbatim: hourText(TreeRuns.stageHour(TreeRuns.lastStage)))
        let kindName = Text(uKey("u.tree.low.", forest.todayKind))
        return Button { seedBox = true } label: {
            VStack(spacing: 10) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text("u.fr4.todayKind \(kindName)").font(.uDisplay(20)).foregroundStyle(UPalette.ink)
                        .lineLimit(1).minimumScaleFactor(0.8)
                    Spacer(minLength: 8)
                    Group {
                        if dry { Text("u.tree.title.rest") }
                        else if stage >= TreeRuns.lastStage { Text("u.tree.title.full") }
                        else { Text("u.fr4.fullAt \(full)") }
                    }
                    .font(.system(size: 13)).foregroundStyle(UPalette.gold)
                    .lineLimit(1)
                }
                .padding(.horizontal, 4)
                HStack(alignment: .bottom, spacing: 0) {
                    ForEach(0...TreeRuns.lastStage, id: \.self) { i in
                        stageColumn(i, stage: stage, kind: forest.todayKind, dry: dry)
                            .frame(maxWidth: .infinity)
                    }
                }
                .background(alignment: .bottom) {
                    GeometryReader { geo in
                        let w = geo.size.width, y = geo.size.height - 30
                        Capsule().fill(Color.white.opacity(0.08)).frame(width: w * 0.8, height: 2).position(x: w * 0.5, y: y)
                        Capsule().fill(LinearGradient(colors: [Color(red: 0.725, green: 0.541, blue: 0.18), Color(red: 0.945, green: 0.843, blue: 0.612)],
                                                      startPoint: .leading, endPoint: .trailing))
                            .frame(width: max(0.5, w * 0.8 * Double(stage) / Double(TreeRuns.lastStage)), height: 2)
                            .shadow(color: UPalette.gold.opacity(0.6), radius: 3)
                            .position(x: w * 0.1 + w * 0.4 * Double(stage) / Double(TreeRuns.lastStage), y: y)
                    }
                    .accessibilityHidden(true)
                }
                .environment(\.layoutDirection, .leftToRight)
            }
            .padding(.horizontal, 14).padding(.top, 16).padding(.bottom, 14)
            .frame(maxWidth: .infinity)
            .progressLit(corner: 24)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("u.fr4.todayKind \(kindName)"))
        .accessibilityValue(dry ? Text("u.tree.title.rest") : treePlaque(kind: forest.todayKind, stage: stage))
        .accessibilityHint(Text("u.seed.title"))
        .accessibilityAddTraits(.isButton)
    }

    private func stageColumn(_ i: Int, stage: Int, kind: String, dry: Bool) -> some View {
        let current = i == stage
        return VStack(spacing: 6) {
            Image(TreeRuns.treeArt(kind: kind, stage: i, dry: dry && current))
                .resizable().scaledToFit()
                .frame(width: current ? 72 : 54, height: current ? 72 : 54)
                .saturation(i > stage ? 0 : 1).opacity(i > stage ? 0.32 : 1)
                .modifier(ForestBob(still: reduceMotion || !current || dry))
                .background {
                    if current && !dry {
                        Circle().fill(RadialGradient(colors: [Color(red: 1, green: 0.867, blue: 0.588).opacity(0.45), .clear],
                                                     center: .center, startRadius: 0, endRadius: 42))
                            .frame(width: 84, height: 84)
                            .modifier(ForestBreathe(still: reduceMotion))
                    }
                }
            Group {
                if current && !dry {
                    Text("u.forest.now").fontWeight(.bold).foregroundStyle(UPalette.onGold)
                        .padding(.horizontal, 7).padding(.vertical, 3)
                        .background(UPalette.gold, in: RoundedRectangle(cornerRadius: 7, style: .continuous))
                } else if i == 0 {
                    Text(uKey("u.tree.end.", store.dayEndHour)).foregroundStyle(Color(red: 0.553, green: 0.529, blue: 0.49))
                        .padding(.vertical, 3)
                } else {
                    Text(verbatim: hourText(TreeRuns.stageHour(i))).foregroundStyle(Color(red: 0.553, green: 0.529, blue: 0.49))
                        .padding(.vertical, 3)
                }
            }
            .font(.system(size: 10)).lineLimit(1).minimumScaleFactor(0.7)
        }
    }

    private func hourText(_ hour: Int) -> String {
        (Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: now) ?? now).formatted(.dateTime.hour())
    }

    // MARK: - The next prize and the shelf

    /// The next streak prize in its ring with the days still to go, and all nine on a shelf under
    /// it. When every streak prize is earned it reads "9 of 9" with the year's prize lit. A tap
    /// opens Prizes.
    private func prizeCard(_ prizes: [ForestPrizes.Prize], forest: TreeRuns.Forest) -> some View {
        let next = ForestPrizes.next(prizes)
        let lead = next ?? prizes.first(where: { $0.kind == .row365 }) ?? prizes[0]
        return Button { prizesOpen = true } label: {
            VStack(spacing: 14) {
                HStack(spacing: 16) {
                    ZStack {
                        Circle().stroke(Color.white.opacity(0.08), lineWidth: 3.5)
                        Circle().trim(from: 0, to: lead.part)
                            .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3.5, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                            .shadow(color: UPalette.gold.opacity(0.6), radius: 3)
                        PrizeArt(prize: lead, next: next != nil, size: 62)
                            .modifier(ForestBob(duration: 1.3, still: reduceMotion))
                    }
                    .frame(width: 92, height: 92)
                    .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        if let next {
                            Text(next.toGo == 1 ? "u.fr4.dayOne" : "u.fr4.days \(next.toGo)")
                                .font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                            Text("u.fr4.toPrize \(prizeName(next.kind))").font(.system(size: 14)).foregroundStyle(UPalette.dim)
                        } else {
                            Text("u.fr4.countOf \(ForestPrizes.earnedCount(prizes)) \(prizes.count)")
                                .font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                            Text("u.fr4.prizes").font(.system(size: 14)).foregroundStyle(UPalette.dim)
                        }
                    }
                    .lineLimit(1).minimumScaleFactor(0.75)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.forward").font(.system(size: 15, weight: .semibold)).foregroundStyle(UPalette.gold)
                }
                Rectangle().fill(Color.white.opacity(0.07)).frame(height: 1)
                HStack(spacing: 2) {
                    ForEach(prizes) { prize in
                        PrizeArt(prize: prize, next: prize.kind == next?.kind, size: 32)
                            .shadow(color: prize.earned ? UPalette.gold.opacity(0.35) : .clear, radius: 6)
                            .frame(maxWidth: .infinity)
                    }
                }
                .accessibilityHidden(true)
            }
            .padding(16)
            .progressLit(corner: 24)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityHint(Text("u.fr4.prizes"))
    }

    // MARK: - This week

    /// One window for all three, the 7 dates ending today: times kept out (only on this phone), time
    /// given back against the person's usual day (left out with no usage data, never "0 m"), and days
    /// with a check-in.
    private var weekCard: some View {
        let todayKey = store.feedDay(now)
        let keys = week.map { UnrotFormat.dayKey($0) }
        let gains = keys.filter { $0 != todayKey }.compactMap { store.gains[$0] }
        let given = gains.reduce(0, +)
        let checkIns = keys.filter { store.checkIns[$0] != nil }.count
        return HStack(spacing: 0) {
            weekValue(Text(verbatim: "\(store.triesThisWeek(now))")) {
                HStack(spacing: 4) {
                    Text("u.pr.kept")
                    Image("obj_lock").resizable().scaledToFit().frame(width: 11, height: 11).accessibilityHidden(true)
                }
            }
            .accessibilityHint(Text("u.kept.private"))
            if given > 0 {
                Rectangle().fill(Color.white.opacity(0.07)).frame(width: 1).accessibilityHidden(true)
                weekValue(Text(verbatim: UnrotFormat.short(minutes: given))) { Text("u.stat.given") }
            }
            Rectangle().fill(Color.white.opacity(0.07)).frame(width: 1).accessibilityHidden(true)
            weekValue(Text(verbatim: "\(checkIns)/7")) { Text("u.recap.checkins") }
        }
        .fixedSize(horizontal: false, vertical: true)
        .padding(.vertical, 14).padding(.horizontal, 6)
        .progressLit(corner: 24)
    }

    private func weekValue<Label: View>(_ value: Text, @ViewBuilder label: () -> Label) -> some View {
        VStack(spacing: 2) {
            value.font(.uDisplay(26)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.6)
            label().font(.system(size: 12)).foregroundStyle(UPalette.dim).lineLimit(1).minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    // MARK: - Sleep, Focus, Calm

    private var helpers: some View {
        HStack(spacing: 8) {
            helper("obj_moon", "u.pr.sleep", .rules)
            helper("obj_target", "u.meter.focus", .focus)
            helper("obj_wave", "u.meters.title", .breathe)
        }
    }

    private func helper(_ art: String, _ title: LocalizedStringKey, _ tool: UnrotTool) -> some View {
        Button { onTool(tool) } label: {
            VStack(spacing: 6) {
                Image(art).resizable().scaledToFit().frame(width: 52, height: 52)
                    .frame(width: 64, height: 58)
                    .background(alignment: .bottom) {
                        Ellipse().fill(RadialGradient(colors: [UPalette.gold.opacity(0.28), .clear], center: .center, startRadius: 0, endRadius: 24))
                            .frame(width: 48, height: 12)
                    }
                    .accessibilityHidden(true)
                Text(title).font(.system(size: 13, weight: .medium)).foregroundStyle(Color(red: 0.929, green: 0.886, blue: 0.8))
                    .lineLimit(1).minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - Seed box and Look deeper

    private var pageButtons: some View {
        HStack(spacing: 10) {
            pageButton(art: TreeRuns.treeArt(kind: store.forest(now: now).todayKind, stage: 0), title: "u.seed.title") { seedBox = true }
            pageButton(art: "obj_chart", title: "u.fr4.lookDeeper") { deeperOpen = true }
        }
    }

    private func pageButton(art: String, title: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Image(art).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                Text(title).font(.system(size: 15, weight: .medium)).foregroundStyle(UPalette.ink)
                    .lineLimit(1).minimumScaleFactor(0.75)
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(Color(red: 0.553, green: 0.529, blue: 0.49))
            }
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity, minHeight: 58)
            .progressLit(corner: 20)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - Look deeper

    /// The deeper cards, moved from Forest whole, in short tabs as on Android: the week (with its own
    /// Week / Month / All and the same key, and the feed chart), what helps (the gauge, four habits and
    /// how the week felt), the hard hours (when the pull comes) and what came back (kept out, only on
    /// this phone).
    private var deeperPage: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("u.fr4.lookDeeper").font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                deeperTabs
                switch deepTab {
                case 1:
                    gauge
                    habits
                    moodWeek
                case 2:
                    pullHours
                case 3:
                    keptOut
                default:
                    ProgressRangeSwitch(range: $deepRange, keyed: { !PlusGate.rangeOpen($0, plus: plus.unlocked) },
                                        onKey: { _ in keyLock = .history })
                    // One chart (14 Dec, style B): the feed-time line, with the gold between it and
                    // the before line as the time given back. It replaced the week trees and the bars.
                    switch ForestRange.clamp(deepRange, longHistoryOpen: historyOpen) {
                    case 0: glowLine(count: 7)
                    case 1: glowLine(count: 30)
                    default: glowLine(count: max(7, store.day(now)))
                    }
                }
                Button { explain = true } label: {
                    Text("u.progress.explain").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 18).padding(.top, 4).padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .unrotRoom()
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .sheet(isPresented: $explain) { explainer }
        .plusKey($keyLock, minutesADay: store.answers.beforeMinutes)
        .sheet(item: $openDay) { ref in dayPage(ref) }
    }

    /// Look deeper's tabs as gold chips (Android's DeeperTabs); they scroll sideways when a language runs long.
    private var deeperTabs: some View {
        let labels: [LocalizedStringKey] = ["u.pr.week", "u.fr4.tabHelps", "u.fr4.tabHours", "u.fr4.tabBack"]
        return ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                ForEach(labels.indices, id: \.self) { i in
                    let on = i == deepTab
                    Button {
                        UISelectionFeedbackGenerator().selectionChanged()
                        deepTab = i
                    } label: {
                        Text(labels[i]).font(.system(size: 15, weight: .bold))
                            .foregroundStyle(on ? Color(red: 0.102, green: 0.078, blue: 0.031) : Color(red: 0.725, green: 0.682, blue: 0.604))
                            .padding(.horizontal, 14).frame(minHeight: 40)
                            .background(on ? UPalette.gold : Color(red: 0.102, green: 0.102, blue: 0.11), in: Capsule())
                            .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? [.isSelected] : [])
                }
            }
        }
    }

    // MARK: - Gauge

    /// "Am I better than before?" as one arc and two lines: before and now. With no
    /// measured day yet the same card says so in words instead of an empty gauge.
    private var gauge: some View {
        let before = store.answers.beforeMinutes
        let day = max(1, store.day(now))
        return Button { explain = true } label: {
            VStack(spacing: 12) {
                if before > 0, let nowMinutes = nowAverage {
                    let percent = GivenBack.percent(before: before, now: nowMinutes)
                    let part = percent < 0 ? min(1, Double(-percent) / 100) : 0
                    VStack(spacing: 4) {
                        ZStack(alignment: .bottom) {
                            ZStack {
                                Circle().trim(from: 0.5, to: 1)
                                    .stroke(Color.white.opacity(0.09), style: StrokeStyle(lineWidth: 13, lineCap: .round))
                                if part > 0 {
                                    Circle().trim(from: 0.5, to: 0.5 + 0.5 * part)
                                        .stroke(LinearGradient(colors: [Color(red: 0.624, green: 0.816, blue: 0.478), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                               startPoint: .leading, endPoint: .trailing),
                                                style: StrokeStyle(lineWidth: 13, lineCap: .round))
                                }
                            }
                            .frame(width: 219, height: 219)
                            .padding(6.5)
                            .frame(width: 232, height: 124, alignment: .top)
                            .clipped()
                            Text(verbatim: "\(abs(percent))%")
                                .font(.uDisplay(50, weight: .regular))
                                .foregroundStyle(LinearGradient(colors: [Color(red: 1, green: 0.965, blue: 0.863),
                                                                         Color(red: 0.973, green: 0.91, blue: 0.753), UPalette.gold],
                                                                startPoint: .top, endPoint: .bottom))
                                .accessibilityAddTraits(.isHeader)
                        }
                        Text(LocalizedStringKey(percent <= 0 ? "u.pr.lessThanBefore" : "u.pr.moreThanBefore"))
                            .font(.system(size: 14)).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    // now and before on one line; the bar is what is left of the old time
                    let nowValue = Text(verbatim: UnrotFormat.short(minutes: nowMinutes)).foregroundColor(UPalette.ink).fontWeight(.semibold)
                    let beforeValue = Text(verbatim: UnrotFormat.short(minutes: before)).foregroundColor(UPalette.ink).fontWeight(.semibold)
                    HStack(spacing: 10) {
                        Text("u.pr.now \(nowValue)")
                            .lineLimit(1)
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color.white.opacity(0.10))
                                Capsule().fill(LinearGradient(colors: [Color(red: 0.624, green: 0.816, blue: 0.478), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                              startPoint: .leading, endPoint: .trailing))
                                    .frame(width: geo.size.width * min(1, max(0.03, Double(nowMinutes) / Double(before))))
                            }
                        }
                        .frame(height: 6)
                        Text("u.pr.before \(beforeValue)")
                            .lineLimit(1)
                    }
                    .font(.system(size: 13)).foregroundStyle(UPalette.dim)
                } else {
                    HStack(spacing: 14) {
                        Image("obj_hourglass").resizable().scaledToFit().frame(width: 44, height: 44).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 3) {
                            Group {
                                if before > 0 { Text("u.pr.firstTitle") }
                                else if day <= 7 { Text("u.pr.learnTitle \(day)") }
                                else { Text("u.pr.learnWaitTitle") }
                            }
                            .font(.uDisplay(21, weight: .regular)).foregroundStyle(UPalette.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                            Group {
                                if !facts.feedWatched { Text("u.feed.notWatched") }
                                else if before > 0 { Text("u.pr.firstBody \(UnrotFormat.short(minutes: before))") }
                                else { Text(LocalizedStringKey(day <= 7 ? "u.pr.learnBody" : "u.pr.learnWaitBody")) }
                            }
                            .font(.system(size: 14)).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                    // The wait has an end: one bar for each day of the first week, filled as they pass.
                    if before == 0 && day <= 7 {
                        HStack(spacing: 6) {
                            ForEach(1...7, id: \.self) { i in
                                Capsule()
                                    .fill(i <= day ? AnyShapeStyle(LinearGradient(colors: [Color(red: 0.773, green: 0.604, blue: 0.31), Color(red: 0.973, green: 0.91, blue: 0.753)],
                                                                                    startPoint: .leading, endPoint: .trailing))
                                          : AnyShapeStyle(Color(red: 0.173, green: 0.173, blue: 0.188)))
                                    .frame(height: 6)
                            }
                        }
                        .accessibilityHidden(true)
                    }
                }
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .progressLit(corner: 24)
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - Habits

    private struct Habit: Identifiable {
        let id: String
        let art: String
        let tint: Color
        let title: LocalizedStringKey
        let value: Text
        let unit: LocalizedStringKey
        let part: Double
    }

    /// Quiet nights a week from the saved rule (iPhone keeps no history of past rules).
    private static func readQuietNights() -> Int {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              let config = try? AppUsageConfiguration.load(defaults), config.mode == .quietHours else { return 0 }
        return (config.days & AppUsageConfiguration.allDays).nonzeroBitCount
    }

    /// Four habits, two by two: a ring round a brass object, one value, a two-word unit.
    /// With nothing yet, the value is an invitation instead of a zero.
    private var habits: some View {
        let breaths = week.reduce(0) { $0 + (store.breaths[UnrotFormat.dayKey($1)] ?? 0) }
        let tries = store.triesThisWeek(now)
        let focusLeft = store.focusActive ? max(1, Int((store.focusUntil - now.timeIntervalSince1970) / 60)) : 0
        let list = [
            quietNights > 0
                ? Habit(id: "sleep", art: "obj_moon", tint: Color(red: 0.624, green: 0.69, blue: 1), title: "u.pr.sleep",
                        value: Text(verbatim: "\(quietNights)/7"), unit: "u.pr.sleepUnit", part: Double(quietNights) / 7)
                : Habit(id: "sleep", art: "obj_moon", tint: Color(red: 0.624, green: 0.69, blue: 1), title: "u.pr.sleep",
                        value: Text("u.pr.sleepAdd"), unit: "u.pr.sleepAddUnit", part: 0.04),
            focusLeft > 0
                ? Habit(id: "focus", art: "obj_target", tint: UPalette.gold, title: "u.meter.focus",
                        value: Text(verbatim: UnrotFormat.short(minutes: focusLeft)), unit: "u.pr.focusUnit",
                        part: min(1, max(0.1, Double(focusLeft) / Double(max(1, store.focusLength)))))
                : Habit(id: "focus", art: "obj_target", tint: UPalette.gold, title: "u.meter.focus",
                        value: Text("u.pr.focusStart"), unit: "u.pr.focusStartUnit", part: 0.04),
            breaths > 0
                ? Habit(id: "calm", art: "obj_wave", tint: Color(red: 0.561, green: 0.878, blue: 0.416), title: "u.meters.title",
                        value: Text(verbatim: "\(breaths)"), unit: "u.pr.calmUnit", part: min(1, max(0.04, Double(breaths) / 21)))
                : Habit(id: "calm", art: "obj_wave", tint: Color(red: 0.561, green: 0.878, blue: 0.416), title: "u.meters.title",
                        value: Text("u.pr.calmTry"), unit: "u.pr.calmTryUnit", part: 0.04),
            Habit(id: "kept", art: "obj_shield", tint: Color(red: 0.898, green: 0.561, blue: 0.478), title: "u.pr.kept",
                  value: Text(verbatim: "\(tries)"), unit: "u.pr.keptUnit", part: tries > 0 ? 1 : 0.04)
        ]
        return VStack(spacing: 9) {
            ForEach(0..<2, id: \.self) { row in
                HStack(spacing: 9) {
                    habitTile(list[row * 2]).frame(maxHeight: .infinity)
                    habitTile(list[row * 2 + 1]).frame(maxHeight: .infinity)
                }
                .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    /// "Add quiet hours", "Start a session" and "Try one breath" are invitations: a tap does them.
    @ViewBuilder private func habitTile(_ h: Habit) -> some View {
        let tool: UnrotTool? = ["sleep": .rules, "focus": .focus, "calm": .breathe][h.id]
        if let tool {
            Button { onTool(tool) } label: { habitFace(h) }.buttonStyle(UPressStyle())
        } else {
            habitFace(h)
        }
    }

    private func habitFace(_ h: Habit) -> some View {
        HStack(spacing: 11) {
            ZStack {
                Circle().stroke(Color.white.opacity(0.10), lineWidth: 4.5)
                Circle().trim(from: 0, to: grown || reduceMotion ? h.part : 0)
                    .stroke(h.tint, style: StrokeStyle(lineWidth: 4.5, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.9).delay(0.25), value: grown)
                Image(h.art).resizable().scaledToFit().frame(width: 32, height: 32)
            }
            .frame(width: 56, height: 56)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(h.title).font(.system(size: 12.5)).foregroundStyle(UPalette.dim).lineLimit(1)
                h.value.font(.uDisplay(24, weight: .regular)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.7)
                Text(h.unit).font(.system(size: 11.5)).foregroundStyle(UPalette.dim).lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12).padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .progressLit(corner: 22)
        .accessibilityElement(children: .combine)
        .onAppear { grown = true }
    }

    // MARK: - Glowing line (Look deeper's one chart)

    /// Time in feeds as one smooth gold line under the dashed before line; the glow between them is
    /// the time given back, amber above the line on a day over before. Today is the hollow dot at the
    /// end of a dotted piece, still counting. Tap or drag along it to read a day; a tap opens it.
    private func glowLine(count: Int) -> some View {
        let days = UnrotFormat.lastDays(count, now: now)
        let todayKey = store.feedDay(now)
        let before = store.answers.beforeMinutes
        let gains = store.gains
        let points = days.map { (date: $0, minutes: store.feed[UnrotFormat.dayKey($0)]) }
        let done = points.filter { UnrotFormat.dayKey($0.date) != todayKey }
        let measured = done.compactMap { p in p.minutes.map { (date: p.date, minutes: $0) } }
        let todayPoint = points.last.flatMap { p in p.minutes.map { (date: p.date, minutes: $0) } }
        let given = done.compactMap { gains[UnrotFormat.dayKey($0.date)] }.reduce(0, +)
        let week = count == 7
        let top = Double(max(before, points.compactMap(\.minutes).max() ?? 0, 60)) * 1.12
        let shown = scrubDay.flatMap { d in points.first { Calendar.current.isDate($0.date, inSameDayAs: d) } }
        let gold = LinearGradient(colors: [UPalette.goldLight.opacity(0.34), UPalette.gold.opacity(0.03)], startPoint: .top, endPoint: .bottom)
        return ProgressCardBox {
            VStack(alignment: .leading, spacing: 6) {
                Text(verbatim: UnrotFormat.short(minutes: given))
                    .font(.uDisplay(46))
                    .foregroundStyle(LinearGradient(colors: [UPalette.goldLight, UPalette.goldDeep], startPoint: .top, endPoint: .bottom))
                    .lineLimit(1).minimumScaleFactor(0.6)
                HStack(spacing: 8) {
                    Text("u.tile.givenBack").font(.subheadline).foregroundStyle(UPalette.dim)
                    if week, let trend = WeekTrend.make(days14: UnrotFormat.lastDays(14, now: now).map { UnrotFormat.dayKey($0) },
                                                        today: todayKey, feed: store.feed) {
                        let change = "\(abs(trend.percent))%"
                        let down = trend.percent <= 0
                        HStack(spacing: 4) {
                            Image(systemName: Self.trendIcons[down ? 0 : 1])
                            Text(down ? "u.trend.downOnly \(change)" : "u.trend.upOnly \(change)")
                        }
                        .font(.caption.weight(.bold))
                        .foregroundStyle(down ? UPalette.leaf : UPalette.warn)
                        .padding(.horizontal, 10).padding(.vertical, 4)
                        .background((down ? UPalette.leaf : UPalette.warn).opacity(0.12), in: Capsule())
                    }
                }
            }
            .accessibilityElement(children: .combine)
            Chart {
                if before > 0 {
                    ForEach(measured, id: \.date) { p in
                        // the time kept: from the line up to before
                        AreaMark(x: .value("Day", p.date, unit: .day), yStart: .value("Feed", min(p.minutes, before)),
                                 yEnd: .value("Before", before), series: .value("Part", "kept"))
                            .interpolationMethod(.catmullRom)
                            .foregroundStyle(gold)
                    }
                    if measured.contains(where: { $0.minutes > before }) {
                        ForEach(measured, id: \.date) { p in
                            AreaMark(x: .value("Day", p.date, unit: .day), yStart: .value("Before", before),
                                     yEnd: .value("Feed", max(p.minutes, before)), series: .value("Part", "over"))
                                .interpolationMethod(.catmullRom)
                                .foregroundStyle(UPalette.warn.opacity(0.35))
                        }
                    }
                    RuleMark(y: .value("Before", before))
                        .foregroundStyle(Color.white.opacity(0.65))
                        .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
                        .annotation(position: .top, alignment: .leading, spacing: 3) {
                            Text("u.feed.aim \(UnrotFormat.short(minutes: before))")
                                .font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim)
                        }
                }
                // a soft glow under the line, then the line itself
                ForEach(measured, id: \.date) { p in
                    LineMark(x: .value("Day", p.date, unit: .day), y: .value("Feed", p.minutes), series: .value("Part", "glow"))
                        .interpolationMethod(.catmullRom)
                        .lineStyle(StrokeStyle(lineWidth: 10, lineCap: .round))
                        .foregroundStyle(UPalette.gold.opacity(0.22))
                }
                ForEach(measured, id: \.date) { p in
                    LineMark(x: .value("Day", p.date, unit: .day), y: .value("Feed", p.minutes), series: .value("Part", "line"))
                        .interpolationMethod(.catmullRom)
                        .lineStyle(StrokeStyle(lineWidth: 3, lineCap: .round))
                        .foregroundStyle(UPalette.goldLight)
                }
                if let last = measured.last, let todayPoint {
                    ForEach([last, todayPoint], id: \.date) { p in
                        LineMark(x: .value("Day", p.date, unit: .day), y: .value("Feed", p.minutes), series: .value("Part", "today"))
                            .lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round, dash: [3, 5]))
                            .foregroundStyle(UPalette.goldLight.opacity(0.7))
                    }
                }
                if week || shown != nil {
                    ForEach(measured, id: \.date) { p in
                        let on = shown.map { Calendar.current.isDate($0.date, inSameDayAs: p.date) } ?? false
                        if week || on {
                            PointMark(x: .value("Day", p.date, unit: .day), y: .value("Feed", p.minutes))
                                .symbolSize(on ? 150 : 50)
                                .foregroundStyle(p.minutes > before ? UPalette.warn : UPalette.goldLight)
                        }
                    }
                }
                if let todayPoint {
                    PointMark(x: .value("Day", todayPoint.date, unit: .day), y: .value("Feed", todayPoint.minutes))
                        .symbol(Circle().strokeBorder(lineWidth: 2))
                        .symbolSize(week ? 70 : 40)
                        .foregroundStyle(UPalette.gold)
                }
                if let shown {
                    RuleMark(x: .value("Day", shown.date, unit: .day))
                        .foregroundStyle(Color.white.opacity(0.18))
                }
            }
            .chartYScale(domain: 0...top)
            .chartXScale(domain: (days.first ?? now)...(Calendar.current.date(byAdding: .day, value: 1, to: days.last ?? now) ?? now))
            .chartYAxis(.hidden)
            .chartXAxis {
                AxisMarks(values: .stride(by: .day, count: week ? 1 : 7)) { _ in
                    AxisValueLabel(format: week ? .dateTime.weekday(.narrow) : .dateTime.day().month(.defaultDigits), centered: true)
                        .foregroundStyle(UPalette.dim)
                }
            }
            .chartOverlay { proxy in
                GeometryReader { geo in
                    Rectangle().fill(.clear).contentShape(Rectangle())
                        .gesture(DragGesture(minimumDistance: 0)
                            .onChanged { value in
                                let d = nearestDay(at: value.location, proxy: proxy, geo: geo)
                                if d != scrubDay { UISelectionFeedbackGenerator().selectionChanged() }
                                scrubDay = d
                            }
                            .onEnded { value in
                                if let d = nearestDay(at: value.location, proxy: proxy, geo: geo),
                                   abs(value.translation.width) < 8 { openDay = DayRef(date: d) }
                                scrubDay = nil
                            })
                }
            }
            .frame(height: 190)
            .padding(.top, 8)
            .overlay {
                if points.allSatisfy({ $0.minutes == nil }) {
                    VStack(spacing: 6) {
                        Image("obj_chart").resizable().scaledToFit().frame(width: 40, height: 40).opacity(0.8)
                        Text("u.chart.empty").font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 24)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text("u.week.title"))
            .accessibilityChartDescriptor(FeedChartDescriptor(points: points))
            // The day under the finger, or the hint.
            Group {
                if let shown {
                    let key = UnrotFormat.dayKey(shown.date)
                    HStack(spacing: 10) {
                        (key == todayKey ? Text("u.notes.today") : Text(shown.date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))))
                            .fontWeight(.bold).foregroundStyle(UPalette.ink)
                        Spacer(minLength: 0)
                        if let m = shown.minutes {
                            if key == todayKey {
                                Text("u.glow.today \(UnrotFormat.short(minutes: m))").foregroundStyle(UPalette.dim)
                            } else if before > 0, m > before {
                                Text("u.glow.over \(UnrotFormat.short(minutes: m - before))").fontWeight(.bold).foregroundStyle(UPalette.warn)
                                Text("u.glow.feeds \(UnrotFormat.short(minutes: m))").foregroundStyle(UPalette.dim)
                            } else {
                                let kept = gains[key] ?? max(0, before - m)
                                Text("u.glow.kept \(UnrotFormat.short(minutes: kept))").fontWeight(.bold).foregroundStyle(UPalette.gold)
                                Text("u.glow.feeds \(UnrotFormat.short(minutes: m))").foregroundStyle(UPalette.dim)
                            }
                        } else {
                            Text(verbatim: "—").foregroundStyle(UPalette.dim)
                        }
                    }
                } else if !measured.isEmpty {
                    Text("u.glow.hint").foregroundStyle(UPalette.dim)
                }
            }
            .font(.footnote)
            .lineLimit(1).minimumScaleFactor(0.8)
            .frame(maxWidth: .infinity, minHeight: 40, alignment: .leading)
            .padding(.horizontal, 12)
            .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            if !measured.isEmpty { rangeNumbers(days, showGiven: false) }
            Text(facts.feedWatched ? "u.glow.legend" : "u.feed.notWatched")
                .font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// The day nearest the finger, for the line: a whole day, never after today.
    private func nearestDay(at location: CGPoint, proxy: ChartProxy, geo: GeometryProxy) -> Date? {
        let origin = geo[proxy.plotAreaFrame].origin
        guard let date: Date = proxy.value(atX: location.x - origin.x) else { return nil }
        let day = Calendar.current.startOfDay(for: date)
        return day <= Calendar.current.startOfDay(for: now) ? day : Calendar.current.startOfDay(for: now)
    }

    // MARK: - Feed chart (Swift Charts)

    /// Feed time per day for the chosen range, with the before line. Tap or drag
    /// across the bars to read a day; tap opens it.
    private var bars: some View {
        let days = UnrotFormat.lastDays(range.rawValue, now: now)
        let points = days.map { (date: $0, minutes: store.feed[UnrotFormat.dayKey($0)]) }
        let before = store.answers.beforeMinutes
        let shown = scrubDay.flatMap { d in points.first { Calendar.current.isDate($0.date, inSameDayAs: d) } }
        return ProgressCardBox {
            rowLayout {
                ULabel(range == .week ? "u.week.title" : "u.range.monthTitle")
                if !typeSize.isAccessibilitySize { Spacer() }
                HStack(spacing: 2) {
                    ForEach(ChartRange.allCases, id: \.self) { value in
                        let keyed = value == .month && !PlusGate.rangeOpen(1, plus: plus.unlocked)
                        Button {
                            if keyed { keyLock = .history; return }
                            withAnimation(.easeInOut(duration: 0.25)) { range = value }
                        } label: {
                            Text(LocalizedStringKey(value.titleKey))
                                .font(.caption.weight(range == value ? .bold : .regular))
                                .lineLimit(1).fixedSize()
                                .foregroundStyle(range == value ? Color(red: 0.14, green: 0.09, blue: 0.03) : UPalette.dim)
                                .padding(.horizontal, 12).frame(minHeight: 32)
                                .background(range == value ? Color(red: 1, green: 0.97, blue: 0.90) : .clear, in: Capsule())
                                .overlay(alignment: .topTrailing) {
                                    if keyed { PlusKeyBadge(size: 18).offset(x: 4, y: -5) }
                                }
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(range == value ? .isSelected : [])
                    }
                }
                .padding(3)
                .background(Color.white.opacity(0.08), in: Capsule())
            }
            if let trend = WeekTrend.make(days14: UnrotFormat.lastDays(14, now: now).map { UnrotFormat.dayKey($0) },
                                          today: store.feedDay(now), feed: store.feed) {
                // Only the change: the card's own "a day" figure is in the numbers below.
                let change = "\(abs(trend.percent))%"
                HStack(spacing: 6) {
                    Image(systemName: Self.trendIcons[trend.percent <= 0 ? 0 : 1])
                    Text(trend.percent <= 0 ? "u.trend.downOnly \(change)" : "u.trend.upOnly \(change)")
                }
                .font(.footnote.weight(.semibold))
                .foregroundStyle(trend.percent <= 0 ? UPalette.leaf : UPalette.warn)
            }
            // The day under the finger, or the hint.
            Group {
                if let shown {
                    HStack(spacing: 6) {
                        Text(shown.date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)))
                            .foregroundStyle(UPalette.ink)
                        Text(verbatim: shown.minutes.map { UnrotFormat.short(minutes: $0) } ?? "—")
                            .foregroundStyle(UPalette.goldLight)
                    }
                    .font(.footnote.weight(.semibold))
                } else if points.contains(where: { $0.minutes != nil }) {
                    Text("u.chart.tapHint").font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
            .frame(minHeight: 18, alignment: .leading)
            Chart {
                ForEach(points, id: \.date) { point in
                    if let minutes = point.minutes {
                        BarMark(x: .value(lang("Day", de: "Tag"), point.date, unit: .day), y: .value(lang("Minutes", de: "Minuten"), minutes))
                            .foregroundStyle(LinearGradient(colors: [UPalette.goldLight, Color(red: 0.788, green: 0.553, blue: 0.133)],
                                                            startPoint: .top, endPoint: .bottom))
                            .cornerRadius(range == .week ? 7 : 3)
                            .opacity(scrubDay == nil || Calendar.current.isDate(point.date, inSameDayAs: scrubDay!) ? 1 : 0.45)
                    }
                }
                if before > 0 {
                    RuleMark(y: .value(lang("Before", de: "Vorher"), before))
                        .foregroundStyle(Color.white.opacity(0.7))
                        .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
                        .annotation(position: .bottom, alignment: .trailing, spacing: 3) {
                            Text("u.feed.aim \(UnrotFormat.short(minutes: before))")
                                .font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim)
                        }
                }
            }
            .chartYScale(domain: 0...max(before, points.compactMap(\.minutes).max() ?? 0, 60))
            // Every day of the range has its place, measured or not.
            .chartXScale(domain: (days.first ?? now)...(Calendar.current.date(byAdding: .day, value: 1, to: days.last ?? now) ?? now))
            .chartYAxis(.hidden)
            .chartXAxis {
                AxisMarks(values: .stride(by: .day, count: range == .week ? 1 : 7)) { _ in
                    AxisValueLabel(format: range == .week ? .dateTime.weekday(.narrow) : .dateTime.day().month(.defaultDigits),
                                   centered: true)
                        .foregroundStyle(UPalette.dim)
                }
            }
            .chartOverlay { proxy in
                GeometryReader { geo in
                    Rectangle().fill(.clear).contentShape(Rectangle())
                        .gesture(DragGesture(minimumDistance: 0)
                            .onChanged { value in scrubDay = day(at: value.location, proxy: proxy, geo: geo) }
                            .onEnded { value in
                                if let d = day(at: value.location, proxy: proxy, geo: geo),
                                   abs(value.translation.width) < 8 { openDay = DayRef(date: d) }
                                scrubDay = nil
                            })
                }
            }
            .frame(height: 150)
            .overlay {
                if points.allSatisfy({ $0.minutes == nil }) {
                    VStack(spacing: 6) {
                        Image("obj_chart").resizable().scaledToFit().frame(width: 40, height: 40).opacity(0.8)
                        Text("u.chart.empty").font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 24)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text("u.week.title"))
            .accessibilityChartDescriptor(FeedChartDescriptor(points: points))
            if points.contains(where: { $0.minutes != nil }) { rangeNumbers(days) }
            Text(facts.feedWatched ? "u.week.legend" : "u.feed.notWatched")
                .font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// Average, days under before, the lightest day (tap opens it) and time given back in the range.
    private func rangeNumbers(_ days: [Date], showGiven: Bool = true) -> some View {
        let stats = RangeStats.make(days: days.map { UnrotFormat.dayKey($0) }, today: store.feedDay(now),
                                    feed: store.feed, gains: store.gains, before: store.answers.beforeMinutes)
        let lightestDate = stats.lightest.flatMap { l in days.first { UnrotFormat.dayKey($0) == l.key } }
        return HStack(spacing: 0) {
            stat(stats.average.map { UnrotFormat.short(minutes: $0) } ?? "—", "u.stat.average")
            stat("\(stats.underBefore)/\(stats.measuredDays)", "u.stat.under")
            Button { if let lightestDate { openDay = DayRef(date: lightestDate) } } label: {
                stat(lightestDate.map { $0.formatted(.dateTime.weekday(.abbreviated)) } ?? "—", "u.stat.lightest", tappable: lightestDate != nil)
            }
            .buttonStyle(.plain)
            .disabled(lightestDate == nil)
            if showGiven { stat(UnrotFormat.short(minutes: stats.givenBack), "u.stat.given") }
        }
        .padding(.vertical, 6)
        .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private func stat(_ value: String, _ label: LocalizedStringKey, tappable: Bool = false) -> some View {
        VStack(spacing: 2) {
            Text(verbatim: value).font(.subheadline.weight(.bold))
                .foregroundStyle(tappable ? UPalette.goldLight : UPalette.ink).lineLimit(1).minimumScaleFactor(0.7)
            Text(label).font(.caption2).foregroundStyle(UPalette.dim).multilineTextAlignment(.center).lineLimit(2)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private func day(at location: CGPoint, proxy: ChartProxy, geo: GeometryProxy) -> Date? {
        let origin = geo[proxy.plotAreaFrame].origin
        guard let date: Date = proxy.value(atX: location.x - origin.x) else { return nil }
        let day = Calendar.current.startOfDay(for: date)
        return day <= Calendar.current.startOfDay(for: now) ? day : nil
    }

    // MARK: - How the week felt

    private var moodWeek: some View {
        let entries = week.map { store.checkIns[UnrotFormat.dayKey($0)] }
        let pull = MoodWeek.topPull(entries.compactMap { $0?.pull })
        return ProgressCardBox {
            ULabel("u.mood.weekTitle")
            HStack(spacing: 6) {
                ForEach(Array(zip(week, entries)), id: \.0) { date, entry in
                    Button { openDay = DayRef(date: date) } label: {
                    VStack(spacing: 6) {
                        Group {
                            if let entry {
                                Image(UnrotCheckInSheet.moods[max(0, min(4, entry.mood))].0).resizable().scaledToFit().padding(5)
                            } else {
                                Circle().strokeBorder(UPalette.dim.opacity(0.4), style: StrokeStyle(lineWidth: 1.2, dash: [2, 3])).padding(6)
                            }
                        }
                        .frame(width: 36, height: 36)
                        .background(entry == nil ? Color.clear : UPalette.gold.opacity(0.12), in: Circle())
                        Text(date.formatted(.dateTime.weekday(.narrow))).font(.caption2).foregroundStyle(UPalette.dim)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityElement()
                    .accessibilityLabel(Text(date.formatted(.dateTime.weekday(.wide))))
                    .accessibilityAddTraits(.isButton)
                    .accessibilityValue(entry.map { Text(UnrotCheckInSheet.moods[max(0, min(4, $0.mood))].1) } ?? Text("u.garden.none"))
                }
            }
            if store.checkedInToday == nil {
                UPillButton(title: "u.tool.checkin", action: onCheckIn)
            }
            if let pull {
                let pullName = Text(uKey("u.pull.", pull))
                Text("u.mood.topPull \(pullName)").font(.footnote).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
            } else {
                Text("u.mood.empty").font(.footnote).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: - Kept out (private)

    // MARK: - When the pull comes

    /// Pauses by hour, the busiest two hours in gold, and a reminder that
    /// lands just before them. Hidden until there are enough pauses.
    @ViewBuilder private var pullHours: some View {
        let buckets = PullHours.buckets(store.pauseTimes)
        if let peak = PullHours.peak(buckets) {
            let top = max(1, buckets.max() ?? 1)
            let slotKey = PullHours.slot(beforeHour: peak)
            let covered = remindersOn && store.answers.when.contains(slotKey)
            ProgressCardBox {
                ULabel("u.pullHours.title")
                HStack(alignment: .bottom, spacing: 3) {
                    ForEach(0..<24, id: \.self) { hour in
                        let inPeak = hour == peak || hour == (peak + 1) % 24
                        Capsule()
                            .fill(inPeak ? AnyShapeStyle(UPalette.goldFill) : AnyShapeStyle(Color.white.opacity(buckets[hour] > 0 ? 0.28 : 0.08)))
                            .frame(height: max(4, 56 * Double(buckets[hour]) / Double(top)))
                            .frame(maxWidth: .infinity)
                    }
                }
                .frame(height: 56, alignment: .bottom)
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityHidden(true)
                // Each label starts at its own hour's bar.
                GeometryReader { geo in
                    ForEach([0, 6, 12, 18], id: \.self) { hour in
                        Text(verbatim: hourLabel(hour)).font(.caption2).foregroundStyle(UPalette.dim)
                            .fixedSize()
                            .offset(x: geo.size.width * Double(hour) / 24)
                    }
                }
                .frame(height: 14)
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityHidden(true)
                let from = hourLabel(peak), to = hourLabel((peak + 2) % 24)
                Text("u.pullHours.peak \(from) \(to)").font(.subheadline).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                if let slot = ReminderPlan.slots[slotKey] {
                    let at = slotTime(slot)
                    if covered {
                        Label { Text("u.pullHours.covered \(at)") } icon: { Image("obj_bell").resizable().scaledToFit().frame(width: 20, height: 20) }
                            .font(.footnote).foregroundStyle(UPalette.leaf)
                    } else {
                        UPillButton(title: "u.pullHours.remind \(at)") { remind(before: slotKey) }
                    }
                }
            }
        }
    }

    private func hourLabel(_ hour: Int) -> String {
        let date = Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: now) ?? now
        return date.formatted(.dateTime.hour())
    }

    private func slotTime(_ slot: ReminderPlan.Slot) -> String {
        let date = Calendar.current.date(bySettingHour: slot.hour, minute: slot.minute, second: 0, of: now) ?? now
        return date.formatted(date: .omitted, time: .shortened)
    }

    /// Adds the slot to the person's times, turns reminders on (asking iOS
    /// once, from this tap) and plans the coming week.
    private func remind(before slotKey: String) {
        store.update { if !$0.when.contains(slotKey) { $0.when.append(slotKey) } }
        let when = store.answers.when
        Task {
            guard await ReminderScheduler.requestPermission() else { return }
            await MainActor.run { remindersOn = true }
            await ReminderScheduler.reschedule(on: true, when: when)
        }
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    private var keptOut: some View {
        ProgressCardBox {
            HStack(spacing: 8) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 24, height: 24).accessibilityHidden(true)
                ULabel("u.kept.title")
            }
            HStack(spacing: 10) {
                keptTile("\([UnrotShieldFacts.Pane.safari, .everyApp, .screenTime].filter { facts.on[$0] == true }.count)/3",
                         "u.kept.layers")
                keptTile("\(store.triesThisWeek(now))", "u.kept.tries")
                keptTile("\(store.seams)", "u.kept.seams")
            }
            Label { Text("u.kept.private") } icon: { Image("obj_lock").resizable().scaledToFit().frame(width: 16, height: 16) }
                .font(.caption).foregroundStyle(UPalette.dim)
        }
    }

    private func keptTile(_ value: String, _ label: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: value).font(.uDisplay(22)).foregroundStyle(UPalette.ink)
            Text(label).font(.caption2).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    private var explainer: some View {
        USheet(title: "u.explain.title") {
            Text("u.explain.gauge").foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            ULabel("u.explain.slipTitle")
            Text("u.explain.slip").foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            Text("u.info.iphone").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// The big number: counts as it animates.
private struct CountUpNumber: View, Animatable {
    var value: Double
    var animatableData: Double {
        get { value }
        set { value = newValue }
    }

    var body: some View { Text(verbatim: "\(Int(value.rounded()))") }
}

/// A prize's brass painting as the shelf shows it: whole when earned, dimmed while it is the next
/// one, a grey shape while it is still far.
struct PrizeArt: View {
    let prize: ForestPrizes.Prize
    var next = false
    var size: CGFloat

    var body: some View {
        Group {
            if prize.earned {
                Image(prize.kind.art).resizable().scaledToFit()
            } else if next {
                Image(prize.kind.art).resizable().scaledToFit().brightness(-0.22).saturation(0.6)
            } else {
                Image(prize.kind.art).renderingMode(.template).resizable().scaledToFit()
                    .foregroundStyle(Color(white: 0.3)).opacity(0.85)
            }
        }
        .frame(width: size, height: size)
    }
}

/// A prize's name: "First tree", "14 in a row", "First gold seal", "First great tree".
func prizeName(_ kind: ForestPrizes.Kind) -> Text {
    switch kind {
    case .firstTree: return Text("u.pr.firstTree")
    case .goldSeal: return Text("u.pr.firstSeal")
    case .greatTree: return Text("u.pr.firstGreat")
    default: return Text("u.pr.row \(kind.need)")
    }
}

/// Every prize the forest can earn (premium Forest, Prizes): the chosen one large in a soft light
/// (turning rays once it is earned), its name and the day it was earned or how far it still is, and
/// all nine in a 3 × 3 grid: earned ones in brass, the next one in its ring, the rest as grey shapes.
/// Only what really happened is lit (`ForestPrizes`).
struct UnrotPrizesPage: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @State private var selected: ForestPrizes.Kind?
    @State private var turning = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let forest = store.forest(now: now)
        let prizes = ForestPrizes.of(forest)
        let next = ForestPrizes.next(prizes)
        let pick = selected ?? next?.kind ?? prizes.last(where: \.earned)?.kind ?? .firstTree
        let current = prizes.first { $0.kind == pick } ?? prizes[0]
        ScrollView {
            VStack(spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    Text("u.fr4.prizes").font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                        .accessibilityAddTraits(.isHeader)
                    Spacer()
                    Text("u.fr4.countOf \(ForestPrizes.earnedCount(prizes)) \(prizes.count)")
                        .font(.system(size: 14, weight: .bold)).foregroundStyle(UPalette.gold)
                }
                .padding(.horizontal, 20).padding(.top, 4)
                hero(current, next: next?.kind == current.kind)
                VStack(spacing: 4) {
                    prizeName(current.kind).font(.uDisplay(28)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.center)
                    status(current, forest: forest, next: next?.kind == current.kind)
                }
                .padding(.horizontal, 24)
                .accessibilityElement(children: .combine)
                grid(prizes, current: current.kind, next: next?.kind)
                    .padding(.horizontal, 16).padding(.top, 22)
            }
            .padding(.bottom, 120)
        }
        .scrollIndicators(.hidden)
        .background {
            RadialGradient(colors: [Color(red: 0.149, green: 0.114, blue: 0.059), Color(red: 0.071, green: 0.051, blue: 0.027),
                                    Color(red: 0.043, green: 0.039, blue: 0.035)],
                           center: UnitPoint(x: 0.5, y: 0.22), startRadius: 0, endRadius: 520)
                .ignoresSafeArea()
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.linear(duration: 50).repeatForever(autoreverses: false)) { turning = true }
        }
    }

    private func hero(_ prize: ForestPrizes.Prize, next: Bool) -> some View {
        ZStack {
            if prize.earned {
                Rays().fill(RadialGradient(colors: [Color(red: 1, green: 0.871, blue: 0.588).opacity(0.13), .clear],
                                           center: .center, startRadius: 30, endRadius: 150))
                    .frame(width: 300, height: 300)
                    .rotationEffect(.degrees(turning ? 360 : 0))
                Circle().fill(RadialGradient(colors: [Color(red: 1, green: 0.871, blue: 0.588).opacity(0.35), .clear],
                                             center: .center, startRadius: 0, endRadius: 110))
                    .frame(width: 220, height: 220)
            }
            Ellipse().fill(RadialGradient(colors: [UPalette.gold.opacity(0.30), .clear], center: .center, startRadius: 0, endRadius: 85))
                .frame(width: 170, height: 26)
                .offset(y: 102)
            PrizeArt(prize: prize, next: next, size: 180)
                .shadow(color: .black.opacity(prize.earned ? 0.55 : 0), radius: 13, y: 16)
                .modifier(ForestBob(lift: 6, duration: 1.6, still: reduceMotion || !prize.earned))
                .id(prize.kind)
                .transition(.asymmetric(insertion: .scale(scale: 0.85).combined(with: .opacity), removal: .opacity))
        }
        .frame(height: 250)
        .frame(maxWidth: .infinity)
        .clipped()
        .accessibilityHidden(true)
    }

    @ViewBuilder private func status(_ prize: ForestPrizes.Prize, forest: TreeRuns.Forest, next: Bool) -> some View {
        Group {
            if let day = prize.earnedDay {
                let when = TreeRuns.date(ofDay: day).formatted(.dateTime.day().month(.abbreviated))
                Text("u.fr4.earnedOn \(when)").foregroundStyle(UPalette.gold)
            } else if prize.kind.isStreak || prize.kind == .greatTree {
                let left = prize.kind == .greatTree ? forest.daysToGreat : prize.toGo
                Group {
                    if left == 1 { Text("u.fr4.toGoOne") } else { Text("u.fr4.toGo \(left)") }
                }
                .foregroundStyle(next ? Color(red: 0.945, green: 0.843, blue: 0.612) : Color(red: 0.553, green: 0.529, blue: 0.49))
            } else {
                Text("u.fr4.notYet").foregroundStyle(Color(red: 0.553, green: 0.529, blue: 0.49))
            }
        }
        .font(.system(size: 14, weight: .bold))
    }

    private func grid(_ prizes: [ForestPrizes.Prize], current: ForestPrizes.Kind, next: ForestPrizes.Kind?) -> some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 3), spacing: 4) {
            ForEach(prizes) { prize in
                let on = prize.kind == current
                Button {
                    UISelectionFeedbackGenerator().selectionChanged()
                    withAnimation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.62)) { selected = prize.kind }
                } label: {
                    VStack(spacing: 4) {
                        ZStack {
                            if prize.kind == next {
                                Circle().stroke(Color.white.opacity(0.08), lineWidth: 2.5)
                                Circle().trim(from: 0, to: prize.part)
                                    .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                                    .rotationEffect(.degrees(-90))
                            }
                            if prize.earned {
                                Ellipse().fill(RadialGradient(colors: [UPalette.gold.opacity(0.35), .clear], center: .center, startRadius: 0, endRadius: 28))
                                    .frame(width: 52, height: 12)
                                    .offset(y: 30)
                            }
                            PrizeArt(prize: prize, next: prize.kind == next, size: 56)
                                .shadow(color: .black.opacity(prize.earned ? 0.55 : 0), radius: 5, y: 6)
                        }
                        .frame(width: 76, height: 76)
                        prizeName(prize.kind).font(.system(size: 12, weight: .medium))
                            .foregroundStyle(prize.earned ? Color(red: 0.929, green: 0.886, blue: 0.8) : Color(red: 0.553, green: 0.529, blue: 0.49))
                            .lineLimit(1).minimumScaleFactor(0.75)
                    }
                    .padding(.top, 8).padding(.bottom, 10).padding(.horizontal, 2)
                    .frame(maxWidth: .infinity)
                    .background(on ? UPalette.gold.opacity(0.10) : .clear, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .overlay {
                        if on { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(0.6), lineWidth: 1.5) }
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? .isSelected : [])
                .accessibilityValue(prize.earned ? Text("u.pr.earned") : Text("u.fr4.notYet"))
            }
        }
        .padding(10)
        .progressLit(corner: 26)
    }
}

/// Thin rays from the middle, for an earned prize's light.
private struct Rays: Shape {
    var count = 24

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let c = CGPoint(x: rect.midX, y: rect.midY), r = min(rect.width, rect.height) / 2
        let width = Double.pi * 2 / Double(count) / 3
        for i in 0..<count {
            let a = Double(i) / Double(count) * Double.pi * 2
            path.move(to: c)
            path.addArc(center: c, radius: r, startAngle: .radians(a), endAngle: .radians(a + width), clockwise: false)
            path.closeSubpath()
        }
        return path
    }
}

/// A prize earned since the last look, once (premium Forest, Milestone): the prize dark inside a
/// ring; holding fills the ring and lights it a little; then a burst of light, the prize in brass,
/// its name and "Keep growing". VoiceOver opens it with one action; Reduce Motion drops the burst.
struct UnrotPrizeReveal: View {
    let prize: ForestPrizes.Prize
    var startDone = false
    let onClose: () -> Void
    @State private var hold: Double = 0
    @State private var holding = false
    @State private var done = false
    @State private var burst = false
    @State private var turning = false
    @State private var finish: DispatchWorkItem?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private static let holdSeconds = 1.15

    var body: some View {
        ZStack {
            RadialGradient(colors: [Color(red: 0.169, green: 0.129, blue: 0.067), Color(red: 0.078, green: 0.055, blue: 0.027),
                                    Color(red: 0.043, green: 0.039, blue: 0.035)],
                           center: UnitPoint(x: 0.5, y: 0.34), startRadius: 0, endRadius: 560)
                .ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Button(action: onClose) {
                        Image(systemName: "xmark").font(.system(size: 17, weight: .semibold)).foregroundStyle(UPalette.dim)
                            .frame(width: 44, height: 44).contentShape(Rectangle())
                    }
                    .accessibilityLabel(Text("u.close"))
                    Spacer()
                }
                .padding(.horizontal, 12).padding(.top, 6)
                Spacer(minLength: 24)
                medal
                words.frame(height: 120, alignment: .top).padding(.top, 34)
                Spacer(minLength: 12)
                UGoldButton(title: "u.fr4.keepGrowing", wide: true, action: onClose)
                    .opacity(done ? 1 : 0)
                    .allowsHitTesting(done)
                    .accessibilityHidden(!done)
                    .padding(.horizontal, 24).padding(.bottom, 28)
            }
        }
        .preferredColorScheme(.dark)
        .onAppear { if startDone { complete() } }
        .onDisappear { finish?.cancel() }
    }

    private var medal: some View {
        ZStack {
            if done {
                Rays(count: 36).fill(RadialGradient(colors: [Color(red: 1, green: 0.871, blue: 0.588).opacity(0.16), .clear],
                                                    center: .center, startRadius: 40, endRadius: 220))
                    .frame(width: 440, height: 440)
                    .rotationEffect(.degrees(turning ? 360 : 0))
                Circle().fill(RadialGradient(colors: [Color(red: 1, green: 0.878, blue: 0.627).opacity(0.55), Color(red: 1, green: 0.784, blue: 0.431).opacity(0.18), .clear],
                                             center: .center, startRadius: 0, endRadius: 190))
                    .frame(width: 380, height: 380)
                    .scaleEffect(burst || reduceMotion ? 1 : 0.3)
                    .opacity(burst || reduceMotion ? 0.7 : 0)
                ForEach(0..<12, id: \.self) { i in
                    let a = Double(i) / 12 * Double.pi * 2 + 0.3, d = 120 + Double(i % 3) * 30
                    Circle().fill(Color(red: 1, green: 0.89, blue: 0.651))
                        .frame(width: CGFloat(4 + (i % 2) * 2), height: CGFloat(4 + (i % 2) * 2))
                        .shadow(color: Color(red: 1, green: 0.839, blue: 0.51).opacity(0.8), radius: 5)
                        .offset(x: burst ? cos(a) * d : 0, y: burst ? sin(a) * d : 0)
                        .scaleEffect(burst ? 0.3 : 1)
                        .opacity(burst || reduceMotion ? 0 : 1)
                }
            }
            Circle().stroke(Color.white.opacity(0.07), lineWidth: 3)
                .frame(width: 240, height: 240)
            Circle().trim(from: 0, to: done ? 1 : hold)
                .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .shadow(color: UPalette.gold.opacity(0.8), radius: 6)
                .frame(width: 240, height: 240)
            Image(prize.kind.art).resizable().scaledToFit()
                .frame(width: 184, height: 184)
                .saturation(done ? 1 : 0)
                .colorMultiply(done ? .white : Color(white: 0.16 + hold * 0.3))
                .scaleEffect(done ? 1 : 1 - hold * 0.06)
                .shadow(color: .black.opacity(done ? 0.6 : 0), radius: 15, y: 18)
                .modifier(ForestBob(lift: 8, duration: 1.8, still: reduceMotion || !done))
        }
        .frame(width: 260, height: 260)
        .contentShape(Circle())
        .gesture(DragGesture(minimumDistance: 0)
            .onChanged { _ in press() }
            .onEnded { _ in release() })
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(done ? prizeName(prize.kind) : Text("u.fr4.hold"))
        .accessibilityAddTraits(done ? [] : .isButton)
        .accessibilityAction { complete() }
    }

    @ViewBuilder private var words: some View {
        if done {
            prizeName(prize.kind).font(.uDisplay(36)).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
                .transition(.opacity.combined(with: .move(edge: .bottom)))
                .accessibilityAddTraits(.isHeader)
        } else {
            VStack(spacing: 14) {
                ZStack {
                    Circle().strokeBorder(UPalette.gold, lineWidth: 1.5).frame(width: 14, height: 14)
                        .modifier(ForestBreathe(still: reduceMotion, low: 0, high: 0.7))
                    Circle().fill(UPalette.gold).frame(width: 6, height: 6)
                }
                Text("u.fr4.hold").font(.uDisplay(26, weight: .medium)).foregroundStyle(Color(red: 0.929, green: 0.886, blue: 0.8))
            }
            .accessibilityHidden(true)
        }
    }

    private func press() {
        guard !done, !holding else { return }
        holding = true
        UIImpactFeedbackGenerator(style: .soft).impactOccurred()
        let left = Self.holdSeconds * (1 - hold)
        withAnimation(.linear(duration: left)) { hold = 1 }
        let work = DispatchWorkItem { complete() }
        finish = work
        DispatchQueue.main.asyncAfter(deadline: .now() + left, execute: work)
    }

    private func release() {
        guard !done else { return }
        holding = false
        finish?.cancel()
        withAnimation(.easeOut(duration: 0.35)) { hold = 0 }
    }

    private func complete() {
        guard !done else { return }
        finish?.cancel()
        holding = false
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        withAnimation(reduceMotion ? .easeInOut(duration: 0.4) : .spring(response: 0.55, dampingFraction: 0.6)) {
            done = true
            hold = 1
        }
        guard !reduceMotion else { return }
        withAnimation(.easeOut(duration: 1.3)) { burst = true }
        withAnimation(.linear(duration: 40).repeatForever(autoreverses: false)) { turning = true }
    }
}

/// VoiceOver's audio graph for the feed chart.
struct FeedChartDescriptor: AXChartDescriptorRepresentable {
    let points: [(date: Date, minutes: Int?)]

    func makeChartDescriptor() -> AXChartDescriptor {
        let measured = points.compactMap { p in p.minutes.map { (p.date, $0) } }
        let x = AXCategoricalDataAxisDescriptor(title: lang("Day", de: "Tag"),
            categoryOrder: measured.map { $0.0.formatted(.dateTime.weekday(.abbreviated).day()) })
        let y = AXNumericDataAxisDescriptor(title: lang("Minutes", de: "Minuten"), range: 0...Double(max(60, measured.map(\.1).max() ?? 0)),
                                            gridlinePositions: []) { lang("\(Int($0)) min", de: "\(Int($0)) Min.") }
        let series = AXDataSeriesDescriptor(name: lang("Feed time", de: "Feed-Zeit"), isContinuous: false,
            dataPoints: measured.map { .init(x: $0.0.formatted(.dateTime.weekday(.abbreviated).day()), y: Double($0.1)) })
        return AXChartDescriptor(title: lang("Feed time", de: "Feed-Zeit"), summary: nil, xAxis: x, yAxis: y, additionalAxes: [], series: [series])
    }
}

