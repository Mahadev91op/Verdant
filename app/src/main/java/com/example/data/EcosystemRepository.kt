package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class NotesPageResult(
    val notes: List<KnowledgeNote>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

/**
 * Dedicated Firestore repository for Verdant Ecosystem modules:
 * Goals & Milestones, Skills, Private Daily Journal, Paginated Knowledge Vault Notes,
 * Smart Routine Builder, Idempotent Achievements, Garden Decorations, and Backup/Restore/Delete.
 */
class EcosystemRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        VerdantRepository.createConfiguredFirestore(context.applicationContext)
    )

    private fun checkOwnership(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")
        check(uid == expectedUserId) { "Signed-in user mismatch." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun goalsCol(uid: String) = userDoc(uid).collection("goals")
    private fun skillsCol(uid: String) = userDoc(uid).collection("skills")
    private fun journalCol(uid: String) = userDoc(uid).collection("journalEntries")
    private fun notesCol(uid: String) = userDoc(uid).collection("notes")
    private fun routinesCol(uid: String) = userDoc(uid).collection("routines")
    private fun achievementsCol(uid: String) = userDoc(uid).collection("achievements")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val toLog = fsErr ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- OBSERVERS ---

    fun observeGoals(userId: String, limitCount: Long = 100L): Flow<List<Goal>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            goalsCol(uid)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(Goal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/goals")
        )
    }

    fun observeSkills(userId: String, limitCount: Long = 100L): Flow<List<Skill>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            skillsCol(uid)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(Skill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/skills")
        )
    }

    fun observeJournalEntries(userId: String, limitCount: Long = 60L): Flow<List<JournalEntry>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            journalCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(JournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/journalEntries")
        )
    }

    fun observeRoutines(userId: String, limitCount: Long = 60L): Flow<List<Routine>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            routinesCol(uid)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(Routine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/routines")
        )
    }

    fun observeAchievements(userId: String, limitCount: Long = 100L): Flow<List<AchievementRecord>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            achievementsCol(uid)
                .limit(limitCount)
                .snapshots()
                .map { snap -> snap.toObjects(AchievementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/achievements")
        )
    }

    // --- GOALS & MILESTONES ---

    suspend fun saveGoal(
        userId: String,
        existingGoalId: String?,
        title: String,
        description: String,
        category: GoalCategory,
        priority: TaskPriority,
        startDate: String,
        targetDate: String,
        milestones: List<GoalMilestone>,
        archived: Boolean = false,
        completed: Boolean = false,
        rewarded: Boolean = false
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Goal title is required"))
        val safeStart = if (startDate.length == 10) startDate else DateUtils.todayDateKey()
        val safeTarget = if (targetDate.length == 10) targetDate else DateUtils.todayDateKey()
        val safeMilestones = milestones.take(25).map { m ->
            mapOf(
                "id" to m.id.ifBlank { "m_${System.nanoTime()}" },
                "title" to m.title.trim().take(80),
                "targetDate" to if (m.targetDate.length == 10) m.targetDate else safeTarget,
                "completed" to m.completed
            )
        }
        val path = "users/$userId/goals"
        return try {
            val uid = checkOwnership(userId)
            val allDone = safeMilestones.isNotEmpty() && milestones.all { it.completed }
            val finalCompleted = completed || allDone
            val shouldReward = finalCompleted && !rewarded
            if (existingGoalId.isNullOrBlank()) {
                val ref = goalsCol(uid).document()
                ref.set(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to description.trim().take(300),
                        "category" to category.name,
                        "priority" to priority.name,
                        "startDate" to safeStart,
                        "targetDate" to safeTarget,
                        "archived" to archived,
                        "completed" to finalCompleted,
                        "rewarded" to (rewarded || shouldReward),
                        "milestones" to safeMilestones,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                goalsCol(uid).document(existingGoalId).update(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to description.trim().take(300),
                        "category" to category.name,
                        "priority" to priority.name,
                        "startDate" to safeStart,
                        "targetDate" to safeTarget,
                        "archived" to archived,
                        "completed" to finalCompleted,
                        "rewarded" to (rewarded || shouldReward),
                        "milestones" to safeMilestones,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (shouldReward) {
                awardBonusXpAndCoins(uid, xp = 50L, coins = 15L)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleGoalMilestone(userId: String, goal: Goal, milestoneId: String): Result<Boolean> {
        val updatedMilestones = goal.milestones.map { m ->
            if (m.id == milestoneId) m.copy(completed = !m.completed) else m
        }
        val allCompleted = updatedMilestones.isNotEmpty() && updatedMilestones.all { it.completed }
        val newlyCompletedGoal = allCompleted && !goal.rewarded
        val result = saveGoal(
            userId = userId,
            existingGoalId = goal.id,
            title = goal.title,
            description = goal.description,
            category = GoalCategory.fromRaw(goal.category),
            priority = TaskPriority.fromRaw(goal.priority),
            startDate = goal.startDate,
            targetDate = goal.targetDate,
            milestones = updatedMilestones,
            archived = goal.archived,
            completed = allCompleted || goal.completed,
            rewarded = goal.rewarded
        )
        return result.map { newlyCompletedGoal }
    }

    suspend fun archiveGoal(userId: String, goalId: String, archived: Boolean): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            goalsCol(uid).document(goalId).update(
                mapOf("archived" to archived, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/goals/$goalId")
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            goalsCol(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/goals/$goalId")
            Result.failure(e)
        }
    }

    // --- SKILLS DEVELOPMENT ---

    suspend fun saveSkill(
        userId: String,
        existingSkillId: String?,
        name: String,
        category: String,
        currentLevel: SkillLevel,
        targetLevel: SkillLevel,
        learningMinutes: Long,
        practiceCount: Long,
        resources: List<String>,
        milestones: List<SkillMilestone>,
        projects: List<String>,
        notes: String
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Skill name is required"))
        val safeMilestones = milestones.take(25).map { m ->
            mapOf(
                "id" to m.id.ifBlank { "sm_${System.nanoTime()}" },
                "title" to m.title.trim().take(80),
                "completed" to m.completed
            )
        }
        val path = "users/$userId/skills"
        return try {
            val uid = checkOwnership(userId)
            val payload = mapOf(
                "name" to cleanName,
                "category" to category.trim().ifBlank { "General" }.take(40),
                "currentLevel" to currentLevel.name,
                "targetLevel" to targetLevel.name,
                "learningMinutes" to learningMinutes.coerceIn(0L, 1_000_000L),
                "practiceCount" to practiceCount.coerceIn(0L, 100_000L),
                "resources" to resources.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(30),
                "milestones" to safeMilestones,
                "projects" to projects.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(30),
                "notes" to notes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSkillId.isNullOrBlank()) {
                skillsCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                skillsCol(uid).document(existingSkillId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logSkillPractice(userId: String, skill: Skill, minutesPracticed: Long): Result<Unit> {
        val safeMins = minutesPracticed.coerceIn(5L, 480L)
        return try {
            val uid = checkOwnership(userId)
            skillsCol(uid).document(skill.id).update(
                mapOf(
                    "learningMinutes" to FieldValue.increment(safeMins),
                    "practiceCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            awardBonusXpAndCoins(uid, xp = (safeMins / 3L).coerceIn(5L, 40L), coins = 0L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/skills/${skill.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteSkill(userId: String, skillId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            skillsCol(uid).document(skillId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/skills/$skillId")
            Result.failure(e)
        }
    }

    // --- PRIVATE DAILY JOURNAL ---

    suspend fun saveJournalEntry(
        userId: String,
        dateKey: String,
        reflection: String,
        learnedToday: String,
        wentWell: String,
        couldImprove: String,
        tomorrowPriority: String,
        mood: String,
        tags: List<String>
    ): Result<Unit> {
        val safeKey = if (dateKey.length == 10) dateKey else DateUtils.todayDateKey()
        val path = "users/$userId/journalEntries/$safeKey"
        return try {
            val uid = checkOwnership(userId)
            val ref = journalCol(uid).document(safeKey)
            val exists = ref.get().await().exists()
            val payload = mapOf(
                "dateKey" to safeKey,
                "reflection" to reflection.trim().take(2000),
                "learnedToday" to learnedToday.trim().take(1000),
                "wentWell" to wentWell.trim().take(1000),
                "couldImprove" to couldImprove.trim().take(1000),
                "tomorrowPriority" to tomorrowPriority.trim().take(300),
                "mood" to mood.trim().take(30),
                "tags" to tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.distinct().take(12),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                ref.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(payload - "dateKey").await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(userId: String, dateKey: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            journalCol(uid).document(dateKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/journalEntries/$dateKey")
            Result.failure(e)
        }
    }

    // --- PAGINATED KNOWLEDGE VAULT NOTES ---

    suspend fun fetchNotesPage(
        userId: String,
        pageSize: Long = 20L,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<NotesPageResult> {
        val path = "users/$userId/notes"
        return try {
            val uid = checkOwnership(userId)
            var query: Query = notesCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(pageSize)
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val list = snap.toObjects(KnowledgeNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val lastDoc = snap.documents.lastOrNull()
            Result.success(
                NotesPageResult(
                    notes = list,
                    lastSnapshot = lastDoc,
                    hasMore = snap.documents.size >= pageSize.toInt()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveNote(
        userId: String,
        existingNoteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        tags: List<String>,
        pinned: Boolean,
        favorite: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Note title is required"))
        val path = "users/$userId/notes"
        return try {
            val uid = checkOwnership(userId)
            val payload = mapOf(
                "title" to cleanTitle,
                "content" to content.trim().take(5000),
                "category" to category.name,
                "tags" to tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.distinct().take(12),
                "pinned" to pinned,
                "favorite" to favorite,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingNoteId.isNullOrBlank()) {
                notesCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                notesCol(uid).document(existingNoteId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            notesCol(uid).document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/notes/$noteId")
            Result.failure(e)
        }
    }

    // --- SMART ROUTINE BUILDER ---

    suspend fun saveRoutine(
        userId: String,
        existingRoutineId: String?,
        name: String,
        slot: RoutineSlot,
        startMinutes: Long,
        endMinutes: Long,
        repeatDays: List<Long>,
        steps: List<String>,
        reminderEnabled: Boolean,
        paused: Boolean,
        existingCompletedDates: List<String> = emptyList()
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Routine name is required"))
        val safeStart = startMinutes.coerceIn(0L, 1425L)
        val safeEnd = endMinutes.coerceIn(safeStart + 15L, 1440L)
        val safeDays = repeatDays.ifEmpty { listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) }.distinct().take(7)
        val safeSteps = steps.map { it.trim().take(80) }.filter { it.isNotBlank() }.take(20)
        val path = "users/$userId/routines"
        return try {
            val uid = checkOwnership(userId)
            val payload = mapOf(
                "name" to cleanName,
                "slot" to slot.name,
                "startMinutes" to safeStart,
                "endMinutes" to safeEnd,
                "repeatDays" to safeDays,
                "steps" to safeSteps,
                "reminderEnabled" to reminderEnabled,
                "paused" to paused,
                "completedDates" to existingCompletedDates.distinct().takeLast(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingRoutineId.isNullOrBlank()) {
                routinesCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                routinesCol(uid).document(existingRoutineId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoutinePause(userId: String, routine: Routine): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            routinesCol(uid).document(routine.id).update(
                mapOf("paused" to !routine.paused, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/routines/${routine.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleRoutineCompletionToday(userId: String, routine: Routine): Result<Boolean> {
        val today = DateUtils.todayDateKey()
        return try {
            val uid = checkOwnership(userId)
            val alreadyDone = routine.completedDates.contains(today)
            val updated = if (alreadyDone) {
                routine.completedDates - today
            } else {
                (routine.completedDates + today).distinct().takeLast(400)
            }
            routinesCol(uid).document(routine.id).update(
                mapOf("completedDates" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            if (!alreadyDone) {
                awardBonusXpAndCoins(uid, xp = 15L, coins = 0L, drops = 2L)
            }
            Result.success(!alreadyDone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/routines/${routine.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteRoutine(userId: String, routineId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            routinesCol(uid).document(routineId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/routines/$routineId")
            Result.failure(e)
        }
    }

    // --- IDEMPOTENT ACHIEVEMENTS ---

    suspend fun claimAchievement(userId: String, definition: AchievementDefinition): Result<Unit> {
        val path = "users/$userId/achievements/${definition.id}"
        return try {
            val uid = checkOwnership(userId)
            val ref = achievementsCol(uid).document(definition.id)
            if (ref.get().await().exists()) {
                return Result.failure(IllegalStateException("Achievement already claimed"))
            }
            ref.set(
                mapOf(
                    "achievementId" to definition.id,
                    "title" to definition.title.take(80),
                    "category" to definition.category.name,
                    "xpAwarded" to definition.xpReward.toLong(),
                    "coinsAwarded" to definition.coinReward.toLong(),
                    "claimed" to true,
                    "unlockedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            awardBonusXpAndCoins(uid, xp = definition.xpReward.toLong(), coins = definition.coinReward.toLong())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- GARDEN DECORATIONS ---

    suspend fun unlockDecoration(userId: String, deco: GardenDecoration, profile: UserProfile): Result<Unit> {
        if (profile.unlockedDecorations.contains(deco.name)) return Result.success(Unit)
        if (profile.gardenCoins < deco.costCoins) {
            return Result.failure(IllegalStateException("Need ${deco.costCoins} Garden Coins"))
        }
        return try {
            val uid = checkOwnership(userId)
            val updatedUnlocked = (profile.unlockedDecorations + deco.name).distinct().take(15)
            val updatedPlaced = (profile.placedDecorations + deco.name).distinct().take(15)
            userDoc(uid).update(
                mapOf(
                    "gardenCoins" to FieldValue.increment(-deco.costCoins.toLong()),
                    "unlockedDecorations" to updatedUnlocked,
                    "placedDecorations" to updatedPlaced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun togglePlacedDecoration(userId: String, deco: GardenDecoration, profile: UserProfile): Result<Unit> {
        if (!profile.unlockedDecorations.contains(deco.name)) {
            return Result.failure(IllegalStateException("Unlock decoration first"))
        }
        return try {
            val uid = checkOwnership(userId)
            val updatedPlaced = if (profile.placedDecorations.contains(deco.name)) {
                profile.placedDecorations - deco.name
            } else {
                (profile.placedDecorations + deco.name).distinct().take(15)
            }
            userDoc(uid).update(
                mapOf(
                    "placedDecorations" to updatedPlaced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }

    // --- FULL BACKUP EXPORT / IMPORT / ACCOUNT DATA DELETION ---

    suspend fun fetchAllNotesForBackup(userId: String): List<KnowledgeNote> {
        val uid = checkOwnership(userId)
        val snap = notesCol(uid).limit(500).get().await()
        return snap.toObjects(KnowledgeNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    suspend fun restoreBackup(userId: String, bundle: VerdantBackupBundle): Result<Int> {
        return try {
            val uid = checkOwnership(userId)
            var restoredCount = 0

            bundle.goals.take(50).forEach { g ->
                saveGoal(
                    uid, null, g.title, g.description,
                    GoalCategory.fromRaw(g.category), TaskPriority.fromRaw(g.priority),
                    g.startDate, g.targetDate, g.milestones, g.archived, g.completed, rewarded = true
                )
                restoredCount++
            }
            bundle.skills.take(50).forEach { sk ->
                saveSkill(
                    uid, null, sk.name, sk.category,
                    SkillLevel.fromRaw(sk.currentLevel), SkillLevel.fromRaw(sk.targetLevel),
                    sk.learningMinutes, sk.practiceCount, sk.resources, sk.milestones, sk.projects, sk.notes
                )
                restoredCount++
            }
            bundle.journalEntries.take(100).forEach { j ->
                saveJournalEntry(
                    uid, j.dateKey, j.reflection, j.learnedToday, j.wentWell,
                    j.couldImprove, j.tomorrowPriority, j.mood, j.tags
                )
                restoredCount++
            }
            bundle.notes.take(100).forEach { n ->
                saveNote(uid, null, n.title, n.content, NoteCategory.fromRaw(n.category), n.tags, n.pinned, n.favorite)
                restoredCount++
            }
            bundle.routines.take(30).forEach { r ->
                saveRoutine(
                    uid, null, r.name, RoutineSlot.fromRaw(r.slot),
                    r.startMinutes, r.endMinutes, r.repeatDays, r.steps,
                    r.reminderEnabled, r.paused, r.completedDates
                )
                restoredCount++
            }

            // Also restore tasks, habits, events
            val tasksCol = userDoc(uid).collection("tasks")
            bundle.tasks.take(100).forEach { t ->
                val map = buildMap<String, Any> {
                    put("title", t.title)
                    put("timeBlock", t.timeBlock)
                    put("dueTime", t.dueTime)
                    put("dateKey", t.dateKey)
                    put("priority", t.priority)
                    put("completed", t.completed)
                    put("reminderEnabled", t.reminderEnabled)
                    put("xpAwarded", true)
                    if (!t.goalId.isNullOrBlank()) put("goalId", t.goalId)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                tasksCol.document().set(map).await()
                restoredCount++
            }

            val habitsCol = userDoc(uid).collection("habits")
            bundle.habits.take(50).forEach { h ->
                habitsCol.document().set(
                    mapOf(
                        "title" to h.title,
                        "habitType" to h.habitType,
                        "targetCount" to h.targetCount,
                        "unit" to h.unit,
                        "scheduleType" to h.scheduleType,
                        "scheduledDays" to h.scheduledDays,
                        "reminderTime" to h.reminderTime,
                        "currentStreak" to 0L,
                        "longestStreak" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                restoredCount++
            }

            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userId: String, includeProfileAndLeaderboard: Boolean): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            val subcollections = listOf(
                "tasks", "habits", "habitLogs", "events", "studySessions",
                "gardenPlots", "goals", "skills", "journalEntries",
                "notes", "routines", "achievements"
            )
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                val chunks = snap.documents.chunked(400)
                for (chunk in chunks) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            if (includeProfileAndLeaderboard) {
                runCatching { db.collection("leaderboard").document(uid).delete().await() }
                runCatching { userDoc(uid).delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId")
            Result.failure(e)
        }
    }

    private suspend fun awardBonusXpAndCoins(uid: String, xp: Long, coins: Long, drops: Long = 0L) {
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (xp > 0L) {
            updates["sunlightXp"] = FieldValue.increment(xp)
            updates["weeklyXp"] = FieldValue.increment(xp)
            updates["monthlyXp"] = FieldValue.increment(xp)
        }
        if (coins > 0L) updates["gardenCoins"] = FieldValue.increment(coins)
        if (drops > 0L) updates["waterDrops"] = FieldValue.increment(drops)
        runCatching { userDoc(uid).update(updates).await() }
    }
}
