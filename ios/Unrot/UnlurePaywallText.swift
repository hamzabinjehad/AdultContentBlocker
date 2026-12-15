import Foundation

/// The Plus paywalls' words (design/unlure-paywall-2026-12-06: index.html and BUILD.md), English
/// only like the setup (`S3T`), and the same wording as Android's strings_unlure_paywall.xml.
/// Prices are never written here: every amount comes from the App Store (`PlusPlan`).
///
/// A title with a gold, slanted part names that part in its `…Em` neighbour.
enum PWT {
    // MARK: Plans
    static let yearly = lang("Yearly", de: "Jährlich")
    static let monthly = lang("Monthly", de: "Monatlich")
    static let weekly = lang("Weekly", de: "Wöchentlich")
    static let once = lang("Once", de: "Einmalig")
    static let perYear = lang("a year", de: "pro Jahr")
    static let perMonth = lang("a month", de: "pro Monat")
    static let perWeek = lang("a week", de: "pro Woche")
    static let perOnce = lang("once", de: "einmalig")
    static func aMonth(_ price: String) -> String { lang("\(price) a month", de: "\(price) pro Monat") }
    static func aWeek(_ price: String) -> String { lang("\(price) a week", de: "\(price) pro Woche") }
    static func aWeekSave(_ price: String, _ save: Int) -> String { lang("\(price) a week · save \(save)%", de: "\(price) pro Woche · \(save) % sparen") }
    static func saveMonth(_ save: Int, _ price: String) -> String { lang("Save \(save)% · \(price) a month", de: "\(save) % sparen · \(price) pro Monat") }
    static func thenAMonth(_ price: String) -> String { lang("Then \(price) a month", de: "Danach \(price) pro Monat") }
    static func daysFree(_ days: Int) -> String { lang("\(days)-day trial", de: (days == 1 ? "1 Tag Testzeitraum" : "\(days) Tage Testzeitraum")) }
    static func daysFreeBadge(_ days: Int) -> String { lang("\(days)-DAY TRIAL", de: (days == 1 ? "1 TAG TESTEN" : "\(days) TAGE TESTEN")) }
    static let weekFree = lang("7-day trial", de: "Probewoche")
    static let weekFreeBadge = lang("7-DAY TRIAL", de: "PROBEWOCHE")
    static let monthFree = lang("1-month trial", de: "1 Probemonat")
    static let monthFreeBadge = lang("1-MONTH TRIAL", de: "1 PROBEMONAT")
    static let onceSub = lang("Yours for good, nothing renews", de: "Für immer deins, ohne Verlängerung")
    static let stopAnyMonth = lang("Stop any month", de: "Monatlich kündbar")
    static let stopAnyWeek = lang("Stop any week", de: "Wöchentlich kündbar")

    // MARK: Terms under the button (iPhone: the Apple account)
    static let renews = lang("Renews until cancelled in your Apple account.", de: "Verlängert sich, bis du in deinem Apple Account kündigst.")
    static func termsTrial(_ free: String, _ price: String) -> String { lang("\(free), then \(price). \(renews)", de: "\(free), dann \(price). \(renews)") }
    static func termsNow(_ price: String) -> String { lang("\(price), starting today. \(renews)", de: "\(price), ab heute. \(renews)") }
    static func termsOnce(_ price: String) -> String { lang("\(price) once. Nothing renews.", de: "\(price) einmalig. Ohne Verlängerung.") }
    static func nDays(_ days: Int) -> String { lang("\(days) days", de: (days == 1 ? "1 Tag" : "\(days) Tage")) }
    static let firstWeek = lang("First week", de: "Erste Woche")
    static func priceYear(_ price: String) -> String { lang("\(price) a year", de: "\(price) pro Jahr") }
    static func priceMonth(_ price: String) -> String { lang("\(price) a month", de: "\(price) pro Monat") }
    static func priceWeek(_ price: String) -> String { lang("\(price) a week", de: "\(price) pro Woche") }

    // MARK: Shared pieces
    static let close = lang("Close", de: "Schließen")
    static let next = lang("Continue", de: "Weiter")
    static func tryFree(_ days: Int) -> String { lang("Try \(days) days", de: (days == 1 ? "1 Tag testen" : "\(days) Tage testen")) }
    static let free = lang("Continue with Basic", de: "Weiter mit Basis")
    static let restore = lang("Restore", de: "Wiederherstellen")
    static let terms = lang("Terms", de: "Bedingungen")
    static let privacy = lang("Privacy", de: "Datenschutz")
    static let allPlans = lang("All plans", de: "Alle Tarife")
    static let otherPlans = lang("other plans", de: "andere Tarife")
    static let noCommitment = lang("No commitment. Cancel anytime.", de: "Keine Bindung. Jederzeit kündbar.")
    static let adultFree = lang("Adult blocking is never locked.", de: "Der Schutz vor Erwachseneninhalten ist immer enthalten.")
    /// The hard paywall's line where the soft one promised free blocking.
    static let hardLine = lang("Every layer of protection runs with Unlimited.", de: "Jede Schutzschicht läuft mit Unlimited.")
    /// The hard paywall's only quiet way out, shown solely when the App Store
    /// cannot be reached at all (UnlureGate's offline pass).
    static let offline = lang("No connection — open for a day", de: "Kein Netz – für einen Tag öffnen")
    static let unreachable = lang("The App Store can’t be reached right now. Everything in Basic keeps working.", de: "Der App Store ist gerade nicht erreichbar. Alles in Basis funktioniert weiter.")
    static let loading = lang("Asking the App Store for prices…", de: "Preise werden beim App Store abgefragt …")
    // What Plus opens on iPhone (design/unlure-plus-unlimited-2026-12-08/BUILD.md). "Every app rule",
    // "Your day by the hour" and "The whole library" are Android's: iPhone keeps one rule for the
    // whole group of apps and has neither page.
    static let featFocus = lang("Unlimited Focus", de: "Fokus unbegrenzt")
    static let featFocusSub = lang("Basic 1 a day", de: "Basis: 1 am Tag")
    static let featHistory = lang("All your history", de: "Dein ganzer Verlauf")
    static let featHistorySub = lang("Basic 1 week", de: "Basis: 1 Woche")
    static let featReport = lang("Sunday report", de: "Sonntagsbericht")
    static let restored = lang("Purchases checked with the App Store.", de: "Käufe beim App Store geprüft.")

    // MARK: A · Table
    static func aTitle(_ days: Int) -> String { lang("Basic keeps you safe. Unlimited wins back \(days) days a year.", de: (days == 1 ? "Mit Basis bist du geschützt. Unlimited holt dir 1 Tag im Jahr zurück." : "Mit Basis bist du geschützt. Unlimited holt dir \(days) Tage im Jahr zurück.")) }
    static func aTitleEm(_ days: Int) -> String { lang("\(days) days", de: (days == 1 ? "1 Tag" : "\(days) Tage")) }
    static let aTitlePlain = lang("Basic keeps you safe. Unlimited opens the rest.", de: "Mit Basis bist du geschützt. Unlimited öffnet den Rest.")
    static let aTitlePlainEm = lang("the rest", de: "den Rest")
    /// The hard paywall's A titles: the first column is "Locked", not "Basic".
    static func aHardTitle(_ days: Int) -> String { lang("Unlure keeps the door shut. Unlimited wins back \(days) days a year.", de: (days == 1 ? "Unlure hält die Tür geschlossen. Unlimited holt dir 1 Tag im Jahr zurück." : "Unlure hält die Tür geschlossen. Unlimited holt dir \(days) Tage im Jahr zurück.")) }
    static func aHardTitleEm(_ days: Int) -> String { lang("\(days) days", de: (days == 1 ? "1 Tag" : "\(days) Tage")) }
    static let aHardTitlePlain = lang("Unlure keeps the door shut. Unlimited opens everything.", de: "Unlure hält die Tür geschlossen. Unlimited öffnet alles.")
    static let aHardTitlePlainEm = lang("everything", de: "alles")
    static let aHardFree = lang("Locked", de: "Gesperrt")
    static let aFree = lang("Basic", de: "Basis")
    static let aPlus = "Unlimited"
    static let aRowAdult = lang("Adult content blocked", de: "Erwachseneninhalte gesperrt")
    static let aRowHelp = lang("Breathe, the lock, guardian", de: "Atmen, Sperre, Vertrauensperson")
    static let aRowFocus = lang("Focus a day", de: "Fokus pro Tag")
    static let aRowHistory = lang("History", de: "Verlauf")
    static let aRowWeek = lang("Week", de: "Woche")
    static let aRowAll = lang("All", de: "Alles")
    static let aRowReport = lang("Sunday report", de: "Sonntagsbericht")

    // MARK: B · List
    static let bTitle = lang("Everything, unlimited.", de: "Alles, unbegrenzt.")
    static let bTitleEm = lang("unlimited", de: "unbegrenzt")

    // MARK: C · Your 30 days
    static let cEyebrow = lang("30 days with Unlimited", de: "30 Tage mit Unlimited")
    static func cTitle(_ days: Int) -> String { lang("Win back \(days) days this year.", de: (days == 1 ? "Hol dir dieses Jahr 1 Tag zurück." : "Hol dir dieses Jahr \(days) Tage zurück.")) }
    static func cTitleEm(_ days: Int) -> String { lang("\(days) days", de: (days == 1 ? "1 Tag" : "\(days) Tage")) }
    static let cTitlePlain = lang("Thirty days, one tree at a time.", de: "Dreißig Tage, ein Baum nach dem anderen.")
    static let cTitlePlainEm = lang("one tree", de: "ein Baum")
    static let cToday = lang("Today", de: "Heute")
    static func cDay(_ date: String, _ day: Int) -> String { lang("\(date) · Day \(day)", de: "\(date) · Tag \(day)") }
    static let cStop1 = lang("Your first seed is planted.", de: "Dein erster Samen ist gepflanzt.")
    static let cStop1Plus = lang("Focus as long as you need", de: "Fokus, so lange du brauchst")
    static let cStop2 = lang("Evenings feel longer.", de: "Die Abende fühlen sich länger an.")
    static let cStop3 = lang("Feeds stop pulling first thing.", de: "Morgens ziehen dich Feeds nicht mehr als Erstes.")
    static let cStop4 = lang("A great tree, planted for good.", de: "Ein großer Baum, für immer gepflanzt.")
    static let cTitle2 = lang("Keep every feed on your terms.", de: "Jeder Feed nach deinen Regeln.")
    static let cTitle2Em = lang("on your terms", de: "nach deinen Regeln")
    static let cGo = lang("Start my 30 days", de: "Meine 30 Tage starten")

    // MARK: D · Try it first
    static func dTitle(_ days: Int) -> String { lang(days == 7 ? "Try Unlimited for a week." : "Try Unlimited for \(days) days.", de: (days == 7 ? "Teste Unlimited eine Woche." : (days == 1 ? "Teste Unlimited 1 Tag." : "Teste Unlimited \(days) Tage."))) }
    static func dTitleEm(_ days: Int) -> String { lang(days == 7 ? "for a week" : (days == 1 ? "for 1 day" : "for \(days) days"), de: (days == 7 ? "eine Woche" : (days == 1 ? "1 Tag" : "\(days) Tage"))) }
    static let dSub = lang("We tell you before you pay anything.", de: "Wir sagen dir Bescheid, bevor du etwas zahlst.")
    static let dToday = lang("All of Unlimited opens. No payment due now.", de: "Ganz Unlimited ist offen. Jetzt ist nichts zu zahlen.")
    static let dRemind = lang("We remind you, once.", de: "Wir erinnern dich, einmal.")
    static func dCharge(_ priceWithPeriod: String) -> String { lang("\(priceWithPeriod), unless you cancel.", de: "\(priceWithPeriod), außer du kündigst.") }
    static let dNoPayment = lang("No payment due now", de: "Jetzt ist nichts zu zahlen")
    static func dAfter(_ priceWithPeriod: String, _ days: Int) -> String { lang("\(priceWithPeriod) after a \(days)-day trial", de: (days == 1 ? "\(priceWithPeriod) nach 1 Testtag" : "\(priceWithPeriod) nach \(days) Testtagen")) }

    // MARK: Exit sheets
    static let exitYear = lang("Not ready for a year?", de: "Noch nicht bereit für ein Jahr?")
    static let exitYearEm = lang("a year", de: "ein Jahr")
    static let exitMonth = lang("Not ready for a month?", de: "Noch nicht bereit für einen Monat?")
    static let exitMonthEm = lang("a month", de: "einen Monat")
    static let exitYearSub = lang("Try a month instead, or keep Basic.", de: "Probier lieber einen Monat oder bleib bei Basis.")
    static let exitMonthSub = lang("Try one week instead, or keep Basic.", de: "Probier lieber eine Woche oder bleib bei Basis.")
    /// The hard paywall's exit sheets: there is no Basic to keep, so the sub just names the smaller step.
    static let exitYearSubHard = lang("Try a month instead — same free days.", de: "Probier lieber einen Monat — gleiche Freitage.")
    static let exitMonthSubHard = lang("Try one week instead — same free days.", de: "Probier lieber eine Woche — gleiche Freitage.")
    static let exitMonthGo = lang("Try a month", de: "Monatsabo testen")
    static let exitWeekGo = lang("Start my trial week", de: "Probewoche starten")
    static let exitStay = lang("Stay on Basic. Everything you set up keeps working.", de: "Bei Basis bleiben. Alles Eingerichtete läuft weiter.")
    static let exitFree = lang("Basic stays yours.", de: "Basis bleibt deins.")
    static let exitFreeEm = lang("yours", de: "deins")
    static let exitFreeSub = lang("Adult blocking, Breathe, the lock and a daily focus keep working. Unlimited waits in You.", de: "Der Erwachsenenfilter, Atmen, die Sperre und ein Fokus am Tag laufen weiter. Unlimited wartet unter „Du“.")
    /// The hard paywall's fallback exit sheet: no Basic to keep, just the way back.
    static let exitHard = lang("Unlure is Unlimited.", de: "Unlure ist Unlimited.")
    static let exitHardEm = lang("Unlimited", de: "Unlimited")
    static let exitHardSub = lang("Protection, your forest, Focus and Help now all run inside it.", de: "Schutz, dein Wald, Fokus und Hilfe laufen alle darin.")
    static let exitHardStay = lang("Keep the plans in sight", de: "Tarife im Blick behalten")
    static let keepFree = lang("Keep Basic", de: "Basis behalten")
    static let backToPlus = lang("Back to Unlimited", de: "Zurück zu Unlimited")

    // MARK: Plus is on
    static let onTitle = lang("Unlimited is on.", de: "Unlimited ist an.")
    static func onTrial(_ remind: String, _ charge: String) -> String { lang("We remind you on \(remind). Nothing is charged before \(charge).", de: "Am \(remind) erinnern wir dich. Vor dem \(charge) wird nichts abgebucht.") }
    static let onPaid = lang("Everything is open.", de: "Alles ist offen.")
    static let onRule = lang("Add a rule", de: "Regel hinzufügen")
    static let onToday = lang("Go to Today", de: "Zu Heute")

    // MARK: The gift
    static let giftNoteTitle = lang("A gift for you", de: "Ein Geschenk für dich")
    static let giftNoteStore = lang("Your first month of Unlimited is on us.", de: "Dein erster Monat Unlimited geht auf uns.")
    static let giftNoteNoCard = lang("A month of Unlimited. No card, nothing to cancel.", de: "Ein Monat Unlimited. Ohne Karte, nichts zu kündigen.")
    static let giftEyebrow = lang("A gift", de: "Ein Geschenk")
    static let giftHTitle = lang("Your first month is on us.", de: "Dein erster Monat geht auf uns.")
    static let giftHTitleEm = lang("month", de: "Monat")
    static let giftHRemind = lang("We remind you, once.", de: "Wir erinnern dich, einmal.")
    static let giftHStarts = lang("Your plan starts, unless you cancel.", de: "Dein Abo startet, außer du kündigst.")
    static let giftHGo = lang("Open my month", de: "Meinen Monat starten")
    static let giftNotNow = lang("Not now", de: "Nicht jetzt")
    static let giftITitle = lang("A month of Unlimited, no card.", de: "Ein Monat Unlimited, ohne Karte.")
    static let giftITitleEm = lang("no card", de: "ohne Karte")
    static let giftISub = lang("Nothing to pay. It ends by itself.", de: "Nichts zu zahlen. Er endet von selbst.")
    static let giftIGo = lang("Open my month", de: "Meinen Monat starten")
    static func giftIEnds(_ date: String) -> String { lang("On \(date) Unlimited ends. Nothing is ever charged.", de: "Am \(date) endet Unlimited. Es wird nie etwas abgebucht.") }
    static func giftIOn(_ date: String) -> String { lang("Unlimited is on until \(date). Nothing is ever charged.", de: "Unlimited ist bis zum \(date) an. Es wird nie etwas abgebucht.") }
    static let giftEndTitle = lang("Your Unlimited month ends today.", de: "Dein Unlimited-Monat endet heute.")
    static let giftEndTitleEm = lang("ends today", de: "endet heute")
    static let giftEndSub = lang("Everything you saved keeps working.", de: "Alles Gespeicherte läuft weiter.")
    static let giftEndKeep = lang("Keep Unlimited", de: "Unlimited behalten")
    static let giftCardTitle = lang("A gift is waiting", de: "Ein Geschenk wartet")
    static let giftCardStore = lang("Your first month of Unlimited, on us", de: "Dein erster Monat Unlimited, geht auf uns")
    static let giftCardNoCard = lang("A month of Unlimited, no card", de: "Ein Monat Unlimited, ohne Karte")
    static let giftCardEnd = lang("Your Unlimited month ends today", de: "Dein Unlimited-Monat endet heute")
    static let giftDismiss = lang("Dismiss", de: "Ausblenden")

    // MARK: The trial's one reminder
    static func trialNoteTitle(_ date: String) -> String { lang("Your Unlimited trial ends on \(date)", de: "Deine Unlimited-Testphase endet am \(date)") }
    static let trialNoteBody = lang("Nothing to do if you keep it. To stop, cancel in your Apple account.", de: "Nichts zu tun, wenn du sie behältst. Zum Beenden kündige in deinem Apple Account.")

    // MARK: The win-back (a lapsed Unlimited)
    static let winBackNoteTitle = lang("A month on us", de: "Ein Monat auf uns")
    static let winBackNoteBody = lang("Your Unlimited has ended. Come back for a free month — no card, nothing to cancel.", de: "Dein Unlimited ist zu Ende. Komm zurück für einen Gratismonat – ohne Karte, nichts zu kündigen.")

    // MARK: Design F, the hero (11 Dec)
    static let fTitle = lang("Keep your tree growing.", de: "Lass deinen Baum wachsen.")
    static let fTitleEm = lang("growing", de: "wachsen")
    static func fBack(_ days: Int) -> String { lang("Halve your feeds and win back \(days) days a year.", de: "Halbiere deine Feeds und hol dir \(days) Tage im Jahr zurück.") }
    static let fIncludedLabel = lang("Everything in Unlimited", de: "Alles in Unlimited")
    static let fIncluded: [(art: String, title: String, line: String)] = [
        ("obj_eye", lang("Adult content closed", de: "Erwachseneninhalte gesperrt"), lang("Adult sites and searches stay shut.", de: "Seiten und Suchen ab 18 bleiben zu.")),
        ("obj_hourglass", lang("A pause before the feeds", de: "Eine Pause vor den Feeds"), lang("The apps that pull you wait for one breath.", de: "Die Apps, die dich ziehen, warten einen Atemzug.")),
        ("obj_infinity", lang("Unlimited Focus", de: "Unbegrenzter Fokus"), lang("Close everything and do the work.", de: "Alles zu, und du machst die Arbeit.")),
        ("obj_lifebuoy", lang("Help in the hard moment", de: "Hilfe im schweren Moment"), lang("A breath and your own reason, one tap away.", de: "Ein Atemzug und dein eigener Grund, ein Tipp entfernt.")),
        ("obj_sprout", lang("A tree for every clean day", de: "Ein Baum für jeden sauberen Tag"), lang("Your forest grows. A slip never erases it.", de: "Dein Wald wächst. Ein Ausrutscher löscht ihn nie.")),
        ("obj_bell", lang("Sunday report", de: "Sonntagsbericht"), lang("Your week in one calm look.", de: "Deine Woche auf einen ruhigen Blick.")),
    ]
    static func fSave(_ percent: Int) -> String { lang("SAVE \(percent)%", de: "\(percent) % SPAREN") }
    static let fBilledWeekly = lang("Billed every week", de: "Jede Woche abgerechnet")
    static let fStalled = lang("Prices did not load.", de: "Die Preise wurden nicht geladen.")
    static let fTryAgain = lang("Try again", de: "Erneut versuchen")
    // "Can't pay right now?"
    static let cantPay = lang("Can’t pay right now?", de: "Gerade kein Geld dafür?")
    static let cantPayTitle = lang("Money should not keep you out.", de: "Geld soll dich nicht aussperren.")
    static let cantPayTitleEm = lang("keep you out", de: "aussperren")
    static let cantPayBody = lang("Write to us in one line. We send you a pass for Unlimited.", de: "Schreib uns eine Zeile. Wir schicken dir einen Zugang zu Unlimited.")
    static let cantPayAsk = lang("Ask for a pass", de: "Um einen Zugang bitten")
    static let cantPayFine = lang("Opens your mail. We read every one and never ask why.", de: "Öffnet deine Mail. Wir lesen jede und fragen nie nach dem Grund.")
    static let cantPaySubject = lang("Unlure pass request", de: "Unlure Zugang")
}
