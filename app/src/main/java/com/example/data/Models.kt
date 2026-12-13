package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TimeBlock(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    ANYTIME("Anytime");

    companion object {
        fun fromRaw(raw: String): TimeBlock =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class HabitType(val label: String) {
    BINARY("Done / Not Done"),
    QUANTITATIVE("Quantitative Goal");

    companion object {
        fun fromRaw(raw: String): HabitType =
            entries.firstOrNull { it.name == raw } ?: BINARY
    }
}

enum class HabitSchedule(val label: String) {
    DAILY("Daily"),
    WEEKDAYS("Custom Weekdays");

    companion object {
        fun fromRaw(raw: String): HabitSchedule =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class EventColor(val label: String) {
    SKY("Sky Blue"),
    EMERALD("Emerald"),
    AMBER("Amber"),
    ROSE("Rose");

    companion object {
        fun fromRaw(raw: String): EventColor =
            entries.firstOrNull { it.name == raw } ?: SKY
    }
}

enum class EventRecurrence(val label: String) {
    NONE("Does not repeat"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String): EventRecurrence =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class StudyMode(val label: String) {
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch"),
    CUSTOM("Custom Focus"),
    MANUAL("Manual Log");

    companion object {
        fun fromRaw(raw: String): StudyMode =
            entries.firstOrNull { it.name == raw } ?: POMODORO
    }
}

enum class NotificationSound(val label: String) {
    MARIMBA("Soft Marimba"),
    WIND_CHIME("Gentle Wind Chime"),
    WATER_DROP("Morning Water Droplet"),
    ACOUSTIC_PLUCK("Acoustic Pluck");

    companion object {
        fun fromRaw(raw: String): NotificationSound =
            entries.firstOrNull { it.name == raw } ?: MARIMBA
    }
}

enum class AccentThemeOption(val label: String, val hexPreview: Long) {
    EMERALD("Botanical Emerald", 0xFF10B981),
    SKY("Ocean Focus", 0xFF2563EB),
    AMBER("Warm Sunlight", 0xFFD97706),
    SAGE("Deep Forest", 0xFF059669);

    companion object {
        fun fromRaw(raw: String): AccentThemeOption =
            entries.firstOrNull { it.name == raw } ?: EMERALD
    }
}

enum class FontScaleOption(val label: String) {
    SMALL("Small"),
    DEFAULT("Default"),
    LARGE("Large");

    companion object {
        fun fromRaw(raw: String): FontScaleOption =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

enum class GardenDecoration(val displayName: String, val costCoins: Int, val iconEmoji: String) {
    STONE_PATH("Stepping Stones", 20, "🪨"),
    LANTERN("Warm Garden Lantern", 35, "🏮"),
    FLOWER_BED("Wildflower Border", 30, "🌼"),
    KOI_POND("Tranquil Pond", 55, "🪷"),
    ZEN_BENCH("Cedar Study Bench", 45, "🪵");

    companion object {
        fun fromRaw(raw: String): GardenDecoration? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class TreeSpecies(
    val displayName: String,
    val description: String,
    val unlockCost: Int,
    val harvestCoins: Int
) {
    EMPTY("Empty Plot", "Plant a seed to begin growing", 0, 0),
    MANGO("Golden Mango Tree", "Lush tropical canopy with golden fruit", 0, 15),
    CHERRY_BLOSSOM("Sakura Cherry Blossom", "Delicate pink spring blossoms", 40, 22),
    PINE("Alpine Cedar Pine", "Evergreen mountain spire of focus", 60, 26),
    BANYAN("Sacred Banyan Tree", "Ancient canopy of deep wisdom", 90, 35);

    companion object {
        fun fromRaw(raw: String): TreeSpecies =
            entries.firstOrNull { it.name == raw } ?: EMPTY
    }
}

/**
 * 6-Stage Living Garden Progression:
 * Seed -> Sprout -> Sapling -> Mature Tree -> Blooming Tree -> Fruit-Bearing Tree.
 * Trees never permanently die when a user takes a healthy break.
 */
enum class TreeStage(val stageNumber: Int, val label: String, val minXp: Int, val nextXp: Int) {
    SEED(1, "Stage 1 (Seed)", 0, 50),
    SPROUT(2, "Stage 2 (Sprout)", 50, 150),
    SAPLING(3, "Stage 3 (Sapling)", 150, 320),
    MATURE(4, "Stage 4 (Mature Tree)", 320, 550),
    BLOOMING(5, "Stage 5 (Blooming Tree)", 550, 850),
    FRUIT_BEARING(6, "Stage 6 (Fruit-Bearing)", 850, 1000);

    companion object {
        fun fromXp(xp: Long): TreeStage = when {
            xp >= 850L -> FRUIT_BEARING
            xp >= 550L -> BLOOMING
            xp >= 320L -> MATURE
            xp >= 150L -> SAPLING
            xp >= 50L -> SPROUT
            else -> SEED
        }
    }
}

/**
 * Garden Expansion Tiers scaled cleanly with unlocked plots (up to 9 plots on the 3x3 estate).
 */
enum class GardenExpansionTier(val label: String, val minUnlockedPlots: Int) {
    STARTER("Starter Garden", 1),
    SMALL("Small Garden", 4),
    GROWING("Growing Grove", 5),
    DEVELOPED("Developed Orchard", 6),
    ADVANCED("Advanced Sanctuary", 7),
    MASTER("Master Botanical Estate", 9);

    companion object {
        fun fromUnlockedPlots(unlockedCount: Int): GardenExpansionTier = when {
            unlockedCount >= 9 -> MASTER
            unlockedCount >= 7 -> ADVANCED
            unlockedCount >= 6 -> DEVELOPED
            unlockedCount >= 5 -> GROWING
            unlockedCount >= 4 -> SMALL
            else -> STARTER
        }
    }
}

data class LevelProgressInfo(
    val level: Int,
    val rankTitle: String,
    val xpIntoLevel: Long,
    val xpForNextLevel: Long,
    val progressFraction: Float
)

/**
 * Long-term Level Progression Engine supporting Level 1 to Level 500+
 * so dedicated users never hit a premature Level 10 ceiling.
 */
object LevelProgression {

    fun xpRequiredForLevel(level: Int): Long = when {
        level <= 10 -> 150L
        level <= 25 -> 250L
        level <= 50 -> 400L
        level <= 100 -> 600L
        else -> 800L
    }

    fun rankTitleForLevel(level: Int): String = when {
        level >= 100 -> "Verdant Immortal"
        level >= 60 -> "Grand Arborist"
        level >= 35 -> "Botanical Sage"
        level >= 20 -> "Forest Guardian"
        level >= 12 -> "Master Botanist"
        level >= 6 -> "Canopy Tender"
        level >= 3 -> "Sprout Keeper"
        else -> "Seedling Starter"
    }

    fun fromXp(totalXp: Long): LevelProgressInfo {
        var remaining = totalXp.coerceAtLeast(0L)
        var level = 1
        while (level < 500) {
            val need = xpRequiredForLevel(level)
            if (remaining < need) {
                return LevelProgressInfo(
                    level = level,
                    rankTitle = rankTitleForLevel(level),
                    xpIntoLevel = remaining,
                    xpForNextLevel = need,
                    progressFraction = (remaining.toFloat() / need.toFloat()).coerceIn(0f, 1f)
                )
            }
            remaining -= need
            level++
        }
        return LevelProgressInfo(
            level = 500,
            rankTitle = rankTitleForLevel(500),
            xpIntoLevel = remaining,
            xpForNextLevel = xpRequiredForLevel(500),
            progressFraction = 1f
        )
    }
}

data class DailyRewardTier(
    val day: Int,
    val xp: Int,
    val drops: Int,
    val freezeTokens: Int = 0,
    val coins: Int = 0
)

val DAILY_REWARD_CYCLE = listOf(
    DailyRewardTier(day = 1, xp = 20, drops = 2),
    DailyRewardTier(day = 2, xp = 30, drops = 3),
    DailyRewardTier(day = 3, xp = 45, drops = 4),
    DailyRewardTier(day = 4, xp = 60, drops = 5, coins = 10),
    DailyRewardTier(day = 5, xp = 80, drops = 6, coins = 15),
    DailyRewardTier(day = 6, xp = 110, drops = 8, coins = 20),
    DailyRewardTier(day = 7, xp = 150, drops = 10, freezeTokens = 1, coins = 30),
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicUid: String = "",
    val displayName: String = "Verdant Grower",
    val displayNameChosen: Boolean = false,
    val email: String? = null,
    val phone: String? = null,
    val photoUrl: String? = null,
    val avatarIcon: String? = null,
    val sunlightXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val monthlyXp: Long = 0L,
    val waterDrops: Long = 5L,
    val gardenCoins: Long = 20L,
    val streakFreezes: Long = 1L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val dailyStudyGoalMinutes: Long = 180L,
    val totalStudyMinutes: Long = 0L,
    val lastCheckInDate: String = "",
    val checkInCycleDay: Long = 0L,
    val lastActiveDate: String = "",
    val activeDayCount: Long = 0L,
    val lastActiveDayDate: String = "",
    val claimedActiveDays: List<Long> = emptyList(),
    val totalCompletedActivities: Long = 0L,
    val selectedSound: String = NotificationSound.MARIMBA.name,
    val soundEnabled: Boolean = true,
    val habitRemindersEnabled: Boolean = true,
    val taskRemindersEnabled: Boolean = true,
    val calendarAlertsEnabled: Boolean = true,
    val pomodoroChimeEnabled: Boolean = true,
    val reflectionRemindersEnabled: Boolean = true,
    val goalDeadlinesEnabled: Boolean = true,
    val weeklyReportsEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String = "22:00",
    val quietHoursEnd: String = "07:00",
    val darkModeEnabled: Boolean = false,
    val accentTheme: String = AccentThemeOption.EMERALD.name,
    val fontScaleMode: String = FontScaleOption.DEFAULT.name,
    val compactLayout: Boolean = false,
    val languageCode: String = "en",
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val leaderboardPublic: Boolean = true,
    val unlockedSpecies: List<String> = listOf(TreeSpecies.MANGO.name),
    val unlockedDecorations: List<String> = emptyList(),
    val placedDecorations: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val levelInfo: LevelProgressInfo
        get() = LevelProgression.fromXp(sunlightXp)

    val gardenLevel: Int
        get() = levelInfo.level

    val badgeTitle: String
        get() = levelInfo.rankTitle
}

@Keep
@IgnoreExtraProperties
data class DailyTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val timeBlock: String = TimeBlock.MORNING.name,
    val dueTime: String = "09:00 AM",
    val dateKey: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false,
    val reminderEnabled: Boolean = true,
    val xpAwarded: Boolean = false,
    val goalId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Habit(
    @DocumentId val id: String = "",
    val title: String = "",
    val habitType: String = HabitType.BINARY.name,
    val targetCount: Long = 1L,
    val unit: String = "times",
    val scheduleType: String = HabitSchedule.DAILY.name,
    val scheduledDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val reminderTime: String = "07:00 AM",
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isScheduledOnIsoDay(isoDay: Int): Boolean {
        if (scheduleType == HabitSchedule.DAILY.name) return true
        return scheduledDays.any { it.toInt() == isoDay }
    }
}

@Keep
@IgnoreExtraProperties
data class HabitLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val entries: Map<String, Long> = emptyMap(),
    val rewardedHabitIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val dateKey: String = "",
    val startMinutes: Long = 540L,
    val endMinutes: Long = 600L,
    val colorCategory: String = EventColor.SKY.name,
    val recurrence: String = EventRecurrence.NONE.name,
    val reminderOffsetMinutes: Long = 15L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val subject: String = "",
    val subjectId: String = "",
    val topicId: String = "",
    val topicTitle: String = "",
    val mode: String = StudyMode.POMODORO.name,
    val durationMinutes: Long = 25L,
    val breakMinutes: Long = 0L,
    val xpEarned: Long = 25L,
    val dateKey: String = "",
    val startHour: Long = 9L,
    val timeRangeLabel: String = "",
    val notes: String = "",
    val status: String = "COMPLETED",
    val startedAtEpochMs: Long = 0L,
    val endedAtEpochMs: Long = 0L,
    val sessionToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GardenPlot(
    @DocumentId val id: String = "",
    val plotIndex: Long = 0L,
    val unlocked: Boolean = false,
    val species: String = TreeSpecies.EMPTY.name,
    val treeXp: Long = 0L,
    val lastWateredDate: String = "",
    val lastHarvestDate: String = "",
    val harvestCount: Long = 0L,
    val history: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val treeSpecies: TreeSpecies get() = TreeSpecies.fromRaw(species)
    val stage: TreeStage get() = TreeStage.fromXp(treeXp)
    val treeLevel: Int get() = ((treeXp / 100L) + 1L).toInt().coerceAtLeast(1)
    val canHarvestToday: Boolean
        get() = species != TreeSpecies.EMPTY.name &&
            (stage == TreeStage.BLOOMING || stage == TreeStage.FRUIT_BEARING) &&
            lastHarvestDate != DateUtils.todayDateKey()

    fun needsWater(todayKey: String = DateUtils.todayDateKey()): Boolean {
        if (species == TreeSpecies.EMPTY.name) return false
        if (lastWateredDate.isBlank()) return true
        return DateUtils.daysBetween(lastWateredDate, todayKey) >= 2
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicUid: String = "",
    val displayName: String = "Verdant Grower",
    val photoUrl: String? = null,
    val avatarIcon: String? = null,
    val gardenLevel: Long = 1L,
    val badge: String = "Seedling Starter",
    val weeklyXp: Long = 0L,
    val monthlyXp: Long = 0L,
    val allTimeXp: Long = 0L,
    val studyMinutes: Long = 0L,
    val habitConsistency: Long = 0L,
    val longestStreak: Long = 0L,
    val activeDayCount: Long = 0L,
    val totalCompletedActivities: Long = 0L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val txId: String = "",
    val currency: String = "XP",
    val delta: Long = 0L,
    val source: String = "",
    val description: String = "",
    val provisional: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyMissionRecord(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val claimedMissionIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Strictly non-PII Public Profile returned by exact 10-digit Public UID search.
 * Never exposes email, phone, journal, notes, private goals, or calendar events.
 */
@Keep
@IgnoreExtraProperties
data class PublicUidProfile(
    @DocumentId val id: String = "",
    val publicUid: String = "",
    val userId: String = "",
    val displayName: String = "Verdant Grower",
    val photoUrl: String? = null,
    val avatarIcon: String? = null,
    val gardenLevel: Long = 1L,
    val badge: String = "Seedling Starter",
    val allTimeXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val studyMinutes: Long = 0L,
    val habitConsistency: Long = 0L,
    val longestStreak: Long = 0L,
    val activeDayCount: Long = 0L,
    val totalCompletedActivities: Long = 0L,
    val achievementsCount: Long = 0L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

