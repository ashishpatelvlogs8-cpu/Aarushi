package com.example.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.sqrt

/**
 * Monitors live microphone RMS amplitude solely in RAM to drive Voice Room speaking
 * indicators. Audio samples are discarded immediately and never recorded or written
 * to disk or uploaded to any server.
 */
object LiveAudioLevelMonitor {
    private const val SAMPLE_RATE_HZ = 16_000

    @SuppressLint("MissingPermission")
    fun observeLiveAmplitude(): Flow<Double> = flow {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            emit(0.0)
            return@flow
        }
        val bufferSize = maxOf(minBuf, 2048)
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
        }.getOrNull() ?: run {
            emit(0.0)
            return@flow
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            emit(0.0)
            return@flow
        }

        val samples = ShortArray(1024)
        try {
            recorder.startRecording()
            while (currentCoroutineContext().isActive) {
                val read = recorder.read(samples, 0, samples.size)
                if (read > 0) {
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val norm = samples[i] / 32768.0
                        sumSq += norm * norm
                    }
                    val rms = sqrt(sumSq / read)
                    val level = (rms * 5.0).coerceIn(0.0, 1.0)
                    emit(level)
                }
                delay(180L)
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
    }.flowOn(Dispatchers.IO)
}
