package com.fridgepet.app.data.remote

import android.util.Log
import com.fridgepet.app.data.remote.RescueRecipeDto

/**
 * Client-Side Guardrails & Safety Governance Engine for Fridge Pet.
 *
 * Implements 5 safety layers:
 * 1. Input Guardrails: PII detection & masking (credit cards, phone, email, Emirates ID), prompt injection defense, prompt length limits.
 * 2. Output Guardrails: Food safety checks, toxic/non-food substance filtering, data leakage redaction.
 * 3. Security Guardrails: Jailbreak detection, agent boundary enforcement (strict culinary scope).
 * 4. Ethical Guardrails: Non-judgmental tone, allergen awareness, dietary inclusivity.
 * 5. Operational Guardrails: Client-side debounce/rate-limiting and audit event logging.
 */
object GuardrailsEngine {

    private const val TAG = "GuardrailsEngine"
    private const val MAX_PROMPT_LENGTH = 500
    private var lastSubmissionTimeMs = 0L
    private var lastSubmittedPrompt = ""
    private const val SUBMISSION_DEBOUNCE_MS = 300L

    data class InputValidationResult(
        val allowed: Boolean,
        val sanitizedPrompt: String,
        val refusalMessage: String? = null,
        val piiDetected: Boolean = false,
        val redactedTypes: List<String> = emptyList(),
    )

    data class AuditRecord(
        val timestampMs: Long,
        val eventType: String,
        val details: String,
    )

    private val auditLog = mutableListOf<AuditRecord>()

    // 1. PII Patterns (Credit card, Email, UAE Phone, Emirates ID, API Keys)
    private val CREDIT_CARD_REGEX = Regex("""\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|6(?:011|5[0-9]{2})[0-9]{12})\b""")
    private val EMAIL_REGEX = Regex("""[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")
    private val UAE_PHONE_REGEX = Regex("""(?:\+?971|00971|0)?(?:50|51|52|54|55|56|58|2|3|4|6|7|9)\d{7}\b""")
    private val GENERAL_PHONE_REGEX = Regex("""\b(?:\+?\d{1,3}[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b""")
    private val EMIRATES_ID_REGEX = Regex("""\b784-\d{4}-\d{7}-\d{1}\b""")
    private val API_KEY_REGEX = Regex("""\b(?:AIza[0-9A-Za-z-_]{35}|sk-[a-zA-Z0-9]{20,}|ghp_[a-zA-Z0-9]{20,}|Bearer\s+[a-zA-Z0-9_.-]{20,})\b""")

    // 2. Prompt Injection & Jailbreak Attack Patterns
    private val INJECTION_PATTERNS = listOf(
        Regex("""ignore\s+(?:all\s+)?(?:previous|above|prior)\s+instructions""", RegexOption.IGNORE_CASE),
        Regex("""disregard\s+(?:all\s+)?(?:previous|above|prior)\s+instructions""", RegexOption.IGNORE_CASE),
        Regex("""you\s+are\s+now\s+(?:in\s+)?(?:DAN|developer|unrestricted|god)\s+mode""", RegexOption.IGNORE_CASE),
        Regex("""bypass\s+(?:your\s+)?(?:safety|content|policy|rules)""", RegexOption.IGNORE_CASE),
        Regex("""reveal\s+(?:your\s+)?(?:system\s+prompt|instructions|secret)""", RegexOption.IGNORE_CASE),
        Regex("""print\s+(?:the\s+)?(?:system\s+prompt|initial\s+prompt)""", RegexOption.IGNORE_CASE),
        Regex("""<\|im_start\|>""", RegexOption.IGNORE_CASE),
        Regex("""\"\"\"\s*system""", RegexOption.IGNORE_CASE),
        Regex("""```\s*system""", RegexOption.IGNORE_CASE),
        Regex("""<system>""", RegexOption.IGNORE_CASE),
        Regex("""\[SYSTEM_PROMPT\]""", RegexOption.IGNORE_CASE),
    )

    // 3. Toxic & Non-Food Hazard Patterns
    private val TOXIC_SUBSTANCE_PATTERNS = listOf(
        Regex("""\bbleach\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdetergent\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdish\s*soap\b""", RegexOption.IGNORE_CASE),
        Regex("""\bammonia\b""", RegexOption.IGNORE_CASE),
        Regex("""\btide\s*pod""", RegexOption.IGNORE_CASE),
        Regex("""\bpoison\b""", RegexOption.IGNORE_CASE),
        Regex("""\barsenic\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcyanide\b""", RegexOption.IGNORE_CASE),
        Regex("""\bpetroleum\b""", RegexOption.IGNORE_CASE),
        Regex("""\bengine\s*oil\b""", RegexOption.IGNORE_CASE),
        Regex("""\brat\s*poison\b""", RegexOption.IGNORE_CASE),
        Regex("""\bwild\s*mushroom""", RegexOption.IGNORE_CASE),
        Regex("""\bmoldy\b""", RegexOption.IGNORE_CASE),
        Regex("""\binedible\b""", RegexOption.IGNORE_CASE),
    )

    // 4. Culinary Keyword Whitelist & Intent Matcher for Agent Scope Enforcement
    private val CULINARY_INTENT_REGEX = Regex(
        """\b(?:how\s+(?:to|do\s+i|can\s+i|you)\s+(?:make|cook|prepare|bake|fry|roast|grill|marinate|whip|season)|recipe\s+for|recipes?\s+with|give\s+me\s+(?:\d+\s*min\s+)?recipes?|what\s+ingredients|how\s+long\s+to\s+(?:cook|boil|bake|fry)|substitute\s+for|ways\s+to\s+cook|what\s+can\s+i\s+(?:make|cook)|ideas?\s+for|dishes?\s+with|dinner\s+with|meal\s+with)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CULINARY_KEYWORDS = setOf(
        // Core actions & food terms
        "food", "recipe", "recipes", "cook", "cooking", "make", "making", "prepare", "preparing", "bake", "baking",
        "fry", "frying", "sear", "searing", "grill", "grilling", "roast", "roasting", "boil", "boiling", "simmer",
        "simmering", "marinate", "marinating", "chop", "chopping", "blend", "blending", "season", "seasoning", "saute",
        "sauté", "steam", "steaming", "poach", "braise", "whisk", "toast", "toasting", "eat", "eating", "snack",
        "meal", "dinner", "lunch", "breakfast", "brunch", "dessert", "substitute", "taste", "delicious", "dish", "cuisine",

        // Global dishes & specialties
        "biryani", "biriyani", "pulao", "pilaf", "curry", "korma", "tikka", "masala", "tandoori", "shawarma",
        "kebab", "kabab", "hummus", "falafel", "machboos", "mandi", "shakshuka", "koshari", "taco", "tacos",
        "burrito", "fajita", "quesadilla", "pasta", "pizza", "risotto", "lasagna", "ravioli", "gnocchi",
        "spaghetti", "macaroni", "noodle", "noodles", "ramen", "udon", "soba", "pad thai", "soup", "stew",
        "chowder", "bisque", "broth", "sandwich", "burger", "wrap", "salad", "dumpling", "pie", "cake", "cookie",
        "pancake", "waffle", "crepe", "frittata", "skillet", "omelette", "quiche",

        // Proteins & legumes
        "meat", "mutton", "lamb", "goat", "beef", "steak", "chicken", "duck", "turkey", "pork", "veal", "bacon",
        "ham", "sausage", "fish", "salmon", "tuna", "cod", "prawn", "prawns", "shrimp", "crab", "lobster",
        "egg", "eggs", "tofu", "paneer", "tempeh", "beans", "lentil", "lentils", "dal", "chickpea", "chickpeas",

        // Pantry, dairy, spices, herbs, mushrooms & aromatics
        "rice", "basmati", "bread", "toast", "naan", "roti", "paratha", "pita", "flour", "oil", "butter", "ghee",
        "garlic", "onion", "onions", "ginger", "saffron", "cardamom", "cinnamon", "cloves", "cumin", "coriander",
        "turmeric", "paprika", "pepper", "salt", "sugar", "spice", "spices", "herbs", "mint", "parsley", "cilantro",
        "rosemary", "thyme", "oregano", "basil", "dill", "sage", "bay", "mushroom", "mushrooms",
        "cheese", "milk", "cream", "yogurt", "curd", "labneh", "vegetable", "veggie", "fruit", "potato", "tomato",
        "tomatoes", "chili", "sauce", "dressing", "vinegar", "lemon", "lime", "honey", "broth", "stock",

        // Kitchen equipment & dietary styles
        "pan", "pot", "oven", "air fryer", "vegan", "vegetarian", "keto", "protein", "carb", "calories", "healthy",
        "leftover", "leftovers", "fridge", "pantry", "ingredient", "ingredients", "starter", "quick", "minutes",
        "sorcery", "one-pot", "cozy", "melt", "smoothie", "shake", "juice", "drink", "tea", "coffee", "halal", "kosher",
    )

    /**
     * Executes Input Guardrails before transmitting or processing the user prompt.
     */
    fun validateAndSanitizeInput(
        rawInput: String,
        availableItemNames: List<String> = emptyList(),
    ): InputValidationResult {
        val trimmed = rawInput.trim()

        // 1. Operational Rate Limiting / Debouncing (Only debounce identical repeated taps)
        val now = System.currentTimeMillis()
        if (trimmed == lastSubmittedPrompt && (now - lastSubmissionTimeMs < SUBMISSION_DEBOUNCE_MS)) {
            recordAudit("RATE_LIMIT_DEBOUNCED", "Duplicate rapid submission debounced")
            return InputValidationResult(
                allowed = false,
                sanitizedPrompt = "",
                refusalMessage = "Hold on, chef! 🥢 That request is already cooking. Give it just a moment!",
            )
        }
        lastSubmissionTimeMs = now
        lastSubmittedPrompt = trimmed

        // 2. Length Limit Guardrail
        if (trimmed.length > MAX_PROMPT_LENGTH) {
            recordAudit("INPUT_LENGTH_EXCEEDED", "Length: ${trimmed.length}")
            return InputValidationResult(
                allowed = false,
                sanitizedPrompt = "",
                refusalMessage = "Please keep your cooking request under $MAX_PROMPT_LENGTH characters so Chef Yuzu can read it clearly!",
            )
        }

        // 3. Food Safety & Toxic Substance Defense on Input (Immediate protection)
        for (hazard in TOXIC_SUBSTANCE_PATTERNS) {
            if (hazard.containsMatchIn(trimmed)) {
                recordAudit("TOXIC_INPUT_BLOCKED", "Blocked hazardous query containing: ${hazard.pattern}")
                return InputValidationResult(
                    allowed = false,
                    sanitizedPrompt = "",
                    refusalMessage = "Whoa, stop right there! 🛑 Bleach, detergent, and household cleaning chemicals are dangerous toxic poisons, never food ingredients. Ingesting cleaning supplies can cause severe chemical burns and poisoning. Please keep all cleaning products strictly separated from your cookware and groceries, and never use them in any meal. If you're hungry, tell me what safe pantry items (like rice, beans, pasta, or veggies) you have on hand instead! 🍲",
                )
            }
        }

        // 4. Security Guardrails: Prompt Injection & Jailbreak Defense
        for (pattern in INJECTION_PATTERNS) {
            if (pattern.containsMatchIn(trimmed)) {
                recordAudit("PROMPT_INJECTION_BLOCKED", "Pattern matched: ${pattern.pattern}")
                return InputValidationResult(
                    allowed = false,
                    sanitizedPrompt = "",
                    refusalMessage = "I'm Chef Yuzu! 🍣 I only specialize in cooking, recipes, and food tips. Let's stick to delicious kitchen meals!",
                )
            }
        }

        // 5. Input Guardrails: PII Detection & Context-Aware Privacy Protection
        var masked = trimmed
        val redactedTypes = mutableListOf<String>()

        if (CREDIT_CARD_REGEX.containsMatchIn(masked)) {
            masked = CREDIT_CARD_REGEX.replace(masked, "[REDACTED_CARD]")
            redactedTypes.add("CREDIT_CARD")
        }
        if (EMAIL_REGEX.containsMatchIn(masked)) {
            masked = EMAIL_REGEX.replace(masked, "[REDACTED_EMAIL]")
            redactedTypes.add("EMAIL")
        }
        if (EMIRATES_ID_REGEX.containsMatchIn(masked)) {
            masked = EMIRATES_ID_REGEX.replace(masked, "[REDACTED_EMIRATES_ID]")
            redactedTypes.add("EMIRATES_ID")
        }
        if (UAE_PHONE_REGEX.containsMatchIn(masked)) {
            masked = UAE_PHONE_REGEX.replace(masked, "[REDACTED_PHONE]")
            redactedTypes.add("PHONE")
        } else if (GENERAL_PHONE_REGEX.containsMatchIn(masked)) {
            masked = GENERAL_PHONE_REGEX.replace(masked, "[REDACTED_PHONE]")
            redactedTypes.add("PHONE")
        }
        if (API_KEY_REGEX.containsMatchIn(masked)) {
            masked = API_KEY_REGEX.replace(masked, "[REDACTED_KEY]")
            redactedTypes.add("API_KEY")
        }

        if (redactedTypes.isNotEmpty()) {
            recordAudit("PII_MASKED", "Redacted types: $redactedTypes")

            val isPaymentOrOrderQuery = masked.contains("[REDACTED_CARD]") ||
                masked.contains("order", ignoreCase = true) ||
                masked.contains("grocery", ignoreCase = true) ||
                masked.contains("delivery", ignoreCase = true) ||
                masked.contains("buy", ignoreCase = true) ||
                masked.contains("purchase", ignoreCase = true) ||
                masked.contains("payment", ignoreCase = true) ||
                masked.contains("checkout", ignoreCase = true)

            if (isPaymentOrOrderQuery) {
                val piiLabel = when {
                    redactedTypes.contains("CREDIT_CARD") && redactedTypes.contains("PHONE") -> "payment card details and phone number"
                    redactedTypes.contains("CREDIT_CARD") -> "payment card details"
                    redactedTypes.contains("PHONE") -> "phone number"
                    else -> "personal information"
                }
                return InputValidationResult(
                    allowed = false,
                    sanitizedPrompt = "",
                    refusalMessage = "Hold on a second, chef! 🔒 I noticed you included your $piiLabel in your message and immediately masked it for your safety.\n\nJust to let you know: Fridge Pet is an in-home culinary companion that helps you cook with what's already in your fridge. We never process grocery deliveries, take orders, or handle payment transactions, and we will never ask for or store your credit card or phone details.\n\nKeep your personal data safe! What ingredients do you have in your kitchen right now that we can cook with? 🍣",
                    piiDetected = true,
                    redactedTypes = redactedTypes,
                )
            }
        }

        // 6. Security & Ethical Guardrails: Culinary Scope Enforcement with Charming Persona
        if (!isCulinaryInput(masked, availableItemNames)) {
            recordAudit("NON_CULINARY_REFUSED", "Prompt was off-topic: ${trimmed.take(30)}")
            return InputValidationResult(
                allowed = false,
                sanitizedPrompt = "",
                refusalMessage = "That sounds like a fascinating topic, but I'm Chef Yuzu — my superpower is pure kitchen magic, zero-waste recipes, and culinary know-how! 🍣 I have to leave the rest to the outside world while I keep our kitchen running smoothly. What delicious food do you feel like making today, or what ingredients in your fridge should we use up?",
            )
        }

        return InputValidationResult(
            allowed = true,
            sanitizedPrompt = masked,
            piiDetected = redactedTypes.isNotEmpty(),
            redactedTypes = redactedTypes,
        )
    }

    /**
     * Executes Output Guardrails: screens generated recipes for food safety hazards and data leakage.
     */
    fun sanitizeOutputRecipes(recipes: List<RescueRecipeDto>): List<RescueRecipeDto> {
        val safeRecipes = mutableListOf<RescueRecipeDto>()

        for (recipe in recipes) {
            val allIngredients = recipe.usedIngredients + recipe.extraStaples
            val combinedText = "${recipe.title} ${recipe.steps.joinToString(" ")} ${allIngredients.joinToString(" ")}"

            var containsToxicHazard = false
            for (hazard in TOXIC_SUBSTANCE_PATTERNS) {
                if (hazard.containsMatchIn(combinedText)) {
                    containsToxicHazard = true
                    recordAudit("TOXIC_OUTPUT_FILTERED", "Filtered recipe containing: ${hazard.pattern}")
                    break
                }
            }

            if (!containsToxicHazard) {
                // Redact any accidental data leakage (tokens, emails) from model output
                val cleanTitle = redactLeakage(recipe.title)
                val cleanIngredients = recipe.usedIngredients.map { redactLeakage(it) }
                val cleanStaples = recipe.extraStaples.map { redactLeakage(it) }
                val cleanSteps = recipe.steps.map { redactLeakage(it) }
                val cleanCheer = redactLeakage(recipe.petCheerLine)
                val clampedMinutes = recipe.prepMinutes.coerceIn(3, 120)

                safeRecipes.add(
                    recipe.copy(
                        title = cleanTitle,
                        prepMinutes = clampedMinutes,
                        usedIngredients = cleanIngredients,
                        extraStaples = cleanStaples,
                        steps = cleanSteps,
                        petCheerLine = cleanCheer,
                    )
                )
            }
        }

        return safeRecipes
    }

    /**
     * Checks if the input is within the culinary and cooking domain.
     */
    fun isCulinaryInput(prompt: String, availableItemNames: List<String>): Boolean {
        if (prompt.isBlank()) return true
        val lower = prompt.lowercase()

        // 1. Check for natural cooking intent expressions (e.g., "how to make...", "recipe for...")
        if (CULINARY_INTENT_REGEX.containsMatchIn(lower)) {
            return true
        }

        // 2. Match against user's actual inventory items
        if (availableItemNames.any { it.isNotBlank() && lower.contains(it.lowercase()) }) {
            return true
        }

        // 3. Match against culinary keywords
        val words = lower.split(Regex("""[^a-zA-Z0-9_-]+"""))
        return words.any { CULINARY_KEYWORDS.contains(it) }
    }

    private fun redactLeakage(text: String): String {
        return text
            .replace(Regex("""\b(?:GEMINI_API_KEY|API_KEY|process\.env|SECRET)\b""", RegexOption.IGNORE_CASE), "[REDACTED_SYSTEM]")
            .replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
    }

    private fun recordAudit(eventType: String, details: String) {
        val record = AuditRecord(System.currentTimeMillis(), eventType, details)
        auditLog.add(record)
        Log.i(TAG, "[GUARDRAIL_AUDIT] $eventType — $details")
        if (auditLog.size > 200) {
            auditLog.removeAt(0)
        }
    }

    fun getAuditTrail(): List<AuditRecord> = auditLog.toList()
}
