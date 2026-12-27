package com.example.security

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

sealed interface AudioCaptureResult {
    data class Captured(val samples: ShortArray) : AudioCaptureResult
    data object PermissionMissing : AudioCaptureResult
    data object HardwareUnavailable : AudioCaptureResult
}

class VoiceAudioRecorder {

    @SuppressLint("MissingPermission")
    suspend fun recordVoiceSample(
        durationMs: Long = 2_400L,
        onLevelUpdate: (rmsNormalized: Float, progress: Float) -> Unit,
    ): AudioCaptureResult = withContext(Dispatchers.IO) {
        val sampleRate = VoiceBiometricMatcher.SAMPLE_RATE_HZ
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufBytes == AudioRecord.ERROR || minBufBytes == AudioRecord.ERROR_BAD_VALUE) {
            return@withContext AudioCaptureResult.HardwareUnavailable
        }

        val targetSamples = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(sampleRate)
        val bufferShorts = (minBufBytes / 2).coerceAtLeast(1024)
        val captured = ShortArray(targetSamples)

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferShorts * 4,
            )
        } catch (_: SecurityException) {
            return@withContext AudioCaptureResult.PermissionMissing
        } catch (_: Exception) {
            return@withContext AudioCaptureResult.HardwareUnavailable
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return@withContext AudioCaptureResult.HardwareUnavailable
        }

        var collected = 0
        try {
            recorder.startRecording()
            val chunk = ShortArray(bufferShorts)
            val jobContext = currentCoroutineContext()
            while (jobContext.isActive && collected < targetSamples) {
                val toRead = minOf(chunk.size, targetSamples - collected)
                val read = recorder.read(chunk, 0, toRead)
                if (read < 0) {
                    break
                }
                if (read > 0) {
                    System.arraycopy(chunk, 0, captured, collected, read)
                    collected += read
                    val rms = computeNormalizedRms(chunk, read)
                    val progress = (collected.toFloat() / targetSamples).coerceIn(0f, 1f)
                    onLevelUpdate(rms, progress)
                }
            }
        } catch (_: SecurityException) {
            return@withContext AudioCaptureResult.PermissionMissing
        } catch (_: Exception) {
            return@withContext AudioCaptureResult.HardwareUnavailable
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            onLevelUpdate(0f, 1f)
        }

        if (collected <= 0) {
            AudioCaptureResult.HardwareUnavailable
        } else {
            AudioCaptureResult.Captured(captured.copyOf(collected))
        }
    }

    private fun computeNormalizedRms(buffer: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = buffer[i] / 32768.0
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count).toFloat()
        return (rms * 5.2f).coerceIn(0f, 1f)
    }
}
