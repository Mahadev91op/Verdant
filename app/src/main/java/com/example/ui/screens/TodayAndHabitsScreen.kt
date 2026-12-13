package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.NotificationHelper
import com.example.data.*
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.CompactSaplingIllustration
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import com.example.ui.viewmodel.VerdantViewModel

@Composable
fun TodayAndHabitsScreen(
    profile: UserProfile?,
    tasks: List<DailyTask>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    studySessions: List<StudySession>,
    gardenPlots: List<GardenPlot>,
    viewModel: VerdantViewModel,
    onOpenSettings: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenGarden: () -> Unit,
    goals: List<Goal> = emptyList(),
    routines: List<Routine> = emptyList(),
    onToggleRoutineToday: (Routine) -> Unit = {},
    onOpenHub: () -> Unit = {},
    dailyMissions: List<DailyMission> = emptyList(),
    dailySummary: DailySummarySnapshot? = null,
    onClaimMission: (DailyMission) -> Unit = {},
    onOpenActiveDay365: () -> Unit = {}
) {
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings
    val context = LocalContext.current
    val todayKey = remember { DateUtils.todayDateKey() }
    val isDailyRewardClaimedToday by viewModel.isDailyRewardClaimedToday.collectAsState()

    var showHabitsTab by remember { mutableStateOf(false) }
    var selectedHabitDateKey by remember { mutableStateOf(todayKey) }
    var showArchivedHabits by remember { mutableStateOf(false) }
    var missionsExpanded by remember { mutableStateOf(true) }

    // Modal states
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<DailyTask?>(null) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }

    val todayTasks = remember(tasks, todayKey) {
        tasks.filter { it.dateKey == todayKey || it.dateKey.isBlank() }
    }
    val activeHabits = remember(habits) { habits.filter { !it.archived } }
    val archivedHabits = remember(habits) { habits.filter { it.archived } }
    val logsByDate = remember(habitLogs) { habitLogs.associateBy { it.dateKey } }
    val todayHabitLog = logsByDate[todayKey]
    val todayStudyMins = remember(studySessions, todayKey) {
        studySessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }

    // Real-time Daily Progress % (Tasks + Scheduled Active Habits + Study Goal)
    val todayIsoDay = remember(todayKey) { DateUtils.currentIsoDayOfWeek(todayKey) }
    val scheduledTodayHabits = remember(activeHabits, todayIsoDay) {
        activeHabits.filter { it.isScheduledOnIsoDay(todayIsoDay) }
    }
    val completedTasksCount = todayTasks.count { it.completed }
    val completedHabitsCount = scheduledTodayHabits.count { h ->
        (todayHabitLog?.entries?.get(h.id) ?: 0L) >= h.targetCount
    }
    val studyGoalMins = (profile?.dailyStudyGoalMinutes ?: 180L).coerceAtLeast(15L)
    val studyDoneGoal = if (todayStudyMins >= studyGoalMins) 1 else 0
    val totalGoals = (todayTasks.size + scheduledTodayHabits.size + 1).coerceAtLeast(1)
    val completedGoals = completedTasksCount + completedHabitsCount + studyDoneGoal
    val progressFraction = (completedGoals.toFloat() / totalGoals.toFloat()).coerceIn(0f, 1f)
    val progressPct = (progressFraction * 100).toInt()

    val primaryPlot = remember(gardenPlots) {
        gardenPlots.firstOrNull { it.plotIndex == 4L && it.species != TreeSpecies.EMPTY.name }
            ?: gardenPlots.firstOrNull { it.species != TreeSpecies.EMPTY.name }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surfaceCanvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header (matches Stitch Today / Daily Habits)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showHabitsTab) "Daily Habits" else DateUtils.greetingForCurrentHour(),
                            style = MaterialTheme.typography.headlineLarge,
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = DateUtils.formatShortDateHeader(todayKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showHabitsTab) {
                            // Streak Freezes Badge (exact Stitch Habits header)
                            Surface(
                                shape = CircleShape,
                                color = c.secondarySoft,
                                border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = "Streak Freezes",
                                        tint = c.secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${profile?.streakFreezes ?: 0} Freezes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.secondaryText
                                    )
                                }
                            }
                        } else {
                            // Fire Streak Pill (exact Stitch Today header)
                            Surface(
                                shape = CircleShape,
                                color = c.tertiarySoft,
                                border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.25f)),
                                modifier = Modifier.clickable { viewModel.openDailyRewardDialog() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = "Current streak",
                                        tint = c.tertiaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${profile?.currentStreak ?: 0} Days",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.tertiaryText
                                    )
                                }
                            }
                        }

                        // Growth Hub / More Button
                        Surface(
                            onClick = onOpenHub,
                            shape = CircleShape,
                            color = c.primarySoft,
                            border = BorderStroke(1.dp, c.primary.copy(alpha = 0.28f)),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("open_growth_hub_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = s.hubTitle,
                                    tint = c.primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Settings Gear Button
                        Surface(
                            onClick = onOpenSettings,
                            shape = CircleShape,
                            color = c.surfaceElevated,
                            border = BorderStroke(1.dp, c.outlineSubtle),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("open_settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Open settings",
                                    tint = c.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Segmented Switcher: Today Tasks | Daily Habits
            item {
                Surface(
                    shape = CircleShape,
                    color = c.surfaceElevated,
                    border = BorderStroke(1.dp, c.outlineSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentPill(
                            label = "Daily Command",
                            selected = !showHabitsTab,
                            onClick = { showHabitsTab = false },
                            modifier = Modifier.weight(1f).testTag("segment_today_tasks")
                        )
                        SegmentPill(
                            label = "Daily Habits",
                            selected = showHabitsTab,
                            onClick = { showHabitsTab = true },
                            modifier = Modifier.weight(1f).testTag("segment_daily_habits")
                        )
                    }
                }
            }

            if (!showHabitsTab) {
                // --- TODAY DAILY COMMAND CENTER ---
                item {
                    // Hero Summary Card (Circular Progress Ring + Compact Sapling + XP/Drops)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, c.outlineSubtle),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(c.surfaceElevated, c.surfaceTint)
                                    )
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Circular Progress Ring + Goals summary
                            Row(
                                modifier = Modifier.weight(1.1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressRing(
                                    progress = progressFraction,
                                    percentageText = "$progressPct%",
                                    size = 76.dp,
                                    strokeWidth = 7.dp
                                )
                                Column {
                                    Text(
                                        text = "Daily Goals",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.onSurface
                                    )
                                    Text(
                                        text = "$completedGoals of $totalGoals done",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(54.dp)
                                    .background(c.outlineSubtle)
                            )

                            // Right: Compact Sapling + XP & Water Drops
                            Row(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .clickable { onOpenGarden() }
                                    .padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                CompactSaplingIllustration(
                                    stage = primaryPlot?.stage ?: TreeStage.SPROUT
                                )
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = c.tertiarySoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.WbSunny,
                                                contentDescription = "Sunlight XP",
                                                tint = c.tertiaryText,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "${profile?.sunlightXp ?: 0} XP",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = c.tertiaryText
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = c.secondarySoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.WaterDrop,
                                                contentDescription = "Water Drops",
                                                tint = c.secondaryText,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "${profile?.waterDrops ?: 0}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = c.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Check-in Banner if unclaimed today
                if (profile != null && !isDailyRewardClaimedToday) {
                    item {
                        Surface(
                            onClick = { viewModel.openDailyRewardDialog() },
                            shape = RoundedCornerShape(14.dp),
                            color = c.tertiarySoft,
                            border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("claim_daily_reward_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CardGiftcard,
                                        contentDescription = "Daily Reward",
                                        tint = c.tertiaryText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Day ${(profile.checkInCycleDay.toInt() % 7) + 1} Reward Ready!",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.onTertiary
                                        )
                                        Text(
                                            text = "Tap to claim your Sunlight XP & Water Drops",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.tertiaryText
                                        )
                                    }
                                }
                                Text(
                                    text = "Claim",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.tertiaryText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 365 Active-Day Journey Banner (distinct active days, never resets)
                if (profile != null) {
                    item(key = "active_day_365_banner") {
                        val activeDay = profile.activeDayCount.toInt().coerceIn(1, 365)
                        val claimedSet = remember(profile.claimedActiveDays) {
                            profile.claimedActiveDays.map { it.toInt() }.toSet()
                        }
                        val hasUnclaimedDay = (1..activeDay).any { !claimedSet.contains(it) }
                        Surface(
                            onClick = onOpenActiveDay365,
                            shape = RoundedCornerShape(14.dp),
                            color = if (hasUnclaimedDay) c.primarySoft else c.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (hasUnclaimedDay) c.primary.copy(alpha = 0.38f) else c.outlineSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("today_active_day_365_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = "365 Active-Day Journey",
                                        tint = c.primaryText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Active Day $activeDay / 365 • Lv.${LevelProgression.fromXp(profile.sunlightXp).level}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (hasUnclaimedDay) {
                                                "Reward ready to claim — missed days never reset"
                                            } else {
                                                "Tap to view your 365-day milestones & ledger"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasUnclaimedDay) c.primaryText else c.onSurfaceMuted
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasUnclaimedDay) c.primary else c.surfaceCanvas
                                ) {
                                    Text(
                                        text = if (hasUnclaimedDay) "Claim" else "Open",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hasUnclaimedDay) c.onPrimary else c.onSurfaceMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Condition-Verified Daily Missions & Today Summary Card
                if (dailyMissions.isNotEmpty() || dailySummary != null) {
                    item(key = "daily_missions_and_summary") {
                        val claimableCount = dailyMissions.count { it.canClaim }
                        val doneCount = dailyMissions.count { it.isConditionMet }
                        VerdantCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_missions_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { missionsExpanded = !missionsExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Flag,
                                        contentDescription = null,
                                        tint = c.primaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "DAILY MISSIONS",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.onSurfaceMuted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (claimableCount > 0) {
                                        Surface(shape = CircleShape, color = c.primarySoft) {
                                            Text(
                                                text = "$claimableCount ready",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.primaryText,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$doneCount/${dailyMissions.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                        color = c.primaryText
                                    )
                                    Icon(
                                        imageVector = if (missionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (missionsExpanded) "Collapse missions" else "Expand missions",
                                        tint = c.onSurfaceMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (dailySummary != null) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMiniChip(
                                        label = "Tasks",
                                        value = "${dailySummary.completedTasks}/${dailySummary.totalTasks}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMiniChip(
                                        label = "Habits",
                                        value = "${dailySummary.completedHabits}/${dailySummary.scheduledHabits}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMiniChip(
                                        label = "Focus",
                                        value = "${dailySummary.focusMinutesToday}m",
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMiniChip(
                                        label = "Journal",
                                        value = if (dailySummary.journalLoggedToday) "Done" else "Open",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (missionsExpanded && dailyMissions.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    dailyMissions.forEach { mission ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = when {
                                                mission.isClaimed -> c.surfaceCanvas
                                                mission.canClaim -> c.primarySoft
                                                else -> c.surfaceCanvas
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (mission.canClaim) c.primary.copy(alpha = 0.4f) else c.outlineSubtle
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = mission.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = if (mission.isClaimed) c.onSurfaceMuted else c.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${mission.currentProgress}/${mission.targetProgress} • +${mission.xpReward} XP • +${mission.coinsReward} Coins",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = c.onSurfaceMuted
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                when {
                                                    mission.isClaimed -> {
                                                        Text(
                                                            text = "Claimed",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = c.primaryText,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                    mission.canClaim -> {
                                                        Button(
                                                            onClick = {
                                                                NotificationHelper.lightHaptic(context)
                                                                onClaimMission(mission)
                                                            },
                                                            shape = RoundedCornerShape(10.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                            modifier = Modifier
                                                                .defaultMinSize(minHeight = 36.dp)
                                                                .testTag("claim_mission_${mission.id}"),
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = c.primary,
                                                                contentColor = c.onPrimary
                                                            )
                                                        ) {
                                                            Text("Claim", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                    else -> {
                                                        Text(
                                                            text = "${mission.currentProgress}/${mission.targetProgress}",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                                                            color = c.onSurfaceMuted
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
                }

                // Today's Active Routines Quick Check-off
                val todayRoutines = routines.filter { it.isScheduledOnIsoDay(todayIsoDay) }
                if (todayRoutines.isNotEmpty()) {
                    item(key = "today_routines_section") {
                        VerdantCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.routines.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.onSurfaceMuted
                                )
                                Text(
                                    text = "${todayRoutines.count { it.isCompletedOn(todayKey) }}/${todayRoutines.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                    color = c.primaryText
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                todayRoutines.forEach { routine ->
                                    val done = routine.isCompletedOn(todayKey)
                                    Surface(
                                        onClick = {
                                            NotificationHelper.lightHaptic(context)
                                            onToggleRoutineToday(routine)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (done) c.primarySoft else c.surfaceCanvas,
                                        border = BorderStroke(1.dp, if (done) c.primary.copy(alpha = 0.35f) else c.outlineSubtle)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.Schedule,
                                                    contentDescription = null,
                                                    tint = if (done) c.primaryText else c.onSurfaceMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column {
                                                    Text(
                                                        text = routine.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = if (done) c.primaryText else c.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${DateUtils.formatTimeRange(routine.startMinutes.toInt(), routine.endMinutes.toInt())} • ${routine.steps.size} steps",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = c.onSurfaceMuted
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (done) "Done" else "Check",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (done) c.primaryText else c.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Time-blocked Daily To-Do List
                if (todayTasks.isEmpty()) {
                    item {
                        VerdantCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TaskAlt,
                                    contentDescription = null,
                                    tint = c.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = s.emptyTasks,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.onSurface
                                )
                                Text(
                                    text = "Add Morning, Afternoon, or Evening tasks. Each completed task awards +10 Sunlight XP & +1 Water Drop.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurfaceMuted
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        editingTask = null
                                        showTaskDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.primary,
                                        contentColor = c.onPrimary
                                    )
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add First Task")
                                }
                            }
                        }
                    }
                } else {
                    TimeBlock.entries.forEach { block ->
                        val blockTasks = todayTasks.filter { TimeBlock.fromRaw(it.timeBlock) == block }
                        if (blockTasks.isNotEmpty()) {
                            item(key = "header_${block.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = block.label.uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.onSurfaceMuted
                                    )
                                    Text(
                                        text = "${blockTasks.size} ${if (blockTasks.size == 1) "task" else "tasks"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.onSurfaceMuted
                                    )
                                }
                            }
                            items(blockTasks, key = { it.id }) { task ->
                                TaskItemCard(
                                    task = task,
                                    onToggle = {
                                        NotificationHelper.lightHaptic(context)
                                        viewModel.toggleTask(task)
                                    },
                                    onEdit = {
                                        editingTask = task
                                        showTaskDialog = true
                                    },
                                    onDelete = { viewModel.deleteTask(task.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                // --- DAILY HABITS VIEW ---
                item {
                    val weekStrip = remember { DateUtils.currentWeekStrip() }
                    VerdantCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weekStrip.forEach { day ->
                                val selected = day.dateKey == selectedHabitDateKey
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) c.primarySoft else Color.Transparent)
                                        .clickable { selectedHabitDateKey = day.dateKey }
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = day.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) c.primaryText else c.onSurfaceMuted
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.primary else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${day.dayNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) c.onPrimary else c.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeHabits.isEmpty() && archivedHabits.isEmpty()) {
                    item {
                        VerdantCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Spa,
                                    contentDescription = null,
                                    tint = c.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Plant your first daily habit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.onSurface
                                )
                                Text(
                                    text = "Track binary check-ins or quantitative goals like water intake. Completing a habit awards +15 XP & +2 Drops.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurfaceMuted
                                )
                                Button(
                                    onClick = {
                                        editingHabit = null
                                        showHabitDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.primary,
                                        contentColor = c.onPrimary
                                    )
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Habit")
                                }
                            }
                        }
                    }
                } else {
                    items(activeHabits, key = { it.id }) { habit ->
                        val selectedLog = logsByDate[selectedHabitDateKey]
                        val currentCount = selectedLog?.entries?.get(habit.id) ?: 0L
                        val selectedIso = DateUtils.currentIsoDayOfWeek(selectedHabitDateKey)
                        val isScheduled = habit.isScheduledOnIsoDay(selectedIso)
                        HabitCardItem(
                            habit = habit,
                            currentCount = currentCount,
                            isScheduled = isScheduled,
                            logsByDate = logsByDate,
                            onIncrement = {
                                NotificationHelper.lightHaptic(context)
                                val next = if (habit.habitType == HabitType.BINARY.name) {
                                    if (currentCount >= habit.targetCount) 0L else habit.targetCount
                                } else {
                                    (currentCount + 1L).coerceAtMost(habit.targetCount)
                                }
                                viewModel.logHabit(habit, selectedHabitDateKey, next)
                            },
                            onEdit = {
                                editingHabit = habit
                                showHabitDialog = true
                            },
                            onArchive = { viewModel.setHabitArchived(habit.id, true) },
                            onDelete = { viewModel.deleteHabit(habit.id) }
                        )
                    }

                    if (archivedHabits.isNotEmpty()) {
                        item(key = "archived_habits_section") {
                            VerdantCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showArchivedHabits = !showArchivedHabits },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Archived Habits (${archivedHabits.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.onSurfaceMuted
                                    )
                                    Icon(
                                        imageVector = if (showArchivedHabits) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = "Toggle archived habits",
                                        tint = c.onSurfaceMuted
                                    )
                                }
                                if (showArchivedHabits) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        archivedHabits.forEach { habit ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = habit.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = c.onSurface
                                                    )
                                                    Text(
                                                        text = "Best streak: ${habit.longestStreak}d (history preserved)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = c.onSurfaceMuted
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { viewModel.setHabitArchived(habit.id, false) }
                                                ) {
                                                    Text("Restore")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button (Emerald Circle "+" for Today, "+ New Habit" pill for Habits)
        if (!showHabitsTab) {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showTaskDialog = true
                },
                shape = CircleShape,
                containerColor = c.primary,
                contentColor = c.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("add_task_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add new task", modifier = Modifier.size(26.dp))
            }
        } else {
            ExtendedFloatingActionButton(
                onClick = {
                    editingHabit = null
                    showHabitDialog = true
                },
                shape = CircleShape,
                containerColor = c.primary,
                contentColor = c.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("add_habit_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New Habit", modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Habit", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            existing = editingTask,
            goals = goals.filter { !it.archived },
            onDismiss = { showTaskDialog = false },
            onSave = { title, block, due, priority, reminder, goalId ->
                val ed = editingTask
                if (ed == null) {
                    viewModel.addTask(title, block, due, priority, reminder, todayKey, goalId)
                } else {
                    viewModel.updateTask(ed.id, title, block, due, priority, reminder, goalId)
                }
                showTaskDialog = false
            }
        )
    }

    if (showHabitDialog) {
        HabitEditorDialog(
            existing = editingHabit,
            onDismiss = { showHabitDialog = false },
            onSave = { title, type, target, unit, sched, days, reminder ->
                val ed = editingHabit
                if (ed == null) {
                    viewModel.addHabit(title, type, target, unit, sched, days, reminder)
                } else {
                    viewModel.updateHabit(ed.id, title, type, target, unit, sched, days, reminder)
                }
                showHabitDialog = false
            }
        )
    }
}

@Composable
private fun SegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = VerdantTheme.colors
    val bg by animateColorAsState(
        targetValue = if (selected) c.primary else Color.Transparent,
        label = "seg_bg"
    )
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) c.onPrimary else c.onSurfaceMuted
        )
    }
}

@Composable
private fun TaskItemCard(
    task: DailyTask,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    val priority = TaskPriority.fromRaw(task.priority)
    val (prioBg, prioText) = when (priority) {
        TaskPriority.HIGH -> if (task.completed) c.primarySoft to c.primaryText else c.tertiarySoft to c.tertiaryText
        TaskPriority.MEDIUM -> c.secondarySoft to c.secondaryText
        TaskPriority.LOW -> c.surfaceCanvas to c.onSurfaceMuted
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        color = if (task.completed) c.surfaceTint else c.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (task.completed) c.primary.copy(alpha = 0.28f) else c.outlineSubtle
        ),
        shadowElevation = if (task.completed) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (task.completed) c.primary else Color.Transparent)
                        .border(2.dp, c.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Completed",
                            tint = c.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (task.completed) c.onSurfaceMuted else c.onSurface,
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (task.dueTime.isNotBlank()) {
                            Text(
                                text = task.dueTime,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceMuted
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = prioBg,
                            border = if (priority == TaskPriority.LOW) BorderStroke(1.dp, c.outlineSubtle) else null
                        ) {
                            Text(
                                text = priority.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = prioText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (task.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = if (task.reminderEnabled) "Reminder active" else "Reminder muted",
                    tint = if (task.reminderEnabled) c.primaryText else c.onSurfaceMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Task options",
                            tint = c.onSurfaceMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit task") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = c.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val c = VerdantTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = c.surfaceCanvas,
        border = BorderStroke(1.dp, c.outlineSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RedHatMono),
                color = c.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HabitCardItem(
    habit: Habit,
    currentCount: Long,
    isScheduled: Boolean,
    logsByDate: Map<String, HabitLog>,
    onIncrement: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val c = VerdantTheme.colors
    val type = HabitType.fromRaw(habit.habitType)
    val isDone = currentCount >= habit.targetCount
    var menuExpanded by remember { mutableStateOf(false) }

    VerdantCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = habit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(shape = CircleShape, color = c.tertiarySoft) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = "Habit streak",
                                tint = c.tertiaryText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${habit.currentStreak}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.tertiaryText
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                val subtitle = when (type) {
                    HabitType.QUANTITATIVE -> "$currentCount / ${habit.targetCount} ${habit.unit}"
                    HabitType.BINARY -> {
                        val sched = if (habit.scheduleType == HabitSchedule.DAILY.name) "Daily" else "Custom days"
                        "$sched • ${habit.reminderTime}"
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceMuted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isScheduled) {
                    Surface(
                        shape = CircleShape,
                        color = c.surfaceCanvas,
                        border = BorderStroke(1.dp, c.outlineSubtle)
                    ) {
                        Text(
                            text = "Rest day",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else if (type == HabitType.QUANTITATIVE) {
                    FilledTonalButton(
                        onClick = onIncrement,
                        enabled = !isDone,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isDone) c.primary else c.primarySoft,
                            contentColor = if (isDone) c.onPrimary else c.primaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(if (isDone) "Done" else "+1", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        onClick = onIncrement,
                        shape = CircleShape,
                        color = if (isDone) c.primary else c.surfaceCanvas,
                        border = if (isDone) null else BorderStroke(2.dp, c.primary),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Toggle habit",
                                tint = if (isDone) c.onPrimary else c.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Habit options", tint = c.onSurfaceMuted, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Edit habit") }, onClick = { menuExpanded = false; onEdit() })
                        DropdownMenuItem(text = { Text("Archive (keep history)") }, onClick = { menuExpanded = false; onArchive() })
                        DropdownMenuItem(text = { Text("Delete", color = c.error) }, onClick = { menuExpanded = false; onDelete() })
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (type == HabitType.QUANTITATIVE) {
            val pct = (currentCount.toFloat() / habit.targetCount.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(c.surfaceCanvas)
                    .border(1.dp, c.outlineSubtle, CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(c.primary)
                )
            }
        } else {
            // 14-day compact botanical heatmap row
            val last14 = remember { DateUtils.lastNDaysKeys(14) }
            val completedIn14 = last14.count { key ->
                (logsByDate[key]?.entries?.get(habit.id) ?: 0L) >= habit.targetCount
            }
            val consistencyPct = (completedIn14 * 100) / 14
            HorizontalDivider(color = c.outlineSubtle)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Last 14 days", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                Text(
                    "$consistencyPct% consistency",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                    color = c.primaryText
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                last14.forEach { key ->
                    val count = logsByDate[key]?.entries?.get(habit.id) ?: 0L
                    val cellColor = when {
                        count >= habit.targetCount -> c.primary
                        count > 0L -> c.primary.copy(alpha = 0.45f)
                        else -> c.surfaceEmerald
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(cellColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    existing: DailyTask?,
    goals: List<Goal>,
    onDismiss: () -> Unit,
    onSave: (String, TimeBlock, String, TaskPriority, Boolean, String?) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var block by remember { mutableStateOf(TimeBlock.fromRaw(existing?.timeBlock ?: TimeBlock.MORNING.name)) }
    var dueTime by remember { mutableStateOf(existing?.dueTime ?: "09:00 AM") }
    var priority by remember { mutableStateOf(TaskPriority.fromRaw(existing?.priority ?: TaskPriority.MEDIUM.name)) }
    var reminder by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var selectedGoalId by remember { mutableStateOf(existing?.goalId) }
    var goalMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Daily Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Task title") },
                    placeholder = { Text("e.g., Solve 20 Polity MCQs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { if (it.length <= 20) dueTime = it },
                    label = { Text("Due time") },
                    placeholder = { Text("10:30 AM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Time Block", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimeBlock.entries.forEach { tb ->
                        FilterChip(
                            selected = block == tb,
                            onClick = { block = tb },
                            label = { Text(tb.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TaskPriority.entries.forEach { pr ->
                        FilterChip(
                            selected = priority == pr,
                            onClick = { priority = pr },
                            label = { Text(pr.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (goals.isNotEmpty()) {
                    Box {
                        val linkedTitle = goals.firstOrNull { it.id == selectedGoalId }?.title ?: "None (Optional)"
                        OutlinedButton(
                            onClick = { goalMenuOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Link Goal: $linkedTitle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = goalMenuOpen, onDismissRequest = { goalMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("No linked goal") },
                                onClick = { selectedGoalId = null; goalMenuOpen = false }
                            )
                            goals.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text(g.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = { selectedGoalId = g.id; goalMenuOpen = false }
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reminder alert", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onSave(title, block, dueTime, priority, reminder, selectedGoalId)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_task_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun HabitEditorDialog(
    existing: Habit?,
    onDismiss: () -> Unit,
    onSave: (String, HabitType, Long, String, HabitSchedule, List<Long>, String) -> Unit
) {
    val c = VerdantTheme.colors
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(HabitType.fromRaw(existing?.habitType ?: HabitType.BINARY.name)) }
    var targetStr by remember { mutableStateOf((existing?.targetCount ?: 8L).toString()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "glasses") }
    var schedule by remember { mutableStateOf(HabitSchedule.fromRaw(existing?.scheduleType ?: HabitSchedule.DAILY.name)) }
    var selectedDays by remember { mutableStateOf(existing?.scheduledDays?.toSet() ?: setOf(1L, 3L, 5L)) }
    var reminder by remember { mutableStateOf(existing?.reminderTime ?: "07:00 AM") }
    val dayNames = listOf("M", "T", "W", "T", "F", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text(if (existing == null) "New Habit" else "Edit Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Habit name") },
                    placeholder = { Text("e.g., Drink Water or Morning Revision") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("habit_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitType.entries.forEach { ht ->
                        FilterChip(
                            selected = type == ht,
                            onClick = { type = ht },
                            label = { Text(if (ht == HabitType.BINARY) "Binary" else "Quantitative") }
                        )
                    }
                }
                if (type == HabitType.QUANTITATIVE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetStr,
                            onValueChange = { targetStr = it.filter(Char::isDigit).take(3) },
                            label = { Text("Target") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { if (it.length <= 30) unit = it },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitSchedule.entries.forEach { hs ->
                        FilterChip(
                            selected = schedule == hs,
                            onClick = { schedule = hs },
                            label = { Text(if (hs == HabitSchedule.DAILY) "Daily" else "Weekdays") }
                        )
                    }
                }
                if (schedule == HabitSchedule.WEEKDAYS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayNames.forEachIndexed { idx, letter ->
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
                OutlinedTextField(
                    value = reminder,
                    onValueChange = { if (it.length <= 20) reminder = it },
                    label = { Text("Reminder time") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = if (type == HabitType.BINARY) 1L else (targetStr.toLongOrNull() ?: 1L).coerceIn(1L, 500L)
                    if (title.isNotBlank()) {
                        onSave(title, type, target, unit, schedule, selectedDays.sorted(), reminder)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                modifier = Modifier.testTag("save_habit_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
