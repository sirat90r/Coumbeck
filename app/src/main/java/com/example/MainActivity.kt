package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.AppStrings
import com.example.service.AppBlockActivity
import com.example.service.LockSnapshotHolder
import com.example.ui.AppGate
import com.example.ui.MainViewModel
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackLogo
import com.example.ui.screens.GeneralTasksScreen
import com.example.ui.screens.PermissionWizardScreen
import com.example.ui.screens.PinScreen
import com.example.ui.screens.PlanConfirmationScreen
import com.example.ui.screens.PlanSelectionScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoutineBuilderScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.ComebackTheme
import com.example.ui.theme.LocalComebackColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @Volatile
    private var isFirstFrameReady = false

    @Volatile
    private var splashTimedOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Dismiss splash as soon as first Compose frame is drawn, with a strict 2-second timeout
        splashScreen.setKeepOnScreenCondition { !isFirstFrameReady && !splashTimedOut }
        lifecycleScope.launch {
            delay(2000L)
            splashTimedOut = true
        }

        enableEdgeToEdge()

        setContent {
            SideEffect {
                isFirstFrameReady = true
            }

            val prefs by viewModel.prefs.collectAsStateWithLifecycle()
            val initialized by viewModel.isInitialized.collectAsStateWithLifecycle()
            val startupError by viewModel.startupError.collectAsStateWithLifecycle()
            val lastCrashReport by viewModel.lastCrashReport.collectAsStateWithLifecycle()
            val statuses by viewModel.permissionStatuses.collectAsStateWithLifecycle()
            val missingCritical by viewModel.missingCriticalPermissions.collectAsStateWithLifecycle()
            val activePlan by viewModel.activePlan.collectAsStateWithLifecycle()
            val allPlans by viewModel.allPlans.collectAsStateWithLifecycle()
            val draftPlan by viewModel.draftPlan.collectAsStateWithLifecycle()
            val draftTasks by viewModel.draftTasks.collectAsStateWithLifecycle()
            val draftLockRules by viewModel.draftLockRules.collectAsStateWithLifecycle()
            val activeTasks by viewModel.activeTasks.collectAsStateWithLifecycle()
            val activeLockRules by viewModel.activeLockRules.collectAsStateWithLifecycle()
            val todayLogs by viewModel.todayLogs.collectAsStateWithLifecycle()
            val allPlanLogs by viewModel.activePlanAllLogs.collectAsStateWithLifecycle()
            val selfControlDays by viewModel.selfControlDays.collectAsStateWithLifecycle()
            val generalTasks by viewModel.generalTasks.collectAsStateWithLifecycle()
            val quotes by viewModel.quotes.collectAsStateWithLifecycle()
            val selectedQuoteIdx by viewModel.selectedQuoteIndex.collectAsStateWithLifecycle()
            val journalEntries by viewModel.journalEntries.collectAsStateWithLifecycle()
            val badges by viewModel.badges.collectAsStateWithLifecycle()
            val recentMetrics by viewModel.recentMetrics.collectAsStateWithLifecycle()
            val pinUnlocked by viewModel.isPinUnlocked.collectAsStateWithLifecycle()
            val onboardingStep by viewModel.currentOnboardingStep.collectAsStateWithLifecycle()
            val stToday by viewModel.screenTimeToday.collectAsStateWithLifecycle()
            val stYesterday by viewModel.screenTimeYesterday.collectAsStateWithLifecycle()
            val st7Days by viewModel.screenTime7Days.collectAsStateWithLifecycle()
            val stLastUpdated by viewModel.lastScreenTimeUpdatedMillis.collectAsStateWithLifecycle()
            val stRefreshing by viewModel.isRefreshingScreenTime.collectAsStateWithLifecycle()

            // Toggle FLAG_SECURE dynamically based on Profile "স্ক্রিনশট নিষিদ্ধ" setting
            LaunchedEffect(prefs.blockScreenshots) {
                try {
                    if (prefs.blockScreenshots) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                } catch (_: Throwable) {
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            viewModel.refreshOnResume()
                            val nowMs = System.currentTimeMillis()
                            val todayDay = LocalDate.now().toEpochDay()
                            val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
                            if (LockSnapshotHolder.get().computeBlockedPackagesAt(nowMs, todayDay, nowMin).isEmpty()) {
                                try {
                                    sendBroadcast(
                                        Intent(AppBlockActivity.ACTION_DISMISS_IF_INACTIVE)
                                            .setPackage(packageName)
                                    )
                                } catch (_: Throwable) {
                                }
                            }
                        }
                        Lifecycle.Event.ON_STOP -> viewModel.lockAppOnPause()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            val gate = viewModel.computeCurrentGate(
                p = prefs,
                statuses = statuses,
                missingCritical = missingCritical,
                active = activePlan,
                draft = draftPlan,
                pinUnlocked = pinUnlocked,
                onboardingStep = onboardingStep,
                initialized = initialized
            )

            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val todayEpoch = LocalDate.now().toEpochDay()
            val (curStreak, bestStreak) = remember(selfControlDays, todayEpoch) {
                viewModel.repo.computeSelfControlStreaks(selfControlDays, todayEpoch)
            }

            ComebackTheme(themeMode = prefs.themeMode) {
                val c = LocalComebackColors.current

                // Root Box ALWAYS draws solid cream (#F6F2E9) or dark (#14201B) background behind everything
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(c.background)
                ) {
                    if (startupError != null) {
                        ErrorFallbackScreen(
                            errorText = startupError!!,
                            onRetry = { viewModel.initializeApp() }
                        )
                    } else {
                        when (gate) {
                            AppGate.LOADING -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(c.background),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    ComebackLogo(size = 84.dp)
                                    Spacer(Modifier.height(18.dp))
                                    CircularProgressIndicator(color = c.green)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "লোড হচ্ছে...",
                                        color = c.muted,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            AppGate.PERMISSION_WIZARD -> {
                                PermissionWizardScreen(
                                    isRevokedGate = false,
                                    statuses = statuses,
                                    prefs = prefs,
                                    vm = viewModel
                                )
                            }

                            AppGate.PERMISSION_REVOKED_GATE -> {
                                PermissionWizardScreen(
                                    isRevokedGate = true,
                                    statuses = statuses,
                                    prefs = prefs,
                                    vm = viewModel
                                )
                            }

                            AppGate.PIN_CREATE -> {
                                PinScreen(
                                    isCreating = true,
                                    prefs = prefs,
                                    onPinCreated = { viewModel.createPin(it) },
                                    onVerifyPin = { false },
                                    onWipeAllData = { viewModel.wipeAllDataForPinReset() }
                                )
                            }

                            AppGate.PIN_UNLOCK -> {
                                PinScreen(
                                    isCreating = false,
                                    prefs = prefs,
                                    onPinCreated = {},
                                    onVerifyPin = { viewModel.verifyPin(it) },
                                    onWipeAllData = { viewModel.wipeAllDataForPinReset() }
                                )
                            }

                            AppGate.PLAN_SELECT -> {
                                PlanSelectionScreen(
                                    lang = prefs.language,
                                    onContinue = { days, reward -> viewModel.selectPlanAndContinue(days, reward) }
                                )
                            }

                            AppGate.ROUTINE_BUILDER -> {
                                val dPlan = draftPlan
                                if (dPlan != null) {
                                    BackHandler { viewModel.backToPlanSelect() }
                                    RoutineBuilderScreen(
                                        plan = dPlan,
                                        tasks = draftTasks,
                                        lockRules = draftLockRules,
                                        lang = prefs.language,
                                        onAddTask = { n, cat, s, e, locks ->
                                            viewModel.addDraftTask(n, cat, s, e, locks)
                                        },
                                        onDeleteTask = { id -> viewModel.deleteDraftTask(id) },
                                        onBack = { viewModel.backToPlanSelect() },
                                        onNextConfirm = { viewModel.goToConfirmationScreen() }
                                    )
                                } else {
                                    PlanSelectionScreen(
                                        lang = prefs.language,
                                        onContinue = { days, reward -> viewModel.selectPlanAndContinue(days, reward) }
                                    )
                                }
                            }

                            AppGate.PLAN_CONFIRM -> {
                                val dPlan = draftPlan
                                if (dPlan != null) {
                                    BackHandler { viewModel.backToRoutineBuilder() }
                                    PlanConfirmationScreen(
                                        plan = dPlan,
                                        tasks = draftTasks,
                                        lockRules = draftLockRules,
                                        lang = prefs.language,
                                        onBack = { viewModel.backToRoutineBuilder() },
                                        onConfirmStart = { tomorrow -> viewModel.confirmAndStartPlan(tomorrow) }
                                    )
                                } else {
                                    PlanSelectionScreen(
                                        lang = prefs.language,
                                        onContinue = { days, reward -> viewModel.selectPlanAndContinue(days, reward) }
                                    )
                                }
                            }

                            AppGate.MAIN_TABS -> {
                                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                                if (selectedTab != 0) {
                                    BackHandler { selectedTab = 0 }
                                }

                                Scaffold(
                                    containerColor = c.background,
                                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                    bottomBar = {
                                        ComebackBottomBar(
                                            selectedTab = selectedTab,
                                            lang = prefs.language,
                                            onSelect = { selectedTab = it }
                                        )
                                    }
                                ) { innerPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(c.background)
                                            .padding(innerPadding)
                                            .windowInsetsPadding(WindowInsets.statusBars)
                                    ) {
                                        when (selectedTab) {
                                            0 -> TodayScreen(
                                                prefs = prefs,
                                                plan = activePlan,
                                                tasks = activeTasks,
                                                lockRules = activeLockRules,
                                                todayLogs = todayLogs,
                                                allPlanLogs = allPlanLogs,
                                                selfControlDays = selfControlDays,
                                                quotes = quotes,
                                                selectedQuoteIdx = selectedQuoteIdx,
                                                curStreak = curStreak,
                                                bestStreak = bestStreak,
                                                onTickTask = { viewModel.tickTask(it) },
                                                onPressSelfControl = { viewModel.pressSelfControl() },
                                                onShuffleQuote = { viewModel.shuffleQuote() },
                                                onAddQuote = { scope.launch { viewModel.repo.addCustomQuote(it) } },
                                                onUpdateQuote = { q, txt -> scope.launch { viewModel.repo.updateQuote(q, txt) } },
                                                onDeleteQuote = { q -> scope.launch { viewModel.repo.deleteQuote(q) } },
                                                onSetQuoteMode = { m -> scope.launch { viewModel.prefsRepo.setQuoteMode(m) } },
                                                onDismissClockTamper = { scope.launch { viewModel.prefsRepo.clearClockTamperWarning() } },
                                                onStartNewPlanAfterEnd = { viewModel.startNewPlanAfterCompletion() }
                                            )

                                            1 -> GeneralTasksScreen(
                                                tasks = generalTasks,
                                                lang = prefs.language,
                                                onAdd = { title, min -> scope.launch { viewModel.repo.addGeneralTask(title, min) } },
                                                onToggle = { t -> scope.launch { viewModel.repo.toggleGeneralTask(t) } },
                                                onUpdate = { t -> scope.launch { viewModel.repo.updateGeneralTask(t) } },
                                                onDelete = { t -> scope.launch { viewModel.repo.deleteGeneralTask(t) } }
                                            )

                                            2 -> StatsScreen(
                                                prefs = prefs,
                                                allPlans = allPlans,
                                                activePlan = activePlan,
                                                tasks = activeTasks,
                                                allPlanLogs = allPlanLogs,
                                                todayLogs = todayLogs,
                                                selfControlDays = selfControlDays,
                                                badges = badges,
                                                metrics = recentMetrics,
                                                screenTimeToday = stToday,
                                                screenTimeYesterday = stYesterday,
                                                screenTime7Days = st7Days,
                                                lastScreenTimeUpdatedMillis = stLastUpdated,
                                                isRefreshingScreenTime = stRefreshing,
                                                curStreak = curStreak,
                                                bestStreak = bestStreak,
                                                onLoadScreenTime = { viewModel.loadScreenTimeStats() },
                                                onSaveWeeklyReview = { title, content ->
                                                    scope.launch { viewModel.repo.saveJournalEntry(title, content, true) }
                                                }
                                            )

                                            3 -> ProfileScreen(
                                                prefs = prefs,
                                                activePlan = activePlan,
                                                tasks = activeTasks,
                                                allPlanLogs = allPlanLogs,
                                                permissionStatuses = statuses,
                                                journalEntries = journalEntries,
                                                vm = viewModel
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Show last uncaught crash log dialog on next launch with "লগ শেয়ার করুন"
                    if (lastCrashReport != null) {
                        CrashReportDialog(
                            reportText = lastCrashReport!!,
                            onShare = {
                                try {
                                    val file = viewModel.getLastCrashFile()
                                    if (file.exists()) {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_TEXT, lastCrashReport)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "ক্র্যাশ লগ শেয়ার করুন"))
                                    } else {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, lastCrashReport)
                                        }
                                        context.startActivity(Intent.createChooser(share, "ক্র্যাশ লগ শেয়ার করুন"))
                                    }
                                } catch (_: Throwable) {
                                }
                            },
                            onDismiss = { viewModel.dismissLastCrashReport() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorFallbackScreen(
    errorText: String,
    onRetry: () -> Unit
) {
    val c = LocalComebackColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ComebackCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = c.red,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "স্ক্রিন লোড করতে সমস্যা হয়েছে",
                    color = c.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorText,
                    color = c.muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("আবার চেষ্টা করুন", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CrashReportDialog(
    reportText: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalComebackColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "পূর্ববর্তী ক্র্যাশ লগ পাওয়া গেছে",
                fontWeight = FontWeight.Bold,
                color = c.red
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "অ্যাপটি শেষবার অপ্রত্যাশিতভাবে বন্ধ হয়েছিল। নিচের লগটি শেয়ার করে সমস্যাটি জানাতে পারেন।",
                    fontSize = 13.sp,
                    color = c.ink
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = c.background,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Text(
                        text = reportText.take(2000),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = c.ink,
                        modifier = Modifier
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color.White)
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("লগ শেয়ার করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বন্ধ করুন")
            }
        }
    )
}

private data class NavTabItem(
    val index: Int,
    val labelKey: String,
    val icon: ImageVector
)

@Composable
private fun ComebackBottomBar(
    selectedTab: Int,
    lang: String,
    onSelect: (Int) -> Unit
) {
    val c = LocalComebackColors.current
    val items = listOf(
        NavTabItem(0, "tab_today", Icons.Outlined.Home),
        NavTabItem(1, "tab_general", Icons.Outlined.Checklist),
        NavTabItem(2, "tab_stats", Icons.Outlined.BarChart),
        NavTabItem(3, "tab_profile", Icons.Outlined.Person)
    )

    Surface(
        color = c.card,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { item ->
                val active = selectedTab == item.index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onSelect(item.index) }
                        .testTag("bottom_tab_${item.index}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(3.dp)
                            .background(if (active) c.gold else Color.Transparent)
                    )
                    Spacer(Modifier.height(7.dp))
                    Icon(
                        imageVector = item.icon,
                        contentDescription = AppStrings.t(item.labelKey, lang),
                        tint = if (active) c.green else c.muted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = AppStrings.t(item.labelKey, lang),
                        color = if (active) c.green else c.muted,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
