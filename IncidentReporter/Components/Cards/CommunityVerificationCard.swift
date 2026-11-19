import SwiftUI

/// A card component allowing neighborhood members to confirm or resolve reported safety hazards.
struct CommunityVerificationCard: View {
    let stillThereCount: Int
    let safeNowCount: Int
    let hasVoted: Bool
    let selectedVote: VerificationVoteType?
    let isSubmitting: Bool
    let onVote: (VerificationVoteType) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("Community Verification", systemImage: "person.2.badge.gearshape.fill")
                    .font(.subheadline.bold())
                    .foregroundStyle(.primary)

                Spacer()

                if hasVoted {
                    Text("Voted")
                        .font(.caption2.bold())
                        .foregroundStyle(.secondary)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Color(.systemGray5))
                        .clipShape(Capsule())
                }
            }

            Text("Is this hazard or person still an active concern in this area?")
                .font(.footnote)
                .foregroundStyle(.secondary)

            HStack(spacing: 12) {
                // Still an issue button
                Button {
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    onVote(.stillThere)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: selectedVote == .stillThere ? "exclamationmark.triangle.fill" : "exclamationmark.triangle")
                        Text("Still an Issue")
                        if stillThereCount > 0 {
                            Text("(\(stillThereCount))")
                                .fontWeight(.bold)
                        }
                    }
                    .font(.footnote.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(selectedVote == .stillThere ? Color.orange.opacity(0.18) : Color(.systemGray6))
                    .foregroundStyle(selectedVote == .stillThere ? Color.orange : Color.primary)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10)
                            .stroke(selectedVote == .stillThere ? Color.orange : Color.clear, lineWidth: 1.5)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(isSubmitting)

                // Safe now / All clear button
                Button {
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    onVote(.safeNow)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: selectedVote == .safeNow ? "checkmark.shield.fill" : "checkmark.shield")
                        Text("All Clear")
                        if safeNowCount > 0 {
                            Text("(\(safeNowCount))")
                                .fontWeight(.bold)
                        }
                    }
                    .font(.footnote.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(selectedVote == .safeNow ? Color.green.opacity(0.18) : Color(.systemGray6))
                    .foregroundStyle(selectedVote == .safeNow ? Color.green : Color.primary)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10)
                            .stroke(selectedVote == .safeNow ? Color.green : Color.clear, lineWidth: 1.5)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(isSubmitting)
            }
        }
        .padding(14)
        .background(Color(.secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }
}

#Preview {
    VStack(spacing: 16) {
        CommunityVerificationCard(
            stillThereCount: 3,
            safeNowCount: 1,
            hasVoted: false,
            selectedVote: nil,
            isSubmitting: false,
            onVote: { _ in }
        )

        CommunityVerificationCard(
            stillThereCount: 4,
            safeNowCount: 0,
            hasVoted: true,
            selectedVote: .stillThere,
            isSubmitting: false,
            onVote: { _ in }
        )
    }
    .padding()
}
