package com.fridgepet.app.data.repository

import com.fridgepet.app.FridgePetApp
import com.fridgepet.app.analytics.AnalyticsManager
import com.fridgepet.app.data.local.ApiKeyStorage
import com.fridgepet.app.data.local.FoodItemEntity
import com.fridgepet.app.data.local.FridgeDao
import com.fridgepet.app.data.local.ItemStatus
import com.fridgepet.app.data.local.PetProfileEntity
import com.fridgepet.app.data.local.WasteEventEntity
import com.fridgepet.app.data.remote.ChatMessageDto
import com.fridgepet.app.data.remote.ChefChatRequest
import com.fridgepet.app.data.remote.ChefChatResponse
import com.fridgepet.app.data.remote.CombinedFridgeAiClient
import com.fridgepet.app.data.remote.DemoFallbackAiService
import com.fridgepet.app.data.remote.ExpiringIngredientDto
import com.fridgepet.app.data.remote.FridgeAiService
import com.fridgepet.app.data.remote.ParseReceiptResponse
import com.fridgepet.app.data.remote.PetDialogueRequest
import com.fridgepet.app.data.remote.RescueRecipesResponse
import com.fridgepet.app.data.remote.FirestoreSyncManager
import com.fridgepet.app.data.remote.SyncStatus
import com.fridgepet.app.domain.MoodSnapshot
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.domain.PetState
import com.fridgepet.app.domain.ShelfType
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class EditableScannedItem(
    val localId: String,
    val cleanName: String,
    val rawLabel: String,
    val quantityLabel: String,
    val shelf: ShelfType,
    val shelfLifeDays: Int,
    val priceAed: Double,
    val storageTip: String,
    val isFood: Boolean = true,
    val selected: Boolean = true,
)

class FridgeRepository(
    private val dao: FridgeDao,
    private val aiService: FridgeAiService,
    private val context: Context? = null,
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val syncManager: FirestoreSyncManager? = context?.let { FirestoreSyncManager(it, dao) }
    val syncStatus: StateFlow<SyncStatus> = syncManager?.syncStatus
        ?: MutableStateFlow(SyncStatus.LocalOnly)

    init {
        repoScope.launch {
            val profile = dao.getPetProfileOnce()
            if (profile?.isAccountLinked == true && !profile.linkedAccountEmail.isNullOrBlank()) {
                syncManager?.startRealtimeSync(profile.linkedAccountEmail, repoScope)
            }
        }
    }

    fun observeActiveItems(): Flow<List<FoodItemEntity>> = dao.observeActiveItems()

    fun observePetProfile(): Flow<PetProfileEntity?> = dao.observePetProfile()

    fun observeCurrentWeekEvents(): Flow<List<WasteEventEntity>> =
        dao.observeWeeklyEvents(currentWeekStartEpochDay())

    fun observeAllEvents(): Flow<List<WasteEventEntity>> = dao.observeAllEvents()

    suspend fun completeOnboarding(
        species: PetSpecies,
        customName: String,
        notificationHour: Int = 9,
        notificationMinute: Int = 0,
        seedDemoGroceries: Boolean = true,
        ownerFirstName: String = "",
        ownerLastName: String = "",
    ) {
        val cleanName = customName.trim().ifBlank { species.displayName }
        val cleanFirst = ownerFirstName.trim()
        val cleanLast = ownerLastName.trim()
        val existing = dao.getPetProfileOnce() ?: PetProfileEntity()
        dao.upsertPetProfile(
            existing.copy(
                id = 1,
                speciesId = species.id,
                name = cleanName,
                ownerFirstName = cleanFirst,
                ownerLastName = cleanLast,
                onboarded = true,
                notificationHour = notificationHour.coerceIn(0, 23),
                notificationMinute = notificationMinute.coerceIn(0, 59),
                lastDialogue = if (cleanFirst.isNotBlank()) {
                    "Hi $cleanFirst! I'm $cleanName. Scan a receipt anytime and I'll watch over your shelves!"
                } else {
                    "Hi! I'm $cleanName. Scan a receipt anytime and I'll watch over your shelves!"
                },
                lastDialogueUpdatedMs = System.currentTimeMillis(),
            )
        )

        AnalyticsManager.logOnboardingCompleted(
            species = species.displayName,
            petName = cleanName,
            hasOwnerName = cleanFirst.isNotBlank(),
        )

        if (seedDemoGroceries && dao.getActiveItemsOnce().isEmpty()) {
            seedDemoGroceries()
        }
    }

    suspend fun scanReceiptOrFridge(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
    ): ParseReceiptResponse = aiService.parseReceipt(imageBase64, mimeType, scanMode)

    suspend fun scanSampleReceiptOrFridge(scanMode: String): ParseReceiptResponse =
        DemoFallbackAiService.parseReceipt("", "image/jpeg", scanMode)

    suspend fun saveReviewedItems(items: List<EditableScannedItem>) {
        val today = LocalDate.now().toEpochDay()
        val entities = items
            .filter { it.selected && it.cleanName.isNotBlank() }
            .map { item ->
                FoodItemEntity(
                    syncId = java.util.UUID.randomUUID().toString(),
                    name = item.cleanName.trim(),
                    rawLabel = item.rawLabel.trim(),
                    quantityLabel = item.quantityLabel.trim().ifBlank { "1 unit" },
                    shelf = item.shelf,
                    expiryEpochDay = today + item.shelfLifeDays.coerceIn(1, 365),
                    priceAed = item.priceAed.coerceAtLeast(0.0),
                    storageTip = item.storageTip.trim(),
                    status = ItemStatus.ACTIVE,
                )
            }
        if (entities.isNotEmpty()) {
            dao.insertItems(entities)
            refreshPetDialogue()
            AnalyticsManager.logReceiptScanned(
                itemCount = entities.size,
                source = "receipt_review",
                success = true,
            )
            val profile = dao.getPetProfileOnce()
            val email = profile?.linkedAccountEmail
            if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
                repoScope.launch {
                    for (entity in entities) {
                        syncManager?.pushItem(email, entity)
                    }
                }
            }
        }
    }

    suspend fun updateFoodItem(item: FoodItemEntity) {
        val updated = if (item.syncId.isBlank()) {
            item.copy(syncId = "${item.name.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")}_${item.addedAtEpochMs}")
        } else {
            item
        }
        dao.updateItem(updated)
        refreshPetDialogue()
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushItem(email, updated)
            }
        }
    }

    suspend fun clearAllInventoryItems() {
        val all = dao.getAllItemsOnce()
        dao.clearAllItems()
        refreshPetDialogue()
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
            repoScope.launch {
                for (item in all) {
                    syncManager?.deleteItem(email, item)
                }
            }
        }
    }

    suspend fun markItemUsed(item: FoodItemEntity) {
        val now = System.currentTimeMillis()
        val updated = item.copy(
            syncId = if (item.syncId.isBlank()) "${item.name.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")}_${item.addedAtEpochMs}" else item.syncId,
            status = ItemStatus.USED,
            resolvedAtEpochMs = now,
        )
        dao.updateItem(updated)
        val event = WasteEventEntity(
            syncId = java.util.UUID.randomUUID().toString(),
            itemName = item.name,
            priceAed = item.priceAed,
            estimatedGrams = 350,
            rescued = true,
            weekStartEpochDay = currentWeekStartEpochDay(),
            timestampEpochMs = now,
        )
        dao.insertWasteEvent(event)
        triggerBriefCelebration()
        refreshPetDialogue()
        AnalyticsManager.logItemRescued(
            priceAed = item.priceAed,
            daysBeforeExpiry = PetMoodEngine.daysUntilExpiry(item.expiryEpochDay).toLong(),
        )
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushItem(email, updated)
                syncManager?.pushWasteEvent(email, event)
            }
        }
    }

    suspend fun moveToFreezer(item: FoodItemEntity) {
        val today = LocalDate.now().toEpochDay()
        val extendedExpiry = maxOf(item.expiryEpochDay, today) + 90L // Extends by 3 months (+90 days) per PRD
        val updated = item.copy(
            syncId = if (item.syncId.isBlank()) "${item.name.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")}_${item.addedAtEpochMs}" else item.syncId,
            shelf = ShelfType.FREEZER,
            expiryEpochDay = extendedExpiry,
            storageTip = "Frozen in time (+3 months)! Thaw in fridge before cooking.",
        )
        dao.updateItem(updated)
        triggerBriefCelebration()
        refreshPetDialogue()
        AnalyticsManager.logItemMovedToFreezer()
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushItem(email, updated)
            }
        }
    }

    suspend fun markItemWasted(item: FoodItemEntity) {
        val now = System.currentTimeMillis()
        val updated = item.copy(
            syncId = if (item.syncId.isBlank()) "${item.name.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")}_${item.addedAtEpochMs}" else item.syncId,
            status = ItemStatus.WASTED,
            resolvedAtEpochMs = now,
        )
        dao.updateItem(updated)
        val event = WasteEventEntity(
            syncId = java.util.UUID.randomUUID().toString(),
            itemName = item.name,
            priceAed = item.priceAed,
            estimatedGrams = 350,
            rescued = false,
            weekStartEpochDay = currentWeekStartEpochDay(),
            timestampEpochMs = now,
        )
        dao.insertWasteEvent(event)
        refreshPetDialogue()
        AnalyticsManager.logItemWasted(
            priceAed = item.priceAed,
            shelf = item.shelf.displayName,
            daysExpired = (-PetMoodEngine.daysUntilExpiry(item.expiryEpochDay)).toLong(),
        )
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        if (profile?.isAccountLinked == true && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushItem(email, updated)
                syncManager?.pushWasteEvent(email, event)
            }
        }
    }

    suspend fun markRecipeCooked(usedIngredientNames: List<String>) {
        val active = dao.getActiveItemsOnce()
        val normalizedTargets = usedIngredientNames.map { it.trim().lowercase() }
        val matched = active.filter { entity ->
            val name = entity.name.lowercase()
            normalizedTargets.any { target -> name.contains(target) || target.contains(name) }
        }
        val now = System.currentTimeMillis()
        val profile = dao.getPetProfileOnce()
        val email = profile?.linkedAccountEmail
        val isLinked = profile?.isAccountLinked == true && !email.isNullOrBlank()

        matched.forEach { entity ->
            val updated = entity.copy(status = ItemStatus.USED, resolvedAtEpochMs = now)
            dao.updateItem(updated)
            val event = WasteEventEntity(
                syncId = java.util.UUID.randomUUID().toString(),
                itemName = entity.name,
                priceAed = entity.priceAed,
                estimatedGrams = 350,
                rescued = true,
                weekStartEpochDay = currentWeekStartEpochDay(),
                timestampEpochMs = now,
            )
            dao.insertWasteEvent(event)
            if (isLinked && email != null) {
                repoScope.launch {
                    syncManager?.pushItem(email, updated)
                    syncManager?.pushWasteEvent(email, event)
                }
            }
        }
        triggerBriefCelebration()
        refreshPetDialogue()
    }

    suspend fun suggestRescueRecipes(expiringItems: List<FoodItemEntity>): RescueRecipesResponse {
        val profile = dao.getPetProfileOnce() ?: PetProfileEntity()
        val mood = computeCurrentMood(profile, dao.getActiveItemsOnce())
        val cleanExpiringNames = expiringItems.map { it.name.trim().lowercase() }

        // 1. Check local Room cache first (Instant response & zero API token cost)
        if (cleanExpiringNames.isNotEmpty()) {
            val cachedList = dao.getAllCachedRecipesOnce()
            val matchedCached = cachedList.filter { cached ->
                val tokens = cached.ingredientTokens.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
                tokens.any { token -> cleanExpiringNames.any { it.contains(token) || token.contains(it) } }
            }
            if (matchedCached.size >= 2) {
                AnalyticsManager.logRecipeSuggested(cleanExpiringNames.size, isAiGenerated = false)
                return RescueRecipesResponse(
                    recipes = matchedCached.take(4).map { cached ->
                        com.fridgepet.app.data.remote.RescueRecipeDto(
                            title = cached.title,
                            prepMinutes = cached.prepMinutes,
                            usedIngredients = cached.usedIngredients.split("|").filter { it.isNotBlank() },
                            extraStaples = cached.extraStaples.split("|").filter { it.isNotBlank() },
                            steps = cached.steps.split("|").filter { it.isNotBlank() },
                            petCheerLine = cached.petCheerLine.ifBlank { "⚡ Chef Yuzu's instant recipe from your cookbook!" },
                        )
                    },
                    isDemoFallback = false,
                    chatbotMessage = "⚡ Loaded instantly from Chef Yuzu's cookbook! (Matches your available ingredients)",
                )
            }
        }

        // 2. Generate via AI service if not in cache
        val payloadItems = expiringItems.map {
            ExpiringIngredientDto(
                name = it.name,
                daysUntilExpiry = PetMoodEngine.daysUntilExpiry(it.expiryEpochDay),
                shelf = it.shelf.name,
                quantityLabel = it.quantityLabel,
            )
        }
        val response = aiService.suggestRescueRecipes(
            petName = profile.name,
            petState = mood.state,
            expiringItems = payloadItems,
        )

        // 3. Auto-cache newly returned AI recipes into Room for instant future reuse
        if (response.recipes.isNotEmpty()) {
            AnalyticsManager.logRecipeSuggested(cleanExpiringNames.size, isAiGenerated = true)
            val newEntities = response.recipes.map { dto ->
                com.fridgepet.app.data.local.CachedRecipeEntity(
                    title = dto.title,
                    prepMinutes = dto.prepMinutes,
                    usedIngredients = dto.usedIngredients.joinToString("|"),
                    extraStaples = dto.extraStaples.joinToString("|"),
                    steps = dto.steps.joinToString("|"),
                    petCheerLine = dto.petCheerLine,
                    ingredientTokens = dto.usedIngredients.joinToString(",") { it.trim().lowercase() },
                )
            }
            dao.insertCachedRecipes(newEntities)
        }

        return response
    }

    suspend fun suggestCustomAiRecipes(prompt: String, items: List<FoodItemEntity>): RescueRecipesResponse {
        val profile = dao.getPetProfileOnce() ?: PetProfileEntity()
        val mood = computeCurrentMood(profile, dao.getActiveItemsOnce())
        val payloadItems = items.map {
            ExpiringIngredientDto(
                name = it.name,
                daysUntilExpiry = PetMoodEngine.daysUntilExpiry(it.expiryEpochDay),
                shelf = it.shelf.name,
                quantityLabel = it.quantityLabel,
            )
        }
        return aiService.suggestCustomRecipes(
            petName = profile.name,
            petState = mood.state,
            userPrompt = prompt,
            availableItems = payloadItems,
        )
    }

    fun isGeminiLive(): Boolean {
        return (aiService as? CombinedFridgeAiClient)?.isGeminiLive()
            ?: (context?.let { ApiKeyStorage.isKeyConfigured(it) } ?: false)
    }

    fun getGeminiApiKey(): String {
        return context?.let { ApiKeyStorage.getApiKey(it) } ?: ""
    }

    fun saveGeminiApiKey(key: String) {
        context?.let { ApiKeyStorage.saveApiKey(it, key) }
    }

    fun clearGeminiApiKey() {
        context?.let { ApiKeyStorage.clearApiKey(it) }
    }

    suspend fun chatWithYuzu(
        conversation: List<ChatMessageDto>,
        availableItems: List<FoodItemEntity>,
    ): ChefChatResponse {
        val ingredientNames = availableItems.map { it.name }
        return aiService.chatWithYuzu(
            ChefChatRequest(
                conversation = conversation,
                availableIngredients = ingredientNames,
            )
        )
    }

    suspend fun refreshPetDialogue() {
        val profile = dao.getPetProfileOnce() ?: return
        val active = dao.getActiveItemsOnce()
        val mood = computeCurrentMood(profile, active)
        val soonNames = active
            .filter { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) in 0..2 }
            .map { it.name }
            .take(5)

        val line = aiService.getPetDialogue(
            PetDialogueRequest(
                petName = profile.name,
                petState = mood.state.name,
                evolutionStage = mood.evolutionStage.stageNumber,
                expiringSoonNames = soonNames,
                expiredCount = mood.expiredCount,
                totalItems = mood.activeItemCount,
                savedAedThisWeek = 0.0,
            )
        )
        val updated = profile.copy(
            lastDialogue = line,
            lastDialogueUpdatedMs = System.currentTimeMillis(),
        )
        dao.upsertPetProfile(updated)
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    suspend fun recordZeroWasteWeekCelebration() {
        val profile = dao.getPetProfileOnce() ?: PetProfileEntity()
        val nextGoodWeeks = profile.consecutiveGoodWeeks + 1
        val updated = profile.copy(
            consecutiveGoodWeeks = nextGoodWeeks,
            celebratingUntilEpochMs = System.currentTimeMillis() + 6 * 60 * 60 * 1000L,
        )
        dao.upsertPetProfile(updated)
        refreshPetDialogue()
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    suspend fun linkGoogleAccount(email: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) return
        val profile = dao.getPetProfileOnce() ?: return
        val updated = profile.copy(
            isAccountLinked = true,
            linkedAccountEmail = cleanEmail,
        )
        dao.upsertPetProfile(updated)
        refreshPetDialogue()
        syncManager?.startRealtimeSync(cleanEmail, repoScope)
        syncManager?.pushProfile(cleanEmail, updated)
    }

    suspend fun unlinkAccount() {
        val profile = dao.getPetProfileOnce() ?: return
        dao.upsertPetProfile(
            profile.copy(
                isAccountLinked = false,
                linkedAccountEmail = null,
            )
        )
        refreshPetDialogue()
        syncManager?.stopSync()
    }

    suspend fun syncNow() {
        val profile = dao.getPetProfileOnce() ?: return
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            syncManager?.syncNow(email)
        }
    }

    suspend fun dismissBackupPrompt() {
        val profile = dao.getPetProfileOnce() ?: return
        dao.upsertPetProfile(
            profile.copy(
                backupPromptCount = profile.backupPromptCount + 1,
            )
        )
    }

    suspend fun updatePetName(name: String) {
        val clean = name.trim().ifBlank { return }
        val profile = dao.getPetProfileOnce() ?: return
        val updated = profile.copy(name = clean)
        dao.upsertPetProfile(updated)
        refreshPetDialogue()
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    suspend fun updatePetSpecies(species: PetSpecies, updateNameToDefault: Boolean = false) {
        val profile = dao.getPetProfileOnce() ?: return
        val currentSpecies = PetSpecies.fromId(profile.speciesId)
        val shouldUpdateName = updateNameToDefault || profile.name.isBlank() || profile.name.equals(currentSpecies.displayName, ignoreCase = true)
        val newName = if (shouldUpdateName) species.displayName else profile.name
        val updated = profile.copy(speciesId = species.id, name = newName)
        dao.upsertPetProfile(updated)
        refreshPetDialogue()
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    suspend fun updateNotificationTime(hour: Int, minute: Int) {
        val cleanHour = hour.coerceIn(0, 23)
        val cleanMinute = minute.coerceIn(0, 59)
        val profile = dao.getPetProfileOnce() ?: return
        dao.upsertPetProfile(profile.copy(notificationHour = cleanHour, notificationMinute = cleanMinute))
        context?.let { ctx: Context ->
            FridgePetApp.scheduleExactDailyAlarm(ctx, cleanHour, cleanMinute)
        }
    }

    suspend fun updateNotificationHour(hour: Int) {
        updateNotificationTime(hour, 0)
    }

    suspend fun updatePrimaryCurrency(currencyCode: String) {
        val clean = currencyCode.trim().uppercase().ifBlank { "AED" }
        val profile = dao.getPetProfileOnce() ?: return
        val updated = profile.copy(primaryCurrency = clean)
        dao.upsertPetProfile(updated)
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    suspend fun updateOwnerDetails(firstName: String, lastName: String, email: String? = null) {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val profile = dao.getPetProfileOnce() ?: return
        val cleanEmail = email?.trim()?.ifBlank { null } ?: profile.linkedAccountEmail
        val updated = profile.copy(
            ownerFirstName = cleanFirst,
            ownerLastName = cleanLast,
            linkedAccountEmail = cleanEmail,
            isAccountLinked = !cleanEmail.isNullOrBlank(),
        )
        dao.upsertPetProfile(updated)
        refreshPetDialogue()
        if (!cleanEmail.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.startRealtimeSync(cleanEmail, repoScope)
                syncManager?.pushProfile(cleanEmail, updated)
            }
        }
    }

    suspend fun resetPantryToDemo() {
        dao.clearAllItems()
        seedDemoGroceries()
        refreshPetDialogue()
    }

    private suspend fun seedDemoGroceries() {
        val today = LocalDate.now().toEpochDay()
        dao.insertItems(
            listOf(
                FoodItemEntity(
                    syncId = "demo_chicken_breast",
                    name = "chicken breast",
                    rawLabel = "CHKN BRST 1KG",
                    quantityLabel = "1 kg",
                    shelf = ShelfType.FRIDGE,
                    expiryEpochDay = today + 1,
                    priceAed = 26.50,
                    storageTip = "Keep on the bottom shelf or freeze extra portions today.",
                ),
                FoodItemEntity(
                    syncId = "demo_baby_spinach",
                    name = "baby spinach",
                    rawLabel = "ORG SPINACH 200G",
                    quantityLabel = "200 g",
                    shelf = ShelfType.FRIDGE,
                    expiryEpochDay = today + 2,
                    priceAed = 12.00,
                    storageTip = "Slip a dry paper towel into the bag to prevent wilting.",
                ),
                FoodItemEntity(
                    syncId = "demo_fresh_milk",
                    name = "fresh milk",
                    rawLabel = "ALMARAI FF 1L",
                    quantityLabel = "1 L",
                    shelf = ShelfType.FRIDGE,
                    expiryEpochDay = today + 4,
                    priceAed = 7.25,
                    storageTip = "Store on a middle shelf instead of the warm door.",
                ),
                FoodItemEntity(
                    syncId = "demo_arabic_flatbread",
                    name = "arabic flatbread",
                    rawLabel = "خبز عربي 6PCS",
                    quantityLabel = "6 pcs",
                    shelf = ShelfType.PANTRY,
                    expiryEpochDay = today + 3,
                    priceAed = 3.00,
                    storageTip = "Freeze leftover bread flat and toast directly from frozen.",
                ),
            )
        )
        dao.insertCachedRecipes(
            listOf(
                com.fridgepet.app.data.local.CachedRecipeEntity(
                    title = "Crispy Chicken & Spinach Skillet",
                    prepMinutes = 15,
                    usedIngredients = "Chicken breast|Baby spinach",
                    extraStaples = "Olive oil|Garlic|Black pepper|Salt",
                    steps = "Slice chicken breast thinly into bite-sized strips.|Heat olive oil in a pan over medium-high heat with minced garlic.|Sear chicken for 5-6 minutes until golden.|Toss in fresh baby spinach for the last 60 seconds until gently wilted.|Season with a pinch of sea salt and serve warm.",
                    petCheerLine = "High protein and zero waste! Mochi approves!",
                    ingredientTokens = "chicken,breast,spinach,baby",
                ),
                com.fridgepet.app.data.local.CachedRecipeEntity(
                    title = "Creamy Garlic Milk Toast",
                    prepMinutes = 10,
                    usedIngredients = "Arabic flatbread|Fresh milk",
                    extraStaples = "Butter|Garlic powder|Pinch of salt",
                    steps = "Gently warm milk with a dab of butter and garlic powder.|Tear flatbread into pieces and lightly soak in the warm seasoned milk for 20 seconds.|Toast on a hot skillet until edges turn golden and crisp.|Sprinkle with herbs and enjoy a comforting breakfast.",
                    petCheerLine = "Saved both milk and bread before their expiry date!",
                    ingredientTokens = "bread,flatbread,arabic,milk,fresh",
                ),
                com.fridgepet.app.data.local.CachedRecipeEntity(
                    title = "10-Minute Spinach & Flatbread Pizza",
                    prepMinutes = 12,
                    usedIngredients = "Baby spinach|Arabic flatbread",
                    extraStaples = "Tomato paste or ketchup|Cheese or labneh|Olive oil",
                    steps = "Preheat oven or pan to medium.|Spread tomato paste or labneh over flatbread base.|Top generously with fresh baby spinach and a sprinkle of cheese or zaatar.|Bake for 6-8 minutes until crust is crispy and toppings are bubbling.",
                    petCheerLine = "Crispy, savory, and ready in minutes!",
                    ingredientTokens = "spinach,baby,bread,flatbread,arabic",
                ),
                com.fridgepet.app.data.local.CachedRecipeEntity(
                    title = "Chicken Shawarma Wrap with Flatbread",
                    prepMinutes = 15,
                    usedIngredients = "Chicken breast|Arabic flatbread",
                    extraStaples = "Yogurt or labneh|Cumin|Paprika|Lemon",
                    steps = "Season sliced chicken with cumin, paprika, salt, and lemon.|Pan-sear chicken on high heat for 6-7 minutes until charred and juicy.|Warm flatbread lightly on the pan.|Wrap chicken with a spoon of labneh and sliced vegetables.",
                    petCheerLine = "Homemade street-style wrap that saved AED 25!",
                    ingredientTokens = "chicken,breast,bread,flatbread,arabic",
                ),
            )
        )
    }

    suspend fun pamperPetCheer() {
        val profile = dao.getPetProfileOnce() ?: return
        val updated = profile.copy(
            celebratingUntilEpochMs = System.currentTimeMillis() + 30_000L,
        )
        dao.upsertPetProfile(updated)
        val email = profile.linkedAccountEmail
        if (profile.isAccountLinked && !email.isNullOrBlank()) {
            repoScope.launch {
                syncManager?.pushProfile(email, updated)
            }
        }
    }

    private suspend fun triggerBriefCelebration() {
        val profile = dao.getPetProfileOnce() ?: return
        val remainingActive = dao.getActiveItemsOnce()
        val hasExpired = remainingActive.any { PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) < 0 }
        if (!hasExpired) {
            val updated = profile.copy(
                celebratingUntilEpochMs = System.currentTimeMillis() + 45_000L,
            )
            dao.upsertPetProfile(updated)
            val email = profile.linkedAccountEmail
            if (profile.isAccountLinked && !email.isNullOrBlank()) {
                repoScope.launch {
                    syncManager?.pushProfile(email, updated)
                }
            }
        }
    }

    fun computeCurrentMood(
        profile: PetProfileEntity,
        activeItems: List<FoodItemEntity>,
    ): MoodSnapshot {
        return PetMoodEngine.computeMood(
            expiryDatesEpochDay = activeItems.map { it.expiryEpochDay },
            consecutiveGoodWeeks = profile.consecutiveGoodWeeks,
            celebratingUntilEpochMs = profile.celebratingUntilEpochMs,
        )
    }

    companion object {
        fun currentWeekStartEpochDay(today: LocalDate = LocalDate.now()): Long {
            return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        }
    }
}
