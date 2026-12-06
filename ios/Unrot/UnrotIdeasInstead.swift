import SwiftUI

/*
 * Idea 4: the person's "instead" picks (setup's question 7, UnrotStore.Answers.instead and
 * insteadOwn), shown where an urge is handled (Help now, and Unlure's closed page) as small cards
 * with a Start button. Start opens a calm full-screen page for that one thing: a chosen length
 * (5, 10 or 20 minutes), a quiet countdown, Done, and a short acknowledgement. The only thing kept
 * is how many times each was finished with Done (UnrotStore.insteadDone), and only that is shown.
 * "See friends" and "Call family" can open Messages (the sms: link, no permission); nothing else
 * is handed off. Apple's shield cannot show any of this.
 */

/// One "instead" the person chose: one of setup's eight, or their own words.
struct CPInsteadPick: Identifiable, Equatable {
    let key: String
    let title: String
    let art: String
    /// Setup's sentence for it ("read 10 pages"), nil for the person's own words.
    let action: String?
    var id: String { key }
    /// Friends and family can be reached in Messages.
    var messages: Bool { key == "friends" || key == "family" }

    /// The person's picks in the order they chose them, then their own entries.
    @MainActor
    static func mine(_ store: UnrotStore) -> [CPInsteadPick] {
        var out: [CPInsteadPick] = []
        for key in store.answers.instead {
            guard let known = S3T.instead.first(where: { $0.key == key }) else { continue }
            out.append(CPInsteadPick(key: key, title: known.title, art: known.art, action: known.action))
        }
        let own = store.answers.insteadOwn.split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
        for words in own where !out.contains(where: { $0.title.lowercased() == words.lowercased() }) {
            out.append(CPInsteadPick(key: "own:" + words.lowercased(), title: CPT.capitalized(words), art: CPT.insteadOwnArt, action: nil))
        }
        return out
    }

    #if DEBUG
    static let debugRead = CPInsteadPick(key: "read", title: "Read", art: "obj_book", action: "read 10 pages")
    #endif
}

/// The cards: two to a row, each with its brass object and Start.
struct CPInsteadRow: View {
    let picks: [CPInsteadPick]
    /// One short sideways row of small cards (Help now), instead of the two-column grid.
    var compact = false
    let onStart: (CPInsteadPick) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: compact ? 8 : 10) {
            Text(verbatim: CPT.insteadHeader.uppercased()).font(.caption2.weight(.bold)).tracking(1.2)
                .foregroundStyle(UPalette.dim).accessibilityAddTraits(.isHeader)
            if compact {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) { ForEach(picks) { pick in small(pick) } }
                }
            } else {
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                    ForEach(picks) { pick in card(pick) }
                }
            }
        }
    }

    /// A small card: the brass object, the words, and Start.
    private func small(_ pick: CPInsteadPick) -> some View {
        Button {
            UISelectionFeedbackGenerator().selectionChanged()
            onStart(pick)
        } label: {
            HStack(spacing: 10) {
                Image(pick.art).resizable().scaledToFit().frame(width: 34, height: 34)
                    .shadow(color: .black.opacity(0.5), radius: 2, y: 2)
                    .accessibilityHidden(true)
                Text(verbatim: pick.title).font(.uDisplay(16, weight: .regular)).foregroundStyle(UPalette.ink)
                    .lineLimit(1)
                Text(verbatim: CPT.insteadStart).font(.caption.weight(.bold)).foregroundStyle(UPalette.onGold)
                    .padding(.horizontal, 12).frame(minHeight: 28)
                    .background(UPalette.goldFill, in: Capsule())
            }
            .padding(.leading, 10).padding(.trailing, 10)
            .frame(minHeight: 56)
            .s3Lit(radius: 18)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: CPT.insteadStartSpoken(pick.title)))
        .accessibilityAddTraits(.isButton)
    }

    private func card(_ pick: CPInsteadPick) -> some View {
        Button {
            UISelectionFeedbackGenerator().selectionChanged()
            onStart(pick)
        } label: {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top) {
                    Image(pick.art).resizable().scaledToFit().frame(width: 44, height: 44)
                        .shadow(color: .black.opacity(0.5), radius: 2, y: 3)
                        .accessibilityHidden(true)
                    Spacer(minLength: 4)
                }
                Text(verbatim: pick.title).font(.uDisplay(17, weight: .regular)).foregroundStyle(UPalette.ink)
                    .lineLimit(2).minimumScaleFactor(0.85).fixedSize(horizontal: false, vertical: true)
                Text(verbatim: CPT.insteadStart).font(.footnote.weight(.bold)).foregroundStyle(UPalette.onGold)
                    .padding(.horizontal, 16).frame(minHeight: 32)
                    .background(UPalette.goldFill, in: Capsule())
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .s3Lit(radius: 20)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: CPT.insteadStartSpoken(pick.title)))
        .accessibilityAddTraits(.isButton)
    }
}

/// A calm page for one "instead": pick a length, a quiet countdown, Done, a short thanks.
struct CPInsteadSession: View {
    let pick: CPInsteadPick
    @ObservedObject var store: UnrotStore
    let onClose: () -> Void

    private enum Phase: Equatable { case ready, running(Date), done(Int) }
    @State private var phase: Phase = .ready
    @State private var minutes = 10
    @State private var timeUp = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.openURL) private var openURL

    var body: some View {
        ZStack {
            UPalette.base.ignoresSafeArea()
            CPSoftLights(still: reduceMotion).ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Spacer()
                    Button(action: onClose) {
                        Image(systemName: "xmark").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                            .frame(width: 44, height: 44).background(Color.white.opacity(0.10), in: Circle())
                    }
                    .accessibilityLabel(Text(verbatim: CPT.sessionClose))
                }
                .padding(.horizontal, 20).padding(.top, 8)
                ScrollView {
                    VStack(spacing: 18) {
                        switch phase {
                        case .ready: ready
                        case .running(let start): running(start)
                        case .done(let count): done(count)
                        }
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 24)
                    .frame(maxWidth: 520)
                    .frame(maxWidth: .infinity)
                }
                .scrollIndicators(.hidden)
                bottom
                    .padding(.horizontal, 22).padding(.bottom, 16)
                    .frame(maxWidth: 520)
            }
        }
        .preferredColorScheme(.dark)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.35), value: phase)
    }

    private var object: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [UPalette.gold.opacity(0.26), .clear], center: .center, startRadius: 0, endRadius: 90))
                .frame(width: 180, height: 180)
            Image(pick.art).resizable().scaledToFit().frame(width: 96, height: 96)
                .shadow(color: .black.opacity(0.5), radius: 4, y: 5)
        }
        .frame(height: 170)
        .accessibilityHidden(true)
    }

    private var line: String? { pick.action.map { CPT.capitalized($0) + "." } }

    // MARK: Ready

    private var ready: some View {
        VStack(spacing: 16) {
            object
            Text(verbatim: pick.title).font(.uDisplay(34, weight: .regular)).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
            if let line {
                Text(verbatim: line).font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
            }
            HStack(spacing: 8) {
                ForEach(CPT.sessionLengths, id: \.self) { m in
                    let on = minutes == m
                    Button { UISelectionFeedbackGenerator().selectionChanged(); minutes = m } label: {
                        Text(verbatim: CPT.minutes(m)).font(.subheadline.weight(.semibold))
                            .foregroundStyle(on ? UPalette.onGold : UPalette.ink)
                            .frame(maxWidth: .infinity, minHeight: 46)
                            .background { if on { Capsule().fill(UPalette.goldFill) } else { Capsule().fill(Color.white.opacity(0.07)) } }
                            .overlay { Capsule().strokeBorder(on ? Color.clear : UPalette.cardLine) }
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityLabel(Text(verbatim: CPT.minutesSpoken(m)))
                    .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
                }
            }
            .padding(.top, 8)
        }
    }

    // MARK: Running

    private func running(_ start: Date) -> some View {
        let total = Double(minutes * 60)
        return TimelineView(.periodic(from: start, by: 1)) { context in
            let gone = min(total, max(0, context.date.timeIntervalSince(start)))
            let left = Int((total - gone).rounded(.up))
            VStack(spacing: 18) {
                ZStack {
                    Circle().stroke(Color.white.opacity(0.08), lineWidth: 3)
                    Circle().trim(from: 0, to: gone / total)
                        .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Image(pick.art).resizable().scaledToFit().frame(width: 84, height: 84)
                        .shadow(color: .black.opacity(0.5), radius: 4, y: 5)
                }
                .frame(width: 220, height: 220)
                .accessibilityHidden(true)
                Text(verbatim: pick.title).font(.uDisplay(28, weight: .regular)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                if left > 0 {
                    VStack(spacing: 2) {
                        Text(verbatim: UnrotFormat.clock(seconds: Double(left))).font(.uDisplay(44, weight: .light))
                            .monospacedDigit().foregroundStyle(UPalette.goldLight)
                        Text(verbatim: CPT.sessionLeft).font(.footnote).foregroundStyle(UPalette.dim)
                    }
                    .accessibilityElement(children: .combine)
                } else {
                    Text(verbatim: CPT.sessionOver).font(.subheadline).foregroundStyle(UPalette.dim)
                        .multilineTextAlignment(.center)
                }
            }
            .onChange(of: left <= 0) { over in
                if over && !timeUp { timeUp = true; UINotificationFeedbackGenerator().notificationOccurred(.success) }
            }
        }
    }

    // MARK: Done

    private func done(_ count: Int) -> some View {
        VStack(spacing: 14) {
            object
            Text(verbatim: CPT.ackTitle).font(.uDisplay(34, weight: .regular)).foregroundStyle(UPalette.ink)
                .accessibilityAddTraits(.isHeader)
            Text(verbatim: CPT.ackCount(count)).font(.subheadline).foregroundStyle(UPalette.dim)
                .multilineTextAlignment(.center)
        }
    }

    // MARK: Buttons

    @ViewBuilder private var bottom: some View {
        VStack(spacing: 8) {
            switch phase {
            case .ready:
                CPGoldButton(text: CPT.sessionGo) {
                    timeUp = false
                    phase = .running(Date())
                }
            case .running:
                CPGoldButton(text: CPT.sessionDone) {
                    let count = store.finishedInstead(pick.key)
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                    phase = .done(count)
                }
                if pick.messages, let url = URL(string: "sms:") {
                    CPPillButton(text: CPT.sessionMessages) { openURL(url) }
                }
            case .done:
                CPGoldButton(text: CPT.ackBack, action: onClose)
            }
        }
    }
}

/// The gold action, with words from CPT.
struct CPGoldButton: View {
    let text: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(verbatim: text).font(.headline.weight(.heavy)).foregroundStyle(UPalette.onGold)
                .lineLimit(1).minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, minHeight: 54)
                .background(UPalette.goldFill, in: Capsule())
                .shadow(color: UPalette.gold.opacity(0.4), radius: 14, y: 6)
        }
        .buttonStyle(UPressStyle())
    }
}

/// A quiet stone pill for a second action, with words from CPT.
struct CPPillButton: View {
    let text: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(verbatim: text).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                .lineLimit(1).minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(UPalette.toolFill, in: Capsule())
                .overlay { Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 1) }
        }
        .buttonStyle(UPressStyle())
    }
}

/// Slow soft lights over the dark: three round gold glows drifting a little. Still with Reduce Motion.
struct CPSoftLights: View {
    var still = false

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 20, paused: still)) { context in
            let t = still ? 0 : context.date.timeIntervalSinceReferenceDate
            Canvas { gc, size in
                let glows: [(Double, Double, Double, Double)] = [(0.30, 0.22, 0.55, 0.0), (0.72, 0.42, 0.45, 2.1), (0.45, 0.78, 0.6, 4.2)]
                for (x, y, r, phase) in glows {
                    let cx = size.width * (x + 0.04 * sin(t / 9 + phase))
                    let cy = size.height * (y + 0.03 * cos(t / 11 + phase))
                    let radius = max(size.width, size.height) * r * 0.5
                    let alpha = 0.10 + 0.05 * sin(t / 6 + phase)
                    gc.fill(Path(ellipseIn: CGRect(x: cx - radius, y: cy - radius, width: radius * 2, height: radius * 2)),
                            with: .radialGradient(Gradient(colors: [UPalette.gold.opacity(alpha), .clear]),
                                                  center: CGPoint(x: cx, y: cy), startRadius: 0, endRadius: radius))
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
