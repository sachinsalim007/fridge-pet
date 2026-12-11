package com.fridgepet.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgepet.app.R
import com.fridgepet.app.data.local.FoodItemEntity
import com.fridgepet.app.data.remote.RescueRecipeDto
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.ui.components.FoodSafetyBanner
import com.fridgepet.app.ui.theme.DarkSageOnContainer
import com.fridgepet.app.ui.theme.MintContainer
import com.fridgepet.app.ui.theme.SagePrimary
import com.fridgepet.app.ui.viewmodel.ChefChatMessage
import com.fridgepet.app.ui.viewmodel.FridgeUiState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Chef Yuzu AI Chatbot & Rescue Recipe Screen.
 * Unified page with Chef Yuzu persona, read-only intro text, returning user urgent leftovers,
 * 4 instant recipe starters with unique real culinary data, culinary chatbot guardrail,
 * and a persistent bottom chat input field.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RescueRecipeScreen(
    state: FridgeUiState,
    onLoadRecipes: () -> Unit,
    onGenerateCustomAiRecipe: (prompt: String, items: List<FoodItemEntity>) -> Unit = { _, _ -> },
    onSendChefMessage: (prompt: String, items: List<FoodItemEntity>) -> Unit = { _, _ -> },
    onSaveGeminiApiKey: (String) -> Unit = {},
    onClearGeminiApiKey: () -> Unit = {},
    onCookedRecipe: (RescueRecipeDto) -> Unit,
    onNavigateToScan: () -> Unit = {},
) {
    var aiPromptText by remember { mutableStateOf("") }
    var recipeBatchIndex by rememberSaveable { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val avatarScale = remember { Animatable(1f) }
    val listState = rememberLazyListState()

    // Returning user logic: items expiring within 2 days (or due today)
    val expiringItems = remember(state.activeItems, state.needsAttentionItems) {
        state.activeItems.filter {
            PetMoodEngine.daysUntilExpiry(it.expiryEpochDay) in 0..2
        }
    }
    val isReturningUserWithExpiringItems = state.petProfile.onboarded && expiringItems.isNotEmpty()

    // Auto-scroll to the latest message or loading indicator
    LaunchedEffect(state.chatMessages.size, state.isLoadingRecipes) {
        if (state.chatMessages.isNotEmpty() || state.isLoadingRecipes) {
            kotlinx.coroutines.delay(120)
            val count = listState.layoutInfo.totalItemsCount
            if (count > 0) {
                listState.animateScrollToItem(count - 1)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned Top Bar: Clean title "Recipes"
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recipes",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 2. Yuzu Hero Avatar Stage (Confetti, No "On Call" chip)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier.size(136.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Floating Scallion & Sesame Confetti
                        YuzuChefConfettiOverlay(modifier = Modifier.fillMaxSize())

                        // Circular Avatar with Clay Yuzu Sushi Chef
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(
                                3.dp,
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFFFFB09C),
                                        Color(0xFFFED7AA),
                                        Color(0xFF86EFAC),
                                        Color(0xFFFFB09C),
                                    )
                                ),
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(112.dp)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    coroutineScope.launch {
                                        avatarScale.animateTo(1.15f, spring(stiffness = Spring.StiffnessHigh))
                                        avatarScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    }
                                },
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.avatar_yuzu_chef),
                                contentDescription = "Chef Yuzu sushi buddy",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = avatarScale.value
                                        scaleY = avatarScale.value
                                    },
                            )
                        }
                    }

                    // Headline
                    Text(
                        text = if (isReturningUserWithExpiringItems) "Welcome Back, Chef! 🍣" else "Hey, I'm Yuzu! 🍣",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    // Subtitle: increased font size, removed "on call"
                    Text(
                        text = "Your personal AI culinary buddy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // 3. Read-Only Intro Text (No title, no background, no border + extra margin after)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "I can whip up quick 15-minute meals, create gourmet dishes from random fridge scraps, or tailor any dinner to your diet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 4. Returning User Urgent Leftovers & 1-Tap Quick Recipes (Expiring in <= 2 Days)
            if (isReturningUserWithExpiringItems) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Eco,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                    )
                                    Text(
                                        text = "⏰ Expiring in ≤ 2 Days (${expiringItems.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E),
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFFEF3C7),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    modifier = Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        recipeBatchIndex += 1
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Shuffle recipe ideas",
                                            tint = Color(0xFF92400E),
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Shuffle (${(recipeBatchIndex % 4) + 1}/4)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Yuzu selected these ingredients so you don't lose a single dirham. Tap any quick recipe below to launch:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF78350F),
                            )

                            // Leftover Ingredients Chips with countdown days
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                expiringItems.forEach { item ->
                                    val days = PetMoodEngine.daysUntilExpiry(item.expiryEpochDay)
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, if (days <= 0) Color(0xFFFCA5A5) else Color(0xFFFDE68A)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (days <= 0) "• due today" else "• in ${days}d",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (days <= 0) Color(0xFFDC2626) else Color(0xFFB45309),
                                            )
                                        }
                                    }
                                }
                            }

                            // Dynamic Recipe Batches (Cycles through 4 diverse culinary styles)
                            val itemNames = expiringItems.take(2).joinToString(" & ") { it.name }
                            val recipeBatches = remember(itemNames) {
                                listOf(
                                    // Batch 0: Sizzling & Quick Comfort
                                    listOf(
                                        QuickRescueRecipeOption(
                                            emoji = "🍳",
                                            title = "10-Min Sizzling Skillet",
                                            description = "Toss $itemNames with garlic, soy & olive oil for a sizzling 1-pan meal",
                                            prepTime = "10m",
                                            prompt = "10-minute quick skillet stir-fry with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🍲",
                                            title = "15-Min Cozy Rescue Stew",
                                            description = "Aromatic broth simmer using $itemNames with zero hassle",
                                            prepTime = "15m",
                                            prompt = "15-minute cozy rescue stew with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🥪",
                                            title = "8-Min Crispy Melt / Wrap",
                                            description = "Warm $itemNames inside toasted tortilla or bread with melted cheese",
                                            prepTime = "8m",
                                            prompt = "8-minute crispy melt or toasted wrap with $itemNames",
                                        ),
                                    ),
                                    // Batch 1: Asian Wok & Street Food
                                    listOf(
                                        QuickRescueRecipeOption(
                                            emoji = "🥢",
                                            title = "12-Min Ginger-Soy Wok Toss",
                                            description = "High-heat flash fry with $itemNames, scallions, sesame & dark soy",
                                            prepTime = "12m",
                                            prompt = "12-minute ginger soy wok stir fry with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🍚",
                                            title = "15-Min Golden Garlic Fried Rice",
                                            description = "Caramelized aromatics with $itemNames folded into fluffy rice",
                                            prepTime = "15m",
                                            prompt = "15-minute golden garlic fried rice with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🌮",
                                            title = "10-Min Smoky Street Tacos",
                                            description = "Spiced sear with $itemNames, lime juice, cilantro & warm tortillas",
                                            prepTime = "10m",
                                            prompt = "10-minute smoky street tacos and fajitas with $itemNames",
                                        ),
                                    ),
                                    // Batch 2: Mediterranean Bistro
                                    listOf(
                                        QuickRescueRecipeOption(
                                            emoji = "🍋",
                                            title = "14-Min Lemon-Herb Pan Roast",
                                            description = "Zesty lemon, dried oregano & olive oil sizzle with $itemNames",
                                            prepTime = "14m",
                                            prompt = "14-minute zesty lemon herb pan roast with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🍝",
                                            title = "15-Min Creamy Garlic Parmesan Toss",
                                            description = "Silky pan glaze coating tender $itemNames with cracked black pepper",
                                            prepTime = "15m",
                                            prompt = "15-minute creamy garlic parmesan skillet with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🥗",
                                            title = "10-Min Rustic Warm Harvest Bowl",
                                            description = "Warm sautéed $itemNames over fresh grains, herbs & balsamic drizzle",
                                            prepTime = "10m",
                                            prompt = "10-minute rustic warm harvest bowl with $itemNames",
                                        ),
                                    ),
                                    // Batch 3: Hearty & Spiced Simmers
                                    listOf(
                                        QuickRescueRecipeOption(
                                            emoji = "🥥",
                                            title = "16-Min Aromatic Coconut Curry",
                                            description = "Rich turmeric, coconut milk & ginger simmer bathing $itemNames",
                                            prepTime = "16m",
                                            prompt = "16-minute aromatic coconut curry broth with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🍅",
                                            title = "15-Min Spiced Shakshuka Poach",
                                            description = "Bubbling cumin-spiced tomato reduction with $itemNames & warm crust",
                                            prepTime = "15m",
                                            prompt = "15-minute spiced shakshuka tomato skillet with $itemNames",
                                        ),
                                        QuickRescueRecipeOption(
                                            emoji = "🌯",
                                            title = "9-Min Warm Shawarma-Spiced Roll",
                                            description = "Toasted flatbread rolled with cumin, garlic sauce & $itemNames",
                                            prepTime = "9m",
                                            prompt = "9-minute warm shawarma spiced wrap with $itemNames",
                                        ),
                                    ),
                                )
                            }

                            val currentBatch = recipeBatches[recipeBatchIndex % recipeBatches.size]

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                currentBatch.forEach { option ->
                                    OneTapRescueCard(
                                        emoji = option.emoji,
                                        title = option.title,
                                        description = option.description,
                                        prepTime = option.prepTime,
                                        enabled = !state.isLoadingRecipes,
                                        onClick = {
                                            onSendChefMessage(option.prompt, expiringItems)
                                        },
                                    )
                                }

                                // Interactive Load More / Refresh button
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        recipeBatchIndex += 1
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF92400E),
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Load More Recipe Ideas (Set ${((recipeBatchIndex + 1) % recipeBatches.size) + 1} of 4) ➔",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                if (expiringItems.size >= 5) {
                                    Button(
                                        onClick = {
                                            val prompt = "Feast mode all-in-one meal using ${expiringItems.joinToString { it.name }}"
                                            onSendChefMessage(prompt, expiringItems)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cook Feast with 5+ Ingredients")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Instant Recipe Starters Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Instant Recipe Starters",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Tap to launch",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 6. 4 Instant Starter Cards (Loads unique, real data with zero repetition)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecipeStarterCard(
                        icon = Icons.Rounded.Bolt,
                        iconTint = Color(0xFFC2410C),
                        badgeBg = Color(0xFFFFEDE6),
                        title = "15-Minute Dinners",
                        subtitle = "Fast, aromatic & minimal kitchen fuss",
                        enabled = !state.isLoadingRecipes,
                        onClick = {
                            onSendChefMessage("15-minute quick aromatic dinner with minimal fuss", emptyList())
                        },
                    )

                    RecipeStarterCard(
                        icon = Icons.Rounded.Eco,
                        iconTint = Color(0xFF059669),
                        badgeBg = Color(0xFFECFDF5),
                        title = "Leftover Sorcery",
                        subtitle = "Tell me 2–3 ingredients you have on hand",
                        enabled = !state.isLoadingRecipes,
                        onClick = {
                            onSendChefMessage("Creative leftover sorcery with ingredients on hand", emptyList())
                        },
                    )

                    RecipeStarterCard(
                        icon = Icons.Rounded.FitnessCenter,
                        iconTint = Color(0xFF7C3AED),
                        badgeBg = Color(0xFFF5F3FF),
                        title = "High Protein, Low-Carb",
                        subtitle = "Satiating macros ready in under 20 mins",
                        enabled = !state.isLoadingRecipes,
                        onClick = {
                            onSendChefMessage("High protein low carb healthy dinner in under 20 minutes", emptyList())
                        },
                    )

                    RecipeStarterCard(
                        icon = Icons.Rounded.Restaurant,
                        iconTint = Color(0xFFB45309),
                        badgeBg = Color(0xFFFEF3C7),
                        title = "Cozy One-Pot Warmth",
                        subtitle = "Deep flavor with a single pan to wash",
                        enabled = !state.isLoadingRecipes,
                        onClick = {
                            onSendChefMessage("Cozy one-pot dinner with deep flavor and single pan wash", emptyList())
                        },
                    )
                }
            }

            // 7. Chef Yuzu Live Conversational Chat Stream
            items(state.chatMessages, key = { it.id }) { msg ->
                if (msg.isUser) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.avatar_yuzu_chef),
                                contentDescription = "Chef Yuzu",
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                                color = Color(0xFFFFEDE6),
                                border = BorderStroke(1.dp, Color(0xFFFDBA74)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Chef Yuzu",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFC2410C),
                                        )
                                        if (state.isGeminiLiveConnected) {
                                            Text(
                                                text = "• Live AI ✨",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SagePrimary,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF431407),
                                        lineHeight = 20.sp,
                                    )
                                }
                            }
                            if (msg.attachedRecipes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                msg.attachedRecipes.forEach { recipe ->
                                    RescueRecipeCard(
                                        recipe = recipe,
                                        onCooked = { onCookedRecipe(recipe) },
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 8. Thinking & Typing Indicator
            if (state.isLoadingRecipes) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 46.dp, top = 4.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFFC2410C))
                        Text(
                            text = if (state.isGeminiLiveConnected) "Chef Yuzu is reasoning with live AI... 🥢" else "Chef Yuzu is cooking up an answer... 🥢",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9A3412),
                            fontStyle = FontStyle.Italic,
                        )
                    }
                }
            }

            item {
                FoodSafetyBanner()
            }
        }

        // =========================================================================
        // PERSISTENT BOTTOM CHAT INPUT BAR (Always present at the base of the screen)
        // =========================================================================
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onNavigateToScan,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Scan ingredients",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    OutlinedTextField(
                        value = aiPromptText,
                        onValueChange = { aiPromptText = it },
                        placeholder = {
                            Text(
                                if (expiringItems.isNotEmpty()) {
                                    "Ask Yuzu (e.g. use ${expiringItems.first().name})..."
                                } else {
                                    "Ask Yuzu (e.g. tofu, lime, chili)..."
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )

                    Button(
                        onClick = {
                            if (aiPromptText.isNotBlank()) {
                                onSendChefMessage(aiPromptText.trim(), expiringItems)
                                aiPromptText = ""
                            }
                        },
                        enabled = aiPromptText.isNotBlank() && !state.isLoadingRecipes,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send to Yuzu AI",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = if (expiringItems.isNotEmpty()) {
                        "💡 Try: \"How can I combine ${expiringItems.first().name} with pantry staples?\""
                    } else {
                        "💡 Try saying: \"I only have canned tuna & rice\""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/**
 * 1-Tap Quick Rescue Recipe Card for returning users with ingredients expiring in <= 2 days.
 */
@Composable
private fun OneTapRescueCard(
    emoji: String,
    title: String,
    description: String,
    prepTime: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFEF3C7),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = emoji, style = MaterialTheme.typography.titleMedium)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B),
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B),
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFECFDF5),
                border = BorderStroke(1.dp, Color(0xFF6EE7B7)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = prepTime,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF047857),
                    )
                }
            }
        }
    }
}

/**
 * Reusable Instant Recipe Starter Card with leading badge, title, subtitle, and trailing arrow.
 */
@Composable
private fun RecipeStarterCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = badgeBg,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Launch",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Floating Scallion, Sesame Seed & Chili Confetti overlay for Chef Yuzu.
 */
@Composable
private fun YuzuChefConfettiOverlay(
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "confetti")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Scallion Flakes (Green rounded little rectangles)
        val scallions = listOf(
            Pair(0.18f, 0.22f),
            Pair(0.85f, 0.32f),
            Pair(0.12f, 0.70f),
            Pair(0.88f, 0.76f),
        )
        scallions.forEachIndexed { idx, (rx, ry) ->
            val local = phase + idx * 1.5f
            val dy = sin(local) * 6f
            val dx = cos(local) * 4f
            drawRoundRect(
                color = Color(0xFF4ADE80),
                topLeft = Offset(w * rx + dx, h * ry + dy),
                size = Size(8f, 6f),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }

        // 2. Sesame Seeds (Golden cream teardrops/dots)
        val sesames = listOf(
            Pair(0.25f, 0.15f),
            Pair(0.78f, 0.18f),
            Pair(0.80f, 0.52f),
            Pair(0.20f, 0.84f),
        )
        sesames.forEachIndexed { idx, (rx, ry) ->
            val local = phase + idx * 1.2f
            val dy = cos(local) * 5f
            drawCircle(
                color = Color(0xFFFDE68A),
                radius = 2.5f,
                center = Offset(w * rx, h * ry + dy),
            )
        }

        // 3. Chili Flakes (Red confetti specks)
        val chilis = listOf(
            Pair(0.14f, 0.40f),
            Pair(0.86f, 0.62f),
        )
        chilis.forEachIndexed { idx, (rx, ry) ->
            val local = phase + idx * 2.0f
            val dy = sin(local) * 5f
            drawCircle(
                color = Color(0xFFEF4444),
                radius = 2.8f,
                center = Offset(w * rx, h * ry + dy),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RescueRecipeCard(
    recipe: RescueRecipeDto,
    onCooked: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = "${recipe.prepMinutes}m",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            if (recipe.petCheerLine.contains("⚡")) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MintContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, SagePrimary.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "⚡ Instant from Cook Book • Offline Ready",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkSageOnContainer,
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                recipe.usedIngredients.forEach { ing ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = ing,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (recipe.extraStaples.isNotEmpty()) {
                Text(
                    text = "Pantry staples: ${recipe.extraStaples.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recipe.steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = recipe.petCheerLine,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Button(
                onClick = onCooked,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Cooked This! Mark Ingredients Used")
            }
        }
    }
}

private data class QuickRescueRecipeOption(
    val emoji: String,
    val title: String,
    val description: String,
    val prepTime: String,
    val prompt: String,
)
