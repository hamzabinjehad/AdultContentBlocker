import SwiftUI

/*
 * Idea 5: the note to future you (setup's note, kept as UnrotStore.Answers.reason) as a physical
 * object: the painted brass-and-leather notebook (obj_notebook), drawn larger, with a brass plate
 * engraved with the first name and the date it was written; it opens to the note in italic gold
 * serif. Shown at the end of setup's note page once saved, in Help now, on Unlure's closed page and
 * from You.
 *
 * Idea 6: the first time each day a hard moment shows the note (Help now, the closed page, the
 * pause), it plays full screen first: a dark page with slow soft lights, the note word by word,
 * "— you, 3 Dec", and one button, "I remember". A tap shows the whole note at once. After that,
 * that day, the note shows the quiet way. No note, nothing plays (UnrotStore.noteReplayDue).
 */

// MARK: - The notebook

struct CPNotebook: View {
    let name: String
    /// When the note was written; nil reads "— you, earlier".
    let date: Date?
    let text: String
    var startOpen = false
    /// Opens by itself a moment after it appears (the setup's note, just saved).
    var autoOpen = false
    var width: CGFloat = 290
    @State private var open = false
    @State private var float = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var dateText: String? { date.map { S3Date.short($0) } }
    /// "SAM · 10 NOV", or whichever half is known.
    private var plateText: String {
        [name.isEmpty ? nil : name, dateText].compactMap { $0 }.joined(separator: " · ").uppercased()
    }
    private var coverSide: CGFloat { min(190, width * 0.68) }
    private var height: CGFloat { max(coverSide + 80, width * 0.86) }

    var body: some View {
        ZStack {
            if open {
                VStack(spacing: 10) {
                    page.frame(width: width, height: height - 54)
                    Button(action: toggle) {
                        Text(verbatim: CPT.notebookClose)
                            .font(.footnote.weight(.bold)).foregroundStyle(S3Color.gold2)
                            .padding(.horizontal, 22).frame(minHeight: 44)
                            .overlay { Capsule().strokeBorder(S3Color.gold.opacity(0.5), lineWidth: 1) }
                            .contentShape(Capsule())
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityLabel(Text(verbatim: CPT.notebookCloseSpoken))
                }
                .transition(reduceMotion ? .opacity : .opacity.combined(with: .scale(scale: 0.94)))
                .accessibilityElement(children: .contain)
            } else {
                Button(action: toggle) {
                    VStack(spacing: 8) {
                        cover
                        Text(verbatim: CPT.notebookTapToOpen)
                            .font(.footnote.weight(.semibold)).foregroundStyle(S3Color.ink3)
                            .frame(minHeight: 30)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(verbatim: CPT.notebookClosedSpoken(plateText)))
                .accessibilityHint(Text(verbatim: CPT.notebookTapToOpen))
                .accessibilityAddTraits(.isButton)
                .transition(reduceMotion ? .opacity : .modifier(active: CPCoverLift(lifted: true), identity: CPCoverLift(lifted: false)))
            }
        }
        .frame(width: width, height: height)
        .frame(maxWidth: .infinity)
        .onAppear {
            open = startOpen
            if !reduceMotion {
                withAnimation(.easeInOut(duration: 3.2).repeatForever(autoreverses: true)) { float = true }
            }
            guard autoOpen, !startOpen else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.1) {
                guard !open else { return }
                withAnimation(reduceMotion ? .easeInOut(duration: 0.25) : .easeInOut(duration: 0.85)) { open = true }
            }
        }
    }

    private func toggle() {
        UIImpactFeedbackGenerator(style: .soft).impactOccurred()
        withAnimation(reduceMotion ? .easeInOut(duration: 0.25) : .easeInOut(duration: 0.85)) { open.toggle() }
    }

    /// The painted notebook, whole and large, on a soft round glow, with its engraved brass plate.
    private var cover: some View {
        let side = coverSide
        return ZStack {
            Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.30), S3Color.gold.opacity(0.08), .clear],
                                         center: .center, startRadius: 0, endRadius: side * 0.62))
                .frame(width: side * 1.3, height: side * 1.3)
            ZStack {
                Image("obj_notebook").resizable().scaledToFit().frame(width: side, height: side)
                    .shadow(color: .black.opacity(0.6), radius: 12, y: 10)
                if !plateText.isEmpty {
                    plate(side: side)
                        // On the leather, above the clasp.
                        .offset(x: -side * 0.1, y: -side * 0.2)
                }
            }
            .offset(y: float ? -4 : 3)
        }
        .frame(height: side * 1.1)
    }

    /// A small brass plate, as the kit's plaques: the name and the date cut into it.
    private func plate(side: CGFloat) -> some View {
        Text(verbatim: plateText)
            .font(.system(size: max(9, side * 0.055), weight: .semibold, design: .serif)).tracking(1.1)
            .lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(S3Color.brassInk)
            // Engraved: a light edge under each letter, as cut into metal.
            .shadow(color: Color.white.opacity(0.5), radius: 0, x: 0, y: 0.8)
            .padding(.horizontal, side * 0.05).padding(.vertical, side * 0.025)
            .frame(maxWidth: side * 0.5)
            .background {
                RoundedRectangle(cornerRadius: 4, style: .continuous)
                    .fill(LinearGradient(colors: [Color(red: 0.949, green: 0.843, blue: 0.612), Color(red: 0.788, green: 0.635, blue: 0.341),
                                                  Color(red: 0.663, green: 0.518, blue: 0.235)], startPoint: .top, endPoint: .bottom))
                    .overlay(alignment: .top) {
                        LinearGradient(colors: [.white.opacity(0.5), .clear], startPoint: .top, endPoint: .bottom).frame(height: 1.5)
                            .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
                    }
                    .overlay {
                        HStack {
                            Circle().fill(S3Color.brassInk.opacity(0.55)).frame(width: 2.6, height: 2.6)
                            Spacer()
                            Circle().fill(S3Color.brassInk.opacity(0.55)).frame(width: 2.6, height: 2.6)
                        }
                        .padding(.horizontal, 3.5)
                    }
                    .shadow(color: .black.opacity(0.55), radius: 2, y: 2)
            }
    }

    /// The open notebook: a leather edge, a dark page, the name and date, the note in italic gold.
    private var page: some View {
        let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)
        return VStack(alignment: .leading, spacing: 14) {
            if !plateText.isEmpty {
                Text(verbatim: plateText).font(.system(size: 11, weight: .semibold)).tracking(1.5).foregroundStyle(S3Color.gold)
            }
            Rectangle().fill(S3Color.gold.opacity(0.35)).frame(height: 1)
            Text(verbatim: S3T.quote(text))
                .font(.s3Display(22, weight: .regular)).italic()
                .foregroundStyle(S3Color.gold2)
                .lineSpacing(4)
                .minimumScaleFactor(0.6)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            Text(verbatim: dateText.map(CPT.notebookFrom) ?? CPT.notebookFromEarlier)
                .font(.footnote).foregroundStyle(S3Color.ink3)
        }
        .padding(.horizontal, 22).padding(.vertical, 20)
        .background {
            shape.fill(LinearGradient(colors: [Color(red: 0.137, green: 0.122, blue: 0.098), Color(red: 0.075, green: 0.067, blue: 0.055)],
                                      startPoint: .top, endPoint: .bottom))
        }
        .overlay {
            // The fold of the spine on the left.
            HStack(spacing: 0) {
                LinearGradient(colors: [Color.black.opacity(0.55), .clear], startPoint: .leading, endPoint: .trailing).frame(width: 18)
                Spacer()
            }
            .clipShape(shape)
            .allowsHitTesting(false)
        }
        .overlay { shape.strokeBorder(Color(red: 0.31, green: 0.27, blue: 0.21), lineWidth: 3) }
        .overlay { shape.inset(by: 5).strokeBorder(S3Color.gold.opacity(0.18), lineWidth: 1) }
        .shadow(color: .black.opacity(0.6), radius: 14, y: 10)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: CPT.notebookSpoken(name, text)))
    }
}

/// The cover lifting away: it turns open on its spine, grows a little and fades.
private struct CPCoverLift: ViewModifier {
    let lifted: Bool
    func body(content: Content) -> some View {
        content
            .rotation3DEffect(.degrees(lifted ? -75 : 0), axis: (x: 0, y: 1, z: 0), anchor: .leading, perspective: 0.5)
            .scaleEffect(lifted ? 1.06 : 1)
            .opacity(lifted ? 0 : 1)
    }
}

/// The notebook on its own, as You opens it.
struct CPNotebookSheet: View {
    @ObservedObject var store: UnrotStore
    var startOpen = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            Color(red: 0.090, green: 0.075, blue: 0.051).ignoresSafeArea()
            CPSoftLights(still: true).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 18) {
                    HStack {
                        Text(verbatim: CPT.noteSheetTitle).font(.uDisplay(24)).foregroundStyle(UPalette.ink)
                            .accessibilityAddTraits(.isHeader)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark").font(.footnote.weight(.bold)).foregroundStyle(UPalette.ink)
                                .frame(width: 34, height: 34).background(Color.white.opacity(0.12), in: Circle())
                                .frame(width: 44, height: 44)
                        }
                        .accessibilityLabel(Text(verbatim: CPT.sessionClose))
                    }
                    if let note = store.futureNote {
                        CPNotebook(name: store.answers.name, date: store.noteWrittenAt, text: note,
                                   startOpen: startOpen, width: 300)
                            .padding(.top, 20)
                    }
                }
                .padding(20)
            }
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
    }
}

// MARK: - The replay

/// The note, word by word, full screen, with "I remember".
struct CPNoteReplay: View {
    let text: String
    let date: Date?
    let onDone: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var start = Date()
    @State private var all = false

    static let perWord: TimeInterval = 0.35
    static let fade: TimeInterval = 0.6

    private var words: [String] { text.split(whereSeparator: \.isWhitespace).map(String.init) }
    private var end: TimeInterval { Double(words.count) * Self.perWord + Self.fade }
    private var from: String { date.map { CPT.notebookFrom(S3Date.short($0)) } ?? CPT.notebookFromEarlier }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            CPSoftLights(still: reduceMotion).ignoresSafeArea()
            TimelineView(.animation(minimumInterval: 1 / 30, paused: all)) { context in
                let t = all ? end + 1 : context.date.timeIntervalSince(start)
                VStack(spacing: 0) {
                    Spacer(minLength: 40)
                    Image("obj_notebook").resizable().scaledToFit().frame(width: 64, height: 64)
                        .opacity(0.9).accessibilityHidden(true)
                        .padding(.bottom, 26)
                    unfolding(t)
                        .font(.s3Display(30, weight: .regular)).italic()
                        .lineSpacing(6)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 30)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(Text(verbatim: text))
                    Text(verbatim: from).font(.subheadline).foregroundStyle(S3Color.ink3)
                        .padding(.top, 22)
                        .opacity(min(1, max(0, (t - end + 0.2) / 0.8)))
                    Spacer(minLength: 40)
                    CPGoldButton(text: CPT.replayRemember, action: onDone)
                        .opacity(t >= end ? 1 : 0.55)
                        .padding(.horizontal, 24).padding(.bottom, 20)
                        .frame(maxWidth: 520)
                }
                .onChange(of: t >= end + 0.8) { over in if over { all = true } }
            }
        }
        .contentShape(Rectangle())
        .onTapGesture { all = true }
        .accessibilityAction(named: Text(verbatim: CPT.replayShowAll)) { all = true }
        .preferredColorScheme(.dark)
        .statusBarHidden()
        .onAppear {
            start = Date()
            all = reduceMotion || UIAccessibility.isVoiceOverRunning
        }
    }

    /// The note so far: each word fades up in turn.
    private func unfolding(_ t: TimeInterval) -> Text {
        var out = Text(verbatim: "")
        for (i, word) in words.enumerated() {
            let a = min(1, max(0, (t - Double(i) * Self.perWord) / Self.fade))
            out = out + Text(verbatim: (i == 0 ? "" : " ") + word).foregroundColor(S3Color.gold2.opacity(a))
        }
        return out
    }
}

/// Plays the note full screen over a hard-moment screen, the first time one shows today.
struct CPNoteReplayGate<Content: View>: View {
    @ObservedObject var store: UnrotStore
    @ViewBuilder var content: Content
    @State private var playing = false

    var body: some View {
        ZStack {
            content
            if playing, let note = store.futureNote {
                CPNoteReplay(text: note, date: store.noteWrittenAt) {
                    withAnimation(.easeOut(duration: 0.4)) { playing = false }
                }
                .transition(.opacity)
                .zIndex(1)
            }
        }
        .onAppear {
            guard store.noteReplayDue() else { return }
            store.markNoteReplayed()
            playing = true
        }
    }
}
