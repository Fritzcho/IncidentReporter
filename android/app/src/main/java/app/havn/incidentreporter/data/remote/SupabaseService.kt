package app.havn.incidentreporter.data.remote

import app.havn.incidentreporter.data.local.IncidentDao
import app.havn.incidentreporter.data.local.PreferencesRepository
import app.havn.incidentreporter.model.ActiveWalkRecord
import app.havn.incidentreporter.model.AuthSession
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.OrganizationRedemptionResult
import app.havn.incidentreporter.model.SubscriptionTier
import app.havn.incidentreporter.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

object SupabaseConfig {
    const val PROJECT_URL = "https://aadrhbgtuciapaalyvtw.supabase.co"
    const val ANON_KEY = "sb_publishable_DUTRcW4jmZQx0CGhD711Dw_KchQg6xE"
}

@Serializable
private data class SupabaseIncidentDto(
    val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("is_police_report") val isPoliceReport: Boolean = false,
    val title: String,
    val details: String = "",
    val latitude: Double,
    val longitude: Double,
    val category: String,
    val severity: String,
    @SerialName("reported_by") val reportedBy: String = "Anonymous",
    @SerialName("audio_file_url") val audioFileUrl: String? = null,
    @SerialName("audio_duration_seconds") val audioDurationSeconds: Double? = null,
    @SerialName("still_there_count") val stillThereCount: Int = 0,
    @SerialName("safe_now_count") val safeNowCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null
)

class SupabaseService(
    private val prefs: PreferencesRepository,
    private val incidentDao: IncidentDao
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val _session = MutableStateFlow(prefs.loadAuthSession())
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val _profile = MutableStateFlow(prefs.loadCachedProfile())
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _demoOrgName = MutableStateFlow(prefs.loadDemoOrgName())
    val demoOrgName: StateFlow<String?> = _demoOrgName.asStateFlow()

    val isSignedInNonAnonymous: Boolean
        get() = _session.value?.let { !it.isAnonymous } == true

    val activeOrganizationName: String?
        get() = _profile.value?.organizationName ?: _demoOrgName.value

    val effectiveTier: SubscriptionTier
        get() = when {
            activeOrganizationName != null || _profile.value?.tier == SubscriptionTier.B2B_ORG ->
                SubscriptionTier.B2B_ORG
            _profile.value?.tier == SubscriptionTier.PRO ->
                SubscriptionTier.PRO
            else -> SubscriptionTier.FREE
        }

    private suspend fun validBearerToken(): String {
        val current = _session.value
        if (current != null && !current.needsRefresh()) return current.accessToken
        if (current != null) {
            refreshSession(current.refreshToken)?.let { return it.accessToken }
        }
        return SupabaseConfig.ANON_KEY
    }

    private suspend fun authorizedRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Authorization", "Bearer ${validBearerToken()}")
            .header("Content-Type", "application/json")

    // MARK: - Auth

    suspend fun restoreAndEnsureSession() {
        val current = _session.value
        if (current != null) {
            if (current.needsRefresh()) {
                refreshSession(current.refreshToken)
            }
            fetchUserProfile()
            return
        }
        // Silent anonymous signup (ignored if disabled server-side)
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/signup")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post("{}".toRequestBody(jsonMedia))
            .build()
        HttpClientProvider.executeString(req).getOrNull()?.let { parseAndStoreSession(it, defaultAnonymous = true) }
    }

    suspend fun signInWithPassword(email: String, password: String): Result<UserProfile?> {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/token?grant_type=password")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).map { body ->
            parseAndStoreSession(body, defaultAnonymous = false)
            claimDomainMembership()
            fetchUserProfile()
        }
    }

    suspend fun signUpWithPassword(email: String, password: String, displayName: String): Result<UserProfile?> {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("data", buildJsonObject {
                put("display_name", displayName.trim())
                put("full_name", displayName.trim())
            })
        }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/signup")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).map { body ->
            parseAndStoreSession(body, defaultAnonymous = false)
            claimDomainMembership()
            fetchUserProfile()
        }
    }

    suspend fun sendEmailOtp(email: String): Result<Unit> {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("create_user", true)
        }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/otp")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).map { }
    }

    suspend fun verifyEmailOtp(email: String, token: String): Result<UserProfile?> {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("token", token.trim())
            put("type", "email")
        }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/verify")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).map { body ->
            parseAndStoreSession(body, defaultAnonymous = false)
            claimDomainMembership()
            fetchUserProfile()
        }
    }

    suspend fun signOut() {
        val token = _session.value?.accessToken
        if (token != null) {
            val req = Request.Builder()
                .url("${SupabaseConfig.PROJECT_URL}/auth/v1/logout")
                .header("apikey", SupabaseConfig.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .post("".toRequestBody(jsonMedia))
                .build()
            HttpClientProvider.executeString(req)
        }
        _session.value = null
        _profile.value = null
        prefs.saveAuthSession(null)
        prefs.saveCachedProfile(null)
    }

    private suspend fun refreshSession(refreshToken: String): AuthSession? {
        val payload = buildJsonObject { put("refresh_token", refreshToken) }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/auth/v1/token?grant_type=refresh_token")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return null
        return parseAndStoreSession(body, defaultAnonymous = _session.value?.isAnonymous ?: true)
    }

    private fun parseAndStoreSession(body: String, defaultAnonymous: Boolean): AuthSession? {
        val obj = runCatching { HttpClientProvider.json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return null
        val access = obj["access_token"]?.jsonPrimitive?.content ?: return null
        val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
        val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
        val userObj = obj["user"]?.jsonObject
        val userId = userObj?.get("id")?.jsonPrimitive?.content.orEmpty()
        val email = userObj?.get("email")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val isAnon = email == null && defaultAnonymous
        val parsed = AuthSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
            userId = userId,
            email = email,
            isAnonymous = isAnon
        )
        _session.value = parsed
        prefs.saveAuthSession(parsed)
        return parsed
    }

    suspend fun fetchUserProfile(): UserProfile? {
        val uid = _session.value?.userId?.takeIf { it.isNotBlank() } ?: return null
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/user_profiles?select=*&id=eq.$uid&limit=1")
            .get()
            .build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return _profile.value
        val list = runCatching { HttpClientProvider.json.decodeFromString<List<UserProfile>>(body) }.getOrNull()
        val prof = list?.firstOrNull() ?: return _profile.value
        _profile.value = prof
        prefs.saveCachedProfile(prof)
        return prof
    }

    suspend fun redeemOrganizationCode(code: String): Result<String> {
        val cleaned = code.trim().uppercase()
        val payload = buildJsonObject { put("code_input", cleaned) }.toString()
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/rpc/redeem_organization_code")
            .post(payload.toRequestBody(jsonMedia))
            .build()

        val remote = HttpClientProvider.executeString(req)
        if (remote.isSuccess) {
            val res = runCatching {
                HttpClientProvider.json.decodeFromString<List<OrganizationRedemptionResult>>(remote.getOrThrow())
            }.getOrNull()?.firstOrNull()
            if (res != null) {
                fetchUserProfile()
                return Result.success(res.organizationName)
            }
        }

        // Local demo fallback matching iOS
        val demoName = when (cleaned) {
            "UPPSALA2026" -> "Uppsala Studentkår"
            "KAROLINSKA2026" -> "Region Stockholm Night Staff"
            else -> null
        }
        return if (demoName != null) {
            _demoOrgName.value = demoName
            prefs.saveDemoOrgName(demoName)
            Result.success(demoName)
        } else {
            Result.failure(IllegalArgumentException("Invalid or expired organization access code."))
        }
    }

    private suspend fun claimDomainMembership() {
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/rpc/claim_domain_membership")
            .post("{}".toRequestBody(jsonMedia))
            .build()
        HttpClientProvider.executeString(req)
    }

    // MARK: - Incidents Sync & Publish

    suspend fun fetchRemoteIncidents(hoursAgo: Int = 48): Int = withContext(Dispatchers.Default) {
        val cutoffIso = Instant.now().minus(hoursAgo.toLong(), ChronoUnit.HOURS).toString()
        val url = "${SupabaseConfig.PROJECT_URL}/rest/v1/incidents?select=*&created_at=gte.$cutoffIso&order=created_at.desc&limit=100"
        val req = authorizedRequest(url).get().build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return@withContext 0
        val items = runCatching {
            HttpClientProvider.json.decodeFromString<List<SupabaseIncidentDto>>(body)
        }.getOrNull() ?: return@withContext 0

        val mapped = items.map { dto ->
            val ts = dto.createdAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                ?: System.currentTimeMillis()
            Incident(
                id = dto.id,
                externalId = dto.externalId,
                isPoliceReport = dto.isPoliceReport,
                title = dto.title,
                details = dto.details,
                latitude = dto.latitude,
                longitude = dto.longitude,
                categoryRaw = dto.category,
                severityRaw = dto.severity,
                timestampEpochMs = ts,
                reportedBy = dto.reportedBy,
                audioFileName = dto.audioFileUrl,
                audioDurationSeconds = dto.audioDurationSeconds,
                stillThereCount = dto.stillThereCount,
                safeNowCount = dto.safeNowCount
            )
        }
        if (mapped.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                incidentDao.upsertAll(mapped)
            }
        }
        mapped.size
    }

    suspend fun publishIncident(incident: Incident, localAudioFile: File? = null): Boolean {
        val audioUrl = if (localAudioFile != null && localAudioFile.exists()) {
            uploadVoiceMemo(localAudioFile)
        } else {
            incident.audioFileName?.takeIf { it.startsWith("http") }
        }

        val uid = _session.value?.userId?.takeIf { it.isNotBlank() }
        val payload = buildJsonObject {
            put("id", incident.id)
            incident.externalId?.let { put("external_id", it) }
            put("is_police_report", incident.isPoliceReport)
            put("title", incident.title)
            put("details", incident.details)
            put("latitude", incident.latitude)
            put("longitude", incident.longitude)
            put("category", incident.categoryRaw)
            put("severity", incident.severityRaw)
            put("reported_by", incident.reportedBy)
            audioUrl?.let { put("audio_file_url", it) }
            incident.audioDurationSeconds?.let { put("audio_duration_seconds", it) }
            put("created_at", Instant.ofEpochMilli(incident.timestampEpochMs).toString())
            uid?.let { put("owner_id", it) }
            put("is_verified_report", isSignedInNonAnonymous)
        }.toString()

        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/incidents")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun submitVerificationVote(incidentId: String, voteType: String): Boolean {
        val deviceId = prefs.getOrCreateDeviceId()
        val payload = buildJsonObject {
            put("incident_id", incidentId)
            put("device_id", deviceId)
            put("vote_type", voteType)
        }.toString()
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/incident_verifications")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun uploadVoiceMemo(file: File): String? {
        val fileName = file.name
        val req = Request.Builder()
            .url("${SupabaseConfig.PROJECT_URL}/storage/v1/object/voice-memos/$fileName")
            .header("apikey", SupabaseConfig.ANON_KEY)
            .header("Authorization", "Bearer ${validBearerToken()}")
            .header("Content-Type", "audio/m4a")
            .header("x-upsert", "true")
            .post(file.asRequestBody("audio/m4a".toMediaType()))
            .build()
        return if (HttpClientProvider.executeString(req).isSuccess) {
            "${SupabaseConfig.PROJECT_URL}/storage/v1/object/public/voice-memos/$fileName"
        } else null
    }

    // MARK: - Walk With Me (Live Tracking)

    suspend fun createActiveWalk(
        shareCode: String,
        displayName: String,
        destinationNote: String?,
        targetEndMs: Long,
        coordinate: LatLng
    ): Boolean {
        val uid = _session.value?.userId?.takeIf { it.isNotBlank() }
        val payload = buildJsonObject {
            put("share_code", shareCode)
            put("user_display_name", displayName.ifBlank { "Walker" })
            destinationNote?.takeIf { it.isNotBlank() }?.let { put("destination_note", it) }
            put("target_end_time", Instant.ofEpochMilli(targetEndMs).toString())
            put("current_latitude", coordinate.latitude)
            put("current_longitude", coordinate.longitude)
            put("status", "active")
            uid?.let { put("owner_id", it) }
        }.toString()

        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/active_walks")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun updateActiveWalkLocation(shareCode: String, coordinate: LatLng): Boolean {
        val payload = buildJsonObject {
            put("current_latitude", coordinate.latitude)
            put("current_longitude", coordinate.longitude)
            put("updated_at", Instant.now().toString())
        }.toString()
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/active_walks?share_code=eq.$shareCode")
            .patch(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun updateActiveWalkEndTime(shareCode: String, targetEndMs: Long): Boolean {
        val payload = buildJsonObject {
            put("target_end_time", Instant.ofEpochMilli(targetEndMs).toString())
            put("updated_at", Instant.now().toString())
        }.toString()
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/active_walks?share_code=eq.$shareCode")
            .patch(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun updateActiveWalkStatus(shareCode: String, status: String): Boolean {
        val payload = buildJsonObject {
            put("status", status)
            put("updated_at", Instant.now().toString())
        }.toString()
        val req = authorizedRequest("${SupabaseConfig.PROJECT_URL}/rest/v1/active_walks?share_code=eq.$shareCode")
            .patch(payload.toRequestBody(jsonMedia))
            .build()
        return HttpClientProvider.executeString(req).isSuccess
    }

    suspend fun fetchActiveWalk(shareCode: String): ActiveWalkRecord? {
        val clean = shareCode.trim().uppercase()
        val url = "${SupabaseConfig.PROJECT_URL}/rest/v1/active_walks?select=*&share_code=eq.$clean&order=created_at.desc&limit=1"
        val req = authorizedRequest(url).get().build()
        val body = HttpClientProvider.executeString(req).getOrNull() ?: return null
        val list = runCatching {
            HttpClientProvider.json.decodeFromString<List<ActiveWalkRecord>>(body)
        }.getOrNull()
        return list?.firstOrNull()
    }
}
