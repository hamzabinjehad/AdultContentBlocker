import SwiftUI
import UIKit

/// "Help now": what Islam advises for the hard minute first (wuḍūʾ and prayer, seeking refuge,
/// patience in a test), then the person's own line and promises, then what they chose to do instead.
struct HisnHelpView: View {
    @Environment(\.hisnLook) private var look
    @AppStorage("hisn.onboard.reason") private var reason = ""
    @AppStorage("hisn.onboard.instead") private var instead = "wudu,quran,rakah"
    @State private var wordSkip = 0
    let onBreathe: () -> Void
    var onSlip: (() -> Void)? = nil
    let onClose: () -> Void

    var body: some View {
        ZStack {
            LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Text(ia("Help now", "ساعدني الآن")).font(HisnFont.body(17, .bold)).foregroundColor(look.helpInk)
                    Spacer()
                    Button(action: onClose) {
                        Image(systemName: "xmark").font(HisnFont.body(17, .semibold)).foregroundColor(look.helpInk).frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(ia("Close", "إغلاق"))
                }
                .padding(.horizontal, 18)
                ScrollView {
                    VStack(spacing: 10) {
                        HisnIcon("phonedown", 74)
                        let mine = reason.trimmingCharacters(in: .whitespacesAndNewlines)
                        if !mine.isEmpty {
                            // The reason is the person's own words: quote and lay it out by the language it was written in.
                            let arabicText = mine.unicodeScalars.contains { (0x0600...0x06FF).contains($0.value) }
                            Text(arabicText ? rtl("«\(mine)»") : "\u{200E}“\(mine)”\u{200E}").font(HisnFont.body(16, .semibold)).foregroundColor(look.helpInk)
                                .environment(\.layoutDirection, arabicText ? .rightToLeft : .leftToRight)
                                .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(12).background(panel)
                        }
                        Text(ia("You made a promise to Allah, and He is near", "عاهدتَ الله، وهو قريب"))
                            .font(HisnFont.title(26)).foregroundColor(look.helpInk).multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        HisnVerse(text: "فَإِنِّى قَرِيبٌ", ref: ia("“Then surely I am nigh.” (Pickthall) · al-Baqara 186", "سورة البقرة، الآية 186"),
                                  size: 24, ink: look.helpInk)
                        Text(ia("What you promised:", "ما عاهدتَ عليه:")).font(HisnFont.body(13)).foregroundColor(look.helpInk.opacity(0.8))
                            .frame(maxWidth: .infinity, alignment: .center).padding(.top, 4)
                        ForEach(HisnContent.promises, id: \.0) { line in
                            HStack(spacing: 8) {
                                Image(systemName: "checkmark").font(HisnFont.body(13, .bold)).foregroundColor(look.kept)
                                Text(ia(line.0, line.1)).font(HisnFont.body(14.5, .semibold)).foregroundColor(look.helpInk)
                                Spacer(minLength: 0)
                            }
                            .padding(12).background(panel)
                        }
                        if let word = HisnSayings.shared.moment(.tempted).dropFirst(wordSkip).first {
                            HisnQuote(text: word.text, source: word.source, ink: look.helpInk).padding(.top, 6)
                            Button(ia("Another word", "كلمة أخرى")) { wordSkip += 1 }
                                .font(HisnFont.body(13, .bold)).foregroundColor(look.helpInk)
                        }
                        let mineInstead = HisnContent.instead.filter { Set(instead.split(separator: ",").map(String.init)).contains($0.key) }
                        if !mineInstead.isEmpty {
                            Text(ia("Then get up and do one of yours:", "ثم قم وافعل واحدًا مما اخترت:")).font(HisnFont.body(13))
                                .foregroundColor(look.helpInk.opacity(0.8)).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 6)
                            LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                                ForEach(mineInstead) { option in
                                    HStack(spacing: 6) {
                                        HisnIcon(option.icon, 30)
                                        Text(option.label).font(HisnFont.body(13.5, .medium)).foregroundColor(look.helpInk)
                                        Spacer(minLength: 0)
                                    }
                                    .padding(8).background(panel)
                                }
                            }
                        }
                        // The prototype's two answers: about to give in, or already fell.
                        HStack(spacing: 10) {
                            if let onSlip {
                                Button(action: onSlip) {
                                    Text(ia("I slipped", "وقعتُ")).font(HisnFont.body(16, .bold)).foregroundColor(look.helpInk)
                                        .frame(maxWidth: .infinity, minHeight: 52).background(Capsule().fill(Color.white.opacity(look.dark ? 0.12 : 0.75)))
                                }
                                .buttonStyle(.plain)
                            }
                            HisnPrimaryButton(label: ia("I'm about to give in", "أوشكتُ أن أضعف"), color: look.help, action: onBreathe)
                        }
                        .padding(.top, 10)
                    }
                    .padding(.horizontal, 18).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
                }
            }
        }
        .preferredColorScheme(look.dark ? .dark : .light)
    }

    private var panel: some View {
        RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? 0.08 : 0.7))
    }
}

/// Breathe with dhikr, as in the approved prototype: three rounds, a slow breath in and a breath out
/// with «أستغفر الله», then "It passed". The phone taps lightly at each change so the eyes can close.
struct HisnBreatheView: View {
    @Environment(\.hisnLook) private var look
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let onClose: () -> Void
    @State private var phase = 0          // 0, 1 = round 1 in/out ... 5 = round 3 out, 6 = done
    @State private var timer: Timer?
    @State private var logging = false

    private var done: Bool { phase >= 6 }
    private var inhale: Bool { phase % 2 == 0 }

    var body: some View {
        ZStack {
            LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            VStack(spacing: 16) {
                HStack {
                    Text(ia("Take control", "تمالك نفسك")).font(HisnFont.body(17, .bold)).foregroundColor(look.helpInk)
                    Spacer()
                    Button(action: close) {
                        Image(systemName: "xmark").font(HisnFont.body(17, .semibold)).foregroundColor(look.helpInk).frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(ia("Close", "إغلاق"))
                }
                Text(ia("Let's pause together", "لنتوقّف معًا")).font(HisnFont.body(26, .bold)).foregroundColor(look.helpInk)
                Text(ia("Urges pass; your promise stays. Breathe with the circle.", "الرغبة تمضي، ووعدك يبقى. تنفّس مع الدائرة."))
                    .font(HisnFont.body(15)).foregroundColor(look.helpInk.opacity(0.8)).multilineTextAlignment(.center)
                Spacer(minLength: 10)
                ZStack {
                    Circle().fill(look.help.opacity(look.dark ? 0.35 : 0.18))
                        .scaleEffect(done ? 0.8 : (inhale ? 1 : 0.55))
                        .animation(reduceMotion ? nil : .easeInOut(duration: 4), value: phase)
                    Text(done ? ia("It passed", "مضت") : (inhale ? ia("Breathe in", "شهيق") : ia("Breathe out", "زفير")))
                        .font(HisnFont.body(22, .bold)).foregroundColor(look.helpInk)
                }
                // Smaller once it is over, so the three next steps fit under it without crowding the clock.
                .frame(width: done ? 150 : 230, height: done ? 150 : 230)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.5), value: done)
                .accessibilityElement(children: .combine)
                Text("\u{200F}أَسْتَغْفِرُ ٱللَّٰهَ\u{200F}").font(.custom("GeezaPro", size: 26)).foregroundColor(look.helpInk)
                    .opacity(done || !inhale ? 1 : 0.35)
                Text(done ? ia("One more step makes it stay passed", "خطوة أخرى تجعلها تمضي حقًّا") : ia("Round \(phase / 2 + 1) of 3", "الجولة \(phase / 2 + 1) من 3"))
                    .font(HisnFont.body(14, .semibold)).foregroundColor(look.helpInk.opacity(0.75))
                if done {
                    // The prototype's "continue to prayer": wuḍūʾ, two rakʿahs, a du'a.
                    VStack(spacing: 8) {
                        ForEach([("ibrik", ia("Make wuḍūʾ", "توضّأ"), ia("Water and a fresh start", "ماء وبداية جديدة")),
                                 ("rug", ia("Pray two rakʿahs", "صلِّ ركعتين"), ia("Away from the phone", "بعيدًا عن الهاتف")),
                                 ("hands", ia("Say a du'a", "ادعُ"), "يا مقلّب القلوب ثبّت قلبي على دينك")], id: \.0) { step in
                            HStack(spacing: 12) {
                                HisnIcon(step.0, 40)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(step.1).font(HisnFont.body(15, .bold))
                                    Text(step.2).font(HisnFont.body(13)).opacity(0.8)
                                }
                                Spacer(minLength: 0)
                            }
                            .foregroundColor(look.helpInk).padding(12)
                            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(look.dark ? 0.08 : 0.7)))
                        }
                    }
                }
                Spacer(minLength: 10)
                if done {
                    HisnPrimaryButton(label: ia("Log your victory", "سجّل انتصارك"), color: look.help) { logging = true }
                }
                HisnPrimaryButton(label: done ? ia("Done, back home", "تمّ، العودة إلى الرئيسية") : ia("Stop", "توقّف"),
                                  white: done, color: done ? nil : look.help, action: close)
            }
            .padding(.horizontal, 22).padding(.bottom, 12).frame(maxWidth: 560)
        }
        .preferredColorScheme(look.dark ? .dark : .light)
        .onAppear(perform: start)
        .onDisappear { timer?.invalidate() }
        .fullScreenCover(isPresented: $logging) {
            ZStack {
                LinearGradient(colors: [look.helpTop, look.helpBottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
                HisnVictoryView(onDone: { logging = false; close() })
            }
            .hisnEnvironment(look)
            .preferredColorScheme(look.dark ? .dark : .light)
        }
    }

    private func start() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 4, repeats: true) { t in
            phase += 1
            UIImpactFeedbackGenerator(style: .soft).impactOccurred()
            if phase >= 6 {
                t.invalidate()
                UINotificationFeedbackGenerator().notificationOccurred(.success)
            }
        }
    }

    private func close() {
        timer?.invalidate()
        onClose()
    }
}
