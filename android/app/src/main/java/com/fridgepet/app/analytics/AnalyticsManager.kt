package com.fridgepet.app.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Clean facade for Firebase Analytics and local event telemetry.
 *
 * PRIVACY GUARANTEE:
 * In compliance with Google Play Store Developer Guidelines & GDPR/UAE PDP Law,
 * NO Personally Identifiable Information (PII) such as real names, email addresses,
 * or phone numbers are ever logged into analytics event parameters.
 */
object AnalyticsManager {
    private const val TAG = "FridgePetAnalytics"
    private var firebaseAnalytics: FirebaseAnalytics? = null

    fun initialize(context: Context) {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                firebaseAnalytics = FirebaseAnalytics.getInstance(context)
                Log.d(TAG, "Firebase Analytics initialized")
            } else {
                Log.d(TAG, "Firebase not yet initialized. Operating in local telemetry mode.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Analytics initialization fallback: ${e.message}")
        }
    }

    private fun logEvent(eventName: String, params: Map<String, Any?> = emptyMap()) {
        Log.d(TAG, "Telemetry Event: $eventName | $params")
        try {
            if (firebaseAnalytics != null) {
                val bundle = Bundle().apply {
                    params.forEach { (key, value) ->
                        when (value) {
                            is String -> putString(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Double -> putDouble(key, value)
                            is Float -> putFloat(key, value)
                            is Boolean -> putBoolean(key, value)
                            else -> putString(key, value?.toString() ?: "")
                        }
                    }
                }
                firebaseAnalytics?.logEvent(eventName, bundle)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to log event $eventName: ${e.message}")
        }
    }

    // ───────────────────────────────────────────────
    // 1. Onboarding & Account Funnel
    // ───────────────────────────────────────────────
    fun logOnboardingStarted() {
        logEvent("onboarding_started")
    }

    fun logOnboardingCompleted(species: String, petName: String, hasOwnerName: Boolean) {
        logEvent(
            "onboarding_completed",
            mapOf(
                "pet_species" to species,
                "has_custom_pet_name" to (petName != species),
                "has_owner_name" to hasOwnerName,
            )
        )
    }

    fun logAccountLinked(method: String) {
        logEvent("account_linked", mapOf("method" to method))
    }

    // ───────────────────────────────────────────────
    // 2. Core Food Loop (Value Creation & Waste Prevention)
    // ───────────────────────────────────────────────
    fun logReceiptScanned(itemCount: Int, source: String, success: Boolean) {
        logEvent(
            "receipt_scanned",
            mapOf(
                "item_count" to itemCount,
                "scan_source" to source,
                "success" to success,
            )
        )
    }

    fun logItemRescued(priceAed: Double, daysBeforeExpiry: Long) {
        logEvent(
            "item_rescued",
            mapOf(
                "price_aed" to priceAed,
                "days_before_expiry" to daysBeforeExpiry,
            )
        )
    }

    fun logItemWasted(priceAed: Double, shelf: String, daysExpired: Long) {
        logEvent(
            "item_wasted",
            mapOf(
                "price_aed" to priceAed,
                "shelf" to shelf,
                "days_expired" to daysExpired,
            )
        )
    }

    fun logItemMovedToFreezer() {
        logEvent("item_moved_to_freezer")
    }

    // ───────────────────────────────────────────────
    // 3. Pet Engagement & Retention
    // ───────────────────────────────────────────────
    fun logPetPampered(moodState: String) {
        logEvent("pet_pampered", mapOf("mood_state" to moodState))
    }

    fun logPetLevelUp(newLevel: Int, evolutionStage: String) {
        logEvent(
            "pet_level_up",
            mapOf(
                "new_level" to newLevel,
                "evolution_stage" to evolutionStage,
            )
        )
    }

    // ───────────────────────────────────────────────
    // 4. Chef Yuzu Rescue Recipes
    // ───────────────────────────────────────────────
    fun logRecipeSuggested(itemCount: Int, isAiGenerated: Boolean) {
        logEvent(
            "recipe_suggested",
            mapOf(
                "items_used_count" to itemCount,
                "is_ai_generated" to isAiGenerated,
            )
        )
    }

    fun logRecipeCooked(recipeTitle: String, prepTime: String) {
        logEvent(
            "recipe_cooked",
            mapOf(
                "recipe_title" to recipeTitle,
                "prep_time" to prepTime,
            )
        )
    }

    fun logChefChatMessageSent(messageLength: Int) {
        logEvent("chef_chat_sent", mapOf("length" to messageLength))
    }

    // ───────────────────────────────────────────────
    // 5. User Properties
    // ───────────────────────────────────────────────
    fun setUserProperties(currency: String, species: String, level: Int) {
        try {
            firebaseAnalytics?.setUserProperty("primary_currency", currency)
            firebaseAnalytics?.setUserProperty("companion_species", species)
            firebaseAnalytics?.setUserProperty("companion_level", level.toString())
        } catch (_: Exception) {}
    }
}
