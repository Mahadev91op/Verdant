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
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Strictly owner-isolated Firestore repository for the Personalized Study Workspace.
 * Every subject, topic, goal, and reminder belongs strictly to `ownerUserId == auth.currentUser.uid`.
 */
class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        VerdantRepository.createConfiguredFirestore(context.applicationContext)
    )

    private fun checkOwnership(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in.")
        check(uid == expectedUserId) { "Cross-user access blocked." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun subjectsCol(uid: String) = userDoc(uid).collection("studySubjects")
    private fun topicsCol(uid: String) = userDoc(uid).collection("studyTopics")
    private fun goalsCol(uid: String) = userDoc(uid).collection("studyGoals")
    private fun remindersCol(uid: String) = userDoc(uid).collection("studyReminders")
    private fun sessionsCol(uid: String) = userDoc(uid).collection("studySessions")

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

    fun observeSubjects(userId: String): Flow<List<StudySubject>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            subjectsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudySubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.ownerUserId == uid || it.ownerUserId.isBlank() }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/studySubjects")
        )
    }

    fun observeTopics(userId: String): Flow<List<StudyTopic>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            topicsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .limit(500)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyTopic::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.ownerUserId == uid || it.ownerUserId.isBlank() }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/studyTopics")
        )
    }

    fun observeStudyGoals(userId: String): Flow<List<StudyGoal>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            goalsCol(uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.ownerUserId == uid || it.ownerUserId.isBlank() }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/studyGoals")
        )
    }

    fun observeStudyReminders(userId: String): Flow<List<StudyReminder>> = flow {
        val uid = checkOwnership(userId)
        emitAll(
            remindersCol(uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.ownerUserId == uid || it.ownerUserId.isBlank() }
                }
                .logAndRethrow(uid, OperationType.LIST, "users/$uid/studyReminders")
        )
    }

    suspend fun saveSubject(
        userId: String,
        existingId: String?,
        title: String,
        description: String,
        icon: StudySubjectIcon,
        colorHex: Long,
        learningGoal: String = "",
        targetDate: String = "",
        sortOrder: Long = 0L,
        pinned: Boolean = false,
        archived: Boolean = false
    ): Result<String> {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Subject name is required"))
        val path = "users/$userId/studySubjects"
        return try {
            val uid = checkOwnership(userId)
            val ref = if (existingId.isNullOrBlank()) subjectsCol(uid).document() else subjectsCol(uid).document(existingId)
            val payload = mapOf(
                "ownerUserId" to uid,
                "title" to cleanTitle,
                "description" to description.trim().take(300),
                "icon" to icon.key,
                "colorHex" to colorHex,
                "learningGoal" to learningGoal.trim().take(200),
                "targetDate" to targetDate.trim().take(20),
                "sortOrder" to sortOrder.coerceIn(0L, 100000L),
                "pinned" to pinned,
                "status" to if (archived) "ARCHIVED" else "ACTIVE",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            withTimeoutOrNull(3_000L) {
                if (existingId.isNullOrBlank()) {
                    ref.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
                } else {
                    ref.update(payload).await()
                }
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun swapSubjectOrder(userId: String, first: StudySubject, second: StudySubject): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            val batch = db.batch()
            batch.update(subjectsCol(uid).document(first.id), mapOf("sortOrder" to second.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
            batch.update(subjectsCol(uid).document(second.id), mapOf("sortOrder" to first.sortOrder, "updatedAt" to FieldValue.serverTimestamp()))
            withTimeoutOrNull(3_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/studySubjects")
            Result.failure(e)
        }
    }

    suspend fun deleteSubjectSafely(userId: String, subjectId: String, deleteTopicsAndGoals: Boolean = true): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            val batch = db.batch()
            batch.delete(subjectsCol(uid).document(subjectId))
            if (deleteTopicsAndGoals) {
                val topicsSnap = runCatching {
                    withTimeoutOrNull(2_500L) { topicsCol(uid).whereEqualTo("subjectId", subjectId).get().await() }
                }.getOrNull()
                topicsSnap?.documents?.forEach { batch.delete(it.reference) }

                val goalsSnap = runCatching {
                    withTimeoutOrNull(2_500L) { goalsCol(uid).whereEqualTo("subjectId", subjectId).get().await() }
                }.getOrNull()
                goalsSnap?.documents?.forEach { batch.delete(it.reference) }

                val remSnap = runCatching {
                    withTimeoutOrNull(2_500L) { remindersCol(uid).whereEqualTo("subjectId", subjectId).get().await() }
                }.getOrNull()
                remSnap?.documents?.forEach { batch.delete(it.reference) }
            }
            withTimeoutOrNull(3_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/studySubjects/$subjectId")
            Result.failure(e)
        }
    }

    suspend fun saveTopic(
        userId: String,
        existingId: String?,
        subjectId: String,
        parentTopicId: String?,
        kind: StudyTopicKind,
        title: String,
        description: String = "",
        resourceUrl: String = "",
        sortOrder: Long = 0L,
        completed: Boolean = false
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || subjectId.isBlank()) {
            return Result.failure(IllegalArgumentException("Topic title is required"))
        }
        return try {
            val uid = checkOwnership(userId)
            val payload = buildMap<String, Any> {
                put("ownerUserId", uid)
                put("subjectId", subjectId.take(128))
                if (!parentTopicId.isNullOrBlank()) put("parentTopicId", parentTopicId.take(128))
                put("kind", kind.name)
                put("title", cleanTitle)
                put("description", description.trim().take(1000))
                put("resourceUrl", resourceUrl.trim().take(500))
                put("sortOrder", sortOrder.coerceIn(0L, 100000L))
                put("status", if (completed) "COMPLETED" else "PENDING")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            withTimeoutOrNull(3_000L) {
                if (existingId.isNullOrBlank()) {
                    topicsCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
                } else {
                    topicsCol(uid).document(existingId).update(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/studyTopics")
            Result.failure(e)
        }
    }

    suspend fun toggleTopicStatus(userId: String, topic: StudyTopic): Result<Boolean> {
        return try {
            val uid = checkOwnership(userId)
            val nextCompleted = !topic.isCompleted
            withTimeoutOrNull(3_000L) {
                topicsCol(uid).document(topic.id).update(
                    mapOf(
                        "status" to if (nextCompleted) "COMPLETED" else "PENDING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(nextCompleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/studyTopics/${topic.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteTopic(userId: String, topicId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            withTimeoutOrNull(3_000L) { topicsCol(uid).document(topicId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/studyTopics/$topicId")
            Result.failure(e)
        }
    }

    suspend fun saveStudyGoal(
        userId: String,
        existingId: String?,
        subjectId: String?,
        title: String,
        goalType: StudyGoalType,
        target: Long,
        currentProgress: Long,
        unit: StudyGoalUnit,
        customUnitLabel: String = "",
        startDate: String = DateUtils.todayDateKey(),
        targetDate: String = "",
        rewarded: Boolean = false
    ): Result<Boolean> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Goal title is required"))
        val safeTarget = target.coerceIn(1L, 1_000_000L)
        val safeProgress = currentProgress.coerceIn(0L, 1_000_000L)
        val completedNow = safeProgress >= safeTarget
        val shouldReward = completedNow && !rewarded
        return try {
            val uid = checkOwnership(userId)
            val payload = buildMap<String, Any> {
                put("ownerUserId", uid)
                if (!subjectId.isNullOrBlank()) put("subjectId", subjectId.take(128))
                put("title", cleanTitle)
                put("goalType", goalType.name)
                put("target", safeTarget)
                put("currentProgress", safeProgress)
                put("unit", unit.name)
                put("customUnitLabel", customUnitLabel.trim().take(30))
                put("startDate", startDate.take(20))
                put("targetDate", targetDate.take(20))
                put("status", if (completedNow) "COMPLETED" else "ACTIVE")
                put("rewarded", rewarded || shouldReward)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            withTimeoutOrNull(3_000L) {
                if (existingId.isNullOrBlank()) {
                    goalsCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
                } else {
                    goalsCol(uid).document(existingId).update(payload).await()
                }
            }
            if (shouldReward) {
                withTimeoutOrNull(2_500L) {
                    userDoc(uid).update(
                        mapOf(
                            "sunlightXp" to FieldValue.increment(35L),
                            "weeklyXp" to FieldValue.increment(35L),
                            "monthlyXp" to FieldValue.increment(35L),
                            "gardenCoins" to FieldValue.increment(10L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(shouldReward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/studyGoals")
            Result.failure(e)
        }
    }

    suspend fun deleteStudyGoal(userId: String, goalId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            withTimeoutOrNull(3_000L) { goalsCol(uid).document(goalId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/studyGoals/$goalId")
            Result.failure(e)
        }
    }

    suspend fun saveStudyReminder(
        userId: String,
        existingId: String?,
        subjectId: String?,
        title: String,
        reminderType: StudyReminderType,
        scheduleTime: String,
        daysOfWeek: List<Long>,
        enabled: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Reminder title is required"))
        return try {
            val uid = checkOwnership(userId)
            val payload = buildMap<String, Any> {
                put("ownerUserId", uid)
                if (!subjectId.isNullOrBlank()) put("subjectId", subjectId.take(128))
                put("title", cleanTitle)
                put("reminderType", reminderType.name)
                put("scheduleTime", scheduleTime.trim().take(10))
                put("daysOfWeek", daysOfWeek.distinct().take(7))
                put("enabled", enabled)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            withTimeoutOrNull(3_000L) {
                if (existingId.isNullOrBlank()) {
                    remindersCol(uid).document().set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
                } else {
                    remindersCol(uid).document(existingId).update(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/studyReminders")
            Result.failure(e)
        }
    }

    suspend fun toggleStudyReminder(userId: String, reminder: StudyReminder): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            withTimeoutOrNull(3_000L) {
                remindersCol(uid).document(reminder.id).update(
                    mapOf("enabled" to !reminder.enabled, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/studyReminders/${reminder.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteStudyReminder(userId: String, reminderId: String): Result<Unit> {
        return try {
            val uid = checkOwnership(userId)
            withTimeoutOrNull(3_000L) { remindersCol(uid).document(reminderId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/studyReminders/$reminderId")
            Result.failure(e)
        }
    }
}
