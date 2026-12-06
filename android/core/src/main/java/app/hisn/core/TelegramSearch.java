package app.hisn.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Telegram's own search, and the channel or chat that search opens, for the built-in adult layer.
 *
 * <p>Telegram's traffic is MTProto, so DNS cannot tell an adult channel from a family group, and
 * the ordinary text check never reads an input field. Someone could therefore type "سكس" or
 * "porn" into Telegram's global search, open a public channel from the results and watch it,
 * while Hisn saw nothing. This class is the rule for closing that path without reading private
 * conversations:</p>
 *
 * <ul>
 *   <li>the search field's text (the query being typed), judged as a request
 *       ({@link AdultTextPolicy#blocksQuery}), so "سكس عربي" or "xxx" counts;</li>
 *   <li>the screen's top band: the open chat or channel's title and the line under it;</li>
 *   <li>the search results, only while the search field is open;</li>
 *   <li>an inline bot query typed into the message box ("@SearcheeBot #adult sex") and the
 *       results above it: only text that starts with "@username " is read from the box;</li>
 *   <li>the whole screen of a chat with a bot, such as a search bot with an "Adult" category:
 *       a bot is a service, not a person;</li>
 *   <li>the whole screen of a channel ("N subscribers" under its title): a channel is a
 *       broadcast to its subscribers, not a conversation, so an adult channel with an innocent
 *       name is caught by what it posts.</li>
 *   <li>the screen of a large group ({@link #LARGE_GROUP} members or more): adult groups are big
 *       public rooms that post the same material, while family and friends' groups are small. A
 *       large group's messages are judged only as screen text ({@link AdultTextPolicy#blocksAnyLine},
 *       real evidence, never one swear word), so a big gaming or news group where people swear is
 *       not closed; its title is judged like any header.</li>
 * </ul>
 *
 * <p>Beside the shared adult terms, these surfaces are read for the words Telegram's adult
 * listings are made of ({@link #SLANG}: "cuckold", "sx", the 🔞 sign), which the shared list
 * leaves out because the same words in prose or between people are often not adult.</p>
 *
 * <p>In a chat with a person or a small group, message text below the title, an ordinary message being
 * typed and unopened chats are not read. A post that is only a picture or a video, with no
 * words, is caught by the image layer whenever picture checks are on. Telegram draws its own views and gives them
 * no view IDs, so the search field is found by position: an input field in the top band. The
 * composer sits at the bottom and is never in that band.</p>
 */
public final class TelegramSearch {
    /** Telegram and the forks that use its interface: official, direct download, beta, Telegram X,
     *  Plus Messenger, Nekogram, NekoX, exteraGram and Cherrygram. */
    public static final Set<String> PACKAGES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "org.telegram.messenger", "org.telegram.messenger.web", "org.telegram.messenger.beta",
            "org.thunderdog.challegram", "org.telegram.plus", "tw.nekomimi.nekogram", "nekox.messenger",
            "com.exteragram.messenger", "uz.unnarsx.cherrygram")));

    /** The top band, in dp: the status bar and Telegram's action bar. On a Galaxy S21 FE at 420
     *  dpi the title and its subtitle end at 94 dp; a message bubble cannot fit in the 10 dp left. */
    static final int TOP_BAND_DP = 104;
    /** Bounded samples; the adult policy refuses longer input rather than truncating it. */
    public static final int MAX_CHARS = 8192;
    /** Nodes read per check. Search results are a short list; a long one is read in part. */
    public static final int MAX_NODES = 400;

    private TelegramSearch() { }

    /** True when the built-in adult layer is on and this is a Telegram client. */
    public static boolean watches(boolean adultLayerOn, String packageName) {
        return adultLayerOn && packageName != null && PACKAGES.contains(packageName);
    }

    /** Bottom edge of the top band for a window spanning {@code top}..{@code bottom} on screen, at
     *  {@code density} pixels per dp; never more than half a short (landscape or split) window. */
    public static int bandBottom(int top, int bottom, float density) {
        int band = Math.round(TOP_BAND_DP * Math.max(density, 0.5f));
        return top + Math.min(band, Math.max(0, bottom - top) / 2);
    }

    /**
     * True when a node lies wholly inside the top band, so it belongs to the header. A node that
     * touches the window's top edge is a message scrolled under the action bar (its bounds are
     * clipped to the edge), or the bar's own container, whose title and subtitle are read instead.
     */
    public static boolean inTopBand(int nodeTop, int nodeBottom, int windowTop, int windowBottom, float density) {
        return nodeBottom > nodeTop && nodeTop > windowTop && nodeBottom <= bandBottom(windowTop, windowBottom, density);
    }

    /** A Telegram username: 3 to 32 letters, digits or underscores (bots end in "bot"). */
    private static final java.util.regex.Pattern INLINE = java.util.regex.Pattern.compile(
            "^@([A-Za-z0-9_]{3,32})\\s+(.+)$", java.util.regex.Pattern.DOTALL);

    /**
     * The search part of an inline bot query typed into the message box ("@SearcheeBot #adult
     * sex"), or null when the box holds an ordinary message. Inline queries go to the bot as a
     * search, in any chat, so only text that starts with "@username " is read from the box.
     */
    public static String inlineQuery(CharSequence composer) {
        if (composer == null) return null;
        java.util.regex.Matcher match = INLINE.matcher(composer.toString().trim());
        if (!match.matches()) return null;
        String rest = match.group(2).trim();
        return rest.isEmpty() ? null : rest;
    }

    /**
     * True when the header is a bot's: Telegram's subtitle for a bot is "bot" or "N monthly users"
     * (read from Telegram 13.2.2 in English on a Galaxy S21 FE, 18 November 2026). The Arabic
     * forms are Telegram's translations and are not yet read from a device. A bot is a service,
     * not a person, so its chat (its replies, buttons and listings) is read in full.
     */
    public static boolean botChat(String header) {
        if (header == null) return false;
        for (String line : header.split("\n")) {
            String text = line.trim().toLowerCase(java.util.Locale.ROOT);
            if (text.equals("bot") || text.equals("بوت") || text.matches("^[\\d.,\\s\u066c\u066b]+ monthly users?$")
                    || (text.contains("مستخدم") && text.contains("شهري"))) return true;
        }
        return false;
    }

    /**
     * True when the header is a channel's: Telegram's subtitle for a channel is "N subscribers"
     * ("833.4K subscribers", "1 subscriber"), and in Arabic "N مشترك" or "N مشتركين". A group says
     * "members" and a person "last seen" or "online", so neither is read.
     */
    public static boolean channelChat(String header) {
        if (header == null) return false;
        for (String line : header.split("\n")) {
            String text = line.trim().toLowerCase(java.util.Locale.ROOT);
            if (text.matches("^[\\d.,\\s\u066c\u066b\u0660-\u0669]+[km]?\\s*subscribers?$")
                    || text.matches("^[\\d.,\\s\u066c\u066b\u0660-\u0669]+[km]?\\s*(مشترك|مشتركين|مشتركًا|مشتركا)$")) return true;
        }
        return false;
    }

    /** Members from which a group's screen is read: a public room, not a circle of people. */
    public static final int LARGE_GROUP = 200;

    private static final java.util.regex.Pattern MEMBERS = java.util.regex.Pattern.compile(
            "^([\\d.,\\s\u066c\u066b\u0660-\u0669]+?)\\s*([km])?\\s*(members?|عضو|أعضاء|اعضاء|عضوًا|عضوا)(\\s*[,،].*)?$");

    /**
     * The member count in a group's header ("12,345 members", "1.2K members, 30 online",
     * "٣٤٥ عضو"), or -1 when the header is not a group's.
     */
    public static long groupMembers(String header) {
        if (header == null) return -1;
        for (String line : header.split("\n")) {
            java.util.regex.Matcher match = MEMBERS.matcher(line.trim().toLowerCase(java.util.Locale.ROOT));
            if (!match.matches()) continue;
            StringBuilder digits = new StringBuilder();
            boolean fraction = false;
            int decimals = 0;
            String number = match.group(1).trim();
            for (int at = 0; at < number.length(); at++) {
                char c = number.charAt(at);
                if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + (c - '\u0660'));
                if (c >= '0' && c <= '9') { digits.append(c); if (fraction) decimals++; }
                // "1.2K": a dot or Arabic decimal sign before a K or M suffix is a decimal point;
                // otherwise dots, commas and spaces group thousands.
                else if ((c == '.' || c == '\u066b') && match.group(2) != null) fraction = true;
            }
            if (digits.length() == 0 || digits.length() > 12) return -1;
            long value = Long.parseLong(digits.toString());
            if (match.group(2) != null) {
                value *= "k".equals(match.group(2)) ? 1_000 : 1_000_000;
                for (int at = 0; at < decimals; at++) value /= 10;
            }
            return value;
        }
        return -1;
    }

    /** True when the header is a group's with {@link #LARGE_GROUP} members or more. */
    public static boolean largeGroup(String header) {
        return groupMembers(header) >= LARGE_GROUP;
    }

    /** What one look at a Telegram window read. Any part may be empty. */
    public static final class Sample {
        public final String query;
        public final String header;
        public final String results;
        /** A large group's messages: judged only as screen text, never by {@link #SLANG}. */
        public final String room;

        public Sample(String query, String header, String results) {
            this(query, header, results, null);
        }

        public Sample(String query, String header, String results, String room) {
            this.query = query == null ? "" : query;
            this.header = header == null ? "" : header;
            this.results = results == null ? "" : results;
            this.room = room == null ? "" : room;
        }
    }

    /**
     * True when the query, the header or (while searching) a result line is adult: the owner's own
     * words, or the reviewed adult terms. The query and each short header or result line (a
     * channel or chat name) are judged as a search request; recovery and blocking context still
     * allows them ("Porn addiction recovery" is a support group). Longer lines are judged as
     * screen text, so "Sexual health clinic" or a message snippet needs real evidence.
     */
    public static boolean blocks(AdultTextPolicy adult, WordMatcher words, Sample sample) {
        if (sample == null) return false;
        for (String part : new String[] {sample.query, sample.header, sample.results, sample.room}) {
            if (part.isEmpty() || part.length() > MAX_CHARS) continue;
            if (words != null && words.hasMatch(part)) return true;
        }
        if (adult == null) return false;
        if (slang(adult, sample)) return true;
        if (!sample.query.isEmpty() && sample.query.length() <= MAX_CHARS
                && adult.blocksQuery(sample.query.replace('\n', ' '))) return true;
        return names(adult, sample.header) || names(adult, sample.results) || room(adult, sample);
    }

    /** A large group's messages: adult only with real evidence on screen, and never in a group
     * whose title names recovery or blocking. */
    private static boolean room(AdultTextPolicy adult, Sample sample) {
        if (sample.room.isEmpty() || sample.room.length() > MAX_CHARS) return false;
        if (lines(adult, sample.header) == PROTECTIVE) return false;
        return adult.blocksAnyLine(sample.room);
    }

    // Words Telegram's adult search bots, channels and listings are made of, which the shared list
    // leaves out or holds back as too ambiguous for prose. Read only on the surfaces this class
    // reads (a search, a bot's chat, a channel), never in a person's or a group's chat, where the
    // same words can be people swearing. One of these on a line is enough ("Cuckold", "sx").
    // Read from a search bot's listing on a Galaxy S21 FE, 29 November 2026.
    static final Set<String> SLANG = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "cuckold", "cuckolds", "cuckolding", "cuckoldry", "hotwife", "hotwives", "hotwifing",
            "sx", "s3x", "sexx", "sexxx", "seks", "secks", "seggs", "nsfw", "onlyfans", "nudes", "horny",
            "slut", "sluts", "slutty", "whore", "whores", "bdsm", "blowjob", "blowjobs", "gangbang",
            "creampie", "cumshot", "milf", "milfs", "boobs", "fucks", "fucked", "threesome", "orgy",
            "xnxx", "xvideos", "xhamster", "porn", "porno", "hentai", "xxx")));
    // Words with an everyday reading ("Sex and the City", "nude lipstick", a rooster, swearing):
    // two different ones on one line ("Sex Hot 18+", "naked pussy") are a listing, one is not.
    static final Set<String> SLANG_SOFT = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "sex", "sexy", "nude", "naked", "fuck", "fucking", "pussy", "cock", "cocks", "dick", "tits",
            "anal", "orgasm", "fetish", "wife", "18")));
    // Run together in names: "CuckoldWife", "HotwifeClub", "NSFWclips", "OnlyFansLeaks".
    private static final String[] SLANG_PREFIXES = {"cuckold", "hotwife", "nsfw", "onlyfans", "xnxx", "xvideos"};
    /** U+1F51E NO ONE UNDER EIGHTEEN, the sign adult channels put in their names. */
    private static final String UNDER_EIGHTEEN = "\uD83D\uDD1E";

    /** Each soft word's bit; a line's soft words are one int, so no set is built per line. */
    private static final java.util.Map<String, Integer> SOFT_BIT = new java.util.HashMap<>();
    static {
        int bit = 0;
        for (String word : SLANG_SOFT) SOFT_BIT.put(word, 1 << bit++);
    }
    private static final int WIFE = SOFT_BIT.get("wife"), EIGHTEEN = SOFT_BIT.get("18");
    /** "18" is soft only as an age sign: "18+" or "+18", not "Page 18" or "18:30". */
    private static final java.util.regex.Pattern AGE_SIGN = java.util.regex.Pattern.compile("18\\s*\\+|\\+\\s*18");

    /**
     * True when the query, the header or a read result line uses Telegram's adult wording, and
     * nothing in that part or the header names recovery or blocking ("Quit porn together").
     * Each line is split and normalized once: the same tokens answer both questions.
     */
    static boolean slang(AdultTextPolicy adult, Sample sample) {
        String[][] header = lines(adult, sample.header);
        if (header == PROTECTIVE) return false;
        if (slang(sample.query, lines(adult, sample.query))) return true;
        if (slang(sample.header, header)) return true;
        return slang(sample.results, lines(adult, sample.results));
    }

    /** Marks a part with a protective line; never read as tokens. */
    private static final String[][] PROTECTIVE = new String[0][];

    /** Each line's tokens (null for a line with none), {@link #PROTECTIVE}, or null when skipped. */
    private static String[][] lines(AdultTextPolicy adult, String part) {
        if (part.isEmpty() || part.length() > MAX_CHARS) return null;
        String[] raw = part.split("\n");
        String[][] tokens = new String[raw.length][];
        for (int at = 0; at < raw.length; at++) {
            tokens[at] = adult.lineTokens(raw[at]);
            if (adult.protectiveTokens(tokens[at])) return PROTECTIVE;
        }
        return tokens;
    }

    private static boolean slang(String part, String[][] lines) {
        if (lines == null || lines == PROTECTIVE) return false;
        if (part.contains(UNDER_EIGHTEEN)) return true;
        String[] raw = null;
        for (int at = 0; at < lines.length; at++) {
            String[] tokens = lines[at];
            if (tokens == null) continue;
            int soft = 0;
            for (String token : tokens) {
                if (SLANG.contains(token)) return true;
                for (String prefix : SLANG_PREFIXES) {
                    if (token.length() > prefix.length() + 1 && token.startsWith(prefix)) return true;
                }
                Integer bit = SOFT_BIT.get(token);
                if (bit != null) soft |= bit;
            }
            if ((soft & EIGHTEEN) != 0) {
                // Only now look at the raw line: the age sign's "+" is not a token.
                if (raw == null) raw = part.split("\n");
                if (!AGE_SIGN.matcher(raw[at]).find()) soft &= ~EIGHTEEN;
            }
            // "wife" alone is everyday; beside one explicit soft word it is "wife sex", "naked wife".
            int explicit = Integer.bitCount(soft & ~WIFE);
            if (explicit >= 2 || (explicit == 1 && (soft & WIFE) != 0 && (soft & EIGHTEEN) == 0)) return true;
        }
        return false;
    }

    private static boolean names(AdultTextPolicy adult, String lines) {
        if (lines.isEmpty() || lines.length() > MAX_CHARS) return false;
        for (String line : lines.split("\n")) if (adult.blocksName(line)) return true;
        return adult.blocksAnyLine(lines);
    }
}
