package app.havn.incidentreporter.data.remote

import app.havn.incidentreporter.data.local.IncidentDao
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.Request
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import kotlin.math.abs

@Serializable
internal data class PoliceEventDto(
    val id: Int,
    val datetime: String,
    val name: String = "",
    val summary: String = "",
    val url: String = "",
    val type: String = "",
    val location: PoliceLocationDto? = null
)

@Serializable
internal data class PoliceLocationDto(
    val name: String = "",
    val gps: String = ""
)

class PoliceApiService(private val incidentDao: IncidentDao) {

    @Volatile
    private var lastSyncMs: Long = 0L

    private val dateFormatter: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("yyyy-MM-dd ")
        .optionalStart().appendPattern("HH:mm:ss").optionalEnd()
        .optionalStart().appendPattern("H:mm:ss").optionalEnd()
        .appendLiteral(' ')
        .appendOffset("+HH:MM", "Z")
        .toFormatter(Locale.ROOT)

    suspend fun syncWithDatabase(
        referenceLocation: LatLng = LatLng.STOCKHOLM_CENTER,
        force: Boolean = false
    ): Int = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSyncMs < 15_000L) return@withContext 0
        lastSyncMs = now

        val effectiveCenter = if (
            referenceLocation.latitude in 55.0..70.0 &&
            referenceLocation.longitude in 10.0..25.0
        ) referenceLocation else LatLng.STOCKHOLM_CENTER

        val request = Request.Builder()
            .url("https://polisen.se/api/events")
            .header("User-Agent", "Havn-Android/1.0")
            .get()
            .build()

        val body = HttpClientProvider.executeString(request).getOrNull() ?: return@withContext 0
        val events = runCatching {
            HttpClientProvider.json.decodeFromString<List<PoliceEventDto>>(body)
        }.getOrNull() ?: return@withContext 0

        // Load existing incidents once (1 DB query instead of N queries inside the loop)
        val existingByExternalId = withContext(Dispatchers.IO) {
            incidentDao.getAll()
        }.mapNotNull { inc -> inc.externalId?.let { it to inc } }.toMap()

        val cutoffMs = now - 48L * 3_600_000L
        val toUpsert = mutableListOf<Incident>()

        for (event in events) {
            if (isAdministrativeNotice(event)) continue
            val timestampMs = parseDateTimeMs(event.datetime) ?: continue
            if (timestampMs < cutoffMs) continue

            val category = classifyCategory(event) ?: continue
            val severity = classifySeverity(event, category)
            val (coord, displayLocation) = resolveLocation(event)
            if (coord.distanceMetersTo(effectiveCenter) > 50_000.0) continue

            val externalId = "polisen-${event.id}"
            val existing = existingByExternalId[externalId]
            val detailText = buildString {
                append(event.summary.trim())
                append("\n\nKälla: Polisen.se (${event.location?.name.orEmpty()})")
                if (event.url.isNotBlank()) {
                    append("\nLäs mer: https://polisen.se${event.url}")
                }
            }

            toUpsert += Incident(
                id = existing?.id ?: externalId,
                externalId = externalId,
                isPoliceReport = true,
                title = "${event.type} ($displayLocation)",
                details = detailText,
                latitude = coord.latitude,
                longitude = coord.longitude,
                categoryRaw = category.rawValue,
                severityRaw = severity.rawValue,
                timestampEpochMs = timestampMs,
                reportedBy = "Polisen",
                stillThereCount = existing?.stillThereCount ?: 0,
                safeNowCount = existing?.safeNowCount ?: 0
            )
        }

        if (toUpsert.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                incidentDao.upsertAll(toUpsert)
            }
        }
        toUpsert.size
    }

    private fun isAdministrativeNotice(event: PoliceEventDto): Boolean {
        val type = event.type.lowercase(Locale("sv", "SE"))
        val summary = event.summary.lowercase(Locale("sv", "SE"))
        return type.contains("sammanfattning") ||
            type == "information" ||
            summary.contains("presstalesperson") ||
            summary.contains("regionalt mediecenter") ||
            summary.contains("inga händelser att rapportera")
    }

    private fun parseDateTimeMs(raw: String): Long? = runCatching {
        OffsetDateTime.parse(raw.trim(), dateFormatter).toInstant().toEpochMilli()
    }.getOrNull()

    internal fun classifyCategory(event: PoliceEventDto): IncidentCategory? {
        val text = "${event.type} ${event.name} ${event.summary}".lowercase(Locale("sv", "SE"))
        return when {
            listOf("tunnelbana", "pendeltåg", "spårvagn", "buss", "station", "sl ").any { text.contains(it) } ->
                IncidentCategory.TRANSIT_HAZARD
            listOf("förfölj", "stalk", "olaga förföljelse").any { text.contains(it) } ->
                IncidentCategory.STALKING
            listOf("misshandel", "rån", "kniv", "skottlossning", "skjutning", "slagsmål", "våld", "mord", "dråp", "grova brott", "sprängning", "detonation").any { text.contains(it) } ->
                IncidentCategory.ASSAULT
            listOf("ofredande", "sexuellt", "trakasseri", "hot", "olaga hot", "våldtäkt").any { text.contains(it) } ->
                IncidentCategory.HARASSMENT
            listOf("bråk", "ordningslagen", "fylleri", "narkotika", "stöld", "inbrott", "skadegörelse", "vapen", "brand", "kontroll person").any { text.contains(it) } ->
                IncidentCategory.SUSPICIOUS_PRESENCE
            else -> null
        }
    }

    internal fun classifySeverity(event: PoliceEventDto, category: IncidentCategory): IncidentSeverity {
        val text = "${event.type} ${event.summary}".lowercase(Locale("sv", "SE"))
        return when {
            listOf("skottlossning", "skjutning", "kniv", "rån", "mord", "sprängning", "våldtäkt", "grov misshandel", "vapen").any { text.contains(it) } ->
                IncidentSeverity.HIGH
            category == IncidentCategory.ASSAULT || category == IncidentCategory.STALKING ->
                IncidentSeverity.HIGH
            listOf("misshandel", "bråk", "hot", "ofredande", "brand", "inbrott").any { text.contains(it) } ->
                IncidentSeverity.MEDIUM
            else -> IncidentSeverity.LOW
        }
    }

    private fun resolveLocation(event: PoliceEventDto): Pair<LatLng, String> {
        val combined = "${event.name} ${event.summary} ${event.location?.name.orEmpty()}".lowercase(Locale("sv", "SE"))

        val matchedDistrict = stockholmDistricts.entries.firstOrNull { (k, _) -> combined.contains(k) }
        val baseCoord: LatLng
        val displayName: String

        if (matchedDistrict != null) {
            baseCoord = matchedDistrict.value.first
            displayName = matchedDistrict.value.second
        } else {
            val locName = event.location?.name?.lowercase(Locale("sv", "SE")).orEmpty()
            val matchedMuni = swedishMunicipalities[locName]
            if (matchedMuni != null) {
                baseCoord = matchedMuni
                displayName = event.location?.name?.ifBlank { "Stockholm" } ?: "Stockholm"
            } else {
                val parsedGps = event.location?.gps?.split(",")?.takeIf { it.size == 2 }?.let { parts ->
                    val lat = parts[0].trim().toDoubleOrNull()
                    val lon = parts[1].trim().toDoubleOrNull()
                    if (lat != null && lon != null) LatLng(lat, lon) else null
                }
                baseCoord = parsedGps ?: LatLng.STOCKHOLM_CENTER
                displayName = event.location?.name?.ifBlank { "Stockholm" } ?: "Stockholm"
            }
        }

        // Deterministic jitter to avoid overlapping pins at district centroids
        val jitterLat = ((abs(event.id * 17) % 21) - 10) * 0.00018
        val jitterLon = ((abs(event.id * 31) % 21) - 10) * 0.00032
        return LatLng(baseCoord.latitude + jitterLat, baseCoord.longitude + jitterLon) to displayName
    }

    companion object {
        private val stockholmDistricts: Map<String, Pair<LatLng, String>> = mapOf(
            "t-centralen" to (LatLng(59.3310, 18.0604) to "T-Centralen"),
            "sergels torg" to (LatLng(59.3324, 18.0649) to "Sergels torg"),
            "stureplan" to (LatLng(59.3362, 18.0731) to "Stureplan"),
            "gamla stan" to (LatLng(59.3251, 18.0711) to "Gamla Stan"),
            "medborgarplatsen" to (LatLng(59.3144, 18.0721) to "Medborgarplatsen"),
            "slussen" to (LatLng(59.3195, 18.0722) to "Slussen"),
            "södermalm" to (LatLng(59.3150, 18.0686) to "Södermalm"),
            "odenplan" to (LatLng(59.3428, 18.0497) to "Odenplan"),
            "vasastan" to (LatLng(59.3435, 18.0510) to "Vasastan"),
            "östermalm" to (LatLng(59.3380, 18.0840) to "Östermalm"),
            "kungsholmen" to (LatLng(59.3315, 18.0340) to "Kungsholmen"),
            "fridhemsplan" to (LatLng(59.3322, 18.0294) to "Fridhemsplan"),
            "hornstull" to (LatLng(59.3156, 18.0342) to "Hornstull"),
            "skanstull" to (LatLng(59.3079, 18.0762) to "Skanstull"),
            "hötorget" to (LatLng(59.3353, 18.0631) to "Hötorget"),
            "norrmalm" to (LatLng(59.3346, 18.0632) to "Norrmalm"),
            "liljeholmen" to (LatLng(59.3106, 18.0226) to "Liljeholmen"),
            "gullmarsplan" to (LatLng(59.2989, 18.0807) to "Gullmarsplan"),
            "globen" to (LatLng(59.2936, 18.0835) to "Globen"),
            "hammarby sjöstad" to (LatLng(59.3036, 18.1015) to "Hammarby Sjöstad"),
            "kista" to (LatLng(59.4032, 17.9445) to "Kista"),
            "rinkeby" to (LatLng(59.3881, 17.9286) to "Rinkeby"),
            "tensta" to (LatLng(59.3942, 17.9015) to "Tensta"),
            "husby" to (LatLng(59.4092, 17.9272) to "Husby"),
            "bromma" to (LatLng(59.3398, 17.9397) to "Bromma"),
            "vällingby" to (LatLng(59.3632, 17.8722) to "Vällingby"),
            "hässelby" to (LatLng(59.3680, 17.8340) to "Hässelby"),
            "farsta" to (LatLng(59.2435, 18.0933) to "Farsta"),
            "skärholmen" to (LatLng(59.2772, 17.9069) to "Skärholmen"),
            "bredäng" to (LatLng(59.2947, 17.9339) to "Bredäng"),
            "älvsjö" to (LatLng(59.2785, 18.0108) to "Älvsjö"),
            "bandhagen" to (LatLng(59.2704, 18.0494) to "Bandhagen"),
            "högdalen" to (LatLng(59.2633, 18.0427) to "Högdalen"),
            "rågsved" to (LatLng(59.2564, 18.0281) to "Rågsved"),
            "bagarmossen" to (LatLng(59.2762, 18.1314) to "Bagarmossen"),
            "skarpnäck" to (LatLng(59.2667, 18.1333) to "Skarpnäck"),
            "årsta" to (LatLng(59.2974, 18.0497) to "Årsta"),
            "enskede" to (LatLng(59.2833, 18.0833) to "Enskede"),
            "solna" to (LatLng(59.3600, 18.0009) to "Solna"),
            "sundbyberg" to (LatLng(59.3613, 17.9711) to "Sundbyberg"),
            "nacka" to (LatLng(59.3105, 18.1636) to "Nacka"),
            "huddinge" to (LatLng(59.2367, 17.9819) to "Huddinge"),
            "flemingsberg" to (LatLng(59.2186, 17.9467) to "Flemingsberg")
        )

        private val swedishMunicipalities: Map<String, LatLng> = mapOf(
            "stockholm" to LatLng(59.3293, 18.0686),
            "solna" to LatLng(59.3600, 18.0009),
            "sundbyberg" to LatLng(59.3613, 17.9711),
            "nacka" to LatLng(59.3105, 18.1636),
            "huddinge" to LatLng(59.2367, 17.9819),
            "botkyrka" to LatLng(59.2055, 17.8358),
            "haninge" to LatLng(59.1674, 18.1419),
            "tyresö" to LatLng(59.2435, 18.2292),
            "täby" to LatLng(59.4439, 18.0687),
            "danderyd" to LatLng(59.4058, 18.0258),
            "lidingö" to LatLng(59.3667, 18.1333),
            "sollentuna" to LatLng(59.4280, 17.9509),
            "järfälla" to LatLng(59.4264, 17.8350),
            "upplands väsby" to LatLng(59.5184, 17.9113),
            "sigtuna" to LatLng(59.6173, 17.7234),
            "södertälje" to LatLng(59.1955, 17.6252),
            "uppsala" to LatLng(59.8586, 17.6389),
            "göteborg" to LatLng(57.7089, 11.9746),
            "malmö" to LatLng(55.6050, 13.0038)
        )
    }
}
