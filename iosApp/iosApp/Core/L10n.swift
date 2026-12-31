import Foundation
import Observation

/// Lookups in `Localizable.xcstrings`. Keys are the same names as Android's `strings.xml`, so both
/// platforms say the same thing; English is the source language, Turkish the translation (D§14).
enum L10n {
    /// The app's languages, by code, each in its own words (Settings › Language).
    static let languages: [(code: String, name: String)] = [("en", "English"), ("tr", "Türkçe")]
    private static let storageKey = "app_language"

    /// Observed, so every view that looks a text up in its body redraws when the language changes.
    @Observable
    final class Store: @unchecked Sendable {
        fileprivate(set) var chosen: String?
        fileprivate(set) var bundle: Bundle

        init(chosen: String?) {
            self.chosen = chosen
            bundle = L10n.bundle(for: chosen)
        }
    }

    private static let store = Store(chosen: UserDefaults.standard.string(forKey: storageKey))

    /// The language picked in Settings; nil follows the iPhone. Set through `setLanguage`.
    static var chosen: String? { store.chosen }
    static var bundle: Bundle { store.bundle }

    /// Dates and numbers in the same language as the texts, with the phone's own formats when it speaks that
    /// language too. Give it to every date: `.formatted()` alone follows the phone, not the app.
    static var locale: Locale {
        Locale.current.language.languageCode?.identifier == languageCode ? .current : Locale(identifier: languageCode)
    }
    /// "en" or "tr": the language the texts are in, for names the shared code translates.
    static var languageCode: String { chosen ?? Bundle.main.preferredLocalizations.first ?? "en" }

    /// Takes effect at once for every text on screen, and
    /// `AppleLanguages` makes the system's own texts and the next launch follow.
    static func setLanguage(_ code: String?) {
        store.chosen = code
        store.bundle = bundle(for: code)
        UserDefaults.standard.set(code, forKey: storageKey)
        if let code {
            UserDefaults.standard.set([code], forKey: "AppleLanguages")
        } else {
            UserDefaults.standard.removeObject(forKey: "AppleLanguages")
        }
    }

    fileprivate static func bundle(for code: String?) -> Bundle {
        code.flatMap { Bundle.main.path(forResource: $0, ofType: "lproj") }.flatMap(Bundle.init(path:)) ?? .main
    }

    /// The text for `key` in the app's current language.
    static func string(_ key: String) -> String {
        bundle.localizedString(forKey: key, value: nil, table: nil)
    }

    /// The text for `key` with its `%lld` / `%@` placeholders filled. Keys with plural variations
    /// pick the form for the number (`NSLocalizedString` keeps the plural rules for the formatter).
    static func format(_ key: String, _ arguments: CVarArg...) -> String {
        String(format: NSLocalizedString(key, bundle: bundle, comment: ""), locale: locale, arguments: arguments)
    }

    /// A deferred lookup for text stored outside a view (models, static lists, announcements); it
    /// resolves in the language that is current when it is shown.
    static func resource(_ key: String) -> LocalizedStringResource {
        LocalizedStringResource(String.LocalizationValue(key), locale: locale, bundle: .atURL(bundle.bundleURL))
    }
}
