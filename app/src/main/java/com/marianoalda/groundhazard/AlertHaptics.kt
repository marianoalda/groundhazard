package com.marianoalda.groundhazard

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class AlertHaptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        val mgr = context.getSystemService(VibratorManager::class.java)
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastAlertMs: Long = 0L

    fun pulseIfNeeded(nowMs: Long = System.currentTimeMillis(), cooldownMs: Long = 700L): Boolean {
        if (nowMs - lastAlertMs < cooldownMs) return false
        lastAlertMs = nowMs
        val v = vibrator ?: return false
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(60)
        }
        return true
    }
}
