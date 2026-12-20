package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.example.ComebackApp
import com.example.core.NotificationHelper
import com.example.core.PermissionManager
import com.example.core.UsageStatsHelper
import com.example.data.db.EventMetricType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class ComebackForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mainLoopJob: Job? = null
    private var vibrator: Vibrator? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isVibratingNow = false
    private var isFajrPlayingNow = false
    private var lastFallbackBlockedPkg = ""
    private var lastFallbackBlockedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC_STATE
        if (action == ACTION_STOP_ALERT) {
            stopVibrationHardware()
            stopFajrAudio()
        }

        val notification = NotificationHelper.buildForegroundServiceNotification(
            this,
            "Comeback সক্রিয়",
            "ফোকাস লক বা অ্যালার্ম চালু আছে"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_FGS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_FGS, notification)
        }

        startMonitorLoopIfNeeded()
        return START_STICKY
    }

    private fun startMonitorLoopIfNeeded() {
        if (mainLoopJob?.isActive == true) return
        mainLoopJob = scope.launch {
            val app = applicationContext as ComebackApp
            while (isActive) {
                try {
                    app.repo.refreshLockSnapshot()
                    val prefs = app.prefsRepo.getSnapshot()
                    val now = System.currentTimeMillis()
                    val snap = LockSnapshotHolder.get()
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    val screenInteractive = pm.isInteractive

                    // 1. Check active vibration cycle (ONLY fires hardware/screen when screen is OFF)
                    var vibrationNeeded = false
                    if (prefs.activeVibrationPhase != "IDLE" && prefs.activeVibrationTaskId > 0L) {
                        if (now >= prefs.activeVibrationWindowEndMillis) {
                            app.prefsRepo.clearVibrationCycle()
                            stopVibrationHardware()
                        } else {
                            vibrationNeeded = true
                            when (prefs.activeVibrationPhase) {
                                "VIBRATING" -> {
                                    if (now >= prefs.activeVibrationNextPhaseMillis) {
                                        stopVibrationHardware()
                                        app.prefsRepo.setVibrationCycleState(
                                            prefs.activeVibrationTaskId,
                                            prefs.activeVibrationTaskName,
                                            prefs.activeVibrationWindowEndMillis,
                                            "PAUSED",
                                            now + 5 * 60_000L
                                        )
                                        ChainedAlarmScheduler.scheduleNextChainedAlarm(this@ComebackForegroundService)
                                    } else {
                                        startVibrationHardware()
                                    }
                                }

                                "PAUSED" -> {
                                    stopVibrationHardware()
                                    if (now >= prefs.activeVibrationNextPhaseMillis) {
                                        if (!screenInteractive) {
                                            // Screen is OFF -> wake and run 1-minute vibration cycle
                                            app.prefsRepo.setVibrationCycleState(
                                                prefs.activeVibrationTaskId,
                                                prefs.activeVibrationTaskName,
                                                prefs.activeVibrationWindowEndMillis,
                                                "VIBRATING",
                                                now + 60_000L
                                            )
                                            acquireBriefWakeLock(pm)
                                            NotificationHelper.postTaskStartNotification(
                                                this@ComebackForegroundService,
                                                prefs.activeVibrationTaskId,
                                                prefs.activeVibrationTaskName,
                                                "চলমান",
                                                true
                                            )
                                            launchVibrationScreen(
                                                prefs.activeVibrationTaskId,
                                                prefs.activeVibrationTaskName
                                            )
                                            startVibrationHardware()
                                            app.logger.log("Vibration", "Repeat started (screen off): ${prefs.activeVibrationTaskName}")
                                        } else {
                                            // Screen is ON -> skip this cycle, re-check in 5 minutes
                                            app.prefsRepo.setVibrationCycleState(
                                                prefs.activeVibrationTaskId,
                                                prefs.activeVibrationTaskName,
                                                prefs.activeVibrationWindowEndMillis,
                                                "PAUSED",
                                                now + 5 * 60_000L
                                            )
                                            app.logger.log("Vibration", "Skipped repeat (screen on): ${prefs.activeVibrationTaskName}")
                                        }
                                        ChainedAlarmScheduler.scheduleNextChainedAlarm(this@ComebackForegroundService)
                                    }
                                }
                            }
                        }
                    } else {
                        stopVibrationHardware()
                    }

                    // 2. Check active Fajr alarm
                    var fajrNeeded = false
                    if (prefs.activeFajrAlarmActive) {
                        fajrNeeded = true
                        if (!isFajrPlayingNow) {
                            startFajrRisingAudio()
                        }
                    } else {
                        stopFajrAudio()
                    }

                    // 3. Check active app locks live against current clock
                    val today = LocalDate.now().toEpochDay()
                    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
                    val blockedNow = snap.computeBlockedPackagesAt(now, today, nowMin)
                    val lockActiveNow = blockedNow.isNotEmpty()
                    val keepAliveForTodayLocks = snap.hasAnyLockToday

                    if (lockActiveNow) {
                        val fgPkg = UsageStatsHelper.getCurrentForegroundPackage(this@ComebackForegroundService)
                        val accessibilityOn = PermissionManager.isAccessibilityEnabled(this@ComebackForegroundService)
                        if (fgPkg != null && fgPkg in blockedNow) {
                            if (!accessibilityOn || (now - lastFallbackBlockedAt > 2500L)) {
                                if (fgPkg != lastFallbackBlockedPkg || now - lastFallbackBlockedAt > 1500L) {
                                    lastFallbackBlockedPkg = fgPkg
                                    lastFallbackBlockedAt = now
                                    val info = snap.computeBlockedInfoAt(
                                        fgPkg,
                                        prefs.language,
                                        now,
                                        today,
                                        nowMin
                                    ) ?: ("রুটিন" to "")
                                    MediaPauseHelper.pauseMediaForLockedPackage(this@ComebackForegroundService, fgPkg)
                                    val home = Intent(Intent.ACTION_MAIN).apply {
                                        addCategory(Intent.CATEGORY_HOME)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    startActivity(home)
                                    val blockIntent = Intent(this@ComebackForegroundService, AppBlockActivity::class.java).apply {
                                        putExtra(AppBlockActivity.EXTRA_TASK_NAME, info.first)
                                        putExtra(AppBlockActivity.EXTRA_END_TIME, info.second)
                                        putExtra(AppBlockActivity.EXTRA_BLOCKED_PKG, fgPkg)
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        )
                                    }
                                    startActivity(blockIntent)
                                    app.repo.recordMetric(EventMetricType.BLOCK_EVENT, fgPkg, 1L)
                                    app.logger.log("Blocker", "Fallback blocked $fgPkg (${info.first})")
                                }
                            }
                        }
                    }

                    if (!vibrationNeeded && !fajrNeeded && !lockActiveNow && !keepAliveForTodayLocks) {
                        app.logger.log("FGS", "Idle — stopping ComebackForegroundService")
                        stopSelf()
                        break
                    }

                    val sleepMs = if (lockActiveNow && !PermissionManager.isAccessibilityEnabled(this@ComebackForegroundService)) {
                        1000L
                    } else if (lockActiveNow || vibrationNeeded || fajrNeeded) {
                        2000L
                    } else {
                        15_000L
                    }
                    delay(sleepMs)
                } catch (t: Throwable) {
                    app.logger.log("FGS", "Loop error: ${t.message}")
                    delay(5000L)
                }
            }
        }
    }

    private fun acquireBriefWakeLock(pm: PowerManager) {
        try {
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "Comeback:FocusVibrationWake"
            )
            wl.acquire(10_000L)
        } catch (_: Throwable) {
        }
    }

    private fun launchVibrationScreen(taskId: Long, taskName: String) {
        try {
            val intent = Intent(this, VibrationAlertActivity::class.java).apply {
                putExtra(VibrationAlertActivity.EXTRA_MODE, VibrationAlertActivity.MODE_VIBRATION)
                putExtra(VibrationAlertActivity.EXTRA_TITLE, taskName)
                putExtra(VibrationAlertActivity.EXTRA_TASK_ID, taskId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private fun startVibrationHardware() {
        if (isVibratingNow) return
        try {
            val v = vibrator ?: return
            val pattern = longArrayOf(0, 700, 300)
            val amplitudes = intArrayOf(0, 255, 0)
            v.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, 0))
            isVibratingNow = true
        } catch (_: Throwable) {
        }
    }

    private fun stopVibrationHardware() {
        if (!isVibratingNow) return
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {
        }
        isVibratingNow = false
    }

    private fun startFajrRisingAudio() {
        if (isFajrPlayingNow) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@ComebackForegroundService, uri)
                isLooping = true
                setVolume(0.15f, 0.15f)
                prepare()
                start()
            }
            mediaPlayer = mp
            isFajrPlayingNow = true
            scope.launch {
                for (step in 2..10) {
                    delay(2000L)
                    if (!isFajrPlayingNow) break
                    val vol = (step / 10f).coerceIn(0.15f, 1.0f)
                    try {
                        mediaPlayer?.setVolume(vol, vol)
                    } catch (_: Throwable) {
                        break
                    }
                }
            }
        } catch (_: Throwable) {
            isFajrPlayingNow = false
        }
    }

    private fun stopFajrAudio() {
        isFajrPlayingNow = false
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null
    }

    override fun onDestroy() {
        stopVibrationHardware()
        stopFajrAudio()
        mainLoopJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC_STATE = "com.example.action.SYNC_STATE"
        const val ACTION_STOP_ALERT = "com.example.action.STOP_ALERT"

        fun start(context: Context, action: String = ACTION_SYNC_STATE) {
            try {
                val intent = Intent(context, ComebackForegroundService::class.java).apply {
                    this.action = action
                }
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
            }
        }
    }
}
