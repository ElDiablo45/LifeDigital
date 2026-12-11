package com.dblife.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Dibuja una rejilla de píxeles (strings) con rectángulos de lados iguales.
 * Sin suavizado: cada carácter es un cuadrado nítido, como un activo PNG
 * con `filterQuality = None`.
 *
 * @param rows filas de la rejilla; `.` = transparente.
 * @param palette color por carácter.
 */
internal fun DrawScope.drawPixelGrid(
    rows: List<String>,
    palette: Map<Char, Color>,
) {
    if (rows.isEmpty()) return
    val cols = rows.maxOf { it.length }.coerceAtLeast(1)
    val cell = minOf(size.width / cols, size.height / rows.size)
    if (cell <= 0f) return
    val offsetX = (size.width - cell * cols) / 2f
    val offsetY = (size.height - cell * rows.size) / 2f
    rows.forEachIndexed { rowIndex, row ->
        row.forEachIndexed { colIndex, ch ->
            val color = palette[ch] ?: return@forEachIndexed
            drawRect(
                color = color,
                topLeft = Offset(
                    x = offsetX + colIndex * cell,
                    y = offsetY + rowIndex * cell,
                ),
                size = Size(cell, cell),
            )
        }
    }
}
