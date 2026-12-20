package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AppStrings
import com.example.core.DayScreenTimeReport
import com.example.data.db.BadgeEntity
import com.example.data.db.EventMetricEntity
import com.example.data.db.EventMetricType
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.data.db.SelfControlDayEntity
import com.example.data.db.TaskDayLogEntity
import com.example.data.db.TaskDayStatus
import com.example.data.prefs.UserPrefs
import com.example.ui.components.AppThumbnail
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackScreenHeader
import com.example.ui.theme.LocalComebackColors
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    prefs: UserPrefs,
    allPlans: List<PlanEntity>,
    activePlan: PlanEntity?,
    tasks: List<PlanTaskEntity>,
    allPlanLogs: List<TaskDayLogEntity>,
    todayLogs: List<TaskDayLogEntity>,
    selfControlDays: List<SelfControlDayEntity>,
    badges: List<BadgeEntity>,
    metrics: List<EventMetricEntity>,
    screenTimeToday: DayScreenTimeReport?,
    screenTimeYesterday: DayScreenTimeReport?,
    screenTime7Days: List<DayScreenTimeReport>,
    lastScreenTimeUpdatedMillis: Long,
    isRefreshingScreenTime: Boolean,
    curStreak: Int,
    bestStreak: Int,
    onLoadScreenTime: () -> Unit,
    onSaveWeeklyReview: (String, String) -> Unit
) {
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-refresh screen time immediately and every 10 minutes ONLY while Stats screen is visible
    LaunchedEffect(Unit) {
        onLoadScreenTime()
        while (true) {
            delay(10 * 60_000L)
            onLoadScreenTime()
        }
    }

    // Refresh screen time every time user returns to app while on Stats screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onLoadScreenTime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()

    // Usage metrics
    val totalActiveDays = remember(allPlanLogs, selfControlDays) {
        (allPlanLogs.filter { it.status == TaskDayStatus.DONE }.map { it.epochDay } +
            selfControlDays.map { it.epochDay }).distinct().size
    }
    val completedPlansByLen = remember(allPlans) {
        val done = allPlans.filter { it.isCompleted }
        listOf(7, 21, 41, 90).associateWith { len -> done.count { it.lengthDays == len } }
    }

    // Today's progress
    val todayDone = todayLogs.count { it.status == TaskDayStatus.DONE }
    val todayPct = if (tasks.isEmpty()) 0 else (todayDone * 100) / tasks.size

    var selectedScreenTimeDayIdx by remember { mutableIntStateOf(6) } // 6 = today
    var reviewText by remember { mutableStateOf("") }
    var reviewSavedNotice by remember { mutableStateOf(false) }

    val blockEventsToday = remember(metrics, todayEpoch) {
        metrics.count { it.epochDay == todayEpoch && it.type == EventMetricType.BLOCK_EVENT }
    }
    val mediaPausesToday = remember(metrics, todayEpoch) {
        metrics.count { it.epochDay == todayEpoch && it.type == EventMetricType.MEDIA_PAUSE }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshingScreenTime,
        onRefresh = onLoadScreenTime,
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ComebackScreenHeader(
                    title = AppStrings.t("tab_stats", lang),
                    subtitle = if (en) "Consistency, streaks & screen time" else "নিয়মানুবর্তিতা, স্ট্রিক ও স্ক্রিন টাইম"
                )
            }

            // Green card: আমার ব্যবহার
            item {
                ComebackCard(containerColor = c.green) {
                    Text(
                        text = if (en) "My Usage" else "আমার ব্যবহার",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(AppStrings.digits(totalActiveDays, lang), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(if (en) "Total Days" else "মোট দিন", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                        Column {
                            Text(AppStrings.digits(curStreak, lang), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(if (en) "Current Streak" else "ধারাবাহিক দিন", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                        Column {
                            Text(AppStrings.digits(bestStreak, lang), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(if (en) "Best Streak" else "সর্বোচ্চ স্ট্রিক", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val completedSummary = completedPlansByLen.entries.joinToString(" · ") { (len, cnt) ->
                        "${AppStrings.digits(len, lang)}দ: ${AppStrings.digits(cnt, lang)}"
                    }
                    Text(
                        text = (if (en) "Completed Plans: " else "সম্পন্ন প্ল্যান: ") + completedSummary,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp
                    )
                }
            }

            // Today's Progress Card
            item {
                ComebackCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (en) "Today's Progress" else "আজকের প্রোগ্রেস",
                            color = c.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${AppStrings.digits(todayPct, lang)}%",
                            color = c.ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { todayPct / 100f },
                        color = c.gold,
                        trackColor = c.track,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }

            // Screen Time Card (UsageStatsManager) with pull-to-refresh, ON_RESUME, and 10-min auto-refresh
            item {
                val activeReport = screenTime7Days.getOrNull(selectedScreenTimeDayIdx) ?: screenTimeToday
                val todayTotalMin = (screenTimeToday?.totalForegroundMillis ?: 0L) / 60_000L
                val yestTotalMin = (screenTimeYesterday?.totalForegroundMillis ?: 0L) / 60_000L
                val diffMin = todayTotalMin - yestTotalMin

                ComebackCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (en) "Screen Time" else "স্ক্রিন টাইম",
                            color = c.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AppStrings.formatDurationMinutes((activeReport?.totalForegroundMillis ?: 0L) / 60_000L, lang),
                            color = c.red,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    val updatedLabel = if (lastScreenTimeUpdatedMillis > 0L) {
                        AppStrings.formatEpochTime(lastScreenTimeUpdatedMillis, lang)
                    } else {
                        if (en) "Updating..." else "আপডেট হচ্ছে..."
                    }
                    Text(
                        text = "${if (en) "Last updated" else "শেষ আপডেট"}: $updatedLabel",
                        color = c.muted,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    val diffLabel = when {
                        diffMin > 0 -> if (en) "+${diffMin}m vs yesterday" else "গতকালের চেয়ে ${AppStrings.digits(diffMin)} মি. বেশি"
                        diffMin < 0 -> if (en) "${-diffMin}m less vs yesterday" else "গতকালের চেয়ে ${AppStrings.digits(-diffMin)} মি. কম"
                        else -> if (en) "Same as yesterday" else "গতকালের সমান"
                    }
                    Text(
                        text = "${if (en) "Unlocks" else "আনলক"}: ${AppStrings.digits(activeReport?.unlockCount ?: 0, lang)} · $diffLabel",
                        color = c.muted,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (en) "Blocks today: $blockEventsToday · Media pauses: $mediaPausesToday"
                        else "আজ ব্লক ইভেন্ট: ${AppStrings.digits(blockEventsToday)} · মিডিয়া পজ: ${AppStrings.digits(mediaPausesToday)}",
                        color = c.muted,
                        fontSize = 12.sp
                    )

                    // Last 7 days selector
                    if (screenTime7Days.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            screenTime7Days.forEachIndexed { idx, rep ->
                                val d = LocalDate.ofEpochDay(rep.epochDay)
                                val selected = idx == selectedScreenTimeDayIdx
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) c.green else c.background,
                                    modifier = Modifier.clickable { selectedScreenTimeDayIdx = idx }
                                ) {
                                    Text(
                                        text = AppStrings.digits(d.dayOfMonth, lang),
                                        color = if (selected) Color.White else c.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Hourly distribution mini bars
                    val hourly = activeReport?.hourlyMinutes ?: emptyList()
                    if (hourly.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val maxH = (hourly.maxOrNull() ?: 1).coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            hourly.forEach { mins ->
                                val h = ((mins.toFloat() / maxH) * 36f).dp.coerceAtLeast(2.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(h)
                                        .background(c.gold.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }

                    // Top apps with red bars
                    val topApps = activeReport?.topApps?.take(6) ?: emptyList()
                    if (topApps.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        val maxAppMs = topApps.first().foregroundMillis.coerceAtLeast(1L)
                        topApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppThumbnail(app.packageName, 26.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(app.label, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            "${AppStrings.formatDurationMinutes(app.foregroundMillis / 60_000L, lang)} (${
                                                AppStrings.digits(app.openCount, lang)
                                            })",
                                            color = c.muted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { (app.foregroundMillis.toFloat() / maxAppMs).coerceIn(0f, 1f) },
                                        color = c.red,
                                        trackColor = c.track,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Badges row
            item {
                ComebackCard {
                    Text(
                        text = if (en) "Badges" else "অর্জন (ব্যাজ)",
                        color = c.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        badges.forEach { badge ->
                            val unlocked = badge.unlockedAtMillis != null
                            val label = when (badge.id) {
                                "PLAN_7" -> if (en) "7-Day Plan" else "৭ দিন প্ল্যান"
                                "PLAN_21" -> if (en) "21-Day Plan" else "২১ দিন প্ল্যান"
                                "PLAN_41" -> if (en) "41-Day Plan" else "৪১ দিন প্ল্যান"
                                "PLAN_90" -> if (en) "90-Day Plan" else "৯০ দিন প্ল্যান"
                                "STREAK_7" -> if (en) "7-Day Streak" else "৭ দিন স্ট্রিক"
                                else -> if (en) "30-Day Streak" else "৩০ দিন স্ট্রিক"
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (unlocked) c.gold.copy(alpha = 0.2f) else c.background,
                                modifier = Modifier.alpha(if (unlocked) 1f else 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (unlocked) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock,
                                        contentDescription = label,
                                        tint = if (unlocked) c.gold else c.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(label, color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Weekly Friday Review -> Journal (no comparison line with last week)
            item {
                ComebackCard {
                    Text(
                        text = if (en) "Weekly Review & Journal" else "সাপ্তাহিক রিভিউ (প্রতি শুক্রবার)",
                        color = c.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (en) "Write a short reflection on your week. Saved in your private journal."
                        else "এই সপ্তাহে কেমন কাটলো, কী শিখলেন ও আগামী সপ্তাহের লক্ষ্য লিখে রাখুন।",
                        color = c.muted,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reviewText,
                        onValueChange = {
                            reviewText = it
                            reviewSavedNotice = false
                        },
                        label = { Text(if (en) "Weekly Reflection" else "সাপ্তাহিক পর্যালোচনা") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                if (reviewText.isNotBlank()) {
                                    onSaveWeeklyReview(
                                        if (en) "Weekly Review (${LocalDate.now()})" else "সাপ্তাহিক রিভিউ (${LocalDate.now()})",
                                        reviewText
                                    )
                                    reviewText = ""
                                    reviewSavedNotice = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.green)
                        ) {
                            Text(if (en) "Save to Journal" else "জার্নালে সংরক্ষণ করুন")
                        }
                        if (reviewSavedNotice) {
                            Spacer(Modifier.width(10.dp))
                            Text(if (en) "Saved" else "সংরক্ষিত হয়েছে", color = c.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
