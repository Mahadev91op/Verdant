package com.example.data

import kotlin.math.roundToInt

enum class ReportTimeframe(val label: String, val days: Int?) {
    TODAY("Today", 1),
    D7("7D", 7),
    D30("30D", 30),
    D90("90D", 90),
    M6("6M", 180),
    Y1("1Y", 365),
    ALL("All", null)
}

data class GrowthPillarScores(
    val overallGrowth: Int,
    val dailyDiscipline: Int,
    val studyConsistency: Int,
    val habitConsistency: Int,
    val taskCompletion: Int,
    val timeManagement: Int,
    val skillDevelopment: Int,
    val goalCompletion: Int,
    val totalStudyMinutes: Long,
    val avgDailyStudyMinutes: Long,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val skillPracticeMinutes: Long,
    val studyDeltaPercent: Int?,
    val taskDeltaPercent: Int?,
    val insights: List<String>,
    val hasAnyRecordedData: Boolean
)

data class EvaluatedAchievement(
    val definition: AchievementDefinition,
    val currentValue: Int,
    val isUnlocked: Boolean,
    val isClaimed: Boolean
) {
    val progressFraction: Float
        get() = (currentValue.toFloat() / definition.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/**
 * Pure deterministic calculator for Personal Growth Dashboard activity indicators,
 * period-over-period comparisons, real data-derived insights, and achievement evaluation.
 * Never fabricates data or insights.
 */
object GrowthMetricsEngine {

    fun compute(
        timeframe: ReportTimeframe,
        profile: UserProfile?,
        tasks: List<DailyTask>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        routines: List<Routine>,
        studySessions: List<StudySession>,
        goals: List<Goal>,
        skills: List<Skill>,
        todayKey: String = DateUtils.todayDateKey()
    ): GrowthPillarScores {
        val windowDays = timeframe.days
        val currentKeys = windowDays?.let { DateUtils.lastNDaysKeys(it).toSet() }
        val prevKeys = windowDays?.let { w ->
            val all2x = DateUtils.lastNDaysKeys(w * 2)
            all2x.take(w).toSet()
        }

        val filteredTasks = if (currentKeys == null) tasks else tasks.filter { it.dateKey in currentKeys }
        val filteredSessions = if (currentKeys == null) studySessions else studySessions.filter { it.dateKey in currentKeys }
        val filteredLogs = if (currentKeys == null) habitLogs else habitLogs.filter { it.dateKey in currentKeys }

        val hasAnyData = tasks.isNotEmpty() || habits.isNotEmpty() || studySessions.isNotEmpty() ||
            goals.isNotEmpty() || skills.isNotEmpty() || routines.isNotEmpty()

        // 1. Task Completion %
        val tasksDone = filteredTasks.count { it.completed }
        val tasksTotal = filteredTasks.size
        val taskCompletion = if (tasksTotal == 0) 0 else ((tasksDone * 100f) / tasksTotal).roundToInt().coerceIn(0, 100)

        // 2. Study Consistency %
        val totalStudyMins = filteredSessions.sumOf { it.durationMinutes }
        val effectiveDays = (windowDays ?: maxOf(1, filteredSessions.map { it.dateKey }.distinct().size))
            .coerceAtLeast(1)
        val dailyGoal = (profile?.dailyStudyGoalMinutes ?: 180L).coerceAtLeast(15L)
        val avgDailyStudy = totalStudyMins / effectiveDays
        val daysStudied = filteredSessions.map { it.dateKey }.distinct().size
        val studyConsistency = if (filteredSessions.isEmpty()) {
            0
        } else {
            val dayRatio = (daysStudied.toFloat() / effectiveDays).coerceIn(0f, 1f)
            val volRatio = (avgDailyStudy.toFloat() / dailyGoal).coerceIn(0f, 1f)
            (((dayRatio * 0.55f) + (volRatio * 0.45f)) * 100f).roundToInt().coerceIn(0, 100)
        }

        // 3. Habit Consistency %
        val habitConsistency = if (habits.isEmpty() || filteredLogs.isEmpty()) {
            0
        } else {
            var completedChecks = 0
            val possibleChecks = (habits.size * effectiveDays).coerceAtLeast(1)
            filteredLogs.forEach { log ->
                habits.forEach { h ->
                    val count = log.entries[h.id] ?: 0L
                    if (count >= h.targetCount) completedChecks++
                }
            }
            ((completedChecks * 100f) / possibleChecks).roundToInt().coerceIn(0, 100)
        }

        // 4. Time Management % (based on scheduled routines + time-blocked tasks completed)
        val activeRoutines = routines.filter { !it.paused }
        val routineCompletions = if (currentKeys == null) {
            activeRoutines.sumOf { it.completedDates.size }
        } else {
            activeRoutines.sumOf { r -> r.completedDates.count { it in currentKeys } }
        }
        val routineScore = if (activeRoutines.isEmpty()) {
            taskCompletion
        } else {
            val expected = (activeRoutines.size * effectiveDays).coerceAtLeast(1)
            ((routineCompletions * 100f) / expected).roundToInt().coerceIn(0, 100)
        }
        val timeManagement = if (activeRoutines.isEmpty() && tasksTotal == 0) 0
        else ((routineScore * 0.5f) + (taskCompletion * 0.5f)).roundToInt().coerceIn(0, 100)

        // 5. Skill Development % (user-defined milestones + practice count, never hours alone)
        val skillPracticeMins = skills.sumOf { it.learningMinutes }
        val skillDevelopment = if (skills.isEmpty()) {
            0
        } else {
            val avgMilestonePct = skills.map { skill ->
                val mPct = if (skill.milestones.isEmpty()) {
                    if (skill.practiceCount > 0 || skill.projects.isNotEmpty()) 40 else 0
                } else {
                    skill.milestoneProgressPercent
                }
                val projectBonus = (skill.projects.size * 15).coerceAtMost(30)
                (mPct + projectBonus).coerceIn(0, 100)
            }.average()
            avgMilestonePct.roundToInt().coerceIn(0, 100)
        }

        // 6. Goal Completion %
        val activeOrDoneGoals = goals.filter { !it.archived || it.completed }
        val goalCompletion = if (activeOrDoneGoals.isEmpty()) {
            0
        } else {
            activeOrDoneGoals.map { goal ->
                val linked = tasks.filter { it.goalId == goal.id }
                goal.progressPercent(linked)
            }.average().roundToInt().coerceIn(0, 100)
        }

        // 7. Daily Discipline Score (weighted blend of Task, Habit, Study, Routine)
        val dailyDiscipline = if (!hasAnyData) 0 else {
            ((taskCompletion * 0.30f) + (habitConsistency * 0.30f) +
                (studyConsistency * 0.25f) + (timeManagement * 0.15f)).roundToInt().coerceIn(0, 100)
        }

        // 8. Overall Growth Score (all 6 core pillars)
        val activePillars = listOf(
            taskCompletion to (tasksTotal > 0),
            habitConsistency to (habits.isNotEmpty()),
            studyConsistency to (filteredSessions.isNotEmpty()),
            timeManagement to (activeRoutines.isNotEmpty() || tasksTotal > 0),
            skillDevelopment to (skills.isNotEmpty()),
            goalCompletion to (activeOrDoneGoals.isNotEmpty())
        ).filter { it.second }.map { it.first }
        val overallGrowth = if (activePillars.isEmpty()) 0 else activePillars.average().roundToInt().coerceIn(0, 100)

        // Period-over-period comparisons
        val studyDelta = if (prevKeys != null) {
            val prevMins = studySessions.filter { it.dateKey in prevKeys }.sumOf { it.durationMinutes }
            computePercentDelta(prevMins, totalStudyMins)
        } else null

        val taskDelta = if (prevKeys != null) {
            val prevDone = tasks.filter { it.dateKey in prevKeys && it.completed }.size.toLong()
            computePercentDelta(prevDone, tasksDone.toLong())
        } else null

        // Real Data-Derived Insights (never fabricated)
        val insights = buildList {
            if (!hasAnyData) {
                add("Record tasks, habits, study blocks, or goals to unlock personalized data-driven insights.")
            } else {
                if (studyDelta != null && totalStudyMins > 0) {
                    if (studyDelta > 0) {
                        add("Your study time increased by +$studyDelta% compared to the previous ${timeframe.label} window.")
                    } else if (studyDelta < 0) {
                        add("Your study time is ${studyDelta}% compared to the previous ${timeframe.label} window.")
                    } else {
                        add("Your study time stayed consistent with the previous ${timeframe.label} window.")
                    }
                } else if (totalStudyMins > 0) {
                    val topSubject = filteredSessions.groupBy { it.subject }
                        .maxByOrNull { (_, list) -> list.sumOf { it.durationMinutes } }?.key
                    if (topSubject != null) {
                        add("Your top focus subject in this period is $topSubject ($totalStudyMins min total).")
                    }
                }

                val completedTasks = filteredTasks.filter { it.completed }
                if (completedTasks.isNotEmpty()) {
                    val topBlock = completedTasks.groupBy { TimeBlock.fromRaw(it.timeBlock) }
                        .maxByOrNull { it.value.size }?.key
                    if (topBlock != null) {
                        add("You completed most tasks during the ${topBlock.label.lowercase()} block (${completedTasks.count { it.timeBlock == topBlock.name }}/${completedTasks.size}).")
                    }
                }

                val strongestHabit = habits.maxByOrNull { it.currentStreak }
                if (strongestHabit != null && strongestHabit.currentStreak > 0) {
                    add("Your strongest habit is \"${strongestHabit.title}\" with a ${strongestHabit.currentStreak}-day streak.")
                }

                val goalWithOverdue = goals.firstOrNull { !it.archived && it.overdueMilestones(todayKey).isNotEmpty() }
                if (goalWithOverdue != null) {
                    val overdueCount = goalWithOverdue.overdueMilestones(todayKey).size
                    add("\"${goalWithOverdue.title}\" has $overdueCount overdue milestone${if (overdueCount > 1) "s" else ""} needing attention.")
                } else {
                    val goalWithOpenMilestone = goals.firstOrNull { g ->
                        !g.archived && !g.completed && g.milestones.any { !it.completed }
                    }
                    if (goalWithOpenMilestone != null) {
                        val nextMs = goalWithOpenMilestone.milestones.first { !it.completed }
                        add("Next open milestone in \"${goalWithOpenMilestone.title}\": ${nextMs.title}.")
                    }
                }
            }
        }

        return GrowthPillarScores(
            overallGrowth = overallGrowth,
            dailyDiscipline = dailyDiscipline,
            studyConsistency = studyConsistency,
            habitConsistency = habitConsistency,
            taskCompletion = taskCompletion,
            timeManagement = timeManagement,
            skillDevelopment = skillDevelopment,
            goalCompletion = goalCompletion,
            totalStudyMinutes = totalStudyMins,
            avgDailyStudyMinutes = avgDailyStudy,
            tasksCompleted = tasksDone,
            tasksTotal = tasksTotal,
            skillPracticeMinutes = skillPracticeMins,
            studyDeltaPercent = studyDelta,
            taskDeltaPercent = taskDelta,
            insights = insights,
            hasAnyRecordedData = hasAnyData
        )
    }

    private fun computePercentDelta(previous: Long, current: Long): Int? {
        if (previous == 0L && current == 0L) return null
        if (previous == 0L) return 100
        return (((current - previous) * 100.0) / previous).roundToInt()
    }

    fun evaluateAchievements(
        profile: UserProfile?,
        tasks: List<DailyTask>,
        habits: List<Habit>,
        studySessions: List<StudySession>,
        goals: List<Goal>,
        skills: List<Skill>,
        gardenPlots: List<GardenPlot>,
        claimedRecords: List<AchievementRecord>
    ): List<EvaluatedAchievement> {
        val claimedIds = claimedRecords.map { it.achievementId }.toSet()
        val completedTasks = tasks.count { it.completed }
        val totalStudySessions = studySessions.size
        val totalStudyMins = maxOf(
            profile?.totalStudyMinutes?.toInt() ?: 0,
            studySessions.sumOf { it.durationMinutes }.toInt()
        )
        val bestStreak = (profile?.longestStreak ?: 0L).toInt()
        val bestHabitStreak = habits.maxOfOrNull { it.longestStreak }?.toInt() ?: 0
        val completedGoals = goals.count { it.completed }
        val skillProjects = skills.sumOf { it.projects.size }
        val bloomingTrees = gardenPlots.count {
            it.species != TreeSpecies.EMPTY.name &&
                (it.stage == TreeStage.BLOOMING || it.stage == TreeStage.FRUIT_BEARING)
        }

        return ACHIEVEMENT_CATALOG.map { def ->
            val current = when (def.id) {
                "first_task", "tasks_25", "tasks_100" -> completedTasks
                "first_study" -> totalStudySessions
                "study_10h" -> totalStudyMins
                "streak_7d" -> bestStreak
                "habit_builder" -> bestHabitStreak
                "first_goal" -> completedGoals
                "first_skill_project" -> skillProjects
                "blooming_garden" -> bloomingTrees
                else -> 0
            }
            val claimed = def.id in claimedIds
            EvaluatedAchievement(
                definition = def,
                currentValue = current,
                isUnlocked = claimed || current >= def.targetValue,
                isClaimed = claimed
            )
        }
    }
}
