import SwiftUI

/// Unified bottom dock on the map combining Safe Route search, one-tap Home routing,
/// the Safety Tools launcher, and one-tap Danger Reporting without overlapping controls.
struct MapActionDockBar: View {
    let hasHome: Bool
    let temporaryHomeLabel: String?
    let isTimerActive: Bool
    let isTimerEscalated: Bool
    let onOpenRouteSearch: () -> Void
    let onTakeMeHome: () -> Void
    let onOpenSafetyTools: () -> Void
    let onReportDanger: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            // Unified Safe Route search pill + optional inline Home shortcut
            HStack(spacing: 8) {
                Button(action: onOpenRouteSearch) {
                    HStack(spacing: 8) {
                        Image(systemName: "point.bottomleft.forward.to.point.topright.scurvepath.fill")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(HavnTheme.safe)

                        Text("Safe route…")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.primary)
                            .lineLimit(1)

                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Safe route")
                .accessibilityHint("Plan a walking or transit route that avoids recent reported dangers")

                if hasHome {
                    Button(action: onTakeMeHome) {
                        HStack(spacing: 4) {
                            Image(systemName: temporaryHomeLabel == nil ? "house.fill" : "moon.zzz.fill")
                                .font(.caption.weight(.bold))
                            Text(temporaryHomeLabel ?? String(localized: "Home"))
                                .font(.caption.weight(.semibold))
                                .lineLimit(1)
                        }
                        .foregroundStyle(.white)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 7)
                        .background(
                            (temporaryHomeLabel == nil ? HavnTheme.safe : HavnTheme.partner).gradient,
                            in: Capsule()
                        )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(temporaryHomeLabel.map { "Take me home to \($0)" } ?? "Take me home")
                }
            }
            .padding(.leading, 14)
            .padding(.trailing, hasHome ? 6 : 14)
            .frame(height: 50)
            .havnFloatingCard()

            // Safety Tools button (Walk With Me, Discreet Call, Taxi, Guardian Track)
            SafetyToolsDockButton(
                isTimerActive: isTimerActive,
                isTimerEscalated: isTimerEscalated,
                action: onOpenSafetyTools
            )

            // One-tap Report Danger button
            ReportDangerButton(action: onReportDanger)
        }
    }
}

/// Compact circular button launching Safety Tools, reflecting active/escalated Safety Timer state.
struct SafetyToolsDockButton: View {
    let isTimerActive: Bool
    let isTimerEscalated: Bool
    let action: () -> Void

    private var iconName: String {
        if isTimerEscalated {
            return "exclamationmark.shield.fill"
        } else if isTimerActive {
            return "timer"
        } else {
            return "shield.lefthalf.filled"
        }
    }

    private var tintColor: Color {
        if isTimerEscalated {
            return HavnTheme.danger
        } else if isTimerActive {
            return HavnTheme.safe
        } else {
            return HavnTheme.brand
        }
    }

    var body: some View {
        Button(action: action) {
            ZStack(alignment: .topTrailing) {
                Image(systemName: iconName)
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(isTimerEscalated ? .white : tintColor)
                    .frame(width: 48, height: 48)
                    .background(
                        isTimerEscalated
                            ? AnyShapeStyle(HavnTheme.danger.gradient)
                            : AnyShapeStyle(.regularMaterial),
                        in: Circle()
                    )
                    .overlay(
                        Circle()
                            .strokeBorder(
                                isTimerActive ? tintColor : Color.primary.opacity(0.08),
                                lineWidth: isTimerActive ? 2 : 1
                            )
                    )
                    .shadow(color: .black.opacity(0.14), radius: 8, x: 0, y: 3)

                if isTimerActive && !isTimerEscalated {
                    Circle()
                        .fill(HavnTheme.safe)
                        .frame(width: 11, height: 11)
                        .overlay(Circle().stroke(.white, lineWidth: 1.5))
                        .offset(x: -1, y: 1)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isTimerActive ? "Safety Tools (Timer Active)" : "Safety Tools")
    }
}

#Preview {
    VStack(spacing: 20) {
        MapActionDockBar(
            hasHome: true,
            temporaryHomeLabel: nil,
            isTimerActive: false,
            isTimerEscalated: false,
            onOpenRouteSearch: {},
            onTakeMeHome: {},
            onOpenSafetyTools: {},
            onReportDanger: {}
        )
        MapActionDockBar(
            hasHome: true,
            temporaryHomeLabel: "Anna's",
            isTimerActive: true,
            isTimerEscalated: false,
            onOpenRouteSearch: {},
            onTakeMeHome: {},
            onOpenSafetyTools: {},
            onReportDanger: {}
        )
        MapActionDockBar(
            hasHome: false,
            temporaryHomeLabel: nil,
            isTimerActive: true,
            isTimerEscalated: true,
            onOpenRouteSearch: {},
            onTakeMeHome: {},
            onOpenSafetyTools: {},
            onReportDanger: {}
        )
    }
    .padding()
    .background(Color.gray.opacity(0.2))
}
