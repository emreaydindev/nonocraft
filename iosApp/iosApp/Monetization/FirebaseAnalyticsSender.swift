import FirebaseAnalytics
import FirebaseCore
import FirebaseCrashlytics
import Shared

/// Firebase Analytics and Crashlytics behind the shared `AnalyticsSender`. Silent when the build has no `GoogleService-Info.plist`.
final class FirebaseAnalyticsSender: AnalyticsSender {
    private let isAvailable: Bool

    init() {
        // `configure()` stops the app when the file is missing or broken.
        if let path = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
           let options = FirebaseOptions(contentsOfFile: path) {
            if FirebaseApp.app() == nil { FirebaseApp.configure(options: options) }
            isAvailable = true
        } else {
            isAvailable = false
        }
    }

    func setEnabled(isEnabled: Bool) {
        guard isAvailable else { return }
        Analytics.setAnalyticsCollectionEnabled(isEnabled)
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(isEnabled)
        // Crashlytics keeps crashes on the phone while it is off; a later yes doesn't cover those.
        if !isEnabled { Crashlytics.crashlytics().deleteUnsentReports() }
    }

    func reset() {
        if isAvailable { Analytics.resetAnalyticsData() }
    }

    func send(name: String, params: [String: Any]) {
        if isAvailable { Analytics.logEvent(name, parameters: params) }
    }
}
