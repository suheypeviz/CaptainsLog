package com.captainslog.drivetracker.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Hysteresis controller ensuring the speed-limit chime plays subtly once upon crossing
 * the limit and only re-arms when speed drops 3 km/h below the limit (or after 30s).
 */
class SpeedAlertSoundGate(
    private val resetMarginKmh: Double = 3.0,
    private val reminderIntervalMs: Long = 30_000L,
) {
    private var isArmed: Boolean = true
    private var lastPlayedMs: Long = 0L

    fun shouldTrigger(
        speedKmh: Double,
        limitKmh: Double,
        alertsEnabled: Boolean,
        soundEnabled: Boolean,
        nowMs: Long,
    ): Boolean {
        if (!alertsEnabled || !soundEnabled) {
            isArmed = true
            return false
        }
        if (speedKmh <= limitKmh - resetMarginKmh) {
            isArmed = true
            return false
        }
        if (speedKmh > limitKmh) {
            if (isArmed || (nowMs - lastPlayedMs >= reminderIntervalMs && lastPlayedMs > 0L)) {
                isArmed = false
                lastPlayedMs = nowMs
                return true
            }
        }
        return false
    }

    fun reset() {
        isArmed = true
        lastPlayedMs = 0L
    }
}

/**
 * Synthesizes subtle, soft harmonic PCM chimes using [AudioTrack] so the app produces
 * refined luxury-cockpit audio cues offline without harsh buzzers.
 */
object ChimeSynthesizer {
    private const val SAMPLE_RATE = 44_100
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    internal data class NoteSpec(
        val freqHz: Double,
        val startSec: Double,
        val durationSec: Double,
        val amplitude: Double,
    )

    /** Soft two-tone fifth interval chime (D5 -> A5) for speed-limit exceedance. */
    fun playSpeedLimitChime() {
        playSequence(
            totalDurationSec = 0.62,
            notes = listOf(
                NoteSpec(freqHz = 587.33, startSec = 0.00, durationSec = 0.34, amplitude = 0.22),
                NoteSpec(freqHz = 880.00, startSec = 0.13, durationSec = 0.46, amplitude = 0.24),
            ),
        )
    }

    /** Crisp telemetry chime when crossing the Start/Finish gate in Track Mode. */
    fun playLapChime(isPersonalBest: Boolean) {
        val notes = if (isPersonalBest) {
            listOf(
                NoteSpec(freqHz = 523.25, startSec = 0.00, durationSec = 0.24, amplitude = 0.22),
                NoteSpec(freqHz = 659.25, startSec = 0.10, durationSec = 0.28, amplitude = 0.24),
                NoteSpec(freqHz = 1046.50, startSec = 0.21, durationSec = 0.45, amplitude = 0.26),
            )
        } else {
            listOf(
                NoteSpec(freqHz = 783.99, startSec = 0.00, durationSec = 0.22, amplitude = 0.20),
                NoteSpec(freqHz = 1174.66, startSec = 0.10, durationSec = 0.34, amplitude = 0.23),
            )
        }
        playSequence(totalDurationSec = 0.70, notes = notes)
    }

    private fun playSequence(totalDurationSec: Double, notes: List<NoteSpec>) {
        audioScope.launch {
            runCatching {
                val samples = synthesizePcm16(totalDurationSec, notes)
                val byteCount = samples.size * 2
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
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                delay((totalDurationSec * 1000.0).toLong() + 120L)
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    internal fun synthesizePcm16(totalDurationSec: Double, notes: List<NoteSpec>): ShortArray {
        val totalSamples = (totalDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val pcm = ShortArray(totalSamples)
        val attackSec = 0.010

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (note in notes) {
                val localT = t - note.startSec
                if (localT >= 0.0 && localT <= note.durationSec) {
                    val attackEnv = if (localT < attackSec) {
                        0.5 * (1.0 - cos(PI * (localT / attackSec)))
                    } else {
                        1.0
                    }
                    val decayEnv = exp(-5.2 * (localT / note.durationSec))
                    val fundamental = sin(2.0 * PI * note.freqHz * localT)
                    val warmHarmonic = 0.15 * sin(2.0 * PI * (note.freqHz * 2.0) * localT)
                    mix += note.amplitude * attackEnv * decayEnv * (fundamental + warmHarmonic)
                }
            }
            val clamped = mix.coerceIn(-0.95, 0.95)
            pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }
}
