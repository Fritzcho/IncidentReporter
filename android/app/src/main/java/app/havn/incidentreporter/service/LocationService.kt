package app.havn.incidentreporter.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.LatLng
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ApproachingIncidentState(
    val incident: Incident,
    val distanceMeters: Int
)

class LocationService(
    private val context: Context,
    private val notificationService: NotificationService
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    private val _userLocation = MutableStateFlow<LatLng?>(null)
    val userLocation: StateFlow<LatLng?> = _userLocation.asStateFlow()

    private val _approachingIncident = MutableStateFlow<ApproachingIncidentState?>(null)
    val approachingIncident: StateFlow<ApproachingIncidentState?> = _approachingIncident.asStateFlow()

    private val alertedIncidentIds = mutableSetOf<String>()
    private var isTracking = false

    val effectiveLocation: LatLng
        get() = _userLocation.value ?: LatLng.STOCKHOLM_CENTER

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            _userLocation.value = LatLng(loc.latitude, loc.longitude)
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun startUpdates() {
        if (isTracking || !hasLocationPermission()) return
        isTracking = true

        fusedClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                _userLocation.value = LatLng(loc.latitude, loc.longitude)
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMinUpdateDistanceMeters(10f)
            .build()

        fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
    }

    fun stopUpdates() {
        if (!isTracking) return
        fusedClient.removeLocationUpdates(locationCallback)
        isTracking = false
    }

    fun checkProximity(
        activeIncidents: List<Incident>,
        ignoredKeys: Set<String>,
        thresholdMeters: Double,
        enabled: Boolean
    ) {
        if (!enabled) {
            _approachingIncident.value = null
            return
        }
        val current = _userLocation.value ?: return
        val nearest = activeIncidents
            .filter { it.ignoreKey !in ignoredKeys && !it.isExpired() }
            .map { it to current.distanceMetersTo(it.coordinate) }
            .filter { it.second <= thresholdMeters }
            .minByOrNull { it.second }

        if (nearest == null) {
            _approachingIncident.value = null
            return
        }
        val (incident, dist) = nearest
        val distInt = dist.toInt()
        _approachingIncident.value = ApproachingIncidentState(incident, distInt)
        if (alertedIncidentIds.add(incident.id)) {
            notificationService.showProximityAlert(incident.id, incident.title, distInt)
        }
    }

    fun dismissApproachingBanner() {
        _approachingIncident.value = null
    }
}
