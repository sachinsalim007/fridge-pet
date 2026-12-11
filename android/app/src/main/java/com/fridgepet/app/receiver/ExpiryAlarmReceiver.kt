package com.fridgepet.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.fridgepet.app.FridgePetApp
import com.fridgepet.app.data.local.FridgeDatabase
import com.fridgepet.app.domain.PetMoodEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Exact alarm receiver that wakes up the device at the user's chosen alert time.
 * Uses a wake lock and AlarmClockInfo to guarantee execution even in deep Doze mode
 * and when the screen is locked and the app is closed.
 */
class ExpiryAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()

        // Acquire a partial wake lock to guarantee CPU stays active while processing
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "fridgepet:alarm_receiver_wakelock",
        )?.apply {
            setReferenceCounted(false)
            acquire(15_000L) // 15-second safety limit
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = FridgeDatabase.getInstance(context).fridgeDao()
                val profile = dao.getPetProfileOnce()

                val prefs = context.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE)
                val targetHour = profile?.notificationHour ?: prefs.getInt("pref_notification_hour", 9)
                val targetMinute = profile?.notificationMinute ?: prefs.getInt("pref_notification_minute", 0)

                // If system just booted up, restore the scheduled alarm and exit
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    FridgePetApp.scheduleExactDailyAlarm(
                        context,
                        targetHour,
                        targetMinute,
                    )
                    return@launch
                }

                val pushEnabled = prefs.getBoolean("pref_push_notifications_enabled", true)
                val expiryAlertsEnabled = prefs.getBoolean("pref_expiry_alerts_enabled", true)

                if (pushEnabled) {
                    // Check active items for short-shelf or expired food
                    val items = dao.getActiveItemsOnce()
                    val petName = profile?.name ?: "Mochi"
                    val expired = if (expiryAlertsEnabled) {
                        items.filter { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) < 0 }
                    } else {
                        emptyList()
                    }
                    val soon = if (expiryAlertsEnabled) {
                        items.filter { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) in 0..2 }
                    } else {
                        emptyList()
                    }

                    val (title, body) = when {
                        expired.isNotEmpty() -> {
                            val expiredNames = expired.take(2).joinToString { it.name }
                            "🚨 $petName has a tummy ache!" to "Oh no! $expiredNames expired — check your fridge."
                        }
                        soon.isNotEmpty() -> {
                            val soonNames = soon.take(2).joinToString { it.name }
                            "⏰ $petName is checking the fridge!" to "$petName is nervous about $soonNames expiring soon — time for a rescue recipe?"
                        }
                        items.isNotEmpty() -> {
                            "✨ $petName checked the fridge!" to "All ${items.size} groceries look fresh and crisp today. Great job keeping waste at zero!"
                        }
                        else -> {
                            "❄️ $petName is looking around!" to "Your fridge is empty! Scan a receipt anytime to keep your shelves stocked."
                        }
                    }

                    FridgePetApp.sendNotification(context, title, body)
                }

                // Reschedule for next day at the exact same hour and minute
                FridgePetApp.scheduleExactDailyAlarm(
                    context,
                    targetHour,
                    targetMinute,
                )
            } finally {
                try {
                    wakeLock?.let {
                        if (it.isHeld) it.release()
                    }
                } catch (e: Exception) {
                    // Safe ignore
                }
                pendingResult.finish()
            }
        }
    }
}
