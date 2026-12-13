package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.verdantTimerStore by preferencesDataStore(name = "verdant_timer_state")

data class PersistedTimerSnapshot(
    val userId: String = "",
    val modeName: String = StudyMode.POMODORO.name,
    val subject: String = "",
    val subjectId: String = "",
    val topicId: String = "",
    val topicTitle: String = "",
    val notes: String = "",
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val isBreakPhase: Boolean = false,
    val sessionIndex: Int = 1,
    val isRunning: Boolean = false,
    val startedAtEpochMs: Long = 0L,
    val accumulatedSeconds: Long = 0L,
    val sessionToken: String = ""
)

/**
 * Persists active Study Timer timestamps in Jetpack DataStore so sessions survive
 * tab switches, backgrounding, device sleep, and full app restarts without drift or double logging.
 */
class TimerPersistenceStore(private val context: Context) {
    private object Keys {
        val USER_ID = stringPreferencesKey("timer_user_id")
        val MODE = stringPreferencesKey("timer_mode")
        val SUBJECT = stringPreferencesKey("timer_subject")
        val SUBJECT_ID = stringPreferencesKey("timer_subject_id")
        val TOPIC_ID = stringPreferencesKey("timer_topic_id")
        val TOPIC_TITLE = stringPreferencesKey("timer_topic_title")
        val NOTES = stringPreferencesKey("timer_notes")
        val FOCUS_MIN = intPreferencesKey("timer_focus_min")
        val BREAK_MIN = intPreferencesKey("timer_break_min")
        val IS_BREAK = booleanPreferencesKey("timer_is_break")
        val SESSION_IDX = intPreferencesKey("timer_session_idx")
        val IS_RUNNING = booleanPreferencesKey("timer_is_running")
        val STARTED_AT = longPreferencesKey("timer_started_at")
        val ACCUMULATED = longPreferencesKey("timer_accumulated")
        val SESSION_TOKEN = stringPreferencesKey("timer_session_token")
    }

    suspend fun save(snapshot: PersistedTimerSnapshot) {
        runCatching {
            context.verdantTimerStore.edit { prefs ->
                prefs[Keys.USER_ID] = snapshot.userId
                prefs[Keys.MODE] = snapshot.modeName
                prefs[Keys.SUBJECT] = snapshot.subject
                prefs[Keys.SUBJECT_ID] = snapshot.subjectId
                prefs[Keys.TOPIC_ID] = snapshot.topicId
                prefs[Keys.TOPIC_TITLE] = snapshot.topicTitle
                prefs[Keys.NOTES] = snapshot.notes
                prefs[Keys.FOCUS_MIN] = snapshot.focusMinutes
                prefs[Keys.BREAK_MIN] = snapshot.breakMinutes
                prefs[Keys.IS_BREAK] = snapshot.isBreakPhase
                prefs[Keys.SESSION_IDX] = snapshot.sessionIndex
                prefs[Keys.IS_RUNNING] = snapshot.isRunning
                prefs[Keys.STARTED_AT] = snapshot.startedAtEpochMs
                prefs[Keys.ACCUMULATED] = snapshot.accumulatedSeconds
                prefs[Keys.SESSION_TOKEN] = snapshot.sessionToken
            }
        }
    }

    suspend fun loadForUser(userId: String): PersistedTimerSnapshot? {
        return runCatching {
            val prefs = context.verdantTimerStore.data.first()
            val savedUid = prefs[Keys.USER_ID] ?: return null
            if (savedUid != userId) return null
            val isRunning = prefs[Keys.IS_RUNNING] ?: false
            val accumulated = prefs[Keys.ACCUMULATED] ?: 0L
            if (!isRunning && accumulated <= 0L) return null
            PersistedTimerSnapshot(
                userId = savedUid,
                modeName = prefs[Keys.MODE] ?: StudyMode.POMODORO.name,
                subject = prefs[Keys.SUBJECT] ?: "",
                subjectId = prefs[Keys.SUBJECT_ID] ?: "",
                topicId = prefs[Keys.TOPIC_ID] ?: "",
                topicTitle = prefs[Keys.TOPIC_TITLE] ?: "",
                notes = prefs[Keys.NOTES] ?: "",
                focusMinutes = prefs[Keys.FOCUS_MIN] ?: 25,
                breakMinutes = prefs[Keys.BREAK_MIN] ?: 5,
                isBreakPhase = prefs[Keys.IS_BREAK] ?: false,
                sessionIndex = prefs[Keys.SESSION_IDX] ?: 1,
                isRunning = isRunning,
                startedAtEpochMs = prefs[Keys.STARTED_AT] ?: 0L,
                accumulatedSeconds = accumulated,
                sessionToken = prefs[Keys.SESSION_TOKEN] ?: ""
            )
        }.getOrNull()
    }

    suspend fun clear() {
        runCatching {
            context.verdantTimerStore.edit { it.clear() }
        }
    }
}
