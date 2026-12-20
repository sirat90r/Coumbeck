package com.example.core

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.provider.Telephony
import android.telecom.TelecomManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class AppUsageStatItem(
    val packageName: String,
    val label: String,
    val foregroundMillis: Long,
    val openCount: Int
)

data class DayScreenTimeReport(
    val epochDay: Long,
    val totalForegroundMillis: Long,
    val unlockCount: Int,
    val hourlyMinutes: List<Int>, // 24 entries
    val topApps: List<AppUsageStatItem>
)

object UsageStatsHelper {

    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    fun getAppThumbnail(context: Context, packageName: String): Bitmap? {
        iconCache[packageName]?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = drawableToSmallBitmap(drawable, 72)
            if (bmp != null) {
                if (iconCache.size > 120) iconCache.clear()
                iconCache[packageName] = bmp
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawableToSmallBitmap(drawable: Drawable, sizePx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun getCriticalExcludedPackages(context: Context): Set<String> {
        val excluded = mutableSetOf(
            context.packageName,
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.emergency",
            "com.android.settings"
        )
        try {
            val pm = context.packageManager
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homeResolve = pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            homeResolve?.activityInfo?.packageName?.let { excluded.add(it) }

            val homeApps = pm.queryIntentActivities(homeIntent, 0)
            homeApps.forEach { it.activityInfo?.packageName?.let(excluded::add) }

            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.let { excluded.add(it) }

            val dialIntent = Intent(Intent.ACTION_DIAL)
            pm.queryIntentActivities(dialIntent, 0).forEach {
                it.activityInfo?.packageName?.let(excluded::add)
            }

            Telephony.Sms.getDefaultSmsPackage(context)?.let { excluded.add(it) }
        } catch (_: Throwable) {
        }
        return excluded
    }

    suspend fun getLockableInstalledApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val excluded = getCriticalExcludedPackages(context)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolves = pm.queryIntentActivities(launcherIntent, 0)
        val seen = HashSet<String>()
        val result = mutableListOf<InstalledAppInfo>()
        for (ri in resolves) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg in excluded || !seen.add(pkg)) continue
            val label = try {
                ri.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            } catch (_: Throwable) {
                pkg
            }
            result.add(InstalledAppInfo(pkg, label))
        }
        result.sortedBy { it.label.lowercase() }
    }

    fun getCurrentForegroundPackage(context: Context): String? {
        if (!PermissionManager.isUsageAccessGranted(context)) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val begin = end - 10_000L
            val events = usm.queryEvents(begin, end)
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            var lastTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                @Suppress("DEPRECATION")
                val isForeground = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (isForeground && event.timeStamp >= lastTs) {
                    lastTs = event.timeStamp
                    lastPkg = event.packageName
                }
            }
            lastPkg
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun queryDayScreenTime(context: Context, epochDay: Long): DayScreenTimeReport = withContext(Dispatchers.IO) {
        if (!PermissionManager.isUsageAccessGranted(context)) {
            return@withContext DayScreenTimeReport(epochDay, 0L, 0, List(24) { 0 }, emptyList())
        }
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val pm = context.packageManager
            val zone = ZoneId.systemDefault()
            val date = LocalDate.ofEpochDay(epochDay)
            val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli().coerceAtMost(now)

            if (dayEnd <= dayStart) {
                return@withContext DayScreenTimeReport(epochDay, 0L, 0, List(24) { 0 }, emptyList())
            }

            val events = usm.queryEvents(dayStart, dayEnd)
            val event = UsageEvents.Event()
            val activeStart = mutableMapOf<String, Long>()
            val appDuration = mutableMapOf<String, Long>()
            val appOpens = mutableMapOf<String, Int>()
            val hourlyMs = LongArray(24)
            var unlockCount = 0

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    UsageEvents.Event.KEYGUARD_HIDDEN -> {
                        unlockCount++
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (!activeStart.containsKey(pkg)) {
                            activeStart[pkg] = event.timeStamp
                            appOpens[pkg] = (appOpens[pkg] ?: 0) + 1
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStart.remove(pkg)
                        if (start != null && event.timeStamp > start) {
                            val delta = event.timeStamp - start
                            appDuration[pkg] = (appDuration[pkg] ?: 0L) + delta
                            distributeToHours(start, event.timeStamp, dayStart, hourlyMs)
                        }
                    }
                }
            }

            // Close any session still active at dayEnd
            for ((pkg, start) in activeStart) {
                if (dayEnd > start) {
                    val delta = dayEnd - start
                    appDuration[pkg] = (appDuration[pkg] ?: 0L) + delta
                    distributeToHours(start, dayEnd, dayStart, hourlyMs)
                }
            }

            val excludedSystem = setOf("com.android.systemui")
            val items = appDuration.entries
                .filter { it.key !in excludedSystem && it.value >= 1000L }
                .map { (pkg, ms) ->
                    val label = try {
                        val info = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(info).toString()
                    } catch (_: Throwable) {
                        pkg
                    }
                    AppUsageStatItem(pkg, label, ms, appOpens[pkg] ?: 1)
                }
                .sortedByDescending { it.foregroundMillis }

            val totalMs = items.sumOf { it.foregroundMillis }
            val hourlyMins = hourlyMs.map { (it / 60_000L).toInt() }
            DayScreenTimeReport(epochDay, totalMs, unlockCount, hourlyMins, items)
        } catch (_: Throwable) {
            DayScreenTimeReport(epochDay, 0L, 0, List(24) { 0 }, emptyList())
        }
    }

    private fun distributeToHours(startMs: Long, endMs: Long, dayStartMs: Long, hourlyMs: LongArray) {
        var cur = startMs.coerceAtLeast(dayStartMs)
        val finish = endMs.coerceAtMost(dayStartMs + 86_400_000L)
        while (cur < finish) {
            val offset = cur - dayStartMs
            val hour = (offset / 3_600_000L).toInt().coerceIn(0, 23)
            val nextHourBoundary = dayStartMs + (hour + 1) * 3_600_000L
            val segEnd = finish.coerceAtMost(nextHourBoundary)
            hourlyMs[hour] += (segEnd - cur)
            cur = segEnd
        }
    }
}
