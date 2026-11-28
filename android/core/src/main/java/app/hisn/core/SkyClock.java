package app.hisn.core;

/**
 * Which sky the Islamic edition paints at a given minute, read from the day's prayer times, and
 * how much of the moon is lit on a Hijri day. No Android types, so it is tested on the JVM.
 */
public final class SkyClock {
    private SkyClock() {
    }

    /** The last third of the night, before Fajr. */
    public static final int SAHAR = 0;
    /** Fajr until the sun is well up. */
    public static final int FAJR = 1;
    /** Morning and noon, until Asr. */
    public static final int DAY = 2;
    /** Asr until shortly before sunset. */
    public static final int ASR = 3;
    /** Sunset, until Isha. */
    public static final int MAGHRIB = 4;
    /** Isha until the last third of the night. */
    public static final int ISHA = 5;

    /** Dawn colours last this long after sunrise. */
    static final int AFTER_SUNRISE = 45;
    /** The sunset sky starts this long before Maghrib. */
    static final int BEFORE_MAGHRIB = 20;

    /**
     * @param now minutes after local midnight, 0 to 1439
     * @param times {@link PrayerTimes#minutes}: Fajr, sunrise, Dhuhr, Asr, Maghrib, Isha
     */
    public static int phase(int now, int[] times) {
        int fajr = times[PrayerTimes.FAJR];
        int sunrise = Math.max(times[PrayerTimes.SUNRISE], fajr);
        int asr = times[PrayerTimes.ASR];
        int maghrib = times[PrayerTimes.MAGHRIB];
        int isha = times[PrayerTimes.ISHA];
        // Where Isha cannot be worked out (far north in summer) the sunset sky still has to end.
        if (isha <= maghrib) isha = maghrib + 75;
        int night = fajr + 1440 - maghrib;
        int lastThird = maghrib + night * 2 / 3;

        if (now < fajr) return now + 1440 >= lastThird ? SAHAR : ISHA;
        if (now < Math.min(sunrise + AFTER_SUNRISE, asr)) return FAJR;
        if (now < asr) return DAY;
        if (now < Math.max(maghrib - BEFORE_MAGHRIB, asr)) return ASR;
        if (now < isha) return MAGHRIB;
        return now >= lastThird ? SAHAR : ISHA;
    }

    /** How far the night has gone, 0 at Maghrib to 1 at the next Fajr; 0 by day. */
    public static float nightProgress(int now, int[] times) {
        int fajr = times[PrayerTimes.FAJR];
        int maghrib = times[PrayerTimes.MAGHRIB];
        int night = fajr + 1440 - maghrib;
        int since;
        if (now >= maghrib) since = now - maghrib;
        else if (now < fajr) since = now + 1440 - maghrib;
        else return 0f;
        return Math.max(0f, Math.min(1f, since / (float) night));
    }

    private static final double MONTH_DAYS = 29.530588;

    /** The lit part of the moon's face, 0 (new) to 1 (full), on the evening of a Hijri day 1 to 30. */
    public static float moonLit(int hijriDay) {
        double age = Math.max(1, Math.min(30, hijriDay)) - 0.5;
        return (float) ((1 - Math.cos(2 * Math.PI * age / MONTH_DAYS)) / 2);
    }

    /** True while the moon grows (the first half of the Hijri month). */
    public static boolean moonWaxing(int hijriDay) {
        return hijriDay - 0.5 < MONTH_DAYS / 2;
    }
}
