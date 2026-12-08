package com.example.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audio.LudoSoundEffects
import com.example.model.DiceSkin
import com.example.ui.theme.BoardIvory
import com.example.ui.theme.BoardIvoryLight
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoRedDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class CubeFaceSpec(
    val normal: Vec3,
    val uAxis: Vec3,
    val vAxis: Vec3,
    val pipValue: Int
)

private fun rotate3D(v: Vec3, rxRad: Float, ryRad: Float, rzRad: Float): Vec3 {
    // Rotate around X
    val cosX = cos(rxRad)
    val sinX = sin(rxRad)
    val y1 = v.y * cosX - v.z * sinX
    val z1 = v.y * sinX + v.z * cosX
    // Rotate around Y
    val cosY = cos(ryRad)
    val sinY = sin(ryRad)
    val x2 = v.x * cosY + z1 * sinY
    val z2 = -v.x * sinY + z1 * cosY
    // Rotate around Z
    val cosZ = cos(rzRad)
    val sinZ = sin(rzRad)
    val x3 = x2 * cosZ - y1 * sinZ
    val y3 = x2 * sinZ + y1 * cosZ
    return Vec3(x3, y3, z2)
}

@Composable
fun Dice3D(
    value: Int,
    isRolling: Boolean,
    isInteractive: Boolean,
    skinId: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onRollClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val haptics = LocalHapticFeedback.current
    val skin = DiceSkin.fromId(skinId)
    val clampedFinalValue = value.coerceIn(1, 6)

    var shownFace by remember(clampedFinalValue) { mutableIntStateOf(clampedFinalValue) }

    // Physics-driven true 3D cube rotation + parabolic vertical bounce
    val spinZ = remember { Animatable(0f) }
    val tiltX = remember { Animatable(12f) }
    val tiltY = remember { Animatable(-12f) }
    val bounceHeight = remember { Animatable(0f) }

    LaunchedEffect(isRolling, clampedFinalValue) {
        if (isRolling) {
            LudoSoundEffects.playDiceRoll(soundEnabled)
            launch {
                spinZ.snapTo(0f)
                spinZ.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 470, easing = CubicBezierEasing(0.22f, 0.9f, 0.35f, 1f))
                )
            }
            launch {
                tiltX.snapTo(12f)
                tiltX.animateTo(
                    targetValue = 372f,
                    animationSpec = tween(durationMillis = 470, easing = CubicBezierEasing(0.25f, 0.85f, 0.35f, 1f))
                )
            }
            launch {
                tiltY.snapTo(-12f)
                tiltY.animateTo(
                    targetValue = 348f,
                    animationSpec = tween(durationMillis = 470, easing = CubicBezierEasing(0.20f, 0.85f, 0.35f, 1f))
                )
            }
            launch {
                bounceHeight.snapTo(0f)
                bounceHeight.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 470
                        -16f at 140
                        -2f at 285
                        -7f at 380
                        0f at 470
                    }
                )
            }
            var tick = 0
            while (true) {
                shownFace = ((tick * 2 + 1) % 6) + 1
                tick++
                delay(75)
            }
        } else {
            if (spinZ.value > 0f) {
                LudoSoundEffects.playDiceLand(soundEnabled)
            }
            shownFace = clampedFinalValue
            spinZ.snapTo(0f)
            tiltX.animateTo(12f, spring(dampingRatio = 0.65f, stiffness = 500f))
            tiltY.animateTo(-12f, spring(dampingRatio = 0.65f, stiffness = 500f))
            bounceHeight.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 600f))
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isRolling -> 1.15f
            pressed && isInteractive -> 0.92f
            isInteractive -> 1.04f
            else -> 0.96f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "dice_scale"
    )

    val glowTransition = if (isInteractive && !isRolling) {
        rememberInfiniteTransition(label = "ready_pulse")
    } else null
    val readyGlow = glowTransition?.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "ready_glow"
    )?.value ?: 0.5f

    val (faceLight, faceDark, pipColor) = when (skin) {
        DiceSkin.EMERALD_CRYSTAL -> Triple(EmeraldBright, EmeraldDeep, GoldBright)
        DiceSkin.RUBY_IMPERIAL -> Triple(LudoRed, LudoRedDark, GoldBright)
        DiceSkin.IVORY_GOLD -> Triple(BoardIvoryLight, BoardIvory, GoldShadow)
    }

    Box(
        modifier = modifier
            .size(size + 20.dp)
            .minimumInteractiveComponentSize()
            .testTag("dice_roll_button")
            .shadow(if (pressed) 6.dp else 16.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    if (isInteractive) listOf(Color(0xFF7B571A), Color(0xFF2D1E07), Color(0xFF120C03))
                    else listOf(Color(0xFF2C2415), Color(0xFF14100A))
                )
            )
            .border(
                width = if (isInteractive) 3.2.dp else 2.dp,
                brush = Brush.linearGradient(
                    if (isInteractive) listOf(
                        Color.White.copy(alpha = 0.85f * readyGlow),
                        GoldBright.copy(alpha = readyGlow),
                        GoldPrimary,
                        GoldDeep,
                        GoldBright.copy(alpha = readyGlow)
                    )
                    else listOf(GoldDeep.copy(alpha = 0.45f), GoldShadow.copy(alpha = 0.45f))
                ),
                shape = CircleShape
            )
            .padding(4.dp)
            .border(
                width = 1.1.dp,
                color = if (isInteractive) GoldBright.copy(alpha = 0.65f) else Color(0x28FFFFFF),
                shape = CircleShape
            )
            .clickable(
                enabled = isInteractive && !isRolling,
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright)
            ) {
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onRollClick()
            }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f + bounceHeight.value
            val half = w * 0.285f
            val liftFactor = (-bounceHeight.value / 16f).coerceIn(0f, 1f)

            // Dynamic oval floor contact shadow reacting to physical bounce lift
            drawOval(
                color = Color.Black.copy(alpha = (0.48f - liftFactor * 0.22f).coerceIn(0.15f, 0.55f)),
                topLeft = Offset(cx - half * (1.08f - liftFactor * 0.14f), h * 0.62f + liftFactor * 5f),
                size = Size(half * 2.16f * (1f - liftFactor * 0.12f), half * 0.72f * (1f - liftFactor * 0.12f))
            )

            drawTrue3DCube(
                cx = cx,
                cy = cy,
                half = half,
                rxDeg = tiltX.value,
                ryDeg = tiltY.value,
                rzDeg = spinZ.value,
                frontPipValue = shownFace,
                faceLight = faceLight,
                faceDark = faceDark,
                pipColor = pipColor
            )
        }
    }
}

private fun DrawScope.drawTrue3DCube(
    cx: Float,
    cy: Float,
    half: Float,
    rxDeg: Float,
    ryDeg: Float,
    rzDeg: Float,
    frontPipValue: Int,
    faceLight: Color,
    faceDark: Color,
    pipColor: Color
) {
    val rx = Math.toRadians(rxDeg.toDouble()).toFloat()
    val ry = Math.toRadians(ryDeg.toDouble()).toFloat()
    val rz = Math.toRadians(rzDeg.toDouble()).toFloat()
    val fov = half * 7.2f

    fun project(p: Vec3): Offset {
        val factor = fov / (fov - p.z)
        return Offset(cx + p.x * factor, cy + p.y * factor)
    }

    val oppFront = 7 - frontPipValue
    val rightVal = ((frontPipValue % 6) + 1).let { if (it == oppFront) (it % 6) + 1 else it }
    val leftVal = 7 - rightVal
    val topVal = ((rightVal % 6) + 1).let { v ->
        if (v == frontPipValue || v == oppFront || v == rightVal || v == leftVal) {
            (1..6).first { it != frontPipValue && it != oppFront && it != rightVal && it != leftVal }
        } else v
    }
    val bottomVal = 7 - topVal

    val faces = listOf(
        CubeFaceSpec(Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), frontPipValue),
        CubeFaceSpec(Vec3(0f, 0f, -1f), Vec3(-1f, 0f, 0f), Vec3(0f, 1f, 0f), oppFront),
        CubeFaceSpec(Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), Vec3(0f, 1f, 0f), rightVal),
        CubeFaceSpec(Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 1f, 0f), leftVal),
        CubeFaceSpec(Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, 1f), topVal),
        CubeFaceSpec(Vec3(0f, 1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), bottomVal)
    )

    // Light vector from upper-left front
    val lx = -0.38f
    val ly = -0.45f
    val lz = 0.80f

    val visible = faces.mapNotNull { face ->
        val rotN = rotate3D(face.normal, rx, ry, rz)
        if (rotN.z <= 0.02f) return@mapNotNull null

        val rotU = rotate3D(face.uAxis, rx, ry, rz)
        val rotV = rotate3D(face.vAxis, rx, ry, rz)
        val center3D = Vec3(rotN.x * half, rotN.y * half, rotN.z * half)

        fun corner(su: Float, sv: Float): Vec3 = Vec3(
            center3D.x + (rotU.x * su + rotV.x * sv) * half,
            center3D.y + (rotU.y * su + rotV.y * sv) * half,
            center3D.z + (rotU.z * su + rotV.z * sv) * half
        )

        val c0 = corner(-1f, -1f)
        val c1 = corner(1f, -1f)
        val c2 = corner(1f, 1f)
        val c3 = corner(-1f, 1f)
        val avgZ = (c0.z + c1.z + c2.z + c3.z) * 0.25f
        val diffuse = (rotN.x * lx + rotN.y * ly + rotN.z * lz).coerceIn(0.18f, 1f)
        Triple(face, listOf(c0, c1, c2, c3), Triple(rotU, rotV, center3D) to (avgZ to diffuse))
    }.sortedBy { it.third.second.first }

    visible.forEach { (face, corners3D, basisAndShade) ->
        val (basis, shadePair) = basisAndShade
        val (rotU, rotV, center3D) = basis
        val diffuse = shadePair.second

        val pts = corners3D.map(::project)
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            lineTo(pts[1].x, pts[1].y)
            lineTo(pts[2].x, pts[2].y)
            lineTo(pts[3].x, pts[3].y)
            close()
        }

        val shadedTop = lerp(faceDark, faceLight, diffuse)
        val shadedBottom = lerp(Color(0xFF1A140B), faceDark, diffuse * 0.85f + 0.15f)
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(shadedTop, shadedBottom),
                start = pts[0],
                end = pts[2]
            )
        )
        // Specular diagonal glass sheen on well-lit faces
        if (diffuse > 0.65f) {
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.28f * diffuse), Color.Transparent),
                    start = pts[0],
                    end = Offset((pts[0].x + pts[2].x) * 0.55f, (pts[0].y + pts[2].y) * 0.55f)
                )
            )
        }
        // Machined gold chamfer rim around every visible cube face
        drawPath(
            path = path,
            brush = Brush.linearGradient(listOf(GoldBright, GoldPrimary, GoldShadow), pts[0], pts[2]),
            style = Stroke(width = (half * 0.14f).coerceAtLeast(1.8f), join = StrokeJoin.Round)
        )

        // Draw perspective-projected recessed pips onto this exact 3D cube face
        val pipR = (half * 0.20f).coerceAtLeast(2.2f)
        pipPositions(face.pipValue).forEach { (px, py) ->
            val uOff = (px - 0.5f) * 2f * half
            val vOff = (py - 0.5f) * 2f * half
            val pip3D = Vec3(
                center3D.x + rotU.x * uOff + rotV.x * vOff,
                center3D.y + rotU.y * uOff + rotV.y * vOff,
                center3D.z + rotU.z * uOff + rotV.z * vOff
            )
            val p2d = project(pip3D)
            val foreshorten = (diffuse * 0.45f + 0.55f).coerceIn(0.45f, 1f)
            val rxPip = pipR * foreshorten
            // Recessed pip rim shadow
            drawOval(
                color = Color(0x66000000),
                topLeft = Offset(p2d.x - rxPip * 1.12f, p2d.y - pipR * 0.92f),
                size = Size(rxPip * 2.24f, pipR * 2.1f)
            )
            // Raised metallic/enamel pip
            drawOval(
                brush = Brush.radialGradient(
                    listOf(Color.White, GoldBright, pipColor),
                    center = Offset(p2d.x - rxPip * 0.25f, p2d.y - pipR * 0.25f)
                ),
                topLeft = Offset(p2d.x - rxPip, p2d.y - pipR),
                size = Size(rxPip * 2f, pipR * 2f)
            )
        }
    }
}

private fun pipPositions(value: Int): List<Pair<Float, Float>> = when (value) {
    1 -> listOf(0.5f to 0.5f)
    2 -> listOf(0.29f to 0.29f, 0.71f to 0.71f)
    3 -> listOf(0.28f to 0.28f, 0.5f to 0.5f, 0.72f to 0.72f)
    4 -> listOf(0.29f to 0.29f, 0.71f to 0.29f, 0.29f to 0.71f, 0.71f to 0.71f)
    5 -> listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.5f to 0.5f, 0.28f to 0.72f, 0.72f to 0.72f)
    else -> listOf(
        0.29f to 0.25f, 0.71f to 0.25f,
        0.29f to 0.50f, 0.71f to 0.50f,
        0.29f to 0.75f, 0.71f to 0.75f
    )
}
