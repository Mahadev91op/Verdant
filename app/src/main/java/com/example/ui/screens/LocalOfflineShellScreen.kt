package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Full Local-Only Offline Personal Mode workspace for first-time offline users.
 * Clearly labeled as "Local-Only Mode (Not Cloud Synced)" with a local installation ID
 * (never a fake public UID) and controlled merge-to-cloud when the user chooses to sign in with Google.
 */
@Composable
fun LocalOfflineShellScreen(
    localStore: LocalOfflineStore,
    onRequestGoogleSignIn: () -> Unit
) {
    val c = VerdantTheme.colors
    val scope = rememberCoroutineScope()
    var bundle by remember { mutableStateOf<LocalOfflineProfileBundle?>(null) }
    var newTaskTitle by remember { mutableStateOf("") }
    var newHabitTitle by remember { mutableStateOf("") }
    var showAddStudyDialog by remember { mutableStateOf(false) }

    val today = remember { DateUtils.todayDateKey() }

    LaunchedEffect(Unit) {
        val loaded = localStore.loadBundle()
        val eval = ActiveDayEngine.evaluateAppOpen(
            currentActiveDayCount = loaded.activeDayCount,
            lastActiveDayDate = loaded.lastActiveDayDate,
            todayDateKey = today
        )
        val updated = if (!eval.clockTamperDetected && eval.advancedToday) {
            loaded.copy(activeDayCount = eval.newActiveDayCount, lastActiveDayDate = today)
        } else {
            loaded
        }
        localStore.saveBundle(updated)
        bundle = updated
    }

    fun persist(updated: LocalOfflineProfileBundle) {
        bundle = updated
        scope.launch { localStore.saveBundle(updated) }
    }

    val current = bundle ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .navigationBarsPadding()
    ) {
        // Explicit Local-Only Mode Header Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("local_only_mode_banner"),
            shape = RoundedCornerShape(14.dp),
            color = c.tertiarySoft,
            border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = c.tertiaryText, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Local-Only Offline Profile",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.tertiaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Saved on this device (${current.localDeviceId}). Sign in anytime to sync & merge.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tertiaryText.copy(alpha = 0.9f)
                    )
                }
                Button(
                    onClick = onRequestGoogleSignIn,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("local_mode_sign_in_button")
                ) {
                    Text("Sign In", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Active Day + Provisional XP Card
            item {
                val levelInfo = LevelProgression.fromXp(current.sunlightXp)
                VerdantCard(containerColor = c.surfaceTint, borderColor = c.primary.copy(alpha = 0.3f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(current.displayName, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text(
                                text = "Lv.${levelInfo.level} ${levelInfo.rankTitle} • Active Day ${current.activeDayCount}/365",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.primaryText
                            )
                        }
                        Surface(shape = CircleShape, color = c.surfaceElevated) {
                            Text(
                                text = "${current.sunlightXp} XP (Provisional)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                color = c.primaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val canClaimToday = !current.claimedActiveDays.contains(current.activeDayCount)
                    if (canClaimToday) {
                        val reward = ActiveDayCatalog.getReward(current.activeDayCount)
                        OutlinedButton(
                            onClick = {
                                persist(
                                    current.copy(
                                        sunlightXp = current.sunlightXp + reward.xp,
                                        gardenCoins = current.gardenCoins + reward.coins,
                                        claimedActiveDays = (current.claimedActiveDays + current.activeDayCount).distinct()
                                    )
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("local_claim_active_day")
                        ) {
                            Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Claim Active Day ${current.activeDayCount} (+${reward.xp} XP, Provisional)")
                        }
                    }
                }
            }

            // Local Tasks Card
            item {
                VerdantCard {
                    Text("Today's Local Tasks", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTaskTitle,
                            onValueChange = { if (it.length <= 100) newTaskTitle = it },
                            placeholder = { Text("Add an offline task…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("local_task_input")
                        )
                        Button(
                            onClick = {
                                val title = newTaskTitle.trim()
                                if (title.isNotEmpty()) {
                                    val task = LocalTaskItem(
                                        id = UUID.randomUUID().toString().replace("-", "").take(12),
                                        title = title,
                                        dateKey = today
                                    )
                                    persist(current.copy(tasks = listOf(task) + current.tasks))
                                    newTaskTitle = ""
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("local_task_add_button")
                        ) {
                            Text("Add")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (current.tasks.isEmpty()) {
                        Text(
                            text = "No offline tasks yet. Add one above — it will merge into your cloud account when you sign in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            current.tasks.forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.completed,
                                        onCheckedChange = { checked ->
                                            val xpGain = if (checked && !task.completed) 10L else 0L
                                            persist(
                                                current.copy(
                                                    sunlightXp = current.sunlightXp + xpGain,
                                                    tasks = current.tasks.map {
                                                        if (it.id == task.id) it.copy(completed = checked) else it
                                                    }
                                                )
                                            )
                                        }
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Local Habits Card
            item {
                VerdantCard {
                    Text("Local Daily Habits", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newHabitTitle,
                            onValueChange = { if (it.length <= 80) newHabitTitle = it },
                            placeholder = { Text("Add an offline habit…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("local_habit_input")
                        )
                        Button(
                            onClick = {
                                val title = newHabitTitle.trim()
                                if (title.isNotEmpty()) {
                                    val habit = LocalHabitItem(
                                        id = UUID.randomUUID().toString().replace("-", "").take(12),
                                        title = title
                                    )
                                    persist(current.copy(habits = listOf(habit) + current.habits))
                                    newHabitTitle = ""
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("local_habit_add_button")
                        ) {
                            Text("Add")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    current.habits.forEach { h ->
                        val doneToday = h.completedDates.contains(today)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = doneToday,
                                onCheckedChange = { checked ->
                                    val nextDates = if (checked) (h.completedDates + today).distinct() else h.completedDates - today
                                    val xpGain = if (checked && !doneToday) 15L else 0L
                                    persist(
                                        current.copy(
                                            sunlightXp = current.sunlightXp + xpGain,
                                            habits = current.habits.map { if (it.id == h.id) it.copy(completedDates = nextDates) else it }
                                        )
                                    )
                                }
                            )
                            Text(h.title, style = MaterialTheme.typography.bodyMedium, color = c.onSurface, modifier = Modifier.weight(1f))
                            Text("${h.completedDates.size}d", style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono), color = c.primaryText)
                        }
                    }
                }
            }

            // Local Quick Study Log Card
            item {
                VerdantCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Study Log", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            val totalMins = current.studySessions.sumOf { it.durationMinutes }
                            Text("${current.studySessions.size} sessions • ${totalMins}m logged locally", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                        FilledTonalButton(onClick = { showAddStudyDialog = true }) {
                            Text("+ Log")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Community Leaderboard, 10-Digit Public UID, and Cross-Device Cloud Sync require signing in with Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    if (showAddStudyDialog) {
        var subject by remember { mutableStateOf("Deep Study") }
        var minsInput by remember { mutableStateOf("25") }
        AlertDialog(
            onDismissRequest = { showAddStudyDialog = false },
            title = { Text("Log Offline Focus Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it.take(40) }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = minsInput, onValueChange = { minsInput = it.filter(Char::isDigit).take(3) }, label = { Text("Minutes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mins = (minsInput.toLongOrNull() ?: 25L).coerceIn(1L, 360L)
                    val item = LocalStudyItem(
                        id = UUID.randomUUID().toString().replace("-", "").take(12),
                        subject = subject.trim().ifBlank { "Study" },
                        durationMinutes = mins,
                        dateKey = today
                    )
                    val xpGain = ((mins * 25L) / 30L).coerceAtLeast(5L)
                    persist(current.copy(sunlightXp = current.sunlightXp + xpGain, studySessions = listOf(item) + current.studySessions))
                    showAddStudyDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddStudyDialog = false }) { Text("Cancel") } }
        )
    }
}
