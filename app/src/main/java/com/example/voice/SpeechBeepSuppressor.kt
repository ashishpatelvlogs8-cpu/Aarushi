package com.example.voice

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * Briefly suppresses Android SpeechRecognizer start/stop earcon ("tu-tu") beeps
 * across recognizer transitions without disturbing user-muted streams or TTS playback.
 */
class SpeechBeepSuppressor(context: Context) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mutedStreams = LinkedHashSet<Int>()

    private val autoRestoreRunnable = Runnable {
        restoreNow()
    }

    fun suppressForTransition(windowMs: Long = 750L) {
        val manager = audioManager ?: return
        runOnMain {
            mainHandler.removeCallbacks(autoRestoreRunnable)
            for (stream in TARGET_STREAMS) {
                if (stream in mutedStreams) continue
                val alreadyMuted = runCatching { manager.isStreamMute(stream) }.getOrDefault(false)
                if (!alreadyMuted) {
                    val result = runCatching {
                        manager.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    }
                    if (result.isSuccess) {
                        mutedStreams.add(stream)
                    }
                }
            }
            mainHandler.postDelayed(autoRestoreRunnable, windowMs.coerceIn(200L, 1_500L))
        }
    }

    fun scheduleRestoreAfterReady(delayMs: Long = 160L) {
        if (mutedStreams.isEmpty()) return
        runOnMain {
            mainHandler.removeCallbacks(autoRestoreRunnable)
            mainHandler.postDelayed(autoRestoreRunnable, delayMs.coerceIn(50L, 600L))
        }
    }

    fun restoreNow() {
        val manager = audioManager ?: return
        runOnMain {
            mainHandler.removeCallbacks(autoRestoreRunnable)
            if (mutedStreams.isEmpty()) return@runOnMain
            val toRestore = mutedStreams.toList()
            mutedStreams.clear()
            for (stream in toRestore) {
                runCatching {
                    manager.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
                }
            }
        }
    }

    fun release() {
        restoreNow()
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private val TARGET_STREAMS = intArrayOf(
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_SYSTEM,
        )
    }
}
