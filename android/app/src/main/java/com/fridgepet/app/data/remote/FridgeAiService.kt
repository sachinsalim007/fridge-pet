package com.fridgepet.app.data.remote

import com.fridgepet.app.domain.PetState

interface FridgeAiService {
    suspend fun parseReceipt(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
    ): ParseReceiptResponse

    suspend fun suggestRescueRecipes(
        petName: String,
        petState: PetState,
        expiringItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse

    suspend fun suggestCustomRecipes(
        petName: String,
        petState: PetState,
        userPrompt: String,
        availableItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse

    suspend fun chatWithYuzu(
        request: ChefChatRequest,
    ): ChefChatResponse

    suspend fun getPetDialogue(request: PetDialogueRequest): String
}

/**
 * Exception carrying a plain-language, end-user-friendly message when receipt or fridge
 * photo scanning cannot be completed.
 */
class ReceiptScanException(
    userMessage: String,
    cause: Throwable? = null,
) : IllegalStateException(userMessage, cause) {
    companion object {
        fun serviceUnavailable(scanMode: String): ReceiptScanException {
            val target = if (scanMode == "fridge") "fridge photo" else "receipt"
            return ReceiptScanException(
                "Live $target scanning is temporarily unavailable right now. Please try again later, or tap \"Try Sample\" below to preview."
            )
        }

        fun networkError(cause: Throwable? = null): ReceiptScanException =
            ReceiptScanException(
                "We couldn't connect to scan your photo. Please check your internet connection and try again.",
                cause,
            )

        fun unreadableImage(scanMode: String, cause: Throwable? = null): ReceiptScanException {
            val subject = if (scanMode == "fridge") "food items" else "grocery items"
            return ReceiptScanException(
                "We couldn't spot any $subject in that photo. Try a clearer, well-lit shot with everything in frame.",
                cause,
            )
        }

        fun genericFailure(cause: Throwable? = null): ReceiptScanException =
            ReceiptScanException(
                "We couldn't read that photo right now. Please try again in a moment.",
                cause,
            )
    }
}

/**
 * Local fallback used when Firebase Cloud Functions URL is not configured yet
 * or when testing offline. Mirrors the exact UAE bilingual receipt cleanup & rescue chef flow.
 */
object DemoFallbackAiService : FridgeAiService {

    override suspend fun parseReceipt(
        imageBase64: String,
        mimeType: String,
        scanMode: String,
    ): ParseReceiptResponse {
        val sampleItems = if (scanMode == "fridge") {
            listOf(
                ExtractedItemDto(
                    cleanName = "fresh milk",
                    rawLabel = "Almarai Fresh Milk",
                    quantityLabel = "1 L",
                    shelf = "FRIDGE",
                    shelfLifeDays = 2,
                    priceAed = 7.50,
                    storageTip = "Store on a middle shelf rather than the warmer fridge door.",
                ),
                ExtractedItemDto(
                    cleanName = "baby spinach",
                    rawLabel = "Organic Spinach Bag",
                    quantityLabel = "250 g",
                    shelf = "FRIDGE",
                    shelfLifeDays = 2,
                    priceAed = 12.00,
                    storageTip = "Tuck a dry paper towel inside the bag to absorb excess moisture.",
                ),
                ExtractedItemDto(
                    cleanName = "greek yogurt",
                    rawLabel = "Greek Yogurt 400g",
                    quantityLabel = "400 g",
                    shelf = "FRIDGE",
                    shelfLifeDays = 6,
                    priceAed = 14.50,
                    storageTip = "Keep tightly sealed; use a clean spoon each scoop.",
                ),
            )
        } else {
            listOf(
                ExtractedItemDto(
                    cleanName = "chicken breast",
                    rawLabel = "CHKN BRST 1KG / صدر دجاج",
                    quantityLabel = "1 kg",
                    shelf = "FRIDGE",
                    shelfLifeDays = 2,
                    priceAed = 26.50,
                    storageTip = "Keep on the coldest bottom shelf; freeze portions you will not cook within 2 days.",
                ),
                ExtractedItemDto(
                    cleanName = "fresh milk",
                    rawLabel = "ALMARAI FRSH MLK 1L / حليب طازج",
                    quantityLabel = "1 L",
                    shelf = "FRIDGE",
                    shelfLifeDays = 5,
                    priceAed = 7.25,
                    storageTip = "Store in the main compartment away from the fridge door.",
                ),
                ExtractedItemDto(
                    cleanName = "tomatoes",
                    rawLabel = "طماطم محلي / TOMATO LOC 500G",
                    quantityLabel = "500 g",
                    shelf = "PANTRY",
                    shelfLifeDays = 4,
                    priceAed = 5.50,
                    storageTip = "Keep stem-side down on the counter until ripe, then chill if needed.",
                ),
                ExtractedItemDto(
                    cleanName = "arabic flatbread",
                    rawLabel = "KHBZ ARABI / خبز عربي 6PCS",
                    quantityLabel = "6 pcs",
                    shelf = "PANTRY",
                    shelfLifeDays = 3,
                    priceAed = 3.00,
                    storageTip = "Freeze extra loaves flat in a zip bag and toast straight from frozen.",
                ),
                ExtractedItemDto(
                    cleanName = "labneh",
                    rawLabel = "لبنة تركية / TURK LABNEH 400G",
                    quantityLabel = "400 g",
                    shelf = "FRIDGE",
                    shelfLifeDays = 10,
                    priceAed = 13.75,
                    storageTip = "Smooth the top and drizzle a thin layer of olive oil to keep it fresh longer.",
                ),
                ExtractedItemDto(
                    cleanName = "dish soap",
                    rawLabel = "FAIRY LEMON 750ML",
                    quantityLabel = "750 ml",
                    shelf = "PANTRY",
                    shelfLifeDays = 365,
                    priceAed = 14.25,
                    storageTip = "Household cleaning supply — non-food item.",
                    isFood = false,
                ),
            )
        }

        return ParseReceiptResponse(
            merchantName = if (scanMode == "fridge") "Fridge Photo (Demo)" else "Carrefour UAE (Demo)",
            currency = "AED",
            items = sampleItems,
            safetyNote = "AI expiry dates are estimates — always smell, inspect, and check before eating.",
            isDemoFallback = true,
        )
    }

    override suspend fun suggestRescueRecipes(
        petName: String,
        petState: PetState,
        expiringItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        val names = expiringItems.map { it.name }
        val primary = names.getOrElse(0) { "fridge greens" }
        val secondary = names.getOrElse(1) { "protein" }
        val tertiary = names.getOrElse(2) { "bread" }

        val recipes = listOf(
            RescueRecipeDto(
                title = "15-Min Spiced ${primary.replaceFirstChar { it.uppercase() }} & ${secondary.replaceFirstChar { it.uppercase() }} Skillet",
                prepMinutes = 15,
                usedIngredients = names.take(3),
                extraStaples = listOf("olive oil", "garlic", "cumin", "salt & pepper"),
                steps = listOf(
                    "Dice $primary and $secondary into bite-sized pieces.",
                    "Heat 1 tbsp olive oil with crushed garlic in a wide pan over medium-high heat.",
                    "Sear $primary for 5–6 minutes until golden, then toss in $secondary and a pinch of cumin.",
                    "Serve hot right away or wrap in warm $tertiary!",
                ),
                petCheerLine = "$petName says: Woo! That rescued your soon-to-expire groceries before they turned sad!",
            ),
            RescueRecipeDto(
                title = "Zero-Waste Pantry Frittata / Bowl",
                prepMinutes = 12,
                usedIngredients = names.take(2),
                extraStaples = listOf("2 eggs or yogurt", "olive oil", "black pepper"),
                steps = listOf(
                    "Chop ${names.take(2).joinToString(" and ")} finely.",
                    "Sauté in olive oil for 4 minutes until tender and fragrant.",
                    "Fold into beaten eggs (or spoon over warm grains/yogurt) and season generously.",
                ),
                petCheerLine = "$petName is doing a happy wiggle — dinner saved in 12 minutes!",
            ),
        )

        return RescueRecipesResponse(recipes = recipes, isDemoFallback = true)
    }

    override suspend fun suggestCustomRecipes(
        petName: String,
        petState: PetState,
        userPrompt: String,
        availableItems: List<ExpiringIngredientDto>,
    ): RescueRecipesResponse {
        val names = availableItems.map { it.name }

        // 1. Apply Client-Side Guardrails (Input validation, PII masking, debouncing, & culinary scope check)
        val validation = GuardrailsEngine.validateAndSanitizeInput(userPrompt, names)
        if (!validation.allowed) {
            return RescueRecipesResponse(
                recipes = emptyList(),
                isDemoFallback = true,
                chatbotMessage = validation.refusalMessage
                    ?: "I'm Chef Yuzu, your dedicated AI culinary buddy! 🍣 I can only help with recipes, cooking techniques, and making the most of your ingredients. What are we cooking today?",
            )
        }

        val promptClean = validation.sanitizedPrompt
        val lower = promptClean.lowercase()

        if (promptClean.isNotBlank() && !isCulinaryPrompt(promptClean, names)) {
            return RescueRecipesResponse(
                recipes = emptyList(),
                isDemoFallback = true,
                chatbotMessage = "I'm Chef Yuzu, your dedicated AI culinary buddy! 🍣 I can only help with recipes, cooking techniques, and making the most of your ingredients. What are we cooking today?",
            )
        }

        // 2. Instant Starter Card Taps (Each with completely unique, non-repeating real recipe data)
        val is15MinStarter = lower.contains("15-min") || lower.contains("15 minute")
        val isLeftoverStarter = lower.contains("leftover sorcery") || lower.contains("ingredients on hand")
        val isProteinStarter = lower.contains("high protein") || lower.contains("low carb") || lower.contains("low-carb")
        val isOnePotStarter = lower.contains("one-pot") || lower.contains("one pot") || lower.contains("single pan")

        val recipes: List<RescueRecipeDto> = when {
            is15MinStarter -> listOf(
                RescueRecipeDto(
                    title = "15-Minute Pan-Seared Garlic Butter Skillet",
                    prepMinutes = 12,
                    usedIngredients = names.take(2).ifEmpty { listOf("sliced chicken breast or tofu", "crisp green veggies") },
                    extraStaples = listOf("2 cloves garlic", "1 tbsp butter or olive oil", "fresh lemon juice", "cracked black pepper"),
                    steps = listOf(
                        "Slice your ingredients into thin, uniform strips so they cook rapidly and evenly.",
                        "Heat butter and a drizzle of olive oil in a skillet over medium-high heat until sizzling.",
                        "Add minced garlic and your main ingredients, searing for 6–7 minutes until caramelized on the edges.",
                        "Deglaze the pan with a squeeze of fresh lemon juice, toss for 1 minute, and serve immediately.",
                    ),
                    petCheerLine = "Chef Yuzu says: High heat, golden crust, and on the table in 12 minutes flat! ⏱️",
                ),
                RescueRecipeDto(
                    title = "15-Minute Sesame Scallion Tossed Bowl",
                    prepMinutes = 15,
                    usedIngredients = names.drop(2).take(2).ifEmpty { listOf("rice or noodles", "greens or eggs") },
                    extraStaples = listOf("1 tbsp soy sauce", "1 tsp sesame oil", "chili flakes", "sliced scallions"),
                    steps = listOf(
                        "Boil quick noodles or heat pre-cooked rice in a hot pan.",
                        "Whisk together 1 tbsp soy sauce, 1 tsp sesame oil, and a pinch of chili flakes in a small bowl.",
                        "Flash-fry your ingredients in a smoking-hot skillet for 4 minutes until crisp-tender.",
                        "Pour the savory sauce over everything, toss until glossy and steaming, and garnish with sliced scallions.",
                    ),
                    petCheerLine = "Chef Yuzu cheers: That sizzling aroma is unbelievable! Slurp-worthy dinner in minutes. 🥢",
                ),
            )

            isLeftoverStarter -> listOf(
                RescueRecipeDto(
                    title = "Golden Leftover Scraps Frittata Supreme",
                    prepMinutes = 14,
                    usedIngredients = names.take(3).ifEmpty { listOf("leftover roasted meats or veggies", "diced herbs") },
                    extraStaples = listOf("3 eggs", "1 tbsp olive oil", "pinch of sea salt", "crumbled cheese or feta"),
                    steps = listOf(
                        "Chop whatever leftover vegetables, proteins, or herbs you have into small bite-sized pieces.",
                        "Warm 1 tbsp olive oil in an oven-safe skillet and sauté the scraps for 3 minutes to revive their aroma.",
                        "Whisk eggs with a pinch of salt and pepper, then pour evenly over the warm pan ingredients.",
                        "Cook on medium-low until the edges set, sprinkle cheese on top, and cover for 4 minutes until fluffy and golden.",
                    ),
                    petCheerLine = "Chef Yuzu winks: Pure kitchen sorcery! Yesterday's scraps just became today's gourmet centerpiece. ✨",
                ),
                RescueRecipeDto(
                    title = "Crispy Pantry Scraps Fried Rice Delight",
                    prepMinutes = 12,
                    usedIngredients = names.take(3).ifEmpty { listOf("leftover rice or grains", "diced vegetables", "egg") },
                    extraStaples = listOf("2 tbsp cooking oil", "minced garlic", "soy sauce", "toasted sesame oil"),
                    steps = listOf(
                        "Heat 2 tbsp oil in a wok or large pan until smoking hot.",
                        "Add garlic and leftover diced ingredients, stir-frying rapidly for 3 minutes.",
                        "Add cold leftover rice, pressing flat into the pan for 2 minutes to create a delicious crispy crust.",
                        "Drizzle soy sauce around the rim of the pan and fold together for deep savory flavor.",
                    ),
                    petCheerLine = "Chef Yuzu does a dance: Not a single grain wasted! Crispy, fragrant, and deeply satisfying. 🌾",
                ),
            )

            isProteinStarter -> listOf(
                RescueRecipeDto(
                    title = "Lemon-Herb Herb-Crusted Seared Protein with Wilted Greens",
                    prepMinutes = 16,
                    usedIngredients = names.filter { it.contains("chicken", true) || it.contains("meat", true) || it.contains("spinach", true) }.ifEmpty { listOf("chicken breast or tofu", "baby spinach") },
                    extraStaples = listOf("1 tbsp olive oil", "dried oregano", "paprika", "lemon juice", "sea salt"),
                    steps = listOf(
                        "Rub your protein with paprika, dried oregano, salt, and 1 tsp olive oil.",
                        "Sear in a hot heavy-bottomed skillet for 5–6 minutes per side until beautifully browned and cooked through.",
                        "Transfer protein to rest, then immediately drop greens into the hot pan drippings.",
                        "Sauté for 90 seconds until wilted, squeeze fresh lemon over the top, and plate together.",
                    ),
                    petCheerLine = "Chef Yuzu flexes: Lean macros, zero heavy carbs, and packed with clean energy! 💪",
                ),
                RescueRecipeDto(
                    title = "Zesty Mediterranean Egg & Feta Scramble Skillet",
                    prepMinutes = 10,
                    usedIngredients = names.take(2).ifEmpty { listOf("fresh eggs", "tomatoes or peppers") },
                    extraStaples = listOf("crumbled feta cheese", "extra virgin olive oil", "black pepper", "fresh herbs"),
                    steps = listOf(
                        "Drizzle olive oil into a skillet over medium heat and warm chopped vegetables for 3 minutes.",
                        "Whisk eggs gently and pour into the skillet, stirring slowly with a spatula in sweeping motions.",
                        "Turn off heat while eggs are still soft, crumble in feta, and let residual heat melt the cheese.",
                        "Finish with freshly cracked black pepper and fresh herbs.",
                    ),
                    petCheerLine = "Chef Yuzu says: Over 22g of rich protein in under 10 minutes — keto perfection! 🍳",
                ),
            )

            isOnePotStarter -> listOf(
                RescueRecipeDto(
                    title = "One-Pot Fragrant Coconut Turmeric Stew",
                    prepMinutes = 18,
                    usedIngredients = names.take(4).ifEmpty { listOf("chopped proteins", "root vegetables or greens") },
                    extraStaples = listOf("1 can coconut milk or broth", "1 tsp turmeric", "crushed garlic", "salt"),
                    steps = listOf(
                        "In a deep saucepan, sauté garlic and turmeric in 1 tbsp oil for 1 minute until fragrant and golden.",
                        "Toss in your hearty vegetables and proteins, stirring to coat in the aromatic golden spice.",
                        "Pour in coconut milk or broth, bring to a gentle bubble, then turn heat to low and cover.",
                        "Simmer for 12 minutes until vegetables are meltingly tender, and ladle into deep warm bowls.",
                    ),
                    petCheerLine = "Chef Yuzu wraps you in a blanket: Warm, deeply comforting, and only ONE pot to wash! 🍲",
                ),
                RescueRecipeDto(
                    title = "Rustic One-Pan Tomato & Herb Simmer Pot",
                    prepMinutes = 20,
                    usedIngredients = names.take(3).ifEmpty { listOf("legumes or chicken", "spinach or peppers") },
                    extraStaples = listOf("canned or fresh tomatoes", "Italian herbs", "olive oil", "parmesan cheese"),
                    steps = listOf(
                        "Warm olive oil in a wide pot and gently sweat onions and garlic until translucent.",
                        "Add crushed tomatoes, Italian herbs, and salt, simmering for 5 minutes to develop sweetness.",
                        "Nestle in your available proteins and vegetables, covering to simmer together for 12 minutes.",
                        "Top with a grating of parmesan and a drizzle of olive oil right in the pan.",
                    ),
                    petCheerLine = "Chef Yuzu says: Rich, hearty comfort food with zero kitchen stress and easy cleanup! 🍅",
                ),
            )

            // Returning user quick rescue skillet
            lower.contains("quick skillet") -> listOf(
                RescueRecipeDto(
                    title = "Sizzling 10-Minute Leftover Skillet",
                    prepMinutes = 10,
                    usedIngredients = names.take(2).ifEmpty { listOf("chicken breast", "baby spinach") },
                    extraStaples = listOf("2 cloves garlic", "olive oil", "soy sauce or balsamic", "black pepper"),
                    steps = listOf(
                        "Cut your ingredients into thin ribbons or bite-sized strips.",
                        "Heat 1 tbsp olive oil in a skillet over high heat and toss garlic until fragrant.",
                        "Sear ingredients for 5–6 minutes, shaking the pan for caramelized edges.",
                        "Drizzle with soy sauce or balsamic, season with pepper, and eat right from the pan!",
                    ),
                    petCheerLine = "Chef Yuzu cheers: Done in 10 minutes flat — nothing left behind to spoil! ⚡",
                ),
            )

            // Returning user cozy rescue stew
            lower.contains("cozy rescue stew") -> listOf(
                RescueRecipeDto(
                    title = "15-Minute Cozy Rescue Broth Pot",
                    prepMinutes = 15,
                    usedIngredients = names.take(3).ifEmpty { listOf("diced proteins", "greens", "root vegetables") },
                    extraStaples = listOf("vegetable or chicken broth", "garlic & ginger", "soy sauce", "sesame oil"),
                    steps = listOf(
                        "Bring 2 cups of broth to a rolling simmer with minced ginger and garlic.",
                        "Drop in your diced ingredients in order of firmness (harder vegetables first, greens last).",
                        "Simmer gently for 10 minutes until deeply aromatic and flavorful.",
                        "Finish with a drop of sesame oil and spoon into deep warm bowls.",
                    ),
                    petCheerLine = "Chef Yuzu sighs happily: Soothing, nourishing, and 100% zero waste! 🥣",
                ),
            )

            // Returning user crispy melt
            lower.contains("crispy melt") || lower.contains("toasted wrap") -> listOf(
                RescueRecipeDto(
                    title = "8-Minute Golden Crispy Leftover Melt",
                    prepMinutes = 8,
                    usedIngredients = names.take(2).ifEmpty { listOf("leftover proteins", "vegetables") },
                    extraStaples = listOf("bread or tortilla wrap", "butter or olive oil", "shredded cheese", "mayo or mustard"),
                    steps = listOf(
                        "Layer your leftover ingredients and shredded cheese between slices of bread or in a folded tortilla.",
                        "Spread a thin layer of butter or mayo on the outer surfaces for supreme crispiness.",
                        "Toast in a dry skillet over medium heat for 3–4 minutes per side until golden brown and cheese is gooey.",
                        "Slice diagonally and enjoy immediately while piping hot!",
                    ),
                    petCheerLine = "Chef Yuzu grins: Crispy, gooey, and ready before you can order takeout! 🥪",
                ),
            )

            // Follow-up Question: "What are the ingredients?" (Direct conversational answer, NOT a weird skillet recipe!)
            lower.contains("ingredient") || lower.contains("what do i need") || lower.contains("items needed") -> {
                val ingredientReply = "Here is the exact ingredient checklist for that dish:\n\n" +
                    "• 200g pasta or grains (spaghetti, penne, or rice)\n" +
                    "• 4 cloves fresh garlic, thinly sliced\n" +
                    "• 3 tbsp extra virgin olive oil or butter\n" +
                    "• 1/2 tsp crushed chili flakes (optional for heat)\n" +
                    "• Salt for cooking & freshly ground black pepper\n" +
                    "• Fresh parsley, basil, or grated parmesan to finish\n\n" +
                    "Everything comes together in under 15 minutes! Do you have all of these on your shelves, or would you like to swap any with ingredients in your fridge? 🍣"
                return RescueRecipesResponse(
                    recipes = emptyList(),
                    isDemoFallback = true,
                    chatbotMessage = ingredientReply,
                )
            }

            // Pasta Specific Queries
            lower.contains("pasta") || lower.contains("spaghetti") || lower.contains("penne") || lower.contains("noodles") -> listOf(
                RescueRecipeDto(
                    title = "15-Minute Garlic Olive Oil Pasta (Aglio e Olio)",
                    prepMinutes = 14,
                    usedIngredients = names.filter { it.contains("pasta") || it.contains("garlic") }.ifEmpty { listOf("pasta or spaghetti", "garlic") },
                    extraStaples = listOf("3 tbsp extra virgin olive oil", "4 cloves sliced garlic", "pinch chili flakes", "reserved pasta water", "parmesan"),
                    steps = listOf(
                        "Boil 200g pasta in well-salted water until 1 minute shy of al dente.",
                        "Meanwhile, gently sizzle sliced garlic and chili flakes in olive oil over medium-low heat for 2 minutes until pale golden.",
                        "Use tongs to transfer pasta directly into the skillet, pouring in 1/4 cup of the starchy cooking water.",
                        "Toss vigorously over high heat for 60 seconds until a glossy, velvety emulsion coats every strand. Top with parsley & parmesan!",
                    ),
                    petCheerLine = "Chef Yuzu beams: Authentic Italian technique in 14 minutes — perfection on a fork! 🍝",
                ),
                RescueRecipeDto(
                    title = "Quick 12-Minute Pantry Herb Butter Pasta Toss",
                    prepMinutes = 12,
                    usedIngredients = names.take(2).ifEmpty { listOf("pasta", "butter or oil") },
                    extraStaples = listOf("2 tbsp butter", "black pepper", "grated cheese", "lemon squeeze"),
                    steps = listOf(
                        "Cook pasta according to package directions and drain, reserving a splash of water.",
                        "Melt butter in the warm pot, toss in cracked black pepper, and stir in the drained pasta.",
                        "Add a splash of cooking water and cheese, swirling until creamy, and finish with a squeeze of fresh lemon.",
                    ),
                    petCheerLine = "Chef Yuzu smiles: Simple, comforting, and guaranteed to satisfy every craving! ✨",
                ),
            )

            // Informational / Follow-Up Questions (Respond conversationally without awkward recipe titles!)
            promptClean.endsWith("?") || lower.startsWith("what") || lower.startsWith("how") || lower.startsWith("why") || lower.startsWith("tell me") || lower.startsWith("can i") -> {
                val chatReply = "I'm right here with you in the kitchen! 🥢 If you're asking about technique, timing, or ingredients: focus on high heat for aromatics (garlic and onions), season with salt as you go, and balance with acid (like fresh lemon juice) at the very end. Let me know which exact recipe or ingredients you'd like to dive into, and we'll craft the perfect meal together! 🍣"
                return RescueRecipesResponse(
                    recipes = emptyList(),
                    isDemoFallback = true,
                    chatbotMessage = chatReply,
                )
            }

            // Dynamic User Culinary Queries (e.g. soup, tuna, rice, breakfast, etc.)
            promptClean.isNotBlank() -> {
                val cleanSubject = promptClean
                    .replace(Regex("""^(?:give me a|make me a|how about|i want|recipe for|cook)\s+""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""[?.!]+$"""), "")
                    .trim()
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { "Kitchen Delight" }
                val mainIngredient = names.firstOrNull() ?: "fresh ingredients"
                listOf(
                    RescueRecipeDto(
                        title = "Chef Yuzu's $cleanSubject Sauté",
                        prepMinutes = 15,
                        usedIngredients = if (names.isNotEmpty()) names.take(3) else listOf("fresh ingredients", "pantry staples"),
                        extraStaples = listOf("olive oil or butter", "minced garlic", "sea salt & black pepper", "fresh lemon"),
                        steps = listOf(
                            "Warm 1 tbsp olive oil in a wide skillet over medium heat and sauté minced garlic for 2 minutes until fragrant.",
                            "Toss in $mainIngredient and simmer for 6–8 minutes, seasoned with sea salt, pepper, and fresh aromatics.",
                            "Finish with a squeeze of fresh lemon, adjust seasonings, and serve steaming hot.",
                        ),
                        petCheerLine = "Chef Yuzu cheered: Made fresh with what you have on hand — zero food waste! 🥢",
                    ),
                )
            }

            else -> listOf(
                RescueRecipeDto(
                    title = "Chef Yuzu's Express Garlic Butter Pasta / Rice",
                    prepMinutes = 12,
                    usedIngredients = if (names.isNotEmpty()) names.take(2) else listOf("pasta or rice", "olive oil"),
                    extraStaples = listOf("garlic cloves", "olive oil or butter", "parmesan or chili flakes"),
                    steps = listOf(
                        "Boil pasta or warm leftover rice in lightly salted water.",
                        "Sauté minced garlic in warm olive oil for 2 minutes until golden and fragrant.",
                        "Toss together with a splash of starchy water and freshly cracked pepper until glossy.",
                    ),
                    petCheerLine = "Chef Yuzu smiles: Even with simple pantry staples, dinner is 12 minutes away! 🍝",
                ),
            )
        }

        // 3. Apply Output Guardrails (Food safety, toxic substance scanning, data leakage prevention)
        val sanitizedRecipes = GuardrailsEngine.sanitizeOutputRecipes(recipes)
        val message = if (promptClean.isNotBlank()) "Here is what I whipped up for you! 🥢" else null
        return RescueRecipesResponse(recipes = sanitizedRecipes, isDemoFallback = true, chatbotMessage = message)
    }

    override suspend fun chatWithYuzu(request: ChefChatRequest): ChefChatResponse {
        val lastUserMessage = request.conversation.lastOrNull { it.role == "user" }?.content ?: ""
        val historyText = request.conversation.joinToString(" ") { it.content.lowercase() }
        val lower = lastUserMessage.lowercase()

        val isAskingIngredients = lower.contains("ingredient") || lower.contains("ingredients") || lower.contains("what do i need") || lower.contains("shopping list") || lower.contains("items")
        val isAskingHowToCook = lower.contains("how to") || lower.contains("how do i") || lower.contains("recipe") || lower.contains("steps") || lower.contains("instructions") || lower.contains("prepare") || lower.contains("cook") || lower.contains("make") || lower.contains("whip up") || lower.contains("bake")
        val isButterChickenContext = lower.contains("butter chicken") || lower.contains("makhani") || lower.contains("tikka masala") || historyText.contains("butter chicken") || historyText.contains("makhani")
        val isChilliChickenContext = (lower.contains("chilli") || lower.contains("chili")) && lower.contains("chicken") || lower.contains("indo-chinese") || (lower.contains("chinese") && lower.contains("chicken")) || historyText.contains("chilli chicken") || historyText.contains("chili chicken")
        val isBiryaniContext = lower.contains("biryani") || lower.contains("biriyani") || historyText.contains("biryani") || historyText.contains("biriyani") || lower.contains("mutton") || lower.contains("pulao")
        val isFriedRiceContext = lower.contains("fried rice") || (lower.contains("rice") && (lower.contains("garlic") || lower.contains("fried") || lower.contains("wok") || lower.contains("scraps") || lower.contains("leftover")))
        val isPastaContext = lower.contains("pasta") || historyText.contains("pasta") || historyText.contains("spaghetti") || historyText.contains("penne") || lower.contains("noodles")
        val isSubstitutions = lower.contains("substitute") || lower.contains("replace") || lower.contains("instead of") || lower.contains("can i use")
        val isTimingOrDoneness = lower.contains("how long") || lower.contains("temperature") || lower.contains("al dente") || lower.contains("done")
        val isRecipeRequestWithIngredients = lower.contains("recipe") || lower.contains("recipes") || lower.contains("cook with") || lower.contains("make with") || lower.contains("dinner with") || lower.contains("with")

        val commonIngredients = listOf(
            "chicken", "mushroom", "mushrooms", "milk", "cheese", "rosemary", "mutton", "lamb", "beef", "fish",
            "salmon", "tuna", "prawns", "shrimp", "garlic", "onion", "onions", "tomatoes", "tomato", "spinach",
            "pasta", "rice", "flatbread", "arabic flatbread", "bread", "eggs", "egg", "potatoes", "potato", "cream", "butter", "herbs",
            "chilli", "chili", "peppers", "capsicum", "soy sauce", "vinegar"
        )
        val matchedIngredients = commonIngredients.filter { lower.contains(it) }

        return when {
            // Iconic Dish: Royal North Indian Butter Chicken (Murgh Makhani)
            isButterChickenContext -> {
                val reply = "Making an authentic **Royal North Indian Butter Chicken (Murgh Makhani)** is all about balancing the smoky char of tandoori-seared chicken with a silky, velvet tomato-cashew-butter gravy!\n\n" +
                    "Here is the royal Delhi restaurant technique for culinary perfection:\n\n" +
                    "1. **Yogurt & Kasuri Methi Marination:** Coat 500g bite-sized chicken pieces in 3 tbsp thick Greek yogurt, 1 tbsp ginger-garlic paste, 1 tbsp Kashmiri red chili (for that iconic ruby crimson hue without scorching heat), 1 tsp garam masala, a pinch of turmeric, and crushed Kasuri Methi. Marinate for 30 minutes to tenderize.\n" +
                    "2. **High-Heat Sear & Tandoori Char:** Heat 1 tbsp ghee or butter in a wide skillet over high heat. Sear marinated chicken for 3–4 minutes per side until deeply caramelized with charred edges — this replicates the smoky clay tandoor on your stovetop! Transfer to a plate.\n" +
                    "3. **Velvety Makhani Gravy Reduction:** In the same skillet, simmer ripe diced tomatoes, soaked raw cashews, sliced onions, cardamom pods, cinnamon, and garlic in 1/2 cup water for 10 minutes until soft. Blend until silky smooth and strain through a fine sieve for that signature luxurious texture.\n" +
                    "4. **Butter & Cream Emulsion:** Pour the strained velvet sauce back into the pan. Whisk in 2 generous tablespoons of cold butter cubes, 3 tablespoons heavy cream, and a touch of honey to balance tomato acidity. Rub crushed Kasuri Methi between your palms directly into the sauce.\n" +
                    "5. **Simmer & Rest to Perfection:** Slide the charred chicken and resting juices into the velvety gravy. Simmer gently on low for 6–8 minutes until glossy and tender. Garnish with a swirl of cream and fresh coriander — serve piping hot with garlic naan or jeera rice! 🍗🧈✨\n\n" +
                    "I've also attached the companion recipe card below so you have exact prep times and ingredient measures! Ready to cook like royalty? 👑"

                val butterChickenRecipe = RescueRecipeDto(
                    title = "Royal North Indian Butter Chicken (Murgh Makhani)",
                    prepMinutes = 30,
                    usedIngredients = listOf("chicken", "butter", "tomatoes", "cream"),
                    extraStaples = listOf("thick yogurt", "ginger & garlic paste", "Kashmiri red chili & garam masala", "kasuri methi (fenugreek)", "cashews", "ghee"),
                    steps = listOf(
                        "Marinate chicken in yogurt, ginger-garlic paste, Kashmiri chili, garam masala, and kasuri methi for 30 mins.",
                        "Sear chicken in hot butter/ghee for 4 minutes per side until charred on edges for smoky tandoor flavor.",
                        "Simmer tomatoes, cashews, onion, cardamoms, and spices, then blend and strain until velvety smooth.",
                        "Whisk cold butter cubes and heavy cream into the strained gravy, seasoning with crushed kasuri methi and honey.",
                        "Simmer chicken in the velvety sauce for 6-8 minutes until tender; serve with warm garlic naan or jeera rice.",
                    ),
                    petCheerLine = "Chef Yuzu is in bliss: Velvety, rich, smoky, and pure restaurant perfection! 🍗🧈✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(butterChickenRecipe),
                    isDemoFallback = true,
                )
            }

            // Iconic Dish: Crispy Indo-Chinese Chilli Chicken
            isChilliChickenContext -> {
                val reply = "Making restaurant-style **Crispy Indo-Chinese Chilli Chicken** is all about high-heat wok tossing: ultra-crispy battered chicken tossed in a glossy, savory, spicy sauce packed with blistered bell peppers and green chilies!\n\n" +
                    "Here is the authentic wok masterclass:\n\n" +
                    "1. **Crispy Velvet Batter:** Toss 400g bite-sized chicken cubes in 1 tbsp dark soy sauce, 1 tsp ginger-garlic paste, 1 egg white, and 2 tbsp cornstarch. The egg white-cornstarch seal locks in moisture and guarantees a light, shattering crunch that won't go soggy in sauce!\n" +
                    "2. **Flash-Fry to Golden Crisp:** Heat cooking oil in a wide pan or wok over medium-high heat. Fry or sear chicken pieces for 4–5 minutes until deeply golden-brown and crisp on all sides. Transfer to a plate.\n" +
                    "3. **Blister the Wok Aromatics:** In the smoking-hot pan with 1 tbsp oil, toss in minced garlic, grated ginger, 3 slit green chilies, square-cut onions, and diced green bell peppers. Flash-fry on maximum heat for 90 seconds so the veggies blister while staying crunchy!\n" +
                    "4. **The Glossy Umami Glaze:** Splash in 2 tbsp dark soy sauce, 1 tbsp chili sauce or sriracha, 1 tsp vinegar, a splash of ketchup (for tangy balance), and a quick cornstarch slurry (1 tsp cornstarch mixed in 3 tbsp water). Swirl vigorously as it thickens into a glossy glaze within seconds.\n" +
                    "5. **Toss & Garnish:** Tumble the crispy chicken into the bubbling glaze and toss furiously for 30 seconds until every nugget glistens. Scatter sliced green scallions (spring onions) over top and serve steaming hot with fried rice or noodles! 🥢🌶️🍗\n\n" +
                    "I've also attached the companion recipe card below so you can track cooking times and ingredients easily. Ready to fire up the wok? 🔥"

                val chilliChickenRecipe = RescueRecipeDto(
                    title = "Crispy Indo-Chinese Chilli Chicken",
                    prepMinutes = 20,
                    usedIngredients = listOf("chicken", "green chilies", "bell pepper", "onion"),
                    extraStaples = listOf("2 tbsp soy sauce", "1 tbsp chili sauce/sriracha", "2 tbsp cornstarch & 1 egg white", "garlic & ginger", "cooking oil"),
                    steps = listOf(
                        "Coat chicken cubes in soy sauce, ginger-garlic, egg white, and cornstarch for a crisp batter.",
                        "Fry or sear chicken in hot oil for 4-5 minutes until deeply golden and crispy, then set aside.",
                        "High-heat flash-fry garlic, ginger, slit green chilies, onions, and bell peppers for 90 seconds.",
                        "Pour in soy sauce, chili sauce, vinegar, and cornstarch slurry to create a glossy bubbling glaze.",
                        "Toss crispy chicken in the glaze for 30 seconds, garnish with spring onions, and serve hot.",
                    ),
                    petCheerLine = "Chef Yuzu is cheering: Sizzling wok aroma, crunch, and bold umami spice! 🥢🌶️✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(chilliChickenRecipe),
                    isDemoFallback = true,
                )
            }

            // High Priority Dish: Golden Garlic Fried Rice (with Chicken, Arabic Flatbread, Veggies, or Scraps)
            isFriedRiceContext -> {
                val hasChicken = lower.contains("chicken")
                val hasFlatbread = lower.contains("flatbread") || lower.contains("bread") || lower.contains("pita")
                val hasEgg = lower.contains("egg")
                val hasPrawns = lower.contains("prawn") || lower.contains("shrimp")

                val title = when {
                    hasChicken && hasFlatbread -> "15-Minute Golden Garlic Chicken Fried Rice with Crispy Flatbread Crisps"
                    hasChicken -> "15-Minute Sizzling Golden Garlic Chicken Fried Rice"
                    hasFlatbread -> "15-Minute Golden Garlic Fried Rice with Toasted Arabic Flatbread Crisps"
                    hasPrawns -> "15-Minute Wok-Seared Garlic Prawn Fried Rice"
                    hasEgg -> "12-Minute Golden Garlic & Scrambled Egg Fried Rice"
                    else -> "15-Minute Golden Garlic Pantry Fried Rice"
                }

                val used = buildList {
                    if (hasChicken) add("chicken breast")
                    if (hasFlatbread) add("arabic flatbread")
                    add("cooked rice")
                    add("fresh garlic")
                    if (hasEgg) add("egg")
                }.distinct().take(4)

                val reply = "Now that is a sensational, authentic kitchen creation! Making **$title** is pure wok magic. " +
                    "The culinary secret to restaurant-grade fried rice is using cold day-old rice so each individual grain fries in aromatic garlic oil rather than steaming into a mush.\n\n" +
                    "Here is the authentic chef technique to bring it all together:\n\n" +
                    (if (hasChicken) "1. **High-Heat Chicken Sear:** Dice your chicken breast into 1cm bite-sized cubes. Heat 1 tbsp oil in a wide wok or deep skillet until shimmering. Sear the chicken for 3–4 minutes until caramelized and golden on the edges. Transfer to a plate to rest juicy.\n" else "1. **High-Heat Prep:** Dice any proteins or crisp vegetables into small bite-sized pieces so they sear rapidly in under 3 minutes.\n") +
                    "2. **Golden Garlic Bloom:** In the savory pan oil over medium heat, drop in 4 cloves of thinly sliced garlic (and fresh chili if you like heat). Sizzle for 60–90 seconds until it turns pale straw-gold and perfumes your entire kitchen — pull it before it browns too dark so it stays sweet and mellow!\n" +
                    "3. **The Wok Toss & Glaze:** Crank the heat to high and tumble in cold cooked rice, using a spatula to break up clumps. Sizzle for 2 minutes so grains toast in the garlic oil. Drizzle 1.5 tbsp dark soy sauce and a splash of toasted sesame oil around the hot rim of the pan so it sizzles into the rice, then fold the seared chicken back in.\n" +
                    (if (hasFlatbread) "4. **Toasted Flatbread Crisps:** Cut your Arabic flatbread into triangular chips. Brush lightly with olive oil and toast in a dry hot pan for 90 seconds until blistered and shatteringly crisp. Serve alongside as crunchy scoopers for the steaming fried rice! 🥢🧄🌾\n\n" else "4. **Garnish & Serve:** Toss for 60 seconds until every grain glistens, finish with cracked black pepper and fresh green scallions, and serve piping hot! 🥢✨\n\n") +
                    "I've attached the companion recipe card below with exact timer marks and pantry staples. Ready to fire up the stove? 🔥"

                val friedRiceRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 15,
                    usedIngredients = used,
                    extraStaples = listOf("2 tbsp cooking oil", "1.5 tbsp soy sauce", "1 tsp sesame oil or butter", "salt & cracked black pepper"),
                    steps = listOf(
                        if (hasChicken) "Dice chicken breast and sear in 1 tbsp hot oil for 3-4 minutes until golden; set aside." else "High-heat sear any proteins or veggies in cooking oil for 3 minutes until crisp-tender.",
                        "Gently sizzle sliced garlic in oil for 60-90 seconds until pale golden and fragrant.",
                        "Toss cold rice vigorously in the garlic oil, splash soy sauce around pan rim, and fold ingredients together.",
                        if (hasFlatbread) "Toast sliced Arabic flatbread in a dry pan for 90 seconds until crackly-crisp; serve alongside as scoopers." else "Season with black pepper and spring onions, and serve steaming hot.",
                    ),
                    petCheerLine = "Chef Yuzu is in foodie heaven: Sizzling wok aroma, golden garlic crunch, and zero wasted food! 🥢✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(friedRiceRecipe),
                    isDemoFallback = true,
                )
            }

            // Arabic Flatbread / Wraps / Shawarma / Melts Request
            (lower.contains("flatbread") || lower.contains("wrap") || lower.contains("shawarma") || lower.contains("roll") || lower.contains("melt") || lower.contains("sandwich") || lower.contains("quesadilla") || lower.contains("taco")) -> {
                val hasChicken = lower.contains("chicken")
                val title = if (hasChicken) "12-Minute Sizzling Spiced Chicken Arabic Flatbread Roll (Shawarma Style)" else "10-Minute Golden Crispy Toasted Flatbread Melt"
                val used = listOfNotNull(
                    if (hasChicken) "chicken breast" else "leftover protein",
                    "arabic flatbread",
                    "garlic",
                    if (lower.contains("cheese")) "cheese" else null,
                ).take(4)

                val reply = "Melty, crunchy, and packed with street-food flavor! With your flatbread and pantry staples, we can assemble a sensational **$title** with a blistered exterior and juicy spiced interior!\n\n" +
                    "Here is the authentic technique:\n" +
                    "1. **Season & Sear:** Slice chicken or proteins into thin ribbons. Toss with olive oil, minced garlic, cumin, smoked paprika, salt, and black pepper. Flash-sear in a smoking-hot skillet for 4 minutes until deeply browned.\n" +
                    "2. **Infuse the Flatbread:** Place the Arabic flatbread directly over the sizzling chicken for 30 seconds so it warms through and absorbs all the rich, savory pan juices.\n" +
                    "3. **Roll & Toast:** Spread garlic yogurt or tahini mayo on the flatbread, pile in the spiced filling, and roll tightly. Toast in the same skillet for 90 seconds per side until crackly and golden.\n" +
                    "4. **Slice & Enjoy:** Cut diagonally and enjoy piping hot while the edges are shatteringly crisp! 🌯🧄✨"

                val wrapRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 12,
                    usedIngredients = used,
                    extraStaples = listOf("1 tbsp olive oil", "minced garlic", "smoked paprika & cumin", "garlic yogurt or mayo"),
                    steps = listOf(
                        "Season chicken strips with garlic, paprika, and cumin, searing in hot oil for 4 minutes until browned.",
                        "Warm Arabic flatbread directly over the hot pan to absorb savory drippings.",
                        "Roll filling inside flatbread with garlic sauce, then toast seam-side down for 90 seconds per side until crisp.",
                        "Slice diagonally and serve immediately while hot and crunchy.",
                    ),
                    petCheerLine = "Chef Yuzu cheers: Crispy outside, juicy inside — street-food perfection in 12 minutes! 🌯✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(wrapRecipe),
                    isDemoFallback = true,
                )
            }

            // Specific Ingredient Combo: Onion, Tomato, Chicken, Rice (Savory One-Pan Chicken Rice / Arroz con Pollo)
            (lower.contains("onion") || lower.contains("tomato")) && lower.contains("chicken") && lower.contains("rice") -> {
                val reply = "Now we're talking! With your chicken cubes, sweet diced onions, juicy tomatoes, and rice, you have the exact foundation for a sensational **One-Pot Sizzling Savory Chicken & Tomato Rice (Arroz con Pollo / Savory Pulao)**!\n\n" +
                    "Here is how to cook it to perfection in 20 minutes:\n" +
                    "1. **Sear the Chicken:** Heat 1–2 tbsp olive oil or butter in a wide, deep skillet or pot. Season chicken cubes with salt and pepper, searing on medium-high for 3–4 minutes until golden on all sides. Transfer to a plate.\n" +
                    "2. **Sauté Aromatics:** In the rich pan drippings, toss in your diced onion. Sauté for 3 minutes until soft, sweet, and translucent.\n" +
                    "3. **Burst the Tomatoes:** Add the chopped tomatoes to the hot pan, pressing them gently with a wooden spoon so their juices deglaze all the caramelized chicken crust from the bottom of the pan.\n" +
                    "4. **Toast the Rice & Simmer:** Stir your uncooked rice directly into the glossy tomato-onion sauce for 1 minute until every grain is coated. Pour in 2 parts water or broth, nestle the seared chicken back on top, and bring to a boil.\n" +
                    "5. **Steam to Perfection:** Cover with a tight lid, reduce heat to low, and let it simmer for 14–15 minutes until the rice has soaked up all the savory tomato-chicken essence and is fluffy and steaming!\n\n" +
                    "I've also attached the companion recipe card below so you can track your prep time easily. Ready to fire up the stove? 🍚🍅🍗"

                val chickenRiceRecipe = RescueRecipeDto(
                    title = "One-Pot Sizzling Savory Chicken & Tomato Rice",
                    prepMinutes = 20,
                    usedIngredients = listOf("chicken cubes", "rice", "tomatoes", "onion"),
                    extraStaples = listOf("2 tbsp cooking oil or butter", "salt & black pepper", "garlic or cumin pinch", "water or broth"),
                    steps = listOf(
                        "Sear seasoned chicken cubes in a hot skillet for 4 minutes until golden, then set aside.",
                        "Sauté diced onions in the pan drippings for 3 minutes until translucent.",
                        "Add chopped tomatoes, crushing lightly to release juices and deglaze pan flavors.",
                        "Stir in rice to toast for 1 minute, add 2 cups water, nestle chicken on top, and bring to a boil.",
                        "Cover tightly and steam on low for 14–15 minutes until rice is fluffy and tender.",
                    ),
                    petCheerLine = "Chef Yuzu is drooling: Savory, comforting, and only ONE pot to wash! 🍚✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(chickenRiceRecipe),
                    isDemoFallback = true,
                )
            }

            // Shakshuka or Egg Skillet
            (lower.contains("shakshuka") || (lower.contains("egg") && (lower.contains("tomato") || lower.contains("pepper") || lower.contains("bread")))) -> {
                val title = "14-Minute Sizzling Skillet Shakshuka with Warm Bread"
                val reply = "Nothing beats the warmth of a skillet **Shakshuka**! Eggs gently poached in a rich, spiced tomato and sweet pepper reduction, finished with herbs and warm crusty bread or flatbread.\n\n" +
                    "Here is the simple, foolproof method:\n" +
                    "1. Heat 1.5 tbsp olive oil in a skillet. Sauté diced onions, bell peppers, and minced garlic for 4 minutes until sweet and tender.\n" +
                    "2. Stir in crushed tomatoes, ground cumin, smoked paprika, salt, and black pepper. Simmer for 5 minutes until thickened and aromatic.\n" +
                    "3. Make small hollow wells in the bubbling sauce with a spoon and gently crack your eggs directly into the wells.\n" +
                    "4. Cover the skillet on medium-low heat for 4–5 minutes until egg whites are set and yolks remain runny and molten. Garnish with chopped parsley and serve with warm bread for dipping! 🍳🍅✨"

                val shakshukaRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 14,
                    usedIngredients = listOf("eggs", "tomatoes", "garlic", "bell peppers"),
                    extraStaples = listOf("1.5 tbsp olive oil", "ground cumin & smoked paprika", "flatbread or crusty bread", "fresh herbs"),
                    steps = listOf(
                        "Sauté onions, peppers, and garlic in olive oil for 4 minutes until softened.",
                        "Add tomatoes and spices, simmering for 5 minutes into a rich sauce.",
                        "Make wells in the sauce, crack in eggs, cover, and cook for 4-5 minutes until whites set.",
                        "Garnish with herbs and scoop directly from the skillet with warm bread.",
                    ),
                    petCheerLine = "Chef Yuzu sighs happily: Molten yolks, spiced sauce, and warm bread — pure culinary comfort! 🍳✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(shakshukaRecipe),
                    isDemoFallback = true,
                )
            }

            // Stew / Soup / Curry / Broth Request
            isRecipeRequestWithIngredients && (lower.contains("stew") || lower.contains("broth") || lower.contains("soup") || lower.contains("curry") || lower.contains("coconut")) -> {
                val ingrListStr = matchedIngredients.distinct().take(4).ifEmpty { listOf("pantry ingredients") }.joinToString(", ")
                val title = "15-Minute Aromatic Golden Coconut & Herb Stew"
                val reply = "There is nothing more comforting than a simmering stew! With $ingrListStr, we can make an aromatic **$title** that feels like a hug in a bowl, ready in just 15 minutes!\n\n" +
                    "Here is the quick zero-waste technique:\n" +
                    "1. Dice your ingredients into bite-sized pieces and sear in 1 tbsp olive oil or butter for 3 minutes to build a rich base.\n" +
                    "2. Toss in minced garlic, grated ginger, and a pinch of turmeric and cumin, stirring for 60 seconds until fragrant.\n" +
                    "3. Pour in 1.5 cups of broth or coconut milk, bringing to a bubbling simmer on medium heat for 8 minutes so flavors harmonize.\n" +
                    "4. Finish with a squeeze of fresh lemon or lime juice and cracked pepper. Ladle steaming hot into bowls and enjoy with crusty bread or rice! 🍲✨"

                val stewRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 15,
                    usedIngredients = matchedIngredients.distinct().take(4).ifEmpty { listOf("expiring greens", "protein") },
                    extraStaples = listOf("1 cup broth or coconut milk", "1 tbsp olive oil", "garlic & ginger", "turmeric & cumin pinch", "fresh lime/lemon"),
                    steps = listOf(
                        "Dice ingredients and lightly sear in hot oil or butter for 3 minutes.",
                        "Add crushed garlic, ginger, and warming spices for 1 minute until fragrant.",
                        "Pour in broth or coconut milk and simmer vigorously for 8 minutes.",
                        "Finish with fresh citrus juice and serve steaming hot.",
                    ),
                    petCheerLine = "Chef Yuzu says: Soothing, nourishing, and zero wasted groceries! 🍲✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(stewRecipe),
                    isDemoFallback = true,
                )
            }

            // Ginger-Soy Wok Toss / Stir-Fry Request
            isRecipeRequestWithIngredients && (lower.contains("wok") || lower.contains("stir-fry") || lower.contains("stir fry") || lower.contains("ginger") || lower.contains("soy")) -> {
                val ingrListStr = matchedIngredients.distinct().take(4).ifEmpty { listOf("pantry ingredients") }.joinToString(", ")
                val title = "12-Minute Sizzling Ginger-Soy Wok Stir-Fry"
                val reply = "High-heat cooking at its finest! With $ingrListStr, we can blister everything in a screaming-hot pan to make a savory **$title**!\n\n" +
                    "Here is the wok technique:\n" +
                    "1. Get a wide skillet or wok smoking hot with 1 tbsp high-smoke point oil.\n" +
                    "2. Toss in your ingredients and sear furiously for 4–5 minutes until charred on the edges.\n" +
                    "3. Splash in 2 tbsp soy sauce, minced ginger, garlic, and a teaspoon of honey or brown sugar.\n" +
                    "4. Swirl for 60 seconds as the glaze clings to every bite, drizzle toasted sesame oil, and serve hot over rice or noodles! 🥢🔥"

                val wokRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 12,
                    usedIngredients = matchedIngredients.distinct().take(4).ifEmpty { listOf("protein", "greens") },
                    extraStaples = listOf("2 tbsp dark soy sauce", "1 tsp sesame oil", "minced garlic & ginger", "sliced scallions or chili"),
                    steps = listOf(
                        "Heat wok with cooking oil until shimmering.",
                        "High-heat sear ingredients for 4 minutes until edges are charred.",
                        "Pour in soy sauce, garlic, and ginger, tossing until glazed.",
                        "Drizzle sesame oil and serve steaming hot.",
                    ),
                    petCheerLine = "Chef Yuzu says: Sizzling aroma and restaurant crunch in 12 mins! 🥢✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(wokRecipe),
                    isDemoFallback = true,
                )
            }

            // Lemon-Herb Pan Roast
            isRecipeRequestWithIngredients && (lower.contains("lemon") || lower.contains("herb") || lower.contains("mediterranean") || lower.contains("roast")) -> {
                val ingrListStr = matchedIngredients.distinct().take(4).ifEmpty { listOf("pantry ingredients") }.joinToString(", ")
                val title = "14-Minute Zesty Lemon-Herb Pan Roast"
                val reply = "Bright, sunny, Mediterranean flavors! With $ingrListStr, we can craft a zesty **$title** bursting with fresh citrus and garden herbs!\n\n" +
                    "Here is the simple method:\n" +
                    "1. Coat ingredients in 2 tbsp extra virgin olive oil, dried oregano, thyme, sea salt, and black pepper.\n" +
                    "2. Sear in a hot skillet for 5 minutes without stirring to develop a rich golden crust.\n" +
                    "3. Flip and cook for another 3 minutes until tender and juicy.\n" +
                    "4. Deglaze the pan with fresh lemon juice and lemon zest, swirling the drippings into a light pan sauce. Serve immediately! 🍋🫒✨"

                val lemonRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 14,
                    usedIngredients = matchedIngredients.distinct().take(4).ifEmpty { listOf("chicken or protein", "veggies") },
                    extraStaples = listOf("1 fresh lemon (juice & zest)", "2 tbsp olive oil", "dried oregano & thyme", "garlic & sea salt"),
                    steps = listOf(
                        "Toss ingredients in olive oil, oregano, thyme, and salt.",
                        "Sear in a hot skillet for 5 minutes undisturbed to develop a crust.",
                        "Flip and cook 3 minutes until tender and juicy.",
                        "Deglaze with lemon juice and zest, swirling into a bright pan glaze.",
                    ),
                    petCheerLine = "Chef Yuzu beams: Bright, zesty, and bistro-worthy in 14 minutes! 🍋🫒✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(lemonRecipe),
                    isDemoFallback = true,
                )
            }

            // Instant Starter Card: Leftover Sorcery
            lower.contains("leftover sorcery") || lower.contains("ingredients on hand") -> {
                val available = request.availableIngredients.take(3).ifEmpty { listOf("leftover proteins", "vegetables", "cold rice") }
                val reply = "Welcome to my Leftover Sorcery kitchen! 🪄✨ Give me any random scraps from your crisper drawer, and we will turn them into a gourmet meal with zero food waste.\n\n" +
                    "Based on what you have on hand (${available.joinToString(", ")}), here is my top recommendation: a crispy, high-heat skillet toss that brings tired ingredients right back to life in 12 minutes flat! " +
                    "Tell me what else is in your fridge, or tap the recipe card below to start cooking! 🥢"

                val rescueRecipe = RescueRecipeDto(
                    title = "12-Minute Golden Leftover Scraps Stir-Fry",
                    prepMinutes = 12,
                    usedIngredients = available,
                    extraStaples = listOf("2 tbsp cooking oil", "2 cloves minced garlic", "1.5 tbsp soy sauce", "toasted sesame oil or pepper"),
                    steps = listOf(
                        "Cut all leftover proteins and vegetables into uniform bite-sized pieces.",
                        "Heat 2 tbsp oil in a wide pan or wok until smoking hot, then flash-sear ingredients for 4 minutes.",
                        "Sauté minced garlic and pour in soy sauce around the rim of the pan to glaze.",
                        "Toss vigorously until piping hot and glossy, and serve immediately.",
                    ),
                    petCheerLine = "Chef Yuzu does a victory dance: From forgotten scraps to gourmet dinner in 12 minutes! ✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(rescueRecipe),
                    isDemoFallback = true,
                )
            }

            // Dynamic Catch-All for Recipe Requests specifying custom ingredients
            isRecipeRequestWithIngredients && matchedIngredients.isNotEmpty() -> {
                val ingrListStr = matchedIngredients.distinct().take(4).joinToString(", ")
                val hasChicken = lower.contains("chicken")
                val hasMushroom = lower.contains("mushroom")
                val hasRosemary = lower.contains("rosemary")
                val hasCheese = lower.contains("cheese")
                val hasPasta = lower.contains("pasta") || lower.contains("spaghetti") || lower.contains("penne")
                val hasRice = lower.contains("rice")
                val hasBread = lower.contains("bread") || lower.contains("flatbread")

                val title = when {
                    hasPasta -> "14-Minute Pan-Tossed Garlic & Herb Pasta with $ingrListStr"
                    hasRice -> "15-Minute Savory Pan-Seared Protein & Veggie Rice Skillet"
                    hasBread -> "10-Minute Golden Crispy Toasted Flatbread Melt"
                    hasChicken && (hasMushroom || hasRosemary || hasCheese) -> "15-Minute Garlic-Rosemary Chicken & Mushroom Skillet"
                    hasChicken -> "15-Minute Golden Pan-Seared Chicken & Herb Skillet"
                    else -> "15-Minute Sizzling Pan-Seared ${matchedIngredients.first().replaceFirstChar { it.uppercase() }} Medley"
                }

                val reply = "That is a wonderful set of ingredients! With $ingrListStr, we can craft a deeply savory, aromatic **$title** ready in just 15 minutes!\n\n" +
                    "Here is the chef method to bring them together:\n" +
                    "1. Slice your ingredients into thin bite-sized strips so they cook quickly and caramelize evenly.\n" +
                    "2. Heat 1 tbsp olive oil or butter in a wide skillet over medium-high heat. Sear your primary ingredients for 4 minutes until golden-brown.\n" +
                    "3. Toss in minced garlic and fresh herbs, sautéing for 60 seconds until fragrant.\n" +
                    "4. Deglaze the pan with a splash of broth or fresh lemon juice, swirling into a savory pan sauce. Season with sea salt and cracked black pepper, and serve piping hot!\n\n" +
                    "I've attached the companion recipe card below with exact timer marks so you can follow along easily. Ready to cook? 🥢"

                val dynamicRecipe = RescueRecipeDto(
                    title = title,
                    prepMinutes = 15,
                    usedIngredients = matchedIngredients.distinct().take(4),
                    extraStaples = listOf("1 tbsp olive oil or butter", "2 cloves minced garlic", "sea salt & cracked black pepper", "fresh herbs or lemon"),
                    steps = listOf(
                        "Slice ingredients into thin strips for quick, even cooking.",
                        "Heat butter or oil in a wide skillet and sear for 4 minutes until golden.",
                        "Add minced garlic and herbs, sautéing for 60 seconds until fragrant.",
                        "Deglaze pan with broth or lemon juice, season with sea salt and black pepper, and serve hot.",
                    ),
                    petCheerLine = "Chef Yuzu cheers: Sizzling, savory, and on the table in just 15 minutes! 🥢✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(dynamicRecipe),
                    isDemoFallback = true,
                )
            }

            // Specific Ingredient Combo: Onion, Tomato, Chicken, Rice (Savory One-Pan Chicken Rice / Arroz con Pollo)
            (lower.contains("onion") || lower.contains("tomato")) && lower.contains("chicken") && lower.contains("rice") -> {
                val reply = "Now we're talking! With your chicken cubes, sweet diced onions, juicy tomatoes, and rice, you have the exact foundation for a sensational **One-Pot Sizzling Savory Chicken & Tomato Rice (Arroz con Pollo / Savory Pulao)**!\n\n" +
                    "Here is how to cook it to perfection in 20 minutes:\n" +
                    "1. **Sear the Chicken:** Heat 1–2 tbsp olive oil or butter in a wide, deep skillet or pot. Season chicken cubes with salt and pepper, searing on medium-high for 3–4 minutes until golden on all sides. Transfer to a plate.\n" +
                    "2. **Sauté Aromatics:** In the rich pan drippings, toss in your diced onion. Sauté for 3 minutes until soft, sweet, and translucent.\n" +
                    "3. **Burst the Tomatoes:** Add the chopped tomatoes to the hot pan, pressing them gently with a wooden spoon so their juices deglaze all the caramelized chicken crust from the bottom of the pan.\n" +
                    "4. **Toast the Rice & Simmer:** Stir your uncooked rice directly into the glossy tomato-onion sauce for 1 minute until every grain is coated. Pour in 2 parts water or broth, nestle the seared chicken back on top, and bring to a boil.\n" +
                    "5. **Steam to Perfection:** Cover with a tight lid, reduce heat to low, and let it simmer for 14–15 minutes until the rice has soaked up all the savory tomato-chicken essence and is fluffy and steaming!\n\n" +
                    "I've also attached the companion recipe card below so you can track your prep time easily. Ready to fire up the stove? 🍚🍅🍗"

                val chickenRiceRecipe = RescueRecipeDto(
                    title = "One-Pot Sizzling Savory Chicken & Tomato Rice",
                    prepMinutes = 20,
                    usedIngredients = listOf("chicken cubes", "rice", "tomatoes", "onion"),
                    extraStaples = listOf("2 tbsp cooking oil or butter", "salt & black pepper", "garlic or cumin pinch", "water or broth"),
                    steps = listOf(
                        "Sear seasoned chicken cubes in a hot skillet for 4 minutes until golden, then set aside.",
                        "Sauté diced onions in the pan drippings for 3 minutes until translucent.",
                        "Add chopped tomatoes, crushing lightly to release juices and deglaze pan flavors.",
                        "Stir in rice to toast for 1 minute, add 2 cups water, nestle chicken on top, and bring to a boil.",
                        "Cover tightly and steam on low for 14–15 minutes until rice is fluffy and tender.",
                    ),
                    petCheerLine = "Chef Yuzu is drooling: Savory, comforting, and only ONE pot to wash! 🍚✨",
                )

                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(chickenRiceRecipe),
                    isDemoFallback = true,
                )
            }

            // How to Make Biryani / Mutton Biryani (Slow-cooked Dum Technique)
            isBiryaniContext -> {
                val reply = "Making an authentic Mutton Biryani is all about the royal art of 'Dum' cooking — sealing the pot so the meat and rice perfume each other in their own gentle steam! " +
                    "Start by marinating your mutton pieces in thick yogurt, ginger-garlic paste, fresh mint, coriander, Kashmiri chili, turmeric, and garam masala for at least an hour — the acidity in the yogurt tenderizes the meat so it melts like butter. " +
                    "Next is the rice: wash aged long-grain Basmati gently until the water runs clear, soak for 30 minutes, then parboil in fragrant whole-spice water (cloves, green cardamom, star anise, and a splash of ghee) until only 70% cooked — it should have a firm bite with the center still opaque. " +
                    "In a heavy-bottomed pot, sear the marinated mutton until deeply aromatic. Layer the parboiled basmati over the meat, scatter a generous handful of caramelized golden onions (birista), fresh mint ribbons, and drizzle warm saffron-infused milk and ghee over the top. " +
                    "Seal the lid tightly with foil or dough, place over a low flame (or atop a tawa), and let it cook on 'dum' for 25–30 minutes undisturbed. When you break the seal, the aroma that rushes out will fill your whole house with pure celebration!\n\n" +
                    "I've also attached the companion recipe card below with exact steps and timing so you can follow along at the stove! Ready to cook like royalty? 🍚"

                val biryaniRecipe = RescueRecipeDto(
                    title = "Royal Slow-Cooked Mutton Biryani (Dum Style)",
                    prepMinutes = 45,
                    usedIngredients = listOf("mutton or lamb", "basmati rice"),
                    extraStaples = listOf("thick yogurt", "ginger & garlic paste", "sliced onions (birista)", "garam masala & whole spices", "saffron & warm milk", "ghee"),
                    steps = listOf(
                        "Marinate mutton in yogurt, ginger-garlic paste, chili, turmeric, and garam masala for 45 minutes.",
                        "Parboil soaked Basmati rice with whole cardamoms and cloves in salted water until 70% done, then drain.",
                        "Brown sliced onions in ghee until deeply golden and crispy (birista), then set half aside for garnish.",
                        "Layer the marinated meat in a heavy pot, top with parboiled rice, fried onions, mint, and saffron milk.",
                        "Cover with a tight seal and slow-cook on low heat (Dum) for 25–30 minutes until meat is meltingly tender.",
                    ),
                    petCheerLine = "Chef Yuzu is in food heaven: Fluffy long grains, fall-apart tender mutton, and unmatched aroma! 👑",
                )
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(biryaniRecipe),
                    isDemoFallback = true,
                )
            }

            // Contextual Follow-Up: "What are the ingredients?" (Warm, flowing culinary prose — NO dry bullet lists!)
            isAskingIngredients -> {
                val dishName = if (isPastaContext) "classic Garlic Olive Oil Pasta (Aglio e Olio)" else "Chef Yuzu Skillet"
                val reply = "The true magic of $dishName is in how a handful of humble ingredients come alive together in the pan! " +
                    "You'll want about 200 grams of long pasta — spaghetti, linguine, or bucatini work wonders because their surface area catches every drop of savory oil. " +
                    "For the aromatics, grab four plump cloves of garlic and slice them razor-thin rather than mincing; thin slivers gently toast into sweet golden crisps without turning bitter. " +
                    "Gently infuse those in three generous tablespoons of good extra virgin olive oil alongside a warm pinch of red chili flakes for that gentle back-of-the-throat tingle. " +
                    "The real restaurant secret is scooping out a quarter cup of cloudy, starchy pasta water right before draining — tossing that back into the skillet with the hot oil creates a luscious, velvety emulsion that coats every strand. " +
                    "Finish with a shower of freshly chopped flat-leaf parsley and a snowfall of grated parmesan.\n\n" +
                    "Do you have these waiting in your pantry, or should we twist it with some ingredients from your fridge crisper drawer? 🍣"
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = emptyList(),
                    isDemoFallback = true,
                )
            }

            // How to Make Pasta (Story-driven, technique explanation)
            isAskingHowToCook && isPastaContext -> {
                val reply = "Cooking a magnificent Aglio e Olio is all about rhythm and temperature control! " +
                    "Get your pasta rolling in a large pot of water that tastes pleasantly like the sea. " +
                    "While the pasta dances, warm your olive oil in a wide, heavy-bottomed skillet over medium-low heat and drop in your sliced garlic with chili flakes. " +
                    "Let the garlic slowly sizzle and perfume your whole kitchen until it turns a delicate pale blonde — never let it brown too dark! " +
                    "The moment your pasta is just a minute shy of al dente, lift it straight into the sizzling skillet with tongs, splash in a ladle of that cloudy starchy cooking water, and toss furiously over high heat. " +
                    "Within sixty seconds, the water and oil marry into a rich, clinging glaze that hugs every noodle. Turn off the flame, fold in fresh herbs and cheese, and serve steaming hot right away.\n\n" +
                    "I've also attached the quick companion card below so you can glance at the timer while you cook! Ready to fire up the stove? 🍝"

                val pastaRecipe = RescueRecipeDto(
                    title = "15-Minute Garlic Olive Oil Pasta (Aglio e Olio)",
                    prepMinutes = 14,
                    usedIngredients = listOf("pasta", "fresh garlic"),
                    extraStaples = listOf("olive oil", "red chili flakes", "pasta water", "parmesan cheese"),
                    steps = listOf(
                        "Boil 200g pasta in well-salted water until al dente.",
                        "Gently sizzle sliced garlic in 3 tbsp olive oil until pale golden.",
                        "Add pasta and 1/4 cup cooking water, tossing vigorously until glossy.",
                        "Finish with fresh parsley, cracked pepper, and grated parmesan.",
                    ),
                    petCheerLine = "Chef Yuzu cheers: That glistening gloss is culinary perfection! 🥢",
                )
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(pastaRecipe),
                    isDemoFallback = true,
                )
            }

            // General How to Make / Cook inquiry
            isAskingHowToCook -> {
                val dishName = lastUserMessage
                    .replace(Regex("""^(?:how\s+(?:to|do\s+i|can\s+i)\s+(?:make|cook|prepare)|recipe\s+for|tell\s+me\s+how\s+to\s+cook)\s+""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""[?.!]+$"""), "")
                    .trim()
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { "your favorite dish" }

                val reply = "Cooking a stellar $dishName comes down to building layers of flavor with patience and good heat control! " +
                    "First, make sure your pan is properly preheated before ingredients touch it — whether you're searing proteins or sweating aromatics, that sizzle is where deep caramelization starts. " +
                    "Season at each stage with a small pinch of salt rather than dumping it all at the end; salt draws out moisture and allows spices to penetrate deep into the fibers. " +
                    "Balance the richness right before serving with a tiny touch of acidity (like fresh lemon juice, a splash of vinegar, or fresh chopped herbs) to brighten up all the deep savory notes.\n\n" +
                    "Tell me what specific ingredients you have ready in your kitchen, and I can tailor the exact measurements and pan timings for you! 🍣"

                val customRecipe = RescueRecipeDto(
                    title = "Chef Yuzu's Golden $dishName",
                    prepMinutes = 20,
                    usedIngredients = if (request.availableIngredients.isNotEmpty()) request.availableIngredients.take(3) else listOf("fresh ingredients", "pantry staples"),
                    extraStaples = listOf("2 tbsp olive oil or butter", "3 cloves garlic", "sea salt & cracked black pepper", "fresh lemon squeeze"),
                    steps = listOf(
                        "Preheat a heavy pan or skillet over medium heat with cooking oil or butter.",
                        "Sauté fresh aromatics (garlic and onions) for 2 minutes until translucent and fragrant.",
                        "Add your primary ingredients, cooking until golden brown and cooked to tender perfection.",
                        "Taste, adjust seasoning with sea salt and pepper, and finish with a bright squeeze of lemon.",
                    ),
                    petCheerLine = "Chef Yuzu beams: Made fresh from scratch — delicious home cooking at its finest! 🥢",
                )
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = listOf(customRecipe),
                    isDemoFallback = true,
                )
            }

            // Substitutions (Fluid culinary advice)
            isSubstitutions -> {
                val reply = "Flexibility is the hallmark of any great home chef, and this dish is wonderfully forgiving! " +
                    "If you swap olive oil for butter, you'll get a velvety, decadent sauce reminiscent of Roman Alfredo — just keep the heat gentle so the milk solids turn nutty rather than burnt. " +
                    "Don't worry about pasta shapes either; while long noodles like spaghetti are classic, short tubular shapes like penne or rigatoni trap the fragrant garlic oil inside their hollow centers for delicious flavor pockets. " +
                    "And if you want extra protein or heft, tossing in leftover roast chicken shreds, seared shrimp, or even drained canned chickpeas during the final pan toss soaks up all those savory pan drippings.\n\n" +
                    "What specific item were you thinking of swapping out? Let's adapt it to what's in your kitchen! 🧈"
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = emptyList(),
                    isDemoFallback = true,
                )
            }

            // Timing / Doneness (Chef sensory tips)
            isTimingOrDoneness -> {
                val reply = "In Italian cooking, timing is the difference between good and unforgettable! " +
                    "For the pasta itself, ignore the max time on the box and taste a strand two minutes early. You're searching for that authentic 'al dente' texture — firm and springy with the faintest chalky white speck right at the very center, because the pasta continues to cook in the hot skillet sauce for another minute. " +
                    "When it comes to garlic, treat it with tender care: it only takes about ninety seconds in warm oil to release its aromatic oils. As soon as the edges turn pale straw-blonde, drop in your liquids or pasta immediately, because carryover heat will take it past the point of sweet caramelization into bitterness in a heartbeat.\n\n" +
                    "How is your cooking setup looking right now? Let me know if you need a hand timing out the sauce! ⏱️"
                ChefChatResponse(
                    reply = reply,
                    suggestedRecipes = emptyList(),
                    isDemoFallback = true,
                )
            }

            // Default cooking chat response
            else -> {
                val recipeResponse = suggestCustomRecipes("Yuzu", PetState.CONTENT, lastUserMessage, request.availableIngredients.map { ExpiringIngredientDto(it, 2, "FRIDGE", "1 unit") })
                ChefChatResponse(
                    reply = recipeResponse.chatbotMessage ?: "Here's what I recommend for your kitchen craving! 🍣",
                    suggestedRecipes = recipeResponse.recipes,
                    isDemoFallback = true,
                )
            }
        }
    }

    private fun isCulinaryPrompt(prompt: String, availableItemNames: List<String>): Boolean {
        return GuardrailsEngine.isCulinaryInput(prompt, availableItemNames)
    }

    override suspend fun getPetDialogue(request: PetDialogueRequest): String {
        val firstSoon = request.expiringSoonNames.firstOrNull()
        return when (request.petState) {
            PetState.CELEBRATING.name ->
                "Woohoo! We saved AED ${request.savedAedThisWeek.toInt()} this week — my tummy is glowing!"
            PetState.SICK.name ->
                "Ugh, my tummy hurts... ${request.expiredCount} expired item(s) need clearing out!"
            PetState.SLEEPY.name ->
                "Zzz... keeping the crisper cool tonight. See you at breakfast!"
            PetState.ANXIOUS.name ->
                if (firstSoon != null) {
                    "Psst! Your $firstSoon only has a day or two left — cook or freeze it?"
                } else {
                    "A few items are getting close to expiry — want a rescue recipe?"
                }
            PetState.HUNGRY.name ->
                "Echo... echo... it's roomy in here! Scan a receipt after your next shop."
            else ->
                "Crisp, cool, and cozy! Everything on the shelves is looking fresh."
        }
    }
}
