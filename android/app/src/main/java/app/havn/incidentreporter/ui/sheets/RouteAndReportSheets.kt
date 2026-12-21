package app.havn.incidentreporter.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.havn.incidentreporter.R
import app.havn.incidentreporter.data.remote.PlaceSearchResult
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.MyPlacesData
import app.havn.incidentreporter.model.RouteMode
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.service.VoiceMemoState
import app.havn.incidentreporter.ui.components.ExpressiveGroupRow
import app.havn.incidentreporter.ui.components.ExpressiveSectionHeader
import app.havn.incidentreporter.ui.components.HavnBottomSheet
import app.havn.incidentreporter.ui.components.TransitLineBadge
import app.havn.incidentreporter.ui.components.expressiveGroupShape
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportIncidentSheet(
    currentLocation: LatLng,
    isSignedIn: Boolean,
    voiceMemoState: VoiceMemoState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onTogglePlayRecording: () -> Unit,
    onDeleteRecording: () -> Unit,
    onSearchAddress: suspend (String) -> List<PlaceSearchResult>,
    onSubmit: (
        category: IncidentCategory,
        severity: IncidentSeverity,
        title: String,
        details: String,
        coordinate: LatLng,
        reportAnonymously: Boolean,
        audioFile: File?,
        audioDuration: Double?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = HavnThemeTokens.semantic

    var selectedCategory by remember { mutableStateOf(IncidentCategory.HARASSMENT) }
    var selectedSeverity by remember { mutableStateOf(IncidentSeverity.MEDIUM) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var useCustomAddress by remember { mutableStateOf(false) }
    var addressQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }
    var pickedCoordinate by remember { mutableStateOf(currentLocation) }
    var reportAnonymously by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStartRecording()
    }

    HavnBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.report_incident_title), style = MaterialTheme.typography.titleLarge)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveSectionHeader(stringResource(R.string.category_label))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IncidentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            shape = CircleShape,
                            label = { Text(stringResource(cat.labelRes), maxLines = 1) },
                            leadingIcon = {
                                Icon(cat.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = cat.tintColor)
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveSectionHeader(stringResource(R.string.threat_level_label))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    IncidentSeverity.entries.forEachIndexed { idx, sev ->
                        SegmentedButton(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = sev },
                            shape = SegmentedButtonDefaults.itemShape(idx, IncidentSeverity.entries.size)
                        ) { Text(stringResource(sev.labelRes), maxLines = 1) }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.title_optional)) },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text(stringResource(R.string.details_optional)) },
                shape = RoundedCornerShape(16.dp),
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Voice Memo Recorder
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.voice_memo_section), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (voiceMemoState.isRecording) {
                            FilledTonalButton(
                                onClick = onStopRecording,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = semantic.dangerContainer,
                                    contentColor = semantic.onDangerContainer
                                )
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${stringResource(R.string.stop_recording)} (${voiceMemoState.recordingSeconds.roundToInt()}s)")
                            }
                        } else if (voiceMemoState.recordedFile == null) {
                            FilledTonalButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onStartRecording() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.record_memo))
                            }
                        } else {
                            FilledTonalButton(onClick = onTogglePlayRecording, shape = CircleShape) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${voiceMemoState.recordingSeconds.roundToInt()}s")
                            }
                            IconButton(onClick = onDeleteRecording) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_memo))
                            }
                        }
                    }
                }
            }

            // Location Selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveSectionHeader(stringResource(R.string.location_section))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !useCustomAddress,
                        onClick = {
                            useCustomAddress = false
                            pickedCoordinate = currentLocation
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(stringResource(R.string.device_location)) }
                    SegmentedButton(
                        selected = useCustomAddress,
                        onClick = { useCustomAddress = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(stringResource(R.string.custom_address)) }
                }
            }

            AnimatedVisibility(
                visible = useCustomAddress,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = addressQuery,
                            onValueChange = { addressQuery = it },
                            label = { Text(stringResource(R.string.address_hint)) },
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            scope.launch { searchResults = onSearchAddress(addressQuery) }
                        }) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                    }
                    if (searchResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            searchResults.forEachIndexed { idx, res ->
                                ExpressiveGroupRow(
                                    title = res.shortName,
                                    subtitle = res.displayName,
                                    leadingIcon = Icons.Rounded.Place,
                                    shape = expressiveGroupShape(idx, searchResults.size),
                                    onClick = {
                                        pickedCoordinate = res.coordinate
                                        addressQuery = res.shortName
                                        searchResults = emptyList()
                                    },
                                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                                )
                            }
                        }
                    }
                }
            }

            if (isSignedIn) {
                ExpressiveGroupRow(
                    title = stringResource(R.string.report_anonymously),
                    leadingIcon = Icons.Rounded.VisibilityOff,
                    leadingContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailing = { Switch(checked = reportAnonymously, onCheckedChange = { reportAnonymously = it }) }
                )
            }

            Button(
                onClick = {
                    onSubmit(
                        selectedCategory,
                        selectedSeverity,
                        title,
                        details,
                        pickedCoordinate,
                        reportAnonymously,
                        voiceMemoState.recordedFile,
                        voiceMemoState.recordingSeconds.takeIf { it > 0.5 }
                    )
                    onDismiss()
                },
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.danger,
                    contentColor = semantic.onDanger
                )
            ) {
                Text(stringResource(R.string.submit_safety_alert), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeRouteSearchSheet(
    currentLocation: LatLng,
    myPlaces: MyPlacesData,
    onSearchPlaces: suspend (String) -> List<PlaceSearchResult>,
    onStartRoute: (originName: String, origin: LatLng, destName: String, dest: LatLng) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.trim().length >= 2) {
            isSearching = true
            delay(350L)
            results = onSearchPlaces(query)
            isSearching = false
        } else {
            isSearching = false
            results = emptyList()
        }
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
            Text(stringResource(R.string.safe_route_title), style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.destination_label)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Quick shortcuts from My Places
            val effectiveHome = myPlaces.effectiveHome()
            val shortcutCount = (if (effectiveHome != null) 1 else 0) + myPlaces.places.size
            if (shortcutCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.my_places))
                    var rowIdx = 0
                    if (effectiveHome != null) {
                        ExpressiveGroupRow(
                            title = effectiveHome.label,
                            subtitle = effectiveHome.address,
                            leadingIcon = Icons.Rounded.Home,
                            shape = expressiveGroupShape(rowIdx++, shortcutCount),
                            onClick = {
                                onStartRoute("My location", currentLocation, effectiveHome.label, effectiveHome.coordinate)
                                onDismiss()
                            },
                            trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                        )
                    }
                    myPlaces.places.forEach { place ->
                        ExpressiveGroupRow(
                            title = place.label,
                            subtitle = place.address,
                            leadingIcon = Icons.Rounded.Place,
                            leadingContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = expressiveGroupShape(rowIdx++, shortcutCount),
                            onClick = {
                                onStartRoute("My location", currentLocation, place.label, place.coordinate)
                                onDismiss()
                            },
                            trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                        )
                    }
                }
            }

            if (results.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader("Search Results")
                    results.forEachIndexed { idx, res ->
                        ExpressiveGroupRow(
                            title = res.shortName,
                            subtitle = res.displayName,
                            leadingIcon = Icons.Rounded.Place,
                            shape = expressiveGroupShape(idx, results.size),
                            onClick = {
                                onStartRoute("My location", currentLocation, res.shortName, res.coordinate)
                                onDismiss()
                            },
                            trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailSheet(
    plan: SafeRoutePlan,
    selectedMode: RouteMode,
    onSelectMode: (RouteMode) -> Unit,
    onEndRoute: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(plan.destinationName, style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedMode == RouteMode.WALK,
                    onClick = { onSelectMode(RouteMode.WALK) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(stringResource(R.string.walk_mode)) }
                SegmentedButton(
                    selected = selectedMode == RouteMode.TRANSIT,
                    onClick = { onSelectMode(RouteMode.TRANSIT) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(stringResource(R.string.transit_mode)) }
            }

            AnimatedContent(
                targetState = selectedMode,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "routeModeDetail"
            ) { mode ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (mode == RouteMode.WALK) {
                        val mins = (plan.recommended.travelTimeSeconds / 60.0).roundToInt().coerceAtLeast(1)
                        val km = String.format("%.2f km", plan.recommended.distanceMeters / 1000.0)
                        Text("$mins min • $km", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (plan.avoidedDangers > 0) {
                            Text(
                                text = stringResource(R.string.dangers_avoided, plan.avoidedDangers),
                                color = semantic.safe,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (plan.recommended.steps.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                plan.recommended.steps.forEachIndexed { idx, step ->
                                    ExpressiveGroupRow(
                                        title = step.instruction,
                                        shape = expressiveGroupShape(idx, plan.recommended.steps.size),
                                        trailing = {
                                            Text(
                                                "${step.distanceMeters.roundToInt()} m",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        if (plan.transitTrips.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No SL transit routes available for this trip right now.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            plan.transitTrips.forEachIndexed { idx, scored ->
                                val mins = (scored.trip.durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Option ${idx + 1} • $mins min • ${scored.trip.changes} change(s)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        scored.trip.legs.forEach { leg ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (leg.mode != null && leg.line != null) {
                                                    TransitLineBadge(leg.mode, leg.line)
                                                } else {
                                                    Text("Walk", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Text("${leg.from.name} → ${leg.to.name}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onEndRoute(); onDismiss() },
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.end_route), fontWeight = FontWeight.Bold)
            }
        }
    }
}
