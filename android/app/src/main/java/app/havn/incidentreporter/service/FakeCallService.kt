package app.havn.incidentreporter.service

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.speech.tts.TextToSpeech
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

enum class FakeCallPhase {
    IDLE, SCHEDULED, RINGING, ACTIVE
}

data class FakeCallState(
    val phase: FakeCallPhase = FakeCallPhase.IDLE,
    val callerName: String = "Emma",
    val callDurationSeconds: Int = 0,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false
) {
    val formattedDuration: String
        get() = String.format(Locale.US, "%02d:%02d", callDurationSeconds / 60, callDurationSeconds % 60)
}

class FakeCallService(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(FakeCallState())
    val state: StateFlow<FakeCallState> = _state.asStateFlow()

    private var scheduleJob: Job? = null
    private var durationJob: Job? = null
    private var ringtone: Ringtone? = null
    private var tts: TextToSpeech? = null

    fun scheduleFakeCall(callerName: String, delaySeconds: Int) {
        cancelOrEndCall()
        val cleanCaller = callerName.trim().ifBlank { "Emma" }

        if (delaySeconds <= 0) {
            startRinging(cleanCaller)
        } else {
            _state.value = FakeCallState(phase = FakeCallPhase.SCHEDULED, callerName = cleanCaller)
            scheduleJob = scope.launch {
                delay(delaySeconds * 1000L)
                startRinging(cleanCaller)
            }
        }
    }

    private fun startRinging(callerName: String) {
        _state.value = FakeCallState(phase = FakeCallPhase.RINGING, callerName = callerName)
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply { play() }
        }
    }

    fun acceptCall() {
        stopRingtone()
        _state.value = _state.value.copy(phase = FakeCallPhase.ACTIVE, callDurationSeconds = 0)
        durationJob?.cancel()
        durationJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                _state.value = _state.value.copy(callDurationSeconds = _state.value.callDurationSeconds + 1)
            }
        }
        speakPrompt()
    }

    fun toggleMute() {
        _state.value = _state.value.copy(isMuted = !_state.value.isMuted)
    }

    fun toggleSpeaker() {
        _state.value = _state.value.copy(isSpeakerOn = !_state.value.isSpeakerOn)
    }

    fun cancelOrEndCall() {
        scheduleJob?.cancel()
        durationJob?.cancel()
        stopRingtone()
        runCatching {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
        _state.value = FakeCallState()
    }

    private fun stopRingtone() {
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    private fun speakPrompt() {
        val deviceLanguage = context.resources.configuration.locales[0]?.language ?: Locale.getDefault().language
        val isSwedish = deviceLanguage.equals("sv", ignoreCase = true)
        val locale = if (isSwedish) Locale("sv", "SE") else Locale.US
        val prompt = if (isSwedish) {
            "Hej! Var är du? Jag står precis utanför och väntar på dig. Kom nu så går vi hem."
        } else {
            "Hey! Where are you? I'm standing right outside waiting for you. Come over now, let's head home."
        }

        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = locale
                tts?.speak(prompt, TextToSpeech.QUEUE_FLUSH, null, "havn_fake_call")
            }
        }
    }
}
