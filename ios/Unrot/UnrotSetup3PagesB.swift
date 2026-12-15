import SwiftUI
import UIKit

/*
 * Setup v3, pages B: the story (tricks, hard, the name, every hook cut, the glass, the wave), the
 * three films, the tree a day, the first weeks, and the living background behind every page.
 * Each page only draws: the flow (UnrotOnboarding.swift) owns every value and passes it in.
 * Every page's body is an `S3Page { ... }` so `S3AirAbove()` / `S3AirBelow()` can place it.
 * Words: `S3T` (the lines missing there are added below as `extension S3T`). Kit: UnrotSetup3Kit.swift.
 * Ported from Android's UnrotSetup3Tricks.kt, UnrotSetup3Story.kt, UnrotSetup3Plan.kt (the name),
 * UnrotSetup3Polish.kt (glass, expect), UnrotSetup3Round4B.kt (lives, the drawn feed) and
 * UnrotSetup3Round4C.kt (the films, the living background), adapted to what an iPhone really does.
 */

// MARK: - Words only these pages use (iPhone-true)

extension S3T {
    static let trReply = lang("Reply", de: "Antworten")
    static let trShare = lang("Share", de: "Teilen")
    /// "Every hook, cut." on iPhone: a feed app is paused as a whole (it asks first); its feed cannot be closed alone.
    static let solveIOS: [(hook: String, answer: String, art: String?)] = [
        (lang("Endless feeds", de: "Endlose Feeds"), lang("Your apps ask first.", de: "Deine Apps fragen erst."), "obj_phone"),
        (lang("Opening on autopilot", de: "Öffnen auf Autopilot"), lang("A breath before they open.", de: "Ein Atemzug, bevor sie sich öffnen."), "obj_pause"),
        (lang("Late-night scrolling", de: "Nächtliches Scrollen"), lang("Quiet hours.", de: "Ruhezeiten."), "obj_moon"),
        (lang("Minutes become hours", de: "Aus Minuten werden Stunden"), lang("A daily limit, if you choose.", de: "Ein Tageslimit, wenn du willst."), "obj_hourglass"),
        (lang("Adult content, one tap away", de: "Erwachseneninhalte, ein Tipp entfernt"), lang("Adult content closed.", de: "Erwachseneninhalte gesperrt."), nil),
    ]
    static let glDoneTitleIOS = lang("The feed stops. You are still here.", de: "Der Feed hört auf. Du bist noch da.")
    // Film 1: Unlure's closed page in Safari (ios/UnrotWebExtension/blocked.html).
    static let film0Eyebrow = lang("Adult protection", de: "Schutz vor Erwachseneninhalten")
    static let film0NoWay = lang("There are no extra minutes and no way through.", de: "Es gibt keine Extraminuten und keinen Weg vorbei.")
    static let film0Help = lang("Help now", de: "Hilfe jetzt")
    static let film0Legend = [lang("The page never shows", de: "Die Seite erscheint nie"), lang("Unlure’s closed page comes up", de: "Die Sperrseite von Unlure erscheint"), lang("Nothing is saved about what it was", de: "Nichts darüber, was es war, wird gespeichert")]
    // Film 2: the Screen Time shield.
    static func film1Legend(_ app: String) -> [String] { [film1Tap(app), lang("iPhone asks: is this important?", de: "Das iPhone fragt: Ist das wichtig?"), lang("You tap Close", de: "Du tippst auf „Schließen“")] }
    // Film 3: the breath in Unlure (ios/Hisn/PauseRuleGrantView.swift).
    static let film2Legend = [lang("You tap Pause first", de: "Du tippst zuerst auf „Pause“"), lang("Ten seconds to breathe", de: "Zehn Sekunden zum Atmen"), lang("Then you choose: open, or keep it closed", de: "Dann entscheidest du: öffnen oder zu lassen")]
    static let pauseBreathe = lang("Breathe", de: "Atmen")
    static let pauseReady = lang("Choose now", de: "Jetzt entscheiden")
    /// The apps the films name in turn, one per loop: names only, no logos.
    static let filmApps = ["YouTube", "Instagram", "Snapchat", "TikTok"]
    static let filmHome = [lang("Camera", de: "Kamera"), lang("Messages", de: "Nachrichten"), lang("Maps", de: "Karten"), lang("Music", de: "Musik"), lang("Books", de: "Bücher")]
    // A tree for every clean day: on iPhone a slip and a stopped page are the person's own answers.
    static let livesDrySubIOS = lang("Only that one, and only when you say so.", de: "Nur diesen einen, und nur, wenn du es sagst.")
    static let livesSealIOS = lang("A stopped page cracks the glass", de: "Eine gestoppte Seite lässt das Glas springen")
    static let livesSealSubIOS = lang("When you tell Unlure. A breath seals it.", de: "Wenn du es Unlure sagst. Ein Atemzug versiegelt es.")
}

// MARK: - Small shared pieces

private func s3bClamp(_ x: Double) -> Double { min(1, max(0, x)) }

/// Smooth 0 → 1 between two times (the prototype's eased ramps).
private func s3bRamp(_ from: Double, _ to: Double, _ x: Double) -> Double {
    let c = s3bClamp((x - from) / (to - from))
    return c * c * (3 - 2 * c)
}

/// An HSL colour (as Android's `Color.hsl`) turned into SwiftUI's HSB.
private func s3bHue(_ h: Int, _ s: Double, _ l: Double) -> Color {
    let v = l + s * min(l, 1 - l)
    let sv = v == 0 ? 0 : 2 * (1 - l / v)
    return Color(hue: Double(((h % 360) + 360) % 360) / 360, saturation: sv, brightness: v)
}

private func s3bHex(_ hex: UInt32, _ alpha: Double = 1) -> Color {
    Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255).opacity(alpha)
}

/// A fishing hook drawn in one stroke (Android `s3Hook`), in a 72 × 150 unit box; `line` adds the thread above it.
private struct S3BHook: View {
    var color: Color
    var line = false

    var body: some View {
        Canvas { g, size in
            let k = size.width / 72
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: (x + 6) * k, y: (y + 30) * k) }
            if line {
                var thread = Path()
                thread.move(to: p(30, -30)); thread.addLine(to: p(30, 10))
                g.stroke(thread, with: .color(s3bHex(0xF3EAD8, 0.5)), lineWidth: 1.2 * k)
            }
            let eye = p(30, 14)
            g.stroke(Path(ellipseIn: CGRect(x: eye.x - 5 * k, y: eye.y - 5 * k, width: 10 * k, height: 10 * k)), with: .color(color), lineWidth: 3 * k)
            var shank = Path()
            shank.move(to: p(30, 19)); shank.addLine(to: p(30, 88))
            shank.addCurve(to: p(4, 90), control1: p(30, 112), control2: p(4, 112))
            shank.addLine(to: p(4, 80))
            g.stroke(shank, with: .color(color), style: StrokeStyle(lineWidth: 5 * k, lineCap: .round, lineJoin: .round))
            var barb = Path()
            barb.move(to: p(4, 78)); barb.addLine(to: p(-4, 92)); barb.addLine(to: p(8, 88)); barb.closeSubpath()
            g.fill(barb, with: .color(color))
        }
        .accessibilityHidden(true)
    }
}

/// The three marks at the side of a short video: 0 a heart, 1 a speech box, 2 a share arrow, in an `s`-wide square.
private func s3bFeedMark(_ kind: Int, _ s: CGFloat) -> Path {
    let u = s / 24
    func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * u, y: y * u) }
    var path = Path()
    switch kind {
    case 0:
        path.move(to: p(12, 20.5))
        path.addCurve(to: p(8.5, 5), control1: p(2, 14), control2: p(3, 4.5))
        path.addCurve(to: p(12, 7.5), control1: p(10.5, 5.2), control2: p(11.5, 6.5))
        path.addCurve(to: p(15.5, 5), control1: p(12.5, 6.5), control2: p(13.5, 5.2))
        path.addCurve(to: p(12, 20.5), control1: p(21, 4.5), control2: p(22, 14))
    case 1:
        path.move(to: p(4, 4)); path.addLine(to: p(20, 4)); path.addLine(to: p(20, 16)); path.addLine(to: p(9, 16)); path.addLine(to: p(4, 20))
    default:
        path.move(to: p(4, 12)); path.addLine(to: p(20, 4)); path.addLine(to: p(14, 20)); path.addLine(to: p(11, 14))
    }
    path.closeSubpath()
    return path
}

private struct S3BMarkShape: Shape {
    let kind: Int
    func path(in rect: CGRect) -> Path { s3bFeedMark(kind, rect.width).offsetBy(dx: rect.minX, dy: rect.minY) }
}

/// The real iPhone pause screen (the Screen Time shield of ios/HisnShieldConfig), drawn at 220 × 440.
private struct S3BShieldCard: View {
    let app: String
    /// 1 while Close is pressed, 2 while Pause first is pressed.
    var pressed = 0

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 0)
            S3BPauseMark().frame(width: 52, height: 52)
            Text(verbatim: S3T.shieldTitle).font(.system(size: 19, weight: .bold)).foregroundStyle(s3bHex(0xF3EAD8))
                .padding(.top, 14)
            Text(verbatim: S3T.shieldSub(app, 2, 3)).font(.system(size: 13)).foregroundStyle(s3bHex(0xF3EAD8, 0.62))
                .multilineTextAlignment(.center).padding(.top, 6)
            Spacer(minLength: 0)
            Spacer(minLength: 0)
            Text(verbatim: S3T.shieldClose).font(.system(size: 15, weight: .semibold)).foregroundStyle(S3Color.goldInk)
                .frame(maxWidth: .infinity).frame(height: 44)
                .background(RoundedRectangle(cornerRadius: 13, style: .continuous).fill(S3Color.gold))
                .brightness(pressed == 1 ? -0.12 : 0)
                .scaleEffect(pressed == 1 ? 0.97 : 1)
            Text(verbatim: S3T.shieldPause).font(.system(size: 14, weight: .medium)).foregroundStyle(pressed == 2 ? S3Color.gold2 : S3Color.gold)
                .padding(.horizontal, 12).padding(.vertical, 4)
                .background(Capsule().fill(S3Color.gold.opacity(pressed == 2 ? 0.18 : 0)))
                .padding(.top, 8)
        }
        .padding(.horizontal, 18).padding(.bottom, 22)
        .frame(width: 220, height: 440)
        .background(s3bHex(0x09090A))
    }
}

/// The gold pause mark of the shield: a gold disc with two dark bars.
private struct S3BPauseMark: View {
    var body: some View {
        GeometryReader { g in
            let s = g.size.width
            ZStack {
                Circle().fill(S3Color.gold)
                HStack(spacing: s * 0.09) {
                    RoundedRectangle(cornerRadius: s * 0.05).fill(s3bHex(0x09090A)).frame(width: s * 0.11, height: s * 0.43)
                    RoundedRectangle(cornerRadius: s * 0.05).fill(s3bHex(0x09090A)).frame(width: s * 0.11, height: s * 0.43)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

// MARK: - Four tricks

/// "Feeds use four tricks": scroll, rewards, autoplay, alerts, each a small playground that ends in
/// the person's own count. Tabs, a sideways swipe and the ‹ › buttons all move between them; a tab
/// gets a gold mark once its trick has been felt. Ports Android `S3Tricks` (UnrotSetup3Tricks.kt).
/// - index: the trick showing, 0 to 3. The flow's button and Back walk it; the page's own tabs may set it.
struct S3Tricks: View {
    @Binding var index: Int
    @State private var learned: [Int: String] = [:]
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var at: Int { max(0, min(3, index)) }

    private func pick(_ i: Int) {
        guard i != at, (0...3).contains(i) else { return }
        S3Haptic.tick()
        withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { index = i }
    }

    private func lesson(_ i: Int, _ text: String) {
        guard learned[i] == nil else { return }
        withAnimation(reduceMotion ? nil : .easeOut(duration: 0.35)) { learned[i] = text }
        S3Haptic.confirm()
    }

    var body: some View {
        S3Page(spacing: 0) {
            S3Title(S3T.trTitle, em: S3T.trTitleEm)
            tabs.padding(.top, 14)
            S3AirAbove()
            playground.padding(.top, 12)
            dots.padding(.top, 6)
            Text(verbatim: S3T.trPrompts[at]).font(.system(size: 13)).foregroundStyle(S3Color.gold2)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.top, 8)
            let said = learned[at] ?? S3T.trBodies[at]
            Text(verbatim: said).font(.s3Display(17, weight: .regular))
                .foregroundStyle(learned[at] != nil ? S3Color.gold2 : S3Color.ink2)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, minHeight: 46, alignment: .top)
                .id(said).transition(.opacity)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.35), value: said)
                .padding(.top, 8)
            S3AirBelow()
            Text(verbatim: S3T.trFine).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .frame(maxWidth: .infinity).padding(.top, 8).padding(.bottom, 6)
        }
    }

    private var tabs: some View {
        HStack(spacing: 3) {
            ForEach(0..<4, id: \.self) { i in
                let on = i == at
                Button { pick(i) } label: {
                    HStack(spacing: 5) {
                        Text(verbatim: S3T.trTabs[i]).font(.system(size: 13, weight: .medium))
                            .foregroundStyle(on ? S3Color.gold2 : S3Color.ink2).lineLimit(1).minimumScaleFactor(0.75)
                        if learned[i] != nil {
                            Circle().fill(S3Color.gold).frame(width: 6, height: 6).transition(.scale)
                        }
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(on ? S3Color.gold.opacity(0.2) : Color.clear))
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? [.isSelected] : [])
                .accessibilityValue(Text(verbatim: learned[i] != nil ? S3T.trFelt : ""))
            }
        }
        .padding(3)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.black.opacity(0.4)))
    }

    private var playground: some View {
        ZStack {
            Group {
                switch at {
                case 0: S3BTrickScroll { lesson(0, $0) }
                case 1: S3BTrickRewards { lesson(1, $0) }
                case 2: S3BTrickAutoplay { lesson(2, $0) }
                default: S3BTrickAlerts { lesson(3, $0) }
                }
            }
            .id(at)
            .transition(.opacity)
        }
        .frame(maxWidth: .infinity).frame(height: 250)
        .s3Lit(radius: 22)
        .simultaneousGesture(DragGesture(minimumDistance: 20).onEnded { v in
            let dx = v.translation.width
            guard abs(dx) > 50, abs(dx) > abs(v.translation.height) else { return }
            pick(dx < 0 ? at + 1 : at - 1)
        })
    }

    /// The ‹ and › buttons under the playground, either side of the dots: 36 points, gold-edged,
    /// pale at the ends, with a 44-point touch area, always fully inside the page margins.
    private func arrow(_ glyph: String, _ spoken: String, enabled: Bool, go: @escaping () -> Void) -> some View {
        Button(action: go) {
            Text(verbatim: glyph).font(.s3Display(22, weight: .regular)).foregroundStyle(S3Color.gold2)
                .offset(y: -1)
                .frame(width: 36, height: 36)
                .background(Circle().fill(s3bHex(0x141416, 0.85)))
                .overlay(Circle().strokeBorder(S3Color.gold.opacity(0.35), lineWidth: 1))
                .opacity(enabled ? 1 : 0.25)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .disabled(!enabled)
        .accessibilityLabel(Text(verbatim: spoken))
    }

    private var dots: some View {
        HStack(spacing: 18) {
            arrow("‹", S3T.trPrev, enabled: at > 0) { pick(at - 1) }
            HStack(spacing: 6) {
                ForEach(0..<4, id: \.self) { i in
                    Capsule().fill(i == at ? S3Color.gold : Color.white.opacity(0.18))
                        .frame(width: i == at ? 18 : 6, height: 6)
                }
            }
            .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: at)
            .accessibilityHidden(true)
            arrow("›", S3T.trNext, enabled: at < 3) { pick(at + 1) }
        }
        .frame(maxWidth: .infinity)
    }
}

private struct S3BScrollKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = nextValue() }
}

/// A feed that never ends: it makes more posts as you near the bottom and counts how many you passed.
private struct S3BTrickScroll: View {
    let onLesson: (String) -> Void
    @State private var count = 8
    @State private var passed = 0
    private static let who = ["cityrunner", "deepsea.daily", "late.night.cook", "trailcam", "fit.in.60", "quick.facts", "van.life", "tiny.kitchen"]
    private static let postStep: CGFloat = 152

    var body: some View {
        ZStack(alignment: .bottom) {
            ScrollView(.vertical, showsIndicators: false) {
                LazyVStack(spacing: 9) {
                    ForEach(0..<count, id: \.self) { n in post(n) }
                }
                .padding(10)
                .padding(.bottom, 30)
                .background(GeometryReader { g in
                    Color.clear.preference(key: S3BScrollKey.self, value: -g.frame(in: .named("s3btrick")).minY)
                })
            }
            .coordinateSpace(name: "s3btrick")
            .onPreferenceChange(S3BScrollKey.self) { offset in
                let now = max(0, Int((offset + 10) / Self.postStep))
                if now + 6 > count { count = now + 10 }
                if now > passed {
                    passed = now
                    if passed % 3 == 0 { S3Haptic.tick() }
                    if passed >= 8 { onLesson(S3T.trLearnedScroll(8)) }
                }
            }
            .accessibilityHidden(true)
            HStack(spacing: 0) {
                Text(verbatim: S3T.trPassed(passed) + "  ·  ").foregroundStyle(S3Color.ink2)
                Text(verbatim: passed >= 8 ? S3T.trNoEnd2 : S3T.trNoEnd).foregroundStyle(passed >= 8 ? S3Color.gold2 : S3Color.ink3)
            }
            .font(.system(size: 12))
            .frame(maxWidth: .infinity).frame(height: 34)
            .background(LinearGradient(colors: [.clear, s3bHex(0x161617)], startPoint: .top, endPoint: .bottom))
            .accessibilityElement(children: .combine)
        }
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private func post(_ n: Int) -> some View {
        let h = n * 47
        let likes = String(format: "%.1fK", Double((n * 7919) % 900 + 12) / 10)
        return VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 8) {
                Circle().fill(s3bHue(h, 0.30, 0.40)).frame(width: 22, height: 22)
                Text(verbatim: "@" + Self.who[n % Self.who.count]).font(.system(size: 12, weight: .semibold)).foregroundStyle(S3Color.ink)
            }
            ZStack(alignment: .bottomLeading) {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(LinearGradient(colors: [s3bHue(h, 0.26, 0.26), s3bHue(h + 60, 0.22, 0.14)], startPoint: .topLeading, endPoint: .bottomTrailing))
                Text(verbatim: S3T.trCaptions[n % S3T.trCaptions.count]).font(.system(size: 12)).foregroundStyle(Color.white.opacity(0.85))
                    .padding(8)
            }
            .frame(height: 74).padding(.top, 8)
            HStack(spacing: 4) {
                S3BMarkShape(kind: 0).fill(S3Color.ink3).frame(width: 11, height: 11)
                Text(verbatim: "\(likes)     \(S3T.trReply)     \(S3T.trShare)").font(.system(size: 11)).foregroundStyle(S3Color.ink3)
            }
            .padding(.top, 7)
        }
        .padding(9)
        .frame(maxWidth: .infinity, alignment: .leading)
        .frame(height: 143, alignment: .top)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(s3bHex(0x1B1B1E)))
    }
}

/// Refresh: mostly "Nothing new", sometimes a prize. The row of dots shows the misses and the prizes.
private struct S3BTrickRewards: View {
    let onLesson: (String) -> Void
    @State private var pulls: [Bool] = []
    @State private var busy = false
    @State private var said: String? = nil
    @State private var spin = 0.0
    @State private var pop = 1.0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var hit: Bool { pulls.last == true }
    private var hits: Int { pulls.filter { $0 }.count }

    var body: some View {
        VStack(spacing: 12) {
            Text(verbatim: busy ? "…" : (said ?? S3T.trNothing)).font(.s3Display(20, weight: .regular))
                .foregroundStyle(hit && !busy ? S3Color.gold2 : S3Color.ink2)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: 74)
                .padding(.horizontal, 12)
                .s3Lit(radius: 16, selected: hit && !busy)
                .scaleEffect(pop)
            Button { pull() } label: {
                HStack(spacing: 8) {
                    Text(verbatim: "↻").font(.system(size: 18, weight: .semibold)).foregroundStyle(S3Color.gold2)
                        .rotationEffect(.degrees(spin)).accessibilityHidden(true)
                    Text(verbatim: S3T.trRefresh).font(.system(size: 15)).foregroundStyle(S3Color.ink)
                }
                .padding(.horizontal, 20).frame(minHeight: 46)
                .background(Capsule().fill(s3bHex(0x26262A)))
            }
            .buttonStyle(UPressStyle())
            .disabled(busy)
            HStack(spacing: 5) {
                ForEach(Array(pulls.suffix(14).enumerated()), id: \.offset) { _, w in
                    Circle().fill(w ? S3Color.gold : Color.white.opacity(0.2)).frame(width: w ? 12 : 7, height: w ? 12 : 7)
                }
            }
            .frame(height: 14)
            .accessibilityHidden(true)
            Text(verbatim: S3T.trPulls(pulls.count, hits)).font(.system(size: 11.5)).foregroundStyle(S3Color.ink3)
        }
        .padding(.horizontal, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func pull() {
        guard !busy else { return }
        busy = true
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.65)) { spin += 360 }
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 700_000_000)
            let c = pulls.count + 1
            let win = c == 3 || (c > 3 && Double.random(in: 0..<1) < 0.2)
            pulls.append(win)
            if win {
                said = S3T.trWins[(hits - 1) % S3T.trWins.count]
                S3Haptic.confirm()
                pop = 0.96
                withAnimation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.4)) { pop = 1 }
            } else {
                said = c % 4 == 2 ? S3T.trLose2 : S3T.trLose
                S3Haptic.tick()
            }
            busy = false
            if pulls.count >= 5 { onLesson(S3T.trLearnedRewards(pulls.count, hits)) }
        }
    }
}

/// Autoplay: the next video starts by itself; the count shows how many started and how many were chosen (none).
private struct S3BTrickAutoplay: View {
    let onLesson: (String) -> Void
    @State private var videoStart = Date()
    @State private var video = 1
    @State private var autos = 0
    @State private var waited = false
    private let len = 4.2
    private let countdown = 3.0

    var body: some View {
        ZStack(alignment: .bottom) {
            TimelineView(.animation(minimumInterval: 1 / 30)) { tl in
                let t = min(len, max(0, tl.date.timeIntervalSince(videoStart)))
                screen(t: t, left: len - t)
            }
            .padding(.horizontal, 12).padding(.top, 12).padding(.bottom, 40)
            Text(verbatim: waited ? S3T.trWaits : S3T.trStarted(autos)).font(.system(size: 11.5))
                .foregroundStyle(autos > 0 && !waited ? s3bHex(0xFF8F84) : S3Color.ink3)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity).padding(.bottom, 12)
        }
        .task {
            while !Task.isCancelled {
                let wait = len - Date().timeIntervalSince(videoStart)
                if wait > 0 {
                    try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000) + 5_000_000)
                    continue
                }
                videoStart = Date()
                video += 1
                autos += 1
                S3Haptic.tick()
                if autos >= 3 { onLesson(S3T.trLearnedAutoplay(3)) }
            }
        }
    }

    private func screen(t: Double, left: Double) -> some View {
        ZStack {
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(LinearGradient(colors: [s3bHue(video * 67, 0.24, 0.24), s3bHex(0x131112)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 7) {
                Text(verbatim: S3T.trVideo(video)).font(.s3Display(19, weight: .regular)).foregroundStyle(S3Color.ink)
                GeometryReader { g in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.18))
                        Capsule().fill(Color.white).frame(width: g.size.width * CGFloat(s3bClamp(t / len)))
                    }
                }
                .frame(height: 3)
                .accessibilityHidden(true)
            }
            .padding(12)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            if left <= countdown {
                HStack(spacing: 8) {
                    Text(verbatim: S3T.trNextIn(max(1, Int(left.rounded(.up))))).font(.system(size: 12)).foregroundStyle(S3Color.ink)
                    ZStack {
                        Circle().stroke(Color.white.opacity(0.2), lineWidth: 2.5)
                        Circle().trim(from: 0, to: CGFloat(s3bClamp(1 - left / countdown)))
                            .stroke(Color.white, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                    }
                    .frame(width: 18, height: 18)
                    .accessibilityHidden(true)
                    // The way out is the smallest, palest thing on the screen, as it is in the real ones.
                    Button {
                        videoStart = Date().addingTimeInterval(-(len - countdown - 0.6))
                        waited = true
                    } label: {
                        Text(verbatim: S3T.trCancel).font(.system(size: 11)).foregroundStyle(Color.white.opacity(0.45))
                            .padding(.horizontal, 6).frame(minHeight: 34).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
                .padding(.leading, 10).padding(.trailing, 4)
                .background(Capsule().fill(Color.black.opacity(0.6)))
                .padding(10)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            }
        }
    }
}

/// Alerts: a banner with bait and a red badge. Clear it, and a clock shows how long the quiet lasts before it calls again.
private struct S3BTrickAlerts: View {
    let onLesson: (String) -> Void
    @State private var badge = 0
    @State private var clears = 0
    @State private var round = 0
    @State private var quietFrom = Date()
    @State private var quietFor = 0.0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            banner
                .offset(y: badge > 0 ? 0 : -90)
                .animation(reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.6), value: badge > 0)
                .frame(maxHeight: .infinity, alignment: .top)
            TimelineView(.animation(minimumInterval: 1 / 30, paused: badge == 0 || reduceMotion)) { tl in
                let shake = badge > 0 && !reduceMotion ? sin(tl.date.timeIntervalSinceReferenceDate * .pi / 0.12) * 3 : 0
                bell.rotationEffect(.degrees(shake))
            }
            .padding(.top, 22)
            Group {
                if badge > 0 && clears == 0 {
                    Text(verbatim: " ")
                } else if badge > 0 {
                    Text(verbatim: S3T.trCleared(clears))
                } else {
                    TimelineView(.periodic(from: .now, by: 0.1)) { tl in
                        Text(verbatim: S3T.trQuiet(String(format: "%.1f", locale: AppLanguage.german ? Locale(identifier: "de_DE") : nil, max(0, tl.date.timeIntervalSince(quietFrom)))))
                    }
                }
            }
            .font(.s3Display(15, weight: .regular)).foregroundStyle(S3Color.ink2)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .padding(.bottom, 12)
        }
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .task(id: round) {
            quietFrom = Date()
            let wait = max(0.9, 1.8 - Double(round) * 0.25)
            try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000))
            guard !Task.isCancelled else { return }
            badge = 1
            S3Haptic.tick()
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 2_600_000_000)
                guard !Task.isCancelled else { return }
                badge += 1
                S3Haptic.tick()
            }
        }
    }

    private var banner: some View {
        HStack(spacing: 10) {
            Text(verbatim: "f").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
                .frame(width: 30, height: 30)
                .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(s3bHex(0xE5484D)))
            VStack(alignment: .leading, spacing: 1) {
                Text(verbatim: S3T.trFeedNow).font(.system(size: 12.5, weight: .semibold)).foregroundStyle(S3Color.ink)
                Text(verbatim: S3T.trBait[(round + badge) % S3T.trBait.count]).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2).lineLimit(1)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 11).padding(.vertical, 9)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(s3bHex(0x2E2C2A, 0.96)))
        .padding(.horizontal, 12).padding(.vertical, 10)
        .accessibilityHidden(true)
    }

    private var bell: some View {
        Button {
            guard badge > 0 else { return }
            badge = 0
            clears += 1
            round += 1
            S3Haptic.confirm()
            if clears >= 3 { onLesson(S3T.trLearnedAlerts(3)) }
        } label: {
            ZStack(alignment: .topTrailing) {
                ZStack {
                    if badge > 0 { Circle().stroke(s3bHex(0xE5484D, 0.7), lineWidth: 2).frame(width: 104, height: 104) }
                    UStoneWell(art: "obj_chat", size: 92)
                }
                .frame(width: 104, height: 104)
                Text(verbatim: "\(max(1, badge))").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                    .padding(.horizontal, 7).frame(minWidth: 26, minHeight: 26)
                    .background(Capsule().fill(s3bHex(0xE5484D)))
                    .scaleEffect(badge > 0 ? 1 : 0.01)
                    .animation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.4), value: badge > 0)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .disabled(badge == 0)
        .accessibilityLabel(Text(verbatim: S3T.trClear))
    }
}

// MARK: - It's not your willpower

/// "It's not your willpower. / It's design. / Whole teams test every swipe to keep you lured. / You were
/// never weak. You were outnumbered." One line every 1.8 s out of a blur over a dim drifting feed; the
/// earlier lines step back, the gold line under "design" draws itself, a tap brings the next line.
/// Ports Android `S3Hard` (UnrotSetup3Story.kt).
struct S3Hard: View {
    @State private var k = 0
    @State private var start = Date()
    @State private var doneAt: Date? = nil
    @State private var glow = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var done: Bool { k >= 4 }

    var body: some View {
        S3Page {
            S3AirAbove()
            // Only the text column sizes the page: the feed and the glow are drawn behind it and can
            // never widen it, so the lines always wrap inside the page's 22-point margins.
            VStack(spacing: 22) {
                ForEach(0..<4, id: \.self) { i in line(i) }
            }
            .padding(.horizontal, 6)
            .frame(maxWidth: .infinity, minHeight: 440)
            .background { feed }
            .background {
                Circle()
                    .fill(RadialGradient(colors: [S3Color.gold.opacity(0.22), .clear], center: .center, startRadius: 0, endRadius: 200))
                    .frame(width: 400, height: 400)
                    .scaleEffect(done ? 1 : 0.6)
                    .opacity(done ? 1 : 0)
                    .animation(reduceMotion ? nil : .easeInOut(duration: 1.6), value: done)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
            .onTapGesture { if k < 4 { k += 1 } }
            S3AirBelow()
        }
        .task {
            if reduceMotion { k = 4; return }
            if k == 0 {
                try? await Task.sleep(nanoseconds: 400_000_000)
                if k == 0 { k = 1 }
            }
            while k < 4 && !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_800_000_000)
                if k < 4 { k += 1 }
            }
        }
        .onChange(of: k) { value in
            if (1...3).contains(value) { S3Haptic.tick() }
            if value == 4 {
                doneAt = Date()
                if !reduceMotion {
                    S3Haptic.confirm()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 1) { glow = true }
                }
            }
        }
    }

    @ViewBuilder private func line(_ i: Int) -> some View {
        let on = k > i
        let old = k > i + 1
        Group {
            switch i {
            case 0:
                Text(verbatim: S3T.hard1).font(.s3Display(33, weight: .regular)).foregroundStyle(S3Color.ink)
                    .accessibilityAddTraits(.isHeader)
            case 1:
                HStack(spacing: 0) {
                    Text(verbatim: S3T.hard2a.trimmingCharacters(in: .whitespaces) + " ").foregroundStyle(S3Color.ink2)
                    Text(verbatim: S3T.hard2b).foregroundStyle(S3Color.gold2)
                        .overlay(alignment: .bottomLeading) {
                            Capsule().fill(S3Color.gold).frame(height: 2)
                                .scaleEffect(x: on ? 1 : 0, anchor: .leading)
                                .offset(y: 3)
                                .animation(reduceMotion ? nil : .timingCurve(0.2, 0.8, 0.2, 1, duration: 0.7).delay(0.5), value: on)
                        }
                    Text(verbatim: ".").foregroundStyle(S3Color.ink2)
                }
                .font(.s3Display(33, weight: .regular))
                .accessibilityElement(children: .combine)
            case 2:
                (Text(verbatim: S3T.hard3a.trimmingCharacters(in: .whitespaces) + " ").foregroundColor(S3Color.ink)
                    + Text(verbatim: S3T.hard3b).foregroundColor(S3Color.ember)
                    + Text(verbatim: ".").foregroundColor(S3Color.ink))
                    .font(.s3Display(21, weight: .regular))
            default:
                Text(verbatim: S3T.hard4a + "\n" + S3T.hard4b).font(.s3Display(21, weight: .regular)).foregroundStyle(S3Color.gold2)
                    .shadow(color: S3Color.gold.opacity(done ? (reduceMotion ? 0.28 : (glow ? 0.55 : 0.1)) : 0), radius: 18)
                    .animation(glow ? .easeInOut(duration: 1.5).repeatForever(autoreverses: true) : nil, value: glow)
            }
        }
        .multilineTextAlignment(.center)
        .lineSpacing(4)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity)
        // Each line drops in out of a blur; the ones before it step back to 30%.
        .opacity(old ? 0.3 : 1)
        .animation(reduceMotion ? nil : .easeInOut(duration: 1.4), value: old)
        .opacity(on ? 1 : 0)
        .blur(radius: on ? 0 : 8)
        .scaleEffect(on ? 1 : 0.96)
        .offset(y: on ? 0 : 40)
        .animation(reduceMotion ? nil : .timingCurve(0.2, 0.9, 0.3, 1.1, duration: 1.5), value: on)
    }

    /// The feed behind: plain grey cards drifting up, a picture of the thing being named. It stops when the last line lands.
    private var feed: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion || done)) { tl in
            let now = min(tl.date, doneAt ?? tl.date)
            let scroll = reduceMotion ? 0 : (now.timeIntervalSince(start) / 14).truncatingRemainder(dividingBy: 1)
            Canvas { g, size in
                let card: CGFloat = 150, gap: CGFloat = 12, total = (card + gap) * 8
                let y0 = -total * CGFloat(scroll)
                let l: CGFloat = 18, w = size.width - l * 2
                for i in 0..<16 {
                    let y = y0 + CGFloat(i) * (card + gap)
                    if y > size.height || y + card < 0 { continue }
                    g.fill(Path(roundedRect: CGRect(x: l, y: y, width: w, height: card), cornerRadius: 16), with: .color(s3bHex(0x1B1B1E)))
                    g.fill(Path(ellipseIn: CGRect(x: l + 12, y: y + 12, width: 22, height: 22)), with: .color(s3bHex(0x2C2C30)))
                    let bar = w * (0.3 + CGFloat((i * 17) % 40) / 100)
                    g.fill(Path(roundedRect: CGRect(x: l + 42, y: y + 19, width: bar, height: 7), cornerRadius: 4), with: .color(s3bHex(0x2C2C30)))
                    g.fill(Path(roundedRect: CGRect(x: l + 12, y: y + 44, width: w - 24, height: card - 56), cornerRadius: 10),
                           with: .color(s3bHex(0x232326)))
                }
            }
        }
        .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.18),
                                     .init(color: .black, location: 0.7), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom))
        .opacity(done ? 0.07 : 0.4)
        .animation(reduceMotion ? nil : .easeInOut(duration: 1.6), value: done)
        .padding(.horizontal, -22)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - The name

/// "lure" hangs in ember with a hook swinging under it. After a moment "Un" slides in, the word turns
/// gold and the hook falls away; then "Unlure takes the hook out." and one line. A tap skips the wait.
/// Ports Android `S3Unlure` (UnrotSetup3Plan.kt).
struct S3UnlureName: View {
    /// Told when "Un" arrives, so the page around it can turn from red to morning.
    var onCut: () -> Void = {}
    @State private var cutAt: Date? = nil
    @State private var unWidth: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var cut: Bool { cutAt != nil }
    private let big = Font.system(size: 72, weight: .light, design: .serif)

    private func doCut() {
        guard cutAt == nil else { return }
        withAnimation(reduceMotion ? nil : .timingCurve(0.2, 0.8, 0.2, 1, duration: 0.9)) { cutAt = Date() }
        onCut()
        guard !reduceMotion else { return }
        S3Haptic.tick()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { S3Haptic.confirm() }
    }

    var body: some View {
        S3Page {
            S3AirAbove()
            VStack(spacing: 0) {
                ZStack(alignment: .top) {
                    word.padding(.top, 36)
                    hook.offset(x: 34, y: 112)
                }
                .frame(maxWidth: .infinity).frame(height: 250, alignment: .top)
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: S3T.unlureSpoken))
                .accessibilityAddTraits(.isHeader)
                ZStack(alignment: .top) {
                    VStack(spacing: 2) {
                        Text(verbatim: S3T.unlureA1).font(.s3Display(21, weight: .regular)).foregroundStyle(S3Color.ink)
                        Text(verbatim: S3T.unlureA2).font(.s3Display(21, weight: .regular)).foregroundStyle(S3Color.ink2)
                    }
                    .opacity(cut ? 0 : 1)
                    .accessibilityHidden(cut)
                    VStack(spacing: 4) {
                        Text(verbatim: S3T.unlureB1).font(.s3Display(21, weight: .regular)).foregroundStyle(S3Color.gold2)
                        Text(verbatim: S3T.unlureB2).font(.system(size: 15.5)).foregroundStyle(S3Color.ink2)
                    }
                    .opacity(cut ? 1 : 0)
                    .accessibilityHidden(!cut)
                }
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: 300).frame(maxWidth: .infinity, minHeight: 96, alignment: .top)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.7).delay(0.9), value: cut)
            }
            .contentShape(Rectangle())
            .onTapGesture { doCut() }
            S3AirBelow()
        }
        .task {
            if reduceMotion { cutAt = .distantPast; onCut(); return }
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            if !Task.isCancelled { doCut() }
        }
    }

    private var word: some View {
        HStack(alignment: .lastTextBaseline, spacing: 0) {
            Text(verbatim: "Un").font(big).tracking(-1.4).foregroundStyle(S3Color.gold2).lineLimit(1)
                .fixedSize()
                .background(GeometryReader { g in Color.clear.onAppear { unWidth = g.size.width } })
                .frame(width: unWidth * (cut ? 1 : 0), alignment: .trailing)
                .clipped()
                .opacity(cut ? 1 : 0)
            ZStack {
                Text(verbatim: "lure").foregroundStyle(S3Color.ember).opacity(cut ? 0 : 1)
                Text(verbatim: "lure").foregroundStyle(S3Color.gold2).opacity(cut ? 1 : 0)
            }
            .font(big).tracking(-1.4).lineLimit(1).fixedSize()
        }
    }

    private var hook: some View {
        TimelineView(.animation(minimumInterval: 1 / 60, paused: reduceMotion)) { tl in
            let fallRaw = cutAt.map { s3bClamp((tl.date.timeIntervalSince($0) - 0.5) / 1.1) } ?? 0
            let fall = reduceMotion ? (cut ? 1 : 0) : fallRaw
            let swing = reduceMotion ? 0 : 7 * sin(tl.date.timeIntervalSinceReferenceDate * 2 * .pi / 2.6)
            let deg = cut ? 40 * fall : swing
            if fall < 1 {
                S3BHook(color: Color(red: 0.88, green: 0.75, blue: 0.48), line: true)
                    .frame(width: 64, height: 64 * 150 / 72)
                    .rotationEffect(.degrees(deg), anchor: UnitPoint(x: 0.5, y: 0))
                    .offset(y: 260 * fall * fall)
                    .opacity(1 - fall)
            }
        }
        .frame(width: 64, height: 64 * 150 / 72, alignment: .top)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - Every hook, cut

/// Five hooks, each named in ember. One after another, every 650 ms, the hook drops away, the brass
/// object of the answer lands in its place and the answer is written in gold.
/// Ports Android `S3Solve` (UnrotSetup3Story.kt), with the answers an iPhone really has (`S3T.solveIOS`).
struct S3Solve: View {
    @State private var cut = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let rows = S3T.solveIOS
        S3Page {
            S3Title(S3T.solveTitle, em: S3T.solveTitleEm)
            S3AirAbove()
            VStack(spacing: 0) {
                ForEach(Array(rows.enumerated()), id: \.offset) { i, row in
                    if i > 0 { Rectangle().fill(S3Color.edge).frame(height: 1) }
                    S3BSolveRow(hook: row.hook, answer: row.answer, art: row.art, on: cut > i, reduce: reduceMotion)
                }
            }
            .s3Lit(radius: 22)
            .padding(.top, 18)
            S3AirBelow()
        }
        .task {
            if reduceMotion { cut = rows.count; return }
            guard cut < rows.count else { return }
            try? await Task.sleep(nanoseconds: 500_000_000)
            while cut < rows.count && !Task.isCancelled {
                cut += 1
                S3Haptic.tick()
                try? await Task.sleep(nanoseconds: 650_000_000)
            }
        }
    }
}

private struct S3BSolveRow: View {
    let hook: String
    let answer: String
    let art: String?
    let on: Bool
    let reduce: Bool

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                S3BHook(color: S3Color.ember)
                    .frame(width: 22, height: 22 * 150 / 72)
                    .rotationEffect(.degrees(on ? 30 : -8), anchor: .top)
                    .offset(y: on ? 40 : -6)
                    .opacity(on ? 0 : 1)
                    .animation(reduce ? nil : .timingCurve(0.5, 0, 0.8, 0.5, duration: 0.65), value: on)
                S3Well(art, size: 56)
                    .scaleEffect(on ? 1 : 0.6)
                    .opacity(on ? 1 : 0)
                    .animation(reduce ? nil : .spring(response: 0.42, dampingFraction: 0.5), value: on)
            }
            .frame(width: 56, height: 56)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: hook).font(.system(size: 14))
                    .strikethrough(on, color: S3Color.ink3)
                    .foregroundStyle(on ? S3Color.ink3 : s3bHex(0xFF9A90))
                Text(verbatim: answer).font(.s3Display(18, weight: .regular)).foregroundStyle(S3Color.gold2)
                    .opacity(on ? 1 : 0)
                    .offset(x: on ? 0 : -6)
            }
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .animation(reduce ? nil : .easeInOut(duration: 0.65), value: on)
        }
        .padding(.horizontal, 12).padding(.vertical, 9)
        .accessibilityElement(children: .combine)
    }
}

// MARK: - The glass

private let s3bFeedCards: [(top: UInt32, bottom: UInt32, user: String, likes: String, comments: String)] = [
    (0x5A3B2A, 0x1D120C, "@cityrunner", "84K", "1.2K"), (0x27405A, 0x0D1620, "@deepsea.daily", "1.1M", "8K"),
    (0x4A2D52, 0x170D1B, "@late.night.cook", "302K", "4K"), (0x2F4A33, 0x0F1A11, "@trailcam", "56K", "910"),
    (0x5A4A26, 0x1C170B, "@fit.in.60", "19K", "402"), (0x3A3A40, 0x121214, "@quick.facts", "640K", "6K"),
]

/// A short-video feed, drawn: a video per card with like, comment and share marks and their counts, the
/// @user and a caption, "Following · For You" on top and the progress line. It cuts to the next video
/// every unit of `clock` (1.7 s on the page).
private func s3bDrawFeed(_ g: inout GraphicsContext, _ size: CGSize, clock: Double) {
    let w = size.width, h = size.height
    let card = Int(clock), part = clock - Double(card)
    let f = s3bClamp((part - 0.88) / 0.12)
    let flick = CGFloat(f * f * (3 - 2 * f))
    func label(_ s: String, _ size: CGFloat, _ x: CGFloat, _ y: CGFloat, alpha: Double = 1, bold: Bool = false, center: Bool = false) {
        g.draw(Text(verbatim: s).font(.system(size: size, weight: bold ? .bold : .regular)).foregroundColor(.white.opacity(alpha)),
               at: CGPoint(x: x, y: y), anchor: center ? .top : .topLeading)
    }
    for i in 0...1 {
        let c = s3bFeedCards[(card + i) % s3bFeedCards.count]
        let y = (CGFloat(i) - flick) * h
        g.fill(Path(CGRect(x: 0, y: y, width: w, height: h)),
               with: .linearGradient(Gradient(colors: [s3bHex(c.top), s3bHex(c.bottom)]), startPoint: CGPoint(x: w * 0.2, y: y), endPoint: CGPoint(x: w * 0.8, y: y + h * 0.75)))
        let glow = CGPoint(x: w * (0.45 + 0.1 * CGFloat(part)), y: y + h * 0.42)
        g.fill(Path(ellipseIn: CGRect(x: glow.x - w * 0.5, y: glow.y - w * 0.5, width: w, height: w)),
               with: .radialGradient(Gradient(colors: [.white.opacity(0.16), .clear]), center: glow, startRadius: 0, endRadius: w * 0.5))
        // The video's subject, so every frame is full from top to bottom: a figure in soft light,
        // standing on a lighter ground that runs to the bottom of the screen.
        let ground = y + h * 0.66
        g.fill(Path(CGRect(x: 0, y: ground, width: w, height: h * 0.34)),
               with: .linearGradient(Gradient(colors: [s3bHex(c.top, 0.9), s3bHex(c.bottom, 0.95)]),
                                     startPoint: CGPoint(x: 0, y: ground), endPoint: CGPoint(x: 0, y: y + h)))
        let fx = w * (0.42 + 0.06 * CGFloat((card + i) % 3))
        let head = w * 0.13
        g.fill(Path(ellipseIn: CGRect(x: fx - head, y: y + h * 0.34 - head, width: head * 2, height: head * 2)),
               with: .color(.black.opacity(0.42)))
        g.fill(Path(roundedRect: CGRect(x: fx - w * 0.22, y: y + h * 0.34 + head * 1.15, width: w * 0.44, height: ground - (y + h * 0.34 + head * 1.15) + h * 0.04),
                    cornerRadius: w * 0.16),
               with: .color(.black.opacity(0.42)))
        g.fill(Path(CGRect(x: 0, y: y + h * 0.6, width: w, height: h * 0.4)),
               with: .linearGradient(Gradient(colors: [.clear, .black.opacity(0.6)]), startPoint: CGPoint(x: 0, y: y + h * 0.6), endPoint: CGPoint(x: 0, y: y + h)))
        let ix = w * 0.82, icon = w * 0.09
        let counts = [c.likes, c.comments, S3T.glShare]
        for k in 0..<3 {
            let cy = y + h - w * 0.22 - CGFloat(2 - k) * w * 0.19 - icon
            g.fill(s3bFeedMark(k, icon).offsetBy(dx: ix, dy: cy), with: .color(.white))
            label(counts[k], w * 0.04, ix + icon / 2, cy + icon + w * 0.01, bold: true, center: true)
        }
        label(c.user, w * 0.05, w * 0.05, y + h - w * 0.19, bold: true)
        label(S3T.glCaptions[(card + i) % S3T.glCaptions.count], w * 0.044, w * 0.05, y + h - w * 0.12, alpha: 0.92)
        if i == 0 {
            g.fill(Path(CGRect(x: 0, y: y + h - h * 0.008, width: w * CGFloat(min(1, part / 0.8)), height: h * 0.008)), with: .color(.white.opacity(0.85)))
        }
    }
    label(S3T.glFollowing, w * 0.05, w * 0.36, w * 0.09, alpha: 0.65, bold: true, center: true)
    label(S3T.glForYou, w * 0.05, w * 0.66, w * 0.09, bold: true, center: true)
    g.fill(Path(CGRect(x: w * 0.58, y: w * 0.09 + w * 0.075, width: w * 0.16, height: w * 0.006)), with: .color(.white))
}

/// The whole idea in one move. A short-video feed runs in a small phone; the clear dome hangs above it,
/// swaying. Pull it down, or tap, and it lands with a squash, a glint crosses the glass, the feed freezes
/// and drains of colour, and the real iPhone shield comes up inside the phone. The button under the page
/// works from the first moment. Ports Android `S3Glass` (UnrotSetup3Polish.kt).
struct S3Glass: View {
    @State private var covered = false
    /// The dome's way down, 0 lifted to 1 over the phone, while it is dragged or resting.
    @State private var dragDown: CGFloat = 0
    @State private var dragFrom: CGFloat? = nil
    /// A movement on its own: from where, to where (0 or 1), since when.
    @State private var moveFrom: CGFloat = 0
    @State private var moveTo: CGFloat = 0
    @State private var moveStart: Date? = nil
    @State private var closed = false
    @State private var still = false
    @State private var frozen = 0.4
    @State private var start = Date()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    // The stage, worked out from the height the page has (300 to 560 points), top to bottom:
    //   the lifted dome (scale `lifted`), a gap of `gap` points that holds "Pull down", the phone, and
    //   under it the landed dome's base and a little floor. Landed, the dome (jar3_dome, 470 × 889: the
    //   knob in the top 10 %, the round shoulder down to about 20 %, the rim in the last 6 %) covers the
    //   phone whole: the phone's top sits at 20 % of the dome, its bottom at 93 %, just above the rim.
    //   So stageH = lifted·domeH + gap + 0.80·domeH + floor, and the phone is 0.73·domeH tall.
    //   At 560 the dome is capped at 370 (phone 130 × 270, stage 469); at 300 the dome is 224
    //   (phone 79 × 164); the hint, the lifted dome and the phone never overlap at any height.
    private let lifted: CGFloat = 0.36
    private let gap: CGFloat = 30
    private let floorGap: CGFloat = 10
    private let phoneTopAt: CGFloat = 0.20
    private let phoneBottomAt: CGFloat = 0.93

    /// The height the page leaves for the stage: the screen less the safe area, the top bar, the title
    /// and line, and the button area; kept between 300 and 560.
    private var room: CGFloat {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        let insets = scene?.windows.first(where: \.isKeyWindow)?.safeAreaInsets ?? scene?.windows.first?.safeAreaInsets ?? .zero
        let h = UIScreen.main.bounds.height - insets.top - insets.bottom - 240
        return min(560, max(300, h))
    }
    private var domeH: CGFloat {
        let byHeight = (room - gap - floorGap) / (lifted + (1 - phoneTopAt))
        let byWidth = (min(UIScreen.main.bounds.width, 560) - 44) * 889 / 470
        return min(370, byHeight, byWidth)
    }
    private var domeW: CGFloat { domeH * 470 / 889 }
    private var phoneH: CGFloat { domeH * (phoneBottomAt - phoneTopAt) }
    private var phoneW: CGFloat { phoneH * 0.48 }
    /// The phone's top: under the lifted dome and the hint's gap.
    private var phoneTop: CGFloat { domeH * lifted + gap }
    /// Where the landed dome's top sits.
    private var travel: CGFloat { phoneTop - domeH * phoneTopAt }
    /// The table line: the landed dome's bottom edge.
    private var baseY: CGFloat { travel + domeH }
    private var stageH: CGFloat { baseY + floorGap }

    private func clock(_ now: Date) -> Double {
        (now.timeIntervalSince(start) / 1.7).truncatingRemainder(dividingBy: Double(s3bFeedCards.count))
    }

    /// Where the dome is at `now`: the drag, or a damped spring after a landing or a let-go.
    private func down(_ now: Date) -> CGFloat {
        if reduceMotion { return covered ? 1 : dragDown }
        guard let moveStart else { return dragDown }
        let t = max(0, now.timeIntervalSince(moveStart))
        if moveTo >= 1 { return 1 - (1 - moveFrom) * CGFloat(exp(-6 * t) * cos(9 * t)) }
        return moveFrom * CGFloat(exp(-9 * t))
    }

    private func land() {
        guard !covered else { return }
        let now = Date()
        frozen = reduceMotion ? 0.4 : clock(now)
        moveFrom = down(now)
        moveTo = 1
        moveStart = now
        covered = true
        S3Haptic.confirm()
        withAnimation(reduceMotion ? nil : .easeOut(duration: 0.65).delay(0.65)) { closed = true }
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.5).delay(0.8)) { still = true }
    }

    var body: some View {
        S3Page {
            ZStack(alignment: .topLeading) {
                S3Title(S3T.glTitle, em: S3T.glTitleEm).opacity(covered ? 0 : 1).accessibilityHidden(covered)
                S3Title(S3T.glDoneTitleIOS, em: S3T.glDoneEm).opacity(covered ? 1 : 0).accessibilityHidden(!covered)
            }
            .animation(reduceMotion ? nil : .easeInOut(duration: 0.45), value: covered)
            ZStack(alignment: .topLeading) {
                S3Sub(S3T.glBody).opacity(covered ? 0 : 1).accessibilityHidden(covered)
                S3Sub(S3T.glDoneBody).opacity(covered ? 1 : 0).accessibilityHidden(!covered)
            }
            .animation(reduceMotion ? nil : .easeInOut(duration: 0.45), value: covered)
            .padding(.top, 6)
            S3AirAbove()
            stage.padding(.top, 10)
            S3AirBelow()
        }
    }

    private var stage: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { tl in
            let now = tl.date
            let p = down(now)
            ZStack(alignment: .top) {
                // The lamp under the glass, lit when it lands: centred on the table line.
                Ellipse()
                    .fill(RadialGradient(colors: [s3bHex(0xFFE2A0, 0.5), S3Color.gold.opacity(0.12), .clear], center: .center, startRadius: 0, endRadius: domeW * 0.75))
                    .frame(width: domeW * 1.5, height: domeH * 0.16)
                    .opacity(closed ? 1 : 0)
                    .offset(y: baseY - domeH * 0.08)
                phone(clock: covered || reduceMotion ? frozen : clock(now), dim: p)
                    .offset(y: phoneTop)
                dome(p: p, now: now)
                if !covered {
                    // In the gap kept for it between the lifted dome and the phone: 14 points of words
                    // bobbing 3 points, at least 6 points clear of each.
                    let bob = reduceMotion ? 0 : sin(now.timeIntervalSince(start) * 2 * .pi / 1) * 0.5 + 0.5
                    Text(verbatim: S3T.glPull.uppercased()).font(.system(size: 12, weight: .semibold)).tracking(1.8).foregroundStyle(S3Color.gold)
                        .lineLimit(1).fixedSize()
                        .frame(height: 14)
                        .offset(y: domeH * lifted + (gap - 14 - 3) / 2 + 3 * bob)
                        .opacity(Double(max(0, 1 - p * 4)) * (0.6 + 0.4 * (1 - bob)))
                        .accessibilityHidden(true)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        }
        .frame(maxWidth: .infinity).frame(height: stageH)
        .contentShape(Rectangle())
        .onTapGesture { land() }
        .gesture(DragGesture(minimumDistance: 4)
            .onChanged { v in
                if dragFrom == nil { dragFrom = down(Date()); moveStart = nil }
                dragDown = min(1, max(0, (dragFrom ?? 0) + v.translation.height / 220))
            }
            .onEnded { _ in
                dragFrom = nil
                if dragDown > 0.3 { land() } else { moveFrom = dragDown; moveTo = 0; moveStart = Date(); dragDown = 0 }
            }, including: covered ? .none : .all)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: covered ? S3T.glDoneTitleIOS : S3T.glPull))
        .accessibilityAddTraits(covered ? [] : .isButton)
        .accessibilityAction { land() }
    }

    private func phone(clock: Double, dim: CGFloat) -> some View {
        let shape = RoundedRectangle(cornerRadius: phoneW * 0.15, style: .continuous)
        return ZStack {
            Canvas { g, size in s3bDrawFeed(&g, size, clock: clock) }
                .frame(width: phoneW, height: phoneH)
                .saturation(still ? 0.3 : 1)
                .overlay(s3bHex(0x0B0906).opacity(covered ? (still ? 0.4 : 0.62) : 0.62 * Double(min(1, max(0, dim)))))
                .overlay(
                    Rectangle().fill(LinearGradient(colors: [.clear, s3bHex(0xFFF6DC, 0.35), .clear], startPoint: UnitPoint(x: 0.25, y: 0), endPoint: UnitPoint(x: 0.75, y: 0.45)))
                        .opacity(still ? 1 : 0)
                )
            S3BShieldCard(app: S3T.sampleApp)
                .scaleEffect(phoneW / 220)
                .frame(width: phoneW, height: phoneH)
                .offset(y: phoneH * (closed ? 0 : 1))
                .opacity(closed ? 1 : 0)
        }
        .frame(width: phoneW, height: phoneH)
        .clipShape(shape)
        .overlay(shape.strokeBorder(Color.white.opacity(0.16), lineWidth: 1.2))
        .overlay(shape.strokeBorder(S3Color.gold.opacity(closed ? 0.5 : 0), lineWidth: 1.5))
        .accessibilityHidden(true)
    }

    private func dome(p: CGFloat, now: Date) -> some View {
        let s = lifted + (1 - lifted) * min(1, p)
        // Lifted, it sways a little: the one thing on the page that asks to be moved.
        let sway: CGFloat = p < 0.02 && !reduceMotion && !covered ? CGFloat(sin(now.timeIntervalSince(start) * 2 * .pi / 1.5)) * 5 : 0
        // After landing: 1.025 / 0.97 with a 5 pt dip, then 0.99 / 1.015 with a 3 pt lift, then still.
        let q = moveStart.map { covered ? now.timeIntervalSince($0) / 0.6 - 0.55 : -1 } ?? -1
        let (sx, sy, dy): (CGFloat, CGFloat, CGFloat) = {
            if reduceMotion || q <= 0 || q >= 1 { return (1, 1, 0) }
            if q < 0.35 { let i = CGFloat(q / 0.35); return (1 + 0.025 * i, 1 - 0.03 * i, 5 * i) }
            if q < 0.65 { let i = CGFloat((q - 0.35) / 0.3); return (1.025 - 0.035 * i, 0.97 + 0.045 * i, 5 - 8 * i) }
            let i = CGFloat((q - 0.65) / 0.35); return (0.99 + 0.01 * i, 1.015 - 0.015 * i, -3 + 3 * i)
        }()
        let glintT = (now.timeIntervalSince(start) / 4.5).truncatingRemainder(dividingBy: 1)
        return Image("jar3_dome").resizable()
            .frame(width: domeW, height: domeH)
            .overlay {
                if !reduceMotion && glintT > 0.55 {
                    let g = (glintT - 0.55) / 0.45
                    LinearGradient(colors: [.clear, s3bHex(0xFFF8E1, 0.45), .clear], startPoint: .leading, endPoint: .trailing)
                        .frame(width: domeW * 0.3, height: domeH * 1.2)
                        .rotationEffect(.degrees(18))
                        .offset(x: domeW * CGFloat(-0.3 + 1.6 * g) - domeW * 0.5)
                        .frame(width: domeW, height: domeH)
                        .mask(Image("jar3_dome").resizable())
                        .blendMode(.screen)
                }
            }
            // The squash keeps the rim on the table: the top moves, not the bottom.
            .scaleEffect(x: sx, y: sy, anchor: .bottom)
            .offset(y: dy + sway)
            .scaleEffect(s, anchor: .top)
            .offset(y: travel * p)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

// MARK: - An urge is a wave

/// The wave plays by itself in about four seconds: a dot rides up and over, one large line changes with
/// it ("It rises." "It peaks." "It passes."), then one sentence stays. Tapping the wave plays it again,
/// the phone humming along it and a gold ring at the dot for each buzz.
/// Ports Android `S3Wave` (UnrotSetup3Story.kt).
struct S3Wave: View {
    @State private var run = 0
    @State private var runAt = Date().addingTimeInterval(0.35)
    @State private var playing = true
    @State private var finished = false
    @State private var ringAt = 0.0
    @State private var ringStart = Date.distantPast
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private static let length = 4.2

    private func progress(_ now: Date) -> Double {
        if reduceMotion || !playing { return 1 }
        return s3bClamp(now.timeIntervalSince(runAt) / Self.length)
    }

    private static func phase(_ t: Double) -> Int { t < 0.36 ? 0 : (t < 0.64 ? 1 : 2) }

    var body: some View {
        S3Page(spacing: 0) {
            S3Title(S3T.waveTitle, em: S3T.waveTitleEm)
            S3AirAbove()
            TimelineView(.animation(minimumInterval: 1 / 60, paused: reduceMotion || !playing)) { tl in
                let t = progress(tl.date)
                let done = t >= 1
                let phase = Self.phase(t)
                VStack(spacing: 0) {
                    card(t: t, now: tl.date, phase: phase, done: done).padding(.top, 18)
                    bigLine(done ? 3 : phase).padding(.top, 26)
                }
            }
            S3Sub(S3T.waveSub, center: true)
                .opacity(finished ? 1 : 0)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.6), value: finished)
                .padding(.top, 8)
            S3AirBelow()
            Text(verbatim: finished ? S3T.waveFineAgain : S3T.waveFine).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity).padding(.top, 10).padding(.bottom, 8)
        }
        .task(id: run) { await play() }
    }

    private func play() async {
        if reduceMotion { finished = true; playing = false; return }
        if run > 0 { runAt = Date(); playing = true }
        var last = -1
        var nextBuzz = Date()
        while !Task.isCancelled {
            let now = Date()
            let t = now.timeIntervalSince(runAt) / Self.length
            if t >= 1 { break }
            if t >= 0 {
                let ph = Self.phase(t)
                if ph != last { last = ph; if ph == 1 { S3Haptic.confirm() } else { S3Haptic.tick() } }
                // Played again by a tap, the phone hums along the wave: faster and nearer the top.
                if run > 0 && now >= nextBuzz {
                    let level = max(0, sin(t * .pi))
                    UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: 0.4 + 0.6 * level)
                    ringAt = t
                    ringStart = now
                    nextBuzz = now.addingTimeInterval(0.42 - 0.3 * level)
                }
            }
            try? await Task.sleep(nanoseconds: 30_000_000)
        }
        guard !Task.isCancelled else { return }
        playing = false
        finished = true
    }

    private func card(t: Double, now: Date, phase: Int, done: Bool) -> some View {
        Button { run += 1 } label: {
            VStack(spacing: 0) {
                Canvas { g, size in drawWave(&g, size, t: t, now: now) }
                    .aspectRatio(2, contentMode: .fit)
                    .accessibilityHidden(true)
                HStack {
                    ForEach(0..<3, id: \.self) { i in
                        if i > 0 { Spacer() }
                        Text(verbatim: S3T.wavePhases[i].uppercased()).font(.system(size: 12, weight: .semibold)).tracking(1.2)
                            .foregroundStyle(done || i == phase ? S3Color.gold2 : (i < phase ? S3Color.ink2 : S3Color.ink3))
                    }
                }
                .padding(.top, 10)
                .accessibilityHidden(true)
            }
            .padding(.horizontal, 16).padding(.top, 22).padding(.bottom, 14)
            .s3Lit(radius: 22)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: S3T.waveReplay))
    }

    private func drawWave(_ g: inout GraphicsContext, _ size: CGSize, t: Double, now: Date) {
        let k = size.width / 300
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * k, y: y * k) }
        var wave = Path()
        wave.move(to: p(0, 135))
        wave.addCurve(to: p(150, 15), control1: p(60, 135), control2: p(100, 15))
        wave.addCurve(to: p(300, 135), control1: p(200, 15), control2: p(240, 135))
        g.stroke(wave, with: .color(Color.white.opacity(0.14)), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
        func point(_ f: Double) -> CGPoint { f <= 0 ? p(0, 135) : (wave.trimmedPath(from: 0, to: CGFloat(min(1, f))).currentPoint ?? p(300, 135)) }
        let at = point(t)
        g.drawLayer { l in
            l.clip(to: Path(CGRect(x: 0, y: 0, width: at.x, height: size.height)))
            var fill = wave
            fill.addLine(to: p(300, 150)); fill.addLine(to: p(0, 150)); fill.closeSubpath()
            l.fill(fill, with: .color(S3Color.gold.opacity(0.13)))
            l.stroke(wave, with: .linearGradient(Gradient(colors: [S3Color.gold, s3bHex(0xEFD6A0)]), startPoint: .zero, endPoint: CGPoint(x: size.width, y: 0)),
                     style: StrokeStyle(lineWidth: 3, lineCap: .round))
        }
        let lv = s3bClamp(Double((135 * k - at.y) / (120 * k)))
        let ringT = now.timeIntervalSince(ringStart) / 0.45
        if run > 0 && ringT >= 0 && ringT < 1 {
            let rp = point(ringAt)
            let rl = s3bClamp(Double((135 * k - rp.y) / (120 * k)))
            let e = 1 - (1 - ringT) * (1 - ringT)
            let r = CGFloat(10 + 22 * rl * e) * k / 1.2
            g.stroke(Path(ellipseIn: CGRect(x: rp.x - r, y: rp.y - r, width: r * 2, height: r * 2)), with: .color(S3Color.gold.opacity(0.8 * (1 - ringT))), lineWidth: 2)
        }
        let halo = CGFloat(16 + 8 * lv) * k / 1.2
        g.fill(Path(ellipseIn: CGRect(x: at.x - halo, y: at.y - halo, width: halo * 2, height: halo * 2)), with: .color(S3Color.gold.opacity(0.35)))
        let dot = CGFloat(8 + 3 * lv) * k / 1.2
        g.fill(Path(ellipseIn: CGRect(x: at.x - dot, y: at.y - dot, width: dot * 2, height: dot * 2)), with: .color(s3bHex(0xFFF4D8)))
    }

    @ViewBuilder private func bigLine(_ n: Int) -> some View {
        Group {
            if n == 3 {
                S3Title(S3T.waveEnd, em: S3T.waveEndEm, center: true, size: 30)
            } else {
                Text(verbatim: S3T.waveSays[n]).font(.s3Display(30, weight: .regular))
                    .foregroundStyle(n == 1 ? S3Color.gold2 : S3Color.ink)
                    .multilineTextAlignment(.center).frame(maxWidth: .infinity)
            }
        }
        .id(n)
        .transition(.opacity)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.35), value: n)
        .frame(minHeight: 40)
    }
}

// MARK: - The three films

/// The three films on iPhone, each a phone that plays by itself in an 8.4 s loop with a three-line legend
/// lighting the line that is happening: 0 an adult page closes in Safari (Unlure's closed page, then a
/// brass lock); 1 an app you picked asks first (the Screen Time shield, drawn), and you tap Close; 2 a
/// breath first (Pause first, the 10-second ring, then "Open for 5 minutes" / "Keep it closed").
/// The films name YouTube, Instagram, Snapchat and TikTok in turn, one per loop (names only).
/// Ports Android `DemoStep` / `S3AdultFilm` (UnrotSetupSteps.kt, UnrotSetup3Round4C.kt).
/// - index: 0, 1 or 2.
/// - note: the person's note so far (may be empty); film 0 shows it in quotes when there is one.
struct S3Film: View {
    let index: Int
    let note: String
    @State private var start = Date()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    static let loop = 8400.0

    var body: some View {
        let titles = [(S3T.film0Title, S3T.film0Em), (S3T.film1Title, S3T.film1Em), (S3T.film2Title, S3T.film2Em)]
        let i = max(0, min(2, index))
        let title = titles[i]
        S3Page {
            S3Title(title.0, em: title.1)
            S3AirAbove()
            TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { tl in
                let elapsed = max(0, tl.date.timeIntervalSince(start)) * 1000
                let ms = reduceMotion ? [4200.0, 4200, 6200][i] : elapsed.truncatingRemainder(dividingBy: Self.loop)
                let loop = reduceMotion ? 0 : Int(elapsed / Self.loop) % S3T.filmApps.count
                S3BFilmBlock(index: i, ms: ms, app: S3T.filmApps[loop], note: note, reduce: reduceMotion)
            }
            .padding(.top, 14)
            S3AirBelow()
        }
    }
}

private struct S3BFilmBlock: View {
    let index: Int
    let ms: Double
    let app: String
    let note: String
    let reduce: Bool

    private let phoneW: CGFloat = 145
    private let phoneH: CGFloat = 290

    var body: some View {
        let step = reduce ? (index == 2 ? 2 : 1) : (ms < 2600 ? 0 : (ms < 5400 ? 1 : 2))
        let legend = index == 0 ? S3T.film0Legend : (index == 1 ? S3T.film1Legend(app) : S3T.film2Legend)
        VStack(spacing: 16) {
            phone
            VStack(alignment: .leading, spacing: 8) {
                ForEach(0..<3, id: \.self) { n in
                    let lit = n == step
                    HStack(spacing: 10) {
                        Text(verbatim: "\(n + 1)").font(.system(size: 11, weight: .bold))
                            .foregroundStyle(lit ? S3Color.goldInk : S3Color.ink2)
                            .frame(width: 20, height: 20)
                            .background(Circle().fill(lit ? S3Color.gold : S3Color.stone))
                            .overlay(Circle().strokeBorder(S3Color.gold.opacity(lit ? 0 : 0.35), lineWidth: 1))
                        Text(verbatim: legend[n]).font(.system(size: 14.5, weight: lit ? .semibold : .regular))
                            .foregroundStyle(lit ? S3Color.ink : S3Color.ink2)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .opacity(lit ? 1 : 0.55)
                    .animation(reduce ? nil : .easeOut(duration: 0.3), value: lit)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 8)
            .accessibilityElement(children: .combine)
            // One film in the setup now (4 Dec): the pager dots went with the other two.
        }
    }

    private var phone: some View {
        let shape = RoundedRectangle(cornerRadius: 26, style: .continuous)
        let shielded = index == 0 ? (reduce ? 1 : s3bRamp(2600, 3000, ms) * (1 - s3bRamp(8000, 8300, ms))) : 0
        let fade = reduce ? 1 : s3bRamp(0, 250, ms) * (1 - s3bRamp(8100, 8400, ms))
        return ZStack(alignment: .top) {
            // Two soft rings leave the frame half a second apart when the page is closed.
            if index == 0 && !reduce {
                ForEach([2600.0, 3100.0], id: \.self) { from in
                    let t = (ms - from) / 1600
                    if t >= 0 && t <= 1 {
                        let e = 1 - (1 - t) * (1 - t)
                        shape.stroke(S3Color.gold.opacity(0.9 * (1 - e)), lineWidth: 2)
                            .frame(width: phoneW, height: phoneH)
                            .scaleEffect(1 + 0.18 * e)
                    }
                }
            }
            ZStack {
                s3bHex(0x0B0B0D)
                Group {
                    switch index {
                    case 0: S3BFilmAdult(ms: ms, note: note, reduce: reduce)
                    case 1: S3BFilmShield(ms: ms, app: app, reduce: reduce)
                    default: S3BFilmBreath(ms: ms, app: app, reduce: reduce)
                    }
                }
                .frame(width: 220, height: 440)
                .scaleEffect(phoneW / 220)
                .frame(width: phoneW, height: phoneH)
                .opacity(fade)
            }
            .frame(width: phoneW, height: phoneH)
            .clipShape(shape)
            .overlay(shape.strokeBorder(Color.white.opacity(0.16), lineWidth: 1.2))
            .overlay(shape.strokeBorder(S3Color.gold.opacity(0.35 * shielded), lineWidth: 2))
            .background(shape.fill(S3Color.gold.opacity(0.10 + 0.08 * shielded)).blur(radius: 30).scaleEffect(1.1))
            // The "Protected" mark, pinned to the top edge of the phone.
            if shielded > 0 {
                HStack(spacing: 5) {
                    Image("obj_shield").resizable().scaledToFit().frame(width: 22, height: 22)
                    Text(verbatim: S3T.filmProtected).font(.system(size: 12, weight: .semibold)).foregroundStyle(S3Color.gold2)
                }
                .padding(.leading, 4).padding(.trailing, 12).padding(.vertical, 3)
                .background(Capsule().fill(s3bHex(0x14110A, 0.92)))
                .overlay(Capsule().strokeBorder(S3Color.gold.opacity(0.6), lineWidth: 1))
                .scaleEffect(0.8 + 0.2 * shielded)
                .opacity(shielded)
                .offset(y: -14 + (1 - shielded) * 10)
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: phoneH + 16, alignment: .bottom)
        .accessibilityHidden(true)
    }
}

/// A brass finger that comes in, presses and leaves: `taps` holds where it presses and when it starts (ms).
private struct S3BFinger: View {
    let ms: Double
    let taps: [(at: CGPoint, start: Double)]

    var body: some View {
        ZStack {
            ForEach(Array(taps.enumerated()), id: \.offset) { _, tap in
                let t = ms - tap.start
                if t >= 0 && t <= 1400 {
                    let come = s3bRamp(0, 600, t)
                    let alpha = s3bRamp(0, 250, t) * (1 - s3bRamp(1100, 1350, t))
                    let press = t > 650 && t < 950
                    let from = CGPoint(x: tap.at.x + 60, y: tap.at.y + 90)
                    let x = from.x + (tap.at.x - from.x) * come
                    let y = from.y + (tap.at.y - from.y) * come
                    ZStack {
                        if press { Circle().fill(S3Color.gold.opacity(0.35)).frame(width: 34, height: 34).position(x: tap.at.x, y: tap.at.y) }
                        Image("obj_point").resizable().scaledToFit().frame(width: 44, height: 44)
                            .scaleEffect(press ? 0.88 : 1)
                            .position(x: x + 8, y: y + 20)
                    }
                    .opacity(alpha)
                }
            }
        }
        .frame(width: 220, height: 440)
        .allowsHitTesting(false)
    }
}

/// Film 1: the address types itself in Safari, the page starts to load, Unlure's closed page arrives,
/// then the brass lock: nothing saved about what it was.
private struct S3BFilmAdult: View {
    let ms: Double
    let note: String
    let reduce: Bool
    private static let dots = "••••••••.com"

    var body: some View {
        let count = Self.dots.count
        let typed = reduce ? count : min(count, max(0, Int(ms / 90)))
        let loadT = s3bClamp((ms - Double(count) * 90) / 1100)
        let load = reduce ? 0.62 : 0.62 * loadT * loadT
        let real = reduce ? 1 : s3bRamp(2600, 3000, ms)
        let gone = reduce ? 1 : s3bRamp(3200, 3500, ms)
        let lock = reduce ? 0 : s3bRamp(5400, 5800, ms)
        ZStack {
            s3bHex(0x101012)
            if gone < 1 { browser(typed: typed, load: load).opacity(1 - gone) }
            if real > 0 { closedPage.opacity(real * (1 - lock)).offset(y: (1 - real) * 50) }
            if lock > 0 {
                VStack(spacing: 16) {
                    Image("obj_lock").resizable().scaledToFit().frame(width: 84, height: 84)
                    Text(verbatim: S3T.filmSaved).font(.s3Display(22, weight: .regular)).foregroundStyle(S3Color.ink)
                        .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 26)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(s3bHex(0x060607))
                .opacity(lock)
            }
        }
    }

    /// Safari with its address bar at the bottom, the page that never arrives drawn as blank blocks.
    private func browser(typed: Int, load: Double) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.06)).frame(height: 140)
            RoundedRectangle(cornerRadius: 6).fill(Color.white.opacity(0.06)).frame(width: 140, height: 12)
            RoundedRectangle(cornerRadius: 6).fill(Color.white.opacity(0.06)).frame(width: 100, height: 12)
            Spacer(minLength: 0)
        }
        .opacity(0.5 * load / 0.62)
        .padding(.horizontal, 18).padding(.top, 40)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .overlay(alignment: .bottom) {
            VStack(spacing: 0) {
                GeometryReader { g in
                    Rectangle().fill(S3Color.gold.opacity(0.8)).frame(width: g.size.width * CGFloat(load), height: 3)
                }
                .frame(height: 3)
                HStack {
                    Text(verbatim: String(Self.dots.prefix(typed))).font(.system(size: 15)).tracking(1).foregroundStyle(S3Color.ink2).lineLimit(1)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 16).frame(height: 40)
                .background(Capsule().fill(Color.white.opacity(0.1)))
                .padding(.horizontal, 12).padding(.top, 8).padding(.bottom, 22)
            }
            .background(s3bHex(0x161618))
        }
    }

    /// Unlure's closed page (ios/UnrotWebExtension/blocked.html), with the person's note only when there is one.
    private var closedPage: some View {
        let said = note.trimmingCharacters(in: .whitespacesAndNewlines)
        return VStack(spacing: 0) {
            HStack {
                Text(verbatim: S3T.brand).font(.system(size: 10, weight: .semibold)).tracking(1.2).foregroundStyle(S3Color.ink)
                Spacer()
                Text(verbatim: S3T.film0Eyebrow.uppercased()).font(.system(size: 9, weight: .semibold)).tracking(1.2).foregroundStyle(S3Color.ink3)
            }
            .padding(.top, 26)
            Spacer(minLength: 0)
            Image("obj_shield").resizable().scaledToFit().frame(width: 84, height: 84)
            Text(verbatim: S3T.film0Closed).font(.s3Display(23, weight: .regular)).foregroundStyle(S3Color.ink)
                .multilineTextAlignment(.center).padding(.top, 14)
            Text(verbatim: said.isEmpty ? S3T.film0NoWay : S3T.quote(said)).font(.s3Display(14, weight: .regular))
                .foregroundStyle(said.isEmpty ? S3Color.ink2 : S3Color.gold2)
                .multilineTextAlignment(.center).lineLimit(3).padding(.top, 8)
            Text(verbatim: S3T.film0Help).font(.system(size: 13, weight: .semibold)).foregroundStyle(S3Color.goldInk)
                .padding(.horizontal, 26).frame(height: 38)
                .background(Capsule().fill(S3Color.gold))
                .padding(.top, 18)
            Spacer(minLength: 0)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background {
            ZStack {
                s3bHex(0x060607)
                RadialGradient(colors: [S3Color.gold.opacity(0.18), .clear], center: UnitPoint(x: 0.5, y: 0.35), startRadius: 0, endRadius: 160)
            }
        }
    }
}

/// The home screen the films start from: six brass apps, the first one named after the film's app.
private struct S3BHome: View {
    let app: String
    var pressed = false
    var dimFirst = 0.0

    static func center(_ i: Int) -> CGPoint { CGPoint(x: 40 + CGFloat(i % 3) * 70, y: 78 + CGFloat(i / 3) * 84) }

    var body: some View {
        let arts = ["obj_appplay", "obj_appcam", "obj_chat", "obj_map", "obj_music", "obj_book"]
        let names = [app] + S3T.filmHome
        ZStack {
            LinearGradient(colors: [s3bHex(0x1A1714), s3bHex(0x0C0B0A)], startPoint: .top, endPoint: .bottom)
            ForEach(0..<6, id: \.self) { i in
                VStack(spacing: 3) {
                    Image(arts[i]).resizable().scaledToFit().frame(width: 46, height: 46)
                    Text(verbatim: names[i]).font(.system(size: 10)).foregroundStyle(S3Color.ink2).lineLimit(1).minimumScaleFactor(0.7)
                }
                .frame(width: 66)
                .scaleEffect(i == 0 && pressed ? 0.9 : 1)
                .opacity(i == 0 ? 1 - 0.5 * dimFirst : 1)
                .position(x: Self.center(i).x, y: Self.center(i).y + 8)
            }
        }
        .frame(width: 220, height: 440)
    }
}

/// Film 2: the person taps an app they picked, the shield asks "Is this important?", they tap Close.
private struct S3BFilmShield: View {
    let ms: Double
    let app: String
    let reduce: Bool

    var body: some View {
        let up = reduce ? 1 : s3bRamp(2600, 3000, ms) * (1 - s3bRamp(6100, 6500, ms))
        ZStack {
            S3BHome(app: app, pressed: ms > 1750 && ms < 2050, dimFirst: reduce ? 0 : s3bRamp(6100, 6500, ms))
            S3BShieldCard(app: app, pressed: ms > 5750 && ms < 6050 ? 1 : 0)
                .offset(y: 440 * (1 - up))
            if !reduce {
                S3BFinger(ms: ms, taps: [(S3BHome.center(0), 1100), (CGPoint(x: 110, y: 374), 5100)])
            }
        }
        .frame(width: 220, height: 440)
    }
}

/// Film 3: "Pause first" on the shield, the 10-second ring in Unlure, then the two choices.
private struct S3BFilmBreath: View {
    let ms: Double
    let app: String
    let reduce: Bool

    var body: some View {
        let ringIn = reduce ? 1 : s3bRamp(2600, 2900, ms)
        let p = reduce ? 1 : s3bClamp((ms - 2900) / 2400)
        let seconds = Int((10 * (1 - p)).rounded(.up))
        let choices = reduce ? 1 : s3bRamp(5400, 5700, ms)
        ZStack {
            S3BShieldCard(app: app, pressed: ms > 1750 && ms < 2050 ? 2 : 0)
                .opacity(1 - ringIn)
            VStack(spacing: 0) {
                Spacer(minLength: 0)
                Text(verbatim: S3T.pauseRingTitle).font(.system(size: 20, weight: .bold, design: .rounded)).foregroundStyle(S3Color.ink)
                    .multilineTextAlignment(.center)
                ZStack {
                    Circle().stroke(Color.white.opacity(0.12), lineWidth: 8)
                    Circle().trim(from: 0, to: CGFloat(p))
                        .stroke(S3Color.gold, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    VStack(spacing: 2) {
                        Text(verbatim: "\(seconds)").font(.system(size: 42, weight: .bold, design: .rounded)).foregroundStyle(S3Color.ink)
                            .monospacedDigit()
                        Text(verbatim: p >= 1 ? S3T.pauseReady : S3T.pauseBreathe).font(.system(size: 11, weight: .semibold)).foregroundStyle(S3Color.ink2)
                    }
                }
                .frame(width: 126, height: 126)
                .padding(.top, 22)
                Spacer(minLength: 0)
                VStack(spacing: 6) {
                    Text(verbatim: S3T.pauseOpenFor(5)).font(.system(size: 14, weight: .semibold)).foregroundStyle(S3Color.goldInk)
                        .frame(maxWidth: .infinity).frame(height: 42)
                        .background(Capsule().fill(S3Color.gold))
                    Text(verbatim: S3T.pauseKeepClosed).font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(ms > 6950 && ms < 7250 ? S3Color.gold2 : S3Color.ink)
                        .padding(.horizontal, 12).frame(height: 32)
                        .background(Capsule().fill(Color.white.opacity(ms > 6950 && ms < 7250 ? 0.12 : 0)))
                }
                .opacity(choices)
            }
            .padding(.horizontal, 18).padding(.bottom, 22)
            .frame(width: 220, height: 440)
            .background(s3bHex(0x0E0D0B))
            .opacity(ringIn)
            if !reduce {
                S3BFinger(ms: ms, taps: [(CGPoint(x: 110, y: 404), 1100), (CGPoint(x: 110, y: 402), 6300)])
            }
        }
        .frame(width: 220, height: 440)
    }
}

// MARK: - A tree for every clean day

/// "A tree for every clean day.": the day in four trees rising in turn (the planted one with a soft
/// gold light), a hairline, and one card of three rules, each true on iPhone (TreeRuns in UnrotCore.swift):
/// a slip the person tells dries only that day's tree; a stopped page they tell cracks the glass and a
/// breath within ten minutes seals it; thirty clean days in a row grow a great tree.
/// Ports Android `S3Lives` (UnrotSetup3Round4B.kt).
struct S3Lives: View {
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private static func hour(_ h: Int) -> String {
        if AppLanguage.german { return "\(h % 24) Uhr" }
        let hh = h % 12 == 0 ? 12 : h % 12
        return "\(hh) \(h % 24 < 12 ? "am" : "pm")"
    }

    var body: some View {
        let day: [(art: String, size: CGFloat, label: String)] = [
            ("tree_sapling", 44, S3T.livesSeed),
            ("tree_olive", 58, S3T.livesYoung(Self.hour(TreeRuns.stageHour(3)))),
            ("tree_oak", 74, S3T.livesFull(Self.hour(TreeRuns.stageHour(4)))),
            ("tree_oak", 74, S3T.livesPlanted),
        ]
        S3Page {
            S3Title(S3T.livesTitle, em: S3T.livesMark)
            S3AirAbove()
            VStack(spacing: 6) {
                HStack(alignment: .bottom, spacing: 4) {
                    ForEach(Array(day.enumerated()), id: \.offset) { i, tree in
                        let last = i == day.count - 1
                        VStack(spacing: 6) {
                            ZStack {
                                if last {
                                    Circle()
                                        .fill(RadialGradient(colors: [S3Color.gold.opacity(0.42), S3Color.gold.opacity(0.10), .clear],
                                                             center: .center, startRadius: 0, endRadius: tree.size * 0.62))
                                        .frame(width: tree.size * 1.25, height: tree.size * 1.25)
                                }
                                Image(tree.art).resizable().scaledToFit().frame(width: tree.size, height: tree.size)
                            }
                            Text(verbatim: tree.label).font(.system(size: 11)).foregroundStyle(last ? S3Color.gold2 : S3Color.ink3)
                                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                        }
                        .frame(maxWidth: .infinity)
                        .opacity(shown ? 1 : 0)
                        .offset(y: shown ? 0 : 10)
                        .animation(reduceMotion ? nil : .easeInOut(duration: 0.6).delay(0.12 + Double(i) * 0.25), value: shown)
                    }
                }
                LinearGradient(colors: [.clear, S3Color.gold.opacity(0.5), .clear], startPoint: .leading, endPoint: .trailing)
                    .frame(height: 1.5)
            }
            .padding(.top, 6)
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: S3T.livesArt))
            rules.padding(.top, 18)
            S3AirBelow()
        }
        .onAppear { shown = true }
    }

    private var rules: some View {
        let rows: [(art: String, jar: Bool, title: String, body: String)] = [
            ("tree_dry", false, S3T.livesDry, S3T.livesDrySubIOS),
            ("jar3_cracked", true, S3T.livesSealIOS, S3T.livesSealSubIOS),
            ("tree_pine", false, S3T.livesGrows, S3T.livesGrowsBody(TreeRuns.greatRun)),
        ]
        return VStack(spacing: 0) {
            ForEach(Array(rows.enumerated()), id: \.offset) { i, row in
                if i > 0 { Rectangle().fill(S3Color.edge).frame(height: 1) }
                HStack(spacing: 13) {
                    Group {
                        if row.jar { S3Jar(row.art, size: 52) } else { Image(row.art).resizable().scaledToFit().frame(width: 48, height: 48) }
                    }
                    .frame(width: 52, height: 52)
                    .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: row.title).font(.system(size: 15, weight: .medium)).foregroundStyle(S3Color.ink)
                        Text(verbatim: row.body).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.horizontal, 15).padding(.vertical, 10)
                .accessibilityElement(children: .combine)
            }
        }
        .s3Lit(radius: 20)
    }
}

// MARK: - The first weeks

/// "The first weeks, honestly.": four stops on one thread, each with the tree it usually brings (dry,
/// olive, oak, gold), short lines, and the real date of day 30 in a gold pill.
/// Ports Android `S3Expect` (UnrotSetup3Polish.kt).
struct S3Expect: View {
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let trees: [(art: String, size: CGFloat)] = [("tree_dry", 58), ("tree_olive", 66), ("tree_oak", 74), ("tree_gold", 88)]
        let day30 = S3T.expectDay30(S3Date.short(Calendar.current.date(byAdding: .day, value: 29, to: Date()) ?? Date()))
        S3Page {
            S3Title(S3T.expectTitle, em: S3T.expectTitleEm)
            S3Sub(S3T.expectBody).padding(.top, 6)
            S3AirAbove()
            VStack(spacing: 0) {
                ForEach(0..<4, id: \.self) { i in
                    let last = i == 3
                    HStack(spacing: 0) {
                        Circle().fill(last ? S3Color.gold2 : S3Color.pit)
                            .overlay(Circle().strokeBorder(S3Color.gold.opacity(last ? 1 : 0.35 + 0.2 * Double(i)), lineWidth: 2))
                            .frame(width: 14, height: 14)
                        VStack(alignment: .leading, spacing: 2) {
                            if last {
                                Text(verbatim: day30).font(.system(size: 12, weight: .semibold)).foregroundStyle(s3bHex(0x241A06))
                                    .padding(.horizontal, 10).padding(.vertical, 3)
                                    .background(Capsule().fill(S3Color.gold))
                            } else {
                                S3Label(S3T.expectWeeks[i])
                            }
                            Text(verbatim: S3T.expect[i].title).font(.s3Display(last ? 22 : 20, weight: .regular))
                                .foregroundStyle(last ? S3Color.gold2 : S3Color.ink)
                                .padding(.top, last ? 5 : 0)
                            // Week 4 and day 30 say it in the title alone.
                            if i < 2 {
                                Text(verbatim: S3T.expect[i].body).font(.system(size: 13.5)).foregroundStyle(S3Color.ink2)
                            }
                        }
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.leading, 16).padding(.trailing, 8)
                        ZStack {
                            if last {
                                Circle()
                                    .fill(RadialGradient(colors: [S3Color.gold.opacity(0.30), .clear], center: .center, startRadius: 0, endRadius: trees[i].size * 0.75))
                                    .frame(width: trees[i].size * 1.5, height: trees[i].size * 1.5)
                            }
                            Image(trees[i].art).resizable().scaledToFit().frame(width: trees[i].size, height: trees[i].size)
                        }
                        .frame(width: 92)
                        .accessibilityHidden(true)
                    }
                    .frame(minHeight: last ? 104 : 88)
                    .accessibilityElement(children: .combine)
                    .opacity(shown ? 1 : 0)
                    .offset(y: shown ? 0 : 12)
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.5).delay(0.1 + Double(i) * 0.12), value: shown)
                }
            }
            .background(alignment: .topLeading) {
                // One thread through the weeks, thin at the start and gold at the end.
                GeometryReader { g in
                    LinearGradient(colors: [S3Color.gold.opacity(0.12), S3Color.gold.opacity(0.55)], startPoint: .top, endPoint: .bottom)
                        .frame(width: 2, height: max(0, g.size.height - 94))
                        .offset(x: 6, y: 44)
                }
                .accessibilityHidden(true)
            }
            .padding(.top, 14)
            S3AirBelow()
        }
        .onAppear { shown = true }
    }
}

// MARK: - The living background

/// The light tint for each part (Android `S3LivingTints`): warm gold, ember, moss, green-gold, gold.
private let s3bLivingTints: [(Double, Double, Double)] = [
    (0.906, 0.776, 0.518), (0.839, 0.431, 0.337), (0.549, 0.769, 0.541), (0.769, 0.816, 0.518), (0.957, 0.816, 0.541),
]

/// The state of the living background, kept in plain arrays so a frame allocates nothing: three fields
/// of light on slow paths, 24 specks of dust on a turning current, now and then a firefly, a breath of
/// light every half minute, and a gust through the dust on each page change. Port of Android `S3Living`.
private final class S3BLivingEngine: ObservableObject {
    private static let protoW = 375.0
    private static let dustCount = 24
    private static let steps = 16

    private var seed: UInt64 = 7
    private func r(_ a: Double, _ b: Double) -> Double {
        seed = seed &* 6364136223846793005 &+ 1442695040888963407
        return a + Double(seed >> 11) / Double(1 << 53) * (b - a)
    }
    private func newWave(_ into: inout [Double], _ at: Int) {
        into[at] = r(0.03, 0.09); into[at + 1] = r(0.08, 0.19); into[at + 2] = r(0.2, 0.37)
        into[at + 3] = r(0, 6.283); into[at + 4] = r(0, 6.283); into[at + 5] = r(0, 6.283)
    }
    private func wave(_ w: [Double], _ at: Int, _ t: Double) -> Double {
        sin(t * w[at] + w[at + 3]) + 0.6 * sin(t * w[at + 1] + w[at + 4]) + 0.3 * sin(t * w[at + 2] + w[at + 5])
    }

    private var t = 0.0
    private var last: Date? = nil
    private var protoH = 812.0
    private let fieldBase: [Double] = [0.5, 0.3, 250, 0.22, 0.68, 190, 0.8, 0.78, 170]
    private var fieldWaves = [Double](repeating: 0, count: 3 * 4 * 6)
    private var flow = [Double](repeating: 0, count: 18)
    private var dust = [Double](repeating: 0, count: 24 * 5)
    private var dustTw = [Double](repeating: 0, count: 24 * 6)
    private var fly = [Double](repeating: 0, count: 7)
    private var flyWave = [Double](repeating: 0, count: 6)
    private var nextFly = 0.0
    private var breath = 0.0
    private var nextBreath = 0.0
    private var gustPower = 0.0
    private var gustDir = 1.0
    private var tintFrom = 0
    private var tintTo = -1
    private var tintMix = 1.0
    // The tints are cached in `steps + 1` gradients and colours, rebuilt only when the part changes.
    private var softs: [Gradient] = []
    private var points: [Gradient] = []
    private var dustColors: [Color] = []
    private let hot = Gradient(stops: [.init(color: Color(red: 1, green: 0.941, blue: 0.769), location: 0),
                                       .init(color: Color(red: 1, green: 0.941, blue: 0.769).opacity(0.33), location: 0.3),
                                       .init(color: .clear, location: 1)])

    init() {
        for i in 0..<12 { newWave(&fieldWaves, i * 6) }
        for i in 0..<3 { newWave(&flow, i * 6) }
        for i in 0..<Self.dustCount {
            dust[i * 5] = r(0, Self.protoW); dust[i * 5 + 1] = r(0, 812); dust[i * 5 + 2] = r(0, 1)
            newWave(&dustTw, i * 6)
        }
        nextFly = r(14, 28)
        nextBreath = r(16, 30)
        part(0)
    }

    private var primed = false

    func part(_ p: Int, first: Bool = false) {
        defer { if first { primed = true } }
        let to = max(0, min(s3bLivingTints.count - 1, p))
        if to == tintTo { return }
        // The first part the flow names is simply there; later ones fade in from where the tint is now.
        if tintTo < 0 || !primed { tintFrom = to; tintMix = 1 } else { tintFrom = tintMix >= 0.5 ? tintTo : tintFrom; tintMix = 0 }
        tintTo = to
        let a = s3bLivingTints[tintFrom], b = s3bLivingTints[tintTo]
        softs = []; points = []; dustColors = []
        for s in 0...Self.steps {
            let f = Double(s) / Double(Self.steps)
            let c = Color(red: a.0 + (b.0 - a.0) * f, green: a.1 + (b.1 - a.1) * f, blue: a.2 + (b.2 - a.2) * f)
            softs.append(Gradient(stops: [.init(color: c, location: 0), .init(color: c.opacity(0.35), location: 0.55), .init(color: c.opacity(0), location: 1)]))
            points.append(Gradient(colors: [c, c.opacity(0)]))
            dustColors.append(c)
        }
    }

    func gust(_ forward: Bool) { gustPower = 1; gustDir = forward ? 1 : -1 }

    /// Moves everything on to `date` (at most a tenth of a second at a time).
    func advance(to date: Date) {
        guard let previous = last else { last = date; return }
        let dt = min(0.1, max(0, date.timeIntervalSince(previous)))
        last = date
        guard dt > 0 else { return }
        t += dt
        tintMix = min(1, tintMix + dt / 1.2)
        nextBreath -= dt
        if nextBreath < 0 { breath = 1; nextBreath = r(20, 40) }
        breath = max(0, breath - dt * 0.14)
        gustPower = max(0, gustPower - dt * 1.1)
        for i in 0..<Self.dustCount {
            let o = i * 5
            let x = dust[o], y = dust[o + 1], z = dust[o + 2]
            let ang = (wave(flow, 0, t * 0.22 + y * 0.004) + wave(flow, 6, t * 0.17 + x * 0.005)) * 1.3 + wave(flow, 12, t * 0.08) * 0.8
            let sp = 1.6 + z * 4.4
            dust[o + 3] += (cos(ang) * sp - dust[o + 3]) * dt * 0.7 - gustDir * gustPower * dt * (14 + z * 30)
            dust[o + 4] += (sin(ang) * sp - 2 - dust[o + 4]) * dt * 0.7
            var nx = x + dust[o + 3] * dt, ny = y + dust[o + 4] * dt
            if nx < -12 { nx = Self.protoW + 10 }
            if nx > Self.protoW + 12 { nx = -10 }
            if ny < -12 { ny = protoH + 10 }
            if ny > protoH + 12 { ny = -10 }
            dust[o] = nx; dust[o + 1] = ny
        }
        nextFly -= dt
        if fly[0] == 0 && nextFly < 0 {
            let left = r(0, 1) < 0.5
            fly[0] = 1; fly[1] = 0; fly[2] = r(10, 15)
            fly[3] = left ? -20 : Self.protoW + 20; fly[4] = left ? Self.protoW + 20 : -20
            fly[5] = r(0.15, 0.8) * protoH; fly[6] = r(30, 90)
            newWave(&flyWave, 0)
        }
        if fly[0] == 1 {
            fly[1] += dt
            if fly[1] >= fly[2] { fly[0] = 0; nextFly = r(22, 48) }
        }
    }

    private func glow(_ g: inout GraphicsContext, _ gradient: Gradient, _ x: Double, _ y: Double, _ radius: Double, _ alpha: Double) {
        guard alpha > 0.002, radius > 0 else { return }
        g.opacity = min(1, alpha)
        let c = CGPoint(x: x, y: y)
        g.fill(Path(ellipseIn: CGRect(x: x - radius, y: y - radius, width: radius * 2, height: radius * 2)),
               with: .radialGradient(gradient, center: c, startRadius: 0, endRadius: radius))
    }

    func draw(_ g: inout GraphicsContext, _ size: CGSize) {
        let w = Double(size.width), h = Double(size.height)
        guard w > 0, !softs.isEmpty else { return }
        let k = w / Self.protoW
        protoH = h / k
        let step = max(0, min(Self.steps, Int(tintMix * Double(Self.steps))))
        let soft = softs[step], point = points[step], dustColor = dustColors[step]
        let br = breath > 0 ? sin((1 - breath) * .pi) : 0
        for i in 0..<3 {
            let wb = i * 24
            let x = (fieldBase[i * 3] + wave(fieldWaves, wb, t * 0.45) * 0.09) * w
            let y = (fieldBase[i * 3 + 1] + wave(fieldWaves, wb + 6, t * 0.45) * 0.06) * h
            let rr = fieldBase[i * 3 + 2] * (1 + wave(fieldWaves, wb + 12, t * 0.45) * 0.12 + br * 0.08) * k
            let al = (0.075 + wave(fieldWaves, wb + 18, t * 0.45) * 0.025 + br * 0.035) * 1.2
            glow(&g, soft, x, y, rr, al)
        }
        for i in 0..<Self.dustCount {
            let o = i * 5, z = dust[o + 2]
            let al = min(1, max(0, 0.1 + z * 0.32 + wave(dustTw, i * 6, t * 0.8) * 0.14))
            let rad = (0.7 + z * 1.5) * k
            let x = dust[o] * k, y = dust[o + 1] * k
            g.opacity = al
            g.fill(Path(ellipseIn: CGRect(x: x - rad, y: y - rad, width: rad * 2, height: rad * 2)), with: .color(dustColor))
            if z > 0.72 { glow(&g, point, x, y, rad * 5, al * 0.3) }
        }
        if fly[0] == 1 {
            let q = fly[1] / fly[2]
            let x = (fly[3] + (fly[4] - fly[3]) * q) * k
            let y = (fly[5] + wave(flyWave, 0, t * 1.2) * fly[6] * 0.5) * k
            let al = sin(q * .pi) * (0.6 + 0.4 * sin(t * 3.5))
            glow(&g, point, x, y, 16 * k, 0.3 * al)
            glow(&g, hot, x, y, 9 * k, 0.75 * al)
        }
        g.opacity = 1
    }
}

/// The living background behind the whole setup (placed once by the flow, behind every page and the
/// chapter cards, so it never restarts): three slowly drifting soft light fields, 24 specks of dust and
/// now and then a firefly, tinted per part, with a gentle gust on each page change. One Canvas, redrawn
/// at most 20 times a second (on Android every frame cost 40% more frame time); it never takes a touch
/// and stands still under reduce motion. Ports Android `rememberS3Living` / `S3Living` (UnrotSetup3Round4C.kt).
/// - part: the part showing, 0 to 4.
/// - step: the step's index in `UnrotOnboarding.Step.allCases`, changing on every page.
/// - forward: true when the last move went forward.
struct S3Living: View {
    let part: Int
    let step: Int
    let forward: Bool
    @StateObject private var engine = S3BLivingEngine()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if reduceMotion {
                Canvas { g, size in engine.draw(&g, size) }
            } else {
                TimelineView(.animation(minimumInterval: 0.05)) { tl in
                    Canvas { g, size in
                        engine.advance(to: tl.date)
                        engine.draw(&g, size)
                    }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear { engine.part(part, first: true) }
        .onChange(of: part) { engine.part($0, first: false) }
        .onChange(of: step) { _ in engine.gust(forward) }
    }
}
