import SwiftUI

/// A reusable row component for displaying an incident in a list with clean visual hierarchy.
struct IncidentRowView: View {
    let incident: Incident
    var distanceText: String? = nil
    var isIgnored: Bool = false

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            CategoryIconView(category: incident.category, size: 42, style: .tinted)
                .padding(.top, 2)

            VStack(alignment: .leading, spacing: 5) {
                // Top metadata line: badges kept separate from the title so titles never truncate prematurely
                HStack(spacing: 6) {
                    SeverityBadge(severity: incident.severity, size: .compact)

                    if incident.isPoliceReport {
                        PoliceBadge(size: .compact)
                    }

                    if incident.hasVoiceMemo {
                        VoiceMemoBadge(durationSeconds: incident.audioDurationSeconds)
                    }

                    if isIgnored {
                        Text("Ignored")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(.secondary)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.secondary.opacity(0.14), in: Capsule())
                    }

                    Spacer(minLength: 4)

                    if let distanceText {
                        Text(distanceText)
                            .font(.caption.monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                }

                // Title cleanly spans full row width (up to 2 lines)
                Text(incident.title)
                    .font(.headline)
                    .foregroundStyle(.primary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)

                if !incident.details.isEmpty {
                    Text(incident.details)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                }

                // Footer metadata line
                HStack(spacing: 5) {
                    Text(incident.reportedBy)
                        .lineLimit(1)
                    Text("•")
                    Text("\(incident.timestamp, style: .relative) ago")

                    if incident.decayStatus == .recent && !isIgnored {
                        Text("•")
                        Label("Active", systemImage: "flame.fill")
                            .foregroundStyle(HavnTheme.danger)
                            .fontWeight(.semibold)
                    } else if incident.decayStatus == .expired {
                        Text("•")
                        Text("Historical")
                    }
                }
                .font(.caption)
                .foregroundStyle(.tertiary)
            }
        }
        .padding(.vertical, 4)
        .grayscale(isIgnored ? 1 : 0)
        .opacity(isIgnored ? 0.45 : incident.decayStatus.opacity)
    }
}
