package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.ComebackApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppBlockActivity : ComponentActivity() {

    private var blockedPkg: String = ""

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_DISMISS_IF_INACTIVE) {
                checkAndDismissIfLockEnded()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })

        val taskName = intent?.getStringExtra(EXTRA_TASK_NAME) ?: "রুটিন"
        val endTime = intent?.getStringExtra(EXTRA_END_TIME) ?: ""
        blockedPkg = intent?.getStringExtra(EXTRA_BLOCKED_PKG) ?: ""

        try {
            val filter = IntentFilter(ACTION_DISMISS_IF_INACTIVE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(dismissReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(dismissReceiver, filter)
            }
        } catch (_: Throwable) {
        }

        // Auto-dismiss immediately if lock is already inactive
        checkAndDismissIfLockEnded()

        setContent {
            val cream = Color(0xFFF6F2E9)
            val ink = Color(0xFF1B2B25)
            val red = Color(0xFFB3402F)
            val muted = Color(0xFF4F5C55)

            // Periodically verify lock is still active and auto-dismiss when it ends
            LaunchedEffect(Unit) {
                val app = applicationContext as? ComebackApp
                while (true) {
                    delay(1000L)
                    try {
                        app?.repo?.refreshLockSnapshot()
                    } catch (_: Throwable) {
                    }
                    val snap = LockSnapshotHolder.get()
                    val stillBlocked = if (blockedPkg.isNotEmpty()) {
                        blockedPkg in snap.blockedPackages
                    } else {
                        snap.blockedPackages.isNotEmpty()
                    }
                    if (!stillBlocked) {
                        finish()
                        break
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cream)
                    .statusBarsPadding()
            ) {
                IconButton(
                    onClick = { goHome() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "বন্ধ করুন",
                        tint = ink
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .background(red.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "লক চালু",
                            tint = red,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "COMEBACK",
                        color = Color(0xFF1F5C4A),
                        fontSize = 12.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(12.dp))
                    val msg = if (endTime.isNotEmpty()) {
                        "এখন $taskName-এর লক চলছে, শেষ হবে $endTime"
                    } else {
                        "এখন $taskName-এর লক চলছে"
                    }
                    Text(
                        text = msg,
                        color = ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "লকের সময় শেষ হলে এই অ্যাপটি আবার ব্যবহার করা যাবে।",
                        color = muted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(36.dp))
                    Button(
                        onClick = { goHome() },
                        colors = ButtonDefaults.buttonColors(containerColor = red, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "হোমে যান",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { finish() }) {
                        Text(text = "বন্ধ করুন", color = muted, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkAndDismissIfLockEnded()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(dismissReceiver)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    private fun checkAndDismissIfLockEnded() {
        val app = applicationContext as? ComebackApp ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                app.repo.refreshLockSnapshot()
                val snap = LockSnapshotHolder.get()
                val stillBlocked = if (blockedPkg.isNotEmpty()) {
                    blockedPkg in snap.blockedPackages
                } else {
                    snap.blockedPackages.isNotEmpty()
                }
                if (!stillBlocked) {
                    runOnUiThread { finish() }
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun goHome() {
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

    companion object {
        const val EXTRA_TASK_NAME = "extra_task_name"
        const val EXTRA_END_TIME = "extra_end_time"
        const val EXTRA_BLOCKED_PKG = "extra_blocked_pkg"
        const val ACTION_DISMISS_IF_INACTIVE = "com.example.action.DISMISS_BLOCK_IF_INACTIVE"
    }
}
