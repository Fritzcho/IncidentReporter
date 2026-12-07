import SwiftUI
import CoreLocation
import MapKit

struct IncidentDetailSheet: View {
    let incident: Incident
    let userLocation: CLLocation?
    @Environment(\.dismiss) private var dismiss
    @State private var voiceMemoService = VoiceMemoService.shared
    @State private var ignoredStore = IgnoredIncidentStore.shared

    // Community Verification State (persisted per incident ID)
    @State private var userVote: VerificationVoteType? = nil
    @State private var isVoting: Bool = false
    @State private var resolvedAddress: String? = nil

    private var voteStorageKey: String {
        "incidentVote.\(incident.id.uuidString)"
    }

    private var distanceText: String {
        guard let userLocation else { return String(localized: "Unknown distance") }
        let incidentLoc = CLLocation(latitude: incident.latitude, longitude: incident.longitude)
        let distance = userLocation.distance(from: incidentLoc)
        if distance < 1000 {
            return String(localized: "\(Int(distance)) m away")
        } else {
            return String(format: "%.1f km away", distance / 1000)
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Header card
                    IncidentDetailHeaderView(incident: incident, distanceText: distanceText)

                    // Title
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 6) {
                            Text("Alert Summary")
                                .font(.caption)
                                .foregroundStyle(.secondary)

                            if incident.isPoliceReport {
                                PoliceBadge(size: .regular)
                            }

                            if incident.hasVoiceMemo {
                                VoiceMemoBadge(durationSeconds: incident.audioDurationSeconds)
                            }
                        }

                        Text(incident.title)
                            .font(.title3.bold())
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    // Voice Memo Playback Card
                    if let audioFileName = incident.audioFileName, !audioFileName.isEmpty {
                        VoiceMemoPlayerCard(
                            isPlaying: voiceMemoService.isPlaying,
                            progress: voiceMemoService.playbackProgress,
                            currentTimeText: VoiceMemoService.formatDuration(voiceMemoService.currentPlaybackTime),
                            totalDurationText: VoiceMemoService.formatDuration(
                                incident.audioDurationSeconds ?? voiceMemoService.totalPlaybackDuration
                            ),
                            errorMessage: voiceMemoService.errorMessage
                        ) {
                            voiceMemoService.togglePlayback(for: audioFileName)
                        }
                    }

                    // Community Verification Card
                    CommunityVerificationCard(
                        stillThereCount: incident.stillThereCount,
                        safeNowCount: incident.safeNowCount,
                        hasVoted: userVote != nil,
                        selectedVote: userVote,
                        isSubmitting: isVoting,
                        onVote: { vote in
                            handleVerificationVote(vote)
                        }
                    )

                    // Description / Details
                    if !incident.details.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(incident.isPoliceReport ? "Police Report Details" : "Safety Advisory & Details")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                            Text(incident.details)
                                .font(.body)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }

                    Divider()

                    // Metadata info
                    VStack(spacing: 12) {
                        IncidentMetadataRow(
                            "Report Source",
                            systemImage: incident.isPoliceReport ? "shield.fill" : "shield.lefthalf.filled"
                        ) {
                            Text(
                                incident.isPoliceReport
                                    ? String(localized: "Swedish Police (Official)")
                                    : incident.reportedBy
                            )
                            .fontWeight(.medium)
                            .foregroundStyle(incident.isPoliceReport ? Color.blue : Color.primary)
                        }

                        IncidentMetadataRow(
                            "Threat Level",
                            systemImage: "exclamationmark.shield.fill",
                            value: "\(incident.severity.rawValue) Severity",
                            color: incident.severity.color
                        )

                        IncidentMetadataRow(
                            "Freshness",
                            systemImage: incident.decayStatus.icon,
                            value: "\(incident.decayStatus.rawValue) • \(incident.isExpired ? String(localized: "Older than 24h") : String(localized: "Active risk"))",
                            color: incident.decayStatus == .recent ? HavnTheme.danger : (incident.decayStatus == .expired ? .secondary : HavnTheme.warning)
                        )

                        IncidentMetadataRow("Time Reported", systemImage: "clock") {
                            Text("\(incident.timestamp, style: .relative) ago")
                                .fontWeight(.medium)
                        }

                        IncidentMetadataRow("Area", systemImage: "mappin.and.ellipse") {
                            Text(resolvedAddress ?? String(localized: "Locating street…"))
                                .fontWeight(.medium)
                                .foregroundStyle(resolvedAddress == nil ? .secondary : .primary)
                                .multilineTextAlignment(.trailing)
                        }
                    }
                    .font(.subheadline)

                    Divider()

                    // Per-user dismissal: the warning stays on everyone else's map
                    IgnoreDangerButton(isIgnored: ignoredStore.isIgnored(incident)) {
                        ignoredStore.ignore(incident)
                        dismiss()
                    } onRestore: {
                        ignoredStore.restore(incident)
                    }
                }
                .padding(HavnTheme.screenPadding)
            }
            .navigationTitle(incident.isPoliceReport ? "Police Report" : "Safety Alert")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        voiceMemoService.stopPlayback()
                        dismiss()
                    }
                }
            }
            .task(id: incident.id) {
                loadPersistedVote()
                await resolveAddress()
            }
            .onDisappear {
                voiceMemoService.stopPlayback()
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func loadPersistedVote() {
        if let raw = UserDefaults.standard.string(forKey: voteStorageKey) {
            userVote = VerificationVoteType(rawValue: raw)
        } else {
            userVote = nil
        }
    }

    private func resolveAddress() async {
        let location = CLLocation(latitude: incident.latitude, longitude: incident.longitude)
        guard let request = MKReverseGeocodingRequest(location: location) else { return }
        if let first = try? await request.mapItems.first {
            resolvedAddress = first.addressRepresentations?.fullAddress(includingRegion: false, singleLine: true)
                ?? first.address?.shortAddress
                ?? first.address?.fullAddress
                ?? first.name
        } else {
            resolvedAddress = String(localized: "Stockholm area")
        }
    }

    private func handleVerificationVote(_ vote: VerificationVoteType) {
        guard userVote == nil else { return }
        userVote = vote
        UserDefaults.standard.set(vote.rawValue, forKey: voteStorageKey)
        isVoting = true

        // Optimistic UI update
        if vote == .stillThere {
            incident.stillThereCount += 1
        } else {
            incident.safeNowCount += 1
        }

        Task {
            try? await SupabaseService.shared.voteVerification(incidentId: incident.id, vote: vote)
            await MainActor.run {
                isVoting = false
            }
        }
    }
}
