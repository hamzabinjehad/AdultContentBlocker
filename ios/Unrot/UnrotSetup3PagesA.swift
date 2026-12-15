import SwiftUI
import UIKit

/*
 * Setup v3, pages A: the opening, the seven questions, the answers, the starting point, the year and
 * the cost. Each page only draws: the flow (UnrotOnboarding.swift) owns every value and passes it in.
 * Every page's body is an `S3Page { ... }` so `S3AirAbove()` / `S3AirBelow()` can place it.
 * Words: `S3T` (the missing ones are added below as `extension S3T`). Kit: UnrotSetup3Kit.swift.
 * Every loop here is a TimelineView or a finite task, and rests when the system asks for no motion.
 */

// MARK: - Words only these pages use

extension S3T {
    /// iPhone: the one thing Screen Time tells an app about a picked app is that it passed a set time.
    static let seesTenMin = lang("10 min", de: "10 Min.")
    static func insteadLine(_ words: String) -> String { lang("Instead: \(words)", de: "Stattdessen: \(words)") }
    /// The eighteen brass objects for an own "instead" entry (Android's S3OwnIcons, same order).
    static let ownIcons: [(key: String, art: String)] = [
        ("pencil", "obj_pencil"), ("music", "obj_music"), ("shoe", "obj_shoe"), ("leaf", "obj_leaf"), ("sun", "obj_sun"),
        ("star", "obj_star"), ("people", "obj_people"), ("book", "obj_book"), ("bolt", "obj_bolt"), ("heart", "obj_heart"),
        ("map", "obj_map"), ("camera", "obj_appcam"), ("bulb", "obj_bulb"), ("key", "obj_key"), ("target", "obj_target"),
        ("drop", "obj_drop"), ("chat", "obj_chat"), ("flag", "obj_flag"),
    ]
    static let maxOwn = 3
}

// MARK: - Small shared pieces of these pages

/// Fades and lifts a view into place once, `index` steps after the first (Android's riseIn).
private struct S3ARise: ViewModifier {
    let index: Int
    @State private var on = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        let shown = on || reduceMotion
        content
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 18)
            .scaleEffect(shown ? 1 : 0.965)
            .onAppear {
                guard !reduceMotion, !on else { return }
                withAnimation(.spring(response: 0.6, dampingFraction: 0.78).delay(Double(min(index, 7)) * 0.055)) { on = true }
            }
    }
}

private extension View {
    func s3aRise(_ index: Int) -> some View { modifier(S3ARise(index: index)) }
}

/// A slow 0…1…0 breath over `period` seconds, read from a timeline's date; 0.5 when motion is off.
private func s3aBreath(_ date: Date, period: Double, still: Bool) -> Double {
    if still { return 0.5 }
    return 0.5 - 0.5 * cos(date.timeIntervalSinceReferenceDate / period * 2 * .pi)
}

/// Chips that wrap onto as many lines as they need.
private struct S3AFlow: Layout {
    var spacing: CGFloat = 10

    private func rows(_ width: CGFloat, _ subviews: Subviews) -> [(index: Int, at: CGPoint, size: CGSize)] {
        var out: [(Int, CGPoint, CGSize)] = []
        var x: CGFloat = 0, y: CGFloat = 0, rowH: CGFloat = 0
        for (i, view) in subviews.enumerated() {
            var s = view.sizeThatFits(.unspecified)
            s.width = min(s.width, width)
            if x > 0 && x + s.width > width { x = 0; y += rowH + spacing; rowH = 0 }
            out.append((i, CGPoint(x: x, y: y), s))
            x += s.width + spacing
            rowH = max(rowH, s.height)
        }
        return out
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? UIScreen.main.bounds.width
        let placed = rows(width, subviews)
        let height = placed.map { $0.at.y + $0.size.height }.max() ?? 0
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for item in rows(bounds.width, subviews) {
            subviews[item.index].place(at: CGPoint(x: bounds.minX + item.at.x, y: bounds.minY + item.at.y),
                                       proposal: ProposedViewSize(width: item.size.width, height: item.size.height))
        }
    }
}

/// A number that counts to its value when it changes.
private struct S3ACount: View, Animatable {
    var value: Double
    var animatableData: Double {
        get { value }
        set { value = newValue }
    }
    var body: some View { Text(verbatim: "\(Int(value.rounded()))") }
}

/// A small four-pointed gold star, drawn.
private struct S3AStar: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let c = CGPoint(x: r.midX, y: r.midY)
        p.move(to: CGPoint(x: c.x, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: c.y), control: c)
        p.addQuadCurve(to: CGPoint(x: c.x, y: r.maxY), control: c)
        p.addQuadCurve(to: CGPoint(x: r.minX, y: c.y), control: c)
        p.addQuadCurve(to: CGPoint(x: c.x, y: r.minY), control: c)
        p.closeSubpath()
        return p
    }
}

/// The page's usable width (the page is at most 560 wide with 22 points each side).
private var s3aPageWidth: CGFloat { min(UIScreen.main.bounds.width, 560) - 44 }
private var s3aScreenHeight: CGFloat { UIScreen.main.bounds.height }

/// The brand word over the opening pages.
private struct S3ABrand: View {
    var size: CGFloat = 12
    var body: some View {
        Text(verbatim: S3T.brand.uppercased()).font(.system(size: size, weight: .medium)).tracking(5)
            .foregroundStyle(S3Color.gold)
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)
    }
}

// MARK: - 1. Hello

/// The first screen: what Unlure is, in one title and three pictures, with the seed jar arriving
/// under the lamp. The trust line under the button is drawn by the flow.
/// Ports Android `S3Hello` (UnrotSetup3.kt) and `S3HelloLamp` (UnrotSetup3Round4C.kt).
struct S3Hello: View {
    @State private var appeared = Date()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// On short phones (an iPhone SE is 667 points tall) the jar gives way, so the title and the three
    /// wells with their labels all fit above the buttons without scrolling.
    private var jar: CGFloat {
        s3aScreenHeight < 740 ? max(150, min(200, s3aScreenHeight * 0.28)) : min(340, max(220, s3aScreenHeight * 0.36))
    }

    var body: some View {
        S3Page {
            S3AirAbove()
            TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                let t = reduceMotion ? 10 : context.date.timeIntervalSince(appeared)
                let breath = s3aBreath(context.date, period: 5, still: reduceMotion)
                let lift = s3aBreath(context.date, period: 4.2, still: reduceMotion)
                let arrive = Self.arrive(t)
                ZStack {
                    lamp(Self.lamp(t), breath: breath)
                    S3Jar("jar3_seed", size: jar)
                        .overlay { glint(t) }
                        .opacity(arrive)
                        .scaleEffect(0.94 + 0.06 * arrive)
                        .brightness(-0.6 * (1 - arrive))
                        .offset(y: (1 - arrive) * 24 - 5 * (lift - 0.5))
                }
                .frame(width: jar, height: jar * 0.94)
            }
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)

            S3ABrand().padding(.top, 2).s3aRise(0)
            // One headline (onboarding detail pass, 12 Dec); the adult promise is the one line under it.
            Text(verbatim: S3T.helloWin).font(.s3Display(40, weight: .regular)).foregroundStyle(S3Color.ink)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity)
                .padding(.top, 8)
                .accessibilityLabel(Text(verbatim: S3T.helloSpoken))
                .accessibilityAddTraits(.isHeader)
                .s3aRise(1)
            Text(verbatim: S3T.helloP1).font(.body).foregroundStyle(S3Color.ink2)
                .fixedSize(horizontal: false, vertical: true)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                .padding(.top, 8).padding(.bottom, 18).s3aRise(2)
            S3AirBelow()
        }
        .onAppear { appeared = Date() }
    }

    /// The jar arrives: 1.4 s after a 0.15 s wait, on the prototype's curve.
    private static func arrive(_ t: Double) -> Double {
        let p = min(1, max(0, (t - 0.15) / 1.4))
        return 1 - pow(1 - p, 3.2)
    }

    /// The lamp comes on with a flicker: 0 → .5 → .15 → 1 over 1.6 s (keyframes at 20 %, 28 %, 45 %).
    private static func lamp(_ t: Double) -> Double {
        let ms = t * 1000
        func ease(_ p: Double) -> Double { 1 - (1 - p) * (1 - p) }
        switch ms {
        case ..<0: return 0
        case ..<320: return 0.5 * ease(ms / 320)
        case ..<448: return 0.5 - 0.35 * (ms - 320) / 128
        case ..<720: return 0.15 + 0.85 * ease((ms - 448) / 272)
        default: return 1
        }
    }

    /// A soft round glow behind the jar that breathes every 5 s, growing to 1.12.
    private func lamp(_ on: Double, breath: Double) -> some View {
        let a = on * (1 - 0.25 * breath)
        return Circle()
            .fill(RadialGradient(stops: [.init(color: S3Color.gold.opacity(0.28 * a), location: 0),
                                         .init(color: S3Color.gold.opacity(0.08 * a), location: 0.55),
                                         .init(color: .clear, location: 1)],
                                 center: .center, startRadius: 0, endRadius: jar * 0.45))
            .frame(width: jar * 0.9, height: jar * 0.9)
            .scaleEffect(1 + 0.12 * breath)
    }

    /// One slow glint crossing the glass every seven seconds, then a long rest.
    private func glint(_ t: Double) -> some View {
        Canvas { g, size in
            guard !reduceMotion else { return }
            let cycle = (t - 2).truncatingRemainder(dividingBy: 7) / 7
            guard t > 2, cycle > 0.62 else { return }
            let p = (cycle - 0.62) / 0.38
            let dome = CGRect(x: size.width * 0.31, y: size.height * 0.14, width: size.width * 0.38, height: size.height * 0.50)
            g.clip(to: Path(roundedRect: dome, cornerRadius: size.width * 0.19))
            g.blendMode = .screen
            let x = size.width * (0.2 + 0.7 * p)
            g.fill(Path(CGRect(x: x - size.width * 0.1, y: 0, width: size.width * 0.2, height: size.height)),
                   with: .linearGradient(Gradient(colors: [.clear, Color(red: 1, green: 0.965, blue: 0.863).opacity(0.36), .clear]),
                                         startPoint: CGPoint(x: x - size.width * 0.08, y: 0), endPoint: CGPoint(x: x + size.width * 0.08, y: size.height * 0.3)))
        }
        .allowsHitTesting(false)
    }
}

// MARK: - 2. What Unlure can see

/// "First: see what Unlure can see": three tabs (a website, an app, words on a page), a light passes
/// over each, and only the part Unlure reads lights up; three promises under it (iPhone lines).
/// It walks through the three once by itself; the tabs let the person look again.
/// Ports Android `S3Sees` (UnrotSetup3.kt).
struct S3Sees: View {
    @State private var tab = 0
    @State private var touched = false
    @State private var lit = false
    @State private var scanStart: Date?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private let caps = [(S3T.seesC1, S3T.seesC1Em), (S3T.seesC2, S3T.seesC2Em), (S3T.seesC3, S3T.seesC3Em)]

    var body: some View {
        S3Page {
            S3Title(S3T.seesTitle, em: S3T.seesTitleEm).padding(.top, 12)
            S3AirAbove()
            tabs.padding(.top, 16)
            screen.padding(.top, 12)
            explainer(caps[tab].0, em: caps[tab].1)
                .frame(minHeight: 50, alignment: .top)
                .opacity(lit ? 1 : 0)
                .offset(y: lit ? 0 : 6)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.4), value: lit)
                .padding(.top, 12)
            HStack(alignment: .top, spacing: 8) {
                ForEach(Array(zip(["obj_lock", "obj_shield", "obj_door"], S3T.seesPromises).enumerated()), id: \.offset) { i, item in
                    VStack(spacing: 6) {
                        UStoneWell(art: item.0, size: 56)
                        Text(verbatim: item.1).font(.system(size: 12)).foregroundStyle(S3Color.ink2)
                            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                    .s3aRise(i)
                }
            }
            .padding(.top, 20).padding(.bottom, 6)
            S3AirBelow()
        }
        .task(id: tab) {
            // A light passes over the little screen; after 0.7 s the part Unlure reads lights up.
            if reduceMotion { lit = true; return }
            lit = false
            let at = Date()
            scanStart = at
            try? await Task.sleep(nanoseconds: 700_000_000)
            guard !Task.isCancelled else { return }
            lit = true
            S3Haptic.tick()
            try? await Task.sleep(nanoseconds: 450_000_000)
            if scanStart == at { scanStart = nil }
        }
        .task {
            // It walks through the three once, then waits for the person.
            try? await Task.sleep(nanoseconds: 3_200_000_000)
            guard !Task.isCancelled else { return }
            if !touched && tab == 0 { tab = 1 }
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled else { return }
            if !touched && tab == 1 { tab = 2 }
        }
    }

    /// The line under the little screen: serif, medium weight, in ink, with the words that matter in gold.
    private func explainer(_ text: String, em: String) -> some View {
        let styled: Text = {
            guard !em.isEmpty, let range = text.range(of: em) else { return Text(verbatim: text).foregroundColor(S3Color.ink) }
            return Text(verbatim: String(text[..<range.lowerBound])).foregroundColor(S3Color.ink)
                + Text(verbatim: em).foregroundColor(S3Color.gold2)
                + Text(verbatim: String(text[range.upperBound...])).foregroundColor(S3Color.ink)
        }()
        return styled
            .font(.s3Display(18.5, weight: .medium))
            .lineSpacing(1.5)
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity)
    }

    private var tabs: some View {
        HStack(spacing: 3) {
            ForEach(S3T.seesTabs.indices, id: \.self) { i in
                let on = tab == i
                Button {
                    touched = true
                    if tab != i { S3Haptic.tick(); tab = i }
                } label: {
                    Text(verbatim: S3T.seesTabs[i]).font(.system(size: 13.5, weight: .medium))
                        .foregroundStyle(on ? S3Color.gold2 : S3Color.ink3).lineLimit(1).minimumScaleFactor(0.8)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(on ? S3Color.gold.opacity(0.2) : .clear))
                        .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
        }
        .padding(3)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(S3Color.pit))
        .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: tab)
    }

    /// The little screen: what is on it, what Unlure reads (lit gold) and what it never reads.
    private var screen: some View {
        let glow: Double = lit ? 1 : 0
        return ZStack {
            Group {
                switch tab {
                case 0: website(glow)
                case 1: app(glow)
                default: words(glow)
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .id(tab)
            .transition(.opacity)
            // The light that passes over.
            TimelineView(.animation(minimumInterval: 1 / 60, paused: scanStart == nil)) { context in
                Canvas { g, size in
                    guard let start = scanStart, !reduceMotion else { return }
                    let raw = min(1, context.date.timeIntervalSince(start) / 1.1)
                    guard raw < 1 else { return }
                    let s = raw < 0.5 ? 2 * raw * raw : 1 - pow(-2 * raw + 2, 2) / 2
                    let band: CGFloat = 46
                    let y = -band + (size.height + band) * s
                    g.fill(Path(CGRect(x: 0, y: y, width: size.width, height: band)),
                           with: .linearGradient(Gradient(colors: [.clear, S3Color.gold.opacity(0.16), .clear]),
                                                 startPoint: CGPoint(x: 0, y: y), endPoint: CGPoint(x: 0, y: y + band)))
                }
            }
            .allowsHitTesting(false)
        }
        .frame(height: 232)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(S3Color.pit))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(S3Color.edge, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .animation(reduceMotion ? nil : .easeOut(duration: 0.5), value: lit)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: tab)
        .accessibilityHidden(true)
    }

    private func website(_ glow: Double) -> some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack {
                seenRow(S3T.seesSite, glow: glow, lock: true)
                Spacer(minLength: 8)
                tag(S3T.seesRead, gold: true, glow: glow)
            }
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(LinearGradient(colors: [Color(red: 0.204, green: 0.188, blue: 0.227), Color(red: 0.118, green: 0.145, blue: 0.188)],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(height: 66).opacity(0.5)
                .overlay(alignment: .topTrailing) { tag(S3T.seesNever, gold: false, glow: glow).padding(8) }
            hiddenBars(5)
        }
    }

    /// iPhone: the app's name is hidden from Unlure; only "it passed 10 minutes" is told.
    private func app(_ glow: Double) -> some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 10, style: .continuous).fill(Color(red: 0.114, green: 0.114, blue: 0.129))
                    .frame(width: 38, height: 38)
                    .overlay {
                        Path { p in
                            p.move(to: CGPoint(x: 15, y: 12)); p.addLine(to: CGPoint(x: 26, y: 19)); p.addLine(to: CGPoint(x: 15, y: 26)); p.closeSubpath()
                        }
                        .fill(S3Color.ink3)
                    }
                Capsule().fill(Color(red: 0.149, green: 0.149, blue: 0.165)).frame(width: 84, height: 11).opacity(0.7)
                Spacer(minLength: 8)
                tag(S3T.seesNever, gold: false, glow: glow)
            }
            HStack {
                seenRow(S3T.seesTenMin, glow: glow, lock: false)
                Spacer(minLength: 8)
                tag(S3T.seesRead, gold: true, glow: glow)
            }
            HStack(spacing: 8) {
                ForEach(0..<2, id: \.self) { i in
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(LinearGradient(colors: [i == 0 ? Color(red: 0.227, green: 0.208, blue: 0.188) : Color(red: 0.188, green: 0.227, blue: 0.208),
                                                      Color(red: 0.09, green: 0.09, blue: 0.102)], startPoint: .topLeading, endPoint: .bottomTrailing))
                        .frame(height: 56)
                }
            }
            .opacity(0.5)
            HStack(spacing: 8) {
                ForEach(0..<2, id: \.self) { i in
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(LinearGradient(colors: [i == 0 ? Color(red: 0.188, green: 0.208, blue: 0.227) : Color(red: 0.227, green: 0.188, blue: 0.22),
                                                      Color(red: 0.09, green: 0.09, blue: 0.102)], startPoint: .topLeading, endPoint: .bottomTrailing))
                        .frame(height: 56)
                }
            }
            .opacity(0.5)
        }
    }

    /// Words on a page: closed until the person adds Unlure to Safari.
    private func words(_ glow: Double) -> some View {
        ZStack {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(Array([0.64, 0.92, 0.78, 0.96, 0.58, 0.86, 0.70].enumerated()), id: \.offset) { _, w in
                    Capsule().fill(Color(red: 0.149, green: 0.149, blue: 0.165))
                        .frame(width: (s3aPageWidth - 28) * w, height: 11)
                }
            }
            .opacity(0.42)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            VStack(spacing: 8) {
                UStoneWell(art: "obj_lock", size: 84)
                S3Label(S3T.seesClosed, color: S3Color.ink2)
            }
            .opacity(glow)
            .scaleEffect(0.8 + 0.2 * glow)
        }
    }

    private func seenRow(_ text: String, glow: Double, lock: Bool) -> some View {
        HStack(spacing: 8) {
            if lock { S3LockMark(color: S3Color.ink3).frame(width: 12, height: 12) }
            Text(verbatim: text).font(.system(size: 13.5)).foregroundStyle(glow > 0.5 ? S3Color.gold2 : S3Color.ink2).lineLimit(1)
        }
        .padding(.horizontal, 12).padding(.vertical, 9)
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color(red: 0.114, green: 0.114, blue: 0.129)))
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(S3Color.gold.opacity(0.10 * glow)))
        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(S3Color.gold.opacity(0.9 * glow), lineWidth: 1.5))
    }

    private func hiddenBars(_ n: Int) -> some View {
        let widths: [CGFloat] = [0.92, 0.78, 0.96, 0.64, 0.88, 0.70]
        return VStack(alignment: .leading, spacing: 9) {
            ForEach(0..<n, id: \.self) { i in
                Capsule().fill(Color(red: 0.149, green: 0.149, blue: 0.165))
                    .frame(width: (s3aPageWidth - 28) * widths[i % widths.count], height: 9)
            }
        }
        .opacity(0.5)
    }

    private func tag(_ text: String, gold: Bool, glow: Double) -> some View {
        Text(verbatim: text.uppercased()).font(.system(size: 12, weight: .semibold)).tracking(1.1)
            .foregroundStyle(gold ? S3Color.gold2 : S3Color.ink2)
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(RoundedRectangle(cornerRadius: 6, style: .continuous).fill(gold ? S3Color.gold.opacity(0.14) : Color.white.opacity(0.08)))
            .opacity(glow)
    }
}

// MARK: - 3. Plant today's seed

/// "Plant today's seed": the empty bell jar, one tap (the gold button, or the jar) and the sprout is
/// there, a warm light opens inside the glass, sparks rise, the date turns into the brass plaque.
/// Ports Android `S3Plant` (UnrotSetup3.kt): only the two whole jar3 paintings, faded between.
/// - planted: the seed is in (the flow's first press of the gold button sets it).
/// - onPlant: a tap on the jar plants it.
struct S3Plant: View {
    let planted: Bool
    let onPlant: () -> Void

    @State private var words = false
    @State private var plaque = false
    @State private var grown = false
    @State private var fire = 0
    @State private var plantedAt: Date?
    @State private var settled = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var jar: CGFloat { min(s3aPageWidth * 1.05, 360, max(230, s3aScreenHeight * 0.42)) }

    var body: some View {
        S3Page {
            S3ABrand(size: 11.5).padding(.top, 18)
            VStack(spacing: 6) {
                S3Title(words ? S3T.plantDone : S3T.plantTitle, em: words ? S3T.plantDoneEm : S3T.plantTitleEm, center: true)
                S3Sub(words ? S3T.plantDoneSub : S3T.plantSub, center: true)
            }
            .id(words)
            .transition(.opacity)
            .padding(.top, 8)
            S3AirAbove()
            ZStack {
                TimelineView(.animation(minimumInterval: 1 / 60, paused: reduceMotion && plantedAt == nil)) { context in
                    let breath = s3aBreath(context.date, period: 10, still: reduceMotion)
                    let t = plantedAt.map { context.date.timeIntervalSince($0) } ?? 10
                    ZStack {
                        // The soft light behind the jar: it breathes while it waits, and opens once planted.
                        Circle()
                            .fill(RadialGradient(colors: [Color(red: 1, green: 0.839, blue: 0.549).opacity(0.2), S3Color.gold.opacity(0.07), .clear],
                                                 center: .center, startRadius: 0, endRadius: jar * 0.46))
                            .frame(width: jar * 0.92, height: jar * 0.92)
                            .scaleEffect(grown ? 1.3 : 1 + 0.08 * breath)
                            .opacity(grown ? 1 : 1 - 0.25 * breath)
                            .animation(reduceMotion ? nil : .easeOut(duration: 1), value: grown)
                        ZStack {
                            S3Jar("jar3_empty", size: jar).opacity(grown ? 0 : 1)
                            S3Jar("jar3_seed", size: jar).opacity(grown ? 1 : 0)
                        }
                        .animation(reduceMotion ? nil : .easeInOut(duration: 1), value: grown)
                        .scaleEffect(1 + 0.035 * sin(min(1, Self.pop(t)) * .pi))
                        flash(t)
                    }
                }
                S3Sparks(fire: fire).offset(y: jar * 0.12)
            }
            .frame(width: jar, height: jar * 0.9)
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
            .onTapGesture { if !planted { onPlant() } }
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: planted ? S3T.plantDone : S3T.plantGo))
            .accessibilityAddTraits(planted ? [] : .isButton)
            .accessibilityAction { if !planted { onPlant() } }
            ZStack {
                Text(verbatim: S3T.plantDay(S3Date.long())).font(.system(size: 13, weight: .medium)).foregroundStyle(S3Color.ink2)
                    .padding(.horizontal, 16).padding(.vertical, 7)
                    .background(Capsule().fill(Color.white.opacity(0.06)))
                    .overlay(Capsule().strokeBorder(S3Color.gold.opacity(0.28), lineWidth: 1))
                    .opacity(plaque ? 0 : 1)
                S3Plaque(S3T.plantedOn(S3Date.short()))
                    .opacity(plaque ? 1 : 0)
                    .scaleEffect(plaque ? 1 : 0.92)
                    .offset(y: plaque ? 0 : 14)
            }
            .animation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.55), value: plaque)
            .frame(maxWidth: .infinity)
            .padding(.top, 4)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: plaque ? S3T.plantedOn(S3Date.short()) : S3T.plantDay(S3Date.long())))
            S3AirBelow()
        }
        .onAppear {
            guard !settled else { return }
            settled = true
            if planted { words = true; plaque = true; grown = true }
        }
        .onChange(of: planted) { now in
            guard now, !(words && plaque) else { return }
            plant()
        }
    }

    private func plant() {
        S3Haptic.confirm()
        fire += 1
        if reduceMotion {
            grown = true; words = true; plaque = true
            return
        }
        grown = true
        let at = Date()
        plantedAt = at
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.26) { withAnimation(.easeInOut(duration: 0.45)) { words = true } }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { plaque = true; S3Haptic.tick() }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.4) { if plantedAt == at { plantedAt = nil } }
    }

    /// The little bounce of the jar: 0.9 s.
    private static func pop(_ t: Double) -> Double { min(1, max(0, t / 0.9)) }

    /// A warm light opening inside the glass, low where the seed is: 1.3 s.
    private func flash(_ t: Double) -> some View {
        Canvas { g, size in
            let f = t / 1.3
            guard f > 0, f < 1, !reduceMotion else { return }
            let ease = 1 - (1 - f) * (1 - f)
            let a = f < 0.3 ? f / 0.3 : 1 - (f - 0.3) / 0.7
            let r = min(size.width, size.height) * 0.30 * (0.3 + 1.05 * ease)
            let c = CGPoint(x: size.width / 2, y: size.height * 0.64)
            g.blendMode = .screen
            g.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                   with: .radialGradient(Gradient(colors: [Color(red: 1, green: 0.965, blue: 0.863).opacity(0.9 * a),
                                                           Color(red: 1, green: 0.863, blue: 0.588).opacity(0.3 * a), .clear]),
                                         center: c, startRadius: 0, endRadius: r))
        }
        .allowsHitTesting(false)
    }
}

// MARK: - 4. Today's seed (the day in one picture)

private struct S3ARGB {
    var r: Double, g: Double, b: Double
    func mix(_ o: S3ARGB, _ f: Double) -> S3ARGB { S3ARGB(r: r + (o.r - r) * f, g: g + (o.g - g) * f, b: b + (o.b - b) * f) }
    func color(_ a: Double) -> Color { Color(red: r, green: g, blue: b).opacity(a) }
}

/// "Today's seed": the day plays by itself from 9 am to night in about six seconds. A soft glow behind
/// the jar turns from warm morning to amber, and to a cool blue only at night, and the jar grows from
/// seed to young tree to full tree, then is planted with a few sparks. The line under it can be dragged.
/// Ports Android `S3Grown` (UnrotSetup3.kt).
struct S3Grown: View {
    @State private var v: Double = 0
    @State private var auto = true
    @State private var fire = 0
    @State private var began = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private static let sky = [S3ARGB(r: 1, g: 0.769, b: 0.471), S3ARGB(r: 1, g: 0.925, b: 0.745),
                              S3ARGB(r: 1, g: 0.588, b: 0.275), S3ARGB(r: 0.275, g: 0.353, b: 0.667)]
    private static let skyA = [0.16, 0.20, 0.18, 0.22]
    private static let jars = ["jar3_seed", "jar3_sapling", "jar3_tree"]

    private var stage: Int { min(3, max(0, Int(v.rounded()))) }
    private var jar: CGFloat { min(s3aPageWidth, 330, max(220, s3aScreenHeight * 0.40)) }

    var body: some View {
        S3Page {
            S3Title(S3T.grownTitle, center: true).padding(.top, 22)
            S3Sub(S3T.grownSub, center: true).padding(.top, 6)
            S3AirAbove()
            ZStack {
                skyView
                ZStack {
                    ForEach(Self.jars.indices, id: \.self) { i in
                        S3Jar(Self.jars[i], size: jar).opacity(min(stage, 2) == i ? 1 : 0)
                    }
                    Circle()
                        .fill(RadialGradient(colors: [Color(red: 1, green: 0.863, blue: 0.588).opacity(0.45), .clear],
                                             center: .center, startRadius: 0, endRadius: jar * 0.34))
                        .frame(width: jar * 0.68, height: jar * 0.68)
                        .blendMode(.screen)
                        .opacity(stage == 3 ? 1 : 0)
                    S3Sparks(fire: fire, count: 14)
                }
                .frame(width: jar, height: jar)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.5), value: stage)
            }
            .frame(height: jar)
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)
            S3Scrubber(value: Binding(get: { v }, set: { auto = false; v = $0 }), in: 0...3,
                       label: S3T.grownTitle, valueText: S3T.grownStages[stage])
                .padding(.top, 8)
            HStack {
                ForEach(S3T.grownHours.indices, id: \.self) { i in
                    if i > 0 { Spacer(minLength: 4) }
                    Text(verbatim: S3T.grownHours[i]).font(.system(size: 12))
                        .foregroundStyle(i == stage ? S3Color.gold2 : S3Color.ink3)
                }
            }
            .accessibilityHidden(true)
            Text(verbatim: S3T.grownStages[stage]).font(.s3Display(17, weight: .regular))
                .foregroundStyle(stage == 3 ? S3Color.gold2 : S3Color.ink2)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                .id(stage).transition(.opacity)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.3), value: stage)
                .padding(.top, 10).padding(.bottom, 6)
                .accessibilityHidden(true)
            S3AirBelow()
        }
        .onChange(of: stage) { s in
            if s == 3 { fire += 1; S3Haptic.confirm() } else { S3Haptic.tick() }
        }
        .task {
            guard !began else { return }
            began = true
            if reduceMotion { auto = false; v = 3; return }
            try? await Task.sleep(nanoseconds: 700_000_000)
            let t0 = Date()
            while auto && v < 3 && !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 16_000_000)
                guard auto else { break }
                v = min(3, Date().timeIntervalSince(t0) / 2)
            }
            auto = false
        }
    }

    /// The light of the hour: one soft round glow centred behind the jar, warm from morning to evening
    /// (pale gold at midday, amber at evening) and turning a cooler blue only at night, and the floor
    /// light under the jar. Never a separate off-centre patch. Runs past the page's side padding and
    /// fades out at every edge.
    private var skyView: some View {
        Canvas { g, size in
            let i = min(2, max(0, Int(v)))
            // Evening stays amber; the blue of night comes in only over the last part of the day.
            let f = i == 2 ? min(1, max(0, (v - 2.3) / 0.7)) : min(1, max(0, v - Double(i)))
            let c = Self.sky[i].mix(Self.sky[i + 1], f)
            let a = Self.skyA[i] + (Self.skyA[i + 1] - Self.skyA[i]) * f
            let mid = CGPoint(x: size.width / 2, y: size.height * 0.46)
            // The wide wash of the hour's light, centred on the jar.
            g.fill(Path(CGRect(origin: .zero, size: size)),
                   with: .radialGradient(Gradient(colors: [c.color(a * 1.4), c.color(a * 0.5), .clear]), center: mid,
                                         startRadius: 0, endRadius: size.width * 0.62))
            // The brighter heart of the glow: warm by day, cooling towards night only after evening.
            let cool = min(1, max(0, (v - 2.3) / 0.7))
            let warm = S3ARGB(r: 1, g: 0.890, b: 0.690).mix(S3ARGB(r: 1, g: 0.745, b: 0.430), min(1, v / 2))
            let heart = warm.mix(S3ARGB(r: 0.62, g: 0.68, b: 0.90), cool)
            let r = size.width * 0.36
            g.fill(Path(ellipseIn: CGRect(x: mid.x - r, y: mid.y - r, width: r * 2, height: r * 2)),
                   with: .radialGradient(Gradient(colors: [heart.color(0.30 - 0.08 * cool), heart.color(0.10), .clear]), center: mid,
                                         startRadius: 0, endRadius: r))
            let floor = CGRect(x: size.width * 0.1, y: size.height * 0.86, width: size.width * 0.8, height: size.height * 0.12)
            g.fill(Path(ellipseIn: floor),
                   with: .radialGradient(Gradient(colors: [c.color(min(0.5, a * 2)), .clear]), center: CGPoint(x: size.width / 2, y: size.height * 0.92),
                                         startRadius: 0, endRadius: size.width * 0.4))
        }
        .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.14),
                                     .init(color: .black, location: 0.86), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom))
        .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.12),
                                     .init(color: .black, location: 0.88), .init(color: .clear, location: 1)], startPoint: .leading, endPoint: .trailing))
        .padding(.horizontal, -22)
        .allowsHitTesting(false)
    }
}

// MARK: - Question 1: name

/// Question 1: the name goes onto the brass plate of the person's own seed as it is typed.
/// Ports Android `S3Name` (UnrotSetup3Questions.kt).
/// - name: the person's first name (24 characters at most).
/// - onDone: the keyboard's Done; the flow goes on.
struct S3Name: View {
    @Binding var name: String
    let onDone: () -> Void
    @State private var press: CGFloat = 1
    /// The keyboard is up (it opens with the page): the jar steps aside so the plaque, where the
    /// name appears, stays whole instead of a jar cut in half.
    @State private var typing = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var jar: CGFloat { typing ? 0 : min(240, max(170, s3aScreenHeight * 0.28)) }

    var body: some View {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        S3Page {
            S3QuestionCount(1)
            S3Title(S3T.nameTitle, em: S3T.nameTitleEm)
            S3Field(text: $name, placeholder: S3T.nameLabel, autoFocus: true, onDone: onDone).padding(.top, 18)
            S3Private(S3T.namePrivate).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 12)
            S3AirAbove()
            VStack(spacing: 0) {
                if !typing { S3Jar("jar3_seed", size: jar).accessibilityHidden(true).transition(.opacity) }
                VStack(spacing: 1) {
                    Text(verbatim: trimmed.isEmpty ? S3T.namePlate : trimmed).font(.s3Display(19, weight: .medium)).tracking(0.6)
                        .foregroundStyle(S3Color.brassInk.opacity(trimmed.isEmpty ? 0.55 : 1)).lineLimit(1)
                    Text(verbatim: S3T.plantedOn(S3Date.short()).uppercased()).font(.system(size: 10.5, weight: .semibold)).tracking(1.6)
                        .foregroundStyle(S3Color.brassInk).lineLimit(1)
                }
                .padding(.horizontal, 22).padding(.vertical, 8)
                .frame(minWidth: 150)
                .background {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(LinearGradient(colors: S3Color.brass, startPoint: .top, endPoint: .bottom))
                        .overlay(alignment: .top) {
                            LinearGradient(colors: [Color(red: 1, green: 0.98, blue: 0.902).opacity(0.8), .clear], startPoint: .top, endPoint: .bottom)
                                .frame(height: 1.5)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                }
                .scaleEffect(press)
                .offset(y: -jar * 0.15)
                .accessibilityElement(children: .combine)
                Text(verbatim: S3T.nameFoot).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                    .offset(y: -jar * 0.10)
            }
            .padding(.bottom, -jar * 0.10)
            .frame(maxWidth: .infinity)
            S3AirBelow()
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { typing = true }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { typing = false }
        }
        .onChange(of: name) { [old = name] value in
            if old.isEmpty && !value.isEmpty { S3Haptic.tick() }
            guard !value.isEmpty, !reduceMotion else { return }
            press = 1.04
            withAnimation(.easeOut(duration: 0.16)) { press = 1 }
        }
    }
}

// MARK: - Question 2: goals

/// Question 2: four tiles (adult content, endless feeds, phone time, late nights), "What this changes".
/// The reply line is drawn by the flow; the tile bursts with sparks when it is picked.
/// Ports Android `S3GoalsStep` (UnrotSetup3Questions.kt).
/// - goals: the picked keys of `S3T.goals`, in pick order.
/// - onToggle: picks or unpicks a key (the flow says the reply line).
struct S3Goals: View {
    let goals: [String]
    let onToggle: (String) -> Void

    var body: some View {
        S3Page {
            S3QuestionCount(2)
            S3Title(S3T.goalsTitle, em: S3T.goalsTitleEm)
            S3AirAbove()
            VStack(spacing: 10) {
                ForEach(0..<2, id: \.self) { r in
                    HStack(spacing: 10) {
                        ForEach(0..<2, id: \.self) { c in tile(r * 2 + c) }
                    }
                }
            }
            .padding(.top, 18)
            S3Changes(lines: S3T.goals.filter { goals.contains($0.key) }.map(\.change), empty: S3T.pickSome)
                .padding(.top, 12)
                .animation(.easeOut(duration: 0.25), value: goals)
            S3AirBelow()
        }
    }

    private func tile(_ i: Int) -> some View {
        let goal = S3T.goals[i]
        let on = goals.contains(goal.key)
        return Button { S3Haptic.tick(); onToggle(goal.key) } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    S3Well(goal.art, size: 76).padding(.top, 2)
                    Spacer(minLength: 4)
                    S3Seal(on: on)
                }
                Spacer(minLength: 0)
                Text(verbatim: goal.title).font(.s3Display(18.5, weight: .regular))
                    .foregroundStyle(on ? S3Color.gold2 : S3Color.ink)
                    .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
            }
            .padding(12)
            .frame(maxWidth: .infinity, minHeight: 150, alignment: .topLeading)
            .s3Lit(radius: 20, selected: on)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .s3PickBurst(on: on)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: goal.title))
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
        .s3aRise(i)
    }
}

// MARK: - Question 3: tried before

/// Question 3: one tap answers it and the flow goes on by itself after 0.9 s.
/// Ports Android `S3Tried` (UnrotSetup3Questions.kt).
/// - tried: "first", "few", "many" or "".
/// - onPick: the picked key.
struct S3Tried: View {
    let tried: String
    let onPick: (String) -> Void

    var body: some View {
        let change = S3T.tried.first { $0.key == tried }?.change
        S3Page {
            S3QuestionCount(3)
            S3Title(S3T.triedTitle, em: S3T.triedTitleEm)
            S3AirAbove()
            VStack(spacing: 10) {
                ForEach(Array(S3T.tried.enumerated()), id: \.offset) { i, row in
                    S3Row(text: row.title, on: tried == row.key, minHeight: 60) { onPick(row.key) }
                        .s3aRise(i)
                }
            }
            .padding(.top, 18)
            S3Changes(lines: change.map { [$0] } ?? [], empty: S3T.pickOne)
                .padding(.top, 14)
                .animation(.easeOut(duration: 0.25), value: tried)
            S3Private(S3T.noScore).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 12)
            S3AirBelow()
        }
    }
}

// MARK: - Question 4: when

/// Question 4: when it gets them, more than one answer.
/// Ports Android `S3WhenStep` (UnrotSetup3Questions.kt).
/// - picked: the picked keys of `S3T.when`.
/// - quietStart / quietEnd: the suggested quiet hours (minutes after midnight) for "What this changes".
/// - onToggle: picks or unpicks a key.
struct S3When: View {
    let picked: [String]
    let quietStart: Int
    let quietEnd: Int
    let onToggle: (String) -> Void

    var body: some View {
        S3Page {
            S3QuestionCount(3)
            S3Title(S3T.whenTitle, em: S3T.whenTitleEm)
            S3AirAbove()
            VStack(spacing: 7) {
                ForEach(Array(S3T.when.enumerated()), id: \.offset) { i, row in
                    S3Row(text: row.title, on: picked.contains(row.key), art: row.art, minHeight: 52, burst: true) { onToggle(row.key) }
                        .s3aRise(i)
                }
            }
            .padding(.top, 14)
            S3Changes(lines: lines, empty: S3T.pickSome)
                .padding(.top, 10)
                .animation(.easeOut(duration: 0.25), value: picked)
            S3AirBelow()
        }
    }

    private var lines: [String] {
        var out: [String] = []
        if picked.contains("night") || picked.contains("morning") {
            out.append(S3T.whenQuiet(S3Date.clock(quietStart), S3Date.clock(quietEnd)))
        }
        if picked.contains("bored") || picked.contains("stressed") || picked.contains("between") { out.append(S3T.whenBreath) }
        if picked.contains("stressed") { out.append(S3T.whenHelp) }
        return out
    }
}

// MARK: - Question 5: sleep

/// Question 5: two clocks and the night as a band on a noon-to-noon line that moves with them.
/// Quiet hours start half an hour before bed (the flow sets them when this page is answered).
/// Ports Android `S3Sleep` (UnrotSetup3Questions.kt).
/// - name: for the title ("Sam, when do you want to be asleep?"); may be empty.
/// - bed / wake: minutes after midnight, moved in 15-minute steps.
struct S3Sleep: View {
    let name: String
    @Binding var bed: Int
    @Binding var wake: Int
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        let len = ((wake - bed) % 1440 + 1440) % 1440
        S3Page {
            S3QuestionCount(4)
            S3Title(trimmed.isEmpty ? S3T.sleepTitle : S3T.sleepTitleName(trimmed), em: S3T.sleepTitleEm)
            S3AirAbove()
            // Apple's own time wheels, as in the Clock app's alarms (owner, 11 Dec: − / + was slow and
            // dragging was harder; the gold ball did not read as "wake up", so the clock is an alarm clock).
            VStack(spacing: 10) {
                wheel(art: "obj_moon", label: S3T.sleepBed, value: $bed).s3aRise(0)
                wheel(art: "obj_alarm", label: S3T.sleepWake, value: $wake).s3aRise(1)
            }
            .padding(.top, 14)
            HStack {
                ForEach(Array(["12", "18", "00", "06", "12"].enumerated()), id: \.offset) { i, h in
                    if i > 0 { Spacer(minLength: 0) }
                    Text(verbatim: h).font(.system(size: 11)).foregroundStyle(S3Color.ink3)
                }
            }
            .padding(.horizontal, 2).padding(.top, 20)
            .accessibilityHidden(true)
            band(len: len).padding(.top, 7)
            Text(verbatim: S3T.sleepLength(len)).font(.s3Display(19, weight: .regular)).foregroundStyle(S3Color.gold2)
                .frame(maxWidth: .infinity).padding(.top, 12)
            S3Changes(lines: [S3T.sleepQuiet(S3Date.clock(bed - 30)), S3T.sleepDay(S3Date.clock(wake))])
                .padding(.top, 14)
            S3AirBelow()
        }
    }

    /// One time as Apple's wheel: the hour and the minute spin, like setting an alarm.
    private func wheel(art: String, label: String, value: Binding<Int>) -> some View {
        let date = Binding<Date>(
            get: { Calendar.current.date(bySettingHour: value.wrappedValue / 60, minute: value.wrappedValue % 60, second: 0, of: Date()) ?? Date() },
            set: { d in
                let c = Calendar.current.dateComponents([.hour, .minute], from: d)
                let v = (c.hour ?? 0) * 60 + (c.minute ?? 0)
                if v != value.wrappedValue { S3Haptic.tick(); value.wrappedValue = v }
            })
        return HStack(spacing: 4) {
            VStack(spacing: 6) {
                Image(art).resizable().scaledToFit().frame(width: 38, height: 38).accessibilityHidden(true)
                S3Label(label, color: S3Color.ink2)
            }
            .frame(width: 110)
            DatePicker(label, selection: date, displayedComponents: .hourAndMinute)
                .datePickerStyle(.wheel)
                .labelsHidden()
                .environment(\.locale, Locale(identifier: "en_GB"))
                .frame(width: 190, height: 116).clipped()
                // The wheel's top and bottom rows fade out instead of being cut off.
                .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.28),
                                             .init(color: .black, location: 0.72), .init(color: .clear, location: 1)],
                                     startPoint: .top, endPoint: .bottom))
                .frame(maxWidth: .infinity)
        }
        .padding(.horizontal, 10).padding(.vertical, 4)
        .frame(maxWidth: .infinity)
        .s3Lit(radius: 20)
    }

    /// Noon to noon, so the night is one unbroken band in the middle, the moon and the clock at its ends.
    private func band(len: Int) -> some View {
        let left = Double((((bed - 720) % 1440) + 1440) % 1440) / 1440
        let width = Double(len) / 1440
        return GeometryReader { geo in
            let w = geo.size.width
            ZStack(alignment: .leading) {
                Capsule().fill(Color(red: 0.122, green: 0.122, blue: 0.141)).frame(height: 12)
                Capsule()
                    .fill(LinearGradient(colors: [Color(red: 0.169, green: 0.227, blue: 0.420), Color(red: 0.294, green: 0.290, blue: 0.502),
                                                  Color(red: 0.427, green: 0.353, blue: 0.541), S3Color.gold], startPoint: .leading, endPoint: .trailing))
                    .frame(width: max(12, min(w * width, w - w * left)), height: 12)
                    .offset(x: w * left)
                Image("obj_moon").resizable().scaledToFit().frame(width: 24, height: 24).offset(x: w * left - 12)
                Image("obj_alarm").resizable().scaledToFit().frame(width: 24, height: 24).offset(x: min(w - 12, w * (left + width)) - 12)
            }
            .frame(height: 28)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: bed)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: wake)
        }
        .frame(height: 28)
        .accessibilityHidden(true)
    }
}

// MARK: - Question 6: feel

/// Question 6: chips with brass objects, room for the person's own word, the pause line built live.
/// Ports Android `S3FeelStep` (UnrotSetup3Questions.kt).
/// - feel: the picked keys of `S3T.feel`.
/// - own: the person's own word (lowercase; empty when none).
/// - onToggle: picks or unpicks a key.
struct S3Feel: View {
    let feel: [String]
    @Binding var own: String
    let onToggle: (String) -> Void
    @State private var open = false
    @State private var draft = ""
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let ownWord = own.trimmingCharacters(in: .whitespaces)
        let words = S3T.feel.filter { feel.contains($0.key) && $0.key != "fine" }.map(\.word) + (ownWord.isEmpty ? [] : [ownWord])
        let line = words.isEmpty ? S3T.feelPauseEmpty : S3T.feelPause(words.prefix(2).joined(separator: S3T.and))
        S3Page {
            S3QuestionCount(5)
            S3Title(S3T.feelTitle, em: S3T.feelTitleEm)
            // An even grid of two columns, as on Android (S3FeelStep): every answer the same width.
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                ForEach(S3T.feel, id: \.key) { item in
                    S3GridChip(text: item.title, on: feel.contains(item.key), art: item.art) { onToggle(item.key) }
                }
                if !ownWord.isEmpty {
                    S3GridChip(text: ownWord, on: true, art: "obj_pencil") { own = "" }
                } else {
                    S3GridChip(text: S3T.ownWords, on: false, outline: true) { open.toggle() }
                }
            }
            .padding(.top, 20)
            if open && ownWord.isEmpty {
                S3Field(text: $draft, placeholder: S3T.feelOwnHint, max: 40, words: false, onDone: add) {
                    S3Chip(text: S3T.add, on: true) { add() }
                }
                .padding(.top, 12)
                .transition(.opacity)
            }
            // The pause line sits low, close to Next (the 2 Dec prototype); the chips fill the top.
            S3AirAbove()
            S3PauseCard(line: line, live: !words.isEmpty)
                .padding(.top, 20).padding(.bottom, 4)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: line)
        }
        .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: open)
    }

    private func add() {
        let v = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !v.isEmpty else { return }
        own = v.lowercased()
        draft = ""
        open = false
        S3Haptic.tick()
    }
}

// MARK: - Question 7: instead

/// Question 7: what to do instead: eight chips, the person's own entries (up to three, each with a brass
/// object chosen from a strip of eighteen), up to three lines of what the picks give back, and the pause
/// line built live. Ports Android `S3InsteadPicks` (UnrotSetup3Round4B.kt).
/// - picks: the picked keys of `S3T.instead`.
/// - own: the person's own entries, comma separated.
/// - ownIcons: one `S3T.ownIcons` key per own entry, in order.
/// - onToggle: picks or unpicks a key.
/// - onAdded: an own entry was added (the flow says "Love that.").
struct S3Instead: View {
    let picks: [String]
    @Binding var own: String
    @Binding var ownIcons: [String]
    let onToggle: (String) -> Void
    let onAdded: () -> Void
    @State private var open = false
    @State private var draft = ""
    @State private var icon = S3T.ownIcons[0].key
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var entries: [String] {
        own.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
    }

    private func art(at i: Int) -> String {
        let key = ownIcons.indices.contains(i) ? ownIcons[i] : "pencil"
        return S3T.ownIcons.first { $0.key == key }?.art ?? "obj_pencil"
    }

    var body: some View {
        let list = entries
        let backs = S3T.instead.filter { picks.contains($0.key) }.map(\.back).prefix(3)
        let words = S3T.instead.filter { picks.contains($0.key) }.map(\.action) + list.map { $0.lowercased() }
        let line = words.isEmpty ? S3T.insteadPauseEmpty : S3T.insteadLine(words.prefix(2).joined(separator: " · "))
        S3Page {
            S3QuestionCount(5)
            S3Title(S3T.insteadTitle, em: S3T.insteadTitleEm)
            S3Sub(S3T.insteadSub).padding(.top, 6)
            S3AirAbove()
            S3AFlow(spacing: 9) {
                ForEach(S3T.instead, id: \.key) { item in
                    S3Chip(text: item.title, on: picks.contains(item.key), art: item.art, burst: true) { onToggle(item.key) }
                }
                // Each own entry is a picked chip with its object; a tap takes it away again.
                ForEach(Array(list.enumerated()), id: \.offset) { i, word in
                    S3Chip(text: word, on: true, art: art(at: i)) { remove(i) }
                }
                if list.count < S3T.maxOwn {
                    S3Chip(text: S3T.own, on: open, outline: !open) { open.toggle() }
                }
            }
            .padding(.top, 16)
            if open && list.count < S3T.maxOwn {
                VStack(alignment: .leading, spacing: 8) {
                    S3Label(S3T.ownIcon, color: S3Color.ink3).padding(.top, 12)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(S3T.ownIcons, id: \.key) { item in iconButton(item.key, item.art) }
                        }
                        .padding(.vertical, 4)
                        .padding(.horizontal, 22)
                    }
                    // The strip runs to the screen's edges but starts in line with the page.
                    .padding(.horizontal, -22)
                    S3Field(text: $draft, placeholder: S3T.insteadOwnHint, max: 40, words: false, onDone: add) {
                        S3Chip(text: S3T.add, on: true) { add() }
                    }
                }
                .transition(.opacity)
            }
            if !backs.isEmpty {
                VStack(alignment: .leading, spacing: 4) {
                    ForEach(Array(backs.enumerated()), id: \.element) { i, back in
                        HStack(spacing: 8) {
                            S3AStar().fill(S3Color.gold).frame(width: 11, height: 11).accessibilityHidden(true)
                            Text(verbatim: back).font(.s3Display(15, weight: .regular)).foregroundStyle(S3Color.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .s3aRise(i)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.top, 14)
                .accessibilityElement(children: .combine)
            }
            S3PauseCard(line: line, live: !words.isEmpty)
                .padding(.top, 16)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: line)
            S3AirBelow()
            // Only until something is picked: then the reply line takes this place and would sit on top of it.
            if words.isEmpty {
                Text(verbatim: S3T.lastQuestion).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                    .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                    .padding(.top, 10).padding(.bottom, 2)
            }
        }
        .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: open)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: picks)
    }

    private func iconButton(_ key: String, _ art: String) -> some View {
        let on = key == icon
        return Button { S3Haptic.tick(); icon = key } label: {
            Image(art).resizable().scaledToFit().frame(width: 44, height: 44)
                .frame(width: 52, height: 52)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? S3Color.gold.opacity(0.16) : Color.white.opacity(0.04)))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(on ? S3Color.gold : Color.white.opacity(0.08), lineWidth: 1.5))
                .scaleEffect(on && !reduceMotion ? 1.04 : 1)
                .animation(reduceMotion ? nil : .spring(response: 0.25, dampingFraction: 0.5), value: on)
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: key))
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }

    private func add() {
        var v = String(draft.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40))
        v = v.replacingOccurrences(of: ",", with: " ").trimmingCharacters(in: .whitespaces)
        guard !v.isEmpty, entries.count < S3T.maxOwn else { return }
        let word = v.prefix(1).uppercased() + v.dropFirst()
        var icons = entries.indices.map { ownIcons.indices.contains($0) ? ownIcons[$0] : "pencil" }
        icons.append(icon)
        own = (entries + [word]).joined(separator: ", ")
        ownIcons = icons
        draft = ""
        open = false
        S3Haptic.tick()
        onAdded()
    }

    private func remove(_ i: Int) {
        var list = entries
        var icons = list.indices.map { ownIcons.indices.contains($0) ? ownIcons[$0] : "pencil" }
        guard list.indices.contains(i) else { return }
        list.remove(at: i); icons.remove(at: i)
        own = list.joined(separator: ", ")
        ownIcons = icons
    }
}

// MARK: - Here is where to start

/// "Here is where to start": every answer turned into what it changes, one card at a time, each marked
/// "Added to your plan". Only the cards the answers really gave: no score.
/// Ports Android `S3Answers` (UnrotSetup3Round3.kt).
/// - goals / whens / tried: the answers as picked.
/// - sleepSet / bed: whether the night page was answered, and the bedtime.
/// - quietStart / quietEnd: the quiet hours so far (minutes after midnight).
struct S3Answers: View {
    let goals: [String]
    let whens: [String]
    let tried: String
    let sleepSet: Bool
    let bed: Int
    let quietStart: Int
    let quietEnd: Int
    @State private var shown = 0
    @State private var began = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// (brass object, nil for the 18+ coin; title; line)
    private var cards: [(art: String?, title: String, line: String)] {
        var out: [(art: String?, title: String, line: String)] = []
        let quiet = S3T.anQuiet(S3Date.clock(quietStart), S3Date.clock(quietEnd))
        if sleepSet {
            out.append(("obj_moon", S3T.anAsleep(S3Date.clock(bed)), S3T.anAsleepBody(S3Date.clock(quietStart))))
        } else if whens.contains("night") || goals.contains("sleep") {
            out.append(("obj_moon", S3T.anNights, quiet))
        } else if whens.contains("morning") {
            out.append(("obj_bed", S3T.anMornings, quiet))
        }
        if goals.contains("adult") { out.append((nil, S3T.anAdult, S3T.anAdultBody)) }
        let hook = ["bored", "stressed", "between"].first { whens.contains($0) }
        let hookTitle: String
        switch hook {
        case "bored": hookTitle = S3T.anBored
        case "stressed": hookTitle = S3T.anStressed
        case "between": hookTitle = S3T.anBetween
        default: hookTitle = S3T.anAny
        }
        out.append(("obj_pause", hookTitle, S3T.anBreath))
        if tried == "many" { out.append(("obj_shield", S3T.anMany, S3T.anManyBody)) }
        else if tried == "few" { out.append(("obj_shield", S3T.anFew, S3T.anFewBody)) }
        return out
    }

    var body: some View {
        let all = cards
        S3Page {
            S3Title(S3T.answersTitle, em: S3T.answersTitleEm).padding(.top, 12)
            S3AirAbove()
            VStack(spacing: 10) {
                ForEach(Array(all.enumerated()), id: \.offset) { i, card in
                    let on = shown > i || reduceMotion
                    HStack(alignment: .top, spacing: 14) {
                        Group {
                            if let art = card.art {
                                Image(art).resizable().scaledToFit()
                            } else {
                                S3AdultEye(size: 46)
                            }
                        }
                        .frame(width: 46, height: 46)
                        .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 0) {
                            S3Label(card.title)
                            Text(verbatim: card.line).font(.s3Display(18, weight: .regular)).foregroundStyle(S3Color.ink)
                                .fixedSize(horizontal: false, vertical: true)
                                .padding(.top, 5)
                            HStack(spacing: 6) {
                                S3Tick(color: S3Color.gold2).frame(width: 11, height: 11)
                                Text(verbatim: S3T.answersAdded).font(.system(size: 12)).foregroundStyle(S3Color.gold2)
                            }
                            .padding(.top, 8)
                            .opacity(on ? 1 : 0)
                            .animation(reduceMotion ? nil : .easeOut(duration: 0.4).delay(0.4), value: on)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .padding(16)
                    .s3Lit(radius: 18)
                    .opacity(on ? 1 : 0)
                    .offset(y: on ? 0 : 14)
                    .animation(reduceMotion ? nil : .timingCurve(0.2, 0.7, 0.2, 1, duration: 0.6), value: on)
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(.top, 14)
            S3AirBelow()
        }
        .onAppear { arrive(all.count) }
        // The answers can change after the page first appears (going back, or a debug pre-fill): bring in the new cards too.
        .onChange(of: all.count) { n in arrive(n) }
    }

    /// One card after another: 0.3 s, then every 0.55 s, a tick each.
    private func arrive(_ count: Int) {
        if reduceMotion { shown = count; return }
        let from = min(shown, count)
        for i in from..<count {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3 + 0.55 * Double(i - from)) {
                if shown < i + 1 { shown = i + 1; S3Haptic.tick() }
            }
        }
    }
}

// MARK: - Your starting point (a guess only)

/// "Your starting point": a guess only (iPhone never reads usage), 60 to 480 minutes a day in
/// 30-minute steps, and the days of the year it comes to, counting. No usage card, no real numbers.
/// Ports Android `S3Start` (UnrotSetup3Round4B.kt) without the measured branch.
/// - minutes: the guess in minutes a day.
/// - onGuess: the person moved it (the flow marks the guess as set).
struct S3Start: View {
    @Binding var minutes: Int
    let onGuess: () -> Void
    @State private var shownDays: Double = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var days: Int { Int((Double(minutes) * 365 / 1440).rounded()) }

    var body: some View {
        S3Page {
            S3Title(S3T.startTitle, em: S3T.startTitleEm).padding(.top, 12)
            S3Sub(S3T.startSub).padding(.top, 6)
            S3AirAbove()
            VStack(spacing: 6) {
                Text(verbatim: S3T.startAboutDay(S3T.startHours(minutes)))
                    .font(.system(size: 40, weight: .light, design: .serif)).foregroundStyle(S3Color.gold2)
                    .multilineTextAlignment(.center).lineLimit(1).minimumScaleFactor(0.6)
                    .shadow(color: S3Color.gold.opacity(0.3), radius: 18)
                HStack(spacing: 4) {
                    S3ACount(value: shownDays)
                    Text(verbatim: S3T.startDays)
                }
                .font(.system(size: 13)).foregroundStyle(S3Color.ink2)
                .monospacedDigit()
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 14)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: "\(S3T.startAboutDay(S3T.startHours(minutes))). \(days) \(S3T.startDays)"))
            S3Scrubber(value: Binding(get: { Double(minutes) }, set: { raw in
                let v = max(60, min(480, Int((raw / 30).rounded()) * 30))
                if v != minutes { S3Haptic.tick(); minutes = v; onGuess() }
            }), in: 60...480, step: 30, label: S3T.startSlider, valueText: S3T.startAboutDay(S3T.startHours(minutes)))
            .padding(.top, 14)
            HStack {
                Text(verbatim: S3T.startHours(60))
                Spacer()
                Text(verbatim: S3T.startHours(480))
            }
            .font(.system(size: 12)).foregroundStyle(S3Color.ink3)
            .accessibilityHidden(true)
            S3Private(S3T.startPrivate).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 18)
            S3AirBelow()
        }
        .onAppear {
            if reduceMotion { shownDays = Double(days) } else { withAnimation(.easeOut(duration: 0.5)) { shownDays = Double(days) } }
        }
        .onChange(of: days) { d in
            if reduceMotion { shownDays = Double(d) } else { withAnimation(.easeOut(duration: 0.3)) { shownDays = Double(d) } }
        }
    }
}

// MARK: - The year

/// What a day adds up to: one line, then the number alone, counting up large with a soft gold glow, and
/// the year as 365 dots. The feed days light red, spread across the year; then every other one turns
/// gold: what halving it would give back. Always "about": it is a guess.
/// Ports Android `S3Year` (UnrotSetup3Round4B.kt).
/// - name: may be empty.
/// - minutes: the guess, minutes a day.
struct S3Year: View {
    let name: String
    let minutes: Int
    @State private var start: Date?
    @State private var finished = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var n: Int { min(365, max(0, Int((Double(minutes) * 365 / 1440).rounded()))) }
    private var half: Int { n / 2 }
    private var interval: Double { max(8, 1400 / Double(max(1, n))) }
    private let goldAt = 1900.0
    private var end: Double { goldAt + Double(half) * 30 + 300 }

    var body: some View {
        let lead = name.isEmpty ? S3T.yearLead(S3T.startHours(minutes)) : S3T.yearLeadNamed(name, S3T.startHours(minutes))
        let cols = 21, rows = 18
        let gap: CGFloat = 3.5
        let cell = (s3aPageWidth - gap * CGFloat(cols - 1)) / CGFloat(cols)
        S3Page {
            S3AirAbove()
            TimelineView(.animation(minimumInterval: 1 / 60, paused: finished || reduceMotion)) { context in
                let now: Double = {
                    if reduceMotion || finished { return end }
                    guard let start else { return 0 }
                    return min(end, context.date.timeIntervalSince(start) * 1000)
                }()
                let p = min(1, now / 1400)
                let counted = Int((Double(n) * (1 - pow(1 - p, 3))).rounded())
                VStack(alignment: .leading, spacing: 0) {
                    Text(verbatim: lead).font(.system(size: 17)).foregroundStyle(S3Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 16)
                    bigNumber(counted).padding(.top, 4)
                    dots(now: now, cell: cell, gap: gap, cols: cols)
                        .frame(height: cell * CGFloat(rows) + gap * CGFloat(rows - 1))
                        .padding(.top, 18)
                    Text(verbatim: S3T.yearEach).font(.system(size: 12)).foregroundStyle(S3Color.ink2).padding(.top, 6)
                    HStack(alignment: .lastTextBaseline, spacing: 16) {
                        legend("\(n)", S3T.yearLost, Color(red: 1, green: 0.604, blue: 0.565))
                        legend("\(half)", S3T.yearBack, S3Color.gold2)
                            .opacity(now >= goldAt ? 1 : 0)
                            .animation(reduceMotion ? nil : .easeOut(duration: 0.6), value: now >= goldAt)
                    }
                    .padding(.top, 14)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: S3T.yearSpoken(lead, n, half)))
            S3AirBelow()
        }
        .task {
            guard start == nil, !reduceMotion else { return }
            let at = Date()
            start = at
            // A light tick as the gold starts, then one on every eighth day turning: never a buzz per dot.
            try? await Task.sleep(nanoseconds: UInt64(goldAt * 1_000_000))
            for j in 0..<half {
                guard !Task.isCancelled else { return }
                if j % 8 == 0 { S3Haptic.tick() }
                try? await Task.sleep(nanoseconds: 30_000_000)
            }
            try? await Task.sleep(nanoseconds: 400_000_000)
            finished = true
        }
    }

    private func bigNumber(_ counted: Int) -> some View {
        let digits = max(1, String(n).count)
        let size = min(128, max(84, (s3aPageWidth - 128) / (CGFloat(digits) * 0.5)))
        return HStack(alignment: .lastTextBaseline, spacing: 8) {
            Text(verbatim: "\(counted)")
                .font(.system(size: size, weight: .light, design: .serif)).tracking(-0.045 * size)
                .foregroundStyle(S3Color.gold2).monospacedDigit()
                .lineLimit(1).minimumScaleFactor(0.5)
                .shadow(color: S3Color.gold.opacity(0.45), radius: 30)
            Text(verbatim: S3T.yearDays).font(.s3Display(22, weight: .regular)).foregroundStyle(S3Color.ink)
                .lineLimit(1).fixedSize()
        }
    }

    private func dots(now: Double, cell: CGFloat, gap: CGFloat, cols: Int) -> some View {
        let count = n, halfCount = half
        let red = min(count, max(0, Int(now / interval) + 1))
        let golds = now < goldAt ? 0 : min(halfCount, Int((now - goldAt) / 30) + 1)
        return Canvas { g, _ in
            // The dots fill in order from the first day, gold as one block (onboarding detail pass).
            let pick = Array(0..<count)
            let goldSet = pick.prefix(halfCount)
            var state = [Int](repeating: 0, count: 365)
            for i in 0..<red { state[pick[i]] = 1 }
            for d in goldSet.prefix(golds) { state[d] = 2 }
            let r = cell / 2
            for i in 0..<365 {
                let c = CGPoint(x: CGFloat(i % cols) * (cell + gap) + r, y: CGFloat(i / cols) * (cell + gap) + r)
                let inner = CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)
                let outer = inner.insetBy(dx: -r * 0.5, dy: -r * 0.5)
                switch state[i] {
                case 1:
                    g.fill(Path(ellipseIn: outer), with: .color(S3Color.ember.opacity(0.22)))
                    g.fill(Path(ellipseIn: inner), with: .color(S3Color.ember))
                case 2:
                    g.fill(Path(ellipseIn: outer), with: .color(S3Color.gold.opacity(0.25)))
                    g.fill(Path(ellipseIn: inner), with: .color(S3Color.gold))
                default:
                    g.fill(Path(ellipseIn: inner), with: .color(Color.white.opacity(0.08)))
                }
            }
        }
    }

    private func legend(_ number: String, _ text: String, _ color: Color) -> some View {
        HStack(alignment: .lastTextBaseline, spacing: 4) {
            Text(verbatim: number).font(.s3Display(18, weight: .regular))
            Text(verbatim: text).font(.system(size: 13))
        }
        .foregroundStyle(color)
    }
}

// MARK: - What it does to you

/// "What it does to you", one effect at a time: a brass object, the label (with "· yours" where the
/// person's own answers named it), one serif sentence, one line of what the study found, its source,
/// and the dots. The person's own come first. The adult card only when adult content is a goal.
/// Ports Android `S3Cost` (UnrotSetup3Polish.kt).
/// - index: the card showing (the flow's button walks it; Back walks it back).
/// - adult: show the adult content card (adult content is one of the person's goals).
/// - goals / whens / feel / feelOwn / sleepSet: tag the cards the person's own answers touch, and the mood line.
/// - onNext: a tap on the card goes on to the next one.
struct S3Cost: View {
    let index: Int
    let adult: Bool
    let goals: [String]
    let whens: [String]
    let feel: [String]
    let feelOwn: String
    let sleepSet: Bool
    let onNext: () -> Void
    @State private var shown: Int
    @State private var dir: CGFloat = 1
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    init(index: Int, adult: Bool, goals: [String], whens: [String], feel: [String], feelOwn: String, sleepSet: Bool, onNext: @escaping () -> Void) {
        self.index = index; self.adult = adult; self.goals = goals; self.whens = whens; self.feel = feel
        self.feelOwn = feelOwn; self.sleepSet = sleepSet; self.onNext = onNext
        _shown = State(initialValue: index)
    }

    private struct Frame {
        let art: String?
        let label: String
        let head: String
        let em: String
        let body: String
        let source: String
        let mine: Bool
    }

    private var frames: [Frame] {
        let own = feelOwn.trimmingCharacters(in: .whitespaces)
        let words = S3T.feel.filter { feel.contains($0.key) && $0.key != "fine" }.map(\.word) + (own.isEmpty ? [] : [own])
        let moodArt = S3T.feel.first { feel.contains($0.key) && $0.key != "fine" }?.art ?? "obj_broken"
        var all: [Frame] = []
        if adult {
            let c = S3T.costAdult
            all.append(Frame(art: nil, label: c.tab, head: c.head, em: c.em, body: c.body, source: c.source, mine: goals.contains("adult")))
        }
        let f = S3T.costFocus
        all.append(Frame(art: "obj_target", label: f.tab, head: f.head, em: f.em, body: f.body, source: f.source,
                         mine: whens.contains("between") || whens.contains("bored") || goals.contains("less")))
        let s = S3T.costSleep
        all.append(Frame(art: "obj_bed", label: s.tab, head: s.head, em: s.em, body: s.body, source: s.source,
                         mine: whens.contains("night") || sleepSet || goals.contains("sleep") || goals.contains("evenings")))
        let m = S3T.costMood
        all.append(Frame(art: moodArt, label: m.tab, head: words.isEmpty ? m.head : S3T.costMoodOwn(words.prefix(2).joined(separator: S3T.and)),
                         em: m.em, body: m.body, source: m.source, mine: !words.isEmpty))
        return all.filter(\.mine) + all.filter { !$0.mine }
    }

    var body: some View {
        let all = frames
        let k = max(0, min(all.count - 1, shown))
        let frame = all[k]
        S3Page {
            S3Label(S3T.costEye, color: S3Color.ember).frame(maxWidth: .infinity).padding(.top, 14)
            S3AirAbove()
            card(frame)
                .id(k)
                .transition(reduceMotion ? .opacity : .asymmetric(insertion: .offset(x: dir * 50).combined(with: .opacity),
                                                                  removal: .offset(x: -dir * 40).combined(with: .opacity)))
                .contentShape(Rectangle())
                .onTapGesture { if k < all.count - 1 { onNext() } }
                .accessibilityElement(children: .combine)
                .accessibilityAction(named: Text(verbatim: S3T.next)) { if k < all.count - 1 { onNext() } }
            S3AirBelow()
            HStack(spacing: 7) {
                ForEach(all.indices, id: \.self) { i in
                    Capsule().fill(i <= k ? S3Color.ember : Color.white.opacity(0.18))
                        .frame(width: i == k ? 18 : 6, height: 6)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 12).padding(.bottom, 10)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: k)
            .accessibilityHidden(true)
        }
        .onChange(of: index) { now in
            dir = now >= shown ? 1 : -1
            if now > shown { S3Haptic.tick() }
            if reduceMotion { shown = now } else { withAnimation(.easeOut(duration: 0.4)) { shown = now } }
        }
    }

    private func card(_ f: Frame) -> some View {
        VStack(spacing: 0) {
            ZStack {
                Circle()
                    .fill(RadialGradient(colors: [S3Color.ember.opacity(0.16), S3Color.gold.opacity(0.06), .clear],
                                         center: .center, startRadius: 0, endRadius: 104))
                    .frame(width: 208, height: 208)
                if let art = f.art {
                    Image(art).resizable().scaledToFit().frame(width: 140, height: 140)
                } else {
                    S3AdultEye(size: 130)
                }
            }
            .frame(width: 168, height: 168)
            .accessibilityHidden(true)
            HStack(spacing: 6) {
                S3Label(f.label, color: S3Color.ink3)
                if f.mine { S3Label(S3T.costYours, color: S3Color.ember) }
            }
            .padding(.top, 14)
            S3Title(f.head, em: f.em, center: true)
                .frame(maxWidth: 320)
                .padding(.top, 8)
            S3Sub(f.body, center: true)
                .frame(maxWidth: 300)
                .padding(.top, 12)
            Text(verbatim: f.source).font(.system(size: 12)).foregroundStyle(S3Color.ink2)
                .multilineTextAlignment(.center)
                .padding(.top, 22)
        }
        .frame(maxWidth: .infinity)
    }
}
