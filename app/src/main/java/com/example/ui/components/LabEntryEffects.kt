package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.AppLang
import com.example.core.rememberLabFeedback
import com.example.core.tr
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBgSurface
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBorderBright
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.LabViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GalaxyStar(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinkleSpeed: Float,
    val phase: Float,
    val color: Color,
    val isCrossSparkle: Boolean = false
)

private data class SpiralArmNode(
    val angleOffsetDeg: Float,
    val radiusFraction: Float,
    val sizeDp: Float,
    val color: Color,
    val alpha: Float
)

/**
 * Calm cosmic backdrop used softly across MainShell & AuthScreen so the entire app
 * shares one harmonious deep-space scientific aesthetic without harming text contrast.
 */
@Composable
fun AmbientGalaxyBackdrop(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "ambient_galaxy_bg")
    val twinklePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_twinkle"
    )
    val driftPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_nebula_pulse"
    )

    val stars = remember {
        listOf(
            GalaxyStar(0.08f, 0.11f, 1.3f, 0.34f, 1.0f, 0.2f, LabCyan),
            GalaxyStar(0.21f, 0.06f, 1.0f, 0.24f, 1.4f, 1.4f, LabTextPrimary),
            GalaxyStar(0.36f, 0.16f, 1.6f, 0.28f, 0.9f, 2.3f, LabViolet, true),
            GalaxyStar(0.55f, 0.09f, 1.1f, 0.25f, 1.2f, 3.1f, LabEmerald),
            GalaxyStar(0.74f, 0.14f, 1.5f, 0.32f, 1.1f, 0.7f, LabCyan),
            GalaxyStar(0.91f, 0.08f, 1.2f, 0.26f, 1.5f, 4.0f, LabBlue),
            GalaxyStar(0.14f, 0.32f, 1.1f, 0.22f, 1.3f, 2.8f, LabTextPrimary),
            GalaxyStar(0.84f, 0.29f, 1.4f, 0.28f, 1.0f, 5.1f, LabViolet),
            GalaxyStar(0.06f, 0.54f, 1.5f, 0.24f, 0.8f, 1.9f, LabEmerald),
            GalaxyStar(0.93f, 0.51f, 1.2f, 0.26f, 1.4f, 3.6f, LabCyan),
            GalaxyStar(0.18f, 0.78f, 1.4f, 0.28f, 1.1f, 0.5f, LabBlue, true),
            GalaxyStar(0.42f, 0.86f, 1.0f, 0.22f, 1.6f, 2.2f, LabTextPrimary),
            GalaxyStar(0.68f, 0.74f, 1.3f, 0.25f, 1.0f, 4.6f, LabViolet),
            GalaxyStar(0.87f, 0.88f, 1.5f, 0.30f, 1.2f, 1.1f, LabCyan),
            GalaxyStar(0.51f, 0.44f, 1.0f, 0.16f, 1.3f, 3.9f, LabTextPrimary)
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LabBgDeep,
                        LabBgSurface.copy(alpha = 0.78f),
                        LabBgDeep
                    )
                )
            )
    ) {
        // Subtle top-right & bottom-left calm nebula washes
        val topCenter = Offset(size.width * 0.86f, size.height * 0.10f)
        val topRadius = size.minDimension * 0.58f * driftPulse
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    LabCyan.copy(alpha = 0.08f),
                    LabViolet.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                center = topCenter,
                radius = topRadius
            ),
            center = topCenter,
            radius = topRadius
        )

        val bottomCenter = Offset(size.width * 0.14f, size.height * 0.86f)
        val bottomRadius = size.minDimension * 0.52f * (2.0f - driftPulse)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    LabViolet.copy(alpha = 0.07f),
                    LabEmerald.copy(alpha = 0.035f),
                    Color.Transparent
                ),
                center = bottomCenter,
                radius = bottomRadius
            ),
            center = bottomCenter,
            radius = bottomRadius
        )

        stars.forEach { star ->
            val twinkle = 0.55f + 0.45f * sin(twinklePhase * star.twinkleSpeed + star.phase)
            val center = Offset(size.width * star.xFraction, size.height * star.yFraction)
            val r = star.radiusDp.dp.toPx()
            val a = (star.baseAlpha * twinkle).coerceIn(0.04f, 0.5f)
            drawCircle(color = star.color.copy(alpha = a), radius = r, center = center)
            if (star.isCrossSparkle) {
                drawSparkleCross(center = center, armPx = r * 2.8f, color = star.color.copy(alpha = a * 0.85f))
            }
        }
    }
}

/**
 * Full-screen Galaxy + Orbital Molecular Launch Overlay for Irid lab:
 * - Deep cosmos radial nebula with rotating spiral galaxy arms & stardust
 * - Multi-depth twinkling starfield + cross sparkles + gentle shooting star streak
 * - 3 concentric electron & cosmic rings around central crest with spring reveal
 * - Unhurried ~2.95s showcase duration with instant tap-to-enter anytime
 */
@Composable
fun LabLaunchSplashOverlay(
    lang: AppLang,
    onDismiss: () -> Unit
) {
    val feedback = rememberLabFeedback()
    val emblemScale = remember { Animatable(0.62f) }
    val emblemAlpha = remember { Animatable(0f) }
    val galaxyReveal = remember { Animatable(0f) }
    val titleProgress = remember { Animatable(0f) }
    val filamentProgress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "launch_galaxy_ambient")
    val galaxyRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "galaxy_rotation"
    )
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val twinklePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_twinkle"
    )
    val meteorProgress by infinite.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meteor_progress"
    )

    val starfield = remember {
        listOf(
            GalaxyStar(0.09f, 0.12f, 1.8f, 0.72f, 1.1f, 0.3f, LabCyan, true),
            GalaxyStar(0.22f, 0.08f, 1.2f, 0.55f, 1.5f, 1.2f, LabTextPrimary),
            GalaxyStar(0.38f, 0.15f, 1.4f, 0.62f, 0.9f, 2.4f, LabViolet),
            GalaxyStar(0.56f, 0.07f, 1.1f, 0.48f, 1.7f, 3.1f, LabTextPrimary),
            GalaxyStar(0.71f, 0.13f, 2.0f, 0.78f, 1.0f, 0.8f, LabEmerald, true),
            GalaxyStar(0.88f, 0.10f, 1.3f, 0.58f, 1.3f, 4.2f, LabCyan),
            GalaxyStar(0.14f, 0.27f, 1.1f, 0.45f, 1.6f, 2.7f, LabBlue),
            GalaxyStar(0.84f, 0.26f, 1.6f, 0.65f, 1.2f, 5.0f, LabViolet, true),
            GalaxyStar(0.06f, 0.42f, 1.3f, 0.50f, 1.4f, 1.6f, LabTextPrimary),
            GalaxyStar(0.92f, 0.44f, 1.4f, 0.60f, 0.9f, 3.8f, LabCyan),
            GalaxyStar(0.16f, 0.60f, 1.7f, 0.66f, 1.1f, 4.9f, LabEmerald, true),
            GalaxyStar(0.82f, 0.62f, 1.2f, 0.52f, 1.5f, 0.4f, LabBlue),
            GalaxyStar(0.28f, 0.74f, 1.3f, 0.56f, 1.2f, 2.1f, LabViolet),
            GalaxyStar(0.69f, 0.73f, 1.8f, 0.70f, 1.0f, 3.3f, LabCyan, true),
            GalaxyStar(0.11f, 0.84f, 1.5f, 0.58f, 1.4f, 1.8f, LabCyan),
            GalaxyStar(0.45f, 0.88f, 1.1f, 0.46f, 1.6f, 5.4f, LabTextPrimary),
            GalaxyStar(0.89f, 0.85f, 1.6f, 0.64f, 1.1f, 2.9f, LabViolet),
            GalaxyStar(0.52f, 0.24f, 1.0f, 0.42f, 1.8f, 4.1f, LabTextPrimary),
            GalaxyStar(0.32f, 0.54f, 1.1f, 0.44f, 1.3f, 1.0f, LabBlue),
            GalaxyStar(0.67f, 0.52f, 1.2f, 0.48f, 1.5f, 3.7f, LabEmerald),
            GalaxyStar(0.24f, 0.91f, 1.4f, 0.54f, 1.0f, 0.9f, LabEmerald),
            GalaxyStar(0.75f, 0.92f, 1.2f, 0.48f, 1.4f, 2.5f, LabBlue)
        )
    }

    val spiralNodes = remember {
        buildList {
            val armColors = listOf(LabCyan, LabViolet, LabEmerald, LabBlue)
            for (arm in 0..2) {
                val baseDeg = arm * 120f
                for (step in 1..14) {
                    val t = step / 14f
                    add(
                        SpiralArmNode(
                            angleOffsetDeg = baseDeg + step * 16f,
                            radiusFraction = 0.14f + t * 0.46f,
                            sizeDp = (3.4f - t * 1.9f).coerceAtLeast(1.1f),
                            color = armColors[(arm + step) % armColors.size],
                            alpha = (0.55f * (1f - t * 0.58f)).coerceAtLeast(0.12f)
                        )
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        launch {
            galaxyReveal.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            emblemAlpha.animateTo(1f, animationSpec = tween(460))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
        }
        launch {
            delay(280)
            titleProgress.animateTo(1f, animationSpec = tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            filamentProgress.animateTo(1f, animationSpec = tween(2750, easing = FastOutSlowInEasing))
        }
        delay(2950)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LabBgDeep,
                        LabBgSurface,
                        LabBgDeep
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                feedback.tap()
                onDismiss()
            }
            .testTag("launch_splash_overlay")
    ) {
        // Galaxy nebula, spiral arms, twinkling stars, and shooting star streak
        Canvas(modifier = Modifier.fillMaxSize()) {
            val galaxyCenter = Offset(size.width * 0.5f, size.height * 0.43f)
            val nebulaRadius = size.minDimension * 0.68f * glowPulse
            val reveal = galaxyReveal.value

            // Outer violet-cobalt galactic halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LabCyan.copy(alpha = 0.22f * reveal),
                        LabViolet.copy(alpha = 0.14f * reveal),
                        LabBlue.copy(alpha = 0.06f * reveal),
                        Color.Transparent
                    ),
                    center = galaxyCenter,
                    radius = nebulaRadius
                ),
                center = galaxyCenter,
                radius = nebulaRadius
            )

            // Secondary emerald-cyan off-axis nebula cloud
            val cloudOffset = Offset(galaxyCenter.x - size.width * 0.18f, galaxyCenter.y + size.height * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LabEmerald.copy(alpha = 0.11f * reveal),
                        Color.Transparent
                    ),
                    center = cloudOffset,
                    radius = nebulaRadius * 0.62f
                ),
                center = cloudOffset,
                radius = nebulaRadius * 0.62f
            )

            // Rotating spiral galaxy dust arms
            val maxArmPx = size.minDimension * 0.54f
            rotate(degrees = galaxyRotation, pivot = galaxyCenter) {
                // Soft elliptical spiral bands
                for (band in 0..2) {
                    rotate(degrees = band * 120f, pivot = galaxyCenter) {
                        val bandPath = Path().apply {
                            moveTo(galaxyCenter.x, galaxyCenter.y)
                            cubicTo(
                                galaxyCenter.x + maxArmPx * 0.28f,
                                galaxyCenter.y - maxArmPx * 0.34f,
                                galaxyCenter.x + maxArmPx * 0.72f,
                                galaxyCenter.y - maxArmPx * 0.12f,
                                galaxyCenter.x + maxArmPx * 0.92f,
                                galaxyCenter.y + maxArmPx * 0.44f
                            )
                        }
                        drawPath(
                            path = bandPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    LabCyan.copy(alpha = 0.18f * reveal),
                                    LabViolet.copy(alpha = 0.10f * reveal),
                                    Color.Transparent
                                ),
                                start = galaxyCenter,
                                end = Offset(galaxyCenter.x + maxArmPx, galaxyCenter.y + maxArmPx * 0.5f)
                            ),
                            style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                spiralNodes.forEach { node ->
                    val rad = node.angleOffsetDeg * PI / 180.0
                    val dist = maxArmPx * node.radiusFraction * reveal
                    val pos = Offset(
                        x = galaxyCenter.x + (cos(rad) * dist).toFloat(),
                        y = galaxyCenter.y + (sin(rad) * dist).toFloat()
                    )
                    drawCircle(
                        color = node.color.copy(alpha = node.alpha * reveal),
                        radius = node.sizeDp.dp.toPx(),
                        center = pos
                    )
                }
            }

            // Multi-depth twinkling stars & sparkles
            starfield.forEach { star ->
                val twinkle = 0.42f + 0.58f * sin(twinklePhase * star.twinkleSpeed + star.phase)
                val pos = Offset(size.width * star.xFraction, size.height * star.yFraction)
                val r = star.radiusDp.dp.toPx()
                val alpha = (star.baseAlpha * twinkle * reveal).coerceIn(0.05f, 0.95f)
                drawCircle(color = star.color.copy(alpha = alpha * 0.3f), radius = r * 2.2f, center = pos)
                drawCircle(color = star.color.copy(alpha = alpha), radius = r, center = pos)
                if (star.isCrossSparkle) {
                    drawSparkleCross(
                        center = pos,
                        armPx = r * (2.6f + 1.2f * twinkle),
                        color = star.color.copy(alpha = alpha * 0.9f)
                    )
                }
            }

            // Gentle shooting star gliding across upper sky
            if (meteorProgress in 0f..1.1f) {
                val startX = size.width * (0.12f + meteorProgress * 0.78f)
                val startY = size.height * (0.12f + meteorProgress * 0.22f)
                val tailLen = 84.dp.toPx()
                val head = Offset(startX, startY)
                val tail = Offset(startX - tailLen, startY - tailLen * 0.28f)
                val meteorFade = (1f - kotlin.math.abs(meteorProgress - 0.5f) * 1.8f).coerceIn(0f, 1f)
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, LabCyan.copy(alpha = 0.78f * meteorFade * reveal)),
                        start = tail,
                        end = head
                    ),
                    start = tail,
                    end = head,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = LabTextPrimary.copy(alpha = 0.9f * meteorFade * reveal),
                    radius = 2.2.dp.toPx(),
                    center = head
                )
            }
        }

        // Center Orbital Crest & Title
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(216.dp)
                    .scale(emblemScale.value)
                    .alpha(emblemAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension * 0.46f
                    val midR = size.minDimension * 0.37f
                    val innerR = size.minDimension * 0.29f

                    // Outer cosmic ring
                    drawCircle(
                        color = LabBorderBright.copy(alpha = 0.42f),
                        radius = outerR,
                        center = c,
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    // Rotating cyan-emerald orbital arc
                    rotate(degrees = orbitAngle, pivot = c) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color.Transparent,
                                    LabCyan.copy(alpha = 0.90f),
                                    LabEmerald.copy(alpha = 0.70f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 155f,
                            useCenter = false,
                            topLeft = Offset(c.x - outerR, c.y - outerR),
                            size = Size(outerR * 2f, outerR * 2f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Counter-rotating violet-blue inner arc
                    rotate(degrees = -orbitAngle * 1.35f, pivot = c) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color.Transparent,
                                    LabViolet.copy(alpha = 0.85f),
                                    LabCyan.copy(alpha = 0.60f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 45f,
                            sweepAngle = 135f,
                            useCenter = false,
                            topLeft = Offset(c.x - midR, c.y - midR),
                            size = Size(midR * 2f, midR * 2f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Inner fine ring
                    drawCircle(
                        color = LabCyan.copy(alpha = 0.28f),
                        radius = innerR,
                        center = c,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Orbiting luminous particles
                    val rad1 = (orbitAngle * PI / 180.0)
                    val dot1 = Offset(
                        x = c.x + (cos(rad1) * outerR).toFloat(),
                        y = c.y + (sin(rad1) * outerR).toFloat()
                    )
                    drawCircle(color = LabCyan.copy(alpha = 0.34f), radius = 8.dp.toPx(), center = dot1)
                    drawCircle(color = LabCyan, radius = 3.6.dp.toPx(), center = dot1)

                    val rad2 = ((-orbitAngle * 1.35f + 135f) * PI / 180.0)
                    val dot2 = Offset(
                        x = c.x + (cos(rad2) * midR).toFloat(),
                        y = c.y + (sin(rad2) * midR).toFloat()
                    )
                    drawCircle(color = LabEmerald.copy(alpha = 0.32f), radius = 7.dp.toPx(), center = dot2)
                    drawCircle(color = LabEmerald, radius = 3.2.dp.toPx(), center = dot2)

                    val rad3 = ((orbitAngle * 0.8f + 240f) * PI / 180.0)
                    val dot3 = Offset(
                        x = c.x + (cos(rad3) * innerR).toFloat(),
                        y = c.y + (sin(rad3) * innerR).toFloat()
                    )
                    drawCircle(color = LabViolet.copy(alpha = 0.32f), radius = 6.dp.toPx(), center = dot3)
                    drawCircle(color = LabViolet, radius = 2.6.dp.toPx(), center = dot3)
                }

                // Central frosted glass medallion with app crest
                Box(
                    modifier = Modifier
                        .size(102.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(LabCard, LabBgSurface)
                            )
                        )
                        .border(1.4.dp, LabCyan.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_irid_lab_fg),
                        contentDescription = "Irid lab",
                        modifier = Modifier.size(76.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(titleProgress.value)
                    .padding(top = ((1f - titleProgress.value) * 14f).dp)
            ) {
                Text(
                    text = "Irid lab",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    ),
                    color = LabTextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tr(
                        lang,
                        "TRẠM NGHIÊN CỨU HÓA HỌC AI",
                        "AI CHEMISTRY WORKSTATION"
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.7.sp),
                    color = LabCyan,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr(
                        lang,
                        "PubChem • Phổ & Chuẩn độ • Gemini AI",
                        "PubChem • Spectra & Titration • Gemini AI"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.weight(1f))

            // Glowing cosmic progress filament + subtle tap hint
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(172.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(LabCard)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(filamentProgress.value.coerceIn(0.05f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(LabCyan, LabEmerald, LabViolet)
                                )
                            )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tr(lang, "Chạm bất kỳ để vào ngay", "Tap anywhere to enter"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LabTextMuted
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSparkleCross(center: Offset, armPx: Float, color: Color) {
    val stroke = 1.dp.toPx()
    drawLine(
        color = color,
        start = Offset(center.x - armPx, center.y),
        end = Offset(center.x + armPx, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - armPx),
        end = Offset(center.x, center.y + armPx),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
}

/**
 * Staggered spring entrance wrapper for cards and sections when entering a screen.
 */
@Composable
fun StaggeredEntranceBox(
    index: Int,
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val delayMs = (index * 55).coerceAtMost(320)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(durationMillis = 300, delayMillis = delayMs, easing = FastOutSlowInEasing)
        ) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { (it * 0.18f).toInt().coerceAtLeast(20) }
        )
    ) {
        content()
    }
}
