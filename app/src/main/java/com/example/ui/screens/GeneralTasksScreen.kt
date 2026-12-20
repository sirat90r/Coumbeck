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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppStrings
import com.example.data.db.GeneralTaskEntity
import com.example.ui.components.ComebackCard
import com.example.ui.components.ComebackScreenHeader
import com.example.ui.components.ComebackTimePickerDialog
import com.example.ui.theme.LocalComebackColors

@Composable
fun GeneralTasksScreen(
    tasks: List<GeneralTaskEntity>,
    lang: String,
    onAdd: (String, Int?) -> Unit,
    onToggle: (GeneralTaskEntity) -> Unit,
    onUpdate: (GeneralTaskEntity) -> Unit,
    onDelete: (GeneralTaskEntity) -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var showDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<GeneralTaskEntity?>(null) }

    Scaffold(
        containerColor = c.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showDialog = true
                },
                containerColor = c.green,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_general_task_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = if (en) "Add task" else "কাজ যোগ করুন")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ComebackScreenHeader(
                    title = AppStrings.t("tab_general", lang),
                    subtitle = if (en) "Free to-do list (does not affect plan progress)"
                    else "প্ল্যানের বাইরের কাজ — যেকোনো সময় যোগ, পরিবর্তন বা টিক দেওয়া যাবে"
                )
            }

            if (tasks.isEmpty()) {
                item {
                    ComebackCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.Checklist,
                                contentDescription = null,
                                tint = c.muted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (en) "No general tasks yet" else "এখনো কোনো সাধারণ কাজ নেই",
                                color = c.ink,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (en) "Tap + to add daily errands or notes" else "বাজার, কল বা ব্যক্তিগত কাজের তালিকা তৈরি করতে + চাপুন",
                                color = c.muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            items(tasks, key = { it.id }) { task ->
                ComebackCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (task.isDone) c.green else Color.Transparent)
                                .border(2.dp, if (task.isDone) c.green else c.greyRing, CircleShape)
                                .clickable { onToggle(task) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (task.isDone) {
                                Icon(Icons.Outlined.Check, contentDescription = "সম্পন্ন", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = if (task.isDone) c.muted else c.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (task.dueMinuteOfDay != null) {
                                Text(
                                    text = AppStrings.formatMinute12h(task.dueMinuteOfDay, lang),
                                    color = c.muted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        IconButton(onClick = {
                            editingTask = task
                            showDialog = true
                        }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "সম্পাদনা", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDelete(task) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "মুছুন", tint = c.red, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        GeneralTaskEditDialog(
            initial = editingTask,
            lang = lang,
            onDismiss = { showDialog = false },
            onSave = { title, minute ->
                val existing = editingTask
                if (existing != null) {
                    onUpdate(existing.copy(title = title, dueMinuteOfDay = minute))
                } else {
                    onAdd(title, minute)
                }
                showDialog = false
            }
        )
    }
}

@Composable
private fun GeneralTaskEditDialog(
    initial: GeneralTaskEntity?,
    lang: String,
    onDismiss: () -> Unit,
    onSave: (String, Int?) -> Unit
) {
    val c = LocalComebackColors.current
    val en = lang == "en"
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dueMinute by remember { mutableStateOf(initial?.dueMinuteOfDay) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) (if (en) "New Task" else "নতুন কাজ")
                else (if (en) "Edit Task" else "কাজ সম্পাদনা"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (en) "Task" else "কাজের বিবরণ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showTimePicker = true }, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            dueMinute?.let { AppStrings.formatMinute12h(it, lang) }
                                ?: (if (en) "Optional time" else "ঐচ্ছিক সময়")
                        )
                    }
                    if (dueMinute != null) {
                        TextButton(onClick = { dueMinute = null }) {
                            Text(if (en) "Clear" else "সরান", color = c.red)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title.trim(), dueMinute) },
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

    if (showTimePicker) {
        ComebackTimePickerDialog(
            initialMinuteOfDay = dueMinute ?: 9 * 60,
            title = if (en) "Set Time" else "সময় নির্ধারণ",
            lang = lang,
            onDismiss = { showTimePicker = false },
            onConfirm = {
                dueMinute = it
                showTimePicker = false
            }
        )
    }
}
