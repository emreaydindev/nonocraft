import Foundation
import RevenueCat
import Shared

/// The store through RevenueCat (`purchases-ios`), handed to the shared layer at startup. Pro is the
/// RevenueCat entitlement `pro`; hint packs are consumables. Every price comes from the store (D§3).
/// Callbacks run on the main thread, as `StoreBilling` promises.
final class RevenueCatStoreBilling: NSObject, StoreBilling, PurchasesDelegate {
    private static let entitlementId = "pro"

    private let isConfigured: Bool
    private var listener: ((Entitlement) -> Void)?
    /// Products from the last fetch, so a purchase can find the RevenueCat product by id.
    private var products: [String: RevenueCat.StoreProduct] = [:]

    /// [apiKey] empty (no Secrets.xcconfig): the store stays off and every call reports UNAVAILABLE.
    /// A Test Store key counts as empty in a release build: RevenueCat stops the app at launch over it.
    init(apiKey: String) {
        #if DEBUG
        isConfigured = !apiKey.isEmpty
        #else
        isConfigured = !apiKey.isEmpty && !apiKey.hasPrefix("test_")
        #endif
        super.init()
        guard isConfigured else { return }
        #if DEBUG
        Purchases.logLevel = .warn
        #endif
        Purchases.configure(withAPIKey: apiKey)
        Purchases.shared.delegate = self
    }

    // MARK: StoreBilling

    func identify(appUserId: String?) {
        guard isConfigured else { return }
        if let appUserId {
            // Already this user: answer from the cached customer info, so shared code knows Pro is settled.
            guard Purchases.shared.appUserID != appUserId else {
                Purchases.shared.getCustomerInfo { [weak self] info, _ in
                    if let info { self?.publish(info) }
                }
                return
            }
            Purchases.shared.logIn(appUserId) { [weak self] info, _, _ in
                if let info { self?.publish(info) }
            }
        } else if !Purchases.shared.isAnonymous {
            Purchases.shared.logOut { [weak self] info, _ in
                if let info { self?.publish(info) }
            }
        }
    }

    func setEntitlementListener(listener: @escaping (Entitlement) -> Void) {
        self.listener = listener
        guard isConfigured else { return }
        Purchases.shared.getCustomerInfo { [weak self] info, _ in
            if let info { self?.publish(info) }
        }
    }

    func fetchProducts(callback: @escaping (StoreOfferingsResult) -> Void) {
        guard isConfigured else {
            callback(StoreOfferingsResult(products: [], failure: .unavailable))
            return
        }
        Purchases.shared.getOfferings { [weak self] offerings, error in
            guard let self else { return }
            // Every offering's packages, then the known product ids that no offering carries (hint packs
            // usually aren't in the paywall offering), like Android.
            let fromOfferings = (offerings?.all.values.flatMap(\.availablePackages) ?? []).map(\.storeProduct)
            let known = Set(fromOfferings.map(\.productIdentifier))
            let missing = ProductKind.allCases.map(\.productId).filter { !known.contains($0) }
            guard !missing.isEmpty else {
                self.finishFetch(fromOfferings, callback: callback)
                return
            }
            Purchases.shared.getProducts(missing) { found in
                let all = fromOfferings + found
                if all.isEmpty {
                    callback(StoreOfferingsResult(products: [], failure: error.map(Self.failure) ?? .productUnavailable))
                } else {
                    self.finishFetch(all, callback: callback)
                }
            }
        }
    }

    func purchase(productId: String, callback: @escaping (StorePurchaseResult) -> Void) {
        guard isConfigured else {
            callback(StorePurchaseResult(entitlement: nil, cancelled: false, pending: false, failure: .unavailable))
            return
        }
        guard let product = products[productId] else {
            callback(StorePurchaseResult(entitlement: nil, cancelled: false, pending: false, failure: .productUnavailable))
            return
        }
        Purchases.shared.purchase(product: product) { [weak self] _, info, error, userCancelled in
            if userCancelled {
                callback(StorePurchaseResult(entitlement: nil, cancelled: true, pending: false, failure: nil))
            } else if let error {
                let pending = RevenueCat.ErrorCode(rawValue: (error as NSError).code) == .paymentPendingError
                callback(StorePurchaseResult(entitlement: nil, cancelled: false, pending: pending, failure: pending ? nil : Self.failure(error)))
            } else {
                let entitlement = info.map(Self.entitlement) ?? Entitlement(isPro: false, productId: nil, expiresAtMillis: nil, willRenew: false, isTrial: false, managementUrl: nil)
                if let info { self?.publish(info) }
                callback(StorePurchaseResult(entitlement: entitlement, cancelled: false, pending: false, failure: nil))
            }
        }
    }

    func restore(callback: @escaping (StorePurchaseResult) -> Void) {
        guard isConfigured else {
            callback(StorePurchaseResult(entitlement: nil, cancelled: false, pending: false, failure: .unavailable))
            return
        }
        Purchases.shared.restorePurchases { [weak self] info, error in
            if let info {
                self?.publish(info)
                callback(StorePurchaseResult(entitlement: Self.entitlement(info), cancelled: false, pending: false, failure: nil))
            } else {
                callback(StorePurchaseResult(entitlement: nil, cancelled: false, pending: false, failure: error.map(Self.failure) ?? .unknown))
            }
        }
    }

    // MARK: PurchasesDelegate

    func purchases(_ purchases: Purchases, receivedUpdated customerInfo: CustomerInfo) {
        publish(customerInfo)
    }

    // MARK: Mapping

    private func publish(_ info: CustomerInfo) {
        let entitlement = Self.entitlement(info)
        DispatchQueue.main.async { [weak self] in self?.listener?(entitlement) }
    }

    private func finishFetch(_ found: [RevenueCat.StoreProduct], callback: @escaping (StoreOfferingsResult) -> Void) {
        var seen = Set<String>()
        // The same product can sit in several offerings; keep the first.
        let known = found.filter {
            ProductKind.companion.fromProductId(id: $0.productIdentifier) != nil && seen.insert($0.productIdentifier).inserted
        }
        products = Dictionary(known.map { ($0.productIdentifier, $0) }, uniquingKeysWith: { first, _ in first })
        let withTrial = known.filter { Self.trialDays($0) > 0 }.map(\.productIdentifier)
        guard !withTrial.isEmpty else {
            callback(StoreOfferingsResult(products: known.map { Self.product($0, eligible: false) }, failure: nil))
            return
        }
        Purchases.shared.checkTrialOrIntroDiscountEligibility(productIdentifiers: withTrial) { eligibility in
            let mapped = known.map { product in
                Self.product(product, eligible: eligibility[product.productIdentifier]?.status == .eligible)
            }
            DispatchQueue.main.async {
                callback(StoreOfferingsResult(products: mapped, failure: nil))
            }
        }
    }

    private static func product(_ product: RevenueCat.StoreProduct, eligible: Bool) -> Shared.StoreProduct {
        let micros = NSDecimalNumber(decimal: product.price * 1_000_000).int64Value
        let isYearly = ProductKind.companion.fromProductId(id: product.productIdentifier) == .proYearly
        return Shared.StoreProduct(
            id: product.productIdentifier,
            priceText: product.localizedPriceString,
            priceMicros: micros,
            pricePerMonthText: isYearly ? product.localizedPricePerMonth : nil,
            trialDays: Int32(trialDays(product)),
            isTrialEligible: eligible
        )
    }

    /// Length of a free-trial introductory offer in days, 0 when there is none.
    private static func trialDays(_ product: RevenueCat.StoreProduct) -> Int {
        guard let intro = product.introductoryDiscount, intro.paymentMode == .freeTrial else { return 0 }
        let period = intro.subscriptionPeriod
        switch period.unit {
        case .day: return period.value
        case .week: return period.value * 7
        case .month: return period.value * 30
        case .year: return period.value * 365
        @unknown default: return 0
        }
    }

    private static func entitlement(_ info: CustomerInfo) -> Entitlement {
        guard let pro = info.entitlements[entitlementId], pro.isActive else {
            return Entitlement(isPro: false, productId: nil, expiresAtMillis: nil, willRenew: false, isTrial: false,
                               managementUrl: info.managementURL?.absoluteString)
        }
        let expires = pro.expirationDate.map { KotlinLong(value: Int64($0.timeIntervalSince1970 * 1000)) }
        return Entitlement(
            isPro: true,
            productId: pro.productIdentifier,
            expiresAtMillis: expires,
            willRenew: pro.willRenew,
            isTrial: pro.periodType == .trial,
            managementUrl: info.managementURL?.absoluteString
        )
    }

    private static func failure(_ error: Error) -> StoreFailure {
        switch RevenueCat.ErrorCode(rawValue: (error as NSError).code) {
        case .networkError, .offlineConnectionError: return .network
        case .purchaseNotAllowedError, .purchaseInvalidError: return .notAllowed
        case .productNotAvailableForPurchaseError: return .productUnavailable
        case .productAlreadyPurchasedError: return .alreadyOwned
        case .configurationError, .storeProblemError, .invalidCredentialsError, .invalidAppUserIdError: return .unavailable
        default: return .unknown
        }
    }
}
