import Foundation

/// The Plus paywalls' words (design/unlure-paywall-2026-12-06: index.html and BUILD.md), English
/// only like the setup (`S3T`), and the same wording as Android's strings_unlure_paywall.xml.
/// Prices are never written here: every amount comes from the App Store (`PlusPlan`).
///
/// A title with a gold, slanted part names that part in its `…Em` neighbour.
enum PWT {
    // MARK: Plans
    static let yearly = "Yearly"
    static let monthly = "Monthly"
    static let weekly = "Weekly"
    static let once = "Once"
    static let perYear = "a year"
    static let perMonth = "a month"
    static let perWeek = "a week"
    static let perOnce = "once"
    static func aMonth(_ price: String) -> String { "\(price) a month" }
    static func aWeek(_ price: String) -> String { "\(price) a week" }
    static func aWeekSave(_ price: String, _ save: Int) -> String { "\(price) a week · save \(save)%" }
    static func saveMonth(_ save: Int, _ price: String) -> String { "Save \(save)% · \(price) a month" }
    static func thenAMonth(_ price: String) -> String { "Then \(price) a month" }
    static func daysFree(_ days: Int) -> String { "\(days) days free" }
    static func daysFreeBadge(_ days: Int) -> String { "\(days) DAYS FREE" }
    static let weekFree = "First week free"
    static let weekFreeBadge = "WEEK 1 FREE"
    static let monthFree = "1 month free"
    static let monthFreeBadge = "1 MONTH FREE"
    static let onceSub = "Yours for good, nothing renews"
    static let stopAnyMonth = "Stop any month"
    static let stopAnyWeek = "Stop any week"

    // MARK: Terms under the button (iPhone: the Apple account)
    static let renews = "Renews until cancelled in your Apple account."
    static func termsTrial(_ free: String, _ price: String) -> String { "\(free) free, then \(price). \(renews)" }
    static func termsNow(_ price: String) -> String { "\(price), starting today. \(renews)" }
    static func termsOnce(_ price: String) -> String { "\(price) once. Nothing renews." }
    static func nDays(_ days: Int) -> String { "\(days) days" }
    static let firstWeek = "First week"
    static func priceYear(_ price: String) -> String { "\(price) a year" }
    static func priceMonth(_ price: String) -> String { "\(price) a month" }
    static func priceWeek(_ price: String) -> String { "\(price) a week" }

    // MARK: Shared pieces
    static let close = "Close"
    static let next = "Continue"
    static func tryFree(_ days: Int) -> String { "Try \(days) days free" }
    static let free = "Continue with Free"
    static let restore = "Restore"
    static let terms = "Terms"
    static let privacy = "Privacy"
    static let allPlans = "All plans"
    static let otherPlans = "other plans"
    static let noCommitment = "No commitment. Cancel anytime."
    static let adultFree = "Adult blocking stays free, for good."
    static let unreachable = "The App Store can’t be reached right now. Everything free keeps working."
    static let loading = "Asking the App Store for prices…"
    static let featRules = "Every app rule"
    static func featRulesSub(_ free: Int) -> String { "Free keeps \(free)" }
    static let coming = "COMING"
    static let comingCoach = "AI coach"
    static let comingCommunity = "Community"
    static let comingDevices = "All devices"
    static let restored = "Purchases checked with the App Store."

    // MARK: A · Table
    static func aTitle(_ days: Int) -> String { "Free keeps you safe. Plus wins back \(days) days a year." }
    static func aTitleEm(_ days: Int) -> String { "\(days) days" }
    static let aTitlePlain = "Free keeps you safe. Plus adds every rule."
    static let aTitlePlainEm = "every rule"
    static let aFree = "Free"
    static let aPlus = "Plus"
    static let aRowAdult = "Adult content blocked"
    static let aRowHelp = "Breathe, the lock, guardian"
    static let aRowRules = "App waits and limits"
    static let aRowAll = "All"
    static let aRowComing = "Coach, community, all devices"
    static let aComing = "Coming"

    // MARK: B · List
    static let bTitle = "Every rule you need."
    static let bTitleEm = "you need"

    // MARK: C · Your 30 days
    static let cEyebrow = "30 days with Plus"
    static func cTitle(_ days: Int) -> String { "Win back \(days) days this year." }
    static func cTitleEm(_ days: Int) -> String { "\(days) days" }
    static let cTitlePlain = "Thirty days, one tree at a time."
    static let cTitlePlainEm = "one tree"
    static let cToday = "Today"
    static func cDay(_ date: String, _ day: Int) -> String { "\(date) · Day \(day)" }
    static let cStop1 = "Your first seed is planted."
    static let cStop1Plus = "Every app gets its own rule"
    static let cStop2 = "Evenings feel longer."
    static let cStop3 = "Feeds stop pulling first thing."
    static let cStop4 = "A great tree, planted for good."
    static let cTitle2 = "Keep every feed on your terms."
    static let cTitle2Em = "on your terms"
    static let cGo = "Start my 30 days"

    // MARK: D · Try it first
    static let dTitle = "Try Plus for free."
    static let dTitleEm = "for free"
    static let dSub = "We tell you before you pay anything."
    static let dToday = "Every Plus rule opens. No payment due now."
    static let dRemind = "We remind you, once."
    static func dCharge(_ priceWithPeriod: String) -> String { "\(priceWithPeriod), unless you cancel." }
    static let dNoPayment = "No payment due now"
    static func dAfter(_ priceWithPeriod: String, _ days: Int) -> String { "\(priceWithPeriod) after \(days) free days" }

    // MARK: Exit sheets
    static let exitYear = "Not ready for a year?"
    static let exitYearEm = "a year"
    static let exitMonth = "Not ready for a month?"
    static let exitMonthEm = "a month"
    static let exitYearSub = "Try a month instead, or keep Free."
    static let exitMonthSub = "Try one week instead, or keep Free."
    static let exitMonthGo = "Try a month free"
    static let exitWeekGo = "Start my free week"
    static let exitStay = "Stay on Free. Everything you set up keeps working."
    static let exitFree = "Free stays yours."
    static let exitFreeEm = "yours"
    static let exitFreeSub = "Adult blocking, Breathe, the lock and three rules keep working. Plus waits in You."
    static let keepFree = "Keep Free"
    static let backToPlus = "Back to Plus"

    // MARK: Plus is on
    static let onTitle = "Plus is on."
    static func onTrial(_ remind: String, _ charge: String) -> String { "We remind you on \(remind). Nothing is charged before \(charge)." }
    static let onPaid = "Every rule is open."
    static let onRule = "Add a rule"
    static let onToday = "Go to Today"

    // MARK: The gift
    static let giftNoteTitle = "A gift for you"
    static let giftNoteStore = "Your first month of Plus is free."
    static let giftNoteNoCard = "A month of Plus. No card, nothing to cancel."
    static let giftEyebrow = "A gift"
    static let giftHTitle = "Your first month is on us."
    static let giftHTitleEm = "month"
    static let giftHRemind = "We remind you, once."
    static let giftHStarts = "Your plan starts, unless you cancel."
    static let giftHGo = "Open my free month"
    static let giftNotNow = "Not now"
    static let giftITitle = "A month of Plus, no card."
    static let giftITitleEm = "no card"
    static let giftISub = "Nothing to pay. It ends by itself."
    static let giftIGo = "Open my month"
    static func giftIEnds(_ date: String) -> String { "On \(date) Plus ends. Nothing is ever charged." }
    static func giftIOn(_ date: String) -> String { "Plus is on until \(date). Nothing is ever charged." }
    static let giftEndTitle = "Your Plus month ends today."
    static let giftEndTitleEm = "ends today"
    static let giftEndSub = "Every rule you made keeps working. New ones past three need Plus."
    static let giftEndKeep = "Keep Plus"
    static let giftCardTitle = "A gift is waiting"
    static let giftCardStore = "Your first month of Plus, free"
    static let giftCardNoCard = "A month of Plus, no card"
    static let giftCardEnd = "Your Plus month ends today"
    static let giftDismiss = "Dismiss"

    // MARK: The trial's one reminder
    static func trialNoteTitle(_ date: String) -> String { "Your Plus trial ends on \(date)" }
    static let trialNoteBody = "Nothing to do if you keep it. To stop, cancel in your Apple account."
}
