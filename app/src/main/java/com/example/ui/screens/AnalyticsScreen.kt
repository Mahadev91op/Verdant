package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.VerdantCard
import com.example.ui.theme.RedHatMono
import com.example.ui.theme.VerdantTheme
import java.util.Locale

@Composable
fun AnalyticsScreen(
    profile: UserProfile?,
    sessions: List<StudySession>,
    onOpenLeaderboard: () -> Unit,
    tasks: List<DailyTask> = emptyList(),
    habits: List<Habit> = emptyList(),
    habitLogs: List<HabitLog> = emptyList(),
    goals: List<Goal> = emptyList(),
    onOpenPersonalGrowth: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenHub: () -> Unit = {}
) {
    val c = VerdantTheme.colors
    var timeframe by remember { mutableStateOf(ReportTimeframe.D7) }
    val todayKey = remember { DateUtils.todayDateKey() }

    val filteredSessions = remember(sessions, timeframe, todayKey) {
        val days = timeframe.days
        if (days == null) {
            sessions
        } else {
            val cutoff = DateUtils.dateKeyOffset(-(days - 1))
            sessions.filter { it.dateKey >= cutoff && it.dateKey <= todayKey }
        }
    }

    val totalMinutes = remember(filteredSessions) { filteredSessions.sumOf { it.durationMinutes }.toInt() }
    val daySpan = remember(filteredSessions, timeframe) {
        timeframe.days ?: filteredSessions.map { it.dateKey }.distinct().size.coerceAtLeast(1)
    }
    val dailyAverageMinutes = remember(totalMinutes, daySpan) {
        (totalMinutes / daySpan.coerceAtLeast(1))
    }
    val dailyGoalMinutes = (profile?.dailyStudyGoalMinutes ?: 180L).toInt().coerceAtLeast(30)

    // Last 7 days bar chart data
    val last7Keys = remember { DateUtils.lastNDaysKeys(7) }
    val dailyMinutesByDay = remember(sessions, last7Keys) {
        last7Keys.map { key ->
            val mins = sessions.filter { it.dateKey == key }.sumOf { it.durationMinutes }.toInt()
            val label = DateUtils.formatShortDateHeader(key).take(3)
            Triple(key, label, mins)
        }
    }

    // Subject breakdown for Donut chart
    val subjectTotals = remember(filteredSessions) {
        filteredSessions.groupBy { it.subject }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes }.toInt() }
            .entries
            .sortedByDescending { it.value }
    }

    // 5-week (35-day) focus consistency heatmap
    val last35Keys = remember { DateUtils.lastNDaysKeys(35) }
    val minsByDate = remember(sessions) {
        sessions.groupBy { it.dateKey }.mapValues { (_, list) -> list.sumOf { it.durationMinutes }.toInt() }
    }

    // Peak Focus Window insight computed from real startHour distribution
    val peakWindowLabel = remember(filteredSessions) {
        if (filteredSessions.isEmpty()) {
            "Log sessions to discover your peak window"
        } else {
            val bestHour = filteredSessions
                .groupBy { it.startHour.toInt().coerceIn(0, 23) }
                .maxByOrNull { (_, list) -> list.sumOf { it.durationMinutes } }
                ?.key ?: 9
            val startStr = DateUtils.formatMinutesToTimeLabel(bestHour * 60)
            val endStr = DateUtils.formatMinutesToTimeLabel(((bestHour + 2) % 24) * 60)
            "$startStr – $endStr"
        }
    }

    val chartPalette = remember(c) {
        listOf(c.secondary, c.primary, c.tertiary, c.outlineStrong, c.error)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Hub/Export/Leaderboard Buttons + 7 Timeframe Pills
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Analytics",
                            style = MaterialTheme.typography.headlineLarge,
                            color = c.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onOpenExport,
                                shape = CircleShape,
                                color = c.secondarySoft,
                                modifier = Modifier.size(38.dp).testTag("analytics_export_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Download, contentDescription = "Export Reports", tint = c.secondaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                onClick = onOpenLeaderboard,
                                shape = CircleShape,
                                color = c.tertiarySoft,
                                modifier = Modifier.size(38.dp).testTag("analytics_leaderboard_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.EmojiEvents, contentDescription = "Leaderboard", tint = c.tertiaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                onClick = onOpenHub,
                                shape = CircleShape,
                                color = c.primarySoft,
                                modifier = Modifier.size(38.dp).testTag("analytics_hub_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.GridView, contentDescription = "Growth Hub", tint = c.primaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ReportTimeframe.entries) { tf ->
                            val selected = timeframe == tf
                            Surface(
                                onClick = { timeframe = tf },
                                shape = CircleShape,
                                color = if (selected) c.primary else c.surfaceElevated,
                                border = if (selected) null else BorderStroke(1.dp, c.outlineSubtle),
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier.testTag("timeframe_${tf.label.lowercase()}")
                            ) {
                                Text(
                                    text = tf.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) c.onPrimary else c.onSurfaceMuted,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Personal Growth Dashboard Quick-Link Card
            item {
                VerdantCard(
                    modifier = Modifier.fillMaxWidth().testTag("open_personal_growth_from_analytics"),
                    onClick = onOpenPersonalGrowth
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(shape = CircleShape, color = c.primarySoft, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.AutoGraph, contentDescription = null, tint = c.primaryText, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column {
                                Text("Personal Growth Dashboard", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                Text("8 activity indicators & period comparisons", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceMuted)
                            }
                        }
                        Text("Open →", style = MaterialTheme.typography.labelMedium, color = c.primaryText)
                    }
                }
            }

            // 2 Side-by-Side KPI Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VerdantCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text("Total Study", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = DateUtils.formatDurationHoursMinutes(totalMinutes),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RedHatMono),
                            color = c.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(shape = CircleShape, color = c.primarySoft) {
                            Text(
                                text = "${filteredSessions.size} sessions",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.primaryText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    VerdantCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text("Daily Average", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = DateUtils.formatDurationHoursMinutes(dailyAverageMinutes),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RedHatMono),
                            color = c.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Target: ${DateUtils.formatDurationHoursMinutes(dailyGoalMinutes)}/day",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    }
                }
            }

            // Daily Study Hours Vertical Bar Chart with Dashed Goal Line
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Study Hours", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text(
                            text = String.format(Locale.US, "Goal: %.1fh", dailyGoalMinutes / 60f),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                            color = c.secondaryText
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    val maxChartMins = maxOf(
                        dailyGoalMinutes,
                        dailyMinutesByDay.maxOfOrNull { it.third } ?: 60,
                        60
                    ).toFloat()

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp)
                    ) {
                        val goalY = size.height * (1f - (dailyGoalMinutes / maxChartMins).coerceIn(0.1f, 0.95f))
                        drawLine(
                            color = c.secondary.copy(alpha = 0.55f),
                            start = Offset(0f, goalY),
                            end = Offset(size.width, goalY),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                        val slotW = size.width / 7f
                        val barW = (slotW * 0.44f).coerceAtMost(28.dp.toPx())
                        dailyMinutesByDay.forEachIndexed { idx, (key, _, mins) ->
                            val ratio = (mins / maxChartMins).coerceIn(0f, 1f)
                            val barH = (size.height * ratio).coerceAtLeast(if (mins > 0) 8f else 4f)
                            val left = idx * slotW + (slotW - barW) / 2f
                            val top = size.height - barH
                            val barColor = when {
                                key == todayKey -> c.primary
                                mins == 0 -> c.outlineSubtle
                                mins >= dailyGoalMinutes -> c.secondary
                                else -> c.secondary.copy(alpha = 0.72f)
                            }
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        dailyMinutesByDay.forEach { (key, label, _) ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (key == todayKey) c.primaryText else c.onSurfaceMuted
                                )
                            }
                        }
                    }
                }
            }

            // Time by Subject Donut Chart + Legend
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Time by Subject", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Spacer(Modifier.height(14.dp))
                    if (subjectTotals.isEmpty()) {
                        Text(
                            text = "No study sessions recorded in this timeframe yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceMuted
                        )
                    } else {
                        val totalHoursLabel = String.format(Locale.US, "%.1fh", totalMinutes / 60f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 15.dp.toPx()
                                    val inset = strokePx / 2f
                                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                    var startAngle = -90f
                                    subjectTotals.take(5).forEachIndexed { idx, entry ->
                                        val sweep = (entry.value.toFloat() / totalMinutes.coerceAtLeast(1).toFloat()) * 360f
                                        drawArc(
                                            color = chartPalette[idx % chartPalette.size],
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokePx)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Text(
                                    text = totalHoursLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = RedHatMono),
                                    color = c.onSurface
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                subjectTotals.take(5).forEachIndexed { idx, entry ->
                                    val pct = ((entry.value * 100) / totalMinutes.coerceAtLeast(1))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(chartPalette[idx % chartPalette.size])
                                            )
                                            Text(entry.key, style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                                        }
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RedHatMono),
                                            color = c.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Focus Consistency 5-Week Heatmap
            item {
                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Focus Consistency", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text("5 weeks", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        last35Keys.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                weekRow.forEach { key ->
                                    val mins = minsByDate[key] ?: 0
                                    val cellColor = when {
                                        mins >= 90 -> c.primary
                                        mins >= 30 -> c.primary.copy(alpha = 0.55f)
                                        mins > 0 -> c.primarySoft
                                        else -> c.surfaceCanvas
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(20.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(cellColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Soft Amber Peak Focus Window Insight Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.tertiarySoft,
                    border = BorderStroke(1.dp, c.tertiary.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WbSunny,
                                contentDescription = "Peak Focus Window",
                                tint = c.tertiaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text("Peak Focus Window", style = MaterialTheme.typography.labelSmall, color = c.tertiaryText)
                            Text(
                                text = peakWindowLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = RedHatMono),
                                color = c.onTertiary
                            )
                        }
                    }
                }
            }

            // Focus & Habit Analytics 2.0 Card
            item {
                val completedSessions = filteredSessions.filter { it.status != "CANCELLED" && it.status != "INTERRUPTED" }
                val interruptedSessions = filteredSessions.count { it.status == "CANCELLED" || it.status == "INTERRUPTED" }
                val avgSessionMins = if (completedSessions.isEmpty()) 0 else (completedSessions.sumOf { it.durationMinutes } / completedSessions.size).toInt()
                val activeHabits = habits.filter { !it.archived }
                val todayHabitLog = habitLogs.firstOrNull { it.dateKey == todayKey }
                val habitsDoneToday = activeHabits.count { h -> (todayHabitLog?.entries?.get(h.id) ?: 0L) >= h.targetCount }
                val habitRatePct = if (activeHabits.isEmpty()) 0 else (habitsDoneToday * 100) / activeHabits.size

                VerdantCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Focus & Habit Analytics", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = c.secondarySoft, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Focus Sessions", style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
                                Text("${completedSessions.size} done", style = MaterialTheme.typography.titleMedium.copy(fontFamily = RedHatMono), color = c.secondaryText)
                                Text("Avg ${avgSessionMins}m • $interruptedSessions interrupted", style = MaterialTheme.typography.labelSmall, color = c.secondaryText.copy(alpha = 0.85f))
                            }
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = c.primarySoft, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Habit Rate Today", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                                Text("$habitRatePct%", style = MaterialTheme.typography.titleMedium.copy(fontFamily = RedHatMono), color = c.primaryText)
                                Text("$habitsDoneToday/${activeHabits.size} completed", style = MaterialTheme.typography.labelSmall, color = c.primaryText.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            }

            // Habit & Goal Summary Card
            if (habits.isNotEmpty() || goals.isNotEmpty()) {
                item {
                    val activeGoals = goals.filter { !it.archived }
                    val avgGoalPct = if (activeGoals.isEmpty()) 0 else {
                        activeGoals.map { g -> g.progressPercent(tasks.filter { it.goalId == g.id }) }.average().toInt()
                    }
                    val habitLogsCount = habitLogs.count { it.entries.isNotEmpty() }
                    VerdantCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Habits & Goals Overview", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = c.primarySoft, modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Active Habits", style = MaterialTheme.typography.labelSmall, color = c.primaryText)
                                    Text("${habits.size}", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RedHatMono), color = c.primaryText)
                                    Text("$habitLogsCount logged days", style = MaterialTheme.typography.labelSmall, color = c.primaryText.copy(alpha = 0.8f))
                                }
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = c.secondarySoft, modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Goal Progress", style = MaterialTheme.typography.labelSmall, color = c.secondaryText)
                                    Text("$avgGoalPct%", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RedHatMono), color = c.secondaryText)
                                    Text("${activeGoals.size} active goals", style = MaterialTheme.typography.labelSmall, color = c.secondaryText.copy(alpha = 0.8f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
