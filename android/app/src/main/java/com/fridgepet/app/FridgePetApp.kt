package com.fridgepet.app

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fridgepet.app.data.local.FridgeDatabase
import com.fridgepet.app.data.remote.CombinedFridgeAiClient
import com.fridgepet.app.data.repository.FridgeRepository
import com.fridgepet.app.receiver.ExpiryAlarmReceiver
import com.fridgepet.app.worker.ExpiryCheckWorker
import java.time.Duration
import java.time.LocalDateTime
import java.util.Calendar
import java.util.concurrent.TimeUnit

class FridgePetApp : Application() {

    val database by lazy { FridgeDatabase.getInstance(this) }
    val aiClient by lazy {
        CombinedFridgeAiClient(
            context = this,
            firebaseBaseUrl = BuildConfig.FRIDGE_PET_API_BASE_URL,
        )
    }
    val repository by lazy { FridgeRepository(database.fridgeDao(), aiClient, this) }

    override fun onCreate() {
        super.onCreate()
        com.fridgepet.app.analytics.AnalyticsManager.initialize(this)
        createNotificationChannel()
        val prefs = getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE)
        val savedHour = prefs.getInt("pref_notification_hour", 9)
        val savedMinute = prefs.getInt("pref_notification_minute", 0)
        scheduleExactDailyAlarm(this, savedHour, savedMinute)
        scheduleDailyExpiryCheck(this, savedHour, savedMinute)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_EXPIRY_ALERTS,
                "Fridge Pet Expiry Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts from your Fridge Pet when groceries are about to expire."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_EXPIRY_ALERTS = "expiry_alerts"
        const val WORK_NAME_EXPIRY_CHECK = "fridge_pet_expiry_check"
        const val NOTIFICATION_ID_EXPIRY = 2001
        const val ALARM_REQUEST_CODE = 3001

        /**
         * Schedules an exact alarm using Android AlarmManager.
         * Fires precisely at [preferredHour]:[preferredMinute], waking the device even from Doze mode.
         */
        fun scheduleExactDailyAlarm(
            context: Context,
            preferredHour: Int = 9,
            preferredMinute: Int = 0,
        ) {
            val cleanHour = preferredHour.coerceIn(0, 23)
            val cleanMinute = preferredMinute.coerceIn(0, 59)

            // Persist the user's preferred alert time so app restart/boot restores it
            val prefs = context.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE)
            prefs.edit()
                .putInt("pref_notification_hour", cleanHour)
                .putInt("pref_notification_minute", cleanMinute)
                .apply()

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ExpiryAlarmReceiver::class.java).apply {
                action = "com.fridgepet.app.CHECK_EXPIRY"
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, cleanHour)
                set(Calendar.MINUTE, cleanMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val targetMillis = target.timeInMillis

            // AlarmClockInfo guarantees waking up from deep Doze mode when screen is locked
            val showIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showPendingIntent = PendingIntent.getActivity(
                context,
                1002,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            try {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(targetMillis, showPendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } catch (e: Throwable) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            targetMillis,
                            pendingIntent,
                        )
                    } else {
                        alarmManager.setExact(
                            AlarmManager.RTC_WAKEUP,
                            targetMillis,
                            pendingIntent,
                        )
                    }
                } catch (e2: Throwable) {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        targetMillis,
                        pendingIntent,
                    )
                }
            }
        }

        fun areNotificationsEnabled(context: Context): Boolean {
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            }
            return true
        }

        fun sendNotification(
            context: Context,
            title: String,
            body: String,
            notificationId: Int = NOTIFICATION_ID_EXPIRY,
        ): Boolean {
            if (!areNotificationsEnabled(context)) {
                return false
            }

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1001,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(
                context,
                CHANNEL_EXPIRY_ALERTS,
            )
                .setSmallIcon(R.drawable.ic_stat_fridge_pet)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
                return true
            } catch (e: SecurityException) {
                return false
            }
        }

        fun scheduleDailyExpiryCheck(
            context: Context,
            preferredHour: Int = 9,
            preferredMinute: Int = 0,
        ) {
            val now = LocalDateTime.now()
            val targetHour = preferredHour.coerceIn(0, 23)
            val targetMinute = preferredMinute.coerceIn(0, 59)
            var target = now.withHour(targetHour).withMinute(targetMinute).withSecond(0).withNano(0)
            if (target.isBefore(now)) {
                target = target.plusDays(1)
            }
            val initialDelayMs = Duration.between(now, target).toMillis().coerceAtLeast(0L)

            val request = PeriodicWorkRequestBuilder<ExpiryCheckWorker>(
                repeatInterval = 24,
                repeatIntervalTimeUnit = TimeUnit.HOURS,
            )
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_EXPIRY_CHECK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        /**
         * Triggers an immediate one-time expiry check, bypassing periodic WorkManager delays.
         * Ideal for user testing and verifying notifications on the device right away.
         */
        fun triggerImmediateExpiryCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<ExpiryCheckWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
