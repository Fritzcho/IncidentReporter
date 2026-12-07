import SwiftUI
import UIKit

/// Centralized visual design tokens for Havn (brand colors, semantic safety colors, corner radii, and spacing).
enum HavnTheme {
    // MARK: - Colors

    /// Primary Havn brand accent (configured in AccentColor.colorset).
    static let brand = Color.accentColor

    /// Accessible emerald green for safe routes, safe havens, and "I'm Safe" actions.
    static let safe = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.204, green: 0.827, blue: 0.502, alpha: 1.0)
            : UIColor(red: 0.082, green: 0.502, blue: 0.239, alpha: 1.0)
    })

    /// Accessible warm amber for low/caution alerts (replaces unreadable system .yellow in Light Mode).
    static let caution = Color(uiColor: UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0.984, green: 0.749, blue: 0.141, alpha: 1.0)
            : UIColor(red: 0.706, green: 0.325, blue: 0.035, alpha: 1.0)
    })

    /// Elevated risk / moderate warning tint.
    static let warning = Color.orange

    /// High danger / SOS / destructive urgency tint.
    static let danger = Color.red

    /// B2B partner / campus / temporary-home accent.
    static let partner = Color.indigo

    // MARK: - Geometry

    static let cardRadius: CGFloat = 18
    static let controlRadius: CGFloat = 14
    static let inputRadius: CGFloat = 12
    static let screenPadding: CGFloat = 16
    static let cardPadding: CGFloat = 14
}

// MARK: - Floating Card Surface

struct HavnFloatingCardModifier: ViewModifier {
    var borderColor: Color?
    var borderWidth: CGFloat = 1

    func body(content: Content) -> some View {
        content
            .background(
                .regularMaterial,
                in: RoundedRectangle(cornerRadius: HavnTheme.cardRadius, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: HavnTheme.cardRadius, style: .continuous)
                    .strokeBorder(borderColor ?? Color.primary.opacity(0.08), lineWidth: borderWidth)
            )
            .shadow(color: .black.opacity(0.14), radius: 10, x: 0, y: 4)
    }
}

extension View {
    /// Applies the unified Havn floating translucent card surface (used for map banners, docks, and route cards).
    func havnFloatingCard(borderColor: Color? = nil, borderWidth: CGFloat = 1) -> some View {
        modifier(HavnFloatingCardModifier(borderColor: borderColor, borderWidth: borderWidth))
    }
}

// MARK: - Unified Button Styles

/// Prominent full-width CTA button style used across sheets and safety actions.
struct HavnPrimaryButtonStyle: ButtonStyle {
    var color: Color = HavnTheme.brand

    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .padding(.horizontal, 16)
            .background(
                RoundedRectangle(cornerRadius: HavnTheme.controlRadius, style: .continuous)
                    .fill(color.gradient)
                    .opacity(isEnabled ? 1.0 : 0.45)
            )
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .animation(.snappy(duration: 0.18), value: configuration.isPressed)
    }
}

/// Subtle tinted full-width secondary CTA button style.
struct HavnSecondaryButtonStyle: ButtonStyle {
    var color: Color = HavnTheme.brand

    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(color)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .padding(.horizontal, 14)
            .background(
                RoundedRectangle(cornerRadius: HavnTheme.controlRadius, style: .continuous)
                    .fill(color.opacity(0.13))
                    .opacity(isEnabled ? 1.0 : 0.45)
            )
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .animation(.snappy(duration: 0.18), value: configuration.isPressed)
    }
}

extension ButtonStyle where Self == HavnPrimaryButtonStyle {
    static var havnPrimary: HavnPrimaryButtonStyle { HavnPrimaryButtonStyle() }

    static func havnPrimary(color: Color) -> HavnPrimaryButtonStyle {
        HavnPrimaryButtonStyle(color: color)
    }
}

extension ButtonStyle where Self == HavnSecondaryButtonStyle {
    static var havnSecondary: HavnSecondaryButtonStyle { HavnSecondaryButtonStyle() }

    static func havnSecondary(color: Color) -> HavnSecondaryButtonStyle {
        HavnSecondaryButtonStyle(color: color)
    }
}
