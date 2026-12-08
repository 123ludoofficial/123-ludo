package com.example.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.LudoBoardGeometry
import com.example.model.BoardSkin
import com.example.model.LudoGameState
import com.example.model.PlayerColor
import com.example.model.TurnPhase
import com.example.ui.theme.BoardIvory
import com.example.ui.theme.BoardIvoryBorder
import com.example.ui.theme.BoardIvoryLight
import com.example.ui.theme.BoardJadeBorder
import com.example.ui.theme.BoardJadeCell
import com.example.ui.theme.BoardObsidianBorder
import com.example.ui.theme.BoardObsidianCell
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun LudoBoardCanvas(
    state: LudoGameState,
    boardSkinId: String,
    isHumanTurn: Boolean,
    onTokenTapped: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = BoardSkin.fromId(boardSkinId)
    val showLegalPulse = isHumanTurn && state.phase == TurnPhase.SELECTING_TOKEN
    val pulseScale = if (showLegalPulse) {
        val pulseTransition = rememberInfiniteTransition(label = "legal_pulse")
        val anim by pulseTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
            label = "pulse"
        )
        anim
    } else {
        1f
    }

    // Parabolic hop arc during cell-by-cell movement & subtle landing cushion
    val hopProgress = remember { Animatable(0f) }
    val landingCushion = remember { Animatable(0f) }
    var lastMovedToken by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val activeTok = state.activeMovingToken
    val activeProg = activeTok?.let { (s, t) -> state.tokensProgress.getOrNull(s)?.getOrNull(t) }
    LaunchedEffect(activeTok, activeProg) {
        if (activeTok != null) {
            lastMovedToken = activeTok
            hopProgress.snapTo(0f)
            hopProgress.animateTo(1f, tween(durationMillis = 92, easing = FastOutSlowInEasing))
        } else {
            hopProgress.snapTo(0f)
            if (lastMovedToken != null) {
                landingCushion.snapTo(1f)
                landingCushion.animateTo(0f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
                lastMovedToken = null
            }
        }
    }

    // Finite burst animation for captures & home center finishes
    val effectAnim = remember { Animatable(1f) }
    val currentEffect = state.lastEffectEvent
    LaunchedEffect(currentEffect?.id) {
        if (currentEffect != null) {
            effectAnim.snapTo(0f)
            effectAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (currentEffect.isHomeFinish) 720 else 560,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val (cellFill, cellStroke, innerMatColor) = when (skin) {
        BoardSkin.OBSIDIAN_GOLD -> Triple(BoardObsidianCell, BoardObsidianBorder, Color(0xFF132030))
        BoardSkin.LAHORE_JADE -> Triple(BoardJadeCell, BoardJadeBorder, BoardJadeCell)
        BoardSkin.ROYAL_EMERALD -> Triple(BoardIvoryLight, BoardIvoryBorder, BoardIvory)
    }

    // Build animated token positions map in remembered map so tap hit-testing stays in sync without stale closures
    val animatedPoints = remember { mutableStateMapOf<Pair<Int, Int>, Offset>() }
    val cellClusters = remember(state.tokensProgress, state.players) { buildTokenClusterOffsets(state) }
    val latestState by rememberUpdatedState(state)
    val latestIsHumanTurn by rememberUpdatedState(isHumanTurn)
    val latestOnTokenTapped by rememberUpdatedState(onTokenTapped)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val boardSize = if (maxWidth < maxHeight) maxWidth else maxHeight
        val frameShape = RoundedCornerShape(18.dp)

        Box(
            modifier = Modifier
                .size(boardSize)
                .aspectRatio(1f)
                .shadow(18.dp, frameShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(frameShape)
                .background(Brush.verticalGradient(listOf(GoldShadow, Color(0xFF3E2605))))
                .padding(bottom = 3.dp)
                .clip(frameShape)
                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), GoldBright, GoldPrimary, GoldDeep)))
                .border(2.dp, GoldBright.copy(alpha = 0.85f), frameShape)
                .padding(5.dp)
                .clip(RoundedCornerShape(13.dp))
                .border(1.5.dp, Color(0x88000000), RoundedCornerShape(13.dp))
                .testTag("ludo_board_canvas")
        ) {
            // Prepare animated offsets in normalized 0..15 grid units
            state.players.forEach { player ->
                if (player.isActiveSeat) {
                    for (tIdx in 0 until 4) {
                        val prog = state.tokensProgress[player.seatIndex][tIdx]
                        val basePt = LudoBoardGeometry.tokenBoardPoint(player.color, tIdx, prog)
                        val clusterOffset = cellClusters[player.seatIndex to tIdx] ?: Offset.Zero
                        val target = Offset(basePt.col + 0.5f + clusterOffset.x, basePt.row + 0.5f + clusterOffset.y)
                        val anim by animateOffsetAsState(
                            targetValue = target,
                            animationSpec = tween(durationMillis = 78, easing = FastOutSlowInEasing),
                            label = "tok_${player.seatIndex}_$tIdx"
                        )
                        animatedPoints[player.seatIndex to tIdx] = anim
                    }
                }
            }

            val staticBoardModifier = remember(skin, cellFill, cellStroke, innerMatColor) {
                Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cell = size.width / 15f
                        onDrawBehind {
                            // 1. Base Grid Cells with 3D ceramic tile bevels
                            for (r in 0 until 15) {
                                for (c in 0 until 15) {
                                    val inCornerBase =
                                        (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
                                    val inCenter = r in 6..8 && c in 6..8
                                    if (!inCornerBase && !inCenter) {
                                        val coord = r to c
                                        val startColor = LudoBoardGeometry.startCellColorMap[coord]
                                        val stretchColor = LudoBoardGeometry.homeStretchColorMap[coord]
                                        val bg = when {
                                            startColor != null -> colorMain(startColor)
                                            stretchColor != null -> colorMain(stretchColor)
                                            else -> cellFill
                                        }
                                        val x0 = c * cell
                                        val y0 = r * cell
                                        val topLeft = Offset(x0, y0)
                                        drawRect(bg, topLeft, Size(cell, cell))
                                        // 3D top-left highlight & bottom-right bevel edge
                                        drawLine(
                                            color = Color.White.copy(alpha = if (startColor != null || stretchColor != null) 0.34f else 0.45f),
                                            start = Offset(x0 + 1f, y0 + 1f),
                                            end = Offset(x0 + cell - 1f, y0 + 1f),
                                            strokeWidth = 1.4f
                                        )
                                        drawLine(
                                            color = Color.White.copy(alpha = if (startColor != null || stretchColor != null) 0.28f else 0.35f),
                                            start = Offset(x0 + 1f, y0 + 1f),
                                            end = Offset(x0 + 1f, y0 + cell - 1f),
                                            strokeWidth = 1.4f
                                        )
                                        drawRect(cellStroke, topLeft, Size(cell, cell), style = Stroke(width = 1.15f))

                                        if (coord in LudoBoardGeometry.starCellCoords || startColor != null) {
                                            val starColor =
                                                if (startColor != null) Color.White.copy(alpha = 0.96f) else GoldPrimary
                                            drawStarIcon(
                                                center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                                                radius = cell * 0.34f,
                                                fill = starColor,
                                                stroke = if (startColor != null) GoldBright else GoldShadow
                                            )
                                        } else {
                                            val arrowSpec = when (coord) {
                                                7 to 0 -> PlayerColor.GREEN to 0f
                                                0 to 7 -> PlayerColor.YELLOW to 90f
                                                7 to 14 -> PlayerColor.BLUE to 180f
                                                14 to 7 -> PlayerColor.RED to -90f
                                                else -> null
                                            }
                                            if (arrowSpec != null) {
                                                drawEntryArrow(
                                                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                                                    radius = cell * 0.33f,
                                                    angleDeg = arrowSpec.second,
                                                    fill = colorMain(arrowSpec.first),
                                                    stroke = colorDark(arrowSpec.first)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Four 6x6 Corner Home Bases with 3D inner mats & concave token pedestals
                            drawHomeBase(PlayerColor.GREEN, 0, 0, cell, innerMatColor)
                            drawHomeBase(PlayerColor.YELLOW, 0, 9, cell, innerMatColor)
                            drawHomeBase(PlayerColor.RED, 9, 0, cell, innerMatColor)
                            drawHomeBase(PlayerColor.BLUE, 9, 9, cell, innerMatColor)

                            // 3. Central 3x3 Jewel Finishing Crown
                            drawCentralCrown(cell)
                        }
                    }
            }

            // Cached static 15x15 board layer avoids rebuilding 225 cells/gradients on animation frames
            Spacer(modifier = staticBoardModifier)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val current = latestState
                            if (!latestIsHumanTurn || current.phase != TurnPhase.SELECTING_TOKEN) return@detectTapGestures
                            val cellPx = size.width / 15f
                            val seat = current.currentTurnIndex
                            var bestToken: Int? = null
                            var bestDist = cellPx * 1.15f
                            for (tIdx in current.legalTokenIndices) {
                                val gridPt = animatedPoints[seat to tIdx] ?: continue
                                val cx = gridPt.x * cellPx
                                val cy = gridPt.y * cellPx
                                val d = hypot(tapOffset.x - cx, tapOffset.y - cy)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestToken = tIdx
                                }
                            }
                            if (bestToken != null) latestOnTokenTapped(bestToken)
                        }
                    }
            ) {
                val cell = size.width / 15f

                // 4. Glossy 3D Conical Pawn Tokens + pulsing legal-move rings + hop arc
                val movingLiftFraction = sin(hopProgress.value * PI).toFloat().coerceIn(0f, 1f)
                // Draw non-moving tokens first so any hopping token renders cleanly above others
                for (pass in 0..1) {
                    state.players.forEach { player ->
                        if (player.isActiveSeat) {
                            val isCurrentSeat = player.seatIndex == state.currentTurnIndex
                            for (tIdx in 0 until 4) {
                                val tokKey = player.seatIndex to tIdx
                                val isMoving = activeTok == tokKey
                                if ((pass == 0 && isMoving) || (pass == 1 && !isMoving)) continue

                                val gridPt = animatedPoints[tokKey] ?: continue
                                val center = Offset(gridPt.x * cell, gridPt.y * cell)
                                val prog = state.tokensProgress[player.seatIndex][tIdx]
                                val isLegal = showLegalPulse &&
                                    isCurrentSeat &&
                                    tIdx in state.legalTokenIndices
                                val hasCluster = (cellClusters[tokKey] ?: Offset.Zero) != Offset.Zero
                                val tokenRadius = when {
                                    prog == 56 -> cell * 0.22f
                                    hasCluster -> cell * 0.28f
                                    prog < 0 -> cell * 0.40f
                                    else -> cell * 0.36f
                                }

                                if (isLegal) {
                                    drawCircle(
                                        color = GoldBright.copy(alpha = 0.42f),
                                        radius = tokenRadius * 1.48f * pulseScale,
                                        center = center
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = tokenRadius * 1.24f * pulseScale,
                                        center = center,
                                        style = Stroke(width = 2.8f)
                                    )
                                }

                                val liftFraction = if (isMoving) movingLiftFraction else 0f
                                val squash = if (!isMoving && lastMovedToken == tokKey) {
                                    landingCushion.value * 0.14f
                                } else 0f

                                draw3DPawnToken(
                                    center = center,
                                    radius = tokenRadius,
                                    color = player.color,
                                    liftPx = liftFraction * cell * 0.36f,
                                    liftFraction = liftFraction,
                                    landingSquash = squash
                                )
                            }
                        }
                    }
                }

                // 5. Capture shockwave & Home finish celebration particle ring
                if (currentEffect != null && effectAnim.value < 0.99f) {
                    val ep = effectAnim.value
                    val ex = (currentEffect.col + 0.5f) * cell
                    val ey = (currentEffect.row + 0.5f) * cell
                    val effectCenter = Offset(ex, ey)
                    val fadeAlpha = (1f - ep).coerceIn(0f, 1f)
                    val accentColor = colorMain(currentEffect.color)

                    if (currentEffect.isHomeFinish) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(GoldBright.copy(alpha = 0.55f * fadeAlpha), Color.Transparent)
                            ),
                            radius = cell * (0.65f + ep * 1.85f),
                            center = effectCenter
                        )
                        drawCircle(
                            color = GoldBright.copy(alpha = 0.9f * fadeAlpha),
                            radius = cell * (0.45f + ep * 1.45f),
                            center = effectCenter,
                            style = Stroke(width = (1f - ep) * 6f + 1.5f)
                        )
                        for (i in 0 until 10) {
                            val angle = Math.toRadians((i * 36.0) + ep * 28.0)
                            val dist = cell * (0.28f + ep * 1.55f)
                            val px = ex + (dist * cos(angle)).toFloat()
                            val py = ey + (dist * sin(angle)).toFloat()
                            drawStarIcon(
                                center = Offset(px, py),
                                radius = cell * (0.20f * (1f - ep * 0.45f)),
                                fill = if (i % 2 == 0) GoldBright.copy(alpha = fadeAlpha) else accentColor.copy(alpha = fadeAlpha),
                                stroke = Color.White.copy(alpha = fadeAlpha * 0.8f)
                            )
                        }
                    } else {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.85f * fadeAlpha),
                            radius = cell * (0.35f + ep * 1.35f),
                            center = effectCenter,
                            style = Stroke(width = (1f - ep) * 5.5f + 1.5f)
                        )
                        drawCircle(
                            color = GoldBright.copy(alpha = 0.75f * fadeAlpha),
                            radius = cell * (0.20f + ep * 0.95f),
                            center = effectCenter,
                            style = Stroke(width = (1f - ep) * 4f + 1f)
                        )
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0 + 18.0)
                            val dist = cell * (0.22f + ep * 1.22f)
                            val px = ex + (dist * cos(angle)).toFloat()
                            val py = ey + (dist * sin(angle)).toFloat()
                            drawCircle(
                                color = if (i % 2 == 0) GoldBright.copy(alpha = fadeAlpha) else Color.White.copy(alpha = fadeAlpha),
                                radius = cell * (0.11f * (1f - ep * 0.5f)),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildTokenClusterOffsets(state: LudoGameState): Map<Pair<Int, Int>, Offset> {
    // Group active track/stretch tokens occupying the same board grid coordinate
    val coordGroups = mutableMapOf<Pair<Int, Int>, MutableList<Pair<Int, Int>>>()
    state.players.forEach { p ->
        if (p.isActiveSeat) {
            for (t in 0 until 4) {
                val prog = state.tokensProgress[p.seatIndex][t]
                if (prog in 0..55) {
                    val pt = LudoBoardGeometry.tokenBoardPoint(p.color, t, prog)
                    val key = pt.row.toInt() to pt.col.toInt()
                    coordGroups.getOrPut(key) { mutableListOf() }.add(p.seatIndex to t)
                }
            }
        }
    }
    val result = mutableMapOf<Pair<Int, Int>, Offset>()
    val deltas = listOf(
        Offset(-0.18f, -0.18f),
        Offset(0.18f, -0.18f),
        Offset(-0.18f, 0.18f),
        Offset(0.18f, 0.18f)
    )
    coordGroups.values.forEach { group ->
        if (group.size > 1) {
            group.forEachIndexed { i, tokenKey ->
                result[tokenKey] = deltas[i % deltas.size]
            }
        }
    }
    return result
}

private fun DrawScope.drawHomeBase(
    color: PlayerColor,
    startRow: Int,
    startCol: Int,
    cell: Float,
    innerMat: Color
) {
    val x = startCol * cell
    val y = startRow * cell
    val w = 6 * cell
    drawRect(
        brush = Brush.linearGradient(
            listOf(colorMain(color), colorDark(color)),
            start = Offset(x, y),
            end = Offset(x + w, y + w)
        ),
        topLeft = Offset(x, y),
        size = Size(w, w)
    )
    drawRect(color = GoldShadow.copy(alpha = 0.6f), topLeft = Offset(x, y), size = Size(w, w), style = Stroke(2f))

    // Inner recessed mat with deeper 3D bevel drop shadow
    val pad = cell * 0.92f
    val innerSize = w - pad * 2f
    drawRoundRect(
        color = Color(0x55000000),
        topLeft = Offset(x + pad + 3f, y + pad + 4f),
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(cell * 0.55f, cell * 0.55f)
    )
    drawRoundRect(
        color = innerMat,
        topLeft = Offset(x + pad, y + pad),
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(cell * 0.55f, cell * 0.55f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(GoldBright, GoldPrimary, GoldShadow)),
        topLeft = Offset(x + pad, y + pad),
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(cell * 0.55f, cell * 0.55f),
        style = Stroke(width = 2.6f)
    )

    // 4 sculpted concave 3D token pedestals
    for (i in 0 until 4) {
        val pt = LudoBoardGeometry.homeBaseSlot(color, i)
        val cx = (pt.col + 0.5f) * cell
        val cy = (pt.row + 0.5f) * cell
        drawCircle(
            brush = Brush.radialGradient(
                listOf(colorDark(color).copy(alpha = 0.25f), colorMain(color).copy(alpha = 0.42f)),
                center = Offset(cx + cell * 0.08f, cy + cell * 0.08f)
            ),
            radius = cell * 0.48f,
            center = Offset(cx, cy)
        )
        drawCircle(
            brush = Brush.linearGradient(listOf(GoldPrimary, colorMain(color))),
            radius = cell * 0.48f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.8f)
        )
    }
}

private fun DrawScope.drawCentralCrown(cell: Float) {
    val left = 6 * cell
    val top = 6 * cell
    val right = 9 * cell
    val bottom = 9 * cell
    val center = Offset(7.5f * cell, 7.5f * cell)

    // Green Left Triangle
    drawTriangle(Offset(left, top), Offset(left, bottom), center, LudoGreen, LudoGreenDark)
    // Yellow Top Triangle
    drawTriangle(Offset(left, top), Offset(right, top), center, LudoYellow, LudoYellowDark)
    // Blue Right Triangle
    drawTriangle(Offset(right, top), Offset(right, bottom), center, LudoBlue, LudoBlueDark)
    // Red Bottom Triangle
    drawTriangle(Offset(left, bottom), Offset(right, bottom), center, LudoRed, LudoRedDark)

    // Center gold medallion dome + cast shadow
    drawCircle(
        color = Color(0x66000000),
        radius = cell * 0.46f,
        center = Offset(center.x, center.y + cell * 0.06f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White, GoldBright, GoldPrimary, GoldShadow),
            center = Offset(center.x - cell * 0.12f, center.y - cell * 0.12f)
        ),
        radius = cell * 0.44f,
        center = center
    )
    drawCircle(
        color = GoldBright,
        radius = cell * 0.44f,
        center = center,
        style = Stroke(width = 2f)
    )
    drawStarIcon(center, cell * 0.26f, Color.White, GoldShadow)
}

private fun DrawScope.drawTriangle(
    a: Offset,
    b: Offset,
    c: Offset,
    light: Color,
    dark: Color
) {
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        close()
    }
    drawPath(path, brush = Brush.linearGradient(listOf(light, dark), start = a, end = c))
    drawPath(path, color = GoldBright.copy(alpha = 0.85f), style = Stroke(width = 2.2f))
}

private fun DrawScope.drawStarIcon(
    center: Offset,
    radius: Float,
    fill: Color,
    stroke: Color
) {
    val inner = radius * 0.44f
    val pts = Array(10) { i ->
        val r = if (i % 2 == 0) radius else inner
        val angle = Math.toRadians((-90 + i * 36).toDouble())
        Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
    }
    // 10 alternating light/shadow facets for crisp 3D raised star relief
    for (i in 0 until 10) {
        val next = (i + 1) % 10
        val tri = Path().apply {
            moveTo(center.x, center.y)
            lineTo(pts[i].x, pts[i].y)
            lineTo(pts[next].x, pts[next].y)
            close()
        }
        val facetCol = if (i % 2 == 0) fill else stroke.copy(alpha = 0.72f)
        drawPath(tri, facetCol)
    }
    val outline = Path().apply {
        pts.forEachIndexed { idx, pt -> if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
        close()
    }
    drawPath(outline, color = stroke, style = Stroke(width = 1.4f))
}

private fun DrawScope.drawEntryArrow(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    fill: Color,
    stroke: Color
) {
    rotate(angleDeg, pivot = center) {
        val path = Path().apply {
            moveTo(center.x - radius * 0.72f, center.y - radius * 0.30f)
            lineTo(center.x + radius * 0.08f, center.y - radius * 0.30f)
            lineTo(center.x + radius * 0.08f, center.y - radius * 0.68f)
            lineTo(center.x + radius * 0.85f, center.y)
            lineTo(center.x + radius * 0.08f, center.y + radius * 0.68f)
            lineTo(center.x + radius * 0.08f, center.y + radius * 0.30f)
            lineTo(center.x - radius * 0.72f, center.y + radius * 0.30f)
            close()
        }
        drawPath(path, brush = Brush.verticalGradient(listOf(fill, stroke)))
        drawPath(path, color = stroke.copy(alpha = 0.8f), style = Stroke(width = 1.5f))
    }
}

private fun DrawScope.draw3DPawnToken(
    center: Offset,
    radius: Float,
    color: PlayerColor,
    liftPx: Float = 0f,
    liftFraction: Float = 0f,
    landingSquash: Float = 0f
) {
    // Ground ambient occlusion contact shadow anchored to board tile
    val shadowScale = 1f + liftFraction * 0.28f
    val shadowAlpha = (0.45f - liftFraction * 0.20f).coerceIn(0.14f, 0.50f)
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha),
        topLeft = Offset(center.x - radius * 1.12f * shadowScale, center.y - radius * 0.44f),
        size = Size(radius * 2.24f * shadowScale, radius * 1.55f * shadowScale)
    )

    val rx = radius * (1f + landingSquash * 0.55f)
    val ry = radius * (1f - landingSquash * 0.65f)
    val pawnCenter = Offset(center.x, center.y - liftPx)

    // Gold pedestal base skirt (3D cylinder extrusion)
    drawOval(
        brush = Brush.verticalGradient(listOf(GoldPrimary, GoldShadow, Color(0xFF3E2402))),
        topLeft = Offset(pawnCenter.x - rx, pawnCenter.y + ry * 0.16f - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Top beveled brass pedestal rim
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.White, GoldBright, GoldPrimary, GoldShadow),
            center = Offset(pawnCenter.x - rx * 0.24f, pawnCenter.y - ry * 0.16f),
            radius = radius * 1.3f
        ),
        topLeft = Offset(pawnCenter.x - rx, pawnCenter.y + ry * 0.04f - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Deep recessed colored seat well
    drawOval(
        brush = Brush.radialGradient(listOf(colorMain(color), colorDark(color))),
        topLeft = Offset(pawnCenter.x - rx * 0.82f, pawnCenter.y + ry * 0.04f - ry * 0.82f),
        size = Size(rx * 1.64f, ry * 1.64f)
    )
    // Tapered 3D glossy conical body rising above pedestal
    val cone = Path().apply {
        moveTo(pawnCenter.x - rx * 0.74f, pawnCenter.y + ry * 0.05f)
        lineTo(pawnCenter.x - rx * 0.34f, pawnCenter.y - ry * 0.54f)
        lineTo(pawnCenter.x + rx * 0.34f, pawnCenter.y - ry * 0.54f)
        lineTo(pawnCenter.x + rx * 0.74f, pawnCenter.y + ry * 0.05f)
        close()
    }
    drawPath(
        path = cone,
        brush = Brush.horizontalGradient(
            listOf(colorLight(color), colorMain(color), colorDark(color)),
            startX = pawnCenter.x - rx * 0.74f,
            endX = pawnCenter.x + rx * 0.74f
        )
    )
    // Curved enamel specular sheen down left edge of cone
    drawLine(
        color = Color.White.copy(alpha = 0.45f),
        start = Offset(pawnCenter.x - rx * 0.22f, pawnCenter.y - ry * 0.48f),
        end = Offset(pawnCenter.x - rx * 0.44f, pawnCenter.y),
        strokeWidth = (radius * 0.12f).coerceAtLeast(1.4f)
    )
    // Gold double neck collar ring
    drawOval(
        brush = Brush.horizontalGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldShadow)),
        topLeft = Offset(pawnCenter.x - rx * 0.40f, pawnCenter.y - ry * 0.60f),
        size = Size(rx * 0.80f, ry * 0.23f)
    )
    // Spherical crystal jewel crown head
    val headCenter = Offset(pawnCenter.x, pawnCenter.y - ry * 0.78f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), colorLight(color), colorMain(color), colorDark(color)),
            center = Offset(headCenter.x - rx * 0.22f, headCenter.y - ry * 0.22f),
            radius = radius * 0.70f
        ),
        topLeft = Offset(headCenter.x - rx * 0.51f, headCenter.y - ry * 0.51f),
        size = Size(rx * 1.02f, ry * 1.02f)
    )
    drawOval(
        brush = Brush.linearGradient(listOf(GoldBright, GoldPrimary, GoldShadow)),
        topLeft = Offset(headCenter.x - rx * 0.51f, headCenter.y - ry * 0.51f),
        size = Size(rx * 1.02f, ry * 1.02f),
        style = Stroke(width = (radius * 0.08f).coerceAtLeast(1.3f))
    )
    // Primary specular dot + subtle lower-right bounce rim light
    drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = radius * 0.17f,
        center = Offset(headCenter.x - rx * 0.17f, headCenter.y - ry * 0.20f)
    )
    drawCircle(
        color = colorLight(color).copy(alpha = 0.55f),
        radius = radius * 0.09f,
        center = Offset(headCenter.x + rx * 0.20f, headCenter.y + ry * 0.18f)
    )
}

private fun colorMain(c: PlayerColor): Color = when (c) {
    PlayerColor.RED -> LudoRed
    PlayerColor.GREEN -> LudoGreen
    PlayerColor.YELLOW -> LudoYellow
    PlayerColor.BLUE -> LudoBlue
}

private fun colorLight(c: PlayerColor): Color = when (c) {
    PlayerColor.RED -> LudoRedLight
    PlayerColor.GREEN -> LudoGreenLight
    PlayerColor.YELLOW -> LudoYellowLight
    PlayerColor.BLUE -> LudoBlueLight
}

private fun colorDark(c: PlayerColor): Color = when (c) {
    PlayerColor.RED -> LudoRedDark
    PlayerColor.GREEN -> LudoGreenDark
    PlayerColor.YELLOW -> LudoYellowDark
    PlayerColor.BLUE -> LudoBlueDark
}
