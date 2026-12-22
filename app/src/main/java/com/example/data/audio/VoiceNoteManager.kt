package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class RecordedVoiceNote(
    val filePath: String,
    val durationMs: Long
)

class VoiceNoteRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtElapsedMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    private val voiceNotesDir: File
        get() = File(context.filesDir, "voice_notes").apply { if (!exists()) mkdirs() }

    fun start(): Boolean {
        cancel()
        val destFile = File(voiceNotesDir, "memo_${UUID.randomUUID()}.m4a")
        return runCatching {
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(destFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = destFile
            startedAtElapsedMs = SystemClock.elapsedRealtime()
            true
        }.getOrElse {
            runCatching { destFile.delete() }
            recorder = null
            outputFile = null
            false
        }
    }

    /** Returns normalized amplitude in [0f, 1f] boosted subtly so soft speech animates warmly. */
    fun readNormalizedAmplitude(): Float {
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        if (raw <= 0) return 0.08f
        val linear = (raw / 32767f).coerceIn(0f, 1f)
        return (sqrt(linear) * 0.92f + 0.08f).coerceIn(0.08f, 1f)
    }

    fun elapsedDurationMs(): Long {
        if (recorder == null) return 0L
        return (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)
    }

    fun stop(): RecordedVoiceNote? {
        val activeRecorder = recorder ?: return null
        val file = outputFile
        val elapsed = (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)
        recorder = null
        outputFile = null
        startedAtElapsedMs = 0L

        val stoppedCleanly = runCatching {
            activeRecorder.stop()
            true
        }.getOrDefault(false)
        runCatching { activeRecorder.reset() }
        runCatching { activeRecorder.release() }

        if (!stoppedCleanly || file == null || !file.exists() || file.length() == 0L || elapsed < 400L) {
            runCatching { file?.delete() }
            return null
        }
        return RecordedVoiceNote(filePath = file.absolutePath, durationMs = elapsed)
    }

    fun cancel() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtElapsedMs = 0L

        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
    }
}

class VoiceNotePlayer {

    private var player: MediaPlayer? = null
    private var loadedPath: String? = null

    val isPlaying: Boolean
        get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    val currentPositionMs: Int
        get() = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)

    val durationMs: Int
        get() = runCatching { player?.duration ?: 0 }.getOrDefault(0)

    fun startOrResume(
        filePath: String,
        onPrepared: (durationMs: Int) -> Unit,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        val active = player
        if (active != null && loadedPath == filePath) {
            runCatching {
                active.start()
                onPrepared(active.duration.coerceAtLeast(0))
            }.onFailure {
                release()
                onError("Unable to resume this voice memory.")
            }
            return
        }

        release()
        val file = File(filePath)
        if (!file.exists()) {
            onError("This voice memory file is no longer available on this device.")
            return
        }

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { ready ->
                    ready.start()
                    onPrepared(ready.duration.coerceAtLeast(0))
                }
                setOnCompletionListener {
                    runCatching { it.seekTo(0) }
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    release()
                    onError("Could not play this voice memory.")
                    true
                }
                prepareAsync()
            }
            player = mp
            loadedPath = filePath
        }.onFailure {
            release()
            onError("Could not open this voice memory.")
        }
    }

    fun pause() {
        runCatching {
            if (player?.isPlaying == true) {
                player?.pause()
            }
        }
    }

    fun seekTo(positionMs: Int) {
        runCatching {
            player?.let { mp ->
                val clamped = positionMs.coerceIn(0, mp.duration.coerceAtLeast(0))
                mp.seekTo(clamped)
            }
        }
    }

    fun release() {
        val active = player
        player = null
        loadedPath = null
        if (active != null) {
            runCatching {
                if (active.isPlaying) active.stop()
            }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
    }
}

fun formatVoiceDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

/** Deterministic tactile waveform bar heights seeded by the audio path so each ticket has its own voice signature. */
fun generateWaveformSignature(seedKey: String, barCount: Int = 28): List<Float> {
    var seed = seedKey.hashCode().toLong() and 0x7FFFFFFFL
    if (seed == 0L) seed = 42197L
    return List(barCount) { idx ->
        seed = (seed * 1103515245L + 12345L) and 0x7FFFFFFFL
        val rand = ((seed % 1000L) / 1000f)
        val envelope = 0.55f + 0.45f * (1f - abs((idx / (barCount - 1f)) - 0.5f) * 1.4f).coerceIn(0f, 1f)
        val wave = (0.22f + rand * 0.78f) * envelope
        wave.toDouble().pow(0.85).toFloat().coerceIn(0.18f, 1f)
    }
}
