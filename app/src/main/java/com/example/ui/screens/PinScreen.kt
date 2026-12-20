package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.prefs.UserPrefs
import com.example.ui.components.ComebackLogo
import com.example.ui.theme.LocalComebackColors
import kotlinx.coroutines.delay

@Composable
fun PinScreen(
    isCreating: Boolean,
    prefs: UserPrefs,
    onPinCreated: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onWipeAllData: () -> Unit
) {
    val c = LocalComebackColors.current
    val lang = prefs.language
    val en = lang == "en"

    var entered by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var showForgotConfirmDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val lockoutRemainingSec = ((prefs.pinLockoutUntilMillis - nowMs) / 1000L).coerceAtLeast(0L)
    val isLockedOut = !isCreating && lockoutRemainingSec > 0L

    LaunchedEffect(prefs.pinLockoutUntilMillis) {
        while (System.currentTimeMillis() < prefs.pinLockoutUntilMillis) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val title = when {
        isCreating && firstPin == null -> AppStrings.t("pin_create_title", lang)
        isCreating && firstPin != null -> AppStrings.t("pin_confirm_title", lang)
        else -> AppStrings.t("pin_title", lang)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(16.dp))
            ComebackLogo(size = 96.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "COMEBACK",
                color = c.green,
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                color = c.ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(22.dp))

            // 4 PIN dots
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                for (i in 0 until 4) {
                    val filled = i < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) c.green else Color.Transparent)
                            .border(2.dp, if (filled) c.green else c.greyRing, CircleShape)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            if (isLockedOut) {
                Text(
                    text = if (en) "Too many attempts. Wait ${lockoutRemainingSec}s"
                    else "অনেকবার ভুল হয়েছে। ${AppStrings.digits(lockoutRemainingSec)} সেকেন্ড অপেক্ষা করুন",
                    color = c.red,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            } else if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = c.red,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                Spacer(Modifier.height(18.dp))
            }
        }

        // 3x4 round keypad (64dp keys) with "মুছুন"
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Spacer(Modifier.size(64.dp))
                        } else if (key == "DEL") {
                            Surface(
                                shape = CircleShape,
                                color = c.track,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isLockedOut && entered.isNotEmpty()) {
                                        entered = entered.dropLast(1)
                                        errorMsg = null
                                    }
                                    .testTag("pin_delete_key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = AppStrings.t("pin_delete", lang),
                                        color = c.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = c.card,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isLockedOut) {
                                        if (entered.length < 4) {
                                            errorMsg = null
                                            val next = entered + key
                                            entered = next
                                            if (next.length == 4) {
                                                if (isCreating) {
                                                    if (firstPin == null) {
                                                        firstPin = next
                                                        entered = ""
                                                    } else if (firstPin == next) {
                                                        onPinCreated(next)
                                                    } else {
                                                        firstPin = null
                                                        entered = ""
                                                        errorMsg = AppStrings.t("pin_mismatch", lang)
                                                    }
                                                } else {
                                                    val ok = onVerifyPin(next)
                                                    if (!ok) {
                                                        entered = ""
                                                        errorMsg = AppStrings.t("pin_wrong", lang)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = AppStrings.digits(key, lang),
                                        color = c.ink,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isCreating) {
            TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pin_forgot_button")
            ) {
                Text(
                    text = AppStrings.t("pin_forgot", lang),
                    color = c.muted,
                    fontSize = 14.sp
                )
            }
        } else {
            Spacer(Modifier.height(48.dp))
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text(AppStrings.t("pin_forgot", lang), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (en) "Comeback stores your PIN locally as a one-way salted hash. The only recovery option is erasing all app data and starting fresh."
                    else "আপনার নিরাপত্তার জন্য PIN ফোনে এনক্রিপ্টেড অবস্থায় থাকে এবং পুনরুদ্ধার করা যায় না। একমাত্র উপায় হলো সব ডেটা মুছে নতুন করে শুরু করা।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForgotDialog = false
                        showForgotConfirmDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.red)
                ) {
                    Text(if (en) "Erase & Reset" else "সব ডেটা মুছে রিসেট করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text(if (en) "Cancel" else "বাতিল")
                }
            }
        )
    }

    if (showForgotConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showForgotConfirmDialog = false },
            title = { Text(if (en) "Are you sure?" else "নিশ্চিত তো?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (en) "All plans, tasks, logs, streaks, and journal entries will be permanently deleted."
                    else "আপনার বর্তমান প্ল্যান, কাজের ইতিহাস, স্ট্রিক ও জার্নাল স্থায়ীভাবে মুছে যাবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForgotConfirmDialog = false
                        onWipeAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.red)
                ) {
                    Text(if (en) "Yes, Delete All" else "হ্যাঁ, মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotConfirmDialog = false }) {
                    Text(if (en) "Keep Data" else "না, থাকুক")
                }
            }
        )
    }
}
