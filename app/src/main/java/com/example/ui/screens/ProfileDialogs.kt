package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.core.AppStrings
import com.example.core.PermissionManager
import com.example.core.PermissionStatusItem
import com.example.core.PermissionStepId
import com.example.data.db.JournalEntryEntity
import com.example.data.prefs.ManualPrayerConfig
import com.example.data.prefs.UserPrefs
import com.example.service.LockSnapshotHolder
import com.example.ui.MainViewModel
import com.example.ui.components.AppPickerDialog
import com.example.ui.components.ComebackTimePickerDialog
import com.example.ui.theme.LocalComebackColors

@Composable
fun PermissionStatusDialog(
    statuses: List<PermissionStatusItem>,
    lang: String,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val c = LocalComebackColors.current
    val en = lang == "en"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Permission Status" else "অনুমতির অবস্থা", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(statuses) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.isGranted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = if (item.isGranted) c.green else c.red,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (en) item.titleEn else item.titleBn,
                            color = c.ink,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (!item.isGranted) {
                            TextButton(onClick = {
                                when (item.id) {
                                    PermissionStepId.NOTIFICATIONS -> PermissionManager.openNotificationSettings(context)
                                    PermissionStepId.EXACT_ALARMS -> PermissionManager.openExactAlarmSettings(context)
                                    PermissionStepId.BATTERY_OPTIMIZATION -> PermissionManager.openBatteryOptimizationSettings(context)
                                    PermissionStepId.OVERLAY -> PermissionManager.openOverlaySettings(context)
                                    PermissionStepId.USAGE_ACCESS -> PermissionManager.openUsageAccessSettings(context)
                                    PermissionStepId.ACCESSIBILITY -> PermissionManager.openAccessibilitySettings(context)
                                    PermissionStepId.NOTIFICATION_LISTENER -> PermissionManager.openNotificationListenerSettings(context)
                                    PermissionStepId.FULL_SCREEN_INTENT -> PermissionManager.openFullScreenIntentSettings(context)
                                    PermissionStepId.VENDOR_GUIDE -> PermissionManager.openVivoVendorSettings(context)
                                }
                            }) {
                                Text(if (en) "Fix" else "ঠিক করুন", color = c.red, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onRefresh()
                onDismiss()
            }) {
                Text(if (en) "Close" else "বন্ধ করুন")
            }
        }
    )
}

@Composable
fun PrayerSettingsDialog(
    prefs: UserPrefs,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"

    var draftList by remember(prefs.manualPrayers) {
        mutableStateOf(
            ManualPrayerConfig.ORDER.map { k ->
                prefs.manualPrayers.firstOrNull { it.key == k }
                    ?: ManualPrayerConfig(k, ManualPrayerConfig.DEFAULT_TIMES[k] ?: 300)
            }
        )
    }
    // Separate text field state per prayer so each field starts empty unless explicitly saved by user
    val minuteInputs = remember(prefs.manualPrayers) {
        mutableStateMapOf<String, String>().apply {
            draftList.forEach { cfg ->
                put(cfg.key, cfg.remindBeforeMinutes?.toString() ?: "")
            }
        }
    }
    var pickingPrayerKey by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (en) "Prayer Settings (Manual)" else "নামাজের সেটিংস (ম্যানুয়াল)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (en) "Set each prayer time and alert independently. No internet or location used."
                    else "প্রতিটি ওয়াক্তের সময় ও অ্যালার্ট আলাদাভাবে সেট করুন (ইন্টারনেট ও লোকেশন ছাড়া)।",
                    fontSize = 12.sp,
                    color = c.muted
                )

                draftList.forEach { cfg ->
                    val beforeText = minuteInputs[cfg.key] ?: ""
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.track),
                        color = c.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Row 1: Prayer name + Time picker
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = AppStrings.prayerName(cfg.key, lang),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.ink
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = c.softGreen,
                                    modifier = Modifier.clickable { pickingPrayerKey = cfg.key }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = AppStrings.formatMinute12h(cfg.normalizedTimeMinute, lang),
                                            color = c.green,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.Outlined.AccessTime,
                                            contentDescription = "সময় পরিবর্তন",
                                            tint = c.green,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Row 2: "ঠিক সময়ে" switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (en) "At prayer time" else "ঠিক সময়ে",
                                    fontSize = 13.sp,
                                    color = c.ink
                                )
                                Switch(
                                    checked = cfg.notifyAtTime,
                                    onCheckedChange = { checked ->
                                        draftList = draftList.map {
                                            if (it.key == cfg.key) it.copy(notifyAtTime = checked) else it
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = c.green
                                    )
                                )
                            }

                            // Row 3: "আগে মনে করান" switch + per-prayer empty number input (no default value!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (en) "Remind before" else "আগে মনে করান",
                                    fontSize = 13.sp,
                                    color = c.ink
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = beforeText,
                                        onValueChange = { raw ->
                                            val digitsOnly = raw.filter { ch -> ch.isDigit() }.take(3)
                                            minuteInputs[cfg.key] = digitsOnly
                                            val parsed = digitsOnly.toIntOrNull()?.takeIf { it > 0 }
                                            draftList = draftList.map {
                                                if (it.key == cfg.key) it.copy(remindBeforeMinutes = parsed) else it
                                            }
                                        },
                                        placeholder = { Text(if (en) "min" else "মিনিট", fontSize = 11.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.width(82.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = cfg.remindBeforeEnabled,
                                        onCheckedChange = { checked ->
                                            draftList = draftList.map {
                                                if (it.key == cfg.key) it.copy(remindBeforeEnabled = checked) else it
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = c.green
                                        )
                                    )
                                }
                            }

                            // Row 4: Sound / Vibrate / Silent selector per prayer
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    ManualPrayerConfig.SOUND_DEFAULT to (if (en) "Default" else "ডিফল্ট"),
                                    ManualPrayerConfig.SOUND_VIBRATE to (if (en) "Vibrate" else "ভাইব্রেট"),
                                    ManualPrayerConfig.SOUND_SILENT to (if (en) "Silent" else "সাইলেন্ট")
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = cfg.soundMode == mode,
                                        onClick = {
                                            draftList = draftList.map {
                                                if (it.key == cfg.key) it.copy(soundMode = mode) else it
                                            }
                                        },
                                        label = { Text(label, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sanitized = draftList.map { cfg ->
                        val parsed = minuteInputs[cfg.key]?.toIntOrNull()?.takeIf { it > 0 }
                        cfg.copy(
                            remindBeforeMinutes = parsed,
                            remindBeforeEnabled = cfg.remindBeforeEnabled && parsed != null
                        )
                    }
                    vm.saveAllManualPrayers(sanitized)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.green)
            ) {
                Text(if (en) "Save" else "সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (en) "Cancel" else "বাতিল")
            }
        }
    )

    pickingPrayerKey?.let { pKey ->
        val currentCfg = draftList.firstOrNull { it.key == pKey }
            ?: ManualPrayerConfig(pKey, ManualPrayerConfig.DEFAULT_TIMES[pKey] ?: 300)
        ComebackTimePickerDialog(
            initialMinuteOfDay = currentCfg.normalizedTimeMinute,
            title = AppStrings.prayerName(pKey, lang),
            lang = lang,
            onDismiss = { pickingPrayerKey = null },
            onConfirm = { pickedMin ->
                draftList = draftList.map {
                    if (it.key == pKey) it.copy(timeMinuteOfDay = pickedMin) else it
                }
                pickingPrayerKey = null
            }
        )
    }
}

@Composable
fun DiagnosticsDialog(
    prefs: UserPrefs,
    statuses: List<PermissionStatusItem>,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"

    var logs by remember { mutableStateOf<List<String>>(emptyList()) }
    var showTestAppPicker by remember { mutableStateOf(false) }
    var testScheduledMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        logs = vm.readDiagnosticLogs()
    }

    val accOn = PermissionManager.isAccessibilityEnabled(context)
    val notifListenerOn = PermissionManager.isNotificationListenerEnabled(context)
    val lockSnap = LockSnapshotHolder.get()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Diagnostics & System Test" else "ডায়াগনস্টিক ও সিস্টেম টেস্ট", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Accessibility: ${if (accOn) "সচল" else "বন্ধ"} · NotifListener: ${if (notifListenerOn) "সচল" else "বন্ধ"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (accOn && notifListenerOn) c.green else c.red
                )
                Text(
                    "সক্রিয় ব্লক অ্যাপ: ${AppStrings.digits(lockSnap.blockedPackages.size, lang)}",
                    fontSize = 12.sp
                )
                Text(
                    "পরবর্তী অ্যালার্ম: ${prefs.nextAlarmDescription.ifBlank { "নেই" }} (${
                        AppStrings.formatEpochTime(prefs.nextAlarmEpochMillis, lang)
                    })",
                    fontSize = 12.sp
                )
                Text(
                    "সর্বশেষ ফায়ার হওয়া অ্যালার্ম: ${prefs.lastAlarmDescription.ifBlank { "নেই" }} (${
                        AppStrings.formatEpochTime(prefs.lastAlarmEpochMillis, lang)
                    })",
                    fontSize = 12.sp
                )

                Button(
                    onClick = { showTestAppPicker = true },
                    colors = ButtonDefaults.buttonColors(containerColor = c.gold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (en) "System Test (1m delay, 2m lock)" else "সিস্টেম টেস্ট (১ মি. পর ২ মি. লক)")
                }

                if (testScheduledMsg != null) {
                    Text(testScheduledMsg!!, color = c.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (en) "Last 200 Log Lines" else "সর্বশেষ ২০০ লগ লাইন", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = {
                        val file = vm.logger.getLogFile()
                        if (file.exists()) {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "লগ শেয়ার করুন"))
                        }
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (en) "Share" else "শেয়ার")
                    }
                }

                Surface(color = c.background, modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
                    Column(modifier = Modifier.padding(8.dp).verticalScroll(rememberScrollState())) {
                        if (logs.isEmpty()) {
                            Text("কোনো লগ নেই", fontSize = 11.sp, color = c.muted)
                        } else {
                            logs.asReversed().forEach { line ->
                                Text(line, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = c.ink)
                            }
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

    if (showTestAppPicker) {
        AppPickerDialog(
            initialSelected = emptySet(),
            lang = lang,
            onDismiss = { showTestAppPicker = false },
            onConfirm = { picked ->
                val pkg = picked.firstOrNull()
                if (pkg != null) {
                    vm.startSystemSelfTest(pkg)
                    testScheduledMsg = "১ মিনিট পর $pkg-এর ওপর ২ মিনিটের টেস্ট লক ও ভাইব্রেশন শুরু হবে। অ্যাপ বন্ধ করে পরীক্ষা করুন।"
                }
                showTestAppPicker = false
            }
        )
    }
}

@Composable
fun JournalDialog(
    entries: List<JournalEntryEntity>,
    lang: String,
    onAdd: (String, String) -> Unit,
    onDelete: (JournalEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Notes & Journal" else "নোট ও জার্নাল", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (en) "Title" else "শিরোনাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(if (en) "Write note..." else "নোট লিখুন...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        if (body.isNotBlank()) {
                            onAdd(title.ifBlank { "নোট" }, body)
                            title = ""
                            body = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.green)
                ) {
                    Text(if (en) "Save Note" else "নোট সেভ করুন")
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(entries, key = { it.id }) { e ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.ink)
                                Text(e.content, fontSize = 12.sp, color = c.muted)
                            }
                            IconButton(onClick = { onDelete(e) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "মুছুন", tint = c.red, modifier = Modifier.size(18.dp))
                            }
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
