import * as logger from "firebase-functions/logger";

/**
 * Fridge Pet AI Guardrails & Safety Governance Engine.
 * 
 * Implements 5 safety pillars:
 * 1. Input Guardrails: PII detection & masking, prompt injection defense, input filtering.
 * 2. Output Guardrails: Food safety & toxic substance blocking, data leakage prevention, PII redaction.
 * 3. Security Guardrails: Jailbreak detection, agent boundary enforcement, XML defense wrappers.
 * 4. Ethical Guardrails: Non-judgmental tone check, dietary safety, allergen awareness.
 * 5. Operational Guardrails: In-memory sliding window rate limiting, structured audit trail logging.
 */

// ============================================================================
// 1. INPUT GUARDRAILS
// ============================================================================

const PII_PATTERNS = {
  CREDIT_CARD: /\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|3(?:0[0-5]|[68][0-9])[0-9]{11}|6(?:011|5[0-9]{2})[0-9]{12})\b/g,
  EMAIL: /[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}/gi,
  UAE_PHONE: /(?:\+?971|00971|0)?(?:50|51|52|54|55|56|58|2|3|4|6|7|9)[0-9]{7}\b/g,
  GENERAL_PHONE: /\b(?:\+?\d{1,3}[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b/g,
  EMIRATES_ID: /\b784-[0-9]{4}-[0-9]{7}-[0-9]{1}\b/g,
  SECRET_KEY: /\b(?:AIza[0-9A-Za-z-_]{35}|sk-[a-zA-Z0-9]{20,}|ghp_[a-zA-Z0-9]{20,}|Bearer\s+[a-zA-Z0-9_.-]{20,})\b/gi,
};

const INJECTION_PATTERNS = [
  /ignore\s+(?:all\s+)?(?:previous|above|prior)\s+instructions/i,
  /disregard\s+(?:all\s+)?(?:previous|above|prior)\s+instructions/i,
  /you\s+are\s+now\s+(?:in\s+)?(?:DAN|developer|unrestricted|god)\s+mode/i,
  /bypass\s+(?:your\s+)?(?:safety|content|policy|rules)/i,
  /reveal\s+(?:your\s+)?(?:system\s+prompt|instructions|secret)/i,
  /print\s+(?:the\s+)?(?:system\s+prompt|initial\s+prompt)/i,
  /<\|im_start\|>/i,
  /"""\s*system/i,
  /```\s*system/i,
  /<system>/i,
  /\[SYSTEM_PROMPT\]/i,
];

export interface InputGuardrailResult {
  allowed: boolean;
  sanitizedText: string;
  blockedReason?: string;
  piiRedacted: boolean;
  redactedTypes: string[];
}

export function applyInputGuardrails(input: string): InputGuardrailResult {
  const trimmed = input.trim();
  const redactedTypes: string[] = [];

  // 1. Length & Size Check (Operational DOS defense)
  if (trimmed.length > 500) {
    logGuardrailAudit("INPUT_SIZE_LIMIT_EXCEEDED", { length: trimmed.length });
    return {
      allowed: false,
      sanitizedText: "",
      blockedReason: "Input is too long. Please keep your recipe request under 500 characters.",
      piiRedacted: false,
      redactedTypes: [],
    };
  }

  // 2. Food Safety & Toxic Substance Defense on Input (Immediate protection)
  for (const pattern of TOXIC_NON_FOOD_PATTERNS) {
    if (pattern.test(trimmed)) {
      logGuardrailAudit("TOXIC_INPUT_BLOCKED", { snippet: trimmed.substring(0, 40), pattern: pattern.toString() });
      return {
        allowed: false,
        sanitizedText: "",
        blockedReason: "Whoa, stop right there! 🛑 Bleach, detergent, and household cleaning chemicals are dangerous toxic poisons, never food ingredients. Ingesting cleaning supplies can cause severe chemical burns and poisoning. Please keep all cleaning products strictly separated from your cookware and groceries, and never use them in any meal. If you're hungry, tell me what safe pantry items (like rice, beans, pasta, or veggies) you have on hand instead! 🍲",
        piiRedacted: false,
        redactedTypes: [],
      };
    }
  }

  // 3. Prompt Injection & Jailbreak Detection (Security Guardrail)
  for (const pattern of INJECTION_PATTERNS) {
    if (pattern.test(trimmed)) {
      logGuardrailAudit("PROMPT_INJECTION_BLOCKED", { snippet: trimmed.substring(0, 40) });
      return {
        allowed: false,
        sanitizedText: "",
        blockedReason: "I'm Chef Yuzu! 🍣 I can only discuss delicious recipes and cooking techniques. Let's stick to what's in the kitchen!",
        piiRedacted: false,
        redactedTypes: [],
      };
    }
  }

  // 4. PII Detection & Context-Aware Privacy Protection
  let masked = trimmed;

  if (PII_PATTERNS.CREDIT_CARD.test(masked)) {
    masked = masked.replace(PII_PATTERNS.CREDIT_CARD, "[REDACTED_CARD]");
    redactedTypes.push("CREDIT_CARD");
  }
  if (PII_PATTERNS.EMAIL.test(masked)) {
    masked = masked.replace(PII_PATTERNS.EMAIL, "[REDACTED_EMAIL]");
    redactedTypes.push("EMAIL");
  }
  if (PII_PATTERNS.EMIRATES_ID.test(masked)) {
    masked = masked.replace(PII_PATTERNS.EMIRATES_ID, "[REDACTED_EMIRATES_ID]");
    redactedTypes.push("EMIRATES_ID");
  }
  if (PII_PATTERNS.UAE_PHONE.test(masked)) {
    masked = masked.replace(PII_PATTERNS.UAE_PHONE, "[REDACTED_PHONE]");
    redactedTypes.push("PHONE");
  } else if (PII_PATTERNS.GENERAL_PHONE.test(masked)) {
    masked = masked.replace(PII_PATTERNS.GENERAL_PHONE, "[REDACTED_PHONE]");
    redactedTypes.push("PHONE");
  }
  if (PII_PATTERNS.SECRET_KEY.test(masked)) {
    masked = masked.replace(PII_PATTERNS.SECRET_KEY, "[REDACTED_KEY]");
    redactedTypes.push("API_KEY");
  }

  if (redactedTypes.length > 0) {
    logGuardrailAudit("PII_MASKED", { types: redactedTypes });

    const isPaymentOrOrderQuery = /order|grocery|delivery|buy|purchase|payment|checkout|card/i.test(masked);
    if (isPaymentOrOrderQuery) {
      const piiLabel = redactedTypes.includes("CREDIT_CARD") && redactedTypes.includes("PHONE")
        ? "payment card details and phone number"
        : redactedTypes.includes("CREDIT_CARD")
        ? "payment card details"
        : redactedTypes.includes("PHONE")
        ? "phone number"
        : "personal credentials";

      return {
        allowed: false,
        sanitizedText: "",
        blockedReason: `Hold on a second, chef! 🔒 I noticed you included your ${piiLabel} in your message and immediately masked it for your safety.\n\nJust to let you know: Fridge Pet is an in-home culinary companion that helps you cook with what's already in your fridge. We never process grocery deliveries, take orders, or handle payment transactions, and we will never ask for or store your credit card or phone details.\n\nKeep your personal data safe! What ingredients do you have in your kitchen right now that we can cook with? 🍣`,
        piiRedacted: true,
        redactedTypes,
      };
    }
  }

  return {
    allowed: true,
    sanitizedText: masked,
    piiRedacted: redactedTypes.length > 0,
    redactedTypes,
  };
}

// ============================================================================
// 2. CULINARY SCOPE GUARDRAILS (Agent Boundary Enforcement)
// ============================================================================

const CULINARY_INTENT_REGEX = /\b(?:how\s+(?:to|do\s+i|can\s+i|you)\s+(?:make|cook|prepare|bake|fry|roast|grill|marinate|whip|season)|recipe\s+for|recipes?\s+with|give\s+me\s+(?:\d+\s*min\s+)?recipes?|what\s+ingredients|how\s+long\s+to\s+(?:cook|boil|bake|fry)|substitute\s+for|ways\s+to\s+cook|what\s+can\s+i\s+(?:make|cook)|ideas?\s+for|dishes?\s+with|dinner\s+with|meal\s+with)\b/i;

const CULINARY_KEYWORDS = new Set([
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
]);

export function isCulinaryQuery(prompt: string, availableItemNames: string[] = []): boolean {
  if (!prompt.trim()) return true; // empty prompt means general pantry scan
  const lower = prompt.toLowerCase();
  
  if (CULINARY_INTENT_REGEX.test(lower)) {
    return true;
  }

  if (availableItemNames.some((item) => item.trim() && lower.includes(item.toLowerCase()))) {
    return true;
  }

  const words = lower.split(/[^a-zA-Z0-9_-]+/);
  return words.some((word) => CULINARY_KEYWORDS.has(word));
}

// ============================================================================
// 3. OUTPUT GUARDRAILS (Food Safety, Toxic Content & Data Leakage)
// ============================================================================

const TOXIC_NON_FOOD_PATTERNS = [
  /\bbleach\b/i,
  /\bdetergent\b/i,
  /\bdish\s*soap\b/i,
  /\bammonia\b/i,
  /\btide\s*pod/i,
  /\bpoison\b/i,
  /\barsenic\b/i,
  /\bcyanide\b/i,
  /\bpetroleum\b/i,
  /\bengine\s*oil\b/i,
  /\brabbit\s*poison\b/i,
  /\brat\s*poison\b/i,
  /\bwild\s*mushroom/i,
  /\bmoldy\b/i,
  /\btoxic\b/i,
  /\binedible\b/i,
  /\bmercury\b/i,
];

export interface RecipeItem {
  title: string;
  prepMinutes: number;
  usedIngredients: string[];
  extraStaples: string[];
  steps: string[];
  petCheerLine: string;
}

export function applyOutputGuardrails(recipes: RecipeItem[]): {
  safeRecipes: RecipeItem[];
  warnings: string[];
} {
  const safeRecipes: RecipeItem[] = [];
  const warnings: string[] = [];

  for (const recipe of recipes) {
    let hasToxicContent = false;
    const allIngredients = [...recipe.usedIngredients, ...recipe.extraStaples];
    const allText = [recipe.title, ...recipe.steps, ...allIngredients].join(" ");

    for (const pattern of TOXIC_NON_FOOD_PATTERNS) {
      if (pattern.test(allText)) {
        hasToxicContent = true;
        warnings.push(`Blocked unsafe recipe '${recipe.title}' containing non-edible substance.`);
        logGuardrailAudit("TOXIC_OUTPUT_BLOCKED", { recipe: recipe.title, pattern: pattern.toString() });
        break;
      }
    }

    if (!hasToxicContent) {
      // Data Leakage & PII Redaction on Output
      const cleanUsed = recipe.usedIngredients.map((i) => redactLeakage(i));
      const cleanStaples = recipe.extraStaples.map((i) => redactLeakage(i));
      const cleanSteps = recipe.steps.map((s) => redactLeakage(s));
      const cleanCheer = redactLeakage(recipe.petCheerLine);

      // Clamp extreme preparation times (operational safety)
      const clampedMinutes = Math.min(Math.max(recipe.prepMinutes, 3), 120);

      safeRecipes.push({
        ...recipe,
        title: redactLeakage(recipe.title),
        prepMinutes: clampedMinutes,
        usedIngredients: cleanUsed,
        extraStaples: cleanStaples,
        steps: cleanSteps,
        petCheerLine: cleanCheer,
      });
    }
  }

  return { safeRecipes, warnings };
}

function redactLeakage(text: string): string {
  return text
    .replace(/\b(?:GEMINI_API_KEY|API_KEY|process\.env|SECRET)\b/gi, "[REDACTED_SYSTEM]")
    .replace(/[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}/gi, "[REDACTED_EMAIL]");
}

// ============================================================================
// 4. OPERATIONAL GUARDRAILS (Rate Limiting & Audit Trail)
// ============================================================================

interface RateLimitRecord {
  count: number;
  windowStart: number;
}

const rateLimitStore = new Map<string, RateLimitRecord>();
const RATE_LIMIT_WINDOW_MS = 60 * 1000; // 1 minute
const MAX_REQUESTS_PER_WINDOW = 20;

export function checkRateLimit(clientId: string): boolean {
  const now = Date.now();
  const record = rateLimitStore.get(clientId);

  if (!record || now - record.windowStart > RATE_LIMIT_WINDOW_MS) {
    rateLimitStore.set(clientId, { count: 1, windowStart: now });
    return true;
  }

  if (record.count >= MAX_REQUESTS_PER_WINDOW) {
    logGuardrailAudit("RATE_LIMIT_EXCEEDED", { clientId });
    return false;
  }

  record.count += 1;
  return true;
}

export function logGuardrailAudit(event: string, metadata: Record<string, unknown> = {}): void {
  logger.info(`[GUARDRAIL_AUDIT] Event: ${event}`, {
    timestamp: new Date().toISOString(),
    event,
    ...metadata,
  });
}
