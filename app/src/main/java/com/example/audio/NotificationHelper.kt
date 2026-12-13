package com.example.audio

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.DateUtils
import com.example.data.UserProfile

enum class NotificationCategory(
    val channelId: String,
    val channelName: String,
    val description: String,
    val stableId: Int
) {
    FOCUS(
        channelId = "verdant_focus_reminders",
        channelName = "Focus & Pomodoro",
        description = "Focus timer completions and study session reminders",
        stableId = 1001
    ),
    HABITS_TASKS(
        channelId = "verdant_habits_tasks",
        channelName = "Habits & Tasks",
        description = "Daily habit check-ins, planned tasks, and routine reminders",
        stableId = 1002
    ),
    REWARDS(
        channelId = "verdant_rewards_achievements",
        channelName = "Rewards & Achievements",
        description = "365 Active-Day unlocks, level-ups, and achievement milestones",
        stableId = 1003
    ),
    SYNC(
        channelId = "verdant_sync_alerts",
        channelName = "Sync & Data Status",
        description = "Cloud synchronization recovery notices when pending writes need retry",
        stableId = 1004
    )
}

object NotificationHelper {

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            NotificationCategory.entries.forEach { cat ->
                val channel = NotificationChannel(
                    cat.channelId,
                    cat.channelName,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = cat.description
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isCategoryAllowed(category: NotificationCategory, profile: UserProfile?): Boolean {
        if (profile == null) return true
        if (profile.quietHoursEnabled &&
            DateUtils.isWithinQuietHours(profile.quietHoursStart, profile.quietHoursEnd)
        ) {
            return false
        }
        return when (category) {
            NotificationCategory.FOCUS -> profile.pomodoroChimeEnabled
            NotificationCategory.HABITS_TASKS -> profile.habitRemindersEnabled || profile.taskRemindersEnabled
            NotificationCategory.REWARDS -> profile.weeklyReportsEnabled || profile.reflectionRemindersEnabled
            NotificationCategory.SYNC -> true
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        body: String,
        id: Int = NotificationCategory.FOCUS.stableId,
        category: NotificationCategory = NotificationCategory.FOCUS,
        profile: UserProfile? = null,
        dedupeTag: String? = null
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        if (!isCategoryAllowed(category, profile)) return
        val builder = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
        runCatching {
            val nm = NotificationManagerCompat.from(context)
            if (!dedupeTag.isNullOrBlank()) {
                nm.notify(dedupeTag, id, builder.build())
            } else {
                nm.notify(id, builder.build())
            }
        }
    }

    fun lightHaptic(context: Context, hapticsEnabled: Boolean = true) {
        if (!hapticsEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(18L)
            }
        }
    }
}
