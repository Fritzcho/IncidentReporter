package app.havn.incidentreporter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.SubscriptionTier
import app.havn.incidentreporter.model.TransitMode
import app.havn.incidentreporter.model.TransitServiceStatus
import app.havn.incidentreporter.ui.theme.HavnThemeTokens

@Composable
fun SeverityBadge(
    severity: IncidentSeverity,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val (bg, fg) = when (severity) {
        IncidentSeverity.LOW -> semantic.cautionContainer to semantic.onCautionContainer
        IncidentSeverity.MEDIUM -> semantic.warningContainer to semantic.onWarningContainer
        IncidentSeverity.HIGH -> semantic.dangerContainer to semantic.onDangerContainer
    }
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = CircleShape
    ) {
        Text(
            text = stringResource(severity.labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PoliceBadge(modifier: Modifier = Modifier) {
    val semantic = HavnThemeTokens.semantic
    Surface(
        modifier = modifier,
        color = semantic.policeContainer,
        contentColor = semantic.onPoliceContainer,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalPolice,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.police_verified),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun VoiceMemoBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.voice_memo_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MembershipBadge(
    tier: SubscriptionTier,
    organizationName: String? = null,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val (bg, fg, label) = when (tier) {
        SubscriptionTier.B2B_ORG -> Triple(
            semantic.partnerContainer,
            semantic.onPartnerContainer,
            organizationName ?: tier.displayName
        )
        SubscriptionTier.PRO -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            tier.displayName
        )
        SubscriptionTier.FREE -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            tier.displayName
        )
    }
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tier.isPremium) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TransitLineBadge(
    mode: TransitMode,
    line: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = mode.tintColor,
        contentColor = Color.White,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = mode.icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = line,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TransitStatusBadge(
    status: TransitServiceStatus,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val (bg, fg, text) = when (status) {
        is TransitServiceStatus.Running -> Triple(
            semantic.safeContainer,
            semantic.onSafeContainer,
            "Next in ${status.next.countdownText()}"
        )
        is TransitServiceStatus.Closed -> Triple(
            semantic.warningContainer,
            semantic.onWarningContainer,
            "Resumes ${status.next.countdownText()}"
        )
        TransitServiceStatus.NoService -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "No scheduled service"
        )
    }
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = CircleShape
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
