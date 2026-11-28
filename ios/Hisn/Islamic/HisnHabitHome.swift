import SwiftUI
import UIKit

// Home's part of the daily loop (mockup screen 1), the reckoning's last step and the seal page (screen 2).

/// The seal's brass, the same in every look.
enum HisnSealColors {
    static let gold = Color(hex: 0xD9A441)
    static let rim = Color(hex: 0xB9832A)
    static let light = Color(hex: 0xF0CF86)
    static let ink = Color(hex: 0x3A2200)
    /// "Slipped, then came back".
    static let back = Color(hex: 0x2FB36B)
}

// MARK: - The ring's three arcs and their legend

/// Today's three tasks as three arcs around the nights, clockwise from the top: adhkār, reading, reckoning.
struct HisnTaskArcs: View {
    @Environment(\.hisnLook) private var look
    let done: [Bool]
    var lineWidth: CGFloat = 10
    var body: some View {
        ZStack {
            ForEach(0..<3, id: \.self) { i in
                let gap = 0.035
                let from = Double(i) / 3 + gap / 2, to = Double(i + 1) / 3 - gap / 2
                Circle().trim(from: from, to: to)
                    .stroke(look.acc.opacity(0.22), style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                if done[i] {
                    Circle().trim(from: from, to: to)
                        .stroke(look.acc, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                }
            }
        }
        .rotationEffect(.degrees(-90))
        // The first task starts where reading starts: clockwise in Arabic, counter-clockwise in English.
        .scaleEffect(x: hisnArabic() ? 1 : -1, y: 1)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }
}

struct HisnTaskLegend: View {
    @Environment(\.hisnLook) private var look
    let done: [Bool]
    var body: some View {
        HStack(spacing: 12) {
            ForEach(0..<3, id: \.self) { i in
                HStack(spacing: 4) {
                    Capsule().fill(done[i] ? look.acc : look.line).frame(width: 14, height: 4)
                    Text(HisnHabits.taskName(HisnHabits.tasks[i])).font(HisnFont.body(11.5, .medium)).foregroundColor(look.sub)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(ia("Today \(done.filter { $0 }.count) of 3", "اليوم \(done.filter { $0 }.count) من 3"))
    }
}

// MARK: - Open the day

/// Yesterday evening's intention, shown back in the morning, and "Bismillah, I begin my day".
/// After the tap it shrinks to one quiet line for the rest of the day.
struct HisnOpenDayCard: View {
    @Environment(\.hisnLook) private var look
    @State private var opened = HisnHabits.opened(HisnJourney.today)
    var body: some View {
        let today = HisnJourney.today
        let intent = HisnHabits.intent(today - 1)
        Group {
            if opened {
                if let intent {
                    HStack(spacing: 8) {
                        Circle().fill(look.acc).frame(width: 6, height: 6)
                        Text(ia("Today: «\(intent)»", "اليوم: «\(intent)»")).font(HisnFont.body(13, .medium)).foregroundColor(look.ink)
                            .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 0)
                    }
                    .padding(.horizontal, 14).padding(.vertical, 10)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(look.card.opacity(0.9)))
                    .padding(.horizontal, 16)
                }
            } else {
                VStack(alignment: .leading, spacing: 3) {
                    if let intent {
                        Text(ia("Your intention from last night", "نيّتك البارحة")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
                        Text(ia("«\(intent)»", "«\(intent)»")).font(HisnFont.title(17)).foregroundColor(look.ink)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(ia("You wrote it in last night's reckoning. Today is its day.", "كتبتها في محاسبة الأمس. هذا يومها."))
                            .font(HisnFont.body(12)).foregroundColor(look.sub).padding(.top, 1)
                    } else {
                        Text(ia("Tonight's reckoning lets you leave an intention for tomorrow.", "في محاسبة الليلة تترك نيّة لغدك، فتجدها هنا عند الفجر."))
                            .font(HisnFont.body(12.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
                    }
                    Button {
                        UIImpactFeedbackGenerator(style: .soft).impactOccurred()
                        HisnHabits.setOpened(today)
                        withAnimation(.easeOut(duration: 0.25)) { opened = true }
                    } label: {
                        Text(ia("Bismillah, I begin my day", "بسم الله، أبدأ يومي")).font(HisnFont.body(14, .bold)).foregroundColor(look.priInk)
                            .frame(maxWidth: .infinity, minHeight: 44).background(Capsule().fill(look.pri))
                    }
                    .buttonStyle(.plain).padding(.top, 9)
                }
                .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22).padding(.horizontal, 16)
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in opened = HisnHabits.opened(HisnJourney.today) }
    }
}

// MARK: - On the road: the stations and the gifts between them

struct HisnRoadCard: View {
    @Environment(\.hisnLook) private var look
    let nights: Int

    private struct Stop: Identifiable { let night: Int; let icon: String; let station: Bool; var id: Int { night } }

    /// Stations keep their own objects; the gift nights between them show the wrapped box until opened.
    private var stops: [Stop] {
        let stations = HisnJourney.stations.map { Stop(night: $0.nights, icon: $0.icon, station: true) }
        let gifts = HisnGifts.all.filter { g in !stations.contains { $0.night == g.night } }
            .map { Stop(night: $0.night, icon: HisnGifts.onShelf($0) ? $0.icon : "gift_box", station: false) }
        let all = (stations + gifts).sorted { $0.night < $1.night }
        let lastReached = all.lastIndex { $0.night <= nights } ?? 0
        let start = max(0, min(lastReached, all.count - 5))
        return Array(all[start..<min(all.count, start + 5)])
    }

    var body: some View {
        let waiting = HisnGifts.waiting(nights: nights)
        let next = HisnGifts.next(nights: nights)
        let station = HisnJourney.stations(for: nights).next
        VStack(alignment: .leading, spacing: 2) {
            Text(ia("On the road", "على الطريق")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
            Group {
                if waiting != nil {
                    Text(ia("A gift is waiting for you", "هدية تنتظرك"))
                } else if let next {
                    Text(ia("A wrapped gift in \(HisnHabits.nightsEn(next.night - nights))", "هدية مغلقة بعد \(HisnHabits.nightsAr(next.night - nights))"))
                } else {
                    Text(ia("Every gift of the road is on your shelf", "كل هدايا الطريق في خزانتك"))
                }
            }
            .font(HisnFont.title(16)).foregroundColor(look.ink)
            if nights < station.nights {
                Text(ia("\(HisnHabits.nightsEn(station.nights - nights)) to \(station.en)", "\(HisnHabits.nightsAr(station.nights - nights, bare: true)) إلى \(station.ar)"))
                    .font(HisnFont.body(12)).foregroundColor(look.sub)
            }
            path(nextGift: next?.night).padding(.top, 10)
            if let waiting {
                NavigationLink(destination: HisnGiftView(gift: waiting).hisnEnvironment(look)) {
                    Text(ia("Open the gift of night \(waiting.night)", "افتح هدية الليلة \(waiting.night)")).font(HisnFont.body(14, .bold)).foregroundColor(look.priInk)
                        .frame(maxWidth: .infinity, minHeight: 44).background(Capsule().fill(look.pri))
                }
                .buttonStyle(.plain).padding(.top, 10)
            }
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22).padding(.horizontal, 16)
    }

    private func path(nextGift: Int?) -> some View {
        HStack(alignment: .bottom, spacing: 0) {
            ForEach(stops) { s in
                let reached = nights >= s.night
                let isNextGift = !s.station && s.night == nextGift
                VStack(spacing: 3) {
                    HisnIcon(s.icon, isNextGift || (!s.station && !reached) ? 30 : 38)
                        .frame(width: 38, height: 38)
                        .background(Circle().fill(look.card))
                        .grayscale(reached || isNextGift ? 0 : 1)
                        .opacity(reached || isNextGift ? 1 : 0.35)
                    Text("\(s.night)").font(HisnFont.body(12, .semibold)).foregroundColor(isNextGift ? look.acc : look.ink)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(ia("Night \(s.night)\(reached ? ", reached" : "")", "الليلة \(s.night)\(reached ? "، بلغتها" : "")"))
            }
        }
        .background(alignment: .bottom) {
            Rectangle().fill(look.line).frame(height: 2).padding(.horizontal, 24).padding(.bottom, 37)
        }
    }
}

// MARK: - Friday

/// On Fridays, at the top of Home: the week's harvest.
struct HisnFridayCard: View {
    @Environment(\.hisnLook) private var look
    var body: some View {
        let sat = HisnHabits.saturday(of: HisnJourney.today)
        NavigationLink(destination: HisnHarvestView(saturday: sat).hisnEnvironment(look)) {
            HStack(spacing: 12) {
                HisnIcon("gift_full_moon", 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text(ia("Your week's harvest", "حصاد أسبوعك")).font(HisnFont.title(16)).foregroundColor(look.ink)
                    Text(HisnHarvestView.range(sat)).font(HisnFont.body(12)).foregroundColor(look.sub)
                }
                Spacer(minLength: 0)
                Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
            }
            .padding(14).hisnCard(look, radius: 22)
        }
        .buttonStyle(.plain)
        .padding(.horizontal, 16)
    }
}

// MARK: - The reckoning's last step: tomorrow's intention

struct HisnIntentionStep: View {
    @Environment(\.hisnLook) private var look
    @Binding var text: String
    let suggestions: [String]
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(ia("Tomorrow's intention", "نيّة الغد")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
            Text(ia("One thing you mean to do tomorrow", "شيء واحد تنوي فعله غدًا")).font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
            Text(ia("You will find it in front of you at Fajr. You can leave it empty.", "ستجدها أمامك عند الفجر. ولك أن تتركها فارغة."))
                .font(HisnFont.body(12.5)).foregroundColor(look.sub).fixedSize(horizontal: false, vertical: true)
            HisnFlow(spacing: 6) {
                ForEach(suggestions, id: \.self) { s in
                    let on = text.trimmingCharacters(in: .whitespacesAndNewlines) == s
                    Button { text = on ? "" : s } label: {
                        Text(s).font(HisnFont.body(12.5, .semibold)).foregroundColor(on ? look.priInk : look.ink)
                            .padding(.horizontal, 12).padding(.vertical, 7)
                            .background(Capsule().fill(on ? look.pri : Color.clear))
                            .overlay(Capsule().stroke(on ? look.pri : look.line, lineWidth: 1.5))
                    }
                    .buttonStyle(.plain)
                }
            }
            TextField(ia("For example: phone outside the room before I sleep", "مثلًا: أضع الهاتف خارج الغرفة قبل النوم"), text: $text, axis: .vertical)
                .lineLimit(2...4).padding(10).background(RoundedRectangle(cornerRadius: 12).fill(look.soft))
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look)
    }
}

// MARK: - The week, Saturday to Friday

struct HisnSealWeek: View {
    @Environment(\.hisnLook) private var look
    let saturday: Int
    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 0) {
                ForEach(0..<7, id: \.self) { i in
                    let day = saturday + i
                    let date = HisnJourney.date(of: day)
                    let state = HisnHabits.state(day)
                    let today = day == HisnJourney.today
                    VStack(spacing: 5) {
                        Text(HisnDates.weekdayLetter(date)).font(HisnFont.body(10.5, today ? .bold : .medium))
                            .foregroundColor(today ? look.ink : look.sub)
                        Text("\(Calendar.current.component(.day, from: date))").font(HisnFont.body(11.5, .semibold))
                            .foregroundColor(state == .sealed ? HisnSealColors.ink : state == .slipBack ? HisnSealColors.back : look.ink)
                            .frame(width: 31, height: 31)
                            .background(Circle().fill(state == .sealed ? HisnSealColors.gold : .clear))
                            .overlay(Circle().strokeBorder(HisnSealColors.rim, lineWidth: state == .sealed ? 2 : 0))
                            .overlay(Circle().inset(by: 2).strokeBorder(HisnSealColors.light, lineWidth: state == .sealed ? 1.5 : 0))
                            .overlay(Circle().strokeBorder(state == .slipBack ? HisnSealColors.back : (today ? look.pri : look.line),
                                                           lineWidth: state == .sealed ? 0 : (state == .slipBack || today ? 2 : 1.5)))
                            .opacity(state == .future ? 0.5 : 1)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            HStack(spacing: 12) {
                key(fill: HisnSealColors.gold, ring: nil, ia("Sealed", "مختوم"))
                key(fill: nil, ring: HisnSealColors.back, ia("Slipped, then back", "زلّة ثم عودة"))
                key(fill: nil, ring: look.line, ia("Open", "مفتوح"))
            }
            .font(HisnFont.body(10.5)).foregroundColor(look.sub)
        }
    }

    private func key(fill: Color?, ring: Color?, _ label: String) -> some View {
        HStack(spacing: 4) {
            Circle().fill(fill ?? .clear).overlay(Circle().strokeBorder(ring ?? .clear, lineWidth: 2)).frame(width: 9, height: 9)
            Text(label)
        }
    }
}

// MARK: - The end of the day: the seal, or what is left

/// Al-Bukhārī 6464. The English is Muhsin Khan's published translation of the same words.
enum HisnSealHadith {
    static let arabic = "وَأَنَّ أَحَبَّ الأَعْمَالِ أَدْوَمُهَا إِلَى اللَّهِ وَإِنْ قَلَّ"
    static let english = "…the most beloved deed to Allah is the most regular and constant even if it were little."
    static var source: String { ia("Ṣaḥīḥ al-Bukhārī 6464 · tr. Muhsin Khan", "صحيح البخاري 6464") }
}

/// Shown when the third task is done (the seal, once), or after the reckoning when tasks are still open.
struct HisnDayEndView: View {
    /// "Good night" from Maghrib on, "Alḥamdulillāh" when the day is sealed earlier, as on Android.
    static var closing: String {
        HisnPrayers.nowMinutes() >= HisnPrayers.times(on: Date()).five[3] ? ia("Good night", "تصبح على خير") : ia("Alḥamdulillāh", "الحمد لله")
    }
    @Environment(\.hisnLook) private var look
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let onClose: () -> Void
    @State private var sealed = HisnHabits.sealed(HisnJourney.today)
    @State private var stamped = false

    var body: some View {
        NavigationStack {
            ZStack {
                look.sky.ignoresSafeArea()
                if sealed { sealPage } else { openPage }
            }
            .toolbar(.hidden, for: .navigationBar)
        }
        .preferredColorScheme(look.dark ? .dark : .light)
        .onAppear { if sealed { stamp() } }
        .onReceive(NotificationCenter.default.publisher(for: .hisnHabitsChanged)) { _ in
            if !sealed && HisnHabits.sealed(HisnJourney.today) { sealed = true; stamp() }
        }
    }

    private func stamp() {
        HisnHabits.markSealShown(HisnJourney.today)
        if reduceMotion { stamped = true } else {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.62).delay(0.15)) { stamped = true }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + (reduceMotion ? 0 : 0.3)) {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
        }
    }

    private var sealPage: some View {
        let today = HisnJourney.today
        return ScrollView {
            VStack(spacing: 10) {
                ZStack {
                    Circle().fill(HisnSealColors.gold)
                    Circle().strokeBorder(HisnSealColors.rim, lineWidth: 5)
                    Circle().inset(by: 5).strokeBorder(HisnSealColors.light, lineWidth: 4)
                    Circle().inset(by: 9).strokeBorder(HisnSealColors.rim, lineWidth: 2)
                    HisnIcon("gift_star_medal", 92)
                }
                .frame(width: 150, height: 150)
                .scaleEffect(stamped ? 1 : 1.7).opacity(stamped ? 1 : 0).rotationEffect(.degrees(stamped ? 0 : -14))
                .padding(.top, 34).padding(.bottom, 4)
                .accessibilityHidden(true)
                Text(ia("Your day is sealed", "خُتم يومك")).font(HisnFont.title(27)).foregroundColor(look.ink)
                    .accessibilityAddTraits(.isHeader)
                Text(HisnHabits.tasks.map(HisnHabits.taskName).joined(separator: " · ")).font(HisnFont.body(13)).foregroundColor(look.sub)
                HisnSealWeek(saturday: HisnHabits.saturday(of: today))
                    .padding(14).hisnCard(look, radius: 22).padding(.top, 6)
                VStack(spacing: 4) {
                    Text(rtl("«\(HisnSealHadith.arabic)»")).font(HisnFont.saying(17)).lineSpacing(8).foregroundColor(look.ink)
                        .multilineTextAlignment(.center).environment(\.layoutDirection, .rightToLeft).fixedSize(horizontal: false, vertical: true)
                    if !hisnArabic() {
                        Text("“\(HisnSealHadith.english)”").font(HisnFont.body(12.5)).foregroundColor(look.ink.opacity(0.85))
                            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    }
                    Text(HisnSealHadith.source).font(HisnFont.body(11)).foregroundColor(look.sub)
                }
                .padding(14).frame(maxWidth: .infinity).hisnCard(look, radius: 22)
                if let intent = HisnHabits.intent(today) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(ia("Tomorrow's intention", "نيّة الغد")).font(HisnFont.body(11.5, .bold)).foregroundColor(look.acc)
                        Text("«\(intent)»").font(HisnFont.title(16)).foregroundColor(look.ink).fixedSize(horizontal: false, vertical: true)
                        Text(ia("You will find it in front of you at Fajr.", "ستجدها أمامك عند الفجر.")).font(HisnFont.body(12)).foregroundColor(look.sub)
                    }
                    .padding(14).frame(maxWidth: .infinity, alignment: .leading).hisnCard(look, radius: 22)
                }
                HisnPrimaryButton(label: Self.closing, action: onClose).padding(.top, 4)
            }
            .padding(.horizontal, 16).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
        }
    }

    private var openPage: some View {
        let missing = HisnHabits.tasks.filter { !HisnJourney.done($0) }
        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HisnIcon("lantern", 80).frame(maxWidth: .infinity).padding(.top, 40)
                HisnTitle(text: ia("Your reckoning is saved", "حُفظت محاسبتك"), center: true)
                HisnSub(text: ia("The day is sealed when its three are done. What is left:", "يُختم اليوم حين تتمّ مهامه الثلاث. بقي:"), center: true)
                ForEach(missing, id: \.self) { task in
                    NavigationLink(destination: destination(task).hisnEnvironment(look)) {
                        HStack(spacing: 12) {
                            HisnIcon(task == "adhkar" ? "misbaha" : task == "read" ? "quran" : "lantern", 34)
                            Text(task == "adhkar" ? ia("Morning adhkār", "أذكار الصباح") : task == "read" ? ia("Today's reading", "ورد اليوم") : ia("Evening reckoning", "محاسبة المساء"))
                                .font(HisnFont.body(15, .bold)).foregroundColor(look.ink)
                            Spacer()
                            Image(systemName: hisnArabic() ? "chevron.left" : "chevron.right").font(HisnFont.body(13, .semibold)).foregroundColor(look.sub)
                        }
                        .padding(14).hisnCard(look, radius: 18)
                    }
                    .buttonStyle(.plain)
                }
                Text(ia("A day not sealed stays open, and it erases nothing before it.", "اليوم الذي لم يُختم يبقى مفتوحًا، ولا يمحو ما قبله."))
                    .font(HisnFont.body(12.5)).foregroundColor(look.sub).multilineTextAlignment(.center).frame(maxWidth: .infinity)
                Button(action: onClose) {
                    Text(ia("Later", "لاحقًا")).font(HisnFont.body(15, .semibold)).foregroundColor(look.ink)
                        .frame(maxWidth: .infinity, minHeight: 48).overlay(Capsule().stroke(look.line, lineWidth: 1.5))
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
        }
    }

    @ViewBuilder private func destination(_ task: String) -> some View {
        switch task {
        case "adhkar": HisnAdhkarView()
        case "read": HisnReadingView()
        default: HisnReckoningView()
        }
    }
}

// MARK: - Debug: open a screen straight away for screenshots

#if DEBUG
/// Debug builds only: `-hisnOpen reckoning|dayend|gift12|harvest|progress|look|share` opens that screen over Home
/// once, so screenshots need no taps. Release builds never read it.
struct HisnDebugOpen: ViewModifier {
    @Environment(\.hisnLook) private var look
    @State private var open: String?
    func body(content: Content) -> some View {
        content
            .onAppear {
                if open == nil, let s = UserDefaults.standard.string(forKey: "hisnOpen"), !s.isEmpty {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { open = s }
                }
            }
            .fullScreenCover(item: Binding(get: { open.map(HisnDebugScreen.init) }, set: { open = $0?.id })) { item in
                Group {
                    if item.id == "dayend" {
                        HisnDayEndView(onClose: { open = nil })
                    } else {
                        NavigationStack { screen(item.id) }
                    }
                }
                .hisnEnvironment(look)
            }
    }
    @ViewBuilder private func screen(_ id: String) -> some View {
        switch id {
        case "reckoning": HisnReckoningView()
        case "harvest": HisnHarvestView(saturday: HisnHabits.lastFinishedWeek)
        case "progress": HisnProgressView()
        case "look": HisnLookPicker()
        case "share":
            // Also draws today's saying picture into tmp, so the picture itself can be checked.
            HisnShareView().task {
                guard let q = HisnSayings.shared.daily() else { return }
                for sky in HisnPictureSky.allCases { _ = HisnSayingPictureCard.render(q, shape: .post, sky: sky) }
                _ = HisnSayingPictureCard.render(q, shape: .story, sky: .night, text: .large)
                _ = HisnSayingPictureCard.render(q, shape: .square, sky: .onyx, text: .small)
            }
        default:
            if id.hasPrefix("gift"), let n = Int(id.dropFirst(4)), let g = HisnGifts.gift(n) { HisnGiftView(gift: g) } else { HisnProgressView() }
        }
    }
}
private struct HisnDebugScreen: Identifiable { let id: String }
#endif

extension View {
    /// `-hisnOpen` in debug builds; nothing in release builds.
    func hisnDebugOpen() -> some View {
        #if DEBUG
        return AnyView(modifier(HisnDebugOpen()))
        #else
        return self
        #endif
    }
}
