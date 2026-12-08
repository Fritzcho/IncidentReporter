import SwiftUI

/// Compact profile header shown at the top of `MyPageView`.
/// Displays avatar/initials, display name (or Guest Mode), verified seal, active tier pill,
/// and a trailing chevron so it reads cleanly as a tappable account row without cluttering the page.
struct AccountMembershipCard: View {
    let isSignedIn: Bool
    let displayName: String
    let email: String?
    let tier: SubscriptionTier
    let organizationName: String?
    let isVerifiedReporter: Bool
    let onTap: () -> Void

    private var accentColor: Color {
        tier == .free ? HavnTheme.brand : tier.tintColor
    }

    private var initials: String? {
        guard isSignedIn else { return nil }
        let parts = displayName
            .split(separator: " ")
            .prefix(2)
            .compactMap { $0.first }
        guard !parts.isEmpty else { return nil }
        return String(parts).uppercased()
    }

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(accentColor.opacity(0.16))
                        .frame(width: 48, height: 48)

                    if let initials {
                        Text(initials)
                            .font(.headline.weight(.bold))
                            .foregroundStyle(accentColor)
                    } else {
                        Image(systemName: "person.fill")
                            .font(.title3.weight(.semibold))
                            .foregroundStyle(accentColor)
                    }
                }
                .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 5) {
                        Text(isSignedIn ? displayName : String(localized: "Guest Mode"))
                            .font(.headline)
                            .foregroundStyle(.primary)
                            .lineLimit(1)

                        if isVerifiedReporter {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.caption)
                                .foregroundStyle(HavnTheme.brand)
                                .accessibilityLabel("Verified Reporter")
                        }
                    }

                    if let organizationName, !organizationName.isEmpty {
                        Label(organizationName, systemImage: "building.2.fill")
                            .font(.caption)
                            .foregroundStyle(HavnTheme.partner)
                            .lineLimit(1)
                    } else if let email, !email.isEmpty, isSignedIn {
                        Text(email)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    } else {
                        Text("Sign in to sync membership & verify reports")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(2)
                    }
                }

                Spacer(minLength: 6)

                MembershipBadge(tier: tier, compact: true)

                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, 4)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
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
                onTap: {}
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
                onTap: {}
            )
        }
    }
}
