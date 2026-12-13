package com.example.widget

import com.example.data.DateUtils
import com.example.data.LevelProgression
import com.example.data.TreeSpecies
import com.example.data.TreeStage

enum class WidgetSizeClass(val label: String) {
    SMALL("Small (2×2)"),
    MEDIUM("Medium (4×2)"),
    LARGE("Large (4×4)")
}

/**
 * Complete catalog of all 25 optional Verdant Home Screen Widget concepts.
 * Every concept binds to real cached user data or displays a clean, truthful empty/signed-out state.
 */
enum class WidgetConcept(
    val displayName: String,
    val category: String,
    val recommendedSize: WidgetSizeClass,
    val deepLinkRoute: String,
    val quickActionId: String? = null
) {
    TODAY_PROGRESS("Today's Progress", "Daily", WidgetSizeClass.MEDIUM, "TAB_TODAY"),
    DAILY_TASKS("Daily Tasks", "Tasks", WidgetSizeClass.LARGE, "TAB_TODAY", "COMPLETE_NEXT_TASK"),
    HABIT_TRACKER("Habit Tracker", "Habits", WidgetSizeClass.MEDIUM, "TAB_TODAY_HABITS", "CHECKIN_NEXT_HABIT"),
    FOCUS_TIMER("Focus Timer", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY", "OPEN_START_FOCUS"),
    FOCUS_SUMMARY("Focus Session Summary", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY"),
    DAILY_STREAK("Daily Streak", "Motivation", WidgetSizeClass.SMALL, "TAB_TODAY"),
    REWARD_365("365-Day Reward Progress", "Rewards", WidgetSizeClass.MEDIUM, "OVERLAY_ACTIVE_DAY_365"),
    XP_LEVEL("XP & Level", "Progress", WidgetSizeClass.SMALL, "OVERLAY_HUB"),
    COINS_BALANCE("Coins Balance", "Garden", WidgetSizeClass.SMALL, "TAB_GARDEN"),
    DAILY_GOAL("Daily Goal", "Goals", WidgetSizeClass.MEDIUM, "OVERLAY_GOALS"),
    WEEKLY_PROGRESS("Weekly Progress", "Analytics", WidgetSizeClass.MEDIUM, "TAB_ANALYTICS"),
    MONTHLY_PROGRESS("Monthly Progress", "Analytics", WidgetSizeClass.MEDIUM, "OVERLAY_PERSONAL_GROWTH"),
    CALENDAR_AGENDA("Calendar Agenda", "Schedule", WidgetSizeClass.LARGE, "TAB_CALENDAR"),
    NEXT_TASK("Next Task", "Tasks", WidgetSizeClass.MEDIUM, "TAB_TODAY", "COMPLETE_NEXT_TASK"),
    DAILY_QUOTE("Daily Quote", "Motivation", WidgetSizeClass.MEDIUM, "TAB_TODAY"),
    VIRTUAL_GARDEN("Virtual Garden", "Garden", WidgetSizeClass.MEDIUM, "TAB_GARDEN"),
    GARDEN_SUMMARY("Garden Growth Summary", "Garden", WidgetSizeClass.LARGE, "TAB_GARDEN"),
    DAILY_ACTIVITY("Daily Activity", "Daily", WidgetSizeClass.MEDIUM, "OVERLAY_PERSONAL_GROWTH"),
    PRODUCTIVITY_SCORE("Productivity Score", "Analytics", WidgetSizeClass.SMALL, "OVERLAY_PERSONAL_GROWTH"),
    COMPLETION_RING("Daily Completion Ring", "Daily", WidgetSizeClass.SMALL, "TAB_TODAY"),
    UPCOMING_REMINDER("Upcoming Reminder", "Schedule", WidgetSizeClass.MEDIUM, "TAB_CALENDAR"),
    ROUTINE_PROGRESS("Routine Progress", "Daily", WidgetSizeClass.MEDIUM, "OVERLAY_ROUTINES"),
    JOURNAL_SHORTCUT("Journal Shortcut", "Reflection", WidgetSizeClass.SMALL, "OVERLAY_JOURNAL"),
    QUICK_ADD_TASK("Quick Add Task", "Actions", WidgetSizeClass.SMALL, "QUICK_ADD_TASK", "OPEN_QUICK_ADD"),
    QUICK_HABIT_CHECKIN("Quick Habit Check-in", "Actions", WidgetSizeClass.SMALL, "TAB_TODAY_HABITS", "CHECKIN_NEXT_HABIT"),
    STUDY_TIMER("Study Timer", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY", "OPEN_START_FOCUS"),
    STUDY_TODAY("Study Today", "Study", WidgetSizeClass.SMALL, "TAB_STUDY"),
    STUDY_SUBJECT_PROGRESS("Study Subject Progress", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY"),
    UPCOMING_STUDY_SESSION("Upcoming Study Session", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY"),
    STUDY_GOAL_PROGRESS("Study Goal Progress", "Study", WidgetSizeClass.MEDIUM, "TAB_STUDY");

    companion object {
        fun fromRaw(raw: String?): WidgetConcept =
            entries.firstOrNull { it.name == raw } ?: TODAY_PROGRESS
    }
}

/**
 * 10 visual design variants aligned with Verdant's Botanical Light design system.
 */
enum class WidgetVisualStyle(
    val displayName: String,
    val subtitle: String,
    val accentHex: Int
) {
    BOTANICAL_LIGHT("Botanical Light", "Crisp white card & emerald accent", 0xFF10B981.toInt()),
    MINIMAL("Minimal", "Ultra-clean mist canvas & slate type", 0xFF111827.toInt()),
    EMERALD_FOCUS("Emerald Focus", "Soft emerald canopy tint", 0xFF059669.toInt()),
    PREMIUM_DASHBOARD("Premium Dashboard", "Structured metric cards & badges", 0xFF10B981.toInt()),
    COMPACT("Compact", "High-density glanceable stats", 0xFF3B82F6.toInt()),
    GLASS_INSPIRED("Glass-Inspired", "Frosted botanical translucent card", 0xFF10B981.toInt()),
    RING_PROGRESS("Ring Progress", "Progress-forward emerald highlight", 0xFF10B981.toInt()),
    CALENDAR_CARD("Calendar Card", "Sky-blue schedule header style", 0xFF3B82F6.toInt()),
    GARDEN_ILLUSTRATION("Garden Illustration", "Warm botanical meadow palette", 0xFF059669.toInt()),
    CLEAN_TYPOGRAPHY("Clean Typography", "Editorial bold numeric focus", 0xFFF59E0B.toInt());

    companion object {
        fun fromRaw(raw: String?): WidgetVisualStyle =
            entries.firstOrNull { it.name == raw } ?: BOTANICAL_LIGHT
    }
}

/**
 * Lightweight local cached snapshot of the signed-in (or Local-Only) user's state.
 * Cleared on sign-out so widgets NEVER leak another user's private data.
 */
data class WidgetSnapshot(
    val isAuthenticated: Boolean = false,
    val isLocalOnlyMode: Boolean = false,
    val isOffline: Boolean = false,
    val todayDateKey: String = DateUtils.todayDateKey(),
    val displayName: String = "",
    val completedTasksToday: Int = 0,
    val totalTasksToday: Int = 0,
    val nextTaskId: String = "",
    val nextTaskTitle: String = "",
    val nextTaskDueTime: String = "",
    val completedHabitsToday: Int = 0,
    val scheduledHabitsToday: Int = 0,
    val nextHabitId: String = "",
    val nextHabitTitle: String = "",
    val focusMinutesToday: Int = 0,
    val focusGoalMinutes: Int = 120,
    val focusSessionsToday: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val activeDayCount: Int = 0,
    val claimedActiveDaysCount: Int = 0,
    val sunlightXp: Long = 0L,
    val gardenCoins: Long = 0L,
    val waterDrops: Long = 0L,
    val activeGoalsCount: Int = 0,
    val topGoalTitle: String = "",
    val topGoalProgressPct: Int = 0,
    val weeklyProgressPct: Int = 0,
    val monthlyProgressPct: Int = 0,
    val productivityScore: Int = 0,
    val nextEventTitle: String = "",
    val nextEventTime: String = "",
    val completedRoutinesToday: Int = 0,
    val totalRoutinesToday: Int = 0,
    val activeTreeSpecies: String = TreeSpecies.MANGO.name,
    val activeTreeXp: Long = 0L,
    val unlockedPlotsCount: Int = 1,
    val journalLoggedToday: Boolean = false,
    val updatedEpochMs: Long = 0L
) {
    val hasActiveSession: Boolean get() = isAuthenticated || isLocalOnlyMode

    val dailyProgressPct: Int
        get() {
            val studyDone = if (focusMinutesToday >= focusGoalMinutes.coerceAtLeast(15)) 1 else 0
            val total = (totalTasksToday + scheduledHabitsToday + 1).coerceAtLeast(1)
            val done = completedTasksToday + completedHabitsToday + studyDone
            return ((done * 100) / total).coerceIn(0, 100)
        }
}

data class RenderedWidgetContent(
    val badgeLabel: String,
    val title: String,
    val headlineValue: String,
    val subtitle: String,
    val detailLine1: String,
    val detailLine2: String,
    val progressPercent: Int,
    val actionButtonLabel: String?,
    val statusFooter: String
)

/**
 * Pure, deterministic content builder for all 25 widget concepts × 10 design styles.
 * Enforces strict privacy (no private data when signed out) and truthful empty states.
 */
object WidgetContentRenderer {

    private val botanicalQuotes = listOf(
        "Small daily roots build unshakeable forests.",
        "Consistency beats intensity every single week.",
        "Show up today — even 15 focused minutes counts.",
        "Growth is quiet before it blooms.",
        "One completed task creates momentum for the next.",
        "Tend your habits gently; missed days never erase progress.",
        "Deep focus is the sunlight of personal mastery."
    )

    fun quoteForDate(dateKey: String): String {
        val hash = dateKey.hashCode().let { if (it < 0) -it else it }
        return botanicalQuotes[hash % botanicalQuotes.size]
    }

    fun render(
        concept: WidgetConcept,
        style: WidgetVisualStyle,
        snapshot: WidgetSnapshot
    ): RenderedWidgetContent {
        val footer = when {
            !snapshot.hasActiveSession -> "Sign in to Verdant to sync"
            snapshot.isLocalOnlyMode -> "Local-Only • ${snapshot.todayDateKey}"
            snapshot.isOffline -> "Offline cached • ${snapshot.todayDateKey}"
            else -> "Verdant • ${DateUtils.formatShortDateHeader(snapshot.todayDateKey)}"
        }

        if (!snapshot.hasActiveSession) {
            return RenderedWidgetContent(
                badgeLabel = style.displayName.uppercase(),
                title = concept.displayName,
                headlineValue = "Sign In",
                subtitle = "Open Verdant to connect your personal growth data.",
                detailLine1 = "Private data stays hidden while signed out.",
                detailLine2 = "Tap to open Verdant",
                progressPercent = 0,
                actionButtonLabel = "Open App",
                statusFooter = footer
            )
        }

        val levelInfo = LevelProgression.fromXp(snapshot.sunlightXp)
        val treeStage = TreeStage.fromXp(snapshot.activeTreeXp)
        val speciesName = TreeSpecies.fromRaw(snapshot.activeTreeSpecies).displayName

        return when (concept) {
            WidgetConcept.TODAY_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "TODAY • ${style.displayName.uppercase()}",
                title = "Today's Progress",
                headlineValue = "${snapshot.dailyProgressPct}%",
                subtitle = "${snapshot.completedTasksToday}/${snapshot.totalTasksToday} tasks • ${snapshot.completedHabitsToday}/${snapshot.scheduledHabitsToday} habits",
                detailLine1 = "Focus: ${DateUtils.formatDurationHoursMinutes(snapshot.focusMinutesToday)} / ${DateUtils.formatDurationHoursMinutes(snapshot.focusGoalMinutes)}",
                detailLine2 = "Streak: ${snapshot.currentStreak}d • Day ${snapshot.activeDayCount}/365",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = "Open Today",
                statusFooter = footer
            )
            WidgetConcept.DAILY_TASKS -> RenderedWidgetContent(
                badgeLabel = "TASKS",
                title = "Daily Tasks",
                headlineValue = "${snapshot.completedTasksToday}/${snapshot.totalTasksToday}",
                subtitle = if (snapshot.nextTaskTitle.isNotBlank()) "Next: ${snapshot.nextTaskTitle}" else if (snapshot.totalTasksToday == 0) "No tasks planned today" else "All tasks completed!",
                detailLine1 = if (snapshot.nextTaskDueTime.isNotBlank()) "Due: ${snapshot.nextTaskDueTime}" else "Tap + to plan your day",
                detailLine2 = "${snapshot.dailyProgressPct}% daily completion",
                progressPercent = if (snapshot.totalTasksToday > 0) (snapshot.completedTasksToday * 100 / snapshot.totalTasksToday) else 0,
                actionButtonLabel = if (snapshot.nextTaskId.isNotBlank()) "Complete Next" else "Add Task",
                statusFooter = footer
            )
            WidgetConcept.HABIT_TRACKER -> RenderedWidgetContent(
                badgeLabel = "HABITS",
                title = "Habit Tracker",
                headlineValue = "${snapshot.completedHabitsToday}/${snapshot.scheduledHabitsToday}",
                subtitle = if (snapshot.nextHabitTitle.isNotBlank()) "Up next: ${snapshot.nextHabitTitle}" else if (snapshot.scheduledHabitsToday == 0) "No habits scheduled today" else "All scheduled habits logged!",
                detailLine1 = "Active Streak: ${snapshot.currentStreak} days",
                detailLine2 = "Best Streak: ${snapshot.longestStreak} days",
                progressPercent = if (snapshot.scheduledHabitsToday > 0) (snapshot.completedHabitsToday * 100 / snapshot.scheduledHabitsToday) else 0,
                actionButtonLabel = if (snapshot.nextHabitId.isNotBlank()) "Check In" else "Open Habits",
                statusFooter = footer
            )
            WidgetConcept.FOCUS_TIMER -> RenderedWidgetContent(
                badgeLabel = "FOCUS",
                title = "Focus Timer",
                headlineValue = DateUtils.formatDurationHoursMinutes(snapshot.focusMinutesToday),
                subtitle = "Goal: ${DateUtils.formatDurationHoursMinutes(snapshot.focusGoalMinutes)} today",
                detailLine1 = "${snapshot.focusSessionsToday} sessions completed today",
                detailLine2 = "Tap to start a Pomodoro or Deep Focus block",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "Start Focus",
                statusFooter = footer
            )
            WidgetConcept.FOCUS_SUMMARY -> RenderedWidgetContent(
                badgeLabel = "STUDY SUMMARY",
                title = "Focus Summary",
                headlineValue = "${snapshot.focusSessionsToday} Blocks",
                subtitle = "${DateUtils.formatDurationHoursMinutes(snapshot.focusMinutesToday)} logged today",
                detailLine1 = "Target: ${DateUtils.formatDurationHoursMinutes(snapshot.focusGoalMinutes)}",
                detailLine2 = "Earned XP grows your active garden tree",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "View Study",
                statusFooter = footer
            )
            WidgetConcept.DAILY_STREAK -> RenderedWidgetContent(
                badgeLabel = "STREAK",
                title = "Daily Streak",
                headlineValue = "${snapshot.currentStreak}d",
                subtitle = "Best: ${snapshot.longestStreak} days",
                detailLine1 = "Active Day ${snapshot.activeDayCount}/365",
                detailLine2 = "Complete 1 activity today",
                progressPercent = ((snapshot.currentStreak.coerceAtMost(30) * 100) / 30),
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.REWARD_365 -> RenderedWidgetContent(
                badgeLabel = "365 JOURNEY",
                title = "365 Active Days",
                headlineValue = "Day ${snapshot.activeDayCount}/365",
                subtitle = "${snapshot.claimedActiveDaysCount} milestone rewards claimed",
                detailLine1 = "Missed days never reset your progress",
                detailLine2 = "${((snapshot.activeDayCount * 100) / 365).coerceIn(0, 100)}% of 1-year milestone",
                progressPercent = ((snapshot.activeDayCount * 100) / 365).coerceIn(0, 100),
                actionButtonLabel = "Open Rewards",
                statusFooter = footer
            )
            WidgetConcept.XP_LEVEL -> RenderedWidgetContent(
                badgeLabel = "LEVEL",
                title = levelInfo.rankTitle,
                headlineValue = "Lv.${levelInfo.level}",
                subtitle = "${snapshot.sunlightXp} Sunlight XP",
                detailLine1 = "${levelInfo.xpIntoLevel}/${levelInfo.xpForNextLevel} XP to Lv.${levelInfo.level + 1}",
                detailLine2 = "Tap to open Growth Hub",
                progressPercent = (levelInfo.progressFraction * 100f).toInt().coerceIn(0, 100),
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.COINS_BALANCE -> RenderedWidgetContent(
                badgeLabel = "WALLET",
                title = "Garden Coins",
                headlineValue = "${snapshot.gardenCoins}",
                subtitle = "${snapshot.waterDrops} Water Drops ready",
                detailLine1 = "${snapshot.unlockedPlotsCount}/9 Garden Plots unlocked",
                detailLine2 = "Tap to open Garden Shop",
                progressPercent = ((snapshot.unlockedPlotsCount * 100) / 9).coerceIn(0, 100),
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.DAILY_GOAL -> RenderedWidgetContent(
                badgeLabel = "GOALS",
                title = "Daily Goal",
                headlineValue = if (snapshot.topGoalTitle.isNotBlank()) "${snapshot.topGoalProgressPct}%" else "${snapshot.activeGoalsCount}",
                subtitle = if (snapshot.topGoalTitle.isNotBlank()) snapshot.topGoalTitle else "Set a goal in Verdant to track milestones",
                detailLine1 = "${snapshot.activeGoalsCount} active goals",
                detailLine2 = "Tap to manage milestones",
                progressPercent = snapshot.topGoalProgressPct.coerceIn(0, 100),
                actionButtonLabel = "Open Goals",
                statusFooter = footer
            )
            WidgetConcept.WEEKLY_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "7-DAY GROWTH",
                title = "Weekly Progress",
                headlineValue = "${snapshot.weeklyProgressPct}%",
                subtitle = "7-day activity indicator",
                detailLine1 = "Tasks: ${snapshot.completedTasksToday}/${snapshot.totalTasksToday} • Focus: ${snapshot.focusMinutesToday}m",
                detailLine2 = "App-generated indicator from real logs",
                progressPercent = snapshot.weeklyProgressPct.coerceIn(0, 100),
                actionButtonLabel = "Analytics",
                statusFooter = footer
            )
            WidgetConcept.MONTHLY_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "30-DAY GROWTH",
                title = "Monthly Progress",
                headlineValue = "${snapshot.monthlyProgressPct}%",
                subtitle = "30-day consistency trend",
                detailLine1 = "Active Day ${snapshot.activeDayCount}/365 • Lv.${levelInfo.level}",
                detailLine2 = "Calculated from recorded activities",
                progressPercent = snapshot.monthlyProgressPct.coerceIn(0, 100),
                actionButtonLabel = "Growth Report",
                statusFooter = footer
            )
            WidgetConcept.CALENDAR_AGENDA -> RenderedWidgetContent(
                badgeLabel = "AGENDA",
                title = "Calendar Agenda",
                headlineValue = if (snapshot.nextEventTime.isNotBlank()) snapshot.nextEventTime else "Clear",
                subtitle = if (snapshot.nextEventTitle.isNotBlank()) snapshot.nextEventTitle else "No upcoming events today",
                detailLine1 = "Planned tasks today: ${snapshot.completedTasksToday}/${snapshot.totalTasksToday}",
                detailLine2 = "Routines: ${snapshot.completedRoutinesToday}/${snapshot.totalRoutinesToday}",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = "Open Calendar",
                statusFooter = footer
            )
            WidgetConcept.NEXT_TASK -> RenderedWidgetContent(
                badgeLabel = "UP NEXT",
                title = "Next Task",
                headlineValue = if (snapshot.nextTaskTitle.isNotBlank()) snapshot.nextTaskTitle.take(24) else "All Clear",
                subtitle = if (snapshot.nextTaskDueTime.isNotBlank()) "Scheduled at ${snapshot.nextTaskDueTime}" else "No pending tasks remaining today",
                detailLine1 = "${snapshot.completedTasksToday}/${snapshot.totalTasksToday} tasks done",
                detailLine2 = "Tap action to complete or add task",
                progressPercent = if (snapshot.totalTasksToday > 0) (snapshot.completedTasksToday * 100 / snapshot.totalTasksToday) else 100,
                actionButtonLabel = if (snapshot.nextTaskId.isNotBlank()) "Mark Done" else "Add Task",
                statusFooter = footer
            )
            WidgetConcept.DAILY_QUOTE -> RenderedWidgetContent(
                badgeLabel = "DAILY MINDSET",
                title = "Botanical Note",
                headlineValue = "Day ${snapshot.activeDayCount.coerceAtLeast(1)}",
                subtitle = quoteForDate(snapshot.todayDateKey),
                detailLine1 = "${snapshot.dailyProgressPct}% of today's plan complete",
                detailLine2 = "Grow yourself, every day.",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.VIRTUAL_GARDEN -> RenderedWidgetContent(
                badgeLabel = "GARDEN",
                title = speciesName,
                headlineValue = treeStage.label.substringAfter("(").substringBefore(")"),
                subtitle = "${snapshot.activeTreeXp} Tree XP • ${snapshot.waterDrops} Drops",
                detailLine1 = "${snapshot.unlockedPlotsCount}/9 plots unlocked",
                detailLine2 = "Tap to water or harvest your garden",
                progressPercent = ((snapshot.activeTreeXp.coerceAtMost(850L) * 100L) / 850L).toInt(),
                actionButtonLabel = "Open Garden",
                statusFooter = footer
            )
            WidgetConcept.GARDEN_SUMMARY -> RenderedWidgetContent(
                badgeLabel = "ESTATE SUMMARY",
                title = "Garden Growth",
                headlineValue = "${snapshot.unlockedPlotsCount}/9 Plots",
                subtitle = "$speciesName • ${treeStage.label}",
                detailLine1 = "Coins: ${snapshot.gardenCoins} • Water Drops: ${snapshot.waterDrops}",
                detailLine2 = "Total Sunlight XP: ${snapshot.sunlightXp}",
                progressPercent = ((snapshot.unlockedPlotsCount * 100) / 9).coerceIn(0, 100),
                actionButtonLabel = "Visit Garden",
                statusFooter = footer
            )
            WidgetConcept.DAILY_ACTIVITY -> RenderedWidgetContent(
                badgeLabel = "ACTIVITY",
                title = "Daily Activity",
                headlineValue = "${snapshot.completedTasksToday + snapshot.completedHabitsToday + snapshot.focusSessionsToday}",
                subtitle = "Completed activities today",
                detailLine1 = "${snapshot.completedTasksToday} tasks • ${snapshot.completedHabitsToday} habits • ${snapshot.focusSessionsToday} focus",
                detailLine2 = "Active Day ${snapshot.activeDayCount}/365",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = "Details",
                statusFooter = footer
            )
            WidgetConcept.PRODUCTIVITY_SCORE -> RenderedWidgetContent(
                badgeLabel = "SCORE",
                title = "Growth Score",
                headlineValue = "${snapshot.productivityScore}",
                subtitle = "App activity indicator (0–100)",
                detailLine1 = "7-day consistency: ${snapshot.weeklyProgressPct}%",
                detailLine2 = "Based on real logged data",
                progressPercent = snapshot.productivityScore.coerceIn(0, 100),
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.COMPLETION_RING -> RenderedWidgetContent(
                badgeLabel = "RING",
                title = "Daily Ring",
                headlineValue = "${snapshot.dailyProgressPct}%",
                subtitle = "${snapshot.completedTasksToday + snapshot.completedHabitsToday} completed today",
                detailLine1 = "Focus: ${snapshot.focusMinutesToday}m",
                detailLine2 = "Tap to view Today",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.UPCOMING_REMINDER -> RenderedWidgetContent(
                badgeLabel = "REMINDER",
                title = "Upcoming",
                headlineValue = if (snapshot.nextEventTime.isNotBlank()) snapshot.nextEventTime else if (snapshot.nextTaskDueTime.isNotBlank()) snapshot.nextTaskDueTime else "None",
                subtitle = snapshot.nextEventTitle.ifBlank { snapshot.nextTaskTitle.ifBlank { "No scheduled reminders right now" } },
                detailLine1 = "Asia/Kolkata schedule",
                detailLine2 = "Tap to open Calendar",
                progressPercent = snapshot.dailyProgressPct,
                actionButtonLabel = "Schedule",
                statusFooter = footer
            )
            WidgetConcept.ROUTINE_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "ROUTINES",
                title = "Routine Flow",
                headlineValue = "${snapshot.completedRoutinesToday}/${snapshot.totalRoutinesToday}",
                subtitle = if (snapshot.totalRoutinesToday == 0) "Build your first routine in Verdant" else "Scheduled routines completed today",
                detailLine1 = "Daily progress: ${snapshot.dailyProgressPct}%",
                detailLine2 = "Tap to check off steps",
                progressPercent = if (snapshot.totalRoutinesToday > 0) (snapshot.completedRoutinesToday * 100 / snapshot.totalRoutinesToday) else 0,
                actionButtonLabel = "Routines",
                statusFooter = footer
            )
            WidgetConcept.JOURNAL_SHORTCUT -> RenderedWidgetContent(
                badgeLabel = "JOURNAL",
                title = "Daily Reflection",
                headlineValue = if (snapshot.journalLoggedToday) "Logged" else "Write",
                subtitle = if (snapshot.journalLoggedToday) "Today's private entry saved" else "Take 2 mins to reflect",
                detailLine1 = "100% private to your account",
                detailLine2 = "Tap to open Journal",
                progressPercent = if (snapshot.journalLoggedToday) 100 else 0,
                actionButtonLabel = "Reflect",
                statusFooter = footer
            )
            WidgetConcept.QUICK_ADD_TASK -> RenderedWidgetContent(
                badgeLabel = "QUICK ADD",
                title = "New Task",
                headlineValue = "+ Task",
                subtitle = "${snapshot.completedTasksToday}/${snapshot.totalTasksToday} done today",
                detailLine1 = "Tap to open Today & add task",
                detailLine2 = "+10 XP on completion",
                progressPercent = if (snapshot.totalTasksToday > 0) (snapshot.completedTasksToday * 100 / snapshot.totalTasksToday) else 0,
                actionButtonLabel = "+ Add",
                statusFooter = footer
            )
            WidgetConcept.QUICK_HABIT_CHECKIN -> RenderedWidgetContent(
                badgeLabel = "QUICK HABIT",
                title = if (snapshot.nextHabitTitle.isNotBlank()) snapshot.nextHabitTitle.take(20) else "Habits",
                headlineValue = "${snapshot.completedHabitsToday}/${snapshot.scheduledHabitsToday}",
                subtitle = if (snapshot.nextHabitId.isNotBlank()) "Tap to check in" else "All habits done today!",
                detailLine1 = "Streak: ${snapshot.currentStreak} days",
                detailLine2 = "+15 XP per habit",
                progressPercent = if (snapshot.scheduledHabitsToday > 0) (snapshot.completedHabitsToday * 100 / snapshot.scheduledHabitsToday) else 100,
                actionButtonLabel = if (snapshot.nextHabitId.isNotBlank()) "Check In" else "Open",
                statusFooter = footer
            )
            WidgetConcept.STUDY_TIMER -> RenderedWidgetContent(
                badgeLabel = "STUDY TIMER",
                title = "Focus Session",
                headlineValue = DateUtils.formatDurationHoursMinutes(snapshot.focusMinutesToday),
                subtitle = "${snapshot.focusSessionsToday} sessions completed today",
                detailLine1 = "Goal: ${DateUtils.formatDurationHoursMinutes(snapshot.focusGoalMinutes)}",
                detailLine2 = "Tap to launch Pomodoro or Stopwatch",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "Start",
                statusFooter = footer
            )
            WidgetConcept.STUDY_TODAY -> RenderedWidgetContent(
                badgeLabel = "STUDY TODAY",
                title = "Today's Study",
                headlineValue = "${snapshot.focusMinutesToday}m",
                subtitle = "${snapshot.focusSessionsToday} blocks • Goal ${snapshot.focusGoalMinutes}m",
                detailLine1 = "Active Day ${snapshot.activeDayCount}/365",
                detailLine2 = "Tap to open Study Workspace",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = null,
                statusFooter = footer
            )
            WidgetConcept.STUDY_SUBJECT_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "SUBJECTS",
                title = "Study Progress",
                headlineValue = DateUtils.formatDurationHoursMinutes(snapshot.focusMinutesToday),
                subtitle = "Personalized subjects & chapters",
                detailLine1 = "${snapshot.focusSessionsToday} sessions today",
                detailLine2 = "Tap to view My Subjects",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "Subjects",
                statusFooter = footer
            )
            WidgetConcept.UPCOMING_STUDY_SESSION -> RenderedWidgetContent(
                badgeLabel = "STUDY PLAN",
                title = "Upcoming Study",
                headlineValue = if (snapshot.nextEventTime.isNotBlank()) snapshot.nextEventTime else "Ready",
                subtitle = snapshot.nextEventTitle.ifBlank { "Schedule a study block in Verdant" },
                detailLine1 = "Logged today: ${snapshot.focusMinutesToday}m",
                detailLine2 = "Tap to open Study Workspace",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "Open Study",
                statusFooter = footer
            )
            WidgetConcept.STUDY_GOAL_PROGRESS -> RenderedWidgetContent(
                badgeLabel = "STUDY GOAL",
                title = "Daily Study Target",
                headlineValue = "${((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100)}%",
                subtitle = "${snapshot.focusMinutesToday}m / ${snapshot.focusGoalMinutes}m today",
                detailLine1 = "${snapshot.activeGoalsCount} active learning goals",
                detailLine2 = "Tap to track study goals",
                progressPercent = ((snapshot.focusMinutesToday * 100) / snapshot.focusGoalMinutes.coerceAtLeast(15)).coerceIn(0, 100),
                actionButtonLabel = "Goals",
                statusFooter = footer
            )
        }
    }
}
