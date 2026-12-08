package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BoardIvory
import com.example.ui.theme.BoardIvoryLight
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DiamondBright
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.DiamondDeep
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

enum class Ultra3DGlyph {
    HOME,
    SOCIAL,
    STORE,
    TROPHY,
    PROFILE,
    GLOBE,
    BOT,
    GIFT,
    WHEEL,
    EVENTS,
    ROOM,
    DICE,
    SETTINGS,
    BELL,
    BACK,
    CLOSE,
    HELP,
    CHAT,
    SOUND_ON,
    SOUND_OFF,
    LOCK,
    UNLOCK,
    SHIELD,
    WALLET,
    COPY,
    ADD,
    SEND,
    BOLT,
    CROWN,
    STAR,
    CHECK,
    WARNING,
    EDIT,
    SAVE,
    SHARE,
    SWAP,
    REMOVE_USER,
    FLAG,
    EXIT,
    VISIBILITY_ON,
    VISIBILITY_OFF,
    ANALYTICS,
    SECURITY,
    AGPS_MIC,
    MIC_ON,
    MIC_OFF,
    SPEAKER_ON,
    SPEAKER_OFF,
    GAMEPAD
}

/**
 * Physical 3D metallic/glass button bezel for icon actions, preserving compact dimensions
 * while providing minimum 48dp accessibility touch target, layered lip depth, specular dome glare,
 * and tactile spring press depression.
 */
@Composable
fun Ultra3DIconBezel(
    glyph: Ultra3DGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    isCircle: Boolean = true,
    enabled: Boolean = true,
    topColor: Color = Color(0xFF1A3A59),
    bottomColor: Color = Color(0xFF0A1D32),
    lipColor: Color = Color(0xFF040D18),
    borderColor: Color = GoldPrimary.copy(alpha = 0.65f),
    accentColor: Color = GoldBright
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "bezel_press"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "bezel_scale"
    )
    val shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp)
    val mod = if (testTag != null) modifier.testTag(testTag) else modifier

    Box(
        modifier = mod
            .minimumInteractiveComponentSize()
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 12f * density
                rotationX = if (pressed && enabled) 8f else 0f
            }
            .semantics { this.contentDescription = contentDescription }
            .shadow(if (pressed) 3.dp else 8.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
    ) {
        // 3D base rim / thickness tray
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(lipColor)
        )
        // Raised sculpted face
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 2.dp)
                .offset(y = pressOffset)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .border(
                    width = 1.25.dp,
                    brush = Brush.verticalGradient(
                        listOf(GoldBright.copy(alpha = 0.75f), borderColor, Color(0x22000000))
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            // Top dome specular glare
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.22f),
                            0.46f to Color.White.copy(alpha = 0.04f),
                            0.48f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.16f)
                        )
                    )
            )
            Ultra3DIcon(
                glyph = glyph,
                accentColor = accentColor,
                modifier = Modifier.size(iconSize),
                animated = false
            )
        }
    }
}

/**
 * Custom-sculpted 3D Canvas icon renderer with directional rim lighting (-45 deg),
 * extruded back shadow walls, metallic/crystal PBR gradients, and specular glints.
 */
@Composable
fun Ultra3DIcon(
    glyph: Ultra3DGlyph,
    modifier: Modifier = Modifier,
    accentColor: Color = GoldBright,
    secondaryColor: Color = EmeraldBright,
    animated: Boolean = false
) {
    val glint = if (animated) {
        val transition = rememberInfiniteTransition(label = "icon_3d_glint")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glint_alpha"
        )
        value
    } else 0.72f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val depth = (w * 0.06f).coerceAtLeast(1.4f)
        val shadeDark = Color(0x99000000)

        when (glyph) {
            Ultra3DGlyph.HOME -> drawHome3D(w, h, cx, depth, accentColor, secondaryColor)
            Ultra3DGlyph.SOCIAL -> drawSocial3D(w, h, depth, accentColor, secondaryColor)
            Ultra3DGlyph.STORE -> drawStore3D(w, h, depth, accentColor, secondaryColor)
            Ultra3DGlyph.TROPHY -> drawTrophyMini3D(w, h, cx, depth, accentColor, glint)
            Ultra3DGlyph.PROFILE -> drawProfile3D(w, h, cx, depth, accentColor, secondaryColor)
            Ultra3DGlyph.GLOBE -> drawGlobe3D(w, h, cx, cy, depth, accentColor, glint)
            Ultra3DGlyph.BOT -> drawBot3D(w, h, cx, depth, accentColor, glint)
            Ultra3DGlyph.GIFT -> drawGift3D(w, h, cx, depth, accentColor)
            Ultra3DGlyph.WHEEL -> drawWheel3D(w, h, cx, cy, depth, accentColor)
            Ultra3DGlyph.EVENTS -> drawEvents3D(w, h, cx, depth, accentColor, glint)
            Ultra3DGlyph.ROOM -> drawRoom3D(w, h, cx, depth, accentColor)
            Ultra3DGlyph.DICE -> drawIsometricDice3D(w, h, cx, cy, accentColor)
            Ultra3DGlyph.SETTINGS -> drawGear3D(w, h, cx, cy, depth, accentColor)
            Ultra3DGlyph.BELL -> drawBell3D(w, h, cx, depth, accentColor, glint)
            Ultra3DGlyph.BACK -> drawArrowBack3D(w, h, depth, accentColor)
            Ultra3DGlyph.CLOSE -> drawClose3D(w, h, depth, accentColor)
            Ultra3DGlyph.HELP -> drawHelp3D(w, h, cx, cy, depth, accentColor)
            Ultra3DGlyph.CHAT -> drawChat3D(w, h, depth, accentColor, secondaryColor)
            Ultra3DGlyph.SOUND_ON -> drawSound3D(w, h, depth, accentColor, muted = false)
            Ultra3DGlyph.SOUND_OFF -> drawSound3D(w, h, depth, accentColor, muted = true)
            Ultra3DGlyph.LOCK -> drawLock3D(w, h, cx, depth, accentColor, locked = true)
            Ultra3DGlyph.UNLOCK -> drawLock3D(w, h, cx, depth, accentColor, locked = false)
            Ultra3DGlyph.SHIELD -> drawShield3D(w, h, cx, depth, accentColor, secondaryColor)
            Ultra3DGlyph.WALLET -> drawWallet3D(w, h, depth, accentColor)
            Ultra3DGlyph.COPY -> drawCopy3D(w, h, depth, accentColor)
            Ultra3DGlyph.ADD -> drawPlus3D(w, h, cx, cy, depth, accentColor)
            Ultra3DGlyph.SEND -> drawSend3D(w, h, depth, accentColor)
            Ultra3DGlyph.BOLT -> drawBolt3D(w, h, depth, accentColor)
            Ultra3DGlyph.CROWN -> drawCrown3D(w, h, cx, depth, accentColor, glint)
            Ultra3DGlyph.STAR -> drawFacetedStar3D(cx, cy, w * 0.44f, accentColor, GoldShadow)
            Ultra3DGlyph.CHECK -> drawCheck3D(w, h, depth, accentColor)
            Ultra3DGlyph.WARNING -> drawWarning3D(w, h, cx, depth, accentColor)
            Ultra3DGlyph.EDIT -> drawEdit3D(w, h, depth, accentColor)
            Ultra3DGlyph.SAVE -> drawSave3D(w, h, depth, accentColor)
            Ultra3DGlyph.SHARE -> drawShare3D(w, h, depth, accentColor)
            Ultra3DGlyph.SWAP -> drawSwap3D(w, h, depth, accentColor)
            Ultra3DGlyph.REMOVE_USER -> drawRemoveUser3D(w, h, depth, accentColor)
            Ultra3DGlyph.FLAG -> drawFlag3D(w, h, depth, accentColor)
            Ultra3DGlyph.EXIT -> drawExit3D(w, h, depth, accentColor)
            Ultra3DGlyph.VISIBILITY_ON -> drawVisibility3D(w, h, cx, cy, depth, accentColor, visible = true)
            Ultra3DGlyph.VISIBILITY_OFF -> drawVisibility3D(w, h, cx, cy, depth, accentColor, visible = false)
            Ultra3DGlyph.ANALYTICS -> drawAnalytics3D(w, h, depth, accentColor, secondaryColor)
            Ultra3DGlyph.SECURITY -> drawShield3D(w, h, cx, depth, DiamondBright, SapphirePrimary)
            Ultra3DGlyph.AGPS_MIC -> drawAgpsDualMic3D(w, h, cx, cy, accentColor, secondaryColor, glint)
            Ultra3DGlyph.MIC_ON -> drawMic3D(w, h, cx, accentColor, muted = false)
            Ultra3DGlyph.MIC_OFF -> drawMic3D(w, h, cx, accentColor, muted = true)
            Ultra3DGlyph.SPEAKER_ON -> drawSound3D(w, h, depth, accentColor, muted = false)
            Ultra3DGlyph.SPEAKER_OFF -> drawSound3D(w, h, depth, accentColor, muted = true)
            Ultra3DGlyph.GAMEPAD -> drawGamepad3D(w, h, cx, cy, accentColor, secondaryColor)
        }
        // Subtle unused reference guard
        if (shadeDark == Color.Transparent) drawCircle(shadeDark, 0f)
    }
}

@Composable
fun GoogleG3DCrest(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        val r = size.minDimension * 0.45f
        // Ground contact shadow
        drawCircle(
            color = Color(0x33000000),
            radius = r * 1.04f,
            center = Offset(c.x, c.y + r * 0.12f)
        )
        // Outer white glossy ceramic medallion
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, Color(0xFFE9EEF5), Color(0xFFC8D3E0)),
                center = Offset(c.x - r * 0.25f, c.y - r * 0.25f),
                radius = r * 1.4f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFFB4C0CF),
            radius = r,
            center = c,
            style = Stroke(width = r * 0.08f)
        )
        // Sculpted 4-color Google G ring with 3D specular glaze
        val ringRadius = r * 0.64f
        val strokeW = r * 0.34f
        val arcTopLeft = Offset(c.x - ringRadius, c.y - ringRadius)
        val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
        drawArc(Color(0xFFEA4335), -145f, 105f, false, arcTopLeft, arcSize, style = Stroke(strokeW, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), 145f, 72f, false, arcTopLeft, arcSize, style = Stroke(strokeW, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), 42f, 106f, false, arcTopLeft, arcSize, style = Stroke(strokeW, cap = StrokeCap.Butt))
        drawArc(Color(0xFF4285F4), -12f, 58f, false, arcTopLeft, arcSize, style = Stroke(strokeW, cap = StrokeCap.Butt))
        // Crossbar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(c.x, c.y),
            end = Offset(c.x + ringRadius + strokeW * 0.32f, c.y),
            strokeWidth = strokeW * 0.92f,
            cap = StrokeCap.Round
        )
        // Top-left glass specular dome highlight
        drawArc(
            color = Color.White.copy(alpha = 0.55f),
            startAngle = 205f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.72f, c.y - r * 0.72f),
            size = Size(r * 1.44f, r * 1.44f),
            style = Stroke(width = r * 0.14f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawHome3D(w: Float, h: Float, cx: Float, d: Float, light: Color, accent: Color) {
    // Ground ambient shadow
    drawOval(Color(0x66000000), Offset(w * 0.16f, h * 0.80f), Size(w * 0.68f, h * 0.14f))
    // Extruded back house shadow
    drawRoundRect(
        color = Color(0x99000000),
        topLeft = Offset(w * 0.21f + d * 0.7f, h * 0.43f + d),
        size = Size(w * 0.58f, h * 0.41f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // House front wall with volumetric gradient
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, GoldDeep)),
        topLeft = Offset(w * 0.21f, h * 0.42f),
        size = Size(w * 0.58f, h * 0.41f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Glowing recessed arched doorway
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(accent, EmeraldDeep)),
        topLeft = Offset(cx - w * 0.11f, h * 0.56f),
        size = Size(w * 0.22f, h * 0.27f),
        cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
    )
    // Extruded pitched roof shadow + roof body
    val roofShadow = Path().apply {
        moveTo(cx, h * 0.13f + d)
        lineTo(w * 0.90f, h * 0.48f + d)
        lineTo(w * 0.10f, h * 0.48f + d)
        close()
    }
    drawPath(roofShadow, Color(0xAA000000))
    val roof = Path().apply {
        moveTo(cx, h * 0.12f)
        lineTo(w * 0.90f, h * 0.46f)
        lineTo(w * 0.77f, h * 0.49f)
        lineTo(cx, h * 0.24f)
        lineTo(w * 0.23f, h * 0.49f)
        lineTo(w * 0.10f, h * 0.46f)
        close()
    }
    drawPath(roof, Brush.linearGradient(listOf(Color.White, light, GoldDeep)))
}

private fun DrawScope.drawSocial3D(w: Float, h: Float, d: Float, light: Color, secondary: Color) {
    // Back secondary player bust
    val c2 = Offset(w * 0.67f, h * 0.34f)
    drawCircle(Color(0x88000000), w * 0.15f, Offset(c2.x + d * 0.4f, c2.y + d))
    drawCircle(Brush.radialGradient(listOf(secondary, EmeraldDeep), Offset(c2.x - w * 0.04f, c2.y - w * 0.04f)), w * 0.15f, c2)
    drawArc(
        brush = Brush.verticalGradient(listOf(secondary, EmeraldDeep)),
        startAngle = 180f, sweepAngle = 180f, useCenter = true,
        topLeft = Offset(w * 0.44f, h * 0.52f), size = Size(w * 0.44f, h * 0.44f)
    )
    // Primary foreground player bust
    val c1 = Offset(w * 0.38f, h * 0.36f)
    drawCircle(Color(0x99000000), w * 0.18f, Offset(c1.x + d * 0.5f, c1.y + d))
    drawCircle(Brush.radialGradient(listOf(Color.White, light, GoldDeep), Offset(c1.x - w * 0.05f, c1.y - w * 0.05f)), w * 0.18f, c1)
    drawArc(
        color = Color(0x77000000), startAngle = 180f, sweepAngle = 180f, useCenter = true,
        topLeft = Offset(w * 0.12f, h * 0.56f + d), size = Size(w * 0.52f, h * 0.50f)
    )
    drawArc(
        brush = Brush.verticalGradient(listOf(light, GoldDeep)),
        startAngle = 180f, sweepAngle = 180f, useCenter = true,
        topLeft = Offset(w * 0.12f, h * 0.54f), size = Size(w * 0.52f, h * 0.50f)
    )
}

private fun DrawScope.drawStore3D(w: Float, h: Float, d: Float, light: Color, accent: Color) {
    // Store base shadow + extruded shop body
    drawRoundRect(Color(0x88000000), Offset(w * 0.16f + d * 0.5f, h * 0.42f + d), Size(w * 0.68f, h * 0.44f), CornerRadius(w * 0.08f, w * 0.08f))
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.16f, h * 0.42f), Size(w * 0.68f, h * 0.44f), CornerRadius(w * 0.08f, w * 0.08f))
    // Glowing shop window
    drawRoundRect(Brush.verticalGradient(listOf(DiamondBright, DiamondDeep)), Offset(w * 0.25f, h * 0.54f), Size(w * 0.50f, h * 0.22f), CornerRadius(w * 0.05f, w * 0.05f))
    // 3D scalloped striped awning
    val awning = Path().apply {
        moveTo(w * 0.18f, h * 0.18f)
        lineTo(w * 0.82f, h * 0.18f)
        lineTo(w * 0.90f, h * 0.42f)
        lineTo(w * 0.10f, h * 0.42f)
        close()
    }
    drawPath(awning, Brush.verticalGradient(listOf(accent, EmeraldDeep)))
    for (i in 0..3) {
        val sx = w * (0.14f + i * 0.19f)
        drawOval(
            brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), light)),
            topLeft = Offset(sx, h * 0.34f),
            size = Size(w * 0.16f, h * 0.14f)
        )
    }
}

private fun DrawScope.drawTrophyMini3D(w: Float, h: Float, cx: Float, d: Float, light: Color, glint: Float) {
    // Pedestal base
    drawRoundRect(Color(0x99000000), Offset(cx - w * 0.26f, h * 0.74f + d), Size(w * 0.52f, h * 0.14f), CornerRadius(6f, 6f))
    drawRoundRect(Brush.verticalGradient(listOf(GoldPrimary, Color(0xFF4A2C0A))), Offset(cx - w * 0.26f, h * 0.74f), Size(w * 0.52f, h * 0.14f), CornerRadius(6f, 6f))
    // Stem
    drawRect(Brush.horizontalGradient(listOf(light, GoldDeep)), Offset(cx - w * 0.07f, h * 0.56f), Size(w * 0.14f, h * 0.19f))
    // Handles
    drawArc(light, 90f, 180f, false, Offset(w * 0.14f, h * 0.20f), Size(w * 0.22f, h * 0.28f), style = Stroke(w * 0.07f))
    drawArc(GoldDeep, -90f, 180f, false, Offset(w * 0.64f, h * 0.20f), Size(w * 0.22f, h * 0.28f), style = Stroke(w * 0.07f))
    // Cup chalice
    val cup = Path().apply {
        moveTo(w * 0.24f, h * 0.14f)
        lineTo(w * 0.76f, h * 0.14f)
        quadraticTo(w * 0.72f, h * 0.56f, cx, h * 0.60f)
        quadraticTo(w * 0.28f, h * 0.56f, w * 0.24f, h * 0.14f)
        close()
    }
    drawPath(cup, Brush.linearGradient(listOf(Color.White, light, GoldDeep)))
    // Specular streak
    drawLine(Color.White.copy(alpha = 0.65f * glint), Offset(w * 0.36f, h * 0.20f), Offset(w * 0.42f, h * 0.48f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
}

private fun DrawScope.drawProfile3D(w: Float, h: Float, cx: Float, d: Float, light: Color, accent: Color) {
    drawCircle(Color(0x88000000), w * 0.20f, Offset(cx + d * 0.4f, h * 0.32f + d))
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White, light, GoldDeep), Offset(cx - w * 0.06f, h * 0.26f)),
        radius = w * 0.20f,
        center = Offset(cx, h * 0.32f)
    )
    drawArc(Color(0x88000000), 180f, 180f, true, Offset(w * 0.15f, h * 0.56f + d), Size(w * 0.70f, h * 0.54f))
    drawArc(
        brush = Brush.verticalGradient(listOf(accent, EmeraldDeep)),
        startAngle = 180f, sweepAngle = 180f, useCenter = true,
        topLeft = Offset(w * 0.15f, h * 0.54f), size = Size(w * 0.70f, h * 0.54f)
    )
    drawArc(
        color = light, startAngle = 185f, sweepAngle = 170f, useCenter = false,
        topLeft = Offset(w * 0.15f, h * 0.54f), size = Size(w * 0.70f, h * 0.54f), style = Stroke(w * 0.05f)
    )
}

private fun DrawScope.drawGlobe3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color, glint: Float) {
    val r = w * 0.42f
    drawCircle(Color(0x77000000), r, Offset(cx + d * 0.5f, cy + d))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(DiamondBright, SapphirePrimary, SapphireDeep, Color(0xFF061634)),
            center = Offset(cx - r * 0.32f, cy - r * 0.32f),
            radius = r * 1.6f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    // Golden meridian rings
    drawOval(light.copy(alpha = 0.85f), Offset(cx - r * 0.48f, cy - r), Size(r * 0.96f, r * 2f), style = Stroke(w * 0.04f))
    drawLine(light.copy(alpha = 0.8f), Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = w * 0.04f)
    drawOval(light.copy(alpha = 0.45f), Offset(cx - r * 0.85f, cy - r * 0.44f), Size(r * 1.7f, r * 0.88f), style = Stroke(w * 0.03f))
    // Outer ring bezel
    drawCircle(Brush.linearGradient(listOf(Color.White, light, GoldDeep)), r, Offset(cx, cy), style = Stroke(w * 0.05f))
    // Glossy atmosphere highlight
    drawCircle(Color.White.copy(alpha = 0.65f * glint), r * 0.22f, Offset(cx - r * 0.36f, cy - r * 0.36f))
}

private fun DrawScope.drawBot3D(w: Float, h: Float, cx: Float, d: Float, light: Color, glint: Float) {
    // Antenna
    drawLine(light, Offset(cx, h * 0.24f), Offset(cx, h * 0.11f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
    drawCircle(Brush.radialGradient(listOf(Color.White, EmeraldBright, EmeraldDeep)), w * 0.09f, Offset(cx, h * 0.10f))
    // Side ear pods
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.07f, h * 0.42f), Size(w * 0.12f, h * 0.26f), CornerRadius(6f, 6f))
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.81f, h * 0.42f), Size(w * 0.12f, h * 0.26f), CornerRadius(6f, 6f))
    // Extruded metallic helmet
    drawRoundRect(Color(0x99000000), Offset(w * 0.16f + d * 0.4f, h * 0.25f + d), Size(w * 0.68f, h * 0.58f), CornerRadius(w * 0.18f, w * 0.18f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFE2ECF8), Color(0xFF8CA4C4), Color(0xFF3E5673))),
        topLeft = Offset(w * 0.16f, h * 0.24f),
        size = Size(w * 0.68f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
    )
    // Recessed obsidian visor
    drawRoundRect(Color(0xFF071321), Offset(w * 0.24f, h * 0.38f), Size(w * 0.52f, h * 0.26f), CornerRadius(w * 0.10f, w * 0.10f))
    // Glowing diamond cyan visor eyes
    drawCircle(DiamondBright.copy(alpha = glint), w * 0.075f, Offset(w * 0.38f, h * 0.51f))
    drawCircle(DiamondBright.copy(alpha = glint), w * 0.075f, Offset(w * 0.62f, h * 0.51f))
    // Mouth grill
    drawLine(GoldPrimary, Offset(w * 0.36f, h * 0.72f), Offset(w * 0.64f, h * 0.72f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
}

private fun DrawScope.drawGift3D(w: Float, h: Float, cx: Float, d: Float, light: Color) {
    // Box shadow + lower emerald chest
    drawRoundRect(Color(0x88000000), Offset(w * 0.15f + d * 0.4f, h * 0.42f + d), Size(w * 0.70f, h * 0.46f), CornerRadius(w * 0.08f, w * 0.08f))
    drawRoundRect(Brush.verticalGradient(listOf(EmeraldPrimary, EmeraldDeep)), Offset(w * 0.15f, h * 0.42f), Size(w * 0.70f, h * 0.46f), CornerRadius(w * 0.08f, w * 0.08f))
    // Lid
    drawRoundRect(Brush.verticalGradient(listOf(EmeraldBright, EmeraldPrimary)), Offset(w * 0.10f, h * 0.28f), Size(w * 0.80f, h * 0.19f), CornerRadius(w * 0.07f, w * 0.07f))
    // Vertical gold ribbon
    drawRect(Brush.horizontalGradient(listOf(GoldBright, light, GoldDeep)), Offset(cx - w * 0.08f, h * 0.28f), Size(w * 0.16f, h * 0.60f))
    // Top sculpted ribbon bow loops
    drawOval(Brush.linearGradient(listOf(Color.White, light)), Offset(cx - w * 0.26f, h * 0.11f), Size(w * 0.24f, h * 0.18f), style = Stroke(w * 0.06f))
    drawOval(Brush.linearGradient(listOf(light, GoldDeep)), Offset(cx + w * 0.02f, h * 0.11f), Size(w * 0.24f, h * 0.18f), style = Stroke(w * 0.06f))
}

private fun DrawScope.drawWheel3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color) {
    val r = w * 0.42f
    drawCircle(Color(0x88000000), r, Offset(cx + d * 0.4f, cy + d))
    val colors = listOf(LudoRed, LudoYellow, LudoGreen, DiamondCyan, LudoBlue, GoldPrimary)
    colors.forEachIndexed { idx, col ->
        drawArc(
            color = col,
            startAngle = idx * 60f - 90f,
            sweepAngle = 60f,
            useCenter = true,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f)
        )
    }
    drawCircle(Brush.linearGradient(listOf(Color.White, light, GoldDeep)), r, Offset(cx, cy), style = Stroke(w * 0.08f))
    // Center metallic hub
    drawCircle(Brush.radialGradient(listOf(Color.White, light, GoldShadow)), r * 0.28f, Offset(cx, cy))
    // Top pointer gem
    val ptr = Path().apply {
        moveTo(cx, h * 0.20f)
        lineTo(cx - w * 0.11f, h * 0.04f)
        lineTo(cx + w * 0.11f, h * 0.04f)
        close()
    }
    drawPath(ptr, Brush.verticalGradient(listOf(Color.White, light)))
}

private fun DrawScope.drawEvents3D(w: Float, h: Float, cx: Float, d: Float, light: Color, glint: Float) {
    drawRoundRect(Color(0x88000000), Offset(w * 0.14f + d * 0.4f, h * 0.18f + d), Size(w * 0.72f, h * 0.70f), CornerRadius(w * 0.12f, w * 0.12f))
    drawRoundRect(Brush.verticalGradient(listOf(SapphirePrimary, SapphireDeep)), Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.70f), CornerRadius(w * 0.12f, w * 0.12f))
    // Top header band
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.22f), CornerRadius(w * 0.10f, w * 0.10f))
    // Binding rings
    drawRoundRect(Color.White, Offset(w * 0.30f, h * 0.09f), Size(w * 0.08f, h * 0.15f), CornerRadius(4f, 4f))
    drawRoundRect(Color.White, Offset(w * 0.62f, h * 0.09f), Size(w * 0.08f, h * 0.15f), CornerRadius(4f, 4f))
    // Sculpted center star
    drawFacetedStar3D(cx, h * 0.62f, w * 0.21f, light.copy(alpha = glint), GoldShadow)
}

private fun DrawScope.drawRoom3D(w: Float, h: Float, cx: Float, d: Float, light: Color) {
    drawRoundRect(Color(0x88000000), Offset(w * 0.16f + d * 0.4f, h * 0.12f + d), Size(w * 0.68f, h * 0.76f), CornerRadius(w * 0.16f, w * 0.16f))
    // Outer brass doorway arch
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.16f, h * 0.12f), Size(w * 0.68f, h * 0.76f), CornerRadius(w * 0.16f, w * 0.16f))
    // Recessed open door panel
    drawRoundRect(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)), Offset(w * 0.26f, h * 0.21f), Size(w * 0.48f, h * 0.64f), CornerRadius(w * 0.11f, w * 0.11f))
    // Door handle jewel
    drawCircle(Color.White, w * 0.06f, Offset(cx + w * 0.13f, h * 0.54f))
}

private fun DrawScope.drawIsometricDice3D(w: Float, h: Float, cx: Float, cy: Float, light: Color) {
    val r = w * 0.40f
    // Isometric top face
    val top = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r * 0.86f, cy - r * 0.48f)
        lineTo(cx, cy)
        lineTo(cx - r * 0.86f, cy - r * 0.48f)
        close()
    }
    // Left face
    val left = Path().apply {
        moveTo(cx - r * 0.86f, cy - r * 0.48f)
        lineTo(cx, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r * 0.86f, cy + r * 0.48f)
        close()
    }
    // Right face
    val right = Path().apply {
        moveTo(cx + r * 0.86f, cy - r * 0.48f)
        lineTo(cx, cy)
        lineTo(cx, cy + r)
        lineTo(cx + r * 0.86f, cy + r * 0.48f)
        close()
    }
    drawPath(top, Brush.linearGradient(listOf(Color.White, BoardIvoryLight)))
    drawPath(left, Brush.linearGradient(listOf(BoardIvory, GoldPrimary)))
    drawPath(right, Brush.linearGradient(listOf(GoldPrimary, GoldShadow)))
    drawPath(top, light, style = Stroke(w * 0.03f, join = StrokeJoin.Round))
    drawPath(left, GoldDeep, style = Stroke(w * 0.03f, join = StrokeJoin.Round))
    drawPath(right, GoldShadow, style = Stroke(w * 0.03f, join = StrokeJoin.Round))
    // Top center pip & side pips
    drawCircle(GoldShadow, r * 0.13f, Offset(cx, cy - r * 0.48f))
    drawCircle(Color(0xFF3E2605), r * 0.11f, Offset(cx - r * 0.42f, cy + r * 0.18f))
    drawCircle(Color.White, r * 0.10f, Offset(cx + r * 0.42f, cy + r * 0.04f))
    drawCircle(Color.White, r * 0.10f, Offset(cx + r * 0.42f, cy + r * 0.42f))
}

private fun DrawScope.drawGear3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color) {
    val outer = w * 0.42f
    val inner = w * 0.28f
    drawCircle(Color(0x88000000), outer * 0.86f, Offset(cx + d * 0.4f, cy + d))
    for (i in 0 until 8) {
        rotate(i * 45f, Offset(cx, cy)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White, light, GoldDeep)),
                topLeft = Offset(cx - w * 0.09f, cy - outer),
                size = Size(w * 0.18f, outer * 2f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
    drawCircle(Brush.radialGradient(listOf(Color.White, light, GoldDeep), Offset(cx - w * 0.08f, cy - w * 0.08f)), inner, Offset(cx, cy))
    drawCircle(BgAbyss, w * 0.13f, Offset(cx, cy))
    drawCircle(GoldShadow, w * 0.13f, Offset(cx, cy), style = Stroke(w * 0.035f))
}

private fun DrawScope.drawBell3D(w: Float, h: Float, cx: Float, d: Float, light: Color, glint: Float) {
    drawCircle(Brush.radialGradient(listOf(GoldBright, GoldShadow)), w * 0.10f, Offset(cx, h * 0.84f))
    val bellShadow = Path().apply {
        moveTo(cx, h * 0.13f + d)
        cubicTo(w * 0.78f, h * 0.16f + d, w * 0.74f, h * 0.56f + d, w * 0.86f, h * 0.74f + d)
        lineTo(w * 0.14f, h * 0.74f + d)
        cubicTo(w * 0.26f, h * 0.56f + d, w * 0.22f, h * 0.16f + d, cx, h * 0.13f + d)
        close()
    }
    drawPath(bellShadow, Color(0x88000000))
    val bell = Path().apply {
        moveTo(cx, h * 0.12f)
        cubicTo(w * 0.78f, h * 0.15f, w * 0.74f, h * 0.56f, w * 0.86f, h * 0.73f)
        lineTo(w * 0.14f, h * 0.73f)
        cubicTo(w * 0.26f, h * 0.56f, w * 0.22f, h * 0.15f, cx, h * 0.12f)
        close()
    }
    drawPath(bell, Brush.linearGradient(listOf(Color.White, light, GoldDeep)))
    drawLine(Color.White.copy(alpha = 0.75f * glint), Offset(cx - w * 0.14f, h * 0.24f), Offset(cx - w * 0.20f, h * 0.58f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
}

private fun DrawScope.drawArrowBack3D(w: Float, h: Float, d: Float, light: Color) {
    val sw = w * 0.15f
    drawLine(Color(0x88000000), Offset(w * 0.78f, h * 0.50f + d), Offset(w * 0.22f, h * 0.50f + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Color(0x88000000), Offset(w * 0.48f, h * 0.22f + d), Offset(w * 0.20f, h * 0.50f + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.78f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.verticalGradient(listOf(Color.White, light)), Offset(w * 0.48f, h * 0.22f), Offset(w * 0.20f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.20f, h * 0.50f), Offset(w * 0.48f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawClose3D(w: Float, h: Float, d: Float, light: Color) {
    val sw = w * 0.15f
    drawLine(Color(0x88000000), Offset(w * 0.24f, h * 0.24f + d), Offset(w * 0.76f, h * 0.76f + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Color(0x88000000), Offset(w * 0.76f, h * 0.24f + d), Offset(w * 0.24f, h * 0.76f + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawHelp3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color) {
    val sw = w * 0.14f
    val arc = Path().apply {
        moveTo(cx - w * 0.18f, h * 0.34f)
        cubicTo(cx - w * 0.18f, h * 0.14f, cx + w * 0.22f, h * 0.14f, cx + w * 0.20f, h * 0.36f)
        cubicTo(cx + w * 0.18f, h * 0.48f, cx, h * 0.50f, cx, h * 0.62f)
    }
    drawPath(arc, Color(0x88000000), style = Stroke(sw, cap = StrokeCap.Round))
    drawPath(arc, Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), style = Stroke(sw, cap = StrokeCap.Round))
    drawCircle(Brush.radialGradient(listOf(Color.White, light)), w * 0.085f, Offset(cx, h * 0.79f))
    if (d < 0f && cy < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawChat3D(w: Float, h: Float, d: Float, light: Color, accent: Color) {
    drawRoundRect(Color(0x88000000), Offset(w * 0.12f + d * 0.4f, h * 0.18f + d), Size(w * 0.76f, h * 0.54f), CornerRadius(w * 0.18f, w * 0.18f))
    val tail = Path().apply {
        moveTo(w * 0.26f, h * 0.68f)
        lineTo(w * 0.20f, h * 0.86f)
        lineTo(w * 0.44f, h * 0.70f)
        close()
    }
    drawPath(tail, GoldDeep)
    drawRoundRect(Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.54f), CornerRadius(w * 0.18f, w * 0.18f))
    listOf(0.34f, 0.50f, 0.66f).forEach { px ->
        drawCircle(accent, w * 0.06f, Offset(w * px, h * 0.45f))
    }
}

private fun DrawScope.drawSound3D(w: Float, h: Float, d: Float, light: Color, muted: Boolean) {
    val horn = Path().apply {
        moveTo(w * 0.14f, h * 0.38f)
        lineTo(w * 0.32f, h * 0.38f)
        lineTo(w * 0.54f, h * 0.18f)
        lineTo(w * 0.54f, h * 0.82f)
        lineTo(w * 0.32f, h * 0.62f)
        lineTo(w * 0.14f, h * 0.62f)
        close()
    }
    drawPath(horn, Brush.verticalGradient(listOf(Color.White, light, GoldDeep)))
    if (!muted) {
        drawArc(EmeraldBright, -42f, 84f, false, Offset(w * 0.46f, h * 0.28f), Size(w * 0.26f, h * 0.44f), style = Stroke(w * 0.08f, cap = StrokeCap.Round))
        drawArc(EmeraldPrimary, -52f, 104f, false, Offset(w * 0.52f, h * 0.18f), Size(w * 0.36f, h * 0.64f), style = Stroke(w * 0.08f, cap = StrokeCap.Round))
    } else {
        drawLine(DangerRed, Offset(w * 0.62f, h * 0.34f), Offset(w * 0.86f, h * 0.66f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
        drawLine(DangerRed, Offset(w * 0.86f, h * 0.34f), Offset(w * 0.62f, h * 0.66f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
    }
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawLock3D(w: Float, h: Float, cx: Float, d: Float, light: Color, locked: Boolean) {
    val shackleStartY = if (locked) h * 0.14f else h * 0.08f
    drawArc(
        brush = Brush.linearGradient(listOf(Color.White, Color(0xFFB4C5D8))),
        startAngle = 180f,
        sweepAngle = if (locked) 180f else 145f,
        useCenter = false,
        topLeft = Offset(cx - w * 0.22f, shackleStartY),
        size = Size(w * 0.44f, h * 0.44f),
        style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
    )
    drawRoundRect(Color(0x88000000), Offset(w * 0.20f + d * 0.4f, h * 0.42f + d), Size(w * 0.60f, h * 0.46f), CornerRadius(w * 0.10f, w * 0.10f))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.20f, h * 0.42f), Size(w * 0.60f, h * 0.46f), CornerRadius(w * 0.10f, w * 0.10f))
    drawCircle(BgAbyss, w * 0.075f, Offset(cx, h * 0.61f))
    drawLine(BgAbyss, Offset(cx, h * 0.62f), Offset(cx, h * 0.76f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
}

private fun DrawScope.drawShield3D(w: Float, h: Float, cx: Float, d: Float, light: Color, inner: Color) {
    val shield = Path().apply {
        moveTo(cx, h * 0.08f)
        lineTo(w * 0.84f, h * 0.20f)
        quadraticTo(w * 0.82f, h * 0.64f, cx, h * 0.90f)
        quadraticTo(w * 0.18f, h * 0.64f, w * 0.16f, h * 0.20f)
        close()
    }
    drawPath(shield, Brush.verticalGradient(listOf(inner, EmeraldDeep)))
    drawPath(shield, Brush.linearGradient(listOf(Color.White, light, GoldDeep)), style = Stroke(w * 0.09f))
    drawCheck3D(w * 0.85f, h * 0.92f, d, Color.White)
}

private fun DrawScope.drawWallet3D(w: Float, h: Float, d: Float, light: Color) {
    drawRoundRect(Color(0x88000000), Offset(w * 0.12f + d * 0.4f, h * 0.22f + d), Size(w * 0.76f, h * 0.58f), CornerRadius(w * 0.12f, w * 0.12f))
    drawRoundRect(Brush.verticalGradient(listOf(light, GoldDeep)), Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.58f), CornerRadius(w * 0.12f, w * 0.12f))
    drawRoundRect(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)), Offset(w * 0.52f, h * 0.42f), Size(w * 0.38f, h * 0.20f), CornerRadius(w * 0.08f, w * 0.08f))
    drawCircle(Color.White, w * 0.055f, Offset(w * 0.64f, h * 0.52f))
}

private fun DrawScope.drawCopy3D(w: Float, h: Float, d: Float, light: Color) {
    drawRoundRect(GoldDeep, Offset(w * 0.14f, h * 0.12f), Size(w * 0.52f, h * 0.60f), CornerRadius(w * 0.09f, w * 0.09f))
    drawRoundRect(Color(0x88000000), Offset(w * 0.34f + d * 0.4f, h * 0.28f + d), Size(w * 0.52f, h * 0.60f), CornerRadius(w * 0.09f, w * 0.09f))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White, light)), Offset(w * 0.34f, h * 0.28f), Size(w * 0.52f, h * 0.60f), CornerRadius(w * 0.09f, w * 0.09f))
}

private fun DrawScope.drawPlus3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color) {
    val sw = w * 0.18f
    drawLine(Color(0x88000000), Offset(cx, h * 0.18f + d), Offset(cx, h * 0.82f + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Color(0x88000000), Offset(w * 0.18f, cy + d), Offset(w * 0.82f, cy + d), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.verticalGradient(listOf(Color.White, light)), Offset(cx, h * 0.18f), Offset(cx, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.horizontalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.18f, cy), Offset(w * 0.82f, cy), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawSend3D(w: Float, h: Float, d: Float, light: Color) {
    val jet = Path().apply {
        moveTo(w * 0.14f, h * 0.20f)
        lineTo(w * 0.90f, h * 0.50f)
        lineTo(w * 0.14f, h * 0.80f)
        lineTo(w * 0.30f, h * 0.50f)
        close()
    }
    drawPath(jet, Brush.linearGradient(listOf(Color.White, light, GoldDeep)))
    drawLine(GoldShadow, Offset(w * 0.30f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = w * 0.04f)
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawBolt3D(w: Float, h: Float, d: Float, light: Color) {
    val bolt = Path().apply {
        moveTo(w * 0.58f, h * 0.08f)
        lineTo(w * 0.22f, h * 0.54f)
        lineTo(w * 0.48f, h * 0.54f)
        lineTo(w * 0.40f, h * 0.92f)
        lineTo(w * 0.78f, h * 0.44f)
        lineTo(w * 0.52f, h * 0.44f)
        close()
    }
    drawPath(bolt, Brush.linearGradient(listOf(Color.White, light, GoldDeep)))
    drawPath(bolt, GoldShadow, style = Stroke(w * 0.03f, join = StrokeJoin.Round))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawCrown3D(w: Float, h: Float, cx: Float, d: Float, light: Color, glint: Float) {
    val crown = Path().apply {
        moveTo(w * 0.12f, h * 0.76f)
        lineTo(w * 0.10f, h * 0.30f)
        lineTo(w * 0.32f, h * 0.50f)
        lineTo(cx, h * 0.20f)
        lineTo(w * 0.68f, h * 0.50f)
        lineTo(w * 0.90f, h * 0.30f)
        lineTo(w * 0.88f, h * 0.76f)
        close()
    }
    drawPath(crown, Brush.verticalGradient(listOf(Color.White, light, GoldDeep)))
    drawRoundRect(GoldShadow, Offset(w * 0.12f, h * 0.70f), Size(w * 0.76f, h * 0.12f), CornerRadius(4f, 4f))
    drawCircle(LudoRed, w * 0.055f, Offset(cx, h * 0.22f))
    drawCircle(DiamondBright.copy(alpha = glint), w * 0.045f, Offset(w * 0.10f, h * 0.30f))
    drawCircle(DiamondBright.copy(alpha = glint), w * 0.045f, Offset(w * 0.90f, h * 0.30f))
    if (d < 0f) drawCircle(light, 0f)
}

fun DrawScope.drawFacetedStar3D(
    cx: Float,
    cy: Float,
    radius: Float,
    light: Color,
    dark: Color
) {
    val inner = radius * 0.43f
    val center = Offset(cx, cy)
    val pts = Array(10) { i ->
        val r = if (i % 2 == 0) radius else inner
        val rad = Math.toRadians((-90 + i * 36).toDouble())
        Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
    }
    for (i in 0 until 10) {
        val next = (i + 1) % 10
        val tri = Path().apply {
            moveTo(center.x, center.y)
            lineTo(pts[i].x, pts[i].y)
            lineTo(pts[next].x, pts[next].y)
            close()
        }
        val facetColor = if (i % 2 == 0) Color.White.copy(alpha = 0.92f) else if (i < 5) light else dark
        drawPath(tri, facetColor)
    }
}

private fun DrawScope.drawCheck3D(w: Float, h: Float, d: Float, light: Color) {
    val sw = w * 0.16f
    drawLine(Color(0x66000000), Offset(w * 0.22f, h * 0.54f + d * 0.8f), Offset(w * 0.44f, h * 0.76f + d * 0.8f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(Color.White, light)), Offset(w * 0.22f, h * 0.54f), Offset(w * 0.44f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(Color.White, light)), Offset(w * 0.44f, h * 0.76f), Offset(w * 0.82f, h * 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawWarning3D(w: Float, h: Float, cx: Float, d: Float, light: Color) {
    val tri = Path().apply {
        moveTo(cx, h * 0.12f)
        lineTo(w * 0.90f, h * 0.84f)
        lineTo(w * 0.10f, h * 0.84f)
        close()
    }
    drawPath(tri, Brush.verticalGradient(listOf(Color.White, light, GoldDeep)))
    drawLine(BgAbyss, Offset(cx, h * 0.36f), Offset(cx, h * 0.58f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
    drawCircle(BgAbyss, w * 0.055f, Offset(cx, h * 0.72f))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawEdit3D(w: Float, h: Float, d: Float, light: Color) {
    rotate(-40f, Offset(w * 0.5f, h * 0.5f)) {
        drawRoundRect(Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.18f, h * 0.40f), Size(w * 0.56f, h * 0.20f), CornerRadius(4f, 4f))
        val tip = Path().apply {
            moveTo(w * 0.74f, h * 0.40f)
            lineTo(w * 0.90f, h * 0.50f)
            lineTo(w * 0.74f, h * 0.60f)
            close()
        }
        drawPath(tip, GoldShadow)
    }
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawSave3D(w: Float, h: Float, d: Float, light: Color) {
    drawRoundRect(Brush.verticalGradient(listOf(EmeraldBright, EmeraldDeep)), Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f), CornerRadius(w * 0.10f, w * 0.10f))
    drawRect(Color.White, Offset(w * 0.28f, h * 0.16f), Size(w * 0.44f, h * 0.22f))
    drawRoundRect(light, Offset(w * 0.26f, h * 0.50f), Size(w * 0.48f, h * 0.28f), CornerRadius(4f, 4f))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawShare3D(w: Float, h: Float, d: Float, light: Color) {
    drawLine(light, Offset(w * 0.26f, h * 0.50f), Offset(w * 0.72f, h * 0.24f), strokeWidth = w * 0.08f)
    drawLine(GoldDeep, Offset(w * 0.26f, h * 0.50f), Offset(w * 0.72f, h * 0.76f), strokeWidth = w * 0.08f)
    drawCircle(Brush.radialGradient(listOf(Color.White, light)), w * 0.13f, Offset(w * 0.24f, h * 0.50f))
    drawCircle(Brush.radialGradient(listOf(Color.White, EmeraldBright)), w * 0.13f, Offset(w * 0.74f, h * 0.24f))
    drawCircle(Brush.radialGradient(listOf(Color.White, DiamondBright)), w * 0.13f, Offset(w * 0.74f, h * 0.76f))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawSwap3D(w: Float, h: Float, d: Float, light: Color) {
    val sw = w * 0.12f
    drawLine(Brush.horizontalGradient(listOf(Color.White, light)), Offset(w * 0.18f, h * 0.34f), Offset(w * 0.80f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(light, Offset(w * 0.64f, h * 0.18f), Offset(w * 0.82f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(Brush.horizontalGradient(listOf(EmeraldBright, EmeraldPrimary)), Offset(w * 0.82f, h * 0.66f), Offset(w * 0.20f, h * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(EmeraldBright, Offset(w * 0.36f, h * 0.82f), Offset(w * 0.18f, h * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawRemoveUser3D(w: Float, h: Float, d: Float, light: Color) {
    drawCircle(Brush.radialGradient(listOf(Color.White, light)), w * 0.16f, Offset(w * 0.38f, h * 0.34f))
    drawArc(light, 180f, 180f, true, Offset(w * 0.12f, h * 0.54f), Size(w * 0.52f, h * 0.44f))
    drawLine(DangerRed, Offset(w * 0.68f, h * 0.48f), Offset(w * 0.90f, h * 0.48f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawFlag3D(w: Float, h: Float, d: Float, light: Color) {
    drawLine(Color.White, Offset(w * 0.24f, h * 0.16f), Offset(w * 0.24f, h * 0.86f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    val flag = Path().apply {
        moveTo(w * 0.26f, h * 0.18f)
        quadraticTo(w * 0.56f, h * 0.10f, w * 0.84f, h * 0.26f)
        lineTo(w * 0.80f, h * 0.54f)
        quadraticTo(w * 0.52f, h * 0.42f, w * 0.26f, h * 0.50f)
        close()
    }
    drawPath(flag, Brush.linearGradient(listOf(light, DangerRed)))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawExit3D(w: Float, h: Float, d: Float, light: Color) {
    drawRoundRect(GoldDeep, Offset(w * 0.16f, h * 0.16f), Size(w * 0.44f, h * 0.68f), CornerRadius(6f, 6f), style = Stroke(w * 0.09f))
    drawLine(Brush.horizontalGradient(listOf(Color.White, light)), Offset(w * 0.44f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
    drawLine(light, Offset(w * 0.70f, h * 0.32f), Offset(w * 0.88f, h * 0.50f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
    drawLine(light, Offset(w * 0.70f, h * 0.68f), Offset(w * 0.88f, h * 0.50f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawVisibility3D(w: Float, h: Float, cx: Float, cy: Float, d: Float, light: Color, visible: Boolean) {
    drawOval(Brush.verticalGradient(listOf(Color.White, TextSecondary)), Offset(w * 0.10f, h * 0.28f), Size(w * 0.80f, h * 0.44f), style = Stroke(w * 0.08f))
    drawCircle(Brush.radialGradient(listOf(DiamondBright, SapphirePrimary)), w * 0.15f, Offset(cx, cy))
    drawCircle(Color.White, w * 0.055f, Offset(cx - w * 0.04f, cy - w * 0.04f))
    if (!visible) {
        drawLine(light, Offset(w * 0.16f, h * 0.16f), Offset(w * 0.84f, h * 0.84f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
    }
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawAnalytics3D(w: Float, h: Float, d: Float, light: Color, accent: Color) {
    drawRoundRect(Brush.verticalGradient(listOf(SapphireBright, SapphireDeep)), Offset(w * 0.14f, h * 0.50f), Size(w * 0.18f, h * 0.36f), CornerRadius(4f, 4f))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White, light, GoldDeep)), Offset(w * 0.41f, h * 0.22f), Size(w * 0.18f, h * 0.64f), CornerRadius(4f, 4f))
    drawRoundRect(Brush.verticalGradient(listOf(accent, EmeraldDeep)), Offset(w * 0.68f, h * 0.36f), Size(w * 0.18f, h * 0.50f), CornerRadius(4f, 4f))
    if (d < 0f) drawCircle(light, 0f)
}

private fun DrawScope.drawAgpsDualMic3D(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    light: Color,
    accent: Color,
    glint: Float
) {
    val r = size.minDimension * 0.46f
    // Luminous cosmic dark-blue sphere backdrop with cyan halo
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF1D4ED8), Color(0xFF0A1F4E), Color(0xFF050E26)),
            center = Offset(cx - r * 0.15f, cy - r * 0.2f),
            radius = r * 1.35f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    drawCircle(
        brush = Brush.sweepGradient(listOf(DiamondBright.copy(alpha = 0.85f * glint), SapphireBright, GoldBright.copy(alpha = 0.7f), DiamondBright)),
        radius = r * 0.96f,
        center = Offset(cx, cy),
        style = Stroke(width = w * 0.065f)
    )
    // Left microphone (smaller blue-white studio mic)
    val lx = w * 0.35f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White, DiamondBright, SapphirePrimary)),
        topLeft = Offset(lx - w * 0.09f, h * 0.27f),
        size = Size(w * 0.18f, h * 0.28f),
        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
    )
    drawArc(
        color = Color.White.copy(alpha = 0.9f),
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(lx - w * 0.14f, h * 0.36f),
        size = Size(w * 0.28f, h * 0.25f),
        style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
    )
    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(lx, h * 0.61f),
        end = Offset(lx, h * 0.74f),
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = light,
        start = Offset(lx - w * 0.10f, h * 0.74f),
        end = Offset(lx + w * 0.10f, h * 0.74f),
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round
    )

    // Right microphone (larger foreground 3D mic)
    val rx = w * 0.65f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White, light, accent)),
        topLeft = Offset(rx - w * 0.10f, h * 0.24f),
        size = Size(w * 0.20f, h * 0.31f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
    )
    drawArc(
        color = Color.White,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(rx - w * 0.16f, h * 0.35f),
        size = Size(w * 0.32f, h * 0.27f),
        style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
    )
    drawLine(
        color = Color.White,
        start = Offset(rx, h * 0.62f),
        end = Offset(rx, h * 0.76f),
        strokeWidth = w * 0.06f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White,
        start = Offset(rx - w * 0.11f, h * 0.76f),
        end = Offset(rx + w * 0.11f, h * 0.76f),
        strokeWidth = w * 0.06f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawMic3D(w: Float, h: Float, cx: Float, light: Color, muted: Boolean) {
    val capBrush = if (muted) {
        Brush.verticalGradient(listOf(Color(0xFFFCA5A5), DangerRed, Color(0xFF991B1B)))
    } else {
        Brush.verticalGradient(listOf(Color.White, light, DiamondCyan))
    }
    drawRoundRect(
        brush = capBrush,
        topLeft = Offset(cx - w * 0.14f, h * 0.14f),
        size = Size(w * 0.28f, h * 0.42f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )
    drawArc(
        color = if (muted) DangerRed else Color.White,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - w * 0.25f, h * 0.28f),
        size = Size(w * 0.50f, h * 0.38f),
        style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
    )
    drawLine(
        color = if (muted) DangerRed else Color.White,
        start = Offset(cx, h * 0.66f),
        end = Offset(cx, h * 0.84f),
        strokeWidth = w * 0.08f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = if (muted) DangerRed else Color.White,
        start = Offset(cx - w * 0.18f, h * 0.84f),
        end = Offset(cx + w * 0.18f, h * 0.84f),
        strokeWidth = w * 0.08f,
        cap = StrokeCap.Round
    )
    if (muted) {
        drawLine(
            color = Color.White,
            start = Offset(w * 0.16f, h * 0.18f),
            end = Offset(w * 0.84f, h * 0.86f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawGamepad3D(w: Float, h: Float, cx: Float, cy: Float, light: Color, accent: Color) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White, light, SapphirePrimary)),
        topLeft = Offset(w * 0.12f, h * 0.28f),
        size = Size(w * 0.76f, h * 0.44f),
        cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
    )
    // D-pad on left
    drawLine(BgAbyss, Offset(w * 0.30f, h * 0.40f), Offset(w * 0.30f, h * 0.60f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
    drawLine(BgAbyss, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.38f, h * 0.50f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
    // Action buttons on right
    drawCircle(LudoRed, w * 0.055f, Offset(w * 0.72f, h * 0.42f))
    drawCircle(accent, w * 0.055f, Offset(w * 0.64f, h * 0.54f))
    drawCircle(GoldBright, w * 0.055f, Offset(w * 0.78f, h * 0.54f))
    if (cx < 0f && cy < 0f) drawCircle(light, 0f)
}
