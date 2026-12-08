package com.fridgepet.app.data.remote

import android.util.Log
import com.fridgepet.app.BuildConfig
import com.fridgepet.app.domain.PetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class FirebaseAiClient(
    private val baseUrl: String = BuildConfig.FRIDGE_PET_API_BASE_URL,
) : FridgeAiService {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val isRemoteConfigured: Boolean
        get() = baseUrl.isNotBlank()

    override suspend fun parseReceipt(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
    ): ParseReceiptResponse {
        if (!isRemoteConfigured) {
            throw ReceiptScanException.serviceUnavailable(scanMode)
        }
        return runCatching {
            val payload = json.encodeToString(
                ParseReceiptRequest(
                    imageBase64 = imageBase64,
                    mimeType = mimeType,
                    scanMode = scanMode,
                )
            )
            val responseJson = postJson("parseReceipt", payload)
            val parsed = json.decodeFromString<ParseReceiptResponse>(responseJson)
            if (parsed.items.isEmpty()) {
                throw ReceiptScanException.unreadableImage(scanMode)
            }
            parsed
        }.getOrElse { err ->
            if (err is ReceiptScanException) throw err
            Log.w("FirebaseAiClient", "parseReceipt failed: ${err.message}", err)
            if (err is IOException) {
                throw ReceiptScanException.networkError(err)
            }
            throw ReceiptScanException.genericFailure(err)
        }
    }

    override suspend fun suggestRescueRecipes(
        petName: String,
        petState: PetState,
        expiringItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        if (!isRemoteConfigured) {
            return DemoFallbackAiService.suggestRescueRecipes(petName, petState, expiringItems)
        }
        return runCatching {
            val payload = json.encodeToString(
                RescueRecipesRequest(
                    petName = petName,
                    petState = petState.name,
                    expiringItems = expiringItems,
                )
            )
            val responseJson = postJson("suggestRescueRecipes", payload)
            json.decodeFromString<RescueRecipesResponse>(responseJson)
        }.getOrElse {
            DemoFallbackAiService.suggestRescueRecipes(petName, petState, expiringItems)
        }
    }

    override suspend fun suggestCustomRecipes(
        petName: String,
        petState: PetState,
        userPrompt: String,
        availableItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        return DemoFallbackAiService.suggestCustomRecipes(petName, petState, userPrompt, availableItems)
    }

    override suspend fun chatWithYuzu(request: ChefChatRequest): ChefChatResponse {
        if (!isRemoteConfigured) {
            return DemoFallbackAiService.chatWithYuzu(request)
        }
        return runCatching {
            val payload = json.encodeToString(request)
            val responseJson = postJson("chatWithYuzu", payload)
            json.decodeFromString<ChefChatResponse>(responseJson)
        }.getOrElse {
            DemoFallbackAiService.chatWithYuzu(request)
        }
    }

    override suspend fun getPetDialogue(request: PetDialogueRequest): String {
        if (!isRemoteConfigured) {
            return DemoFallbackAiService.getPetDialogue(request)
        }
        return runCatching {
            val payload = json.encodeToString(request)
            val responseJson = postJson("getPetDialogue", payload)
            json.decodeFromString<PetDialogueResponse>(responseJson).line
        }.getOrElse {
            DemoFallbackAiService.getPetDialogue(request)
        }
    }

    private suspend fun postJson(endpoint: String, body: String): String =
        withContext(Dispatchers.IO) {
            val normalizedBase = baseUrl.trimEnd('/')
            val request = Request.Builder()
                .url("$normalizedBase/$endpoint")
                .post(body.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: $text")
                }
                text
            }
        }
}
