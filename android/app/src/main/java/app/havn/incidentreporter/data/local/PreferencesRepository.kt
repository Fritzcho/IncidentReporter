package app.havn.incidentreporter.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import app.havn.incidentreporter.model.AuthSession
import app.havn.incidentreporter.model.IncidentTimeFilter
import app.havn.incidentreporter.model.MyPlacesData
import app.havn.incidentreporter.model.PreferredTravelMode
import app.havn.incidentreporter.model.RouteCaution
import app.havn.incidentreporter.model.ShakeTriggerAction
import app.havn.incidentreporter.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.havnDataStore: DataStore<Preferences> by preferencesDataStore(name = "havn_prefs")

data class AppSettings(
    val appLanguage: String = "en",
    val dynamicColor: Boolean = false,
    val isSatelliteStyle: Boolean = false,
    val showPoliceReports: Boolean = true,
    val showSafeHavens: Boolean = true,
    val showTransitStops: Boolean = true,
    val timeFilter: IncidentTimeFilter = IncidentTimeFilter.TWELVE_HOURS,
    val shakeAction: ShakeTriggerAction = ShakeTriggerAction.FAKE_CALL,
    val proximityAlertsEnabled: Boolean = true,
    val proximityDistanceMeters: Double = 500.0,
    val routeCaution: RouteCaution = RouteCaution.BALANCED,
    val preferredTravelMode: PreferredTravelMode = PreferredTravelMode.AUTOMATIC,
    val routeAlertsEnabled: Boolean = true,
    val fakeCallerName: String = "Emma",
    val walkDisplayName: String = "",
    val walkLiveSharingEnabled: Boolean = true,
    val ignoredIncidentKeys: Set<String> = emptySet(),
    val myPlaces: MyPlacesData = MyPlacesData()
)

data class PersistedTimerState(
    val endTimeMs: Long,
    val totalDurationSec: Int,
    val destination: String,
    val shareCode: String?,
    val isSharingLive: Boolean,
    val userDisplayName: String
)

class PreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val securePrefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "havn_secure_auth",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("havn_secure_auth_fallback", Context.MODE_PRIVATE)
        }
    }

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("appLanguage")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("hasCompletedOnboarding")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamicColor")
        val IS_SATELLITE = booleanPreferencesKey("isSatelliteStyle")
        val SHOW_POLICE = booleanPreferencesKey("showPoliceReports")
        val SHOW_SAFE_HAVENS = booleanPreferencesKey("showSafeHavens")
        val SHOW_TRANSIT = booleanPreferencesKey("showTransitStops")
        val TIME_FILTER = stringPreferencesKey("incidentTimeFilter")
        val SHAKE_ACTION = stringPreferencesKey("shakeTriggerAction")
        val PROXIMITY_ENABLED = booleanPreferencesKey("proximityAlertsEnabled")
        val PROXIMITY_DISTANCE = doublePreferencesKey("proximityAlertDistance")
        val ROUTE_CAUTION = stringPreferencesKey("routeCaution")
        val PREFERRED_TRAVEL_MODE = stringPreferencesKey("preferredTravelMode")
        val ROUTE_ALERTS = booleanPreferencesKey("routeAlertsEnabled")
        val FAKE_CALLER = stringPreferencesKey("fakeCallerName")
        val WALK_DISPLAY_NAME = stringPreferencesKey("walkWithMeDisplayName")
        val WALK_LIVE_SHARING = booleanPreferencesKey("walkWithMeLiveSharingEnabled")
        val IGNORED_KEYS = stringSetPreferencesKey("ignoredIncidentKeys")
        val MY_PLACES_JSON = stringPreferencesKey("myPlaces.v1")
        val DEVICE_ID = stringPreferencesKey("havn.device_installation_id")

        val TIMER_END_MS = longPreferencesKey("safetyTimer.endTime")
        val TIMER_TOTAL_SEC = longPreferencesKey("safetyTimer.totalDuration")
        val TIMER_DEST = stringPreferencesKey("safetyTimer.destination")
        val TIMER_SHARE_CODE = stringPreferencesKey("safetyTimer.shareCode")
        val TIMER_LIVE = booleanPreferencesKey("safetyTimer.isSharingLive")
        val TIMER_USER = stringPreferencesKey("safetyTimer.userDisplayName")
    }

    val settingsFlow: Flow<AppSettings> = context.havnDataStore.data.map { p ->
        val places = p[Keys.MY_PLACES_JSON]?.let {
            runCatching { json.decodeFromString<MyPlacesData>(it) }.getOrNull()
        } ?: MyPlacesData()

        AppSettings(
            appLanguage = p[Keys.APP_LANGUAGE] ?: "en",
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            isSatelliteStyle = p[Keys.IS_SATELLITE] ?: false,
            showPoliceReports = p[Keys.SHOW_POLICE] ?: true,
            showSafeHavens = p[Keys.SHOW_SAFE_HAVENS] ?: true,
            showTransitStops = p[Keys.SHOW_TRANSIT] ?: true,
            timeFilter = IncidentTimeFilter.fromRaw(p[Keys.TIME_FILTER] ?: IncidentTimeFilter.TWELVE_HOURS.rawValue),
            shakeAction = ShakeTriggerAction.fromRaw(p[Keys.SHAKE_ACTION] ?: ShakeTriggerAction.FAKE_CALL.rawValue),
            proximityAlertsEnabled = p[Keys.PROXIMITY_ENABLED] ?: true,
            proximityDistanceMeters = p[Keys.PROXIMITY_DISTANCE] ?: 500.0,
            routeCaution = RouteCaution.fromRaw(p[Keys.ROUTE_CAUTION] ?: RouteCaution.BALANCED.rawValue),
            preferredTravelMode = PreferredTravelMode.fromRaw(p[Keys.PREFERRED_TRAVEL_MODE] ?: PreferredTravelMode.AUTOMATIC.rawValue),
            routeAlertsEnabled = p[Keys.ROUTE_ALERTS] ?: true,
            fakeCallerName = p[Keys.FAKE_CALLER] ?: "Emma",
            walkDisplayName = p[Keys.WALK_DISPLAY_NAME] ?: "",
            walkLiveSharingEnabled = p[Keys.WALK_LIVE_SHARING] ?: true,
            ignoredIncidentKeys = p[Keys.IGNORED_KEYS] ?: emptySet(),
            myPlaces = places
        )
    }

    val hasCompletedOnboardingFlow: Flow<Boolean> = context.havnDataStore.data.map { p ->
        p[Keys.HAS_COMPLETED_ONBOARDING] ?: false
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.havnDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val created = UUID.randomUUID().toString()
        context.havnDataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun setLanguage(lang: String) = edit { it[Keys.APP_LANGUAGE] = lang }
    suspend fun setHasCompletedOnboarding(completed: Boolean) = edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun setSatelliteStyle(enabled: Boolean) = edit { it[Keys.IS_SATELLITE] = enabled }
    suspend fun setShowPoliceReports(enabled: Boolean) = edit { it[Keys.SHOW_POLICE] = enabled }
    suspend fun setShowSafeHavens(enabled: Boolean) = edit { it[Keys.SHOW_SAFE_HAVENS] = enabled }
    suspend fun setShowTransitStops(enabled: Boolean) = edit { it[Keys.SHOW_TRANSIT] = enabled }
    suspend fun setTimeFilter(filter: IncidentTimeFilter) = edit { it[Keys.TIME_FILTER] = filter.rawValue }
    suspend fun setShakeAction(action: ShakeTriggerAction) = edit { it[Keys.SHAKE_ACTION] = action.rawValue }
    suspend fun setProximityAlertsEnabled(enabled: Boolean) = edit { it[Keys.PROXIMITY_ENABLED] = enabled }
    suspend fun setProximityDistance(meters: Double) = edit { it[Keys.PROXIMITY_DISTANCE] = meters }
    suspend fun setRouteCaution(caution: RouteCaution) = edit { it[Keys.ROUTE_CAUTION] = caution.rawValue }
    suspend fun setPreferredTravelMode(mode: PreferredTravelMode) = edit { it[Keys.PREFERRED_TRAVEL_MODE] = mode.rawValue }
    suspend fun setRouteAlertsEnabled(enabled: Boolean) = edit { it[Keys.ROUTE_ALERTS] = enabled }
    suspend fun setFakeCallerName(name: String) = edit { it[Keys.FAKE_CALLER] = name }
    suspend fun setWalkDisplayName(name: String) = edit { it[Keys.WALK_DISPLAY_NAME] = name }
    suspend fun setWalkLiveSharing(enabled: Boolean) = edit { it[Keys.WALK_LIVE_SHARING] = enabled }

    suspend fun toggleIgnoreKey(key: String) = edit { prefs ->
        val existing = prefs[Keys.IGNORED_KEYS] ?: emptySet()
        prefs[Keys.IGNORED_KEYS] = if (key in existing) existing - key else existing + key
    }

    suspend fun clearAllIgnoredKeys() = edit { it[Keys.IGNORED_KEYS] = emptySet() }

    suspend fun updateMyPlaces(transform: (MyPlacesData) -> MyPlacesData) = edit { prefs ->
        val current = prefs[Keys.MY_PLACES_JSON]?.let {
            runCatching { json.decodeFromString<MyPlacesData>(it) }.getOrNull()
        } ?: MyPlacesData()
        prefs[Keys.MY_PLACES_JSON] = json.encodeToString(transform(current))
    }

    suspend fun getIncidentVote(incidentId: String): String? =
        context.havnDataStore.data.first()[stringPreferencesKey("incidentVote.$incidentId")]

    suspend fun setIncidentVote(incidentId: String, voteType: String) = edit {
        it[stringPreferencesKey("incidentVote.$incidentId")] = voteType
    }

    // Safety timer persistence across restarts
    suspend fun saveTimerState(state: PersistedTimerState) = edit {
        it[Keys.TIMER_END_MS] = state.endTimeMs
        it[Keys.TIMER_TOTAL_SEC] = state.totalDurationSec.toLong()
        it[Keys.TIMER_DEST] = state.destination
        if (state.shareCode != null) it[Keys.TIMER_SHARE_CODE] = state.shareCode else it.remove(Keys.TIMER_SHARE_CODE)
        it[Keys.TIMER_LIVE] = state.isSharingLive
        it[Keys.TIMER_USER] = state.userDisplayName
    }

    suspend fun loadTimerState(): PersistedTimerState? {
        val p = context.havnDataStore.data.first()
        val endMs = p[Keys.TIMER_END_MS] ?: return null
        return PersistedTimerState(
            endTimeMs = endMs,
            totalDurationSec = (p[Keys.TIMER_TOTAL_SEC] ?: 1200L).toInt(),
            destination = p[Keys.TIMER_DEST] ?: "",
            shareCode = p[Keys.TIMER_SHARE_CODE],
            isSharingLive = p[Keys.TIMER_LIVE] ?: false,
            userDisplayName = p[Keys.TIMER_USER] ?: "Walker"
        )
    }

    suspend fun clearTimerState() = edit {
        it.remove(Keys.TIMER_END_MS)
        it.remove(Keys.TIMER_TOTAL_SEC)
        it.remove(Keys.TIMER_DEST)
        it.remove(Keys.TIMER_SHARE_CODE)
        it.remove(Keys.TIMER_LIVE)
        it.remove(Keys.TIMER_USER)
    }

    // Encrypted Auth & Profile storage
    fun saveAuthSession(session: AuthSession?) {
        securePrefs.edit().apply {
            if (session == null) remove("supabase_auth_session")
            else putString("supabase_auth_session", json.encodeToString(session))
        }.apply()
    }

    fun loadAuthSession(): AuthSession? =
        securePrefs.getString("supabase_auth_session", null)?.let {
            runCatching { json.decodeFromString<AuthSession>(it) }.getOrNull()
        }

    fun saveCachedProfile(profile: UserProfile?) {
        securePrefs.edit().apply {
            if (profile == null) remove("havn.cached_user_profile")
            else putString("havn.cached_user_profile", json.encodeToString(profile))
        }.apply()
    }

    fun loadCachedProfile(): UserProfile? =
        securePrefs.getString("havn.cached_user_profile", null)?.let {
            runCatching { json.decodeFromString<UserProfile>(it) }.getOrNull()
        }

    fun saveDemoOrgName(name: String?) {
        securePrefs.edit().apply {
            if (name == null) remove("havn.localDemoOrgName")
            else putString("havn.localDemoOrgName", name)
        }.apply()
    }

    fun loadDemoOrgName(): String? = securePrefs.getString("havn.localDemoOrgName", null)

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.havnDataStore.edit { block(it) }
    }
}
