import SwiftUI
import UserNotifications

// Five pieces from the approved prototype in design/hisn-basira-2026-11-26 (ideas gathered in
// docs/HISN_BASIRA_REFERENCE.md, written in our own words): the 15-minute "not now" timer, the
// victory log, the self-deceptions card, the evening early warning, and recovery days against slips.
// Everything is kept in the app's settings on the phone.

/// An Arabic count with its noun in the right form: one, two, three to ten, eleven and up.
func hisnCountAr(_ n: Int, _ one: String, _ two: String, _ few: String, _ many: String) -> String {
    switch n {
    case 1: return one
    case 2: return two
    case 3...10: return "\(n) \(few)"
    default: return "\(n) \(many)"
    }
}

// MARK: - What moved the urge

struct HisnTrigger: Identifiable, Equatable {
    let id, en, ar, tipEn, tipAr: String
    var name: String { ia(en, ar) }
    var tip: String { ia(tipEn, tipAr) }

    static let all: [HisnTrigger] = [
        HisnTrigger(id: "bored", en: "Boredom", ar: "ملل", tipEn: "Fill that time with something you enjoy, with people.", tipAr: "املأ هذا الوقت بشيء تحبّه مع الناس."),
        HisnTrigger(id: "stress", en: "Stress", ar: "توتر", tipEn: "When it tightens, breathe or walk before you pick up the phone.", tipAr: "حين يشتدّ الضيق، تنفّس أو امشِ قبل أن تمسك الهاتف."),
        HisnTrigger(id: "image", en: "Something I saw", ar: "صورة رأيتها", tipEn: "Lowering the gaze is the start of the road; block what brings you pictures.", tipAr: "غضّ البصر أول الطريق، واحجب ما يأتيك بالصور."),
        HisnTrigger(id: "alone", en: "Being alone", ar: "وحدة", tipEn: "Be alone with the phone less; keep it out of the room.", tipAr: "قلّل الخلوة بالهاتف، واجعله خارج الغرفة."),
        HisnTrigger(id: "angry", en: "Anger", ar: "غضب", tipEn: "When you are angry, make wuḍūʾ and change your place.", tipAr: "إذا غضبت فتوضّأ وغيّر مكانك."),
        HisnTrigger(id: "tired", en: "Tiredness", ar: "تعب", tipEn: "Sleep early; tiredness weakens.", tipAr: "نَم مبكرًا، فالتعب يُضعف."),
        HisnTrigger(id: "hungry", en: "Hunger", ar: "جوع", tipEn: "Don't leave yourself hungry for long.", tipAr: "لا تترك نفسك جائعًا طويلًا.")
    ]
    static func named(_ id: String) -> HisnTrigger? { all.first { $0.id == id } }
}

/// Times an urge came and passed, with what moved it. Newest last, at most 500.
enum HisnVictories {
    private static let key = "hisn.victories"
    struct Entry { let date: Date; let trigger: String; let note: String }

    static var all: [Entry] {
        let raw = UserDefaults.standard.array(forKey: key) as? [[String: Any]] ?? []
        return raw.compactMap { d in
            guard let t = d["t"] as? Double else { return nil }
            return Entry(date: Date(timeIntervalSince1970: t), trigger: d["k"] as? String ?? "", note: d["n"] as? String ?? "")
        }
    }

    static func add(trigger: String, note: String, at date: Date = Date()) {
        var raw = UserDefaults.standard.array(forKey: key) as? [[String: Any]] ?? []
        raw.append(["t": date.timeIntervalSince1970, "k": trigger, "n": note])
        UserDefaults.standard.set(Array(raw.suffix(500)), forKey: key)
    }

    static var thisMonth: Int {
        let cal = Calendar.current
        return all.filter { cal.isDate($0.date, equalTo: Date(), toGranularity: .month) }.count
    }

    /// The triggers by how often they came, most first.
    static func topTriggers(_ entries: [Entry] = all) -> [(HisnTrigger, Int)] {
        var counts: [String: Int] = [:]
        for e in entries where HisnTrigger.named(e.trigger) != nil { counts[e.trigger, default: 0] += 1 }
        return counts.sorted { $0.value > $1.value }.compactMap { k, v in HisnTrigger.named(k).map { ($0, v) } }
    }

    /// The part of the day most urges came in, or nil with too few to say.
    static func usualTime(_ entries: [Entry] = all) -> String? {
        guard entries.count >= 3 else { return nil }
        var buckets = [0, 0, 0, 0]
        for e in entries {
            let h = Calendar.current.component(.hour, from: e.date)
            buckets[(4..<11).contains(h) ? 0 : (11..<16).contains(h) ? 1 : (16..<20).contains(h) ? 2 : 3] += 1
        }
        let i = buckets.firstIndex(of: buckets.max() ?? 0) ?? 3
        return [ia("in the morning", "صباحًا"), ia("around midday", "ظهرًا"), ia("in the evening", "مساءً"), ia("at night", "ليلًا")][i]
    }
}

// MARK: - 1. Not now: fifteen minutes

struct HisnNotNowView: View {
    @Environment(\.hisnLook) private var look
    let onClose: () -> Void
    let onPassed: () -> Void
    @State private var start = Date()
    @State private var done: Set<String> = []
    @State private var logging = false

    private static let length: TimeInterval = 15 * 60
    private var steps: [(String, String, String, String)] {
        [("up", "door", ia("Stand up and leave the room now", "قُم واخرج من الغرفة الآن"), ia("Don't argue with yourself: count 3, 2, 1 and stand.", "لا تناقش نفسك: عُدّ 3، 2، 1 وقُم.")),
         ("wudu", "ibrik", ia("Make wuḍūʾ", "توضّأ"), ia("Wuḍūʾ calms the body and brings you near the prayer.", "الوضوء يهدّئ الجسد ويقرّبك من الصلاة.")),
         ("phone", "phonedown", ia("Put the phone away", "أبعد الهاتف"), ia("Leave it in another room until the time is up.", "ضعه في غرفة أخرى حتى ينتهي الوقت.")),
         ("after", "heart_chain", ia("Remember how you feel after, not before", "تذكّر شعورك بعدها، لا قبلها"), ia("The regret that comes a few seconds later.", "الندم الذي يأتي بعد ثوانٍ قليلة.")),
         ("breath", "hourglass", ia("Breathe: 4, then 7, then 8", "تنفّس: 4، ثم 7، ثم 8"), ia("In for 4 seconds, hold 7, out 8. Three times.", "شهيق 4 ثوانٍ، حبس 7، زفير 8. ثلاث مرات.")),
         ("pray", "rug", ia("Pray two rakʿahs", "صلِّ ركعتين"), ia("And ask Allah to keep you firm.", "وادعُ أن يثبّتك الله."))]
    }

    var body: some View {
        ZStack {
            LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            if logging {
                HisnVictoryView(onDone: onPassed)
            } else {
                VStack(spacing: 0) {
                    HStack {
                        Text(ia("Help now", "ساعدني الآن")).font(HisnFont.body(17, .bold)).foregroundColor(look.helpInk)
                        Spacer()
                        Button(action: onClose) { Image(systemName: "xmark").font(.system(size: 17, weight: .semibold)).foregroundColor(look.helpInk).frame(width: 44, height: 44) }
                            .accessibilityLabel(ia("Close", "إغلاق"))
                    }
                    .padding(.horizontal, 18)
                    ScrollView {
                        VStack(spacing: 12) {
                            TimelineView(.periodic(from: start, by: 1)) { ctx in
                                let left = max(0, Self.length - ctx.date.timeIntervalSince(start))
                                ZStack {
                                    Circle().stroke(look.helpInk.opacity(0.12), lineWidth: 10)
                                    Circle().trim(from: 0, to: left / Self.length)
                                        .stroke(look.help, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                                        .rotationEffect(.degrees(-90))
                                    VStack(spacing: 2) {
                                        HisnIcon("hourglass", 50)
                                        Text(String(format: "%02d:%02d", Int(left) / 60, Int(left) % 60))
                                            .font(.system(size: 30, weight: .bold, design: .rounded)).monospacedDigit()
                                            .foregroundColor(look.helpInk).environment(\.layoutDirection, .leftToRight)
                                    }
                                }
                                .frame(width: 170, height: 170)
                                .padding(.top, 10)
                                .accessibilityElement(children: .ignore)
                                .accessibilityLabel(ia("\(Int(left) / 60) minutes left", "بقي \(Int(left) / 60) دقيقة"))
                            }
                            Text(ia("Not now… in 15 minutes", "ليس الآن… بعد 15 دقيقة")).font(HisnFont.title(26)).foregroundColor(look.helpInk)
                                .multilineTextAlignment(.center)
                            Text(ia("A strong urge does not last. Put it off, and do these steps in order, ticking each one.",
                                    "الرغبة الشديدة لا تدوم. أجّلها، وافعل هذه الخطوات بالترتيب، وعلّم كل خطوة تتمّها."))
                                .font(HisnFont.body(14.5)).foregroundColor(look.helpInk.opacity(0.82)).multilineTextAlignment(.center)
                                .fixedSize(horizontal: false, vertical: true)
                            ForEach(Array(steps.enumerated()), id: \.element.0) { i, step in
                                let on = done.contains(step.0)
                                Button { if on { done.remove(step.0) } else { done.insert(step.0) } } label: {
                                    HStack(spacing: 12) {
                                        ZStack {
                                            Circle().fill(on ? look.kept : look.helpInk.opacity(0.1)).frame(width: 28, height: 28)
                                            if on { Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundColor(.white) }
                                            else { Text("\(i + 1)").font(HisnFont.body(13, .bold)).foregroundColor(look.helpInk) }
                                        }
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(step.2).font(HisnFont.body(15, .semibold))
                                            Text(step.3).font(HisnFont.body(12.5)).opacity(0.78).fixedSize(horizontal: false, vertical: true)
                                        }
                                        Spacer(minLength: 0)
                                        HisnIcon(step.1, 40)
                                    }
                                    .foregroundColor(look.helpInk).padding(12)
                                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? (on ? 0.14 : 0.08) : (on ? 0.88 : 0.55))))
                                    .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(on ? look.kept : .clear, lineWidth: 1.5))
                                }
                                .buttonStyle(.plain)
                                .accessibilityAddTraits(on ? .isSelected : [])
                            }
                            HisnPrimaryButton(label: ia("It passed, alḥamdulillāh", "مضت، الحمد لله"), color: look.help) { logging = true }
                                .padding(.top, 4)
                            Button(ia("The urge is still strong", "ما زالت الرغبة قوية"), action: onClose)
                                .font(HisnFont.body(15, .semibold)).foregroundColor(look.helpInk)
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(Capsule().fill(Color.white.opacity(look.dark ? 0.1 : 0.6)))
                                .buttonStyle(.plain)
                        }
                        .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .preferredColorScheme(look.dark ? .dark : .light)
    }
}

// MARK: - 2. Log the victory

struct HisnVictoryView: View {
    @Environment(\.hisnLook) private var look
    let onDone: () -> Void
    @State private var picked: String?
    @State private var note = ""
    @State private var saved = false

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                HisnIcon("medal", 90).padding(.top, 24)
                Text(ia("It passed, alḥamdulillāh", "مضت، الحمد لله")).font(HisnFont.title(28)).foregroundColor(look.helpInk)
                Text(ia("May Allah keep you firm. Log this victory: each time you come through, your trust in Allah and in the road grows.",
                        "ثبّتك الله. سجّل هذا الانتصار، فكل مرة تنجو فيها تزيد ثقتك بالله وبالطريق."))
                    .font(HisnFont.body(14.5)).foregroundColor(look.helpInk.opacity(0.82)).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                if saved {
                    VStack(spacing: 6) {
                        Text(ia("Victory logged", "سُجّل الانتصار")).font(HisnFont.body(13, .bold)).foregroundColor(look.kept)
                        let n = HisnVictories.thisMonth
                        Text("\(n)").font(HisnFont.number(44)).foregroundColor(look.helpInk)
                        Text(ia(n == 1 ? "victory this month" : "victories this month",
                                (n == 1 ? "انتصار" : n == 2 ? "انتصاران" : n <= 10 ? "انتصارات" : "انتصارًا") + " هذا الشهر"))
                            .font(HisnFont.body(14)).foregroundColor(look.helpInk.opacity(0.8))
                    }
                    .padding(18).frame(maxWidth: .infinity).background(panel)
                    .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(look.kept, lineWidth: 1.5))
                } else {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(ia("What moved it?", "ما الذي حرّكها؟")).font(HisnFont.body(16, .bold)).foregroundColor(look.helpInk)
                        HisnFlow(spacing: 8) {
                            ForEach(HisnTrigger.all) { t in
                                let on = picked == t.id
                                Button { picked = t.id } label: {
                                    Text(t.name).font(HisnFont.body(14, on ? .bold : .medium)).foregroundColor(look.helpInk)
                                        .padding(.horizontal, 16).frame(minHeight: 44)
                                        .background(Capsule().fill(Color.white.opacity(look.dark ? (on ? 0.18 : 0.06) : (on ? 1 : 0.6))))
                                        .overlay(Capsule().stroke(on ? look.help : .clear, lineWidth: 1.5))
                                }
                                .buttonStyle(.plain)
                                .accessibilityAddTraits(on ? .isSelected : [])
                            }
                        }
                        TextField(ia("A word for yourself (optional)", "كلمة لنفسك (اختياري)"), text: $note)
                            .font(HisnFont.body(15)).padding(12)
                            .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)))
                        HisnPrimaryButton(label: ia("Log the victory", "سجّل الانتصار"), color: look.help) {
                            HisnVictories.add(trigger: picked ?? "", note: note.trimmingCharacters(in: .whitespacesAndNewlines))
                            withAnimation { saved = true }
                        }
                    }
                    .padding(16).background(panel)
                }
                HStack(spacing: 10) {
                    HisnIcon("hands", 40)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ia("One step that makes it stay passed", "خطوة تجعلها تمضي حقًّا")).font(HisnFont.body(14, .bold))
                        Text(ia("Tell someone who knows your struggle that you almost fell and came through. Being alone weakens; company helps.",
                                "أخبر من يعرف حالك أنك كدت تقع ونجوت. العزلة تُضعف، والصحبة تُعين."))
                            .font(HisnFont.body(13.5)).fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .foregroundColor(look.helpInk).padding(14).background(panel)
                HisnPrimaryButton(label: ia("Back home", "العودة إلى الرئيسية"), white: true, action: onDone)
            }
            .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
        }
    }
    private var panel: some View { RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)) }
}

// MARK: - 5. Self-deceptions

struct HisnTricksCard: View {
    @Environment(\.hisnLook) private var look
    @State private var open: String? = "last"
    private var tricks: [(String, String, String, String)] {
        [("last", ia("This is the last time", "هذه آخر مرة"), ia("The last goodbye", "الوداع الأخير"),
          ia("That sentence has been said many times, and it was never the last. The real goodbye is to stand up now, before it, not after.",
             "قيلت هذه الجملة مرات كثيرة ولم تكن الأخيرة. الوداع الحقيقي أن تقوم الآن قبلها، لا بعدها.")),
         ("later", ia("I'll start next Saturday", "أبدأ من السبت القادم"), ia("Putting it off", "التأجيل"),
          ia("Every delay makes the soul heavier. Don't promise a week; start with this minute only.",
             "كل تأجيل يُثقل النفس أكثر. لا تعد بأسبوع، ابدأ بهذه الدقيقة فقط.")),
         ("small", ia("Just two minutes, it's not a slip", "دقيقتان فقط، ليست زلّة"), ia("Calling it something else", "تسمية الشيء بغير اسمه"),
          ia("Call things by their names. Those two minutes are the start of the whole road.",
             "سمِّ الأشياء بأسمائها. الدقيقتان هما أول الطريق كله، والنظرة الأولى منه.")),
         ("stress", ia("I'm stressed, I deserve a rest", "أنا مضغوط، أستحق أن أرتاح"), ia("Excusing the moment of falling", "تبرير لحظة السقوط"),
          ia("The pressure is real and rest is your right, but this is numbing, not rest. Breathe, walk, or talk to someone.",
             "الضيق حقيقي والراحة حقّك، لكن هذا تخدير لا راحة. تنفّس، أو امشِ، أو كلّم أحدًا.")),
         ("fine", ia("I'm not like the others, I have it under control", "أنا لست مثل غيري، أموري تحت السيطرة"), ia("Arguing with yourself", "كثرة الجدال مع النفس"),
          ia("Don't debate yourself in this moment; every argument now is on the urge's side. Get up from where you are.",
             "لا تناقش نفسك في هذه اللحظة، فكل نقاش الآن لصالح الرغبة. قُم من مكانك."))]
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) {
                HisnIcon("heart_chain", 36)
                VStack(alignment: .leading, spacing: 2) {
                    Text(ia("What is your soul telling you now?", "ماذا تقول لك نفسك الآن؟")).font(HisnFont.body(16, .bold))
                    Text(ia("Name the excuse and it weakens.", "سمِّ العذر باسمه يضعف.")).font(HisnFont.body(13)).opacity(0.8)
                }
                Spacer(minLength: 0)
            }
            ForEach(tricks, id: \.0) { t in
                let isOpen = open == t.0
                VStack(alignment: .leading, spacing: 6) {
                    Button { withAnimation(.easeOut(duration: 0.2)) { open = isOpen ? nil : t.0 } } label: {
                        HStack {
                            Text(t.1).font(HisnFont.body(15, .bold)).multilineTextAlignment(.leading)
                            Spacer(minLength: 8)
                            Text(t.2).font(HisnFont.body(12, .semibold)).opacity(0.75)
                        }
                        .frame(minHeight: 44).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityHint(isOpen ? "" : ia("Shows the answer", "يُظهر الردّ"))
                    if isOpen {
                        Text(t.3).font(HisnFont.body(14)).fixedSize(horizontal: false, vertical: true).padding(.bottom, 6)
                    }
                }
                .padding(.horizontal, 12)
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.white.opacity(look.dark ? (isOpen ? 0.12 : 0.05) : (isOpen ? 0.9 : 0.5))))
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(isOpen ? look.help : .clear, lineWidth: 1.5))
            }
        }
        .foregroundColor(look.helpInk).padding(14)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)))
    }
}

// MARK: - 4. Early warning in the evening reckoning

enum HisnSigns {
    static let list: [(String, String, String)] = [
        ("schedule", "I fell short in my daily plan", "قصّرتُ في جدولي"),
        ("gaze", "I let my gaze wander", "أطلقتُ بصري"),
        ("alone", "I kept away from people", "عزلتُ نفسي عن الناس"),
        ("sleep", "I slept too little", "نمتُ قليلًا"),
        ("kept", "I held in what I felt", "كتمتُ ما أشعر به")]
    static let plans: [(String, String, String)] = [
        ("phone", "Phone out of the room tonight", "الهاتف خارج الغرفة الليلة"),
        ("masjid", "ʿIshāʾ in the masjid", "العشاء في المسجد"),
        ("friend", "Tell someone who knows", "أخبر من يعرف حالك"),
        ("walk", "Ten minutes' walk after ʿAṣr", "عشر دقائق مشي بعد العصر")]

    static func signs(_ day: Int = HisnJourney.today) -> Set<String> { Set(UserDefaults.standard.stringArray(forKey: "hisn.signs.\(day)") ?? []) }
    static func setSigns(_ s: Set<String>, _ day: Int = HisnJourney.today) { UserDefaults.standard.set(Array(s).sorted(), forKey: "hisn.signs.\(day)") }
    static func plan(_ day: Int = HisnJourney.today) -> Set<String> { Set(UserDefaults.standard.stringArray(forKey: "hisn.signplan.\(day)") ?? []) }

    /// Saves tomorrow's steps and reminds of them after ʿAṣr tomorrow, when notifications are allowed.
    static func setPlan(_ p: Set<String>, _ day: Int = HisnJourney.today) {
        UserDefaults.standard.set(Array(p).sorted(), forKey: "hisn.signplan.\(day)")
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: ["hisn.signplan"])
        guard !p.isEmpty, let tomorrow = Calendar.current.date(byAdding: .day, value: 1, to: Date()) else { return }
        let minute = HisnPrayers.times(on: tomorrow).five[2] + 30
        var parts = Calendar.current.dateComponents([.year, .month, .day], from: tomorrow)
        parts.hour = minute / 60; parts.minute = minute % 60
        let content = UNMutableNotificationContent()
        content.title = ia("Your plan for today", "خطتك لليوم")
        content.body = plans.filter { p.contains($0.0) }.map { ia($0.1, $0.2) }.joined(separator: ia(" · ", "، "))
        center.add(UNNotificationRequest(identifier: "hisn.signplan", content: content,
                                         trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
    }
}

struct HisnEarlyWarningCard: View {
    @Environment(\.hisnLook) private var look
    @State private var signs = HisnSigns.signs()
    @State private var plan = HisnSigns.plan()

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(ia("Signs come before a fall. Did any pass you today?", "قبل الوقوع علامات. هل مرّ بك شيء منها اليوم؟"))
                .font(HisnFont.body(15, .bold)).foregroundColor(look.ink).fixedSize(horizontal: false, vertical: true)
            ForEach(HisnSigns.list, id: \.0) { s in
                let on = signs.contains(s.0)
                Button {
                    if on { signs.remove(s.0) } else { signs.insert(s.0) }
                    HisnSigns.setSigns(signs)
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: on ? "checkmark.square.fill" : "square").font(.system(size: 22)).foregroundColor(on ? look.pri : look.line)
                        Text(ia(s.1, s.2)).font(HisnFont.body(15)).foregroundColor(look.ink)
                        Spacer(minLength: 0)
                    }
                    .frame(minHeight: 44).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
            if signs.count >= 2 {
                VStack(alignment: .leading, spacing: 8) {
                    Text(ia("\(signs.count) signs today: look after tomorrow", hisnCountAr(signs.count, "علامة", "علامتان", "علامات", "علامة") + " اليوم: انتبه لغدك")).font(HisnFont.body(15, .bold))
                    Text(ia("These come before a fall; they are not a fall. Whoever notices them early usually comes through. Pick a step or two for tomorrow:",
                            "هذه علامات تسبق الوقوع، لا وقوع. من انتبه لها مبكرًا نجا غالبًا. اختر خطوة أو اثنتين للغد:"))
                        .font(HisnFont.body(13.5)).fixedSize(horizontal: false, vertical: true)
                    HisnFlow(spacing: 8) {
                        ForEach(HisnSigns.plans, id: \.0) { p in
                            let on = plan.contains(p.0)
                            Button {
                                if on { plan.remove(p.0) } else { plan.insert(p.0) }
                                HisnSigns.setPlan(plan)
                            } label: {
                                Text(ia(p.1, p.2)).font(HisnFont.body(13.5, on ? .bold : .medium))
                                    .padding(.horizontal, 14).frame(minHeight: 44)
                                    .background(Capsule().fill(on ? Color.white : Color.clear))
                                    .overlay(Capsule().stroke(Color(hex: 0x8A5A00).opacity(on ? 1 : 0.35), lineWidth: 1.5))
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(on ? .isSelected : [])
                        }
                    }
                    Text(ia("We'll remind you of them tomorrow after ʿAṣr.", "سنذكّرك بها غدًا بعد العصر.")).font(HisnFont.body(12.5)).opacity(0.85)
                }
                .foregroundColor(Color(hex: 0x5A3B00)).padding(14).frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(hex: 0xFDECD0)))
            }
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look)
    }
}

// MARK: - 3. Recovery days against slips, and the victories, on Progress

struct HisnRecoveryCard: View {
    @Environment(\.hisnLook) private var look
    var body: some View {
        let first = max(HisnJourney.startDay, HisnJourney.today - 29)
        let days = Array(first...HisnJourney.today)
        let slips = days.filter { HisnJourney.slipped($0) }.count
        let kept = days.count - slips
        VStack(alignment: .leading, spacing: 12) {
            Text(kept >= slips ? ia("Your recovery days outnumber your slips", "أيام تعافيك أكثر من زلّاتك")
                               : ia("Recovery days and slips", "أيام التعافي والزلّات"))
                .font(HisnFont.body(16, .bold)).foregroundColor(look.ink)
            HStack(alignment: .lastTextBaseline, spacing: 18) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("\(kept)").font(HisnFont.number(40)).foregroundColor(look.kept)
                    Text(ia(kept == 1 ? "recovery day" : "recovery days", kept == 2 ? "يوما تعافٍ" : (3...10).contains(kept) ? "أيام تعافٍ" : "يوم تعافٍ")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text("\(slips)").font(HisnFont.number(40)).foregroundColor(look.help)
                    Text(ia(slips == 1 ? "slip" : "slips", slips == 2 ? "زلّتان" : (3...10).contains(slips) ? "زلّات" : "زلّة")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                Spacer()
                Text(ia("last \(days.count) days", days.count == 1 ? "اليوم الأول" : days.count == 2 ? "آخر يومين" : "آخر \(days.count) " + (days.count <= 10 ? "أيام" : "يومًا"))).font(HisnFont.body(12.5)).foregroundColor(look.sub)
            }
            HStack(spacing: 3) {
                ForEach(days, id: \.self) { d in
                    RoundedRectangle(cornerRadius: 3).fill(HisnJourney.slipped(d) ? look.help : look.kept.opacity(0.85))
                }
            }
            .frame(height: 24)
            .environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(ia("\(kept) recovery days and \(slips) slips", "أيام التعافي \(kept)، والزلّات \(slips)"))
            Text(ia("Recovery is not a straight line. As long as your days outnumber your slips, and the slips don't fall into a pattern, you are on the road.",
                    "التعافي ليس خطًا مستقيمًا. ما دامت أيامك أكثر من زلّاتك، ولا تتكرّر زلّاتك على نمط واحد، فأنت على الطريق."))
                .font(HisnFont.body(13.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 20)
    }
}

struct HisnVictoriesCard: View {
    @Environment(\.hisnLook) private var look
    var body: some View {
        let entries = HisnVictories.all
        let top = HisnVictories.topTriggers(entries)
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                HisnIcon("medal", 44)
                VStack(alignment: .leading, spacing: 2) {
                    Text(ia("Your victories", "انتصاراتك")).font(HisnFont.body(16, .bold)).foregroundColor(look.ink)
                    Text(ia("Times an urge came and passed", "مرّات جاءت فيها الرغبة ومضت")).font(HisnFont.body(12.5)).foregroundColor(look.sub)
                }
                Spacer()
                Text("\(HisnVictories.thisMonth)").font(HisnFont.number(34)).foregroundColor(look.ink)
            }
            if top.isEmpty {
                Text(ia("When an urge passes, tap “It passed” and log what moved it. Your pattern shows here.",
                        "حين تمضي الرغبة، اضغط «مضت» وسجّل ما حرّكها. سيظهر هنا ما يحرّكها عندك."))
                    .font(HisnFont.body(13.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
            } else {
                Text(ia("What moves it for you", "ما الذي يحرّكها عندك")).font(HisnFont.body(13, .bold)).foregroundColor(look.sub)
                let most = top.first?.1 ?? 1
                ForEach(top.prefix(5), id: \.0.id) { t, n in
                    HStack(spacing: 10) {
                        Text(t.name).font(HisnFont.body(13.5)).foregroundColor(look.ink).frame(width: 90, alignment: .leading)
                        GeometryReader { g in
                            ZStack(alignment: .leading) {
                                Capsule().fill(look.soft)
                                Capsule().fill(look.dark ? look.acc : look.pri).frame(width: g.size.width * CGFloat(n) / CGFloat(most))
                            }
                        }
                        .frame(height: 10)
                        Text("\(n)").font(HisnFont.body(13, .bold)).foregroundColor(look.ink).frame(width: 22)
                    }
                    .accessibilityElement(children: .combine)
                }
                if let first = top.first?.0 {
                    let when = HisnVictories.usualTime(entries)
                    Text(ia("Most often: \(first.en.lowercased())\(when.map { ", \($0)" } ?? ""). \(first.tipEn)",
                            "أكثر ما يحرّكها عندك: \(first.ar)\(when.map { "، وغالبًا \($0)" } ?? ""). \(first.tipAr)"))
                        .font(HisnFont.body(13.5)).foregroundColor(look.ink).fixedSize(horizontal: false, vertical: true)
                        .padding(12).frame(maxWidth: .infinity, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: 12).fill(look.soft))
                }
            }
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 20)
    }
}
