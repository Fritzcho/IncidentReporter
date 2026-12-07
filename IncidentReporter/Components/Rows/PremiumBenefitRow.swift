import SwiftUI

/// Reusable list row describing a Trygghet Plus / Partner License feature.
struct PremiumBenefitRow: View {
    let feature: PremiumFeature
    var tint: Color = .teal

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(tint.opacity(0.14))
                    .frame(width: 34, height: 34)
                Image(systemName: feature.systemImage)
                    .font(.subheadline.bold())
                    .foregroundStyle(tint)
            }
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text(feature.title)
                    .font(.subheadline.weight(.semibold))
                Text(feature.subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 2)
    }
}

#Preview {
    Form {
        ForEach(PremiumFeature.allCases) { feature in
            PremiumBenefitRow(feature: feature)
        }
    }
}
