package app.hisn.core;

public final class SkyClockTest {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError("SkyClock: " + label);
    }

    private static int at(int h, int m) {
        return h * 60 + m;
    }

    public static void main(String[] args) {
        // Berlin, late November: Fajr 05:43, sunrise 07:47, Dhuhr 11:55, Asr 13:41, Maghrib 16:00, Isha 17:57.
        int[] winter = {at(5, 43), at(7, 47), at(11, 55), at(13, 41), at(16, 0), at(17, 57)};
        // Night is 16:00 to 05:43 = 823 minutes; its last third starts 548 minutes in, at 01:08.
        check(SkyClock.phase(at(0, 30), winter) == SkyClock.ISHA, "after midnight, before the last third");
        check(SkyClock.phase(at(1, 8), winter) == SkyClock.SAHAR, "the last third begins");
        check(SkyClock.phase(at(5, 42), winter) == SkyClock.SAHAR, "a minute before Fajr");
        check(SkyClock.phase(at(5, 43), winter) == SkyClock.FAJR, "Fajr");
        check(SkyClock.phase(at(8, 31), winter) == SkyClock.FAJR, "dawn colours stay 45 minutes past sunrise");
        check(SkyClock.phase(at(8, 32), winter) == SkyClock.DAY, "then day");
        check(SkyClock.phase(at(13, 40), winter) == SkyClock.DAY, "a minute before Asr");
        check(SkyClock.phase(at(13, 41), winter) == SkyClock.ASR, "Asr");
        check(SkyClock.phase(at(15, 39), winter) == SkyClock.ASR, "still Asr");
        check(SkyClock.phase(at(15, 40), winter) == SkyClock.MAGHRIB, "sunset sky 20 minutes before Maghrib");
        check(SkyClock.phase(at(17, 56), winter) == SkyClock.MAGHRIB, "until Isha");
        check(SkyClock.phase(at(17, 57), winter) == SkyClock.ISHA, "Isha");
        check(SkyClock.phase(at(23, 59), winter) == SkyClock.ISHA, "late evening");

        // A short summer night: Maghrib 21:30, Fajr 03:00 (330 minutes); the last third starts at 01:10.
        int[] summer = {at(3, 0), at(4, 50), at(13, 10), at(17, 20), at(21, 30), at(23, 20)};
        check(SkyClock.phase(at(23, 30), summer) == SkyClock.ISHA, "summer Isha");
        check(SkyClock.phase(at(1, 10), summer) == SkyClock.SAHAR, "summer last third");
        // Far north, where Isha is not later than Maghrib: the sunset sky ends after 75 minutes.
        int[] north = {at(2, 0), at(3, 30), at(13, 0), at(18, 0), at(22, 30), at(22, 30)};
        check(SkyClock.phase(at(23, 0), north) == SkyClock.MAGHRIB, "no Isha: still sunset");
        check(SkyClock.phase(at(23, 50), north) != SkyClock.MAGHRIB, "no Isha: sunset ends");
        // Every minute of a day gets a sky.
        for (int m = 0; m < 1440; m++) {
            int p = SkyClock.phase(m, winter);
            check(p >= SkyClock.SAHAR && p <= SkyClock.ISHA, "minute " + m);
        }

        check(SkyClock.nightProgress(at(12, 0), winter) == 0f, "no night progress by day");
        check(SkyClock.nightProgress(at(16, 0), winter) == 0f, "night starts at Maghrib");
        check(Math.abs(SkyClock.nightProgress(at(22, 51), winter) - 0.5f) < 0.01f, "half the night at 22:51");
        check(SkyClock.nightProgress(at(5, 42), winter) > 0.99f, "night ends at Fajr");

        check(SkyClock.moonLit(1) < 0.02f, "a thread of a crescent on the 1st");
        check(SkyClock.moonLit(14) > 0.97f && SkyClock.moonLit(15) > 0.97f, "full on the white days");
        check(SkyClock.moonLit(7) > 0.35f && SkyClock.moonLit(7) < 0.5f, "about half on the 7th");
        check(SkyClock.moonLit(29) < 0.05f, "nearly gone on the 29th");
        check(SkyClock.moonWaxing(3) && SkyClock.moonWaxing(14) && !SkyClock.moonWaxing(16) && !SkyClock.moonWaxing(27), "waxing then waning");
        System.out.println("SkyClock: ok");
    }
}
