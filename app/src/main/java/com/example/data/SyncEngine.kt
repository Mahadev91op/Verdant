package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SyncState(val label: String) {
    LOCAL_ONLY("Local-Only Mode"),
    OFFLINE("Offline (Cached)"),
    WAITING_TO_SYNC("Waiting to sync"),
    SYNCING("Syncing…"),
    SYNCED("Synced"),
    SYNC_FAILED("Sync paused — retry")
}

data class SyncStatusSnapshot(
    val state: SyncState = SyncState.SYNCED,
    val isOnline: Boolean = true,
    val isLocalOnlyMode: Boolean = false,
    val pendingWritesCount: Int = 0,
    val lastSyncedEpochMs: Long = 0L,
    val lastError: String? = null,
    val retryAttempt: Int = 0,
    val deviceId: String = "",
    val estimatedCacheKb: Long = 0L
) {
    fun formattedLastSynced(): String {
        if (isLocalOnlyMode) return "Local device storage only"
        if (lastSyncedEpochMs <= 0L) return "Not synced yet"
        val fmt = SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault())
        return fmt.format(Date(lastSyncedEpochMs))
    }
}

/**
 * Pure exponential backoff & conflict-safe sync policy helpers.
 */
object SyncPolicy {

    const val MAX_RETRY_ATTEMPTS = 5

    /**
     * Exponential backoff delay in milliseconds: 2s, 4s, 8s, 16s, 32s (capped at 60s).
     */
    fun retryDelayMs(attempt: Int): Long {
        if (attempt <= 0) return 2_000L
        val shift = attempt.coerceAtMost(5)
        return (2_000L shl (shift - 1)).coerceAtMost(60_000L)
    }

    /**
     * Derives the truthful user-facing SyncState from connectivity, pending Firestore writes,
     * local-only flag, and active sync/error flags.
     */
    fun deriveState(
        isLocalOnlyMode: Boolean,
        isOnline: Boolean,
        isManualSyncing: Boolean,
        pendingWritesCount: Int,
        lastError: String?
    ): SyncState = when {
        isLocalOnlyMode -> SyncState.LOCAL_ONLY
        !isOnline && pendingWritesCount > 0 -> SyncState.WAITING_TO_SYNC
        !isOnline -> SyncState.OFFLINE
        isManualSyncing -> SyncState.SYNCING
        lastError != null -> SyncState.SYNC_FAILED
        pendingWritesCount > 0 -> SyncState.WAITING_TO_SYNC
        else -> SyncState.SYNCED
    }

    /**
     * Deterministic conflict-safe idempotency key for any operation.
     */
    fun buildIdempotentOpId(prefix: String, entityId: String, dateKey: String = ""): String {
        val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_]"), "").take(20)
        val cleanEntity = entityId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(48)
        return if (dateKey.isBlank()) "${cleanPrefix}_${cleanEntity}" else "${cleanPrefix}_${cleanEntity}_${dateKey}"
    }
}
