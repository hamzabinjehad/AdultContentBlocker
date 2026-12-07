import Foundation

/// Every word of the iPhone setup (setup v3, prototype v120), in English only for now.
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
    static let changes = "What this changes"
    static let pickSome = "Pick one or more."
    static let pickOne = "Pick one."
    static let onlyPhone = "Only this iPhone knows."
    static let noScore = "No score."
    static let add = "Add"
    static let ownWords = "＋ My own words"
    static let own = "＋ My own"
    static let earlier = "15 minutes earlier"
    static let later = "15 minutes later"
    static let pauseCard = "In Unlure"
    static func plantedOn(_ day: String) -> String { "Planted \(day)" }
    static func continueN(_ n: Int) -> String { "Continue · \(n) picked" }
    static let pickLeast = "Pick at least one"
    static let shortSetup = "Short setup"
    static let skip = "Skip"
    static let skipForNow = "Skip for now"
    static let next = "Next"
    static let back = "Back"
    static let and = " and "
    static let gotIt = "Got it"
    static func quote(_ text: String) -> String { "“\(text)”" }
    static func questionCount(_ n: Int, _ of: Int) -> String { "Question \(n) of \(of)" }

    // MARK: - Top bar and chapter cards

    /// The five parts, as the top bar names them.
    static let parts = ["Your problem", "What it does", "We can stop it", "How it works", "Your plan"]
    /// The same five, short, for the rail on the chapter card.
    static let rail = ["Problem", "What it does", "The fix", "How", "Plan"]
    /// The chapter card titles.
    static let chapterTitles = ["First, your problem", "What it does to you", "We can stop it", "How it works", "Now, build your plan"]
    static let chapterLines = ["Seven quick questions, all together. About a minute.",
                               "See what it costs you, so the fix makes sense.",
                               "Every trick gets an answer.",
                               "Watch it work, before you pick your apps.",
                               "About two minutes."]
    static let tapToContinue = "Tap to continue"
    static func railSpoken(_ n: Int, _ of: Int) -> String { "Part \(n) of \(of)" }
    static func partSpoken(_ n: Int, _ of: Int, _ name: String) -> String { "Part \(n) of \(of): \(name)" }

    // MARK: - Why we ask (the "?" in the top bar)

    static let whyTitle = "Why we ask"
    static let whyPrivate = "Your answers stay on this iPhone."
    static let whyDemo = "So you know exactly what will happen before you switch anything on. Nothing here blocks anything yet."
    static let whyName = "To put your name on your plan and on Unlure’s closed page. Nothing else."
    static let whyGoals = "Each goal suggests a real rule: quiet hours, a breath, a limit or the adult filter. You see and can change every one later."
    static let whyWhen = "Your answer sets when quiet hours start, so the apps sleep at the time you actually struggle."
    static let whyFeel = "Your words show in Unlure: on its closed page and in Help now. Hearing your own reason helps more than ours."
    // iPhone: no usage reading, so the starting point is a guess.
    static let whyStart = "A starting point makes progress real. It is your own guess, kept on this iPhone and never scored."
    static let whyWhy = "These pages use your own answers, and only research with a named source. Nothing here is a score."
    static let whyInstead = "When a page closes, Unlure shows one of these as something to do instead. A next step works better than a stop sign."
    // iPhone: one rule for the whole group, through Screen Time.
    static let whyApps = "Only the apps you pick get the rule. Everything else on your iPhone stays exactly as it is."
    static let whyQuiet = "During these hours the apps you picked stay closed. Calls, messages and alarms always work."
    static let whyNote = "A line written while calm is the strongest thing to read in a weak moment."
    // iPhone: the three doors are Apple's own switches.
    static let whySwitches = "iPhone lets an app close adult content only through these switches. Each one is yours to turn off again."
    static let whyNotify = "Only a few kinds of notification, never guilt, ads or streak alarms."
    static let whyTest = "Seeing it work once builds trust faster than any explanation."
    static let whyHold = "Making a small, deliberate promise makes people likelier to keep going. It locks nothing."

    // MARK: - Hello

    static let helloSpoken = "Block adult content. Win your life back."
    static let helloBlock = "Block"
    static let helloWin = "Win your life back."
    static let helloSide = "A blocker that is on your side."
    static let helloP1 = "Adult content closed first"
    // iPhone: apps can be paused, feeds inside them cannot.
    static let helloP2 = "A breath before apps"
    static let helloP3 = "A tree for every clean day"
    static let helloGo = "Start"
    static let trust = ["No account", "Private", "Off any time"]

    // MARK: - What Unlure can see (iPhone lines)

    static let seesTitle = "First: see what Unlure can\u{00A0}see."
    static let seesTitleEm = "can\u{00A0}see"
    static let seesTabs = ["A website", "An app", "Words on a page"]
    static let seesSite = "some-site.com"
    static let seesApp = "Video app"
    static let seesRead = "Read"
    static let seesNever = "Not read"
    static let seesClosed = "Off until you turn it on"
    static let seesC1 = "Safari’s filter checks the site’s name, not the page."
    static let seesC1Em = "the site’s name"
    static let seesC2 = "Only the apps you pick. Apple hides their names from us. iPhone only says when they pass 10 minutes."
    static let seesC2Em = "Apple hides their names"
    static let seesC3 = "Only if you add Unlure to Safari: it checks a page’s words and pictures, on this iPhone. None are kept."
    static let seesC3Em = "None are kept"
    static let seesPromises = ["No account, ever", "Off until you switch it on", "Nothing is sent to us"]
    static let seesGo = "Good. Let’s begin"

    // MARK: - Plant today's seed

    static let plantTitle = "Plant today’s seed"
    static let plantTitleEm = "today’s seed"
    static let plantSub = "Every clean day grows one tree."
    static let plantDone = "It’s planted."
    static let plantDoneEm = "planted"
    static let plantDoneSub = "Stay clean today, and tonight it is a tree."
    static let plantGo = "Plant today’s seed"
    static let plantWatch = "Watch it grow"
    static func plantDay(_ day: String) -> String { "Day 1 · \(day)" }
    static let plantFine = "The rest takes about 5 minutes."

    // MARK: - Today's seed (grown)

    static let grownTitle = "Today’s seed"
    static let grownSub = "Stay clean today, and tonight it becomes a tree. Tomorrow, a new seed."
    static let grownHours = ["9 am", "1 pm", "6 pm", "tonight"]
    static let grownStages = ["Morning seed", "Young tree at 1 pm", "Full tree by 6 pm", "Tonight, planted in your forest"]

    // MARK: - Name (question 1)

    static let nameTitle = "What should we call you?"
    static let nameTitleEm = "call"
    static let nameLabel = "First name"
    static let namePrivate = "Only used on this iPhone."
    static let namePlate = "Your name"
    static let nameFoot = "Your seed, your name."

    // MARK: - Goals (question 2)

    static let goalsTitle = "What brings you here?"
    static let goalsTitleEm = "here"
    /// key (what the rest of setup reads), brass object (nil = the 18+ coin), title, what it changes.
    static let goals: [(key: String, art: String?, title: String, change: String)] = [
        ("adult", nil, "Adult content", "Adult content closed first"),
        // iPhone: the whole app gets the breath, not only its feed.
        ("less", "obj_phone", "Endless feeds", "A breath before the apps you pick"),
        ("evenings", "obj_hourglass", "Phone time", "A daily limit on the apps you pick"),
        ("sleep", "obj_moon", "Late nights", "Quiet hours at night"),
    ]
    static func goalReact(_ key: String) -> String? {
        ["adult": "You’re not alone here.", "less": "They’re built to hook you.",
         "evenings": "Let’s win it back.", "sleep": "Better nights ahead."][key]
    }

    // MARK: - Tried before (question 3)

    static let triedTitle = "Have you tried to cut down before?"
    static let triedTitleEm = "before"
    static let tried: [(key: String, title: String, change: String)] = [
        ("first", "This is my first try", "A gentle start: a breath before your apps."),
        // iPhone: one rule for the group, so "few" keeps the breath and "many" closes the apps.
        ("few", "A few times", "A steady start: a breath first, every time."),
        ("many", "Many times", "A firm start: the apps close. You can soften it any time."),
    ]

    // MARK: - When (question 4)

    static let whenTitle = "When does scrolling get you most?"
    static let whenTitleEm = "most"
    static let when: [(key: String, art: String, title: String)] = [
        ("night", "obj_moon", "Late at night, in bed"),
        ("morning", "obj_bed", "First thing in the morning"),
        ("bored", "obj_hourglass", "When I’m bored"),
        ("stressed", "obj_heart", "When I’m stressed or lonely"),
        ("between", "obj_briefcase", "Between tasks at work or school"),
    ]
    static func whenQuiet(_ start: String, _ end: String) -> String { "Quiet hours \(start)–\(end)" }
    static let whenBreath = "A breath before your apps"
    static let whenHelp = "Help now, for hard moments"
    static func whenReact(_ key: String) -> String? {
        ["night": "The most common one.", "morning": "Mornings deserve better.", "bored": "Boredom is fine. Feeds aren’t.",
         "stressed": "We’ll be gentle then.", "between": "Small gaps add up."][key]
    }

    // MARK: - Sleep (question 5)

    static let sleepTitle = "When do you want to be asleep?"
    static func sleepTitleName(_ name: String) -> String { "\(name), when do you want to be asleep?" }
    static let sleepTitleEm = "asleep"
    static let sleepBed = "Asleep by"
    static let sleepWake = "Up at"
    static func sleepLength(_ minutes: Int) -> String {
        minutes % 60 == 0 ? "\(minutes / 60) h of sleep" : "\(minutes / 60) h \(minutes % 60) m of sleep"
    }
    // iPhone: the apps you pick go quiet, not "feeds".
    static func sleepQuiet(_ time: String) -> String { "Your apps go quiet at \(time)" }
    static func sleepDay(_ time: String) -> String { "They open again at \(time)" }
    static let sleepGo = "That’s my night"

    // MARK: - Feel (question 6)

    static let feelTitle = "How do you feel after a long scroll?"
    static let feelTitleEm = "long scroll"
    /// key, brass object, chip title, the word used in a sentence ("It leaves you ...").
    static let feel: [(key: String, art: String, title: String, word: String)] = [
        ("tired", "obj_moon", "Tired", "tired"),
        ("guilty", "obj_drop", "Guilty", "guilty"),
        ("behind", "obj_hourglass", "Behind on things", "behind on things"),
        ("anxious", "obj_wave", "Anxious", "anxious"),
        ("numb", "obj_dial", "Numb", "numb"),
        ("lonely", "obj_broken", "Lonely", "lonely"),
        ("fine", "obj_sun", "Honestly fine", ""),
    ]
    static let feelOwnHint = "Like “empty” or “wired”"
    static func feelPause(_ words: String) -> String { "Remember: it leaves you \(words)." }
    static let feelPauseEmpty = "Pick how it leaves you"
    static func feelReact(_ key: String) -> String? {
        ["tired": "That’s the feed, not you.", "guilty": "No guilt here.", "behind": "We’ll fix that.",
         "anxious": "Let’s calm it down.", "numb": "Feeling comes back.", "lonely": "People over feeds.",
         "fine": "Good. Let’s keep it."][key]
    }

    // MARK: - Instead (question 7)

    static let insteadTitle = "What will you do instead?"
    static let insteadTitleEm = "instead"
    static let insteadSub = "We’ll show it when a page closes."
    static let insteadOwnHint = "Like “play guitar”"
    static let insteadPauseEmpty = "Pick what you would rather do"
    static let lastQuestion = "Last question. Your plan is next."
    static let ownIcon = "Pick an icon"
    /// key, brass object, chip title, the action in a sentence, what it gives back.
    static let instead: [(key: String, art: String, title: String, action: String, back: String)] = [
        ("sleep", "obj_moon", "Sleep", "go to sleep", "An extra hour of sleep, every night"),
        ("read", "obj_book", "Read", "read 10 pages", "A book or more a month"),
        ("train", "obj_bolt", "Train", "do 10 push-ups", "A workout most days"),
        ("friends", "obj_heart", "See friends", "text a friend", "A dinner with friends every week"),
        ("study", "obj_notebook", "Study", "open your notes", "A new skill by summer"),
        ("make", "obj_pencil", "Make something", "make something for 10 minutes", "A real project, finished"),
        ("outside", "obj_map", "Go outside", "step outside", "A walk every day"),
        ("family", "obj_chat", "Call family", "call family", "A call home every day"),
    ]
    static func insteadReact(_ key: String) -> String? {
        ["sleep": "Great choice.", "read": "10 pages a night adds up.", "train": "Strong pick.", "friends": "The best one.",
         "study": "Future you says thanks.", "make": "Love that.", "outside": "Sun beats screens.", "family": "They’ll love it."][key]
    }
    static let ownAddedReact = "Love that."

    // MARK: - Here is where to start (answers)

    static let answersTitle = "Here is where to start."
    static let answersTitleEm = "start"
    static let answersAdded = "Added to your plan"
    static func anAsleep(_ time: String) -> String { "Asleep by \(time)" }
    // iPhone: the picked apps go quiet.
    static func anAsleepBody(_ time: String) -> String { "Your apps quiet from \(time)." }
    static let anNights = "Nights are the hardest"
    static let anMornings = "You want your mornings"
    static func anQuiet(_ start: String, _ end: String) -> String { "Quiet \(start)–\(end)." }
    static let anAdult = "Adult content"
    static let anAdultBody = "Closed first."
    static let anBored = "Boredom is when it hooks you"
    static let anStressed = "Stress is when it hooks you"
    static let anBetween = "The in-between moments hook you"
    static let anAny = "Every time you reach for it"
    static let anBreath = "A breath before your apps."
    static let anMany = "You have tried many times"
    static let anManyBody = "A firm start: the apps close."
    static let anFew = "You have tried before"
    static let anFewBody = "A steady start: a breath first."
    static let answersGo = "Start me there"

    // MARK: - Your starting point (iPhone: a guess only, never measured)

    static let startTitle = "Your starting point"
    static let startTitleEm = "starting point"
    static let startSub = "A guess is enough to begin."
    static let startAbout = "About"
    static func startHours(_ minutes: Int) -> String {
        minutes % 60 == 0 ? "\(minutes / 60) h" : "\(minutes / 60) h \(minutes % 60) m"
    }
    static func startAboutDay(_ time: String) -> String { "About \(time) a day" }
    static let startDay = "a day in feeds and short videos"
    static let startSlider = "Hours a day in feeds"
    static let startDays = "days of this year"
    static let startPrivate = "No score. Nothing is compared with anyone."
    static let startGo = "That’s my day"
    static let startGot = "Got it."

    // MARK: - The year

    static let yearEyebrow = "What it adds up to"
    static func yearLead(_ time: String) -> String { "About \(time) a day is" }
    static func yearLeadNamed(_ name: String, _ time: String) -> String { "\(name), about \(time) a day is" }
    static let yearDays = "days a year"
    static let yearEach = "Each dot is one day of your year."
    static let yearLost = "days lost to feeds"
    static let yearBack = "back if you halve it"
    static func yearSpoken(_ lead: String, _ days: Int, _ back: Int) -> String { "\(lead) \(days) days a year. \(back) back if you halve it." }
    static let yearGo = "What does it do to me?"

    // MARK: - What it does to you (cost, one effect at a time)

    static let costEye = "What it does to you"
    static let costYours = "· yours"
    /// tab, headline, gold words, body, source.
    static let costAdult = (tab: "Adult content", head: "It pulls you back, more than you want.", em: "It pulls",
                            body: "For some people it becomes hard to stop.",
                            source: "Compulsive sexual behaviour disorder, WHO ICD-11, 6C72")
    static let costFocus = (tab: "Focus", head: "It breaks your focus.", em: "It breaks",
                            body: "People who switched media the most were worse at ignoring distractions.",
                            source: "Ophir, Nass & Wagner, PNAS 2009")
    static let costSleep = (tab: "Sleep", head: "It steals your sleep.", em: "It steals",
                            body: "More screen time went with later, shorter sleep.",
                            source: "Hale & Guan, Sleep Medicine Reviews 2015")
    static let costMood = (tab: "Mood", head: "It leaves you feeling worse.", em: "It leaves",
                           body: "Students who cut to 30 minutes a day felt less lonely and low.",
                           source: "Hunt et al., J. Social and Clinical Psychology 2018")
    static func costMoodOwn(_ words: String) -> String { "It leaves you \(words)." }
    static let costGo = "Why is it so hard?"

    // MARK: - Four tricks

    static let trTitle = "Feeds use four tricks."
    static let trTitleEm = "four tricks"
    static let trTabs = ["Scroll", "Rewards", "Autoplay", "Alerts"]
    static let trFelt = "felt"
    static let trPrompts = ["Scroll it. Try to reach the end.", "Refresh. Do it a few times.",
                            "Do nothing. Count what you chose.", "Clear the red dot. See how long it stays quiet."]
    static let trBodies = ["There is no end. So nothing tells you to stop.",
                           "Mostly nothing. Sometimes a prize. That gap is what hooks you.",
                           "The next one starts before you decide.", "It is built to call you back."]
    static func trLearnedScroll(_ posts: Int) -> String { "\(posts) posts, and it made more. It never ends." }
    static func trLearnedRewards(_ pulls: Int, _ prizes: Int) -> String {
        "\(pulls) pulls for \(prizes) \(prizes == 1 ? "prize" : "prizes"). You kept pulling anyway."
    }
    static func trLearnedAutoplay(_ n: Int) -> String { "\(n) videos started. You chose none of them." }
    static func trLearnedAlerts(_ n: Int) -> String { "You cleared it \(n) times. It came back every time." }
    static let trFine = "It’s design, not you."
    static let trNext = "Next trick"
    static let trDone = "I see the tricks"
    static let trPrev = "Previous trick"
    static let trCaptions = ["Wait for the end…", "Part 3 of 9", "You won’t believe this", "Watch till the end",
                             "Nobody talks about this", "Save this for later"]
    static func trPassed(_ n: Int) -> String { n == 1 ? "1 post passed" : "\(n) posts passed" }
    static let trNoEnd = "the end: not found"
    static let trNoEnd2 = "still no end"
    static let trNothing = "Nothing yet"
    static let trLose = "Nothing new"
    static let trLose2 = "You’re all caught up"
    static let trWins = ["12 new likes", "Someone followed you", "Your post is taking off"]
    static let trRefresh = "Refresh"
    static func trPulls(_ pulls: Int, _ prizes: Int) -> String { "\(pulls) pulls · \(prizes) prizes" }
    static func trVideo(_ n: Int) -> String { "Video \(n)" }
    static func trNextIn(_ s: Int) -> String { "Next in \(s)" }
    static let trCancel = "cancel"
    static func trStarted(_ n: Int) -> String { "\(n) started by themselves · 0 chosen by you" }
    static let trWaits = "It only waits. It starts again."
    static let trBait = ["Someone you may know just posted", "You have 1 new like", "See what you missed today",
                         "3 people viewed your profile", "It’s been a while…"]
    static let trFeedNow = "Feed · now"
    static let trClear = "Clear the alert"
    static func trCleared(_ n: Int) -> String { n == 1 ? "Cleared 1 time. It is back." : "Cleared \(n) times. It is back." }
    static func trQuiet(_ s: String) -> String { "Quiet for \(s) s" }

    // MARK: - It's not your willpower (hard)

    static let hard1 = "It’s not your willpower."
    static let hard2a = "It’s "
    static let hard2b = "design"
    static let hard3a = "Whole teams test every swipe to keep you "
    static let hard3b = "lured"
    static let hard4 = "You were never weak. You were outnumbered."
    /// The last line set as two balanced lines.
    static let hard4a = "You were never weak."
    static let hard4b = "You were outnumbered."

    // MARK: - Unlure (the name)

    static let unlureSpoken = "Unlure"
    static let unlureA1 = "A lure is bait with a hook."
    static let unlureA2 = "Feeds are built as lures."
    static let unlureB1 = "Unlure takes the hook out."
    // iPhone: apps are paused, not their feeds.
    static let unlureB2 = "Adult content closed. Apps paused.\nYour time back."
    static let unlureGo = "Show me how"

    // MARK: - Close the door to adult content (switches, iPhone: three doors)

    static let swTitle = "First, close the door to adult content."
    static let swTitleEm = "adult content"
    static let swDone = "The door is closed. You are protected."
    static let swDoneEm = "You are protected."
    static func swRing(_ n: Int) -> String { "\(n) of 3 switches on" }
    static func swLeft(_ n: Int) -> String { n == 1 ? "1 switch left. About 20 seconds." : "\(n) switches left. About a minute." }
    static func swCount(_ n: Int) -> String { "\(n) of 3 closed" }
    static let swClosed = "The door is closed"
    static let swSoFar = "Protected so far"
    static let swProtected = "You are protected"
    // iPhone: the list's real size comes from ProtectionController.listCount; never a fixed number.
    static func swFineNone(_ count: String) -> String { "\(count) adult sites are on the list. Nothing is closed yet." }
    static let swFineSome = "Finish the rest later in Protect."
    static func swFineAll(_ count: String) -> String { "Checked just now · \(count) adult sites on the list" }
    static let swFoot = "Each one is yours to turn off again in Protect."
    static let swOnReact = "On. One less door."
    static let off = "Off"
    static let on = "On"
    static let turnOn = "Turn on"
    /// The three doors on iPhone, in order: Safari's blockers, Screen Time, Unlure in Safari.
    static let doors: [(art: String, title: String, line: String)] = [
        ("obj_globe", "Safari’s blockers", "Adult sites close in Safari. Switched on in Settings."),
        ("obj_hourglass", "Screen Time", "Apple’s adult filter, and the right to pause apps."),
        ("obj_eye", "Unlure in Safari", "Checks a page’s words and pictures, on this iPhone."),
    ]
    // The sheet before each door: what iPhone will show, then the way there.
    static let doorEyebrow = "The iPhone screen you’ll see"
    static let doorSafariTitle = "Settings › Apps › Safari › Extensions"
    static let doorSafariLine = "In Settings, go to Apps › Safari › Extensions. Turn on each Unlure blocker, then come back."
    static let doorScreenTimeTitle = "Screen Time"
    static let doorScreenTimeLine = "Tap Continue, then confirm it is you."
    static let doorWebTitle = "Add Unlure to Safari"
    static let doorWebLine = "Allow it on every website, then come back."
    static let doorOpen = "Open it"
    static let doorNotNow = "Not now"

    // MARK: - Every hook, cut (solve)

    static let solveTitle = "Every hook, cut."
    static let solveTitleEm = "hook"
    // iPhone: an app can be paused or closed as a whole; its feed cannot be closed alone.
    static let solve: [(hook: String, answer: String)] = [
        ("Endless feeds", "The app asks first."),
        ("Opening on autopilot", "A breath first."),
        ("Late-night scrolling", "Quiet hours."),
        ("Minutes become hours", "Daily limits."),
        ("Adult content, one tap away", "Closed."),
    ]
    static let solveGo = "Let’s cut them"

    // MARK: - The glass (iPhone: over the app, not only its feed)

    static let glTitle = "Put the glass over it."
    static let glTitleEm = "over it"
    static let glBody = "Pull the glass down over the app."
    static let glPull = "Pull down"
    static let glDoneTitle = "It stops. You are still here."
    static let glDoneEm = "You are still here."
    static let glDoneBody = "The app asks first. You decide."
    static let glClosed = "Paused"
    static let glCaptions = ["Wait for the end…", "Part 3 of 9", "You won’t believe this", "Watch till the end",
                             "Day 47 of trying", "Follow for part 2"]
    static let glFollowing = "Following"
    static let glForYou = "For You"
    static let glShare = "Share"
    static let glGo = "That is what I want"

    // MARK: - An urge is a wave

    static let waveTitle = "An urge is a wave."
    static let waveTitleEm = "wave"
    static let waveReplay = "Play the wave again"
    static let wavePhases = ["Rises", "Peaks", "Passes"]
    static let waveSays = ["It rises.", "It peaks.", "It passes."]
    static let waveEnd = "Wait, and it passes."
    static let waveEndEm = "passes"
    static let waveSub = "You don’t have to obey it."
    static let waveFine = "Urge surfing (Marlatt). Most urges pass within minutes."
    static let waveFineAgain = "Tap the wave to feel it again."

    // MARK: - The three films (iPhone)

    /// Film 1: an adult page closes in Safari (the extension's closed page).
    static let film0Title = "An adult page opens.\nIt closes before it loads."
    static let film0Em = "closes"
    static let film0Bar = "a page in Safari"
    static let film0Closed = "This page stays closed."
    static let film0Wave = "The urge is real, and it is a wave."
    static let film0Go = "That is what I need"
    /// Film 2: an app you picked asks first (the Screen Time shield, drawn).
    static let film1Title = "You open an app you picked. It asks first."
    static let film1Em = "asks first"
    static func film1Tap(_ app: String) -> String { "You tap \(app)" }
    static let film1Go = "I will walk away"
    /// Film 3: a breath first (the 10-second ring in Unlure).
    static let film2Title = "A breath first."
    static let film2Em = "breath"
    static let film2Go = "Show me the trees"
    static let filmProtected = "Protected"
    static let filmSaved = "Nothing saved about what it was."
    static let filmSavedSub = "No history, no screenshot, no list."
    static let sampleApp = "Video app"
    // The real iPhone shield and pause (ios/HisnShieldConfig, ios/Hisn/PauseRuleGrantView.swift).
    static let shieldTitle = "Is this important?"
    static func shieldSub(_ app: String, _ left: Int, _ of: Int) -> String { "\(app) · \(left) of \(of) opens left today" }
    static let shieldClose = "Close"
    static let shieldPause = "Pause first"
    static let pauseRingTitle = "Pause before opening"
    static func pauseOpenFor(_ minutes: Int) -> String { "Open for \(minutes) minutes" }
    static let pauseKeepClosed = "Keep it closed"
    static let quietShieldTitle = "Quiet hours"
    static let quietShieldSub = "This app is shielded during your quiet-hours window."

    // MARK: - A tree for every clean day (lives)

    static let livesTitle = "A tree for every clean day."
    static let livesSeed = "Morning seed"
    static func livesYoung(_ time: String) -> String { "\(time) young tree" }
    static func livesFull(_ time: String) -> String { "\(time) full tree" }
    static let livesPlanted = "Tonight planted"
    static let livesMark = "clean day"
    static let livesDry = "A slip dries that day’s tree"
    static let livesDrySub = "Only that one."
    static let livesSeal = "A closed page cracks the glass"
    static let livesSealSub = "A breath seals it."
    static let livesGrows = "Your forest only grows"
    static func livesGrowsBody(_ days: Int) -> String { "\(days) clean days in a row grow a great tree." }
    static let livesArt = "A seed in the morning, a young tree at midday, a full tree by evening, planted at night"
    static let livesGo = "I want that"

    // MARK: - The first weeks (expect)

    static let expectTitle = "The first weeks, honestly."
    static let expectTitleEm = "honestly"
    static let expectBody = "What many people notice, counted in trees. Yours may differ."
    static let expectWeeks = ["Week 1", "Weeks 2–3", "Week 4"]
    static let expect: [(title: String, body: String)] = [
        ("Your first trees", "Often a dry one. That’s fine."),
        ("Evenings feel longer", "That’s time coming back."),
        ("It starts to feel normal", "Bedtime moves earlier."),
        ("Your first great tree", "Thirty clean days in a row."),
    ]
    static func expectDay30(_ day: String) -> String { "Day 30 · \(day)" }
    static let expectGo = "I am ready for that"

    // MARK: - Pick your apps (iPhone: Apple's picker only)

    static let appsTitle = "Which apps take more than they give?"
    static func appsTitleNamed(_ name: String) -> String { "\(name), which apps take more than they give?" }
    static let appsEm = "give"
    static let appsSub = "Pick the ones you open without meaning to."
    static let appsPick = "Choose apps"
    static let appsChange = "Change apps"
    // iPhone: names are never readable; Apple's own picker shows them.
    static let appsPrivate = "Apple shows the list. Unlure never sees the names."
    static let appsNeedScreenTime = "Screen Time lets Unlure pause the apps you pick."
    static let appsAllowScreenTime = "Allow Screen Time"
    static func appsNext(_ n: Int) -> String { n == 1 ? "1 app · Next" : "\(n) apps · Next" }
    static func appsPicked(_ n: Int) -> String { n == 1 ? "1 picked" : "\(n) picked" }

    // MARK: - How firm (iPhone: one rule for the whole group)

    static let firmTitle = "How firm?"
    static let firmTitleEm = "firm"
    static let firmPick = "One rule for every app you picked."
    static let firmSuggested = "Suggested for you"
    static let firmUse = "Use this"
    static let firmUsing = "Using"
    static let firmChange = "Change it myself"
    static let firmSet = "Set."
    static let firmRight = "That feels right"
    static func firmRule(_ rule: String) -> String { "Your rule: \(rule)" }
    /// The four choices, keyed as `S3Firm`'s raw values.
    static let firm: [(key: String, art: String, title: String, why: String)] = [
        ("pause", "obj_pause", "A breath first", "A breath breaks the autopilot open."),
        ("limit", "obj_hourglass", "A daily limit", "A limit keeps it to a set time each day."),
        ("quiet", "obj_moon", "Closed in quiet hours", "Closed while you sleep. Open the rest of the day."),
        ("closed", "obj_lock", "Closed", "Closed all day. You can soften it any time."),
    ]
    static func ruleWait(_ seconds: Int) -> String { "\(seconds) s breath first" }
    static func ruleLimit(_ minutes: Int) -> String { "\(minutes) min a day" }
    static func ruleQuiet(_ start: String, _ end: String) -> String { "Closed \(start)–\(end)" }
    static let ruleClosed = "Closed"

    // MARK: - Try it once, safely

    static let tryTitle = "Try it once, safely."
    static let tryEm = "safely"
    static let trySub = "Nothing is blocked yet."
    static let tryCaption = "iPhone · Screen Time shield, drawn"
    static let tryGo = "That’s fair · Next"

    // MARK: - Quiet hours

    static let quietTitle = "When should it be quiet?"
    static let quietEm = "quiet"
    static let quietPresets: [(title: String, start: Int, end: Int)] = [("Nights", 22 * 60, 7 * 60), ("Late nights", 23 * 60, 6 * 60), ("Work hours", 9 * 60, 17 * 60)]
    static let quietNow = "Quiet now"
    static func quietStartsIn(_ minutes: Int) -> String { minutes >= 60 ? "Starts in \(minutes / 60) h \(minutes % 60) m" : "Starts in \(minutes) m" }
    static func quietFromBed(_ time: String) -> String { "Set from your bedtime, \(time)" }
    static let quietHintNight = "Set from “late at night”."
    static let quietHintMorning = "Set from your mornings."
    static let quietCalls = "Calls and alarms always work."

    // MARK: - A note to future you

    static let noteTitle = "A note to future you."
    static let noteTitleEm = "future you"
    static func noteSub(_ time: String, _ app: String) -> String { "You’ll read it at \(time), when you reach for \(app)." }
    // iPhone: the shield cannot show the note; it shows in Unlure when you pause.
    static let noteSubPause = "You’ll read it in Unlure, when a page closes."
    static let noteYourApps = "your apps"
    static let noteWords = "Your words"
    static let noteEmpty = "Your note shows here."
    static let noteFrom = "— you, earlier"
    static func noteIdeaName(_ name: String) -> String { "\(name), you’ve got this." }
    static let noteIdeaPlain = "You’ve got this."
    static func noteIdeaInstead(_ action: String) -> String { "\(action) instead." }
    static func noteIdeaFeel(_ word: String) -> String { "It leaves you \(word). Not tonight." }
    static let noteIdeaOne = "Do the one thing first."
    static let noteSave = "Save my note"

    // MARK: - Can we nudge you? (notify)

    static let notifyTitle = "Can we nudge you?"
    static let notifyTitleEm = "nudge"
    static let notifyKinds = ["Before your hard hour", "Milestones", "If protection stops"]
    static let notifyNever = "Never"
    static let notifyNeverLine = "“Streak in danger”, ads or guilt."
    static let notifyGo = "Allow"
    static let notifyNotNow = "Not now"
    static let notifyOk = "We’ll keep it gentle."
    static let notifyLater = "No problem. Change it any time."

    // MARK: - Here's your plan

    static let planAnswers = "Your answers"
    static let planBuilding = "Putting it together."
    static func planBuildingName(_ name: String) -> String { "Putting it together, \(name)." }
    static let planSkip = "Tap to skip"
    static let planTitle = "Here’s your plan."
    static func planTitleName(_ name: String) -> String { "\(name), here’s your plan." }
    static let planTitleEm = "plan"
    static func planGreat(_ day: String) -> String { "Your first great tree can stand on \(day)." }
    static func planQuiet(_ start: String, _ end: String) -> String { "Quiet \(start)–\(end)" }
    static let planChange = "Change it"
    static let planAdultAll = "Closed, all three doors"
    static func planAdultSome(_ n: Int) -> String { "\(n) of 3 switches on · tap to finish" }
    static let planAdultNone = "Not closed yet · tap to turn on"
    static let planInstead = "Instead"
    static let planNote = "Your note"
    static let planTap = "Tap a row to change it."
    static func planASleep(_ time: String) -> String { "Asleep by \(time)" }
    static let planAGoalAdult = "Adult content brought you here"
    static func planAFeel(_ words: String) -> String { "It leaves you \(words)" }
    static let planAFeelTo = "Shown when a page closes"
    static let planATried = "You have tried before"
    static let planAFirst = "This is your first try"
    static func planAsleep(_ time: String) -> String { "asleep by \(time)" }
    static let planGo = "Make it live"
    static let planTurning = "Turning it on…"
    static let planLive = "It’s live"
    static let planRowOn = "On"
    static let notSaved = "Your apps’ rule could not be saved. You can set it in Protect."

    // MARK: - Your promise (pledge)

    static let pledgeTitle = "Your promise to yourself."
    static func pledgeTitleName(_ name: String) -> String { "\(name), your promise to yourself." }
    static let pledgeTitleEm = "promise"
    static let pledgeSub = "Hold to sign it. Only you see it."
    static let pledgeHold = "Press and hold to sign"
    static let pledgeKeep = "Keep holding…"
    static let pledgeSigned = "Signed today."
    static let pledgeAdult = "I’ll keep adult content behind glass."
    static let pledgePause = "I’ll pause before I scroll."
    static let pledgeKind = "I’ll be kind to myself on hard days."
    static let pledgeApps = "I’ll pause before I open the apps I picked."
    static func pledgeSleep(_ time: String) -> String { "I’ll be asleep by \(time)." }
    static func pledgeInstead(_ action: String) -> String { "When I want to scroll, I’ll \(action)." }
    static let pledgeSkip = "Skip, I’ll just start"

    // MARK: - Plant your first tree (done)

    static let doneTitle = "Plant your first tree"
    static let doneBody = "It grows today. Tonight it is planted for good."
    static let doneMore = "Cherry, maple and lemon open with time you take back."
    static let doneDayEnd = "My day ends at"
    static let doneEvening = "Evening question"
    static let doneEveningOff = "Off"
    static let doneEveningDaily = "Every day"
    static let doneEveningWeekly = "Once a week (Sundays)"
    static let doneGo = "Plant it"
    static let doneWorked = "It worked. You’re set."

    // MARK: - You're unlured

    static let unluredPre = "You’re "
    static let unluredEm = "unlured"
    static let unluredPost = "."
    static func unluredPostName(_ name: String) -> String { ", \(name)." }
    static let unluredSpoken = "You’re unlured."
    static func unluredSpokenName(_ name: String) -> String { "You’re unlured, \(name)." }
    static let unluredSub = "Your first tree is growing."
    static let unluredNext = "Next: your first day"
    static let unluredGo = "Continue"

    // MARK: - Day 1 (first day)

    static let fdEyebrow = "Day 1"
    static let fdTitle = "Four small things today."
    static let fdTitleEm = "today"
    static func fdCount(_ n: Int) -> String { "\(n) of 4 already done" }
    static let fdSeed = "Plant your seed"
    static let fdDone = "Done."
    static let fdAdult = "Close adult content"
    static let fdAdultAll = "All three switches are on."
    static func fdAdultLeft(_ n: Int) -> String { n == 1 ? "1 switch is still off." : "\(n) switches are still off." }
    static let fdApp = "Pause one app"
    static let fdAppWaits = "Your apps wait for a breath."
    static let fdAppRule = "Your apps have their rule."
    static let fdAppNone = "Pick one in Protect."
    static let fdEvening = "Answer tonight’s question"
    static let fdEveningOn = "One honest tap this evening."
    static let fdEveningOff = "It is off. Turn it on in You."
    static let fdGo = "Continue"

    // MARK: - Test (short path only; iPhone cannot see the shield appear)

    static let testTitle = "Go on. Open one of your apps."
    static let testBody = "See it work for real, then come back. This is the moment most blockers skip."
    static let testOpen = "Open it and see"
    static let testWaiting = "Opened? Come back here when you’ve seen it."
    static let testBack = "I’m back"
    static let testSkip = "I believe you · skip"
}
