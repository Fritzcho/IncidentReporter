import SwiftUI

/// A saved place in a list: icon, the user's label, the address, an optional status pill, and an optional note.
struct SavedPlaceRow: View {
    let systemImage: String
    var tint: Color = HavnTheme.brand
    let title: String
    let address: String
    var detail: Text?
    var badge: LocalizedStringKey?
    var showChevron: Bool = false

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.white)
                .frame(width: 34, height: 34)
                .background(tint.gradient, in: Circle())
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                        .lineLimit(1)

                    if let badge {
                        Text(badge)
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(tint)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(tint.opacity(0.14), in: Capsule())
                    }
                }

                Text(address)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)

                if let detail {
                    detail
                        .font(.caption)
                        .foregroundStyle(tint)
                }
            }

            Spacer(minLength: 4)

            if showChevron {
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
                    .accessibilityHidden(true)
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    List {
        SavedPlaceRow(systemImage: "house.fill", title: "Home", address: "Götgatan 67, Stockholm", showChevron: true)
        SavedPlaceRow(
            systemImage: "moon.zzz.fill",
            tint: HavnTheme.partner,
            title: "Anna's place",
            address: "Odengatan 12",
            detail: Text("Until tomorrow 10:00"),
            badge: "Active",
            showChevron: true
        )
        SavedPlaceRow(systemImage: "mappin", tint: HavnTheme.warning, title: "Work", address: "Kungsgatan 8", showChevron: true)
    }
}
