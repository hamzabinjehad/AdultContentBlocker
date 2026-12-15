import Foundation

// Lines from books, the part the app and its widget share: the wording, the file's reader and the
// rules that choose a line. The same file as Android (android/app/src/general/assets/lines/lines.tsv),
// every line the book's own wording, checked by tools/unlure-lines/check_lines.py.

/// The wording, English and German (Arabic is parked, so nothing here is in the string tables).
enum LinesT {
    static var title: String { lang("From books", de: "Aus Büchern") }
    static var today: String { lang("From a book", de: "Aus einem Buch") }
    static var search: String { lang("Search words, authors, books", de: "Wörter, Autoren, Bücher suchen") }
    static var all: String { lang("All", de: "Alle") }
    static var saved: String { lang("Saved", de: "Gemerkt") }
    static var save: String { lang("Save", de: "Merken") }
    static var share: String { lang("Share", de: "Teilen") }
    static var hide: String { lang("Not for me", de: "Nichts für mich") }
    static var allLines: String { lang("All lines", de: "Alle Zitate") }
    static var moreBook: String { lang("More from this book", de: "Mehr aus diesem Buch") }
    static var showHidden: String { lang("Show hidden lines again", de: "Ausgeblendete wieder zeigen") }
    static var none: String { lang("No lines found.", de: "Keine Zitate gefunden.") }
    static func translated(_ place: String, _ by: String) -> String { lang("\(place) · tr. \(by)", de: "\(place) · übers. \(by)") }
    static func topic(_ key: String) -> String {
        switch key {
        case "urge": return lang("Urges", de: "Drang")
        case "habit": return lang("Habits", de: "Gewohnheiten")
        case "time": return lang("Time", de: "Zeit")
        case "focus": return lang("Focus", de: "Fokus")
        case "self": return lang("Self-mastery", de: "Selbstbeherrschung")
        default: return lang("After a slip", de: "Nach einem Ausrutscher")
        }
    }
}

struct BookLines {
    static let topics = ["urge", "habit", "time", "focus", "self", "fall"]

    struct Book: Equatable {
        let key, title, author, translator, year, source: String
    }

    struct Line: Identifiable, Equatable {
        let index: Int
        let book: Book
        /// Where in the book: "Letter 1", "Book IV, 3".
        let place: String
        let topics: [String]
        let text: String
        /// The same id as on Android (Java's String.hashCode of the text, in hex): it does not
        /// move when lines are added, so "saved" and "not for me" keep pointing at the same words.
        let id: String
        let folded: String

        /// Short enough to read at a glance on Today.
        var brief: Bool { text.utf16.count <= 150 }
        var byline: String { book.author + ", " + book.title }
        var whereLine: String { book.translator.isEmpty ? place : LinesT.translated(place, book.translator) }
        var shared: String { "“" + text + "”\n— " + byline }
    }

    let books: [Book]
    let all: [Line]
    /// One sentence about each book, in Unlure's words (about.tsv).
    let about: [String: String]

    static func parse(_ tsv: String, about aboutTSV: String = "") -> BookLines? {
        let rows = tsv.components(separatedBy: "\n")
        guard let head = rows.first, head.hasPrefix("#unlure-lines\t") else { return nil }
        var books: [Book] = []
        var lines: [Line] = []
        for row in rows.dropFirst() where !row.isEmpty {
            let f = row.components(separatedBy: "\t")
            if f[0] == "B", f.count == 7 {
                books.append(Book(key: f[1], title: f[2], author: f[3], translator: f[4], year: f[5], source: f[6]))
            } else if f[0] == "Q", f.count == 5, let book = books.last(where: { $0.key == f[1] }) {
                let topics = f[3].components(separatedBy: ",").filter { BookLines.topics.contains($0) }
                lines.append(Line(index: lines.count, book: book, place: f[2], topics: topics, text: f[4],
                                  id: javaHashHex(f[4]), folded: fold(f[4] + " " + book.title + " " + book.author)))
            }
        }
        var about: [String: String] = [:]
        for row in aboutTSV.components(separatedBy: "\n") where !row.hasPrefix("#") {
            guard let tab = row.firstIndex(of: "\t") else { continue }
            let text = row[row.index(after: tab)...].trimmingCharacters(in: .whitespaces)
            if !text.isEmpty { about[String(row[..<tab])] = text }
        }
        return BookLines(books: books, all: lines, about: about)
    }

    /// The bundled lines, read once; nil in a build without them.
    static let bundled: BookLines? = {
        guard let url = Bundle.main.url(forResource: "lines", withExtension: "tsv"),
              let tsv = try? String(contentsOf: url, encoding: .utf8) else { return nil }
        let about = Bundle.main.url(forResource: "about", withExtension: "tsv").flatMap { try? String(contentsOf: $0, encoding: .utf8) } ?? ""
        return parse(tsv, about: about)
    }()

    static func javaHashHex(_ s: String) -> String {
        var h: Int32 = 0
        for unit in s.utf16 { h = h &* 31 &+ Int32(truncatingIfNeeded: unit) }
        return String(UInt32(bitPattern: h), radix: 16)
    }

    /// Lowercase, apostrophes dropped, anything that is not a letter or digit made one space.
    static func fold(_ s: String) -> String {
        var out = ""
        for scalar in s.lowercased().unicodeScalars {
            var c = Character(scalar)
            if c == "’" || c == "‘" || c == "'" { continue }
            if "éèë".contains(c) { c = "e" }
            if c == "à" { c = "a" }
            if !(c.isLetter || c.isNumber) {
                if !out.isEmpty && out.last != " " { out.append(" ") }
                continue
            }
            out.append(c)
        }
        return out.trimmingCharacters(in: .whitespaces)
    }

    /// Topic and query are optional ("" means any). Every word of the query must start a word of
    /// the line, its book title or its author, in any order.
    func filter(topic: String, query: String, hidden: Set<String> = []) -> [Line] {
        let words = BookLines.fold(query).split(separator: " ").map { " " + $0 }
        return all.filter { line in
            if hidden.contains(line.id) { return false }
            if !topic.isEmpty && !line.topics.contains(topic) { return false }
            let hay = " " + line.folded
            return words.allSatisfy { hay.contains($0) }
        }
    }

    /// One line per day, stable for the day and never a hidden one. The same walk as Android.
    func daily(epochDay: Int, hidden: Set<String> = []) -> Line? {
        let pool = all.filter(\.brief)
        guard !pool.isEmpty else { return nil }
        var step = 7
        while BookLines.gcd(step, pool.count) != 1 { step += 1 }
        for more in 0..<pool.count {
            let at = ((epochDay + more) * step % pool.count + pool.count) % pool.count
            if !hidden.contains(pool[at].id) { return pool[at] }
        }
        return nil
    }

    /// Words that would hint, on a Home Screen others can see, at what the person is working on.
    private static let privateWords = ["lust", "flesh", "pleasure", "tempt", "vice", "passion", "desire", "appetite", "sin", "chast"]

    /// Fit for the Home Screen: about time, focus, habits or self-mastery, never about urges or a
    /// slip, and no private word in it. The same rule as Android (BookLines.publicLine).
    func isPublic(_ line: Line) -> Bool {
        if line.topics.contains("urge") || line.topics.contains("fall") { return false }
        let hay = " " + BookLines.fold(line.text)
        return !BookLines.privateWords.contains { hay.contains(" " + $0) }
    }

    /// The widget's line for the day: a public line of at most `maxLength` letters, never a hidden one.
    func forWidget(epochDay: Int, maxLength: Int, hidden: Set<String> = []) -> Line? {
        let pool = all.filter { $0.text.utf16.count <= maxLength && isPublic($0) && !hidden.contains($0.id) }
        guard !pool.isEmpty else { return nil }
        var step = 7
        while BookLines.gcd(step, pool.count) != 1 { step += 1 }
        return pool[(epochDay * step % pool.count + pool.count) % pool.count]
    }

    /// The day number the daily line and the widget count by: local days since 1970.
    static func epochDay(_ date: Date) -> Int {
        Int(((date.timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: date))) / 86_400).rounded(.down))
    }

    /// Where saved and hidden ids live: the app group, so the widget can leave hidden lines out.
    static var defaults: UserDefaults { UserDefaults(suiteName: Edition.appGroup) ?? .standard }
    static let hiddenKey = "unlure.lines.hidden"
    static let savedKey = "unlure.lines.saved"
    static func hiddenIDs() -> Set<String> { Set(defaults.stringArray(forKey: hiddenKey) ?? []) }

    func fromBook(_ key: String) -> [Line] { all.filter { $0.book.key == key } }
    func line(id: String) -> Line? { all.first { $0.id == id } }

    static func gcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : gcd(b, a % b) }
}

