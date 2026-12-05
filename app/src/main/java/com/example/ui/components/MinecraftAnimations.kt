package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.MinecraftSkinModel
import com.example.ui.theme.CreeperDarkGreen
import com.example.ui.theme.CreeperGreen
import com.example.ui.theme.DiamondSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RedstoneTertiary
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ambient rising pixel particles for Minecraft forge atmosphere.
 */
@Composable
fun FloatingVoxelParticlesBackground(
    modifier: Modifier = Modifier,
    particleColor: Color = EmeraldPrimary
) {
    val transition = rememberInfiniteTransition(label = "voxel_particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    val seeds = remember {
        List(16) { idx ->
            Triple(
                (idx * 0.063f + 0.04f) % 0.96f,
                (idx * 0.17f) % 1f,
                if (idx % 3 == 0) 6f else 4f
            )
        }
    }

    Canvas(modifier = modifier) {
        seeds.forEachIndexed { idx, (xFrac, offsetFrac, baseSize) ->
            val progress = (phase + offsetFrac) % 1f
            val px = size.width * xFrac + sin(progress * 2f * PI.toFloat() + idx) * 8f
            val py = size.height * (1f - progress)
            val alpha = (sin(progress * PI.toFloat()) * 0.55f).coerceIn(0f, 0.55f)
            val blockSize = baseSize * density
            val color = if (idx % 4 == 0) GoldAccent else particleColor
            drawRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(px, py),
                size = Size(blockSize, blockSize)
            )
        }
    }
}

/**
 * Animated Minecraft voxel crafting forge indicator used during JAR inspection and Gemini AI porting.
 */
@Composable
fun VoxelCraftingForgeProgress(
    statusTitle: String,
    statusSubtitle: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "forge_progress")
    val bounce by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cube_bounce"
    )
    val spin by transition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cube_tilt"
    )
    val sparkPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anvil_sparks"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(modifier = Modifier.size(110.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val cubeSize = size.minDimension * 0.38f

                // Anvil base shadow glow
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = 0.16f + bounce * 0.12f),
                    radius = size.minDimension * 0.34f,
                    center = Offset(cx, cy + cubeSize * 0.45f)
                )

                // Floating emerald voxel cube
                val yOffset = -bounce * 12f * density
                rotate(degrees = spin, pivot = Offset(cx, cy + yOffset)) {
                    val left = cx - cubeSize / 2f
                    val top = cy - cubeSize / 2f + yOffset
                    drawRect(
                        color = EmeraldPrimary,
                        topLeft = Offset(left, top),
                        size = Size(cubeSize, cubeSize)
                    )
                    // Pixel inner grid highlight
                    val cell = cubeSize / 3f
                    drawRect(
                        color = Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(left + cell * 0.25f, top + cell * 0.25f),
                        size = Size(cell, cell)
                    )
                    drawRect(
                        color = DiamondSecondary.copy(alpha = 0.75f),
                        topLeft = Offset(left + cell, top + cell),
                        size = Size(cell, cell)
                    )
                }

                // Forge sparks bursting outward
                for (i in 0 until 8) {
                    val angle = (i * 45f) * (PI.toFloat() / 180f)
                    val dist = cubeSize * (0.65f + sparkPhase * 0.75f)
                    val sx = cx + cos(angle) * dist
                    val sy = cy + sin(angle) * dist - sparkPhase * 10f * density
                    val sparkSize = (4f * (1f - sparkPhase) + 1.5f) * density
                    val sparkColor = if (i % 2 == 0) GoldAccent else RedstoneTertiary
                    drawRect(
                        color = sparkColor.copy(alpha = (1f - sparkPhase).coerceIn(0f, 1f)),
                        topLeft = Offset(sx - sparkSize / 2f, sy - sparkSize / 2f),
                        size = Size(sparkSize, sparkSize)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class VoxelDebris(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val color: Color,
    val spinRate: Float
)

/**
 * Signature Minecraft Creeper Approach + Fuse Hiss + Pixel Explosion overlay
 * triggered whenever the user deletes a mod or skin history entry.
 */
@Composable
fun CreeperExplosionOverlay(
    targetTitle: String,
    onDetonated: () -> Unit,
    onCancelled: () -> Unit,
    onFinished: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var detonated by remember { mutableStateOf(false) }

    val debrisList = remember {
        val palette = listOf(
            CreeperGreen,
            CreeperDarkGreen,
            EmeraldPrimary,
            Color(0xFF4B5563),
            Color(0xFF1F2937),
            GoldAccent,
            RedstoneTertiary
        )
        List(36) { idx ->
            VoxelDebris(
                angleRad = (idx / 36f) * (2f * PI.toFloat()) + Random.nextFloat() * 0.25f,
                speed = 120f + Random.nextFloat() * 240f,
                sizeDp = 7f + Random.nextFloat() * 10f,
                color = palette[idx % palette.size],
                spinRate = (Random.nextFloat() - 0.5f) * 540f
            )
        }
    }

    LaunchedEffect(targetTitle) {
        detonated = false
        progress.snapTo(0f)
        // Phase 1: Approach (0.00 -> 0.42)
        progress.animateTo(
            targetValue = 0.42f,
            animationSpec = tween(durationMillis = 780, easing = LinearEasing)
        )
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        // Phase 2: Fuse hiss & swell (0.42 -> 0.70)
        progress.animateTo(
            targetValue = 0.70f,
            animationSpec = tween(durationMillis = 560, easing = FastOutLinearInEasing)
        )
        // Detonate!
        detonated = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onDetonated()
        // Phase 3: Boom shockwave & pixel debris (0.70 -> 1.00)
        progress.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 660, easing = FastOutSlowInEasing)
        )
        delay(60)
        onFinished()
    }

    val p = progress.value
    val statusText = when {
        p < 0.42f -> "Creeper mendekati \"$targetTitle\"..."
        p < 0.70f -> "Tsssss... Creeper siap meledak!"
        else -> "BOOM! Riwayat berhasil dihancurkan."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("creeper_explosion_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(260.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    if (p < 0.70f) {
                        // Ground shadow
                        val approachNorm = (p / 0.42f).coerceIn(0f, 1f)
                        val hissNorm = ((p - 0.42f) / 0.28f).coerceIn(0f, 1f)

                        val walkerScale = 0.42f + approachNorm * 0.72f + hissNorm * 0.28f
                        val walkBob = if (p < 0.42f) {
                            kotlin.math.abs(sin(approachNorm * 6f * PI.toFloat())) * 10f * density
                        } else {
                            sin(hissNorm * 28f * PI.toFloat()) * 4f * density
                        }
                        val legSwing = if (p < 0.42f) {
                            sin(approachNorm * 6f * PI.toFloat()) * 14f
                        } else {
                            0f
                        }
                        val shakeX = if (p >= 0.42f) {
                            sin(hissNorm * 38f * PI.toFloat()) * 6f * density
                        } else {
                            0f
                        }

                        // Flash white pulses during fuse hiss
                        val flashWhite = if (p >= 0.42f) {
                            ((sin(hissNorm * 7f * PI.toFloat()) + 1f) * 0.5f) * 0.85f
                        } else {
                            0f
                        }

                        // Danger circle on ground
                        drawCircle(
                            color = (if (p >= 0.42f) RedstoneTertiary else EmeraldPrimary)
                                .copy(alpha = 0.16f + hissNorm * 0.22f),
                            radius = size.minDimension * 0.28f * walkerScale,
                            center = Offset(cx, cy + 72f * density)
                        )

                        scale(scale = walkerScale, pivot = Offset(cx + shakeX, cy - walkBob)) {
                            drawPixelCreeper(
                                center = Offset(cx + shakeX, cy - walkBob),
                                unit = 7.5f * density,
                                legSwingDegrees = legSwing,
                                whiteFlashAlpha = flashWhite
                            )
                        }
                    } else {
                        // Phase 3: Explosion!
                        val boomNorm = ((p - 0.70f) / 0.30f).coerceIn(0f, 1f)

                        // Initial white screen burst
                        if (boomNorm < 0.25f) {
                            val burstAlpha = ((0.25f - boomNorm) / 0.25f) * 0.75f
                            drawCircle(
                                color = Color.White.copy(alpha = burstAlpha),
                                radius = size.maxDimension * (0.4f + boomNorm * 2.2f),
                                center = Offset(cx, cy)
                            )
                        }

                        // Expanding shockwave ring
                        drawCircle(
                            color = GoldAccent.copy(alpha = (1f - boomNorm) * 0.75f),
                            radius = size.minDimension * (0.14f + boomNorm * 0.65f),
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = (10f * (1f - boomNorm) + 2f) * density
                            )
                        )
                        drawCircle(
                            color = RedstoneTertiary.copy(alpha = (1f - boomNorm) * 0.45f),
                            radius = size.minDimension * (0.08f + boomNorm * 0.46f),
                            center = Offset(cx, cy)
                        )

                        // Flying voxel debris cubes with gravity
                        debrisList.forEach { d ->
                            val dist = d.speed * density * boomNorm
                            val gravityY = 110f * density * boomNorm * boomNorm
                            val px = cx + cos(d.angleRad) * dist
                            val py = cy + sin(d.angleRad) * dist + gravityY
                            val boxPx = d.sizeDp * density * (1f - boomNorm * 0.45f)
                            val alpha = (1f - boomNorm * 0.9f).coerceIn(0f, 1f)

                            rotate(degrees = d.spinRate * boomNorm, pivot = Offset(px, py)) {
                                drawRect(
                                    color = d.color.copy(alpha = alpha),
                                    topLeft = Offset(px - boxPx / 2f, py - boxPx / 2f),
                                    size = Size(boxPx, boxPx)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (p >= 0.42f && p < 0.70f) GoldAccent else Color.White,
                textAlign = TextAlign.Center
            )

            if (!detonated && p < 0.58f) {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onCancelled,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("cancel_creeper_button")
                ) {
                    Text("Batalkan Ledakan")
                }
            }
        }
    }
}

private fun DrawScope.drawPixelCreeper(
    center: Offset,
    unit: Float,
    legSwingDegrees: Float,
    whiteFlashAlpha: Float
) {
    val headW = unit * 8f
    val headH = unit * 8f
    val bodyW = unit * 6f
    val bodyH = unit * 9f
    val legW = unit * 2.8f
    val legH = unit * 4.5f

    val headLeft = center.x - headW / 2f
    val headTop = center.y - unit * 11f
    val bodyLeft = center.x - bodyW / 2f
    val bodyTop = headTop + headH

    // Legs (behind/below body)
    val legTop = bodyTop + bodyH - unit * 0.4f
    rotate(degrees = legSwingDegrees, pivot = Offset(center.x - bodyW * 0.25f, legTop)) {
        drawRect(
            color = CreeperDarkGreen,
            topLeft = Offset(bodyLeft - unit * 0.5f, legTop),
            size = Size(legW, legH)
        )
    }
    rotate(degrees = -legSwingDegrees, pivot = Offset(center.x + bodyW * 0.25f, legTop)) {
        drawRect(
            color = CreeperDarkGreen,
            topLeft = Offset(bodyLeft + bodyW - legW + unit * 0.5f, legTop),
            size = Size(legW, legH)
        )
    }

    // Body
    drawRect(
        color = CreeperGreen,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH)
    )
    // Mottled pixel texture on body
    drawRect(
        color = CreeperDarkGreen,
        topLeft = Offset(bodyLeft + unit, bodyTop + unit * 2f),
        size = Size(unit * 1.5f, unit * 2f)
    )
    drawRect(
        color = CreeperDarkGreen,
        topLeft = Offset(bodyLeft + unit * 3.5f, bodyTop + unit * 5f),
        size = Size(unit * 1.5f, unit * 2f)
    )

    // Head base
    drawRect(
        color = CreeperGreen,
        topLeft = Offset(headLeft, headTop),
        size = Size(headW, headH)
    )
    // Subtle pixel patches on head
    drawRect(
        color = CreeperDarkGreen.copy(alpha = 0.55f),
        topLeft = Offset(headLeft, headTop),
        size = Size(unit * 2f, unit)
    )
    drawRect(
        color = CreeperDarkGreen.copy(alpha = 0.55f),
        topLeft = Offset(headLeft + unit * 6f, headTop + unit),
        size = Size(unit * 2f, unit * 2f)
    )

    // Iconic Creeper Face (8x8 grid)
    val faceColor = Color(0xFF0B120C)
    // Left eye (1..2, 2..3)
    drawRect(faceColor, Offset(headLeft + unit * 1f, headTop + unit * 2f), Size(unit * 2f, unit * 2f))
    // Right eye (5..6, 2..3)
    drawRect(faceColor, Offset(headLeft + unit * 5f, headTop + unit * 2f), Size(unit * 2f, unit * 2f))
    // Nose bridge (3..4, 4..5)
    drawRect(faceColor, Offset(headLeft + unit * 3f, headTop + unit * 4f), Size(unit * 2f, unit * 2f))
    // Mouth left & right fangs (2, 5..7) & (5, 5..7)
    drawRect(faceColor, Offset(headLeft + unit * 2f, headTop + unit * 5f), Size(unit * 1f, unit * 2.5f))
    drawRect(faceColor, Offset(headLeft + unit * 5f, headTop + unit * 5f), Size(unit * 1f, unit * 2.5f))

    // White fuse flash overlay
    if (whiteFlashAlpha > 0.01f) {
        val flash = Color.White.copy(alpha = whiteFlashAlpha)
        drawRect(flash, Offset(headLeft, headTop), Size(headW, headH))
        drawRect(flash, Offset(bodyLeft, bodyTop), Size(bodyW, bodyH))
    }
}

/**
 * Renders crisp Front + Back 2D Minecraft character preview from a 64x64 Skin Bitmap.
 */
@Composable
fun MinecraftSkin2DPreview(
    bitmap: Bitmap,
    model: MinecraftSkinModel,
    showOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val armSrcWidth = if (model == MinecraftSkinModel.SLIM_ALEX) 3 else 4

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Front view
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(width = 80.dp, height = 160.dp)) {
                val u = size.width / 16f
                fun drawPart(sx: Int, sy: Int, sw: Int, sh: Int, dx: Float, dy: Float, dw: Float, dh: Float) {
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(sx, sy),
                        srcSize = IntSize(sw, sh),
                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                        dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None
                    )
                }
                // Head (8x8)
                drawPart(8, 8, 8, 8, 4f * u, 0f, 8f * u, 8f * u)
                // Torso (8x12)
                drawPart(20, 20, 8, 12, 4f * u, 8f * u, 8f * u, 12f * u)
                // Right Arm
                val armW = armSrcWidth.toFloat()
                val rightArmX = if (model == MinecraftSkinModel.SLIM_ALEX) 1f * u else 0f
                drawPart(44, 20, armSrcWidth, 12, rightArmX, 8f * u, armW * u, 12f * u)
                // Left Arm
                drawPart(36, 52, armSrcWidth, 12, 12f * u, 8f * u, armW * u, 12f * u)
                // Right Leg
                drawPart(4, 20, 4, 12, 4f * u, 20f * u, 4f * u, 12f * u)
                // Left Leg
                drawPart(20, 52, 4, 12, 8f * u, 20f * u, 4f * u, 12f * u)

                if (showOverlay) {
                    drawPart(40, 8, 8, 8, 4f * u, 0f, 8f * u, 8f * u)
                    drawPart(20, 36, 8, 12, 4f * u, 8f * u, 8f * u, 12f * u)
                    drawPart(44, 36, armSrcWidth, 12, rightArmX, 8f * u, armW * u, 12f * u)
                    drawPart(52, 52, armSrcWidth, 12, 12f * u, 8f * u, armW * u, 12f * u)
                    drawPart(4, 36, 4, 12, 4f * u, 20f * u, 4f * u, 12f * u)
                    drawPart(4, 52, 4, 12, 8f * u, 20f * u, 4f * u, 12f * u)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Depan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Back view
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(width = 80.dp, height = 160.dp)) {
                val u = size.width / 16f
                fun drawPart(sx: Int, sy: Int, sw: Int, sh: Int, dx: Float, dy: Float, dw: Float, dh: Float) {
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(sx, sy),
                        srcSize = IntSize(sw, sh),
                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                        dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None
                    )
                }
                val armW = armSrcWidth.toFloat()
                val leftArmBackSrcX = 40 + armSrcWidth
                val rightArmBackSrcX = 48 + armSrcWidth
                val leftArmDx = if (model == MinecraftSkinModel.SLIM_ALEX) 1f * u else 0f

                // Head Back
                drawPart(24, 8, 8, 8, 4f * u, 0f, 8f * u, 8f * u)
                // Torso Back
                drawPart(32, 20, 8, 12, 4f * u, 8f * u, 8f * u, 12f * u)
                // Left Arm Back (appears on left when viewed from back)
                drawPart(leftArmBackSrcX, 52, armSrcWidth, 12, leftArmDx, 8f * u, armW * u, 12f * u)
                // Right Arm Back
                drawPart(rightArmBackSrcX, 20, armSrcWidth, 12, 12f * u, 8f * u, armW * u, 12f * u)
                // Left Leg Back
                drawPart(28, 52, 4, 12, 4f * u, 20f * u, 4f * u, 12f * u)
                // Right Leg Back
                drawPart(12, 20, 4, 12, 8f * u, 20f * u, 4f * u, 12f * u)

                if (showOverlay) {
                    drawPart(56, 8, 8, 8, 4f * u, 0f, 8f * u, 8f * u)
                    drawPart(32, 36, 8, 12, 4f * u, 8f * u, 8f * u, 12f * u)
                    drawPart(leftArmBackSrcX + 16, 52, armSrcWidth, 12, leftArmDx, 8f * u, armW * u, 12f * u)
                    drawPart(rightArmBackSrcX, 36, armSrcWidth, 12, 12f * u, 8f * u, armW * u, 12f * u)
                    drawPart(12, 52, 4, 12, 4f * u, 20f * u, 4f * u, 12f * u)
                    drawPart(12, 36, 4, 12, 8f * u, 20f * u, 4f * u, 12f * u)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Belakang", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
