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

    /// Setup v2: the seed, the promise (adult content first), four demos, then the four chapters.
    /// The door to adult content opens the plan; the end plants the first tree.
    enum Step: Int, CaseIterable {
        case welcome, promise, demo, name, lessOf, before, when, feel, picture, cost, tricks, notWillpower, glass, helps, wave, lives, expect, day, instead, setup, reason, pledge, plant
        var chapter: LocalizedStringKey? {
            switch self {
            case .welcome, .promise: return nil
            case .demo: return "u.ob.ch.see"
            case .name, .lessOf, .before, .when, .feel: return "u.ob.ch.you"
            case .picture, .cost, .tricks, .notWillpower: return "u.ob.ch.why"
            case .glass, .helps, .wave, .lives, .expect, .day, .instead: return "u.ob.ch.helps"
            default: return "u.ob.ch.plan"
            }
        }
    }

    @State private var step: Step = Self.debugStep ?? .welcome
    @State private var answers = Self.debugStep == nil ? UnrotStore.Answers(beforeMinutes: 180)
        : UnrotStore.Answers(name: "Sam", lessOf: ["adult", "feeds", "short"], beforeMinutes: 225, when: ["evening", "bed"],
                             feel: ["tired", "behind"], reason: "I want my evenings back for reading and sleep.", instead: ["read", "sleep", "outside"])
    @State private var held = false
    @State private var plusOffer = Self.debugPlus
    @State private var demoPage = Self.debugDemoPage
    @State private var firstSeed = "oak"
    /// The DNS filter's own consent, the same words and path as Protect's.
    @State private var confirmDNS = false

    /// Screenshots of the setup: `-unrot-ob-step N` opens it at step N, `-unrot-ob-demo N` on demo page N (0 to 3),
    /// `-unrot-ob-plus` on the Plus offer. Debug builds only.
    private static var debugStep: Step? {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: "-unrot-ob-step"), args.indices.contains(i + 1), let n = Int(args[i + 1]) { return Step(rawValue: n) }
        #endif
        return nil
    }
    private static var debugDemoPage: Int {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: "-unrot-ob-demo"), args.indices.contains(i + 1), let n = Int(args[i + 1]) {
            return max(0, min(UnrotSeeItWork.pages - 1, n))
        }
        #endif
        return 0
    }
    private static var debugPlus: Bool {
        #if DEBUG
        return ProcessInfo.processInfo.arguments.contains("-unrot-ob-plus")
        #else
        return false
        #endif
    }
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
                if step == .demo {
                    // Four short demos in one step: swipe between them, or go on with the button.
                    UnrotSeeItWork(page: $demoPage)
                } else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 16) { content }
                            .padding(.horizontal, 22)
                            .padding(.top, 18)
                            .frame(maxWidth: 560)
                            .frame(maxWidth: .infinity)
                    }
                    .scrollIndicators(.hidden)
                    .scrollDismissesKeyboard(.interactively)
                }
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
            Button { back() } label: {
                Image(systemName: "chevron.backward").font(.headline).foregroundStyle(UPalette.ink)
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(Text("u.back"))
            VStack(alignment: .leading, spacing: 6) {
                Group {
                    if let chapter = step.chapter { Text(chapter) } else { Text(verbatim: " ") }
                }
                .font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase)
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
            case .pledge:
                HoldButton(done: $held) { go(1) }
            case .promise:
                UGoldButton(title: "u.ob.promise.go", wide: true) { go(1) }
            case .demo:
                UGoldButton(title: uKey("u.ob.demo.yes", demoPage + 1), wide: true) {
                    if demoPage < UnrotSeeItWork.pages - 1 { demoPage += 1 } else { go(1) }
                }
            case .plant:
                UGoldButton(title: "u.ob.plant", wide: true) {
                    // The first tree's kind is saved before the first day starts counting.
                    store.chooseFirstSeed(firstSeed)
                    // Plus is offered once, after the seed is planted, and only where it is on sale.
                    if UnrotPlusStore.selling && !UnrotPlusStore.shared.active { plusOffer = true } else { store.finishOnboarding(answers) }
                }
                Text("u.ob.first.fine").font(.caption).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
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

    /// Back goes through the demo pages first, then to the step before.
    private func back() {
        if step == .demo && demoPage > 0 { demoPage -= 1 } else { go(-1) }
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

    /// A half-width choice: the same look as UOption, with room for a whole word on a small iPhone.
    private func insteadTile(_ title: LocalizedStringKey, art: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(art).resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
                Text(title).font(.subheadline.weight(.bold)).lineLimit(2).minimumScaleFactor(0.85)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 2)
                Image(systemName: selected ? "checkmark.square.fill" : "square")
                    .foregroundStyle(selected ? UPalette.gold : UPalette.dim)
            }
            .foregroundStyle(selected ? UPalette.goldLight : UPalette.ink)
            .padding(.horizontal, 12)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 60)
            .background(selected ? UPalette.gold.opacity(0.12) : UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(selected ? UPalette.gold : UPalette.cardLine, lineWidth: 1)
            }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func toggle(_ list: inout [String], _ value: String) {
        if let i = list.firstIndex(of: value) { list.remove(at: i) } else { list.append(value) }
    }

    // MARK: - Screens

    @ViewBuilder private var content: some View {
        switch step {
        case .welcome: EmptyView()
        case .promise: promise
        case .demo: EmptyView()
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
        case .lessOf: bringsYou
        case .before:
            question("u.ob.before.q", "u.ob.before.sub")
            ForEach([60, 120, 180, 240, 300, 420], id: \.self) { value in
                UOption(title: value == 420 ? "u.ob.before.more" : uKey("u.ob.before.h", value / 60),
                        selected: answers.beforeMinutes == value) { answers.beforeMinutes = value }
            }
        case .when:
            question("u.ob.when.q", "u.ob.multi")
            ForEach([("morning", "obj_sun"), ("work", "obj_pencil"), ("evening", "obj_hourglass"), ("bed", "obj_moon")], id: \.0) { item in
                UOption(title: uKey("u.ob.when.", item.0), art: item.1,
                        selected: answers.when.contains(item.0), multiple: true) { toggle(&answers.when, item.0) }
            }
        case .feel:
            question("u.ob.feel.q", "u.ob.multi")
            ForEach([("tired", "obj_moon"), ("behind", "obj_hourglass"), ("low", "obj_wave"), ("empty", "obj_eye")], id: \.0) { item in
                UOption(title: uKey("u.ob.feel.", item.0), art: item.1,
                        selected: answers.feel.contains(item.0), multiple: true) { toggle(&answers.feel, item.0) }
            }
        case .picture: picture
        case .cost: UnrotCostScene(inBed: answers.when.contains("bed") || answers.lessOf.contains("night"), adult: answers.lessOf.contains("adult"))
        case .tricks: tricks
        case .notWillpower: UnrotNotWillpowerScene()
        case .glass: UnrotGlassOverFeedScene()
        case .helps: UnrotHelpsScene()
        case .wave: wave
        case .lives: UnrotTreeADayScene()
        case .expect: UnrotExpectScene()
        case .day: UnrotDayScene()
        case .instead:
            question("u.ob.instead.q \(UnrotFormat.short(minutes: answers.beforeMinutes))", "u.ob.instead.sub")
            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                ForEach(UnrotInsteadSheet.ideas, id: \.0) { idea in
                    insteadTile(idea.2, art: idea.1, selected: answers.instead.contains(idea.0)) {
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

    /// The same promise as the website: adult content first, then time, and a tree for every clean day.
    private var promise: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                Text(verbatim: "Unlure").font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
                (Text("u.ob.promise.title1").foregroundColor(UPalette.ink) + Text(verbatim: "\n")
                    + Text("u.ob.promise.title2").foregroundColor(UPalette.goldLight))
                    .font(.uDisplay(32)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text("u.ob.promise.sub").font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            }
            .padding(.bottom, 6)
            ForEach([("obj_shield", "adult"), ("obj_hourglass", "time"), ("tree_oak", "tree")], id: \.1) { item in
                UCard(padding: 14) {
                    HStack(alignment: .top, spacing: 12) {
                        Image(item.0).resizable().scaledToFit().frame(width: 46, height: 46).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(uKey("u.ob.promise.", item.1)).font(.headline).foregroundStyle(UPalette.ink)
                            Text(uKey("u.ob.promise.", item.1 + ".body")).font(.footnote).foregroundStyle(UPalette.dim)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    /// Why they came, adult content first. The keys feed the screens after it ("adult" tags the
    /// cost card, "night" the sleep card); "feeds" also keeps the old "short" key with it.
    private var bringsYou: some View {
        VStack(alignment: .leading, spacing: 10) {
            question("u.ob.brings.q", "u.ob.brings.sub")
            ForEach([("adult", "obj_eye"), ("feeds", "obj_mobile"), ("phone", "obj_hourglass"), ("night", "obj_moon")], id: \.0) { item in
                let on = answers.lessOf.contains(item.0)
                Button {
                    toggle(&answers.lessOf, item.0)
                    if item.0 == "feeds" {
                        answers.lessOf.removeAll { $0 == "short" }
                        if answers.lessOf.contains("feeds") { answers.lessOf.append("short") }
                    }
                } label: {
                    HStack(spacing: 12) {
                        Image(item.1).resizable().scaledToFit().frame(width: 40, height: 40).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(uKey("u.ob.brings.", item.0)).font(.body.weight(.bold))
                                .foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                            Text(uKey("u.ob.brings.", item.0 + ".body")).font(.footnote).foregroundStyle(UPalette.dim)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        Image(systemName: on ? "checkmark.square.fill" : "square")
                            .foregroundStyle(on ? UPalette.gold : UPalette.dim)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .frame(maxWidth: .infinity, minHeight: 64)
                    .background(on ? UPalette.gold.opacity(0.12) : UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                    .overlay {
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .strokeBorder(on ? UPalette.gold : UPalette.cardLine, lineWidth: 1)
                    }
                }
                .buttonStyle(UPressStyle())
                .accessibilityAddTraits(on ? .isSelected : [])
            }
            Text("u.ob.brings.private").font(.caption).foregroundStyle(UPalette.dim)
                .fixedSize(horizontal: false, vertical: true).padding(.top, 4)
        }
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

    /// The plan opens with the door to adult content: its three switches first, then the feed apps.
    /// The actions are the same as before, only the order changed.
    private var setup: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                (Text("u.ob.door.q1").foregroundColor(UPalette.ink) + Text("u.ob.door.q2").foregroundColor(UPalette.goldLight))
                    .font(.uDisplay(30)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text("u.ob.door.sub").font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            }
            .padding(.bottom, 6)
            setupRow(n: 1, title: "u.ob.setup.safari", detail: "u.ob.setup.safariDetail",
                     done: protection.safariConfigured) {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            // Every app, not only Safari: the DNS filter on this iPhone, after its own consent.
            setupRow(n: 2, title: "u.ob.setup.dns", detail: "u.ob.setup.dnsDetail",
                     done: protection.dns == .enabled) { confirmDNS = true }
            if let key = protection.errorKey, key.hasPrefix("dns.") {
                Text(LocalizedStringKey(key)).font(.caption).foregroundStyle(UPalette.warn)
                    .fixedSize(horizontal: false, vertical: true)
            }
            setupRow(n: 3, title: "u.ob.setup.screenTime", detail: "u.ob.setup.screenTimeDetail",
                     done: protection.screenTimeConfigured) {
                Task { await protection.enablePersonalScreenTime() }
            }
            setupRow(n: 4, title: "u.ob.setup.lock", detail: "u.ob.setup.lockDetail", done: locked, action: onLock)
            Text("u.ob.door.then").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                .fixedSize(horizontal: false, vertical: true).padding(.top, 4)
            setupRow(n: 5, title: "u.ob.setup.apps", detail: "u.ob.setup.appsDetail", done: ruleSaved, action: onChooseApps)
            Text("u.ob.setup.note").font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
        .alert("dns.consent.title", isPresented: $confirmDNS) {
            Button("dns.prepare") { Task { await protection.installDNS() } }
            Button("cancel", role: .cancel) { }
        } message: {
            Text("dns.consent.body")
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
                    pledgeLine("obj_leaf", Text(LocalizedStringKey(key)))
                }
                // Only when they said adult content brought them here; it stays on this phone.
                if answers.lessOf.contains("adult") {
                    pledgeLine("obj_shield", Text("u.ob.pledge.adult"))
                    Text("u.ob.pledge.adultPrivate").font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true).padding(.leading, 40)
                }
                if !answers.reason.isEmpty {
                    Text(verbatim: "“\(answers.reason)”").font(.uDisplay(.body)).foregroundStyle(UPalette.goldLight)
                        .padding(.top, 4)
                }
            }
        }
    }

    private func pledgeLine(_ art: String, _ text: Text) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
            text.font(.body).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// The first tree: its kind, when the person's day ends, and the evening question. The day end and
    /// the evening question are saved as they change; the kind is saved by "Plant it".
    private var plant: some View {
        VStack(spacing: 14) {
            VStack(spacing: 8) {
                Text("u.ob.first.title").font(.uDisplay(32)).foregroundStyle(UPalette.ink).multilineTextAlignment(.center)
                    .accessibilityAddTraits(.isHeader)
                Text("u.ob.first.sub").font(.subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.top, 24)
            HStack(spacing: 10) {
                ForEach(["oak", "pine", "olive"], id: \.self) { kind in
                    let on = firstSeed == kind
                    Button { firstSeed = kind; UISelectionFeedbackGenerator().selectionChanged() } label: {
                        VStack(spacing: 6) {
                            Image("tree_" + kind).resizable().scaledToFit().frame(height: 92).accessibilityHidden(true)
                            Text(uKey("u.wood.kind.", kind)).font(.subheadline.weight(.bold))
                                .foregroundStyle(on ? UPalette.goldLight : UPalette.ink)
                        }
                        .padding(.vertical, 12)
                        .frame(maxWidth: .infinity)
                        .background(on ? UPalette.gold.opacity(0.12) : UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .overlay {
                            RoundedRectangle(cornerRadius: 22, style: .continuous)
                                .strokeBorder(on ? UPalette.gold : UPalette.cardLine, lineWidth: on ? 2 : 1)
                        }
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            Text("u.ob.first.more").font(.caption).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            UCard(padding: 14) {
                HStack(spacing: 12) {
                    Image("obj_moon").resizable().scaledToFit().frame(width: 36, height: 36).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.dayEnd.setting").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                        Text("u.ob.first.endSub").font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 4)
                    Picker("u.dayEnd.setting", selection: Binding(get: { store.dayEndHour }, set: { store.setDayEndHour($0) })) {
                        ForEach(0...TreeRuns.maxDayEndHour, id: \.self) { hour in
                            Text(uKey("u.tree.end.", hour)).tag(hour)
                        }
                    }
                    .labelsHidden().tint(UPalette.goldLight)
                }
                Divider().overlay(UPalette.cardLine)
                // The evening question has no time of its own: it asks after 8 pm, so here it is on or off.
                HStack(spacing: 12) {
                    Image("obj_bell").resizable().scaledToFit().frame(width: 36, height: 36).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.evening.setting").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                        Text("u.ob.first.eveningSub").font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 4)
                    Toggle("u.evening.setting", isOn: Binding(get: { store.eveningMode > 0 }, set: { store.setEveningMode($0 ? 1 : 0) }))
                        .labelsHidden().tint(UPalette.gold)
                }
            }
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
            if adult { card("obj_shield", "u.ob.cost.adult", "u.ob.cost.adultYou", "u.ob.cost.adultBody", nil) }
            card("obj_target", "u.ob.cost.focus", nil, "u.ob.cost.focusBody", "u.ob.cost.focusSrc")
            card("obj_moon", "u.ob.cost.sleep", inBed ? "u.ob.cost.sleepYou" : nil, "u.ob.cost.sleepBody", "u.ob.cost.sleepSrc")
            card("obj_heart", "u.ob.cost.mood", nil, "u.ob.cost.moodBody", "u.ob.cost.moodSrc")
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
                    // The dome is wider than a small iPhone's column: drawn over it, so it never widens the page.
                    Color.clear.frame(height: 400)
                        .overlay { Image("glass_dome").resizable().scaledToFit().frame(width: 400, height: 400) }
                        .offset(y: 84 - 190 * lid)
                        .allowsHitTesting(false)
                    if !covered {
                        Text("u.ob.gl.pull").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                            .opacity(blink ? 1 : 0.45)
                    }
                }
                .frame(maxWidth: .infinity).frame(height: 430)
                // The raised dome reached up over the title and its line; it now waits above the
                // scene's top edge, still free to spill sideways and below.
                .mask { Rectangle().padding(.horizontal, -120).padding(.bottom, -160) }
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
            ForEach([("obj_shield", "adult"), ("obj_hourglass", "rule"), ("obj_target", "focus"), ("obj_sprout", "glass")], id: \.1) { item in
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

/// The tree a day, before it ever happens: one day from seed to planted, then its three rules.
struct UnrotTreeADayScene: View {
    private let day = [("tree_soil", 1), ("tree_sapling", 2), ("tree_lemon", 3), ("tree_lemon", 4)]
    private let rules = [("tree_dry", "dry"), ("glass_gold", "crack"), ("tree_pine", "grows")]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                Text("u.ob.ch.helps").font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase).foregroundStyle(UPalette.goldLight)
                (Text("u.ob.trees.title1").foregroundColor(UPalette.ink) + Text(verbatim: " ")
                    + Text("u.ob.trees.title2").foregroundColor(UPalette.goldLight))
                    .font(.uDisplay(30)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
            }
            .padding(.bottom, 4)
            HStack(alignment: .top, spacing: 8) {
                ForEach(day, id: \.1) { item in
                    let planted = item.1 == 4
                    VStack(spacing: 6) {
                        Image(item.0).resizable().scaledToFit().frame(height: 62)
                            .frame(maxWidth: .infinity).frame(height: 76)
                            .background(planted ? UPalette.gold.opacity(0.14) : UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay {
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .strokeBorder(planted ? UPalette.gold : UPalette.cardLine, lineWidth: planted ? 1.5 : 1)
                            }
                            .accessibilityHidden(true)
                        VStack(spacing: 0) {
                            Text(uKey("u.ob.trees.t", item.1)).font(.caption.weight(.bold))
                                .foregroundStyle(planted ? UPalette.goldLight : UPalette.ink)
                            Text(uKey("u.ob.trees.s", item.1)).font(.caption2).foregroundStyle(UPalette.dim)
                        }
                        .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.8)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(.bottom, 4)
            ForEach(rules, id: \.1) { item in
                UCard(padding: 12) {
                    HStack(spacing: 12) {
                        Image(item.0).resizable().scaledToFit().frame(width: 56, height: 56)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(uKey("u.ob.trees.", item.1)).font(.headline).foregroundStyle(UPalette.goldLight)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(uKey("u.ob.trees.", item.1 + ".body")).font(.footnote).foregroundStyle(UPalette.ink.opacity(0.85))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
    }
}

/// See it work: four short demos in a pager, the adult page first. Each is a small painted
/// picture of what happens, with three numbered steps; the step happening now is lit.
struct UnrotSeeItWork: View {
    static let pages = 4
    @Binding var page: Int
    @State private var lit = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 10) {
            TabView(selection: $page) {
                ForEach(0..<Self.pages, id: \.self) { index in
                    ScrollView {
                        demo(index)
                            .padding(.horizontal, 22).padding(.top, 18)
                            .frame(maxWidth: 560).frame(maxWidth: .infinity)
                    }
                    .scrollIndicators(.hidden)
                    .tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            HStack(spacing: 6) {
                ForEach(0..<Self.pages, id: \.self) { i in
                    Capsule().fill(i == page ? UPalette.gold : Color.white.opacity(0.18))
                        .frame(width: i == page ? 22 : 8, height: 8)
                }
            }
            .accessibilityHidden(true)
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: page)
        .onChange(of: page) { _ in lit = 0 }
        .task {
            // The legend walks through the three steps by itself, slowly.
            guard !reduceMotion else { return }
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_800_000_000)
                withAnimation(.easeInOut(duration: 0.3)) { lit = (lit + 1) % 3 }
            }
        }
    }

    private func demo(_ index: Int) -> some View {
        let n = index + 1
        let total = Self.pages
        return VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 8) {
                Text("u.ob.demo.of \(n) \(total)").font(.caption2.weight(.bold)).tracking(1.2).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
                (Text(uKey("u.ob.demo.", "\(n).a")).foregroundColor(UPalette.ink) + Text(verbatim: " ")
                    + Text(uKey("u.ob.demo.", "\(n).b")).foregroundColor(UPalette.goldLight))
                    .font(.uDisplay(30)).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
            }
            scene(index)
                .frame(maxWidth: .infinity)
                .frame(height: 250)
                .background(Color(red: 0.05, green: 0.05, blue: 0.06), in: RoundedRectangle(cornerRadius: 26, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.white.opacity(0.14)) }
                .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                .padding(.horizontal, 18)
                .accessibilityElement(children: .combine)
            VStack(alignment: .leading, spacing: 8) {
                ForEach(1...3, id: \.self) { s in
                    let now = s - 1 == lit || reduceMotion
                    HStack(spacing: 10) {
                        Text(verbatim: "\(s)").font(.footnote.weight(.bold))
                            .foregroundStyle(now ? UPalette.onGold : UPalette.goldLight)
                            .frame(width: 26, height: 26)
                            .background { if now { Circle().fill(UPalette.goldFill) } else { Circle().strokeBorder(UPalette.gold.opacity(0.6), lineWidth: 1.5) } }
                        Text(uKey("u.ob.demo.", "\(n).s\(s)")).font(.subheadline.weight(now ? .semibold : .regular))
                            .foregroundStyle(UPalette.ink.opacity(now ? 1 : 0.6))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }

    @ViewBuilder private func scene(_ index: Int) -> some View {
        switch index {
        case 0: closedPage
        case 1: feedClosed
        case 2: breathFirst
        default: night
        }
    }

    /// The calm page that comes up instead of an adult page.
    private var closedPage: some View {
        VStack(spacing: 0) {
            Text("u.ob.demo.browser").font(.caption2).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity).padding(.vertical, 7)
                .background(Color.white.opacity(0.06))
            Spacer(minLength: 0)
            VStack(spacing: 8) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 46, height: 46)
                    .frame(width: 70, height: 70)
                    .overlay { Circle().strokeBorder(UPalette.gold.opacity(0.75), lineWidth: 2) }
                    .accessibilityHidden(true)
                Text("u.ob.demo.closed").font(.uDisplay(19)).foregroundStyle(UPalette.ink)
                Text("u.ob.demo.wave").font(.footnote).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                Text("u.ob.demo.breathe").font(.caption.weight(.bold)).foregroundStyle(UPalette.goldLight)
                    .padding(.horizontal, 14).padding(.vertical, 7)
                    .background(UPalette.gold.opacity(0.16), in: Capsule())
            }
            .padding(.horizontal, 16)
            Spacer(minLength: 0)
        }
    }

    /// A feed app opened: the feed is closed, with the person's own note.
    private var feedClosed: some View {
        VStack(spacing: 10) {
            Text("u.ob.demo.tabs").font(.caption2).foregroundStyle(Color.white.opacity(0.55)).padding(.top, 14)
            Spacer(minLength: 0)
            VStack(spacing: 6) {
                Image("obj_hand").resizable().scaledToFit().frame(width: 50, height: 50).accessibilityHidden(true)
                Text("u.ob.demo.feedClosed").font(.headline).foregroundStyle(UPalette.ink)
                Text("u.ob.demo.note").font(.uDisplay(.footnote)).foregroundStyle(UPalette.goldLight)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .padding(14)
            .frame(maxWidth: .infinity)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
            .padding(.horizontal, 16)
            Spacer(minLength: 0)
        }
    }

    /// A wait before a chosen app: a breath, and closing is the big button.
    private var breathFirst: some View {
        VStack(spacing: 8) {
            Spacer(minLength: 0)
            ZStack {
                Circle().stroke(Color.white.opacity(0.12), lineWidth: 6)
                Circle().trim(from: 0, to: 0.6).stroke(UPalette.gold, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Text(verbatim: "8").font(.uDisplay(28)).foregroundStyle(UPalette.ink)
            }
            .frame(width: 78, height: 78)
            .accessibilityHidden(true)
            Text("u.ob.demo.breatheIn").font(.uDisplay(17)).foregroundStyle(UPalette.ink)
            // The screen's one gold button is below; the demo's own button stays a quiet tint.
            Text("u.ob.demo.closeIt").font(.caption.weight(.heavy)).foregroundStyle(UPalette.goldLight)
                .frame(maxWidth: .infinity).padding(.vertical, 9)
                .background(UPalette.gold.opacity(0.2), in: Capsule())
                .overlay { Capsule().strokeBorder(UPalette.gold.opacity(0.6)) }
                .padding(.horizontal, 30)
            Text("u.ob.demo.openAnyway").font(.caption2).foregroundStyle(UPalette.dim)
            Spacer(minLength: 0)
        }
    }

    /// Quiet hours: the chosen apps sleep till morning.
    private var night: some View {
        VStack(spacing: 8) {
            Spacer(minLength: 0)
            Image("obj_moon").resizable().scaledToFit().frame(width: 58, height: 58).accessibilityHidden(true)
            Text("u.ob.demo.quiet").font(.headline).foregroundStyle(UPalette.night)
            Text("u.ob.demo.asleep").font(.footnote).foregroundStyle(UPalette.night.opacity(0.85)).multilineTextAlignment(.center)
            Text("u.ob.demo.note").font(.uDisplay(.footnote)).foregroundStyle(UPalette.night)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(LinearGradient(colors: [Color(red: 0.08, green: 0.08, blue: 0.16), Color(red: 0.04, green: 0.04, blue: 0.07)],
                                   startPoint: .top, endPoint: .bottom))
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
            // Once it is in, the seed is today's seed: the day it grows through, and the way on.
            if grown { UnrotSeedDayLine().padding(.bottom, 18).transition(.opacity) }
            VStack(spacing: 10) {
                if grown { UGoldButton(title: "u.op.go", wide: true, action: onDone).transition(.opacity) }
                // The foot of the page says what is ahead, so it is never empty.
                Text("u.op.foot").font(grown ? .caption : .subheadline).foregroundStyle(UPalette.dim).multilineTextAlignment(.center)
                    .opacity(footShown ? 1 : 0)
            }
            .frame(minHeight: 58)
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

/// Today's seed, across one day: a mark at the start (now), then 9 am, 1 pm, 6 pm and tonight.
struct UnrotSeedDayLine: View {
    private let stops: [(LocalizedStringKey, CGFloat)] = [("u.op.day.9", 0.30), ("u.op.day.13", 0.52), ("u.op.day.18", 0.76), ("u.op.day.night", 0.95)]
    private let now: CGFloat = 0.06

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            ZStack(alignment: .topLeading) {
                Capsule().fill(Color.white.opacity(0.12)).frame(height: 4).offset(y: 6)
                Capsule().fill(UPalette.gold).frame(width: w * now, height: 4).offset(y: 6)
                Circle().fill(UPalette.goldLight).frame(width: 16, height: 16)
                    .shadow(color: UPalette.gold.opacity(0.8), radius: 6)
                    .position(x: w * now, y: 8)
                ForEach(stops, id: \.1) { stop in
                    Circle().fill(Color.white.opacity(0.35)).frame(width: 6, height: 6).position(x: w * stop.1, y: 8)
                    Text(stop.0).font(.caption2.weight(.semibold)).foregroundStyle(UPalette.dim).fixedSize()
                        .position(x: w * stop.1, y: 30)
                }
            }
        }
        .frame(height: 40)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel(Text("u.op.day.a11y"))
    }
}
