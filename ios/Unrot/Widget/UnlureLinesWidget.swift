import SwiftUI
import WidgetKit

// "From a book" on the Home Screen: one line a day and who wrote it. Other people see a Home
// Screen, so only public lines show here (time, focus, habits, self-mastery; never urges or a
// slip: BookLines.isPublic), and never one the person marked "Not for me". A tap opens the line.

struct UnlureLinesEntry: TimelineEntry {
    let date: Date
}

struct UnlureLinesProvider: TimelineProvider {
    func placeholder(in context: Context) -> UnlureLinesEntry { UnlureLinesEntry(date: Date()) }
    func getSnapshot(in context: Context, completion: @escaping (UnlureLinesEntry) -> Void) { completion(UnlureLinesEntry(date: Date())) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<UnlureLinesEntry>) -> Void) {
        // Now, then each of the next three midnights: the line changes with the day.
        let now = Date()
        let start = Calendar.current.startOfDay(for: now)
        let days = (1...3).compactMap { Calendar.current.date(byAdding: .day, value: $0, to: start) }
        completion(Timeline(entries: ([now] + days).map(UnlureLinesEntry.init), policy: .atEnd))
    }
}

struct UnlureLinesWidgetView: View {
    let entry: UnlureLinesEntry
    @Environment(\.widgetFamily) private var family

    private var small: Bool { family == .systemSmall }
    private var line: BookLines.Line? {
        BookLines.bundled?.forWidget(epochDay: BookLines.epochDay(entry.date), maxLength: small ? 70 : 150, hidden: BookLines.hiddenIDs())
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                Image("obj_book").resizable().scaledToFit().frame(width: 18, height: 18).accessibilityHidden(true)
                Text(verbatim: LinesT.today).font(.caption2.weight(.semibold)).foregroundStyle(Color(red: 0.635, green: 0.620, blue: 0.588))
            }
            if let line {
                Text(verbatim: "“" + line.text + "”")
                    .font(.system(size: small ? 15 : 17, design: .serif))
                    .foregroundStyle(Color(red: 0.965, green: 0.953, blue: 0.929))
                    .minimumScaleFactor(0.75)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                Text(verbatim: small ? line.book.author : line.byline).font(.caption2)
                    .foregroundStyle(Color(red: 0.635, green: 0.620, blue: 0.588)).lineLimit(1)
            } else {
                Spacer(minLength: 0)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .widgetURL(URL(string: "\(UnrotLink.scheme)://lines" + (line.map { "?id=" + $0.id } ?? "")))
        .modifier(LinesWidgetBackground())
    }
}

/// Warm onyx, as in the app's cards.
private struct LinesWidgetBackground: ViewModifier {
    private var room: some View {
        LinearGradient(colors: [Color(red: 0.114, green: 0.098, blue: 0.071), Color(red: 0.071, green: 0.063, blue: 0.047)],
                       startPoint: .top, endPoint: .bottom)
    }
    func body(content: Content) -> some View {
        if #available(iOS 17.0, *) {
            content.containerBackground(for: .widget) { room }
        } else {
            content.padding().background(room)
        }
    }
}

/// Part of UnrotWidgets (UnlureFireWidget.swift).
struct UnlureLinesWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "UnlureLines", provider: UnlureLinesProvider()) { entry in
            UnlureLinesWidgetView(entry: entry)
        }
        .configurationDisplayName(Text(verbatim: LinesT.today))
        .description(Text(verbatim: lang("One line from a book each day", de: "Jeden Tag ein Zitat aus einem Buch")))
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
