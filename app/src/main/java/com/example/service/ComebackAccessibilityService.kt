package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.ComebackApp
import com.example.data.db.EventMetricType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ComebackAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var lastBlockedPkg: String = ""
    @Volatile
    private var lastBlockedAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        try {
            val app = applicationContext as? ComebackApp
            app?.logger?.log("Accessibility", "Service connected")
            serviceScope.launch {
                try {
                    app?.repo?.refreshLockSnapshot()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
            val pkg = event.packageName?.toString() ?: return
            if (pkg == packageName || pkg == "com.android.systemui") return

            val snap = LockSnapshotHolder.get()
            if (!snap.initialized) {
                val app = applicationContext as? ComebackApp
                if (app != null) {
                    serviceScope.launch {
                        try {
                            app.repo.refreshLockSnapshot()
                        } catch (_: Throwable) {
                        }
                    }
                }
                return
            }

            val info = snap.getActiveBlockInfo(pkg, snap.language)
            if (info != null) {
                val now = System.currentTimeMillis()
                if (pkg == lastBlockedPkg && now - lastBlockedAtMs < 1200L) return
                lastBlockedPkg = pkg
                lastBlockedAtMs = now
                triggerBlock(pkg, info.first, info.second)
            }
        } catch (t: Throwable) {
            try {
                (applicationContext as? ComebackApp)?.logger?.log("Accessibility", "Event error: ${t.message}")
            } catch (_: Throwable) {
            }
        }
    }

    private fun triggerBlock(pkg: String, taskName: String, endTimeText: String) {
        try {
            MediaPauseHelper.pauseMediaForLockedPackage(this, pkg)
            performGlobalAction(GLOBAL_ACTION_HOME)

            val intent = Intent(this, AppBlockActivity::class.java).apply {
                putExtra(AppBlockActivity.EXTRA_TASK_NAME, taskName)
                putExtra(AppBlockActivity.EXTRA_END_TIME, endTimeText)
                putExtra(AppBlockActivity.EXTRA_BLOCKED_PKG, pkg)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            startActivity(intent)

            val app = applicationContext as? ComebackApp
            app?.logger?.log("Blocker", "Blocked $pkg ($taskName until $endTimeText)")
            if (app != null) {
                serviceScope.launch {
                    try {
                        app.repo.recordMetric(EventMetricType.BLOCK_EVENT, pkg, 1L)
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (t: Throwable) {
            try {
                (applicationContext as? ComebackApp)?.logger?.log("Blocker", "Block launch failed: ${t.message}")
            } catch (_: Throwable) {
            }
        }
    }

    override fun onInterrupt() {
        try {
            (applicationContext as? ComebackApp)?.logger?.log("Accessibility", "Service interrupted")
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            (applicationContext as? ComebackApp)?.logger?.log("Accessibility", "Service destroyed")
        } catch (_: Throwable) {
        }
    }
}
