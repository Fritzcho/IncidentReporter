package app.havn.incidentreporter.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class SavedPlace(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
) {
    val coordinate: LatLng get() = LatLng(latitude, longitude)
}

@Serializable
data class TemporaryHome(
    val place: SavedPlace,
    val untilEpochMs: Long
) {
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean = untilEpochMs > nowMs
}

@Serializable
data class TrustedContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String
)

@Serializable
data class MyPlacesData(
    val home: SavedPlace? = null,
    val temporaryHome: TemporaryHome? = null,
    val places: List<SavedPlace> = emptyList(),
    val contacts: List<TrustedContact> = emptyList()
) {
    fun effectiveHome(nowMs: Long = System.currentTimeMillis()): SavedPlace? =
        temporaryHome?.takeIf { it.isActive(nowMs) }?.place ?: home
}

enum class RouteCaution(val rawValue: String, val displayName: String, val penaltyWeight: Double) {
    FASTEST("fastest", "Fastest", 0.5),
    BALANCED("balanced", "Balanced", 1.0),
    CAREFUL("careful", "Extra Careful", 2.5);

    companion object {
        fun fromRaw(raw: String): RouteCaution = entries.firstOrNull { it.rawValue == raw } ?: BALANCED
    }
}

enum class PreferredTravelMode(val rawValue: String, val displayName: String) {
    AUTOMATIC("automatic", "Fastest option"),
    WALK("walk", "Walk"),
    TRANSIT("transit", "Public transport");

    companion object {
        fun fromRaw(raw: String): PreferredTravelMode = entries.firstOrNull { it.rawValue == raw } ?: AUTOMATIC
    }
}

enum class ShakeTriggerAction(val rawValue: String, val displayName: String) {
    DISABLED("Disabled", "Disabled"),
    FAKE_CALL("Discreet Fake Call", "Discreet Fake Call"),
    REPORT_DANGER("Report Danger", "Report Danger"),
    START_SAFETY_TIMER("Start Safety Timer", "Start 20 min Safety Timer");

    companion object {
        fun fromRaw(raw: String): ShakeTriggerAction = entries.firstOrNull { it.rawValue == raw } ?: FAKE_CALL
    }
}

sealed class TaxiAction {
    data class Phone(val display: String, val e164: String) : TaxiAction()
    data class App(val deepLink: String, val playStoreFallback: String) : TaxiAction()
}

data class TaxiProvider(
    val id: String,
    val name: String,
    val subtitle: String,
    val action: TaxiAction,
    val accentColor: Color
) {
    companion object {
        val stockholm: List<TaxiProvider> = listOf(
            TaxiProvider(
                id = "taxi-stockholm",
                name = "Taxi Stockholm",
                subtitle = "08-15 00 00",
                action = TaxiAction.Phone("08-15 00 00", "+468150000"),
                accentColor = Color(0xFFCA8A04)
            ),
            TaxiProvider(
                id = "sverigetaxi",
                name = "Sverigetaxi",
                subtitle = "020-20 20 20",
                action = TaxiAction.Phone("020-20 20 20", "+4620202020"),
                accentColor = Color(0xFF2563EB)
            ),
            TaxiProvider(
                id = "taxi-kurir",
                name = "Taxi Kurir",
                subtitle = "0771-86 00 00",
                action = TaxiAction.Phone("0771-86 00 00", "+46771860000"),
                accentColor = Color(0xFFEA580C)
            ),
            TaxiProvider(
                id = "uber",
                name = "Uber",
                subtitle = "Open Uber app",
                action = TaxiAction.App(
                    deepLink = "uber://?action=setPickup&pickup=my_location",
                    playStoreFallback = "https://m.uber.com/ul/?action=setPickup&pickup=my_location"
                ),
                accentColor = Color(0xFF18181B)
            ),
            TaxiProvider(
                id = "bolt",
                name = "Bolt",
                subtitle = "Open Bolt app",
                action = TaxiAction.App(
                    deepLink = "bolt://",
                    playStoreFallback = "https://play.google.com/store/apps/details?id=ee.mtakso.client"
                ),
                accentColor = Color(0xFF16A34A)
            )
        )
    }
}

enum class SubscriptionTier(val rawValue: String, val displayName: String) {
    FREE("free", "Free"),
    PRO("pro", "Havn Plus"),
    B2B_ORG("b2b_org", "Partner License");

    val isPremium: Boolean get() = this == PRO || this == B2B_ORG

    companion object {
        fun fromRaw(raw: String?): SubscriptionTier = entries.firstOrNull { it.rawValue == raw } ?: FREE
    }
}

enum class PremiumFeature(val title: String, val subtitle: String) {
    LIVE_WALK_SHARING("Live Walk Sharing", "Broadcast real-time GPS to trusted guardians"),
    CLOUD_VOICE_BACKUP("Cloud Voice Memo Backup", "Securely upload audio evidence with reports"),
    UNLIMITED_FAKE_CALLS("Unlimited Fake Calls", "Customizable discreet exit calls anytime"),
    CROSS_DEVICE_SYNC("Cross-Device Sync", "Sync places, contacts, and reports across devices")
}

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String? = null,
    val isAnonymous: Boolean = true
) {
    fun needsRefresh(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean =
        (expiresAtEpochSec - nowEpochSec) < 60L
}

@Serializable
data class UserProfile(
    val id: String,
    val email: String? = null,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("subscription_tier") val subscriptionTierRaw: String = "free",
    @SerialName("subscription_expires_at") val subscriptionExpiresAt: String? = null,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("organization_name") val organizationName: String? = null,
    @SerialName("is_verified_reporter") val isVerifiedReporter: Boolean = false
) {
    val tier: SubscriptionTier get() = SubscriptionTier.fromRaw(subscriptionTierRaw)
}

@Serializable
data class OrganizationRedemptionResult(
    @SerialName("organization_id") val organizationId: String,
    @SerialName("organization_name") val organizationName: String,
    @SerialName("organization_type") val organizationType: String
)

@Serializable
data class ActiveWalkRecord(
    val id: String? = null,
    @SerialName("share_code") val shareCode: String,
    @SerialName("user_display_name") val userDisplayName: String = "Walker",
    @SerialName("destination_note") val destinationNote: String? = null,
    @SerialName("target_end_time") val targetEndTime: String? = null,
    @SerialName("current_latitude") val currentLatitude: Double? = null,
    @SerialName("current_longitude") val currentLongitude: Double? = null,
    val status: String = "active",
    @SerialName("updated_at") val updatedAt: String? = null
)
