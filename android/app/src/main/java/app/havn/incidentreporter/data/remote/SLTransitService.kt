package app.havn.incidentreporter.data.remote

import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.TransitDeparture
import app.havn.incidentreporter.model.TransitMode
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitStop
import app.havn.incidentreporter.model.TransitStopSummary
import app.havn.incidentreporter.model.TransitTrip
import app.havn.incidentreporter.model.TripLeg
import app.havn.incidentreporter.model.TripStop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
private data class SlSiteDto(
    val id: Int,
    val name: String,
    val note: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    @SerialName("stop_areas") val stopAreas: List<Int> = emptyList()
)

@Serializable
private data class SlStopPointDto(
    @SerialName("stop_area") val stopArea: SlStopAreaDto? = null
)

@Serializable
private data class SlStopAreaDto(
    val id: Int,
    val type: String? = null
)

@Serializable
private data class SlDeparturesResponseDto(
    val departures: List<SlDepartureDto> = emptyList()
)

@Serializable
private data class SlDepartureDto(
    val destination: String = "",
    val state: String? = null,
    val scheduled: String = "",
    val expected: String? = null,
    val journey: SlJourneyDto? = null,
    @SerialName("stop_point") val stopPoint: SlDepStopPointDto? = null,
    val line: SlLineDto? = null
)

@Serializable
private data class SlJourneyDto(val id: Long = 0L)

@Serializable
private data class SlDepStopPointDto(
    val id: Int = 0,
    val designation: String? = null
)

@Serializable
private data class SlLineDto(
    val designation: String = "",
    @SerialName("transport_mode") val transportMode: String? = null
)

@Serializable
private data class SlDeviationDto(
    @SerialName("deviation_case_id") val caseId: Int,
    val created: String = "",
    @SerialName("message_variants") val messageVariants: List<SlMessageVariantDto> = emptyList(),
    val scope: SlDeviationScopeDto? = null
)

@Serializable
private data class SlMessageVariantDto(
    val header: String = "",
    val details: String = "",
    @SerialName("scope_alias") val scopeAlias: String? = null,
    val language: String = "sv"
)

@Serializable
private data class SlDeviationScopeDto(
    @SerialName("stop_areas") val stopAreas: List<SlScopeStopAreaDto> = emptyList(),
    val lines: List<SlScopeLineDto> = emptyList()
)

@Serializable
private data class SlScopeStopAreaDto(val id: Int)

@Serializable
private data class SlScopeLineDto(@SerialName("transport_mode") val transportMode: String? = null)

class SLTransitService {

    private val stockholmZone = ZoneId.of("Europe/Stockholm")
    private val localTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

    @Volatile
    private var cachedSites: List<TransitStopSummary>? = null

    @Volatile
    private var cachedStopAreaToSite: Map<Int, TransitStopSummary> = emptyMap()

    @Volatile
    private var cachedDeviations: List<TransitSafetyAlert> = emptyList()

    @Volatile
    private var lastDeviationsFetchMs: Long = 0L

    private val sitesLoadMutex = Mutex()

    suspend fun loadSites(): List<TransitStopSummary> {
        cachedSites?.let { return it }
        return sitesLoadMutex.withLock {
            cachedSites?.let { return@withLock it }
            withContext(Dispatchers.Default) {
                coroutineScope {
                    val sitesDeferred = async {
                        val req = Request.Builder()
                            .url("https://transport.integration.sl.se/v1/sites?expand=true")
                            .get()
                            .build()
                        HttpClientProvider.executeString(req).getOrNull()?.let { body ->
                            runCatching { HttpClientProvider.json.decodeFromString<List<SlSiteDto>>(body) }.getOrNull()
                        } ?: emptyList()
                    }
                    val stopPointsDeferred = async {
                        val req = Request.Builder()
                            .url("https://transport.integration.sl.se/v1/stop-points")
                            .get()
                            .build()
                        HttpClientProvider.executeString(req).getOrNull()?.let { body ->
                            runCatching { HttpClientProvider.json.decodeFromString<List<SlStopPointDto>>(body) }.getOrNull()
                        } ?: emptyList()
                    }

                    val sites = sitesDeferred.await()
                    val stopPoints = stopPointsDeferred.await()

                    val areaModeMap = HashMap<Int, TransitMode>(stopPoints.size)
                    for (sp in stopPoints) {
                        val area = sp.stopArea ?: continue
                        val mode = TransitMode.fromStopAreaType(area.type) ?: continue
                        areaModeMap[area.id] = mode
                    }

                    val areaToSite = HashMap<Int, TransitStopSummary>(sites.size)
                    val summaries = sites.mapNotNull { site ->
                        val lat = site.lat ?: return@mapNotNull null
                        val lon = site.lon ?: return@mapNotNull null
                        val modes = site.stopAreas
                            .mapNotNull { areaModeMap[it] }
                            .distinct()
                            .sortedBy { it.ordinal }
                            .ifEmpty { listOf(TransitMode.BUS) }
                        val summary = TransitStopSummary(
                            id = site.id,
                            name = site.name,
                            note = site.note,
                            coordinate = LatLng(lat, lon),
                            modes = modes
                        )
                        for (areaId in site.stopAreas) {
                            areaToSite[areaId] = summary
                        }
                        summary
                    }

                    if (summaries.isNotEmpty()) {
                        cachedSites = summaries
                        cachedStopAreaToSite = areaToSite
                    }
                    summaries
                }
            }
        }
    }

    suspend fun fetchDepartures(siteId: Int): List<TransitDeparture> = withContext(Dispatchers.Default) {
        val req = Request.Builder()
            .url("https://transport.integration.sl.se/v1/sites/$siteId/departures?forecast=1200")
            .get()
            .build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return@withContext emptyList()
        val dto = runCatching {
            HttpClientProvider.json.decodeFromString<SlDeparturesResponseDto>(body)
        }.getOrNull() ?: return@withContext emptyList()

        dto.departures.mapNotNull { dep ->
            if (dep.state.equals("CANCELLED", ignoreCase = true)) return@mapNotNull null
            val scheduledMs = parseStockholmLocalTime(dep.scheduled) ?: return@mapNotNull null
            val expectedMs = dep.expected?.let { parseStockholmLocalTime(it) } ?: scheduledMs
            val mode = TransitMode.fromApiMode(dep.line?.transportMode)
            val line = dep.line?.designation.orEmpty().ifBlank { "?" }
            TransitDeparture(
                id = "${dep.journey?.id ?: 0}-$line-$scheduledMs",
                mode = mode,
                line = line,
                destination = dep.destination,
                scheduledEpochMs = scheduledMs,
                expectedEpochMs = expectedMs,
                platform = dep.stopPoint?.designation
            )
        }.sortedBy { it.expectedEpochMs }
    }

    suspend fun fetchStopDetail(summary: TransitStopSummary): TransitStop {
        val departures = fetchDepartures(summary.id)
        return TransitStop(
            id = summary.id,
            name = summary.name,
            coordinate = summary.coordinate,
            modes = summary.modes,
            departures = departures
        )
    }

    suspend fun nearestStops(
        center: LatLng,
        wantedModes: Set<TransitMode> = TransitMode.defaultVisibleModes
    ): List<TransitStop> = withContext(Dispatchers.Default) {
        val allSites = loadSites()
        val candidates = allSites
            .filter { site -> site.modes.any { it in wantedModes } }
            .map { it to it.coordinate.distanceMetersTo(center) }
            .filter { it.second <= 3000.0 }
            .sortedBy { it.second }
            .take(16)
            .map { it.first }

        val remainingModes = wantedModes.toMutableSet()
        val result = mutableListOf<TransitStop>()

        for (batch in candidates.chunked(4)) {
            if (remainingModes.isEmpty()) break
            val loaded = coroutineScope {
                batch.map { site -> async { fetchStopDetail(site) } }.awaitAll()
            }
            for (stop in loaded) {
                val matched = stop.modes.filter { it in remainingModes }
                if (matched.isNotEmpty()) {
                    result += stop
                    remainingModes.removeAll(matched.toSet())
                }
            }
        }
        result
    }

    suspend fun stopsInBounds(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        modes: Set<TransitMode> = TransitMode.defaultVisibleModes
    ): List<TransitStopSummary> = withContext(Dispatchers.Default) {
        if ((north - south) > 0.04) return@withContext emptyList()
        loadSites()
            .filter { s ->
                s.coordinate.latitude in south..north &&
                    s.coordinate.longitude in west..east &&
                    s.modes.any { it in modes }
            }
            .take(150)
    }

    suspend fun fetchSafetyAlerts(force: Boolean = false): List<TransitSafetyAlert> = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        if (!force && now - lastDeviationsFetchMs < 60_000L && cachedDeviations.isNotEmpty()) {
            return@withContext cachedDeviations
        }
        loadSites()
        val req = Request.Builder()
            .url("https://deviations.integration.sl.se/v1/messages?future=false")
            .get()
            .build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return@withContext cachedDeviations
        val items = runCatching {
            HttpClientProvider.json.decodeFromString<List<SlDeviationDto>>(body)
        }.getOrNull() ?: return@withContext cachedDeviations

        val alerts = mutableListOf<TransitSafetyAlert>()
        for (item in items) {
            val variant = item.messageVariants.firstOrNull { it.language == "sv" }
                ?: item.messageVariants.firstOrNull()
                ?: continue
            val combined = "${variant.header} ${variant.details}"
            val severity = TransitSafetyAlert.severityForMessage(combined) ?: continue
            val reportedMs = runCatching { Instant.parse(item.created).toEpochMilli() }.getOrDefault(now)
            val modes = item.scope?.lines
                ?.map { TransitMode.fromApiMode(it.transportMode) }
                ?.distinct()
                .orEmpty()

            val stopAreas = item.scope?.stopAreas.orEmpty()
            val matchedStops = stopAreas.mapNotNull { cachedStopAreaToSite[it.id] }.distinctBy { it.id }

            for (stop in matchedStops) {
                alerts += TransitSafetyAlert(
                    caseId = item.caseId,
                    stopId = stop.id,
                    stopName = stop.name,
                    coordinate = stop.coordinate,
                    header = variant.header,
                    details = variant.details,
                    affectedLines = variant.scopeAlias,
                    modes = modes.ifEmpty { stop.modes },
                    severity = severity,
                    reportedAtMs = reportedMs
                )
            }
        }
        cachedDeviations = alerts
        lastDeviationsFetchMs = now
        alerts
    }

    suspend fun fetchTransitTrips(origin: LatLng, destination: LatLng): List<TransitTrip> = withContext(Dispatchers.Default) {
        val orig = String.format(Locale.US, "%.5f:%.5f:WGS84[dd.ddddd]", origin.longitude, origin.latitude)
        val dest = String.format(Locale.US, "%.5f:%.5f:WGS84[dd.ddddd]", destination.longitude, destination.latitude)
        val url = "https://journeyplanner.integration.sl.se/v2/trips" +
            "?type_origin=coord&name_origin=$orig" +
            "&type_destination=coord&name_destination=$dest" +
            "&calc_number_of_trips=3"

        val req = Request.Builder().url(url).get().build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return@withContext emptyList()
        val root = runCatching { HttpClientProvider.json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return@withContext emptyList()
        val journeys = root["journeys"]?.jsonArray ?: return@withContext emptyList()

        journeys.mapNotNull { jEl ->
            val rawLegs = jEl.jsonObject["legs"]?.jsonArray ?: return@mapNotNull null
            val parsedLegs = rawLegs.mapIndexedNotNull { idx, legEl -> parseJourneyLeg(idx, legEl.jsonObject) }
            val merged = mergeConsecutiveWalkLegs(parsedLegs)
            val trip = TransitTrip(merged)
            if (trip.rides.isEmpty()) null else trip
        }
    }

    private fun parseJourneyLeg(index: Int, obj: JsonObject): TripLeg? {
        val originObj = obj["origin"]?.jsonObject ?: return null
        val destObj = obj["destination"]?.jsonObject ?: return null
        val from = parseTripStop(originObj) ?: return null
        val to = parseTripStop(destObj) ?: return null

        val transport = obj["transportation"]?.jsonObject
        val productClass = transport?.get("product")?.jsonObject?.get("class")?.jsonPrimitive?.intOrNull ?: 100
        val mode: TransitMode? = when (productClass) {
            99, 100 -> null
            0, 1 -> TransitMode.TRAIN
            2 -> TransitMode.METRO
            4 -> TransitMode.TRAM
            5, 6, 7 -> TransitMode.BUS
            9, 10 -> TransitMode.SHIP
            else -> TransitMode.BUS
        }
        val line = transport?.get("disassembledName")?.jsonPrimitive?.content
            ?: transport?.get("number")?.jsonPrimitive?.content
        val direction = transport?.get("destination")?.jsonObject?.get("name")?.jsonPrimitive?.content

        val coords = obj["coords"]?.jsonArray?.mapNotNull { pt ->
            val arr = pt as? JsonArray ?: return@mapNotNull null
            val lat = arr.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = arr.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            LatLng(lat, lon)
        }.orEmpty().ifEmpty { listOf(from.coordinate, to.coordinate) }

        val intermediates = obj["stopSequence"]?.jsonArray?.mapNotNull { stopEl ->
            parseTripStop(stopEl.jsonObject)
        }.orEmpty()

        return TripLeg(
            id = index,
            mode = mode,
            line = line,
            direction = direction,
            from = from,
            to = to,
            intermediateStops = intermediates,
            coordinates = coords,
            isTransfer = productClass == 99
        )
    }

    private fun parseTripStop(obj: JsonObject): TripStop? {
        val coordArr = obj["coord"]?.jsonArray ?: return null
        val lat = coordArr.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return null
        val lon = coordArr.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return null
        val name = obj["disassembledName"]?.jsonPrimitive?.content
            ?: obj["name"]?.jsonPrimitive?.content
            ?: "Stop"
        val planned = (obj["departureTimePlanned"] ?: obj["arrivalTimePlanned"])?.jsonPrimitive?.content
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        val estimated = (obj["departureTimeEstimated"] ?: obj["arrivalTimeEstimated"])?.jsonPrimitive?.content
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

        return TripStop(
            name = name,
            coordinate = LatLng(lat, lon),
            plannedTimeMs = planned,
            estimatedTimeMs = estimated
        )
    }

    private fun mergeConsecutiveWalkLegs(legs: List<TripLeg>): List<TripLeg> {
        val out = mutableListOf<TripLeg>()
        for (leg in legs) {
            val prev = out.lastOrNull()
            if (prev != null && prev.mode == null && leg.mode == null) {
                out[out.lastIndex] = prev.copy(
                    to = leg.to,
                    coordinates = prev.coordinates + leg.coordinates
                )
            } else {
                out += leg
            }
        }
        return out
    }

    private fun parseStockholmLocalTime(raw: String): Long? = runCatching {
        LocalDateTime.parse(raw.take(19), localTimeFmt)
            .atZone(stockholmZone)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()
}
