package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppStrings
import com.example.core.PermissionManager
import com.example.core.PermissionStatusItem
import com.example.core.PermissionStepId
import com.example.data.prefs.ManualPrayerConfig
import com.example.data.prefs.UserPrefs
import com.example.ui.MainViewModel
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackScreenHeader
import com.example.ui.components.ComebackTimePickerDialog
import com.example.ui.theme.LocalComebackColors

@Composable
fun PermissionWizardScreen(
    isRevokedGate: Boolean,
    statuses: List<PermissionStatusItem>,
    prefs: UserPrefs,
    vm: MainViewModel
) {
    val context = LocalContext.current
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"

    val steps = remember(statuses, isRevokedGate) {
        if (isRevokedGate) {
            statuses.filter { !it.isGranted }
        } else {
            statuses
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var attemptedReturn by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var showOptionalPrayerStep by remember { mutableStateOf(false) }
    var draftPrayers by remember(prefs.manualPrayers) { mutableStateOf(prefs.manualPrayers) }
    var pickingPrayerKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(steps.size) {
        if (currentIndex >= steps.size && steps.isNotEmpty()) {
            currentIndex = 0
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        vm.refreshOnResume()
        attemptedReturn = true
    }

    if (showOptionalPrayerStep && !isRevokedGate) {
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
                title = if (en) "Prayer Times (Optional)" else "নামাজের সময় (ঐচ্ছিক)",
                subtitle = if (en) "Offline manual schedule — change anytime in Profile"
                else "অফলাইন ম্যানুয়াল সময়সূচি — প্রোফাইল থেকে যেকোনো সময় পরিবর্তন করা যাবে"
            )

            ComebackCard {
                Text(
                    text = if (en) "Set your daily prayer times below. Tap any time to edit."
                    else "নিচের সময়গুলো আপনার এলাকার সাথে মিলিয়ে নিন (ট্যাপ করে পরিবর্তন করুন):",
                    color = c.muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(12.dp))
                draftPrayers.forEach { cfg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.track),
                        color = c.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { pickingPrayerKey = cfg.key }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = AppStrings.prayerName(cfg.key, lang),
                                color = c.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = AppStrings.formatMinute12h(cfg.normalizedTimeMinute, lang),
                                    color = c.green,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    tint = c.green,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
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
                    onClick = { vm.completeWizard() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(if (en) "Skip" else "এড়িয়ে যান")
                }
                Button(
                    onClick = {
                        vm.saveAllManualPrayers(draftPrayers)
                        vm.completeWizard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(if (en) "Save & Finish" else "সংরক্ষণ ও শুরু", fontWeight = FontWeight.Bold)
                }
            }
        }

        pickingPrayerKey?.let { pKey ->
            val currentCfg = draftPrayers.firstOrNull { it.key == pKey }
                ?: ManualPrayerConfig(pKey, ManualPrayerConfig.DEFAULT_TIMES[pKey] ?: 300)
            ComebackTimePickerDialog(
                initialMinuteOfDay = currentCfg.normalizedTimeMinute,
                title = AppStrings.prayerName(pKey, lang),
                lang = lang,
                onDismiss = { pickingPrayerKey = null },
                onConfirm = { pickedMin ->
                    draftPrayers = draftPrayers.map {
                        if (it.key == pKey) it.copy(timeMinuteOfDay = pickedMin) else it
                    }
                    pickingPrayerKey = null
                }
            )
        }
        return
    }

    if (steps.isEmpty()) {
        LaunchedEffect(statuses.size, isRevokedGate) {
            if (statuses.isNotEmpty() && !isRevokedGate) {
                showOptionalPrayerStep = true
            } else {
                vm.refreshOnResume()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = c.green)
        }
        return
    }

    val step = steps[currentIndex.coerceIn(0, steps.lastIndex)]
    val isStepSatisfied = when (step.id) {
        PermissionStepId.VENDOR_GUIDE -> PermissionManager.areVivoStepsDone(prefs)
        else -> step.isGranted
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
            title = if (isRevokedGate) AppStrings.t("perm_gate_title", lang)
            else AppStrings.t("perm_wizard_title", lang),
            subtitle = "${AppStrings.digits(currentIndex + 1, lang)}/${AppStrings.digits(steps.size, lang)}"
        )

        LinearProgressIndicator(
            progress = { (currentIndex + 1).toFloat() / steps.size.coerceAtLeast(1) },
            color = c.green,
            trackColor = c.track,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )

        Spacer(Modifier.height(16.dp))

        ComebackCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isStepSatisfied) c.softGreen else c.lightRed
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isStepSatisfied) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = if (isStepSatisfied) c.green else c.red,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isStepSatisfied) AppStrings.t("perm_granted", lang)
                            else AppStrings.t("perm_pending", lang),
                            color = if (isStepSatisfied) c.green else c.red,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = if (en) step.titleEn else step.titleBn,
                color = c.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (en) step.descEn else step.descBn,
                color = c.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            // Special UI for Accessibility step path
            if (step.id == PermissionStepId.ACCESSIBILITY) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.softGreen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (en) "How to enable:" else "চালু করার পথ:",
                            color = c.green,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "ডাউনলোড করা সার্ভিস > Comeback > চালু করুন",
                            color = c.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Special UI for Vivo / Vendor Guide
            if (step.id == PermissionStepId.VENDOR_GUIDE) {
                Spacer(Modifier.height(14.dp))
                val vivoItems = if (PermissionManager.isVivoOrIqoo()) {
                    listOf(
                        Triple("autostart", "১. অটোস্টার্ট চালু করুন", "Settings > Apps & permissions > Permission management > Autostart > Comeback ON"),
                        Triple("bg_power", "২. হাই ব্যাকগ্রাউন্ড পাওয়ার", "Settings > Battery > High background power consumption > Comeback > Allow"),
                        Triple("bg_popup", "৩. ব্যাকগ্রাউন্ড ও লক-স্ক্রিন পপ-আপ", "Settings > Apps & permissions > App management > Comeback > Permissions > \"Display pop-ups while running in the background\" ও \"Display pop-ups on lock screen\" > Allow"),
                        Triple("recent_lock", "৪. Recent Apps-এ লক করুন", "Recent Apps খুলে Comeback কার্ড নিচে টানুন বা লক আইকনে ট্যাপ করে লক করুন"),
                        Triple("power_mode", "৫. পাওয়ার সেভিং বন্ধ রাখুন", "Low power mode বা Super power-saving mode চালু করবেন না")
                    )
                } else {
                    listOf(
                        Triple("autostart", "১. অটোস্টার্ট চালু করুন", "ফোনের Settings > Apps > Comeback > Autostart চালু করুন"),
                        Triple("bg_power", "২. ব্যাকগ্রাউন্ড সীমা বন্ধ করুন", "Battery settings-এ Comeback-কে Unrestricted / Don't optimize করুন"),
                        Triple("bg_popup", "৩. ব্যাকগ্রাউন্ড ও লক-স্ক্রিন পপ-আপ", "App Permissions থেকে ব্যাকগ্রাউন্ড ও লক-স্ক্রিন পপ-আপ Allow করুন"),
                        Triple("recent_lock", "৪. Recent Apps-এ পিন/লক করুন", "Recent Apps থেকে Comeback লক করে রাখুন"),
                        Triple("power_mode", "৫. পাওয়ার সেভিং বন্ধ রাখুন", "ব্যাটারি সেভার মোড বন্ধ রাখুন")
                    )
                }

                vivoItems.forEach { (key, title, path) ->
                    val checked = when (key) {
                        "autostart" -> prefs.vivoAutostartDone
                        "bg_power" -> prefs.vivoBgPowerDone
                        "bg_popup" -> prefs.vivoBgPopupDone
                        "recent_lock" -> prefs.vivoRecentLockDone
                        else -> prefs.vivoPowerModeDone
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (checked) c.green else c.track),
                        color = if (checked) c.softGreen else c.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { vm.setVivoStepDone(key, !checked) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { vm.setVivoStepDone(key, it) },
                                colors = CheckboxDefaults.colors(checkedColor = c.green)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(path, color = c.muted, fontSize = 12.sp, lineHeight = 16.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (checked) (if (en) "Done" else "আমি করেছি ✓") else (if (en) "Tap checkbox when done" else "হলে টিক দিন (আমি করেছি)"),
                                    color = if (checked) c.green else c.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (attemptedReturn && !isStepSatisfied) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.lightRed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (en) "Permission is still not enabled. Please enable it and try again."
                        else "অনুমতি এখনও চালু হয়নি। অনুগ্রহ করে সেটিংস থেকে চালু করে আবার চেষ্টা করুন।",
                        color = c.red,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary action button to grant/open exact Settings page
            Button(
                onClick = {
                    attemptedReturn = true
                    when (step.id) {
                        PermissionStepId.NOTIFICATIONS -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionManager.openNotificationSettings(context)
                            }
                        }
                        PermissionStepId.EXACT_ALARMS -> PermissionManager.openExactAlarmSettings(context)
                        PermissionStepId.BATTERY_OPTIMIZATION -> PermissionManager.openBatteryOptimizationSettings(context)
                        PermissionStepId.OVERLAY -> PermissionManager.openOverlaySettings(context)
                        PermissionStepId.USAGE_ACCESS -> PermissionManager.openUsageAccessSettings(context)
                        PermissionStepId.ACCESSIBILITY -> showAccessibilityDisclosure = true
                        PermissionStepId.NOTIFICATION_LISTENER -> PermissionManager.openNotificationListenerSettings(context)
                        PermissionStepId.FULL_SCREEN_INTENT -> PermissionManager.openFullScreenIntentSettings(context)
                        PermissionStepId.VENDOR_GUIDE -> {
                            if (PermissionManager.isVivoOrIqoo()) {
                                PermissionManager.openVivoVendorSettings(context)
                            } else {
                                PermissionManager.openAppDetailsSettings(context)
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_permission_button")
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        step.id == PermissionStepId.VENDOR_GUIDE -> if (en) "Open Device Settings" else "ফোন সেটিংস খুলুন"
                        attemptedReturn && !isStepSatisfied -> AppStrings.t("perm_retry", lang)
                        else -> if (en) "Grant Permission" else "অনুমতি দিন"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (step.id == PermissionStepId.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && attemptedReturn && !isStepSatisfied) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { PermissionManager.openNotificationSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (en) "Open Notification Settings" else "নোটিফিকেশন সেটিংস খুলুন")
                }
            }

            if (step.id == PermissionStepId.VENDOR_GUIDE) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { PermissionManager.openAppDetailsSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (en) "Open App Info (Pop-up Permissions)" else "App Info খুলুন (পপ-আপ অনুমতি)")
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (currentIndex > 0) {
                OutlinedButton(
                    onClick = {
                        currentIndex--
                        attemptedReturn = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(if (en) "Back" else "পেছনে")
                }
            }

            Button(
                onClick = {
                    vm.refreshOnResume()
                    if (currentIndex < steps.lastIndex) {
                        currentIndex++
                        attemptedReturn = false
                    } else if (!isRevokedGate) {
                        showOptionalPrayerStep = true
                    }
                },
                enabled = isStepSatisfied,
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.gold,
                    contentColor = Color.White,
                    disabledContainerColor = c.track,
                    disabledContentColor = c.muted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("wizard_next_button")
            ) {
                Text(
                    text = if (currentIndex < steps.lastIndex) AppStrings.t("perm_next", lang)
                    else if (!isRevokedGate) (if (en) "Next: Prayer Times" else "পরবর্তী: নামাজের সময়")
                    else AppStrings.t("perm_finish", lang),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            icon = { Icon(Icons.Outlined.Security, contentDescription = null, tint = c.green) },
            title = {
                Text(
                    if (en) "Accessibility Service Disclosure" else "অ্যাক্সেসিবিলিটি সার্ভিস সম্পর্কে স্পষ্ট তথ্য",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (en) {
                        "Comeback only reads which app package is currently in the foreground to enforce your app locks. It NEVER reads screen text, passwords, or messages, and data never leaves your phone.\n\nPath: Downloaded services > Comeback > Turn ON."
                    } else {
                        "এই সার্ভিসটি শুধুমাত্র বর্তমানে কোন অ্যাপটি স্ক্রিনে খোলা আছে তা দেখে আপনার নির্ধারিত লক কার্যকর করে।\n\n• এটি কখনোই স্ক্রিনের লেখা, পাসওয়ার্ড বা মেসেজ পড়ে না।\n• কোনো তথ্য ফোনের বাইরে যায় না।\n\nচালু করার পথ: ডাউনলোড করা সার্ভিস > Comeback > চালু করুন।"
                    },
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosure = false
                        PermissionManager.openAccessibilitySettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.green)
                ) {
                    Text(if (en) "Open Settings" else "সেটিংসে যান")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text(if (en) "Cancel" else "বাতিল")
                }
            }
        )
    }
}
