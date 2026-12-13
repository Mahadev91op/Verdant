package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.theme.VerdantTheme

fun studySubjectIconVector(icon: StudySubjectIcon): ImageVector = when (icon) {
    StudySubjectIcon.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    StudySubjectIcon.CODE -> Icons.Outlined.Code
    StudySubjectIcon.SCIENCE -> Icons.Outlined.Science
    StudySubjectIcon.MATH -> Icons.Outlined.Calculate
    StudySubjectIcon.GLOBE -> Icons.Outlined.Public
    StudySubjectIcon.PALETTE -> Icons.Outlined.Palette
    StudySubjectIcon.BUSINESS -> Icons.Outlined.WorkOutline
    StudySubjectIcon.LAW -> Icons.Outlined.Gavel
    StudySubjectIcon.LANGUAGE -> Icons.Outlined.Translate
    StudySubjectIcon.SCHOOL -> Icons.Outlined.School
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudySubjectEditorDialog(
    existing: StudySubject?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        icon: StudySubjectIcon,
        colorHex: Long,
        learningGoal: String,
        targetDate: String
    ) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var icon by remember { mutableStateOf(StudySubjectIcon.fromRaw(existing?.icon ?: StudySubjectIcon.BOOK.key)) }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: STUDY_SUBJECT_COLORS.first()) }
    var learningGoal by remember { mutableStateOf(existing?.learningGoal ?: "") }
    var targetDate by remember { mutableStateOf(existing?.targetDate ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "Add Study Subject" else "Edit Subject") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 60) title = it },
                    label = { Text("Subject name *") },
                    placeholder = { Text("e.g., Physics, React, Economics") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subject_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = learningGoal,
                    onValueChange = { if (it.length <= 200) learningGoal = it },
                    label = { Text("Learning goal (optional)") },
                    placeholder = { Text("e.g., Complete core syllabus & practice tests") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { if (it.length <= 10) targetDate = it },
                    label = { Text("Target date (YYYY-MM-DD, optional)") },
                    placeholder = { Text("2027-03-31") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Color", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STUDY_SUBJECT_COLORS.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) c.onSurface else c.outlineSubtle,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text("Icon", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudySubjectIcon.entries.forEach { opt ->
                        val selected = icon == opt
                        FilterChip(
                            selected = selected,
                            onClick = { icon = opt },
                            leadingIcon = {
                                Icon(
                                    studySubjectIconVector(opt),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(opt.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim(), description.trim(), icon, colorHex, learningGoal.trim(), targetDate.trim())
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_subject_button")
            ) {
                Text(if (existing == null) "Save Subject" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyTopicEditorDialog(
    subjectTitle: String,
    parentTopic: StudyTopic?,
    existing: StudyTopic?,
    onDismiss: () -> Unit,
    onSave: (StudyTopicKind, String, String, String) -> Unit
) {
    val c = VerdantTheme.colors
    var kind by remember {
        mutableStateOf(
            StudyTopicKind.fromRaw(
                existing?.kind ?: if (parentTopic != null) StudyTopicKind.SUBTOPIC.name else StudyTopicKind.TOPIC.name
            )
        )
    }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var resourceUrl by remember { mutableStateOf(existing?.resourceUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = {
            Text(
                if (existing != null) "Edit ${kind.label}"
                else if (parentTopic != null) "Add under \"${parentTopic.title}\""
                else "Add to $subjectTitle"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Item Type", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StudyTopicKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_topic_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 1000) description = it },
                    label = { Text("Notes / Details (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = resourceUrl,
                    onValueChange = { if (it.length <= 500) resourceUrl = it },
                    label = { Text("Resource / Reference link (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(kind, title.trim(), description.trim(), resourceUrl.trim()) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_study_topic_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyGoalEditorDialog(
    subjects: List<StudySubject>,
    existing: StudyGoal?,
    onDismiss: () -> Unit,
    onSave: (
        subjectId: String?,
        title: String,
        goalType: StudyGoalType,
        target: Long,
        currentProgress: Long,
        unit: StudyGoalUnit,
        customUnitLabel: String,
        targetDate: String
    ) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var subjectId by remember { mutableStateOf(existing?.subjectId) }
    var goalType by remember { mutableStateOf(StudyGoalType.fromRaw(existing?.goalType ?: StudyGoalType.SUBJECT.name)) }
    var unit by remember { mutableStateOf(StudyGoalUnit.fromRaw(existing?.unit ?: StudyGoalUnit.MINUTES.name)) }
    var customUnit by remember { mutableStateOf(existing?.customUnitLabel ?: "") }
    var targetStr by remember { mutableStateOf((existing?.target ?: 60L).toString()) }
    var progressStr by remember { mutableStateOf((existing?.currentProgress ?: 0L).toString()) }
    var targetDate by remember { mutableStateOf(existing?.targetDate ?: DateUtils.dateKeyOffset(7)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Study Goal" else "Edit Study Goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Goal title *") },
                    placeholder = { Text("e.g., Finish 5 Algebra chapters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_goal_title_input")
                )
                Text("Goal Type", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudyGoalType.entries.forEach { gt ->
                        FilterChip(
                            selected = goalType == gt,
                            onClick = { goalType = gt },
                            label = { Text(gt.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (subjects.isNotEmpty()) {
                    Text("Subject (Optional)", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = subjectId == null,
                            onClick = { subjectId = null },
                            label = { Text("All Subjects", maxLines = 1, softWrap = false) }
                        )
                        subjects.filter { !it.isArchived }.forEach { subj ->
                            FilterChip(
                                selected = subjectId == subj.id,
                                onClick = { subjectId = subj.id },
                                label = { Text(subj.title, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                Text("Target Unit", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudyGoalUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (unit == StudyGoalUnit.CUSTOM) {
                    OutlinedTextField(
                        value = customUnit,
                        onValueChange = { if (it.length <= 30) customUnit = it },
                        label = { Text("Custom unit (e.g., problems, pages)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = progressStr,
                        onValueChange = { progressStr = it.filter(Char::isDigit).take(6) },
                        label = { Text("Current") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetStr,
                        onValueChange = { targetStr = it.filter(Char::isDigit).take(6) },
                        label = { Text("Target *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { if (it.length <= 10) targetDate = it },
                    label = { Text("Target date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tgt = (targetStr.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    val cur = (progressStr.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    if (title.isNotBlank()) {
                        onSave(subjectId, title.trim(), goalType, tgt, cur, unit, customUnit.trim(), targetDate.trim())
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_study_goal_button")
            ) {
                Text("Save Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyReminderEditorDialog(
    subjects: List<StudySubject>,
    onDismiss: () -> Unit,
    onSave: (subjectId: String?, title: String, type: StudyReminderType, time: String, days: List<Long>) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf("") }
    var subjectId by remember { mutableStateOf<String?>(null) }
    var reminderType by remember { mutableStateOf(StudyReminderType.SESSION) }
    var timeStr by remember { mutableStateOf("18:00") }
    var selectedDays by remember { mutableStateOf(setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)) }
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text("New Study Reminder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Reminder title *") },
                    placeholder = { Text("e.g., Evening Revision Block") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_reminder_title_input")
                )
                Text("Reminder Type", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudyReminderType.entries.forEach { rt ->
                        FilterChip(
                            selected = reminderType == rt,
                            onClick = { reminderType = rt },
                            label = { Text(rt.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (subjects.isNotEmpty()) {
                    Text("Subject (Optional)", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = subjectId == null,
                            onClick = { subjectId = null },
                            label = { Text("General", maxLines = 1, softWrap = false) }
                        )
                        subjects.filter { !it.isArchived }.forEach { subj ->
                            FilterChip(
                                selected = subjectId == subj.id,
                                onClick = { subjectId = subj.id },
                                label = { Text(subj.title, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = timeStr,
                    onValueChange = { if (it.length <= 5) timeStr = it },
                    label = { Text("Time (HH:mm 24h)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Days", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayLetters.forEachIndexed { idx, letter ->
                        val iso = (idx + 1).toLong()
                        val active = selectedDays.contains(iso)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (active) c.primary else c.surfaceCanvas)
                                .border(1.dp, if (active) c.primary else c.outlineSubtle, CircleShape)
                                .clickable {
                                    selectedDays = if (active && selectedDays.size > 1) selectedDays - iso else selectedDays + iso
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(letter, style = MaterialTheme.typography.labelSmall, color = if (active) c.onPrimary else c.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(subjectId, title.trim(), reminderType, timeStr.ifBlank { "18:00" }, selectedDays.sorted())
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_study_reminder_button")
            ) {
                Text("Save Reminder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
