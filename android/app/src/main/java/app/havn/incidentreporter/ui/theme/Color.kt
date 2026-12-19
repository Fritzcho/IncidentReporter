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
val TealSecondaryContainerLight = Color(0xFFE0EAFC)
val TealOnSecondaryContainerLight = Color(0xFF172554)

val TealTertiaryLight = Color(0xFF4F46E5)
val TealOnTertiaryLight = Color(0xFFFFFFFF)
val TealTertiaryContainerLight = Color(0xFFE0E7FF)
val TealOnTertiaryContainerLight = Color(0xFF1E1B4B)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

val BackgroundLight = Color(0xFFF4F7FB)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFF4F7FB)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFE2E8F2)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFF64748B)
val OutlineVariantLight = Color(0xFFD5DFEC)

val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFFFFFFF)
val SurfaceContainerLight = Color(0xFFEEF2F8)
val SurfaceContainerHighLight = Color(0xFFE6ECF5)
val SurfaceContainerHighestLight = Color(0xFFDCE4F0)

// Dark Mode — Deep Nordic Slate Surfaces + Crisp Cobalt Blue Accents
val TealPrimaryDark = Color(0xFF60A5FA)
val TealOnPrimaryDark = Color(0xFF081B3A)
val TealPrimaryContainerDark = Color(0xFF1E3A8A)
val TealOnPrimaryContainerDark = Color(0xFFEFF6FF)

val TealSecondaryDark = Color(0xFF93C5FD)
val TealOnSecondaryDark = Color(0xFF0C2340)
val TealSecondaryContainerDark = Color(0xFF1E3352)
val TealOnSecondaryContainerDark = Color(0xFFE0EEFF)

val TealTertiaryDark = Color(0xFFA5B4FC)
val TealOnTertiaryDark = Color(0xFF1E1B4B)
val TealTertiaryContainerDark = Color(0xFF312E81)
val TealOnTertiaryContainerDark = Color(0xFFE0E7FF)

val ErrorDark = Color(0xFFF87171)
val OnErrorDark = Color(0xFF450A0A)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

val BackgroundDark = Color(0xFF10151C)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF10151C)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF232E3D)
val OnSurfaceVariantDark = Color(0xFFAAB8C8)
val OutlineDark = Color(0xFF7B8CA0)
val OutlineVariantDark = Color(0xFF283445)

val SurfaceContainerLowestDark = Color(0xFF0B0F14)
val SurfaceContainerLowDark = Color(0xFF171E28)
val SurfaceContainerDark = Color(0xFF1D2633)
val SurfaceContainerHighDark = Color(0xFF243040)
val SurfaceContainerHighestDark = Color(0xFF2D3B4E)

/**
 * Semantic safety colors & floating chrome tokens with crisp contrast in both light and dark modes.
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
    val onPoliceContainer: Color,
    val floatingSurface: Color,
    val floatingBorder: Color,
    val cardBorder: Color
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
    onPoliceContainer = Color(0xFF1E3A8A),
    floatingSurface = Color(0xF7FFFFFF),
    floatingBorder = Color(0x180F172A),
    cardBorder = Color(0x100F172A)
)

val DarkHavnSemanticColors = HavnSemanticColors(
    safe = Color(0xFF34D399),
    onSafe = Color(0xFF022C22),
    safeContainer = Color(0xFF114B35),
    onSafeContainer = Color(0xFFD1FAE5),
    caution = Color(0xFFFBBF24),
    cautionContainer = Color(0xFF5C3D0E),
    onCautionContainer = Color(0xFFFEF3C7),
    warning = Color(0xFFFB923C),
    warningContainer = Color(0xFF6B2F12),
    onWarningContainer = Color(0xFFFFEDD5),
    danger = Color(0xFFE11D48),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFF78122F),
    onDangerContainer = Color(0xFFFFE4E6),
    partner = Color(0xFF818CF8),
    partnerContainer = Color(0xFF312E81),
    onPartnerContainer = Color(0xFFE0E7FF),
    police = Color(0xFF60A5FA),
    policeContainer = Color(0xFF1E3A8A),
    onPoliceContainer = Color(0xFFDBEAFE),
    floatingSurface = Color(0xF21C2532),
    floatingBorder = Color(0x22FFFFFF),
    cardBorder = Color(0x14FFFFFF)
)

val LocalHavnSemanticColors = staticCompositionLocalOf { LightHavnSemanticColors }
