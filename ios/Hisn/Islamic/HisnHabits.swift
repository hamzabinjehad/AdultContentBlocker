import Foundation
import SwiftUI
import UIKit
import UserNotifications
import WidgetKit

// The daily loop from the approved mockup (design/hisn-premium-habits-2026-11-27): open the day at Fajr with
// last night's intention, seal the day when its three tasks are done, gifts on the path, the shelf, the
// Friday harvest. The keys are the ones Android keeps, in the same store as today's tasks (UserDefaults,
// "hisn." prefix, the day as days since 1970 in the phone's calendar). A slip never removes a seal or a gift.

extension Notification.Name {
    /// A task was done or a day was sealed: Home, Progress and the shell look again.
    static let hisnHabitsChanged = Notification.Name("hisn.habits.changed")
    /// The evening reckoning was saved (with or without the day being sealed).
    static let hisnReckoningSaved = Notification.Name("hisn.reckoning.saved")
}

enum HisnHabits {
    /// Today's three, in the order the ring and the legend show them.
    static let tasks = ["adhkar", "read", "reflect"]
    private static var defaults: UserDefaults { .standard }

    static func taskName(_ task: String) -> String {
        switch task {
        case "adhkar": return ia("Adhkār", "الأذكار")
        case "read": return ia("Reading", "الوِرد")
        default: return ia("Reckoning", "المحاسبة")
        }
    }

    static func doneCount(_ day: Int = HisnJourney.today) -> Int { tasks.filter { HisnJourney.done($0, day: day) }.count }

    // MARK: Keys shared with Android

    static func sealed(_ day: Int) -> Bool { defaults.bool(forKey: "hisn.sealed.\(day)") }
    static func sealShown(_ day: Int) -> Bool { defaults.bool(forKey: "hisn.seal.shown.\(day)") }
    static func markSealShown(_ day: Int) { defaults.set(true, forKey: "hisn.seal.shown.\(day)") }
    static func opened(_ day: Int) -> Bool { defaults.bool(forKey: "hisn.opened.\(day)") }
    static func setOpened(_ day: Int) { defaults.set(true, forKey: "hisn.opened.\(day)") }
    /// The intention written in that evening's reckoning, for the next day.
    static func intent(_ day: Int) -> String? {
        let t = (defaults.string(forKey: "hisn.intent.\(day)") ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return t.isEmpty ? nil : t
    }
    static func setIntent(_ day: Int, _ text: String) {
        let t = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if t.isEmpty { defaults.removeObject(forKey: "hisn.intent.\(day)") } else { defaults.set(t, forKey: "hisn.intent.\(day)") }
    }
    static var giftsOpened: Set<Int> {
        get { Set(defaults.array(forKey: "hisn.gifts.opened") as? [Int] ?? []) }
        set { defaults.set(Array(newValue).sorted(), forKey: "hisn.gifts.opened") }
    }
    static func harvestPick(_ saturday: Int) -> String? { defaults.string(forKey: "hisn.harvest.pick.\(saturday)") }
    static func setHarvestPick(_ saturday: Int, _ text: String?) {
        if let text { defaults.set(text, forKey: "hisn.harvest.pick.\(saturday)") } else { defaults.removeObject(forKey: "hisn.harvest.pick.\(saturday)") }
    }

    /// After every task: seals the day once all three are done (never unset), refreshes the widget and the
    /// evening reminder, and tells the screens.
    static func taskDone(day: Int = HisnJourney.today) {
        if doneCount(day) == tasks.count && !sealed(day) { defaults.set(true, forKey: "hisn.sealed.\(day)") }
        // A finished reading or a sealed day takes its reminder back.
        Task { await HisnReminders.reschedule() }
        HisnHabitSnapshot.write()
        NotificationCenter.default.post(name: .hisnHabitsChanged, object: nil)
    }

    // MARK: Weeks run Saturday to Friday

    /// Day 2 since 1970 (3 January 1970) was a Saturday.
    static func saturday(of day: Int) -> Int { day - (((day - 2) % 7) + 7) % 7 }
    static func isFriday(_ day: Int = HisnJourney.today) -> Bool {
        #if DEBUG
        // `-hisnFriday YES` shows today as a Friday, so the Friday card can be seen on any day. Debug builds only.
        if day == HisnJourney.today, UserDefaults.standard.bool(forKey: "hisnFriday") { return true }
        #endif
        return saturday(of: day) + 6 == day
    }
    /// The week to look back on: this one on Friday, otherwise the last one that ended.
    static var lastFinishedWeek: Int {
        let sat = saturday(of: HisnJourney.today)
        return isFriday() ? sat : sat - 7
    }

    enum DayState { case sealed, slipBack, partial, open, future }

    /// Sealed comes first: a hard day can still be sealed. A slip the person came back from shows green.
    static func state(_ day: Int) -> DayState {
        let today = HisnJourney.today
        if day > today { return .future }
        if sealed(day) { return .sealed }
        if HisnJourney.slipped(day) && day >= HisnJourney.startDay && cameBack(after: day) { return .slipBack }
        if doneCount(day) > 0 { return .partial }
        return .open
    }

    /// Came back after a slip: any of the three done that day or on a day since.
    static func cameBack(after day: Int) -> Bool {
        (day...HisnJourney.today).contains { doneCount($0) > 0 }
    }

    static var sealedTotal: Int {
        let start = min(HisnJourney.startDay, HisnJourney.today)
        return (start...HisnJourney.today).filter { sealed($0) }.count
    }
    static func sealedIn(weekOf saturday: Int) -> Int { (saturday..<(saturday + 7)).filter { $0 <= HisnJourney.today && sealed($0) }.count }

    // MARK: Words

    /// "ليلة واحدة", "ليلتين", "3 ليالٍ", "11 ليلة", as Arabic counts nights. `bare` drops "واحدة" after one.
    static func nightsAr(_ n: Int, bare: Bool = false) -> String {
        switch n {
        case 1: return bare ? "ليلة" : "ليلة واحدة"
        case 2: return "ليلتين"
        case 3...10: return "\(n) ليالٍ"
        default: return "\(n) ليلة"
        }
    }
    static func nightsEn(_ n: Int) -> String { n == 1 ? "1 night" : "\(n) nights" }
    static func daysAr(_ n: Int) -> String {
        switch n {
        case 1: return "يوم واحد"
        case 2: return "يومان"
        case 3...10: return "\(n) أيام"
        default: return "\(n) يومًا"
        }
    }

    // MARK: Intention suggestions

    static let fixedIntentions: [(String, String)] = [("Phone outside the room", "الهاتف خارج الغرفة"),
                                                      ("Morning adhkār", "أذكار الصباح"),
                                                      ("A walk after ʿAṣr", "مشي بعد العصر")]

    /// Up to four: this week's harvest pick and the person's own earlier intentions first, then the fixed ones.
    static func intentionSuggestions(for day: Int = HisnJourney.today) -> [String] {
        var out: [String] = []
        func add(_ s: String?) {
            guard let s = s?.trimmingCharacters(in: .whitespacesAndNewlines), !s.isEmpty, !out.contains(s), out.count < 4 else { return }
            out.append(s)
        }
        let sat = saturday(of: day)
        add(harvestPick(sat - 7)); add(harvestPick(sat))
        for back in 1...21 { add(intent(day - back)) }
        for f in fixedIntentions { add(ia(f.0, f.1)) }
        return out
    }
}

// MARK: - Gifts on the path

struct HisnGift: Identifiable {
    let night: Int
    let icon: String
    let en, ar: String
    /// A piece of the saying's own text in the library; the saying is found by it, so it never drifts.
    let sayingKey: String
    var id: Int { night }
    var name: String { ia(en, ar) }
}

enum HisnGifts {
    static let all = [
        HisnGift(night: 1, icon: "gift_candle", en: "Candle", ar: "الشمعة", sayingKey: "وصدأ القلب الغفلة والهوى"),
        HisnGift(night: 3, icon: "gift_hilal", en: "Crescent", ar: "الهلال", sayingKey: "ولابد للمؤمن من صبر قليل"),
        HisnGift(night: 7, icon: "medal", en: "Medal", ar: "الوسام", sayingKey: "كلّ يوم لا يعصى الله فيه فهو عيد"),
        HisnGift(night: 12, icon: "gift_oil_lamp", en: "Lamp", ar: "السراج", sayingKey: "فتنة الشبهات: تدفع باليقين"),
        HisnGift(night: 14, icon: "lantern", en: "Lantern", ar: "الفانوس", sayingKey: "العمل بالحسنة نور في القلب"),
        HisnGift(night: 21, icon: "gift_full_moon", en: "Full moon", ar: "البدر", sayingKey: "ومن ترك ما تهواه نفسه من الشهوات لله"),
        HisnGift(night: 30, icon: "olive", en: "Olive branch", ar: "غصن الزيتون", sayingKey: "عوّد نفسه مخالفة الهوى"),
        HisnGift(night: 40, icon: "gift_dome", en: "Dome", ar: "القبّة", sayingKey: "وإن الهمة لتغلي في القلوب"),
        HisnGift(night: 90, icon: "gift_fortress", en: "Fortress", ar: "الحصن", sayingKey: "لا يُحْرِزُ العبادُ أنفسَهم منه")
    ]

    static func saying(_ g: HisnGift) -> HisnSaying? { HisnSayings.shared.all.first { $0.text.contains(g.sayingKey) } }
    static func gift(_ night: Int) -> HisnGift? { all.first { $0.night == night } }
    static func onShelf(_ g: HisnGift) -> Bool { HisnHabits.giftsOpened.contains(g.night) }
    /// The first gift reached and not yet put on the shelf.
    static func waiting(nights: Int = HisnJourney.nights) -> HisnGift? { all.first { nights >= $0.night && !onShelf($0) } }
    static func next(nights: Int = HisnJourney.nights) -> HisnGift? { all.first { $0.night > nights } }

    /// Puts the gift on the shelf and its saying among the saved sayings.
    static func putOnShelf(_ g: HisnGift) {
        var opened = HisnHabits.giftsOpened; opened.insert(g.night); HisnHabits.giftsOpened = opened
        if let s = saying(g) { var saved = HisnSayings.shared.saved; saved.insert(s.index); HisnSayings.shared.saved = saved }
        NotificationCenter.default.post(name: .hisnHabitsChanged, object: nil)
    }
}

// MARK: - The widget's snapshot

/// A few numbers in the App Group for the Home and Lock Screen widgets; never notes, slips or anything blocked.
enum HisnHabitSnapshot {
    static let key = "hisn.widget.snapshot"

    static func write() {
        guard let shared = UserDefaults(suiteName: Edition.appGroup) else { return }
        var times: [Double] = []
        for off in 0..<2 {
            guard let date = Calendar.current.date(byAdding: .day, value: off, to: Date()) else { continue }
            let start = Calendar.current.startOfDay(for: date)
            times += HisnPrayers.times(on: date).five.map { start.addingTimeInterval(Double($0) * 60).timeIntervalSince1970 }
        }
        let today = HisnJourney.today
        shared.set([
            "day": today,
            "nights": HisnJourney.nights,
            "done": HisnHabits.tasks.map { HisnJourney.done($0, day: today) },
            "sealed": HisnHabits.sealed(today),
            "times": times,
            "ar": hisnArabic(),
            // The library's saying for today and the next two days, for the saying widget: public words
            // from the books, never anything the person wrote.
            "sayings": (0..<3).compactMap { off -> [String: Any]? in
                guard let q = HisnSayings.shared.daily(day: today + off) else { return nil }
                return ["day": today + off, "text": q.text, "source": q.source]
            },
            "updated": Date().timeIntervalSince1970
        ] as [String: Any], forKey: key)
        WidgetCenter.shared.reloadAllTimelines()
    }
}

// MARK: - The evening reminder

extension HisnHabits {
    static let reckoningIDs = (0..<8).map { "hisn.reckoning.\($0)" }

    /// After ʿIshāʾ (the app's own time for the person's city), only on days still open. Re-planned on every
    /// open and when a day is sealed, so a sealed day gets nothing. Today and the two days after it only:
    /// like Android, the reckoning stops asking once the app has been left unopened for three days.
    static func scheduleReckoning(_ center: UNUserNotificationCenter) async {
        center.removePendingNotificationRequests(withIdentifiers: reckoningIDs + ["hisn.reckoning"])
        for i in 0..<3 {
            let day = HisnJourney.today + i
            guard !sealed(day), let date = Calendar.current.date(byAdding: .day, value: i, to: Date()) else { continue }
            let minute = min(HisnPrayers.times(on: date).five[4] + 30, 23 * 60 + 45)
            var parts = Calendar.current.dateComponents([.year, .month, .day], from: date)
            parts.hour = minute / 60; parts.minute = minute % 60
            guard let when = Calendar.current.date(from: parts), when > Date() else { continue }
            let content = UNMutableNotificationContent()
            content.title = ia("Your day is not sealed yet", "بقي ختم يومك")
            content.body = ia("One minute, then sleep on an intention.", "دقيقة واحدة، ثم نم على نيّة.")
            try? await center.add(UNNotificationRequest(identifier: "hisn.reckoning.\(i)", content: content,
                                                        trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
        }
    }
}
