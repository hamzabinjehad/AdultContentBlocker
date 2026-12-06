import Foundation

/*
 * Six ideas from studying CleanPath, built in Unlure's own look (4 Dec):
 *  1. A three-stop tour of Today, once, right after setup     UnrotIdeasTour.swift   (CPTourOverlay)
 *  2. The next unlock strip on Today                           UnrotIdeasUnlock.swift (CPUnlockStrip)
 *  3. Choosing how many breaths before Breathe starts          UnrotIdeasUnlock.swift (CPBreathLength)
 *  4. "Instead" picks that can be started                      UnrotIdeasInstead.swift (CPInsteadRow, CPInsteadSession)
 *  5. The note to future you as a brass notebook               UnrotIdeasNote.swift   (CPNotebook, CPNotebookSheet)
 *  6. The note replayed word by word, the first hard moment of a day
 *                                                              UnrotIdeasNote.swift   (CPNoteReplay, CPNoteReplayGate)
 * New stored values (UnrotStore, the app group): unrot.breathe.rounds, unrot.note.at,
 * unrot.note.replayDay, unrot.instead.done. Apple's system shield cannot show any of this; it
 * all lives on Unlure's own screens (Today, Help now, Breathe, the closed page, the pause).
 * Every word is English only, here, shown with Text(verbatim:) (never Localizable.strings).
 *
 * Screenshots (Debug builds only). `-unrot-idea <name>` opens each thing directly; it gives the
 * demo person believable state: name Sam, the note "Read 10 pages instead. You’ll sleep better.",
 * instead picks read and train, two weeks of clean days. Combine it with `-unrot-demo <state>`,
 * which is what makes the app skip setup (UnrotStore.applyLaunchArguments):
 *
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo tour -unrot-idea tour1
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo tour -unrot-idea tour2
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo tour -unrot-idea tour3
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea unlock
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea breathPick
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea insteadGrid
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea insteadSession
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea notebookClosed
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea notebookOpen
 *   xcrun simctl launch booted app.unrot.mobile -unrot-demo day -unrot-idea noteReplay
 *
 * (Terminate the app first if it is running: `xcrun simctl terminate booted app.unrot.mobile`.)
 *  - tour1/2/3: Today with the tour on stop 1, 2 or 3 (the jar, Help now, Protect).
 *  - unlock: Today with the strip "Cherry seed · 1 h 10 to go" (110 minutes taken back of 180).
 *  - breathPick: Breathe's ready screen with the breath-length choice.
 *  - insteadGrid: Help now with the "Or do this instead" cards (Read, Train).
 *  - insteadSession: the Read session, ready to start.
 *  - notebookClosed / notebookOpen: the notebook sheet (as You opens it), closed or open.
 *  - noteReplay: the note replayed word by word, as on the first hard moment of a day.
 * The setup's note page with the notebook: `-unrot-fresh -unrot-ob-picked -unrot-ob-step note`, then "Save my note".
 */

/// The six ideas' words (English only; Arabic is parked).
enum CPT {
    // MARK: 1. Tour
    static let tourStops: [(text: String, em: String)] = [
        ("Today’s tree. It grows with the clock.", "Today’s tree."),
        ("Hit an urge? Tap here.", "Tap here."),
        ("Your doors and rules live here.", "doors and rules"),
    ]
    static func tourCount(_ n: Int, _ of: Int) -> String { "\(n) of \(of)" }
    static let tourNext = "Next"
    static let tourDone = "Got it"
    static let tourSkip = "Skip"

    // MARK: 2. Next unlock
    static let kindNames = ["oak": "Oak", "pine": "Pine", "olive": "Olive", "cherry": "Cherry", "maple": "Maple",
                            "lemon": "Lemon", "willow": "Willow"]
    static func kindName(_ kind: String) -> String { kindNames[kind] ?? kind.capitalized }
    static func seedGoal(_ kind: String) -> String { "\(kindName(kind)) seed" }
    static func timeLeft(_ time: String) -> String { "\(time) to go" }
    /// "3 h" for whole hours, else "1 h 10" / "45 m" (as the seed box writes them).
    static func timeBack(_ minutes: Int) -> String {
        minutes >= 60 && minutes % 60 == 0 ? "\(minutes / 60) h" : UnrotFormat.short(minutes: minutes)
    }
    static let greatGoal = "Great tree"
    static func daysLeft(_ days: Int) -> String { days == 1 ? "1 day to go" : "\(days) days to go" }
    static func seedSpoken(_ kind: String, _ time: String) -> String {
        "Next: the \(kindName(kind).lowercased()) seed. \(time) more time taken back opens it."
    }
    static func greatSpoken(_ days: Int) -> String {
        "Next: a great tree, at 30 clean days in a row. \(daysLeft(days))."
    }
    static let unlockHint = "Opens your forest"

    // MARK: 3. Breath length
    static let breathLabel = "Breaths"
    static func breathLength(_ breaths: Int, _ seconds: Int) -> String { "\(breaths) breaths · \(duration(seconds))" }
    static func breathChoiceSpoken(_ breaths: Int, _ seconds: Int) -> String { "\(breaths) breaths, \(duration(seconds))" }
    /// "30 sec", "1 min 20".
    static func duration(_ seconds: Int) -> String {
        if seconds < 60 { return "\(seconds) sec" }
        return seconds % 60 == 0 ? "\(seconds / 60) min" : "\(seconds / 60) min \(seconds % 60)"
    }

    // MARK: 4. Instead
    static let insteadHeader = "Or do this instead"
    static let insteadStart = "Start"
    static func insteadStartSpoken(_ title: String) -> String { "Start: \(title)" }
    static let insteadOwnArt = "obj_star"
    static let sessionLengths = [5, 10, 20]
    static func minutes(_ m: Int) -> String { "\(m) min" }
    static func minutesSpoken(_ m: Int) -> String { "\(m) minutes" }
    static let sessionGo = "Start"
    static let sessionDone = "Done"
    static let sessionLeft = "left"
    static let sessionOver = "Time’s up. Finish when you’re ready."
    static let sessionMessages = "Open Messages"
    static let sessionClose = "Close"
    static let ackTitle = "Well done."
    static func ackCount(_ n: Int) -> String {
        n <= 1 ? "That’s the first one." : "That’s \(n) times you chose this instead."
    }
    static let ackBack = "Back to Unlure"
    static func capitalized(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }

    // MARK: 5. Notebook
    static let notebookOpen = "Open"
    static let notebookClose = "Close"
    static func notebookFrom(_ date: String) -> String { "— you, \(date)" }
    static let notebookFromEarlier = "— you, earlier"
    static func notebookSpoken(_ name: String, _ note: String) -> String {
        name.isEmpty ? "Your note: \(note)" : "\(name)’s note: \(note)"
    }
    static let notebookTapToOpen = "Tap to open"
    static let notebookCloseSpoken = "Close the notebook"
    static func notebookClosedSpoken(_ plate: String) -> String {
        plate.isEmpty ? "Your notebook, closed" : "Your notebook, closed. \(plate.capitalized)"
    }
    static let noteSheetTitle = "Your note"
    static let noteRowTitle = "Your note"
    static let noteEdit = "Change it"
    static let noteSaved = "Saved."

    // MARK: 6. Replay
    static let replayRemember = "I remember"
    static let replayShowAll = "Show the whole note"
}
