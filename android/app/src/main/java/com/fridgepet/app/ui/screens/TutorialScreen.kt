package com.fridgepet.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.ui.theme.InkSlate
import com.fridgepet.app.ui.theme.MutedSage
import com.fridgepet.app.ui.theme.SagePrimary

/**
 * 4-Step Onboarding Walkthrough & Pet Selection Screen
 * Corresponds to preview.html:
 *
 * Step 1: "Choose your fridge pet" (#6BC4A6) — Interactive pet picker (Mochi, Chilli, Frosty)
 * Step 2: "Inspect your fridge" (#9373DB) — Scanner phone & grocery basket
 * Step 3: "Smart meal ideas" (#88C6DC) — Selected pet with floating recipe ideas
 * Step 4: "Zero food waste" (#7590DC) — Selected pet with stocked fridge & Finish button
 */
@Composable
fun TutorialScreen(
    onFinish: (PetSpecies) -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentStep by remember { mutableIntStateOf(1) } // 1, 2, 3, or 4
    var selectedPet by remember { mutableStateOf(PetSpecies.MOCHI) }

    val petBodyColor = when (selectedPet) {
        PetSpecies.CHILLI -> Color(0xFFFCA5A5)
        PetSpecies.FROSTY -> Color(0xFF93C5FD)
        else -> Color(0xFFA2D9BE) // Mochi
    }
    val petDarkColor = when (selectedPet) {
        PetSpecies.CHILLI -> Color(0xFFEF4444)
        PetSpecies.FROSTY -> Color(0xFF3B82F6)
        else -> Color(0xFF86C2A5)
    }
    val petBlushColor = when (selectedPet) {
        PetSpecies.CHILLI -> Color(0xFFFEF08A)
        PetSpecies.FROSTY -> Color(0xFFFBCFE8)
        else -> Color(0xFFF29B9B)
    }

    val headerBgColor by animateColorAsState(
        targetValue = when (currentStep) {
            1 -> Color(0xFF6BC4A6) // Mascot Mint
            2 -> Color(0xFF9373DB) // Pastel Purple / Lavender
            3 -> Color(0xFF88C6DC) // Pastel Sky Blue
            else -> Color(0xFF7590DC) // Pastel Cornflower Blue
        },
        animationSpec = tween(durationMillis = 400),
        label = "tutorial_bg_color",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        // TOP 55%: Illustration Panel with Interactive Pet Selector on Step 1
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .background(headerBgColor),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Main Illustration Canvas
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(350, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(300)))
                                .togetherWith(slideOutHorizontally(tween(350)) { -it } + fadeOut(tween(250)))
                        } else {
                            (slideInHorizontally(tween(350, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(300)))
                                .togetherWith(slideOutHorizontally(tween(350)) { it } + fadeOut(tween(250)))
                        }
                    },
                    label = "tutorial_illustration_anim",
                ) { step ->
                    Canvas(
                        modifier = Modifier.size(240.dp, 210.dp),
                    ) {
                        val scaleFactor = minOf(size.width / 240f, size.height / 210f)
                        val offsetX = (size.width - 240f * scaleFactor) / 2f
                        val offsetY = (size.height - 210f * scaleFactor) / 2f

                        withTransform({
                            translate(left = offsetX, top = offsetY)
                            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
                        }) {
                            when (step) {
                                1 -> drawStep1PetPicker(selectedPet, petBodyColor, petDarkColor, petBlushColor)
                                2 -> drawStep2Scanner()
                                3 -> drawStep3RecipeIdeas(petBodyColor, petBlushColor)
                                4 -> drawStep4ZeroWaste(petBodyColor, petDarkColor)
                            }
                        }
                    }
                }

                // Interactive Pet Selector Chips (Shown on Step 1)
                if (currentStep == 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PetChipItem(
                                name = "Mochi",
                                dotColor = Color(0xFFA2D9BE),
                                isSelected = selectedPet == PetSpecies.MOCHI,
                                onClick = { selectedPet = PetSpecies.MOCHI },
                            )
                            PetChipItem(
                                name = "Chilli",
                                dotColor = Color(0xFFF87171),
                                isSelected = selectedPet == PetSpecies.CHILLI,
                                onClick = { selectedPet = PetSpecies.CHILLI },
                            )
                            PetChipItem(
                                name = "Frosty",
                                dotColor = Color(0xFF7DD3FC),
                                isSelected = selectedPet == PetSpecies.FROSTY,
                                onClick = { selectedPet = PetSpecies.FROSTY },
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM 45%: Content Card Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 26.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Title, Description, and Animated Indicator Dots
            Column {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        (fadeIn(tween(300))).togetherWith(fadeOut(tween(200)))
                    },
                    label = "tutorial_text_anim",
                ) { step ->
                    Column {
                        val title = when (step) {
                            1 -> "Choose your fridge pet"
                            2 -> "Inspect your fridge"
                            3 -> "Smart meal ideas"
                            else -> "Zero food waste"
                        }
                        val desc = when (step) {
                            1 -> "Say hello to ${selectedPet.displayName}! Pick your favorite kitchen buddy to help organize groceries and keep your fridge fresh."
                            2 -> "Scan your groceries in seconds with ${selectedPet.displayName} so you always know what ingredients are fresh and ready."
                            3 -> "${selectedPet.displayName} matches your available ingredients with healthy, step-by-step recipes you can cook right away."
                            else -> "Get timely freshness alerts before items expire and save money on every grocery run."
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkSlate,
                            letterSpacing = (-0.3).sp,
                            modifier = Modifier.semantics { heading() },
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSage,
                            lineHeight = 22.sp,
                            fontSize = 13.5.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 4 Dots indicator (Active = 18dp, Inactive = 6dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { index ->
                        val stepIndex = index + 1
                        val isActive = stepIndex == currentStep
                        val dotWidth by animateDpAsState(
                            targetValue = if (isActive) 18.dp else 6.dp,
                            animationSpec = tween(durationMillis = 250),
                            label = "dot_width_$index",
                        )
                        val dotColor = if (isActive) InkSlate else Color(0xFFCBD5E1)

                        Box(
                            modifier = Modifier
                                .size(width = dotWidth, height = 6.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }

            // Bottom Navigation Row: Previous & Next / Finish
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Previous Button (Muted on Step 1)
                val isPrevEnabled = currentStep > 1
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Button }
                        .clickable(
                            enabled = isPrevEnabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (currentStep > 1) currentStep--
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Previous",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPrevEnabled) InkSlate else MutedSage.copy(alpha = 0.45f),
                    )
                }

                // Next or Finish Action Pill Button
                val isLastStep = currentStep == 4
                val buttonBg = if (isLastStep) SagePrimary else InkSlate

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = buttonBg,
                    shadowElevation = if (isLastStep) 6.dp else 4.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Button }
                        .clickable {
                            if (isLastStep) {
                                onFinish(selectedPet)
                            } else {
                                currentStep++
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isLastStep) "Finish" else "Next",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PetChipItem(
    name: String,
    dotColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.88f),
        border = if (isSelected) BorderStroke(2.dp, InkSlate) else null,
        shadowElevation = if (isSelected) 3.dp else 0.dp,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = name,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E2235),
            )
        }
    }
}

/**
 * Step 1: Pet Picker Illustration (Pedestal, mini options, active selected pet with star badge)
 */
private fun DrawScope.drawStep1PetPicker(
    selectedPet: PetSpecies,
    bodyColor: Color,
    darkColor: Color,
    blushColor: Color,
) {
    // Spotlight Pedestal
    drawOval(
        color = Color.White.copy(alpha = 0.30f),
        topLeft = Offset(52f, 168f),
        size = Size(136f, 28f),
    )

    // Left Mini Option: Chilli (Red)
    withTransform({
        translate(left = 48f, top = 128f)
        scale(scaleX = 0.55f, scaleY = 0.55f, pivot = Offset.Zero)
    }) {
        val alpha = if (selectedPet == PetSpecies.CHILLI) 1.0f else 0.65f
        drawRoundRect(
            color = Color(0xFFFCA5A5),
            topLeft = Offset(-38f, -42f),
            size = Size(76f, 84f),
            cornerRadius = CornerRadius(36f, 36f),
            alpha = alpha,
        )
        drawRoundRect(
            color = Color(0xFFEF4444),
            topLeft = Offset(-38f, -42f),
            size = Size(76f, 84f),
            cornerRadius = CornerRadius(36f, 36f),
            style = Stroke(width = 3f),
            alpha = alpha,
        )
        drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(-14f, -10f), alpha = alpha)
        drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(14f, -10f), alpha = alpha)
    }

    // Right Mini Option: Frosty (Blue)
    withTransform({
        translate(left = 192f, top = 128f)
        scale(scaleX = 0.55f, scaleY = 0.55f, pivot = Offset.Zero)
    }) {
        val alpha = if (selectedPet == PetSpecies.FROSTY) 1.0f else 0.65f
        drawRoundRect(
            color = Color(0xFF93C5FD),
            topLeft = Offset(-38f, -42f),
            size = Size(76f, 84f),
            cornerRadius = CornerRadius(36f, 36f),
            alpha = alpha,
        )
        drawRoundRect(
            color = Color(0xFF3B82F6),
            topLeft = Offset(-38f, -42f),
            size = Size(76f, 84f),
            cornerRadius = CornerRadius(36f, 36f),
            style = Stroke(width = 3f),
            alpha = alpha,
        )
        drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(-14f, -10f), alpha = alpha)
        drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(14f, -10f), alpha = alpha)
    }

    // Center Active Pet
    withTransform({
        translate(left = 120f, top = 108f)
    }) {
        // Feet
        drawRoundRect(
            color = darkColor,
            topLeft = Offset(-28f, 42f),
            size = Size(22f, 20f),
            cornerRadius = CornerRadius(9f, 9f),
        )
        drawRoundRect(
            color = darkColor,
            topLeft = Offset(6f, 42f),
            size = Size(22f, 20f),
            cornerRadius = CornerRadius(9f, 9f),
        )

        // Arms
        withTransform({ rotate(degrees = -20f, pivot = Offset(-45f, 0f)) }) {
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(-60f, -12f),
                size = Size(30f, 20f),
                cornerRadius = CornerRadius(10f, 10f),
            )
        }
        withTransform({ rotate(degrees = 20f, pivot = Offset(45f, 0f)) }) {
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(30f, -12f),
                size = Size(30f, 20f),
                cornerRadius = CornerRadius(10f, 10f),
            )
        }

        // Chubby Body
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(-46f, -54f),
            size = Size(92f, 106f),
            cornerRadius = CornerRadius(44f, 44f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(-46f, -54f),
            size = Size(92f, 106f),
            cornerRadius = CornerRadius(44f, 44f),
            style = Stroke(width = 3f),
        )

        // Eyes & Sparkles
        drawCircle(color = Color(0xFF2B2E42), radius = 8f, center = Offset(-17f, -12f))
        drawCircle(color = Color(0xFF2B2E42), radius = 8f, center = Offset(17f, -12f))
        drawCircle(color = Color.White, radius = 2.8f, center = Offset(-19f, -15f))
        drawCircle(color = Color.White, radius = 2.8f, center = Offset(15f, -15f))

        // Blush
        drawOval(
            color = blushColor.copy(alpha = 0.85f),
            topLeft = Offset(-35f, -6f),
            size = Size(20f, 12f),
        )
        drawOval(
            color = blushColor.copy(alpha = 0.85f),
            topLeft = Offset(15f, -6f),
            size = Size(20f, 12f),
        )

        // Mouth
        val mouthPath = Path().apply {
            moveTo(-8f, -1f)
            quadraticTo(0f, 11f, 8f, -1f)
            close()
        }
        drawPath(mouthPath, color = Color(0xFF7F2B2D), style = Fill)

        // Selection Star Badge Overhead
        drawCircle(color = Color(0xFFFEF08A), radius = 14f, center = Offset(0f, -74f))
        val starPath = Path().apply {
            moveTo(0f, -81f)
            lineTo(2.2f, -76f)
            lineTo(7.5f, -75.5f)
            lineTo(3.5f, -72f)
            lineTo(4.6f, -67f)
            lineTo(0f, -69.8f)
            lineTo(-4.6f, -67f)
            lineTo(-3.5f, -72f)
            lineTo(-7.5f, -75.5f)
            lineTo(-2.2f, -76f)
            close()
        }
        drawPath(starPath, color = Color(0xFFEAB308), style = Fill)
    }
}

/**
 * Step 2: Scanner Phone & Grocery Basket Illustration
 */
private fun DrawScope.drawStep2Scanner() {
    // 1. Phone Body Shell
    drawRoundRect(
        color = Color(0xFF1E2235),
        topLeft = Offset(68f, 26f),
        size = Size(104f, 188f),
        cornerRadius = CornerRadius(18f, 18f),
    )
    // 2. Phone Screen
    drawRoundRect(
        color = Color(0xFFA88BEB),
        topLeft = Offset(74f, 34f),
        size = Size(92f, 172f),
        cornerRadius = CornerRadius(13f, 13f),
    )
    // 3. Speaker Notch
    drawRoundRect(
        color = Color(0xFF1E2235),
        topLeft = Offset(104f, 38f),
        size = Size(32f, 5f),
        cornerRadius = CornerRadius(2.5f, 2.5f),
    )
    // 4. Viewfinder Box
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(88f, 64f),
        size = Size(64f, 76f),
        cornerRadius = CornerRadius(12f, 12f),
    )
    // 5. Grocery Basket
    val basketPath = Path().apply {
        moveTo(104f, 94f)
        lineTo(136f, 94f)
        lineTo(139f, 130f)
        lineTo(101f, 130f)
        close()
    }
    drawPath(basketPath, color = Color(0xFF2B2E42), style = Fill)

    // 6. Groceries
    drawRoundRect(
        color = Color(0xFFE2E8F0),
        topLeft = Offset(107f, 78f),
        size = Size(10f, 16f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    drawRoundRect(
        color = Color(0xFFFACC15),
        topLeft = Offset(121f, 75f),
        size = Size(11f, 19f),
        cornerRadius = CornerRadius(5f, 5f),
    )
    drawCircle(color = Color(0xFFEF4444), radius = 5f, center = Offset(117f, 87f))

    // 7. Red SCAN button
    drawRoundRect(
        color = Color(0xFFEF4444),
        topLeft = Offset(94f, 152f),
        size = Size(52f, 18f),
        cornerRadius = CornerRadius(9f, 9f),
    )
    drawContext.canvas.nativeCanvas.apply {
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 8.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textAlign = android.graphics.Paint.Align.CENTER
        }
        drawText("SCAN", 120f, 164f, paint)
    }

    // 8. Scanning labels
    drawRoundRect(color = Color.White, topLeft = Offset(56f, 76f), size = Size(22f, 14f), cornerRadius = CornerRadius(7f, 7f))
    drawRoundRect(color = Color.White, topLeft = Offset(54f, 96f), size = Size(24f, 14f), cornerRadius = CornerRadius(7f, 7f))
    drawRoundRect(color = Color.White, topLeft = Offset(56f, 116f), size = Size(22f, 14f), cornerRadius = CornerRadius(7f, 7f))

    // 9. Scanning laser beam
    val beamPath = Path().apply {
        moveTo(164f, 115f)
        quadraticTo(190f, 125f, 186f, 175f)
        lineTo(160f, 214f)
        lineTo(135f, 214f)
        close()
    }
    drawPath(beamPath, color = Color.White, style = Fill)
}

/**
 * Step 3: Mascot with Floating Recipe Ideas
 */
private fun DrawScope.drawStep3RecipeIdeas(bodyColor: Color, blushColor: Color) {
    // 1. Floating Clouds
    val cloud1 = Path().apply {
        moveTo(35f, 65f)
        quadraticTo(45f, 52f, 60f, 60f)
        quadraticTo(72f, 52f, 82f, 65f)
        close()
    }
    drawPath(cloud1, color = Color.White.copy(alpha = 0.85f), style = Fill)

    val cloud2 = Path().apply {
        moveTo(162f, 48f)
        quadraticTo(172f, 36f, 186f, 44f)
        quadraticTo(198f, 36f, 208f, 48f)
        close()
    }
    drawPath(cloud2, color = Color.White.copy(alpha = 0.85f), style = Fill)

    // 2. Floating Idea Bubbles
    drawCircle(color = Color.White, radius = 16f, center = Offset(62f, 100f))
    drawRoundRect(
        color = Color(0xFF2B2E42),
        topLeft = Offset(56f, 94f),
        size = Size(12f, 13f),
        cornerRadius = CornerRadius(2f, 2f),
    )

    drawCircle(color = Color.White, radius = 18f, center = Offset(120f, 68f))
    drawCircle(color = Color(0xFF10B981), radius = 9f, center = Offset(120f, 68f))

    drawCircle(color = Color.White, radius = 16f, center = Offset(178f, 100f))
    val checkPath = Path().apply {
        moveTo(172f, 100f)
        lineTo(176f, 104f)
        lineTo(185f, 95f)
    }
    drawPath(checkPath, color = Color(0xFF2B2E42), style = Stroke(width = 2.5f, cap = StrokeCap.Round))

    // 3. Mascot Body in Selected Color
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(82f, 110f),
        size = Size(76f, 84f),
        cornerRadius = CornerRadius(36f, 36f),
    )
    drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(106f, 142f))
    drawCircle(color = Color.White, radius = 2f, center = Offset(104f, 140f))
    drawCircle(color = Color(0xFF2B2E42), radius = 6f, center = Offset(134f, 142f))
    drawCircle(color = Color.White, radius = 2f, center = Offset(132f, 140f))

    drawOval(
        color = blushColor.copy(alpha = 0.85f),
        topLeft = Offset(90f, 147.5f),
        size = Size(16f, 9f),
    )
    drawOval(
        color = blushColor.copy(alpha = 0.85f),
        topLeft = Offset(134f, 147.5f),
        size = Size(16f, 9f),
    )

    val mouthPath = Path().apply {
        moveTo(114f, 152f)
        quadraticTo(120f, 160f, 126f, 152f)
        close()
    }
    drawPath(mouthPath, color = Color(0xFF7F2B2D), style = Fill)

    drawLine(
        color = Color(0xFF2B2E42),
        start = Offset(36f, 196f),
        end = Offset(204f, 196f),
        strokeWidth = 3f,
        cap = StrokeCap.Round,
    )
}

/**
 * Step 4: Zero Food Waste (Preserved Groceries & Glowing Fridge)
 */
private fun DrawScope.drawStep4ZeroWaste(bodyColor: Color, darkColor: Color) {
    // 1. Open Fridge Outer Shell
    drawRoundRect(
        color = Color(0xFF1E2235),
        topLeft = Offset(132f, 54f),
        size = Size(66f, 142f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // 2. Glowing Interior
    drawRoundRect(
        color = Color(0xFFFEF9C3),
        topLeft = Offset(140f, 64f),
        size = Size(50f, 60f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    drawCircle(color = Color(0xFFEF4444), radius = 7f, center = Offset(156f, 108f))
    drawRoundRect(
        color = Color(0xFF60A5FA),
        topLeft = Offset(170f, 98f),
        size = Size(12f, 17f),
        cornerRadius = CornerRadius(3f, 3f),
    )

    // 3. Mascot Body & Waving Arm
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(54f, 106f),
        size = Size(58f, 68f),
        cornerRadius = CornerRadius(28f, 28f),
    )
    withTransform({ rotate(degrees = -25f, pivot = Offset(104f, 114f)) }) {
        drawRoundRect(
            color = darkColor,
            topLeft = Offset(104f, 114f),
            size = Size(22f, 13f),
            cornerRadius = CornerRadius(6.5f, 6.5f),
        )
    }
    drawCircle(color = Color(0xFF2B2E42), radius = 5f, center = Offset(74f, 132f))
    drawCircle(color = Color(0xFF2B2E42), radius = 5f, center = Offset(94f, 132f))

    val happyMouth = Path().apply {
        moveTo(80f, 140f)
        quadraticTo(84f, 147f, 88f, 140f)
        close()
    }
    drawPath(happyMouth, color = Color(0xFF7F2B2D), style = Fill)

    // 4. Food Storage Bin
    drawRoundRect(
        color = Color(0xFF1E2235),
        topLeft = Offset(106f, 166f),
        size = Size(24f, 28f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(110f, 155f),
        size = Size(7f, 11f),
        cornerRadius = CornerRadius(1.5f, 1.5f),
    )
    drawRoundRect(
        color = Color(0xFFFACC15),
        topLeft = Offset(119f, 153f),
        size = Size(7f, 13f),
        cornerRadius = CornerRadius(3.5f, 3.5f),
    )

    // 5. Baseline
    drawLine(
        color = Color(0xFF1E2235),
        start = Offset(34f, 196f),
        end = Offset(206f, 196f),
        strokeWidth = 3f,
        cap = StrokeCap.Round,
    )
}
