package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.prefs.UserPrefs
import com.example.service.ComebackAccessibilityService
import com.example.service.ComebackNotificationListenerService

enum class PermissionStepId {
    NOTIFICATIONS,
    EXACT_ALARMS,
    BATTERY_OPTIMIZATION,
    OVERLAY,
    USAGE_ACCESS,
    ACCESSIBILITY,
    NOTIFICATION_LISTENER,
    FULL_SCREEN_INTENT,
    VENDOR_GUIDE
}

data class PermissionStatusItem(
    val id: PermissionStepId,
    val titleBn: String,
    val titleEn: String,
    val descBn: String,
    val descEn: String,
    val isGranted: Boolean,
    val isManualVendorStep: Boolean = false
)

object PermissionManager {

    fun isVivoOrIqoo(): Boolean {
        val m = (Build.MANUFACTURER ?: "").lowercase()
        val b = (Build.BRAND ?: "").lowercase()
        return m.contains("vivo") || m.contains("iqoo") || b.contains("vivo") || b.contains("iqoo")
    }

    fun isNotificationGranted(context: Context): Boolean {
        val nmCompat = NotificationManagerCompat.from(context)
        if (!nmCompat.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) return false
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val importantChannels = listOf(
            NotificationHelper.CHANNEL_TASKS,
            NotificationHelper.CHANNEL_PRAYERS,
            NotificationHelper.CHANNEL_FAJR,
            NotificationHelper.CHANNEL_VIBRATION
        )
        for (chId in importantChannels) {
            val ch = nm.getNotificationChannel(chId)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) {
                return false
            }
        }
        return true
    }

    fun isExactAlarmGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isOverlayGranted(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isUsageAccessGranted(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun matchesComponentEntry(enabledRaw: String, expected: ComponentName): Boolean {
        val full = expected.flattenToString().lowercase()
        val short = expected.flattenToShortString().lowercase()
        return enabledRaw.split(':').any { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@any false
            val lower = trimmed.lowercase()
            if (lower == full || lower == short) return@any true
            val parsed = ComponentName.unflattenFromString(trimmed)
            parsed != null &&
                parsed.packageName.equals(expected.packageName, ignoreCase = true) &&
                parsed.className.equals(expected.className, ignoreCase = true)
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        return try {
            val expectedComponent = ComponentName(context, ComebackAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            matchesComponentEntry(enabledServices, expectedComponent)
        } catch (_: Throwable) {
            false
        }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return try {
            val pkgSet = NotificationManagerCompat.getEnabledListenerPackages(context)
            if (pkgSet.contains(context.packageName)) return true
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val expected = ComponentName(context, ComebackNotificationListenerService::class.java)
            matchesComponentEntry(flat, expected)
        } catch (_: Throwable) {
            false
        }
    }

    fun isFullScreenIntentGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun areVivoStepsDone(prefs: UserPrefs): Boolean {
        return prefs.vivoAutostartDone &&
            prefs.vivoBgPowerDone &&
            prefs.vivoBgPopupDone &&
            prefs.vivoRecentLockDone &&
            prefs.vivoPowerModeDone
    }

    fun getAllStatuses(context: Context, prefs: UserPrefs): List<PermissionStatusItem> {
        val vivoDone = areVivoStepsDone(prefs)
        val vendorDescBn = if (isVivoOrIqoo()) {
            "Vivo Funtouch OS-এ ব্যাকগ্রাউন্ডে অ্যাপ চালু রাখতে অটোস্টার্ট, ব্যাটারি ও পপ-আপ সেটিংস চালু করুন।"
        } else {
            "ব্যাকগ্রাউন্ডে অ্যালার্ম ও অ্যাপ লক চালু রাখতে আপনার ফোনের অটোস্টার্ট ও ব্যাটারি অপ্টিমাইজেশন বন্ধ করুন।"
        }
        val vendorDescEn = if (isVivoOrIqoo()) {
            "Enable Autostart, High background power, and Background/Lock-screen pop-ups on Vivo Funtouch OS."
        } else {
            "Allow background autostart and disable battery restriction in your phone settings."
        }

        return listOf(
            PermissionStatusItem(
                id = PermissionStepId.NOTIFICATIONS,
                titleBn = "নোটিফিকেশন অনুমতি",
                titleEn = "Notifications",
                descBn = "কাজের শুরু, নামাজের সময় ও রিমাইন্ডার দেখাতে নোটিফিকেশন চালু থাকা দরকার।",
                descEn = "Required for task alerts, prayer times, and reminders.",
                isGranted = isNotificationGranted(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.EXACT_ALARMS,
                titleBn = "নির্ভুল অ্যালার্ম",
                titleEn = "Exact Alarms",
                descBn = "অ্যাপ বন্ধ থাকলেও ঠিক সময়ে ভাইব্রেশন, লক এবং ফজরের অ্যালার্ম বাজাতে এটি জরুরি।",
                descEn = "Fires exact vibrations, app locks, and Fajr alarms while closed.",
                isGranted = isExactAlarmGranted(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.BATTERY_OPTIMIZATION,
                titleBn = "ব্যাটারি অপ্টিমাইজেশন বন্ধ",
                titleEn = "Ignore Battery Optimization",
                descBn = "সিস্টেম যেন ব্যাকগ্রাউন্ড থেকে Comeback বন্ধ না করে দেয়, সেজন্য ব্যাটারি সীমা ছাড় দিন।",
                descEn = "Prevents Android from killing Comeback in the background.",
                isGranted = isBatteryOptimizationIgnored(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.OVERLAY,
                titleBn = "অন্য অ্যাপের ওপর প্রদর্শন",
                titleEn = "Display Over Other Apps",
                descBn = "লক করা অ্যাপ খুললে সাথে সাথে ব্লক স্ক্রিন দেখাতে এই অনুমতি প্রয়োজন।",
                descEn = "Allows showing the block screen immediately over locked apps.",
                isGranted = isOverlayGranted(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.USAGE_ACCESS,
                titleBn = "ব্যবহার তথ্য (Usage Access)",
                titleEn = "Usage Access",
                descBn = "কোন অ্যাপ কতক্ষণ ব্যবহার হলো এবং ব্যাকগ্রাউন্ড ফলব্যাক লক চালাতে এটি দরকার।",
                descEn = "Needed for screen-time report and fallback app lock enforcement.",
                isGranted = isUsageAccessGranted(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.ACCESSIBILITY,
                titleBn = "অ্যাক্সেসিবিলিটি সার্ভিস",
                titleEn = "Accessibility Service",
                descBn = "লক করা অ্যাপ খোলা মাত্রই তাৎক্ষণিকভাবে শনাক্ত করে ব্লক করতে এটি সবচেয়ে জরুরি।",
                descEn = "Detects foreground app package changes instantaneously to enforce locks.",
                isGranted = isAccessibilityEnabled(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.NOTIFICATION_LISTENER,
                titleBn = "নোটিফিকেশন অ্যাক্সেস (মিডিয়া পজ)",
                titleEn = "Notification Access (Media Pause)",
                descBn = "লক করা অ্যাপের গান বা ভিডিও থামাতে (অন্য অডিও বন্ধ না করে) এই অনুমতি লাগে।",
                descEn = "Allows pausing media inside locked apps without stopping other audio.",
                isGranted = isNotificationListenerEnabled(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.FULL_SCREEN_INTENT,
                titleBn = "ফুল-স্ক্রিন অ্যালার্ম অনুমতি",
                titleEn = "Full-Screen Alerts",
                descBn = "স্ক্রিন লক থাকলেও ভাইব্রেশন ও ফজরের অ্যালার্ম ফুল-স্ক্রিনে দেখাতে এটি প্রয়োজন।",
                descEn = "Allows focus vibration and Fajr alarm screens to wake over lock screen.",
                isGranted = isFullScreenIntentGranted(context)
            ),
            PermissionStatusItem(
                id = PermissionStepId.VENDOR_GUIDE,
                titleBn = if (isVivoOrIqoo()) "Vivo / Funtouch OS বিশেষ সেটিংস" else "ডিভাইস ব্যাকগ্রাউন্ড সেটিংস",
                titleEn = if (isVivoOrIqoo()) "Vivo / Funtouch OS Settings" else "Device Background Settings",
                descBn = vendorDescBn,
                descEn = vendorDescEn,
                isGranted = vivoDone,
                isManualVendorStep = true
            )
        )
    }

    /**
     * Critical permissions that MUST be active for background lock, alarms, and vibration to work reliably.
     */
    fun getMissingCriticalPermissions(context: Context, prefs: UserPrefs): List<PermissionStatusItem> {
        return getAllStatuses(context, prefs).filter { item ->
            when (item.id) {
                PermissionStepId.VENDOR_GUIDE -> !prefs.isWizardCompleted && !item.isGranted
                else -> !item.isGranted
            }
        }
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        safeStartActivity(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStartActivity(context, intent)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStart(context, intent)) {
            safeStartActivity(
                context,
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        safeStartActivity(context, intent)
    }

    fun openUsageAccessSettings(context: Context) {
        val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStart(context, withPkg)) {
            safeStartActivity(
                context,
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openAccessibilitySettings(context: Context) {
        safeStartActivity(
            context,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openNotificationListenerSettings(context: Context) {
        safeStartActivity(
            context,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStartActivity(context, intent)
        }
    }

    fun openVivoVendorSettings(context: Context) {
        val candidates = listOf(
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            ComponentName("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.MainGuideActivity")
        )
        for (comp in candidates) {
            val intent = Intent().apply {
                component = comp
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStart(context, intent)) return
        }
        openAppDetailsSettings(context)
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        safeStartActivity(context, intent)
    }

    private fun tryStart(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeStartActivity(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Throwable) {
            }
        }
    }
}
