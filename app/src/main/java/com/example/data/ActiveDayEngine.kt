package com.example.data

enum class RewardRarity(val label: String) {
    COMMON("Common"),
    UNCOMMON("Uncommon"),
    RARE("Rare"),
    EPIC("Epic"),
    LEGENDARY("Legendary")
}

enum class ActiveDayRewardCategory(val label: String) {
    XP_BOOST("Sunlight XP"),
    COINS_PACK("Garden Coins"),
    WATER_RESERVE("Water Drops"),
    BADGE("Milestone Badge"),
    GARDEN_ITEM("Garden Unlock")
}

data class ActiveDayReward(
    val dayNumber: Int,
    val tierName: String,
    val title: String,
    val description: String,
    val xp: Int,
    val coins: Int,
    val waterDrops: Int,
    val streakFreezes: Int = 0,
    val category: ActiveDayRewardCategory,
    val rarity: RewardRarity,
    val badgeName: String? = null,
    val milestoneTag: String? = null
)

data class ActiveDayEvaluation(
    val previousActiveDay: Int,
    val newActiveDayCount: Int,
    val advancedToday: Boolean,
    val clockTamperDetected: Boolean,
    val reason: String
)

sealed interface ActiveDayClaimEligibility {
    data object Eligible : ActiveDayClaimEligibility
    data class Blocked(val reason: String) : ActiveDayClaimEligibility
}

/**
 * Pure deterministic 365 Active-Day Progression Engine.
 *
 * Rules strictly enforced:
 * 1. Progress is based on ACTIVE DAYS (distinct local dates the user opens the app),
 *    NOT calendar-day streaks.
 * 2. Opening on Monday = Day 1. Skipping Tue & Wed and opening Thursday = Day 2 (never Day 4).
 * 3. Multiple opens on the same local date count once.
 * 4. Missing days NEVER reset lifetime Active-Day progression.
 * 5. Backward device clock tampering (today < lastActiveDayDate) is detected and blocked.
 * 6. Future days and already-claimed days cannot be claimed.
 */
object ActiveDayEngine {

    const val MAX_ACTIVE_DAYS = 365

    /**
     * Strict 365 Active-Day progression rule:
     * An active day advances by +1 ONLY when the user records at least one qualifying activity
     * (completed task, logged habit, focus session, routine, or journal entry) on a distinct Asia/Kolkata date.
     * Reopening the app or completing multiple activities on the same IST date never produces multiple days.
     */
    fun evaluateQualifyingActivity(
        currentActiveDayCount: Int,
        lastActiveDayDate: String,
        todayDateKey: String,
        hasQualifyingActivity: Boolean
    ): ActiveDayEvaluation {
        val clampedCurrent = currentActiveDayCount.coerceIn(0, MAX_ACTIVE_DAYS)
        if (!hasQualifyingActivity) {
            return ActiveDayEvaluation(
                previousActiveDay = clampedCurrent,
                newActiveDayCount = clampedCurrent,
                advancedToday = false,
                clockTamperDetected = false,
                reason = "Complete a task, habit, focus block, or reflection today to unlock your next Active Day."
            )
        }
        return evaluateAppOpen(
            currentActiveDayCount = clampedCurrent,
            lastActiveDayDate = lastActiveDayDate,
            todayDateKey = todayDateKey
        )
    }

    fun evaluateAppOpen(
        currentActiveDayCount: Int,
        lastActiveDayDate: String,
        todayDateKey: String
    ): ActiveDayEvaluation {
        val clampedCurrent = currentActiveDayCount.coerceIn(0, MAX_ACTIVE_DAYS)

        // Guard against backward device clock rollback
        if (lastActiveDayDate.isNotBlank() && todayDateKey < lastActiveDayDate) {
            return ActiveDayEvaluation(
                previousActiveDay = clampedCurrent,
                newActiveDayCount = clampedCurrent,
                advancedToday = false,
                clockTamperDetected = true,
                reason = "Device date appears earlier than your last active day ($lastActiveDayDate). Please restore automatic time to unlock new active days."
            )
        }

        // Same day re-open does not increment again
        if (lastActiveDayDate == todayDateKey) {
            val safeDay = clampedCurrent.coerceAtLeast(1)
            return ActiveDayEvaluation(
                previousActiveDay = safeDay,
                newActiveDayCount = safeDay,
                advancedToday = false,
                clockTamperDetected = false,
                reason = "Active Day $safeDay already recorded for $todayDateKey."
            )
        }

        // Distinct later local date -> increment by exactly 1 (never skips by calendar gap)
        val nextDay = (clampedCurrent + 1).coerceAtMost(MAX_ACTIVE_DAYS)
        val advanced = nextDay > clampedCurrent
        return ActiveDayEvaluation(
            previousActiveDay = clampedCurrent,
            newActiveDayCount = nextDay,
            advancedToday = advanced,
            clockTamperDetected = false,
            reason = if (advanced) "Welcome back! Unlocked Active Day $nextDay." else "You have reached Active Day 365!"
        )
    }

    fun canClaimDay(
        dayNumber: Int,
        activeDayCount: Int,
        claimedDays: Set<Int>
    ): ActiveDayClaimEligibility {
        if (dayNumber < 1 || dayNumber > MAX_ACTIVE_DAYS) {
            return ActiveDayClaimEligibility.Blocked("Invalid active day number.")
        }
        if (dayNumber > activeDayCount) {
            return ActiveDayClaimEligibility.Blocked("Reach Active Day $dayNumber to unlock this reward.")
        }
        if (claimedDays.contains(dayNumber)) {
            return ActiveDayClaimEligibility.Blocked("Active Day $dayNumber reward has already been claimed.")
        }
        return ActiveDayClaimEligibility.Eligible
    }

    /**
     * Generates a deterministic, idempotent ledger transaction ID for a claimed active day.
     */
    fun claimLedgerTxId(dayNumber: Int, currency: String): String =
        "active_day_${dayNumber}_${currency.lowercase()}"
}

/**
 * Data-driven, client-bundled 365-Day Reward Catalog.
 * Only claimed day numbers are persisted per user in Firestore (zero 365-doc duplication per user).
 */
object ActiveDayCatalog {

    val tierRanges: List<Pair<String, IntRange>> = listOf(
        "Days 1–7" to 1..7,
        "Days 8–30" to 8..30,
        "Days 31–60" to 31..60,
        "Days 61–90" to 61..90,
        "Days 91–180" to 91..180,
        "Days 181–270" to 181..270,
        "Days 271–365" to 271..365
    )

    private val milestoneTitles: Map<Int, Triple<String, String, String>> = mapOf(
        1 to Triple("First Seed Planted", "Welcome to your 365-Day Verdant journey.", "First Sprout"),
        3 to Triple("Early Momentum", "Three active days of showing up for yourself.", "Momentum Spark"),
        7 to Triple("First Week Complete", "Seven active days of steady botanical growth.", "7-Day Cultivator"),
        14 to Triple("Fortnight Focus", "Fourteen active days of deliberate progress.", "Fortnight Keeper"),
        21 to Triple("Habit Neural Path", "Twenty-one active days building lasting routines.", "Routine Architect"),
        30 to Triple("Monthly Mastery I", "Thirty active days of personal discipline!", "30-Day Botanist"),
        45 to Triple("Steady Canopy", "Forty-five active days of quiet consistency.", "Canopy Builder"),
        60 to Triple("Two-Month Discipline", "Sixty active days — your habits are taking deep root.", "60-Day Steward"),
        75 to Triple("Deep Roots Milestone", "Seventy-five active days of intentional focus.", "Root Master"),
        90 to Triple("Quarterly Mastery", "Ninety active days! A full season of personal growth.", "Season Guardian"),
        120 to Triple("Four-Month Grove", "One hundred twenty active days of continuous learning.", "Grove Sentinel"),
        150 to Triple("Five-Month Flourish", "One hundred fifty active days of blooming habits.", "Blossom Keeper"),
        180 to Triple("Half-Year Legend", "One hundred eighty active days — half a year of showing up!", "Half-Year Sage"),
        210 to Triple("Seven-Month Horizon", "Two hundred ten active days of resilient growth.", "Horizon Walker"),
        240 to Triple("Eight-Month Sanctuary", "Two hundred forty active days nurturing your craft.", "Sanctuary Elder"),
        270 to Triple("Three-Quarter Mastery", "Two hundred seventy active days of deep focus mastery!", "Deep Focus Master"),
        300 to Triple("300-Day Titan", "Three hundred active days! Extraordinary personal discipline.", "300-Day Luminary"),
        330 to Triple("Final Ascent", "Thirty-five active days from the grand 365 milestone.", "Summit Seeker"),
        365 to Triple("Grand 365-Day Milestone", "One full year of active personal growth in Verdant!", "Verdant Sovereign 365")
    )

    private val rotatingThemes = listOf(
        Pair("Morning Dew Boost", "Fresh sunlight XP and water drops to nourish your active tree."),
        Pair("Canopy Coin Pouch", "Bonus Garden Coins to unlock plots, species, and decorations."),
        Pair("Focused Flow Spark", "Steady energy boost for today's study blocks and tasks."),
        Pair("Root Strength Reserve", "Extra drops and XP rewarding your consistent return."),
        Pair("Botanical Craft Bonus", "A balanced blend of Sunlight XP and Garden Coins."),
        Pair("Deep Work Provision", "Fuel for your focus timer and skill-building sessions."),
        Pair("Weekly Rhythm Chest", "Milestone chest celebrating another 7 active days completed.")
    )

    val entries: List<ActiveDayReward> by lazy {
        (1..365).map { day -> buildRewardForDay(day) }
    }

    fun getReward(dayNumber: Int): ActiveDayReward =
        entries[(dayNumber - 1).coerceIn(0, entries.lastIndex)]

    private fun buildRewardForDay(day: Int): ActiveDayReward {
        val tierName = when (day) {
            in 1..7 -> "Onboarding Momentum"
            in 8..30 -> "Consistency Foundation"
            in 31..60 -> "Discipline Builder"
            in 61..90 -> "Quarterly Mastery"
            in 91..180 -> "Half-Year Growth"
            in 181..270 -> "Deep Focus Mastery"
            in 271..364 -> "Annual Ascent"
            else -> "Grand One-Year Milestone"
        }

        val tierScale = when (day) {
            in 1..7 -> 1.0
            in 8..30 -> 1.25
            in 31..60 -> 1.5
            in 61..90 -> 1.75
            in 91..180 -> 2.0
            in 181..270 -> 2.3
            in 271..364 -> 2.6
            else -> 5.0
        }

        val special = milestoneTitles[day]
        val isWeekly = day % 7 == 0
        val isGrand = day == 365

        val baseXp = when {
            isGrand -> 1000
            special != null -> (90 * tierScale).toInt()
            isWeekly -> (60 * tierScale).toInt()
            else -> (20 + (day % 7) * 5 + (tierScale * 8).toInt())
        }

        val baseCoins = when {
            isGrand -> 500
            special != null -> (40 * tierScale).toInt()
            isWeekly -> (20 * tierScale).toInt()
            day % 3 == 0 -> (10 * tierScale).toInt()
            else -> (5 * tierScale).toInt()
        }

        val drops = when {
            isGrand -> 50
            special != null -> 10
            isWeekly -> 6
            else -> 2 + (day % 3)
        }

        val freezes = when {
            isGrand -> 5
            day in setOf(7, 30, 60, 90, 180, 270, 300) -> 1
            else -> 0
        }

        val rarity = when {
            isGrand -> RewardRarity.LEGENDARY
            day in setOf(90, 180, 270, 300) -> RewardRarity.EPIC
            special != null -> RewardRarity.RARE
            isWeekly -> RewardRarity.UNCOMMON
            else -> RewardRarity.COMMON
        }

        val category = when {
            special != null -> ActiveDayRewardCategory.BADGE
            isWeekly -> ActiveDayRewardCategory.GARDEN_ITEM
            day % 3 == 0 -> ActiveDayRewardCategory.COINS_PACK
            day % 4 == 0 -> ActiveDayRewardCategory.WATER_RESERVE
            else -> ActiveDayRewardCategory.XP_BOOST
        }

        val theme = rotatingThemes[(day - 1) % rotatingThemes.size]
        val title = special?.first ?: if (isWeekly) "Week ${day / 7} Rhythm Chest" else "Day $day • ${theme.first}"
        val desc = special?.second ?: theme.second

        return ActiveDayReward(
            dayNumber = day,
            tierName = tierName,
            title = title,
            description = desc,
            xp = baseXp,
            coins = baseCoins,
            waterDrops = drops,
            streakFreezes = freezes,
            category = category,
            rarity = rarity,
            badgeName = special?.third,
            milestoneTag = when {
                isGrand -> "GRAND 365"
                special != null -> "MILESTONE"
                isWeekly -> "WEEK ${day / 7}"
                else -> null
            }
        )
    }
}
