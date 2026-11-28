package app.hisn.core;

public final class HardHourTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Hard hour: " + label); }

    public static void main(String[] args) {
        int at = 22;   // hard hours from 22:00
        check(!HardHour.offer(-1, 21 * 60 + 40, false), "unknown hours offer nothing");
        check(!HardHour.offer(at, 20 * 60, false), "two hours early is too early");
        check(HardHour.offer(at, 21 * 60 + 30, false), "thirty minutes before, the card is there");
        check(HardHour.offer(at, 21 * 60 + 59, false), "one minute before");
        check(HardHour.offer(at, 22 * 60 + 40, false), "and for the first hour of them");
        check(!HardHour.offer(at, 23 * 60 + 1, false), "then it goes");
        check(!HardHour.offer(at, 21 * 60 + 40, true), "once answered, not again that day");
        // Hard hours that start just after midnight are offered late in the evening before.
        check(HardHour.offer(0, 23 * 60 + 45, false), "a window at 00:00 is offered at 23:45");
        check(HardHour.minutesTo(0, 23 * 60 + 45) == 15, "fifteen minutes to midnight");
        check(HardHour.minutesTo(at, 22 * 60 + 20) == -20, "twenty minutes in");
        // Closing the feeds covers the lead and the three hard hours, up to the limit.
        check(HardHour.coverMinutes(at, 21 * 60 + 40, 240) == 200, "twenty minutes plus three hours");
        check(HardHour.coverMinutes(at, 22 * 60 + 30, 240) == 150, "half an hour in, what is left");
        check(HardHour.coverMinutes(at, 21 * 60 + 30, 120) == 120, "never past the limit");
        System.out.println("HardHour tests passed (offered shortly before the person's own hard hours, once a day, never guessed)");
    }
}
