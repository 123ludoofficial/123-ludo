package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Physical 3D layered white Google Sign-In keycap button preserving classic white/gold surface,
 * 52dp body height, crisp Google "G" crest, and tactile press compression.
 */
@Composable
fun Ultra3DWhiteGoogleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "auth_google_button",
    enabled: Boolean = true,
    height: Dp = 52.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "google_btn_press"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "google_btn_scale"
    )
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.55f

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(height + 4.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 14f * density
                rotationX = if (pressed && enabled) 4f else 0f
            }
            .testTag(testTag)
            .shadow(if (pressed) 3.dp else 10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = GoldPrimary),
                onClick = onClick
            )
    ) {
        // Machined slate-silver lower 3D wall
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .align(Alignment.BottomCenter)
                .clip(shape)
                .background(Color(0xFFB3C0CF).copy(alpha = alpha))
        )
        // Raised pearl-white porcelain keycap face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = lipOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = alpha),
                            Color(0xFFF3F6FA).copy(alpha = alpha),
                            Color(0xFFE3EAF2).copy(alpha = alpha)
                        )
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        listOf(GoldBright.copy(alpha = 0.9f * alpha), GoldPrimary.copy(alpha = 0.55f * alpha), Color(0xFFBFCBD9).copy(alpha = alpha))
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            // Top-half curved glass glare
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height * 0.42f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.75f * alpha), Color.Transparent)
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                GoogleG3DCrest(modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A).copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tactile 3D extruded pill/chip with bevel rim, top specular band, and spring press physics.
 */
@Composable
fun Ultra3DChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedTopColor: Color = GoldBright,
    selectedBottomColor: Color = GoldPrimary,
    selectedLipColor: Color = GoldShadow,
    unselectedTopColor: Color = Color(0xFF142D46),
    unselectedBottomColor: Color = Color(0xFF0A1B2E),
    unselectedLipColor: Color = Color(0xFF040D17),
    cornerRadius: Dp = 14.dp,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "chip_press"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "chip_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val top = if (selected) selectedTopColor else unselectedTopColor
    val bottom = if (selected) selectedBottomColor else unselectedBottomColor
    val lip = if (selected) selectedLipColor else unselectedLipColor
    val borderBrush = if (selected) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), GoldBright, GoldDeep))
    } else {
        Brush.verticalGradient(listOf(GoldPrimary.copy(alpha = 0.45f), Color(0x28FFFFFF)))
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 12f * density
                rotationX = if (pressed && enabled) 5f else 0f
            }
            .shadow(if (selected) 7.dp else 3.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
    ) {
        // 3D extruded lower edge
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(lip)
        )
        Box(
            modifier = Modifier
                .padding(bottom = 2.5.dp)
                .offset(y = pressOffset)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(top, bottom)))
                .border(1.1.dp, borderBrush, shape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(6.dp))
                }
                label()
            }
        }
    }
}

/**
 * Physical 3D toggle switch with recessed slate groove and sculpted specular metallic thumb.
 */
@Composable
fun Ultra3DSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeTrackTop: Color = EmeraldPrimary,
    activeTrackBottom: Color = EmeraldDeep
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "switch_thumb"
    )
    val trackTop by animateColorAsState(
        targetValue = if (checked) activeTrackTop else Color(0xFF0A1828),
        label = "switch_track_top"
    )
    val trackBottom by animateColorAsState(
        targetValue = if (checked) activeTrackBottom else Color(0xFF14273D),
        label = "switch_track_bottom"
    )
    val borderCol = if (checked) GoldBright.copy(alpha = 0.78f) else GoldPrimary.copy(alpha = 0.32f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(52.dp)
            .height(30.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(trackBottom, trackTop)))
            .border(1.3.dp, borderCol, CircleShape)
            .clickable(enabled = enabled, role = Role.Switch, onClick = { onCheckedChange(!checked) }),
        contentAlignment = Alignment.CenterStart
    ) {
        // Sculpted 3D sphere thumb
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(5.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        if (checked) listOf(Color.White, GoldBright, GoldPrimary)
                        else listOf(Color.White, TextPrimary, Color(0xFF8FA4BC))
                    )
                )
                .border(1.dp, if (checked) Color.White else GoldPrimary.copy(alpha = 0.4f), CircleShape)
        )
    }
}

/**
 * Framed 3D modal dialog container with beveled outer gold rim, deep sapphire obsidian interior,
 * inner top glass caustic light, and generous drop shadow.
 */
@Composable
fun Ultra3DDialogContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color = GoldPrimary.copy(alpha = 0.65f),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(22.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF040B14))
            .padding(bottom = 4.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5112B44), Color(0xF50B1F33), Color(0xF8061422))
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(GoldBright.copy(alpha = 0.85f), borderColor, Color(0x28FFFFFF))
                ),
                shape = shape
            )
    ) {
        // Top inner specular light rim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Compact 3D action pill button used in cards, footers, dialogs, and Owner panel toolbars
 * where full 54dp height is too tall.
 */
@Composable
fun Ultra3DCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    topColor: Color = EmeraldBright,
    bottomColor: Color = EmeraldDeep,
    lipColor: Color = Color(0xFF02412E),
    textColor: Color = TextPrimary,
    borderColor: Color = GoldBright.copy(alpha = 0.65f),
    leadingGlyph: Ultra3DGlyph? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "compact_btn_press"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "compact_btn_scale"
    )
    val shape = RoundedCornerShape(13.dp)
    val alpha = if (enabled) 1f else 0.5f

    val bodyBrush = if (outlined) {
        Brush.verticalGradient(listOf(Color(0xFF15314B).copy(alpha = alpha), Color(0xFF0B1C2E).copy(alpha = alpha)))
    } else {
        Brush.verticalGradient(listOf(topColor.copy(alpha = alpha), bottomColor.copy(alpha = alpha)))
    }
    val effectiveLip = if (outlined) Color(0xFF040D17).copy(alpha = alpha) else lipColor.copy(alpha = alpha)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 12f * density
                rotationX = if (pressed && enabled) 5f else 0f
            }
            .shadow(if (pressed) 2.dp else 6.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(effectiveLip)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.5.dp)
                .offset(y = pressOffset)
                .clip(shape)
                .background(bodyBrush)
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(borderColor.copy(alpha = alpha), borderColor.copy(alpha = 0.25f * alpha))
                    ),
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingGlyph != null) {
                    Ultra3DIcon(
                        glyph = leadingGlyph,
                        accentColor = if (textColor == BgAbyss) GoldShadow else textColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
