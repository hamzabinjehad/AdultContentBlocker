import SwiftUI

/// Unrot's Today, as Android draws it (design/unrot-premium-2026-11-26-core, built 2026-11-27):
/// the date and a small shield ring, the clean count above the jar, the jar on its ledge with
/// the stage on a plaque and growth along the ledge, what the next stage takes, setup while a
/// pane is open, the four tools on a shelf, then the return line, adult content and Today's
/// three. Help now sits under the thumb (UnrotRootView draws it over the tab bar), and the
/// first screen is sized so nothing is under it.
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

    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.uTones) private var t
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var tourStep: TourSpot?
    /// A watering moment shown once under the jar, and its light.
    @State private var moment: UnrotStore.WaterMoment?
    @State private var burst = false
    @State private var confirmNotClean = false

    private var glass: GlassState { store.glass(now: now) }
    private var cracked: Bool { glass.look == .cracked }
    private var night: Bool { shield.quietNow && glass.look != .cracked && glass.look != .broken }
    private var usedToday: Int? { store.feed[store.today(now)] }
    /// The tree under the glass and the forest (TreeRuns): its day, its stage, what is safe.
    private var forest: TreeRuns.Forest { store.forest(now: now) }
    private var stage: Int { forest.stage }
    private var stageName: Text { Text(LocalizedStringKey(TreeRuns.stageKeys[stage])) }
    private let amber = Color(red: 0.949, green: 0.651, blue: 0.353)
    /// A protection pane is still open: the setup card shows, and the jar makes room for it.
    private var setupLeft: Bool { shield.checked && shield.nextOpen != nil && !cracked }
    /// Help now, Had a hard moment and the tab bar, from the bottom of the safe area.
    static let bottomChrome: CGFloat = 186

    var body: some View {
        GeometryReader { geo in
        ScrollViewReader { scroller in
        ScrollView {
            VStack(spacing: 0) {
                header
                room(jar: jarSize(geo.size))
                growLine.tourSpot(.next)
                if !cracked && store.eveningDue(now: now) { eveningCard.padding(.top, 4) }
                if !cracked && !forest.trees.isEmpty { forestRow }
                if setupLeft { setupCard.padding(.top, 4) }
                tools.padding(.top, 16).tourSpot(.tools)
                if firstLeafDue { firstLeafCard.padding(.top, 12) }
                if store.focusActive { focusLine.padding(.top, 12) }
                returnLine
                adultRow.padding(.top, 12)
                if let recap = store.pendingRecap(now: now) { recapCard(recap).padding(.top, 10) }
                todaysThree
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 200)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .scrollDisabled(tourStep != nil)
        .overlayPreferenceValue(TourAnchors.self) { anchors in
            if let step = tourStep {
                GeometryReader { geo in
                    TourOverlay(spot: step, rect: anchors[step.rawValue].map { geo[$0] },
                                onNext: { advanceTour(scroller) }, onSkip: endTour)
                }
            }
        }
        .onAppear {
            checkMoment()
            if !store.tourSeen && tourStep == nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { withAnimation { tourStep = .sprout } }
            }
        }
        .onChange(of: store.water) { _ in checkMoment() }
        .onChange(of: store.tourSeen) { seen in
            if !seen && tourStep == nil {
                scroller.scrollTo("tour-0", anchor: .top)
                withAnimation { tourStep = .sprout }
            }
        }
        }
        }
    }

    /// Shows a watering moment once: a tree planted out, or an act that added water.
    private func checkMoment() {
        // A tree planted alive has its own full screen (UnrotTreeMomentView); here only acts.
        guard store.onboarded, let next = store.waterMomentToShow(now: now), next != .planted else { return }
        withAnimation(.easeOut(duration: 0.3)) { moment = next }
        guard !reduceMotion else { return }
        burst = false
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.05) {
            withAnimation(.easeOut(duration: 1.6)) { burst = true }
        }
    }

    private func advanceTour(_ scroller: ScrollViewProxy) {
        guard let step = tourStep, let next = TourSpot(rawValue: step.rawValue + 1) else { return endTour() }
        withAnimation(.easeInOut(duration: 0.35)) {
            scroller.scrollTo("tour-\(next.rawValue)", anchor: .center)
            tourStep = next
        }
    }

    private func endTour() {
        withAnimation { tourStep = nil }
        store.markTourSeen()
    }

    // MARK: - Header

    /// The date, and the shield as a small ring of its panes.
    private var header: some View {
        HStack(alignment: .center, spacing: 8) {
            Text(verbatim: now.formatted(.dateTime.weekday(.wide).day().month(.wide)))
                .font(.system(size: 14, weight: .medium)).foregroundStyle(t.mut).lineLimit(1)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            Button(action: onShield) {
                PaneRing(closed: shield.countedClosed,
                         next: shield.nextOpen.flatMap { UnrotShieldFacts.counted.firstIndex(of: $0) },
                         checked: shield.checked, size: 44, line: 3.5) {
                    Image("obj_shield").resizable().scaledToFit().frame(width: 24, height: 24)
                }
                .frame(width: 48, height: 48)
                .contentShape(Circle())
            }
            .buttonStyle(UPressStyle())
            .accessibilityLabel(shield.checked ? Text("u.td.shieldA11y \(shield.closedCount) \(UnrotShieldFacts.counted.count)")
                                               : Text("u.chip.checking"))
            .accessibilityHint(Text("u.shield.open"))
        }
        .frame(height: 52)
        .padding(.top, 4)
        .zIndex(1)
    }

    // MARK: - The room: count, jar, ledge, plaque

    /// How large the jar can be so the first screen ends above Help now.
    private func jarSize(_ size: CGSize) -> CGFloat {
        // header, count, grow line (or the taller "Nothing is lost" card while cracked), tools, help
        let fixed: CGFloat = 56 + 116 + (cracked ? 96 : 34) + 108 + Self.bottomChrome + (setupLeft ? 76 : 0)
        let fit = (size.height - fixed) / 0.775
        let wide = min(size.width, sizeClass == .regular ? 560 : size.width) * 1.04
        return max(190, min(fit, wide, 430))
    }

    private func room(jar: CGFloat) -> some View {
        let jarTop = 78 - jar * 0.11
        let ledgeY = jarTop + jar * 0.885
        return ZStack(alignment: .top) {
            Ledge(night: night)
                .frame(height: 90)
                .padding(.horizontal, -18)
                .offset(y: ledgeY)
                .allowsHitTesting(false)
            Button {
                if cracked { onTool(.breathe) } else { onInfo() }
            } label: {
                LiveGlass(art: TreeRuns.jarArt(stage: stage, look: glass.look, night: night), still: cracked, night: night)
                    .frame(width: jar, height: jar)
                    .overlay { if moment != nil && !reduceMotion { waterBurst(jar) } }
            }
            .buttonStyle(.plain)
            .tourSpot(.sprout)
            .offset(y: jarTop)
            .accessibilityHint(cracked ? Text("u.td.help.seal") : Text("u.water.open"))
            count.allowsHitTesting(false).tourSpot(.number)
            if !cracked {
                LedgeLine(part: TreeRuns.part(forest.currentDay))
                    .offset(y: ledgeY - 6)
                    .allowsHitTesting(false)
            }
            plaque.offset(y: ledgeY + 12)
        }
        .frame(maxWidth: .infinity)
        .frame(height: ledgeY + 44, alignment: .top)
    }

    /// The light that rises once from the moss when water is added or a tree is planted.
    private func waterBurst(_ jar: CGFloat) -> some View {
        RadialGradient(colors: [Color(red: 1, green: 0.88, blue: 0.6).opacity(0.55), .clear],
                       center: UnitPoint(x: 0.5, y: 0.62), startRadius: 0, endRadius: jar * 0.45)
            .scaleEffect(burst ? 1.35 : 0.55)
            .opacity(burst ? 0 : 1)
            .blendMode(.screen)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }

    private var plaque: some View {
        Group {
            if cracked { Text("u.td.stage.cracked \(clock(store.crackedAt))") }
            else if night { Text("u.td.stage.resting") }
            else if glass.look == .gold { Text("u.td.stage.gold \(store.day(now))") }
            else if glass.look == .broken { Text("u.td.stage.broken") }
            else { stageName }
        }
        .font(.uDisplay(12.5)).tracking(0.6).lineLimit(1)
        .foregroundStyle(night ? Color(red: 0.063, green: 0.094, blue: 0.18) : Color(red: 0.165, green: 0.118, blue: 0.031))
        .padding(.horizontal, 14).padding(.vertical, 3)
        .background(LinearGradient(colors: cracked ? [Color(red: 1, green: 0.851, blue: 0.741), Color(red: 0.725, green: 0.435, blue: 0.259)]
                                   : night ? [Color(red: 0.835, green: 0.871, blue: 0.961), Color(red: 0.427, green: 0.502, blue: 0.702)]
                                   : [Color(red: 0.953, green: 0.863, blue: 0.651), Color(red: 0.647, green: 0.498, blue: 0.243)],
                                   startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 4, style: .continuous))
        .shadow(color: .black.opacity(0.5), radius: 0, y: 2)
    }

    /// "3d 14h 22m" of clean time, or while cracked the minutes left to seal it.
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
            let f = forest
            VStack(spacing: 2) {
                Group {
                    if f.currentDay <= 0 { Text("u.tree.newSeed") } else { Text("u.tree.day \(f.currentDay)") }
                }
                .font(.uDisplay(54, weight: .light)).foregroundStyle(t.ink)
                .lineLimit(1).minimumScaleFactor(0.6)
                Group {
                    if f.currentDay <= 0 { Text("u.tree.firstDayTomorrow") }
                    else if f.daysToSafe == 0 { Text("u.tree.ofThisLast") }
                    else if f.daysToSafe == 1 { Text("u.tree.ofThisOne") }
                    else { Text("u.tree.ofThis \(f.daysToSafe)") }
                }
                .font(.subheadline).foregroundStyle(t.mut)
            }
            .accessibilityElement(children: .combine)
        }
    }

    private func unit(_ key: LocalizedStringKey) -> Text {
        Text(key).font(.system(size: 19, weight: .medium)).foregroundColor(t.mut)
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

    /// The first day: set up today and nothing has got through since.
    private var firstDay: Bool { firstDay(at: now) }
    private func firstDay(at date: Date) -> Bool {
        guard let started = store.startedAt else { return false }
        return store.day(date) == 1 && cleanSince(date) == min(date, started)
    }

    /// "Saturday" within the last week, "12 Nov" before that.
    private func sinceWords(_ date: Date, now: Date) -> String {
        let days = Calendar.current.dateComponents([.day], from: Calendar.current.startOfDay(for: date),
                                                   to: Calendar.current.startOfDay(for: now)).day ?? 0
        return days <= 6 ? date.formatted(.dateTime.weekday(.wide)) : date.formatted(.dateTime.day().month(.abbreviated))
    }

    private func clock(_ at: TimeInterval) -> String {
        at > 0 ? Date(timeIntervalSince1970: at).formatted(date: .omitted, time: .shortened) : ""
    }

    // MARK: - Next stage

    /// "5 m more to Sprout", or while cracked: nothing is lost.
    @ViewBuilder private var growLine: some View {
        if cracked {
            Button { onTool(.breathe) } label: {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("u.td.nothingLost").font(.system(size: 15, weight: .bold)).foregroundStyle(t.ink)
                        Group {
                            if cleanDays > 0 { Text("u.td.sealBody \(cleanDays)") } else { Text("u.td.sealBodyNew") }
                        }
                        .font(.system(size: 12.5)).foregroundStyle(t.mut)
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
        } else if let moment {
            // Once: what just watered the plant, or the tree planted out.
            Button { onInfo() } label: {
                Group {
                    switch moment {
                    case .walked: Text("u.water.walked")
                    case .breath: Text("u.water.breath")
                    case .planted: Text("u.water.planted")
                    }
                }
                .font(.system(size: 13, weight: .semibold)).foregroundStyle(t.ink)
                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.85)
                .frame(maxWidth: .infinity, minHeight: 30)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(.bottom, 4)
            .transition(.opacity)
        } else {
            Button(action: onProgress) {
                Group {
                    let f = forest
                    let full = Int((store.fullnessToday(now: now) * 100).rounded())
                    if let next = TreeRuns.nextStageDay(max(1, f.currentDay)) {
                        let nextName = Text(LocalizedStringKey(TreeRuns.stageKeys[min(f.stage + 1, TreeRuns.lastStage)]))
                        let ring = store.ringToday(now: now) ? Text(verbatim: " · ") + Text("u.ring.today").foregroundColor(t.gold) : Text(verbatim: "")
                        Text("u.tree.nextOn \(nextName) \(next)") + Text(verbatim: " · ") + Text("u.tree.fullToday \(full)") + ring
                    } else {
                        Text("u.tree.plantedTomorrow")
                    }
                }
                .font(.system(size: 13)).foregroundStyle(t.mut).lineLimit(1).minimumScaleFactor(0.75)
                .frame(maxWidth: .infinity, minHeight: 30)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(.bottom, 4)
        }
    }

    /// Day 1, before the first breath: one small thing to do, with the app's best tool.
    private var firstLeafDue: Bool {
        let f = forest
        return !cracked && f.trees.isEmpty && f.currentDay == 1 && f.cleanDays == 1 && store.breathsToday(now) == 0
    }

    private var firstLeafCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("u.leaf.eyebrow").font(.system(size: 11, weight: .bold)).tracking(1.2).textCase(.uppercase).foregroundStyle(t.gold)
            Text("u.leaf.title").font(.uDisplay(19, weight: .regular)).foregroundStyle(t.ink)
            Text("u.leaf.body").font(.system(size: 12.5)).foregroundStyle(t.mut).fixedSize(horizontal: false, vertical: true)
            Button { onTool(.breathe) } label: {
                Text("u.tool.breathe").font(.system(size: 15, weight: .bold)).foregroundStyle(t.ink)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .background(UPalette.toolFill, in: Capsule())
                    .overlay { Capsule().strokeBorder(t.gold.opacity(0.5), lineWidth: 1) }
            }
            .buttonStyle(UPressStyle())
            .padding(.top, 4)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(t.gold.opacity(0.3), lineWidth: 1) }
    }

    /// The optional evening question. No answer counts as yes; "Not today" asks once more first.
    private var eveningCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Image("obj_moon").resizable().scaledToFit().frame(width: 30, height: 30).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    Text("u.evening.title").font(.uDisplay(18, weight: .regular)).foregroundStyle(t.ink)
                    Text("u.evening.sub").font(.system(size: 12)).foregroundStyle(t.mut)
                }
            }
            HStack(spacing: 8) {
                Button { store.answerEvening(now: now) } label: {
                    Text("u.evening.yes").font(.system(size: 14.5, weight: .bold)).foregroundStyle(t.ink)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(UPalette.toolFill, in: Capsule())
                        .overlay { Capsule().strokeBorder(t.gold.opacity(0.5), lineWidth: 1) }
                }
                .buttonStyle(UPressStyle())
                Button { confirmNotClean = true } label: {
                    Text("u.evening.no").font(.system(size: 14.5, weight: .semibold)).foregroundStyle(t.mut)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(UPalette.toolFill, in: Capsule())
                }
                .buttonStyle(UPressStyle())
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

    /// What is already safe, and every clean day so far. Opens the forest.
    private var forestRow: some View {
        let f = forest
        return Button(action: onProgress) {
            HStack(spacing: 12) {
                Image(f.safeTrees > 0 ? "tree_oak" : "tree_dry").resizable().scaledToFit().frame(width: 38, height: 38)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Group {
                        if f.safeTrees == 0 { Text("u.forest.rowNone") }
                        else if f.safeTrees == 1 { Text("u.forest.rowOne") }
                        else { Text("u.forest.row \(f.safeTrees)") }
                    }
                    .font(.uDisplay(16, weight: .regular)).foregroundStyle(t.ink)
                    Text("u.forest.rowDays \(f.cleanDays)").font(.system(size: 12)).foregroundStyle(t.mut)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .padding(.top, 4)
    }

    private var cleanDays: Int {
        max(0, Calendar.current.dateComponents([.day], from: cleanSince(now), to: now).day ?? 0)
    }

    // MARK: - Setup, while a pane is open

    private var setupCard: some View {
        let total = UnrotShieldFacts.counted.count
        let done = shield.closedCount
        let risk = !shield.sitesClosed
        return Button(action: onShield) {
            HStack(spacing: 12) {
                ZStack {
                    Circle().stroke(Color.white.opacity(0.10), lineWidth: 4)
                    Circle().trim(from: 0, to: CGFloat(done) / CGFloat(max(1, total)))
                        .stroke(t.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Text(verbatim: "\(done)/\(total)").font(.system(size: 12, weight: .bold)).foregroundStyle(t.ink)
                }
                .frame(width: 42, height: 42)
                VStack(alignment: .leading, spacing: 1) {
                    Text(risk ? "u.td.setupRisk" : "u.td.setup").font(.system(size: 15.5, weight: .semibold))
                        .foregroundStyle(risk ? Color(red: 1, green: 0.824, blue: 0.659) : t.ink).lineLimit(1).minimumScaleFactor(0.8)
                    Group {
                        if risk { Text("u.td.setupRiskBody") }
                        else if let next = shield.nextOpen { let name = Text(uKey("u.pane.", next.rawValue)); Text("u.td.setupNext \(name)") }
                    }
                    .font(.system(size: 12.5)).foregroundStyle(t.mut).lineLimit(1)
                }
                Spacer(minLength: 6)
                Text(risk ? "u.td.setupRiskGo" : "u.td.setupGo").font(.system(size: 14, weight: .bold)).foregroundStyle(t.gold)
                    .padding(.horizontal, 15).padding(.vertical, 9)
                    .background(LinearGradient(colors: [Color.white.opacity(0.14), Color.white.opacity(0.07)], startPoint: .top, endPoint: .bottom),
                                in: Capsule())
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                if risk { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(amber.opacity(0.55), lineWidth: 1) }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - Four tools on a brass shelf

    private var tools: some View {
        HStack(spacing: 0) {
            shelfTool("obj_pause", "u.tool.breathe") { onTool(.breathe) }.tourSpot(.breathe)
            shelfTool("obj_target", "u.tool.focus", lit: store.focusActive) { onTool(.focus) }
            shelfTool("obj_notebook", "u.td.notes") { onTool(.notes) }
            shelfTool("obj_dial", "u.tool.more") { onTool(.rules) }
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
                Text(title).font(.system(size: 13, weight: .semibold)).foregroundStyle(lit ? t.gold : t.ink).lineLimit(1)
                    .padding(.top, 17).padding(.bottom, 4)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - One line worth coming back for

    @ViewBuilder private var returnLine: some View {
        if !cracked {
            if firstDay {
                slab("obj_leaf", Text("u.td.tonight"), Text("u.td.tonightBody"), action: onProgress).padding(.top, 10)
            } else if let gain = store.yesterdayGain(now), gain >= 1 {
                slab("obj_hourglass", Text("u.td.backYesterday \(UnrotFormat.short(minutes: gain))"), nil, action: onProgress).padding(.top, 10)
            }
        }
    }

    private func slab(_ art: String, _ title: Text, _ body: Text?, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 13) {
                Image(art).resizable().scaledToFit().frame(width: 38, height: 38).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    title.font(.system(size: 15.5, weight: .semibold)).foregroundStyle(t.ink).lineLimit(2)
                    if let body { body.font(.system(size: 13)).foregroundStyle(t.mut).lineLimit(2) }
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
            }
            .padding(.horizontal, 16).padding(.vertical, 14)
            .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
    }

    // MARK: - Adult content, one line

    private var adultRow: some View {
        let total = UnrotShieldFacts.counted.count
        let open = total - shield.closedCount
        let warn = cracked || (shield.checked && open > 0)
        return Button { cracked ? onTool(.breathe) : onShield() } label: {
            HStack(spacing: 12) {
                UObjectWell(art: "obj_shield", size: 36, inset: 4, corner: 10)
                VStack(alignment: .leading, spacing: 1) {
                    Group {
                        if cracked { Text("u.td.adult.cracked \(clock(store.crackedAt))") }
                        else if !shield.checked { Text("u.shield.checking") }
                        else if open == 0 { Text("u.td.adult.closed") }
                        // the same words as Shield while no filter covers every browser
                        else if !shield.sitesClosed { Text("u.sh.openSites") }
                        else { Text("u.td.adult.open \(open)") }
                    }
                    .font(.system(size: 16, weight: .semibold)).foregroundStyle(t.ink).lineLimit(1)
                    Group {
                        if cracked { Text("u.td.adult.crackedBody") }
                        else if !shield.checked { Text("u.shield.checkingSub") }
                        else if open == 0 { Text("u.td.adult.closedBody \(total) \(total)") }
                        else { Text("u.td.adult.openBody") }
                    }
                    .font(.system(size: 13)).foregroundStyle(t.mut).lineLimit(1)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
            }
            .padding(.horizontal, 14).padding(.vertical, 13)
            .background(t.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay {
                if warn {
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .strokeBorder(LinearGradient(colors: [amber.opacity(0.7), amber.opacity(0.2)], startPoint: .top, endPoint: .bottom), lineWidth: 1)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }

    // MARK: - Today's three, as three rings

    private var todaysThree: some View {
        let items = TodaysThree.items(checkedIn: store.checkedInToday != nil,
                                      pauses: store.breathsToday(now) + (PauseStore.todayCount(now: now) ?? 0) > 0 ? 1 : 0,
                                      usedToday: usedToday, beforeMinutes: store.answers.beforeMinutes)
        let before = store.answers.beforeMinutes
        let done = items.filter(\.done).count
        // On the first day, with none done yet, one ring is lit and the other two wait.
        let lead = firstDay && done == 0
        return VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text("u.three.title").font(.uDisplay(19)).foregroundStyle(t.ink).accessibilityAddTraits(.isHeader)
                Spacer()
                Group { if lead { Text("u.td.threeLead") } else { Text("u.td.threeCount \(done)") } }
                    .font(.system(size: 13)).foregroundStyle(t.mut)
            }
            .padding(.top, 22).padding(.bottom, 8)
            HStack(alignment: .top, spacing: 0) {
                threeRing("obj_tick", done: items[0].done, lead: lead,
                          label: items[0].done ? Text("u.td.three.checked") : Text("u.three.checkin")) { onTool(.checkIn) }
                threeRing("obj_pause", done: items[1].done, wait: lead, label: Text("u.td.three.pause")) { onTool(.breathe) }
                threeRing("obj_hourglass", done: items[2].done, wait: lead,
                          label: before > 0 && usedToday != nil
                            ? Text("u.td.three.underSub \(UnrotFormat.short(minutes: usedToday ?? 0)) \(UnrotFormat.short(minutes: before))")
                            : Text("u.td.three.under")) { onProgress() }
            }
            .padding(.horizontal, 6).padding(.vertical, 16)
            .background(t.card, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
        }
    }

    private func threeRing(_ art: String, done: Bool, lead: Bool = false, wait: Bool = false, label: Text,
                           action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 8) {
                ZStack {
                    if lead { Circle().fill(RadialGradient(colors: [t.gold.opacity(0.22), .clear], center: .center, startRadius: 0, endRadius: 46)) }
                    Circle().stroke(lead ? t.gold.opacity(0.75) : Color.white.opacity(0.10), lineWidth: lead ? 2 : 4)
                    if done {
                        Circle().stroke(t.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    }
                    Image(art).resizable().scaledToFit().frame(width: 32, height: 32)
                        .saturation(done || lead ? 1 : 0.1).opacity(done || lead ? 1 : 0.6)
                }
                .frame(width: 58, height: 58)
                label.font(.system(size: 12.5, weight: .semibold))
                    .foregroundStyle(done || lead ? t.ink : t.mut)
                    .multilineTextAlignment(.center).lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 4)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .opacity(wait ? 0.45 : 1)
        .accessibilityValue(done ? Text("u.done") : Text(verbatim: ""))
    }

    // MARK: - Weekly recap

    /// Early in a new week: last week in one look, until opened or put away.
    private func recapCard(_ recap: WeeklyRecap) -> some View {
        HStack(spacing: 12) {
            Button(action: onRecap) {
                HStack(spacing: 12) {
                    UObjectWell(art: "obj_medal", size: 36, inset: 4, corner: 10)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.recap.card").font(.subheadline.weight(.bold)).foregroundStyle(t.ink)
                        let given = UnrotFormat.short(minutes: recap.stats.givenBack)
                        Text("u.recap.cardSub \(given)").font(.caption).foregroundStyle(t.mut)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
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
            Button { onTool(.focus) } label: {
                HStack(spacing: 10) {
                    Image("obj_target").resizable().scaledToFit().frame(width: 26, height: 26).accessibilityHidden(true)
                    Text("u.home.focusLeft \(UnrotFormat.short(minutes: left))").font(.subheadline.weight(.bold))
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

/// Growth as the ledge's own front edge: a gold line with a lit head that beats slowly.
private struct LedgeLine: View {
    let part: Double
    @Environment(\.uTones) private var t
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var beat = false

    var body: some View {
        GeometryReader { geo in
            let w = max(4, geo.size.width * min(1, max(0, part)))
            ZStack(alignment: .leading) {
                Capsule().fill(Color.white.opacity(0.12)).frame(height: 3)
                Capsule().fill(LinearGradient(colors: [t.goldBot, Color(red: 0.973, green: 0.91, blue: 0.753)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: w, height: 3)
                Circle().fill(RadialGradient(colors: [t.gold.opacity(beat ? 0.35 : 0.6), .clear], center: .center, startRadius: 0, endRadius: beat ? 13 : 8))
                    .frame(width: 26, height: 26).offset(x: w - 13)
                Circle().fill(Color(red: 0.973, green: 0.91, blue: 0.753)).frame(width: 8, height: 8).offset(x: w - 4)
            }
            .frame(height: 12)
        }
        .frame(height: 12)
        .padding(.horizontal, 4)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.4).repeatForever(autoreverses: true)) { beat = true }
        }
        .accessibilityHidden(true)
    }
}

/// The five panes of the glass as a tiny dome: closed in gold, open as an amber outline.
struct PaneDome: View {
    let closed: [Bool]
    var cracked = false
    @Environment(\.uTones) private var t

    var body: some View {
        let heights: [CGFloat] = [9, 13, 15, 13, 9]
        VStack(spacing: 1) {
            HStack(alignment: .bottom, spacing: 2) {
                ForEach(0..<5, id: \.self) { i in
                    if closed.indices.contains(i) && closed[i] {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(LinearGradient(colors: [Color(red: 1, green: 0.882, blue: 0.604), t.goldBot], startPoint: .top, endPoint: .bottom))
                            .frame(width: 4, height: heights[i])
                    } else {
                        RoundedRectangle(cornerRadius: 2)
                            .strokeBorder(Color(red: 0.949, green: 0.651, blue: 0.353), lineWidth: 1.2)
                            .frame(width: 4, height: heights[i])
                    }
                }
            }
            Rectangle().fill(Color(red: 0.553, green: 0.518, blue: 0.447)).frame(width: 28, height: 2)
        }
        .overlay {
            if cracked {
                Path { p in
                    p.move(to: CGPoint(x: 17, y: 0)); p.addLine(to: CGPoint(x: 14, y: 5))
                    p.addLine(to: CGPoint(x: 18, y: 8)); p.addLine(to: CGPoint(x: 15, y: 15))
                }
                .stroke(Color(white: 0.12), style: StrokeStyle(lineWidth: 1.6, lineJoin: .round))
            }
        }
        .frame(width: 28, height: 18)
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

/// The painted jar, melting into the page on every side: it breathes, the lamp glows
/// and gold motes rise. Still while cracked; nothing moves with Reduce Motion.
struct LiveGlass: View {
    let art: String
    var still = false
    var night = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var breathe = false

    var body: some View {
        Image(art)
            .resizable()
            .scaledToFill()
            .aspectRatio(1, contentMode: .fit)
            .scaleEffect(x: breathe ? 1.012 : 1, y: breathe ? 1.018 : 1, anchor: UnitPoint(x: 0.5, y: 0.78))
            .overlay {
                RadialGradient(colors: [Color(red: 1, green: 0.84, blue: 0.47).opacity(breathe ? 0.16 : 0.08), .clear],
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
            .animation(reduceMotion || still ? nil : .easeInOut(duration: night ? 6 : 3.5).repeatForever(autoreverses: true), value: breathe)
            .onAppear { breathe = true }
            .accessibilityLabel(Text("u.td.glassA11y"))
            .accessibilityAddTraits(.isImage)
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
