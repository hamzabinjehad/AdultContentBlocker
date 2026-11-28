import SwiftUI
import UIKit

// "Follows the day" and the living sky behind Home, ported from Android (HisnLooks.kt, HisnLivingSky.kt and
// core SkyClock.java, 27 Nov 2026): the sky changes at the person's own prayer times, each part of the day wears
// one of the three looks (cards turn dark after Maghrib), and the picture moves slowly: mist, twinkling and
// falling stars, the mosque lamp, the sun's breath, birds. The day shows in it: the moon has the shape of the
// Hijri date, one gold star for each night of light, the lamp burns brighter once today is sealed, more birds
// on Friday. Lanterns in Ramadan and on the two Eids come from the mockup (Android has none yet).
// With Reduce Motion the picture is still; what belongs to the day (moon, gold stars) stays.

// MARK: - The clock (port of app.hisn.core.SkyClock)

enum HisnSkyPhase: Int, CaseIterable {
    case sahar, fajr, day, asr, maghrib, isha

    /// Each sky wears one of the three looks, as on Android.
    var look: HisnLook {
        switch self {
        case .fajr: return .fajr
        case .day, .asr: return .madinah
        case .sahar, .maghrib, .isha: return .layl
        }
    }
    var background: String {
        switch self {
        case .sahar: return "hisn_bg_sahar"
        case .fajr: return "hisn_bg_fajr"
        case .day: return "hisn_bg_madinah"
        case .asr: return "hisn_bg_asr"
        case .maghrib: return "hisn_bg_maghrib"
        case .isha: return "hisn_bg_layl_clear"
        }
    }
    var name: String {
        switch self {
        case .sahar: return ia("Last third of the night", "آخر الليل")
        case .fajr: return ia("Fajr", "الفجر")
        case .day: return ia("Morning and Dhuhr", "الضحى والظهر")
        case .asr: return ia("ʿAṣr", "العصر")
        case .maghrib: return ia("Maghrib", "المغرب")
        case .isha: return ia("ʿIshāʾ and night", "العشاء")
        }
    }
}

enum HisnSkyClock {
    static let afterSunrise = 45
    static let beforeMaghrib = 20

    /// `now` in minutes after midnight; `t` is Fajr, sunrise, Dhuhr, ʿAṣr, Maghrib, ʿIshāʾ.
    static func phase(_ now: Int, _ t: [Int]) -> HisnSkyPhase {
        let fajr = t[0], sunrise = max(t[1], fajr), asr = t[3], maghrib = t[4]
        var isha = t[5]
        if isha <= maghrib { isha = maghrib + 75 }
        let night = fajr + 1440 - maghrib
        let lastThird = maghrib + night * 2 / 3
        if now < fajr { return now + 1440 >= lastThird ? .sahar : .isha }
        if now < min(sunrise + afterSunrise, asr) { return .fajr }
        if now < asr { return .day }
        if now < max(maghrib - beforeMaghrib, asr) { return .asr }
        if now < isha { return .maghrib }
        return now >= lastThird ? .sahar : .isha
    }

    /// 0 at Maghrib to 1 at the next Fajr; 0 by day.
    static func nightProgress(_ now: Int, _ t: [Int]) -> Double {
        let fajr = t[0], maghrib = t[4]
        let night = Double(fajr + 1440 - maghrib)
        let since: Int
        if now >= maghrib { since = now - maghrib } else if now < fajr { since = now + 1440 - maghrib } else { return 0 }
        return max(0, min(1, Double(since) / night))
    }

    static let monthDays = 29.530588
    static func moonLit(_ hijriDay: Int) -> Double {
        let age = Double(max(1, min(30, hijriDay))) - 0.5
        return (1 - cos(2 * .pi * age / monthDays)) / 2
    }
    static func moonWaxing(_ hijriDay: Int) -> Bool { Double(hijriDay) - 0.5 < monthDays / 2 }
}

/// Which look the app wears: one the person picked, or (by default) the one that follows their day.
enum HisnSky {
    static var follows: Bool { UserDefaults.standard.object(forKey: "hisn.look.auto") as? Bool ?? true }

    /// Debug builds only: `-hisnSkyMinute 990` shows the sky of 16:30, `-hisnSkyHijriDay 14` the moon of the
    /// 14th, `-hisnSkyHijriMonth 9` Ramadan. Release builds never read these.
    static func minute(_ date: Date = Date()) -> Int {
        #if DEBUG
        if let m = UserDefaults.standard.object(forKey: "hisnSkyMinute") as? Int { return max(0, min(1439, m)) }
        if let s = UserDefaults.standard.string(forKey: "hisnSkyMinute"), let m = Int(s) { return max(0, min(1439, m)) }
        #endif
        return HisnPrayers.nowMinutes(date)
    }
    static func hijri(_ date: Date = Date()) -> (day: Int, month: Int) {
        let c = Calendar(identifier: .islamicUmmAlQura).dateComponents([.day, .month], from: date)
        var day = c.day ?? 1, month = c.month ?? 1
        #if DEBUG
        if let s = UserDefaults.standard.string(forKey: "hisnSkyHijriDay"), let d = Int(s) { day = max(1, min(30, d)) }
        if let s = UserDefaults.standard.string(forKey: "hisnSkyHijriMonth"), let m = Int(s) { month = max(1, min(12, m)) }
        #endif
        return (day, month)
    }

    static func phase(_ date: Date = Date()) -> HisnSkyPhase { HisnSkyClock.phase(minute(date), HisnPrayers.times(on: date).minutes) }

    /// The look for now: the phase's when following the day, else the one picked.
    static func resolve(key: String, auto: Bool, date: Date = Date()) -> (look: HisnLook, phase: HisnSkyPhase?) {
        guard auto else { return (HisnLook.named(key), nil) }
        let p = phase(date)
        return (p.look, p)
    }
}

private struct HisnSkyPhaseKey: EnvironmentKey { static let defaultValue: HisnSkyPhase? = nil }
extension EnvironmentValues {
    /// The sky up now while the look follows the day; nil with a fixed look.
    var hisnSkyPhase: HisnSkyPhase? {
        get { self[HisnSkyPhaseKey.self] }
        set { self[HisnSkyPhaseKey.self] = newValue }
    }
}

// MARK: - The picker's first row

/// "Follows the day" above the three looks, on in a new install. Picking a look turns it off.
struct HisnFollowDayRow: View {
    @Environment(\.hisnLook) private var look
    @AppStorage("hisn.look.auto") private var auto = true
    var body: some View {
        Button { auto = true } label: {
            HStack(spacing: 12) {
                HStack(spacing: 0) {
                    ForEach([HisnSkyPhase.fajr, .day, .asr, .maghrib], id: \.self) { p in
                        Image(p.background).resizable().scaledToFill().frame(width: 16, height: 64).clipped()
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: 12))
                VStack(alignment: .leading, spacing: 2) {
                    Text(ia("Follows the day", "يتبع يومك")).font(HisnFont.body(17, .semibold)).foregroundColor(look.ink)
                    Text(ia("Changes with your prayer times", "يتغيّر مع مواقيت صلاتك")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                Spacer()
                Image(systemName: auto ? "checkmark.circle.fill" : "circle").font(.system(size: 22)).foregroundColor(auto ? look.pri : look.line)
            }
            .padding(12).hisnCard(look, radius: 18, stroke: auto ? look.pri : nil)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(auto ? .isSelected : [])
    }
}

// MARK: - The living picture

/// The painted sky behind the Home hero, cropped like the mockup (fill, anchored bottom centre) so the lamp
/// stays on the mosque on every screen.
struct HisnLivingSky: View {
    let look: HisnLook
    let phase: HisnSkyPhase?
    var nights = 0
    var dayDone = false
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var start = Date()

    var body: some View {
        let date = Date()
        let hijri = HisnSky.hijri(date)
        let minute = HisnSky.minute(date)
        let day = phase == nil ? nil : SkyDay(moonLit: HisnSkyClock.moonLit(hijri.day), waxing: HisnSkyClock.moonWaxing(hijri.day),
                                              night: HisnSkyClock.nightProgress(minute, HisnPrayers.times(on: date).minutes),
                                              friday: HisnHabits.isFriday(),
                                              lanterns: hijri.month == 9 || (hijri.month == 10 && hijri.day <= 3) || (hijri.month == 12 && (10...13).contains(hijri.day)))
        let scene = phase.map { SkyScene.of($0, nights: nights, dayDone: dayDone, friday: day?.friday ?? false) } ?? SkyScene.of(look)
        let art = phase?.background ?? look.background
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: still)) { ctx in
            let t = still ? 0 : ctx.date.timeIntervalSince(start)
            Canvas { g, size in
                let k = max(size.width / SkyScene.w, size.height / SkyScene.h)
                // A slow breath in and a slide to the side, anchored at the bottom so the hills never leave a gap.
                let zoom = still ? 1 : 1.035 + 0.025 * sin(t * 2 * .pi / 46)
                g.translateBy(x: size.width / 2 + (still ? 0 : size.width * 0.004 * sin(t * 2 * .pi / 31)), y: size.height)
                g.scaleBy(x: zoom, y: zoom)
                g.translateBy(x: -size.width / 2, y: -size.height)
                let ox = (size.width - SkyScene.w * k) / 2, oy = size.height - SkyScene.h * k
                g.draw(Image(art), in: CGRect(x: ox, y: oy, width: SkyScene.w * k, height: SkyScene.h * k))
                if !still || phase != nil {
                    scene.draw(&g, k: k, ox: ox, oy: oy, t: t, day: day)
                }
                if let day, day.lanterns { SkyScene.lanterns(&g, size: size, t: t, left: day.waxing) }
            }
            .id(art)
            .transition(.opacity)
        }
        // The sunset painting is brightest at the top: a little night over it keeps the greeting readable.
        .overlay(alignment: .top) {
            if phase == .maghrib {
                LinearGradient(colors: [Color(hex: 0x14132C).opacity(0.6), Color(hex: 0x14132C).opacity(0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 260).allowsHitTesting(false)
            }
        }
        .animation(still ? nil : .easeInOut(duration: 2.6), value: art)
        .accessibilityHidden(true)
    }
}

struct SkyDay { let moonLit: Double; let waxing: Bool; let night: Double; let friday: Bool; let lanterns: Bool }

private struct SkyStar { let x, y, r, period, phase: Double }
private struct SkyMist { let y, width, height, seconds, start, alpha: Double }
private struct SkyBird { let dx, dy, size, phase: Double }

private extension Color {
    init(argb: UInt32, alpha: Double = 1) { self = Color(hex: argb & 0xFFFFFF).opacity(alpha) }
}

private struct SkyScene {
    static let w: CGFloat = 720, h: CGFloat = 1280
    static let tau = 2 * Double.pi

    var stars: [SkyStar] = []
    var starColor = Color.clear
    var falling = false
    var lamp: CGPoint?
    var sun: CGPoint?
    var sunColor = Color.clear
    var mist: [SkyMist] = []
    var mistColor = Color.clear
    var birds: [SkyBird] = []
    var birdColor = Color.clear
    var birdsY: Double = 0
    var gold: [SkyStar] = []
    var moon: Double = 0
    var starDim: Double = 1
    var lampBright = false
    var birdCycle: Double = 52

    static let goldColor = Color(hex: 0xF2C45A)
    static let moonColor = Color(hex: 0xF6EFD8)
    static let flock = [SkyBird(dx: 0, dy: 0, size: 9, phase: 0), SkyBird(dx: 26, dy: 13, size: 8, phase: 1.3), SkyBird(dx: 50, dy: -6, size: 7.5, phase: 2.4),
                        SkyBird(dx: 71, dy: 21, size: 7, phase: 0.7), SkyBird(dx: 98, dy: 6, size: 6.5, phase: 3.1)]
    static let flock2 = [SkyBird(dx: 170, dy: -34, size: 7, phase: 0.4), SkyBird(dx: 196, dy: -20, size: 6.5, phase: 1.9),
                         SkyBird(dx: 221, dy: -41, size: 6, phase: 2.8), SkyBird(dx: 150, dy: -12, size: 6, phase: 3.6)]
    static let goldMax = 60

    static func frac(_ v: Double) -> Double { v - Double(Int(v)) }
    static func makeStars(_ count: Int, top: Double, bottom: Double) -> [SkyStar] {
        (0..<count).map { i in
            let d = Double(i)
            let a = frac(d * 0.61803 + 0.13), b = frac(d * 0.75488 + 0.41), c = frac(d * 0.56984 + 0.77)
            return SkyStar(x: 14 + a * (720 - 28), y: top + b * (bottom - top), r: 1.1 + 1.3 * c * c,
                           period: 2.6 + 4.4 * frac(d * 0.3719), phase: tau * frac(d * 0.2187))
        }
    }
    static func goldStars(_ count: Int) -> [SkyStar] {
        (0..<count).map { i in
            let d = Double(i)
            return SkyStar(x: 22 + frac(d * 0.61803 + 0.37) * (720 - 44), y: 262 + frac(d * 0.75488 + 0.09) * 440,
                           r: 2.5 + 1.1 * frac(d * 0.4142), period: 5.5 + 4 * frac(d * 0.3719), phase: tau * frac(d * 0.5187))
        }
    }

    /// A fixed look: the same life Android gives it.
    static func of(_ look: HisnLook) -> SkyScene {
        switch look.key {
        case "layl":
            return SkyScene(stars: makeStars(46, top: 430, bottom: 730), starColor: Color(hex: 0xF3EEFF), falling: true,
                            lamp: CGPoint(x: 547, y: 905),
                            mist: [SkyMist(y: 905, width: 520, height: 70, seconds: 95, start: 0.1, alpha: 0.16),
                                   SkyMist(y: 985, width: 640, height: 80, seconds: 130, start: 0.6, alpha: 0.13)],
                            mistColor: Color(hex: 0x9C8FE8))
        case "madinah":
            return SkyScene(sun: CGPoint(x: 281, y: 820), sunColor: Color(hex: 0xFFF3C4),
                            mist: [SkyMist(y: 885, width: 560, height: 64, seconds: 90, start: 0.2, alpha: 0.5),
                                   SkyMist(y: 948, width: 680, height: 70, seconds: 125, start: 0.7, alpha: 0.42)],
                            mistColor: Color(hex: 0xF4F7EC), birds: flock, birdColor: Color(hex: 0x0F4D3A).opacity(0.55), birdsY: 690)
        default:
            return SkyScene(sun: CGPoint(x: 356, y: 853), sunColor: Color(hex: 0xFFE9B0),
                            mist: [SkyMist(y: 925, width: 560, height: 66, seconds: 90, start: 0.2, alpha: 0.46),
                                   SkyMist(y: 1000, width: 680, height: 74, seconds: 125, start: 0.7, alpha: 0.38)],
                            mistColor: Color(hex: 0xF7E6F2), birds: flock, birdColor: Color(hex: 0x4A2F6E).opacity(0.55), birdsY: 715)
        }
    }

    /// One part of the day, with what today adds to it.
    static func of(_ phase: HisnSkyPhase, nights: Int, dayDone: Bool, friday: Bool) -> SkyScene {
        let gold = goldStars(max(0, min(goldMax, nights)))
        let birds = friday ? flock + flock2 : flock
        let cycle: Double = friday ? 38 : 52
        switch phase {
        case .sahar:
            return SkyScene(stars: makeStars(74, top: 250, bottom: 730), starColor: Color(hex: 0xF3EEFF), falling: true, lamp: CGPoint(x: 547, y: 905),
                            mist: [SkyMist(y: 905, width: 520, height: 70, seconds: 110, start: 0.1, alpha: 0.11),
                                   SkyMist(y: 985, width: 640, height: 80, seconds: 150, start: 0.6, alpha: 0.09)],
                            mistColor: Color(hex: 0x8C84DA), gold: gold, moon: 1, lampBright: dayDone)
        case .isha:
            return SkyScene(stars: makeStars(52, top: 250, bottom: 730), starColor: Color(hex: 0xF3EEFF), falling: true, lamp: CGPoint(x: 547, y: 905),
                            mist: [SkyMist(y: 905, width: 520, height: 70, seconds: 95, start: 0.1, alpha: 0.16),
                                   SkyMist(y: 985, width: 640, height: 80, seconds: 130, start: 0.6, alpha: 0.13)],
                            mistColor: Color(hex: 0x9C8FE8), gold: gold, moon: 1, lampBright: dayDone)
        case .maghrib:
            return SkyScene(stars: makeStars(16, top: 250, bottom: 470), starColor: Color(hex: 0xFFF1E0),
                            sun: CGPoint(x: 356, y: 853), sunColor: Color(hex: 0xFFB45E),
                            mist: [SkyMist(y: 925, width: 560, height: 66, seconds: 100, start: 0.2, alpha: 0.22),
                                   SkyMist(y: 1000, width: 680, height: 74, seconds: 135, start: 0.7, alpha: 0.18)],
                            mistColor: Color(hex: 0xF2A8B4), birds: birds, birdColor: Color(hex: 0x24122F).opacity(0.7), birdsY: 700,
                            gold: Array(gold.prefix(gold.count / 3)), moon: 0.82, starDim: 0.6, birdCycle: cycle)
        case .fajr:
            return SkyScene(stars: makeStars(9, top: 250, bottom: 430), starColor: .white,
                            sun: CGPoint(x: 356, y: 853), sunColor: Color(hex: 0xFFE9B0),
                            mist: [SkyMist(y: 925, width: 560, height: 66, seconds: 90, start: 0.2, alpha: 0.46),
                                   SkyMist(y: 1000, width: 680, height: 74, seconds: 125, start: 0.7, alpha: 0.38),
                                   SkyMist(y: 455, width: 430, height: 54, seconds: 260, start: 0.15, alpha: 0.34),
                                   SkyMist(y: 560, width: 320, height: 40, seconds: 310, start: 0.65, alpha: 0.26)],
                            mistColor: Color(hex: 0xF7E6F2), birds: birds, birdColor: Color(hex: 0x4A2F6E).opacity(0.55), birdsY: 715,
                            starDim: 0.45, birdCycle: cycle)
        case .day:
            return SkyScene(sun: CGPoint(x: 281, y: 820), sunColor: Color(hex: 0xFFF3C4),
                            mist: [SkyMist(y: 885, width: 560, height: 64, seconds: 90, start: 0.2, alpha: 0.5),
                                   SkyMist(y: 948, width: 680, height: 70, seconds: 125, start: 0.7, alpha: 0.42),
                                   SkyMist(y: 440, width: 460, height: 58, seconds: 240, start: 0.1, alpha: 0.5),
                                   SkyMist(y: 540, width: 340, height: 44, seconds: 300, start: 0.55, alpha: 0.4),
                                   SkyMist(y: 620, width: 260, height: 34, seconds: 270, start: 0.8, alpha: 0.3)],
                            mistColor: Color(hex: 0xF4F7EC), birds: birds, birdColor: Color(hex: 0x0F4D3A).opacity(0.55), birdsY: 690, birdCycle: cycle)
        case .asr:
            return SkyScene(sun: CGPoint(x: 281, y: 820), sunColor: Color(hex: 0xFFD98A),
                            mist: [SkyMist(y: 885, width: 560, height: 64, seconds: 100, start: 0.2, alpha: 0.42),
                                   SkyMist(y: 948, width: 680, height: 70, seconds: 135, start: 0.7, alpha: 0.34),
                                   SkyMist(y: 450, width: 440, height: 54, seconds: 260, start: 0.3, alpha: 0.36),
                                   SkyMist(y: 560, width: 320, height: 42, seconds: 320, start: 0.75, alpha: 0.28)],
                            mistColor: Color(hex: 0xFFEFC8), birds: birds, birdColor: Color(hex: 0x4A3A10).opacity(0.55), birdsY: 690, birdCycle: cycle)
        }
    }

    func draw(_ g: inout GraphicsContext, k: CGFloat, ox: CGFloat, oy: CGFloat, t: Double, day: SkyDay?) {
        func at(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: ox + CGFloat(x) * k, y: oy + CGFloat(y) * k) }
        func glow(_ c: CGPoint, _ r: CGFloat, _ color: Color, _ a: Double) {
            g.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)),
                   with: .radialGradient(Gradient(colors: [color.opacity(a), color.opacity(0)]), center: c, startRadius: 0, endRadius: r))
        }
        func dot(_ c: CGPoint, _ r: CGFloat, _ color: Color) {
            g.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(color))
        }
        let tau = Self.tau

        if let s = sun {
            let breath = 0.5 + 0.5 * sin(t * tau / 9)
            glow(at(s.x, s.y), CGFloat(150 + 40 * breath) * k, sunColor, 0.20 + 0.16 * breath)
        }
        for s in stars {
            let a = 0.5 + 0.5 * sin(t * tau / s.period + s.phase)
            dot(at(s.x, s.y), CGFloat(s.r * (0.8 + 0.3 * a)) * k, starColor.opacity((0.15 + 0.85 * a * a) * starDim))
        }
        for s in gold {
            let a = 0.5 + 0.5 * sin(t * tau / s.period + s.phase)
            let c = at(s.x, s.y)
            dot(c, CGFloat(s.r * 2.6) * k, Self.goldColor.opacity(0.10 + 0.10 * a))
            dot(c, CGFloat(s.r) * k, Self.goldColor.opacity(0.78 + 0.22 * a))
        }
        if moon > 0, let day {
            // A growing moon is in the west after sunset and sinks; a shrinking one rises late in the east.
            let x: Double = day.waxing ? 648 : 72
            // Android's path in a narrower, lower band: iPhone's hero is shorter, and this keeps the moon
            // beside the ring instead of behind the greeting.
            let y = day.waxing ? 640 + 100 * day.night : 760 - 100 * day.night
            drawMoon(&g, at(x, y), 27 * k, day.moonLit, day.waxing, moon)
        }
        if falling {
            let cycle = 11.0
            let n = Int(t / cycle)
            let p = (t - Double(n) * cycle) / 0.9
            if n > 0 && p < 1 {
                let sx = 120 + Double(n * 197 % 420), sy = 500 + Double(n * 83 % 130)
                let head = at(sx + 190 * p, sy + 80 * p), tail = at(sx + 190 * p - 70, sy + 80 * p - 29)
                let fade = sin(p * .pi)
                var line = Path(); line.move(to: tail); line.addLine(to: head)
                g.stroke(line, with: .linearGradient(Gradient(colors: [starColor.opacity(0), starColor.opacity(0.9 * fade)]), startPoint: tail, endPoint: head),
                         style: StrokeStyle(lineWidth: 1.6 * k, lineCap: .round))
            }
        }
        if let l = lamp {
            let f = 0.62 + 0.2 * sin(t * 2.1) + 0.12 * sin(t * 5.3 + 1) + 0.06 * sin(t * 13)
            let c = at(l.x, l.y)
            glow(c, (lampBright ? 62 : 34) * k, Color(hex: 0xFFC560), (lampBright ? 0.8 : 0.55) * f)
            dot(c, (lampBright ? 3.6 : 2.6) * k, Color(hex: 0xFFE2A0).opacity(0.9 * f))
        }
        for m in mist {
            let travel = 720 + m.width
            let x = Self.frac(m.start + t / m.seconds) * travel - m.width
            let c = at(x + m.width / 2, m.y)
            let w = CGFloat(m.width) * k, h = CGFloat(m.height) * k
            let swell = 0.75 + 0.25 * sin(t * tau / 17 + m.start * 9)
            var sub = g
            sub.translateBy(x: c.x, y: c.y)
            sub.scaleBy(x: 1, y: h / max(w, 1))
            sub.fill(Path(ellipseIn: CGRect(x: -w / 2, y: -w / 2, width: w, height: w)),
                     with: .radialGradient(Gradient(colors: [mistColor.opacity(m.alpha * swell), mistColor.opacity(0)]), center: .zero, startRadius: 0, endRadius: w / 2))
        }
        if !birds.isEmpty {
            let n = Int(t / birdCycle)
            let p = (t - Double(n) * birdCycle) / min(34, birdCycle - 4)
            if p < 1 {
                let leftward = n % 2 == 1
                let lead = leftward ? 720 + 140 - p * (720 + 420) : -140 + p * (720 + 420)
                let rise = birdsY - 30 * p + Double(n * 61 % 40)
                for b in birds {
                    let bx = lead + (leftward ? b.dx : -b.dx)
                    let by = rise + b.dy + 5 * sin(t * 1.3 + b.phase)
                    let beat = sin(t * 7.2 + b.phase)
                    let lift = CGFloat(b.size * (0.12 + 0.42 * abs(beat))) * k
                    let body = at(bx, by)
                    let span = CGFloat(b.size) * k
                    var wing = Path()
                    wing.move(to: CGPoint(x: body.x - span, y: body.y - lift))
                    wing.addQuadCurve(to: body, control: CGPoint(x: body.x - span * 0.45, y: body.y - lift * 1.15))
                    wing.addQuadCurve(to: CGPoint(x: body.x + span, y: body.y - lift), control: CGPoint(x: body.x + span * 0.45, y: body.y - lift * 1.15))
                    g.stroke(wing, with: .color(birdColor), style: StrokeStyle(lineWidth: 1.7 * k, lineCap: .round))
                }
            }
        }
    }

    /// The moon as it is tonight: the disc faintly, and the lit part between the edge and the curved shadow line.
    private func drawMoon(_ g: inout GraphicsContext, _ c: CGPoint, _ r: CGFloat, _ fraction: Double, _ waxing: Bool, _ strength: Double) {
        let halo = r * 3.2
        g.fill(Path(ellipseIn: CGRect(x: c.x - halo, y: c.y - halo, width: 2 * halo, height: 2 * halo)),
               with: .radialGradient(Gradient(colors: [Self.moonColor.opacity(0.16 * strength * fraction), Self.moonColor.opacity(0)]),
                                     center: c, startRadius: 0, endRadius: halo))
        g.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(Color(hex: 0xB9B2E6).opacity(0.13 * strength)))
        let f = max(0.03, min(1, fraction))
        let side: CGFloat = waxing ? 1 : -1
        var lit = Path()
        let steps = 40
        for i in 0...steps {
            let th = -Double.pi / 2 + Double.pi * Double(i) / Double(steps)
            let p = CGPoint(x: c.x + side * r * CGFloat(cos(th)), y: c.y + r * CGFloat(sin(th)))
            if i == 0 { lit.move(to: p) } else { lit.addLine(to: p) }
        }
        for i in stride(from: steps, through: 0, by: -1) {
            let th = -Double.pi / 2 + Double.pi * Double(i) / Double(steps)
            lit.addLine(to: CGPoint(x: c.x + side * r * CGFloat((1 - 2 * f) * cos(th)), y: c.y + r * CGFloat(sin(th))))
        }
        lit.closeSubpath()
        g.fill(lit, with: .color(Self.moonColor.opacity(strength)))
    }

    /// Ramadan and the two Eids: three lanterns hang on gold threads beside the ring, on the side away from
    /// the moon and below the greeting, swaying a little.
    static func lanterns(_ g: inout GraphicsContext, size: CGSize, t: Double, left: Bool) {
        let lantern = g.resolve(Image("hisn_ic_lantern"))
        for (i, spot) in [(0.055, 0.55), (0.125, 0.15), (0.195, 0.85)].enumerated() {
            let x = size.width * (left ? spot.0 : 1 - spot.0)
            let len = 24 + 60 * spot.1
            let sway = 0.03 * sin(t * 0.9 + Double(i) * 1.7)
            var sub = g
            sub.translateBy(x: x, y: 118)
            sub.rotate(by: .radians(sway))
            var thread = Path(); thread.move(to: .zero); thread.addLine(to: CGPoint(x: 0, y: len))
            sub.stroke(thread, with: .color(Color(hex: 0xC9A24A)), lineWidth: 1)
            sub.draw(lantern, in: CGRect(x: -13, y: len - 2, width: 26, height: 26))
        }
    }
}
