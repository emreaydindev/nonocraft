import Shared

/// Whether this app sells anything. Closed on iPhone for now (D§3): the paywall, the hint packs and every button
/// that leads to them are hidden, the free limits and the ads stay, and nothing in the app names Pro. Apple rejects
/// "coming soon" features and hints about buying elsewhere, so no text may explain it either.
/// To open the shop: set `isOpen` to true, put the App Store's RevenueCat key in Secrets.xcconfig and submit the
/// products in App Store Connect.
enum Shop {
    static let isOpen = false

    /// Pro features are visible when they can be bought here, or when the account already has them.
    static var showsPro: Bool { isOpen || KoinHelperKt.hasPro() }
}
