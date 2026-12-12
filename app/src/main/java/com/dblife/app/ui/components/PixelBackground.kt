package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing

/**
 * Fondo suave de pueblo/granja pintado con Canvas (sin rejillas pixel):
 * degradado de cielo, sol o luna circulares, nubes de elipses, colinas con
 * curvas Bézier, casitas con paredes redondeadas y tejados trapezoidales,
 * valla de postes redondeados y suelo con brotes.
 *
 * @param dark versión nocturna; `null` (defecto) sigue el tema del sistema:
 * claro = cielo de día actual, oscuro = `NightTop→NightMid→NightLow`. El
 * Mercado negro pasa `true` explícito porque su escena es siempre nocturna.
 * Solo cambia el color del cielo: sol/luna, nubes, colinas y casitas quedan
 * tal cual en ambas variantes.
 */
@Composable
fun PixelBackground(
    modifier: Modifier = Modifier,
    dark: Boolean? = null,
) {
    val darkTheme = dark ?: isSystemInDarkTheme()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Cielo en degradado vertical por tema.
        val skyColors = if (darkTheme) {
            listOf(PixelColors.NightTop, PixelColors.NightMid, PixelColors.NightLow)
        } else {
            listOf(Color(0xFF6EC3E8), PixelColors.SkyMid, PixelColors.SkyLow)
        }
        drawRect(
            brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = h * 0.78f),
            topLeft = Offset(0f, 0f),
            size = Size(w, h * 0.78f),
        )

        drawSunOrMoon(darkTheme)
        // Nubes despejadas de las esquinas superiores: nunca quedan tras las
        // píldoras del HUD (Inicio) ni tras el título (Mercado negro). Van en
        // la franja de cielo libre, entre el HUD y los tejados.
        drawSoftCloud(w * 0.32f, h * 0.40f, w * 0.024f, if (darkTheme) Color(0xFF5A4A7A).copy(alpha = 0.7f) else PixelColors.Cloud)
        drawSoftCloud(w * 0.72f, h * 0.44f, w * 0.018f, if (darkTheme) Color(0xFF5A4A7A).copy(alpha = 0.55f) else PixelColors.Cloud.copy(alpha = 0.92f))

        if (darkTheme) {
            listOf(
                0.14f to 0.10f, 0.30f to 0.22f, 0.58f to 0.08f,
                0.70f to 0.26f, 0.42f to 0.32f, 0.08f to 0.30f, 0.94f to 0.44f,
            ).forEach { (fx, fy) ->
                drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.007f, center = Offset(w * fx, h * fy))
            }
        }

        // Colinas con curvas Bézier (fondo y primer plano), bajadas para
        // dejar sitio al HUD y a la decoración del cielo despejada.
        val farHill = if (darkTheme) Color(0xFF2F4A3A) else PixelColors.GrassPalette
        val nearHill = if (darkTheme) PixelColors.GrassDark else PixelColors.Grass
        val farPath = Path().apply {
            moveTo(0f, h * 0.74f)
            cubicTo(w * 0.22f, h * 0.58f, w * 0.38f, h * 0.58f, w * 0.55f, h * 0.70f)
            cubicTo(w * 0.72f, h * 0.66f, w * 0.86f, h * 0.68f, w, h * 0.70f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(farPath, farHill)
        val nearPath = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.30f, h * 0.72f, w * 0.55f, h * 0.74f, w * 0.78f, h * 0.82f)
            cubicTo(w * 0.90f, h * 0.86f, w * 0.97f, h * 0.86f, w, h * 0.85f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(nearPath, nearHill)

        // Casitas a ambos lados, ENTERAS dentro del margen de pantalla
        // (16 dp): la izquierda empieza en el margen y la derecha termina
        // exactamente en ancho − margen, sin cortarse en los bordes.
        val marginPx = PixelSpacing.ScreenMargin.toPx()
        val leftHouseW = w * 0.24f
        val rightHouseW = w * 0.26f
        drawSoftHouse(
            left = marginPx, top = h * 0.56f,
            houseW = leftHouseW, houseH = h * 0.20f, dark = darkTheme,
        )
        drawSoftHouse(
            left = w - marginPx - rightHouseW, top = h * 0.54f,
            houseW = rightHouseW, houseH = h * 0.22f, dark = darkTheme,
        )

        // Franja de tierra ondulada en la base.
        val soilPath = Path().apply {
            moveTo(0f, h * 0.93f)
            cubicTo(w * 0.30f, h * 0.90f, w * 0.60f, h * 0.90f, w, h * 0.93f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(soilPath, if (darkTheme) Color(0xFF4A3421) else PixelColors.Soil)

        // Valla sobre el límite hierba/tierra (travesaños en la hierba, postes
        // plantados hasta la tierra), entre los márgenes laterales y muy por
        // debajo de las casitas: ya no cruza ventanas ni puertas.
        val fenceY = h * 0.845f
        val fenceLeft = marginPx
        val fenceRight = w - marginPx
        val fenceWidth = fenceRight - fenceLeft
        val postW = w * 0.018f
        for (i in 0..9) {
            val x = fenceLeft + fenceWidth * (i * 0.105f)
            drawRoundRect(
                PixelColors.WoodMid,
                topLeft = Offset(x, fenceY),
                size = Size(postW, h * 0.075f),
                cornerRadius = CornerRadius(postW / 2f, postW / 2f),
            )
        }
        drawRoundRect(
            PixelColors.WoodMid,
            topLeft = Offset(fenceLeft, fenceY + h * 0.022f),
            size = Size(fenceWidth, h * 0.016f),
            cornerRadius = CornerRadius(h * 0.008f, h * 0.008f),
        )
        drawRoundRect(
            PixelColors.WoodLight,
            topLeft = Offset(fenceLeft, fenceY + h * 0.052f),
            size = Size(fenceWidth, h * 0.014f),
            cornerRadius = CornerRadius(h * 0.007f, h * 0.007f),
        )

        // Brotes del huerto: tallo curvo y hojitas elípticas.
        listOf(0.08f, 0.20f, 0.34f, 0.50f, 0.66f, 0.82f, 0.92f).forEach { fx ->
            val x = w * fx
            val y = h * 0.96f
            val stem = Path().apply {
                moveTo(x, y)
                cubicTo(x - w * 0.006f, y - h * 0.016f, x + w * 0.006f, y - h * 0.024f, x, y - h * 0.034f)
            }
            drawPath(
                stem,
                if (darkTheme) PixelColors.GrassPalette else PixelColors.GrassDark,
                style = Stroke(width = w * 0.008f, cap = StrokeCap.Round),
            )
            withTransform({ rotate(-32f, Offset(x - w * 0.016f, y - h * 0.038f)) }) {
                drawOval(
                    if (darkTheme) PixelColors.GrassPalette else PixelColors.Grass,
                    topLeft = Offset(x - w * 0.034f, y - h * 0.046f),
                    size = Size(w * 0.036f, h * 0.016f),
                )
            }
            withTransform({ rotate(28f, Offset(x + w * 0.014f, y - h * 0.050f)) }) {
                drawOval(
                    if (darkTheme) PixelColors.GrassPalette else PixelColors.Grass,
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
    if (!dark) {
        // Sol hacia el centro-derecha y más abajo que antes, en la franja de
        // cielo libre bajo el HUD: la píldora de monedas ya no lo tapa y
        // ningún chip queda delante del disco.
        val cx = w * 0.60f
        val cy = h * 0.52f
        // Halo suave y sol circular con rayos redondeados.
        drawCircle(PixelColors.Sun.copy(alpha = 0.20f), radius = w * 0.062f, center = Offset(cx, cy))
        drawCircle(PixelColors.Sun.copy(alpha = 0.32f), radius = w * 0.052f, center = Offset(cx, cy))
        for (i in 0 until 8) {
            val a = (Math.PI * i / 4.0).toFloat()
            val cos = kotlin.math.cos(a)
            val sin = kotlin.math.sin(a)
            drawLine(
                color = PixelColors.Sun,
                start = Offset(cx + cos * w * 0.048f, cy + sin * w * 0.048f),
                end = Offset(cx + cos * w * 0.064f, cy + sin * w * 0.064f),
                strokeWidth = w * 0.009f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(PixelColors.Sun, radius = w * 0.042f, center = Offset(cx, cy))
        drawCircle(PixelColors.SunLight, radius = w * 0.028f, center = Offset(cx - w * 0.007f, cy - w * 0.007f))
    } else {
        // Luna creciente con UN solo path (arco exterior + arco interior de
        // corte), arriba a la derecha sin tocar el título. Radios basados en
        // la dimensión menor: el lienzo es panorámico.
        val unit = minOf(w, h)
        val cx = w * 0.86f
        val moonCy = h * 0.22f
        val r = unit * 0.15f
        drawPath(
            crescentPathPx(
                centerX = cx,
                centerY = moonCy,
                radius = r,
                cutDx = r * 0.48f,
                cutDy = -r * 0.18f,
                cutRadius = r * 0.80f,
            ),
            PixelColors.Moon,
        )
        val sparkle = Path().apply {
            val sx = w * 0.74f
            val sy = h * 0.34f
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
