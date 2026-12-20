package com.example

import com.example.core.AppStrings
import com.example.core.PinSecurity
import com.example.data.db.AppLockRuleEntity
import com.example.service.LockSnapshotHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ComebackCoreTests {

    @Test
    fun `pin hashing verifies valid pin and rejects wrong pin`() {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin("4829", salt)
        assertTrue(PinSecurity.verifyPin("4829", salt, hash))
        assertFalse(PinSecurity.verifyPin("1234", salt, hash))
        assertEquals(0L, PinSecurity.lockoutDelayMillis(4))
        assertEquals(30_000L, PinSecurity.lockoutDelayMillis(5))
        assertEquals(60_000L, PinSecurity.lockoutDelayMillis(6))
    }

    @Test
    fun `bengali numerals and 12h formatting work accurately`() {
        assertEquals("২১", AppStrings.digits(21, "bn"))
        assertEquals("21", AppStrings.digits(21, "en"))
        val formatted = AppStrings.formatMinute12h(5 * 60 + 30, "bn")
        assertTrue(formatted.contains("সকাল") && formatted.contains("৫:৩০"))
    }

    @Test
    fun `app lock union keeps package blocked across overlapping rules`() {
        val now = LocalTime.now()
        val nowMin = now.hour * 60 + now.minute
        val startA = (nowMin - 10 + 1440) % 1440
        val endA = (nowMin + 60) % 1440
        val startB = (nowMin - 5 + 1440) % 1440
        val endB = (nowMin + 120) % 1440

        val today = LocalDate.now().toEpochDay()
        val rules = listOf(
            AppLockRuleEntity(
                id = 1, planId = 1, taskId = 1, taskName = "Task A",
                startMinuteOfDay = startA, endMinuteOfDay = endA,
                packagesCsv = "com.google.android.youtube,com.instagram.android"
            ),
            AppLockRuleEntity(
                id = 2, planId = 1, taskId = 2, taskName = "Task B",
                startMinuteOfDay = startB, endMinuteOfDay = endB,
                packagesCsv = "com.google.android.youtube"
            )
        )
        val snap = LockSnapshotHolder.recompute(
            rules = rules,
            hasActivePlan = true,
            planStartEpochDay = today,
            planEndEpochDay = today + 6
        )
        assertTrue("com.google.android.youtube" in snap.blockedPackages)
        assertTrue("com.instagram.android" in snap.blockedPackages)
        assertTrue(LockSnapshotHolder.isMinuteInsideWindow(10, 23 * 60, 1 * 60))
        assertFalse(LockSnapshotHolder.isMinuteInsideWindow(120, 23 * 60, 1 * 60))
    }

    @Test
    fun `test lock rule enforces exact start and expiry millis`() {
        val nowMs = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        val testRule = AppLockRuleEntity(
            id = 99, planId = -99L, taskId = 99999L, taskName = "Test",
            startMinuteOfDay = nowMin, endMinuteOfDay = (nowMin + 2) % 1440,
            packagesCsv = "com.example.target", isTestRule = true,
            testExpiresAtMillis = nowMs + 120_000L
        )
        val snap = LockSnapshotHolder.recompute(
            rules = listOf(testRule),
            hasActivePlan = false,
            planStartEpochDay = 0L,
            planEndEpochDay = 0L,
            testStartMillis = nowMs + 30_000L,
            testEndMillis = nowMs + 120_000L
        )
        // Before startMs -> NOT blocked
        assertTrue(snap.computeBlockedPackagesAt(nowMs + 5_000L, today, nowMin).isEmpty())
        // During window -> BLOCKED
        assertTrue("com.example.target" in snap.computeBlockedPackagesAt(nowMs + 40_000L, today, nowMin))
        // After expiry -> NOT blocked
        assertTrue(snap.computeBlockedPackagesAt(nowMs + 125_000L, today, nowMin).isEmpty())
    }

    @Test
    fun `manual prayer defaults have empty remind-before and correct times`() {
        val defaults = com.example.data.prefs.ManualPrayerConfig.defaults()
        assertEquals(5, defaults.size)
        val map = defaults.associateBy { it.key }
        assertEquals(300, map["fajr"]?.normalizedTimeMinute)
        assertEquals(720, map["dhuhr"]?.normalizedTimeMinute)
        assertEquals(930, map["asr"]?.normalizedTimeMinute)
        assertEquals(1030, map["maghrib"]?.normalizedTimeMinute)
        assertEquals(1110, map["isha"]?.normalizedTimeMinute)
        defaults.forEach { cfg ->
            assertFalse(cfg.remindBeforeEnabled)
            assertEquals(null, cfg.remindBeforeMinutes)
            assertEquals(null, cfg.reminderMinuteOfDay())
        }
        val (nextAfterIsha, _) = com.example.data.prefs.ManualPrayerConfig.findNext(
            defaults, LocalTime.of(22, 0)
        )
        assertEquals("fajr", nextAfterIsha.key)
        val (nextMidday, diffMs) = com.example.data.prefs.ManualPrayerConfig.findNext(
            defaults, LocalTime.of(5, 23)
        )
        assertEquals("dhuhr", nextMidday.key)
        assertEquals((6 * 60 + 37) * 60_000L, diffMs)
    }
}

