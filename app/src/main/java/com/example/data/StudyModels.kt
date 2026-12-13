package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudyTopicKind(val label: String) {
    CHAPTER("Chapter"),
    TOPIC("Topic"),
    SUBTOPIC("Subtopic"),
    LESSON("Lesson"),
    NOTE("Note"),
    RESOURCE("Resource"),
    ASSIGNMENT("Assignment"),
    PRACTICE("Practice");

    companion object {
        fun fromRaw(raw: String): StudyTopicKind =
            entries.firstOrNull { it.name == raw } ?: TOPIC
    }
}

enum class StudyGoalType(val label: String) {
    DAILY("Daily Study"),
    WEEKLY("Weekly Study"),
    MONTHLY("Monthly Learning"),
    SUBJECT("Subject Goal"),
    TOPIC("Topic Completion"),
    EXAM("Exam Preparation"),
    SKILL("Skill Development");

    companion object {
        fun fromRaw(raw: String): StudyGoalType =
            entries.firstOrNull { it.name == raw } ?: SUBJECT
    }
}

enum class StudyGoalUnit(val label: String) {
    MINUTES("Minutes"),
    HOURS("Hours"),
    SESSIONS("Sessions"),
    TOPICS("Topics"),
    CHAPTERS("Chapters"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String): StudyGoalUnit =
            entries.firstOrNull { it.name == raw } ?: MINUTES
    }
}

enum class StudyReminderType(val label: String) {
    SESSION("Study Session"),
    SUBJECT("Subject Reminder"),
    REVISION("Revision"),
    EXAM("Exam Prep"),
    WEEKLY("Weekly Check-in"),
    GOAL_DEADLINE("Goal Deadline");

    companion object {
        fun fromRaw(raw: String): StudyReminderType =
            entries.firstOrNull { it.name == raw } ?: SESSION
    }
}

enum class StudySubjectIcon(val key: String, val label: String) {
    BOOK("book", "Book"),
    CODE("code", "Code"),
    SCIENCE("science", "Science"),
    MATH("math", "Math"),
    GLOBE("globe", "World"),
    PALETTE("palette", "Arts"),
    BUSINESS("business", "Business"),
    LAW("law", "Law"),
    LANGUAGE("language", "Language"),
    SCHOOL("school", "Academic");

    companion object {
        fun fromRaw(raw: String): StudySubjectIcon =
            entries.firstOrNull { it.key == raw || it.name == raw } ?: BOOK
    }
}

val STUDY_SUBJECT_COLORS = listOf(
    0xFF10B981L, // Botanical Emerald
    0xFF3B82F6L, // Focus Blue
    0xFFF59E0BL, // Sunlight Amber
    0xFF8B5CF6L, // Violet
    0xFFEC4899L, // Rose
    0xFF14B8A6L, // Teal
    0xFF6366F1L, // Indigo
    0xFF059669L  // Deep Sage
)

@Keep
@IgnoreExtraProperties
data class StudySubject(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val title: String = "",
    val description: String = "",
    val icon: String = StudySubjectIcon.BOOK.key,
    val colorHex: Long = 0xFF10B981L,
    val learningGoal: String = "",
    val targetDate: String = "",
    val sortOrder: Long = 0L,
    val pinned: Boolean = false,
    val status: String = "ACTIVE", // ACTIVE, ARCHIVED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isArchived: Boolean get() = status == "ARCHIVED"
}

@Keep
@IgnoreExtraProperties
data class StudyTopic(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val subjectId: String = "",
    val parentTopicId: String? = null,
    val kind: String = StudyTopicKind.TOPIC.name,
    val title: String = "",
    val description: String = "",
    val resourceUrl: String = "",
    val sortOrder: Long = 0L,
    val status: String = "PENDING", // PENDING, COMPLETED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isCompleted: Boolean get() = status == "COMPLETED"
}

@Keep
@IgnoreExtraProperties
data class StudyGoal(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val subjectId: String? = null,
    val title: String = "",
    val goalType: String = StudyGoalType.SUBJECT.name,
    val target: Long = 60L,
    val currentProgress: Long = 0L,
    val unit: String = StudyGoalUnit.MINUTES.name,
    val customUnitLabel: String = "",
    val startDate: String = "",
    val targetDate: String = "",
    val status: String = "ACTIVE", // ACTIVE, COMPLETED
    val rewarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isCompleted: Boolean get() = status == "COMPLETED" || currentProgress >= target.coerceAtLeast(1L)
    val progressFraction: Float
        get() = (currentProgress.toFloat() / target.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class StudyReminder(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val subjectId: String? = null,
    val title: String = "",
    val reminderType: String = StudyReminderType.SESSION.name,
    val scheduleTime: String = "18:00",
    val daysOfWeek: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StudyAnalyticsSnapshot(
    val totalMinutes: Long,
    val dailyMinutes: Long,
    val weeklyMinutes: Long,
    val monthlyMinutes: Long,
    val sessionCount: Int,
    val completedSessionCount: Int,
    val interruptedSessionCount: Int,
    val averageSessionMinutes: Long,
    val activeStudyDays: Int,
    val consistencyPercent: Int,
    val subjectMinutes: List<Pair<String, Long>>,
    val completedTopicsCount: Int,
    val totalTopicsCount: Int,
    val completedChaptersCount: Int,
    val totalChaptersCount: Int,
    val completedGoalsCount: Int,
    val totalGoalsCount: Int,
    val previousPeriodMinutes: Long?,
    val trendDeltaPercent: Int?,
    val hasSufficientData: Boolean
)

/**
 * Pure deterministic personalized Study Analytics calculator.
 * Never fabricates learning metrics; handles custom date ranges and insufficient data truthfully.
 */
object StudyAnalyticsEngine {

    fun compute(
        subjects: List<StudySubject>,
        topics: List<StudyTopic>,
        sessions: List<StudySession>,
        goals: List<StudyGoal>,
        startDateKey: String?,
        endDateKey: String?,
        todayKey: String = DateUtils.todayDateKey()
    ): StudyAnalyticsSnapshot {
        val completedSessions = sessions.filter { it.status != "CANCELLED" && it.status != "INTERRUPTED" }
        val filtered = completedSessions.filter { s ->
            (startDateKey == null || s.dateKey >= startDateKey) &&
                (endDateKey == null || s.dateKey <= endDateKey)
        }
        val filteredInterrupted = sessions.count { s ->
            (s.status == "INTERRUPTED" || s.status == "CANCELLED") &&
                (startDateKey == null || s.dateKey >= startDateKey) &&
                (endDateKey == null || s.dateKey <= endDateKey)
        }

        val totalMinutes = filtered.sumOf { it.durationMinutes }
        val dailyMinutes = completedSessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val last7Set = DateUtils.lastNDaysKeys(7).toSet()
        val last30Set = DateUtils.lastNDaysKeys(30).toSet()
        val weeklyMinutes = completedSessions.filter { it.dateKey in last7Set }.sumOf { it.durationMinutes }
        val monthlyMinutes = completedSessions.filter { it.dateKey in last30Set }.sumOf { it.durationMinutes }

        val activeStudyDays = filtered.map { it.dateKey }.distinct().size
        val windowDays = if (startDateKey != null && endDateKey != null) {
            (DateUtils.daysBetween(startDateKey, endDateKey) + 1).coerceAtLeast(1)
        } else {
            activeStudyDays.coerceAtLeast(1)
        }
        val consistencyPercent = if (filtered.isEmpty()) 0 else {
            ((activeStudyDays * 100f) / windowDays).toInt().coerceIn(0, 100)
        }

        val subjectMap = subjects.associateBy { it.id }
        val bySubject = filtered.groupBy { s ->
            subjectMap[s.subjectId]?.title ?: s.subject.ifBlank { "General Study" }
        }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val chapters = topics.filter { it.kind == StudyTopicKind.CHAPTER.name }
        val completedTopics = topics.count { it.isCompleted }
        val completedChapters = chapters.count { it.isCompleted }
        val completedGoals = goals.count { it.isCompleted }

        val prevMinutes: Long? = if (startDateKey != null && endDateKey != null) {
            val span = (DateUtils.daysBetween(startDateKey, endDateKey) + 1).coerceAtLeast(1)
            val prevEnd = DateUtils.dateKeyOffset(-1, DateUtils.parseDateKey(startDateKey).timeInMillis)
            val prevStart = DateUtils.dateKeyOffset(-span, DateUtils.parseDateKey(startDateKey).timeInMillis)
            completedSessions.filter { it.dateKey in prevStart..prevEnd }.sumOf { it.durationMinutes }
        } else null

        val trendDelta: Int? = if (prevMinutes != null) {
            when {
                prevMinutes == 0L && totalMinutes == 0L -> null
                prevMinutes == 0L -> 100
                else -> (((totalMinutes - prevMinutes) * 100.0) / prevMinutes).toInt()
            }
        } else null

        return StudyAnalyticsSnapshot(
            totalMinutes = totalMinutes,
            dailyMinutes = dailyMinutes,
            weeklyMinutes = weeklyMinutes,
            monthlyMinutes = monthlyMinutes,
            sessionCount = filtered.size + filteredInterrupted,
            completedSessionCount = filtered.size,
            interruptedSessionCount = filteredInterrupted,
            averageSessionMinutes = if (filtered.isEmpty()) 0L else totalMinutes / filtered.size,
            activeStudyDays = activeStudyDays,
            consistencyPercent = consistencyPercent,
            subjectMinutes = bySubject,
            completedTopicsCount = completedTopics,
            totalTopicsCount = topics.size,
            completedChaptersCount = completedChapters,
            totalChaptersCount = chapters.size,
            completedGoalsCount = completedGoals,
            totalGoalsCount = goals.size,
            previousPeriodMinutes = prevMinutes,
            trendDeltaPercent = trendDelta,
            hasSufficientData = filtered.isNotEmpty() || topics.isNotEmpty() || goals.isNotEmpty()
        )
    }
}
