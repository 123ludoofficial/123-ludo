package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.BgEmeraldDeep
import com.example.ui.theme.BgEmeraldNight
import com.example.ui.theme.BoardIvory
import com.example.ui.theme.BoardIvoryLight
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
import com.example.ui.theme.LudoBlueDark
import com.example.ui.theme.LudoBlueLight
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoGreenDark
import com.example.ui.theme.LudoGreenLight
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoRedDark
import com.example.ui.theme.LudoRedLight
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.LudoYellowDark
import com.example.ui.theme.LudoYellowLight
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RoyalBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BgAbyss, BgDeepSapphire, BgEmeraldNight, BgEmeraldDeep)
                )
            )
            .drawWithCache {
                val step = size.width / 5f
                val strokeColor = Color(0x0DFFE066)
                val gridStroke = Stroke(width = 1.2f)
                val combinedDiamonds = Path().apply {
                    for (row in 0..10) {
                        for (col in 0..5) {
                            val cx = col * step + if (row % 2 == 0) 0f else step / 2f
                            val cy = row * step
                            val r = step * 0.34f
                            moveTo(cx, cy - r)
                            lineTo(cx + r, cy)
                            lineTo(cx, cy + r)
                            lineTo(cx - r, cy)
                            close()
                        }
                    }
                }
                val spotlightCenter = Offset(size.width * 0.5f, size.height * 0.16f)
                val spotlightRadius = size.width * 0.8f
                val spotlightBrush = Brush.radialGradient(
                    colors = listOf(Color(0x2B2563EB), Color.Transparent),
                    center = spotlightCenter,
                    radius = spotlightRadius
                )
                onDrawBehind {
                    drawPath(combinedDiamonds, color = strokeColor, style = gridStroke)
                    drawCircle(
                        brush = spotlightBrush,
                        center = spotlightCenter,
                        radius = spotlightRadius
                    )
                }
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = GoldPrimary.copy(alpha = 0.42f),
    backgroundBrush: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xE014334F), SurfaceGlass, Color(0xEC071828))
    ),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "card_press_scale"
    )
    val clickMod = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
    } else Modifier

    Box(
        modifier = modifier
            .graphicsLayer {
                if (onClick != null) {
                    scaleX = scale
                    scaleY = scale
                    cameraDistance = 16f * density
                    rotationX = if (pressed) 2.2f else 0f
                }
            }
            .shadow(if (pressed) 4.dp else 12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF040D16))
            .padding(bottom = 2.5.dp)
            .clip(shape)
            .background(backgroundBrush)
            .border(
                width = 1.25.dp,
                brush = Brush.verticalGradient(
                    listOf(GoldBright.copy(alpha = 0.65f), borderColor, Color(0x1EFFFFFF))
                ),
                shape = shape
            )
            .then(clickMod)
    ) {
        // Inner top glass caustic refraction edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.11f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun Dimensional3DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dimensional_button",
    enabled: Boolean = true,
    topColor: Color = EmeraldBright,
    bottomColor: Color = EmeraldDeep,
    lipColor: Color = Color(0xFF024833),
    borderColor: Color = GoldBright.copy(alpha = 0.7f),
    textColor: Color = TextPrimary,
    height: Dp = 54.dp,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 3.5.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "btn_press"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.5f

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(height + 4.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 14f * density
                rotationX = if (pressed && enabled) 4.5f else 0f
            }
            .testTag(testTag)
            .shadow(if (pressed) 3.dp else 10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
    ) {
        // Physical 3D extruded bevel tray
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .align(Alignment.BottomCenter)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(lipColor.copy(alpha = alpha), Color(0xFF020810).copy(alpha = alpha))
                    )
                )
        )
        // Main tactile keycap face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = lipOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(topColor.copy(alpha = alpha), bottomColor.copy(alpha = alpha))
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.68f * alpha), borderColor.copy(alpha = alpha), borderColor.copy(alpha = 0.25f * alpha))
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            // Glossy top-half specular dome glare
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height * 0.48f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (enabled) 0.28f else 0.08f), Color.Transparent)
                        )
                    )
            )
            // Bottom subtle rim shadow inside cap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height * 0.16f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f))
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CurrencyPill(
    amount: Int,
    isDiamond: Boolean,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val animatedAmount by animateIntAsState(
        targetValue = amount,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pill_amount"
    )
    var prevAmount by remember { mutableIntStateOf(amount) }
    var celebrateShimmer by remember { mutableStateOf(false) }
    val bumpScale = remember { Animatable(1f) }
    LaunchedEffect(amount) {
        if (amount > prevAmount) {
            celebrateShimmer = true
            bumpScale.snapTo(1.13f)
            bumpScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 360f))
            delay(1300L)
            celebrateShimmer = false
        }
        prevAmount = amount
    }

    val formatted = remember(animatedAmount) {
        NumberFormat.getNumberInstance(Locale.US).format(animatedAmount)
    }
    val borderColor = if (isDiamond) DiamondBright.copy(alpha = 0.78f) else GoldPrimary.copy(alpha = 0.85f)
    val plusTop = if (isDiamond) DiamondBright else EmeraldBright
    val plusBottom = if (isDiamond) DiamondDeep else EmeraldDeep

    Surface(
        modifier = modifier
            .height(34.dp)
            .graphicsLayer {
                scaleX = bumpScale.value
                scaleY = bumpScale.value
            }
            .testTag(testTag)
            .clickable(onClick = onAddClick),
        shape = RoundedCornerShape(50),
        color = Color(0xE807192A),
        border = BorderStroke(
            1.3.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), borderColor, Color(0x33000000)))
        ),
        shadowElevation = 8.dp
    ) {
        Box {
            // Glossy top capsule reflection
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)))
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 5.dp, end = 4.dp)
            ) {
                if (isDiamond) {
                    DiamondGlyph(Modifier.size(19.dp), animate = celebrateShimmer)
                } else {
                    CoinGlyph(Modifier.size(19.dp), animate = celebrateShimmer)
                }
                Spacer(Modifier.width(5.dp))
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(plusTop, plusBottom)))
                        .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = if (isDiamond) "Add Diamonds" else "Add Coins",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CoinGlyph(
    modifier: Modifier = Modifier,
    animate: Boolean = false
) {
    val rotY: Float
    val glint: Float
    if (animate) {
        val transition = rememberInfiniteTransition(label = "coin_spin")
        val animRot by transition.animateFloat(
            initialValue = -22f,
            targetValue = 22f,
            animationSpec = infiniteRepeatable(
                animation = tween(1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "coin_rotY"
        )
        val animGlint by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "coin_glint"
        )
        rotY = animRot
        glint = animGlint
    } else {
        rotY = -10f
        glint = 0.35f
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            rotationY = rotY
            cameraDistance = 12f * density
        }
    ) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        val thick = (r * 0.22f).coerceAtLeast(1.8f)

        // Cast ground/drop shadow
        drawCircle(
            color = Color(0x55000000),
            radius = r * 0.96f,
            center = Offset(c.x + thick * 0.4f, c.y + thick * 1.15f)
        )
        // Extruded 3D cylindrical gold rim depth wall
        drawCircle(
            brush = Brush.verticalGradient(listOf(GoldDeep, GoldShadow, Color(0xFF422602))),
            radius = r * 0.94f,
            center = Offset(c.x + thick * 0.35f, c.y + thick * 0.72f)
        )
        // Front beveled gold coin face
        val faceCenter = Offset(c.x - thick * 0.15f, c.y - thick * 0.20f)
        val faceR = r * 0.92f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, GoldBright, GoldPrimary, GoldDeep),
                center = Offset(faceCenter.x - faceR * 0.28f, faceCenter.y - faceR * 0.28f),
                radius = faceR * 1.55f
            ),
            radius = faceR,
            center = faceCenter
        )
        // Recessed inner mint well
        drawCircle(
            brush = Brush.linearGradient(
                listOf(GoldShadow, GoldPrimary, GoldBright),
                start = Offset(faceCenter.x - faceR * 0.7f, faceCenter.y - faceR * 0.7f),
                end = Offset(faceCenter.x + faceR * 0.7f, faceCenter.y + faceR * 0.7f)
            ),
            radius = faceR * 0.72f,
            center = faceCenter,
            style = Stroke(width = faceR * 0.14f)
        )
        // Embossed 3D faceted star center
        drawFacetedStar3D(
            cx = faceCenter.x,
            cy = faceCenter.y,
            radius = faceR * 0.42f,
            light = GoldBright,
            dark = GoldShadow
        )
        // Curved dome specular reflection
        drawArc(
            color = Color.White.copy(alpha = 0.72f),
            startAngle = 200f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = Offset(faceCenter.x - faceR * 0.80f, faceCenter.y - faceR * 0.80f),
            size = Size(faceR * 1.60f, faceR * 1.60f),
            style = Stroke(width = faceR * 0.14f, cap = StrokeCap.Round)
        )
        if (animate && glint > 0.1f && glint < 0.85f) {
            val sheenX = faceCenter.x - faceR + (glint * faceR * 2f)
            drawLine(
                color = Color.White.copy(alpha = 0.62f),
                start = Offset(sheenX - faceR * 0.25f, faceCenter.y - faceR * 0.6f),
                end = Offset(sheenX + faceR * 0.25f, faceCenter.y + faceR * 0.6f),
                strokeWidth = faceR * 0.20f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun DiamondGlyph(
    modifier: Modifier = Modifier,
    animate: Boolean = false
) {
    val shimmerAlpha: Float
    if (animate) {
        val transition = rememberInfiniteTransition(label = "diamond_shimmer")
        val anim by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmer"
        )
        shimmerAlpha = anim
    } else {
        shimmerAlpha = 0.72f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Soft drop shadow
        drawOval(Color(0x55000000), Offset(w * 0.22f, h * 0.84f), Size(w * 0.56f, h * 0.12f))

        // Individual 3D octahedral facets for unmistakable crystalline depth
        val pTopLeft = Offset(w * 0.22f, h * 0.14f)
        val pTopRight = Offset(w * 0.78f, h * 0.14f)
        val pMidLeft = Offset(w * 0.05f, h * 0.42f)
        val pMidInnerL = Offset(w * 0.34f, h * 0.42f)
        val pMidInnerR = Offset(w * 0.66f, h * 0.42f)
        val pMidRight = Offset(w * 0.95f, h * 0.42f)
        val pCulet = Offset(w * 0.50f, h * 0.92f)

        // Crown Table (Brightest cyan-white face)
        drawPath(
            Path().apply {
                moveTo(pTopLeft.x, pTopLeft.y)
                lineTo(pTopRight.x, pTopRight.y)
                lineTo(pMidInnerR.x, pMidInnerR.y)
                lineTo(pMidInnerL.x, pMidInnerL.y)
                close()
            },
            Brush.verticalGradient(listOf(Color.White, DiamondBright))
        )
        // Left Crown Bezel
        drawPath(
            Path().apply {
                moveTo(pTopLeft.x, pTopLeft.y)
                lineTo(pMidInnerL.x, pMidInnerL.y)
                lineTo(pMidLeft.x, pMidLeft.y)
                close()
            },
            DiamondBright
        )
        // Right Crown Bezel
        drawPath(
            Path().apply {
                moveTo(pTopRight.x, pTopRight.y)
                lineTo(pMidRight.x, pMidRight.y)
                lineTo(pMidInnerR.x, pMidInnerR.y)
                close()
            },
            DiamondCyan
        )
        // Lower Left Pavilion
        drawPath(
            Path().apply {
                moveTo(pMidLeft.x, pMidLeft.y)
                lineTo(pMidInnerL.x, pMidInnerL.y)
                lineTo(pCulet.x, pCulet.y)
                close()
            },
            Brush.verticalGradient(listOf(DiamondCyan, DiamondDeep))
        )
        // Center Pavilion Jewel Core
        drawPath(
            Path().apply {
                moveTo(pMidInnerL.x, pMidInnerL.y)
                lineTo(pMidInnerR.x, pMidInnerR.y)
                lineTo(pCulet.x, pCulet.y)
                close()
            },
            Brush.verticalGradient(listOf(DiamondBright, DiamondCyan, DiamondDeep))
        )
        // Lower Right Deep Shadow Pavilion
        drawPath(
            Path().apply {
                moveTo(pMidInnerR.x, pMidInnerR.y)
                lineTo(pMidRight.x, pMidRight.y)
                lineTo(pCulet.x, pCulet.y)
                close()
            },
            Brush.verticalGradient(listOf(DiamondDeep, Color(0xFF043D66)))
        )
        // Crisp crystalline facet ridges
        val outline = Path().apply {
            moveTo(pTopLeft.x, pTopLeft.y)
            lineTo(pTopRight.x, pTopRight.y)
            lineTo(pMidRight.x, pMidRight.y)
            lineTo(pCulet.x, pCulet.y)
            lineTo(pMidLeft.x, pMidLeft.y)
            close()
        }
        drawPath(outline, Color.White.copy(alpha = 0.85f), style = Stroke(width = w * 0.055f))
        drawLine(Color.White.copy(alpha = shimmerAlpha), pMidLeft, pMidRight, strokeWidth = w * 0.045f)
        drawLine(Color.White.copy(alpha = shimmerAlpha * 0.85f), pMidInnerL, pCulet, strokeWidth = w * 0.035f)
        drawLine(Color.White.copy(alpha = shimmerAlpha * 0.65f), pMidInnerR, pCulet, strokeWidth = w * 0.035f)
        // Starburst sparkle on upper-left crown
        val sx = w * 0.30f
        val sy = h * 0.24f
        val arm = w * 0.11f * shimmerAlpha
        drawLine(Color.White.copy(alpha = shimmerAlpha), Offset(sx - arm, sy), Offset(sx + arm, sy), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = shimmerAlpha), Offset(sx, sy - arm), Offset(sx, sy + arm), strokeWidth = 2f, cap = StrokeCap.Round)
    }
}

@Composable
fun PlayerAvatarBadge(
    avatarIndex: Int,
    frameId: String = "royal_gold",
    level: Int? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val avatarColors = remember {
        listOf(
            Color(0xFF10B981) to Color(0xFF064E3B),
            Color(0xFF3B82F6) to Color(0xFF1E3A8A),
            Color(0xFFF59E0B) to Color(0xFF92400E),
            Color(0xFFEC4899) to Color(0xFF831843),
            Color(0xFF8B5CF6) to Color(0xFF4C1D95),
            Color(0xFF06B6D4) to Color(0xFF164E63),
            Color(0xFFEF4444) to Color(0xFF7F1D1D),
            Color(0xFF84CC16) to Color(0xFF365314)
        )
    }
    val pair = avatarColors[avatarIndex.coerceIn(0, avatarColors.lastIndex)]
    val frameBrush = when (frameId) {
        "sapphire_vip" -> Brush.linearGradient(listOf(Color.White, DiamondBright, SapphirePrimary, DiamondDeep))
        "emerald_crest" -> Brush.linearGradient(listOf(Color.White, EmeraldBright, EmeraldPrimary, EmeraldDeep))
        else -> Brush.linearGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldShadow))
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .shadow(7.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .border(2.6.dp, frameBrush, CircleShape)
                .padding(2.6.dp)
                .clip(CircleShape)
        ) {
            val w = this.size.width
            val h = this.size.height
            drawRect(Brush.radialGradient(listOf(pair.first, pair.second), Offset(w * 0.35f, h * 0.3f), w * 0.9f))
            // Bust shoulder shadow & volumetric jersey
            drawArc(
                color = Color(0x55000000),
                startAngle = 180f, sweepAngle = 180f, useCenter = true,
                topLeft = Offset(w * 0.14f, h * 0.65f), size = Size(w * 0.72f, h * 0.65f)
            )
            drawArc(
                brush = Brush.verticalGradient(listOf(pair.first, pair.second)),
                startAngle = 180f, sweepAngle = 180f, useCenter = true,
                topLeft = Offset(w * 0.14f, h * 0.61f), size = Size(w * 0.72f, h * 0.65f)
            )
            // Volumetric 3D sculpted head
            val headCenter = Offset(w * 0.5f, h * 0.39f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFF1E4), Color(0xFFF6CBB0), Color(0xFFC28E6E)),
                    center = Offset(headCenter.x - w * 0.08f, headCenter.y - h * 0.08f),
                    radius = w * 0.30f
                ),
                radius = w * 0.24f,
                center = headCenter
            )
            drawArc(
                brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
                startAngle = 180f, sweepAngle = 180f, useCenter = true,
                topLeft = Offset(w * 0.25f, h * 0.14f), size = Size(w * 0.50f, h * 0.36f)
            )
            // Top-left glass medallion reflection
            drawArc(
                color = Color.White.copy(alpha = 0.35f),
                startAngle = 198f, sweepAngle = 82f, useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.08f), size = Size(w * 0.84f, h * 0.84f),
                style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
            )
        }

        if (level != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 5.dp)
                    .shadow(4.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.verticalGradient(listOf(GoldBright, GoldPrimary, GoldDeep)))
                    .border(1.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "LV $level",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = BgAbyss
                )
            }
        }
    }
}

@Composable
fun LudoBrandLogo(
    modifier: Modifier = Modifier,
    width: Dp = 276.dp,
    height: Dp = 204.dp
) {
    val transition = rememberInfiniteTransition(label = "logo_float")
    val floatY by transition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    val scaleFactor = (height / 204.dp).coerceIn(0.75f, 1.1f)

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                translationY = floatY.dp.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        // Ornate Mughal/Scalloped Shield Medallion + Two Floating 3D Dice + Four 3D Pawns
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Shield Crest Path with deep 3D extruded bevel & double gold molding
            val shieldShadow = Path().apply {
                moveTo(cx, h * 0.08f)
                quadraticTo(w * 0.65f, h * 0.14f, w * 0.81f, h * 0.26f)
                quadraticTo(w * 0.86f, h * 0.46f, w * 0.81f, h * 0.68f)
                quadraticTo(w * 0.67f, h * 0.82f, cx, h * 0.90f)
                quadraticTo(w * 0.33f, h * 0.82f, w * 0.19f, h * 0.68f)
                quadraticTo(w * 0.14f, h * 0.46f, w * 0.19f, h * 0.26f)
                quadraticTo(w * 0.35f, h * 0.14f, cx, h * 0.08f)
                close()
            }
            val shield = Path().apply {
                moveTo(cx, h * 0.06f)
                quadraticTo(w * 0.64f, h * 0.12f, w * 0.80f, h * 0.24f)
                quadraticTo(w * 0.85f, h * 0.44f, w * 0.80f, h * 0.66f)
                quadraticTo(w * 0.66f, h * 0.80f, cx, h * 0.88f)
                quadraticTo(w * 0.34f, h * 0.80f, w * 0.20f, h * 0.66f)
                quadraticTo(w * 0.15f, h * 0.44f, w * 0.20f, h * 0.24f)
                quadraticTo(w * 0.36f, h * 0.12f, cx, h * 0.06f)
                close()
            }
            drawPath(shieldShadow, color = Color(0x80000000))
            drawPath(
                shield,
                brush = Brush.radialGradient(
                    listOf(Color(0xFF147254), Color(0xFF0A4331), Color(0xFF031E16)),
                    center = Offset(cx, h * 0.38f),
                    radius = w * 0.52f
                )
            )
            // Inner specular crescent highlight on shield face
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.22f, h * 0.12f),
                size = Size(w * 0.56f, h * 0.42f),
                style = Stroke(width = 6f * scaleFactor, cap = StrokeCap.Round)
            )
            drawPath(
                shield,
                brush = Brush.linearGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldDeep, GoldBright)),
                style = Stroke(width = 8.5f * scaleFactor)
            )
            drawPath(
                shield,
                color = GoldShadow,
                style = Stroke(width = 2.6f * scaleFactor)
            )

            // Two Floating 3D Ivory Dice at Top-Right
            drawMini3DDice(Offset(w * 0.72f, h * 0.14f), 31f * scaleFactor, -18f)
            drawMini3DDice(Offset(w * 0.83f, h * 0.25f), 27f * scaleFactor, 22f)

            // Four Glossy 3D Conical Pawns at Bottom Left & Right
            drawMini3DPawn(Offset(w * 0.14f, h * 0.74f), 20f * scaleFactor, LudoGreenLight, LudoGreen, LudoGreenDark)
            drawMini3DPawn(Offset(w * 0.23f, h * 0.80f), 22f * scaleFactor, LudoRedLight, LudoRed, LudoRedDark)
            drawMini3DPawn(Offset(w * 0.77f, h * 0.80f), 22f * scaleFactor, LudoBlueLight, LudoBlue, LudoBlueDark)
            drawMini3DPawn(Offset(w * 0.86f, h * 0.74f), 20f * scaleFactor, LudoYellowLight, LudoYellow, LudoYellowDark)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = (-6 * scaleFactor).dp)
        ) {
            Box {
                Text(
                    text = "123",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = (36f * scaleFactor).sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xAA021C14),
                    modifier = Modifier.offset(y = 2.5.dp)
                )
                Text(
                    text = "123",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = (36f * scaleFactor).sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = EmeraldBright
                )
            }
            Box(modifier = Modifier.offset(y = (-8 * scaleFactor).dp)) {
                Text(
                    text = "LUDO",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = (42f * scaleFactor).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    ),
                    color = GoldShadow,
                    modifier = Modifier.offset(y = 3.dp)
                )
                Text(
                    text = "LUDO",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = (42f * scaleFactor).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    ),
                    color = GoldBright
                )
            }
            Text(
                text = "PAKISTAN",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (14f * scaleFactor).sp,
                    letterSpacing = 3.sp
                ),
                color = GoldPrimary,
                modifier = Modifier.offset(y = (-8 * scaleFactor).dp)
            )
        }
    }
}

private fun DrawScope.drawMini3DDice(center: Offset, side: Float, angleDeg: Float) {
    rotate(angleDeg, pivot = center) {
        val cr = CornerRadius(side * 0.24f, side * 0.24f)
        val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
        // Extruded 3D side cube wall
        drawRoundRect(
            brush = Brush.linearGradient(listOf(GoldPrimary, GoldShadow), topLeft, Offset(topLeft.x + side, topLeft.y + side)),
            topLeft = Offset(topLeft.x + side * 0.09f, topLeft.y + side * 0.11f),
            size = Size(side, side),
            cornerRadius = cr
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color.White, BoardIvoryLight, BoardIvory), topLeft, Offset(topLeft.x + side, topLeft.y + side)),
            topLeft = topLeft,
            size = Size(side, side),
            cornerRadius = cr
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(GoldBright, GoldPrimary, GoldDeep)),
            topLeft = topLeft,
            size = Size(side, side),
            cornerRadius = cr,
            style = Stroke(width = 2.2f)
        )
        listOf(0.3f to 0.3f, 0.7f to 0.3f, 0.5f to 0.5f, 0.3f to 0.7f, 0.7f to 0.7f).forEach { (px, py) ->
            drawCircle(
                color = GoldShadow,
                radius = side * 0.085f,
                center = Offset(topLeft.x + side * px, topLeft.y + side * py)
            )
        }
    }
}

private fun DrawScope.drawMini3DPawn(
    baseCenter: Offset,
    radius: Float,
    light: Color,
    mid: Color,
    dark: Color
) {
    // Ground ambient shadow
    drawOval(
        color = Color(0x66000000),
        topLeft = Offset(baseCenter.x - radius * 1.15f, baseCenter.y - radius * 0.20f),
        size = Size(radius * 2.3f, radius * 0.80f)
    )
    // Gold pedestal base
    drawOval(
        brush = Brush.verticalGradient(listOf(GoldBright, GoldPrimary, GoldShadow)),
        topLeft = Offset(baseCenter.x - radius, baseCenter.y - radius * 0.38f),
        size = Size(radius * 2f, radius * 0.76f)
    )
    // Inner colored seat
    drawOval(
        brush = Brush.verticalGradient(listOf(mid, dark)),
        topLeft = Offset(baseCenter.x - radius * 0.82f, baseCenter.y - radius * 0.30f),
        size = Size(radius * 1.64f, radius * 0.58f)
    )
    // Conical body
    val body = Path().apply {
        moveTo(baseCenter.x - radius * 0.72f, baseCenter.y)
        lineTo(baseCenter.x - radius * 0.30f, baseCenter.y - radius * 1.45f)
        lineTo(baseCenter.x + radius * 0.30f, baseCenter.y - radius * 1.45f)
        lineTo(baseCenter.x + radius * 0.72f, baseCenter.y)
        close()
    }
    drawPath(body, brush = Brush.horizontalGradient(listOf(light, mid, dark)))
    // Gold neck collar
    drawOval(
        brush = Brush.horizontalGradient(listOf(GoldBright, GoldPrimary, GoldShadow)),
        topLeft = Offset(baseCenter.x - radius * 0.36f, baseCenter.y - radius * 1.48f),
        size = Size(radius * 0.72f, radius * 0.24f)
    )
    // Spherical head + specular glint
    val headCenter = Offset(baseCenter.x, baseCenter.y - radius * 1.68f)
    drawCircle(
        brush = Brush.radialGradient(listOf(light, mid, dark), center = Offset(headCenter.x - radius * 0.18f, headCenter.y - radius * 0.18f)),
        radius = radius * 0.49f,
        center = headCenter
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.88f),
        radius = radius * 0.15f,
        center = Offset(headCenter.x - radius * 0.17f, headCenter.y - radius * 0.18f)
    )
}

@Composable
fun Trophy3DArt(
    isVictory: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "trophy_rays")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = FastOutSlowInEasing)),
        label = "ray_angle"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "twinkle"
    )
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.45f
        if (isVictory) {
            for (i in 0 until 12) {
                val rad = Math.toRadians((i * 30f + angle).toDouble())
                val ex = c.x + (r * 1.18f * cos(rad)).toFloat()
                val ey = c.y + (r * 1.18f * sin(rad)).toFloat()
                drawLine(
                    color = GoldBright.copy(alpha = 0.26f),
                    start = c,
                    end = Offset(ex, ey),
                    strokeWidth = 14f,
                    cap = StrokeCap.Round
                )
            }
        }
        val mainBrush = if (isVictory) {
            Brush.verticalGradient(listOf(GoldBright, GoldPrimary, GoldShadow))
        } else {
            Brush.verticalGradient(listOf(SapphireBright, SapphirePrimary, SapphireDeep))
        }
        val cup = Path().apply {
            moveTo(c.x - r * 0.48f, c.y - r * 0.48f)
            lineTo(c.x + r * 0.48f, c.y - r * 0.48f)
            quadraticTo(c.x + r * 0.42f, c.y + r * 0.16f, c.x, c.y + r * 0.26f)
            quadraticTo(c.x - r * 0.42f, c.y + r * 0.16f, c.x - r * 0.48f, c.y - r * 0.48f)
            close()
        }
        drawPath(cup, brush = mainBrush)
        // Metallic left specular reflection band on chalice
        drawLine(
            color = Color.White.copy(alpha = if (isVictory) 0.55f else 0.32f),
            start = Offset(c.x - r * 0.26f, c.y - r * 0.40f),
            end = Offset(c.x - r * 0.14f, c.y + r * 0.10f),
            strokeWidth = r * 0.10f,
            cap = StrokeCap.Round
        )
        drawArc(
            brush = mainBrush,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.70f, c.y - r * 0.38f),
            size = Size(r * 0.38f, r * 0.42f),
            style = Stroke(width = r * 0.1f)
        )
        drawArc(
            brush = mainBrush,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(c.x + r * 0.32f, c.y - r * 0.38f),
            size = Size(r * 0.38f, r * 0.42f),
            style = Stroke(width = r * 0.1f)
        )
        drawRect(
            brush = mainBrush,
            topLeft = Offset(c.x - r * 0.1f, c.y + r * 0.22f),
            size = Size(r * 0.2f, r * 0.28f)
        )
        drawRoundRect(
            color = Color(0xFF5D3A1A),
            topLeft = Offset(c.x - r * 0.36f, c.y + r * 0.48f),
            size = Size(r * 0.72f, r * 0.22f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        if (isVictory) {
            listOf(
                Offset(c.x - r * 0.62f, c.y - r * 0.60f),
                Offset(c.x + r * 0.64f, c.y - r * 0.56f),
                Offset(c.x, c.y - r * 0.72f)
            ).forEachIndexed { idx, starPos ->
                val a = if (idx == 1) (1.3f - twinkle).coerceIn(0.25f, 1f) else twinkle
                val arm = r * 0.13f * (0.75f + a * 0.35f)
                drawLine(Color.White.copy(alpha = a), Offset(starPos.x - arm, starPos.y), Offset(starPos.x + arm, starPos.y), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = a), Offset(starPos.x, starPos.y - arm), Offset(starPos.x, starPos.y + arm), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun RewardBurstOverlay(
    triggerKey: Int,
    isDiamond: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
        }
    }
    if (triggerKey <= 0 || progress.value >= 0.99f) return

    Canvas(modifier = modifier) {
        val p = progress.value
        val fade = (1f - p).coerceIn(0f, 1f)
        val origin = Offset(size.width * 0.72f, size.height * 0.08f)
        for (i in 0 until 12) {
            val angleDeg = 110.0 + (i * 22.0)
            val rad = Math.toRadians(angleDeg)
            val dist = (35f + (i % 3) * 18f) + p * size.minDimension * 0.32f
            val px = origin.x + (dist * cos(rad)).toFloat()
            val py = origin.y + (dist * sin(rad)).toFloat() * 0.7f
            val radius = (9f - p * 4f).coerceAtLeast(3f)
            val color = if (isDiamond) {
                if (i % 2 == 0) DiamondBright else DiamondCyan
            } else {
                if (i % 2 == 0) GoldBright else GoldPrimary
            }
            drawCircle(
                color = color.copy(alpha = fade),
                radius = radius,
                center = Offset(px, py)
            )
            drawCircle(
                color = Color.White.copy(alpha = fade * 0.7f),
                radius = radius * 0.35f,
                center = Offset(px - radius * 0.25f, py - radius * 0.25f)
            )
        }
    }
}
