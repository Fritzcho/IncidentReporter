package app.havn.incidentreporter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.havn.incidentreporter.data.local.AppSettings
import app.havn.incidentreporter.data.local.SampleIncidents
import app.havn.incidentreporter.data.remote.PlaceSearchResult
import app.havn.incidentreporter.model.ActiveWalkRecord
import app.havn.incidentreporter.model.CuratedStockholmHavens
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.IncidentTimeFilter
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.PreferredTravelMode
import app.havn.incidentreporter.model.RouteCaution
import app.havn.incidentreporter.model.RouteDanger
import app.havn.incidentreporter.model.RouteMode
import app.havn.incidentreporter.model.RouteUpdate
import app.havn.incidentreporter.model.SafeHaven
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.model.SavedPlace
import app.havn.incidentreporter.model.ShakeTriggerAction
import app.havn.incidentreporter.model.TemporaryHome
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitStop
import app.havn.incidentreporter.model.TransitStopSummary
import app.havn.incidentreporter.model.TrustedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class GuardianTrackState(
    val shareCodeInput: String = "",
    val isTracking: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val walk: ActiveWalkRecord? = null,
    val breadcrumbs: List<LatLng> = emptyList()
)

class HavnViewModel(val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Nullable while DataStore loads so returning users never see an onboarding flash. */
    val hasCompletedOnboarding: StateFlow<Boolean?> = container.prefs.hasCompletedOnboardingFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allIncidents: StateFlow<List<Incident>> = container.incidentDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userLocation = container.locationService.userLocation
    val approachingIncident = container.locationService.approachingIncident
    val safetyTimerState = container.safetyTimerService.state
    val fakeCallState = container.fakeCallService.state
    val voiceMemoState = container.voiceMemoService.state
    val authSession = container.supabaseService.session
    val userProfile = container.supabaseService.profile
    val demoOrgName = container.supabaseService.demoOrgName

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _safeHavens = MutableStateFlow<List<SafeHaven>>(CuratedStockholmHavens.list)
    val safeHavens: StateFlow<List<SafeHaven>> = _safeHavens.asStateFlow()

    private val _nearestTransitStops = MutableStateFlow<List<TransitStop>>(emptyList())
    val nearestTransitStops: StateFlow<List<TransitStop>> = _nearestTransitStops.asStateFlow()

    private val _visibleTransitSummaries = MutableStateFlow<List<TransitStopSummary>>(emptyList())
    val visibleTransitSummaries: StateFlow<List<TransitStopSummary>> = _visibleTransitSummaries.asStateFlow()

    private val _transitAlerts = MutableStateFlow<List<TransitSafetyAlert>>(emptyList())
    val transitAlerts: StateFlow<List<TransitSafetyAlert>> = _transitAlerts.asStateFlow()

    private val _activeRoutePlan = MutableStateFlow<SafeRoutePlan?>(null)
    val activeRoutePlan: StateFlow<SafeRoutePlan?> = _activeRoutePlan.asStateFlow()

    private val _selectedRouteMode = MutableStateFlow(RouteMode.WALK)
    val selectedRouteMode: StateFlow<RouteMode> = _selectedRouteMode.asStateFlow()

    private val _isPlanningRoute = MutableStateFlow(false)
    val isPlanningRoute: StateFlow<Boolean> = _isPlanningRoute.asStateFlow()

    private val _routeUpdateBanner = MutableStateFlow<RouteUpdate?>(null)
    val routeUpdateBanner: StateFlow<RouteUpdate?> = _routeUpdateBanner.asStateFlow()

    private val _guardianState = MutableStateFlow(GuardianTrackState())
    val guardianState: StateFlow<GuardianTrackState> = _guardianState.asStateFlow()

    private var guardianPollJob: Job? = null
    private var routeMonitorJob: Job? = null
    private var boundsJob: Job? = null

    /** Filtered incidents respecting time window and police layer toggle. */
    val visibleMapIncidents: StateFlow<List<Incident>> = combine(allIncidents, settings) { list, s ->
        val cutoffMs = System.currentTimeMillis() - s.timeFilter.hours * 3_600_000L
        list.filter { inc ->
            inc.timestampEpochMs >= cutoffMs && (s.showPoliceReports || !inc.isPoliceReport)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        bootstrap()
        observeLocationSideEffects()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                seedStockholmSamplesIfNeeded()
            }
            // Let initial UI frames & map tiles settle before heavy network syncs
            delay(300L)
            launch {
                container.supabaseService.restoreAndEnsureSession()
                syncAllSources(force = true)
            }
            launch {
                if (settings.value.showTransitStops) {
                    refreshTransitNearUser()
                }
            }
        }
    }

    private fun observeLocationSideEffects() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(userLocation, visibleMapIncidents, settings) { loc, incidents, s ->
                Triple(loc, incidents, s)
            }.collect { (loc, incidents, s) ->
                if (loc != null) {
                    container.safetyTimerService.onLocationUpdated(loc)
                    container.locationService.checkProximity(
                        activeIncidents = incidents,
                        ignoredKeys = s.ignoredIncidentKeys,
                        thresholdMeters = s.proximityDistanceMeters,
                        enabled = s.proximityAlertsEnabled
                    )
                }
            }
        }
    }

    private suspend fun seedStockholmSamplesIfNeeded() {
        val existing = container.incidentDao.getAll()
        val hasOutdated = existing.any { it.latitude < 50.0 }
        if (existing.isEmpty() || hasOutdated) {
            if (hasOutdated) container.incidentDao.deleteAll()
            container.incidentDao.upsertAll(SampleIncidents.create())
        }
    }

    fun reloadStockholmSamples() {
        viewModelScope.launch {
            container.incidentDao.upsertAll(SampleIncidents.create())
        }
    }

    fun syncAllSources(force: Boolean = false) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val ref = container.locationService.effectiveLocation
                container.policeApiService.syncWithDatabase(ref, force = force)
                container.supabaseService.fetchRemoteIncidents(hoursAgo = 48)
                _transitAlerts.value = container.slTransitService.fetchSafetyAlerts(force = force)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun refreshTransitNearUser() {
        viewModelScope.launch {
            val center = container.locationService.effectiveLocation
            _nearestTransitStops.value = container.slTransitService.nearestStops(center)
        }
    }

    fun onMapBoundsChanged(north: Double, south: Double, east: Double, west: Double) {
        if (!settings.value.showTransitStops) return
        boundsJob?.cancel()
        boundsJob = viewModelScope.launch {
            delay(180L)
            val stops = withContext(Dispatchers.Default) {
                container.slTransitService.stopsInBounds(north, south, east, west)
            }
            val current = _visibleTransitSummaries.value
            if (current.size != stops.size || current.zip(stops).any { (a, b) -> a.id != b.id }) {
                _visibleTransitSummaries.value = stops
            }
        }
    }

    suspend fun loadTransitStopDetail(summary: TransitStopSummary): TransitStop =
        container.slTransitService.fetchStopDetail(summary)

    // MARK: - Report Incident & Community Verification

    fun submitIncident(
        category: IncidentCategory,
        severity: IncidentSeverity,
        title: String,
        details: String,
        coordinate: LatLng,
        reportAnonymously: Boolean,
        audioFile: File?,
        audioDurationSeconds: Double?
    ) {
        viewModelScope.launch {
            val profile = userProfile.value
            val reporter = if (!reportAnonymously && container.supabaseService.isSignedInNonAnonymous) {
                val name = profile?.displayName?.ifBlank { profile.email?.substringBefore("@") } ?: "Verified"
                "$name ✓"
            } else {
                "Anonymous"
            }

            val finalTitle = title.trim().ifBlank { category.rawValue }
            val incident = Incident(
                id = UUID.randomUUID().toString(),
                title = finalTitle,
                details = details.trim(),
                latitude = coordinate.latitude,
                longitude = coordinate.longitude,
                categoryRaw = category.rawValue,
                severityRaw = severity.rawValue,
                timestampEpochMs = System.currentTimeMillis(),
                reportedBy = reporter,
                audioFileName = audioFile?.name,
                audioDurationSeconds = audioDurationSeconds
            )
            container.incidentDao.upsert(incident)
            container.supabaseService.publishIncident(incident, audioFile)
        }
    }

    fun voteOnIncident(incident: Incident, voteType: String) {
        viewModelScope.launch {
            val previous = container.prefs.getIncidentVote(incident.id)
            if (previous == voteType) return@launch

            var stillThere = incident.stillThereCount
            var safeNow = incident.safeNowCount
            if (previous == "still_there") stillThere = (stillThere - 1).coerceAtLeast(0)
            if (previous == "safe_now") safeNow = (safeNow - 1).coerceAtLeast(0)
            if (voteType == "still_there") stillThere += 1 else safeNow += 1

            container.prefs.setIncidentVote(incident.id, voteType)
            container.incidentDao.updateVotes(incident.id, stillThere, safeNow)
            container.supabaseService.submitVerificationVote(incident.id, voteType)
        }
    }

    fun toggleIgnore(ignoreKey: String) {
        viewModelScope.launch { container.prefs.toggleIgnoreKey(ignoreKey) }
    }

    fun clearExpiredAlerts() {
        viewModelScope.launch {
            val cutoff = System.currentTimeMillis() - 48L * 3_600_000L
            container.incidentDao.deleteOlderThan(cutoff)
        }
    }

    // MARK: - Safe Route Planning & Active Route Monitoring

    fun planSafeRoute(
        originName: String,
        origin: LatLng,
        destinationName: String,
        destination: LatLng
    ) {
        viewModelScope.launch {
            _isPlanningRoute.value = true
            try {
                val dangers = buildActiveRouteDangers()
                val plan = container.safeRouteService.planSafeRoute(
                    originName = originName,
                    origin = origin,
                    destinationName = destinationName,
                    destination = destination,
                    dangers = dangers
                )
                _activeRoutePlan.value = plan
                if (plan != null) {
                    _selectedRouteMode.value = when (settings.value.preferredTravelMode) {
                        PreferredTravelMode.WALK -> RouteMode.WALK
                        PreferredTravelMode.TRANSIT ->
                            if (plan.transitTrips.isNotEmpty()) RouteMode.TRANSIT else RouteMode.WALK
                        PreferredTravelMode.AUTOMATIC ->
                            if (plan.isTransitFaster()) RouteMode.TRANSIT else RouteMode.WALK
                    }
                    startActiveRouteMonitoring()
                }
            } finally {
                _isPlanningRoute.value = false
            }
        }
    }

    fun selectRouteMode(mode: RouteMode) {
        _selectedRouteMode.value = mode
    }

    fun clearActiveRoute() {
        routeMonitorJob?.cancel()
        _activeRoutePlan.value = null
        _routeUpdateBanner.value = null
    }

    fun dismissRouteUpdateBanner() {
        _routeUpdateBanner.value = null
    }

    private fun buildActiveRouteDangers(): List<RouteDanger> {
        val ignored = settings.value.ignoredIncidentKeys
        val weight = settings.value.routeCaution.penaltyWeight
        val incidentDangers = visibleMapIncidents.value
            .filter { it.ignoreKey !in ignored }
            .map {
                RouteDanger(
                    id = it.id,
                    title = it.title,
                    coordinate = it.coordinate,
                    severity = it.severity,
                    reportedAtMs = it.timestampEpochMs,
                    weight = weight
                )
            }
        val transitDangers = _transitAlerts.value
            .filter { it.ignoreKey !in ignored }
            .map {
                RouteDanger(
                    id = it.id,
                    title = "${it.stopName}: ${it.header}",
                    coordinate = it.coordinate,
                    severity = it.severity,
                    reportedAtMs = it.reportedAtMs,
                    weight = weight
                )
            }
        return incidentDangers + transitDangers
    }

    private fun startActiveRouteMonitoring() {
        routeMonitorJob?.cancel()
        routeMonitorJob = viewModelScope.launch {
            while (isActive) {
                delay(120_000L)
                val currentPlan = _activeRoutePlan.value ?: break
                if (!settings.value.routeAlertsEnabled) continue

                syncAllSources(force = true)
                val oldDangerIds = currentPlan.recommended.dangersPassed.map { it.id }.toSet()
                val dangers = buildActiveRouteDangers()
                val newNear = dangers.filter { d ->
                    d.id !in oldDangerIds &&
                        LatLng.distanceToPolylineMeters(d.coordinate, currentPlan.recommended.polyline) <= d.radiusMeters + 100.0
                }
                if (newNear.isNotEmpty()) {
                    val updated = container.safeRouteService.planSafeRoute(
                        originName = currentPlan.originName,
                        origin = container.locationService.effectiveLocation,
                        destinationName = currentPlan.destinationName,
                        destination = currentPlan.destination,
                        dangers = dangers
                    )
                    if (updated != null) {
                        _activeRoutePlan.value = updated
                    }
                    val update = RouteUpdate(
                        title = "New alert along your route",
                        message = "${newNear.first().title} — route updated for safety.",
                        isRerouted = updated != null
                    )
                    _routeUpdateBanner.value = update
                    container.notificationService.showRouteUpdate(update.title, update.message)
                }
            }
        }
    }

    suspend fun searchPlaces(query: String): List<PlaceSearchResult> =
        container.safeRouteService.searchPlaces(query, container.locationService.effectiveLocation)

    // MARK: - Guardian Track ("Follow a Friend's Live Walk")

    fun startGuardianTracking(shareCode: String) {
        val clean = shareCode.trim().uppercase()
        if (clean.isBlank()) return
        guardianPollJob?.cancel()
        _guardianState.value = GuardianTrackState(
            shareCodeInput = clean,
            isTracking = true,
            isLoading = true
        )
        guardianPollJob = viewModelScope.launch {
            while (isActive) {
                val record = container.supabaseService.fetchActiveWalk(clean)
                if (record == null) {
                    _guardianState.value = _guardianState.value.copy(
                        isLoading = false,
                        error = "No active walk found for code $clean."
                    )
                } else {
                    val prev = _guardianState.value.breadcrumbs
                    val lat = record.currentLatitude
                    val lon = record.currentLongitude
                    val nextCrumbs = if (lat != null && lon != null) {
                        val pt = LatLng(lat, lon)
                        if (prev.lastOrNull()?.distanceMetersTo(pt)?.let { it >= 3.0 } != false) {
                            prev + pt
                        } else prev
                    } else prev
                    _guardianState.value = _guardianState.value.copy(
                        isLoading = false,
                        error = null,
                        walk = record,
                        breadcrumbs = nextCrumbs
                    )
                }
                delay(8_000L)
            }
        }
    }

    fun stopGuardianTracking() {
        guardianPollJob?.cancel()
        _guardianState.value = GuardianTrackState()
    }

    // MARK: - Preferences & Places

    fun completeOnboarding() = viewModelScope.launch {
        container.prefs.setHasCompletedOnboarding(true)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { container.prefs.setDynamicColor(enabled) }
    fun setSatelliteStyle(enabled: Boolean) = viewModelScope.launch { container.prefs.setSatelliteStyle(enabled) }
    fun setShowPoliceReports(enabled: Boolean) = viewModelScope.launch { container.prefs.setShowPoliceReports(enabled) }
    fun setShowSafeHavens(enabled: Boolean) = viewModelScope.launch { container.prefs.setShowSafeHavens(enabled) }
    fun setShowTransitStops(enabled: Boolean) = viewModelScope.launch { container.prefs.setShowTransitStops(enabled) }
    fun setTimeFilter(filter: IncidentTimeFilter) = viewModelScope.launch { container.prefs.setTimeFilter(filter) }
    fun setShakeAction(action: ShakeTriggerAction) = viewModelScope.launch { container.prefs.setShakeAction(action) }
    fun setProximityAlertsEnabled(enabled: Boolean) = viewModelScope.launch { container.prefs.setProximityAlertsEnabled(enabled) }
    fun setProximityDistance(meters: Double) = viewModelScope.launch { container.prefs.setProximityDistance(meters) }
    fun setRouteCaution(caution: RouteCaution) = viewModelScope.launch { container.prefs.setRouteCaution(caution) }
    fun setPreferredTravelMode(mode: PreferredTravelMode) = viewModelScope.launch { container.prefs.setPreferredTravelMode(mode) }
    fun setRouteAlertsEnabled(enabled: Boolean) = viewModelScope.launch { container.prefs.setRouteAlertsEnabled(enabled) }
    fun setFakeCallerName(name: String) = viewModelScope.launch { container.prefs.setFakeCallerName(name) }
    fun setWalkDisplayName(name: String) = viewModelScope.launch { container.prefs.setWalkDisplayName(name) }
    fun setWalkLiveSharing(enabled: Boolean) = viewModelScope.launch { container.prefs.setWalkLiveSharing(enabled) }
    fun clearAllIgnoredDangers() = viewModelScope.launch { container.prefs.clearAllIgnoredKeys() }

    fun saveHome(place: SavedPlace) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(home = place) }
    }

    fun saveTemporaryHome(place: SavedPlace, untilMs: Long) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(temporaryHome = TemporaryHome(place, untilMs)) }
    }

    fun clearTemporaryHome() = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(temporaryHome = null) }
    }

    fun addSavedPlace(place: SavedPlace) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(places = it.places + place) }
    }

    fun removeSavedPlace(id: String) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(places = it.places.filterNot { p -> p.id == id }) }
    }

    fun addTrustedContact(contact: TrustedContact) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(contacts = it.contacts + contact) }
    }

    fun removeTrustedContact(id: String) = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(contacts = it.contacts.filterNot { c -> c.id == id }) }
    }

    fun promoteContactToPrimary(id: String) = viewModelScope.launch {
        container.prefs.updateMyPlaces { data ->
            val target = data.contacts.firstOrNull { it.id == id } ?: return@updateMyPlaces data
            data.copy(contacts = listOf(target) + data.contacts.filterNot { it.id == id })
        }
    }

    fun removeAllPlacesAndContacts() = viewModelScope.launch {
        container.prefs.updateMyPlaces { it.copy(home = null, temporaryHome = null, places = emptyList(), contacts = emptyList()) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HavnViewModel(container) as T
    }
}
