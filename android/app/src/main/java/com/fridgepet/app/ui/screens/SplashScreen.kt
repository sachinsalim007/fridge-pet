package com.fridgepet.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fridgepet.app.ui.theme.FrostCanvas
import com.fridgepet.app.ui.theme.MintContainer
import com.fridgepet.app.ui.theme.SagePrimary
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

private fun easeOutBack(t: Float): Float {
    val ct = t.coerceIn(0f, 1f)
    val c1 = 1.70158f
    val c3 = c1 + 1f
    return 1f + c3 * (ct - 1f).pow(3) + c1 * (ct - 1f).pow(2)
}

/**
 * 4-Stage Mascot Launch Animation ("Fridge Inspector")
 *
 * Stage 1 (0-54 frames / ~0.9s): Mascot walking bob from left to center.
 * Stage 2 (54-84 frames / ~0.5s): Mascot lands with squash/stretch & pulls out magnifying glass.
 * Stage 3 (84-120 frames / ~0.6s): Open fridge appears behind mascot with golden glow.
 * Stage 4 (120-180 frames / ~1.0s): Mascot inspects inside the fridge with floating magnifying glass.
 */
@Composable
fun SplashScreen(
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val frameAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Run 180 frames over 3000ms (3.0 seconds total)
        frameAnim.animateTo(
            targetValue = 180f,
            animationSpec = tween(durationMillis = 3000, easing = LinearEasing),
        )
        delay(150)
        onAnimationFinished()
    }

    val currentFrame = frameAnim.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FrostCanvas)
            .semantics {
                contentDescription = "Fridge Pet launch animation. Double tap to skip."
                role = Role.Button
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onAnimationFinished,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Main Animation Canvas (Centered)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val scaleFactor = minOf(size.width / 360f, size.height / 520f)
                    val offsetX = (size.width - 360f * scaleFactor) / 2f
                    val offsetY = (size.height - 520f * scaleFactor) / 2f

                    withTransform({
                        translate(left = offsetX, top = offsetY)
                        scale(scale = scaleFactor, pivot = Offset.Zero)
                    }) {
                        drawSplashScene(currentFrame)
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Loader below the illustration
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = SagePrimary,
                strokeWidth = 3.5.dp,
                trackColor = MintContainer,
            )
        }
    }
}

/**
 * Draws the vector scene at frame f (0..180) corresponding 1:1 to the user's SVG preview.
 */
private fun DrawScope.drawSplashScene(f: Float) {
    var mx = 180f
    var my = 310f
    var mRot = 0f
    var mScaleX = 1f
    var mScaleY = 1f
    var fLeftY = 48f
    var fRightY = 48f
    var rArmRot = 15f
    var magOpacity = 0f
    var magScale = 0f
    var magX = 180f
    var magY = 320f
    var magRot = -45f
    var fridgeOpacity = 0f
    var fridgeScale = 0.75f

    val pi = PI.toFloat()

    if (f <= 54f) {
        val t = f / 54f
        mx = lerp(-80f, 180f, t)
        val step = sin(t * pi * 6f)
        my = 310f - abs(step) * 14f
        mRot = step * 7f
        fLeftY = 48f - max(0f, step) * 10f
        fRightY = 48f - max(0f, -step) * 10f
    } else if (f <= 84f) {
        val t = (f - 54f) / 30f
        if (t < 0.25f) {
            val st = t / 0.25f
            mScaleX = 1f + sin(st * pi) * 0.08f
            mScaleY = 1f - sin(st * pi) * 0.08f
        }
        val eased = easeOutBack(t)
        rArmRot = lerp(15f, -35f, eased)
        magOpacity = (t * 4f).coerceIn(0f, 1f)
        magScale = eased
        magX = lerp(180f, 232f, eased)
        magY = lerp(320f, 275f, eased)
        magRot = lerp(-45f, 10f, eased)
    } else if (f <= 120f) {
        val t = (f - 84f) / 36f
        val eased = easeOutBack(t)
        fridgeOpacity = (t * 1.4f).coerceIn(0f, 1f)
        fridgeScale = lerp(0.75f, 1.0f, eased)
        rArmRot = -35f
        magOpacity = 1f
        magScale = 1f

        val lookT = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
        mx = lerp(180f, 152f, lookT)
        mRot = lerp(0f, 8f, lookT)
        magX = lerp(232f, 215f, lookT)
        magY = lerp(275f, 250f, lookT)
        magRot = lerp(10f, -15f, lookT)
    } else {
        val t = (f - 120f) / 60f
        fridgeOpacity = 1f
        fridgeScale = 1f
        mx = 152f
        mRot = 8f + sin(t * pi * 2f) * 3f
        rArmRot = -35f + sin(t * pi * 4f) * 8f
        magOpacity = 1f
        magScale = 1f
        magX = 225f + cos(t * pi * 2f) * 18f
        magY = 235f + sin(t * pi * 2f) * 22f
        magRot = -15f + sin(t * pi * 2f) * 15f
    }

    // 1. Floor shadow
    drawOval(
        color = Color(0xFFCBD5E1).copy(alpha = 0.6f),
        topLeft = Offset(mx - 45f, 372f),
        size = Size(90f, 20f),
    )

    // 2. Fridge Group (Behind Mascot)
    if (fridgeOpacity > 0f) {
        withTransform({
            translate(left = 245f, top = 255f)
            scale(scale = fridgeScale, pivot = Offset.Zero)
        }) {
            val alpha = fridgeOpacity

            // Outer shell shadow
            drawRoundRect(
                color = Color(0x280F172A),
                topLeft = Offset(-68f, -110f),
                size = Size(136f, 230f),
                cornerRadius = CornerRadius(22f, 22f),
                alpha = alpha,
            )

            // Outer shell
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, Color(0xFFDCE4EE)),
                    start = Offset(-68f, -115f),
                    end = Offset(68f, 115f),
                ),
                topLeft = Offset(-68f, -115f),
                size = Size(136f, 230f),
                cornerRadius = CornerRadius(22f, 22f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(-68f, -115f),
                size = Size(136f, 230f),
                cornerRadius = CornerRadius(22f, 22f),
                style = Stroke(width = 4f),
                alpha = alpha,
            )

            // Open fridge interior glow
            drawRoundRect(
                color = Color(0xFFFEF9C3),
                topLeft = Offset(-54f, -95f),
                size = Size(94f, 115f),
                cornerRadius = CornerRadius(12f, 12f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFFFDE047),
                topLeft = Offset(-54f, -95f),
                size = Size(94f, 115f),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2f),
                alpha = alpha,
            )

            // Shelves
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(-50f, -58f),
                size = Size(86f, 4f),
                cornerRadius = CornerRadius(2f, 2f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(-50f, -22f),
                size = Size(86f, 4f),
                cornerRadius = CornerRadius(2f, 2f),
                alpha = alpha,
            )

            // Cute food shapes on shelves
            drawCircle(color = Color(0xFFF87171), radius = 9f, center = Offset(-25f, -68f), alpha = alpha)
            drawRoundRect(
                color = Color(0xFF60A5FA),
                topLeft = Offset(-5f, -76f),
                size = Size(14f, 18f),
                cornerRadius = CornerRadius(4f, 4f),
                alpha = alpha,
            )
            drawCircle(color = Color(0xFF4ADE80), radius = 8f, center = Offset(20f, -67f), alpha = alpha)
            drawRoundRect(
                color = Color(0xFFFB923C),
                topLeft = Offset(-30f, -38f),
                size = Size(22f, 16f),
                cornerRadius = CornerRadius(5f, 5f),
                alpha = alpha,
            )
            drawCircle(color = Color(0xFFC084FC), radius = 9f, center = Offset(12f, -31f), alpha = alpha)

            // Open Fridge Door
            drawRoundRect(
                color = Color(0xFFF1F5F9),
                topLeft = Offset(38f, -98f),
                size = Size(32f, 122f),
                cornerRadius = CornerRadius(8f, 8f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(38f, -98f),
                size = Size(32f, 122f),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 3f),
                alpha = alpha,
            )

            // Bottom Freezer Drawer
            drawRoundRect(
                color = Color(0xFFF1F5F9),
                topLeft = Offset(-54f, 32f),
                size = Size(108f, 68f),
                cornerRadius = CornerRadius(12f, 12f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(-54f, 32f),
                size = Size(108f, 68f),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 3f),
                alpha = alpha,
            )
            drawRoundRect(
                color = Color(0xFF94A3B8),
                topLeft = Offset(-22f, 44f),
                size = Size(44f, 6f),
                cornerRadius = CornerRadius(3f, 3f),
                alpha = alpha,
            )
        }
    }

    // 3. Mascot Group
    withTransform({
        translate(left = mx, top = my)
        rotate(degrees = mRot, pivot = Offset.Zero)
        scale(scaleX = mScaleX, scaleY = mScaleY, pivot = Offset.Zero)
    }) {
        // Feet
        drawRoundRect(
            color = Color(0xFF86C2A5),
            topLeft = Offset(-34f, fLeftY),
            size = Size(26f, 24f),
            cornerRadius = CornerRadius(11f, 11f),
        )
        drawRoundRect(
            color = Color(0xFF86C2A5),
            topLeft = Offset(8f, fRightY),
            size = Size(26f, 24f),
            cornerRadius = CornerRadius(11f, 11f),
        )

        // Left Arm
        withTransform({
            rotate(degrees = -15f, pivot = Offset(-54f, 0f))
        }) {
            drawRoundRect(
                color = Color(0xFF95CFB3),
                topLeft = Offset(-72f, -12f),
                size = Size(36f, 24f),
                cornerRadius = CornerRadius(12f, 12f),
            )
        }

        // Right Arm
        withTransform({
            rotate(degrees = rArmRot, pivot = Offset(54f, 0f))
        }) {
            drawRoundRect(
                color = Color(0xFF95CFB3),
                topLeft = Offset(36f, -12f),
                size = Size(36f, 24f),
                cornerRadius = CornerRadius(12f, 12f),
            )
        }

        // Chubby Clay Body
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFC3EBD7), Color(0xFFA2D9BE), Color(0xFF86C2A5)),
                center = Offset(-10f, -20f),
                radius = 70f,
            ),
            topLeft = Offset(-54f, -62f),
            size = Size(108f, 124f),
            cornerRadius = CornerRadius(52f, 52f),
        )

        // Eyebrows
        val leftEyebrow = Path().apply {
            moveTo(-28f, -30f)
            quadraticTo(-20f, -35f, -14f, -30f)
        }
        drawPath(leftEyebrow, color = Color(0xFF76B094), style = Stroke(width = 3.5f, cap = StrokeCap.Round))

        val rightEyebrow = Path().apply {
            moveTo(14f, -30f)
            quadraticTo(20f, -35f, 28f, -30f)
        }
        drawPath(rightEyebrow, color = Color(0xFF76B094), style = Stroke(width = 3.5f, cap = StrokeCap.Round))

        // Eyes
        drawOval(
            color = Color(0xFF3A3330),
            topLeft = Offset(-29f, -24.5f),
            size = Size(18f, 21f),
        )
        drawOval(
            color = Color(0xFF3A3330),
            topLeft = Offset(11f, -24.5f),
            size = Size(18f, 21f),
        )

        // Eye Sparkles
        drawCircle(color = Color.White, radius = 3.2f, center = Offset(-23f, -18f))
        drawCircle(color = Color(0xFFFEF08A), radius = 1.6f, center = Offset(-17f, -11f))
        drawCircle(color = Color.White, radius = 3.2f, center = Offset(17f, -18f))
        drawCircle(color = Color(0xFFFEF08A), radius = 1.6f, center = Offset(23f, -11f))

        // Rosy Blush
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF29B9B).copy(alpha = 0.85f), Color(0x00F29B9B)),
                center = Offset(-30f, -1f),
                radius = 12f,
            ),
            topLeft = Offset(-42f, -8f),
            size = Size(24f, 14f),
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF29B9B).copy(alpha = 0.85f), Color(0x00F29B9B)),
                center = Offset(30f, -1f),
                radius = 12f,
            ),
            topLeft = Offset(18f, -8f),
            size = Size(24f, 14f),
        )

        // Happy Mouth
        val mouthOuter = Path().apply {
            moveTo(-9f, -3f)
            quadraticTo(0f, 11f, 9f, -3f)
            close()
        }
        drawPath(mouthOuter, color = Color(0xFF7F2B2D), style = Fill)

        val mouthTongue = Path().apply {
            moveTo(-5f, 2f)
            quadraticTo(0f, 7f, 5f, 2f)
            close()
        }
        drawPath(mouthTongue, color = Color(0xFFF48FB1), style = Fill)
    }

    // 4. Magnifying Glass Group (In front)
    if (magOpacity > 0f && magScale > 0f) {
        withTransform({
            translate(left = magX, top = magY)
            rotate(degrees = magRot, pivot = Offset.Zero)
            scale(scale = magScale, pivot = Offset.Zero)
        }) {
            val alpha = magOpacity

            // Handle
            drawRoundRect(
                color = Color(0xFF784F3A),
                topLeft = Offset(-5f, 18f),
                size = Size(10f, 36f),
                cornerRadius = CornerRadius(5f, 5f),
                alpha = alpha,
            )

            // Lens Fill
            drawCircle(
                color = Color(0xFFBAE6FD).copy(alpha = 0.55f * alpha),
                radius = 22f,
                center = Offset(0f, -4f),
            )

            // Gold Rim
            drawCircle(
                color = Color(0xFFEAB308),
                radius = 22f,
                center = Offset(0f, -4f),
                style = Stroke(width = 6f),
                alpha = alpha,
            )

            // Lens Shine
            val shinePath = Path().apply {
                moveTo(-10f, -12f)
                quadraticTo(-2f, -17f, 6f, -16f)
            }
            drawPath(
                shinePath,
                color = Color.White,
                style = Stroke(width = 3f, cap = StrokeCap.Round),
                alpha = alpha,
            )
        }
    }
}
