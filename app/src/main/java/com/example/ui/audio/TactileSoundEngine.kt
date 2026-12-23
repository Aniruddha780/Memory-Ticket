package com.example.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.example.data.local.PreferencesRepository
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-dependency procedural sound synthesizer for authentic paper,
 * shutter, stamp, flip, and recycle-bin audio cues.
 * Respects both the in-app Sound Effects preference and Android ringer mode.
 */
object TactileSoundEngine {
    enum class Cue {
        PAPER_TEAR,
        CAMERA_SHUTTER,
        STAMP_THUD,
        PAPER_FLIP,
        BIN_LID
    }

    private const val SAMPLE_RATE = 22_050
    private val executor = Executors.newSingleThreadExecutor()
    private val cache = mutableMapOf<Cue, ShortArray>()

    fun play(context: Context, cue: Cue) {
        val appContext = context.applicationContext
        val prefs = PreferencesRepository(appContext)
        if (!prefs.isSoundEffectsEnabledSync()) return
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        executor.execute {
            runCatching {
                val pcm = synchronized(cache) {
                    cache.getOrPut(cue) { synthesize(cue) }
                }
                val bytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bytes)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(0.75f)
                track.play()
                val sleepMs = (pcm.size * 1000L / SAMPLE_RATE) + 80L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesize(cue: Cue): ShortArray = when (cue) {
        Cue.PAPER_TEAR -> synthPaperTear()
        Cue.CAMERA_SHUTTER -> synthCameraShutter()
        Cue.STAMP_THUD -> synthStampThud()
        Cue.PAPER_FLIP -> synthPaperFlip()
        Cue.BIN_LID -> synthBinLid()
    }

    private fun synthPaperTear(): ShortArray {
        val durationMs = 360
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(4217)
        var prev = 0f
        var hp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val white = rng.nextFloat() * 2f - 1f
            // Simple high-pass difference for crisp fibrous paper grain
            hp = 0.78f * (hp + white - prev)
            prev = white
            // Burst envelope simulating perforation teeth snapping along a seam
            val tooth = 0.60f + 0.40f * sin(t * 2f * PI.toFloat() * 21f).coerceAtLeast(-0.2f)
            val env = when {
                t < 0.05f -> t / 0.05f
                t < 0.78f -> tooth
                else -> (1f - t) / 0.22f
            }.coerceIn(0f, 1f)
            val sample = (hp * env * 0.48f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthCameraShutter(): ShortArray {
        val durationMs = 120
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(108)
        var lp = 0f
        for (i in 0 until count) {
            val ms = i * 1000f / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.55f + white * 0.45f
            val click1 = if (ms in 0f..16f) {
                exp(-ms / 3.8f) * (0.7f * sin(ms * 1.9f) + 0.55f * (white - lp))
            } else 0f
            val click2 = if (ms in 42f..85f) {
                val d = ms - 42f
                exp(-d / 5.2f) * (0.5f * sin(d * 1.3f) + 0.42f * white)
            } else 0f
            val sample = ((click1 + click2) * 0.62f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthStampThud(): ShortArray {
        val durationMs = 135
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(777)
        var phase = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val ms = t * 1000f
            val freq = 66f + 118f * exp(-ms / 18f)
            phase += 2f * PI.toFloat() * freq / SAMPLE_RATE
            val thump = sin(phase) * exp(-ms / 28f)
            val padNoise = (rng.nextFloat() * 2f - 1f) * exp(-ms / 10f) * 0.28f
            val sample = ((thump * 0.72f + padNoise) * 0.85f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthPaperFlip(): ShortArray {
        val durationMs = 150
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(903)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val white = rng.nextFloat() * 2f - 1f
            // Swept soft low-pass rustle
            val alpha = 0.14f + 0.26f * sin(t * PI.toFloat())
            lp += alpha * (white - lp)
            val env = sin(t * PI.toFloat()) * sin(t * PI.toFloat())
            val sample = (lp * env * 0.42f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthBinLid(): ShortArray {
        val durationMs = 170
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        val rng = Random(303)
        var phase1 = 0f
        var phase2 = 0f
        for (i in 0 until count) {
            val ms = i * 1000f / SAMPLE_RATE
            phase1 += 2f * PI.toFloat() * 140f / SAMPLE_RATE
            phase2 += 2f * PI.toFloat() * 210f / SAMPLE_RATE
            val tap1 = if (ms < 60f) sin(phase1) * exp(-ms / 14f) * 0.55f else 0f
            val tap2 = if (ms in 55f..150f) {
                val d = ms - 55f
                (sin(phase2) * 0.42f + (rng.nextFloat() * 2f - 1f) * 0.14f) * exp(-d / 16f)
            } else 0f
            val sample = ((tap1 + tap2) * 0.75f).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
