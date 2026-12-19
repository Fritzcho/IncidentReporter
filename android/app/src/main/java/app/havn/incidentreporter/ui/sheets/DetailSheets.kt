package app.havn.incidentreporter.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import app.havn.incidentreporter.ui.components.PoliceBadge
import app.havn.incidentreporter.ui.components.SeverityBadge
import app.havn.incidentreporter.ui.components.TransitLineBadge
import app.havn.incidentreporter.ui.components.TransitStatusBadge
import app.havn.incidentreporter.ui.components.VoiceMemoBadge
import app.havn.incidentreporter.ui.components.VoiceMemoPlayerCard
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = incident.category.icon,
                    contentDescription = null,
                    tint = incident.category.tintColor,
                    modifier = Modifier.size(32.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(incident.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(incident.category.labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text(incident.details, style = MaterialTheme.typography.bodyMedium)
            }

            CommunityVerificationCard(
                stillThereCount = incident.stillThereCount,
                safeNowCount = incident.safeNowCount,
                userVote = userVote,
                onVoteStillThere = onVoteStillThere,
                onVoteSafeNow = onVoteSafeNow
            )

            HorizontalDivider()

            MetadataRow("Source", incident.reportedBy)
            MetadataRow("Reported", DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(incident.timestampEpochMs)))
            MetadataRow(
                "Coordinates",
                String.format(Locale.US, "%.4f, %.4f", incident.latitude, incident.longitude)
            )

            OutlinedButton(
                onClick = onToggleIgnore,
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(haven.category.icon, contentDescription = null, tint = haven.category.tintColor, modifier = Modifier.size(30.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(haven.name, style = MaterialTheme.typography.titleLarge)
                    Text(haven.category.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(haven.address, style = MaterialTheme.typography.bodyMedium)
            if (haven.isOpen24Hours) {
                Text(stringResource(R.string.open_24_hours), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (haven.note.isNotBlank()) {
                Text(haven.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = onNavigateHere, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.navigate_here))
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
    var liveStop by remember(stop.id) { mutableStateOf(stop) }
    LaunchedEffect(stop.id) {
        liveStop = onRefresh()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(liveStop.name, style = MaterialTheme.typography.titleLarge)
            TransitStatusBadge(status = liveStop.status())

            Text(stringResource(R.string.transit_departures), style = MaterialTheme.typography.titleSmall)

            val upcoming = liveStop.departures.take(8)
            if (upcoming.isEmpty()) {
                Text(
                    text = "No upcoming departures reported right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                upcoming.forEach { dep ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TransitLineBadge(dep.mode, dep.line)
                        Text(dep.destination, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = dep.countdownText(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Button(onClick = onSafeRouteHere, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.navigate_here))
            }
            FilledTonalButton(onClick = onCallTaxi, modifier = Modifier.fillMaxWidth()) {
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.transit_alert_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(alert.header, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SeverityBadge(alert.severity)
                Text(alert.stopName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            alert.affectedLines?.takeIf { it.isNotBlank() }?.let {
                Text("Lines: $it", style = MaterialTheme.typography.labelMedium)
            }
            Text(alert.details, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onToggleIgnore, modifier = Modifier.fillMaxWidth()) {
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.map_layers), style = MaterialTheme.typography.titleLarge)

            Text(stringResource(R.string.map_style_label), style = MaterialTheme.typography.labelLarge)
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

            Text(stringResource(R.string.time_window), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                IncidentTimeFilter.entries.forEachIndexed { idx, filter ->
                    SegmentedButton(
                        selected = settings.timeFilter == filter,
                        onClick = { onTimeFilterChanged(filter) },
                        shape = SegmentedButtonDefaults.itemShape(idx, IncidentTimeFilter.entries.size)
                    ) { Text(filter.rawValue) }
                }
            }

            HorizontalDivider()

            ListItem(
                headlineContent = { Text(stringResource(R.string.layer_police)) },
                trailingContent = { Switch(checked = settings.showPoliceReports, onCheckedChange = onPoliceChanged) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.layer_safe_havens)) },
                trailingContent = { Switch(checked = settings.showSafeHavens, onCheckedChange = onSafeHavensChanged) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.layer_transit)) },
                trailingContent = { Switch(checked = settings.showTransitStops, onCheckedChange = onTransitChanged) }
            )
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
