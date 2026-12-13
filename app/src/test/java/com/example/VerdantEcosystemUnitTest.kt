package com.example

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test

class VerdantEcosystemUnitTest {

    @Test
    fun treeStage_coversAllSixStages() {
        assertEquals(TreeStage.SEED, TreeStage.fromXp(0))
        assertEquals(TreeStage.SPROUT, TreeStage.fromXp(50))
        assertEquals(TreeStage.SAPLING, TreeStage.fromXp(150))
        assertEquals(TreeStage.MATURE, TreeStage.fromXp(350))
        assertEquals(TreeStage.BLOOMING, TreeStage.fromXp(600))
        assertEquals(TreeStage.FRUIT_BEARING, TreeStage.fromXp(1000))
    }

    @Test
    fun growthMetrics_emptyDataProducesZeroScoresAndNoFabricatedInsights() {
        val scores = GrowthMetricsEngine.compute(
            timeframe = ReportTimeframe.D7,
            profile = null,
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            routines = emptyList(),
            studySessions = emptyList(),
            goals = emptyList(),
            skills = emptyList()
        )
        assertFalse(scores.hasAnyRecordedData)
        assertEquals(0, scores.overallGrowth)
        assertEquals(0, scores.dailyDiscipline)
        assertEquals(1, scores.insights.size)
        assertTrue(scores.insights.first().contains("Record tasks"))
    }

    @Test
    fun growthMetrics_computesEightPillarsAndRealInsights() {
        val today = DateUtils.todayDateKey()
        val yesterday = DateUtils.dateKeyOffset(-1)
        val profile = UserProfile(dailyStudyGoalMinutes = 60L, longestStreak = 8L)
        val tasks = listOf(
            DailyTask(id = "t1", title = "Read", timeBlock = TimeBlock.MORNING.name, dateKey = today, completed = true, goalId = "g1"),
            DailyTask(id = "t2", title = "Code", timeBlock = TimeBlock.MORNING.name, dateKey = today, completed = true, goalId = "g1"),
            DailyTask(id = "t3", title = "Walk", timeBlock = TimeBlock.EVENING.name, dateKey = today, completed = false)
        )
        val habits = listOf(Habit(id = "h1", title = "Daily Revision", targetCount = 1L, currentStreak = 6L, longestStreak = 6L))
        val habitLogs = listOf(HabitLog(dateKey = today, entries = mapOf("h1" to 1L)))
        val routines = listOf(Routine(id = "r1", name = "Morning Launch", completedDates = listOf(today)))
        val sessions = listOf(
            StudySession(subject = "Kotlin", durationMinutes = 90L, dateKey = today, startHour = 9L)
        )
        val goals = listOf(
            Goal(
                id = "g1",
                title = "Learn Compose",
                milestones = listOf(
                    GoalMilestone("m1", "Layouts", yesterday, completed = false),
                    GoalMilestone("m2", "State", today, completed = true)
                )
            )
        )
        val skills = listOf(
            Skill(
                id = "s1",
                name = "Kotlin",
                learningMinutes = 120L,
                practiceCount = 3L,
                projects = listOf("Verdant"),
                milestones = listOf(SkillMilestone("sm1", "Coroutines", completed = true))
            )
        )

        val scores = GrowthMetricsEngine.compute(
            timeframe = ReportTimeframe.D7,
            profile = profile,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            routines = routines,
            studySessions = sessions,
            goals = goals,
            skills = skills,
            todayKey = today
        )

        assertTrue(scores.hasAnyRecordedData)
        assertTrue(scores.overallGrowth > 0)
        assertEquals(67, scores.taskCompletion)
        assertTrue(scores.skillDevelopment >= 100)
        assertTrue(scores.insights.any { it.contains("morning", ignoreCase = true) })
        assertTrue(scores.insights.any { it.contains("Daily Revision") })
        assertTrue(scores.insights.any { it.contains("overdue milestone") })
    }

    @Test
    fun evaluateAchievements_detectsUnlockedAndClaimedCorrectly() {
        val profile = UserProfile(longestStreak = 7L, totalStudyMinutes = 650L)
        val tasks = listOf(DailyTask(id = "1", title = "T1", completed = true))
        val goals = listOf(Goal(id = "g1", title = "G1", completed = true))
        val plots = listOf(GardenPlot(plotIndex = 4L, species = TreeSpecies.MANGO.name, treeXp = 1050L))
        val claimed = listOf(AchievementRecord(id = "first_task", achievementId = "first_task"))

        val evaluated = GrowthMetricsEngine.evaluateAchievements(
            profile = profile,
            tasks = tasks,
            habits = emptyList(),
            studySessions = listOf(StudySession(subject = "Math", durationMinutes = 30L)),
            goals = goals,
            skills = emptyList(),
            gardenPlots = plots,
            claimedRecords = claimed
        )

        val firstTask = evaluated.first { it.definition.id == "first_task" }
        assertTrue(firstTask.isClaimed)
        assertTrue(firstTask.isUnlocked)

        val study10h = evaluated.first { it.definition.id == "study_10h" }
        assertTrue(study10h.isUnlocked)
        assertFalse(study10h.isClaimed)

        val gardenAch = evaluated.first { it.definition.id == "blooming_garden" }
        assertTrue(gardenAch.isUnlocked)
    }

    @Test
    fun reportExportEngine_csvEscapesQuotesAndCommas() {
        val sessions = listOf(
            StudySession(
                subject = "History, \"Modern\"",
                mode = StudyMode.CUSTOM.name,
                durationMinutes = 45L,
                breakMinutes = 5L,
                xpEarned = 36L,
                dateKey = "2026-12-12",
                timeRangeLabel = "09:00 – 09:45",
                notes = "Good focus"
            )
        )
        val csv = ReportExportEngine.buildStudyCsv(sessions)
        assertTrue(csv.startsWith("Date,Subject,Mode,DurationMinutes"))
        assertTrue(csv.contains("\"History, \"\"Modern\"\"\""))
        assertTrue(csv.contains(",45,5,36,"))
    }

    // --- VERDANT 2.0 ENGINE TESTS ---

    @Test
    fun activeDayEngine_distinctDaysNeverResetOrSkipAndBlockClockRollback() {
        // Day 1: Monday
        val mon = ActiveDayEngine.evaluateAppOpen(0, "", "2026-12-07")
        assertEquals(1, mon.newActiveDayCount)
        assertTrue(mon.advancedToday)
        assertFalse(mon.clockTamperDetected)

        // Same day re-open Monday: stays Day 1
        val monAgain = ActiveDayEngine.evaluateAppOpen(1, "2026-12-07", "2026-12-07")
        assertEquals(1, monAgain.newActiveDayCount)
        assertFalse(monAgain.advancedToday)
        assertFalse(monAgain.clockTamperDetected)

        // Skip Tuesday & Wednesday, return Thursday -> advances to Day 2 (NOT Day 4, NEVER resets)
        val thu = ActiveDayEngine.evaluateAppOpen(1, "2026-12-07", "2026-12-10")
        assertEquals(2, thu.newActiveDayCount)
        assertTrue(thu.advancedToday)
        assertFalse(thu.clockTamperDetected)

        // Return 30 days later -> advances to Day 3 cleanly
        val monthLater = ActiveDayEngine.evaluateAppOpen(2, "2026-12-10", "2027-01-09")
        assertEquals(3, monthLater.newActiveDayCount)
        assertTrue(monthLater.advancedToday)

        // Backward clock tampering -> blocked and does NOT advance
        val rollback = ActiveDayEngine.evaluateAppOpen(3, "2027-01-09", "2027-01-05")
        assertEquals(3, rollback.newActiveDayCount)
        assertFalse(rollback.advancedToday)
        assertTrue(rollback.clockTamperDetected)

        // Claim eligibility: Day 2 eligible, Day 1 duplicate blocked, Day 4 future blocked
        assertTrue(ActiveDayEngine.canClaimDay(2, activeDayCount = 3, claimedDays = setOf(1)) is ActiveDayClaimEligibility.Eligible)
        assertTrue(ActiveDayEngine.canClaimDay(1, activeDayCount = 3, claimedDays = setOf(1)) is ActiveDayClaimEligibility.Blocked)
        assertTrue(ActiveDayEngine.canClaimDay(4, activeDayCount = 3, claimedDays = setOf(1)) is ActiveDayClaimEligibility.Blocked)
        assertTrue(ActiveDayEngine.canClaimDay(0, activeDayCount = 3, claimedDays = emptySet()) is ActiveDayClaimEligibility.Blocked)
    }

    @Test
    fun activeDayCatalog_hasAll365DistinctDaysWithPositiveRewards() {
        val entries = ActiveDayCatalog.entries
        assertEquals(365, entries.size)
        assertEquals((1..365).toList(), entries.map { it.dayNumber })
        assertTrue(entries.all { it.xp > 0 && it.coins > 0 && it.title.isNotBlank() })
        val grand365 = ActiveDayCatalog.getReward(365)
        assertEquals(RewardRarity.LEGENDARY, grand365.rarity)
        assertEquals("GRAND 365", grand365.milestoneTag)
    }

    @Test
    fun dailyMissionsEngine_neverAutoCompletesAndVerifiesRealConditions() {
        val today = "2026-12-13"
        // Empty user activity -> zero missions claimable
        val emptyMissions = DailyMissionsEngine.evaluateMissions(
            todayDateKey = today,
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            studySessions = emptyList(),
            journalEntries = emptyList(),
            claimedMissionIds = emptySet()
        )
        assertEquals(5, emptyMissions.size)
        assertTrue(emptyMissions.none { it.isConditionMet })
        assertTrue(emptyMissions.none { it.canClaim })

        // Real completed task + 2 habits + 1 focus session + journal -> all 5 met, claimed ones blocked
        val completedMissions = DailyMissionsEngine.evaluateMissions(
            todayDateKey = today,
            tasks = listOf(DailyTask(id = "t1", title = "Study", dateKey = today, completed = true)),
            habits = listOf(
                Habit(id = "h1", title = "Read", targetCount = 1L),
                Habit(id = "h2", title = "Hydrate", targetCount = 8L),
                Habit(id = "h3", title = "Old Archived", targetCount = 1L, archived = true)
            ),
            habitLogs = listOf(HabitLog(dateKey = today, entries = mapOf("h1" to 1L, "h2" to 8L, "h3" to 1L))),
            studySessions = listOf(StudySession(subject = "DSA", durationMinutes = 25L, dateKey = today)),
            journalEntries = listOf(JournalEntry(dateKey = today, reflection = "Great focus")),
            claimedMissionIds = setOf("m_finish_1_task")
        )
        val taskMission = completedMissions.first { it.id == "m_finish_1_task" }
        assertTrue(taskMission.isConditionMet)
        assertTrue(taskMission.isClaimed)
        assertFalse(taskMission.canClaim)

        val focusMission = completedMissions.first { it.id == "m_focus_session" }
        assertTrue(focusMission.canClaim)
        assertEquals(4, completedMissions.count { it.canClaim })
    }

    @Test
    fun levelProgression_scalesBeyondLevel10UpTo500() {
        val lv1 = LevelProgression.fromXp(0L)
        assertEquals(1, lv1.level)

        val lv15 = LevelProgression.fromXp(2_800L)
        assertTrue("Expected level > 10, got ${lv15.level}", lv15.level > 10)

        val lv100Plus = LevelProgression.fromXp(50_000L)
        assertTrue("Expected level >= 90, got ${lv100Plus.level}", lv100Plus.level >= 90)

        val lvCap = LevelProgression.fromXp(5_000_000L)
        assertEquals(500, lvCap.level)
        assertEquals("Verdant Immortal", lvCap.rankTitle)

        assertEquals(GardenExpansionTier.STARTER, GardenExpansionTier.fromUnlockedPlots(1))
        assertEquals(GardenExpansionTier.SMALL, GardenExpansionTier.fromUnlockedPlots(4))
        assertEquals(GardenExpansionTier.MASTER, GardenExpansionTier.fromUnlockedPlots(9))
    }

    @Test
    fun publicUidGenerator_producesValid10DigitNumericNonZeroStartUids() {
        val generated = (1..200).map { PublicUidGenerator.generate10DigitUid() }
        assertTrue(generated.all { PublicUidGenerator.isValid10DigitUid(it) })
        assertTrue(generated.all { it.length == 10 && it.first() in '1'..'9' })
        assertTrue(generated.toSet().size >= 198) // Cryptographically random uniqueness

        assertFalse(PublicUidGenerator.isValid10DigitUid("123456789"))
        assertFalse(PublicUidGenerator.isValid10DigitUid("12345678901"))
        assertFalse(PublicUidGenerator.isValid10DigitUid("12345abcde"))
        assertEquals("4829105736", PublicUidGenerator.sanitizeInput("4829-105 736abc"))
    }

    @Test
    fun syncPolicy_backoffAndTruthfulStates() {
        assertEquals(2_000L, SyncPolicy.retryDelayMs(1))
        assertEquals(4_000L, SyncPolicy.retryDelayMs(2))
        assertEquals(8_000L, SyncPolicy.retryDelayMs(3))
        assertEquals(16_000L, SyncPolicy.retryDelayMs(4))
        assertEquals(32_000L, SyncPolicy.retryDelayMs(5))

        assertEquals(SyncState.LOCAL_ONLY, SyncPolicy.deriveState(true, false, false, 0, null))
        assertEquals(SyncState.WAITING_TO_SYNC, SyncPolicy.deriveState(false, false, false, 2, null))
        assertEquals(SyncState.OFFLINE, SyncPolicy.deriveState(false, false, false, 0, null))
        assertEquals(SyncState.SYNCING, SyncPolicy.deriveState(false, true, true, 1, null))
        assertEquals(SyncState.SYNC_FAILED, SyncPolicy.deriveState(false, true, false, 0, "timeout"))
        assertEquals(SyncState.SYNCED, SyncPolicy.deriveState(false, true, false, 0, null))
    }

    @Test
    fun supportConfig_usesWhatsAppHttpsChatOnlyAndNeverTelScheme() {
        val waUrl = SupportConfig.buildWhatsAppUrlString("Help with sync", "1.0")
        assertTrue(waUrl.startsWith("https://wa.me/"))
        assertFalse(waUrl.contains("tel:", ignoreCase = true))
        assertTrue(waUrl.contains("text="))
        assertTrue(SupportConfig.SUPPORT_EMAIL.contains("@"))
        assertTrue(SupportConfig.WHATSAPP_SUPPORT_NUMBER_INTL.all { it.isDigit() })
    }

    @Test
    fun updateChecker_comparesVersionsHonestlyWithoutFakeUpdates() {
        val manifestNewer = ReleaseManifest(
            latestVersionCode = 5,
            latestVersionName = "2.1.0",
            releaseNotes = "New botanical themes",
            officialStoreUrl = "https://play.google.com/store/apps/details?id=com.aistudio.verdant"
        )
        val resultNewer = UpdateChecker.compareVersions(1, "1.0", manifestNewer)
        assertTrue(resultNewer is UpdateCheckResult.UpdateAvailable)

        val manifestSame = ReleaseManifest(latestVersionCode = 1, latestVersionName = "1.0")
        val resultSame = UpdateChecker.compareVersions(1, "1.0", manifestSame)
        assertTrue(resultSame is UpdateCheckResult.UpToDate)

        // Non-HTTPS URLs are stripped for safety
        val unsafeManifest = ReleaseManifest(latestVersionCode = 2, latestVersionName = "1.1", officialStoreUrl = "http://evil.example/app.apk")
        val unsafeRes = UpdateChecker.compareVersions(1, "1.0", unsafeManifest) as UpdateCheckResult.UpdateAvailable
        assertEquals("", unsafeRes.officialStoreUrl)
    }
}
