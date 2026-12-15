import SwiftUI
import UIKit

/*
 * Setup, third pass (prototype v120): the shared pieces every setup page is built from, ported from
 * Android's UnrotSetup3.kt and the shared parts of UnrotSetup3Questions.kt and UnrotSetup3Round3.kt.
 * The rules every page follows:
 *  - the page says what it is in one title; the gold button works from the first moment;
 *  - one whole object in the middle, never loose cut-outs moved by code;
 *  - soft lights only; every loop rests when the system asks for no motion.
 * All words come from `S3T` and are shown with `Text(verbatim:)`.
 */

// MARK: - Colours

/// Android's setup colours. Gold is the app's own gold.
enum S3Color {
    static let gold = UPalette.gold                                          // #E7C684
    static let gold2 = Color(red: 0.953, green: 0.875, blue: 0.659)          // #F3DFA8
    static let ink = Color(red: 0.961, green: 0.945, blue: 0.914)            // #F5F1E9
    static let ink2 = ink.opacity(0.74)
    static let ink3 = ink.opacity(0.56)
    static let stone = Color(red: 0.106, green: 0.106, blue: 0.114)          // #1B1B1D
    static let pit = Color(red: 0.067, green: 0.067, blue: 0.075)            // #111113
    static let edge = Color.white.opacity(0.08)
    static let ember = Color(red: 1, green: 0.478, blue: 0.431)              // #FF7A6E
    /// The dark ink on gold.
    static let goldInk = UPalette.onGold
    /// The brass of plaques and seals: light to deep.
    static let brass = [Color(red: 0.953, green: 0.875, blue: 0.659), Color(red: 0.788, green: 0.604, blue: 0.271), Color(red: 0.557, green: 0.396, blue: 0.149)]
    static let brassInk = Color(red: 0.290, green: 0.204, blue: 0.063)       // #4A3410
    /// The lamp over each of the five parts: warm, ember, moss, green-gold, gold.
    static let lamps = [UPalette.gold, Color(red: 0.878, green: 0.541, blue: 0.361), Color(red: 0.725, green: 0.788, blue: 0.541),
                        Color(red: 0.812, green: 0.847, blue: 0.541), Color(red: 0.941, green: 0.812, blue: 0.522)]
}

// MARK: - Haptics and dates

enum S3Haptic {
    /// A picked answer, a moved value.
    static func tick() { UISelectionFeedbackGenerator().selectionChanged() }
    /// Something worked: planted, signed, switched on.
    static func confirm() { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    /// A firm knock: a door closing, a rule set.
    static func firm() { UIImpactFeedbackGenerator(style: .rigid).impactOccurred() }
}

enum S3Date {
    private static func formatter(_ format: String) -> DateFormatter {
        let f = DateFormatter()
        f.locale = Locale(identifier: AppLanguage.german ? "de_DE" : "en_GB")
        f.dateFormat = format
        return f
    }
    private static let shortFormat = formatter(AppLanguage.german ? "d. MMM" : "d MMM")
    private static let longFormat = formatter(AppLanguage.german ? "d. MMMM" : "d MMMM")
    /// "3 Dec".
    static func short(_ date: Date = Date()) -> String { shortFormat.string(from: date) }
    /// "3 December".
    static func long(_ date: Date = Date()) -> String { longFormat.string(from: date) }
    /// Minutes after midnight as "23:00" (any number of minutes, wrapped into one day).
    static func clock(_ minutes: Int) -> String {
        let m = ((minutes % 1440) + 1440) % 1440
        return String(format: "%02d:%02d", m / 60, m % 60)
    }
}

// MARK: - Words

/// The page title: one serif line, with the words that matter in pale gold.
struct S3Title: View {
    let text: String
    var em: String? = nil
    var center = false
    var size: CGFloat = 31

    init(_ text: String, em: String? = nil, center: Bool = false, size: CGFloat = 31) {
        self.text = text; self.em = em; self.center = center; self.size = size
    }

    var body: some View {
        styled
            .font(.s3Display(size, weight: .regular))
            .lineSpacing(size * 0.08)
            .multilineTextAlignment(center ? .center : .leading)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: center ? .center : .leading)
            .accessibilityAddTraits(.isHeader)
    }

    private var styled: Text {
        guard let em, !em.isEmpty, let range = text.range(of: em) else {
            return Text(verbatim: text).foregroundColor(S3Color.ink)
        }
        return Text(verbatim: String(text[..<range.lowerBound])).foregroundColor(S3Color.ink)
            + Text(verbatim: em).foregroundColor(S3Color.gold2)
            + Text(verbatim: String(text[range.upperBound...])).foregroundColor(S3Color.ink)
    }
}

struct S3Sub: View {
    let text: String
    var center = false
    init(_ text: String, center: Bool = false) { self.text = text; self.center = center }

    var body: some View {
        Text(verbatim: text).font(.system(size: 15.5)).foregroundStyle(S3Color.ink2)
            .lineSpacing(4)
            .multilineTextAlignment(center ? .center : .leading)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: center ? .center : .leading)
    }
}

/// A small spaced label in gold: "WHAT THIS CHANGES", "SUGGESTED FOR YOU".
struct S3Label: View {
    let text: String
    var color: Color = S3Color.gold
    init(_ text: String, color: Color = S3Color.gold) { self.text = text; self.color = color }

    var body: some View {
        Text(verbatim: text.uppercased()).font(.system(size: 11, weight: .medium)).tracking(1.5)
            .foregroundStyle(color)
    }
}

// MARK: - The lit stone card

private struct S3LitModifier: ViewModifier {
    let radius: CGFloat
    let selected: Bool

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)
        content
            .background {
                shape.fill(LinearGradient(colors: selected
                    ? [Color(red: 0.180, green: 0.153, blue: 0.094), Color(red: 0.118, green: 0.102, blue: 0.067)]
                    : [Color(red: 0.125, green: 0.125, blue: 0.133), Color(red: 0.086, green: 0.086, blue: 0.090)],
                    startPoint: .top, endPoint: .bottom))
            }
            .overlay {
                // A little lamp light on the top edge.
                shape.fill(LinearGradient(stops: [.init(color: Color(red: 1, green: 0.941, blue: 0.824).opacity(0.10), location: 0),
                                                  .init(color: .clear, location: 0.2)], startPoint: .top, endPoint: .bottom))
                    .allowsHitTesting(false)
            }
            .overlay {
                shape.strokeBorder(selected ? S3Color.gold.opacity(0.85) : S3Color.edge, lineWidth: selected ? 1.5 : 1)
                    .allowsHitTesting(false)
            }
            .clipShape(shape)
    }
}

extension View {
    /// The lit stone card every answer and fact sits on: stone, a hairline, a little lamp light on the top edge.
    func s3Lit(radius: CGFloat = 18, selected: Bool = false) -> some View {
        modifier(S3LitModifier(radius: radius, selected: selected))
    }
}

// MARK: - Small drawn marks

/// A small gold tick, drawn: used inside lines of text where a painted object would be too small to read.
struct S3Tick: View {
    var color: Color = S3Color.gold
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            Path { p in
                p.move(to: CGPoint(x: w * 0.12, y: h * 0.55))
                p.addLine(to: CGPoint(x: w * 0.40, y: h * 0.82))
                p.addLine(to: CGPoint(x: w * 0.90, y: h * 0.20))
            }
            .stroke(color, style: StrokeStyle(lineWidth: w * 0.16, lineCap: .round, lineJoin: .round))
        }
        .accessibilityHidden(true)
    }
}

/// A small padlock, drawn, for the fine print under a button.
struct S3LockMark: View {
    var color: Color = S3Color.gold
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                Path { p in
                    p.addArc(center: CGPoint(x: w * 0.5, y: h * 0.39), radius: w * 0.24,
                             startAngle: .degrees(180), endAngle: .degrees(360), clockwise: false)
                    p.addLine(to: CGPoint(x: w * 0.74, y: h * 0.46))
                    p.move(to: CGPoint(x: w * 0.26, y: h * 0.39))
                    p.addLine(to: CGPoint(x: w * 0.26, y: h * 0.46))
                }
                .stroke(color, style: StrokeStyle(lineWidth: w * 0.12, lineCap: .round))
                RoundedRectangle(cornerRadius: w * 0.14, style: .continuous).fill(color)
                    .frame(width: w * 0.72, height: h * 0.50).offset(x: w * 0.14, y: h * 0.44)
            }
        }
        .accessibilityHidden(true)
    }
}

/// "Only this iPhone knows." with the small lock.
struct S3Private: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        HStack(spacing: 7) {
            S3LockMark().frame(width: 12, height: 12)
            Text(verbatim: text).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                .fixedSize(horizontal: false, vertical: true)
        }
        .accessibilityElement(children: .combine)
    }
}

/// "What this changes": the answer's effect, said at once, so every question feels listened to.
struct S3Changes: View {
    let lines: [String]
    var empty = ""

    var body: some View {
        // Nothing picked yet: no card. The button already says "Pick at least one" (11 Dec, less text).
        if !(lines.isEmpty && !empty.isEmpty) { card }
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 6) {
            S3Label(S3T.changes)
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                HStack(alignment: .top, spacing: 8) {
                    S3Tick().frame(width: 13, height: 13).padding(.top, 4)
                    Text(verbatim: line).font(.s3Display(15.5, weight: .regular)).foregroundStyle(S3Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .transition(.opacity.combined(with: .move(edge: .bottom)))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 15).padding(.vertical, 13)
        .s3Lit()
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Painted objects

/// The painted bell jar (jar3_*): one whole picture, its black ground faded into the page.
struct S3Jar: View {
    let name: String
    var size: CGFloat
    init(_ name: String, size: CGFloat) { self.name = name; self.size = size }

    var body: some View {
        Image(name).resizable().scaledToFit()
            .frame(width: size, height: size)
            .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: size * 0.5))
            .accessibilityHidden(true)
    }
}

/// The gold "18+" coin: the picture for adult content, so the word never has to be printed large.
struct S3Coin18: View {
    var size: CGFloat
    init(size: CGFloat) { self.size = size }

    var body: some View {
        ZStack {
            Circle().fill(LinearGradient(colors: [Color(red: 0.965, green: 0.875, blue: 0.651), Color(red: 0.722, green: 0.537, blue: 0.227)],
                                         startPoint: .top, endPoint: .bottom))
            Circle().fill(Color(red: 0.090, green: 0.075, blue: 0.039)).frame(width: size * 0.80, height: size * 0.80)
            Circle().strokeBorder(Color(red: 1, green: 0.953, blue: 0.812).opacity(0.4), lineWidth: max(0.5, size * 0.02))
                .frame(width: size * 0.80, height: size * 0.80)
            Text(verbatim: "18+").font(.system(size: size * 0.30, weight: .bold)).foregroundStyle(S3Color.gold2)
                .lineLimit(1).minimumScaleFactor(0.5)
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// A brass object shown whole and free-standing (no tile, aspect kept), with a soft shadow and a gold
/// floor glow; when `art` is nil, the brass eye crossed by a gold strike (adult content, closed).
/// Matches the 2 Dec setup prototype's `glyph()`.
struct S3Well: View {
    let art: String?
    var size: CGFloat = 56
    init(_ art: String?, size: CGFloat = 56) { self.art = art; self.size = size }

    var body: some View {
        if let art { S3Brass(art, size: size) } else { S3AdultEye(size: size) }
    }
}

/// One brass object, whole: fitted with its own proportions, soft drop shadow, gold glow on the floor.
struct S3Brass: View {
    let art: String
    var size: CGFloat
    init(_ art: String, size: CGFloat) { self.art = art; self.size = size }

    var body: some View {
        Image(art).resizable().scaledToFit()
            .shadow(color: .black.opacity(0.55), radius: size * 0.07, y: size * 0.07)
            .frame(width: size, height: size)
            .background(alignment: .bottom) {
                Ellipse().fill(RadialGradient(colors: [S3Color.gold.opacity(0.22), .clear], center: .center,
                                              startRadius: 0, endRadius: size * 0.42))
                    .frame(width: size * 0.95, height: size * 0.26)
                    .offset(y: size * 0.06)
            }
            .accessibilityHidden(true)
    }
}

/// Adult content: the brass "18+" coin with its inlaid brass bar (the problem, closed). Painted 12 Dec;
/// it replaced the crossed-out eye, which did not read as adult content. Shown whole, aspect kept.
struct S3AdultEye: View {
    var size: CGFloat
    init(size: CGFloat) { self.size = size }

    var body: some View {
        Image("obj_adult18").resizable().scaledToFit()
            .shadow(color: .black.opacity(0.55), radius: size * 0.07, y: size * 0.07)
            .frame(width: size, height: size)
        .background(alignment: .bottom) {
            Ellipse().fill(RadialGradient(colors: [S3Color.gold.opacity(0.22), .clear], center: .center,
                                          startRadius: 0, endRadius: size * 0.42))
                .frame(width: size * 0.95, height: size * 0.26)
                .offset(y: size * 0.06)
        }
        .accessibilityHidden(true)
    }
}

/// The brass plaque under a jar: "Planted 3 Dec".
struct S3Plaque: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        Text(verbatim: text).font(.s3Display(15, weight: .regular)).tracking(0.4)
            .foregroundStyle(Color(red: 0.169, green: 0.122, blue: 0.024)).lineLimit(1)
            .padding(.horizontal, 20).padding(.vertical, 7)
            .background {
                RoundedRectangle(cornerRadius: 7, style: .continuous)
                    .fill(LinearGradient(colors: [Color(red: 0.949, green: 0.843, blue: 0.612), Color(red: 0.788, green: 0.635, blue: 0.341),
                                                  Color(red: 0.663, green: 0.518, blue: 0.235)], startPoint: .top, endPoint: .bottom))
                    .overlay(alignment: .top) {
                        LinearGradient(colors: [.white.opacity(0.5), .clear], startPoint: .top, endPoint: .bottom).frame(height: 2)
                            .clipShape(RoundedRectangle(cornerRadius: 7, style: .continuous))
                    }
                    .overlay {
                        HStack {
                            Circle().fill(Color(red: 0.227, green: 0.165, blue: 0.031).opacity(0.55)).frame(width: 3.2, height: 3.2)
                            Spacer()
                            Circle().fill(Color(red: 0.227, green: 0.165, blue: 0.031).opacity(0.55)).frame(width: 3.2, height: 3.2)
                        }
                        .padding(.horizontal, 5.4)
                    }
            }
    }
}

/// The brass name plaque: the name in serif when it is known, and "PLANTED 3 DEC" under it.
struct S3NamePlaque: View {
    let name: String
    var planted: Date = Date()

    var body: some View {
        VStack(spacing: 1) {
            if !name.isEmpty {
                Text(verbatim: name).font(.s3Display(16, weight: .medium)).tracking(0.6)
                    .foregroundStyle(S3Color.brassInk).lineLimit(1)
            }
            Text(verbatim: S3T.plantedOn(S3Date.short(planted)).uppercased()).font(.system(size: 11, weight: .semibold)).tracking(1.7)
                .foregroundStyle(S3Color.brassInk).lineLimit(1)
        }
        .padding(.horizontal, 18).padding(.vertical, 7)
        .frame(minWidth: 140)
        .background {
            RoundedRectangle(cornerRadius: 9, style: .continuous)
                .fill(LinearGradient(colors: S3Color.brass, startPoint: .top, endPoint: .bottom))
                .overlay(alignment: .top) {
                    LinearGradient(colors: [Color(red: 1, green: 0.98, blue: 0.902).opacity(0.8), .clear], startPoint: .top, endPoint: .bottom)
                        .frame(height: 1.5)
                        .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))
                }
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Answers

/// The round seal on an answer: an empty ring, or gold with a tick once picked.
struct S3Seal: View {
    let on: Bool
    init(on: Bool) { self.on = on }
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            Circle().strokeBorder(Color.white.opacity(0.24), lineWidth: 1.5).opacity(on ? 0 : 1)
            Circle().fill(LinearGradient(colors: [Color(red: 0.965, green: 0.875, blue: 0.651), Color(red: 0.820, green: 0.659, blue: 0.357)],
                                         startPoint: .top, endPoint: .bottom))
                .scaleEffect(on ? 1 : 0.01)
            S3Tick(color: S3Color.goldInk).frame(width: 11, height: 11).opacity(on ? 1 : 0)
        }
        .frame(width: 24, height: 24)
        .animation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.6), value: on)
        .accessibilityHidden(true)
    }
}

/// One answer as a full-width row: an object on the left when there is one, serif words, the seal.
struct S3Row: View {
    let text: String
    let on: Bool
    var art: String? = nil
    var minHeight: CGFloat = 56
    var burst = false
    let action: () -> Void

    var body: some View {
        Button { S3Haptic.tick(); action() } label: {
            HStack(spacing: 12) {
                if let art {
                    Image(art).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                }
                Text(verbatim: text).font(.s3Display(18.5, weight: .regular))
                    .foregroundStyle(on ? S3Color.gold2 : S3Color.ink)
                    .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                S3Seal(on: on)
                    .s3PickBurst(on: on, enabled: burst)
            }
            .padding(.leading, art != nil ? 10 : 18).padding(.trailing, 14).padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: minHeight)
            .s3Lit(radius: 16, selected: on)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

/// A chip: a brass object and a word or two.
struct S3Chip: View {
    let text: String
    let on: Bool
    var art: String? = nil
    var outline = false
    var burst = false
    /// Larger chips (the feel question, as the 2 Dec prototype: chips that fill the page).
    var large = false
    let action: () -> Void

    var body: some View {
        Button { S3Haptic.tick(); action() } label: {
            HStack(spacing: large ? 10 : 8) {
                if let art {
                    Image(art).resizable().scaledToFit().frame(width: large ? 36 : 30, height: large ? 36 : 30).accessibilityHidden(true)
                }
                Text(verbatim: text).font(.system(size: large ? 17.5 : 16, weight: large ? .medium : .regular))
                    .foregroundStyle(on || outline ? S3Color.gold2 : S3Color.ink).lineLimit(1)
            }
            .padding(.leading, art != nil ? 9 : 18).padding(.trailing, large ? 20 : 18).padding(.vertical, 8)
            .frame(minHeight: large ? 56 : 48)
            .background(Capsule().fill(outline ? Color.clear : (on ? S3Color.gold.opacity(0.2) : Color(red: 0.114, green: 0.114, blue: 0.125))))
            .overlay(Capsule().strokeBorder(on ? S3Color.gold.opacity(0.9) : (outline ? S3Color.gold.opacity(0.45) : S3Color.edge), lineWidth: 1.5))
            .s3PickBurst(on: on, enabled: burst)
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

/// One cell of an even answer grid (the feel question): the brass object, then words that shrink a little
/// or wrap to two short lines on a narrow phone. Ports Android `S3GridChip` (UnrotSetup3Questions.kt).
struct S3GridChip: View {
    let text: String
    let on: Bool
    var art: String? = nil
    var outline = false
    let action: () -> Void

    var body: some View {
        Button { S3Haptic.tick(); action() } label: {
            HStack(spacing: 8) {
                if let art {
                    Image(art).resizable().scaledToFit().frame(width: 36, height: 36).accessibilityHidden(true)
                } else {
                    Text(verbatim: "+").font(.system(size: 20)).foregroundStyle(S3Color.gold2).accessibilityHidden(true)
                }
                Text(verbatim: text.replacingOccurrences(of: "＋ ", with: "").replacingOccurrences(of: "+ ", with: ""))
                    .font(.system(size: 16.5, weight: .medium))
                    .foregroundStyle(on || outline ? S3Color.gold2 : S3Color.ink)
                    .lineLimit(2).minimumScaleFactor(0.85)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.leading, art != nil ? 8 : 18).padding(.trailing, 12)
            .frame(maxWidth: .infinity).frame(height: 58)
            .background(Capsule().fill(outline ? Color.clear : (on ? S3Color.gold.opacity(0.2) : Color(red: 0.114, green: 0.114, blue: 0.125))))
            .overlay(Capsule().strokeBorder(on ? S3Color.gold.opacity(0.9) : (outline ? S3Color.gold.opacity(0.45) : S3Color.edge), lineWidth: 1.5))
            .s3PickBurst(on: on, enabled: !outline)
            .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: text))
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

/// A text field on stone: a small label, large serif words, a gold caret.
struct S3Field<Trailing: View>: View {
    @Binding var text: String
    var label = ""
    var placeholder = ""
    var max = 24
    /// Capitalise each word (names) instead of sentences.
    var words = true
    var onDone: () -> Void = {}
    /// Opens the keyboard as the page arrives (owner, 11 Dec: the name page asks for words at once).
    var autoFocus = false
    @ViewBuilder var trailing: Trailing
    @FocusState private var focused: Bool

    var body: some View {
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                if !label.isEmpty { S3Label(label, color: S3Color.ink3).accessibilityHidden(true) }
                TextField(text: $text, prompt: Text(verbatim: placeholder).foregroundColor(S3Color.ink3)) {
                    Text(verbatim: label.isEmpty ? placeholder : label)
                }
                .font(.s3Display(23, weight: .regular))
                .foregroundStyle(S3Color.ink)
                .tint(S3Color.gold)
                .textInputAutocapitalization(words ? .words : .sentences)
                .submitLabel(.done)
                .focused($focused)
                .onSubmit(onDone)
                .onChange(of: text) { value in
                    let clean = value.replacingOccurrences(of: "\n", with: "")
                    if clean.count > max { text = String(clean.prefix(max)) } else if clean != value { text = clean }
                }
            }
            trailing
        }
        .padding(.leading, 18).padding(.trailing, 10).padding(.vertical, 11)
        .s3Lit()
        .task {
            // After the page's slide-in, so the keyboard does not fight the transition.
            guard autoFocus else { return }
            try? await Task.sleep(nanoseconds: 350_000_000)
            focused = true
        }
    }
}

extension S3Field where Trailing == EmptyView {
    init(text: Binding<String>, label: String = "", placeholder: String = "", max: Int = 24, words: Bool = true,
         autoFocus: Bool = false, onDone: @escaping () -> Void = {}) {
        self.init(text: text, label: label, placeholder: placeholder, max: max, words: words, onDone: onDone, autoFocus: autoFocus) { EmptyView() }
    }
}

/// The small card that shows the pause line as the person builds it.
struct S3PauseCard: View {
    let line: String
    let live: Bool

    var body: some View {
        HStack(spacing: 12) {
            Image("obj_pause").resizable().scaledToFit().frame(width: 40, height: 40).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                S3Label(S3T.pauseCard)
                Text(verbatim: line).font(.s3Display(17, weight: .regular)).foregroundStyle(live ? S3Color.ink : S3Color.ink2)
                    .fixedSize(horizontal: false, vertical: true)
                    .id(line).transition(.opacity)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .background {
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(LinearGradient(colors: [Color(red: 0.114, green: 0.102, blue: 0.078), Color(red: 0.078, green: 0.071, blue: 0.063)],
                                     startPoint: .top, endPoint: .bottom))
        }
        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(S3Color.gold.opacity(0.25), lineWidth: 1) }
        .accessibilityElement(children: .combine)
    }
}

/// A gold switch, drawn: stone when off, gold with a dark knob when on. Only the picture: the row is the button.
struct S3Toggle: View {
    let on: Bool
    init(on: Bool) { self.on = on }
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack(alignment: on ? .trailing : .leading) {
            Capsule().fill(on ? S3Color.gold : Color(red: 0.165, green: 0.165, blue: 0.180))
            Circle().fill(on ? S3Color.goldInk : Color(red: 0.557, green: 0.557, blue: 0.576))
                .frame(width: 23, height: 23).padding(.horizontal, 3.5)
        }
        .frame(width: 50, height: 30)
        .animation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.7), value: on)
        .accessibilityHidden(true)
    }
}

/// The setup's scrubber, as Android's: a thin stone track, the part behind the value in gold, and a
/// 3 × 22-point gold tick as the thumb, inside a 44-point touch strip. Drag it or tap anywhere on it;
/// with `step` the value snaps to steps. VoiceOver hears `label` and `valueText`, and swipes up or
/// down by one step (`step`, or a tenth of the range).
struct S3Scrubber: View {
    @Binding var value: Double
    let range: ClosedRange<Double>
    var step: Double? = nil
    let label: String
    let valueText: String

    init(value: Binding<Double>, in range: ClosedRange<Double>, step: Double? = nil, label: String, valueText: String) {
        _value = value; self.range = range; self.step = step; self.label = label; self.valueText = valueText
    }

    private var span: Double { max(0.000_001, range.upperBound - range.lowerBound) }

    private func clean(_ raw: Double) -> Double {
        var v = min(range.upperBound, max(range.lowerBound, raw))
        if let step, step > 0 {
            v = range.lowerBound + ((v - range.lowerBound) / step).rounded() * step
            v = min(range.upperBound, max(range.lowerBound, v))
        }
        return v
    }

    private func set(_ raw: Double) {
        let v = clean(raw)
        if v != value { value = v }
    }

    var body: some View {
        GeometryReader { g in
            let thumb: CGFloat = 3
            let usable = max(1, g.size.width - thumb)
            let f = CGFloat((min(range.upperBound, max(range.lowerBound, value)) - range.lowerBound) / span)
            let x = usable * f
            ZStack(alignment: .leading) {
                Capsule().fill(Color(red: 0.165, green: 0.153, blue: 0.133)).frame(height: 4)
                Capsule().fill(S3Color.gold).frame(width: x + thumb / 2, height: 4)
                RoundedRectangle(cornerRadius: 1.5, style: .continuous).fill(S3Color.gold2)
                    .frame(width: thumb, height: 22)
                    .shadow(color: S3Color.gold.opacity(0.55), radius: 5)
                    .offset(x: x)
            }
            .frame(width: g.size.width, height: 44)
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0).onChanged { drag in
                let p = Double(min(1, max(0, (drag.location.x - thumb / 2) / usable)))
                set(range.lowerBound + p * span)
            })
        }
        .frame(height: 44)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: label))
        .accessibilityValue(Text(verbatim: valueText))
        .accessibilityAdjustableAction { direction in
            let by = step ?? span / 10
            switch direction {
            case .increment: set(value + by)
            case .decrement: set(value - by)
            @unknown default: break
            }
        }
    }
}

/// A round − or + button, 44 points high so it is easy to hit.
struct S3Step: View {
    let sign: String
    let spoken: String
    let action: () -> Void

    var body: some View {
        Button { S3Haptic.tick(); action() } label: {
            Text(verbatim: sign).font(.system(size: 22)).foregroundStyle(S3Color.gold2)
                .frame(width: 54, height: 44)
                .background(Capsule().fill(Color(red: 0.149, green: 0.149, blue: 0.165)))
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(verbatim: spoken))
    }
}

/// The one strip over every question: "Question 3 of 5" and a dot for each. The guided route asks
/// five since 10 Dec: name, goals, when, sleep, instead (Tried and Feel are debug pages only).
struct S3QuestionCount: View {
    let n: Int
    var of = 5
    init(_ n: Int, of: Int = 5) { self.n = n; self.of = of }
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack {
            S3Label(S3T.questionCount(n, of))
            Spacer()
            HStack(spacing: 5) {
                ForEach(0..<of, id: \.self) { i in
                    let now = i == n - 1
                    Capsule().fill(i < n ? S3Color.gold : Color.white.opacity(0.14))
                        .frame(width: now ? 20 : 7, height: 7)
                        .background {
                            if now {
                                Capsule().fill(S3Color.gold.opacity(0.18)).padding(-4)
                                Capsule().fill(S3Color.gold.opacity(0.28)).padding(-2)
                            }
                        }
                }
            }
            .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: n)
        }
        .padding(.top, 8).padding(.bottom, 12)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: S3T.questionCount(n, of)))
    }
}

// MARK: - Sparks

/// A few sparks of light rising from the middle: the app's one way of saying "that worked".
/// Fires each time `fire` changes to a new non-zero value.
struct S3Sparks: View {
    let fire: Int
    var count = 12
    @State private var start: Date?
    @State private var seeds: [[Double]] = []
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 60, paused: start == nil)) { context in
            Canvas { g, size in
                guard let start else { return }
                let t = min(1, context.date.timeIntervalSince(start) / 2.1)
                let c = CGPoint(x: size.width / 2, y: size.height / 2)
                for s in seeds {
                    let p = min(1, max(0, (t - s[2] * 0.18) / (0.62 + s[2] * 0.2)))
                    guard p > 0, p < 1 else { continue }
                    let ease = 1 - (1 - p) * (1 - p)
                    let a = p < 0.15 ? p / 0.15 : 1 - (p - 0.15) / 0.85
                    let at = CGPoint(x: c.x + s[0] * 46 + s[3] * 90 * ease, y: c.y - (50 + s[1] * 110) * ease)
                    g.fill(Path(ellipseIn: CGRect(x: at.x - 7, y: at.y - 7, width: 14, height: 14)),
                           with: .color(Color(red: 1, green: 0.839, blue: 0.549).opacity(0.45 * a)))
                    g.fill(Path(ellipseIn: CGRect(x: at.x - 2, y: at.y - 2, width: 4, height: 4)),
                           with: .color(Color(red: 1, green: 0.953, blue: 0.812).opacity(a)))
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onChange(of: fire) { value in
            guard value != 0, !reduceMotion else { return }
            seeds = (0..<count).map { _ in [Double.random(in: -0.5...0.5), .random(in: 0...1), .random(in: 0...1), .random(in: -0.5...0.5)] }
            let at = Date()
            start = at
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { if start == at { start = nil } }
        }
    }
}

/// A short burst of eight gold sparks from a view when it turns on (never when it turns off,
/// never on the first showing).
private struct S3PickBurst: ViewModifier {
    let on: Bool
    let enabled: Bool
    @State private var start: Date?
    @State private var seeds: [Double] = (0..<8).map { _ in 18 + Double.random(in: 0...16) }
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .overlay {
                if start != nil {
                    TimelineView(.animation(minimumInterval: 1 / 60)) { context in
                        Canvas { g, size in
                            guard let start else { return }
                            let raw = min(1, context.date.timeIntervalSince(start) / 0.65)
                            let p = 1 - pow(1 - raw, 3)
                            let c = CGPoint(x: size.width / 2, y: size.height / 2)
                            let fade = 1 - raw
                            for (i, d) in seeds.enumerated() {
                                let ang = Double(i) / 8 * 2 * .pi
                                let at = CGPoint(x: c.x + cos(ang) * d * p, y: c.y + sin(ang) * d * p)
                                g.fill(Path(ellipseIn: CGRect(x: at.x - 5, y: at.y - 5, width: 10, height: 10)), with: .color(S3Color.gold.opacity(0.45 * fade)))
                                g.fill(Path(ellipseIn: CGRect(x: at.x - 2.5, y: at.y - 2.5, width: 5, height: 5)),
                                       with: .color(Color(red: 1, green: 0.914, blue: 0.690).opacity(fade)))
                            }
                        }
                    }
                    .frame(width: 80, height: 80)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                }
            }
            .onChange(of: on) { value in
                guard value, enabled, !reduceMotion else { return }
                let at = Date()
                start = at
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { if start == at { start = nil } }
            }
    }
}

extension View {
    /// Eight gold sparks burst from the middle of this view when `on` turns true.
    func s3PickBurst(on: Bool, enabled: Bool = true) -> some View {
        modifier(S3PickBurst(on: on, enabled: enabled))
    }
}

// MARK: - The reply line

/// The small pill above the buttons: one line for 1.6 seconds each time `nonce` changes.
/// One at a time: a new pick replaces the line. VoiceOver hears it once.
struct S3ReplyPill: View {
    let text: String
    let nonce: Int
    @State private var shown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Text(verbatim: text).font(.s3Display(15, weight: .regular)).foregroundStyle(S3Color.gold2).lineLimit(1)
            .padding(.horizontal, 16).padding(.vertical, 9)
            .background(Capsule().fill(Color(red: 0.110, green: 0.094, blue: 0.063).opacity(0.92)))
            .overlay(Capsule().strokeBorder(S3Color.gold.opacity(0.35), lineWidth: 1))
            .opacity(shown ? 1 : 0)
            .offset(y: shown || reduceMotion ? 0 : 12)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: shown)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .task(id: nonce) {
                guard nonce > 0 else { return }
                shown = true
                UIAccessibility.post(notification: .announcement, argument: text)
                try? await Task.sleep(nanoseconds: 1_600_000_000)
                if !Task.isCancelled { shown = false }
            }
    }
}

// MARK: - Where a page puts its free height

private struct S3AirKey: LayoutValueKey {
    static let defaultValue: CGFloat = 0
}

/// Free height above the body: with `S3AirBelow`, the free height is shared about 1 : 2.6, so a
/// short page sits in the upper middle of a tall phone instead of hanging at the top.
/// Works only as a direct child of `S3Page`.
struct S3AirAbove: View {
    var body: some View { Color.clear.frame(height: 0).layoutValue(key: S3AirKey.self, value: 0.28).accessibilityHidden(true) }
}

/// Free height below the body (see `S3AirAbove`).
struct S3AirBelow: View {
    var body: some View { Color.clear.frame(height: 0).layoutValue(key: S3AirKey.self, value: 0.72).accessibilityHidden(true) }
}

/// A column at least `minHeight` tall: its `S3AirAbove`/`S3AirBelow` children share whatever
/// height the others leave free. With none of them, the content sits at the top.
struct S3PageLayout: Layout {
    var minHeight: CGFloat
    var spacing: CGFloat = 0

    private func measure(_ width: CGFloat, _ subviews: Subviews) -> (heights: [CGFloat], content: CGFloat, weights: CGFloat) {
        var heights: [CGFloat] = []
        var content: CGFloat = 0
        var weights: CGFloat = 0
        var solid = 0
        for view in subviews {
            let w = view[S3AirKey.self]
            if w > 0 { heights.append(0); weights += w; continue }
            let h = view.sizeThatFits(ProposedViewSize(width: width, height: nil)).height
            heights.append(h)
            content += h
            solid += 1
        }
        content += spacing * CGFloat(max(0, solid - 1))
        return (heights, content, weights)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? UIScreen.main.bounds.width
        let m = measure(width, subviews)
        return CGSize(width: width, height: max(minHeight, m.content))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let m = measure(bounds.width, subviews)
        let free = max(0, bounds.height - m.content)
        var y = bounds.minY
        var placedSolid = false
        for (i, view) in subviews.enumerated() {
            let w = view[S3AirKey.self]
            if w > 0 {
                y += m.weights > 0 ? free * w / m.weights : 0
                view.place(at: CGPoint(x: bounds.minX, y: y), proposal: ProposedViewSize(width: bounds.width, height: 0))
                continue
            }
            if placedSolid { y += spacing }
            view.place(at: CGPoint(x: bounds.minX, y: y), proposal: ProposedViewSize(width: bounds.width, height: m.heights[i]))
            y += m.heights[i]
            placedSolid = true
        }
    }
}

private struct S3PageBottom: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = nextValue() }
}

/// The page every setup step is drawn in: at least as tall as the screen (so `S3AirAbove` and
/// `S3AirBelow` can place the body), scrolling when the content is taller, with the bottom edge
/// fading while more is below. Side padding 22 points, as Android's fitted pages.
struct S3Page<Content: View>: View {
    var spacing: CGFloat = 0
    @ViewBuilder var content: Content
    @State private var more = false

    init(spacing: CGFloat = 0, @ViewBuilder content: () -> Content) {
        self.spacing = spacing
        self.content = content()
    }

    var body: some View {
        GeometryReader { outer in
            ScrollView(.vertical, showsIndicators: false) {
                S3PageLayout(minHeight: max(0, outer.size.height - 14), spacing: spacing) { content }
                    .padding(.horizontal, 22)
                    .padding(.top, 8).padding(.bottom, 6)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity)
                    .background {
                        GeometryReader { g in
                            Color.clear.preference(key: S3PageBottom.self, value: g.frame(in: .named("s3page")).maxY)
                        }
                    }
            }
            .coordinateSpace(name: "s3page")
            .scrollDismissesKeyboard(.interactively)
            .onPreferenceChange(S3PageBottom.self) { bottom in
                let next = bottom > outer.size.height + 4
                if next != more { more = next }
            }
            .overlay(alignment: .bottom) {
                LinearGradient(colors: [.clear, Color(red: 0.027, green: 0.027, blue: 0.027).opacity(0.86)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 34)
                    .opacity(more ? 1 : 0)
                    .animation(.easeOut(duration: 0.25), value: more)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }
        }
    }
}

// MARK: - Buttons

/// The main button of the setup with plain-string words: the gold pill with the slow sheen
/// (`USetupCta`'s look). Disabled it turns to stone.
struct S3Cta: View {
    let title: String
    var enabled = true
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    init(_ title: String, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title; self.enabled = enabled; self.action = action
    }

    var body: some View {
        Button(action: action) {
            Text(verbatim: title).font(.headline.weight(.semibold))
                .multilineTextAlignment(.center).lineLimit(2)
                .foregroundStyle(enabled ? UPalette.onGold : S3Color.ink3)
                .padding(.horizontal, 22).padding(.vertical, 14)
                .frame(maxWidth: .infinity, minHeight: 58)
                .background {
                    if enabled {
                        Capsule().fill(LinearGradient(colors: [Color(red: 0.949, green: 0.843, blue: 0.612), Color(red: 0.859, green: 0.706, blue: 0.416)],
                                                      startPoint: .top, endPoint: .bottom))
                    } else {
                        Capsule().fill(S3Color.stone)
                    }
                }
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
                .overlay { Capsule().strokeBorder(Color.white.opacity(enabled ? 0.35 : 0.08), lineWidth: 1).blendMode(.overlay) }
                .shadow(color: UPalette.gold.opacity(enabled ? 0.35 : 0), radius: 16, y: 8)
        }
        .buttonStyle(UPressStyle())
        .disabled(!enabled)
        .simultaneousGesture(TapGesture().onEnded { if enabled { UIImpactFeedbackGenerator(style: .light).impactOccurred() } })
    }
}

/// The quiet second choice under the gold button ("Skip", "Short setup", "Not now").
struct S3TextButton: View {
    let title: String
    let action: () -> Void
    init(_ title: String, action: @escaping () -> Void) { self.title = title; self.action = action }

    var body: some View {
        Button(action: action) {
            Text(verbatim: title).font(.subheadline.weight(.semibold)).foregroundStyle(S3Color.gold2)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(UPressStyle())
    }
}

// MARK: - Setup's serif type

extension Font {
    /// The serif used on setup pages. It follows the person's text size, but only up to about a third
    /// larger: these pages are composed for one screen, and at the app-wide limit (twice the size) the
    /// titles pushed the answers off the page (checked 4 Dec at the largest accessibility size).
    static func s3Display(_ size: CGFloat, weight: Weight = .semibold) -> Font {
        .system(size: min(UIFontMetrics.default.scaledValue(for: size), size * 1.3), weight: weight, design: .serif)
    }
    static func s3Display(_ style: TextStyle, weight: Weight = .semibold) -> Font { .uDisplay(style, weight: weight) }
}
