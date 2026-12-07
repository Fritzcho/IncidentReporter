import SwiftUI

/// Capsule badge displaying a user's current Havn membership tier (Free, Trygghet Plus, or Partner License).
struct MembershipBadge: View {
    let tier: SubscriptionTier
    var compact: Bool = false

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: tier.systemImage)
                .font(compact ? .system(size: 10, weight: .bold) : .caption2.bold())
            Text(tier.displayTitle)
                .font(compact ? .system(size: 10, weight: .bold) : .caption2.bold())
        }
        .foregroundStyle(tier == .free ? Color.secondary : Color.white)
        .padding(.horizontal, compact ? 7 : 9)
        .padding(.vertical, compact ? 3 : 4)
        .background(
            tier == .free ? Color.secondary.opacity(0.14) : tier.tintColor,
            in: Capsule()
        )
    }
}

#Preview {
    HStack(spacing: 8) {
        MembershipBadge(tier: .free)
        MembershipBadge(tier: .pro)
        MembershipBadge(tier: .b2bOrg)
    }
    .padding()
}
