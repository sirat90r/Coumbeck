package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ComebackApp
import com.example.core.CrashHandler
import com.example.core.DayScreenTimeReport
import com.example.core.PermissionManager
import com.example.core.PermissionStatusItem
import com.example.core.PinSecurity
import com.example.core.TimeGuard
import com.example.core.UsageStatsHelper
import com.example.data.db.AppLockRuleEntity
import com.example.data.db.BadgeEntity
import com.example.data.db.GeneralTaskEntity
import com.example.data.db.JournalEntryEntity
import com.example.data.db.MotivationalQuoteEntity
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.data.db.SelfControlDayEntity
import com.example.data.db.TaskDayLogEntity
import com.example.data.prefs.ManualPrayerConfig
import com.example.data.prefs.UserPrefs
import com.example.service.ChainedAlarmScheduler
import com.example.service.ComebackForegroundService
import com.example.service.LockSnapshotHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class AppGate {
    LOADING,
    PERMISSION_WIZARD,
    PERMISSION_REVOKED_GATE,
    PIN_CREATE,
    PIN_UNLOCK,
    PLAN_SELECT,
    ROUTINE_BUILDER,
    PLAN_CONFIRM,
    MAIN_TABS
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ComebackApp
    val repo = app.repo
    val prefsRepo = app.prefsRepo
    val logger = app.logger

    val prefs: StateFlow<UserPrefs> = prefsRepo.prefsFlow
        .catch { emit(UserPrefs()) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UserPrefs()
        )

    val activePlan: StateFlow<PlanEntity?> = repo.observeActivePlan()
        .catch { emit(null) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            null
        )

    val allPlans: StateFlow<List<PlanEntity>> = repo.observeAllPlans().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _draftPlan = MutableStateFlow<PlanEntity?>(null)
    val draftPlan: StateFlow<PlanEntity?> = _draftPlan.asStateFlow()

    val draftTasks: StateFlow<List<PlanTaskEntity>> = _draftPlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else repo.observeTasksForPlan(plan.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val draftLockRules: StateFlow<List<AppLockRuleEntity>> = _draftPlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else repo.observeRulesForPlan(plan.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTasks: StateFlow<List<PlanTaskEntity>> = activePlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else repo.observeTasksForPlan(plan.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLockRules: StateFlow<List<AppLockRuleEntity>> = activePlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else repo.observeRulesForPlan(plan.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayLogs: StateFlow<List<TaskDayLogEntity>> = activePlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList())
        else repo.observeLogsForDay(plan.id, LocalDate.now().toEpochDay())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePlanAllLogs: StateFlow<List<TaskDayLogEntity>> = activePlan.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else repo.observeLogsForPlan(plan.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selfControlDays: StateFlow<List<SelfControlDayEntity>> = repo.observeSelfControlDays()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generalTasks: StateFlow<List<GeneralTaskEntity>> = repo.observeGeneralTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotes: StateFlow<List<MotivationalQuoteEntity>> = repo.observeQuotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalEntries: StateFlow<List<JournalEntryEntity>> = repo.observeJournal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val badges: StateFlow<List<BadgeEntity>> = repo.observeBadges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentMetrics = repo.observeMetricsSince(LocalDate.now().toEpochDay() - 30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissionStatuses = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    val permissionStatuses: StateFlow<List<PermissionStatusItem>> = _permissionStatuses.asStateFlow()

    private val _missingCriticalPermissions = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    val missingCriticalPermissions: StateFlow<List<PermissionStatusItem>> = _missingCriticalPermissions.asStateFlow()

    private val _isPinUnlocked = MutableStateFlow(false)
    val isPinUnlocked: StateFlow<Boolean> = _isPinUnlocked.asStateFlow()

    private val _onboardingStep = MutableStateFlow(0) // 0=none, 1=planSelect, 2=routineBuilder, 3=confirm

    private val _screenTimeToday = MutableStateFlow<DayScreenTimeReport?>(null)
    val screenTimeToday: StateFlow<DayScreenTimeReport?> = _screenTimeToday.asStateFlow()

    private val _screenTimeYesterday = MutableStateFlow<DayScreenTimeReport?>(null)
    val screenTimeYesterday: StateFlow<DayScreenTimeReport?> = _screenTimeYesterday.asStateFlow()

    private val _screenTime7Days = MutableStateFlow<List<DayScreenTimeReport>>(emptyList())
    val screenTime7Days: StateFlow<List<DayScreenTimeReport>> = _screenTime7Days.asStateFlow()

    private val _lastScreenTimeUpdatedMillis = MutableStateFlow(0L)
    val lastScreenTimeUpdatedMillis: StateFlow<Long> = _lastScreenTimeUpdatedMillis.asStateFlow()

    private val _isRefreshingScreenTime = MutableStateFlow(false)
    val isRefreshingScreenTime: StateFlow<Boolean> = _isRefreshingScreenTime.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    private val _lastCrashReport = MutableStateFlow<String?>(null)
    val lastCrashReport: StateFlow<String?> = _lastCrashReport.asStateFlow()

    private val _selectedQuoteIndex = MutableStateFlow(0)
    val selectedQuoteIndex: StateFlow<Int> = _selectedQuoteIndex.asStateFlow()

    init {
        initializeApp()
    }

    fun initializeApp() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _startupError.value = null
                _lastCrashReport.value = CrashHandler.readLastCrash(app)
                repo.seedDefaultsIfEmpty()
                _draftPlan.value = repo.getDraftPlan()
                val p = prefsRepo.getSnapshot()
                _permissionStatuses.value = PermissionManager.getAllStatuses(app, p)
                _missingCriticalPermissions.value = PermissionManager.getMissingCriticalPermissions(app, p)
                _isInitialized.value = true
                shuffleQuote()
                refreshOnResumeInternal()
            } catch (t: Throwable) {
                logger.log("Startup", "Init error: ${t.message}")
                _startupError.value = t.localizedMessage ?: "অ্যাপ চালু করতে সমস্যা হয়েছে"
                _isInitialized.value = true
            }
        }
    }

    fun dismissLastCrashReport() {
        viewModelScope.launch(Dispatchers.IO) {
            CrashHandler.clearLastCrash(app)
            _lastCrashReport.value = null
        }
    }

    fun getLastCrashFile(): File = CrashHandler.getCrashFile(app)

    fun shuffleQuote() {
        val list = quotes.value
        if (list.isNotEmpty()) {
            _selectedQuoteIndex.value = (list.indices).random()
        }
    }

    fun refreshOnResume() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshOnResumeInternal()
        }
    }

    private suspend fun refreshOnResumeInternal() {
        try {
            val p = prefsRepo.getSnapshot()
            _permissionStatuses.value = PermissionManager.getAllStatuses(app, p)
            _missingCriticalPermissions.value = PermissionManager.getMissingCriticalPermissions(app, p)
            TimeGuard.checkAndAnchorClock(prefsRepo)
            repo.evaluatePlanAndCrossExpiredTasks()
            ChainedAlarmScheduler.scheduleNextChainedAlarm(app)

            val snap = LockSnapshotHolder.get()
            if (snap.hasAnyLockToday) {
                ComebackForegroundService.start(app)
            }
        } catch (t: Throwable) {
            logger.log("Resume", "refreshOnResume error: ${t.message}")
        }
    }

    fun lockAppOnPause() {
        if (prefs.value.hasPin) {
            _isPinUnlocked.value = false
        }
    }

    fun computeCurrentGate(
        p: UserPrefs,
        statuses: List<PermissionStatusItem>,
        missingCritical: List<PermissionStatusItem>,
        active: PlanEntity?,
        draft: PlanEntity?,
        pinUnlocked: Boolean,
        onboardingStep: Int,
        initialized: Boolean
    ): AppGate {
        if (!initialized || statuses.isEmpty()) return AppGate.LOADING
        if (!p.isWizardCompleted) return AppGate.PERMISSION_WIZARD
        if (missingCritical.isNotEmpty()) return AppGate.PERMISSION_REVOKED_GATE

        if (!p.hasPin) return AppGate.PIN_CREATE
        if (!pinUnlocked) return AppGate.PIN_UNLOCK

        if (active == null) {
            return when (onboardingStep) {
                2 -> if (draft != null) AppGate.ROUTINE_BUILDER else AppGate.PLAN_SELECT
                3 -> if (draft != null) AppGate.PLAN_CONFIRM else AppGate.PLAN_SELECT
                else -> AppGate.PLAN_SELECT
            }
        }

        return AppGate.MAIN_TABS
    }

    val currentOnboardingStep: StateFlow<Int> = _onboardingStep.asStateFlow()
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    fun completeWizard() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                prefsRepo.setWizardCompleted(true)
                refreshOnResumeInternal()
            } catch (t: Throwable) {
                logger.log("Wizard", "completeWizard error: ${t.message}")
            }
        }
    }

    fun setVivoStepDone(stepKey: String, done: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVivoStep(stepKey, done)
            _permissionStatuses.value = PermissionManager.getAllStatuses(app, prefsRepo.getSnapshot())
        }
    }

    fun saveAllManualPrayers(configs: List<ManualPrayerConfig>) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveAllManualPrayers(configs)
            ChainedAlarmScheduler.scheduleNextChainedAlarm(app)
            logger.log("Prayer", "Saved manual prayer schedule (${configs.size} prayers)")
        }
    }

    fun createPin(pin: String) {
        viewModelScope.launch {
            val salt = PinSecurity.generateSalt()
            val hash = PinSecurity.hashPin(pin, salt)
            prefsRepo.setPin(salt, hash)
            _isPinUnlocked.value = true
            _onboardingStep.value = 1
        }
    }

    fun verifyPin(pin: String): Boolean {
        val p = prefs.value
        val now = System.currentTimeMillis()
        if (now < p.pinLockoutUntilMillis) return false
        val ok = PinSecurity.verifyPin(pin, p.pinSalt, p.pinHash)
        viewModelScope.launch {
            if (ok) {
                prefsRepo.recordPinAttempt(0, 0L)
                _isPinUnlocked.value = true
            } else {
                val nextAttempts = p.pinFailedAttempts + 1
                val delay = PinSecurity.lockoutDelayMillis(nextAttempts)
                prefsRepo.recordPinAttempt(nextAttempts, if (delay > 0L) now + delay else 0L)
            }
        }
        return ok
    }

    fun wipeAllDataForPinReset() {
        viewModelScope.launch {
            repo.wipeAllData()
            _draftPlan.value = null
            _isPinUnlocked.value = false
            _onboardingStep.value = 1
        }
    }

    fun selectPlanAndContinue(lengthDays: Int, rewardText: String) {
        viewModelScope.launch {
            val id = repo.createDraftPlan(lengthDays, rewardText)
            _draftPlan.value = repo.getDraftPlan()
            if (id > 0L) _onboardingStep.value = 2
        }
    }

    fun addDraftTask(
        name: String,
        category: String,
        startMinute: Int,
        endMinute: Int,
        locks: List<Triple<Int, Int, List<String>>>
    ) {
        val plan = _draftPlan.value ?: return
        viewModelScope.launch {
            repo.addDraftTaskWithLocks(plan.id, name, category, startMinute, endMinute, locks)
        }
    }

    fun deleteDraftTask(taskId: Long) {
        val plan = _draftPlan.value ?: return
        viewModelScope.launch {
            repo.deleteDraftTask(plan.id, taskId)
        }
    }

    fun goToConfirmationScreen() {
        _onboardingStep.value = 3
    }

    fun backToRoutineBuilder() {
        _onboardingStep.value = 2
    }

    fun backToPlanSelect() {
        _onboardingStep.value = 1
    }

    fun confirmAndStartPlan(startTomorrow: Boolean) {
        val plan = _draftPlan.value ?: return
        viewModelScope.launch {
            repo.confirmPlan(plan.id, startTomorrow)
            _draftPlan.value = null
            _onboardingStep.value = 0
            ChainedAlarmScheduler.scheduleNextChainedAlarm(app)
            val snap = LockSnapshotHolder.get()
            if (snap.hasAnyLockToday) {
                ComebackForegroundService.start(app)
            }
        }
    }

    fun startNewPlanAfterCompletion() {
        viewModelScope.launch {
            val current = activePlan.value
            if (current != null && !current.isCompleted) {
                repo.db.planDao().updatePlan(current.copy(isCompleted = true))
            }
            _onboardingStep.value = 1
        }
    }

    fun tickTask(taskId: Long) {
        viewModelScope.launch {
            val ok = repo.tickTaskIfInWindow(taskId)
            if (ok) {
                ComebackForegroundService.start(app, ComebackForegroundService.ACTION_STOP_ALERT)
                ChainedAlarmScheduler.scheduleNextChainedAlarm(app)
            }
        }
    }

    fun pressSelfControl() {
        viewModelScope.launch {
            repo.pressSelfControlToday()
        }
    }

    fun loadScreenTimeStats() {
        if (_isRefreshingScreenTime.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshingScreenTime.value = true
            try {
                val today = LocalDate.now().toEpochDay()
                _screenTimeToday.value = UsageStatsHelper.queryDayScreenTime(app, today)
                _screenTimeYesterday.value = UsageStatsHelper.queryDayScreenTime(app, today - 1)
                val weekList = mutableListOf<DayScreenTimeReport>()
                for (d in 6 downTo 0) {
                    weekList.add(UsageStatsHelper.queryDayScreenTime(app, today - d))
                }
                _screenTime7Days.value = weekList
                _lastScreenTimeUpdatedMillis.value = System.currentTimeMillis()
            } catch (t: Throwable) {
                logger.log("ScreenTime", "Refresh error: ${t.message}")
            } finally {
                _isRefreshingScreenTime.value = false
            }
        }
    }

    fun startSystemSelfTest(testPackage: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val startMs = now + 60_000L // starts in 1 minute
            val endMs = now + 180_000L // 2-minute duration

            val startDt = java.time.Instant.ofEpochMilli(startMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
            val endDt = java.time.Instant.ofEpochMilli(endMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
            val sMin = startDt.hour * 60 + startDt.minute
            val eMin = endDt.hour * 60 + endDt.minute

            repo.db.appLockRuleDao().deleteTestRules()
            repo.db.appLockRuleDao().insertRule(
                AppLockRuleEntity(
                    planId = -99L,
                    taskId = 99999L,
                    taskName = "সিস্টেম টেস্ট",
                    startMinuteOfDay = sMin,
                    endMinuteOfDay = if (eMin == sMin) (sMin + 2) % 1440 else eMin,
                    packagesCsv = testPackage,
                    isTestRule = true,
                    testExpiresAtMillis = endMs
                )
            )
            prefsRepo.setTestTask(99999L, startMs, endMs, "সিস্টেম টেস্ট ($testPackage)")
            repo.refreshLockSnapshot()
            ChainedAlarmScheduler.scheduleNextChainedAlarm(app)
            ComebackForegroundService.start(app)
            logger.log("SelfTest", "Scheduled 2-min test in 1 min for $testPackage")
        }
    }

    suspend fun readDiagnosticLogs(): List<String> = withContext(Dispatchers.IO) { logger.readLines() }
}
