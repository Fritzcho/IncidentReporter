import SwiftUI
import MapKit
import CoreLocation

/// In-app Guardian live viewer that lets trusted contacts follow a user's active "Walk With Me" session by share code.
struct GuardianTrackSheet: View {
    let initialShareCode: String

    @Environment(\.dismiss) private var dismiss
    @State private var shareCodeInput: String = ""
    @State private var activeWalk: RemoteActiveWalkDTO?
    @State private var trailCoordinates: [CLLocationCoordinate2D] = []
    @State private var isLoading = false
    @State private var errorMessage: String?
    @State private var cameraPosition: MapCameraPosition = .automatic

    init(initialShareCode: String = "") {
        self.initialShareCode = initialShareCode
        _shareCodeInput = State(initialValue: initialShareCode)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                codeInputHeader

                Divider()

                if let walk = activeWalk {
                    liveWalkContent(walk)
                } else {
                    emptyOrErrorState
                }
            }
            .navigationTitle("Follow a Live Walk")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") {
                        dismiss()
                    }
                }
                if activeWalk != nil {
                    ToolbarItem(placement: .primaryAction) {
                        Button {
                            Task { await fetchWalk(isInitial: false) }
                        } label: {
                            Image(systemName: "arrow.clockwise")
                        }
                        .accessibilityLabel("Refresh walk status")
                    }
                }
            }
            .task(id: activeWalk?.shareCode) {
                guard activeWalk?.shareCode != nil else { return }
                await pollWalkUpdates()
            }
            .onAppear {
                if !initialShareCode.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Task { await fetchWalk(isInitial: true) }
                }
            }
        }
    }

    // MARK: - Code Input Bar

    private var codeInputHeader: some View {
        HStack(spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "dot.radiowaves.left.and.right")
                    .foregroundStyle(.teal)
                TextField("Enter Guardian Code (e.g. HAVN-4829)", text: $shareCodeInput)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .font(.subheadline.monospaced())
                    .submitLabel(.search)
                    .onSubmit {
                        Task { await fetchWalk(isInitial: true) }
                    }

                if !shareCodeInput.isEmpty {
                    Button {
                        shareCodeInput = ""
                        activeWalk = nil
                        trailCoordinates = []
                        errorMessage = nil
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(.secondary)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Clear code")
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 9)
            .background(Color.secondary.opacity(0.12), in: RoundedRectangle(cornerRadius: 10, style: .continuous))

            Button {
                Task { await fetchWalk(isInitial: true) }
            } label: {
                if isLoading {
                    ProgressView()
                        .controlSize(.small)
                        .frame(width: 60)
                } else {
                    Text("Track")
                        .font(.subheadline.bold())
                        .frame(width: 60)
                }
            }
            .buttonStyle(.borderedProminent)
            .tint(.teal)
            .disabled(shareCodeInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isLoading)
        }
        .padding(14)
        .background(Color(uiColor: .systemBackground))
    }

    // MARK: - Live Map & Status Card

    private func liveWalkContent(_ walk: RemoteActiveWalkDTO) -> some View {
        ZStack(alignment: .bottom) {
            Map(position: $cameraPosition) {
                if trailCoordinates.count > 1 {
                    MapPolyline(coordinates: trailCoordinates)
                        .stroke(Color.teal, style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
                }

                if let coordinate = walk.coordinate {
                    Annotation(walk.userDisplayName, coordinate: coordinate) {
                        VStack(spacing: 4) {
                            ZStack {
                                Circle()
                                    .fill(statusColor(for: walk.status).opacity(0.25))
                                    .frame(width: 48, height: 48)
                                Circle()
                                    .fill(statusColor(for: walk.status))
                                    .frame(width: 34, height: 34)
                                    .shadow(radius: 4)
                                Image(systemName: statusIcon(for: walk.status))
                                    .font(.subheadline.bold())
                                    .foregroundStyle(.white)
                            }
                            Text(walk.userDisplayName)
                                .font(.caption2.bold())
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(.ultraThinMaterial, in: Capsule())
                        }
                    }
                    .annotationTitles(.hidden)
                }
            }
            .mapControls {
                MapCompass()
                MapScaleView()
            }

            walkStatusOverlayCard(walk)
                .padding(14)
        }
    }

    private func walkStatusOverlayCard(_ walk: RemoteActiveWalkDTO) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: statusIcon(for: walk.status))
                    .font(.title3.bold())
                    .foregroundStyle(.white)
                    .frame(width: 42, height: 42)
                    .background(statusColor(for: walk.status), in: Circle())

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(walk.userDisplayName)
                            .font(.headline)
                        Text(statusBadgeTitle(for: walk.status))
                            .font(.caption2.bold())
                            .foregroundStyle(statusColor(for: walk.status))
                            .padding(.horizontal, 8)
                            .padding(.vertical, 2)
                            .background(statusColor(for: walk.status).opacity(0.15), in: Capsule())
                    }

                    if let destination = walk.destinationNote, !destination.isEmpty {
                        Label("Heading to \(destination)", systemImage: "flag.checkered")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    } else {
                        Text("Live Guardian Tracking • \(walk.shareCode)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                Spacer()
            }

            Divider()

            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("LAST GPS UPDATE")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Text("\(walk.updatedAt, style: .relative) ago")
                        .font(.caption.weight(.medium))
                }

                Spacer()

                if let targetEnd = walk.targetEndTime {
                    VStack(alignment: .trailing, spacing: 2) {
                        Text("CHECK-IN DEADLINE")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(.secondary)
                        Text(targetEnd, style: .time)
                            .font(.caption.monospacedDigit().bold())
                    }
                }
            }

            if let coordinate = walk.coordinate {
                Button {
                    let lat = String(format: "%.5f", coordinate.latitude)
                    let lon = String(format: "%.5f", coordinate.longitude)
                    if let url = URL(string: "https://maps.apple.com/?ll=\(lat),\(lon)&q=\(walk.userDisplayName.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "Walker")") {
                        UIApplication.shared.open(url)
                    }
                } label: {
                    Label("Open Location in Apple Maps", systemImage: "map.fill")
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .tint(statusColor(for: walk.status))
            }
        }
        .padding(16)
        .background(.ultraThickMaterial, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(statusColor(for: walk.status).opacity(0.4), lineWidth: walk.status == "alarm_escalated" ? 2 : 1)
        )
        .shadow(color: .black.opacity(0.15), radius: 10, y: 4)
    }

    // MARK: - Empty / Error View

    private var emptyOrErrorState: some View {
        VStack(spacing: 16) {
            Spacer()

            Image(systemName: errorMessage == nil ? "figure.walk.motion" : "exclamationmark.triangle.fill")
                .font(.system(size: 46))
                .foregroundStyle(errorMessage == nil ? .teal : .orange)

            Text(errorMessage == nil ? "Follow a Friend's Walk Live" : "Walk Not Found")
                .font(.title3.bold())

            Text(
                errorMessage ??
                "Enter the Guardian Share Code (e.g. HAVN-4829) sent by a friend or family member to watch their live GPS location and check-in status."
            )
            .font(.subheadline)
            .foregroundStyle(.secondary)
            .multilineTextAlignment(.center)
            .padding(.horizontal, 32)

            Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: - Helpers & Polling

    private func statusColor(for status: String) -> Color {
        switch status {
        case "completed":
            return .green
        case "alarm_escalated":
            return .red
        default:
            return .teal
        }
    }

    private func statusIcon(for status: String) -> String {
        switch status {
        case "completed":
            return "checkmark.shield.fill"
        case "alarm_escalated":
            return "bell.and.waves.left.and.right.fill"
        default:
            return "figure.walk"
        }
    }

    private func statusBadgeTitle(for status: String) -> LocalizedStringKey {
        switch status {
        case "completed":
            return "Arrived Safely"
        case "alarm_escalated":
            return "SOS • Timer Expired"
        default:
            return "Walking Now"
        }
    }

    private func fetchWalk(isInitial: Bool) async {
        let code = shareCodeInput.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard !code.isEmpty else { return }

        if isInitial {
            isLoading = true
            errorMessage = nil
        }
        defer {
            if isInitial {
                isLoading = false
            }
        }

        do {
            if let fetched = try await SupabaseService.shared.fetchActiveWalk(shareCode: code) {
                let previousCode = activeWalk?.shareCode
                activeWalk = fetched
                errorMessage = nil

                if let coord = fetched.coordinate {
                    if previousCode != fetched.shareCode {
                        trailCoordinates = [coord]
                    } else if let last = trailCoordinates.last {
                        let dist = CLLocation(latitude: last.latitude, longitude: last.longitude)
                            .distance(from: CLLocation(latitude: coord.latitude, longitude: coord.longitude))
                        if dist >= 3 {
                            trailCoordinates.append(coord)
                        }
                    } else {
                        trailCoordinates.append(coord)
                    }

                    if isInitial || previousCode != fetched.shareCode {
                        withAnimation {
                            cameraPosition = .region(
                                MKCoordinateRegion(
                                    center: coord,
                                    span: MKCoordinateSpan(latitudeDelta: 0.008, longitudeDelta: 0.008)
                                )
                            )
                        }
                    }
                }
            } else if isInitial {
                activeWalk = nil
                errorMessage = "No active or recent walk found with code \(code). Double-check the code and try again."
            }
        } catch {
            if isInitial {
                errorMessage = error.localizedDescription
            }
        }
    }

    private func pollWalkUpdates() async {
        while !Task.isCancelled {
            try? await Task.sleep(for: .seconds(8))
            guard !Task.isCancelled else { return }
            guard let current = activeWalk, current.status == "active" else { continue }
            await fetchWalk(isInitial: false)
        }
    }
}

#Preview {
    GuardianTrackSheet()
}
