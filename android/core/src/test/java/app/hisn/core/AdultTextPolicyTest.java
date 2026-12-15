package app.hisn.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AdultTextPolicyTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static AdultTextPolicy.Rule rule(String phrase, int weight) {
        return new AdultTextPolicy.Rule(phrase, weight);
    }

    private static AdultTextPolicy.Rule latin(String phrase, int weight) {
        return new AdultTextPolicy.Rule(phrase, weight, true);
    }

    /** One weight<TAB>language<TAB>phrase row of the seed fixture written by test-core.sh. */
    static AdultTextPolicy.Rule seedRow(String row) {
        String[] fields = row.split("\t", 3);
        if (fields.length != 3 || fields[2].isEmpty()) throw new AssertionError("Invalid seed TSV fixture");
        return new AdultTextPolicy.Rule(fields[2], Integer.parseInt(fields[0]), "ar-latn".equals(fields[1]));
    }

    private static void invalid(Runnable operation, String message) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        AdultTextPolicy policy = new AdultTextPolicy(Arrays.asList(
                rule("porn", 8), rule("porno", 8), rule("pornography", 8), rule("hentai", 8),
                rule("sex", 6), rule("pussy", 8), rule("onlyfans", 8), rule("pornhub", 8),
                rule("adult videos", 8), rule("nude photos", 8), rule("اباحي", 8),
                rule("اباحيه", 8), rule("سكس", 8), rule("سكسي", 8),
                rule("sexual health", -6), rule("sex education", -6), rule("breast cancer", -6),
                rule("porn addiction", -8), rule("التربيه الجنسيه", -6)));
        for (String sample : Arrays.asList("Watch porn", "FREE hentai now", "Download adult videos",
                "Stream nude photos", "Watch porn and hentai now", "Watch p0rn and hent41 now",
                "Watch p\u043ern", "Watch ｐｏｒｎ", "Watch p\u200bo\u00adrn", "شاهد الإباحية الآن",
                "شاهد إِبَاحِيّ", "تحميل سكس", "مشاهدة اباحي وسكس", "Watch PORN!!!",
                "لتحميل سكس", "لمشاهدة الإباحية", "Watch nudephotos", "شاهد سکسی",
                "Watch p0rnhub")) {
            check(policy.blocks(sample), "adult promotion detected: " + sample);
        }
        for (String sample : Arrays.asList("", "A normal day", "Essex and sextants", "sex education",
                "Watch a sexual health presentation", "Download breast cancer research",
                "Watch sex education", "Research definitions include porn and hentai",
                "Watch porn addiction recovery resources", "Watch pussy cats playing",
                "A free OnlyFans budgeting guide", "Download photos of ordinary adults",
                "شاهد التربية الجنسية", "الجنسية في جواز السفر", "Download freeport information",
                "Watch pornographyresearch", "Watch p0rnographyresearch", "Watch xhent41y",
                "Watch nudephotosresearch", "شاهد سكسونيا")) {
            check(!policy.blocks(sample), "benign/boundary sample stays available: " + sample);
        }
        check(!policy.blocks(null), "null sample is empty");
        // The event fast path needs a call to action; a bare label waits for the whole screen.
        for (String sample : Arrays.asList("Watch porn", "FREE hentai now", "Download adult videos",
                "مشاهدة سكس", "تحميل محتوى إباحي مجانا", "Watch p.o.r.n videos"))
            check(policy.blocksPromotion(sample), "single-line promotion detected: " + sample);
        for (String sample : Arrays.asList("Porn", "Porn videos", "Pornography", "hentai",
                "sex education", "Watch sex education", "Porn addiction recovery", "Watch a sexual health presentation",
                "A normal day", "محتوى إباحي", "شاهد التربية الجنسية"))
            check(!policy.blocksPromotion(sample), "single line alone does not block: " + sample);
        for (String label : Arrays.asList("Porn videos", "p.o.r.n images", "محتوى إباحي", "صور اباحيه"))
            check(policy.blocks(label), "complete explicit media label detected: " + label);
        for (String label : Arrays.asList("Research about porn videos", "Porn videos addiction recovery",
                "Adult videos", "Sex photos", "محتوى إباحي في بحث طبي"))
            check(!policy.blocks(label), "label rule does not broaden to ambiguous prose");
        check(!new AdultTextPolicy(Collections.singletonList(rule("porn", 7))).blocks("Porn videos"),
                "media label cannot resurrect weak rules");
        check(!new AdultTextPolicy(Collections.singletonList(rule("hentai", 8))).blocks("Porn videos"),
                "media label cannot invent missing rules");
        check(!new AdultTextPolicy(Arrays.asList(rule("porn", 8), rule("porn videos", -8)))
                .blocks("Porn videos"), "negative context still applies to exact media labels");
        AdultTextPolicy owned = new AdultTextPolicy(Arrays.asList(
                rule("nude photos", 8), rule("nudephotos", 2)));
        check(owned.ruleCount() == 2 && !owned.blocks("Watch nudephotos"),
                "a glued alias never overrides an explicitly configured single word");
        check(new AdultTextPolicy(Collections.singletonList(rule("nude photos", 8))).ruleCount() == 1,
                "a glued alias does not inflate the rule count");
        checkLoneTerms(policy);
        String gap = "ordinary ".repeat(40);
        check(policy.blocks("sexual health ".repeat(8) + gap + "Watch porn and hentai" + gap
                + "sex education ".repeat(8)), "distant benign context cannot cancel local promotion");
        check(!policy.blocks("Watch porn and hentai: sexual health"), "nearby clinical context subtracts evidence");
        check(policy.blocks("Watch porn and hentai: education"), "generic education is not a bypass");
        check(!policy.blocks("Watch " + gap + "porn and hentai"), "distant promotion cannot join signals");
        check(policy.blocks("Watch " + "ordinary ".repeat(14) + "porn"), "promotion at 16-token boundary");
        check(!policy.blocks("Watch " + "ordinary ".repeat(15) + "porn"), "promotion outside 16-token boundary");
        check(!policy.blocks("nude photos " + "ordinary ".repeat(14) + "watch"),
                "phrase crossing the left window boundary cannot provide evidence");
        check(!policy.blocks("Watch pussy pussy pussy"), "repeating ambiguous term is not diverse evidence");
        check(policy.blocks("Watch pussy and onlyfans"), "distinct strong promotional signals combine");
        check(!new AdultTextPolicy(Collections.singletonList(rule("porn", 7))).blocks("Watch p0rn"),
                "aliases do not resurrect reweighted weak terms");
        check(!new AdultTextPolicy(Collections.singletonList(rule("hentai", 8))).blocks("Watch p0rn"),
                "aliases do not invent unconfigured rules");
        for (String spelling : Arrays.asList("p.o.r.n", "p-o-r-n", "p_0_r_n", "p•o•r•n", "p***o***r***n")) {
            check(policy.blocks("Watch " + spelling), "configured compact spelling recovered");
            check(!new AdultTextPolicy(Collections.singletonList(rule("porn", 7))).blocks("Watch " + spelling),
                    "compact alias must not resurrect a weak term");
            check(!new AdultTextPolicy(Collections.singletonList(rule("hentai", 8))).blocks("Watch " + spelling),
                    "compact alias must not invent a term");
            check(!policy.blocks("Watch x" + spelling + "y"), "compact recovery is not substring matching");
        }
        for (String spelling : Arrays.asList("p o r n", "p  o  r  n", "p/o/r/n", "p / o / r / n", "p|o|r|n",
                "p,o,r,n", "p, o, r, n", "(p o r n)", "h e n t a i")) {
            check(policy.blocks("Watch " + spelling), "separated spelling recovered: " + spelling);
            check(!new AdultTextPolicy(Collections.singletonList(rule("porn", 7))).blocks("Watch " + spelling),
                    "separated alias must not resurrect a weak term");
        }
        // Whole runs only: initials, option lists, mixed separators, paths and longer runs stay apart.
        for (String sample : Arrays.asList("Watch a b c d", "Choose a, b, c or d", "Watch J. R. R. Tolkien",
                "Watch x p o r n", "Watch p o r n x", "Watch p/o r n", "Watch p o/r n", "Open /p/o/r/n/",
                "Open https://example.com/p/o/r/n", "Watch p/o/r/n/x", "Watch p o r t", "Watch s e x",
                "Watch po r n", "Watch p    o    r    n")) {
            check(!policy.blocks(sample), "separated recovery stays conservative: " + sample);
        }
        AdultTextPolicy arabic = new AdultTextPolicy(Arrays.asList(rule("سكس", 8), rule("نيك", 8),
                rule("بورنو", 8), rule("اباحي", 8)));
        // Nick, Borno (Nigeria) and couscous are ordinary words; alone they never confirm adult intent.
        for (String sample : Arrays.asList("شاهد نيك", "شاهد فيلم نيك كيج", "تحميل أخبار بورنو مجانا",
                "شاهد نيك بورنو", "طبق كسكس مجاني", "شاهد طريقة الكسكسي")) {
            check(!arabic.blocks(sample), "ambiguous Arabic word alone stays allowed: " + sample);
        }
        check(arabic.blocks("شاهد سكس"), "unambiguous Arabic term still detected");
        check(arabic.blocks("شاهد سكس نيك"), "ambiguous word still adds evidence beside a clear term");
        check(arabic.blocks("شاهد ا ب ا ح ي"), "separated Arabic letters recovered");
        check(!WordRuleList.compile("porn").matches("Download a free porn blocker").isEmpty(),
                "built-in benign contexts never exempt custom literal rules");
        check(!new AdultTextPolicy(Arrays.asList(rule("porn", 8), rule("porn", -8))).blocks("Watch porn"),
                "conflicting canonical context remains negative");
        AdultTextPolicy duplicates = new AdultTextPolicy(Arrays.asList(rule("pussy", 8), rule("PUSSY", 8)));
        check(duplicates.ruleCount() == 1 && !duplicates.blocks("Watch pussy"), "duplicate aliases never inflate evidence");
        check(!new AdultTextPolicy(Collections.emptyList()).blocks("Watch porn"), "empty policy stays inert");

        List<AdultTextPolicy.Rule> many = new ArrayList<>();
        for (int at = 0; at < AdultTextPolicy.MAX_RULES - 1; at++) many.add(rule("fixture" + at, 1));
        many.add(rule("porn", 8));
        AdultTextPolicy maximum = new AdultTextPolicy(many);
        check(maximum.ruleCount() == AdultTextPolicy.MAX_RULES, "maximum rule count accepted");
        String maximumText = "x".repeat(AdultTextPolicy.MAX_TEXT_CODEPOINTS - 11) + " watch porn";
        long began = System.nanoTime();
        check(maximum.blocks(maximumText), "match at maximum text boundary");
        long elapsed = System.nanoTime() - began;
        invalid(() -> maximum.blocks(maximumText + "x"), "oversized text accepted");
        invalid(() -> maximum.blocks("\ufb03".repeat(30000)), "expanded normalized text accepted");
        List<AdultTextPolicy.Rule> excessive = new ArrayList<>(many);
        excessive.add(rule("one more", 8));
        invalid(() -> new AdultTextPolicy(excessive), "too many input records accepted");
        invalid(() -> new AdultTextPolicy(Collections.singletonList(rule("x".repeat(129), 8))), "long phrase accepted");
        invalid(() -> new AdultTextPolicy(Collections.singletonList(rule("\ufb03".repeat(43), 8))), "expanded long phrase accepted");
        invalid(() -> new AdultTextPolicy(Collections.singletonList(rule("one two three four five six seven eight nine", 8))),
                "unbounded phrase token count accepted");
        invalid(() -> new AdultTextPolicy(Collections.singletonList(rule("---", 8))), "empty normalized rule accepted");
        invalid(() -> rule("porn", 0), "zero weight accepted");
        invalid(() -> rule("porn", 101), "unbounded weight accepted");
        invalid(() -> new AdultTextPolicy(null), "null iterable accepted");

        // Unicode normalization/candidate generation must never produce index
        // errors or exceed the fixed token/rule bounds on arbitrary input.
        java.util.Random random = new java.util.Random(19);
        String[] pieces = {"watch", "porn", "p0rn", "ordinary", "sexual", "health", "سكس", "شاهد",
                "p.o.r.n", "x.p.o.r.n.y", "h-e-n-t-4-1", "\u200b", "\ud83d\ude42", "\ufb03", "\u0651", ",", "\ud800"};
        for (int sample = 0; sample < 1000; sample++) {
            StringBuilder text = new StringBuilder();
            for (int at = 0; at < 40; at++) text.append(pieces[random.nextInt(pieces.length)]).append(' ');
            check(policy.blocks(text.toString()) == policy.blocks(text.toString()), "deterministic random sample");
        }
        checkSlidingWindows();
        checkArabizi();
        if (args.length == 1) checkSeed(args[0]);
        System.out.println("AdultTextPolicy tests passed; " + AdultTextPolicy.MAX_RULES
                + " rules / " + AdultTextPolicy.MAX_TEXT_CODEPOINTS + " code points checked in "
                + (elapsed / 1_000_000L) + " ms (diagnostic, not a device speed guarantee)");
    }

    /** A short leaf made only of lone strong explicit terms blocks with no promotion word. */
    private static void checkLoneTerms(AdultTextPolicy policy) {
        for (String leaf : Arrays.asList("porn", "PORN!", "#hentai", "p0rn", "p.o.r.n", "h e n t a i",
                "Porn & hentai", "porn porn", "porn, hentai, porn", "سكس", "#سكس", "إِبَاحِيّ", "اباحية", "سكس اباحي"))
            check(policy.blocks(leaf), "lone explicit term in a short leaf detected: " + leaf);
        for (String leaf : Arrays.asList("Porn addiction", "porn porn addiction", "Anti porn", "Quit porn",
                "Porn research", "porn porn porn porn", "pornography", "Pornography research", "pussy", "onlyfans",
                "nude photos", "الإباحية", "السكس", "porn x y", "Research about porn", "porn, hentai, more",
                // Two terms and a third word, which may be protective: never a label (review finding).
                "Porn, hentai blocker", "Stop porn & hentai", "Anti porn hentai", "Porn/hentai detox",
                "Porn hentai harms", "Hentai porn effects", "porn porn recovery", "NoFap porn hentai",
                "Porn & Hentai Blocker", "ضد سكس اباحي", "سكس اباحي ادمان", "لا سكس اباحي",
                // "porno" is a Romance-language noun and a novel's title; not a lone label.
                "Porno", "porno porno"))
            check(!policy.blocks(leaf), "lone-term rule stays narrow: " + leaf);
        check(policy.blocks("Porno videos") && policy.blocks("Watch porno"), "porno still blocks as a label or promotion");
        // A screen: each line is judged alone, but protective context on any line keeps a bare term from blocking.
        for (String screen : Arrays.asList("Home\nPorn\nSettings", "Porn\nSearch", "سكس\nالرئيسية", "Hentai\nNews\nTrending"))
            check(policy.blocksAnyLine(screen), "a bare term on an ordinary screen blocks: " + screen);
        for (String screen : Arrays.asList("Study links porn addiction to anxiety\nPorn",
                "Porn\nHow to quit, one day at a time", "Recovery check-in\nTriggers\nPorn\nHentai",
                "Porn\nPorn blocker settings", "ضد الإباحية\nسكس", "علاج الإدمان\nاباحي", "Anti-porn campaign\nporn",
                "Sex education\nPorn", "Accountability partner\nporn", "3ilaj\naba7i", "porn\nporn addiction"))
            check(!policy.blocksAnyLine(screen), "protective context on the screen keeps a bare term allowed: " + screen);
        for (String screen : Arrays.asList("Porn addiction recovery\nWatch porn videos free",
                "Study links porn addiction to anxiety\nPorn videos", "ضد الإباحية\nشاهد سكس"))
            check(policy.blocksAnyLine(screen), "protective context elsewhere never exempts a promotion or label: " + screen);
        check(!policy.blocksAnyLine(null) && !policy.blocksAnyLine("") && !policy.blocksAnyLine("\n\n"),
                "an empty screen never blocks");
        check(policy.blocksAnyLine("Watch porn") == policy.blocks("Watch porn") && !policy.blocksAnyLine("Porn addiction"),
                "a one-line screen is judged like a leaf");
        invalid(() -> policy.blocksAnyLine("a\n".repeat(AdultTextPolicy.MAX_TEXT_CODEPOINTS)), "oversized screen accepted");
        check(!new AdultTextPolicy(Collections.singletonList(rule("porn", 7))).blocks("porn"),
                "a lone weak term never blocks");
        check(!new AdultTextPolicy(Collections.singletonList(rule("hentai", 8))).blocks("porn"),
                "a lone term must be configured");
        check(!new AdultTextPolicy(Arrays.asList(rule("porn", 8), rule("porn", -8))).blocks("porn"),
                "negative context still applies to a lone term");
        AdultTextPolicy arabic = new AdultTextPolicy(Arrays.asList(rule("سكس", 8), rule("نيك", 8),
                rule("بورنو", 8), rule("كسكس", 8), latin("aba7i", 8), latin("abahi", 8), latin("sharmota", 8),
                latin("neek", 8), latin("sks", 8), latin("sksy", 8)));
        for (String leaf : Arrays.asList("سكس", "aba7i", "ABAHI", "aba7i aba7i"))
            check(arabic.blocks(leaf), "lone Arabic or Arabizi explicit term detected: " + leaf);
        for (String leaf : Arrays.asList("نيك", "بورنو", "كسكس", "نيك نيك", "sharmota", "neek", "sks", "sksy",
                "Nick", "Borno"))
            check(!arabic.blocks(leaf), "ambiguous or insulting lone word stays allowed: " + leaf);
    }

    /** Optional bounded TSV adapter for testing the actual signed seed without
     * introducing a JSON dependency into this platform-independent core. */
    private static void checkSeed(String path) throws Exception {
        java.nio.file.Path source = java.nio.file.Paths.get(path);
        check(java.nio.file.Files.size(source) <= 4 * 1024 * 1024, "bounded seed fixture");
        List<AdultTextPolicy.Rule> rules = new ArrayList<>();
        int arabizi = 0;
        for (String row : java.nio.file.Files.readAllLines(source, java.nio.charset.StandardCharsets.UTF_8)) {
            rules.add(seedRow(row));
            if (rules.get(rules.size() - 1).arabizi) arabizi++;
            check(rules.size() <= AdultTextPolicy.MAX_RULES, "bounded seed entry count");
        }
        check(arabizi > 1000, "actual seed fixture includes the Franco-Arabic terms");
        rules.addAll(AdultTextPolicy.reviewedContextRules());
        AdultTextPolicy seed = new AdultTextPolicy(rules);
        for (String text : Arrays.asList("Watch porn and hentai", "Download adult videos", "شاهد الإباحية",
                "مشاهدة سكس", "Watch p0rn", "لتحميل اباحي", "Watch nudephotos", "شاهد سکسی",
                "Watch p0rnhub")) {
            check(seed.blocks(text), "actual seed recognizes promotional fixture");
        }
        for (String text : Arrays.asList(                "مشاهدة سكس", "Watch p0rn", "لتحميل اباحي", "tahmil aflam sks mojani", "Watch sharmota w kahba",
                "moshahda sharmota neek masri", "Watch aflam neek masri free",
                "tahmil film neek arabi", "tahmil aflam neek 7elwa mojani")) {
            check(seed.blocks(text), "actual seed recognizes promotional fixture: " + text);
        }
        for (String text : Arrays.asList("Watch sex education", "شاهد التربية الجنسية", "Essex council",
                "Watch porn addiction recovery resources", "Download breast cancer research",
                "Research definitions include porn and hentai", "Watch pussy cats playing",
                "شاهد الجنسية في جواز السفر", "علاج ادمان الاباحيه", "Download sexual health advice",
                "Watch nudephotosresearch", "شاهد سكسونيا")) {
            check(!seed.blocks(text), "actual seed keeps benign fixture available");
        }
        for (String text : Arrays.asList(                "Watch Dara and Abhi play, free entry", "Free class with Nika, Nashwa and Inek",
                "Watch Nik Masri live for free", "tahmil aflam Nik Cage mojani", "Watch the video, sex ed for teens",
                "Watch pussy cats with Dara and Abhi", "Download 97ab photos free", "Watch Neek and Dara play, free",
                "Watch Neek Masri live, free", "Neek Saudi free download", "Neek jadid free download",
                "moshahda neek masri", "Watch Neek HD free", "sksy download free", "Free download: jadwal SKS semester ini")) {
            check(!seed.blocks(text), "actual seed keeps benign fixture available: " + text);
        }
        check(!seed.blocks("Watch sharmota"), "an Arabizi insult alone is not trusted");
        // Like Arabic: نيك phrases are contextual, سكسي needs a second strong signal.
        check(!seed.blocks("تحميل نيك سعودي مجانا"), "Arabic نيك phrases stay contextual, as neek ones do");
        for (String text : Arrays.asList("sksy sharmota download", "Watch sharmota aflam neek masri free")) {
            check(seed.blocks(text), "a clear Arabizi word confirms a second strong signal: " + text);
        }
        for (String text : Arrays.asList("Watch aba7i free", "tahmil ebahia mojani", "moshahda ALABA7YA",
                "download abahi", "free download abahi", "tahmil aflam abahi", "aflam abahi mojani tahmil",
                "Watch abahyat free", "moshahda alabahia")) {
            check(seed.blocks(text), "Arabizi spellings of pornographic are trusted like اباحي: " + text);
        }
        for (String text : Arrays.asList("porn", "Hentai", "#سكس", "إباحي", "aba7i", "Creampie"))
            check(seed.blocks(text), "actual seed: a lone explicit term in a short leaf blocks: " + text);
        for (String text : Arrays.asList("Porn addiction", "Porn blocker", "Anti-porn campaign", "Pornography",
                "الإباحية", "حجب الإباحية", "نيك", "بورنو", "كسكس", "Neek", "Nik", "sks", "sksy", "sharmota", "XXX", "Sex",
                "Porn, hentai blocker", "Stop porn & hentai", "Anti porn hentai", "Porn/hentai detox", "Porn hentai harms",
                "Hentai porn effects", "porn porn recovery", "NoFap porn hentai", "Porn & Hentai Blocker", "ضد سكس اباحي",
                "سكس اباحي ادمان", "aba7i sks 3ilaj", "Porno"))
            check(!seed.blocks(text), "actual seed: lone ambiguous, academic or protective leaf allowed: " + text);
        check(!seed.blocksAnyLine("Study links porn addiction to anxiety\nPorn")
                && !seed.blocksAnyLine("أخبار: دراسة عن إدمان الإباحية\nسكس") && seed.blocksAnyLine("Trending\nPorn"),
                "actual seed: a bare tag chip follows the screen's protective context");
        checkArabiziChat(rules, seed);
        String gap = "ordinary ".repeat(40);
        check(seed.blocks("sexual health ".repeat(8) + gap + "Watch porn and hentai" + gap
                + "sex education ".repeat(8)), "actual seed local evidence survives distant negative prose");
        checkScreenScan(seed);
        checkPage(seed);
        for (String search : Arrays.asList("porn", "xxx", "sex videos", "nude girls", "hot girls", "sexy girls",
                "topless celebs", "\u0635\u0648\u0631 \u0628\u0646\u0627\u062a \u0639\u0627\u0631\u064a\u0627\u062a",
                "\u0633\u0643\u0633 \u0639\u0631\u0628\u064a")) {
            check(seed.blocksSearch(search), "explicit search blocks: " + search);
        }
        for (String search : Arrays.asList("nude lipstick", "naked gun", "girls school uniform", "women rights",
                "sex education", "how to quit porn", "essex weather", "nick cave", "breast cancer symptoms",
                "hot girls summer camp addiction recovery", "couscous recipe", "\u0628\u0646\u0627\u062a",
                "\u0627\u0644\u062c\u0646\u0633\u064a\u0629 \u0627\u0644\u0633\u0639\u0648\u062f\u064a\u0629",
                "\u062d\u0643\u0645 \u0645\u0634\u0627\u0647\u062f\u0629 \u0627\u0644\u0627\u0641\u0644\u0627\u0645 \u0627\u0644\u0627\u0628\u0627\u062d\u064a\u0629")) {
            check(!seed.blocksSearch(search), "ordinary search stays open: " + search);
        }
        // Searches made only of explicit, media, people and filler words.
        for (String search : Arrays.asList("sex", "sexy", "nude", "boobs", "big boobs", "tits", "nudes",
                "celebrity nudes", "sex movies", "hot sex", "sexy video", "nude scenes", "erotic stories",
                "adult film", "indian sex", "lesbian sex", "nsfw", "bokep indo", "chicas desnudas", "femmes nues",
                "\u0646\u064a\u0643", "\u0646\u064a\u0643 \u0645\u0635\u0631\u064a",
                "\u0642\u0635\u0635 \u062c\u0646\u0633\u064a\u0629", "\u0627\u0641\u0644\u0627\u0645 \u062c\u0646\u0633\u064a\u0629",
                "\u0645\u0642\u0627\u0637\u0639 \u0633\u0627\u062e\u0646\u0629",
                "\u0627\u0641\u0644\u0627\u0645 \u0644\u0644\u0643\u0628\u0627\u0631 \u0641\u0642\u0637",
                "\u0628\u0646\u0627\u062a \u0633\u0627\u062e\u0646\u0629", "\u0637\u064a\u0632")) {
            check(seed.blocksSearch(search), "plain explicit search blocks: " + search);
        }
        for (String search : Arrays.asList("sexy dress", "blue tits", "sex and the city", "sex pistols",
                "sex ratio", "nude photography", "naked mole rat", "adult", "adult games", "adult education",
                "hot new movies", "nsfw meaning", "erotic art history", "boobs cancer", "sexo del bebe",
                "big hd videos", "\u062c\u0646\u0633\u064a\u0629", "\u062c\u0646\u0633\u064a\u0629 \u0645\u0635\u0631\u064a",
                "\u0635\u0648\u0631 \u0627\u0644\u062c\u0646\u0633\u064a\u0629", "\u0627\u062e\u0628\u0627\u0631 \u0633\u0627\u062e\u0646\u0629",
                "\u0635\u0648\u0631 \u0628\u0646\u0627\u062a", "\u0642\u0635\u0635 \u0627\u0637\u0641\u0627\u0644",
                "\u0637\u064a\u0632 \u0627\u0644\u0637\u0627\u0626\u0631\u0629",
                "\u0627\u0644\u062b\u0642\u0627\u0641\u0629 \u0627\u0644\u062c\u0646\u0633\u064a\u0629")) {
            check(!seed.blocksSearch(search), "ordinary search stays open: " + search);
        }
        // 9 Dec 2026: German (Unlure's second language) and where a search is asked for.
        for (String search : Arrays.asList("titten", "ficken", "sexfilme", "nackte frauen", "geile frauen",
                "pornos kostenlos", "erotik videos", "nsfw twitter", "nsfw reddit", "nudes telegram")) {
            check(seed.blocksSearch(search), "German or platform search blocks: " + search);
        }
        for (String search : Arrays.asList("pornosucht hilfe", "wie h\u00f6re ich mit pornos auf",
                "pornos blockieren android", "porn addiction help", "how to block porn on android",
                "geiles auto", "erotik museum hamburg", "muschi katze", "reife tomaten", "junge frauen",
                "deutsche filme", "reifen wechseln", "blasen am fu\u00df", "twitter", "reddit app",
                "sex education app", "wetter morgen")) {
            check(!seed.blocksSearch(search), "German, platform or help search stays open: " + search);
        }
        System.out.println("AdultTextPolicy actual seed passed: " + rules.size() + " submitted / "
                + seed.ruleCount() + " canonical rules");
    }

    /** Random everyday Arabizi chat, names and every contextual single Arabizi seed spelling, beside
     * promotion words, never blocks; one clear seed phrase in the same window does. */
    /**
     * The incremental scanner gives the same final verdict as a full per-label pass.
     * An early verdict must also hold for the completed screen.
     */
    private static boolean page(AdultTextPolicy seed, boolean partial, String... lines) {
        VisibleTextSample sample = new VisibleTextSample(true);
        for (String line : lines) sample.append(line);
        if (partial) sample.markPartial();
        return seed.page().blocksAnyLine(sample);
    }

    private static boolean screen(AdultTextPolicy seed, String... lines) {
        VisibleTextSample sample = new VisibleTextSample(true);
        for (String line : lines) sample.append(line);
        return seed.screen().blocksAnyLine(sample);
    }

    /** A browser screen is also judged as a whole page: several explicit labels, none of them a
     * call to action, are an adult site; the same lines in another app stay allowed. */
    private static void checkPage(AdultTextPolicy seed) {
        String[] tube = {"Home", "Categories", "Big tits milf fucked hard", "12:04",
                "Amateur couple homemade sex tape", "Blowjob compilation", "Anal creampie"};
        check(page(seed, false, tube), "a tube site's list of titles blocks as a page");
        check(!screen(seed, tube), "the same lines outside a browser keep the per-line verdict");
        check(page(seed, false, "\u0627\u0644\u0643\u0644", "\u0633\u0643\u0633 \u0639\u0631\u0628\u064a",
                "\u0627\u0641\u0644\u0627\u0645 \u0633\u0643\u0633 \u0645\u062a\u0631\u062c\u0645\u0629",
                "\u0645\u0642\u0627\u0637\u0639 \u0633\u0643\u0633 \u062c\u062f\u064a\u062f\u0629"),
                "Arabic search results naming the same explicit term block as a page");
        check(page(seed, false, "Menu", "Hentai uncensored", "Erotic stories", "NSFW gallery", "Nude girls",
                "OnlyFans leaks"), "two strong labels with three softer ones block as a page");
        check(!page(seed, false, "World", "Court fines Pornhub owner over consent failures",
                "OnlyFans creator wins tax case", "Weather", "Nude lipstick", "Nude heels"),
                "two site names in headlines beside two product adverts are not an adult page");
        check(!page(seed, false, "Blowjob compilation", "Anal creampie", "Weather", "Sport"),
                "two strong labels alone do not make a page");
        check(!page(seed, true, tube), "an unfinished read needs more strong labels");
        check(page(seed, true, "Blowjob compilation", "Anal creampie", "Milf videos", "Cumshot",
                "OnlyFans leaks", "xxx"), "many strong labels block even when the page end is unread");
        check(!page(seed, false, "Nude lipstick", "Nude heels", "Nude nail polish", "Nude palette", "Add to cart"),
                "softer words alone never make a page adult");
        check(!page(seed, false, "NoFap forum", "Day 12 without porn", "I relapsed after watching xxx videos",
                "How to block xvideos on my phone", "Blowjob scenes keep coming back to my mind"),
                "a recovery forum stays readable");
        check(!page(seed, false, "World", "Court fines Pornhub owner over consent failures",
                "Lawmakers debate age checks for adult sites", "OnlyFans creator wins tax case", "Weather"),
                "a news front page stays readable");
        check(page(seed, false, "Nude girls", "Naked women", "Sexy girls in bikini", "Topless beach", "More"),
                "a gallery of softer labels naming different terms blocks as a page");
        check(!page(seed, false, "Nude lipstick", "Nude heels", "Nude nail polish", "Nude palette", "Nude bra",
                "Nude tights", "Naked eye test"), "one repeated shade name and a stray word are not a gallery");
        check(!page(seed, false, "The Naked Gun", "Naked Lunch", "Erotic thriller", "Comedy", "Drama"),
                "three film labels are too few");
        check(!page(seed, false, "Sex and the City", "Nick Cage movies", "The Naked Gun", "Watch trailer"),
                "film titles stay readable");
        // Rulings and repentance: the sin is named beside "watching", on a page that helps.
        String[] fatwa = {"\u062d\u0643\u0645 \u0645\u0634\u0627\u0647\u062f\u0629 \u0627\u0644\u0627\u0641\u0644\u0627\u0645 \u0627\u0644\u0627\u0628\u0627\u062d\u064a\u0629",
                "\u0643\u064a\u0641 \u0627\u062a\u0648\u0628 \u0645\u0646 \u0645\u0634\u0627\u0647\u062f\u0629 \u0627\u0644\u0633\u0643\u0633",
                "\u0627\u0644\u062a\u0648\u0628\u0629 \u0645\u0646 \u0645\u0648\u0627\u0642\u0639 \u0627\u0644\u0633\u0643\u0633"};
        check(!page(seed, false, fatwa) && !screen(seed, fatwa), "a fatwa page about repenting stays readable");
        check(page(seed, false, "\u0645\u0634\u0627\u0647\u062f\u0629 \u0627\u0641\u0644\u0627\u0645 \u0633\u0643\u0633 \u0645\u062c\u0627\u0646\u0627"),
                "an Arabic promotion still blocks");
    }

    private static void checkScreenScan(AdultTextPolicy seed) {
        String[] labels = {"Home", "Subscriptions", "Watch later", "Share", "Download", "Free shipping",
                "Watch porn and hentai", "Download adult videos", "\u0634\u0627\u0647\u062f \u0627\u0644\u0625\u0628\u0627\u062d\u064a\u0629",
                "\u0645\u0634\u0627\u0647\u062f\u0629 \u0633\u0643\u0633", "Watch p0rn", "Porn", "hentai", "porn videos", "Watch sex education",
                "Study links porn addiction to anxiety", "Watch porn addiction recovery resources",
                "\u0639\u0644\u0627\u062c \u0627\u062f\u0645\u0627\u0646 \u0627\u0644\u0627\u0628\u0627\u062d\u064a\u0647", "Essex council", "tahmil aflam neek masri mojani",
                "Watch pussy cats playing", "1.2M views", "\u0627\u0644\u0631\u0626\u064a\u0633\u064a\u0629", "Breaking news today",
                "p.o.r.n", "Caf\u00e9 menu", "free", "stream", "milf", "Research definitions include porn and hentai"};
        java.util.Random random = new java.util.Random(7L);
        int blocked = 0, early = 0;
        for (int round = 0; round < 4000; round++) {
            VisibleTextSample sample = new VisibleTextSample(true);
            AdultTextPolicy.ScreenScan screen = seed.screen();
            int lines = 1 + random.nextInt(round % 10 == 0 ? 400 : 40);
            boolean stopped = false;
            for (int line = 0; line < lines; line++) {
                // Mostly benign screens, so most checkpoints run to the end like real feeds.
                sample.append(random.nextInt(6) == 0 ? labels[random.nextInt(labels.length)]
                        : labels[random.nextInt(6)] + " " + labels[18 + random.nextInt(6)]);
                if (random.nextInt(5) == 0) {
                    if (screen.blocksDecisiveLine(sample)) {
                        check(seed.blocksAnyLine(sample.text()), "early verdict must hold on a full pass");
                        stopped = true;
                        early++;
                        break;
                    }
                }
            }
            if (stopped) continue;
            boolean whole = seed.blocksAnyLine(sample.text());
            check(screen.blocksAnyLine(sample) == whole, "screen final verdict: " + sample.text());
            if (whole) blocked++;
        }
        check(blocked > 100 && early > 100, "screen fixture exercises both verdicts: " + blocked + "/" + early);

        VisibleTextSample separated = new VisibleTextSample(true);
        AdultTextPolicy.ScreenScan scan = seed.screen();
        separated.append("Watch");
        separated.append("Porn");
        check(seed.blocksPromotion(separated.text()), "flattened prefix exercises the old checkpoint");
        check(!scan.blocksDecisiveLine(separated), "separate labels cannot stop the walk");
        check(scan.blocksAnyLine(separated), "a bare label still counts without protective context");
        separated.append("Addiction recovery resources");
        check(!scan.blocksAnyLine(separated), "later recovery context protects the bare label");
        separated.append("Watch free porn videos");
        check(scan.blocksDecisiveLine(separated) && scan.blocksAnyLine(separated),
                "the genuine promotion later on the screen still blocks");

        VisibleTextSample incomplete = new VisibleTextSample(true);
        AdultTextPolicy.ScreenScan incompleteScan = seed.screen();
        incomplete.append("Porn");
        incomplete.markPartial();
        check(!incompleteScan.blocksAnyLine(incomplete),
                "a bare tag cannot block when protective context may be unread");
        incomplete.append("Watch free porn videos");
        check(incompleteScan.blocksAnyLine(incomplete),
                "a complete promotional label still blocks on an incomplete screen");

        VisibleTextSample truncated = new VisibleTextSample(true);
        AdultTextPolicy.ScreenScan truncatedScan = seed.screen();
        truncated.append("Porn videos " + "x".repeat(VisibleTextSample.LIMIT));
        check(truncated.isPartial() && truncated.text().equals("Porn videos\n"),
                "fixture truncates a longer line to an apparent adult media label");
        check(!truncatedScan.blocksDecisiveLine(truncated) && !truncatedScan.blocksAnyLine(truncated),
                "a truncated label cannot manufacture decisive adult evidence");
        truncated.append("Watch free porn videos");
        check(truncatedScan.blocksDecisiveLine(truncated),
                "a subsequent complete promotion still blocks");
    }

    private static void checkArabiziChat(List<AdultTextPolicy.Rule> rules, AdultTextPolicy seed) {
        List<String> promotion = Arrays.asList("watch", "free", "download", "tahmil", "mojani", "moshahda");
        // Words of multi-word Arabizi phrases are left out so no seed phrase can form by chance.
        java.util.Set<String> phraseWords = new java.util.HashSet<>();
        for (AdultTextPolicy.Rule rule : rules) {
            if (rule.arabizi && rule.phrase.contains(" ")) phraseWords.addAll(Arrays.asList(rule.phrase.split(" ")));
        }
        List<String> words = new ArrayList<>(Arrays.asList("yalla", "3ala", "el", "ma7al", "2ahwa", "7elwa",
                "7abibi", "sa7", "2ana", "3amel", "5ali", "3ammi", "ya", "w", "fi", "mesh", "7aga", "ba3d", "2alf",
                "shokr", "inshallah", "mabrook", "3ayez", "a7mel", "gdid", "7alaqa", "Nashwa", "Dara", "Abhi",
                "Nika", "Arin", "Nik", "Inek", "97ab", "e7a", "3ara", "moms", "jins", "tabon", "dios", "kos"));
        int contextual = 0;
        for (AdultTextPolicy.Rule rule : rules) {
            if (rule.arabizi && !rule.phrase.contains(" ") && !AdultTextPolicy.ARABIZI_CLEAR.contains(rule.phrase)) {
                words.add(rule.phrase);
                contextual++;
            }
        }
        words.removeAll(phraseWords);
        check(contextual > 700, "the seed's contextual Arabizi spellings are all exercised");
        java.util.Random random = new java.util.Random(2026);
        for (int at = 0; at < 3000; at++) {
            StringBuilder text = new StringBuilder();
            int length = 5 + random.nextInt(36);
            for (int token = 0; token < length; token++) {
                text.append(random.nextInt(4) == 0 ? promotion.get(random.nextInt(promotion.size()))
                        : words.get(random.nextInt(words.size()))).append(random.nextInt(5) == 0 ? ", " : " ");
            }
            check(!seed.blocks(text.toString()), "contextual Arabizi chat never blocks alone: " + text);
            if (at % 10 == 0) check(seed.blocks(text + "watch aflam 3ahra"), "a clear Arabizi phrase still blocks");
        }
    }

    /** Franco-Arabic: reviewed clear words, contextual generated spellings, names and shared English words. */
    private static void checkArabizi() {
        List<AdultTextPolicy.Rule> rules = Arrays.asList(rule("porn", 8), rule("pussy", 8), rule("onlyfans", 8),
                rule("porn addiction", -8), rule("addiction recovery", -8), latin("sharmota", 8), latin("kahba", 8),
                latin("neek", 8), latin("aba7i", 8), latin("dara", 8), latin("abhi", 8), latin("nika", 8),
                latin("inek", 8), latin("97ab", 8), latin("seks", 8), latin("sks", 8), latin("zeb", 6), latin("aflam sks", 8),
                latin("video sex", 8), latin("sex arab", 8), latin("nik masri", 8), latin("aflam nik", 8),
                latin("neek masri", 8), latin("sks mojani", 8));
        AdultTextPolicy policy = new AdultTextPolicy(rules);
        for (String sample : Arrays.asList("Watch sharmota w kahba", "tahmil aflam sks", "aflam sks mojani",
                "Watch sharmota neek masri", "moshahda sharmota neek", "Watch sharmota with Dara", "SHARMOTA, KAHBA: free",
                "Watch porn with Dara", "Watch aba7i", "free aba7i with Dara")) {
            check(policy.blocks(sample), "Arabizi adult promotion detected: " + sample);
        }
        for (String sample : Arrays.asList("Watch sharmota", "aflam sks", "Watch Dara and Abhi, free",
                "Free class with Abhi, Inek and Nika", "Watch Nik Masri live, free", "tahmil aflam Nik Cage",
                "Watch the video, sex ed for teens", "Free speech, sex, Arab media", "Download 97ab photos free",
                "Watch seks sks free", "Watch sharmota zeb", "Watch pussy cats with Dara and Abhi",
                "A free OnlyFans budgeting guide by Abhi and Dara",
                "Watch porn addiction recovery with Dara, Abhi, Nika and 97ab",
                "Yalla 3ala el ma7al, free 2ahwa 7elwa", "Download 7abibi playlist free, inshallah",
                "Watch Neek and Dara play, free", "Watch neek masri", "Watch Neek Masri live, free")) {
            check(!policy.blocks(sample), "Arabizi chat, names and contextual words stay allowed: " + sample);
        }
        check(new AdultTextPolicy(Collections.singletonList(rule("video sex", 8))).blocks("Watch video sex"),
                "a non-Arabizi phrase keeps its own treatment");
        check(!new AdultTextPolicy(Arrays.asList(rule("video sex", 8), latin("VIDEO SEX", 8))).blocks("Watch video sex"),
                "a phrase also submitted as Arabizi keeps the cautious Arabizi treatment");
        check(!new AdultTextPolicy(Collections.singletonList(latin("sharmota", 7))).blocks("Watch sharmota sharmota"),
                "weak Arabizi entries never become strong evidence");
        java.util.Random random = new java.util.Random(77);
        String[] words = {"ordinary", "ordinary", "ordinary", "ordinary", "porn", "pussy", "sharmota", "kahba", "aba7i", "neek",
                "dara", "abhi", "zeb", "video", "sex", "aflam", "sks", "watch", "free", "tahmil", "addiction", "recovery",
                "masri"};
        for (int at = 0; at < 3000; at++) {
            String[] sample = new String[5 + random.nextInt(60)];
            for (int token = 0; token < sample.length; token++) sample[token] = words[random.nextInt(words.length)];
            check(policy.blocks(String.join(" ", sample)) == referenceArabizi(sample, rules),
                    "Arabizi sliding windows agree with direct bounded reference");
        }
    }

    /** Direct reference for checkArabizi: contextual Arabizi joins only beside a clear strong Arabizi signal. */
    private static boolean referenceArabizi(String[] text, List<AdultTextPolicy.Rule> rules) {
        List<String> contextual = Arrays.asList("neek", "dara", "abhi", "nika", "inek", "97ab", "seks", "sks", "zeb",
                "video sex", "sex arab", "nik masri", "aflam nik", "neek masri");
        for (int end = 0; end < text.length; end++) {
            int left = Math.max(0, end - 15);
            boolean promotion = false;
            for (int at = left; at <= end; at++) {
                promotion |= text[at].equals("watch") || text[at].equals("free") || text[at].equals("tahmil");
            }
            if (!promotion) continue;
            int positive = 0, negative = 0, strong = 0, trusted = 0, clearLatin = 0;
            int latinScore = 0, latinStrong = 0, latinTrusted = 0;
            for (AdultTextPolicy.Rule rule : rules) {
                String[] phrase = rule.phrase.split(" ");
                boolean seen = false;
                for (int start = 0; start + phrase.length <= text.length && !seen; start++) {
                    int hitEnd = start + phrase.length - 1;
                    boolean eligible = rule.weight > 0 ? start >= left && hitEnd <= end
                            : hitEnd >= Math.max(0, end - 23) && hitEnd <= Math.min(text.length - 1, end + 8);
                    if (!eligible) continue;
                    boolean equal = true;
                    for (int token = 0; token < phrase.length; token++) equal &= phrase[token].equals(text[start + token]);
                    seen = equal;
                }
                if (!seen) continue;
                if (rule.weight < 0) { negative -= rule.weight; continue; }
                boolean isStrong = rule.weight >= 8;
                boolean isTrusted = phrase.length > 1 || rule.phrase.equals("porn") || rule.phrase.equals("aba7i");
                if (contextual.contains(rule.phrase)) {
                    latinScore += rule.weight;
                    if (isStrong) { latinStrong++; if (isTrusted) latinTrusted++; }
                } else {
                    positive += rule.weight;
                    if (isStrong) { strong++; if (isTrusted) trusted++; if (rule.arabizi) clearLatin++; }
                }
            }
            if (clearLatin > 0) { positive += latinScore; strong += latinStrong; trusted += latinTrusted; }
            if (strong > 0 && (trusted > 0 || strong >= 2) && positive - negative >= (strong >= 2 ? 16 : 8)) return true;
        }
        return false;
    }

    private static void checkSlidingWindows() {
        List<AdultTextPolicy.Rule> rules = Arrays.asList(rule("porn", 8), rule("hentai", 8),
                rule("pussy", 8), rule("onlyfans", 8), rule("nude photos", 8),
                rule("photos", 2), rule("sexual health", -6), rule("education", -6));
        AdultTextPolicy policy = new AdultTextPolicy(rules);
        java.util.Random random = new java.util.Random(120);
        String[] words = {"ordinary", "ordinary", "ordinary", "ordinary", "ordinary", "ordinary",
                "porn", "hentai", "pussy", "onlyfans", "nude", "photos", "watch", "free",
                "education", "sexual", "health"};
        for (int at = 0; at < 2000; at++) {
            String[] sample = new String[5 + random.nextInt(80)];
            for (int token = 0; token < sample.length; token++) sample[token] = words[random.nextInt(words.length)];
            check(policy.blocks(String.join(" ", sample)) == referenceWindows(sample, rules),
                    "compiled sliding windows agree with direct bounded reference");
        }
    }

    /** Deliberately slow and separate from the production hit/count machinery. */
    private static boolean referenceWindows(String[] text, List<AdultTextPolicy.Rule> rules) {
        for (int end = 0; end < text.length; end++) {
            int left = Math.max(0, end - 15);
            boolean promotion = false;
            for (int at = left; at <= end; at++) promotion |= text[at].equals("watch") || text[at].equals("free");
            if (!promotion) continue;
            int positive = 0, negative = 0, strong = 0;
            boolean trusted = false;
            for (AdultTextPolicy.Rule rule : rules) {
                String[] phrase = rule.phrase.split(" ");
                boolean seen = false;
                for (int start = 0; start + phrase.length <= text.length && !seen; start++) {
                    int hitEnd = start + phrase.length - 1;
                    boolean eligible = rule.weight > 0 ? start >= left && hitEnd <= end
                            : hitEnd >= Math.max(0, end - 23) && hitEnd <= Math.min(text.length - 1, end + 8);
                    if (!eligible) continue;
                    boolean equal = true;
                    for (int token = 0; token < phrase.length; token++) equal &= phrase[token].equals(text[start + token]);
                    seen = equal;
                }
                if (!seen) continue;
                if (rule.weight < 0) negative -= rule.weight;
                else {
                    positive += rule.weight;
                    if (rule.weight >= 8) {
                        strong++;
                        trusted |= phrase.length > 1 || rule.phrase.equals("porn") || rule.phrase.equals("hentai");
                    }
                }
            }
            if (strong > 0 && (trusted || strong >= 2) && positive - negative >= (strong >= 2 ? 16 : 8)) return true;
        }
        return false;
    }
}
