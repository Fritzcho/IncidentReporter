package app.havn.incidentreporter.service

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import app.havn.incidentreporter.data.local.PersistedTimerState
import app.havn.incidentreporter.data.local.PreferencesRepository
import app.havn.incidentreporter.data.remote.SupabaseService
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.TrustedContact
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

enum class SafetyTimerPhase {
    IDLE, RUNNING, EXPIRING_SOON, ESCALATED
}

data class SafetyTimerUiState(
    val phase: SafetyTimerPhase = SafetyTimerPhase.IDLE,
    val remainingSeconds: Int = 0,
    val totalDurationSeconds: Int = 1200,
    val destinationNote: String = "",
    val shareCode: String? = null,
    val isSharingLive: Boolean = false
) {
    val progress: Float
        get() = if (totalDurationSeconds <= 0) 0f
        else (remainingSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)

    val formattedRemaining: String
        get() {
            val m = (remainingSeconds / 60).coerceAtLeast(0)
            val s = (remainingSeconds % 60).coerceAtLeast(0)
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
}

class SafetyTimerService(
    private val context: Context,
    private val prefs: PreferencesRepository,
    private val supabaseService: SupabaseService,
    private val notificationService: NotificationService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(SafetyTimerUiState())
    val state: StateFlow<SafetyTimerUiState> = _state.asStateFlow()

    private var endTimeMs: Long = 0L
    private var tickJob: Job? = null
    private var alarmJob: Job? = null
    private var warnedExpiring = false
    private var lastBroadcastMs: Long = 0L
    private var lastBroadcastCoord: LatLng? = null

    init {
        scope.launch { restorePersistedTimer() }
    }

    private suspend fun restorePersistedTimer() {
        val persisted = prefs.loadTimerState() ?: return
        endTimeMs = persisted.endTimeMs
        val remaining = ((endTimeMs - System.currentTimeMillis()) / 1000L).toInt()
        _state.value = SafetyTimerUiState(
            phase = when {
                remaining <= 0 -> SafetyTimerPhase.ESCALATED
                remaining <= 120 -> SafetyTimerPhase.EXPIRING_SOON
                else -> SafetyTimerPhase.RUNNING
            },
            remainingSeconds = remaining.coerceAtLeast(0),
            totalDurationSeconds = persisted.totalDurationSec,
            destinationNote = persisted.destination,
            shareCode = persisted.shareCode,
            isSharingLive = persisted.isSharingLive
        )
        startTicker()
        if (remaining <= 0) startEscalationAlarm()
    }

    fun startTimer(
        durationMinutes: Int,
        destinationNote: String,
        shareLiveWalk: Boolean,
        displayName: String,
        currentCoordinate: LatLng
    ) {
        val totalSec = durationMinutes * 60
        val now = System.currentTimeMillis()
        endTimeMs = now + totalSec * 1000L
        warnedExpiring = false
        val code = if (shareLiveWalk) generateShareCode() else null

        _state.value = SafetyTimerUiState(
            phase = if (totalSec <= 120) SafetyTimerPhase.EXPIRING_SOON else SafetyTimerPhase.RUNNING,
            remainingSeconds = totalSec,
            totalDurationSeconds = totalSec,
            destinationNote = destinationNote.trim(),
            shareCode = code,
            isSharingLive = shareLiveWalk
        )

        scope.launch {
            prefs.saveTimerState(
                PersistedTimerState(
                    endTimeMs = endTimeMs,
                    totalDurationSec = totalSec,
                    destination = destinationNote.trim(),
                    shareCode = code,
                    isSharingLive = shareLiveWalk,
                    userDisplayName = displayName.ifBlank { "Walker" }
                )
            )
            if (shareLiveWalk && code != null) {
                supabaseService.createActiveWalk(
                    shareCode = code,
                    displayName = displayName.ifBlank { "Walker" },
                    destinationNote = destinationNote.trim().ifBlank { null },
                    targetEndMs = endTimeMs,
                    coordinate = currentCoordinate
                )
                lastBroadcastMs = now
                lastBroadcastCoord = currentCoordinate
            }
        }
        startTicker()
    }

    fun addFiveMinutes() {
        val current = _state.value
        if (current.phase == SafetyTimerPhase.IDLE) return
        stopEscalationAlarm()
        val now = System.currentTimeMillis()
        endTimeMs = maxOf(endTimeMs, now) + 300_000L
        val newRem = ((endTimeMs - now) / 1000L).toInt().coerceAtLeast(1)
        val newTotal = maxOf(current.totalDurationSeconds, newRem)
        warnedExpiring = newRem <= 120

        _state.value = current.copy(
            phase = if (newRem <= 120) SafetyTimerPhase.EXPIRING_SOON else SafetyTimerPhase.RUNNING,
            remainingSeconds = newRem,
            totalDurationSeconds = newTotal
        )

        scope.launch {
            prefs.saveTimerState(
                PersistedTimerState(
                    endTimeMs = endTimeMs,
                    totalDurationSec = newTotal,
                    destination = current.destinationNote,
                    shareCode = current.shareCode,
                    isSharingLive = current.isSharingLive,
                    userDisplayName = "Walker"
                )
            )
            current.shareCode?.let { supabaseService.updateActiveWalkEndTime(it, endTimeMs) }
        }
    }

    fun disarmSafe() {
        val code = _state.value.shareCode
        tickJob?.cancel()
        stopEscalationAlarm()
        _state.value = SafetyTimerUiState()
        endTimeMs = 0L
        scope.launch {
            prefs.clearTimerState()
            if (code != null) {
                supabaseService.updateActiveWalkStatus(code, "completed")
            }
        }
    }

    fun onLocationUpdated(coordinate: LatLng) {
        val current = _state.value
        val code = current.shareCode ?: return
        if (!current.isSharingLive || current.phase == SafetyTimerPhase.IDLE) return

        val now = System.currentTimeMillis()
        val elapsed = now - lastBroadcastMs
        val moved = lastBroadcastCoord?.distanceMetersTo(coordinate) ?: Double.MAX_VALUE
        if (elapsed >= 10_000L || moved >= 20.0) {
            lastBroadcastMs = now
            lastBroadcastCoord = coordinate
            scope.launch {
                supabaseService.updateActiveWalkLocation(code, coordinate)
            }
        }
    }

    fun buildShareWalkSmsIntent(contact: TrustedContact?, coordinate: LatLng): Intent {
        val code = _state.value.shareCode
        val dest = _state.value.destinationNote.ifBlank { "my destination" }
        val mapsLink = String.format(
            Locale.US,
            "https://maps.google.com/?q=%.5f,%.5f",
            coordinate.latitude,
            coordinate.longitude
        )
        val body = buildString {
            append("I'm walking to $dest with Havn Safety Timer.")
            if (code != null) append(" Follow my live walk with code: $code.")
            append(" Current location: $mapsLink")
        }
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${contact?.phone.orEmpty()}")
            putExtra("sms_body", body)
        }
    }

    fun buildEmergencySosSmsIntent(contact: TrustedContact?, coordinate: LatLng): Intent {
        val code = _state.value.shareCode
        val mapsLink = String.format(
            Locale.US,
            "https://maps.google.com/?q=%.5f,%.5f",
            coordinate.latitude,
            coordinate.longitude
        )
        val body = buildString {
            append("SOS — My Havn Safety Timer expired and I need help!")
            if (code != null) append(" Live walk code: $code.")
            append(" Last known location: $mapsLink")
        }
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${contact?.phone.orEmpty()}")
            putExtra("sms_body", body)
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val rem = ((endTimeMs - now) / 1000L).toInt()
                val current = _state.value
                if (rem <= 0) {
                    if (current.phase != SafetyTimerPhase.ESCALATED) {
                        _state.value = current.copy(phase = SafetyTimerPhase.ESCALATED, remainingSeconds = 0)
                        notificationService.showSafetyTimerEscalated()
                        startEscalationAlarm()
                        current.shareCode?.let { code ->
                            launch { supabaseService.updateActiveWalkStatus(code, "alarm_escalated") }
                        }
                    }
                } else {
                    val phase = if (rem <= 120) SafetyTimerPhase.EXPIRING_SOON else SafetyTimerPhase.RUNNING
                    if (phase == SafetyTimerPhase.EXPIRING_SOON && !warnedExpiring) {
                        warnedExpiring = true
                        notificationService.showSafetyTimerWarning((rem / 60).coerceAtLeast(1))
                    }
                    _state.value = current.copy(phase = phase, remainingSeconds = rem)
                }
                delay(1_000L)
            }
        }
    }

    private fun startEscalationAlarm() {
        alarmJob?.cancel()
        alarmJob = scope.launch {
            while (isActive) {
                runCatching {
                    val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
                    tone.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 700)
                    delay(800L)
                    tone.release()
                }
                delay(2_200L)
            }
        }
    }

    private fun stopEscalationAlarm() {
        alarmJob?.cancel()
        alarmJob = null
    }

    companion object {
        private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

        fun generateShareCode(): String {
            val suffix = (1..4).map { CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)] }.joinToString("")
            return "HAVN-$suffix"
        }
    }
}
