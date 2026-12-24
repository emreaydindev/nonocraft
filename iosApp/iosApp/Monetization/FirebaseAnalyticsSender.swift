import FirebaseAnalytics
import FirebaseCore
import Shared

/// Firebase Analytics behind the shared `AnalyticsSender`. Silent when the build has no `GoogleService-Info.plist`.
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
        if isAvailable { Analytics.setAnalyticsCollectionEnabled(isEnabled) }
    }

    func reset() {
        if isAvailable { Analytics.resetAnalyticsData() }
    }

    func send(name: String, params: [String: Any]) {
        if isAvailable { Analytics.logEvent(name, parameters: params) }
    }
}
