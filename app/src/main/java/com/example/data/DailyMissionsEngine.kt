package com.example.data

data class DailyMission(
    val id: String,
    val title: String,
    val subtitle: String,
    val xpReward: Int,
    val coinsReward: Int,
    val currentProgress: Int,
    val targetProgress: Int,
    val isClaimed: Boolean
) {
    val isConditionMet: Boolean get() = currentProgress >= targetProgress
    val canClaim: Boolean get() = isConditionMet && !isClaimed
}

data class DailySummarySnapshot(
    val dateKey: String,
    val completedHabits: Int,
    val scheduledHabits: Int,
    val completedTasks: Int,
    val totalTasks: Int,
    val focusMinutesToday: Int,
    val studySessionsToday: Int,
    val journalLoggedToday: Boolean,
    val incompletePlannedCount: Int,
    val missionsCompleted: Int,
    val totalMissions: Int
)

/**
 * Pure, condition-verified Daily Missions & Daily Summary calculator.
 * Missions are NEVER auto-completed; every mission checks real user data for todayDateKey.
 */
object DailyMissionsEngine {

    fun evaluateMissions(
        todayDateKey: String,
        tasks: List<DailyTask>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        studySessions: List<StudySession>,
        journalEntries: List<JournalEntry>,
        claimedMissionIds: Set<String>
    ): List<DailyMission> {
        val activeHabits = habits.filter { !it.archived }
        val todayLog = habitLogs.firstOrNull { it.dateKey == todayDateKey }
        val completedHabitsToday = activeHabits.count { h ->
            (todayLog?.entries?.get(h.id) ?: 0L) >= h.targetCount
        }
        val completedTasksToday = tasks.count { it.dateKey == todayDateKey && it.completed }
        val sessionsToday = studySessions.count { it.dateKey == todayDateKey && it.durationMinutes >= 5L }
        val journalToday = journalEntries.any {
            it.dateKey == todayDateKey && (
                it.reflection.isNotBlank() || it.learnedToday.isNotBlank() || it.wentWell.isNotBlank()
            )
        }
        val totalActivitiesToday = completedHabitsToday + completedTasksToday + sessionsToday

        return listOf(
            DailyMission(
                id = "m_finish_1_task",
                title = "Complete 1 Planned Task",
                subtitle = "Check off any task scheduled for today",
                xpReward = 15,
                coinsReward = 5,
                currentProgress = completedTasksToday.coerceAtMost(1),
                targetProgress = 1,
                isClaimed = claimedMissionIds.contains("m_finish_1_task")
            ),
            DailyMission(
                id = "m_complete_2_habits",
                title = "Log 2 Daily Habits",
                subtitle = "Reach full daily target on 2 active habits",
                xpReward = 20,
                coinsReward = 8,
                currentProgress = completedHabitsToday.coerceAtMost(2),
                targetProgress = 2,
                isClaimed = claimedMissionIds.contains("m_complete_2_habits")
            ),
            DailyMission(
                id = "m_focus_session",
                title = "Complete 1 Focus Session",
                subtitle = "Log a study block of 5+ minutes",
                xpReward = 25,
                coinsReward = 10,
                currentProgress = sessionsToday.coerceAtMost(1),
                targetProgress = 1,
                isClaimed = claimedMissionIds.contains("m_focus_session")
            ),
            DailyMission(
                id = "m_log_reflection",
                title = "Evening Reflection Note",
                subtitle = "Write a brief entry in your private journal",
                xpReward = 15,
                coinsReward = 6,
                currentProgress = if (journalToday) 1 else 0,
                targetProgress = 1,
                isClaimed = claimedMissionIds.contains("m_log_reflection")
            ),
            DailyMission(
                id = "m_daily_trifecta",
                title = "Daily Momentum (3 Activities)",
                subtitle = "Complete 3 combined tasks, habits, or focus blocks",
                xpReward = 30,
                coinsReward = 15,
                currentProgress = totalActivitiesToday.coerceAtMost(3),
                targetProgress = 3,
                isClaimed = claimedMissionIds.contains("m_daily_trifecta")
            )
        )
    }

    fun computeDailySummary(
        todayDateKey: String,
        todayIsoDay: Int,
        tasks: List<DailyTask>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        studySessions: List<StudySession>,
        journalEntries: List<JournalEntry>,
        missions: List<DailyMission>
    ): DailySummarySnapshot {
        val activeHabits = habits.filter { !it.archived && it.isScheduledOnIsoDay(todayIsoDay) }
        val todayLog = habitLogs.firstOrNull { it.dateKey == todayDateKey }
        val completedHabits = activeHabits.count { (todayLog?.entries?.get(it.id) ?: 0L) >= it.targetCount }

        val todayTasks = tasks.filter { it.dateKey == todayDateKey }
        val completedTasks = todayTasks.count { it.completed }
        val incompleteTasks = (todayTasks.size - completedTasks).coerceAtLeast(0)
        val incompleteHabits = (activeHabits.size - completedHabits).coerceAtLeast(0)

        val todaySessions = studySessions.filter { it.dateKey == todayDateKey }
        val focusMins = todaySessions.sumOf { it.durationMinutes }.toInt()
        val journalLogged = journalEntries.any {
            it.dateKey == todayDateKey && (it.reflection.isNotBlank() || it.learnedToday.isNotBlank())
        }

        return DailySummarySnapshot(
            dateKey = todayDateKey,
            completedHabits = completedHabits,
            scheduledHabits = activeHabits.size,
            completedTasks = completedTasks,
            totalTasks = todayTasks.size,
            focusMinutesToday = focusMins,
            studySessionsToday = todaySessions.size,
            journalLoggedToday = journalLogged,
            incompletePlannedCount = incompleteTasks + incompleteHabits,
            missionsCompleted = missions.count { it.isConditionMet },
            totalMissions = missions.size
        )
    }
}
