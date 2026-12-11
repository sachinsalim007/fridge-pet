package com.fridgepet.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgepet.app.domain.EvolutionStage
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.domain.PetState
import com.fridgepet.app.ui.components.FridgePetAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class ShellFragment(
    val id: Long,
    val x: Float,
    val y: Float,
    val size: Float,
    val angle: Float,
    val color: Color,
)

/**
 * Two-step onboarding flow matching the user flow architecture:
 * 1. Meet Mochi: Wobble, crack & hatch the egg on a crisp refrigerator shelf.
 * 2. Make It Yours: Custom pet name, species carousel, reminder hour, demo groceries.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialSpecies: PetSpecies = PetSpecies.MOCHI,
    onFinishOnboarding: (
        species: PetSpecies,
        customName: String,
        notificationHour: Int,
        notificationMinute: Int,
        seedDemoGroceries: Boolean,
        ownerFirstName: String,
        ownerLastName: String,
    ) -> Unit,
) {
    var currentStep by rememberSaveable { mutableIntStateOf(1) } // Step 1: Hatch, Step 2: Customize
    var selectedSpecies by remember(initialSpecies) { mutableStateOf(initialSpecies) }
    var petName by rememberSaveable(initialSpecies) { mutableStateOf(initialSpecies.displayName) }
    var ownerFirstName by rememberSaveable { mutableStateOf("") }
    var ownerLastName by rememberSaveable { mutableStateOf("") }
    var notificationHour by rememberSaveable { mutableIntStateOf(9) } // 9:00 AM default
    var notificationMinute by rememberSaveable { mutableIntStateOf(0) }
    var seedDemoGroceries by rememberSaveable { mutableStateOf(true) }
    var isHatched by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        com.fridgepet.app.analytics.AnalyticsManager.logOnboardingStarted()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
        ) {
            // Top Stepper Bar (Step 1 of 2 vs Step 2 of 2)
            StepperHeader(
                currentStep = currentStep,
                totalSteps = 2,
                onBack = if (currentStep == 2) { { currentStep = 1 } } else null,
            )

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }
                },
                label = "onboarding_step_transition",
                modifier = Modifier.weight(1f),
            ) { step ->
                when (step) {
                    1 -> StepMeetPet(
                        selectedSpecies = selectedSpecies,
                        isHatched = isHatched,
                        onHatch = { isHatched = true },
                        onNext = { currentStep = 2 },
                    )
                    else -> StepMakeItYours(
                        selectedSpecies = selectedSpecies,
                        petName = petName,
                        ownerFirstName = ownerFirstName,
                        ownerLastName = ownerLastName,
                        notificationHour = notificationHour,
                        notificationMinute = notificationMinute,
                        seedDemoGroceries = seedDemoGroceries,
                        onSpeciesSelected = { species ->
                            selectedSpecies = species
                            if (petName.isBlank() || PetSpecies.entries.any { it.displayName == petName }) {
                                petName = species.displayName
                            }
                        },
                        onNameChange = { petName = it },
                        onOwnerFirstNameChange = { ownerFirstName = it },
                        onOwnerLastNameChange = { ownerLastName = it },
                        onTimeChange = { h, m ->
                            notificationHour = h
                            notificationMinute = m
                        },
                        onDemoToggle = { seedDemoGroceries = it },
                        onFinish = {
                            onFinishOnboarding(
                                selectedSpecies,
                                petName.ifBlank { selectedSpecies.displayName },
                                notificationHour,
                                notificationMinute,
                                seedDemoGroceries,
                                ownerFirstName.trim(),
                                ownerLastName.trim(),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperHeader(
    currentStep: Int,
    totalSteps: Int,
    onBack: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to previous step",
                )
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Eco,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = if (currentStep == 1) "Meet Your Pet" else "Make It Yours",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(modifier = Modifier.weight(1f))

        // Progress indicators
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(totalSteps) { idx ->
                val active = idx + 1 <= currentStep
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
    }
}

/**
 * Rhythmic pendulum: 3 clusters of wobble, each stronger, with a pause after each.
 * Returns angle in radians.
 */
private fun calculateWobble(t: Float): Float {
    val clusters = 3
    val c = (t * clusters).toInt().coerceIn(0, clusters - 1)
    val local = t * clusters - c
    if (local > 0.7f) return 0f // the pause between clusters
    val active = local / 0.7f
    val amp = 0.10f + 0.08f * c // radians (cluster 0: 0.10 rad, cluster 1: 0.18 rad, cluster 2: 0.26 rad)
    return sin(active * PI.toFloat() * 4f) * (1f - active) * amp
}

/**
 * Step 1: Meet Mochi (Hatch the Egg)
 * 4200ms cinematic hatch sequence matching the reference choreography:
 * - 3 clusters of rhythmic pendulum wobble (each stronger) with pauses
 * - Glowing crack fissures building up
 * - High-energy burst flash at t=0.58
 * - Ethereal white silhouette springing in and filling with vibrant color
 */
@Composable
private fun StepMeetPet(
    selectedSpecies: PetSpecies,
    isHatched: Boolean,
    onHatch: () -> Unit,
    onNext: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val hatchAnim = remember { Animatable(if (isHatched) 1f else 0f) }
    var isHatching by remember { mutableStateOf(false) }
    val fragments = remember { mutableStateListOf<ShellFragment>() }

    val progress = hatchAnim.value

    // 1. Wobble angle during t < 0.55
    val wobbleT = (progress / 0.55f).coerceIn(0f, 1f)
    val wobbleAngleDegrees = if (progress < 0.58f) {
        calculateWobble(wobbleT) * (180f / PI.toFloat())
    } else 0f

    // 2. Glow buildup (0.12..0.58)
    val glowT = ((progress - 0.12f) / (0.58f - 0.12f)).coerceIn(0f, 1f)

    // 3. Flash overlay (peaks sharply at burst t = 0.58 and decays)
    val flashT = when {
        progress < 0.56f -> 0f
        progress < 0.585f -> ((progress - 0.56f) / 0.025f).coerceIn(0f, 1f)
        progress < 0.72f -> (1f - (progress - 0.585f) / (0.72f - 0.585f)).coerceIn(0f, 1f)
        else -> 0f
    }

    // 4. Creature reveal scale (springing in from 0.58 onwards)
    val revealT = when {
        isHatched && !isHatching -> 1f
        progress < 0.58f -> 0f
        else -> {
            val r = ((progress - 0.58f) / (0.86f - 0.58f)).coerceIn(0f, 1f)
            if (r >= 1f) 1f
            else {
                (0.25f + 0.75f * sin(r * PI.toFloat() / 2f) + 0.15f * sin(r * PI.toFloat() * 2f) * (1f - r)).coerceIn(0f, 1.2f)
            }
        }
    }

    // 5. Color reveal: white silhouette that fills with full color
    val colorT = if (isHatched && !isHatching) 1f else ((progress - 0.62f) / (0.92f - 0.62f)).coerceIn(0f, 1f)

    // 6. Card backdrop gradient: smooth fill into the card upon hatching
    val cardGradientAlpha = when {
        isHatched && !isHatching -> 1f
        progress >= 0.58f -> ((progress - 0.58f) / (0.80f - 0.58f)).coerceIn(0f, 1f)
        else -> 0f
    }
    val cardTopColor = lerp(
        start = MaterialTheme.colorScheme.surface,
        stop = Color(0xFFD8F3E5),
        fraction = cardGradientAlpha,
    )
    val cardBottomColor = lerp(
        start = MaterialTheme.colorScheme.surface,
        stop = Color(0xFFFEF3C7),
        fraction = cardGradientAlpha,
    )
    val cardBorderColor = lerp(
        start = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        stop = Color(0xFFBBE5D0).copy(alpha = 0.7f),
        fraction = cardGradientAlpha,
    )

    // Crack stage for visual progression
    val crackStage = when {
        progress < 0.22f -> 0
        progress < 0.44f -> 1
        else -> 2
    }

    // Heavy haptic impact & burst particles at burst point
    LaunchedEffect(progress >= 0.58f) {
        if (progress >= 0.58f && fragments.isEmpty() && isHatching) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            repeat(16) {
                fragments.add(
                    ShellFragment(
                        id = System.nanoTime() + Random.nextLong(1000),
                        x = Random.nextFloat() * 220f - 110f,
                        y = Random.nextFloat() * 160f - 80f,
                        size = Random.nextFloat() * 12f + 6f,
                        angle = Random.nextFloat() * 360f,
                        color = selectedSpecies.primaryColor.copy(alpha = Random.nextFloat() * 0.4f + 0.6f),
                    )
                )
            }
        }
    }

    fun startHatch() {
        if (isHatching) return
        isHatching = true
        fragments.clear()
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        coroutineScope.launch {
            hatchAnim.snapTo(0f)
            hatchAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 4200, easing = LinearEasing),
            )
            isHatching = false
            onHatch()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (isHatched) "Say Hello to ${selectedSpecies.displayName}!" else "Meet Your Fridge Pet",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (isHatched) {
                    "Your pantry buddy has hatched! Tap or rub their tummy to hear them cheer."
                } else {
                    "A tiny companion who lives in your fridge and helps you save food and dirhams."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        // Hero Stage Card (Glass shelf + Egg / Creature)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, cardBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(cardTopColor, cardBottomColor)
                    )
                ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Synchronized Speech Bubble
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (cardGradientAlpha > 0.1f) Color.White.copy(alpha = 0.90f) else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = when {
                            isHatched -> "Woohoo! I'm ready to watch your fridge! 🌱"
                            !isHatching -> "Tap the egg to wake me up! 🥚"
                            progress < 0.22f -> "Shh... something's stirring inside! 👂"
                            progress < 0.44f -> "Crack! The shell is breaking! ✨"
                            progress < 0.58f -> "It's bursting open!! 🌟"
                            else -> "Woohoo! I'm ${selectedSpecies.displayName}! 🌱"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                // Interactive Egg or Hatched Avatar Stage Box
                Box(
                    modifier = Modifier.size(240.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Grounding: Refrigerator glass shelf
                    RefrigeratorShelfCanvas(modifier = Modifier.fillMaxSize())

                    // 1. Egg: visible until the burst (progress < 0.58)
                    if (progress < 0.58f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .semantics {
                                    contentDescription = "Egg containing ${selectedSpecies.displayName}. Double tap to hatch."
                                    role = Role.Button
                                }
                                .graphicsLayer {
                                    rotationZ = wobbleAngleDegrees
                                    transformOrigin = TransformOrigin(0.5f, 0.86f)
                                }
                                .pointerInput(isHatching) {
                                    if (!isHatching) {
                                        detectTapGestures(onTap = { startHatch() })
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            WobblingEggCanvas(
                                species = selectedSpecies,
                                crackStage = crackStage,
                                glow = glowT,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // 2. Creature: white silhouette that fills with color, springing in (progress >= 0.58)
                    if (progress >= 0.58f) {
                        val creatureScale = if (isHatched && !isHatching) 1f else revealT
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = creatureScale
                                    scaleY = creatureScale
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                                .drawWithContent {
                                    drawContent()
                                    val whiteAlpha = (1f - colorT).coerceIn(0f, 1f)
                                    if (whiteAlpha > 0.005f) {
                                        drawRect(
                                            color = Color.White.copy(alpha = whiteAlpha),
                                            blendMode = BlendMode.SrcAtop,
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            FridgePetAvatar(
                                petState = PetState.CELEBRATING,
                                evolutionStage = EvolutionStage.STAGE_1,
                                species = selectedSpecies,
                                size = 190.dp,
                                interactive = true,
                                showBackdrop = false,
                            )
                        }
                    }

                    // Flying shell particle fragments
                    if (fragments.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            fragments.forEach { frag ->
                                drawCircle(
                                    color = frag.color,
                                    radius = frag.size / 2f,
                                    center = Offset(cx + frag.x, cy + frag.y),
                                )
                            }
                        }
                    }

                    // 3. Flash overlay (peaks at burst, decays rapidly)
                    if (flashT > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White.copy(alpha = flashT))
                        )
                    }
                }

                // Stage pill badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (cardGradientAlpha > 0.1f) Color.White.copy(alpha = 0.90f) else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = when {
                            isHatched -> "Stage 1: Frosty Sprout"
                            isHatching && progress < 0.58f -> "Waking up... 🥚"
                            isHatching -> "Hatched! 🎉"
                            else -> "Tap egg to hatch"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Bottom CTA Button
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    if (!isHatched && !isHatching) {
                        startHatch()
                    } else if (isHatched) {
                        onNext()
                    }
                },
                enabled = !isHatching || isHatched,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Icon(
                    imageVector = if (isHatched) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isHatched -> "Make It Yours"
                        isHatching -> "Hatching ${selectedSpecies.displayName}..."
                        else -> "Hatch ${selectedSpecies.displayName}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (isHatched && !isHatching) {
                androidx.compose.material3.TextButton(
                    onClick = { startHatch() },
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        text = "Replay Hatch Animation 🥚",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Text(
                text = "No account required · Works 100% offline",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Step 2: Make It Yours (Species Carousel, Name, Reminders)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepMakeItYours(
    selectedSpecies: PetSpecies,
    petName: String,
    ownerFirstName: String,
    ownerLastName: String,
    notificationHour: Int,
    notificationMinute: Int = 0,
    seedDemoGroceries: Boolean,
    onSpeciesSelected: (PetSpecies) -> Unit,
    onNameChange: (String) -> Unit,
    onOwnerFirstNameChange: (String) -> Unit,
    onOwnerLastNameChange: (String) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDemoToggle: (Boolean) -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    fun showCustomTimePicker() {
        android.app.TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                onTimeChange(hourOfDay, minute)
            },
            notificationHour,
            notificationMinute,
            false,
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Customize Your Companion",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Give your pantry buddy a name and tell them when to alert you before groceries spoil.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        // Live Avatar Stage
        FridgePetAvatar(
            petState = PetState.CONTENT,
            evolutionStage = EvolutionStage.STAGE_1,
            species = selectedSpecies,
            size = 140.dp,
            interactive = true,
        )

        Text(
            text = "${selectedSpecies.title} · ${selectedSpecies.foodAffinity}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )

        // Species Selection Carousel
        Text(
            text = "Choose Your Pantry Buddy",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth(),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(PetSpecies.entries) { species ->
                val isSelected = selectedSpecies == species
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .width(120.dp)
                        .clickable { onSpeciesSelected(species) },
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FridgePetAvatar(
                            petState = PetState.CONTENT,
                            evolutionStage = EvolutionStage.STAGE_1,
                            species = species,
                            size = 60.dp,
                            interactive = false,
                        )
                        Text(
                            text = species.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = species.foodAffinity,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Name Your Pet input card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Name Your Pet",
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(
                    value = petName,
                    onValueChange = { if (it.length <= 24) onNameChange(it) },
                    placeholder = { Text("e.g. ${selectedSpecies.displayName}") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(selectedSpecies.displayName, "Habibi", "Zuzu").forEach { suggestion ->
                        FilterChip(
                            selected = petName.equals(suggestion, ignoreCase = true),
                            onClick = { onNameChange(suggestion) },
                            label = { Text(suggestion) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }
        }

        // About You (Owner Profile)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "About You",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = "What should $petName call you in daily tips and recipe recommendations?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = ownerFirstName,
                        onValueChange = { if (it.length <= 20) onOwnerFirstNameChange(it) },
                        label = { Text("First Name *") },
                        placeholder = { Text("John") },
                        singleLine = true,
                        enabled = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = ownerLastName,
                        onValueChange = { if (it.length <= 20) onOwnerLastNameChange(it) },
                        label = { Text("Last Name *") },
                        placeholder = { Text("Doe") },
                        singleLine = true,
                        enabled = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                if (ownerFirstName.trim().isBlank() || ownerLastName.trim().isBlank()) {
                    Text(
                        text = "* First and last name are required to continue.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // Notification Hour Picker
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Daily Alert Time: ${formatTime(notificationHour, notificationMinute)}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = "When $petName checks your shelves each morning to nudge you about urgent items.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilterChip(
                    selected = true,
                    onClick = { showCustomTimePicker() },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(formatTime(notificationHour, notificationMinute)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        // Pre-load UAE sample groceries toggle
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = seedDemoGroceries,
                    onCheckedChange = onDemoToggle,
                )
                Column(modifier = Modifier.padding(start = 6.dp)) {
                    Text(
                        text = "Start with sample UAE groceries",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Pre-loads chicken breast, spinach, milk & flatbread so you can test right away.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val isNameEntered = ownerFirstName.trim().isNotBlank() && ownerLastName.trim().isNotBlank()

        // Final Hatch / Enter Kitchen Action Button
        Button(
            enabled = isNameEntered,
            onClick = onFinish,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Enter Kitchen with ${petName.ifBlank { selectedSpecies.displayName }}",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (!isNameEntered) {
            Text(
                text = "Enter your First Name and Last Name above to unlock the kitchen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Text(
            text = "No account required · Works 100% offline",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

/**
 * Grounding surface: Refrigerator glass shelf and soft ambient drop shadow.
 * Kept static so the egg and pet sit naturally on the shelf during wobble and burst.
 */
@Composable
private fun RefrigeratorShelfCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        val shelfY = cy + h * 0.36f
        val shelfW = w * 0.88f
        val shelfH = 10.dp.toPx()

        // Soft ambient drop shadow under the egg / creature
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x3314201B), Color.Transparent),
                center = Offset(cx, shelfY + 2f),
                radius = w * 0.32f,
            ),
            topLeft = Offset(cx - w * 0.32f, shelfY - 4f),
            size = Size(w * 0.64f, 18.dp.toPx()),
        )

        // Clean refrigerator glass shelf
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE2F4EB), Color(0xFFC7E6D7)),
            ),
            topLeft = Offset(cx - shelfW / 2f, shelfY),
            size = Size(shelfW, shelfH),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )

        // Glass shelf specular reflection line
        drawLine(
            color = Color.White.copy(alpha = 0.95f),
            start = Offset(cx - shelfW / 2f + 12f, shelfY + 2f),
            end = Offset(cx + shelfW / 2f - 12f, shelfY + 2f),
            strokeWidth = 2.5f,
        )
    }
}

/**
 * Custom Canvas drawing an unmistakable, beautifully illustrated egg
 * with porcelain shading, specular highlights, golden creature aura,
 * expressive sleeping/waking eyes, glowing crack fissures, and species belly band.
 */
@Composable
private fun WobblingEggCanvas(
    species: PetSpecies,
    crackStage: Int,
    glow: Float = 0f,
    fragments: List<ShellFragment> = emptyList(),
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        val shelfY = cy + h * 0.36f

        // 1. Egg Geometry Parameters (Classical Ovoid Bezier)
        val eggW = w * 0.62f
        val eggH = h * 0.74f
        val topY = shelfY - eggH + 8f
        val bottomY = shelfY + 2f
        val equatorY = shelfY - eggH * 0.38f // Widest part sits at the lower third
        val halfW = eggW / 2f

        // 2. Creature Magic Glow Aura (intensifies with glowT)
        if (glow > 0.02f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFEF08A).copy(alpha = 0.55f * glow),
                        Color(0xFFFDE047).copy(alpha = 0.28f * glow),
                        Color.Transparent,
                    ),
                    center = Offset(cx, equatorY),
                    radius = eggW * (0.6f + 0.40f * glow),
                ),
                center = Offset(cx, equatorY),
                radius = eggW * (0.6f + 0.40f * glow),
            )
        }

        // Smooth 4-quadrant egg bezier curve
        val eggPath = Path().apply {
            moveTo(cx, topY)
            // Quadrant 1: Top dome to right equator (gently tapering)
            cubicTo(
                cx + halfW * 0.55f, topY,
                cx + halfW, equatorY - eggH * 0.28f,
                cx + halfW, equatorY,
            )
            // Quadrant 2: Right equator to bottom rounded bowl
            cubicTo(
                cx + halfW, equatorY + eggH * 0.26f,
                cx + halfW * 0.62f, bottomY,
                cx, bottomY,
            )
            // Quadrant 3: Bottom bowl to left equator
            cubicTo(
                cx - halfW * 0.62f, bottomY,
                cx - halfW, equatorY + eggH * 0.26f,
                cx - halfW, equatorY,
            )
            // Quadrant 4: Left equator back to top dome
            cubicTo(
                cx - halfW, equatorY - eggH * 0.28f,
                cx - halfW * 0.55f, topY,
                cx, topY,
            )
            close()
        }

        // 3. Warm Porcelain Eggshell Shading
        val speciesTint = species.primaryColor.copy(alpha = 0.22f)
        val eggGradient = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),       // Bright specular highlight
                Color(0xFFFFFDF7),       // Pure warm eggshell ivory
                Color(0xFFF7EEDC),       // Gentle warm egg tone
                Color(0xFFE9DAC4),       // Realistic bottom-right shading
            ),
            center = Offset(cx - eggW * 0.18f, topY + eggH * 0.30f),
            radius = eggW * 0.95f,
        )
        drawPath(eggPath, brush = eggGradient)

        // Subtle species-colored pastel ambient bounce light on right curve
        drawPath(
            eggPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, speciesTint),
                startX = cx,
                endX = cx + halfW,
            ),
        )

        // Delicate egg contour outline
        drawPath(
            eggPath,
            color = Color(0xFF9E8A74).copy(alpha = 0.35f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )

        // 4. Specular Gloss Highlights (Giving true ceramic/clay egg depth)
        val glossPath = Path().apply {
            val glossTop = topY + eggH * 0.16f
            moveTo(cx - halfW * 0.42f, glossTop)
            cubicTo(
                cx - halfW * 0.28f, glossTop - eggH * 0.04f,
                cx - halfW * 0.20f, glossTop + eggH * 0.18f,
                cx - halfW * 0.36f, glossTop + eggH * 0.26f,
            )
            cubicTo(
                cx - halfW * 0.48f, glossTop + eggH * 0.22f,
                cx - halfW * 0.52f, glossTop + eggH * 0.08f,
                cx - halfW * 0.42f, glossTop,
            )
            close()
        }
        drawPath(glossPath, color = Color.White.copy(alpha = 0.70f))

        // Tiny secondary gloss dot
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 4.5f,
            center = Offset(cx - halfW * 0.24f, topY + eggH * 0.14f),
        )

        // 5. Decorative Pastel Belly Band (Species Identity)
        val bandY = equatorY + eggH * 0.06f
        val bandPath = Path().apply {
            moveTo(cx - halfW * 0.88f, bandY)
            quadraticTo(cx, bandY + 12f, cx + halfW * 0.88f, bandY)
        }
        drawPath(
            bandPath,
            color = species.primaryColor.copy(alpha = 0.30f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        )

        // Decorative Speckles on the Shell
        drawCircle(
            color = Color(0xFFC4B29B).copy(alpha = 0.45f),
            radius = 3.5f,
            center = Offset(cx + halfW * 0.44f, topY + eggH * 0.24f),
        )
        drawCircle(
            color = Color(0xFFC4B29B).copy(alpha = 0.40f),
            radius = 2.5f,
            center = Offset(cx + halfW * 0.56f, topY + eggH * 0.40f),
        )
        drawCircle(
            color = Color(0xFFC4B29B).copy(alpha = 0.35f),
            radius = 3.0f,
            center = Offset(cx - halfW * 0.55f, topY + eggH * 0.55f),
        )

        // 6. Expressive Living Egg Face (Closed sleeping eyes vs surprised waking eyes!)
        val faceY = equatorY - eggH * 0.06f
        val ink = Color(0xFF2E3E34)

        if (crackStage == 0) {
            // Sleeping closed crescent eyes ◡  ◡
            val eyeR = 9f
            val eyeOffset = halfW * 0.32f
            drawArc(
                color = ink,
                startAngle = 10f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(cx - eyeOffset - eyeR, faceY - eyeR * 0.6f),
                size = Size(eyeR * 2, eyeR * 1.4f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
            drawArc(
                color = ink,
                startAngle = 10f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(cx + eyeOffset - eyeR, faceY - eyeR * 0.6f),
                size = Size(eyeR * 2, eyeR * 1.4f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
        } else {
            // Surprised waking round eyes •  •
            val eyeOffset = halfW * 0.32f
            val eyeR = 7.5f
            drawCircle(color = ink, radius = eyeR, center = Offset(cx - eyeOffset, faceY))
            drawCircle(color = Color.White, radius = eyeR * 0.35f, center = Offset(cx - eyeOffset - 2f, faceY - 2f))

            drawCircle(color = ink, radius = eyeR, center = Offset(cx + eyeOffset, faceY))
            drawCircle(color = Color.White, radius = eyeR * 0.35f, center = Offset(cx + eyeOffset - 2f, faceY - 2f))

            // Cute surprised "O" mouth
            drawCircle(
                color = ink,
                radius = 4.5f,
                center = Offset(cx, faceY + 14f),
                style = Stroke(width = 2.5f),
            )
        }

        // Soft pastel blushing pink cheeks
        val blushColor = Color(0xFFFCA5A5).copy(alpha = 0.55f)
        drawCircle(color = blushColor, radius = 9f, center = Offset(cx - halfW * 0.36f, faceY + 10f))
        drawCircle(color = blushColor, radius = 9f, center = Offset(cx + halfW * 0.36f, faceY + 10f))

        // 7. Fissure Crack Lines with Inner Creature Glow (intensified with glow)
        val fissureGlowColor = Color(0xFFFDE047).copy(alpha = (0.75f + 0.25f * glow).coerceIn(0f, 1f))
        val fissureGlowWidth = 7f + 5f * glow

        if (crackStage >= 1) {
            val crackStroke = Stroke(width = 4f, cap = StrokeCap.Round)
            val crackPath1 = Path().apply {
                moveTo(cx - 24f, equatorY - 14f)
                lineTo(cx - 6f, equatorY + 8f)
                lineTo(cx + 18f, equatorY - 8f)
                lineTo(cx + 38f, equatorY + 16f)
            }
            // Inner golden creature light glow peeking through
            drawPath(
                crackPath1,
                color = fissureGlowColor,
                style = Stroke(width = fissureGlowWidth, cap = StrokeCap.Round),
            )
            // Dark fissure crack line
            drawPath(crackPath1, color = Color(0xFF14201B), style = crackStroke)
        }

        if (crackStage >= 2) {
            val crackStroke = Stroke(width = 4f, cap = StrokeCap.Round)
            val crackPath2 = Path().apply {
                moveTo(cx - 6f, equatorY + 8f)
                lineTo(cx - 18f, equatorY + 36f)
                lineTo(cx - 4f, equatorY + 54f)
            }
            val crackPath3 = Path().apply {
                moveTo(cx + 18f, equatorY - 8f)
                lineTo(cx + 32f, equatorY - 32f)
                lineTo(cx + 46f, equatorY - 22f)
            }
            // Glow
            drawPath(crackPath2, color = fissureGlowColor, style = Stroke(width = fissureGlowWidth, cap = StrokeCap.Round))
            drawPath(crackPath3, color = fissureGlowColor, style = Stroke(width = fissureGlowWidth, cap = StrokeCap.Round))
            // Fissures
            drawPath(crackPath2, color = Color(0xFF14201B), style = crackStroke)
            drawPath(crackPath3, color = Color(0xFF14201B), style = crackStroke)
        }

        // 8. Flying Shell Particle Fragments (if any)
        fragments.forEach { frag ->
            drawCircle(
                color = frag.color,
                radius = frag.size / 2f,
                center = Offset(cx + frag.x, cy + frag.y),
            )
        }
    }
}

private val PetSpecies.primaryColor: Color
    get() = Color(this.primaryColorHex)

private fun formatTime(hour: Int, minute: Int = 0): String {
    val h = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val amPm = if (hour < 12) "AM" else "PM"
    val m = String.format("%02d", minute)
    return "$h:$m $amPm"
}
