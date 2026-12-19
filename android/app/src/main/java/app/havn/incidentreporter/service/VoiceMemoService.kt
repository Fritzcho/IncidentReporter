package app.havn.incidentreporter.service

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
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
import java.io.File
import java.util.UUID

data class VoiceMemoState(
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false,
    val recordingSeconds: Double = 0.0,
    val amplitudeLevel: Float = 0.1f,
    val recordedFile: File? = null,
    val playingSource: String? = null
)

class VoiceMemoService(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(VoiceMemoState())
    val state: StateFlow<VoiceMemoState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var meterJob: Job? = null

    private val memosDir: File
        get() = File(context.filesDir, "VoiceMemos").apply { mkdirs() }

    fun startRecording(): Boolean {
        stopPlayback()
        val outputFile = File(memosDir, "memo-${UUID.randomUUID()}.m4a")
        return runCatching {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setAudioChannels(1)
                setMaxDuration(60_000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            _state.value = VoiceMemoState(
                isRecording = true,
                recordedFile = outputFile,
                recordingSeconds = 0.0,
                amplitudeLevel = 0.15f
            )
            startMetering()
            true
        }.getOrDefault(false)
    }

    fun stopRecording() {
        meterJob?.cancel()
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _state.value = _state.value.copy(isRecording = false, amplitudeLevel = 0.1f)
    }

    fun clearRecording() {
        stopRecording()
        stopPlayback()
        _state.value.recordedFile?.delete()
        _state.value = VoiceMemoState()
    }

    fun togglePlayback(source: String) {
        if (_state.value.isPlaying && _state.value.playingSource == source) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                if (source.startsWith("http://") || source.startsWith("https://")) {
                    setDataSource(source)
                } else {
                    val file = File(source).takeIf { it.exists() } ?: File(memosDir, source)
                    setDataSource(file.absolutePath)
                }
                setOnCompletionListener {
                    stopPlayback()
                }
                prepareAsync()
                setOnPreparedListener {
                    it.start()
                    _state.value = _state.value.copy(isPlaying = true, playingSource = source)
                }
            }
            player = mp
        }
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _state.value = _state.value.copy(isPlaying = false, playingSource = null)
    }

    private fun startMetering() {
        meterJob?.cancel()
        meterJob = scope.launch {
            val startMs = System.currentTimeMillis()
            while (isActive && _state.value.isRecording) {
                val elapsed = (System.currentTimeMillis() - startMs) / 1000.0
                if (elapsed >= 60.0) {
                    stopRecording()
                    break
                }
                val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0.1f)
                _state.value = _state.value.copy(
                    recordingSeconds = elapsed,
                    amplitudeLevel = amp.coerceIn(0.1f, 1.0f)
                )
                delay(100L)
            }
        }
    }
}
