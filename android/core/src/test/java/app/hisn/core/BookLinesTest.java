package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

public final class BookLinesTest {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError("BookLines: " + label);
    }

    private static final String SAMPLE = "#unlure-lines\t1\n"
            + "B\tletters\tMoral Letters to Lucilius\tSeneca\tRichard M. Gummere\t1917\twikisource:Moral letters to Lucilius\n"
            + "B\twalden\tWalden\tHenry David Thoreau\t\t1854\tgutenberg:205\n"
            + "Q\tletters\tLetter 1\ttime\tNothing, Lucilius, is ours, except time.\n"
            + "Q\tletters\tLetter 51\turge\tAbove all, drive pleasures from your sight.\n"
            + "Q\twalden\tHigher Laws\turge,self\tNature is hard to be overcome, but she must be overcome.\n"
            + "Q\twalden\tEconomy\ttime\tAs if you could kill time without injuring eternity.\n"
            + "Q\twalden\tWhere I Lived\tfocus\tWe must learn to reawaken and keep ourselves awake, not by mechanical aids, but by an infinite expectation of the dawn, which does not forsake us in our soundest sleep.\n"
            + "Q\tletters\tLetter 116\tself\tIt is because we are in love with our vices; we uphold them and prefer to make excuses for them rather than shake them off; don’t.\n";

    public static void main(String[] args) throws Exception {
        BookLines s = BookLines.parse(SAMPLE);
        check(s.books.size() == 2 && s.all.size() == 6, "parses books and lines");
        BookLines.Line first = s.all.get(0);
        check(first.book.author.equals("Seneca") && first.book.translator.equals("Richard M. Gummere"), "book fields");
        check(s.all.get(2).book.translator.isEmpty(), "an English book has no translator");
        check(first.place.equals("Letter 1") && first.text.equals("Nothing, Lucilius, is ours, except time."), "text is untouched");
        check(s.all.get(2).has("urge") && s.all.get(2).has("self") && !s.all.get(2).has("time"), "several topics");

        check(s.filter("urge", null).size() == 2, "topic filter");
        check(s.filter(null, "TIME").size() == 2, "search ignores case");
        check(s.filter(null, "thoreau").size() == 3, "search finds the author");
        check(s.filter(null, "lucilius letters").size() == 3, "search finds the book title, words in any order");
        check(s.filter(null, "dont").size() == 1, "search ignores apostrophes");
        check(s.filter(null, "overco").size() == 1, "a word prefix is enough");
        check(s.filter(null, "vercome").isEmpty(), "but not the middle of a word");
        check(s.filter("time", "eternity").size() == 1, "topic and search together");
        check(s.filter("", "").size() == 6, "no filter shows all");

        check(s.dailyPool().size() == 5, "daily pool leaves long lines out");
        check(s.daily(100, 0) == s.daily(100, 0), "the daily line holds for the day");
        check(s.daily(100, 0) != s.daily(100, 1), "skip moves on");
        check(s.daily(-5, 0) != null, "a negative day still picks one");
        Set<BookLines.Line> seen = new HashSet<>();
        for (int d = 0; d < 5; d++) seen.add(s.daily(1000 + d, 0));
        check(seen.size() == 5, "five days show five different lines");
        check(s.forMoment("urge", 0).has("urge") && s.forMoment("urge", 0) != s.forMoment("urge", 1), "a line for the moment");
        check(s.forMoment("fall", 0) == null, "no line when the topic is empty");
        check(s.byText("Above all, drive pleasures from your sight.") == s.all.get(1), "found again by its text");
        check(s.count("time") == 2, "count per topic");

        boolean threw = false;
        try { BookLines.parse("nope"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "rejects a file without the header");
        threw = false;
        try { BookLines.parse("#unlure-lines\t1\nQ\tnone\tx\ttime\ttext\n"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "rejects a line whose book is unknown");
        threw = false;
        try { BookLines.parse("#unlure-lines\t1\nB\tb\tT\tA\t\t1900\tgutenberg:1\nQ\tb\tx\tpoetry\ttext\n"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "rejects an unknown topic");

        // The bundled file itself.
        Path bundled = Paths.get("app/src/general/assets/lines/lines.tsv");
        if (Files.exists(bundled)) {
            BookLines lib = BookLines.parse(new String(Files.readAllBytes(bundled), StandardCharsets.UTF_8));
            check(lib.all.size() >= 120, "the bundled file has every line");
            for (String t : BookLines.TOPICS) check(lib.count(t) >= 5, "topic has lines: " + t);
            check(lib.forMoment("urge", 0) != null && lib.forMoment("fall", 0) != null, "moments have brief lines");
            check(lib.dailyPool().size() >= 80, "a long daily rotation");
            Set<String> texts = new HashSet<>();
            for (BookLines.Line l : lib.all) {
                check(texts.add(l.text), "no line twice");
                check(!l.place.isEmpty() && l.text.trim().equals(l.text), "every line has a place and no stray spaces");
                check(l.book.source.startsWith("gutenberg:") || l.book.source.startsWith("wikisource:"), "every book is public domain with a source");
            }
        }
        System.out.println("BookLines: ok");
    }
}
