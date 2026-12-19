import SwiftUI

/// A reusable feature highlight row used on onboarding walkthrough pages.
/// Displays a tinted rounded icon badge alongside a bold title and descriptive subtitle.
struct OnboardingFeatureRow: View {
    let systemImage: String
    let tint: Color
    let title: LocalizedStringKey
    let subtitle: LocalizedStringKey

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            Image(systemName: systemImage)
                .font(.headline.weight(.semibold))
                .foregroundStyle(tint)
                .frame(width: 40, height: 40)
                .background(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(tint.opacity(0.14))
                )
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .fixedSize(horizontal: false, vertical: true)

                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer(minLength: 0)
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: HavnTheme.controlRadius, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
        )
        .overlay(
            RoundedRectangle(cornerRadius: HavnTheme.controlRadius, style: .continuous)
                .strokeBorder(Color.primary.opacity(0.06), lineWidth: 1)
        )
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    VStack(spacing: 12) {
        OnboardingFeatureRow(
            systemImage: "shield.lefthalf.filled",
            tint: HavnTheme.brand,
            title: "Police & Community Alerts",
            subtitle: "Live Swedish Police reports combined with crowdsourced safety alerts."
        )
        OnboardingFeatureRow(
            systemImage: "cross.case.fill",
            tint: HavnTheme.safe,
            title: "Safe Havens",
            subtitle: "Find open 24/7 stores, pharmacies, and staffed transit stations nearby."
        )
    }
    .padding()
    .background(Color(.systemGroupedBackground))
}
