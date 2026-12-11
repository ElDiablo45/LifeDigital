package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dblife.app.core.GameConfig
import com.dblife.app.ui.theme.PixelColors

private val HeartRows = listOf(
    ".XX.XX.",
    "XXXXXXX",
    "XLXXXXX",
    ".XXXXX.",
    "..XXX..",
    "...X...",
)

/** Corazones pixel: llenos según [lives], vacíos hasta [maxLives] (máx. GameConfig.maxLives). */
@Composable
fun PixelHearts(
    modifier: Modifier = Modifier,
    lives: Int,
    maxLives: Int = GameConfig.maxLives,
    heartSize: androidx.compose.ui.unit.Dp = 22.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(maxLives.coerceAtLeast(1)) { index ->
            val filled = index < lives
            Canvas(modifier = Modifier.size(heartSize)) {
                if (filled) {
                    drawPixelGrid(
                        HeartRows,
                        mapOf(
                            'X' to PixelColors.HeartRed,
                            'L' to PixelColors.Cream,
                        ),
                    )
                } else {
                    // Vacío: solo el borde en tono apagado.
                    val borderRows = HeartRows.mapIndexed { r, row ->
                        row.mapIndexed { c, ch ->
                            if (ch == '.') '.' else {
                                val isBorder =
                                    HeartRows.getOrNull(r - 1)?.getOrNull(c) == '.' ||
                                        HeartRows.getOrNull(r + 1)?.getOrNull(c) == '.' ||
                                        HeartRows[r].getOrNull(c - 1) == '.' ||
                                        HeartRows[r].getOrNull(c + 1) == '.'
                                if (isBorder) 'X' else '.'
                            }
                        }.joinToString("")
                    }
                    drawPixelGrid(
                        borderRows,
                        mapOf('X' to PixelColors.HeartEmpty),
                    )
                }
            }
        }
    }
}

/** Moneda pixel dorada con borde oscuro y brillo. */
@Composable
fun PixelCoin(modifier: Modifier = Modifier) {
    val rows = listOf(
        ".OOOOO.",
        "OGGGGGG",
        "OGLYGGG",
        "OGGGGGG",
        "OGGGGGG",
        "OGGGGGG",
        ".OOOOO.",
    )
    val palette = mapOf(
        'O' to PixelColors.CoinDark,
        'G' to PixelColors.CoinGold,
        'L' to PixelColors.CoinLight,
        'Y' to PixelColors.CoinLight,
    )
    Canvas(modifier = modifier) {
        drawPixelGrid(rows, palette)
    }
}

/**
 * Barra de progreso pixel (bloques rectangulares, sin esquinas redondeadas).
 * Borde de madera oscura, fondo pergamino y relleno verde (dorado si está hecha).
 */
@Composable
fun PixelProgressBar(
    currentQty: Int,
    targetQty: Int,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = if (targetQty <= 0) {
        0f
    } else {
        (currentQty.toFloat() / targetQty.toFloat()).coerceIn(0f, 1f)
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp),
    ) {
        val border = PixelColors.WoodDark
        val innerInset = size.height * 0.22f
        // Marco exterior.
        drawRect(border, topLeft = androidx.compose.ui.geometry.Offset(0f, 0f), size = size)
        // Interior vacío (pergamino).
        drawRect(
            PixelColors.Cream,
            topLeft = androidx.compose.ui.geometry.Offset(innerInset, innerInset),
            size = androidx.compose.ui.geometry.Size(
                size.width - innerInset * 2f,
                size.height - innerInset * 2f,
            ),
        )
        // Relleno por bloques: paso de 1 unidad si el objetivo es pequeño.
        val fillColor = if (completed) PixelColors.CoinGold else PixelColors.GreenAction
        val availableW = size.width - innerInset * 2f
        val availableH = size.height - innerInset * 2f
        if (fraction > 0f && availableW > 0f) {
            val segments = if (targetQty in 1..20) targetQty else 20
            val filledSegments = kotlin.math.round(fraction * segments).toInt().coerceIn(1, segments)
            val segmentW = availableW / segments
            for (i in 0 until filledSegments) {
                val isLast = i == filledSegments - 1 && fraction < 1f
                val segW = if (isLast) {
                    // Último segmento parcial: ancho proporcional al resto real.
                    val exactW = fraction * availableW
                    val consumed = i * segmentW
                    (exactW - consumed).coerceIn(segmentW * 0.35f, segmentW)
                } else {
                    segmentW
                }
                drawRect(
                    fillColor,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        innerInset + i * segmentW,
                        innerInset,
                    ),
                    size = androidx.compose.ui.geometry.Size(
                        segW.coerceAtMost(segmentW),
                        availableH,
                    ),
                )
                // Separador pixel oscuro entre bloques completos.
                if (i < filledSegments - 1) {
                    drawRect(
                        border,
                        topLeft = androidx.compose.ui.geometry.Offset(
                            innerInset + (i + 1) * segmentW - 1.5f,
                            innerInset,
                        ),
                        size = androidx.compose.ui.geometry.Size(3f, availableH),
                    )
                }
            }
        }
    }
}
