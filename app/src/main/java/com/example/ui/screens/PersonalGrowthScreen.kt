package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme

@Composable
fun PersonalGrowthScreen(
    profile: UserProfile?,
    tasks: List<DailyTask>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    routines: List<Routine>,
    studySessions: List<StudySession>,
    goals: List<Goal>,
    skills: List<Skill>,
    onOpenExport: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VerdantTheme.colors
    val s = VerdantTheme.strings

    val timeframes = remember {
        listOf(
            ReportTimeframe.TODAY,
            ReportTimeframe.D7,
            ReportTimeframe.D30,
            ReportTimeframe.D90,
            ReportTimeframe.ALL
        )
    }
    var selectedTimeframe by remember { mutableStateOf(ReportTimeframe.D7) }

    val scores = remember(selectedTimeframe, profile, tasks, habits, habitLogs, routines, studySessions, goals, skills) {
        GrowthMetricsEngine.compute(
            timeframe = selectedTimeframe,
            profile = profile,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            routines = routines,
            studySessions = studySessions,
            goals = goals,
            skills = skills
        )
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("growth_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = c.onSurface)
                        }
                        Column {
                            Text(s.personalGrowth, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                            Text("8-pillar activity overview", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenExport,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.secondarySoft, contentColor = c.secondaryText)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                }
            }

            // Timeframe selector: Today | 7D | 30D | 90D | All
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timeframes) { tf ->
                        FilterChip(
                            selected = selectedTimeframe == tf,
                            onClick = { selectedTimeframe = tf },
                            label = { Text(tf.label) },
                            modifier = Modifier.testTag("growth_tf_${tf.name.lowercase()}")
                        )
                    }
                }
            }

            // Overall Growth + Daily Discipline Hero Card
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressRing(
                            progress = scores.overallGrowth / 100f,
                            percentageText = "${scores.overallGrowth}",
                            size = 86.dp,
                            strokeWidth = 8.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Overall Growth Score", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text(
                                text = "Daily Discipline: ${scores.dailyDiscipline}/100",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = RedHatMono),
                                color = c.primaryText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                scores.studyDeltaPercent?.let { d ->
                                    DeltaPill("Study", d)
                                }
                                scores.taskDeltaPercent?.let { d ->
                                    DeltaPill("Tasks", d)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // Explicit non-scientific disclaimer
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.surfaceCanvas,
                        border = BorderStroke(1.dp, c.outlineSubtle)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = c.onSurfaceMuted, modifier = Modifier.size(15.dp))
                            Text(
                                text = s.scoreDisclaimer,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceMuted
                            )
                        }
                    }
                }
            }

            // 6 Pillar Breakdown Bars
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Activity Indicator Breakdown", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                    Spacer(Modifier.height(12.dp))
                    val pillars = listOf(
                        Triple("Study Consistency", scores.studyConsistency, "${scores.totalStudyMinutes}m total (${scores.avgDailyStudyMinutes}m/day)"),
                        Triple("Habit Consistency", scores.habitConsistency, "${habits.size} tracked habits"),
                        Triple("Task Completion", scores.taskCompletion, "${scores.tasksCompleted}/${scores.tasksTotal} completed"),
                        Triple("Time Management", scores.timeManagement, "${routines.count { !it.paused }} active routines"),
                        Triple("Skill Development", scores.skillDevelopment, "${scores.skillPracticeMinutes}m skill practice"),
                        Triple("Goal Completion", scores.goalCompletion, "${goals.count { !it.archived }} active goals")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        pillars.forEachIndexed { idx, (label, score, detail) ->
                            val barColor = when (idx % 3) {
                                0 -> c.primary
                                1 -> c.secondary
                                else -> c.tertiary
                            }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(label, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                        Text(detail, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceMuted)
                                    }
                                    Text(
                                        text = "$score%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono),
                                        color = barColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { score / 100f },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = c.surfaceCanvas
                                )
                            }
                        }
                    }
                }
            }

            // Data-Derived Insights (never fabricated)
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Insights, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                        Text("Real Data Insights", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        scores.insights.forEach { insight ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = c.surfaceTint,
                                border = BorderStroke(1.dp, c.outlineSubtle)
                            ) {
                                Text(
                                    text = insight,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.onSurface,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeltaPill(label: String, deltaPct: Int) {
    val c = VerdantTheme.colors
    val positive = deltaPct >= 0
    val bg: Color = if (positive) c.primarySoft else c.errorSoft
    val fg: Color = if (positive) c.primaryText else c.error
    val sign = if (deltaPct > 0) "+" else ""
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = "$label $sign$deltaPct%",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
