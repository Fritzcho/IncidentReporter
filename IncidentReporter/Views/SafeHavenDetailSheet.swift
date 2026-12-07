import SwiftUI
import CoreLocation
import MapKit

struct SafeHavenDetailSheet: View {
    let haven: SafeHaven
    let userLocation: CLLocation?
    /// Starts an in-app safe walking route to this haven when available; falls back to Apple Maps otherwise.
    var onStartSafeRoute: ((MKMapItem) -> Void)? = nil
    @Environment(\.dismiss) private var dismiss

    private var distanceText: String {
        guard let userLocation else { return String(localized: "Unknown distance") }
        let havenLoc = CLLocation(latitude: haven.coordinate.latitude, longitude: haven.coordinate.longitude)
        let distance = userLocation.distance(from: havenLoc)
        if distance < 1000 {
            let walkingMinutes = max(1, Int(distance / 80)) // ~80m per minute walk speed
            return String(localized: "\(Int(distance)) m away • ~\(walkingMinutes) min walk")
        } else {
            return String(localized: "\(distance / 1000, specifier: "%.1f") km away")
        }
    }

    private var destinationMapItem: MKMapItem {
        let location = CLLocation(latitude: haven.coordinate.latitude, longitude: haven.coordinate.longitude)
        let item = MKMapItem(location: location, address: nil)
        item.name = haven.name
        return item
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    // Header
                    VStack(spacing: 10) {
                        Image(systemName: haven.category.systemImage)
                            .font(.title2.weight(.semibold))
                            .foregroundStyle(.white)
                            .frame(width: 52, height: 52)
                            .background(HavnTheme.safe.gradient, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .accessibilityHidden(true)

                        VStack(spacing: 4) {
                            Text(haven.name)
                                .font(.title2.bold())
                                .multilineTextAlignment(.center)
                                .fixedSize(horizontal: false, vertical: true)

                            Text(haven.category.rawValue)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }

                        Label(distanceText, systemImage: "figure.walk")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(HavnTheme.safe)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(HavnTheme.safe.opacity(0.12), in: Capsule())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.top, 8)

                    // Info Card
                    VStack(spacing: 14) {
                        infoRow(
                            icon: "mappin.and.ellipse",
                            tint: .secondary,
                            label: "Address",
                            value: haven.address
                        )

                        Divider()

                        infoRow(
                            icon: haven.isOpen24Hours ? "clock.badge.checkmark" : "clock",
                            tint: haven.isOpen24Hours ? HavnTheme.safe : HavnTheme.warning,
                            label: "Hours",
                            value: haven.isOpen24Hours ? String(localized: "Open 24/7 • Staffed") : String(localized: "Evening hours")
                        )

                        Divider()

                        infoRow(
                            icon: "shield.lefthalf.filled",
                            tint: HavnTheme.brand,
                            label: "Safety Advice",
                            value: haven.note
                        )
                    }
                    .padding(HavnTheme.cardPadding)
                    .background(
                        Color(.secondarySystemGroupedBackground),
                        in: RoundedRectangle(cornerRadius: HavnTheme.cardRadius, style: .continuous)
                    )
                }
                .padding(.horizontal, HavnTheme.screenPadding)
                .padding(.bottom, 16)
            }
            .safeAreaInset(edge: .bottom) {
                VStack(spacing: 8) {
                    Button {
                        if let onStartSafeRoute {
                            onStartSafeRoute(destinationMapItem)
                            dismiss()
                        } else {
                            openInAppleMaps()
                        }
                    } label: {
                        Label(
                            onStartSafeRoute != nil ? "Safe Route Here" : "Walk Here (Apple Maps)",
                            systemImage: onStartSafeRoute != nil
                                ? "point.bottomleft.forward.to.point.topright.scurvepath.fill"
                                : "arrow.triangle.turn.up.right.diamond.fill"
                        )
                    }
                    .buttonStyle(.havnPrimary(color: HavnTheme.safe))

                    if onStartSafeRoute != nil {
                        Button("Open in Apple Maps") {
                            openInAppleMaps()
                        }
                        .font(.footnote.weight(.medium))
                        .foregroundStyle(.secondary)
                    }
                }
                .padding(.horizontal, HavnTheme.screenPadding)
                .padding(.top, 10)
                .padding(.bottom, 12)
                .background(.bar)
            }
            .navigationTitle("Safe Haven")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func infoRow(icon: String, tint: Color, label: LocalizedStringKey, value: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.headline)
                .foregroundStyle(tint)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(value)
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer(minLength: 0)
        }
    }

    private func openInAppleMaps() {
        destinationMapItem.openInMaps(launchOptions: [
            MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeWalking
        ])
    }
}
