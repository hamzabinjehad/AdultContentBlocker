import SwiftUI

/// Links the app shows only once they exist. Empty until the owner publishes the pages; every
/// row that needs one is hidden while it is empty, and the words are shown in the app instead.
enum UnlureLinks {
    /// Listed in website-unlure/public/sitemap.xml.
    static let privacy = "https://unlure.app/privacy"
    static let support = ""
    static let appleSetup = "https://unlure.app/apple"
    /// website-unlure/public/terms.html (drafted 7 Dec; live once the site is deployed).
    static let terms = "https://unlure.app/terms"

    static func url(_ link: String) -> URL? { link.isEmpty ? nil : URL(string: link) }
}

/// You (design/unrot-app-v2-2026-11-29, screen 07): the person and their reason in their own
/// words, then three short groups. This week; Your day (when the day ends, the evening
/// question, notes); More (Plus, privacy and help, every tool, share, and the settings page that
/// holds everything else, one level down).
struct UnrotYouView: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    @Binding var language: String
    let onTool: (UnrotTool) -> Void
    var onHome: () -> Void = {}
    var onProtect: () -> Void = {}
    var onMore: () -> Void = {}

    @State private var showingPlus = false
    /// While Plus is on sale and not owned, the Plus row opens the person's paywall (UnlurePaywall.swift).
    @State private var showingPaywall = false
    @ObservedObject private var plus = UnrotPlusStore.shared
    @State private var showingPrivacy = false
    @State private var showingNote = false
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                UTitleBar(title: "u.tab.you") { EmptyView() }
                profile.padding(.top, 10)
                group("u.you.week")
                thisWeek
                group("u.you.yourDay")
                yourDay
                group("u.you.more")
                // A gift kept for later ("Not now" on the gift screen) waits here.
                UnlureGiftRow()
                more
                Text("u.you.privacy").font(.caption).foregroundStyle(UPalette.dim)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 16)
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
            .frame(maxWidth: sizeClass == .regular ? 560 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .sheet(isPresented: $showingPlus) { UnrotPlusSheet() }
        .fullScreenCover(isPresented: $showingPaywall) {
            UnlurePaywall(minutesADay: store.answers.beforeMinutes, onFree: { showingPaywall = false },
                          onDone: { showingPaywall = false })
        }
        .sheet(isPresented: $showingNote) { CPNotebookSheet(store: store) }
        .navigationDestination(isPresented: $showingPrivacy) { UnrotPrivacyPage() }
        .onAppear {
            #if DEBUG
            // Screenshots: `-unrot-privacy` opens Privacy and help.
            if ProcessInfo.processInfo.arguments.contains("-unrot-privacy") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { showingPrivacy = true }
            }
            #endif
        }
    }

    private var profile: some View {
        let f = store.forest()
        return UCard {
            HStack(spacing: 14) {
                // Today's tree in its jar, as the avatar.
                TreeJarPicture(tree: .init(kind: f.todayKind, stage: store.treeStage()))
                    .frame(width: 84, height: 84)
                    .frame(width: 64, height: 64)
                    .background(RadialGradient(colors: [Color(red: 0.23, green: 0.16, blue: 0.07), Color(red: 0.07, green: 0.05, blue: 0.02)],
                                               center: .center, startRadius: 0, endRadius: 40))
                    .clipShape(Circle())
                    .overlay(Circle().stroke(.white.opacity(0.1), lineWidth: 1))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    (store.answers.name.isEmpty ? Text("u.you.gardener") : Text(verbatim: store.answers.name))
                        .font(.uDisplay(24)).foregroundStyle(UPalette.ink)
                    let day = store.day()
                    Group {
                        if day <= 1 { Text("u.you.sinceToday") } else { Text("u.you.dayN \(day)") }
                    }
                    .font(.footnote).foregroundStyle(UPalette.dim)
                }
            }
            if let note = store.futureNote {
                // The note to future you: its notebook opens in a sheet (UnrotIdeasNote.swift).
                Button { showingNote = true } label: {
                    HStack(spacing: 12) {
                        Image("obj_notebook").resizable().scaledToFit().frame(width: 44, height: 44).accessibilityHidden(true)
                        Text(verbatim: "“\(note)”").font(.uDisplay(.body, weight: .regular)).italic().foregroundStyle(UPalette.goldLight)
                            .lineLimit(2).multilineTextAlignment(.leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim)
                            .accessibilityHidden(true)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityElement(children: .combine)
                .accessibilityHint(Text(verbatim: CPT.noteRowTitle))
            }
        }
    }

    // MARK: - This week

    private var thisWeek: some View {
        let f = store.forest()
        let trees = f.trees.filter { !$0.dry && $0.day > f.today - 7 }.count
        let days = Set(UnrotFormat.lastDays(7, now: Date()).map { UnrotFormat.dayKey($0) })
        let given = days.reduce(0) { $0 + (store.gains[$1] ?? 0) }
        let notes = store.journal.filter { days.contains($0.day) }.count
        return HStack(spacing: 8) {
            weekTile("\(trees)", trees == 1 ? "u.you.weekTree" : "u.you.weekTrees")
            weekTile(UnrotFormat.short(minutes: given), "u.you.weekGiven")
            weekTile("\(notes)", notes == 1 ? "u.you.weekNote" : "u.you.weekNotes")
        }
    }

    private func weekTile(_ value: String, _ label: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: value).font(.uDisplay(24, weight: .regular)).foregroundStyle(UPalette.ink)
                .lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 14).padding(.vertical, 12)
        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    // MARK: - Your day

    private var yourDay: some View {
        UCard(padding: 14) {
            HStack(spacing: 12) {
                YouIcon(name: "hourglass")
                VStack(alignment: .leading, spacing: 2) {
                    Text("u.dayEnd.setting").foregroundStyle(UPalette.ink)
                    Text("u.dayEnd.settingSub").font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 4)
                Picker("u.dayEnd.setting", selection: Binding(get: { store.dayEndHour }, set: { store.setDayEndHour($0) })) {
                    ForEach(0...TreeRuns.maxDayEndHour, id: \.self) { hour in
                        Text(uKey("u.tree.end.", hour)).tag(hour)
                    }
                }
                .labelsHidden().tint(UPalette.goldLight)
            }
            .font(.subheadline)
            Divider().overlay(UPalette.cardLine)
            // The evening question is off unless the person wants it. No answer counts as yes.
            HStack(spacing: 12) {
                YouIcon(name: "moon")
                VStack(alignment: .leading, spacing: 2) {
                    Text("u.evening.setting").foregroundStyle(UPalette.ink)
                    Text("u.evening.settingSub").font(.caption).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 4)
                Picker("u.evening.setting", selection: Binding(get: { store.eveningMode }, set: { store.setEveningMode($0) })) {
                    Text("u.evening.off").tag(0)
                    Text("u.evening.daily").tag(1)
                    Text("u.evening.weekly").tag(2)
                }
                .labelsHidden().tint(UPalette.goldLight)
            }
            .font(.subheadline)
            Divider().overlay(UPalette.cardLine)
            Button { onTool(.notes) } label: {
                YouRow(icon: "book.closed", title: "u.notes.title", detail: notesDetail)
            }
            .buttonStyle(.plain)
        }
    }

    private var notesDetail: Text {
        let count = store.journal.count
        return count == 1 ? Text("u.you.notesOne") : Text("u.you.notesCount \(count)")
    }

    // MARK: - More

    private var more: some View {
        let share = ShareCard.image(store: store, locale: Locale(identifier: language.isEmpty || language == "system" ? Locale.current.identifier : language))
        return UCard(padding: 14) {
            Button {
                if UnrotPlusStore.selling && !plus.active {
                    // A remote paywall first when the build has one (UnlureRemotePaywall), else the app's own.
                    UnlureRemotePaywall.present(placement: .plusPage, onNative: { showingPaywall = true }, onClosed: { _ in })
                } else { showingPlus = true }
            } label: {
                YouRow(icon: "plus", title: "u.plus.title", detail: Text("u.plus.rowSub"))
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            Button { showingPrivacy = true } label: {
                YouRow(icon: "privacy", title: "u.privacy.title", detail: Text("u.privacy.row"))
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            Button(action: onMore) {
                YouRow(icon: "tools", title: "u.more.title", detail: Text("u.more.row"))
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            ShareLink(item: share, preview: SharePreview(Text("u.you.share"), image: share)) {
                YouRow(icon: "share", title: "u.you.share", detail: Text("u.you.shareSub"))
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            NavigationLink {
                UnrotSettingsPage(store: store, protection: protection, usage: usage, vault: vault, lockDevice: lockDevice,
                                  language: $language, onTool: onTool, onHome: onHome, onProtect: onProtect)
            } label: {
                YouRow(icon: "ellipsis.circle", title: "u.you.settings", detail: Text("u.you.settingsRow"))
            }
            .buttonStyle(.plain)
        }
    }

    private func group(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.footnote.weight(.semibold)).tracking(1.1).textCase(.uppercase).foregroundStyle(UPalette.dim)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, 22).padding(.bottom, 8).padding(.leading, 4)
    }
}

/// Row icons on You are Unrot's brass objects, never line symbols: each name used here maps to
/// the object that means the same.
struct YouIcon: View {
    let name: String
    static let objects: [String: String] = [
        "hourglass": "obj_hourglass", "book.closed": "obj_notebook", "lightbulb": "obj_bulb", "quote.opening": "obj_pencil",
        "slider.horizontal.3": "obj_dial", "lock.shield": "obj_shield", "lock": "obj_lock", "key": "obj_key",
        "checkmark.shield": "obj_tick", "bell": "obj_bell", "globe": "obj_globe", "ellipsis.circle": "obj_book",
        "questionmark.circle": "obj_lifebuoy", "sparkles": "obj_point", "arrow.counterclockwise": "obj_sprout",
        "moon": "obj_moon", "plus": "obj_star", "privacy": "obj_shield", "tools": "obj_dial", "share": "obj_leaf",
        "link": "obj_globe", "people": "obj_people"
    ]

    var body: some View {
        Image(Self.objects[name] ?? "obj_star").resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
    }
}

/// A row on You: a painted object, a title, an optional line under it, a value and a chevron.
struct YouRow: View {
    let icon: String
    let title: LocalizedStringKey
    var detail: Text? = nil
    var value: Text? = nil

    var body: some View {
        HStack(spacing: 12) {
            YouIcon(name: icon)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(UPalette.ink)
                if let detail { detail.font(.caption).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true) }
            }
            Spacer(minLength: 4)
            if let value { value.foregroundStyle(UPalette.dim) }
            Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(UPalette.dim).accessibilityHidden(true)
        }
        .font(.subheadline)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// Everything that used to sit under You's long lists and More, one level down: your plan, what
/// keeps Unlure on, reminders, language, every other setting, help, the tour and the welcome.
struct UnrotSettingsPage: View {
    @ObservedObject var store: UnrotStore
    @ObservedObject var protection: ProtectionController
    @ObservedObject var usage: AppUsageController
    @ObservedObject var vault: PasscodeVaultController
    let lockDevice: LockConfirmationDevice
    @Binding var language: String
    let onTool: (UnrotTool) -> Void
    var onHome: () -> Void = {}
    var onProtect: () -> Void = {}

    @State private var editingBefore = false
    @AppStorage(ReminderScheduler.enabledKey) private var remindersOn = false
    @State private var remindersDenied = false
    @State private var showingHelp = false
    @State private var editingReason = false
    @State private var editingIdeas = false
    @State private var confirmReplay = false

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                UTitleBar(title: "u.you.settings") { EmptyView() }
                yourPlan
                keepOn
                settings
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 120)
        }
        .scrollIndicators(.hidden)
        .background(UPalette.base.ignoresSafeArea())
        .toolbar(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $editingBefore) { BeforeEditor(store: store) }
        .sheet(isPresented: $showingHelp) { UnrotHelpSheet() }
        .sheet(isPresented: $editingReason) { ReasonEditor(store: store) }
        .sheet(isPresented: $editingIdeas) { InsteadEditor(store: store) }
        .alert("u.you.replayTitle", isPresented: $confirmReplay) {
            Button("u.you.replay") { store.replayOnboarding() }
            Button("cancel", role: .cancel) {}
        } message: { Text("u.you.replayBody") }
    }

    private var yourPlan: some View {
        UCard {
            ULabel("u.you.plan")
            row("hourglass", "u.you.before", value: UnrotFormat.short(minutes: store.answers.beforeMinutes)) { editingBefore = true }
            Divider().overlay(UPalette.cardLine)
            row("lightbulb", "u.you.ideas", value: "\(store.answers.instead.count)") { editingIdeas = true }
            Divider().overlay(UPalette.cardLine)
            row("quote.opening", "u.you.reason", value: nil) { editingReason = true }
            Divider().overlay(UPalette.cardLine)
            row("slider.horizontal.3", "u.you.rules", value: nil) { onProtect() }
        }
    }

    private var keepOn: some View {
        UCard {
            ULabel("u.you.keepOn")
            NavigationLink { UnrotLockView(protection: protection, vault: vault, lockDevice: lockDevice) } label: {
                YouRow(icon: "lock.shield", title: "u.lock.row")
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            NavigationLink { CommitmentSetupView(protection: protection, usage: usage, vault: vault).unrotRoom() } label: {
                YouRow(icon: "lock", title: "u.you.commitment", value: protection.commitmentActive ? Text("u.pane.on") : nil)
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            NavigationLink { VaultSetupView(protection: protection, vault: vault, lockDevice: lockDevice).unrotRoom() } label: {
                YouRow(icon: "key", title: "u.you.vault")
            }
            .buttonStyle(.plain)
            Divider().overlay(UPalette.cardLine)
            NavigationLink { BlockingLayersSetupView(protection: protection).unrotRoom() } label: {
                YouRow(icon: "checkmark.shield", title: "u.you.layers")
            }
            .buttonStyle(.plain)
        }
    }

    private var settings: some View {
        UCard {
            ULabel("u.you.settings")
            Toggle(isOn: Binding(get: { remindersOn }, set: { setReminders($0) })) {
                HStack(spacing: 12) {
                    YouIcon(name: "bell")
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
            HStack(spacing: 12) {
                YouIcon(name: "globe")
                Text("u.you.language").foregroundStyle(UPalette.ink)
                Spacer()
                Picker("u.you.language", selection: $language) {
                    Text("language.system").tag("system")
                    Text(verbatim: "English").tag("en")
                    Text(verbatim: "العربية").tag("ar")
                }
                .tint(UPalette.goldLight)
            }
            .font(.subheadline)
            .frame(minHeight: 44)
            Divider().overlay(UPalette.cardLine)
            NavigationLink {
                MoreView(protection: protection, usage: usage, vault: vault, lockDevice: lockDevice, language: $language).unrotRoom()
            } label: {
                YouRow(icon: "ellipsis.circle", title: "u.you.everything")
            }
            .buttonStyle(.plain)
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
        Button(action: action) { YouRow(icon: icon, title: title, value: value.map { Text(verbatim: $0) }) }
            .buttonStyle(.plain)
    }
}

/// Privacy and help, in the app: no account, everything on this iPhone, nothing about adult
/// content shared. Web pages are linked only once they exist (`UnlureLinks`).
struct UnrotPrivacyPage: View {
    @State private var showingHelp = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("u.privacy.title").font(.uDisplay(30)).foregroundStyle(UPalette.ink).accessibilityAddTraits(.isHeader)
                Text("u.privacy.lede").font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                UCard {
                    point("people", "u.privacy.account", "u.privacy.accountBody")
                    Divider().overlay(UPalette.cardLine)
                    point("lock", "u.privacy.phone", "u.privacy.phoneBody")
                    Divider().overlay(UPalette.cardLine)
                    point("privacy", "u.privacy.adult", "u.privacy.adultBody")
                    Divider().overlay(UPalette.cardLine)
                    point("globe", "u.privacy.dns", "u.privacy.dnsBody")
                }
                ULabel("u.privacy.helpTitle").padding(.top, 6)
                UCard(padding: 14) {
                    Button { showingHelp = true } label: {
                        YouRow(icon: "questionmark.circle", title: "u.help.title", detail: Text("u.help.sub"))
                    }
                    .buttonStyle(.plain)
                    if let url = UnlureLinks.url(UnlureLinks.appleSetup) {
                        Divider().overlay(UPalette.cardLine)
                        Link(destination: url) {
                            YouRow(icon: "link", title: "layer.screenTime", detail: Text(verbatim: "DNS · unlure.app"))
                        }.buttonStyle(.plain)
                    }
                    if let url = UnlureLinks.url(UnlureLinks.privacy) {
                        Divider().overlay(UPalette.cardLine)
                        Link(destination: url) { YouRow(icon: "link", title: "u.privacy.policy") }.buttonStyle(.plain)
                    }
                    if let url = UnlureLinks.url(UnlureLinks.support) {
                        Divider().overlay(UPalette.cardLine)
                        Link(destination: url) { YouRow(icon: "link", title: "u.privacy.support") }.buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.top, 8)
            .padding(.bottom, 120)
        }
        .scrollIndicators(.hidden)
        .background(UPalette.base.ignoresSafeArea())
        .toolbar(.visible, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showingHelp) { UnrotHelpSheet() }
    }

    private func point(_ icon: String, _ title: LocalizedStringKey, _ body: LocalizedStringKey) -> some View {
        HStack(alignment: .top, spacing: 12) {
            YouIcon(name: icon)
            VStack(alignment: .leading, spacing: 3) {
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.ink)
                Text(body).font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            }
        }
        .accessibilityElement(children: .combine)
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
                    UOption(title: idea.2, art: idea.1, selected: picked.contains(idea.0), multiple: true) {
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


