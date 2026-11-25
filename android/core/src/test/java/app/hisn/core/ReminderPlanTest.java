package app.hisn.core;

import java.util.List;

public final class ReminderPlanTest {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError("ReminderPlan: " + label);
    }

    private static ReminderPlan.Day day() {
        ReminderPlan.Day d = new ReminderPlan.Day();
        // Fajr 05:00, Dhuhr 12:00, ʿAṣr 15:00, Maghrib 17:30, ʿIshāʾ 19:00.
        d.prayers = new int[]{300, 720, 900, 1050, 1140};
        d.dayOfWeek = 2;
        d.nights = 5;
        d.stations = new int[]{7, 14, 40, 90};
        return d;
    }

    private static ReminderPlan.Item find(List<ReminderPlan.Item> items, ReminderPlan.Kind kind) {
        for (ReminderPlan.Item item : items) if (item.kind == kind) return item;
        return null;
    }

    private static int count(List<ReminderPlan.Item> items, ReminderPlan.Kind kind) {
        int n = 0;
        for (ReminderPlan.Item item : items) if (item.kind == kind) n++;
        return n;
    }

    public static void main(String[] args) {
        ReminderPlan.Settings s = new ReminderPlan.Settings();
        List<ReminderPlan.Item> plan = ReminderPlan.forDay(s, day());
        check(plan.size() == 3, "an ordinary day: morning, reading, reckoning");
        check(plan.get(0).kind == ReminderPlan.Kind.MORNING && plan.get(0).minute == 420
                && plan.get(0).morning == ReminderPlan.Morning.SAYING, "the morning saying at 07:00");
        check(plan.get(1).kind == ReminderPlan.Kind.WIRD && plan.get(1).minute == 930, "the reading half an hour after ʿAṣr");
        check(plan.get(2).kind == ReminderPlan.Kind.EVENING && plan.get(2).minute == 1230, "the reckoning no earlier than 20:30");
        check(ReminderPlan.eveningMinute(1320) == 1350, "and no later than 22:30");

        s.on = false;
        check(ReminderPlan.forDay(s, day()).isEmpty(), "the master switch silences everything");
        s.on = true;

        ReminderPlan.Day done = day();
        done.readDone = true;
        done.reflectDone = true;
        done.openedMinute = 380;
        check(ReminderPlan.forDay(s, done).isEmpty(), "nothing is sent for what is already done or seen");
        done.openedMinute = 600;
        check(ReminderPlan.forDay(s, done).size() == 1, "opening the app later does not cancel the morning that was due earlier");

        ReminderPlan.Day station = day();
        station.nights = 7;
        station.openedMinute = 300;
        check(find(ReminderPlan.forDay(s, station), ReminderPlan.Kind.MORNING).morning == ReminderPlan.Morning.STATION,
                "a station is announced even after an early opening");
        station.nights = 1;
        check(find(ReminderPlan.forDay(s, station), ReminderPlan.Kind.MORNING).morning == ReminderPlan.Morning.FIRST_NIGHT,
                "the first night is announced");

        ReminderPlan.Day friday = day();
        friday.dayOfWeek = 5;
        check(find(ReminderPlan.forDay(s, friday), ReminderPlan.Kind.MORNING).morning == ReminderPlan.Morning.FRIDAY, "Friday has its own morning");

        s.morningAfterFajr = true;
        check(find(ReminderPlan.forDay(s, day()), ReminderPlan.Kind.MORNING).minute == 330, "after Fajr means half an hour after it");
        s.morningAfterFajr = false;
        s.morningMinute = 240;
        check(find(ReminderPlan.forDay(s, day()), ReminderPlan.Kind.MORNING).minute == 300, "a morning time before Fajr waits for Fajr");
        s.morningMinute = 420;

        s.prayers = true;
        ReminderPlan.Day prayed = day();
        prayed.prayedMask = 0b00011;
        plan = ReminderPlan.forDay(s, prayed);
        check(count(plan, ReminderPlan.Kind.PRAYER) == 3, "a ticked prayer is not announced");
        check(plan.get(plan.size() - 1).kind == ReminderPlan.Kind.EVENING, "sorted by time");
        ReminderPlan.Item asr = null;
        for (ReminderPlan.Item item : plan) if (item.prayer == 2) asr = item;
        check(asr != null && asr.minute == 890 && asr.key().equals("prayer2"), "ten minutes before the prayer");

        s.fast = true;
        ReminderPlan.Day sunday = day();
        sunday.dayOfWeek = 7;
        plan = ReminderPlan.forDay(s, sunday);
        check(plan.size() - count(plan, ReminderPlan.Kind.PRAYER) == ReminderPlan.DAILY_CAP, "never over the cap, prayers aside");
        check(find(plan, ReminderPlan.Kind.WIRD) == null && find(plan, ReminderPlan.Kind.FAST) != null,
                "over the cap the reading gives way first");
        check(find(ReminderPlan.forDay(s, day()), ReminderPlan.Kind.FAST) == null, "the fast is only the evening before Monday and Thursday");
        s.fast = false;
        s.prayers = false;

        ReminderPlan.Day away = day();
        away.daysSinceOpen = 3;
        plan = ReminderPlan.forDay(s, away);
        check(plan.size() == 1 && plan.get(0).morning == ReminderPlan.Morning.RETURN_3, "three days away: one word of return, nothing else");
        away.daysSinceOpen = 4;
        check(ReminderPlan.forDay(s, away).size() == 1, "then every other morning");
        away.daysSinceOpen = 5;
        check(ReminderPlan.forDay(s, away).isEmpty(), "with a silent day between");
        away.daysSinceOpen = 7;
        check(ReminderPlan.forDay(s, away).get(0).morning == ReminderPlan.Morning.RETURN_7, "a second word on day seven");
        away.daysSinceOpen = 12;
        check(ReminderPlan.forDay(s, away).isEmpty(), "after a week, weekdays are silent");
        away.dayOfWeek = 5;
        check(ReminderPlan.forDay(s, away).size() == 1, "and only Friday speaks");
        away.daysSinceOpen = 31;
        check(ReminderPlan.forDay(s, away).isEmpty(), "after a month, silence");
        s.prayers = true;
        check(count(ReminderPlan.forDay(s, away), ReminderPlan.Kind.PRAYER) == 5, "prayer times are a service and stay");

        System.out.println("ReminderPlan: ok");
    }
}
