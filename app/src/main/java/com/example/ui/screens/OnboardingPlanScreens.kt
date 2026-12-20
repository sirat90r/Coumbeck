package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppStrings
import com.example.data.db.AppLockRuleEntity
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.ui.components.AppPickerDialog
import com.example.ui.components.AppThumbnail
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackScreenHeader
import com.example.ui.components.ComebackTimePickerDialog
import com.example.ui.theme.LocalComebackColors

@Composable
fun PlanSelectionScreen(
    lang: String,
    onContinue: (Int, String) -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var selectedDays by remember { mutableIntStateOf(21) }
    var rewardText by remember { mutableStateOf("") }

    val options = listOf(7, 21, 41, 90)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        ComebackScreenHeader(
            title = if (en) "Choose Your Plan" else "প্ল্যান বেছে নিন",
            subtitle = if (en) "Step 1/3" else "ধাপ ১/৩"
        )

        Spacer(Modifier.height(6.dp))

        options.forEach { days ->
            val selected = selectedDays == days
            val desc = when (days) {
                7 -> if (en) "7-day starter reset" else "সপ্তাহব্যাপী প্রাথমিক অভ্যাস গঠন"
                21 -> if (en) "21-day habit builder" else "২১ দিনের ধারাবাহিক অভ্যাস গড়ে তোলা"
                41 -> if (en) "41-day deep transformation" else "৪১ দিনের গভীর আত্মশুদ্ধি ও পরিবর্তন"
                else -> if (en) "90-day complete comeback" else "৯০ দিনের পূর্ণাঙ্গ জীবন পরিবর্তন"
            }
            ComebackCard(
                border = if (selected) BorderStroke(2.dp, c.gold) else BorderStroke(1.dp, c.track),
                onClick = { selectedDays = days },
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .testTag("plan_card_$days")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (en) "$days-Day Plan" else "${AppStrings.digits(days)} দিনের প্ল্যান",
                            color = c.ink,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = desc, color = c.muted, fontSize = 13.sp)
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(c.green, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "নির্বাচিত",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        ComebackCard {
            Text(
                text = if (en) "Reward for Yourself (Optional)" else "নিজের জন্য পুরস্কার (ঐচ্ছিক)",
                color = c.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = rewardText,
                onValueChange = { rewardText = it },
                placeholder = {
                    Text(if (en) "e.g. Buy a book or favorite meal" else "যেমন: প্রিয় বই কেনা বা ভ্রমণ")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (en) "Reward is revealed only if every single day of the plan is completed."
                else "প্ল্যানের প্রতিটি দিন ১০০% সম্পন্ন করলেই কেবল পুরস্কারটি উন্মুক্ত হবে।",
                color = c.muted,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = { onContinue(selectedDays, rewardText) },
            colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(52.dp)
                .testTag("plan_next_button")
        ) {
            Text(
                text = if (en) "Next: Build Routine" else "পরবর্তী: রুটিন সাজান",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class DraftLockUi(
    val startMin: Int,
    val endMin: Int,
    val packages: List<String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineBuilderScreen(
    plan: PlanEntity,
    tasks: List<PlanTaskEntity>,
    lockRules: List<AppLockRuleEntity>,
    lang: String,
    onAddTask: (String, String, Int, Int, List<Triple<Int, Int, List<String>>>) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onBack: () -> Unit,
    onNextConfirm: () -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"

    var name by remember { mutableStateOf("") }
    val categories = AppStrings.defaultCategories(lang)
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var customCategory by remember { mutableStateOf("") }
    var isCustomCat by remember { mutableStateOf(false) }

    var startMin by remember { mutableIntStateOf(6 * 60) } // 6:00 AM
    var endMin by remember { mutableIntStateOf(7 * 60) }   // 7:00 AM

    var lockEnabled by remember { mutableStateOf(false) }
    val draftLocks = remember {
        mutableStateListOf(DraftLockUi(6 * 60, 7 * 60, emptyList()))
    }

    var timePickerTarget by remember { mutableStateOf<String?>(null) } // "taskStart", "taskEnd", "lockStart:i", "lockEnd:i"
    var appPickerIndex by remember { mutableStateOf<Int?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val taskOverlap = remember(tasks, startMin, endMin) {
        tasks.any { t -> startMin < t.endMinuteOfDay && endMin > t.startMinuteOfDay }
    }

    val lockOverlapWarning = remember(lockEnabled, draftLocks.toList(), lockRules) {
        if (!lockEnabled) false
        else {
            val allExisting = lockRules.map { it.startMinuteOfDay to it.endMinuteOfDay } +
                draftLocks.map { it.startMin to it.endMin }
            var overlap = false
            for (i in allExisting.indices) {
                for (j in (i + 1) until allExisting.size) {
                    val a = allExisting[i]
                    val b = allExisting[j]
                    if (a.first < b.second && a.second > b.first) {
                        overlap = true
                    }
                }
            }
            overlap
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        ComebackScreenHeader(
            title = if (en) "Build Daily Routine" else "রুটিন সাজান",
            subtitle = if (en) "Step 2/3 · ${plan.lengthDays} days" else "ধাপ ২/৩ · ${AppStrings.digits(plan.lengthDays)} দিন"
        )

        // Existing tasks list
        if (tasks.isNotEmpty()) {
            ComebackCard(modifier = Modifier.padding(bottom = 12.dp)) {
                Text(
                    text = if (en) "Added Tasks (${tasks.size})" else "যোগ করা কাজ (${AppStrings.digits(tasks.size)})",
                    color = c.ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(8.dp))
                tasks.forEach { task ->
                    val tLocks = lockRules.filter { it.taskId == task.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.name, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                text = "${task.category} · ${AppStrings.formatMinute12h(task.startMinuteOfDay, lang)} - ${
                                    AppStrings.formatMinute12h(task.endMinuteOfDay, lang)
                                }",
                                color = c.muted,
                                fontSize = 12.sp
                            )
                            if (tLocks.isNotEmpty()) {
                                Text(
                                    text = if (en) "${tLocks.size} app lock(s)"
                                    else "${AppStrings.digits(tLocks.size)}টি অ্যাপ লক",
                                    color = c.red,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = if (en) "Delete task" else "কাজ মুছুন",
                                tint = c.red
                            )
                        }
                    }
                }
            }
        }

        // Add task card
        ComebackCard {
            Text(
                text = if (en) "Add New Task" else "নতুন কাজ যোগ করুন",
                color = c.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                label = { Text(if (en) "Task Name" else "কাজের নাম") },
                placeholder = { Text(if (en) "e.g. Quran & Morning Study" else "যেমন: ফজর ও পড়াশোনা") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_name_input")
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (en) "Category" else "ক্যাটাগরি",
                color = c.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    val selected = !isCustomCat && selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = {
                            isCustomCat = false
                            selectedCategory = cat
                        },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.green,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                FilterChip(
                    selected = isCustomCat,
                    onClick = { isCustomCat = true },
                    label = { Text(if (en) "Custom" else "অন্যান্য") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.green,
                        selectedLabelColor = Color.White
                    )
                )
            }

            if (isCustomCat) {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = customCategory,
                    onValueChange = { customCategory = it },
                    label = { Text(if (en) "Custom Category" else "নিজের ক্যাটাগরি লিখুন") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { timePickerTarget = "taskStart" },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(if (en) "Start" else "শুরু", fontSize = 11.sp, color = c.muted)
                        Text(AppStrings.formatMinute12h(startMin, lang), fontSize = 13.sp, color = c.ink)
                    }
                }
                OutlinedButton(
                    onClick = { timePickerTarget = "taskEnd" },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(if (en) "End" else "শেষ", fontSize = 11.sp, color = c.muted)
                        Text(AppStrings.formatMinute12h(endMin, lang), fontSize = 13.sp, color = c.ink)
                    }
                }
            }

            if (taskOverlap) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (en) "Note: Time overlaps with another task." else "সতর্কতা: এই সময়টি অন্য একটি কাজের সময়ের সাথে মিলে গেছে।",
                    color = c.gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(14.dp))

            // Red-bordered App Lock card
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, c.red),
                color = c.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.red, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (en) "App Lock" else "অ্যাপ লক",
                                color = c.red,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Switch(
                            checked = lockEnabled,
                            onCheckedChange = { lockEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = c.red)
                        )
                    }

                    if (lockEnabled) {
                        Spacer(Modifier.height(10.dp))
                        // Mini timeline bar: green = task time, red = lock time
                        MiniTimelineBar(
                            taskRange = startMin to endMin,
                            lockRanges = draftLocks.map { it.startMin to it.endMin },
                            taskColor = c.green,
                            lockColor = c.red,
                            trackColor = c.track
                        )
                        Spacer(Modifier.height(10.dp))

                        draftLocks.forEachIndexed { idx, lockItem ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = c.background,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (en) "Lock #${idx + 1}" else "লক #${AppStrings.digits(idx + 1)}",
                                            color = c.ink,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        if (draftLocks.size > 1) {
                                            IconButton(onClick = { draftLocks.removeAt(idx) }) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "লক সরান",
                                                    tint = c.red
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { timePickerTarget = "lockStart:$idx" },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(AppStrings.formatMinute12h(lockItem.startMin, lang), fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { timePickerTarget = "lockEnd:$idx" },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(AppStrings.formatMinute12h(lockItem.endMin, lang), fontSize = 12.sp)
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    if (lockItem.packages.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            lockItem.packages.forEach { pkg ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = c.lightRed
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        AppThumbnail(pkg, 18.dp)
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = pkg.substringAfterLast('.'),
                                                            color = c.red,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                    }

                                    OutlinedButton(
                                        onClick = { appPickerIndex = idx },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (en) "+ Choose Apps (${lockItem.packages.size})"
                                            else "+ অ্যাপ বেছে নিন (${AppStrings.digits(lockItem.packages.size)})",
                                            color = c.red,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { draftLocks.add(DraftLockUi(startMin, endMin, emptyList())) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (en) "+ Add Another Lock" else "+ আরেকটি লক যোগ করুন",
                                color = c.red
                            )
                        }

                        if (lockOverlapWarning) {
                            Spacer(Modifier.height(8.dp))
                            Surface(shape = RoundedCornerShape(8.dp), color = c.gold.copy(alpha = 0.16f)) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = c.gold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (en) "Note: Locks overlap. Each app stays blocked until ALL active locks containing it end."
                                        else "নোট: একাধিক লকের সময় ওভারল্যাপ করেছে। সব সক্রিয় লক শেষ না হওয়া পর্যন্ত অ্যাপ বন্ধ থাকবে।",
                                        color = c.ink,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = if (en) "After confirmation, tasks and locks cannot be changed until the plan ends."
                else "নিশ্চিত করার পর প্ল্যান শেষ না হওয়া পর্যন্ত কোনো কাজ, লক বা সময় পরিবর্তন করা যাবে না।",
                color = c.muted,
                fontSize = 12.sp
            )

            if (errorText != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorText!!, color = c.red, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    val cat = if (isCustomCat) customCategory.trim() else selectedCategory
                    if (name.isBlank()) {
                        errorText = if (en) "Please enter a task name" else "কাজের নাম লিখুন"
                        return@Button
                    }
                    if (cat.isBlank()) {
                        errorText = if (en) "Please enter a category" else "ক্যাটাগরি লিখুন"
                        return@Button
                    }
                    if (endMin <= startMin) {
                        errorText = if (en) "End time must be after start time" else "শেষের সময় শুরুর সময়ের পরে হতে হবে"
                        return@Button
                    }
                    val locksToSave = if (lockEnabled) {
                        for (l in draftLocks) {
                            if (l.endMin == l.startMin) {
                                errorText = if (en) "Lock start and end time cannot be equal" else "লকের শুরু ও শেষের সময় এক হতে পারবে না"
                                return@Button
                            }
                            if (l.packages.isEmpty()) {
                                errorText = if (en) "Please select at least one app for each lock" else "প্রতিটি লকের জন্য অন্তত একটি অ্যাপ বেছে নিন"
                                return@Button
                            }
                        }
                        draftLocks.map { Triple(it.startMin, it.endMin, it.packages) }
                    } else {
                        emptyList()
                    }
                    onAddTask(name, cat, startMin, endMin, locksToSave)
                    name = ""
                    lockEnabled = false
                    draftLocks.clear()
                    draftLocks.add(DraftLockUi(6 * 60, 7 * 60, emptyList()))
                    errorText = null
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("add_task_button")
            ) {
                Text(if (en) "Add Task" else "কাজ যোগ করুন", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text(if (en) "Back" else "পেছনে")
            }
            Button(
                onClick = onNextConfirm,
                enabled = tasks.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("routine_next_confirm_button")
            ) {
                Text(if (en) "Review & Confirm" else "পরবর্তী: নিশ্চিত করুন", fontWeight = FontWeight.Bold)
            }
        }
    }

    timePickerTarget?.let { target ->
        val initial = when {
            target == "taskStart" -> startMin
            target == "taskEnd" -> endMin
            target.startsWith("lockStart:") -> {
                val i = target.substringAfter(":").toInt()
                draftLocks.getOrNull(i)?.startMin ?: startMin
            }
            target.startsWith("lockEnd:") -> {
                val i = target.substringAfter(":").toInt()
                draftLocks.getOrNull(i)?.endMin ?: endMin
            }
            else -> startMin
        }
        ComebackTimePickerDialog(
            initialMinuteOfDay = initial,
            title = if (en) "Pick Time" else "সময় বেছে নিন",
            lang = lang,
            onDismiss = { timePickerTarget = null },
            onConfirm = { picked ->
                when {
                    target == "taskStart" -> startMin = picked
                    target == "taskEnd" -> endMin = picked
                    target.startsWith("lockStart:") -> {
                        val i = target.substringAfter(":").toInt()
                        draftLocks.getOrNull(i)?.let { draftLocks[i] = it.copy(startMin = picked) }
                    }
                    target.startsWith("lockEnd:") -> {
                        val i = target.substringAfter(":").toInt()
                        draftLocks.getOrNull(i)?.let { draftLocks[i] = it.copy(endMin = picked) }
                    }
                }
                timePickerTarget = null
            }
        )
    }

    appPickerIndex?.let { idx ->
        val initialPkgs = draftLocks.getOrNull(idx)?.packages?.toSet() ?: emptySet()
        AppPickerDialog(
            initialSelected = initialPkgs,
            lang = lang,
            onDismiss = { appPickerIndex = null },
            onConfirm = { selectedList ->
                draftLocks.getOrNull(idx)?.let {
                    draftLocks[idx] = it.copy(packages = selectedList)
                }
                appPickerIndex = null
            }
        )
    }
}

@Composable
fun MiniTimelineBar(
    taskRange: Pair<Int, Int>?,
    lockRanges: List<Pair<Int, Int>>,
    taskColor: Color,
    lockColor: Color,
    trackColor: Color,
    extraTaskRanges: List<Pair<Int, Int>> = emptyList()
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
        ) {
            drawRect(color = trackColor, size = size)
            val allTasks = if (taskRange != null) listOf(taskRange) + extraTaskRanges else extraTaskRanges
            for ((s, e) in allTasks) {
                val x1 = (s / 1440f) * size.width
                val x2 = (e / 1440f) * size.width
                if (x2 > x1) {
                    drawRect(
                        color = taskColor.copy(alpha = 0.75f),
                        topLeft = Offset(x1, 0f),
                        size = Size((x2 - x1).coerceAtLeast(4f), size.height / 2f)
                    )
                }
            }
            for ((s, e) in lockRanges) {
                val x1 = (s / 1440f) * size.width
                val x2 = (e / 1440f) * size.width
                if (x2 > x1) {
                    drawRect(
                        color = lockColor.copy(alpha = 0.85f),
                        topLeft = Offset(x1, size.height / 2f),
                        size = Size((x2 - x1).coerceAtLeast(4f), size.height / 2f)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("১২ রাত", fontSize = 10.sp, color = LocalComebackColors.current.muted)
            Text("১২ দুপুর", fontSize = 10.sp, color = LocalComebackColors.current.muted)
            Text("১২ রাত", fontSize = 10.sp, color = LocalComebackColors.current.muted)
        }
    }
}

@Composable
fun PlanConfirmationScreen(
    plan: PlanEntity,
    tasks: List<PlanTaskEntity>,
    lockRules: List<AppLockRuleEntity>,
    lang: String,
    onBack: () -> Unit,
    onConfirmStart: (Boolean) -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var startTomorrow by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        ComebackScreenHeader(
            title = if (en) "Final Confirmation" else "চূড়ান্ত নিশ্চিতকরণ",
            subtitle = if (en) "Step 3/3 · ${plan.lengthDays}-day plan" else "ধাপ ৩/৩ · ${AppStrings.digits(plan.lengthDays)} দিনের প্ল্যান"
        )

        ComebackCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Text(
                text = if (en) "Daily Timeline" else "দিনের টাইমলাইন",
                color = c.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(8.dp))
            MiniTimelineBar(
                taskRange = null,
                lockRanges = lockRules.map { it.startMinuteOfDay to it.endMinuteOfDay },
                taskColor = c.green,
                lockColor = c.red,
                trackColor = c.track,
                extraTaskRanges = tasks.map { it.startMinuteOfDay to it.endMinuteOfDay }
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(if (en) "Green: Tasks" else "সবুজ: কাজ", color = c.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(if (en) "Red: App Locks" else "লাল: অ্যাপ লক", color = c.red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        ComebackCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Text(
                text = if (en) "Tasks & App Locks" else "সব কাজ ও অ্যাপ লকের তালিকা",
                color = c.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(8.dp))
            tasks.forEach { task ->
                Text(
                    text = "• ${task.name} (${AppStrings.formatMinute12h(task.startMinuteOfDay, lang)} - ${
                        AppStrings.formatMinute12h(task.endMinuteOfDay, lang)
                    })",
                    color = c.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            if (lockRules.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                lockRules.forEach { rule ->
                    val count = rule.packagesCsv.split(",").count { it.isNotBlank() }
                    Text(
                        text = "• লক (${rule.taskName}): ${AppStrings.formatMinute12h(rule.startMinuteOfDay, lang)} - ${
                            AppStrings.formatMinute12h(rule.endMinuteOfDay, lang)
                        } (${AppStrings.digits(count, lang)} অ্যাপ)",
                        color = c.red,
                        fontSize = 13.sp
                    )
                }
            }
        }

        ComebackCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Text(
                text = if (en) "When should the plan start?" else "কবে থেকে শুরু করবেন?",
                color = c.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !startTomorrow,
                    onClick = { startTomorrow = false },
                    label = { Text(if (en) "Start Today" else "আজ থেকেই") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.green,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = startTomorrow,
                    onClick = { startTomorrow = true },
                    label = { Text(if (en) "Start Tomorrow" else "আগামীকাল থেকে") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.green,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        ComebackCard(
            containerColor = c.lightRed,
            border = BorderStroke(1.dp, c.red.copy(alpha = 0.4f)),
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Text(
                text = "নিশ্চিত করার পর প্ল্যান শেষ না হওয়া পর্যন্ত কোনো কাজ, লক বা সময় বদলানো যাবে না",
                color = c.red,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 19.sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.4f)
                    .height(52.dp)
            ) {
                Text(if (en) "Back" else "পেছনে")
            }
            Button(
                onClick = { onConfirmStart(startTomorrow) },
                colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.6f)
                    .height(52.dp)
                    .testTag("confirm_start_plan_button")
            ) {
                Text(
                    text = if (en) "Confirm & Start" else "নিশ্চিত করুন, শুরু করি",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
