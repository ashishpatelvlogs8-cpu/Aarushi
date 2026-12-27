package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.sqrt

object VoiceActivityPolicy {
    const val SAMPLE_RATE_HZ = 16_000
    const val FRAME_SAMPLES = 320 // 20ms @ 16kHz
    const val REQUIRED_CONSECUTIVE_SPEECH_FRAMES = 4
    const val INITIAL_NOISE_FLOOR_RMS = 160.0
    const val MIN_SPEECH_RMS = 280.0
    const val SNR_MULTIPLIER = 2.6
    const val MAX_ADAPTIVE_NOISE_FLOOR = 950.0
    const val WARMUP_FRAMES = 3

    fun computeRms(samples: ShortArray, count: Int): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        val limit = count.coerceAtMost(samples.size)
        for (i in 0 until limit) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / limit)
    }

    class Tracker(
        private var noiseFloorRms: Double = INITIAL_NOISE_FLOOR_RMS,
        private val requiredSpeechFrames: Int = REQUIRED_CONSECUTIVE_SPEECH_FRAMES,
        private val warmupFrames: Int = WARMUP_FRAMES,
    ) {
        private var seenFrames: Int = 0
        private var consecutiveSpeechFrames: Int = 0

        fun currentNoiseFloor(): Double = noiseFloorRms

        fun reset() {
            noiseFloorRms = INITIAL_NOISE_FLOOR_RMS
            seenFrames = 0
            consecutiveSpeechFrames = 0
        }

        fun processFrame(samples: ShortArray, count: Int): Boolean {
            if (count <= 0) return false
            val rms = computeRms(samples, count)
            seenFrames += 1

            if (seenFrames <= warmupFrames) {
                noiseFloorRms = (noiseFloorRms * 0.7 + rms * 0.3).coerceIn(60.0, MAX_ADAPTIVE_NOISE_FLOOR)
                return false
            }

            val threshold = max(MIN_SPEECH_RMS, noiseFloorRms * SNR_MULTIPLIER)
            if (rms >= threshold) {
                consecutiveSpeechFrames += 1
                if (consecutiveSpeechFrames >= requiredSpeechFrames) {
                    consecutiveSpeechFrames = 0
                    return true
                }
            } else {
                consecutiveSpeechFrames = 0
                noiseFloorRms = (noiseFloorRms * 0.94 + rms * 0.06).coerceIn(50.0, MAX_ADAPTIVE_NOISE_FLOOR)
            }
            return false
        }
    }
}

/**
 * Lightweight AudioRecord-based Voice Activity Detector (VAD) gate.
 * Keeps background listening silent and battery-friendly until human speech energy is detected,
 * avoiding continuous SpeechRecognizer polling loops and earcon beeps.
 */
class AudioRecordVadMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    @Volatile
    private var workerThread: Thread? = null

    fun isRunning(): Boolean = running.get()

    @SuppressLint("MissingPermission")
    fun start(
        onSpeechDetected: () -> Unit,
        onFallbackToContinuous: () -> Unit,
    ) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post { onFallbackToContinuous() }
            return
        }
        if (running.getAndSet(true)) return

        val thread = Thread {
            var recorder: AudioRecord? = null
            var speechTriggered = false
            var hardwareFailed = false
            try {
                val minBuffer = AudioRecord.getMinBufferSize(
                    VoiceActivityPolicy.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuffer <= 0) {
                    hardwareFailed = true
                    return@Thread
                }
                val bufferBytes = max(minBuffer, VoiceActivityPolicy.FRAME_SAMPLES * 2 * 4)
                val created = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        VoiceActivityPolicy.SAMPLE_RATE_HZ,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferBytes,
                    )
                }.getOrNull() ?: runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        VoiceActivityPolicy.SAMPLE_RATE_HZ,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferBytes,
                    )
                }.getOrNull()

                if (created == null || created.state != AudioRecord.STATE_INITIALIZED) {
                    runCatching { created?.release() }
                    hardwareFailed = true
                    return@Thread
                }
                recorder = created
                val started = runCatching { created.startRecording() }.isSuccess
                if (!started || created.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    hardwareFailed = true
                    return@Thread
                }

                val frame = ShortArray(VoiceActivityPolicy.FRAME_SAMPLES)
                val tracker = VoiceActivityPolicy.Tracker()
                var consecutiveReadErrors = 0

                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val read = created.read(frame, 0, frame.size)
                    if (read < 0) {
                        consecutiveReadErrors += 1
                        if (consecutiveReadErrors >= 5) {
                            hardwareFailed = true
                            break
                        }
                        continue
                    }
                    consecutiveReadErrors = 0
                    if (tracker.processFrame(frame, read)) {
                        speechTriggered = true
                        break
                    }
                }
            } catch (_: Throwable) {
                hardwareFailed = true
            } finally {
                running.set(false)
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                if (speechTriggered) {
                    mainHandler.post { onSpeechDetected() }
                } else if (hardwareFailed) {
                    mainHandler.post { onFallbackToContinuous() }
                }
            }
        }.apply {
            name = "ArushiVadThread"
            isDaemon = true
        }
        workerThread = thread
        thread.start()
    }

    fun stop() {
        val wasRunning = running.getAndSet(false)
        val thread = workerThread
        workerThread = null
        if (wasRunning && thread != null && thread != Thread.currentThread()) {
            thread.interrupt()
            runCatching { thread.join(220L) }
        }
    }
}
