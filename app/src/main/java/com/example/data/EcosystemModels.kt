package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GoalCategory(val label: String) {
    EDUCATION("Education"),
    PROGRAMMING("Programming"),
    COMMUNICATION("Communication"),
    PERSONAL_DEV("Personal Development"),
    HEALTH_ROUTINE("Health & Routine"),
    CAREER("Career"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String): GoalCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL_DEV
    }
}

@Keep
@IgnoreExtraProperties
data class GoalMilestone(
    val id: String = "",
    val title: String = "",
    val targetDate: String = "",
    val completed: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class Goal(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = GoalCategory.PERSONAL_DEV.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val startDate: String = "",
    val targetDate: String = "",
    val archived: Boolean = false,
    val completed: Boolean = false,
    val rewarded: Boolean = false,
    val milestones: List<GoalMilestone> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun progressPercent(linkedTasks: List<DailyTask> = emptyList()): Int {
        val totalItems = milestones.size + linkedTasks.size
        if (totalItems == 0) return if (completed) 100 else 0
        val doneItems = milestones.count { it.completed } + linkedTasks.count { it.completed }
        return ((doneItems * 100f) / totalItems).toInt().coerceIn(0, 100)
    }

    fun overdueMilestones(todayKey: String = DateUtils.todayDateKey()): List<GoalMilestone> =
        milestones.filter { !it.completed && it.targetDate.length == 10 && it.targetDate < todayKey }
}

enum class SkillLevel(val label: String, val stepIndex: Int) {
    BEGINNER("Beginner", 0),
    INTERMEDIATE("Intermediate", 1),
    ADVANCED("Advanced", 2),
    EXPERT("Expert", 3);

    companion object {
        fun fromRaw(raw: String): SkillLevel =
            entries.firstOrNull { it.name == raw } ?: BEGINNER
    }
}

@Keep
@IgnoreExtraProperties
data class SkillMilestone(
    val id: String = "",
    val title: String = "",
    val completed: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class Skill(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "General",
    val currentLevel: String = SkillLevel.BEGINNER.name,
    val targetLevel: String = SkillLevel.INTERMEDIATE.name,
    val learningMinutes: Long = 0L,
    val practiceCount: Long = 0L,
    val resources: List<String> = emptyList(),
    val milestones: List<SkillMilestone> = emptyList(),
    val projects: List<String> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val milestoneProgressPercent: Int
        get() {
            if (milestones.isEmpty()) return 0
            return ((milestones.count { it.completed } * 100f) / milestones.size).toInt().coerceIn(0, 100)
        }
}

enum class JournalMood(val label: String, val emoji: String) {
    ENERGIZED("Energized", "✨"),
    CALM("Calm", "🌿"),
    FOCUSED("Focused", "🎯"),
    TIRED("Tired", "🌙"),
    STRESSED("Stressed", "🌧️");

    companion object {
        fun fromRaw(raw: String): JournalMood? =
            entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val reflection: String = "",
    val learnedToday: String = "",
    val wentWell: String = "",
    val couldImprove: String = "",
    val tomorrowPriority: String = "",
    val mood: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class NoteCategory(val label: String) {
    QUICK("Quick Notes"),
    LEARNING("Learning Notes"),
    PROGRAMMING("Programming"),
    BOOK("Book Notes"),
    IDEA("Important Ideas");

    companion object {
        fun fromRaw(raw: String): NoteCategory =
            entries.firstOrNull { it.name == raw } ?: QUICK
    }
}

@Keep
@IgnoreExtraProperties
data class KnowledgeNote(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = NoteCategory.QUICK.name,
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class RoutineSlot(val label: String, val defaultStartMin: Long, val defaultEndMin: Long) {
    MORNING("Morning Routine", 390L, 450L),
    AFTERNOON("Afternoon Routine", 810L, 870L),
    EVENING("Evening Routine", 1140L, 1200L),
    CUSTOM("Custom Routine", 540L, 600L);

    companion object {
        fun fromRaw(raw: String): RoutineSlot =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

@Keep
@IgnoreExtraProperties
data class Routine(
    @DocumentId val id: String = "",
    val name: String = "",
    val slot: String = RoutineSlot.MORNING.name,
    val startMinutes: Long = 390L,
    val endMinutes: Long = 450L,
    val repeatDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val steps: List<String> = emptyList(),
    val reminderEnabled: Boolean = true,
    val paused: Boolean = false,
    val completedDates: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isScheduledOnIsoDay(isoDay: Int): Boolean =
        !paused && repeatDays.any { it.toInt() == isoDay }

    fun isCompletedOn(dateKey: String): Boolean = completedDates.contains(dateKey)
}

enum class AchievementCategory(val label: String) {
    TASKS("Tasks"),
    HABITS("Habits"),
    STUDY("Study"),
    GOALS("Goals"),
    SKILLS("Skills"),
    GARDEN("Garden"),
    CONSISTENCY("Consistency")
}

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val targetValue: Int,
    val xpReward: Int,
    val coinReward: Int
)

val ACHIEVEMENT_CATALOG = listOf(
    AchievementDefinition("first_task", "First Task Completed", "Complete your first daily task", AchievementCategory.TASKS, 1, 25, 10),
    AchievementDefinition("tasks_25", "Steady Finisher", "Complete 25 tasks", AchievementCategory.TASKS, 25, 60, 20),
    AchievementDefinition("tasks_100", "Century Executor", "Complete 100 tasks", AchievementCategory.TASKS, 100, 150, 50),
    AchievementDefinition("first_study", "First Study Session", "Log your first focus session", AchievementCategory.STUDY, 1, 25, 10),
    AchievementDefinition("study_10h", "10 Hours Studied", "Accumulate 600 minutes of focused study", AchievementCategory.STUDY, 600, 120, 40),
    AchievementDefinition("streak_7d", "Seven-Day Consistency", "Reach a 7-day active streak", AchievementCategory.CONSISTENCY, 7, 100, 35),
    AchievementDefinition("habit_builder", "Habit Builder", "Maintain a 5-day streak on any habit", AchievementCategory.HABITS, 5, 60, 20),
    AchievementDefinition("first_goal", "First Goal Completed", "Complete your first personal goal", AchievementCategory.GOALS, 1, 120, 40),
    AchievementDefinition("first_skill_project", "First Skill Project", "Add a completed project to any skill", AchievementCategory.SKILLS, 1, 90, 30),
    AchievementDefinition("blooming_garden", "Blooming Botanist", "Grow a garden tree to Blooming or Fruit-Bearing stage", AchievementCategory.GARDEN, 1, 100, 35),
)

@Keep
@IgnoreExtraProperties
data class AchievementRecord(
    @DocumentId val id: String = "",
    val achievementId: String = "",
    val title: String = "",
    val category: String = "",
    val xpAwarded: Long = 0L,
    val coinsAwarded: Long = 0L,
    val claimed: Boolean = true,
    @ServerTimestamp val unlockedAt: Timestamp? = null,
)
