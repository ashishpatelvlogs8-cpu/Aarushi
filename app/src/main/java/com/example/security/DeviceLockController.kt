package com.example.security

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

enum class ScreenLockOutcome {
    SYSTEM_SCREEN_LOCKED,
    APP_LOCKDOWN_ONLY,
}

class DeviceLockController(private val context: Context) {

    private val devicePolicyManager: DevicePolicyManager? =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    val adminComponentName: ComponentName =
        ComponentName(context, ArushiDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(): Boolean {
        return runCatching {
            devicePolicyManager?.isAdminActive(adminComponentName) == true
        }.getOrDefault(false)
    }

    fun buildActivateAdminIntent(explanation: String): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponentName)
            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, explanation)
        }
    }

    fun lockDeviceScreen(): ScreenLockOutcome {
        val dpm = devicePolicyManager
        if (dpm != null && isDeviceAdminActive()) {
            val locked = runCatching {
                dpm.lockNow()
                true
            }.getOrDefault(false)
            if (locked) {
                return ScreenLockOutcome.SYSTEM_SCREEN_LOCKED
            }
        }
        return ScreenLockOutcome.APP_LOCKDOWN_ONLY
    }
}
