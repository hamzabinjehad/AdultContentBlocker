package app.hisn.core;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public final class HabitDayTest {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError("Habit day: " + label);
    }

    public static void main(String[] args) {
        // Marks: a slip never hides a returned or sealed day.
        check(HabitDay.mark(true, 3, false) == HabitDay.Mark.SEALED, "sealed");
        check(HabitDay.mark(true, 3, true) == HabitDay.Mark.BACK, "slip but sealed is back");
        check(HabitDay.mark(false, 1, true) == HabitDay.Mark.BACK, "slip then a task is back");
        check(HabitDay.mark(false, 0, true) == HabitDay.Mark.NONE, "slip alone is open");
        check(HabitDay.mark(false, 2, false) == HabitDay.Mark.SOME, "some tasks");
        check(HabitDay.mark(false, 0, false) == HabitDay.Mark.NONE, "nothing");

        // The week runs Saturday to Friday. 27 Nov 2026 is a Friday, 21 Nov the Saturday before.
        long friday = LocalDate.of(2026, 11, 27).toEpochDay();
        long saturday = LocalDate.of(2026, 11, 21).toEpochDay();
        check(HabitDay.isFriday(friday), "27 Nov 2026 is a Friday");
        check(!HabitDay.isFriday(friday - 1), "26 Nov is not");
        for (long d = saturday; d <= friday; d++) check(HabitDay.weekStart(d) == saturday, "week start of " + d);
        check(HabitDay.weekStart(friday + 1) == friday + 1, "a Saturday starts its own week");
        check(HabitDay.lastFinishedWeek(friday) == saturday, "on Friday the harvest is this week");
        check(HabitDay.lastFinishedWeek(friday + 1) == saturday, "on Saturday it is the week just ended");
        check(HabitDay.lastFinishedWeek(friday - 1) == saturday - 7, "midweek it is the week before");
        check(HabitDay.weekStart(0) == -5 && HabitDay.weekStart(2) == 2, "around the epoch");

        // Gifts.
        HashSet<Integer> opened = new HashSet<>();
        check(HabitDay.dueGift(0, opened) == -1, "no gift before night 1");
        check(HabitDay.dueGift(1, opened) == 1, "night 1 gift due");
        check(HabitDay.dueGift(13, opened) == 1, "lowest unopened first");
        opened.addAll(Arrays.asList(1, 3, 7));
        check(HabitDay.dueGift(11, opened) == -1, "nothing due at 11");
        check(HabitDay.nextGift(11) == 12, "next is 12");
        check(HabitDay.dueGift(12, opened) == 12, "12 due at 12");
        check(HabitDay.onShelf(11, opened) == 3, "three on the shelf");
        check(HabitDay.nextGift(90) == -1, "nothing after 90");
        check(HabitDay.isGiftNight(40) && HabitDay.isGiftNight(30) && !HabitDay.isGiftNight(31), "gift nights");
        check(HabitDay.nextGift(21) == 30 && HabitDay.nextGift(30) == 40, "night 30 sits between 21 and 40");
        check(HabitDay.dueGift(5, null) == 1, "null opened set");

        // Hardest hours.
        int[] h = new int[24];
        check(HabitDay.hardestStart(h) == -1, "empty");
        h[23] = 2;
        check(HabitDay.hardestStart(h) == -1, "two moments say nothing");
        h[0] = 1;
        check(HabitDay.hardestStart(h) == 22, "earliest window holding all three wraps midnight");
        check(HabitDay.inWindow(h, 22) == 3, "window count");
        int[] spread = new int[24];
        spread[2] = 1; spread[8] = 1; spread[14] = 1; spread[20] = 1;
        check(HabitDay.hardestStart(spread) == -1, "spread out says nothing");
        check(HabitDay.hardestStart(new int[5]) == -1, "wrong length");

        // Suggestions: own words first, no duplicates, at most four.
        List<String> s = HabitDay.suggestions(4, Arrays.asList(" a ", "b"), Collections.singletonList("a"),
                Arrays.asList("", null, "c", "d", "e"));
        check(s.equals(Arrays.asList("a", "b", "c", "d")), "suggestions " + s);
        check(HabitDay.suggestions(4, (List<String>) null).isEmpty(), "null source");
        System.out.println("HabitDayTest passed");
    }
}
