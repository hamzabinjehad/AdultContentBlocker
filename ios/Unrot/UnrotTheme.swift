import SwiftUI

/// Unrot's look, from the Glasshouse concept: a warm dark room lit from above,
/// gold for the one thing to do, serif numbers, soft glass cards. Always dark,
/// like Android's Unrot; text pairs keep at least 4.5:1 on the backdrop.
enum UPalette {
    static let ink = Color(red: 0.965, green: 0.953, blue: 0.929)        // #f6f3ed
    static let dim = Color(red: 0.635, green: 0.620, blue: 0.588)        // #a29e96
    static let gold = Color(red: 0.906, green: 0.776, blue: 0.518)       // #e7c684
    static let goldLight = Color(red: 0.969, green: 0.902, blue: 0.733)  // #f7e6bb
    static let goldDeep = Color(red: 0.812, green: 0.647, blue: 0.345)   // #cfa558
    static let onGold = Color(red: 0.110, green: 0.078, blue: 0.016)     // #1c1404
    static let leaf = Color(red: 0.561, green: 0.827, blue: 0.604)       // #8fd39a
    static let leafBright = Color(red: 0.722, green: 0.949, blue: 0.604) // #b8f29a
    static let warn = Color(red: 1.0, green: 0.702, blue: 0.4)           // #ffb366
    static let warnText = Color(red: 1.0, green: 0.851, blue: 0.690)     // #ffd9b0
    static let night = Color(red: 0.804, green: 0.827, blue: 1.0)        // #cdd3ff
    static let card = Color.white.opacity(0.06)
    static let cardLine = Color.white.opacity(0.09)
    static let navBar = Color(red: 0.059, green: 0.059, blue: 0.063).opacity(0.94)
    static let base = Color(red: 0.035, green: 0.035, blue: 0.039)       // #09090a
    static let warm = Color(red: 0.227, green: 0.157, blue: 0.063)       // #3a2810
    static let deep = Color(red: 0.071, green: 0.047, blue: 0.024)       // #120c06

    static let goldFill = LinearGradient(colors: [Color(red: 0.961, green: 0.882, blue: 0.690), gold, goldDeep],
                                         startPoint: .top, endPoint: .bottom)
    static let toolFill = LinearGradient(colors: [Color(red: 0.231, green: 0.227, blue: 0.239),
                                                  Color(red: 0.102, green: 0.102, blue: 0.110)],
                                         startPoint: .top, endPoint: .bottom)
}

extension Font {
    /// The concept's Fraunces role: iOS's own serif (New York).
    /// Grows with Dynamic Type like the body text, to at most twice its size.
    static func uDisplay(_ size: CGFloat, weight: Weight = .semibold) -> Font {
        .system(size: min(UIFontMetrics.default.scaledValue(for: size), size * 2), weight: weight, design: .serif)
    }
    static func uDisplay(_ style: TextStyle, weight: Weight = .semibold) -> Font {
        .system(style, design: .serif).weight(weight)
    }
}

/// The room: light over the glass, falling to near black. Its colour is the
/// colour of the moment (`UnrotMood`): green while the plant is rising, cool in
/// Focus, ember while the glass is cracked, indigo at night, grey after a slip.
struct UBackdrop: View {
    var mood: Mood = .day
    enum Mood: Equatable { case day, night, wilt, warn, growing, working, slip }

    init(mood: Mood = .day) { self.mood = mood }
    init(_ mood: UnrotMood) {
        switch mood {
        case .growing: self.mood = .growing
        case .working: self.mood = .working
        case .hard: self.mood = .warn
        case .rest: self.mood = .day
        case .night: self.mood = .night
        case .slip: self.mood = .slip
        }
    }

    /// The prototype paints one flat ground per moment; the glass brings its own light.
    var body: some View {
        ZStack {
            UTones.of(moodForTones).cv
            GeometryReader { g in
                RadialGradient(colors: [glow, .clear], center: UnitPoint(x: 0.5, y: -0.06),
                               startRadius: 0, endRadius: g.size.width * 1.05)
            }
        }
        .ignoresSafeArea()
        .animation(.easeInOut(duration: 0.9), value: mood)
    }

    /// The light of the moment: all that changes with the mood on the onyx ground.
    private var glow: Color {
        switch mood {
        case .growing: return Self.rgb(0x96B068).opacity(0.16)
        case .working: return Self.rgb(0x6E96B2).opacity(0.15)
        case .warn: return Self.rgb(0xEC8C5C).opacity(0.20)
        case .night: return Self.rgb(0x7C80D6).opacity(0.17)
        case .wilt, .slip: return Self.rgb(0xBEBEBE).opacity(0.07)
        case .day: return Self.rgb(0xE7C684).opacity(0.11)
        }
    }

    private var moodForTones: UnrotMood {
        switch mood {
        case .day: return .rest
        case .night: return .night
        case .wilt, .slip: return .slip
        case .warn: return .hard
        case .growing: return .growing
        case .working: return .working
        }
    }

    private static func rgb(_ hex: UInt32) -> Color {
        Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }

    /// The glow at the top, the mid tone and the ground, per mood.
    private var tones: (top: Color, deep: Color, base: Color) {
        switch mood {
        case .day: return (UPalette.warm, UPalette.deep, UPalette.base)
        case .night: return (Self.rgb(0x1B2148), Self.rgb(0x0D0F1C), Self.rgb(0x080912))
        case .wilt: return (Self.rgb(0x2C2610), UPalette.deep, UPalette.base)
        case .warn: return (Self.rgb(0x6A2E0E), Self.rgb(0x1A0F0A), Self.rgb(0x120A06))
        case .growing: return (Self.rgb(0x25472B), Self.rgb(0x0E1710), Self.rgb(0x0A120C))
        case .working: return (Self.rgb(0x1C3A48), Self.rgb(0x0A1318), Self.rgb(0x071014))
        case .slip: return (Self.rgb(0x33322E), Self.rgb(0x131312), Self.rgb(0x0C0C0B))
        }
    }
}

/// The colours of the moment, as the phone prototype draws them
/// (design/unrot-phone-prototype-2026-11-24): a ground, a card, a raised well, the
/// bar, a track, ink, muted text and the gold of that moment. Same values as
/// Android's `UnrotMood` (muted text a step brighter than the prototype, for contrast).
struct UTones: Equatable {
    let cv, card, raised, bar, track, ink, mut, gold, goldTop, goldBot, goldInk: Color

    private static func c(_ hex: UInt32) -> Color {
        Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
    private init(_ v: [UInt32]) {
        cv = Self.c(v[0]); card = Self.c(v[1]); raised = Self.c(v[2]); bar = Self.c(v[3]); track = Self.c(v[4])
        ink = Self.c(v[5]); mut = Self.c(v[6]); gold = Self.c(v[7]); goldTop = Self.c(v[8]); goldBot = Self.c(v[9]); goldInk = Self.c(v[10])
    }

    static func of(_ mood: UnrotMood) -> UTones {
        switch mood {
        // Onyx (November 2026): one near-black ground for every moment. Only the gold changes,
        // and only when the glass is hurt (ember) or broken (ash). The moment shows as a soft
        // light at the top of the screen instead (`UBackdrop`).
        case .hard: return onyx(0xF1A67C, 0xF8C09C, 0xDC7F4F, 0x260E02)
        case .slip: return onyx(0xCFC9BB, 0xDDD7C9, 0xA9A292, 0x1A1812)
        default: return onyx(0xE7C684, 0xF5E1B0, 0xCFA558, 0x1C1404)
        }
    }

    private static func onyx(_ gold: UInt32, _ top: UInt32, _ bot: UInt32, _ ink: UInt32) -> UTones {
        UTones([0x09090A, 0x141415, 0x1F1F21, 0x0F0F10, 0x2B2B2E, 0xF6F3ED, 0xA29E96, gold, top, bot, ink])
    }

    var goldFill: LinearGradient { LinearGradient(colors: [goldTop, goldBot], startPoint: .top, endPoint: .bottom) }
}

private struct UTonesKey: EnvironmentKey { static let defaultValue = UTones.of(.rest) }

extension EnvironmentValues {
    /// The colours of the moment for every Unrot screen; set once at the root.
    var uTones: UTones {
        get { self[UTonesKey.self] }
        set { self[UTonesKey.self] = newValue }
    }
}

/// A soft glass card.
struct UCard<Content: View>: View {
    var padding: CGFloat = 16
    var highlight: Color? = nil
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) { content }
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .strokeBorder(highlight ?? UPalette.cardLine, lineWidth: 1)
            }
    }
}

/// Small caps label over a card.
struct ULabel: View {
    let key: LocalizedStringKey
    init(_ key: LocalizedStringKey) { self.key = key }
    var body: some View {
        Text(key)
            .font(.caption2.weight(.bold))
            .tracking(1.2)
            .textCase(.uppercase)
            .foregroundStyle(UPalette.dim)
            .accessibilityAddTraits(.isHeader)
    }
}

/// The one gold action. Big, round, glowing.
struct UGoldButton: View {
    let title: LocalizedStringKey
    var systemImage: String? = nil
    var pulse = false
    var wide = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let systemImage { Image(systemName: systemImage).font(.body.weight(.bold)) }
                Text(title).font(.headline.weight(.heavy))
            }
            .foregroundStyle(UPalette.onGold)
            .padding(.horizontal, 28)
            .padding(.vertical, 14)
            .frame(maxWidth: wide ? .infinity : nil, minHeight: 50)
            .background(UPalette.goldFill, in: Capsule())
            .shadow(color: UPalette.gold.opacity(0.45), radius: 14, y: 6)
            .overlay {
                if pulse {
                    Capsule().stroke(UPalette.gold.opacity(0.22), lineWidth: 8).padding(-6)
                }
            }
        }
        .buttonStyle(UPressStyle())
    }
}

/// A quiet pill for second actions.
struct UPillButton: View {
    let title: LocalizedStringKey
    var systemImage: String? = nil
    var tint: Color = UPalette.ink
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let systemImage { Image(systemName: systemImage) }
                Text(title).font(.subheadline.weight(.bold)).lineLimit(1).minimumScaleFactor(0.8)
            }
            .foregroundStyle(tint)
            .padding(.horizontal, 18)
            .frame(minHeight: 46)
            .frame(maxWidth: .infinity)
            .background(UPalette.toolFill, in: Capsule())
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 1) }
        }
        .buttonStyle(UPressStyle())
    }
}

/// A round tool with its name under it.
struct UToolButton: View {
    let title: LocalizedStringKey
    let systemImage: String
    var active = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 7) {
                Image(systemName: systemImage)
                    .font(.system(size: 21, weight: .semibold))
                    .foregroundStyle(active ? UPalette.onGold : .white)
                    .frame(maxWidth: .infinity, minHeight: 58)
                    .background {
                        if active { Capsule().fill(UPalette.goldFill) } else { Capsule().fill(UPalette.toolFill) }
                    }
                    .overlay { Capsule().strokeBorder(Color.white.opacity(active ? 0 : 0.12), lineWidth: 1) }
                    .shadow(color: .black.opacity(0.4), radius: 6, y: 4)
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(UPalette.dim)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
        }
        .buttonStyle(UPressStyle())
    }
}

/// Status chip in the header ("Shield on", "2 open", "2 steps left").
struct UChip: View {
    let text: Text
    let tint: Color
    let fill: Color

    var body: some View {
        HStack(spacing: 6) {
            Circle().fill(tint).frame(width: 7, height: 7)
            text.font(.footnote.weight(.bold)).foregroundStyle(tint).lineLimit(1).fixedSize()
        }
        .padding(.horizontal, 12)
        .frame(minHeight: 32)
        .background(fill, in: Capsule())
    }
}

/// A small press that never fights Reduce Motion.
struct UPressStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.96 : 1)
            .opacity(configuration.isPressed ? 0.9 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: configuration.isPressed)
    }
}

/// A screen title row: big serif title and an optional trailing view.
struct UTitleBar<Trailing: View>: View {
    let title: LocalizedStringKey
    var subtitle: Text? = nil
    @ViewBuilder var trailing: Trailing

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        // At the largest text sizes the chips go under the title instead of squeezing it.
        Group {
            if typeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 10) { titles; trailing }
            } else {
                HStack(alignment: .center) { titles; Spacer(minLength: 8); trailing }
            }
        }
        .padding(.top, 8)
    }

    private var titles: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.uDisplay(30))
                .foregroundStyle(UPalette.ink)
                .accessibilityAddTraits(.isHeader)
            if let subtitle { subtitle.font(.caption.weight(.medium)).foregroundStyle(UPalette.dim) }
        }
    }
}

/// A sheet's dark surface with its title.
struct USheet<Content: View>: View {
    let title: LocalizedStringKey
    var subtitle: LocalizedStringKey? = nil
    var tall = false
    @ViewBuilder var content: Content
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            Color(red: 0.090, green: 0.075, blue: 0.051).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(title).font(.uDisplay(24)).foregroundStyle(UPalette.ink)
                                .accessibilityAddTraits(.isHeader)
                            if let subtitle {
                                Text(subtitle).font(.subheadline).foregroundStyle(UPalette.dim)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark").font(.footnote.weight(.bold))
                                .foregroundStyle(UPalette.ink)
                                .frame(width: 34, height: 34)
                                .background(Color.white.opacity(0.12), in: Circle())
                        }
                        .accessibilityLabel(Text("u.close"))
                    }
                    content
                }
                .padding(20)
            }
        }
        .presentationDetents(tall ? [.large] : [.medium, .large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
    }
}

/// A choice in a list of options: round, gold when picked.
struct UOption: View {
    private static let marks = [["circle", "largecircle.fill.circle"], ["square", "checkmark.square.fill"]]
    let title: LocalizedStringKey
    var detail: LocalizedStringKey? = nil
    var systemImage: String? = nil
    let selected: Bool
    var multiple = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                if let systemImage {
                    Image(systemName: systemImage).font(.body.weight(.semibold))
                        .foregroundStyle(selected ? UPalette.goldLight : UPalette.ink)
                        .frame(width: 26)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.body.weight(.bold))
                        .foregroundStyle(selected ? UPalette.goldLight : UPalette.ink)
                    if let detail {
                        Text(detail).font(.footnote).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 8)
                Image(systemName: Self.marks[multiple ? 1 : 0][selected ? 1 : 0])
                    .foregroundStyle(selected ? UPalette.gold : UPalette.dim)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(selected ? UPalette.gold.opacity(0.12) : UPalette.card,
                        in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .strokeBorder(selected ? UPalette.gold : UPalette.cardLine, lineWidth: 1)
            }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// A key built from a prefix and a value ("u.pane." + "safari"). Every key it
/// can build is listed in Localizable.strings; UnrotCoreTests checks them.
func uKey(_ prefix: String, _ value: CustomStringConvertible) -> LocalizedStringKey {
    LocalizedStringKey(prefix + value.description)
}
