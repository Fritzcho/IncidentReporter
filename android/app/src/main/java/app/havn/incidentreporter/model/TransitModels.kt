package app.havn.incidentreporter.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class TransitMode(
    val apiCode: String,
    val displayName: String,
    val icon: ImageVector,
    val tintColor: Color
) {
    METRO("METRO", "Subway", Icons.Rounded.DirectionsSubway, Color(0xFF2563EB)),
    TRAIN("TRAIN", "Commuter train", Icons.Rounded.Train, Color(0xFFDB2777)),
    TRAM("TRAM", "Tram & light rail", Icons.Rounded.Tram, Color(0xFFEA580C)),
    BUS("BUS", "Bus", Icons.Rounded.DirectionsBus, Color(0xFFDC2626)),
    SHIP("SHIP", "Boat", Icons.Rounded.DirectionsBoat, Color(0xFF0D9488));

    companion object {
        val defaultVisibleModes: Set<TransitMode> = setOf(METRO, TRAIN)

        fun fromStopAreaType(type: String?): TransitMode? = when (type?.uppercase(Locale.ROOT)) {
            "METROSTN" -> METRO
            "RAILWSTN" -> TRAIN
            "TRAMSTN" -> TRAM
            "BUSTERM" -> BUS
            "SHIPBER", "FERRYBER" -> SHIP
            else -> null
        }

        fun fromApiMode(mode: String?): TransitMode = when (mode?.uppercase(Locale.ROOT)) {
            "METRO" -> METRO
            "TRAIN" -> TRAIN
            "TRAM" -> TRAM
            "SHIP", "FERRY" -> SHIP
            else -> BUS
        }
    }
}

data class TransitDeparture(
    val id: String,
    val mode: TransitMode,
    val line: String,
    val destination: String,
    val scheduledEpochMs: Long,
    val expectedEpochMs: Long,
    val platform: String? = null
) {
    val delayMinutes: Int
        get() = ((expectedEpochMs - scheduledEpochMs) / 60_000L).toInt()

    fun countdownText(nowMs: Long = System.currentTimeMillis()): String {
        val mins = ((expectedEpochMs - nowMs) / 60_000L).toInt()
        return when {
            mins <= 0 -> "Now"
            mins < 60 -> "$mins min"
            else -> {
                val fmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Stockholm"))
                fmt.format(Instant.ofEpochMilli(expectedEpochMs))
            }
        }
    }
}

sealed class TransitServiceStatus {
    data class Running(val next: TransitDeparture, val lastDeparture: TransitDeparture? = null) : TransitServiceStatus()
    data class Closed(val next: TransitDeparture) : TransitServiceStatus()
    data object NoService : TransitServiceStatus()

    companion object {
        private const val SERVICE_BREAK_MS = 3_600_000L

        fun evaluate(departures: List<TransitDeparture>, nowMs: Long = System.currentTimeMillis()): TransitServiceStatus {
            val upcoming = departures
                .filter { it.expectedEpochMs >= nowMs - 30_000L }
                .sortedBy { it.expectedEpochMs }
            val first = upcoming.firstOrNull() ?: return NoService
            if (first.expectedEpochMs - nowMs > SERVICE_BREAK_MS) {
                return Closed(first)
            }
            var lastBeforeBreak: TransitDeparture? = null
            for (i in 0 until upcoming.lastIndex) {
                if (upcoming[i + 1].expectedEpochMs - upcoming[i].expectedEpochMs > SERVICE_BREAK_MS) {
                    lastBeforeBreak = upcoming[i]
                    break
                }
            }
            return Running(first, lastBeforeBreak)
        }
    }
}

data class TransitStopSummary(
    val id: Int,
    val name: String,
    val note: String? = null,
    val coordinate: LatLng,
    val modes: List<TransitMode>
)

data class TransitStop(
    val id: Int,
    val name: String,
    val coordinate: LatLng,
    val modes: List<TransitMode>,
    val departures: List<TransitDeparture>,
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    fun status(nowMs: Long = System.currentTimeMillis()): TransitServiceStatus =
        TransitServiceStatus.evaluate(departures, nowMs)
}

data class TransitSafetyAlert(
    val caseId: Int,
    val stopId: Int,
    val stopName: String,
    val coordinate: LatLng,
    val header: String,
    val details: String,
    val affectedLines: String? = null,
    val modes: List<TransitMode>,
    val severity: IncidentSeverity,
    val reportedAtMs: Long
) {
    val id: String get() = "$caseId-$stopId"
    val ignoreKey: String get() = "sl-$caseId"

    companion object {
        private val highKeywords = listOf(
            "polis", "skottlossning", "skjutning", "bomb", "misstankt foremal",
            "vapen", "knivhot", "hot mot", "utrymning", "utrymd", "brand i", "rokutveckling"
        )
        private val mediumKeywords = listOf(
            "obehorig", "person i spar", "personer i spar", "sparspring", "sabotage",
            "brak", "slagsmal", "ordningsstorning", "ordningsvakt", "storande",
            "valdsam", "raddningstjanst"
        )
        private val lowKeywords = listOf(
            "skadegorelse", "klotter", "stenkastning", "nedskrapning"
        )

        private fun normalizeSwedish(text: String): String {
            val decomposed = Normalizer.normalize(text.lowercase(Locale("sv", "SE")), Normalizer.Form.NFD)
            return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        }

        fun severityForMessage(message: String): IncidentSeverity? {
            val norm = normalizeSwedish(message)
            return when {
                highKeywords.any { norm.contains(it) } -> IncidentSeverity.HIGH
                mediumKeywords.any { norm.contains(it) } -> IncidentSeverity.MEDIUM
                lowKeywords.any { norm.contains(it) } -> IncidentSeverity.LOW
                else -> null
            }
        }
    }
}

data class TripStop(
    val name: String,
    val coordinate: LatLng,
    val platform: String? = null,
    val plannedTimeMs: Long? = null,
    val estimatedTimeMs: Long? = null
) {
    val effectiveTimeMs: Long? get() = estimatedTimeMs ?: plannedTimeMs
    val delayMinutes: Int
        get() = if (plannedTimeMs != null && estimatedTimeMs != null) {
            ((estimatedTimeMs - plannedTimeMs) / 60_000L).toInt()
        } else 0
}

data class TripLeg(
    val id: Int,
    val mode: TransitMode?, // null = walk leg
    val line: String? = null,
    val direction: String? = null,
    val from: TripStop,
    val to: TripStop,
    val intermediateStops: List<TripStop> = emptyList(),
    val coordinates: List<LatLng> = emptyList(),
    val isTransfer: Boolean = false
)

data class TransitTrip(
    val legs: List<TripLeg>
) {
    val rides: List<TripLeg> get() = legs.filter { it.mode != null }
    val id: String
        get() = rides.joinToString("|") { "${it.line ?: "?"}@${it.from.plannedTimeMs ?: 0L}" }
            .ifEmpty { "trip-${legs.hashCode()}" }
    val departureMs: Long get() = legs.firstOrNull()?.from?.effectiveTimeMs ?: System.currentTimeMillis()
    val arrivalMs: Long get() = legs.lastOrNull()?.to?.effectiveTimeMs ?: departureMs
    val changes: Int get() = (rides.size - 1).coerceAtLeast(0)
    val durationSeconds: Double get() = ((arrivalMs - departureMs) / 1000.0).coerceAtLeast(60.0)
}
