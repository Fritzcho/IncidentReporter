package app.havn.incidentreporter.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.R
import app.havn.incidentreporter.data.local.AppSettings
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentTimeFilter
import app.havn.incidentreporter.model.SafeHaven
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitStop
import app.havn.incidentreporter.ui.components.CommunityVerificationCard
import app.havn.incidentreporter.ui.components.ExpressiveGroupRow
import app.havn.incidentreporter.ui.components.ExpressiveSectionHeader
import app.havn.incidentreporter.ui.components.HavnBottomSheet
import app.havn.incidentreporter.ui.components.PoliceBadge
import app.havn.incidentreporter.ui.components.SeverityBadge
import app.havn.incidentreporter.ui.components.TransitLineBadge
import app.havn.incidentreporter.ui.components.TransitStatusBadge
import app.havn.incidentreporter.ui.components.VoiceMemoBadge
import app.havn.incidentreporter.ui.components.VoiceMemoPlayerCard
import app.havn.incidentreporter.ui.components.expressiveGroupShape
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentDetailSheet(
    incident: Incident,
    isIgnored: Boolean,
    userVote: String?,
    isPlayingMemo: Boolean,
    onVoteStillThere: () -> Unit,
    onVoteSafeNow: () -> Unit,
    onTogglePlayMemo: () -> Unit,
    onToggleIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = incident.category.tintColor.copy(alpha = 0.16f),
                    contentColor = incident.category.tintColor,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = incident.category.icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(incident.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(incident.category.labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SeverityBadge(incident.severity)
                if (incident.isPoliceReport) PoliceBadge()
                if (incident.hasVoiceMemo) VoiceMemoBadge()
            }

            if (incident.hasVoiceMemo) {
                VoiceMemoPlayerCard(
                    durationSeconds = incident.audioDurationSeconds,
                    isPlaying = isPlayingMemo,
                    onTogglePlay = onTogglePlayMemo
                )
            }

            if (incident.details.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = incident.details,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            CommunityVerificationCard(
                stillThereCount = incident.stillThereCount,
                safeNowCount = incident.safeNowCount,
                userVote = userVote,
                onVoteStillThere = onVoteStillThere,
                onVoteSafeNow = onVoteSafeNow
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveGroupRow(
                    title = "Source",
                    shape = expressiveGroupShape(0, 3),
                    trailing = {
                        Text(
                            incident.reportedBy,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                ExpressiveGroupRow(
                    title = "Reported",
                    shape = expressiveGroupShape(1, 3),
                    trailing = {
                        Text(
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                .format(Date(incident.timestampEpochMs)),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                ExpressiveGroupRow(
                    title = "Coordinates",
                    shape = expressiveGroupShape(2, 3),
                    trailing = {
                        Text(
                            String.format(Locale.US, "%.4f, %.4f", incident.latitude, incident.longitude),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }

            OutlinedButton(
                onClick = onToggleIgnore,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isIgnored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (isIgnored) R.string.restore_danger else R.string.ignore_danger))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeHavenDetailSheet(
    haven: SafeHaven,
    onNavigateHere: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = haven.category.tintColor.copy(alpha = 0.16f),
                    contentColor = haven.category.tintColor,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(haven.category.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(haven.name, style = MaterialTheme.typography.titleLarge)
                    Text(haven.category.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(haven.address, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    if (haven.isOpen24Hours) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = semantic.safe, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.open_24_hours),
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.safe
                            )
                        }
                    }
                    if (haven.note.isNotBlank()) {
                        Text(haven.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Button(
                onClick = onNavigateHere,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.navigate_here), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransitStopDetailSheet(
    stop: TransitStop,
    onRefresh: suspend () -> TransitStop,
    onSafeRouteHere: () -> Unit,
    onCallTaxi: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    var liveStop by remember(stop.id) { mutableStateOf(stop) }
    var isLoadingDepartures by remember(stop.id) { mutableStateOf(stop.departures.isEmpty()) }
    LaunchedEffect(stop.id) {
        isLoadingDepartures = true
        liveStop = onRefresh()
        isLoadingDepartures = false
    }

    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Tram, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(liveStop.name, style = MaterialTheme.typography.titleLarge)
                    TransitStatusBadge(status = liveStop.status())
                }
            }

            ExpressiveSectionHeader(stringResource(R.string.transit_departures))

            val upcoming = liveStop.departures.take(8)
            if (isLoadingDepartures && upcoming.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Loading live departures…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (upcoming.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No upcoming departures reported right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    upcoming.forEachIndexed { idx, dep ->
                        Surface(
                            shape = expressiveGroupShape(idx, upcoming.size),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TransitLineBadge(dep.mode, dep.line)
                                Text(
                                    dep.destination,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = dep.countdownText(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onSafeRouteHere,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.navigate_here), fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = onCallTaxi,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.LocalTaxi, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.call_taxi_instead))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransitAlertDetailSheet(
    alert: TransitSafetyAlert,
    isIgnored: Boolean,
    onToggleIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = semantic.warningContainer,
                    contentColor = semantic.onWarningContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.transit_alert_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(alert.header, style = MaterialTheme.typography.titleLarge)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SeverityBadge(alert.severity)
                Text(alert.stopName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    alert.affectedLines?.takeIf { it.isNotBlank() }?.let {
                        Text("Lines: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(alert.details, style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedButton(
                onClick = onToggleIgnore,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (isIgnored) R.string.restore_danger else R.string.ignore_danger))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersSheet(
    settings: AppSettings,
    onSatelliteChanged: (Boolean) -> Unit,
    onPoliceChanged: (Boolean) -> Unit,
    onSafeHavensChanged: (Boolean) -> Unit,
    onTransitChanged: (Boolean) -> Unit,
    onTimeFilterChanged: (IncidentTimeFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.map_layers), style = MaterialTheme.typography.titleLarge)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveSectionHeader(stringResource(R.string.map_style_label))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !settings.isSatelliteStyle,
                        onClick = { onSatelliteChanged(false) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(stringResource(R.string.map_style_standard)) }
                    SegmentedButton(
                        selected = settings.isSatelliteStyle,
                        onClick = { onSatelliteChanged(true) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(stringResource(R.string.map_style_satellite)) }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveSectionHeader(stringResource(R.string.time_window))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    IncidentTimeFilter.entries.forEachIndexed { idx, filter ->
                        SegmentedButton(
                            selected = settings.timeFilter == filter,
                            onClick = { onTimeFilterChanged(filter) },
                            shape = SegmentedButtonDefaults.itemShape(idx, IncidentTimeFilter.entries.size)
                        ) { Text(filter.rawValue) }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveSectionHeader("Visible Overlays")
                ExpressiveGroupRow(
                    title = stringResource(R.string.layer_police),
                    leadingIcon = Icons.Rounded.LocalPolice,
                    leadingContainerColor = semantic.policeContainer,
                    leadingContentColor = semantic.onPoliceContainer,
                    shape = expressiveGroupShape(0, 3),
                    trailing = { Switch(checked = settings.showPoliceReports, onCheckedChange = onPoliceChanged) }
                )
                ExpressiveGroupRow(
                    title = stringResource(R.string.layer_safe_havens),
                    leadingIcon = Icons.Rounded.VerifiedUser,
                    leadingContainerColor = semantic.safeContainer,
                    leadingContentColor = semantic.onSafeContainer,
                    shape = expressiveGroupShape(1, 3),
                    trailing = { Switch(checked = settings.showSafeHavens, onCheckedChange = onSafeHavensChanged) }
                )
                ExpressiveGroupRow(
                    title = stringResource(R.string.layer_transit),
                    leadingIcon = Icons.Rounded.Tram,
                    shape = expressiveGroupShape(2, 3),
                    trailing = { Switch(checked = settings.showTransitStops, onCheckedChange = onTransitChanged) }
                )
            }
        }
    }
}
