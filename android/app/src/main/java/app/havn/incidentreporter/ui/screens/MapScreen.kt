package app.havn.incidentreporter.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DoubleState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.HavnViewModel
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.SafeHaven
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitStop
import app.havn.incidentreporter.service.SafetyTimerPhase
import app.havn.incidentreporter.ui.components.ActiveSafetyTimerBanner
import app.havn.incidentreporter.ui.components.ApproachingIncidentBanner
import app.havn.incidentreporter.ui.components.HavnFloatingSurface
import app.havn.incidentreporter.ui.components.HavnMapCanvas
import app.havn.incidentreporter.ui.components.RouteUpdateBanner
import app.havn.incidentreporter.ui.components.SafeRouteSummaryCard
import app.havn.incidentreporter.ui.sheets.FakeCallLauncherSheet
import app.havn.incidentreporter.ui.sheets.GuardianTrackSheet
import app.havn.incidentreporter.ui.sheets.IncidentDetailSheet
import app.havn.incidentreporter.ui.sheets.MapLayersSheet
import app.havn.incidentreporter.ui.sheets.ReportIncidentSheet
import app.havn.incidentreporter.ui.sheets.RouteDetailSheet
import app.havn.incidentreporter.ui.sheets.SafeHavenDetailSheet
import app.havn.incidentreporter.ui.sheets.SafeRouteSearchSheet
import app.havn.incidentreporter.ui.sheets.SafetyTimerSheet
import app.havn.incidentreporter.ui.sheets.SafetyToolkitSheet
import app.havn.incidentreporter.ui.sheets.TaxiLauncherSheet
import app.havn.incidentreporter.ui.sheets.TransitAlertDetailSheet
import app.havn.incidentreporter.ui.sheets.TransitStopDetailSheet
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import kotlinx.coroutines.launch

@Composable
fun MapScreen(
    viewModel: HavnViewModel,
    openReportTrigger: Int,
    onRequestBiometricDisarm: () -> Unit,
    isMapActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = HavnThemeTokens.semantic

    val settings by viewModel.settings.collectAsState()
    val incidents by viewModel.visibleMapIncidents.collectAsState()
    val safeHavens by viewModel.safeHavens.collectAsState()
    val nearestTransit by viewModel.nearestTransitStops.collectAsState()
    val visibleTransit by viewModel.visibleTransitSummaries.collectAsState()
    val transitAlerts by viewModel.transitAlerts.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val routePlan by viewModel.activeRoutePlan.collectAsState()
    val routeMode by viewModel.selectedRouteMode.collectAsState()

    var recenterTrigger by remember { mutableIntStateOf(0) }
    var resetNorthTrigger by remember { mutableIntStateOf(0) }
    // Keep as un-delegated state holders so 60-120fps camera rotation never recomposes MapScreen
    val cameraBearingState = remember { mutableDoubleStateOf(0.0) }
    val cameraTiltState = remember { mutableDoubleStateOf(0.0) }
    var selectedIncident by remember { mutableStateOf<Incident?>(null) }
    var selectedHaven by remember { mutableStateOf<SafeHaven?>(null) }
    var selectedTransitStop by remember { mutableStateOf<TransitStop?>(null) }
    var selectedTransitAlert by remember { mutableStateOf<TransitSafetyAlert?>(null) }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var showRouteSearchSheet by remember { mutableStateOf(false) }
    var showRouteDetailSheet by remember { mutableStateOf(false) }
    var showToolkitSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showFakeCallSheet by remember { mutableStateOf(false) }
    var showTaxiSheet by remember { mutableStateOf(false) }
    var showGuardianSheet by remember { mutableStateOf(false) }

    LaunchedEffect(openReportTrigger) {
        if (openReportTrigger > 0) showReportSheet = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        HavnMapCanvas(
            incidents = incidents,
            ignoredKeys = settings.ignoredIncidentKeys,
            safeHavens = safeHavens,
            showSafeHavens = settings.showSafeHavens,
            transitStops = nearestTransit,
            visibleTransitSummaries = visibleTransit,
            showTransitStops = settings.showTransitStops,
            transitAlerts = transitAlerts,
            userLocation = userLocation,
            isSatelliteStyle = settings.isSatelliteStyle,
            activeRoutePlan = routePlan,
            selectedRouteMode = routeMode,
            recenterTrigger = recenterTrigger,
            resetNorthTrigger = resetNorthTrigger,
            isMapActive = isMapActive,
            onIncidentClick = { selectedIncident = it },
            onSafeHavenClick = { selectedHaven = it },
            onTransitStopClick = { summary ->
                scope.launch { selectedTransitStop = viewModel.loadTransitStopDetail(summary) }
            },
            onTransitAlertClick = { selectedTransitAlert = it },
            onBoundsChanged = { n, s, e, w -> viewModel.onMapBoundsChanged(n, s, e, w) },
            onCameraOrientationChanged = { bearing, tilt ->
                cameraBearingState.doubleValue = bearing
                cameraTiltState.doubleValue = tilt
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle top scrim over satellite imagery so status bar & floating chrome stay crisp
        if (settings.isSatelliteStyle) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)
                        )
                    )
            )
        }

        // Material 3 Expressive Floating Top Search Bar + Quick Layer Chips + Prioritized Banner
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HavnFloatingSurface(
                onClick = { showRouteSearchSheet = true },
                shape = CircleShape,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.safe_route_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    MapLayersIconButton(
                        viewModel = viewModel,
                        onClick = { showLayersSheet = true }
                    )
                }
            }

            // Quick Filter & Shortcut Pills — collapse cleanly during active route guidance
            AnimatedVisibility(
                visible = routePlan == null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val effectiveHome = settings.myPlaces.effectiveHome()
                    if (effectiveHome != null) {
                        item {
                            AssistChip(
                                onClick = {
                                    viewModel.planSafeRoute(
                                        originName = "My location",
                                        origin = viewModel.container.locationService.effectiveLocation,
                                        destinationName = effectiveHome.label,
                                        destination = effectiveHome.coordinate
                                    )
                                },
                                shape = CircleShape,
                                label = { Text(effectiveHome.label, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = semantic.floatingSurface
                                ),
                                elevation = AssistChipDefaults.elevatedAssistChipElevation(elevation = 4.dp),
                                border = BorderStroke(1.dp, semantic.floatingBorder)
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = settings.showSafeHavens,
                            onClick = { viewModel.setShowSafeHavens(!settings.showSafeHavens) },
                            shape = CircleShape,
                            label = { Text("Havens") },
                            leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = semantic.floatingSurface,
                                selectedContainerColor = semantic.safeContainer,
                                selectedLabelColor = semantic.onSafeContainer,
                                selectedLeadingIconColor = semantic.onSafeContainer
                            ),
                            elevation = FilterChipDefaults.elevatedFilterChipElevation(elevation = 4.dp),
                            border = BorderStroke(1.dp, if (settings.showSafeHavens) semantic.safe.copy(alpha = 0.35f) else semantic.floatingBorder)
                        )
                    }
                    item {
                        FilterChip(
                            selected = settings.showPoliceReports,
                            onClick = { viewModel.setShowPoliceReports(!settings.showPoliceReports) },
                            shape = CircleShape,
                            label = { Text(stringResource(R.string.police)) },
                            leadingIcon = { Icon(Icons.Rounded.LocalPolice, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = semantic.floatingSurface,
                                selectedContainerColor = semantic.policeContainer,
                                selectedLabelColor = semantic.onPoliceContainer,
                                selectedLeadingIconColor = semantic.onPoliceContainer
                            ),
                            elevation = FilterChipDefaults.elevatedFilterChipElevation(elevation = 4.dp),
                            border = BorderStroke(1.dp, if (settings.showPoliceReports) semantic.police.copy(alpha = 0.35f) else semantic.floatingBorder)
                        )
                    }
                    item {
                        FilterChip(
                            selected = settings.showTransitStops,
                            onClick = { viewModel.setShowTransitStops(!settings.showTransitStops) },
                            shape = CircleShape,
                            label = { Text("SL Transit") },
                            leadingIcon = { Icon(Icons.Rounded.Tram, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = semantic.floatingSurface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            elevation = FilterChipDefaults.elevatedFilterChipElevation(elevation = 4.dp),
                            border = BorderStroke(1.dp, if (settings.showTransitStops) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else semantic.floatingBorder)
                        )
                    }
                }
            }

            // Route planning loading pill (isolated scope so it never recomposes the map)
            MapRoutePlanningPill(viewModel = viewModel)

            // Prioritized Banner isolated in its own scope so 1s timer ticks never recompose the map
            MapPriorityBannerSlot(
                viewModel = viewModel,
                primaryContact = settings.myPlaces.contacts.firstOrNull(),
                onOpenTimerSheet = { showTimerSheet = true },
                onSelectIncident = { selectedIncident = it },
                onRequestBiometricDisarm = onRequestBiometricDisarm
            )
        }

        // Balanced Bottom Floating Controls (unified circular geometry, wide-open center map)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 86.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left thumb: Safety Toolkit
                FloatingActionButton(
                    onClick = { showToolkitSheet = true },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = stringResource(R.string.safety_toolkit),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Right thumb: Compact compass (when rotated) + Recenter + Report Danger
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MapCompassSlot(
                        bearingState = cameraBearingState,
                        tiltState = cameraTiltState,
                        onResetNorth = { resetNorthTrigger++ }
                    )

                    HavnFloatingSurface(
                        onClick = { recenterTrigger++ },
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = stringResource(R.string.recenter_map),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = { showReportSheet = true },
                        shape = CircleShape,
                        containerColor = semantic.danger,
                        contentColor = semantic.onDanger,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AddAlert,
                            contentDescription = stringResource(R.string.report_danger),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = routePlan != null,
                enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(160))
            ) {
                routePlan?.let { plan ->
                    SafeRouteSummaryCard(
                        plan = plan,
                        selectedMode = routeMode,
                        onOpenDetails = { showRouteDetailSheet = true },
                        onCloseRoute = { viewModel.clearActiveRoute() }
                    )
                }
            }
        }
    }

    // MARK: - Modal Bottom Sheets

    selectedIncident?.let { inc ->
        val voiceMemoState by viewModel.voiceMemoState.collectAsState()
        var userVote by remember(inc.id) { mutableStateOf<String?>(null) }
        LaunchedEffect(inc.id) {
            userVote = viewModel.container.prefs.getIncidentVote(inc.id)
        }
        val latest = incidents.firstOrNull { it.id == inc.id } ?: inc
        IncidentDetailSheet(
            incident = latest,
            isIgnored = latest.ignoreKey in settings.ignoredIncidentKeys,
            userVote = userVote,
            isPlayingMemo = voiceMemoState.isPlaying && voiceMemoState.playingSource == latest.audioFileName,
            onVoteStillThere = {
                userVote = "still_there"
                viewModel.voteOnIncident(latest, "still_there")
            },
            onVoteSafeNow = {
                userVote = "safe_now"
                viewModel.voteOnIncident(latest, "safe_now")
            },
            onTogglePlayMemo = {
                latest.audioFileName?.let { viewModel.container.voiceMemoService.togglePlayback(it) }
            },
            onToggleIgnore = { viewModel.toggleIgnore(latest.ignoreKey) },
            onDismiss = {
                viewModel.container.voiceMemoService.stopPlayback()
                selectedIncident = null
            }
        )
    }

    selectedHaven?.let { haven ->
        SafeHavenDetailSheet(
            haven = haven,
            onNavigateHere = {
                viewModel.planSafeRoute(
                    originName = "My location",
                    origin = viewModel.container.locationService.effectiveLocation,
                    destinationName = haven.name,
                    destination = haven.coordinate
                )
                selectedHaven = null
            },
            onDismiss = { selectedHaven = null }
        )
    }

    selectedTransitStop?.let { stop ->
        TransitStopDetailSheet(
            stop = stop,
            onRefresh = {
                val summary = app.havn.incidentreporter.model.TransitStopSummary(
                    stop.id, stop.name, null, stop.coordinate, stop.modes
                )
                viewModel.loadTransitStopDetail(summary)
            },
            onSafeRouteHere = {
                viewModel.planSafeRoute(
                    originName = "My location",
                    origin = viewModel.container.locationService.effectiveLocation,
                    destinationName = stop.name,
                    destination = stop.coordinate
                )
                selectedTransitStop = null
            },
            onCallTaxi = {
                selectedTransitStop = null
                showTaxiSheet = true
            },
            onDismiss = { selectedTransitStop = null }
        )
    }

    selectedTransitAlert?.let { alert ->
        TransitAlertDetailSheet(
            alert = alert,
            isIgnored = alert.ignoreKey in settings.ignoredIncidentKeys,
            onToggleIgnore = { viewModel.toggleIgnore(alert.ignoreKey) },
            onDismiss = { selectedTransitAlert = null }
        )
    }

    if (showLayersSheet) {
        MapLayersSheet(
            settings = settings,
            onSatelliteChanged = viewModel::setSatelliteStyle,
            onPoliceChanged = viewModel::setShowPoliceReports,
            onSafeHavensChanged = viewModel::setShowSafeHavens,
            onTransitChanged = viewModel::setShowTransitStops,
            onTimeFilterChanged = viewModel::setTimeFilter,
            onDismiss = { showLayersSheet = false }
        )
    }

    if (showReportSheet) {
        val voiceMemoState by viewModel.voiceMemoState.collectAsState()
        ReportIncidentSheet(
            currentLocation = viewModel.container.locationService.effectiveLocation,
            isSignedIn = viewModel.container.supabaseService.isSignedInNonAnonymous,
            voiceMemoState = voiceMemoState,
            onStartRecording = { viewModel.container.voiceMemoService.startRecording() },
            onStopRecording = { viewModel.container.voiceMemoService.stopRecording() },
            onTogglePlayRecording = {
                voiceMemoState.recordedFile?.absolutePath?.let {
                    viewModel.container.voiceMemoService.togglePlayback(it)
                }
            },
            onDeleteRecording = { viewModel.container.voiceMemoService.clearRecording() },
            onSearchAddress = { q -> viewModel.searchPlaces(q) },
            onSubmit = { cat, sev, title, details, coord, anon, file, dur ->
                viewModel.submitIncident(cat, sev, title, details, coord, anon, file, dur)
                viewModel.container.voiceMemoService.stopPlayback()
            },
            onDismiss = { showReportSheet = false }
        )
    }

    if (showRouteSearchSheet) {
        SafeRouteSearchSheet(
            currentLocation = viewModel.container.locationService.effectiveLocation,
            myPlaces = settings.myPlaces,
            onSearchPlaces = { q -> viewModel.searchPlaces(q) },
            onStartRoute = { oName, orig, dName, dest ->
                viewModel.planSafeRoute(oName, orig, dName, dest)
            },
            onDismiss = { showRouteSearchSheet = false }
        )
    }

    if (showRouteDetailSheet && routePlan != null) {
        RouteDetailSheet(
            plan = routePlan!!,
            selectedMode = routeMode,
            onSelectMode = viewModel::selectRouteMode,
            onEndRoute = viewModel::clearActiveRoute,
            onDismiss = { showRouteDetailSheet = false }
        )
    }

    if (showToolkitSheet) {
        SafetyToolkitSheet(
            onOpenSafetyTimer = { showToolkitSheet = false; showTimerSheet = true },
            onOpenFakeCall = { showToolkitSheet = false; showFakeCallSheet = true },
            onOpenTaxi = { showToolkitSheet = false; showTaxiSheet = true },
            onOpenGuardianTrack = { showToolkitSheet = false; showGuardianSheet = true },
            onDismiss = { showToolkitSheet = false }
        )
    }

    if (showTimerSheet) {
        val safetyTimer by viewModel.safetyTimerState.collectAsState()
        SafetyTimerSheet(
            state = safetyTimer,
            defaultDisplayName = settings.walkDisplayName,
            defaultShareLive = settings.walkLiveSharingEnabled,
            primaryContact = settings.myPlaces.contacts.firstOrNull(),
            onStartTimer = { mins, dest, live, name ->
                viewModel.setWalkDisplayName(name)
                viewModel.setWalkLiveSharing(live)
                viewModel.container.safetyTimerService.startTimer(
                    durationMinutes = mins,
                    destinationNote = dest,
                    shareLiveWalk = live,
                    displayName = name,
                    currentCoordinate = viewModel.container.locationService.effectiveLocation
                )
            },
            onAddFiveMinutes = { viewModel.container.safetyTimerService.addFiveMinutes() },
            onDisarmWithBiometrics = onRequestBiometricDisarm,
            onShareWalkSms = {
                val intent = viewModel.container.safetyTimerService.buildShareWalkSmsIntent(
                    settings.myPlaces.contacts.firstOrNull(),
                    viewModel.container.locationService.effectiveLocation
                )
                runCatching { context.startActivity(intent) }
            },
            onSendSosSms = {
                val intent = viewModel.container.safetyTimerService.buildEmergencySosSmsIntent(
                    settings.myPlaces.contacts.firstOrNull(),
                    viewModel.container.locationService.effectiveLocation
                )
                runCatching { context.startActivity(intent) }
            },
            onOpenGuardianTrack = { showTimerSheet = false; showGuardianSheet = true },
            onDismiss = { showTimerSheet = false }
        )
    }

    if (showFakeCallSheet) {
        FakeCallLauncherSheet(
            defaultCaller = settings.fakeCallerName,
            onTriggerCall = { caller, delaySec ->
                viewModel.setFakeCallerName(caller)
                viewModel.container.fakeCallService.scheduleFakeCall(caller, delaySec)
            },
            onDismiss = { showFakeCallSheet = false }
        )
    }

    if (showTaxiSheet) {
        TaxiLauncherSheet(onDismiss = { showTaxiSheet = false })
    }

    if (showGuardianSheet) {
        val guardianState by viewModel.guardianState.collectAsState()
        GuardianTrackSheet(
            state = guardianState,
            onStartTracking = viewModel::startGuardianTracking,
            onStopTracking = viewModel::stopGuardianTracking,
            onDismiss = { showGuardianSheet = false }
        )
    }
}

@Composable
private fun MapRoutePlanningPill(viewModel: HavnViewModel) {
    val isPlanning by viewModel.isPlanningRoute.collectAsState()
    AnimatedVisibility(
        visible = isPlanning,
        enter = slideInVertically(tween(180)) { -it / 2 } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(150)) { -it / 2 } + fadeOut(tween(140)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            HavnFloatingSurface(shape = CircleShape, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.safest_route),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MapLayersIconButton(
    viewModel: HavnViewModel,
    onClick: () -> Unit
) {
    val isSyncing by viewModel.isSyncing.collectAsState()
    IconButton(onClick = onClick) {
        AnimatedContent(
            targetState = isSyncing,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.85f)) togetherWith
                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.85f))
            },
            label = "mapSyncIcon"
        ) { syncing ->
            if (syncing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Rounded.Layers,
                    contentDescription = stringResource(R.string.map_layers),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MapPriorityBannerSlot(
    viewModel: HavnViewModel,
    primaryContact: app.havn.incidentreporter.model.TrustedContact?,
    onOpenTimerSheet: () -> Unit,
    onSelectIncident: (Incident) -> Unit,
    onRequestBiometricDisarm: () -> Unit
) {
    val context = LocalContext.current
    val safetyTimer by viewModel.safetyTimerState.collectAsState()
    val approaching by viewModel.approachingIncident.collectAsState()
    val routeUpdate by viewModel.routeUpdateBanner.collectAsState()

    val activeBannerKind = when {
        safetyTimer.phase == SafetyTimerPhase.ESCALATED -> "escalated"
        approaching != null -> "approaching"
        routeUpdate != null -> "route_update"
        safetyTimer.phase != SafetyTimerPhase.IDLE -> "timer"
        else -> "none"
    }
    AnimatedContent(
        targetState = activeBannerKind,
        transitionSpec = {
            (slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { -it / 2 } + fadeIn(tween(220))) togetherWith
                (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(160)))
        },
        modifier = Modifier.padding(horizontal = 16.dp),
        label = "mapPriorityBanner"
    ) { bannerKind ->
        when (bannerKind) {
            "escalated", "timer" -> {
                ActiveSafetyTimerBanner(
                    state = safetyTimer,
                    onOpenSheet = onOpenTimerSheet,
                    onAddFiveMinutes = { viewModel.container.safetyTimerService.addFiveMinutes() },
                    onShare = {
                        val intent = viewModel.container.safetyTimerService.buildShareWalkSmsIntent(
                            primaryContact,
                            viewModel.container.locationService.effectiveLocation
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    onDisarm = onRequestBiometricDisarm
                )
            }
            "approaching" -> approaching?.let { appState ->
                ApproachingIncidentBanner(
                    state = appState,
                    onViewDetails = { onSelectIncident(appState.incident) },
                    onDismiss = { viewModel.container.locationService.dismissApproachingBanner() }
                )
            }
            "route_update" -> routeUpdate?.let { update ->
                RouteUpdateBanner(
                    update = update,
                    onDismiss = { viewModel.dismissRouteUpdateBanner() }
                )
            }
        }
    }
}

@Composable
private fun MapCompassSlot(
    bearingState: DoubleState,
    tiltState: DoubleState,
    onResetNorth: () -> Unit
) {
    val isOffNorth by remember {
        derivedStateOf {
            val normalizedBearing = ((bearingState.doubleValue % 360.0) + 360.0) % 360.0
            (normalizedBearing > 1.0 && normalizedBearing < 359.0) || tiltState.doubleValue > 1.0
        }
    }
    AnimatedVisibility(
        visible = isOffNorth,
        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(180)),
        exit = scaleOut(tween(150)) + fadeOut(tween(140))
    ) {
        MapCompassButton(
            bearingProvider = { bearingState.doubleValue.toFloat() },
            onClick = onResetNorth
        )
    }
}

@Composable
private fun MapCompassButton(
    bearingProvider: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val southColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val pivotColor = MaterialTheme.colorScheme.surface
    val northColor = semantic.danger

    HavnFloatingSurface(
        onClick = onClick,
        shape = CircleShape,
        shadowElevation = 6.dp,
        modifier = modifier.size(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val halfLen = size.minDimension * 0.44f
                val halfWidth = size.minDimension * 0.16f

                rotate(degrees = -bearingProvider()) {
                    val northNeedle = Path().apply {
                        moveTo(cx, cy - halfLen)
                        lineTo(cx + halfWidth, cy)
                        lineTo(cx - halfWidth, cy)
                        close()
                    }
                    val southNeedle = Path().apply {
                        moveTo(cx, cy + halfLen)
                        lineTo(cx + halfWidth, cy)
                        lineTo(cx - halfWidth, cy)
                        close()
                    }
                    drawPath(northNeedle, color = northColor)
                    drawPath(southNeedle, color = southColor)
                    drawCircle(color = pivotColor, radius = size.minDimension * 0.065f)
                }
            }
        }
    }
}
