package com.fridgepet.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fridgepet.app.data.local.FoodItemEntity
import com.fridgepet.app.data.local.PetProfileEntity
import com.fridgepet.app.data.local.WasteEventEntity
import com.fridgepet.app.data.remote.RescueRecipeDto
import com.fridgepet.app.data.remote.SyncStatus
import com.fridgepet.app.data.repository.EditableScannedItem
import com.fridgepet.app.data.repository.FridgeRepository
import com.fridgepet.app.domain.EvolutionStage
import com.fridgepet.app.domain.MoodSnapshot
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.domain.PetState
import com.fridgepet.app.domain.ShelfType
import com.fridgepet.app.data.remote.ChatMessageDto
import com.fridgepet.app.sync.CitySimulationBroadcaster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChefChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val attachedRecipes: List<RescueRecipeDto> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis(),
)

data class FridgeUiState(
    val isLoaded: Boolean = false,
    val petProfile: PetProfileEntity = PetProfileEntity(),
    val species: PetSpecies = PetSpecies.MOCHI,
    val mood: MoodSnapshot = MoodSnapshot(
        state = PetState.HUNGRY,
        evolutionStage = EvolutionStage.STAGE_1,
        expiredCount = 0,
        expiringSoonCount = 0,
        activeItemCount = 0,
        hasCozyScarf = false,
    ),
    val activeItems: List<FoodItemEntity> = emptyList(),
    val needsAttentionItems: List<FoodItemEntity> = emptyList(),
    val weeklyEvents: List<WasteEventEntity> = emptyList(),
    val allEvents: List<WasteEventEntity> = emptyList(),
    val savedAedThisWeek: Double = 0.0,
    val savedGramsThisWeek: Int = 0,
    val rescuedCountThisWeek: Int = 0,
    val wastedCountThisWeek: Int = 0,
    val isScanning: Boolean = false,
    val scanMerchant: String = "",
    val scanSafetyNote: String = "AI expiry dates are estimates (est.) — always smell, inspect, and check before eating.",
    val scanIsDemoFallback: Boolean = false,
    val editableScannedItems: List<EditableScannedItem> = emptyList(),
    val isSavingItems: Boolean = false,
    val isLoadingRecipes: Boolean = false,
    val rescueRecipes: List<RescueRecipeDto> = emptyList(),
    val recipesIsDemoFallback: Boolean = false,
    val recipeChatbotMessage: String? = null,
    val chatMessages: List<ChefChatMessage> = listOf(
        ChefChatMessage(
            isUser = false,
            text = "Hey, I'm Yuzu! 🍣 Your personal AI culinary buddy. What are we cooking today? Ask me how to make any dish, get 15-minute rescue recipes, or tell me what ingredients you have in your fridge!",
        )
    ),
    val isGeminiLiveConnected: Boolean = false,
    val errorMessage: String? = null,
    val shouldShowSaveMochiPrompt: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LocalOnly,
)

private data class TransientState(
    val isScanning: Boolean = false,
    val scanMerchant: String = "",
    val scanSafetyNote: String = "AI expiry dates are estimates (est.) — always smell, inspect, and check before eating.",
    val scanIsDemoFallback: Boolean = false,
    val editableScannedItems: List<EditableScannedItem> = emptyList(),
    val isSavingItems: Boolean = false,
    val isLoadingRecipes: Boolean = false,
    val rescueRecipes: List<RescueRecipeDto> = emptyList(),
    val recipesIsDemoFallback: Boolean = false,
    val recipeChatbotMessage: String? = null,
    val chatMessages: List<ChefChatMessage> = listOf(
        ChefChatMessage(
            isUser = false,
            text = "Hey, I'm Yuzu! 🍣 Your personal AI culinary buddy. What are we cooking today? Ask me how to make any dish, get 15-minute rescue recipes, or tell me what ingredients you have in your fridge!",
        )
    ),
    val isGeminiLiveConnected: Boolean = false,
    val errorMessage: String? = null,
    val backupPromptDismissedInSession: Boolean = false,
)

private data class RepoData(
    val profileOrNull: PetProfileEntity?,
    val activeItems: List<FoodItemEntity>,
    val weeklyEvents: List<WasteEventEntity>,
    val allEvents: List<WasteEventEntity>,
    val syncStatus: SyncStatus,
)

class FridgeViewModel(
    private val repository: FridgeRepository,
) : ViewModel() {

    private val transient = MutableStateFlow(TransientState())

    init {
        transient.update { it.copy(isGeminiLiveConnected = repository.isGeminiLive()) }
    }

    val uiState: StateFlow<FridgeUiState> = combine(
        combine(
            repository.observePetProfile(),
            repository.observeActiveItems(),
            repository.observeCurrentWeekEvents(),
            repository.observeAllEvents(),
            repository.syncStatus,
        ) { profileOrNull, activeItems, weeklyEvents, allEvents, syncStatus ->
            RepoData(profileOrNull, activeItems, weeklyEvents, allEvents, syncStatus)
        },
        transient,
    ) { repo, transientState ->
        val profile = repo.profileOrNull ?: PetProfileEntity()
        val activeItems = repo.activeItems
        val weeklyEvents = repo.weeklyEvents
        val allEvents = repo.allEvents
        val syncStatus = repo.syncStatus
        val species = PetSpecies.fromId(profile.speciesId)
        val mood = repository.computeCurrentMood(profile, activeItems)
        val attention = activeItems.filter {
            PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) <= 2
        }
        val rescuedEvents = weeklyEvents.filter { it.rescued }
        val wastedEvents = weeklyEvents.filter { !it.rescued }
        val hasReachedMilestone = rescuedEvents.size >= 2 || profile.consecutiveGoodWeeks >= 1 || mood.state == PetState.CELEBRATING
        val shouldShowBackup = profile.onboarded &&
            !profile.isAccountLinked &&
            profile.backupPromptCount < 3 &&
            hasReachedMilestone &&
            !transientState.backupPromptDismissedInSession

        FridgeUiState(
            isLoaded = true,
            petProfile = profile,
            species = species,
            mood = mood,
            activeItems = activeItems,
            needsAttentionItems = attention,
            weeklyEvents = weeklyEvents,
            allEvents = allEvents,
            savedAedThisWeek = rescuedEvents.sumOf { it.priceAed },
            savedGramsThisWeek = rescuedEvents.sumOf { it.estimatedGrams },
            rescuedCountThisWeek = rescuedEvents.size,
            wastedCountThisWeek = wastedEvents.size,
            isScanning = transientState.isScanning,
            scanMerchant = transientState.scanMerchant,
            scanSafetyNote = transientState.scanSafetyNote,
            scanIsDemoFallback = transientState.scanIsDemoFallback,
            editableScannedItems = transientState.editableScannedItems,
            isSavingItems = transientState.isSavingItems,
            isLoadingRecipes = transientState.isLoadingRecipes,
            rescueRecipes = transientState.rescueRecipes,
            recipesIsDemoFallback = transientState.recipesIsDemoFallback,
            recipeChatbotMessage = transientState.recipeChatbotMessage,
            chatMessages = transientState.chatMessages,
            isGeminiLiveConnected = transientState.isGeminiLiveConnected,
            errorMessage = transientState.errorMessage,
            shouldShowSaveMochiPrompt = shouldShowBackup,
            syncStatus = syncStatus,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FridgeUiState(),
    )

    fun completeOnboarding(
        species: PetSpecies,
        customName: String,
        notificationHour: Int = 9,
        notificationMinute: Int = 0,
        seedDemoGroceries: Boolean = true,
        ownerFirstName: String = "",
        ownerLastName: String = "",
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(
                species,
                customName,
                notificationHour,
                notificationMinute,
                seedDemoGroceries,
                ownerFirstName,
                ownerLastName,
            )
        }
    }

    fun updateOwnerDetails(firstName: String, lastName: String, email: String? = null) {
        viewModelScope.launch {
            repository.updateOwnerDetails(firstName, lastName, email)
        }
    }

    fun pamperPet() {
        com.fridgepet.app.analytics.AnalyticsManager.logPetPampered(uiState.value.mood.state.name)
        CitySimulationBroadcaster.emit("PET_PAMPER", mapOf("mood" to uiState.value.mood.state.name, "details" to "Pet cheered and pampered!"))
        viewModelScope.launch {
            repository.pamperPetCheer()
        }
    }

    fun analyzeImage(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
        onDone: () -> Unit,
    ) {
        CitySimulationBroadcaster.emit("SCAN_START", mapOf("scanMode" to scanMode, "details" to "Analyzing receipt image with Gemini AI..."))
        viewModelScope.launch {
            transient.update { it.copy(isScanning = true, errorMessage = null) }
            runCatching {
                repository.scanReceiptOrFridge(imageBase64, mimeType, scanMode)
            }.onSuccess { response ->
                applyScanResponse(response, onDone)
            }.onFailure { err ->
                val userMessage = err.message?.takeIf { it.isNotBlank() }
                    ?: "We couldn't read that photo right now. Please try again."
                CitySimulationBroadcaster.emit("SCAN_FAILED", mapOf("error" to userMessage))
                transient.update {
                    it.copy(
                        isScanning = false,
                        errorMessage = userMessage,
                    )
                }
            }
        }
    }

    fun runSampleUaeScan(scanMode: String, onDone: () -> Unit) {
        CitySimulationBroadcaster.emit("SCAN_START", mapOf("scanMode" to scanMode, "details" to "Loading sample receipt..."))
        viewModelScope.launch {
            transient.update { it.copy(isScanning = true, errorMessage = null) }
            runCatching {
                repository.scanSampleReceiptOrFridge(scanMode)
            }.onSuccess { response ->
                applyScanResponse(response, onDone)
            }.onFailure { err ->
                transient.update {
                    it.copy(
                        isScanning = false,
                        errorMessage = err.message ?: "Could not load sample receipt.",
                    )
                }
            }
        }
    }

    fun reportScanError(message: String) {
        transient.update { it.copy(isScanning = false, errorMessage = message) }
    }

    private fun applyScanResponse(
        response: com.fridgepet.app.data.remote.ParseReceiptResponse,
        onDone: () -> Unit,
    ) {
        val editable = response.items.map { dto ->
            val isFood = dto.isFood && !isNonFoodKeyword(dto.cleanName, dto.rawLabel)
            EditableScannedItem(
                localId = UUID.randomUUID().toString(),
                cleanName = dto.cleanName,
                rawLabel = dto.rawLabel,
                quantityLabel = dto.quantityLabel,
                shelf = runCatching { ShelfType.valueOf(dto.shelf.uppercase()) }
                    .getOrDefault(ShelfType.FRIDGE),
                shelfLifeDays = dto.shelfLifeDays.coerceIn(1, 365),
                priceAed = dto.priceAed,
                storageTip = dto.storageTip,
                isFood = isFood,
                selected = isFood,
            )
        }
        CitySimulationBroadcaster.emit(
            "SCAN_DONE",
            mapOf(
                "itemCount" to editable.size,
                "merchant" to response.merchantName,
                "details" to "Scanned ${editable.size} items from ${response.merchantName}"
            )
        )
        transient.update {
            it.copy(
                isScanning = false,
                scanMerchant = response.merchantName,
                scanSafetyNote = response.safetyNote,
                scanIsDemoFallback = response.isDemoFallback,
                editableScannedItems = editable,
            )
        }
        onDone()
    }

    fun updateScannedItem(
        localId: String,
        transform: (EditableScannedItem) -> EditableScannedItem,
    ) {
        transient.update { state ->
            state.copy(
                editableScannedItems = state.editableScannedItems.map {
                    if (it.localId == localId) transform(it) else it
                }
            )
        }
    }

    fun addBlankScannedItem() {
        val blank = EditableScannedItem(
            localId = UUID.randomUUID().toString(),
            cleanName = "",
            rawLabel = "Manual entry",
            quantityLabel = "1 pc",
            shelf = ShelfType.FRIDGE,
            shelfLifeDays = 4,
            priceAed = 10.0,
            storageTip = "Keep sealed and check freshness before eating.",
            selected = true,
        )
        transient.update { it.copy(editableScannedItems = it.editableScannedItems + blank) }
    }

    fun startManualEntry(onReady: () -> Unit) {
        val blank = EditableScannedItem(
            localId = UUID.randomUUID().toString(),
            cleanName = "",
            rawLabel = "Manual entry",
            quantityLabel = "1 pc",
            shelf = ShelfType.FRIDGE,
            shelfLifeDays = 4,
            priceAed = 10.0,
            storageTip = "Keep sealed and check freshness before eating.",
            selected = true,
        )
        transient.update {
            it.copy(
                scanMerchant = "Manual Entry",
                scanSafetyNote = "AI expiry dates are estimates (est.) — always smell, inspect, and check before eating.",
                scanIsDemoFallback = false,
                editableScannedItems = listOf(blank),
            )
        }
        onReady()
    }

    fun removeScannedItem(localId: String) {
        transient.update { state ->
            state.copy(
                editableScannedItems = state.editableScannedItems.filterNot { it.localId == localId }
            )
        }
    }

    fun clearAllScannedItems() {
        transient.update { it.copy(editableScannedItems = emptyList()) }
    }

    fun selectAllScannedItems(select: Boolean) {
        transient.update { state ->
            state.copy(
                editableScannedItems = state.editableScannedItems.map { it.copy(selected = select) }
            )
        }
    }

    fun updateFoodItem(item: FoodItemEntity) {
        viewModelScope.launch {
            repository.updateFoodItem(item)
        }
    }

    fun clearAllInventory() {
        viewModelScope.launch {
            repository.clearAllInventoryItems()
        }
    }

    fun saveReviewedItems(onSaved: () -> Unit) {
        if (transient.value.isSavingItems) return
        val items = transient.value.editableScannedItems
        CitySimulationBroadcaster.emit(
            "ITEMS_SAVED",
            mapOf("itemCount" to items.size, "details" to "Saved ${items.size} food items to Pantry")
        )
        transient.update { it.copy(isSavingItems = true) }
        viewModelScope.launch {
            try {
                repository.saveReviewedItems(items)
                transient.update { it.copy(editableScannedItems = emptyList(), isSavingItems = false) }
                onSaved()
            } catch (err: Exception) {
                transient.update {
                    it.copy(
                        isSavingItems = false,
                        errorMessage = err.message ?: "Could not save items right now.",
                    )
                }
            }
        }
    }

    fun markItemUsed(item: FoodItemEntity) {
        viewModelScope.launch { repository.markItemUsed(item) }
    }

    fun moveToFreezer(item: FoodItemEntity) {
        viewModelScope.launch { repository.moveToFreezer(item) }
    }

    fun markItemWasted(item: FoodItemEntity) {
        viewModelScope.launch { repository.markItemWasted(item) }
    }

    fun loadRescueRecipes() {
        val snapshot = uiState.value
        val urgent = snapshot.needsAttentionItems.ifEmpty { snapshot.activeItems.take(4) }
        if (urgent.isEmpty()) {
            transient.update { it.copy(rescueRecipes = emptyList()) }
            return
        }
        CitySimulationBroadcaster.emit("RECIPE_START", mapOf("details" to "Brewing rescue recipes for expiring items..."))
        viewModelScope.launch {
            transient.update { it.copy(isLoadingRecipes = true, errorMessage = null) }
            runCatching {
                repository.suggestRescueRecipes(urgent)
            }.onSuccess { response ->
                CitySimulationBroadcaster.emit(
                    "RECIPE_DONE",
                    mapOf("recipeCount" to response.recipes.size, "details" to "Prepared ${response.recipes.size} rescue recipes")
                )
                transient.update {
                    it.copy(
                        isLoadingRecipes = false,
                        rescueRecipes = response.recipes,
                        recipesIsDemoFallback = response.isDemoFallback,
                    )
                }
            }.onFailure { err ->
                CitySimulationBroadcaster.emit("RECIPE_FAILED", mapOf("error" to (err.message ?: "Could not load rescue recipes.")))
                transient.update {
                    it.copy(
                        isLoadingRecipes = false,
                        errorMessage = err.message ?: "Could not load rescue recipes.",
                    )
                }
            }
        }
    }

    fun isGeminiKeyConfigured(): Boolean = repository.isGeminiLive()
    fun getGeminiApiKey(): String = repository.getGeminiApiKey()

    fun saveGeminiApiKey(key: String) {
        repository.saveGeminiApiKey(key)
        transient.update { it.copy(isGeminiLiveConnected = repository.isGeminiLive()) }
    }

    fun clearGeminiApiKey() {
        repository.clearGeminiApiKey()
        transient.update { it.copy(isGeminiLiveConnected = repository.isGeminiLive()) }
    }

    fun sendChefMessage(userText: String, specificItems: List<FoodItemEntity> = emptyList()) {
        val clean = userText.trim()
        if (clean.isBlank()) return

        val currentHistory = transient.value.chatMessages
        val updatedWithUser = currentHistory + ChefChatMessage(
            isUser = true,
            text = clean,
        )

        transient.update {
            it.copy(
                chatMessages = updatedWithUser,
                isLoadingRecipes = true,
                errorMessage = null,
            )
        }

        val snapshot = uiState.value
        val itemsToUse = if (specificItems.isNotEmpty()) specificItems else snapshot.activeItems

        viewModelScope.launch {
            runCatching {
                val dtoList = updatedWithUser.map {
                    ChatMessageDto(
                        role = if (it.isUser) "user" else "model",
                        content = it.text,
                    )
                }
                repository.chatWithYuzu(dtoList, itemsToUse)
            }.onSuccess { response ->
                val finalHistory = updatedWithUser + ChefChatMessage(
                    isUser = false,
                    text = response.reply,
                    attachedRecipes = response.suggestedRecipes,
                )
                transient.update {
                    it.copy(
                        chatMessages = finalHistory,
                        isLoadingRecipes = false,
                        rescueRecipes = if (response.suggestedRecipes.isNotEmpty()) response.suggestedRecipes else it.rescueRecipes,
                        recipesIsDemoFallback = response.isDemoFallback,
                        recipeChatbotMessage = response.reply,
                        isGeminiLiveConnected = repository.isGeminiLive(),
                    )
                }
            }.onFailure { err ->
                val errorReply = ChefChatMessage(
                    isUser = false,
                    text = "Oops! I ran into a small hiccup connecting to my culinary kitchen (${err.message}). Could you try saying that again?",
                )
                transient.update {
                    it.copy(
                        chatMessages = updatedWithUser + errorReply,
                        isLoadingRecipes = false,
                        errorMessage = err.message,
                    )
                }
            }
        }
    }

    fun generateCustomAiRecipe(prompt: String = "", specificItems: List<FoodItemEntity> = emptyList()) {
        val snapshot = uiState.value
        val itemsToUse = if (specificItems.isNotEmpty()) {
            specificItems
        } else if (snapshot.activeItems.isNotEmpty()) {
            snapshot.activeItems
        } else {
            emptyList()
        }

        viewModelScope.launch {
            transient.update { it.copy(isLoadingRecipes = true, errorMessage = null, recipeChatbotMessage = null) }
            runCatching {
                repository.suggestCustomAiRecipes(prompt = prompt, items = itemsToUse)
            }.onSuccess { response ->
                transient.update {
                    it.copy(
                        isLoadingRecipes = false,
                        rescueRecipes = response.recipes,
                        recipesIsDemoFallback = response.isDemoFallback,
                        recipeChatbotMessage = response.chatbotMessage,
                    )
                }
            }.onFailure { err ->
                transient.update {
                    it.copy(
                        isLoadingRecipes = false,
                        errorMessage = err.message ?: "Could not generate recipe.",
                    )
                }
            }
        }
    }

    fun updatePetName(name: String) {
        viewModelScope.launch {
            repository.updatePetName(name)
        }
    }

    fun updatePetSpecies(species: PetSpecies, updateNameToDefault: Boolean = false) {
        CitySimulationBroadcaster.emit(
            "PET_SWITCH",
            mapOf("species" to species.name, "displayName" to species.displayName, "details" to "Character switched to ${species.displayName}")
        )
        viewModelScope.launch {
            repository.updatePetSpecies(species, updateNameToDefault)
        }
    }

    fun updateNotificationTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateNotificationTime(hour, minute)
        }
    }

    fun updateNotificationHour(hour: Int) {
        updateNotificationTime(hour, 0)
    }

    fun resetPantryToDemo() {
        viewModelScope.launch {
            repository.resetPantryToDemo()
        }
    }

    fun markRecipeCooked(recipe: RescueRecipeDto, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.markRecipeCooked(recipe.usedIngredients)
            onDone()
        }
    }

    fun linkGoogleAccount(email: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) return
        viewModelScope.launch {
            repository.linkGoogleAccount(cleanEmail)
            transient.update { it.copy(backupPromptDismissedInSession = true) }
        }
    }

    fun unlinkAccount() {
        viewModelScope.launch {
            repository.unlinkAccount()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.syncNow()
        }
    }

    fun dismissBackupPrompt() {
        viewModelScope.launch {
            repository.dismissBackupPrompt()
            transient.update { it.copy(backupPromptDismissedInSession = true) }
        }
    }

    fun celebrateZeroWasteWeek() {
        viewModelScope.launch {
            repository.recordZeroWasteWeekCelebration()
        }
    }

    fun refreshPetDialogue() {
        viewModelScope.launch {
            repository.refreshPetDialogue()
        }
    }

    fun updatePrimaryCurrency(currencyCode: String) {
        viewModelScope.launch {
            repository.updatePrimaryCurrency(currencyCode)
        }
    }

    fun clearError() {
        transient.update { it.copy(errorMessage = null) }
    }

    private fun isNonFoodKeyword(cleanName: String, rawLabel: String): Boolean {
        val text = "$cleanName $rawLabel".lowercase()
        val keywords = listOf(
            "tissue", "soap", "detergent", "fairy", "shampoo", "bag", "cleaner",
            "bleach", "paper", "foil", "wrap", "sponge", "wipe", "napkin", "towel",
            "battery", "bulb", "candle", "pan", "plate", "cup", "dishwash"
        )
        return keywords.any { text.contains(it) }
    }

    class Factory(private val repository: FridgeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FridgeViewModel(repository) as T
        }
    }
}
