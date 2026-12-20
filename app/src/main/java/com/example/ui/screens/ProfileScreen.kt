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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppStrings
import com.example.core.PermissionStatusItem
import com.example.core.PinSecurity
import com.example.data.db.JournalEntryEntity
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.data.db.TaskDayLogEntity
import com.example.data.db.TaskDayStatus
import com.example.data.prefs.UserPrefs
import com.example.ui.MainViewModel
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackLogo
import com.example.ui.components.ComebackScreenHeader
import com.example.ui.components.ComebackTimePickerDialog
import com.example.ui.theme.LocalComebackColors
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    prefs: UserPrefs,
    activePlan: PlanEntity?,
    tasks: List<PlanTaskEntity>,
    allPlanLogs: List<TaskDayLogEntity>,
    permissionStatuses: List<PermissionStatusItem>,
    journalEntries: List<JournalEntryEntity>,
    vm: MainViewModel
) {
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"
    val scope = rememberCoroutineScope()

    var showPermSheet by remember { mutableStateOf(false) }
    var showPrayerSheet by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showJournal by remember { mutableStateOf(false) }
    var showPinChange by remember { mutableStateOf(false) }
    var showScTimePicker by remember { mutableStateOf(false) }

    val todayEpoch = LocalDate.now().toEpochDay()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ComebackScreenHeader(
                title = AppStrings.t("tab_profile", lang),
                subtitle = if (en) "Settings, permissions & diagnostics" else "সেটিংস, অনুমতি ও ডায়াগনস্টিক",
                trailing = { ComebackLogo(size = 32.dp) }
            )
        }

        // Green Plan Card with dot grid and reward
        if (activePlan != null) {
            item {
                val dayNum = (todayEpoch - activePlan.startDateEpochDay + 1)
                    .coerceIn(1L, activePlan.lengthDays.toLong()).toInt()
                val logsByDay = remember(allPlanLogs) { allPlanLogs.groupBy { it.epochDay } }

                ComebackCard(containerColor = c.green) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (en) "${activePlan.lengthDays}-Day Plan"
                            else "${AppStrings.digits(activePlan.lengthDays)} দিনের প্ল্যান",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (en) "Day $dayNum/${activePlan.lengthDays}"
                            else "দিন ${AppStrings.digits(dayNum)}/${AppStrings.digits(activePlan.lengthDays)}",
                            color = c.gold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (i in 0 until activePlan.lengthDays) {
                            val d = activePlan.startDateEpochDay + i
                            val dLogs = logsByDay[d].orEmpty()
                            val allDone = tasks.isNotEmpty() &&
                                dLogs.count { it.status == TaskDayStatus.DONE } == tasks.size
                            val anyMissed = d <= todayEpoch && dLogs.any { it.status == TaskDayStatus.MISSED }
                            val dotColor = when {
                                allDone -> c.gold
                                anyMissed -> c.red
                                d == todayEpoch -> Color.White
                                else -> Color.White.copy(alpha = 0.25f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                    if (activePlan.rewardText.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (en) "Reward: ${activePlan.rewardText}"
                            else "পুরস্কার: ${activePlan.rewardText}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Settings Rows
        item {
            ComebackCard {
                val missingCount = permissionStatuses.count { !it.isGranted }
                ProfileNavRow(
                    icon = Icons.Outlined.Security,
                    title = if (en) "Permission Status" else "অনুমতির অবস্থা",
                    subtitle = if (missingCount == 0) (if (en) "All active" else "সব অনুমতি সচল আছে")
                    else (if (en) "$missingCount issue(s)" else "${AppStrings.digits(missingCount)}টি বাকি আছে"),
                    badgeColor = if (missingCount == 0) c.green else c.red,
                    onClick = { showPermSheet = true }
                )

                ProfileNavRow(
                    icon = Icons.Outlined.Mosque,
                    title = if (en) "Prayer Settings" else "নামাজের সেটিংস",
                    subtitle = if (en) "Manual times & alerts (offline)" else "ম্যানুয়াল সময় ও অ্যালার্ট (অফলাইন)",
                    onClick = { showPrayerSheet = true }
                )

                ProfileToggleRow(
                    icon = Icons.Outlined.Vibration,
                    title = if (en) "Focus Vibration" else "ফোকাস ভাইব্রেশন",
                    subtitle = if (en) "Only when screen is off (1m on, 5m pause)"
                    else "শুধু স্ক্রিন বন্ধ থাকলে (১ মি. ভাইব্রেশন, ৫ মি. বিরতি)",
                    checked = prefs.focusVibrationEnabled,
                    onCheckedChange = { scope.launch { vm.prefsRepo.setFocusVibration(it) } }
                )

                ProfileToggleRow(
                    icon = Icons.Outlined.Alarm,
                    title = if (en) "Strong Fajr Alarm" else "ফজরের জোরালো অ্যালার্ম",
                    subtitle = if (en) "Rising alarm volume, max ${prefs.fajrMaxRepeats} repeats"
                    else "ক্রমবর্ধমান ভলিউম, সর্বোচ্চ ${AppStrings.digits(prefs.fajrMaxRepeats)} বার",
                    checked = prefs.fajrAlarmEnabled,
                    onCheckedChange = {
                        scope.launch {
                            vm.prefsRepo.setFajrAlarm(it)
                            com.example.service.ChainedAlarmScheduler.scheduleNextChainedAlarm(vm.getApplication())
                        }
                    }
                )

                ProfileNavRow(
                    icon = Icons.Outlined.AccessTime,
                    title = if (en) "Self-Control Window" else "আত্মসংযম সময়",
                    subtitle = if (en) "Starts at ${AppStrings.formatMinute12h(prefs.selfControlWindowStartMinute, lang)}"
                    else "শুরু: ${AppStrings.formatMinute12h(prefs.selfControlWindowStartMinute, lang)} - রাত ১২টা",
                    onClick = { showScTimePicker = true }
                )

                ProfileNavRow(
                    icon = Icons.Outlined.LockReset,
                    title = if (en) "Change PIN" else "PIN পরিবর্তন",
                    subtitle = if (en) "Update your 4-digit PIN" else "৪ সংখ্যার নিরাপত্তা PIN পরিবর্তন করুন",
                    onClick = { showPinChange = true }
                )

                ProfileNavRow(
                    icon = Icons.Outlined.Book,
                    title = if (en) "Notes & Journal" else "নোট ও জার্নাল",
                    subtitle = if (en) "${journalEntries.size} entries" else "${AppStrings.digits(journalEntries.size)}টি লেখা",
                    onClick = { showJournal = true }
                )

                // Language switcher row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Language, contentDescription = null, tint = c.green, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(if (en) "Language" else "ভাষা", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = lang == "bn",
                            onClick = { scope.launch { vm.prefsRepo.setLanguage("bn") } },
                            label = { Text("বাংলা", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = lang == "en",
                            onClick = { scope.launch { vm.prefsRepo.setLanguage("en") } },
                            label = { Text("English", fontSize = 12.sp) }
                        )
                    }
                }

                // Theme switcher row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = c.green, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(if (en) "Theme" else "থিম", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("light" to (if (en) "Light" else "হালকা"), "dark" to (if (en) "Dark" else "ডার্ক"), "system" to (if (en) "Auto" else "অটো")).forEach { (m, l) ->
                            FilterChip(
                                selected = prefs.themeMode == m,
                                onClick = { scope.launch { vm.prefsRepo.setThemeMode(m) } },
                                label = { Text(l, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                ProfileToggleRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = if (en) "Block Screenshots" else "স্ক্রিনশট নিষিদ্ধ",
                    subtitle = if (en) "Prevent screenshots and screen recording (FLAG_SECURE)"
                    else "স্ক্রিনশট ও স্ক্রিন রেকর্ডিং বন্ধ রাখে (ডিবাগিংয়ের জন্য বন্ধ করতে পারেন)",
                    checked = prefs.blockScreenshots,
                    onCheckedChange = { scope.launch { vm.prefsRepo.setBlockScreenshots(it) } }
                )

                ProfileNavRow(
                    icon = Icons.Outlined.BugReport,
                    title = if (en) "Diagnostics & System Test" else "ডায়াগনস্টিক ও সিস্টেম টেস্ট",
                    subtitle = if (en) "Services, alarm log & 2-min test lock" else "সার্ভিস অবস্থা, লগ ও ২ মিনিটের টেস্ট",
                    onClick = { showDiagnostics = true },
                    testTag = "diagnostics_row"
                )
            }
        }
    }

    if (showPermSheet) {
        PermissionStatusDialog(
            statuses = permissionStatuses,
            lang = lang,
            onRefresh = { vm.refreshOnResume() },
            onDismiss = { showPermSheet = false }
        )
    }

    if (showPrayerSheet) {
        PrayerSettingsDialog(
            prefs = prefs,
            vm = vm,
            onDismiss = { showPrayerSheet = false }
        )
    }

    if (showDiagnostics) {
        DiagnosticsDialog(
            prefs = prefs,
            statuses = permissionStatuses,
            vm = vm,
            onDismiss = { showDiagnostics = false }
        )
    }

    if (showJournal) {
        JournalDialog(
            entries = journalEntries,
            lang = lang,
            onAdd = { t, b -> scope.launch { vm.repo.saveJournalEntry(t, b, false) } },
            onDelete = { e -> scope.launch { vm.repo.deleteJournalEntry(e) } },
            onDismiss = { showJournal = false }
        )
    }

    if (showScTimePicker) {
        ComebackTimePickerDialog(
            initialMinuteOfDay = prefs.selfControlWindowStartMinute,
            title = if (en) "Self-Control Start Time" else "আত্মসংযম শুরুর সময়",
            lang = lang,
            onDismiss = { showScTimePicker = false },
            onConfirm = { picked ->
                scope.launch {
                    vm.prefsRepo.setSelfControlWindowStart(picked)
                    com.example.service.ChainedAlarmScheduler.scheduleNextChainedAlarm(vm.getApplication())
                }
                showScTimePicker = false
            }
        )
    }

    if (showPinChange) {
        var oldPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinChange = false },
            title = { Text(if (en) "Change PIN" else "PIN পরিবর্তন", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = oldPin,
                        onValueChange = { if (it.length <= 4) oldPin = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (en) "Current PIN" else "বর্তমান PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4) newPin = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (en) "New 4-digit PIN" else "নতুন ৪ সংখ্যার PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    if (pinErr != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(pinErr!!, color = c.red, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!PinSecurity.verifyPin(oldPin, prefs.pinSalt, prefs.pinHash)) {
                            pinErr = if (en) "Incorrect current PIN" else "বর্তমান PIN সঠিক নয়"
                        } else if (newPin.length != 4) {
                            pinErr = if (en) "Enter 4 digits" else "৪ সংখ্যার PIN দিন"
                        } else {
                            scope.launch {
                                val salt = PinSecurity.generateSalt()
                                val hash = PinSecurity.hashPin(newPin, salt)
                                vm.prefsRepo.setPin(salt, hash)
                            }
                            showPinChange = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.green)
                ) {
                    Text(if (en) "Update" else "আপডেট")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinChange = false }) {
                    Text(if (en) "Cancel" else "বাতিল")
                }
            }
        )
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeColor: Color? = null,
    testTag: String = "",
    onClick: () -> Unit
) {
    val c = LocalComebackColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = badgeColor ?: c.green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = badgeColor ?: c.muted, fontSize = 12.sp)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.muted)
    }
}

@Composable
private fun ProfileToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalComebackColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = c.muted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = c.green)
        )
    }
}
