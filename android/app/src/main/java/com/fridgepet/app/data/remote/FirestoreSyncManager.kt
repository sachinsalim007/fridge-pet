package com.fridgepet.app.data.remote

import android.content.Context
import android.util.Log
import com.fridgepet.app.data.local.FoodItemEntity
import com.fridgepet.app.data.local.FridgeDao
import com.fridgepet.app.data.local.ItemStatus
import com.fridgepet.app.data.local.PetProfileEntity
import com.fridgepet.app.data.local.WasteEventEntity
import com.fridgepet.app.domain.ShelfType
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed class SyncStatus {
    object LocalOnly : SyncStatus()
    data class AwaitingConfig(val message: String) : SyncStatus()
    object Connecting : SyncStatus()
    object Syncing : SyncStatus()
    data class Synced(val lastSyncEpochMs: Long, val itemCount: Int) : SyncStatus()
    data class Error(val message: String) : SyncStatus()
}

/**
 * Free Cloud Sync Manager powered by Cloud Firestore (Spark Tier).
 * Reconciles local Room SQLite cache with remote user collections:
 * 1. `users/{sanitizedEmail}/food_items/{docId}` - Groceries inventory
 * 2. `users/{sanitizedEmail}/profile/companion` - Pet state, streaks, celebration, currency (EXCLUDES daily alert time)
 * 3. `users/{sanitizedEmail}/waste_events/{docId}` - Recipe rescues & waste reports
 *
 * Runs 100% offline-first: Room is always the immediate source of truth,
 * while Firestore synchronizes changes in the background across devices in real time.
 */
class FirestoreSyncManager(
    private val context: Context,
    private val dao: FridgeDao,
) {
    private val tag = "FirestoreSyncManager"

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.LocalOnly)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var itemsListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null
    private var eventsListener: ListenerRegistration? = null
    private var activeEmail: String? = null

    /**
     * Checks if Firebase is initialized. If google-services.json has not been placed yet,
     * this returns false gracefully without throwing errors.
     */
    fun isFirebaseAvailable(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (e: Throwable) {
            Log.w(tag, "Firebase not initialized: ${e.message}")
            false
        }
    }

    private fun getFirestore(): FirebaseFirestore? {
        return if (isFirebaseAvailable()) {
            try {
                FirebaseFirestore.getInstance()
            } catch (e: Throwable) {
                Log.w(tag, "Failed to get Firestore instance: ${e.message}")
                null
            }
        } else {
            null
        }
    }

    private fun sanitizeEmail(email: String): String {
        return email.trim().lowercase()
            .replace(".", "_")
            .replace("@", "-at-")
            .replace(Regex("[^a-z0-9_-]"), "")
    }

    private fun makeDocId(name: String, addedAtEpochMs: Long): String {
        val cleanName = name.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")
        return "${cleanName}_$addedAtEpochMs"
    }

    private fun getEffectiveDocId(item: FoodItemEntity): String {
        return if (item.syncId.isNotBlank()) {
            item.syncId
        } else {
            makeDocId(item.name, item.addedAtEpochMs)
        }
    }

    private fun getEffectiveEventId(event: WasteEventEntity): String {
        return if (event.syncId.isNotBlank()) {
            event.syncId
        } else {
            val cleanName = event.itemName.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")
            "${cleanName}_${event.timestampEpochMs}"
        }
    }

    /**
     * Begins real-time two-way synchronization for the given account email.
     */
    fun startRealtimeSync(email: String, scope: CoroutineScope) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            _syncStatus.value = SyncStatus.LocalOnly
            return
        }

        activeEmail = cleanEmail

        if (!isFirebaseAvailable()) {
            _syncStatus.value = SyncStatus.AwaitingConfig(
                "Cloud ready. Download google-services.json from Firebase Console to android/app/"
            )
            return
        }

        val db = getFirestore() ?: return
        val userKey = sanitizeEmail(cleanEmail)

        _syncStatus.value = SyncStatus.Connecting

        // Detach existing listeners if any
        stopSync()

        // 1. Initial push of local state (items, profile, events) to Firestore
        scope.launch(Dispatchers.IO) {
            pushFullInventoryInternal(cleanEmail, db)
            val currentProfile = dao.getPetProfileOnce()
            if (currentProfile != null) {
                pushProfileInternal(cleanEmail, currentProfile, db)
            }
            pushFullWasteEventsInternal(cleanEmail, db)
        }

        // 2. Real-time Snapshot Listener for Food Items
        itemsListener = db.collection("users")
            .document(userKey)
            .collection("food_items")
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e(tag, "Error listening to remote food_items", error)
                    _syncStatus.value = SyncStatus.Error("Sync pause: ${error.localizedMessage ?: "Network error"}")
                    return@addSnapshotListener
                }

                if (snapshots == null) return@addSnapshotListener

                scope.launch(Dispatchers.IO) {
                    try {
                        // Handle remotely deleted documents
                        for (change in snapshots.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                val removedId = change.document.id
                                dao.deleteItemBySyncId(removedId)
                            }
                        }

                        val remoteDocs = snapshots.documents
                        var mergedCount = 0

                        for (doc in remoteDocs) {
                            val data = doc.data ?: continue
                            val syncId = doc.id
                            val name = data["name"] as? String ?: continue
                            val addedAtEpochMs = (data["addedAtEpochMs"] as? Number)?.toLong() ?: 0L
                            val rawLabel = data["rawLabel"] as? String ?: ""
                            val quantityLabel = data["quantityLabel"] as? String ?: "1 unit"
                            val shelfStr = data["shelf"] as? String ?: "FRIDGE"
                            val shelf = runCatching { ShelfType.valueOf(shelfStr) }.getOrDefault(ShelfType.FRIDGE)
                            val expiryEpochDay = (data["expiryEpochDay"] as? Number)?.toLong() ?: 0L
                            val priceAed = (data["priceAed"] as? Number)?.toDouble() ?: 0.0
                            val storageTip = data["storageTip"] as? String ?: ""
                            val statusStr = data["status"] as? String ?: "ACTIVE"
                            val status = runCatching { ItemStatus.valueOf(statusStr) }.getOrDefault(ItemStatus.ACTIVE)
                            val resolvedAtEpochMs = (data["resolvedAtEpochMs"] as? Number)?.toLong()

                            // Check local Room cache: by syncId first, then name + addedTime, then first active name
                            val existing = dao.getItemBySyncId(syncId)
                                ?: (if (addedAtEpochMs > 0L) dao.findItemByNameAndAddedTime(name, addedAtEpochMs) else null)
                                ?: dao.findFirstActiveByName(name)

                            if (existing == null) {
                                // New item from another device -> insert into local Room
                                dao.insertItems(
                                    listOf(
                                        FoodItemEntity(
                                            syncId = syncId,
                                            name = name,
                                            rawLabel = rawLabel,
                                            quantityLabel = quantityLabel,
                                            shelf = shelf,
                                            expiryEpochDay = expiryEpochDay,
                                            priceAed = priceAed,
                                            storageTip = storageTip,
                                            status = status,
                                            addedAtEpochMs = if (addedAtEpochMs > 0L) addedAtEpochMs else System.currentTimeMillis(),
                                            resolvedAtEpochMs = resolvedAtEpochMs,
                                        )
                                    )
                                )
                                mergedCount++
                            } else {
                                // Existing item -> check if ANY field has changed (name, quantity, price, shelf, expiry, status, tip)
                                val hasChanged = existing.syncId != syncId ||
                                    existing.name != name ||
                                    existing.quantityLabel != quantityLabel ||
                                    existing.priceAed != priceAed ||
                                    existing.shelf != shelf ||
                                    existing.expiryEpochDay != expiryEpochDay ||
                                    existing.storageTip != storageTip ||
                                    existing.status != status ||
                                    existing.resolvedAtEpochMs != resolvedAtEpochMs

                                if (hasChanged) {
                                    dao.updateItem(
                                        existing.copy(
                                            syncId = syncId,
                                            name = name,
                                            rawLabel = rawLabel,
                                            quantityLabel = quantityLabel,
                                            shelf = shelf,
                                            expiryEpochDay = expiryEpochDay,
                                            priceAed = priceAed,
                                            storageTip = storageTip,
                                            status = status,
                                            resolvedAtEpochMs = resolvedAtEpochMs,
                                        )
                                    )
                                    mergedCount++
                                }
                            }
                        }

                        val activeCount = dao.getActiveItemsOnce().size
                        _syncStatus.value = SyncStatus.Synced(
                            lastSyncEpochMs = System.currentTimeMillis(),
                            itemCount = activeCount,
                        )
                    } catch (e: Exception) {
                        Log.e(tag, "Failed to reconcile remote items with Room", e)
                    }
                }
            }

        // 3. Real-time Snapshot Listener for Pet Profile & Primary Currency
        // NOTE: Strictly excludes notificationHour and notificationMinute per user requirements.
        profileListener = db.collection("users")
            .document(userKey)
            .collection("profile")
            .document("companion")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                scope.launch(Dispatchers.IO) {
                    try {
                        val data = snapshot.data ?: return@launch
                        val remoteName = data["name"] as? String
                        val remoteSpecies = data["speciesId"] as? String
                        val remoteGoodWeeks = (data["consecutiveGoodWeeks"] as? Number)?.toInt()
                        val remoteCelebration = (data["celebratingUntilEpochMs"] as? Number)?.toLong()
                        val remoteDialogue = data["lastDialogue"] as? String
                        val remoteDialogueMs = (data["lastDialogueUpdatedMs"] as? Number)?.toLong()
                        val remoteCurrency = data["primaryCurrency"] as? String
                        val remoteFirstName = data["ownerFirstName"] as? String
                        val remoteLastName = data["ownerLastName"] as? String

                        val currentProfile = dao.getPetProfileOnce()

                        if (currentProfile != null) {
                            // Update SharedPreferences currency if currency was synced
                            if (!remoteCurrency.isNullOrBlank()) {
                                val prefs = context.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE)
                                val currentCurrency = prefs.getString("primary_currency_code", "AED")
                                if (currentCurrency != remoteCurrency) {
                                    prefs.edit().putString("primary_currency_code", remoteCurrency).apply()
                                }
                            }

                            val hasProfileChanged =
                                (remoteName != null && remoteName != currentProfile.name) ||
                                (remoteSpecies != null && remoteSpecies != currentProfile.speciesId) ||
                                (remoteGoodWeeks != null && remoteGoodWeeks != currentProfile.consecutiveGoodWeeks) ||
                                (remoteCelebration != null && remoteCelebration != currentProfile.celebratingUntilEpochMs) ||
                                (remoteDialogue != null && remoteDialogue != currentProfile.lastDialogue) ||
                                (remoteCurrency != null && remoteCurrency != currentProfile.primaryCurrency) ||
                                (remoteFirstName != null && remoteFirstName != currentProfile.ownerFirstName) ||
                                (remoteLastName != null && remoteLastName != currentProfile.ownerLastName)

                            if (hasProfileChanged) {
                                dao.upsertPetProfile(
                                    currentProfile.copy(
                                        name = remoteName ?: currentProfile.name,
                                        speciesId = remoteSpecies ?: currentProfile.speciesId,
                                        consecutiveGoodWeeks = remoteGoodWeeks ?: currentProfile.consecutiveGoodWeeks,
                                        celebratingUntilEpochMs = remoteCelebration ?: currentProfile.celebratingUntilEpochMs,
                                        lastDialogue = remoteDialogue ?: currentProfile.lastDialogue,
                                        lastDialogueUpdatedMs = remoteDialogueMs ?: currentProfile.lastDialogueUpdatedMs,
                                        primaryCurrency = remoteCurrency ?: currentProfile.primaryCurrency,
                                        ownerFirstName = remoteFirstName ?: currentProfile.ownerFirstName,
                                        ownerLastName = remoteLastName ?: currentProfile.ownerLastName,
                                        // NOTE: notificationHour and notificationMinute are preserved locally!
                                    )
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(tag, "Failed to reconcile companion profile", e)
                    }
                }
            }

        // 4. Real-time Snapshot Listener for Waste Events & Recipe Reports
        eventsListener = db.collection("users")
            .document(userKey)
            .collection("waste_events")
            .addSnapshotListener { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener

                scope.launch(Dispatchers.IO) {
                    try {
                        for (change in snapshots.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                dao.deleteWasteEventBySyncId(change.document.id)
                            }
                        }

                        for (doc in snapshots.documents) {
                            val data = doc.data ?: continue
                            val syncId = doc.id
                            val itemName = data["itemName"] as? String ?: continue
                            val priceAed = (data["priceAed"] as? Number)?.toDouble() ?: 0.0
                            val estimatedGrams = (data["estimatedGrams"] as? Number)?.toInt() ?: 350
                            val rescued = data["rescued"] as? Boolean ?: true
                            val weekStartEpochDay = (data["weekStartEpochDay"] as? Number)?.toLong() ?: 0L
                            val timestampEpochMs = (data["timestampEpochMs"] as? Number)?.toLong() ?: 0L

                            val existing = dao.getWasteEventBySyncId(syncId)
                            if (existing == null) {
                                dao.insertWasteEvent(
                                    WasteEventEntity(
                                        syncId = syncId,
                                        itemName = itemName,
                                        priceAed = priceAed,
                                        estimatedGrams = estimatedGrams,
                                        rescued = rescued,
                                        weekStartEpochDay = weekStartEpochDay,
                                        timestampEpochMs = timestampEpochMs,
                                    )
                                )
                            } else {
                                if (existing.itemName != itemName ||
                                    existing.priceAed != priceAed ||
                                    existing.estimatedGrams != estimatedGrams ||
                                    existing.rescued != rescued
                                ) {
                                    dao.insertWasteEvent(
                                        existing.copy(
                                            syncId = syncId,
                                            itemName = itemName,
                                            priceAed = priceAed,
                                            estimatedGrams = estimatedGrams,
                                            rescued = rescued,
                                            weekStartEpochDay = weekStartEpochDay,
                                            timestampEpochMs = timestampEpochMs,
                                        )
                                    )
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(tag, "Failed to reconcile waste events with Room", e)
                    }
                }
            }
    }

    /**
     * Pushes a newly added or updated food item to Cloud Firestore.
     */
    suspend fun pushItem(email: String, item: FoodItemEntity) = withContext(Dispatchers.IO) {
        val db = getFirestore() ?: return@withContext
        val userKey = sanitizeEmail(email)
        val docId = getEffectiveDocId(item)

        val map = hashMapOf(
            "syncId" to docId,
            "name" to item.name,
            "rawLabel" to item.rawLabel,
            "quantityLabel" to item.quantityLabel,
            "shelf" to item.shelf.name,
            "expiryEpochDay" to item.expiryEpochDay,
            "priceAed" to item.priceAed,
            "storageTip" to item.storageTip,
            "status" to item.status.name,
            "addedAtEpochMs" to item.addedAtEpochMs,
            "resolvedAtEpochMs" to item.resolvedAtEpochMs,
            "updatedAtEpochMs" to System.currentTimeMillis(),
        )

        runCatching {
            db.collection("users")
                .document(userKey)
                .collection("food_items")
                .document(docId)
                .set(map, SetOptions.merge())
                .await()
        }.onFailure {
            Log.w(tag, "Failed to push item to Firestore: ${it.message}")
        }
    }

    /**
     * Deletes a food item from Cloud Firestore.
     */
    suspend fun deleteItem(email: String, item: FoodItemEntity) = withContext(Dispatchers.IO) {
        val db = getFirestore() ?: return@withContext
        val userKey = sanitizeEmail(email)
        val docId = getEffectiveDocId(item)

        runCatching {
            db.collection("users")
                .document(userKey)
                .collection("food_items")
                .document(docId)
                .delete()
                .await()
        }.onFailure {
            Log.w(tag, "Failed to delete remote item: ${it.message}")
        }
    }

    /**
     * Pushes a recipe rescue or waste event to Cloud Firestore.
     */
    suspend fun pushWasteEvent(email: String, event: WasteEventEntity) = withContext(Dispatchers.IO) {
        val db = getFirestore() ?: return@withContext
        val userKey = sanitizeEmail(email)
        val docId = getEffectiveEventId(event)

        val map = hashMapOf(
            "syncId" to docId,
            "itemName" to event.itemName,
            "priceAed" to event.priceAed,
            "estimatedGrams" to event.estimatedGrams,
            "rescued" to event.rescued,
            "weekStartEpochDay" to event.weekStartEpochDay,
            "timestampEpochMs" to event.timestampEpochMs,
            "updatedAtEpochMs" to System.currentTimeMillis(),
        )

        runCatching {
            db.collection("users")
                .document(userKey)
                .collection("waste_events")
                .document(docId)
                .set(map, SetOptions.merge())
                .await()
        }.onFailure {
            Log.w(tag, "Failed to push waste event to Firestore: ${it.message}")
        }
    }

    /**
     * Pushes all local inventory items to Cloud Firestore.
     */
    suspend fun pushFullInventory(email: String) = withContext(Dispatchers.IO) {
        val db = getFirestore() ?: return@withContext
        pushFullInventoryInternal(email, db)
    }

    private suspend fun pushFullInventoryInternal(email: String, db: FirebaseFirestore) {
        val userKey = sanitizeEmail(email)
        val allItems = dao.getAllItemsOnce()

        runCatching {
            val batch = db.batch()
            for (item in allItems) {
                val docId = getEffectiveDocId(item)
                val docRef = db.collection("users")
                    .document(userKey)
                    .collection("food_items")
                    .document(docId)

                val map = hashMapOf(
                    "syncId" to docId,
                    "name" to item.name,
                    "rawLabel" to item.rawLabel,
                    "quantityLabel" to item.quantityLabel,
                    "shelf" to item.shelf.name,
                    "expiryEpochDay" to item.expiryEpochDay,
                    "priceAed" to item.priceAed,
                    "storageTip" to item.storageTip,
                    "status" to item.status.name,
                    "addedAtEpochMs" to item.addedAtEpochMs,
                    "resolvedAtEpochMs" to item.resolvedAtEpochMs,
                    "updatedAtEpochMs" to System.currentTimeMillis(),
                )
                batch.set(docRef, map, SetOptions.merge())
            }
            batch.commit().await()
        }.onFailure {
            Log.w(tag, "Failed to batch push full inventory: ${it.message}")
        }
    }

    private suspend fun pushFullWasteEventsInternal(email: String, db: FirebaseFirestore) {
        val userKey = sanitizeEmail(email)
        val allEvents = dao.getAllWasteEventsOnce()

        runCatching {
            val batch = db.batch()
            for (event in allEvents) {
                val docId = getEffectiveEventId(event)
                val docRef = db.collection("users")
                    .document(userKey)
                    .collection("waste_events")
                    .document(docId)

                val map = hashMapOf(
                    "syncId" to docId,
                    "itemName" to event.itemName,
                    "priceAed" to event.priceAed,
                    "estimatedGrams" to event.estimatedGrams,
                    "rescued" to event.rescued,
                    "weekStartEpochDay" to event.weekStartEpochDay,
                    "timestampEpochMs" to event.timestampEpochMs,
                    "updatedAtEpochMs" to System.currentTimeMillis(),
                )
                batch.set(docRef, map, SetOptions.merge())
            }
            batch.commit().await()
        }.onFailure {
            Log.w(tag, "Failed to batch push full waste events: ${it.message}")
        }
    }

    /**
     * Pushes companion profile (name, species, streaks, celebration, currency) to Cloud Firestore.
     * NOTE: Strictly excludes notificationHour and notificationMinute!
     */
    suspend fun pushProfile(email: String, profile: PetProfileEntity) = withContext(Dispatchers.IO) {
        val db = getFirestore() ?: return@withContext
        pushProfileInternal(email, profile, db)
    }

    private suspend fun pushProfileInternal(email: String, profile: PetProfileEntity, db: FirebaseFirestore) {
        val userKey = sanitizeEmail(email)

        val map = hashMapOf(
            "name" to profile.name,
            "speciesId" to profile.speciesId,
            "consecutiveGoodWeeks" to profile.consecutiveGoodWeeks,
            "celebratingUntilEpochMs" to profile.celebratingUntilEpochMs,
            "lastDialogue" to profile.lastDialogue,
            "lastDialogueUpdatedMs" to profile.lastDialogueUpdatedMs,
            "primaryCurrency" to profile.primaryCurrency,
            "ownerFirstName" to profile.ownerFirstName,
            "ownerLastName" to profile.ownerLastName,
            // NOTE: notificationHour and notificationMinute are NOT synced!
            "updatedAtEpochMs" to System.currentTimeMillis(),
        )

        runCatching {
            db.collection("users")
                .document(userKey)
                .collection("profile")
                .document("companion")
                .set(map, SetOptions.merge())
                .await()
        }.onFailure {
            Log.w(tag, "Failed to push profile to Firestore: ${it.message}")
        }
    }

    /**
     * Force trigger an immediate sync push and fetch across all collections.
     */
    suspend fun syncNow(email: String) = withContext(Dispatchers.IO) {
        _syncStatus.value = SyncStatus.Syncing
        val db = getFirestore()
        if (db == null) {
            _syncStatus.value = SyncStatus.AwaitingConfig(
                "Please add google-services.json to android/app/"
            )
            return@withContext
        }

        try {
            pushFullInventoryInternal(email, db)
            val currentProfile = dao.getPetProfileOnce()
            if (currentProfile != null) {
                pushProfileInternal(email, currentProfile, db)
            }
            pushFullWasteEventsInternal(email, db)

            val activeCount = dao.getActiveItemsOnce().size
            _syncStatus.value = SyncStatus.Synced(
                lastSyncEpochMs = System.currentTimeMillis(),
                itemCount = activeCount,
            )
        } catch (e: Exception) {
            _syncStatus.value = SyncStatus.Error("Sync failed: ${e.message}")
        }
    }

    /**
     * Stops listening to remote updates (e.g., when signing out or unlinking).
     */
    fun stopSync() {
        itemsListener?.remove()
        itemsListener = null
        profileListener?.remove()
        profileListener = null
        eventsListener?.remove()
        eventsListener = null
        _syncStatus.value = SyncStatus.LocalOnly
    }
}
