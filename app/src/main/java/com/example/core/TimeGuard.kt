package com.example.core

import android.os.SystemClock
import com.example.data.prefs.UserPreferencesRepository

object TimeGuard {
    /**
     * Checks if the phone's wall clock was moved backwards relative to elapsedRealtime.
     * Returns true if backward manipulation > 2 minutes is detected.
     */
    suspend fun checkAndAnchorClock(prefsRepo: UserPreferencesRepository): Boolean {
        val prefs = prefsRepo.getSnapshot()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        if (prefs.lastKnownWallMillis <= 0L || prefs.lastKnownElapsedMillis <= 0L) {
            prefsRepo.updateClockAnchor(nowWall, nowElapsed, false)
            return false
        }

        val elapsedDelta = nowElapsed - prefs.lastKnownElapsedMillis
        // Device didn't reboot (elapsedRealtime increased)
        val backwardDetected = if (elapsedDelta >= 0L) {
            val expectedMinWall = prefs.lastKnownWallMillis + elapsedDelta - 120_000L
            nowWall < expectedMinWall
        } else {
            // Device rebooted: still guard against obvious backward date jump (> 2 min earlier than last known wall)
            nowWall < (prefs.lastKnownWallMillis - 120_000L)
        }

        if (backwardDetected) {
            prefsRepo.updateClockAnchor(prefs.lastKnownWallMillis, nowElapsed, true)
            return true
        }

        prefsRepo.updateClockAnchor(nowWall, nowElapsed, prefs.clockTamperWarning)
        return prefs.clockTamperWarning
    }
}
