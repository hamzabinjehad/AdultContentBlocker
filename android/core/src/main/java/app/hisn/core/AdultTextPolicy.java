package app.hisn.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Bounded, local adult-promotion classification for an explicitly selected text surface.
 *
 * Unlike user-selected literal rules, a word such as "sex" or a single ambiguous
 * seed term does not itself block. A 16-token window needs promotional wording
 * and a reviewed explicit term/strong phrase or two distinct strong signals.
 * Complete two-word explicit media labels can supply that intent without a verb, and so
 * can a short leaf of up to three words that are all lone explicit terms ("porn",
 * "#hentai", "سكس"), unless a protective word or negative phrase such as "porn addiction"
 * appears anywhere on the same screen ({@link #blocksAnyLine}).
 * Signed negative context subtracts evidence only within eight tokens of that
 * window; distant medical prose cannot cancel a separate promotional cluster.
 * Punctuated ("p.o.r.n") or separated ("p o r n", "p/o/r/n") spellings are joined
 * only as a whole run that spells a configured strong explicit term.
 * A few Arabic terms are also a common name, place or food. Any hit containing one,
 * including seed phrases such as "watch X", only adds evidence beside another
 * distinct unambiguous strong signal in the same window.
 * Franco-Arabic (Arabizi, "ar-latn") seed terms use the same rules. Most of its single
 * words are generated spellings that are also everyday chat ("97ab" is Gulf "friends"),
 * Hinglish ("abhi"), Turkish ("inek") or names ("Dara", "Nika"), so only a reviewed
 * list of single words counts as clear; every other one is contextual. A phrase made
 * only of words English also uses ("video sex", "sex arab") is contextual too, and so
 * is one holding the names "nik" or "neek", as نيك phrases are. As with the Arabic
 * اباحي, only the spellings of "pornographic" (aba7i, abahi, ebahia, ...) are trusted
 * alone; other clear single words (sharmota, sksy) need a second strong signal. Contextual Arabizi evidence joins a window only beside a clear Arabizi signal,
 * so names in English text cannot add up against "pussy cats" or recovery context.
 * This is not an image classifier or a guarantee of detecting all adult text.
 * The immutable policy never stores, logs or sends submitted text anywhere.
 */
public final class AdultTextPolicy {
    public static final int MAX_RULES = 8192;
    public static final int MAX_RULE_CODEPOINTS = 128;
    public static final int MAX_TEXT_CODEPOINTS = 65536;
    private static final int MAX_PHRASE_TOKENS = 8;
    private static final int WINDOW = 16;
    private static final int CONTEXT = 8;
    private static final int STRONG_WEIGHT = 8;

    /** A signed seed entry; negative weights describe specific benign context. */
    public static final class Rule {
        public final String phrase;
        public final int weight;
        /** A Franco-Arabic (Arabizi, seed language "ar-latn") entry; see the class notes. */
        public final boolean arabizi;

        public Rule(String phrase, int weight) { this(phrase, weight, false); }

        public Rule(String phrase, int weight, boolean arabizi) {
            if (phrase == null || weight == 0 || weight < -100 || weight > 100) {
                throw new IllegalArgumentException("Invalid adult-text rule");
            }
            this.phrase = phrase;
            this.weight = weight;
            this.arabizi = arabizi;
        }
    }

    /** Reviewed app-side context, separate from the signed vocabulary asset. */
    public static List<Rule> reviewedContextRules() {
        return Collections.unmodifiableList(Arrays.asList(new Rule("porn addiction", -8),
                new Rule("addiction recovery", -8), new Rule("علاج ادمان الاباحيه", -8),
                new Rule("porn blocker", -8), new Rule("pornography blocker", -8),
                new Rule("adult content blocker", -8), new Rule("porn blocking", -8),
                new Rule("blocking porn", -8), new Rule("blocking pornography", -8),
                new Rule("quit porn", -8), new Rule("quit pornography", -8),
                new Rule("quitting porn", -8), new Rule("quitting pornography", -8),
                new Rule("stop watching porn", -8), new Rule("stop watching pornography", -8),
                new Rule("حجب الاباحيه", -8), new Rule("حظر الاباحيه", -8),
                // A ruling or a question about repenting names the sin beside "watching": a
                // fatwa page, not an invitation. No adult site words itself this way.
                new Rule("حكم مشاهده", -8), new Rule("التوبه من", -8),
                new Rule("اتوب من", -8), new Rule("كيف اتوب", -8), new Rule("تحريم مشاهده", -8)));
    }

    private static final Set<String> EXPLICIT = immutableSet("porn", "porno", "pornography",
            "pornographic", "hentai", "blowjob", "cumshot", "creampie", "gangbang",
            "handjob", "pornhub", "xvideos", "redtube", "youporn", "brazzers",
            "camgirl", "camgirls", "sexcam", "livesex", "sexchat", "milf", "buttplug",
            "titties", "deepthroat", "اباحي", "اباحيه", "اباحيات", "بورنو", "سكس",
            "سكسي", "سكسيه", "سيكس", "سكساوي", "نيك");
    // Explicit terms that mark adult content even alone in a short leaf. Not "pornography" or
    // "pornographic", which name the subject in encyclopedia headings, law and research.
    // "porno" is left out too: it is the generic noun in Spanish, Italian and German news and
    // the title of Irvine Welsh's novel; "Porno videos" and promotion still block.
    private static final Set<String> LONE = immutableSet("porn", "hentai", "blowjob", "cumshot",
            "creampie", "gangbang", "handjob", "اباحي", "اباحيه", "سكس");
    private static final int LONE_TOKENS = 3;
    // Words that mark a screen as about quitting, blocking, treating or studying adult content.
    // Any of them (or a configured negative phrase) on a screen stops a bare term from blocking
    // alone; a promotion still blocks. Specific words only, not "stop", "ban" or "block", which
    // are ordinary player and chat buttons.
    private static final Set<String> PROTECTIVE = immutableSet("anti", "against", "quit", "quitting",
            "blocker", "blockers", "blocking", "addiction", "addicted", "addict", "recovery", "recovering",
            "relapse", "detox", "nofap", "harms", "therapy", "research", "awareness", "accountability",
            "ضد", "ادمان", "علاج", "حجب", "حظر", "مكافحه", "تعافي", "اقلاع", "اضرار", "توعيه",
            "edman", "idman", "2edman", "3ilaj", "3elaj", "3laj",
            // 8 Dec 2026: searches for help that the words above missed and the rule blocked
            // ("how to block porn on android", "why is porn so addictive", "كيف اترك الاباحية").
            // The results page is still judged by meaning and pictures, so these only keep a
            // search for help from being stopped before it is made.
            "addictive", "block", "stop", "stopping", "effects", "affects", "effect", "affect",
            "harm", "harmful", "dangers", "documentary", "exploitation", "trafficking", "haram",
            "ترك", "اترك", "تركت", "التخلص", "توبه", "التوبه", "مخاطر", "حرام",
            // 9 Dec 2026: German, now that the German terms are read (Unlure's second language).
            // Folded as the tokens are: "höre auf" is "hore auf", "süchtig" is "suchtig".
            "hilfe", "selbsthilfe", "sucht", "suchtig", "pornosucht", "pornografiesucht", "sexsucht",
            "aufhoren", "aufhoeren", "hore", "horen", "blockieren", "sperren", "entzug", "loskommen",
            "loswerden", "schadlich", "schaden", "gefahren", "therapie", "ruckfall", "abstinenz");
    // Canonical tokens that are also Nick, Borno (Nigeria), Bourne, couscous or taboon
    // bread; كسكس and كسكسي otherwise fold to the prefix ك plus سكس/سكسي. Two of these
    // never confirm each other ("Nick Bourne" is a name). Latin "nik" and "neek" (niek, neik)
    // are the names Nik and Neek, and spell the ambiguous نيك, so seed phrases holding them
    // ("neek masri", "aflam neek") stay contextual like "نيك سعودي".
    private static final Set<String> AMBIGUOUS = immutableSet("نيك", "بورنو", "بورن", "كسكس", "كسكسي", "طابون",
            "nik", "neek", "niek", "neik");
    // Reviewed two-word Arabizi phrases where the ambiguous "neek" is the head's
    // object, not a person's name: "aflam neek" / "film neek". They are clear
    // evidence even though "neek" alone, "neek masri" and "Neek HD" stay
    // contextual; the controls "Watch Neek Masri live, free" and
    // "tahmil aflam Nik Cage mojani" therefore keep their verdict.
    private static final Set<String> REVIEWED_ARABIZI_CLEAR = immutableSet("aflam neek", "film neek");
    // The seed's spellings of "pornographic" (Arabic اباحي, اباحيه) with 7 or h, trusted alone like them.
    private static final Set<String> ARABIZI_EXPLICIT = immutableSet("aba7i", "aba7ia", "aba7iat", "aba7ih",
            "aba7it", "aba7y", "aba7ya", "aba7yat", "aba7yh", "aba7yt", "aba7e", "aba7ea", "aba7eat", "aba7eh",
            "aba7et", "alaba7ia", "alaba7ih", "alaba7ya", "alaba7yh", "alaba7ea", "alaba7eh", "abahi", "abahia",
            "abahiat", "abahih", "abahit", "abahy", "abahya", "abahyat", "abahyh", "abahyt", "abahe", "abahea",
            "abaheat", "abaheh", "abahet", "alabahia", "alabahih", "alabahya", "alabahyh", "alabahea", "alabaheh",
            "ebahia", "ebahiya", "ibahia", "ibahiya");
    // Reviewed Arabizi spellings with no everyday meaning: whore, porn(ographic), fucked,
    // prostitution, sexy (سكسي: sksy, sksi; not "sks", which is also Indonesian university
    // credits and a rifle). The seed's other ~800 generated single words stay contextual,
    // neek among them. Package-visible for tests.
    static final Set<String> ARABIZI_CLEAR = union(ARABIZI_EXPLICIT, "sharmota", "sharmoot", "sharameet",
            "shrmota", "shrmuta", "shrmot", "shrmut", "shramit", "shrmo6a", "shrm6a", "kahba", "kahbat",
            "gahba", "3ahra", "3ahira", "3ahrat", "3aherat", "arabsex", "sexarab", "sksarab", "mtnak", "mtnaka",
            "d3ara", "da3ara", "mnyok", "mnyuk", "sksy", "sksi", "sksya", "sksia", "sksyh", "sksih");
    // Latin words with ordinary English use, or common surnames. An Arabizi phrase made
    // only of these ("video sex", "sex arab", "sour sex") is contextual.
    private static final Set<String> ARABIZI_SHARED = immutableSet("sex", "film", "video", "sour", "soar",
            "arab", "arabi", "saudi", "masri", "masry", "souri", "hd", "massage", "aryan");
    private static final Set<String> PROMOTION = immutableSet("watch", "download", "stream",
            "streaming", "free", "شاهد", "مشاهده", "تحميل", "تنزيل", "مجانا", "مجاني",
            "tahmil", "ta7mil", "mojani", "majani", "majanan", "moshahda", "mushahada");
    private static final String[] PREFIXES = {"وبال", "فبال", "وال", "بال", "فال", "كال",
            "لل", "ال", "و", "ف", "ب", "ك", "ل"};
    private final Trie index = new Trie();
    private final List<Entry> entries;
    private final Map<String, Entry> singleWords;

    public AdultTextPolicy(Iterable<Rule> rules) {
        if (rules == null) throw new IllegalArgumentException("Missing adult-text rules");
        Map<String, Integer> weights = new LinkedHashMap<>();
        Set<String> arabizi = new HashSet<>();
        int submitted = 0;
        for (Rule rule : rules) {
            if (rule == null || ++submitted > MAX_RULES) {
                throw new IllegalArgumentException("Too many or invalid adult-text rules");
            }
            if (rule.phrase.codePointCount(0, rule.phrase.length()) > MAX_RULE_CODEPOINTS) {
                throw new IllegalArgumentException("Adult-text phrase too long");
            }
            String phrase = canonical(rule.phrase);
            if (phrase.isEmpty() || phrase.codePointCount(0, phrase.length()) > MAX_RULE_CODEPOINTS) {
                throw new IllegalArgumentException("Invalid normalized adult-text phrase");
            }
            if (phrase.split(" ").length > MAX_PHRASE_TOKENS) {
                throw new IllegalArgumentException("Too many words in adult-text phrase");
            }
            // Compiler aliases can canonicalize to the same phrase. Never let
            // duplicates inflate evidence or turn conflicting context positive.
            Integer old = weights.get(phrase);
            if (old == null) weights.put(phrase, rule.weight);
            else if (old < 0 || rule.weight < 0) weights.put(phrase, Math.min(old, rule.weight));
            else weights.put(phrase, Math.max(old, rule.weight));
            // A phrase also submitted as Arabizi keeps the more cautious Arabizi treatment.
            if (rule.arabizi) arabizi.add(phrase);
        }
        List<Entry> compiled = new ArrayList<>();
        Map<String, Entry> singles = new HashMap<>();
        for (Map.Entry<String, Integer> rule : weights.entrySet()) {
            String[] words = rule.getKey().split(" ");
            Entry entry = new Entry(compiled.size(), rule.getKey(), words, rule.getValue(),
                    arabizi.contains(rule.getKey()));
            compiled.add(entry);
            Trie branch = index;
            for (String word : words) branch = branch.children.computeIfAbsent(word, unused -> new Trie());
            branch.entry = entry;
            if (words.length == 1) singles.put(rule.getKey(), entry);
        }
        // A phrase also matches its no-space spelling: "nudephotos" is one
        // token, so an exact phrase trie alone would miss it. The alias points
        // at the SAME Entry, preserving its weight, ambiguity flag and window
        // counting; it never overrides a real single-word rule.
        Map<String, Entry> aliases = new HashMap<>();
        for (Entry entry : compiled) {
            String[] words = entry.phrase.split(" ");
            if (words.length < 2) continue;
            StringBuilder glued = new StringBuilder();
            boolean letters = true;
            for (String word : words) {
                for (int at = 0; at < word.length();) {
                    int point = word.codePointAt(at);
                    at += Character.charCount(point);
                    if (!Character.isLetterOrDigit(point)) { letters = false; break; }
                    glued.appendCodePoint(point);
                }
                if (!letters) break;
            }
            if (!letters) continue;
            String alias = glued.toString();
            if (alias.isEmpty() || alias.codePointCount(0, alias.length()) > MAX_RULE_CODEPOINTS
                    || singles.containsKey(alias) || aliases.containsKey(alias)) continue;
            Trie branch = index.children.get(alias);
            if (branch != null && branch.entry != null) continue;
            if (branch == null) {
                branch = new Trie();
                index.children.put(alias, branch);
            }
            branch.entry = entry;
            aliases.put(alias, entry);
            singles.put(alias, entry);
        }
        entries = Collections.unmodifiableList(compiled);
        singleWords = Collections.unmodifiableMap(singles);
    }

    public int ruleCount() { return entries.size(); }

    /** Classify a bounded sample. Oversized input is rejected, never silently truncated. */
    public boolean blocks(String input) {
        String[] tokens = tokens(input);
        return tokens != null && judge(tokens, true);
    }

    /** Classify one event label before the full screen has been read. A call to action and a
     * reviewed clear or strong signal are still required, so this can block a "Watch free porn"
     * label immediately; a bare explicit label ("Porn") waits for {@link #blocksAnyLine}, which
     * knows whether another line on the screen names protective context. */
    public boolean blocksPromotion(String input) {
        String[] tokens = tokens(input);
        if (tokens == null) return false;
        boolean promotion = false;
        for (String token : tokens) {
            if (isPromotion(token)) { promotion = true; break; }
        }
        return promotion && judge(tokens, false);
    }

    /** Classify each line of a screen sample (one visible label per line) on its own, as
     * {@link #blocks} does, so unrelated medical or news wording never exempts an adult
     * promotion elsewhere. A bare explicit term ("Porn", "سكس") counts as a label only when
     * no line on the screen names protective context: a "Porn" tag chip beside the headline
     * "Study links porn addiction to anxiety" is not a call to action. */
    public boolean blocksAnyLine(String sample) {
        if (sample == null || sample.isEmpty()) return false;
        checkLength(sample, "Adult-text sample exceeds inspection limit");
        String[] lines = sample.split("\n");
        String[][] tokens = new String[lines.length][];
        boolean lone = true;
        for (int at = 0; at < lines.length; at++) {
            tokens[at] = tokens(lines[at]);
            if (tokens[at] != null && protective(tokens[at])) lone = false;
        }
        for (String[] line : tokens) if (line != null && judge(line, lone)) return true;
        return false;
    }

    /** Longest search query judged by {@link #blocksQuery}; a longer one is prose, not a query. */
    public static final int QUERY_TOKENS = 6;
    /** Promotion token a query is judged with: a search is itself a request to find and watch. */
    private static final String[] QUERY_REQUEST = {"watch"};

    /**
     * Classify a search query typed into an app's own search box (Telegram's, for example).
     * Typing a query is the call to action, so a query blocks when it would block as "watch …",
     * or when a short query names a strong, unambiguous adult term on its own ("xxx",
     * "onlyfans", "شرموطه"). A query naming recovery, blocking or another protective context
     * ("porn addiction help") never blocks, and the ambiguous words (Nick, Borno, couscous)
     * still need clear evidence beside them.
     */
    public boolean blocksQuery(String query) { return blocksRequest(query, QUERY_TOKENS); }

    // Who a picture search is for. Beside a softer term these make the search explicit:
    // "nude girls", "صور بنات عاريه"; "nude lipstick" and "topless tower" name no one.
    private static final Set<String> PEOPLE = immutableSet("girl", "girls", "woman", "women", "teen", "teens",
            "babe", "babes", "wife", "wives", "milfs", "boys", "men", "celebs", "celebrities", "actress", "actresses",
            "بنات", "بنت", "نساء", "فتيات", "فتاه", "حريم", "ممثلات", "ممثله");
    private static final int SEARCH_SOFT_WEIGHT = 6;

    /**
     * Classify the search phrase of a browser's results page. Everything {@link #blocksQuery}
     * blocks, and also a short search pairing a softer term with the people it is asked of
     * ("nude girls", "hot girls", "topless celebs"): the results are pictures. Protective
     * searches never block.
     */
    public boolean blocksSearch(String query) {
        if (blocksQuery(query)) return true;
        String[] tokens = tokens(query);
        if (tokens == null || tokens.length > QUERY_TOKENS) return false;
        // Before the protective check: the signed list counts "جنسيه" (nationality) as protective,
        // and no protective word is in the sets this reads, so a recovery search never passes it.
        if (plainExplicitSearch(tokens)) return true;
        if (protective(tokens)) return false;
        boolean people = false, soft = false;
        for (int start = 0; start < tokens.length; start++) {
            if (inSet(PEOPLE, tokens[start])) people = true;
            Trie branch = index;
            for (int end = start; end < Math.min(tokens.length, start + MAX_PHRASE_TOKENS); end++) {
                branch = branch.children.get(tokens[end]);
                if (branch == null) break;
                Entry entry = branch.entry;
                if (entry != null && entry.weight >= SEARCH_SOFT_WEIGHT && !ambiguous(tokens[start], entry)) soft = true;
            }
        }
        return people && soft;
    }

    // Words a search is made of when it asks for adult pictures or films and nothing else.
    // The signed list holds most of these back as ambiguous in prose ("sex" education, "nude"
    // lipstick, the name Nick); a search of only these words has no such reading.
    private static final Set<String> SEARCH_EXPLICIT = immutableSet("sex", "sexy", "nude", "nudes", "naked",
            "boobs", "tits", "titties", "nsfw", "erotica", "striptease", "camgirl", "camgirls", "bokep",
            "sexo", "sexe", "desnudas", "desnudos", "nues", "nackte", "nackt",
            "نيك", "طيز", "كس", "زب", "بورنو", "سكسي");
    // These need a media or people word beside them: "جنسيه" alone is nationality, "adult" an age.
    private static final Set<String> SEARCH_EXPLICIT_WITH = immutableSet("adult", "erotic",
            // German: "geile frauen", "erotik videos", "muschi bilder"; "geiles auto" and a cat
            // called Muschi name no media or people.
            "geil", "geile", "geilen", "erotik", "erotisch", "erotische", "muschi",
            "جنسيه", "جنسي", "ساخن", "ساخنه", "للكبار");
    private static final Set<String> SEARCH_MEDIA = immutableSet("video", "videos", "movie", "movies", "film",
            "films", "clip", "clips", "pic", "pics", "picture", "pictures", "photo", "photos", "image", "images",
            "gif", "gifs", "scene", "scenes", "story", "stories", "chat", "cam", "cams", "tube", "fotos",
            "bilder", "bild", "filme", "geschichten",
            "افلام", "فيلم", "فلم", "مقاطع", "مقطع", "صور", "صوره", "فيديو", "فيديوهات", "قصص", "قصه", "رقص");
    private static final Set<String> SEARCH_PEOPLE = immutableSet("chicas", "mujeres", "femmes", "filles",
            "frauen", "banat", "lesbian", "lesbians", "gay", "milf", "amateur", "madchen", "maedchen", "weiber",
            "girl", "girls");
    private static final Set<String> SEARCH_FILLER = immutableSet("free", "hd", "hot", "online", "best", "new",
            "watch", "download", "full", "live", "big", "huge", "homemade", "desi", "indian", "indo", "arab",
            "arabic", "egyptian", "turkish", "celebrity", "celeb", "leaked", "leaks",
            "kostenlos", "gratis", "deutsch", "deutsche", "junge", "reife",
            // Where it is asked for: "nsfw twitter", "nudes telegram", "sexy tiktok accounts".
            "twitter", "reddit", "tumblr", "telegram", "discord", "tiktok", "instagram", "snapchat",
            "subreddit", "subreddits", "account", "accounts", "site", "sites", "app", "apps", "فقط", "عربي", "مصري", "سعودي", "خليجي", "مغربي", "لبناني",
            "سوري", "عراقي", "تونسي", "جزائري", "تركي", "هندي", "اجنبي", "مترجم", "شرقي", "جديد", "مشاهده", "تحميل");

    /** A short search made only of explicit, media, people and filler words, with an explicit one:
     * "sex videos", "boobs", "قصص جنسيه", "نيك مصري". One other word ("sex education", "nude
     * lipstick", "blue tits", "الجنسيه السعوديه") and it is an ordinary search. */
    private static boolean plainExplicitSearch(String[] tokens) {
        boolean explicit = false, needsCompany = false, company = false;
        for (String token : tokens) {
            if (SEARCH_EXPLICIT.contains(token)) explicit = true;
            else if (SEARCH_EXPLICIT_WITH.contains(token)) needsCompany = true;
            else if (SEARCH_MEDIA.contains(token) || PEOPLE.contains(token) || SEARCH_PEOPLE.contains(token)) company = true;
            else if (!SEARCH_FILLER.contains(token)) return false;
        }
        return explicit || needsCompany && company;
    }

    /** Longest channel, group or listing name judged by {@link #blocksName}. */
    public static final int NAME_TOKENS = 12;

    /**
     * Classify a chat, channel or group name, or one listing row, as {@link #blocksQuery} does: a
     * name is a label its owner chose, not prose. "INDONESIA 18+ PORNO VIDEO SEX, private" is
     * longer than a query and has no call to action, yet names exactly what it is. Recovery
     * groups ("Porn Addiction Recovery") stay allowed.
     */
    public boolean blocksName(String name) { return blocksRequest(name, NAME_TOKENS); }

    private boolean blocksRequest(String query, int maxTokens) {
        String[] tokens = tokens(query);
        if (tokens == null || tokens.length > maxTokens || protective(tokens)) return false;
        for (String token : tokens) if (gluedExplicit(token)) return true;
        for (int start = 0; start < tokens.length; start++) {
            Trie branch = index;
            for (int end = start; end < Math.min(tokens.length, start + MAX_PHRASE_TOKENS); end++) {
                branch = branch.children.get(tokens[end]);
                if (branch == null) break;
                if (strongAlone(tokens[start], branch.entry)) return true;
            }
            if (strongAlone(tokens[start], variant(tokens[start]))) return true;
        }
        String[] request = new String[tokens.length + QUERY_REQUEST.length];
        System.arraycopy(QUERY_REQUEST, 0, request, 0, QUERY_REQUEST.length);
        System.arraycopy(tokens, 0, request, QUERY_REQUEST.length, tokens.length);
        return judge(request, true);
    }

    // Names run words together ("PornDrive", "xxxVideos"); a token that starts with one of these
    // has no everyday reading. Not Arabic سكس, which also starts سكسونيا (Saxony), nor "sex",
    // which starts sexton and sextant.
    private static final String[] GLUED_PREFIXES = {"porn", "xxx", "hentai"};
    // Place names that happen to start the same way (Pornic, a town in Brittany).
    private static final Set<String> GLUED_PLACES = immutableSet("pornic", "pornichet");

    private static boolean gluedExplicit(String token) {
        if (GLUED_PLACES.contains(token)) return false;
        for (String prefix : GLUED_PREFIXES) {
            if (token.length() > prefix.length() + 1 && token.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean strongAlone(String token, Entry entry) {
        return entry != null && entry.weight >= STRONG_WEIGHT && !ambiguous(token, entry);
    }

    /** A new incremental judge for one growing screen sample; see {@link ScreenScan}. */
    public ScreenScan screen() { return new ScreenScan(false); }

    /** Strong label lines that make a web page adult by themselves; see {@link #page}. */
    public static final int PAGE_STRONG_LINES = 3;
    /** Strong lines needed when the end of the page was not read, so recovery wording may be unseen. */
    public static final int PAGE_STRONG_LINES_PARTIAL = 5;
    /** With this many softer lines beside them, two strong lines are enough. Three, not two: a
     * news page naming two adult sites in headlines beside two "Nude" lipstick adverts is not one. */
    public static final int PAGE_SOFT_LINES = 3;
    /** Softer lines that make a page adult with no strong line at all, when they name at least
     * {@link #PAGE_SOFT_TERMS} different terms: a picture gallery's "Nude girls", "Naked women",
     * "Sexy girls in bikini", "Topless". One word repeated (a shop's "Nude" shades) never does. */
    public static final int PAGE_SOFT_ONLY_LINES = 4;
    public static final int PAGE_SOFT_TERMS = 3;
    private static final int SOFT_WEIGHT = 5;

    /**
     * A judge for one screen of a web browser. A page is a list of labels its site chose:
     * video titles, categories, search results. Each line alone often has no call to action
     * ("Blowjob compilation", "سكس عربي", "Anal creampie") and so passes {@link #screen}, yet a
     * screen full of them is an adult site. Beside every rule of {@link #screen}, a page blocks
     * when {@link #PAGE_STRONG_LINES} short lines each name a strong, unambiguous term, or two do
     * with {@link #PAGE_SOFT_LINES} softer lines ("nude", "erotic") beside them. A protective word
     * or negative phrase anywhere on the screen (a recovery forum, a news report, a blocker's
     * page) switches this off, as it does for a bare label. Only for browsers: in a chat the same
     * lines can be three people swearing.
     */
    public ScreenScan page() { return new ScreenScan(true); }

    /** 2 for a short label naming a strong, unambiguous term, 1 for a softer one, else 0. The
     * softer terms found are added to {@code soft} when the label has no strong one. */
    private int labelEvidence(String[] tokens, Set<Entry> soft) {
        if (tokens.length > NAME_TOKENS) return 0;
        List<Entry> found = null;
        int best = 0;
        for (int start = 0; start < tokens.length; start++) {
            if (gluedExplicit(tokens[start])) return 2;
            Trie branch = index;
            for (int end = start; end < Math.min(tokens.length, start + MAX_PHRASE_TOKENS); end++) {
                branch = branch.children.get(tokens[end]);
                if (branch == null) break;
                if (strongAlone(tokens[start], branch.entry)) return 2;
                if (softAlone(tokens[start], branch.entry)) {
                    best = 1;
                    if (found == null) found = new ArrayList<>(2);
                    found.add(branch.entry);
                }
            }
            Entry variant = variant(tokens[start]);
            if (strongAlone(tokens[start], variant)) return 2;
            if (softAlone(tokens[start], variant)) {
                best = 1;
                if (found == null) found = new ArrayList<>(2);
                found.add(variant);
            }
        }
        if (found != null) soft.addAll(found);
        return best;
    }

    private static boolean softAlone(String token, Entry entry) {
        return entry != null && entry.weight >= SOFT_WEIGHT && !ambiguous(token, entry);
    }

    /**
     * One screen sample read while {@link LabelScan} is still filling it. The sample only
     * grows by whole lines. Each line is normalized once, then discarded after updating
     * the verdict. Bare terms wait for the full screen because a later label can supply
     * protective context. A clear match within one label can stop the walk immediately.
     *
     * One instance belongs to one scan.
     */
    public final class ScreenScan {
        private final boolean page;
        private int consumed, strongLines, softLines;
        private boolean decisive, loneMatch;
        private boolean protectiveLine;
        private final Set<Entry> softTerms = new HashSet<>();

        private ScreenScan(boolean page) { this.page = page; }

        /** A single label already justifies stopping, even if later labels name recovery. */
        public boolean blocksDecisiveLine(VisibleTextSample sample) {
            feed(sample);
            return decisive;
        }

        /** A bare label needs a complete screen to rule out protective context. */
        public boolean blocksAnyLine(VisibleTextSample sample) {
            feed(sample);
            if (decisive) return true;
            if (protectiveLine) return false;
            if (sample.isPartial()) return strongLines >= PAGE_STRONG_LINES_PARTIAL;
            return loneMatch || strongLines >= PAGE_STRONG_LINES
                    || (strongLines >= 2 && softLines >= PAGE_SOFT_LINES)
                    || (softLines + strongLines >= PAGE_SOFT_ONLY_LINES && softTerms.size() >= PAGE_SOFT_TERMS);
        }

        private void feed(VisibleTextSample sample) {
            if (decisive || sample.length() <= consumed) return;
            String fresh = sample.textFrom(consumed);
            int start = 0;
            for (int end = fresh.indexOf('\n'); end >= 0; end = fresh.indexOf('\n', start)) {
                if (sample.isCompleteLineAt(consumed + start)) add(fresh.substring(start, end));
                start = end + 1;
                if (decisive) break;
            }
            consumed += start;
        }

        private void add(String line) {
            String[] tokens = line.isEmpty() ? null : tokens(line);
            if (tokens == null) return;
            decisive = judge(tokens, false);
            if (!decisive && !protectiveLine) {
                protectiveLine = protective(tokens);
                if (!protectiveLine && !loneMatch && loneExplicitLabel(tokens, tokens.length)) {
                    loneMatch = judge(tokens, true);
                }
                if (page && !protectiveLine) {
                    int evidence = labelEvidence(tokens, softTerms);
                    if (evidence == 2) strongLines++;
                    else if (evidence == 1) softLines++;
                }
            }
        }
    }

    private static void checkLength(String text, String message) {
        if (text.codePointCount(0, text.length()) > MAX_TEXT_CODEPOINTS) throw new IllegalArgumentException(message);
    }

    /** Canonical tokens, or null when there is nothing to judge. */
    private String[] tokens(String input) {
        if (input == null || input.isEmpty()) return null;
        checkLength(input, "Adult-text sample exceeds inspection limit");
        if (entries.isEmpty()) return null;
        // NFKC leaves ASCII unchanged; skip the pass for the common plain-ASCII label.
        String compatible = TextFolding.ascii(input) ? input : Normalizer.normalize(input, Normalizer.Form.NFKC);
        String normalized = canonical(recoverSeparatedSpellings(recoverCompactSpellings(compatible)));
        if (normalized.isEmpty()) return null;
        // NFKC can expand compatibility characters. Bound the normalized work
        // too, rather than permitting large hidden allocation after validation.
        checkLength(normalized, "Normalized adult-text sample exceeds inspection limit");
        return normalized.split(" ");
    }

    /** Canonical tokens of one line, as every check here reads them, or null; for TelegramSearch. */
    String[] lineTokens(String line) { return tokens(line); }

    /** True when these tokens name recovery, blocking or other protective context; for TelegramSearch. */
    boolean protectiveTokens(String[] tokens) { return tokens != null && protective(tokens); }

    /** A protective word or a configured negative phrase anywhere in the tokens. */
    private boolean protective(String[] tokens) {
        for (int start = 0; start < tokens.length; start++) {
            if (inSet(PROTECTIVE, tokens[start])) return true;
            Trie branch = index;
            for (int end = start; end < Math.min(tokens.length, start + MAX_PHRASE_TOKENS); end++) {
                branch = branch.children.get(tokens[end]);
                if (branch == null) break;
                if (branch.entry != null && branch.entry.weight < 0) return true;
            }
        }
        return false;
    }

    private boolean judge(String[] tokens, boolean lone) {
        int length = tokens.length;
        boolean[] promotions = null;
        for (int at = 0; at < length; at++) {
            if (isPromotion(tokens[at])) {
                if (promotions == null) promotions = new boolean[length];
                promotions[at] = true;
            }
        }
        // A complete two-word media label is evidence without a call to action.
        // Do not apply this to substrings of research/recovery prose or generic
        // "adult" labels; configured strong terms and negative context still score.
        if (promotions == null
                && (explicitMediaLabel(tokens, length) || (lone && loneExplicitLabel(tokens, length)))) {
            promotions = new boolean[length];
            promotions[0] = true;
        }
        // Most UI labels are ordinary navigation or prose. Avoid allocating
        // per-rule scoring buffers and hit lists when no verdict is possible.
        if (promotions == null) return false;
        @SuppressWarnings("unchecked")
        List<Hit>[] hits = (List<Hit>[]) new List<?>[length];
        @SuppressWarnings("unchecked")
        List<Hit>[] starts = (List<Hit>[]) new List<?>[length];
        // Each distinct entry that was hit gets a small slot number. The window counters
        // are then sized by the hits on this label, not by the ~6,000-entry vocabulary:
        // three vocabulary-sized arrays per judged label were 72 KB of garbage each.
        Map<Entry, Integer> slots = new HashMap<>();
        for (int start = 0; start < length; start++) {
            Trie branch = index;
            for (int end = start; end < Math.min(length, start + MAX_PHRASE_TOKENS); end++) {
                branch = branch.children.get(tokens[end]);
                if (branch == null) break;
                if (branch.entry != null) record(hits, starts, slots, new Hit(branch.entry, start, end,
                        ambiguous(tokens[start], branch.entry)));
            }
            Entry variant = variant(tokens[start]);
            if (variant != null && !tokens[start].equals(variant.phrase)) {
                record(hits, starts, slots, new Hit(variant, start, start, ambiguous(tokens[start], variant)));
            }
        }
        // No configured term anywhere near: no window can hold a strong signal.
        if (slots.isEmpty()) return false;
        return classifyWindows(hits, starts, promotions, slots.size());
    }

    private boolean explicitMediaLabel(String[] tokens, int length) {
        if (length != 2) return false;
        String explicit;
        if (tokens[1].equals("videos") || tokens[1].equals("video")
                || tokens[1].equals("photos") || tokens[1].equals("images")) {
            explicit = tokens[0];
        } else if (tokens[0].equals("محتوي") || tokens[0].equals("فيديو")
                || tokens[0].equals("صور")) {
            explicit = tokens[1];
        } else return false;
        Entry entry = singleWords.get(explicit);
        if (entry == null) entry = variant(explicit);
        return entry != null && entry.weight >= STRONG_WEIGHT && EXPLICIT.contains(entry.phrase)
                && !ambiguous(explicit, entry);
    }

    /** A short leaf (a title, caption, button or search suggestion) of at most three words,
     * every one a lone explicit term, states its intent like a media label. Any other word
     * may be protective ("Porn, hentai blocker", "ضد سكس اباحي", "porn porn recovery"),
     * and only reviewed bigrams carry negative weight, so one other word is never allowed. */
    private boolean loneExplicitLabel(String[] tokens, int length) {
        if (length > LONE_TOKENS) return false;
        for (int at = 0; at < length; at++) if (!loneExplicit(tokens[at])) return false;
        return true;
    }

    private boolean loneExplicit(String token) {
        // Only the bare word: a prefixed Arabic noun (الاباحيه, السكس) is how headings and
        // headlines name the subject, so it never stands alone.
        Entry entry = singleWords.get(token);
        if (entry == null && !containsArabic(token)) entry = variant(token);
        return entry != null && entry.weight >= STRONG_WEIGHT && !ambiguous(token, entry)
                && (LONE.contains(entry.phrase) || (entry.arabizi && ARABIZI_EXPLICIT.contains(entry.phrase)));
    }

    /** The token covers a folded spelling such as كسكس; the entry covers whole phrases. */
    private static boolean ambiguous(String token, Entry entry) {
        return entry.ambiguous || AMBIGUOUS.contains(token);
    }

    private boolean classifyWindows(List<Hit>[] hits, List<Hit>[] starts, boolean[] promotions, int distinct) {
        int[] clearCounts = new int[distinct];
        int[] ambiguousCounts = new int[distinct];
        int[] negativeCounts = new int[distinct];
        // Each positive entry counts once: as clear evidence, or else as contextual
        // evidence that only joins a window already holding a clear strong signal
        // (a clear strong Arabizi signal for contextual Arabizi evidence).
        Evidence clear = new Evidence(), contextual = new Evidence(), latin = new Evidence();
        int negativeScore = 0, promotion = 0;
        // All mutations concern one bounded sliding window, never rescan the
        // vocabulary for each text position. Each hit enters/leaves once.
        for (int end = 0; end < hits.length; end++) {
            int contextEnd = Math.min(hits.length - 1, end + CONTEXT);
            int oldContextEnd = end == 0 ? -1 : Math.min(hits.length - 1, end - 1 + CONTEXT);
            for (int at = oldContextEnd + 1; at <= contextEnd; at++) {
                if (hits[at] == null) continue;
                for (Hit hit : hits[at]) if (hit.entry.weight < 0 && negativeCounts[hit.slot]++ == 0) {
                    negativeScore -= hit.entry.weight;
                }
            }
            int expiredContext = end - WINDOW - CONTEXT;
            if (expiredContext >= 0 && hits[expiredContext] != null) {
                for (Hit hit : hits[expiredContext]) if (hit.entry.weight < 0
                        && --negativeCounts[hit.slot] == 0) negativeScore += hit.entry.weight;
            }
            if (promotions[end]) promotion++;
            if (end >= WINDOW && promotions[end - WINDOW]) promotion--;
            if (hits[end] != null) for (Hit hit : hits[end]) {
                Entry entry = hit.entry;
                if (entry.weight <= 0) continue;
                Evidence context = entry.arabizi ? latin : contextual;
                if (hit.ambiguous) {
                    if (ambiguousCounts[hit.slot]++ == 0 && clearCounts[hit.slot] == 0) context.add(entry, 1);
                } else if (clearCounts[hit.slot]++ == 0) {
                    clear.add(entry, 1);
                    if (ambiguousCounts[hit.slot] > 0) context.add(entry, -1);
                }
            }
            if (end >= WINDOW && starts[end - WINDOW] != null) for (Hit hit : starts[end - WINDOW]) {
                Entry entry = hit.entry;
                Evidence context = entry.arabizi ? latin : contextual;
                if (hit.ambiguous) {
                    if (--ambiguousCounts[hit.slot] == 0 && clearCounts[hit.slot] == 0) context.add(entry, -1);
                } else if (--clearCounts[hit.slot] == 0) {
                    clear.add(entry, -1);
                    if (ambiguousCounts[hit.slot] > 0) context.add(entry, 1);
                }
            }
            int with = clear.strong > 0 ? 1 : 0, withLatin = clear.arabizi > 0 ? 1 : 0;
            int strong = clear.strong + with * contextual.strong + withLatin * latin.strong;
            int trusted = clear.trusted + with * contextual.trusted + withLatin * latin.trusted;
            int positiveScore = clear.score + with * contextual.score + withLatin * latin.score;
            // A contextual phrase must earn its signed weight; neither one
            // generic "education" nor distant benign paragraphs grant immunity.
            int threshold = strong >= 2 ? 16 : 8;
            if (promotion > 0 && strong > 0 && (trusted > 0 || strong >= 2)
                    && positiveScore - negativeScore >= threshold) return true;
        }
        return false;
    }

    private static final class Evidence {
        int score, strong, trusted, arabizi;
        void add(Entry entry, int sign) {
            score += sign * entry.weight;
            if (entry.weight >= STRONG_WEIGHT) {
                strong += sign;
                if (entry.trusted) trusted += sign;
                if (entry.arabizi) arabizi += sign;
            }
        }
    }

    private static void record(List<Hit>[] hits, List<Hit>[] starts, Map<Entry, Integer> slots, Hit hit) {
        if (hits[hit.end] == null) hits[hit.end] = new ArrayList<>();
        // Exact and a reviewed alias may identify the same terminal. Avoid
        // double counting without creating an unbounded global set of text.
        for (Hit old : hits[hit.end]) if (old.entry.id == hit.entry.id && old.start == hit.start) return;
        Integer slot = slots.get(hit.entry);
        if (slot == null) {
            slot = slots.size();
            slots.put(hit.entry, slot);
        }
        hit.slot = slot;
        hits[hit.end].add(hit);
        if (hit.entry.weight > 0) {
            if (starts[hit.start] == null) starts[hit.start] = new ArrayList<>();
            starts[hit.start].add(hit);
        }
    }

    /** Recover only an entire compact run matching a configured strong explicit
     * term. Never join whitespace, URL separators, unrelated whole words or
     * substrings of a larger decorated word. Work is linear with 128-char runs. */
    private String recoverCompactSpellings(String input) {
        StringBuilder result = null;
        int copiedUntil = 0;
        for (int at = 0; at < input.length();) {
            int point = input.codePointAt(at);
            if (!compactCharacter(point)) {
                at += Character.charCount(point); continue;
            }
            int start = at;
            boolean hasJoiner = false;
            do {
                hasJoiner |= joiner(input.codePointAt(at));
                at += Character.charCount(input.codePointAt(at));
            }
            while (at < input.length() && compactCharacter(input.codePointAt(at)));
            String recovered = null;
            if (hasJoiner && at - start <= 128) {
                int left = start, right = at;
                while (left < right && joiner(input.charAt(left))) left++;
                while (right > left && joiner(input.charAt(right - 1))) right--;
                boolean punctuated = false;
                StringBuilder candidate = new StringBuilder(right - left);
                for (int pos = left; pos < right; pos++) {
                    char value = input.charAt(pos);
                    if (joiner(value)) punctuated = true;
                    else candidate.append(value);
                }
                if (punctuated) recovered = recoveredTerm(canonical(candidate.toString()));
            }
            if (recovered != null) {
                if (result == null) result = new StringBuilder(input.length());
                result.append(input, copiedUntil, start).append(recovered);
                copiedUntil = at;
            }
        }
        return result == null ? input : result.append(input, copiedUntil, input.length()).toString();
    }

    /** The configured strong explicit term a joined spelling stands for, or null. An
     * ambiguous word keeps its own spelling so scoring still requires adult context. */
    private String recoveredTerm(String word) {
        Entry entry = singleWords.get(word);
        if (entry == null) entry = variant(word);
        if (entry == null || entry.weight < STRONG_WEIGHT || !EXPLICIT.contains(entry.phrase)) return null;
        return ambiguous(word, entry) ? word : entry.phrase;
    }

    /** Join one whole run of 3-32 single letters split by one repeated separator
     * (1-3 spaces, or "/", "|" or "," with at most one space each side) only when it
     * spells a strong explicit term. Runs beside another single letter, a different
     * separator, or path/URL punctuation stay unjoined; whole words never join. */
    private String recoverSeparatedSpellings(String input) {
        StringBuilder result = null;
        int copiedUntil = 0, length = input.length();
        int first = -1, last = -1, units = 0, leftFrom = 0, separatorAt = 0, separatorLength = 0;
        int previousEnd = 0, symbol = 0;
        boolean previousUnit = false, leftWord = false, leftUnit = false;
        for (int at = 0; ; ) {
            while (at < length && !unitLetter(input.codePointAt(at))) at += Character.charCount(input.codePointAt(at));
            int start = at, letters = 0;
            while (at < length) {
                int point = input.codePointAt(at);
                if (unitLetter(point)) letters++;
                else if (!attached(point)) break;
                at += Character.charCount(point);
            }
            boolean unit = letters == 1;
            if (unit && previousUnit) {
                int gap = separator(input, previousEnd, start);
                if (units == 1 && gap != 0) {
                    symbol = gap; separatorAt = previousEnd; separatorLength = start - previousEnd;
                }
                if (gap != 0 && start - previousEnd == separatorLength
                        && input.regionMatches(previousEnd, input, separatorAt, separatorLength)) {
                    units++; last = at;
                } else {
                    // Two single letters split differently: neither part is a whole run.
                    first = start; last = at; units = 1; leftFrom = previousEnd; leftWord = false; leftUnit = true;
                }
            } else if (unit) {
                first = start; last = at; units = 1; leftFrom = previousEnd; leftWord = previousEnd > 0; leftUnit = false;
            } else {
                if (previousUnit && units >= 3 && units <= 32 && last - first <= 512 && !leftUnit
                        && edge(input, leftFrom, first, !leftWord, true, symbol)
                        && edge(input, last, start, start >= length, false, symbol)) {
                    StringBuilder joined = new StringBuilder(last - first);
                    for (int pos = first; pos < last; ) {
                        int point = input.codePointAt(pos);
                        if (unitLetter(point) || attached(point)) joined.appendCodePoint(point);
                        pos += Character.charCount(point);
                    }
                    String recovered = recoveredTerm(canonical(joined.toString()));
                    if (recovered != null) {
                        if (result == null) result = new StringBuilder(length);
                        result.append(input, copiedUntil, first).append(recovered);
                        copiedUntil = last;
                    }
                }
                units = 0;
            }
            previousUnit = unit;
            previousEnd = at;
            if (start >= length) break;
        }
        return result == null ? input : result.append(input, copiedUntil, length).toString();
    }

    /** The separator symbol for an allowed gap between two single letters, else 0. */
    private static int separator(String input, int from, int to) {
        int length = to - from, spaces = 0;
        while (spaces < length && input.charAt(from + spaces) == ' ') spaces++;
        if (spaces == length) return length <= 3 ? ' ' : 0;
        char value = input.charAt(from + spaces);
        if (spaces > 1 || (value != '/' && value != '|' && value != ',')) return 0;
        int after = length - spaces - 1;
        return after == 0 || (after == 1 && input.charAt(to - 1) == ' ') ? value : 0;
    }

    /** A run's outer gap must reach whitespace or the text edge, and may touch the run
     * only with brackets, quotes or sentence punctuation, never its own separator. */
    private static boolean edge(String input, int from, int to, boolean textEdge, boolean left, int symbol) {
        boolean space = false;
        for (int pos = left ? to - 1 : from; pos >= from && pos < to; pos += left ? -1 : 1) {
            char value = input.charAt(pos);
            if (value == symbol && symbol != ' ') return false;
            if (Character.isWhitespace(value)) space = true;
            else if (!space && "()[]{}\"'«»“”‘’.,!?;:".indexOf(value) < 0) return false;
        }
        return space || textEdge;
    }

    private static boolean unitLetter(int point) {
        return Character.isLetterOrDigit(point) && point != 0x0640;
    }

    private static boolean attached(int point) {
        int type = Character.getType(point);
        return point == 0x0640 || type == Character.FORMAT || type == Character.NON_SPACING_MARK
                || type == Character.ENCLOSING_MARK || type == Character.COMBINING_SPACING_MARK;
    }

    private static boolean joiner(int value) {
        return value == '.' || value == '-' || value == '_' || value == '*' || value == 0x2022;
    }

    private static boolean compactCharacter(int point) {
        int type = Character.getType(point);
        return Character.isLetterOrDigit(point) || joiner(point) || type == Character.FORMAT
                || type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK;
    }

    private Entry variant(String token) {
        if (containsArabic(token)) for (String prefix : PREFIXES) {
            if (!token.startsWith(prefix)) continue;
            String rest = token.substring(prefix.length());
            Entry entry = singleWords.get(rest);
            if (rest.length() >= 3 && entry != null) return entry;
            break;
        }
        // Evasion aliases only recover an already configured reviewed strong
        // term. Never fold every number/homoglyph or arbitrary dictionary word.
        if (token.length() < 3 || token.length() > 32) return null;
        StringBuilder folded = null;
        for (int at = 0; at < token.length(); at++) {
            char original = token.charAt(at);
            char value = original;
            switch (value) {
                case '0': value = 'o'; break;
                case '1': value = 'i'; break;
                case '3': value = 'e'; break;
                case '4': value = 'a'; break;
                case '7': value = 't'; break;
                case '\u043e': case '\u03bf': value = 'o'; break;
                case '\u0440': case '\u03c1': value = 'p'; break;
                case '\u0430': value = 'a'; break;
                case '\u0435': value = 'e'; break;
                case '\u0456': value = 'i'; break;
                case '\u04bb': value = 'h'; break;
                default: break;
            }
            if (folded == null && value != original) {
                folded = new StringBuilder(token.length()).append(token, 0, at);
            }
            if (folded != null) folded.append(value);
        }
        // Unchanged tokens have already been looked up in the trie or single-word table.
        if (folded == null) return null;
        String candidate = folded.toString();
        if (!EXPLICIT.contains(candidate)) return null;
        Entry entry = singleWords.get(candidate);
        return entry != null && entry.weight >= STRONG_WEIGHT ? entry : null;
    }

    private static boolean isPromotion(String token) { return inSet(PROMOTION, token); }

    /** The token, or an Arabic token without one leading prefix (الادمان, وعلاج), is in the set. */
    private static boolean inSet(Set<String> words, String token) {
        if (words.contains(token)) return true;
        if (containsArabic(token)) for (String prefix : PREFIXES) {
            if (token.startsWith(prefix)) return words.contains(token.substring(prefix.length()));
        }
        return false;
    }

    private static Set<String> immutableSet(String... values) {
        // Set.of is unavailable on Android 26 without library desugaring.
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }

    private static Set<String> union(Set<String> base, String... values) {
        Set<String> all = new HashSet<>(base);
        all.addAll(Arrays.asList(values));
        return Collections.unmodifiableSet(all);
    }

    private static boolean containsArabic(String token) {
        for (int at = 0; at < token.length(); at++) {
            char value = token.charAt(at);
            if (value >= '\u0600' && value <= '\u06ff') return true;
        }
        return false;
    }

    private static String canonical(String input) {
        String quick = TextFolding.quickCanonical(input);
        if (quick != null) return quick;
        return canonicalSlow(input);
    }

    /** The reference path; {@link TextFolding#quickCanonical} must agree with it. */
    static String canonicalSlow(String input) {
        String compatible = Normalizer.normalize(input, Normalizer.Form.NFKC);
        String decomposed = Normalizer.normalize(compatible, Normalizer.Form.NFD).toLowerCase(Locale.ROOT);
        StringBuilder normalized = new StringBuilder();
        boolean separator = true;
        for (int at = 0; at < decomposed.length();) {
            int point = decomposed.codePointAt(at);
            at += Character.charCount(point);
            if (TextFolding.ignored(point)) continue;
            point = TextFolding.fold(point);
            if (Character.isLetterOrDigit(point)) {
                normalized.appendCodePoint(point);
                separator = false;
            } else if (!separator) {
                normalized.append(' ');
                separator = true;
            }
        }
        if (normalized.length() > 0 && normalized.charAt(normalized.length() - 1) == ' ') {
            normalized.setLength(normalized.length() - 1);
        }
        return Normalizer.normalize(normalized, Normalizer.Form.NFC);
    }

    private static final class Entry {
        final int id, weight;
        final String phrase;
        final boolean trusted, ambiguous, arabizi;
        Entry(int id, String phrase, String[] words, int weight, boolean arabizi) {
            this.id = id;
            this.phrase = phrase;
            this.weight = weight;
            this.arabizi = arabizi;
            this.trusted = words.length > 1 || EXPLICIT.contains(phrase)
                    || (arabizi && ARABIZI_EXPLICIT.contains(phrase));
            boolean shared = false, everyday = true;
            for (String word : words) {
                shared |= AMBIGUOUS.contains(word);
                everyday &= ARABIZI_SHARED.contains(word);
            }
            boolean clearArabizi = words.length == 1
                    ? ARABIZI_CLEAR.contains(phrase) || EXPLICIT.contains(phrase) : !everyday;
            this.ambiguous = (shared && !REVIEWED_ARABIZI_CLEAR.contains(phrase))
                    || (arabizi && !clearArabizi);
        }
    }

    private static final class Trie {
        final Map<String, Trie> children = new HashMap<>();
        Entry entry;
    }

    private static final class Hit {
        final Entry entry;
        final int start, end;
        final boolean ambiguous;
        /** Index of the entry among the distinct entries hit in this judge call. */
        int slot;
        Hit(Entry entry, int start, int end, boolean ambiguous) {
            this.entry = entry; this.start = start; this.end = end; this.ambiguous = ambiguous;
        }
    }
}
