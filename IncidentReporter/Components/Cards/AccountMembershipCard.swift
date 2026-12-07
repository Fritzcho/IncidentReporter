import SwiftUI

/// Card shown in `MyPageView` summarizing the user's account state, verified reporter badge,
/// active subscription / B2B organization license, and quick actions.
struct AccountMembershipCard: View {
    let isSignedIn: Bool
    let displayName: String
    let email: String?
    let tier: SubscriptionTier
    let organizationName: String?
    let isVerifiedReporter: Bool
    let onSignIn: () -> Void
    let onOpenMembership: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .center, spacing: 12) {
                ZStack {
                    Circle()
                        .fill(tier.tintColor.opacity(0.16))
                        .frame(width: 46, height: 46)
                    Image(systemName: isSignedIn ? "person.crop.circle.fill" : "person.crop.circle.badge.questionmark")
                        .font(.title2)
                        .foregroundStyle(tier == .free ? Color.teal : tier.tintColor)
                }
                .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(isSignedIn ? displayName : String(localized: "Guest Mode"))
                            .font(.headline)
                            .lineLimit(1)

                        if isVerifiedReporter {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.caption)
                                .foregroundStyle(.teal)
                                .accessibilityLabel("Verified Reporter")
                        }
                    }

                    if let organizationName, !organizationName.isEmpty {
                        Label(organizationName, systemImage: "building.2.fill")
                            .font(.caption)
                            .foregroundStyle(.indigo)
                            .lineLimit(1)
                    } else if let email, !email.isEmpty, isSignedIn {
                        Text(email)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    } else {
                        Text("Using Havn anonymously — core safety is always free")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(2)
                    }
                }

                Spacer(minLength: 4)

                MembershipBadge(tier: tier, compact: true)
            }

            HStack(spacing: 10) {
                if !isSignedIn {
                    Button(action: onSignIn) {
                        Label("Sign In", systemImage: "person.badge.key.fill")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.teal)
                }

                Button(action: onOpenMembership) {
                    Label(
                        tier.isPremium ? "Manage Membership" : "Trygghet Plus & Campus",
                        systemImage: tier.isPremium ? "sparkles" : "crown.fill"
                    )
                    .font(.subheadline.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .tint(tier == .b2bOrg ? .indigo : .teal)
            }
        }
        .padding(.vertical, 4)
    }
}

#Preview {
    Form {
        Section("Guest") {
            AccountMembershipCard(
                isSignedIn: false,
                displayName: "Guest",
                email: nil,
                tier: .free,
                organizationName: nil,
                isVerifiedReporter: false,
                onSignIn: {},
                onOpenMembership: {}
            )
        }
        Section("B2B Partner") {
            AccountMembershipCard(
                isSignedIn: true,
                displayName: "Emma Lindqvist",
                email: "emma@student.uu.se",
                tier: .b2bOrg,
                organizationName: "Uppsala Studentkår",
                isVerifiedReporter: true,
                onSignIn: {},
                onOpenMembership: {}
            )
        }
    }
}
