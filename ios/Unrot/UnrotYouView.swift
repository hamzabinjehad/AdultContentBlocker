import SwiftUI

/// You: the gardener. Your reason, your before, your ideas, the lock that keeps
/// Unrot on, language, and everything else (Hisn's full settings, named Unrot).
struct UnrotYouView: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    @Binding var language: String
    let onTool: (UnrotTool) -> Void
    var onHome: () -> Void = {}

    @State private var editingBefore = false
    @AppStorage(ReminderScheduler.enabledKey) private var remindersOn = false
    @State private var remindersDenied = false
    @State private var showingHelp = false
    @State private var editingReason = false
    @State private var editingIdeas = false
    @State private var confirmReplay = false
    @State private var showingPlus = false
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                UTitleBar(title: "u.tab.you") { EmptyView() }
                profile
                record
                shareButton
                UnrotPlusRow { showingPlus = true }
                yourPlan
                keepOn
                settings
                Text("u.you.privacy").font(.caption).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 4)
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .sheet(isPresented: $editingBefore) { BeforeEditor(store: store) }
        .sheet(isPresented: $showingHelp) { UnrotHelpSheet() }
        .sheet(isPresented: $showingPlus) { UnrotPlusSheet() }
        .sheet(isPresented: $editingReason) { ReasonEditor(store: store) }
        .sheet(isPresented: $editingIdeas) { InsteadEditor(store: store) }
        .alert("u.you.replayTitle", isPresented: $confirmReplay) {
            Button("u.you.replay") { store.replayOnboarding() }
            Button("cancel", role: .cancel) {}
        } message: { Text("u.you.replayBody") }
    }

    private var profile: some View {
        UCard {
            HStack(spacing: 14) {
                // The sprout as the avatar: the glass painting for today's stage.
                Image(TreeRuns.jarArt(stage: store.forest().stage, look: .clear, night: false))
                    .resizable().scaledToFill()
                    .frame(width: 84, height: 84)
                    .frame(width: 64, height: 64)
                    .background(RadialGradient(colors: [Color(red: 0.23, green: 0.16, blue: 0.07), Color(red: 0.07, green: 0.05, blue: 0.02)],
                                               center: .center, startRadius: 0, endRadius: 40))
                    .clipShape(Circle())
                    .overlay(Circle().stroke(.white.opacity(0.1), lineWidth: 1))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    (store.answers.name.isEmpty ? Text("u.you.gardener") : Text(verbatim: store.answers.name))
                        .font(.uDisplay(22)).foregroundStyle(UPalette.ink)
                    Group {
                        // Day one has nothing given back yet: say when they began, not "0 m".
                        if store.givenBackMinutes == 0 && store.day() <= 1 { Text("u.you.sinceToday") }
                        else { Text("u.you.since \(store.day()) \(UnrotFormat.short(minutes: store.givenBackMinutes))") }
                    }
                    .font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
            if !store.answers.reason.isEmpty {
                Text(verbatim: "“\(store.answers.reason)”").font(.uDisplay(.body)).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: - Record and share

    private var stage: Int { store.forest().stage }

    /// What they have grown, never what they were shielded from.
    private var record: some View {
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
            // Only what has grown: a zero is not a record.
            if store.givenBackMinutes > 0 { recordTile(UnrotFormat.short(minutes: store.givenBackMinutes), "u.you.recordGiven") }
            if store.seams > 0 { recordTile("\(store.seams)", "u.you.recordSeams") }
            recordTile("\(store.day())", "u.you.recordDays")
            recordTile(nil, "u.you.recordStage", stageKey: LocalizedStringKey(TreeRuns.stageKeys[stage]))
            if store.forest().safeTrees > 0 { recordTile("\(store.forest().safeTrees)", "u.you.recordJarTrees") }
        }
    }

    private func recordTile(_ value: String?, _ label: LocalizedStringKey, stageKey: LocalizedStringKey? = nil) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Group {
                if let value { Text(verbatim: value) } else if let stageKey { Text(stageKey) }
            }
            .font(.title3.weight(.heavy)).foregroundStyle(UPalette.goldLight).lineLimit(1).minimumScaleFactor(0.7)
            Text(label).font(.caption).foregroundStyle(UPalette.dim).lineLimit(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 14).padding(.vertical, 12)
        .background(Color(red: 0.08, green: 0.08, blue: 0.07), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(.white.opacity(0.05), lineWidth: 1))
        .accessibilityElement(children: .combine)
    }

    /// The share card: the sprout, its stage and the time given back. Nothing else, ever.
    @MainActor private var shareImage: Image {
        let card = SproutShareCard(stage: stage, givenBack: store.givenBackMinutes)
            .environment(\.locale, Locale(identifier: language.isEmpty ? Locale.current.identifier : language))
        let renderer = ImageRenderer(content: card)
        renderer.scale = 3
        return renderer.uiImage.map { Image(uiImage: $0) } ?? Image(TreeRuns.jarArt(stage: stage, look: .clear, night: false))
    }

    private var shareButton: some View {
        ShareLink(item: shareImage, preview: SharePreview(Text("u.you.share"), image: shareImage)) {
            HStack(spacing: 12) {
                Image("obj_leaf").resizable().scaledToFit().frame(width: 40, height: 40).frame(width: 48)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("u.you.share").font(.uDisplay(18)).foregroundStyle(UPalette.ink)
                    Text("u.you.shareSub").font(.caption).foregroundStyle(UPalette.dim).multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            }
            // A quiet slab: gold is kept for the one thing each page asks for.
            .padding(.horizontal, 14).padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 64)
            .background(UPalette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(UPalette.cardLine, lineWidth: 1) }
        }
        .buttonStyle(.plain)
    }

    private var yourPlan: some View {
        UCard {
            ULabel("u.you.plan")
            row("hourglass", "u.you.before", value: UnrotFormat.short(minutes: store.answers.beforeMinutes)) { editingBefore = true }
            Divider().overlay(UPalette.cardLine)
            row("book.closed", "u.tool.notes", value: "\(store.notes.count)") { onTool(.notes) }
            Divider().overlay(UPalette.cardLine)
            row("lightbulb", "u.you.ideas", value: "\(store.answers.instead.count)") { editingIdeas = true }
            Divider().overlay(UPalette.cardLine)
            row("quote.opening", "u.you.reason", value: nil) { editingReason = true }
            Divider().overlay(UPalette.cardLine)
            row("slider.horizontal.3", "u.you.rules", value: nil) { onTool(.rules) }
        }
    }

    private var keepOn: some View {
        UCard {
            ULabel("u.you.keepOn")
            NavigationLink { UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice) } label: {
                rowLabel("lock.shield", "u.lock.row", value: nil)
            }
            Divider().overlay(UPalette.cardLine)
            NavigationLink { CommitmentSetupView(protection: protection, usage: usage, vault: vault).unrotRoom() } label: {
                rowLabel("lock", "u.you.commitment", value: protection.commitmentActive ? "u.pane.on" : nil)
            }
            Divider().overlay(UPalette.cardLine)
            NavigationLink { VaultSetupView(protection: protection, vault: vault, lockDevice: lockDevice).unrotRoom() } label: {
                rowLabel("key", "u.you.vault", value: nil)
            }
            Divider().overlay(UPalette.cardLine)
            NavigationLink { BlockingLayersSetupView(protection: protection).unrotRoom() } label: {
                rowLabel("checkmark.shield", "u.you.layers", value: nil)
            }
        }
    }

    private var settings: some View {
        UCard {
            ULabel("u.you.settings")
            Toggle(isOn: Binding(get: { remindersOn }, set: { setReminders($0) })) {
                HStack(spacing: 12) {
                    youIcon("bell")
                    VStack(alignment: .leading, spacing: 2) {
                        Text("u.rem.title").foregroundStyle(UPalette.ink)
                        Text("u.rem.detail").font(.caption).foregroundStyle(UPalette.dim)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            .tint(UPalette.gold)
            .font(.subheadline)
            if remindersDenied {
                Text("u.rem.denied").font(.caption).foregroundStyle(UPalette.warn)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Divider().overlay(UPalette.cardLine)
            // The evening question is off unless the person wants it. No answer counts as yes.
            HStack {
                Image("obj_moon").resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("u.evening.setting").foregroundStyle(UPalette.ink)
                    Text("u.evening.settingSub").font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer()
                Picker("u.evening.setting", selection: Binding(get: { store.eveningMode }, set: { store.setEveningMode($0) })) {
                    Text("u.evening.off").tag(0)
                    Text("u.evening.daily").tag(1)
                    Text("u.evening.weekly").tag(2)
                }
                .labelsHidden().tint(UPalette.goldLight)
            }
            .font(.subheadline)
            Divider().overlay(UPalette.cardLine)
            HStack {
                youIcon("globe")
                Text("u.you.language").foregroundStyle(UPalette.ink)
                Spacer()
                Picker("u.you.language", selection: $language) {
                    Text("language.system").tag("system")
                    Text(verbatim: "English").tag("en")
                    Text(verbatim: "العربية").tag("ar")
                }
                .tint(UPalette.goldLight)
            }
            .frame(minHeight: 44)
            Divider().overlay(UPalette.cardLine)
            NavigationLink {
                MoreView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice, language: $language).unrotRoom()
            } label: {
                rowLabel("ellipsis.circle", "u.you.everything", value: nil)
            }
            Divider().overlay(UPalette.cardLine)
            row("questionmark.circle", "u.help.title", value: nil) { showingHelp = true }
            Divider().overlay(UPalette.cardLine)
            row("sparkles", "u.you.tour", value: nil) { onHome(); store.replayTour() }
            Divider().overlay(UPalette.cardLine)
            row("arrow.counterclockwise", "u.you.replay", value: nil) { confirmReplay = true }
        }
    }

    private func setReminders(_ on: Bool) {
        Task { @MainActor in
            if on {
                guard await ReminderScheduler.requestPermission() else { remindersDenied = true; return }
                remindersDenied = false
            }
            remindersOn = on
            await ReminderScheduler.reschedule(on: on, when: store.answers.when)
        }
    }

    private func row(_ icon: String, _ title: LocalizedStringKey, value: String?, action: @escaping () -> Void) -> some View {
        Button(action: action) { rowLabel(icon, title, value: value.map { LocalizedStringKey($0) }, verbatim: value) }
            .buttonStyle(.plain)
    }

    /// Row icons are Unrot's brass objects, never line symbols: each symbol name used on this page maps to
    /// the object that means the same. A name with no object falls back to the symbol.
    private static let objects: [String: String] = [
        "hourglass": "obj_hourglass", "book.closed": "obj_notebook", "lightbulb": "obj_bulb", "quote.opening": "obj_pencil",
        "slider.horizontal.3": "obj_dial", "lock.shield": "obj_shield", "lock": "obj_lock", "key": "obj_key",
        "checkmark.shield": "obj_tick", "bell": "obj_bell", "globe": "obj_globe", "ellipsis.circle": "obj_book",
        "questionmark.circle": "obj_lifebuoy", "sparkles": "obj_point", "arrow.counterclockwise": "obj_sprout"
    ]

    @ViewBuilder
    private func youIcon(_ name: String) -> some View {
        if let object = Self.objects[name] {
            Image(object).resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
        } else {
            Image(systemName: name).foregroundStyle(UPalette.gold).frame(width: 28)
        }
    }

    private func rowLabel(_ icon: String, _ title: LocalizedStringKey, value: LocalizedStringKey?,
                          verbatim: String? = nil) -> some View {
        HStack(spacing: 12) {
            youIcon(icon)
            Text(title).foregroundStyle(UPalette.ink)
            Spacer()
            if let verbatim { Text(verbatim: verbatim).foregroundStyle(UPalette.dim) }
            else if let value { Text(value).foregroundStyle(UPalette.leaf) }
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
        }
        .font(.subheadline)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
    }
}

/// The person's own "before": what a usual day in feeds was.
struct BeforeEditor: View {
    @ObservedObject var store: UnrotStore
    @Environment(\.dismiss) private var dismiss
    @State private var minutes = 120

    var body: some View {
        USheet(title: "u.you.before", subtitle: "u.before.body") {
            Text(verbatim: UnrotFormat.short(minutes: minutes)).font(.uDisplay(44)).foregroundStyle(UPalette.ink)
                .frame(maxWidth: .infinity)
            Slider(value: Binding(get: { Double(minutes) }, set: { minutes = Int($0) }), in: 15...600, step: 15)
                .tint(UPalette.gold)
                .accessibilityValue(Text(verbatim: UnrotFormat.short(minutes: minutes)))
            UGoldButton(title: "u.save", wide: true) {
                store.update { $0.beforeMinutes = minutes }
                dismiss()
            }
        }
        .onAppear { minutes = max(15, store.answers.beforeMinutes) }
    }
}

/// Your reason, in your own words: shown on Home, in Breathe and on the pledge.
struct ReasonEditor: View {
    @ObservedObject var store: UnrotStore
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""

    var body: some View {
        USheet(title: "u.you.reason", subtitle: "u.ob.reason.sub") {
            TextField("u.ob.reason.placeholder", text: $text, axis: .vertical)
                .lineLimit(3...6)
                .font(.uDisplay(20)).foregroundStyle(UPalette.ink)
                .padding(16)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(UPalette.gold.opacity(0.7)) }
            UGoldButton(title: "u.save", wide: true) {
                store.update { $0.reason = text.trimmingCharacters(in: .whitespacesAndNewlines) }
                dismiss()
            }
        }
        .onAppear { text = store.answers.reason }
    }
}

/// Which Instead ideas show on the Instead sheet.
struct InsteadEditor: View {
    @ObservedObject var store: UnrotStore
    @Environment(\.dismiss) private var dismiss
    @State private var picked: [String] = []

    var body: some View {
        USheet(title: "u.you.ideas", subtitle: "u.ob.instead.sub", tall: true) {
            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                ForEach(UnrotInsteadSheet.ideas, id: \.0) { idea in
                    UOption(title: idea.2, systemImage: idea.1, selected: picked.contains(idea.0), multiple: true) {
                        if let i = picked.firstIndex(of: idea.0) { picked.remove(at: i) } else { picked.append(idea.0) }
                    }
                }
            }
            UGoldButton(title: "u.save", wide: true) {
                store.update { $0.instead = picked }
                dismiss()
            }
        }
        .onAppear { picked = store.answers.instead }
    }
}


/// The picture shared from You: dark glasshouse, the stage's painting, UNROT, the
/// stage name and the time given back from endless feeds.
struct SproutShareCard: View {
    let stage: Int
    let givenBack: Int

    var body: some View {
        VStack(spacing: 6) {
            Image(TreeRuns.jarArt(stage: stage, look: .clear, night: false))
                .resizable().scaledToFit().frame(width: 300, height: 300)
            Text(verbatim: "UNROT").font(.caption.weight(.heavy)).tracking(4).foregroundStyle(UPalette.gold)
            Text(LocalizedStringKey(TreeRuns.stageKeys[stage])).font(.title3.weight(.heavy)).foregroundStyle(.white)
            Text(verbatim: UnrotFormat.short(minutes: givenBack))
                .font(.system(size: 44, weight: .heavy)).foregroundStyle(UPalette.goldLight)
            Text("u.you.shareLine").font(.footnote).foregroundStyle(UPalette.dim)
        }
        .padding(.vertical, 28).frame(width: 360, height: 450)
        .background(RadialGradient(colors: [Color(red: 0.23, green: 0.16, blue: 0.06), Color(red: 0.04, green: 0.03, blue: 0.02)],
                                   center: UnitPoint(x: 0.5, y: 0.35), startRadius: 0, endRadius: 380))
    }
}
