package com.fridgepet.app.data.remote

import android.content.Context
import com.fridgepet.app.data.local.ApiKeyStorage
import com.fridgepet.app.domain.PetState

/**
 * Intelligent Router for AI Services in Fridge Pet.
 * Automatically selects the best available engine:
 * 1. Direct Google Gemini API (when user has configured their Gemini API key)
 * 2. Firebase Cloud Functions (when remote backend is deployed)
 * 3. Smart Local Culinary Fallback (works 100% offline with zero setup)
 */
class CombinedFridgeAiClient(
    private val context: Context,
    firebaseBaseUrl: String = "",
) : FridgeAiService {

    private val directGeminiClient = DirectGeminiClient()
    private val firebaseAiClient = FirebaseAiClient(baseUrl = firebaseBaseUrl)
    private val fallbackAiService = DemoFallbackAiService

    fun isGeminiLive(): Boolean {
        return ApiKeyStorage.isKeyConfigured(context) || firebaseAiClient.isRemoteConfigured
    }

    override suspend fun chatWithYuzu(request: ChefChatRequest): ChefChatResponse {
        val apiKey = ApiKeyStorage.getApiKey(context)
        return if (apiKey.isNotBlank()) {
            runCatching {
                directGeminiClient.chatWithYuzu(request, apiKey)
            }.getOrElse {
                fallbackAiService.chatWithYuzu(request)
            }
        } else {
            fallbackAiService.chatWithYuzu(request)
        }
    }

    override suspend fun parseReceipt(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
    ): ParseReceiptResponse {
        val apiKey = ApiKeyStorage.getApiKey(context)
        var directError: Throwable? = null
        if (apiKey.isNotBlank()) {
            val result = runCatching {
                directGeminiClient.parseReceipt(imageBase64, mimeType, scanMode, apiKey)
            }.onFailure { err ->
                directError = err
            }.getOrNull()
            if (result != null && result.items.isNotEmpty() && !result.isDemoFallback) {
                return result
            }
        }

        if (firebaseAiClient.isRemoteConfigured) {
            return firebaseAiClient.parseReceipt(imageBase64, mimeType, scanMode)
        }

        throw (directError as? ReceiptScanException)
            ?: directError?.let { ReceiptScanException.genericFailure(it) }
            ?: ReceiptScanException.serviceUnavailable(scanMode)
    }

    override suspend fun suggestRescueRecipes(
        petName: String,
        petState: PetState,
        expiringItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        val apiKey = ApiKeyStorage.getApiKey(context)
        if (apiKey.isNotBlank()) {
            val prompt = "Create 2 delicious rescue recipes prioritizing these expiring ingredients: " +
                expiringItems.joinToString(", ") { "${it.name} (expires in ${it.daysUntilExpiry}d)" }
            val chatReq = ChefChatRequest(
                conversation = listOf(ChatMessageDto(role = "user", content = prompt)),
                availableIngredients = expiringItems.map { it.name },
                petName = petName,
            )
            val result = runCatching { directGeminiClient.chatWithYuzu(chatReq, apiKey) }.getOrNull()
            if (result != null && result.suggestedRecipes.isNotEmpty()) {
                return RescueRecipesResponse(
                    recipes = result.suggestedRecipes,
                    isDemoFallback = false,
                    chatbotMessage = result.reply,
                )
            }
        }

        return if (firebaseAiClient.isRemoteConfigured) {
            firebaseAiClient.suggestRescueRecipes(petName, petState, expiringItems)
        } else {
            fallbackAiService.suggestRescueRecipes(petName, petState, expiringItems)
        }
    }

    override suspend fun suggestCustomRecipes(
        petName: String,
        petState: PetState,
        userPrompt: String,
        availableItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        val apiKey = ApiKeyStorage.getApiKey(context)
        if (apiKey.isNotBlank()) {
            val chatReq = ChefChatRequest(
                conversation = listOf(ChatMessageDto(role = "user", content = userPrompt)),
                availableIngredients = availableItems.map { it.name },
                petName = petName,
            )
            val result = runCatching { directGeminiClient.chatWithYuzu(chatReq, apiKey) }.getOrNull()
            if (result != null) {
                return RescueRecipesResponse(
                    recipes = result.suggestedRecipes,
                    isDemoFallback = false,
                    chatbotMessage = result.reply,
                )
            }
        }

        return fallbackAiService.suggestCustomRecipes(petName, petState, userPrompt, availableItems)
    }

    override suspend fun getPetDialogue(request: PetDialogueRequest): String {
        return if (firebaseAiClient.isRemoteConfigured) {
            firebaseAiClient.getPetDialogue(request)
        } else {
            fallbackAiService.getPetDialogue(request)
        }
    }
}
