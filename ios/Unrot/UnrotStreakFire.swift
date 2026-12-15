import SwiftUI
import UIKit

/*
 * The streak fire (design/unlure-streak-2026-12-07, BUILD.md): our own cartoon fire beside the
 * day count, drawn in code from the mockup's three SVG paths (viewBox 100 x 120). Its colour
 * follows the run (StreakFire.Tier), it flickers unless Reduce Motion is on, and it turns ice blue
 * for a zalla day (one slip: only the day restarted) and grey when the streak restarted.
 *
 * Wording is plain English in Swift (`Text(verbatim:)`): Arabic is parked, and the localisation
 * check wants an Arabic twin for every localised literal.
 *
 * Screenshots (Debug builds only), with `-unrot-demo fire`:
 *   -unrot-fire page | year | day | celebrate | rest | out | comeback
 * Part two (quick look, story card, sounds, reminders, fire at night) is in UnrotStreakFireMore.swift.
 */

// MARK: - Today's pill

/// The small fire and the run beside it at the top of Today; opens the streak page.
struct FirePill: View {
    let fire: StreakFire.Read
    let action: () -> Void

    var body: some View {
        let look = FireLook.of(fire)
        Button(action: action) {
            HStack(spacing: 4) {
                FireView(look: look, size: 18, live: false)
                Text(verbatim: "\(fire.shown)")
                    .font(.system(.headline, design: .rounded).weight(.heavy))
                    .foregroundStyle(look == .tier(.unlit) ? FireLook.color(0x9A948D) : look.ink)
                    .monospacedDigit()
            }
            .padding(.leading, 8).padding(.trailing, 11).frame(minHeight: 34)
            .background(Color.white.opacity(0.07), in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: fire.run == 1 ? lang("1 day streak", de: "1 Tag in Folge") : lang("\(fire.run) day streak", de: "\(fire.run) Tage in Folge")))
        .accessibilityHint(Text(verbatim: lang("Opens your streak", de: "Öffnet deinen Streak")))
    }
}

// MARK: - Streak page

struct UnrotStreakPage: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    var startOnYear = false
    /// Screenshots: opens scrolled to the settings rows.
    var startAtSettings = false
    let onClose: () -> Void
    @State private var year = false
    @State private var tapped = false

    private var fire: StreakFire.Read { store.streakFire(now: now) }

    var body: some View {
        let f = fire
        let look = FireLook.of(f)
        ScrollViewReader { reader in
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Button(action: onClose) {
                        Image(systemName: "xmark").font(.headline).foregroundStyle(.white.opacity(0.8))
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(Text(verbatim: lang("Close", de: "Schließen")))
                    Spacer()
                    Text(verbatim: "Streak").font(.system(.headline, design: .rounded).weight(.heavy))
                    Spacer()
                    // The story card (only the number), off while the fire is not lit.
                    FireShareButton(run: f.run) {
                        Image(systemName: "square.and.arrow.up").font(.headline)
                            .foregroundStyle(f.run > 0 ? FireLook.orange : .white.opacity(0.25))
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(Text(verbatim: lang("Share", de: "Teilen")))
                }
                HStack(spacing: 14) {
                    // Tapping the fire makes it jump, with the chime.
                    FireView(look: look, size: 78)
                        .scaleEffect(tapped ? 1.14 : 1, anchor: .bottom)
                        .contentShape(Rectangle())
                        .onTapGesture {
                            UnlureFireSound.shared.play()
                            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                            withAnimation(.spring(response: 0.25, dampingFraction: 0.45)) { tapped = true }
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
                                withAnimation(.spring(response: 0.4, dampingFraction: 0.5)) { tapped = false }
                            }
                        }
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: "\(f.shown)")
                            .font(.system(size: 52, weight: .heavy, design: .rounded)).monospacedDigit()
                            .foregroundStyle(look.lit ? look.ink : FireLook.color(0x9A948D))
                        Text(verbatim: f.run == 1 ? lang("day streak", de: "Tag in Folge") : lang("day streak", de: "Tage in Folge"))
                            .font(.system(.headline, design: .rounded).weight(.heavy))
                        Text(verbatim: tierLine(f, look)).font(.footnote.weight(.semibold)).foregroundStyle(.white.opacity(0.62))
                    }
                }
                .accessibilityElement(children: .combine)
                card {
                    Picker(selection: $year) {
                        Text(verbatim: lang("Month", de: "Monat")).tag(false)
                        Text(verbatim: lang("Year", de: "Jahr")).tag(true)
                    } label: { EmptyView() }
                    .pickerStyle(.segmented)
                    if year { YearDots(fire: f) } else { MonthCalendar(fire: f) }
                }
                card {
                    let goal = StreakFire.nextCelebration(after: f.run)
                    HStack {
                        Text(verbatim: lang("Streak goal: ", de: "Streak-Ziel: ")).foregroundColor(.white.opacity(0.8))
                        + Text(verbatim: lang("\(goal) days", de: "\(goal) Tage")).bold()
                        + Text(verbatim: lang(" · \(goal - f.run) to go", de: " · noch \(goal - f.run)")).foregroundColor(.white.opacity(0.62))
                    }
                    .font(.subheadline)
                    FireBar(value: Double(f.run) / Double(max(goal, 1)))
                }
                HStack(spacing: 10) {
                    // A slip now: a zalla (only the day restarts) when ready, else the streak restarts.
                    box(look: .rest, big: f.daysToRest.map { "\($0)" } ?? "✓", small: lang("one-slip grace", de: "Schonfrist"),
                        note: f.daysToRest == nil ? lang("ready", de: "bereit") : lang("days until it’s back", de: "Tage, bis sie wieder da ist"))
                    box(look: .tier(StreakFire.tier(max(1, f.longest))), big: "\(f.longest)", small: lang("longest", de: "längster"), note: lang("\(f.total) clean days", de: "\(f.total) saubere Tage"))
                }
                Text(verbatim: lang("Fires", de: "Feuer")).font(.system(.title3, design: .rounded).weight(.heavy)).padding(.top, 6)
                FireLadder(run: f.run)
                Text(verbatim: lang("One slip restarts only that day. A second within \(StreakFire.slipWindow) days restarts the streak.", de: "Ein Ausrutscher startet nur diesen Tag neu. Ein zweiter innerhalb von \(StreakFire.slipWindow) Tagen startet den Streak neu."))
                    .font(.footnote).foregroundStyle(.white.opacity(0.55)).padding(.top, 4)
                FireSettingsRows(fire: f, dayEndHour: store.dayEndHour).padding(.top, 10).id("settings")
            }
            .padding(.horizontal, 18).padding(.bottom, 40)
        }
        .onAppear {
            year = startOnYear
            if startAtSettings { DispatchQueue.main.async { reader.scrollTo("settings", anchor: .bottom) } }
        }
        }
        .background(Color(red: 0.07, green: 0.063, blue: 0.063).ignoresSafeArea())
        .preferredColorScheme(.dark)
    }

    private func tierLine(_ f: StreakFire.Read, _ look: FireLook) -> String {
        switch look {
        case .rest: return lang("One slip: today starts over, your streak stays", de: "Ein Ausrutscher: Heute beginnt neu, dein Streak bleibt")
        case .out: return lang("A second slip: your streak starts over", de: "Ein zweiter Ausrutscher: Dein Streak beginnt neu")
        case .tier(let t):
            if t == .unlit { return lang("Your fire lights after one clean day", de: "Dein Feuer brennt nach einem sauberen Tag") }
            if let n = StreakFire.next(after: f.run) { return lang("\(t.name) · next: \(n.tier.name) in \(n.days) \(n.days == 1 ? "day" : "days")", de: "\(t.name) · als Nächstes: \(n.tier.name) in \(n.days) \(n.days == 1 ? "Tag" : "Tagen")") }
            let rings = f.rings
            return lang("\(t.name)\(rings > 1 ? " · \(rings) rings" : "") · next ring in \(StreakFire.daysToRing(f.run)) days", de: "\(t.name)\(rings > 1 ? " · \(rings) Ringe" : "") · nächster Ring in \(StreakFire.daysToRing(f.run)) Tagen")
        }
    }

    private func card<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 10) { content() }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
    }

    private func box(look: FireLook, big: String, small: String, note: String) -> some View {
        HStack(spacing: 8) {
            FireView(look: look, size: 28, live: false)
            VStack(alignment: .leading, spacing: 1) {
                Text(verbatim: big).font(.system(.title3, design: .rounded).weight(.heavy))
                Text(verbatim: small).font(.caption.weight(.semibold))
                Text(verbatim: note).font(.caption2).foregroundStyle(.white.opacity(0.55))
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .frame(maxWidth: .infinity)
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
        .accessibilityElement(children: .combine)
    }
}

struct FireBar: View {
    let value: Double
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(Color.white.opacity(0.1))
                Capsule().fill(LinearGradient(colors: [FireLook.orange, FireLook.gold], startPoint: .leading, endPoint: .trailing))
                    .frame(width: max(10, g.size.width * min(1, max(0, value))))
            }
        }
        .frame(height: 12)
        .accessibilityHidden(true)
    }
}

/// This month as a calendar: the run is one orange band, rest days blue, out days grey, today ringed.
struct MonthCalendar: View {
    let fire: StreakFire.Read
    private let cal = Calendar.current

    var body: some View {
        let todayDate = TreeRuns.date(ofDay: fire.today)
        let comps = cal.dateComponents([.year, .month], from: todayDate)
        let first = cal.date(from: comps) ?? todayDate
        let firstDay = TreeRuns.dayNumber(first)
        let count = cal.range(of: .day, in: .month, for: first)?.count ?? 30
        // Monday first.
        let lead = (cal.component(.weekday, from: first) + 5) % 7
        let cells: [Int?] = Array(repeating: nil, count: lead) + (0..<count).map { firstDay + $0 }
        let cols = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(verbatim: first.formatted(.dateTime.month(.wide))).font(.subheadline.weight(.bold))
                Spacer()
                let lit = (0..<count).filter { fire.cleanDays.contains(firstDay + $0) }.count
                Text(verbatim: lang("\(lit) days", de: "\(lit) Tage")).font(.subheadline).foregroundStyle(.white.opacity(0.55))
            }
            LazyVGrid(columns: cols, spacing: 6) {
                ForEach(["M", "T", "W", "T", "F", "S", "S"].indices, id: \.self) { i in
                    Text(verbatim: (AppLanguage.german ? ["M", "D", "M", "D", "F", "S", "S"] : ["M", "T", "W", "T", "F", "S", "S"])[i]).font(.caption2.weight(.heavy)).foregroundStyle(.white.opacity(0.5))
                }
                ForEach(cells.indices, id: \.self) { i in
                    cell(cells[i], column: i % 7)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: lang("This month: \((0..<count).filter { fire.cleanDays.contains(firstDay + $0) }.count) clean days", de: "Diesen Monat: \((0..<count).filter { fire.cleanDays.contains(firstDay + $0) }.count) saubere Tage")))
    }

    @ViewBuilder private func cell(_ day: Int?, column: Int) -> some View {
        if let day {
            let n = cal.component(.day, from: TreeRuns.date(ofDay: day))
            let clean = fire.cleanDays.contains(day)
            let joinL = clean && column > 0 && fire.cleanDays.contains(day - 1)
            let joinR = clean && column < 6 && fire.cleanDays.contains(day + 1)
            ZStack {
                if clean {
                    UnevenBand(left: !joinL, right: !joinR).fill(FireLook.orange.opacity(0.3))
                }
                if fire.restDays.contains(day) { Circle().fill(FireLook.ice).padding(1) }
                if fire.outDays.contains(day) { Circle().fill(FireLook.ash).padding(1) }
                if day == fire.today { Circle().fill(FireLook.orange).padding(1) }
                Text(verbatim: "\(n)").font(.caption.weight(.heavy))
                    .foregroundStyle(clean || day == fire.today || fire.restDays.contains(day) ? .white : .white.opacity(0.5))
            }
            .frame(height: 28)
        } else {
            Color.clear.frame(height: 28)
        }
    }
}

/// A band piece: rounded at the ends of a run only.
struct UnevenBand: Shape {
    let left: Bool
    let right: Bool
    func path(in rect: CGRect) -> Path {
        let r = rect.height / 2
        var p = Path()
        p.move(to: CGPoint(x: rect.minX + (left ? r : 0), y: rect.minY))
        p.addLine(to: CGPoint(x: rect.maxX - (right ? r : 0), y: rect.minY))
        if right { p.addArc(center: CGPoint(x: rect.maxX - r, y: rect.midY), radius: r, startAngle: .degrees(-90), endAngle: .degrees(90), clockwise: false) }
        else { p.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY)) }
        p.addLine(to: CGPoint(x: rect.minX + (left ? r : 0), y: rect.maxY))
        if left { p.addArc(center: CGPoint(x: rect.minX + r, y: rect.midY), radius: r, startAngle: .degrees(90), endAngle: .degrees(270), clockwise: false) }
        else { p.addLine(to: CGPoint(x: rect.minX, y: rect.minY)) }
        p.closeSubpath()
        return p
    }
}

/// This year as 12 rows of day dots.
struct YearDots: View {
    let fire: StreakFire.Read
    private let cal = Calendar.current

    var body: some View {
        let todayDate = TreeRuns.date(ofDay: fire.today)
        let y = cal.component(.year, from: todayDate)
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(verbatim: "\(y)").font(.subheadline.weight(.bold))
                Spacer()
                Text(verbatim: lang("\(fire.total) clean days", de: "\(fire.total) saubere Tage")).font(.subheadline).foregroundStyle(.white.opacity(0.55))
            }
            ForEach(0..<12, id: \.self) { m in
                let first = cal.date(from: DateComponents(year: y, month: m + 1, day: 1)) ?? todayDate
                let firstDay = TreeRuns.dayNumber(first)
                let count = cal.range(of: .day, in: .month, for: first)?.count ?? 30
                HStack(spacing: 1.5) {
                    Text(verbatim: String(first.formatted(.dateTime.month(.narrow))))
                        .font(.system(size: 9, weight: .bold)).foregroundStyle(.white.opacity(0.5)).frame(width: 14, alignment: .leading)
                    ForEach(0..<31, id: \.self) { d in
                        RoundedRectangle(cornerRadius: 1.5)
                            .fill(color(d < count ? firstDay + d : nil))
                            .aspectRatio(1, contentMode: .fit)
                    }
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: lang("This year: \(fire.total) clean days", de: "Dieses Jahr: \(fire.total) saubere Tage")))
    }

    private func color(_ day: Int?) -> Color {
        guard let day else { return .clear }
        if fire.cleanDays.contains(day) { return FireLook.orange }
        if fire.restDays.contains(day) { return FireLook.ice }
        if fire.outDays.contains(day) { return FireLook.ash }
        if day == fire.today { return FireLook.orange.opacity(0.5) }
        return Color.white.opacity(0.08)
    }
}

/// Every fire, reached or still ahead; then a ring every year, without end.
struct FireLadder: View {
    let run: Int
    var body: some View {
        VStack(spacing: 6) {
            ForEach(StreakFire.Tier.allCases.filter { $0 != .unlit }, id: \.self) { t in
                let reached = run >= t.startDay
                let here = StreakFire.tier(run) == t
                HStack(spacing: 10) {
                    FireView(look: .tier(t), size: 28, live: false)
                        .saturation(reached ? 1 : 0.55).brightness(reached ? 0 : -0.15)
                    Text(verbatim: "\(t.startDay)").font(.system(.headline, design: .rounded).weight(.heavy)).frame(width: 44, alignment: .leading)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(verbatim: t.name).font(.subheadline.weight(.semibold))
                        Text(verbatim: here ? lang("You're here", de: "Du bist hier") : reached ? lang("Reached", de: "Erreicht") : lang("\(t.startDay - run) days to go", de: "noch \(t.startDay - run) Tage"))
                            .font(.caption).foregroundStyle(.white.opacity(0.55))
                    }
                    Spacer()
                    if !reached { Image(systemName: "lock.fill").font(.caption).foregroundStyle(.white.opacity(0.4)) }
                }
                .padding(.horizontal, 10).padding(.vertical, 6)
                .opacity(reached ? 1 : 0.6)
                .background(here ? FireLook.orange.opacity(0.1) : .clear, in: RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(here ? FireLook.orange : Color.white.opacity(0.12), lineWidth: 2))
                .accessibilityElement(children: .combine)
            }
            HStack {
                Text(verbatim: "∞").font(.headline.weight(.heavy)).frame(width: 28)
                Text(verbatim: lang("A gold ring every year after", de: "Danach jedes Jahr ein goldener Ring")).font(.subheadline.weight(.semibold))
                Spacer()
            }
            .padding(.horizontal, 10).padding(.vertical, 10)
            .opacity(0.6)
            .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
        }
    }
}

// MARK: - Moments

/// The fire's full-screen moment on the first look of a day.
struct UnrotFireMomentView: View {
    let moment: UnrotStore.FireMoment
    let fire: StreakFire.Read
    let onBreathe: () -> Void
    let onClose: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var rolled = false
    @State private var popped = false
    @State private var bounce = false

    var body: some View {
        ZStack {
            Color(red: 0.07, green: 0.063, blue: 0.063).ignoresSafeArea()
            content
        }
        .preferredColorScheme(.dark)
        .onAppear {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                withAnimation(reduceMotion ? .easeOut(duration: 0.2) : .spring(response: 0.7, dampingFraction: 0.55)) { rolled = true; bounce = true }
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                // The chime with a grown fire (day, celebration, comeback); never for a rest day or out.
                if case .day = moment { UnlureFireSound.shared.play() }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) {
                withAnimation(reduceMotion ? .easeOut(duration: 0.2) : .spring(response: 0.4, dampingFraction: 0.5)) { popped = true }
            }
        }
    }

    @ViewBuilder private var content: some View {
        switch moment {
        case .day(let run, let comeback, let longest):
            let tier = StreakFire.tier(run)
            let celebrate = StreakFire.isCelebration(run)
            let newTier = run == tier.startDay && run > 1
            let look = FireLook.tier(tier)
            VStack(spacing: 0) {
                    Spacer(minLength: 30)
                    FireView(look: look, size: 150)
                        .scaleEffect(bounce ? 1 : 0.82)
                        .background { if celebrate && !reduceMotion { FireRays(color: look.ink) } }
                        .padding(.bottom, 8)
                    roll(from: run - 1, to: run, color: look.ink)
                    Text(verbatim: comeback ? lang("day comeback!", de: run == 1 ? "Tag zurück auf Kurs!" : "Tage zurück auf Kurs!") : lang("day streak!", de: run == 1 ? "Tag in Folge!" : "Tage in Folge!"))
                        .font(.system(.title2, design: .rounded).weight(.heavy)).foregroundStyle(look.ink)
                    Text(verbatim: line(run: run, tier: tier, newTier: newTier, comeback: comeback, longest: longest))
                        .font(.subheadline).foregroundStyle(.white.opacity(0.65)).multilineTextAlignment(.center)
                        .padding(.top, 6).padding(.horizontal, 24)
                    if comeback && longest > run {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(verbatim: lang("Beat your best: \(longest) days · \(longest - run) to go", de: "Schlag deinen Rekord: \(longest) Tage · noch \(longest - run)")).font(.subheadline)
                            FireBar(value: Double(run) / Double(longest))
                        }
                        .padding(14).overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
                        .padding(.horizontal, 22).padding(.top, 14)
                    }
                    WeekMarks(fire: fire, popped: popped).padding(.horizontal, 22).padding(.top, 18)
                    Spacer()
                    if celebrate {
                        FireShareButton(run: run) {
                            Text(verbatim: lang("SHARE", de: "TEILEN")).fireButtonLabel()
                        }
                        .buttonStyle(FireButtonStyle(fill: tier == .gold ? FireLook.gold : FireLook.orange,
                                                     edge: tier == .gold ? FireLook.color(0xC48D10) : FireLook.orangeDeep,
                                                     ink: tier == .gold ? FireLook.color(0x3A2400) : .white))
                        .padding(.horizontal, 18).padding(.bottom, 10)
                    }
                    Button(action: onClose) { Text(verbatim: lang("CONTINUE", de: "WEITER")).fireButtonLabel() }
                        .buttonStyle(FireButtonStyle(fill: celebrate ? Color.white.opacity(0.12) : FireLook.orange,
                                                     edge: celebrate ? Color.white.opacity(0.05) : FireLook.orangeDeep, ink: .white))
                        .padding(.horizontal, 18).padding(.bottom, 18)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .overlay { if celebrate && !reduceMotion { FireConfetti() } }
        case .rest(let run, let held):
            VStack(spacing: 0) {
                Spacer(minLength: 30)
                FireView(look: .rest, size: 140).scaleEffect(bounce ? 1 : 0.85)
                Text(verbatim: lang("Day restarted", de: "Tag neu gestartet")).font(.system(size: 44, weight: .heavy, design: .rounded)).foregroundStyle(FireLook.ice)
                Text(verbatim: lang("One slip yesterday. It doesn’t undo your \(run) days.", de: "Gestern ein Ausrutscher. Deine \(run) Tage bleiben trotzdem."))
                    .font(.subheadline).foregroundStyle(.white.opacity(0.65)).multilineTextAlignment(.center).padding(.horizontal, 28).padding(.top, 6)
                HStack(spacing: 10) {
                    pairBox("\(run)", lang("still safe", de: "weiter sicher"))
                    pairBox("\(held)", lang("days to stay clean", de: "Tage sauber bleiben"))
                }
                .padding(.horizontal, 22).padding(.top, 18)
                WeekMarks(fire: fire, popped: popped).padding(.horizontal, 22).padding(.top, 14)
                Spacer()
                Button(action: onBreathe) { Text(verbatim: lang("BREATHE, THEN START AGAIN", de: "ATMEN, DANN NEU STARTEN")).fireButtonLabel() }
                    .buttonStyle(FireButtonStyle(fill: FireLook.ice, edge: FireLook.iceDeep, ink: .white))
                    .padding(.horizontal, 18).padding(.bottom, 10)
                Button(action: onClose) { Text(verbatim: lang("Not now", de: "Nicht jetzt")).font(.subheadline.weight(.semibold)).foregroundStyle(.white.opacity(0.7)).frame(minHeight: 44) }
                    .padding(.bottom, 8)
            }
        case .out(let longest, let total):
            VStack(spacing: 0) {
                Spacer(minLength: 30)
                FireView(look: .out, size: 130, live: false)
                Text(verbatim: lang("Your streak starts over", de: "Dein Streak beginnt neu")).font(.system(size: 40, weight: .heavy, design: .rounded))
                    .foregroundStyle(FireLook.color(0xC9C3BC)).multilineTextAlignment(.center).padding(.horizontal, 20)
                Text(verbatim: lang("A second slip within \(StreakFire.slipWindow) days is the habit, not one slip. Your record stays.", de: "Ein zweiter Ausrutscher innerhalb von \(StreakFire.slipWindow) Tagen ist die Gewohnheit, nicht nur ein Ausrutscher. Dein Rekord bleibt."))
                    .font(.subheadline).foregroundStyle(.white.opacity(0.65)).multilineTextAlignment(.center).padding(.horizontal, 28).padding(.top, 6)
                HStack(spacing: 10) {
                    pairBox("\(longest)", lang("longest streak", de: "längster Streak"))
                    pairBox("\(total)", lang("clean days", de: "saubere Tage"))
                }
                .padding(.horizontal, 22).padding(.top, 18)
                WeekMarks(fire: fire, popped: popped).padding(.horizontal, 22).padding(.top, 14)
                Spacer()
                Button(action: onClose) { Text(verbatim: lang("START AGAIN TODAY", de: "HEUTE NEU STARTEN")).fireButtonLabel() }
                    .buttonStyle(FireButtonStyle(fill: FireLook.orange, edge: FireLook.orangeDeep, ink: .white))
                    .padding(.horizontal, 18).padding(.bottom, 18)
            }
        }
    }

    private func line(run: Int, tier: StreakFire.Tier, newTier: Bool, comeback: Bool, longest: Int) -> String {
        if newTier { return tier == .crown ? lang("A full year. Your fire wears a crown.", de: "Ein ganzes Jahr. Dein Feuer trägt eine Krone.") : lang("Your fire turned \(tier.name.lowercased().replacingOccurrences(of: " fire", with: "")).", de: "Neue Stufe für dein Feuer: \(tier.name).") }
        if comeback { return lang("Coming back counts.", de: "Zurückkommen zählt.") }
        if run == 1 { return lang("Yesterday stayed clean. Your fire is lit.", de: "Gestern blieb sauber. Dein Feuer brennt.") }
        return lang("Yesterday stayed clean. Your fire grew.", de: "Gestern blieb sauber. Dein Feuer ist gewachsen.")
    }

    /// The number rolls from yesterday's count to today's.
    private func roll(from: Int, to: Int, color: Color) -> some View {
        let h: CGFloat = 84
        return VStack(spacing: 0) {
            Text(verbatim: "\(max(0, from))").frame(height: h)
            Text(verbatim: "\(to)").frame(height: h)
        }
        .font(.system(size: 76, weight: .heavy, design: .rounded)).monospacedDigit()
        .foregroundStyle(color)
        .offset(y: rolled ? -h / 2 : h / 2)
        .frame(height: h, alignment: .center)
        .clipped()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "\(to)"))
    }

    private func pairBox(_ big: String, _ small: String) -> some View {
        HStack(spacing: 6) {
            Text(verbatim: big).font(.system(.title3, design: .rounded).weight(.heavy))
            Text(verbatim: small).font(.caption.weight(.semibold)).foregroundStyle(.white.opacity(0.7))
            Spacer(minLength: 0)
        }
        .padding(12).frame(maxWidth: .infinity)
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
    }
}

/// The last seven days, ending today: clean days ticked in orange, a rest day blue, an out day grey, today popping.
struct WeekMarks: View {
    let fire: StreakFire.Read
    let popped: Bool
    var body: some View {
        HStack(spacing: 0) {
            ForEach(0..<7, id: \.self) { i in
                let day = fire.today - 6 + i
                VStack(spacing: 4) {
                    Text(verbatim: String(TreeRuns.date(ofDay: day).formatted(.dateTime.weekday(.narrow))))
                        .font(.caption2.weight(.heavy)).foregroundStyle(.white.opacity(day == fire.today ? 1 : 0.55))
                    mark(day)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.vertical, 12).padding(.horizontal, 6)
        .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: lang("The last seven days", de: "Die letzten sieben Tage")))
    }

    @ViewBuilder private func mark(_ day: Int) -> some View {
        let size: CGFloat = 30
        if fire.cleanDays.contains(day) {
            Circle().fill(FireLook.orange).frame(width: size, height: size)
                .overlay(Image(systemName: "checkmark").font(.caption.weight(.black)).foregroundStyle(.white))
                .scaleEffect(day == fire.today - 1 ? (popped ? 1 : 0.01) : 1)
        } else if fire.restDays.contains(day) {
            Circle().fill(FireLook.ice).frame(width: size, height: size)
                .overlay(Image(systemName: "snowflake").font(.caption.weight(.black)).foregroundStyle(.white))
                .scaleEffect(day == fire.today - 1 ? (popped ? 1 : 0.01) : 1)
        } else if fire.outDays.contains(day) {
            Circle().fill(FireLook.ash).frame(width: size, height: size)
                .overlay(Image(systemName: "xmark").font(.caption.weight(.black)).foregroundStyle(.white.opacity(0.8)))
        } else if day == fire.today {
            Circle().strokeBorder(FireLook.orange, style: StrokeStyle(lineWidth: 2, dash: [3, 3])).frame(width: size, height: size)
        } else {
            Circle().fill(Color.white.opacity(0.1)).frame(width: size, height: size)
        }
    }
}

/// Light rays turning slowly behind a celebrated fire.
struct FireRays: View {
    let color: Color
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30)) { tl in
            let a = tl.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 18) / 18 * 360
            Canvas { ctx, size in
                let c = CGPoint(x: size.width / 2, y: size.height / 2)
                let r = max(size.width, size.height)
                for i in 0..<18 {
                    let start = Angle.degrees(a + Double(i) * 20)
                    var p = Path()
                    p.move(to: c)
                    p.addArc(center: c, radius: r, startAngle: start, endAngle: start + .degrees(8), clockwise: false)
                    p.closeSubpath()
                    ctx.fill(p, with: .color(color.opacity(0.16)))
                }
            }
            .mask(RadialGradient(colors: [.black, .clear], center: .center, startRadius: 40, endRadius: 260))
        }
        .frame(width: 520, height: 520)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Confetti falling over a celebration.
struct FireConfetti: View {
    private let pieces: [(x: Double, delay: Double, speed: Double, color: Color, spin: Double)] = (0..<34).map { i in
        let colors = [FireLook.gold, FireLook.orange, FireLook.color(0xFFF0A8), FireLook.color(0xFF5A1F), FireLook.color(0xFFD84D)]
        return (Double((i * 37) % 100) / 100, Double((i * 53) % 34) / 10, 2.8 + Double((i * 17) % 16) / 10, colors[i % 5], Double(i % 2 == 0 ? 1 : -1))
    }
    @State private var start = Date()
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30)) { tl in
            Canvas { ctx, size in
                let t = tl.date.timeIntervalSince(start)
                for p in pieces {
                    let k = ((t + p.delay) / p.speed).truncatingRemainder(dividingBy: 1)
                    let x = p.x * size.width + sin((t + p.delay) * 2) * 14
                    let y = -16 + k * (size.height + 32)
                    var piece = ctx
                    piece.translateBy(x: x, y: y)
                    piece.rotate(by: .degrees(k * 540 * p.spin))
                    piece.fill(Path(roundedRect: CGRect(x: -3.5, y: -6, width: 7, height: 12), cornerRadius: 2), with: .color(p.color))
                }
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - Buttons

struct FireButtonStyle: ButtonStyle {
    let fill: Color
    let edge: Color
    let ink: Color
    func makeBody(configuration: Configuration) -> some View {
        let down: CGFloat = configuration.isPressed ? 4 : 0
        return ZStack {
            RoundedRectangle(cornerRadius: 16).fill(edge).offset(y: 5)
            RoundedRectangle(cornerRadius: 16).fill(fill).offset(y: down)
            configuration.label.foregroundStyle(ink).offset(y: down)
        }
        .frame(maxWidth: .infinity, minHeight: 54, maxHeight: 54)
        .contentShape(Rectangle())
        .padding(.bottom, 5)
    }
}

private extension Text {
    func fireButtonLabel() -> some View {
        self.font(.system(.headline, design: .rounded).weight(.heavy)).tracking(0.4)
    }
}
