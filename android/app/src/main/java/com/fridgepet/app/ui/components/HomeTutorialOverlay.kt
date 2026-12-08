package com.fridgepet.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.with
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PrimaryEmerald = Color(0xFF10B981)

enum class TutorialArrowDirection {
    UP,
    DOWN
}

data class TutorialBubbleStep(
    val title: String,
    val description: String,
    val arrowDirection: TutorialArrowDirection,
    val alignment: Alignment,
    val paddingValues: PaddingValues,
    val arrowHorizontalBias: Float, // 0.0 = left, 0.5 = center, 1.0 = right
)

/**
 * Interactive tutorial tour overlay shown to first-time users on the Home screen.
 * Displays step-by-step guidance bubbles one at a time with pointers, "Next", and "Skip".
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun HomeTutorialOverlay(
    currentStepIndex: Int,
    petName: String,
    onNextStep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val steps = remember(petName) {
        listOf(
            // Step 1: Points UP-RIGHT to the Profile Avatar in the top bar
            TutorialBubbleStep(
                title = "Companion Profile & Settings",
                description = "Tap $petName's avatar in the top right to customize settings, adjust alert times, select currency, or connect cloud backup.",
                arrowDirection = TutorialArrowDirection.UP,
                alignment = Alignment.TopEnd,
                paddingValues = PaddingValues(top = 80.dp, end = 16.dp, start = 32.dp),
                arrowHorizontalBias = 0.88f,
            ),
            // Step 2: Points UP to the "Scan Receipt" quick action button
            TutorialBubbleStep(
                title = "Scan UAE Grocery Receipts",
                description = "Tap 'Scan Receipt' to photograph receipts from Carrefour, Lulu, or Spinneys. Gemini AI instantly extracts food items and calculates safe expiry dates.",
                arrowDirection = TutorialArrowDirection.UP,
                alignment = Alignment.TopCenter,
                paddingValues = PaddingValues(top = 520.dp, start = 20.dp, end = 20.dp),
                arrowHorizontalBias = 0.26f,
            ),
            // Step 3: Points DOWN to the Center Camera button in bottom navigation
            TutorialBubbleStep(
                title = "Anytime Quick Scan",
                description = "Tap the center camera button from any tab to quickly capture a grocery receipt or take a shelf photo on the fly.",
                arrowDirection = TutorialArrowDirection.DOWN,
                alignment = Alignment.BottomCenter,
                paddingValues = PaddingValues(bottom = 86.dp, start = 24.dp, end = 24.dp),
                arrowHorizontalBias = 0.50f,
            ),
            // Step 4: Points DOWN to the Recipes Tab in bottom navigation
            TutorialBubbleStep(
                title = "Rescue Recipes & Smart Chef",
                description = "Tap Recipes to generate creative zero-waste meals from expiring ingredients in your fridge before they spoil.",
                arrowDirection = TutorialArrowDirection.DOWN,
                alignment = Alignment.BottomEnd,
                paddingValues = PaddingValues(bottom = 86.dp, start = 32.dp, end = 20.dp),
                arrowHorizontalBias = 0.72f,
            ),
        )
    }

    if (currentStepIndex !in steps.indices) {
        return
    }

    val step = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.lastIndex

    // Darkened semi-transparent overlay backdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onNextStep,
            ),
    ) {
        AnimatedContent(
            targetState = currentStepIndex,
            transitionSpec = {
                (slideInVertically { it / 4 } + fadeIn()) with
                    (slideOutVertically { -it / 4 } + fadeOut())
            },
            modifier = Modifier.align(step.alignment),
            label = "TutorialBubbleAnimation",
        ) { targetIndex ->
            val activeStep = steps.getOrNull(targetIndex) ?: return@AnimatedContent

            Box(
                modifier = Modifier
                    .padding(activeStep.paddingValues)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}, // Prevent dismissing when clicking inside bubble
                    ),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Upward arrow if pointing UP
                    if (activeStep.arrowDirection == TutorialArrowDirection.UP) {
                        PointerArrow(
                            direction = TutorialArrowDirection.UP,
                            color = Color.White,
                            borderColor = PrimaryEmerald,
                            horizontalBias = activeStep.arrowHorizontalBias,
                        )
                    }

                    // Card Bubble
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 12.dp,
                        border = BorderStroke(2.dp, PrimaryEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Top Row: Step Tag + Close (X)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFDCFCE7),
                                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = Color(0xFF166534),
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Step ${targetIndex + 1} of ${steps.size}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF166534),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Skip Tutorial",
                                        tint = Color(0xFF9CA3AF),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Title
                            Text(
                                text = activeStep.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF111827),
                            )

                            // Description
                            Text(
                                text = activeStep.description,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Color(0xFF4B5563),
                            )

                            // Actions Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Skip Tour",
                                        color = Color(0xFF6B7280),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                Button(
                                    onClick = onNextStep,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryEmerald),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = if (isLastStep) "Got It! 🎉" else "Next →",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    // Downward arrow if pointing DOWN
                    if (activeStep.arrowDirection == TutorialArrowDirection.DOWN) {
                        PointerArrow(
                            direction = TutorialArrowDirection.DOWN,
                            color = Color.White,
                            borderColor = PrimaryEmerald,
                            horizontalBias = activeStep.arrowHorizontalBias,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PointerArrow(
    direction: TutorialArrowDirection,
    color: Color,
    borderColor: Color,
    horizontalBias: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp),
    ) {
        val alignment = BiasAlignment(
            horizontalBias = (horizontalBias * 2f) - 1f,
            verticalBias = 0f,
        )

        Canvas(
            modifier = Modifier
                .align(alignment)
                .size(width = 22.dp, height = 10.dp),
        ) {
            val path = Path()
            when (direction) {
                TutorialArrowDirection.UP -> {
                    path.moveTo(size.width / 2f, 0f)
                    path.lineTo(size.width, size.height)
                    path.lineTo(0f, size.height)
                    path.close()
                }
                TutorialArrowDirection.DOWN -> {
                    path.moveTo(0f, 0f)
                    path.lineTo(size.width, 0f)
                    path.lineTo(size.width / 2f, size.height)
                    path.close()
                }
            }
            drawPath(path, color = color)
            drawPath(path, color = borderColor, style = Stroke(width = 2.5f))
        }
    }
}
