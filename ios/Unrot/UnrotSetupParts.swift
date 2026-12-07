import Combine
import SwiftUI

/*
 * Reusable pieces of the iPhone setup, moved here from UnrotOnboarding.swift when the flow was
 * rebuilt as setup v3 (3 Dec). Page views in UnrotSetup3Pages*.swift may wrap any of these.
 * Some still show text through Localizable.strings keys (u.ob.*, u.op.*): those keys already
 * have their Arabic twins, so they may stay.
 */

/// Hold to commit: a ring fills while the finger stays down (VoiceOver: a plain button).
struct HoldButton: View {
    @Binding var done: Bool
    let onDone: () -> Void
    @State private var pressing = false
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    var body: some View {
        ZStack {
            Capsule().fill(UPalette.toolFill)
            GeometryReader { geo in
                Capsule().fill(UPalette.goldFill)
                    .frame(width: pressing || done ? geo.size.width : 0)
                    .animation(pressing ? .linear(duration: 1.6) : .easeOut(duration: 0.2), value: pressing)
            }
            .clipShape(Capsule())
            Text(done ? "u.ob.pledge.done" : "u.ob.pledge.hold")
                .font(.headline.weight(.heavy))
                .foregroundStyle(pressing || done ? UPalette.onGold : UPalette.ink)
        }
        .frame(height: 56)
        .contentShape(Capsule())
        .onLongPressGesture(minimumDuration: 1.6, maximumDistance: 40) {
            done = true
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            onDone()
        } onPressingChanged: { pressing = $0 }
        .accessibilityElement()
        .accessibilityLabel(Text("u.ob.pledge.hold"))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { done = true; onDone() }
    }
}

/// An urge rises, peaks and falls.
private struct WaveShape: Shape {
    func path(in rect: CGRect) -> Path {
        var p = Path()
        p.move(to: UnrotWaveRide.point(0, in: rect))
        for i in 1...60 { p.addLine(to: UnrotWaveRide.point(Double(i) / 60, in: rect)) }
        return p
    }
}

// MARK: - Hands-on scenes of the first run

private func sceneHead(_ eyebrow: LocalizedStringKey, _ title: LocalizedStringKey, _ sub: LocalizedStringKey? = nil) -> some View {
    VStack(alignment: .leading, spacing: 8) {
        Text(eyebrow).font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase).foregroundStyle(UPalette.goldLight)
        Text(title).font(.s3Display(30)).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            .accessibilityAddTraits(.isHeader)
        if let sub { Text(sub).font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true) }
    }
    .padding(.bottom, 6)
}

/// Ride the wave by holding: a light travels up the urge, over its peak and down. Letting go
/// early sends it back, as in the app's Breathe. VoiceOver gets one plain action.
struct UnrotWaveRide: View {
    @State private var progress: Double = 0
    @State private var holding = false
    @State private var passed = false
    @State private var letGo = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let seconds = 6.0
    private let tick = Timer.publish(every: 1.0 / 30, on: .main, in: .common).autoconnect()

    static func point(_ t: Double, in r: CGRect) -> CGPoint {
        // A skewed bell: fast rise, slower fall.
        let x = r.minX + r.width * t
        let h = pow(sin(.pi * pow(t, 0.72)), 2)
        return CGPoint(x: x, y: r.maxY - 8 - (r.height - 20) * h)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            GeometryReader { geo in
                let r = CGRect(origin: .zero, size: geo.size)
                ZStack(alignment: .topLeading) {
                    WaveShape().stroke(Color.white.opacity(0.14), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    WaveShape().trim(from: 0, to: progress).stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    let at = Self.point(progress, in: r)
                    Circle().fill(UPalette.goldLight).frame(width: 18, height: 18)
                        .shadow(color: UPalette.gold.opacity(0.8), radius: holding ? 14 : 6)
                        .position(at)
                }
            }
            .frame(height: 150)
            .accessibilityHidden(true)
            Text(passed ? "u.ob.wave.passed" : (letGo ? "u.ob.wave.again" : "u.ob.wave.hold"))
                .font(.headline).foregroundStyle(passed ? UPalette.goldLight : UPalette.ink)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, minHeight: 84)
                .padding(.horizontal, 14)
                .background(holding ? UPalette.gold.opacity(0.16) : UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(holding ? 0.7 : 0.3)) }
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 0)
                    .onChanged { _ in if !passed && !holding { holding = true; letGo = false } }
                    .onEnded { _ in if !passed { holding = false; letGo = progress > 0.04 } })
                .accessibilityAddTraits(.isButton)
                .accessibilityAction { progress = 1; passed = true }
        }
        .onReceive(tick) { _ in
            guard !passed else { return }
            if holding {
                progress = min(1, progress + 1 / (30 * (reduceMotion ? 2 : seconds)))
                if progress >= 1 {
                    passed = true; holding = false
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                }
            } else if progress > 0 {
                progress = max(0, progress - 1 / 20)
            }
        }
    }
}

/// The first trick, in the hand: a feed with no last post.
struct UnrotEndlessFeed: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(1...3000, id: \.self) { n in
                        HStack(spacing: 10) {
                            Circle().fill(Color.white.opacity(0.14)).frame(width: 30, height: 30)
                            VStack(alignment: .leading, spacing: 5) {
                                Text("u.ob.feed.post \(n)").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.ink)
                                Capsule().fill(Color.white.opacity(0.12)).frame(width: CGFloat(70 + (n * 37) % 90), height: 6)
                            }
                            Spacer(minLength: 0)
                        }
                        .padding(10)
                        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
                .padding(10)
            }
            .frame(height: 170)
            .background(Color(red: 0.05, green: 0.05, blue: 0.06), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            Text("u.ob.feed.try").font(.footnote).foregroundStyle(UPalette.dim)
        }
    }
}

/// One trick; a tap turns it over to Unrot's answer.
struct UnrotTrickCard: View {
    let index: Int
    @State private var answered = false

    var body: some View {
        Button { withAnimation(.easeInOut(duration: 0.25)) { answered = true } } label: {
            HStack(alignment: .top, spacing: 12) {
                Text(verbatim: "\(index)").font(.s3Display(20, weight: .bold)).foregroundStyle(answered ? UPalette.onGold : UPalette.goldLight)
                    .frame(width: 34, height: 34)
                    .background { if answered { Circle().fill(UPalette.goldFill) } else { Circle().strokeBorder(UPalette.gold.opacity(0.6), lineWidth: 1.5) } }
                VStack(alignment: .leading, spacing: 4) {
                    Text(uKey("u.ob.trick", index)).font(.headline).foregroundStyle(UPalette.ink)
                    Text(uKey("u.ob.trick", "\(index).body")).font(.footnote).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                    if answered {
                        Text(uKey("u.ob.trick", "\(index).answer")).font(.footnote.weight(.semibold))
                            .foregroundStyle(UPalette.goldLight).fixedSize(horizontal: false, vertical: true)
                            .transition(.opacity)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(answered ? UPalette.gold.opacity(0.45) : UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
    }
}
/// The idea of the whole app, done by hand: a feed that never stops, until the glass is over it.
struct UnrotGlassOverFeedScene: View {
    @State private var covered = false
    @State private var lid: CGFloat = 1
    @State private var frozen: Double? = nil
    @State private var blink = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func cover(at phase: Double) {
        guard !covered else { return }
        covered = true; frozen = phase
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        if reduceMotion { lid = 0 } else { withAnimation(.spring(response: 0.8, dampingFraction: 0.6)) { lid = 0 } }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            sceneHead("u.ob.gl.eyebrow", covered ? "u.ob.gl.doneTitle" : "u.ob.gl.title", covered ? "u.ob.gl.doneBody" : "u.ob.gl.body")
            TimelineView(.animation(paused: covered || reduceMotion)) { context in
                let phase = frozen ?? context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 5.2) / 5.2
                ZStack(alignment: .bottom) {
                    feed(phase)
                        .frame(width: 124, height: 160)
                        .background(Color(red: 0.05, green: 0.05, blue: 0.06))
                        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
                        .opacity(1 - 0.55 * Double(1 - lid))
                        .padding(.bottom, 62)
                    // The dome is wider than a small iPhone's column: drawn over it, so it never widens the page.
                    Color.clear.frame(height: 400)
                        .overlay { Image("glass_dome").resizable().scaledToFit().frame(width: 400, height: 400) }
                        .offset(y: 84 - 190 * lid)
                        .allowsHitTesting(false)
                    if !covered {
                        Text("u.ob.gl.pull").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                            .opacity(blink ? 1 : 0.45)
                    }
                }
                .frame(maxWidth: .infinity).frame(height: 430)
                // The raised dome reached up over the title and its line; it now waits above the
                // scene's top edge, still free to spill sideways and below.
                .mask { Rectangle().padding(.horizontal, -120).padding(.bottom, -160) }
                .contentShape(Rectangle())
                .onTapGesture { cover(at: phase) }
                .gesture(DragGesture(minimumDistance: 5).onChanged { if $0.translation.height > 5 { cover(at: phase) } })
                .accessibilityElement()
                .accessibilityLabel(Text("u.ob.gl.pull"))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction { cover(at: phase) }
            }
        }
        .onAppear { if !reduceMotion { withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) { blink = true } } }
    }

    private func feed(_ phase: Double) -> some View {
        VStack(spacing: 7) {
            ForEach(0..<9, id: \.self) { n in
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .fill(Color(hue: Double((n * 47) % 100) / 100, saturation: 0.35, brightness: 0.5))
                    .frame(height: 72)
                    .overlay(alignment: .bottomLeading) { Capsule().fill(.white.opacity(0.5)).frame(width: 50, height: 5).padding(8) }
            }
        }
        .padding(.horizontal, 8)
        .offset(y: 250 - CGFloat(phase) * 474)
    }
}

/// The tree a day, before it ever happens: one day from seed to planted, then its three rules.
struct UnrotTreeADayScene: View {
    private let day = [("tree_soil", 1), ("tree_sapling", 2), ("tree_lemon", 3), ("tree_lemon", 4)]
    private let rules = [("tree_dry", "dry"), ("glass_gold", "crack"), ("tree_pine", "grows")]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                Text("u.ob.ch.helps").font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase).foregroundStyle(UPalette.goldLight)
                (Text("u.ob.trees.title1").foregroundColor(UPalette.ink) + Text(verbatim: " ")
                    + Text("u.ob.trees.title2").foregroundColor(UPalette.goldLight))
                    .font(.s3Display(30)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
            }
            .padding(.bottom, 4)
            HStack(alignment: .top, spacing: 8) {
                ForEach(day, id: \.1) { item in
                    let planted = item.1 == 4
                    VStack(spacing: 6) {
                        Image(item.0).resizable().scaledToFit().frame(height: 62)
                            .frame(maxWidth: .infinity).frame(height: 76)
                            .background(planted ? UPalette.gold.opacity(0.14) : UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay {
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .strokeBorder(planted ? UPalette.gold : UPalette.cardLine, lineWidth: planted ? 1.5 : 1)
                            }
                            .accessibilityHidden(true)
                        VStack(spacing: 0) {
                            Text(uKey("u.ob.trees.t", item.1)).font(.caption.weight(.bold))
                                .foregroundStyle(planted ? UPalette.goldLight : UPalette.ink)
                            Text(uKey("u.ob.trees.s", item.1)).font(.caption2).foregroundStyle(UPalette.dim)
                        }
                        .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.8)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(.bottom, 4)
            ForEach(rules, id: \.1) { item in
                UCard(padding: 12) {
                    HStack(spacing: 12) {
                        Image(item.0).resizable().scaledToFit().frame(width: 56, height: 56)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(uKey("u.ob.trees.", item.1)).font(.headline).foregroundStyle(UPalette.goldLight)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(uKey("u.ob.trees.", item.1 + ".body")).font(.footnote).foregroundStyle(UPalette.ink.opacity(0.85))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
    }
}

/// See it work: four short demos in a pager, the adult page first. Each is a small painted
/// picture of what happens, with three numbered steps; the step happening now is lit.
struct UnrotSeeItWork: View {
    static let pages = 4
    @Binding var page: Int
    @State private var lit = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 10) {
            TabView(selection: $page) {
                ForEach(0..<Self.pages, id: \.self) { index in
                    ScrollView {
                        demo(index)
                            .padding(.horizontal, 22).padding(.top, 18)
                            .frame(maxWidth: 560).frame(maxWidth: .infinity)
                    }
                    .scrollIndicators(.hidden)
                    .tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            HStack(spacing: 6) {
                ForEach(0..<Self.pages, id: \.self) { i in
                    Capsule().fill(i == page ? UPalette.gold : Color.white.opacity(0.18))
                        .frame(width: i == page ? 22 : 8, height: 8)
                }
            }
            .accessibilityHidden(true)
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: page)
        .onChange(of: page) { _ in lit = 0 }
        .task {
            // The legend walks through the three steps by itself, slowly.
            guard !reduceMotion else { return }
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_800_000_000)
                withAnimation(.easeInOut(duration: 0.3)) { lit = (lit + 1) % 3 }
            }
        }
    }

    private func demo(_ index: Int) -> some View {
        let n = index + 1
        let total = Self.pages
        return VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 8) {
                Text("u.ob.demo.of \(n) \(total)").font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
                (Text(uKey("u.ob.demo.", "\(n).a")).foregroundColor(UPalette.ink) + Text(verbatim: " ")
                    + Text(uKey("u.ob.demo.", "\(n).b")).foregroundColor(UPalette.goldLight))
                    .font(.s3Display(30)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
            }
            scene(index)
                .frame(maxWidth: .infinity)
                .frame(height: 250)
                .background(Color(red: 0.05, green: 0.05, blue: 0.06), in: RoundedRectangle(cornerRadius: 26, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
                .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                .padding(.horizontal, 18)
                .accessibilityElement(children: .combine)
            VStack(alignment: .leading, spacing: 8) {
                ForEach(1...3, id: \.self) { s in
                    let now = s - 1 == lit || reduceMotion
                    HStack(spacing: 10) {
                        Text(verbatim: "\(s)").font(.footnote.weight(.bold))
                            .foregroundStyle(now ? UPalette.onGold : UPalette.goldLight)
                            .frame(width: 26, height: 26)
                            .background { if now { Circle().fill(UPalette.goldFill) } else { Circle().strokeBorder(UPalette.gold.opacity(0.6), lineWidth: 1.5) } }
                        Text(uKey("u.ob.demo.", "\(n).s\(s)")).font(.subheadline.weight(now ? .semibold : .regular))
                            .foregroundStyle(UPalette.ink.opacity(now ? 1 : 0.6))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }

    @ViewBuilder private func scene(_ index: Int) -> some View {
        switch index {
        case 0: closedPage
        case 1: feedClosed
        case 2: breathFirst
        default: night
        }
    }

    /// The calm page that comes up instead of an adult page.
    private var closedPage: some View {
        VStack(spacing: 0) {
            Text("u.ob.demo.browser").font(.caption2).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity).padding(.vertical, 7)
                .background(Color.white.opacity(0.06))
            Spacer(minLength: 0)
            VStack(spacing: 8) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 46, height: 46)
                    .frame(width: 70, height: 70)
                    .overlay { Circle().strokeBorder(UPalette.gold.opacity(0.75), lineWidth: 2) }
                    .accessibilityHidden(true)
                Text("u.ob.demo.closed").font(.s3Display(19)).foregroundStyle(UPalette.ink)
                Text("u.ob.demo.wave").font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                Text("u.ob.demo.breathe").font(.caption.weight(.bold)).foregroundStyle(UPalette.goldLight)
                    .padding(.horizontal, 14).padding(.vertical, 7)
                    .background(UPalette.gold.opacity(0.16), in: Capsule())
            }
            .padding(.horizontal, 16)
            Spacer(minLength: 0)
        }
    }

    /// A feed app opened: the feed is closed, with the person's own note.
    private var feedClosed: some View {
        VStack(spacing: 10) {
            Text("u.ob.demo.tabs").font(.caption2).foregroundStyle(Color.white.opacity(0.55)).padding(.top, 14)
            Spacer(minLength: 0)
            VStack(spacing: 6) {
                Image("obj_hand").resizable().scaledToFit().frame(width: 50, height: 50).accessibilityHidden(true)
                Text("u.ob.demo.feedClosed").font(.headline).foregroundStyle(UPalette.ink)
                Text("u.ob.demo.note").font(.s3Display(.footnote)).foregroundStyle(UPalette.goldLight)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .padding(14)
            .frame(maxWidth: .infinity)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
            .padding(.horizontal, 16)
            Spacer(minLength: 0)
        }
    }

    /// A wait before a chosen app: a breath, and closing is the big button.
    private var breathFirst: some View {
        VStack(spacing: 8) {
            Spacer(minLength: 0)
            ZStack {
                Circle().stroke(Color.white.opacity(0.12), lineWidth: 6)
                Circle().trim(from: 0, to: 0.6).stroke(UPalette.gold, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Text(verbatim: "8").font(.s3Display(28)).foregroundStyle(UPalette.ink)
            }
            .frame(width: 78, height: 78)
            .accessibilityHidden(true)
            Text("u.ob.demo.breatheIn").font(.s3Display(17)).foregroundStyle(UPalette.ink)
            // The screen's one gold button is below; the demo's own button stays a quiet tint.
            Text("u.ob.demo.closeIt").font(.caption.weight(.heavy)).foregroundStyle(UPalette.goldLight)
                .frame(maxWidth: .infinity).padding(.vertical, 9)
                .background(UPalette.gold.opacity(0.2), in: Capsule())
                .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.6)) }
                .padding(.horizontal, 30)
            Text("u.ob.demo.openAnyway").font(.caption2).foregroundStyle(UPalette.dim)
            Spacer(minLength: 0)
        }
    }

    /// Quiet hours: the chosen apps sleep till morning.
    private var night: some View {
        VStack(spacing: 8) {
            Spacer(minLength: 0)
            Image("obj_moon").resizable().scaledToFit().frame(width: 58, height: 58).accessibilityHidden(true)
            Text("u.ob.demo.quiet").font(.headline).foregroundStyle(UPalette.night)
            Text("u.ob.demo.asleep").font(.footnote).foregroundStyle(UPalette.night.opacity(0.85)).multilineTextAlignment(.center)
            Text("u.ob.demo.note").font(.s3Display(.footnote)).foregroundStyle(UPalette.night)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(LinearGradient(colors: [Color(red: 0.08, green: 0.08, blue: 0.16), Color(red: 0.04, green: 0.04, blue: 0.07)],
                                   startPoint: .top, endPoint: .bottom))
    }
}

/// The first weeks, as a line with four stops. Nothing is promised.
struct UnrotExpectScene: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            sceneHead("u.ob.expect.eyebrow", "u.ob.expect.title", "u.ob.expect.body")
            ForEach(1...4, id: \.self) { i in
                HStack(alignment: .top, spacing: 14) {
                    VStack(spacing: 0) {
                        Circle().fill(i == 1 ? UPalette.gold : Color.clear).frame(width: 14, height: 14)
                            .overlay { Circle().strokeBorder(UPalette.gold, lineWidth: 2) }
                        if i < 4 { Rectangle().fill(UPalette.gold.opacity(0.3)).frame(width: 2).frame(maxHeight: .infinity) }
                    }
                    .padding(.top, 3)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(uKey("u.ob.expect.", i)).font(.headline).foregroundStyle(UPalette.goldLight)
                        Text(uKey("u.ob.expect.", "\(i).body")).font(.subheadline).foregroundStyle(UPalette.ink.opacity(0.85))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.bottom, 20)
                }
                .accessibilityElement(children: .combine)
            }
            .padding(.top, 6)
        }
    }
}


/// The first screen a new person sees, the same act as on Android: only the earth and a glowing
/// seed. They pull the seed down, the glass comes down over it, a sprout comes up, and one line
/// says what the whole app is. Then the questions start.
struct UnrotPlantOpening: View {
    let onDone: () -> Void

    @State private var planted = false
    @State private var drop: CGFloat = 0      // 0 = the seed waits above the earth, 1 = it is in the soil
    @State private var lid: CGFloat = 1       // 1 = the glass is away above, 0 = it has closed
    @State private var sprout: CGFloat = 0
    @State private var grown = false
    @State private var bob = false
    @State private var hand = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func plant() {
        guard !planted else { return }
        planted = true
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        if reduceMotion {
            drop = 1; lid = 0; sprout = 1; grown = true
            return
        }
        withAnimation(.easeInOut(duration: 0.65)) { drop = 1 }
        // The glass comes down and settles over the seed, then the sprout shows.
        withAnimation(.spring(response: 0.9, dampingFraction: 0.62).delay(0.9)) { lid = 0 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.1) {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            withAnimation(.easeInOut(duration: 1.2)) { sprout = 1 }
            withAnimation(.easeInOut(duration: 0.6)) { grown = true }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 8) {
                Text(grown ? "u.op.grownTitle" : "u.op.title").font(.s3Display(31)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
                Text(grown ? "u.op.grownBody" : "u.op.sub").font(.subheadline).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, minHeight: 104, alignment: .top)
            .id(grown).transition(.opacity)
            // The painting is wider than the text column on a small iPhone; it must not widen the page.
            Color.clear.overlay { jar }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 6).onChanged { if $0.translation.height > 6 { plant() } })
                .accessibilityHidden(true)
            // Once it is in, the seed is today's seed: the day it grows through, and the way on.
            if grown { UnrotSeedDayLine().padding(.bottom, 18).transition(.opacity) }
            VStack(spacing: 8) {
                if grown {
                    UGoldButton(title: "u.op.go", wide: true, action: onDone)
                } else {
                    UGoldButton(title: "u.op.plant", wide: true, action: plant).disabled(planted)
                    Button(action: onDone) {
                        Text("u.op.skip").font(.subheadline.weight(.semibold))
                            .multilineTextAlignment(.center)
                            .foregroundStyle(UPalette.goldLight)
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(UPressStyle())
                }
            }
            .frame(minHeight: 58)
        }
        .padding(.horizontal, 24).padding(.top, 40).padding(.bottom, 16)
        .frame(maxWidth: 560)
        .frame(maxWidth: .infinity)
        .background {
            RadialGradient(colors: [UPalette.gold.opacity(planted ? 0.20 : 0.10), .clear], center: .center, startRadius: 0, endRadius: 340)
                .ignoresSafeArea()
        }
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.4).repeatForever(autoreverses: true)) { bob = true }
            withAnimation(.easeInOut(duration: 1.5).repeatForever(autoreverses: false).delay(0.8)) { hand = true }
        }
    }

    /// The jar in two pieces: the base with bare soil, and the glass that arrives from above.
    private var jar: some View {
        let side: CGFloat = 380
        let edge = RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: side * 0.5)
        return ZStack(alignment: .top) {
            // Only the earth and its stand: everything above the soil is cut away.
            Image("glass_base").resizable().scaledToFit()
                .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .clear, location: 0.53),
                                             .init(color: .black, location: 0.62), .init(color: .black, location: 1)],
                                     startPoint: .top, endPoint: .bottom))
                .mask(edge)
            // The seed: a small light that falls a short way into the soil.
            ZStack {
                Circle().fill(RadialGradient(colors: [Color(red: 0.973, green: 0.910, blue: 0.753).opacity(0.55), .clear],
                                             center: .center, startRadius: 0, endRadius: 46)).frame(width: 92, height: 92)
                Ellipse().fill(LinearGradient(colors: [Color(red: 0.973, green: 0.910, blue: 0.753), Color(red: 0.773, green: 0.604, blue: 0.310)],
                                              startPoint: .top, endPoint: .bottom)).frame(width: 20, height: 30)
            }
            .scaleEffect(1 - 0.55 * drop)
            .offset(y: side * 0.30 + side * 0.21 * drop + (planted ? 0 : (bob ? 6 : 0)))
            .opacity(Double(1 - drop) * Double(min(1, max(0, (lid - 0.5) * 2))))
            Image("glass_dome").resizable().scaledToFit()
                .offset(y: -side * 0.5 * lid)
                .opacity(Double(min(1, max(0, (1 - lid) * 2.4)) * (1 - sprout)))
            Image("glass_seed").resizable().scaledToFit().mask(edge).opacity(Double(sprout))
            // One hint only, for the one movement that is not a button: the finger pulls the seed down.
            if !planted && !reduceMotion {
                Image("obj_point").resizable().scaledToFit().frame(width: 54, height: 54)
                    .shadow(color: .black.opacity(0.5), radius: 4, y: 4)
                    .offset(x: 30, y: side * 0.36 + (hand ? 78 : 0))
                    .opacity(hand ? 0 : 0.95)
                    .accessibilityHidden(true)
            }
        }
        .frame(width: side, height: side)
        .offset(y: bob ? -4 : 0)
    }
}

/// Today's seed, across one day: a mark at the start (now), then 9 am, 1 pm, 6 pm and tonight.
struct UnrotSeedDayLine: View {
    private let stops: [(LocalizedStringKey, CGFloat)] = [("u.op.day.9", 0.30), ("u.op.day.13", 0.52), ("u.op.day.18", 0.76), ("u.op.day.night", 0.95)]
    private let now: CGFloat = 0.06

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            ZStack(alignment: .topLeading) {
                Capsule().fill(Color.white.opacity(0.12)).frame(height: 4).offset(y: 6)
                Capsule().fill(UPalette.gold).frame(width: w * now, height: 4).offset(y: 6)
                Circle().fill(UPalette.goldLight).frame(width: 16, height: 16)
                    .shadow(color: UPalette.gold.opacity(0.8), radius: 6)
                    .position(x: w * now, y: 8)
                ForEach(stops, id: \.1) { stop in
                    Circle().fill(Color.white.opacity(0.35)).frame(width: 6, height: 6).position(x: w * stop.1, y: 8)
                    Text(stop.0).font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim).fixedSize()
                        .position(x: w * stop.1, y: 30)
                }
            }
        }
        .frame(height: 40)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel(Text("u.op.day.a11y"))
    }
}

// MARK: - The shared look of the setup (prototype v89, design/unlure-onboarding-premium-2026-11-29)

/// A brass object on its lit stone plate. The painted objects lose their detail small and loose,
/// so in the setup they are never under 56 points and always sit on this plate. Trees stay bare.
struct UStoneWell: View {
    let art: String
    var size: CGFloat = 56

    var body: some View {
        let side = max(56, size)
        if art.hasPrefix("tree_") || art.hasPrefix("glass_") {
            Image(art).resizable().scaledToFit().frame(width: side, height: side).accessibilityHidden(true)
        } else {
            Image(art).resizable().scaledToFit()
                .frame(width: side * 0.86, height: side * 0.86)
                .shadow(color: .black.opacity(0.6), radius: 3, y: 3)
                .frame(width: side, height: side)
                .background {
                    RoundedRectangle(cornerRadius: side * 0.31, style: .continuous)
                        .fill(LinearGradient(colors: [Color(red: 0.173, green: 0.169, blue: 0.161), Color(red: 0.086, green: 0.086, blue: 0.090),
                                                      Color(red: 0.063, green: 0.063, blue: 0.067)], startPoint: .top, endPoint: .bottom))
                        .overlay {
                            RoundedRectangle(cornerRadius: side * 0.31, style: .continuous)
                                .strokeBorder(LinearGradient(colors: [Color(red: 1, green: 0.94, blue: 0.82).opacity(0.22), .clear, .black.opacity(0.4)],
                                                             startPoint: .top, endPoint: .bottom), lineWidth: 1)
                        }
                        .shadow(color: .black.opacity(0.7), radius: 8, y: 6)
                }
                .accessibilityHidden(true)
        }
    }
}

/// The main button of the setup: the gold pill with a slow sheen crossing it.
struct USetupCta: View {
    let title: LocalizedStringKey
    var wide = true
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.isEnabled) private var enabled

    var body: some View {
        Button(action: action) {
            Text(title).font(.headline.weight(.semibold))
                .multilineTextAlignment(.center)
                .foregroundStyle(UPalette.onGold)
                .padding(.horizontal, 24).padding(.vertical, 14)
                .frame(maxWidth: wide ? .infinity : nil, minHeight: 58)
                .background(LinearGradient(colors: [Color(red: 0.949, green: 0.843, blue: 0.612), Color(red: 0.859, green: 0.706, blue: 0.416)],
                                           startPoint: .top, endPoint: .bottom), in: Capsule())
                .overlay {
                    if enabled && !reduceMotion {
                        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
                            GeometryReader { geo in
                                // Crosses in about a second, then rests for five.
                                let t = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 6.5)
                                if t < 1.2 {
                                    LinearGradient(colors: [.clear, .white.opacity(0.5), .clear], startPoint: .leading, endPoint: .trailing)
                                        .frame(width: geo.size.width * 0.28)
                                        .rotationEffect(.degrees(15))
                                        .offset(x: CGFloat(t / 1.2) * geo.size.width * 1.6 - geo.size.width * 0.45)
                                }
                            }
                        }
                        .clipShape(Capsule())
                        .allowsHitTesting(false)
                    }
                }
                .overlay { Capsule().strokeBorder(Color.white.opacity(0.35), lineWidth: 1).blendMode(.overlay) }
                .shadow(color: UPalette.gold.opacity(0.35), radius: 16, y: 8)
        }
        .buttonStyle(UPressStyle())
    }
}

/// The lit stage behind a jar: a lamp beam, a warm glow, light on the floor and a few slow motes.
struct USetupStage<Content: View>: View {
    var tint: Color = UPalette.gold
    @ViewBuilder var content: Content
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                Canvas { g, size in
                    let time = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
                    let breath = 0.5 + 0.5 * sin(time * .pi / 2)
                    let w = size.width, h = size.height, cx = w / 2
                    var beam = Path()
                    beam.move(to: CGPoint(x: cx - w * 0.07, y: 0)); beam.addLine(to: CGPoint(x: cx + w * 0.07, y: 0))
                    beam.addLine(to: CGPoint(x: cx + w * 0.46, y: h * 0.92)); beam.addLine(to: CGPoint(x: cx - w * 0.46, y: h * 0.92)); beam.closeSubpath()
                    g.fill(beam, with: .linearGradient(Gradient(colors: [tint.opacity(0.16 + 0.05 * breath), tint.opacity(0.04), .clear]),
                                                       startPoint: CGPoint(x: cx, y: 0), endPoint: CGPoint(x: cx, y: h * 0.92)))
                    let glow = CGRect(x: cx - w * 0.52, y: h * 0.52 - w * 0.52, width: w * 1.04, height: w * 1.04)
                    g.fill(Path(ellipseIn: glow), with: .radialGradient(Gradient(colors: [tint.opacity(0.34 + 0.10 * breath), tint.opacity(0.10), .clear]),
                                                                        center: CGPoint(x: cx, y: h * 0.52), startRadius: 0, endRadius: w * 0.52))
                    let floor = CGRect(x: cx - w * 0.36, y: h * 0.84, width: w * 0.72, height: h * 0.12)
                    g.fill(Path(ellipseIn: floor), with: .radialGradient(Gradient(colors: [tint.opacity(0.30 + 0.08 * breath), .clear]),
                                                                         center: CGPoint(x: cx, y: h * 0.90), startRadius: 0, endRadius: w * 0.34))
                    for i in 0..<8 {
                        let a = (time / 9 + Double(i) / 8) * 2 * .pi
                        let r = w * (0.30 + 0.05 * Double(i % 3))
                        let near = (sin(a) + 1) / 2
                        let at = CGPoint(x: cx + cos(a) * r, y: h * 0.50 + sin(a) * r * 0.55)
                        let dot = 1.4 + 1.2 * near
                        g.fill(Path(ellipseIn: CGRect(x: at.x - 5, y: at.y - 5, width: 10, height: 10)), with: .color(tint.opacity(0.18 * near)))
                        g.fill(Path(ellipseIn: CGRect(x: at.x - dot, y: at.y - dot, width: dot * 2, height: dot * 2)),
                               with: .color(Color(red: 1, green: 0.96, blue: 0.84).opacity(0.25 + 0.55 * near)))
                    }
                }
            }
            .accessibilityHidden(true)
            content
        }
    }
}


/// The page between two parts of the long setup (Android's S3ChapterCard): the jar in its new state
/// under the part's soft light, the brass plaque with the person's name and the day the seed was
/// planted, the part's title and line, and the five-part rail. It goes on by itself after 2.6 s,
/// or at a tap; a VoiceOver user goes on with a tap, in their own time.
struct USetupChapterMoment: View {
    /// 1 to 5.
    let part: Int
    /// The person's name; part 1 shows only the date (the name is asked in part 1).
    var name = ""
    let onNext: () -> Void
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    /// The jar tells the story: a seed, cracked, sealed with gold, growing, a tree.
    static let jars = ["jar3_seed", "jar3_cracked", "jar3_gold", "jar3_sapling", "jar3_tree"]

    var body: some View {
        let n = min(5, max(1, part))
        GeometryReader { geo in
            // 300 points where the phone is tall enough; smaller phones keep the words and the rail on screen.
            let jar = min(300, max(170, geo.size.height - 290))
            VStack(spacing: 0) {
                Spacer(minLength: 0)
                ZStack {
                    TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                        let t = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
                        let breath = 0.5 + 0.5 * sin(t * .pi / 1.6)
                        Circle().fill(RadialGradient(colors: [S3Color.lamps[n - 1].opacity(0.30 + 0.08 * breath), S3Color.lamps[n - 1].opacity(0.08), .clear],
                                                     center: .center, startRadius: 0, endRadius: jar * 0.55))
                            .frame(width: jar * 1.1, height: jar * 1.1)
                            .offset(y: -CGFloat(breath - 0.5) * 6)
                    }
                    S3Jar(USetupChapterMoment.jars[n - 1], size: jar)
                        .scaleEffect(shown ? 1 : 0.94).offset(y: shown ? 0 : 24)
                }
                .frame(height: jar * 0.9)
                .accessibilityHidden(true)
                S3NamePlaque(name: n == 1 ? "" : name.trimmingCharacters(in: .whitespacesAndNewlines))
                Text(verbatim: S3T.chapterTitles[n - 1]).font(.s3Display(34, weight: .regular)).foregroundStyle(S3Color.ink)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 14)
                    .accessibilityAddTraits(.isHeader)
                Text(verbatim: S3T.chapterLines[n - 1]).font(.system(size: 15.5)).foregroundStyle(S3Color.ink2)
                    .multilineTextAlignment(.center).frame(maxWidth: 280).padding(.top, 8)
                    .fixedSize(horizontal: false, vertical: true)
                rail(n).padding(.top, 24)
                Text(verbatim: S3T.tapToContinue).font(.system(size: 12, weight: .medium)).foregroundStyle(S3Color.ink3).padding(.top, 22)
                    .accessibilityHidden(true)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 24)
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .opacity(shown ? 1 : 0)
        .contentShape(Rectangle())
        .onTapGesture(perform: onNext)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, onNext)
        .task {
            UIImpactFeedbackGenerator(style: .soft).impactOccurred()
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.62)) { shown = true }
            if voiceOver { return }
            try? await Task.sleep(nanoseconds: 2_600_000_000)
            if !Task.isCancelled { onNext() }
        }
    }

    /// Five dots on one line: the parts behind you are gold, this one glows, the rest wait.
    private func rail(_ now: Int) -> some View {
        HStack(alignment: .top, spacing: 0) {
            ForEach(1...5, id: \.self) { i in
                VStack(spacing: 8) {
                    Circle().fill(i <= now ? S3Color.gold : S3Color.stone)
                        .frame(width: 13, height: 13)
                        .overlay { if i > now { Circle().strokeBorder(Color.white.opacity(0.18), lineWidth: 1.5) } }
                        .background { if i == now { Circle().fill(S3Color.gold.opacity(0.22)).frame(width: 21, height: 21) } }
                    Text(verbatim: S3T.rail[i - 1]).font(.system(size: 11, weight: i == now ? .semibold : .regular))
                        .foregroundStyle(i == now ? S3Color.gold2 : (i < now ? S3Color.ink2 : S3Color.ink3))
                        .multilineTextAlignment(.center).lineLimit(2)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .background(alignment: .top) {
            GeometryReader { geo in
                let inset = geo.size.width / 10
                ZStack(alignment: .leading) {
                    Rectangle().fill(Color.white.opacity(0.12))
                    Rectangle().fill(S3Color.gold).frame(width: (geo.size.width - inset * 2) * CGFloat(now - 1) / 4)
                }
                .frame(height: 1.5).padding(.horizontal, inset).offset(y: 5.75)
            }
        }
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: S3T.railSpoken(now, 5)))
    }
}

/// The first tree, as the old setup's last page had it: its kind (oak, pine, olive), when the
/// person's day ends, and the evening question. Nothing is saved here: the flow saves all three
/// when "Plant it" is pressed.
struct UnrotFirstTreePicker: View {
    @Binding var seedKind: String
    /// 0 (midnight) to TreeRuns.maxDayEndHour.
    @Binding var dayEnd: Int
    /// The evening question: 0 off, 1 every day, 2 Sundays.
    @Binding var evening: Int
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The small in-style chooser of day ends is open under the row.
    @State private var choosing = false

    var body: some View {
        let seedLayout = typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(spacing: 10)) : AnyLayout(HStackLayout(spacing: 10))
        VStack(spacing: 14) {
            seedLayout {
                ForEach(["oak", "pine", "olive"], id: \.self) { kind in
                    let on = seedKind == kind
                    Button { seedKind = kind; UISelectionFeedbackGenerator().selectionChanged() } label: {
                        VStack(spacing: 6) {
                            Image("tree_" + kind).resizable().scaledToFit().frame(height: 92).accessibilityHidden(true)
                            Text(uKey("u.wood.kind.", kind)).font(.subheadline.weight(.bold))
                                .foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                        }
                        .padding(.vertical, 12)
                        .frame(maxWidth: .infinity)
                        .s3Lit(radius: 22, selected: on)
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            Text("u.ob.first.more").font(.caption).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            VStack(spacing: 10) {
                dayEndRow
                if choosing {
                    dayEndChoices
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
                Divider().overlay(UPalette.cardLine)
                // The evening question has no time of its own: it asks after 8 pm, so here it is on or off.
                eveningRow
            }
            .padding(14)
            .s3Lit(radius: 22)
        }
        .frame(maxWidth: .infinity)
    }
}

extension UnrotFirstTreePicker {
    private func setDayEnd(_ hour: Int) {
        let next = max(0, min(TreeRuns.maxDayEndHour, hour))
        guard next != dayEnd else { return }
        dayEnd = next
        UISelectionFeedbackGenerator().selectionChanged()
    }

    /// "My day ends at" with the hour in gold on the right: a tap opens the five day ends under it.
    private var dayEndRow: some View {
        Button {
            UISelectionFeedbackGenerator().selectionChanged()
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.22)) { choosing.toggle() }
        } label: {
            HStack(spacing: 12) {
                UStoneWell(art: "obj_moon")
                Text("u.dayEnd.setting").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                HStack(spacing: 6) {
                    Text(uKey("u.tree.end.", dayEnd)).font(.s3Display(18, weight: .regular)).foregroundStyle(UPalette.goldLight)
                        .lineLimit(1).fixedSize()
                    S3Chevron(open: choosing).frame(width: 10, height: 6)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement()
        .accessibilityLabel(Text("u.dayEnd.setting"))
        .accessibilityValue(Text(uKey("u.tree.end.", dayEnd)))
        .accessibilityHint(Text("u.ob.first.endSub"))
        .accessibilityAddTraits(.isButton)
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: setDayEnd(dayEnd + 1)
            case .decrement: setDayEnd(dayEnd - 1)
            @unknown default: break
            }
        }
    }

    /// Midnight to 4 am (as far as the tree engine allows), as small gold-edged chips.
    private var dayEndChoices: some View {
        HStack(spacing: 5) {
            ForEach(0...TreeRuns.maxDayEndHour, id: \.self) { hour in
                let on = hour == dayEnd
                Button {
                    setDayEnd(hour)
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.22)) { choosing = false }
                } label: {
                    Text(uKey("u.tree.end.", hour)).font(.system(size: 14, weight: on ? .semibold : .regular))
                        .foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                        .lineLimit(1).minimumScaleFactor(0.75)
                        .padding(.horizontal, 6)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(Capsule().fill(on ? S3Color.gold.opacity(0.2) : Color(red: 0.114, green: 0.114, blue: 0.125)))
                        .overlay(Capsule().strokeBorder(on ? S3Color.gold.opacity(0.9) : S3Color.edge, lineWidth: 1.2))
                        .frame(minHeight: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
        }
    }

    /// The evening question: the kit's gold switch, and a tap anywhere on the row turns it on or off.
    private var eveningRow: some View {
        let on = evening > 0
        return Button {
            UISelectionFeedbackGenerator().selectionChanged()
            evening = on ? 0 : max(1, evening)
        } label: {
            HStack(spacing: 12) {
                UStoneWell(art: "obj_bell")
                Text("u.evening.setting").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                S3Toggle(on: on)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement()
        .accessibilityLabel(Text("u.evening.setting"))
        .accessibilityValue(Text(verbatim: on ? S3T.on : S3T.off))
        .accessibilityHint(Text("u.ob.first.eveningSub"))
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

/// A small chevron, drawn in gold: points down, or up when open.
struct S3Chevron: View {
    var open = false
    var color: Color = UPalette.goldLight

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            Path { p in
                p.move(to: CGPoint(x: 0, y: 0))
                p.addLine(to: CGPoint(x: w / 2, y: h))
                p.addLine(to: CGPoint(x: w, y: 0))
            }
            .stroke(color, style: StrokeStyle(lineWidth: 1.6, lineCap: .round, lineJoin: .round))
            .rotationEffect(.degrees(open ? 180 : 0))
        }
        .accessibilityHidden(true)
    }
}

/// One protection row of the old setup page. `done` is the state iOS reports. A configured row
/// stays a button when `reopen` names what tapping it does then (open its settings again, or run a check).
struct USetupRow: View {
    let title: LocalizedStringKey
    let detail: LocalizedStringKey
    let art: String
    let done: Bool
    var status: (LocalizedStringKey, Bool)? = nil
    var reopen: LocalizedStringKey? = nil
    let action: () -> Void
    private static let configuredSymbol = "checkmark.circle.fill"
    private static let setupSymbol = "chevron.forward"

    var body: some View {
        let row = HStack(alignment: .top, spacing: 12) {
            UStoneWell(art: art)
            VStack(alignment: .leading, spacing: 4) {
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                Text(detail).font(.footnote).foregroundStyle(UPalette.dim)
                if done {
                    Text("plan.configured").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.leaf)
                }
                if done, let status {
                    Text(status.0).font(.footnote.weight(.semibold))
                        .foregroundStyle(status.1 ? UPalette.leaf : UPalette.warn)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
            Image(systemName: done ? Self.configuredSymbol : Self.setupSymbol)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(done ? UPalette.leaf : UPalette.goldLight)
                .accessibilityHidden(true)
        }
        .padding(.vertical, 11)
        .frame(minHeight: 44)
        .contentShape(Rectangle())

        if done, let reopen {
            Button(action: action) { row.multilineTextAlignment(.leading) }
                .buttonStyle(UPressStyle())
                .accessibilityHint(Text(reopen))
        } else if done {
            row.accessibilityElement(children: .combine)
        } else {
            Button(action: action) { row.multilineTextAlignment(.leading) }
                .buttonStyle(UPressStyle())
                .accessibilityHint(Text("u.ob.setup.go"))
        }
    }
}

/// The protection controller's last error for one part (`prefix` such as "screentime."), if any.
struct USetupIssue: View {
    @ObservedObject var protection: ProtectionController
    let prefix: String

    var body: some View {
        if let key = protection.errorKey, key.hasPrefix(prefix) {
            Label(LocalizedStringKey(key), systemImage: "exclamationmark.circle")
                .font(.footnote).foregroundStyle(UPalette.warn)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, 10)
        }
    }
}
