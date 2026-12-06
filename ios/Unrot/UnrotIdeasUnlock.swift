import SwiftUI

/*
 * Idea 2: the next unlock, one quiet strip on Today. Only what the tree code really tracks:
 *  - while a seed is still closed and time taken back is being measured (apps picked, or some time
 *    already counted), the next seed and the time still to take back (TreeRuns.nextSeed/seedMinutes);
 *  - otherwise the next great tree: clean days in a row towards 30 (TreeRuns.Forest.daysToGreat).
 * Tapping it opens the forest.
 *
 * Idea 3: how many breaths, chosen before Breathe starts (3, 5 or 8), with the real length from
 * Breathe's own 4 s in and 6 s out. The last choice is kept (UnrotStore.breathRounds).
 */

/// The next reward the person is growing toward, from the real records.
struct CPUnlockGoal: Equatable {
    let art: String
    let title: String
    let left: String
    let part: Double
    let spoken: String
    let isSeed: Bool

    @MainActor
    static func next(store: UnrotStore, now: Date, measured: Bool) -> CPUnlockGoal {
        let given = store.givenBackMinutes
        if measured || given > 0, let kind = TreeRuns.nextSeed(givenBack: given),
           let need = TreeRuns.seedMinutes(kind), need > given {
            let left = CPT.timeBack(need - given)
            return CPUnlockGoal(art: "tree_\(kind)", title: CPT.seedGoal(kind), left: CPT.timeLeft(left),
                                part: Double(given) / Double(need), spoken: CPT.seedSpoken(kind, left), isSeed: true)
        }
        let f = store.forest(now: now)
        let days = f.daysToGreat
        let done = f.inARow % TreeRuns.greatRun
        return CPUnlockGoal(art: "tree_gold", title: CPT.greatGoal, left: CPT.daysLeft(days),
                            part: Double(done) / Double(TreeRuns.greatRun), spoken: CPT.greatSpoken(days), isSeed: false)
    }
}

/// One line, one small painted tree, one thin gold bar.
struct CPUnlockStrip: View {
    let goal: CPUnlockGoal
    let onOpen: () -> Void
    @Environment(\.uTones) private var t
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shown = false

    var body: some View {
        Button(action: onOpen) {
            HStack(spacing: 12) {
                Image(goal.art).resizable().scaledToFit().frame(width: 34, height: 34)
                    .shadow(color: .black.opacity(0.45), radius: 2, y: 2)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 7) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(verbatim: goal.title).font(.uDisplay(16, weight: .regular)).foregroundStyle(t.ink)
                            .lineLimit(1).minimumScaleFactor(0.8)
                        Spacer(minLength: 6)
                        Text(verbatim: goal.left).font(.footnote.weight(.semibold)).foregroundStyle(t.gold)
                            .lineLimit(1).minimumScaleFactor(0.8)
                    }
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(Color.white.opacity(0.10))
                            Capsule().fill(LinearGradient(colors: [t.goldBot, t.gold], startPoint: .leading, endPoint: .trailing))
                                .frame(width: max(3, geo.size.width * min(1, max(0, goal.part)) * (shown ? 1 : 0)))
                        }
                    }
                    .frame(height: 3)
                }
                Image(systemName: "chevron.forward").font(.caption.weight(.bold)).foregroundStyle(t.mut)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(t.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: goal.spoken))
        .accessibilityHint(Text(verbatim: CPT.unlockHint))
        .accessibilityAddTraits(.isButton)
        .onAppear {
            if reduceMotion { shown = true } else { withAnimation(.easeOut(duration: 0.9).delay(0.3)) { shown = true } }
        }
    }
}

/// Breathe's length: three choices, each with its real time; the line says the whole length.
struct CPBreathLength: View {
    @Binding var rounds: Int
    let choices: [Int]
    let secondsPerBreath: Int

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                Text(verbatim: CPT.breathLabel.uppercased()).font(.caption2.weight(.bold)).tracking(1.2)
                    .foregroundStyle(UPalette.dim).accessibilityAddTraits(.isHeader)
                Spacer()
                Text(verbatim: CPT.breathLength(rounds, rounds * secondsPerBreath))
                    .font(.footnote.weight(.semibold)).foregroundStyle(UPalette.goldLight)
                    .contentTransition(.numericText())
            }
            HStack(spacing: 8) {
                ForEach(choices, id: \.self) { value in
                    let on = rounds == value
                    Button {
                        UISelectionFeedbackGenerator().selectionChanged()
                        withAnimation(.easeOut(duration: 0.2)) { rounds = value }
                    } label: {
                        VStack(spacing: 1) {
                            Text(verbatim: "\(value)").font(.uDisplay(22, weight: .regular))
                            Text(verbatim: CPT.duration(value * secondsPerBreath)).font(.caption2.weight(.semibold))
                                .opacity(0.8)
                        }
                        .foregroundStyle(on ? UPalette.onGold : UPalette.ink)
                        .frame(maxWidth: .infinity, minHeight: 56)
                        .background {
                            if on { Capsule().fill(UPalette.goldFill) } else { Capsule().fill(Color.black.opacity(0.3)) }
                        }
                        .overlay { Capsule().strokeBorder(on ? Color.clear : UPalette.cardLine) }
                        .contentShape(Capsule())
                    }
                    .buttonStyle(UPressStyle())
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(verbatim: CPT.breathChoiceSpoken(value, value * secondsPerBreath)))
                    .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
                }
            }
        }
        .padding(16)
        .background(Color.white.opacity(0.07), in: RoundedRectangle(cornerRadius: 24, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(UPalette.cardLine) }
    }
}
