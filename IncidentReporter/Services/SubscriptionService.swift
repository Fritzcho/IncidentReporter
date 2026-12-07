import Foundation
import StoreKit
import Observation

/// Manages B2C "Trygghet Plus" subscriptions via StoreKit 2 and merges them with
/// B2B Campus/Workplace organization licenses from `AuthService`.
@Observable
final class SubscriptionService: @unchecked Sendable {
    static let shared = SubscriptionService()

    enum ProductID: String, CaseIterable, Sendable {
        case monthly = "havn.trygghet_plus.monthly"
        case annual = "havn.trygghet_plus.annual"

        var fallbackTitle: String {
            switch self {
            case .monthly: return "Trygghet Plus Monthly"
            case .annual: return "Trygghet Plus Annual"
            }
        }

        var fallbackPrice: String {
            switch self {
            case .monthly: return "€4.99 / mo"
            case .annual: return "€39.99 / yr"
            }
        }
    }

    var products: [Product] = []
    var activeStoreKitProductID: String?
    var storeKitExpirationDate: Date?
    var isLoadingProducts = false
    var isPurchasing = false
    var statusMessage: String?

    private var updatesTask: Task<Void, Never>?

    /// Combined entitlement tier across StoreKit 2 and Supabase B2B / Pro profiles.
    var effectiveTier: SubscriptionTier {
        if AuthService.shared.activeOrganizationName != nil || AuthService.shared.profile?.subscriptionTier == .b2bOrg {
            return .b2bOrg
        }
        if activeStoreKitProductID != nil || AuthService.shared.profile?.subscriptionTier == .pro {
            return .pro
        }
        return .free
    }

    var hasProAccess: Bool {
        effectiveTier.isPremium
    }

    private init() {}

    /// Starts listening for StoreKit 2 transaction updates and loads products & active entitlements.
    func start() async {
        if updatesTask == nil {
            updatesTask = Task.detached(priority: .background) { [weak self] in
                for await result in Transaction.updates {
                    guard let self else { return }
                    await self.handleVerifiedTransactionResult(result)
                }
            }
        }

        await loadProducts()
        await refreshEntitlements()
    }

    /// Loads subscription products from the App Store / StoreKit configuration file.
    func loadProducts() async {
        isLoadingProducts = true
        defer { isLoadingProducts = false }

        do {
            let ids = ProductID.allCases.map(\.rawValue)
            let fetched = try await Product.products(for: ids)
            products = fetched.sorted { $0.price < $1.price }
        } catch {
            // Gracefully fall back to preview pricing when App Store Connect products aren't configured yet
            products = []
        }
    }

    /// Inspects `Transaction.currentEntitlements` to verify active StoreKit 2 subscriptions.
    func refreshEntitlements() async {
        var foundProductID: String?
        var latestExpiration: Date?

        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result,
               transaction.revocationDate == nil,
               ProductID(rawValue: transaction.productID) != nil {
                foundProductID = transaction.productID
                latestExpiration = transaction.expirationDate
            }
        }

        activeStoreKitProductID = foundProductID
        storeKitExpirationDate = latestExpiration

        if foundProductID != nil {
            await AuthService.shared.syncSubscriptionTier(.pro, expiresAt: latestExpiration)
        }
    }

    /// Initiates a StoreKit 2 subscription purchase.
    func purchase(_ product: Product) async {
        isPurchasing = true
        statusMessage = nil
        defer { isPurchasing = false }

        do {
            let result = try await product.purchase()
            switch result {
            case .success(let verification):
                await handleVerifiedTransactionResult(verification)
                statusMessage = "Welcome to Trygghet Plus!"
            case .userCancelled:
                break
            case .pending:
                statusMessage = "Purchase is pending approval."
            @unknown default:
                break
            }
        } catch {
            statusMessage = error.localizedDescription
        }
    }

    /// Restores previous App Store purchases via `AppStore.sync()`.
    func restorePurchases() async {
        isPurchasing = true
        statusMessage = nil
        defer { isPurchasing = false }

        do {
            try await AppStore.sync()
            await refreshEntitlements()
            statusMessage = hasProAccess
                ? "Your Trygghet Plus membership has been restored."
                : "No active App Store subscriptions were found."
        } catch {
            statusMessage = error.localizedDescription
        }
    }

    func product(for id: ProductID) -> Product? {
        products.first { $0.id == id.rawValue }
    }

    private func handleVerifiedTransactionResult(_ result: VerificationResult<Transaction>) async {
        guard case .verified(let transaction) = result else { return }
        await transaction.finish()
        await refreshEntitlements()
    }
}
