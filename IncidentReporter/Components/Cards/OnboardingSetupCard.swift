import SwiftUI

/// Interactive quick-setup card for onboarding permissions and safety readiness items.
/// Shows either a granted/completed state badge or a compact action button.
struct OnboardingSetupCard: View {
    let systemImage: String
    let tint: Color
    let title: LocalizedStringKey
    let subtitle: LocalizedStringKey
    let isCompleted: Bool
    let actionLabel: LocalizedStringKey
    let completedLabel: LocalizedStringKey
    var isDisabled: Bool = false
    let onAction: () -> Void

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: isCompleted ? "checkmark.circle.fill" : systemImage)
                .font(.title3.weight(.semibold))
                .foregroundStyle(isCompleted ? HavnTheme.safe : tint)
                .frame(width: 44, height: 44)
                .background(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill((isCompleted ? HavnTheme.safe : tint).opacity(0.14))
                )
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .fixedSize(horizontal: false, vertical: true)

                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer(minLength: 8)

            if isCompleted {
                Label(completedLabel, systemImage: "checkmark")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(HavnTheme.safe)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(HavnTheme.safe.opacity(0.14), in: Capsule())
            } else {
                Button(action: onAction) {
                    Text(actionLabel)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(tint.gradient, in: Capsule())
                }
                .buttonStyle(.plain)
                .disabled(isDisabled)
                .opacity(isDisabled ? 0.5 : 1.0)
            }
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: HavnTheme.cardRadius, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
        )
        .overlay(
            RoundedRectangle(cornerRadius: HavnTheme.cardRadius, style: .continuous)
                .strokeBorder(
                    isCompleted ? HavnTheme.safe.opacity(0.35) : Color.primary.opacity(0.08),
                    lineWidth: 1
                )
        )
    }
}

#Preview {
    VStack(spacing: 12) {
        OnboardingSetupCard(
            systemImage: "location.fill",
            tint: HavnTheme.brand,
            title: "Location Access",
            subtitle: "Show nearby dangers and guide you on safe routes.",
            isCompleted: false,
            actionLabel: "Enable",
            completedLabel: "Enabled"
        ) {}

        OnboardingSetupCard(
            systemImage: "bell.badge.fill",
            tint: HavnTheme.partner,
            title: "Safety Notifications",
            subtitle: "Warn you near dangers and remind you to check in.",
            isCompleted: true,
            actionLabel: "Enable",
            completedLabel: "Enabled"
        ) {}
    }
    .padding()
    .background(Color(.systemGroupedBackground))
}
