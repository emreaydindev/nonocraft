import FirebaseCore
import FirebaseMessaging
import Shared
import UIKit
import UserNotifications

/// Firebase Cloud Messaging behind the shared `PushMessaging`. Silent when the build has no
/// `GoogleService-Info.plist`. Create it after Firebase is configured and before launch ends, or a tap on a
/// notification that started the app is lost.
@MainActor
final class ApplePushMessaging: NSObject, PushMessaging {
    nonisolated let platform = "ios"

    /// A token arrived or changed: the shared layer registers it for the signed-in account.
    var onTokenChanged: () -> Void = {}

    /// A notification was tapped, with its `link`. A tap that started the app waits until this is set.
    var onOpened: ((String?) -> Void)? {
        didSet {
            guard let onOpened else { return }
            waitingTaps.forEach(onOpened)
            waitingTaps = []
        }
    }

    private var waitingTaps: [String?] = []
    private var isAllowed = false
    private let isAvailable = FirebaseApp.app() != nil

    override init() {
        super.init()
        UNUserNotificationCenter.current().delegate = self
        if isAvailable { Messaging.messaging().delegate = self }
    }

    /// Reads the permission again (it can change in the iPhone's Settings) and asks Apple for the device token.
    func refresh() async {
        let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
        isAllowed = switch status {
        case .authorized, .provisional, .ephemeral: true
        default: false
        }
        if isAllowed { UIApplication.shared.registerForRemoteNotifications() }
    }

    /// The system question. iOS shows it once; later calls answer at once with the player's choice.
    func requestPermission() async {
        _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
        await refresh()
    }

    func didRegister(deviceToken: Data) {
        guard isAvailable else { return }
        Messaging.messaging().apnsToken = deviceToken
        onTokenChanged()
    }

    func open(link: String?) {
        if let onOpened { onOpened(link) } else { waitingTaps.append(link) }
    }

    // MARK: Shared PushMessaging (called on the main thread by the ViewModels)

    nonisolated func notificationsAllowed() -> Bool {
        MainActor.assumeIsolated { isAllowed }
    }

    /// Null until Apple's device token is here; `didRegister` asks the shared layer to try again then.
    nonisolated func __token() async throws -> String? {
        await firebaseToken()
    }

    private func firebaseToken() async -> String? {
        guard isAvailable, Messaging.messaging().apnsToken != nil else { return nil }
        return try? await Messaging.messaging().token()
    }
}

extension ApplePushMessaging: MessagingDelegate {
    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        Task { @MainActor in self.onTokenChanged() }
    }
}

/// Completion handlers, not `async`: the async forms finish off the main thread, and UIKit crashes on that
/// when the tap started the app.
extension ApplePushMessaging: UNUserNotificationCenterDelegate {
    /// With the app open the reminder shows as a banner too, like on Android.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let isTap = response.actionIdentifier == UNNotificationDefaultActionIdentifier
        let link = response.notification.request.content.userInfo["link"] as? String
        DispatchQueue.main.async {
            if isTap { MainActor.assumeIsolated { self.open(link: link) } }
            completionHandler()
        }
    }
}

/// Only here for Apple's device token: SwiftUI has no callback for it, and Firebase's own hook is off.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        AppServices.push?.didRegister(deviceToken: deviceToken)
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
        print("Push registration failed: \(error.localizedDescription)")
    }
}
