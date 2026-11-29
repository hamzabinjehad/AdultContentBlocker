import SwiftUI
import FamilyControls
import ManagedSettings

/// Hisn's 1.7.0 surfaces.
///
/// The app used to speak in system grouped lists and status rows. This pass
/// moves it to one calm canvas — warm paper in light mode, near-black in dark —
/// with large rounded type, soft cards and a single filled action per screen.
/// The colours are chosen for 4.5:1 body text on their own surface, and every
/// state is also carried by words, never by colour alone.
enum HnPalette {
#if UNROT
    // Unrot (dark only) shows these shared screens in its own warm room:
    // near-black brown, cream ink, gold text and a bronze fill that keeps
    // white labels at 4.7:1.
    static let canvas = dynamic(light: 0x0E0A06, dark: 0x0E0A06)
    static let card = dynamic(light: 0x1C1712, dark: 0x1C1712)
    static let soft = dynamic(light: 0x29221A, dark: 0x29221A)
    static let ink = dynamic(light: 0xF6EEDD, dark: 0xF6EEDD)
    static let muted = dynamic(light: 0xA99D86, dark: 0xA99D86)
    static let line = dynamic(light: 0xFFFFFF, dark: 0xFFFFFF, lightAlpha: 0.09, darkAlpha: 0.09)
    static let accent = Color(red: 0.604, green: 0.416, blue: 0.071)
    static let accentText = dynamic(light: 0xFFDF8A, dark: 0xFFDF8A)
    static let accentSoft = dynamic(light: 0x3A2810, dark: 0x3A2810)
    static let inkCard = Color(red: 0.071, green: 0.047, blue: 0.024)
    static let onInk = Color.white
    static let onInkMuted = Color(white: 0.74)
    static let calm = dynamic(light: 0x8FD39A, dark: 0x8FD39A)
    static let calmSoft = dynamic(light: 0x18291A, dark: 0x18291A)
    static let ember = dynamic(light: 0xFFB366, dark: 0xFFB366)
    static let emberSoft = dynamic(light: 0x33200F, dark: 0x33200F)
    static let onInkAccent = Color(red: 1.0, green: 0.875, blue: 0.541)
    static let onInkCalm = Color(red: 0.561, green: 0.827, blue: 0.604)
    static let onInkEmber = Color(red: 1.0, green: 0.702, blue: 0.4)
#else
    // The Islamic edition shows these shared protection screens in the person's chosen look
    // (Fajr, Madinah or Layl), the same tokens as HisnLook: flat colours, no glow.
    private struct Look {
        let canvas, card, soft, ink, muted, line, pri, priInk, chip, deep, deepInk, gold: UInt32
        let dark: Bool
    }
    private static let fajr = Look(canvas: 0xFBF1EC, card: 0xFFFFFF, soft: 0xF5EBF1, ink: 0x241640, muted: 0x6D6280, line: 0xEFE3EA,
                                   pri: 0x2B1A5E, priInk: 0xFFFFFF, chip: 0xEFE6F6, deep: 0x2B1A5E, deepInk: 0xFFFFFF, gold: 0xE9C46A, dark: false)
    private static let madinah = Look(canvas: 0xF7F4EA, card: 0xFFFFFF, soft: 0xEEF2E8, ink: 0x13261E, muted: 0x5C6B62, line: 0xE5E7DC,
                                      pri: 0x0F4D3A, priInk: 0xFFFFFF, chip: 0xE5EFE6, deep: 0x0F3D2F, deepInk: 0xFFFFFF, gold: 0xE9C46A, dark: false)
    private static let layl = Look(canvas: 0x14132C, card: 0x1F1E3E, soft: 0x24234A, ink: 0xEFEBFA, muted: 0xA9A5C6, line: 0x302E57,
                                   pri: 0xE9C46A, priInk: 0x1B1530, chip: 0x2A2952, deep: 0x0D0C24, deepInk: 0xEFEBFA, gold: 0xE9C46A, dark: true)
    private static var look: Look {
        switch UserDefaults.standard.string(forKey: "hisn.look.now") ?? UserDefaults.standard.string(forKey: "hisn.look") {
        case "madinah": return madinah
        case "layl": return layl
        default: return fajr
        }
    }
    /// Whether the chosen look is the night one; the screens follow it, not the system setting.
    static var lookIsDark: Bool { look.dark }
    private static func hex(_ v: UInt32, _ alpha: Double = 1) -> Color {
        Color(red: Double((v >> 16) & 0xFF) / 255, green: Double((v >> 8) & 0xFF) / 255, blue: Double(v & 0xFF) / 255).opacity(alpha)
    }

    static var canvas: Color { hex(look.canvas) }
    static var card: Color { hex(look.card) }
    static var soft: Color { hex(look.soft) }
    static var ink: Color { hex(look.ink) }
    static var muted: Color { hex(look.muted) }
    static var line: Color { hex(look.line) }
    static var accent: Color { hex(look.pri) }
    static var accentText: Color { hex(look.dark ? look.gold : look.pri) }
    static var accentSoft: Color { hex(look.chip) }
    static var inkCard: Color { hex(look.deep) }
    static var onInk: Color { hex(look.deepInk) }
    static let onInkMuted = Color(white: 0.78)
    static var calm: Color { look.dark ? hex(0x6FD49B) : hex(0x1F7A4D) }
    static var calmSoft: Color { look.dark ? hex(0x183325) : hex(0xE2F3E8) }
    static var ember: Color { look.dark ? hex(0xF2A467) : hex(0xA9480A) }
    static var emberSoft: Color { look.dark ? hex(0x33200F) : hex(0xFBEADF) }
    static var onInkAccent: Color { hex(look.gold) }
    static let onInkCalm = Color(red: 0.47, green: 0.85, blue: 0.67)
    static let onInkEmber = Color(red: 0.99, green: 0.75, blue: 0.48)

#endif

    private static func dynamic(light: UInt32, dark: UInt32,
                                lightAlpha: CGFloat = 1, darkAlpha: CGFloat = 1) -> Color {
        Color(uiColor: UIColor { traits in
            let value = traits.userInterfaceStyle == .dark ? dark : light
            let alpha = traits.userInterfaceStyle == .dark ? darkAlpha : lightAlpha
            return UIColor(red: CGFloat((value >> 16) & 0xFF) / 255,
                           green: CGFloat((value >> 8) & 0xFF) / 255,
                           blue: CGFloat(value & 0xFF) / 255,
                           alpha: alpha)
        })
    }
}

extension Font {
#if UNROT
    private static let hnDesign: Font.Design = .rounded
#else
    private static let hnDesign: Font.Design = .default
#endif
    /// Rounded, large and quiet: the words carry the weight, not the chrome.
    static func hnHero() -> Font { .system(.largeTitle, design: hnDesign).weight(.bold) }
    static func hnTitle() -> Font { .system(.title2, design: hnDesign).weight(.bold) }
    static func hnHeadline() -> Font { .system(.headline, design: hnDesign) }
    static func hnNumber() -> Font {
        .system(.largeTitle, design: hnDesign).weight(.heavy).monospacedDigit()
    }
    static func hnSmallNumber() -> Font {
        .system(.headline, design: hnDesign).weight(.bold).monospacedDigit()
    }
}

// MARK: - Surfaces

/// The canvas every tab sits on.
struct HnCanvas<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ZStack {
            HnPalette.canvas.ignoresSafeArea()
            content
        }
#if !UNROT
        .preferredColorScheme(HnPalette.lookIsDark ? .dark : .light)
#endif
    }
}

/// One soft card. No shadow in dark mode, where a shadow only muddies the ink.
struct HnCard<Content: View>: View {
    var padding: CGFloat
    var tint: Color?
    let content: Content
    @Environment(\.colorScheme) private var colorScheme

    init(padding: CGFloat = 20, tint: Color? = nil, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.tint = tint
        self.content = content()
    }

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(padding)
            .background {
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .fill(HnPalette.card)
                    .overlay {
                        if let tint {
                            RoundedRectangle(cornerRadius: 28, style: .continuous)
                                .fill(tint.opacity(0.10))
                        }
                    }
            }
            .overlay {
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .strokeBorder(HnPalette.line, lineWidth: 1)
            }
#if UNROT
            .shadow(color: colorScheme == .dark ? .clear : .black.opacity(0.05),
                    radius: 18, x: 0, y: 8)
#endif
    }
}

/// The deep card used once per screen for the thing that matters most: tonight's
/// state, the pause, the streak. It is the same navy as the shield, so the
/// system screen and the app screen feel like one voice.
struct HnInkCard<Content: View>: View {
    var padding: CGFloat
    let content: Content

    init(padding: CGFloat = 22, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(padding)
            .background {
                ZStack {
                    RoundedRectangle(cornerRadius: 30, style: .continuous)
                        .fill(HnPalette.inkCard)
#if UNROT
                    RadialGradient(colors: [HnPalette.accent.opacity(0.42), .clear],
                                   center: .topTrailing, startRadius: 4, endRadius: 260)
                        .clipShape(RoundedRectangle(cornerRadius: 30, style: .continuous))
                    RadialGradient(colors: [HnPalette.accent.opacity(0.18), .clear],
                                   center: .bottomLeading, startRadius: 2, endRadius: 220)
                        .clipShape(RoundedRectangle(cornerRadius: 30, style: .continuous))
#endif
                }
            }
            .overlay {
                RoundedRectangle(cornerRadius: 30, style: .continuous)
                    .strokeBorder(Color.white.opacity(0.08), lineWidth: 1)
            }
    }
}

// MARK: - Type

/// A screen's opening line: one large title, one short subtitle.
struct HnIntro: View {
    let title: LocalizedStringKey
    var subtitle: LocalizedStringKey?
    var onInk = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.hnHero())
                .foregroundStyle(onInk ? HnPalette.onInk : HnPalette.ink)
                .accessibilityAddTraits(.isHeader)
            if let subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(onInk ? HnPalette.onInkMuted : HnPalette.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// A small word in a capsule: "On", "1 of 3 opens".
struct HnBadge: View {
    let text: LocalizedStringKey
    var tint: Color = HnPalette.accentText
    var onInk = false

    var body: some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .foregroundStyle(tint)
            .padding(.horizontal, 11)
            .padding(.vertical, 6)
            .background(Capsule().fill(tint.opacity(onInk ? 0.18 : 0.12)))
    }
}

// MARK: - Actions

/// The one filled action on a screen, plus its quieter siblings.
struct HnButton: View {
    enum Kind { case filled, quiet, outline, onInk, text, textOnInk }

    let title: LocalizedStringKey
    var systemImage: String?
    var kind: Kind = .filled
    var fullWidth = true
    var loading = false
    let action: () -> Void

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        Button(action: action) {
            HStack(spacing: 9) {
                if loading {
                    ProgressView().tint(foreground)
                } else if let systemImage {
                    Image(systemName: systemImage).font(.body.weight(.semibold))
                }
                Text(title)
                    .font(.hnHeadline())
                    .lineLimit(dynamicTypeSize.isAccessibilitySize ? 3 : 2)
                    .multilineTextAlignment(.center)
            }
            .foregroundStyle(foreground)
            .frame(maxWidth: fullWidth ? .infinity : nil)
            .padding(.horizontal, fullWidth ? 18 : 20)
            .frame(minHeight: 52)
            .background(background)
            .clipShape(Capsule())
            .overlay {
                if kind == .outline {
                    Capsule().strokeBorder(HnPalette.line, lineWidth: 1)
                }
            }
        }
        .buttonStyle(.plain)
        .disabled(loading)
    }

    private var foreground: Color {
        switch kind {
        case .filled: return .white
        case .onInk: return HnPalette.inkCard
        case .quiet: return HnPalette.ink
        case .outline, .text: return HnPalette.accentText
        case .textOnInk: return HnPalette.onInkAccent
        }
    }

    @ViewBuilder private var background: some View {
        switch kind {
        case .filled: HnPalette.accent
        case .onInk: Color.white
        case .quiet: HnPalette.soft
        case .outline, .text, .textOnInk: Color.clear
        }
    }
}

/// The visual of a row that goes somewhere. Kept separate from the tappable
/// wrapper so a `NavigationLink` and a sheet button look identical.
struct HnRowContent: View {
    let systemImage: String
    let title: LocalizedStringKey
    var detail: LocalizedStringKey?
    var trailing: LocalizedStringKey?
    var tint: Color = HnPalette.accent
    var showsChevron = true

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: systemImage)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 42, height: 42)
                .background(tint.opacity(0.12), in: RoundedRectangle(cornerRadius: 13, style: .continuous))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(HnPalette.ink)
                    .multilineTextAlignment(.leading)
                if let detail {
                    Text(detail)
                        .font(.footnote)
                        .foregroundStyle(HnPalette.muted)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
            if let trailing {
                Text(trailing)
                    .font(.footnote.weight(.medium))
                    .foregroundStyle(HnPalette.muted)
                    .multilineTextAlignment(.trailing)
            }
            if showsChevron {
                Image(systemName: "chevron.forward")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(HnPalette.muted.opacity(0.7))
                    .accessibilityHidden(true)
            }
        }
        .padding(.vertical, 4)
        .contentShape(Rectangle())
    }
}

/// A tappable row inside a card.
struct HnLinkRow: View {
    let systemImage: String
    let title: LocalizedStringKey
    var detail: LocalizedStringKey?
    var trailing: LocalizedStringKey?
    var tint: Color = HnPalette.accent
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HnRowContent(systemImage: systemImage, title: title, detail: detail,
                         trailing: trailing, tint: tint)
        }
        .buttonStyle(.plain)
    }
}

/// A row that pushes a destination.
struct HnNavigationRow<Destination: View>: View {
    let systemImage: String
    let title: LocalizedStringKey
    var detail: LocalizedStringKey?
    var trailing: LocalizedStringKey?
    var tint: Color = HnPalette.accent
    @ViewBuilder let destination: () -> Destination

    var body: some View {
        NavigationLink {
            destination()
        } label: {
            HnRowContent(systemImage: systemImage, title: title, detail: detail,
                         trailing: trailing, tint: tint)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Numbers

/// A progress ring. Used for the protection layers; the number is also written
/// beside it, so the ring is never the only carrier of the state.
struct HnRing: View {
    let value: Double
    var size: CGFloat = 74
    var lineWidth: CGFloat = 7
    var tint: Color = HnPalette.accent
    /// Shown as a ratio, which keeps its order in Arabic as well as English.
    let done: Int
    let total: Int
    var onInk = false

    var body: some View {
        ZStack {
            Circle()
                .stroke(onInk ? Color.white.opacity(0.16) : HnPalette.soft, lineWidth: lineWidth)
            Circle()
                .trim(from: 0, to: min(max(value, 0), 1))
                .stroke(tint, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                .rotationEffect(.degrees(-90))
            Text(verbatim: "\(done)/\(total)")
                .font(.hnSmallNumber())
                .foregroundStyle(onInk ? HnPalette.onInk : HnPalette.ink)
                .minimumScaleFactor(0.6)
                .lineLimit(1)
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// Seven dots: the last week of practice. A filled dot is a day with a finished
/// pause; today has a ring around it.
struct HnWeekDots: View {
    /// Oldest first, seven entries.
    let days: [HnWeekDots.Day]

    struct Day: Equatable {
        let letter: String
        let done: Bool
        let today: Bool
    }

    var body: some View {
        HStack(spacing: 8) {
            ForEach(Array(days.enumerated()), id: \.offset) { _, day in
                VStack(spacing: 6) {
                    ZStack {
                        Circle()
                            .fill(day.done ? HnPalette.accent : Color.clear)
                            .frame(width: 26, height: 26)
                        Circle()
                            .strokeBorder(day.done ? Color.clear
                                                   : HnPalette.muted.opacity(0.35), lineWidth: 1.5)
                            .frame(width: 26, height: 26)
                        if day.done {
                            Image(systemName: "checkmark")
                                .font(.system(size: 11, weight: .heavy))
                                .foregroundStyle(.white)
                        }
                        if day.today {
                            Circle()
                                .strokeBorder(HnPalette.accent, lineWidth: 2)
                                .frame(width: 34, height: 34)
                        }
                    }
                    .frame(width: 34, height: 34)
                    Text(verbatim: day.letter)
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(HnPalette.muted)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - Controls

/// A −/+ stepper in a soft capsule, sized for one thumb.
struct HnStepper: View {
    let title: LocalizedStringKey
    let value: Int
    let range: ClosedRange<Int>
    var step = 1
    var suffix: LocalizedStringKey?
    let onChange: (Int) -> Void

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(HnPalette.ink)
                if let suffix {
                    Text(suffix)
                        .font(.caption)
                        .foregroundStyle(HnPalette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
            HStack(spacing: 4) {
                stepButton("minus", enabled: value - step >= range.lowerBound) {
                    onChange(max(range.lowerBound, value - step))
                }
                Text(verbatim: "\(value)")
                    .font(.hnSmallNumber())
                    .foregroundStyle(HnPalette.ink)
                    .frame(minWidth: dynamicTypeSize.isAccessibilitySize ? 44 : 34)
                    .monospacedDigit()
                stepButton("plus", enabled: value + step <= range.upperBound) {
                    onChange(min(range.upperBound, value + step))
                }
            }
            .padding(4)
            .background(HnPalette.soft, in: Capsule())
        }
    }

    private func stepButton(_ symbol: String, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 13, weight: .bold))
                .foregroundStyle(enabled ? HnPalette.ink : HnPalette.muted.opacity(0.5))
                .frame(width: 34, height: 34)
                .background(HnPalette.card, in: Circle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(Text(verbatim: symbol == "plus" ? "+" : "−"))
    }
}

/// One tappable option in a rule editor: icon, name, one honest line.
/// Painted images an edition draws in place of symbols on shared rows, by symbol name. Empty
/// (symbols) unless an edition sets it; Unlure sets it for its rule editor.
private struct HnArtKey: EnvironmentKey { static let defaultValue: [String: String] = [:] }

extension EnvironmentValues {
    var hnArt: [String: String] {
        get { self[HnArtKey.self] }
        set { self[HnArtKey.self] = newValue }
    }
}

struct HnOptionRow: View {
    let systemImage: String
    let title: LocalizedStringKey
    let detail: LocalizedStringKey
    let selected: Bool
    let action: () -> Void
    @Environment(\.hnArt) private var art

    var body: some View {
        Button(action: action) {
            HStack(spacing: 13) {
                Group {
                    if let painted = art[systemImage] {
                        Image(painted).resizable().scaledToFit().padding(4)
                    } else {
                        Image(systemName: systemImage)
                    }
                }
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(selected ? .white : HnPalette.accent)
                    .frame(width: 40, height: 40)
                    .background(selected ? HnPalette.accent : HnPalette.accentSoft,
                                in: RoundedRectangle(cornerRadius: 13, style: .continuous))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(HnPalette.ink)
                    Text(detail)
                        .font(.caption)
                        .foregroundStyle(HnPalette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 8)
                if selected {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(HnPalette.accent)
                        .accessibilityHidden(true)
                } else {
                    Image(systemName: "circle")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(HnPalette.muted.opacity(0.4))
                        .accessibilityHidden(true)
                }
            }
            .padding(10)
            .background(selected ? HnPalette.accentSoft.opacity(0.6) : Color.clear,
                        in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

// MARK: - The app's own icons

/// The chosen apps as the system draws them: FamilyControls tokens render the
/// real icon without revealing which app it is to Hisn.
struct HnAppIcons: View {
    let applicationTokens: Set<ApplicationToken>
    let categoryTokens: Set<ActivityCategoryToken>
    var emptySymbol = "app"
    var size: CGFloat = 30
    var maxShown = 3

    private var count: Int {
        applicationTokens.count + (categoryTokens.isEmpty ? 0 : 1)
    }

    var body: some View {
        HStack(spacing: -6) {
            if count == 0 {
                Image(systemName: emptySymbol)
                    .font(.system(size: size * 0.48, weight: .medium))
                    .foregroundStyle(HnPalette.muted)
                    .frame(width: size, height: size)
                    .background(HnPalette.soft, in: RoundedRectangle(cornerRadius: size * 0.3, style: .continuous))
                    .accessibilityHidden(true)
            } else {
                ForEach(Array(applicationTokens.prefix(maxShown)), id: \.self) { token in
                    Label(token)
                        .labelStyle(.iconOnly)
                        .frame(width: size, height: size)
                        .clipShape(RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
                        .background(HnPalette.card, in: RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
                        .overlay {
                            RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                                .strokeBorder(HnPalette.card, lineWidth: 2)
                        }
                }
                if !categoryTokens.isEmpty {
                    Image(systemName: "square.grid.2x2.fill")
                        .font(.system(size: size * 0.4, weight: .semibold))
                        .foregroundStyle(HnPalette.accent)
                        .frame(width: size, height: size)
                        .background(HnPalette.accentSoft, in: RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
                        .overlay {
                            RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                                .strokeBorder(HnPalette.card, lineWidth: 2)
                        }
                        .accessibilityHidden(true)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("apps.icons.a11y"))
    }
}

/// A quiet heading for a group of cards.
struct HnSectionLabel: View {
    let title: LocalizedStringKey

    init(_ title: LocalizedStringKey) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(.footnote.weight(.bold))
            .textCase(.uppercase)
            .foregroundStyle(HnPalette.muted)
            .tracking(0.6)
            .accessibilityAddTraits(.isHeader)
    }
}

/// The app's mark: three soft bars. Drawn, not bundled, so it scales with the
/// type and carries no asset weight.
struct HnMark: View {
    var size: CGFloat = 30
    var tint: Color = HnPalette.accent

    var body: some View {
        mark
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }

#if UNROT
    private var mark: some View {
        VStack(spacing: size * 0.13) {
            Capsule().fill(tint).frame(width: size * 0.62, height: size * 0.2)
            Capsule().fill(tint).frame(width: size * 0.44, height: size * 0.2)
            Capsule().fill(tint).frame(width: size * 0.78, height: size * 0.22)
        }
    }
#else
    /// The Islamic edition's flat gate mark, the same as its first run.
    private var mark: some View { HisnGateMark().fill(tint, style: FillStyle(eoFill: true)) }
#endif
}

extension View {
    /// A grouped list on the edition's own canvas. Unrot paints its room where it shows these
    /// screens; the Islamic edition gives them the chosen look's sky behind white cards.
    @ViewBuilder func hnListRoom() -> some View {
#if UNROT
        self
#else
        scrollContentBackground(.hidden)
            .background { HnPalette.canvas.ignoresSafeArea() }
            .preferredColorScheme(HnPalette.lookIsDark ? .dark : .light)
#endif
    }

    /// The readable column shared by every tab on iPad.
    func hnColumn(regular: Bool) -> some View {
        frame(maxWidth: regular ? 760 : .infinity)
            .frame(maxWidth: .infinity)
    }
}
