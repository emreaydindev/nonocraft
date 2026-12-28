import GoogleMobileAds
import Shared
import UIKit
import UserMessagingPlatform

/// Google Mobile Ads + UMP consent, handed to the shared layer at startup. The shared layer decides
/// when an ad may show (never for Pro, D§11 frequency rules); this only loads and presents them.
/// The shared layer may call from a background coroutine (the interstitial after a win runs on the
/// app scope), so every entry point hops to the main thread; callbacks run there, as `AdService` promises.
///
/// Debug builds accept launch arguments for consent testing: `-ump_eea YES` (pretend to be in the
/// EEA), `-ump_reset YES` (forget the stored consent) and `-ump_test_device <hashed id>`.
@MainActor
final class GoogleAdService: NSObject, AdService {
    let rewardedUnitId: String
    let interstitialUnitId: String
    let nativeUnitId: String

    private var isStarted = false
    private var isSdkStarted = false
    private var rewarded: RewardedAd?
    private var interstitial: InterstitialAd?
    private var isLoadingRewarded = false
    private var isLoadingInterstitial = false
    /// The pending full-screen ad's completion; called once when it closes (true) or fails to show (false).
    private var onFullScreenClosed: ((Bool) -> Void)?
    /// Failed loads in a row; the next try waits longer each time.
    private var failedRewarded = 0
    private var failedInterstitial = 0
    private static let retrySeconds: [Double] = [15, 60, 240]

    private func retryLater(_ failures: Int, _ load: @escaping @MainActor (GoogleAdService) -> Void) {
        guard failures <= Self.retrySeconds.count else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + Self.retrySeconds[failures - 1]) { [weak self] in
            MainActor.assumeIsolated { if let self { load(self) } }
        }
    }

    init(rewardedUnitId: String, interstitialUnitId: String, nativeUnitId: String) {
        self.rewardedUnitId = rewardedUnitId
        self.interstitialUnitId = interstitialUnitId
        self.nativeUnitId = nativeUnitId
    }

    // MARK: AdService

    nonisolated func start(onReady: @escaping () -> Void) {
        onMain { $0.startOnMain(onReady: onReady) }
    }

    nonisolated func canRequestAds() -> Bool {
        ConsentInformation.shared.canRequestAds
    }

    nonisolated func isPrivacyOptionsRequired() -> Bool {
        ConsentInformation.shared.privacyOptionsRequirementStatus == .required
    }

    nonisolated func showPrivacyOptions(onDone: @escaping () -> Void) {
        onMain { service in
            guard let root = TopViewController.find() else { onDone(); return }
            ConsentForm.presentPrivacyOptionsForm(from: root) { [weak service] _ in
                runOnMain {
                    service?.startSdkIfAllowed()
                    onDone()
                }
            }
        }
    }

    nonisolated func showRewarded(userId: String, customData: String, onResult: @escaping (RewardedAdOutcome) -> Void) {
        onMain { service in
            guard let ad = service.rewarded, let root = TopViewController.find() else {
                service.loadRewarded()
                onResult(.notReady)
                return
            }
            service.rewarded = nil
            let options = ServerSideVerificationOptions()
            options.userIdentifier = userId
            options.customRewardText = customData
            ad.serverSideVerificationOptions = options

            var earned = false
            ad.fullScreenContentDelegate = service
            service.onFullScreenClosed = { [weak service] wasShown in
                onResult(earned ? .earned : wasShown ? .dismissed : .failed)
                service?.loadRewarded()
            }
            ad.present(from: root) { earned = true }
        }
    }

    nonisolated func showInterstitial(onClosed: @escaping (InterstitialOutcome) -> Void) {
        onMain { service in
            guard let ad = service.interstitial, let root = TopViewController.find() else {
                service.loadInterstitial()
                onClosed(.notReady)
                return
            }
            service.interstitial = nil
            ad.fullScreenContentDelegate = service
            service.onFullScreenClosed = { [weak service] wasShown in
                onClosed(wasShown ? .shown : .notReady)
                service?.loadInterstitial()
            }
            ad.present(from: root)
        }
    }

    /// Runs [work] on the main thread: now when already there, otherwise on the next main-queue turn.
    nonisolated private func onMain(_ work: @escaping @MainActor (GoogleAdService) -> Void) {
        if Thread.isMainThread {
            MainActor.assumeIsolated { work(self) }
        } else {
            DispatchQueue.main.async { MainActor.assumeIsolated { work(self) } }
        }
    }

    // MARK: Consent and loading

    private func startOnMain(onReady: @escaping () -> Void) {
        guard !isStarted else { onReady(); return }
        isStarted = true

        let parameters = RequestParameters()
        #if DEBUG
        let defaults = UserDefaults.standard
        if defaults.bool(forKey: "ump_reset") { ConsentInformation.shared.reset() }
        if defaults.bool(forKey: "ump_eea") {
            let debug = DebugSettings()
            debug.geography = .EEA
            if let device = defaults.string(forKey: "ump_test_device") { debug.testDeviceIdentifiers = [device] }
            parameters.debugSettings = debug
        }
        #endif

        // Ads already allowed from an earlier launch can start right away.
        startSdkIfAllowed()
        ConsentInformation.shared.requestConsentInfoUpdate(with: parameters) { [weak self] _ in
            runOnMain {
                guard let root = TopViewController.find() else {
                    self?.startSdkIfAllowed()
                    onReady()
                    return
                }
                ConsentForm.loadAndPresentIfRequired(from: root) { _ in
                    runOnMain {
                        self?.startSdkIfAllowed()
                        onReady()
                    }
                }
            }
        }
    }

    private func startSdkIfAllowed() {
        guard ConsentInformation.shared.canRequestAds, !isSdkStarted else { return }
        isSdkStarted = true
        MobileAds.shared.start { [weak self] _ in
            runOnMain {
                self?.loadRewarded()
                self?.loadInterstitial()
            }
        }
    }

    private func loadRewarded() {
        guard isSdkStarted, rewarded == nil, !isLoadingRewarded else { return }
        isLoadingRewarded = true
        RewardedAd.load(with: rewardedUnitId, request: Request()) { [weak self] ad, _ in
            runOnMain {
                guard let self else { return }
                self.isLoadingRewarded = false
                self.rewarded = ad
                self.failedRewarded = ad == nil ? self.failedRewarded + 1 : 0
                if ad == nil { self.retryLater(self.failedRewarded) { $0.loadRewarded() } }
            }
        }
    }

    private func loadInterstitial() {
        guard isSdkStarted, interstitial == nil, !isLoadingInterstitial else { return }
        isLoadingInterstitial = true
        InterstitialAd.load(with: interstitialUnitId, request: Request()) { [weak self] ad, _ in
            runOnMain {
                guard let self else { return }
                self.isLoadingInterstitial = false
                self.interstitial = ad
                self.failedInterstitial = ad == nil ? self.failedInterstitial + 1 : 0
                if ad == nil { self.retryLater(self.failedInterstitial) { $0.loadInterstitial() } }
            }
        }
    }

    private func finishFullScreen(wasShown: Bool) {
        let done = onFullScreenClosed
        onFullScreenClosed = nil
        done?(wasShown)
    }
}

extension GoogleAdService: FullScreenContentDelegate {
    nonisolated func adDidDismissFullScreenContent(_ ad: any FullScreenPresentingAd) {
        runOnMain { self.finishFullScreen(wasShown: true) }
    }

    nonisolated func ad(_ ad: any FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: any Error) {
        runOnMain { self.finishFullScreen(wasShown: false) }
    }
}

/// Runs [block] on the main thread, synchronously when already there. SDK callbacks normally arrive on
/// main; this keeps a stray background callback from crashing `MainActor.assumeIsolated`.
func runOnMain(_ block: @escaping @MainActor () -> Void) {
    if Thread.isMainThread {
        MainActor.assumeIsolated(block)
    } else {
        DispatchQueue.main.async { MainActor.assumeIsolated(block) }
    }
}

/// The view controller a full-screen ad or consent form is presented from: the top of whatever the
/// key window shows, including sheets.
enum TopViewController {
    @MainActor
    static func find() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let window = scenes.flatMap(\.windows).first { $0.isKeyWindow } ?? scenes.first?.windows.first
        var top = window?.rootViewController
        while let presented = top?.presentedViewController, !presented.isBeingDismissed {
            top = presented
        }
        return top
    }
}
