import Foundation

/// Which app this build is. Hisn (the Islamic edition) and Unrot (the general
/// brainrot blocker) share every line of protection code; only names, the app
/// identifier and the App Group differ, so the two can sit on one iPhone without
/// reading each other's rules. `UNROT` is set by `generate_xcodeproj.py --general`
/// on every target of UnrotMobile.xcodeproj.
enum Edition {
    #if UNROT
    static let isUnrot = true
    #if UNLURE_PERSONAL
    /// The free Personal Team build (`--personal-team`) signs under the owner's
    /// existing app.hisn.safari IDs: Apple allows only ten new App IDs a week.
    static let appIdentifier = "app.hisn.safari"
    #else
    static let appIdentifier = "app.unrot.mobile"
    #endif
    static let appGroup = "group.app.unrot.mobile"
    static let displayName = "Unlure"
    #else
    static let isUnrot = false
    static let appIdentifier = "app.hisn.mobile"
    static let appGroup = "group.app.hisn.mobile"
    static let displayName = "Hisn"
    #endif

    /// Hisn's own words with this edition's name: the shield, notifications and
    /// shared screens were written for Hisn. A no-op in Hisn.
    static func brand(_ text: String) -> String {
        #if UNROT
        return text.replacingOccurrences(of: "Hisn", with: "Unlure")
            .replacingOccurrences(of: "حصن", with: "أنلور")
        #else
        return text
        #endif
    }
}

/// Unlure's second language, German (2026-12-08), for words written in Swift rather than in
/// Localizable.strings. Hisn has no German words, so it is never German there.
enum AppLanguage {
    static let german: Bool = {
        #if UNROT
        let bundle = Bundle.main
        // An extension without its own German table follows the phone's first language.
        if bundle.localizations.contains("de") { return bundle.preferredLocalizations.first == "de" }
        return Locale.preferredLanguages.first?.hasPrefix("de") == true
        #else
        return false
        #endif
    }()
}

/// English or German for a line written in Swift: `lang("Skip", de: "Überspringen")`.
func lang(_ en: String, de: @autoclosure () -> String) -> String {
    AppLanguage.german ? de() : en
}
