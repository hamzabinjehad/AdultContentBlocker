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
        (lang("Today’s tree. It grows with the clock.", de: "Der Baum von heute. Er wächst mit der Uhr."), lang("Today’s tree.", de: "Der Baum von heute.")),
        (lang("Hit an urge? Tap here.", de: "Drang? Tippe hier."), lang("Tap here.", de: "Tippe hier.")),
        (lang("Your doors and rules live here.", de: "Deine Türen und Regeln sind hier."), lang("doors and rules", de: "Türen und Regeln")),
    ]
    static func tourCount(_ n: Int, _ of: Int) -> String { lang("\(n) of \(of)", de: "\(n) von \(of)") }
    static let tourNext = lang("Next", de: "Weiter")
    static let tourDone = lang("Got it", de: "Verstanden")
    static let tourSkip = lang("Skip", de: "Überspringen")

    // MARK: 2. Next unlock
    static let kindNames = ["oak": lang("Oak", de: "Eiche"), "pine": lang("Pine", de: "Kiefer"), "olive": lang("Olive", de: "Olive"),
                            "cherry": lang("Cherry", de: "Kirsche"), "maple": lang("Maple", de: "Ahorn"),
                            "lemon": lang("Lemon", de: "Zitrone"), "willow": lang("Willow", de: "Weide")]
    /// German joins a tree and its seed into one word ("Kirschsamen").
    private static let seedNamesDE = ["oak": "Eichensamen", "pine": "Kiefernsamen", "olive": "Olivensamen", "cherry": "Kirschsamen",
                                      "maple": "Ahornsamen", "lemon": "Zitronensamen", "willow": "Weidensamen"]
    static func kindName(_ kind: String) -> String { kindNames[kind] ?? kind.capitalized }
    static func seedGoal(_ kind: String) -> String { lang("\(kindName(kind)) seed", de: seedNamesDE[kind] ?? "Samen: \(kindName(kind))") }
    static func timeLeft(_ time: String) -> String { lang("\(time) to go", de: "noch \(time)") }
    /// "3 h" for whole hours, else "1 h 10" / "45 m" (as the seed box writes them).
    static func timeBack(_ minutes: Int) -> String {
        minutes >= 60 && minutes % 60 == 0 ? "\(minutes / 60) h" : UnrotFormat.short(minutes: minutes)
    }
    static let greatGoal = lang("Great tree", de: "Großer Baum")
    static func daysLeft(_ days: Int) -> String { lang(days == 1 ? "1 day to go" : "\(days) days to go", de: days == 1 ? "noch 1 Tag" : "noch \(days) Tage") }
    static func seedSpoken(_ kind: String, _ time: String) -> String {
        lang("Next: the \(kindName(kind).lowercased()) seed. \(time) more time taken back opens it.",
             de: "Als Nächstes: \(seedNamesDE[kind].map { "der " + $0 } ?? "der Samen"). Noch \(time) zurückgewonnene Zeit, dann öffnet er sich.")
    }
    static func greatSpoken(_ days: Int) -> String {
        lang("Next: a great tree, at 30 clean days in a row. \(daysLeft(days)).",
             de: "Als Nächstes: ein großer Baum, bei 30 sauberen Tagen am Stück. \(capitalized(daysLeft(days))).")
    }
    static let unlockHint = lang("Opens your forest", de: "Öffnet deinen Wald")

    // MARK: 3. Breath length
    static let breathLabel = lang("Breaths", de: "Atemzüge")
    static func breathLength(_ breaths: Int, _ seconds: Int) -> String { lang("\(breaths) breaths · \(duration(seconds))", de: "\(breaths) \(breaths == 1 ? "Atemzug" : "Atemzüge") · \(duration(seconds))") }
    static func breathChoiceSpoken(_ breaths: Int, _ seconds: Int) -> String { lang("\(breaths) breaths, \(duration(seconds))", de: "\(breaths) \(breaths == 1 ? "Atemzug" : "Atemzüge"), \(duration(seconds))") }
    /// "30 sec", "1 min 20".
    static func duration(_ seconds: Int) -> String {
        if seconds < 60 { return lang("\(seconds) sec", de: "\(seconds) Sek.") }
        return seconds % 60 == 0 ? lang("\(seconds / 60) min", de: "\(seconds / 60) Min.") : lang("\(seconds / 60) min \(seconds % 60)", de: "\(seconds / 60) Min. \(seconds % 60)")
    }

    // MARK: 4. Instead
    static let insteadHeader = lang("Or do this instead", de: "Oder mach stattdessen das")
    static let insteadStart = lang("Start", de: "Starten")
    static func insteadStartSpoken(_ title: String) -> String { lang("Start: \(title)", de: "Starten: \(title)") }
    static let insteadOwnArt = "obj_star"
    static let sessionLengths = [5, 10, 20]
    static func minutes(_ m: Int) -> String { lang("\(m) min", de: "\(m) Min.") }
    static func minutesSpoken(_ m: Int) -> String { lang("\(m) minutes", de: m == 1 ? "1 Minute" : "\(m) Minuten") }
    static let sessionGo = lang("Start", de: "Starten")
    static let sessionDone = lang("Done", de: "Fertig")
    static let sessionLeft = lang("left", de: "übrig")
    static let sessionOver = lang("Time’s up. Finish when you’re ready.", de: "Die Zeit ist um. Hör auf, wenn du so weit bist.")
    static let sessionMessages = lang("Open Messages", de: "Nachrichten öffnen")
    static let sessionClose = lang("Close", de: "Schließen")
    static let ackTitle = lang("Well done.", de: "Gut gemacht.")
    static func ackCount(_ n: Int) -> String {
        lang(n <= 1 ? "That’s the first one." : "That’s \(n) times you chose this instead.",
             de: n <= 1 ? "Das ist das erste Mal." : "Schon \(n)-mal hast du dich stattdessen dafür entschieden.")
    }
    static let ackBack = lang("Back to Unlure", de: "Zurück zu Unlure")
    static func capitalized(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }

    // MARK: 5. Notebook
    static let notebookOpen = lang("Open", de: "Öffnen")
    static let notebookClose = lang("Close", de: "Schließen")
    static func notebookFrom(_ date: String) -> String { lang("— you, \(date)", de: "— du, \(date)") }
    static let notebookFromEarlier = lang("— you, earlier", de: "— du, früher")
    static func notebookSpoken(_ name: String, _ note: String) -> String {
        lang(name.isEmpty ? "Your note: \(note)" : "\(name)’s note: \(note)",
             de: name.isEmpty ? "Deine Notiz: \(note)" : "Notiz von \(name): \(note)")
    }
    static let notebookTapToOpen = lang("Tap to open", de: "Zum Öffnen tippen")
    static let notebookCloseSpoken = lang("Close the notebook", de: "Notizbuch schließen")
    static func notebookClosedSpoken(_ plate: String) -> String {
        lang(plate.isEmpty ? "Your notebook, closed" : "Your notebook, closed. \(plate.capitalized)",
             de: plate.isEmpty ? "Dein Notizbuch, geschlossen" : "Dein Notizbuch, geschlossen. \(plate.capitalized)")
    }
    static let noteSheetTitle = lang("Your note", de: "Deine Notiz")
    static let noteRowTitle = lang("Your note", de: "Deine Notiz")
    static let noteEdit = lang("Change it", de: "Ändern")
    static let noteSaved = lang("Saved.", de: "Gespeichert.")

    // MARK: 6. Replay
    static let replayRemember = lang("I remember", de: "Ich erinnere mich")
    static let replayShowAll = lang("Show the whole note", de: "Ganze Notiz zeigen")
}

/// Wording for the "best version" pass of 7 Dec (pages rebuilt from the owner's preferred older
/// mockups). English only, shown with `Text(verbatim:)` while Arabic is parked.
enum BVT {
    // A day
    static let yourNote = lang("Your note", de: "Deine Notiz")
    static let addToNote = lang("Add to this note", de: "Notiz ergänzen")
    static let writeNote = lang("Write a note", de: "Notiz schreiben")
}

extension BVT {
    // Seed box
    static let seedFree = lang("Open from the start", de: "Von Anfang an frei")
    static func seedOpened(_ h: String) -> String { lang("Opened with \(h) given back", de: "Frei ab \(h) Zeitgewinn") }
    static func seedOpensAt(_ h: String, left: String) -> String { lang("Opens at \(h) given back · \(left) to go", de: "Frei ab \(h) Zeitgewinn · noch \(left)") }
    static let seedToday = lang(" · today's seed", de: " · heutiger Samen")
}

extension BVT {
    // Your week
    static let weekTrees = lang("trees", de: "Bäume")
    static let weekGiven = lang("given back", de: "zurück")
    static let weekNotes = lang("notes", de: "Notizen")
    static func weekTreesSpoken(_ n: Int) -> String { lang(n == 1 ? "One tree this week" : "\(n) trees this week", de: n == 1 ? "Ein Baum diese Woche" : "\(n) Bäume diese Woche") }
    static let weekHelped = lang("What helped you most", de: "Was dir am meisten geholfen hat")
    static let weekPlan = lang("One small plan for next week", de: "Ein kleiner Plan für nächste Woche")
    static let weekPlanQuiet = lang("Quiet hours at night", de: "Ruhige Stunden in der Nacht")
    static let weekPlanLock = lang("Make Unlure hard to delete", de: "Unlure schwer löschbar machen")
    static let weekKeep = lang("Keep this plan", de: "Plan behalten")
}

extension BVT {
    // Morning ritual
    static let morningEyebrow = lang("Good morning", de: "Guten Morgen")
    static let morningTitleA = lang("Last night’s tree ", de: "Der Baum der letzten Nacht ")
    static let morningTitleB = lang("is waiting.", de: "wartet.")
    static let morningLift = lang("Lift", de: "Anheben")
}

extension BVT {
    // More
    static let shelfKeepOut = lang("Keep it out", de: "Fernhalten")
    static let shelfTime = lang("Your time", de: "Deine Zeit")
    static let shelfGrow = lang("See it grow", de: "Wachsen sehen")
}

extension BVT {
    // Plus
    static let plusTitleA = lang("Everything, ", de: "Alles, ")
    static let plusTitleB = lang("unlimited.", de: "unbegrenzt.")
    // The hard paywall's line (owner, 10 Dec): protection itself is inside Unlimited.
    static let plusFree = lang("Every layer of protection runs inside Unlimited.", de: "Jede Schutzschicht läuft mit Unlimited.")
}

extension BVT {
    // Use it on the web
    static let webOnSite = lang("On the website", de: "Auf der Website")
    static let webMessages = lang("Messages", de: "Nachrichten")
    static let webSearch = lang("Search and profiles", de: "Suche und Profile")
    static let webStays = lang("Stay open", de: "Bleiben offen")
    static let webFeed = lang("Home feed", de: "Home-Feed")
    static let webFeedSafari = lang("Unlure in Safari can close it", de: "Unlure in Safari kann ihn schließen")
}
