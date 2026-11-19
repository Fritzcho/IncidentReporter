import SwiftUI
import UIKit

/// Card displaying the active "Walk With Me" live Guardian share code and quick sharing actions.
struct WalkShareCard: View {
    let shareCode: String
    let shareMessage: String
    let lastUpdatedDate: Date?
    let onSendToGuardians: () -> Void

    @State private var didCopyCode = false

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                ZStack {
                    Circle()
                        .fill(Color.teal.opacity(0.15))
                        .frame(width: 36, height: 36)
                    Image(systemName: "dot.radiowaves.left.and.right")
                        .font(.subheadline.bold())
                        .foregroundStyle(.teal)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text("Live Guardian Sharing Active")
                        .font(.subheadline.bold())
                    if let lastUpdatedDate {
                        Text("GPS broadcast \(lastUpdatedDate, style: .relative) ago")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    } else {
                        Text("Broadcasting live GPS coordinates")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }

                Spacer()

                Circle()
                    .fill(Color.green)
                    .frame(width: 8, height: 8)
                    .accessibilityLabel("Live broadcast active")
            }

            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("GUARDIAN SHARE CODE")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Text(shareCode)
                        .font(.title3.monospaced().bold())
                        .foregroundStyle(.primary)
                }

                Spacer()

                Button {
                    UIPasteboard.general.string = shareCode
                    withAnimation {
                        didCopyCode = true
                    }
                    Task {
                        try? await Task.sleep(for: .seconds(2))
                        await MainActor.run {
                            withAnimation {
                                didCopyCode = false
                            }
                        }
                    }
                } label: {
                    Label(didCopyCode ? "Copied" : "Copy", systemImage: didCopyCode ? "checkmark" : "doc.on.doc")
                        .font(.caption.bold())
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .tint(didCopyCode ? .green : .teal)
            }
            .padding(12)
            .background(Color.secondary.opacity(0.08), in: RoundedRectangle(cornerRadius: 12, style: .continuous))

            HStack(spacing: 10) {
                Button(action: onSendToGuardians) {
                    Label("Message Guardians", systemImage: "message.fill")
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                }
                .buttonStyle(.borderedProminent)
                .tint(.teal)

                ShareLink(item: shareMessage) {
                    Label("Share", systemImage: "square.and.arrow.up")
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                }
                .buttonStyle(.bordered)
                .tint(.teal)
            }
        }
        .padding(.vertical, 4)
    }
}

#Preview {
    Form {
        Section("Walk With Me") {
            WalkShareCard(
                shareCode: "HAVN-4829",
                shareMessage: "Walk With Me on Havn: Emma is walking now. Heading to: Odenplan. Live Guardian Code: HAVN-4829.",
                lastUpdatedDate: Date().addingTimeInterval(-15),
                onSendToGuardians: {}
            )
        }
    }
}
