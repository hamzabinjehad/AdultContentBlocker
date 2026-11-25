package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Which reminders the Islamic edition sends on one day, and when.
 *
 * <p>The rules, in the order they matter:
 * <ul>
 *   <li>A reminder for something already done is not sent: the reckoning after it was written,
 *       the reading after it was read, a prayer already ticked, the morning words after the app
 *       was already opened that morning.</li>
 *   <li>At most {@link #DAILY_CAP} a day, prayer times aside.</li>
 *   <li>Nothing between {@link #QUIET_FROM} and Fajr except the Fajr reminder itself.</li>
 *   <li>The longer the app stays unopened, the less it says: after three days one word of
 *       return, then every other morning, one more word on day seven, then Fridays only, and
 *       after {@link #SILENT_AFTER} days nothing. An app that keeps buzzing an absent person is
 *       switched off for good; one that goes quiet can be come back to.</li>
 * </ul>
 * Prayer reminders are a service the person asked for, so absence does not thin them.
 *
 * <p>Plain data in, plain data out, so it runs in the JVM core tests.
 */
public final class ReminderPlan {
    public static final int DAILY_CAP = 3;
    /** 22:45: the evening reckoning's latest minute; later than this is sleep. */
    public static final int QUIET_FROM = 22 * 60 + 45;
    public static final int SILENT_AFTER = 30;

    public enum Kind { MORNING, PRAYER, WIRD, FAST, EVENING }

    /** What the morning reminder carries. */
    public enum Morning { SAYING, FIRST_NIGHT, STATION, FRIDAY, RETURN_3, RETURN_7 }

    public static final class Item implements Comparable<Item> {
        public final Kind kind;
        /** Minutes after midnight. */
        public final int minute;
        /** The prayer (0 Fajr … 4 ʿIshāʾ) for {@link Kind#PRAYER}, else -1. */
        public final int prayer;
        /** Set for {@link Kind#MORNING}. */
        public final Morning morning;

        Item(Kind kind, int minute, int prayer, Morning morning) {
            this.kind = kind;
            this.minute = minute;
            this.prayer = prayer;
            this.morning = morning;
        }

        /** Stable name for "already sent today" bookkeeping. */
        public String key() {
            return kind == Kind.PRAYER ? "prayer" + prayer : kind.name().toLowerCase(java.util.Locale.ROOT);
        }

        @Override public int compareTo(Item other) { return Integer.compare(minute, other.minute); }
    }

    /** The person's choices. */
    public static final class Settings {
        public boolean on = true;
        public boolean morning = true;
        /** True: half an hour after Fajr. False: at {@link #morningMinute}. */
        public boolean morningAfterFajr = false;
        public int morningMinute = 7 * 60;
        public boolean prayers = false;
        /** Minutes before the prayer's time. */
        public int prayerLead = 10;
        public boolean wird = true;
        public boolean evening = true;
        public boolean fast = false;
    }

    /** The day as the phone knows it. */
    public static final class Day {
        /** Fajr, Dhuhr, ʿAṣr, Maghrib, ʿIshāʾ in minutes after midnight. */
        public int[] prayers = new int[5];
        /** 1 Monday … 7 Sunday. */
        public int dayOfWeek = 1;
        /** Whole nights since the start day. */
        public int nights = 0;
        /** The station nights (7, 14, 40, 90); a morning on one of them announces it. */
        public int[] stations = new int[0];
        /** Days since the app was last opened; 0 when it was opened today. */
        public int daysSinceOpen = 0;
        /** Minute of today's first opening, or -1. */
        public int openedMinute = -1;
        public boolean readDone = false;
        public boolean reflectDone = false;
        /** Bit i set: prayer i ticked. */
        public int prayedMask = 0;
    }

    private ReminderPlan() { }

    /** The day's reminders, earliest first. */
    public static List<Item> forDay(Settings s, Day d) {
        List<Item> out = new ArrayList<>();
        if (!s.on) return out;
        int fajr = d.prayers[0];

        if (s.prayers) {
            for (int i = 0; i < 5; i++) {
                if ((d.prayedMask & (1 << i)) != 0) continue;
                out.add(new Item(Kind.PRAYER, clamp(d.prayers[i] - s.prayerLead), i, null));
            }
        }
        if (d.daysSinceOpen > SILENT_AFTER) return sorted(out);

        List<Item> own = new ArrayList<>();
        Morning morning = morning(s, d);
        if (morning != null) own.add(new Item(Kind.MORNING, morningMinute(s, fajr), -1, morning));

        if (d.daysSinceOpen <= 2) {
            // ʿAṣr plus half an hour: the day is turning and the reading is four minutes.
            if (s.wird && !d.readDone) own.add(new Item(Kind.WIRD, clamp(d.prayers[2] + 30), -1, null));
            // The evening before a Monday or a Thursday.
            if (s.fast && (d.dayOfWeek == 7 || d.dayOfWeek == 3)) {
                own.add(new Item(Kind.FAST, clamp(d.prayers[3] + 45), -1, null));
            }
            if (s.evening && !d.reflectDone) own.add(new Item(Kind.EVENING, eveningMinute(d.prayers[4]), -1, null));
        }
        Collections.sort(own);
        // Over the cap, the reading gives way first, then the fast: the morning and the reckoning
        // are the day's two ends.
        while (own.size() > DAILY_CAP) {
            if (!removeFirst(own, Kind.WIRD) && !removeFirst(own, Kind.FAST)) own.remove(own.size() - 1);
        }
        for (Item item : own) if (item.minute < QUIET_FROM + 1 && item.minute >= fajr) out.add(item);
        return sorted(out);
    }

    private static Morning morning(Settings s, Day d) {
        if (!s.morning) return null;
        int away = d.daysSinceOpen;
        if (away == 3) return Morning.RETURN_3;
        if (away == 7) return Morning.RETURN_7;
        if (away > 7) return d.dayOfWeek == 5 ? Morning.FRIDAY : null;
        if (away > 3) return away % 2 == 0 ? Morning.SAYING : null;
        // A station is news even to someone who already opened the app this morning.
        if (d.nights == 1) return Morning.FIRST_NIGHT;
        for (int station : d.stations) if (station == d.nights) return Morning.STATION;
        if (d.openedMinute >= 0 && d.openedMinute <= morningMinute(s, d.prayers[0])) return null;
        return d.dayOfWeek == 5 ? Morning.FRIDAY : Morning.SAYING;
    }

    public static int morningMinute(Settings s, int fajr) {
        return s.morningAfterFajr ? clamp(fajr + 30) : Math.max(clamp(s.morningMinute), fajr);
    }

    /** Three quarters of an hour after ʿIshāʾ, kept between 20:30 and 22:30. */
    public static int eveningMinute(int isha) {
        return Math.max(20 * 60 + 30, Math.min(22 * 60 + 30, isha + 45));
    }

    private static boolean removeFirst(List<Item> items, Kind kind) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).kind == kind) { items.remove(i); return true; }
        }
        return false;
    }

    private static List<Item> sorted(List<Item> items) {
        Collections.sort(items);
        return items;
    }

    private static int clamp(int minute) { return Math.max(0, Math.min(1439, minute)); }
}
