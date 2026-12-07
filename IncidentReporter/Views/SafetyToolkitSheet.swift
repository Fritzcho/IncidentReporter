import SwiftUI

/// Consolidated personal safety tools launcher (Safety Timer / Walk With Me, Discreet Fake Call,
/// Call a Taxi, and Follow a Friend's Live Walk) accessed from a single map dock button.
struct SafetyToolkitSheet: View {
    let isTimerActive: Bool
    let isTimerEscalated: Bool
    let formattedRemainingTime: String
    let onOpenSafetyTimer: () -> Void
    let onOpenFakeCall: () -> Void
    let onOpenTaxi: () -> Void
    let onOpenGuardianTrack: () -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section {
                    toolRow(
                        title: isTimerActive ? "Walk With Me • Active" : "Walk With Me & Timer",
                        subtitle: isTimerActive
                            ? (isTimerEscalated ? "SOS alarm escalated — tap to disarm" : "\(formattedRemainingTime) remaining — tap to manage")
                            : "Countdown check-in & live GPS sharing with Guardians",
                        systemImage: isTimerEscalated ? "exclamationmark.shield.fill" : "figure.walk.motion",
                        tint: isTimerEscalated ? HavnTheme.danger : (isTimerActive ? HavnTheme.safe : HavnTheme.brand),
                        badge: isTimerActive && !isTimerEscalated ? formattedRemainingTime : nil
                    ) {
                        dismiss()
                        onOpenSafetyTimer()
                    }

                    toolRow(
                        title: "Discreet Fake Call",
                        subtitle: "Schedule a realistic incoming call screen with voice audio",
                        systemImage: "phone.arrow.down.left.fill",
                        tint: HavnTheme.partner
                    ) {
                        dismiss()
                        onOpenFakeCall()
                    }

                    toolRow(
                        title: "Call a Taxi",
                        subtitle: "Trusted Stockholm taxi numbers & ride apps with your pickup address",
                        systemImage: "car.fill",
                        tint: HavnTheme.caution
                    ) {
                        dismiss()
                        onOpenTaxi()
                    }
                } header: {
                    Text("Personal Safety")
                }

                Section {
                    toolRow(
                        title: "Follow a Friend's Live Walk",
                        subtitle: "Enter a Guardian share code to watch their route live",
                        systemImage: "dot.radiowaves.left.and.right",
                        tint: HavnTheme.brand
                    ) {
                        dismiss()
                        onOpenGuardianTrack()
                    }
                } header: {
                    Text("Guardian")
                } footer: {
                    Text("In an immediate emergency, always call 112.")
                }
            }
            .navigationTitle("Safety Tools")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
    }

    private func toolRow(
        title: String,
        subtitle: String,
        systemImage: String,
        tint: Color,
        badge: String? = nil,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: systemImage)
                    .font(.headline.weight(.semibold))
                    .foregroundStyle(.white)
                    .frame(width: 40, height: 40)
                    .background(tint.gradient, in: RoundedRectangle(cornerRadius: 11, style: .continuous))

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(LocalizedStringKey(title))
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.primary)

                        if let badge {
                            Text(badge)
                                .font(.caption2.monospacedDigit().bold())
                                .foregroundStyle(.white)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(tint, in: Capsule())
                        }
                    }

                    Text(LocalizedStringKey(subtitle))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 4)

                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            .padding(.vertical, 3)
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    SafetyToolkitSheet(
        isTimerActive: true,
        isTimerEscalated: false,
        formattedRemainingTime: "14:20",
        onOpenSafetyTimer: {},
        onOpenFakeCall: {},
        onOpenTaxi: {},
        onOpenGuardianTrack: {}
    )
}
