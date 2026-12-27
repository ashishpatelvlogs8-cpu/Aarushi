package com.example.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

class IncomingCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                @Suppress("DEPRECATION")
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                val pendingResult = goAsync()
                IncomingCallVoicePlayer.onPhoneStateRinging(
                    context = context.applicationContext,
                    phoneNumber = incomingNumber,
                    pendingResult = pendingResult,
                )
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                IncomingCallVoicePlayer.onCallStateEndedOrAnswered(
                    context = context.applicationContext,
                    isIdle = false,
                )
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                IncomingCallVoicePlayer.onCallStateEndedOrAnswered(
                    context = context.applicationContext,
                    isIdle = true,
                )
            }
        }
    }
}
