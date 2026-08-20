package com.example.lovyn.util

import android.content.Context
import android.os.PowerManager

class ProximityController(context: Context) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    init {
        if (powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            wakeLock = powerManager.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "Lovyn:ProximitySensor")
        }
    }

    fun acquire() {
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire()
        }
    }

    fun release() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }
}
