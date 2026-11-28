import SwiftUI

/// First run in four chapters (You → Why it's hard → What helps → Your plan),
/// CleanPath's order with Unrot's own content: one question a screen, a
/// progress bar, a picture built only from the person's answers (no scare
/// score), setup, a hold-to-commit pledge, then the seed is planted.
struct UnrotOnboarding: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    let ruleSaved: Bool
    let onChooseApps: () -> Void
    let onLock: () -> Void
    let locked: Bool

    enum Step: Int, CaseIterable {
        case welcome, name, lessOf, before, when, feel, picture, cost, tricks, notWillpower, glass, helps, wave, lives, expect, day, instead, reason, setup, pledge, plant
        var chapter: LocalizedStringKey {
            switch self {
            case .welcome, .name, .lessOf, .before, .when, .feel: return "u.ob.ch.you"
            case .picture, .cost, .tricks, .notWillpower: return "u.ob.ch.why"
            case .glass, .helps, .wave, .lives, .expect, .day, .instead: return "u.ob.ch.helps"
            default: return "u.ob.ch.plan"
            }
        }
    }

    @State private var step: Step = .welcome
    @State private var answers = UnrotStore.Answers(beforeMinutes: 180)
    @State private var held = false
    @State private var plusOffer = false
    @FocusState private var typing: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            RadialGradient(colors: [Color(red: 0.141, green: 0.102, blue: 0.043), UPalette.base],
                           center: .top, startRadius: 0, endRadius: 600).ignoresSafeArea()
            // The first screen is an act, not a page: the person plants the seed with their own hand.
            if step == .welcome {
                UnrotPlantOpening { go(1) }.transition(.opacity)
            } else {
            VStack(spacing: 0) {
                if step != .plant { bar }
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) { content }
                        .padding(.horizontal, 22)
                        .padding(.top, 18)
                        .frame(maxWidth: 560)
                        .frame(maxWidth: .infinity)
                }
                .scrollIndicators(.hidden)
                .scrollDismissesKeyboard(.interactively)
                footer
            }
            }
        }
        .preferredColorScheme(.dark)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: step)
        .fullScreenCover(isPresented: $plusOffer) {
            UnrotPlusOffer(minutesADay: answers.beforeMinutes) { plusOffer = false; store.finishOnboarding(answers) }
        }
    }

    // MARK: - Chrome

    private var bar: some View {
        HStack(spacing: 12) {
            Button { go(-1) } label: {
                Image(systemName: "chevron.backward").font(.headline).foregroundStyle(UPalette.ink)
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(Text("u.back"))
            VStack(alignment: .leading, spacing: 6) {
                Text(step.chapter).font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.12))
                        Capsule().fill(UPalette.gold)
                            .frame(width: geo.size.width * Double(step.rawValue) / Double(Step.allCases.count - 1))
                    }
                }
                .frame(height: 5)
            }
            .accessibilityElement()
            .accessibilityLabel(Text("u.ob.progress \(step.rawValue) \(Step.allCases.count - 1)"))
            // The tree travels through the setup: a seed at first, a sprout from the halfway step.
            Image(step.rawValue * 2 >= Step.allCases.count - 1 ? "glass_sprout" : "glass_seed")
                .resizable().scaledToFit().frame(width: 44, height: 44)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 22))
                .animation(.easeInOut(duration: 0.6), value: step.rawValue * 2 >= Step.allCases.count - 1)
                .accessibilityHidden(true)
        }
        .padding(.horizontal, 10)
    }

    @ViewBuilder private var footer: some View {
        VStack(spacing: 10) {
            switch step {
            case .welcome:
                UGoldButton(title: "u.ob.start", wide: true) { go(1) }
            case .pledge:
                HoldButton(done: $held) { go(1) }
            case .plant:
                UGoldButton(title: "u.ob.plant", systemImage: "leaf.fill", wide: true) {
                    // Plus is offered once, after the seed is planted, and only where it is on sale.
                    if UnrotPlusStore.selling && !UnrotPlusStore.shared.active { plusOffer = true } else { store.finishOnboarding(answers) }
                }
            case .name, .reason:
                UGoldButton(title: "u.continue", wide: true) { typing = false; go(1) }
                Button("u.skip") { typing = false; go(1) }.font(.subheadline).foregroundStyle(UPalette.dim)
            case .setup:
                UGoldButton(title: "u.continue", wide: true) { go(1) }
                Button("u.ob.later") { go(1) }.font(.subheadline).foregroundStyle(UPalette.dim)
            default:
                // The person answers in their own voice where the page has made a point.
                UGoldButton(title: voice, wide: true) { go(1) }
                    .disabled(!canContinue).opacity(canContinue ? 1 : 0.45)
            }
        }
        .padding(.horizontal, 22)
        .padding(.bottom, 16)
        .padding(.top, 8)
    }

    private var voice: LocalizedStringKey {
        switch step {
        case .picture: return "u.ob.vo.cost"
        case .tricks: return "u.ob.vo.tricks"
        case .notWillpower: return "u.ob.vo.what"
        case .glass: return "u.ob.vo.glass"
        case .wave: return "u.ob.vo.wave"
        case .lives: return "u.ob.vo.lives"
        case .expect: return "u.ob.vo.expect"
        case .day: return "u.ob.vo.day"
        default: return "u.continue"
        }
    }

    private var canContinue: Bool {
        switch step {
        case .lessOf: return !answers.lessOf.isEmpty
        default: return true
        }
    }

    private func go(_ delta: Int) {
        guard let next = Step(rawValue: step.rawValue + delta) else { return }
        step = next
    }

    private func question(_ key: LocalizedStringKey, _ sub: LocalizedStringKey? = nil) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(key).font(.uDisplay(30)).foregroundStyle(UPalette.ink)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
            if let sub {
                Text(sub).font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.bottom, 6)
    }

    private func toggle(_ list: inout [String], _ value: String) {
        if let i = list.firstIndex(of: value) { list.remove(at: i) } else { list.append(value) }
    }

    // MARK: - Screens

    @ViewBuilder private var content: some View {
        switch step {
        case .welcome: welcome
        case .name:
            question("u.ob.name.q", "u.ob.name.sub")
            TextField("u.ob.name.placeholder", text: $answers.name)
                .font(.uDisplay(24)).foregroundStyle(UPalette.ink)
                .textContentType(.givenName)
                .submitLabel(.next)
                .focused($typing)
                .onSubmit { typing = false; go(1) }
                .task { try? await Task.sleep(nanoseconds: 450_000_000); typing = true }
                .padding(16)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(0.7)) }
        case .lessOf:
            question("u.ob.less.q", "u.ob.multi")
            ForEach([("short", "play.rectangle.on.rectangle", "u.ob.less.short"), ("feeds", "list.bullet.rectangle", "u.ob.less.feeds"),
                     ("phone", "iphone", "u.ob.less.phone"), ("adult", "eye.slash", "u.ob.less.adult")], id: \.0) { item in
                UOption(title: LocalizedStringKey(item.2), systemImage: item.1,
                        selected: answers.lessOf.contains(item.0), multiple: true) { toggle(&answers.lessOf, item.0) }
            }
        case .before:
            question("u.ob.before.q", "u.ob.before.sub")
            ForEach([60, 120, 180, 240, 300, 420], id: \.self) { value in
                UOption(title: value == 420 ? "u.ob.before.more" : uKey("u.ob.before.h", value / 60),
                        selected: answers.beforeMinutes == value) { answers.beforeMinutes = value }
            }
        case .when:
            question("u.ob.when.q", "u.ob.multi")
            ForEach([("morning", "sunrise"), ("work", "briefcase"), ("evening", "sunset"), ("bed", "moon.zzz")], id: \.0) { item in
                UOption(title: uKey("u.ob.when.", item.0), systemImage: item.1,
                        selected: answers.when.contains(item.0), multiple: true) { toggle(&answers.when, item.0) }
            }
        case .feel:
            question("u.ob.feel.q", "u.ob.multi")
            ForEach([("tired", "battery.25"), ("behind", "clock.arrow.circlepath"), ("low", "cloud.drizzle"), ("empty", "circle.dashed")], id: \.0) { item in
                UOption(title: uKey("u.ob.feel.", item.0), systemImage: item.1,
                        selected: answers.feel.contains(item.0), multiple: true) { toggle(&answers.feel, item.0) }
            }
        case .picture: picture
        case .cost: UnrotCostScene(inBed: answers.when.contains("bed"), adult: answers.lessOf.contains("adult"))
        case .tricks: tricks
        case .notWillpower: UnrotNotWillpowerScene()
        case .glass: UnrotGlassOverFeedScene()
        case .helps: UnrotHelpsScene()
        case .wave: wave
        case .lives: UnrotLivesScene()
        case .expect: UnrotExpectScene()
        case .day: UnrotDayScene()
        case .instead:
            question("u.ob.instead.q \(UnrotFormat.short(minutes: answers.beforeMinutes))", "u.ob.instead.sub")
            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                ForEach(UnrotInsteadSheet.ideas, id: \.0) { idea in
                    UOption(title: idea.2, systemImage: idea.1, selected: answers.instead.contains(idea.0), multiple: true) {
                        toggle(&answers.instead, idea.0)
                    }
                }
            }
        case .reason:
            question("u.ob.reason.q", "u.ob.reason.sub")
            TextField("u.ob.reason.placeholder", text: $answers.reason, axis: .vertical)
                .lineLimit(3...6)
                .font(.uDisplay(22)).foregroundStyle(UPalette.ink)
                .focused($typing)
                .padding(16)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(0.7)) }
        case .setup: setup
        case .pledge: pledge
        case .plant: plant
        }
    }

    private var welcome: some View {
        VStack(spacing: 18) {
            Image("glass_seed").resizable().scaledToFit().frame(maxWidth: 280)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 140))
                .accessibilityHidden(true)
                .padding(.top, 30)
            Text(verbatim: "Unrot").font(.uDisplay(44, weight: .bold)).foregroundStyle(UPalette.ink)
            Text("u.ob.welcome").font(.uDisplay(22)).foregroundStyle(UPalette.ink).multilineTextAlignment(.center)
            Text("u.ob.welcomeSub").font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
    }

    private var picture: some View {
        let yearDays = answers.beforeMinutes * 365 / 1440
        let years = Double(answers.beforeMinutes) * 365 * 50 / 1440 / 365
        let yearsText = years.formatted(.number.precision(.fractionLength(1)))
        return VStack(alignment: .leading, spacing: 14) {
            question("u.ob.picture.q")
            UCard(highlight: UPalette.gold.opacity(0.5)) {
                Text(verbatim: "\(yearDays)").font(.uDisplay(64, weight: .bold)).foregroundStyle(UPalette.goldLight)
                Text("u.ob.picture.days \(UnrotFormat.short(minutes: answers.beforeMinutes))")
                    .font(.subheadline).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            }
            UCard {
                Text("u.ob.picture.years \(yearsText)")
                    .font(.subheadline).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            }
            if !answers.when.isEmpty {
                Text("u.ob.picture.when").font(.footnote).foregroundStyle(UPalette.dim)
            }
            Text("u.ob.picture.note").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    private var tricks: some View {
        VStack(alignment: .leading, spacing: 12) {
            question("u.ob.tricks.q", "u.ob.tricks.sub")
            UnrotEndlessFeed()
            Text("u.ob.tricks.tap").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
            ForEach(1...4, id: \.self) { i in UnrotTrickCard(index: i) }
            Text("u.ob.tricks.foot").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    private var wave: some View {
        VStack(alignment: .leading, spacing: 14) {
            question("u.ob.wave.q", "u.ob.wave.sub")
            UnrotWaveRide()
            Text("u.ob.wave.source").font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    private var setup: some View {
        VStack(alignment: .leading, spacing: 12) {
            question("u.ob.setup.q", "u.ob.setup.sub4")
            setupRow(n: 1, title: "u.ob.setup.screenTime", detail: "u.ob.setup.screenTimeDetail",
                     done: protection.screenTimeConfigured) {
                Task { await protection.enablePersonalScreenTime() }
            }
            setupRow(n: 2, title: "u.ob.setup.apps", detail: "u.ob.setup.appsDetail", done: ruleSaved, action: onChooseApps)
            setupRow(n: 3, title: "u.ob.setup.safari", detail: "u.ob.setup.safariDetail",
                     done: protection.safariConfigured) {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            setupRow(n: 4, title: "u.ob.setup.lock", detail: "u.ob.setup.lockDetail", done: locked, action: onLock)
            Text("u.ob.setup.note").font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    private func setupRow(n: Int, title: LocalizedStringKey, detail: LocalizedStringKey, done: Bool,
                          action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Group {
                    if done { Image(systemName: "checkmark").font(.footnote.weight(.heavy)) }
                    else { Text(verbatim: "\(n)").font(.footnote.weight(.bold)) }
                }
                .foregroundStyle(done ? Color(red: 0.06, green: 0.13, blue: 0.06) : UPalette.goldLight)
                .frame(width: 30, height: 30)
                .background(done ? UPalette.leaf : .clear, in: Circle())
                .overlay { Circle().strokeBorder(done ? UPalette.leaf : UPalette.gold, lineWidth: 2) }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    Text(detail).font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                }
                Spacer()
                if !done {
                    Text("u.ob.setup.go").font(.caption.weight(.bold)).foregroundStyle(UPalette.goldLight)
                        .padding(.horizontal, 12).frame(minHeight: 30)
                        .background(UPalette.gold.opacity(0.18), in: Capsule())
                }
            }
            .padding(14)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
        .disabled(done)
    }

    private var pledge: some View {
        VStack(alignment: .leading, spacing: 14) {
            question("u.ob.pledge.q", "u.ob.pledge.sub")
            UCard(highlight: UPalette.gold.opacity(0.5)) {
                ForEach(["u.ob.pledge.1", "u.ob.pledge.2", "u.ob.pledge.3"], id: \.self) { key in
                    Label(LocalizedStringKey(key), systemImage: "leaf")
                        .font(.body).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
                }
                if !answers.reason.isEmpty {
                    Text(verbatim: "“\(answers.reason)”").font(.uDisplay(.body)).foregroundStyle(UPalette.goldLight)
                        .padding(.top, 4)
                }
            }
        }
    }

    private var plant: some View {
        VStack(spacing: 16) {
            Image("glass_sprout").resizable().scaledToFit().frame(maxWidth: 300)
                .mask(RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 150))
                .accessibilityHidden(true)
                .padding(.top, 30)
            (answers.name.isEmpty ? Text("u.ob.plant.title") : Text("u.ob.plant.titleNamed \(answers.name)"))
                .font(.uDisplay(32)).foregroundStyle(UPalette.ink).multilineTextAlignment(.center)
            Text("u.ob.plant.sub").font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
    }
}

/// Hold to commit: a ring fills while the finger stays down (VoiceOver: a plain button).
private struct HoldButton: View {
    @Binding var done: Bool
    let onDone: () -> Void
    @State private var pressing = false
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    var body: some View {
        ZStack {
            Capsule().fill(UPalette.toolFill)
            GeometryReader { geo in
                Capsule().fill(UPalette.goldFill)
                    .frame(width: pressing || done ? geo.size.width : 0)
                    .animation(pressing ? .linear(duration: 1.6) : .easeOut(duration: 0.2), value: pressing)
            }
            .clipShape(Capsule())
            Text(done ? "u.ob.pledge.done" : "u.ob.pledge.hold")
                .font(.headline.weight(.heavy))
                .foregroundStyle(pressing || done ? UPalette.onGold : UPalette.ink)
        }
        .frame(height: 56)
        .contentShape(Capsule())
        .onLongPressGesture(minimumDuration: 1.6, maximumDistance: 40) {
            done = true
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            onDone()
        } onPressingChanged: { pressing = $0 }
        .accessibilityElement()
        .accessibilityLabel(Text("u.ob.pledge.hold"))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { done = true; onDone() }
    }
}

/// An urge rises, peaks and falls.
private struct WaveShape: Shape {
    func path(in rect: CGRect) -> Path {
        var p = Path()
        p.move(to: UnrotWaveRide.point(0, in: rect))
        for i in 1...60 { p.addLine(to: UnrotWaveRide.point(Double(i) / 60, in: rect)) }
        return p
    }
}

// MARK: - Hands-on scenes of the first run

private func sceneHead(_ eyebrow: LocalizedStringKey, _ title: LocalizedStringKey, _ sub: LocalizedStringKey? = nil) -> some View {
    VStack(alignment: .leading, spacing: 8) {
        Text(eyebrow).font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase).foregroundStyle(UPalette.goldLight)
        Text(title).font(.uDisplay(30)).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            .accessibilityAddTraits(.isHeader)
        if let sub { Text(sub).font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true) }
    }
    .padding(.bottom, 6)
}

/// Ride the wave by holding: a light travels up the urge, over its peak and down. Letting go
/// early sends it back, as in the app's Breathe. VoiceOver gets one plain action.
struct UnrotWaveRide: View {
    @State private var progress: Double = 0
    @State private var holding = false
    @State private var passed = false
    @State private var letGo = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let seconds = 6.0
    private let tick = Timer.publish(every: 1.0 / 30, on: .main, in: .common).autoconnect()

    static func point(_ t: Double, in r: CGRect) -> CGPoint {
        // A skewed bell: fast rise, slower fall.
        let x = r.minX + r.width * t
        let h = pow(sin(.pi * pow(t, 0.72)), 2)
        return CGPoint(x: x, y: r.maxY - 8 - (r.height - 20) * h)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            GeometryReader { geo in
                let r = CGRect(origin: .zero, size: geo.size)
                ZStack(alignment: .topLeading) {
                    WaveShape().stroke(Color.white.opacity(0.14), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    WaveShape().trim(from: 0, to: progress).stroke(UPalette.gold, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    let at = Self.point(progress, in: r)
                    Circle().fill(UPalette.goldLight).frame(width: 18, height: 18)
                        .shadow(color: UPalette.gold.opacity(0.8), radius: holding ? 14 : 6)
                        .position(at)
                }
            }
            .frame(height: 150)
            .accessibilityHidden(true)
            Text(passed ? "u.ob.wave.passed" : (letGo ? "u.ob.wave.again" : "u.ob.wave.hold"))
                .font(.headline).foregroundStyle(passed ? UPalette.goldLight : UPalette.ink)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, minHeight: 84)
                .padding(.horizontal, 14)
                .background(holding ? UPalette.gold.opacity(0.16) : UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(holding ? 0.7 : 0.3)) }
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 0)
                    .onChanged { _ in if !passed && !holding { holding = true; letGo = false } }
                    .onEnded { _ in if !passed { holding = false; letGo = progress > 0.04 } })
                .accessibilityAddTraits(.isButton)
                .accessibilityAction { progress = 1; passed = true }
        }
        .onReceive(tick) { _ in
            guard !passed else { return }
            if holding {
                progress = min(1, progress + 1 / (30 * (reduceMotion ? 2 : seconds)))
                if progress >= 1 {
                    passed = true; holding = false
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                }
            } else if progress > 0 {
                progress = max(0, progress - 1 / 20)
            }
        }
    }
}

/// The first trick, in the hand: a feed with no last post.
struct UnrotEndlessFeed: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(1...3000, id: \.self) { n in
                        HStack(spacing: 10) {
                            Circle().fill(Color.white.opacity(0.14)).frame(width: 30, height: 30)
                            VStack(alignment: .leading, spacing: 5) {
                                Text("u.ob.feed.post \(n)").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.ink)
                                Capsule().fill(Color.white.opacity(0.12)).frame(width: CGFloat(70 + (n * 37) % 90), height: 6)
                            }
                            Spacer(minLength: 0)
                        }
                        .padding(10)
                        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
                .padding(10)
            }
            .frame(height: 170)
            .background(Color(red: 0.05, green: 0.05, blue: 0.06), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            Text("u.ob.feed.try").font(.footnote).foregroundStyle(UPalette.dim)
        }
    }
}

/// One trick; a tap turns it over to Unrot's answer.
struct UnrotTrickCard: View {
    let index: Int
    @State private var answered = false

    var body: some View {
        Button { withAnimation(.easeInOut(duration: 0.25)) { answered = true } } label: {
            HStack(alignment: .top, spacing: 12) {
                Text(verbatim: "\(index)").font(.uDisplay(20, weight: .bold)).foregroundStyle(answered ? UPalette.onGold : UPalette.goldLight)
                    .frame(width: 34, height: 34)
                    .background { if answered { Circle().fill(UPalette.goldFill) } else { Circle().strokeBorder(UPalette.gold.opacity(0.6), lineWidth: 1.5) } }
                VStack(alignment: .leading, spacing: 4) {
                    Text(uKey("u.ob.trick", index)).font(.headline).foregroundStyle(UPalette.ink)
                    Text(uKey("u.ob.trick", "\(index).body")).font(.footnote).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                    if answered {
                        Text(uKey("u.ob.trick", "\(index).answer")).font(.footnote.weight(.semibold))
                            .foregroundStyle(UPalette.goldLight).fixedSize(horizontal: false, vertical: true)
                            .transition(.opacity)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(answered ? UPalette.gold.opacity(0.45) : UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
    }
}

/// What it costs, each line with its source. Only what the person's own answers touch is tagged.
struct UnrotCostScene: View {
    let inBed: Bool
    let adult: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            sceneHead("u.ob.cost.eyebrow", "u.ob.cost.title")
            card("obj_target", "u.ob.cost.focus", nil, "u.ob.cost.focusBody", "u.ob.cost.focusSrc")
            card("obj_moon", "u.ob.cost.sleep", inBed ? "u.ob.cost.sleepYou" : nil, "u.ob.cost.sleepBody", "u.ob.cost.sleepSrc")
            card("obj_heart", "u.ob.cost.mood", nil, "u.ob.cost.moodBody", "u.ob.cost.moodSrc")
            if adult { card("obj_shield", "u.ob.cost.adult", "u.ob.cost.adultYou", "u.ob.cost.adultBody", nil) }
        }
    }

    private func card(_ art: String, _ title: LocalizedStringKey, _ tag: LocalizedStringKey?, _ body: LocalizedStringKey,
                      _ source: LocalizedStringKey?) -> some View {
        UCard(padding: 14) {
            HStack(alignment: .top, spacing: 12) {
                Image(art).resizable().scaledToFit().frame(width: 40, height: 40).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text(title).font(.headline).foregroundStyle(UPalette.ink)
                    if let tag { Text(tag).font(.caption.weight(.semibold)).foregroundStyle(UPalette.goldLight) }
                    Text(body).font(.footnote).foregroundStyle(UPalette.ink.opacity(0.85)).fixedSize(horizontal: false, vertical: true)
                    if let source { Text(source).font(.caption2).foregroundStyle(UPalette.dim) }
                }
            }
        }
    }
}

/// Two sentences, one at a time, then two quieter ones.
struct UnrotNotWillpowerScene: View {
    @State private var shown = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("u.ob.nw.1").font(.uDisplay(38)).foregroundStyle(UPalette.ink.opacity(0.55)).opacity(shown > 0 ? 1 : 0)
            Text("u.ob.nw.2").font(.uDisplay(38)).foregroundStyle(UPalette.goldLight).opacity(shown > 1 ? 1 : 0)
            Text("u.ob.nw.3").font(.body).foregroundStyle(UPalette.dim).opacity(shown > 2 ? 1 : 0).padding(.top, 10)
            Text("u.ob.nw.4").font(.uDisplay(22)).foregroundStyle(UPalette.ink).opacity(shown > 3 ? 1 : 0)
        }
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 70)
        .task {
            if reduceMotion { shown = 4; return }
            for i in 1...4 {
                try? await Task.sleep(nanoseconds: i == 1 ? 350_000_000 : 1_150_000_000)
                withAnimation(.easeOut(duration: 0.7)) { shown = i }
            }
        }
    }
}

/// The idea of the whole app, done by hand: a feed that never stops, until the glass is over it.
struct UnrotGlassOverFeedScene: View {
    @State private var covered = false
    @State private var lid: CGFloat = 1
    @State private var frozen: Double? = nil
    @State private var blink = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func cover(at phase: Double) {
        guard !covered else { return }
        covered = true; frozen = phase
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        if reduceMotion { lid = 0 } else { withAnimation(.spring(response: 0.8, dampingFraction: 0.6)) { lid = 0 } }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            sceneHead("u.ob.gl.eyebrow", covered ? "u.ob.gl.doneTitle" : "u.ob.gl.title", covered ? "u.ob.gl.doneBody" : "u.ob.gl.body")
            TimelineView(.animation(paused: covered || reduceMotion)) { context in
                let phase = frozen ?? context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 5.2) / 5.2
                ZStack(alignment: .bottom) {
                    feed(phase)
                        .frame(width: 124, height: 160)
                        .background(Color(red: 0.05, green: 0.05, blue: 0.06))
                        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                        .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
                        .opacity(1 - 0.55 * Double(1 - lid))
                        .padding(.bottom, 62)
                    Image("glass_dome").resizable().scaledToFit().frame(width: 400, height: 400)
                        .offset(y: 84 - 190 * lid)
                    if !covered {
                        Text("u.ob.gl.pull").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                            .opacity(blink ? 1 : 0.45)
                    }
                }
                .frame(maxWidth: .infinity).frame(height: 430)
                .contentShape(Rectangle())
                .onTapGesture { cover(at: phase) }
                .gesture(DragGesture(minimumDistance: 5).onChanged { if $0.translation.height > 5 { cover(at: phase) } })
                .accessibilityElement()
                .accessibilityLabel(Text("u.ob.gl.pull"))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction { cover(at: phase) }
            }
        }
        .onAppear { if !reduceMotion { withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) { blink = true } } }
    }

    private func feed(_ phase: Double) -> some View {
        VStack(spacing: 7) {
            ForEach(0..<9, id: \.self) { n in
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .fill(Color(hue: Double((n * 47) % 100) / 100, saturation: 0.35, brightness: 0.5))
                    .frame(height: 72)
                    .overlay(alignment: .bottomLeading) { Capsule().fill(.white.opacity(0.5)).frame(width: 50, height: 5).padding(8) }
            }
        }
        .padding(.horizontal, 8)
        .offset(y: 250 - CGFloat(phase) * 474)
    }
}

/// What Unrot really does on iPhone, four plain cards.
struct UnrotHelpsScene: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            sceneHead("u.ob.ch.helps", "u.ob.helps.title", "u.ob.helps.body")
            ForEach([("obj_hourglass", "rule"), ("obj_target", "focus"), ("obj_shield", "adult"), ("obj_sprout", "glass")], id: \.1) { item in
                UCard(padding: 14) {
                    HStack(alignment: .top, spacing: 12) {
                        Image(item.0).resizable().scaledToFit().frame(width: 40, height: 40).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(uKey("u.ob.helps.", item.1)).font(.headline).foregroundStyle(UPalette.ink)
                            Text(uKey("u.ob.helps.", item.1 + ".body")).font(.footnote).foregroundStyle(UPalette.dim)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                }
            }
        }
    }
}

/// The rules of the glass, before they ever happen.
struct UnrotLivesScene: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            sceneHead("u.ob.lives.eyebrow", "u.ob.lives.title", "u.ob.lives.body")
            ForEach([("glass_sprout", "grows"), ("glass_gold", "cracks"), ("glass_broken", "breaks")], id: \.1) { item in
                UCard(padding: 12) {
                    HStack(spacing: 12) {
                        Image(item.0).resizable().scaledToFill().frame(width: 96, height: 96)
                            .frame(width: 72, height: 72).clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(uKey("u.ob.lives.", item.1)).font(.headline).foregroundStyle(UPalette.goldLight)
                            Text(uKey("u.ob.lives.", item.1 + ".body")).font(.footnote).foregroundStyle(UPalette.ink.opacity(0.85))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                }
            }
        }
    }
}

/// The first weeks, as a line with four stops. Nothing is promised.
struct UnrotExpectScene: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            sceneHead("u.ob.expect.eyebrow", "u.ob.expect.title", "u.ob.expect.body")
            ForEach(1...4, id: \.self) { i in
                HStack(alignment: .top, spacing: 14) {
                    VStack(spacing: 0) {
                        Circle().fill(i == 1 ? UPalette.gold : Color.clear).frame(width: 14, height: 14)
                            .overlay { Circle().strokeBorder(UPalette.gold, lineWidth: 2) }
                        if i < 4 { Rectangle().fill(UPalette.gold.opacity(0.3)).frame(width: 2).frame(maxHeight: .infinity) }
                    }
                    .padding(.top, 3)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(uKey("u.ob.expect.", i)).font(.headline).foregroundStyle(UPalette.goldLight)
                        Text(uKey("u.ob.expect.", "\(i).body")).font(.subheadline).foregroundStyle(UPalette.ink.opacity(0.85))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.bottom, 20)
                }
                .accessibilityElement(children: .combine)
            }
            .padding(.top, 6)
        }
    }
}

/// Four small moments of a day; each opens on a tap.
struct UnrotDayScene: View {
    @State private var open: Set<Int> = [1]
    private let art = ["obj_sun", "obj_pause", "obj_lifebuoy", "obj_moon"]

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            sceneHead("u.ob.day.eyebrow", "u.ob.day.title", "u.ob.day.body")
            ForEach(1...4, id: \.self) { i in
                Button { withAnimation(.easeInOut(duration: 0.25)) { _ = open.insert(i) } } label: {
                    HStack(alignment: .top, spacing: 12) {
                        Image(art[i - 1]).resizable().scaledToFit().frame(width: 40, height: 40).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 3) {
                            Text(uKey("u.ob.day.", "\(i).when")).font(.caption2.weight(.bold)).tracking(1).textCase(.uppercase)
                                .foregroundStyle(UPalette.dim)
                            Text(uKey("u.ob.day.", "\(i).do")).font(.headline).foregroundStyle(UPalette.ink)
                            if open.contains(i) {
                                Text(uKey("u.ob.day.", "\(i).how")).font(.footnote).foregroundStyle(UPalette.goldLight)
                                    .fixedSize(horizontal: false, vertical: true).transition(.opacity)
                            }
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                    .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(open.contains(i) ? UPalette.gold.opacity(0.4) : UPalette.cardLine) }
                }
                .buttonStyle(UPressStyle())
            }
        }
    }
}

/// The first screen a new person sees, the same act as on Android: only the earth and a glowing
/// seed. They pull the seed down, the glass comes down over it, a sprout comes up, and one line
/// says what the whole app is. Then the questions start.
struct UnrotPlantOpening: View {
    let onDone: () -> Void

    @State private var planted = false
    @State private var drop: CGFloat = 0      // 0 = the seed waits above the earth, 1 = it is in the soil
    @State private var lid: CGFloat = 1       // 1 = the glass is away above, 0 = it has closed
    @State private var sprout: CGFloat = 0
    @State private var grown = false
    @State private var bob = false
    @State private var hand = false
    @State private var footShown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func plant() {
        guard !planted else { return }
        planted = true
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        if reduceMotion {
            drop = 1; lid = 0; sprout = 1; grown = true
            return
        }
        withAnimation(.easeInOut(duration: 0.65)) { drop = 1 }
        // The glass comes down and settles over the seed, then the sprout shows.
        withAnimation(.spring(response: 0.9, dampingFraction: 0.62).delay(0.9)) { lid = 0 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.1) {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            withAnimation(.easeInOut(duration: 1.2)) { sprout = 1 }
            withAnimation(.easeInOut(duration: 0.6)) { grown = true }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 8) {
                Text(grown ? "u.op.grownTitle" : "u.op.title").font(.uDisplay(31)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
                Text(grown ? "u.op.grownBody" : "u.op.sub").font(.system(size: 15.5)).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, minHeight: 104, alignment: .top)
            .id(grown).transition(.opacity)
            // The painting is wider than the text column on a small iPhone; it must not widen the page.
            Color.clear.overlay { jar }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
                .onTapGesture { plant() }
                .gesture(DragGesture(minimumDistance: 6).onChanged { if $0.translation.height > 6 { plant() } })
                .accessibilityElement()
                .accessibilityLabel(Text("u.op.plant"))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction { plant() }
            ZStack {
                // Before the seed is in, the foot of the page says what is ahead, so it is never empty.
                if !planted {
                    Text("u.op.foot").font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                        .opacity(footShown ? 1 : 0)
                }
                if grown { UGoldButton(title: "u.op.go", wide: true, action: onDone).transition(.opacity) }
            }
            .frame(height: 58)
        }
        .padding(.horizontal, 24).padding(.top, 40).padding(.bottom, 16)
        .frame(maxWidth: 560)
        .frame(maxWidth: .infinity)
        .background {
            RadialGradient(colors: [UPalette.gold.opacity(planted ? 0.20 : 0.10), .clear], center: .center, startRadius: 0, endRadius: 340)
                .ignoresSafeArea()
        }
        .onAppear {
            withAnimation(.easeIn(duration: 0.6).delay(1.5)) { footShown = true }
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.4).repeatForever(autoreverses: true)) { bob = true }
            withAnimation(.easeInOut(duration: 1.5).repeatForever(autoreverses: false).delay(0.8)) { hand = true }
        }
    }

    /// The jar in two pieces: the base with bare soil, and the glass that arrives from above.
    private var jar: some View {
        let side: CGFloat = 380
        let edge = RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: side * 0.5)
        return ZStack(alignment: .top) {
            // Only the earth and its stand: everything above the soil is cut away.
            Image("glass_base").resizable().scaledToFit()
                .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .clear, location: 0.53),
                                             .init(color: .black, location: 0.62), .init(color: .black, location: 1)],
                                     startPoint: .top, endPoint: .bottom))
                .mask(edge)
            // The seed: a small light that falls a short way into the soil.
            ZStack {
                Circle().fill(RadialGradient(colors: [Color(red: 0.973, green: 0.910, blue: 0.753).opacity(0.55), .clear],
                                             center: .center, startRadius: 0, endRadius: 46)).frame(width: 92, height: 92)
                Ellipse().fill(LinearGradient(colors: [Color(red: 0.973, green: 0.910, blue: 0.753), Color(red: 0.773, green: 0.604, blue: 0.310)],
                                              startPoint: .top, endPoint: .bottom)).frame(width: 20, height: 30)
            }
            .scaleEffect(1 - 0.55 * drop)
            .offset(y: side * 0.30 + side * 0.21 * drop + (planted ? 0 : (bob ? 6 : 0)))
            .opacity(Double(1 - drop) * Double(min(1, max(0, (lid - 0.5) * 2))))
            Image("glass_dome").resizable().scaledToFit()
                .offset(y: -side * 0.5 * lid)
                .opacity(Double(min(1, max(0, (1 - lid) * 2.4)) * (1 - sprout)))
            Image("glass_seed").resizable().scaledToFit().mask(edge).opacity(Double(sprout))
            // One hint only, for the one movement that is not a button: the finger pulls the seed down.
            if !planted && !reduceMotion {
                Image("obj_point").resizable().scaledToFit().frame(width: 54, height: 54)
                    .shadow(color: .black.opacity(0.5), radius: 4, y: 4)
                    .offset(x: 30, y: side * 0.36 + (hand ? 78 : 0))
                    .opacity(hand ? 0 : 0.95)
                    .accessibilityHidden(true)
            }
        }
        .frame(width: side, height: side)
        .offset(y: bob ? -4 : 0)
    }
}
