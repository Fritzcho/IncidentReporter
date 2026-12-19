package app.havn.incidentreporter.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.RouteUpdate
import app.havn.incidentreporter.service.ApproachingIncidentState
import app.havn.incidentreporter.service.SafetyTimerPhase
import app.havn.incidentreporter.service.SafetyTimerUiState
import app.havn.incidentreporter.ui.theme.HavnThemeTokens

@Composable
fun ActiveSafetyTimerBanner(
    state: SafetyTimerUiState,
    onOpenSheet: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onShare: () -> Unit,
    onDisarm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val isEscalated = state.phase == SafetyTimerPhase.ESCALATED
    val isExpiring = state.phase == SafetyTimerPhase.EXPIRING_SOON

    val containerColor by animateColorAsState(
        targetValue = when {
            isEscalated -> semantic.dangerContainer
            isExpiring -> semantic.warningContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(300),
        label = "timerBannerBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isEscalated -> semantic.onDangerContainer
            isExpiring -> semantic.onWarningContainer
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(300),
        label = "timerBannerFg"
    )
    val pulseTransition = rememberInfiniteTransition(label = "sosPulse")
    val iconScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isEscalated) 1.18f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sosIconScale"
    )

    ElevatedCard(
        onClick = onOpenSheet,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isEscalated) Icons.Rounded.NotificationsActive else Icons.Rounded.Shield,
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .scale(iconScale)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEscalated) stringResource(R.string.timer_escalated_title)
                        else stringResource(R.string.safety_timer_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.destinationNote.isNotBlank()) {
                        Text(
                            text = state.destinationNote,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = if (isEscalated) "SOS" else state.formattedRemaining,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onDisarm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isEscalated) semantic.danger else semantic.safe,
                        contentColor = if (isEscalated) semantic.onDanger else semantic.onSafe
                    )
                ) {
                    Text(stringResource(R.string.im_safe_disarm), maxLines = 1)
                }
                FilledTonalButton(onClick = onAddFiveMinutes) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("5m")
                }
                if (state.shareCode != null) {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share_walk_code))
                    }
                }
            }
        }
    }
}

@Composable
fun ApproachingIncidentBanner(
    state: ApproachingIncidentState,
    onViewDetails: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    ElevatedCard(
        onClick = onViewDetails,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = semantic.dangerContainer,
            contentColor = semantic.onDangerContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.approaching_danger)} • ${state.distanceMeters} m",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.incident.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onViewDetails) {
                Text(stringResource(R.string.view_details))
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.dismiss))
            }
        }
    }
}

@Composable
fun RouteUpdateBanner(
    update: RouteUpdate,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = semantic.warningContainer,
            contentColor = semantic.onWarningContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(update.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(update.message, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.dismiss))
            }
        }
    }
}
