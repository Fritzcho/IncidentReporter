import SwiftUI

/// Apple Maps-style unified vertical capsule combining Map Layers & Filters on top
/// with a matched Recenter Location control below, separated by a crisp hairline divider.
struct MapControlCapsule: View {
    let hasCustomFilters: Bool
    let isSyncing: Bool
    let isFollowingUserLocation: Bool
    let isFollowingUserHeading: Bool
    let onOpenLayers: () -> Void
    let onRecenterLocation: () -> Void

    private static let controlSize: CGFloat = 48

    private var locationIconName: String {
        if isFollowingUserHeading {
            return "location.north.line.fill"
        } else if isFollowingUserLocation {
            return "location.fill"
        } else {
            return "location"
        }
    }

    private var locationAccessibilityValue: String {
        if isFollowingUserHeading {
            return String(localized: "Following heading")
        } else if isFollowingUserLocation {
            return String(localized: "Following location")
        } else {
            return String(localized: "Not centered")
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            // Top segment: Map Layers & Filters
            Button(action: onOpenLayers) {
                ZStack {
                    if hasCustomFilters && !isSyncing {
                        Circle()
                            .fill(HavnTheme.brand.opacity(0.14))
                            .frame(width: 34, height: 34)
                    }

                    if isSyncing {
                        ProgressView()
                            .controlSize(.small)
                            .tint(HavnTheme.brand)
                    } else {
                        Image(systemName: "square.3.layers.3d")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(HavnTheme.brand)
                            .overlay(alignment: .topTrailing) {
                                if hasCustomFilters {
                                    Circle()
                                        .fill(HavnTheme.brand)
                                        .frame(width: 9, height: 9)
                                        .overlay(
                                            Circle()
                                                .stroke(Color(.systemBackground), lineWidth: 1.5)
                                        )
                                        .offset(x: 5, y: -4)
                                }
                            }
                    }
                }
                .frame(width: Self.controlSize, height: Self.controlSize)
            }
            .buttonStyle(CapsuleSegmentButtonStyle())
            .accessibilityLabel("Map Layers and Filters")
            .accessibilityValue(
                hasCustomFilters
                    ? String(localized: "Custom filters active")
                    : String(localized: "Default")
            )

            // Crisp inset divider separating Layers and My Location
            Rectangle()
                .fill(Color.primary.opacity(0.14))
                .frame(width: 28, height: 0.75)

            // Bottom segment: Recenter / Follow User Location
            Button(action: onRecenterLocation) {
                Image(systemName: locationIconName)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(HavnTheme.brand)
                    .contentTransition(.symbolEffect(.replace))
                    .frame(width: Self.controlSize, height: Self.controlSize)
            }
            .buttonStyle(CapsuleSegmentButtonStyle())
            .accessibilityLabel("Center on my location")
            .accessibilityValue(locationAccessibilityValue)
        }
        .background(.ultraThickMaterial, in: Capsule())
        .clipShape(Capsule())
        .overlay(
            Capsule()
                .strokeBorder(Color.primary.opacity(0.14), lineWidth: 1)
        )
        .shadow(color: .black.opacity(0.18), radius: 10, x: 0, y: 4)
    }
}

/// Tactile press style for individual segments inside `MapControlCapsule`.
private struct CapsuleSegmentButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(Color.primary.opacity(configuration.isPressed ? 0.08 : 0))
            .scaleEffect(configuration.isPressed ? 0.90 : 1.0)
            .contentShape(Rectangle())
            .animation(.snappy(duration: 0.16), value: configuration.isPressed)
    }
}

#Preview {
    HStack(spacing: 20) {
        MapControlCapsule(
            hasCustomFilters: false,
            isSyncing: false,
            isFollowingUserLocation: false,
            isFollowingUserHeading: false,
            onOpenLayers: {},
            onRecenterLocation: {}
        )

        MapControlCapsule(
            hasCustomFilters: true,
            isSyncing: false,
            isFollowingUserLocation: true,
            isFollowingUserHeading: false,
            onOpenLayers: {},
            onRecenterLocation: {}
        )

        MapControlCapsule(
            hasCustomFilters: false,
            isSyncing: true,
            isFollowingUserLocation: true,
            isFollowingUserHeading: true,
            onOpenLayers: {},
            onRecenterLocation: {}
        )
    }
    .padding(24)
    .background(Color.gray.opacity(0.25))
}
