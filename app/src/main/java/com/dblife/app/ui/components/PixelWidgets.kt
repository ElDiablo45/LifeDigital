package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.dblife.app.core.GameConfig
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelColors
import kotlin.math.roundToInt

private fun softHeartPath(w: Float, h: Float, ox: Float = 0f, oy: Float = 0f): Path {
    val left = ox
    val top = oy
    val right = ox + w
    val bottom = oy + h
    val midX = ox + w / 2f
    return Path().apply {
        moveTo(midX, bottom)
        cubicTo(left * 0.98f, top + h * 0.62f, left, top + h * 0.28f, left + w * 0.22f, top + h * 0.10f)
        cubicTo(left + w * 0.34f, top - h * 0.02f, midX - w * 0.06f, top + h * 0.08f, midX, top + h * 0.30f)
        cubicTo(midX + w * 0.06f, top + h * 0.08f, right - w * 0.34f, top - h * 0.02f, right - w * 0.22f, top + h * 0.10f)
        cubicTo(right, top + h * 0.28f, right * 1.02f, top + h * 0.62f, midX, bottom)
        close()
    }
}

/**
 * Corazones suaves: llenos en rojo degradado con brillo; los que faltan se
 * atenúan en rosa grisáceo (siempre se leen como corazón, nunca un hueco).
 */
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
                val path = softHeartPath(
                    size.width * 0.92f, size.height * 0.92f,
                    size.width * 0.04f, size.height * 0.04f,
                )
                run {
                    if (filled) {
                        drawPath(
                            path,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFF6B7A), PixelColors.HeartRed, PixelColors.HeartDark),
                                startY = 0f,
                                endY = size.height,
                            ),
                        )
                        withTransform({ rotate(-24f, Offset(size.width * 0.30f, size.height * 0.30f)) }) {
                            drawOval(
                                Color.White.copy(alpha = 0.55f),
                                topLeft = Offset(size.width * 0.20f, size.height * 0.16f),
                                size = Size(size.width * 0.16f, size.height * 0.24f),
                            )
                        }
                    } else {
                        drawPath(path, PixelColors.HeartEmpty)
                    }
                }
            }
        }
    }
}

/** Moneda suave: círculo dorado degradado con aro interior y brillo. */
@Composable
fun PixelCoin(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) / 2f
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(PixelColors.CoinLight, PixelColors.CoinGold, PixelColors.CoinDark),
                startY = center.y - radius,
                endY = center.y + radius,
            ),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = PixelColors.CoinDark.copy(alpha = 0.55f),
            radius = radius * 0.72f,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = radius * 0.10f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ),
        )
        withTransform({ rotate(-24f, Offset(center.x - radius * 0.3f, center.y - radius * 0.35f)) }) {
            drawOval(
                Color.White.copy(alpha = 0.75f),
                topLeft = Offset(center.x - radius * 0.48f, center.y - radius * 0.62f),
                size = Size(radius * 0.34f, radius * 0.52f),
            )
        }
    }
}

/**
 * Barra de progreso suave: pista redondeada con el token `outline` atenuado
 * del tema y relleno degradado (verde en curso, dorado cuando está completa),
 * con extremos redondos. El relleno anima solo el valor (tween 350 ms, sin
 * animar medidas); con el movimiento reducido apagado se muestra el final.
 */
@Composable
fun PixelProgressBar(
    currentQty: Int,
    targetQty: Int,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetFraction = if (targetQty <= 0) {
        0f
    } else {
        (currentQty.toFloat() / targetQty.toFloat()).coerceIn(0f, 1f)
    }
    val breathing = LocalPixelBreathing.current
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (breathing) tween(durationMillis = 350) else snap(),
        label = "pixelProgressFill",
    )
    // Movimiento reducido (tests): valor final directo, sin esperar frames.
    val fraction = if (breathing) animatedFraction else targetFraction
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = size,
            cornerRadius = corner,
        )
        if (fraction > 0f) {
            val fillColors = if (completed) {
                listOf(Color(0xFFFFD23F), PixelColors.CoinGold, PixelColors.CoinDark)
            } else {
                listOf(Color(0xFF8FD16A), PixelColors.GreenAction, PixelColors.GreenDark)
            }
            val fillW = (size.width * fraction).coerceAtLeast(size.height)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = fillColors,
                    startX = 0f,
                    endX = size.width,
                    tileMode = androidx.compose.ui.graphics.TileMode.Clamp,
                ),
                topLeft = Offset(0f, 0f),
                size = Size(fillW, size.height),
                cornerRadius = corner,
            )
            // Brillo superior del relleno.
            if (fillW > size.height * 1.6f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(size.height * 0.35f, size.height * 0.18f),
                    size = Size(fillW - size.height * 0.9f, size.height * 0.28f),
                    cornerRadius = CornerRadius(size.height * 0.14f, size.height * 0.14f),
                )
            }
            // Marcador redondeado del porcentaje exacto (sin bloques).
            val markerX = (size.width * fraction).roundToInt().toFloat()
            if (fraction < 1f && markerX > size.height) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = size.height * 0.20f,
                    center = Offset(markerX, size.height / 2f),
                )
            }
        }
    }
}
