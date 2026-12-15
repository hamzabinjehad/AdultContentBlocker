package app.hisn.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md): the rules behind a Focus
 * session, free of Android so they can be tested here.
 *
 * <p>A session is a length kind (a number of minutes, ∞ Open, or 4 rounds of 25 with 5-minute
 * breaks), a strength (how hard it is to leave), what it closes and an optional intention. An open
 * session never stays closed by accident: its stored end is always at most four hours and ten
 * minutes ahead, and "Still here?" pushes it four hours further.
 */
public final class FocusPlan {
    private FocusPlan() {}

    public static final long MINUTE = 60_000L;
    /** One bead on the ring, and the round length. */
    public static final long BEAD = 25 * MINUTE;
    public static final long BREAK = 5 * MINUTE;
    public static final int ROUNDS = 4;
    /** An open session asks "Still here?" this often... */
    public static final long STILL_EVERY = 4 * 60 * MINUTE;
    /** ...and ends by itself this long after asking, if nobody answers. */
    public static final long STILL_GRACE = 10 * MINUTE;
    /** ∞ with Locked: a lock always needs an end. */
    public static final long LOCKED_OPEN = 12 * 60 * MINUTE;
    public static final int MIN_MINUTES = 5;
    public static final int MAX_MINUTES = 240;
    /** The longest any session can be stored for; anything further away is damage. */
    public static final long LONGEST = LOCKED_OPEN;
    public static final long FIRM_WAIT = 30_000L;
    public static final long EMERGENCY_WAIT = 15 * MINUTE;
    public static final long PASS = 2 * MINUTE;

    public enum Kind { MINUTES, OPEN, ROUNDS }
    public enum Strength { GENTLE, FIRM, LOCKED }
    public enum Closes { FEEDS, ALL, LIST }

    public static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        if (name == null) return fallback;
        try { return Enum.valueOf(type, name); } catch (IllegalArgumentException damaged) { return fallback; }
    }

    public static int clampMinutes(int minutes) {
        return Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, minutes));
    }

    /** How long the session is first stored for, from its start. */
    public static long firstLength(Kind kind, int minutes, Strength strength) {
        switch (kind) {
            case OPEN: return strength == Strength.LOCKED ? LOCKED_OPEN : STILL_EVERY + STILL_GRACE;
            case ROUNDS: return ROUNDS * BEAD + (ROUNDS - 1) * BREAK;
            default: return clampMinutes(minutes) * MINUTE;
        }
    }

    /** Whether the session counts up (∞ and rounds) rather than down to a set end. */
    public static boolean countsUp(Kind kind, Strength strength) {
        return kind == Kind.ROUNDS || (kind == Kind.OPEN && strength != Strength.LOCKED);
    }

    /** Whether an open session should ask "Still here?" now. */
    public static boolean asksStillHere(Kind kind, Strength strength, long end, long now) {
        return kind == Kind.OPEN && strength != Strength.LOCKED && end > now && end - now <= STILL_GRACE;
    }

    /** "Still here? Yes": four more hours, counted from the stored end. */
    public static long stillHere(long end, long now) {
        return Math.max(end, now) + STILL_EVERY;
    }

    /** "+5 m" on a timed session, never past the longest length. */
    public static long addFive(long start, long end) {
        return Math.min(end + 5 * MINUTE, start + LONGEST);
    }

    /** A Locked session can only end by itself, or after the emergency wait. */
    public static boolean canLeave(Strength strength, long waitedMs, boolean emergency) {
        if (emergency) return waitedMs >= EMERGENCY_WAIT;
        switch (strength) {
            case GENTLE: return true;
            case FIRM: return waitedMs >= FIRM_WAIT;
            default: return false;
        }
    }

    /** Whether the one 2-minute pass is offered on the cover page. */
    public static boolean passOffered(Strength strength, boolean passUsed) {
        return strength != Strength.LOCKED && !passUsed;
    }

    // ── time inside the session ──

    /**
     * Milliseconds actually focused: rounds leave out their breaks; an open session leaves out the breaks
     * the person took ({@code breaksMs} finished, plus the running one up to now).
     */
    public static long focused(Kind kind, long start, long now, long breaksMs, long breakUntil, long breakStart) {
        long elapsed = Math.max(0L, now - start);
        if (kind == Kind.ROUNDS) {
            long cycle = BEAD + BREAK;
            long done = elapsed / cycle, part = elapsed % cycle;
            long total = done * BEAD + Math.min(part, BEAD);
            return Math.min(total, ROUNDS * BEAD);
        }
        // A backgrounded screen may never observe the end of a break. Until endBreak
        // folds it into breaksMs, subtract its overlap with this session exactly once.
        long pending = breakStart > 0L && breakUntil > breakStart
                ? Math.max(0L, Math.min(now, breakUntil) - Math.max(start, breakStart)) : 0L;
        return Math.max(0L, elapsed - pending - Math.max(0L, breaksMs));
    }

    /** The round running now, 1 to 4, for a rounds session. */
    public static int round(long start, long now) {
        long elapsed = Math.max(0L, now - start);
        return (int) Math.min(ROUNDS, elapsed / (BEAD + BREAK) + 1);
    }

    /** Milliseconds left in a rounds break now; 0 outside a break. */
    public static long roundBreakLeft(long start, long now) {
        long elapsed = Math.max(0L, now - start);
        long cycle = BEAD + BREAK;
        if (elapsed / cycle >= ROUNDS - 1 && elapsed % cycle >= BEAD) return 0L;
        long part = elapsed % cycle;
        return part >= BEAD ? cycle - part : 0L;
    }

    public static int beads(long focusedMs) {
        return (int) (Math.max(0L, focusedMs) / BEAD);
    }

    /** The painted jar: 0 seed, 1 sprout from 25 minutes, 2 tree from 90 minutes. */
    public static int jarStage(long focusedMs) {
        return focusedMs < BEAD ? 0 : focusedMs < 90 * MINUTE ? 1 : 2;
    }

    // ── the log and the week ──

    /** One finished session, kept on the phone only. */
    public static final class Entry {
        public final String day;        // yyyy-MM-dd
        public final long focusedMs;
        public final Kind kind;
        public final int minutes;
        public final Strength strength;
        public final String intention;  // "" for none
        public final String note;       // "" for none
        public final int pulls;
        public final boolean early;

        public Entry(String day, long focusedMs, Kind kind, int minutes, Strength strength, String intention,
                     String note, int pulls, boolean early) {
            this.day = day; this.focusedMs = focusedMs; this.kind = kind; this.minutes = minutes;
            this.strength = strength; this.intention = intention == null ? "" : intention;
            this.note = note == null ? "" : note; this.pulls = pulls; this.early = early;
        }

        public Entry withNote(String text) {
            return new Entry(day, focusedMs, kind, minutes, strength, intention, text, pulls, early);
        }

        public String encode() {
            return String.join("\t", clean(day), Long.toString(focusedMs), kind.name(), Integer.toString(minutes),
                    strength.name(), clean(intention), clean(note), Integer.toString(pulls), early ? "1" : "0");
        }

        public static Entry decode(String line) {
            if (line == null) return null;
            String[] f = line.split("\t", -1);
            if (f.length < 9) return null;
            try {
                return new Entry(f[0], Long.parseLong(f[1]), parse(Kind.class, f[2], Kind.MINUTES), Integer.parseInt(f[3]),
                        parse(Strength.class, f[4], Strength.GENTLE), f[5], f[6], Integer.parseInt(f[7]), "1".equals(f[8]));
            } catch (NumberFormatException damaged) {
                return null;
            }
        }
    }

    /** Text stored in one field: no tabs or line breaks, at most 80 characters. */
    public static String clean(String text) {
        if (text == null) return "";
        String flat = text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        return limitField(flat);
    }

    /** Keep trailing spaces during editing and never split an emoji at the storage limit. */
    public static String limitField(String text) {
        if (text.length() <= 80) return text;
        int end = Character.isHighSurrogate(text.charAt(79)) ? 79 : 80;
        return text.substring(0, end);
    }

    public static final int KEEP = 200;

    public static String encodeLog(List<Entry> entries) {
        StringBuilder out = new StringBuilder();
        int from = Math.max(0, entries.size() - KEEP);
        for (int i = from; i < entries.size(); i++) {
            if (out.length() > 0) out.append('\n');
            out.append(entries.get(i).encode());
        }
        return out.toString();
    }

    public static List<Entry> decodeLog(String text) {
        List<Entry> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String line : text.split("\n")) {
            Entry entry = Entry.decode(line);
            if (entry != null) out.add(entry);
        }
        return out;
    }

    /** Focused milliseconds per day for the given day keys, in order. */
    public static long[] week(List<Entry> entries, List<String> days) {
        long[] out = new long[days.size()];
        for (Entry e : entries) {
            int at = days.indexOf(e.day);
            if (at >= 0) out[at] += e.focusedMs;
        }
        return out;
    }

    // ── saved Focus ──

    /** A saved Focus: one tap starts it with every choice already made. */
    public static final class Preset {
        public final String name;
        public final Kind kind;
        public final int minutes;
        public final Strength strength;
        public final Closes closes;
        /** Null only for legacy presets whose display name doubled as the intention. */
        public final String intention;

        public Preset(String name, Kind kind, int minutes, Strength strength, Closes closes) {
            this(name, kind, minutes, strength, closes, null);
        }

        public Preset(String name, Kind kind, int minutes, Strength strength, Closes closes, String intention) {
            this.intention = intention == null ? null : clean(intention);
            this.name = clean(name); this.kind = kind; this.minutes = clampMinutes(minutes);
            this.strength = strength; this.closes = closes;
        }

        public String encode() {
            String base = String.join("\t", name, kind.name(), Integer.toString(minutes), strength.name(), closes.name());
            return intention == null ? base : base + "\t" + intention;
        }

        public static Preset decode(String line) {
            String[] f = line == null ? new String[0] : line.split("\t", -1);
            if (f.length < 5 || clean(f[0]).isEmpty()) return null;
            try {
                return new Preset(f[0], parse(Kind.class, f[1], Kind.MINUTES), Integer.parseInt(f[2]),
                        parse(Strength.class, f[3], Strength.GENTLE), parse(Closes.class, f[4], Closes.FEEDS), f.length >= 6 ? f[5] : null);
            } catch (NumberFormatException damaged) {
                return null;
            }
        }
    }

    /** Newest last. Only an explicit replacement by name may displace a saved plan. */
    public static List<Preset> save(List<Preset> presets, Preset preset) {
        List<Preset> out = new ArrayList<>(presets.size() + 1);
        if (preset.name.isEmpty()) return new ArrayList<>(presets);
        for (Preset p : presets) if (!p.name.equalsIgnoreCase(preset.name)) out.add(p);
        out.add(preset);
        return out;
    }

    public static String encodePresets(List<Preset> presets) {
        StringBuilder out = new StringBuilder();
        for (Preset p : presets) { if (out.length() > 0) out.append('\n'); out.append(p.encode()); }
        return out.toString();
    }

    public static List<Preset> decodePresets(String text) {
        List<Preset> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String line : text.split("\n")) { Preset p = Preset.decode(line); if (p != null) out.add(p); }
        return out;
    }
}
