package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Unlure's lines from books: short passages from public-domain books (Seneca, Marcus Aurelius,
 * Epictetus, William James, Thoreau...) on urges, habits, time and attention.
 *
 * <p>Bundled as assets/lines/lines.tsv in the general flavor. Every line is the book's own
 * wording, checked letter for letter by tools/unlure-lines/check_lines.py. Lines:
 * <pre>
 *   #unlure-lines  1
 *   B  key  title  author  translator  year  source        one book
 *   Q  book-key  place  topics  text                       one line; topics comma-separated
 * </pre>
 * Topics: urge, habit, time, focus, self, fall. Nothing here edits a line; the class only chooses.
 */
public final class BookLines {

    public static final String[] TOPICS = {"urge", "habit", "time", "focus", "self", "fall"};

    /** One source book. */
    public static final class Book {
        public final String key;
        public final String title;
        public final String author;
        /** Empty when the book was written in English. */
        public final String translator;
        public final String year;
        public final String source;

        Book(String key, String title, String author, String translator, String year, String source) {
            this.key = key;
            this.title = title;
            this.author = author;
            this.translator = translator;
            this.year = year;
            this.source = source;
        }
    }

    /** One line, exactly as printed. */
    public static final class Line {
        public final int index;
        public final Book book;
        /** Where in the book: "Letter 1", "Book IV, 3", "Ch. IV, Habit". */
        public final String place;
        public final List<String> topics;
        public final String text;
        /** Stays the same when lines are added or moved in the file: what "saved" and "not for me" remember. */
        public final String id;
        final String folded;

        Line(int index, Book book, String place, List<String> topics, String text) {
            this.index = index;
            this.book = book;
            this.place = place;
            this.topics = Collections.unmodifiableList(topics);
            this.text = text;
            this.id = Integer.toHexString(text.hashCode());
            this.folded = fold(text + " " + book.title + " " + book.author);
        }

        public boolean has(String topic) {
            return topics.contains(topic);
        }

        /** Short enough to read at a glance on Today or in a hard minute. */
        public boolean brief() {
            return text.length() <= 150;
        }
    }

    public final List<Book> books;
    public final List<Line> all;

    private BookLines(List<Book> books, List<Line> all) {
        this.books = Collections.unmodifiableList(books);
        this.all = Collections.unmodifiableList(all);
    }

    public static BookLines parse(String tsv) {
        String[] rows = tsv.split("\n");
        if (rows.length == 0 || !rows[0].startsWith("#unlure-lines\t")) {
            throw new IllegalArgumentException("not a book lines file");
        }
        List<Book> books = new ArrayList<>();
        List<Line> lines = new ArrayList<>();
        for (int i = 1; i < rows.length; i++) {
            String row = rows[i];
            if (row.isEmpty()) continue;
            String[] f = row.split("\t", -1);
            if (f[0].equals("B")) {
                if (f.length != 7) throw new IllegalArgumentException("bad book at line " + (i + 1));
                books.add(new Book(f[1], f[2], f[3], f[4], f[5], f[6]));
            } else if (f[0].equals("Q")) {
                if (f.length != 5) throw new IllegalArgumentException("bad line at line " + (i + 1));
                Book book = null;
                for (Book b : books) if (b.key.equals(f[1])) book = b;
                if (book == null) throw new IllegalArgumentException("unknown book at line " + (i + 1));
                List<String> topics = new ArrayList<>();
                for (String t : f[3].split(",")) {
                    if (!isTopic(t)) throw new IllegalArgumentException("unknown topic at line " + (i + 1));
                    topics.add(t);
                }
                lines.add(new Line(lines.size(), book, f[2], topics, f[4]));
            } else {
                throw new IllegalArgumentException("unknown line kind at line " + (i + 1));
            }
        }
        return new BookLines(books, lines);
    }

    static boolean isTopic(String t) {
        for (String k : TOPICS) if (k.equals(t)) return true;
        return false;
    }

    /** Lowercase, curly quotes and dashes made plain, so "dont" finds "don’t" and "self control" finds "self-control". */
    public static String fold(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toLowerCase(s.charAt(i));
            if (c == '’' || c == '‘' || c == '\'') continue;
            if (c == 'é' || c == 'è' || c == 'ë') c = 'e';
            if (c == 'à') c = 'a';
            if (!Character.isLetterOrDigit(c)) {
                if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
                continue;
            }
            b.append(c);
        }
        return b.toString().trim().toLowerCase(Locale.ROOT);
    }

    /**
     * The list view: topic and query are optional (null or empty means "any"). Every word of the
     * query must appear in the line, its book title or its author, in any order.
     */
    public List<Line> filter(String topic, String query) {
        return filter(topic, query, null);
    }

    /** The same, without the lines the person marked "not for me". */
    public List<Line> filter(String topic, String query, Set<String> hidden) {
        String q = query == null ? "" : fold(query);
        String[] words = q.isEmpty() ? new String[0] : q.split(" ");
        List<Line> out = new ArrayList<>();
        for (Line l : all) {
            if (hidden != null && hidden.contains(l.id)) continue;
            if (topic != null && !topic.isEmpty() && !l.has(topic)) continue;
            boolean ok = true;
            for (String w : words) if (!(" " + l.folded).contains(" " + w)) { ok = false; break; }
            if (ok) out.add(l);
        }
        return out;
    }

    /** The pool the daily line comes from: the brief lines, in file order. */
    public List<Line> dailyPool() {
        List<Line> out = new ArrayList<>();
        for (Line l : all) if (l.brief()) out.add(l);
        return out;
    }

    /**
     * One line per day, stable for the whole day; {@code skip} moves to the next. A step that
     * shares no factor with the pool walks every line before one repeats, and neighbours in the
     * file (often the same book) do not land on neighbouring days.
     */
    public Line daily(long epochDay, int skip) {
        return daily(epochDay, skip, null);
    }

    /**
     * The same, never a line marked "not for me": the day's own line when it is still wanted,
     * else the next wanted one on the same walk, so hiding one line does not reshuffle other days.
     */
    public Line daily(long epochDay, int skip, Set<String> hidden) {
        List<Line> pool = dailyPool();
        if (pool.isEmpty()) return null;
        int step = 7;
        while (gcd(step, pool.size()) != 1) step++;
        for (int more = 0; more < pool.size(); more++) {
            Line l = pool.get((int) Math.floorMod((epochDay + skip + more) * step, (long) pool.size()));
            if (hidden == null || !hidden.contains(l.id)) return l;
        }
        return null;
    }

    /** A brief line for a moment (an urge, after a slip), different each call of {@code turn}. */
    public Line forMoment(String topic, long turn) {
        return forMoment(topic, turn, null);
    }

    /** The same, never a line marked "not for me". */
    public Line forMoment(String topic, long turn, Set<String> hidden) {
        List<Line> pool = new ArrayList<>();
        for (Line l : all) if (l.brief() && l.has(topic) && (hidden == null || !hidden.contains(l.id))) pool.add(l);
        if (pool.isEmpty()) return null;
        return pool.get((int) Math.floorMod(turn, (long) pool.size()));
    }

    /** Words that would hint, on a home screen others can see, at what the person is working on. */
    private static final String[] PRIVATE_WORDS = {"lust", "flesh", "pleasure", "tempt", "vice", "passion", "desire", "appetite", "sin", "chast"};

    /** Fit for the home screen: about time, focus, habits or self-mastery, never about urges or a slip, and no private word in it. */
    public boolean publicLine(Line l) {
        if (l.has("urge") || l.has("fall")) return false;
        for (String w : PRIVATE_WORDS) if ((" " + fold(l.text)).contains(" " + w)) return false;
        return true;
    }

    /**
     * The widget's line for the day: a public line (see {@link #publicLine}) of at most
     * {@code maxLength} letters, never a hidden one; null when none fits.
     */
    public Line forWidget(long epochDay, int maxLength, Set<String> hidden) {
        List<Line> pool = new ArrayList<>();
        for (Line l : all) {
            if (l.text.length() <= maxLength && publicLine(l) && (hidden == null || !hidden.contains(l.id))) pool.add(l);
        }
        if (pool.isEmpty()) return null;
        int step = 7;
        while (gcd(step, pool.size()) != 1) step++;
        return pool.get((int) Math.floorMod(epochDay * step, (long) pool.size()));
    }

    /** The saved lines, newest save first when {@code ids} keeps that order, else file order. */
    public List<Line> saved(Iterable<String> ids) {
        List<Line> out = new ArrayList<>();
        for (String id : ids) {
            Line l = byId(id);
            if (l != null && !out.contains(l)) out.add(l);
        }
        return out;
    }

    public Line byId(String id) {
        for (Line l : all) if (l.id.equals(id)) return l;
        return null;
    }

    /** Every line of one book, in the book's order. */
    public List<Line> fromBook(String key) {
        List<Line> out = new ArrayList<>();
        for (Line l : all) if (l.book.key.equals(key)) out.add(l);
        return out;
    }

    /**
     * One sentence about each book (assets/lines/about.tsv: {@code key <tab> sentence}); these are
     * Unlure's words, not the book's. A book without one simply shows none.
     */
    public static Map<String, String> parseAbout(String tsv) {
        Map<String, String> out = new HashMap<>();
        for (String row : tsv.split("\n")) {
            int tab = row.indexOf('\t');
            if (row.startsWith("#") || tab <= 0) continue;
            String text = row.substring(tab + 1).trim();
            if (!text.isEmpty()) out.put(row.substring(0, tab), text);
        }
        return out;
    }

    public Line byText(String text) {
        for (Line l : all) if (l.text.equals(text)) return l;
        return null;
    }

    public int count(String topic) {
        int n = 0;
        for (Line l : all) if (l.has(topic)) n++;
        return n;
    }

    private static int gcd(int a, int b) { return b == 0 ? a : gcd(b, a % b); }
}
