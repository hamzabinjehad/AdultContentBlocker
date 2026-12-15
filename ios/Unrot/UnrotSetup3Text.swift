import Foundation

/// Every word of the iPhone setup (setup v3, prototype v120), in English with German beside it (`lang(_:de:)`).
///
/// Ported from Android's `strings_unrot_setup3.xml` and the few shared strings the setup pages use,
/// changed only where the iPhone really works differently (see the comments marked "iPhone").
/// These are plain Swift strings on purpose: the owner has parked Arabic, and the localization test
/// demands an Arabic twin for every key in Localizable.strings. Show them with `Text(verbatim:)`.
///
/// Page builders: if a page needs a line that is missing here, add it in your own page file as
/// `extension S3T { static let ... }` so two builders never edit this file at once.
enum S3T {
    // MARK: - Shared

    static let brand = "Unlure"
    static let changes = lang("What this changes", de: "Was sich dadurch ändert")
    static let pickSome = lang("Pick one or more.", de: "Wähle eins oder mehr.")
    static let pickOne = lang("Pick one.", de: "Wähle eins.")
    static let onlyPhone = lang("Only this iPhone knows.", de: "Nur dieses iPhone weiß es.")
    static let noScore = lang("No score.", de: "Keine Wertung.")
    static let add = lang("Add", de: "Hinzufügen")
    static let ownWords = lang("＋ My own words", de: "＋ Eigene Worte")
    static let own = lang("＋ My own", de: "＋ Eigenes")
    static let earlier = lang("15 minutes earlier", de: "15 Minuten früher")
    static let later = lang("15 minutes later", de: "15 Minuten später")
    static let pauseCard = "In Unlure"
    static func plantedOn(_ day: String) -> String { lang("Planted \(day)", de: "Gepflanzt am \(day)") }
    static func continueN(_ n: Int) -> String { lang("Continue · \(n) picked", de: "Weiter · \(n) gewählt") }
    static let pickLeast = lang("Pick at least one", de: "Wähle mindestens eins")
    static let quickHint = lang("Go straight to protection", de: "Direkt zum Schutz")
    static let quickApps = lang("Choose apps", de: "Apps wählen")
    static let quickTest = lang("Check your plan", de: "Plan testen")
    static let saveFailedTitle = lang("Rule not saved", de: "Regel nicht gespeichert")
    static let saveRetry = lang("Try saving again", de: "Erneut speichern")
    static let saveEdit = lang("Keep editing", de: "Weiter bearbeiten")
    static let saveLater = lang("Review later", de: "Später prüfen")
    static let shortSetup = lang("Short setup", de: "Kurze Einrichtung")
    static let skip = lang("Skip", de: "Überspringen")
    static let skipForNow = lang("Skip for now", de: "Später")
    static let next = lang("Next", de: "Weiter")
    static let back = lang("Back", de: "Zurück")
    static let and = lang(" and ", de: " und ")
    static let gotIt = lang("Got it", de: "Verstanden")
    static func quote(_ text: String) -> String { lang("“\(text)”", de: "„\(text)“") }
    static func questionCount(_ n: Int, _ of: Int) -> String { lang("Question \(n) of \(of)", de: "Frage \(n) von \(of)") }

    // MARK: - Top bar

    /// The four parts of the guided route, as the top bar names them (11 Dec).
    static let parts = [lang("About you", de: "Über dich"), lang("The cost", de: "Der Preis"),
                        lang("Protection", de: "Schutz"), lang("Your plan", de: "Dein Plan")]
    static func partSpoken(_ n: Int, _ of: Int, _ name: String) -> String { lang("Part \(n) of \(of): \(name)", de: "Teil \(n) von \(of): \(name)") }

    // MARK: - Why we ask (the "?" in the top bar)

    static let whyTitle = lang("Why we ask", de: "Warum wir fragen")
    static let whyPrivate = lang("Your answers stay on this iPhone.", de: "Deine Antworten bleiben auf diesem iPhone.")
    static let whyDemo = lang("So you know exactly what will happen before you switch anything on. Nothing here blocks anything yet.",
                              de: "Damit du genau weißt, was passiert, bevor du irgendetwas einschaltest. Hier wird noch nichts gesperrt.")
    static let whyName = lang("To put your name on your plan and on Unlure’s closed page. Nothing else.",
                              de: "Damit dein Name auf deinem Plan und auf der Sperrseite von Unlure steht. Sonst nichts.")
    static let whyGoals = lang("Each goal suggests a real rule: quiet hours, a breath, a limit or the adult filter. You see and can change every one later.",
                               de: "Jedes Ziel schlägt eine echte Regel vor: Ruhezeiten, einen Atemzug, ein Limit oder den Erwachsenenfilter. Du siehst jede und kannst sie später ändern.")
    static let whyWhen = lang("Your answer sets when quiet hours start, so the apps sleep at the time you actually struggle.",
                              de: "Deine Antwort legt fest, wann die Ruhezeiten beginnen. So schlafen die Apps genau dann, wenn es dir wirklich schwerfällt.")
    static let whyFeel = lang("Your words show in Unlure: on its closed page and in Help now. Hearing your own reason helps more than ours.",
                              de: "Deine Worte erscheinen in Unlure: auf der Sperrseite und unter „Hilfe jetzt“. Dein eigener Grund hilft mehr als unserer.")
    // iPhone: no usage reading, so the starting point is a guess.
    static let whyStart = lang("A starting point makes progress real. It is your own guess, kept on this iPhone and never scored.",
                               de: "Ein Ausgangspunkt macht Fortschritt sichtbar. Es ist deine eigene Schätzung, bleibt auf diesem iPhone und wird nie bewertet.")
    static let whyWhy = lang("These pages use your own answers, and only research with a named source. Nothing here is a score.",
                             de: "Diese Seiten nutzen deine eigenen Antworten und nur Forschung mit genannter Quelle. Nichts hier ist eine Wertung.")
    static let whyInstead = lang("When a page closes, Unlure shows one of these as something to do instead. A next step works better than a stop sign.",
                                 de: "Wenn eine Seite gesperrt wird, zeigt Unlure dir eins davon als Alternative. Ein nächster Schritt hilft mehr als ein Stoppschild.")
    // iPhone: one rule for the whole group, through Screen Time.
    static let whyApps = lang("Only the apps you pick get the rule. Everything else on your iPhone stays exactly as it is.",
                              de: "Nur die Apps, die du wählst, bekommen die Regel. Alles andere auf deinem iPhone bleibt genau, wie es ist.")
    static let whyQuiet = lang("During these hours the apps you picked stay closed. Calls, messages and alarms always work.",
                               de: "In diesen Stunden bleiben die gewählten Apps zu. Anrufe, Nachrichten und Wecker funktionieren immer.")
    static let whyNote = lang("A line written while calm is the strongest thing to read in a weak moment.",
                              de: "Ein Satz, in Ruhe geschrieben, ist das Stärkste, was du in einem schwachen Moment lesen kannst.")
    // iPhone: the three doors are Apple's own switches.
    static let whySwitches = lang("iPhone lets an app close adult content only through these switches. Each one is yours to turn off again.",
                                  de: "Das iPhone lässt eine App Erwachseneninhalte nur über diese Schalter sperren. Du kannst jeden davon jederzeit wieder ausschalten.")
    static let whyNotify = lang("Only a few kinds of notification, never guilt, ads or streak alarms.",
                                de: "Nur wenige Arten von Mitteilungen. Nie Schuldgefühle, Werbung oder Streak-Alarm.")
    static let whyTest = lang("Seeing it work once builds trust faster than any explanation.",
                              de: "Es einmal wirken zu sehen, schafft schneller Vertrauen als jede Erklärung.")
    static let whyHold = lang("Making a small, deliberate promise makes people likelier to keep going. It locks nothing.",
                              de: "Wer sich bewusst ein kleines Versprechen gibt, bleibt eher dran. Es sperrt nichts.")

    // MARK: - Hello

    static let helloSpoken = helloWin
    static let helloBlock = lang("Block", de: "Schluss mit")
    static let helloWin = lang("Win your life back.", de: "Hol dir dein Leben zurück.")
    static let helloSide = lang("A blocker that is on your side.", de: "Eine Sperre, die auf deiner Seite steht.")
    static let helloP1 = lang("Block adult sites, pause distracting apps and make time for what matters.", de: "Sperre Seiten mit Erwachseneninhalten, pausiere Apps und schaffe Zeit für das, was dir wichtig ist.")
    // iPhone: apps can be paused, feeds inside them cannot.
    static let helloP2 = lang("A breath before apps", de: "Ein Atemzug vor Apps")
    static let helloP3 = lang("A tree for every clean day", de: "Ein Baum pro sauberem Tag")
    static let helloGo = lang("Start", de: "Los geht’s")
    static let trust = [lang("Nothing sold", de: "Nichts verkauft"), lang("Private", de: "Privat"), lang("Off any time", de: "Jederzeit aus")]

    // MARK: - What Unlure can see (iPhone lines)

    static let seesTitle = lang("First: see what Unlure can\u{00A0}see.", de: "Zuerst: Sieh, was Unlure sehen\u{00A0}kann.")
    static let seesTitleEm = lang("can\u{00A0}see", de: "sehen\u{00A0}kann")
    static let seesTabs = [lang("A website", de: "Eine Website"), lang("An app", de: "Eine App"), lang("Words on a page", de: "Text auf Seiten")]
    static let seesSite = "some-site.com"
    static let seesApp = lang("Video app", de: "Video-App")
    static let seesRead = lang("Read", de: "Gelesen")
    static let seesNever = lang("Not read", de: "Nicht gelesen")
    static let seesClosed = lang("Off until you turn it on", de: "Aus, bis du es einschaltest")
    static let seesC1 = lang("Safari’s filter checks the site’s name, not the page.", de: "Safaris Filter prüft den Namen der Website, nicht die Seite.")
    static let seesC1Em = lang("the site’s name", de: "den Namen der Website")
    static let seesC2 = lang("Only the apps you pick. Apple hides their names from us. iPhone only says when they pass 10 minutes.",
                             de: "Nur die Apps, die du wählst. Apple verbirgt ihre Namen vor uns. Das iPhone meldet nur, wenn sie 10 Minuten überschreiten.")
    static let seesC2Em = lang("Apple hides their names", de: "Apple verbirgt ihre Namen")
    static let seesC3 = lang("Only if you add Unlure to Safari: it checks a page’s words and pictures, on this iPhone. None are kept.",
                             de: "Nur wenn du Unlure zu Safari hinzufügst: Es prüft Text und Bilder einer Seite, auf diesem iPhone. Nichts wird gespeichert.")
    static let seesC3Em = lang("None are kept", de: "Nichts wird gespeichert")
    static let seesPromises = [lang("Nothing sold, ever", de: "Nie etwas verkauft"), lang("Off until you switch it on", de: "Aus, bis du es einschaltest"),
                               lang("Nothing is sent to us", de: "Nichts wird an uns gesendet")]
    static let seesGo = lang("Good. Let’s begin", de: "Gut. Los geht’s")

    // MARK: - Plant today's seed

    static let plantTitle = lang("Plant today’s seed", de: "Pflanz den Samen von heute")
    static let plantTitleEm = lang("today’s seed", de: "Samen von heute")
    static let plantSub = lang("Every clean day grows one tree.", de: "Aus jedem sauberen Tag wächst ein Baum.")
    static let plantDone = lang("It’s planted.", de: "Er ist gepflanzt.")
    static let plantDoneEm = lang("planted", de: "gepflanzt")
    static let plantDoneSub = lang("Stay clean today, and tonight it is a tree.", de: "Bleib heute sauber, und heute Abend ist er ein Baum.")
    static let plantGo = lang("Plant today’s seed", de: "Samen pflanzen")
    static let plantWatch = lang("Watch it grow", de: "Sieh ihm beim Wachsen zu")
    static func plantDay(_ day: String) -> String { lang("Day 1 · \(day)", de: "Tag 1 · \(day)") }
    static let plantFine = lang("The rest takes about 5 minutes.", de: "Der Rest dauert etwa 5 Minuten.")

    // MARK: - Today's seed (grown)

    static let grownTitle = lang("Today’s seed", de: "Dein Samen von heute")
    static let grownSub = lang("Stay clean today, and tonight it becomes a tree. Tomorrow, a new seed.",
                               de: "Bleib heute sauber, und heute Abend wird er ein Baum. Morgen kommt ein neuer Samen.")
    static let grownHours = [lang("9 am", de: "9 Uhr"), lang("1 pm", de: "13 Uhr"), lang("6 pm", de: "18 Uhr"), lang("tonight", de: "abends")]
    static let grownStages = [lang("Morning seed", de: "Samen am Morgen"), lang("Young tree at 1 pm", de: "Junger Baum um 13 Uhr"),
                              lang("Full tree by 6 pm", de: "Ausgewachsener Baum um 18 Uhr"),
                              lang("Tonight, planted in your forest", de: "Abends in deinen Wald gepflanzt")]

    // MARK: - Name (question 1)

    static let nameTitle = lang("What should we call you?", de: "Wie sollen wir dich nennen?")
    static let nameTitleEm = lang("call", de: "nennen")
    static let nameLabel = lang("First name", de: "Vorname")
    static let namePrivate = lang("Only used on this iPhone.", de: "Wird nur auf diesem iPhone verwendet.")
    static let namePlate = lang("Your name", de: "Dein Name")
    static let nameFoot = lang("Your seed, your name.", de: "Dein Samen, dein Name.")

    // MARK: - Goals (question 2)

    static let goalsTitle = lang("What do you want to stop?", de: "Was willst du stoppen?")
    static let goalsTitleEm = lang("stop", de: "stoppen")
    /// key (what the rest of setup reads), brass object (nil = the 18+ coin), title, what it changes.
    static let goals: [(key: String, art: String?, title: String, change: String)] = [
        ("adult", nil, lang("Adult content", de: "Inhalte ab 18"), lang("Adult content closed first", de: "Erwachseneninhalte zuerst gesperrt")),
        // iPhone: the whole app gets the breath, not only its feed.
        ("less", "obj_phone", lang("Mindless scrolling", de: "Endloses Scrollen"), lang("A breath before the apps you pick", de: "Ein Atemzug vor den Apps, die du wählst")),
        ("evenings", "obj_hourglass", lang("Too much screen time", de: "Zu viel Bildschirmzeit"), lang("A daily limit on the apps you pick", de: "Ein Tageslimit für die Apps, die du wählst")),
        ("sleep", "obj_moon", lang("Staying up too late", de: "Zu spät ins Bett"), lang("Quiet hours at night", de: "Ruhezeiten in der Nacht")),
    ]
    static func goalReact(_ key: String) -> String? {
        ["adult": lang("You’re not alone here.", de: "Damit bist du nicht allein."), "less": lang("They’re built to hook you.", de: "Sie sind gebaut, um dich zu ködern."),
         "evenings": lang("Let’s win it back.", de: "Holen wir sie uns zurück."), "sleep": lang("Better nights ahead.", de: "Bessere Nächte kommen.")][key]
    }

    // MARK: - Tried before (question 3)

    static let triedTitle = lang("Have you tried to cut down before?", de: "Hast du schon mal versucht, davon loszukommen?")
    static let triedTitleEm = lang("before", de: "schon mal")
    static let tried: [(key: String, title: String, change: String)] = [
        ("first", lang("This is my first try", de: "Das ist mein erster Versuch"), lang("A gentle start: a breath before your apps.", de: "Ein sanfter Start: ein Atemzug vor deinen Apps.")),
        // iPhone: one rule for the group, so "few" keeps the breath and "many" closes the apps.
        ("few", lang("A few times", de: "Ein paar Mal"), lang("A steady start: a breath first, every time.", de: "Ein stetiger Start: erst ein Atemzug, jedes Mal.")),
        ("many", lang("Many times", de: "Schon oft"), lang("A firm start: the apps close. You can soften it any time.", de: "Ein fester Start: Die Apps bleiben zu. Du kannst es jederzeit lockern.")),
    ]

    // MARK: - When (question 4)

    static let whenTitle = lang("When is it hardest to stop?", de: "Wann fällt es dir am schwersten?")
    static let whenTitleEm = lang("hardest", de: "am schwersten")
    static let when: [(key: String, art: String, title: String)] = [
        ("night", "obj_moon", lang("Late at night, in bed", de: "Spätabends im Bett")),
        ("morning", "obj_bed", lang("First thing in the morning", de: "Gleich nach dem Aufwachen")),
        ("bored", "obj_hourglass", lang("When I’m bored", de: "Wenn mir langweilig ist")),
        ("stressed", "obj_heart", lang("When I’m stressed or lonely", de: "Wenn ich gestresst oder einsam bin")),
        ("between", "obj_briefcase", lang("Between tasks at work or school", de: "Zwischendurch bei Arbeit oder Schule")),
    ]
    static func whenQuiet(_ start: String, _ end: String) -> String { lang("Quiet hours \(start)–\(end)", de: "Ruhezeiten \(start)–\(end)") }
    static let whenBreath = lang("A breath before your apps", de: "Ein Atemzug vor deinen Apps")
    static let whenHelp = lang("Help now, for hard moments", de: "„Hilfe jetzt“ für schwere Momente")
    static func whenReact(_ key: String) -> String? {
        ["night": lang("The most common one.", de: "Das ist am häufigsten."), "morning": lang("Mornings deserve better.", de: "Deine Morgen verdienen mehr."),
         "bored": lang("Boredom is fine. Feeds aren’t.", de: "Langeweile ist okay. Feeds nicht."),
         "stressed": lang("We’ll be gentle then.", de: "Dann gehen wir es sanft an."), "between": lang("Small gaps add up.", de: "Kleine Lücken summieren sich.")][key]
    }

    // MARK: - Sleep (question 5)

    static let sleepTitle = lang("When do you want to be asleep?", de: "Wann willst du schlafen?")
    static func sleepTitleName(_ name: String) -> String { lang("\(name), when do you want to be asleep?", de: "\(name), wann willst du schlafen?") }
    static let sleepTitleEm = lang("asleep", de: "schlafen")
    static let sleepBed = lang("Asleep by", de: "Schlafen um")
    static let sleepWake = lang("Up at", de: "Aufstehen um")
    static func sleepLength(_ minutes: Int) -> String {
        minutes % 60 == 0
            ? lang("\(minutes / 60) h of sleep", de: "\(minutes / 60) Std. Schlaf")
            : lang("\(minutes / 60) h \(minutes % 60) m of sleep", de: "\(minutes / 60) Std. \(minutes % 60) Min. Schlaf")
    }
    // iPhone: the apps you pick go quiet, not "feeds".
    static func sleepQuiet(_ time: String) -> String { lang("Your apps go quiet at \(time)", de: "Deine Apps werden um \(time) still") }
    static func sleepDay(_ time: String) -> String { lang("They open again at \(time)", de: "Um \(time) sind sie wieder offen") }
    static let sleepGo = lang("That’s my night", de: "So sieht meine Nacht aus")

    // MARK: - Feel (question 6)

    static let feelTitle = lang("How do you feel after a long scroll?", de: "Wie fühlst du dich nach langem Scrollen?")
    static let feelTitleEm = lang("long scroll", de: "langem Scrollen")
    /// key, brass object, chip title, the word used in a sentence ("It leaves you ...").
    static let feel: [(key: String, art: String, title: String, word: String)] = [
        ("tired", "obj_moon", lang("Tired", de: "Müde"), lang("tired", de: "müde")),
        ("guilty", "obj_drop", lang("Guilty", de: "Schuldig"), lang("guilty", de: "schuldig")),
        ("behind", "obj_hourglass", lang("Behind on things", de: "Abgehängt"), lang("behind on things", de: "abgehängt")),
        ("anxious", "obj_wave", lang("Anxious", de: "Unruhig"), lang("anxious", de: "unruhig")),
        ("numb", "obj_dial", lang("Numb", de: "Leer"), lang("numb", de: "leer")),
        ("lonely", "obj_broken", lang("Lonely", de: "Einsam"), lang("lonely", de: "einsam")),
        ("fine", "obj_sun", lang("Honestly fine", de: "Eigentlich gut"), ""),
    ]
    static let feelOwnHint = lang("Like “empty” or “wired”", de: "Z. B. „ausgelaugt“ oder „aufgedreht“")
    static func feelPause(_ words: String) -> String { lang("Remember: it leaves you \(words).", de: "Denk dran: Danach fühlst du dich \(words).") }
    static let feelPauseEmpty = lang("Pick how it leaves you", de: "Wähle, wie du dich danach fühlst")
    static func feelReact(_ key: String) -> String? {
        ["tired": lang("That’s the feed, not you.", de: "Das ist der Feed, nicht du."), "guilty": lang("No guilt here.", de: "Hier gibt’s keine Schuld."),
         "behind": lang("We’ll fix that.", de: "Das kriegen wir hin."),
         "anxious": lang("Let’s calm it down.", de: "Bringen wir Ruhe rein."), "numb": lang("Feeling comes back.", de: "Das Gefühl kommt zurück."),
         "lonely": lang("People over feeds.", de: "Menschen statt Feeds."),
         "fine": lang("Good. Let’s keep it.", de: "Gut. Lass es uns so halten.")][key]
    }

    // MARK: - Instead (question 7)

    static let insteadTitle = lang("What would you rather do?", de: "Was würdest du lieber tun?")
    static let insteadTitleEm = lang("rather", de: "lieber")
    static let insteadSub = lang("We’ll show it when a page closes.", de: "Wir zeigen es dir, wenn eine Seite gesperrt wird.")
    static let insteadOwnHint = lang("Like “play guitar”", de: "Z. B. „Gitarre spielen“")
    static let insteadPauseEmpty = lang("Pick what you would rather do", de: "Wähle, was du lieber machen willst")
    static let lastQuestion = lang("Last question about you.", de: "Letzte Frage zu dir.")
    static let ownIcon = lang("Pick an icon", de: "Symbol wählen")
    /// key, brass object, chip title, the action in a sentence, what it gives back.
    static let instead: [(key: String, art: String, title: String, action: String, back: String)] = [
        ("sleep", "obj_moon", lang("Sleep", de: "Schlafen"), lang("go to sleep", de: "schlafen gehen"), lang("An extra hour of sleep, every night", de: "Jede Nacht eine Stunde mehr Schlaf")),
        ("read", "obj_book", lang("Read", de: "Lesen"), lang("read 10 pages", de: "10 Seiten lesen"), lang("A book or more a month", de: "Ein Buch oder mehr im Monat")),
        ("train", "obj_bolt", lang("Train", de: "Sport"), lang("do 10 push-ups", de: "10 Liegestütze machen"), lang("A workout most days", de: "An den meisten Tagen ein Workout")),
        ("friends", "obj_heart", lang("See friends", de: "Freunde treffen"), lang("text a friend", de: "Freunden schreiben"), lang("A dinner with friends every week", de: "Jede Woche ein Essen mit Freunden")),
        ("study", "obj_notebook", lang("Study", de: "Lernen"), lang("open your notes", de: "meine Notizen aufschlagen"), lang("A new skill by summer", de: "Bis zum Sommer etwas Neues können")),
        ("make", "obj_pencil", lang("Make something", de: "Etwas erschaffen"), lang("make something for 10 minutes", de: "10 Minuten an etwas Eigenem arbeiten"), lang("A real project, finished", de: "Ein echtes Projekt, fertig")),
        ("outside", "obj_map", lang("Go outside", de: "Rausgehen"), lang("step outside", de: "rausgehen"), lang("A walk every day", de: "Jeden Tag ein Spaziergang")),
        ("family", "obj_chat", lang("Call family", de: "Familie anrufen"), lang("call family", de: "meine Familie anrufen"), lang("A call home every day", de: "Jeden Tag ein Anruf zu Hause")),
    ]
    static func insteadReact(_ key: String) -> String? {
        ["sleep": lang("Great choice.", de: "Gute Wahl."), "read": lang("10 pages a night adds up.", de: "10 Seiten pro Abend summieren sich."),
         "train": lang("Strong pick.", de: "Starke Wahl."), "friends": lang("The best one.", de: "Die beste."),
         "study": lang("Future you says thanks.", de: "Dein künftiges Ich sagt Danke."), "make": lang("Love that.", de: "Klasse."),
         "outside": lang("Sun beats screens.", de: "Sonne schlägt Bildschirm."), "family": lang("They’ll love it.", de: "Sie werden sich freuen.")][key]
    }
    static let ownAddedReact = lang("Love that.", de: "Klasse.")

    // MARK: - Here is where to start (answers)

    static let answersTitle = lang("Here is where to start.", de: "Hier fängst du an.")
    static let answersTitleEm = lang("start", de: "fängst du an")
    static let answersAdded = lang("Added to your plan", de: "Zu deinem Plan hinzugefügt")
    static func anAsleep(_ time: String) -> String { lang("Asleep by \(time)", de: "Schlafen um \(time)") }
    // iPhone: the picked apps go quiet.
    static func anAsleepBody(_ time: String) -> String { lang("Your apps quiet from \(time).", de: "Deine Apps sind ab \(time) still.") }
    static let anNights = lang("Nights are the hardest", de: "Nachts ist es am schwersten")
    static let anMornings = lang("You want your mornings", de: "Du willst deine Morgen zurück")
    static func anQuiet(_ start: String, _ end: String) -> String { lang("Quiet \(start)–\(end).", de: "Ruhe \(start)–\(end).") }
    static let anAdult = lang("Adult content", de: "Erwachseneninhalte")
    static let anAdultBody = lang("Closed first.", de: "Zuerst gesperrt.")
    static let anBored = lang("Boredom is when it hooks you", de: "Bei Langeweile hat es dich am Haken")
    static let anStressed = lang("Stress is when it hooks you", de: "Bei Stress hat es dich am Haken")
    static let anBetween = lang("The in-between moments hook you", de: "Die Momente zwischendurch ködern dich")
    static let anAny = lang("Every time you reach for it", de: "Bei jedem Griff danach")
    static let anBreath = lang("A breath before your apps.", de: "Ein Atemzug vor deinen Apps.")
    static let anMany = lang("You have tried many times", de: "Du hast es schon oft versucht")
    static let anManyBody = lang("A firm start: the apps close.", de: "Ein fester Start: Die Apps bleiben zu.")
    static let anFew = lang("You have tried before", de: "Du hast es schon versucht")
    static let anFewBody = lang("A steady start: a breath first.", de: "Ein stetiger Start: erst ein Atemzug.")
    static let answersGo = lang("Start me there", de: "So fang ich an")

    // MARK: - Your starting point (iPhone: a guess only, never measured)

    static let startTitle = lang("Your starting point", de: "Dein Ausgangspunkt")
    static let startTitleEm = lang("starting point", de: "Ausgangspunkt")
    static let startSub = lang("A guess is enough to begin.", de: "Eine Schätzung reicht für den Anfang.")
    static let startAbout = lang("About", de: "Etwa")
    static func startHours(_ minutes: Int) -> String {
        minutes % 60 == 0
            ? lang("\(minutes / 60) h", de: "\(minutes / 60) Std.")
            : lang("\(minutes / 60) h \(minutes % 60) m", de: "\(minutes / 60) Std. \(minutes % 60) Min.")
    }
    static func startAboutDay(_ time: String) -> String { lang("About \(time) a day", de: "Etwa \(time) am Tag") }
    static let startDay = lang("a day in feeds and short videos", de: "am Tag in Feeds und Kurzvideos")
    static let startSlider = lang("Hours a day in feeds", de: "Stunden am Tag in Feeds")
    static let startDays = lang("days of this year", de: "Tage dieses Jahres")
    static let startPrivate = lang("No score. Nothing is compared with anyone.", de: "Keine Wertung. Nichts wird mit anderen verglichen.")
    static let startGo = lang("That’s my day", de: "So sieht mein Tag aus")
    static let startGot = lang("Got it.", de: "Verstanden.")

    // MARK: - The year

    static let yearEyebrow = lang("What it adds up to", de: "Was da zusammenkommt")
    static func yearLead(_ time: String) -> String { lang("About \(time) a day is", de: "Etwa \(time) am Tag sind") }
    static func yearLeadNamed(_ name: String, _ time: String) -> String { lang("\(name), about \(time) a day is", de: "\(name), etwa \(time) am Tag sind") }
    static let yearDays = lang("days a year", de: "Tage im Jahr")
    static let yearEach = lang("Each dot is one day of your year.", de: "Jeder Punkt ist ein Tag deines Jahres.")
    static let yearLost = lang("days lost to feeds", de: "Tage an Feeds verloren")
    static let yearBack = lang("back if you halve it", de: "zurück, wenn du halbierst")
    static func yearSpoken(_ lead: String, _ days: Int, _ back: Int) -> String {
        lang("\(lead) \(days) days a year. \(back) back if you halve it.", de: "\(lead) \(days) Tage im Jahr. \(back) zurück, wenn du halbierst.")
    }
    static let yearGo = lang("What does it do to me?", de: "Was macht das mit mir?")

    // MARK: - What it does to you (cost, one effect at a time)

    static let costEye = lang("What it does to you", de: "Was es mit dir macht")
    static let costYours = lang("· yours", de: "· deins")
    /// tab, headline, gold words, body, source.
    static let costAdult = (tab: lang("Adult content", de: "Erwachseneninhalte"),
                            head: lang("It pulls you back, more than you want.", de: "Es zieht dich zurück, mehr als du willst."),
                            em: lang("It pulls", de: "Es zieht"),
                            body: lang("For some people it becomes hard to stop.", de: "Manchen fällt es irgendwann schwer, aufzuhören."),
                            source: lang("Compulsive sexual behaviour disorder, WHO ICD-11, 6C72", de: "Zwanghafte sexuelle Verhaltensstörung, WHO ICD-11, 6C72"))
    static let costFocus = (tab: lang("Focus", de: "Fokus"), head: lang("It breaks your focus.", de: "Es zerstört deinen Fokus."),
                            em: lang("It breaks", de: "Es zerstört"),
                            body: lang("People who switched media the most were worse at ignoring distractions.",
                                       de: "Wer am meisten zwischen Medien wechselte, konnte Ablenkungen schlechter ausblenden."),
                            source: "Ophir, Nass & Wagner, PNAS 2009")
    static let costSleep = (tab: lang("Sleep", de: "Schlaf"), head: lang("It steals your sleep.", de: "Es raubt dir den Schlaf."),
                            em: lang("It steals", de: "Es raubt"),
                            body: lang("More screen time went with later, shorter sleep.", de: "Mehr Bildschirmzeit ging mit späterem, kürzerem Schlaf einher."),
                            source: "Hale & Guan, Sleep Medicine Reviews 2015")
    static let costMood = (tab: lang("Mood", de: "Stimmung"), head: lang("It leaves you feeling worse.", de: "Danach fühlst du dich schlechter."),
                           em: lang("It leaves", de: "Danach"),
                           body: lang("Students who cut to 30 minutes a day felt less lonely and low.",
                                      de: "Studierende, die auf 30 Minuten am Tag reduzierten, fühlten sich weniger einsam und niedergeschlagen."),
                           source: "Hunt et al., J. Social and Clinical Psychology 2018")
    static func costMoodOwn(_ words: String) -> String { lang("It leaves you \(words).", de: "Danach fühlst du dich \(words).") }
    static let costGo = lang("Why is it so hard?", de: "Warum ist es so schwer?")

    // MARK: - Four tricks

    static let trTitle = lang("Feeds use four tricks.", de: "Feeds nutzen vier Tricks.")
    static let trTitleEm = lang("four tricks", de: "vier Tricks")
    static let trTabs = [lang("Scroll", de: "Scrollen"), lang("Rewards", de: "Belohnung"), "Autoplay", lang("Alerts", de: "Hinweise")]
    static let trFelt = lang("felt", de: "erlebt")
    static let trPrompts = [lang("Scroll it. Try to reach the end.", de: "Scroll. Versuch, ans Ende zu kommen."),
                            lang("Refresh. Do it a few times.", de: "Aktualisiere. Ein paar Mal."),
                            lang("Do nothing. Count what you chose.", de: "Tu nichts. Zähl, was du ausgewählt hast."),
                            lang("Clear the red dot. See how long it stays quiet.", de: "Lösch den roten Punkt. Schau, wie lange Ruhe ist.")]
    static let trBodies = [lang("There is no end. So nothing tells you to stop.", de: "Es gibt kein Ende. Also sagt dir nichts, wann Schluss ist."),
                           lang("Mostly nothing. Sometimes a prize. That gap is what hooks you.",
                                de: "Meistens nichts. Manchmal ein Gewinn. Genau diese Lücke hält dich am Haken."),
                           lang("The next one starts before you decide.", de: "Das nächste startet, bevor du entscheidest."),
                           lang("It is built to call you back.", de: "Er ist dafür gebaut, dich zurückzuholen.")]
    static func trLearnedScroll(_ posts: Int) -> String {
        lang("\(posts) posts, and it made more. It never ends.", de: "\(posts) Posts, und es kamen immer neue. Es endet nie.")
    }
    static func trLearnedRewards(_ pulls: Int, _ prizes: Int) -> String {
        lang("\(pulls) pulls for \(prizes) \(prizes == 1 ? "prize" : "prizes"). You kept pulling anyway.",
             de: "\(pulls)-mal gezogen für \(prizes) \(prizes == 1 ? "Gewinn" : "Gewinne"). Du hast trotzdem weitergemacht.")
    }
    static func trLearnedAutoplay(_ n: Int) -> String {
        lang("\(n) videos started. You chose none of them.", de: n == 1 ? "1 Video gestartet. Du hast es nicht gewählt." : "\(n) Videos gestartet. Du hast keins davon gewählt.")
    }
    static func trLearnedAlerts(_ n: Int) -> String {
        lang("You cleared it \(n) times. It came back every time.", de: n == 1 ? "Einmal gelöscht. Er kam zurück." : "\(n)-mal gelöscht. Er kam jedes Mal zurück.")
    }
    static let trFine = lang("It’s design, not you.", de: "Das ist Design, nicht du.")
    static let trNext = lang("Next trick", de: "Nächster Trick")
    static let trDone = lang("I see the tricks", de: "Ich durchschaue die Tricks")
    static let trPrev = lang("Previous trick", de: "Vorheriger Trick")
    static let trCaptions = [lang("Wait for the end…", de: "Wart aufs Ende…"), lang("Part 3 of 9", de: "Teil 3 von 9"),
                             lang("You won’t believe this", de: "Das glaubst du nicht"), lang("Watch till the end", de: "Schau bis zum Ende"),
                             lang("Nobody talks about this", de: "Keiner redet darüber"), lang("Save this for later", de: "Speicher dir das")]
    static func trPassed(_ n: Int) -> String { n == 1 ? lang("1 post passed", de: "1 Post vorbei") : lang("\(n) posts passed", de: "\(n) Posts vorbei") }
    static let trNoEnd = lang("the end: not found", de: "das Ende: nicht gefunden")
    static let trNoEnd2 = lang("still no end", de: "immer noch kein Ende")
    static let trNothing = lang("Nothing yet", de: "Noch nichts")
    static let trLose = lang("Nothing new", de: "Nichts Neues")
    static let trLose2 = lang("You’re all caught up", de: "Du bist auf dem neuesten Stand")
    static let trWins = [lang("12 new likes", de: "12 neue Likes"), lang("Someone followed you", de: "Jemand folgt dir jetzt"),
                         lang("Your post is taking off", de: "Dein Post geht ab")]
    static let trRefresh = lang("Refresh", de: "Aktualisieren")
    static func trPulls(_ pulls: Int, _ prizes: Int) -> String {
        lang("\(pulls) pulls · \(prizes) prizes", de: "\(pulls)-mal gezogen · \(prizes) \(prizes == 1 ? "Gewinn" : "Gewinne")")
    }
    static func trVideo(_ n: Int) -> String { "Video \(n)" }
    static func trNextIn(_ s: Int) -> String { lang("Next in \(s)", de: "Weiter in \(s)") }
    static let trCancel = lang("cancel", de: "abbrechen")
    static func trStarted(_ n: Int) -> String {
        lang("\(n) started by themselves · 0 chosen by you", de: "\(n) von selbst gestartet · 0 von dir gewählt")
    }
    static let trWaits = lang("It only waits. It starts again.", de: "Es wartet nur. Dann startet es wieder.")
    static let trBait = [lang("Someone you may know just posted", de: "Jemand, den du kennen könntest, hat gerade gepostet"),
                         lang("You have 1 new like", de: "Du hast 1 neues Like"), lang("See what you missed today", de: "Sieh, was du heute verpasst hast"),
                         lang("3 people viewed your profile", de: "3 Leute haben dein Profil angesehen"), lang("It’s been a while…", de: "Lange nicht gesehen…")]
    static let trFeedNow = lang("Feed · now", de: "Feed · jetzt")
    static let trClear = lang("Clear the alert", de: "Hinweis löschen")
    static func trCleared(_ n: Int) -> String {
        n == 1 ? lang("Cleared 1 time. It is back.", de: "Einmal gelöscht. Er ist wieder da.")
            : lang("Cleared \(n) times. It is back.", de: "\(n)-mal gelöscht. Er ist wieder da.")
    }
    static func trQuiet(_ s: String) -> String { lang("Quiet for \(s) s", de: "\(s) Sek. Ruhe") }

    // MARK: - It's not your willpower (hard)

    static let hard1 = lang("It’s not your willpower.", de: "Es liegt nicht an deiner Willenskraft.")
    static let hard2a = lang("It’s ", de: "Es ist ")
    static let hard2b = lang("design", de: "Design")
    static let hard3a = lang("Whole teams test every swipe to keep you ", de: "Ganze Teams testen jeden Swipe, damit du ")
    static let hard3b = lang("lured", de: "hängen bleibst")
    static let hard4 = lang("You were never weak. You were outnumbered.", de: "Du warst nie schwach. Du warst nur in der Unterzahl.")
    /// The last line set as two balanced lines.
    static let hard4a = lang("You were never weak.", de: "Du warst nie schwach.")
    static let hard4b = lang("You were outnumbered.", de: "Du warst nur in der Unterzahl.")

    // MARK: - Unlure (the name)

    static let unlureSpoken = "Unlure"
    static let unlureA1 = lang("A lure is bait with a hook.", de: "Ein Lure ist ein Köder mit Haken.")
    static let unlureA2 = lang("Feeds are built as lures.", de: "Feeds sind als Köder gebaut.")
    static let unlureB1 = lang("Unlure takes the hook out.", de: "Unlure zieht den Haken raus.")
    // iPhone: apps are paused, not their feeds.
    static let unlureB2 = lang("Adult content closed. Apps paused.\nYour time back.",
                               de: "Erwachseneninhalte gesperrt. Apps pausiert.\nDeine Zeit zurück.")
    static let unlureGo = lang("Close the door", de: "Schließ die Tür")

    // MARK: - Close the door to adult content (switches, iPhone: three doors)

    static let swTitle = lang("First, close the door to adult content.", de: "Schließ zuerst die Tür zu Erwachseneninhalten.")
    static let swTitleEm = lang("adult content", de: "Erwachseneninhalten")
    static let swDone = lang("The door is closed. You are protected.", de: "Die Tür ist zu. Du bist geschützt.")
    static let swDoneEm = lang("You are protected.", de: "Du bist geschützt.")
    static func swRing(_ n: Int) -> String { lang("\(n) of 3 switches on", de: "\(n) von 3 Schaltern an") }
    static func swLeft(_ n: Int) -> String {
        n == 1 ? lang("1 switch left. About 20 seconds.", de: "Noch 1 Schalter. Etwa 20 Sekunden.")
            : lang("\(n) switches left. About a minute.", de: "Noch \(n) Schalter. Etwa eine Minute.")
    }
    static func swCount(_ n: Int) -> String { lang("\(n) of 3 closed", de: "\(n) von 3 zu") }
    static let swClosed = lang("The door is closed", de: "Die Tür ist zu")
    static let swSoFar = lang("Protected so far", de: "Bisher geschützt")
    static let swProtected = lang("You are protected", de: "Du bist geschützt")
    // iPhone: the list's real size comes from ProtectionController.listCount; never a fixed number.
    static func swFineNone(_ count: String) -> String {
        lang("\(count) adult sites are on the list. Nothing is closed yet.", de: "\(count) Erwachsenenseiten stehen auf der Liste. Noch ist nichts gesperrt.")
    }
    static let swFineSome = lang("Finish the rest later in Protect.", de: "Den Rest erledigst du später unter „Schutz“.")
    static func swFineAll(_ count: String) -> String {
        lang("Checked just now · \(count) adult sites on the list", de: "Gerade geprüft · \(count) Erwachsenenseiten auf der Liste")
    }
    static let swFoot = lang("Each one is yours to turn off again in Protect.", de: "Du kannst jeden unter „Schutz“ wieder ausschalten.")
    static let swOnReact = lang("On. One less door.", de: "An. Eine Tür weniger.")
    static let off = lang("Off", de: "Aus")
    static let on = lang("On", de: "An")
    static let turnOn = lang("Turn on", de: "Einschalten")
    /// The three doors on iPhone, in order: Safari's blockers, Screen Time, Unlure in Safari.
    static let doors: [(art: String, title: String, line: String)] = [
        ("obj_globe", lang("Safari’s blockers", de: "Safari-Sperren"),
         lang("Adult sites close in Safari. Switched on in Settings.", de: "Erwachsenenseiten werden in Safari gesperrt. Eingeschaltet in den Einstellungen.")),
        ("obj_hourglass", lang("Screen Time", de: "Bildschirmzeit"),
         lang("Apple’s adult filter, and the right to pause apps.", de: "Apples Erwachsenenfilter und das Recht, Apps zu pausieren.")),
        ("obj_eye", lang("Unlure in Safari", de: "Unlure in Safari"),
         lang("Checks a page’s words and pictures, on this iPhone.", de: "Prüft Text und Bilder einer Seite, auf diesem iPhone.")),
    ]
    // The sheet before each door: what iPhone will show, then the way there.
    static let doorEyebrow = lang("The iPhone screen you’ll see", de: "Diesen iPhone-Bildschirm siehst du")
    static let doorSafariTitle = lang("Settings › Apps › Safari › Extensions", de: "Einstellungen › Apps › Safari › Erweiterungen")
    static let doorSafariLine = lang("In Settings, go to Apps › Safari › Extensions. Turn on each Unlure blocker, then come back.",
                                     de: "Geh in den Einstellungen zu Apps › Safari › Erweiterungen. Schalte jede Unlure-Sperre ein und komm dann zurück.")
    static let doorScreenTimeTitle = lang("Screen Time", de: "Bildschirmzeit")
    static let doorScreenTimeLine = lang("Tap Continue, then confirm it is you.", de: "Tippe auf „Fortfahren“ und bestätige dann, dass du es bist.")
    static let doorWebTitle = lang("Add Unlure to Safari", de: "Unlure zu Safari hinzufügen")
    static let doorWebLine = lang("Allow it on every website, then come back.", de: "Erlaube es auf allen Websites und komm dann zurück.")
    static let doorOpen = lang("Open it", de: "Öffnen")
    static let doorNotNow = lang("Not now", de: "Nicht jetzt")

    // MARK: - Every hook, cut (solve)

    static let solveTitle = lang("Every hook, cut.", de: "Jeder Haken, gekappt.")
    static let solveTitleEm = lang("hook", de: "Haken")
    // iPhone: an app can be paused or closed as a whole; its feed cannot be closed alone.
    static let solve: [(hook: String, answer: String)] = [
        (lang("Endless feeds", de: "Endlose Feeds"), lang("The app asks first.", de: "Die App fragt erst.")),
        (lang("Opening on autopilot", de: "Öffnen auf Autopilot"), lang("A breath first.", de: "Erst ein Atemzug.")),
        (lang("Late-night scrolling", de: "Scrollen spät in der Nacht"), lang("Quiet hours.", de: "Ruhezeiten.")),
        (lang("Minutes become hours", de: "Aus Minuten werden Stunden"), lang("Daily limits.", de: "Tageslimits.")),
        (lang("Adult content, one tap away", de: "Erwachseneninhalte, einen Tipp entfernt"), lang("Closed.", de: "Gesperrt.")),
    ]
    static let solveGo = lang("Let’s cut them", de: "Kappen wir sie")

    // MARK: - The glass (iPhone: over the app, not only its feed)

    static let glTitle = lang("Put the glass over it.", de: "Stülp das Glas darüber.")
    static let glTitleEm = lang("over it", de: "darüber")
    static let glBody = lang("Pull the glass down over the app.", de: "Zieh das Glas über die App.")
    static let glPull = lang("Pull down", de: "Runterziehen")
    static let glDoneTitle = lang("It stops. You are still here.", de: "Es hört auf. Du bist noch da.")
    static let glDoneEm = lang("You are still here.", de: "Du bist noch da.")
    static let glDoneBody = lang("The app asks first. You decide.", de: "Die App fragt erst. Du entscheidest.")
    static let glClosed = lang("Paused", de: "Pausiert")
    static let glCaptions = [lang("Wait for the end…", de: "Wart aufs Ende…"), lang("Part 3 of 9", de: "Teil 3 von 9"),
                             lang("You won’t believe this", de: "Das glaubst du nicht"), lang("Watch till the end", de: "Schau bis zum Ende"),
                             lang("Day 47 of trying", de: "Tag 47 meines Versuchs"), lang("Follow for part 2", de: "Folg mir für Teil 2")]
    static let glFollowing = lang("Following", de: "Folge ich")
    static let glForYou = lang("For You", de: "Für dich")
    static let glShare = lang("Share", de: "Teilen")
    static let glGo = lang("That is what I want", de: "Genau das will ich")

    // MARK: - An urge is a wave

    static let waveTitle = lang("An urge is a wave.", de: "Ein Drang ist eine Welle.")
    static let waveTitleEm = lang("wave", de: "Welle")
    static let waveReplay = lang("Play the wave again", de: "Welle noch mal abspielen")
    static let wavePhases = [lang("Rises", de: "Steigt"), lang("Peaks", de: "Höhepunkt"), lang("Passes", de: "Vergeht")]
    static let waveSays = [lang("It rises.", de: "Er steigt."), lang("It peaks.", de: "Er erreicht den Höhepunkt."), lang("It passes.", de: "Er vergeht.")]
    static let waveEnd = lang("Wait, and it passes.", de: "Warte, und er vergeht.")
    static let waveEndEm = lang("passes", de: "vergeht")
    static let waveSub = lang("You don’t have to obey it.", de: "Du musst ihm nicht folgen.")
    static let waveFine = lang("Urge surfing (Marlatt). Most urges pass within minutes.",
                               de: "Urge Surfing (Marlatt). Die meisten Impulse vergehen innerhalb von Minuten.")
    static let waveFineAgain = lang("Tap the wave to feel it again.", de: "Tipp auf die Welle, um sie noch mal zu spüren.")

    // MARK: - The three films (iPhone)

    /// Film 1: an adult page closes in Safari (the extension's closed page).
    static let film0Title = lang("An adult page opens.\nIt closes before it loads.", de: "Eine Erwachsenenseite öffnet sich.\nSie wird gesperrt, bevor sie lädt.")
    static let film0Em = lang("closes", de: "gesperrt")
    static let film0Bar = lang("a page in Safari", de: "eine Seite in Safari")
    static let film0Closed = lang("This page stays closed.", de: "Diese Seite bleibt gesperrt.")
    static let film0Wave = lang("The urge is real, and it is a wave.", de: "Der Drang ist echt, und er ist eine Welle.")
    static let film0Go = lang("That is what I need", de: "Genau das brauche ich")
    /// Film 2: an app you picked asks first (the Screen Time shield, drawn).
    static let film1Title = lang("You open an app you picked. It asks first.", de: "Du öffnest eine gewählte App. Sie fragt erst.")
    static let film1Em = lang("asks first", de: "fragt erst")
    static func film1Tap(_ app: String) -> String { lang("You tap \(app)", de: "Du tippst auf \(app)") }
    static let film1Go = lang("I will walk away", de: "Ich gehe weg")
    /// Film 3: a breath first (the 10-second ring in Unlure).
    static let film2Title = lang("A breath first.", de: "Erst ein Atemzug.")
    static let film2Em = lang("breath", de: "Atemzug")
    static let film2Go = lang("Show me the trees", de: "Zeig mir die Bäume")
    static let filmProtected = lang("Protected", de: "Geschützt")
    static let filmSaved = lang("Nothing saved about what it was.", de: "Nichts darüber gespeichert, was es war.")
    static let filmSavedSub = lang("No history, no screenshot, no list.", de: "Kein Verlauf, kein Screenshot, keine Liste.")
    static let sampleApp = lang("Video app", de: "Video-App")
    // The real iPhone shield and pause (ios/HisnShieldConfig, ios/Hisn/PauseRuleGrantView.swift).
    static let shieldTitle = lang("Is this important?", de: "Ist das wichtig?")
    static func shieldSub(_ app: String, _ left: Int, _ of: Int) -> String {
        lang("\(app) · \(left) of \(of) opens left today", de: "\(app) · heute noch \(left) von \(of) Öffnungen")
    }
    static let shieldClose = lang("Close", de: "Schließen")
    static let shieldPause = lang("Pause first", de: "Erst Pause")
    static let pauseRingTitle = lang("Pause before opening", de: "Pause vor dem Öffnen")
    static func pauseOpenFor(_ minutes: Int) -> String { lang("Open for \(minutes) minutes", de: "\(minutes) Minuten öffnen") }
    static let pauseKeepClosed = lang("Keep it closed", de: "Geschlossen lassen")
    static let quietShieldTitle = lang("Quiet hours", de: "Ruhezeiten")
    static let quietShieldSub = lang("This app is shielded during your quiet-hours window.", de: "Diese App ist während deiner Ruhezeiten gesperrt.")

    // MARK: - A tree for every clean day (lives)

    static let livesTitle = lang("A tree for every clean day.", de: "Ein Baum für jeden sauberen Tag.")
    static let livesSeed = lang("Morning seed", de: "Morgens: Samen")
    static func livesYoung(_ time: String) -> String { lang("\(time) young tree", de: "\(time): junger Baum") }
    static func livesFull(_ time: String) -> String { lang("\(time) full tree", de: "\(time): ausgewachsen") }
    static let livesPlanted = lang("Tonight planted", de: "Abends gepflanzt")
    static let livesMark = lang("clean day", de: "sauberer Tag")
    static let livesDry = lang("A slip dries that day’s tree", de: "Ein Ausrutscher lässt den Baum des Tages vertrocknen")
    static let livesDrySub = lang("Only that one.", de: "Nur diesen einen.")
    static let livesSeal = lang("A closed page cracks the glass", de: "Eine gesperrte Seite bringt das Glas zum Springen")
    static let livesSealSub = lang("A breath seals it.", de: "Ein Atemzug kittet es.")
    static let livesGrows = lang("Your forest only grows", de: "Dein Wald wächst nur")
    static func livesGrowsBody(_ days: Int) -> String {
        lang("\(days) clean days in a row grow a great tree.", de: "\(days) saubere Tage in Folge lassen einen großen Baum wachsen.")
    }
    static let livesArt = lang("A seed in the morning, a young tree at midday, a full tree by evening, planted at night",
                               de: "Morgens ein Samen, mittags ein junger Baum, abends ein ausgewachsener Baum, nachts gepflanzt")
    static let livesGo = lang("I want that", de: "Das will ich")

    // MARK: - The first weeks (expect)

    static let expectTitle = lang("The first weeks, honestly.", de: "Die ersten Wochen, ganz ehrlich.")
    static let expectTitleEm = lang("honestly", de: "ganz ehrlich")
    static let expectBody = lang("What many people notice, counted in trees. Yours may differ.",
                                 de: "Was viele bemerken, in Bäumen gezählt. Bei dir kann es anders sein.")
    static let expectWeeks = [lang("Week 1", de: "Woche 1"), lang("Weeks 2–3", de: "Wochen 2–3"), lang("Week 4", de: "Woche 4")]
    static let expect: [(title: String, body: String)] = [
        (lang("Your first trees", de: "Deine ersten Bäume"), lang("Often a dry one. That’s fine.", de: "Oft ist ein trockener dabei. Das ist okay.")),
        (lang("Evenings feel longer", de: "Abende fühlen sich länger an"), lang("That’s time coming back.", de: "Das ist Zeit, die zurückkommt.")),
        (lang("It starts to feel normal", de: "Es fühlt sich normal an"), lang("Bedtime moves earlier.", de: "Du gehst früher ins Bett.")),
        (lang("Your first great tree", de: "Dein erster großer Baum"), lang("Thirty clean days in a row.", de: "Dreißig saubere Tage in Folge.")),
    ]
    static func expectDay30(_ day: String) -> String { lang("Day 30 · \(day)", de: "Tag 30 · \(day)") }
    static let expectGo = lang("I am ready for that", de: "Dafür bin ich bereit")

    // MARK: - Pick your apps (iPhone: Apple's picker only)

    static let appsTitle = lang("Which apps take more than they give?", de: "Welche Apps nehmen mehr, als sie geben?")
    static func appsTitleNamed(_ name: String) -> String {
        lang("\(name), which apps take more than they give?", de: "\(name), welche Apps nehmen mehr, als sie geben?")
    }
    static let appsEm = lang("give", de: "geben")
    static let appsPick = lang("Choose apps", de: "Apps wählen")
    static let appsChange = lang("Change apps", de: "Apps ändern")
    // iPhone: names are never readable; Apple's own picker shows them.
    static let appsPrivate = lang("Apple shows the list. Unlure never sees the names.", de: "Apple zeigt die Liste. Unlure sieht die Namen nie.")
    static let appsNeedScreenTime = lang("Screen Time lets Unlure pause the apps you pick.",
                                         de: "Mit Bildschirmzeit kann Unlure die Apps pausieren, die du wählst.")
    static let appsAllowScreenTime = lang("Allow Screen Time", de: "Bildschirmzeit erlauben")
    static func appsNext(_ n: Int) -> String { n == 1 ? lang("1 app · Next", de: "1 App · Weiter") : lang("\(n) apps · Next", de: "\(n) Apps · Weiter") }
    static func appsPicked(_ n: Int) -> String { n == 1 ? lang("1 picked", de: "1 gewählt") : lang("\(n) picked", de: "\(n) gewählt") }

    // MARK: - How firm (iPhone: one rule for the whole group)

    static let firmTitle = lang("How firm?", de: "Wie streng?")
    static let firmTitleEm = lang("firm", de: "streng")
    static let firmPick = lang("One rule for every app you picked.", de: "Eine Regel für alle gewählten Apps.")
    static let firmSuggested = lang("Suggested for you", de: "Für dich empfohlen")
    static let firmUse = lang("Use this", de: "Übernehmen")
    static let firmUsing = lang("Using", de: "Aktiv")
    static let firmChange = lang("Change it myself", de: "Selbst ändern")
    static let firmSet = lang("Set.", de: "Steht.")
    static let firmRight = lang("That feels right", de: "Fühlt sich richtig an")
    static func firmRule(_ rule: String) -> String { lang("Your rule: \(rule)", de: "Deine Regel: \(rule)") }
    /// The four choices, keyed as `S3Firm`'s raw values.
    static let firm: [(key: String, art: String, title: String, why: String)] = [
        ("pause", "obj_pause", lang("A breath first", de: "Erst ein Atemzug"), lang("A breath breaks the autopilot open.", de: "Ein Atemzug durchbricht den Autopiloten.")),
        ("limit", "obj_hourglass", lang("A daily limit", de: "Ein Tageslimit"), lang("A limit keeps it to a set time each day.", de: "Ein Limit begrenzt es auf eine feste Zeit pro Tag.")),
        ("quiet", "obj_moon", lang("Closed in quiet hours", de: "Zu in den Ruhezeiten"), lang("Closed while you sleep. Open the rest of the day.", de: "Zu, während du schläfst. Den Rest des Tages offen.")),
        ("closed", "obj_lock", lang("Closed", de: "Gesperrt"), lang("Closed all day. You can soften it any time.", de: "Den ganzen Tag zu. Du kannst es jederzeit lockern.")),
    ]
    static func ruleWait(_ seconds: Int) -> String { lang("\(seconds) s breath first", de: "Erst \(seconds) Sek. atmen") }
    static func ruleLimit(_ minutes: Int) -> String { lang("\(minutes) min a day", de: "\(minutes) Min. am Tag") }
    static func ruleQuiet(_ start: String, _ end: String) -> String { lang("Closed \(start)–\(end)", de: "Zu \(start)–\(end)") }
    static let ruleClosed = lang("Closed", de: "Gesperrt")

    // MARK: - Try it once, safely

    static let tryTitle = lang("Try it once, safely.", de: "Probier es einmal aus, ganz sicher.")
    static let tryEm = lang("safely", de: "ganz sicher")
    static let trySub = lang("Your app rules are not on yet.", de: "Deine App-Regeln sind noch nicht an.")
    static let tryCaption = lang("iPhone · Screen Time shield, drawn", de: "iPhone · Bildschirmzeit-Sperre, nachgezeichnet")
    static let tryGo = lang("That’s fair · Next", de: "Klingt fair · Weiter")

    // MARK: - Quiet hours

    static let quietTitle = lang("When should it be quiet?", de: "Wann soll Ruhe sein?")
    static let quietEm = lang("quiet", de: "Ruhe")
    static let quietPresets: [(title: String, start: Int, end: Int)] = [(lang("Nights", de: "Nachts"), 22 * 60, 7 * 60), (lang("Late nights", de: "Spät nachts"), 23 * 60, 6 * 60), (lang("Work hours", de: "Arbeitszeit"), 9 * 60, 17 * 60)]
    static let quietNow = lang("Quiet now", de: "Jetzt Ruhe")
    static func quietStartsIn(_ minutes: Int) -> String {
        minutes >= 60
            ? lang("Starts in \(minutes / 60) h \(minutes % 60) m", de: "Beginnt in \(minutes / 60) Std. \(minutes % 60) Min.")
            : lang("Starts in \(minutes) m", de: "Beginnt in \(minutes) Min.")
    }
    static func quietFromBed(_ time: String) -> String { lang("Set from your bedtime, \(time)", de: "Nach deiner Schlafenszeit gesetzt, \(time)") }
    static let quietHintNight = lang("Set from “late at night”.", de: "Nach „spätabends“ gesetzt.")
    static let quietHintMorning = lang("Set from your mornings.", de: "Nach deinen Morgen gesetzt.")
    static let quietCalls = lang("Calls and alarms always work.", de: "Anrufe und Wecker funktionieren immer.")

    // MARK: - A note to future you

    static let noteTitle = lang("A note to future you.", de: "Eine Notiz an dein künftiges Ich.")
    static let noteTitleEm = lang("future you", de: "künftiges Ich")
    static func noteSub(_ time: String, _ app: String) -> String {
        lang("You’ll read it at \(time), when you reach for \(app).", de: "Du liest sie um \(time), wenn du zu \(app) greifst.")
    }
    // iPhone: the shield cannot show the note; it shows in Unlure when you pause.
    static let noteSubPause = lang("You’ll read it in Unlure, when a page closes.", de: "Du liest sie in Unlure, wenn eine Seite gesperrt wird.")
    static let noteYourApps = lang("your apps", de: "deinen Apps")
    static let noteWords = lang("Your words", de: "Deine Worte")
    static let noteEmpty = lang("Your note shows here.", de: "Hier steht dann deine Notiz.")
    static let noteFrom = lang("— you, earlier", de: "— du, vorhin")
    static func noteIdeaName(_ name: String) -> String { lang("\(name), you’ve got this.", de: "\(name), du schaffst das.") }
    static let noteIdeaPlain = lang("You’ve got this.", de: "Du schaffst das.")
    static func noteIdeaInstead(_ action: String) -> String { lang("\(action) instead.", de: "\(action), statt zu scrollen.") }
    static func noteIdeaFeel(_ word: String) -> String { lang("It leaves you \(word). Not tonight.", de: "Danach fühlst du dich \(word). Nicht heute Abend.") }
    static let noteIdeaOne = lang("Do the one thing first.", de: "Mach zuerst die eine Sache.")
    static let noteSave = lang("Save my note", de: "Notiz speichern")

    // MARK: - Can we nudge you? (notify)

    static let notifyTitle = lang("Can we nudge you?", de: "Dürfen wir dich erinnern?")
    static let notifyTitleEm = lang("nudge", de: "erinnern")
    static let notifyKinds = [lang("Before your hard hour", de: "Vor deiner schweren Stunde"), lang("Milestones", de: "Meilensteine"),
                              lang("If protection stops", de: "Wenn der Schutz ausfällt")]
    static let notifyNever = lang("Never", de: "Nie")
    static let notifyNeverLine = lang("“Streak in danger”, ads or guilt.", de: "„Streak in Gefahr“, Werbung oder Schuldgefühle.")
    static let notifyGo = lang("Allow", de: "Erlauben")
    static let notifyNotNow = lang("Not now", de: "Nicht jetzt")
    static let notifyOk = lang("We’ll keep it gentle.", de: "Wir bleiben sanft.")
    static let notifyLater = lang("No problem. Change it any time.", de: "Kein Problem. Du kannst es jederzeit ändern.")

    // MARK: - Here's your plan

    static let planBuilding = lang("Putting it together.", de: "Wir stellen es zusammen.")
    static func planBuildingName(_ name: String) -> String { lang("Putting it together, \(name).", de: "Wir stellen es zusammen, \(name).") }
    static let planSkip = lang("Tap to skip", de: "Tippen zum Überspringen")
    static func planStepList(_ size: String) -> String { lang("Checking the adult site list (\(size) sites)", de: "Liste der Erwachsenenseiten prüfen (\(size) Seiten)") }
    static let planStepListPlain = lang("Checking the adult site list", de: "Liste der Erwachsenenseiten prüfen")
    static let planStepSafari = lang("Readying Safari’s blockers", de: "Safaris Blocker vorbereiten")
    static func planStepAnswers(_ n: Int) -> String { n == 1 ? lang("Turning your answer into a rule", de: "Deine Antwort wird zur Regel") : lang("Turning your \(n) answers into rules", de: "Deine \(n) Antworten werden zu Regeln") }
    static let planStepPauses = lang("Preparing Screen Time pauses", de: "Bildschirmzeit-Pausen vorbereiten")
    static func planStepQuiet(_ start: String, _ end: String) -> String { lang("Preparing quiet hours, \(start)–\(end)", de: "Ruhezeiten vorbereiten, \(start)–\(end)") }
    static let planStepNote = lang("Saving your note", de: "Deine Notiz speichern")
    static let planStepSeed = lang("Readying your first seed", de: "Deinen ersten Samen vorbereiten")
    static let planTitle = lang("Here’s your plan.", de: "Hier ist dein Plan.")
    static func planTitleName(_ name: String) -> String { lang("\(name), here’s your plan.", de: "\(name), hier ist dein Plan.") }
    static let planTitleEm = lang("plan", de: "Plan")
    static func planGreat(_ day: String) -> String { lang("Your first great tree can stand on \(day).", de: "Dein erster großer Baum kann am \(day) stehen.") }
    static func planQuiet(_ start: String, _ end: String) -> String { lang("Quiet \(start)–\(end)", de: "Ruhe \(start)–\(end)") }
    static let planChange = lang("Change it", de: "Ändern")
    static let planAdultAll = lang("Closed, all three doors", de: "Gesperrt, alle drei Türen")
    static func planAdultSome(_ n: Int) -> String { lang("\(n) of 3 switches on · tap to finish", de: "\(n) von 3 Schaltern an · tippen zum Abschließen") }
    static let planAdultNone = lang("Not closed yet · tap to turn on", de: "Noch nicht gesperrt · tippen zum Einschalten")
    static let planInstead = lang("Instead", de: "Stattdessen")
    static let planNote = lang("Your note", de: "Deine Notiz")
    static let planTap = lang("Tap a row to change it.", de: "Tippe auf eine Zeile, um sie zu ändern.")
    static func planASleep(_ time: String) -> String { lang("Asleep by \(time)", de: "Schlafen um \(time)") }
    static let planAGoalAdult = lang("Adult content brought you here", de: "Erwachseneninhalte haben dich hergeführt")
    static func planAFeel(_ words: String) -> String { lang("It leaves you \(words)", de: "Danach fühlst du dich \(words)") }
    static let planAFeelTo = lang("Shown when a page closes", de: "Wird gezeigt, wenn eine Seite gesperrt wird")
    static let planATried = lang("You have tried before", de: "Du hast es schon versucht")
    static let planAFirst = lang("This is your first try", de: "Das ist dein erster Versuch")
    static func planAsleep(_ time: String) -> String { lang("asleep by \(time)", de: "schlafen um \(time)") }
    static let planGo = lang("Make it live", de: "Plan aktivieren")
    static let planTurning = lang("Turning it on…", de: "Wird eingeschaltet…")
    static let planLive = lang("Plan saved", de: "Plan gespeichert")
    static let planRowOn = lang("On", de: "An")
    static let notSaved = lang("Your apps’ rule could not be saved. You can set it in Protect.",
                               de: "Die Regel für deine Apps konnte nicht gespeichert werden. Du kannst sie unter „Schutz“ festlegen.")

    // MARK: - Your promise (pledge)

    static let pledgeTitle = lang("Your promise to yourself.", de: "Dein Versprechen an dich selbst.")
    static func pledgeTitleName(_ name: String) -> String { lang("\(name), your promise to yourself.", de: "\(name), dein Versprechen an dich selbst.") }
    static let pledgeTitleEm = lang("promise", de: "Versprechen")
    static let pledgeSub = lang("Hold to sign it. Only you see it.", de: "Halte gedrückt, um zu unterschreiben. Nur du siehst es.")
    static let pledgeHold = lang("Press and hold to sign", de: "Gedrückt halten zum Unterschreiben")
    static let pledgeKeep = lang("Keep holding…", de: "Weiter halten…")
    static let pledgeSigned = lang("Signed today.", de: "Heute unterschrieben.")
    static let pledgeAdult = lang("I’ll keep adult content behind glass.", de: "Ich halte Erwachseneninhalte hinter Glas.")
    static let pledgePause = lang("I’ll pause before I scroll.", de: "Ich halte inne, bevor ich scrolle.")
    static let pledgeKind = lang("I’ll be kind to myself on hard days.", de: "An schweren Tagen bin ich gut zu mir.")
    static let pledgeApps = lang("I’ll pause before I open the apps I picked.", de: "Ich halte inne, bevor ich die gewählten Apps öffne.")
    static func pledgeSleep(_ time: String) -> String { lang("I’ll be asleep by \(time).", de: "Um \(time) schlafe ich.") }
    static func pledgeInstead(_ action: String) -> String { lang("When I want to scroll, I’ll \(action).", de: "Wenn ich scrollen will, werde ich \(action).") }
    static let pledgeSkip = lang("Skip, I’ll just start", de: "Überspringen, ich fang einfach an")

    // MARK: - Plant your first tree (done)

    static let doneTitle = lang("Plant your first tree", de: "Pflanz deinen ersten Baum")
    static let doneBody = lang("It grows today. Tonight it is planted for good.", de: "Heute wächst er. Heute Abend wird er für immer gepflanzt.")
    static let doneMore = lang("Cherry, maple and lemon open with time you take back.",
                               de: "Kirsche, Ahorn und Zitrone schaltest du mit der Zeit frei, die du dir zurückholst.")
    static let doneDayEnd = lang("My day ends at", de: "Mein Tag endet um")
    static let doneEvening = lang("Evening question", de: "Abendfrage")
    static let doneEveningOff = lang("Off", de: "Aus")
    static let doneEveningDaily = lang("Every day", de: "Jeden Tag")
    static let doneEveningWeekly = lang("Once a week (Sundays)", de: "Einmal pro Woche (sonntags)")
    static let doneGo = lang("Plant it", de: "Pflanzen")
    static let doneWorked = lang("It worked. You’re set.", de: "Hat geklappt. Du bist startklar.")

    // MARK: - You're unlured

    static let unluredPre = lang("You’re ", de: "Du bist ")
    static let unluredEm = lang("unlured", de: "frei")
    static let unluredPost = "."
    static func unluredPostName(_ name: String) -> String { ", \(name)." }
    static let unluredSpoken = lang("You’re unlured.", de: "Du bist frei.")
    static func unluredSpokenName(_ name: String) -> String { lang("You’re unlured, \(name).", de: "Du bist frei, \(name).") }
    static let unluredSub = lang("Your first tree is growing.", de: "Dein erster Baum wächst.")
    static let unluredNext = lang("Next: your first day", de: "Als Nächstes: dein erster Tag")
    static let unluredGo = lang("Continue", de: "Weiter")

    // MARK: - Day 1 (first day)

    static let fdEyebrow = lang("Day 1", de: "Tag 1")
    static let fdTitle = lang("Four small things today.", de: "Vier kleine Dinge für heute.")
    static let fdTitleEm = lang("today", de: "heute")
    static func fdCount(_ n: Int) -> String { lang("\(n) of 4 already done", de: "\(n) von 4 schon erledigt") }
    static let fdSeed = lang("Plant your seed", de: "Pflanz deinen Samen")
    static let fdDone = lang("Done.", de: "Erledigt.")
    static let fdAdult = lang("Close adult content", de: "Erwachseneninhalte sperren")
    static let fdAdultAll = lang("All three switches are on.", de: "Alle drei Schalter sind an.")
    static func fdAdultLeft(_ n: Int) -> String {
        n == 1 ? lang("1 switch is still off.", de: "1 Schalter ist noch aus.") : lang("\(n) switches are still off.", de: "\(n) Schalter sind noch aus.")
    }
    static let fdApp = lang("Pause one app", de: "Eine App pausieren")
    static let fdAppWaits = lang("Your apps wait for a breath.", de: "Deine Apps warten auf einen Atemzug.")
    static let fdAppRule = lang("Your apps have their rule.", de: "Deine Apps haben ihre Regel.")
    static let fdAppNone = lang("Pick one in Protect.", de: "Wähle eine unter „Schutz“.")
    static let fdEvening = lang("Answer tonight’s question", de: "Beantworte die Frage heute Abend")
    static let fdEveningOn = lang("One honest tap this evening.", de: "Ein ehrlicher Tipp heute Abend.")
    static let fdEveningOff = lang("It is off. Turn it on in You.", de: "Sie ist aus. Schalte sie unter „Du“ ein.")
    static let fdGo = lang("Continue", de: "Weiter")

    // MARK: - Test (short path only; iPhone cannot see the shield appear)

    static let testTitle = lang("Go on. Open one of your apps.", de: "Los. Öffne eine deiner Apps.")
    static let testBody = lang("See it work for real, then come back. This is the moment most blockers skip.",
                               de: "Sieh es echt wirken und komm dann zurück. Diesen Moment lassen die meisten Sperren aus.")
    static let testOpen = lang("Open it and see", de: "Öffnen und ansehen")
    static let testWaiting = lang("Opened? Come back here when you’ve seen it.", de: "Geöffnet? Komm zurück, wenn du es gesehen hast.")
    static let testBack = lang("I’m back", de: "Bin zurück")
    static let testSkip = lang("I believe you · skip", de: "Ich glaub’s dir · überspringen")
}
