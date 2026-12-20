package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Duration
import java.time.LocalTime

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "comeback_prefs")

data class ManualPrayerConfig(
    val key: String,
    val timeMinuteOfDay: Int,
    val remindBeforeEnabled: Boolean = false,
    val remindBeforeMinutes: Int? = null,
    val notifyAtTime: Boolean = true,
    val soundMode: String = SOUND_DEFAULT
) {
    val normalizedTimeMinute: Int
        get() = ((timeMinuteOfDay % 1440) + 1440) % 1440

    val localTime: LocalTime
        get() = LocalTime.of(normalizedTimeMinute / 60, normalizedTimeMinute % 60)

    fun reminderMinuteOfDay(): Int? {
        val m = remindBeforeMinutes ?: return null
        if (!remindBeforeEnabled || m <= 0) return null
        return ((normalizedTimeMinute - (m % 1440)) + 1440) % 1440
    }

    companion object {
        const val SOUND_DEFAULT = "default"
        const val SOUND_VIBRATE = "vibrate"
        const val SOUND_SILENT = "silent"

        val ORDER: List<String> = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

        val DEFAULT_TIMES: Map<String, Int> = mapOf(
            "fajr" to 5 * 60,         // 5:00 AM
            "dhuhr" to 12 * 60,       // 12:00 PM
            "asr" to 15 * 60 + 30,    // 3:30 PM
            "maghrib" to 17 * 60 + 10,// 5:10 PM
            "isha" to 18 * 60 + 30    // 6:30 PM
        )

        fun defaults(): List<ManualPrayerConfig> = ORDER.map { key ->
            ManualPrayerConfig(
                key = key,
                timeMinuteOfDay = DEFAULT_TIMES[key] ?: 300,
                remindBeforeEnabled = false,
                remindBeforeMinutes = null,
                notifyAtTime = true,
                soundMode = SOUND_DEFAULT
            )
        }

        fun findNext(
            prayers: List<ManualPrayerConfig>,
            nowTime: LocalTime
        ): Pair<ManualPrayerConfig, Long> {
            val ordered = ORDER.map { k ->
                prayers.firstOrNull { it.key == k }
                    ?: ManualPrayerConfig(k, DEFAULT_TIMES[k] ?: 300)
            }
            val nowSec = nowTime.toSecondOfDay()
            var best: ManualPrayerConfig = ordered.first()
            var bestDiffMs = Long.MAX_VALUE
            for (cfg in ordered) {
                val targetSec = cfg.normalizedTimeMinute * 60
                val diffSec = if (targetSec > nowSec) {
                    (targetSec - nowSec).toLong()
                } else {
                    (86_400L - nowSec + targetSec)
                }
                val diffMs = (diffSec * 1000L - nowTime.nano / 1_000_000L).coerceAtLeast(0L)
                if (diffMs < bestDiffMs) {
                    bestDiffMs = diffMs
                    best = cfg
                }
            }
            return best to bestDiffMs
        }
    }
}

data class UserPrefs(
    val pinSalt: String = "",
    val pinHash: String = "",
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val isWizardCompleted: Boolean = false,
    val vivoAutostartDone: Boolean = false,
    val vivoBgPowerDone: Boolean = false,
    val vivoBgPopupDone: Boolean = false,
    val vivoRecentLockDone: Boolean = false,
    val vivoPowerModeDone: Boolean = false,
    val language: String = "bn", // "bn" or "en"
    val themeMode: String = "system", // "system", "light", "dark"
    val focusVibrationEnabled: Boolean = true,
    val fajrAlarmEnabled: Boolean = false,
    val fajrMaxRepeats: Int = 3,
    val selfControlWindowStartMinute: Int = 20 * 60, // 8:00 PM
    val quoteMode: String = "both", // "defaults", "own", "both"
    val lastKnownWallMillis: Long = 0L,
    val lastKnownElapsedMillis: Long = 0L,
    val clockTamperWarning: Boolean = false,
    val activeVibrationTaskId: Long = -1L,
    val activeVibrationTaskName: String = "",
    val activeVibrationWindowEndMillis: Long = 0L,
    val activeVibrationPhase: String = "IDLE", // IDLE, VIBRATING, PAUSED
    val activeVibrationNextPhaseMillis: Long = 0L,
    val activeFajrAlarmActive: Boolean = false,
    val activeFajrRepeatCount: Int = 0,
    val activeFajrNextRepeatMillis: Long = 0L,
    val nextAlarmEpochMillis: Long = 0L,
    val nextAlarmDescription: String = "",
    val lastAlarmEpochMillis: Long = 0L,
    val lastAlarmDescription: String = "",
    val testTaskId: Long = -1L,
    val testTaskStartMillis: Long = 0L,
    val testTaskEndMillis: Long = 0L,
    val testTaskName: String = "",
    val lastPermissionRevokedNoticeMillis: Long = 0L,
    val blockScreenshots: Boolean = true,
    val manualPrayers: List<ManualPrayerConfig> = ManualPrayerConfig.defaults()
) {
    val hasPin: Boolean get() = pinHash.isNotEmpty() && pinSalt.isNotEmpty()
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_FAILED = intPreferencesKey("pin_failed")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val WIZARD_DONE = booleanPreferencesKey("wizard_done")
        val VIVO_AUTOSTART = booleanPreferencesKey("vivo_autostart")
        val VIVO_BG_POWER = booleanPreferencesKey("vivo_bg_power")
        val VIVO_BG_POPUP = booleanPreferencesKey("vivo_bg_popup")
        val VIVO_RECENT_LOCK = booleanPreferencesKey("vivo_recent_lock")
        val VIVO_POWER_MODE = booleanPreferencesKey("vivo_power_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FOCUS_VIB = booleanPreferencesKey("focus_vib")
        val FAJR_ALARM = booleanPreferencesKey("fajr_alarm")
        val FAJR_MAX_REPEATS = intPreferencesKey("fajr_max_repeats")
        val SC_START_MIN = intPreferencesKey("sc_start_min")
        val QUOTE_MODE = stringPreferencesKey("quote_mode")
        val LAST_WALL = longPreferencesKey("last_wall")
        val LAST_ELAPSED = longPreferencesKey("last_elapsed")
        val CLOCK_TAMPER = booleanPreferencesKey("clock_tamper")
        val VIB_TASK_ID = longPreferencesKey("vib_task_id")
        val VIB_TASK_NAME = stringPreferencesKey("vib_task_name")
        val VIB_WINDOW_END = longPreferencesKey("vib_window_end")
        val VIB_PHASE = stringPreferencesKey("vib_phase")
        val VIB_NEXT_PHASE = longPreferencesKey("vib_next_phase")
        val FAJR_ACTIVE = booleanPreferencesKey("fajr_active")
        val FAJR_REPEAT_COUNT = intPreferencesKey("fajr_repeat_count")
        val FAJR_NEXT_REPEAT = longPreferencesKey("fajr_next_repeat")
        val NEXT_ALARM_MS = longPreferencesKey("next_alarm_ms")
        val NEXT_ALARM_DESC = stringPreferencesKey("next_alarm_desc")
        val LAST_ALARM_MS = longPreferencesKey("last_alarm_ms")
        val LAST_ALARM_DESC = stringPreferencesKey("last_alarm_desc")
        val TEST_TASK_ID = longPreferencesKey("test_task_id")
        val TEST_START_MS = longPreferencesKey("test_start_ms")
        val TEST_END_MS = longPreferencesKey("test_end_ms")
        val TEST_TASK_NAME = stringPreferencesKey("test_task_name")
        val LAST_PERM_NOTICE_MS = longPreferencesKey("last_perm_notice_ms")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")

        fun prayerTimeKey(key: String) = intPreferencesKey("prayer_${key}_time")
        fun prayerBeforeOnKey(key: String) = booleanPreferencesKey("prayer_${key}_before_on")
        fun prayerBeforeMinKey(key: String) = intPreferencesKey("prayer_${key}_before_min")
        fun prayerAtTimeKey(key: String) = booleanPreferencesKey("prayer_${key}_at_time")
        fun prayerSoundKey(key: String) = stringPreferencesKey("prayer_${key}_sound")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
        UserPrefs(
            pinSalt = p[Keys.PIN_SALT] ?: "",
            pinHash = p[Keys.PIN_HASH] ?: "",
            pinFailedAttempts = p[Keys.PIN_FAILED] ?: 0,
            pinLockoutUntilMillis = p[Keys.PIN_LOCKOUT_UNTIL] ?: 0L,
            isWizardCompleted = p[Keys.WIZARD_DONE] ?: false,
            vivoAutostartDone = p[Keys.VIVO_AUTOSTART] ?: false,
            vivoBgPowerDone = p[Keys.VIVO_BG_POWER] ?: false,
            vivoBgPopupDone = p[Keys.VIVO_BG_POPUP] ?: false,
            vivoRecentLockDone = p[Keys.VIVO_RECENT_LOCK] ?: false,
            vivoPowerModeDone = p[Keys.VIVO_POWER_MODE] ?: false,
            language = p[Keys.LANGUAGE] ?: "bn",
            themeMode = p[Keys.THEME_MODE] ?: "system",
            focusVibrationEnabled = p[Keys.FOCUS_VIB] ?: true,
            fajrAlarmEnabled = p[Keys.FAJR_ALARM] ?: false,
            fajrMaxRepeats = p[Keys.FAJR_MAX_REPEATS] ?: 3,
            selfControlWindowStartMinute = p[Keys.SC_START_MIN] ?: (20 * 60),
            quoteMode = p[Keys.QUOTE_MODE] ?: "both",
            lastKnownWallMillis = p[Keys.LAST_WALL] ?: 0L,
            lastKnownElapsedMillis = p[Keys.LAST_ELAPSED] ?: 0L,
            clockTamperWarning = p[Keys.CLOCK_TAMPER] ?: false,
            activeVibrationTaskId = p[Keys.VIB_TASK_ID] ?: -1L,
            activeVibrationTaskName = p[Keys.VIB_TASK_NAME] ?: "",
            activeVibrationWindowEndMillis = p[Keys.VIB_WINDOW_END] ?: 0L,
            activeVibrationPhase = p[Keys.VIB_PHASE] ?: "IDLE",
            activeVibrationNextPhaseMillis = p[Keys.VIB_NEXT_PHASE] ?: 0L,
            activeFajrAlarmActive = p[Keys.FAJR_ACTIVE] ?: false,
            activeFajrRepeatCount = p[Keys.FAJR_REPEAT_COUNT] ?: 0,
            activeFajrNextRepeatMillis = p[Keys.FAJR_NEXT_REPEAT] ?: 0L,
            nextAlarmEpochMillis = p[Keys.NEXT_ALARM_MS] ?: 0L,
            nextAlarmDescription = p[Keys.NEXT_ALARM_DESC] ?: "",
            lastAlarmEpochMillis = p[Keys.LAST_ALARM_MS] ?: 0L,
            lastAlarmDescription = p[Keys.LAST_ALARM_DESC] ?: "",
            testTaskId = p[Keys.TEST_TASK_ID] ?: -1L,
            testTaskStartMillis = p[Keys.TEST_START_MS] ?: 0L,
            testTaskEndMillis = p[Keys.TEST_END_MS] ?: 0L,
            testTaskName = p[Keys.TEST_TASK_NAME] ?: "",
            lastPermissionRevokedNoticeMillis = p[Keys.LAST_PERM_NOTICE_MS] ?: 0L,
            blockScreenshots = p[Keys.BLOCK_SCREENSHOTS] ?: true,
            manualPrayers = ManualPrayerConfig.ORDER.map { pk ->
                val rawBefore = p[Keys.prayerBeforeMinKey(pk)]
                val beforeMin = rawBefore?.takeIf { it > 0 }
                val sound = p[Keys.prayerSoundKey(pk)] ?: ManualPrayerConfig.SOUND_DEFAULT
                val validSound = if (sound in listOf(
                        ManualPrayerConfig.SOUND_DEFAULT,
                        ManualPrayerConfig.SOUND_VIBRATE,
                        ManualPrayerConfig.SOUND_SILENT
                    )
                ) sound else ManualPrayerConfig.SOUND_DEFAULT
                ManualPrayerConfig(
                    key = pk,
                    timeMinuteOfDay = p[Keys.prayerTimeKey(pk)] ?: (ManualPrayerConfig.DEFAULT_TIMES[pk] ?: 300),
                    remindBeforeEnabled = p[Keys.prayerBeforeOnKey(pk)] ?: false,
                    remindBeforeMinutes = beforeMin,
                    notifyAtTime = p[Keys.prayerAtTimeKey(pk)] ?: true,
                    soundMode = validSound
                )
            }
        )
    }

    suspend fun getSnapshot(): UserPrefs = try {
        prefsFlow.first()
    } catch (_: Throwable) {
        UserPrefs()
    }

    suspend fun setPin(salt: String, hash: String) {
        context.dataStore.edit {
            it[Keys.PIN_SALT] = salt
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_FAILED] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordPinAttempt(failedAttempts: Int, lockoutUntilMillis: Long) {
        context.dataStore.edit {
            it[Keys.PIN_FAILED] = failedAttempts
            it[Keys.PIN_LOCKOUT_UNTIL] = lockoutUntilMillis
        }
    }

    suspend fun setWizardCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.WIZARD_DONE] = completed }
    }

    suspend fun setVivoStep(stepKey: String, done: Boolean) {
        context.dataStore.edit {
            when (stepKey) {
                "autostart" -> it[Keys.VIVO_AUTOSTART] = done
                "bg_power" -> it[Keys.VIVO_BG_POWER] = done
                "bg_popup" -> it[Keys.VIVO_BG_POPUP] = done
                "recent_lock" -> it[Keys.VIVO_RECENT_LOCK] = done
                "power_mode" -> it[Keys.VIVO_POWER_MODE] = done
            }
        }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setFocusVibration(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_VIB] = enabled }
    }

    suspend fun setFajrAlarm(enabled: Boolean, maxRepeats: Int? = null) {
        context.dataStore.edit {
            it[Keys.FAJR_ALARM] = enabled
            if (maxRepeats != null) it[Keys.FAJR_MAX_REPEATS] = maxRepeats
        }
    }

    suspend fun saveManualPrayer(config: ManualPrayerConfig) {
        saveAllManualPrayers(listOf(config))
    }

    suspend fun saveAllManualPrayers(configs: List<ManualPrayerConfig>) {
        context.dataStore.edit { prefs ->
            for (cfg in configs) {
                val safeSound = when (cfg.soundMode) {
                    ManualPrayerConfig.SOUND_VIBRATE -> ManualPrayerConfig.SOUND_VIBRATE
                    ManualPrayerConfig.SOUND_SILENT -> ManualPrayerConfig.SOUND_SILENT
                    else -> ManualPrayerConfig.SOUND_DEFAULT
                }
                prefs[Keys.prayerTimeKey(cfg.key)] = cfg.normalizedTimeMinute
                prefs[Keys.prayerBeforeOnKey(cfg.key)] = cfg.remindBeforeEnabled
                val beforeVal = cfg.remindBeforeMinutes
                if (beforeVal != null && beforeVal > 0) {
                    prefs[Keys.prayerBeforeMinKey(cfg.key)] = beforeVal.coerceIn(1, 240)
                } else {
                    prefs.remove(Keys.prayerBeforeMinKey(cfg.key))
                }
                prefs[Keys.prayerAtTimeKey(cfg.key)] = cfg.notifyAtTime
                prefs[Keys.prayerSoundKey(cfg.key)] = safeSound
            }
        }
    }

    suspend fun setSelfControlWindowStart(minuteOfDay: Int) {
        context.dataStore.edit { it[Keys.SC_START_MIN] = minuteOfDay }
    }

    suspend fun setQuoteMode(mode: String) {
        context.dataStore.edit { it[Keys.QUOTE_MODE] = mode }
    }

    suspend fun updateClockAnchor(wallMillis: Long, elapsedMillis: Long, tamperWarning: Boolean) {
        context.dataStore.edit {
            it[Keys.LAST_WALL] = wallMillis
            it[Keys.LAST_ELAPSED] = elapsedMillis
            it[Keys.CLOCK_TAMPER] = tamperWarning
        }
    }

    suspend fun clearClockTamperWarning() {
        context.dataStore.edit { it[Keys.CLOCK_TAMPER] = false }
    }

    suspend fun setVibrationCycleState(
        taskId: Long,
        taskName: String,
        windowEndMillis: Long,
        phase: String,
        nextPhaseMillis: Long
    ) {
        context.dataStore.edit {
            it[Keys.VIB_TASK_ID] = taskId
            it[Keys.VIB_TASK_NAME] = taskName
            it[Keys.VIB_WINDOW_END] = windowEndMillis
            it[Keys.VIB_PHASE] = phase
            it[Keys.VIB_NEXT_PHASE] = nextPhaseMillis
        }
    }

    suspend fun clearVibrationCycle() {
        setVibrationCycleState(-1L, "", 0L, "IDLE", 0L)
    }

    suspend fun setFajrAlarmState(active: Boolean, repeatCount: Int, nextRepeatMillis: Long) {
        context.dataStore.edit {
            it[Keys.FAJR_ACTIVE] = active
            it[Keys.FAJR_REPEAT_COUNT] = repeatCount
            it[Keys.FAJR_NEXT_REPEAT] = nextRepeatMillis
        }
    }

    suspend fun setNextAlarmInfo(epochMillis: Long, description: String) {
        context.dataStore.edit {
            it[Keys.NEXT_ALARM_MS] = epochMillis
            it[Keys.NEXT_ALARM_DESC] = description
        }
    }

    suspend fun setLastAlarmInfo(epochMillis: Long, description: String) {
        context.dataStore.edit {
            it[Keys.LAST_ALARM_MS] = epochMillis
            it[Keys.LAST_ALARM_DESC] = description
        }
    }

    suspend fun setTestTask(taskId: Long, startMillis: Long, endMillis: Long, name: String) {
        context.dataStore.edit {
            it[Keys.TEST_TASK_ID] = taskId
            it[Keys.TEST_START_MS] = startMillis
            it[Keys.TEST_END_MS] = endMillis
            it[Keys.TEST_TASK_NAME] = name
        }
    }

    suspend fun clearTestTask() {
        setTestTask(-1L, 0L, 0L, "")
    }

    suspend fun setLastPermissionRevokedNoticeMillis(ms: Long) {
        context.dataStore.edit { it[Keys.LAST_PERM_NOTICE_MS] = ms }
    }

    suspend fun setBlockScreenshots(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_SCREENSHOTS] = enabled }
    }

    suspend fun wipeAllForPinReset() {
        context.dataStore.edit {
            val wizardDone = it[Keys.WIZARD_DONE] ?: false
            val vivo1 = it[Keys.VIVO_AUTOSTART] ?: false
            val vivo2 = it[Keys.VIVO_BG_POWER] ?: false
            val vivo3 = it[Keys.VIVO_BG_POPUP] ?: false
            val vivo4 = it[Keys.VIVO_RECENT_LOCK] ?: false
            val vivo5 = it[Keys.VIVO_POWER_MODE] ?: false
            val lang = it[Keys.LANGUAGE] ?: "bn"
            val theme = it[Keys.THEME_MODE] ?: "system"
            it.clear()
            it[Keys.WIZARD_DONE] = wizardDone
            it[Keys.VIVO_AUTOSTART] = vivo1
            it[Keys.VIVO_BG_POWER] = vivo2
            it[Keys.VIVO_BG_POPUP] = vivo3
            it[Keys.VIVO_RECENT_LOCK] = vivo4
            it[Keys.VIVO_POWER_MODE] = vivo5
            it[Keys.LANGUAGE] = lang
            it[Keys.THEME_MODE] = theme
        }
    }
}
