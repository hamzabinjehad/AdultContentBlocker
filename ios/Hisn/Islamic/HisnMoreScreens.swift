import SwiftUI
import CoreLocation
import UIKit
import DeviceActivity
import ManagedSettings
import FamilyControls

// The prototype's remaining screens on iPhone: "I'm about to give in" (support), the milestone,
// prayer calm, the settings page and the content shield page.

// MARK: - Support

/// What to do with this minute, Islam's advice first, as the prototype's support page.
struct HisnSupportView: View {
    @Environment(\.hisnLook) private var look
    let onBreathe: () -> Void
    let onClose: () -> Void
    var onNotNow: () -> Void = {}
    var body: some View {
        ZStack {
            LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Text(ia("Get support", "اطلب العون")).font(HisnFont.body(17, .bold)).foregroundColor(look.helpInk)
                    Spacer()
                    Button(action: onClose) { Image(systemName: "xmark").font(.system(size: 17, weight: .semibold)).foregroundColor(look.helpInk).frame(width: 44, height: 44) }
                        .accessibilityLabel(ia("Close", "إغلاق"))
                }
                .padding(.horizontal, 18)
                ScrollView {
                    VStack(spacing: 10) {
                        Text(ia("Wait… you haven't fallen yet", "انتظر… لم تسقط بعد")).font(HisnFont.title(26)).foregroundColor(look.helpInk)
                            .multilineTextAlignment(.center)
                        Text(ia("How do you want to get through this minute? You have the strength for it.", "كيف تريد أن تتجاوز هذه الدقيقة؟ عندك القوّة لذلك."))
                            .font(HisnFont.body(14.5)).foregroundColor(look.helpInk.opacity(0.8)).multilineTextAlignment(.center).padding(.bottom, 6)
                        Button(action: onNotNow) {
                            HStack(spacing: 12) {
                                HisnIcon("hourglass", 40)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(ia("Not now… in 15 minutes", "ليس الآن… بعد 15 دقيقة")).font(HisnFont.body(16, .bold))
                                    Text(ia("Put the urge off and take six steps, one by one.", "أجّل الرغبة، وامشِ ست خطوات واحدة بعد أخرى.")).font(HisnFont.body(13)).opacity(0.8)
                                }
                                Spacer(minLength: 0)
                            }
                            .foregroundColor(look.helpInk).padding(14).background(panel)
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(look.help, lineWidth: 1.5))
                        }
                        .buttonStyle(.plain)
                        Button(action: onBreathe) {
                            HStack(spacing: 12) {
                                HisnIcon("misbaha", 40)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(ia("Breathe with dhikr", "تنفّس مع الذكر")).font(HisnFont.body(16, .bold))
                                    Text(ia("Three slow breaths with astaghfirullāh. 30 seconds.", "ثلاثة أنفاس هادئة مع الاستغفار. 30 ثانية.")).font(HisnFont.body(13)).opacity(0.8)
                                }
                                Spacer(minLength: 0)
                            }
                            .foregroundColor(look.helpInk).padding(14).background(panel)
                        }
                        .buttonStyle(.plain)
                        HisnTricksCard()
                        ForEach(Array(HisnContent.advice.enumerated()), id: \.offset) { _, advice in
                            VStack(alignment: .leading, spacing: 8) {
                                HStack(spacing: 10) {
                                    if let icon = advice.icon { HisnIcon(icon, 34) }
                                    Text(ia(advice.en, advice.ar)).font(HisnFont.body(16, .bold)).foregroundColor(look.helpInk)
                                    Spacer(minLength: 0)
                                }
                                HisnVerse(text: advice.verse, ref: hisnArabic() ? rtl(advice.refAr) : "“\(advice.meaning)” (Pickthall) · \(advice.refEn)", size: 19, ink: look.helpInk)
                                Text(ia(advice.bodyEn, advice.bodyAr)).font(HisnFont.body(13.5)).foregroundColor(look.helpInk.opacity(0.85))
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            .padding(14).background(panel)
                        }
                        HisnQuote(text: "يا مُعرقلًا في شَرَك الهوى، جَمزةُ عزمٍ وقد خرقتَ الشبكة.",
                                  source: ia("Ibn al-Qayyim, al-Fawāʾid, p. 95", "ابن القيم، الفوائد، ص 95"),
                                  english: "You who are tangled in the snare of desire: one leap of resolve and you have torn the net.", ink: look.helpInk)
                            .padding(.top, 8)
                    }
                    .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
                }
            }
        }
        .preferredColorScheme(look.dark ? .dark : .light)
    }
    private var panel: some View { RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)) }
}

// MARK: - Milestone

enum HisnMilestones {
    private static let key = "hisn.milestones.shown"
    /// The station to celebrate now, or nil. Stations already passed on first run are marked silently.
    static func pending(nights: Int) -> HisnStation? {
        let reached = HisnJourney.stations.filter { nights >= $0.nights }
        guard let shown = UserDefaults.standard.array(forKey: key) as? [Int] else {
            UserDefaults.standard.set(reached.map(\.nights), forKey: key)
            return nil
        }
        return reached.last { !shown.contains($0.nights) }
    }
    static func markShown(_ s: HisnStation) {
        let shown = (UserDefaults.standard.array(forKey: key) as? [Int]) ?? []
        UserDefaults.standard.set(shown + [s.nights], forKey: key)
    }
}

struct HisnMilestoneView: View {
    @Environment(\.hisnLook) private var look
    let station: HisnStation
    let onContinue: () -> Void
    private var title: String { station.nights == 7 ? ia("Your first week", "أسبوعك الأول") : station.name }
    var body: some View {
        ZStack {
            look.deep.ignoresSafeArea()
            VStack(spacing: 0) {
                ScrollView {
                    VStack(spacing: 10) {
                        Text(ia("Milestone reached", "بلغتَ محطة")).font(HisnFont.body(13, .bold)).foregroundColor(look.deepInk.opacity(0.75)).padding(.top, 30)
                        HisnIcon(station.icon, 110)
                        Text(title).font(HisnFont.title(30)).foregroundColor(look.deepInk).multilineTextAlignment(.center)
                        Text(ia("\(station.nights) nights of light. Alḥamdulillāh.", "\(station.nights) ليالٍ من النور. الحمد لله.")).font(HisnFont.body(15)).foregroundColor(look.deepInk.opacity(0.85))
                        HisnVerse(text: "وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا",
                                  ref: hisnArabic() ? hisnVerseRef("65:2") : "“And whosoever keepeth his duty to Allah, Allah will appoint a way out for him.” (Pickthall) · 65:2",
                                  light: true).padding(.top, 8)
                        HisnQuote(text: "إذا طلع نجمُ الهمّة في ظلام ليل البطالة، وردِفه قمرُ العزيمة؛ أشرقت أرضُ القلب بنور ربّها.",
                                  source: ia("Ibn al-Qayyim, al-Fawāʾid, p. 69", "ابن القيم، الفوائد، ص 69"),
                                  english: "When the star of aspiration rises in the dark night of idleness, followed by the moon of resolve, the land of the heart shines with the light of its Lord.",
                                  light: true).padding(.top, 8)
                    }
                    .padding(.horizontal, 22).frame(maxWidth: 560).frame(maxWidth: .infinity)
                }
                VStack(spacing: 8) {
                    // The card names the nights and the station only; never what is blocked.
                    ShareLink(item: ia("\(station.nights) nights of light · \(title)", "\(station.nights) ليالٍ من النور · \(title)") + "\n«وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا»") {
                        Text(ia("Share the card", "شارك البطاقة")).font(HisnFont.body(16, .bold)).foregroundColor(look.deep)
                            .frame(maxWidth: .infinity, minHeight: 52).background(Capsule().fill(Color.white))
                    }
                    Button(action: onContinue) {
                        Text(ia("Continue", "متابعة")).font(HisnFont.body(15, .semibold)).foregroundColor(look.deepInk).frame(maxWidth: .infinity, minHeight: 48)
                    }
                }
                .padding(.horizontal, 22).padding(.bottom, 12).frame(maxWidth: 560)
            }
        }
        .preferredColorScheme(.dark)
    }
}

// MARK: - Prayer calm

/// Prayer calm: at each adhān Screen Time closes every app for 20 minutes (calls and Settings stay
/// open, as iOS keeps them). Five activities are kept for the next five prayers and renewed when the
/// app opens; the monitor extension applies and lifts the shield in "hisn.praycalm".
enum HisnPrayerCalm {
    static let minutes = 20
    static let prefix = "hisn.praycalm."
    static let storeName = "hisn.praycalm"
    private static let key = "hisn.praycalm"
    static var enabled: Bool { UserDefaults.standard.bool(forKey: key) }

    static func setEnabled(_ on: Bool) {
        UserDefaults.standard.set(on, forKey: key)
        if on { schedule() } else { stop() }
    }

    /// The prayer whose calm is running now, if any, and the end of it.
    static func current(_ date: Date = Date()) -> (prayer: Int, end: Date)? {
        guard enabled else { return nil }
        let cal = Calendar.current
        for back in [0, -1] {
            guard let day = cal.date(byAdding: .day, value: back, to: date) else { continue }
            let five = HisnPrayers.times(on: day).five
            for (i, minute) in five.enumerated() {
                let start = cal.startOfDay(for: day).addingTimeInterval(TimeInterval(minute * 60))
                let end = start.addingTimeInterval(TimeInterval(minutes * 60))
                if date >= start && date < end && !released(until: end) { return (i, end) }
            }
        }
        return nil
    }

    private static func released(until end: Date) -> Bool {
        UserDefaults.standard.double(forKey: key + ".released") >= end.timeIntervalSince1970
    }

    /// "I prayed" or "I need the phone": lift the shield for the window that is running now.
    static func release() {
        if let now = current() { UserDefaults.standard.set(now.end.timeIntervalSince1970, forKey: key + ".released") }
        ManagedSettingsStore(named: .init(storeName)).clearAllSettings()
    }

    /// Keeps the next five prayers scheduled. Needs Screen Time permission; without it nothing is shielded.
    static func schedule() {
        guard enabled, AuthorizationCenter.shared.authorizationStatus == .approved else { return }
        let center = DeviceActivityCenter()
        center.stopMonitoring((0..<5).map { DeviceActivityName(prefix + "\($0)") })
        var upcoming: [(Int, Date)] = []
        let cal = Calendar.current
        for offset in 0...1 {
            guard let day = cal.date(byAdding: .day, value: offset, to: Date()) else { continue }
            for (i, minute) in HisnPrayers.times(on: day).five.enumerated() {
                let start = cal.startOfDay(for: day).addingTimeInterval(TimeInterval(minute * 60))
                if start.addingTimeInterval(TimeInterval(minutes * 60)) > Date() { upcoming.append((i, start)) }
            }
        }
        for (slot, item) in upcoming.prefix(5).enumerated() {
            let start = cal.dateComponents([.year, .month, .day, .hour, .minute], from: item.1)
            let end = cal.dateComponents([.year, .month, .day, .hour, .minute], from: item.1.addingTimeInterval(TimeInterval(minutes * 60)))
            try? center.startMonitoring(DeviceActivityName(prefix + "\(slot)"), during: DeviceActivitySchedule(intervalStart: start, intervalEnd: end, repeats: false))
        }
    }

    static func stop() {
        DeviceActivityCenter().stopMonitoring((0..<5).map { DeviceActivityName(prefix + "\($0)") })
        ManagedSettingsStore(named: .init(storeName)).clearAllSettings()
    }
}

/// The switch under the prayer times on Home.
struct HisnPrayerCalmRow: View {
    @Environment(\.hisnLook) private var look
    @State private var on = HisnPrayerCalm.enabled
    @State private var needsScreenTime = false
    let onPreview: () -> Void
    let onSetup: () -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(ia("Prayer calm", "هدوء الصلاة")).font(HisnFont.body(14.5, .bold)).foregroundColor(look.ink)
                    Text(ia("At the adhān the phone goes quiet for 20 minutes: every app closes except calls.",
                            "عند الأذان يهدأ الهاتف 20 دقيقة: تُغلق كل التطبيقات ما عدا الاتصال."))
                        .font(HisnFont.body(12.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
                    Button(ia("See how it looks", "شاهد كيف يظهر"), action: onPreview).font(HisnFont.body(12.5, .bold)).foregroundColor(look.dark ? look.acc : look.pri)
                }
                Spacer(minLength: 8)
                Toggle("", isOn: $on).labelsHidden().tint(look.kept)
                    .onChange(of: on) { value in
                        if value && AuthorizationCenter.shared.authorizationStatus != .approved { needsScreenTime = true; on = false; return }
                        HisnPrayerCalm.setEnabled(value)
                    }
                    .accessibilityLabel(ia("Prayer calm", "هدوء الصلاة"))
            }
            if needsScreenTime {
                Button(action: onSetup) {
                    Text(ia("Prayer calm uses Screen Time. Turn it on first →", "هدوء الصلاة يستعمل مدة استخدام الجهاز. فعّلها أولًا ←"))
                        .font(HisnFont.body(12.5, .semibold)).foregroundColor(Color(hex: 0xB86A12))
                }
            }
        }
        .padding(.top, 10).overlay(alignment: .top) { Rectangle().fill(look.line).frame(height: 1) }
    }
}

struct HisnPrayerCalmView: View {
    @Environment(\.hisnLook) private var look
    let prayer: Int
    let minutesLeft: Int
    let onPrayed: () -> Void
    let onUrgent: () -> Void
    var body: some View {
        ZStack {
            look.deep.ignoresSafeArea()
            VStack(spacing: 12) {
                Spacer(minLength: 30)
                HisnIcon("rug", 110)
                Text(ia("It is time for \(HisnPrayers.names[prayer].0)", "حان وقت صلاة \(HisnPrayers.names[prayer].1)")).font(HisnFont.title(28))
                    .foregroundColor(look.deepInk).multilineTextAlignment(.center)
                Text(ia("Your phone is quiet for \(minutesLeft) minutes. Get up and pray; it will be here when you come back.",
                        "هاتفك في هدوء \(minutesLeft) دقيقة. قم إلى صلاتك، وسيبقى هنا حتى تعود."))
                    .font(HisnFont.body(15)).foregroundColor(look.deepInk.opacity(0.85)).multilineTextAlignment(.center)
                HisnVerse(text: "إِنَّ ٱلصَّلَوٰةَ كَانَتْ عَلَى ٱلْمُؤْمِنِينَ كِتَٰبًا مَّوْقُوتًا",
                          ref: hisnArabic() ? hisnVerseRef("4:103") : "“Worship at fixed times hath been enjoined on the believers.” (Pickthall) · 4:103", light: true)
                    .padding(.top, 8)
                Spacer(minLength: 20)
                Button(action: onPrayed) {
                    Text(ia("I prayed", "صلّيت")).font(HisnFont.body(16, .bold)).foregroundColor(look.deep).frame(maxWidth: .infinity, minHeight: 52).background(Capsule().fill(Color.white))
                }
                Button(action: onUrgent) {
                    Text(ia("I need the phone for something urgent", "أحتاج الهاتف لأمر ضروري")).font(HisnFont.body(14)).foregroundColor(look.deepInk.opacity(0.85)).frame(maxWidth: .infinity, minHeight: 46)
                }
            }
            .padding(.horizontal, 24).padding(.bottom, 12).frame(maxWidth: 560)
        }
        .preferredColorScheme(.dark)
    }
}

// MARK: - The day's own reminders

/// The morning word, the reading and the fast: the three Android has beside the prayers and the reckoning.
struct HisnDayReminderRows: View {
    @Environment(\.hisnLook) private var look
    @AppStorage("hisn.remind.morning") private var morning = true
    @AppStorage("hisn.remind.morning.fajr") private var afterFajr = false
    @AppStorage("hisn.remind.wird") private var wird = true
    @State private var fast = HisnReminderPlan.settings.fast
    @State private var hardHour = HisnReminderPlan.hardHour
    let enabled: Bool

    var body: some View {
        Group {
            toggle($morning, ia("A word in the morning", "كلمة في الصباح"),
                   ia("A scholar's saying with its book and page · not if you already opened Hisn", "قول لعالم مع كتابه وصفحته · لا تأتيك إن فتحت حصن قبلها"))
            if morning && enabled {
                Picker("", selection: $afterFajr) {
                    Text(ia("At 7:00", "الساعة 7:00")).tag(false)
                    Text(ia("After Fajr", "بعد الفجر")).tag(true)
                }
                .pickerStyle(.segmented)
                .onChange(of: afterFajr) { _ in replan() }
            }
            toggle($wird, ia("Today's reading", "ورد اليوم"), ia("After ʿAṣr, only if you have not read it", "بعد العصر، إن لم تقرأه بعد"))
            toggle($fast, ia("Mondays and Thursdays", "الاثنين والخميس"), ia("The evening before, to make the intention", "في المساء قبلهما، لتنوي الصيام"))
            if let hour = hardHour {
                Toggle(isOn: Binding(get: { hardHour != nil }, set: { if !$0 { hardHour = nil; HisnReminderPlan.setHardHour(nil) } })) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ia("Before your hard hours", "قبل ساعاتك الصعبة")).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                        Text(ia("At \(HisnPrayerTimes.hhmm(HisnReminderPlan.hardMinute(hour))) · chosen from your Friday harvest", "عند \(HisnPrayerTimes.hhmm(HisnReminderPlan.hardMinute(hour))) · اخترته من حصاد الجمعة"))
                            .font(HisnFont.body(12.5)).foregroundColor(look.sub)
                    }
                }
                .tint(look.kept).disabled(!enabled)
            }
            Text(ia("If Hisn stays unopened these grow fewer: one word after three days, then Fridays only, and after thirty days none.",
                    "إن بقي حصن دون فتح قلّت هذه التذكيرات: كلمة بعد ثلاثة أيام، ثم الجمعة فقط، وبعد ثلاثين يومًا لا شيء."))
                .font(HisnFont.body(12)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
        }
        .onChange(of: morning) { _ in replan() }
        .onChange(of: wird) { _ in replan() }
        .onChange(of: fast) { on in UserDefaults.standard.set(on, forKey: "hisn.remind.fast"); replan() }
    }

    private func replan() { Task { await HisnReminders.reschedule() } }

    private func toggle(_ value: Binding<Bool>, _ title: String, _ sub: String) -> some View {
        Toggle(isOn: value) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                Text(sub).font(HisnFont.body(12.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
            }
        }
        .tint(look.kept)
        .disabled(!enabled)
    }
}

// MARK: - Settings

struct HisnSettingsView: View {
    @Environment(\.hisnLook) private var look
    @AppStorage("hisn.onboard.name") private var name = ""
    @AppStorage("hisn.onboard.goals") private var goals = ""
    @AppStorage("hisn.look") private var lookKey = "fajr"
    @AppStorage("hisn.remind.prayers") private var beforePrayers = false
    @AppStorage("hisn.remind.lead") private var lead = 10
    @State private var reminders = HisnReminders.wanted
    let more: AnyView

    var body: some View {
        HisnPage(title: ia("Settings", "الإعدادات")) {
            HisnKicker(text: ia("You", "أنت"))
            VStack(alignment: .leading, spacing: 10) {
                TextField(ia("Your name", "اسمك"), text: $name).font(HisnFont.body(17, .semibold)).foregroundColor(look.ink)
                let start = HisnJourney.date(of: HisnJourney.startDay)
                Text(ia("Since \(HisnDates.first(start)) · goal \(HisnJourney.stations[2].nights) nights", "منذ \(HisnDates.first(start)) · الهدف \(HisnJourney.stations[2].nights) ليلة"))
                    .font(HisnFont.body(13)).foregroundColor(look.sub)
                let chosen = HisnContent.goals.filter { goals.split(separator: ",").map(String.init).contains($0.key) }
                if !chosen.isEmpty {
                    HStack(spacing: 6) {
                        ForEach(chosen.prefix(3)) { g in
                            Text(g.label).font(HisnFont.body(12.5, .semibold)).foregroundColor(look.ink).padding(.horizontal, 10).padding(.vertical, 6)
                                .background(Capsule().fill(look.chip))
                        }
                    }
                }
            }
            .padding(14).hisnCard(look, radius: 18)

            HisnKicker(text: ia("Look and prayer", "المظهر والصلاة"))
            VStack(spacing: 0) {
                NavigationLink(destination: HisnLookPicker().hisnEnvironment(look)) { row("paintpalette", ia("Look", "المظهر"), (UserDefaults.standard.object(forKey: "hisn.look.auto") as? Bool ?? true) ? ia("Follows the day", "يتبع يومك") : HisnLook.named(lookKey).name) }.buttonStyle(.plain)
                Divider().overlay(look.line)
                NavigationLink(destination: HisnCityView().hisnEnvironment(look)) {
                    row("mappin.and.ellipse", ia("Prayer times", "مواقيت الصلاة"), ia("\(HisnPrayers.place.name) · calculated on this phone", "\(HisnPrayers.place.name) · تُحسب على هذا الهاتف"))
                }.buttonStyle(.plain)
            }
            .hisnCard(look, radius: 18)

            HisnKicker(text: ia("Notifications", "الإشعارات"))
            VStack(alignment: .leading, spacing: 12) {
                Toggle(isOn: $reminders) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ia("Fajr and the evening reckoning", "الفجر ومحاسبة المساء")).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                        Text(ia("Ten minutes before Fajr · the reckoning after ʿIshāʾ, only while the day is open", "قبل الفجر بعشر دقائق · المحاسبة بعد العشاء ما دام اليوم مفتوحًا")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                    }
                }
                .tint(look.kept)
                .onChange(of: reminders) { on in
                    if on { Task { reminders = await HisnReminders.enable() } } else { HisnReminders.disable() }
                }
                Toggle(isOn: $beforePrayers) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ia("Before each prayer", "قبل كل صلاة")).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                        Text(ia("\(lead) minutes before", "قبلها بـ \(lead) دقائق")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                    }
                }
                .tint(look.kept)
                .disabled(!reminders)
                .onChange(of: beforePrayers) { _ in Task { await HisnReminders.reschedule() } }
                if beforePrayers && reminders {
                    Picker("", selection: $lead) { ForEach([5, 10, 15, 20], id: \.self) { Text(ia("\($0) min", "\($0) د")).tag($0) } }
                        .pickerStyle(.segmented)
                        .onChange(of: lead) { _ in Task { await HisnReminders.reschedule() } }
                }
                HisnDayReminderRows(enabled: reminders)
            }
            .padding(14).hisnCard(look, radius: 18)

            VStack(spacing: 0) {
                NavigationLink(destination: more) { row("gearshape", ia("Language, passcode and more", "اللغة، الرمز، وغيرها"), ia("The rest of Hisn's settings", "بقية إعدادات حصن")) }.buttonStyle(.plain)
            }
            .hisnCard(look, radius: 18)
            Text(ia("Hisn is free and open source.", "حصن مجاني ومفتوح المصدر.")).font(HisnFont.body(12)).foregroundColor(look.sub).frame(maxWidth: .infinity).padding(.top, 10)
        }
    }

    private func row(_ symbol: String, _ title: String, _ sub: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol).font(.system(size: 15, weight: .medium)).foregroundColor(look.dark ? look.acc : look.pri)
                .frame(width: 36, height: 36).background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(look.chip))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                Text(sub).font(HisnFont.body(12.5)).foregroundColor(look.sub)
            }
            Spacer()
            Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundColor(look.sub)
        }
        .padding(.horizontal, 14).padding(.vertical, 11).contentShape(Rectangle())
    }
}

/// The three looks, with their landscape.
struct HisnLookPicker: View {
    @Environment(\.hisnLook) private var look
    @AppStorage("hisn.look") private var lookKey = "fajr"
    @AppStorage("hisn.look.auto") private var autoLook = true
    var body: some View {
        HisnPage(title: ia("Look", "المظهر")) {
            HisnFollowDayRow()
            ForEach(HisnLook.all, id: \.key) { option in
                let on = option.key == lookKey && !autoLook
                Button { lookKey = option.key; autoLook = false } label: {
                    HStack(spacing: 12) {
                        Image(option.background).resizable().scaledToFill().frame(width: 64, height: 64).clipShape(RoundedRectangle(cornerRadius: 12))
                        Text(option.name).font(HisnFont.body(17, .semibold)).foregroundColor(look.ink)
                        Spacer()
                        Image(systemName: on ? "checkmark.circle.fill" : "circle").font(.system(size: 22)).foregroundColor(on ? look.pri : look.line)
                    }
                    .padding(12).hisnCard(look, radius: 18, stroke: on ? look.pri : nil)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

// MARK: - Content shield

/// The prototype's shield page, with the layers iPhone really has: Safari's filter, the website
/// filter, Screen Time, the lock and your own lists. Each row opens the screen that sets it up.
struct HisnShieldView: View {
    @Environment(\.hisnLook) private var look
    @ObservedObject var protection: ProtectionController
    let setup, apps, lock, lists, health: AnyView

    var body: some View {
        let layers = [protection.safariConfigured, protection.dns == .enabled, protection.screenTimeConfigured]
        let on = layers.filter { $0 }.count
        let need = HisnPermsPage.missing(protection)
        HisnPage(title: ia("Content shield", "درع المحتوى")) {
            VStack(spacing: 8) {
                HisnIcon("shield", 96)
                Text(ia("Adult content filter", "مرشّح محتوى الزنا")).font(HisnFont.title(22)).foregroundColor(look.ink)
                HisnQuote(text: "…جعل الصبرَ جوادًا لا يكبو، وصارمًا لا ينبو، وجندًا غالبًا لا يُهزم، وحِصنًا حصينًا لا يُهدم، فهو والنصرُ أخوان شقيقان.",
                          source: ia("Aḥmad Farīd · Tazkiyat al-Nufūs, p. 76", "أحمد فريد · تزكية النفوس، ص 76"))
                Text(ia("Closes zina sites and searches in Safari and in every app that uses the website filter.",
                        "يغلق مواقع الزنا وبحثها في سفاري وفي كل تطبيق يمرّ عبر مرشّح المواقع."))
                    .font(HisnFont.body(13.5)).foregroundColor(look.sub).multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            HStack(spacing: 10) {
                Circle().fill(need == 0 ? look.kept : Color(hex: 0xF0A020)).frame(width: 10, height: 10)
                VStack(alignment: .leading, spacing: 2) {
                    Text(need == 0 ? ia("SHIELD ON", "الدرع يعمل") : ia("SHIELD NEEDS YOU", "الدرع يحتاجك")).font(HisnFont.body(13, .bold)).foregroundColor(look.ink)
                    Text(ia("\(on) of 3 layers on", "\(on) من 3 طبقات تعمل") + (need > 0 ? ia(" · \(need) things need you", " · \(need) يحتاج إليك") : ""))
                        .font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                Spacer()
            }
            .padding(14).hisnCard(look, radius: 18, stroke: need == 0 ? look.kept : Color(hex: 0xF0A020))
            VStack(spacing: 0) {
                link(setup, "safari", ia("Safari's filter", "مرشّح سفاري"), status(protection.safariConfigured, ia("Six blockers in Safari", "ستة حاجبات في سفاري")))
                Divider().overlay(look.line)
                link(setup, "globe", ia("Website filter", "مرشّح المواقع"), status(protection.dns == .enabled, ia("\(protection.listCount.formatted()) adult sites · SafeSearch", "\(protection.listCount.formatted(.number.locale(Locale(identifier: "en_US")))) موقعًا · البحث الآمن")))
                Divider().overlay(look.line)
                link(apps, "apps.iphone", ia("Apps and Screen Time", "التطبيقات ومدة الاستخدام"), status(protection.screenTimeConfigured, ia("Apps you choose closed", "التطبيقات التي تختارها مغلقة")))
                Divider().overlay(look.line)
                link(lock, "lock", ia("Protection lock", "قفل الحماية"), lockLine)
                Divider().overlay(look.line)
                link(lists, "list.bullet", ia("Your lists", "قوائمك"), ia("\(protection.customSites.count) of your own sites", "\(protection.customSites.count) من مواقعك"))
                Divider().overlay(look.line)
                link(health, "checkmark.shield", ia("Health check", "فحص السلامة"), ia("Is every layer running?", "هل تعمل كل الطبقات؟"))
            }
            .hisnCard(look, radius: 18)
        }
        .task { await protection.refresh() }
    }

    private var lockLine: String {
        if let c = protection.commitment, c.deadline > protection.now {
            return ia("Locked until \(HisnDates.first(c.deadline))", "مقفل حتى \(HisnDates.first(c.deadline))")
        }
        return ia("Rules can't be loosened in a weak minute", "لا تُخفَّف القواعد في لحظة ضعف")
    }

    private func status(_ on: Bool, _ detail: String) -> String {
        (on ? ia("On · ", "يعمل · ") : ia("Off · ", "متوقف · ")) + detail
    }

    private func link(_ destination: AnyView, _ symbol: String, _ title: String, _ sub: String) -> some View {
        NavigationLink(destination: destination) {
            HStack(spacing: 12) {
                Image(systemName: symbol).font(.system(size: 15, weight: .medium)).foregroundColor(look.dark ? look.acc : look.pri)
                    .frame(width: 36, height: 36).background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(look.chip))
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                    Text(sub).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                Spacer()
                Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundColor(look.sub)
            }
            .padding(.horizontal, 14).padding(.vertical, 11).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}


// MARK: - Prayer times where the person is

/// One approximate reading of where the phone is, asked for only when the person taps "Use my location".
/// The position is rounded and kept in the app's settings; it is not sent anywhere and not looked up online.
@MainActor
final class HisnLocator: NSObject, ObservableObject, CLLocationManagerDelegate {
    enum State: Equatable { case idle, asking, denied, failed }
    @Published var state: State = .idle
    private let manager = CLLocationManager()
    private var onFound: (() -> Void)?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
    }

    func locate(_ done: @escaping () -> Void) {
        onFound = done
        state = .asking
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .denied, .restricted: state = .denied
        default: manager.requestLocation()
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            guard self.state == .asking else { return }
            switch status {
            case .authorizedWhenInUse, .authorizedAlways: self.manager.requestLocation()
            case .denied, .restricted: self.state = .denied
            default: break
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let c = locations.last?.coordinate else { return }
        Task { @MainActor in
            guard self.state == .asking else { return }
            HisnPrayers.setHere(latitude: c.latitude, longitude: c.longitude)
            self.state = .idle
            self.onFound?()
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in if self.state == .asking { self.state = .failed } }
    }
}

/// The first row of the city list: prayer times for where the person is now.
struct HisnLocateRow: View {
    @Environment(\.hisnLook) private var look
    @StateObject private var locator = HisnLocator()
    let onDone: () -> Void
    var body: some View {
        let current = HisnPrayers.place
        Button { locator.locate { HisnPrayerCalm.schedule(); Task { await HisnReminders.reschedule() }; onDone() } } label: {
            HStack(spacing: 12) {
                Image(systemName: "location.fill").font(HisnFont.body(17)).foregroundColor(look.pri)
                    .frame(width: 40, height: 40).background(Circle().fill(look.soft))
                VStack(alignment: .leading, spacing: 3) {
                    Text(ia("Use my location", "استخدم موقعي")).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                    Text(subtitle(current)).font(HisnFont.body(12.5)).foregroundColor(locator.state == .denied || locator.state == .failed ? look.help : look.sub)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer()
                if locator.state == .asking { ProgressView() }
                else if current.key == "here" { Image(systemName: "checkmark").foregroundColor(look.pri) }
            }
            .padding(12).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .hisnCard(look, stroke: current.key == "here" ? look.pri : nil)
        .disabled(locator.state == .asking)
    }

    private func subtitle(_ current: HisnPlace) -> String {
        switch locator.state {
        case .denied: return ia("Location is off for Hisn. Turn it on in Settings, or pick a city below.", "الموقع مغلق لحصن. افتحه من الإعدادات، أو اختر مدينة من القائمة.")
        case .failed: return ia("Could not find where you are. Try again, or pick a city below.", "تعذّر تحديد موقعك. حاول مرة أخرى، أو اختر مدينة من القائمة.")
        case .asking: return ia("Finding where you are…", "نحدّد موقعك…")
        case .idle:
            return current.key == "here" ? current.name
                : ia("Approximate, used only to work out the times on this phone.", "موقع تقريبي، يُستخدم فقط لحساب المواقيت على هذا الهاتف.")
        }
    }
}
