package app.havn.incidentreporter.model

import java.util.UUID

data class RouteDanger(
    val id: String,
    val title: String,
    val coordinate: LatLng,
    val severity: IncidentSeverity,
    val reportedAtMs: Long,
    val weight: Double = 1.0
) {
    val radiusMeters: Double
        get() = when (severity) {
            IncidentSeverity.LOW -> 60.0
            IncidentSeverity.MEDIUM -> 100.0
            IncidentSeverity.HIGH -> 150.0
        }

    fun penaltySeconds(nowMs: Long = System.currentTimeMillis()): Double {
        val base = when (severity) {
            IncidentSeverity.LOW -> 300.0
            IncidentSeverity.MEDIUM -> 600.0
            IncidentSeverity.HIGH -> 1200.0
        }
        val hoursAgo = ((nowMs - reportedAtMs).coerceAtLeast(0L)) / 3_600_000.0
        val recency = when {
            hoursAgo < 4.0 -> 1.0
            hoursAgo < 12.0 -> 0.6
            hoursAgo < 24.0 -> 0.3
            else -> 0.0
        }
        return base * recency * weight
    }
}

data class WalkingStep(
    val id: Int,
    val instruction: String,
    val distanceMeters: Double
)

data class SafeRoute(
    val id: String = UUID.randomUUID().toString(),
    val polyline: List<LatLng>,
    val travelTimeSeconds: Double,
    val distanceMeters: Double,
    val dangersPassed: List<RouteDanger>,
    val steps: List<WalkingStep>,
    val penaltySeconds: Double
) {
    val score: Double get() = travelTimeSeconds + penaltySeconds
}

enum class RouteMode { WALK, TRANSIT }

data class ScoredTransitTrip(
    val trip: TransitTrip,
    val dangersPassed: List<RouteDanger>
) {
    fun penaltySeconds(nowMs: Long = System.currentTimeMillis()): Double =
        dangersPassed.sumOf { it.penaltySeconds(nowMs) }

    fun score(nowMs: Long = System.currentTimeMillis()): Double =
        ((trip.arrivalMs - nowMs).coerceAtLeast(0L) / 1000.0) + penaltySeconds(nowMs)
}

data class RouteUpdate(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val isRerouted: Boolean
)

data class SafeRoutePlan(
    val originName: String,
    val origin: LatLng,
    val destinationName: String,
    val destination: LatLng,
    val recommended: SafeRoute,
    val fastest: SafeRoute,
    val alternatives: List<SafeRoute>,
    val transitTrips: List<ScoredTransitTrip>
) {
    val extraTimeSeconds: Double
        get() = (recommended.travelTimeSeconds - fastest.travelTimeSeconds).coerceAtLeast(0.0)

    val avoidedDangers: Int
        get() = (fastest.dangersPassed.size - recommended.dangersPassed.size).coerceAtLeast(0)

    fun isTransitFaster(nowMs: Long = System.currentTimeMillis()): Boolean {
        val bestTransit = transitTrips.minByOrNull { it.score(nowMs) } ?: return false
        return bestTransit.score(nowMs) + 180.0 < recommended.score
    }
}
