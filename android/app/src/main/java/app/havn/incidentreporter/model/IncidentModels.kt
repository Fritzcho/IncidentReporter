package app.havn.incidentreporter.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.havn.incidentreporter.R
import java.util.UUID

enum class IncidentCategory(
    val rawValue: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val tintColor: Color
) {
    STALKING(
        rawValue = "Being Followed / Stalked",
        labelRes = R.string.cat_stalking,
        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
        tintColor = Color(0xFF9333EA)
    ),
    ASSAULT(
        rawValue = "Physical Assault / Fight",
        labelRes = R.string.cat_assault,
        icon = Icons.Rounded.FrontHand,
        tintColor = Color(0xFFDC2626)
    ),
    HARASSMENT(
        rawValue = "Harassment / Catcalling",
        labelRes = R.string.cat_harassment,
        icon = Icons.Rounded.Campaign,
        tintColor = Color(0xFFEA580C)
    ),
    TRANSIT_HAZARD(
        rawValue = "Subway & Transit Danger",
        labelRes = R.string.cat_transit_hazard,
        icon = Icons.Rounded.Tram,
        tintColor = Color(0xFFB45309)
    ),
    POOR_LIGHTING(
        rawValue = "Dark / Broken Lighting",
        labelRes = R.string.cat_poor_lighting,
        icon = Icons.Rounded.Lightbulb,
        tintColor = Color(0xFF595973)
    ),
    DRINK_SPIKING(
        rawValue = "Drink Spiking / Bar Alert",
        labelRes = R.string.cat_drink_spiking,
        icon = Icons.Rounded.LocalBar,
        tintColor = Color(0xFFDB2777)
    ),
    SUSPICIOUS_PRESENCE(
        rawValue = "Suspicious Loitering / Group",
        labelRes = R.string.cat_suspicious_presence,
        icon = Icons.Rounded.Groups,
        tintColor = Color(0xFF92400E)
    ),
    OTHER(
        rawValue = "Other Safety Concern",
        labelRes = R.string.cat_other,
        icon = Icons.Rounded.Shield,
        tintColor = Color(0xFF64748B)
    );

    companion object {
        fun fromRaw(raw: String): IncidentCategory =
            entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OTHER
    }
}

enum class IncidentSeverity(
    val rawValue: String,
    @StringRes val labelRes: Int
) {
    LOW("Caution", R.string.severity_low),
    MEDIUM("Elevated Risk", R.string.severity_medium),
    HIGH("High Danger", R.string.severity_high);

    companion object {
        fun fromRaw(raw: String): IncidentSeverity =
            entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: MEDIUM
    }
}

enum class IncidentTimeFilter(
    val rawValue: String,
    val hours: Int,
    @StringRes val labelRes: Int
) {
    FOUR_HOURS("4h", 4, R.string.time_4h),
    TWELVE_HOURS("12h", 12, R.string.time_12h),
    TWENTY_FOUR_HOURS("24h", 24, R.string.time_24h),
    WEEK("Week", 168, R.string.time_week);

    companion object {
        fun fromRaw(raw: String): IncidentTimeFilter =
            entries.firstOrNull { it.rawValue == raw } ?: TWELVE_HOURS
    }
}

enum class IncidentDecayStatus(val pinAlpha: Float) {
    RECENT(1.0f),
    ACTIVE(0.9f),
    AGING(0.65f),
    EXPIRED(0.4f)
}

@Entity(
    tableName = "incidents",
    indices = [
        Index(value = ["externalId"]),
        Index(value = ["timestampEpochMs"])
    ]
)
data class Incident(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val externalId: String? = null,
    val isPoliceReport: Boolean = false,
    val title: String,
    val details: String = "",
    val latitude: Double,
    val longitude: Double,
    val categoryRaw: String = IncidentCategory.HARASSMENT.rawValue,
    val severityRaw: String = IncidentSeverity.MEDIUM.rawValue,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val reportedBy: String = "Anonymous",
    val audioFileName: String? = null,
    val audioDurationSeconds: Double? = null,
    val stillThereCount: Int = 0,
    val safeNowCount: Int = 0
) {
    val category: IncidentCategory get() = IncidentCategory.fromRaw(categoryRaw)
    val severity: IncidentSeverity get() = IncidentSeverity.fromRaw(severityRaw)
    val coordinate: LatLng get() = LatLng(latitude, longitude)
    val hasVoiceMemo: Boolean get() = !audioFileName.isNullOrBlank()
    val ignoreKey: String get() = if (isPoliceReport && !externalId.isNullOrBlank()) externalId else id

    fun hoursAgo(nowMs: Long = System.currentTimeMillis()): Double =
        ((nowMs - timestampEpochMs).coerceAtLeast(0L)) / 3_600_000.0

    fun decayStatus(nowMs: Long = System.currentTimeMillis()): IncidentDecayStatus {
        val h = hoursAgo(nowMs)
        return when {
            h < 4.0 -> IncidentDecayStatus.RECENT
            h < 12.0 -> IncidentDecayStatus.ACTIVE
            h < 24.0 -> IncidentDecayStatus.AGING
            else -> IncidentDecayStatus.EXPIRED
        }
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = hoursAgo(nowMs) > 24.0
}
