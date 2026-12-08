import Foundation
import SwiftUI

/// Membership / monetization tier for a Havn user.
enum SubscriptionTier: String, Codable, CaseIterable, Identifiable, Sendable {
    case free = "free"
    case pro = "pro"
    case b2bOrg = "b2b_org"

    var id: String { rawValue }

    var isPremium: Bool {
        self == .pro || self == .b2bOrg
    }

    var displayTitle: LocalizedStringKey {
        switch self {
        case .free:
            return "Free"
        case .pro:
            return "Havn Plus"
        case .b2bOrg:
            return "Partner License"
        }
    }

    var shortSubtitle: LocalizedStringKey {
        switch self {
        case .free:
            return "Core safety map, Polisen feed & local alerts"
        case .pro:
            return "Full Guardian companion & cloud backup"
        case .b2bOrg:
            return "Sponsored by your university or employer"
        }
    }

    var systemImage: String {
        switch self {
        case .free:
            return "shield"
        case .pro:
            return "shield.checkered"
        case .b2bOrg:
            return "building.2.crop.circle.fill"
        }
    }

    var tintColor: Color {
        switch self {
        case .free:
            return .secondary
        case .pro:
            return HavnTheme.brand
        case .b2bOrg:
            return HavnTheme.partner
        }
    }
}

/// Premium features unlocked by Trygghet Plus (B2C) or Campus/Workplace Licenses (B2B).
/// Core personal safety (viewing map, Polisen events, reporting incidents, proximity alerts, local timer)
/// is intentionally never paywalled.
enum PremiumFeature: String, CaseIterable, Identifiable, Sendable {
    case liveWalkSharing
    case cloudVoiceBackup
    case unlimitedFakeCalls
    case crossDeviceSync

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .liveWalkSharing:
            return "Live \"Walk With Me\" Guardian Sharing"
        case .cloudVoiceBackup:
            return "Cloud Voice Memo Backup"
        case .unlimitedFakeCalls:
            return "Unlimited Discreet Fake Call Scenarios"
        case .crossDeviceSync:
            return "Verified Reporter Badge & Cross-Device Sync"
        }
    }

    var subtitle: LocalizedStringKey {
        switch self {
        case .liveWalkSharing:
            return "Stream real-time GPS walks to trusted contacts with check-in deadlines."
        case .cloudVoiceBackup:
            return "Securely back up incident voice recordings in the cloud."
        case .unlimitedFakeCalls:
            return "Customize realistic incoming call callers, timers, and languages."
        case .crossDeviceSync:
            return "Keep your membership and verified status across iPhone and future devices."
        }
    }

    var systemImage: String {
        switch self {
        case .liveWalkSharing:
            return "dot.radiowaves.left.and.right"
        case .cloudVoiceBackup:
            return "waveform.badge.mic"
        case .unlimitedFakeCalls:
            return "phone.badge.waveform.fill"
        case .crossDeviceSync:
            return "checkmark.seal.fill"
        }
    }
}

/// Persisted Supabase GoTrue authentication session stored securely in Keychain.
struct AuthSession: Codable, Equatable, Sendable {
    let accessToken: String
    let refreshToken: String
    let expiresAt: Date
    let userId: String
    let email: String?
    let isAnonymous: Bool

    /// Returns true if the access token has expired or is within 60 seconds of expiry.
    var needsRefresh: Bool {
        expiresAt.timeIntervalSinceNow < 60
    }
}

/// User profile synchronized with Supabase `public.user_profiles`.
struct UserProfile: Codable, Equatable, Sendable {
    let id: String
    var email: String?
    var displayName: String
    var subscriptionTier: SubscriptionTier
    var subscriptionExpiresAt: Date?
    var organizationId: String?
    var organizationName: String?
    var isVerifiedReporter: Bool

    enum CodingKeys: String, CodingKey {
        case id
        case email
        case displayName = "display_name"
        case subscriptionTier = "subscription_tier"
        case subscriptionExpiresAt = "subscription_expires_at"
        case organizationId = "organization_id"
        case organizationName = "organization_name"
        case isVerifiedReporter = "is_verified_reporter"
    }

    init(
        id: String,
        email: String? = nil,
        displayName: String = "",
        subscriptionTier: SubscriptionTier = .free,
        subscriptionExpiresAt: Date? = nil,
        organizationId: String? = nil,
        organizationName: String? = nil,
        isVerifiedReporter: Bool = false
    ) {
        self.id = id
        self.email = email
        self.displayName = displayName
        self.subscriptionTier = subscriptionTier
        self.subscriptionExpiresAt = subscriptionExpiresAt
        self.organizationId = organizationId
        self.organizationName = organizationName
        self.isVerifiedReporter = isVerifiedReporter
    }
}

/// Organization membership returned when redeeming a B2B access code or verified email domain.
struct OrganizationRedemptionResult: Codable, Equatable, Sendable {
    let organizationId: String
    let organizationName: String
    let organizationType: String

    enum CodingKeys: String, CodingKey {
        case organizationId = "organization_id"
        case organizationName = "organization_name"
        case organizationType = "organization_type"
    }
}
