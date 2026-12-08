package com.example.engine

import com.example.model.PlayerColor

data class GridPoint(val row: Float, val col: Float)

object LudoBoardGeometry {

    // 52 outer track cells clockwise starting at Red's entry cell (row 13, col 6)
    val outerTrack: List<Pair<Int, Int>> = listOf(
        // 0..4: Up column 6 (from Red base)
        13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6,
        // 5..10: Left along row 8
        8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
        // 11: Left middle entry
        7 to 0,
        // 12..17: Right along row 6 (into Green start at 13)
        6 to 0, 6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5,
        // 18..23: Up along column 6
        5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
        // 24: Top middle entry
        0 to 7,
        // 25..30: Down along column 8 (into Yellow start at 26)
        0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8,
        // 31..36: Right along row 6
        6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
        // 37: Right middle entry
        7 to 14,
        // 38..43: Left along row 8 (into Blue start at 39)
        8 to 14, 8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9,
        // 44..49: Down along column 8
        9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
        // 50..51: Bottom middle entry & bottom left
        14 to 7, 14 to 6
    )

    // 8 safe track indices: 4 colored starts (0,13,26,39) + 4 embossed gold star cells (8,21,34,47)
    val safeOuterIndices: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val starCellCoords: Set<Pair<Int, Int>> = setOf(
        outerTrack[8],
        outerTrack[21],
        outerTrack[34],
        outerTrack[47]
    )

    val startCellColorMap: Map<Pair<Int, Int>, PlayerColor> = mapOf(
        outerTrack[0] to PlayerColor.RED,
        outerTrack[13] to PlayerColor.GREEN,
        outerTrack[26] to PlayerColor.YELLOW,
        outerTrack[39] to PlayerColor.BLUE
    )

    fun homeStretchCells(color: PlayerColor): List<Pair<Int, Int>> = when (color) {
        PlayerColor.RED -> listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7)
        PlayerColor.GREEN -> listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5)
        PlayerColor.YELLOW -> listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7)
        PlayerColor.BLUE -> listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9)
    }

    val homeStretchColorMap: Map<Pair<Int, Int>, PlayerColor> = buildMap {
        PlayerColor.entries.forEach { color ->
            homeStretchCells(color).forEach { coord ->
                put(coord, color)
            }
        }
    }

    fun homeBaseSlot(color: PlayerColor, tokenIndex: Int): GridPoint {
        val (baseRow, baseCol) = when (color) {
            PlayerColor.GREEN -> 0f to 0f
            PlayerColor.YELLOW -> 0f to 9f
            PlayerColor.RED -> 9f to 0f
            PlayerColor.BLUE -> 9f to 9f
        }
        val rowOffset = if (tokenIndex < 2) 1.85f else 3.15f
        val colOffset = if (tokenIndex % 2 == 0) 1.85f else 3.15f
        return GridPoint(baseRow + rowOffset, baseCol + colOffset)
    }

    fun finishZoneSlot(color: PlayerColor, tokenIndex: Int): GridPoint {
        val spread = (tokenIndex - 1.5f) * 0.24f
        return when (color) {
            PlayerColor.RED -> GridPoint(7.92f, 7.0f + spread)
            PlayerColor.GREEN -> GridPoint(7.0f + spread, 6.08f)
            PlayerColor.YELLOW -> GridPoint(6.08f, 7.0f + spread)
            PlayerColor.BLUE -> GridPoint(7.0f + spread, 7.92f)
        }
    }

    fun toOuterTrackIndex(color: PlayerColor, progress: Int): Int? {
        if (progress !in 0..50) return null
        return (color.startTrackIndex + progress) % 52
    }

    fun tokenBoardPoint(color: PlayerColor, tokenIndex: Int, progress: Int): GridPoint {
        return when {
            progress < 0 -> homeBaseSlot(color, tokenIndex)
            progress in 0..50 -> {
                val trackIdx = (color.startTrackIndex + progress) % 52
                val (r, c) = outerTrack[trackIdx]
                GridPoint(r.toFloat(), c.toFloat())
            }
            progress in 51..55 -> {
                val stretchIdx = progress - 51
                val (r, c) = homeStretchCells(color)[stretchIdx]
                GridPoint(r.toFloat(), c.toFloat())
            }
            else -> finishZoneSlot(color, tokenIndex)
        }
    }
}
