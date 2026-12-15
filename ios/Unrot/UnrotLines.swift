import SwiftUI
import WidgetKit

// Lines from books: short passages from public-domain books on urges, habits, time and
// attention. The same file as Android (android/app/src/general/assets/lines/lines.tsv), every
// line the book's own wording, checked by tools/unlure-lines/check_lines.py. Nothing here edits
// a line; the code only chooses. Saved and "Not for me" stay on the phone.

/// What the person keeps and what they never want to see again.
final class UnrotLinesStore: ObservableObject {
    static let shared = UnrotLinesStore()
    private let defaults: UserDefaults

    /// Saved line ids, the newest first.
    @Published private(set) var saved: [String]
    @Published private(set) var hidden: Set<String>

    /// The id of a line to open once when the list next shows (set by the widget's tap).
    var openOnce: String?

    init(defaults: UserDefaults = BookLines.defaults) {
        self.defaults = defaults
        saved = defaults.stringArray(forKey: BookLines.savedKey) ?? []
        hidden = Set(defaults.stringArray(forKey: BookLines.hiddenKey) ?? [])
    }

    func isSaved(_ line: BookLines.Line) -> Bool { saved.contains(line.id) }

    func setSaved(_ line: BookLines.Line, _ on: Bool) {
        saved = (on ? [line.id] : []) + saved.filter { $0 != line.id }
        defaults.set(saved, forKey: BookLines.savedKey)
    }

    /// "Not for me": the line goes, and with it its place among the saved.
    func hide(_ line: BookLines.Line) {
        hidden.insert(line.id)
        saved.removeAll { $0 == line.id }
        defaults.set(Array(hidden), forKey: BookLines.hiddenKey)
        defaults.set(saved, forKey: BookLines.savedKey)
        WidgetCenter.shared.reloadTimelines(ofKind: "UnlureLines")
    }

    func showHidden() {
        hidden = []
        defaults.removeObject(forKey: BookLines.hiddenKey)
        WidgetCenter.shared.reloadTimelines(ofKind: "UnlureLines")
    }
}

/// Today's line: the words, then who wrote them. A tap opens the line.
struct TodayBookLine: View {
    let now: Date
    @ObservedObject private var kept = UnrotLinesStore.shared
    @State private var open: BookLines.Line?
    @State private var all = false

    private var line: BookLines.Line? {
        BookLines.bundled?.daily(epochDay: BookLines.epochDay(now), hidden: kept.hidden)
    }

    var body: some View {
        if let line {
            Button { open = line } label: {
                UCard(padding: 16) {
                    HStack(spacing: 8) {
                        Image("obj_book").resizable().scaledToFit().frame(width: 22, height: 22).accessibilityHidden(true)
                        Text(verbatim: LinesT.today).font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                    }
                    Text(verbatim: "“" + line.text + "”").font(.uDisplay(19, weight: .regular)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                    Text(verbatim: line.byline).font(.caption).foregroundStyle(UPalette.dim)
                }
            }
            .buttonStyle(UPressStyle())
            .accessibilityIdentifier("today-book-line")
            .sheet(item: $open) { line in
                BookLineSheet(line: line, link: LinesT.allLines) {
                    open = nil
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { all = true }
                }
            }
            .sheet(isPresented: $all) { UnrotLinesSheet() }
        }
    }
}

/// One line, opened: the words, the book in one sentence, then Save, Share and "Not for me".
struct BookLineSheet: View {
    let line: BookLines.Line
    /// The quiet link beside "Not for me" ("All lines" from Today, "More from this book" in the list).
    var link: String? = nil
    var onLink: () -> Void = {}
    @ObservedObject private var kept = UnrotLinesStore.shared
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            Color(red: 0.090, green: 0.075, blue: 0.051).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 10) {
                    Text(verbatim: "“" + line.text + "”").font(.uDisplay(21, weight: .regular)).foregroundStyle(UPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(verbatim: line.byline).font(.subheadline).foregroundStyle(UPalette.ink.opacity(0.8))
                    HStack(spacing: 8) {
                        if let topic = line.topics.first {
                            Text(verbatim: LinesT.topic(topic)).font(.caption.weight(.semibold)).foregroundStyle(UPalette.gold)
                                .padding(.horizontal, 10).padding(.vertical, 4)
                                .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.4)) }
                        }
                        Text(verbatim: line.whereLine).font(.caption).italic().foregroundStyle(UPalette.dim)
                    }
                    if let about = BookLines.bundled?.about[line.book.key] {
                        Text(verbatim: about).font(.footnote).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    UGoldButton(title: LocalizedStringKey(kept.isSaved(line) ? LinesT.saved : LinesT.save), wide: true) {
                        kept.setSaved(line, !kept.isSaved(line))
                    }
                    .padding(.top, 10)
                    .accessibilityIdentifier("line-save")
                    ShareLink(item: line.shared) {
                        Text(verbatim: LinesT.share).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                            .frame(maxWidth: .infinity, minHeight: 46)
                            .background(UPalette.toolFill, in: Capsule())
                            .overlay { Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 1) }
                    }
                    .buttonStyle(UPressStyle())
                    HStack(spacing: 8) {
                        if let link { quiet(link, action: onLink) }
                        quiet(LinesT.hide) { kept.hide(line); dismiss() }
                            .accessibilityIdentifier("line-hide")
                    }
                }
                .padding(22)
                .padding(.top, 8)
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
    }

    private func quiet(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(verbatim: title).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity, minHeight: 48)
                .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
    }
}

/// Every line: a search, topics as chips (Saved among them once something is saved), then the lines.
struct UnrotLinesSheet: View {
    @ObservedObject private var kept = UnrotLinesStore.shared
    @State private var topic = ""
    @State private var query = ""
    /// "More from this book": one book's lines, until its chip is tapped away.
    @State private var book = ""
    @State private var open: BookLines.Line?
    private static let savedKey = "saved"

    private var shown: [BookLines.Line] {
        guard let lib = BookLines.bundled else { return [] }
        if !book.isEmpty { return lib.fromBook(book).filter { !kept.hidden.contains($0.id) } }
        if topic == Self.savedKey {
            let found = Set(lib.filter(topic: "", query: query, hidden: kept.hidden).map(\.id))
            return kept.saved.compactMap { lib.line(id: $0) }.filter { found.contains($0.id) }
        }
        return lib.filter(topic: topic, query: query, hidden: kept.hidden)
    }

    var body: some View {
        USheet(title: LocalizedStringKey(LinesT.title), tall: true) {
            if book.isEmpty {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundStyle(UPalette.dim).accessibilityHidden(true)
                    TextField(text: $query, prompt: Text(verbatim: LinesT.search).foregroundColor(UPalette.dim)) { EmptyView() }
                        .foregroundStyle(UPalette.ink).autocorrectionDisabled().submitLabel(.search)
                        .accessibilityLabel(Text(verbatim: LinesT.search))
                }
                .padding(.horizontal, 14).frame(minHeight: 46)
                .background(UPalette.card, in: Capsule())
                .overlay { Capsule().strokeBorder(UPalette.cardLine) }
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    if let one = BookLines.bundled?.books.first(where: { $0.key == book }) {
                        chip(one.title + "  ✕", on: true) { book = "" }
                    } else {
                        chip(LinesT.all, on: topic.isEmpty) { topic = "" }
                        if !kept.saved.isEmpty { chip(LinesT.saved, on: topic == Self.savedKey) { topic = Self.savedKey } }
                        ForEach(BookLines.topics, id: \.self) { key in
                            chip(LinesT.topic(key), on: topic == key) { topic = key }
                        }
                    }
                }
            }
            if shown.isEmpty {
                Text(verbatim: LinesT.none).font(.subheadline).foregroundStyle(UPalette.dim).padding(.top, 12)
            }
            LazyVStack(spacing: 10) {
                ForEach(shown) { line in
                    Button { open = line } label: { card(line) }
                        .buttonStyle(UPressStyle())
                        .accessibilityIdentifier("line-card")
                }
            }
            if !kept.hidden.isEmpty && book.isEmpty {
                Button { kept.showHidden() } label: {
                    Text(verbatim: LinesT.showHidden).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                        .frame(maxWidth: .infinity, minHeight: 48)
                }
                .accessibilityIdentifier("lines-show-hidden")
            }
        }
        .onAppear {
            if let id = kept.openOnce, let line = BookLines.bundled?.line(id: id) { open = line }
            kept.openOnce = nil
            #if DEBUG
            // Screenshots: `-unrot-line-open` opens the first line's sheet; `-unrot-line-saved` saves the first two.
            let args = ProcessInfo.processInfo.arguments
            if args.contains("-unrot-line-saved") { shown.prefix(2).forEach { kept.setSaved($0, true) } }
            if args.contains("-unrot-line-open") { open = shown.first }
            #endif
        }
        .onChange(of: kept.saved.isEmpty) { empty in if empty && topic == Self.savedKey { topic = "" } }
        .sheet(item: $open) { line in
            let more = book.isEmpty && (BookLines.bundled?.fromBook(line.book.key).count ?? 0) > 1
            BookLineSheet(line: line, link: more ? LinesT.moreBook : nil) {
                open = nil
                book = line.book.key
            }
        }
    }

    private func chip(_ title: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(verbatim: title).font(.subheadline.weight(.semibold))
                .foregroundStyle(on ? UPalette.onGold : UPalette.ink)
                .padding(.horizontal, 14).frame(minHeight: 38)
                .background {
                    if on { Capsule().fill(UPalette.goldFill) }
                    else { Capsule().fill(UPalette.card).overlay { Capsule().strokeBorder(UPalette.cardLine) } }
                }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func card(_ line: BookLines.Line) -> some View {
        UCard(padding: 16) {
            Text(verbatim: line.text).font(.uDisplay(17, weight: .regular)).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
            Text(verbatim: line.byline).font(.caption).foregroundStyle(UPalette.dim)
            HStack {
                Text(verbatim: line.whereLine).font(.caption2).italic().foregroundStyle(UPalette.dim.opacity(0.8))
                Spacer(minLength: 8)
                if kept.isSaved(line) {
                    Text(verbatim: LinesT.saved).font(.caption2.weight(.semibold)).foregroundStyle(UPalette.gold)
                }
            }
        }
    }
}
