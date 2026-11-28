import Foundation
import UserNotifications

// Which reminders the Islamic edition sends on one day, and when: the same rules as Android's
// app.hisn.core.ReminderPlan, so the two phones speak equally often.
//
//  - A reminder for something already done is not sent.
//  - At most `dailyCap` a day, prayer times aside.
//  - Nothing after `quietFrom`, and nothing before Fajr except the prayer reminders.
//  - The longer the app stays unopened, the less it says: after three days one word of return, then
//    every other morning, one more word on day seven, then Fridays only, and after `silentAfter`
//    days nothing.
//
// Plain data in, plain data out.
enum HisnReminderPlan {
    static let dailyCap = 3
    static let quietFrom = 22 * 60 + 45
    static let silentAfter = 30

    enum Kind: String { case morning, prayer, wird, fast, evening }
    enum Morning { case saying, firstNight, station, friday, return3, return7 }

    struct Item: Equatable {
        let kind: Kind
        /// Minutes after midnight.
        let minute: Int
        /// The prayer (0 Fajr … 4 ʿIshāʾ) for `.prayer`, else -1.
        var prayer = -1
        var morning: Morning?
    }

    struct Settings {
        var on = true
        var morning = true
        /// True: half an hour after Fajr. False: at `morningMinute`.
        var morningAfterFajr = false
        var morningMinute = 7 * 60
        var prayers = false
        var prayerLead = 10
        var wird = true
        var evening = true
        var fast = false
    }

    struct Day {
        /// Fajr, Dhuhr, ʿAṣr, Maghrib, ʿIshāʾ in minutes after midnight.
        var prayers = [0, 0, 0, 0, 0]
        /// 1 Monday … 7 Sunday.
        var dayOfWeek = 1
        var nights = 0
        var stations: [Int] = []
        /// Days since the app was last opened; 0 when it was opened today.
        var daysSinceOpen = 0
        /// Minute of today's first opening, or -1.
        var openedMinute = -1
        var readDone = false
        var reflectDone = false
        /// Bit i set: prayer i ticked.
        var prayedMask = 0
    }

    /// The day's reminders, earliest first.
    static func forDay(_ s: Settings, _ d: Day) -> [Item] {
        guard s.on else { return [] }
        var out: [Item] = []
        let fajr = d.prayers[0]
        if s.prayers {
            for i in 0..<5 where d.prayedMask & (1 << i) == 0 {
                out.append(Item(kind: .prayer, minute: clamp(d.prayers[i] - s.prayerLead), prayer: i))
            }
        }
        if d.daysSinceOpen > silentAfter { return sorted(out) }

        var own: [Item] = []
        if let m = morning(s, d) { own.append(Item(kind: .morning, minute: morningMinute(s, fajr), morning: m)) }
        if d.daysSinceOpen <= 2 {
            // ʿAṣr plus half an hour: the day is turning and the reading is short.
            if s.wird && !d.readDone { own.append(Item(kind: .wird, minute: clamp(d.prayers[2] + 30))) }
            // The evening before a Monday or a Thursday.
            if s.fast && (d.dayOfWeek == 7 || d.dayOfWeek == 3) { own.append(Item(kind: .fast, minute: clamp(d.prayers[3] + 45))) }
            if s.evening && !d.reflectDone { own.append(Item(kind: .evening, minute: eveningMinute(d.prayers[4]))) }
        }
        own = sorted(own)
        // Over the cap, the reading gives way first, then the fast: the morning and the reckoning are
        // the day's two ends.
        while own.count > dailyCap {
            if let i = own.firstIndex(where: { $0.kind == .wird }) ?? own.firstIndex(where: { $0.kind == .fast }) { own.remove(at: i) }
            else { own.removeLast() }
        }
        out += own.filter { $0.minute <= quietFrom && $0.minute >= fajr }
        return sorted(out)
    }

    private static func morning(_ s: Settings, _ d: Day) -> Morning? {
        guard s.morning else { return nil }
        let away = d.daysSinceOpen
        if away == 3 { return .return3 }
        if away == 7 { return .return7 }
        if away > 7 { return d.dayOfWeek == 5 ? .friday : nil }
        if away > 3 { return away % 2 == 0 ? .saying : nil }
        // A station is news even to someone who already opened the app this morning.
        if d.nights == 1 { return .firstNight }
        if d.stations.contains(d.nights) { return .station }
        if d.openedMinute >= 0 && d.openedMinute <= morningMinute(s, d.prayers[0]) { return nil }
        return d.dayOfWeek == 5 ? .friday : .saying
    }

    static func morningMinute(_ s: Settings, _ fajr: Int) -> Int {
        s.morningAfterFajr ? clamp(fajr + 30) : max(clamp(s.morningMinute), fajr)
    }

    /// Three quarters of an hour after ʿIshāʾ, kept between 20:30 and 22:30.
    static func eveningMinute(_ isha: Int) -> Int { max(20 * 60 + 30, min(22 * 60 + 30, isha + 45)) }

    /// Stable: two reminders at the same minute keep the order they were added in.
    private static func sorted(_ items: [Item]) -> [Item] {
        items.enumerated().sorted { ($0.element.minute, $0.offset) < ($1.element.minute, $1.offset) }.map(\.element)
    }

    private static func clamp(_ minute: Int) -> Int { max(0, min(1439, minute)) }
}

// MARK: - On this phone
//
// An iPhone app cannot decide at the reminder's own minute, as Android does: reminders are handed to the
// system ahead of time. So each opening plans the coming days as if the app were not opened again
// (day 3 gets the word of return, later days thin out, after thirty nothing), and the next opening
// replaces the lot with a fresh plan. A day's reading reminder is dropped the moment the reading is done,
// because finishing a task re-plans.

extension HisnReminderPlan {
    private static var defaults: UserDefaults { .standard }
    static let horizon = 30
    static var ownIDs: [String] { (0...horizon).flatMap { d in ["morning", "wird", "fast"].map { "hisn.\($0).\(d)" } } + (0..<3).map { "hisn.hard.\($0)" } }

    /// The person's choices. The fast starts from their own onboarding answer.
    static var settings: Settings {
        var s = Settings()
        let goals = (defaults.string(forKey: "hisn.onboard.goals") ?? "").split(separator: ",").map(String.init)
        s.morning = defaults.object(forKey: "hisn.remind.morning") as? Bool ?? true
        s.morningAfterFajr = defaults.bool(forKey: "hisn.remind.morning.fajr")
        s.wird = defaults.object(forKey: "hisn.remind.wird") as? Bool ?? true
        s.fast = defaults.object(forKey: "hisn.remind.fast") as? Bool ?? goals.contains("fast")
        return s
    }

    /// The app came to the front: absence is counted from here.
    static func opened(_ now: Date = Date()) {
        let today = HisnJourney.dayNumber(now)
        let minute = HisnPrayers.nowMinutes(now)
        // The day's first opening from 04:00 on: a look at the phone after midnight is still last night.
        if minute >= 4 * 60 && defaults.object(forKey: "hisn.open.day") as? Int != today {
            defaults.set(today, forKey: "hisn.open.day")
            defaults.set(minute, forKey: "hisn.open.minute")
        }
    }

    static func day(offset: Int, now: Date = Date()) -> (day: Day, date: Date)? {
        guard let date = Calendar.current.date(byAdding: .day, value: offset, to: now) else { return nil }
        let number = HisnJourney.today + offset
        var d = Day()
        d.prayers = HisnPrayers.times(on: date).five
        d.dayOfWeek = (Calendar(identifier: .gregorian).component(.weekday, from: date) + 5) % 7 + 1
        d.nights = HisnJourney.nights + offset
        d.stations = HisnJourney.stations.map(\.nights)
        d.daysSinceOpen = offset
        if offset == 0, defaults.object(forKey: "hisn.open.day") as? Int == number { d.openedMinute = defaults.integer(forKey: "hisn.open.minute") }
        d.readDone = HisnJourney.done("read", day: number)
        d.reflectDone = HisnHabits.sealed(number)
        return (d, date)
    }

    /// Plans the morning word, the reading and the fast. Prayer times and the reckoning keep their own
    /// planners; the plan still counts the reckoning, so the daily cap holds across all of them.
    static func schedule(_ center: UNUserNotificationCenter, now: Date = Date()) async {
        center.removePendingNotificationRequests(withIdentifiers: ownIDs)
        let s = settings
        await scheduleHard(center, now: now)
        for offset in 0...horizon {
            guard let (d, date) = day(offset: offset, now: now) else { continue }
            for item in forDay(s, d) where item.kind == .morning || item.kind == .wird || item.kind == .fast {
                var parts = Calendar.current.dateComponents([.year, .month, .day], from: date)
                parts.hour = item.minute / 60; parts.minute = item.minute % 60
                guard let when = Calendar.current.date(from: parts), when > now else { continue }
                let words = note(item, d, dayNumber: HisnJourney.today + offset)
                let content = UNMutableNotificationContent()
                content.title = words.title
                content.body = words.body
                try? await center.add(UNNotificationRequest(identifier: "hisn.\(item.kind.rawValue).\(offset)", content: content,
                                                            trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
            }
        }
    }

    // MARK: Before the hard hours
    //
    // Asked for from the Friday harvest, which finds the three hours most of the week's victories fell in.
    // A quarter of an hour before them, today and the two days after: like the rest, it stops when the
    // app is left unopened.

    /// The first of the person's hard hours (0 to 23), or nil while the reminder is off.
    static var hardHour: Int? { defaults.object(forKey: "hisn.remind.hard.hour") as? Int }
    static func setHardHour(_ hour: Int?) {
        if let hour { defaults.set(hour, forKey: "hisn.remind.hard.hour") } else { defaults.removeObject(forKey: "hisn.remind.hard.hour") }
        Task { await HisnReminders.reschedule() }
    }
    static func hardMinute(_ hour: Int) -> Int { (hour * 60 - 15 + 1440) % 1440 }

    /// Turns the reminder on, asking for notifications first if they are off. False when the person says no.
    static func remindBefore(hour: Int) async -> Bool {
        if !HisnReminders.wanted, !(await HisnReminders.enable()) { return false }
        setHardHour(hour)
        return true
    }

    private static func scheduleHard(_ center: UNUserNotificationCenter, now: Date) async {
        guard let hour = hardHour else { return }
        let minute = hardMinute(hour)
        for offset in 0..<3 {
            guard let date = Calendar.current.date(byAdding: .day, value: offset, to: now) else { continue }
            var parts = Calendar.current.dateComponents([.year, .month, .day], from: date)
            parts.hour = minute / 60; parts.minute = minute % 60
            guard let when = Calendar.current.date(from: parts), when > now else { continue }
            let content = UNMutableNotificationContent()
            content.title = ia("Your hard hours start at \(HisnPrayerTimes.hhmm(hour * 60))", "ساعاتك الصعبة تبدأ عند \(HisnPrayerTimes.hhmm(hour * 60))")
            content.body = ia("Make wuḍūʾ, seek refuge in Allah, and put the phone away for this hour.", "توضّأ، واستعذ بالله، وأبعِد الهاتف عنك هذه الساعة.")
            try? await center.add(UNNotificationRequest(identifier: "hisn.hard.\(offset)", content: content,
                                                        trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
        }
    }

    // The words: Android's HisnReminderWords. A scholar's words are quoted as printed, with the book and
    // page. Nothing names what was blocked; a notification can be read on a lock screen by anyone.

    private static let morningTitles = [("Wisdom for today", "حكمة اليوم"), ("From the scholars", "من كلام العلماء"), ("A word for your morning", "كلمة لصباحك")]

    private static func nightsWords(_ n: Int) -> String {
        if !hisnArabic() { return n == 1 ? "1 night" : "\(n) nights" }
        return n == 1 ? "ليلة واحدة" : n == 2 ? "ليلتان" : n <= 10 ? "\(n) ليالٍ" : "\(n) ليلة"
    }

    static func note(_ item: Item, _ d: Day, dayNumber: Int) -> (title: String, body: String) {
        switch item.kind {
        case .wird:
            // The verse is named only for today; a later day's is not known to this file.
            let ref = dayNumber == HisnJourney.today ? HisnReadingView.todayRef : nil
            return (ia("Today's reading", "ورد اليوم"),
                    ref.map { ia("\($0.en) · a few verses, two minutes.", "\($0.ar) · آيات قليلة، دقيقتان.") }
                        ?? ia("A few verses, two minutes.", "آيات قليلة، دقيقتان."))
        case .fast:
            let monday = d.dayOfWeek == 7
            return (monday ? ia("Tomorrow is Monday", "غدًا الاثنين") : ia("Tomorrow is Thursday", "غدًا الخميس"),
                    ia("Fasting Mondays and Thursdays is a goal you chose. Make the intention tonight.",
                       "صيام الاثنين والخميس من الأهداف التي اخترتها. انوِ من الليلة."))
        case .morning:
            switch item.morning ?? .saying {
            case .firstNight:
                return (ia("Your first night has passed", "مرّت ليلتك الأولى"),
                        ia("Alḥamdulillāh. Today: the morning adhkār and a short reading, then the reckoning tonight.",
                           "الحمد لله. اليوم أذكار الصباح وورد قصير، ثم المحاسبة قبل النوم."))
            case .station:
                let station = HisnJourney.stations.last { $0.nights <= d.nights }
                return (rtlIfArabic(nightsWords(d.nights) + (station.map { " · " + (hisnArabic() ? $0.ar : $0.en) } ?? "")),
                        ia("Alḥamdulillāh, by whose favour good things are completed. Open to see your path.",
                           "الحمد لله الذي بنعمته تتمّ الصالحات. افتح لترى طريقك."))
            case .friday:
                return (ia("It is Friday", "اليوم الجمعة"),
                        ia("Sūrat al-Kahf, and many blessings on the Prophet ﷺ.", "سورة الكهف، وأكثِر من الصلاة على النبي ﷺ."))
            case .return3:
                return (rtl("لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ"),
                        ia("az-Zumar 53 · Today's reading is short: two minutes.", "الزمر 53 · ورد اليوم قصير، دقيقتان."))
            case .return7:
                // الفوائد، ص 55 (ط عطاءات العلم); see design/hisn-unchaind-2026-11-23/SOURCES.md.
                return (ia("From Ibn al-Qayyim", "كن خفيفَ النوم"),
                        rtl("«لا بدّ من سِنة الغفلة ورُقاد الهوى، ولكن كن خفيفَ النوم؛ فحُرّاسُ البلد يصيحون: دنا الصباح!»") + "\n"
                            + (hisnArabic() ? rtl("— ابن القيم · الفوائد، ص 55") : "— Ibn al-Qayyim · الفوائد, p. 55"))
            case .saying:
                let t = morningTitles[((dayNumber % morningTitles.count) + morningTitles.count) % morningTitles.count]
                guard let saying = HisnSayings.shared.note(day: dayNumber) else {
                    return (ia(t.0, t.1), ia("The morning adhkār: three minutes, with a counter.", "أذكار الصباح: 3 دقائق مع العدّاد."))
                }
                // A short saying, whole, so it can be read without opening anything.
                let source = "— " + saying.source.replacingOccurrences(of: "\u{200E}", with: "").replacingOccurrences(of: "\u{200F}", with: "")
                return (ia(t.0, t.1), rtl("«\(saying.text)»") + "\n" + (hisnArabic() ? rtl(source) : source))
            }
        case .prayer, .evening:
            return ("", "")
        }
    }

    private static func rtlIfArabic(_ text: String) -> String { hisnArabic() ? rtl(text) : text }
}
