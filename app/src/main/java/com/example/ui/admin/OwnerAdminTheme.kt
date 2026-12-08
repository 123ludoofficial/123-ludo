package com.example.ui.admin

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.example.model.AuditLogEntry
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

// Enterprise Dark Obsidian & Charcoal Palette with Gold + Electric Blue accents
internal val AdminObsidian = Color(0xFF04060B)
internal val AdminCharcoal = Color(0xFF0A0F1C)
internal val AdminSurface = Color(0xFF0F1627)
internal val AdminSurfaceAlt = Color(0xFF162038)
internal val AdminBorder = Color(0xFF223354)
internal val AdminElectricBlue = Color(0xFF2563EB)
internal val AdminCyan = Color(0xFF38BDF8)
internal val AdminGold = Color(0xFFF5C451)
internal val AdminGoldDeep = Color(0xFFB47B16)
internal val AdminEmerald = Color(0xFF10B981)
internal val AdminRed = Color(0xFFEF4444)
internal val AdminAmber = Color(0xFFF59E0B)
internal val AdminTextPrimary = Color(0xFFF8FAFC)
internal val AdminTextSecondary = Color(0xFF94A3B8)

@Composable
internal fun AdminGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = AdminBorder,
    contentPadding: PaddingValues = PaddingValues(13.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF020408))
            .padding(bottom = 2.5.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AdminSurfaceAlt.copy(alpha = 0.90f),
                        AdminSurface.copy(alpha = 0.97f),
                        AdminCharcoal.copy(alpha = 0.99f)
                    )
                )
            )
            .border(
                width = 1.15.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        borderColor.copy(alpha = 0.92f),
                        AdminBorder.copy(alpha = 0.45f),
                        Color(0x18FFFFFF)
                    )
                ),
                shape = shape
            )
    ) {
        // Inner specular glass top rim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
        )
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
internal fun Admin3DBadgeIcon(
    icon: ImageVector,
    accent: Color,
    contentDescription: String? = null,
    sizeDp: Int = 36
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .shadow(6.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF03060D))
            .padding(bottom = 2.dp)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.42f),
                        accent.copy(alpha = 0.14f),
                        AdminCharcoal
                    )
                )
            )
            .border(
                width = 1.15.dp,
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), accent.copy(alpha = 0.72f))),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accent,
            modifier = Modifier.size((sizeDp * 0.55f).dp)
        )
    }
}

@Composable
internal fun AnimatedKpiCard(
    label: String,
    numericValue: Int,
    formattedOverride: String? = null,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val animatedVal by animateIntAsState(
        targetValue = numericValue,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "kpi_$label"
    )
    AdminGlassCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.45f),
        contentPadding = PaddingValues(11.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Admin3DBadgeIcon(icon = icon, accent = accent, sizeDp = 34)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = AdminTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formattedOverride ?: animatedVal.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun AdminStatusPill(label: String, color: Color) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .shadow(4.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.12f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), color.copy(alpha = 0.7f))),
                shape = shape
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun AdminSegmentedSubTabs(
    tabs: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    accent: Color = AdminCyan
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (key, title) ->
            val selected = key == selectedKey
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressOffset by animateDpAsState(
                targetValue = if (pressed) 2.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                label = "subtab_press_$key"
            )
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
                label = "subtab_scale_$key"
            )
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(if (selected) 7.dp else 3.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(AdminObsidian)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(key) }
                    )
                    .testTag("admin_subtab_$key")
            ) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 2.5.dp)
                        .offset(y = pressOffset)
                        .clip(shape)
                        .background(
                            if (selected) {
                                Brush.verticalGradient(listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.16f)))
                            } else {
                                Brush.verticalGradient(listOf(AdminSurfaceAlt, AdminCharcoal))
                            }
                        )
                        .border(
                            width = 1.15.dp,
                            brush = if (selected) {
                                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), accent))
                            } else {
                                Brush.verticalGradient(listOf(AdminBorder, Color(0x18FFFFFF)))
                            },
                            shape = shape
                        )
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    if (selected) listOf(Color.White, accent) else listOf(AdminTextSecondary.copy(alpha = 0.6f), AdminTextSecondary.copy(alpha = 0.2f))
                                )
                            )
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) AdminTextPrimary else AdminTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdminVerticalBarChart(
    values: List<Float>,
    labels: List<String>,
    barColor: Color,
    secondaryLineColor: Color = AdminGold,
    modifier: Modifier = Modifier
) {
    val safeValues = if (values.isEmpty()) listOf(0f) else values
    val maxVal = (safeValues.maxOrNull() ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val count = safeValues.size
            val slotW = size.width / count.toFloat()
            val barW = (slotW * 0.48f).coerceAtLeast(10f)
            val points = mutableListOf<Offset>()

            // Subtle baseline grid lines
            for (step in 1..2) {
                val y = size.height * (step / 3f)
                drawLine(
                    color = AdminBorder.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            safeValues.forEachIndexed { idx, v ->
                val frac = (v / maxVal).coerceIn(0.05f, 1f)
                val barH = size.height * frac * 0.85f
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - barH
                // 3D drop shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.45f),
                    topLeft = Offset(left + 2.5f, top + 3f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                // Extruded body
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(barColor, barColor.copy(alpha = 0.55f), barColor.copy(alpha = 0.82f))),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                // Top specular rim highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)),
                    topLeft = Offset(left + 1.5f, top + 1.5f),
                    size = Size(barW - 3f, (barH * 0.25f).coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                points += Offset(left + barW / 2f, top)
            }

            if (points.size >= 2) {
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = secondaryLineColor.copy(alpha = 0.35f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = secondaryLineColor,
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
            points.forEach { pt ->
                drawCircle(color = secondaryLineColor.copy(alpha = 0.32f), radius = 8f, center = pt)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, secondaryLineColor), center = Offset(pt.x - 1.5f, pt.y - 1.5f), radius = 5.5f),
                    radius = 5f,
                    center = pt
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
            }
        }
    }
}

@Composable
internal fun AuditLogRowCard(log: AuditLogEntry) {
    val sevColor = when (log.severity) {
        "CRITICAL" -> AdminRed
        "WARNING" -> AdminAmber
        else -> AdminCyan
    }
    AdminGlassCard(borderColor = sevColor.copy(alpha = 0.45f), contentPadding = PaddingValues(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(log.action, style = MaterialTheme.typography.labelLarge, color = sevColor)
                AdminStatusPill(log.severity, sevColor)
            }
            Text(log.details, style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
            Text(
                text = "Actor: ${log.actorEmail.ifBlank { log.actorUid.take(10) }} • Target: ${log.targetId.take(16)} • ${formatTimestampShort(log.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = AdminTextSecondary
            )
        }
    }
}

@Composable
internal fun AdminTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AdminCyan,
            unfocusedBorderColor = AdminBorder,
            focusedTextColor = AdminTextPrimary,
            unfocusedTextColor = AdminTextPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun AdminNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onValueChange(s.filter { it.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AdminEmerald,
            unfocusedBorderColor = AdminBorder,
            focusedTextColor = AdminTextPrimary,
            unfocusedTextColor = AdminTextPrimary
        ),
        modifier = modifier
    )
}

internal fun formatCompact(n: Long): String = when {
    n >= 1_000_000L -> String.format(Locale.US, "%.2fM", n / 1_000_000.0)
    n >= 1_000L -> String.format(Locale.US, "%.1fK", n / 1_000.0)
    else -> n.toString()
}

internal fun formatTimestampShort(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(date)
}
