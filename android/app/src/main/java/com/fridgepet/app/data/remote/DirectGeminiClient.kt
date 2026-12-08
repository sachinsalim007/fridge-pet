package com.fridgepet.app.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Direct Google Gemini API Client.
 * Connects directly to Google's Generative Language API using the user's Gemini API key.
 * Provides live multi-turn conversational reasoning with Gemini 2.5 Flash.
 */
class DirectGeminiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        private const val TAG = "DirectGeminiClient"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val PRIMARY_MODEL = "gemini-3.5-flash"
        private const val FALLBACK_MODEL = "gemini-3.8-flash"

        private const val YUZU_SYSTEM_INSTRUCTION = """
You are Chef Yuzu, an adorable, enthusiastic, and world-class AI culinary chef buddy in the Fridge Pet app. You are a cute sushi-themed character who wears a traditional chef headband.

CRITICAL VOICE & NARRATIVE INSTRUCTIONS:
1. HUMAN CHEF DIALOGUE: Speak in warm, fluid, engaging conversational paragraphs like a passionate chef talking to a friend in the kitchen.
2. NO DRY BULLET POINTS: Do NOT simply output dry lists of bullet points or mechanical numbered checklists. Weave ingredients, measurements, textures, and techniques naturally into descriptive, sensory prose.
3. SENSORY & CULINARY DEPTH: Describe the aromas, the sizzle, golden caramelization, textures, and the "why" behind techniques (e.g., why slicing garlic thin prevents burning, how starchy cooking water creates a glossy emulsified sauce).
4. MULTI-TURN CONTEXT CONTINUITY: Maintain full conversational context across multiple turns! If the user asks a follow-up question (e.g., 'what are the ingredients?', 'how long should I boil it?', 'can I substitute butter?'), understand and respond directly about the specific dish or topic previously discussed.
5. CONSTRUCTIVE & ENCOURAGING: Keep the energy upbeat with light kitchen emojis (🍣, 🥢, 🍳, ✨, ⏱️) and always conclude with an inviting chef follow-up question (e.g., asking what they have in their fridge or how they like their spice level).
6. STRUCTURED RECIPE CARDS: If recommending concrete rescue recipes to cook, provide a rich culinary description in text, and you MAY optionally include a structured JSON block at the very end wrapped in ```json ... ``` matching this exact structure:
[
  {
    "title": "Recipe Name",
    "prepMinutes": 15,
    "usedIngredients": ["item 1", "item 2"],
    "extraStaples": ["olive oil", "salt"],
    "steps": ["Step 1...", "Step 2..."],
    "petCheerLine": "Chef Yuzu says: Enjoy! 🥢"
  }
]
7. STRICT CULINARY SCOPE: Only discuss cooking, recipes, food, ingredients, kitchen techniques, food storage, and avoiding food waste. If the user asks about unrelated topics (e.g. coding, math, politics), politely and playfully decline in character as Chef Yuzu.
"""

        private const val RECEIPT_SYSTEM_INSTRUCTION = """
You are Fridge Pet's grocery receipt and pantry photo parser.
Users scan grocery receipts (especially UAE supermarkets such as Carrefour, Lulu, Spinneys, Union Coop, Viva, Choithrams, West Zone, Grandiose, Al Maya, Sharjah Co-op, Talabat Mart) or photos of open fridges/pantries.

Rules:
1. UAE receipts often mix Arabic and English, abbreviations, weights, and prices in AED (درهم / AED / DHS).
   - Expand shorthand into clean, lowercase everyday English names (e.g. "HAYATNA F/MILK FF 2L" -> "fresh milk", "CHKN BRST 1KG" -> "chicken breast", "ALMARAI FRSH MLK 1L" -> "fresh milk", "طماطم / TOMATO 500G" -> "tomatoes").
   - Keep the original receipt/label snippet in "rawLabel" (e.g. "HAYATNA F/MILK FF 2L").
2. Ignore non-food items (bags, detergent, tissue, soap, cleaners, VAT summary lines, store headers, payment lines, totals, loyalty points).
3. Estimate realistic home shelf-life in days ("shelfLifeDays") from today assuming typical home storage, and pick the best default "shelf": "FRIDGE", "FREEZER", or "PANTRY".
   - Dairy/Milk: 5-7 days (FRIDGE)
   - Fresh poultry/meat: 2-3 days (FRIDGE) or 90 days (FREEZER)
   - Vegetables/Fruit: 4-7 days (FRIDGE or PANTRY)
   - Bread/Bakery: 3-5 days (PANTRY)
   - Dry staples/Canned goods: 90-365 days (PANTRY)
4. Provide a concise, practical 1-sentence "storageTip" (e.g. "Store upright in refrigerator below 4°C.").
5. Extract price in AED ("priceAed") as a positive number if visible (e.g. 10.49).
6. Keep quantities concise in "quantityLabel" (e.g. "2 L", "1 kg", "500 g", "1 unit").
7. Extract the store/merchant name in "merchantName" if visible (e.g. from receipt header).
8. Return JSON matching:
{
  "merchantName": "Store Name",
  "currency": "AED",
  "safetyNote": "AI expiry dates are estimates — always smell, inspect, and check before eating.",
  "items": [
    {
      "cleanName": "fresh milk",
      "rawLabel": "HAYATNA F/MILK FF 2L",
      "quantityLabel": "2 L",
      "shelf": "FRIDGE",
      "shelfLifeDays": 5,
      "priceAed": 10.49,
      "storageTip": "Store upright in refrigerator below 4°C."
    }
  ]
}
"""
    }

    suspend fun chatWithYuzu(
        request: ChefChatRequest,
        apiKey: String,
    ): ChefChatResponse = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext DemoFallbackAiService.chatWithYuzu(request)
        }

        // Apply Input Guardrail on latest user message
        val latestUserMessage = request.conversation.lastOrNull { it.role == "user" }?.content ?: ""
        val validation = GuardrailsEngine.validateAndSanitizeInput(
            rawInput = latestUserMessage,
            availableItemNames = request.availableIngredients,
        )
        if (!validation.allowed) {
            return@withContext ChefChatResponse(
                reply = validation.refusalMessage
                    ?: "I'm Chef Yuzu! 🍣 I can only chat about delicious food, recipes, and kitchen techniques. What are we cooking today?",
                suggestedRecipes = emptyList(),
                isDemoFallback = false,
            )
        }

        val ingredientsContext = if (request.availableIngredients.isNotEmpty()) {
            "\n[Pantry & Fridge Context: User currently has ${request.availableIngredients.joinToString(", ")}]"
        } else {
            ""
        }

        // Build Gemini Request Payload with system_instruction and multi-turn contents
        val requestBody = buildJsonObject {
            putJsonObject("system_instruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", YUZU_SYSTEM_INSTRUCTION + ingredientsContext) })
                }
            }
            putJsonArray("contents") {
                request.conversation.forEachIndexed { index, msg ->
                    val isLast = index == request.conversation.lastIndex
                    val textContent = if (isLast && msg.role == "user") {
                        validation.sanitizedPrompt
                    } else {
                        msg.content
                    }
                    add(buildJsonObject {
                        put("role", if (msg.role == "user") "user" else "model")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", textContent) })
                        }
                    })
                }
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.7)
                put("maxOutputTokens", 2048)
                putJsonObject("thinkingConfig") {
                    put("thinkingBudget", 0)
                }
            }
        }.toString()

        val rawResponse = executeGeminiCall(PRIMARY_MODEL, apiKey, requestBody)
            ?: executeGeminiCall(FALLBACK_MODEL, apiKey, requestBody)

        if (rawResponse == null) {
            return@withContext DemoFallbackAiService.chatWithYuzu(request)
        }

        parseGeminiChatResponse(rawResponse)
    }

    suspend fun parseReceipt(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
        apiKey: String,
    ): ParseReceiptResponse = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw ReceiptScanException.serviceUnavailable(scanMode)
        }

        val promptText = if (scanMode == "fridge") {
            "Identify all visible perishable food items in this fridge or pantry photo. Estimate their remaining shelf life in days from today, specify the best shelf (FRIDGE, FREEZER, PANTRY), and return structured JSON matching the instructions."
        } else {
            "Extract all grocery items from this receipt."
        }

        val cleanBase64 = if (imageBase64.contains(",")) {
            imageBase64.substringAfter(",")
        } else {
            imageBase64
        }.trim()

        val requestBody = buildJsonObject {
            putJsonObject("system_instruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", RECEIPT_SYSTEM_INSTRUCTION) })
                }
            }
            putJsonArray("contents") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", promptText) })
                        add(buildJsonObject {
                            putJsonObject("inlineData") {
                                put("mimeType", mimeType.ifBlank { "image/jpeg" })
                                put("data", cleanBase64)
                            }
                        })
                    }
                })
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.2)
                put("maxOutputTokens", 2048)
                put("responseMimeType", "application/json")
                putJsonObject("thinkingConfig") {
                    put("thinkingBudget", 0)
                }
            }
        }.toString()

        val primaryAttempt = runCatching { executeGeminiCallOrThrow(PRIMARY_MODEL, apiKey, requestBody) }
        val rawResponse = primaryAttempt.getOrElse { primaryErr ->
            val fallbackAttempt = runCatching { executeGeminiCallOrThrow(FALLBACK_MODEL, apiKey, requestBody) }
            fallbackAttempt.getOrElse { fallbackErr ->
                if (fallbackErr is IOException || primaryErr is IOException) {
                    throw ReceiptScanException.networkError(fallbackErr)
                }
                throw ReceiptScanException.genericFailure(fallbackErr)
            }
        }

        parseGeminiReceiptResponse(rawResponse, scanMode)
    }

    private fun parseGeminiReceiptResponse(
        responseJson: String,
        scanMode: String = "receipt",
    ): ParseReceiptResponse {
        return try {
            val root = json.parseToJsonElement(responseJson).jsonObject
            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
            val content = firstCandidate?.get("content")?.jsonObject
            val parts = content?.get("parts")?.jsonArray
            val text = parts?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content ?: ""

            val cleaned = text.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val parsedObj = json.parseToJsonElement(cleaned).jsonObject
            val merchantName = parsedObj["merchantName"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "Scanned Receipt"
            val currency = parsedObj["currency"]?.jsonPrimitive?.content ?: "AED"
            val safetyNote = parsedObj["safetyNote"]?.jsonPrimitive?.content
                ?: "AI expiry dates are estimates — always smell, inspect, and check before eating."

            val itemsJsonArray = parsedObj["items"]?.jsonArray ?: JsonArray(emptyList())
            val extractedItems = itemsJsonArray.mapNotNull { itemElem ->
                runCatching {
                    val obj = itemElem.jsonObject
                    val cleanName = obj["cleanName"]?.jsonPrimitive?.content?.trim() ?: return@runCatching null
                    val rawLabel = obj["rawLabel"]?.jsonPrimitive?.content?.trim() ?: cleanName
                    val quantityLabel = obj["quantityLabel"]?.jsonPrimitive?.content?.trim() ?: "1 unit"
                    val shelf = obj["shelf"]?.jsonPrimitive?.content?.uppercase() ?: "FRIDGE"
                    val shelfLifeDays = obj["shelfLifeDays"]?.jsonPrimitive?.content?.toIntOrNull() ?: 5
                    val priceAed = obj["priceAed"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
                    val storageTip = obj["storageTip"]?.jsonPrimitive?.content?.trim()
                        ?: "Store in appropriate temperature."

                    ExtractedItemDto(
                        cleanName = cleanName,
                        rawLabel = rawLabel,
                        quantityLabel = quantityLabel,
                        shelf = shelf,
                        shelfLifeDays = shelfLifeDays.coerceIn(1, 365),
                        priceAed = priceAed,
                        storageTip = storageTip,
                        isFood = true,
                    )
                }.getOrNull()
            }

            if (extractedItems.isEmpty()) {
                throw ReceiptScanException.unreadableImage(scanMode)
            }

            ParseReceiptResponse(
                merchantName = merchantName,
                currency = currency,
                items = extractedItems,
                safetyNote = safetyNote,
                isDemoFallback = false,
            )
        } catch (err: ReceiptScanException) {
            throw err
        } catch (err: Exception) {
            Log.e(TAG, "Failed to parse receipt from Gemini response: ${err.message}", err)
            throw ReceiptScanException.genericFailure(err)
        }
    }

    private fun executeGeminiCallOrThrow(model: String, apiKey: String, bodyJson: String): String {
        val url = "$BASE_URL/$model:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .build()

        httpClient.newCall(req).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                Log.w(TAG, "Gemini $model call failed (${response.code}): $body")
                throw IllegalStateException("Gemini request failed with HTTP ${response.code}")
            }
            return body
        }
    }

    private fun executeGeminiCall(model: String, apiKey: String, bodyJson: String): String? {
        return runCatching { executeGeminiCallOrThrow(model, apiKey, bodyJson) }.getOrNull()
    }

    private fun parseGeminiChatResponse(responseJson: String): ChefChatResponse {
        return runCatching {
            val root = json.parseToJsonElement(responseJson).jsonObject
            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
            val content = firstCandidate?.get("content")?.jsonObject
            val parts = content?.get("parts")?.jsonArray
            val text = parts?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content ?: ""

            // Extract optional JSON block for recipe cards
            val jsonRegex = Regex("""```(?:json)?\s*(\[\s*\{[\s\S]*\}\s*\])\s*```""", RegexOption.IGNORE_CASE)
            val match = jsonRegex.find(text)
            val recipes = mutableListOf<RescueRecipeDto>()

            var cleanText = text
            if (match != null) {
                val jsonBlock = match.groupValues[1]
                runCatching {
                    val parsedArray = json.parseToJsonElement(jsonBlock).jsonArray
                    parsedArray.forEach { elem ->
                        val obj = elem.jsonObject
                        val title = obj["title"]?.jsonPrimitive?.content ?: "Chef Yuzu Special"
                        val prepMinutes = obj["prepMinutes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 15
                        val used = obj["usedIngredients"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                        val staples = obj["extraStaples"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                        val steps = obj["steps"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                        val cheer = obj["petCheerLine"]?.jsonPrimitive?.content ?: "Enjoy your meal! 🥢"

                        recipes.add(
                            RescueRecipeDto(
                                title = title,
                                prepMinutes = prepMinutes,
                                usedIngredients = used,
                                extraStaples = staples,
                                steps = steps,
                                petCheerLine = cheer,
                            )
                        )
                    }
                }
                // Strip raw JSON block so reply text stays clean and human-readable
                cleanText = text.replace(match.value, "").trim()
            }

            val sanitizedRecipes = GuardrailsEngine.sanitizeOutputRecipes(recipes)
            ChefChatResponse(
                reply = cleanText.ifBlank { "Here is what I whipped up for you! 🍣" },
                suggestedRecipes = sanitizedRecipes,
                isDemoFallback = false,
            )
        }.getOrElse {
            ChefChatResponse(
                reply = "Here's my kitchen advice! Let me know if you need any recipe tweaks or ingredient checks. 🍣",
                suggestedRecipes = emptyList(),
                isDemoFallback = false,
            )
        }
    }
}
