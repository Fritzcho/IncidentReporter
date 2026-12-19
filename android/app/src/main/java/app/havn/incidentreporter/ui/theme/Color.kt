package app.havn.incidentreporter.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Havn Brand Nordic Blue — Crisp Material 3 Expressive Palette (Light)
val TealPrimaryLight = Color(0xFF2563EB)
val TealOnPrimaryLight = Color(0xFFFFFFFF)
val TealPrimaryContainerLight = Color(0xFFDBEAFE)
val TealOnPrimaryContainerLight = Color(0xFF1E3A8A)

val TealSecondaryLight = Color(0xFF3B5998)
val TealOnSecondaryLight = Color(0xFFFFFFFF)
val TealSecondaryContainerLight = Color(0xFFDCE7F9)
val TealOnSecondaryContainerLight = Color(0xFF172554)

val TealTertiaryLight = Color(0xFF4F46E5)
val TealOnTertiaryLight = Color(0xFFFFFFFF)
val TealTertiaryContainerLight = Color(0xFFE0E7FF)
val TealOnTertiaryContainerLight = Color(0xFF1E1B4B)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

val BackgroundLight = Color(0xFFF3F6FA)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFF3F6FA)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFDCE4F0)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFF748499)
val OutlineVariantLight = Color(0xFFC5D0E0)

val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFFFFFFF)
val SurfaceContainerLight = Color(0xFFEDF1F7)
val SurfaceContainerHighLight = Color(0xFFE5ECF5)
val SurfaceContainerHighestLight = Color(0xFFDCE5F2)

// Dark Mode — Cool Slate-Grey Surfaces + Crisp Nordic Cobalt Blue Accents
val TealPrimaryDark = Color(0xFF60A5FA)
val TealOnPrimaryDark = Color(0xFF0B1F44)
val TealPrimaryContainerDark = Color(0xFF1D4ED8)
val TealOnPrimaryContainerDark = Color(0xFFEFF6FF)

val TealSecondaryDark = Color(0xFF93C5FD)
val TealOnSecondaryDark = Color(0xFF102A4C)
val TealSecondaryContainerDark = Color(0xFF25426B)
val TealOnSecondaryContainerDark = Color(0xFFE0EEFF)

val TealTertiaryDark = Color(0xFFA5B4FC)
val TealOnTertiaryDark = Color(0xFF1E1B4B)
val TealTertiaryContainerDark = Color(0xFF3730A3)
val TealOnTertiaryContainerDark = Color(0xFFE0E7FF)

val ErrorDark = Color(0xFFF87171)
val OnErrorDark = Color(0xFF450A0A)
val ErrorContainerDark = Color(0xFF991B1B)
val OnErrorContainerDark = Color(0xFFFEE2E2)

val BackgroundDark = Color(0xFF1E242C)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF1E242C)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF3E4A59)
val OnSurfaceVariantDark = Color(0xFFCBD5E1)
val OutlineDark = Color(0xFF94A3B8)
val OutlineVariantDark = Color(0xFF475569)

val SurfaceContainerLowestDark = Color(0xFF181D24)
val SurfaceContainerLowDark = Color(0xFF262E38)
val SurfaceContainerDark = Color(0xFF2D3642)
val SurfaceContainerHighDark = Color(0xFF35404E)
val SurfaceContainerHighestDark = Color(0xFF3F4C5D)

/**
 * Semantic safety colors with crisp, unmistakable contrast in both light and dark modes.
 */
@Immutable
data class HavnSemanticColors(
    val safe: Color,
    val onSafe: Color,
    val safeContainer: Color,
    val onSafeContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val onCautionContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val partner: Color,
    val partnerContainer: Color,
    val onPartnerContainer: Color,
    val police: Color,
    val policeContainer: Color,
    val onPoliceContainer: Color
)

val LightHavnSemanticColors = HavnSemanticColors(
    safe = Color(0xFF16A34A),
    onSafe = Color(0xFFFFFFFF),
    safeContainer = Color(0xFFDCFCE7),
    onSafeContainer = Color(0xFF064E3B),
    caution = Color(0xFFD97706),
    cautionContainer = Color(0xFFFEF3C7),
    onCautionContainer = Color(0xFF78350F),
    warning = Color(0xFFEA580C),
    warningContainer = Color(0xFFFFEDD5),
    onWarningContainer = Color(0xFF7C2D12),
    danger = Color(0xFFDC2626),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF7F1D1D),
    partner = Color(0xFF4F46E5),
    partnerContainer = Color(0xFFE0E7FF),
    onPartnerContainer = Color(0xFF312E81),
    police = Color(0xFF1D4ED8),
    policeContainer = Color(0xFFDBEAFE),
    onPoliceContainer = Color(0xFF1E3A8A)
)

val DarkHavnSemanticColors = HavnSemanticColors(
    safe = Color(0xFF34D399),
    onSafe = Color(0xFF022C22),
    safeContainer = Color(0xFF125A3E),
    onSafeContainer = Color(0xFFD1FAE5),
    caution = Color(0xFFFBBF24),
    cautionContainer = Color(0xFF6B4710),
    onCautionContainer = Color(0xFFFEF3C7),
    warning = Color(0xFFFB923C),
    warningContainer = Color(0xFF7A3614),
    onWarningContainer = Color(0xFFFFEDD5),
    danger = Color(0xFFE11D48),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFF881337),
    onDangerContainer = Color(0xFFFFE4E6),
    partner = Color(0xFF818CF8),
    partnerContainer = Color(0xFF3730A3),
    onPartnerContainer = Color(0xFFE0E7FF),
    police = Color(0xFF60A5FA),
    policeContainer = Color(0xFF1E40AF),
    onPoliceContainer = Color(0xFFDBEAFE)
)

val LocalHavnSemanticColors = staticCompositionLocalOf { LightHavnSemanticColors }
