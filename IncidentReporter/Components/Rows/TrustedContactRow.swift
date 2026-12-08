import SwiftUI

/// A trusted contact in a list, highlighting the primary contact alerted by the Safety Timer.
struct TrustedContactRow: View {
    let name: String
    let phone: String
    var isPrimary: Bool = false
    var showChevron: Bool = false

    private var initials: String? {
        let parts = name
            .split(separator: " ")
            .prefix(2)
            .compactMap { $0.first }
        guard !parts.isEmpty else { return nil }
        return String(parts).uppercased()
    }

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill((isPrimary ? HavnTheme.brand : Color.secondary).opacity(0.16))
                    .frame(width: 34, height: 34)

                if let initials {
                    Text(initials)
                        .font(.caption.weight(.bold))
                        .foregroundStyle(isPrimary ? HavnTheme.brand : .secondary)
                } else {
                    Image(systemName: "person.fill")
                        .font(.subheadline)
                        .foregroundStyle(isPrimary ? HavnTheme.brand : .secondary)
                }
            }
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text(name.isEmpty ? String(localized: "Unnamed Contact") : name)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                Text(phone)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .monospacedDigit()
                    .lineLimit(1)
            }

            Spacer(minLength: 4)

            if isPrimary {
                Text("Primary")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(HavnTheme.brand)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(HavnTheme.brand.opacity(0.14), in: Capsule())
            }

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
        TrustedContactRow(name: "Emma Lind", phone: "+46 70 123 45 67", isPrimary: true, showChevron: true)
        TrustedContactRow(name: "Mamma", phone: "070-765 43 21", showChevron: true)
    }
}
