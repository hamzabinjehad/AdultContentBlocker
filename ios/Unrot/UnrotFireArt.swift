import SwiftUI

/*
 * The streak fire's drawing (design/unlure-streak-2026-12-07): the mockup's SVG paths as SwiftUI
 * Shapes, its palettes and the flickering FireView. Compiled into the app and the UnrotWidget
 * extension (Home Screen fire, Live Activity), so both draw the same fire.
 */

// MARK: - Paths

/// The mockup's SVG paths (absolute M, C, L, Z only), scaled into a rect of the fire's box.
enum FirePaths {
    static let outer = "M50 8C58 26 82 36 85 64C88 94 70 116 50 116C30 116 12 101 14 75C15 59 24 49 31 41C32 53 37 59 43 61C39 41 44 23 50 8Z"
    static let middle = "M52 42C58 56 72 63 72 83C72 101 62 111 50 111C38 111 28 101 29 87C30 75 38 69 42 63C44 73 48 77 52 77C50 65 48 53 52 42Z"
    static let core = "M50 76C56 84 62 89 62 97C62 104 56 108 50 108C44 108 38 104 38 97C38 90 44 84 50 76Z"
    static let shine = "M30 70C29 60 34 52 38 47"
    static let lick = "M76 30C79 36 82 39 82 44C82 48 79 50 76 50C73 50 70 48 70 44C70 39 74 36 76 30Z"
    static let crown = "M30 14L38 2L46 12L50 0L54 12L62 2L70 14Z"

    static func path(_ d: String, in rect: CGRect) -> Path {
        let sx = rect.width / 100, sy = rect.height / 120
        func pt(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: rect.minX + x * sx, y: rect.minY + y * sy) }
        var p = Path()
        var nums: [Double] = []
        var cmd: Character = " "
        var token = ""
        func flushNumber() { if let v = Double(token) { nums.append(v) }; token = "" }
        func run() {
            switch cmd {
            case "M": if nums.count >= 2 { p.move(to: pt(nums[0], nums[1])) }
            case "L":
                var i = 0
                while i + 1 < nums.count { p.addLine(to: pt(nums[i], nums[i + 1])); i += 2 }
            case "C":
                var i = 0
                while i + 5 < nums.count {
                    p.addCurve(to: pt(nums[i + 4], nums[i + 5]), control1: pt(nums[i], nums[i + 1]), control2: pt(nums[i + 2], nums[i + 3]))
                    i += 6
                }
            case "Z": p.closeSubpath()
            default: break
            }
            nums = []
        }
        for ch in d {
            if ch.isLetter {
                flushNumber(); run(); cmd = ch
            } else if ch == " " || ch == "," {
                flushNumber()
            } else if ch == "-" && !token.isEmpty {
                flushNumber(); token = "-"
            } else {
                token.append(ch)
            }
        }
        flushNumber(); run()
        return p
    }
}

struct FireShape: Shape {
    let d: String
    func path(in rect: CGRect) -> Path { FirePaths.path(d, in: rect) }
}

// MARK: - Colours

enum FireLook: Equatable {
    case tier(StreakFire.Tier)
    case rest
    case out

    /// Outer bottom, outer top, middle bottom, middle top, core (the mockup's `T`).
    var palette: [Color] {
        switch self {
        case .rest: return Self.hex([0x2F86FF, 0x4FA8FF, 0x8FD0FF, 0xD4EFFF, 0xFFFFFF])
        case .out: return Self.grey
        case .tier(let t):
            switch t {
            case .unlit: return Self.grey
            case .spark, .flame: return Self.hex([0xFF5A1F, 0xFF8A1F, 0xFFB52E, 0xFFE08A, 0xFFF6D8])
            case .gold: return Self.hex([0xF29A00, 0xFFC21A, 0xFFD84D, 0xFFF0A8, 0xFFFFFF])
            case .blue: return Self.hex([0x2F86FF, 0x4FA8FF, 0x8FD0FF, 0xD4EFFF, 0xFFFFFF])
            case .violet: return Self.hex([0x8A3CFF, 0xB05CFF, 0xE08AFF, 0xF6D4FF, 0xFFFFFF])
            case .crown: return Self.hex([0xFF3D7F, 0xFF8A1F, 0xFFD84D, 0xFFF0A8, 0xFFFFFF])
            }
        }
    }
    /// The colour of the number beside the fire.
    var ink: Color { palette[1] }
    var lit: Bool { self != .out && self != .tier(.unlit) }
    var crowned: Bool { self == .tier(.crown) }

    private static let grey = hex([0x5B5652, 0x77716B, 0x9A948D, 0xC9C3BC, 0xE8E3DC])
    static func hex(_ v: [UInt32]) -> [Color] { v.map(color) }
    static func color(_ h: UInt32) -> Color {
        Color(red: Double((h >> 16) & 0xFF) / 255, green: Double((h >> 8) & 0xFF) / 255, blue: Double(h & 0xFF) / 255)
    }
    static let orange = color(0xFF7A1A)
    static let orangeDeep = color(0xC4500A)
    static let gold = color(0xFFC53D)
    static let ice = color(0x5AB8FF)
    static let iceDeep = color(0x2A7FC4)
    static let ash = color(0x4A4540)

    /// The fire for a read of the run: today's slip shows what midnight will do.
    static func of(_ f: StreakFire.Read) -> FireLook { of(run: f.run, today: f.todayWill) }

    static func of(run: Int, today: StreakFire.Today) -> FireLook {
        switch today {
        case .rest: return .rest
        case .out: return .out
        case .clean: return .tier(StreakFire.tier(run))
        }
    }
}

// MARK: - The fire

/// The fire, `size` wide and 1.2 x `size` tall. Flickers while lit unless Reduce Motion is on.
struct FireView: View {
    let look: FireLook
    var size: CGFloat
    var live = true
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            // A still fire (widgets, the story card, small marks) draws once, without a timeline.
            if live && look.lit {
                let moving = !reduceMotion
                TimelineView(.animation(minimumInterval: 1.0 / 30, paused: !moving)) { tl in
                    frame(t: moving ? tl.date.timeIntervalSinceReferenceDate : 0)
                }
            } else {
                frame(t: 0)
            }
        }
        .frame(width: size, height: size * 1.2)
        .accessibilityHidden(true)
    }

    private func frame(t: Double) -> some View {
        let c = look.palette
        let big = size >= 60
        // The mockup's keyframes as soft sines: the outer sways, the middle breathes, the core pulses.
        let ox = 1 + 0.025 * sin(t * 3.9), oy = 1 - 0.03 * sin(t * 3.9 + 0.6)
        let skew = 0.03 * sin(t * 2.7)
        let mx = 1 + 0.035 * sin(t * 5.2), my = 1 - 0.04 * sin(t * 5.2 + 1)
        let cx = 1 - 0.06 * sin(t * 7), cy = 1 + 0.06 * sin(t * 7)
        let lickPhase = (t.truncatingRemainder(dividingBy: 1.8)) / 1.8
        let bottom = UnitPoint(x: 0.5, y: 116.0 / 120)
        return ZStack {
            if big && look.lit {
                RadialGradient(colors: [c[1].opacity(0.5), c[1].opacity(0)], center: UnitPoint(x: 0.5, y: 0.62),
                               startRadius: 0, endRadius: size * 0.62)
                    .frame(width: size * 1.3, height: size * 1.3 * 1.2)
            }
            Ellipse().fill(Color.black.opacity(0.35))
                .frame(width: size * 0.6, height: size * 0.07)
                .offset(y: size * 1.2 * (117.0 / 120 - 0.5))
            if look.crowned {
                FireShape(d: FirePaths.crown).fill(FireLook.color(0xFFD84D))
                    .overlay(FireShape(d: FirePaths.crown).stroke(FireLook.color(0xC48D10), style: StrokeStyle(lineWidth: max(1, size / 50), lineJoin: .round)))
            }
            Group {
                FireShape(d: FirePaths.outer)
                    .fill(LinearGradient(colors: [c[0], c[1]], startPoint: .bottom, endPoint: .top))
                FireShape(d: FirePaths.outer)
                    .fill(RadialGradient(colors: [Color.black.opacity(0.28), .clear], center: UnitPoint(x: 0.5, y: 0.9),
                                         startRadius: 0, endRadius: size * 0.6))
            }
            .scaleEffect(x: ox, y: oy, anchor: bottom)
            .transformEffect(CGAffineTransform(a: 1, b: 0, c: skew, d: 1, tx: -skew * size * 1.2 * (116.0 / 120), ty: 0))
            if big && look.lit {
                FireShape(d: FirePaths.lick).fill(c[1])
                    .scaleEffect(1 - lickPhase * 0.6, anchor: UnitPoint(x: 0.76, y: 50.0 / 120))
                    .offset(y: -lickPhase * size * 0.14)
                    .opacity(t == 0 ? 0 : (lickPhase < 0.3 ? lickPhase / 0.3 : 1 - (lickPhase - 0.3) / 0.7))
            }
            FireShape(d: FirePaths.middle)
                .fill(LinearGradient(colors: [c[2], c[3]], startPoint: .bottom, endPoint: .top))
                .scaleEffect(x: mx, y: my, anchor: bottom)
            FireShape(d: FirePaths.shine)
                .stroke(Color.white.opacity(0.45), style: StrokeStyle(lineWidth: max(1, size / 20), lineCap: .round))
            FireShape(d: FirePaths.core).fill(c[4])
                .scaleEffect(x: cx, y: cy, anchor: bottom)
        }
        .frame(width: size, height: size * 1.2)
    }
}
