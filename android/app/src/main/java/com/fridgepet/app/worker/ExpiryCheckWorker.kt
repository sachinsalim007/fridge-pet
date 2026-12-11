package com.fridgepet.app.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fridgepet.app.FridgePetApp
import com.fridgepet.app.MainActivity
import com.fridgepet.app.data.local.FridgeDatabase
import com.fridgepet.app.domain.PetMoodEngine

class ExpiryCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE)
        val pushEnabled = prefs.getBoolean("pref_push_notifications_enabled", true)
        val expiryAlertsEnabled = prefs.getBoolean("pref_expiry_alerts_enabled", true)
        if (!pushEnabled || !expiryAlertsEnabled) {
            return Result.success()
        }

        val dao = FridgeDatabase.getInstance(applicationContext).fridgeDao()
        val profile = dao.getPetProfileOnce() ?: return Result.success()
        if (!profile.onboarded) return Result.success()

        val items = dao.getActiveItemsOnce()
        val expired = items.filter { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) < 0 }
        val soon = items.filter { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) in 0..2 }

        if (expired.isEmpty() && soon.isEmpty()) {
            return Result.success()
        }

        val title = if (expired.isNotEmpty()) {
            "🚨 ${profile.name} has a tummy ache!"
        } else {
            "⏰ ${profile.name} is checking the fridge!"
        }

        val body = buildString {
            if (expired.isNotEmpty()) {
                val expiredNames = expired.take(2).joinToString { it.name }
                append("Oh no! $expiredNames expired. ")
            }
            if (soon.isNotEmpty()) {
                val soonNames = soon.take(2).joinToString { it.name }
                append("${profile.name} is nervous about $soonNames — time for a rescue recipe?")
            }
        }.trim()

        FridgePetApp.sendNotification(applicationContext, title, body)
        return Result.success()
    }
}
