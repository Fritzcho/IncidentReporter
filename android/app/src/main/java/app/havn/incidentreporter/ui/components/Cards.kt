package app.havn.incidentreporter.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.RouteMode
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.model.SubscriptionTier
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import kotlin.math.roundToInt

@Composable
fun IncidentListCard(
    incident: Incident,
    distanceMeters: Int?,
    isIgnored: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = incident.category
    val semantic = HavnThemeTokens.semantic
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isIgnored) 0.55f else 1f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semantic.cardBorder),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(category.tintColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = category.tintColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = incident.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SeverityBadge(severity = incident.severity)
                    if (incident.isPoliceReport) PoliceBadge()
                    if (incident.hasVoiceMemo) VoiceMemoBadge()
                }
                val meta = buildList {
                    val h = incident.hoursAgo()
                    add(
                        when {
                            h < 1.0 -> "${(h * 60).roundToInt().coerceAtLeast(1)}m ago"
                            h < 24.0 -> "${h.roundToInt()}h ago"
                            else -> "${(h / 24.0).roundToInt()}d ago"
                        }
                    )
                    if (distanceMeters != null) {
                        add(
                            if (distanceMeters < 1000) "${distanceMeters} m"
                            else String.format("%.1f km", distanceMeters / 1000.0)
                        )
                    }
                    if (isIgnored) add("Ignored")
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SafeRouteSummaryCard(
    plan: SafeRoutePlan,
    selectedMode: RouteMode,
    onOpenDetails: () -> Unit,
    onCloseRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val minutes = when (selectedMode) {
        RouteMode.WALK -> (plan.recommended.travelTimeSeconds / 60.0).roundToInt().coerceAtLeast(1)
        RouteMode.TRANSIT -> ((plan.transitTrips.firstOrNull()?.trip?.durationSeconds
            ?: plan.recommended.travelTimeSeconds) / 60.0).roundToInt().coerceAtLeast(1)
    }

    Surface(
        onClick = onOpenDetails,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = semantic.floatingSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, semantic.floatingBorder),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = semantic.safeContainer,
                contentColor = semantic.onSafeContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (selectedMode == RouteMode.WALK) {
                            Icons.AutoMirrored.Rounded.DirectionsWalk
                        } else Icons.Rounded.Tram,
                        contentDescription = null
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$minutes min • ${plan.destinationName}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    plan.avoidedDangers > 0 -> stringResource(R.string.dangers_avoided, plan.avoidedDangers)
                    plan.recommended.dangersPassed.isNotEmpty() ->
                        stringResource(R.string.dangers_along_route, plan.recommended.dangersPassed.size)
                    else -> stringResource(R.string.safest_route)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (plan.recommended.dangersPassed.isEmpty()) semantic.safe else semantic.warning
                )
            }
            IconButton(onClick = onCloseRoute) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.end_route))
            }
        }
    }
}

@Composable
fun CommunityVerificationCard(
    stillThereCount: Int,
    safeNowCount: Int,
    userVote: String?,
    onVoteStillThere: () -> Unit,
    onVoteSafeNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val stillBg by animateColorAsState(
        targetValue = if (userVote == "still_there") semantic.warningContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(220),
        label = "stillThereBg"
    )
    val stillFg by animateColorAsState(
        targetValue = if (userVote == "still_there") semantic.onWarningContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(220),
        label = "stillThereFg"
    )
    val safeBg by animateColorAsState(
        targetValue = if (userVote == "safe_now") semantic.safeContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(220),
        label = "safeNowBg"
    )
    val safeFg by animateColorAsState(
        targetValue = if (userVote == "safe_now") semantic.onSafeContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(220),
        label = "safeNowFg"
    )
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.community_verification),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = onVoteStillThere,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = stillBg,
                        contentColor = stillFg
                    )
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${stringResource(R.string.still_there)} ($stillThereCount)", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onVoteSafeNow,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = safeBg,
                        contentColor = safeFg
                    )
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${stringResource(R.string.safe_now)} ($safeNowCount)", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun VoiceMemoPlayerCard(
    durationSeconds: Double?,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eqTransition = rememberInfiniteTransition(label = "voiceMemoEq")
    val eqScale by eqTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPlaying) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voiceMemoEqScale"
    )
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onTogglePlay,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "voiceMemoPlayIcon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (playing) R.string.pause_memo else R.string.play_memo)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.voice_memo_badge), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = durationSeconds?.let { "${it.roundToInt()}s audio recording" } ?: "Audio note attached",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.scale(eqScale)
            )
        }
    }
}

@Composable
fun WalkShareCard(
    shareCode: String,
    onCopyCode: () -> Unit,
    onShareSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Live Walk Share Code",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = shareCode,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCopyCode) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code")
                }
                FilledTonalButton(onClick = onShareSms) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.share_walk_code))
                }
            }
        }
    }
}

@Composable
fun AccountMembershipCard(
    displayName: String,
    email: String?,
    tier: SubscriptionTier,
    organizationName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, semantic.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayName.ifBlank { stringResource(R.string.account_guest) },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = email ?: stringResource(R.string.sign_in_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                MembershipBadge(tier = tier, organizationName = organizationName)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
