package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.dblife.app.ui.theme.PixelColors

/**
 * Fondo pixel de pueblo/granja dibujado solo con rectángulos (sin suavizado):
 * bandas de cielo, sol cuadrado (o luna de noche), nubes, casitas de madera
 * con tejado escalonado, suelo con huerto y valla.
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
        // Cielo en bandas cálidas.
        val skyTop = if (dark) PixelColors.NightTop else PixelColors.SkyTop
        val skyMid = if (dark) PixelColors.NightMid else PixelColors.SkyMid
        val skyLow = if (dark) PixelColors.NightLow else PixelColors.SkyLow
        drawRect(skyTop, topLeft = Offset(0f, 0f), size = Size(w, h * 0.34f))
        drawRect(skyMid, topLeft = Offset(0f, h * 0.34f), size = Size(w, h * 0.16f))
        drawRect(skyLow, topLeft = Offset(0f, h * 0.50f), size = Size(w, h * 0.14f))

        drawSunOrMoon(dark)
        drawCloud(x = w * 0.08f, y = h * 0.10f, unit = w * 0.028f, color = if (dark) PixelColors.NightLow else PixelColors.Cloud)
        drawCloud(x = w * 0.52f, y = h * 0.20f, unit = w * 0.022f, color = if (dark) PixelColors.NightMid else PixelColors.Cloud)

        if (dark) {
            // Estrellas pixel.
            val stars = listOf(
                0.18f to 0.08f, 0.34f to 0.18f, 0.62f to 0.06f,
                0.74f to 0.22f, 0.44f to 0.28f, 0.10f to 0.26f,
            )
            stars.forEach { (fx, fy) ->
                val s = w * 0.012f
                drawRect(PixelColors.Moon, Offset(w * fx, h * fy), Size(s, s))
            }
        }

        // Colinas escalonadas.
        val hillColor = if (dark) PixelColors.GrassDark else PixelColors.GrassPalette
        drawRect(hillColor, Offset(0f, h * 0.58f), Size(w * 0.30f, h * 0.05f))
        drawRect(hillColor, Offset(w * 0.05f, h * 0.63f), Size(w * 0.24f, h * 0.05f))
        drawRect(hillColor, Offset(w * 0.72f, h * 0.58f), Size(w * 0.28f, h * 0.05f))
        drawRect(hillColor, Offset(w * 0.76f, h * 0.63f), Size(w * 0.22f, h * 0.05f))

        // Casitas.
        drawHouse(
            left = w * 0.04f, top = h * 0.46f, houseW = w * 0.26f, houseH = h * 0.24f,
            dark = dark,
        )
        drawHouse(
            left = w * 0.68f, top = h * 0.44f, houseW = w * 0.30f, houseH = h * 0.26f,
            dark = dark,
        )

        // Suelo / huerto.
        drawRect(
            if (dark) PixelColors.GrassDark else PixelColors.Grass,
            Offset(0f, h * 0.70f), Size(w, h * 0.30f),
        )
        drawRect(
            if (dark) Color(0xFF2F4A2E) else PixelColors.GrassDark,
            Offset(0f, h * 0.70f), Size(w, h * 0.04f),
        )
        drawRect(
            PixelColors.Soil,
            Offset(0f, h * 0.88f), Size(w, h * 0.12f),
        )
        drawRect(
            PixelColors.SoilDark,
            Offset(0f, h * 0.88f), Size(w, h * 0.03f),
        )

        // Valla de madera.
        val fenceY = h * 0.66f
        val postW = w * 0.016f
        for (i in 0..9) {
            val x = w * (0.03f + i * 0.105f)
            drawRect(PixelColors.WoodMid, Offset(x, fenceY), Size(postW, h * 0.08f))
            drawRect(PixelColors.WoodDark, Offset(x, fenceY), Size(postW, h * 0.018f))
        }
        drawRect(PixelColors.WoodMid, Offset(w * 0.02f, fenceY + h * 0.022f), Size(w * 0.96f, h * 0.016f))
        drawRect(PixelColors.WoodDark, Offset(w * 0.02f, fenceY + h * 0.052f), Size(w * 0.96f, h * 0.014f))

        // Brotes del huerto sobre la tierra.
        val sproutXs = listOf(0.08f, 0.20f, 0.34f, 0.50f, 0.66f, 0.82f, 0.92f)
        sproutXs.forEach { fx ->
            val x = w * fx
            val y = h * 0.905f
            val stemW = w * 0.010f
            val leafW = w * 0.030f
            val leafH = h * 0.020f
            drawRect(PixelColors.GrassDark, Offset(x, y - h * 0.028f), Size(stemW, h * 0.028f))
            drawRect(PixelColors.Grass, Offset(x - leafW / 2f, y - h * 0.045f), Size(leafW, leafH))
            drawRect(PixelColors.Grass, Offset(x - leafW * 0.18f, y - h * 0.062f), Size(leafW * 0.7f, leafH))
        }
    }
}

private fun DrawScope.drawSunOrMoon(dark: Boolean) {
    val w = size.width
    val h = size.height
    val s = w * 0.11f
    val x = w * 0.80f
    val y = h * 0.07f
    if (!dark) {
        // Sol cuadrado con rayos pixel.
        val ray = w * 0.018f
        drawRect(PixelColors.Sun, Offset(x - ray * 1.6f, y + s / 2f - ray / 2f), Size(ray, ray))
        drawRect(PixelColors.Sun, Offset(x + s + ray * 0.6f, y + s / 2f - ray / 2f), Size(ray, ray))
        drawRect(PixelColors.Sun, Offset(x + s / 2f - ray / 2f, y - ray * 1.6f), Size(ray, ray))
        drawRect(PixelColors.Sun, Offset(x - ray * 1.2f, y - ray * 1.2f), Size(ray, ray))
        drawRect(PixelColors.Sun, Offset(x + s + ray * 0.2f, y - ray * 1.2f), Size(ray, ray))
        drawRect(PixelColors.Sun, Offset(x, y), Size(s, s))
        drawRect(PixelColors.SunLight, Offset(x + s * 0.18f, y + s * 0.18f), Size(s * 0.34f, s * 0.34f))
    } else {
        // Luna creciente pixel.
        val cell = s / 7f
        val moonRows = listOf(
            "....XXX",
            "...XXXX",
            "..XXX..",
            "..XX...",
            "..XXX..",
            "...XXXX",
            "....XXX",
        )
        moonRows.forEachIndexed { row, line ->
            line.forEachIndexed { col, ch ->
                if (ch == 'X') {
                    drawRect(
                        PixelColors.Moon,
                        Offset(x + col * cell, y + row * cell),
                        Size(cell, cell),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCloud(x: Float, y: Float, unit: Float, color: Color) {
    // Nube de rectángulos pixel.
    drawRect(color, Offset(x, y + unit), Size(unit * 5f, unit * 1.6f))
    drawRect(color, Offset(x + unit, y + unit * 0.4f), Size(unit * 2.4f, unit * 0.8f))
    drawRect(color, Offset(x + unit * 3.4f, y + unit * 0.7f), Size(unit * 1.4f, unit * 0.6f))
}

private fun DrawScope.drawHouse(
    left: Float,
    top: Float,
    houseW: Float,
    houseH: Float,
    dark: Boolean,
) {
    val wall = if (dark) Color(0xFF8A6D5B) else PixelColors.HouseWall
    val roof = PixelColors.Roof
    val roofDark = PixelColors.RoofDark
    // Pared.
    drawRect(wall, Offset(left, top + houseH * 0.35f), Size(houseW, houseH * 0.65f))
    // Tablas de madera en la pared.
    val plankStep = houseW * 0.18f
    var px = left + plankStep
    while (px < left + houseW - plankStep * 0.4f) {
        drawRect(
            PixelColors.WoodPale,
            Offset(px, top + houseH * 0.40f),
            Size(houseW * 0.025f, houseH * 0.58f),
        )
        px += plankStep
    }
    // Tejado escalonado (filas cada vez más anchas hacia abajo).
    val roofRows = 4
    for (i in 0 until roofRows) {
        val shrink = (roofRows - i) * houseW * 0.07f
        val rowTop = top + i * (houseH * 0.35f / roofRows)
        drawRect(
            if (i % 2 == 0) roof else roofDark,
            Offset(left - houseW * 0.06f + shrink, rowTop),
            Size(houseW + houseW * 0.12f - shrink * 2f, houseH * 0.35f / roofRows + 1f),
        )
    }
    // Puerta y ventana.
    drawRect(
        PixelColors.WoodDark,
        Offset(left + houseW * 0.40f, top + houseH * 0.62f),
        Size(houseW * 0.20f, houseH * 0.38f),
    )
    drawRect(
        PixelColors.Sun,
        Offset(left + houseW * 0.12f, top + houseH * 0.50f),
        Size(houseW * 0.18f, houseH * 0.18f),
    )
    drawRect(
        PixelColors.WoodDark,
        Offset(left + houseW * 0.19f, top + houseH * 0.50f),
        Size(houseW * 0.03f, houseH * 0.18f),
    )
    drawRect(
        PixelColors.Sun,
        Offset(left + houseW * 0.70f, top + houseH * 0.50f),
        Size(houseW * 0.18f, houseH * 0.18f),
    )
    drawRect(
        PixelColors.WoodDark,
        Offset(left + houseW * 0.77f, top + houseH * 0.50f),
        Size(houseW * 0.03f, houseH * 0.18f),
    )
}
