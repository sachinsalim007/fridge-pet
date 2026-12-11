package com.fridgepet.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgepet.app.ui.theme.DarkSageOnContainer
import com.fridgepet.app.ui.theme.InkSlate
import com.fridgepet.app.ui.theme.MintContainer
import com.fridgepet.app.ui.theme.MutedSage
import com.fridgepet.app.ui.theme.SagePrimary

enum class TutorialArrowDirection {
    UP,
    DOWN
}

data class TutorialBubbleStep(
    val anchorKey: String,
    val title: String,
    val description: String,
    val arrowDirection: TutorialArrowDirection,
    val fallbackAlignment: Alignment,
    val fallbackPadding: PaddingValues,
    val fallbackArrowBias: Float,
)

/**
 * Interactive tutorial tour overlay shown to first-time users on the Home screen.
 * Anchors dynamically to measured UI bounds when available, with responsive fallbacks.
 */
@Composable
fun HomeTutorialOverlay(
    currentStepIndex: Int,
    petName: String,
    anchors: Map<String, Rect> = emptyMap(),
    rootBounds: Rect? = null,
    onNextStep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val steps = remember(petName) {
        listOf(
            TutorialBubbleStep(
                anchorKey = "profile_avatar",
                title = "Companion Profile & Settings",
                description = "Tap $petName's avatar in the top right to customize settings, adjust alert times, select currency, or connect cloud backup.",
                arrowDirection = TutorialArrowDirection.UP,
                fallbackAlignment = Alignment.TopEnd,
                fallbackPadding = PaddingValues(top = 80.dp, end = 16.dp, start = 24.dp),
                fallbackArrowBias = 0.88f,
            ),
            TutorialBubbleStep(
                anchorKey = "scan_receipt",
                title = "Scan UAE Grocery Receipts",
                description = "Tap 'Scan Receipt' to photograph receipts from Carrefour, Lulu, or Spinneys. AI extracts food items and estimates shelf life.",
                arrowDirection = TutorialArrowDirection.UP,
                fallbackAlignment = Alignment.TopCenter,
                fallbackPadding = PaddingValues(top = 460.dp, start = 20.dp, end = 20.dp),
                fallbackArrowBias = 0.26f,
            ),
            TutorialBubbleStep(
                anchorKey = "nav_scan",
                title = "Anytime Quick Scan",
                description = "Tap the center camera button from any tab to quickly capture a grocery receipt or take a shelf photo on the fly.",
                arrowDirection = TutorialArrowDirection.DOWN,
                fallbackAlignment = Alignment.BottomCenter,
                fallbackPadding = PaddingValues(bottom = 86.dp, start = 20.dp, end = 20.dp),
                fallbackArrowBias = 0.50f,
            ),
            TutorialBubbleStep(
                anchorKey = "nav_recipes",
                title = "Rescue Recipes & Smart Chef",
                description = "Tap Recipes to generate creative zero-waste meals from expiring ingredients in your fridge before they spoil.",
                arrowDirection = TutorialArrowDirection.DOWN,
                fallbackAlignment = Alignment.BottomEnd,
                fallbackPadding = PaddingValues(bottom = 86.dp, start = 24.dp, end = 16.dp),
                fallbackArrowBias = 0.72f,
            ),
        )
    }

    if (currentStepIndex !in steps.indices) {
        return
    }

    val step = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.lastIndex
    val density = LocalDensity.current
    var bubbleBounds by remember(currentStepIndex) { mutableStateOf<Rect?>(null) }

    // Darkened semi-transparent overlay backdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}, // Keep taps intentional on Next / Skip buttons
            ),
    ) {
        AnimatedContent(
            targetState = currentStepIndex,
            transitionSpec = {
                (slideInVertically { it / 4 } + fadeIn()).togetherWith(
                    slideOutVertically { -it / 4 } + fadeOut()
                )
            },
            modifier = Modifier.align(
                if (step.arrowDirection == TutorialArrowDirection.UP) Alignment.TopCenter else Alignment.BottomCenter
            ),
            label = "TutorialBubbleAnimation",
        ) { targetIndex ->
            val activeStep = steps.getOrNull(targetIndex) ?: return@AnimatedContent
            val anchor = anchors[activeStep.anchorKey]

            val dynamicPadding = if (anchor != null && rootBounds != null && rootBounds.height > 0f) {
                with(density) {
                    val horizontalPad = 16.dp
                    if (activeStep.arrowDirection == TutorialArrowDirection.UP) {
                        val topPx = (anchor.bottom - rootBounds.top).coerceIn(0f, rootBounds.height * 0.68f)
                        PaddingValues(
                            top = topPx.toDp() + 6.dp,
                            start = horizontalPad,
                            end = horizontalPad,
                        )
                    } else {
                        val bottomPx = (rootBounds.bottom - anchor.top).coerceIn(0f, rootBounds.height * 0.65f)
                        PaddingValues(
                            bottom = bottomPx.toDp() + 6.dp,
                            start = horizontalPad,
                            end = horizontalPad,
                        )
                    }
                }
            } else {
                activeStep.fallbackPadding
            }

            val arrowBias = if (anchor != null && bubbleBounds != null && bubbleBounds!!.width > 0f) {
                ((anchor.center.x - bubbleBounds!!.left) / bubbleBounds!!.width).coerceIn(0.08f, 0.92f)
            } else {
                activeStep.fallbackArrowBias
            }

            Box(
                modifier = Modifier
                    .padding(dynamicPadding)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            bubbleBounds = coords.boundsInRoot()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (activeStep.arrowDirection == TutorialArrowDirection.UP) {
                        PointerArrow(
                            direction = TutorialArrowDirection.UP,
                            color = Color.White,
                            borderColor = SagePrimary,
                            horizontalBias = arrowBias,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 12.dp,
                        border = BorderStroke(2.dp, SagePrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MintContainer,
                                    border = BorderStroke(1.dp, SagePrimary.copy(alpha = 0.30f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = DarkSageOnContainer,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Step ${targetIndex + 1} of ${steps.size}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DarkSageOnContainer,
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Skip Tutorial",
                                        tint = MutedSage,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Text(
                                text = activeStep.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = InkSlate,
                            )

                            Text(
                                text = activeStep.description,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MutedSage,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "Skip Tour",
                                        color = MutedSage,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                Button(
                                    onClick = onNextStep,
                                    colors = ButtonDefaults.buttonColors(containerColor = SagePrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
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

                    if (activeStep.arrowDirection == TutorialArrowDirection.DOWN) {
                        PointerArrow(
                            direction = TutorialArrowDirection.DOWN,
                            color = Color.White,
                            borderColor = SagePrimary,
                            horizontalBias = arrowBias,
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
