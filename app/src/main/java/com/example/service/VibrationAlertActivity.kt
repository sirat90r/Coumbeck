package com.example.service

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.ComebackApp
import com.example.core.AppStrings
import com.example.core.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class VibrationAlertActivity : ComponentActivity() {

    private var alertMode: String = MODE_VIBRATION
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "Comeback:VibrationScreenWake"
            ).also { it.acquire(15_000L) }
        } catch (_: Throwable) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                km.requestDismissKeyguard(this, null)
            } catch (_: Throwable) {
            }
        }

        alertMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_VIBRATION
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "কাজের সময়"

        checkAndDismissIfCycleEnded()

        setContent {
            // Auto-dismiss if the vibration cycle or Fajr alarm ended externally
            LaunchedEffect(Unit) {
                val app = applicationContext as? ComebackApp
                while (true) {
                    delay(1000L)
                    if (app != null && !isCycleStillActive(app)) {
                        finish()
                        break
                    }
                }
            }

            HoldToStopScreen(
                mode = alertMode,
                title = title,
                onConfirmedStop = {
                    val app = applicationContext as ComebackApp
                    CoroutineScope(Dispatchers.IO).launch {
                        if (alertMode == MODE_FAJR) {
                            app.prefsRepo.setFajrAlarmState(false, 0, 0L)
                            NotificationHelper.cancelFajrNotification(this@VibrationAlertActivity)
                        } else {
                            val prefs = app.prefsRepo.getSnapshot()
                            if (prefs.activeVibrationTaskId > 0L && System.currentTimeMillis() < prefs.activeVibrationWindowEndMillis) {
                                app.prefsRepo.setVibrationCycleState(
                                    prefs.activeVibrationTaskId,
                                    prefs.activeVibrationTaskName,
                                    prefs.activeVibrationWindowEndMillis,
                                    "PAUSED",
                                    System.currentTimeMillis() + 5 * 60_000L
                                )
                            } else {
                                app.prefsRepo.clearVibrationCycle()
                            }
                        }
                        ComebackForegroundService.start(
                            this@VibrationAlertActivity,
                            ComebackForegroundService.ACTION_STOP_ALERT
                        )
                        ChainedAlarmScheduler.scheduleNextChainedAlarm(this@VibrationAlertActivity)
                    }
                    finish()
                },
                onCloseGoHome = {
                    try {
                        val home = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(home)
                    } catch (_: Throwable) {
                    }
                    finish()
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        checkAndDismissIfCycleEnded()
    }

    override fun onDestroy() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {
        }
        wakeLock = null
        super.onDestroy()
    }

    private fun checkAndDismissIfCycleEnded() {
        val app = applicationContext as? ComebackApp ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            if (!isCycleStillActive(app)) {
                runOnUiThread { finish() }
            }
        }
    }

    private suspend fun isCycleStillActive(app: ComebackApp): Boolean {
        return try {
            val prefs = app.prefsRepo.getSnapshot()
            val now = System.currentTimeMillis()
            if (alertMode == MODE_FAJR) {
                prefs.activeFajrAlarmActive
            } else {
                prefs.activeVibrationPhase != "IDLE" && now < prefs.activeVibrationWindowEndMillis
            }
        } catch (_: Throwable) {
            true
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val MODE_VIBRATION = "vibration"
        const val MODE_FAJR = "fajr"
    }
}

@Composable
private fun HoldToStopScreen(
    mode: String,
    title: String,
    onConfirmedStop: () -> Unit,
    onCloseGoHome: () -> Unit
) {
    val bg = Color(0xFF14201B)
    val gold = Color(0xFFC8963E)
    val red = Color(0xFFB3402F)

    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var completed by remember { mutableStateOf(false) }

    LaunchedEffect(isHolding) {
        if (isHolding && !completed) {
            val totalMs = 10_000L
            val startMs = System.currentTimeMillis()
            while (isHolding) {
                val elapsed = System.currentTimeMillis() - startMs
                progress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
                if (elapsed >= totalMs) {
                    completed = true
                    onConfirmedStop()
                    break
                }
                delay(50L)
            }
        } else if (!completed) {
            progress = 0f
        }
    }

    val secondsLeft = ((1f - progress) * 10f).toInt().coerceIn(0, 10)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IconButton(
            onClick = onCloseGoHome,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "বন্ধ করুন",
                tint = Color(0xFFF6F2E9)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "COMEBACK",
                color = gold,
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (mode == VibrationAlertActivity.MODE_FAJR) "ফজরের নামাজের সময়" else title,
                color = Color(0xFFF6F2E9),
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (mode == VibrationAlertActivity.MODE_FAJR) title else "১০ সেকেন্ড চেপে ধরে রাখুন",
                color = if (mode == VibrationAlertActivity.MODE_FAJR) Color(0xFFB9B3A4) else gold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(38.dp))

            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isHolding = true
                                tryAwaitRelease()
                                isHolding = false
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(color = Color(0xFF23352D))
                    drawArc(
                        color = if (mode == VibrationAlertActivity.MODE_FAJR) gold else red,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isHolding) AppStrings.digits(secondsLeft) else "১০ সেকেন্ড",
                        color = Color.White,
                        fontSize = if (isHolding) 42.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "চেপে ধরে রাখুন",
                        color = Color(0xFFE3DDCF),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = if (mode == VibrationAlertActivity.MODE_FAJR) {
                    "বন্ধ না করলে প্রতি ৫ মিনিটে আবার অ্যালার্ম বাজবে"
                } else {
                    "আগে ছেড়ে দিলে শূন্য থেকে শুরু হবে। টিক না দেওয়া পর্যন্ত ৫ মিনিট পর পর ভাইব্রেশন হবে।"
                },
                color = Color(0xFF9EA8A2),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onCloseGoHome) {
                Text(
                    text = "হোমে যান / বন্ধ করুন",
                    color = Color(0xFFE3DDCF),
                    fontSize = 14.sp
                )
            }
        }
    }
}
