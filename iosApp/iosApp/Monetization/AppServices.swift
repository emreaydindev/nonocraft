import AppTrackingTransparency
import Foundation
import Shared

/// The native store, ad and push services, created once at launch and handed to the shared layer.
@MainActor
enum AppServices {
    // Google's sample ad units (test ads only); the real ones come with the production setup.
    private static let rewardedUnit = "ca-app-pub-3940256099942544/1712485313"
    private static let interstitialUnit = "ca-app-pub-3940256099942544/4411468910"
    private static let nativeUnit = "ca-app-pub-3940256099942544/3986624511"

    private(set) static var ads: GoogleAdService?
    private(set) static var billing: RevenueCatStoreBilling?
    private(set) static var push: ApplePushMessaging?

    /// Starts Koin with the RevenueCat, Google Mobile Ads and Firebase implementations.
    static func start() {
        let key = (Bundle.main.object(forInfoDictionaryKey: "RevenueCatAPIKey") as? String) ?? ""
        let billing = RevenueCatStoreBilling(apiKey: key.trimmingCharacters(in: .whitespaces))
        let ads = GoogleAdService(rewardedUnitId: rewardedUnit, interstitialUnitId: interstitialUnit, nativeUnitId: nativeUnit)
        self.billing = billing
        self.ads = ads
        // Configures Firebase, which push needs.
        let analytics = FirebaseAnalyticsSender()
        let push = ApplePushMessaging()
        self.push = push
        KoinHelperKt.doInitKoin(
            billing: billing, ads: ads, push: push, analytics: analytics,
            environment: Bundle.main.object(forInfoDictionaryKey: "NonocraftEnvironment") as? String
        )
    }
}

/// App Tracking Transparency (D§11): asked once, after the player closes their first win. iOS only
/// shows the system prompt while the status is undetermined, so later wins never ask again.
enum TrackingPrompt {
    @MainActor
    static func requestAfterWin() {
        guard ATTrackingManager.trackingAuthorizationStatus == .notDetermined else { return }
        // Wait for the win overlay (and any interstitial) to go, or iOS ignores the request.
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
            guard ATTrackingManager.trackingAuthorizationStatus == .notDetermined else { return }
            ATTrackingManager.requestTrackingAuthorization { _ in }
        }
    }
}
