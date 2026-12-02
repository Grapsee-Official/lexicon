package com.lexicon

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

/** A single, opt-in local reminder. Inexact alarms respect battery saving and Doze. */
object DailyWordReminder {
    const val ACTION_OPEN = "com.lexicon.OPEN_DAILY_WORD"
    const val ACTION_ALARM = "com.lexicon.DAILY_WORD_ALARM"
    private const val CHANNEL = "lexora_daily_word"
    private const val PREFS = "lexora_daily_reminder"
    private const val NOTIFICATION_ID = 2026

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun allowed(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(context, 101, Intent(context, DailyWordReminderReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun scheduleNext(context: Context) {
        val now = System.currentTimeMillis()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
        }
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, alarmIntent(context))
    }

    fun enable(context: Context): Boolean {
        if (!allowed(context)) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL, "Daily word", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "One local reminder from your vocabulary library each day."
                    })
            }
            scheduleNext(context)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
            true
        }.getOrDefault(false)
    }

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", false).apply()
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun restore(context: Context) {
        if (enabled(context)) runCatching { scheduleNext(context) }
    }

    fun deliver(context: Context) {
        if (!enabled(context)) return
        restore(context)
        if (!allowed(context)) return
        val launch = PendingIntent.getActivity(context, 102,
            Intent(context, MainActivity::class.java).setAction(ACTION_OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("A little letter from Lexora")
            .setContentText("A new word awaits in your library.")
            .setContentIntent(launch)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}


/** An independent opt-in study reminder. No word data is put into notifications. */
object StudyReminder {
    const val ACTION_OPEN = "com.lexicon.OPEN_STUDY_PLAN"
    const val ACTION_ALARM = "com.lexicon.STUDY_ALARM"
    private const val CHANNEL = "lexora_study"
    private const val PREFS = "lexora_study_reminder"
    private const val NOTIFICATION_ID = 2027

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun allowed(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)
            if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(context, 103,
            Intent(context, DailyWordReminderReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private val weekdays = listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")
    fun practiceDays(context: Context): Set<String> =
        context.getSharedPreferences("learning",Context.MODE_PRIVATE)
            .getStringSet("practiceDays",weekdays.toSet()).orEmpty().intersect(weekdays.toSet())
    fun hour(context: Context): Int = context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getInt("hour",18).coerceIn(0,23)
    fun minute(context: Context): Int = context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getInt("minute",0).coerceIn(0,59)
    fun setTime(context: Context, hour: Int, minute: Int): Boolean {
        val store = context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        val oldHour = hour(context); val oldMinute = minute(context)
        if (!store.edit().putInt("hour",hour.coerceIn(0,23)).putInt("minute",minute.coerceIn(0,59)).commit()) return false
        if (!enabled(context) || reschedule(context)) return true
        store.edit().putInt("hour",oldHour).putInt("minute",oldMinute).commit()
        reschedule(context)
        return false
    }
    private fun scheduleNext(context: Context) {
        val days = practiceDays(context)
        val manager = context.getSystemService(AlarmManager::class.java)
        if (days.isEmpty()) { manager.cancel(alarmIntent(context)); return }
        val now = System.currentTimeMillis()
        // Use a fresh local calendar for each candidate to honour daylight-saving transitions.
        val candidate = (0..7).asSequence().map { offset ->
            Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR,offset)
                set(Calendar.HOUR_OF_DAY,hour(context)); set(Calendar.MINUTE,minute(context))
                set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0)
            }
        }.firstOrNull { it.timeInMillis > now && weekdays[it.get(Calendar.DAY_OF_WEEK)-1] in days }
        if (candidate == null) manager.cancel(alarmIntent(context))
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,candidate.timeInMillis,alarmIntent(context))
    }
    fun reschedule(context: Context): Boolean =
        runCatching { if (enabled(context)) scheduleNext(context); true }.getOrDefault(false)

    fun enable(context: Context): Boolean {
        if (!allowed(context)) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL, "Study reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "A local reminder to visit your personal study plan."
                    })
            }
            scheduleNext(context)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
            true
        }.getOrDefault(false)
    }

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", false).apply()
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun restore(context: Context) { reschedule(context) }

    fun deliver(context: Context) {
        if (!enabled(context)) return
        restore(context)
        val today = weekdays[Calendar.getInstance().get(Calendar.DAY_OF_WEEK)-1]
        if (!allowed(context) || today !in practiceDays(context)) return
        val launch = PendingIntent.getActivity(context, 104,
            Intent(context, MainActivity::class.java).setAction(ACTION_OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("A moment at your study desk")
            .setContentText("Visit your study plan and revisit a few words.")
            .setContentIntent(launch).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT).build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}

class DailyWordReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            DailyWordReminder.ACTION_ALARM -> DailyWordReminder.deliver(context)
            StudyReminder.ACTION_ALARM -> StudyReminder.deliver(context)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                DailyWordReminder.restore(context)
                StudyReminder.restore(context)
            }
        }
    }
}
