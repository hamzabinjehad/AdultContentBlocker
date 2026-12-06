import DeviceActivity
import FamilyControls
import ManagedSettings
import SafariServices
import SwiftUI

/// The daily check-in: mood and what pulls. Only on this phone.
struct UnrotCheckInSheet: View {
    @ObservedObject var store: UnrotStore
    /// Runs the suggestion's tool once the sheet has closed.
    var onNext: (CheckInNext) -> Void = { _ in }
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var mood: Int?
    @State private var pull: String?
    @State private var next: CheckInNext?

    /// Each mood is a painted object, from the heavy moon to the bright star.
    static let moods: [(String, LocalizedStringKey)] = [("obj_moon", "u.mood.0"), ("obj_wave", "u.mood.1"),
        ("obj_leaf", "u.mood.2"), ("obj_sun", "u.mood.3"), ("obj_star", "u.mood.4")]
    /// The painted object for each suggestion after a check-in.
    static let nextArt: [CheckInNext: String] = [.breathe: "obj_pause", .instead: "obj_bulb", .rest: "obj_moon",
                                                 .reachOut: "obj_people", .gentle: "obj_heart", .keep: "obj_leaf"]
    static let pulls: [(String, LocalizedStringKey)] = [("bored", "u.pull.bored"), ("tired", "u.pull.tired"),
        ("stress", "u.pull.stress"), ("alone", "u.pull.alone"), ("none", "u.pull.none")]

    var body: some View {
        USheet(title: next == nil ? "u.checkin.title" : "u.next.title",
               subtitle: next == nil ? "u.checkin.private" : "u.next.sub", tall: true) {
            if let next { suggestion(next) } else { form }
        }
        .onAppear {
            mood = store.checkedInToday?.mood
            pull = store.checkedInToday?.pull
        }
    }

    @ViewBuilder private var form: some View {
            HStack(spacing: 6) {
                ForEach(Self.moods.indices, id: \.self) { i in
                    Button { mood = i } label: {
                        VStack(spacing: 6) {
                            Image(Self.moods[i].0).resizable().scaledToFit().padding(9)
                                .saturation(mood == nil || mood == i ? 1 : 0.35)
                                .frame(width: 52, height: 52)
                                .background(mood == i ? UPalette.gold.opacity(0.16) : UPalette.card, in: Circle())
                                .overlay { Circle().strokeBorder(mood == i ? UPalette.gold : UPalette.cardLine) }
                            Text(Self.moods[i].1).font(.caption2.weight(mood == i ? .bold : .regular))
                        }
                        .foregroundStyle(mood == i ? UPalette.goldLight : UPalette.ink)
                        .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityAddTraits(mood == i ? .isSelected : [])
                }
            }
            ULabel("u.checkin.pullTitle").padding(.top, 6)
            ForEach(Self.pulls, id: \.0) { item in
                UOption(title: item.1, selected: pull == item.0) { pull = item.0 }
            }
            UGoldButton(title: "u.checkin.done", wide: true) {
                guard let mood else { return }
                store.checkIn(mood: mood, pull: pull ?? "none")
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                withAnimation(.snappy) { next = CheckInNext.suggest(mood: mood, pull: pull ?? "none") }
            }
            .disabled(mood == nil)
            .opacity(mood == nil ? 0.5 : 1)
            .padding(.top, 6)
    }

    /// One thing that fits what was just said, and a way out.
    @ViewBuilder private func suggestion(_ next: CheckInNext) -> some View {
        VStack(spacing: 14) {
            Image(Self.nextArt[next] ?? "obj_leaf").resizable().scaledToFit().padding(16)
                .frame(width: 84, height: 84)
                .background(UPalette.gold.opacity(0.14), in: Circle())
                .overlay { Circle().strokeBorder(UPalette.gold.opacity(0.4)) }
                .accessibilityHidden(true)
            Text(LocalizedStringKey(next.titleKey)).font(.uDisplay(26)).foregroundStyle(UPalette.ink)
                .multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
            Text(LocalizedStringKey(next.bodyKey)).font(.subheadline).foregroundStyle(UPalette.dim)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .transition(.opacity.combined(with: .scale(scale: 0.96)))
        if let action = next.actionKey {
            UGoldButton(title: LocalizedStringKey(action), wide: true) {
                dismiss()
                if next == .reachOut {
                    if let url = URL(string: "sms:") { openURL(url) }
                } else {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { onNext(next) }
                }
            }
        }
        UPillButton(title: "u.done") { dismiss() }
    }
}

/// "Had a hard moment": the person's own honest report. Adult content got
/// through breaks the glass; went looking and it was stopped cracks it (Breathe
/// within ten minutes seals it with gold); scrolling only slows the sprout.
struct UnrotHardMomentSheet: View {
    @ObservedObject var store: UnrotStore
    let onBreathe: () -> Void
    /// Adult content got through: today's tree dried. Called after the sheet has closed.
    var onBroke: () -> Void = {}
    /// Only an urge, or Help now: called after the sheet has closed.
    var onHelpNow: () -> Void = {}
    @Environment(\.dismiss) private var dismiss
    @State private var scrolledDone = false
    @State private var confirmThrough = false

    var body: some View {
        let f = store.forest()
        let kind = Text(uKey("u.tree.low.", f.todayKind))
        let planted = f.planted
        USheet(title: "u.hard.title") {
            if scrolledDone {
                UCard {
                    Text("u.hard.scrollDone").foregroundStyle(UPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                UGoldButton(title: "u.done", wide: true) { dismiss() }
            } else {
                Group {
                    if f.todayDry { Text("u.hard.bodyDry \(planted)") }
                    else if planted == 0 { Text("u.hard.bodyNone \(kind)") }
                    else { Text("u.hard.bodyTrees \(kind) \(planted)") }
                }
                .font(.subheadline).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                VStack(spacing: 10) {
                    if !f.todayDry {
                        // Only the person's own answer dries a tree; a closed page never does.
                        // Two taps, as on the evening question: one slip of the finger must not dry a tree.
                        UPillButton(title: "u.hard.yes") { confirmThrough = true }
                            .confirmationDialog("u.tree.confirm.body", isPresented: $confirmThrough, titleVisibility: .visible) {
                                Button("u.tree.confirm.yes", role: .destructive) {
                                    store.breakGlass()
                                    dismiss()
                                    onBroke()
                                }
                                Button("u.tree.confirm.no", role: .cancel) {}
                            }
                    }
                    UPillButton(title: "u.hard.urge") {
                        store.noteUrge()
                        dismiss()
                        onHelpNow()
                    }
                    UGoldButton(title: "u.home.helpNow", wide: true) {
                        dismiss()
                        onHelpNow()
                    }
                }
                .padding(.top, 4)
                // The older answers stay, quietly: a page that was stopped cracks the glass.
                VStack(spacing: 0) {
                    quiet("u.hard.stopped") {
                        store.crack()
                        dismiss()
                        onBreathe()
                    }
                    quiet("u.hard.scroll") { scrolledDone = true }
                }
                .padding(.top, 6)
            }
        }
    }

    private func quiet(_ title: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                .frame(maxWidth: .infinity, minHeight: 40)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// Instead: the person's own ideas from setup. Picking one closes the feed
/// apps for a short while so the idea has room (iOS's shortest schedule is 15 minutes).
struct UnrotInsteadSheet: View {
    @ObservedObject var store: UnrotStore
    let canClose: Bool
    var onChooseApps: () -> Void = {}
    let onGo: () -> Bool
    @Environment(\.dismiss) private var dismiss
    @State private var picked: String?
    @State private var closed: Bool?

    /// Each idea with its painted object.
    static let ideas: [(String, String, LocalizedStringKey)] = [
        ("sleep", "obj_moon", "u.instead.sleep"), ("read", "obj_book", "u.instead.read"),
        ("train", "obj_bolt", "u.instead.train"), ("friends", "obj_people", "u.instead.friends"),
        ("study", "obj_pencil", "u.instead.study"), ("make", "obj_star", "u.instead.make"),
        ("outside", "obj_leaf", "u.instead.outside"), ("family", "obj_handset", "u.instead.family")]

    private var shown: [(String, String, LocalizedStringKey)] {
        let mine = Self.ideas.filter { store.answers.instead.contains($0.0) }
        return mine.isEmpty ? Self.ideas : mine
    }

    var body: some View {
        USheet(title: "u.instead.title", subtitle: "u.instead.body") {
            if let closed {
                UCard {
                    Text(closed ? "u.instead.closed" : "u.instead.open").foregroundStyle(UPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                UGoldButton(title: "u.instead.offIGo", wide: true) { dismiss() }
                if !closed {
                    UPillButton(title: "u.feed.choose") {
                        dismiss()
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { onChooseApps() }
                    }
                }
            } else {
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                    ForEach(shown, id: \.0) { idea in
                        Button { picked = idea.0 } label: {
                            VStack(alignment: .leading, spacing: 12) {
                                Image(idea.1).resizable().scaledToFit().frame(width: 38, height: 38).accessibilityHidden(true)
                                Text(idea.2).font(.subheadline.weight(.bold))
                            }
                            .foregroundStyle(picked == idea.0 ? UPalette.goldLight : UPalette.ink)
                            .frame(maxWidth: .infinity, minHeight: 92, alignment: .bottomLeading)
                            .padding(14)
                            .background(picked == idea.0 ? UPalette.gold.opacity(0.14) : UPalette.card,
                                        in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                            .overlay {
                                RoundedRectangle(cornerRadius: 20, style: .continuous)
                                    .strokeBorder(picked == idea.0 ? UPalette.gold : UPalette.cardLine)
                            }
                        }
                        .buttonStyle(UPressStyle())
                        .accessibilityAddTraits(picked == idea.0 ? .isSelected : [])
                    }
                }
                UGoldButton(title: "u.instead.go", wide: true) {
                    closed = canClose ? onGo() : false
                }
                .disabled(picked == nil)
                .opacity(picked == nil ? 0.5 : 1)
            }
        }
    }
}

/// My notes as a journal on a calendar: each note sits on its day, a gold dot
/// marks days with notes and a small mood dot the day's check-in. Tap a day to
/// read or add to it; days still to come take no notes.
struct UnrotNotesSheet: View {
    @ObservedObject var store: UnrotStore
    /// The day to open on (from a day in Progress); today otherwise.
    var startDay: Date? = nil
    @State private var month = Date()
    @State private var selected = Date()
    @State private var draft = ""
    /// The note being changed, and its words while they change.
    @State private var editing: UUID?
    @State private var editText = ""
    @FocusState private var focused: Bool
    @FocusState private var editFocused: Bool
    @Environment(\.calendar) private var calendar

    private var todayKey: String { UnrotFormat.dayKey(Date()) }
    private var selectedKey: String { UnrotFormat.dayKey(selected) }
    private var canWrite: Bool { selectedKey <= todayKey }

    var body: some View {
        USheet(title: "u.notes.title", subtitle: "u.notes.body", tall: true) {
            calendarCard
                .onAppear {
                    if let startDay { selected = startDay; month = startDay }
                }
            dayHeader
            if canWrite { composer }
            let notes = store.notes(on: selected)
            if notes.isEmpty {
                Text(canWrite ? "u.notes.emptyDay" : "u.notes.future").font(.footnote).foregroundStyle(UPalette.dim)
            }
            ForEach(notes) { note in
                if editing == note.id { editor(note) } else { noteCard(note) }
            }
        }
    }

    /// A note: tap it to change its words.
    private func noteCard(_ note: UnrotStore.Note) -> some View {
        Button {
            editText = note.text
            withAnimation(.easeInOut(duration: 0.2)) { editing = note.id }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { editFocused = true }
        } label: {
            UCard(padding: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(verbatim: "“\(note.text)”").font(.uDisplay(.body)).foregroundStyle(UPalette.ink)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                    HStack {
                        Text(note.at.formatted(date: .omitted, time: .shortened))
                        Spacer()
                        Text("u.notes.edit").fontWeight(.semibold).foregroundStyle(UPalette.goldLight)
                    }
                    .font(.caption2).foregroundStyle(UPalette.dim)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityHint(Text("u.notes.editHint"))
    }

    /// Changing a note: its words in a field, Save, Cancel, and Remove.
    private func editor(_ note: UnrotStore.Note) -> some View {
        UCard(padding: 14, highlight: UPalette.gold.opacity(0.6)) {
            TextField("u.notes.placeholder", text: $editText, axis: .vertical)
                .lineLimit(2...8)
                .focused($editFocused)
                .font(.uDisplay(.body, weight: .regular))
                .foregroundStyle(UPalette.ink)
            HStack(spacing: 10) {
                Button("u.notes.remove") {
                    store.removeNote(id: note.id)
                    editing = nil
                }
                .font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                Spacer()
                Button("cancel") { editing = nil }
                    .font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                Button("u.save") {
                    store.editNote(id: note.id, text: editText)
                    editing = nil
                }
                .font(.subheadline.weight(.bold)).foregroundStyle(UPalette.goldLight)
                .disabled(editText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            .frame(minHeight: 36)
        }
    }

    // MARK: - Calendar

    private var calendarCard: some View {
        UCard(padding: 14) {
            HStack {
                Button { shift(-1) } label: {
                    Image(systemName: "chevron.backward").frame(width: 40, height: 40)
                }
                .accessibilityLabel(Text("u.notes.prevMonth"))
                Spacer()
                Text(month.formatted(.dateTime.month(.wide).year()))
                    .font(.headline).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button { shift(1) } label: {
                    Image(systemName: "chevron.forward").frame(width: 40, height: 40)
                }
                .disabled(calendar.isDate(month, equalTo: Date(), toGranularity: .month))
                .accessibilityLabel(Text("u.notes.nextMonth"))
            }
            .foregroundStyle(UPalette.goldLight)
            let columns = Array(repeating: GridItem(.flexible(), spacing: 2), count: 7)
            LazyVGrid(columns: columns, spacing: 4) {
                ForEach(Array(NotesCalendar.weekdaySymbols(calendar: calendar).enumerated()), id: \.offset) { _, symbol in
                    Text(verbatim: symbol).font(.caption2.weight(.bold)).foregroundStyle(UPalette.dim)
                        .accessibilityHidden(true)
                }
                ForEach(Array(NotesCalendar.monthGrid(for: month, calendar: calendar).enumerated()), id: \.offset) { _, day in
                    if let day { cell(day) } else { Color.clear.frame(height: 44) }
                }
            }
            HStack(spacing: 14) {
                legend(UPalette.gold, "u.notes.legendNote")
                legend(UPalette.leaf, "u.notes.legendCheckin")
            }
            .padding(.top, 2)
        }
        .gesture(DragGesture(minimumDistance: 30).onEnded { value in
            if value.translation.width < -40 { shift(1) } else if value.translation.width > 40 { shift(-1) }
        })
    }

    private func cell(_ day: Date) -> some View {
        let key = UnrotFormat.dayKey(day)
        let isSelected = key == selectedKey
        let isToday = key == todayKey
        let hasNote = store.noteDays.contains(key)
        let mood = store.checkIns[key]?.mood
        let future = key > todayKey
        return Button { selected = day } label: {
            VStack(spacing: 3) {
                Text(verbatim: "\(calendar.component(.day, from: day))")
                    .font(.subheadline.weight(isToday || isSelected ? .bold : .regular))
                    .foregroundStyle(isSelected ? UPalette.onGold : future ? UPalette.dim.opacity(0.5) : UPalette.ink)
                    .frame(width: 34, height: 34)
                    .background {
                        if isSelected { Circle().fill(UPalette.goldFill) }
                        else if isToday { Circle().strokeBorder(UPalette.gold, lineWidth: 1.5) }
                    }
                HStack(spacing: 3) {
                    Circle().fill(hasNote ? UPalette.gold : .clear).frame(width: 5, height: 5)
                    Circle().fill(mood.map(moodColor) ?? .clear).frame(width: 5, height: 5)
                }
            }
            .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(day.formatted(date: .complete, time: .omitted)))
        .accessibilityValue(hasNote ? Text("u.notes.hasNotes") : Text(verbatim: ""))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    private func moodColor(_ mood: Int) -> Color {
        [Color(red: 0.55, green: 0.6, blue: 0.85), UPalette.night, UPalette.dim, UPalette.leaf, UPalette.leafBright][max(0, min(4, mood))]
    }

    private func legend(_ color: Color, _ key: LocalizedStringKey) -> some View {
        HStack(spacing: 5) {
            Circle().fill(color).frame(width: 6, height: 6)
            Text(key).font(.caption2).foregroundStyle(UPalette.dim)
        }
    }

    private func shift(_ months: Int) {
        guard let next = calendar.date(byAdding: .month, value: months, to: month) else { return }
        if next > Date() && !calendar.isDate(next, equalTo: Date(), toGranularity: .month) { return }
        month = next
    }

    // MARK: - The day

    private var dayHeader: some View {
        HStack {
            (calendar.isDateInToday(selected) ? Text("u.notes.today")
                 : Text(selected.formatted(.dateTime.weekday(.wide).day().month(.wide))))
                .font(.uDisplay(20)).foregroundStyle(UPalette.ink)
            Spacer()
            if let mood = store.checkIns[selectedKey]?.mood {
                Text(UnrotCheckInSheet.moods[max(0, min(4, mood))].1)
                    .font(.caption.weight(.bold)).foregroundStyle(moodColor(mood))
                    .padding(.horizontal, 10).frame(minHeight: 26)
                    .background(moodColor(mood).opacity(0.14), in: Capsule())
            }
        }
        .padding(.top, 4)
    }

    private var composer: some View {
        HStack(spacing: 8) {
            TextField("u.notes.placeholder", text: $draft, axis: .vertical)
                .lineLimit(1...4)
                .focused($focused)
                .padding(14)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.gold.opacity(0.6)) }
                .foregroundStyle(UPalette.ink)
            Button {
                store.addNote(draft, on: selected)
                draft = ""
            } label: {
                Image(systemName: "plus").font(.headline.weight(.bold))
                    .foregroundStyle(UPalette.onGold)
                    .frame(width: 48, height: 48)
                    .background(UPalette.goldFill, in: Circle())
            }
            .accessibilityLabel(Text("u.notes.add"))
            .disabled(draft.trimmingCharacters(in: .whitespaces).isEmpty)
        }
    }
}

/// Focus now: close the feed apps for a while. Ends on its own.
struct UnrotFocusSheet: View {
    @ObservedObject var store: UnrotStore
    let canClose: Bool
    var onChooseApps: () -> Void = {}
    let onStart: (Int) -> Bool
    let onEnd: () -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var minutes = 25
    @State private var failed = false

    var body: some View {
        USheet(title: "u.focus.title", subtitle: "u.focus.body") {
            if store.focusActive {
                running
                UHoldButton(title: "u.focus.hold") { onEnd(); dismiss() }
            } else if !canClose {
                UCard { Text("u.focus.needsRule").foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true) }
                UGoldButton(title: "u.feed.choose", wide: true) {
                    dismiss()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { onChooseApps() }
                }
            } else {
                picker
                if failed {
                    Text("u.focus.failed").font(.footnote).foregroundStyle(UPalette.warn)
                }
                UGoldButton(title: "u.focus.start", wide: true) {
                    if onStart(minutes) { dismiss() } else { failed = true }
                }
            }
        }
    }

    // MARK: - Choosing

    /// The length as a big clock with steps either side, the usual lengths
    /// as chips, and when it would end.
    private var picker: some View {
        VStack(spacing: 14) {
            HStack(spacing: 16) {
                stepButton("minus", -5, "u.focus.less")
                Text(verbatim: FocusClock.text(seconds: minutes * 60))
                    .font(.uDisplay(56)).monospacedDigit().foregroundStyle(UPalette.ink)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .frame(maxWidth: .infinity)
                    .contentTransition(.numericText())
                    .accessibilityLabel(Text("u.focus.minutes \(minutes)"))
                    .accessibilityAdjustableAction { direction in
                        switch direction {
                        case .increment: change(5)
                        case .decrement: change(-5)
                        @unknown default: break
                        }
                    }
                stepButton("plus", 5, "u.focus.more")
            }
            let ends = Date().addingTimeInterval(Double(minutes * 60)).formatted(date: .omitted, time: .shortened)
            Text("u.focus.endsAt \(ends)").font(.footnote).foregroundStyle(UPalette.dim)
            HStack(spacing: 8) {
                ForEach([15, 25, 45, 60, 90], id: \.self) { value in
                    Button { change(value - minutes) } label: {
                        Text(verbatim: "\(value)")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity, minHeight: 40)
                            .foregroundStyle(minutes == value ? UPalette.onGold : UPalette.ink)
                            .background {
                                if minutes == value { Capsule().fill(UPalette.goldFill) } else { Capsule().fill(UPalette.card) }
                            }
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityLabel(Text("u.focus.minutes \(value)"))
                    .accessibilityAddTraits(minutes == value ? .isSelected : [])
                }
            }
        }
        .padding(.vertical, 6)
    }

    private func stepButton(_ icon: String, _ delta: Int, _ label: LocalizedStringKey) -> some View {
        Button { change(delta) } label: {
            Image(systemName: icon).font(.title3.weight(.bold)).foregroundStyle(UPalette.ink)
                .frame(width: 52, height: 52)
                .background(UPalette.card, in: Circle())
                .overlay { Circle().strokeBorder(UPalette.cardLine) }
        }
        .buttonStyle(UPressStyle())
        .accessibilityLabel(Text(label))
    }

    private func change(_ delta: Int) {
        withAnimation(.snappy) { minutes = FocusClock.step(minutes, by: delta) }
        UISelectionFeedbackGenerator().selectionChanged()
    }

    // MARK: - Running

    /// A live countdown inside a gold ring that empties as the time passes.
    private var running: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let left = FocusClock.remaining(until: store.focusUntil, now: context.date)
            let part = FocusClock.part(until: store.focusUntil, lengthMinutes: store.focusLength, now: context.date)
            let leftText = UnrotFormat.short(minutes: (left + 59) / 60)
            VStack(spacing: 10) {
                ZStack {
                    Circle().stroke(Color.white.opacity(0.07), lineWidth: 5)
                    Circle().trim(from: 0, to: part)
                        .stroke(UPalette.gold, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .animation(.linear(duration: 1), value: part)
                    // The plant grows while they work: the jar sits inside the time.
                    Group {
                        if let jar = TreeRuns.glassArt(look: store.glass().look, night: false) {
                            Image(jar).resizable().scaledToFit()
                        } else {
                            let f = store.forest()
                            TreeJarPicture(tree: .init(kind: f.todayKind, stage: store.treeStage(), dry: f.todayDry))
                        }
                    }
                        .mask(RadialGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.55),
                                                     .init(color: .clear, location: 1)],
                                             center: .center, startRadius: 0, endRadius: 72))
                        .frame(width: 150, height: 150)
                }
                .frame(width: 230, height: 230)
                .frame(maxWidth: .infinity)
                Text(verbatim: FocusClock.text(seconds: left))
                    .font(.uDisplay(46, weight: .regular)).monospacedDigit().foregroundStyle(UPalette.ink)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .contentTransition(.numericText())
                let until = Date(timeIntervalSince1970: store.focusUntil).formatted(date: .omitted, time: .shortened)
                Text("u.focus.until \(until)").font(.footnote).foregroundStyle(UPalette.dim)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text("u.focus.leftA11y \(leftText)"))
        }
        .padding(.vertical, 6)
    }
}

/// What tapping the jar opens: "A tree a day", the stages of today's tree and the tree rule
/// first, then what time given back is and what the glass means.
struct UnrotGivenBackInfo: View {
    @ObservedObject var store: UnrotStore

    var body: some View {
        let stage = store.treeStage()
        let kind = store.forest().todayKind
        let full = UnrotFormat.short(minutes: TreeRuns.fullDayMinutes(before: store.answers.beforeMinutes))
        USheet(title: "u.tree.stagesTitle") {
            ForEach(0...TreeRuns.lastStage, id: \.self) { i in
                HStack(spacing: 12) {
                    Image(TreeRuns.treeArt(kind: kind, stage: i)).resizable().scaledToFit().frame(width: 34, height: 34)
                        .accessibilityHidden(true)
                    Text(LocalizedStringKey(TreeRuns.stageKeys[i]))
                        .fontWeight(i == stage ? .bold : .regular)
                        .foregroundStyle(i == stage ? UPalette.goldLight : UPalette.ink)
                    Spacer()
                    if i == 0 {
                        Text("u.tree.fromStart").foregroundStyle(UPalette.dim)
                    } else {
                        let hour = Self.hourText(TreeRuns.stageHour(i))
                        Text("u.tree.fromHour \(hour)").foregroundStyle(UPalette.dim)
                    }
                }
                .font(.subheadline)
                .accessibilityElement(children: .combine)
            }
            Text("u.tree.rule").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            Text("u.tree.fullRule \(full)").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            ULabel("u.info.glassTitle").padding(.top, 6)
            Text("u.info.glass").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            ULabel("u.info.title").padding(.top, 6)
            Text("u.info.body").font(.footnote).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
            Text("u.info.iphone").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
        }
    }

    static func hourText(_ hour: Int) -> String {
        (Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: Date()) ?? Date()).formatted(.dateTime.hour())
    }
}

/// Every tool in one place, as the old grid drew it: eight painted objects, four to a row.
/// Rules opens Protect, where the feeds' rule lives.
struct UnrotMoreSheet: View {
    let onPick: (UnrotTool) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        USheet(title: "u.more.title") {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: typeSize.isAccessibilitySize ? 2 : 4),
                      spacing: 14) {
                ForEach(UnrotTool.allCases) { tool in
                    Button {
                        dismiss()
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { onPick(tool) }
                    } label: {
                        VStack(spacing: 7) {
                            Image(tool.art).resizable().scaledToFit().frame(width: 40, height: 40)
                                .shadow(color: .black.opacity(0.5), radius: 2, y: 3)
                                .frame(maxWidth: .infinity, minHeight: 62)
                                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                                .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
                                .accessibilityHidden(true)
                            Text(tool.title).font(.caption.weight(.semibold)).foregroundStyle(UPalette.ink)
                                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.8)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(UPressStyle())
                }
            }
        }
    }
}

enum UnrotTool: String, CaseIterable, Identifiable {
    case breathe, focus, notes, instead, checkIn, hardMoment, rules, lock
    var id: String { rawValue }
    var title: LocalizedStringKey {
        switch self {
        case .breathe: return "u.tool.breathe"
        case .focus: return "u.tool.focus"
        case .notes: return "u.tool.notes"
        case .instead: return "u.tool.instead"
        case .checkIn: return "u.tool.checkin"
        case .hardMoment: return "u.tool.hard"
        case .rules: return "u.tool.rules"
        case .lock: return "u.tool.lock"
        }
    }
    var icon: String { Self.icons[self] ?? "circle" }
    /// The painted object for the tool, the same ones Today's shelf and Help now use.
    var art: String {
        switch self {
        case .breathe: return "obj_pause"
        case .focus: return "obj_target"
        case .notes: return "obj_notebook"
        case .instead: return "obj_bulb"
        case .checkIn: return "obj_tick"
        case .hardMoment: return "obj_heart"
        case .rules: return "obj_dial"
        case .lock: return "obj_lock"
        }
    }
    private static let icons: [UnrotTool: String] = [.breathe: "wind", .focus: "scope", .notes: "book.closed",
        .instead: "lightbulb", .checkIn: "checkmark.circle", .hardMoment: "heart",
        .rules: "slider.horizontal.3", .lock: "lock"]
}

/// Help and questions: short, honest answers about what Unrot can and cannot do on iPhone.
struct UnrotHelpSheet: View {
    @State private var open: Int?
    static let count = 8

    var body: some View {
        USheet(title: "u.help.title", subtitle: "u.help.sub", tall: true) {
            ForEach(0..<Self.count, id: \.self) { i in
                Button {
                    withAnimation(.easeInOut(duration: 0.2)) { open = open == i ? nil : i }
                } label: {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(alignment: .top) {
                            Text(uKey("u.help.q", i)).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                                .multilineTextAlignment(.leading)
                                .fixedSize(horizontal: false, vertical: true)
                            Spacer(minLength: 8)
                            Image(systemName: open == i ? "minus" : "plus").font(.caption.weight(.bold))
                                .foregroundStyle(UPalette.goldLight)
                        }
                        if open == i {
                            Text(uKey("u.help.a", i)).font(.footnote).foregroundStyle(UPalette.dim)
                                .multilineTextAlignment(.leading)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(.isHeader)
                .accessibilityHint(Text(open == i ? "u.help.hide" : "u.help.show"))
            }
        }
    }
}

/// Last week in one look: what came back, how the feed time moved, and the
/// small things that held it. Opening it marks the week as seen.
struct UnrotWeekRecapSheet: View {
    let recap: WeeklyRecap
    let onSeen: () -> Void
    @Environment(\.dismiss) private var dismiss

    private var range: String {
        guard let firstKey = recap.days.first, let lastKey = recap.days.last,
              let first = UnrotFormat.date(fromKey: firstKey),
              let last = UnrotFormat.date(fromKey: lastKey) else { return "" }
        return (first..<last).formatted(.interval.month(.abbreviated).day())
    }

    var body: some View {
        USheet(title: "u.recap.title", subtitle: LocalizedStringKey(range), tall: true) {
            VStack(spacing: 4) {
                HStack(spacing: 10) {
                    Text(verbatim: "❦").foregroundStyle(UPalette.gold).scaleEffect(x: -1)
                    Text(verbatim: UnrotFormat.short(minutes: recap.stats.givenBack))
                        .font(.uDisplay(44)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.6)
                    Text(verbatim: "❦").foregroundStyle(UPalette.gold)
                }
                Text("u.recap.given").font(.caption.weight(.heavy)).tracking(1.2).textCase(.uppercase)
                    .foregroundStyle(UPalette.goldLight)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 10)
            .accessibilityElement(children: .combine)

            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                tile(recap.stats.average.map { UnrotFormat.short(minutes: $0) } ?? "—", "u.recap.average", change)
                tile("\(recap.stats.underBefore)/\(recap.stats.measuredDays)", "u.recap.under", nil)
                tile("\(recap.pauses)", "u.recap.pauses", nil)
                tile("\(recap.checkIns)/7", "u.recap.checkins",
                     mostly)
            }
            if let lightest = recap.stats.lightest, let date = UnrotFormat.date(fromKey: lightest.key) {
                HStack {
                    Image("obj_leaf").resizable().scaledToFit().frame(width: 24, height: 24).accessibilityHidden(true)
                    let day = date.formatted(.dateTime.weekday(.wide))
                    let minutes = UnrotFormat.short(minutes: lightest.minutes)
                    Text("u.recap.lightest \(day) \(minutes)").font(.subheadline).foregroundStyle(UPalette.ink)
                    Spacer()
                }
                .padding(14)
                .background(UPalette.leaf.opacity(0.08), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            }
            Text("u.recap.private").font(.caption).foregroundStyle(UPalette.dim)
                .fixedSize(horizontal: false, vertical: true)
            UGoldButton(title: "u.done", wide: true) { dismiss() }
        }
        .onAppear(perform: onSeen)
    }

    private var mostly: Text? {
        guard let pull = recap.topPull else { return nil }
        let name = Text(uKey("u.pull.", pull))
        return Text("u.recap.mostly \(name)").foregroundColor(UPalette.dim)
    }

    private var change: Text? {
        guard let c = recap.change, c != 0 else { return nil }
        let amount = "\(abs(c))%"
        return c < 0 ? Text("u.recap.down \(amount)").foregroundColor(UPalette.leaf)
                     : Text("u.recap.up \(amount)").foregroundColor(UPalette.warn)
    }

    private func tile(_ value: String, _ label: LocalizedStringKey, _ detail: Text?) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(verbatim: value).font(.uDisplay(26)).foregroundStyle(UPalette.ink).lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.caption).foregroundStyle(UPalette.dim)
            if let detail { detail.font(.caption.weight(.semibold)) }
        }
        .frame(maxWidth: .infinity, minHeight: 96, alignment: .topLeading)
        .padding(14)
        .background(UPalette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(UPalette.cardLine) }
        .accessibilityElement(children: .combine)
    }
}

/// Help now: one line of comfort and four ways through the wave, Breathe picked
/// already so one more tap starts it. Opened by the gold button on Today and by
/// the round button beside the tab bar, so it is one thumb away on every tab.
struct UnrotHelpNowSheet: View {
    @ObservedObject var store: UnrotStore
    /// Whether Focus can close the feed apps (a rule with chosen apps exists).
    let canClose: Bool
    let onBreathe: () -> Void
    let onCloseFeeds: () -> Bool
    let onHard: () -> Void
    /// Start one of the person's "instead" picks (UnrotIdeasInstead.swift); called after the sheet closes.
    var onStartInstead: ((CPInsteadPick) -> Void)? = nil
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    enum Way: Int, CaseIterable { case breathe, closeFeeds, reason, goodNote, message }
    @State private var way: Way = .breathe
    @State private var failed = false

    private var reason: String? {
        let own = store.answers.reason.trimmingCharacters(in: .whitespacesAndNewlines)
        return own.isEmpty ? store.notes.first : own
    }

    /// A note from a finished clean day, for "Read a note from a good day".
    private var goodNote: UnrotStore.Note? { store.goodDayNote() }

    private var ways: [Way] {
        Way.allCases.filter { w in
            switch w {
            case .closeFeeds: return canClose
            case .reason: return reason != nil
            case .goodNote: return goodNote != nil
            default: return true
            }
        }
    }

    var body: some View {
        USheet(title: "u.now.title", subtitle: "u.now.sub") {
            VStack(spacing: 8) {
                ForEach(ways, id: \.self) { w in row(w) }
            }
            // The person's own "instead" picks, small, right under the ways (UnrotIdeasInstead.swift).
            if let onStartInstead {
                let picks = CPInsteadPick.mine(store)
                if !picks.isEmpty {
                    CPInsteadRow(picks: picks, compact: true) { pick in
                        dismiss()
                        onStartInstead(pick)
                    }
                }
            }
            if way == .reason, let note = store.futureNote {
                // The note to future you as its notebook (UnrotIdeasNote.swift), opening by itself.
                CPNotebook(name: store.answers.name, date: store.noteWrittenAt, text: note, width: 270)
                    .padding(.vertical, 4)
                    .transition(.opacity)
            } else if way == .reason, let reason {
                Text(verbatim: "“\(reason)”")
                    .font(.uDisplay(19, weight: .regular)).foregroundStyle(UPalette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .overlay(alignment: .leading) { Capsule().fill(UPalette.gold).frame(width: 3).padding(.vertical, 10) }
                    .transition(.opacity)
            }
            if way == .goodNote, let note = goodNote {
                VStack(alignment: .leading, spacing: 6) {
                    let when = (UnrotFormat.date(fromKey: note.day) ?? note.at).formatted(.dateTime.day().month(.abbreviated))
                    Text(verbatim: when).font(.caption.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                    Text(verbatim: "“\(note.text)”")
                        .font(.uDisplay(19, weight: .regular)).foregroundStyle(UPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(UPalette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(alignment: .leading) { Capsule().fill(UPalette.gold).frame(width: 3).padding(.vertical, 10) }
                .transition(.opacity)
            }
            if failed {
                Text("u.focus.failed").font(.footnote).foregroundStyle(UPalette.warn)
            }
            UGoldButton(title: way == .reason || way == .goodNote ? "u.now.breatheToo" : "u.now.start", wide: true) { start() }
            Button {
                dismiss()
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { onHard() }
            } label: {
                Text("u.td.hard").font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.dim)
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.plain)
        }
    }

    private func row(_ w: Way) -> some View {
        let picked = way == w
        let art = ["obj_pause", "obj_hourglass", "obj_notebook", "obj_leaf", "obj_people"][w.rawValue]
        let title = uKey("u.now.way.", ["breathe", "feeds", "reason", "goodNote", "message"][w.rawValue])
        // Breathe's own length, as the person last chose it (UnrotStore.breathRounds).
        let breath = Text(verbatim: CPT.duration(store.breathRounds * Int(UnrotBreatheView.inhale + UnrotBreatheView.exhale)))
        let length: Text? = [w == .breathe ? breath : nil,
                             w == .closeFeeds ? Text("u.now.len.feeds") : nil, nil, nil, nil][w.rawValue]
        return Button {
            withAnimation(.easeInOut(duration: 0.2)) { way = w }
            UISelectionFeedbackGenerator().selectionChanged()
        } label: {
            HStack(spacing: 12) {
                Image(art).resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                Text(title).font(.body.weight(.semibold)).foregroundStyle(UPalette.ink)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 8)
                if let length {
                    length.font(.subheadline.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                }
            }
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(picked ? UPalette.gold.opacity(0.12) : UPalette.card,
                        in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(picked ? UPalette.gold : UPalette.cardLine, lineWidth: picked ? 1.5 : 1)
            }
        }
        .buttonStyle(UPressStyle())
        .accessibilityAddTraits(picked ? [.isSelected, .isButton] : .isButton)
    }

    private func start() {
        switch way {
        case .breathe, .reason, .goodNote:
            dismiss()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { onBreathe() }
        case .closeFeeds:
            if onCloseFeeds() { dismiss() } else { failed = true }
        case .message:
            dismiss()
            if let url = URL(string: "sms:") { openURL(url) }
        }
    }
}


/// Leaving on purpose: hold for a moment while the ring fills, so a reflex tap
/// does not end Focus. VoiceOver gets a plain button.
struct UHoldButton: View {
    let title: LocalizedStringKey
    var seconds: Double = 1.5
    let action: () -> Void
    @State private var holding = false

    var body: some View {
        Text(title).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.dim)
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(UPalette.toolFill, in: Capsule())
            .overlay {
                GeometryReader { geo in
                    Capsule().fill(UPalette.gold.opacity(0.22))
                        .frame(width: holding ? geo.size.width : 0)
                        .animation(holding ? .linear(duration: seconds) : .easeOut(duration: 0.2), value: holding)
                }
                .clipShape(Capsule())
                .allowsHitTesting(false)
            }
            .overlay { Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 1) }
            .contentShape(Capsule())
            .onLongPressGesture(minimumDuration: seconds, perform: {
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                holding = false
                action()
            }, onPressingChanged: { pressing in holding = pressing })
            .accessibilityElement()
            .accessibilityLabel(Text(title))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { action() }
    }
}


// MARK: - Unlure in Safari (design/unlure-safari-extension-2026-11-29)

/// The Safari web extension that ships inside the app (the `HisnText` target, staged from
/// `extension/` by prepare_web_extension.py): adult words and pictures covered on the page, a
/// breath before feed sites, the person's limits and Focus in Safari. Only the person can switch
/// it on, in Settings. From iOS 26.2 the app can read whether it is on and open Settings right on
/// its switch; before that the app opens Settings and trusts the person's own "I turned it on".
@MainActor
final class UnrotSafariExtension: ObservableObject {
    static let shared = UnrotSafariExtension()

    enum State { case unknown, off, on }
    @Published private(set) var state: State = .unknown

    /// The extension's bundle id: the app's own id plus the web extension target's suffix.
    static var identifier: String { (Bundle.main.bundleIdentifier ?? "app.unrot.mobile") + ".HisnText" }
    /// On older iOS, set when the person comes back and says it is on.
    private static let saidKey = "unrot.safariExtension.said"

    /// iOS can say whether it is on (26.2 and later).
    var canRead: Bool { if #available(iOS 26.2, *) { return true } else { return false } }
    var isOn: Bool {
        switch state {
        case .on: return true
        case .off: return false
        // Older iOS cannot say; Unlure checking in from Safari lately (the link) says it for it.
        case .unknown: return UserDefaults.standard.bool(forKey: Self.saidKey) || linked
        }
    }

    // MARK: The link with Safari (UnlureSafariLink)

    /// When Unlure in Safari last checked in with the app, if it ever did.
    var lastSeen: Date? { group.flatMap(UnlureSafariLink.seenAt) }
    /// Checked in within the last day: it is on and talking to the app.
    var linked: Bool { group.map { UnlureSafariLink.fresh($0) } ?? false }
    /// Safari lets Unlure read only some websites: pictures and pauses miss the rest.
    var limitedAccess: Bool { linked && (group.map(UnlureSafariLink.limitedAccess) ?? false) }

    /// The app's side of the link, on every refresh: tells Safari the lock's end, and waters the
    /// tree for every walk-away Safari counted since the last look.
    func sync(lockUntil: Date?, walkedAway: () -> Void) {
        guard let group else { return }
        UnlureSafariLink.publishLock(until: lockUntil, defaults: group)
        let walks = UnlureSafariLink.takeWalkAways(defaults: group)
        for _ in 0..<walks { walkedAway() }
        objectWillChange.send()
    }

    func refresh() {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if args.contains("-unrot-safari-ext-on") { state = .on; applyGuard(); return }
        if args.contains("-unrot-safari-ext-off") { state = .off; applyGuard(); return }
        #endif
        guard #available(iOS 26.2, *) else { applyGuard(); return }
        Task {
            do {
                let found = try await SFSafariExtensionManager.stateOfExtension(withIdentifier: Self.identifier)
                state = found.isEnabled ? .on : .off
            } catch {
                state = .unknown
            }
            applyGuard()
        }
    }

    // MARK: Keep it on

    private var group: UserDefaults? { UserDefaults(suiteName: AppUsageConfiguration.group) }
    /// The person asked to keep Unlure on in Safari.
    var keepOn: Bool { group?.bool(forKey: UnlureSafariGuard.wantedKey) ?? false }
    /// Safari's websites are closed right now because Unlure was found off.
    var closedNow: Bool { group?.bool(forKey: UnlureSafariGuard.closedKey) ?? false }
    /// Screen Time is what closes Safari's sites, so it needs the person's Screen Time OK.
    var screenTimeApproved: Bool { AuthorizationCenter.shared.authorizationStatus == .approved }

    /// Turns "Keep it on" on or off. Off is refused while the lock holds every rule in place.
    @discardableResult
    func setKeepOn(_ on: Bool, locked: Bool) -> Bool {
        if !on && locked { return false }
        group?.set(on, forKey: UnlureSafariGuard.wantedKey)
        group?.set(Self.identifier, forKey: UnlureSafariGuard.extensionIdKey)
        group?.set(String(localized: "u.sx.guard.shieldTitle"), forKey: UnlureSafariGuard.titleKey)
        group?.set(String(localized: "u.sx.guard.shieldBody"), forKey: UnlureSafariGuard.bodyKey)
        scheduleChecks(on)
        objectWillChange.send()
        applyGuard()
        return true
    }

    /// Closes or opens Safari's websites from what iOS just said. Unknown keeps what is there.
    func applyGuard() {
        let store = ManagedSettingsStore(named: .init(UnlureSafariGuard.store))
        let on: Bool? = state == .unknown ? nil : state == .on
        switch UnlureSafariGuard.decide(wanted: keepOn, screenTimeApproved: screenTimeApproved, extensionOn: on) {
        case .close:
            store.shield.webDomainCategories = .all()
            group?.set(true, forKey: UnlureSafariGuard.closedKey)
        case .open:
            store.clearAllSettings()
            group?.set(false, forKey: UnlureSafariGuard.closedKey)
        case .keep:
            break
        }
        objectWillChange.send()
    }

    /// iOS wakes the activity monitor at the start and end of four parts of the day to look again,
    /// so switching Unlure off in Settings closes Safari's sites within hours even if the app stays shut.
    private func scheduleChecks(_ on: Bool) {
        #if !targetEnvironment(simulator)
        let center = DeviceActivityCenter()
        let names = UnlureSafariGuard.activityHours.map { DeviceActivityName(UnlureSafariGuard.activityPrefix + "\($0)") }
        center.stopMonitoring(names)
        guard on else { return }
        for (hour, name) in zip(UnlureSafariGuard.activityHours, names) {
            let schedule = DeviceActivitySchedule(intervalStart: DateComponents(hour: hour, minute: 0),
                                                  intervalEnd: DateComponents(hour: hour + 5, minute: 59), repeats: true)
            try? center.startMonitoring(name, during: schedule)
        }
        #endif
    }

    /// Settings, on Unlure's own switch when iOS allows it.
    func openSettings() { Self.openSafariExtensions([Self.identifier]) }

    /// Safari's own Extensions list with these switches shown (iOS 26.2 and later). Older iOS
    /// has no link there, so Settings opens on Unlure's page (which holds only Mobile Data).
    static func openSafariExtensions(_ identifiers: [String]) {
        if #available(iOS 26.2, *) {
            SFSafariSettings.openExtensionsSettings(forIdentifiers: identifiers) { error in
                if error != nil { DispatchQueue.main.async { openAppSettings() } }
            }
        } else {
            openAppSettings()
        }
    }

    func markTurnedOn() {
        UserDefaults.standard.set(true, forKey: Self.saidKey)
        objectWillChange.send()
    }

    private static func openAppSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
    }
}

/// "Add Unlure to Safari": what it does, two steps, one button straight to its switch. Ticks
/// itself when iOS reports it on; "Show me where it is" draws Safari's own settings screen.
struct UnrotSafariExtensionSheet: View {
    /// The lock holds every rule: "Keep it on" cannot be turned off while it runs.
    var locked = false
    /// Asks for Screen Time, which is what closes Safari's sites.
    var askScreenTime: (() -> Void)? = nil
    @ObservedObject private var safari = UnrotSafariExtension.shared
    @State private var refusedOff = false
    @Environment(\.scenePhase) private var scenePhase
    @State private var showWhere = false
    /// After the person went to Settings on an iOS that cannot report back.
    @State private var wentToSettings = false

    var body: some View {
        USheet(title: safari.isOn ? "u.sx.titleOn" : "u.sx.title", tall: true) {
            statusPill
            VStack(alignment: .leading, spacing: 14) {
                benefit("obj_eye", "u.sx.b1", "u.sx.b1Body")
                benefit("obj_pause", "u.sx.b2", "u.sx.b2Body")
                benefit("obj_lock", "u.sx.b3", "u.sx.b3Body")
            }
            .padding(.top, 4)
            if safari.closedNow && !safari.isOn { closedCard }
            if safari.isOn { onCard } else { stepsCard }
            if safari.isOn || safari.keepOn { keepOnCard }
            if showWhere || safari.isOn { UnrotSafariSettingsDrawing().padding(.top, 2) }
            Text("u.sx.askLater").font(.footnote).foregroundStyle(UPalette.dim)
                .fixedSize(horizontal: false, vertical: true)
            if !safari.isOn {
                UGoldButton(title: "u.sx.open", wide: true) {
                    wentToSettings = true
                    safari.openSettings()
                }
                .padding(.top, 4)
                if wentToSettings && !safari.canRead {
                    UPillButton(title: "u.sx.itsOn", systemImage: "checkmark", tint: UPalette.leaf) { safari.markTurnedOn() }
                }
                if !showWhere {
                    Button { withAnimation(.easeOut(duration: 0.25)) { showWhere = true } } label: {
                        Text("u.sx.where").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.goldLight)
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                }
            }
        }
        .onAppear { safari.refresh() }
        .onChange(of: scenePhase) { phase in if phase == .active { safari.refresh() } }
    }

    private var statusPill: some View {
        let on = safari.isOn
        let tint = on ? UPalette.leaf : UPalette.warn
        return HStack(spacing: 6) {
            Image("obj_globe").resizable().scaledToFit().frame(width: 44, height: 44)
                .accessibilityHidden(true)
            Label {
                Text(on ? "u.sx.stateOn" : (safari.state == .off ? "u.sx.stateOff" : "u.sx.stateNotYet"))
            } icon: {
                Circle().fill(tint).frame(width: 7, height: 7)
            }
            .font(.footnote.weight(.bold)).foregroundStyle(tint)
            .padding(.horizontal, 12).padding(.vertical, 6)
            .background(tint.opacity(0.13), in: Capsule())
        }
    }

    private func benefit(_ art: String, _ title: LocalizedStringKey, _ body: LocalizedStringKey) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(art).resizable().scaledToFit().frame(width: 34, height: 34)
                .shadow(color: .black.opacity(0.45), radius: 2, y: 3).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                Text(body).font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var stepsCard: some View {
        UCard(padding: 14) {
            step(1, "u.sx.step1")
            step(2, "u.sx.step2")
            step(3, safari.canRead ? "u.sx.step3" : "u.sx.step3Say")
        }
    }

    private func step(_ n: Int, _ key: LocalizedStringKey) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text(verbatim: "\(n)").font(.footnote.weight(.heavy)).foregroundStyle(UPalette.goldLight)
                .frame(width: 22, height: 22)
                .overlay { Circle().strokeBorder(UPalette.gold, lineWidth: 1.5) }
            Text(key).font(.subheadline).foregroundStyle(UPalette.ink).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// "Keep it on": Safari's websites close whenever iOS reports Unlure off, and open when it is back.
    private var keepOnCard: some View {
        UCard(padding: 14, highlight: UPalette.gold.opacity(0.5)) {
            HStack(alignment: .top, spacing: 12) {
                Image("obj_shield").resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text("u.sx.guard.title").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.ink)
                    Text("u.sx.guard.body").font(.footnote).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 6)
                Toggle("u.sx.guard.title", isOn: Binding(
                    get: { safari.keepOn },
                    set: { on in refusedOff = !safari.setKeepOn(on, locked: locked) }))
                    .labelsHidden().tint(UPalette.gold)
                    .accessibilityIdentifier("safari.keepOn")
            }
            if safari.keepOn && !safari.screenTimeApproved {
                Button { askScreenTime?() } label: {
                    Text("u.sx.guard.needsScreenTime").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.warn)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .disabled(askScreenTime == nil)
            }
            if safari.keepOn && locked {
                Text("u.sx.guard.locked").font(.caption).foregroundStyle(UPalette.goldLight)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if refusedOff {
                Text("u.sx.guard.refused").font(.caption).foregroundStyle(UPalette.warn)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if safari.keepOn && !safari.canRead {
                Text("u.sx.guard.oldIOS").font(.caption).foregroundStyle(UPalette.dim)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    /// Unlure was found off while "Keep it on" holds: Safari's websites are closed until it is back.
    private var closedCard: some View {
        UCard(padding: 14, highlight: UPalette.warn.opacity(0.6)) {
            HStack(alignment: .top, spacing: 12) {
                Image("obj_lock").resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text("u.sx.guard.closedTitle").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.warn)
                    Text("u.sx.guard.closedBody").font(.footnote).foregroundStyle(UPalette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .accessibilityElement(children: .combine)
        }
    }

    private var onCard: some View {
        UCard(padding: 14, highlight: UPalette.leaf.opacity(0.45)) {
            HStack(alignment: .top, spacing: 12) {
                Image("obj_leaf").resizable().scaledToFit().frame(width: 34, height: 34).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text("u.sx.onTitle").font(.subheadline.weight(.bold)).foregroundStyle(UPalette.leaf)
                    Text("u.sx.onBody").font(.footnote).foregroundStyle(UPalette.dim).fixedSize(horizontal: false, vertical: true)
                    if let seen = safari.lastSeen {
                        // English only for now (Arabic is parked): plain words, not the string tables.
                        Text(verbatim: UnlureSafariLinkText.linked(seen))
                            .font(.caption.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityIdentifier("safari.linked")
                    }
                }
            }
            .accessibilityElement(children: .combine)
            if safari.limitedAccess {
                Text(verbatim: UnlureSafariLinkText.limited)
                    .font(.caption).foregroundStyle(UPalette.warn)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityIdentifier("safari.limited")
            }
        }
    }
}

/// A drawn copy of Safari's settings for Unlure, the two switches that matter lit in gold.
/// Labels follow iOS's own words so the person finds the same thing in Settings.
struct UnrotSafariSettingsDrawing: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("u.sx.path").font(.footnote.weight(.semibold)).foregroundStyle(UPalette.dim)
                .fixedSize(horizontal: false, vertical: true)
            VStack(alignment: .leading, spacing: 6) {
                group {
                    row(Text("u.sx.ios.allow")) { toggle }
                    rule
                    row(Text("u.sx.ios.private")) { toggle }
                }
                Text("u.sx.ios.permissions").font(.caption2.weight(.semibold)).foregroundStyle(.secondary)
                    .textCase(.uppercase).padding(.leading, 12).padding(.top, 6)
                group {
                    row(Text("u.sx.ios.allSites")) {
                        HStack(spacing: 4) {
                            Text("u.sx.ios.allowWord").foregroundStyle(.secondary)
                            Image(systemName: "chevron.forward").font(.caption2.weight(.bold)).foregroundStyle(.tertiary)
                        }
                    }
                }
            }
            .padding(10)
            .background(Color(red: 0.11, green: 0.11, blue: 0.118), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("u.sx.drawingA11y"))
    }

    private func group<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(spacing: 0) { content() }
            .background(Color(red: 0.173, green: 0.173, blue: 0.180), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay { RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(UPalette.gold.opacity(0.55), lineWidth: 1) }
    }

    private func row<T: View>(_ title: Text, @ViewBuilder trailing: () -> T) -> some View {
        HStack {
            title.font(.subheadline).foregroundStyle(.white)
            Spacer()
            trailing()
        }
        .padding(.horizontal, 12).frame(minHeight: 42)
    }

    private var rule: some View { Rectangle().fill(Color.white.opacity(0.1)).frame(height: 1).padding(.leading, 12) }

    private var toggle: some View {
        Capsule().fill(Color(red: 0.204, green: 0.78, blue: 0.349)).frame(width: 46, height: 28)
            .overlay(alignment: .trailing) { Circle().fill(.white).frame(width: 24, height: 24).padding(2) }
    }
}

/// The link's words in the Safari sheet (English only while Arabic is parked).
enum UnlureSafariLinkText {
    static let limited = "Safari lets Unlure see only some websites. In Settings › Apps › Safari › Extensions › Unlure, set Other Websites to Allow."

    /// "Linked with the app · checked in 3 min ago".
    static func linked(_ seen: Date, now: Date = Date()) -> String {
        let minutes = max(0, Int(now.timeIntervalSince(seen) / 60))
        let when = minutes < 1 ? "just now" : minutes < 60 ? "\(minutes) min ago"
            : minutes < 48 * 60 ? "\(minutes / 60) h ago" : "\(minutes / 1440) days ago"
        return "Linked with the app · checked in \(when)"
    }
}
