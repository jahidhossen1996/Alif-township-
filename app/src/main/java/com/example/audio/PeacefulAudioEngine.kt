package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural peaceful ambient music & nature sound synthesizer.
 * Generates soft pentatonic harp/marimba notes, gentle breeze/brook shimmer,
 * occasional distant birdsong, and soothing UI chimes using AudioTrack.
 */
class PeacefulAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null
    @Volatile
    private var settings = AudioSettings()
    @Volatile
    private var isPaused = false

    // Warm C major pentatonic frequencies across two octaves
    private val pentatonicHz = doubleArrayOf(
        261.63, 293.66, 329.63, 392.00, 440.00,
        523.25, 587.33, 659.25, 783.99, 880.00
    )

    fun updateSettings(newSettings: AudioSettings) {
        settings = newSettings
        if ((newSettings.musicEnabled || newSettings.ambientEnabled) && !isPaused) {
            ensureRunning()
        }
    }

    fun start() {
        isPaused = false
        if (settings.musicEnabled || settings.ambientEnabled) {
            ensureRunning()
        }
    }

    fun pause() {
        isPaused = true
        musicJob?.cancel()
        musicJob = null
    }

    fun release() {
        isPaused = true
        musicJob?.cancel()
        musicJob = null
        scope.cancel()
    }

    private fun ensureRunning() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes((minBuf * 2).coerceAtLeast(4096))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                val chunkSamples = 2048
                val buffer = ShortArray(chunkSamples)
                var sampleIndex = 0L
                var nextNoteSample = 0L
                var noteStartSample = 0L
                var noteFreq = 392.0
                var chordRootFreq = 261.63

                var nextBirdSample = sampleRate * 4L
                var birdStartSample = -sampleRate.toLong()
                var birdBaseFreq = 1650.0

                var lpNoise = 0.0
                var lpBrook = 0.0
                val rng = Random(42)

                while (isActive && !isPaused) {
                    val cur = settings
                    val vol = cur.masterVolume.coerceIn(0f, 1f)
                    if ((!cur.musicEnabled && !cur.ambientEnabled) || vol <= 0.01f) {
                        buffer.fill(0)
                        track.write(buffer, 0, chunkSamples)
                        sampleIndex += chunkSamples
                        continue
                    }

                    for (i in 0 until chunkSamples) {
                        val t = sampleIndex.toDouble() / sampleRate

                        // Trigger soft pentatonic harp note every ~1.2 - 2.4s
                        if (sampleIndex >= nextNoteSample) {
                            noteStartSample = sampleIndex
                            noteFreq = pentatonicHz[rng.nextInt(pentatonicHz.size)]
                            if (rng.nextInt(4) == 0) {
                                chordRootFreq = pentatonicHz[rng.nextInt(4)] * 0.5
                            }
                            nextNoteSample = sampleIndex + (sampleRate * (1.2 + rng.nextDouble() * 1.2)).toLong()
                        }

                        // Trigger occasional gentle birdsong
                        if (sampleIndex >= nextBirdSample) {
                            birdStartSample = sampleIndex
                            birdBaseFreq = 1500.0 + rng.nextDouble() * 550.0
                            nextBirdSample = sampleIndex + (sampleRate * (5.0 + rng.nextDouble() * 7.0)).toLong()
                        }

                        var mix = 0.0

                        if (cur.musicEnabled) {
                            val noteAge = (sampleIndex - noteStartSample).toDouble() / sampleRate
                            if (noteAge in 0.0..2.8) {
                                val env = (1.0 - exp(-noteAge * 38.0)) * exp(-noteAge * 1.9)
                                val harp = sin(2.0 * PI * noteFreq * noteAge) * 0.65 +
                                    sin(2.0 * PI * (noteFreq * 2.0) * noteAge) * 0.18
                                mix += harp * env * 0.22
                            }
                            // Warm slow pad drone
                            val padLfo = 0.7 + 0.3 * sin(2.0 * PI * 0.08 * t)
                            val pad = (sin(2.0 * PI * chordRootFreq * t) +
                                0.5 * sin(2.0 * PI * (chordRootFreq * 1.5) * t)) * 0.055 * padLfo
                            mix += pad
                        }

                        if (cur.ambientEnabled) {
                            // Soft breeze / brook filtered noise
                            val white = rng.nextDouble(-1.0, 1.0)
                            lpNoise += 0.018 * (white - lpNoise)
                            lpBrook += 0.055 * (white - lpBrook)
                            val breezeWave = 0.55 + 0.45 * sin(2.0 * PI * 0.11 * t)
                            mix += lpNoise * 0.14 * breezeWave + (lpBrook - lpNoise) * 0.045

                            // Gentle distant bird chirp
                            val birdAge = (sampleIndex - birdStartSample).toDouble() / sampleRate
                            if (birdAge in 0.0..0.38) {
                                val pulse = if (birdAge < 0.16) birdAge else if (birdAge > 0.20) birdAge - 0.20 else -1.0
                                if (pulse in 0.0..0.16) {
                                    val chirpEnv = sin(PI * (pulse / 0.16))
                                    val chirpFreq = birdBaseFreq + 320.0 * (pulse / 0.16)
                                    mix += sin(2.0 * PI * chirpFreq * pulse) * chirpEnv * 0.045
                                }
                            }
                        }

                        val finalSample = (mix * vol * 32767.0).toInt().coerceIn(-32767, 32767)
                        buffer[i] = finalSample.toShort()
                        sampleIndex++
                    }

                    track.write(buffer, 0, chunkSamples)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun playPlaceChime() = playOneShot(listOf(523.25, 659.25), 0.14)
    fun playHarvestChime() = playOneShot(listOf(659.25, 783.99, 1046.50), 0.16)
    fun playEraseSoft() = playOneShot(listOf(392.00, 329.63), 0.11)
    fun playCompleteFanfare() = playOneShot(listOf(523.25, 659.25, 783.99, 1046.50), 0.22)

    private fun playOneShot(notesHz: List<Double>, durationSec: Double) {
        val cur = settings
        if (!cur.sfxEnabled || cur.masterVolume <= 0.01f) return
        scope.launch {
            val totalSamples = (sampleRate * durationSec * notesHz.size * 0.55).toInt().coerceAtLeast(1024)
            val pcm = ShortArray(totalSamples)
            val stepSamples = (totalSamples / notesHz.size).coerceAtLeast(256)
            val vol = cur.masterVolume.coerceIn(0f, 1f) * 0.28

            for (i in 0 until totalSamples) {
                var sum = 0.0
                for ((idx, freq) in notesHz.withIndex()) {
                    val start = idx * (stepSamples / 2)
                    if (i >= start) {
                        val age = (i - start).toDouble() / sampleRate
                        val env = (1.0 - exp(-age * 90.0)) * exp(-age * 11.0)
                        sum += sin(2.0 * PI * freq * age) * env
                    }
                }
                pcm[i] = (sum * vol * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes((totalSamples * 2).coerceAtLeast(2048))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            runCatching {
                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(((totalSamples.toFloat() / sampleRate) * 1000).toLong() + 80)
                track.stop()
                track.release()
            }
        }
    }
}
