package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VerdantRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    companion object {
        fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(persistentCacheSettings {})
                }
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun checkOwnership(expectedUserId: String): String {
        val uid = requireUserId()
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun tasksCol(uid: String) = userDoc(uid).collection("tasks")
    private fun habitsCol(uid: String) = userDoc(uid).collection("habits")
    private fun habitLogsCol(uid: String) = userDoc(uid).collection("habitLogs")
    private fun eventsCol(uid: String) = userDoc(uid).collection("events")
    private fun sessionsCol(uid: String) = userDoc(uid).collection("studySessions")
    private fun plotsCol(uid: String) = userDoc(uid).collection("gardenPlots")
    private fun ledgerCol(uid: String) = userDoc(uid).collection("ledger")
    private fun missionsCol(uid: String) = userDoc(uid).collection("missions")
    private fun leaderboardCol() = db.collection("leaderboard")
    private fun uidDirectoryCol() = db.collection("uidDirectory")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REALTIME SNAPSHOT OBSERVERS ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeTasks(userId: String, limitCount: Long = 250L): Flow<List<DailyTask>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/tasks"
        emitAll(
            tasksCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(DailyTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeHabits(userId: String, limitCount: Long = 100L): Flow<List<Habit>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/habits"
        emitAll(
            habitsCol(uid)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(Habit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeHabitLogs(userId: String, limitCount: Long = 180L): Flow<List<HabitLog>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/habitLogs"
        emitAll(
            habitLogsCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(HabitLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeEvents(userId: String, limitCount: Long = 250L): Flow<List<CalendarEvent>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/events"
        emitAll(
            eventsCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeStudySessions(userId: String, limitCount: Long = 365L): Flow<List<StudySession>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/studySessions"
        emitAll(
            sessionsCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeGardenPlots(userId: String): Flow<List<GardenPlot>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/gardenPlots"
        emitAll(
            plotsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(GardenPlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.plotIndex }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val uid = checkOwnership(userId)
        val path = "leaderboard"
        emitAll(
            leaderboardCol()
                .whereEqualTo("publicVisible", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    /**
     * Observes Firestore snapshot metadata to detect local offline writes waiting to flush to cloud.
     */
    fun observePendingWrites(userId: String): Flow<Boolean> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            userDoc(uid).snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.metadata.hasPendingWrites() }
                .catch { emit(false) }
        )
    }

    fun observeLedger(userId: String): Flow<List<LedgerTransaction>> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/ledger"
        emitAll(
            ledgerCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LedgerTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeMissionsForDate(userId: String, dateKey: String): Flow<DailyMissionRecord?> = flow {
        val uid = checkOwnership(userId)
        val path = "users/$uid/missions/$dateKey"
        emitAll(
            missionsCol(uid).document(dateKey).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DailyMissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun waitForPendingWrites(): Result<Unit> = try {
        db.waitForPendingWrites().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- BOOTSTRAP ON FIRST SIGN-IN ---

    suspend fun ensureUserInitialized(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = checkOwnership(userId)
            val safeName = displayName.trim().ifBlank { "Verdant Grower" }.take(60)
            val profileSnap = userDoc(uid).get().await()
            val today = DateUtils.todayDateKey()

            var assignedPublicUid = ""

            if (!profileSnap.exists()) {
                val profileMap = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("displayNameChosen", false)
                    if (!email.isNullOrBlank()) put("email", email.take(120))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("sunlightXp", 50L)
                    put("weeklyXp", 50L)
                    put("monthlyXp", 50L)
                    put("waterDrops", 6L)
                    put("gardenCoins", 25L)
                    put("streakFreezes", 2L)
                    put("currentStreak", 1L)
                    put("longestStreak", 1L)
                    put("dailyStudyGoalMinutes", 180L)
                    put("totalStudyMinutes", 0L)
                    put("lastCheckInDate", "")
                    put("checkInCycleDay", 0L)
                    put("lastActiveDate", today)
                    put("activeDayCount", 1L)
                    put("lastActiveDayDate", today)
                    put("claimedActiveDays", emptyList<Long>())
                    put("totalCompletedActivities", 0L)
                    put("selectedSound", NotificationSound.MARIMBA.name)
                    put("soundEnabled", true)
                    put("habitRemindersEnabled", true)
                    put("taskRemindersEnabled", true)
                    put("calendarAlertsEnabled", true)
                    put("pomodoroChimeEnabled", true)
                    put("reflectionRemindersEnabled", true)
                    put("goalDeadlinesEnabled", true)
                    put("weeklyReportsEnabled", true)
                    put("quietHoursEnabled", false)
                    put("quietHoursStart", "22:00")
                    put("quietHoursEnd", "07:00")
                    put("darkModeEnabled", false)
                    put("accentTheme", AccentThemeOption.EMERALD.name)
                    put("fontScaleMode", FontScaleOption.DEFAULT.name)
                    put("compactLayout", false)
                    put("languageCode", "en")
                    put("reducedMotion", false)
                    put("hapticsEnabled", true)
                    put("leaderboardPublic", true)
                    put("unlockedSpecies", listOf(TreeSpecies.MANGO.name))
                    put("unlockedDecorations", emptyList<String>())
                    put("placedDecorations", emptyList<String>())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userDoc(uid).set(profileMap).await()
            } else {
                val existing = profileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    assignedPublicUid = existing.publicUid
                    // Only initialize missing active-day baseline for legacy profiles;
                    // subsequent active days advance strictly on qualifying activity in Asia/Kolkata time.
                    if (existing.lastActiveDayDate.isBlank() && existing.activeDayCount <= 0L) {
                        userDoc(uid).update(
                            mapOf(
                                "activeDayCount" to 1L,
                                "lastActiveDayDate" to today,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // Ensure unique 10-digit random numeric Public UID exists & is registered in uidDirectory
            val currentProfile = userDoc(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (currentProfile != null && !PublicUidGenerator.isValid10DigitUid(currentProfile.publicUid)) {
                assignedPublicUid = allocateUniquePublicUid(uid, currentProfile) ?: ""
            } else if (currentProfile != null) {
                assignedPublicUid = currentProfile.publicUid
            }

            // Ensure leaderboard entry exists
            val lbSnap = leaderboardCol().document(uid).get().await()
            if (!lbSnap.exists()) {
                val lbMap = buildMap<String, Any> {
                    put("userId", uid)
                    if (PublicUidGenerator.isValid10DigitUid(assignedPublicUid)) put("publicUid", assignedPublicUid)
                    put("displayName", (currentProfile?.displayName ?: safeName).take(60))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("gardenLevel", (currentProfile?.gardenLevel ?: 1).toLong())
                    put("badge", currentProfile?.badgeTitle ?: "Seedling Starter")
                    put("weeklyXp", currentProfile?.weeklyXp ?: 50L)
                    put("monthlyXp", currentProfile?.monthlyXp ?: 50L)
                    put("allTimeXp", currentProfile?.sunlightXp ?: 50L)
                    put("studyMinutes", currentProfile?.totalStudyMinutes ?: 0L)
                    put("habitConsistency", 0L)
                    put("longestStreak", currentProfile?.longestStreak ?: 1L)
                    put("activeDayCount", (currentProfile?.activeDayCount ?: 1L).coerceIn(0L, 365L))
                    put("totalCompletedActivities", currentProfile?.totalCompletedActivities ?: 0L)
                    put("publicVisible", currentProfile?.leaderboardPublic ?: true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                leaderboardCol().document(uid).set(lbMap).await()
            } else if (PublicUidGenerator.isValid10DigitUid(assignedPublicUid)) {
                runCatching {
                    leaderboardCol().document(uid).update(
                        mapOf(
                            "publicUid" to assignedPublicUid,
                            "activeDayCount" to (currentProfile?.activeDayCount ?: 1L).coerceIn(0L, 365L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Ensure 3x3 garden plots exist (center plot starts with a Mango sprout!)
            val plotsSnap = plotsCol(uid).get().await()
            if (plotsSnap.isEmpty) {
                val batch = db.batch()
                for (i in 0 until 9) {
                    val isCenter = i == 4
                    val isStarterUnlocked = i == 4 || i == 1 || i == 5
                    val plotData = mapOf(
                        "plotIndex" to i.toLong(),
                        "unlocked" to isStarterUnlocked,
                        "species" to if (isCenter) TreeSpecies.MANGO.name else TreeSpecies.EMPTY.name,
                        "treeXp" to if (isCenter) 60L else 0L,
                        "lastWateredDate" to if (isCenter) today else "",
                        "lastHarvestDate" to "",
                        "harvestCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(plotsCol(uid).document("plot_$i"), plotData)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun allocateUniquePublicUid(uid: String, profile: UserProfile): String? {
        repeat(6) {
            val candidate = PublicUidGenerator.generate10DigitUid()
            val dirData = buildMap<String, Any> {
                put("publicUid", candidate)
                put("userId", uid)
                put("displayName", profile.displayName.ifBlank { "Verdant Grower" }.take(60))
                if (!profile.photoUrl.isNullOrBlank()) put("photoUrl", profile.photoUrl.take(500))
                if (!profile.avatarIcon.isNullOrBlank()) put("avatarIcon", profile.avatarIcon.take(30))
                put("gardenLevel", profile.gardenLevel.toLong())
                put("badge", profile.badgeTitle)
                put("allTimeXp", profile.sunlightXp)
                put("weeklyXp", profile.weeklyXp)
                put("studyMinutes", profile.totalStudyMinutes)
                put("habitConsistency", 0L)
                put("longestStreak", profile.longestStreak)
                put("activeDayCount", profile.activeDayCount.coerceIn(0L, 365L))
                put("totalCompletedActivities", profile.totalCompletedActivities)
                put("achievementsCount", 0L)
                put("publicVisible", profile.leaderboardPublic)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val created = runCatching {
                uidDirectoryCol().document(candidate).set(dirData).await()
                true
            }.getOrDefault(false)
            if (created) {
                userDoc(uid).update(
                    mapOf(
                        "publicUid" to candidate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return candidate
            }
        }
        return null
    }

    private suspend fun appendLedgerEntryIfAbsent(
        uid: String,
        txId: String,
        currency: String,
        delta: Long,
        source: String,
        description: String,
        provisional: Boolean = false
    ) {
        if (delta == 0L) return
        val safeTxId = txId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(120)
        if (safeTxId.isBlank()) return
        runCatching {
            val ref = ledgerCol(uid).document(safeTxId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "txId" to safeTxId,
                        "currency" to currency,
                        "delta" to delta.coerceIn(-100000L, 100000L),
                        "source" to source.take(60),
                        "description" to description.take(160),
                        "provisional" to provisional,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    // --- ATOMIC REWARD + LEADERBOARD SYNC ---

    private suspend fun awardCurrencyAndGrowTree(
        uid: String,
        xpDelta: Long,
        dropsDelta: Long,
        coinsDelta: Long = 0L,
        freezeDelta: Long = 0L,
        studyMinutesDelta: Long = 0L,
        activityIncrement: Long = 0L,
        activePlotId: String? = null,
        ledgerTxPrefix: String? = null,
        ledgerSource: String = "ACTIVITY",
        ledgerDescription: String = "Verdant activity reward",
        provisional: Boolean = false
    ) {
        val today = DateUtils.todayDateKey()
        val profileRef = userDoc(uid)
        val snap = profileRef.get().await()
        val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return

        var newStreak = profile.currentStreak
        var newLongest = profile.longestStreak
        if (profile.lastActiveDate != today) {
            val gap = DateUtils.daysBetween(profile.lastActiveDate, today)
            newStreak = when {
                profile.lastActiveDate.isBlank() -> 1L
                gap == 1 -> profile.currentStreak + 1L
                gap == 2 && profile.streakFreezes > 0L -> profile.currentStreak + 1L
                else -> 1L
            }
            if (newStreak > newLongest) newLongest = newStreak
        }

        // Advance 365 Active-Day counter ONLY when a qualifying activity is recorded on a new Asia/Kolkata date
        var projectedActiveDay = profile.activeDayCount.coerceIn(0L, 365L)
        val activeDayEval = if (activityIncrement > 0L) {
            ActiveDayEngine.evaluateQualifyingActivity(
                currentActiveDayCount = profile.activeDayCount.toInt(),
                lastActiveDayDate = profile.lastActiveDayDate,
                todayDateKey = today,
                hasQualifyingActivity = true
            )
        } else null

        val updates = mutableMapOf<String, Any>(
            "sunlightXp" to FieldValue.increment(xpDelta),
            "weeklyXp" to FieldValue.increment(xpDelta),
            "monthlyXp" to FieldValue.increment(xpDelta),
            "waterDrops" to FieldValue.increment(dropsDelta),
            "gardenCoins" to FieldValue.increment(coinsDelta),
            "streakFreezes" to FieldValue.increment(freezeDelta),
            "totalStudyMinutes" to FieldValue.increment(studyMinutesDelta),
            "totalCompletedActivities" to FieldValue.increment(activityIncrement),
            "currentStreak" to newStreak,
            "longestStreak" to newLongest,
            "lastActiveDate" to today,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (activeDayEval != null && !activeDayEval.clockTamperDetected && activeDayEval.advancedToday) {
            projectedActiveDay = activeDayEval.newActiveDayCount.toLong().coerceIn(1L, 365L)
            updates["activeDayCount"] = projectedActiveDay
            updates["lastActiveDayDate"] = today
        }
        withTimeoutOrNull(3_500L) { profileRef.update(updates).await() }

        // Record immutable idempotent ledger transactions when a transaction prefix is provided
        if (!ledgerTxPrefix.isNullOrBlank()) {
            if (xpDelta != 0L) {
                appendLedgerEntryIfAbsent(uid, "${ledgerTxPrefix}_xp", "XP", xpDelta, ledgerSource, ledgerDescription, provisional)
            }
            if (coinsDelta != 0L) {
                appendLedgerEntryIfAbsent(uid, "${ledgerTxPrefix}_coins", "COINS", coinsDelta, ledgerSource, ledgerDescription, provisional)
            }
            if (dropsDelta != 0L) {
                appendLedgerEntryIfAbsent(uid, "${ledgerTxPrefix}_drops", "DROPS", dropsDelta, ledgerSource, ledgerDescription, provisional)
            }
        }

        // Also grow active planted tree when XP is earned
        if (xpDelta > 0L) {
            val targetPlotId = activePlotId ?: findFirstPlantedPlotId(uid)
            if (targetPlotId != null) {
                withTimeoutOrNull(2_500L) {
                    plotsCol(uid).document(targetPlotId).update(
                        mapOf(
                            "treeXp" to FieldValue.increment(xpDelta),
                            "lastWateredDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }

        // Sync public leaderboard & 10-digit UID directory only when stats change
        if (xpDelta != 0L || studyMinutesDelta != 0L || newLongest != profile.longestStreak || activityIncrement != 0L) {
            val projectedXp = (profile.sunlightXp + xpDelta).coerceAtLeast(0L)
            val projectedWeekly = (profile.weeklyXp + xpDelta).coerceAtLeast(0L)
            val projectedMonthly = (profile.monthlyXp + xpDelta).coerceAtLeast(0L)
            val projectedStudy = (profile.totalStudyMinutes + studyMinutesDelta).coerceAtLeast(0L)
            val projectedActivities = (profile.totalCompletedActivities + activityIncrement).coerceAtLeast(0L)
            val levelInfo = LevelProgression.fromXp(projectedXp)
            val lbUpdates = mutableMapOf<String, Any>(
                "displayName" to profile.displayName.take(60),
                "gardenLevel" to levelInfo.level.toLong(),
                "badge" to levelInfo.rankTitle,
                "weeklyXp" to projectedWeekly,
                "monthlyXp" to projectedMonthly,
                "allTimeXp" to projectedXp,
                "studyMinutes" to projectedStudy,
                "longestStreak" to newLongest,
                "activeDayCount" to projectedActiveDay,
                "totalCompletedActivities" to projectedActivities,
                "publicVisible" to profile.leaderboardPublic,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!profile.avatarIcon.isNullOrBlank()) {
                lbUpdates["avatarIcon"] = profile.avatarIcon.take(30)
            }
            if (PublicUidGenerator.isValid10DigitUid(profile.publicUid)) {
                lbUpdates["publicUid"] = profile.publicUid
            }
            runCatching { leaderboardCol().document(uid).update(lbUpdates).await() }

            if (PublicUidGenerator.isValid10DigitUid(profile.publicUid)) {
                val dirUpdates = mutableMapOf<String, Any>(
                    "displayName" to profile.displayName.take(60),
                    "gardenLevel" to levelInfo.level.toLong(),
                    "badge" to levelInfo.rankTitle,
                    "allTimeXp" to projectedXp,
                    "weeklyXp" to projectedWeekly,
                    "studyMinutes" to projectedStudy,
                    "longestStreak" to newLongest,
                    "activeDayCount" to projectedActiveDay,
                    "totalCompletedActivities" to projectedActivities,
                    "publicVisible" to profile.leaderboardPublic,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!profile.avatarIcon.isNullOrBlank()) {
                    dirUpdates["avatarIcon"] = profile.avatarIcon.take(30)
                }
                runCatching { uidDirectoryCol().document(profile.publicUid).update(dirUpdates).await() }
            }
        }
    }

    private suspend fun findFirstPlantedPlotId(uid: String): String? {
        val plots = plotsCol(uid).get().await()
            .toObjects(GardenPlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.plotIndex }
        return plots.firstOrNull { it.species != TreeSpecies.EMPTY.name && it.stage != TreeStage.BLOOMING }?.id
            ?: plots.firstOrNull { it.species != TreeSpecies.EMPTY.name }?.id
    }

    // --- TASKS CRUD ---

    suspend fun addTask(
        userId: String,
        title: String,
        timeBlock: TimeBlock,
        dueTime: String,
        dateKey: String,
        priority: TaskPriority,
        reminderEnabled: Boolean,
        goalId: String? = null
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Task title cannot be empty"))
        var docPath = "users/$userId/tasks"
        return try {
            val uid = checkOwnership(userId)
            val ref = tasksCol(uid).document()
            docPath = ref.path
            val data = buildMap<String, Any> {
                put("title", cleanTitle)
                put("timeBlock", timeBlock.name)
                put("dueTime", dueTime.trim().take(20))
                put("dateKey", dateKey)
                put("priority", priority.name)
                put("completed", false)
                put("reminderEnabled", reminderEnabled)
                put("xpAwarded", false)
                if (!goalId.isNullOrBlank()) put("goalId", goalId.take(128))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        timeBlock: TimeBlock,
        dueTime: String,
        priority: TaskPriority,
        reminderEnabled: Boolean,
        goalId: String? = null
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || taskId.isBlank()) return Result.failure(IllegalArgumentException("Invalid task"))
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = checkOwnership(userId)
            val updates = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "timeBlock" to timeBlock.name,
                "dueTime" to dueTime.trim().take(20),
                "priority" to priority.name,
                "reminderEnabled" to reminderEnabled,
                "goalId" to goalId?.takeIf { it.isNotBlank() }?.take(128),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tasksCol(uid).document(taskId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompletion(userId: String, task: DailyTask): Result<Boolean> {
        val docPath = "users/$userId/tasks/${task.id}"
        return try {
            val uid = checkOwnership(userId)
            val nowCompleted = !task.completed
            val shouldAward = nowCompleted && !task.xpAwarded
            tasksCol(uid).document(task.id).update(
                mapOf(
                    "completed" to nowCompleted,
                    "xpAwarded" to (task.xpAwarded || shouldAward),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (shouldAward) {
                awardCurrencyAndGrowTree(
                    uid = uid,
                    xpDelta = 10L,
                    dropsDelta = 1L,
                    activityIncrement = 1L,
                    ledgerTxPrefix = "task_${task.id}",
                    ledgerSource = "TASK_COMPLETE",
                    ledgerDescription = "Completed task: ${task.title.take(60)}"
                )
            }
            Result.success(shouldAward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = checkOwnership(userId)
            tasksCol(uid).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- HABITS & DAILY HABIT LOGS ---

    suspend fun addHabit(
        userId: String,
        title: String,
        habitType: HabitType,
        targetCount: Long,
        unit: String,
        scheduleType: HabitSchedule,
        scheduledDays: List<Long>,
        reminderTime: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Habit title required"))
        var docPath = "users/$userId/habits"
        return try {
            val uid = checkOwnership(userId)
            val ref = habitsCol(uid).document()
            docPath = ref.path
            val days = if (scheduleType == HabitSchedule.DAILY) {
                listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
            } else {
                scheduledDays.ifEmpty { listOf(1L, 3L, 5L) }.take(7)
            }
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "habitType" to habitType.name,
                    "targetCount" to targetCount.coerceIn(1L, 500L),
                    "unit" to unit.trim().take(30),
                    "scheduleType" to scheduleType.name,
                    "scheduledDays" to days,
                    "reminderTime" to reminderTime.trim().take(20),
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHabit(
        userId: String,
        habitId: String,
        title: String,
        habitType: HabitType,
        targetCount: Long,
        unit: String,
        scheduleType: HabitSchedule,
        scheduledDays: List<Long>,
        reminderTime: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty() || habitId.isBlank()) return Result.failure(IllegalArgumentException("Invalid habit"))
        val docPath = "users/$userId/habits/$habitId"
        return try {
            val uid = checkOwnership(userId)
            val days = if (scheduleType == HabitSchedule.DAILY) {
                listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
            } else {
                scheduledDays.ifEmpty { listOf(1L, 3L, 5L) }.take(7)
            }
            habitsCol(uid).document(habitId).update(
                mapOf(
                    "title" to cleanTitle,
                    "habitType" to habitType.name,
                    "targetCount" to targetCount.coerceIn(1L, 500L),
                    "unit" to unit.trim().take(30),
                    "scheduleType" to scheduleType.name,
                    "scheduledDays" to days,
                    "reminderTime" to reminderTime.trim().take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(userId: String, habitId: String): Result<Unit> {
        val docPath = "users/$userId/habits/$habitId"
        return try {
            val uid = checkOwnership(userId)
            habitsCol(uid).document(habitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Logs a habit count into users/{uid}/habitLogs/{YYYY-MM-DD} using local dateKey.
     * Awards +15 Sunlight XP & +2 Water Drops once per habit per day when reaching targetCount.
     */
    suspend fun logHabitProgress(
        userId: String,
        habit: Habit,
        dateKey: String,
        newCount: Long
    ): Result<Boolean> {
        val docPath = "users/$userId/habitLogs/$dateKey"
        return try {
            val uid = checkOwnership(userId)
            val logRef = habitLogsCol(uid).document(dateKey)
            val snap = logRef.get().await()
            val clampedCount = newCount.coerceIn(0L, habit.targetCount.coerceAtLeast(1L))
            val existingLog = if (snap.exists()) {
                snap.toObject(HabitLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val updatedEntries = (existingLog?.entries ?: emptyMap()).toMutableMap()
            updatedEntries[habit.id] = clampedCount

            val existingRewarded = existingLog?.rewardedHabitIds ?: emptyList()
            val reachedTarget = clampedCount >= habit.targetCount
            val shouldAward = reachedTarget && !existingRewarded.contains(habit.id)
            val updatedRewarded = if (shouldAward) existingRewarded + habit.id else existingRewarded

            if (!snap.exists()) {
                logRef.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "entries" to updatedEntries,
                        "rewardedHabitIds" to updatedRewarded,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                logRef.update(
                    mapOf(
                        "entries" to updatedEntries,
                        "rewardedHabitIds" to updatedRewarded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (shouldAward) {
                val nextStreak = habit.currentStreak + 1L
                val nextLongest = maxOf(habit.longestStreak, nextStreak)
                habitsCol(uid).document(habit.id).update(
                    mapOf(
                        "currentStreak" to nextStreak,
                        "longestStreak" to nextLongest,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                awardCurrencyAndGrowTree(
                    uid = uid,
                    xpDelta = 15L,
                    dropsDelta = 2L,
                    activityIncrement = 1L,
                    ledgerTxPrefix = "habit_${habit.id}_${dateKey}",
                    ledgerSource = "HABIT_COMPLETE",
                    ledgerDescription = "Completed habit: ${habit.title.take(60)}"
                )
            }
            Result.success(shouldAward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- CALENDAR EVENTS CRUD ---

    suspend fun addEvent(
        userId: String,
        title: String,
        dateKey: String,
        startMinutes: Long,
        endMinutes: Long,
        colorCategory: EventColor,
        recurrence: EventRecurrence,
        reminderOffsetMinutes: Long,
        notes: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Event title required"))
        val safeStart = startMinutes.coerceIn(0L, 1425L)
        val safeEnd = endMinutes.coerceIn(safeStart + 15L, 1440L)
        var docPath = "users/$userId/events"
        return try {
            val uid = checkOwnership(userId)
            val ref = eventsCol(uid).document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "dateKey" to dateKey,
                    "startMinutes" to safeStart,
                    "endMinutes" to safeEnd,
                    "colorCategory" to colorCategory.name,
                    "recurrence" to recurrence.name,
                    "reminderOffsetMinutes" to reminderOffsetMinutes.coerceIn(0L, 1440L),
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEvent(
        userId: String,
        eventId: String,
        title: String,
        dateKey: String,
        startMinutes: Long,
        endMinutes: Long,
        colorCategory: EventColor,
        recurrence: EventRecurrence,
        reminderOffsetMinutes: Long,
        notes: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || eventId.isBlank()) return Result.failure(IllegalArgumentException("Invalid event"))
        val safeStart = startMinutes.coerceIn(0L, 1425L)
        val safeEnd = endMinutes.coerceIn(safeStart + 15L, 1440L)
        val docPath = "users/$userId/events/$eventId"
        return try {
            val uid = checkOwnership(userId)
            eventsCol(uid).document(eventId).update(
                mapOf(
                    "title" to cleanTitle,
                    "dateKey" to dateKey,
                    "startMinutes" to safeStart,
                    "endMinutes" to safeEnd,
                    "colorCategory" to colorCategory.name,
                    "recurrence" to recurrence.name,
                    "reminderOffsetMinutes" to reminderOffsetMinutes.coerceIn(0L, 1440L),
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> {
        val docPath = "users/$userId/events/$eventId"
        return try {
            val uid = checkOwnership(userId)
            eventsCol(uid).document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- STUDY SESSIONS ---

    suspend fun recordStudySession(
        userId: String,
        subject: String,
        mode: StudyMode,
        durationMinutes: Long,
        breakMinutes: Long = 0L,
        notes: String = "",
        sessionToken: String = "",
        subjectId: String = "",
        topicId: String = "",
        topicTitle: String = "",
        status: String = "COMPLETED",
        startedAtEpochMs: Long = 0L,
        endedAtEpochMs: Long = 0L
    ): Result<Pair<Long, Long>> {
        val isCompleted = status == "COMPLETED"
        val safeMinutes = if (isCompleted) durationMinutes.coerceIn(1L, 720L) else durationMinutes.coerceIn(0L, 720L)
        val safeBreak = breakMinutes.coerceIn(0L, 180L)
        // Proportional reward anchored at 30 mins => +25 XP & +3 Water Drops (0 for cancelled/interrupted)
        val xpEarned = if (isCompleted) ((safeMinutes * 25L) / 30L).coerceAtLeast(5L).coerceAtMost(2000L) else 0L
        val dropsEarned = if (isCompleted) ((safeMinutes * 3L) / 30L).coerceAtLeast(1L).coerceAtMost(30L) else 0L
        val today = DateUtils.todayDateKey()
        val startHour = DateUtils.currentHourOfDay().toLong().coerceIn(0L, 23L)
        val rangeLabel = DateUtils.formatSessionRangeFromNow(safeMinutes.toInt()).take(40)
        var docPath = "users/$userId/studySessions"

        return try {
            val uid = checkOwnership(userId)
            // Deterministic document ID when sessionToken is provided prevents duplicate session completion
            val safeToken = sessionToken.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(60)
            val ref = if (safeToken.isNotBlank()) {
                val existing = withTimeoutOrNull(2_500L) { sessionsCol(uid).document(safeToken).get().await() }
                if (existing?.exists() == true) {
                    return Result.success(Pair(0L, 0L))
                }
                sessionsCol(uid).document(safeToken)
            } else {
                sessionsCol(uid).document()
            }
            docPath = ref.path
            val data = buildMap<String, Any> {
                put("ownerUserId", uid)
                put("subject", subject.trim().ifBlank { "General Study" }.take(60))
                if (subjectId.isNotBlank()) put("subjectId", subjectId.take(128))
                if (topicId.isNotBlank()) put("topicId", topicId.take(128))
                if (topicTitle.isNotBlank()) put("topicTitle", topicTitle.take(120))
                put("mode", mode.name)
                put("durationMinutes", safeMinutes)
                put("breakMinutes", safeBreak)
                put("xpEarned", xpEarned)
                put("dateKey", today)
                put("startHour", startHour)
                put("timeRangeLabel", rangeLabel)
                put("notes", notes.trim().take(300))
                put("status", status)
                if (startedAtEpochMs > 0L) put("startedAtEpochMs", startedAtEpochMs)
                if (endedAtEpochMs > 0L) put("endedAtEpochMs", endedAtEpochMs)
                if (safeToken.isNotBlank()) put("sessionToken", safeToken)
                put("createdAt", FieldValue.serverTimestamp())
            }
            withTimeoutOrNull(3_500L) { ref.set(data).await() }

            if (isCompleted && xpEarned > 0L) {
                awardCurrencyAndGrowTree(
                    uid = uid,
                    xpDelta = xpEarned,
                    dropsDelta = dropsEarned,
                    studyMinutesDelta = safeMinutes,
                    activityIncrement = 1L,
                    ledgerTxPrefix = "study_${ref.id}",
                    ledgerSource = "STUDY_SESSION",
                    ledgerDescription = "${safeMinutes}m ${subject.take(30)} focus"
                )
            }
            Result.success(Pair(xpEarned, dropsEarned))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- VIRTUAL GARDEN ACTIONS ---

    suspend fun waterPlot(userId: String, plot: GardenPlot, currentDrops: Long): Result<Unit> {
        if (currentDrops < 2L) return Result.failure(IllegalStateException("Need at least 2 Water Drops"))
        if (plot.species == TreeSpecies.EMPTY.name) return Result.failure(IllegalStateException("Plant a seed first"))
        val docPath = "users/$userId/gardenPlots/${plot.id}"
        return try {
            val uid = checkOwnership(userId)
            val today = DateUtils.todayDateKey()
            userDoc(uid).update(
                mapOf(
                    "waterDrops" to FieldValue.increment(-2L),
                    "sunlightXp" to FieldValue.increment(35L),
                    "weeklyXp" to FieldValue.increment(35L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            plotsCol(uid).document(plot.id).update(
                mapOf(
                    "treeXp" to FieldValue.increment(35L),
                    "lastWateredDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Sync leaderboard XP
            val profile = userDoc(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (profile != null) {
                leaderboardCol().document(uid).update(
                    mapOf(
                        "weeklyXp" to profile.weeklyXp,
                        "gardenLevel" to profile.gardenLevel.toLong(),
                        "badge" to profile.badgeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun harvestPlot(userId: String, plot: GardenPlot): Result<Int> {
        if (!plot.canHarvestToday) return Result.failure(IllegalStateException("Tree is not ready to harvest yet"))
        val docPath = "users/$userId/gardenPlots/${plot.id}"
        val coins = plot.treeSpecies.harvestCoins.coerceAtLeast(15)
        return try {
            val uid = checkOwnership(userId)
            val today = DateUtils.todayDateKey()
            plotsCol(uid).document(plot.id).update(
                mapOf(
                    "lastHarvestDate" to today,
                    "harvestCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            userDoc(uid).update(
                mapOf(
                    "gardenCoins" to FieldValue.increment(coins.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(coins)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun plantTree(userId: String, plot: GardenPlot, species: TreeSpecies): Result<Unit> {
        val docPath = "users/$userId/gardenPlots/${plot.id}"
        return try {
            val uid = checkOwnership(userId)
            val today = DateUtils.todayDateKey()
            plotsCol(uid).document(plot.id).update(
                mapOf(
                    "unlocked" to true,
                    "species" to species.name,
                    "treeXp" to 10L,
                    "lastWateredDate" to today,
                    "lastHarvestDate" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockPlot(userId: String, plot: GardenPlot, costCoins: Long, currentCoins: Long): Result<Unit> {
        if (currentCoins < costCoins) return Result.failure(IllegalStateException("Not enough Garden Coins"))
        val docPath = "users/$userId/gardenPlots/${plot.id}"
        return try {
            val uid = checkOwnership(userId)
            userDoc(uid).update(
                mapOf(
                    "gardenCoins" to FieldValue.increment(-costCoins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            plotsCol(uid).document(plot.id).update(
                mapOf(
                    "unlocked" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockSpecies(userId: String, species: TreeSpecies, profile: UserProfile): Result<Unit> {
        if (profile.unlockedSpecies.contains(species.name)) return Result.success(Unit)
        if (profile.gardenCoins < species.unlockCost) {
            return Result.failure(IllegalStateException("Need ${species.unlockCost} Garden Coins"))
        }
        val docPath = "users/$userId"
        return try {
            val uid = checkOwnership(userId)
            val updated = (profile.unlockedSpecies + species.name).distinct().take(10)
            userDoc(uid).update(
                mapOf(
                    "gardenCoins" to FieldValue.increment(-species.unlockCost.toLong()),
                    "unlockedSpecies" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- DAILY CHECK-IN REWARD ---

    suspend fun claimDailyCheckIn(userId: String, profile: UserProfile): Result<DailyRewardTier> {
        val today = DateUtils.todayDateKey()
        if (profile.lastCheckInDate == today) {
            return Result.failure(IllegalStateException("Today's reward was already claimed"))
        }
        val nextDayIndex = ((profile.checkInCycleDay.toInt()) % 7) + 1
        val tier = DAILY_REWARD_CYCLE.first { it.day == nextDayIndex }
        val docPath = "users/$userId"
        return try {
            val uid = checkOwnership(userId)
            val existingLedger = runCatching {
                withTimeoutOrNull(2_500L) {
                    ledgerCol(uid).document("checkin_${today}_xp").get().await()
                }
            }.getOrNull()
            if (existingLedger?.exists() == true) {
                // Heal stale lastCheckInDate if ledger already recorded today's check-in
                withTimeoutOrNull(2_500L) {
                    userDoc(uid).update(
                        mapOf(
                            "lastCheckInDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.failure(IllegalStateException("Today's reward was already claimed"))
            }
            withTimeoutOrNull(3_500L) {
                userDoc(uid).update(
                    mapOf(
                        "lastCheckInDate" to today,
                        "checkInCycleDay" to nextDayIndex.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            awardCurrencyAndGrowTree(
                uid = uid,
                xpDelta = tier.xp.toLong(),
                dropsDelta = tier.drops.toLong(),
                coinsDelta = tier.coins.toLong(),
                freezeDelta = tier.freezeTokens.toLong(),
                activityIncrement = 1L,
                ledgerTxPrefix = "checkin_${today}",
                ledgerSource = "DAILY_CHECKIN",
                ledgerDescription = "7-Day Check-In Cycle Day ${tier.day}"
            )
            Result.success(tier)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- PROFILE & SETTINGS UPDATES ---

    suspend fun updateSettings(
        userId: String,
        displayName: String? = null,
        phone: String? = null,
        avatarIcon: String? = null,
        selectedSound: NotificationSound? = null,
        soundEnabled: Boolean? = null,
        habitRemindersEnabled: Boolean? = null,
        taskRemindersEnabled: Boolean? = null,
        calendarAlertsEnabled: Boolean? = null,
        pomodoroChimeEnabled: Boolean? = null,
        reflectionRemindersEnabled: Boolean? = null,
        goalDeadlinesEnabled: Boolean? = null,
        weeklyReportsEnabled: Boolean? = null,
        quietHoursEnabled: Boolean? = null,
        quietHoursStart: String? = null,
        quietHoursEnd: String? = null,
        dailyStudyGoalMinutes: Long? = null,
        darkModeEnabled: Boolean? = null,
        accentTheme: AccentThemeOption? = null,
        fontScaleMode: FontScaleOption? = null,
        compactLayout: Boolean? = null,
        languageCode: String? = null,
        reducedMotion: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        leaderboardPublic: Boolean? = null
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = checkOwnership(userId)
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            val lbUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())

            if (displayName != null && displayName.trim().isNotEmpty()) {
                val safe = displayName.trim().take(60)
                updates["displayName"] = safe
                updates["displayNameChosen"] = true
                lbUpdates["displayName"] = safe
            }
            if (phone != null) updates["phone"] = phone.trim().take(30)
            if (avatarIcon != null) {
                val safeAvatar = avatarIcon.trim().take(30)
                updates["avatarIcon"] = safeAvatar
                lbUpdates["avatarIcon"] = safeAvatar
            }
            if (selectedSound != null) updates["selectedSound"] = selectedSound.name
            if (soundEnabled != null) updates["soundEnabled"] = soundEnabled
            if (habitRemindersEnabled != null) updates["habitRemindersEnabled"] = habitRemindersEnabled
            if (taskRemindersEnabled != null) updates["taskRemindersEnabled"] = taskRemindersEnabled
            if (calendarAlertsEnabled != null) updates["calendarAlertsEnabled"] = calendarAlertsEnabled
            if (pomodoroChimeEnabled != null) updates["pomodoroChimeEnabled"] = pomodoroChimeEnabled
            if (reflectionRemindersEnabled != null) updates["reflectionRemindersEnabled"] = reflectionRemindersEnabled
            if (goalDeadlinesEnabled != null) updates["goalDeadlinesEnabled"] = goalDeadlinesEnabled
            if (weeklyReportsEnabled != null) updates["weeklyReportsEnabled"] = weeklyReportsEnabled
            if (quietHoursEnabled != null) updates["quietHoursEnabled"] = quietHoursEnabled
            if (quietHoursStart != null) updates["quietHoursStart"] = quietHoursStart.take(10)
            if (quietHoursEnd != null) updates["quietHoursEnd"] = quietHoursEnd.take(10)
            if (dailyStudyGoalMinutes != null) {
                updates["dailyStudyGoalMinutes"] = dailyStudyGoalMinutes.coerceIn(15L, 720L)
            }
            if (darkModeEnabled != null) updates["darkModeEnabled"] = darkModeEnabled
            if (accentTheme != null) updates["accentTheme"] = accentTheme.name
            if (fontScaleMode != null) updates["fontScaleMode"] = fontScaleMode.name
            if (compactLayout != null) updates["compactLayout"] = compactLayout
            if (languageCode != null && languageCode in listOf("en", "hi")) updates["languageCode"] = languageCode
            if (reducedMotion != null) updates["reducedMotion"] = reducedMotion
            if (hapticsEnabled != null) updates["hapticsEnabled"] = hapticsEnabled
            if (leaderboardPublic != null) {
                updates["leaderboardPublic"] = leaderboardPublic
                lbUpdates["publicVisible"] = leaderboardPublic
            }

            userDoc(uid).update(updates).await()
            if (lbUpdates.size > 1) {
                runCatching { leaderboardCol().document(uid).update(lbUpdates).await() }
                runCatching {
                    val profile = userDoc(uid).get().await()
                        .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (profile != null && PublicUidGenerator.isValid10DigitUid(profile.publicUid)) {
                        uidDirectoryCol().document(profile.publicUid).update(lbUpdates).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncLeaderboardConsistency(
        userId: String,
        habitConsistencyPercent: Int,
        achievementsCount: Int? = null
    ) {
        runCatching {
            val uid = checkOwnership(userId)
            val safePct = habitConsistencyPercent.coerceIn(0, 100).toLong()
            leaderboardCol().document(uid).update(
                mapOf(
                    "habitConsistency" to safePct,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val profile = userDoc(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (profile != null && PublicUidGenerator.isValid10DigitUid(profile.publicUid)) {
                val dirUpdates = mutableMapOf<String, Any>(
                    "habitConsistency" to safePct,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (achievementsCount != null) {
                    dirUpdates["achievementsCount"] = achievementsCount.coerceIn(0, 1000).toLong()
                }
                uidDirectoryCol().document(profile.publicUid).update(dirUpdates).await()
            }
        }
    }

    // --- VERDANT 2.0: 365 ACTIVE-DAY REWARDS, DAILY MISSIONS, 10-DIGIT UID SEARCH & HABIT ARCHIVE ---

    suspend fun setHabitArchived(userId: String, habitId: String, archived: Boolean): Result<Unit> {
        val docPath = "users/$userId/habits/$habitId"
        return try {
            val uid = checkOwnership(userId)
            habitsCol(uid).document(habitId).update(
                mapOf(
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimActiveDayReward(
        userId: String,
        profile: UserProfile,
        dayNumber: Int,
        isOnline: Boolean
    ): Result<ActiveDayReward> {
        val claimedSet = profile.claimedActiveDays.map { it.toInt() }.toSet()
        val eligibility = ActiveDayEngine.canClaimDay(
            dayNumber = dayNumber,
            activeDayCount = profile.activeDayCount.toInt(),
            claimedDays = claimedSet
        )
        if (eligibility is ActiveDayClaimEligibility.Blocked) {
            return Result.failure(IllegalStateException(eligibility.reason))
        }
        val reward = ActiveDayCatalog.getReward(dayNumber)
        val docPath = "users/$userId"
        return try {
            val uid = checkOwnership(userId)
            val updatedClaimed = (profile.claimedActiveDays + dayNumber.toLong()).distinct().sorted().take(365)
            userDoc(uid).update(
                mapOf(
                    "claimedActiveDays" to updatedClaimed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            awardCurrencyAndGrowTree(
                uid = uid,
                xpDelta = reward.xp.toLong(),
                dropsDelta = reward.waterDrops.toLong(),
                coinsDelta = reward.coins.toLong(),
                freezeDelta = reward.streakFreezes.toLong(),
                activityIncrement = 1L,
                ledgerTxPrefix = "active_day_${dayNumber}",
                ledgerSource = "ACTIVE_DAY_365",
                ledgerDescription = "Active Day $dayNumber: ${reward.title}",
                provisional = !isOnline
            )
            Result.success(reward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimDailyMission(
        userId: String,
        mission: DailyMission,
        dateKey: String,
        isOnline: Boolean
    ): Result<DailyMission> {
        if (!mission.isConditionMet) {
            return Result.failure(IllegalStateException("Complete the mission requirement first."))
        }
        if (mission.isClaimed) {
            return Result.failure(IllegalStateException("Mission already claimed today."))
        }
        val docPath = "users/$userId/missions/$dateKey"
        return try {
            val uid = checkOwnership(userId)
            val ref = missionsCol(uid).document(dateKey)
            val snap = ref.get().await()
            val existing = if (snap.exists()) {
                snap.toObject(DailyMissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            val currentClaimed = existing?.claimedMissionIds ?: emptyList()
            if (currentClaimed.contains(mission.id)) {
                return Result.failure(IllegalStateException("Mission already claimed today."))
            }
            val nextClaimed = (currentClaimed + mission.id).distinct().take(10)
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "claimedMissionIds" to nextClaimed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "claimedMissionIds" to nextClaimed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            awardCurrencyAndGrowTree(
                uid = uid,
                xpDelta = mission.xpReward.toLong(),
                dropsDelta = 1L,
                coinsDelta = mission.coinsReward.toLong(),
                activityIncrement = 1L,
                ledgerTxPrefix = "mission_${dateKey}_${mission.id}",
                ledgerSource = "DAILY_MISSION",
                ledgerDescription = "Daily Mission: ${mission.title}",
                provisional = !isOnline
            )
            Result.success(mission.copy(isClaimed = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Looks up a user's strictly non-PII Public Profile by exact 10-digit Public UID.
     * Returns null if not found or hidden by privacy toggle.
     */
    suspend fun lookupPublicProfileByUid(userId: String, rawUid10: String): Result<PublicUidProfile?> {
        val uid10 = PublicUidGenerator.sanitizeInput(rawUid10)
        if (!PublicUidGenerator.isValid10DigitUid(uid10)) {
            return Result.failure(IllegalArgumentException("Enter an exact 10-digit numeric Public UID."))
        }
        val docPath = "uidDirectory/$uid10"
        return try {
            checkOwnership(userId)
            val snap = uidDirectoryCol().document(uid10).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val profile = snap.toObject(PublicUidProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                Result.success(profile)
            }
        } catch (e: FirebaseFirestoreException) {
            // PERMISSION_DENIED happens when a profile is hidden (publicVisible == false)
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.success(null)
            } else {
                handleFirestoreError(e, OperationType.GET, docPath)
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    /**
     * Controlled merge when a Local-Only Offline user later signs in with Google.
     * Imports local tasks, habits, and study sessions safely without duplicating records.
     */
    suspend fun mergeLocalOfflineBundleToCloud(userId: String, bundle: LocalOfflineProfileBundle): Result<Int> {
        return try {
            val uid = checkOwnership(userId)
            var mergedCount = 0
            bundle.tasks.forEach { t ->
                val ref = tasksCol(uid).document("local_task_${t.id.take(40)}")
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "title" to t.title.take(120),
                            "timeBlock" to TimeBlock.fromRaw(t.timeBlock).name,
                            "dueTime" to t.dueTime.take(20),
                            "dateKey" to t.dateKey,
                            "priority" to TaskPriority.fromRaw(t.priority).name,
                            "completed" to t.completed,
                            "reminderEnabled" to false,
                            "xpAwarded" to t.completed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    mergedCount++
                }
            }
            bundle.habits.forEach { h ->
                val ref = habitsCol(uid).document("local_habit_${h.id.take(40)}")
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "title" to h.title.take(80),
                            "habitType" to HabitType.BINARY.name,
                            "targetCount" to h.targetCount.coerceIn(1L, 500L),
                            "unit" to h.unit.take(30),
                            "scheduleType" to HabitSchedule.DAILY.name,
                            "scheduledDays" to listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
                            "reminderTime" to "08:00 AM",
                            "currentStreak" to h.completedDates.size.toLong(),
                            "longestStreak" to h.completedDates.size.toLong(),
                            "archived" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    mergedCount++
                }
            }
            bundle.studySessions.forEach { s ->
                val safeId = "local_study_${s.id.take(40)}"
                val ref = sessionsCol(uid).document(safeId)
                if (!ref.get().await().exists()) {
                    val safeMins = s.durationMinutes.coerceIn(1L, 720L)
                    val xp = ((safeMins * 25L) / 30L).coerceAtLeast(5L)
                    ref.set(
                        mapOf(
                            "subject" to s.subject.take(40),
                            "mode" to StudyMode.MANUAL.name,
                            "durationMinutes" to safeMins,
                            "breakMinutes" to 0L,
                            "xpEarned" to xp,
                            "dateKey" to s.dateKey,
                            "startHour" to 12L,
                            "timeRangeLabel" to "Merged offline",
                            "notes" to "Imported from Local-Only Mode",
                            "sessionToken" to safeId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    mergedCount++
                }
            }
            if (bundle.displayName.isNotBlank() && bundle.displayName != "Offline Grower") {
                updateSettings(userId = uid, displayName = bundle.displayName)
            }
            Result.success(mergedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
