package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.offlineSyncDataStore by preferencesDataStore(name = "verdant_offline_sync_v2")

data class LocalTaskItem(
    val id: String,
    val title: String,
    val timeBlock: String = TimeBlock.MORNING.name,
    val dueTime: String = "09:00 AM",
    val dateKey: String,
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false
)

data class LocalHabitItem(
    val id: String,
    val title: String,
    val targetCount: Long = 1L,
    val unit: String = "times",
    val completedDates: List<String> = emptyList()
)

data class LocalStudyItem(
    val id: String,
    val subject: String,
    val durationMinutes: Long,
    val dateKey: String
)

data class LocalOfflineProfileBundle(
    val localDeviceId: String = "",
    val displayName: String = "Offline Grower",
    val sunlightXp: Long = 20L,
    val gardenCoins: Long = 15L,
    val waterDrops: Long = 5L,
    val activeDayCount: Int = 1,
    val lastActiveDayDate: String = "",
    val claimedActiveDays: List<Int> = emptyList(),
    val tasks: List<LocalTaskItem> = emptyList(),
    val habits: List<LocalHabitItem> = emptyList(),
    val studySessions: List<LocalStudyItem> = emptyList(),
    val mergedToCloudUid: String? = null
)

/**
 * Private app-storage persistence for:
 * 1. Device installation ID & last successful cloud sync timestamp.
 * 2. Local-Only Offline Personal Mode (when user chooses to use Verdant before signing in).
 * 3. Safe controlled merge when a Local-Only user later signs in with Google.
 */
class LocalOfflineStore(private val context: Context) {

    private companion object {
        val KEY_LOCAL_ONLY_MODE = booleanPreferencesKey("local_only_mode")
        val KEY_DEVICE_ID = stringPreferencesKey("local_device_id")
        val KEY_LAST_SYNCED_MS = longPreferencesKey("last_synced_epoch_ms")
        const val BUNDLE_FILE_NAME = "verdant_local_offline_bundle.json"
    }

    private fun bundleFile(): File = File(context.filesDir, BUNDLE_FILE_NAME)

    val isLocalOnlyMode: Flow<Boolean> = context.offlineSyncDataStore.data.map { prefs ->
        prefs[KEY_LOCAL_ONLY_MODE] ?: false
    }

    val lastSyncedEpochMs: Flow<Long> = context.offlineSyncDataStore.data.map { prefs ->
        prefs[KEY_LAST_SYNCED_MS] ?: 0L
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.offlineSyncDataStore.data.first()[KEY_DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = "local_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        context.offlineSyncDataStore.edit { it[KEY_DEVICE_ID] = created }
        return created
    }

    suspend fun recordSuccessfulSync(epochMs: Long = System.currentTimeMillis()) {
        context.offlineSyncDataStore.edit { it[KEY_LAST_SYNCED_MS] = epochMs }
    }

    suspend fun setLocalOnlyMode(enabled: Boolean) {
        context.offlineSyncDataStore.edit { it[KEY_LOCAL_ONLY_MODE] = enabled }
    }

    suspend fun getDailyRewardClaimedDate(userId: String): String {
        val key = stringPreferencesKey("daily_reward_claimed_${userId.take(64)}")
        return context.offlineSyncDataStore.data.first()[key].orEmpty()
    }

    suspend fun getDailyRewardDismissedDate(userId: String): String {
        val key = stringPreferencesKey("daily_reward_dismissed_${userId.take(64)}")
        return context.offlineSyncDataStore.data.first()[key].orEmpty()
    }

    suspend fun recordDailyRewardClaimed(userId: String, dateKey: String) {
        val claimedKey = stringPreferencesKey("daily_reward_claimed_${userId.take(64)}")
        val dismissedKey = stringPreferencesKey("daily_reward_dismissed_${userId.take(64)}")
        context.offlineSyncDataStore.edit {
            it[claimedKey] = dateKey
            it[dismissedKey] = dateKey
        }
    }

    suspend fun recordDailyRewardDismissed(userId: String, dateKey: String) {
        val dismissedKey = stringPreferencesKey("daily_reward_dismissed_${userId.take(64)}")
        context.offlineSyncDataStore.edit { it[dismissedKey] = dateKey }
    }

    suspend fun loadBundle(): LocalOfflineProfileBundle = withContext(Dispatchers.IO) {
        val deviceId = getOrCreateDeviceId()
        val file = bundleFile()
        if (!file.exists()) {
            val today = DateUtils.todayDateKey()
            val fresh = LocalOfflineProfileBundle(
                localDeviceId = deviceId,
                activeDayCount = 1,
                lastActiveDayDate = today
            )
            saveBundle(fresh)
            return@withContext fresh
        }
        runCatching {
            decodeBundle(file.readText(), deviceId)
        }.getOrElse {
            LocalOfflineProfileBundle(
                localDeviceId = deviceId,
                activeDayCount = 1,
                lastActiveDayDate = DateUtils.todayDateKey()
            )
        }
    }

    suspend fun saveBundle(bundle: LocalOfflineProfileBundle) = withContext(Dispatchers.IO) {
        runCatching {
            bundleFile().writeText(encodeBundle(bundle))
        }
    }

    suspend fun clearLocalBundle() = withContext(Dispatchers.IO) {
        runCatching {
            if (bundleFile().exists()) bundleFile().delete()
        }
        setLocalOnlyMode(false)
    }

    suspend fun estimateAppCacheKb(): Long = withContext(Dispatchers.IO) {
        val filesBytes = context.filesDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        val cacheBytes = context.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        ((filesBytes + cacheBytes) / 1024L).coerceAtLeast(1L)
    }

    private fun encodeBundle(b: LocalOfflineProfileBundle): String {
        val root = JSONObject().apply {
            put("localDeviceId", b.localDeviceId)
            put("displayName", b.displayName)
            put("sunlightXp", b.sunlightXp)
            put("gardenCoins", b.gardenCoins)
            put("waterDrops", b.waterDrops)
            put("activeDayCount", b.activeDayCount)
            put("lastActiveDayDate", b.lastActiveDayDate)
            put("claimedActiveDays", JSONArray(b.claimedActiveDays))
            put("mergedToCloudUid", b.mergedToCloudUid ?: JSONObject.NULL)
            put("tasks", JSONArray().apply {
                b.tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("timeBlock", t.timeBlock)
                        put("dueTime", t.dueTime)
                        put("dateKey", t.dateKey)
                        put("priority", t.priority)
                        put("completed", t.completed)
                    })
                }
            })
            put("habits", JSONArray().apply {
                b.habits.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id)
                        put("title", h.title)
                        put("targetCount", h.targetCount)
                        put("unit", h.unit)
                        put("completedDates", JSONArray(h.completedDates))
                    })
                }
            })
            put("studySessions", JSONArray().apply {
                b.studySessions.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("subject", s.subject)
                        put("durationMinutes", s.durationMinutes)
                        put("dateKey", s.dateKey)
                    })
                }
            })
        }
        return root.toString()
    }

    private fun decodeBundle(raw: String, fallbackDeviceId: String): LocalOfflineProfileBundle {
        val root = JSONObject(raw)
        val claimedArr = root.optJSONArray("claimedActiveDays")
        val claimedDays = buildList {
            if (claimedArr != null) {
                for (i in 0 until claimedArr.length()) {
                    add(claimedArr.optInt(i))
                }
            }
        }
        val tasksArr = root.optJSONArray("tasks")
        val tasks = buildList {
            if (tasksArr != null) {
                for (i in 0 until tasksArr.length()) {
                    val o = tasksArr.optJSONObject(i) ?: continue
                    add(
                        LocalTaskItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", ""),
                            timeBlock = o.optString("timeBlock", TimeBlock.MORNING.name),
                            dueTime = o.optString("dueTime", "09:00 AM"),
                            dateKey = o.optString("dateKey", DateUtils.todayDateKey()),
                            priority = o.optString("priority", TaskPriority.MEDIUM.name),
                            completed = o.optBoolean("completed", false)
                        )
                    )
                }
            }
        }
        val habitsArr = root.optJSONArray("habits")
        val habits = buildList {
            if (habitsArr != null) {
                for (i in 0 until habitsArr.length()) {
                    val o = habitsArr.optJSONObject(i) ?: continue
                    val datesArr = o.optJSONArray("completedDates")
                    val dates = buildList {
                        if (datesArr != null) {
                            for (j in 0 until datesArr.length()) {
                                add(datesArr.optString(j))
                            }
                        }
                    }
                    add(
                        LocalHabitItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", ""),
                            targetCount = o.optLong("targetCount", 1L),
                            unit = o.optString("unit", "times"),
                            completedDates = dates
                        )
                    )
                }
            }
        }
        val studyArr = root.optJSONArray("studySessions")
        val sessions = buildList {
            if (studyArr != null) {
                for (i in 0 until studyArr.length()) {
                    val o = studyArr.optJSONObject(i) ?: continue
                    add(
                        LocalStudyItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            subject = o.optString("subject", "Study"),
                            durationMinutes = o.optLong("durationMinutes", 25L),
                            dateKey = o.optString("dateKey", DateUtils.todayDateKey())
                        )
                    )
                }
            }
        }
        val mergedUid = if (root.isNull("mergedToCloudUid")) null else root.optString("mergedToCloudUid").takeIf { it.isNotBlank() }
        return LocalOfflineProfileBundle(
            localDeviceId = root.optString("localDeviceId", fallbackDeviceId).ifBlank { fallbackDeviceId },
            displayName = root.optString("displayName", "Offline Grower"),
            sunlightXp = root.optLong("sunlightXp", 20L),
            gardenCoins = root.optLong("gardenCoins", 15L),
            waterDrops = root.optLong("waterDrops", 5L),
            activeDayCount = root.optInt("activeDayCount", 1),
            lastActiveDayDate = root.optString("lastActiveDayDate", DateUtils.todayDateKey()),
            claimedActiveDays = claimedDays,
            tasks = tasks,
            habits = habits,
            studySessions = sessions,
            mergedToCloudUid = mergedUid
        )
    }
}
