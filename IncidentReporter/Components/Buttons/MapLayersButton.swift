import SwiftUI

/// Compact circular map button that opens the consolidated Map Layers & Filters sheet.
struct MapLayersButton: View {
    let hasCustomFilters: Bool
    let isSyncing: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack(alignment: .topTrailing) {
                Group {
                    if isSyncing {
                        ProgressView()
                            .controlSize(.small)
                    } else {
                        Image(systemName: "square.3.layers.3d")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.primary)
                    }
                }
                .frame(width: 44, height: 44)
                .background(.regularMaterial, in: Circle())
                .overlay(
                    Circle()
                        .strokeBorder(Color.primary.opacity(0.08), lineWidth: 1)
                )
                .shadow(color: .black.opacity(0.14), radius: 6, x: 0, y: 2)

                if hasCustomFilters && !isSyncing {
                    Circle()
                        .fill(HavnTheme.brand)
                        .frame(width: 10, height: 10)
                        .overlay(Circle().stroke(.white, lineWidth: 1.5))
                        .offset(x: -1, y: 1)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Map Layers and Filters")
    }
}

#Preview {
    HStack(spacing: 16) {
        MapLayersButton(hasCustomFilters: false, isSyncing: false) {}
        MapLayersButton(hasCustomFilters: true, isSyncing: false) {}
        MapLayersButton(hasCustomFilters: false, isSyncing: true) {}
    }
    .padding()
}
