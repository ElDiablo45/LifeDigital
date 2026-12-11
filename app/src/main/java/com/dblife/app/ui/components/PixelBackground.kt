package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dblife.app.ui.theme.PixelColors

/**
 * Fondo suave de pueblo/granja pintado con Canvas (sin rejillas pixel):
 * degradado de cielo, sol o luna circulares, nubes de elipses, colinas con
 * curvas Bézier, casitas con paredes redondeadas y tejados trapezoidales,
 * valla de postes redondeados y suelo con brotes.
 *
 * @param dark versión nocturna para el Mercado negro.
 */
@Composable
fun PixelBackground(
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Cielo en degradado vertical.
        val skyColors = if (dark) {
            listOf(Color(0xFF1B0738), PixelColors.NightTop, Color(0xFF3D2C5A))
        } else {
            listOf(Color(0xFF6EC3E8), PixelColors.SkyMid, PixelColors.SkyLow)
        }
        drawRect(
            brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = h * 0.68f),
            topLeft = Offset(0f, 0f),
            size = Size(w, h * 0.68f),
        )

        drawSunOrMoon(dark)
        drawSoftCloud(w * 0.16f, h * 0.14f, w * 0.028f, if (dark) Color(0xFF5A4A7A).copy(alpha = 0.7f) else PixelColors.Cloud)
        drawSoftCloud(w * 0.54f, h * 0.24f, w * 0.021f, if (dark) Color(0xFF5A4A7A).copy(alpha = 0.55f) else PixelColors.Cloud.copy(alpha = 0.92f))
        drawSoftCloud(w * 0.78f, h * 0.34f, w * 0.016f, if (dark) Color(0xFF5A4A7A).copy(alpha = 0.45f) else PixelColors.Cloud.copy(alpha = 0.8f))

        if (dark) {
            listOf(
                0.14f to 0.10f, 0.30f to 0.22f, 0.58f to 0.08f,
                0.70f to 0.26f, 0.42f to 0.32f, 0.08f to 0.30f, 0.86f to 0.16f,
            ).forEach { (fx, fy) ->
                drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.007f, center = Offset(w * fx, h * fy))
            }
        }

        // Colinas con curvas Bézier (fondo y primer plano).
        val farHill = if (dark) Color(0xFF2F4A3A) else PixelColors.GrassPalette
        val nearHill = if (dark) PixelColors.GrassDark else PixelColors.Grass
        val farPath = Path().apply {
            moveTo(0f, h * 0.68f)
            cubicTo(w * 0.22f, h * 0.52f, w * 0.38f, h * 0.52f, w * 0.55f, h * 0.64f)
            cubicTo(w * 0.72f, h * 0.52f, w * 0.86f, h * 0.54f, w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(farPath, farHill)
        val nearPath = Path().apply {
            moveTo(0f, h * 0.74f)
            cubicTo(w * 0.30f, h * 0.64f, w * 0.55f, h * 0.66f, w * 0.78f, h * 0.74f)
            cubicTo(w * 0.90f, h * 0.78f, w * 0.97f, h * 0.78f, w, h * 0.77f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(nearPath, nearHill)

        // Casitas a ambos lados.
        drawSoftHouse(left = w * 0.05f, top = h * 0.48f, houseW = w * 0.25f, houseH = h * 0.23f, dark = dark)
        drawSoftHouse(left = w * 0.69f, top = h * 0.45f, houseW = w * 0.29f, houseH = h * 0.26f, dark = dark)

        // Franja de tierra ondulada en la base.
        val soilPath = Path().apply {
            moveTo(0f, h * 0.90f)
            cubicTo(w * 0.30f, h * 0.86f, w * 0.60f, h * 0.86f, w, h * 0.90f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(soilPath, if (dark) Color(0xFF4A3421) else PixelColors.Soil)

        // Valla de postes redondeados y dos travesaños.
        val fenceY = h * 0.68f
        val postW = w * 0.018f
        for (i in 0..9) {
            val x = w * (0.03f + i * 0.105f)
            drawRoundRect(
                PixelColors.WoodMid,
                topLeft = Offset(x, fenceY),
                size = Size(postW, h * 0.085f),
                cornerRadius = CornerRadius(postW / 2f, postW / 2f),
            )
        }
        drawRoundRect(
            PixelColors.WoodMid,
            topLeft = Offset(w * 0.02f, fenceY + h * 0.022f),
            size = Size(w * 0.96f, h * 0.016f),
            cornerRadius = CornerRadius(h * 0.008f, h * 0.008f),
        )
        drawRoundRect(
            PixelColors.WoodLight,
            topLeft = Offset(w * 0.02f, fenceY + h * 0.052f),
            size = Size(w * 0.96f, h * 0.014f),
            cornerRadius = CornerRadius(h * 0.007f, h * 0.007f),
        )

        // Brotes del huerto: tallo curvo y hojitas elípticas.
        listOf(0.08f, 0.20f, 0.34f, 0.50f, 0.66f, 0.82f, 0.92f).forEach { fx ->
            val x = w * fx
            val y = h * 0.925f
            val stem = Path().apply {
                moveTo(x, y)
                cubicTo(x - w * 0.006f, y - h * 0.016f, x + w * 0.006f, y - h * 0.024f, x, y - h * 0.034f)
            }
            drawPath(
                stem,
                if (dark) PixelColors.GrassPalette else PixelColors.GrassDark,
                style = Stroke(width = w * 0.008f, cap = StrokeCap.Round),
            )
            withTransform({ rotate(-32f, Offset(x - w * 0.016f, y - h * 0.038f)) }) {
                drawOval(
                    if (dark) PixelColors.GrassPalette else PixelColors.Grass,
                    topLeft = Offset(x - w * 0.034f, y - h * 0.046f),
                    size = Size(w * 0.036f, h * 0.016f),
                )
            }
            withTransform({ rotate(28f, Offset(x + w * 0.014f, y - h * 0.050f)) }) {
                drawOval(
                    if (dark) PixelColors.GrassPalette else PixelColors.Grass,
                    topLeft = Offset(x - w * 0.002f, y - h * 0.058f),
                    size = Size(w * 0.032f, h * 0.015f),
                )
            }
        }
    }
}

private fun DrawScope.drawSunOrMoon(dark: Boolean) {
    val w = size.width
    val h = size.height
    val cx = w * 0.84f
    val cy = h * 0.16f
    if (!dark) {
        // Halo suave y sol circular con rayos redondeados.
        drawCircle(PixelColors.Sun.copy(alpha = 0.20f), radius = w * 0.085f, center = Offset(cx, cy))
        drawCircle(PixelColors.Sun.copy(alpha = 0.32f), radius = w * 0.065f, center = Offset(cx, cy))
        for (i in 0 until 8) {
            val a = (Math.PI * i / 4.0).toFloat()
            val cos = kotlin.math.cos(a)
            val sin = kotlin.math.sin(a)
            drawLine(
                color = PixelColors.Sun,
                start = Offset(cx + cos * w * 0.052f, cy + sin * w * 0.052f),
                end = Offset(cx + cos * w * 0.072f, cy + sin * w * 0.072f),
                strokeWidth = w * 0.010f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(PixelColors.Sun, radius = w * 0.045f, center = Offset(cx, cy))
        drawCircle(PixelColors.SunLight, radius = w * 0.030f, center = Offset(cx - w * 0.008f, cy - w * 0.008f))
    } else {
        // Luna creciente suave (dos círculos, regla par-impar) y un destello.
        // Radios basados en la dimensión menor: el lienzo es panorámico.
        val unit = minOf(w, h)
        val moonCy = h * 0.24f
        val r = unit * 0.14f
        val moon = Path().apply {
            fillType = PathFillType.EvenOdd
            addOval(Rect(cx - r, moonCy - r, cx + r, moonCy + r))
            addOval(
                Rect(
                    cx + r * 0.62f - r * 0.80f, moonCy - r * 0.12f - r * 0.80f,
                    cx + r * 0.62f + r * 0.80f, moonCy - r * 0.12f + r * 0.80f,
                ),
            )
        }
        drawPath(moon, PixelColors.Moon)
        val sparkle = Path().apply {
            val sx = w * 0.68f
            val sy = h * 0.30f
            val r = w * 0.014f
            moveTo(sx, sy - r)
            cubicTo(sx + r * 0.18f, sy - r * 0.18f, sx + r * 0.18f, sy - r * 0.18f, sx + r, sy)
            cubicTo(sx + r * 0.18f, sy + r * 0.18f, sx + r * 0.18f, sy + r * 0.18f, sx, sy + r)
            cubicTo(sx - r * 0.18f, sy + r * 0.18f, sx - r * 0.18f, sy + r * 0.18f, sx - r, sy)
            cubicTo(sx - r * 0.18f, sy - r * 0.18f, sx - r * 0.18f, sy - r * 0.18f, sx, sy - r)
            close()
        }
        drawPath(sparkle, PixelColors.CoinLight)
    }
}

private fun DrawScope.drawSoftCloud(x: Float, y: Float, unit: Float, color: Color) {
    // Nube de elipses solapadas.
    drawOval(color, topLeft = Offset(x, y + unit * 0.7f), size = Size(unit * 5.2f, unit * 1.7f))
    drawOval(color, topLeft = Offset(x + unit * 0.9f, y + unit * 0.25f), size = Size(unit * 2.6f, unit * 1.5f))
    drawOval(color, topLeft = Offset(x + unit * 3.0f, y + unit * 0.45f), size = Size(unit * 1.9f, unit * 1.25f))
}

private fun DrawScope.drawSoftHouse(
    left: Float,
    top: Float,
    houseW: Float,
    houseH: Float,
    dark: Boolean,
) {
    val wall = if (dark) Color(0xFF9A7B66) else PixelColors.HouseWall
    val wallY = top + houseH * 0.36f
    val wallH = houseH * 0.64f
    // Pared redondeada.
    drawRoundRect(
        wall,
        topLeft = Offset(left, wallY),
        size = Size(houseW, wallH),
        cornerRadius = CornerRadius(houseW * 0.07f, houseW * 0.07f),
    )
    // Tejado trapezoidal con alero redondeado.
    val roof = Path().apply {
        moveTo(left + houseW * 0.18f, wallY + houseH * 0.02f)
        lineTo(left + houseW * 0.50f, top)
        lineTo(left + houseW * 0.82f, wallY + houseH * 0.02f)
        lineTo(left + houseW * 0.94f, wallY + houseH * 0.12f)
        lineTo(left + houseW * 0.06f, wallY + houseH * 0.12f)
        close()
    }
    drawPath(roof, PixelColors.Roof)
    val roofShade = Path().apply {
        moveTo(left + houseW * 0.50f, top)
        lineTo(left + houseW * 0.82f, wallY + houseH * 0.02f)
        lineTo(left + houseW * 0.94f, wallY + houseH * 0.12f)
        lineTo(left + houseW * 0.50f, wallY + houseH * 0.12f)
        close()
    }
    drawPath(roofShade, PixelColors.RoofDark)
    // Chimenea.
    drawRoundRect(
        PixelColors.Soil,
        topLeft = Offset(left + houseW * 0.66f, top + houseH * 0.10f),
        size = Size(houseW * 0.13f, houseH * 0.22f),
        cornerRadius = CornerRadius(houseW * 0.03f, houseW * 0.03f),
    )
    // Puerta redondeada y pomo.
    drawRoundRect(
        PixelColors.WoodDark,
        topLeft = Offset(left + houseW * 0.40f, top + houseH * 0.60f),
        size = Size(houseW * 0.20f, houseH * 0.40f),
        cornerRadius = CornerRadius(houseW * 0.09f, houseW * 0.09f),
    )
    drawCircle(
        PixelColors.CoinGold,
        radius = houseW * 0.022f,
        center = Offset(left + houseW * 0.55f, top + houseH * 0.82f),
    )
    // Ventanas redondeadas con luz cálida y cruz de madera.
    val windowColor = if (dark) PixelColors.Sun else Color(0xFFFFE08A)
    listOf(0.12f, 0.70f).forEach { fx ->
        val wx = left + houseW * fx
        val wy = top + houseH * 0.46f
        val ww = houseW * 0.18f
        val wh = houseH * 0.30f
        drawRoundRect(
            windowColor,
            topLeft = Offset(wx, wy),
            size = Size(ww, wh),
            cornerRadius = CornerRadius(ww * 0.28f, ww * 0.28f),
        )
        drawLine(
            PixelColors.WoodDark.copy(alpha = 0.75f),
            start = Offset(wx + ww / 2f, wy),
            end = Offset(wx + ww / 2f, wy + wh),
            strokeWidth = houseW * 0.025f,
            cap = StrokeCap.Round,
        )
        drawLine(
            PixelColors.WoodDark.copy(alpha = 0.75f),
            start = Offset(wx, wy + wh / 2f),
            end = Offset(wx + ww, wy + wh / 2f),
            strokeWidth = houseW * 0.025f,
            cap = StrokeCap.Round,
        )
    }
}
