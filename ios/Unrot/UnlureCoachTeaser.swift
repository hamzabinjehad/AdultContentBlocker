import SwiftUI
import UIKit

/// Lumen, the AI coach, shown as "coming" (design/unlure-premium-screens-2026-12-09). Nothing works
/// behind it yet and nothing is charged: it only tells us whether people want it. All it keeps is
/// on this phone, in UserDefaults: whether they asked to be told, which chips they picked, and how
/// often they opened it. No network, no analytics, nothing the person writes.
enum LumenTeaser {
    static let onListKey = "unlure.lumen.onList"
    static let picksKey = "unlure.lumen.picks"
    static let opensKey = "unlure.lumen.opens"

    static func countOpen() {
        let d = UserDefaults.standard
        d.set(d.integer(forKey: opensKey) + 1, forKey: opensKey)
    }

    static var picks: Set<String> {
        get { Set(UserDefaults.standard.stringArray(forKey: picksKey) ?? []) }
        set { UserDefaults.standard.set(newValue.sorted(), forKey: picksKey) }
    }

    /// The chips: a stable key kept on the phone, and the words shown.
    static let chips: [(key: String, title: String)] = [
        ("nights", lang("Hard nights", de: "Schwere Nächte")),
        ("slip", lang("Why I slip", de: "Warum ich rückfällig werde")),
        ("week", lang("My week", de: "Meine Woche")),
        ("calm", lang("Calm me now", de: "Beruhig mich jetzt")),
    ]
}

/// Every word of the teaser, English and German.
enum LumenText {
    static let name = "Lumen"
    static let cardSub = lang("AI coach · coming to Unlimited", de: "KI-Coach · bald in Unlimited")
    static let coming = lang("Coming", de: "Bald")
    static let onList = lang("On the list", de: "Auf der Liste")
    static let cardLine = lang("It's late, and you said nights are hard. Walk for ten minutes first?",
                               de: "Es ist spät, und du hast gesagt, Nächte sind schwer. Erst zehn Minuten gehen?")
    static let privateLine = lang("Private · never on share cards", de: "Privat · nie auf geteilten Karten")
    static let meet = lang("Meet Lumen", de: "Lerne Lumen kennen")
    static let sheetSub = lang("Coming to Unlure Unlimited", de: "Bald in Unlure Unlimited")
    static let example = lang("Example", de: "Beispiel")
    static let helpFirst = lang("What should it help with first?", de: "Wobei soll er zuerst helfen?")
    static let notify = lang("Notify me", de: "Sag mir Bescheid")
    static let listed = lang("You're on the list", de: "Du stehst auf der Liste")
    static let noCharge = lang("Unlimited members get it first.", de: "Unlimited-Mitglieder bekommen ihn zuerst.")
    static let close = lang("Close", de: "Schließen")
    static let cardHint = lang("Opens what Lumen will do", de: "Zeigt, was Lumen tun wird")

    static let chat: [(me: Bool, text: String)] = [
        (true, lang("It's 11 pm and I want to scroll.", de: "Es ist 23 Uhr und ich will scrollen.")),
        (false, lang("That's the hour you named as hardest. Three slow breaths first, then the phone goes in the other room?",
                     de: "Das ist die Stunde, die du als die schwerste genannt hast. Erst drei langsame Atemzüge, dann kommt das Handy ins andere Zimmer?")),
        (true, lang("Ok.", de: "Ok.")),
        (false, lang("Good. I'll check in with you tomorrow morning.", de: "Gut. Ich melde mich morgen früh bei dir.")),
    ]

    static let promises: [(art: String, title: String, sub: String)] = [
        ("obj_moon", lang("Knows your hard hours", de: "Kennt deine schweren Stunden"),
         lang("From your own rules and notes", de: "Aus deinen eigenen Regeln und Notizen")),
        ("obj_lock", lang("Private by design", de: "Von Grund auf privat"),
         lang("Never sold, never on share cards", de: "Nie verkauft, nie auf geteilten Karten")),
        ("obj_target", lang("Plans with you", de: "Plant mit dir"),
         lang("One small step each day", de: "Jeden Tag ein kleiner Schritt")),
    ]
}

private enum LumenColor {
    /// The bubble: a step lighter than the card.
    static let bubble = Color(red: 0.133, green: 0.118, blue: 0.090)       // #221e17
    static let bubbleInk = Color(red: 0.914, green: 0.882, blue: 0.824)    // #e9e1d2
    static let well = Color(red: 0.063, green: 0.055, blue: 0.047)         // #100e0c
    static let sheet = Color(red: 0.090, green: 0.075, blue: 0.051)
}

/// A chat bubble with one small corner: bottom-left for the coach, bottom-right for the person.
struct LumenBubbleShape: Shape {
    var radius: CGFloat = 18
    var small: CGFloat = 6
    var mine = false

    func path(in rect: CGRect) -> Path {
        let r = min(radius, rect.height / 2, rect.width / 2)
        let s = min(small, r)
        let bl = mine ? r : s, br = mine ? s : r
        var p = Path()
        p.move(to: CGPoint(x: rect.minX + r, y: rect.minY))
        p.addLine(to: CGPoint(x: rect.maxX - r, y: rect.minY))
        p.addArc(center: CGPoint(x: rect.maxX - r, y: rect.minY + r), radius: r, startAngle: .degrees(-90), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - br))
        p.addArc(center: CGPoint(x: rect.maxX - br, y: rect.maxY - br), radius: br, startAngle: .degrees(0), endAngle: .degrees(90), clockwise: false)
        p.addLine(to: CGPoint(x: rect.minX + bl, y: rect.maxY))
        p.addArc(center: CGPoint(x: rect.minX + bl, y: rect.maxY - bl), radius: bl, startAngle: .degrees(90), endAngle: .degrees(180), clockwise: false)
        p.addLine(to: CGPoint(x: rect.minX, y: rect.minY + r))
        p.addArc(center: CGPoint(x: rect.minX + r, y: rect.minY + r), radius: r, startAngle: .degrees(180), endAngle: .degrees(270), clockwise: false)
        p.closeSubpath()
        return p
    }
}

/// Lumen's face: the brass speech object on a dark brass disc, with a faint gold ring.
struct LumenAvatar: View {
    var size: CGFloat = 44
    var body: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(red: 0.180, green: 0.153, blue: 0.106), Color(red: 0.082, green: 0.071, blue: 0.055)],
                                         center: UnitPoint(x: 0.35, y: 0.3), startRadius: 0, endRadius: size * 0.7))
            Circle().strokeBorder(UPalette.gold.opacity(0.45), lineWidth: 1)
            Image("obj_chat").resizable().scaledToFit().frame(width: size * 0.64, height: size * 0.64)
                .shadow(color: .black.opacity(0.5), radius: 1.5, y: 2)
        }
        .frame(width: size, height: size)
        .background { Circle().stroke(UPalette.gold.opacity(0.06), lineWidth: 8).padding(-4) }
        .accessibilityHidden(true)
    }
}

/// Three dots that rise in turn; still under Reduce Motion.
struct LumenTyping: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { context in
            let time = context.date.timeIntervalSinceReferenceDate
            HStack(spacing: 4) {
                ForEach(0..<3, id: \.self) { i in
                    let phase = reduceMotion ? 0 : dotPhase(time - Double(i) * 0.15)
                    Circle().fill(Color(red: 0.608, green: 0.580, blue: 0.533))
                        .frame(width: 6, height: 6)
                        .opacity(0.3 + 0.7 * phase)
                        .offset(y: -3 * phase)
                }
            }
        }
        .accessibilityHidden(true)
    }

    /// 0 at rest, 1 at the top of the hop: a hop in the first 60% of each 1.2 s beat.
    private func dotPhase(_ t: Double) -> Double {
        let beat = (t.truncatingRemainder(dividingBy: 1.2) + 1.2).truncatingRemainder(dividingBy: 1.2) / 1.2
        guard beat < 0.6 else { return 0 }
        return sin(beat / 0.6 * .pi)
    }
}

/// The card on Today and You: Lumen's name, "Coming", a line it types in, and the privacy promise.
struct LumenCoachCard: View {
    @AppStorage(LumenTeaser.onListKey) private var onList = false
    @State private var open = false
    @State private var said = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.uTones) private var t

    var body: some View {
        Button {
            LumenTeaser.countOpen()
            open = true
        } label: {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 12) {
                    LumenAvatar(size: 44)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(verbatim: LumenText.name).font(.uDisplay(18)).foregroundStyle(t.ink)
                        Text(LumenText.cardSub).font(.footnote).foregroundStyle(t.mut).lineLimit(1).minimumScaleFactor(0.8)
                    }
                    Spacer(minLength: 6)
                    LumenTag(text: onList ? LumenText.onList : LumenText.coming)
                }
                ZStack(alignment: .leading) {
                    LumenTyping().opacity(said ? 0 : 1)
                    Text(LumenText.cardLine)
                        .font(.subheadline).foregroundStyle(LumenColor.bubbleInk)
                        .fixedSize(horizontal: false, vertical: true)
                        .opacity(said ? 1 : 0)
                        .offset(y: said ? 0 : 3)
                }
                .padding(.horizontal, 14).padding(.vertical, 11)
                .frame(maxWidth: .infinity, minHeight: 42, alignment: .leading)
                .background(LumenColor.bubble, in: LumenBubbleShape())
                .overlay { LumenBubbleShape().stroke(Color(red: 1, green: 0.925, blue: 0.784).opacity(0.06), lineWidth: 1) }
                .padding(.top, 12)
                HStack(spacing: 6) {
                    Image("obj_lock").resizable().scaledToFit().frame(width: 18, height: 18).accessibilityHidden(true)
                    Text(LumenText.privateLine).font(.caption).foregroundStyle(t.mut)
                }
                .padding(.top, 10)
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(t.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(t.gold.opacity(0.22), lineWidth: 1) }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "\(LumenText.name), \(LumenText.cardSub). \(onList ? LumenText.onList : LumenText.coming). \(LumenText.cardLine) \(LumenText.privateLine)"))
        .accessibilityHint(Text(LumenText.cardHint))
        .accessibilityAddTraits(.isButton)
        .onAppear {
            guard !said else { return }
            if reduceMotion { said = true; return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.1) {
                withAnimation(.easeOut(duration: 0.5)) { said = true }
            }
        }
        .sheet(isPresented: $open) { LumenSheet() }
    }
}

/// The small gold outline tag: "Coming" or "On the list".
private struct LumenTag: View {
    let text: String
    var body: some View {
        Text(text)
            .font(.system(size: 11, weight: .semibold)).tracking(0.4)
            .foregroundStyle(UPalette.gold).lineLimit(1).fixedSize()
            .padding(.horizontal, 9).padding(.vertical, 4)
            .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.4), lineWidth: 1) }
    }
}

/// "Meet Lumen": an example chat that plays line by line, three promises, what to help with first,
/// and Notify me. Nothing is charged; only the person's own taps are kept, on the phone.
struct LumenSheet: View {
    @AppStorage(LumenTeaser.onListKey) private var onList = false
    @State private var picks = LumenTeaser.picks
    @State private var shown = 0
    @State private var typing = false
    @State private var justListed = false
    @State private var ping = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            LumenColor.sheet.ignoresSafeArea()
            ScrollView {
                VStack(spacing: 0) {
                    HStack {
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark").font(.footnote.weight(.bold)).foregroundStyle(UPalette.ink)
                                .frame(width: 34, height: 34)
                                .background(Color.white.opacity(0.12), in: Circle())
                        }
                        .accessibilityLabel(Text(LumenText.close))
                    }
                    hero
                    chat.padding(.top, 18)
                    promises.padding(.top, 16)
                    Text(LumenText.helpFirst)
                        .font(.footnote.weight(.semibold)).tracking(1.1).textCase(.uppercase).foregroundStyle(UPalette.dim)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .accessibilityAddTraits(.isHeader)
                        .padding(.top, 20).padding(.bottom, 10)
                    chips
                    notifyButton.padding(.top, 18)
                    Text(LumenText.noCharge).font(.caption).foregroundStyle(UPalette.dim)
                        .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                        .padding(.top, 10)
                }
                .padding(.horizontal, 20).padding(.top, 14).padding(.bottom, 28)
            }
            .scrollIndicators(.hidden)
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
        .task { await play() }
    }

    private var hero: some View {
        VStack(spacing: 0) {
            LumenAvatar(size: 76)
                .background {
                    Circle().stroke(UPalette.gold.opacity(0.35), lineWidth: 1).padding(-6)
                        .scaleEffect(ping ? 1.35 : 1).opacity(ping ? 0 : 1)
                }
                .onAppear {
                    guard !reduceMotion else { return }
                    withAnimation(.easeOut(duration: 3.5).repeatForever(autoreverses: false)) { ping = true }
                }
            Text(LumenText.meet).font(.uDisplay(28)).foregroundStyle(UPalette.ink)
                .accessibilityAddTraits(.isHeader)
                .padding(.top, 12).padding(.bottom, 2)
            Text(LumenText.sheetSub).font(.subheadline).foregroundStyle(UPalette.dim)
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: The example chat

    private var chat: some View {
        VStack(spacing: 6) {
            ForEach(0..<shown, id: \.self) { i in
                bubble(LumenText.chat[i].text, mine: LumenText.chat[i].me)
                    .transition(reduceMotion ? .opacity : .opacity.combined(with: .offset(y: 4)))
            }
            if typing {
                LumenTyping()
                    .padding(.horizontal, 14).padding(.vertical, 13)
                    .background(LumenColor.bubble, in: LumenBubbleShape(radius: 16))
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .transition(.opacity)
            }
        }
        .padding(.top, 30).padding(.horizontal, 12).padding(.bottom, 12)
        .frame(maxWidth: .infinity, minHeight: 190, alignment: .top)
        .background(LumenColor.well, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(UPalette.cardLine, lineWidth: 1) }
        .overlay(alignment: .topTrailing) {
            Text(LumenText.example).font(.system(size: 10, weight: .semibold)).tracking(1).textCase(.uppercase)
                .foregroundStyle(UPalette.dim.opacity(0.8))
                .padding(.top, 10).padding(.trailing, 12)
        }
    }

    private func bubble(_ text: String, mine: Bool) -> some View {
        HStack {
            if mine { Spacer(minLength: 40) }
            Text(text)
                .font(.system(size: 14, weight: mine ? .medium : .regular))
                .foregroundStyle(mine ? UPalette.onGold : LumenColor.bubbleInk)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 12).padding(.vertical, 9)
                .background {
                    if mine {
                        LumenBubbleShape(radius: 16, mine: true)
                            .fill(LinearGradient(colors: [Color(red: 0.910, green: 0.796, blue: 0.549), Color(red: 0.812, green: 0.643, blue: 0.361)],
                                                 startPoint: .top, endPoint: .bottom))
                    } else {
                        LumenBubbleShape(radius: 16).fill(LumenColor.bubble)
                    }
                }
            if !mine { Spacer(minLength: 40) }
        }
    }

    /// Message by message; Lumen's lines are typed first. Under Reduce Motion, all at once.
    private func play() async {
        guard shown == 0 else { return }
        if reduceMotion { shown = LumenText.chat.count; return }
        func wait(_ s: Double) async -> Bool {
            try? await Task.sleep(nanoseconds: UInt64(s * 1_000_000_000))
            return !Task.isCancelled
        }
        guard await wait(0.45) else { return }
        for line in LumenText.chat {
            if line.me {
                withAnimation(.easeOut(duration: 0.35)) { shown += 1 }
                guard await wait(0.7) else { return }
            } else {
                withAnimation(.easeOut(duration: 0.2)) { typing = true }
                guard await wait(1.1) else { return }
                withAnimation(.easeOut(duration: 0.35)) { typing = false; shown += 1 }
                guard await wait(0.9) else { return }
            }
        }
    }

    // MARK: Promises, chips, Notify me

    private var promises: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(LumenText.promises.indices, id: \.self) { i in
                let p = LumenText.promises[i]
                HStack(spacing: 12) {
                    Image(p.art).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(p.title).font(.system(size: 15, weight: .medium)).foregroundStyle(UPalette.ink)
                        Text(p.sub).font(.caption).foregroundStyle(UPalette.dim)
                    }
                    Spacer(minLength: 0)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    private var chips: some View {
        FocusFlow(spacing: 6) {
            ForEach(LumenTeaser.chips.indices, id: \.self) { i in
                let chip = LumenTeaser.chips[i]
                let on = picks.contains(chip.key)
                Button {
                    if on { picks.remove(chip.key) } else { picks.insert(chip.key) }
                    LumenTeaser.picks = picks
                    UISelectionFeedbackGenerator().selectionChanged()
                } label: {
                    Text(chip.title).font(.system(size: 13, weight: .medium))
                        .foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                        .padding(.horizontal, 12).frame(minHeight: 34)
                        .background(on ? UPalette.gold.opacity(0.1) : Color.white.opacity(0.05), in: Capsule())
                        .overlay { Capsule().strokeBorder(on ? UPalette.gold : UPalette.cardLine, lineWidth: 1) }
                        .contentShape(Capsule())
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var notifyButton: some View {
        Button {
            if onList && !justListed { dismiss(); return }
            guard !justListed else { return }
            justListed = true
            onList = true
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { dismiss() }
        } label: {
            Text(onList ? LumenText.listed : LumenText.notify)
                .font(.headline.weight(.heavy)).foregroundStyle(UPalette.onGold)
                .frame(maxWidth: .infinity, minHeight: 50)
                .background(UPalette.goldFill, in: Capsule())
                .shadow(color: UPalette.gold.opacity(0.4), radius: 12, y: 5)
                .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
    }
}
