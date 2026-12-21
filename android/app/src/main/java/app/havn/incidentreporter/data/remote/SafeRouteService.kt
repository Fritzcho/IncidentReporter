package app.havn.incidentreporter.data.remote

import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.RouteDanger
import app.havn.incidentreporter.model.SafeRoute
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.model.ScoredTransitTrip
import app.havn.incidentreporter.model.WalkingStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale

@Serializable
data class PlaceSearchResult(
    val displayName: String,
    val shortName: String,
    val coordinate: LatLng
)

class SafeRouteService(
    private val slTransitService: SLTransitService
) {

    /**
     * Plans a walking + public-transit safe route between [origin] and [destination],
     * scoring routes against [dangers] and computing perpendicular detours around the worst danger.
     */
    suspend fun planSafeRoute(
        originName: String,
        origin: LatLng,
        destinationName: String,
        destination: LatLng,
        dangers: List<RouteDanger>,
        nowMs: Long = System.currentTimeMillis()
    ): SafeRoutePlan? = withContext(Dispatchers.Default) { coroutineScope {
        val walkDeferred = async { fetchOsrmWalkingRoutes(listOf(origin, destination), alternatives = true) }
        val transitDeferred = async { slTransitService.fetchTransitTrips(origin, destination) }

        val rawWalkRoutes = walkDeferred.await().ifEmpty {
            listOf(fallbackDirectWalkRoute(origin, destination))
        }
        val scoredBase = rawWalkRoutes.map { scoreRoute(it, dangers, nowMs) }.toMutableList()
        val fastest = scoredBase.minBy { it.travelTimeSeconds }

        // If fastest route passes dangers, compute left & right perpendicular detours around the worst danger
        val worstDanger = fastest.dangersPassed.maxByOrNull { it.penaltySeconds(nowMs) }
        if (worstDanger != null) {
            val bearing = origin.bearingDegreesTo(destination)
            val detourDistance = worstDanger.radiusMeters + 150.0
            val leftWaypoint = worstDanger.coordinate.offsetBy(detourDistance, (bearing + 270.0) % 360.0)
            val rightWaypoint = worstDanger.coordinate.offsetBy(detourDistance, (bearing + 90.0) % 360.0)

            val leftDeferred = async { fetchOsrmWalkingRoutes(listOf(origin, leftWaypoint, destination), alternatives = false) }
            val rightDeferred = async { fetchOsrmWalkingRoutes(listOf(origin, rightWaypoint, destination), alternatives = false) }

            (leftDeferred.await() + rightDeferred.await()).forEach { detour ->
                scoredBase += scoreRoute(detour, dangers, nowMs)
            }
        }

        val recommended = scoredBase.minBy { it.score }
        val alternatives = scoredBase.filter { it.id != recommended.id }.take(2)

        val transitTrips = transitDeferred.await().map { trip ->
            val passed = dangers.filter { d ->
                val hitsWalk = trip.legs.any { leg ->
                    leg.mode == null && LatLng.distanceToPolylineMeters(d.coordinate, leg.coordinates) <= d.radiusMeters
                }
                val hitsStop = trip.legs.any { leg ->
                    d.coordinate.distanceMetersTo(leg.from.coordinate) <= d.radiusMeters + 50.0 ||
                        d.coordinate.distanceMetersTo(leg.to.coordinate) <= d.radiusMeters + 50.0
                }
                hitsWalk || hitsStop
            }
            ScoredTransitTrip(trip = trip, dangersPassed = passed)
        }.sortedBy { it.score(nowMs) }

        SafeRoutePlan(
            originName = originName,
            origin = origin,
            destinationName = destinationName,
            destination = destination,
            recommended = recommended,
            fastest = fastest,
            alternatives = alternatives,
            transitTrips = transitTrips
        )
    } }

    internal fun scoreRoute(
        route: RawWalkRoute,
        dangers: List<RouteDanger>,
        nowMs: Long = System.currentTimeMillis()
    ): SafeRoute {
        val passed = dangers.filter { danger ->
            LatLng.distanceToPolylineMeters(danger.coordinate, route.polyline) <= danger.radiusMeters
        }
        val penalty = passed.sumOf { it.penaltySeconds(nowMs) }
        return SafeRoute(
            polyline = route.polyline,
            travelTimeSeconds = route.durationSeconds,
            distanceMeters = route.distanceMeters,
            dangersPassed = passed,
            steps = route.steps,
            penaltySeconds = penalty
        )
    }

    internal data class RawWalkRoute(
        val polyline: List<LatLng>,
        val durationSeconds: Double,
        val distanceMeters: Double,
        val steps: List<WalkingStep>
    )

    private suspend fun fetchOsrmWalkingRoutes(
        waypoints: List<LatLng>,
        alternatives: Boolean
    ): List<RawWalkRoute> {
        val coordStr = waypoints.joinToString(";") {
            String.format(Locale.US, "%.6f,%.6f", it.longitude, it.latitude)
        }
        val url = "https://router.project-osrm.org/route/v1/foot/$coordStr" +
            "?overview=full&geometries=geojson&steps=true&alternatives=${if (alternatives) "true" else "false"}"

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Havn-Android/1.0")
            .get()
            .build()

        val body = HttpClientProvider.executeString(req).getOrNull() ?: return emptyList()
        val root = runCatching { HttpClientProvider.json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return emptyList()
        val routesArr = root["routes"]?.jsonArray ?: return emptyList()

        return routesArr.mapNotNull { rEl ->
            val rObj = rEl.jsonObject
            val duration = rObj["duration"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val distance = rObj["distance"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val coords = rObj["geometry"]?.jsonObject?.get("coordinates")?.jsonArray?.mapNotNull { pt ->
                val arr = pt.jsonArray
                val lon = arr.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val lat = arr.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                LatLng(lat, lon)
            }.orEmpty()
            if (coords.size < 2) return@mapNotNull null

            val steps = mutableListOf<WalkingStep>()
            var stepIdx = 0
            rObj["legs"]?.jsonArray?.forEach { legEl ->
                legEl.jsonObject["steps"]?.jsonArray?.forEach { sEl ->
                    val sObj = sEl.jsonObject
                    val dist = sObj["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    val street = sObj["name"]?.jsonPrimitive?.content.orEmpty()
                    val maneuver = sObj["maneuver"]?.jsonObject
                    val type = maneuver?.get("type")?.jsonPrimitive?.content.orEmpty()
                    val modifier = maneuver?.get("modifier")?.jsonPrimitive?.content.orEmpty()
                    val instruction = buildStepInstruction(type, modifier, street)
                    steps += WalkingStep(stepIdx++, instruction, dist)
                }
            }
            RawWalkRoute(coords, duration, distance, steps)
        }
    }

    private fun buildStepInstruction(type: String, modifier: String, street: String): String {
        val onStreet = if (street.isNotBlank()) " onto $street" else ""
        return when (type) {
            "depart" -> "Head ${modifier.ifBlank { "straight" }}$onStreet"
            "arrive" -> "Arrive at destination"
            "turn" -> "Turn ${modifier.ifBlank { "ahead" }}$onStreet"
            "continue" -> "Continue ${modifier.ifBlank { "straight" }}$onStreet"
            else -> "${type.replaceFirstChar { it.uppercase() }} $modifier$onStreet".trim()
        }
    }

    private fun fallbackDirectWalkRoute(origin: LatLng, destination: LatLng): RawWalkRoute {
        val dist = origin.distanceMetersTo(destination)
        val duration = (dist / 1.35).coerceAtLeast(60.0)
        return RawWalkRoute(
            polyline = listOf(origin, destination),
            durationSeconds = duration,
            distanceMeters = dist,
            steps = listOf(WalkingStep(0, "Walk toward destination", dist))
        )
    }

    /**
     * Nominatim OpenStreetMap place/address search biased around Stockholm / user location.
     */
    suspend fun searchPlaces(query: String, biasCenter: LatLng = LatLng.STOCKHOLM_CENTER): List<PlaceSearchResult> = withContext(Dispatchers.Default) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val viewbox = String.format(
            Locale.US,
            "%.4f,%.4f,%.4f,%.4f",
            biasCenter.longitude - 0.25,
            biasCenter.latitude + 0.20,
            biasCenter.longitude + 0.25,
            biasCenter.latitude - 0.20
        )
        val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=6&viewbox=$viewbox&bounded=0"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Havn-Android/1.0")
            .get()
            .build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return@withContext emptyList()
        val arr = runCatching { HttpClientProvider.json.parseToJsonElement(body).jsonArray }.getOrNull()
            ?: return@withContext emptyList()

        arr.mapNotNull { el ->
            val obj = el.jsonObject
            val lat = obj["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = obj["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val full = obj["display_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val short = full.split(",").take(2).joinToString(",").trim()
            PlaceSearchResult(
                displayName = full,
                shortName = short,
                coordinate = LatLng(lat, lon)
            )
        }
    }
}
