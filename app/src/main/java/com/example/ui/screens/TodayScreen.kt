package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppStrings
import com.example.data.db.AppLockRuleEntity
import com.example.data.db.MotivationalQuoteEntity
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.data.db.SelfControlDayEntity
import com.example.data.db.TaskDayLogEntity
import com.example.data.db.TaskDayStatus
import com.example.data.prefs.ManualPrayerConfig
import com.example.data.prefs.UserPrefs
import com.example.ui.components.ComebackCard
import com.example.ui.theme.LocalComebackColors
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

@Composable
fun TodayScreen(
    prefs: UserPrefs,
    plan: PlanEntity?,
    tasks: List<PlanTaskEntity>,
    lockRules: List<AppLockRuleEntity>,
    todayLogs: List<TaskDayLogEntity>,
    allPlanLogs: List<TaskDayLogEntity>,
    selfControlDays: List<SelfControlDayEntity>,
    quotes: List<MotivationalQuoteEntity>,
    selectedQuoteIdx: Int,
    curStreak: Int,
    bestStreak: Int,
    onTickTask: (Long) -> Unit,
    onPressSelfControl: () -> Unit,
    onShuffleQuote: () -> Unit,
    onAddQuote: (String) -> Unit,
    onUpdateQuote: (MotivationalQuoteEntity, String) -> Unit,
    onDeleteQuote: (MotivationalQuoteEntity) -> Unit,
    onSetQuoteMode: (String) -> Unit,
    onDismissClockTamper: () -> Unit,
    onStartNewPlanAfterEnd: () -> Unit
) {
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"

    // Live clock ticks ONLY while TodayScreen is visible
    var nowDt by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowDt = LocalDateTime.now()
            delay(1000L)
        }
    }

    val today = nowDt.toLocalDate()
    val todayEpoch = today.toEpochDay()
    val nowTime = nowDt.toLocalTime()
    val nowMinute = nowTime.hour * 60 + nowTime.minute

    // Collapsed by default to a single row showing the current week
    var calendarExpanded by remember { mutableStateOf(false) }
    var showQuoteManager by remember { mutableStateOf(false) }

    val logsMap = remember(todayLogs) { todayLogs.associateBy { it.taskId } }
    val doneCount = remember(tasks, logsMap) {
        tasks.count { logsMap[it.id]?.status == TaskDayStatus.DONE }
    }
    val todayPct = if (tasks.isEmpty()) 0 else (doneCount * 100) / tasks.size

    val scTodayDone = remember(selfControlDays, todayEpoch) {
        selfControlDays.any { it.epochDay == todayEpoch && it.kept }
    }
    val canPressSelfControl = !scTodayDone && nowMinute >= prefs.selfControlWindowStartMinute

    val filteredQuotes = remember(quotes, prefs.quoteMode) {
        when (prefs.quoteMode) {
            "defaults" -> quotes.filter { !it.isCustom }
            "own" -> quotes.filter { it.isCustom }.ifEmpty { quotes }
            else -> quotes
        }
    }
    val activeQuote = filteredQuotes.getOrNull(
        if (filteredQuotes.isEmpty()) 0 else selectedQuoteIdx % filteredQuotes.size
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Clock tamper notice if triggered
        if (prefs.clockTamperWarning) {
            item {
                ComebackCard(containerColor = c.lightRed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (en) "System clock was moved backwards. Previous task states remain locked."
                            else "ফোনের ঘড়ি পেছানো হয়েছে। পূর্বের কাজের হিসাব অপরিবর্তিত থাকবে।",
                            color = c.red,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissClockTamper) {
                            Text(if (en) "OK" else "ঠিক আছে", color = c.red)
                        }
                    }
                }
            }
        }

        // Top Greeting, Live Clock, Date + 64dp Round Red Self-Control Button
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "COMEBACK",
                    color = c.green,
                    fontSize = 11.sp,
                    letterSpacing = 2.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = AppStrings.t("greeting", lang),
                    color = c.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = AppStrings.greetingPart(nowTime.hour, lang),
                    color = c.muted,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val (clockStr, periodStr) = AppStrings.formatTime12hWithSeconds(nowTime, lang)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = clockStr,
                                color = c.ink,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = periodStr,
                                color = c.muted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = AppStrings.formatDateFull(today, lang),
                            color = c.muted,
                            fontSize = 12.sp
                        )
                    }

                    // Round red 64dp Self-Control button + streak at right
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                scTodayDone -> c.green
                                canPressSelfControl -> c.red
                                else -> c.red.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canPressSelfControl) { onPressSelfControl() }
                                .testTag("self_control_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                Text(
                                    text = if (scTodayDone) "✓" else AppStrings.t("self_control", lang),
                                    color = Color.White,
                                    fontSize = if (scTodayDone) 22.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 13.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = AppStrings.digits(curStreak, lang),
                                color = c.ink,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (en) "Streak" else "ধারাবাহিক",
                                color = c.muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Compact Calendar: single current-week row by default, expandable to full month
                CompactCalendarCard(
                    today = today,
                    expanded = calendarExpanded,
                    onToggleExpand = { calendarExpanded = !calendarExpanded },
                    plan = plan,
                    tasksCount = tasks.size,
                    allPlanLogs = allPlanLogs,
                    selfControlDays = selfControlDays,
                    lang = lang
                )
            }
        }

        // Manual Two-Column Prayer Times Card (no inner boxes)
        item {
            ManualPrayerSummaryCard(
                prayers = prefs.manualPrayers,
                nowTime = nowTime,
                lang = lang
            )
        }

        // Green Plan Progress Card
        if (plan != null) {
            item {
                val dayNum = (todayEpoch - plan.startDateEpochDay + 1).coerceIn(1L, plan.lengthDays.toLong()).toInt()
                val isBeforeStart = todayEpoch < plan.startDateEpochDay
                val isFinished = todayEpoch > plan.endDateEpochDay || plan.isCompleted

                ComebackCard(containerColor = c.green) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBeforeStart) {
                                if (en) "Plan starts tomorrow" else "প্ল্যান আগামীকাল শুরু হবে"
                            } else if (isFinished) {
                                if (en) "Plan Completed!" else "প্ল্যান সম্পন্ন হয়েছে!"
                            } else {
                                "${AppStrings.t("plan_word", lang)} · ${AppStrings.t("day_word", lang)} ${
                                    AppStrings.digits(dayNum, lang)
                                }/${AppStrings.digits(plan.lengthDays, lang)}"
                            },
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${AppStrings.digits(todayPct, lang)}%",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { todayPct / 100f },
                        color = c.gold,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (en) "$doneCount of ${tasks.size} tasks completed today"
                        else "আজ ${AppStrings.digits(doneCount)}/${AppStrings.digits(tasks.size)}টি কাজ সম্পন্ন",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp
                    )

                    if (isFinished) {
                        Spacer(Modifier.height(10.dp))
                        val completedDays = (plan.startDateEpochDay..plan.endDateEpochDay).count { d ->
                            val dayLogs = allPlanLogs.filter { it.epochDay == d }
                            tasks.isNotEmpty() && tasks.all { t -> dayLogs.any { it.taskId == t.id && it.status == TaskDayStatus.DONE } }
                        }
                        if (plan.rewardText.isNotBlank()) {
                            val unlocked = completedDays == plan.lengthDays
                            Text(
                                text = if (unlocked) "পুরস্কার উন্মুক্ত: ${plan.rewardText}"
                                else "পুরস্কার আনলক হয়নি (${AppStrings.digits(completedDays)}/${AppStrings.digits(plan.lengthDays)} দিন)",
                                color = c.gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Button(
                            onClick = onStartNewPlanAfterEnd,
                            colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (en) "Start New Plan" else "নতুন প্ল্যান শুরু করুন")
                        }
                    }
                }
            }
        }

        // Motivational Quote Box
        item {
            ComebackCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = c.gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (en) "Daily Reflection" else "প্রেরণা",
                            color = c.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row {
                        IconButton(onClick = { showQuoteManager = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "উক্তি পরিচালনা", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShuffleQuote) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "নতুন উক্তি", tint = c.green, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text(
                    text = activeQuote?.let { if (en) it.textEn else it.textBn }
                        ?: "প্রতিদিন নিজেকে একটু একটু করে গড়ে তুলুন।",
                    color = c.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp
                )
            }
        }

        // Task List (strictly immutable after confirmation — no add/edit/delete)
        items(tasks, key = { it.id }) { task ->
            val log = logsMap[task.id]
            val taskLocks = remember(lockRules, task.id) {
                lockRules.filter { it.taskId == task.id }
            }
            val isBeforePlan = plan != null && todayEpoch < plan.startDateEpochDay
            val status = when {
                log?.status == TaskDayStatus.DONE -> TaskDayStatus.DONE
                log?.status == TaskDayStatus.MISSED -> TaskDayStatus.MISSED
                isBeforePlan -> -1 // upcoming
                nowMinute < task.startMinuteOfDay -> -1 // upcoming
                nowMinute in task.startMinuteOfDay until task.endMinuteOfDay -> 0 // active now
                else -> TaskDayStatus.MISSED
            }

            TaskRowCard(
                task = task,
                status = status,
                taskLocks = taskLocks,
                lang = lang,
                onTick = { onTickTask(task.id) }
            )
        }
    }

    if (showQuoteManager) {
        QuoteManagerDialog(
            quotes = quotes,
            quoteMode = prefs.quoteMode,
            lang = lang,
            onDismiss = { showQuoteManager = false },
            onAdd = onAddQuote,
            onUpdate = onUpdateQuote,
            onDelete = onDeleteQuote,
            onSetMode = onSetQuoteMode
        )
    }
}

@Composable
private fun TaskRowCard(
    task: PlanTaskEntity,
    status: Int, // 1=DONE, 2=MISSED, 0=ACTIVE, -1=UPCOMING
    taskLocks: List<AppLockRuleEntity>,
    lang: String,
    onTick: () -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"

    val statusText = when (status) {
        TaskDayStatus.DONE -> AppStrings.t("status_done", lang)
        TaskDayStatus.MISSED -> AppStrings.t("status_missed", lang)
        0 -> AppStrings.t("status_active", lang)
        else -> AppStrings.t("status_upcoming", lang)
    }

    ComebackCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 44dp round button
            val canTap = status == 0
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        when (status) {
                            TaskDayStatus.DONE -> c.green
                            TaskDayStatus.MISSED -> c.lightRed
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = 2.dp,
                        color = when (status) {
                            TaskDayStatus.DONE -> c.green
                            TaskDayStatus.MISSED -> Color.Transparent
                            0 -> c.green
                            else -> c.greyRing
                        },
                        shape = CircleShape
                    )
                    .clickable(enabled = canTap) { onTick() }
                    .testTag("task_tick_btn_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                when (status) {
                    TaskDayStatus.DONE -> Icon(
                        Icons.Outlined.Check,
                        contentDescription = statusText,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    TaskDayStatus.MISSED -> Icon(
                        Icons.Outlined.Close,
                        contentDescription = statusText,
                        tint = c.red,
                        modifier = Modifier.size(22.dp)
                    )
                    0 -> Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(c.green.copy(alpha = 0.25f))
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.name,
                        color = c.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = c.track
                    ) {
                        Text(
                            text = task.category,
                            color = c.muted,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${AppStrings.formatMinute12h(task.startMinuteOfDay, lang)} - ${
                        AppStrings.formatMinute12h(task.endMinuteOfDay, lang)
                    } · $statusText",
                    color = when (status) {
                        TaskDayStatus.DONE -> c.green
                        TaskDayStatus.MISSED -> c.red
                        0 -> c.green
                        else -> c.muted
                    },
                    fontSize = 12.sp,
                    fontWeight = if (status == 0) FontWeight.SemiBold else FontWeight.Normal
                )
                if (taskLocks.isNotEmpty()) {
                    val firstLock = taskLocks.minByOrNull { it.startMinuteOfDay }!!
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.red, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (en) "Lock: ${AppStrings.formatMinute12h(firstLock.startMinuteOfDay, lang)}"
                            else "অ্যাপ লক: ${AppStrings.formatMinute12h(firstLock.startMinuteOfDay, lang)} - ${
                                AppStrings.formatMinute12h(firstLock.endMinuteOfDay, lang)
                            }",
                            color = c.red,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualPrayerSummaryCard(
    prayers: List<ManualPrayerConfig>,
    nowTime: LocalTime,
    lang: String
) {
    val c = LocalComebackColors.current
    val en = lang == "en"

    val byKey = remember(prayers) { prayers.associateBy { it.key } }
    val (nextPrayer, millisUntil) = remember(prayers, nowTime.hour, nowTime.minute, nowTime.second) {
        ManualPrayerConfig.findNext(prayers, nowTime)
    }

    val leftKeys = listOf("fajr", "dhuhr", "asr")
    val rightKeys = listOf("maghrib", "isha")

    val totalMin = (millisUntil / 60_000L).coerceAtLeast(0L)
    val hrs = totalMin / 60L
    val mins = totalMin % 60L
    val countdownText = if (en) {
        if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    } else {
        if (hrs > 0) "${AppStrings.digits(hrs, lang)} ঘণ্টা ${AppStrings.digits(mins, lang)} মিনিট"
        else "${AppStrings.digits(mins, lang)} মিনিট"
    }

    ComebackCard {
        Text(
            text = "${if (en) "Next prayer" else "পরের নামাজ"}: ${AppStrings.prayerName(nextPrayer.key, lang)} · $countdownText",
            color = c.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                leftKeys.forEach { key ->
                    val cfg = byKey[key] ?: ManualPrayerConfig(key, ManualPrayerConfig.DEFAULT_TIMES[key] ?: 300)
                    PrayerLineItem(
                        name = AppStrings.prayerName(key, lang),
                        timeMinute = cfg.normalizedTimeMinute,
                        isNext = nextPrayer.key == key,
                        lang = lang
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rightKeys.forEach { key ->
                    val cfg = byKey[key] ?: ManualPrayerConfig(key, ManualPrayerConfig.DEFAULT_TIMES[key] ?: 1030)
                    PrayerLineItem(
                        name = AppStrings.prayerName(key, lang),
                        timeMinute = cfg.normalizedTimeMinute,
                        isNext = nextPrayer.key == key,
                        lang = lang
                    )
                }
            }
        }
    }
}

@Composable
private fun PrayerLineItem(
    name: String,
    timeMinute: Int,
    isNext: Boolean,
    lang: String
) {
    val c = LocalComebackColors.current
    val h12 = if ((timeMinute / 60) % 12 == 0) 12 else (timeMinute / 60) % 12
    val raw = String.format(Locale.US, "%d:%02d", h12, timeMinute % 60)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            color = if (isNext) c.green else c.muted,
            fontSize = 13.sp,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isNext) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(c.gold)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = AppStrings.digits(raw, lang),
                color = if (isNext) c.ink else c.ink.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CompactCalendarCard(
    today: LocalDate,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    plan: PlanEntity?,
    tasksCount: Int,
    allPlanLogs: List<TaskDayLogEntity>,
    selfControlDays: List<SelfControlDayEntity>,
    lang: String
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    val ym = YearMonth.from(today)
    val scSet = remember(selfControlDays) {
        selfControlDays.filter { it.kept }.map { it.epochDay }.toHashSet()
    }
    val logsByDay = remember(allPlanLogs) { allPlanLogs.groupBy { it.epochDay } }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) {
                        if (en) "Monthly Calendar" else "মাসিক ক্যালেন্ডার"
                    } else {
                        if (en) "This Week" else "এই সপ্তাহ"
                    },
                    color = c.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (expanded) (if (en) "Hide" else "সঙ্কুচিত") else (if (en) "Full month" else "পুরো মাস"),
                        color = c.green,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = "ক্যালেন্ডার টগল",
                        tint = c.green,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            if (!expanded) {
                val weekStart = today.with(DayOfWeek.MONDAY)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (off in 0L..6L) {
                        val date = weekStart.plusDays(off)
                        CompactCalendarCell(
                            date = date,
                            today = today,
                            plan = plan,
                            tasksCount = tasksCount,
                            logsByDay = logsByDay,
                            scSet = scSet,
                            lang = lang
                        )
                    }
                }
            } else {
                val daysInMonth = ym.lengthOfMonth()
                val firstDayOffset = ym.atDay(1).dayOfWeek.value - 1
                val totalCells = firstDayOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (col in 0 until 7) {
                                val dayNum = r * 7 + col - firstDayOffset + 1
                                if (dayNum < 1 || dayNum > daysInMonth) {
                                    Spacer(Modifier.size(26.dp))
                                } else {
                                    CompactCalendarCell(
                                        date = ym.atDay(dayNum),
                                        today = today,
                                        plan = plan,
                                        tasksCount = tasksCount,
                                        logsByDay = logsByDay,
                                        scSet = scSet,
                                        lang = lang
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCalendarCell(
    date: LocalDate,
    today: LocalDate,
    plan: PlanEntity?,
    tasksCount: Int,
    logsByDay: Map<Long, List<TaskDayLogEntity>>,
    scSet: Set<Long>,
    lang: String
) {
    val c = LocalComebackColors.current
    val epoch = date.toEpochDay()
    val isToday = date == today
    val hasSc = epoch in scSet
    val inPlan = plan != null && epoch in plan.startDateEpochDay..plan.endDateEpochDay
    val dayLogs = logsByDay[epoch].orEmpty()
    val allDone = inPlan && tasksCount > 0 && dayLogs.count { it.status == TaskDayStatus.DONE } == tasksCount
    val anyMissed = inPlan && epoch <= today.toEpochDay() && dayLogs.any { it.status == TaskDayStatus.MISSED }

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(
                when {
                    allDone -> c.softGreen
                    anyMissed -> c.lightRed
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (isToday) 1.5.dp else 0.dp,
                color = if (isToday) c.green else Color.Transparent,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = AppStrings.digits(date.dayOfMonth, lang),
            color = when {
                allDone -> c.green
                anyMissed -> c.red
                else -> c.ink
            },
            fontSize = 11.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            lineHeight = 11.sp
        )
        when {
            allDone -> Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = c.green.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
            )
            anyMissed -> Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = null,
                tint = c.red.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
            )
        }
        if (hasSc) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp)
                    .size(5.dp)
                    .border(1.dp, c.red, CircleShape)
            )
        }
    }
}

@Composable
private fun QuoteManagerDialog(
    quotes: List<MotivationalQuoteEntity>,
    quoteMode: String,
    lang: String,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onUpdate: (MotivationalQuoteEntity, String) -> Unit,
    onDelete: (MotivationalQuoteEntity) -> Unit,
    onSetMode: (String) -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var newText by remember { mutableStateOf("") }
    var editingQuote by remember { mutableStateOf<MotivationalQuoteEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Motivational Quotes" else "প্রেরণামূলক উক্তি", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "defaults" to (if (en) "Default" else "ডিফল্ট"),
                        "own" to (if (en) "Own" else "নিজের"),
                        "both" to (if (en) "Both" else "উভয়")
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = quoteMode == mode,
                            onClick = { onSetMode(mode) },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newText,
                    onValueChange = { newText = it },
                    label = {
                        Text(
                            if (editingQuote != null) (if (en) "Edit quote" else "উক্তি সম্পাদনা")
                            else (if (en) "Add your quote" else "নতুন উক্তি লিখুন")
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        if (newText.isNotBlank()) {
                            val ed = editingQuote
                            if (ed != null) {
                                onUpdate(ed, newText)
                                editingQuote = null
                            } else {
                                onAdd(newText)
                            }
                            newText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.green)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (editingQuote != null) (if (en) "Save" else "সংরক্ষণ") else (if (en) "Add" else "যোগ করুন"))
                }

                Spacer(Modifier.height(10.dp))
                val customQuotes = quotes.filter { it.isCustom }
                customQuotes.take(6).forEach { q ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(q.textBn, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            editingQuote = q
                            newText = q.textBn
                        }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "সম্পাদনা", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDelete(q) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "মুছুন", tint = c.red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (en) "Close" else "বন্ধ করুন")
            }
        }
    )
}
