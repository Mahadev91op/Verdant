package com.example

import com.example.data.*
import com.example.widget.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Production hardening, scalability, timezone, widget, and integrity test suite for Verdant 2.0.0.
 */
class VerdantProductionHardeningTest {

    @Test
    fun timezone_asiaKolkataMidnightBoundariesAndQuietHours() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        assertEquals("Asia/Kolkata", DateUtils.DEPLOYMENT_TIMEZONE_ID)

        // 2026-12-13 18:29:59 UTC == 2026-12-13 23:59:59 IST
        val beforeIstMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 13, 18, 29, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 2026-12-13 18:30:00 UTC == 2026-12-14 00:00:00 IST
        val atIstMidnight = beforeIstMidnight + 1_000L

        assertEquals("2026-12-13", DateUtils.dateKeyForEpochMs(beforeIstMidnight, ist))
        assertEquals("2026-12-14", DateUtils.dateKeyForEpochMs(atIstMidnight, ist))

        // Overnight quiet hours (22:00 to 07:00)
        assertTrue(DateUtils.isWithinQuietHours("22:00", "07:00", nowMinutes = 23 * 60 + 30))
        assertTrue(DateUtils.isWithinQuietHours("22:00", "07:00", nowMinutes = 6 * 60 + 45))
        assertFalse(DateUtils.isWithinQuietHours("22:00", "07:00", nowMinutes = 14 * 60))
    }

    @Test
    fun activeDay365_requiresQualifyingActivityAndSurvivesFullYear() {
        // Mere app open without qualifying activity does NOT advance day count
        val noActivity = ActiveDayEngine.evaluateQualifyingActivity(
            currentActiveDayCount = 5,
            lastActiveDayDate = "2026-12-10",
            todayDateKey = "2026-12-13",
            hasQualifyingActivity = false
        )
        assertEquals(5, noActivity.newActiveDayCount)
        assertFalse(noActivity.advancedToday)

        // First qualifying activity on a new IST date advances by exactly +1
        val withActivity = ActiveDayEngine.evaluateQualifyingActivity(
            currentActiveDayCount = 5,
            lastActiveDayDate = "2026-12-10",
            todayDateKey = "2026-12-13",
            hasQualifyingActivity = true
        )
        assertEquals(6, withActivity.newActiveDayCount)
        assertTrue(withActivity.advancedToday)

        // Second activity on the exact same IST date does NOT increment again
        val secondActivitySameDay = ActiveDayEngine.evaluateQualifyingActivity(
            currentActiveDayCount = 6,
            lastActiveDayDate = "2026-12-13",
            todayDateKey = "2026-12-13",
            hasQualifyingActivity = true
        )
        assertEquals(6, secondActivitySameDay.newActiveDayCount)
        assertFalse(secondActivitySameDay.advancedToday)

        // Full 365 active-day progression cap check
        val day365 = ActiveDayEngine.evaluateQualifyingActivity(364, "2027-12-12", "2027-12-13", true)
        assertEquals(365, day365.newActiveDayCount)
        assertTrue(day365.advancedToday)

        val past365 = ActiveDayEngine.evaluateQualifyingActivity(365, "2027-12-13", "2027-12-14", true)
        assertEquals(365, past365.newActiveDayCount)
        assertFalse(past365.advancedToday)
    }

    @Test
    fun gardenScalability_2500ItemsViewportCullingAndSectionPagination() {
        // Simulate a multi-year garden with 2,500 historical trees & decorations
        val items = (0 until 2500).map { i ->
            GardenSpatialItem(
                id = "garden_item_$i",
                sectionIndex = i / 9,
                gridX = (i % 50).toFloat(),
                gridY = (i / 50).toFloat(),
                species = if (i % 4 == 0) TreeSpecies.BANYAN.name else TreeSpecies.MANGO.name,
                treeXp = (i * 15L) % 1000L,
                isDecoration = i % 5 == 0
            )
        }

        val startNs = System.nanoTime()
        val visible = GardenViewportEngine.visibleItemsInViewport(
            allItems = items,
            viewport = GardenViewportBounds(minX = 10f, maxX = 15f, minY = 10f, maxY = 15f),
            maxDrawNodes = 64
        )
        val page = GardenViewportEngine.getSectionPage(items, sectionIndex = 120, sectionSize = 9)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        assertTrue("Visible slice should be bounded <= 64, got ${visible.size}", visible.size in 1..64)
        assertEquals(9, page.items.size)
        assertEquals(2500, page.totalItemsInGarden)
        assertTrue("Viewport culling took ${elapsedMs}ms (expected < 100ms)", elapsedMs < 100.0)
        println("BENCHMARK_GARDEN_2500: visible=${visible.size}, sections=${page.totalSections}, timeMs=${"%.2f".format(elapsedMs)}")
    }

    @Test
    fun leaderboardLoad_1200UsersDeduplicationTieHandlingAnd100ConcurrentReads() {
        val entries = buildList {
            // 1,200 registered users + 50 hidden + 20 duplicate records + deliberate ties
            for (i in 1..1200) {
                val xp = when (i) {
                    1 -> 50_000L
                    2, 3 -> 40_000L // Exact tie for rank 2!
                    4 -> 35_000L // Must be rank 4!
                    else -> ((i * 97) % 30_000).toLong()
                }
                add(
                    LeaderboardEntry(
                        id = "u_$i",
                        userId = "u_$i",
                        displayName = "Grower $i",
                        weeklyXp = xp,
                        allTimeXp = xp,
                        activeDayCount = (i % 365).toLong(),
                        publicVisible = i <= 1150
                    )
                )
            }
            // Inject 20 stale duplicate rows for existing users
            for (i in 1..20) {
                add(LeaderboardEntry(id = "dup_$i", userId = "u_$i", displayName = "Stale $i", weeklyXp = 10L, allTimeXp = 10L, publicVisible = true))
            }
        }

        // Measure 100 simulated concurrent pagination queries (P50 / P95 / P99)
        val latenciesMs = DoubleArray(100)
        for (req in 0 until 100) {
            val t0 = System.nanoTime()
            val page = LeaderboardRankingEngine.rankAndPaginate(entries, { it.weeklyXp }, page = req % 10, pageSize = 25)
            latenciesMs[req] = (System.nanoTime() - t0) / 1_000_000.0
            assertEquals(25, page.size)
        }
        latenciesMs.sort()
        val p50 = latenciesMs[49]
        val p95 = latenciesMs[94]
        val p99 = latenciesMs[98]

        val topPage = LeaderboardRankingEngine.rankAndPaginate(entries, { it.weeklyXp }, page = 0, pageSize = 10)
        assertEquals(1, topPage[0].rank)
        assertEquals("u_1", topPage[0].entry.userId)
        assertEquals(2, topPage[1].rank)
        assertEquals(2, topPage[2].rank)
        assertEquals(4, topPage[3].rank)
        assertEquals(10, topPage.map { it.entry.userId }.distinct().size)

        println("BENCHMARK_LEADERBOARD_1200x100: p50=${"%.2f".format(p50)}ms, p95=${"%.2f".format(p95)}ms, p99=${"%.2f".format(p99)}ms")
        assertTrue("P99 latency too high: ${p99}ms", p99 < 250.0)
    }

    @Test
    fun longHistory5Years_1825DaysAnalyticsAndMissionsDoNotCrash() {
        val today = "2026-12-13"
        val dayKeys = (0 until 1825).map { offset ->
            val cal = DateUtils.parseDateKey(today)
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            DateUtils.formatDateKey(cal)
        }
        val tasks = dayKeys.mapIndexed { idx, key ->
            DailyTask(id = "t_$idx", title = "Task $idx", dateKey = key, completed = idx % 3 != 0)
        }
        val habits = listOf(Habit(id = "h1", title = "Read Daily", targetCount = 1L, currentStreak = 120L, longestStreak = 365L))
        val habitLogs = dayKeys.map { key -> HabitLog(dateKey = key, entries = mapOf("h1" to 1L)) }
        val sessions = dayKeys.mapIndexed { idx, key ->
            StudySession(id = "s_$idx", subject = "Systems", durationMinutes = 30L, dateKey = key, startHour = 8L)
        }

        val t0 = System.nanoTime()
        val metrics = GrowthMetricsEngine.compute(
            timeframe = ReportTimeframe.ALL,
            profile = UserProfile(dailyStudyGoalMinutes = 30L, longestStreak = 365L, activeDayCount = 365L),
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            routines = emptyList(),
            studySessions = sessions,
            goals = emptyList(),
            skills = emptyList(),
            todayKey = today
        )
        val missions = DailyMissionsEngine.evaluateMissions(
            todayDateKey = today,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            studySessions = sessions,
            journalEntries = emptyList(),
            claimedMissionIds = emptySet()
        )
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0

        assertTrue(metrics.hasAnyRecordedData)
        assertTrue(metrics.overallGrowth in 0..100)
        assertEquals(5, missions.size)
        println("BENCHMARK_5YEAR_1825DAYS: score=${metrics.overallGrowth}, timeMs=${"%.2f".format(elapsedMs)}")
        assertTrue("5-year analytics took ${elapsedMs}ms", elapsedMs < 1_500.0)
    }

    @Test
    fun nativeWidgets_all30ConceptsAnd10StylesRenderAndRespectSignOutPrivacy() {
        assertEquals(30, WidgetConcept.entries.size)
        assertEquals(10, WidgetVisualStyle.entries.size)

        val signedInSnapshot = WidgetSnapshot(
            isAuthenticated = true,
            todayDateKey = "2026-12-13",
            displayName = "PrivateNameSecret",
            completedTasksToday = 3,
            totalTasksToday = 5,
            nextTaskId = "task_99",
            nextTaskTitle = "PrivateTaskSecret",
            nextTaskDueTime = "05:00 PM",
            completedHabitsToday = 2,
            scheduledHabitsToday = 3,
            nextHabitId = "habit_7",
            nextHabitTitle = "PrivateHabitSecret",
            focusMinutesToday = 75,
            focusGoalMinutes = 120,
            focusSessionsToday = 3,
            currentStreak = 14,
            longestStreak = 42,
            activeDayCount = 88,
            claimedActiveDaysCount = 80,
            sunlightXp = 4200L,
            gardenCoins = 310L,
            waterDrops = 24L,
            activeGoalsCount = 3,
            topGoalTitle = "Finish Kotlin Mastery",
            topGoalProgressPct = 65,
            weeklyProgressPct = 78,
            monthlyProgressPct = 72,
            productivityScore = 81,
            nextEventTitle = "Study Group",
            nextEventTime = "06:30 PM",
            completedRoutinesToday = 1,
            totalRoutinesToday = 2,
            activeTreeSpecies = TreeSpecies.BANYAN.name,
            activeTreeXp = 620L,
            unlockedPlotsCount = 6,
            journalLoggedToday = true
        )

        val signedOutSnapshot = WidgetSnapshot(isAuthenticated = false, isLocalOnlyMode = false)

        // Verify all 250 (25 concepts x 10 styles) combinations
        for (concept in WidgetConcept.entries) {
            for (style in WidgetVisualStyle.entries) {
                val live = WidgetContentRenderer.render(concept, style, signedInSnapshot)
                assertTrue(live.title.isNotBlank())
                assertTrue(live.headlineValue.isNotBlank())
                assertTrue(live.progressPercent in 0..100)

                // Signed-out privacy verification: NEVER leak private titles/names/XP
                val locked = WidgetContentRenderer.render(concept, style, signedOutSnapshot)
                val combined = "${locked.title} ${locked.subtitle} ${locked.detailLine1} ${locked.detailLine2}"
                assertEquals("Sign In", locked.headlineValue)
                assertFalse(combined.contains("PrivateNameSecret"))
                assertFalse(combined.contains("PrivateTaskSecret"))
                assertFalse(combined.contains("PrivateHabitSecret"))
                assertFalse(combined.contains("Finish Kotlin Mastery"))
                assertEquals(0, locked.progressPercent)
            }
        }
    }

    @Test
    fun updateChecker_sha256IntegrityVerificationAndMinimumVersionCheck() {
        val payload = "Verdant-2.0.0-TestPayload".toByteArray()
        val digest = UpdateChecker.computeSha256Hex(payload)
        assertEquals(64, digest.length)
        assertTrue(UpdateChecker.verifySha256(payload, digest))
        assertFalse(UpdateChecker.verifySha256("Tampered".toByteArray(), digest))
        assertFalse(UpdateChecker.verifySha256(payload, "not-a-valid-sha256"))

        val forcedManifest = ReleaseManifest(
            latestVersionCode = 5,
            latestVersionName = "2.5.0",
            releaseNotes = "Security & widget patch",
            officialStoreUrl = "https://releases.devsamp.com/verdant-2.5.0.apk",
            releaseDate = "2026-12-20",
            fileSizeBytes = 18_874_368L,
            sha256Checksum = digest,
            minSupportedVersionCode = 3
        )
        val res = UpdateChecker.compareVersions(2, "2.0.0", forcedManifest) as UpdateCheckResult.UpdateAvailable
        assertTrue(res.requiresUpdate)
        assertEquals("18.0 MB", res.fileSizeLabel)
        assertEquals("2026-12-20", res.releaseDate)
        assertEquals(digest, res.sha256Checksum)
    }

    @Test
    fun personalizedStudy_zeroHardcodedDefaults_analyticsAndOwnerIsolation() {
        val timerDefault = com.example.ui.viewmodel.StudyTimerState()
        assertEquals("", timerDefault.subject)
        assertEquals("", timerDefault.subjectId)

        val emptySnap = StudyAnalyticsEngine.compute(
            subjects = emptyList(),
            topics = emptyList(),
            sessions = emptyList(),
            goals = emptyList(),
            startDateKey = "2026-12-01",
            endDateKey = "2026-12-13",
            todayKey = "2026-12-13"
        )
        assertFalse(emptySnap.hasSufficientData)
        assertEquals(0L, emptySnap.totalMinutes)
        assertEquals(0, emptySnap.consistencyPercent)

        val subjA = StudySubject(id = "s_a1", ownerUserId = "userA", title = "Physics")
        val subjB = StudySubject(id = "s_b1", ownerUserId = "userB", title = "Accounting")
        assertNotEquals(subjA.ownerUserId, subjB.ownerUserId)

        val topicsA = listOf(
            StudyTopic(id = "t1", ownerUserId = "userA", subjectId = "s_a1", kind = StudyTopicKind.CHAPTER.name, title = "Mechanics", status = "COMPLETED"),
            StudyTopic(id = "t2", ownerUserId = "userA", subjectId = "s_a1", kind = StudyTopicKind.TOPIC.name, title = "Kinematics", status = "PENDING")
        )
        val sessionsA = listOf(
            StudySession(id = "ss1", ownerUserId = "userA", subjectId = "s_a1", subject = "Physics", durationMinutes = 45, status = "COMPLETED", dateKey = "2026-12-13"),
            StudySession(id = "ss2", ownerUserId = "userA", subjectId = "s_a1", subject = "Physics", durationMinutes = 30, status = "CANCELLED", dateKey = "2026-12-13")
        )
        val goalsA = listOf(
            StudyGoal(id = "g1", ownerUserId = "userA", subjectId = "s_a1", title = "Finish Mechanics", target = 1, currentProgress = 1, unit = StudyGoalUnit.CHAPTERS.name, status = "COMPLETED")
        )

        val snapA = StudyAnalyticsEngine.compute(
            subjects = listOf(subjA),
            topics = topicsA,
            sessions = sessionsA,
            goals = goalsA,
            startDateKey = "2026-12-07",
            endDateKey = "2026-12-13",
            todayKey = "2026-12-13"
        )
        assertTrue(snapA.hasSufficientData)
        assertEquals(45L, snapA.totalMinutes) // Cancelled 30m session excluded
        assertEquals(1, snapA.completedSessionCount)
        assertEquals(1, snapA.interruptedSessionCount)
        assertEquals(1, snapA.completedChaptersCount)
        assertEquals(1, snapA.completedGoalsCount)
        assertEquals(listOf("Physics" to 45L), snapA.subjectMinutes)
    }
}
