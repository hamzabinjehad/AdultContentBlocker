import SwiftUI
import UIKit

// Progress's part of the daily loop (mockup screen 3), the gift page (screen 4) and the Friday harvest (screen 5).

private struct HisnStat: View {
    @Environment(\.hisnLook) private var look
    let value: String
    let label: String
    var body: some View {
        VStack(spacing: 2) {
            Text(value).font(HisnFont.number(22)).foregroundColor(look.ink).environment(\.layoutDirection, .leftToRight)
            Text(label).font(HisnFont.body(10.5)).foregroundColor(look.sub).multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.85)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 10).padding(.horizontal, 4)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(look.soft))
    }
}

// MARK: - Steadiness

struct HisnSteadinessCard: View {
    @Environment(\.hisnLook) private var look
    @State private var tick = 0
    var body: some View {
        let today = HisnJourney.today
        let sat = HisnHabits.saturday(of: today)
        VStack(alignment: .leading, spacing: 6) {
            Text(ia("Steadiness", "المداومة")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
            HStack(spacing: 8) {
                HisnStat(value: "\(HisnHabits.sealedTotal)", label: ia("days sealed", "أيام مختومة"))
                HisnStat(value: "\(HisnHabits.sealedIn(weekOf: sat))/7", label: ia("this week", "هذا الأسبوع"))
                HisnStat(value: "\(HisnJourney.nights)", label: ia("nights of light", "ليالٍ من النور"))
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 7), spacing: 6) {
                ForEach((0..<14).reversed(), id: \.self) { back in
                    dot(HisnHabits.state(today - back))
                }
            }
            .padding(.top, 6)
            Text(ia("A day not sealed stays open, and it erases nothing before it.", "اليوم الذي لم يُختم يبقى مفتوحًا، ولا يمحو ما قبله."))
                .font(HisnFont.body(12)).foregroundColor(look.sub).padding(.top, 4).fixedSize(horizontal: false, vertical: true)
        }
        .padding(14).hisnCard(look, radius: 22)
        .id(tick)
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in tick += 1 }
        .onAppear { tick += 1 }
    }

    private func dot(_ s: HisnHabits.DayState) -> some View {
        Circle()
            .fill(s == .sealed ? HisnSealColors.gold : s == .partial ? HisnSealColors.gold.opacity(0.4) : s == .slipBack ? .clear : look.soft)
            .overlay(Circle().strokeBorder(s == .slipBack ? HisnSealColors.back : .clear, lineWidth: 2))
            .aspectRatio(1, contentMode: .fit)
            .frame(maxWidth: 30)
    }
}

// MARK: - The shelf

struct HisnShelfCard: View {
    @Environment(\.hisnLook) private var look
    @State private var tick = 0
    var body: some View {
        let nights = HisnJourney.nights
        let onShelf = HisnGifts.all.filter { HisnGifts.onShelf($0) }.count
        let next = HisnGifts.next(nights: nights)
        let firstClosed = HisnGifts.all.first { !HisnGifts.onShelf($0) }?.night
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .lastTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(ia("Your shelf", "خزانتك")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
                    Text(ia("\(onShelf) of \(HisnGifts.all.count)", "\(onShelf) من \(HisnGifts.all.count)")).font(HisnFont.title(16)).foregroundColor(look.ink)
                }
                Spacer()
                if let next {
                    Text(ia("next in \(HisnHabits.nightsEn(next.night - nights))", "التالية بعد \(HisnHabits.nightsAr(next.night - nights, bare: true))"))
                        .font(HisnFont.body(12)).foregroundColor(look.sub)
                }
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                ForEach(HisnGifts.all) { g in
                    let shelved = HisnGifts.onShelf(g)
                    let reached = nights >= g.night
                    let closed = !shelved && (reached || g.night == firstClosed)
                    let tile = VStack(spacing: 2) {
                        if shelved || closed {
                            HisnIcon(shelved ? g.icon : "gift_box", 48)
                        } else {
                            Image("hisn_ic_\(g.icon)").resizable().renderingMode(.template).scaledToFit()
                                .foregroundColor(look.ink.opacity(0.14)).frame(width: 48, height: 48)
                        }
                        if shelved { Text(g.name).font(HisnFont.body(10.5, .semibold)).foregroundColor(look.ink).lineLimit(1).minimumScaleFactor(0.8) }
                        else if closed { Text(reached ? ia("Waiting", "تنتظرك") : ia("Wrapped", "مغلقة")).font(HisnFont.body(10.5, .semibold)).foregroundColor(reached ? look.acc : look.ink) }
                        Text(ia("Night \(g.night)", "ليلة \(g.night)")).font(HisnFont.body(10.5)).foregroundColor(look.sub)
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 8).padding(.horizontal, 4)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(look.soft))
                    if shelved || (closed && reached) {
                        NavigationLink(destination: HisnGiftView(gift: g).hisnEnvironment(look)) { tile }.buttonStyle(.plain)
                    } else {
                        tile.accessibilityElement(children: .combine)
                    }
                }
            }
            .padding(.top, 12)
        }
        .padding(14).hisnCard(look, radius: 22)
        .id(tick)
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in tick += 1 }
        .onAppear { tick += 1 }
    }
}

/// Opens the last finished week's harvest on any day.
struct HisnHarvestRow: View {
    @Environment(\.hisnLook) private var look
    var body: some View {
        let sat = HisnHabits.lastFinishedWeek
        NavigationLink(destination: HisnHarvestView(saturday: sat).hisnEnvironment(look)) {
            HStack {
                HisnIcon("gift_full_moon", 30)
                Text(sat == HisnHabits.saturday(of: HisnJourney.today) ? ia("This week's harvest", "حصاد هذا الأسبوع") : ia("Last week's harvest", "حصاد الأسبوع الماضي"))
                    .font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                Text("· " + HisnHarvestView.range(sat, weekday: false)).font(HisnFont.body(12.5)).foregroundColor(look.sub).lineLimit(1)
                Spacer()
                Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
            }
            .padding(14).hisnCard(look, radius: 18)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - A gift on the path

struct HisnGiftView: View {
    @Environment(\.hisnLook) private var look
    let gift: HisnGift
    @State private var shelved = false
    var body: some View {
        let saying = HisnGifts.saying(gift)
        HisnPage(title: "") {
            VStack(spacing: 8) {
                Text(ia("Night \(gift.night) · gift of the road", "ليلة \(gift.night) · هدية الطريق")).font(HisnFont.body(13, .bold)).foregroundColor(look.acc)
                HisnIcon(gift.icon, 190).padding(.vertical, 6)
                Text(gift.name).font(HisnFont.title(27)).foregroundColor(look.ink)
                if saying != nil {
                    Text(ia("And with it, a word that stays in your library", "ومعه كلمة تبقى في مكتبتك")).font(HisnFont.body(13)).foregroundColor(look.sub)
                }
            }
            .frame(maxWidth: .infinity).padding(.top, 10)
            if let saying {
                VStack(spacing: 6) {
                    Text(rtl(saying.text)).font(HisnFont.saying(18)).lineSpacing(9).foregroundColor(look.ink)
                        .multilineTextAlignment(.center).environment(\.layoutDirection, .rightToLeft)
                        .frame(maxWidth: .infinity).fixedSize(horizontal: false, vertical: true)
                    Text(ia("\(saying.author) · from Hisn's library", "\(saying.author) · من مكتبة حصن")).font(HisnFont.body(11.5)).foregroundColor(look.sub)
                }
                .padding(14).hisnCard(look, radius: 22)
            }
            if shelved {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark.circle.fill").foregroundColor(look.kept)
                    Text(ia("On your shelf", "في خزانتك")).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                }
                .frame(maxWidth: .infinity, minHeight: 52)
            } else {
                HisnPrimaryButton(label: ia("Put it on my shelf", "ضعها في خزانتي")) {
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                    HisnGifts.putOnShelf(gift)
                    withAnimation { shelved = true }
                }
            }
            if let saying {
                HisnSayingShareMenu(saying: saying) {
                    Text(ia("Share the word", "شارك الكلمة")).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                        .frame(maxWidth: .infinity, minHeight: 48).overlay(Capsule().stroke(look.line, lineWidth: 1.5))
                }
            }
        }
        .onAppear { shelved = HisnGifts.onShelf(gift) }
    }
}

// MARK: - The Friday harvest

struct HisnHarvestView: View {
    @Environment(\.hisnLook) private var look
    let saturday: Int
    @State private var pick: String?
    @State private var shareImage: UIImage?
    @State private var hardHour = HisnReminderPlan.hardHour

    static func range(_ sat: Int, weekday: Bool = true) -> String {
        let f = DateFormatter(); f.locale = Locale(identifier: hisnArabic() ? "ar@numbers=latn" : "en")
        f.setLocalizedDateFormatFromTemplate("dMMMM")
        let a = HisnJourney.date(of: sat), b = HisnJourney.date(of: sat + 6)
        let dayA = Calendar.current.component(.day, from: a)
        let sameMonth = Calendar.current.component(.month, from: a) == Calendar.current.component(.month, from: b)
        let dayB = Calendar.current.component(.day, from: b)
        // "من 21 إلى 27 نوفمبر" in Arabic, "November 21 to 27" in English.
        let from = hisnArabic() ? (sameMonth ? "\(dayA)" : f.string(from: a)) : f.string(from: a)
        let to = hisnArabic() ? f.string(from: b) : (sameMonth ? "\(dayB)" : f.string(from: b))
        let body = ia("\(from) to \(to)", "من \(from) إلى \(to)")
        return weekday ? ia("Friday · ", "الجمعة · ") + body : body
    }

    private var days: [Int] { (saturday..<(saturday + 7)).filter { $0 <= HisnJourney.today } }
    private var nights: Int { days.filter { HisnProgressView.kept($0) }.count }
    private var sealedCount: Int { HisnHabits.sealedIn(weekOf: saturday) }
    private var prayers: Int { days.reduce(0) { $0 + HisnPrayers.prayed($1).nonzeroBitCount } }
    private var victories: [HisnVictories.Entry] {
        let a = HisnJourney.date(of: saturday), b = HisnJourney.date(of: saturday + 7)
        return HisnVictories.all.filter { $0.date >= a && $0.date < b }
    }

    /// The three-hour window holding most of the week's victories, by the same rule as Android's
    /// HabitDay.hardestStart: at least three victories, and a window with at least two and at least half
    /// of them. A tie goes to the earliest window.
    private var hardest: (hour: Int, count: Int)? {
        let v = victories
        guard v.count >= 3 else { return nil }
        var hours = [Int](repeating: 0, count: 24)
        for e in v { hours[Calendar.current.component(.hour, from: e.date)] += 1 }
        var best = -1, bestSum = 0
        for start in 0..<24 {
            let sum = (0..<3).reduce(0) { $0 + hours[(start + $1) % 24] }
            if sum > bestSum { bestSum = sum; best = start }
        }
        return bestSum >= 2 && bestSum * 2 >= v.count ? (best, bestSum) : nil
    }

    static func clock(_ h: Int) -> String { String(format: "%02d:00", h % 24) }

    private var options: [String] {
        var out: [String] = []
        for d in days { if let i = HisnHabits.intent(d), !out.contains(i) { out.append(i) } }
        for f in HisnHabits.fixedIntentions + [("Fasting on Monday", "صيام الاثنين")] {
            let s = ia(f.0, f.1); if !out.contains(s) { out.append(s) }
        }
        return Array(out.prefix(7))
    }

    var body: some View {
        HisnPage(title: ia("Your week's harvest", "حصاد أسبوعك")) {
            Text(Self.range(saturday)).font(HisnFont.body(12.5)).foregroundColor(look.sub)
            HStack(spacing: 6) {
                HisnStatBox(value: "\(nights)", label: ia("nights", "ليالٍ"))
                HisnStatBox(value: "\(sealedCount)", label: ia("days sealed", "أيام مختومة"))
                // Prayers and victories only when the person uses them: no row of made-up zeros.
                if prayers > 0 { HisnStatBox(value: "\(prayers)/35", label: ia("prayers", "صلاة")) }
                if !victories.isEmpty { HisnStatBox(value: "\(victories.count)", label: ia("victories", "انتصارات")) }
            }
            if let h = hardest {
                VStack(alignment: .leading, spacing: 3) {
                    Text(ia("What we saw", "ما رأيناه")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
                    Text(ia("Your hardest hours: \(Self.clock(h.hour)) to \(Self.clock(h.hour + 3))", "أصعب ساعاتك بين \(Self.clock(h.hour)) و\(Self.clock(h.hour + 3))"))
                        .font(HisnFont.title(16)).foregroundColor(look.ink)
                    Text(ia("\(h.count) of your \(victories.count) victories this week came in them.",
                            "كان \(h.count) من انتصاراتك هذا الأسبوع فيها، من أصل \(victories.count)."))
                        .font(HisnFont.body(12)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
                    let on = hardHour == h.hour
                    Button {
                        UIImpactFeedbackGenerator(style: .light).impactOccurred()
                        if on { hardHour = nil; HisnReminderPlan.setHardHour(nil) }
                        else { Task { hardHour = await HisnReminderPlan.remindBefore(hour: h.hour) ? h.hour : nil } }
                    } label: {
                        Text(on ? ia("A reminder at \(HisnPrayerTimes.hhmm(HisnReminderPlan.hardMinute(h.hour))) each day · on",
                                     "تذكير عند \(HisnPrayerTimes.hhmm(HisnReminderPlan.hardMinute(h.hour))) كل يوم · مفعّل")
                                : ia("A reminder before these hours", "تذكير قبل هذه الساعات"))
                            .font(HisnFont.body(13.5, .bold)).foregroundColor(on ? look.priInk : look.ink)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(Capsule().fill(on ? look.pri : Color.clear))
                            .overlay(Capsule().stroke(on ? look.pri : look.line, lineWidth: 1.5))
                    }
                    .buttonStyle(.plain).padding(.top, 8)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
                .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22)
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(ia("For the coming week", "للأسبوع القادم")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
                Text(ia("What will you hold on to?", "ما الذي تثبّته؟")).font(HisnFont.title(16)).foregroundColor(look.ink)
                HisnFlow(spacing: 6) {
                    ForEach(options, id: \.self) { o in
                        let on = pick == o
                        Button {
                            UIImpactFeedbackGenerator(style: .light).impactOccurred()
                            pick = on ? nil : o
                            HisnHabits.setHarvestPick(saturday, pick)
                        } label: {
                            Text(o).font(HisnFont.body(12.5, .semibold)).foregroundColor(on ? look.priInk : look.ink)
                                .padding(.horizontal, 12).padding(.vertical, 7)
                                .background(Capsule().fill(on ? look.pri : Color.clear))
                                .overlay(Capsule().stroke(on ? look.pri : look.line, lineWidth: 1.5))
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(on ? .isSelected : [])
                    }
                }
                .padding(.top, 8)
            }
            .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22)
            HisnHarvestShareCard(nights: HisnJourney.nights, sealed: sealedCount)
                .environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
                .frame(height: 170).clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            if let shareImage {
                ShareLink(item: Image(uiImage: shareImage), preview: SharePreview(ia("Hisn", "حصن"), image: Image(uiImage: shareImage))) {
                    Text(ia("Share the card", "شارك البطاقة")).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                        .frame(maxWidth: .infinity, minHeight: 48).overlay(Capsule().stroke(look.line, lineWidth: 1.5))
                }
                .buttonStyle(.plain)
            }
        }
        .onAppear {
            pick = HisnHabits.harvestPick(saturday)
            shareImage = Self.render(nights: HisnJourney.nights, sealed: sealedCount)
        }
    }

    /// The card as a picture: the night painting, "Hisn", the nights and this week's seals. Nothing else.
    @MainActor static func render(nights: Int, sealed: Int) -> UIImage? {
        let card = HisnHarvestShareCard(nights: nights, sealed: sealed)
            .environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
            .frame(width: 360, height: 220)
        let r = ImageRenderer(content: card)
        r.scale = 3
        #if DEBUG
        // For checking the picture itself: the app's tmp folder, debug builds only.
        try? r.uiImage?.pngData()?.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("hisn-share-card.png"))
        #endif
        return r.uiImage
    }
}

private struct HisnStatBox: View {
    @Environment(\.hisnLook) private var look
    let value: String
    let label: String
    var body: some View {
        VStack(spacing: 2) {
            Text(value).font(HisnFont.number(20)).foregroundColor(look.ink).lineLimit(1).minimumScaleFactor(0.7)
                .environment(\.layoutDirection, .leftToRight)
            Text(label).font(HisnFont.body(10.5)).foregroundColor(look.sub).lineLimit(1).minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 10).padding(.horizontal, 3)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(look.soft))
    }
}

struct HisnHarvestShareCard: View {
    let nights: Int
    let sealed: Int
    static func line(nights: Int, _ sealed: Int) -> String {
        let ar: String
        switch sealed {
        case 0: ar = ""
        case 1: ar = " · يوم واحد مختوم هذا الأسبوع"
        case 2: ar = " · يومان مختومان هذا الأسبوع"
        case 3...10: ar = " · \(sealed) أيام مختومة هذا الأسبوع"
        default: ar = " · \(sealed) يومًا مختومًا هذا الأسبوع"
        }
        let en = sealed == 0 ? "" : " · \(sealed) day\(sealed == 1 ? "" : "s") sealed this week"
        return ia((nights == 1 ? "night of light" : "nights of light") + en, "ليلة من النور" + ar)
    }
    var body: some View {
        ZStack(alignment: .topLeading) {
            Image("hisn_bg_layl").resizable().scaledToFill()
                .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
                .clipped()
                .overlay(Color(red: 10 / 255, green: 9 / 255, blue: 30 / 255).opacity(0.35))
            VStack(alignment: .leading) {
                HStack(spacing: 8) {
                    HisnGlassMark(size: 26)
                    Text(ia("Hisn", "حصن")).font(HisnFont.title(17)).foregroundColor(.white)
                }
                Spacer()
                Text("\(nights)").font(HisnFont.number(46)).foregroundColor(.white)
                Text(Self.line(nights: nights, sealed)).font(HisnFont.body(12.5)).foregroundColor(.white.opacity(0.88))
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
    }
}

// MARK: - Share the good

/// One page for everything worth passing on: the app itself, the nights as a picture, and today's saying.
/// Nothing here says what the person is guarding against: the words name the daily practice only, and the
/// picture carries the count of nights and this week's sealed days.
struct HisnShareView: View {
    @Environment(\.hisnLook) private var look
    @State private var card: UIImage?

    /// The app's public address, added to the invitation once there is one to give.
    static let link = ""

    static var invitation: String {
        let words = ia("I use Hisn to stay steady: adhkār, a daily reading and an evening reckoning. Try it.",
                       "أستعين بتطبيق حصن على المداومة: أذكار ووِرد ومحاسبة كل يوم. جرّبه.")
        return link.isEmpty ? words : words + "\n" + link
    }

    private var sealed: Int { HisnHabits.sealedIn(weekOf: HisnHabits.saturday(of: HisnJourney.today)) }

    var body: some View {
        HisnPage(title: ia("Share the good", "شارك الخير")) {
            VStack(spacing: 4) {
                Text(rtl("«مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ فَاعِلِهِ»")).font(HisnFont.saying(18)).lineSpacing(8).foregroundColor(look.ink)
                    .multilineTextAlignment(.center).environment(\.layoutDirection, .rightToLeft).fixedSize(horizontal: false, vertical: true)
                if !hisnArabic() {
                    Text("“Whoever guides to good has a reward like that of the one who does it.”").font(HisnFont.body(12.5))
                        .foregroundColor(look.ink.opacity(0.85)).multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                }
                Text(ia("Ṣaḥīḥ Muslim 1893", "صحيح مسلم 1893")).font(HisnFont.body(11)).foregroundColor(look.sub)
            }
            .padding(14).frame(maxWidth: .infinity).hisnCard(look, radius: 22)

            section(ia("The app", "التطبيق"), ia("Invite someone to Hisn", "ادعُ أحدًا إلى حصن"),
                    ia("A short message in your name. It says what you practise each day, nothing more.",
                       "رسالة قصيرة باسمك. فيها ما تداوم عليه كل يوم، ولا شيء غيره.")) {
                Text(Self.invitation).font(HisnFont.body(13.5)).foregroundColor(look.ink)
                    .padding(12).frame(maxWidth: .infinity, alignment: .leading)
                    .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(look.soft))
                ShareLink(item: Self.invitation) { button(ia("Share Hisn", "شارك حصن"), filled: true) }.buttonStyle(.plain)
            }

            section(ia("Your nights", "لياليك"), ia("Share your nights as a picture", "شارك لياليك صورةً"),
                    ia("Only the count of nights and this week's sealed days. Never a slip, a note, or anything blocked.",
                       "عدد الليالي وأيام هذا الأسبوع المختومة فقط. لا زلّة ولا ملاحظة ولا شيء مما حُجب.")) {
                HisnHarvestShareCard(nights: HisnJourney.nights, sealed: sealed)
                    .environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
                    .frame(height: 170).clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                if let card {
                    ShareLink(item: Image(uiImage: card), preview: SharePreview(ia("Hisn", "حصن"), image: Image(uiImage: card))) {
                        button(ia("Share the card", "شارك البطاقة"), filled: false)
                    }
                    .buttonStyle(.plain)
                }
            }

            if let q = HisnSayings.shared.daily() {
                section(ia("A word", "كلمة"), ia("Share today's saying", "شارك قول اليوم"), nil) {
                    HisnQuote(text: q.text, source: q.source)
                    HisnSayingShareMenu(saying: q) { button(ia("Share the saying", "شارك القول"), filled: false) }
                }
            }
        }
        .task { card = HisnHarvestView.render(nights: HisnJourney.nights, sealed: sealed) }
    }

    private func section<C: View>(_ kicker: String, _ title: String, _ sub: String?, @ViewBuilder _ content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(kicker).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
            Text(title).font(HisnFont.title(17)).foregroundColor(look.ink)
            if let sub { Text(sub).font(HisnFont.body(12.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true) }
            content()
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22)
    }

    private func button(_ label: String, filled: Bool) -> some View {
        Text(label).font(HisnFont.body(15, .bold)).foregroundColor(filled ? look.priInk : look.ink)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(Capsule().fill(filled ? look.pri : Color.clear))
            .overlay(Capsule().stroke(filled ? Color.clear : look.line, lineWidth: 1.5))
    }
}

// MARK: - A saying as a picture

/// The shape of the shared picture: tall for statuses and stories, shorter for feeds and chats.
enum HisnPictureShape: String, CaseIterable, Identifiable {
    case story, post, square
    var id: String { rawValue }
    var size: CGSize {
        switch self { case .story: return CGSize(width: 360, height: 640); case .post: return CGSize(width: 360, height: 450); case .square: return CGSize(width: 360, height: 360) }
    }
    var name: String {
        switch self { case .story: return ia("Story", "قصة"); case .post: return ia("Post", "منشور"); case .square: return ia("Square", "مربّع") }
    }
}

/// What is behind the words: six of the app's own skies, and four plain papers.
enum HisnPictureSky: String, CaseIterable, Identifiable {
    case night, lastThird, sunset, dawn, day, afternoon, onyx, paper, white, sand
    var id: String { rawValue }
    /// The painting, for the skies; nil for the plain ones.
    var image: String? {
        switch self {
        case .night: return "hisn_bg_layl"
        case .lastThird: return "hisn_bg_sahar"
        case .sunset: return "hisn_bg_maghrib"
        case .dawn: return "hisn_bg_fajr"
        case .day: return "hisn_bg_madinah"
        case .afternoon: return "hisn_bg_asr"
        default: return nil
        }
    }
    var name: String {
        switch self {
        case .night: return ia("Night", "الليل")
        case .lastThird: return ia("Before dawn", "السَّحَر")
        case .sunset: return ia("Sunset", "المغرب")
        case .dawn: return ia("Dawn", "الفجر")
        case .day: return ia("Day", "النهار")
        case .afternoon: return ia("Afternoon", "العصر")
        case .onyx: return ia("Black", "أسود")
        case .paper: return ia("Paper", "ورق")
        case .white: return ia("White", "أبيض")
        case .sand: return ia("Sand", "رمل")
        }
    }
    /// Light backgrounds take dark ink and the dark glass logo.
    var light: Bool { self == .paper || self == .white || self == .sand }
    var ink: Color {
        switch self { case .paper: return Color(hex: 0x14261E); case .white: return Color(hex: 0x14151A); case .sand: return Color(hex: 0x3A2A14); default: return .white }
    }
    var accent: Color {
        switch self { case .paper: return Color(hex: 0xB8862B); case .white: return Color(hex: 0x9AA0AD); case .sand: return Color(hex: 0x8A5A12); case .onyx: return Color(hex: 0xD9A441); default: return Color(hex: 0xF0C96B) }
    }
    /// The plain backgrounds, top to bottom.
    var fill: [Color] {
        switch self {
        case .onyx: return [Color(hex: 0x23242B), Color(hex: 0x060608)]
        case .paper: return [Color(hex: 0xFBF8EE), Color(hex: 0xF3EEDD)]
        case .white: return [.white, Color(hex: 0xF1F2F5)]
        case .sand: return [Color(hex: 0xEFE2C6), Color(hex: 0xE3D0A8)]
        default: return []
        }
    }
    /// How much a painting is darkened so white words stay readable on it.
    var veil: (top: Double, bottom: Double) {
        switch self { case .dawn, .day, .afternoon: return (0.46, 0.34); default: return (0.42, 0.22) }
    }
    var veilColor: Color {
        switch self { case .dawn: return Color(hex: 0x3A1E4A); case .day: return Color(hex: 0x0B2A21); case .afternoon: return Color(hex: 0x3A2410); default: return Color(hex: 0x080822) }
    }
}

/// How large the saying is set, on top of the size its length already gives it.
enum HisnPictureText: String, CaseIterable, Identifiable {
    case small, medium, large
    var id: String { rawValue }
    var scale: CGFloat { self == .small ? 0.84 : self == .medium ? 1 : 1.2 }
    var name: String { self == .small ? ia("Small", "صغير") : self == .medium ? ia("Medium", "متوسط") : ia("Large", "كبير") }
}

/// The picture itself: the glass logo and the name at the top, the saying large in the middle, and under
/// it the scholar's name with his book and page. Nothing about the person who shares it.
struct HisnSayingPictureCard: View {
    let saying: HisnSaying
    var shape: HisnPictureShape = .story
    var sky: HisnPictureSky = .night
    var text: HisnPictureText = .medium

    private var words: String { saying.text.split(whereSeparator: { $0.isWhitespace }).joined(separator: " ") }
    private var size: CGFloat {
        let n = words.count
        let base: CGFloat = n <= 60 ? 34 : n <= 120 ? 28 : n <= 220 ? 23 : n <= 400 ? 18.5 : 15
        return base * (shape == .story ? 1 : shape == .post ? 0.86 : 0.74) * text.scale
    }

    var body: some View {
        let s = shape.size
        VStack(spacing: 0) {
            let tall = shape == .story
            HStack(spacing: 9) {
                HisnGlassMark(size: tall ? 30 : 26, dark: sky.light)
                Text(ia("Hisn", "حصن")).font(HisnFont.title(tall ? 24 : 21)).foregroundColor(sky.ink)
            }
            .environment(\.layoutDirection, hisnArabic() ? .rightToLeft : .leftToRight)
            .padding(.top, tall ? 30 : 20)
            Spacer(minLength: 6)
            Text("”").font(.system(size: tall ? 62 : 48, weight: .bold, design: .serif)).foregroundColor(sky.accent).frame(height: tall ? 30 : 22, alignment: .top)
            Text(rtl(words)).font(HisnFont.saying(size)).lineSpacing(size * 0.42).foregroundColor(sky.ink)
                .multilineTextAlignment(.center).environment(\.layoutDirection, .rightToLeft)
                .minimumScaleFactor(0.4)
                .shadow(color: sky.light ? .clear : Color(hex: 0x05051E).opacity(0.55), radius: 5, y: 1)
                .padding(.horizontal, 28).padding(.top, tall ? 14 : 10)
            Spacer(minLength: 6)
            HStack(spacing: 8) {
                Rectangle().fill(sky.accent.opacity(0.7)).frame(width: 38, height: 1)
                Rectangle().fill(sky.accent).frame(width: 6, height: 6).rotationEffect(.degrees(45))
                Rectangle().fill(sky.accent.opacity(0.7)).frame(width: 38, height: 1)
            }
            Text(saying.author).font(HisnFont.title(tall ? 22 : 19)).foregroundColor(sky.ink).padding(.top, tall ? 10 : 7)
            Text(ia("\(saying.title) · p. \(saying.pageLabel)", "\(saying.title) · ص \(saying.pageLabel)"))
                .font(HisnFont.body(tall ? 13 : 12, .medium)).foregroundColor(sky.ink.opacity(0.82))
                .multilineTextAlignment(.center).lineLimit(2).padding(.horizontal, 26).padding(.top, 2)
                .padding(.bottom, tall ? 30 : 18)
        }
        .frame(width: s.width, height: s.height)
        .background(backdrop(s))
        .overlay { if sky.image == nil { Rectangle().stroke(sky.accent.opacity(0.5), lineWidth: 1).padding(11) } }
        .clipped()
    }

    @ViewBuilder private func backdrop(_ s: CGSize) -> some View {
        if let image = sky.image {
            Image(image).resizable().scaledToFill().frame(width: s.width, height: s.height, alignment: .bottom).clipped()
                .overlay(LinearGradient(colors: [sky.veilColor.opacity(sky.veil.top), sky.veilColor.opacity(sky.veil.bottom)], startPoint: .top, endPoint: .bottom))
        } else {
            LinearGradient(colors: sky.fill, startPoint: .top, endPoint: .bottom)
        }
    }

    @MainActor static func render(_ saying: HisnSaying, shape: HisnPictureShape, sky: HisnPictureSky, text: HisnPictureText = .medium) -> UIImage? {
        let r = ImageRenderer(content: HisnSayingPictureCard(saying: saying, shape: shape, sky: sky, text: text))
        r.scale = 3
        #if DEBUG
        // For checking the picture itself: the app's tmp folder, debug builds only.
        try? r.uiImage?.pngData()?.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("hisn-saying-\(shape.rawValue)-\(sky.rawValue).png"))
        #endif
        return r.uiImage
    }
}

/// The step before sharing a picture: the person picks the shape and the sky, sees the result, then shares.
struct HisnSayingPictureSheet: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.dismiss) private var dismiss
    let saying: HisnSaying
    @AppStorage("hisn.share.shape") private var shapeKey = HisnPictureShape.story.rawValue
    @AppStorage("hisn.share.sky") private var skyKey = HisnPictureSky.night.rawValue
    @AppStorage("hisn.share.text") private var textKey = HisnPictureText.medium.rawValue
    @State private var picture: UIImage?

    private var text: HisnPictureText { HisnPictureText(rawValue: textKey) ?? .medium }
    private var shape: HisnPictureShape { HisnPictureShape(rawValue: shapeKey) ?? .story }
    private var sky: HisnPictureSky { HisnPictureSky(rawValue: skyKey) ?? .night }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    let scale: CGFloat = shape == .story ? 0.56 : shape == .post ? 0.72 : 0.8
                    HisnSayingPictureCard(saying: saying, shape: shape, sky: sky, text: text)
                        .scaleEffect(scale)
                        .frame(width: shape.size.width * scale, height: shape.size.height * scale)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .shadow(color: .black.opacity(0.22), radius: 12, y: 6)
                        .accessibilityLabel(ia("Preview of the picture", "معاينة الصورة"))
                    Picker(ia("Shape", "الشكل"), selection: $shapeKey) {
                        ForEach(HisnPictureShape.allCases) { Text($0.name).tag($0.rawValue) }
                    }
                    .pickerStyle(.segmented)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(HisnPictureSky.allCases) { option in
                                let on = option == sky
                                Button { skyKey = option.rawValue } label: {
                                    VStack(spacing: 5) {
                                        Group {
                                            if let image = option.image { Image(image).resizable().scaledToFill() }
                                            else { LinearGradient(colors: option.fill, startPoint: .top, endPoint: .bottom) }
                                        }
                                        .frame(width: 64, height: 52)
                                        .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                                        .overlay(RoundedRectangle(cornerRadius: 11, style: .continuous).stroke(on ? look.pri : look.line, lineWidth: on ? 2.5 : 1))
                                        Text(option.name).font(HisnFont.body(11.5, on ? .bold : .regular)).foregroundColor(on ? look.ink : look.sub)
                                    }
                                }
                                .buttonStyle(.plain)
                                .accessibilityAddTraits(on ? .isSelected : [])
                            }
                        }
                        .padding(.horizontal, 2).padding(.vertical, 2)
                    }
                    HStack {
                        Text(ia("Text size", "حجم الخط")).font(HisnFont.body(13)).foregroundColor(look.sub)
                        Picker(ia("Text size", "حجم الخط"), selection: $textKey) {
                            ForEach(HisnPictureText.allCases) { Text($0.name).tag($0.rawValue) }
                        }
                        .pickerStyle(.segmented)
                    }
                    if let picture {
                        ShareLink(item: Image(uiImage: picture), preview: SharePreview(ia("A saying from Hisn", "قول من حصن"), image: Image(uiImage: picture))) {
                            Text(ia("Share the picture", "شارك الصورة")).font(HisnFont.body(16, .bold)).foregroundColor(look.priInk)
                                .frame(maxWidth: .infinity, minHeight: 52).background(Capsule().fill(look.pri))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
            }
            .background(look.sky.ignoresSafeArea())
            .navigationTitle(ia("Share as a picture", "شارك صورةً")).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(ia("Close", "إغلاق")) { dismiss() } } }
        }
        .task(id: shapeKey + skyKey + textKey) { picture = HisnSayingPictureCard.render(saying, shape: shape, sky: sky, text: text) }
    }
}

/// The share button of a saying: as a picture (through the picker), or as text.
struct HisnSayingShareMenu<Label: View>: View {
    @Environment(\.hisnLook) private var look
    let saying: HisnSaying
    @ViewBuilder let label: () -> Label
    @State private var picking = false

    var body: some View {
        Menu {
            Button { picking = true } label: { SwiftUI.Label(ia("As a picture", "صورةً"), systemImage: "photo") }
            ShareLink(item: "«\(saying.text)»\n— \(saying.source)") {
                SwiftUI.Label(ia("As text", "نصًّا"), systemImage: "text.alignright")
            }
        } label: { label() }
        .accessibilityLabel(ia("Share", "مشاركة"))
        .sheet(isPresented: $picking) { HisnSayingPictureSheet(saying: saying).hisnEnvironment(look) }
    }
}

// MARK: - The logo in glass

/// Hisn's gate in white glass: a thin, see-through white body, so the colour behind it comes through,
/// a bright edge where the light catches, a soft shine across the top, and a shadow to lift it off pale
/// backgrounds. The outline is the same gate as everywhere else (HisnGateMark).
struct HisnGlassMark: View {
    var size: CGFloat = 28
    /// Black glass, for light backgrounds where white glass would vanish.
    var dark = false

    var body: some View {
        let mark = HisnGateMark()
        let body: Color = dark ? Color(hex: 0x15161B) : .white
        ZStack {
            mark.fill(LinearGradient(stops: [.init(color: body.opacity(dark ? 0.78 : 0.62), location: 0),
                                             .init(color: body.opacity(dark ? 0.9 : 0.26), location: 0.55),
                                             .init(color: body.opacity(dark ? 0.98 : 0.44), location: 1)],
                                     startPoint: .top, endPoint: .bottom), style: FillStyle(eoFill: true))
            // The shine: brightest at the top left, gone by the middle.
            Ellipse().fill(LinearGradient(colors: [.white.opacity(0.6), .white.opacity(0)], startPoint: .top, endPoint: .bottom))
                .frame(width: size * 0.95, height: size * 0.6).offset(x: -size * 0.1, y: -size * 0.3)
                .mask(mark.fill(style: FillStyle(eoFill: true)))
            mark.stroke(LinearGradient(stops: [.init(color: .white, location: 0),
                                               .init(color: .white.opacity(0.3), location: 0.5),
                                               .init(color: .white.opacity(0.8), location: 1)],
                                       startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: max(1, size * 0.035))
        }
        .frame(width: size, height: size)
        .shadow(color: Color(red: 0.04, green: 0.05, blue: 0.16).opacity(0.38), radius: size * 0.09, y: size * 0.05)
        .accessibilityHidden(true)
    }
}
