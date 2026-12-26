import AppTrackingTransparency
import Foundation
import Shared

/// The native store, ad and push services, created once at launch and handed to the shared layer.
@MainActor
enum AppServices {
    private(set) static var ads: GoogleAdService?
    private(set) static var billing: RevenueCatStoreBilling?
    private(set) static var push: ApplePushMessaging?

    /// Starts Koin with the RevenueCat, Google Mobile Ads and Firebase implementations.
    static func start() {
        let key = (Bundle.main.object(forInfoDictionaryKey: "RevenueCatAPIKey") as? String) ?? ""
        let billing = RevenueCatStoreBilling(apiKey: Shop.isOpen ? key.trimmingCharacters(in: .whitespaces) : "")
        let ads = GoogleAdService(
            rewardedUnitId: adUnit("AdMobRewardedUnit"),
            interstitialUnitId: adUnit("AdMobInterstitialUnit"),
            nativeUnitId: adUnit("AdMobNativeUnit")
        )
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

    /// project.yml picks the ids: real ads only in a store build, Google's test ads everywhere else.
    private static func adUnit(_ key: String) -> String {
        Bundle.main.object(forInfoDictionaryKey: key) as? String ?? ""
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
