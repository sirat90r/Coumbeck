package com.example.service

import com.example.core.AppStrings
import com.example.data.db.AppLockRuleEntity
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicReference

data class ActiveLockSnapshot(
    val initialized: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val packageToTaskName: Map<String, String> = emptyMap(),
    val packageToEndMinute: Map<String, Int> = emptyMap(),
    val hasAnyLockToday: Boolean = false,
    val rules: List<AppLockRuleEntity> = emptyList(),
    val planStartEpochDay: Long = 0L,
    val planEndEpochDay: Long = 0L,
    val hasActivePlan: Boolean = false,
    val testStartMillis: Long = 0L,
    val testEndMillis: Long = 0L,
    val language: String = "bn"
) {
    fun getActiveBlockInfo(pkg: String, lang: String = language): Pair<String, String>? {
        return computeBlockedInfoAt(
            pkg = pkg,
            lang = lang,
            nowMillis = System.currentTimeMillis(),
            todayEpochDay = LocalDate.now().toEpochDay(),
            nowMinuteOfDay = LocalTime.now().let { it.hour * 60 + it.minute }
        )
    }

    /**
     * Evaluates lock rules against the exact current clock time (never relies on stale cached blockedPackages).
     */
    fun computeBlockedPackagesAt(
        nowMillis: Long,
        todayEpochDay: Long,
        nowMinuteOfDay: Int
    ): Set<String> {
        val result = HashSet<String>()
        val planActiveToday = hasActivePlan && todayEpochDay in planStartEpochDay..planEndEpochDay
        for (rule in rules) {
            val active = isRuleActiveAt(rule, planActiveToday, nowMillis, nowMinuteOfDay, testStartMillis, testEndMillis)
            if (!active) continue
            rule.packagesCsv.split(',').forEach { raw ->
                val p = raw.trim()
                if (p.isNotEmpty()) result.add(p)
            }
        }
        return result
    }

    fun computeBlockedInfoAt(
        pkg: String,
        lang: String,
        nowMillis: Long,
        todayEpochDay: Long,
        nowMinuteOfDay: Int
    ): Pair<String, String>? {
        val planActiveToday = hasActivePlan && todayEpochDay in planStartEpochDay..planEndEpochDay
        var taskName: String? = null
        var maxEndMin = -1
        for (rule in rules) {
            if (!isRuleActiveAt(rule, planActiveToday, nowMillis, nowMinuteOfDay, testStartMillis, testEndMillis)) {
                continue
            }
            val matches = rule.packagesCsv.split(',').any { it.trim() == pkg }
            if (!matches) continue
            taskName = when {
                taskName == null -> rule.taskName
                taskName.contains(rule.taskName) -> taskName
                else -> "$taskName, ${rule.taskName}"
            }
            if (rule.endMinuteOfDay > maxEndMin) {
                maxEndMin = rule.endMinuteOfDay
            }
        }
        if (taskName == null) return null
        val endFormatted = if (maxEndMin >= 0) AppStrings.formatMinute12h(maxEndMin, lang) else ""
        return taskName to endFormatted
    }

    private fun isRuleActiveAt(
        rule: AppLockRuleEntity,
        planActiveToday: Boolean,
        nowMillis: Long,
        nowMinuteOfDay: Int,
        tStartMs: Long,
        tEndMs: Long
    ): Boolean {
        return if (rule.isTestRule) {
            val endMs = if (rule.testExpiresAtMillis > 0L) rule.testExpiresAtMillis else tEndMs
            if (endMs <= 0L || nowMillis >= endMs) return false
            if (tStartMs > 0L) {
                nowMillis in tStartMs until endMs
            } else {
                LockSnapshotHolder.isMinuteInsideWindow(nowMinuteOfDay, rule.startMinuteOfDay, rule.endMinuteOfDay)
            }
        } else {
            planActiveToday && LockSnapshotHolder.isMinuteInsideWindow(
                nowMinuteOfDay,
                rule.startMinuteOfDay,
                rule.endMinuteOfDay
            )
        }
    }
}

object LockSnapshotHolder {
    private val ref = AtomicReference(ActiveLockSnapshot())

    fun get(): ActiveLockSnapshot = ref.get()

    fun recompute(
        rules: List<AppLockRuleEntity>,
        hasActivePlan: Boolean,
        planStartEpochDay: Long,
        planEndEpochDay: Long,
        testStartMillis: Long = 0L,
        testEndMillis: Long = 0L,
        language: String = "bn"
    ): ActiveLockSnapshot {
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        val nowTime = LocalTime.now()
        val nowMin = nowTime.hour * 60 + nowTime.minute

        val planActiveToday = hasActivePlan && today in planStartEpochDay..planEndEpochDay

        val applicableRules = rules.filter { rule ->
            if (rule.isTestRule) {
                val endMs = if (rule.testExpiresAtMillis > 0L) rule.testExpiresAtMillis else testEndMillis
                endMs > nowMillis
            } else {
                planActiveToday
            }
        }

        val draft = ActiveLockSnapshot(
            initialized = true,
            hasAnyLockToday = applicableRules.isNotEmpty(),
            rules = applicableRules,
            planStartEpochDay = planStartEpochDay,
            planEndEpochDay = planEndEpochDay,
            hasActivePlan = hasActivePlan,
            testStartMillis = testStartMillis,
            testEndMillis = testEndMillis,
            language = language
        )

        val blocked = draft.computeBlockedPackagesAt(nowMillis, today, nowMin)
        val pkgToName = HashMap<String, String>()
        val pkgToEnd = HashMap<String, Int>()
        for (rule in applicableRules) {
            val active = if (rule.isTestRule) {
                val endMs = if (rule.testExpiresAtMillis > 0L) rule.testExpiresAtMillis else testEndMillis
                if (testStartMillis > 0L) nowMillis in testStartMillis until endMs
                else isMinuteInsideWindow(nowMin, rule.startMinuteOfDay, rule.endMinuteOfDay)
            } else {
                isMinuteInsideWindow(nowMin, rule.startMinuteOfDay, rule.endMinuteOfDay)
            }
            if (!active) continue
            val pkgs = rule.packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            for (pkg in pkgs) {
                val existingName = pkgToName[pkg]
                if (existingName == null) {
                    pkgToName[pkg] = rule.taskName
                } else if (!existingName.contains(rule.taskName)) {
                    pkgToName[pkg] = "$existingName, ${rule.taskName}"
                }
                val prevEnd = pkgToEnd[pkg]
                if (prevEnd == null || rule.endMinuteOfDay > prevEnd) {
                    pkgToEnd[pkg] = rule.endMinuteOfDay
                }
            }
        }

        val snap = draft.copy(
            blockedPackages = blocked,
            packageToTaskName = pkgToName,
            packageToEndMinute = pkgToEnd
        )
        ref.set(snap)
        return snap
    }

    fun isMinuteInsideWindow(minute: Int, startMin: Int, endMin: Int): Boolean {
        return if (startMin == endMin) {
            false
        } else if (startMin < endMin) {
            minute in startMin until endMin
        } else {
            // Wraps midnight
            minute >= startMin || minute < endMin
        }
    }
}
